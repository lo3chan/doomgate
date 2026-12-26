# Wave 2d review — config-fix commit 32447a7

Reviewer: Hy (independent cross-check; review only, no source/build edits).
Reviewed: `git show 32447a7` (`32447a75d47fc559622f2f37ec2c7f76f0e06f7e`), current `DoomgateMod.java`, `DoomgateConfig.java`, `build.gradle`, `META-INF/neoforge.mods.toml`, boot logs, and NeoForge 21.1.248 / FML 4.0.43 / IP 6.0.7 / Cloth Config 15.0.140 binaries from the Gradle cache.

## Verdict table

| # | Claim / checklist item | Verdict | Summary |
|---|---|---|---|
| 1 | No `.get()` reachable during mod construction; `ModConfigEvent.Loading` on correct bus & fires for SERVER; logged values match defaults | **OK** | Ctor only registers SERVER spec and attaches listener; `.get()` confined to `Loading` handler after `spec.acceptConfig`; values `300/true/true/true/false` match spec and boot log. |
| 2 | SERVER semantics in NeoForge 21.1.248; `@Mod` ctor is right call site; client-side access pattern documented | **OK (notes)** | Correct call site; `doomgate-server.toml` per-world + synced; client receives `ModConfigEvent.Reloading`, not `Loading` — documented below for Waves 4/6. |
| 3 | SJ + Cloth `localRuntime`; IP runtime requirement; soft-dep correctness; masking risk | **OK (notes)** | Cloth Config truly required by IP 6.0.7 (proven by 13:41 crash); `localRuntime`-only is correct for Doomgate, but masks IP's **undeclared** hard dep (INFO, upstream). |
| 4 | Boot evidence: "config loaded" present; no `Cannot get config value\|FATAL\|Crash`; EULA note | **OK** | `runServer` log green at 13:43–13:45, line present, zero error markers; `run/eula.txt` pre-seeded `eula=true`. |
| 5 | `runGameTestServer` "No test functions were given!" expected pre-gametest | **OK** | Zero `@GameTest` methods in 32447a7; namespace property correct; harness wave in flight now registers 1 test. |

No BLOCKER/MAJOR/ MINOR defects in commit 32447a7. One INFO-severity upstream masking note (item 3) plus 5 follow-ups.

## 1. No config `.get()` during construction — OK

- `src/main/java/io/github/lo3chan/doomgate/DoomgateMod.java:17-20`: ctor calls `modContainer.registerConfig(ModConfig.Type.SERVER, DoomgateConfig.SPEC)` and `modEventBus.addListener(this::onConfigLoading)` only. `grep -n '\.get()' src/main/java` finds config reads only at `DoomgateMod.java:28-32`, inside `onConfigLoading`.
- Bus correctness: `ModContainer.acceptEvent` (`fancymodloader/loader-4.0.43.jar`, `net/neoforged/fml/ModContainer.class`) posts `IModBusEvent` to `getEventBus()`, the same `IEventBus` injected into the `@Mod` ctor. `ModConfigEvent.Loading` implements `IModBusEvent`. Direct `addListener(this::...)` needs no `@SubscribeEvent`.
- SERVER firing path verified from `neoforge-21.1.248-sources.jar` + `loader-4.0.43.jar` bytecode: `ServerLifecycleHooks.handleServerAboutToStart` (`ServerLifecycleHooks.java:96`) → `ConfigTracker.loadConfigs(Type.SERVER, FMLPaths.CONFIGDIR, <world>/serverconfig)` → `openConfig` (InvokeDynamic #4 = `ModConfigEvent.Loading::new`) → `loadConfig` → `ModConfig.setConfig` sets `loadedConfig`, calls `spec.acceptConfig(...)` **before** `container.acceptEvent(event)`. Therefore `.get()` inside `onConfigLoading` cannot hit `ModConfigSpec.java:1235` `checkState(loadedConfig != null, ...)`.
- Spec guard `event.getConfig().getSpec() != DoomgateConfig.SPEC` (`DoomgateMod.java:23`) is an identity check against the singleton `SPEC` (`DoomgateConfig.java:24,59`); `ModConfigSpec` does not override `equals`, so identity is correct and filters other mods' configs.
- Logged values (`DoomgateMod.java:26-32`) = `300s / true / true / true / false`, matching `DoomgateConfig.java:39,43,47,51,55` and generated `run/config/doomgate-server.toml`.

## 2. SERVER type semantics & call site — OK (notes)

- `@Mod` constructor is the correct and only call site: `ConfigTracker.registerConfig(Type, IConfigSpec, ModContainer)` derives default name `%s-%s.toml` → `doomgate-server.toml` and records the config in `configSets[SERVER]` / `fileMap`. Doing this during mod construction is required for `ServerLifecycleHooks` and `ConfigSync` to see it.
- Per-world semantics: `ServerLifecycleHooks.handleServerAboutToStart` passes `server.getWorldPath(new LevelResource("serverconfig"))` as override path, so `<world>/serverconfig/doomgate-server.toml` overrides `config/doomgate-server.toml`; `handleServerStopped` calls `unloadConfigs(Type.SERVER)`.
- Sync semantics: `ConfigSync.syncConfigs()` (`ConfigSync.java:25-33`) reads only `ModConfigs.getConfigSet(Type.SERVER)` and sends `ConfigFilePayload`; `ConfigSync.receiveSyncedConfig` → `ConfigTracker.acceptSyncedConfig` loads the bytes into `loadedConfig` and posts **`ModConfigEvent.Reloading`** (InvokeDynamic #9) on the mod bus. `COMMON` and `CLIENT` are never synced.
- **Documented client-side access pattern for later waves (Waves 4/6):**
  - Keep `DoomgateConfig` server-authoritative. Gameplay code should read `.get()` on the server thread (after `ModConfigEvent.Loading` or any `ServerAboutToStartEvent`/gameplay callback).
  - Client-side code (rendering, GUI, client packet handlers) **must not call `.get()` before `ModConfigEvent.Reloading`** for `DoomgateConfig.SPEC`; until sync arrives `spec.loadedConfig == null` and `.get()` throws `IllegalStateException("Cannot get config value before config is loaded.")`. Register a `ModConfigEvent.Reloading` listener (or `ModConfigEvent` base with `event.getConfig().getSpec() == DoomgateConfig.SPEC`) to cache/refresh client-facing values.
  - `DoomgateConfig.java:15-17` currently documents only `ModConfigEvent.Loading`; amend to mention `Reloading` on the client sync path. `DoomgateMod.onConfigLoading` logs only initial server-side load — fine for Wave 2 (no client config consumers yet).

## 3. `localRuntime` deps & soft-dep correctness — OK (notes)

- `build.gradle:109` adds `localRuntime("maven.modrinth:sgjourney:QSnNrjQ6")` (0.6.56), closing MINOR-1 of `docs/REVIEW-wave2.md`; SJ appears in dev-run classpath and mod list (`Cloth Config v15 API 15.0.140`, `Doomgate 0.1.0`, `Immersive Portals 6.0.7`, `Stargate Journey 0.6.56`).
- `build.gradle:105` adds `localRuntime("maven.modrinth:cloth-config:izKINKFg")` → `cloth_config` 15.0.140. Jar contains `me/shedaniel/autoconfig/{AutoConfig,ConfigData}.class`.
- **IP runtime requirement verified:** IP `immersive-portals-neoforge-HbBv6YVB.jar` classes `qouteall/imm_ptl/core/IPModMain.class`, `IPConfig.class`, `IPGlobal.class`, `IPConfigGUI.class` reference `me.shedaniel.autoconfig.*`. Pre-Cloth boot (`run/crash-reports/crash-2026-12-26_13.41.46-fml.txt:19,28,49-52`) crashed in `IPModMain.loadConfig(IPModMain.java:153)` with `NoClassDefFoundError: me/shedaniel/autoconfig/ConfigData` during mod construction. Cloth `localRuntime` is genuinely needed for dev runs with IP.
- **Correctness of `localRuntime`-only:** `configurations { runtimeClasspath.extendsFrom localRuntime }` (`build.gradle:92-94`) keeps Cloth out of the published POM/`runtimeOnly` and out of `neoforge.mods.toml` (no `cloth_config` entry). Doomgate core never references Cloth, IP is optional, so standalone Doomgate users are not forced to install Cloth. Correct.
- **INFO — masking / upstream defect:** IP 6.0.7's `META-INF/neoforge.mods.toml:90-110` declares only `neoforge` and `minecraft` — **no `cloth_config` dependency**. So Doomgate's dev-only `localRuntime` does hide IP's undeclared hard requirement during dev. An end user who installs IP 6.0.7 without Cloth gets an unhelpful `NoClassDefFoundError` crash instead of an FML "missing required dependency" message. This is an upstream IP packaging bug, not a Doomgate misconfiguration; document the install requirement for IP users (follow-up 2). Do **not** add Cloth as a required Doomgate dep or mods.toml dependency.

## 4. Boot evidence — OK

- `runServer` (started 13:43:28, log closed 13:45:45, after source edits 13:41/13:42 and commit 13:45:42; no regeneration needed): currently rotated to `run/logs/2026-12-26-2.log.gz:48` / `debug-2.log.gz:1094` (was `run/logs/latest.log:48` at first read):
  `[Server thread/INFO] [io.github.lo3chan.doomgate.DoomgateMod/]: Doomgate config loaded (doomgate-server.toml); connectionDurationSeconds=300s, allowInterdimensional=true, ipBridgeEnabled=true, fallbackTeleportEnabled=true, debugLogging=false`
  followed by `Done (9.569s)!` and clean `Stopping server` / `All dimensions are saved`.
- Grep across `latest.log` + rotated logs + `debug.log` for `Cannot get config value`: **0 hits**. No `FATAL`/`Crash` in the post-fix `runServer` log. The sole crash report `run/crash-reports/crash-2026-12-26_13.41.46-fml.txt` is the pre-fix IP/Cloth crash described in item 3.
- Concurrent harness `runGameTestServer` at 13:49 (`run/logs/latest.log:38`) also prints the same `Doomgate config loaded` line with no `Cannot get config value|FATAL|Crash`.
- **EULA handling:** `run/eula.txt` contains `eula=true` (mtime 13:43:25, created before the 13:43:28 launch), so `--nogui` booted without an EULA prompt/failure. No `eula` lines appear in logs. A fresh checkout needs `eula=true` written before headless `runServer` (follow-up 4).

## 5. `runGameTestServer` "No test functions were given!" — OK (expected)

- Evidence: `run/logs/2026-12-26-3.log.gz:67-69` (13:42:50) and `2026-12-26-1.log.gz:35-37` (13:46:32): `GameTestHooks: Enabled Gametest Namespaces: [doomgate]` then `java.lang.IllegalArgumentException: No test functions were given! at net.minecraft.gametest.framework.GameTestServer.create(GameTestServer.java:78)`.
- `GameTestHooks.registerGametests()` (`GameTestHooks.java:41-63`) reads `neoforge.enabledGameTestNamespaces` (`build.gradle:57` → `[doomgate]`), posts `RegisterGameTestsEvent`, and scans `@GameTestHolder` annotations. Commit 32447a7 contains only `DoomgateMod.java` + `DoomgateConfig.java`: zero `@GameTestHolder` / `RegisterGameTestsEvent` / `@GameTest` methods. IP and SJ are not in the enabled namespace and contributed no tests. Vanilla `GameTestServer.create` throws when the gathered test-function set is empty.
- Hence the failure is an expected pre-gametest-harness state, **not** a Doomgate config/run misconfiguration. Confirmed by the harness wave in flight: untracked `src/main/java/io/github/lo3chan/doomgate/gametest/DoomgateGameTests.java:27-47` (`@GameTestHolder("doomgate")`, `@PrefixGameTestTemplate(false)`, `@GameTest(template="empty")`) + `src/main/resources/data/doomgate/structure/empty.nbt`; the 13:49 run reports `1 tests are now running`. (That new test's own assertion stone vs diamond is the harness wave's concern, outside 32447a7.)

## Follow-ups for later waves (5)

1. **Client-side config read API (Waves 4/6):** server-authoritative `.get()` is safe after `ModConfigEvent.Loading`; client-side reads must wait for `ModConfigEvent.Reloading` from `ConfigSync`/`acceptSyncedConfig` (or listen to base `ModConfigEvent` + spec identity check). Update `DoomgateConfig.java:13-17` javadoc to state this explicitly.
2. **Document IP's undeclared Cloth requirement:** add an install note (README/SPEC) that IP 6.0.7 requires Cloth Config v15 (15.0.140) at runtime; `build.gradle:105` `localRuntime` covers dev runs only. Do not promote Cloth to a Doomgate required dependency.
3. **Doc drift from rename / SJ runtime:** `SPEC.md:307` (`CommonConfig.IP_BRIDGE_ENABLED`) and `SPEC.md:376` (`CommonConfig.java`) still name the old class; `SPEC.md:311` still lists SJ as `compileOnly` only without `localRuntime`.
4. **Reproducible headless boot:** note in run/repro docs that `run/eula.txt` must be `eula=true` before `./gradlew runServer --nogui` on a fresh checkout.
5. **GameTest alignment:** keep `neoforge.enabledGameTestNamespaces=doomgate` (`build.gradle:45,51,57`) and `@GameTestHolder("doomgate")` aligned as the gametest harness lands; once tests are registered, `runGameTestServer` should exit cleanly with 0 failures.
