package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.item.SpecialType;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.Sounds;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Trade books and enchanted gear: books become mystery dust (or experience),
 * gear becomes experience. Left side is input, right side shows what you get.
 */
public final class TinkererMenu extends InputMenu {

    private static final int ACCEPT = 49;
    private static final int INFO = 45;
    private static final Set<Integer> INPUTS = new LinkedHashSet<>();

    static {
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 4; col++) {
                INPUTS.add(row * 9 + col);
            }
        }
    }

    /** What one input gives. */
    private record Reward(ItemStack item, int exp) {
    }

    public TinkererMenu(RexCustomEnchants plugin, Player player) {
        super(plugin, player);
        create(6, plugin.settings().menu("tinkerer").getString("title", "Tinkerer"));
        refresh();
    }

    @Override
    protected Set<Integer> inputSlots() {
        return INPUTS;
    }

    @Override
    protected boolean accepts(ItemStack item) {
        if (ItemService.isEmpty(item)) {
            return true;
        }
        SpecialType type = plugin.specialItems().type(item);
        if (type == SpecialType.BOOK) {
            return plugin.specialItems().book(item) != null;
        }
        return type == null && item.getAmount() == 1 && plugin.items().hasEnchants(item);
    }

    private Reward reward(ItemStack item) {
        if (ItemService.isEmpty(item)) {
            return null;
        }
        SpecialItems.Book book = plugin.specialItems().book(item);
        if (book != null) {
            EnchantDefinition definition = plugin.registry().get(book.enchant());
            Rarity rarity = definition == null ? null : plugin.registry().rarity(definition.rarity());
            if (rarity == null) {
                return null;
            }
            if (plugin.settings().tinkererBooksToDust) {
                ItemStack dust = plugin.specialItems().createMysteryDust(rarity);
                dust.setAmount(item.getAmount());
                return new Reward(dust, 0);
            }
            return new Reward(null, rarity.tinkererExp() * book.level() * item.getAmount());
        }
        int exp = 0;
        for (Map.Entry<String, Integer> entry : plugin.items().enchants(item).entrySet()) {
            EnchantDefinition definition = plugin.registry().get(entry.getKey());
            Rarity rarity = definition == null ? null : plugin.registry().rarity(definition.rarity());
            if (rarity != null) {
                exp += rarity.tinkererExp() * Math.min(entry.getValue(), definition.maxLevel());
            }
        }
        return exp > 0 ? new Reward(null, exp) : null;
    }

    @Override
    protected void refresh() {
        ConfigurationSection section = plugin.settings().menu("tinkerer");
        ItemStack filler = filler();
        int totalExp = 0;
        for (int i = 0; i < inventory.getSize(); i++) {
            if (!INPUTS.contains(i)) {
                inventory.setItem(i, filler);
            }
        }
        for (int slot : INPUTS) {
            int output = slot + 5;
            Reward reward = reward(inventory.getItem(slot));
            if (reward == null) {
                inventory.setItem(output, null);
                continue;
            }
            totalExp += reward.exp();
            if (reward.item() != null) {
                inventory.setItem(output, reward.item());
            } else {
                inventory.setItem(output, icon(Material.EXPERIENCE_BOTTLE, "<!italic><green>+" + reward.exp() + " levels",
                        List.of(), Map.of()));
            }
        }
        inventory.setItem(ACCEPT, icon(Material.LIME_DYE, section.getString("accept-name", "Trade"),
                section.getStringList("accept-lore"), Map.of("exp", String.valueOf(totalExp))));
        inventory.setItem(INFO, icon(Material.BOOK, section.getString("info-name", "How it works"),
                section.getStringList("info-lore"), Map.of()));
    }

    @Override
    protected void onButton(int slot, InventoryClickEvent event) {
        if (slot != ACCEPT) {
            return;
        }
        int count = 0;
        int exp = 0;
        List<ItemStack> rewards = new ArrayList<>();
        for (int input : INPUTS) {
            ItemStack item = inventory.getItem(input);
            Reward reward = reward(item);
            if (reward == null) {
                continue;
            }
            inventory.setItem(input, null);
            count += item.getAmount();
            exp += reward.exp();
            if (reward.item() != null) {
                rewards.add(reward.item());
            }
        }
        if (count == 0) {
            Messages.send(player, plugin.settings(), "tinkerer-nothing");
            Sounds.play(player, plugin.settings().sound("fail"));
            return;
        }
        if (exp > 0) {
            player.giveExpLevels(exp);
        }
        for (ItemStack reward : rewards) {
            plugin.apply().give(player, reward);
        }
        Messages.send(player, plugin.settings(), "tinkerer-done", Messages.of("count", String.valueOf(count)));
        Sounds.play(player, plugin.settings().sound("buy"));
        refresh();
    }
}
