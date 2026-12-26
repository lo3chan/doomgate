# SJ-P2b mid-flight strip audit snapshot (Muse)

Auditor: SJ-P2B-MID (Muse). READ-ONLY on `doomgate-sj` (P2b executor editing that tree in
parallel; nothing edited/committed there, no build run — Gradle would write into P2b's tree).
Cross-read: `SJ-STRIP-MAP.md` (§6 steps 1–7), `SJ-STRIP-REVIEW.md`, `SJ-BALANCE.md`,
`SJ-EMI-CLEANUP-REVIEW.md` (EMI liquidizing already verified).

**Snapshot window: `2026-12-26T21:37:03Z` → `21:39:57Z`. Tree is moving — counts drifted during
the audit.** doomgate-sj `HEAD` = `78718fb`. First recount `21:37:03Z`: `git status --porcelain`
= **1228** lines. Final recount `21:39:57Z`: **1229** lines (1228 tracked: 1041 D + 187 M,
`1884 insertions / 34052 deletions`, + 1 untracked `.port2b_tmp/`). The +1 during the audit was
`structure/goauld_temple/badlands_ziggurat/badlands_ziggurat.nbt` modified `21:38:32Z` — the
executor's step-G NBT scrub was still landing files at snapshot time. All counts below are this
snapshot, not the commit-to-come.

**Verdict: steps B–F effectively DONE, G in flight (NBT phase). One compile-break missed**
(`ProtectedBlock.java:10`, §2). Executor order evidenced by `.port2b_tmp/step{B,C,D,E,F,G}.py`
(+ `stepG_nbt.py`, `stepG_nbt2.py`, written 21:24–21:35Z). No `stepA.py` exists; strip-map §6
steps map as **B(1+2) C(3) D(4) E(5+6) F(7-recipes) G(7-data/NBT)**.

## 1. Progress vs strip steps A–G (strip-map §6)

| Step | Strip-map | State | Evidence at snapshot |
|---|---|---|---|
| A | — (no script) | NOT EVIDENCED | No `stepA.py` in `.port2b_tmp/`; dim-data work is inside stepB. No separate A artifact found. |
| B | 1+2 dims + sky | **DONE** | 9/9 `dimension/`, 10/10 `dimension_type/` deleted (dirs empty); planet `space_location` 9 + planet `address_region` 10 deleted; **stubs kept**: `data/minecraft/doomgate/space_location/{overworld,the_nether,the_end}.json` all present; **regions kept**: `.../doomgate/address_region/{terra,nether,end}.json` are the only 3 remaining. Cartouche tables rewritten per review §2 (`cartouche_{overworld,buried_gate}` = minecraft overworld/nether/end + `doomgate:milky_way`, M). Doomgate `worldgen/{biome,noise_settings,density_function}` = 0 files left. Sky Java gone: `PlanetSkyRenderers`, `SGJourneyDimensionSpecialEffects`, `ClientSkyConfig`, `ConfigScreenClientSky` deleted, 0 remaining refs in `src/main/java`. (Stellarview asset configs remain — §3.) |
| C | 3 mobs | **DONE, one deviation** | `EntityInit` emptied (all 7 types removed, empty register kept, −54/+3). Entity classes (13+`Unas`), 6 renderers, 4 models, `Layers` entries, `ModEvents` attributes, `GoauldHost`/`JaffaPouch` caps, factions, AI/goals, `GoauldItem`/`KaraKeshItem` deleted (130 java deletions total incl. D/E). **Deviation:** `GOAULD_TEMPLE`/`JAFFA_HOUSE` structure types + classes **retained** (only `CITY` removed from `StructureInit`); template-pool JSONs now have 0 mob-entity refs and `jaffa_house.json` has no spawners — executor kept mob-free shells where the map said delete structures. Confirm intent at commit review. |
| D | 4 weapons/armor | **DONE** | `ItemInit` −155/+10 (69 fields removed: matok, kara_kesh, naq/trinium swords+tools+armor, jaffa/jackal/falcon/system_lord armor, goauld items…); `ArmorMaterialInit.java` + `ToolMaterialInit.java` deleted; `StaffWeaponItem`, `TriniumArrowItem`, armor items, `WeaponStatePropertyFunction` deleted. `TabInit` −287: icons repointed (was `ItemInit.NAQUADAH`/`BlockInit.NAQUADAH_BLOCK` → gate item/block), naq tab body gone. 6 vanilla gravers kept+their recipes clean. The 4 naq/trinium **iris items kept by design** (recipes remapped in F per balance §3.4). |
| E | 5+6 ores/tech/power | **DONE** | `BlockInit` −422 (192 fields: 9 ores, raw/pure blocks, all naq building/weathering families, cables, generators, liquidizers, battery, ZPM). `FeatureInit`/`PlacedFeatureInit` spire bootstraps emptied, `ORE_SPIRE_FEATURE`/`SpireFeature` gone, 4 static spire JSONs deleted. Fluids stripped (`FluidInit` −4 fields, `FluidTypeInit` deleted, liquid blocks gone). **FE flipped:** `StargateJourneyConfig` `server.disable_energy_requirements` default `false→true` ✓. **DHD slots substituted:** `ClassicDHDEntity.generateEnergyCore()` + `ClassicDHDBlock.setupEnergyInventory()` now place inert `create:brass_ingot` (fallback iron) in both slots; `DHDCrystalMenu` fuel-rod routing removed; worktree `grep naquadah` in DHD classes = comments only ✓. Dead-but-compiling leftovers: `CommonTechConfig` liquidizer fields (clean vs HEAD), `SyncedConfig` still reads two of them (kept consistent). |
| F | 7 recipes | **DONE** | Recipe JSONs: **455 deleted / 57 modified** (455 = balance §4 count exactly). Spot-checks vs `SJ-BALANCE.md` §3 all match: ring `ABA/BQB/ABA` iron+brass+polished_rose_quartz count 2; `classic_dhd` zanite pattern `BBB/ZCZ/ZRZ`; crystallizing transfer/materialization = 100 mB `minecraft:water`, amounts 1; `crystal_base` ambrosium+diamond; `crystallizer` water_bucket+andesite_alloy. `CrystallizingRecipe.java` default fluid → `Fluids.WATER` (basic) / `Fluids.LAVA` (advanced) ✓. Review's 15 fluid-only crystallizing recipes all modified ✓. Map A.1's `ancient_gene_detector, plasma_converter, syringe, vial, temp_kara_kesh, zpm_*` (9) **deleted instead of substituted — correct per balance §4**, not a miss. |
| G | 7 tags/loot/adv/NBT | **PARTIAL / IN FLIGHT** | Tags 60 D / 71 M, loot 185 D / 2 M, advancements 32 D / 5 M, Patchouli 10 D. 16 doomgate naq item tags rewritten to `required:false` `#c:` refs (safe dead tags). NBT scrub still running at snapshot (§2/§4). Umbrella-tag prune missed (§3). |

## 2. Compile-risk forecast (static scan; no build run in parallel tree)

Method: removed-field scan (`Holder.FIELD` for every field removed from every modified holder,
vs 557 java files on disk) + deleted-class scan (130 deleted `.java` basenames) + doomgate
import-resolution over all remaining java + `doomgate:<removed-like>` string-literal scan.

- **Init-field dangling refs: 0.** No remaining java references any removed `ItemInit`/
  `BlockInit`/`EntityInit`/`BlockEntityInit`/`MenuInit`/`FluidInit`/`StructureInit` field.
  (`StructureInit.CARTOUCHE` hit was a scan false positive — field retained in worktree.)
- **Deleted-class refs: 2 real, rest false positives.** Cleared: `Goauld*` hits are kept
  `TransportRingsMenu.Goauld` inner classes; `CommonCableConfig` (`ForgeEvents:189`) and
  `LiquidNaquadahReactorCoreItem` (`ItemInit:74`) are comments/block-comments.
- **🔴 MISSED compile-break (1): `common/blocks/ProtectedBlock.java:10`** imports deleted
  `io.github.lo3chan.doomgate.common.block_entities.zpm.AbstractZPMHolderEntity` — the only
  unresolvable doomgate import in the tree. The import is unused in the file body; the file is
  **clean vs HEAD (untouched by any step)**, so this will fail P2b's next `compileJava` unless
  the executor's remaining compile-fix pass catches it. One-line fix for the executor.
- String-literal scan (`doomgate:naquadah*` etc. in java, iris excluded): **0 hits**.
- Dead-but-compiling (not breaks): `SoundInit` naq/trinium armor equip sounds retained;
  `CommonTechConfig` liquidizer config block; `LiquidizingRecipeInput` class (per EMI review).
- JSON-side dangling (runtime warnings, not compile): §3 tags + §4 NBTs.

## 3. Data-integrity spot-checks

- **Lang: untouched (0 files in status).** `en_us.json` still 1228 keys incl. 291 naq-family-ish
  keys (6 locales). Harmless orphans per strip-map §5 — expected, cleanup optional.
- **Assets: untouched** except 10 Patchouli deletions. 938 naq/trinium-named asset files remain
  on disk (blockstates/models/sounds) — orphans, harmless, incomplete cleanup. Planet-dim ids in
  remaining JSON occur **only** in 7 stellarview asset configs; 0 in `data/`.
- **Advancements: clean.** 32 deleted (9 `visit_*`, 12 `recipes/naquadah/*`, `temp/{kara_kesh,matok}`,
  technology naq line). Remaining advancements: **0 with a deleted parent**, 0 criteria referencing
  deleted naq/mob items. The 3 kept gate-block advancements were repointed to `create:brass_ingot`
  criteria (folder/criterion still named `naquadah`/`has_naquadah` — cosmetic only).
- **Tags:** doomgate naq tags → optional refs (above, safe). 🔴/🟡 **Missed prune:** 5 clean
  umbrella files still PLAIN-reference deleted tags (no `required:false`): `c/tags/item/{buckets:
  liquid+heavy_liquid_naquadah, ingots: naquadah+naquadah_alloy, nuggets: naquadah_alloy,
  purified_ores: naquadah, raw_materials: naquadah+naquadria+trinium}` — 9 dangling `#c:` refs.
  `iris.json` is fine (kept iris items); empty `incorrect_for_{naquadah,trinium}_tool` and
  `trinium_arrow_can_break` tags are dead but harmless.
- **Recipes/worldgen remaining:** naq strings only in the 4 kept iris recipes (results/filenames,
  ingredients substituted ✓). `worldgen/configured_feature` left = lake/patch/rock only; placed =
  lake/diamond/patch/rock. Mob entity ids in remaining JSON: **0**.

## 4. Alarms / out-of-scope check

- **`build.gradle` / `gradle.properties`: clean (0 diff).** ✓
- **`compat/ip`: does not exist** (only `compat/emi/` under `compat/`). EMI diff = liquidizing
  only (verified in `SJ-EMI-CLEANUP-REVIEW.md`); JEI = liquidizing deletion only; cctweaked
  untouched. ✓
- **SJ config (7 paths, in-scope but broad):** `StargateJourneyConfig` M (FE flip + generator/
  cable/sky blocks removed), `SyncedConfig` M, `ConfigScreenClient` M; deleted `ClientSkyConfig`,
  `CommonCableConfig`, `CommonNaquadahGeneratorConfig`, `ConfigScreenClientSky` — all consistent
  with removed features (§1E).
- **🟡 Extra-scope deletions (2):** `data/ad_astra/doomgate/space_location/{glacio,glacio_orbit}.json`
  deleted — not in strip-map's planet list and no `glacio` mention in `stepB.py`. Low risk
  (fallback auto-region path covers other dims; review §1.2), but confirm intent before commit.
  Deletion namespaces overall: doomgate 875, `c` 24, ad_astra 2 (data) — otherwise clean.
- **🟡 NBT scrub in flight:** 5 untouched goauld_temple NBTs (`desert_pyramid{,_bottom}`,
  `desert_pyramid/abandoned{,_bottom}`, `jungle_pyramid`) still contain palette/inventory strings
  `sgjourney:liquid_naquadah` + `sgjourney:naquadah_power_cell` at snapshot, while
  `stepG_nbt2.py` was actively rewriting NBTs (`21:38:32Z` newest file). Likely-next-step, but
  if the scrub ends without them, those structures place unknown blocks. Re-verify at commit.
- **`.port2b_tmp/` (untracked, 8 scripts, 21:24–21:35Z):** executor scratch (`stepB`…`stepG`,
  `stepG_nbt`, `stepG_nbt2`), ~68 KB. Contains no unapplied product files — except that
  `stepG_nbt2`'s effects were still landing at snapshot. **Do not commit it; executor should
  delete/ignore it before the P2b commit.** No other untracked files in doomgate-sj.

## Bottom line

Strip is substantively complete through step F and mid-step-G at snapshot (1229 status lines,
tree moving). Blockers for P2b's next compile: **1 missed unused import**
(`ProtectedBlock.java:10`). Before commit, executor still owes: NBT scrub completion (5 temple
NBTs), 5 umbrella-tag prunes, ad_astra-glacio intent confirm, goauld_temple/jaffa_house
keep-shells confirm, and `.port2b_tmp/` removal. Lang/asset orphans are harmless leftovers.
