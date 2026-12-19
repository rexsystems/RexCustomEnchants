package me.rexsystems.rexCustomEnchants.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * One effect line from an enchant, such as {@code POTION:SLOWNESS:{level-1}:60 @Victim}.
 * The type comes first, then arguments split on ':', then an optional target.
 * Colons inside braces do not split, so expressions stay whole.
 */
public record EffectLine(String type, List<String> args, TargetSpec target, String raw) {

    public static EffectLine parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Empty effect line");
        }
        String text = raw.trim();
        TargetSpec target = null;
        int at = text.lastIndexOf(" @");
        if (at < 0 && text.startsWith("@")) {
            throw new IllegalArgumentException("Effect line has no type: " + raw);
        }
        if (at >= 0) {
            String targetText = text.substring(at + 1).trim();
            target = TargetSpec.parse(targetText);
            if (target == null) {
                throw new IllegalArgumentException("Unknown target '" + targetText + "' in: " + raw);
            }
            text = text.substring(0, at).trim();
        }
        List<String> parts = split(text);
        if (parts.isEmpty() || parts.get(0).isBlank()) {
            throw new IllegalArgumentException("Effect line has no type: " + raw);
        }
        String type = parts.get(0).trim().toUpperCase(Locale.ROOT).replace('-', '_');
        List<String> args = new ArrayList<>(parts.subList(1, parts.size()));
        return new EffectLine(type, Collections.unmodifiableList(args), target, raw.trim());
    }

    /** Arguments from {@code index} to the end joined back with ':' (for messages and commands). */
    public String rest(int index) {
        if (index >= args.size()) {
            return "";
        }
        return String.join(":", args.subList(index, args.size()));
    }

    public String arg(int index, String fallback) {
        if (index >= args.size()) {
            return fallback;
        }
        String value = args.get(index).trim();
        return value.isEmpty() ? fallback : value;
    }

    static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth = Math.max(0, depth - 1);
            }
            if (c == ':' && depth == 0) {
                out.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        out.add(current.toString());
        return out;
    }
}
