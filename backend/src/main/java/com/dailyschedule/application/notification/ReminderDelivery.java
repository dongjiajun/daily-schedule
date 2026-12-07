package com.dailyschedule.application.notification;

import com.dailyschedule.domain.notification.ChannelOutcome;
import com.dailyschedule.domain.notification.DeliveryReport;
import com.dailyschedule.domain.notification.Reminder;
import com.dailyschedule.domain.notification.ReminderChannel;
import com.dailyschedule.domain.notification.ReminderWindowPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 多通道提醒投递编排模块（显式非事务，事务外并行扇出通道，仅在确认送达或永久不可重试失败时回调标记）。
 */
@Service
public class ReminderDelivery {

    private static final Logger log = LoggerFactory.getLogger(ReminderDelivery.class);
    private static final Duration DEFAULT_CHANNEL_TIMEOUT = Duration.ofSeconds(5);

    private final List<ReminderChannel> channels;
    private final Clock clock;
    private final AsyncTaskExecutor dispatchExecutor;
    private final ReminderWindowPolicy windowPolicy;
    private final Duration channelTimeout;

    @Autowired
    public ReminderDelivery(List<ReminderChannel> channels,
                            Clock clock,
                            @Qualifier("reminderDispatchExecutor") AsyncTaskExecutor dispatchExecutor) {
        this(channels, clock, dispatchExecutor, ReminderWindowPolicy.DEFAULT, DEFAULT_CHANNEL_TIMEOUT);
    }

    ReminderDelivery(List<ReminderChannel> channels,
                     Clock clock,
                     AsyncTaskExecutor dispatchExecutor,
                     ReminderWindowPolicy windowPolicy,
                     Duration channelTimeout) {
        this.channels = channels != null ? List.copyOf(channels) : List.of();
        this.clock = clock;
        this.dispatchExecutor = dispatchExecutor;
        this.windowPolicy = windowPolicy;
        this.channelTimeout = channelTimeout;
    }

    public record SweepSummary(int scanned, int eligible, int delivered, int deferred, int failed) {}

    public <T> SweepSummary deliverDue(
        Function<ReminderWindowPolicy.TimeWindow, List<T>> fetcher,
        Function<T, Optional<Reminder>> mapper,
        BiConsumer<T, LocalDateTime> onDelivered
    ) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<T> candidates = fetcher.apply(windowPolicy.scanWindow(now));
        if (candidates == null || candidates.isEmpty()) {
            return new SweepSummary(0, 0, 0, 0, 0);
        }

        int eligible = 0;
        int delivered = 0;
        int deferred = 0;
        int failed = 0;

        for (T candidate : candidates) {
            Optional<Reminder> mapped = mapper.apply(candidate);
            if (mapped.isEmpty()) {
                continue;
            }
            Reminder reminder = mapped.get();
            if (!windowPolicy.isDue(reminder, now)) {
                continue;
            }
            eligible++;

            DeliveryReport report = deliverNow(reminder);
            if (report.shouldMarkReminded()) {
                try {
                    onDelivered.accept(candidate, now);
                } catch (Exception e) {
                    log.error("标记提醒已完成失败 refId={}: {}", reminder.refId(), e.getMessage(), e);
                }
                if (report.outcomes().stream().anyMatch(ChannelOutcome.Delivered.class::isInstance)) {
                    delivered++;
                } else {
                    failed++;
                }
            } else {
                deferred++;
            }
        }
        return new SweepSummary(candidates.size(), eligible, delivered, deferred, failed);
    }

    public DeliveryReport deliverNow(Reminder reminder) {
        if (channels.isEmpty()) {
            return new DeliveryReport(reminder.refId(), reminder.userId(), List.of());
        }
        log.info("发送提醒: refId={} userId={}", reminder.refId(), reminder.userId());

        List<CompletableFuture<ChannelOutcome>> futures = channels.stream()
            .map(ch -> CompletableFuture
                .supplyAsync(() -> safeDeliver(ch, reminder), dispatchExecutor)
                .orTimeout(channelTimeout.toMillis(), TimeUnit.MILLISECONDS)
                .exceptionally(ex -> {
                    log.error("提醒通道 {} 异常/超时 refId={}: {}", ch.id(), reminder.refId(), ex.getMessage());
                    return new ChannelOutcome.Failed(ch.id(), true, ex.getMessage());
                }))
            .toList();

        List<ChannelOutcome> outcomes = new ArrayList<>(futures.size());
        for (CompletableFuture<ChannelOutcome> future : futures) {
            outcomes.add(future.join());
        }
        return new DeliveryReport(reminder.refId(), reminder.userId(), List.copyOf(outcomes));
    }

    private ChannelOutcome safeDeliver(ReminderChannel channel, Reminder reminder) {
        try {
            ChannelOutcome outcome = channel.deliver(reminder);
            return outcome != null
                ? outcome
                : new ChannelOutcome.Failed(channel.id(), true, "通道返回空结果");
        } catch (Exception e) {
            log.error("提醒通道 {} 执行异常 refId={}: {}", channel.id(), reminder.refId(), e.getMessage(), e);
            return new ChannelOutcome.Failed(channel.id(), true, e.getMessage());
        }
    }
}
