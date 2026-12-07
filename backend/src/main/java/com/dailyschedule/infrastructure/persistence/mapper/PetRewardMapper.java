package com.dailyschedule.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dailyschedule.infrastructure.persistence.po.PetRewardPO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PetRewardMapper extends BaseMapper<PetRewardPO> {

    @Insert("INSERT IGNORE INTO pet_rewards (pet_id, source, ref_id, coin_change, experience_gain, mood_change, created_at) " +
        "VALUES (#{petId}, #{source}, #{refId}, #{coinChange}, #{experienceGain}, #{moodChange}, #{createdAt})")
    int insertIgnore(PetRewardPO po);
}
