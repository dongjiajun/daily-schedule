package com.dailyschedule.domain.pet;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 宠物聚合根（纯 Java，无任何框架注解与隐藏系统时钟）。
 */
public class Pet {
    public static final int MAX_NAME_LENGTH = 30;
    private static final int INITIAL_MOOD = 100;
    private static final int INITIAL_HUNGER = 100;
    private static final int INITIAL_COINS = 100;
    private static final int PLAY_MOOD_GAIN = 25;
    private static final int PLAY_HUNGER_COST = -10;
    private static final int PLAY_EXP_GAIN = 15;

    private Long id;
    private Long userId;
    private PetSpecies species;
    private String name;
    private int experience;
    private int level;
    private int mood;
    private int hunger;
    private int coins;
    private Long currentAccessory;
    private LocalDateTime lastInteractedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Pet() {}

    /**
     * 领养新宠物并初始化基础属性与时间戳。
     */
    public static Pet adopt(Long userId, PetSpecies species, String name, LocalDateTime at) {
        Objects.requireNonNull(userId, "userId 不能为空");
        Objects.requireNonNull(at, "时间参数不能为空");
        if (species == null) {
            throw new PetDomainException.RuleViolation("宠物种类不能为空");
        }
        validateName(name);
        Pet pet = new Pet();
        pet.userId = userId;
        pet.species = species;
        pet.name = name;
        pet.mood = INITIAL_MOOD;
        pet.hunger = INITIAL_HUNGER;
        pet.coins = INITIAL_COINS;
        pet.experience = 0;
        pet.level = 1;
        pet.lastInteractedAt = at;
        return pet;
    }

    public boolean isValid() {
        return name != null && !name.isBlank()
            && name.length() <= MAX_NAME_LENGTH
            && species != null;
    }

    public void rename(String newName) {
        validateName(newName);
        this.name = newName;
    }

    /** 免费玩耍：+25 心情，-10 饱腹，+15 经验。 */
    public PetDelta play(LocalDateTime at) {
        Objects.requireNonNull(at, "时间参数不能为空");
        return applyDelta(PLAY_MOOD_GAIN, PLAY_HUNGER_COST, PLAY_EXP_GAIN, 0, at);
    }

    /** 喂食消耗专注币并应用食物效果；仅允许 {@link ShopItemType#FOOD}。 */
    public PetDelta feed(ShopItem food, LocalDateTime at) {
        Objects.requireNonNull(at, "时间参数不能为空");
        if (food == null || food.getItemType() != ShopItemType.FOOD) {
            throw new PetDomainException.RuleViolation("喂食仅支持食物类物品");
        }
        if (this.coins < food.getPrice()) {
            throw new PetDomainException.RuleViolation(
                "专注币不足，需要 " + food.getPrice() + "，当前 " + this.coins);
        }
        return applyDelta(
            food.getEffectMood(),
            food.getEffectHunger(),
            food.getEffectExperience(),
            -food.getPrice(),
            at
        );
    }

    /**
     * 购买商店物品：FOOD 按数量即时消费，ACCESSORY 限制数量为 1 并即时装备。
     */
    public PurchaseOutcome purchase(ShopItem item, int quantity, LocalDateTime at) {
        Objects.requireNonNull(item, "物品不能为空");
        Objects.requireNonNull(at, "时间参数不能为空");
        if (quantity < 1) {
            throw new PetDomainException.RuleViolation("购买数量至少为 1");
        }
        boolean isAccessory = item.getItemType() == ShopItemType.ACCESSORY;
        if (isAccessory && quantity != 1) {
            throw new PetDomainException.RuleViolation("配饰每次只能购买一件");
        }
        int totalCost = item.getPrice() * quantity;
        if (this.coins < totalCost) {
            throw new PetDomainException.RuleViolation(
                "专注币不足，需要 " + totalCost + "，当前 " + this.coins);
        }
        if (isAccessory) {
            this.currentAccessory = item.getId();
        }
        PetDelta delta = applyDelta(
            item.getEffectMood() * quantity,
            item.getEffectHunger() * quantity,
            item.getEffectExperience() * quantity,
            -totalCost,
            at
        );
        return new PurchaseOutcome(
            item.getName(),
            quantity,
            totalCost,
            delta.newCoins(),
            delta.newMood(),
            delta.newHunger(),
            delta.newExperience(),
            isAccessory ? item.getId() : null
        );
    }

    public void unequip() {
        this.currentAccessory = null;
    }

    /** 应用行为奖惩来源（钳制心情 [0, 100]、重算等级并推进互动时间）。 */
    public PetDelta applyReward(RewardSource source, LocalDateTime at) {
        Objects.requireNonNull(source, "奖励来源不能为空");
        Objects.requireNonNull(at, "时间参数不能为空");
        return applyDelta(source.getMoodChange(), 0, source.getExperienceGain(), source.getCoinChange(), at);
    }

    /**
     * 按衰减策略与上次互动时间计算衰减并钳制 >= 0；不刷新 {@code lastInteractedAt}。
     * @return 数值发生变化时返回 {@code true}
     */
    public boolean applyDecay(DecayPolicy policy, LocalDateTime now) {
        Objects.requireNonNull(policy, "衰减策略不能为空");
        Objects.requireNonNull(now, "时间参数不能为空");
        if (this.lastInteractedAt == null) {
            return false;
        }
        long elapsedMinutes = Duration.between(this.lastInteractedAt, now).toMinutes();
        if (elapsedMinutes < 1) {
            return false;
        }
        double hours = elapsedMinutes / 60.0;
        int moodDecay = (int) Math.floor(hours * policy.moodPerHour());
        int hungerDecay = (int) Math.floor(hours * policy.hungerPerHour());
        int nextMood = Math.max(0, this.mood - moodDecay);
        int nextHunger = Math.max(0, this.hunger - hungerDecay);
        boolean changed = nextMood != this.mood || nextHunger != this.hunger;
        this.mood = nextMood;
        this.hunger = nextHunger;
        return changed;
    }

    /** 等级公式: level = min(50, floor(sqrt(max(0, experience) / 100)) + 1) */
    public static int calculateLevel(int experience) {
        if (experience < 0) {
            return 1;
        }
        int level = (int) Math.floor(Math.sqrt(experience / 100.0)) + 1;
        return Math.min(50, level);
    }

    private PetDelta applyDelta(int moodDelta, int hungerDelta, int expDelta, int coinDelta, LocalDateTime at) {
        this.mood = clampStat(this.mood + moodDelta);
        this.hunger = clampStat(this.hunger + hungerDelta);
        this.experience = Math.max(0, this.experience + expDelta);
        this.coins = Math.max(0, this.coins + coinDelta);
        this.lastInteractedAt = at;
        this.level = calculateLevel(this.experience);
        return new PetDelta(
            moodDelta, hungerDelta, expDelta, coinDelta,
            this.mood, this.hunger, this.experience, this.coins, this.level
        );
    }

    private static int clampStat(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank() || name.length() > MAX_NAME_LENGTH) {
            throw new PetDomainException.RuleViolation("宠物名称不合法：不能为空且不超过30字符");
        }
    }

    // Getters and setters (for persistence mapping)
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public PetSpecies getSpecies() { return species; }
    public void setSpecies(PetSpecies species) { this.species = species; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getExperience() { return experience; }
    public void setExperience(int experience) { this.experience = experience; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getMood() { return mood; }
    public void setMood(int mood) { this.mood = mood; }
    public int getHunger() { return hunger; }
    public void setHunger(int hunger) { this.hunger = hunger; }
    public int getCoins() { return coins; }
    public void setCoins(int coins) { this.coins = coins; }
    public Long getCurrentAccessory() { return currentAccessory; }
    public void setCurrentAccessory(Long currentAccessory) { this.currentAccessory = currentAccessory; }
    public LocalDateTime getLastInteractedAt() { return lastInteractedAt; }
    public void setLastInteractedAt(LocalDateTime lastInteractedAt) { this.lastInteractedAt = lastInteractedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
