package me.rexsystems.rexCustomEnchants.core;

import java.util.Locale;

/** When an enchant's effects run. */
public enum Trigger {
    /** You hit an entity in melee with the enchanted weapon. */
    ATTACK(true),
    /** You are hit by an entity while wearing the enchanted armor (or holding the item). */
    DEFENSE(true),
    /** Your arrow, bolt or trident from the enchanted bow hits an entity. */
    BOW(true),
    /** You shoot the enchanted bow or crossbow. */
    SHOOT(false),
    /** You break a block with the enchanted tool. */
    MINING(false),
    /** You kill an entity with the enchanted weapon or bow. */
    KILL(false),
    /** You die while wearing the enchanted armor. */
    DEATH(false),
    /** You take fall damage while wearing it. */
    FALL(true),
    /** You take fire or lava damage while wearing it. */
    FIRE(true),
    /** You take explosion damage while wearing it. */
    EXPLOSION(true),
    /** You are hit by a projectile while wearing it. */
    PROJECTILE_DEFENSE(true),
    /** Runs every second while the item is worn (armor) or held (everything else). */
    PASSIVE(false),
    /** You catch something with the enchanted rod. */
    FISHING(false),
    /** The enchanted item is about to lose durability. */
    ITEM_DAMAGE(false),
    /** You start sneaking while wearing it. */
    SNEAK(false);

    private final boolean damage;

    Trigger(boolean damage) {
        this.damage = damage;
    }

    /** True when the trigger comes from a damage event, so {@code damage} can be read. */
    public boolean hasDamage() {
        return damage;
    }

    public boolean usesArmor() {
        return this == DEFENSE || this == DEATH || this == FALL || this == FIRE || this == EXPLOSION
                || this == PROJECTILE_DEFENSE || this == SNEAK;
    }

    public static Trigger parse(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return switch (name) {
            case "MELEE", "HIT" -> ATTACK;
            case "DEFEND", "DEFENCE", "HURT" -> DEFENSE;
            case "ARROW", "ARROW_HIT", "RANGED" -> BOW;
            case "MINE", "BREAK", "BLOCK_BREAK" -> MINING;
            case "HELD", "WEAR", "STATIC", "EFFECT_STATIC" -> PASSIVE;
            case "FISH" -> FISHING;
            case "DURABILITY" -> ITEM_DAMAGE;
            default -> {
                try {
                    yield valueOf(name);
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
        };
    }
}
