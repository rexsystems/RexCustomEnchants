package me.rexsystems.rexCustomEnchants.item;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.ApplyRules;
import me.rexsystems.rexCustomEnchants.core.EnchantCodec;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.LoreLayout;
import me.rexsystems.rexCustomEnchants.registry.EnchantRegistry;
import me.rexsystems.rexCustomEnchants.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Reads and writes the custom enchants stored on items, and keeps their lore in sync. */
public final class ItemService {

    private final RexCustomEnchants plugin;

    public ItemService(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private Keys keys() {
        return plugin.keys();
    }

    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    public ItemGroups.Group group(ItemStack item) {
        return isEmpty(item) ? null : ItemGroups.of(item.getType().name());
    }

    /** The custom enchants on an item, in the order they were applied. Never null. */
    public Map<String, Integer> enchants(ItemStack item) {
        if (isEmpty(item) || !item.hasItemMeta()) {
            return Collections.emptyMap();
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(keys().enchants, PersistentDataType.STRING);
        return EnchantCodec.decode(raw);
    }

    public boolean hasEnchants(ItemStack item) {
        return !enchants(item).isEmpty();
    }

    /** Saves the enchants and redraws the lore. */
    public void setEnchants(ItemStack item, Map<String, Integer> enchants) {
        if (isEmpty(item)) {
            return;
        }
        item.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            String encoded = EnchantCodec.encode(enchants);
            if (encoded.isEmpty()) {
                pdc.remove(keys().enchants);
            } else {
                pdc.set(keys().enchants, PersistentDataType.STRING, encoded);
            }
            render(meta);
        });
    }

    public int bonusSlots(ItemStack item) {
        return readInt(item, keys().bonusSlots);
    }

    public void setBonusSlots(ItemStack item, int bonus) {
        item.editMeta(meta -> {
            if (bonus == 0) {
                meta.getPersistentDataContainer().remove(keys().bonusSlots);
            } else {
                meta.getPersistentDataContainer().set(keys().bonusSlots, PersistentDataType.INTEGER, bonus);
            }
            render(meta);
        });
    }

    public boolean flag(ItemStack item, org.bukkit.NamespacedKey key) {
        return !isEmpty(item) && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public void setFlag(ItemStack item, org.bukkit.NamespacedKey key, boolean value) {
        item.editMeta(meta -> {
            if (value) {
                meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            } else {
                meta.getPersistentDataContainer().remove(key);
            }
            render(meta);
        });
    }

    public boolean isProtected(ItemStack item) {
        return flag(item, keys().protectedFlag);
    }

    public boolean isHoly(ItemStack item) {
        return flag(item, keys().holy);
    }

    /** Base slots for this player (default or their slots permission) plus the item's orbs, capped. */
    public int maxSlots(Player player, ItemStack item) {
        Settings settings = plugin.settings();
        int base = settings.slotsDefault;
        if (player != null) {
            for (int n = settings.slotsPermissionMax; n > base; n--) {
                if (player.hasPermission("rexcustomenchants.slots." + n)) {
                    base = n;
                    break;
                }
            }
        }
        int total = base + bonusSlots(item);
        return Math.max(1, Math.min(total, Math.max(settings.slotsMax, base)));
    }

    public int usedSlots(ItemStack item) {
        EnchantRegistry registry = plugin.registry();
        return ApplyRules.countKnown(enchants(item), registry::get);
    }

    /** Redraws the lore of an item after its enchants or flags changed. */
    public void refresh(ItemStack item) {
        if (!isEmpty(item)) {
            item.editMeta(this::render);
        }
    }

    private void render(ItemMeta meta) {
        Settings settings = plugin.settings();
        EnchantRegistry registry = plugin.registry();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Map<String, Integer> enchants = EnchantCodec.decode(pdc.get(keys().enchants, PersistentDataType.STRING));
        boolean isProtected = pdc.has(keys().protectedFlag, PersistentDataType.BYTE);
        boolean isHoly = pdc.has(keys().holy, PersistentDataType.BYTE);
        boolean sorted = pdc.has(keys().sorted, PersistentDataType.BYTE);
        Integer bonus = pdc.get(keys().bonusSlots, PersistentDataType.INTEGER);
        int bonusSlots = bonus == null ? 0 : bonus;

        List<LoreLayout.Entry> entries = LoreLayout.entries(enchants, registry::get, registry::rarity);
        List<String> lines;
        if (entries.isEmpty() && !isProtected && !isHoly && bonusSlots == 0) {
            lines = List.of();
        } else {
            int max = Math.max(1, Math.min(settings.slotsDefault + bonusSlots,
                    Math.max(settings.slotsMax, settings.slotsDefault)));
            lines = LoreLayout.build(entries, settings.lore, sorted, entries.size(), max, isProtected, isHoly);
        }

        Integer previousRaw = pdc.get(keys().loreLines, PersistentDataType.INTEGER);
        int previous = previousRaw == null ? 0 : previousRaw;
        List<Component> fresh = new ArrayList<>();
        for (String line : lines) {
            fresh.add(TextParser.parse(line));
        }
        List<Component> current = meta.hasLore() && meta.lore() != null ? meta.lore() : List.of();
        List<Component> updated = LoreLayout.replaceBlock(current, previous, fresh);
        meta.lore(updated.isEmpty() ? null : updated);
        if (fresh.isEmpty()) {
            pdc.remove(keys().loreLines);
        } else {
            pdc.set(keys().loreLines, PersistentDataType.INTEGER, fresh.size());
        }

        boolean ownsGlint = pdc.has(keys().glint, PersistentDataType.BYTE);
        if (settings.glint && !entries.isEmpty()) {
            if (!meta.hasEnchantmentGlintOverride() || ownsGlint) {
                meta.setEnchantmentGlintOverride(true);
                pdc.set(keys().glint, PersistentDataType.BYTE, (byte) 1);
            }
        } else if (ownsGlint) {
            meta.setEnchantmentGlintOverride(null);
            pdc.remove(keys().glint);
        }
    }

    /** Removes every trace of this plugin from an item (grindstone). */
    public void strip(ItemStack item) {
        item.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.remove(keys().enchants);
            pdc.remove(keys().bonusSlots);
            pdc.remove(keys().protectedFlag);
            pdc.remove(keys().holy);
            pdc.remove(keys().sorted);
            render(meta);
        });
    }

    private int readInt(ItemStack item, org.bukkit.NamespacedKey key) {
        if (isEmpty(item) || !item.hasItemMeta()) {
            return 0;
        }
        Integer value = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        return value == null ? 0 : value;
    }
}
