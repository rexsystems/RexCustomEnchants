package me.rexsystems.rexCustomEnchants.core;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {

    private final EnchantDefinition lifesteal = TestData.enchant("lifesteal", "legendary", 3, "WEAPON", "vampire");
    private final EnchantDefinition vampire = TestData.enchant("vampire", "common", 2, "SWORD");
    private final EnchantDefinition haste = TestData.enchant("haste", "common", 3, "TOOL");
    private final Map<String, EnchantDefinition> all = Map.of("lifesteal", lifesteal, "vampire", vampire, "haste", haste);
    private final Function<String, EnchantDefinition> lookup = all::get;

    @Test
    void newEnchantUsesSlot() {
        ApplyRules.Check check = ApplyRules.check(ItemGroups.Group.SWORD, Map.of(), lifesteal, 2, 5, true, lookup);
        assertEquals(ApplyRules.Result.OK, check.result());
        assertTrue(check.usesSlot());
        assertEquals(2, check.resultLevel());
    }

    @Test
    void wrongItemAndTooHigh() {
        assertEquals(ApplyRules.Result.WRONG_ITEM,
                ApplyRules.check(ItemGroups.Group.PICKAXE, Map.of(), lifesteal, 1, 5, true, lookup).result());
        assertEquals(ApplyRules.Result.TOO_HIGH,
                ApplyRules.check(ItemGroups.Group.SWORD, Map.of(), lifesteal, 4, 5, true, lookup).result());
        assertEquals(ApplyRules.Result.WRONG_ITEM,
                ApplyRules.check(null, Map.of(), lifesteal, 1, 5, true, lookup).result());
    }

    @Test
    void upgradesAndSameLevelCombine() {
        assertEquals(new ApplyRules.Check(ApplyRules.Result.UPGRADE, 3, null),
                ApplyRules.check(ItemGroups.Group.SWORD, Map.of("lifesteal", 1), lifesteal, 3, 5, true, lookup));
        assertEquals(new ApplyRules.Check(ApplyRules.Result.UPGRADE, 2, null),
                ApplyRules.check(ItemGroups.Group.SWORD, Map.of("lifesteal", 1), lifesteal, 1, 5, true, lookup));
        assertEquals(ApplyRules.Result.ALREADY_HAS,
                ApplyRules.check(ItemGroups.Group.SWORD, Map.of("lifesteal", 1), lifesteal, 1, 5, false, lookup).result());
        assertEquals(ApplyRules.Result.ALREADY_HAS,
                ApplyRules.check(ItemGroups.Group.SWORD, Map.of("lifesteal", 3), lifesteal, 3, 5, true, lookup).result());
    }

    @Test
    void conflictsBothWays() {
        ApplyRules.Check one = ApplyRules.check(ItemGroups.Group.SWORD, Map.of("vampire", 1), lifesteal, 1, 5, true, lookup);
        assertEquals(ApplyRules.Result.CONFLICT, one.result());
        assertEquals("vampire", one.conflictWith());
        ApplyRules.Check two = ApplyRules.check(ItemGroups.Group.SWORD, Map.of("lifesteal", 1), vampire, 1, 5, true, lookup);
        assertEquals(ApplyRules.Result.CONFLICT, two.result());
    }

    @Test
    void slotsIgnoreRemovedEnchants() {
        Map<String, Integer> existing = new LinkedHashMap<>();
        existing.put("haste", 1);
        existing.put("gone_from_config", 2);
        assertEquals(ApplyRules.Result.NO_SLOTS,
                ApplyRules.check(ItemGroups.Group.AXE, Map.of("haste", 1), lifesteal, 1, 1, true, lookup).result());
        assertEquals(ApplyRules.Result.OK,
                ApplyRules.check(ItemGroups.Group.AXE, existing, lifesteal, 1, 2, true, lookup).result());
    }

    @Test
    void mergeLikeAnvil() {
        Map<String, Integer> merged = ApplyRules.merge(ItemGroups.Group.SWORD,
                Map.of("lifesteal", 2), Map.of("lifesteal", 2, "vampire", 1, "haste", 3), 5, lookup);
        assertEquals(Map.of("lifesteal", 3), merged, "equal levels go up, conflicts and wrong items are dropped");
    }

    @Test
    void rolls() {
        RandomGenerator random = new java.util.Random(7);
        for (int i = 0; i < 500; i++) {
            int p = BookRoll.percent(30, 60, random);
            assertTrue(p >= 30 && p <= 60);
            int level = BookRoll.level(5, true, random);
            assertTrue(level >= 1 && level <= 5);
        }
        assertEquals(BookRoll.Outcome.SUCCESS, BookRoll.outcome(100, 100, random));
        assertEquals(BookRoll.Outcome.DESTROY, BookRoll.outcome(0, 100, random));
        assertEquals(BookRoll.Outcome.FAIL, BookRoll.outcome(0, 0, random));
        assertEquals(100, BookRoll.addDust(95, 20));
        assertEquals(1, BookRoll.level(1, true, random));
    }

    @Test
    void lowLevelsAreMoreCommonWhenFavored() {
        RandomGenerator random = new java.util.Random(1);
        int[] counts = new int[4];
        for (int i = 0; i < 6000; i++) {
            counts[BookRoll.level(3, true, random)]++;
        }
        assertTrue(counts[1] > counts[2] && counts[2] > counts[3], java.util.Arrays.toString(counts));
    }

    @Test
    void weightedPick() {
        RandomGenerator random = new java.util.Random(3);
        Map<String, Integer> hits = new HashMap<>();
        for (int i = 0; i < 2000; i++) {
            String pick = BookRoll.pick(List.of("a", "b"), s -> s.equals("a") ? 9 : 1, random);
            hits.merge(pick, 1, Integer::sum);
        }
        assertTrue(hits.get("a") > hits.get("b") * 4);
        assertNull(BookRoll.pick(List.<String>of(), s -> 1, random));
    }
}
