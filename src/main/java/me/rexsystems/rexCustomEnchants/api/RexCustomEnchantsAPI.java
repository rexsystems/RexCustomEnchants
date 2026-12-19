package me.rexsystems.rexCustomEnchants.api;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.effect.EnchantEffect;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The public API. Get it with {@link #get()} once RexCustomEnchants is enabled
 * (add it to depend or softdepend in your plugin.yml).
 *
 * <pre>{@code
 * RexCustomEnchantsAPI api = RexCustomEnchantsAPI.get();
 * api.registerEffect("SHOUT", (ctx, line) -> ctx.player.sendMessage("Hi from " + ctx.enchant.name()));
 * int level = api.getLevel(item, "lifesteal");
 * }</pre>
 * Effects you register can be used in any enchant file, then run /ce reload.
 */
public final class RexCustomEnchantsAPI {

    private static RexCustomEnchantsAPI instance;

    private final RexCustomEnchants plugin;

    private RexCustomEnchantsAPI(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    public static void init(RexCustomEnchants plugin) {
        instance = plugin == null ? null : new RexCustomEnchantsAPI(plugin);
    }

    /** The API, or null when RexCustomEnchants is not enabled. */
    public static @Nullable RexCustomEnchantsAPI get() {
        return instance;
    }

    /** Custom enchants on an item, id to level, in the order they were applied. */
    public @NotNull Map<String, Integer> getEnchants(@Nullable ItemStack item) {
        return new LinkedHashMap<>(plugin.items().enchants(item));
    }

    /** The level of one enchant on an item, 0 when it doesn't have it. */
    public int getLevel(@Nullable ItemStack item, @NotNull String enchant) {
        Integer level = plugin.items().enchants(item).get(enchant.toLowerCase(java.util.Locale.ROOT));
        return level == null ? 0 : level;
    }

    /** Puts an enchant on an item without any checks (like /ce give). Use 0 to remove it. */
    public void setEnchant(@NotNull ItemStack item, @NotNull String enchant, int level) {
        Map<String, Integer> enchants = new LinkedHashMap<>(plugin.items().enchants(item));
        if (level <= 0) {
            enchants.remove(enchant.toLowerCase(java.util.Locale.ROOT));
        } else {
            enchants.put(enchant.toLowerCase(java.util.Locale.ROOT), level);
        }
        plugin.items().setEnchants(item, enchants);
    }

    /** A book for this enchant, or null when there is no such enchant. */
    public @Nullable ItemStack createBook(@NotNull String enchant, int level, int success, int destroy) {
        EnchantDefinition definition = plugin.registry().get(enchant);
        if (definition == null) {
            return null;
        }
        return plugin.specialItems().createBook(definition, Math.max(1, Math.min(level, definition.maxLevel())),
                success, destroy);
    }

    /** A random book of a rarity, or null when the rarity has no enchants. */
    public @Nullable ItemStack randomBook(@NotNull String rarity) {
        return plugin.specialItems().randomBook(rarity.toLowerCase(java.util.Locale.ROOT));
    }

    public @Nullable EnchantDefinition getEnchant(@NotNull String id) {
        return plugin.registry().get(id);
    }

    public @NotNull Collection<EnchantDefinition> getEnchantments() {
        return plugin.registry().all();
    }

    /**
     * Adds an effect type that enchant files can use, for example
     * {@code MYPLUGIN_FREEZE:{level * 20} @Victim}. Run /ce reload afterwards
     * so enchants that use it load.
     */
    public void registerEffect(@NotNull String type, @NotNull EnchantEffect effect) {
        plugin.effects().register(type, effect);
    }
}
