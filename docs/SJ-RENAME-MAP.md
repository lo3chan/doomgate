# SJ rename surface map — `sgjourney` → `doomgate` (Phase 2, doomgate-sj fork)

Scope: **map only, no decisions taken on entry renames.** Source read-only:
`stargate-lab/StargateJourney` @ `626edacb` (mod version `0.6.57-alpha`, MC 1.21.1 / NeoForge 21.1.248).
Assumed rename target: modid `doomgate`, Java package last segment `sgjourney`→`doomgate`
(i.e. `net.povstalec.sgjourney` → `net.povstalec.doomgate`; keeping group `net.povstalec` assumed —
any other group name is the same sed shape). All counts below are grep/regex evidence
(tokenized string literals, not naive per-line regex — naive regex overcounts multi-literal lines).

Headline: **685 Java files, 2,817 own-package import lines, 695 `"…sgjourney…"` literals,
10,469 `sgjourney:` refs in resource JSON (+5,680 `.sgjourney.` translation-key segments),
4,714 files under `src/` total.** Single MODID constant ⇒ modid itself is a 1-line code change;
the package/resource churn around it is the work.

---

## 1. Java

| Surface | Count | Evidence |
|---|---|---|
| `.java` files under `src/` | **685** (683 main + 2 test) | `find src -name '*.java'` |
| Files with `package net.povstalec.sgjourney…` | **685 / 685** (1 package line each; sub-packages: `common` 519, `client` 158, `api` 7, main class 1) | package moved with dir tree |
| Import lines `import net.povstalec.sgjourney…` | **2,817 lines in 566 files** (70 of them wildcard `….*`) | compiler catches every miss |
| String literals containing `sgjourney` | **695** in 144 files (proper tokenization) | breakdown below |
| `sgjourney.` substring occurrences in Java | 5,123 in all 685 files | mostly package+imports (above) |
| `StargateJourney` (class name) | **828 occurrences / 216 files** | renaming the class is a separate, compiler-checked axis (§4) |
| `sgjourneyLocation(...)` helper method | **307 occurrences / 132 files**, defined `StargateJourney.java:642` | internal API; rename → `doomgateLocation` ripples mechanically |
| `povstalec` outside import/package lines | **1**: a docs URL in `SchrodingersMapItem.java:123` (`povstalec.github.io/StargateJourney/troubleshooting/`) | not auto-rewritten; leave or update manually |

### 1a. MODID constant — single definition ✓

```
src/main/java/net/povstalec/sgjourney/StargateJourney.java:112
    public static final String MODID = "sgjourney";
```
Used as `@Mod(StargateJourney.MODID)` (`:109`, `:421`) and passed to every
`DeferredRegister.create(…, StargateJourney.MODID)` / `ResourceLocation.fromNamespaceAndPath(MODID, …)`
in `common/init/*` (~24 files) and elsewhere. **Modid rename = this 1 line +
`gradle.properties` `mod_id` (must match, per its own comment) + resource dirs/refs (§2).**
Neighbouring constants are other mods' ids and stay: `STELLAR_VIEW_MODID="stellarview"` `:116`,
`IRIS_MODID="iris"` `:117`, `COMPUTERCRAFT_MODID="computercraft"` `:118`.

### 1b. String literals `"…sgjourney…"` — 695, by kind

| Kind | Count | Files | Action |
|---|---|---|---|
| Translation-key segment `.sgjourney.` e.g. `"tooltip.sgjourney.energy_buffer"`, `"block.sgjourney.stargate.same_variant"` | **676** | 137 | sed `.sgjourney.`→`.doomgate.`; **required** — block/item auto-keys become `block.doomgate.…` when namespace flips, so lang keys must flip too or names show raw |
| Namespace `"sgjourney:…"` e.g. `"sgjourney:milky_way_dhd"` (DHD blocks), `"sgjourney:abydos"` | **15** | 10 | sed `sgjourney:`→`doomgate:` |
| Bare `"sgjourney"` | **2** | 2 | ① MODID def (`StargateJourney.java:112`) ② `RegionUpdateHelper.java:129` (`new RegionStorageInfo(…, "sgjourney")` — region-file migration label; **easy to miss, not covered by namespace sed**) |
| Config filenames `"sgjourney-client.toml"`, `"sgjourney-common.toml"` | **2** | 1 (`StargateJourney.java`) | renaming changes on-disk config filenames (user configs orphaned) — fork-acceptable, document it |

Top literal-heavy files: `client/screens/RingPanelScreen.java` 34, `client/screens/dhd/DHDCrystalScreen.java` 34,
`common/init/CommandInit.java` 33, `common/blockstates/InterfaceMode.java` 32,
`client/screens/TransportRingsScreen.java` 30, `PocketCrystalComputerMainScreen.java` 23,
`AbstractStargateEntity.java` 21, `ConfigScreenClientDHD.java` 19. (Command registration itself uses
`Commands.literal(StargateJourney.MODID)` in CommandInit — auto-adapts ✓.)

Saved-data filenames are MODID-derived (`FILE_NAME = StargateJourney.MODID + "-stargate_network"` etc.
in `common/data/{StargateNetwork,StargateNetworkSettings,TransporterNetwork,Universe,Factions,ConduitNetworks,BlockEntityList}.java`)
— they auto-flip; consequence: **existing worlds' SJ saved data is orphaned by a modid change regardless
of entry-name choices.** Accepted fork breakage, but state it in release notes.

---

## 2. Resources

| Tree | Files |
|---|---|
| `src/main/resources/assets/sgjourney` | **2,469** (models 779, textures 1,190, blockstates 259, sounds 52, patchouli 42, `sgjourney/` custom-registry assets 103, stellarview 36, lang 6, font 1, root `sounds.json`) |
| `src/main/resources/data/sgjourney` | **1,394** (recipe 568, loot_table 224, worldgen 171, tags 129, `sgjourney/` custom 132, structure 85 .nbt, advancement 60, …) |
| Other namespaces under `data/` shipped by SJ | 162 files: `c` 59, `minecraft` 38, `common_stargates` 38, `ad_astra` 11, `stellaris` 10, others ≤2 — **namespace dirs stay; their `sgjourney:` contents flip** (below) |
| `assets/minecraft` | 1 file (`atlases/blocks.json`, no SJ refs) |
| Resources total | 4,028 files; **4,004** have `sgjourney` in path **or** text content |

### 2a. `"sgjourney:"` ResourceLocation refs in JSON — 10,469 occurrences / 2,591 files

By namespace: `assets/sgjourney` **6,516** (1,207 files), `data/sgjourney` **3,265** (1,244 files),
`data/minecraft` 411 (37), `data/c` 122 (54), `data/neoforge` 43 (2), `data/common_stargates` 41 (22),
`data/ad_astra` 33 (11), `data/stellaris` 30 (10), `rftools`/`ae2`/`compactmachines`/`irons_spellbooks` 2 each (1).

By dir inside `assets/sgjourney`: blockstates 3,066 · `sgjourney/` (point_of_origin/symbols/stargate_variant/symbol_set custom assets) 1,714 ·
models 1,495 · `sounds.json` 104 · patchouli_books 85 · stellarview 51 · font 1 · **lang 0** (lang uses `.sgjourney.` keys, §2b).

By dir inside `data/sgjourney`: recipe 1,579 · tags 522 (item 246, block 183, worldgen 87, entity_type 4, banner 2) ·
worldgen 372 · loot_table 293 · `sgjourney/` custom registries 241 · advancement 214 · dimension 33 · dimension_type 9 · banner_pattern 2 ·
damage_type 0 (file names are the ids).

`.sgjourney.` segments in resource JSON: **5,680 total** = lang files 5,402 (en_us 1,225; cs_cz 1,177; ru_ru 1,124;
pt_br 665; ja_jp 613; fr_fr 598) + 278 value-side names in custom-registry JSON (`"point_of_origin.sgjourney.abel"`,
`"solar_system.sgjourney.abydos"`). **Both sed patterns are needed; neither alone suffices.**

Non-JSON text: 2 `.mtl` files carry `map_Kd sgjourney:block/universe_stargate_chevron(_engaged)` — the only
non-JSON refs (12 `.mcmeta`, 2 `.obj`: 0). Binary path-only files (content untouched by rename, dir move only):
1,179 `.png` + 52 `.ogg` + 85 `.nbt` = 1,316.

### 2b. Templates, META-INF, AT, mixins

- **Template** `src/main/templates/META-INF/neoforge.mods.toml` (sole template file): `modId="${mod_id}"` ✓ auto,
  dependencies keyed `[[dependencies.${mod_id}]]` ✓ auto. **Only hardcoded SJ string: `logoFile="sgjourney_large.png"` :38**
  → rename root `src/main/resources/sgjourney_large.png` + this line together.
  `#updateJSONURL="https://change.me.example.invalid/updates.json"` :32 — **commented placeholder, not a live URL; nothing to migrate.**
- **AccessTransformer** `src/main/resources/META-INF/accesstransformer.cfg` (wired in `build.gradle:82`):
  **0 references to own classes** — all 14 entries target `net.minecraft.*` (ModelPart, AbstractWidget, CycleButton,
  DimensionDataStorage, JigsawPlacement, MinecraftServer). **Contrary to the initial suspicion, package rename does NOT touch AT.** ✓
- **Mixins: none.** No `*.mixins.json` anywhere; only the commented-out template stub
  (`#config="${mod_id}.mixins.json"` :51). No `META-INF/services`, no `coremods.json`.
- **`gradle.properties`**: `mod_id=sgjourney`, `mod_group_id=net.povstalec.sgjourney` (the only `povstalec` outside Java);
  `mod_name=Stargate Journey`, `mod_authors`, `mod_description`, `mod_license` are display/legal fields for manual edit.
- **`publish.config.json`** (Modrinth/CurseForge publisher config): **one shared project identity for all loaders** —
  top-level `modrinth_project_id="qlc8dxM6"`, `curseforge_project_slug="sgjourney"`, `curseforge_project_id="689083"`;
  per-artifact entries differ only by game version/loader (Forge ≤1.20.1, NeoForge 1.21.1). There is **no per-loader
  Modrinth id** — a doomgate fork needs *new* ids decided at publishing time (compile/run unaffected).
  Stale bits: old artifacts reference `src/main/resources/META-INF/mods.toml` (doesn't exist in this tree; main-branch
  1.21.1 entry correctly lists only `gradle.properties`) and branch names `stargatejourney-*`. Document, don't sed blindly.
- **`settings.gradle`**: no `rootProject.name` (Gradle defaults to directory name); `archivesName="${mod_id}-${minecraft_version}"`
  in build.gradle is explicit ⇒ artifact name auto-adapts ✓.
- **Run configs auto-adapt ✓ verified**: `build.gradle` uses `project.mod_id` for gametest namespaces (:91,:97,:105),
  data-gen `--mod` (:115), mods binding `"${mod_id}"` (:139) and `testedMod` (:146). `src/generated/resources/` doesn't
  exist in-tree (datagen output, providers keyed on MODID) — nothing to rename there.
- **Tests**: 2 files, same package tree (`src/test/java/net/povstalec/sgjourney/common/sgjourney/{SpaceLocation,Trinary}Test.java`) — move with main tree.
- No `package-info.java` anywhere. `.github/` contains 0 `sgjourney` refs (workflows are generic/publish-plugin driven).

---

## 3. Registry entry names (the risky axis — mapped, not decided)

Extraction: literal first-argument names of `DeferredRegister.register(...)` + local helpers
(`registerBlock`, `registerStargateBlock`, `registerDHDBlock`, `registerSoundEvent`, `registerMenuType` (2nd arg), …)
in `common/init/*.java` (30 files), plus `sgjourneyLocation("…")` damage-type keys. No loops/`String.format`
generate names (verified) — every entry name is a literal.

**602 entry-assignment literals → 533 unique entry names** (543 unique strings incl. 10 pre-existing
`addAlias` old-names, §3c). Per init file (assignments): BlockInit 258, ItemInit 128, BlockEntityInit 40,
MenuInit 38, DataComponentInit 30, SoundInit 25, StargateInit 12, RecipeTypeInit 10, StructureInit 10,
EntityInit 7, StatisticsInit 7, rest ≤5 each. Plus 1 outside init (`BiomeModifiers.java` `"ores"`),
and 30 `TagInit.tag("…")` tag names (not registry entries, but same rename mechanics).

### 3a. Names containing lore keywords (unique-name counts)

| Fragment | Unique entries | Where |
|---|---|---|
| `naquadah` | **208** | blocks/items/fluids/tools/recipes/menus — ~39% of all entries (details §3d) |
| `stargate` | **40** | full list §3b |
| `dhd` | **24** | full list §3b |
| `iris` | 16 | §3b |
| `goauld` 12 · `jaffa` 10 · `wormhole` 6 · `naquadria` 5 · `zpm` 4 · `cartouche` 7 · `chevron` **2** · `kawoosh` 2 · `transporter` 3 |
| Neutral (no lore fragment) | ~212 | e.g. `crystallizer`, `transceiver`, `archeologist`, `communication_crystal`, `trinium_*`, `energy`, `frequency` — keep-as-is candidates under any plan |

### 3b. Candidate lists (complete)

- **`stargate` (40):** andromeda_stargate, buried_stargate, buried_stargate_placement, classic_stargate,
  classic_stargate_base_block, classic_stargate_chevron_block, classic_stargate_ring_block, common_stargate,
  distance_traveled_by_stargate, engraving_andromeda_stargate, engraving_classic_stargate, engraving_milky_way_stargate,
  engraving_universe_stargate, exposed_universe_stargate_bearing, milky_way_stargate, oxidized_universe_stargate_bearing,
  pegasus_stargate, stargate_blocks, stargate_items, stargate_outpost, stargate_pedestal, stargate_placement,
  stargate_shielding_ring, stargate_stuff, stargate_temple, stargate_upgrade, stargate_upgrade_crystal, stargate_variant,
  stargate_variant_crystal, stargate_void_structure, stargate_wormhole_travel, tollan_stargate, universe_stargate,
  universe_stargate_bearing, universe_stargate_chevron, waxed_exposed_universe_stargate_bearing,
  waxed_oxidized_universe_stargate_bearing, waxed_universe_stargate_bearing, waxed_weathered_universe_stargate_bearing,
  weathered_universe_stargate_bearing.
- **`dhd` (24):** {andromeda, classic, milky_way, pegasus, universe} × {`_dhd`, `_dhd_crystal`, `_dhd_enter`, `_dhd_press`}
  + engraving_{andromeda,classic,milky_way,universe}_dhd (no pegasus engraving).
- **`chevron` (2):** classic_stargate_chevron_block, universe_stargate_chevron.
- **`iris` (16):** bronze/copper/diamond/golden/iron/netherite/steel/trinium_iris, naquadah_iris, naquadah_copper_iris,
  naquadah_iron_iris, iris (damage type), iris_durability, iris_texture, iris_thud, times_smashed_against_iris.
- **`wormhole` (6):** reverse_wormhole, stargate_wormhole_travel, times_killed_by_wormhole, times_used_wormhole, wormhole_enter, wormhole_idle.
- **`kawoosh` (2):** kawoosh (damage type), times_killed_by_kawoosh.

### 3c. Per-entry reference cost (top candidates — exact `sgjourney:<name>` string refs)

Measured: occurrences of `sgjourney:<name>` (word-boundary) in all resource JSON + files whose stem = name + en_us lang keys + Java `"name"` literals.
**String counts understate**: blockstate/model/loot/recipe file *names* are implicit refs (block `X` → `blockstates/X.json`, `models/block/X.json`, …).

| Entry | `sgjourney:X` occ / files | Main dirs | Exact-stem files (all ext) | en lang keys | Java `"X"` |
|---|---|---|---|---|---|
| milky_way_stargate | 17 / 17 | tags 6, patchouli 4 | 7 | 1 (6 all locales) | 3 |
| milky_way_dhd | 11 / 10 | tags 7 | 7 | 1 | 3 |
| classic_dhd | 11 / 9 | tags 6 | 5 | 1 | 3 |
| universe_stargate | 10 / 10 | tags 6 | 7 | 1 (6) | 3 |
| pegasus_stargate | 12 / 12 | tags 5 | 10 | 1 (6) | 3 |
| classic_stargate_chevron_block | 7 / 6 | tags/advancement 2+2 | 6 | 1 (6) | 1 |
| universe_stargate_chevron | 5 / 5 | recipe/loot/adv 1 ea | 9 | 1 | 1 |
| universe_dhd / pegasus_dhd / andromeda_dhd | 8 / 9 / 7 | tags ~6 | 6 / 7 / 6 | 1 | 3 ea |
| classic_stargate / tollan_stargate / andromeda_stargate | 9 / 8 / 6 | tags 5–6 | 7 / 7 / 5 | 1 | 3/3/2 |
| iris (damage type alone) | 8 / 8 | tags 7 | 3 | 2 (12 all locales) | 4 |
| iron_iris | 4 / 4 | mixed | 4 | 1 | 1 |
| naquadah (item) | 37 / 36 | recipe 28, advancement 7 | 11 | 1 (6) | 2 |
| naquadah_ingot | 36 / 34 | recipe 31 | 3 | 1 (3) | 1 |
| liquid_naquadah | 31 / 23 | recipe 20, models 10 | 4 | 1 | 5 |
| common_stargate (structure) | 14 / 14 | worldgen 14 | 2 | 0 | 1 |
| stargate_items / stargate_blocks (creative tabs) | 0 / 0 | — (lang `itemGroup.…` keys only) | 0 | via itemGroup keys | 2 ea |

Each gate/dialer entry is registered **3× under the same name** (Block + BlockEntity + BlockItem via helpers in
BlockInit/BlockEntityInit/ItemInit) — an entry rename must hit all three consistently, plus its model/blockstate/lang/recipe/loot files.
**Existing migration precedent:** 10 `addAlias(old, new)` calls already in tree (`transport_rings`→`goauld_transport_rings`,
`ring_panel`→`goauld_ring_panel`, `naquadah_alloy`→`naquadah_iron_alloy`, … in BlockInit:861-862, ItemInit:352-358,
BlockEntityInit:131-132) — entry renames can ship old→new aliases so old worlds/recipes keep resolving.

### 3d. `naquadah` — the fragment that must NOT be in Phase 2 scope

208 unique entries contain it (52 `*block*`, 11 liquid/fluid, 62 containing `axe` incl. pickaxe-family names, tools/armor/iris/generator/cable…).
Fragment totals across resources: **4,795** `sgjourney:…naquadah…` path occurrences, **1,385 filenames** containing `naquadah`,
6,105 bare substring hits in JSON. A `naquadah→doomite` (or any) rename = renaming ~40% of the mod's content surface
(also `data/c/tags/…/naquadah.json` common-tag files other mods consume). **Map option only: keep `naquadah*` entries,
or treat as its own later phase with aliases.** Same logic, smaller scale, for `stargate` fragment:
1,224 `sgjourney:…stargate…` path occ / 351 filenames (but only 40 *entry* names; most hits are file paths of those entries' assets).

Under a **modid-only** rename every entry id changes namespace anyway (`sgjourney:universe_stargate`→`doomgate:universe_stargate`);
keeping entry *paths* identical means data files need only the `sgjourney:`→`doomgate:` sed — no file renames beyond the two namespace dirs.

---

## 4. Non-obvious coupling

- **CC:Tweaked** (`common/compatibility/cctweaked/`, 22 files): peripherals attach via NeoForge capability registration
  bound to BlockEntity holders (`RegisterCapabilitiesEvent.registerBlockEntity(PeripheralCapability.get(), BlockEntityInit.…)`),
  **no string type-registry**; the only Lua-facing type strings are `"transceiver"` (`TransceiverPeripheral.java:39`)
  and `InterfaceType` names `basic_interface`/`crystal_interface`/`advanced_crystal_interface`
  (`AbstractInterfaceEntity` enum, also menu/BE entry names). Modid rename: **zero forced changes**; entry renames to
  those names *would* break player Lua scripts — flag if Phase 3 touches them. Gated on `ModList.isLoaded("computercraft")` ✓ auto.
- **JEI** (`common/compatibility/jei/`, 4 files): plugin discovered by `@JeiPlugin` annotation scanning (no services file,
  no modid string); plugin UID + recipe-category ids/textures via `sgjourneyLocation("jei_plugin"|"crystallizing"|…)` ✓ auto-adapt namespace.
- **GeckoLib: not used.** No dependency in `build.gradle`/`gradle.properties`, no `geo/`/`animations/` dirs, no Geo* classes.
  Models are vanilla JSON, except 2 OBJ+MTL pairs (`universe_stargate_chevron(_engaged)`) whose `.mtl` `map_Kd` lines carry `sgjourney:` refs (§2a).
- **Cross-mod data (SJ → others, untouched by anchored sed):** `data/sgjourney` refs other namespaces 3,634× `minecraft:`
  (+ simplygraves 24, create 18, ad_astra 4, …); `assets/sgjourney` refs `minecraft:` 322, `stellarview:` 100, `patchouli:` 54.
  Anchored `sgjourney:`→`doomgate:` sed leaves all of these intact ✓. Reverse direction: 28 files under
  `data/<other-mod>/sgjourney/space_location/*.json` (ad_astra 11, stellaris 10, minecraft 3, ae2/rftools/compactmachines/irons_spellbooks 1 ea)
  register SJ space locations in other namespaces; their *contents* (`"sgjourney:terra"`…) flip with the sed, the inner
  `sgjourney/` path segment is a fork-internal convention — renaming it (`minecraft:doomgate/space_location/…`) is optional/cosmetic
  but must be decided consciously (external mods' future bridge files would follow the new segment).
- **Patchouli book**: `assets/sgjourney/patchouli_books/stargate_journey/en_us/…` (42 files) — book-id segment `stargate_journey`
  is referenced nowhere in Java/JSON (0 hits); renaming the folder is self-contained cosmetic, namespace flip alone yields `doomgate:stargate_journey`.
- **`StargateJourney` class + `sgjourneyLocation` helper** (if renamed, e.g. `Doomgate`/`doomgateLocation`): 828 occ/216 files + 307 occ/132 files,
  fully compiler-checked. The `common/sgjourney/**` lore subpackage (`common.sgjourney.stargate.*`, `.dhd.*`, …) moves with the package tree.
- **Config filenames** `sgjourney-client.toml`/`sgjourney-common.toml` (§1b) and **RegionUpdateHelper bare `"sgjourney"`** are the
  only non-sed-obvious Java strings. The `povstalec.github.io` URL (§1) is the only non-package `povstalec` string.

---

## 5. Rename plan (ordered) + estimate + recommendation

Assumes target package `net.povstalec.doomgate`; substitute group as decided.

1. **Dirs first (git mv):** `java/net/povstalec/sgjourney` → `…/doomgate` (incl. test tree);
   `resources/assets/sgjourney` → `assets/doomgate`; `resources/data/sgjourney` → `data/doomgate`;
   root `sgjourney_large.png` → `doomgate_large.png`.
2. **`gradle.properties`**: `mod_id=doomgate`, `mod_group_id=net.povstalec.doomgate` (+ manual display fields). **MODID constant** `StargateJourney.java:112` → `"doomgate"`.
3. **Package/imports (Java):** `s/net\.povstalec\.sgjourney/net.povstalec.doomgate/g` on all `.java` (package 685 + imports 2,817).
4. **Java strings:** `s/\.sgjourney\./.doomgate./g` (676 literals), `s/"sgjourney:/"doomgate:/g` (15), manual fixes: bare `"sgjourney"` ×2 (`:112` done in step 2; `RegionUpdateHelper.java:129`), config toml names ×2.
5. **Resource JSON:** `s/sgjourney:/doomgate:/g` (10,469 occ / 2,591 files) and `s/\.sgjourney\./.doomgate./g` (5,680 occ, incl. all 6 lang files).
   **Non-JSON text:** same first sed on `*.mtl` (2 refs). Verify zero remaining `sgjourney` in `src/main/resources` text files.
6. **Template:** `logoFile="doomgate_large.png"` (neoforge.mods.toml:38). AT: **no change**. Mixins: none.
7. **Optional same-phase cosmetics (compiler-checked, do together or not at all):** class `StargateJourney`→`Doomgate` (828 occ/216 files),
   helper `sgjourneyLocation`→`doomgateLocation` (307/132), `common/sgjourney` subpackage name, patchouli book folder, other-ns `sgjourney/` space_location segment.
8. **Publishing (separate decision):** new Modrinth/CurseForge ids in `publish.config.json`; `mod_name`/authors/description in gradle.properties + template credits policy (attribution must be retained — see SJ-FORK-NOTES.md).
9. **Verify:** `grep -rn sgjourney src/` must return only consciously-kept hits (e.g. attribution/credits, CC type strings if kept, publish ids if staged);
   compile; run client (missing-model log scan), data gen, gametests.

### Compile-fix risk ranking

| # | Risk | Count | Failure mode |
|---|---|---|---|
| 1 | Package move + imports | 685 files / 2,817 lines | Compile errors — loud, mechanical, lowest mystery risk |
| 2 | Class/helper rename (if done) | 216 + 132 files | Compile errors — loud |
| 3 | `sgjourney:` in JSON | 10,469 occ / 2,591 files | **Silent at compile** — missing models/recipes/loot at runtime; grep-to-zero gate required |
| 4 | `.sgjourney.` translation keys | 676 Java + 5,680 JSON occ | Silent raw-key text if any locale/literal missed |
| 5 | Easy-miss singles | `RegionUpdateHelper:129`, 2 config tomls, 2 `.mtl` refs, logoFile | Silent behaviour/texture/config loss |
| 6 | Entry renames (Phase 3 only) | per-entry §3c | Filename-implicit refs (blockstates/models/loot) + 3-registry consistency; mitigable with `addAlias` precedent |
| 7 | AT / mixins | — | **None** (AT vanilla-only; no mixins exist) |

### Estimate

Content-edited files ≈ **3,300** (685 Java [all move; ~all edited] + 2,602 resource text files + template/gradle/root),
path-moved files ≤ **4,700** (all of `src/`), of which 1,316 binary files move without content change.
Scripted sed+mv execution: ~1–2 h. Compile-fix + grep-to-zero + easy-miss sweep: ~1–2 h. Runtime verification
(client boot, model/recipe log scan, datagen, gametests): ~1–2 h. **Full modid+package rename: ~4–8 h total.**
Entry renames add ~0.5–1 h per top candidate cluster (all 6 stargate + 5 dhd variants ≈ +3–5 h incl. alias wiring);
a `naquadah` fragment rename is a separate multi-day phase (208 entries / 1,385 filenames) — exclude from Phase 2.

### Recommendation

**Full rename (modid + package + dirs + strings + class/helper), entry names KEPT.**
Entry paths (`universe_stargate`, `milky_way_dhd`, `naquadah_ingot`, …) stay byte-identical under the new
`doomgate:` namespace: data files need only the anchored seds, no per-entry file renames, no alias burden,
and CC/JEI/lang path conventions survive. De-Stargate entry renames (`universe_stargate`→`universe_doomgate` etc.)
are a well-precedented Phase 3 (cheap per entry, §3c, `addAlias` available) — but `naquadah*` entries should be
excluded from any entry-rename phase or explicitly scoped as their own project. Publish ids and Patchouli/CC
Lua-facing strings (`transceiver`, `basic_interface`) are decision points, not compile blockers.

*Generated by analyst SJ-P0 (Muse) from source @626edacb; counts reproducible via the greps described in §1–§3.*
