package com.dailyschedule.domain.pet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PetTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 8, 20, 10, 0);

    @Test
    @DisplayName("adopt → 初始属性完整、名称超长或空抛出 RuleViolation")
    void adopt_initializesAndValidatesName() {
        Pet pet = Pet.adopt(1L, PetSpecies.ORANGE_CAT, "大橘", NOW);
        assertThat(pet.getUserId()).isEqualTo(1L);
        assertThat(pet.getMood()).isEqualTo(100);
        assertThat(pet.getHunger()).isEqualTo(100);
        assertThat(pet.getCoins()).isEqualTo(100);
        assertThat(pet.getLevel()).isEqualTo(1);
        assertThat(pet.getLastInteractedAt()).isEqualTo(NOW);
        assertThat(pet.isValid()).isTrue();

        assertThatThrownBy(() -> Pet.adopt(1L, PetSpecies.SHIBA_INU, " ", NOW))
            .isInstanceOf(PetDomainException.RuleViolation.class);
        assertThatThrownBy(() -> Pet.adopt(1L, PetSpecies.SHIBA_INU, "a".repeat(31), NOW))
            .isInstanceOf(PetDomainException.RuleViolation.class);
    }

    @Test
    @DisplayName("applyReward / play → 心情钳制在 [0, 100]、更新时间与重算等级")
    void applyReward_clampsMoodBetween0And100() {
        Pet pet = Pet.adopt(1L, PetSpecies.ORANGE_CAT, "大橘", NOW);
        pet.setMood(95);
        pet.applyReward(RewardSource.EVENT_CANCELLED, NOW.plusMinutes(5));
        assertThat(pet.getMood()).isEqualTo(85);
        assertThat(pet.getLastInteractedAt()).isEqualTo(NOW.plusMinutes(5));

        pet.setMood(5);
        PetDelta delta = pet.applyReward(RewardSource.EVENT_CANCELLED, NOW.plusMinutes(10));
        assertThat(pet.getMood()).isEqualTo(0);
        assertThat(delta.newMood()).isEqualTo(0);

        pet.setMood(95);
        pet.setExperience(90);
        PetDelta played = pet.play(NOW.plusMinutes(15));
        assertThat(played.newMood()).isEqualTo(100);
        assertThat(played.newLevel()).isEqualTo(2);
        assertThat(pet.getMood()).isEqualTo(100);
        assertThat(pet.getLevel()).isEqualTo(2);
        assertThat(pet.getLastInteractedAt()).isEqualTo(NOW.plusMinutes(15));
    }

    @Test
    @DisplayName("feed / play / purchase / unequip 规则与非 FOOD/数量校验")
    void feedPlayPurchaseUnequip_rulesAndValidation() {
        Pet pet = Pet.adopt(1L, PetSpecies.ORANGE_CAT, "大橘", NOW);
        ShopItem food = new ShopItem(1L, "小鱼干", ShopItemType.FOOD, 10, 5, 20, 3);
        ShopItem hat = new ShopItem(2L, "巫师帽", ShopItemType.ACCESSORY, 40, 0, 0, 0);

        pet.setMood(80);
        pet.setHunger(60);
        PetDelta fed = pet.feed(food, NOW.plusMinutes(1));
        assertThat(fed.newCoins()).isEqualTo(90);
        assertThat(fed.newMood()).isEqualTo(85);
        assertThat(fed.newHunger()).isEqualTo(80);

        assertThatThrownBy(() -> pet.feed(hat, NOW.plusMinutes(2)))
            .isInstanceOf(PetDomainException.RuleViolation.class);

        assertThatThrownBy(() -> pet.purchase(hat, 2, NOW.plusMinutes(3)))
            .isInstanceOf(PetDomainException.RuleViolation.class);

        PurchaseOutcome bought = pet.purchase(hat, 1, NOW.plusMinutes(4));
        assertThat(bought.equippedAccessoryId()).isEqualTo(2L);
        assertThat(bought.newCoins()).isEqualTo(50);

        pet.unequip();
        assertThat(pet.getCurrentAccessory()).isNull();

        pet.setCoins(5);
        assertThatThrownBy(() -> pet.feed(food, NOW.plusMinutes(5)))
            .isInstanceOf(PetDomainException.RuleViolation.class);

        PetDelta played = pet.play(NOW.plusMinutes(6));
        assertThat(played.moodChange()).isEqualTo(25);
        assertThat(played.hungerChange()).isEqualTo(-10);
    }

    @Test
    @DisplayName("applyDecay 与 calculateLevel → 确定性时间衰减与等级封顶 50")
    void applyDecayAndCalculateLevel_deterministic() {
        Pet pet = Pet.adopt(1L, PetSpecies.SHIBA_INU, "柴犬", NOW);
        assertThat(pet.applyDecay(DecayPolicy.DEFAULT, NOW.plusSeconds(30))).isFalse();

        boolean changed = pet.applyDecay(DecayPolicy.DEFAULT, NOW.plusHours(4));
        assertThat(changed).isTrue();
        assertThat(pet.getMood()).isEqualTo(96);
        assertThat(pet.getHunger()).isEqualTo(94);
        assertThat(pet.getLastInteractedAt()).isEqualTo(NOW);

        pet.setMood(2);
        pet.setHunger(3);
        pet.applyDecay(new DecayPolicy(10.0, 10.0), NOW.plusHours(6));
        assertThat(pet.getMood()).isZero();
        assertThat(pet.getHunger()).isZero();

        assertThat(Pet.calculateLevel(-5)).isEqualTo(1);
        assertThat(Pet.calculateLevel(0)).isEqualTo(1);
        assertThat(Pet.calculateLevel(100)).isEqualTo(2);
        assertThat(Pet.calculateLevel(1_000_000)).isEqualTo(50);
    }
}
