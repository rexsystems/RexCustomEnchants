package me.rexsystems.rexCustomEnchants.core;

public final class Wildcard {

    private Wildcard() {
    }

    /** Matches {@code text} against a pattern where '*' stands for any run of characters. */
    public static boolean matches(String pattern, String text) {
        if (pattern == null || text == null) {
            return false;
        }
        if (!pattern.contains("*")) {
            return pattern.equals(text);
        }
        String[] parts = pattern.split("\\*", -1);
        int pos = 0;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            if (i == 0) {
                if (!text.startsWith(part)) {
                    return false;
                }
                pos = part.length();
                continue;
            }
            if (i == parts.length - 1) {
                return text.length() - part.length() >= pos && text.endsWith(part);
            }
            int found = text.indexOf(part, pos);
            if (found < 0) {
                return false;
            }
            pos = found + part.length();
        }
        return true;
    }
}
