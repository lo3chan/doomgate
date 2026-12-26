# SJ-P2c-POST — Post-strip EMI asset/recipe snapshot check (DeepSeek Flash)

Verifier: SJ-P2c-POST, read-only snapshot on `doomgate-sj` (P2b strip executor active in
parallel; nothing edited/committed there, no build run). Cross-read: `SJ-EMI-REVIEW.md`,
`SJ-EMI-CLEANUP-REVIEW.md`, `SJ-BALANCE.md`. This doc + commit live only in `vanilla-stargate`.

**Snapshot:** `2026-12-26T21:58Z` (UTC). `doomgate-sj` `HEAD` = `78718fb` (worktree dirty,
1237 status lines, P2b in flight). All findings are point-in-time.

**Verdict: EMI plugin post-strip is coherent.** Crystallizing categories, wrapper, workstations,
recipe types, JEI textures and lang keys all line up with the post-balance water/lava recipes;
liquidizing EMI code and recipes are gone. No missing assets. Only open item is the previously
flagged dead-guard nit (still present, non-blocking).

## 1. Crystallizing recipes — fluids (post-balance)

24 typed recipes under `data/doomgate/recipe/`:

| Recipe type | `input_fluid` | Amount | Count |
|---|---|---|---:|
| `doomgate:crystallizing` | `minecraft:water` | 100 mB | 18 |
| `doomgate:advanced_crystallizing` | `minecraft:lava` | 100 mB | 6 |

Method: JSON parse of all `recipe/**/*.json` with `type` containing `crystallizing`. Zero
`naquadah` / `heavy_liquid_naquadah` fluid ids remain in any crystallizing recipe. Matches
`SJ-BALANCE.md` §3.1/§3.4 (`water` basic, `lava` advanced). The 2 shaped block recipes
(`crystallizer.json`, `advanced_crystallizer.json`) also match balance (water buckets / lava
buckets respectively); total modified crystallizing-family files = 26.

Wrapper dynamic-read check: `CrystallizingEmiRecipe.java` reads
`recipe.getInputFluid()` → `fluidStack.getFluid()`/`getAmount()` (no fluid id literal) and
`recipe.getIngredients()` / `getAmountInSlot()` dynamically. `grep -rniE 'naquadah|liquidiz'`
over `compat/emi/` = **0 hits** (3 files); no hardcoded water/lava/naquadah fluid id anywhere in
the wrapper or categories.

## 2. EMI-referenced JEI textures (worktree)

`DoomgateEmiCategories.java:17–18` references (namespace `doomgate` via
`StargateJourney.sgjourneyLocation`, MODID=`doomgate`; both category icons
`BlockInit.CRYSTALLIZER` / `ADVANCED_CRYSTALLIZER` still exist):

| Referenced path (`assets/doomgate/…`) | Status |
|---|---|
| `textures/gui/jei/crystallizer_gui.png` | **EXISTS** (2804 B, unmodified) |
| `textures/gui/jei/advanced_crystallizer_gui.png` | **EXISTS** (2804 B, unmodified) |

Missing: none. The two stale liquidizer JEI PNGs (`naquadah_liquidizer_gui.png`,
`heavy_naquadah_liquidizer_gui.png`) still sit in the folder but are unreferenced after the
category/constant removal (stale, non-blocking; optional cleanup). P2b's broad texture deletions
did not remove the crystallizer JEI backgrounds.

## 3. Liquidizing remnants in recipes / EMI

- Recipe JSON files with liquidizing types or names: **0**. `find
  data/doomgate/recipe -iname '*liquidiz*' -type f` returns nothing; `grep -rli liquidiz
  data/doomgate/recipe` = 0. The 4 deleted recipe files are confirmed `D` in `git status`:
  `naquadah_liquidizer.json`, `heavy_naquadah_liquidizer.json`,
  `naquadah_liquidizing/liquid_naquadah_from_raw_naquadah.json`,
  `naquadah_heavy_liquidizing/heavy_liquid_naquadah_from_pure_naquadah.json`. Empty leftover
  directories exist on disk only (not tracked; harmless, optional `rmdir`).
- `grep -ri liquidiz compat/emi/` = **0 hits** (not even comments). `LiquidizingEmiRecipe.java`
  remains deleted; categories/plugin diff vs `ec70417` removes only the liquidizing lines
  (matches cleanup review); `CrystallizingEmiRecipe.java` untouched.

## 4. Dead guard nit — STILL OPEN

`DoomgateEmiPlugin.java:33–35` still has `RecipeManager recipeManager =
registry.getRecipeManager(); if(recipeManager == null) return;` (lines 33–35 now; was 34–37 per
task) and lines 36–38 retain the `registryAccess == null` guard. P2b did not touch them (diff
shows them as untouched context). Harmless runtime/compile; add to final polish wave (optional).

## 5. Lang keys for EMI categories

Category titles use translatable keys (`Component.translatable(titleKey)` in
`DoomgateEmiCategories.category`):

| Key | `assets/doomgate/lang/en_us.json` |
|---|---|
| `block.doomgate.crystallizer` | **present** L309 = `"Crystallizer"` |
| `block.doomgate.advanced_crystallizer` | **present** L310 = `"Advanced Crystallizer"` |

`en_us.json` is unmodified vs HEAD at snapshot. Both keys resolve after the doomgate rename.
