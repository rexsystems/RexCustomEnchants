package me.rexsystems.rexCustomEnchants.core;

/**
 * A rarity tier such as common or legendary. {@code order} sorts tiers from
 * common (low) to rare (high).
 */
public record Rarity(
        String id,
        String name,
        String color,
        int order,
        double weight,
        int successMin,
        int successMax,
        int destroyMin,
        int destroyMax,
        int dustMin,
        int dustMax,
        double enchanterCost,
        double alchemistCost,
        int tinkererExp,
        String material,
        int customModelData
) {

    public Rarity {
        successMin = clampPercent(successMin);
        successMax = Math.max(successMin, clampPercent(successMax));
        destroyMin = clampPercent(destroyMin);
        destroyMax = Math.max(destroyMin, clampPercent(destroyMax));
        dustMin = clampPercent(dustMin);
        dustMax = Math.max(dustMin, clampPercent(dustMax));
        weight = Math.max(0, weight);
    }

    public static int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }

    /** The colored rarity name, for example {@code <aqua>Rare}. */
    public String display() {
        return color + name;
    }
}
