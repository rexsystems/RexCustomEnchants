package me.rexsystems.rexCustomEnchants.menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/** Sends clicks in this plugin's menus to the menu that owns them. */
public final class MenuListener implements Listener {

    private static Menu menu(org.bukkit.inventory.InventoryView view) {
        InventoryHolder holder = view.getTopInventory().getHolder(false);
        return holder instanceof Menu menu ? menu : null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menu(event.getView());
        if (menu != null) {
            menu.onClick(event);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(InventoryDragEvent event) {
        Menu menu = menu(event.getView());
        if (menu != null) {
            menu.onDrag(event);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        Menu menu = menu(event.getView());
        if (menu != null) {
            menu.onClose(event);
        }
    }

    /** Closes every open menu, which hands items in input slots back. Used on disable and reload. */
    public static void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (menu(player.getOpenInventory()) != null) {
                try {
                    player.closeInventory();
                } catch (RuntimeException ignored) {
                    // Folia: not on the player's thread; the close at logout hands the items back.
                }
            }
        }
    }
}
