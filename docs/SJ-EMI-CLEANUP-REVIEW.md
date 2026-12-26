# SJ-P2c-cleanup-r — Verify EMI liquidizing cleanup in P2b worktree (Muse)

Verifier: SJ-P2c-cleanup-r (Muse), read-only on doomgate-sj (P2b strip executor edits
that tree in parallel; nothing edited/committed there, no build run — running Gradle would
write build outputs into P2b's tree). Cross-read: `SJ-EMI-CLEANUP.md` (map, vanilla-stargate
`6e4da71`), `SJ-EMI-REVIEW.md` (nits). This doc + commit live only in vanilla-stargate.

**Snapshot:** `2026-12-26T21:34:43Z` (UTC). doomgate-sj `HEAD` = `78718fb`
(`[port-2d] Harden license files…`, on top of EMI commit `ec70417`). P2b still in flight;
all worktree counts below are a partial snapshot at that instant and will drift until P2b commits.

**Verdict: the map's liquidizing prescription is fully applied in the worktree** — all 10
compile-breaking sites resolved, plus texture constants; `CrystallizingEmiRecipe` untouched.
One qualified exception: the reviewer nit (dead null guards) was **not** applied (see §4;
harmless/non-blocking). No remaining compile-breaking liquidizing references found anywhere
in `src/main/java` at snapshot (see §5).

## 1. Worktree `compat/emi` vs map prescription

- `compat/emi/LiquidizingEmiRecipe.java`: **deleted in worktree** (`git status` = `D`, file
  absent on disk; was 65 lines at `ec70417`). ✓ prescription "delete file".
- `grep -ri liquidiz src/main/java/io/github/lo3chan/doomgate/compat/emi/` (worktree):
  **0 hits** in the 3 remaining files — not even historical comments. ✓ map expectation.
- `git diff HEAD --stat -- compat/emi/` (= same vs `ec70417`, license commit touched neither):
  `DoomgateEmiCategories.java | 6 --`, `DoomgateEmiPlugin.java | 18 ------`,
  `LiquidizingEmiRecipe.java | 65 ----------------------` → **3 files, 89 deletions, 0 insertions**.
  Matches map §1 estimates exactly (−6 / −18 / −65).
- `CrystallizingEmiRecipe.java`: **untouched** — `git diff ec70417 -- <path>` is empty (0 bytes),
  file absent from `git status`, 0 liquidiz refs. ✓ prescription "no edits".
- Remaining on disk in `compat/emi/`: `CrystallizingEmiRecipe.java`, `DoomgateEmiCategories.java`,
  `DoomgateEmiPlugin.java` — exactly the jar contents the map's verification recipe expects.

## 2. Completeness vs map's 10 compile-breaking sites (map §2a)

| # | Site at `ec70417` | Worktree resolution |
|---|---|---|
| 1 | `DoomgateEmiCategories:26–27` `NAQUADAH_LIQUIDIZING` category → deleted `BlockInit.NAQUADAH_LIQUIDIZER` | **removed constant** (category definition deleted) |
| 2 | `DoomgateEmiCategories:28–29` `HEAVY_NAQUADAH_LIQUIDIZING` → deleted `HEAVY_NAQUADAH_LIQUIDIZER` | **removed constant** |
| 3 | `DoomgateEmiPlugin:14` `import …LiquidizingRecipe;` → deleted class | **removed import** |
| 4 | `DoomgateEmiPlugin:29` `addCategory(NAQUADAH_LIQUIDIZING)` | **removed registration** |
| 5 | `DoomgateEmiPlugin:30` `addCategory(HEAVY_NAQUADAH_LIQUIDIZING)` | **removed registration** |
| 6 | `DoomgateEmiPlugin:34` `addWorkstation(…, BlockInit.NAQUADAH_LIQUIDIZER)` | **removed registration** |
| 7 | `DoomgateEmiPlugin:35` `addWorkstation(…, BlockInit.HEAVY_NAQUADAH_LIQUIDIZER)` | **removed registration** |
| 8 | `DoomgateEmiPlugin:59–64` Naquadah loop (`LiquidizingRecipe.NaquadahLiquidizer`, `LIQUIDIZING_TYPE`, `new LiquidizingEmiRecipe`) | **removed loop** (both loops deleted as one −12-line hunk plus following loop) |
| 9 | `DoomgateEmiPlugin:66–71` Heavy loop (`…HeavyNaquadahLiquidizer`, `HEAVY_LIQUIDIZING_TYPE`, `new LiquidizingEmiRecipe`) | **removed loop** |
| 10 | `LiquidizingEmiRecipe.java` (whole file; `LiquidizingRecipe` at L12/19/20/26) | **deleted class/file** |

Beyond the 10 (map §2c stale refs, also fully stripped): `LIQUIDIZER_TEXTURE` +
`HEAVY_LIQUIDIZER_TEXTURE` constants removed (Categories −6 = 2 textures + 2 categories).
Crystallizing/advanced categories, workstations, textures, and both recipe loops retained
verbatim. Supporting deletions P2b owns are present and consistent: `LiquidizingRecipe.java`
`D`, `RecipeTypeInit` liquidizing type/serializer holders + import removed (−5), `BlockInit`
liquidizer blocks removed, JEI `LiquidizingRecipeCategory` `D` + `SGJourneyJEIPlugin` modified.
Runtime-empty-category risk (map §2b): none — no liquidizing category remains registered.

## 3. Collateral: P2b worktree diff scope (report only, partial snapshot)

`git diff --shortstat HEAD` at snapshot: **1227 files changed, 1884 insertions, 34052 deletions**
(`git status` = 1228 lines incl. 1 untracked: `.port2b_tmp/` holding 6 executor scripts
`stepB.py`…`stepG.py` — scratch, not product). Non-overlapping prefix buckets (sum = 1227):

| Files | Bucket |
|---:|---|
| 346 | `data/…/recipe/building/` (naquadah-copper/iron, trinium building recipes) |
| 224 | `data/…` loot/advancement bucket |
| 157 | other Java under `src/main/java` (see below) |
| 136 | `data/…/recipe/` other (incl. naquadah/trinium tools, weapons, cables, ZPM) |
| 125 | `data/…/worldgen/` |
| 93 | `data/…/tags/` |
| 69 | `data/…` other |
| 26 | crystallizing-family recipes (modified, type IDs intact per map) |
| 25 | structure templates (`.nbt`) |
| 10 | assets — **only** Patchouli book planet/naquadah/generator entries deleted |
| 7 | config paths (see surprise check) |
| 4 | liquidizing recipe JSONs |
| 3 | `compat/emi` (this cleanup) |
| 2 | `common/compatibility/jei` (`LiquidizingRecipeCategory` D, `SGJourneyJEIPlugin` M) |

Overlapping keyword counts (paths containing …, categories overlap each other): recipes total
514 · naquadah/trinium/naquadria-named 736 (dominant theme) · dimensions/worldgen
(biome/noise/density/configured/placed features) 77 · structures 78 ·
**mobs** (`entities/`, entity models/renderers: AbydosLizard, Anthropoid, Goauld, Jaffa,
Mastadge, Unas, Human, PlasmaProjectile…) 43 · **weapons/tools** (StaffWeapon, KaraKesh,
Plasma, TriniumArrow, gravers…) 17 · **ores** (ore/spire: `NaquadahOreBlock`, `SpireFeature`,
worldgen ore features) 61 · tech/ZPM/generator/battery/cable/liquidizer Java 77 ·
client models/renderers/screens 30 · factions/capabilities (Goauld/Jaffa factions, GoauldHost,
JaffaPouch) 8. Java deletions span blocks/block-entities/menus/packets/screens for liquidizers,
generators, batteries, cables, ZPM holders, receivers — coherent with a full strip, not EMI-only.

Surprise-area checks (explicitly requested):
- **`build.gradle`: clean.** Empty diff vs HEAD (also `gradle.properties` clean; no root files
  touched). EMI stays `compileOnly` per map §4. ✓ no surprise.
- **`compat/ip`: none exists.** `doomgate/compat/` contains only `emi/` (3 files); no `ip`
  path anywhere in status. Other compat code lives in `common/compatibility/{jei,cctweaked,
  computer_functions}` — only JEI touched (as expected); cctweaked/computer_functions untouched.
- **SJ config: yes, touched (broader than EMI, report only).** 7 paths: `StargateJourneyConfig`
  M, `SyncedConfig` M (−12: generator + cable synced values removed; liquidizer synced values
  retained, see §5), `ConfigScreenClient` M; deleted `ClientSkyConfig`, `CommonCableConfig`,
  `CommonNaquadahGeneratorConfig`, `ConfigScreenClientSky`. Consistent with the deleted
  sky/cable/generator features, but config surface is a real P2b collateral area to keep in
  the commit review. `CommonTechConfig` itself is **untouched** (clean vs HEAD).
- Assets: no lang/texture deletions in snapshot — liquidizer JEI PNGs + lang keys remain
  stale-but-present exactly as map §1/§4 describes (non-blocking; later asset pass).

## 4. Nits disposition (SJ-EMI-REVIEW §3 / map §3)

- **Dead `getRecipeManager()` null guard: NOT removed.** Still present verbatim in worktree
  `DoomgateEmiPlugin.java:33–35` (`RecipeManager recipeManager = registry.getRecipeManager();`
  `if(recipeManager == null) return;`) — shifted from `ec70417` L39–40; the EMI diff shows it
  only as untouched context. Map §3.1/§4 recommended dropping it; P2b stripped liquidizing
  lines but left both guards. Harmless per review (unreachable in EMI's real flow), no
  compile/runtime effect — disposition: **nit open, non-blocking**, fix-wave optional.
- **`registryAccess` guard: retained** (`DoomgateEmiPlugin.java:36–37`: `minecraft.level != null
  ? … : null` ternary + `if(registryAccess == null) return;`). Map called this "optional
  redundant / keep or drop consistently" — kept, consistently with the retained guard above.
- `nbt_retaining_shaped_recipe` gap: unchanged (no wrapper added; plugin registers only the 2
  crystallizing categories). Accepted JEI-parity gap per map §3.2 — correct disposition.

## 5. Compile-risk forecast: remaining liquidiz refs in worktree

`grep -ri liquidiz src/main/java/` (worktree): **61 lines in 4 files**. Classified:

- **Comment-only (excluded, inert):** `CommonTechConfig.java:101` (`// Liquidizers`),
  `CrystallizerMenu.java:83` (javadoc `…required liquid for the liquidizer`).
- **Code lines that will NOT break compilation (59 lines, all self-contained):**
  - `CommonTechConfig.java` (56 code lines: field declarations L20–34 + `defineInRange` blocks
    L103–159; its 57th hit is the L101 comment above) — this file **defines** the `naquadah_liquidizer_*` / `heavy_naquadah_liquidizer_*`
    fields itself and is clean vs HEAD; no deleted type is referenced. Now-unused config, compiles.
  - `SyncedConfig.java:38–39` — reads `CommonTechConfig.naquadah_liquidizer_energy_capacity` /
    `heavy_…_energy_capacity`, both still defined (`CommonTechConfig:20,28`). Compiles.
    Heads-up for a later prune: remove these two lines *together with* the CommonTechConfig
    fields, or neither — removing fields alone would break SyncedConfig.
  - `LiquidizingRecipeInput.java:7` — the class's own declaration; file present and unmodified,
    superclass `SGJourneyRecipeInput` present. Residual dead class, compiles; zero references to it.
- **Targeted deleted-symbol grep across `src/main/java` = 0 hits each:** `LiquidizingRecipe`
  (excluding `…Input`), `LiquidizingEmiRecipe`, `LIQUIDIZING_TYPE`, `HEAVY_LIQUIDIZING`,
  `NAQUADAH_LIQUIDIZER`, `HEAVY_NAQUADAH_LIQUIDIZER`, `NAQUADAH_LIQUIDIZING`,
  `LiquidizingRecipeCategory`, `LIQUIDIZER_TEXTURE`.
- JEI `SGJourneyJEIPlugin.java:123–132` commented transfer-handler block contains no liquidiz
  refs (generic TODO inside `/* … */`) — inert.

**Heads-up list (file:lines that will break P2b's next compile on liquidizing symbols): NONE.**
Forecast scoped to liquidizing names only — other P2b deletions (dimensions/mobs/weapons/ores)
were inventoried in §3 but not compile-audited here, and no build was run (read-only, parallel tree).

## Bottom line

Map prescription fully applied for the liquidizing EMI strip (10/10 sites + textures,
crystallizing untouched, 0 liquidiz in `compat/emi`, 0 compile-breaking refs remaining).
Only open item: dead-guard nit retained (harmless). P2b collateral is broad (1227 files) but
`build.gradle`/non-JEI compat clean; SJ config + factions/ZPM/tech/client/worldgen areas are
the surfaces for P2b's own commit review.
