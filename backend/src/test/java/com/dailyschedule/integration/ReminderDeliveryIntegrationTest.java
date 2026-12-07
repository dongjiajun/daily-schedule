package com.dailyschedule.integration;

import com.dailyschedule.application.notification.ReminderDelivery;
import com.dailyschedule.domain.event.Event;
import com.dailyschedule.domain.event.EventRepository;
import com.dailyschedule.domain.event.EventStatus;
import com.dailyschedule.domain.notification.ChannelId;
import com.dailyschedule.domain.notification.ChannelOutcome;
import com.dailyschedule.domain.notification.Reminder;
import com.dailyschedule.domain.notification.ReminderChannel;
import com.dailyschedule.domain.notification.ReminderWindowPolicy;
import com.dailyschedule.domain.user.User;
import com.dailyschedule.infrastructure.notification.SseEmitterManager;
import com.dailyschedule.infrastructure.notification.SseReminderChannel;
import com.dailyschedule.infrastructure.scheduled.ReminderScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderDeliveryIntegrationTest extends BackendIntegrationTestSupport {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private SseEmitterManager sseEmitterManager;

    @Autowired
    private SseReminderChannel sseReminderChannel;

    @Autowired
    private ReminderScheduler reminderScheduler;

    @Test
    void deliverDue_allChannelsDelivered_marksRemindedOnce() {
        User user = seedUser("rem_all_ok");
        Event event = savePlannedEvent(user.getId(), "架构评审", BASE_NOW.plusMinutes(15), 15);
        SseEmitter emitter = sseEmitterManager.register(user.getId());
        AtomicInteger secondChannelCalls = new AtomicInteger();

        try {
            ReminderChannel wechatStub = stubChannel(ChannelId.WECHAT_SUBSCRIBE, reminder -> {
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                secondChannelCalls.incrementAndGet();
                return new ChannelOutcome.Delivered(ChannelId.WECHAT_SUBSCRIBE);
            });
            ReminderDelivery delivery = new ReminderDelivery(
                List.of(sseReminderChannel, wechatStub), mutableClock, reminderDispatchExecutor
            );

            ReminderDelivery.SweepSummary first = runSweep(delivery);
            assertThat(first.delivered()).isEqualTo(1);
            assertThat(first.deferred()).isZero();
            assertThat(secondChannelCalls.get()).isEqualTo(1);
            assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt())
                .isEqualTo(BASE_NOW);

            // 同一窗口再次扫描，因 last_reminded_at >= remind_at 幂等跳过
            ReminderDelivery.SweepSummary second = runSweep(delivery);
            assertThat(second.eligible()).isZero();
            assertThat(secondChannelCalls.get()).isEqualTo(1);
        } finally {
            emitter.complete();
        }
    }

    @Test
    void deliverDue_partialFailure_marksRemindedAndHasNoActiveTx() {
        User user = seedUser("rem_partial");
        Event event = savePlannedEvent(user.getId(), "部分通道故障", BASE_NOW.plusMinutes(10), 10);
        SseEmitter emitter = sseEmitterManager.register(user.getId());
        AtomicBoolean txObservedInFailingChannel = new AtomicBoolean(true);

        try {
            ReminderChannel throwingChannel = stubChannel(ChannelId.WECHAT_SUBSCRIBE, reminder -> {
                txObservedInFailingChannel.set(TransactionSynchronizationManager.isActualTransactionActive());
                throw new IllegalStateException("微信订阅网关超时");
            });
            ReminderDelivery delivery = new ReminderDelivery(
                List.of(throwingChannel, sseReminderChannel), mutableClock, reminderDispatchExecutor
            );

            ReminderDelivery.SweepSummary summary = runSweep(delivery);

            assertThat(txObservedInFailingChannel.get()).isFalse();
            assertThat(summary.delivered()).isEqualTo(1);
            assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt())
                .isEqualTo(BASE_NOW);
        } finally {
            emitter.complete();
        }
    }

    @Test
    void deliverDue_multipleEvents_filtersAndDispatchesIndependently() {
        User u1 = seedUser("rem_multi_1");
        User u2 = seedUser("rem_multi_2");
        Event dueU1 = savePlannedEvent(u1.getId(), "用户1到期提醒", BASE_NOW.plusMinutes(5), 5);
        Event futureU2 = savePlannedEvent(u2.getId(), "用户2未来提醒", BASE_NOW.plusMinutes(30), 5);
        Event cancelledU2 = savePlannedEvent(u2.getId(), "用户2已取消提醒", BASE_NOW.plusMinutes(5), 5);
        cancelledU2.setStatus(EventStatus.CANCELLED);
        eventRepository.save(cancelledU2);
        Event alreadyRemindedU1 = savePlannedEvent(u1.getId(), "用户1已提醒事件", BASE_NOW.plusMinutes(5), 5);
        LocalDateTime alreadyRemindedAt = BASE_NOW.plusSeconds(1);
        eventRepository.markReminded(alreadyRemindedU1.getId(), alreadyRemindedAt);

        SseEmitter emitter1 = sseEmitterManager.register(u1.getId());
        SseEmitter emitter2 = sseEmitterManager.register(u2.getId());

        try {
            reminderScheduler.checkReminders();

            assertThat(eventRepository.findById(dueU1.getId()).orElseThrow().getLastRemindedAt())
                .isEqualTo(BASE_NOW);
            assertThat(eventRepository.findById(futureU2.getId()).orElseThrow().getLastRemindedAt())
                .isNull();
            assertThat(eventRepository.findById(cancelledU2.getId()).orElseThrow().getLastRemindedAt())
                .isNull();
            assertThat(eventRepository.findById(alreadyRemindedU1.getId()).orElseThrow().getLastRemindedAt())
                .isEqualTo(alreadyRemindedAt);
        } finally {
            emitter1.complete();
            emitter2.complete();
        }
    }

    @Test
    void deliverDue_allRetryableFailed_defersAndRetriesNextTick() {
        User user = seedUser("rem_retry");
        Event event = savePlannedEvent(user.getId(), "全可重试失败", BASE_NOW.plusMinutes(10), 10);
        AtomicBoolean shouldFail = new AtomicBoolean(true);

        ReminderChannel retryableChannel = stubChannel(ChannelId.SSE, reminder ->
            shouldFail.get()
                ? new ChannelOutcome.Failed(ChannelId.SSE, true, "TRANSIENT_IO")
                : new ChannelOutcome.Delivered(ChannelId.SSE)
        );
        ReminderDelivery delivery = new ReminderDelivery(
            List.of(retryableChannel), mutableClock, reminderDispatchExecutor
        );

        ReminderDelivery.SweepSummary first = runSweep(delivery);
        assertThat(first.deferred()).isEqualTo(1);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt()).isNull();

        shouldFail.set(false);
        mutableClock.advance(Duration.ofSeconds(30));

        ReminderDelivery.SweepSummary retry = runSweep(delivery);
        assertThat(retry.delivered()).isEqualTo(1);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt())
            .isEqualTo(BASE_NOW.plusSeconds(30));
    }

    @Test
    void deliverDue_offlineSkippedThenReconnected_deliversInGraceWindow() {
        User user = seedUser("rem_offline");
        Event event = savePlannedEvent(user.getId(), "离线重连补发", BASE_NOW.plusMinutes(15), 15);

        reminderScheduler.checkReminders();
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt()).isNull();

        mutableClock.advance(Duration.ofSeconds(60));
        SseEmitter emitter = sseEmitterManager.register(user.getId());
        try {
            reminderScheduler.checkReminders();
            assertThat(eventRepository.findById(event.getId()).orElseThrow().getLastRemindedAt())
                .isEqualTo(BASE_NOW.plusSeconds(60));
        } finally {
            emitter.complete();
        }
    }

    private ReminderDelivery.SweepSummary runSweep(ReminderDelivery delivery) {
        return delivery.deliverDue(
            (ReminderWindowPolicy.TimeWindow window) -> eventRepository.findUpcoming(window.from(), window.to()),
            e -> Reminder.forEvent(
                e.getId(), e.getUserId(), e.getTitle(),
                e.getStartTime(), e.getReminderMinutes(), e.getLastRemindedAt(), e.getLocation()
            ),
            (e, sentAt) -> eventRepository.markReminded(e.getId(), sentAt)
        );
    }

    private Event savePlannedEvent(Long userId, String title, LocalDateTime start, int reminderMinutes) {
        Event event = new Event(title, start, start.plusHours(1));
        event.setUserId(userId);
        event.setReminderMinutes(reminderMinutes);
        event.setStatus(EventStatus.PLANNED);
        return eventRepository.save(event);
    }

    private static ReminderChannel stubChannel(
        ChannelId id,
        java.util.function.Function<Reminder, ChannelOutcome> fn
    ) {
        return new ReminderChannel() {
            @Override
            public ChannelId id() {
                return id;
            }

            @Override
            public ChannelOutcome deliver(Reminder reminder) {
                return fn.apply(reminder);
            }
        };
    }
}
