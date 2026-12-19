package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.core.EffectLine;

/**
 * Code behind one effect type such as POTION or HEAL. Other plugins can add
 * their own through the API.
 */
@FunctionalInterface
public interface EnchantEffect {
    void run(EffectContext context, EffectLine line);
}
