package me.rexsystems.rexCustomEnchants.listener;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.EnchantCodec;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.effect.BuiltinEffects;
import me.rexsystems.rexCustomEnchants.effect.EffectContext;
import me.rexsystems.rexCustomEnchants.effect.Guard;
import me.rexsystems.rexCustomEnchants.effect.Shared;
import me.rexsystems.rexCustomEnchants.effect.Sources;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import org.bukkit.GameMode;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Melee, bows, defense and environmental damage triggers. */
public final class CombatListener implements Listener {

    /** The bow enchants of the last arrow that hit an entity, so a kill by arrow uses the bow. */
    record LastShot(Map<String, Integer> enchants, long time) {
    }

    private final RexCustomEnchants plugin;
    private final Map<UUID, LastShot> lastShots = new ConcurrentHashMap<>();

    public CombatListener(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private ItemService items() {
        return plugin.items();
    }

    // ------------------------------------------------------------------ shooting

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(event.getProjectile() instanceof Projectile projectile)) {
            return;
        }
        ItemStack bow = event.getBow();
        Map<String, Integer> enchants = items().enchants(bow);
        if (enchants.isEmpty()) {
            return;
        }
        String encoded = EnchantCodec.encode(enchants);
        projectile.getPersistentDataContainer().set(plugin.keys().projectileEnchants, PersistentDataType.STRING, encoded);

        Shared shared = new Shared();
        EffectContext ctx = new EffectContext(plugin, Trigger.SHOOT, player, shared);
        ctx.projectile = projectile;
        ctx.event = event;
        EquipmentSlot hand = event.getHand();
        plugin.engine().fire(ctx, List.of(new TriggerEngine.Source(bow, hand, enchants)));

        if (shared.refundAmmo && player.getGameMode() != GameMode.CREATIVE) {
            event.setConsumeItem(false);
            if (projectile instanceof AbstractArrow arrow) {
                arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            }
        }
        if (shared.volley > 0 && projectile instanceof AbstractArrow arrow) {
            BuiltinEffects.volley(ctx, arrow, shared.volley, encoded, plugin.settings().volleyCopiesEnchants);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTridentThrow(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Trident trident) || !(trident.getShooter() instanceof Player player)) {
            return;
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack item = main.getType().name().equals("TRIDENT") ? main : player.getInventory().getItemInOffHand();
        Map<String, Integer> enchants = items().enchants(item);
        if (!enchants.isEmpty()) {
            trident.getPersistentDataContainer().set(plugin.keys().projectileEnchants, PersistentDataType.STRING,
                    EnchantCodec.encode(enchants));
        }
    }

    // ------------------------------------------------------------------ hits

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (Guard.active() || !(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        Settings settings = plugin.settings();
        Shared shared = new Shared();
        Entity damager = event.getDamager();
        double damage = event.getDamage();

        // Attacker side
        if (damager instanceof Player attacker && attacker != victim
                && (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)) {
            lastShots.remove(victim.getUniqueId());
            EffectContext ctx = new EffectContext(plugin, Trigger.ATTACK, attacker, shared);
            ctx.victim = victim;
            ctx.event = event;
            ctx.damage = damage;
            plugin.engine().fire(ctx, Sources.mainHand(items(), attacker));
        } else if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                && shooter != victim) {
            String raw = projectile.getPersistentDataContainer().get(plugin.keys().projectileEnchants,
                    PersistentDataType.STRING);
            Map<String, Integer> enchants = EnchantCodec.decode(raw);
            if (!enchants.isEmpty()) {
                lastShots.put(victim.getUniqueId(), new LastShot(enchants, System.currentTimeMillis()));
                EffectContext ctx = new EffectContext(plugin, Trigger.BOW, shooter, shared);
                ctx.victim = victim;
                ctx.event = event;
                ctx.damage = damage;
                ctx.projectile = projectile;
                plugin.engine().fire(ctx, List.of(new TriggerEngine.Source(null, null, enchants)));
            }
        }

        // Defender side
        if (victim instanceof Player defender && !shared.cancel) {
            Entity source = damager;
            List<TriggerEngine.Source> armor = Sources.armor(items(), defender);
            if (!armor.isEmpty()) {
                EffectContext ctx = new EffectContext(plugin, Trigger.DEFENSE, defender, shared);
                ctx.victim = defender;
                ctx.attacker = source;
                ctx.event = event;
                ctx.damage = damage;
                plugin.engine().fire(ctx, armor);
                if (damager instanceof Projectile projectile && !shared.cancel) {
                    EffectContext pctx = new EffectContext(plugin, Trigger.PROJECTILE_DEFENSE, defender, shared);
                    pctx.victim = defender;
                    pctx.attacker = source;
                    pctx.event = event;
                    pctx.damage = damage;
                    pctx.projectile = projectile;
                    plugin.engine().fire(pctx, armor);
                }
            }
        }

        if (shared.cancel) {
            event.setCancelled(true);
            return;
        }
        if (shared.changesDamage()) {
            event.setDamage(shared.apply(damage, settings.maxDamageMultiplier, settings.maxDamageReduction));
        }
    }

    /** Fall, fire and explosion damage on the player's armor. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnvironment(EntityDamageEvent event) {
        if (Guard.active() || !(event.getEntity() instanceof Player player)) {
            return;
        }
        Trigger trigger = switch (event.getCause()) {
            case FALL -> Trigger.FALL;
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> Trigger.FIRE;
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> Trigger.EXPLOSION;
            default -> null;
        };
        if (trigger == null) {
            return;
        }
        List<TriggerEngine.Source> armor = Sources.armor(items(), player);
        if (armor.isEmpty()) {
            return;
        }
        Shared shared = new Shared();
        EffectContext ctx = new EffectContext(plugin, trigger, player, shared);
        ctx.victim = player;
        ctx.event = event;
        ctx.damage = event.getDamage();
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            ctx.attacker = byEntity.getDamager();
        }
        plugin.engine().fire(ctx, armor);
        if (shared.cancel) {
            event.setCancelled(true);
            return;
        }
        if (shared.changesDamage()) {
            Settings settings = plugin.settings();
            event.setDamage(shared.apply(event.getDamage(), settings.maxDamageMultiplier, settings.maxDamageReduction));
        }
    }

    /** The bow enchants of an arrow that hit this entity in the last two seconds, or null. */
    Map<String, Integer> recentShot(UUID entity) {
        LastShot shot = lastShots.remove(entity);
        if (shot == null || System.currentTimeMillis() - shot.time() > 2000) {
            return null;
        }
        return shot.enchants();
    }

    /** Drops old entries so the map can't grow. Called every minute. */
    public void cleanup() {
        long now = System.currentTimeMillis();
        lastShots.values().removeIf(shot -> now - shot.time() > 10000);
    }
}
