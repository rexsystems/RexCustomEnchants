package me.rexsystems.rexCustomEnchants.config;

import me.rexsystems.rexCustomEnchants.core.LoreLayout;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Everything in config.yml except the rarities, read once per reload. */
public final class Settings {

    private final FileConfiguration config;

    public final int slotsDefault;
    public final int slotsMax;
    public final int slotsPermissionMax;

    public final boolean combineSameLevel;
    public final boolean failureRemovesSlot;
    public final boolean favorLowLevels;

    public final LoreLayout.Options lore;
    public final boolean glint;

    public final double maxDamageMultiplier;
    public final double maxDamageReduction;
    public final boolean nearbyHitsPlayers;
    public final boolean nearbySkipsFriendly;
    public final int maxExtraBlocks;
    public final Set<String> unbreakableBlocks;
    public final Set<String> disabledWorlds;
    public final boolean notifyEnabled;
    public final String notifyFormat;
    public final boolean volleyCopiesEnchants;

    public final boolean placedTracking;
    public final List<String> placedPatterns;

    public final boolean tableEnabled;
    public final double tableChance;
    public final boolean lootEnabled;
    public final double lootChance;
    public final boolean mobDropsEnabled;
    public final double mobDropsChance;
    public final boolean fishingLootEnabled;
    public final double fishingLootChance;

    public final boolean anvilCombine;
    public final int anvilCostPerEnchant;
    public final boolean grindstoneRemove;

    public final Currency currency;
    private final Map<Currency, String> currencyFormat = new HashMap<>();

    public final boolean tinkererEnabled;
    public final boolean tinkererBooksToDust;
    public final boolean alchemistEnabled;
    public final boolean alchemistAverage;
    public final boolean enchanterEnabled;

    public final boolean holyConsume;
    public final int blackSuccess;
    public final int blackDestroy;

    private final Map<String, ItemTemplate> items = new HashMap<>();
    public final String bookDescriptionFormat;

    private final Map<String, String> sounds = new HashMap<>();
    private final String prefix;

    public Settings(FileConfiguration config) {
        this.config = config;

        slotsDefault = Math.max(1, config.getInt("slots.default", 6));
        slotsMax = Math.max(slotsDefault, config.getInt("slots.max", 12));
        slotsPermissionMax = Math.max(0, Math.min(100, config.getInt("slots.permission-max", 20)));

        combineSameLevel = config.getBoolean("books.combine-same-level", true);
        failureRemovesSlot = config.getBoolean("books.failure-removes-slot", false);
        favorLowLevels = config.getBoolean("books.favor-low-levels", true);

        lore = new LoreLayout.Options(
                config.getString("lore.enchant-format", "<!italic>{color}{name} {level}"),
                config.getBoolean("lore.roman-levels", true),
                config.getBoolean("lore.hide-level-one", true),
                config.getBoolean("lore.show-descriptions", false),
                config.getString("lore.description-format", "<!italic><dark_gray>  {line}"),
                config.getString("lore.slots-format", "<!italic><dark_gray>Enchant slots: <gray>{used}/{max}"),
                config.getBoolean("lore.show-slots", true),
                config.getString("lore.protected-line", ""),
                config.getString("lore.holy-line", ""),
                config.getBoolean("lore.blank-line-after", false));
        glint = config.getBoolean("lore.glint", true);

        maxDamageMultiplier = Math.max(1.0, config.getDouble("effects.max-damage-multiplier", 3.0));
        maxDamageReduction = Math.max(0, Math.min(1.0, config.getDouble("effects.max-damage-reduction", 0.8)));
        nearbyHitsPlayers = config.getBoolean("effects.nearby-hits-players", true);
        nearbySkipsFriendly = config.getBoolean("effects.nearby-skips-friendly", true);
        maxExtraBlocks = Math.max(0, Math.min(512, config.getInt("effects.max-extra-blocks", 64)));
        unbreakableBlocks = upperSet(config.getStringList("effects.unbreakable-blocks"));
        disabledWorlds = lowerSet(config.getStringList("effects.disabled-worlds"));
        notifyEnabled = config.getBoolean("effects.trigger-notification.enabled", false);
        notifyFormat = config.getString("effects.trigger-notification.format", "<gray>{color}{name}");
        volleyCopiesEnchants = config.getBoolean("effects.volley-copies-enchants", true);

        placedTracking = config.getBoolean("placed-block-tracking.enabled", true);
        placedPatterns = new ArrayList<>(upperSet(config.getStringList("placed-block-tracking.blocks")));

        tableEnabled = config.getBoolean("enchanting-table.enabled", true);
        tableChance = config.getDouble("enchanting-table.chance", 35);
        lootEnabled = config.getBoolean("loot-chests.enabled", true);
        lootChance = config.getDouble("loot-chests.chance", 12);
        mobDropsEnabled = config.getBoolean("mob-drops.enabled", true);
        mobDropsChance = config.getDouble("mob-drops.chance", 0.4);
        fishingLootEnabled = config.getBoolean("fishing-loot.enabled", true);
        fishingLootChance = config.getDouble("fishing-loot.chance", 1.0);

        anvilCombine = config.getBoolean("anvil.combine-items", true);
        anvilCostPerEnchant = Math.max(0, config.getInt("anvil.cost-per-enchant", 2));
        grindstoneRemove = config.getBoolean("grindstone.remove-custom", true);

        currency = Currency.parse(config.getString("economy.currency", "EXP_LEVELS"));
        currencyFormat.put(Currency.EXP_LEVELS, config.getString("economy.format.EXP_LEVELS", "{amount} levels"));
        currencyFormat.put(Currency.EXP_POINTS, config.getString("economy.format.EXP_POINTS", "{amount} XP"));
        currencyFormat.put(Currency.VAULT, config.getString("economy.format.VAULT", "${amount}"));

        tinkererEnabled = config.getBoolean("tinkerer.enabled", true);
        tinkererBooksToDust = !"EXP".equalsIgnoreCase(config.getString("tinkerer.book-reward", "DUST"));
        alchemistEnabled = config.getBoolean("alchemist.enabled", true);
        alchemistAverage = !"HIGHEST".equalsIgnoreCase(config.getString("alchemist.book-success", "AVERAGE"));
        enchanterEnabled = config.getBoolean("enchanter.enabled", true);

        holyConsume = config.getBoolean("holy-scroll.consume-on-use", true);
        blackSuccess = Math.max(0, Math.min(100, config.getInt("black-scroll.success", 90)));
        blackDestroy = Math.max(0, Math.min(100, config.getInt("black-scroll.destroy", 0)));

        ConfigurationSection itemSection = config.getConfigurationSection("items");
        if (itemSection != null) {
            for (String key : itemSection.getKeys(false)) {
                ConfigurationSection s = itemSection.getConfigurationSection(key);
                if (s == null) {
                    continue;
                }
                items.put(key.toLowerCase(Locale.ROOT), new ItemTemplate(
                        s.getString("material", "PAPER"),
                        s.getInt("custom-model-data", 0),
                        s.getString("name", key),
                        s.getStringList("lore")));
            }
        }
        bookDescriptionFormat = config.getString("items.book.description-format", "<!italic><gray>{line}");

        ConfigurationSection soundSection = config.getConfigurationSection("sounds");
        if (soundSection != null) {
            for (String key : soundSection.getKeys(false)) {
                sounds.put(key, soundSection.getString(key, ""));
            }
        }
        prefix = config.getString("messages.prefix", "");
    }

    public ItemTemplate item(String key) {
        ItemTemplate template = items.get(key);
        return template != null ? template : new ItemTemplate("PAPER", 0, key, Collections.emptyList());
    }

    public String sound(String key) {
        return sounds.getOrDefault(key, "");
    }

    public String formatPrice(double amount) {
        String number = currency == Currency.VAULT
                ? me.rexsystems.rexCustomEnchants.core.Numbers.format(amount)
                : String.valueOf((int) Math.ceil(amount));
        return currencyFormat.getOrDefault(currency, "{amount}").replace("{amount}", number);
    }

    public String message(String key) {
        return config.getString("messages." + key, "").replace("{prefix}", prefix);
    }

    public List<String> messageList(String key) {
        List<String> out = new ArrayList<>();
        for (String line : config.getStringList("messages." + key)) {
            out.add(line.replace("{prefix}", prefix));
        }
        return out;
    }

    public ConfigurationSection menu(String name) {
        ConfigurationSection section = config.getConfigurationSection("menus." + name);
        return section != null ? section : config.createSection("menus." + name);
    }

    public ConfigurationSection raw() {
        return config;
    }

    private static Set<String> upperSet(List<String> list) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : list) {
            out.add(s.trim().toUpperCase(Locale.ROOT));
        }
        return out;
    }

    private static Set<String> lowerSet(List<String> list) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : list) {
            out.add(s.trim().toLowerCase(Locale.ROOT));
        }
        return out;
    }
}
