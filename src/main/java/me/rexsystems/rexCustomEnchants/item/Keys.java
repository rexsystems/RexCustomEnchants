package me.rexsystems.rexCustomEnchants.item;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** Every key this plugin stores on items, projectiles, players and chunks. */
public final class Keys {

    public final NamespacedKey enchants;
    public final NamespacedKey bonusSlots;
    public final NamespacedKey loreLines;
    public final NamespacedKey glint;
    public final NamespacedKey protectedFlag;
    public final NamespacedKey holy;
    public final NamespacedKey sorted;

    public final NamespacedKey type;
    public final NamespacedKey bookEnchant;
    public final NamespacedKey bookLevel;
    public final NamespacedKey success;
    public final NamespacedKey destroy;
    public final NamespacedKey rarity;
    public final NamespacedKey percent;
    public final NamespacedKey slots;

    public final NamespacedKey projectileEnchants;
    public final NamespacedKey volley;
    public final NamespacedKey pendingHoly;
    public final NamespacedKey placedBlocks;

    public Keys(Plugin plugin) {
        enchants = new NamespacedKey(plugin, "enchants");
        bonusSlots = new NamespacedKey(plugin, "bonus_slots");
        loreLines = new NamespacedKey(plugin, "lore_lines");
        glint = new NamespacedKey(plugin, "glint");
        protectedFlag = new NamespacedKey(plugin, "protected");
        holy = new NamespacedKey(plugin, "holy");
        sorted = new NamespacedKey(plugin, "sorted");
        type = new NamespacedKey(plugin, "type");
        bookEnchant = new NamespacedKey(plugin, "book_enchant");
        bookLevel = new NamespacedKey(plugin, "book_level");
        success = new NamespacedKey(plugin, "success");
        destroy = new NamespacedKey(plugin, "destroy");
        rarity = new NamespacedKey(plugin, "rarity");
        percent = new NamespacedKey(plugin, "percent");
        slots = new NamespacedKey(plugin, "slots");
        projectileEnchants = new NamespacedKey(plugin, "projectile_enchants");
        volley = new NamespacedKey(plugin, "volley");
        pendingHoly = new NamespacedKey(plugin, "pending_holy");
        placedBlocks = new NamespacedKey(plugin, "placed_blocks");
    }
}
