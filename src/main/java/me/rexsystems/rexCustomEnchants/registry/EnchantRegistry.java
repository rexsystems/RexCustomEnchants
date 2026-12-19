package me.rexsystems.rexCustomEnchants.registry;

import me.rexsystems.rexCustomEnchants.core.DefinitionParser;
import me.rexsystems.rexCustomEnchants.core.EnchantCodec;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.Numbers;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.logging.Logger;

/** Holds the rarities and enchants. Replaced as a whole on reload, so readers never see half a reload. */
public final class EnchantRegistry {

    private final Map<String, Rarity> rarities;
    private final Map<String, EnchantDefinition> enchants;
    private final List<String> warnings;

    private EnchantRegistry(Map<String, Rarity> rarities, Map<String, EnchantDefinition> enchants, List<String> warnings) {
        this.rarities = rarities;
        this.enchants = enchants;
        this.warnings = warnings;
    }

    public static EnchantRegistry load(ConfigurationSection config, File enchantFolder, Predicate<String> effectKnown,
                                       Logger logger) {
        List<String> warnings = new ArrayList<>();
        Map<String, Rarity> rarities = loadRarities(config.getConfigurationSection("rarities"), warnings);
        Map<String, EnchantDefinition> enchants = new LinkedHashMap<>();

        File[] files = enchantFolder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (File file : files) {
                YamlConfiguration yaml = new YamlConfiguration();
                try {
                    yaml.load(file);
                } catch (Exception e) {
                    warnings.add(file.getName() + ": can't be read: " + e.getMessage());
                    continue;
                }
                for (String id : yaml.getKeys(false)) {
                    ConfigurationSection section = yaml.getConfigurationSection(id);
                    if (section == null) {
                        warnings.add(file.getName() + ": '" + id + "' is not a section");
                        continue;
                    }
                    DefinitionParser.Result result = DefinitionParser.parse(id, toMap(section), rarities.keySet(),
                            effectKnown);
                    for (String warning : result.warnings()) {
                        warnings.add(file.getName() + ": " + warning);
                    }
                    if (!result.ok()) {
                        continue;
                    }
                    if (enchants.containsKey(result.definition().id())) {
                        warnings.add(file.getName() + ": enchant '" + id + "' is defined twice, keeping the first");
                        continue;
                    }
                    enchants.put(result.definition().id(), result.definition());
                }
            }
        }
        for (EnchantDefinition definition : enchants.values()) {
            for (String conflict : definition.conflicts()) {
                if (!enchants.containsKey(conflict)) {
                    warnings.add(definition.id() + ": conflicts with unknown enchant '" + conflict + "'");
                }
            }
        }
        for (String warning : warnings) {
            logger.warning(warning);
        }
        return new EnchantRegistry(Collections.unmodifiableMap(rarities), Collections.unmodifiableMap(enchants),
                Collections.unmodifiableList(warnings));
    }

    static Map<String, Rarity> loadRarities(ConfigurationSection section, List<String> warnings) {
        List<Rarity> list = new ArrayList<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection s = section.getConfigurationSection(key);
                if (s == null) {
                    continue;
                }
                String id = EnchantCodec.normalizeId(key);
                int[] success = range(s.getString("success", "50-100"), 50, 100);
                int[] destroy = range(s.getString("destroy", "0-20"), 0, 20);
                int[] dust = range(s.getString("dust", "1-5"), 1, 5);
                list.add(new Rarity(id, s.getString("name", DefinitionParser.prettify(id)),
                        s.getString("color", "<white>"), s.getInt("order", list.size() + 1), s.getDouble("weight", 10),
                        success[0], success[1], destroy[0], destroy[1], dust[0], dust[1],
                        s.getDouble("enchanter-cost", 20), s.getDouble("alchemist-cost", 5), s.getInt("tinkerer-exp", 3),
                        s.getString("material", "ENCHANTED_BOOK"), s.getInt("custom-model-data", 0)));
            }
        }
        if (list.isEmpty()) {
            warnings.add("No rarities in config.yml, adding a 'common' rarity so enchants can load");
            list.add(new Rarity("common", "Common", "<gray>", 1, 1, 50, 100, 0, 20, 1, 5, 20, 5, 3,
                    "ENCHANTED_BOOK", 0));
        }
        list.sort(Comparator.comparingInt(Rarity::order));
        Map<String, Rarity> out = new LinkedHashMap<>();
        for (Rarity rarity : list) {
            out.put(rarity.id(), rarity);
        }
        return out;
    }

    static int[] range(String raw, int fallbackMin, int fallbackMax) {
        if (raw == null) {
            return new int[]{fallbackMin, fallbackMax};
        }
        String text = raw.replace("%", "").trim();
        int dash = text.indexOf('-', 1);
        if (dash < 0) {
            int value = Numbers.parseInt(text, fallbackMin);
            return new int[]{value, value};
        }
        int min = Numbers.parseInt(text.substring(0, dash), fallbackMin);
        int max = Numbers.parseInt(text.substring(dash + 1), fallbackMax);
        return new int[]{Math.min(min, max), Math.max(min, max)};
    }

    /** Turns a config section into plain maps and lists, the shape the parser reads. */
    public static Map<String, Object> toMap(ConfigurationSection section) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            if (value instanceof ConfigurationSection child) {
                out.put(key, toMap(child));
            } else {
                out.put(key, value);
            }
        }
        return out;
    }

    public Map<String, Rarity> rarities() {
        return rarities;
    }

    public Rarity rarity(String id) {
        return id == null ? null : rarities.get(id.toLowerCase(Locale.ROOT));
    }

    public EnchantDefinition get(String id) {
        return id == null ? null : enchants.get(EnchantCodec.normalizeId(id));
    }

    public Collection<EnchantDefinition> all() {
        return enchants.values();
    }

    public List<String> warnings() {
        return warnings;
    }

    /** Enchants a random book or loot roll may give for this rarity. */
    public List<EnchantDefinition> obtainable(String rarity) {
        List<EnchantDefinition> out = new ArrayList<>();
        for (EnchantDefinition definition : enchants.values()) {
            if (definition.enabled() && definition.obtainable() && definition.rarity().equals(rarity)) {
                out.add(definition);
            }
        }
        return out;
    }

    /** Enchants a random roll may put on an item of this kind. */
    public List<EnchantDefinition> obtainableFor(ItemGroups.Group group) {
        List<EnchantDefinition> out = new ArrayList<>();
        for (EnchantDefinition definition : enchants.values()) {
            if (definition.enabled() && definition.obtainable() && definition.appliesTo(group)) {
                out.add(definition);
            }
        }
        return out;
    }

    /** Sorted for menus and lists: rarest first, then by name. */
    public List<EnchantDefinition> sorted() {
        List<EnchantDefinition> out = new ArrayList<>(enchants.values());
        out.sort(Comparator.comparingInt((EnchantDefinition d) -> {
            Rarity r = rarities.get(d.rarity());
            return r == null ? 0 : -r.order();
        }).thenComparing(EnchantDefinition::name));
        return out;
    }
}
