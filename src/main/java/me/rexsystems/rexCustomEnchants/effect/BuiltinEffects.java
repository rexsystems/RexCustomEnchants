package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.core.EffectLine;
import me.rexsystems.rexCustomEnchants.core.TargetSpec;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.hook.VaultHook;
import me.rexsystems.rexCustomEnchants.util.Attributes;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.Potions;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Cancellable;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The effects that come with the plugin. */
public final class BuiltinEffects {

    private BuiltinEffects() {
    }

    static void register(EffectRegistry registry) {
        // ---------------------------------------------------------- potions and health
        registry.register("POTION", BuiltinEffects::potion);
        registry.register("CURE", (ctx, line) -> {
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                for (PotionEffect effect : target.getActivePotionEffects()) {
                    if (isHarmful(effect.getType()) && !effect.isInfinite()) {
                        target.removePotionEffect(effect.getType());
                    }
                }
            }
        });
        registry.register("HEAL", (ctx, line) -> {
            double amount = ctx.number(line, 0, 2);
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                heal(target, amount);
            }
        });
        registry.register("LIFESTEAL", (ctx, line) -> heal(ctx.player, ctx.damage * ctx.number(line, 0, 10) / 100.0));
        registry.register("FEED", (ctx, line) -> {
            int food = ctx.integer(line, 0, 1);
            float saturation = (float) ctx.number(line, 1, food / 2.0);
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                if (target instanceof Player p) {
                    p.setFoodLevel(Math.min(20, p.getFoodLevel() + food));
                    p.setSaturation(Math.min(p.getFoodLevel(), p.getSaturation() + saturation));
                }
            }
        });

        // ---------------------------------------------------------- damage
        registry.register("DAMAGE_MULTIPLIER", (ctx, line) -> ctx.shared.damageMultiplier *= Math.max(0, ctx.number(line, 0, 1)));
        registry.register("DAMAGE_REDUCTION", (ctx, line) -> {
            double reduction = Math.max(0, Math.min(1, ctx.number(line, 0, 0)));
            ctx.shared.damageRemaining *= 1.0 - reduction;
        });
        registry.register("EXTRA_DAMAGE", (ctx, line) -> {
            if (line.target() == null || line.target().kind() == TargetSpec.Kind.VICTIM) {
                ctx.shared.extraDamage += ctx.number(line, 0, 1);
                return;
            }
            damage(ctx, ctx.targets(line, TargetSpec.Kind.VICTIM), ctx.number(line, 0, 1));
        });
        registry.register("DAMAGE", (ctx, line) -> damage(ctx, ctx.targets(line, TargetSpec.Kind.VICTIM), ctx.number(line, 0, 1)));
        registry.register("REFLECT", (ctx, line) -> {
            LivingEntity attacker = ctx.attackerLiving();
            if (attacker != null && attacker != ctx.player) {
                damage(ctx, List.of(attacker), ctx.damage * Math.max(0, ctx.number(line, 0, 0.1)));
            }
        });
        registry.register("CANCEL_EVENT", (ctx, line) -> ctx.shared.cancel = true);
        registry.register("DOT", (ctx, line) -> {
            double perHit = ctx.number(line, 0, 1);
            int times = Math.max(1, Math.min(40, ctx.integer(line, 1, 3)));
            long interval = Math.max(5, ctx.integer(line, 2, 20));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                damageOverTime(ctx, target, perHit, times, interval);
            }
        });
        registry.register("DAMAGE_ARMOR", (ctx, line) -> {
            int amount = Math.max(1, ctx.integer(line, 0, 1));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    if (target.getEquipment() != null && !target.getEquipment().getItem(slot).getType().isAir()) {
                        target.damageItemStack(slot, amount);
                    }
                }
            }
        });

        // ---------------------------------------------------------- crowd control
        registry.register("IGNITE", (ctx, line) -> {
            int ticks = Math.max(1, ctx.integer(line, 0, 60));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                target.setFireTicks(Math.max(target.getFireTicks(), ticks));
            }
        });
        registry.register("EXTINGUISH", (ctx, line) -> {
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                target.setFireTicks(0);
            }
        });
        registry.register("FREEZE", (ctx, line) -> {
            int ticks = Math.max(1, ctx.integer(line, 0, 80));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                target.setFreezeTicks(Math.min(target.getMaxFreezeTicks() + 40, Math.max(target.getFreezeTicks(), ticks)));
            }
        });
        registry.register("LIGHTNING", (ctx, line) -> {
            double extra = ctx.number(line, 0, 0);
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                target.getWorld().strikeLightningEffect(target.getLocation());
                if (extra > 0) {
                    damage(ctx, List.of(target), extra);
                }
            }
        });
        registry.register("KNOCKBACK", (ctx, line) -> {
            double strength = Math.min(4, ctx.number(line, 0, 1));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                push(target, ctx.player.getLocation(), strength, 0.35);
            }
        });
        registry.register("PULL", (ctx, line) -> {
            double strength = Math.min(4, ctx.number(line, 0, 0.8));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                push(target, ctx.player.getLocation(), -strength, 0.2);
            }
        });
        registry.register("LAUNCH", (ctx, line) -> {
            double strength = Math.min(3, ctx.number(line, 0, 0.8));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                Vector velocity = target.getVelocity();
                target.setVelocity(new Vector(velocity.getX(), strength, velocity.getZ()));
            }
        });
        registry.register("EXPLODE", (ctx, line) -> {
            float power = (float) Math.max(0.5, Math.min(6, ctx.number(line, 0, 1.5)));
            Location location = ctx.location(line.target() == null
                    ? EffectLine.parse(line.type() + " @Victim") : line);
            World world = location.getWorld();
            if (world != null) {
                Guard.run(() -> world.createExplosion(location, power, false, false, ctx.player));
            }
        });

        // ---------------------------------------------------------- feedback
        registry.register("MESSAGE", (ctx, line) -> {
            String text = ctx.placeholders(line.rest(0));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                if (target instanceof Player p) {
                    p.sendMessage(Messages.component(text, null));
                }
            }
        });
        registry.register("ACTIONBAR", (ctx, line) -> {
            String text = ctx.placeholders(line.rest(0));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                if (target instanceof Player p) {
                    Messages.actionBar(p, text, null);
                }
            }
        });
        registry.register("TITLE", (ctx, line) -> {
            String title = ctx.placeholders(line.arg(0, ""));
            String subtitle = ctx.placeholders(line.rest(1));
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                if (target instanceof Player p) {
                    p.showTitle(net.kyori.adventure.title.Title.title(Messages.component(title, null),
                            Messages.component(subtitle, null)));
                }
            }
        });
        registry.register("SOUND", (ctx, line) -> {
            String key = line.arg(0, "entity.experience_orb.pickup").toLowerCase(Locale.ROOT);
            float volume = (float) ctx.number(line, 1, 1);
            float pitch = (float) ctx.number(line, 2, 1);
            Location location = ctx.location(line);
            playSound(location, key, volume, pitch);
        });
        registry.register("PARTICLE", (ctx, line) -> {
            Particle particle = particle(line.arg(0, "CRIT"));
            if (particle == null) {
                return;
            }
            int count = Math.max(1, Math.min(200, ctx.integer(line, 1, 15)));
            Location location = ctx.location(line).add(0, 1, 0);
            spawnParticle(location, particle, count);
        });
        registry.register("COMMAND", (ctx, line) -> {
            String command = ctx.placeholders(line.rest(0));
            if (command.startsWith("/")) {
                command = command.substring(1);
            }
            String finalCommand = command;
            SchedulerUtils.runSync(ctx.plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCommand));
        });

        // ---------------------------------------------------------- rewards
        registry.register("EXP", (ctx, line) -> {
            int amount = Math.max(0, ctx.integer(line, 0, 1));
            if (amount > 0) {
                ctx.player.giveExp(amount);
            }
        });
        registry.register("EXP_MULTIPLIER", (ctx, line) -> ctx.shared.expMultiplier *= Math.max(0, ctx.number(line, 0, 1)));
        registry.register("MONEY", (ctx, line) -> {
            double amount = ctx.number(line, 0, 1);
            VaultHook vault = ctx.plugin.vault();
            if (amount > 0 && vault != null && vault.ready()) {
                vault.deposit(ctx.player, amount);
            }
        });
        registry.register("DROP_HEAD", (ctx, line) -> {
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.VICTIM)) {
                ItemStack head = head(target);
                if (head == null) {
                    continue;
                }
                if (ctx.trigger == Trigger.KILL) {
                    ctx.shared.extraDrops.add(head);
                } else {
                    target.getWorld().dropItemNaturally(target.getLocation(), head);
                }
            }
        });
        registry.register("REPAIR", (ctx, line) -> {
            int amount = Math.max(1, ctx.integer(line, 0, 1));
            ItemStack item = ctx.item;
            if (item == null || item.getType().isAir() || !(item.getItemMeta() instanceof Damageable damageable)
                    || !damageable.hasDamage()) {
                return;
            }
            item.editMeta(Damageable.class, meta -> meta.setDamage(Math.max(0, meta.getDamage() - amount)));
            if (ctx.slot != null) {
                ctx.player.getInventory().setItem(ctx.slot, item);
            }
        });

        // ---------------------------------------------------------- drops and mining
        registry.register("TELEPATHY", (ctx, line) -> ctx.shared.telepathy = true);
        registry.register("AUTO_SMELT", (ctx, line) -> ctx.shared.smelt = true);
        registry.register("REPLANT", (ctx, line) -> ctx.shared.replant = true);
        registry.register("DOUBLE_DROPS", (ctx, line) ->
                ctx.shared.dropMultiplier = Math.max(ctx.shared.dropMultiplier, Math.max(2, Math.min(5, ctx.integer(line, 0, 2)))));
        registry.register("VEIN_MINE", BuiltinEffects::veinMine);
        registry.register("AREA_MINE", BuiltinEffects::areaMine);

        // ---------------------------------------------------------- bows
        registry.register("VOLLEY", (ctx, line) -> ctx.shared.volley = Math.max(ctx.shared.volley,
                Math.max(1, Math.min(8, ctx.integer(line, 0, 2)))));
        registry.register("REFUND_AMMO", (ctx, line) -> ctx.shared.refundAmmo = true);
    }

    // ================================================================== helpers

    private static void potion(EffectContext ctx, EffectLine line) {
        PotionEffectType type = Potions.find(line.arg(0, ""));
        if (type == null) {
            ctx.plugin.effects().warnOnce(ctx.enchant, line, "unknown potion '" + line.arg(0, "") + "'");
            return;
        }
        int amplifier = Math.max(0, Math.min(9, ctx.integer(line, 1, 0)));
        if (ctx.trigger == Trigger.PASSIVE) {
            for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
                if (target != ctx.player) {
                    continue;
                }
                ctx.shared.passivePotions.add(type);
                PotionEffect current = target.getPotionEffect(type);
                if (current != null && (current.getAmplifier() > amplifier
                        || (current.getAmplifier() == amplifier && current.isInfinite()))) {
                    continue;
                }
                target.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, true, false, true));
            }
            return;
        }
        int ticks = Math.max(1, Math.min(20 * 60 * 10, ctx.integer(line, 2, 100)));
        for (LivingEntity target : ctx.targets(line, TargetSpec.Kind.SELF)) {
            PotionEffect current = target.getPotionEffect(type);
            if (current != null && (current.getAmplifier() > amplifier || current.isInfinite())) {
                continue;
            }
            target.addPotionEffect(new PotionEffect(type, ticks, amplifier, false, true, true));
        }
    }

    static boolean isHarmful(PotionEffectType type) {
        String key = type.getKey().getKey();
        return switch (key) {
            case "slowness", "mining_fatigue", "instant_damage", "nausea", "blindness", "hunger", "weakness",
                 "poison", "wither", "levitation", "unluck", "bad_omen", "darkness", "infested", "oozing",
                 "weaving", "wind_charged" -> true;
            default -> false;
        };
    }

    static void heal(LivingEntity target, double amount) {
        if (amount <= 0 || target.isDead()) {
            return;
        }
        double max = Attributes.maxHealth(target);
        target.setHealth(Math.min(max, target.getHealth() + amount));
    }

    static void damage(EffectContext ctx, List<LivingEntity> targets, double amount) {
        if (amount <= 0) {
            return;
        }
        for (LivingEntity target : targets) {
            if (target.isDead() || target == ctx.player) {
                continue;
            }
            Guard.run(() -> target.damage(amount, ctx.player));
        }
    }

    private static void damageOverTime(EffectContext ctx, LivingEntity target, double perHit, int times, long interval) {
        Player source = ctx.player;
        int[] left = {times};
        SchedulerUtils.runForEntityTimer(ctx.plugin, target, task -> {
            if (target.isDead() || !target.isValid() || left[0]-- <= 0) {
                task.cancel();
                return;
            }
            Guard.run(() -> target.damage(perHit, source.isOnline() ? source : null));
            spawnParticle(target.getLocation().add(0, 1, 0), particle("DAMAGE_INDICATOR"), 4);
        }, null, interval, interval);
    }

    private static void push(LivingEntity target, Location from, double strength, double up) {
        Vector direction = target.getLocation().toVector().subtract(from.toVector());
        direction.setY(0);
        if (direction.lengthSquared() < 1.0E-4) {
            direction = from.getDirection().setY(0);
        }
        if (direction.lengthSquared() < 1.0E-4) {
            return;
        }
        Vector velocity = direction.normalize().multiply(strength);
        velocity.setY(Math.max(target.getVelocity().getY(), up));
        target.setVelocity(velocity);
    }

    static void playSound(Location location, String key, float volume, float pitch) {
        if (location == null || location.getWorld() == null || key == null || key.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.sound(Key.key(key), Sound.Source.PLAYER, volume, pitch);
            location.getWorld().playSound(sound, location.getX(), location.getY(), location.getZ());
        } catch (Exception ignored) {
            // bad sound key in config
        }
    }

    static Particle particle(String name) {
        try {
            return Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return null;
        }
    }

    static void spawnParticle(Location location, Particle particle, int count) {
        if (particle == null || location == null || location.getWorld() == null) {
            return;
        }
        Class<?> data = particle.getDataType();
        if (data == Void.class) {
            location.getWorld().spawnParticle(particle, location, count, 0.4, 0.5, 0.4, 0.02);
        } else if (data == Particle.DustOptions.class) {
            location.getWorld().spawnParticle(particle, location, count, 0.4, 0.5, 0.4, 0.02,
                    new Particle.DustOptions(Color.RED, 1.2f));
        }
    }

    private static ItemStack head(LivingEntity target) {
        if (target instanceof Player player) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
            return head;
        }
        if (target instanceof WitherSkeleton) {
            return new ItemStack(Material.WITHER_SKELETON_SKULL);
        }
        if (target instanceof Skeleton) {
            return new ItemStack(Material.SKELETON_SKULL);
        }
        if (target instanceof Zombie && target.getType() == EntityType.ZOMBIE) {
            return new ItemStack(Material.ZOMBIE_HEAD);
        }
        if (target instanceof Creeper) {
            return new ItemStack(Material.CREEPER_HEAD);
        }
        if (target instanceof Piglin) {
            return new ItemStack(Material.PIGLIN_HEAD);
        }
        if (target.getType() == EntityType.ENDER_DRAGON) {
            return new ItemStack(Material.DRAGON_HEAD);
        }
        return null;
    }

    // ------------------------------------------------------------------ mining

    private static final BlockFace[] FACES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
            BlockFace.EAST, BlockFace.WEST};

    private static void veinMine(EffectContext ctx, EffectLine line) {
        Block origin = ctx.block;
        if (origin == null) {
            return;
        }
        int max = Math.min(ctx.plugin.settings().maxExtraBlocks, Math.max(1, ctx.integer(line, 0, 16)));
        Material type = origin.getType();
        boolean wide = type.name().endsWith("_LOG") || type.name().endsWith("_STEM") || type.name().endsWith("_WOOD");
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        int found = 0;
        while (!queue.isEmpty() && found < max) {
            Block current = queue.poll();
            for (Block next : neighbours(current, wide)) {
                if (found >= max) {
                    break;
                }
                if (!seen.add(next) || !sameVein(type, next.getType())) {
                    continue;
                }
                if (ctx.plugin.mining().canBreakExtra(next, ctx.item)) {
                    ctx.shared.extraBlocks.add(next);
                    queue.add(next);
                    found++;
                }
            }
        }
    }

    private static boolean sameVein(Material origin, Material other) {
        if (origin == other) {
            return true;
        }
        String a = origin.name().replace("DEEPSLATE_", "");
        String b = other.name().replace("DEEPSLATE_", "");
        return a.equals(b) && a.endsWith("_ORE");
    }

    private static List<Block> neighbours(Block block, boolean wide) {
        java.util.ArrayList<Block> out = new java.util.ArrayList<>(wide ? 26 : 6);
        if (!wide) {
            for (BlockFace face : FACES) {
                out.add(block.getRelative(face));
            }
            return out;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        out.add(block.getRelative(dx, dy, dz));
                    }
                }
            }
        }
        return out;
    }

    private static void areaMine(EffectContext ctx, EffectLine line) {
        Block origin = ctx.block;
        if (origin == null) {
            return;
        }
        int radius = Math.max(1, Math.min(3, ctx.integer(line, 0, 1)));
        int depth = Math.max(1, Math.min(3, ctx.integer(line, 1, 1)));
        float pitch = ctx.player.getLocation().getPitch();
        BlockFace facing = ctx.player.getFacing();
        int limit = ctx.plugin.settings().maxExtraBlocks;
        int added = 0;
        for (int d = 0; d < depth; d++) {
            for (int a = -radius; a <= radius; a++) {
                for (int b = -radius; b <= radius; b++) {
                    Block target;
                    if (Math.abs(pitch) > 50) {
                        int dy = pitch > 0 ? -d : d;
                        target = origin.getRelative(a, dy, b);
                    } else if (facing == BlockFace.NORTH || facing == BlockFace.SOUTH) {
                        int dz = facing == BlockFace.NORTH ? -d : d;
                        target = origin.getRelative(a, b, dz);
                    } else {
                        int dx = facing == BlockFace.WEST ? -d : d;
                        target = origin.getRelative(dx, b, a);
                    }
                    if (target.equals(origin) || added >= limit) {
                        continue;
                    }
                    if (ctx.plugin.mining().canBreakExtra(target, ctx.item)) {
                        ctx.shared.extraBlocks.add(target);
                        added++;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ bows

    /** Spawns the extra arrows for Volley. Called by the bow listener after SHOOT effects ran. */
    public static void volley(EffectContext ctx, AbstractArrow original, int count, String enchants, boolean copyEnchants) {
        Vector base = original.getVelocity();
        double speed = base.length();
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians((i % 2 == 0 ? 1 : -1) * (6 + 6 * (i / 2)));
            Vector direction = base.clone().normalize().rotateAroundY(angle).multiply(speed);
            Arrow arrow = ctx.player.launchProjectile(Arrow.class, direction);
            arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            arrow.setCritical(original.isCritical());
            arrow.setFireTicks(original.getFireTicks());
            arrow.getPersistentDataContainer().set(ctx.plugin.keys().volley, PersistentDataType.BYTE, (byte) 1);
            if (copyEnchants && enchants != null && !enchants.isEmpty()) {
                arrow.getPersistentDataContainer().set(ctx.plugin.keys().projectileEnchants, PersistentDataType.STRING,
                        enchants);
            }
        }
    }

    static void cancel(org.bukkit.event.Event event) {
        if (event instanceof Cancellable cancellable) {
            cancellable.setCancelled(true);
        }
    }
}
