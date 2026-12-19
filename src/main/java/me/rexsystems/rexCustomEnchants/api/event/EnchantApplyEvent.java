package me.rexsystems.rexCustomEnchants.api.event;

import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Called when a player drags a book onto an item, before the success roll.
 * Cancel it to stop the book (it is not used up). Change the chances to
 * reward or punish, for example a server-wide luck event.
 */
public class EnchantApplyEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final ItemStack item;
    private final EnchantDefinition enchant;
    private final int level;
    private int success;
    private int destroy;
    private boolean cancelled;

    public EnchantApplyEvent(@NotNull Player player, @NotNull ItemStack item, @NotNull EnchantDefinition enchant,
                             int level, int success, int destroy) {
        super(player);
        this.item = item;
        this.enchant = enchant;
        this.level = level;
        this.success = success;
        this.destroy = destroy;
    }

    /** The item the book goes on. Don't change it here. */
    public @NotNull ItemStack getItem() {
        return item;
    }

    public @NotNull EnchantDefinition getEnchant() {
        return enchant;
    }

    /** The level the item ends up with when the book works. */
    public int getLevel() {
        return level;
    }

    public int getSuccess() {
        return success;
    }

    public void setSuccess(int success) {
        this.success = Math.max(0, Math.min(100, success));
    }

    public int getDestroy() {
        return destroy;
    }

    public void setDestroy(int destroy) {
        this.destroy = Math.max(0, Math.min(100, destroy));
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
