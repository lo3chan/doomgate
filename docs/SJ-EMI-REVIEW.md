# SJ-P2c EMI plugin review — doomgate-sj ec70417 (Muse, cross-check of Flash)

Reviewed commit: `ec70417` (`[port-2c] EMI plugin for crystallizing recipes`, 5 files) in doomgate-sj, via `git show ec70417` (stable snapshot; working tree has parallel uncommitted P2b edits — see §5). Cross-read: SJ JEI categories/plugin and recipe classes at ec70417, `docs/SJ-EMI-NOTE.md`, and pack jar `aeroscapes-server/mods/emi-1.1.24+1.21.1+neoforge.jar` via `javap` (plus `javap -c` where semantics matter).

**Verdict: SHIP ec70417** (in the push batch, sequenced after the P2b liquidizing strip in §5 is finished — that strip, not this commit, is the only breakage risk). No API-signature or semantics blockers.

## 1. API correctness (javap vs builder usage — all match)

Pack EMI jar is **byte-identical** (md5 `e4aede758ec7c675d2255234df7ed4ff`) to the Gradle-cache compile jar for `maven.modrinth:emi:5sIPA1To`, so the javap'd API is exactly the compile-time and runtime API.

| Call | javap signature | Builder usage |
|---|---|---|
| `EmiRegistry.addCategory` | `(EmiRecipeCategory)V` | ✓ 4 categories |
| `EmiRegistry.addWorkstation` | `(EmiRecipeCategory, EmiIngredient)V` | ✓ `EmiStack.of(BlockInit.X.get())` → `EmiStack.of(ItemLike)` (Block is ItemLike; same pattern as JEI `new ItemStack(block)` catalysts, now block-item workstation stacks — correct semantics, cf. `EmiRecipes.addWorkstation` map-of-lists) |
| `EmiRegistry.addRecipe` | `(EmiRecipe)V` | ✓ wrappers extend `BasicEmiRecipe` |
| `EmiRegistry.getRecipeManager` | `()RecipeManager` (`client.level.getRecipeManager()`) | ✓ called; dead null-guard, see nit §3 |
| `EmiRecipeCategory` ctor | `(ResourceLocation, EmiRenderable)` (+3 variants) | ✓ `EmiStack.of(icon)` is an `EmiRenderable`; anonymous `getName(): Component` override matches javap |
| `BasicEmiRecipe` ctor | `(EmiRecipeCategory, ResourceLocation, int, int)`; mutable `Lists.newArrayList()` inputs/catalysts/outputs; inherited `getId/getCategory/getInputs/getCatalysts/getOutputs/getDisplayWidth/Height` | ✓ builder fills lists in ctor, does not override getters. Correct |
| `WidgetHolder.addTank` | `(EmiIngredient,int,int,int,int,int)` → `TankWidget(...,long amount)` | ✓ passes fluid amount as amount (full-tank parity with JEI `setFluidRenderer(amount,false,16,52)`) |
| `WidgetHolder.addSlot` | `(EmiIngredient,int,int)SlotWidget` | ✓ |
| `WidgetHolder.addTexture` | `(ResourceLocation,int×6)`; 7-arg ctor defaults region=w/h, texture 256×256 | ✓ PNGs are 256×256, region 176×85 @0,0 |
| `SlotWidget.catalyst(boolean)` / `recipeContext(EmiRecipe)` | both return `SlotWidget` | ✓ chained correctly; `TankWidget.recipeContext(this)` inherits it (liquid output tank) |
| `EmiStack.of(Fluid,long)` / `of(ItemStack)` / `of(ItemLike)` | as javap'd | ✓ (int fluid amount widens to long). `of(ItemStack)` extracts item+components+count (`ItemEmiStack` ctor from `getCount()`) — no shared-reference mutation of the recipe's result stack; output count preserved |
| `EmiIngredient.of(Ingredient,long)` / `of(Ingredient)` | as javap'd | ✓ |
| `EmiPlugin.register(EmiRegistry)`; `EmiRecipe.getBackingRecipe():RecipeHolder<?>` default | — | ✓ plugin implements the one abstract method; wrappers override `getBackingRecipe()` returning the holder (also enables EMI recipe-tree/back-reference) |

## 2. Recipe-type lookup — CORRECT

Builder uses `recipeManager.getAllRecipesFor(RecipeTypeInit.CRYSTALLIZING_TYPE.get())` (and ADVANCED/LIQUIDIZING/HEAVY equivalents). `RecipeTypeInit` registers those holders as `() -> CrystallizingRecipe.Crystallizer.TYPE` etc. — the **registered singleton type objects**, identical to the objects the SJ JEI plugin passed directly (`CrystallizingRecipe.Crystallizer.TYPE`). No new `RecipeType<>(ResourceLocation)` instances. Lookup cannot return empty on type-identity grounds. (Builder uses modern `getAllRecipesFor`; task's "`getRecipesFor`" is the pre-1.21 name — same manager, correct API.)

Category IDs mirror type IDs via `sgjourneyLocation(...)` (MODID=`doomgate`): `crystallizing`, `advanced_crystallizing`, `naquadah_liquidizing`, **`naquadah_heavy_liquidizing`** — the last matches serializer ID, JEI `RECIPE_ID`, and data dir `recipe/naquadah_heavy_liquidizing/`. No heavy-liquidizing id/name mismatch.

Titles: `block.doomgate.crystallizer|advanced_crystallizer|naquadah_liquidizer|heavy_naquadah_liquidizer` all present (`en_us.json:309-312` at ec70417).

## 3. Wrapper semantics vs JEI — faithful

- **Crystallizing** (JEI `CrystallizingRecipeCategory.setRecipe` vs `CrystallizingEmiRecipe`): tank @34,17 (fluid, JEI INPUT), slot0 @71,17 INPUT, slot1 @55,53, slot2 @87,53, output @112,36 — positions identical. Deplete handling identical in both list-membership and rendering: JEI `deplete ? INPUT : CATALYST` ⇄ EMI `inputs.add` vs `catalysts.add` **and** `.catalyst(!depletePrimary())` / `(!depleteSecondary())`. Fluid is a consumed input in both (not catalyst) ✓. Input display counts = `getAmountInSlot(i)` in both (JEI sets stack counts; EMI `EmiIngredient.of(ing, amountInSlot)`) ✓. Output = `getResultItem(registryAccess)` count preserved ✓ (all bundled outputs count 1). Imperfection vs JEI is an improvement: EMI shows the full `Ingredient` alternatives cycling instead of JEI's `getItems()[0]` only.
- **Advanced variant**: JEI uses the same abstract category for both (3 ingredients, same layout; only type/texture/icon differ). One EMI wrapper for both is therefore correct — there is no 2-input difference. `getIngredients()` always yields 3 slots (`NonNullList` in ctor) for both types, so `get(0/1/2)` is safe.
- **Liquidizing** (JEI `LiquidizingRecipeCategory`): INPUT tank @34,17, INPUT item @62,17, OUTPUT tank @90,17 ⇄ EMI identical positions/roles (`inputs=[fluid,item]`, `outputs=[outputFluid]`). Item amount 1 is correct — `LiquidizingRecipe` has no per-slot amount field (JEI used the raw `getItems()[0]` count, default 1).
- **Catalyst coverage caveat (data, not code)**: all 24 bundled crystallizing recipes (18+6) have `deplete:true` for primary+secondary, so the catalyst branch is unexercised by shipped data — but the code path is faithful to JEI and will honor datapack `deplete:false`. No field misreads: builder uses only `getInputFluid()`, `getIngredients()`, `getAmountInSlot`, `depletePrimary/Secondary`, `getResultItem`, `getOutputFluid` — all exist with those semantics at ec70417; `LiquidizingRecipe` has no result item (returns EMPTY) and builder correctly does not read one.

Nit (non-blocking): `DoomgateEmiPlugin`'s `if (recipeManager == null) return;` guard is dead — `EmiRegistryImpl.getRecipeManager()` dereferences `client.level` unconditionally, so a pre-world call would NPE inside EMI before the guard. Unreachable in EMI's real flow: `EmiReloadManager$ReloadWorker` bails ("World is null" / "Recipe Manager is null") before invoking any plugin when level/manager is null. Same for the `registryAccess == null` guard (level is non-null whenever register runs). Harmless defensive code; no fix needed.

Known inherited gap (not a regression): `nbt_retaining_shaped_recipe` (2 recipes) gets no EMI category — the JEI plugin has none either; flagged low-priority in SJ-EMI-NOTE §3A.4.

## 4. Registration flow & server safety — correct

- **Discovery**: EMI's `EmiAgnosNeoForge.getPluginsAgnos()` scans `ModFileScanData` annotation data for `dev/emi/emi/api/EmiEntrypoint` and instantiates classes assignable to `EmiPlugin` (javap/strings verified, incl. its "does not implement EmiPlugin" guard). `DoomgateEmiPlugin` is public, no-arg, `implements EmiPlugin`, annotated ✓, and present in the built jar ✓. `@EmiEntrypoint` itself carries no explicit `@Retention/@Target` (javap -v: only SourceFile) → CLASS-retention default; irrelevant because discovery is ASM-level over class files (same mechanism as EMI's own `VanillaPlugin`).
- **Client-only invocation**: `register()` runs only from EMI's client reload worker (level checked, §3); EMI's client subscribers are `Dist.CLIENT`. The plugin's `Minecraft` reference lives solely inside `register()`.
- **Server safety (builder claim verified)**: `git grep dev.emi ec70417` hits only the 4 compat/emi files; zero references outside `compat/emi` (main mod class clean). `build.gradle:188` is `compileOnly ("maven.modrinth:emi:5sIPA1To")` — no `runtimeOnly`/`implementation`. Built jar `doomgate-1.21.1-0.6.57-doomgate1.jar` contains the 5 compat/emi classes and **0 `dev/emi` classes** (counted). If EMI is absent, nothing ever loads the compat classes — same proven pattern as the existing JEI plugin.

## 5. Textures & post-ec70417 (P2b) state

- All 4 textures exist at ec70417: `assets/doomgate/textures/gui/jei/{crystallizer,advanced_crystallizer,naquadah_liquidizer,heavy_naquadah_liquidizer}_gui.png` — precisely `crystallizer_gui.png`, `advanced_crystallizer_gui.png`, `naquadah_liquidizer_gui.png`, `heavy_naquadah_liquidizer_gui.png`, all 256×256, namespace `doomgate` via `sgjourneyLocation` ✓. (Advanced/heavy PNGs are byte-identical blobs to the normal ones upstream — JEI parity, cosmetic only.)
- **Git log since ec70417 is empty** (ec70417 is doomgate-sj HEAD; no commits after it). The P2b strip exists only as **uncommitted working-tree changes** at review time. In that snapshot: crystallizing JSONs are **unchanged** (still `liquid_naquadah`×18 / `heavy_liquid_naquadah`×6 — no water rebalance landed yet), but P2b has deleted the liquidizing stack (`LiquidizingRecipe.java`, JEI `LiquidizingRecipeCategory`, liquidizer blocks/entities, `RecipeTypeInit` liquidizing holders, `FluidInit` naquadah fluids) **and** `compat/emi/LiquidizingEmiRecipe.java`, while `DoomgateEmiPlugin.java`/`DoomgateEmiCategories.java` in the worktree still reference the deleted class/types/blocks — **the worktree currently does not compile**. P2b must strip the liquidizing categories/workstations/loops from plugin+categories before committing. This does not impugn ec70417 (self-consistent, built jar verifies), but push-batch sequencing must land P2b's EMI cleanup together with its deletions.
- **Water rebalance readiness**: builder claim verified — both wrappers read fluid dynamically from the recipe instance (`recipe.getInputFluid()` → `EmiStack.of(fluid, amount)`; liquidizing also `getOutputFluid()`); no hardcoded naquadah fluid anywhere in compat/emi. Changing JSON `input_fluid` to water (or the serializer defaults in `CrystallizingRecipe`/`AdvancedCrystallizerSerializer`, which P2b still owes) flows through EMI display automatically.

## Bottom line

API-perfect against the exact pack jar, recipe-type lookup uses the registered singletons, deplete/catalyst/layout/count semantics faithfully mirror JEI, discovery+server-safety claims all verified against the built jar. **Ship ec70417**; worst issue is sequencing — hold the push until P2b's commit also removes the liquidizing EMI references its deletions orphan. Minor nits: dead null-guard in plugin (unreachable via EMI flow), `nbt_retaining_shaped_recipe` uncovered (JEI parity).
