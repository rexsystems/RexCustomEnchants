package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Which of a player's items count for each kind of trigger. */
public final class Sources {

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};

    private Sources() {
    }

    public static List<TriggerEngine.Source> mainHand(ItemService items, Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        Map<String, Integer> enchants = items.enchants(item);
        return enchants.isEmpty() ? List.of() : List.of(new TriggerEngine.Source(item, EquipmentSlot.HAND, enchants));
    }

    /** Worn armor plus a shield in either hand. */
    public static List<TriggerEngine.Source> armor(ItemService items, Player player) {
        List<TriggerEngine.Source> out = new ArrayList<>(4);
        PlayerInventory inventory = player.getInventory();
        for (EquipmentSlot slot : ARMOR) {
            add(out, items, inventory.getItem(slot), slot);
        }
        for (EquipmentSlot hand : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
            ItemStack item = inventory.getItem(hand);
            if (items.group(item) == ItemGroups.Group.SHIELD) {
                add(out, items, item, hand);
            }
        }
        return out;
    }

    /**
     * Passive effects: worn armor, and the main hand item unless it is armor.
     * A shield in the off hand counts too.
     */
    public static List<TriggerEngine.Source> passive(ItemService items, Player player) {
        List<TriggerEngine.Source> out = armor(items, player);
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemGroups.Group group = items.group(main);
        if (group != null && !ItemGroups.isArmor(group) && group != ItemGroups.Group.SHIELD) {
            add(out, items, main, EquipmentSlot.HAND);
        }
        return out;
    }

    /** The fishing rod in use, main hand first. */
    public static List<TriggerEngine.Source> rod(ItemService items, Player player) {
        PlayerInventory inventory = player.getInventory();
        for (EquipmentSlot hand : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
            ItemStack item = inventory.getItem(hand);
            if (items.group(item) == ItemGroups.Group.FISHING_ROD) {
                List<TriggerEngine.Source> out = new ArrayList<>(1);
                add(out, items, item, hand);
                return out;
            }
        }
        return List.of();
    }

    private static void add(List<TriggerEngine.Source> out, ItemService items, ItemStack item, EquipmentSlot slot) {
        Map<String, Integer> enchants = items.enchants(item);
        if (!enchants.isEmpty()) {
            out.add(new TriggerEngine.Source(item, slot, enchants));
        }
    }
}
