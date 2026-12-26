# SJ-P2c NIT guard-removal review — doomgate-sj 1d1af44 (Hy, cross-check of Flash)

Reviewed commit: `1d1af44` (`[port-2c] Remove dead EMI plugin guards (EMI-REVIEW nits)`) via `git show 1d1af44` only; working tree of doomgate-sj has parallel P2b strip WIP and was not touched. Cross-checked against `docs/SJ-EMI-REVIEW.md` §3 nit (exact prescription) and the pack EMI jar `aeroscapes-server/mods/emi-1.1.24+1.21.1+neoforge.jar` via `javap -c -p`.

**Verdict: CORRECT** (safe simplification, exact prescription match, no out-of-scope edits).

## 1. Exact diff — only the two guard removals + `registryAccess` simplification

`git show --stat 1d1af44`: `1 file changed, 1 insertion(+), 5 deletions(-)` — only `src/main/java/io/github/lo3chan/doomgate/compat/emi/DoomgateEmiPlugin.java`. Nothing else in the diff.

Removed lines:
```java
		if(recipeManager == null)
			return;
		HolderLookup.Provider registryAccess = minecraft.level != null ? minecraft.level.registryAccess() : null;
		if(registryAccess == null)
			return;
```
Added line:
```java
		HolderLookup.Provider registryAccess = minecraft.level.registryAccess();
```
Context lines unchanged (`Minecraft minecraft = Minecraft.getInstance();`, `RecipeManager recipeManager = registry.getRecipeManager();`, and all category/workstation/recipe loops). No formatting, import, or logic edits beyond the prescription.

## 2. Prescription match and safety of `minecraft.level.registryAccess()`

`SJ-EMI-REVIEW.md` §3 nit prescribes exactly: `if (recipeManager == null) return;` is dead because `EmiRegistryImpl.getRecipeManager()` dereferences `client.level` unconditionally, so a pre-world call NPEs inside EMI before the guard; `EmiReloadManager$ReloadWorker` bails before invoking any plugin when level/recipeManager is null; same for the `registryAccess == null` guard (level non-null whenever register runs). Builder removed BOTH guards and folded the ternary into `minecraft.level.registryAccess()`.

Re-verified against the jar (one link in the chain, plus caller sweep):
- `dev.emi.emi.registry.EmiRegistryImpl.getRecipeManager()`: `getstatic Minecraft.client → getfield Minecraft.level → invokevirtual ClientLevel.getRecipeManager() → areturn` — unconditional `client.level` dereference, no null check; the `recipeManager == null` guard was unreachable dead code (it could not see null; EMI would NPE first).
- `dev.emi.emi.runtime.EmiReloadManager$ReloadWorker.run()`: checks `Minecraft.getInstance().level` (`ifnull → warn "World is null" → return`) and `level.getRecipeManager()` (`ifnull → warn "Recipe Manager is null" → return`) at bytecode offsets 88–125, before constructing `EmiRegistryImpl` (372–379) and before the only `EmiPlugin.register(EmiRegistry)` invokeinterface at 436–448 (wrapped in `catch (Throwable)` that logs a warning and triggers reload restart if `restart` is set).
- Caller sweep over all `.class` entries in the jar for `EmiPlugin.register` / `(Ldev/emi/emi/api/EmiRegistry;)V`: only `ReloadWorker` invokes it (`EmiPlugin` declares it; `EmiAgnosNeoForge` instantiates plugins for discovery without calling `register`; `VanillaPlugin`/`JemiPlugin` references are their own implementations/super calls). No title-screen or other early `register` path exists.

Therefore `minecraft.level` is non-null whenever `register()` is called by EMI, and `ClientLevel.registryAccess()` is non-null; the simplification cannot introduce an NPE at client startup. The only theoretical residual is an external thread nulling `Minecraft.level` between the ReloadWorker pre-check and the plugin call (a reload-thread race that equally affects EMI's own `getRecipeManager()` and all plugins; the old ternary would merely have silently skipped recipe registration, not prevented an EMI-side NPE). Not a practical risk. **Correct, not risky-correct.**

## 3. Scope check

- `git show --stat 1d1af44` = 1 file ✓ (only `DoomgateEmiPlugin.java`).
- `git grep -n -i 'liquidiz' 1d1af44 -- compat/emi` = 0 matches ✓ (no liquidizing references introduced or altered by the commit; the liquidizing loops still present in the committed file date from `ec70417` and are unchanged, to be handled by parallel P2b strip).

## Bottom line

Exact 1:1 implementation of the SJ-EMI-REVIEW §3 nit, verified safe by EMI jar bytecode (`ReloadWorker` null-level pre-check before the sole `register` call; unconditional `client.level` in `EmiRegistryImpl.getRecipeManager()`). Worst issue: none — purely a dead-guard removal; P2b sequencing (orphaned liquidizing EMI references from the strip) remains the separate pre-existing push concern from §5 of the earlier review.
