package me.rexsystems.rexCustomEnchants.resources;

import me.rexsystems.rexCustomEnchants.core.DefinitionParser;
import me.rexsystems.rexCustomEnchants.core.EffectLine;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.TriggerBlock;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the files that ship in the jar, so a typo never reaches a server. */
class DefaultFilesTest {

    private static final List<String> FILES = List.of("enchants/weapons.yml", "enchants/armor.yml",
            "enchants/tools.yml", "enchants/ranged.yml");

    /** Potion effect keys in Minecraft 1.21. */
    private static final Set<String> POTIONS = Set.of("speed", "slowness", "haste", "mining_fatigue", "strength",
            "instant_health", "instant_damage", "jump_boost", "nausea", "regeneration", "resistance",
            "fire_resistance", "water_breathing", "invisibility", "blindness", "night_vision", "hunger", "weakness",
            "poison", "wither", "health_boost", "absorption", "saturation", "glowing", "levitation", "luck", "unluck",
            "slow_falling", "conduit_power", "dolphins_grace", "bad_omen", "hero_of_the_village", "darkness");

    /** Particles that need no extra data, plus DUST. */
    private static final Set<String> PARTICLES = Set.of("HEART", "SNOWFLAKE", "SWEEP_ATTACK", "DAMAGE_INDICATOR",
            "EXPLOSION", "CRIT", "FLAME", "CLOUD", "PORTAL", "HAPPY_VILLAGER", "ENCHANT", "SOUL", "TOTEM_OF_UNDYING");

    @SuppressWarnings("unchecked")
    private static Map<String, Object> yaml(String resource) throws IOException {
        try (InputStream in = DefaultFilesTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(in, resource + " is missing");
            return new Yaml().load(in);
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> rarities() throws IOException {
        return ((Map<String, Object>) yaml("config.yml").get("rarities")).keySet();
    }

    private static Set<String> builtinEffects() throws IOException {
        Path source = Path.of("src/main/java/me/rexsystems/rexCustomEnchants/effect/BuiltinEffects.java");
        Matcher m = Pattern.compile("register\\(\"([A-Z_]+)\"").matcher(Files.readString(source));
        Set<String> out = new HashSet<>();
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    private static Map<String, EnchantDefinition> loadAll(List<String> problems) throws IOException {
        Set<String> rarities = rarities();
        Set<String> effects = builtinEffects();
        Map<String, EnchantDefinition> all = new HashMap<>();
        for (String file : FILES) {
            Map<String, Object> root = yaml(file);
            assertNotNull(root, file + " is empty");
            for (Map.Entry<String, Object> entry : root.entrySet()) {
                DefinitionParser.Result result = DefinitionParser.parse(entry.getKey(), (Map<?, ?>) entry.getValue(),
                        rarities, effects::contains);
                for (String warning : result.warnings()) {
                    problems.add(file + ": " + warning);
                }
                if (result.ok()) {
                    assertNull(all.put(result.definition().id(), result.definition()),
                            "enchant defined twice: " + result.definition().id());
                }
            }
        }
        return all;
    }

    @Test
    void everyDefaultEnchantLoadsCleanly() throws IOException {
        List<String> problems = new ArrayList<>();
        Map<String, EnchantDefinition> all = loadAll(problems);
        assertTrue(problems.isEmpty(), String.join("\n", problems));
        assertTrue(all.size() >= 70, "expected at least 70 enchants, found " + all.size());
    }

    @Test
    void conflictsPointAtRealEnchants() throws IOException {
        Map<String, EnchantDefinition> all = loadAll(new ArrayList<>());
        for (EnchantDefinition definition : all.values()) {
            for (String conflict : definition.conflicts()) {
                assertTrue(all.containsKey(conflict), definition.id() + " conflicts with unknown " + conflict);
            }
        }
    }

    @Test
    void potionsParticlesAndSoundsExist() throws IOException {
        Map<String, EnchantDefinition> all = loadAll(new ArrayList<>());
        for (EnchantDefinition definition : all.values()) {
            for (TriggerBlock block : definition.triggers()) {
                for (EffectLine line : block.effects()) {
                    switch (line.type()) {
                        case "POTION" -> assertTrue(POTIONS.contains(line.arg(0, "").toLowerCase()),
                                definition.id() + ": unknown potion " + line.arg(0, ""));
                        case "PARTICLE" -> assertTrue(PARTICLES.contains(line.arg(0, "")),
                                definition.id() + ": unchecked particle " + line.arg(0, ""));
                        case "SOUND" -> assertTrue(line.arg(0, "").matches("[a-z0-9_.]+"),
                                definition.id() + ": bad sound key " + line.arg(0, ""));
                        default -> {
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyRarityHasEnchants() throws IOException {
        Map<String, EnchantDefinition> all = loadAll(new ArrayList<>());
        for (String rarity : rarities()) {
            assertTrue(all.values().stream().anyMatch(d -> d.rarity().equals(rarity)), "no enchants for " + rarity);
        }
    }

    @Test
    void descriptionsShowNoUnfilledPlaceholders() throws IOException {
        Map<String, EnchantDefinition> all = loadAll(new ArrayList<>());
        for (EnchantDefinition definition : all.values()) {
            assertFalse(definition.description().isEmpty(), definition.id() + " has no description");
            for (String line : definition.describe(definition.maxLevel())) {
                assertFalse(line.matches(".*\\{[a-z_]+}.*"), definition.id() + ": " + line);
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyMessageUsedInCodeExists() throws IOException {
        Map<String, Object> messages = (Map<String, Object>) yaml("config.yml").get("messages");
        Pattern send = Pattern.compile("Messages\\.send(?:List)?\\([^;]*?\"([a-z\\-]+)\"");
        Pattern message = Pattern.compile("settings\\(\\)\\.message\\(\"([a-z\\-]+)\"\\)");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file);
                for (Pattern pattern : List.of(send, message)) {
                    Matcher m = pattern.matcher(text);
                    while (m.find()) {
                        if (!messages.containsKey(m.group(1))) {
                            missing.add(file.getFileName() + ": " + m.group(1));
                        }
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "messages missing from config.yml: " + missing);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enchanterSlotsMatchRarities() throws IOException {
        Map<String, Object> config = yaml("config.yml");
        Map<String, Object> menus = (Map<String, Object>) config.get("menus");
        Map<String, Object> slots = (Map<String, Object>) ((Map<String, Object>) menus.get("enchanter")).get("slots");
        assertEquals(rarities(), slots.keySet());
    }
}
