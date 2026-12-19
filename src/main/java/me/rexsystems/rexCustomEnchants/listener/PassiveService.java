package me.rexsystems.rexCustomEnchants.listener;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.effect.EffectContext;
import me.rexsystems.rexCustomEnchants.effect.Shared;
import me.rexsystems.rexCustomEnchants.effect.Sources;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs PASSIVE enchants once a second for each player, on the player's own
 * thread. Passive potions last forever and are taken off as soon as the item
 * is no longer worn or held.
 */
public final class PassiveService implements Listener {

    private final RexCustomEnchants plugin;
    private final Map<UUID, ScheduledTask> tasks = new ConcurrentHashMap<>();
    private final Map<UUID, Set<PotionEffectType>> applied = new ConcurrentHashMap<>();

    public PassiveService(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    public void startAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            start(player);
        }
    }

    public void stopAll() {
        for (ScheduledTask task : tasks.values()) {
            task.cancel();
        }
        tasks.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Set<PotionEffectType> ours = applied.remove(player.getUniqueId());
            if (ours != null) {
                SchedulerUtils.runForEntity(plugin, player, () -> removeOurs(player, ours, Set.of()));
            }
        }
        applied.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        start(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        ScheduledTask task = tasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        Set<PotionEffectType> ours = applied.remove(id);
        if (ours != null) {
            removeOurs(event.getPlayer(), ours, Set.of());
        }
        plugin.engine().forget(id);
    }

    private void start(Player player) {
        UUID id = player.getUniqueId();
        ScheduledTask old = tasks.remove(id);
        if (old != null) {
            old.cancel();
        }
        // Endless ambient effects left over from a crash look like ours: check them on the first tick.
        Set<PotionEffectType> leftovers = new java.util.HashSet<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.isInfinite() && effect.isAmbient() && !effect.hasParticles()) {
                leftovers.add(effect.getType());
            }
        }
        if (!leftovers.isEmpty()) {
            applied.put(id, leftovers);
        }
        long offset = 1 + Math.floorMod(id.hashCode(), 20);
        ScheduledTask task = SchedulerUtils.runForEntityTimer(plugin, player, t -> tick(player), () -> tasks.remove(id),
                offset, 20L);
        if (task != null) {
            tasks.put(id, task);
        }
    }

    private void tick(Player player) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }
        List<TriggerEngine.Source> sources = Sources.passive(plugin.items(), player);
        Shared shared = new Shared();
        if (!sources.isEmpty()) {
            EffectContext ctx = new EffectContext(plugin, Trigger.PASSIVE, player, shared);
            plugin.engine().fire(ctx, sources);
        }
        Set<PotionEffectType> previous = applied.getOrDefault(player.getUniqueId(), Set.of());
        removeOurs(player, previous, shared.passivePotions);
        if (shared.passivePotions.isEmpty()) {
            applied.remove(player.getUniqueId());
        } else {
            applied.put(player.getUniqueId(), Set.copyOf(shared.passivePotions));
        }
    }

    /**
     * Removes passive potions we gave that are no longer wanted. Only touches
     * effects that look like ours (endless, ambient, no particles), so potions
     * from drinks, beacons and other plugins stay.
     */
    private static void removeOurs(Player player, Set<PotionEffectType> previous, Set<PotionEffectType> wanted) {
        for (PotionEffectType type : previous) {
            if (wanted.contains(type)) {
                continue;
            }
            PotionEffect effect = player.getPotionEffect(type);
            if (effect != null && effect.isInfinite() && effect.isAmbient() && !effect.hasParticles()) {
                player.removePotionEffect(type);
            }
        }
    }
}
