package me.rexsystems.rexCustomEnchants.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Turns one enchant section from YAML (as plain maps and lists) into an
 * {@link EnchantDefinition}. Every problem is reported with the enchant id and
 * what to fix, and a broken enchant is skipped instead of breaking the rest.
 */
public final class DefinitionParser {

    /** Variables an expression in an effect, chance or cooldown may use. */
    public static final Set<String> VARIABLES = Set.of("level", "damage", "health", "max_health",
            "target_health", "target_max_health", "distance");

    private DefinitionParser() {
    }

    public record Result(EnchantDefinition definition, List<String> warnings) {
        public boolean ok() {
            return definition != null;
        }
    }

    public static Result parse(String rawId, Map<?, ?> map, Set<String> rarities, Predicate<String> effectKnown) {
        List<String> warnings = new ArrayList<>();
        String id = EnchantCodec.normalizeId(rawId);
        if (!EnchantCodec.ID.matcher(id).matches()) {
            warnings.add("Enchant id '" + rawId + "' may only use a-z, 0-9, _ and -");
            return new Result(null, warnings);
        }
        if (map == null) {
            warnings.add(id + ": section is empty");
            return new Result(null, warnings);
        }
        String prefix = id + ": ";

        String name = string(map.get("name"), prettify(id));
        List<String> description = strings(map.get("description"));

        String rarity = string(map.get("rarity"), "").toLowerCase(Locale.ROOT);
        if (!rarities.contains(rarity)) {
            warnings.add(prefix + "unknown rarity '" + rarity + "', use one of " + rarities);
            return new Result(null, warnings);
        }

        int maxLevel = integer(map.get("max-level"), 1);
        if (maxLevel < 1 || maxLevel > 100) {
            warnings.add(prefix + "max-level must be 1 to 100, using 1");
            maxLevel = Math.max(1, Math.min(100, maxLevel));
        }

        Set<String> unknownGroups = new LinkedHashSet<>();
        Set<ItemGroups.Group> groups = ItemGroups.expand(strings(map.get("applies-to")), unknownGroups);
        if (!unknownGroups.isEmpty()) {
            warnings.add(prefix + "unknown item type(s) " + unknownGroups + " in applies-to");
        }
        if (groups.isEmpty()) {
            warnings.add(prefix + "applies-to is empty, so it fits no item");
            return new Result(null, warnings);
        }

        Set<String> conflicts = new LinkedHashSet<>();
        for (String conflict : strings(map.get("conflicts"))) {
            conflicts.add(EnchantCodec.normalizeId(conflict));
        }
        conflicts.remove(id);

        double weight = number(map.get("weight"), 10);
        boolean enabled = bool(map.get("enabled"), true);
        boolean obtainable = bool(map.get("obtainable"), true);
        Set<String> worlds = new LinkedHashSet<>();
        for (String world : strings(map.get("disabled-worlds"))) {
            worlds.add(world.toLowerCase(Locale.ROOT));
        }

        List<TriggerBlock> triggers = new ArrayList<>();
        Object rawTriggers = map.get("triggers");
        if (!(rawTriggers instanceof List<?> list) || list.isEmpty()) {
            warnings.add(prefix + "has no triggers, so it does nothing");
            return new Result(null, warnings);
        }
        int index = 0;
        for (Object entry : list) {
            index++;
            if (!(entry instanceof Map<?, ?> section)) {
                warnings.add(prefix + "trigger #" + index + " is not a section");
                continue;
            }
            TriggerBlock block = parseTrigger(prefix + "trigger #" + index + ": ", section, maxLevel, effectKnown,
                    warnings);
            if (block != null) {
                triggers.add(block);
            }
        }
        if (triggers.isEmpty()) {
            warnings.add(prefix + "no working triggers left, skipped");
            return new Result(null, warnings);
        }

        EnchantDefinition definition = new EnchantDefinition(id, name, Collections.unmodifiableList(description),
                rarity, maxLevel, Collections.unmodifiableSet(groups), Collections.unmodifiableSet(conflicts), weight,
                enabled, obtainable, Collections.unmodifiableSet(worlds), Collections.unmodifiableList(triggers));
        return new Result(definition, warnings);
    }

    private static TriggerBlock parseTrigger(String prefix, Map<?, ?> section, int maxLevel,
                                             Predicate<String> effectKnown, List<String> warnings) {
        Trigger trigger = Trigger.parse(string(section.get("trigger"), ""));
        if (trigger == null) {
            warnings.add(prefix + "unknown trigger '" + section.get("trigger") + "'");
            return null;
        }
        Expression chance = expression(prefix + "chance", section.get("chance"), "100", trigger, warnings);
        Expression cooldown = expression(prefix + "cooldown", section.get("cooldown"), "0", trigger, warnings);
        if (chance == null || cooldown == null) {
            return null;
        }
        List<ConditionSpec> conditions = new ArrayList<>();
        for (String raw : strings(section.get("conditions"))) {
            try {
                conditions.add(ConditionSpec.parse(raw));
            } catch (IllegalArgumentException e) {
                warnings.add(prefix + "condition '" + raw + "': " + e.getMessage());
                return null;
            }
        }
        List<EffectLine> effects = new ArrayList<>();
        for (String raw : strings(section.get("effects"))) {
            EffectLine line;
            try {
                line = EffectLine.parse(raw);
            } catch (IllegalArgumentException e) {
                warnings.add(prefix + e.getMessage());
                return null;
            }
            if (!effectKnown.test(line.type())) {
                warnings.add(prefix + "unknown effect '" + line.type() + "' in '" + raw + "'");
                return null;
            }
            String bad = checkArgs(line, trigger);
            if (bad != null) {
                warnings.add(prefix + bad + " in '" + raw + "'");
                return null;
            }
            effects.add(line);
        }
        if (effects.isEmpty()) {
            warnings.add(prefix + "has no effects");
            return null;
        }
        return new TriggerBlock(trigger, chance, cooldown, Collections.unmodifiableList(conditions),
                Collections.unmodifiableList(effects));
    }

    /** Checks every argument that looks like an expression. */
    private static String checkArgs(EffectLine line, Trigger trigger) {
        for (String arg : line.args()) {
            String text = arg.trim();
            if (!(text.startsWith("{") && text.endsWith("}"))) {
                continue;
            }
            try {
                Expression expression = Expression.parse(text);
                String unknown = unknownVariable(expression, trigger);
                if (unknown != null) {
                    return unknown;
                }
            } catch (ExpressionException e) {
                return e.getMessage();
            }
        }
        return null;
    }

    private static Expression expression(String where, Object raw, String fallback, Trigger trigger,
                                         List<String> warnings) {
        String text = raw == null ? fallback : String.valueOf(raw);
        try {
            Expression expression = Expression.parse(text);
            String unknown = unknownVariable(expression, trigger);
            if (unknown != null) {
                warnings.add(where + ": " + unknown);
                return null;
            }
            return expression;
        } catch (ExpressionException e) {
            warnings.add(where + ": " + e.getMessage());
            return null;
        }
    }

    private static String unknownVariable(Expression expression, Trigger trigger) {
        for (String variable : expression.variables()) {
            if (!VARIABLES.contains(variable)) {
                return "unknown variable '" + variable + "', use one of " + VARIABLES;
            }
            if (variable.equals("damage") && !trigger.hasDamage()) {
                return "'damage' only works with damage triggers, not " + trigger;
            }
        }
        return null;
    }

    public static String prettify(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.split("[_\\-]")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    static String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    static List<String> strings(Object value) {
        if (value == null) {
            return Collections.emptyList();
        }
        if (value instanceof Collection<?> collection) {
            List<String> out = new ArrayList<>();
            for (Object item : collection) {
                if (item != null) {
                    out.add(String.valueOf(item));
                }
            }
            return out;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? Collections.emptyList() : List.of(text);
    }

    static int integer(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Numbers.parseInt(value == null ? null : String.valueOf(value), fallback);
    }

    static double number(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return Numbers.parseDouble(value == null ? null : String.valueOf(value), fallback);
    }

    static boolean bool(Object value, boolean fallback) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value == null) {
            return fallback;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }
}
