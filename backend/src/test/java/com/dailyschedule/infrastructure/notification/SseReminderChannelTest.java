package com.dailyschedule.infrastructure.notification;

import com.dailyschedule.domain.notification.ChannelId;
import com.dailyschedule.domain.notification.ChannelOutcome;
import com.dailyschedule.domain.notification.Reminder;
import com.dailyschedule.domain.notification.ReminderPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SseReminderChannelTest {

    private SseEmitterManager sseEmitterManager;
    private ObjectMapper objectMapper;
    private SseReminderChannel channel;

    @BeforeEach
    void setUp() {
        sseEmitterManager = mock(SseEmitterManager.class);
        objectMapper = Jackson2ObjectMapperBuilder.json()
            .modules(new JavaTimeModule())
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
        channel = new SseReminderChannel(sseEmitterManager, objectMapper);
    }

    @Test
    @DisplayName("正常推送兼容 v3.5.1 的提醒 JSON 并返回 Delivered")
    void send_eventPayload_emitsV351JsonAndDelivered() throws Exception {
        when(sseEmitterManager.sendToUser(eq(1L), anyString())).thenReturn(1);
        LocalDateTime start = LocalDateTime.of(2026, 5, 10, 9, 0, 0);
        Reminder reminder = Reminder.forEvent(42L, 1L, "团队周会", start, 15, null, null).orElseThrow();

        ChannelOutcome outcome = channel.deliver(reminder);

        assertThat(outcome).isEqualTo(new ChannelOutcome.Delivered(ChannelId.SSE));
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sseEmitterManager).sendToUser(eq(1L), captor.capture());

        JsonNode json = objectMapper.readTree(captor.getValue());
        assertThat(json.get("id").asLong()).isEqualTo(42L);
        assertThat(json.get("title").asText()).isEqualTo("团队周会");
        assertThat(json.get("startTime").asText()).isEqualTo("2026-05-10T09:00:00");
        assertThat(json.get("reminderMinutes").asInt()).isEqualTo(15);
    }

    @Test
    @DisplayName("特殊字符标题正确 JSON 转义")
    void send_specialChars_escapesJsonSafely() throws Exception {
        when(sseEmitterManager.sendToUser(eq(1L), anyString())).thenReturn(1);
        LocalDateTime start = LocalDateTime.of(2026, 5, 10, 9, 0);
        Reminder reminder = Reminder.forEvent(10L, 1L, "含\"引号\"与\\反斜杠\n换行", start, 5, null, null).orElseThrow();

        ChannelOutcome outcome = channel.deliver(reminder);

        assertThat(outcome).isInstanceOf(ChannelOutcome.Delivered.class);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sseEmitterManager).sendToUser(eq(1L), captor.capture());
        JsonNode json = objectMapper.readTree(captor.getValue());
        assertThat(json.get("title").asText()).isEqualTo("含\"引号\"与\\反斜杠\n换行");
    }

    @Test
    @DisplayName("reminderMinutes 为 null 时正常序列化不抛异常")
    void send_nullReminderMinutes_serializesSafely() throws Exception {
        when(sseEmitterManager.sendToUser(eq(1L), anyString())).thenReturn(1);
        LocalDateTime start = LocalDateTime.of(2026, 5, 10, 9, 0);
        Reminder reminder = new Reminder(
            "EVENT", "77", 1L,
            new ReminderPayload.EventReminderPayload(77L, "无提前分钟", start, null, null),
            start, null
        );

        ChannelOutcome outcome = channel.deliver(reminder);

        assertThat(outcome).isInstanceOf(ChannelOutcome.Delivered.class);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sseEmitterManager).sendToUser(eq(1L), captor.capture());
        JsonNode json = objectMapper.readTree(captor.getValue());
        assertThat(json.get("reminderMinutes").isNull()).isTrue();
    }

    @Test
    @DisplayName("无活跃 SSE 连接（返回 0）时返回 Skipped(NO_ACTIVE_SESSION)")
    void send_noActiveSession_returnsSkipped() {
        when(sseEmitterManager.sendToUser(eq(1L), anyString())).thenReturn(0);
        LocalDateTime start = LocalDateTime.of(2026, 5, 10, 9, 0);
        Reminder reminder = Reminder.forEvent(42L, 1L, "周会", start, 15, null, null).orElseThrow();

        ChannelOutcome outcome = channel.deliver(reminder);

        assertThat(outcome).isEqualTo(
            new ChannelOutcome.Skipped(ChannelId.SSE, ChannelOutcome.SkipReason.NO_ACTIVE_SESSION));
    }
}
