package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EffectLine;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Expression;
import me.rexsystems.rexCustomEnchants.core.ExpressionException;
import me.rexsystems.rexCustomEnchants.core.TargetSpec;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.util.Attributes;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.Event;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Everything an effect needs to know about the moment an enchant fired. */
public final class EffectContext {

    private static final Map<String, Expression> EXPRESSIONS = new ConcurrentHashMap<>();

    public final RexCustomEnchants plugin;
    public final Trigger trigger;
    /** The player who has the enchant. */
    public final Player player;
    public final Shared shared;

    /** The entity that was hit or killed (for DEFENSE triggers, the player). */
    public LivingEntity victim;
    /** Whoever hit the player, for DEFENSE triggers. */
    public Entity attacker;
    public Event event;
    public Block block;
    public Projectile projectile;
    public double damage;

    // Set for each enchant as it fires.
    public ItemStack item;
    public EquipmentSlot slot;
    public EnchantDefinition enchant;
    public int level;

    public EffectContext(RexCustomEnchants plugin, Trigger trigger, Player player, Shared shared) {
        this.plugin = plugin;
        this.trigger = trigger;
        this.player = player;
        this.shared = shared;
    }

    /** Variables an expression can read right now. */
    public Map<String, Double> variables() {
        Map<String, Double> vars = new HashMap<>();
        vars.put("level", (double) level);
        vars.put("damage", damage);
        vars.put("health", player.getHealth());
        vars.put("max_health", Attributes.maxHealth(player));
        LivingEntity other = otherParty();
        vars.put("target_health", other == null ? 0 : other.getHealth());
        vars.put("target_max_health", other == null ? 0 : Attributes.maxHealth(other));
        vars.put("distance", other == null || !other.getWorld().equals(player.getWorld()) ? 0
                : other.getLocation().distance(player.getLocation()));
        return vars;
    }

    /** The entity on the other side of the event: the victim, or the attacker in defense. */
    public LivingEntity otherParty() {
        if (victim != null && victim != player) {
            return victim;
        }
        if (attacker instanceof LivingEntity living) {
            return living;
        }
        if (attacker instanceof Projectile p && p.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }
        return null;
    }

    /** Reads argument {@code index} as a number or expression, or {@code fallback} when missing. */
    public double number(EffectLine line, int index, double fallback) {
        String raw = line.arg(index, null);
        if (raw == null) {
            return fallback;
        }
        try {
            Expression expression = EXPRESSIONS.computeIfAbsent(raw, Expression::parse);
            double value = expression.evaluate(variables());
            return Double.isFinite(value) ? value : fallback;
        } catch (ExpressionException e) {
            return fallback;
        }
    }

    public int integer(EffectLine line, int index, int fallback) {
        return (int) Math.round(number(line, index, fallback));
    }

    /** Fills {player}, {victim}, {level}, {enchant} and {damage} into text from an effect. */
    public String placeholders(String text) {
        LivingEntity other = otherParty();
        return text.replace("{player}", player.getName())
                .replace("{victim}", other == null ? "" : other.getName())
                .replace("{level}", String.valueOf(level))
                .replace("{enchant}", enchant == null ? "" : enchant.name())
                .replace("{damage}", me.rexsystems.rexCustomEnchants.core.Numbers.format(damage));
    }

    /** Resolves the line's target, or {@code fallback} when the line has none. */
    public List<LivingEntity> targets(EffectLine line, TargetSpec.Kind fallback) {
        TargetSpec spec = line.target() != null ? line.target() : new TargetSpec(fallback, 3);
        return switch (spec.kind()) {
            case SELF -> List.of(player);
            case VICTIM -> victim == null ? List.of() : List.of(victim);
            case ATTACKER -> {
                LivingEntity living = attackerLiving();
                yield living == null ? List.of() : List.of(living);
            }
            case NEARBY -> nearby(spec.radius());
        };
    }

    public LivingEntity attackerLiving() {
        if (attacker instanceof LivingEntity living) {
            return living;
        }
        if (attacker instanceof Projectile p && p.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }
        return null;
    }

    /** Where the effect happens: the victim, the block, or the player. */
    public Location location(EffectLine line) {
        List<LivingEntity> targets = line.target() == null ? List.of() : targets(line, TargetSpec.Kind.SELF);
        if (!targets.isEmpty()) {
            return targets.get(0).getLocation();
        }
        if (block != null) {
            return block.getLocation().add(0.5, 0.5, 0.5);
        }
        if (victim != null) {
            return victim.getLocation();
        }
        return player.getLocation();
    }

    private List<LivingEntity> nearby(double radius) {
        Location center = victim != null ? victim.getLocation() : player.getLocation();
        if (center.getWorld() == null) {
            return Collections.emptyList();
        }
        List<LivingEntity> out = new ArrayList<>();
        for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living) || entity == player || living.isDead()) {
                continue;
            }
            if (entity instanceof Player other) {
                if (!plugin.settings().nearbyHitsPlayers || other.getGameMode() == org.bukkit.GameMode.SPECTATOR
                        || other.getGameMode() == org.bukkit.GameMode.CREATIVE) {
                    continue;
                }
            }
            if (plugin.settings().nearbySkipsFriendly && (entity instanceof ArmorStand
                    || entity instanceof AbstractVillager
                    || (entity instanceof Tameable tame && tame.isTamed()))) {
                continue;
            }
            out.add(living);
        }
        return out;
    }
}
