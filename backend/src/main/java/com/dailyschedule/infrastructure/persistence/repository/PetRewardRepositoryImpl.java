package com.dailyschedule.infrastructure.persistence.repository;

import com.dailyschedule.domain.pet.PetReward;
import com.dailyschedule.domain.pet.PetRewardRepository;
import com.dailyschedule.infrastructure.persistence.mapper.PetRewardMapper;
import com.dailyschedule.infrastructure.persistence.po.PetRewardPO;
import org.springframework.stereotype.Repository;

import java.util.Objects;

@Repository
public class PetRewardRepositoryImpl implements PetRewardRepository {

    private final PetRewardMapper rewardMapper;

    public PetRewardRepositoryImpl(PetRewardMapper rewardMapper) {
        this.rewardMapper = rewardMapper;
    }

    @Override
    public boolean tryClaim(PetReward reward) {
        PetRewardPO po = new PetRewardPO();
        po.setPetId(reward.getPetId());
        po.setSource(reward.getSource() != null ? reward.getSource().name() : null);
        po.setRefId(reward.getRefId());
        po.setCoinChange(reward.getCoinChange());
        po.setExperienceGain(reward.getExperienceGain());
        po.setMoodChange(reward.getMoodChange());
        po.setCreatedAt(Objects.requireNonNull(reward.getCreatedAt(), "createdAt 不能为空"));
        return rewardMapper.insertIgnore(po) > 0;
    }
}
