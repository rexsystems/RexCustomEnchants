package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A chest menu owned by this plugin. Clicks are routed here by {@link MenuListener}. */
public abstract class Menu implements InventoryHolder {

    protected final RexCustomEnchants plugin;
    protected final Player player;
    protected Inventory inventory;

    protected Menu(RexCustomEnchants plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    protected void create(int rows, String title) {
        inventory = Bukkit.createInventory(this, Math.max(1, Math.min(6, rows)) * 9, TextParser.parse(title));
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void open() {
        player.openInventory(inventory);
    }

    /** Called for every click while this menu is open, in either inventory. */
    public abstract void onClick(InventoryClickEvent event);

    public void onDrag(InventoryDragEvent event) {
        for (int slot : event.getRawSlots()) {
            if (slot < inventory.getSize()) {
                event.setCancelled(true);
                return;
            }
        }
    }

    public void onClose(InventoryCloseEvent event) {
    }

    // ------------------------------------------------------------------ item helpers

    protected ItemStack filler() {
        Material material = me.rexsystems.rexCustomEnchants.item.SpecialItems.material(
                plugin.settings().raw().getString("menus.filler.material", "GRAY_STAINED_GLASS_PANE"),
                Material.GRAY_STAINED_GLASS_PANE);
        return icon(material, plugin.settings().raw().getString("menus.filler.name", " "), List.of(), Map.of());
    }

    protected void fill() {
        ItemStack filler = filler();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
    }

    protected static ItemStack icon(Material material, String name, List<String> lore, Map<String, String> values) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(TextParser.parse(fill(name, values)));
            List<Component> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(TextParser.parse(fill(line, values)));
            }
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }

    protected static String fill(String text, Map<String, String> values) {
        String out = text == null ? "" : text;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            out = out.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return out;
    }
}
