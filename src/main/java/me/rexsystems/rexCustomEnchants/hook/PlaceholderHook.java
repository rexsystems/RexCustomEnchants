package me.rexsystems.rexCustomEnchants.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;

/**
 * %rexcustomenchants_held_count%, _held_slots, _held_max_slots, _held_list,
 * _level_<enchant> (highest on held item or armor), _has_<enchant>, _total.
 */
public final class PlaceholderHook extends PlaceholderExpansion {

    private final RexCustomEnchants plugin;

    public PlaceholderHook(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rexcustomenchants";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("total")) {
            return String.valueOf(plugin.registry().all().size());
        }
        if (!(offline instanceof Player player) || !player.isOnline()) {
            return "";
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        switch (key) {
            case "held_count", "held_slots" -> {
                return String.valueOf(plugin.items().usedSlots(held));
            }
            case "held_max_slots" -> {
                return plugin.items().group(held) == null ? "0" : String.valueOf(plugin.items().maxSlots(player, held));
            }
            case "held_list" -> {
                StringBuilder out = new StringBuilder();
                for (Map.Entry<String, Integer> entry : plugin.items().enchants(held).entrySet()) {
                    EnchantDefinition definition = plugin.registry().get(entry.getKey());
                    if (definition == null) {
                        continue;
                    }
                    if (!out.isEmpty()) {
                        out.append(", ");
                    }
                    out.append(definition.name()).append(' ').append(entry.getValue());
                }
                return out.toString();
            }
            default -> {
            }
        }
        if (key.startsWith("level_") || key.startsWith("has_")) {
            String id = key.substring(key.indexOf('_') + 1);
            int best = 0;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack item;
                try {
                    item = player.getInventory().getItem(slot);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                Integer level = plugin.items().enchants(item).get(id);
                if (level != null) {
                    best = Math.max(best, level);
                }
            }
            return key.startsWith("has_") ? String.valueOf(best > 0) : String.valueOf(best);
        }
        return null;
    }
}
