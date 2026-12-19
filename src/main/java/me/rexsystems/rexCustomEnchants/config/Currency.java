package me.rexsystems.rexCustomEnchants.config;

import java.util.Locale;

public enum Currency {
    EXP_LEVELS, EXP_POINTS, VAULT;

    public static Currency parse(String raw) {
        if (raw == null) {
            return EXP_LEVELS;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "MONEY", "ECONOMY" -> VAULT;
                case "XP", "EXP", "LEVELS" -> EXP_LEVELS;
                default -> EXP_LEVELS;
            };
        }
    }
}
