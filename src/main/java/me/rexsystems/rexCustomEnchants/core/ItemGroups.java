package me.rexsystems.rexCustomEnchants.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Works out what kind of item a material is from its name alone, so it keeps
 * working when Mojang adds new tiers (copper tools, new armor and so on).
 */
public final class ItemGroups {

    public enum Group {
        SWORD, AXE, MACE, TRIDENT, PICKAXE, SHOVEL, HOE, BOW, CROSSBOW, FISHING_ROD, SHIELD, ELYTRA,
        HELMET, CHESTPLATE, LEGGINGS, BOOTS, SHEARS, SPEAR
    }

    /** Names an enchant may list under applies-to, besides the plain groups. */
    public static final Set<String> ALIASES = Set.of("WEAPON", "MELEE", "ARMOR", "TOOL", "RANGED", "ALL");

    private ItemGroups() {
    }

    public static Group of(String material) {
        if (material == null) {
            return null;
        }
        String m = material.toUpperCase(Locale.ROOT);
        if (m.endsWith("_SWORD")) return Group.SWORD;
        if (m.endsWith("_PICKAXE")) return Group.PICKAXE;
        if (m.endsWith("_AXE")) return Group.AXE;
        if (m.endsWith("_SHOVEL")) return Group.SHOVEL;
        if (m.endsWith("_HOE")) return Group.HOE;
        if (m.endsWith("_SPEAR")) return Group.SPEAR;
        if (m.endsWith("_HELMET") || m.equals("TURTLE_HELMET")) return Group.HELMET;
        if (m.endsWith("_CHESTPLATE")) return Group.CHESTPLATE;
        if (m.endsWith("_LEGGINGS")) return Group.LEGGINGS;
        if (m.endsWith("_BOOTS")) return Group.BOOTS;
        return switch (m) {
            case "MACE" -> Group.MACE;
            case "TRIDENT" -> Group.TRIDENT;
            case "BOW" -> Group.BOW;
            case "CROSSBOW" -> Group.CROSSBOW;
            case "FISHING_ROD" -> Group.FISHING_ROD;
            case "SHIELD" -> Group.SHIELD;
            case "ELYTRA" -> Group.ELYTRA;
            case "SHEARS" -> Group.SHEARS;
            default -> null;
        };
    }

    public static boolean isArmor(Group group) {
        return group == Group.HELMET || group == Group.CHESTPLATE || group == Group.LEGGINGS || group == Group.BOOTS
                || group == Group.ELYTRA;
    }

    /**
     * Expands names from applies-to into groups. Unknown names are returned in
     * {@code unknown} so the loader can warn about them.
     */
    public static Set<Group> expand(Iterable<String> names, Set<String> unknown) {
        Set<Group> out = EnumSet.noneOf(Group.class);
        for (String raw : names) {
            if (raw == null) {
                continue;
            }
            String name = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
            switch (name) {
                case "ALL" -> out.addAll(EnumSet.allOf(Group.class));
                case "WEAPON", "MELEE" -> out.addAll(EnumSet.of(Group.SWORD, Group.AXE, Group.MACE, Group.TRIDENT,
                        Group.SPEAR));
                case "ARMOR" -> out.addAll(EnumSet.of(Group.HELMET, Group.CHESTPLATE, Group.LEGGINGS, Group.BOOTS));
                case "TOOL" -> out.addAll(EnumSet.of(Group.PICKAXE, Group.SHOVEL, Group.AXE, Group.HOE));
                case "RANGED" -> out.addAll(EnumSet.of(Group.BOW, Group.CROSSBOW));
                case "SWORDS" -> out.add(Group.SWORD);
                case "AXES" -> out.add(Group.AXE);
                case "PICKAXES" -> out.add(Group.PICKAXE);
                case "SHOVELS" -> out.add(Group.SHOVEL);
                case "HOES" -> out.add(Group.HOE);
                case "BOWS" -> out.add(Group.BOW);
                case "CROSSBOWS" -> out.add(Group.CROSSBOW);
                case "ROD" -> out.add(Group.FISHING_ROD);
                default -> {
                    try {
                        out.add(Group.valueOf(name));
                    } catch (IllegalArgumentException e) {
                        if (unknown != null) {
                            unknown.add(raw);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Readable names for a set of groups, for book lore. */
    public static Set<String> describe(Set<Group> groups) {
        Set<String> out = new LinkedHashSet<>();
        if (groups.containsAll(EnumSet.allOf(Group.class))) {
            out.add("Any item");
            return out;
        }
        for (Group group : groups) {
            String name = group.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            out.add(Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
        return Collections.unmodifiableSet(out);
    }
}
