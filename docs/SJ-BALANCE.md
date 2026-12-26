# SJ fork crafting rebalance for aeroscapes (design, port-0)

Author: SJ-P0d / DeepSeek Flash. Scope: gate-critical recipes for the `doomgate-sj` fork of
Stargate Journey (SJ) ported onto **aeroscapes** (`stargate-lab/aeroscapes-server`, MC 1.21.1,
162 mods, 20-player hard pack: Create 6.0.10, Aether 1.5.10, BetterEnd 21.0.45, Galosphere 1.5.5,
Terralith 2.6.2, Immersive Portals 6.0.7 + Sable/Create Aeronautics). SJ ores (naquadah /
naquadria / trinium) are removed; every naquadah-family ingredient in gate-critical recipes is
substituted with a verified pack/vanilla id. Non-gate removal mechanics belong to the strip-map
agent; this doc lists dispositions only.

Sources: `stargate-lab/StargateJourney/src/main/resources/data/sgjourney/recipe/` (568 JSONs),
`.../assets/sgjourney/patchouli_books/.../getting_started/making_stargates.json`,
`.../tags/item/*.json`, `.../java/.../datagen/DataGeneration.java`,
`stargate-lab/aeroscapes-server/{mods,world-datapacks,world_datapacks,global_packs}`,
`vanilla-stargate/docs/SPEC-V1.md`, `docs/SERVER-TARGET.md`.

---

## 1. Current SJ gate-critical recipe inventory

### 1.1 How a classic SJ gate is built
`making_stargates.json` defines the classic multiblock as a 7x7 pattern with **14 ring blocks,
9 chevron blocks, 1 base block** (24 block cells, bottom-centre = base). There are no single-item
"stargate" recipes for classic; the other stargate variants are obtained through upgrade/variant
crystals. Per-craft outputs are 1 block unless noted.

### 1.2 Current recipes (naquadah-family counts in **bold**)

| Output (yield) | Pattern | Ingredients per craft |
|---|---|---|
| `classic_stargate_ring_block` (1) | `AAA/NNN/AAA` | **6 `#naquadah_iron_alloy` + 3 `#refined_naquadah`** |
| `classic_stargate_chevron_block` (1) | `ATA/NEN/ARA` | **4 `#naquadah_iron_alloy` + 2 `#refined_naquadah`** + 1 transfer + 1 energy + 1 materialization crystal |
| `classic_stargate_base_block` (1) | `AGA/NTN/ADA` | **4 `#naquadah_iron_alloy` + 2 `#refined_naquadah`** + 1 transfer + 1 communication + 1 control crystal |
| `classic_dhd` (1) | `BBB/ICI/IRI` | **4 `#naquadah_ingot`** + 1 communication crystal + 1 redstone + 3 stone button |
| `milky_way_dhd` (1) | `BRB/ICI/NXN` | **2 `#naquadah_ingot` + 2 `#naquadah`** + comm + control crystal + redstone + 2 stone button |
| `pegasus_dhd` (1) | `BLB/ICI/NXN` | **2 `#naquadah_ingot` + 2 `#naquadah`** + adv comm + adv control + lapis + 2 stone button |
| `universe_dhd` (1) | `BQB/ICI/NXN` | **2 `#naquadah_ingot` + 2 `#naquadah`** + comm + control + quartz + 2 stone button |
| `andromeda_dhd` (1) | `BEB/ICI/NXN` | **2 `#naquadah_copper_alloy` + 2 `#naquadah`** + comm + control + emerald + 2 stone button |
| `crystal_base` (1) | ` D / DND / D ` | **1 `pure_naquadah`** + 4 `#crafting_crystal` (diamond or `unity_shard`) |
| transfer crystal (crystallizing) | 1 crystal_base + 3 redstone + 3 glowstone + **100 mB liquid_naquadah** | 1 output |
| communication crystal | 1 crystal_base + 3 quartz + 3 redstone + **100 mB liquid_naquadah** | 1 output |
| control crystal | 1 crystal_base + 3 diamond + 3 redstone + **100 mB liquid_naquadah** | 1 output |
| materialization crystal | 1 crystal_base + 3 ender_pearl + 3 redstone + **100 mB liquid_naquadah** | 1 output |
| energy crystal | 1 crystal_base + 6 redstone + **100 mB liquid_naquadah** | 1 output |
| `crystallizer` (1, one-time) | `INI/BRB/IAI` | **4 `#naquadah_ingot` + 1 `#refined_naquadah` + 1 `#naquadah_iron_alloy`** + 2 liquid_naquadah bucket + reaction_chamber |
| `reaction_chamber` (1, one-time) | `INI/RHR/INI` | **4 `#naquadah_ingot` + 2 `#refined_naquadah`** + 2 redstone + 1 blaze_powder (`#reaction_heater`) |
| `stargate_shielding_ring` (1) | `NIN/IRI/NIN` | **4 `#naquadah_iron_nugget`** + 4 iron_ingot + 1 redstone |
| irises (11, 1 each) | `III/ISI/III` | 8 matching metal + 1 shielding_ring: copper/iron/gold/diamond/netherite/bronze(`c:ingots/bronze`)/steel(`c:ingots/steel`) unchanged; **naquadah (8 naq ingot), naquadah_copper (8 naq-copper alloy), naquadah_iron (8 naq-iron alloy), trinium (8 trinium ingot)** |
| `matter_projector` (8) | `AIA/RMR/NIN` | **2 `#naquadah_iron_alloy` + 2 `#naquadah_ingot` + 2 `#naquadah_iron_rod`** + 2 redstone + 1 materialization crystal |
| `goauld_transport_ring` (1) | `NMN/M M/NMN` | **4 `#naquadah_ingot`** + 4 matter_projector |
| `ancient_transport_ring` (1) | `NMN/M M/NMN` | **4 `#naquadah_iron_alloy`** + 4 matter_projector |
| `goauld_transport_rings` / `ancient_transport_rings` (1) | `TTT/TNT/EOC` | 5 single rings + **1 naq_ingot / 1 naq_iron_alloy** + energy + control + comm crystal |
| `universe_stargate_bearing` (1) / `universe_stargate_chevron` (1) | `NNN/RNR/ T ` / `GTG/GEG/ R ` | **4 `#naquadah_copper_alloy` + 2 `#naquadah_copper_rod`** + transfer / 4 white glass pane + transfer+mat+energy crystal |
| `basic_interface` (1) | `GII/RCC/GII` | 2 gold + 4 iron + 2 copper + 1 redstone (no naq; controller) |
| `crystal_adapter` / `advanced_crystal_adapter` (1) | ` CS/NTR/WN ` | **2 `#naquadah_ingot` + 1 `naquadah_wire`** + control/adv-control crystal + comparator + repeater + redstone_torch |
| `crystal_interface` (1) | `CNN/AIE/CNN` | **4 `#naquadah_ingot`** + 2 comm + 1 energy + crystal_adapter + basic_interface |
| `advanced_crystal_interface` (1) | `ANN/RIE/ANN` | **4 `#naquadah`** + 2 advanced_crystal_adapter + adv comm + crystal_interface + adv energy |
| `advanced_crystal_base` (1) | ` DN/BDC/ DN` | **2 `pure_naquadah` + 1 liquid_naquadah_bucket** + 3 `#crafting_crystal` + crystal_base |
| advanced crystallizing (6) | 1 advanced_crystal_base + 2 base crystals + **100 mB heavy_liquid_naquadah** | 1 advanced crystal output |

Gate-adjacent power tech (not required for first pair; DHD is the gate power source): `naquadah_liquidizer`,
`heavy_naquadah_liquidizer`, `naquadah_generator_core`, `naquadah_generator_mark_i/ii`, `naquadah_power_cell`,
`naquadah_fuel_rod` (+refill), `small/medium/large_naquadah_cable`, `plasma_converter`, `zpm_holder/hub/plug/port`
all reference naquadah-family materials (see §4 disposition).

### 1.3 Current SJ cost: one classic gate, first pair (2 gates + 1 DHD)
There is no efficiency trick in current recipes: 30 crystals are consumed per gate (9 chevrons × 3 +
1 base × 3), each crystal_base costs 4 diamonds + 1 pure_naquadah, and each crystal needs 100 mB
liquid_naquadah (1 raw_naquadah + 100 mB lava per 100 mB).

Per gate raw-equivalent (14 ring + 9 chevron + 1 base):
- **124 `#naquadah_iron_alloy`** = 31 mixture batches = **31 raw iron + 93 raw naquadah**
- **62 `#refined_naquadah`** = 62 raw_naquadah_block = **558 raw naquadah**
- 30 crystal_base = **120 diamonds + 30 pure_naquadah** (pure is an ore drop, not craftable from raw)
- crystallizing inputs: **30 raw naquadah** (3,000 mB liquid_naquadah) + **3,000 mB lava**;
  **117 redstone, 30 glowstone_dust, 27 ender_pearl, 3 diamonds, 3 quartz**
- **Per-gate total: 681 raw_naquadah + 30 pure_naquadah + 31 raw_iron + 123 diamonds + 117 redstone +
  30 glowstone + 27 ender_pearl + 3 quartz + 3,000 mB lava = 1,042 solid items.**

First pair (2 classic gates + cheapest `classic_dhd`; classic_dhd adds 4 naqudah_ingot = 4 raw
naq, comm crystal = 4 diamonds + 1 pure_naq + 3 quartz + 3 redstone + 1 raw_naq + 100 mB lava,
3 stone buttons + 1 redstone):
- **`current SJ pair + classic_dhd = 1,367 raw_naquadah + 61 pure_naquadah + 62 raw_iron + 250 diamonds +
  238 redstone + 60 glowstone + 54 ender_pearl + 9 quartz + 3 stone_button + 6,100 mB lava = 2,104 solid items.`**
- Naquadah-family total: **1,428 naquadah items** (1,367 raw + 61 pure) plus 250 diamonds.
- Excluded one-time crystal works: `reaction_chamber` + `crystallizer` + `naquadah_liquidizer`
  (additional naq + 2 liquid_naquadah buckets); current `milky_way_dhd` adds control crystal cost
  (11 diamonds, 4 pure/raw naq equivalent) vs classic_dhd.
- Verdict: current SJ is late-game/absurdly ore-gated (1,428 naq-family solids + 250 diamonds per pair).

---

## 2. Substitution map (every naquadah-family ingredient; verified pack ids)

Verification: each proposed id was checked in its jar's `assets/<ns>/lang/en_us.json` + item model /
blockstate + at least one recipe; Galosphere 1.5.5 was checked separately. `galosphere:silver_ingot`
and `galosphere:sterling_ingot` do **not** exist (no lang/model; only Create compat recipes in
`world_datapacks/zzz_fix_tags.zip` guarded by `neoforge:item_exists`) — **silver is out**. Galosphere
does register `galosphere:palladium_ingot` and `allurite_shard`/`lumiere_shard`. `aether:aerogel`
exists as a block item (lava placement-conversion in ultracold Aether) but is not needed below.

| SJ ingredient (naquadah family) | Replacement (pack-available) | Cost-parity / tier rationale |
|---|---|---|
| `#sgjourney:naquadah_iron_alloy` | `create:brass_ingot` (global map; gate blocks instead use iron+brass directly — see §3) | SJ bulk structural alloy (rare ore + iron) → Create's mid-tier engineering alloy; brass = 1 copper + 1 zinc → 2 brass heated mixing (verified `mixing/brass_ingot.json`) |
| `#sgjourney:naquadah_iron_rod` / `#sgjourney:naquadah_copper_rod` / `sgjourney:naquadah_rod` | `create:brass_sheet` | Refined conductor rod → Create pressed plate (verified `pressing/brass_ingot.json`); mid Create, mechanical press gate |
| `#sgjourney:naquadah_iron_nugget` / `naquadah_nugget` / `naquadah_copper_nugget` | `create:brass_nugget` | 9:1 nugget unit → brass nugget (verified); keeps shielding-ring/coil cost small |
| `#sgjourney:naquadah_ingot` | `aether:zanite_gemstone` | Rare refined metal in DHD/controller/rings → Aether mid-game gem (smelt `aether:zanite_ore` 1:1, verified); gates Aether trip into mid-game |
| `#sgjourney:naquadah_copper_alloy` | `create:brass_ingot` | Copper-alloy conductor → brass (same pack alloy; mid Create) |
| `#sgjourney:naquadah` ("weapons-grade") and `#sgjourney:refined_naquadah` | `create:polished_rose_quartz` | SJ's refined energy crystal → Create's synthetic crystal (`sandpaper_polishing/rose_quartz.json`; 8 redstone + 1 quartz + polish, verified). Replaces the 9:1 raw-block blasting bottleneck with a mid-tech crystal |
| `sgjourney:pure_naquadah` | `minecraft:diamond` (in `crystal_base`) | Rare purified ore drop (rarity tier ~ diamond) → vanilla diamond; preserves diamond cost tier: 27 diamonds/pair vs clean-room 28 |
| `#sgjourney:crafting_crystal` (4 diamonds in `crystal_base`) | `aether:ambrosium_shard` | Removes the 4-diamond-per-crystal_base tax; Aether ambrosium is the pack's basic charged crystal (smelt `aether:ambrosium_ore`, verified). Ambrosium is the visible Aether cost of the gate |
| `sgjourney:liquid_naquadah` fluid / bucket | `minecraft:water` / `minecraft:water_bucket` | Pack-wide infinite fluid; replaces liquidizer+lava chain. Cost is moved into 25 crystal_base crafts + ambrosium (no naquadah fluid remains) |
| `sgjourney:heavy_liquid_naquadah` fluid / bucket | `minecraft:lava` / `minecraft:lava_bucket` | Advanced/optional crystal catalyst only; pack/vanilla fluid |
| `sgjourney:naquadah_wire` | `create:copper_sheet` | Wire/coil → Create copper plate (verified lang/model; Create plate tag) |
| `sgjourney:trinium_ingot` / `raw_trinium` / `trinium_nugget` / `trinium_rod` | **delete with trinium ore**; only gate-adjacent `trinium_iris` remapped to `betterend:thallasium_ingot` (End-tier, verified) | Trinium is SJ's late/End-tier magic metal; BetterEnd thallasium is the End-tier metal analogue. Do not use for first gate (End-gated) |
| `#c:ingots/bronze` (bronze_iris) | `create:zinc_ingot` (unique vs other iris keys) | Tag is empty in pack (no bronze ingot); zinc is Create's basic ingot (verified); rename pass can relabel |
| `#c:ingots/steel` (steel_iris) | `galosphere:palladium_ingot` | Tag empty in pack; Galosphere palladium is the verified mid-late underground metal (ore smelt/blast recipes verified) |
| `sgjourney:raw_naquadah`, `raw_naquadria`, `raw_trinium`, ores/blocks/ingots/nuggets/rods/mixtures/alloys/pure/refined blocks | **delete with removed content** (non-gate; §4) | No remaining gate recipe references these after §3 |

Pack-id spot-check summary: `create:brass_ingot`, `create:brass_nugget`, `create:brass_sheet`,
`create:andesite_alloy`, `create:zinc_ingot`, `create:copper_sheet`, `create:polished_rose_quartz`,
`create:rose_quartz` ✓; `aether:ambrosium_shard`, `aether:zanite_gemstone`, `aether:aerogel` ✓;
`betterend:thallasium_ingot`, `betterend:terminite_ingot`, `betterend:aeternium_ingot`,
`betterend:amber_gem` ✓; `galosphere:palladium_ingot`, `galosphere:allurite_shard` ✓;
`galosphere:silver_ingot` ✗, `galosphere:sterling_ingot` ✗.

---

## 3. Proposed final recipes (gate parts only)

All shaped recipes are 3x3 unless noted. `show_notification` default. Nothing below uses a custom
naquadah tag; direct ids only (avoids empty-tag breakage when strip removes naquadah items).
Fork namespace rewrite (`sgjourney:` → fork id) is handled by the rename mapper; recipe `type`
strings for custom serializers (`sgjourney:crystallizing`, `sgjourney:advanced_crystallizing`,
`sgjourney:nbt_retaining_shaped_recipe`) must be rewritten with it.

### 3.1 Core gate + DHD + crystal chain

| Output (yield) | Pattern | Ingredients per craft |
|---|---|---|
| `classic_stargate_ring_block` (**2**) | `ABA/BQB/ABA` | A=`minecraft:iron_ingot` ×4, B=`create:brass_ingot` ×4, Q=`create:polished_rose_quartz` ×1 → 2 blocks |
| `classic_stargate_chevron_block` (1) | `ABA/BMB/ABA` | A=`minecraft:iron_ingot` ×4, B=`create:brass_ingot` ×4, M=`sgjourney:materialization_crystal` ×1 |
| `classic_stargate_base_block` (1) | `AGA/BTB/ADA` | A=`minecraft:iron_ingot` ×4, B=`create:brass_ingot` ×2, G=`communication_crystal`, T=`transfer_crystal`, D=`control_crystal` |
| `classic_dhd` (1) | `BBB/ZCZ/ZRZ` | B=`minecraft:stone_button` ×3, Z=`aether:zanite_gemstone` ×4, C=`communication_crystal`, R=`minecraft:redstone` |
| `crystal_base` (1) | ` A /ADA/ A ` | A=`aether:ambrosium_shard` ×4, D=`minecraft:diamond` ×1 (replaces old 4-diamond + pure_naq) |
| transfer crystallizing (1) | — | crystal_base 1 + redstone 1 + glowstone_dust 1 + **100 mB `minecraft:water`** (amounts 3→1) |
| communication crystallizing (1) | — | crystal_base 1 + quartz 1 + redstone 1 + 100 mB water |
| control crystallizing (1) | — | crystal_base 1 + diamond 1 + redstone 1 + 100 mB water |
| materialization crystallizing (1) | — | crystal_base 1 + ender_pearl 1 + redstone 1 + 100 mB water |
| energy crystallizing (1) | — | crystal_base 1 + redstone 1 + redstone 1 + 100 mB water (energy kept for DHD/rings, not first gate) |
| `crystallizer` (1, one-time) | `INI/BRB/IAI` | I=`aether:zanite_gemstone` ×4, N=`create:polished_rose_quartz` ×1, B=`minecraft:water_bucket` ×2, R=`reaction_chamber` ×1, A=`create:andesite_alloy` ×1 |
| `reaction_chamber` (1, one-time) | `INI/RHR/INI` | I=`aether:zanite_gemstone` ×4, N=`create:polished_rose_quartz` ×2, R=`minecraft:redstone` ×2, H=`minecraft:blaze_powder` ×1 |

Gate assembly stays 14 ring + 9 chevron + 1 base per classic gate. 7 ring-block crafts/gate
(yield 2 = exactly 14), 9 chevron crafts, 1 base craft.

### 3.2 First-gate-pair total cost (two classic gates + one `classic_dhd`)
Direct crafting-grid ingredients (not recursively decomposed):
- **Structure/DHD:** `create:brass_ingot` 132, `minecraft:iron_ingot` 136, `create:polished_rose_quartz` 14,
  `minecraft:stone_button` 3, `aether:zanite_gemstone` 4, `minecraft:redstone` 1 = **290 items**.
  (Brass = 66 copper + 66 zinc via Create heated mixing; PRQ = 14 quartz + 112 redstone + sandpaper.)
- **Crystals (25):** 18 materialization + 2 transfer + 3 communication + 2 control =
  `crystal_base` 25 (→ `aether:ambrosium_shard` 100 + `minecraft:diamond` 25) + `minecraft:diamond` 2 +
  `minecraft:ender_pearl` 18 + `minecraft:redstone` 25 + `minecraft:glowstone_dust` 2 +
  `minecraft:quartz` 3 = **175 items** + **2,500 mB `minecraft:water`**.
- **PAIR TOTAL: 465 direct items, 27 diamonds, 2,500 mB water** (redstone 26 direct; iron 136; brass 132;
  PRQ 14; ambrosium 100; quartz 3; glowstone 2; pearls 18; zanite 4; stone buttons 3).
- Raw-harvest equivalent (decomposing brass/PRQ): **~577 items** — 136 iron + 66 copper + 66 zinc +
  138 redstone + 17 quartz + 100 ambrosium + 27 diamonds + 4 zanite + 2 glowstone + 18 pearls +
  3 stone. Per gate: ~225 direct items / 13 diamonds; DHD ~15 direct items (crystal included).
- One-time crystal works excluded from pair consumables: `reaction_chamber` + `crystallizer` =
  8 zanite + 3 PRQ + 2 water buckets + 1 andesite alloy + 2 redstone + 1 blaze powder = 17 items
  (plus water source). All later crystals reuse this one crystallizer.

### 3.3 Positioning vs clean-room Doomgate v1 (tier decision)
`docs/SPEC-V1.md` §4 gives clean-room pair = **432 items / 28 diamonds** (216/gate including 1 Dialer;
the 414 figure in the brief is slightly stale). Proposed SJ fork pair = **465 direct items / 27 diamonds
(≈577 raw-harvest items)** — same tier, +7.6% direct items, −1 diamond, +~34% raw-harvest items.
**Recommended target: mid-game (diamond/Create-brass/Aether-ambrosium era), not early-mid iron/gold and
not late netherite/End.**
- Avoids End/BetterEnd/Galosphere for the first pair (only optional late iris uses thallasium/palladium);
  reachable in Overworld + Aether + early/mid Create.
- Requires Aether ambrosium/zanite (100 + 4) and Create brass/PRQ (132 brass + 14 PRQ + 25 crystal_base /
  2,500 mB water crystal works), so the 20-player hard server gets a cooperative mid-game goal instead of either a
  trivial iron/gold teleporter or an End-locked luxury. At 20 players pooling resources, 465 items /
  27 diamonds is ~1–2 mining sessions plus an Aether trip and a Create line.
- Gate pair is comparable to clean-room v1, preserving the clean-room balance promise while making SJ's
  24-block multiblock + 25-crystal chain the cost driver; extra gates cost ~225 items / 13 diamonds, so
  the server can fund multiple gates without obsoleting Sable/Create airships and IP travel.

### 3.4 Optional gate parts (iris / transport rings / other DHDs / controllers)

**Irises** — `stargate_shielding_ring` (1): `NIN/IRI/NIN` = 4 `minecraft:iron_ingot`,
4 `create:brass_nugget`, 1 `minecraft:redstone`. Iris pattern unchanged `III/ISI/III` (8 I + 1 ring);
ingredient I per variant (all 11 keys distinct → no intra-SJ recipe conflict):

| Iris | I ingredient (8) | Notes |
|---|---|---|
| copper / iron / golden / diamond / netherite | unchanged vanilla copper / iron / gold / diamond / netherite | keep as-is |
| bronze | `create:zinc_ingot` | old `#c:ingots/bronze` tag empty in pack |
| steel | `galosphere:palladium_ingot` | old `#c:ingots/steel` tag empty in pack; mid-late caving tier |
| naquadah | `aether:zanite_gemstone` | renamed by rename pass |
| naquadah_copper | `create:brass_ingot` | |
| naquadah_iron | `create:andesite_alloy` | |
| trinium | `betterend:thallasium_ingot` | End-tier late optional (not first pair) |

Iris is optional per gate; e.g. iron iris adds 8 iron + shielding ring (≈13 iron/brass-nugget items
+1 redstone) — cheap defense; diamond iris is 8 diamonds + ring, intentionally below gate cost.

**Transport rings (gate-network convenience, not first pair):**
- `matter_projector` (yield 8): `AIA/RMR/NIN` = A=`create:andesite_alloy` ×2, I=`aether:zanite_gemstone` ×2,
  N=`create:brass_sheet` ×2, R=`minecraft:redstone` ×2, M=`materialization_crystal` ×1.
- `goauld_transport_ring`: 4 `aether:zanite_gemstone` + 4 matter_projector. `ancient_transport_ring`:
  4 `create:andesite_alloy` + 4 matter_projector.
- `*_transport_rings` blocks `TTT/TNT/EOC`: 5 of the matching single ring + 1 matching metal
  (`zanite` / `andesite_alloy`) + energy + control + communication crystal.
- `goauld_ring_panel` / `goauld_ring_remote` unchanged (vanilla gold/lapis/emerald/terracotta +
  comm/control crystals) — kept as ring controllers.

**Other DHDs (keep patterns, remapped ingredients):**
- `milky_way_dhd`: `BRB/ICI/NXN` = 2 stone_button + 1 redstone + 2 `aether:zanite_gemstone` +
  2 `create:polished_rose_quartz` + communication + control crystal.
- `pegasus_dhd`: same with lapis 1, advanced_communication + advanced_control crystals (late tier).
- `universe_dhd`: same with quartz 1, comm + control.
- `andromeda_dhd`: 2 stone_button + 1 emerald + 2 `create:brass_ingot` + 2 `create:polished_rose_quartz`
  + comm + control.

**Interfaces / controllers (keep, remapped):**
- `basic_interface` unchanged: `GII/RCC/GII` = 2 gold + 4 iron + 2 copper + 1 redstone.
- `crystal_adapter` / `advanced_crystal_adapter`: ` CS/NTR/WN ` = control/adv-control crystal +
  `create:copper_sheet` (W) ×1 + `aether:zanite_gemstone` (N) ×2 + redstone_torch + repeater + comparator.
- `crystal_interface`: 2 comm + 4 `aether:zanite_gemstone` + crystal_adapter + basic_interface +
  energy_crystal. `advanced_crystal_interface`: 2 advanced_crystal_adapter + 4
  `create:polished_rose_quartz` + adv comm + crystal_interface + adv energy.
- `pda`: 4 `create:andesite_alloy` + 2 `aether:zanite_gemstone` + glass_pane + adv control + adv comm.
  `call_forwarding_device`: 4 `create:brass_ingot` + 2 redstone + adv control.
  `pocket_crystal_computer`: 6 `create:brass_ingot` + glass_pane + crystal_adapter + redstone.
  `gdo` / `transceiver` unchanged (no naq ingredients).
- `advanced_crystal_base`: ` DN/BDC/ DN` = 3 `aether:ambrosium_shard` + 2 `minecraft:diamond` +
  1 `minecraft:water_bucket` + 1 `crystal_base`. Advanced crystallizing: keep 1/1 amounts + 100 mB
  `minecraft:lava` (was heavy liquid naquadah); upgrade/variant crystals: substitute naq tags/fluids
  per §2 and keep late-tier costs (16 alloy / 9 gem etc), not required for pair.

---

## 4. Non-gate SJ recipes referencing removed content (list + disposition)

Total recipe JSONs **568** = 72 gate/gate-adjacent kept+remapped (§3) + **455 non-gate removed-content
recipes** + 41 unrelated non-naq kept. (If strip removes `golden_idol`, add `archeology_table.json`
→ 456; `reaction_chamber_from_fusion_core.json` stays if `fusion_core` stays.)

**Disposition: DELETE with content in strip phase** (strip-map agent owns mechanics; no balancing needed).
Breakdown of the 455:
- **446 recipes whose JSON references `naquadah`/`naquadria`/`trinium`**:
  - 346 building blocks: `recipe/building/naquadah/**` (27), `building/naquadah_iron/**` (27),
    `building/naquadah_copper/**` (265), `building/trinium/**` (27) — includes stairs/slabs/pillars/
    cut/polished/smooth/chiseled + waxed variants.
  - 45 material processing/ores/ingots: `raw_naquadah_block`, `raw_naquadah_from_raw_naquadah_block`,
    `raw_naquadria_block`, `raw_naquadria_from_raw_naquadria_block`, `raw_trinium_block`,
    `raw_trinium_from_raw_trinium_block`, `pure_naquadah_block`, `pure_naquadah_from_pure_naquadah_block`,
    `naquadah_from_blasting`, `refined_naquadah_from_blasting`, `naquadah_ingot_from_*` (4),
    `naquadah_nugget`, `naquadah_rod`, `naquadah_wire`, `naquadah_iron_mixture`,
    `naquadah_iron_alloy_from_*` (4), `naquadah_iron_nugget`, `naquadah_iron_rod`,
    `naquadah_copper_mixture`, `naquadah_copper_alloy_from_*` (4), `naquadah_copper_nugget`,
    `naquadah_copper_rod`, `trinium_ingot_from_*` (9), `trinium_nugget`, `trinium_rod`,
    `naquadah_heavy_liquidizing/heavy_liquid_naquadah_from_pure_naquadah`,
    `naquadah_liquidizing/liquid_naquadah_from_raw_naquadah`.
  - 20 tools/armor/gravers: 10 `naquadah_*` (sword/pickaxe/axe/shovel/hoe/helmet/chestplate/leggings/boots/graver)
    + 10 `trinium_*` (sword/pickaxe/axe/shovel/hoe/helmet/chestplate/leggings/boots/graver).
  - 15 power tech: `naquadah_generator_core/mark_i/mark_ii`, `naquadah_fuel_rod` (+refill),
    `naquadah_power_cell`, `naquadah_liquidizer`, `heavy_naquadah_liquidizer`, `small/medium/large_naquadah_cable`,
    `zpm_holder/hub/plug/port`.
  - 12 lamps: `naquadah_copper_lamp`, exposed/weathered/oxidized/waxed variants + honeycomb waxing recipes.
  - 3 mobs/food: `matok`, `syringe`, `vial`.
  - 1 misc biotech: `ancient_gene_detector`.
  - 4 other: `jaffa_staff_head`, `temp_kara_kesh`, `plasma_converter`, `trinium_arrow` (weapons/tech/ammo).
- **9 non-naq recipes referencing removed mobs/armor/weapons** (no naq string in JSON):
  `cooked_goauld`, `cooked_goauld_from_campfire_cooking`, `cooked_goauld_from_smoking`,
  `bone_meal_from_goauld_fossil`, `system_lord_boots/chestplate/helmet/leggings`, `kara_kesh`.
- **Unrelated kept (41)**: `concrete/*` (16), sandstone/red-sandstone cartouche/glyphs/switches/symbols
  (14), `charcoal_stick`, `paper_from_symbol_paper`, `fire_pit`, 6 vanilla gravers
  (`wooden/stone/iron/golden/diamond/netherite`), `goauld_ring_panel`, `goauld_ring_remote`,
  `reaction_chamber_from_fusion_core`, `archeology_table` (conditional on `golden_idol`).
  Note: `waxed_*_universe_stargate_bearing_from_honeycomb` (4) are kept in the 72 gate set.

---

## 5. Balance risks

1. **EMI/JEI discoverability (top risk).** Pack has `emi-1.1.24+1.21.1+neoforge.jar` not JEI. SJ ships
   JEI categories for `sgjourney:crystallizing`, but pack players use EMI; custom crystallizing recipes
   (and the new `minecraft:water` input) may not show in EMI. Patchouli entries `making_stargates.json`,
   `dhds.json`, `naquadah.json`, `iris.json` are all `"text": "TODO"`. ⇒ Before release, verify EMI
   display of crystallizing recipes (or add an EMI plugin/recipe dump); replace the TODO Patchouli pages
   with the new chain (crystal_base + water + gate 14/9/1 pattern). Otherwise players can craft nothing.
2. **Recipe/id drift / missing pack ids.** `galosphere:silver_ingot` / `sterling_ingot` are absent from
   Galosphere 1.5.5 despite Create compat files in `world_datapacks/zzz_fix_tags.zip`; do not use them.
   `#c:ingots/bronze`/`steel` are empty in the pack; §3 remaps them. Every proposed id is spot-checked in
   its jar (lang+model+recipe). All `#sgjourney:naquadah*` tags must be retired or rewritten; proposed
   recipes use direct ids.
3. **Recipe conflicts.** Canonical scan of all shaped recipes in the 159 pack jars + loose/zip datapacks
   (`world-datapacks`, `world_datapacks`, `global_packs`; 254 loose + zip recipes including
   `ancient_aether_recipes_fix`, extras, `zzz_fix_tags`) against every proposed §3 pattern found
   **0 exact conflicts**. Proposed recipes include non-pack items in chevron/base/DHD/crystallizer;
   crystal_base/reaction/ring use unique pack-only patterns (verified against all jars). Avoid remapping
   two irises to the same 8-item ingredient (same `III/ISI/III` pattern would be ambiguous): §3 gives all
   11 irises distinct ingredients. Also check datapack additions after any pack update.
4. **Dupes / material overlap.** No naquadah dupes exist in pack; closest overlaps are
   `create:polished_rose_quartz` vs vanilla quartz/amethyst (only Create recipe; 8 redstone+quartz),
   `aether:ambrosium_shard`/`zanite_gemstone` (Aether minable/smeltable), `create:brass_ingot` (heated
   mixing; automate-able with Create, so marginal cost after first pair collapses — acceptable for
   20-player server, but extra gates are cheap once brass/ambrosium farms exist; 225 items/gate).
   Galosphere `allurite`/`lumiere`/`palladium` and BetterEnd metals are distinct tiers; only optional
   trinium/steel irises use BetterEnd/Galosphere so first gate is not End-locked.
5. **Crystal-works gatekeeping.** 25 crystal_base + 2,500 mB water and a one-time crystallizer
   (needs blaze powder + reaction chamber) are a hidden single point of failure. Recipe `crystallizer`
   itself was naq-gated in SJ; §3 remaps it. If a player lacks blaze powder they cannot make crystals
   even with all gate blocks; consider documenting reaction_chamber (blaze powder) in Patchouli/EMI.
6. **Datagen verdict (important for builder):** recipes are **hand-authored static JSON, NOT datagen**.
   `java/net/povstalec/sgjourney/common/datagen/DataGeneration.java` only registers
   `WorldGenProvider` (`generator.addProvider(event.includeServer(), new WorldGenProvider(...))`); there is
   no `RecipeProvider`. All 568 files live under `src/main/resources/data/sgjourney/recipe/`. Edit them
   directly (or add a data-pack override); do not look for a recipe generator. If fork changes mod id,
   update result ids, tag ids and custom recipe `type` strings (`sgjourney:crystallizing`,
   `sgjourney:advanced_crystallizing`, `sgjourney:nbt_retaining_shaped_recipe`) in JSON.

---

## 6. Quick implementation delta checklist (outputs owned by builder/strip/rename mappers)
- Rewrite patterns/keys/counts in `classic_stargate_{ring,chevron,base}_block.json`, `classic_dhd.json`,
  `crystal_base.json`, `crystallizer.json`, `reaction_chamber.json`, `matter_projector.json`,
  `stargate_shielding_ring.json` and the 5 basic `crystallizing/{transfer,communication,control,materialization,energy}_crystal.json`
  recipes exactly as §3; ring block `"count": 2`; basic crystallizing primary/secondary `"amount": 1`
  and `"input_fluid": {"id":"minecraft:water","amount":100}`.
- Rewrite remaining gate/controller/optional recipes per §3.4/§2; delete the 455 recipes in §4.
- Decorative/renamed ids and recipe result ids follow rename mapper; do not add naq/trinium back.
- Verify in-game: `crystallizer` water input works (fuel/fluid handler), EMI displays crystallizing
  recipes, and no missing-item errors in pack with SJ fork loaded (server has 162 mods; no SJ currently).
