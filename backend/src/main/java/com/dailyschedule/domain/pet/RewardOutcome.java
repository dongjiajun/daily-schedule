package com.dailyschedule.domain.pet;

/**
 * 幂等行为奖励结果：成功发放或静默跳过（无宠物 / 重复幂等键）。
 */
public sealed interface RewardOutcome permits RewardOutcome.Granted, RewardOutcome.Skipped {

    RewardSource source();

    default boolean isGranted() {
        return this instanceof Granted;
    }

    record Granted(
        RewardSource source,
        int coinChange,
        int experienceGain,
        int moodChange,
        int newCoins,
        int newExperience,
        int newMood
    ) implements RewardOutcome {}

    record Skipped(RewardSource source, SkipReason reason) implements RewardOutcome {}

    enum SkipReason {
        NO_PET,
        ALREADY_GRANTED
    }
}
