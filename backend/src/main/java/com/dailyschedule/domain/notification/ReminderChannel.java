package com.dailyschedule.domain.notification;

/**
 * 多通道提醒投递端口（真实多适配器接缝：SSE + 未来 M2.1 微信订阅消息 + 测试替身）。
 */
public interface ReminderChannel {
    ChannelId id();

    /**
     * 执行单通道投递（不得处于活跃数据库事务中；预期失败应返回 {@link ChannelOutcome.Failed}）。
     */
    ChannelOutcome deliver(Reminder reminder);
}
