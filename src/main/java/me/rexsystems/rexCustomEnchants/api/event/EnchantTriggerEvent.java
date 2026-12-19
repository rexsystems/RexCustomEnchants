package me.rexsystems.rexCustomEnchants.api.event;

import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Called when a custom enchant passed its chance and conditions and is about
 * to run its effects. Cancel it to stop the effects, for example in a minigame.
 */
public class EnchantTriggerEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final EnchantDefinition enchant;
    private final int level;
    private final Trigger trigger;
    private final LivingEntity target;
    private boolean cancelled;

    public EnchantTriggerEvent(@NotNull Player player, @NotNull EnchantDefinition enchant, int level,
                               @NotNull Trigger trigger, @Nullable LivingEntity target) {
        super(player);
        this.enchant = enchant;
        this.level = level;
        this.trigger = trigger;
        this.target = target;
    }

    public @NotNull EnchantDefinition getEnchant() {
        return enchant;
    }

    public int getLevel() {
        return level;
    }

    public @NotNull Trigger getTrigger() {
        return trigger;
    }

    /** The other entity involved (the one hit, or the attacker for defense), if any. */
    public @Nullable LivingEntity getTarget() {
        return target;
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
