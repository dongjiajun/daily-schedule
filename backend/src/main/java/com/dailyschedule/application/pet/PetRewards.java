package com.dailyschedule.application.pet;

import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PetRepository;
import com.dailyschedule.domain.pet.PetReward;
import com.dailyschedule.domain.pet.PetRewardRepository;
import com.dailyschedule.domain.pet.RewardOutcome;
import com.dailyschedule.domain.pet.RewardSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 跨模块宠物行为奖惩深模块（显式 {@code userId}、原子抢占幂等、无宠物/重复键不阻断调用方事务）。
 */
@Service
public class PetRewards {

    private final PetRepository petRepository;
    private final PetRewardRepository rewardRepository;
    private final Clock clock;

    public PetRewards(PetRepository petRepository, PetRewardRepository rewardRepository, Clock clock) {
        this.petRepository = petRepository;
        this.rewardRepository = rewardRepository;
        this.clock = clock;
    }

    @Transactional
    public RewardOutcome onEventCompleted(Long userId, Long eventId) {
        return doGrant(userId, RewardSource.EVENT_COMPLETED, String.valueOf(eventId));
    }

    @Transactional
    public RewardOutcome onEventCancelled(Long userId, Long eventId) {
        return doGrant(userId, RewardSource.EVENT_CANCELLED, String.valueOf(eventId));
    }

    @Transactional
    public RewardOutcome onTaskCompleted(Long userId, Long taskId) {
        return doGrant(userId, RewardSource.TASK_COMPLETED, String.valueOf(taskId));
    }

    @Transactional
    public RewardOutcome grant(Long userId, RewardSource source, String refId) {
        return doGrant(userId, source, refId);
    }

    private RewardOutcome doGrant(Long userId, RewardSource source, String refId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        Objects.requireNonNull(source, "source 不能为空");
        if (refId == null || refId.isBlank() || refId.length() > 64) {
            throw new IllegalArgumentException("refId 不能为空且长度不能超过 64");
        }
        Pet pet = petRepository.findByUserId(userId).orElse(null);
        if (pet == null) {
            return new RewardOutcome.Skipped(source, RewardOutcome.SkipReason.NO_PET);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        boolean claimed = rewardRepository.tryClaim(PetReward.of(pet.getId(), source, refId, now));
        if (!claimed) {
            return new RewardOutcome.Skipped(source, RewardOutcome.SkipReason.ALREADY_GRANTED);
        }
        PetDelta delta = pet.applyReward(source, now);
        petRepository.save(pet);
        return new RewardOutcome.Granted(
            source,
            delta.coinChange(),
            delta.experienceGain(),
            delta.moodChange(),
            delta.newCoins(),
            delta.newExperience(),
            delta.newMood()
        );
    }
}
