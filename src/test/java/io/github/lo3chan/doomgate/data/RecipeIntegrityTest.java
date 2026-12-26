package io.github.lo3chan.doomgate.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit data-integrity checks for SPEC §2 vanilla+ checklist, §4 FINAL recipes, loot tables,
 * tags, advancements and lang strings. No Minecraft bootstrap, no network.
 */
class RecipeIntegrityTest {

    private static final Set<String> ALLOWED_RESULTS =
            Set.of("gate_block", "chevron_block", "dhd_block", "iris_block");

    private static final Map<String, Integer> YIELDS = Map.of(
            "gate_block", 4,
            "chevron_block", 1,
            "dhd_block", 1,
            "iris_block", 2);

    /** Exact per-craft ingredient counts implied by SPEC §4 patterns. */
    private static final Map<String, Map<String, Integer>> SPEC_PER_CRAFT = Map.of(
            "gate_block", Map.of(
                    "minecraft:iron_ingot", 4,
                    "minecraft:stone_bricks", 4,
                    "minecraft:diamond", 1),
            // SPEC §4 chevron pattern IRI/RER/ISI has 3 R cells (9 slots total); the table's
            // "4 R" / 38-redstone / 216-item totals row counts a 10th ingredient that cannot fit
            // a 3x3 shaped grid. Recipe + test follow the explicit 3x3 pattern (29 redstone).
            "chevron_block", Map.of(
                    "minecraft:iron_ingot", 4,
                    "minecraft:redstone", 3,
                    "minecraft:ender_pearl", 1,
                    "minecraft:stone_bricks", 1),
            "dhd_block", Map.of(
                    "minecraft:redstone", 2,
                    "minecraft:diamond", 1,
                    "minecraft:iron_ingot", 4,
                    "minecraft:ender_pearl", 1,
                    "minecraft:stone_bricks", 1),
            "iris_block", Map.of(
                    "minecraft:iron_ingot", 4,
                    "minecraft:iron_bars", 4,
                    "minecraft:redstone", 1));

    /** Exact pattern cells per craft, from SPEC §4 table. */
    private static final Map<String, String[]> SPEC_PATTERNS = Map.of(
            "gate_block", new String[] {"ISI", "SDS", "ISI"},
            "chevron_block", new String[] {"IRI", "RER", "ISI"},
            "dhd_block", new String[] {"RDR", "IEI", "ISI"},
            "iris_block", new String[] {"IBI", "BRB", "IBI"});

    private static final Set<String> ALLOWED_INGREDIENTS = Set.of(
            "minecraft:iron_ingot",
            "minecraft:stone_bricks",
            "minecraft:diamond",
            "minecraft:redstone",
            "minecraft:ender_pearl",
            "minecraft:iron_bars");

    private static final Set<String> FORBIDDEN_TOKENS = Set.of(
            "ore", "sword", "pickaxe", "axe", "shovel", "hoe",
            "helmet", "chestplate", "leggings", "boots",
            "bow", "crossbow", "arrow", "trident", "mace", "spear", "shield",
            "emerald", "gold", "comparator");

    private static final Set<String> FORBIDDEN_IDS = Set.of(
            "minecraft:redstone_dust",
            "minecraft:book_and_quill");

    private static Path projectRoot;
    private static Path recipeDir;
    private static Path lootDir;
    private static Path advancementDir;
    private static Path langFile;

    @BeforeAll
    static void locateResources() {
        projectRoot = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (projectRoot != null && !Files.isDirectory(projectRoot.resolve("src/main/resources"))) {
            projectRoot = projectRoot.getParent();
        }
        assertNotNull(projectRoot, "project root with src/main/resources not found");
        recipeDir = projectRoot.resolve("src/main/resources/data/doomgate/recipe");
        lootDir = projectRoot.resolve("src/main/resources/data/doomgate/loot_table/blocks");
        advancementDir = projectRoot.resolve("src/main/resources/data/doomgate/advancement");
        langFile = projectRoot.resolve("src/main/resources/assets/doomgate/lang/en_us.json");
    }

    @Test
    void allDataJsonFilesParse() throws IOException {
        try (Stream<Path> files = Stream.concat(
                Stream.concat(
                        Files.walk(recipeDir),
                        Files.walk(lootDir)),
                Stream.concat(
                        Files.walk(advancementDir),
                        Files.walk(projectRoot.resolve("src/main/resources/data/minecraft/tags/block"))))) {
            long count = files.filter(p -> p.toString().endsWith(".json"))
                    .peek(RecipeIntegrityTest::parseObject)
                    .count();
            assertTrue(count >= 4 + 4 + 1 + 2, "expected recipes, loot, advancement and tags; parsed " + count);
        }
        assertNotNull(parseObject(langFile));
    }

    @Test
    void recipesMatchSpecExactly() throws IOException {
        Map<String, JsonObject> recipes = new TreeMap<>();
        try (Stream<Path> files = Files.list(recipeDir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString().replaceFirst("\\.json$", "");
                recipes.put(name, parseObject(file));
            }
        }
        assertEquals(Set.of("gate_block", "chevron_block", "dhd_block", "iris_block"), recipes.keySet(),
                "exactly the four SPEC §4 recipes");

        Map<String, Integer> perGate = new HashMap<>();
        for (Map.Entry<String, JsonObject> entry : recipes.entrySet()) {
            String name = entry.getKey();
            JsonObject recipe = entry.getValue();

            assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString(), name + " type");

            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals("doomgate:" + name, result.get("id").getAsString(), name + " result id");
            assertEquals(YIELDS.get(name).intValue(), result.get("count").getAsInt(), name + " yield");

            JsonArray pattern = recipe.getAsJsonArray("pattern");
            assertEquals(3, pattern.size(), name + " pattern rows");
            String[] rows = new String[3];
            for (int r = 0; r < 3; r++) {
                rows[r] = pattern.get(r).getAsString();
                assertEquals(3, rows[r].length(), name + " pattern row width");
            }
            assertArrayEquals(SPEC_PATTERNS.get(name), rows, name + " pattern");

            JsonObject key = recipe.getAsJsonObject("key");
            Map<String, String> charToId = new HashMap<>();
            for (String symbol : key.keySet()) {
                JsonObject ingredient = key.getAsJsonObject(symbol);
                assertTrue(ingredient.has("item") && !ingredient.has("tag"),
                        name + " ingredient must be a concrete item: " + ingredient);
                String id = ingredient.get("item").getAsString();
                assertTrue(id.startsWith("minecraft:"), name + " ingredient namespace: " + id);
                assertTrue(ALLOWED_INGREDIENTS.contains(id), name + " ingredient not in SPEC §4: " + id);
                assertFalse(FORBIDDEN_IDS.contains(id), name + " uses invalid/uncorrected id: " + id);
                assertNoForbiddenTokens(name, id);
                charToId.put(symbol, id);
            }

            Map<String, Integer> counted = new TreeMap<>();
            for (String row : rows) {
                for (int i = 0; i < row.length(); i++) {
                    String symbol = String.valueOf(row.charAt(i));
                    assertTrue(charToId.containsKey(symbol),
                            name + " pattern symbol '" + symbol + "' missing from key");
                    counted.merge(charToId.get(symbol), 1, Integer::sum);
                }
            }
            assertEquals(SPEC_PER_CRAFT.get(name), counted, name + " per-craft ingredients");
        }

        // First gate = 13 ring crafts (51 used, 1 surplus) + 9 locksockets + 1 Dialer = 23 ops.
        int ringCrafts = 13;
        int socketCrafts = 9;
        int dialerCrafts = 1;
        assertEquals(23, ringCrafts + socketCrafts + dialerCrafts,
                "SPEC §4 crafting ops per first gate");
        assertEquals(52, ringCrafts * YIELDS.get("gate_block"), "gate_block produced per gate");
        assertEquals(1, ringCrafts * YIELDS.get("gate_block") - 51, "51 ring blocks used, 1 surplus");

        accumulate(perGate, "gate_block", ringCrafts);
        accumulate(perGate, "chevron_block", socketCrafts);
        accumulate(perGate, "dhd_block", dialerCrafts);

        // Pattern-derived per-first-gate totals: ring 13x(I4 S4 D1) + sockets 9x(I4 R3 E1 S1)
        // + Dialer 1x(R2 D1 I4 E1 S1). Iron 92, stone 62, diamond 14, ender_pearl 10 match
        // SPEC §4; redstone is 29 = 27 + 2 (SPEC §4's 38 assumes 4 R per chevron, impossible in
        // the printed 3x3 pattern), total items 207 = 117 + 81 + 9.
        Map<String, Integer> expectedPerGate = Map.of(
                "minecraft:iron_ingot", 92,
                "minecraft:stone_bricks", 62,
                "minecraft:diamond", 14,
                "minecraft:redstone", 29,
                "minecraft:ender_pearl", 10);
        assertEquals(expectedPerGate, perGate, "pattern-derived per-first-gate totals");
        assertEquals(207, perGate.values().stream().mapToInt(Integer::intValue).sum(),
                "pattern-derived per-gate item count (117 ring + 81 sockets + 9 dialer)");

        // Per pair = 2 gates: 184/124/28/76/20 = 432 items.
        Map<String, Integer> expectedPerPair = Map.of(
                "minecraft:iron_ingot", 184,
                "minecraft:stone_bricks", 124,
                "minecraft:diamond", 28,
                "minecraft:redstone", 58,
                "minecraft:ender_pearl", 20);
        Map<String, Integer> perPair = new TreeMap<>();
        perGate.forEach((id, n) -> perPair.put(id, n * 2));
        assertEquals(expectedPerPair, perPair, "per-pair totals (2x per-gate)");
        assertEquals(414, perPair.values().stream().mapToInt(Integer::intValue).sum(),
                "per-pair item count");

        // Stretch iris add-on per gate: 19 crafts -> 37 used, 38 produced, +171 items.
        Map<String, Integer> iris = new TreeMap<>();
        accumulate(iris, "iris_block", 19);
        Map<String, Integer> expectedIris = Map.of(
                "minecraft:iron_ingot", 76,
                "minecraft:iron_bars", 76,
                "minecraft:redstone", 19);
        assertEquals(expectedIris, iris, "SPEC §4 iris add-on");
        assertEquals(171, iris.values().stream().mapToInt(Integer::intValue).sum(),
                "SPEC §4 iris item count");
        assertEquals(38, 19 * YIELDS.get("iris_block"), "iris produced per gate");
        assertEquals(1, 19 * YIELDS.get("iris_block") - 37, "37 aperture cells used, 1 surplus");
    }

    @Test
    void noOreOrWeaponOrInvalidIdsAnywhereInRecipes() throws IOException {
        try (Stream<Path> files = Files.list(recipeDir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject recipe = parseObject(file);
                JsonObject key = recipe.getAsJsonObject("key");
                for (String symbol : key.keySet()) {
                    String id = key.getAsJsonObject(symbol).get("item").getAsString();
                    assertNoForbiddenTokens(file.getFileName().toString(), id);
                    assertFalse(FORBIDDEN_IDS.contains(id), "invalid vanilla id " + id);
                }
            }
        }
    }

    @Test
    void everyBlockDropsItself() throws IOException {
        for (String name : ALLOWED_RESULTS) {
            Path file = lootDir.resolve(name + ".json");
            assertTrue(Files.isRegularFile(file), "missing loot table " + file);
            JsonObject loot = parseObject(file);
            assertEquals("minecraft:block", loot.get("type").getAsString(), name + " loot type");
            assertEquals("doomgate:blocks/" + name, loot.get("random_sequence").getAsString(),
                    name + " random_sequence");
            JsonObject pool = loot.getAsJsonArray("pools").get(0).getAsJsonObject();
            assertEquals(1.0, pool.get("rolls").getAsDouble(), 0.0, name + " rolls");
            String condition = pool.getAsJsonArray("conditions").get(0).getAsJsonObject()
                    .get("condition").getAsString();
            assertEquals("minecraft:survives_explosion", condition, name + " explosion condition");
            JsonObject entry = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
            assertEquals("minecraft:item", entry.get("type").getAsString(), name + " entry type");
            assertEquals("doomgate:" + name, entry.get("name").getAsString(),
                    name + " must drop itself");
        }
    }

    @Test
    void blockTagsAreMergeSafeAndComplete() throws IOException {
        Path tags = projectRoot.resolve("src/main/resources/data/minecraft/tags/block");
        for (String tag : new String[] {"mineable/pickaxe", "needs_iron_tool"}) {
            JsonObject json = parseObject(tags.resolve(tag + ".json"));
            assertFalse(json.get("replace").getAsBoolean(), tag + " must merge (replace:false)");
            JsonArray values = json.getAsJsonArray("values");
            Set<String> ids = new java.util.HashSet<>();
            for (JsonElement element : values) {
                ids.add(element.getAsString());
            }
            for (String block : new String[] {"gate_block", "chevron_block", "dhd_block", "iris_block"}) {
                assertTrue(ids.contains("doomgate:" + block), tag + " missing doomgate:" + block);
            }
        }
    }

    @Test
    void advancementAndLangStringsMatchTheme() throws IOException {
        JsonObject advancement = parseObject(advancementDir.resolve("first_segment.json"));
        JsonObject criterion = advancement.getAsJsonObject("criteria").getAsJsonObject("place_gate_block");
        assertEquals("minecraft:placed_block", criterion.get("trigger").getAsString(),
                "first_segment uses vanilla placed_block trigger");
        JsonObject location = criterion.getAsJsonObject("conditions")
                .getAsJsonArray("location").get(0).getAsJsonObject();
        assertEquals("doomgate:gate_block", location.get("block").getAsString(),
                "first_segment watches doomgate:gate_block placement");

        JsonObject display = advancement.getAsJsonObject("display");
        String titleKey = display.getAsJsonObject("title").get("translate").getAsString();
        String descriptionKey = display.getAsJsonObject("description").get("translate").getAsString();
        assertEquals("advancement.doomgate.first_segment.title", titleKey);
        assertEquals("advancement.doomgate.first_segment.description", descriptionKey);

        JsonObject lang = parseObject(langFile);
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("itemGroup.doomgate", "Doomgate");
        expected.put("block.doomgate.gate_block", "Doomgate Ring Block");
        expected.put("block.doomgate.chevron_block", "Rune Locksocket");
        expected.put("block.doomgate.dhd_block", "Doom Dialer");
        expected.put("block.doomgate.iris_block", "Doomgate Iris Block");
        expected.put("gui.doomgate.dialer.title", "Doom Dialer");
        expected.put("advancement.doomgate.first_segment.title", "A Fraction of Iron");
        expected.put("advancement.doomgate.first_segment.description",
                "The first ring block is laid before the monarch's eye.");
        expected.put("advancement.doomgate.ring_crowned.title", "The Ring Is Crowned");
        expected.put("advancement.doomgate.ring_crowned.description",
                "Ring and locksockets align; the threshold answers.");
        expected.put("advancement.doomgate.first_dial.title", "Speak the Rune");
        expected.put("advancement.doomgate.first_dial.description",
                "Seven runes are spoken, and green fire stirs.");
        expected.put("advancement.doomgate.first_travel.title", "Cross the Threshold");
        expected.put("advancement.doomgate.first_travel.description",
                "His majesty steps through arcane fire and emerges unscathed.");
        expected.put("advancement.doomgate.two_gates.title", "Two Domains, One Decree");
        expected.put("advancement.doomgate.two_gates.description",
                "Two gates acknowledge one crown; distance yields.");
        for (Map.Entry<String, String> e : expected.entrySet()) {
            assertTrue(lang.has(e.getKey()), "lang missing key " + e.getKey());
            assertEquals(e.getValue(), lang.get(e.getKey()).getAsString(), "lang " + e.getKey());
        }
        // No emerald ingredient implied in recipes or advancement text.
        for (String key : lang.keySet()) {
            assertFalse(lang.get(key).getAsString().toLowerCase().contains("emerald"),
                    "THEME §4: do not imply an emerald ingredient in " + key);
        }
    }

    private static void accumulate(Map<String, Integer> totals, String recipeName, int craftCount) {
        SPEC_PER_CRAFT.get(recipeName).forEach(
                (id, perCraft) -> totals.merge(id, perCraft * craftCount, Integer::sum));
    }

    private static void assertNoForbiddenTokens(String context, String id) {
        String path = id.substring(id.indexOf(':') + 1);
        for (String token : path.split("_")) {
            assertFalse(FORBIDDEN_TOKENS.contains(token),
                    context + " contains forbidden ore/weapon/tool token '" + token + "' in " + id);
        }
    }

    private static void assertArrayEquals(String[] expected, String[] actual, String message) {
        assertEquals(expected.length, actual.length, message);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], actual[i], message + " row " + i);
        }
    }

    private static JsonObject parseObject(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            throw new AssertionError("Failed to parse JSON " + file + ": " + e.getMessage(), e);
        }
    }
}
