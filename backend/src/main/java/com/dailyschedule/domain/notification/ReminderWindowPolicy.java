package com.dailyschedule.domain.notification;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 提醒扫描与非对称触发窗口策略（纯领域值对象）。
 * <p>默认前导容差 30s、滞后补发容差 120s，闭区间边界判定，且受 {@code lastRemindedAt < remindAt} 幂等约束。</p>
 */
public record ReminderWindowPolicy(
    Duration lookahead,
    Duration leadTolerance,
    Duration catchUpGrace
) {

    public static final ReminderWindowPolicy DEFAULT =
        new ReminderWindowPolicy(Duration.ofHours(1), Duration.ofSeconds(30), Duration.ofSeconds(120));

    public ReminderWindowPolicy {
        Objects.requireNonNull(lookahead, "lookahead 不能为空");
        Objects.requireNonNull(leadTolerance, "leadTolerance 不能为空");
        Objects.requireNonNull(catchUpGrace, "catchUpGrace 不能为空");
    }

    public record TimeWindow(LocalDateTime from, LocalDateTime to) {}

    public TimeWindow scanWindow(LocalDateTime now) {
        Objects.requireNonNull(now, "now 不能为空");
        // 向前延伸 catchUpGrace，确保 reminderMinutes=0 且处于补发窗内的事件仍可被扫描重试
        return new TimeWindow(now.minus(catchUpGrace), now.plus(lookahead));
    }

    /**
     * 判定提醒是否满足触发条件：
     * 1) 未对本次 remindAt 提醒过（lastRemindedAt == null || lastRemindedAt < remindAt）；
     * 2) remindAt 落在 [now - catchUpGrace, now + leadTolerance] 闭区间内；
     * 3) 若存在事件开始时间 scheduledAt，则当前时间未晚于 scheduledAt（或当 remindAt == scheduledAt 时受补发窗保护）。
     */
    public boolean isDue(Reminder reminder, LocalDateTime now) {
        Objects.requireNonNull(reminder, "reminder 不能为空");
        Objects.requireNonNull(now, "now 不能为空");
        LocalDateTime remindAt = reminder.remindAt();
        if (remindAt == null) {
            return false;
        }
        LocalDateTime last = reminder.lastRemindedAt();
        if (last != null && !last.isBefore(remindAt)) {
            return false;
        }
        LocalDateTime earliest = now.minus(catchUpGrace);
        LocalDateTime latest = now.plus(leadTolerance);
        if (remindAt.isBefore(earliest) || remindAt.isAfter(latest)) {
            return false;
        }
        if (reminder.payload() != null && reminder.payload().scheduledAt() != null) {
            LocalDateTime scheduledAt = reminder.payload().scheduledAt();
            if (remindAt.isBefore(scheduledAt) && now.isAfter(scheduledAt)) {
                return false;
            }
        }
        return true;
    }
}
