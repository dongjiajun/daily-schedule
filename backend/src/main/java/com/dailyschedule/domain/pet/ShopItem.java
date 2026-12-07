package com.dailyschedule.domain.pet;

public class ShopItem {
    private Long id;
    private String name;
    private ShopItemType itemType;
    private int price;
    private int effectMood;
    private int effectHunger;
    private int effectExperience;

    public ShopItem() {}

    public ShopItem(Long id, String name, ShopItemType itemType, int price,
                    int effectMood, int effectHunger, int effectExperience) {
        this.id = id;
        this.name = name;
        this.itemType = itemType;
        this.price = price;
        this.effectMood = effectMood;
        this.effectHunger = effectHunger;
        this.effectExperience = effectExperience;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ShopItemType getItemType() { return itemType; }
    public void setItemType(ShopItemType itemType) { this.itemType = itemType; }

    /** 兼容字符串视角读取类型名。 */
    public String getType() { return itemType != null ? itemType.name() : null; }
    public void setType(String type) { this.itemType = type != null ? ShopItemType.fromString(type) : null; }

    public int getPrice() { return price; }
    public void setPrice(int price) { this.price = price; }
    public int getEffectMood() { return effectMood; }
    public void setEffectMood(int effectMood) { this.effectMood = effectMood; }
    public int getEffectHunger() { return effectHunger; }
    public void setEffectHunger(int effectHunger) { this.effectHunger = effectHunger; }
    public int getEffectExperience() { return effectExperience; }
    public void setEffectExperience(int effectExperience) { this.effectExperience = effectExperience; }
}
