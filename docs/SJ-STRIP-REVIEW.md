# SJ strip-map review: "no network surgery" claim cross-checked

Reviewer: Muse (muse-ember), port-0 cross-check of `docs/SJ-STRIP-MAP.md` (Hy).
SOURCE (read-only): `/workspace/smoke/stargate-lab/StargateJourney` (SJ 0.6.57-alpha, MC 1.21.1).
Method: read the cited Java/JSON in source; re-ran all counts. No builds run (review only).

## Verdict summary

| Claim in SJ-STRIP-MAP | Verdict |
|---|---|
| Delete planet dimension JSONs; no Java surgery in `Universe/SpaceLocation/Dialing/StargateNetwork` needed for Overworld/Nether/End dialing | **CONFIRMED** (fresh worlds; see §1 boot-path caveat) |
| `generate_random_solar_systems=true` is what auto-creates regions for other dimensions | **REFUTED as mechanism** — default path ignores the config (§1.2). Keeping `true` is harmless and still recommended. |
| Keep 3 vanilla stubs + `terra/nether/end` regions + `universal` defaults | **CONFIRMED, and load-bearing** — dependency list is longer than the map states (§2) |
| SJ addresses are per-planet (first symbol encodes planet) | **REFUTED premise** — addresses are per-AddressRegion (7/8ch) and per-gate random (9ch); no planet prefix exists (§3) |
| FE gate: flip `disable_energy_requirements` **or** substitute FE source; Classic DHD naquadah slots are a break risk | **CONFIRMED in map; NOT covered in SJ-BALANCE.md** — cross-doc gap, worst strip risk (§4) |
| Datagen: strip `bootstrap()` **and** static JSONs | **CONFIRMED** (§5.1) |
| Entity strip step order handles renderers | **INCOMPLETE** — renderer/model/`Layers` classes not listed; must go in same pass (§5.2) |
| Tab icons are a runtime-crash risk if not repointed | **REFINED** — compile break first; map's step 6 is too late (§5.3) |
| 433 naquadah recipes / 486 union / 82 free; 45 kept needing substitution | **PARTLY REFUTED** — 433 is item/tag-field-only; 15 crystallizing fluid recipes omitted from both lists. True kept-needing-substitution ≈ 58 (§6) |
| 7 entity types; 9 dimension / 10 dimension_type JSONs | **CONFIRMED** (§6) |

---

## 1. Network claim: Universe iteration + SpaceLocation fallback

### 1.1 What `Universe.java:249-261` actually does — CONFIRMED

```java
private void generateAndRegisterSpaceLocationsAndAddressRegions()
{
    for(ResourceKey<Level> dimension : server.levelKeys())
    {
        SpaceLocation spaceLocation = SpaceLocation.fromDimensionNullable(dimension);
        if(spaceLocation == null) // No Space Location registered for this Dimension yet
            SpaceLocation.addSpaceLocation(dimension, SpaceLocation.createNewSpaceLocation(server, dimension));
        else if(spaceLocation.getTemplateInfo() != null)
            throw new RuntimeException("Space Location Template " + dimension.location() + " can't have the same name as an existing Dimension!");
    }
    StargateJourney.LOGGER.info("Address Regions generated");
}
```

It iterates **live** `server.levelKeys()` only. Deleted planet dimension JSONs never appear there, need no fallback, and cannot be assigned a region. Per missing dimension it registers exactly one `SpaceLocation` (via `createNewSpaceLocation`) — it does **not** re-register datapack stubs (those arrive earlier via `registerDatapackSpaceLocations`, `Universe.java:71` → `SpaceLocation.java:522-531`, which maps registry id → dimension with `Conversion.locationToDimension`, `SpaceLocation.java:512-520`).

**Boot-path caveat the map omits:** `generateUniverseInfo()` runs only on stellar update (`StargateNetwork.java:111-138`), i.e. first boot / version mismatch. On ordinary restarts `ForgeEvents.java:126-132` takes the `updateNetwork()==true` branch: datapack space locations + `loadUniverseInfo()` (assign from **saved** `Universe` SavedData). For fresh fork worlds this is irrelevant (first boot generates). For an upgraded existing world, saved regions for deleted dims persist but degrade gracefully — `Dialing.java:141` requires `server.levelKeys().contains(levelKey)` and `getStargatesInRegion` is empty, yielding `NO_DIMENSIONS`/`NO_STARGATES` feedback, no crash. Map's claim holds for the fork's fresh worlds.

### 1.2 Fallback at `SpaceLocation.java:334-337` — CONFIRMED, but config claim REFUTED

```java
public static SpaceLocation fromDimension(MinecraftServer server, ResourceKey<Level> dimension)
{
    return DIMENSION_SPACE_LOCATIONS.computeIfAbsent(dimension,
        dimensionKey -> prepareSpaceLocation(dimensionKey, createNewSpaceLocation(server, dimensionKey)));
}
```

`createNewSpaceLocation` (`SpaceLocation.java:438-447`) → template lookup (`findSpaceLocationTemplate`, longest-prefix) or `createNewDefaultSpaceLocation` (`SpaceLocation.java:427-436`):

```java
spaceLocation.setAddressRegion(universe.generateNewAddressRegion(dimension, Universe.get(server).getGalaxiesWithGeneratedRegions()));
```

This path **unconditionally** generates a region; `generate_random_solar_systems` is never consulted. The config (`CommonStargateNetworkConfig.java:21-23`, default `true`, wrapper `Universe.java:106-109`) is only consulted in `createFromTemplate` (`SpaceLocation.java:408`): `templateInfo.generateAddressRegion && universe.generateRandomAddressRegions()`. The only template in SJ data is `data/rftools/sgjourney/space_location/rftoolsdim.json` (`generate_address_region: false`, no region key) — such dims intentionally get **no** region. Amendment: strike "keep `=true` so other dims auto-receive regions" as the mechanism; the true mechanism is the unconditional default path. Keeping `true` remains harmless (and needed if any template dim survives).

### 1.3 Auto-region determinism / collisions

`Universe.generateNewAddressRegion` (`Universe.java:301-333`): seed = `Objects.hash(worldSeed, dimension.hashCode())`; galaxy picked from `galaxiesWithGeneratedRegions` — in SJ data only `milky_way` has `"can_generate_address_regions": true`, so the pick is deterministic. Extragalactic address seed = `generateRandomAddressSeed(dimensionName)` (`Universe.java:377-382` = hash of `(random_addresses_from_seed ? worldSeed : 0, dimensionName)`). `generateExtragalacticAddress` (`Universe.java:384-398`) increments the seed until the 7-symbol address is absent from `addressRegions` — **uniqueness vs. address collision is guaranteed by loop** (order-dependent only in the astronomically unlikely address-collision case). Galactic address likewise loop-guarded per galaxy (`Universe.java:400-414`). One residual nit: region *name* `P<AB>-<1..9999>` derives from the same seed (`Universe.java:356-375`); two dims could theoretically mint the same designation/resource key and overwrite in `addressRegionKeys` while keeping distinct extragalactic addresses. Negligible for 3 vanilla dims + pack dims; note only.

**Bottom line (§1):** deleting planet dims requires zero network Java changes. CONFIRMED.

---

## 2. Vanilla stubs: the stub→region dependency is load-bearing (map right, list too short)

Actual stub contents (`data/minecraft/sgjourney/space_location/*.json`):

| Stub | `point_of_origin` | `symbols` | `point_of_origin_table` | `address_region` | `preload_stargate_structures` |
|---|---|---|---|---|---|
| `overworld.json` | `sgjourney:terra` | `sgjourney:terra` | `sgjourney:overworld` | `sgjourney:terra` | `sgjourney:buried_stargate`, `sgjourney:terra_stargate` |
| `the_nether.json` | `sgjourney:wither` | `sgjourney:nether` | — | `sgjourney:nether` | — |
| `the_end.json` | `sgjourney:pontem` | `sgjourney:end` | — | `sgjourney:end` | — |

Every stub **references a planet-themed AddressRegion by id**. The regions (`data/sgjourney/sgjourney/address_region/{terra,nether,end}.json`, 13 region files total = 10 planet + these 3) in turn reference `point_of_origin`/`symbols` and galaxies: terra→`milky_way` galactic `[27,25,4,35,10,28]`; nether→`milky_way` `[27,23,4,34,12,28]`; end→`pegasus` + `milky_way`.

**The trap:** if the strip deletes `terra/nether/end` region JSONs but keeps the stubs, the dimension is stranded *worse than deleted*: `assignSpaceLocationsToAddressRegions` (`Universe.java:182-200`) logs `Could not assign Space Location … to Address Region …` and leaves `addressRegion == null`; `generateAndRegister…` skips it because `fromDimensionNullable` is non-null; no auto-generation ever fires. Dialing then fails at `Dialing.java:107-110` (`no_address_region`) and `Stargate.getAddressRegion()` (`api/stargate/Stargate.java:84-87`, via `Universe.java:469`) returns null. **Strip must keep the 3 region files** — map §1.3/§6-step-1 already says this; this review confirms it is mandatory, not cosmetic.

Full keep-list per stub (map understates): regions above + `symbols/{terra,nether,end}.json` + `point_of_origin/{terra,wither,pontem}.json` + `point_of_origin_table/overworld.json` (which `copy_from`s `galaxy_milky_way` table — keep that too) + `galaxy/{milky_way,pegasus}.json` + structure tags `tags/worldgen/structure/{buried_stargate,terra_stargate}.json` and their structures. Missing PoO/symbols degrade to `sgjourney:universal` defaults (`Symbols.java:39-42`, `PointOfOrigin.java:42-45`, `Universe.java:619-643`) rather than crashing, but keep them anyway — they're tiny.

**Rename hazard (for P2a, flag only):** the stub folder namespace is load-bearing. Registry id for `data/minecraft/sgjourney/space_location/overworld.json` is `minecraft:overworld`, and `Conversion.locationToDimension` (`Conversion.java:20-26`) turns that into dimension `minecraft:overworld`. If the rename pass moves stubs under `data/<fork-namespace>/…`, the SpaceLocation silently binds to a nonexistent dimension and the real overworld falls back to an auto-generated region (dialing survives, terra address/preload lost). Either preserve `data/minecraft/` for these 3 files or remap ids deliberately; likewise every `sgjourney:terra|nether|end` reference inside stubs/regions must rename in lockstep.

**Cartouche gap (new finding):** `address_table/cartouche_overworld.json` and `cartouche_buried_gate.json` each contain exactly one entry — `{"dimension": "sgjourney:abydos"}` — with `"include_generated_addresses": false`; the vanilla stubs don't set `generate_in_address_tables` (codec default `false`, `SpaceLocation.java:67`). After the strip, `AddressTable.randomAddress` (`AddressTable.java:95` guard) skips the dead abydos entry and overworld cartouches return nothing. Map says "prune stale entries" — pruning alone leaves an empty table. Amendment: rewrite these two tables with `minecraft:the_nether`/`minecraft:the_end` (and overworld) dimension entries, or flip `include_generated_addresses`/stub flag. Dialing itself is unaffected; address *discovery* is.

---

## 3. Dialing trace (end-to-end) — planet-prefix premise REFUTED

SJ addresses are **not** per-planet. Symbols are ints 0–47 (`Address.java:44-48`, PoO = 0, always last). Three layers:

1. **Gate→region:** a gate's region is purely its dimension's SpaceLocation region (`Stargate.java:84-87` → `Universe.java:464-470`). Multiple dimensions may share one region; multiple gates in one region share its address.
2. **Region addresses:** 7-chevron = region's 6-symbol **galactic** address in a shared galaxy + PoO; 8-chevron = region's 7-symbol **extragalactic** address (`AddressRegion.java:86-93` enforces lengths; `Stargate.java:244-265` `getConnectionAddress`).
3. **Gate identity:** 9-chevron address is a random 8-symbol id unique per gate (`BlockEntityList.java:156-165`, loop until unique, +PoO), stored in block-entity NBT — **not** derived from SpaceLocation or coordinates (pace the brief's "SpaceLocation + coordinates → symbols").

Resolution (`Dialing.java:105-153`): 7ch → `getSameGalaxyAddressRegion(dialingRegion, addr)` (`AddressRegion.java:220-235`: iterate dialing region's galaxies, look up target address in each `Galaxy`) → `getStargate`: same-region rejected (`SAME_SYSTEM_DIAL`, `Dialing.java:129-130`), else `findStargatesInLevel` for each region dimension present in `server.levelKeys()` (`Dialing.java:137-146`), then preferred/primary gate (`Dialing.java:191-228`). 8ch → direct extragalactic map (`Universe.java:473-476`). 9ch → `StargateNetwork.getStargate(address)` (`Dialing.java:170-189`).

**Vanilla-only consequences:** terra and nether regions both sit in `milky_way`, end in `milky_way`+`pegasus` → Overworld↔Nether↔End 7-chevron dialing works unchanged with only the stubs. ✓. No address-format change from deleting planet symbol sets (ints are global; per-gate SymbolMap remapping is cosmetic). Fresh fork worlds have no saved addresses to break. ✓. One design consequence worth stating in Phase-1 docs: two gates in the *same* region (e.g. two overworld gates) cannot dial each other by 7/8ch — only by 9ch direct address. That is stock SJ semantics, unchanged by the strip.

---

## 4. FE gate + Classic DHD slots — map CONFIRMED, SJ-BALANCE.md does NOT cover it

### 4.1 The config switch (flip-or-substitute is real)

`StargateJourneyConfig.java:128-130`: `server.disable_energy_requirements`, default **`false`** (wrapper `disable_energy_use`). Static snapshots at class-init: `StargateNetwork.java:41`, `StargateConnection.java:53`, `AbstractStargateEntity.java:124`, `AbstractDHDEntity.java:66` (+ transporter copies). Gated checks: establishing cost `StargateNetwork.java:626-632` (`NOT_ENOUGH_POWER`), per-tick drain `StargateConnection.java:552-565` (`RAN_OUT_OF_POWER`), unstable wormhole `AbstractStargateEntity.java:1289`, DHD button cost `AbstractDHDEntity.java:737-760`. Gate FE storage is exposed as a standard block capability (`StargateJourney.java:225-275`), so *external* FE could power a gate — but nothing in the stripped recipe set produces FE. Map §4.3 is correct: without flipping the default (and shipping a config that actually carries `true` — an existing config file with `false` beats a new default) or substituting a source, **no gate can dial**. Note the static-init timing: values are read once at class load, so the config must be correct before first touch (normal server boot ordering; map flags this).

### 4.2 What the Classic DHD hardcoded lines actually are

Neither line is a slot *validator*:

- `ClassicDHDBlock.java:235-236` — inside `setupEnergyInventory()` (L231-239), used by `classicCrystalSetup()` (L208-229) to pre-fill a "crystal-setup" DHD item's 2-slot energy inventory NBT: slot 0 = `NAQUADAH_GENERATOR_CORE`, slot 1 = `NAQUADAH_FUEL_ROD`.
- `ClassicDHDEntity.java:81-85` — `generateEnergyCore()`, same pre-fill for structure-generated Classic DHDs (called from `AbstractDHDEntity.generate()`, L870-876).

Slots are a generic `ItemStackHandler` of size 2 (`AbstractDHDEntity.java:98,142`): slot 0 = energy-core/energy item, slot 1 = core fuel input (`AbstractDHDEntity.java:512-534` `tryStoreEnergy`; shift-click routing `DHDCrystalMenu.java:52-53,105-109`). The Classic is the **only** DHD using the core+fuel-rod pair; MilkyWay/Pegasus/Universe/Andromeda all use `FusionCoreItem.randomFusionCore(...)` in slot 0 only (e.g. `MilkyWayDHDEntity.java:91-94`).

**Empty slots:** with `REQUIRE_ENERGY=false` — fully fine (button presses bypass at `AbstractDHDEntity.java:737,750`; all gate checks bypassed; `outputEnergy` no-ops harmlessly). With energy required — DHD is dead (no generation in `tryStoreEnergy`: empty stack is neither `IEnergyCore` nor energy-capable; buffer stays 0; presses blocked) and can only be rescued by pushing FE into the gate directly.

### 4.3 Cross-check vs SJ-BALANCE.md: FAIL — decision unowned

`SJ-BALANCE.md` §4 (L270-272) lists `naquadah_generator_core/mark_i/ii`, `naquadah_fuel_rod`, cables, power cell, ZPM parts as **DELETE**; §3 proposes **no** substitute power source and never mentions `disable_energy_requirements`; §1.2 (L61) simultaneously calls the DHD "the gate power source". These cannot all hold. The strip map (§4.3, §6-step-6) correctly demands flip-or-substitute but SJ-BALANCE.md owns neither. Coherent options for the builder (needs explicit owner sign-off, ideally balance reviewer):

- **(a) Power-free:** flip default to `true` at `StargateJourneyConfig.java:128-130`, ship config with `true`, make `ClassicDHDEntity.generateEnergyCore()` a no-op (or mirror other DHDs), drop fuel-rod routing. Cheapest; matches balance §3 pair cost (which prices zero power tech).
- **(b) FE-kept:** substitute Classic slot 0 with a kept/renamed core (mirror `MilkyWayDHDEntity` fusion-core pattern) **plus** a crafting recipe for that core (SJ data has no `fusion_core` recipe — only a consumer, `reaction_chamber_from_fusion_core.json`) **plus** a gate FE source/cable chain. Balance §3 prices none of this.

Compile couplings the map misses (must be in the same pass as item deletion): `DHDCrystalMenu.java:14,108` (`NaquadahFuelRodItem` instanceof), `TabInit.java:78-79,218-219` (generator core accept + `fuelRodSetup()`), `ClassicDHDEntity.java:16,84` (import + `CommonNaquadahGeneratorConfig`).

---

## 5. Strip-order amendments

### 5.1 Datagen — CONFIRMED both-sides (analyst right)

`FeatureInit.java:55-59` bootstrap registers both spire features via `BlockInit.NAQUADAH_ORE.get()` (compile-coupled to ore blocks); `PlacedFeatureInit.java:27-35` does `getOrThrow` on both keys. Static duplicates exist: `worldgen/{configured_feature,placed_feature}/{stone,blackstone}_naquadah_spire.json` (verified on disk), placed features also referenced by planet biome `abydos_spires.json` (dies with planet biomes). Deleting only JSONs ⇒ `runData` resurrects datapack entries (harmless-ish but then references deleted ore block → datapack parse errors). Deleting only bootstrap ⇒ static JSONs still load and reference deleted blocks. **Both, as map step 5 says.** ✓

### 5.2 Entities/renderers — step 3 INCOMPLETE as written

7 entity types CONFIRMED (`EntityInit.java:20,27,36,42,48,53,59`: `jaffa_plasma`, `trinium_arrow`, `mastadge`, `abydos_lizard`, `goauld`, `human`, `jaffa`). Only **11 files** reference `EntityInit.` (word-boundary; naive grep inflates to 73 via `BlockEntityInit.`). But map step 3 lists entity classes + registration lines (`StargateJourney.java:436-445`) without the client classes that reference deleted entity classes: 6 renderers in `client/render/entity/` (`AbydosLizard/Anthropoid/Goauld/Mastadge/PlasmaProjectile/TriniumArrowRenderer`), 4 mob models in `client/models/entity/`, and `client/Layers.java:33-41` (`registerLayerDefinition` bound to those models' `createBodyLayer`). Delete entity classes + renderers + models + Layers entries + registration lines **in one pass**, or the build breaks twice. (Also: `common/entities/Unas.java` is an unregistered dead subclass of `Anthropoid` — delete with the rest; map's file count of 13 should be 14 incl. `Unas`, or 10 top-level + `ai/` + 4 `goals/`.)

### 5.3 Tab icons — compile break, and step 6 is too late

`TabInit.java:39` icon `ItemInit.NAQUADAH.get()`, `:278` icon `BlockInit.NAQUADAH_BLOCK.get()`. Deleting those fields is a **compile** error at these lines (runtime crash only if someone stubs the field to a dead holder). Map step 6 says "repoint BEFORE deleting" but step 4 already strips `ItemInit` naquadah items — as ordered, steps 4–5 build red. Amendment: move icon repoints **and** the `TabInit.java:43-86` naquadah `items.accept(...)` block (whole tab body, not just icons) into step 4. Same for Classic DHD refs (§4.3): repoint/delete in the item-removal pass, not step 6.

### 5.4 Step 1 additions

Add to step 1: cartouche table rewrites (§2), keep `point_of_origin_table/{overworld,galaxy_milky_way}.json`, keep structure tags for preload. Everything else in steps 1–2 stands.

---

## 6. Counts re-run

| Map claim | Re-measured | Verdict |
|---|---|---|
| 568 recipes | 568 JSONs under `data/sgjourney/recipe/` | ✓ |
| 433 naquadah-family | 433 by `item`/`tag` fields only; **`grep -rl naquadah` = 446**, +naquadria = 448 (the brief's suggested grep does **not** yield 433) | ✓ number, ✗ method |
| 53 trinium / 486 union / 82 free | 53 / 486 / 82 by item/tag; **448 / 501 / 67** counting `id` fields (fluids) | PARTLY REFUTED (see below) |
| 45 kept-output-needing-substitution (A.1) + 441 removed (A.2) | All 45 + 441 filenames exist in source (verified programmatically, 0 missing) | ✓ lists exist; ✗ completeness |
| 7 entity types | 7, names §5.2 | ✓ |
| 9 dimension + 10 dimension_type | 9 + 10 | ✓ |
| 9 planet SpaceLocations / 10 planet regions (keep terra/nether/end) | 9 / 13 total regions (10 planet + 3 vanilla) | ✓ (headline ambiguous, §1.3 delete-list correct) |

**The 15-file hole:** 15 recipes reference naquadah only as a fluid `id` (`"input_fluid": {"id": "sgjourney:liquid_naquadah", …}`, e.g. `crystallizing/transfer_crystal.json:11`; advanced variants use `heavy_liquid_naquadah`):

`crystallizing/{transfer,communication,control,materialization,energy,large_control,memory,stargate_variant,tollan_upgrade}_crystal.json` (9) + `advanced_crystallizing/{advanced_transfer,advanced_communication,advanced_control,advanced_materialization,advanced_energy,advanced_memory}_crystal.json` (6).

None appears in map A.1 or A.2. These are gate-critical kept recipes (balance §3.1/§3.4 requires the water/lava swap for the basic five and advanced set, but by description, not filename). A builder executing only the map's lists leaves 15 recipes referencing deleted fluids → datapack parse warnings / dead crystallizer. **Amendment: A.1 = 45 − 2 + 15 = 58** kept-output recipes needing substitution (subtract the 2 liquidizing recipes A.1 lists with output `?` — `naquadah_liquidizing/liquid_naquadah_from_raw_naquadah.json`, `naquadah_heavy_liquidizing/heavy_liquid_naquadah_from_pure_naquadah.json` — which *produce* the deleted fluids and belong in the removed set). True totals: 448 naquadah-family + 53 trinium = 501 referencing, 67 free.

---

## 7. Amended strip order (delta to map §6 only)

1. Step 1 (+ keep-list §2, cartouche rewrites, PoO-table chain).
2. Step 3 must include renderers/models/`Layers` (§5.2), one pass.
3. Step 4 must include TabInit icons+body and Classic-DHD/menu fuel-rod couplings (§4.3, §5.3) — do not defer to step 6.
4. Step 5 confirmed as-is (bootstrap + 4 JSONs).
5. New step 0 (blocking decision, owner: balance reviewer): power-free flip (a) vs FE-kept (b) per §4.3. Item deletions for `naquadah_generator_core`/`naquadah_fuel_rod` are unsafe until decided.
6. Step 7: substitution list = 58 recipes (§6), not 45.

**Worst strip risk:** the unowned FE decision (§4.3) — following SJ-BALANCE.md's deletions verbatim breaks compilation at Classic DHD and leaves every gate undialable; the runner-up is the silent stub-region trap (§2), which produces a dead network with only a log error if `terra/nether/end` regions are deleted or renamed inconsistently. The headline claim itself — no network surgery — **survives**: CONFIRMED.
