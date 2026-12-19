package me.rexsystems.rexCustomEnchants.core;

import java.util.Map;
import java.util.function.Function;

/** Decides whether an enchant may go on an item, and at which level. */
public final class ApplyRules {

    public enum Result {
        OK, UPGRADE, DISABLED, WRONG_ITEM, TOO_HIGH, ALREADY_HAS, CONFLICT, NO_SLOTS
    }

    /**
     * @param resultLevel the level the item ends up with
     * @param conflictWith the enchant id it conflicts with, for messages
     */
    public record Check(Result result, int resultLevel, String conflictWith) {
        public boolean allowed() {
            return result == Result.OK || result == Result.UPGRADE;
        }

        /** True when this adds a new enchant (so it uses a slot). */
        public boolean usesSlot() {
            return result == Result.OK;
        }
    }

    private ApplyRules() {
    }

    /**
     * @param combineSameLevel when the item already has the enchant at the same level,
     *                         raise it by one (like the anvil does) instead of refusing
     */
    public static Check check(ItemGroups.Group group, Map<String, Integer> existing, EnchantDefinition definition,
                              int level, int maxSlots, boolean combineSameLevel,
                              Function<String, EnchantDefinition> lookup) {
        if (!definition.enabled()) {
            return new Check(Result.DISABLED, 0, null);
        }
        if (!definition.appliesTo(group)) {
            return new Check(Result.WRONG_ITEM, 0, null);
        }
        if (level < 1 || level > definition.maxLevel()) {
            return new Check(Result.TOO_HIGH, 0, null);
        }
        Integer current = existing.get(definition.id());
        if (current != null) {
            if (level > current) {
                return new Check(Result.UPGRADE, level, null);
            }
            if (level == current && combineSameLevel && current < definition.maxLevel()) {
                return new Check(Result.UPGRADE, current + 1, null);
            }
            return new Check(Result.ALREADY_HAS, current, null);
        }
        for (String other : existing.keySet()) {
            if (definition.conflictsWith(other)) {
                return new Check(Result.CONFLICT, 0, other);
            }
            EnchantDefinition otherDefinition = lookup.apply(other);
            if (otherDefinition != null && otherDefinition.conflictsWith(definition.id())) {
                return new Check(Result.CONFLICT, 0, other);
            }
        }
        if (countKnown(existing, lookup) >= maxSlots) {
            return new Check(Result.NO_SLOTS, 0, null);
        }
        return new Check(Result.OK, level, null);
    }

    /** Enchants removed from the config do not take a slot. */
    public static int countKnown(Map<String, Integer> existing, Function<String, EnchantDefinition> lookup) {
        int count = 0;
        for (String id : existing.keySet()) {
            if (lookup.apply(id) != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * Merges two items' enchants like the anvil: the higher level wins, equal
     * levels go up by one up to the maximum. Enchants that would conflict or
     * do not fit the item, or that would go past the slot limit, are left out.
     */
    public static Map<String, Integer> merge(ItemGroups.Group group, Map<String, Integer> left,
                                             Map<String, Integer> right, int maxSlots,
                                             Function<String, EnchantDefinition> lookup) {
        Map<String, Integer> result = new java.util.LinkedHashMap<>(left);
        for (Map.Entry<String, Integer> entry : right.entrySet()) {
            EnchantDefinition definition = lookup.apply(entry.getKey());
            if (definition == null) {
                continue;
            }
            Check check = check(group, result, definition, Math.min(entry.getValue(), definition.maxLevel()),
                    maxSlots, true, lookup);
            if (check.allowed()) {
                result.put(definition.id(), check.resultLevel());
            }
        }
        return result;
    }
}
