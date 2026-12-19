package me.rexsystems.rexCustomEnchants.listener;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.ApplyRules;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.GrindstoneInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Anvil, grindstone, smithing, enchanting table and loot chests. */
public final class VanillaListener implements Listener {

    private final RexCustomEnchants plugin;

    public VanillaListener(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private ItemService items() {
        return plugin.items();
    }

    private boolean special(ItemStack item) {
        return plugin.specialItems().type(item) != null;
    }

    // ------------------------------------------------------------------ anvil

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        AnvilInventory inventory = event.getInventory();
        ItemStack left = inventory.getItem(0);
        ItemStack right = inventory.getItem(1);
        if (special(left) || special(right)) {
            event.setResult(null);
            return;
        }
        if (ItemService.isEmpty(left)) {
            return;
        }
        Map<String, Integer> leftEnchants = items().enchants(left);
        Map<String, Integer> rightEnchants = items().enchants(right);
        ItemStack result = event.getResult();

        if (ItemService.isEmpty(right)) {
            // Renaming: keep our data, the lore stays as it was.
            return;
        }
        if (rightEnchants.isEmpty() || !plugin.settings().anvilCombine
                || left.getType() != right.getType()) {
            if (!ItemService.isEmpty(result) && !leftEnchants.isEmpty()) {
                // Vanilla merge (for example with a vanilla book): keep the left item's custom enchants.
                items().setEnchants(result, leftEnchants);
                event.setResult(result);
            }
            return;
        }
        Player player = event.getView().getPlayer() instanceof Player p ? p : null;
        ItemGroups.Group group = items().group(left);
        int maxSlots = items().maxSlots(player, left);
        Map<String, Integer> merged = ApplyRules.merge(group, leftEnchants, rightEnchants, maxSlots,
                plugin.registry()::get);
        if (merged.equals(leftEnchants) && ItemService.isEmpty(result)) {
            return;
        }
        ItemStack out = ItemService.isEmpty(result) ? left.clone() : result.clone();
        int bonus = Math.max(items().bonusSlots(left), items().bonusSlots(right));
        if (bonus != items().bonusSlots(out)) {
            items().setBonusSlots(out, bonus);
        }
        items().setEnchants(out, new LinkedHashMap<>(merged));
        event.setResult(out);
        int moved = 0;
        for (Map.Entry<String, Integer> entry : merged.entrySet()) {
            if (!entry.getValue().equals(leftEnchants.get(entry.getKey()))) {
                moved++;
            }
        }
        int cost = event.getView().getRepairCost() + moved * plugin.settings().anvilCostPerEnchant;
        event.getView().setRepairCost(Math.max(1, Math.min(39, cost)));
    }

    // ------------------------------------------------------------------ grindstone, smithing, crafting

    @EventHandler(priority = EventPriority.HIGH)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        GrindstoneInventory inventory = event.getInventory();
        ItemStack upper = inventory.getItem(0);
        ItemStack lower = inventory.getItem(1);
        if (special(upper) || special(lower)) {
            event.setResult(null);
            return;
        }
        if (!plugin.settings().grindstoneRemove) {
            return;
        }
        ItemStack result = event.getResult();
        if (ItemService.isEmpty(result)) {
            // Vanilla gives nothing for an item with only custom enchants: offer it stripped.
            ItemStack single = ItemService.isEmpty(upper) ? lower : ItemService.isEmpty(lower) ? upper : null;
            if (single == null || !hasCustomData(single)) {
                return;
            }
            ItemStack out = single.clone();
            items().strip(out);
            event.setResult(out);
            return;
        }
        if (hasCustomData(result)) {
            ItemStack out = result.clone();
            items().strip(out);
            event.setResult(out);
        }
    }

    private boolean hasCustomData(ItemStack item) {
        return items().hasEnchants(item) || items().bonusSlots(item) != 0 || items().isProtected(item)
                || items().isHoly(item);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSmithing(PrepareSmithingEvent event) {
        SmithingInventory inventory = event.getInventory();
        for (ItemStack item : inventory.getContents()) {
            if (special(item)) {
                event.setResult(null);
                return;
            }
        }
        // Netherite upgrades keep the data already; redraw so the lore matches the config.
        ItemStack result = event.getResult();
        if (!ItemService.isEmpty(result) && items().hasEnchants(result)) {
            ItemStack out = result.clone();
            items().refresh(out);
            event.setResult(out);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (special(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ enchanting table

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        Settings settings = plugin.settings();
        if (!settings.tableEnabled) {
            return;
        }
        ItemStack item = event.getItem();
        ItemGroups.Group group = items().group(item);
        if (group == null) {
            return;
        }
        double chance = settings.tableChance * Math.min(30, event.getExpLevelCost()) / 30.0;
        if (!BookRoll.chance(chance, ThreadLocalRandom.current())) {
            return;
        }
        List<EnchantDefinition> pool = plugin.registry().obtainableFor(group);
        if (pool.isEmpty()) {
            return;
        }
        Player player = event.getEnchanter();
        EnchantDefinition definition = BookRoll.pick(pool, d -> weightFor(d), ThreadLocalRandom.current());
        int level = BookRoll.level(definition.maxLevel(), true, ThreadLocalRandom.current());
        // The vanilla enchants are written after this event, so add ours a tick later.
        SchedulerUtils.runForEntityLater(plugin, player, () -> {
            ItemStack current = event.getInventory().getItem(0);
            if (ItemService.isEmpty(current) || current.getType() != item.getType()) {
                return;
            }
            Map<String, Integer> existing = items().enchants(current);
            ApplyRules.Check check = ApplyRules.check(group, existing, definition, level,
                    items().maxSlots(player, current), false, plugin.registry()::get);
            if (!check.allowed()) {
                return;
            }
            Map<String, Integer> updated = new LinkedHashMap<>(existing);
            updated.put(definition.id(), check.resultLevel());
            items().setEnchants(current, updated);
            event.getInventory().setItem(0, current);
        }, 1L);
    }

    /** Rare enchants are picked less often: enchant weight times rarity weight. */
    private double weightFor(EnchantDefinition definition) {
        Rarity rarity = plugin.registry().rarity(definition.rarity());
        return definition.weight() * (rarity == null ? 1 : rarity.weight());
    }

    // ------------------------------------------------------------------ loot

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLoot(LootGenerateEvent event) {
        Settings settings = plugin.settings();
        if (!settings.lootEnabled || event.getInventoryHolder() == null) {
            return;
        }
        if (!BookRoll.chance(settings.lootChance, ThreadLocalRandom.current())) {
            return;
        }
        ItemStack book = plugin.specialItems().randomBookAnyRarity();
        if (book == null) {
            return;
        }
        List<ItemStack> loot = new ArrayList<>(event.getLoot());
        loot.add(book);
        event.setLoot(loot);
    }
}
