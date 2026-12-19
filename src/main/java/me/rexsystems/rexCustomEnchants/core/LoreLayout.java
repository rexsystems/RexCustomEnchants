package me.rexsystems.rexCustomEnchants.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Builds the enchant lines shown at the top of an item's lore, as MiniMessage
 * strings. The plugin remembers how many lines it wrote so it can replace
 * them later without touching lore written by players or other plugins.
 */
public final class LoreLayout {

    public record Options(
            String enchantFormat,
            boolean romanLevels,
            boolean hideLevelOne,
            boolean showDescriptions,
            String descriptionFormat,
            String slotsFormat,
            boolean showSlots,
            String protectedLine,
            String holyLine,
            boolean blankLineAfter
    ) {
    }

    public record Entry(EnchantDefinition definition, Rarity rarity, int level) {
    }

    private LoreLayout() {
    }

    /**
     * @param sortByRarity rarest first; otherwise the order the enchants were applied in
     */
    public static List<String> build(List<Entry> entries, Options options, boolean sortByRarity, int usedSlots,
                                     int maxSlots, boolean isProtected, boolean isHoly) {
        List<Entry> ordered = new ArrayList<>(entries);
        if (sortByRarity) {
            ordered.sort(Comparator.comparingInt((Entry e) -> -e.rarity().order())
                    .thenComparing(e -> e.definition().name()));
        }
        List<String> lines = new ArrayList<>();
        for (Entry entry : ordered) {
            lines.add(enchantLine(entry, options));
            if (options.showDescriptions()) {
                for (String line : entry.definition().describe(entry.level())) {
                    lines.add(options.descriptionFormat().replace("{line}", line)
                            .replace("{color}", entry.rarity().color()));
                }
            }
        }
        if (options.showSlots() && maxSlots > 0 && (usedSlots > 0 || maxSlots > 0)) {
            lines.add(options.slotsFormat()
                    .replace("{used}", String.valueOf(usedSlots))
                    .replace("{max}", String.valueOf(maxSlots))
                    .replace("{left}", String.valueOf(Math.max(0, maxSlots - usedSlots))));
        }
        if (isProtected && !options.protectedLine().isBlank()) {
            lines.add(options.protectedLine());
        }
        if (isHoly && !options.holyLine().isBlank()) {
            lines.add(options.holyLine());
        }
        if (options.blankLineAfter() && !lines.isEmpty()) {
            lines.add("");
        }
        return lines;
    }

    public static String enchantLine(Entry entry, Options options) {
        return options.enchantFormat()
                .replace("{color}", entry.rarity().color())
                .replace("{name}", entry.definition().name())
                .replace("{rarity}", entry.rarity().name())
                .replace("{level}", levelText(entry.level(), entry.definition().maxLevel(), options))
                .replace("  ", " ")
                .stripTrailing();
    }

    public static String levelText(int level, int maxLevel, LoreLayout.Options options) {
        if (options.hideLevelOne() && maxLevel == 1 && level == 1) {
            return "";
        }
        return options.romanLevels() ? Roman.of(level) : String.valueOf(level);
    }

    /**
     * Removes the lines this plugin wrote before (the first {@code previous}
     * lines) and puts the new ones in front of what is left.
     */
    public static <T> List<T> replaceBlock(List<T> current, int previous, List<T> fresh) {
        List<T> out = new ArrayList<>(fresh);
        if (current == null) {
            return out;
        }
        int skip = previous > 0 && previous <= current.size() ? previous : 0;
        out.addAll(current.subList(skip, current.size()));
        return out;
    }

    /** Helper used by tests and the API: entries for a decoded enchant map. */
    public static List<Entry> entries(Map<String, Integer> enchants,
                                      java.util.function.Function<String, EnchantDefinition> lookup,
                                      java.util.function.Function<String, Rarity> rarities) {
        List<Entry> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : enchants.entrySet()) {
            EnchantDefinition definition = lookup.apply(e.getKey());
            if (definition == null) {
                continue;
            }
            Rarity rarity = rarities.apply(definition.rarity());
            if (rarity == null) {
                continue;
            }
            out.add(new Entry(definition, rarity, e.getValue()));
        }
        return out;
    }
}
