package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.hook.Wallet;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.item.SpecialType;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.Sounds;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Two equal books make one book a level higher; two dusts of a rarity add up. */
public final class AlchemistMenu extends InputMenu {

    private static final int LEFT = 11;
    private static final int RIGHT = 15;
    private static final int RESULT = 13;
    private static final int CONFIRM = 22;
    private static final Set<Integer> INPUTS = new LinkedHashSet<>(java.util.List.of(LEFT, RIGHT));

    /** A possible combination: the result and its price. */
    record Combination(ItemStack result, double price) {
    }

    public AlchemistMenu(RexCustomEnchants plugin, Player player) {
        super(plugin, player);
        create(3, plugin.settings().menu("alchemist").getString("title", "Alchemist"));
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
        return type == SpecialType.BOOK || type == SpecialType.DUST;
    }

    Combination combination() {
        ItemStack a = inventory.getItem(LEFT);
        ItemStack b = inventory.getItem(RIGHT);
        if (ItemService.isEmpty(a) || ItemService.isEmpty(b) || a.getAmount() != 1 || b.getAmount() != 1) {
            return null;
        }
        SpecialItems special = plugin.specialItems();
        SpecialType type = special.type(a);
        if (type != special.type(b)) {
            return null;
        }
        if (type == SpecialType.BOOK) {
            SpecialItems.Book x = special.book(a);
            SpecialItems.Book y = special.book(b);
            if (x == null || y == null || !x.enchant().equals(y.enchant()) || x.level() != y.level()) {
                return null;
            }
            EnchantDefinition definition = plugin.registry().get(x.enchant());
            if (definition == null || x.level() >= definition.maxLevel()) {
                return null;
            }
            int success = plugin.settings().alchemistAverage ? (x.success() + y.success()) / 2
                    : Math.max(x.success(), y.success());
            int destroy = plugin.settings().alchemistAverage ? (x.destroy() + y.destroy()) / 2
                    : Math.min(x.destroy(), y.destroy());
            Rarity rarity = plugin.registry().rarity(definition.rarity());
            return new Combination(special.createBook(definition, x.level() + 1, success, destroy),
                    rarity == null ? 0 : rarity.alchemistCost());
        }
        if (type == SpecialType.DUST) {
            String ra = special.rarityOf(a);
            String rb = special.rarityOf(b);
            if (ra == null || !ra.equals(rb)) {
                return null;
            }
            int percent = Math.min(100, special.percentOf(a) + special.percentOf(b));
            Rarity rarity = plugin.registry().rarity(ra);
            if (rarity == null && !"any".equals(ra)) {
                return null;
            }
            return new Combination(special.createDust(ra, percent), rarity == null ? 0 : rarity.alchemistCost());
        }
        return null;
    }

    @Override
    protected void refresh() {
        ConfigurationSection section = plugin.settings().menu("alchemist");
        ItemStack filler = filler();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (!INPUTS.contains(i)) {
                inventory.setItem(i, filler);
            }
        }
        Combination combination = combination();
        if (combination == null) {
            inventory.setItem(RESULT, null);
            inventory.setItem(CONFIRM, icon(Material.BARRIER, section.getString("nothing-name", "Nothing to combine"),
                    section.getStringList("nothing-lore"), Map.of()));
            return;
        }
        inventory.setItem(RESULT, combination.result());
        inventory.setItem(CONFIRM, icon(Material.LIME_DYE, section.getString("accept-name", "Combine"),
                section.getStringList("accept-lore"),
                Map.of("price", plugin.settings().formatPrice(combination.price()))));
    }

    @Override
    protected void onButton(int slot, InventoryClickEvent event) {
        if (slot != CONFIRM) {
            return;
        }
        Combination combination = combination();
        if (combination == null) {
            Messages.send(player, plugin.settings(), "alchemist-invalid");
            Sounds.play(player, plugin.settings().sound("fail"));
            return;
        }
        Wallet.Result result = plugin.wallet().charge(player, combination.price());
        if (result == Wallet.Result.NO_ECONOMY) {
            Messages.send(player, plugin.settings(), "vault-missing");
            return;
        }
        if (result == Wallet.Result.TOO_POOR) {
            Messages.send(player, plugin.settings(), "cannot-afford",
                    Messages.of("price", plugin.settings().formatPrice(combination.price())));
            Sounds.play(player, plugin.settings().sound("fail"));
            return;
        }
        inventory.setItem(LEFT, null);
        inventory.setItem(RIGHT, null);
        plugin.apply().give(player, combination.result());
        String name = combination.result().getItemMeta().hasDisplayName()
                ? MiniMessage.miniMessage().serialize(combination.result().getItemMeta().displayName()) : "";
        Messages.send(player, plugin.settings(), "alchemist-done", Messages.of("result", name));
        Sounds.play(player, plugin.settings().sound("success"));
        refresh();
    }
}
