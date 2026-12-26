# SJ strip map: dimensions / mobs / weapons / armor / ores removal surface

Author: SJ-P0c / Hy4.1 flash. Port-0 analysis for the `doomgate-sj` fork.
SOURCE (read-only): `/workspace/smoke/stargate-lab/StargateJourney` — SJ `0.6.57-alpha` main, MC 1.21.1, NeoForge.
Directive: remove extra Stargate dimensions, mobs, weapons/armor, ores. **Keep** gates, DHDs, dialing/network, travel between remaining dimensions, crafting (rebalanced separately in `docs/SJ-BALANCE.md`).

All paths below are relative to `StargateJourney/src/main/` unless prefixed otherwise.
Counts are measured on the SOURCE tree (`4714` files total: `683` Java, `1556` data, `2470` assets).

## Headline counts

| Area | Count | Key evidence |
|---|---|---|
| Planet dimensions (datapack) | **9** dimension JSONs + **10** dimension_type JSONs | `resources/data/sgjourney/dimension/*.json`, `.../dimension_type/*.json` |
| Vanilla dimension SpaceLocation stubs | **3** (keep) | `resources/data/minecraft/sgjourney/space_location/{overworld,the_nether,the_end}.json` |
| Planet SpaceLocations / AddressRegions | **9** / **10** planet-themed (keep `terra`,`nether`,`end`) | `resources/data/sgjourney/sgjourney/{space_location,address_region}/` |
| Entity types | **7** (2 projectiles + 5 living) | `common/init/EntityInit.java:20,27,36,42,48,53,59` |
| Weapons / armor / tools | **3** weapons + **2** ammo/components + **19** armor + **18** tools | `common/init/ItemInit.java:124-283` |
| Ore blocks + raw/pure blocks | **9** ore + **4** raw/pure | `common/init/BlockInit.java:191-217` |
| Naquadah-family items / blocks | **36** items + **169** naquadah-named blocks (of 258) | `common/init/ItemInit.java:28-74`, `common/init/BlockInit.java:224-683` |
| Recipes total | **568** | `resources/data/sgjourney/recipe/**/*.json` |
| Recipes referencing naquadah/naquadria | **433** (448 by raw text) | tag-aware scan of `"item"`/`"tag"` fields |
| Recipes referencing trinium | **53**; **486** union (82 free of both) | Appendix A |
| Kept-output recipes needing naquadah substitution | **45** (gates, DHDs, crystals, interfaces) | Appendix A.1 |
| Datagen providers | **1** (`WorldGenProvider`; recipes NOT datagen) | `common/datagen/DataGeneration.java:26` |
| Mixins / AT entries | **0** mixins; **25** AT lines (none SJ-content) | `resources/META-INF/accesstransformer.cfg` |

---

## 1. DIMENSIONS

### 1.1 How planet dimensions are registered
- **No Java `DimensionType` or `ResourceKey<Level>` bootstrap for planet dims.** MC 1.21.1 dynamic dimensions come purely from datapack JSONs:
  - `resources/data/sgjourney/dimension/*.json` — **9**: `abydos.json`, `athos.json`, `cavum_tenebrae.json`, `chulak.json`, `destiny.json`, `lantea.json`, `rima.json`, `tollan.json`, `unitas.json`. Example `dimension/abydos.json:1-5` sets `"type": "sgjourney:abydos"`, `"settings": "sgjourney:abydos"`, and a `multi_noise` biome source listing `sgjourney:abydos_*` biomes.
  - `resources/data/sgjourney/dimension_type/*.json` — **10**: the same 9 planet types plus shared `milky_way_planet.json`.
  - `resources/data/sgjourney/worldgen/{noise_settings,density_function}` — **9** + **2** files feeding those chunk generators; `worldgen/biome` — **17** planet biomes (all `abydos_*`, `athos_forest`, `chulak_*`, `cavum_tenebrae_*`, `destiny`, `lantean_deep_ocean`, `rima_*`, `tollan_*`, `unitas_desert`, `milky_way_*`).
  - `resources/data/sgjourney/tags/worldgen/biome/is_{abydos,athos,cavum_tenebrae,chulak,lantea,rima,tollan,unitas,sgjourney}.json` — **9** biome tags.
- Client-side planet hooks in Java (must strip with dims):
  - `client/render/level/SGJourneyDimensionSpecialEffects.java:23-33,105-271` — 9 `ResourceLocation` constants + 9 inner classes + `registerStargateJourneyEffects()` registering them via `RegisterDimensionSpecialEffectsEvent` (`StargateJourney.java:622-625`).
  - `client/render/level/PlanetSkyRenderers.java` (9 sky renderers), `common/config/ClientSkyConfig.java:7-57` (9 `custom_*_sky` toggles).
  - `client/resourcepack/stargate_variant/` and `assets/sgjourney/stellarview/` hold planet sky textures/configs (asset cleanup only, no code coupling).

### 1.2 SpaceLocation / planet registry and dialing resolution
Key classes (actual filenames):
- `common/sgjourney/SpaceLocation.java` — `ResourceKey<Registry<SpaceLocation>> REGISTRY_KEY` (L32), `CODEC` (L53-68), `TEMPLATES` prefix tree (L71), `DIMENSION_SPACE_LOCATIONS` map (L73), `ADDED_TO_ADDRESS_TABLES` (L75).
  - `registerDatapackSpaceLocations(MinecraftServer)` (L522-531) reads the datapack registry; `registerSpaceLocation` (L512-520) derives the dimension via `Conversion.locationToDimension(key.location())` (`common/misc/Conversion.java:20-26`).
  - `fromDimension(server, dimension)` (L334-337) uses `computeIfAbsent` → `createNewSpaceLocation` (L438-447) → `findSpaceLocationTemplate` (L347-366) or `createNewDefaultSpaceLocation` (L427-436) which creates a fresh `AddressRegion` via `Universe.generateNewAddressRegion`.
  - `defaultSpaceLocation` (L301-306): `inStargateNetwork=true`, `parentGravity=0`, `unityCrystalsGrow=true`, `generateInAddressTables=true`, no PointOfOrigin/Symbols/AddressRegion until assigned.
- `common/sgjourney/dhd/universe/UniverseBlockEntityDHD.java:42`, `.../pegasus/PegasusBlockEntityDHD.java:42` — DHD `getDimension()`; `common/block_entities/stargate/AbstractStargateEntity.java:90-100`, `common/sgjourney/stargate/SGJourneyStargate.java:45`, `common/sgjourney/stargate/SpawnerStargate.java:26` — all gates resolve their own `ResourceKey<Level>` generically.
- `common/data/Universe.java`:
  - `generateUniverseInfo()` (L67-80): `registerGalaxies()` → `SpaceLocation.registerDatapackSpaceLocations()` → `PointOfOriginTable.register...` → `registerAddressRegionsFromDataPacks()` → `generateAndRegisterSpaceLocationsAndAddressRegions()` → `loadUniverseInfo()`.
  - `generateAndRegisterSpaceLocationsAndAddressRegions()` (L249-261) iterates **`server.levelKeys()` only**, calling `SpaceLocation.createNewSpaceLocation` for any dimension lacking a SpaceLocation. Removed dimension JSONs therefore never appear in `server.levelKeys()` and need no fallback handling.
  - `generateNewAddressRegion(dimension, galaxies)` (L301-333) seeds from world seed + dimension hash, picks a galaxy from `galaxiesWithGeneratedRegions`, hashes a 6-symbol galactic + 7-symbol extragalactic address via `Galaxy.getOrGenerateSymbolPrefix`.
  - `getAddressRegionKeyFromDimension` / `getAddressRegionFromDimension` (L451-470), `getPointOfOrigin` / `getSymbols` (L619-643) all go through `SpaceLocation.fromDimension`.
- `common/sgjourney/AddressRegion.java:312`, `common/sgjourney/Address.java:834-867,968,1004`, `common/sgjourney/AddressTable.java:45-111` — address JSON codecs; **`AddressTable.java:95` explicitly guards `level.getServer().getLevel(dim) != null`**, so stale dimension references in cartouche address tables are skipped without crashing.
- `common/sgjourney/Dialing.java`:
  - L83: `SpaceLocation.fromDimension(server, dialingStargate.getDimension()).isInStargateNetwork()` gate.
  - L105-153: 7-chevron (`Universe.getSameGalaxyAddressRegion`) / 8-chevron (`getAddressRegionFromExtragalacticAddress`) → `getStargate()` iterates `dialedRegion.getSpaceLocations()`, checks `server.levelKeys().contains(levelKey)` (L141), calls `StargateNetwork.findStargatesInLevel`, returns `NO_DIMENSIONS` if zero (L148-149).
  - L164: target `isInStargateNetwork()` check; L186-189: 9-chevron direct `StargateNetwork.getStargate(address)`.
- `common/data/StargateNetwork.java`:
  - L146-159 `preloadStargates()` iterates `server.levelKeys()` and each `spaceLocation.preLoadStargateStructures()`; L202-217 `addStargate()` registers by dimension + address region; L626-632 establishing-power check.
- `common/init/StargateJourney.java` L157-168 registers 9 datapack registries (`Symbols`, `Galaxy`, `PointOfOrigin`, `AddressRegion`, `SpaceLocation`, `AddressTable`, `SymbolTable`, `PointOfOriginTable`, `StargateVariant`); `common/init/GalaxyInit.java` registers 5 `GalaxyType`s (planet-agnostic).

### 1.3 Vanilla-dimension fallback (already present — NO Java surgery required)
`resources/data/minecraft/sgjourney/space_location/` already contains **3** stubs:
- `overworld.json:2-10` → `point_of_origin: sgjourney:terra`, `symbols: sgjourney:terra`, `point_of_origin_table: sgjourney:overworld`, `address_region: sgjourney:terra`, `preload_stargate_structures: [sgjourney:buried_stargate, sgjourney:terra_stargate]`.
- `the_nether.json:2-4` → `sgjourney:wither`, `sgjourney:nether`, `address_region: sgjourney:nether`.
- `the_end.json:2-4` → `sgjourney:pontem`, `sgjourney:end`, `address_region: sgjourney:end`.

Matched datapack entries: `resources/data/sgjourney/sgjourney/address_region/{terra,nether,end}.json`, `symbols/{terra,nether,end,universal,galaxy_*}.json`, `point_of_origin/{terra,wither,pontem,universal,...}.json`, `point_of_origin_table/overworld.json`. Default fallbacks are `sgjourney:universal` for both symbols and PoO (`common/sgjourney/Symbols.java:39-42`, `PointOfOrigin.java:42-45`).

**Minimal network design:** keep those 3 vanilla stubs + `terra`/`nether`/`end` address regions + `universal` defaults; keep `server.generate_random_solar_systems=true` (`CommonStargateNetworkConfig.java:21-23`, default `true`) so any *other* surviving/modded dimension auto-receives an AddressRegion on boot. Delete the 9 planet dimension JSONs, 10 planet dimension_type JSONs, 9 planet SpaceLocations, 10 planet AddressRegions (`abydos, athos, cavum_tenebrae, chulak, lantea, othala, proxima_centauri, rima, tollan, unitas`) and prune stale `address_table/*.json` dimension entries (e.g. `cartouche_abydos.json:7` and `cartouche_chulak.json:9` hardcode `ad_astra:glacio`; `cartouche_abydos_canon.json`, `cartouche_buried_gate.json`, `cartouche_chulak.json`, `cartouche_overworld.json`, `destiny.json`, `lantea.json` hardcode removed planet dims). **No changes to `StargateNetwork.java`, `Universe.java`, `Dialing.java`, or `SpaceLocation.java` are needed** for dialing/travel between Overworld/Nether/End (or any added dimension).

### 1.4 Config toggles
**There is NO config toggle to disable planets/dimensions.** `common/config/StargateJourneyConfig.java` and `common/config/*` contain no planet/dimension enable flag. Closest existing knobs:
- `CommonStargateNetworkConfig.java:21-23` `server.generate_random_solar_systems` (default `true`) — auto AddressRegion generation for dimensions without datapack SpaceLocations.
- `CommonStargateNetworkConfig.java:17-19` `server.randomize_addresses` (default `false`).
- `ClientSkyConfig.java:7-57` — 9 `client.custom_*_sky` toggles (delete with planet effects).
- `CommonGenerationConfig.java:22-60` — only stargate-structure generation bounds/toggles, not dimensions.

---

## 2. MOBS

### 2.1 Registrations and classes
`common/init/EntityInit.java:17-68` — `DeferredRegister<EntityType<?>> ENTITIES`, **7** entries:
- Projectiles: `jaffa_plasma` (L20-25, `PlasmaProjectile`), `trinium_arrow` (L27-32, `TriniumArrow`).
- Creatures: `mastadge` (L36-40), `abydos_lizard` (L42-46), `goauld` (L48-51), `human` (L53-57), `jaffa` (L59-63).
- `common/entities/` — **13** Java files: `AbydosLizard`, `Anthropoid`, `FactionMember`, `Goauld`, `Human`, `Jaffa`, `Mastadge`, `PlasmaProjectile`, `TriniumArrow`, `ai/JaffaAi`, `goals/{EvacuateHostGoal,NearestHostGoal,NearestThreatGoal,StaffWeaponAttackGoal}`.
- Attribute registration: `common/events/ModEvents.java:40-50` (5 `event.put(...)`).
- Client renderers: `StargateJourney.java:436-445` (2 projectile + 5 living renderers in `client/render/entity/`).
- Capabilities attached to `EntityInit.HUMAN` + `EntityType.PLAYER` + `EntityType.VILLAGER`: `StargateJourney.java:369-378` (`AncientGene` on all three, `GoauldHost` on all three, `JaffaPouch` on HUMAN+PLAYER); ticked in `common/events/ForgeEvents.java:243-249,473-486`; `GoauldHost.java:123` spawns `EntityInit.GOAULD`; `JaffaBurgers.java:63` and `GoauldFaction.java:64` return `EntityInit.JAFFA`; `GoauldItem.java:95,132` spawns `EntityInit.GOAULD`; `Anthropoid.java:168` and `StaffWeaponItem.java:74` fire `EntityInit.JAFFA_PLASMA`; `TriniumArrow.java:28` uses `EntityInit.TRINIUM_ARROW`. All must be severed together.

### 2.2 Spawner / worldgen placement, drops, gate coupling
- **No biome spawn placements / spawn biome modifiers for SJ mobs.** `resources/data/sgjourney/worldgen/biome/*.json` `"spawners"` list only vanilla mobs.
- Spawns come from **structure NBT / template pools**:
  - `resources/data/sgjourney/tags/entity_type/` — **9** tags, none reference SJ mob IDs.
  - `resources/data/sgjourney/worldgen/structure_set/{jaffa_house,goauld_temple}.json` (2), `worldgen/template_pool/jaffa_house.json` (1) + `worldgen/template_pool/goauld_temple/**` (13) embed `sgjourney:jaffa`/`sgjourney:goauld` in process_list/spawners.
  - Structure types in `common/init/StructureInit.java:46-56`: `GOAULD_TEMPLE` (L46), `CITY` (L49), `JAFFA_HOUSE` (L55) + classes `common/structures/{GoauldTemple,City,JaffaHouse}.java`.
  - Biome tags `resources/data/sgjourney/tags/worldgen/biome/has_structure/{jaffa_house_biomes,goauld_temple/*.json,city/abydos_city_biomes.json,destiny_biomes.json}`.
- **Drops/loot:** only **1** entity loot table `resources/data/sgjourney/loot_table/entities/goauld.json` (drops `goauld_carcass`, or `cooked_goauld` on fire); `loot_table/chests/jaffa_house.json` embeds `sgjourney:jaffa` spawn; `advancement/technology/obtain_transport_rings.json` references `sgjourney:goauld`.
- **Gate-network coupling: none.** `EntityInit` is never referenced by `StargateNetwork`, `Universe`, `SpaceLocation`, `Dialing`, or `StargateConnection`. `EntityType` tags (`kawoosh_immune.json`, `wormhole_ignores.json`, etc.) contain no SJ mob IDs. Removing mobs cannot break dialing.

---

## 3. WEAPONS / ARMOR

### 3.1 Registrations
`common/init/ItemInit.java`:
- **Weapons / ammo / components (5)**: `JAFFA_STAFF_HEAD` (L124), `MATOK` (L127-128, `StaffWeaponItem`), `TRINIUM_ARROW` (L231-232, `TriniumArrowItem`), `NAQUADAH_SWORD` (L209-210), `TRINIUM_SWORD` (L220-221). Custom classes `common/items/StaffWeaponItem.java`, `TriniumArrowItem.java`; `common/items/properties/WeaponStatePropertyFunction.java` (registered `StargateJourney.java:429`), `StargateJourney.java:209,214` (MATOK item/fluid capabilities).
- **Armor (19)** `ItemInit.java:234-283`:
  - `ArmorMaterialInit.java:25-68` defines **5** `ArmorMaterial`s: `NAQUADAH` (L25, repair `ItemInit.NAQUADAH`), `TRINIUM` (L34, `TRINIUM_INGOT`), `JAFFA` (L43, `NAQUADAH_IRON_ALLOY`), `SYSTEM_LORD` (L52, `NAQUADAH_IRON_ALLOY`), `PERSONAL_SHIELD` (L61, empty ingredient).
  - 4 naquadah (L235-242), 4 trinium (L244-251), 4 jaffa (L253-260), `JACKAL_HELMET` + `FALCON_HELMET` (L262-265, custom `common/items/armor/{JackalArmorItem,FalconArmorItem}.java` + `client/render/{Jackal,Falcon}ArmorRenderProperties`, `StargateJourney.java:521-535`), 4 system_lord (L267-274), 1 `PERSONAL_SHIELD_EMITTER` (L282-283, `common/items/armor/PersonalShieldItem.java`, `ForgeEvents.java:301,320,303,324`, `StargateJourney.java:217`).
- **Tools (18)**: 8 `GraverItem` (L191-207; **6 vanilla tiers `wooden/stone/iron/golden/diamond/netherite` are gate/cartouche-engraving tools → KEEP**; 2 naquadah/trinium gravers L204-207 → remove), 5 naquadah tools (L211-218), 5 trinium tools (L222-229), `ToolMaterialInit.java:15-16` (`NAQUADAH`, `TRINIUM`).
- **Mob-adjacent items** to delete with mobs: `GOAULD` spawn egg (L333-334, `GoauldItem.java`), `GOAULD_CARCASS` (L335), `COOKED_GOAULD` (L337), `GOAULD_FOSSIL` (L339), `GOAULD_BURGER` (L97, `FoodInit`), `JAFFA_CAKE` (L99), `KARA_KESH` (L121), `SYRINGE` (L146), `VIAL` (L116) where used for naquadah fluid, `JAFFA_STAFF_HEAD` (L124).
- **Irises tied to removed metals**: `ItemInit.java:316-323` (`NAQUADAH_IRIS`, `NAQUADAH_COPPER_IRIS`, `NAQUADAH_IRON_IRIS`, `TRINIUM_IRIS`), config `CommonIrisConfig.java` and `StargateIrisItem` enum entries — delete or rebalance per `SJ-BALANCE.md §3.4`. Vanilla-metal irises (copper/iron/gold/diamond/netherite/bronze/steel) stay.

### 3.2 Recipes and gate/energy coupling
- `resources/data/sgjourney/recipe/` has 20 naquadah/trinium tool+armor recipes + 9 non-naq removed mob/armor recipes (`cooked_goauld*`, `bone_meal_from_goauld_fossil`, `system_lord_*`, `kara_kesh`), plus `jaffa_staff_head`, `matok`, `temp_kara_kesh`, `trinium_arrow`, `syringe`, `vial` — see Appendix A and `SJ-BALANCE.md §4`.
- **Load-bearing power coupling (not weapons, but naquadah tech)**: `ClassicDHDBlock.java:235-236` and `ClassicDHDEntity.java:83` hardcode `ItemInit.NAQUADAH_GENERATOR_CORE` + `ItemInit.NAQUADAH_FUEL_ROD` in the Classic DHD's energy item slot; `StargateJourney.java:203-217,253-275,298-299` register item/block energy capabilities for `NAQUADAH_POWER_CELL`, `NAQUADAH_GENERATOR_MARK_I/II`, `NAQUADAH_WIRE`, cables, battery, liquidizers. Deleting those items without repointing the Classic DHD slot is a **compile + runtime break**.
- `SGJourneyJEIPlugin.java` and `LiquidizingRecipeCategory.java` reference `BlockInit.NAQUADAH_LIQUIDIZER`/`HEAVY_NAQUADAH_LIQUIDIZER` and `sgjourney:naquadah_liquidizing`/`..._heavy_liquidizing` (`RecipeTypeInit.java:23-24,33-34`).

---

## 4. ORES / MATERIALS

### 4.1 Ore blocks and variants
`common/init/BlockInit.java`:
- **9 ore blocks** (L191-208): `naquadria_ore`, `nether_naquadria_ore`, `deepslate_naquadria_ore` (`NaquadriaOreBlock`, drops raw naquadria + XP 8.0F); `naquadah_ore`, `nether_naquadah_ore`, `deepslate_naquadah_ore` (`NaquadahOreBlock`, mutates to naquadria on explosion, XP 4.0F); `trinium_ore`, `nether_trinium_ore`, `deepslate_trinium_ore`.
- **4 raw/pure blocks** (L210-217): `raw_naquadria_block`, `raw_naquadah_block`, `pure_naquadah_block` (explosive), `raw_trinium_block`.
- **36 naquadah-family items** in `ItemInit.java:28-74` (raw_naquadah, naquadah_ingot/nugget, naquadah_copper_* and naquadah_iron_* mixture/alloy/nugget, refined_naquadah, pure_naquadah, naquadah, raw_naquadria, raw_trinium, trinium_ingot/nugget, rods, generator/fusion cores, etc.). **No "ionized naquadah" exists in 0.6.57-alpha** — only `refined_naquadah` (L46) and `pure_naquadah` (L49).
- **169 naquadah-named blocks** of 258 total (L224-683): 15 plain/cut/polished/smooth/chiseled naquadah building blocks, ~120 weathering/waxed naquadah-copper variants, 17 naquadah-iron, 15 trinium, 4 cables (`naquadah_wire`, `small/medium/large_naquadah_cable`), 3 generators (`naquadah_reactor`, `naquadah_generator_mark_i/ii`, L626-634), 2 liquidizers (L658-661), `large_naquadah_battery` (L671), liquid blocks `liquid_naquadah`/`heavy_liquid_naquadah` (L219-222), plus 4 `BucketItem`s (`ItemInit.java:111-114`, `FluidInit.java:18-25`, `FluidTypeInit.java`).
- **Block-entity / menu / capability coupling**: `BlockEntityInit.java:78-83,101-104,114-124` (11 naquadah BEs), `MenuInit.java:66,75,78,84`, `StargateJourney.java:203-217,253-275,298-299`, `common/blocks/SGJourneyWeatheringBlock.java` (**120** refs to naquadah-copper block constants — weathering state machine), `TabInit.java:39,278` (creative tab icons are `ItemInit.NAQUADAH` and `BlockInit.NAQUADAH_BLOCK` → compile break if deleted without repointing).

### 4.2 Ore worldgen features and placement
- `common/init/FeatureInit.java:30-31` registers `ORE_SPIRE_FEATURE` (`sgjourney:ore_spire`, `SpireFeature`) + `CRYSTAL_PATCH_FEATURE`; **bootstrap L55-59** registers `stone_naquadah_spire` and `blackstone_naquadah_spire` configured features using `BlockInit.NAQUADAH_ORE`.
- `common/init/PlacedFeatureInit.java:24-35` **bootstrap** registers the 2 matching placed features via `oreSpirePlacement` (L61-64).
- `common/world/WorldGenProvider.java:16-25` extends `DatapackBuiltinEntriesProvider` with `RegistrySetBuilder` adding ONLY `CONFIGURED_FEATURE ← FeatureInit::bootstrap` and `PLACED_FEATURE ← PlacedFeatureInit::bootstrap`. `common/datagen/DataGeneration.java:26` is its sole provider; `build.gradle:113-116,151` writes to `src/generated/resources` (currently absent, not gitignored).
- **Static JSON duplicates of the datagen output** (must delete alongside bootstrap edits): `resources/data/sgjourney/worldgen/configured_feature/{stone,blackstone}_naquadah_spire.json` + `worldgen/placed_feature/{stone,blackstone}_naquadah_spire.json`.
- Remaining ore worldgen JSONs: `worldgen/configured_feature/` **11** files (6 naquadah, 1 trinium, 4 other), `worldgen/placed_feature/` **15** files (6 naquadah incl. `abydos_naquadah_spire`, 1 trinium, 8 other), `worldgen/biome/` **17** planet biomes (only biomes with ore features: `abydos_desert`, `abydos_spires`, `rima_cracks` for naquadah; `tollan_*` for trinium).
- `common/world/biomemod/{BiomeModifiers,OreBiomeModifier}.java` registers codec `sgjourney:ores`, **but zero data files use `"type": "sgjourney:ores"`**. Ore injection into vanilla dimensions does not exist: deleting the 9 planet dims stops all natural naquadah/trinium ore generation.
- Ore loot tables: `resources/data/sgjourney/loot_table/blocks/*{naquadah,naquadria,trinium}*.json` (**182** of 224 loot tables reference removed-family terms); item/block tags `data/sgjourney/tags/{item,block}/*{naquadah,trinium,naquadria,ores}*.json` (**29** item + **7** block tag files).

### 4.3 Generators and gate power (load-bearing)
- `CommonNaquadahGeneratorConfig.java:7-82`: `naquadah_rod_max_fuel`, reactor + Mark I/II reaction time / FE per tick / capacity / transfer. `CommonStargateConfig.java:184-249`: `enable_energy_bypass`, `min_stable_wormhole_energy` (10,000), `system_wide`/`interstellar`/`intergalactic` energy costs + draws + bypass draws, `stargate_energy_capacity` (1e12).
- **Energy is REQUIRED by default**: `StargateJourneyConfig.java:128-130` `server.disable_energy_requirements` = `false`; `StargateNetwork.java:41,626-632` checks `dialingStargate.canExtract(connectionType.getEstablishingPowerCost())` before connecting (returns `NOT_ENOUGH_POWER`), `StargateConnection.java:53,552-565` drains power every tick (`RAN_OUT_OF_POWER`), `AbstractStargateEntity.java:124,1289` unstable wormhole when low power, `AbstractDHDEntity.java:66,737-758` DHD button energy, `TransporterNetwork.java:35,432-440`.
- Stargate energy storage is exposed as standard NeoForge FE capability (`StargateJourney.java:225-275`), so **any** FE source can power a gate; SJ's own sources are naquadah generators, ZPM/FusionCore, power cells, and naquadah cables. If the naquadah generator/cable chain is removed, either (a) flip `disable_energy_requirements` default to `true` in `StargateJourneyConfig.java:128-130`, or (b) keep a substituted FE generator/cable (balance phase). Without one of these, **no gate can dial**.

### 4.4 Every recipe referencing naquadah-family items
**568 total recipe JSONs; 486 reference naquadah/naquadria/trinium items or tags (433 naquadah-family, 53 trinium; 448 by raw text match); 153 distinct item/tag IDs.**
- **45** of those 486 produce **kept** content and **need ingredient substitution** in the balance phase (listed in Appendix A.1); 441 produce removed content (Appendix A.2).
- Of the 82 recipes with no naquadah/trinium refs, 41 are unrelated kept recipes (concrete, sandstone cartouche/symbol, 6 vanilla gravers, etc.) and ~41 produce removed mob/weapon/armor content without naquadah inputs (`cooked_goauld*`, `system_lord_*`, `bone_meal_from_goauld_fossil`, `kara_kesh`, ...).
- This matches the disposition split in `docs/SJ-BALANCE.md §4` (`455` non-gate removed + `72` gate/gate-adjacent kept+remapped + `41` unrelated kept).

---

## 5. CROSS-CUTTING REMOVAL RISKS

| Surface | Evidence / count | Risk & action |
|---|---|---|
| **Datagen** | `DataGeneration.java:26`, `WorldGenProvider.java:18-20`, `FeatureInit.java:55-59`, `PlacedFeatureInit.java:27-35` | **CRITICAL for worldgen only:** must strip `bootstrap()` methods (and `ORE_SPIRE_FEATURE` if unused) AND delete 4 committed static JSONs; running `runData` alone will not delete static files in `src/main/resources`. **Recipes, loot, advancements, dimensions, tags are NOT datagen-driven** — edit JSON directly. |
| **Advancements** | `data/sgjourney/advancement/` **60** files; **38** reference removed dims/naquadah/trinium/mob weapons | Delete 9 `adventure/visit_{abydos,athos,cavum_tenebrae,chulak,destiny,lantea,rima,tollan,unitas}.json`, 12 `recipes/naquadah/*`, 2 `recipes/temp/{kara_kesh,matok}.json`, and technology achievements for removed items (`mine_*_naquadah`, `obtain_*naquadah*`, `obtain_matok`, `obtain_naquadah_generator`, etc.). Update `parent` chains (`visit_pegasus` parent of `visit_lantea`/`visit_athos` must be repointed or kept). Missing referenced items in criteria only hide the advancement (no crash), but dangling parents do log errors. |
| **Lang** | `assets/sgjourney/lang/*.json` (6 locales; `en_us.json` 1228 keys, **402** candidate removed-content keys) | **Orphaned keys are harmless** (no loader validation). Prune optional for cleanliness; keep UI/network feedback keys. |
| **Commands** | `common/init/CommandInit.java:61-235` | All commands are generic (`DimensionArgument`, `EntityArgument`, address args); **no hardcoded planet/mob/item IDs** → safe, no edits. |
| **CC:Tweaked** | `common/compatibility/cctweaked/**` (28 files), registered `StargateJourney.java:309-310` | Peripherals expose only `Stargate`/`DHD`/`Transporter`/`Interface`/`Transceiver` methods; **no removed item or dimension references** → safe. |
| **JEI** | `common/compatibility/jei/{SGJourneyJEIPlugin,CrystallizingRecipeCategory,LiquidizingRecipeCategory,SGJourneyItemSubtypeInterpreter}.java` | Keep `CrystallizingRecipeCategory` (crystals). Delete `LiquidizingRecipeCategory` + its registrations (`SGJourneyJEIPlugin.java:55-61,101-103`) and `RecipeTypeInit.java:23-24,33-34` if liquidizers/fluids removed. |
| **Patchouli** | `assets/sgjourney/patchouli_books/stargate_journey/en_us/` (**42** files), `data/sgjourney/patchouli_books/stargate_journey/book.json` | Delete `categories/planets.json`, 6 `entries/planets/*.json`, `entries/getting_started/naquadah.json`, `entries/technology/naquadah_generator_mark_{i,ii}.json` (**10** files); remove category/entry cross-links from `book.json` and other entries. |
| **Mixins / AT** | **0** mixin JSONs; `META-INF/accesstransformer.cfg` 25 lines (all vanilla client/structure/server fields) | No removal impact. |
| **Villager / capabilities** | `common/init/VillagerInit.java`, `ForgeEvents.java:243-249,301-326,473-486`, `StargateJourney.java:369-378` | `JaffaPouch`/`GoauldHost`/`PersonalShieldItem` capabilities and event hooks must be removed with mobs/armor (attached to PLAYER/VILLAGER). |
| **Structure data** | `data/sgjourney/worldgen/{structure,structure_set,template_pool}` (**37/10/70** files) | Remove `jaffa_house`, `goauld_temple`, `city`, `destiny`, `stargate_outpost` structure sets/pools; prune planet-specific entries from `stargate_pedestal.json`, `cartouche.json`, `stargate_temple.json`; **keep** `buried_stargate`, `end_stargate_pedestal`, generic pedestals, `terra_stargate`, `stargate_temple_nether`, generic cartouches so gate structures still generate. |
| **Address registries** | `data/sgjourney/sgjourney/{address_table,point_of_origin_table,symbols,point_of_origin,galaxy}` (**8/10/22/60/7** files) | Prune planet-specific addresses/PoOs/symbol sets; keep `sgjourney:milky_way`/`pegasus`/`andromeda` galaxies (needed for address regions), `sgjourney:universal`, `terra`/`nether`/`end` symbols and PoOs, `point_of_origin_table/overworld.json`. |

---

## 6. ORDERED STRIP PLAN (with compile-break risks and verification)

All steps assume a fresh branch of `doomgate-sj` and `./gradlew` available (Java 21 toolchain, `build.gradle:70`; unit tests `src/test/java/.../SpaceLocationTest.java`, `TrinaryTest.java`; gametest runs `client`/`server`/`gameTestServer`, `build.gradle:76-107`).

1. **Prune planet dimensions & client sky (data-first, zero Java compile risk).**
   Delete `data/sgjourney/dimension/*.json` (9), `dimension_type/*.json` (10), `worldgen/{noise_settings,density_function,biome}/*` (9+2+17), `tags/worldgen/biome/is_*.json` (9), `sgjourney/space_location/*.json` (9), planet `sgjourney/address_region/*.json` (10), planet-specific `address_table` entries, `sgjourney/symbols/*` planet sets, planet `point_of_origin*` entries, planet structure sets/pools/biome tags, 9 `adventure/visit_*.json`, 10 Patchouli planet/naquadah files.
   Keep `data/minecraft/sgjourney/space_location/*.json` (3) + `terra/nether/end` address regions + `universal` symbols/PoO + `galaxy/*.json`.
   *Verify:* `./gradlew compileJava` (unchanged) + `./gradlew runServer` boot to `Done` with `Space Locations registered`, `Address Regions generated`, no `Could not assign ...` errors; run `/sgjourney stargateNetwork address minecraft:overworld`, `... minecraft:the_nether`, `... minecraft:the_end`, and place two gates + DHD to dial Overworld↔Nether/End.

2. **Strip Java dimension-effects and config (compile risk: `ClientSkyConfig`, `PlanetSkyRenderers`).**
   Delete 9 registrations in `SGJourneyDimensionSpecialEffects.java:23-33,105-271`, `client/render/level/PlanetSkyRenderers.java`, `ClientSkyConfig.java` (remove `ClientSkyConfig.init` call from `StargateJourneyConfig.java:106-108`), planet sky textures.
   *Verify:* `./gradlew compileJava compileTestJava` + `./gradlew runClient` boot (no `RegisterDimensionSpecialEffectsEvent` missing class).

3. **Remove mobs (compile risk: ~15 Java references).**
   Strip `EntityInit.java` (7 entries), `common/entities/*` (13), `ModEvents.java:40-50`, `StargateJourney.java:369-378` capability registrations + `:436-445` renderers, `ForgeEvents.java:243-249,473-486`, `common/capabilities/{GoauldHost,JaffaPouch}.java`, `common/sgjourney/factions/*` (or repoint to VANILLA/PLAYER), `GoauldItem`/`KaraKeshItem`, `StructureInit.java:46-56` (`GOAULD_TEMPLE`,`CITY`,`JAFFA_HOUSE`) + their structure classes, entity loot `entities/goauld.json`, mob-related recipes/advancements.
   *Verify:* `./gradlew compileJava compileTestJava` (zero `EntityInit.*` unresolved symbols) + server boot with pre-existing world containing no removed entities; `/sgjourney gene add ancient @s` still works.

4. **Remove weapons/armor/tools (compile risk: `ArmorMaterialInit`, `ToolMaterialInit`, `TabInit`, `StargateJourney`, `ForgeEvents`).**
   Strip `ItemInit.java` weapon/armor/naquadah/trinium items (KEEP 6 vanilla `GraverItem`s), `ArmorMaterialInit.java`, `ToolMaterialInit.java`, `common/items/{StaffWeaponItem,TriniumArrowItem}.java`, `common/items/armor/*`, `client/render/{Jackal,Falcon}ArmorRenderProperties.java`, `StargateJourney.java:209,214,217,429,521-535`, `ForgeEvents.java:301-326`, `TagInit` tool/armor tag entries, armor/weapon recipes + `recipe/temp/*` + `recipes/temp/*` advancements.
   *Verify:* `./gradlew compileJava compileTestJava`; check `TabInit.java` has no `ItemInit.<removed>` references; client boot (no missing armor model/texture errors).

5. **Datagen + ore/naquadah worldgen strip (CRITICAL: bootstrap providers AND static JSONs).**
   Edit `FeatureInit.java:50-59` (remove `STONE_NAQUADAH_SPIRE_KEY`, `BLACKSTONE_NAQUADAH_SPIRE_KEY` and their `bootstrap` registrations; optionally `ORE_SPIRE_FEATURE`/`SpireFeature`), `PlacedFeatureInit.java:24-35` (remove both placed keys + registrations). Delete the 4 committed static JSONs `data/sgjourney/worldgen/{configured_feature,placed_feature}/{stone,blackstone}_naquadah_spire.json`, plus remaining naquadah/trinium configured+placed feature JSONs, `BlockInit.java:191-217` (9 ores + 4 raw/pure), `loot_table/blocks/*naquad*/...` + `data/sgjourney/tags/{item,block}/*naquad*`/`*trinium*`. Run `./gradlew runData` and confirm `src/generated/resources` contains **no** `sgjourney:configured_feature`/`placed_feature` JSONs (nothing generated).
   *Verify:* `./gradlew compileJava` + `runData` diff empty + fresh-world chunk generation has zero `sgjourney:*_ore` blocks.

6. **Naquadah tech, fluids, power & tab icons (highest compile/runtime risk).**
   Either (a) **power-free mode**: change `StargateJourneyConfig.java:128-130` `disable_energy_requirements` default to `true`, or (b) **substituted FE mode**: keep generator/cable blocks with rebalanced fuel (balance phase). Then remove `BlockInit.java` naquadah blocks/generators/liquidizers/cables/fluids (L219-683), `BlockEntityInit.java:78-83,101-104,114-124`, `ItemInit.java:28-74,111-114,138-139,276-280,316-323`, `FluidInit`, `FluidTypeInit`, `MenuInit.java:66,75,78,84`, `StargateJourney.java:203-217,253-275,298-299,427-435,540-618`, `SGJourneyWeatheringBlock.java` (120 refs — either delete weathering naquadah-copper family or refactor), `TabInit.java:39,278` (repoint creative-tab icons to a kept gate/crystal item BEFORE deleting `ItemInit.NAQUADAH`/`BlockInit.NAQUADAH_BLOCK`), `ClassicDHDBlock.java:235-236` and `ClassicDHDEntity.java:83` (repoint or empty the Classic DHD energy slot), `RecipeTypeInit.java` liquidizing types, JEI liquidizing category, `CommonNaquadahGeneratorConfig.java` + `StargateJourneyConfig.java:61-63`.
   *Verify:* `./gradlew compileJava compileTestJava build` (catches every `ItemInit.*`/`BlockInit.*` reference — expect ~32 Java files), `runData`, `runServer` boot, then **functional dial test**: two gates + DHD in Overworld and Nether; verify dialing succeeds and connection stays open past kawoosh (if using power-free mode, confirm `REQUIRE_ENERGY=false` is effective since `StargateNetwork.java:41`, `StargateConnection.java:53`, `AbstractStargateEntity.java:124` read config statically at class init).

7. **Recipe, tag, advancement & lang cleanup (hand-authored JSON only, no datagen).**
   Delete the 441 removed-output recipes + ~41 non-naq removed mob/weapon recipes; substitute ingredients in the **45 kept-output recipes** (Appendix A.1) per `docs/SJ-BALANCE.md §2-3`; prune 38 removed-content advancements (fix `parent` links), 29 item + 7 block tags, 182 removed loot tables, optional lang pruning (~402 `en_us.json` keys — harmless orphans otherwise).
   *Verify:* datapack load with zero `"Couldn't parse recipe"` / `"Unknown item"` warnings; craft one `crystal_base`, one gate ring/chevron/base block, one `classic_dhd`, and dial.

### Load-bearing couplings to flag to the fork builder
1. **Gate power is mandatory by default** (`StargateJourneyConfig.java:128-130`; `StargateNetwork.java:626-632`; `StargateConnection.java:552-565`). Removing naquadah generators/cables without flipping `disable_energy_requirements` or substituting an FE source makes every gate undialable.
2. **Classic DHD energy slot** (`ClassicDHDBlock.java:235-236`, `ClassicDHDEntity.java:83`) hardcodes `NAQUADAH_GENERATOR_CORE`/`NAQUADAH_FUEL_ROD`.
3. **Creative tab icons** (`TabInit.java:39,278`) hardcode `ItemInit.NAQUADAH`/`BlockInit.NAQUADAH_BLOCK`.
4. **45 kept crafting recipes** (Appendix A.1) depend on naquadah-family ingredients; deleting the materials without substitution breaks gate/DHD/crystal crafting.
5. **Datagen is worldgen-only** — `FeatureInit.bootstrap`/`PlacedFeatureInit.bootstrap` + 4 static JSONs must be stripped together; recipes are static JSON.

---

## Appendix A — Naquadah/trinium-family recipe inventory (486 files)

Counts: 433 naquadah-family + 53 trinium = **486** unique recipe files referencing **153** distinct `item`/`tag` IDs.
`sgjourney:naquadah_ingot` tag x23, `sgjourney:naquadah` item x18, `naquadah_copper_block` x18, `exposed_naquadah_copper_block` x17, `naquadah_block` x17, `naquadah_iron_block` x17, `trinium_block` x17, `oxidized_naquadah_copper_block` x17, `weathered_naquadah_copper_block` x17, `waxed_*_naquadah_copper_block` x16 each, `sgjourney:naquadah_iron_alloy` tag x15, `cut_naquadah_copper_block` x14, `sgjourney:trinium_ingot` tag x12, `sgjourney:refined_naquadah` tag x11, `sgjourney:raw_naquadah` x10 are the most frequent refs.

### A.1 Kept-output recipes requiring ingredient substitution (45)
- `recipe/advanced_crystal_adapter.json` → `sgjourney:advanced_crystal_adapter`
- `recipe/advanced_crystal_base.json` → `sgjourney:advanced_crystal_base`
- `recipe/advanced_crystal_interface.json` → `sgjourney:advanced_crystal_interface`
- `recipe/advanced_crystallizer.json` → `sgjourney:advanced_crystallizer`
- `recipe/ancient_gene_detector.json` → `sgjourney:ancient_gene_detector`
- `recipe/ancient_transport_ring.json` → `sgjourney:ancient_transport_ring`
- `recipe/ancient_transport_rings.json` → `sgjourney:ancient_transport_rings`
- `recipe/andromeda_dhd.json` → `sgjourney:andromeda_dhd`
- `recipe/call_forwarding_device.json` → `sgjourney:call_forwarding_device`
- `recipe/classic_dhd.json` → `sgjourney:classic_dhd`
- `recipe/classic_stargate_base_block.json` → `sgjourney:classic_stargate_base_block`
- `recipe/classic_stargate_chevron_block.json` → `sgjourney:classic_stargate_chevron_block`
- `recipe/classic_stargate_ring_block.json` → `sgjourney:classic_stargate_ring_block`
- `recipe/crystal_adapter.json` → `sgjourney:crystal_adapter`
- `recipe/crystal_base.json` → `sgjourney:crystal_base`
- `recipe/crystal_interface.json` → `sgjourney:crystal_interface`
- `recipe/crystallizer.json` → `sgjourney:crystallizer`
- `recipe/crystallizing/andromeda_upgrade_crystal.json` → `sgjourney:stargate_upgrade_crystal`
- `recipe/crystallizing/classic_milky_way_variant_crystal.json` → `sgjourney:stargate_variant_crystal`
- `recipe/crystallizing/milky_way_movie_variant_crystal.json` → `sgjourney:stargate_variant_crystal`
- `recipe/crystallizing/milky_way_promo_variant_crystal.json` → `sgjourney:stargate_variant_crystal`
- `recipe/crystallizing/milky_way_sg-1_variant_crystal.json` → `sgjourney:stargate_variant_crystal`
- `recipe/crystallizing/milky_way_upgrade_crystal.json` → `sgjourney:stargate_upgrade_crystal`
- `recipe/crystallizing/pegasus_atlantis_variant_crystal.json` → `sgjourney:stargate_variant_crystal`
- `recipe/crystallizing/pegasus_upgrade_crystal.json` → `sgjourney:stargate_upgrade_crystal`
- `recipe/crystallizing/universe_upgrade_crystal.json` → `sgjourney:stargate_upgrade_crystal`
- `recipe/matter_projector.json` → `sgjourney:matter_projector`
- `recipe/milky_way_dhd.json` → `sgjourney:milky_way_dhd`
- `recipe/naquadah_heavy_liquidizing/heavy_liquid_naquadah_from_pure_naquadah.json` → `?`
- `recipe/naquadah_liquidizing/liquid_naquadah_from_raw_naquadah.json` → `?`
- `recipe/pda.json` → `sgjourney:pda`
- `recipe/pegasus_dhd.json` → `sgjourney:pegasus_dhd`
- `recipe/plasma_converter.json` → `sgjourney:plasma_converter`
- `recipe/pocket_crystal_computer.json` → `sgjourney:pocket_crystal_computer`
- `recipe/reaction_chamber.json` → `sgjourney:reaction_chamber`
- `recipe/stargate_shielding_ring.json` → `sgjourney:stargate_shielding_ring`
- `recipe/syringe.json` → `sgjourney:syringe`
- `recipe/temp_kara_kesh.json` → `sgjourney:kara_kesh`
- `recipe/universe_dhd.json` → `sgjourney:universe_dhd`
- `recipe/universe_stargate_bearing.json` → `sgjourney:universe_stargate_bearing`
- `recipe/vial.json` → `sgjourney:vial`
- `recipe/zpm_holder.json` → `sgjourney:zpm_holder`
- `recipe/zpm_hub.json` → `sgjourney:zpm_hub`
- `recipe/zpm_plug.json` → `sgjourney:zpm_plug`
- `recipe/zpm_port.json` → `sgjourney:zpm_port`

### A.2 Removed-output recipes referencing naquadah/trinium (441)
- `recipe/building/naquadah/chiseled_naquadah_block.json` → `sgjourney:chiseled_naquadah_block`
- `recipe/building/naquadah/chiseled_naquadah_block_from_stonecutting.json` → `sgjourney:chiseled_naquadah_block`
- `recipe/building/naquadah/cut_naquadah_block.json` → `sgjourney:cut_naquadah_block`
- `recipe/building/naquadah/cut_naquadah_block_from_stonecutting.json` → `sgjourney:cut_naquadah_block`
- `recipe/building/naquadah/cut_naquadah_slab.json` → `sgjourney:cut_naquadah_slab`
- `recipe/building/naquadah/cut_naquadah_slab_from_stonecutting.json` → `sgjourney:cut_naquadah_slab`
- `recipe/building/naquadah/cut_naquadah_stairs.json` → `sgjourney:cut_naquadah_stairs`
- `recipe/building/naquadah/cut_naquadah_stairs_from_stonecutting.json` → `sgjourney:cut_naquadah_stairs`
- `recipe/building/naquadah/naquadah_block.json` → `sgjourney:naquadah_block`
- `recipe/building/naquadah/naquadah_pillar.json` → `sgjourney:naquadah_pillar`
- `recipe/building/naquadah/naquadah_pillar_from_stonecutting.json` → `sgjourney:naquadah_pillar`
- `recipe/building/naquadah/naquadah_slab.json` → `sgjourney:naquadah_slab`
- `recipe/building/naquadah/naquadah_slab_from_stonecutting.json` → `sgjourney:naquadah_slab`
- `recipe/building/naquadah/naquadah_stairs.json` → `sgjourney:naquadah_stairs`
- `recipe/building/naquadah/naquadah_stairs_from_stonecutting.json` → `sgjourney:naquadah_stairs`
- `recipe/building/naquadah/polished_naquadah_block.json` → `sgjourney:polished_naquadah_block`
- `recipe/building/naquadah/polished_naquadah_block_from_stonecutting.json` → `sgjourney:polished_naquadah_block`
- `recipe/building/naquadah/polished_naquadah_slab.json` → `sgjourney:polished_naquadah_slab`
- `recipe/building/naquadah/polished_naquadah_slab_from_stonecutting.json` → `sgjourney:polished_naquadah_slab`
- `recipe/building/naquadah/polished_naquadah_stairs.json` → `sgjourney:polished_naquadah_stairs`
- `recipe/building/naquadah/polished_naquadah_stairs_from_stonecutting.json` → `sgjourney:polished_naquadah_stairs`
- `recipe/building/naquadah/smooth_naquadah_block.json` → `sgjourney:smooth_naquadah_block`
- `recipe/building/naquadah/smooth_naquadah_block_from_stonecutting.json` → `sgjourney:smooth_naquadah_block`
- `recipe/building/naquadah/smooth_naquadah_slab.json` → `sgjourney:smooth_naquadah_slab`
- `recipe/building/naquadah/smooth_naquadah_slab_from_stonecutting.json` → `sgjourney:smooth_naquadah_slab`
- `recipe/building/naquadah/smooth_naquadah_stairs.json` → `sgjourney:smooth_naquadah_stairs`
- `recipe/building/naquadah/smooth_naquadah_stairs_from_stonecutting.json` → `sgjourney:smooth_naquadah_stairs`
- `recipe/building/naquadah_copper/chiseled_naquadah_copper_block.json` → `sgjourney:chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/cut_naquadah_copper_block.json` → `sgjourney:cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/cut_naquadah_copper_slab.json` → `sgjourney:cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/cut_naquadah_copper_stairs.json` → `sgjourney:cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_chiseled_naquadah_copper_block.json` → `sgjourney:exposed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:exposed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_block.json` → `sgjourney:exposed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:exposed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_slab.json` → `sgjourney:exposed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:exposed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_stairs.json` → `sgjourney:exposed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:exposed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_pillar.json` → `sgjourney:exposed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:exposed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_slab.json` → `sgjourney:exposed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:exposed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_stairs.json` → `sgjourney:exposed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:exposed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_block.json` → `sgjourney:exposed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:exposed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_slab.json` → `sgjourney:exposed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:exposed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_stairs.json` → `sgjourney:exposed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:exposed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_block.json` → `sgjourney:exposed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:exposed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_slab.json` → `sgjourney:exposed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:exposed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_stairs.json` → `sgjourney:exposed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/exposed_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:exposed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/naquadah_copper_block.json` → `sgjourney:naquadah_copper_block`
- `recipe/building/naquadah_copper/naquadah_copper_pillar.json` → `sgjourney:naquadah_copper_pillar`
- `recipe/building/naquadah_copper/naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:naquadah_copper_pillar`
- `recipe/building/naquadah_copper/naquadah_copper_slab.json` → `sgjourney:naquadah_copper_slab`
- `recipe/building/naquadah_copper/naquadah_copper_slab_from_stonecutting.json` → `sgjourney:naquadah_copper_slab`
- `recipe/building/naquadah_copper/naquadah_copper_stairs.json` → `sgjourney:naquadah_copper_stairs`
- `recipe/building/naquadah_copper/naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_chiseled_naquadah_copper_block.json` → `sgjourney:oxidized_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:oxidized_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_block.json` → `sgjourney:oxidized_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:oxidized_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_slab.json` → `sgjourney:oxidized_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:oxidized_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_stairs.json` → `sgjourney:oxidized_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:oxidized_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_pillar.json` → `sgjourney:oxidized_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:oxidized_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_slab.json` → `sgjourney:oxidized_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:oxidized_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_stairs.json` → `sgjourney:oxidized_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:oxidized_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_block.json` → `sgjourney:oxidized_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:oxidized_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_slab.json` → `sgjourney:oxidized_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:oxidized_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_stairs.json` → `sgjourney:oxidized_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:oxidized_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_block.json` → `sgjourney:oxidized_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:oxidized_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_slab.json` → `sgjourney:oxidized_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:oxidized_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_stairs.json` → `sgjourney:oxidized_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/oxidized_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:oxidized_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/polished_naquadah_copper_block.json` → `sgjourney:polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/polished_naquadah_copper_slab.json` → `sgjourney:polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/polished_naquadah_copper_stairs.json` → `sgjourney:polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_block.json` → `sgjourney:smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_slab.json` → `sgjourney:smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_stairs.json` → `sgjourney:smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_chiseled_naquadah_copper_block.json` → `sgjourney:waxed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_chiseled_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_block.json` → `sgjourney:waxed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_slab.json` → `sgjourney:waxed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_stairs.json` → `sgjourney:waxed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_chiseled_naquadah_copper_block.json` → `sgjourney:waxed_exposed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_chiseled_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_exposed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_exposed_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_block.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_slab.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_stairs.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_exposed_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_exposed_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_pillar.json` → `sgjourney:waxed_exposed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_pillar_from_honeycomb.json` → `sgjourney:waxed_exposed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:waxed_exposed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_slab.json` → `sgjourney:waxed_exposed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_exposed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_exposed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_stairs.json` → `sgjourney:waxed_exposed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_exposed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_exposed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_block.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_slab.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_stairs.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_exposed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_block.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_slab.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_stairs.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_exposed_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_exposed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_pillar.json` → `sgjourney:waxed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_pillar_from_honeycomb.json` → `sgjourney:waxed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:waxed_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_slab.json` → `sgjourney:waxed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_stairs.json` → `sgjourney:waxed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_chiseled_naquadah_copper_block.json` → `sgjourney:waxed_oxidized_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_chiseled_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_oxidized_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_oxidized_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_block.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_slab.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_stairs.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_oxidized_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_oxidized_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_pillar.json` → `sgjourney:waxed_oxidized_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_pillar_from_honeycomb.json` → `sgjourney:waxed_oxidized_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:waxed_oxidized_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_slab.json` → `sgjourney:waxed_oxidized_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_oxidized_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_oxidized_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_stairs.json` → `sgjourney:waxed_oxidized_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_oxidized_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_oxidized_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_block.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_slab.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_stairs.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_oxidized_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_block.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_slab.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_stairs.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_oxidized_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_oxidized_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_block.json` → `sgjourney:waxed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_slab.json` → `sgjourney:waxed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_stairs.json` → `sgjourney:waxed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_block.json` → `sgjourney:waxed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_slab.json` → `sgjourney:waxed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_stairs.json` → `sgjourney:waxed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_chiseled_naquadah_copper_block.json` → `sgjourney:waxed_weathered_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_chiseled_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_weathered_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_weathered_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_block.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_slab.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_stairs.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_weathered_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_weathered_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_pillar.json` → `sgjourney:waxed_weathered_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_pillar_from_honeycomb.json` → `sgjourney:waxed_weathered_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:waxed_weathered_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_slab.json` → `sgjourney:waxed_weathered_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_weathered_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_weathered_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_stairs.json` → `sgjourney:waxed_weathered_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_weathered_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_weathered_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_block.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_slab.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_stairs.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_weathered_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_block.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_block_from_honeycomb.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_slab.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_slab_from_honeycomb.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_stairs.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_stairs_from_honeycomb.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/waxed_weathered_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:waxed_weathered_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_chiseled_naquadah_copper_block.json` → `sgjourney:weathered_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_chiseled_naquadah_copper_block_from_stonecutting.json` → `sgjourney:weathered_chiseled_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_block.json` → `sgjourney:weathered_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_block_from_stonecutting.json` → `sgjourney:weathered_cut_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_slab.json` → `sgjourney:weathered_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:weathered_cut_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_stairs.json` → `sgjourney:weathered_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_cut_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:weathered_cut_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_pillar.json` → `sgjourney:weathered_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_pillar_from_stonecutting.json` → `sgjourney:weathered_naquadah_copper_pillar`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_slab.json` → `sgjourney:weathered_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:weathered_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_stairs.json` → `sgjourney:weathered_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:weathered_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_block.json` → `sgjourney:weathered_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_block_from_stonecutting.json` → `sgjourney:weathered_polished_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_slab.json` → `sgjourney:weathered_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:weathered_polished_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_stairs.json` → `sgjourney:weathered_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_polished_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:weathered_polished_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_block.json` → `sgjourney:weathered_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_block_from_stonecutting.json` → `sgjourney:weathered_smooth_naquadah_copper_block`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_slab.json` → `sgjourney:weathered_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_slab_from_stonecutting.json` → `sgjourney:weathered_smooth_naquadah_copper_slab`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_stairs.json` → `sgjourney:weathered_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_copper/weathered_smooth_naquadah_copper_stairs_from_stonecutting.json` → `sgjourney:weathered_smooth_naquadah_copper_stairs`
- `recipe/building/naquadah_iron/chiseled_naquadah_iron_block.json` → `sgjourney:chiseled_naquadah_iron_block`
- `recipe/building/naquadah_iron/chiseled_naquadah_iron_block_from_stonecutting.json` → `sgjourney:chiseled_naquadah_iron_block`
- `recipe/building/naquadah_iron/cut_naquadah_iron_block.json` → `sgjourney:cut_naquadah_iron_block`
- `recipe/building/naquadah_iron/cut_naquadah_iron_block_from_stonecutting.json` → `sgjourney:cut_naquadah_iron_block`
- `recipe/building/naquadah_iron/cut_naquadah_iron_slab.json` → `sgjourney:cut_naquadah_iron_slab`
- `recipe/building/naquadah_iron/cut_naquadah_iron_slab_from_stonecutting.json` → `sgjourney:cut_naquadah_iron_slab`
- `recipe/building/naquadah_iron/cut_naquadah_iron_stairs.json` → `sgjourney:cut_naquadah_iron_stairs`
- `recipe/building/naquadah_iron/cut_naquadah_iron_stairs_from_stonecutting.json` → `sgjourney:cut_naquadah_iron_stairs`
- `recipe/building/naquadah_iron/naquadah_iron_block.json` → `sgjourney:naquadah_iron_block`
- `recipe/building/naquadah_iron/naquadah_iron_pillar.json` → `sgjourney:naquadah_iron_pillar`
- `recipe/building/naquadah_iron/naquadah_iron_pillar_from_stonecutting.json` → `sgjourney:naquadah_iron_pillar`
- `recipe/building/naquadah_iron/naquadah_iron_slab.json` → `sgjourney:naquadah_iron_slab`
- `recipe/building/naquadah_iron/naquadah_iron_slab_from_stonecutting.json` → `sgjourney:naquadah_iron_slab`
- `recipe/building/naquadah_iron/naquadah_iron_stairs.json` → `sgjourney:naquadah_iron_stairs`
- `recipe/building/naquadah_iron/naquadah_iron_stairs_from_stonecutting.json` → `sgjourney:naquadah_iron_stairs`
- `recipe/building/naquadah_iron/polished_naquadah_iron_block.json` → `sgjourney:polished_naquadah_iron_block`
- `recipe/building/naquadah_iron/polished_naquadah_iron_block_from_stonecutting.json` → `sgjourney:polished_naquadah_iron_block`
- `recipe/building/naquadah_iron/polished_naquadah_iron_slab.json` → `sgjourney:polished_naquadah_iron_slab`
- `recipe/building/naquadah_iron/polished_naquadah_iron_slab_from_stonecutting.json` → `sgjourney:polished_naquadah_iron_slab`
- `recipe/building/naquadah_iron/polished_naquadah_iron_stairs.json` → `sgjourney:polished_naquadah_iron_stairs`
- `recipe/building/naquadah_iron/polished_naquadah_iron_stairs_from_stonecutting.json` → `sgjourney:polished_naquadah_iron_stairs`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_block.json` → `sgjourney:smooth_naquadah_iron_block`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_block_from_stonecutting.json` → `sgjourney:smooth_naquadah_iron_block`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_slab.json` → `sgjourney:smooth_naquadah_iron_slab`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_slab_from_stonecutting.json` → `sgjourney:smooth_naquadah_iron_slab`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_stairs.json` → `sgjourney:smooth_naquadah_iron_stairs`
- `recipe/building/naquadah_iron/smooth_naquadah_iron_stairs_from_stonecutting.json` → `sgjourney:smooth_naquadah_iron_stairs`
- `recipe/building/trinium/chiseled_trinium_block.json` → `sgjourney:chiseled_trinium_block`
- `recipe/building/trinium/chiseled_trinium_block_from_stonecutting.json` → `sgjourney:chiseled_trinium_block`
- `recipe/building/trinium/cut_trinium_block.json` → `sgjourney:cut_trinium_block`
- `recipe/building/trinium/cut_trinium_block_from_stonecutting.json` → `sgjourney:cut_trinium_block`
- `recipe/building/trinium/cut_trinium_slab.json` → `sgjourney:cut_trinium_slab`
- `recipe/building/trinium/cut_trinium_slab_from_stonecutting.json` → `sgjourney:cut_trinium_slab`
- `recipe/building/trinium/cut_trinium_stairs.json` → `sgjourney:cut_trinium_stairs`
- `recipe/building/trinium/cut_trinium_stairs_from_stonecutting.json` → `sgjourney:cut_trinium_stairs`
- `recipe/building/trinium/polished_trinium_block.json` → `sgjourney:polished_trinium_block`
- `recipe/building/trinium/polished_trinium_block_from_stonecutting.json` → `sgjourney:polished_trinium_block`
- `recipe/building/trinium/polished_trinium_slab.json` → `sgjourney:polished_trinium_slab`
- `recipe/building/trinium/polished_trinium_slab_from_stonecutting.json` → `sgjourney:polished_trinium_slab`
- `recipe/building/trinium/polished_trinium_stairs.json` → `sgjourney:polished_trinium_stairs`
- `recipe/building/trinium/polished_trinium_stairs_from_stonecutting.json` → `sgjourney:polished_trinium_stairs`
- `recipe/building/trinium/smooth_trinium_block.json` → `sgjourney:smooth_trinium_block`
- `recipe/building/trinium/smooth_trinium_block_from_stonecutting.json` → `sgjourney:smooth_trinium_block`
- `recipe/building/trinium/smooth_trinium_slab.json` → `sgjourney:smooth_trinium_slab`
- `recipe/building/trinium/smooth_trinium_slab_from_stonecutting.json` → `sgjourney:smooth_trinium_slab`
- `recipe/building/trinium/smooth_trinium_stairs.json` → `sgjourney:smooth_trinium_stairs`
- `recipe/building/trinium/smooth_trinium_stairs_from_stonecutting.json` → `sgjourney:smooth_trinium_stairs`
- `recipe/building/trinium/trinium_block.json` → `sgjourney:trinium_block`
- `recipe/building/trinium/trinium_pillar.json` → `sgjourney:trinium_pillar`
- `recipe/building/trinium/trinium_pillar_from_stonecutting.json` → `sgjourney:trinium_pillar`
- `recipe/building/trinium/trinium_slab.json` → `sgjourney:trinium_slab`
- `recipe/building/trinium/trinium_slab_from_stonecutting.json` → `sgjourney:trinium_slab`
- `recipe/building/trinium/trinium_stairs.json` → `sgjourney:trinium_stairs`
- `recipe/building/trinium/trinium_stairs_from_stonecutting.json` → `sgjourney:trinium_stairs`
- `recipe/exposed_naquadah_copper_lamp.json` → `sgjourney:exposed_naquadah_copper_lamp`
- `recipe/goauld_transport_ring.json` → `sgjourney:goauld_transport_ring`
- `recipe/goauld_transport_rings.json` → `sgjourney:goauld_transport_rings`
- `recipe/heavy_naquadah_liquidizer.json` → `sgjourney:heavy_naquadah_liquidizer`
- `recipe/jaffa_staff_head.json` → `sgjourney:jaffa_staff_head`
- `recipe/large_naquadah_cable.json` → `sgjourney:large_naquadah_cable`
- `recipe/matok.json` → `sgjourney:matok`
- `recipe/medium_naquadah_cable.json` → `sgjourney:medium_naquadah_cable`
- `recipe/naquadah_axe.json` → `sgjourney:naquadah_axe`
- `recipe/naquadah_boots.json` → `sgjourney:naquadah_boots`
- `recipe/naquadah_chestplate.json` → `sgjourney:naquadah_chestplate`
- `recipe/naquadah_copper_alloy_from_blasting.json` → `sgjourney:naquadah_copper_alloy`
- `recipe/naquadah_copper_alloy_from_naquadah_copper_block.json` → `sgjourney:naquadah_copper_alloy`
- `recipe/naquadah_copper_alloy_from_nuggets.json` → `sgjourney:naquadah_copper_alloy`
- `recipe/naquadah_copper_alloy_from_smelting.json` → `sgjourney:naquadah_copper_alloy`
- `recipe/naquadah_copper_iris.json` → `sgjourney:naquadah_copper_iris`
- `recipe/naquadah_copper_lamp.json` → `sgjourney:naquadah_copper_lamp`
- `recipe/naquadah_copper_mixture.json` → `sgjourney:naquadah_copper_mixture`
- `recipe/naquadah_copper_nugget.json` → `sgjourney:naquadah_copper_nugget`
- `recipe/naquadah_copper_rod.json` → `sgjourney:naquadah_copper_rod`
- `recipe/naquadah_from_blasting.json` → `sgjourney:naquadah`
- `recipe/naquadah_fuel_rod.json` → `sgjourney:naquadah_fuel_rod`
- `recipe/naquadah_fuel_rod_refill.json` → `sgjourney:naquadah_fuel_rod`
- `recipe/naquadah_generator_core.json` → `sgjourney:naquadah_generator_core`
- `recipe/naquadah_generator_mark_i.json` → `sgjourney:naquadah_generator_mark_i`
- `recipe/naquadah_generator_mark_ii.json` → `sgjourney:naquadah_generator_mark_ii`
- `recipe/naquadah_graver.json` → `sgjourney:naquadah_graver`
- `recipe/naquadah_helmet.json` → `sgjourney:naquadah_helmet`
- `recipe/naquadah_hoe.json` → `sgjourney:naquadah_hoe`
- `recipe/naquadah_ingot_from_blasting.json` → `sgjourney:naquadah_ingot`
- `recipe/naquadah_ingot_from_naquadah_block.json` → `sgjourney:naquadah_ingot`
- `recipe/naquadah_ingot_from_nuggets.json` → `sgjourney:naquadah_ingot`
- `recipe/naquadah_ingot_from_smelting.json` → `sgjourney:naquadah_ingot`
- `recipe/naquadah_iris.json` → `sgjourney:naquadah_iris`
- `recipe/naquadah_iron_alloy_from_blasting.json` → `sgjourney:naquadah_iron_alloy`
- `recipe/naquadah_iron_alloy_from_naquadah_iron_block.json` → `sgjourney:naquadah_iron_alloy`
- `recipe/naquadah_iron_alloy_from_nuggets.json` → `sgjourney:naquadah_iron_alloy`
- `recipe/naquadah_iron_alloy_from_smelting.json` → `sgjourney:naquadah_iron_alloy`
- `recipe/naquadah_iron_iris.json` → `sgjourney:naquadah_iron_iris`
- `recipe/naquadah_iron_mixture.json` → `sgjourney:naquadah_iron_mixture`
- `recipe/naquadah_iron_nugget.json` → `sgjourney:naquadah_iron_nugget`
- `recipe/naquadah_iron_rod.json` → `sgjourney:naquadah_iron_rod`
- `recipe/naquadah_leggings.json` → `sgjourney:naquadah_leggings`
- `recipe/naquadah_liquidizer.json` → `sgjourney:naquadah_liquidizer`
- `recipe/naquadah_nugget.json` → `sgjourney:naquadah_nugget`
- `recipe/naquadah_pickaxe.json` → `sgjourney:naquadah_pickaxe`
- `recipe/naquadah_power_cell.json` → `sgjourney:naquadah_power_cell`
- `recipe/naquadah_rod.json` → `sgjourney:naquadah_rod`
- `recipe/naquadah_shovel.json` → `sgjourney:naquadah_shovel`
- `recipe/naquadah_sword.json` → `sgjourney:naquadah_sword`
- `recipe/naquadah_wire.json` → `sgjourney:naquadah_wire`
- `recipe/oxidized_naquadah_copper_lamp.json` → `sgjourney:oxidized_naquadah_copper_lamp`
- `recipe/pure_naquadah_block.json` → `sgjourney:pure_naquadah_block`
- `recipe/pure_naquadah_from_pure_naquadah_block.json` → `sgjourney:pure_naquadah`
- `recipe/raw_naquadah_block.json` → `sgjourney:raw_naquadah_block`
- `recipe/raw_naquadah_from_raw_naquadah_block.json` → `sgjourney:raw_naquadah`
- `recipe/raw_naquadria_block.json` → `sgjourney:raw_naquadria_block`
- `recipe/raw_naquadria_from_raw_naquadria_block.json` → `sgjourney:raw_naquadria`
- `recipe/raw_trinium_block.json` → `sgjourney:raw_trinium_block`
- `recipe/raw_trinium_from_raw_trinium_block.json` → `sgjourney:raw_trinium`
- `recipe/refined_naquadah_from_blasting.json` → `sgjourney:refined_naquadah`
- `recipe/small_naquadah_cable.json` → `sgjourney:small_naquadah_cable`
- `recipe/trinium_arrow.json` → `sgjourney:trinium_arrow`
- `recipe/trinium_axe.json` → `sgjourney:trinium_axe`
- `recipe/trinium_boots.json` → `sgjourney:trinium_boots`
- `recipe/trinium_chestplate.json` → `sgjourney:trinium_chestplate`
- `recipe/trinium_graver.json` → `sgjourney:trinium_graver`
- `recipe/trinium_helmet.json` → `sgjourney:trinium_helmet`
- `recipe/trinium_hoe.json` → `sgjourney:trinium_hoe`
- `recipe/trinium_ingot_from_blasting_deepslate_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_blasting_nether_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_blasting_raw_trinium.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_blasting_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_nuggets.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_smelting_deepslate_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_smelting_nether_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_smelting_raw_trinium.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_smelting_trinium_ore.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_ingot_from_trinium_block.json` → `sgjourney:trinium_ingot`
- `recipe/trinium_iris.json` → `sgjourney:trinium_iris`
- `recipe/trinium_leggings.json` → `sgjourney:trinium_leggings`
- `recipe/trinium_nugget.json` → `sgjourney:trinium_nugget`
- `recipe/trinium_pickaxe.json` → `sgjourney:trinium_pickaxe`
- `recipe/trinium_rod.json` → `sgjourney:trinium_rod`
- `recipe/trinium_shovel.json` → `sgjourney:trinium_shovel`
- `recipe/trinium_sword.json` → `sgjourney:trinium_sword`
- `recipe/waxed_exposed_naquadah_copper_lamp.json` → `sgjourney:waxed_exposed_naquadah_copper_lamp`
- `recipe/waxed_exposed_naquadah_copper_lamp_from_honeycomb.json` → `sgjourney:waxed_exposed_naquadah_copper_lamp`
- `recipe/waxed_naquadah_copper_lamp.json` → `sgjourney:waxed_naquadah_copper_lamp`
- `recipe/waxed_naquadah_copper_lamp_from_honeycomb.json` → `sgjourney:waxed_naquadah_copper_lamp`
- `recipe/waxed_oxidized_naquadah_copper_lamp.json` → `sgjourney:waxed_oxidized_naquadah_copper_lamp`
- `recipe/waxed_oxidized_naquadah_copper_lamp_from_honeycomb.json` → `sgjourney:waxed_oxidized_naquadah_copper_lamp`
- `recipe/waxed_weathered_naquadah_copper_lamp.json` → `sgjourney:waxed_weathered_naquadah_copper_lamp`
- `recipe/waxed_weathered_naquadah_copper_lamp_from_honeycomb.json` → `sgjourney:waxed_weathered_naquadah_copper_lamp`
- `recipe/weathered_naquadah_copper_lamp.json` → `sgjourney:weathered_naquadah_copper_lamp`
