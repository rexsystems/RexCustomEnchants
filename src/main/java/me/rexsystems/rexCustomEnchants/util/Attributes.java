package me.rexsystems.rexCustomEnchants.util;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;

/**
 * Looks attributes up by key, so the plugin works both before and after
 * 1.21.3 renamed them (generic.max_health became max_health).
 */
public final class Attributes {

    private static final Attribute MAX_HEALTH = find("max_health", "generic.max_health");

    private Attributes() {
    }

    private static Attribute find(String... keys) {
        for (String key : keys) {
            try {
                Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
                if (attribute != null) {
                    return attribute;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static double maxHealth(LivingEntity entity) {
        if (entity == null) {
            return 20;
        }
        if (MAX_HEALTH != null) {
            AttributeInstance instance = entity.getAttribute(MAX_HEALTH);
            if (instance != null) {
                return instance.getValue();
            }
        }
        return 20;
    }
}
