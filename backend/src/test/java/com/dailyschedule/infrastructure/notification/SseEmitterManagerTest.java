package com.dailyschedule.infrastructure.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SseEmitterManagerTest {

    private SseEmitterManager manager;

    @BeforeEach
    void setUp() {
        manager = new SseEmitterManager();
    }

    @Test
    @DisplayName("register：成功返回 SseEmitter 且活跃计数递增")
    void register_incrementsActiveCount() {
        SseEmitter emitter = manager.register(1L);
        assertThat(emitter).isNotNull();
        assertThat(manager.getActiveCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("多 emitter 按用户隔离并返回实际送达数量")
    void registerAndSend_isolatesUsersAndCountsDelivered() throws Exception {
        SseEmitter a1 = mock(SseEmitter.class);
        SseEmitter a2 = mock(SseEmitter.class);
        SseEmitter b = mock(SseEmitter.class);
        injectEmitters(manager, 1L, List.of(a1, a2));
        injectEmitters(manager, 2L, List.of(b));

        int delivered = manager.sendToUser(1L, "{\"id\":1}");

        assertThat(delivered).isEqualTo(2);
        verify(a1).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        verify(a2).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        verify(b, org.mockito.Mockito.never()).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    @DisplayName("IOException 自动移除失败 emitter 并返回其余成功送达数")
    void sendToUser_ioException_removesDeadEmitterAndReturnsSuccessCount() throws Exception {
        SseEmitter ok = mock(SseEmitter.class);
        SseEmitter bad = mock(SseEmitter.class);
        doThrow(new IOException("boom")).when(bad).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        injectEmitters(manager, 1L, List.of(ok, bad));
        assertThat(manager.getActiveCount()).isEqualTo(2);

        int delivered = manager.sendToUser(1L, "payload");

        assertThat(delivered).isEqualTo(1);
        verify(ok).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        assertThat(manager.getActiveCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("未知用户无 emitter 时返回 0 且不抛异常")
    void sendToUser_unknownUser_returnsZero() {
        int delivered = manager.sendToUser(999L, "payload");
        assertThat(delivered).isZero();
        assertThat(manager.getActiveCount()).isZero();
    }

    @Test
    @DisplayName("sendHeartbeat：向健康连接推送并清理 IOException 失效连接")
    void sendHeartbeat_broadcastsAndCleansDeadEmitters() throws Exception {
        SseEmitter ok = mock(SseEmitter.class);
        SseEmitter bad = mock(SseEmitter.class);
        doThrow(new IOException("broken pipe"))
            .when(bad)
            .send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        injectEmitters(manager, 1L, List.of(ok));
        injectEmitters(manager, 2L, List.of(bad));

        manager.sendHeartbeat();

        verify(ok).send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        assertThat(manager.getActiveCount()).isEqualTo(1);
    }

    @SuppressWarnings("unchecked")
    private static void injectEmitters(SseEmitterManager manager, Long userId, List<SseEmitter> emitters) {
        try {
            Field f = SseEmitterManager.class.getDeclaredField("userEmitters");
            f.setAccessible(true);
            Map<Long, CopyOnWriteArrayList<SseEmitter>> map = (Map<Long, CopyOnWriteArrayList<SseEmitter>>) f.get(manager);
            map.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).addAll(emitters);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
