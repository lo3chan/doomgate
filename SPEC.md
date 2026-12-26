# Doomgate — SPEC v1 (RATIFIED by orchestrator)

> Ratified: geometry = Hy 60-cell annulus (51 ring + 9 rune locksockets, 11x11, master (0,-5)); recipes = Hy shaped, vanilla ids only (207 items/gate; §4 corrected wave 8a: chevron pattern holds 3 redstone); addressing = DS FNV-1a 36 runes + PoO; teleport = merged swept crossing. IP API claims in §10.2 were subsequently VERIFIED against the NeoForge 6.0.7 source in docs/IP-API-SPIKE.md (setters-only fields, Portal.ENTITY_TYPE.create(), createReversePortal inert until addGlobalPortal + chunk loader, chunk-loader removal by reference). Wave-2 review (docs/REVIEW-wave2.md) + config fix wave apply. Original v0 kept in git history (4d0a690).

> Status: **draft for orchestrator ratification**. Do not edit `SPEC.md` (v0 remains the
> orchestrator's record). This document supersedes the mechanics of `SPEC.md` v0 and resolves
> every conflict between `docs/BRAINSTORM-deepseek.md` (DS), `docs/BRAINSTORM-hy41.md` (Hy),
> `docs/REVIEW-hy41-factcheck.md` (FC), `docs/THEME.md` (authoritative for names/palette/flavor),
> and `docs/REFERENCES.md`.
> Identity: **Doomgate**, modid `doomgate`, package `io.github.lo3chan.doomgate`,
> MC **1.21.1**, NeoForge **≥21.1.248** (currently pinned `21.1.248`), Java **21**,
> ModDevGradle **2.0.106**. All player-facing strings and registry names come from `docs/THEME.md`.

---

# STEP 1 — Conflict table and resolutions

| # | Topic | DeepSeek (DS) | Hy4.1 (Hy) | Fact-check / SPEC v0 / THEME | **RESOLUTION** | One-line rationale |
|---|---|---|---|---|---|---|
| 1 | **Ring geometry** | 1-thick circle `round(hypot(u,v))==4`: 32 ring + 9 sockets = 41 cells, 9×9 bbox, aperture 37 cells (7×7), master `(0,-4)` | Annulus `3.5 < hypot(u,v) <= 5.5`: 60 band cells = 51 `gate_block` + 9 `chevron_block` replacing cells, 11×11 bbox, aperture 37 cells (7×7), master `(0,-5)` | FC rows 8–11 CONFIRM 60 band cells, 9 distinct in-band sockets, 37-cell aperture, and that Hy's "60 + 9" double-counts (must be 51+9). THEME.md §1 explicitly names the **"60-cell vertical band (51 ring blocks + 9 locksockets replacing cells)"** and "heavy, engineered, crown-like silhouette" | **HY: 60-cell annulus (51 ring + 9 locksockets), 11×11, aperture radius 3.5, master `(0,-5)`.** Exact formulas for BOTH candidates and winner's hardcoded offsets in §2.2 | THEME.md already commits to the 60-cell band, the thicker crown silhouette fits the Doom theme, 9 sockets sit cleanly inside the band, and the aperture/travel diameter is identical to DS (7 blocks) so gameplay cost of the extra ring bulk is only 8 iron + 2 diamond over DS at final recipes — worth it for buildability (ghost preview) and looks |
| 2 | **Recipes & totals** | 8 diamond + 50 iron + 9 emerald + 11 gold + 4 redstone + 4 stone_brick + 1 comparator + 1 ender_pearl per gate (~100?) | 100 iron / 70 stone_bricks / 16 diamond / 38 redstone / 10 ender_pearl per gate; 200/140/32/76/20 per pair (234/468 items) | FC row 16: `minecraft:redstone` (NOT `redstone_dust`), `minecraft:writable_book` (NOT `book_and_quill`). FC rows 11–12: 51+9 not 60+9; Hy's item totals are 234/468 (chevron column 90 not 50). THEME.md §4: **"Do not add an emerald ingredient"**; recipes are `iron_ingot`, `stone_bricks`, `diamond`, `redstone`, `ender_pearl` (+ `iron_bars` for stretch iris) | **HY's shaped recipes with corrected ids and 51+9 counts; DROP emerald/gold/comparator entirely.** Final: **92 iron + 62 stone_bricks + 14 diamond + 29 redstone + 10 ender_pearl = 207 items per gate; 184/124/28/58/20 = 414 items per pair.** (38/216 in earlier draft was an arithmetic error: chevron pattern `IRI/RER/ISI` holds 3 redstone/craft.) Exact yield/id table in §4 | THEME forbids emerald as an ingredient, DS's gold/emerald/comparator palette violates that rule, and Hy's recipes are pre-Nether viable with the corrected 51+9 cell count (removing 2 redundant `gate_block` crafts = −18 items/gate vs FC's 234) |
| 3 | **Addressing** | FNV-1a over `(dim ns, dim path, exact center x/y/z)` → `java.util.Random` → 6 **distinct** runes in 1..36 + PoO `0` last; 36P6 ≈ 1.402e9 | SplitMix64 with 128-block-cell quantization `floor(x/128), floor(z/128)` + registration-order nonce; 6 base-36 digits (repeats allowed) + PoO glyph 35; 36⁶ ≈ 2.177e9 | FC row 14: birthday collision at 1e4 is **~2.30%** for Hy's 36⁶ (not <0.002%). FC row 15: Hy's 128-cell quantization + nonce makes "rebuild 1 block over" undefined/order-dependent. SPEC v0: 36-symbol alphabet + PoO, 7-symbol address | **DS FNV-1a over exact center + 6 distinct runes + PoO `0` last; alphabet 36 + PoO; collision ~3.50% at 10⁴ gates, 0.0356% at 10³, 50% at ~44.1k gates. Rebuild-1-block-over → deterministic new address, old unregistered.** Pseudocode in §5 | Exact-position deterministic seeding fixes FC row 15 (no cell quantization, no registration-order nonce) and distinctness matches the 7-distinct-rune Stargate convention; 3.5% at 10⁴ is harmless for a survival world (<1000 gates → <0.036%) |
| 4 | **IP bridge API** | `Portal.ENTITY_TYPE.create` (no `IPRegistry.PORTAL` in 6.0.7), protected fields → setters, `createReversePortal` bidirectional, `ChunkLoader` radius 2, `portalTag="doomgate"`, `removePortals(Predicate)`, `teleportable=false` until kawoosh | Two manual global portals, `R_s` frame-constrained rotation, tag `"doomgate:"+connUUID`, reconcile every 100t + startup, radius 2 loader | FC rows 3,5,23,17: setters required, `portalTag` public, `setPortalTransformation` accepts arbitrary quaternion, `addGlobalChunkLoader` exists; FC row 4 corrects `R_s` to `B_dst(-s)`; FC row 18: roll is NOT a problem for vertical 4-facing gates; FC row 7: rectangular 6×6 corners (r=4.24) exceed aperture | **DS API surface (all items marked `CONFIRMED-BY-DEEPSEEK` pending spike, checklist §10.2) + Hy's per-connUUID tagging/reconciliation + round portal of diameter 6.5 + frame-constrained proper yaw rotation.** Sequence in §10 | DS's 6.0.7 API details are concrete and setter-safe; Hy's per-connection tagging and periodic reconcile prevent orphan portals; round shape fixes FC row 7's aperture violation |
| 5 | **Fallback teleport** | `dPrev>0 && dCurr<=0` front-only, lateral ≤3.5, velocity mirror formula, `STEP_OUT=0.7`, `COOLDOWN=20t`, anti-suffocation scan | Swept segment `d0·d1<=0`, two-sided `s=sign(d1-d0)`, `t=d0/(d0-d1)`, aperture ≤3.25, `v'=R_s·v`, `STEP_OUT=1.25`, `COOLDOWN=20t` game time | FC row 22: IT's center-proximity test tunnels at high speed; SPEC v0 requires no dup/loss of partial crossings; FC row 4 fixes `R_s` algebra | **MERGED: Hy swept two-sided segment test + 3.25 aperture + proper frame rotation `R` (§9.2) + 1.25 outward exit + DS anti-suffocation scan + 20-tick game-time cooldown.** Full algorithm §9 | Swept two-sided crossing prevents elytra/projectile tunneling and back-entry failures; 1.25 exit + anti-suffocation scan prevents plane straddling and wall suffocation |
| 6 | **NeoForge floor & Maven coords** | Pin `neo_version >= 21.1.248` for SJ 0.6.56; `maven.modrinth:sgjourney:QSnNrjQ6` (version ID, not ambiguous `0.6.56`); IP `maven.modrinth:immersive-portals-neoforge:6.0.7` or `zf4Szzx2:6.0.7` | Not specified | Scaffold `gradle.properties` already has `neo_version=21.1.248`, `neo_version_range=[21.1.248,)`, `neoforge.mods.toml` `[21.1.248,)`; `build.gradle` already uses `HbBv6YVB` and `QSnNrjQ6` and builds green | **CONFIRM and keep `21.1.248` (no edit). Keep ID-form Maven coords in `build.gradle` (see §10.1 build notes).** | Already pinned and green; the numeric SJ version `0.6.56` is ambiguous across platforms so version-ID form is mandatory |

### 1.1 Other resolved divergences (learning mechanic, commands, rotation)

- **Address learning (§7.3):** both DS (§3.4) and Hy (§1) agree on **Dialer local readout + auto-record peer addresses on successful connection**. They diverge on discovery extras: DS cuts proximity auto-learn; Hy makes visit-based book primary plus a written-book backup. **Resolution:** keep the agreed core, add **proximity auto-learn** (within 8 blocks of a gate → commits its address to the per-world directory, no new item), and **CUT** the written-book inscription backup (if ever re-added, use vanilla `minecraft:writable_book`, never `minecraft:book_and_quill`). No anvil override, no address memorabilia item.
- **Exit rotation (§9.2, §10):** use the proper frame-constrained rotation `R = B_dst(-1)·B_src(+1)^T` (maps `n_A→−n_B`, `right_A→−right_B`, `up→up`, det=+1), which for vertical 4-facing gates reduces to a pure yaw; MC camera delta = `mcYawDeltaDegrees()=−yawDegrees(R)` (the `toYRot` difference shorthand is always 180° off — wave-6a-r erratum, §9.2). This satisfies FC row 4's corrected `−s·dstFwd`/`−s·dstRight` for both crossing sides and FC row 18's finding that vertical gates have no roll problem; reverse IP portal uses `R` conjugate via `createReversePortal`.
- **Commands:** **CUT from V1** (both brainstorms rank them #3 on the cut list; DHD GUI is primary). Optional op-only `/doomgate list` post-release; no command ever teleports coordinates.

---

# STEP 2 — Implementable specification

## 2. Goals, non-goals, vanilla+ checklist

### Goals
1. A **standalone** vanilla+ style mod on plain NeoForge 1.21.1: player-built Doomgate Rings, Doom Dialers, 7-rune addressing, green arcane-fire horizon, and travel.
2. Optional soft dep `immersive_portals_core` enables **bidirectional seamless travel** via invisible IP global portals; fallback instant teleport works with zero external mods.
3. Optional soft dep `sgjourney` (later wave) bridges SJ connections — isolation-mandatory, never required.
4. Zero custom ores, tools, weapons, armor, food, mobs, projectiles, or consumables; recipes 100% vanilla `minecraft:` items; pre-Nether survival viable.

### Non-goals
SJ planets/dimensions, naquadah, ships, races, quests, Fabric, copied Marvel/SJ/IP assets or text, anvil address overrides, custom glyph items, written-book address items, push-back grace hacks, creative teleport shortcuts that bypass a built ring.

### Vanilla+ checklist (must pass `RecipeIntegrityTest` + review)
- [ ] No `*_ore` block/item registration anywhere (grep-able).
- [ ] No sword/pickaxe/axe/shovel/hoe/armor/food/tool registration.
- [ ] Every recipe ingredient namespace is exactly `minecraft:`.
- [ ] Corrected ids: `minecraft:redstone` (NOT `redstone_dust`), `minecraft:writable_book` (NOT `book_and_quill`) if ever used.
- [ ] Registry surface = 4 blocks (`gate_block`, `chevron_block`, `dhd_block`, stretch `iris_block`) + their automatic block items, and **nothing else**. Horizon is BE + render state, **no `doomgate:horizon` block**. Zero custom entities.
- [ ] Works in survival: first gate ≈3–5 h; first pair (solo) ≈6–8 h; no Nether/End required (Overworld Endermen drop pearls).

## 3. Blocks, items, palette (from `docs/THEME.md`, verbatim)

| Registry id | Kind | Display name | Role |
|---|---|---|---|
| `doomgate:gate_block` | Block + auto block item | **Doomgate Ring Block** | Gunmetal ring segment; 51 placed in the 60-cell band |
| `doomgate:chevron_block` | Block + auto block item | **Rune Locksocket** | Replaces 9 ring-band cells; emerald-green rune core |
| `doomgate:dhd_block` | Block + auto block item | **Doom Dialer** | Pedestal console; GUI title "Doom Dialer" |
| `doomgate:iris_block` | Block + auto block item | **Doomgate Iris Block** | Stretch only; iron shutter in aperture |

Assembled structure = **Doomgate Ring**. Item `doomgate:iris_block` is the only stretch registry. All player-facing text via lang files (`Component.translatable`), imperious-monarch voice, zero Marvel proper nouns (only "Doomgate", "Doomgate Ring Block", "Doom Dialer" permitted uses of "Doom"; prose uses **the Monarch** / **his majesty**). Palette: gunmetal `#3A3E45`, trim `#23262B`, emerald glow `#2FD47A`, hot core `#9BFFC4`, horizon void `#0E3B32`, arcane teal-green `#19A882`, arcane-fire crest `#5FFFC0`, inner flash `#C4FFE8`, fault crimson `#C83232`, offline amber `#D08B2A`. Every horizon pixel must be green-dominant (`G > B > R`).

Advancements (5, verbatim names/descriptions in `THEME.md` §3): `first_segment`, `ring_crowned`, `first_dial`, `first_travel`, `two_gates`.

## 4. Recipes (FINAL, exact vanilla ids / counts / yields)

All shaped in a 3×3 crafting grid; `I`=`minecraft:iron_ingot`, `S`=`minecraft:stone_bricks`, `D`=`minecraft:diamond`, `R`=`minecraft:redstone`, `E`=`minecraft:ender_pearl`, `B`=`minecraft:iron_bars`.

| Output (yield) | Pattern | Ingredients per craft | Crafts per gate | Used / produced |
|---|---|---|---|---|
| `doomgate:gate_block` (**4**) | `I S I` / `S D S` / `I S I` | 4 `I` + 4 `S` + 1 `D` | **13** | 51 used, 52 produced (1 surplus) |
| `doomgate:chevron_block` (**1**) | `I R I` / `R E R` / `I S I` | 4 `I` + 3 `R` + 1 `E` + 1 `S` | **9** | 9 |
| `doomgate:dhd_block` (**1**) | `R D R` / `I E I` / `I S I` | 2 `R` + 1 `D` + 4 `I` + 1 `E` + 1 `S` | **1** | 1 |
| `doomgate:iris_block` (**2**, stretch) | `I B I` / `B R B` / `I B I` | 4 `I` + 4 `B` + 1 `R` | **19** | 37 used, 38 produced (1 surplus) |

**Per first gate** (51 ring + 9 locksockets + 1 Dialer, no iris; 23 crafting ops):

| Vanilla item | ring ×13 crafts | sockets ×9 | Dialer ×1 | **Total** |
|---|---:|---:|---:|---:|
| `minecraft:iron_ingot` | 52 | 36 | 4 | **92** (23 iron blocks) |
| `minecraft:stone_bricks` | 52 | 9 | 1 | **62** |
| `minecraft:diamond` | 13 | 0 | 1 | **14** |
| `minecraft:redstone` | 0 | 27 | 2 | **29** |
| `minecraft:ender_pearl` | 0 | 9 | 1 | **10** |
| **Total items** | 117 | 81 | 9 | **207** |

**Per pair (two gates, cold-start solo):** **184 iron + 124 stone_bricks + 28 diamond + 58 redstone + 20 ender_pearl = 414 items**.
**Iris add-on per gate:** +76 iron + 76 iron_bars + 19 redstone = +171 items (37 aperture cells).
Audit note: FC's 234/468 came from Hy's 60+9 double-count; 51+9 removes 2 `gate_block` crafts (−8 iron, −8 stone_bricks, −2 diamond = −18/gate) → 207/414 after wave-8a correction (chevron pattern holds 3 redstone, not 4). THEME.md §4 forbids emerald in recipes; emerald is purely the visual metaphor for the locksocket glow.

## 5. Geometry (exact, winner = Hy 60-cell annulus)

### 5.1 Shared frame (both candidates)
- Vertical plane, axis-aligned, facing `f ∈ {NORTH, SOUTH, EAST, WEST}` = direction the horizon **faces outward** (front side). All `gate_block` and `chevron_block` in the ring must share the same `FACING` blockstate or detection fails.
- Unit vectors: normal `n = f.getNormal()` (as Vec3), `right = f.getClockWise()` horizontal step, `up = (0,1,0)`.
- Local integer offsets `(u,v)` (u along `right`, v along `up`) map to world block positions: `blockPos(u,v) = C_block + right*u + up*v`; world center `C = C_block + (0.5,0.5,0.5)`.
- **Master block** = bottom-center band cell `(0,-5)` for the chosen geometry; `GateBlockEntity` lives there; `C_block = master + (0,+5,0)`.
- Both candidates use aperture radius **3.5** (37 cells, 7-wide × 7-tall circular opening, row widths 3,5,7,7,7,5,3), so portal/travel diameter is 7 blocks in either candidate.

### 5.2 Exact offset formulas for BOTH candidates (implementable either way)
```
Candidate A (DeepSeek):
  RING_A   = { (u,v) ∈ Z² : Math.round(Math.hypot(u,v)) == 4 }  // 3.5 <= hypot < 4.5; 32 cells, u,v ∈ [-4,4]
  APERTURE = { (u,v) ∈ Z² : Math.round(Math.hypot(u,v)) <= 3 }  // 37 cells, u,v ∈ [-3,3]
  MASTER   = (0,-4); C_block = master + (0,+4,0)
  SOCKETS_A(k) = nearest ring cell to θ_k = 90° − 40°·k (truncation-toward-zero of 4·(cos θ, sin θ)):
    (0,4),(2,3),(4,1),(3,-2),(1,-4),(-1,-4),(-3,-2),(-4,1),(-2,3)

Candidate B (Hy — CHOSEN):
  BAND_B   = { (u,v) ∈ Z² : 3.5 < Math.hypot(u,v) <= 5.5 }     // 60 cells, u,v ∈ [-5,5]
  APERTURE = { (u,v) ∈ Z² : Math.hypot(u,v) <= 3.5 }           // 37 cells, u,v ∈ [-3,3]
  MASTER   = (0,-5); C_block = master + (0,+5,0)
  SOCKETS_B(k) = Math.round(4.5 * cos θ_k), Math.round(4.5 * sin θ_k), θ_k = 90° − 40°·k, k=0..8
```
The 9 socket cells are **subsets of the band** and are placed as `chevron_block` **replacing** 9 of the 60 cells → **51 `gate_block` + 9 `chevron_block`**. Index 0 at `(0,4)` is the top locking socket (holds Point of Origin rune). There is deliberately no bottom socket.

### 5.3 Winner's hardcoded tables (`GateGeometry.RING_OFFSETS`, `RUNE_SOCKET_OFFSETS`)
```
RING_OFFSETS (60, by v descending):
  v=+5: (-2,+5) (-1,+5) ( 0,+5) (+1,+5) (+2,+5)
  v=+4: (-3,+4) (-2,+4) (-1,+4) ( 0,+4) (+1,+4) (+2,+4) (+3,+4)
  v=+3: (-4,+3) (-3,+3) (-2,+3)         (+2,+3) (+3,+3) (+4,+3)
  v=+2: (-5,+2) (-4,+2) (-3,+2)         (+3,+2) (+4,+2) (+5,+2)
  v=+1: (-5,+1) (-4,+1)                         (+4,+1) (+5,+1)
  v= 0: (-5, 0) (-4, 0)                         (+4, 0) (+5, 0)
  v=-1: (-5,-1) (-4,-1)                         (+4,-1) (+5,-1)
  v=-2: (-5,-2) (-4,-2) (-3,-2)         (+3,-2) (+4,-2) (+5,-2)
  v=-3: (-4,-3) (-3,-3) (-2,-3)         (+2,-3) (+3,-3) (+4,-3)
  v=-4: (-3,-4) (-2,-4) (-1,-4) ( 0,-4) (+1,-4) (+2,-4) (+3,-4)
  v=-5: (-2,-5) (-1,-5) ( 0,-5) (+1,-5) (+2,-5)

RUNE_SOCKET_OFFSETS (index 0..8, 40° from top clockwise):
  0 ( 0, 4)   1 ( 3, 3)   2 ( 4, 1)   3 ( 4,-2)   4 ( 2,-4)
  5 (-2,-4)   6 (-4,-2)   7 (-4, 1)   8 (-3, 3)
```
All distances of sockets from center ∈ [4.0, 4.472], all in band. Unit tests: 60 offsets, 9 distinct sockets all in band, no ring cell in aperture, 4-fold rotation closure.

### 5.4 Detection, placement, DHD linking
- Detection triggers on placement/removal of any `gate_block`, `chevron_block`, or `dhd_block` within the 11×11 bounding volume; run on server thread only.
- Validate: all 51 ring cells are `gate_block`, all 9 socket cells are `chevron_block`, all 37 aperture cells are air or replaceable (no solid blocks), all 60 cells share one `FACING`, bottom band rows may embed in terrain or sit on a solid plinth (require solid block under `(0,-5)`).
- On failure: `GateState.INVALID` + exact positional diagnostic ("missing Doomgate Ring Block at (+3,−2,0)"); client ghost-preview overlay while holding a `gate_block` shows translucent outlines of missing/misplaced cells (no helper item). Advancement `first_segment` on first placement, `ring_crowned` on first valid detection.
- DHD links to a gate when placed within **Manhattan ≤4** of any ring cell, or by right-clicking DHD with empty hand to bind nearest unbound gate ≤6 blocks. Unlinked DHD shows "No bound threshold."

## 6. Addressing (FINAL — DS FNV-1a)

### 6.1 Alphabet & address shape
- **36 runes**, ids `1..36`, drawn as original geometric glyphs on a texture atlas (no glyph items).
- **Rune `0` = universal Point of Origin (PoO)**, distinct glyph, always **7th/last**.
- Address = **6 distinct runes (1..36) + PoO (0)** = 7 symbols. Canonical string `"12-34-5-8-21-30-0"` (dash-separated). Per-dimension PoO is **cut**.

### 6.2 Pseudocode (`AddressCodec`)
```java
static final long FNV_OFFSET = 0xcbf29ce484222325L;
static final long FNV_PRIME  = 0x100000001b3L;

static long mix(long h, long v) { return (h ^ v) * FNV_PRIME; }

static long seed(ResourceLocation dim, BlockPos centerBlock) {
    long h = FNV_OFFSET;
    h = mix(h, dim.getNamespace().hashCode());   // String.hashCode: Javadoc-specified/stable (E4)
    h = mix(h, dim.getPath().hashCode());
    h = mix(h, centerBlock.getX());
    h = mix(h, centerBlock.getY());
    h = mix(h, centerBlock.getZ());
    return h;
}
// E3: shipped codec is pure Java (zero MC imports) with primitive adapter:
//   static long seed(String dimNamespace, String dimPath, int x, int y, int z);
//   static RuneAddress encode(String dimNamespace, String dimPath, int x, int y, int z);
// Wave-4b adapters derive primitives via dim.location().getNamespace()/getPath() + BlockPos.

static int[] encode(ResourceLocation dim, BlockPos centerBlock) {  // returns int[7]
    Random r = new Random(seed(dim, centerBlock));                  // Javadoc-specified 48-bit LCG (E4)
    int[] runes = new int[7];
    for (int i = 0; i < 6; i++) {
        int c;
        // E5: contains(runes,i,c) means: exists j in [0,i) with runes[j]==c (prior slots only)
        do { c = r.nextInt(36) + 1; } while (contains(runes, i, c)); // rejection sampling
        runes[i] = c;
    }
    runes[6] = 0;                                                   // PoO
    return runes;
}

static boolean parse(String s, int[] out) {  // 7 tokens: first six 1..36 (dup OK at syntactic layer), last == 0 (E1)
    // E6: s==null || out==null || out.length<7 -> false; on false leave out untouched;
    //     on true write exactly out[0..6]. Integer.parseInt tolerates +/-leading zeros here;
    //     only strict RuneAddress.parse (canonical inverse of toString) rejects them.
    String[] t = s.split("-", -1);
    if (t.length != 7) return false;
    for (int i = 0; i < 7; i++) {
        int v;
        try { v = Integer.parseInt(t[i]); } catch (NumberFormatException e) { return false; }
        if (i < 6 ? (v < 1 || v > 36) : (v != 0)) return false;   // E1 fix (was: v<1||v>36||(i==6&&v!=0))
        out[i] = v;
    }
    return true;   // SYNTACTIC layer only (E2): duplicates parse OK — caller MUST gate with
                   // isValid(out)/registry lookup so duplicate dial input fails per §6.4
                   // ("No gate answers that address."). Never sort/dedup dialed input.
}

static boolean isValid(int[] runes) {          // §6.1 invariant for real-gate-shaped values (E2)
    if (runes == null || runes.length != 7 || runes[6] != 0) return false;
    boolean[] seen = new boolean[37];
    for (int i = 0; i < 6; i++) {
        int v = runes[i];
        if (v < 1 || v > 36 || seen[v]) return false;
        seen[v] = true;
    }
    return true;
}
// Golden vectors (E7, independently derived from this pseudocode — spec contract):
//   seed("minecraft","overworld",0,64,0)       = -2910932091394540090L
//   encode("minecraft","overworld",0,64,0)     = "8-29-27-10-3-1-0"
//   encode("minecraft","overworld",100,64,-200)= "9-18-16-35-6-19-0"
```

### 6.3 Collision bound (recomputed for chosen scheme)
Address space = `36P6 = 36×35×34×33×32×31 = 1,402,410,240`. Birthday bound `1 − exp(−n(n−1)/(2N))`:

| Gates `n` | Collision chance (chosen 36P6) | For comparison (Hy 36⁶, FC row 14) |
|---:|---:|---:|
| 100 | 0.000353% | 0.000227% |
| 1,000 | 0.035611% | 0.022944% |
| 10,000 | **3.502%** | 2.271% (FC: ~2.3%) |
| ~44,100 | **50%** | 36.0% |

DeepSeek's quoted sqrt(N) ≈ 37,400 is the ~39.3% point; 50% is `sqrt(2 ln2 · N) ≈ 44,093`. Documented, not engineered around; survival worlds (<1000 gates) are safe.

### 6.4 Rebuild-1-block-over, unknown addresses, learning
- **Same-spot rebuild:** same `(dim, C_block)` → same address, re-registered on detection.
- **1-block shift:** `C_block` changes → **new deterministic address**; breaking any ring/socket closes active connection and unregisters the old address from `DoomgateSavedData`; no relocation alias, no order-dependent nonce. Rebuild at the shifted spot registers its new address.
- **Unknown / duplicate-rune address:** dial-out fails with crimson socket flash (30 ticks), `minecraft:block.fire.extinguish` hiss, `No gate answers that address.`, buffer cleared; no connection, no teleport. Offline destination → offline amber + `That gate is offline.`; dimension disabled → `Interdimensional dialing is forbidden.`; busy destination → `That gate is already engaged.`; no response in 10 s → `The threshold timed out.`
- **Learning (primary + secondary):** (1) Doom Dialer "Local Gate" readout displays the bound gate's 7-rune address (canonical copyable string); (2) every successful connection **auto-records the peer gate's address on both ends** into the per-world "known thresholds" directory (one-click dial); (3) **secondary:** walking within 8 blocks of a gate commits its address to the directory (no new item). Cut: written-book backup, anvil override, address items.

## 7. Gate state machine (`stargate/GateState.java`)

States: `INVALID`, `IDLE`, `DIALING`, `GATEWARM`, `OPEN`, `CLOSING`.

```
INVALID ──(valid multiblock detected)──▶ IDLE ──(1st..6th rune accepted)──▶ DIALING
  ▲                                      ▲   │                               │
  │                                      │   └──(buffer cleared / timeout)───┘
  │                                      │                                   │(7th rune + Dial)
  │                                      │                                   ▼
  │                                      │       ┌──(unknown/offline/busy/forbidden)── DIALING
  │                                      │       ▼                                   │
  │                                      └── CLOSING ◀──(timeout / Close / redstone fall)── OPEN
  │                                            ▲                                   ▲
  └──(any ring/socket/DHD block broken,          │(6-tick collapse)                   │(12 ticks = 0.6s)
       or world unload, from ANY state)          └───────────────────────────────────┘
       via teardown(connUUID): both ends → CLOSING/INVALID, IP portals + loaders removed
```

| State | Behaviour | Traversal |
|---|---|---|
| `INVALID` | No registered gate/address; last connection torn down synchronously | No |
| `IDLE` | Registered in `DoomgateSavedData`; DHD shows local address | No |
| `DIALING` | 7-slot rune buffer filling; socket `k` ignites emerald `#2FD47A`, chime `block.amethyst_block.chime` pitch `0.8+0.12k`; status `Rune accepted: <n> of 7.` / `Locksocket <n> ignites.` | No |
| `GATEWARM` | Kawoosh **12 ticks (0.6 s)**; status `Gatewarming — arcane fire surges; stand clear.`; both ends enter together; `bridgeMode` chosen and **immutable**; IP portals `teleportable=false`, `crossPortalCollisionEnabled=true` | **NO** (opaque solid horizon; IP collision blocks) |
| `OPEN` | Status `Threshold open. Step forward by royal leave.`; `expiresAtGameTime = gameTime + connectionDurationSeconds*20`; auto-record peer addresses in directory; Extend +60s up to 600s from either DHD; either DHD Close / redstone falling edge / break / timeout triggers teardown | Yes (IP or fallback per `bridgeMode`) |
| `CLOSING` | 6-tick collapse; teardown() already removed IP portals + chunk loaders synchronously on server thread at transition start; cooldown maps pruned | No |

All timers use `ServerLevel.getGameTime()` (never `System.currentTimeMillis()`). On server start after a crash: gates persist in `DoomgateSavedData`, **no connections are auto-reopened** (all closed cleanly, documented).

## 8. Network `SavedData` shape (`network/DoomgateSavedData.java`)

SavedData id `"doomgate"`, one per server (overworld), NBT-serialized. **No static/portal maps**; active bridge handles live in a per-`MinecraftServer` instance object keyed by `connectionUUID` (never address string).

```
DoomgateSavedData:
  gates: Map<UUID, GateRecord>
      GateRecord { UUID id; ResourceKey<Level> dimension; BlockPos centerBlock;
                   Direction facing; int[7] address; long registeredAtGameTime; }
  addressIndex: Map<String, UUID>              // canonical "a-b-c-d-e-f-0" -> gate UUID
  knownThresholds: Map<UUID, Set<String>>      // per-player book (proximity auto-learn) OR global;
                                               // plus global directory Set<String> auto-recorded on connect
  connections: Map<UUID, ConnectionRecord>     // active connections only, persisted but NOT auto-reopened
      ConnectionRecord { UUID connId; UUID srcGateId; UUID dstGateId;
                         BridgeMode bridgeMode;  // IP | FALLBACK (immutable at establish)
                         long openedAtGameTime; long expiresAtGameTime; }
  travelCooldowns: Map<UUID, CooldownEntry>    // runtime only, not persisted
      CooldownEntry { long lastCrossGameTime; UUID exitGateId; }
```
Lookup invariants: at most one active connection per gate; `addressIndex` rebuilt from `gates` on load; breaking a gate removes its `GateRecord` + `addressIndex` entry and its active `ConnectionRecord`.

## 9. Fallback teleport algorithm (FINAL merged, `travel/*`)

Single authority per connection: `bridgeMode` immutable at establish; when `gate.ipBridgeActive == true` (IP mode), **the fallback tick is disabled for that gate** — no push-hack, no event interception. Fallback runs when IP absent or `ipBridgeEnabled=false` (and `fallbackTeleportEnabled=true`).

### 9.1 Swept crossing (two-sided, tunneling-safe)
For each entity with UUID not in cooldown, inside influence AABB of endpoint A (aperture radius 3.5 + 1 block margin along normal):
```
d0 = (prevPos − C_A) · n_A
d1 = (currPos − C_A) · n_A
crossing = (d0 * d1 <= 0 && d0 != d1)   // ERRATUM wave-6a-r: |d1|<0.05 in-plane catch REMOVED from pure core (no well-defined s/t; parallel-creep false positives). Plane-straddle/in-plane handling is CALLER-side in Wave-6b (strict segment test catches all true through-motion incl. on-plane spawns; cooldown gates standing-in-plane).
s = sign(d1 − d0)        // s = −1: front→through;  s = +1: back→through
t = d0 / (d0 − d1)       // guard d0 != d1
p = prevPos + t * (currPos − prevPos)
lateral = p − C_A − n_A * ((p − C_A) · n_A)
u = lateral · right_A ;  v = lateral · up
inside = hypot(u, v) <= 3.25                 // aperture 3.5 − 0.25 entity clearance
```
Also verify destination gate BE valid + destination area loaded (force-load chunk; if unreachable → reject crossing, "That gate is offline." feedback, no teleport, no damage).

### 9.2 Frame rotation `R` (proper, roll-free, det=+1)
```
B_src = [ right_A, up, n_A ]         // columns
B_dst = [ -right_B, up, -n_B ]       // columns
R = B_dst · B_srcᵀ
```
Equivalently: `R(n_A) = −n_B`, `R(right_A) = −right_B`, `R(up) = up`. For both crossing sides this maps `s·n_A → −s·n_B` and `s·right_A → −s·right_B` and preserves `up` (det = +1, satisfies FC row 4's corrected `B_dst(-s)` target and FC row 18's vertical-gate roll analysis). ERRATUM wave-6a-r: the shorthand “pure yaw by `facingB.toYRot() − facingA.toYRot()`” is ALWAYS 180° OFF (it coincides with the correct delta only for perpendicular facings). Correct MC camera application (verified vs 1.21.1 decompile: Direction.toYRot S=0,W=90,N=180,E=270): `yawDelta = FrameRotation.mcYawDeltaDegrees() = −yawDegrees(R)`; pitch UNCHANGED for both crossing sides (R preserves up). Reverse IP portal gets conjugate via `PortalAPI.createReversePortal`.

### 9.3 Velocity, exit position, anti-suffocation, cooldown
```
v' = R · v                                    // speed preserved; through-component flips; up preserved
exitDir = −s · n_B
if (v' · exitDir < 0.5)  v' += 0.1 * exitDir  // small outward nudge

p' = C_B + R · (p − C_A) + exitDir * STEP_OUT     // STEP_OUT = 1.25 (AABB clears plane)
```
**Anti-suffocation (DS §6.4):** test entity AABB at `p'` for solid blocks; if blocked, step further along `exitDir` up to 3 blocks, then try `+Y` one block; if still blocked, **reject the crossing** (no teleport, no damage).
**Cooldown:** `COOLDOWN_TICKS = 20`, keyed by entity UUID in `DoomgateSavedData.travelCooldowns` using game time; set on teleport, prune expired on each lookup; suppress re-trigger until expired. Arrival is on the front side moving outward, so normal exits never re-trigger.
**Entities:** teleport **root vehicle** once (`getVehicle()` chain to bottom), vanilla carries passengers; players via `ServerPlayer.teleportTo(ServerLevel, x, y, z, yRot, xRot)`, generic entities via `Entity.teleportTo(ServerLevel, x, y, z, Set<RelativeMovement>, yRot, xRot)`; apply `v'` and yaw delta `mcYawDeltaDegrees()` (§9.2 erratum — NEVER `toYRot` difference), pitch unchanged; preserve `ItemEntity` age/pickupDelay and projectile `shooter` UUID. Falling entities keep downward `up` component.

## 10. Immersive Portals bridge (bidirectional, `compat/ip/*`)

Guarded by `ModList.get().isLoaded("immersive_portals_core") && DoomgateConfig.IP_BRIDGE_ENABLED (post-load reads only, §13)`. All IP types isolated to `io.github.lo3chan.doomgate.compat.ip.*`; **zero IP/SJ types in core class signatures**.

### 10.1 Build notes (confirmed scaffold state)
- `gradle.properties`: `minecraft_version=1.21.1`, `neo_version=21.1.248`, `neo_version_range=[21.1.248,)`; `neoforge.mods.toml` neoforge `[21.1.248,)` — **keep unchanged** (satisfies SJ 0.6.56's ≥21.1.248 floor; IP 6.0.7 needs only 21.1.152).
- `build.gradle`: repo `https://api.modrinth.com/maven`, `content { includeGroup "maven.modrinth" }`; `compileOnly("maven.modrinth:immersive-portals-neoforge:HbBv6YVB")`, `localRuntime(...)` for IP; `compileOnly("maven.modrinth:sgjourney:QSnNrjQ6")`. **Version-ID form required** — SJ's numeric `0.6.56` is ambiguous across platforms and MUST NOT be used as the Maven version. IP's `-all` jar bundles `q_misc_util`; no separate q_misc_util dep. IP needs Cloth Config at runtime (only when IP present).
- Scaffold builds green; do not change coord/version pins without a full `./gradlew build`.

### 10.2 Builder-verification checklist — `CONFIRMED-BY-DEEPSEEK` pending spike
Every item below is **CONFIRMED-BY-DEEPSEEK** (against IP NeoForge 6.0.7 source) and must be verified by the wave-7 builder against the resolved compileOnly jar before relying on it. Items marked *(also locally corroborated)* appear in `docs/REFERENCES.md` javap notes or `docs/REVIEW-hy41-factcheck.md`.

1. `Portal.ENTITY_TYPE.create(level)` replaces `IPRegistry.PORTAL` (absent in 6.0.7; `Portal.java:82`).
2. Protected fields → **setters only**: `setAxisW`, `setAxisH`, `setWidth`, `setHeight`, `setScaling`, `setTeleportable`, `setCrossPortalCollisionEnabled`, `setIsVisible`, `setOriginPos`, `setDestination`, `setDestinationDimension`, `setRotation`, `setScaleTransformation`; `portalTag` is public (`Portal.java:153`). *(FC row 5 corroborates setter requirement.)*
3. `PortalAPI.createReversePortal(Portal)` exists and yields a valid bidirectional reverse portal (`PortalAPI.java:90`). *(Also in REFERENCES.md:58.)*
4. `PortalAPI.setPortalTransformation(portal, dstDim, dstPos, DQuaternion, 1.0)` and `PortalAPI.addGlobalPortal` / `removeGlobalPortal` (server-thread asserted). *(Also REFERENCES.md:54-57, FC row 3.)*
5. `PortalAPI.addGlobalChunkLoader(server, new ChunkLoader(new DimensionalChunkPos(dim, chunkPos), 2))` and `removeGlobalChunkLoader(server, loader)` remove-by-reference. *(Also REFERENCES.md:60-61, FC row 23.)*
6. `GlobalPortalStorage.get(level).removePortals(Predicate<Portal>)` is public (`GlobalPortalStorage.java:182`); `GlobalPortalStorage` is SavedData `"global_portal"` that reloads dead portals on restart. *(FC row 23 corroborates persistence.)*
7. Kawoosh flip `setTeleportable(true)` requires `removeGlobalPortal` + `addGlobalPortal` re-add on both portals.
8. Round portal shape via `PortalManipulation.makePortalRound` / `setPortalShape` (default is rectangular — FC row 7 warns 6×6 corners reach r=4.24 > aperture 3.5).
9. `DQuaternion.matrixToQuaternion` / `fromFacingVecs` converts our frame rotation `R` to the quaternion argument.
10. Client global-portal sync is wired (`GlobalPortalStorageClient.receiveGlobalPortalSync`, `GlobalPortalSyncPacket`) despite a stale TODO in `GlobalPortalStorage.java:325` (FC row 2); visual seamlessness still requires manual client testing.

### 10.3 Establish sequence (`PortalBridge`)
```java
// once at GATEWARM→OPEN: compute C_A, C_B, right/up/n for both gates; R = B_dst(-1)·B_src(+1)ᵀ
Portal fwd = Portal.ENTITY_TYPE.create(srcLevel);
fwd.setOriginPos(C_A);
fwd.setAxisW(right_A); fwd.setAxisH(up);
fwd.setWidth(6.5); fwd.setHeight(6.5);            // diameter 6.5 = 2 × fallback clearance 3.25
makePortalRound(fwd);                              // avoids rectangular corner overhang
fwd.setIsVisible(false);
fwd.setTeleportable(false);                        // kawoosh phase
fwd.setCrossPortalCollisionEnabled(true);
fwd.setScaling(1.0);
fwd.portalTag = "doomgate:" + connUUID;            // per-connection tag
PortalAPI.setPortalTransformation(fwd, dstDim, C_B, quaternion(R), 1.0);
PortalAPI.addGlobalPortal(srcLevel, fwd);

Portal rev = PortalAPI.createReversePortal(fwd);   // bidirectional; conjugate transform
rev.setIsVisible(false);
rev.setTeleportable(false);
rev.setCrossPortalCollisionEnabled(true);
rev.portalTag = "doomgate:" + connUUID;
PortalAPI.addGlobalPortal(dstLevel, rev);

ChunkLoader loader = new ChunkLoader(new DimensionalChunkPos(dstDim, dstChunkPos), 2);
PortalAPI.addGlobalChunkLoader(server, loader);
```
After 12-tick kawoosh: on **both** portals `setTeleportable(true)`, then `removeGlobalPortal` + `addGlobalPortal` re-add (both on server thread). Set `gate.ipBridgeActive = true` on both gates → fallback disabled. No push-back grace, no `Entity.push`.

### 10.4 Teardown & orphan reconciliation
- Single `teardown(connUUID)` funnel for: manual Close, `connectionDurationSeconds` timeout, gate/ring/DHD break, dimension unload, server stopping. Synchronously removes `fwd`, `rev`, `loader` by reference + clears `gate.ipBridgeActive` on both ends.
- **Startup sweep AND every 100 ticks (5 s):** across `server.getAllLevels()`, reconcile `GlobalPortalStorage.get(level)` portals whose `portalTag` starts with `"doomgate:"` against active `DoomgateSavedData.connections`; remove any whose `connUUID` is not active or `!portal.isPortalValid()` via `removePortals(Predicate)`.
- Mid-crossing gate break: IP resolves atomic transform; no simultaneous fallback for that gate (no dupe/loss).

## 11. Horizon render spec (green arcane fire, `client/render/HorizonRenderer.java`)

- **No `doomgate:horizon` block/item.** Render state lives on `GateBlockEntity` (master block) synced to client; `HorizonRenderer` draws a translucent animated disc/quad inside the aperture in the ring's plane, radius **3.5**, with a subtle outward bulge if cheap (bulge/shader is cuttable).
- Palette (THEME.md §2): void `#0E3B32` deepest layer, body `#19A882` swirling translucent teal-green, crest `#5FFFC0` edge fire, inner flash `#C4FFE8` on establish only, lit sockets `#2FD47A` / `#9BFFC4`. **Hard rule: `G > B > R` on every horizon pixel; zero blue-dominant tones** (explicitly not SJ blue).
- `GATEWARM` (12 ticks): opaque/solid, center-outward kawoosh surge + `#C4FFE8` inner flash; blocks entities. `OPEN`: translucent animated UV scroll/swirl; glow intensity pulses with locked sockets. `CLOSING` (6 ticks): inward collapse. `INVALID`/`IDLE`: no horizon.
- Client-only registrations `@EventBusSubscriber(Dist.CLIENT)`; tests never load `Screen`/renderer classes.
- Socket feedback: emerald `#2FD47A` for accepted rune, crimson `#C83232` fault flash (30 ticks), offline amber `#D08B2A`.

## 12. Doom Dialer GUI behaviour

- `DoomDialerMenu` / `DoomDialerScreen`: title **Doom Dialer**; 7-slot rune strip + 36-rune keypad; buttons **Local Gate**, **Known Thresholds** (directory), **Dial**, **Close Wormhole**, **Extend +60s** (when OPEN); PoO rune `0` is auto-appended as 7th (or selectable last).
- "Local Gate" shows the bound gate's canonical 7-rune address, copyable; status lines from THEME.md §3 verbatim (`Rune accepted: <n> of 7.`, `Locksocket <n> ignites.`, `Seven runes sealed. The Dialer seeks a gate.`, `Gatewarming — arcane fire gathers.`, `Threshold open. Step forward by royal leave.`).
- Each accepted rune lights the matching socket + chime `block.amethyst_block.chime` pitch `0.8 + 0.12·k`; server-authoritative validation of every GUI packet (rune indices 0..36 only); client flags ignored. Failure messages from THEME.md §3 verbatim.
- Redstone falling edge on DHD closes an OPEN connection; breaking DHD closes its bound gate.

## 13. Config table (KEEP existing `DoomgateConfig.java` fields exactly)

| Field | Type | Default | Range | Purpose |
|---|---|---|---|---|
| `connectionDurationSeconds` | Int | `300` | `1..86400` | Auto-close timeout for an established connection |
| `allowInterdimensional` | Boolean | `true` | — | Allow dialing across dimensions |
| `ipBridgeEnabled` | Boolean | `true` | — | Create seamless IP portal pair when IP present |
| `fallbackTeleportEnabled` | Boolean | `true` | — | Allow instant teleport when IP absent / bridge disabled |
| `debugLogging` | Boolean | `false` | — | Verbose dialing/connection/travel logs |

`requireDHD`, `maxOpenGatesPerPlayer`, `kawooshTicks` from SPEC v0 are **cut** (DHD always required to dial in V1; kawoosh fixed 12 ticks). All timers use game time.

## 14. Commands, Iris (stretch), SJ compat (later wave)

- **Commands: CUT from V1.** Optional op-only `/doomgate list` may be added post-release; `/doomgate dial` and `/doomgate close` are cut (DHD GUI is primary). No command teleports coordinates or creates a gate.
- **Iris (`doomgate:iris_block`): STRETCH, first cut.** 37 blocks fill the aperture; toggled by redstone or DHD; simple AABB collision blocking entities/items in the horizon plane + iron-shutter render. Projectiles sticking / bullets are skipped.
- **SJ compat: LATER WAVE (9), API REWRITE, NOT A PORT.** `net.povstalec.sgjourney.api.stargate.Stargate` is now an **interface** (808 lines); the 1.20.1 types `common.sgjourney.StargateConnection` and `common.sgjourney.stargate.Stargate` used by Instant Teleport are gone. Events `StargateConnectionEvent.Establish/Terminate` and `StargateEvent.WormholeTravel/EntityTransport` still fire carrying `MinecraftServer` + `StargateConnection`. `get9ChevronAddress()`, `getForward/getUp/getRight`, `getInnerRadius`, `getDimension`, `getPosition` live on the new interface. Wave 9 must **reimplement against `api.stargate`**, isolated in `compat/sgjourney/*` behind `ModList.get().isLoaded("sgjourney")`, never adding SJ types to core signatures.

## 15. Builder wave plan (file/class per wave)

Root package `io.github.lo3chan.doomgate`; `build.gradle` already configures `unitTest` and `gameTestServer` with `neoforge.enabledGameTestNamespaces=doomgate`.

| Wave | Files / classes | Gate |
|---|---|---|
| **2 scaffold (DONE)** | `DoomgateMod.java`, `DoomgateConfig.java`, `gradle.properties`, `build.gradle`, `META-INF/neoforge.mods.toml` | `./gradlew build` green |
| **3 geometry + blocks** | `geometry/GateGeometry.java` (60 offsets, 9 sockets, frame), `multiblock/GateDetector.java`, `block/GateBlock.java`, `block/ChevronBlock.java`, `blockentity/GateBlockEntity.java`, `init/ModBlocks.java`, `init/ModBlockEntities.java`, `init/ModCreativeTabs.java` | JUnit `GateGeometryTest`, `RingLayoutTest`; GameTests ring valid/invalid |
| **4 codec + state + SavedData** | `address/RuneAddress.java`, `address/AddressCodec.java`, `stargate/GateState.java`, `stargate/ConnectionManager.java`, `stargate/GateLifecycle.java`, `network/DoomgateSavedData.java` | JUnit `AddressCodecTest` (determinism, collision audit); SavedData reload GameTest |
| **5 Doom Dialer** | `block/DoomDialerBlock.java`, `blockentity/DoomDialerBlockEntity.java`, `menu/DoomDialerMenu.java`, `client/screen/DoomDialerScreen.java`, `network/DialerPackets.java`, `dialing/DialingSequence.java`, `init/ModMenuTypes.java` | Dialer link, local readout, dial/close/timeout GameTests |
| **6 horizon + fallback** | `travel/FrameRotation.java`, `travel/CrossingMath.java`, `travel/FallbackTeleporter.java`, `travel/TravelCooldowns.java`, `client/render/HorizonRenderer.java` | JUnit `FrameRotationTest`, `SweptCrossingTest`; GameTests traversal |
| **7 IP bridge** | `compat/ip/IPCompat.java`, `compat/ip/PortalBridge.java`, `compat/ip/PortalReconciler.java`, `compat/ip/IPFrameRotation.java` | §10.2 checklist verified; orphan sweep GameTest when IP on test classpath |
| **8 data + polish** | `data/recipes/*.json`, `data/loot_tables/*.json`, `data/tags/*`, `data/lang/en_us.json`, `data/advancements/*.json`, `client/GhostPreviewRenderer.java` | `RecipeIntegrityTest` (vanilla ids, totals, no ore/weapon) |
| **9 stretch** | `block/IrisBlock.java`, `compat/sgjourney/SJCompat.java`, `compat/sgjourney/SJConnectionListener.java` | Cut first if schedule slips |
| **10 release** | `src/test/.../gametest/*`, `docs/TESTING.md`, `README.md`, release jar | Full `./gradlew build` + `runGameTestServer` green |

## 16. GameTest plan (headless, dedicated server)

**JUnit 5 unit tests (pure Java, no MC bootstrap):** `GateGeometryTest` (60 offsets, 9 distinct sockets in band, 4-fold rotation closure, aperture 37 cells); `AddressCodecTest` (determinism, PoO=0, 6 distinct runes, canonical string round-trip, curated collision audit — avoid a flaky unseeded 10k-random zero-collision assertion, see FC row 14); `FrameRotationTest` (det=+1, `R·n_A=−n_B`, `R·up=up`, speed preserved, all 4×4 facing pairs, `R_(+1)==R_(−1)`); `SweptCrossingTest` (front/back crossings, 50 blocks/tick tunneling, off-aperture rejection, 20-tick cooldown, exit 1.25 clears plane); `RecipeIntegrityTest` (all ingredients `minecraft:` ids, exact per-gate totals 92/62/14/29/10, no ore/weapon registrations).

**GameTests (`@GameTest`, namespace `doomgate`):**
1. `ring_valid_forms_and_registers` / `ring_missing_one_block_fails` / `ring_chevron_wrong_position_fails` / `breaking_ring_block_unregisters_and_closes`.
2. `dhd_links_within_4_blocks` / `dhd_local_address_matches_codec` / `proximity_register_address`.
3. `dial_unknown_address_red_chevron_no_connection` / `dial_known_address_connects_after_12_ticks` / `kawoosh_blocks_entity_at_tick_6` / `connection_timeout_closes` / `close_from_destination_closes_both`.
4. `fallback_player_crosses_front_and_back` / `fallback_velocity_and_yaw_transform` / `fallback_cooldown_prevents_ping_pong` / `fallback_item_entity_crosses` / `fallback_fast_projectile_swept_crossing` / `fallback_passenger_vehicle_stays_together` / `fallback_aperture_blocked_no_teleport`.
5. `saveddata_persists_gates_and_connections_across_reload`; `core_without_ip_uses_fallback`; `ip_orphan_sweep_removes_stale_tag` (IP on dev classpath only).

**Manual-only checklist (`docs/TESTING.md`) — cannot verify headlessly:** IP visual seamlessness and cross-dimension view, client global-portal sync on login, horizon/kawoosh shader and sound, GUI rune legibility, ghost preview, felt cross-portal collision/elytra smoothness and camera uprightness, SJ bridge with SJ+JEI+Mekanism+CC:Tweaked; scenarios: same-dim pair, Nether/End pair, perpendicular facings, 4 simultaneous players, boat/minecart/arrow/item crossing, break ring mid-traversal, server restart with open gate, `/reload`, IP-vs-fallback toggled.

## 17. Cut list priority

**Drop first → last:** (1) `iris_block` + redstone toggle; (2) SJ compat (wave 9); (3) `/doomgate` commands; (4) horizon bulge/shader polish (keep flat translucent green + 12-tick solid kawoosh + chime/hiss); (5) proximity auto-learn secondary (keep Dialer local readout + auto-record directory); (6) forced chunk loading in fallback mode beyond destination validation; (7) exotic entity handling (boats/minecarts/projectiles) — keep players + `ItemEntity` + passive mobs; (8) creative shortcuts; (9) fallback teleport *while IP is present* (fallback itself stays for core-only installs).

**Never cut:** 60-cell ring (51 ring + 9 locksockets) + DHD multiblock and ghost preview, vanilla-only recipes, deterministic FNV-1a 7-rune codec + `SavedData` registry, Doom Dialer local readout + peer auto-learn, kawoosh non-traversability, fallback teleport in core, bidirectional IP bridge with tagged reconciliation, optional-dep classloader isolation, green-dominant horizon palette.
