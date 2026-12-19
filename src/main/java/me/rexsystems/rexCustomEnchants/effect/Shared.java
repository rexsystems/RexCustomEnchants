package me.rexsystems.rexCustomEnchants.effect;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * State shared by every enchant that fires on one event: how damage changes,
 * what happens to drops, which extra blocks to break.
 */
public final class Shared {

    public double damageMultiplier = 1.0;
    /** What is left of the damage after reductions, multiplied together. */
    public double damageRemaining = 1.0;
    public double extraDamage = 0;
    public boolean cancel;

    public boolean telepathy;
    public boolean smelt;
    public boolean replant;
    public int dropMultiplier = 1;
    public double expMultiplier = 1.0;

    public final List<ItemStack> extraDrops = new ArrayList<>();
    public final Set<Block> extraBlocks = new LinkedHashSet<>();
    public final Set<PotionEffectType> passivePotions = new HashSet<>();

    public int volley;
    public boolean refundAmmo;

    public boolean changesDamage() {
        return damageMultiplier != 1.0 || damageRemaining != 1.0 || extraDamage != 0;
    }

    /** The new damage for {@code base}, kept within the configured limits. */
    public double apply(double base, double maxMultiplier, double maxReduction) {
        double multiplier = Math.max(0, Math.min(maxMultiplier, damageMultiplier));
        double remaining = Math.max(1.0 - maxReduction, Math.min(1.0, damageRemaining));
        return Math.max(0, (base * multiplier + extraDamage) * remaining);
    }

    public boolean hasDropChanges() {
        return telepathy || smelt || replant || dropMultiplier > 1 || !extraDrops.isEmpty();
    }
}
