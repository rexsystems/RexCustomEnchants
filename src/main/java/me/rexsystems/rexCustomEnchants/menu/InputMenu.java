package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * A menu with slots players put items into. Only plain moves are allowed so
 * nothing can be duplicated: no collecting, no hotbar swaps, no dropping from
 * the menu, and every item goes back to the player when it closes.
 */
public abstract class InputMenu extends Menu {

    private boolean returned;

    protected InputMenu(RexCustomEnchants plugin, Player player) {
        super(plugin, player);
    }

    protected abstract Set<Integer> inputSlots();

    protected abstract boolean accepts(ItemStack item);

    /** Redraw previews after the inputs changed. */
    protected abstract void refresh();

    /** A click on a top slot that is not an input. */
    protected abstract void onButton(int slot, InventoryClickEvent event);

    @Override
    public void onClick(InventoryClickEvent event) {
        if (event.getClick() == ClickType.DOUBLE_CLICK || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        boolean top = event.getClickedInventory() == inventory;
        if (!top) {
            if (event.getClickedInventory() == null) {
                return;
            }
            if (event.isShiftClick()) {
                event.setCancelled(true);
                moveIn(event);
            }
            return;
        }
        int slot = event.getSlot();
        if (!inputSlots().contains(slot)) {
            event.setCancelled(true);
            onButton(slot, event);
            return;
        }
        InventoryAction action = event.getAction();
        boolean allowed = switch (action) {
            case PICKUP_ALL, PICKUP_HALF, PICKUP_ONE, PICKUP_SOME, MOVE_TO_OTHER_INVENTORY -> true;
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> accepts(event.getCursor());
            default -> false;
        };
        if (!allowed) {
            event.setCancelled(true);
            return;
        }
        later();
    }

    private void moveIn(InventoryClickEvent event) {
        ItemStack item = event.getCurrentItem();
        if (ItemService.isEmpty(item) || !accepts(item)) {
            return;
        }
        for (int slot : inputSlots()) {
            if (ItemService.isEmpty(inventory.getItem(slot))) {
                inventory.setItem(slot, item.clone());
                event.setCurrentItem(null);
                later();
                return;
            }
        }
    }

    @Override
    public void onDrag(InventoryDragEvent event) {
        boolean touchesTop = false;
        for (int raw : event.getRawSlots()) {
            if (raw < inventory.getSize()) {
                touchesTop = true;
                if (!inputSlots().contains(raw)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
        if (touchesTop) {
            if (!accepts(event.getOldCursor())) {
                event.setCancelled(true);
                return;
            }
            later();
        }
    }

    @Override
    public void onClose(InventoryCloseEvent event) {
        giveBack();
    }

    /** Hands every input item back. Safe to call twice. */
    protected void giveBack() {
        if (returned) {
            return;
        }
        returned = true;
        for (int slot : inputSlots()) {
            ItemStack item = inventory.getItem(slot);
            if (!ItemService.isEmpty(item)) {
                inventory.setItem(slot, null);
                for (ItemStack rest : player.getInventory().addItem(item).values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), rest);
                }
            }
        }
    }

    private void later() {
        SchedulerUtils.runForEntityLater(plugin, player, () -> {
            if (!returned && player.getOpenInventory().getTopInventory() == inventory) {
                refresh();
            }
        }, 1L);
    }
}
