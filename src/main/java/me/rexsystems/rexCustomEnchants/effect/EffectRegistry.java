package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.core.EffectLine;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/** Every effect type by name. Other plugins add theirs through the API before or after a reload. */
public final class EffectRegistry {

    private final Map<String, EnchantEffect> effects = new ConcurrentHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();
    private final Logger logger;

    public EffectRegistry(Logger logger) {
        this.logger = logger;
        BuiltinEffects.register(this);
    }

    public void register(String type, EnchantEffect effect) {
        effects.put(type.toUpperCase(Locale.ROOT), effect);
    }

    public boolean has(String type) {
        return type != null && effects.containsKey(type.toUpperCase(Locale.ROOT));
    }

    public EnchantEffect get(String type) {
        return effects.get(type);
    }

    public Set<String> types() {
        return Collections.unmodifiableSet(new TreeMap<>(effects).keySet());
    }

    /** Logs a broken effect once instead of on every hit. */
    public void warnOnce(EnchantDefinition enchant, EffectLine line, String problem) {
        String key = (enchant == null ? "?" : enchant.id()) + "|" + line.raw();
        if (warned.add(key)) {
            logger.warning((enchant == null ? "" : enchant.id() + ": ") + "effect '" + line.raw() + "': " + problem);
        }
    }

    public void clearWarnings() {
        warned.clear();
    }
}
