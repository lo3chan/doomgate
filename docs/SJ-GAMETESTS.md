# SJ gametest/unit-test inventory (post-strip verification baseline)

Author: SJ-PREP (DeepSeek Flash), port-0 prep.
Source: git tree at **`76a08b7`** in `/workspace/smoke/doomgate-sj` (`[port-2a] Rename modid/package sgjourney->doomgate`). Inspected exclusively with `git ls-tree -r 76a08b7` / `git show 76a08b7:<path>`; the working tree was NOT used (P2b strip executor is editing it in parallel).

## 1. Inventory (at 76a08b7)

| Item | Count | Notes |
|---|---:|---|
| Test classes total | **2** | Only `src/test/java`; both pure JUnit 5 |
| JUnit test methods | **2** | Both `@ParameterizedTest`; **0** plain `@Test`; **8** total invocations (`SpaceLocationTest` 2 booleans, `TrinaryTest` 6 pairs) |
| GameTest classes (`@GameTestHolder` / `@GameTest`) | **0** | No `gametest` package under `src/main/java/**`; `git grep` at 76a08b7 finds no `GameTest`/`gametest` in Java/resources |
| `@GameTest` methods | **0** | SJ ships **no** GameTests at all |
| Gametest structure NBT (`data/doomgate/gametest/structure/*.nbt`) | **0** | Directory does not exist in tree |
| Structure NBT total (`data/doomgate/structure/**`) | **85** | Worldgen structure templates only, not test fixtures |
| `src/test/resources` files | **0** | — |

### 1.1 Test files found (the complete list)

| Path (at 76a08b7) | Method(s) | What it asserts |
|---|---|---|
| `src/test/java/io/github/lo3chan/doomgate/common/sgjourney/SpaceLocationTest.java` | `findSpaceLocationTemplateReturnsMostSpecificTemplate(boolean)` — `@ParameterizedTest` `@ValueSource(booleans={true,false})` (2 invocations) | Longest-prefix `SpaceLocation` template lookup for `minecraft:overworld`; registers synthetic templates including literal `"doomgate:abydos"`, `"minecraft:ov"`, `""`, `"minecraft:"`, `"minecraft:the_end"`. Uses `@ExtendWith(EphemeralTestServerProvider.class)` (testframework JUnit bridge). |
| `src/test/java/io/github/lo3chan/doomgate/common/sgjourney/TrinaryTest.java` | `testTrinary(Trinary,Trinary)` — `@ParameterizedTest` `@MethodSource("provideParameters")` (6 invocations) | Commutativity of `Trinary.or` (`DEFAULT/TRUE/FALSE` pairs). Pure enum logic. |

There are **no** gametest packages under `src/main/java/**/gametest*` and **no** test-related classes under the `stargate` packages; `src/main/java/.../structures/StargateStructure.java` is production worldgen code (structure placement), not a test.

### 1.2 SJ testframework / run wiring (build.gradle at 76a08b7)

- `build.gradle:144-147` — ModDevGradle `unitTest { enable(); testedMod = mods."${project.mod_id}" }`.
- `build.gradle:201` — `testImplementation("net.neoforged:testframework:${project.neo_version}")` (plus JUnit 6.1.2 BOM/Jupiter/launcher lines 203-205).
- `build.gradle:254-257` — `test { useJUnitPlatform(); testLogging { events "passed","skipped","failed" } }`.
- `build.gradle:91,97,105` — `systemProperty 'neoforge.enabledGameTestNamespaces', project.mod_id` on `client`, `server`, and `gameTestServer` runs; `build.gradle:103-106` defines the `gameTestServer` run (`type = "gameTestServer"`).
- `gradle.properties:31` — `mod_id=doomgate`; post-rename namespace property value is **`doomgate`** (confirmed by P2a boot log `[doomgate]` and `GAMETEST-HARNESS.md` log `Enabled Gametest Namespaces: [doomgate]`).

### 1.3 Structure NBT counts (85 files, all `data/doomgate/structure/**`)

| Category | Count |
|---|---:|
| `cartouche` | 5 |
| `city/abydos_city` | 7 |
| `goauld_temple` (badlands_ziggurat 2, desert_pyramid 7, desert_pyramid/abandoned 6, jungle_pyramid 1) | 16 |
| `jaffa_house` | 4 |
| `stargate/**` (classic/pedestal 2, milky_way root 1, buried 3, pedestal 11+2+1+1+3+1+1+4+1=14, temple 15, pegasus 3, universe 4) | 52 |
| **Total** | **85** |
| `data/doomgate/gametest/structure/*.nbt` | **0** |

## 2. Per-class disposition vs strip + rebalance

Removal surface checked: planet dimensions/worldgen (9 dims, 10 dimension_types, planet SpaceLocations/AddressRegions/biomes), mobs (7 entities), weapons/armor, ores (naquadah/naquadria/trinium), FE/power tech disabled, recipes rebalanced per `docs/SJ-BALANCE.md`. Grep of both test bodies finds **no** planet dimension keys (the `"doomgate:abydos"` string is an inert synthetic template prefix, never looked up as a dimension), **no** naquadah/naquadria/trinium item/block/fluid ids, **no** mob/weapon/armor ids, **no** FE/power/energy assumptions, **no** recipe/block/item fixture loading.

| Class | Content touched by strip? | Disposition | Adaptation specifics |
|---|---|---|---|
| `SpaceLocationTest` | No. Exercises generic `SpaceLocation` prefix-tree mechanics; `SpaceLocation.java` is explicitly unchanged by the strip map (planet JSON entries removed, code kept). `"doomgate:abydos"` is a plain template-prefix literal, not a datapack registry reference; removing the planet dimension JSON does not break the test. | **KEEP** | None. Optional cosmetic only: rename the literal to a neutral prefix (e.g. `doomgate:test_planet`) to avoid implying a removed planet exists; not required for pass. |
| `TrinaryTest` | No. Pure `Trinary.or` enum truth table in `common/misc`. | **KEEP** | None. |

**Tally: KEEP 2 / ADAPT 0 / REMOVE 0.**
**Gametests: 0 → nothing to keep/adapt/remove.** No structure-fixture edits are required because SJ has zero gametest structures; the 85 `structure/**` NBTs are worldgen templates, not loaded by any test.

## 3. How to run (post-rename, from repo root)

```sh
./gradlew compileJava compileTestJava        # fastest strip compile gate (matches strip-map "Verify" steps)
./gradlew test --console=plain               # JUnit: 2 classes / 2 parameterized methods / 8 invocations
timeout 600 ./gradlew runGameTestServer --console=plain
```

- Namespace property value: **`doomgate`** (`project.mod_id`, `gradle.properties:31`); the property is already wired in `build.gradle:91,97,105`, no per-command edit needed.
- **Known caveat — zero-test exit-0 trap:** SJ has zero `@GameTest` functions, so `runGameTestServer` on SJ will hit NeoForge `IllegalArgumentException: No test functions were given!`; Gradle has been observed to still exit 0. Never trust exit code alone. Grep logs for the pass line: `All .* required tests passed` (and `GAME TESTS COMPLETE` / `tests are now running` for non-zero execution). A failing *required* test does exit 1 (`1 required tests failed :(`).
- `runGameTestServer` only sees `src/main` classes/resources (`build/classes/java/main` + `build/resources/main`); `src/test` classes are not on that run. SJ's two JUnit tests therefore run under `./gradlew test`, not `runGameTestServer`.
- `./gradlew test --tests '*SpaceLocationTest'` (or `'*TrinaryTest'`) for targeted runs.

## 4. Risks / verification gaps

1. **Zero SJ GameTest coverage (top risk).** SJ only ships template wiring (testframework dep, `enabledGameTestNamespaces`, `gameTestServer` run, `unitTest` block); there are no gate-logic gametests and no gametest structures. A post-strip `runGameTestServer` pass proves only server boot/registration, not dialing/travel. Use vanilla-stargate's own harness (`DoomgateGameTests` + `data/doomgate/structure/empty.nbt`) or new tests for gate proofs; always grep the pass line to beat the zero-test exit-0 trap.
2. **JUnit compile coupling.** Both tests compile against `common/sgjourney/SpaceLocation` (and its 10-arg constructor / `TemplateInfo` record / `Galaxy` generic in the test's `List<ResourceKey<Galaxy>>`) and `common/misc/Trinary`. Strip-map says `SpaceLocation.java` needs no changes and planet removal is JSON-only, but any later signature/package change to `SpaceLocation`, `TemplateInfo`, `Galaxy`, or `Trinary` will fail `compileTestJava`; `SpaceLocationTest` also boots an ephemeral test server via `testframework` + `EphemeralTestServerProvider`, so it depends on testframework/mod registration booting in the unit-test environment.
3. **No naquadah-item fixtures today, but future tests must use SJ-BALANCE substitutes.** Neither test references naquadah-family ids. Any new post-strip fixture must use the `docs/SJ-BALANCE.md` §2 substitutions, not removed `sgjourney`/`doomgate` ids: `#naquadah_ingot`→`aether:zanite_gemstone`, `#naquadah_iron_alloy`/`#naquadah_copper_alloy`→`create:brass_ingot`, `#refined_naquadah`/`#naquadah`→`create:polished_rose_quartz`, `pure_naquadah`→`minecraft:diamond`, `#crafting_crystal`→`aether:ambrosium_shard`, `liquid_naquadah`→`minecraft:water`, `heavy_liquid_naquadah`→`minecraft:lava`, `naquadah_wire`→`create:copper_sheet`, `trinium` iris→`betterend:thallasium_ingot`, steel iris→`galosphere:palladium_ingot`; power/FE tech is disabled (DHD is the gate power source).
4. **Structure NBT planet/worldgen coupling (non-test, worldgen).** The 85 `structure/**` NBTs include planet-themed templates (abydos_city, abydos_pyramid, goauld_temple, jaffa_house, glacio/rima/cavum_tenebrae/chulak/tollan/unitas pedestals, etc.) and are referenced by worldgen pools/structure sets. If P2b strips blocks/items or prunes worldgen pools, some templates could contain now-unknown block states; no test loads them, so this does not affect the test suites, but it is a datapack decode/generation risk for `runData`/server boot and should be covered by `./gradlew compileJava compileTestJava` + server boot smoke rather than gametests.
5. **SpaceLocationTest synthetic `"doomgate:abydos"` literal.** Harmless for pass (static template tree only), but misleading during post-strip review; optionally clean up when touching the test.
