package me.rexsystems.rexCustomEnchants.core;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class TestData {

    static final Rarity COMMON = new Rarity("common", "Common", "<gray>", 1, 50, 60, 90, 5, 20, 1, 5, 10, 5, 2,
            "ENCHANTED_BOOK", 0);
    static final Rarity LEGENDARY = new Rarity("legendary", "Legendary", "<gold>", 5, 3, 20, 50, 20, 50, 5, 15, 100,
            50, 20, "ENCHANTED_BOOK", 0);

    static final Set<String> RARITIES = Set.of("common", "legendary");

    static EnchantDefinition enchant(String id, String rarity, int max, String appliesTo, String... conflicts) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("name", DefinitionParser.prettify(id));
        map.put("rarity", rarity);
        map.put("max-level", max);
        map.put("applies-to", List.of(appliesTo));
        map.put("conflicts", List.of(conflicts));
        map.put("description", List.of("Chance {chance}% at level {level}"));
        map.put("triggers", List.of(Map.of("trigger", "ATTACK", "chance", "10 * level",
                "effects", List.of("HEAL:{level}"))));
        DefinitionParser.Result result = DefinitionParser.parse(id, map, RARITIES, type -> true);
        if (!result.ok()) {
            throw new IllegalStateException(result.warnings().toString());
        }
        return result.definition();
    }

    private TestData() {
    }
}
