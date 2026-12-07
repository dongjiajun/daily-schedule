package com.dailyschedule.domain.notification;

import java.util.List;

/**
 * 一次提醒跨所有通道的投递汇总及 {@code markReminded} 门控判定。
 */
public record DeliveryReport(String refId, Long userId, List<ChannelOutcome> outcomes) {

    /**
     * 仅在以下任一条件成立时才允许标记已提醒：
     * 1) 至少 1 个通道实际送达（{@code Delivered}）；
     * 2) 无送达、存在 {@code Failed}、且既无可重试失败也无 {@code NO_ACTIVE_SESSION} 可恢复跳过（全为永久不可重试失败）。
     */
    public boolean shouldMarkReminded() {
        if (outcomes == null || outcomes.isEmpty()) {
            return false;
        }
        boolean anyDelivered = outcomes.stream().anyMatch(ChannelOutcome.Delivered.class::isInstance);
        if (anyDelivered) {
            return true;
        }
        boolean anyRetryableFailure = outcomes.stream()
            .anyMatch(o -> o instanceof ChannelOutcome.Failed f && f.retryable());
        boolean anyRecoverableSkip = outcomes.stream()
            .anyMatch(o -> o instanceof ChannelOutcome.Skipped s
                && s.reason() == ChannelOutcome.SkipReason.NO_ACTIVE_SESSION);
        boolean anyPermanentFailure = outcomes.stream()
            .anyMatch(o -> o instanceof ChannelOutcome.Failed f && !f.retryable());
        return anyPermanentFailure && !anyRetryableFailure && !anyRecoverableSkip;
    }
}
