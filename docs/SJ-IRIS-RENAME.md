# SJ-IRIS-RENAME - map for renaming kept iris items

- Anchor: `doomgate-sj` at `bd656b8b543eea2198ccd2a9eb6b109ba1f6c720`
  (`[port-2b] Strip planet dimensions/mobs/weapons/armor/ores; rebalance gate
  crafting to aeroscapes (SJ-BALANCE)`), which is also `origin/main` there.
  All evidence below is `git show` / `git grep ... bd656b8` (read-only;
  nothing in doomgate-sj was edited for this map).
- Stability vs FINAL churn: doomgate-sj HEAD at analysis time was
  `d68b363cf669efebf8af12beb05e4e09f460a4e6`; `git diff --name-only
  bd656b8 HEAD` touches 61 files (NOTICE, README, structure NBTs) and
  **zero iris paths**, so this map stays valid on top of FINAL's work.
- Finding being mapped: SJ-FINAL-VERIFY-REVIEW2 (docs/SJ-FINAL-VERIFY-REVIEW2.md
  lines 10, 62-65) - P2b kept `doomgate:naquadah_iris` /
  `doomgate:naquadah_copper_iris` / `doomgate:naquadah_iron_iris` /
  `doomgate:trinium_iris` item ids after stripping naquadah/trinium content;
  the ids and display names still say naquadah/trinium even though the
  recipes (post-balance) no longer use those materials.

## 1. Iris entries inventory (at bd656b8)

### 1a. Registration - `src/main/java/io/github/lo3chan/doomgate/common/init/ItemInit.java:171-193` (at bd656b8)

`DeferredRegister.Items ITEMS = DeferredRegister.createItems(ModID)` (line 21);
11 iris entries, all `DeferredItem<StargateIrisItem>`, `stacksTo(1)`:

| Field (line) | Registry id | Extra props | Texture const | Durability config (CommonIrisConfig) |
|---|---|---|---|---|
| COPPER_IRIS (171) | `copper_iris` | - | COPPER_IRIS | copper_iris_durability = 1024 |
| IRON_IRIS (173) | `iron_iris` | - | IRON_IRIS | iron_iris_durability = 2048 |
| GOLDEN_IRIS (175) | `golden_iris` | - | GOLD_IRIS | gold_iris_durability = 1024 |
| DIAMOND_IRIS (177) | `diamond_iris` | - | DIAMOND_IRIS | diamond_iris_durability = 8192 |
| NETHERITE_IRIS (179) | `netherite_iris` | fireResistant | NETHERITE_IRIS | netherite_iris_durability = 16384 |
| **NAQUADAH_IRIS (182)** | **`naquadah_iris`** | fireResistant | NAQUADAH_IRIS | naquadah_iris_durability = 4096 |
| **NAQUADAH_COPPER_IRIS (184)** | **`naquadah_copper_iris`** | fireResistant | NAQUADAH_COPPER_ALLOY_IRIS | naquadah_copper_alloy_iris_durability = 8192 |
| **NAQUADAH_IRON_IRIS (186)** | **`naquadah_iron_iris`** | fireResistant | NAQUADAH_IRON_ALLOY_IRIS | naquadah_iron_alloy_iris_durability = 8192 |
| **TRINIUM_IRIS (188)** | **`trinium_iris`** | - | TRINIUM_IRIS | trinium_iris_durability = 16384 |
| BRONZE_IRIS (191) | `bronze_iris` | - | BRONZE_IRIS | bronze_iris_durability = 4096 |
| STEEL_IRIS (193) | `steel_iris` | - | STEEL_IRIS | steel_iris_durability = 4096 |

Bold = the 4 ids to rename. Creative-tab entries: `TabInit.java:163-175`
accepts all 11 (`ItemInit.<FIELD>.get()`), incl. lines 169-172 for the 4.

### 1b. Classes - iris is an item, not a block/block-entity

- No iris block or block-entity registration: `git grep -i iris` over
  `BlockInit.java` / `BlockEntityInit.java` at bd656b8 = 0 hits.
- `common/items/StargateIrisItem.java` - the item class (extends Item).
  Lines 19-31 hold per-variant **entity-texture** `ResourceLocation`
  constants (paths `textures/entity/stargate/iris/<name>.png`); lines
  25-28 are the 4 to rename (note: copper/iron variants use
  `naquadah_copper_alloy_iris.png` / `naquadah_iron_alloy_iris.png` -
  "alloy" appears in the entity-texture/config names but not the item id).
  Durability is via `DataComponentInit.IRIS_DURABILITY` + supplier.
- `common/sgjourney/info/IrisInfo.java` - per-gate iris state held in an
  `ItemStackHandler` (`irisItemHandler`, slot limit 1). Validity is
  **class-based, not id-based**: `isItemValid` (line ~273) returns
  `stack.getItem() instanceof StargateIrisItem`; `hasIris()` (~305) same.
  So a pure id rename needs **no** IrisInfo change.
- `common/block_entities/stargate/IrisStargateEntity.java` - gate BE mixin
  carrying IrisInfo; serializes the single iris stack under NBT keys
  `iris_inventory` / `iris_progress` / `iris_motion` (IrisInfo.Interface).
  The stack's item id is stored verbatim in saved worlds - this is the
  only persisted reference an id rename can break (see section 3).
- Rendering: `client/models/block_entity/IrisModel.java` +
  per-gate renderers call `renderIris(...)` with the texture from the
  installed item (`StargateIrisItem.getIrisTexture(stack)`) - id-agnostic.
- Computer/CC integration: `IrisFunctions.java:19` returns
  `BuiltInRegistries.ITEM.getKey(item).toString()` dynamically - new ids
  flow through automatically, no edit.

### 1c. Recipes - `src/main/resources/data/doomgate/recipe/*iris*.json` (11 files, static JSON)

All shaped `III/ISI/III`, `S = doomgate:stargate_shielding_ring`; only the
`I` ingredient + `neoforge:mod_loaded` condition differ. Post-balance (P2b):

| Recipe file | I ingredient | Condition | Result id |
|---|---|---|---|
| copper_iris.json | minecraft:copper_ingot | - | doomgate:copper_iris |
| iron_iris.json | minecraft:iron_ingot | - | doomgate:iron_iris |
| golden_iris.json | minecraft:gold_ingot | - | doomgate:golden_iris |
| diamond_iris.json | minecraft:diamond | - | doomgate:diamond_iris |
| netherite_iris.json | minecraft:netherite_ingot | - | doomgate:netherite_iris |
| bronze_iris.json | create:zinc_ingot | create | doomgate:bronze_iris |
| steel_iris.json | galosphere:palladium_ingot | galosphere | doomgate:steel_iris |
| **naquadah_iris.json** | **aether:zanite_gemstone** | aether | doomgate:naquadah_iris |
| **naquadah_copper_iris.json** | **create:brass_ingot** | create | doomgate:naquadah_copper_iris |
| **naquadah_iron_iris.json** | **create:andesite_alloy** | create | doomgate:naquadah_iron_iris |
| **trinium_iris.json** | **betterend:thallasium_ingot** | betterend | doomgate:trinium_iris |

Key facts for section 2: the P2b balance pass already substituted the
ingredients - **trinium recipe now uses `betterend:thallasium_ingot`**,
naquadah_iris uses aether zanite, the two alloy variants use Create brass
and andesite alloy. The item names are the only stale part. (Precedent:
bronze_iris/steel_iris kept their names while ingredients were swapped to
zinc/palladium - so material-true renaming is a consistency improvement,
not a new pattern.)

No datagen for recipes: `common/datagen/DataGeneration.java` registers
only `WorldGenProvider` (no RecipeProvider/LangProvider), so renaming is
pure static-JSON edits; nothing regenerates these files.

### 1d. Lang keys - `assets/doomgate/lang/*.json`

`en_us.json` item keys (lines ~473-484): copper/iron/golden/diamond/
netherite/bronze/steel iris already generic ("Copper Iris" etc.); the 4
stale ones are `item.doomgate.naquadah_iris` = "Naquadah Iris",
`item.doomgate.naquadah_copper_iris` = "Naquadah-Copper Iris",
`item.doomgate.naquadah_iron_iris` = "Naquadah-Iron Iris",
`item.doomgate.trinium_iris` = "Trinium Iris". (Phase 1 renamed
Stargate->Doomgate in values; these values were correctly left readable
but still name the stripped materials.)

Per-locale key presence at bd656b8:

| Locale | naquadah_iris | naquadah_copper_iris | naquadah_iron_iris | trinium_iris | notes |
|---|---|---|---|---|---|
| en_us | yes | yes | yes | yes | full set |
| cs_cz | yes | yes | yes | yes | values still say naquadah/trinium (translation debt, see risks) |
| ru_ru | yes | yes | yes | yes | same |
| fr_fr | no | no | no | yes | has orphan `item.doomgate.naquadah_alloy_iris` (no such item ever) |
| ja_jp | no | no | no | yes | same orphan |
| pt_br | no | no | no | yes | same orphan |

Missing locale keys fall back to en_us, so only existing keys need moves:
15 key lines across 6 files.

### 1e. Models / textures / blockstates

- Item models (required rename, filename = item id):
  `assets/doomgate/models/item/{naquadah_iris,naquadah_copper_iris,naquadah_iron_iris,trinium_iris}.json`
  - each is `item/generated` with `layer0: doomgate:item/<same-name>`.
- Item textures: `assets/doomgate/textures/item/<same 4 names>.png`.
- Entity textures (gate-face render): `assets/doomgate/textures/entity/stargate/iris/`
  = `naquadah_iris.png`, `naquadah_copper_alloy_iris.png`,
  `naquadah_iron_alloy_iris.png`, `trinium_iris.png` (+ 7 kept variants).
- No iris blockstates (no iris block). The `*interface_iris.json` block
  models/textures belong to tech-interface blocks (InterfaceMode.IRIS) -
  unrelated, do not touch.

### 1f. Tags and other data refs

- `data/doomgate/tags/item/iris.json` - the membership tag (#doomgate:iris
  lists all 11 ids; lines 11-14 are the 4 to rename). Consumed by
  advancement `technology/obtain_iris.json` (criteria `#doomgate:iris`,
  icon `doomgate:iron_iris` - both unaffected by the rename).
- `data/doomgate/tags/block/iris_resistant.json`,
  `tags/entity_type/no_iris_damage.json`, `damage_type/iris.json` -
  mechanism data, no item-id references. No edit.
- Patchouli `getting_started/iris.json` - icon `doomgate:iron_iris`, body
  "TODO". No edit.
- JEI/EMI: **0 iris-id references.** JEI plugin
  (`common/compatibility/jei/*`) and EMI plugin (`compat/emi/*`) only
  handle crystallizing recipes; `git grep` for iris in those trees = 0
  id hits. No JEI/EMI edit.

### 1g. Code/string reference counts (src/ at bd656b8, `git grep -F`)

| Pattern | Lines | Files |
|---|---|---|
| `naquadah_iris` | 12 | 9 |
| `naquadah_copper_iris` | 7 | 7 |
| `naquadah_iron_iris` | 7 | 7 |
| `trinium_iris` | 15 | 12 |
| **union (any of the 4, lowercase)** | **41** | **18** |
| Uppercase fields NAQUADAH_*_IRIS / TRINIUM_IRIS | 12 | 3 (ItemInit, TabInit, StargateIrisItem) |

Union files (18): `ItemInit.java`, `StargateIrisItem.java`,
`CommonIrisConfig.java`, lang {en_us,cs_cz,ru_ru,fr_fr,ja_jp,pt_br}.json,
models/item {4}.json, recipe {4}.json, `tags/item/iris.json`.
Plus `TabInit.java` (uppercase-only refs) = **19 content-edit files**.
Separately: `naquadah_copper_alloy_iris` / `naquadah_iron_alloy_iris`
(config fields + entity-texture consts) = 5 lines each in
CommonIrisConfig/ItemInit/StargateIrisItem - rename only if doing the
full cleanup (recommended, same files already being edited).
Broad `naquadah`/`trinium` greps hit 3865/416 lines (textures, comments,
other stripped-content residue) - **never** run an unscoped replace;
patterns must be the full item-id strings (section 4).

## 2. Proposed new names - with one correction to the brief

**Collision warning (load-bearing):** the brief's suggested
`doomgate:copper_iris` / `doomgate:iron_iris` targets for the two alloy
variants **already exist** as distinct kept items (vanilla copper tier,
1024 durability, minecraft:copper_ingot recipe; iron tier, 2048,
minecraft:iron_ingot) with their own recipes/models/lang/textures.
Mapping `naquadah_copper_iris -> copper_iris` would collide at registry
time and/or silently merge two tiers. The alloy variants must get fresh
names. Recommended table (material-true to the P2b-substituted recipes,
all verified free at bd656b8 - zero grep hits for each proposed id):

| Old id | New id | New en_us display | Rationale |
|---|---|---|---|
| doomgate:naquadah_iris | **doomgate:zanite_iris** | Zanite Iris | Recipe is `aether:zanite_gemstone` (4096, fireResistant). Alternative if executor prefers an un-materialed base: `doomgate:iris` - verified free as an *item* id (no `register("iris")`, no `item.doomgate.iris` key); it would share its path with the item *tag* `#doomgate:iris` (legal - separate registry - but confusing) and with damage-type `doomgate:iris`. Pick one; zanite_iris is the consistent-with-siblings choice. |
| doomgate:naquadah_copper_iris | **doomgate:brass_iris** | Brass Iris | Recipe is `create:brass_ingot` (8192, fireResistant). NOT copper_iris (taken, see above). |
| doomgate:naquadah_iron_iris | **doomgate:andesite_alloy_iris** | Andesite Alloy Iris | Recipe is `create:andesite_alloy` (8192, fireResistant). NOT iron_iris (taken). Short form `andesite_iris` also free if preferred. |
| doomgate:trinium_iris | **doomgate:thallasium_iris** | Thallasium Iris | Recipe at bd656b8 uses `betterend:thallasium_ingot` (16384) - the balance substitution the brief asked to check. Name fits exactly. |

Field/const renames follow the ids: `ZANITE_IRIS`, `BRASS_IRIS`,
`ANDESITE_ALLOY_IRIS`, `THALLASIUM_IRIS` in ItemInit + StargateIrisItem
texture consts; config fields `zanite_iris_durability`,
`brass_alloy_iris_durability`/`brass_iris_durability`,
`andesite_alloy_iris_durability`, `thallasium_iris_durability`
(executor's pick on brass_alloy vs brass, must match recipe tier naming).

## 3. Rename mechanics - alias needed? No (optional insurance available)

How SJ registers: NeoForge `DeferredRegister` (`createItems`), fields in
`ItemInit`, `ITEMS.register(eventBus)` called from `ItemInit.register(bus)`.
**Alias API verified present** in the pinned NeoForge 21.1.248
(`gradle.properties: neo_version=21.1.248`):
`javap` on `~/.gradle/caches/.../neoforge-21.1.248-universal.jar`:
`public void addAlias(ResourceLocation, ResourceLocation)` on
`DeferredRegister`; sources jar javadoc: "maps from `from` to `to`...
if the first name is not present. Must be called before RegisterEvent."
SJ already uses it - `ItemInit.register()` adds 3 aliases
(transport_rings, ring_panel, ring_remote -> goauld_* equivalents),
so the pattern is in-tree precedent, zero new API risk.

**Verdict: no alias required.** Reasons: (1) this is a fresh fork/modid -
`doomgate:naquadah_iris` has only existed since P2b landed on main; there
are no released builds depending on it (`git tag --list` in doomgate-sj
is empty; bd656b8 is `origin/main` HEAD, pushed but untagged/unreleased,
`mod_version=0.6.57-doomgate1`). (2) Renaming before the first release is
the clean window the fork has been using (Phase 1 already renamed the
sgjourney namespace wholesale). Trade-off to state honestly: anyone who
built a dev jar from pushed main and has a world with one of these 4 items
installed in a gate (persisted in `iris_inventory` NBT) or in inventory
would get an unknown-item loss on that stack; pre-release, accepted.
Optional belt-and-braces (4 lines in `ItemInit.register()`, following the
existing 3): `ITEMS.addAlias(sgjourneyLocation("naquadah_iris"),
sgjourneyLocation("zanite_iris"))` etc. Downside: leaves the old strings
in-tree, which trips the FINAL verifier's naquadah/trinium greps - the
executor should pick **no-alias + clean grep** unless told otherwise.

## 4. Edit list (exact files, safe patterns)

### Content edits - 19 files

Java (4):
1. `common/init/ItemInit.java` - 4 register id strings + 4 field names +
   StargateIrisItem texture-const refs + CommonIrisConfig refs (lines
   182-189 at bd656b8). Largest single edit.
2. `common/init/TabInit.java` - lines 169-172 field refs (only if fields renamed; they should be).
3. `common/items/StargateIrisItem.java` - lines 25-28 texture const names
   (+ paths if entity textures renamed, see below).
4. `common/config/CommonIrisConfig.java` - fields (17-20), define keys
   `server.<x>_iris_durability` (61-75), comments. **Decision point:**
   renaming the config *keys* resets custom durabilities in existing
   serverconfigs to defaults (old keys orphaned). Pre-release: fine, and
   keeps toml free of naquadah/trinium. Keeping keys while renaming
   fields is also compile-safe. Recommend full rename incl. keys.

JSON data/assets (15 files):
5. `data/doomgate/tags/item/iris.json` - 4 id strings (lines 11-14).
6. `data/doomgate/recipe/<4 old files>.json` - `result.id` string (+ file rename below; note: in 1.21 the recipe *id* is its path, so the rename also retires recipe id `doomgate:naquadah_iris` etc. - no advancement references individual iris recipes, obtain_iris uses the tag).
7. `assets/doomgate/models/item/<4>.json` - `layer0` texture string (+ file rename; model filename must match new item id or the item renders missing).
8. Lang (6 files, 15 key lines): en_us/cs_cz/ru_ru move all 4 keys +
   update en_us values (table in section 2); fr_fr/ja_jp/pt_br move the
   trinium key only, and optionally delete the orphan
   `item.doomgate.naquadah_alloy_iris` lines while there. Non-en values
   for cs/ru will still *say* naquadah/trinium in translation until
   retranslated - flag as follow-up, not a blocker (keys are what code resolves).

### File renames (`git mv`) - 8 required + 8 optional

Required (functional):
- `data/doomgate/recipe/naquadah_iris.json` -> `zanite_iris.json`
- `data/doomgate/recipe/naquadah_copper_iris.json` -> `brass_iris.json`
- `data/doomgate/recipe/naquadah_iron_iris.json` -> `andesite_alloy_iris.json`
- `data/doomgate/recipe/trinium_iris.json` -> `thallasium_iris.json`
- same 4 under `assets/doomgate/models/item/`

Optional consistency (recommended - makes the tree grep-clean;
texture paths are compile-checked constants / model strings):
- `assets/doomgate/textures/item/<4 old>.png` -> new names (update model layer0)
- `assets/doomgate/textures/entity/stargate/iris/<old>.png` -> new names
  (`naquadah_copper_alloy_iris.png` -> `brass_iris.png` etc.; update
  StargateIrisItem const paths)

### Safe sed patterns (order matters - longest first, word-boundary)

Apply per-file to the 19 files above only, never tree-wide:

```
naquadah_copper_alloy_iris -> brass_alloy_iris        (config/texture alloy forms first)
naquadah_iron_alloy_iris   -> andesite_alloy_iris
naquadah_copper_iris       -> brass_iris
naquadah_iron_iris         -> andesite_alloy_iris
naquadah_iris              -> zanite_iris
trinium_iris               -> thallasium_iris
NAQUADAH_COPPER_ALLOY_IRIS -> BRASS_ALLOY_IRIS
NAQUADAH_IRON_ALLOY_IRIS   -> ANDESITE_ALLOY_IRIS
NAQUADAH_COPPER_IRIS       -> BRASS_IRIS
NAQUADAH_IRON_IRIS         -> ANDESITE_ALLOY_IRIS
NAQUADAH_IRIS              -> ZANITE_IRIS
TRINIUM_IRIS               -> THALLASIUM_IRIS
```

Use `sed -i -E 's/\bnaquadah_copper_iris\b/brass_iris/g'` style (or perl
`\b...\b`) so `naquadah_iris` never partially rewrites inside longer ids.
Do NOT touch: `IRIS_MODID = "iris"` in StargateJourney.java:98 (that's the
OptiFine/Iris-shaders mod id - unrelated), damage type `doomgate:iris`,
`iris_resistant`/`no_iris_damage` tags, InterfaceMode.IRIS, all other
`naquadah`/`trinium` residue outside these item ids (out of scope).

### Verify checklist for executor

- `git grep -E 'naquadah_iris|naquadah_copper_iris|naquadah_iron_iris|trinium_iris' bd656b8..HEAD -- src/` = 0 (if textures renamed too, also alloy forms = 0; bronze/steel untouched).
- Build (`./gradlew build` or compileJava + runData sanity) green;
  in-game: 4 new items in creative tab with correct models/lang,
  recipes craftable, installing one in a gate renders its texture.
- `#doomgate:iris` tag still lists all 11; obtain_iris advancement still fires.

### Risks

- **Name collision if executor ignores section 2** and targets
  copper_iris/iron_iris: registry clash (duplicate id) - build/runtime
  failure, immediately visible. This is the one real footgun.
- Config-key rename silently resets tuned durabilities (pre-release OK).
- Dev worlds built from pushed bd656b8 lose installed old-id iris stacks
  (section 3) - accepted pre-release; no alias mitigates if FINAL wants it.
- cs/ru lang values still mention naquadah/trinium until retranslated;
  fr/ja/pt lacked 3 of the keys already (fallback) - not a regression.
- Renaming entity textures without updating the 4 StargateIrisItem paths
  (or vice versa) = missing gate-face texture; compile won't catch path
  strings - checklist above covers it.

## 5. Effort / risk verdict + wave placement

- **Effort: S** - 19 content-edit files, 8 required + 8 optional `git mv`,
  ~41 lowercase + ~12 uppercase string replacements, all mechanical and
  grep-verifiable. Executor estimate: under an hour including build +
  grep checks. No logic changes (IrisInfo validity is instanceof-based),
  no datagen, no JEI/EMI, no block/BE changes.
- **Risk: low**, single footgun = the copper_iris/iron_iris collision in
  section 2 (avoided by the recommended table). Everything else is
  string/file renames with a build + grep gate.
- **Placement:** one polish commit on doomgate-sj **after FINAL pushes**
  (post-FINAL-push), suggested subject like
  `[port-2e] Rename kept iris items to substituted materials
  (zanite/brass/andesite_alloy/thallasium)`. Do not start it from
  bd656b8 in parallel with FINAL's churn - rebase/re-anchor on FINAL's
  pushed HEAD first (iris paths are untouched by bd656b8..d68b363, so
  the edit applies cleanly wherever FINAL lands). No alias (section 3)
  unless FINAL-verify explicitly wants old-save compat.
