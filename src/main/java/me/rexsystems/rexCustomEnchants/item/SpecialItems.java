package me.rexsystems.rexCustomEnchants.item;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.ItemTemplate;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.LoreLayout;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Makes and reads books, dust, scrolls and orbs. */
public final class SpecialItems {

    /** A book's contents. */
    public record Book(String enchant, int level, int success, int destroy) {
    }

    private final RexCustomEnchants plugin;

    public SpecialItems(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private Keys keys() {
        return plugin.keys();
    }

    public SpecialType type(ItemStack item) {
        if (ItemService.isEmpty(item) || !item.hasItemMeta()) {
            return null;
        }
        return SpecialType.parse(item.getItemMeta().getPersistentDataContainer().get(keys().type,
                PersistentDataType.STRING));
    }

    public Book book(ItemStack item) {
        if (type(item) != SpecialType.BOOK) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String enchant = pdc.get(keys().bookEnchant, PersistentDataType.STRING);
        if (enchant == null) {
            return null;
        }
        return new Book(enchant, intOf(pdc, keys().bookLevel, 1), intOf(pdc, keys().success, 100),
                intOf(pdc, keys().destroy, 0));
    }

    public String rarityOf(ItemStack item) {
        return item.getItemMeta().getPersistentDataContainer().get(keys().rarity, PersistentDataType.STRING);
    }

    public int percentOf(ItemStack item) {
        return intOf(item.getItemMeta().getPersistentDataContainer(), keys().percent, 0);
    }

    public int slotsOf(ItemStack item) {
        return intOf(item.getItemMeta().getPersistentDataContainer(), keys().slots, 1);
    }

    // ------------------------------------------------------------------ books

    public ItemStack createBook(EnchantDefinition definition, int level, int success, int destroy) {
        Rarity rarity = plugin.registry().rarity(definition.rarity());
        Settings settings = plugin.settings();
        ItemTemplate template = settings.item("book");
        Material material = material(rarity == null ? "ENCHANTED_BOOK" : rarity.material(), Material.ENCHANTED_BOOK);
        ItemStack item = new ItemStack(material);

        String levelText = LoreLayout.levelText(level, definition.maxLevel(), settings.lore);
        Map<String, String> values = new java.util.HashMap<>();
        values.put("color", rarity == null ? "<white>" : rarity.color());
        values.put("rarity", rarity == null ? definition.rarity() : rarity.name());
        values.put("name", definition.name());
        values.put("level", levelText);
        values.put("success", String.valueOf(success));
        values.put("destroy", String.valueOf(destroy));
        values.put("max_level", String.valueOf(definition.maxLevel()));
        values.put("applies", String.join(", ", ItemGroups.describe(definition.groups())));

        List<String> description = new ArrayList<>();
        for (String line : definition.describe(level)) {
            description.add(settings.bookDescriptionFormat.replace("{line}", line));
        }

        item.editMeta(meta -> {
            meta.displayName(TextParser.parse(fill(template.name(), values).replace("  ", " ").stripTrailing()));
            meta.lore(lore(template.lore(), values, description));
            if (rarity != null && rarity.customModelData() > 0) {
                meta.setCustomModelData(rarity.customModelData());
            }
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(keys().type, PersistentDataType.STRING, SpecialType.BOOK.name());
            pdc.set(keys().bookEnchant, PersistentDataType.STRING, definition.id());
            pdc.set(keys().bookLevel, PersistentDataType.INTEGER, level);
            pdc.set(keys().success, PersistentDataType.INTEGER, success);
            pdc.set(keys().destroy, PersistentDataType.INTEGER, destroy);
            pdc.set(keys().rarity, PersistentDataType.STRING, definition.rarity());
        });
        return item;
    }

    /** A book with chances rolled from its rarity. */
    public ItemStack rollBook(EnchantDefinition definition, int level) {
        Rarity rarity = plugin.registry().rarity(definition.rarity());
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int success = rarity == null ? 100 : BookRoll.percent(rarity.successMin(), rarity.successMax(), random);
        int destroy = rarity == null ? 0 : BookRoll.percent(rarity.destroyMin(), rarity.destroyMax(), random);
        return createBook(definition, level, success, destroy);
    }

    /** A random obtainable book of this rarity, or null when the rarity has none. */
    public ItemStack randomBook(String rarityId) {
        List<EnchantDefinition> pool = plugin.registry().obtainable(rarityId);
        if (pool.isEmpty()) {
            return null;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        EnchantDefinition definition = BookRoll.pick(pool, EnchantDefinition::weight, random);
        int level = BookRoll.level(definition.maxLevel(), plugin.settings().favorLowLevels, random);
        return rollBook(definition, level);
    }

    /** A random book with the rarity picked by rarity weight. */
    public ItemStack randomBookAnyRarity() {
        List<Rarity> rarities = new ArrayList<>();
        for (Rarity rarity : plugin.registry().rarities().values()) {
            if (!plugin.registry().obtainable(rarity.id()).isEmpty()) {
                rarities.add(rarity);
            }
        }
        if (rarities.isEmpty()) {
            return null;
        }
        Rarity rarity = BookRoll.pick(rarities, Rarity::weight, ThreadLocalRandom.current());
        return randomBook(rarity.id());
    }

    /** Writes new chances on an existing book and redraws it. */
    public ItemStack withChances(ItemStack book, int success, int destroy) {
        Book data = book(book);
        EnchantDefinition definition = data == null ? null : plugin.registry().get(data.enchant());
        if (definition == null) {
            return book;
        }
        ItemStack fresh = createBook(definition, data.level(), success, destroy);
        fresh.setAmount(book.getAmount());
        return fresh;
    }

    /** Redraws a book after a reload so names and lore match the config. Returns null when not a known book. */
    public ItemStack redraw(ItemStack book) {
        Book data = book(book);
        EnchantDefinition definition = data == null ? null : plugin.registry().get(data.enchant());
        if (definition == null) {
            return null;
        }
        ItemStack fresh = createBook(definition, Math.min(data.level(), definition.maxLevel()), data.success(),
                data.destroy());
        fresh.setAmount(book.getAmount());
        return fresh;
    }

    // ------------------------------------------------------------- dust, scrolls, orbs

    /** Dust for one rarity, or for any book when {@code rarityId} is "any". */
    public ItemStack createDust(String rarityId, int percent) {
        boolean any = rarityId == null || rarityId.equalsIgnoreCase("any");
        Rarity rarity = any ? null : plugin.registry().rarity(rarityId);
        ItemTemplate template = plugin.settings().item(any ? "any-dust" : "dust");
        Map<String, String> values = Map.of(
                "color", rarity == null ? "<yellow>" : rarity.color(),
                "rarity", rarity == null ? "Magic" : rarity.name(),
                "percent", String.valueOf(percent));
        ItemStack item = fromTemplate(template, values);
        item.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(keys().type, PersistentDataType.STRING, SpecialType.DUST.name());
            pdc.set(keys().rarity, PersistentDataType.STRING, any ? "any" : rarity.id());
            pdc.set(keys().percent, PersistentDataType.INTEGER, Math.max(1, Math.min(100, percent)));
        });
        return item;
    }

    public ItemStack createMysteryDust(Rarity rarity) {
        ItemTemplate template = plugin.settings().item("mystery-dust");
        Map<String, String> values = Map.of("color", rarity.color(), "rarity", rarity.name(),
                "min", String.valueOf(rarity.dustMin()), "max", String.valueOf(rarity.dustMax()));
        ItemStack item = fromTemplate(template, values);
        item.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(keys().type, PersistentDataType.STRING, SpecialType.MYSTERY_DUST.name());
            pdc.set(keys().rarity, PersistentDataType.STRING, rarity.id());
        });
        return item;
    }

    public ItemStack createScroll(SpecialType type) {
        Settings settings = plugin.settings();
        Map<String, String> values = Map.of("success", String.valueOf(settings.blackSuccess),
                "destroy", String.valueOf(settings.blackDestroy));
        ItemStack item = fromTemplate(settings.item(type.configKey()), values);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(keys().type, PersistentDataType.STRING, type.name()));
        return item;
    }

    public ItemStack createOrb(int slots) {
        Settings settings = plugin.settings();
        int value = Math.max(1, Math.min(50, slots));
        ItemStack item = fromTemplate(settings.item("orb"), Map.of("slots", String.valueOf(value),
                "max", String.valueOf(settings.slotsMax)));
        item.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(keys().type, PersistentDataType.STRING, SpecialType.ORB.name());
            pdc.set(keys().slots, PersistentDataType.INTEGER, value);
        });
        return item;
    }

    // ------------------------------------------------------------------ helpers

    private ItemStack fromTemplate(ItemTemplate template, Map<String, String> values) {
        ItemStack item = new ItemStack(material(template.material(), Material.PAPER));
        item.editMeta(meta -> {
            meta.displayName(TextParser.parse(fill(template.name(), values)));
            meta.lore(lore(template.lore(), values, List.of()));
            if (template.customModelData() > 0) {
                meta.setCustomModelData(template.customModelData());
            }
            hideExtras(meta);
        });
        return item;
    }

    private static void hideExtras(ItemMeta meta) {
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
    }

    private static List<Component> lore(List<String> template, Map<String, String> values, List<String> description) {
        List<Component> out = new ArrayList<>();
        for (String line : template) {
            if (line.contains("{description}")) {
                for (String desc : description) {
                    out.add(TextParser.parse(desc));
                }
                continue;
            }
            out.add(TextParser.parse(fill(line, values)));
        }
        return out;
    }

    static String fill(String text, Map<String, String> values) {
        String out = text;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            out = out.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return out;
    }

    public static Material material(String name, Material fallback) {
        if (name == null) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim());
        return material == null || !material.isItem() || material.isAir() ? fallback : material;
    }

    private static int intOf(PersistentDataContainer pdc, org.bukkit.NamespacedKey key, int fallback) {
        Integer value = pdc.get(key, PersistentDataType.INTEGER);
        return value == null ? fallback : value;
    }
}
