package me.rexsystems.rexCustomEnchants.listener;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.effect.EffectContext;
import me.rexsystems.rexCustomEnchants.effect.Shared;
import me.rexsystems.rexCustomEnchants.effect.Sources;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Fishing, durability and sneaking triggers. */
public final class MiscListener implements Listener {

    private final RexCustomEnchants plugin;
    private final MiningListener mining;

    public MiscListener(RexCustomEnchants plugin, MiningListener mining) {
        this.plugin = plugin;
        this.mining = mining;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item caught)) {
            return;
        }
        Player player = event.getPlayer();
        Shared shared = new Shared();
        List<TriggerEngine.Source> rod = Sources.rod(plugin.items(), player);
        if (!rod.isEmpty()) {
            EffectContext ctx = new EffectContext(plugin, Trigger.FISHING, player, shared);
            ctx.event = event;
            plugin.engine().fire(ctx, rod);
        }
        ItemStack stack = caught.getItemStack();
        if (shared.smelt) {
            stack = mining.smelt(stack);
        }
        if (shared.dropMultiplier > 1) {
            stack.setAmount(Math.min(stack.getMaxStackSize(), stack.getAmount() * shared.dropMultiplier));
        }
        caught.setItemStack(stack);
        if (plugin.settings().fishingLootEnabled
                && BookRoll.chance(plugin.settings().fishingLootChance, ThreadLocalRandom.current())) {
            ItemStack book = plugin.specialItems().randomBookAnyRarity();
            if (book != null) {
                shared.extraDrops.add(book);
            }
        }
        if (shared.expMultiplier != 1.0) {
            event.setExpToDrop((int) Math.round(event.getExpToDrop() * shared.expMultiplier));
        }
        if (shared.telepathy) {
            Map<Integer, ItemStack> rest = player.getInventory().addItem(caught.getItemStack());
            if (rest.isEmpty()) {
                caught.remove();
            } else {
                caught.setItemStack(rest.values().iterator().next());
            }
        }
        for (ItemStack extra : shared.extraDrops) {
            for (ItemStack rest : player.getInventory().addItem(extra).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        ItemStack item = event.getItem();
        Map<String, Integer> enchants = plugin.items().enchants(item);
        if (enchants.isEmpty()) {
            return;
        }
        Shared shared = new Shared();
        EffectContext ctx = new EffectContext(plugin, Trigger.ITEM_DAMAGE, event.getPlayer(), shared);
        ctx.event = event;
        plugin.engine().fire(ctx, List.of(new TriggerEngine.Source(item, null, enchants)));
        if (shared.cancel) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }
        Player player = event.getPlayer();
        List<TriggerEngine.Source> armor = Sources.armor(plugin.items(), player);
        if (armor.isEmpty()) {
            return;
        }
        EffectContext ctx = new EffectContext(plugin, Trigger.SNEAK, player, new Shared());
        ctx.event = event;
        plugin.engine().fire(ctx, armor);
    }
}
