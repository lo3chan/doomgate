# Adversarial review: `docs/SJ-BALANCE.md` (477c607)

Reviewer: Hy (`hy4.1-flash`). Scope: verification only; `doomgate-sj` untouched.
Evidence: `stargate-lab/StargateJourney` (568 recipe JSONs + Java), `stargate-lab/aeroscapes-server/mods` (159 jars, materialized), `world-datapacks`/`world_datapacks`/`global_packs`, `docs/SPEC-V1.md`.

**Verdict: PASS (no blockers).** Core arithmetic, item existence, datagen verdict, and conflict-scan scope hold up. Three minor factual slips (<1% each), one editorial typo, and one real implementation risk (EMI) noted below.

---

## 1. Current-cost arithmetic (PASS, 0.57% overcount from crystal-input split)

Classic gate blocks: only `classic_stargate_{ring,chevron,base}_block` are craftable gate blocks (no `classic_stargate`/`milky_way_stargate` single-item recipes); other variants come from upgrade/variant crystals. `making_stargates.json` multiblock confirms **14 ring + 9 chevron + 1 base**, 24 cells. All three item ids and their recipes exist with the naquadah counts claimed.

| Recipe (raw JSON) | Per craft | × qty/gate | Subtotal |
|---|---|---|---|
| `classic_stargate_ring_block` `AAA/NNN/AAA` | 6 `A`(#naquadah_iron_alloy) + 3 `N`(#refined_naquadah) | 14 | 84 alloy + 42 refined |
| `classic_stargate_chevron_block` `ATA/NEN/ARA` | 4 alloy + 2 refined + 1 each transfer/materialization/energy crystal | 9 | 36 alloy + 18 refined + 9+9+9 crystals |
| `classic_stargate_base_block` `AGA/NTN/ADA` | 4 alloy + 2 refined + 1 each transfer/communication/control crystal | 1 | 4 alloy + 2 refined + 1+1+1 crystals |

Reconciliation from raw files:
- `naquadah_iron_mixture.json`: 1 raw_iron + 3 raw_naquadah → **count 4** mixture; `naquadah_iron_alloy_from_blasting.json`: 1 mixture → 1 alloy. So 124 alloy = 124 mixture = 31 batches = **31 raw iron + 93 raw naq** ✓.
- `raw_naquadah_block.json`: 9 raw naq → 1 block; `refined_naquadah_from_blasting.json`: 1 block → 1 refined. So 62 refined = **558 raw naq** ✓.
- 30 crystals/gate (9 energy, 10 transfer, 9 materialization, 1 comm, 1 control). `crystal_base.json` = 4 `#crafting_crystal` (`minecraft:diamond` or rare `unity_shard`) + 1 `pure_naquadah` → **120 diamonds + 30 pure** ✓.
- `crystallizing/*.json` (100 mB `liquid_naquadah` each; `liquid_naquadah_from_raw_naquadah.json` = 1 raw naq + 100 mB lava): **30 raw naq + 3,000 mB lava** ✓.
- Crystal secondary/primary inputs (exact from JSON): 9 transfer = 27 redstone + **27 glowstone_dust**; 9 energy = **54 redstone** (3+3 redstone); 9 materialization = 27 ender_pearl + 27 redstone; 1 comm = 3 quartz + 3 redstone; 1 control = 3 diamond + 3 redstone ⇒ **114 redstone, 27 glowstone, 27 ender_pearl, 3 diamond, 3 quartz** (analyst wrote 117 redstone + 30 glowstone: +3 each, offsetting to the same 141 total; **0.58% error**).

Per-gate correct total = 681 raw naq + 30 pure + 31 iron + 123 diamond + 114 redstone + 27 glowstone + 27 pearl + 3 quartz = **1,036 solid** (analyst 1,042).
`classic_dhd.json` `BBB/ICI/IRI`: 3 stone_button + 4 naquadah_ingot (=4 raw naq) + 1 redstone + 1 comm crystal (=4 diamond + 1 pure + 1 raw naq + 3 quartz + 3 redstone + 100 mB lava) ✓.
Pair + DHD = **1,367 raw naq + 61 pure + 62 iron + 250 diamond + 232 redstone + 54 glowstone + 54 pearl + 9 quartz + 3 stone_button = 2,092 solid + 6,100 mB lava** (analyst 2,104: +12, **0.57%**). Naq-family 1,428 ✓, diamonds 250 ✓. No error >5%.

## 2. Substitution existence (PASS — zero missing proposed ids)

Full `ns:id` sweep of `SJ-BALANCE.md` against `en_us.json` lang keys and recipe references in all 159 jars: 20/20 non-vanilla cited ids exist; the only absent id is `galosphere:sterling_ingot`, which the analyst explicitly rejects. Specifically:
- `create:brass_ingot` ✓ (create-1.21.1-6.0.10.jar), `create:polished_rose_quartz` ✓, `create:brass_nugget`/`brass_sheet`/`andesite_alloy`/`zinc_ingot`/`copper_sheet` ✓
- `aether:ambrosium_shard` ✓, `aether:zanite_gemstone` ✓ (aether-1.21.1-1.5.10-neoforge.jar); smelting/blasting 1:1 from their ores ✓
- `betterend:thallasium_ingot` ✓ (BetterEnd-21.0.45.jar)
- `galosphere:palladium_ingot` ✓ (Galosphere-1.21.1-1.5.5-NeoForge.jar)
- `minecraft:water` / `water_bucket` ✓ trivial; also verified `CrystallizerEntity.isDesiredInputFluid()` derives valid fluids from `recipe.getInputFluid()` — **water works dynamically** (no hardcoded liquid_naquadah check).
- Galosphere silver absence **confirmed**: no `item.galosphere.silver_ingot`, no `item.galosphere.sterling_ingot`, no silver item model/recipe; only `item.galosphere.silverfish`, smithing-template lang strings, config keys, and `world_datapacks/zzz_fix_tags.zip` compat. Silver correctly excluded.

**Substitution existence failures: none.**

## 3. Proposed-cost arithmetic (PASS — exact)

All §3.1 patterns are 3x3 (≤3x3); ring yields 2.
- 14 rings/gate = 7 crafts × (4 iron + 4 brass + 1 PRQ) = 28 Fe + 28 brass + 7 PRQ/gate → ×2 = 56 Fe + 56 brass + 14 PRQ.
- 9 chevrons/gate = 9 × (4 Fe + 4 brass + 1 mat crystal) → ×2 = 72 Fe + 72 brass + 18 mat.
- 1 base/gate = (4 Fe + 2 brass + 1 T + 1 G + 1 D) → ×2 = 8 Fe + 4 brass + 2 each T/G/D.
- 1 `classic_dhd` `BBB/ZCZ/ZRZ` = 3 stone_button + 4 zanite + 1 G + 1 redstone.
- Structure/DHD = 136 Fe + 132 brass + 14 PRQ + 3 button + 4 zanite + 1 redstone = **290** ✓ (brass 132 = 66 Cu + 66 Zn via heated mixing 1+1→2; PRQ = 1 rose_quartz = 8 redstone + 1 quartz, so 14 PRQ = 112 redstone + 14 quartz).
- Crystals: 18 mat + 2 T + 3 G (2 base + 1 DHD) + 2 D = **25**; 25 `crystal_base` ` A /ADA/ A ` = 100 ambrosium + 25 diamond; crystallizing 1+1 each = 18 pearl + 25 redstone + 2 glowstone + 3 quartz + 2 diamond ⇒ **175** + 2,500 mB water ✓.
- **PAIR = 465 direct items, 27 diamonds** ✓; raw-harvest ~577 ✓ (136 Fe + 66 Cu + 66 Zn + 138 redstone + 17 quartz + 100 ambrosium + 27 diamond + 4 zanite + 2 glowstone + 18 pearl + 3 stone). One-time `reaction_chamber` (4 zanite + 2 PRQ + 2 redstone + 1 blaze) + `crystallizer` (4 zanite + 1 PRQ + 2 water_bucket + 1 reaction_chamber + 1 andesite_alloy) = **17 decomposed / 18 direct ingredients** (analyst counts 17, omitting the intermediate `reaction_chamber` slot — cosmetic). §3.3 "25 mB water crystal works" is a typo for 25 crystal_base / 2,500 mB water (already fixed in the working copy).

## 4. Datagen verdict (CONFIRMED)

`grep` over all SJ Java finds only `common/datagen/DataGeneration.java`, registering **only `WorldGenProvider`** on `GatherDataEvent`; no `RecipeProvider` or recipe builders anywhere in `src` (including `common/data`). `find data/sgjourney/recipe -name '*.json' | wc -l` = **568** ✓ (180 top-level + 388 in subdirs; `ls` alone shows 186 entries because of 6 subdirectories). Static JSON edits are correct; custom `sgjourney:crystallizing` / `advanced_crystallizing` / `nbt_retaining_shaped_recipe` type strings must follow the fork modid.

## 5. Conflict-scan trust (CONFIRMED for jar scope, with caveat)

Independent scan of **5,930 shaped recipes across all 159 mod jars + loose/zip datapacks** (`world-datapacks`, `world_datapacks`, `global_packs`) against 9 proposed §3 patterns: **0 exact ingredient-grid matches** — mod-jar recipe space *was* covered (not just datapacks). Spot-checks:
- `crystal_base` ` A /ADA/ A ` shape-matches Create's `propeller`, `gearbox`, `chain_conveyor`, `empty_blaze_burner`, etc. — all use Create kinetic parts/iron plates, disjoint from `ambrosium_shard`/`diamond` ⇒ no ambiguity.
- `classic_dhd` `BBB/ZCZ/ZRZ` shape-matches Aether's `skyroot_piston` (`c:ingots/iron`, `aether:planks_crafting`, cobblestone, `c:dusts/redstone`) and Terralith/BetterNether piston variants — disjoint from `stone_button`/`zanite`/communication_crystal except redstone in one slot ⇒ no ambiguity.
- Note: `doomgate-1.21.1-1.0.0.jar` (clean-room v1) is in the pack with `gate_block` `ISI/SDS/ISI` (same *shape* as proposed ring) using iron/stone_bricks/diamond; no ingredient overlap with iron/brass/PRQ. Shape-equivalence is not a Minecraft crafting conflict, but EMI may display both under the same pattern silhouette; caveat that pack updates can add new overlapping recipes, and the scan covered shaped recipes only (not `create:mixing`/`sandpaper_polishing`/custom crystallizing collisions, which use distinct recipe types).

## 6. Tier justification (AGREE mid-game)

27 diamonds / 465 direct items sits between clean-room Doomgate v1 (`SPEC-V1.md` §4: 432 items / 28 diamonds) and late-game: +7.6% direct items, −1 diamond, +34% raw-harvest. No End/BetterEnd/Galosphere dependency for the first pair (thallasium and palladium only on optional late irises).
- Create brass path is genuinely early-mid: `create:zinc_ore`/`deepslate_zinc_ore` worldgen + copper, heated mixing 1+1→2; PRQ is 8 redstone + quartz + sandpaper.
- Aether entry is Nether-adjacent rather than pure early: frame is `#aether:aether_portal_blocks` = `minecraft:glowstone` + water bucket (or a ruined portal), plus IP compat templates; ambrosium/zanite are 1:1 ore smelts/blasts and 100 ambrosium + 4 zanite needs a real Aether mining trip. That is squarely mid-game on a 20-player hard server with Create Aeronautics/Sable airships and elytra travel available — cooperative without trivializing flight-based exploration, and extra gates (~225 items / 13 diamond) stay affordable once Create lines exist.

## Biggest risk

Not arithmetic or item ids: **EMI/JEI discoverability.** SJ ships only `SGJourneyJEIPlugin` (JEI), while aeroscapes has EMI (`emi-1.1.24+1.21.1+neoforge.jar`) and no JEI, and all key Patchouli pages (`making_stargates`, `dhds`, `naquadah`, `iris`) are `"text": "TODO"`. Without an EMI plugin/recipe-category support or replacement guide, players cannot discover the water-based crystallizing chain — an implementation blocker even though the design itself is sound.
