package com.dailyschedule.domain.pet;

import java.util.Locale;

/** 宠物商店物品分类。 */
public enum ShopItemType {
    FOOD,
    ACCESSORY;

    public static ShopItemType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("商店物品类型不能为空");
        }
        try {
            return ShopItemType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知的商店物品类型: " + raw);
        }
    }
}
