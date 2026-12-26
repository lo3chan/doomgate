# SJ-P2b strip commit bd656b8 — independent adversarial review (Hy)

Reviewer: Hy (hy4.1-flash). READ-ONLY on `doomgate-sj`; all checks against the immutable committed tree
`bd656b8` (`git show`, `git grep bd656b8 -- src`, `git ls-tree`, plus a read-only `git archive` to
`/tmp/opencode/hy_bd`). No builds run, no files touched outside `docs/SJ-STRIP-REVIEW2.md`.
Cross-read: `SJ-STRIP-MAP.md`, `SJ-STRIP-REVIEW.md`, `SJ-BALANCE.md` §2–4, `SJ-P2B-MIDFLIGHT.md`,
`SJ-P2B-RECHECK.md`.

**Verdict: APPROVE (no blockers).** All three midflight/recheck blockers are fixed at `bd656b8`:
`ProtectedBlock.java:10` unused `AbstractZPMHolderEntity` import removed, the 5 `#c:` umbrella tags
pruned to `"values": []`, and the `goauld_temple` NBT scrub completed. Zero live dangling references to
deleted items/blocks/tags/dimensions/mobs were found across remaining Java, data JSON and decompressed
structure NBTs. Only cosmetic orphans and minor balance/documentation nits remain.

## 1. Scope sanity and count accuracy (`git diff --name-status bd656b8^ bd656b8`)

`1246 files changed, 2109 insertions(+), 34331 deletions(-)` = **1066 D + 180 M**. Breakdown:

| Category | Count | Notes |
|---|---|---|
| `data/doomgate/recipe` | 455 D, 57 M | 568 parent recipes → **113 kept** (57 modified, 56 untouched); matches 455 removed-output + 72 gate / 41 unrelated split in map §6 / balance §4 |
| `data/doomgate/loot_table` | 185 D, 2 M | `desert_pyramid_challenge_room` emptied to `entries: []`; `jaffa_house` retains gold nugget/ingot only — no deleted-item refs |
| `data/doomgate/worldgen` | 79 D, 8 M | static spire JSONs, planet biome/noise/density gone |
| `data/doomgate/tags`, `data/c/tags` | 56 D, 13 M / 24 D, 19 M | 16 doomgate naq item tags → optional `#c:` refs; 5 `#c` umbrella tags empty |
| `data/doomgate/doomgate` (SJ custom registry data) | 45 D, 3 M | planet regions/symbols/PoO/tables/galaxies/cartouches; 3 cartouche entries rewritten |
| `data/doomgate/structure`, `advancement`, `dimension_type`, `dimension` | 24 D, 6 M / 32 D, 5 M / 10 D / 9 D | exact map counts |
| `data/ad_astra/doomgate` | 2 D | `glacio.json`, `glacio_orbit.json` (intentional stepG compat cleanup; noted in recheck §4) |
| `data/common_stargates` | 4 D, 5 M | Pegasus/planet-biome structure + tag pruning, in-scope coupled compat |
| `src/main/java` | 131 D, 39 M | mobs, renderers/models, weapons/armor/tools, ores/tech/fluids/ZPM, sky, configs |

**Out-of-scope check:** `build.gradle`, `gradle.properties`, `settings.gradle` = **0 diff** ✓.
`compat/emi` (`LiquidizingEmiRecipe.java` D + categories/plugin liquidizing removals) and JEI
(`LiquidizingRecipeCategory.java` D + plugin liquidizing removals) are strictly the already-reviewed
liquidizer cleanup ✓. Only extra-scope deletions are the 2 deliberate `ad_astra` glacio stubs and the
4 coupled `common_stargates` Pegasus/planet-biome entries — no accidental deletions.

**FE default flip** (`StargateJourneyConfig.java`, diff hunk at line ~117):
`- false,` → `+ true, "Disable energy requirements for blocks added by Stargate Journey (port-2b default: naquadah generators removed)"`.
No shipped config file overrides it.

## 2. Network stubs, regions, cartouches

`git ls-tree bd656b8 -- src/main/resources/data/minecraft/doomgate/space_location` = exactly
`overworld.json`, `the_nether.json`, `the_end.json`; stub contents intact (`doomgate:terra`/`wither`/`pontem`,
`terra`/`nether`/`end` regions, `doomgate:overworld` PoO table, buried+terra stargate preload).
`data/doomgate/doomgate/address_region/` = exactly `terra.json`, `nether.json`, `end.json`;
`symbols/{terra,nether,end,universal}.json`, `point_of_origin/{terra,wither,pontem,universal}.json`,
`point_of_origin_table/{overworld,galaxy_milky_way,universal}.json`, `galaxy/{milky_way,pegasus}.json`
all present. Both `address_table/cartouche_overworld.json` and `cartouche_buried_gate.json` were
rewritten from dead `abydos` to `minecraft:overworld` (weight 2), `minecraft:the_nether` (1),
`minecraft:the_end` (1), each with `galaxy: doomgate:milky_way` — valid dimension keys and sane.
No deleted-item refs in any loot table.

## 3. FE / Classic DHD

`ClassicDHDBlock.setupEnergyInventory()` now writes inert `create:brass_ingot` (fallback
`Items.IRON_INGOT`) into both NBT slots; `ClassicDHDEntity.generateEnergyCore()` calls the same
`BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("create", "brass_ingot"))
.orElse(Items.IRON_INGOT)` for slots 0 and 1. Fallback is sound: registry lookup happens at runtime
after registries freeze; `orElse(Items.IRON_INGOT)` is safe. Slots accept brass OR iron OR any item,
but neither brass nor iron implements `IEnergyCore` or an FE item capability, so `AbstractDHDEntity.tryStoreEnergy`
no-ops — no crash, no energy generation. `DHDCrystalMenu` fuel-rod routing removed. With the
`disable_energy_requirements` default `true`, `AbstractDHDEntity.pressButton` bypasses all energy checks;
gates dial and hold wormholes. Flipping the config back to `false` leaves DHDs unpowered (expected
consequence of the chosen power-free design, per `SJ-STRIP-REVIEW.md` §4 option (a)).

## 4. Zero-ref rerun (`git grep bd656b8 -- src` + full data/NBT scan)

- **Java `naquadah` hits: 15 files / 105 lines** — all config keys/comments (kept iris durability,
  `CommonTechConfig` dead liquidizer/battery values, `SyncedConfig` readers), 2 port-2b explanatory
  comments, comment-blocked registrations, kept `*IRIS` items, cosmetic `liquidNaquadahTooltip` method
  name, and `EQUIP_NAQUADAH_ARMOR` sound registration. **0 live deleted-item refs in Java.**
- **Data `naquadah` hits: 7 files** — 3 kept iris recipes, `tags/item/iris.json`, 3 advancement criteria
  named `has_naquadah` (criteria repointed to `create:brass_ingot`). `trinium` in `data/`: 1 kept
  `trinium_iris.json` + `iris.json` tag. Deleted planet dimension ids (`abydos`, `athos`,
  `cavum_tenebrae`, `chulak`, `destiny`, `lantea`, `rima`, `tollan`, `unitas`, `glacio`), 7 deleted mob
  entity ids, and deleted weapon/armor item ids: **0 hits in remaining `data/`.** (~611 naquadah/trinium
  asset files and 6 lang files remain as harmless orphans; 7 stellarview asset configs mention old planet
  ids — cosmetic, noted in midflight §3.)
- **ProtectedBlock import:** FIXED (`git diff` deletes line 10 import; `ProtectedBlock.java` is `M`).
- **5 `#c` umbrella tags** (`data/c/tags/item/{buckets,ingots,nuggets,purified_ores,raw_materials}.json`):
  all rewritten to `"values": []` — the 9 dangling `#c:` references from midflight §3 / recheck §2 are
  gone. Full JSON tag-reference scan across kept `data/`: **0 dangling `#doomgate:` refs** and
  **0 dangling deleted-`#c:` refs** (the 36 remaining `#c:is_*` biome tags are external-pack tags,
  untouched by this commit).
- **Compile-risk scan:** 556 remaining `.java` files, **0 unresolved top-level doomgate imports** (18
  nested-class imports resolve), **0 dangling `Init.FIELD` references**, 8 deleted-class identifier hits
  = 6 kept inner `Goauld` transport-ring classes + 2 comments. No compile blockers.

## 5. Recipe spot-checks vs `SJ-BALANCE.md` §3

| Recipe | Verified at `bd656b8` | Match |
|---|---|---|
| `classic_stargate_ring_block` | `ABA/BQB/ABA`, A=iron_ingot ×4, B=create:brass_ingot ×4, Q=create:polished_rose_quartz ×1, result count 2 | ✓ §3.1 |
| `classic_dhd` | `BBB/ZCZ/ZRZ`, B=stone_button ×3, Z=aether:zanite_gemstone ×4, C=communication_crystal, R=redstone | ✓ §3.1 |
| `crystal_base` | ` A /ADA/ A `, A=aether:ambrosium_shard ×4, D=minecraft:diamond ×1 | ✓ §3.1 |
| `crystallizing/transfer_crystal` (basic) | crystal_base 1 + redstone 1 + glowstone_dust 1 + **100 mB minecraft:water**, all amounts 1 | ✓ §3.1 |
| generic substitution (`crystallizer`, `matter_projector`) | `crystallizer`: 4 zanite + 1 PRQ + 2 water_bucket + reaction_chamber + andesite_alloy ✓ §3.1; `matter_projector`: zanite/PRQ-free `brass_sheet` + **brass_ingot** for A (§3.4 specifies `create:andesite_alloy` ×2 for A) | ✓ / minor §3.4 deviation |

All 11 external substitution ids (`aether:zanite_gemstone`, `aether:ambrosium_shard`,
`create:brass_ingot`, `create:brass_nugget`, `create:brass_sheet`, `create:copper_sheet`,
`create:polished_rose_quartz`, `create:andesite_alloy`, `create:zinc_ingot`,
`betterend:thallasium_ingot`, `galosphere:palladium_ingot`) are guarded by `neoforge:mod_loaded`
conditions (0 unguarded). Basic/advanced crystallizing fluid swaps to `minecraft:water` (100 mB) /
`minecraft:lava` (100 mB) ✓.

## 6. NBT scrub (all 61 kept `.nbt`, gzip-decompressed)

Python `gzip.decompress` + case-insensitive substring scan over every kept structure NBT, including
the 5 previously flagged `goauld_temple` files (`desert_pyramid.nbt`, `desert_pyramid_bottom.nbt`,
`desert_pyramid_abandoned.nbt`, `desert_pyramid_abandoned_bottom.nbt`, `jungle_pyramid.nbt`):
`liquid_naquadah` = **0**, `naquadah_power_cell` = **0**, `naquadah` = **0**, `trinium` = **0**,
deleted mob ids (`goauld` entity, `jaffa`, `mastadge`, `abydos_lizard`, `human`) = **0**; no
`"entity"`/`"entity_type"` keys with removed ids. Remaining `goauld`/`jaffa` strings belong to kept
`goauld_temple`/`goauld_ring_panel`/`jaffa_house` shells (kept by design per midflight §1C).

## 7. `runData` generates 0 files claim (static read)

`DataGeneration.java` registers exactly one provider, `WorldGenProvider` (`DatapackBuiltinEntriesProvider`)
whose `RegistrySetBuilder` adds only `CONFIGURED_FEATURE ← FeatureInit::bootstrap` and
`PLACED_FEATURE ← PlacedFeatureInit::bootstrap`. Both bootstraps are now empty (spire keys,
`ORE_SPIRE_FEATURE`, `oreSpirePlacement` removed; comments only). No other datagen providers exist;
4 static spire JSONs are deleted. Static analysis supports 0 generated worldgen files; the FINAL
executor's `runData` run is the dynamic confirmation.

## Worst remaining issue (non-blocking)

`matter_projector` uses `create:brass_ingot` for pattern key `A` instead of `create:andesite_alloy`
specified in `SJ-BALANCE.md` §3.4 (yield 8 unchanged) — a minor balance-table deviation. Runner-up
nits: deleted-dimension names remain in 7 stellarview asset configs and ~611 naquadah/trinium asset
files + 6 lang keys are harmless orphans; `goauld_temple`/`jaffa_house` mob-free shells kept (intentional
deviation from strip-map, documented in midflight §1C); `CommonTechConfig` dead liquidizer/battery
values and `SoundInit.EQUIP_NAQUADAH_ARMOR` are harmless dead-but-compiling leftovers.
