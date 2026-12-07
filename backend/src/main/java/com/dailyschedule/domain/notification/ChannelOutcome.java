package com.dailyschedule.domain.notification;

/** 单通道单次投递结果。 */
public sealed interface ChannelOutcome
    permits ChannelOutcome.Delivered, ChannelOutcome.Skipped, ChannelOutcome.Failed {

    ChannelId channel();

    record Delivered(ChannelId channel) implements ChannelOutcome {}

    record Skipped(ChannelId channel, SkipReason reason) implements ChannelOutcome {}

    record Failed(ChannelId channel, boolean retryable, String reason) implements ChannelOutcome {}

    enum SkipReason {
        NO_ACTIVE_SESSION,
        NO_SUBSCRIPTION,
        UNSUPPORTED_PAYLOAD
    }
}
