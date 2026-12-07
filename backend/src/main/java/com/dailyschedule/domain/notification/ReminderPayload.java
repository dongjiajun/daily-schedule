package com.dailyschedule.domain.notification;

import java.time.LocalDateTime;

/**
 * 通道无关的提醒业务载荷（可随 Phase 2 扩展 Habit/Focus 载荷）。
 */
public sealed interface ReminderPayload permits ReminderPayload.EventReminderPayload {

    String title();

    LocalDateTime scheduledAt();

    record EventReminderPayload(
        Long eventId,
        String title,
        LocalDateTime startTime,
        Integer reminderMinutes,
        String location
    ) implements ReminderPayload {
        @Override
        public LocalDateTime scheduledAt() {
            return startTime;
        }
    }
}
