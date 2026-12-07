package com.dailyschedule.domain.pet;

/** 互动或状态迁移后的不可变数值快照与变化量。 */
public record PetDelta(
    int moodChange,
    int hungerChange,
    int experienceGain,
    int coinChange,
    int newMood,
    int newHunger,
    int newExperience,
    int newCoins,
    int newLevel
) {}
