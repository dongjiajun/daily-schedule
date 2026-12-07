package com.dailyschedule.api.assembler;

import com.dailyschedule.api.generated.dto.InteractionResult;
import com.dailyschedule.api.generated.dto.PetProfile;
import com.dailyschedule.api.generated.dto.PurchaseResult;
import com.dailyschedule.api.generated.dto.RewardResult;
import com.dailyschedule.api.generated.dto.ShopItem;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PetSpecies;
import com.dailyschedule.domain.pet.PurchaseOutcome;
import com.dailyschedule.domain.pet.RewardOutcome;
import com.dailyschedule.domain.pet.RewardSource;
import com.dailyschedule.domain.pet.ShopItemType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PetAssemblerTest {

    @Test
    @DisplayName("toPetProfile → 正确转换所有字段")
    void toPetProfile_convertsAllFields() {
        Pet pet = new Pet();
        pet.setId(1L);
        pet.setSpecies(PetSpecies.ORANGE_CAT);
        pet.setName("大橘");
        pet.setExperience(500);
        pet.setLevel(3);
        pet.setMood(75);
        pet.setHunger(60);
        pet.setCoins(150);
        pet.setCurrentAccessory(7L);
        pet.setLastInteractedAt(LocalDateTime.of(2026, 7, 21, 10, 0));
        pet.setCreatedAt(LocalDateTime.of(2026, 7, 1, 12, 0));

        PetProfile profile = PetAssembler.toPetProfile(pet);

        assertThat(profile.getId()).isEqualTo(1L);
        assertThat(profile.getSpecies()).isEqualTo("ORANGE_CAT");
        assertThat(profile.getName()).isEqualTo("大橘");
        assertThat(profile.getExperience()).isEqualTo(500);
        assertThat(profile.getLevel()).isEqualTo(3);
        assertThat(profile.getMood()).isEqualTo(75);
        assertThat(profile.getHunger()).isEqualTo(60);
        assertThat(profile.getCoins()).isEqualTo(150);
        assertThat(profile.getCurrentAccessory()).isEqualTo(7L);
    }

    @Test
    @DisplayName("toPetProfile → null → null")
    void toPetProfile_null_returnsNull() {
        assertThat(PetAssembler.toPetProfile(null)).isNull();
    }

    @Test
    @DisplayName("toInteractionResultDto → 正确转换 PetDelta")
    void toInteractionResultDto_convertsCorrectly() {
        PetDelta delta = new PetDelta(10, 20, 5, -10, 90, 80, 105, 90, 2);

        InteractionResult dto = PetAssembler.toInteractionResultDto(delta);

        assertThat(dto.getMoodChange()).isEqualTo(10);
        assertThat(dto.getHungerChange()).isEqualTo(20);
        assertThat(dto.getExperienceGain()).isEqualTo(5);
        assertThat(dto.getCoinChange()).isEqualTo(-10);
        assertThat(dto.getNewMood()).isEqualTo(90);
        assertThat(dto.getNewHunger()).isEqualTo(80);
        assertThat(dto.getNewExperience()).isEqualTo(105);
        assertThat(dto.getNewCoins()).isEqualTo(90);
        assertThat(PetAssembler.toInteractionResultDto(null)).isNull();
    }

    @Test
    @DisplayName("toShopItemDto → 正确转换")
    void toShopItemDto_convertsCorrectly() {
        com.dailyschedule.domain.pet.ShopItem domain = new com.dailyschedule.domain.pet.ShopItem();
        domain.setId(1L);
        domain.setName("小鱼干");
        domain.setItemType(ShopItemType.FOOD);
        domain.setPrice(10);
        domain.setEffectMood(5);
        domain.setEffectHunger(20);
        domain.setEffectExperience(3);

        ShopItem dto = PetAssembler.toShopItemDto(domain);

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getName()).isEqualTo("小鱼干");
        assertThat(dto.getType()).isEqualTo("FOOD");
        assertThat(dto.getPrice()).isEqualTo(10);
        assertThat(dto.getEffectMood()).isEqualTo(5);
        assertThat(dto.getEffectHunger()).isEqualTo(20);
        assertThat(dto.getEffectExperience()).isEqualTo(3);
    }

    @Test
    @DisplayName("toPurchaseResultDto → 正确转换 PurchaseOutcome")
    void toPurchaseResultDto_convertsCorrectly() {
        PurchaseOutcome outcome = new PurchaseOutcome("小鱼干", 2, 20, 80, 85, 90, 110, null);

        PurchaseResult dto = PetAssembler.toPurchaseResultDto(outcome);

        assertThat(dto.getSuccess()).isTrue();
        assertThat(dto.getItemName()).isEqualTo("小鱼干");
        assertThat(dto.getQuantity()).isEqualTo(2);
        assertThat(dto.getTotalCost()).isEqualTo(20);
        assertThat(dto.getNewCoins()).isEqualTo(80);
        assertThat(dto.getNewMood()).isEqualTo(85);
        assertThat(dto.getNewHunger()).isEqualTo(90);
        assertThat(dto.getNewExperience()).isEqualTo(110);
        assertThat(dto.getEquippedAccessoryId()).isNull();
        assertThat(PetAssembler.toPurchaseResultDto(null)).isNull();
    }

    @Test
    @DisplayName("toRewardResultDto → Granted 与 Skipped 分支映射正确")
    void toRewardResultDto_mapsGrantedAndSkipped() {
        RewardResult granted = PetAssembler.toRewardResultDto(
            new RewardOutcome.Granted(RewardSource.EVENT_COMPLETED, 10, 15, 5, 110, 215, 85)
        );
        assertThat(granted.getGranted()).isTrue();
        assertThat(granted.getCoinChange()).isEqualTo(10);
        assertThat(granted.getExperienceGain()).isEqualTo(15);
        assertThat(granted.getMoodChange()).isEqualTo(5);
        assertThat(granted.getNewCoins()).isEqualTo(110);
        assertThat(granted.getNewExperience()).isEqualTo(215);
        assertThat(granted.getNewMood()).isEqualTo(85);

        RewardResult skipped = PetAssembler.toRewardResultDto(
            new RewardOutcome.Skipped(RewardSource.TASK_COMPLETED, RewardOutcome.SkipReason.ALREADY_GRANTED)
        );
        assertThat(skipped.getGranted()).isFalse();
        assertThat(skipped.getCoinChange()).isZero();
        assertThat(skipped.getExperienceGain()).isZero();
        assertThat(skipped.getMoodChange()).isZero();
        assertThat(PetAssembler.toRewardResultDto(null)).isNull();
    }
}
