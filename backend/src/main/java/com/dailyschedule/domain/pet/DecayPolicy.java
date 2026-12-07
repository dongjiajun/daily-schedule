package com.dailyschedule.domain.pet;

/**
 * 宠物心情与饱腹小时衰减策略（纯领域值对象）。
 */
public record DecayPolicy(double moodPerHour, double hungerPerHour) {

    public static final DecayPolicy DEFAULT = new DecayPolicy(1.0, 1.5);

    public DecayPolicy {
        if (!Double.isFinite(moodPerHour) || moodPerHour < 0) {
            throw new IllegalArgumentException("moodPerHour 必须为非负有限数字");
        }
        if (!Double.isFinite(hungerPerHour) || hungerPerHour < 0) {
            throw new IllegalArgumentException("hungerPerHour 必须为非负有限数字");
        }
    }
}
