package me.rexsystems.rexCustomEnchants.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A condition that must hold for a trigger to fire, such as
 * {@code TARGET_HEALTH_BELOW:30} or {@code !SNEAKING}. A leading '!' negates it.
 */
public record ConditionSpec(String type, List<String> values, boolean negated, String raw) {

    public static final Set<String> KNOWN = Set.of(
            "TARGET_IS", "HEALTH_BELOW", "HEALTH_ABOVE", "TARGET_HEALTH_BELOW", "TARGET_HEALTH_ABOVE",
            "SNEAKING", "IN_WATER", "ON_GROUND", "BLOCKING", "DAY", "NIGHT", "RAINING", "WORLD", "BLOCK",
            "DISTANCE_ABOVE", "DISTANCE_BELOW", "ATTACKER_HOLDING", "TARGET_HOLDING", "PERMISSION", "BIOME",
            "Y_ABOVE", "Y_BELOW", "LIGHT_BELOW", "LIGHT_ABOVE", "TARGET_BURNING", "BURNING");

    /** Conditions that need a number. */
    private static final Set<String> NUMERIC = Set.of("HEALTH_BELOW", "HEALTH_ABOVE", "TARGET_HEALTH_BELOW",
            "TARGET_HEALTH_ABOVE", "DISTANCE_ABOVE", "DISTANCE_BELOW", "Y_ABOVE", "Y_BELOW", "LIGHT_BELOW",
            "LIGHT_ABOVE");

    /** Conditions that need a list of names. */
    private static final Set<String> LISTS = Set.of("TARGET_IS", "WORLD", "BLOCK", "ATTACKER_HOLDING",
            "TARGET_HOLDING", "PERMISSION", "BIOME");

    public static ConditionSpec parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Empty condition");
        }
        String text = raw.trim();
        boolean negated = false;
        if (text.startsWith("!")) {
            negated = true;
            text = text.substring(1).trim();
        }
        String type = text;
        List<String> values = Collections.emptyList();
        int colon = text.indexOf(':');
        if (colon >= 0) {
            type = text.substring(0, colon);
            values = Arrays.stream(text.substring(colon + 1).split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
        type = type.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (!KNOWN.contains(type)) {
            throw new IllegalArgumentException("Unknown condition '" + type + "'");
        }
        if (NUMERIC.contains(type)) {
            if (values.size() != 1) {
                throw new IllegalArgumentException(type + " needs one number, like " + type + ":30");
            }
            try {
                Double.parseDouble(values.get(0));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(type + " needs a number, got '" + values.get(0) + "'");
            }
        }
        if (LISTS.contains(type) && values.isEmpty()) {
            throw new IllegalArgumentException(type + " needs at least one value, like " + type + ":PLAYER");
        }
        return new ConditionSpec(type, values, negated, raw.trim());
    }

    public double number() {
        return values.isEmpty() ? 0 : Double.parseDouble(values.get(0));
    }

    /** True when {@code name} matches one of the values; '*' works as a wildcard. */
    public boolean matchesAny(String name) {
        if (name == null) {
            return false;
        }
        String upper = name.toUpperCase(Locale.ROOT);
        for (String value : values) {
            if (Wildcard.matches(value.toUpperCase(Locale.ROOT), upper)) {
                return true;
            }
        }
        return false;
    }
}
