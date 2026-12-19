package me.rexsystems.rexCustomEnchants.core;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ParserTest {

    private Map<String, Object> base() {
        Map<String, Object> map = new HashMap<>();
        map.put("rarity", "common");
        map.put("max-level", 3);
        map.put("applies-to", List.of("SWORD"));
        map.put("triggers", List.of(Map.of("trigger", "ATTACK", "chance", "5 * level", "cooldown", 2,
                "conditions", List.of("TARGET_IS:PLAYER"), "effects", List.of("IGNITE:{40 * level} @Victim"))));
        return map;
    }

    @Test
    void parsesFullEnchant() {
        DefinitionParser.Result result = DefinitionParser.parse("Inferno", base(), TestData.RARITIES, t -> true);
        assertTrue(result.ok(), result.warnings().toString());
        EnchantDefinition def = result.definition();
        assertEquals("inferno", def.id());
        assertEquals("Inferno", def.name());
        assertEquals(15, def.triggers().get(0).chanceAt(3));
        assertEquals(2, def.triggers().get(0).cooldownAt(1));
        assertTrue(def.has(Trigger.ATTACK));
    }

    @Test
    void rejectsUnknownRarityEffectAndVariable() {
        Map<String, Object> map = base();
        map.put("rarity", "shiny");
        assertFalse(DefinitionParser.parse("x", map, TestData.RARITIES, t -> true).ok());

        assertFalse(DefinitionParser.parse("x", base(), TestData.RARITIES, t -> false).ok());

        Map<String, Object> badVar = base();
        badVar.put("triggers", List.of(Map.of("trigger", "MINING", "effects", List.of("EXP:{damage}"))));
        DefinitionParser.Result result = DefinitionParser.parse("x", badVar, TestData.RARITIES, t -> true);
        assertFalse(result.ok());
        assertTrue(result.warnings().get(0).contains("damage"), result.warnings().toString());
    }

    @Test
    void skipsOnlyBrokenTrigger() {
        Map<String, Object> map = base();
        map.put("triggers", List.of(
                Map.of("trigger", "NOPE", "effects", List.of("HEAL:1")),
                Map.of("trigger", "DEFENSE", "effects", List.of("HEAL:1"))));
        DefinitionParser.Result result = DefinitionParser.parse("x", map, TestData.RARITIES, t -> true);
        assertTrue(result.ok());
        assertEquals(1, result.definition().triggers().size());
        assertEquals(1, result.warnings().size());
    }

    @Test
    void describesWithValues() {
        EnchantDefinition def = TestData.enchant("bleed", "common", 3, "SWORD");
        assertEquals(List.of("Chance 30% at level 3"), def.describe(3));
    }

    @Test
    void loreBlockReplacement() {
        List<String> current = List.of("old1", "old2", "player lore");
        assertEquals(List.of("new", "player lore"), LoreLayout.replaceBlock(current, 2, List.of("new")));
        assertEquals(List.of("new", "old1", "old2", "player lore"), LoreLayout.replaceBlock(current, 9, List.of("new")));
    }

    @Test
    void loreBuild() {
        LoreLayout.Options options = new LoreLayout.Options("{color}{name} {level}", true, true, false, "", 
                "<gray>Slots {used}/{max}", true, "<white>PROTECTED", "", false);
        EnchantDefinition a = TestData.enchant("telepathy", "common", 1, "TOOL");
        EnchantDefinition b = TestData.enchant("lifesteal", "legendary", 5, "SWORD");
        List<LoreLayout.Entry> entries = List.of(new LoreLayout.Entry(a, TestData.COMMON, 1),
                new LoreLayout.Entry(b, TestData.LEGENDARY, 4));
        List<String> sorted = LoreLayout.build(entries, options, true, 2, 9, true, false);
        assertEquals(List.of("<gold>Lifesteal IV", "<gray>Telepathy", "<gray>Slots 2/9", "<white>PROTECTED"), sorted);
        List<String> applied = LoreLayout.build(entries, options, false, 2, 9, false, false);
        assertEquals("<gray>Telepathy", applied.get(0));
    }

    @Test
    void conflictsNormalizeAndSelfRemoved() {
        Map<String, Object> map = base();
        map.put("conflicts", List.of("Inferno", "Frost Bite"));
        EnchantDefinition def = DefinitionParser.parse("inferno", map, TestData.RARITIES, t -> true).definition();
        assertEquals(Set.of("frost_bite"), def.conflicts());
    }
}
