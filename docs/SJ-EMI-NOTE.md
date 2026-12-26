# SJ custom recipes in EMI 1.1.24 (aeroscapes pack) — compat check

## 1. Verdict

**Not viewable as-is.** SJ (and the `doomgate` fork) ships only a JEI plugin (`@JeiPlugin`). The aeroscapes pack has EMI `1.1.24+1.21.1+neoforge.jar` and **no JEI mod**. EMI does not bundle a JEI API shim, and its JEMI bridge is inert unless the real JEI mod is installed. All 26 custom recipe JSONs (18 `crystallizing`, 6 `advanced_crystallizing`, 1 `naquadah_liquidizing`, 1 `naquadah_heavy_liquidizing`) plus 2 `nbt_retaining_shaped_recipe` entries have no category in EMI. The four JEI categories (`Crystallizer`, `AdvancedCrystallizer`, `NaquadahLiquidizer`, `HeavyNaquadahLiquidizer`) never register.

## 2. Evidence

- **EMI jar has zero `mezz.jei.*` classes.** `jar tf emi-1.1.24+1.21.1+neoforge.jar | grep -c '^mezz/'` = **0**. No `META-INF/jarjar`, no nested JEI API jar, no `META-INF/services` entry. `neoforge.mods.toml` depends only on `neoforge`.
- **EMI's `jemi` package is an adapter that requires JEI to be present.** 42 entries under `dev/emi/emi/jemi/`; `JemiPlugin` is `public class JemiPlugin implements mezz.jei.api.IModPlugin, dev.emi.emi.api.EmiPlugin`; `JemiRecipeLayoutBuilder implements mezz.jei.api.gui.builder.IRecipeLayoutBuilder`, etc. `dev/emi/emi/mixin/jei/PluginCallerMixin` is `@Pseudo @Mixin(targets = "mezz.jei.library.load.PluginCaller")` and only runs when JEI's `PluginCaller` exists. Nothing outside `jemi` references the jemi package; JEMI is only reachable through JEI's plugin loader/mixin, not EMI's own discovery.
- **EMI plugin discovery is annotation-based.** `EmiAgnosNeoForge` scans `ModFileScanData` annotations for `dev.emi.emi.api.EmiEntrypoint`, then loads classes assignable to `dev.emi.emi.api.EmiPlugin`. `VanillaPlugin` is the only built-in plugin using `@EmiEntrypoint`. SJ's plugin uses `mezz.jei.api.JeiPlugin` instead, and its JEI imports are `compileOnly` + dev `runtimeOnly` in `build.gradle` (no JEI classes bundled in the SJ/fork jar).
- **No JEI mod anywhere in the pack.** Scanned all 159 jars in `aeroscapes-server/mods`, 26 in `client/mods`, 7 in `mods_disabled`: **0** contain `mezz/jei/api/IModPlugin.class`. Without those API classes on the classpath, SJ's `SGJourneyJEIPlugin` cannot even load (and unlike JEI, EMI will not discover it).
- **Custom recipe type inventory in SJ source:** `RecipeTypeInit` registers `crystallizing`, `advanced_crystallizing`, `naquadah_liquidizing`, `naquadah_heavy_liquidizing`, `nbt_retaining_shaped_recipe`. Fork `doomgate-sj` (port-2a) uses the same counts with `doomgate:*` type strings. `CrystallizerEntity.isDesiredInputFluid()` derives the fluid from `recipe.getInputFluid()`, so water-based rebalance recipes work dynamically; only discoverability is missing.
- **Patchouli is also absent from the pack.** No jar in `mods` (159), `client/mods` (26), or `mods_disabled` (7) contains `vazkii/patchouli/PatchouliMod.class`, and there is no `*patchouli*` jar anywhere under `aeroscapes-server`. BetterEnd/BetterNether/Croptopia ship bundled Patchouli *book assets* only, not the mod. So the existing Patchouli book is currently unreachable in-game, independent of its TODO pages.
- **SJ Patchouli book state (fork and upstream):** `assets/<ns>/patchouli_books/stargate_journey/` — 5 categories, **37 entries**, 43 JSON files total (incl. `book.json` + categories). **21 of 37 entries contain `"TODO"`** (23 TODO pages), including `getting_started/making_stargates`, `naquadah`, `dhds` (3 pages: Dialing/Energy/Crystal Technology), `iris`, `addresses`, `interfacing`, `stargate_upgrades`, `stargate_variants`, `stargates_and_dialing`, all 9 `interfacing/*`, `stargate/stargate_network`, both `technology/naquadah_generator_mark_i/ii`. Only 16 entries have real text (finding_stargate, archeology, planets, per-variant stargate/DHD pages).

## 3. Minimal fork-side fix options (ranked)

### A. Fork EMI plugin (recommended — actual discoverability path)

Add a small native EMI plugin in `doomgate-sj`; keep the JEI plugin as-is. Add `compileOnly` EMI dependency (`emi-neoforge` 1.1.24+1.21.1, maven `dev.emi:emi-neoforge:1.1.24+1.21.1` or local jar) alongside the existing JEI `compileOnly`.

Template for ONE category (`crystallizing`; repeat for `advanced_crystallizing`, then liquidizing):

1. `DoomgateEmiPlugin implements dev.emi.emi.api.EmiPlugin`, annotated `@dev.emi.emi.api.EmiEntrypoint` (discovered by EMI's NeoForge `ModFileScanData` scan; no `META-INF/services` needed). `register(EmiRegistry registry)`:
   - `registry.addCategory(CrystallizingEmiCategory.CRYSTALLIZING);`
   - `registry.addWorkstation(CrystallizingEmiCategory.CRYSTALLIZING, EmiStack.of(BlockInit.CRYSTALLIZER.get()));`
   - iterate `registry.getRecipeManager().getAllRecipesFor(RecipeTypeInit.CRYSTALLIZING_TYPE.get())`, add `new CrystallizingEmiRecipe(holder)`.
2. Category constants: `new EmiRecipeCategory(StargateJourney.sgjourneyLocation("crystallizing"), EmiStack.of(BlockInit.CRYSTALLIZER.get()))` (fork `sgjourneyLocation()` already resolves namespace `doomgate`; id matches recipe type `doomgate:crystallizing`). Same pattern for `advanced_crystallizing` + `BlockInit.ADVANCED_CRYSTALLIZER`, `naquadah_liquidizing` + `BlockInit.NAQUADAH_LIQUIDIZER`, `naquadah_heavy_liquidizing` + `BlockInit.HEAVY_NAQUADAH_LIQUIDIZER`.
3. `CrystallizingEmiRecipe implements EmiRecipe` (or extends `BasicEmiRecipe`, 176×85):
   - `getId()` = `holder.id()`; `getInputs()` = `List.of(EmiStack.of(recipe.getInputFluid().getFluid(), recipe.getInputFluid().getAmount()), EmiIngredient.of(recipe.getIngredients().get(0)).setAmount(...), ...)`; non-depleting primary/secondary go in `getCatalysts()` or inputs with `.catalyst` slot rendering; `getOutputs()` = `List.of(EmiStack.of(recipe.getResultItem(mc.level.registryAccess())))`.
   - `addWidgets(WidgetHolder w)`: `w.addTexture(guiTexture, 0, 0, 176, 85, 0, 0)`; `w.addTank(fluidInput, 34, 17, 16, 52, ...)`; `w.addSlot(item1, 71, 17)`; `w.addSlot(item2, 55, 53).catalyst(!recipe.depletePrimary())`; `w.addSlot(item3, 87, 53).catalyst(!recipe.depleteSecondary())`; `w.addSlot(output, 112, 36).recipeContext(this)`.
   - Reuse existing textures `assets/doomgate/textures/gui/jei/{crystallizer,advanced_crystallizer,naquadah_liquidizer,heavy_naquadah_liquidizer}_gui.png`.
   - `CrystallizingRecipe` exposes `getInputFluid()` (FluidStack), `getIngredients()` (3), `getAmountInSlot(int)`, `depletePrimary()`, `depleteSecondary()`, result via `getResultItem(registryAccess())`.
4. Optional later: `EmiRecipeHandler` for shift-click fill (JEI had none either; transfer handlers are commented out), `EmiInfoRecipe` for chain text, and wrapper for `nbt_retaining_shaped_recipe` (2 recipes; low priority).

**Effort:** crystallizing-only ≈ 2 classes (~80–120 LoC) + 0.5 day including client smoke test; all 4 categories ≈ 3–4 classes (~150–250 LoC), ~0.5–1 day. No datapack/recipe JSON changes required.

### B. Patchouli guide pages (data-only, but blocked on adding Patchouli to pack)

Writing pages is pure JSON in the fork book, **but the pack has no Patchouli jar**, so pages are invisible until Patchouli (client+server mod) is added to `aeroscapes-server` (or another guide mod replaces it). If approved:

- Fill the rebalance-chain pages already stubbed:
  - `entries/getting_started/naquadah.json` — raw naquadah → liquid naquadah (liquidizer), refined naquadah, naquadah crystals, fluids.
  - `entries/getting_started/dhds.json` "Crystal Technology" page (and optionally Energy/Dialing) — crystal_base, crystallizer loop, water/liquid_naquadah distinction, advanced crystallizer.
  - `entries/getting_started/making_stargates.json` — classic gate block counts (14 ring / 9 chevron / 1 base), multiblock already present.
  - `entries/getting_started/iris.json` — iris crafting/installation.
  - New `entries/getting_started/crystallizing.json` (or under `technology/`) — reaction_chamber → crystallizer → advanced_crystallizer, water as crystallizing fluid, recipe walkthrough with `patchouli:crafting`/`spotlight` pages and text (Patchouli has no native page type for custom `crystallizing` recipes; recipe viewing still needs Option A or text tables).
- Remaining TODO entries (`stargates_and_dialing`, `addresses`, `interfacing`, `advanced_crystal_interface`, etc.) are independent polish, not required for the rebalance chain.

**Effort:** 4–5 pages ~1–2 hours data-only, but adding/validating a new mod dependency to the pack is the real cost; not sufficient for recipe viewing without Patchouli.

## 4. Recommendation for Phase-2c (rebalance + polish)

1. **Build Option A first**, crystallizing + advanced_crystallizing categories (covers the entire rebalanced water-based chain; 24 of 26 custom recipes). It is the only fix that makes SJ recipes discoverable in EMI where players already look, and it is fork-contained (~1 day incl. client verification). Then add the 2 liquidizing categories (~1–2h).
2. **Option B second/parallel only if Patchouli is approved for the pack.** The TODO book is worth filling (data-only), but do not count it as a fix until a Patchouli jar is actually present in `mods/`; otherwise pages ship dead content. If the pack must remain unmodified, put chain-summary text into `EmiInfoRecipe` entries inside the EMI plugin instead of relying on Patchouli.
3. Keep the JEI plugin untouched for upstream parity; if JEI is ever added to the pack, EMI's JEMI can bridge it, but do not rely on that for aeroscapes today.
