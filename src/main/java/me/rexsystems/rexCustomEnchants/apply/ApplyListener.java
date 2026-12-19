package me.rexsystems.rexCustomEnchants.apply;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.SpecialType;
import me.rexsystems.rexCustomEnchants.util.Messages;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Drag a book, dust, scroll or orb onto an item in your inventory to use it. */
public final class ApplyListener implements Listener {

    private final RexCustomEnchants plugin;

    public ApplyListener(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (!(event.getClickedInventory() instanceof PlayerInventory)) {
            return;
        }
        ItemStack cursor = event.getCursor();
        ItemStack target = event.getCurrentItem();
        if (ItemService.isEmpty(cursor) || ItemService.isEmpty(target)) {
            return;
        }
        SpecialType type = plugin.specialItems().type(cursor);
        if (type == null || type == SpecialType.MYSTERY_DUST) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE) {
            Messages.send(player, plugin.settings(), "creative");
            return;
        }
        ApplyService.Outcome outcome = plugin.apply().use(player, cursor.clone(), target.clone());
        if (!outcome.handled()) {
            return;
        }
        event.setCancelled(true);
        event.setCurrentItem(outcome.target());
        player.setItemOnCursor(outcome.cursor());
        player.updateInventory();
    }

    /** Right click to open mystery dust; also stops special items from doing their vanilla thing. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = event.getHand();
        if (hand == null) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItem(hand);
        SpecialType type = plugin.specialItems().type(item);
        if (type == null) {
            return;
        }
        event.setCancelled(true);
        if (type == SpecialType.MYSTERY_DUST && player.hasPermission("rexcustomenchants.use")) {
            player.getInventory().setItem(hand, plugin.apply().openMysteryDust(player, item.clone()));
        }
    }
}
