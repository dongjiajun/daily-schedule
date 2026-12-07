package com.dailyschedule.domain.pet;

/** 商店购买结果（不可变值对象）。 */
public record PurchaseOutcome(
    String itemName,
    int quantity,
    int totalCost,
    int newCoins,
    int newMood,
    int newHunger,
    int newExperience,
    Long equippedAccessoryId
) {}
