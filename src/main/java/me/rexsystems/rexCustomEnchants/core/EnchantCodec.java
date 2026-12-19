package me.rexsystems.rexCustomEnchants.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Stores the enchants of an item as one short string, for example
 * {@code lifesteal:3,bleed:1}. The order is the order they were applied in.
 */
public final class EnchantCodec {

    public static final Pattern ID = Pattern.compile("[a-z0-9_\\-]{1,48}");
    public static final int MAX_LEVEL = 255;

    private EnchantCodec() {
    }

    public static Map<String, Integer> decode(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String part : raw.split(",")) {
            int colon = part.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String id = normalizeId(part.substring(0, colon));
            if (!ID.matcher(id).matches()) {
                continue;
            }
            try {
                int level = Integer.parseInt(part.substring(colon + 1).trim());
                if (level > 0) {
                    out.put(id, Math.min(level, MAX_LEVEL));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String encode(Map<String, Integer> enchants) {
        if (enchants == null || enchants.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Integer> entry : enchants.entrySet()) {
            if (entry.getValue() == null || entry.getValue() <= 0) {
                continue;
            }
            String id = normalizeId(entry.getKey());
            if (!ID.matcher(id).matches()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(',');
            }
            out.append(id).append(':').append(Math.min(entry.getValue(), MAX_LEVEL));
        }
        return out.toString();
    }

    public static String normalizeId(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
