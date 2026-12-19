package me.rexsystems.rexCustomEnchants.listener;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.effect.EffectContext;
import me.rexsystems.rexCustomEnchants.effect.Shared;
import me.rexsystems.rexCustomEnchants.effect.Sources;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Kill triggers, death triggers, book drops from mobs and holy scrolls. */
public final class DeathListener implements Listener {

    private final RexCustomEnchants plugin;
    private final CombatListener combat;

    public DeathListener(RexCustomEnchants plugin, CombatListener combat) {
        this.plugin = plugin;
        this.combat = combat;
    }

    private ItemService items() {
        return plugin.items();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKill(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || killer == dead) {
            return;
        }
        Map<String, Integer> shot = combat.recentShot(dead.getUniqueId());
        List<TriggerEngine.Source> sources = shot != null
                ? List.of(new TriggerEngine.Source(null, null, shot))
                : Sources.mainHand(items(), killer);

        Shared shared = new Shared();
        if (!sources.isEmpty()) {
            EffectContext ctx = new EffectContext(plugin, Trigger.KILL, killer, shared);
            ctx.victim = dead;
            ctx.event = event;
            plugin.engine().fire(ctx, sources);
        }

        if (plugin.settings().mobDropsEnabled && dead instanceof Enemy
                && BookRoll.chance(plugin.settings().mobDropsChance, ThreadLocalRandom.current())) {
            ItemStack book = plugin.specialItems().randomBookAnyRarity();
            if (book != null) {
                shared.extraDrops.add(book);
            }
        }

        if (shared.expMultiplier != 1.0) {
            event.setDroppedExp((int) Math.round(event.getDroppedExp() * shared.expMultiplier));
        }
        event.getDrops().addAll(shared.extraDrops);
        if (shared.telepathy && !(dead instanceof Player)) {
            List<ItemStack> leftover = new ArrayList<>();
            for (ItemStack drop : event.getDrops()) {
                if (drop != null && !drop.getType().isAir()) {
                    leftover.addAll(killer.getInventory().addItem(drop).values());
                }
            }
            event.getDrops().clear();
            event.getDrops().addAll(leftover);
            if (event.getDroppedExp() > 0) {
                killer.giveExp(event.getDroppedExp());
                event.setDroppedExp(0);
            }
        }
    }

    /** Death triggers and holy items. Runs early so other plugins see the final drops. */
    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        List<TriggerEngine.Source> armor = Sources.armor(items(), player);
        if (!armor.isEmpty()) {
            EffectContext ctx = new EffectContext(plugin, Trigger.DEATH, player, new Shared());
            ctx.victim = player;
            ctx.attacker = player.getKiller();
            ctx.event = event;
            plugin.engine().fire(ctx, armor);
        }
        if (event.getKeepInventory()) {
            return;
        }
        List<ItemStack> kept = new ArrayList<>();
        Iterator<ItemStack> iterator = event.getDrops().iterator();
        while (iterator.hasNext()) {
            ItemStack drop = iterator.next();
            if (drop == null || !items().isHoly(drop)) {
                continue;
            }
            iterator.remove();
            ItemStack copy = drop.clone();
            if (plugin.settings().holyConsume) {
                items().setFlag(copy, plugin.keys().holy, false);
            }
            kept.add(copy);
        }
        if (!kept.isEmpty()) {
            List<ItemStack> pending = readPending(player);
            pending.addAll(kept);
            writePending(player, pending);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForEntityLater(plugin, player, () -> givePending(player), 2L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.isDead()) {
            SchedulerUtils.runForEntityLater(plugin, player, () -> givePending(player), 20L);
        }
    }

    private void givePending(Player player) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }
        List<ItemStack> pending = readPending(player);
        if (pending.isEmpty()) {
            return;
        }
        player.getPersistentDataContainer().remove(plugin.keys().pendingHoly);
        boolean dropped = false;
        for (ItemStack item : pending) {
            for (ItemStack rest : player.getInventory().addItem(item).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
                dropped = true;
            }
        }
        Messages.send(player, plugin.settings(), "holy-saved", Messages.of("count", String.valueOf(pending.size())));
        if (dropped) {
            Messages.send(player, plugin.settings(), "inventory-full");
        }
    }

    private List<ItemStack> readPending(Player player) {
        List<ItemStack> out = new ArrayList<>();
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        byte[] raw = pdc.get(plugin.keys().pendingHoly, PersistentDataType.BYTE_ARRAY);
        if (raw == null) {
            return out;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
            int count = in.readInt();
            for (int i = 0; i < count && i < 256; i++) {
                byte[] bytes = new byte[in.readInt()];
                in.readFully(bytes);
                out.add(ItemStack.deserializeBytes(bytes));
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("Could not read kept holy items of " + player.getName() + ": " + e.getMessage());
        }
        return out;
    }

    private void writePending(Player player, List<ItemStack> items) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(items.size());
            for (ItemStack item : items) {
                byte[] data = item.serializeAsBytes();
                out.writeInt(data.length);
                out.write(data);
            }
            out.flush();
            player.getPersistentDataContainer().set(plugin.keys().pendingHoly, PersistentDataType.BYTE_ARRAY,
                    bytes.toByteArray());
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save kept holy items of " + player.getName() + ": " + e.getMessage());
        }
    }
}
