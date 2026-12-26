# Wave 2 review — scaffold (297e9f7) + rename to Doomgate (9b80e9a)

Reviewer: independent subagent (review only; no source/build edits). Commits reviewed via `git show` plus current tree. `./gradlew build` re-run green. Dependency metadata verified from cached jars: IP `immersive-portals-neoforge-HbBv6YVB.jar` declares `modId="immersive_portals_core" version="6.0.7"`; SJ `sgjourney-QSnNrjQ6.jar` declares `modId="sgjourney" version="0.6.56"`. NeoForge API behavior verified against `neoforge-21.1.248-sources.jar` and FML `loader-4.0.43.jar`.

## Verdict table

| # | Checklist item | Verdict | Summary |
|---|---|---|---|
| 1 | NeoForge 21.1 correctness (`@Mod`, `ModContainer` config registration, spec sync, no deprecated FML) | **ISSUE** | **BLOCKER**: `DoomgateMod` constructor reads config values via `.get()` before configs are loaded → startup crash. **MAJOR**: `ModConfig.Type.COMMON` is not server-synced in NeoForge 21.1; only `SERVER` is. Registration call/API itself is correct and non-deprecated. |
| 2 | ModDevGradle setup (plugin, runs, IP/SJ dev runtime, unitTest) | **OK (notes)** | MDG 2.0.106; `client`/`server`/`gameTestServer`/`data` runs valid; `neoforge.enabledGameTestNamespaces` confirmed correct in NeoForge; IP has `localRuntime`; `unitTest` configured and test deps resolve (testframework 21.1.248, JUnit BOM 6.1.2). **MINOR**: SJ is `compileOnly` only — no `localRuntime`, so future SJ-compat dev runs cannot see SJ at runtime. |
| 3 | Dependency declarations (`mods.toml` optional deps, ranges, consistency) | **OK (notes)** | `immersive_portals_core` and `sgjourney` modids verified against the actual jars; `ordering="AFTER"`, `side="BOTH"`, version ranges `[6.0.7,)` / `[0.6.56,)` correct and compatible with NeoForge 21.1.248 / MC 1.21.1. Loader/NeoForge/MC ranges match `gradle.properties`; duplicate literals are consistent (MINOR drift risk). |
| 4 | Naming (`doomgate` everywhere) | **OK (notes)** | No `vanillagate` remains in tracked source/config/build scripts; `settings.gradle` `rootProject.name = 'doomgate'`, package/class rename consistent, jar base name `doomgate-1.21.1`. Only historical wave-1 docs retain old name (expected) and stale ignored jars remain under `build/libs/`. |
| 5 | Reproducibility / build / jar contents | **OK (notes)** | `./gradlew build` exits 0; `doomgate-1.21.1-0.1.0.jar` contains `io/github/lo3chan/doomgate/{DoomgateMod,CommonConfig}.class`, `META-INF/neoforge.mods.toml`, `pack.mcmeta`. Minor reproducibility nits: `mavenLocal()` first in `pluginManagement`, literal metadata duplication, no dependency verification/locking. |
| 6 | SPEC wave-2 promises not yet delivered | **Follow-ups** | See follow-up list below (no failures from these alone). |

## Issues

### BLOCKER-1 — Config values read in mod constructor before configs load
- **File:** `src/main/java/io/github/lo3chan/doomgate/DoomgateMod.java:17-23`
- `modContainer.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC, "doomgate-common.toml")` only registers the spec. In NeoForge 21.1, mod construction runs in `ModLoader.gatherAndInitializeMods(...)`; config files are loaded in the later `Config loading` init task (`CommonModLoader.begin`, which calls `ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.COMMON, ...)`).
- `ModConfigSpec.ConfigValue.get()` calls `getRaw()` → `Preconditions.checkState(loadedConfig != null, "Cannot get config value before config is loaded.")`. So the `LOGGER.info(..., CommonConfig.CONNECTION_DURATION_SECONDS.get(), ...)` call in the constructor throws `IllegalStateException` on client, dedicated server, GameTest server and datagen — i.e. the mod crashes at startup/first load (compile/build does not catch it).
- **Fix:** remove `.get()` from the constructor; log from an event after config load (e.g. `FMLCommonSetupEvent` / `ModConfigEvent.Loading` on the mod event bus) or log only static identity data in the constructor. Also note `modEventBus` is currently unused.

### MAJOR-1 — `COMMON` config is not synced; SPEC asks for server-synced where relevant
- **Files:** `src/main/java/io/github/lo3chan/doomgate/DoomgateMod.java:17`, `src/main/java/io/github/lo3chan/doomgate/CommonConfig.java:6` (javadoc "server-synced where relevant"), `SPEC.md:87-90` ("NeoForge config, server-synced where relevant").
- In NeoForge 21.1, `ConfigSync.syncConfigs()` syncs only `ModConfigs.getConfigSet(ModConfig.Type.SERVER)` (`net/neoforged/neoforge/network/ConfigSync.java`). `ModConfig.Type.COMMON` is loaded on both client and server independently and is not sent by the server; clients can hold different values from the server. Gameplay toggles here (`connectionDurationSeconds`, `allowInterdimensional`, `ipBridgeEnabled`, `fallbackTeleportEnabled`) are server-authoritative settings.
- **Fix:** register server-owned gameplay settings as `ModConfig.Type.SERVER` (keep truly client-needed/common values in COMMON if split), and correct the `CommonConfig` javadoc. Note that because `DoomgateMod` is the only loader class right now, this is not a crash — it is a spec/semantics mismatch.

### MINOR-1 — SJ has no dev runtime presence (`compileOnly` only)
- **File:** `build.gradle:104-105` (IP at `101-102` has both `compileOnly` and `localRuntime`; SJ has only `compileOnly`).
- Not a current failure (no SJ code yet; compile succeeds and runtime doesn't need SJ). However, when the SJ compat wave lands, `runServer`/`runClient`/`gameTestServer` will not have `sgjourney` on the runtime classpath, so the bridge cannot be exercised in dev runs; isolated compat classes would simply never load. Add `localRuntime("maven.modrinth:sgjourney:QSnNrjQ6")` before/with Wave 9.

### MINOR-2 — Dependency/version metadata duplicated as literals
- **Files:** `src/main/resources/META-INF/neoforge.mods.toml:7,17,24,31,38` vs `gradle.properties:15-23,29,35`.
- Values are currently consistent (`0.1.0`, `21.1.248`, `[1.21.1,1.22)`, `[4,)`, `[6.0.7,)`, `[0.6.56,)`), and `loaderVersion`/`minecraft`/`neoforge` ranges match. Risk is future drift when bumping `gradle.properties`; consider resource expansion or a validation task/tests. Not a blocker.

### MINOR-3 — Reproducibility nits
- `settings.gradle:3` puts `mavenLocal()` first in `pluginManagement`, which can shadow the ModDevGradle/NeoForge plugin artifacts depending on the local machine. Fine for local dev, weaker for reproducible builds. No dependency locking/verification; Modrinth dependencies are pinned by version ID (good).
- `build.gradle:67` uses the legacy `forge.logging.markers` system property (template carry-over; harmless, NeoForge still accepts legacy markers).

### MINOR-4 — Leftover artifacts
- `build/libs/` still contains `vanillagate-1.21.1-0.1.0{,-sources,-javadoc}.jar` from the pre-rename build (ignored by `.gitignore`, not in git). Run `./gradlew clean build` to drop them.
- Historical wave-1 docs (`docs/BRAINSTORM-hy41.md`, `docs/REVIEW-hy41-factcheck.md`) still mention VanillaGate/`vanillagate`; these are dated records, not active config/source. `docs/REVIEW-hy41-factcheck.md:3` already carries the rename/theme note; `BRAINSTORM-hy41.md` does not. No tracked source/build/config leftovers.
- `mods.toml` declares `license="MIT"` but there is no `LICENSE` file in the repo (minor housekeeping).

## Confirmed OK details

- `@Mod(DoomgateMod.MODID)` with `DoomgateMod(IEventBus, ModContainer)` constructor is a valid NeoForge 21.1 signature; imports use `net.neoforged.fml.common.Mod` and `net.neoforged.fml.ModContainer`; no deprecated FML/Forge APIs used.
- `registerConfig(Type, ModConfigSpec, String)` is the current API; file name `doomgate-common.toml` is consistent.
- `mods.toml`: `modLoader="javafml"`, `loaderVersion="[4,)"` matches FML 4.0.43; required `neoforge`/`minecraft` entries well-formed; optional deps `immersive_portals_core` + `sgjourney` use `type="optional"`, `ordering="AFTER"`, `side="BOTH"` (matches their own metadata side BOTH). IP bundles `q_misc_util`/`imm_ptl` in the same jar and is loaded via `immersive_portals_core`; no extra optional entry required.
- MDG `neoforge.runs`: `client()`/`server()`/`type="gameTestServer"`/`data()` all present; `data` run has `--mod doomgate --all --output src/generated/resources/ --existing src/main/resources/`; `neoforge.enabledGameTestNamespaces` spelling confirmed in `net/neoforged/neoforge/gametest/GameTestHooks.class` (`neoforge.enabledGameTestNamespaces`).
- `unitTest { enable(); testedMod = mods."${project.mod_id}" }` and `test { useJUnitPlatform() }` configured; `testRuntimeClasspath` resolves `net.neoforged:testframework:21.1.248`, `org.junit:junit-bom:6.1.2`, JUnit Jupiter 6.1.2.
- Current jar build: `doomgate-1.21.1-0.1.0.jar` (5,572 bytes uncompressed listing, 10 entries) contains only the `doomgate` package classes and expected resources; `pack.mcmeta` `pack_format: 34` correct for 1.21.1 resources.
- Rename commit `9b80e9a` updated package, class names, `MODID`, config filename, `mods.toml` modId/dependency tables, `gradle.properties` modid/name/description, `settings.gradle` rootProject.name, `pack.mcmeta` description, `SPEC.md` commands/theme consistently.

## Follow-ups (SPEC wave-2 / later, not failures)

1. **Registries skeleton missing:** SPEC wave plan `SPEC.md:111` promises "gradle/ModDevGradle, mod main, config, registries skeleton", but there are no `DeferredRegister`/`RegisterEvent` registrations (only main class + `CommonConfig`). Add with Wave 3 blocks/items.
2. **Missing SPEC config fields:** `requireDHD` (default false, `SPEC.md:88-89`) and optional `maxOpenGatesPerPlayer?` are not in `CommonConfig`; currently only 5 fields (`connectionDurationSeconds`, `allowInterdimensional`, `ipBridgeEnabled`, `fallbackTeleportEnabled`, `debugLogging`).
3. **GameTest namespace:** run config and `neoforge.enabledGameTestNamespaces=doomgate` are already wired (no promise gap here), but no gametest classes or registration exist yet; expected in Wave 10.
4. **Data run:** already present in `build.gradle:60-63`; `src/generated/resources` is declared as a resource srcDir but does not exist until datagen runs.
5. **SJ dev runtime:** add `localRuntime` for `sgjourney` before Wave 9 compat development (see MINOR-1).
6. **No unit tests yet:** `src/test` absent; `unitTest`/JUnit wiring is ready for Wave 3 pure-logic tests.
7. **Startup smoke test:** after fixing BLOCKER-1, do at least one real `runGameTestServer`/`runServer` boot before Wave 3 to prove config load + logging ordering works at runtime (build alone cannot catch config-load-stage crashes).
