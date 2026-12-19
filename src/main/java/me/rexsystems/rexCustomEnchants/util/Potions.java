package me.rexsystems.rexCustomEnchants.util;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Map;

/** Finds potion effects by their modern name, with the old Bukkit names as aliases. */
public final class Potions {

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("slow", "slowness"),
            Map.entry("fast_digging", "haste"),
            Map.entry("slow_digging", "mining_fatigue"),
            Map.entry("increase_damage", "strength"),
            Map.entry("heal", "instant_health"),
            Map.entry("harm", "instant_damage"),
            Map.entry("jump", "jump_boost"),
            Map.entry("confusion", "nausea"),
            Map.entry("damage_resistance", "resistance"),
            Map.entry("swiftness", "speed"));

    private Potions() {
    }

    public static PotionEffectType find(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (name.startsWith("minecraft:")) {
            name = name.substring("minecraft:".length());
        }
        name = ALIASES.getOrDefault(name, name);
        try {
            return Registry.EFFECT.get(NamespacedKey.minecraft(name));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
