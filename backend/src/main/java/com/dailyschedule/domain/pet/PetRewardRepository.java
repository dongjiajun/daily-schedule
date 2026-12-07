package com.dailyschedule.domain.pet;

/**
 * 奖励发放记录端口：通过原子抢占 {@link #tryClaim(PetReward)} 支撑幂等发放（uk_reward_pet_source_ref）。
 */
public interface PetRewardRepository {
    boolean tryClaim(PetReward reward);
}
