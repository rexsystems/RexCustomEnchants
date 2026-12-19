package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.core.ConditionSpec;
import me.rexsystems.rexCustomEnchants.util.Attributes;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Checks the conditions of a trigger against what is happening. */
final class ConditionChecker {

    private static final Set<String> UNDEAD = Set.of("ZOMBIE", "ZOMBIE_VILLAGER", "HUSK", "DROWNED", "SKELETON",
            "STRAY", "WITHER_SKELETON", "WITHER", "PHANTOM", "ZOMBIFIED_PIGLIN", "ZOGLIN", "SKELETON_HORSE",
            "ZOMBIE_HORSE", "BOGGED", "PARCHED", "CAMEL_HUSK", "ZOMBIE_NAUTILUS");

    private ConditionChecker() {
    }

    static boolean all(List<ConditionSpec> conditions, EffectContext ctx) {
        for (ConditionSpec condition : conditions) {
            if (check(condition, ctx) == condition.negated()) {
                return false;
            }
        }
        return true;
    }

    private static boolean check(ConditionSpec c, EffectContext ctx) {
        Player player = ctx.player;
        LivingEntity other = ctx.otherParty();
        return switch (c.type()) {
            case "TARGET_IS" -> other != null && targetIs(c, other);
            case "HEALTH_BELOW" -> percent(player) < c.number();
            case "HEALTH_ABOVE" -> percent(player) > c.number();
            case "TARGET_HEALTH_BELOW" -> other != null && percent(other) < c.number();
            case "TARGET_HEALTH_ABOVE" -> other != null && percent(other) > c.number();
            case "SNEAKING" -> player.isSneaking();
            case "IN_WATER" -> player.isInWater();
            case "ON_GROUND" -> player.isOnGround();
            case "BLOCKING" -> player.isBlocking();
            case "BURNING" -> player.getFireTicks() > 0;
            case "TARGET_BURNING" -> other != null && other.getFireTicks() > 0;
            case "DAY" -> isDay(player.getWorld());
            case "NIGHT" -> !isDay(player.getWorld());
            case "RAINING" -> player.getWorld().hasStorm();
            case "WORLD" -> c.matchesAny(player.getWorld().getName());
            case "BIOME" -> c.matchesAny(player.getLocation().getBlock().getBiome().getKey().getKey());
            case "BLOCK" -> ctx.block != null && c.matchesAny(blockType(ctx.block));
            case "DISTANCE_ABOVE" -> other != null && distance(player, other) > c.number();
            case "DISTANCE_BELOW" -> other != null && distance(player, other) < c.number();
            case "ATTACKER_HOLDING" -> holding(ctx.attackerLiving(), c);
            case "TARGET_HOLDING" -> holding(other, c);
            case "PERMISSION" -> c.values().stream().allMatch(player::hasPermission);
            case "Y_ABOVE" -> player.getLocation().getY() > c.number();
            case "Y_BELOW" -> player.getLocation().getY() < c.number();
            case "LIGHT_BELOW" -> player.getLocation().getBlock().getLightLevel() < c.number();
            case "LIGHT_ABOVE" -> player.getLocation().getBlock().getLightLevel() > c.number();
            default -> true;
        };
    }

    private static String blockType(Block block) {
        return block.getType().name();
    }

    private static boolean targetIs(ConditionSpec c, LivingEntity entity) {
        String type = entity.getType().name();
        for (String raw : c.values()) {
            String value = raw.toUpperCase(Locale.ROOT);
            boolean match = switch (value) {
                case "PLAYER" -> entity instanceof Player;
                case "MOB" -> !(entity instanceof Player);
                case "HOSTILE", "MONSTER" -> entity instanceof Enemy;
                case "ANIMAL", "PASSIVE" -> entity instanceof Animals;
                case "UNDEAD" -> UNDEAD.contains(type);
                case "ARTHROPOD" -> type.equals("SPIDER") || type.equals("CAVE_SPIDER") || type.equals("BEE")
                        || type.equals("SILVERFISH") || type.equals("ENDERMITE");
                case "BOSS" -> type.equals("WITHER") || type.equals("ENDER_DRAGON") || type.equals("WARDEN")
                        || type.equals("ELDER_GUARDIAN");
                default -> me.rexsystems.rexCustomEnchants.core.Wildcard.matches(value, type);
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    private static boolean holding(LivingEntity entity, ConditionSpec c) {
        if (entity == null) {
            return false;
        }
        EntityEquipment equipment = entity.getEquipment();
        return equipment != null && c.matchesAny(equipment.getItemInMainHand().getType().name());
    }

    private static double percent(LivingEntity entity) {
        double max = Attributes.maxHealth(entity);
        return max <= 0 ? 0 : entity.getHealth() / max * 100.0;
    }

    private static double distance(LivingEntity a, LivingEntity b) {
        if (!a.getWorld().equals(b.getWorld())) {
            return 0;
        }
        return a.getLocation().distance(b.getLocation());
    }

    private static boolean isDay(World world) {
        long time = world.getTime() % 24000;
        return time < 12300 || time > 23850;
    }
}
