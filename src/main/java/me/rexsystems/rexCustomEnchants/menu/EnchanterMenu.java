package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.hook.Wallet;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.Sounds;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Buy a random book of a rarity. */
public final class EnchanterMenu extends Menu {

    private final Map<Integer, Rarity> slots = new HashMap<>();

    public EnchanterMenu(RexCustomEnchants plugin, Player player) {
        super(plugin, player);
        ConfigurationSection section = plugin.settings().menu("enchanter");
        create(section.getInt("rows", 3), section.getString("title", "Enchanter"));
        render();
    }

    private void render() {
        ConfigurationSection section = plugin.settings().menu("enchanter");
        fill();
        slots.clear();
        ConfigurationSection slotSection = section.getConfigurationSection("slots");
        if (slotSection == null) {
            return;
        }
        for (String key : slotSection.getKeys(false)) {
            Rarity rarity = plugin.registry().rarity(key);
            int slot = slotSection.getInt(key, -1);
            if (rarity == null || slot < 0 || slot >= inventory.getSize()
                    || plugin.registry().obtainable(rarity.id()).isEmpty()) {
                continue;
            }
            boolean afford = plugin.wallet().has(player, rarity.enchanterCost());
            Map<String, String> values = Map.of(
                    "color", rarity.color(),
                    "rarity", rarity.name(),
                    "price", plugin.settings().formatPrice(rarity.enchanterCost()),
                    "status", afford ? section.getString("can-buy", "") : section.getString("cannot-buy", ""));
            Material material = SpecialItems.material(rarity.material(), Material.ENCHANTED_BOOK);
            ItemStack icon = icon(material, section.getString("item-name", "{rarity}"),
                    section.getStringList("item-lore"), values);
            icon.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            inventory.setItem(slot, icon);
            slots.put(slot, rarity);
        }
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClickedInventory() != inventory) {
            return;
        }
        Rarity rarity = slots.get(event.getSlot());
        if (rarity == null) {
            return;
        }
        double price = rarity.enchanterCost();
        ItemStack book = plugin.specialItems().randomBook(rarity.id());
        if (book == null) {
            return;
        }
        Map<String, String> values = new HashMap<>(Map.of("color", rarity.color(), "rarity", rarity.name(),
                "price", plugin.settings().formatPrice(price)));
        Wallet.Result result = plugin.wallet().charge(player, price);
        if (result == Wallet.Result.NO_ECONOMY) {
            Messages.send(player, plugin.settings(), "vault-missing");
            return;
        }
        if (result == Wallet.Result.TOO_POOR) {
            Messages.send(player, plugin.settings(), "cannot-afford", values);
            Sounds.play(player, plugin.settings().sound("fail"));
            return;
        }
        plugin.apply().give(player, book);
        Messages.send(player, plugin.settings(), "bought", values);
        Sounds.play(player, plugin.settings().sound("buy"));
        render();
    }

    /** Lines shown on a rarity in the menu; exposed for tests of the config. */
    static List<String> lore(ConfigurationSection section) {
        return section.getStringList("item-lore");
    }
}
