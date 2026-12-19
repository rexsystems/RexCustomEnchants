package me.rexsystems.rexCustomEnchants.effect;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.api.event.EnchantTriggerEvent;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.EffectLine;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.core.TriggerBlock;
import me.rexsystems.rexCustomEnchants.registry.EnchantRegistry;
import me.rexsystems.rexCustomEnchants.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Runs the enchants of the items involved in an event. */
public final class TriggerEngine {

    /** Enchants from one item (or a projectile that remembers its bow). */
    public record Source(ItemStack item, EquipmentSlot slot, Map<String, Integer> enchants) {
    }

    private final RexCustomEnchants plugin;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    public TriggerEngine(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    /**
     * Fires {@code ctx.trigger} for every enchant on the sources.
     *
     * @return true when at least one enchant ran
     */
    public boolean fire(EffectContext ctx, List<Source> sources) {
        Settings settings = plugin.settings();
        Player player = ctx.player;
        if (player == null || settings.disabledWorlds.contains(player.getWorld().getName().toLowerCase(Locale.ROOT))) {
            return false;
        }
        EnchantRegistry registry = plugin.registry();
        boolean any = false;
        for (Source source : sources) {
            if (source.enchants().isEmpty()) {
                continue;
            }
            for (Map.Entry<String, Integer> entry : source.enchants().entrySet()) {
                EnchantDefinition definition = registry.get(entry.getKey());
                if (definition == null || !definition.enabled() || !definition.has(ctx.trigger)) {
                    continue;
                }
                if (definition.disabledWorlds().contains(player.getWorld().getName().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                int level = Math.min(entry.getValue(), definition.maxLevel());
                List<TriggerBlock> blocks = definition.triggers();
                for (int i = 0; i < blocks.size(); i++) {
                    TriggerBlock block = blocks.get(i);
                    if (block.trigger() != ctx.trigger) {
                        continue;
                    }
                    if (runBlock(ctx, source, definition, level, block, i)) {
                        any = true;
                    }
                }
            }
        }
        return any;
    }

    private boolean runBlock(EffectContext ctx, Source source, EnchantDefinition definition, int level,
                             TriggerBlock block, int index) {
        ctx.item = source.item();
        ctx.slot = source.slot();
        ctx.enchant = definition;
        ctx.level = level;

        String cooldownKey = ctx.player.getUniqueId() + ":" + definition.id() + ":" + index;
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(cooldownKey);
        if (until != null && until > now) {
            return false;
        }
        try {
            if (!ConditionChecker.all(block.conditions(), ctx)) {
                return false;
            }
            if (!BookRoll.chance(block.chanceAt(level), ThreadLocalRandom.current())) {
                return false;
            }
        } catch (RuntimeException e) {
            plugin.getLogger().warning(definition.id() + ": a condition or chance failed: " + e.getMessage());
            return false;
        }
        EnchantTriggerEvent event = new EnchantTriggerEvent(ctx.player, definition, level, ctx.trigger, ctx.otherParty());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        double cooldown = block.cooldownAt(level);
        if (cooldown > 0) {
            cooldowns.put(cooldownKey, now + (long) (cooldown * 1000));
        }
        EffectRegistry effects = plugin.effects();
        for (EffectLine line : block.effects()) {
            EnchantEffect effect = effects.get(line.type());
            if (effect == null) {
                effects.warnOnce(definition, line, "effect type is not registered any more");
                continue;
            }
            try {
                effect.run(ctx, line);
            } catch (RuntimeException e) {
                effects.warnOnce(definition, line, e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
        if (plugin.settings().notifyEnabled && ctx.trigger != Trigger.PASSIVE) {
            Rarity rarity = plugin.registry().rarity(definition.rarity());
            Messages.actionBar(ctx.player, plugin.settings().notifyFormat, Messages.of(
                    "color", rarity == null ? "" : rarity.color(), "name", definition.name(),
                    "level", String.valueOf(level)));
        }
        return true;
    }

    public void forget(UUID player) {
        String prefix = player + ":";
        cooldowns.keySet().removeIf(key -> key.startsWith(prefix));
    }

    public void clear() {
        cooldowns.clear();
    }
}
