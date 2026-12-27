# Fork-vs-clean-room deployment decision inventory — Doomgate jars

Date: 2026-12-26. Scope: mechanical jar/source comparison to decide whether to
replace clean-room Doomgate v1.0.0 with the Doomgate-SJ fork jar in the
aeroscapes pack. Read-only inventory; no jar was booted for this document, so
world-load consequences in §2 are expectations from registry evidence, to be
confirmed by a test boot on a world copy (§5).

## Jars compared (`unzip -l` / zipfile, 2026-12-26)

| | Clean-room (currently shipped) | Fork (candidate) |
|---|---|---|
| Path | `aeroscapes-server/mods/doomgate-1.21.1-1.0.0.jar` | `doomgate-sj/build/libs/doomgate-1.21.1-1.0.0.jar` |
| Size | 316,518 bytes | 10,237,254 bytes |
| Entries / classes | 172 files / 99 `.class` | 3,479 files / 1,046 `.class` |
| sha256 | `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69` | `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019` |
| `neoforge.mods.toml` | `modId="doomgate"`, `version="1.0.0"`, license MIT | `modId="doomgate"`, `version="1.0.0"`, license CC-BY-NC-SA-4.0 |
| Required deps | neoforge `[21.1.248,)`, minecraft `[1.21.1,1.22)`; optional `immersive_portals_core`, `sgjourney` | neoforge + minecraft only (per fork README.md:68, CC:Tweaked/Stellar View optional) |

Both jars declare modid `doomgate` (`DoomgateMod.java:14` in vanilla-stargate;
`StargateJourney.java:93` in doomgate-sj). NeoForge cannot load two mods with
the same id, so **only one jar can be present** — there is no parallel-install
option (§5c). Note also the license change if the fork ships: MIT (clean) vs
CC-BY-NC-SA-4.0 (fork; fork README license section) — a policy input for the
decision, independent of the technical inventory below.

**Update 2026-12-27:** the swap happened (`edc9778` shipped the fork as
pre-release `0.6.57-doomgate1`, sha256 `ede41ee6…21fe9`, now superseded);
the pack then shipped the fork's first independent release
`doomgate-1.21.1-1.0.0.jar` (sha256 `d334ae20…7019`, above; pack `84ae18c`,
`doomgate-sj` release commit `e64dfd2` / GitHub `v1.0.0`). The clean-room jar
is no longer shipped; its column above is the historical comparison baseline.

**Update 2026-12-27 (1.0.1, current):** the pack now ships
`doomgate-1.21.1-1.0.1.jar` (sha256 `b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e`,
10,237,367 bytes; pack `d42a1f7`, `doomgate-sj` release commit `f59aaec` /
GitHub `v1.0.1`). This is a display-name-only update to Doom-lore variant
names (Classic -> Doom Prime, Milky Way -> Latverian, Pegasus -> Battleworld,
Tollan -> Kronan, Universe -> God-Emperor; IDs/keys unchanged; see
`DOOMNAMES.md`). 1.0.0 (`d334ae20…7019`, pack `84ae18c`, `e64dfd2`, `v1.0.0`)
is superseded.

## 1. Registry overlap (exact ids)

Headline result: **zero overlap in every registry category.** Not one datapack
id is shared; the fork is not a drop-in upgrade of clean-room content, it is a
different content set under the same modid+namespace.

### Blocks

| Evidence | Clean | Fork | Both |
|---|---|---|---|
| Source registrations | 3 | 66 distinct names in `BlockInit.java` | **0** |
| Jar `assets/doomgate/blockstates/*.json` | 3 | 68 | **0** |

- Clean-room-only block ids (all 3): `doomgate:gate_block`,
  `doomgate:chevron_block` (`ModBlocks.java:64-65`), `doomgate:dhd_block`
  (`ModDialer.java:47`). Identical set in blockstates, `models/item`,
  `models/block`, and `data/doomgate/loot_table/blocks/` (3 each).
- Fork source blocks: 66 distinct (14-call helpers included), e.g. six
  stargate blocks (`universe_stargate`, `milky_way_stargate`,
  `pegasus_stargate`, `classic_stargate`, `tollan_stargate`,
  `andromeda_stargate`), ring/shielding blocks, 5 DHDs
  (`universe_dhd`, `milky_way_dhd`, `pegasus_dhd`, `classic_dhd`,
  `andromeda_dhd`), transporters, cartouches, symbols, interfaces,
  crystallizers (`BlockInit.java:46-287`).
- Jar/fork discrepancy to not over-read: the fork jar carries **68**
  blockstates but only 66 source registrations. The 2 extra blockstate (and
  model/texture) files — `chiseled_naquadah_block`,
  `naquadah_generator_mark_i` — have no `BlockInit` registration (orphaned
  strip leftovers, consistent with the `@3084a02` "prune orphaned
  naquadah/trinium assets" commit subject). They are assets, not registry
  content, and cannot be placed.

### Block-entity types

| | Clean | Fork | Both |
|---|---|---|---|
| BE type registrations | 2 | 26 | **0** |

- Clean: `doomgate:gate_block_entity`, bound only to `gate_block`
  (`ModBlockEntities.java:32-33`); `doomgate:dhd_block_entity`, bound only to
  `dhd_block` (`ModDialer.java:54-55`). `chevron_block` has **no** BE (plain
  block, `ModBlocks.java:63`).
- Fork: 26 registrations in `BlockEntityInit.java:25-90` (`milky_way_stargate`,
  `classic_stargate`, `universe_dhd`, `ancient_transport_rings`,
  `sandstone_cartouche`, `basic_interface`, `crystallizer`, …). None is named
  `gate_block_entity` or `dhd_block_entity`. (Preserved upstream typo:
  `transciever` at `BlockEntityInit.java:89`.) The fork's only BE aliases map
  legacy SJ ids (`transport_rings`→`goauld_transport_rings`,
  `ring_panel`→`goauld_ring_panel`, `BlockEntityInit.java:99-100`) — neither
  alias touches a clean-room id.

### Items

| Evidence | Clean | Fork | Both |
|---|---|---|---|
| Distinct item ids (source) | 3 (all block-items) | 120 = 54 direct + 66 block-items | **0** |
| Jar `assets/doomgate/models/item/*.json` | 3 | 117 | **0** |
| Lang `item.doomgate.*` keys (`en_us`) | 0 | 54 | **0** |

- Clean items are exactly the 3 block-items sharing their block ids
  (`ModBlocks.java:68-71`, `ModDialer.java:50-51`); there are no standalone
  clean-room items (no hardware ids — a clean gate is blocks only).
- Fork direct items (54, `ItemInit.java`): crystals, iris variants, gravers,
  `auto_dialer`, `gdo`, `pda`, `matter_projector`, `fusion_core`,
  `zero_point_module`, `call_forwarding_device`, etc., plus a block-item per
  registered block (`BlockInit.java:297-461` helpers). The jar's 117
  `models/item` files vs 120 source item ids is a model-file shortfall, not a
  registry difference.

### Recipes, loot, advancements, structures

| Category (jar files under `data/doomgate/`) | Clean | Fork | Both |
|---|---|---|---|
| `recipe/*.json` (incl. subdirs) | 3 | 113 | **0** |
| `loot_table/blocks/*.json` | 3 | 30 | **0** |
| `advancement/*.json` | 1 | 28 | **0** |
| `structure/*.nbt` (nested dirs) | 1 (`empty.nbt`) | 61 (stargate 38, goauld_temple 16, jaffa_house 4, cartouche 3) | **0** |

- Clean recipes = the 3 block recipes (`gate_block`, `chevron_block`,
  `dhd_block`; vanilla shaped only, e.g. gate_block yields ×4 from
  iron/stone_bricks/diamond). Fork recipes (113) include `crystallizing/` and
  `advanced_crystallizing/` chains and `concrete/*_from_sulfur_sand` — full
  relative-id set computed disjoint from clean's 3.
- Practical meaning of recipe overlap = 0: moot while only one jar loads
  (no replacement behaviour possible), but it also means **no recipe
  migration** — clean recipes simply cease to exist under the fork.
- Fork-only data breadth: `worldgen/` (92 files), `tags/` (73),
  `doomgate/` datapack registries (galaxies/point-of-origin, 87),
  `damage_type` (3), `banner_pattern` (2), Patchouli book (1 tree), plus
  other-namespace data absent from clean: `data/common_stargates/` (34),
  `data/minecraft/` (38 vs clean 2), `data/c/` (35), `data/stellaris/` (10),
  `data/ad_astra/` (9), `data/neoforge`, `ae2`, `compactmachines`,
  `irons_spellbooks`, `rftools` (1–2 each). Clean adds only
  `data/minecraft/tags/block/mineable/pickaxe.json` +
  `needs_iron_tool.json`.

### Entities

Both jars register **zero** entity types: clean has no entity registration
code and 0 `entity.*` lang keys; fork `EntityInit.java:12-16` creates an
`ENTITIES` DeferredRegister with no `register(...)` calls (the 7 SJ entity
types were removed, fork README "Mobs" section), leaving only 1 lang key
(`entity.minecraft.villager.doomgate.archeologist`). Overlap 0/0 — no entity
migration question either way.

### Menus / other

Clean registers menu `doomgate:dhd_menu` (`ModDialer.java:58-59`). Fork has
its own menu set (`MenuInit.java`); names were not cross-tabulated because
menus carry no world data. Sounds: fork 49 files under `assets/doomgate/sounds*`;
clean 0 (jar has no `sounds.json`).

## 2. World-data fate if swapped into an existing clean-room world

### Shared blocks: none — so there is no property-matching question

Because block-id overlap is 0, blockstate-property comparison for shared ids
is vacuous. For the record:

- Clean blocks (all 3): single property `facing` (horizontal 4-way;
  blockstates list `facing=north/east/south/west` only). Source:
  `GateBlock.java:46,50,59-60`, `ChevronBlock.java:37,41,50-51`,
  `DoomDialerBlock.java:57,61,70-71` — all `HorizontalDirectionalBlock.FACING`,
  default NORTH. No `lit`, no `axis`.
- Fork analogues differ per type and are irrelevant to clean ids:
  `milky_way_stargate`/`classic_stargate`/`milky_way_dhd` blockstates are
  also `facing`-only, but `classic_stargate_ring_block`/
  `classic_stargate_chevron_block` have **no** properties (`""` variant),
  `universe_stargate_chevron` has `orientation`+`lit`, and universe bearings
  have `half`+`facing`+`powered`+`engaged`.

### Placed clean gates: destroyed, not converted

A placed clean gate is 60 blocks — 51× `doomgate:gate_block` +
9× `doomgate:chevron_block` (README.md:11; SPEC geometry) — plus 1×
`doomgate:dhd_block` within Manhattan ≤4, master BE on the bottom-centre
`gate_block`. Under the fork jar:

1. **Blocks**: `doomgate:gate_block`, `doomgate:chevron_block`,
   `doomgate:dhd_block` are not registered by the fork (no source
   registration, no alias — fork aliases at `BlockInit.java:468-469` map only
   legacy SJ `transport_rings`/`ring_panel` block ids). A chunk palette entry
   naming an unregistered block id cannot be instantiated; expected load
   behaviour is missing-mapping error logging and loss of those cells (air),
   i.e. the gate **structure disappears**, it does not become an inert fork
   gate, because no fork block shares the id. Adjudicated mechanism
   (`FORK-DEPLOY-REVIEW.md`, commit 109f62f): MC 1.21.1
   `PalettedContainer.codecRW(..., Blocks.AIR.defaultBlockState())` +
   `ExtraCodecs.orElsePartial` ⇒ unknown palette id = **AIR** plus a
   `Recoverable errors when loading section` ERROR, **NOT stone** (telemetry
   §6 P4's "replaced by default stone" is wrong). (This jar was not boot-tested
   for this inventory — §5 requires a copy-boot before any live swap.)
2. **Block entities**: clean BE types `gate_block_entity` /
   `dhd_block_entity` likewise do not exist in the fork (26 fork types, §1).
   BE NBT (gate address/identity in `GateBlockEntity`, dialer link state in
   `DoomDialerBlockEntity`) is never read; BE NBT is dropped with the air
   cells and BEs vanish with their blocks (`FORK-DEPLOY-REVIEW.md`).
   There is no "blocks survive but inert" middle state to plan around.
3. **SavedData**: clean network state lives in per-server SavedData id
   `"doomgate"` (`DoomgateSavedData.java:86,176` → world `data/doomgate.dat`:
   gate records, connections, cooldowns, known thresholds). The fork does
   not read that schema (its SavedData classes are `Universe`, `StargateNetwork`,
   `StargateNetworkSettings`, `TransporterNetwork`, `BlockEntityList`).
   The file becomes an inert orphan — harmless (the fork uses `doomgate-*`
   SavedData ids and never reads `doomgate.dat`; `FORK-DEPLOY-REVIEW.md`) —
   but all clean gate addresses and the Known Thresholds directory are lost
   with it.
4. **Items in player/chest inventories**: clean block-items share the doomed
   block ids, so any `gate_block`/`chevron_block`/`dhd_block` stacks in
   inventories are **deleted on load** (`ItemStack.parse` →
   `Optional.empty()` for the unregistered id; `FORK-DEPLOY-REVIEW.md`).

Cost framing: one clean gate + dialer ≈ 207 items to build (README.md:42;
recipes in jar). Swapping with gates placed = those structures and that
investment are gone; rebuilding means building **fork** gates (Doom Prime:
24-block multiblock assembled by right-clicking the base, fork README
"Buildable Doomgates") at the same sites by hand — no automated conversion
exists in either jar.

### Severity vs the waystones-removal precedent

The waystones removal (aeroscapes `TUNE-REVIEW-waystones.md`) was clean
because removal was preceded by a scan proving **0 placed waystone blocks**
(5,227 chunks, 0 byte hits) — the only residue was stale config WARNs.
That proof does not exist here: **the live-world clean-gate census is unknown
to us** (no placed-block scan was in this inventory's scope; the
`aeroscapes_skyworld-template` world in the pack repo is a template, not
evidence about the live world). If the census is 0 (placed gates and stored
items), a swap is world-safe apart from orphaned `data/doomgate.dat` and
config files (§3). If it is >0, expect per-chunk missing-mapping errors on
first load of affected chunks and loss of every clean gate — palette-local
damage, not expected whole-world corruption, but structure-destroying.
The cheap moment to swap is therefore **before any clean gate is placed**;
after placement it becomes a rebuild/removal project (§5).

## 3. Config: schemas do not map; fork regenerates its own

| | Clean-room | Fork |
|---|---|---|
| Type / file | `SERVER`, per-world `serverconfig/doomgate-server.toml` (`DoomgateMod.java:18`; `DoomgateConfig.java:8-11`) | `COMMON` `config/doomgate-common.toml` + `CLIENT` `doomgate-client.toml` (`StargateJourney.java:158-159`) — global, not per-world |
| Keys | 5, one `[general]` section | **189 COMMON keys, 14 sections** (recount: 189 `key =` lines in the generated `doomgate-sj/run/config/doomgate-common.toml`, 14 section headers — agrees with the reviewer's recount in `FORK-DEPLOY-REVIEW.md`, which found the earlier figure undercounted by 15) |
| Pack template | `defaultconfigs/doomgate-server.toml` (copied to new worlds' serverconfig) | none in pack repo |

Clean keys/defaults (`DoomgateConfig.java:35-55`): `connectionDurationSeconds=300`
(range 1–86400), `allowInterdimensional=true`, `ipBridgeEnabled=true`,
`fallbackTeleportEnabled=true`, `debugLogging=false`. Note the clean config
has **no energy/dial-cost keys at all** — dialing is free; only the 300 s
connection timer bounds use.

Fork sections (`StargateJourneyConfig.java:25-81`): General, Permission, ZPM,
DHD, Interface, Stargate, Iris, Transporter, Transmission, Stargate Network,
Generation, Tech, Crystal, Genetic. Day-1 behaviour after a swap:

- `<world>/serverconfig/doomgate-server.toml` is **ignored and orphaned**
  (fork registers no SERVER config under that filename). The pack's
  `defaultconfigs/doomgate-server.toml` template likewise stops applying.
- Fork generates `config/doomgate-common.toml` with defaults on first boot.
  No key-by-key migration happens automatically; closest analogues:
  - Connection lifetime: `server.max_wormhole_open_time=228`
    (`CommonStargateConfig.java:72-74`; the source comment "38 minutes ==
    2280 seconds" does not match the 228 value, so treat the unit/default as
    "renamed and different" rather than equivalent to clean 300 s).
  - Interdimensional: no single analogue; fork has
    `allow_system_wide_connections=true` plus dimension-transport energy
    costs in Transporter/Stargate sections.
  - `ipBridgeEnabled` / `fallbackTeleportEnabled`: **no fork keys and no
    fork code path** — a source-wide grep for `immersive_portals`/`PortalAPI`
    in doomgate-sj returns no matches. Seamless IP bridging is a clean-only
    feature (§4).
- **Energy: OFF on day 1, matching clean's free dialing.** Fork default
  `server.disable_energy_requirements=true`
  (`StargateJourneyConfig.java:116-118`; fork README "Power grid" section:
  no FE grid shipped, gates dial without one). Warning for later tuning:
  setting it `false` introduces FE/ZPM energy demands the stripped fork has
  no shipped power infrastructure for — gates would then refuse to dial
  without a player-built external FE source.
- Other day-1 defaults that change feel: kawoosh destructive
  (`kawoosh_destroys_blocks=true`, etc.), chunk-loading while connected
  (`stargate_loads_chunk_when_connected=true`), fixed datapack addresses
  (`randomize_addresses=false`, `CommonStargateNetworkConfig.java:17-20`),
  worldgen bounds for buried/overworld gates at ±64 chunks (`CommonGenerationConfig`)
  — worldgen structures (§1: 61 structure files) only appear in **newly
  generated** chunks; existing terrain is untouched.

## 4. Content delta for players (from jars + `en_us.json`)

Lang key counts (`assets/doomgate/lang/en_us.json`): clean **38 keys**
(3 `block.*`, 0 `item.*`, 22 `gui.*`, 10 `advancement.*`, 1 `message.*`,
1 `ghost.*`, 1 `itemGroup.*`) vs fork **814 keys** — **852 combined; neither
jar has 900+ keys** (reviewer recount, `FORK-DEPLOY-REVIEW.md`); fork
breakdown (54 `item.doomgate.*`,
70 `screen.*`, 197 `tooltip.*`, 150 `message.*`, 50 `point_of_origin.*`,
35 `gui.*`, 22 `sounds.*`, 12 `symbols.*`, 6 `transporter.*`, 45 `info.*`,
40 `advancements.*`, …; its 94 `block.*` keys include suffixed message keys
such as `.description`/`.not_enough_space`, so 94 is not a block count — §1
source counts are the registry numbers).

**Fork adds (none exists in clean):**

- 6 gate variants (God-Emperor, Latverian, Battleworld, Doom Prime, Kronan,
  Andromeda stargate blocks) and 5 matching DHD blocks; the Doom Prime gate is
  the buildable 24-block ring (14 ring + 9 chevron + 1 base, right-click base
  to assemble; fork README).
- 39-symbol DHD dialing screen (6 symbols + Point of Origin); fixed
  Overworld/Nether/End addresses by default; 8-chevron intergalactic and
  9-chevron direct addresses exist (fork README dialer table).
- 11 iris variants as items (`copper/iron/golden/diamond/netherite/zanite/
  brass/andesite_alloy/thallasium/bronze/steel_iris`) installed per-gate.
- Transporters: Ancient + Goa'uld transport rings, Goa'uld ring panel/remote,
  `matter_projector`.
- Crystal chain: reaction chamber, crystallizers (basic/advanced),
  control/energy/transfer/memory/communication/materialization crystals,
  crystal base/adapter, pocket crystal computer, PDA, auto-dialer, GDO,
  transceiver, call-forwarding device.
- Cartouches (3 materials) + engraved symbol/glyph/switch blocks, 6 graver
  tiers, archeology (table, golden idol, notebook, Schrödinger's map,
  charcoal stick, symbol paper), sulfur sand + unity crystal growth,
  naquadah-free fuel items (`fusion_core`) whose energy is bypassed by default.
- EMI recipe plugin (`compat/emi/DoomgateEmiPlugin` + crystallizing
  categories in jar) and JEI support; Patchouli guidebook assets (32 files);
  worldgen gates/temples/cartouche monuments in new chunks.

**Clean only (lost in a swap):**

- The single 60-cell hand-placed annulus gate (51 ring + 9 locksockets, no
  assembly click) and its ghost-preview placement aid (`ghost.hint.ring_preview`).
- Doom Dialer GUI features: Known Thresholds directory, Local Gate readout,
  Extend +60 s (cap 600 s), deterministic FNV 36-rune addresses
  (addresses players have learned are **invalid** under the fork's symbol
  system — a player-facing break even where no blocks are lost).
- Immersive Portals seamless bridge + fallback teleport paths (config toggles
  §3; optional dep in clean `neoforge.mods.toml`, absent in fork).
- Green arcane horizon/kawoosh presentation (clean-only rendering; note the
  clean jar's `textures/block/iris_block.png` and `event_horizon.png` are
  orphan textures — clean registers no iris block/item, so do not count an
  iris as clean content).

## 5. Recommendation matrix

### (a) Swap now — only if the census is zero (concrete zero-check)

Cheapest correct moment: **before any clean gate is placed or clean items are
stored.** This census is operator-side on the live `/data` (not done for this
inventory — no live world was inspected). **Do not use file existence as the
test:** `data/doomgate.dat` is created on *any* clean-room boot, even with
zero gates — `StartupReconciler.resetOnServerStart` constructs a
`ConnectionManager` (`StartupReconciler.java:84`), whose constructor calls
`DoomgateSavedData.get(server)` → `computeIfAbsent` (`ConnectionManager.java:56`;
`DoomgateSavedData.java:170-177`). File present ≠ gates present. Run the
steps below with the server stopped (or on a stopped copy) so files are stable;
boot the **current clean-room jar once first** so each world's SavedData has
materialised, then stop cleanly before parsing.

**Step a — authoritative gate list (no clean-room debug command exists).**
Correction to any assumption of an in-game list command: the clean-room jar
registers **no** debug/list command — there is no `RegisterCommandsEvent`,
`Commands.literal(...)` command registration, or `debugInfo` anywhere in
`vanilla-stargate/src` or in the shipped clean jar (verified by grep). The
authoritative registered-gate list is `DoomgateSavedData.gates()`
(`DoomgateSavedData.java:295-298`; exposed as `ConnectionManager.allGates()`,
`ConnectionManager.java:191-194`) — the same `Gates` list persisted in
`doomgate.dat` that `StartupReconciler` iterates at every boot
(`StartupReconciler.java:88`). Step b below reads exactly that list offline;
it **must show 0 gates in every dimension**. (The fork's
`/doomgate stargateNetwork getAllStargates` exists only in the fork —
`CommandInit.java:78` — and lists fork gates, so it cannot census the
clean-room world pre-swap. Do not substitute it.)

**Step b — SavedData NBT check (the decisive count).** For **every** loaded
world dir under `/data` — at minimum `aeroscapes_world` and
`aeroscapes_skyworld`, plus any other `/data/<world>` save — parse
`<world>/data/doomgate.dat` (gzip-compressed NBT; the file may exist empty
with `Gates: []`) and count the `Gates` list. Concrete sketch (stdlib only;
counts `Gates` and prints each record's `Dimension`/`Address`/`X/Y/Z`):

```python
import gzip, struct, sys
def read_nbt(path):
    raw = gzip.open(path, 'rb').read()
    pos = 0
    def u8():
        nonlocal pos; v = raw[pos]; pos += 1; return v
    def take(n):
        nonlocal pos; v = raw[pos:pos+n]; pos += n; return v
    def payload(t):
        if t == 1: return struct.unpack('>b', take(1))[0]
        if t == 2: return struct.unpack('>h', take(2))[0]
        if t == 3: return struct.unpack('>i', take(4))[0]
        if t == 4: return struct.unpack('>q', take(8))[0]
        if t == 5: return struct.unpack('>f', take(4))[0]
        if t == 6: return struct.unpack('>d', take(8))[0]
        if t == 7:
            n = struct.unpack('>i', take(4))[0]; return take(n)
        if t == 8:
            n = struct.unpack('>H', take(2))[0]; return take(n).decode('utf-8', 'replace')
        if t == 9:
            et = u8(); n = struct.unpack('>i', take(4))[0]
            return [payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                ct = u8()
                if ct == 0: break
                n = struct.unpack('>H', take(2))[0]
                name = take(n).decode('utf-8', 'replace')
                d[name] = payload(ct)
            return d
        if t == 11:
            n = struct.unpack('>i', take(4))[0]; return list(struct.unpack('>%di' % n, take(4*n)))
        if t == 12:
            n = struct.unpack('>i', take(4))[0]; return list(struct.unpack('>%dq' % n, take(8*n)))
        raise ValueError(t)
    assert u8() == 10
    n = struct.unpack('>H', take(2))[0]; take(n)  # root name
    return payload(10)
for p in sys.argv[1:]:
    root = read_nbt(p); data = root.get('data', root); gates = data.get('Gates', [])
    print(p, 'Gates=', len(gates))
    for g in gates: print('  GATE', g.get('Dimension'), g.get('Address'), g.get('X'), g.get('Y'), g.get('Z'))
```

Run it per world, e.g.
`python3 census.py /data/aeroscapes_world/data/doomgate.dat /data/aeroscapes_skyworld/data/doomgate.dat`
(missing file after the step-a boot = treat that world as not booted, boot it
with the clean jar and re-check — never read a missing file as proof of zero).
Required: `Gates= 0` for every world, hence 0 in every `Dimension` value too
(records carry `Dimension` as `"ns:path"`, `DoomgateSavedData.java:514`).

**Step c — placed-block scan fallback (honest limits).** Region files
(`<world>/region/*.mca`, plus dimension subdirs) store chunk paletted
containers compressed inside the region file, so a raw `strings`/`grep` over
`.mca` bytes will **not** reliably surface `doomgate:gate_block` — palette
ids are not plain text there. In-game `execute if block <x> <y> <z>
doomgate:gate_block` samples only the coordinates you name; it is **not**
exhaustive over a world. Steps a+b are authoritative for *registered* gates
(a formed gate registers itself: `GateBlockEntity.java:236` →
`ConnectionManager.registerGate`). Residual risk, stated plainly: ring blocks
placed but never formed/registered would not appear in `Gates`. If there is
any doubt (known player bases, builds the operator cannot account for),
do a visual flyover of bases/build sites in both worlds — and, for a truly
exhaustive offline check, decode every chunk section's palette with an
MCA/NBT tool and test palette ids against the step-d id list. Do not claim
zero from a raw `.mca` grep.

**Step d — stored-item scan.** The 3 clean item ids (the block-items of §1) are
exactly `doomgate:gate_block`, `doomgate:chevron_block`, `doomgate:dhd_block`.
Player inventories **and ender chests** (`EnderItems`) both live in the
gzip-NBT `<world>/playerdata/*.dat`; grep the decompressed bytes for those id
strings, per world, server stopped:

```sh
for w in aeroscapes_world aeroscapes_skyworld; do
  for f in /data/$w/playerdata/*.dat; do
    zcat "$f" | strings | grep -E 'doomgate:(gate_block|chevron_block|dhd_block)' \
      && echo "HIT $f"
  done
done
```

No output = zero stored stacks found. **Any hit = NOT zero**: those stacks
would be deleted on swap (`ItemStack.parse` → `Optional.empty()`, §2.4) —
they would not survive as inert items. (Container/BE item stacks inside
chunk data are not covered by this playerdata scan; see step c's limits.)

**Step e — decision rule.** Swap is licensed **iff ALL of**: (a/b) `Gates= 0`
in every world's `doomgate.dat` (hence 0 gates in every dimension), **and**
(d) zero hits across all `playerdata/*.dat`, **and** (c) no contrary evidence
from flyover if any doubt remains. Census = 0 ⇒ swap is safe: blocks/BEs/
recipes have nothing to lose (§2), config regenerates (§3), players lose only
clean addresses they may not have used yet. **Any** nonzero count or hit ⇒
keep the clean-room jar in the live world (option b below), or remove/catalogue
the clean gates manually first (migration steps a′ below). A false zero here
destroyes placed gates and inventory stacks irreversibly (§2) — when in
doubt, treat the census as nonzero.

### (b) Keep clean-room in the live world; fork for a fresh world

If any clean gate exists (or census is uncertain and players are active):
keep the shipped jar in the live world, and trial/deploy the fork in a fresh
world/server where its worldgen, addresses, and config defaults start clean.
This is the zero-data-loss path if clean gates are placed, at the cost of
running the fork's richer content later.

### (c) Parallel install — impossible

Both jars are modid `doomgate` (§0). NeoForge rejects duplicate mod ids;
renaming the fork's modid would be a code project (registry namespace,
aliases, configs, lang all `doomgate`-keyed), not a deployment option.

### Migration steps if swapping with clean gates present (option a′)

1. **Backup**: full world copy (incl. `serverconfig/`, `data/doomgate.dat`)
   and the pack `mods/`+`client/mods/` jar manifests; keep the clean jar
   recoverable (`mods_disabled/` precedent exists in the pack repo).
2. **Catalogue before touching anything**: with the clean jar still loaded,
   record every gate (dimension + centre + facing from `GateRecord`s in
   `data/doomgate.dat` / Known Thresholds) and every stored clean item stack.
3. **Choose per gate**: (i) dismantle in the clean world (mine all 60 cells +
   dialer to recover items) — cleanest; or (ii) accept loss of the structure
   and its ~207-item build cost. After the swap there is nothing meaningful
   left to `/fill`-clean if the cells already vanished; verify on the copy.
4. **Swap jars** in both server `mods/` and pack `client/mods/`; remove/park
   `defaultconfigs/doomgate-server.toml` template and orphan
   `<world>/serverconfig/doomgate-server.toml` (do not expect the fork to
   read them).
5. **Test-boot a world copy** with the fork: confirm `doomgate-common.toml`
   generation, zero unexpected ERRORs beyond any census-missed
   missing-mapping lines, dial/travel/iris/transporter smoke (fork README
   quick-test list), and that no `sgjourney` jar crept in alongside.
6. **Announce the address reset**: clean FNV addresses do not carry over;
   publish the fork's fixed Overworld/Nether/End sequences (fork README
   table) and rebuild gates as Doom Prime multiblocks at chosen sites.
7. **Rollback**: restore backup + clean jar if the census/boot surprises.

**Recommendation head: swap-now-if-and-only-if the live-world census
(§5a steps a–e) shows zero placed clean gates and zero stored clean items;
otherwise (b) — keep clean-room live, fork in a fresh world."**
