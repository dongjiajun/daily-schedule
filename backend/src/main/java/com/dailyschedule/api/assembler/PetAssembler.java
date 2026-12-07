package com.dailyschedule.api.assembler;

import com.dailyschedule.api.generated.dto.InteractionResult;
import com.dailyschedule.api.generated.dto.PetProfile;
import com.dailyschedule.api.generated.dto.PurchaseResult;
import com.dailyschedule.api.generated.dto.RewardResult;
import com.dailyschedule.api.generated.dto.ShopItem;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PurchaseOutcome;
import com.dailyschedule.domain.pet.RewardOutcome;

public class PetAssembler {

    private PetAssembler() {}

    public static PetProfile toPetProfile(Pet pet) {
        if (pet == null) return null;
        return new PetProfile()
            .id(pet.getId())
            .species(pet.getSpecies() != null ? pet.getSpecies().name() : null)
            .name(pet.getName())
            .experience(pet.getExperience())
            .level(pet.getLevel())
            .mood(pet.getMood())
            .hunger(pet.getHunger())
            .coins(pet.getCoins())
            .currentAccessory(pet.getCurrentAccessory())
            .lastInteractedAt(pet.getLastInteractedAt())
            .createdAt(pet.getCreatedAt());
    }

    public static InteractionResult toInteractionResultDto(PetDelta delta) {
        if (delta == null) return null;
        return new InteractionResult()
            .moodChange(delta.moodChange())
            .hungerChange(delta.hungerChange())
            .experienceGain(delta.experienceGain())
            .coinChange(delta.coinChange())
            .newMood(delta.newMood())
            .newHunger(delta.newHunger())
            .newExperience(delta.newExperience())
            .newCoins(delta.newCoins());
    }

    public static ShopItem toShopItemDto(com.dailyschedule.domain.pet.ShopItem domain) {
        if (domain == null) return null;
        return new ShopItem()
            .id(domain.getId())
            .name(domain.getName())
            .type(domain.getType())
            .price(domain.getPrice())
            .effectMood(domain.getEffectMood())
            .effectHunger(domain.getEffectHunger())
            .effectExperience(domain.getEffectExperience());
    }

    public static PurchaseResult toPurchaseResultDto(PurchaseOutcome outcome) {
        if (outcome == null) return null;
        return new PurchaseResult()
            .success(true)
            .itemName(outcome.itemName())
            .quantity(outcome.quantity())
            .totalCost(outcome.totalCost())
            .newCoins(outcome.newCoins())
            .newMood(outcome.newMood())
            .newHunger(outcome.newHunger())
            .newExperience(outcome.newExperience())
            .equippedAccessoryId(outcome.equippedAccessoryId());
    }

    public static RewardResult toRewardResultDto(RewardOutcome outcome) {
        if (outcome == null) return null;
        return switch (outcome) {
            case RewardOutcome.Granted g -> new RewardResult()
                .granted(true)
                .coinChange(g.coinChange())
                .experienceGain(g.experienceGain())
                .moodChange(g.moodChange())
                .newCoins(g.newCoins())
                .newExperience(g.newExperience())
                .newMood(g.newMood());
            case RewardOutcome.Skipped s -> new RewardResult()
                .granted(false)
                .coinChange(0)
                .experienceGain(0)
                .moodChange(0);
        };
    }
}
