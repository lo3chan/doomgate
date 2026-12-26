# SJ-P2c — EMI plugin liquidizing orphan map (post-P2b cleanup)

Prepared for the post-Phase-2b fix wave. Target repo: `/workspace/smoke/doomgate-sj`.
Reviewed commit: `ec70417` (`[port-2c] EMI plugin for crystallizing recipes`, 5 files); note doomgate-sj
`HEAD` is now `78718fb` (license-only commit on top of `ec70417`). All `compat/emi` line numbers below are
from `git show ec70417:<path>`. P2b liquidizing-strip work is **uncommitted** in the doomgate-sj worktree.

**Snapshot observation (important):** at this snapshot the P2b executor has already applied the EMI cleanup
in the worktree: `compat/emi/LiquidizingEmiRecipe.java` is deleted (`D`) and `DoomgateEmiPlugin.java` /
`DoomgateEmiCategories.java` are modified to remove all liquidizing categories/workstations/loops.
`grep -RniE 'liquidiz' src/main/java/io/github/lo3chan/doomgate/compat/emi/` returns **0**. Thus the
compile-breaking orphan set below is historical at ec70417 and already stripped in the working tree; the
fix-wave list is the exact set to confirm/retain (plus the dead-guard nit and stale asset/key disposition).

## 1. P2b deletions relevant to EMI (current worktree vs HEAD)

Relevant deleted/modified paths from `git status --porcelain` and `git diff --stat HEAD`:

- **Deleted:** `compat/emi/LiquidizingEmiRecipe.java` (65 LoC)
- **Modified (liquidizing refs removed):**
  - `compat/emi/DoomgateEmiCategories.java` (−6 lines: 2 texture constants, 2 categories)
  - `compat/emi/DoomgateEmiPlugin.java` (−18 lines: import, 2 categories, 2 workstations, 2 recipe loops)
  - `common/init/RecipeTypeInit.java` (−5 lines: `LIQUIDIZING_TYPE`, `HEAVY_LIQUIDIZING_TYPE`,
    `LIQUIDIZING_SERIALIZER`, `HEAVY_LIQUIDIZING_SERIALIZER`, `LiquidizingRecipe` import)
  - `common/recipe/CrystallizingRecipe.java` — only default-fluid rebalance (Crystallizer default
    `Fluids.WATER` 100 mB, Advanced default `Fluids.LAVA` 100 mB); class/type/serializer untouched
  - JEI: `common/compatibility/jei/LiquidizingRecipeCategory.java` deleted;
    `SGJourneyJEIPlugin.java` modified (liquidizing categories, recipe registration, catalysts removed;
    commented-out transfer-handler block remains at L131–132, historical)
  - `common/init/BlockInit.java`, `BlockEntityInit.java`, `MenuInit.java`, `ItemInit.java`, `FluidInit.java`
    modified; `FluidTypeInit.java` deleted; liquidizer blocks/entities/screens/menus removed
- **Deleted data:** `data/doomgate/recipe/naquadah_liquidizing/liquid_naquadah_from_raw_naquadah.json`,
  `naquadah_heavy_liquidizing/heavy_liquid_naquadah_from_pure_naquadah.json`,
  `naquadah_liquidizer.json`, `heavy_naquadah_liquidizer.json` (directories remain empty on disk)
- **Crystallizing chain intact:** all 18 `crystallizing/*.json` and 6 `advanced_crystallizing/*.json`
  remain (modified for water/lava input fluid and amounts, type IDs unchanged);
  `CrystallizingEmiRecipe` (ec70417, 92 lines) has 0 liquidiz references.
- **Not deleted by P2b (stale outside EMI):** the two liquidizer JEI PNGs
  `textures/gui/jei/{naquadah,heavy_naquadah_liquidizer}_gui.png` and liquidizer lang keys
  (`en_us.json:311–312` block names, `:609–610` container screens, `:739–742` advancements, `:1121` tooltip).
  Also `common/recipe/LiquidizingRecipeInput.java` survives (residual, outside EMI scope) and
  `CommonTechConfig`/`SyncedConfig` still define liquidizer config keys.
- **`build.gradle` untouched** (EMI remains `compileOnly` at L188; no P2b diff).

## 2. EMI plugin orphan refs at ec70417 (`compat/emi/*`)

At ec70417: 25 lines across 3 files mention liquidiz (`DoomgateEmiCategories` 6, `DoomgateEmiPlugin` 13,
`LiquidizingEmiRecipe` 6; `CrystallizingEmiRecipe` 0).

### (a) Compile-breaking if liquidizing types/blocks deleted — 10 logical sites in 3 files

`DoomgateEmiCategories.java` (2 sites):
- `L19` `LIQUIDIZER_TEXTURE` and `L20` `HEAVY_LIQUIDIZER_TEXTURE` — not compile-breaking themselves
  (string `ResourceLocation`), listed under (c); computed in the 6-line count.
- `L26–27` `NAQUADAH_LIQUIDIZING = category("naquadah_liquidizing", BlockInit.NAQUADAH_LIQUIDIZER.get().asItem(), ...)`
  → deleted `BlockInit.NAQUADAH_LIQUIDIZER`
- `L28–29` `HEAVY_NAQUADAH_LIQUIDIZING = category("naquadah_heavy_liquidizing", BlockInit.HEAVY_NAQUADAH_LIQUIDIZER.get().asItem(), ...)`
  → deleted `BlockInit.HEAVY_NAQUADAH_LIQUIDIZER`

`DoomgateEmiPlugin.java` (7 sites):
- `L14` `import io.github.lo3chan.doomgate.common.recipe.LiquidizingRecipe;` → deleted class
- `L29` `registry.addCategory(DoomgateEmiCategories.NAQUADAH_LIQUIDIZING);`
- `L30` `registry.addCategory(DoomgateEmiCategories.HEAVY_NAQUADAH_LIQUIDIZING);`
- `L34` `registry.addWorkstation(DoomgateEmiCategories.NAQUADAH_LIQUIDIZING, EmiStack.of(BlockInit.NAQUADAH_LIQUIDIZER.get()));`
  → deleted block
- `L35` `registry.addWorkstation(DoomgateEmiCategories.HEAVY_NAQUADAH_LIQUIDIZING, EmiStack.of(BlockInit.HEAVY_NAQUADAH_LIQUIDIZER.get()));`
  → deleted block
- `L59–64` Naquadah Liquidizer loop: `RecipeHolder<LiquidizingRecipe.NaquadahLiquidizer>`,
  `RecipeTypeInit.LIQUIDIZING_TYPE.get()` (holder deleted), `new LiquidizingEmiRecipe(...)`,
  `NAQUADAH_LIQUIDIZING`, `LIQUIDIZER_TEXTURE`
- `L66–71` Heavy loop: `RecipeHolder<LiquidizingRecipe.HeavyNaquadahLiquidizer>`,
  `RecipeTypeInit.HEAVY_LIQUIDIZING_TYPE.get()` (holder deleted), `new LiquidizingEmiRecipe(...)`,
  `HEAVY_NAQUADAH_LIQUIDIZING`, `HEAVY_LIQUIDIZER_TEXTURE`

`LiquidizingEmiRecipe.java` (1 file / 4 type-name refs, 65 lines): obsolete wrapper for both liquidizing
types; imports/fields/ctor parameter use deleted `LiquidizingRecipe` at `L12`, `L19`, `L20`, `L26`.
Delete the whole file.

### (b) Runtime-empty categories (registered but no recipes)

- **0 surviving runtime-only orphans** in current worktree. At ec70417 the two liquidizing categories
  (`NAQUADAH_LIQUIDIZING`, `HEAVY_NAQUADAH_LIQUIDIZING`) plus their workstations would become empty EMI
  category pages (2 categories) if P2b deleted only the recipe JSONs while keeping blocks/types alive.
  Because P2b deletes the block items and recipe type holders too, leaving them unguarded is a compile
  error, not a silent empty tab. No other category can be empty: crystallizing/advanced have 18+6 recipes
  and intact `CrystallizingEmiRecipe` registration.

### (c) Texture/lang refs to deleted assets — 0 broken (4 stale refs)

- P2b does **not** delete the PNGs or lang keys, so nothing dangles at runtime.
- Stale EMI-side refs to remove with the categories: `DoomgateEmiCategories.java` `L19` LIQUIDIZER_TEXTURE
  → `textures/gui/jei/naquadah_liquidizer_gui.png`, `L20` HEAVY_LIQUIDIZER_TEXTURE →
  `textures/gui/jei/heavy_naquadah_liquidizer_gui.png`; category title keys at `L27`
  `block.doomgate.naquadah_liquidizer` and `L29` `block.doomgate.heavy_naquadah_liquidizer`
  (`en_us.json:311–312`, still present at ec70417 and worktree).
- No other translatable keys in compat/emi reference liquidizing (only the two titleKey strings above).
- The two stale PNGs are now unreferenced in Java (JEI category deleted, EMI constants stripped); safe to
  drop in a later asset pass or leave harmlessly. Lang keys likewise stale but harmless.

## 3. Reviewer nits (SJ-EMI-REVIEW bf3a90c)

1. **Dead `getRecipeManager()` null guard — remove in fix wave.**
   `DoomgateEmiPlugin.java` ec70417 `L39–40` (`if(recipeManager == null) return;`) is unreachable:
   `EmiRegistryImpl.getRecipeManager()` dereferences `client.level` before returning, and EMI's reload worker
   bails on null world/recipe manager before plugins run. Same reasoning applies to the defensive
   `registryAccess == null` guard (`L41–43`); harmless, but it can be simplified/kept. Recommended cleanup:
   drop `L39–40` (current worktree `L34–35`), keep or drop `L41–43` consistently. No behavior change.
2. **`nbt_retaining_shaped_recipe` uncovered — accepted JEI-parity gap.**
   Verified at ec70417/worktree: `SGJourneyJEIPlugin.java` has **zero** references to
   `NBTRetainingShapedRecipe` / `RecipeTypeInit.NBT_RETAINING_SHAPED_RECIPE_TYPE` (only `RecipeTypeInit`
   registers the type/serializer; two recipes use it: `recipe/crystal_interface.json` and
   `recipe/advanced_crystal_interface.json`). JEI plugin has no category for it either, so EMI is at parity.
   Disposition: **accept gap**, do not add a wrapper in this cleanup wave; track as optional future parity
   work (SJ-EMI-NOTE §3A.4 low priority), add to both JEI and EMI if ever covered.

## 4. Precise cleanup edit list for post-P2b fix wave

`compat/emi/LiquidizingEmiRecipe.java` — **delete file** (already `D` in worktree).

`compat/emi/DoomgateEmiCategories.java` — remove:
- `LIQUIDIZER_TEXTURE` (`L19`), `HEAVY_LIQUIDIZER_TEXTURE` (`L20`)
- `NAQUADAH_LIQUIDIZING` category (`L26–27`), `HEAVY_NAQUADAH_LIQUIDIZING` category (`L28–29`)
Keep `CRYSTALLIZER_TEXTURE`, `ADVANCED_CRYSTALLIZER_TEXTURE`, `CRYSTALLIZING`, `ADVANCED_CRYSTALLIZING`,
`category(...)` helper. Category IDs removed: `doomgate:naquadah_liquidizing`,
`doomgate:naquadah_heavy_liquidizing`. No changes to crystallizing IDs/title keys.

`compat/emi/DoomgateEmiPlugin.java` — remove:
- `L14` `LiquidizingRecipe` import
- `L29–30` `registry.addCategory(...)` for both liquidizing categories
- `L34–35` `registry.addWorkstation(...)` for both liquidizers
- `L59–71` both liquidizing `getAllRecipesFor(...)` loops
- Nit: remove dead `if(recipeManager == null) return;` guard (`L39–40` at ec70417; worktree `L34–35`)
Keep crystallizing/advanced category, workstation, and recipe loops.

`compat/emi/CrystallizingEmiRecipe.java` — **no edits.**

Lang keys: none added/required for EMI after cleanup; the two removed title keys
(`block.doomgate.naquadah_liquidizer`, `block.doomgate.heavy_naquadah_liquidizer`) are existing block-name
entries in `assets/doomgate/lang/en_us.json` `L311–312` and may be pruned in the broader P2b asset pass,
not required for EMI compile or runtime.

Assets: two stale GUI PNGs (`naquadah_liquidizer_gui.png`, `heavy_naquadah_liquidizer_gui.png`) can be
removed in the asset pass or left; EMI no longer references them.

`build.gradle`: **untouched** (compileOnly EMI dependency stays).

## 5. Verification recipe for fix wave

1. Build green: `./gradlew compileJava` (and release `./gradlew build` in doomgate-sj after P2b commit);
   confirm zero errors from `compat/emi` and `RecipeTypeInit`.
2. Orphan grep: `git grep -niE 'liquidiz' -- src/main/java/io/github/lo3chan/doomgate/compat/emi/` must
   return **no code hits** (only allowed: historical comments if any added; current worktree = 0).
   Also grep `NAQUADAH_LIQUIDIZING|HEAVY_NAQUADAH_LIQUIDIZING|LIQUIDIZING_TYPE|HEAVY_LIQUIDIZING_TYPE|LiquidizingEmiRecipe`
   in `compat/emi/` = 0.
3. Jar check: EMI wiring contains only `DoomgateEmiPlugin`, `DoomgateEmiCategories`, `CrystallizingEmiRecipe`
   (plus inner classes); `liquidiz` absent from `compat/emi/*.class`; 0 `dev/emi` classes bundled.
4. Regression sanity: crystallizing categories still register and display 18+6 recipes; `build.gradle`
   diff empty; no edits outside `compat/emi` required for this cleanup (P2b owns the rest).
5. Optional cleanup report: `git grep -niE 'liquidiz' -- src/main/resources/assets/doomgate/lang/en_us.json`
   and `ls src/main/resources/assets/doomgate/textures/gui/jei/` note remaining stale keys/PNGs as
   non-blocking P2b residuals.
