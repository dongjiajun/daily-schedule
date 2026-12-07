package com.dailyschedule.application.notification;

import com.dailyschedule.domain.notification.ChannelId;
import com.dailyschedule.domain.notification.ChannelOutcome;
import com.dailyschedule.domain.notification.DeliveryReport;
import com.dailyschedule.domain.notification.Reminder;
import com.dailyschedule.domain.notification.ReminderChannel;
import com.dailyschedule.domain.notification.ReminderWindowPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SimpleAsyncTaskExecutor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderDeliveryTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 7, 21, 10, 0);
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW.atZone(SHANGHAI).toInstant(), SHANGHAI);

    @Test
    @DisplayName("deliverDue → 全部通道永久不可重试失败时仍回调 onDelivered 并记为 failed")
    void deliverDue_allPermanentFailure_marksReminded() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor();
        ReminderChannel permanentFailChannel = new ReminderChannel() {
            @Override
            public ChannelId id() {
                return ChannelId.SSE;
            }

            @Override
            public ChannelOutcome deliver(Reminder reminder) {
                return new ChannelOutcome.Failed(ChannelId.SSE, false, "PERMANENT_TEMPLATE_ERROR");
            }
        };

        ReminderDelivery delivery = new ReminderDelivery(
            List.of(permanentFailChannel),
            FIXED_CLOCK,
            executor,
            ReminderWindowPolicy.DEFAULT,
            Duration.ofSeconds(1)
        );
        Reminder due = Reminder.forEvent(10L, 1L, "永久失败日程", NOW.plusMinutes(15), 15, null, null)
            .orElseThrow();
        AtomicBoolean marked = new AtomicBoolean(false);

        ReminderDelivery.SweepSummary summary = delivery.deliverDue(
            window -> List.of(due),
            java.util.Optional::of,
            (item, sentAt) -> marked.set(true)
        );

        assertThat(marked.get()).isTrue();
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.deferred()).isZero();
        assertThat(summary.delivered()).isZero();
    }

    @Test
    @DisplayName("deliverNow → 慢通道超时经 orTimeout 隔离，不影响正常通道送达")
    void deliverNow_channelTimeout_isolatedAndOtherChannelDelivers() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor();
        ReminderChannel slowChannel = new ReminderChannel() {
            @Override
            public ChannelId id() {
                return ChannelId.WECHAT_SUBSCRIBE;
            }

            @Override
            public ChannelOutcome deliver(Reminder reminder) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                return new ChannelOutcome.Delivered(ChannelId.WECHAT_SUBSCRIBE);
            }
        };
        ReminderChannel fastChannel = new ReminderChannel() {
            @Override
            public ChannelId id() {
                return ChannelId.SSE;
            }

            @Override
            public ChannelOutcome deliver(Reminder reminder) {
                return new ChannelOutcome.Delivered(ChannelId.SSE);
            }
        };

        ReminderDelivery delivery = new ReminderDelivery(
            List.of(slowChannel, fastChannel),
            FIXED_CLOCK,
            executor,
            ReminderWindowPolicy.DEFAULT,
            Duration.ofMillis(80)
        );
        Reminder due = Reminder.forEvent(11L, 1L, "超时隔离日程", NOW.plusMinutes(15), 15, null, null)
            .orElseThrow();

        DeliveryReport report = delivery.deliverNow(due);

        assertThat(report.shouldMarkReminded()).isTrue();
        assertThat(report.outcomes()).anySatisfy(o -> {
            assertThat(o).isInstanceOf(ChannelOutcome.Failed.class);
            ChannelOutcome.Failed f = (ChannelOutcome.Failed) o;
            assertThat(f.channel()).isEqualTo(ChannelId.WECHAT_SUBSCRIBE);
            assertThat(f.retryable()).isTrue();
        });
        assertThat(report.outcomes()).contains(new ChannelOutcome.Delivered(ChannelId.SSE));
    }
}
