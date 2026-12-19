package me.rexsystems.rexCustomEnchants.item;

import java.util.Locale;

/** Items this plugin makes, stored on the item so renaming never breaks them. */
public enum SpecialType {
    BOOK("book"),
    DUST("dust"),
    MYSTERY_DUST("mystery-dust"),
    WHITE_SCROLL("white-scroll"),
    BLACK_SCROLL("black-scroll"),
    TRANSMOG_SCROLL("transmog-scroll"),
    HOLY_SCROLL("holy-scroll"),
    RANDOMIZER_SCROLL("randomizer-scroll"),
    ORB("orb");

    private final String configKey;

    SpecialType(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }

    public static SpecialType parse(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return valueOf(raw.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Scroll names for /ce scroll. */
    public static SpecialType scroll(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "white", "whitescroll" -> WHITE_SCROLL;
            case "black", "blackscroll" -> BLACK_SCROLL;
            case "transmog", "transmogscroll" -> TRANSMOG_SCROLL;
            case "holy", "holyscroll" -> HOLY_SCROLL;
            case "randomizer", "random", "randomizerscroll" -> RANDOMIZER_SCROLL;
            default -> null;
        };
    }
}
