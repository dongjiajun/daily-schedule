package com.dailyschedule.infrastructure.notification;

import com.dailyschedule.domain.notification.ChannelId;
import com.dailyschedule.domain.notification.ChannelOutcome;
import com.dailyschedule.domain.notification.Reminder;
import com.dailyschedule.domain.notification.ReminderChannel;
import com.dailyschedule.domain.notification.ReminderPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 浏览器 SSE 提醒通道适配器（保持与 v3.5.1 {@code reminder} JSON 载荷完全兼容）。
 */
@Component
public class SseReminderChannel implements ReminderChannel {

    private static final Logger log = LoggerFactory.getLogger(SseReminderChannel.class);

    private final SseEmitterManager sseEmitterManager;
    private final ObjectMapper objectMapper;

    public SseReminderChannel(SseEmitterManager sseEmitterManager, ObjectMapper objectMapper) {
        this.sseEmitterManager = sseEmitterManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public ChannelId id() {
        return ChannelId.SSE;
    }

    @Override
    public ChannelOutcome deliver(Reminder reminder) {
        if (!(reminder.payload() instanceof ReminderPayload.EventReminderPayload event)) {
            return new ChannelOutcome.Skipped(id(), ChannelOutcome.SkipReason.UNSUPPORTED_PAYLOAD);
        }
        String payload = serialize(event);
        if (payload == null) {
            return new ChannelOutcome.Failed(id(), false, "SERIALIZATION_ERROR");
        }
        log.info("浏览器通知: 日程「{}」即将在 {} 开始", event.title(), event.startTime());
        int sent = sseEmitterManager.sendToUser(reminder.userId(), payload);
        if (sent > 0) {
            return new ChannelOutcome.Delivered(id());
        }
        return new ChannelOutcome.Skipped(id(), ChannelOutcome.SkipReason.NO_ACTIVE_SESSION);
    }

    private String serialize(ReminderPayload.EventReminderPayload event) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", event.eventId());
        payload.put("title", event.title());
        payload.put("startTime", event.startTime());
        payload.put("reminderMinutes", event.reminderMinutes());
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.error("提醒载荷序列化失败 id={}: {}", event.eventId(), e.getMessage(), e);
            return null;
        }
    }
}
