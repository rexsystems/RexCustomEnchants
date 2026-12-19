package me.rexsystems.rexCustomEnchants.core;

import java.util.List;

/** One trigger of an enchant with its chance, cooldown, conditions and effects. */
public record TriggerBlock(
        Trigger trigger,
        Expression chance,
        Expression cooldown,
        List<ConditionSpec> conditions,
        List<EffectLine> effects
) {

    /** Chance in percent at this level, from 0 to 100. */
    public double chanceAt(int level) {
        return Math.max(0, Math.min(100, chance.evaluate(level)));
    }

    /** Cooldown in seconds at this level. */
    public double cooldownAt(int level) {
        return Math.max(0, cooldown.evaluate(level));
    }
}
