package com.dailyschedule.domain.notification;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 通用提醒消息（脱离具体实体依赖，供调度扫描与实时投递共用）。
 */
public record Reminder(
    String kind,
    String refId,
    Long userId,
    ReminderPayload payload,
    LocalDateTime remindAt,
    LocalDateTime lastRemindedAt
) {

    /**
     * 安全构造日程提醒；当 {@code reminderMinutes} 或 {@code startTime} 缺失时返回空。
     */
    public static Optional<Reminder> forEvent(
        Long eventId,
        Long userId,
        String title,
        LocalDateTime startTime,
        Integer reminderMinutes,
        LocalDateTime lastRemindedAt,
        String location
    ) {
        if (eventId == null || userId == null || startTime == null || reminderMinutes == null) {
            return Optional.empty();
        }
        return Optional.of(new Reminder(
            "EVENT",
            String.valueOf(eventId),
            userId,
            new ReminderPayload.EventReminderPayload(eventId, title, startTime, reminderMinutes, location),
            startTime.minusMinutes(reminderMinutes),
            lastRemindedAt
        ));
    }
}
