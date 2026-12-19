package me.rexsystems.rexCustomEnchants.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CodecAndGroupsTest {

    @Test
    void codecRoundTripKeepsOrder() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("lifesteal", 3);
        map.put("bleed", 1);
        String encoded = EnchantCodec.encode(map);
        assertEquals("lifesteal:3,bleed:1", encoded);
        assertEquals(List.of("lifesteal", "bleed"), List.copyOf(EnchantCodec.decode(encoded).keySet()));
    }

    @Test
    void codecSkipsJunk() {
        Map<String, Integer> decoded = EnchantCodec.decode("ok:2,,bad,Upper:3,neg:-1,x:abc,huge:9999");
        assertEquals(2, decoded.get("ok"));
        assertEquals(3, decoded.get("upper"));
        assertEquals(EnchantCodec.MAX_LEVEL, decoded.get("huge"));
        assertFalse(decoded.containsKey("neg"));
        assertFalse(decoded.containsKey("x"));
        assertTrue(EnchantCodec.decode(null).isEmpty());
    }

    @Test
    void groupsFromMaterialNames() {
        assertEquals(ItemGroups.Group.SWORD, ItemGroups.of("NETHERITE_SWORD"));
        assertEquals(ItemGroups.Group.PICKAXE, ItemGroups.of("COPPER_PICKAXE"));
        assertEquals(ItemGroups.Group.AXE, ItemGroups.of("WOODEN_AXE"));
        assertEquals(ItemGroups.Group.HELMET, ItemGroups.of("TURTLE_HELMET"));
        assertEquals(ItemGroups.Group.MACE, ItemGroups.of("MACE"));
        assertNull(ItemGroups.of("DIRT"));
    }

    @Test
    void expandAliases() {
        Set<String> unknown = new HashSet<>();
        Set<ItemGroups.Group> groups = ItemGroups.expand(List.of("weapon", "bow", "nonsense"), unknown);
        assertTrue(groups.contains(ItemGroups.Group.SWORD));
        assertTrue(groups.contains(ItemGroups.Group.AXE));
        assertTrue(groups.contains(ItemGroups.Group.BOW));
        assertFalse(groups.contains(ItemGroups.Group.PICKAXE));
        assertEquals(Set.of("nonsense"), unknown);
    }

    @Test
    void romanAndWildcard() {
        assertEquals("IV", Roman.of(4));
        assertEquals("XIV", Roman.of(14));
        assertEquals("0", Roman.of(0));
        assertTrue(Wildcard.matches("*_ORE", "DEEPSLATE_IRON_ORE"));
        assertTrue(Wildcard.matches("OAK_*", "OAK_LOG"));
        assertTrue(Wildcard.matches("*LOG*", "STRIPPED_OAK_LOG"));
        assertFalse(Wildcard.matches("*_ORE", "ORE_BLOCK"));
        assertTrue(Wildcard.matches("STONE", "STONE"));
    }

    @Test
    void numbersFormat() {
        assertEquals("12", Numbers.format(12.0));
        assertEquals("12.5", Numbers.format(12.5));
        assertEquals("0.33", Numbers.format(1.0 / 3));
        assertEquals("100", Numbers.format(100));
    }
}
