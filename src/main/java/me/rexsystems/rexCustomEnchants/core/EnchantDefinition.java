package me.rexsystems.rexCustomEnchants.core;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** A custom enchant as loaded from the enchants folder. */
public record EnchantDefinition(
        String id,
        String name,
        List<String> description,
        String rarity,
        int maxLevel,
        Set<ItemGroups.Group> groups,
        Set<String> conflicts,
        double weight,
        boolean enabled,
        boolean obtainable,
        Set<String> disabledWorlds,
        List<TriggerBlock> triggers
) {

    public boolean appliesTo(ItemGroups.Group group) {
        return group != null && groups.contains(group);
    }

    public boolean conflictsWith(String otherId) {
        return conflicts.contains(otherId.toLowerCase(Locale.ROOT));
    }

    public boolean has(Trigger trigger) {
        for (TriggerBlock block : triggers) {
            if (block.trigger() == trigger) {
                return true;
            }
        }
        return false;
    }

    /**
     * The description with {chance}, {cooldown} and {level} filled in for
     * {@code level}, using the first trigger.
     */
    public List<String> describe(int level) {
        TriggerBlock first = triggers.isEmpty() ? null : triggers.get(0);
        String chance = first == null ? "100" : Numbers.format(first.chanceAt(level));
        String cooldown = first == null ? "0" : Numbers.format(first.cooldownAt(level));
        return description.stream()
                .map(line -> line.replace("{chance}", chance)
                        .replace("{cooldown}", cooldown)
                        .replace("{level}", String.valueOf(level))
                        .replace("{max_level}", String.valueOf(maxLevel)))
                .toList();
    }
}
