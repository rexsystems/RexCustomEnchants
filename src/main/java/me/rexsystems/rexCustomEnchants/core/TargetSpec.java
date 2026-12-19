package me.rexsystems.rexCustomEnchants.core;

import java.util.Locale;

/** Who an effect is applied to. */
public record TargetSpec(Kind kind, double radius) {

    public enum Kind { SELF, VICTIM, ATTACKER, NEARBY }

    public static final TargetSpec SELF = new TargetSpec(Kind.SELF, 0);
    public static final TargetSpec VICTIM = new TargetSpec(Kind.VICTIM, 0);

    /** Parses {@code Self}, {@code Victim}, {@code Attacker} or {@code Nearby:4}. Returns null if unknown. */
    public static TargetSpec parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        if (text.startsWith("@")) {
            text = text.substring(1);
        }
        String name = text;
        double radius = 0;
        int sep = indexOfAny(text, ":{(");
        if (sep > 0) {
            name = text.substring(0, sep);
            String number = text.substring(sep + 1).replace("}", "").replace(")", "").trim();
            try {
                radius = Double.parseDouble(number);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        Kind kind = switch (name.toUpperCase(Locale.ROOT)) {
            case "SELF", "PLAYER", "USER" -> Kind.SELF;
            case "VICTIM", "TARGET" -> Kind.VICTIM;
            case "ATTACKER", "DAMAGER" -> Kind.ATTACKER;
            case "NEARBY", "AOE", "AREA" -> Kind.NEARBY;
            default -> null;
        };
        if (kind == null) {
            return null;
        }
        if (kind == Kind.NEARBY) {
            radius = radius <= 0 ? 3 : Math.min(radius, 32);
        }
        return new TargetSpec(kind, radius);
    }

    private static int indexOfAny(String text, String chars) {
        for (int i = 0; i < text.length(); i++) {
            if (chars.indexOf(text.charAt(i)) >= 0) {
                return i;
            }
        }
        return -1;
    }
}
