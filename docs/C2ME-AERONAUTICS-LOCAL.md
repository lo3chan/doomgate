# C2ME × Create Aeronautics / Sable — Local Pack Evidence (Logs + Configs + Jars)

Date: 2026-12-26
Agent: `C2ME-LOCAL` (Hy4.1)
Scope: local evidence only — `/workspace/smoke/stargate-lab/aeroscapes-server` (pack + configs), `/tmp/opencode/aero-boot/boot-*.log` + `/tmp/opencode/aero-boot/logs/debug.log`, and materialized jars in `mods/`. No web lookups.

Pack stack: MC 1.21.1 NeoForge, `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar`, `create-aeronautics-bundled-1.21.1-1.3.3.jar`, `sable-neoforge-1.21.1-2.0.6.jar`, `clockwork-neoforge-1.21.1-1.1.6.jar`, local `sable_interaction_fix-1.0.0.jar`.
Steered symptom: **"block interactions on contraptions is broken in the pack"** — see dedicated section below.

---

## 1. Verdict (up front)

- **No evidence in this pack's boot logs/configs that C2ME causes broken block interactions on contraptions:** 0 same-line C2ME×(aeronautic|sable|clockwork|contraption|physics|sub-level) lines across all 17 boot logs; 438 ±3-line co-occurrences are overwhelmingly adjacent mod-discovery/refmap ordering noise, with no C2ME↔Sable/Aeronautics error or mixin conflict.
- **Fix-mod efficacy: all 6 server mixins applied cleanly** in `debug.log` (`defaultRequire = 1`, zero apply failures/skips). The "fix mod mixins target vanilla ChunkHolder/ChunkMap which C2ME replaced → dead code" hypothesis is **refuted**: C2ME is mixin-based (it `@Overwrite`s vanilla `ChunkMap`/`LevelChunk` in place), and the fix mod explicitly calls C2ME's `WorldChunkExtension` duck interface with priority-1500 injectors ordered after C2ME's overwrite.
- **Jar compat code: YES, but only in the local fix mod** — `PlotChunkHolderMixin` + `SubLevelChunkTickingMixin` reference `com.ishland.c2me.rewrites.chunksystem.common.ducks.WorldChunkExtension`; Sable/Aeronautics/Clockwork jars contain zero `c2me`/`ishland`/`concurrently` strings.
- **Latent risks remain** (C2ME `TheChunkSystem` bypass paths, `natives_math` JDK gating, DistantHorizons DFC duck cast, open upstream C2ME×Aeronautics issues are out of scope here): ranked list with config mitigations in §7.

---

## 2. Log evidence table

### 2.1 Co-occurrence counts

| Scan | Result |
|---|---|
| Boot logs scanned | 17 `boot-*.log` (7 primaries: `baseline`, `final`, `dnswap`, `paleoak`, `zzz1`, `zzz2`, `final2`) |
| C2ME/ishland/concurrently/uncapvd/natives_math key lines | 3,117 |
| Same-line C2ME + (aeronautic\|sable\|clockwork\|contraption\|physics\|sub-level\|sublevel) | **0** |
| ±3-line context co-occurrence | **438** (7 primaries: 209; categories: 177 `other`, 122 `ModDiscoverer SCAN`, 64 `C2ME Modules Manager`, 43 `C2ME Storage`, 32 `C2ME Config System`) |

Note: DAO `C2ME Storage #N` thread-stop lines and `Sable Rapier scene initialized` lines frequently share adjacent line numbers purely due to shutdown-order/job scheduling; they are not causal links. Concrete substantive quotes follow (ANSI stripped).

### 2.2 Substantive C2ME × Sable/Aeronautics/other-mod lines (log:line)

| Log:line | Quote | Reading |
|---|---|---|
| `boot-baseline.log:3011` | `[Server thread/WARN] [mixin/]: Static binding violation: PRIVATE @Overwrite method readChunk in c2me-rewrites-chunk-system.mixins.json:async_serialization.MixinThreadedAnvilChunkStorage from mod c2me_rewrites_chunk_system cannot reduce visibiliy of PUBLIC target method, visibility will be upgraded.` (ctx −3: `[de.ry.sa.Sable/]: Using game directory relative Sable Rapier native directory ...`, `Rapier scene initialized`, `Failed to apply tag physics properties. Unknown block: gyro:removed_block_placeholder`) | Benign visibility upgrade; adjacency to Sable is incidental. Repeats in 14 boots, incl. `boot-final2.log:2488`. |
| `boot-baseline.log:3038`, `3062`, `3085`, `3117` | `[DH-Request Module Ticker [...]/INFO] [DistantHorizons-LOD World Gen/]: C2ME detected: DH's pre-existing chunk accessing will use methods handled by C2ME.` (ctx: `Creating physics pipeline for ResourceKey[...]`, `Rapier scene initialized`) | DH explicitly adapts to C2ME; adjacency to Sable physics pipelines only. |
| `boot-final2.log:2533-2534` | `[DH-Request Module Ticker [minecraft:overworld] Thread[0]/WARN] [DistantHorizons-LOD World Gen - Rough Surface Sampler/]: Failed to create cached rough sampler, falling back to slower uncached version. Message: [class com.seibel.distanthorizons...DhCachedFunction_neoforge cannot be cast to class com.ishland.c2me.opts.dfc.common.ducks.IFastCacheLike ...]` | Real C2ME×DH DFC duck mismatch; falls back to slower sampler (LOD gen latency, not contraption interactions). |
| `boot-baseline.log:1456` | `[modloading-worker-0/INFO] [Di.se.di.co.de.ModAccessorInjector/]: Registered mod compatibility accessor for: [c2me].` | DistantHorizons registers C2ME accessor (present in all 7 primaries: `boot-final.log:1515`, `boot-dnswap.log:1511`, `boot-paleoak.log:1509`, `boot-zzz1.log:1501`, `boot-zzz2.log:1501`, `boot-final2.log:1507`). |
| `boot-baseline.log:3173` | `[Server thread/ERROR] [qo.im.co.co.IPModInfoChecking/]: [Immersive Portals] Detected a mildly incompatible mod: C2ME c2me description: Chunk loading and portal creation may not work normally. link: .../issues/1036` | Only in `boot-baseline.log` (Immersive Portals removed in later boots); no Sable/Aeronautics interaction claim. |
| `boot-final2.log:1507` | `[modloading-worker-0/INFO] [Di.se.di.co.de.ModAccessorInjector/]: Registered mod compatibility accessor for: [c2me].` (ctx: `Immersive Portals detected: some DH features will be disabled or may only partially function.`) | DH compatibility shims, not physics. |
| `boot-final2.log:824-826` | `[main/WARN] [ModernFix/]: Option 'mixin.perf.release_protochunks' overriden (by mods [c2me]) to 'false'`; `mixin.bugfix.paper_chunk_patches` → false; `mixin.bugfix.chunk_deadlock` → false | C2ME intentionally disables overlapping ModernFix chunk patches (all 16 successful boots). |
| `boot-final2.log:1469` | `[C2ME Config System/]: Removing config entry .vanillaWorldGenOptimizations.nativeAcceleration.allowAVX512 because it is not used` (+ `.enabled`, parent) | `c2me.toml` native acceleration entries pruned (also `boot-baseline.log:1413-1415`, `boot-final.log:1476`). |

### 2.3 C2ME modules active / disabled (all 7 primaries)

`C2ME Modules Manager` initializes **19 modules** in every successful boot (`boot-baseline.log:733-...`, `boot-final2.log:7043-7420`), including `com.ishland.c2me.rewrites.chunksystem.mixin` (`boot-baseline.log:772`, `boot-final.log:868`, `boot-dnswap.log:869`, `boot-paleoak.log:869`, `boot-zzz1.log:863`, `boot-zzz2.log:863`, `boot-final2.log:863`), `rewrites.chunkio`, `notickvd`, `opts.scheduling`, `opts.chunkio`, `base`, `threading.lighting`, `fixes.*`, `server.utils`.

| Event | Quote (log:line) | Reading |
|---|---|---|
| `natives_math` disabled (16/16 boots) | `boot-final2.log:886`: `[main/WARN] [C2ME Modules Manager/]: Disabling com.ishland.c2me.opts.natives_math.mixin due to incompatible Java version, see debug logs for details`; `boot-final2.log:887`: `[main/INFO] ... Disabling ...` | **Sandbox-only JDK21 artifact.** `debug.log:7212-7213`: `java.lang.UnsupportedClassVersionError: com/ishland/c2me/opts/natives_math/ModuleEntryPoint has been compiled by a more recent version of the Java Runtime (class file version 69.0), this version of the Java Runtime only recognizes class file versions up to 65.0` (JDK 25 classfile vs `debug.log:3`: `java version 21.0.13.1 by Alpine`). On JDK 25 live host this module is active; math-only, no chunk-ticket semantics. |
| `client_uncapvd` missing targets | `boot-final2.log:967`, `970`, `977`: `@Mixin target net.minecraft.client.OptionInstance / net.minecraft.client.Options / net.minecraft.client.renderer.LevelRenderer was not found c2me-client-uncapvd.mixins.json:...`; `debug.log:10047-10257` virtual targets skipped | **Harmless on dedicated server** (`invalid dist DEDICATED_SERVER` / client-only classes absent). |
| ScalableLux optional hook missing | `boot-final2.log:960`: `@Mixin target ca/spottedleaf/starlight/common/integration/v0/ChunkSystemHooks was not found c2me-rewrites-chunk-system.mixins.json:scalablelux.MixinChunkSystemHooks` | Optional ScalableLux integration skipped; no effect on Sable. |
| Executor parallelism | `boot-baseline.log:748`: `Global Executor Parallelism: 6 configured, 6 evaluated, 6 default evaluated`; `boot-final2.log:838` (and 13 other boots): `... 4 configured, 4 evaluated, 4 default evaluated` | Auto-derived from CPU/RAM defaults (`c2me.toml:20,28` = `"default"`), no explicit override. |
| Thread-priority syscall | `boot-final2.log:994-1001` (56× across logs): `[c2me-worker-N/WARN] ... sched_setscheduler(0, 3 | SCHED_RESET_ON_FORK, ...) failed: 38` | ENOSYS/container restriction; workers still run at Java priority. |

### 2.4 Fix-mod & interaction-path lines (log:line)

Every one of the 7 primaries has exactly **6** `sable_interaction_fix` hits: 2 Mods Optimizer manifest errors, 1 `ModDiscoverer/SCAN`, 1 mod-list entry, 1 AutoModpack entry, and 1 init line:

| Log:line | Quote |
|---|---|
| `boot-final2.log:31` | `[main/ERROR] [Mods Optimizer/]: [Mod Data] ⚠ Unable to read mod file /tmp/opencode/aero-boot/mods/sable_interaction_fix-1.0.0.jar: java.io.IOException: invalid manifest format (line 3)` |
| `boot-final2.log:91` | `[main/ERROR] [Mods Optimizer/]: [Mod Data] ⚠ Unable to parse mod file sable_interaction_fix-1.0.0.jar ...` |
| `boot-final2.log:402` | `[main/INFO] [loading.moddiscovery.ModDiscoverer/SCAN]: Found mod file "sable_interaction_fix-1.0.0.jar" ...` |
| `boot-final2.log:786` | `Sable Interaction Fix 1.0.0 (sable_interaction_fix)` |
| `boot-final2.log:1425` | `[modloading-worker-0/INFO] [de.an.sa.SableInteractionFixMod/]: [SableInteractionFix] Initialized companion mixin patch for Sable & Aeronautics.` |

Manifest cause (local check): `META-INF/MANIFEST.MF` uses CRLFCRLF (`\r\r\n`) line endings → Mods Optimizer rejects it, NeoForge accepts it (`debug.log:893`: `Found valid mod file sable_interaction_fix-1.0.0.jar with {sable_interaction_fix} mods - versions {1.0.0}`; `debug.log:2555`: `Found mixin config MixinConfig[config=sable_interaction_fix.mixins.json, requiredMods=[]]`). Cosmetic, but worth normalizing.

`debug.log` (final2) mixin application — **all 6 server mixins applied, zero errors/warnings/skips for the fix mod**:

| `debug.log` line | Quote |
|---|---|
| 12485 | `[main/DEBUG] [mixin/]: Mixing PlayerInteractionFixMixin from sable_interaction_fix.mixins.json into net.minecraft.world.entity.player.Player` |
| 14615 | `[main/DEBUG] [mixin/]: Mixing SubLevelChunkTickingMixin from sable_interaction_fix.mixins.json into net.minecraft.world.level.chunk.LevelChunk` |
| 16908 | `[modloading-worker-0/DEBUG] [mixin/]: Mixing ControlledContraptionEntityMixin from sable_interaction_fix.mixins.json into com.simibubi.create.content.contraptions.ControlledContraptionEntity` |
| 20817 | `[main/DEBUG] [mixin/]: Mixing ServerPlayerGameModeMixin from sable_interaction_fix.mixins.json into net.minecraft.server.level.ServerPlayerGameMode` |
| 23342 | `[Server thread/DEBUG] [mixin/]: Mixing ChunkMapSubLevelCompatMixin from sable_interaction_fix.mixins.json into net.minecraft.server.level.ChunkMap` |
| 23984 | `[Server thread/DEBUG] [mixin/]: Mixing PlotChunkHolderMixin from sable_interaction_fix.mixins.json into dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder` |

`client.ClientPunchFixMixin` is `client`-only in `sable_interaction_fix.mixins.json`, so it is intentionally absent from dedicated-server boots. Grepping all boot logs for `sablefix|PlayerInteractionFix|PlotChunkHolder|SubLevelChunkTicking|ChunkMapSubLevelCompat|ControlledContraption|ClientPunchFix` yields **no** `@Mixin target ... was not found`, no overwrite/injector conflicts, no `skipping` for those mixins. `config/fml.toml` has `dependencyOverrides = {}` (no forced Sable/C2ME overrides).

---

## 3. Config risk analysis: C2ME toggles × Sable mechanisms

**Key fact:** `config/c2me.toml` (only C2ME config file in either tree; `version = 3`) has **every single option set to `"default"`**. Line 2 comment reads `# Optimized for high-speed aerial traversal (Create: Aeronautics) across custom sky islands`, but no values are actually tuned. Effective defaults below come from the config's own `# (Default: ...)` comments plus runtime logs.

| C2ME setting (effective) | Value / source | Sable / Aeronautics interaction surface | Risk |
|---|---|---|---|
| `[chunkSystem] asyncSerialization` | `true` (default; `c2me.toml:123`) | Sable plot chunks are written/read by Sable's own plot serialization (`plot.serialization.ChunkMapMixin`, `LevelChunkTicksMixin`) outside C2ME's `TheChunkSystem`; async chunk IO of normal-world chunks can reorder saves relative to Sable sublevel force-load tickets (`sable_sub_level_force_load_tickets.dat`). | **Medium** (data/ticket ordering, not interaction reach) |
| `rewrites-chunk-system` module | **ACTIVE** (§2.3); `MixinThreadedAnvilChunkStorage` `@Overwrite`s `ChunkMap.getUpdatingChunkIfPresent(long)`, `getVisibleChunkIfPresent(long)`, `updateChunkScheduling(...)`, routing to `TheChunkSystem.getHolder` | Sable's `PlotChunkHolder extends net.minecraft.server.level.ChunkHolder` lives in plot chunk space at `SubLevelContainer.DEFAULT_ORIGIN = 10000` chunks (= block 1,280,000), `DEFAULT_LOG_PLOT_SIZE = 7` (128-chunk plots), `DEFAULT_LOG_SIZE_LENGTH = 7` (128×128 plots). `simulation-distance=6`, `view-distance=10` (`/tmp/opencode/aero-boot/server.properties`) never reach that space via normal tickets. Sable intercepts `ServerChunkCache.getChunkNow`, `getChunkFutureMainThread`, `hasChunk`, `getChunkForLighting`, `isPositionTicking` with `SubLevelContainer.inBounds(...)`; the fix mod adds `ChunkMapSubLevelCompatMixin` at priority 1500 to return `PlotChunkHolder` from `getVisibleChunkIfPresent`/`getUpdatingChunkIfPresent` at `HEAD`, short-circuiting `TheChunkSystem`. | **High latent / mitigated by fix mod** (see §5) |
| `[chunkSystem] syncPlayerTickets` | `true` (default; `c2me.toml:154`) | Comment explicitly says contraptions may rely on immediate vanilla player-ticket removal, which C2ME synchronizes for compatibility. | **Mitigating** |
| `[chunkSystem] useLegacyScheduling` | `false` (default; `c2me.toml:175`) | New scheduler used; historically (C2ME pre-0.112) broke Aeronautics sublevel ticking, fixed in 0.112+ (included in 0.124). Config escape hatch documented in mod comments. | **Low (0.124), mitigation available** |
| `[chunkSystem] lowMemoryMode` | `false` (default; `c2me.toml:181`) | If enabled, aggressively unloads chunks not held by tickets — could evict plot chunks if Sable tickets are not registered with `TheChunkSystem`. Currently OFF. | **Low (off); do not enable** |
| `[chunkSystem] allowPOIUnloading` | `true` (default; `c2me.toml:138`) | POIs are reloaded on demand; moving contraptions create/destroy POIs in normal chunks, not plot space. | **Low** |
| `[chunkSystem] delayFullChunkEvents` | `true` on NeoForge (default; `c2me.toml:188`) | Restores NeoForge buggy full-chunk event ordering the ecosystem relies on; helps mods hooking chunk load. | **Mitigating** |
| `[chunkSystem] fluidPostProcessingToScheduledTick`, `filterFluidPostProcessing`, `suppressGhostMushrooms` | `true` (defaults; `c2me.toml:161,168,144`) | Server-thread scheduled-tick deferral only; no Sable ticking coupling. | **Low** |
| `[noTickViewDistance] maxConcurrentChunkLoads` / `chunkSendingSpeedMultiplierPercentage` / `ensureChunkCorrectness` | `27` / `200%` / `false` (defaults; `c2me.toml:41,54,48`); `view-distance=10`, `simulation-distance=6` | At view-distance 10 there is no no-tick ring in `server.properties` (noTickViewDistance disabled by vanilla VD cap); client can request higher VD via `enableExtRenderDistanceProtocol=true`, which uses C2ME's `ServerAccessibleChunkSending` status (modified by `c2me-notickvd`). No Sable plot traffic goes through this path. | **Low** |
| `[generalOptimizations.autoSave] mode` | `ENHANCED` (default; `c2me.toml:212`); `sync-chunk-writes=true` in `server.properties` | Auto-save runs in server spare time rather than mid-tick; Sable's `sub_level_saving_log_message=true` logs sublevel saves independently. Async IO could still interleave with sublevel disk serialization. | **Medium-low** |
| `[generalOptimizations] midTickChunkTasksInterval` | `100000` ns (default; `c2me.toml:202`) | Runs chunk tasks during tick loop; benign for Sable substep ticking (`sub_level_substeps_per_tick = 2`, `sable-server.toml:4`). | **Low** |
| `globalExecutorParallelism` | 4 (final boots) / 6 (baseline), `"default"` in config | 6 GB heap (`user_jvm_args.txt`: `-Xmx6G -Xms6G -XX:+UseZGC`), 20 max players (`server.properties`). Concurrency is modest; worker threads are `c2me-worker-0..3`. | **Low** |
| `[fixes] enforceSafeWorldRandomAccess` | `true` (default; `c2me.toml:66`) | Fail-hard on off-thread `LegacyRandomSource` access — can surface Sable/Aeronautics threading bugs if any, but no such error in logs. | **Low / diagnostic** |
| `[ioSystem] replaceImpl` | `true` (default; `c2me.toml:32`) | Optimized IO worker with NBT cache (soft 8192 / hard 32678); no Sable plot chunk overlap in logs. | **Low** |

**Gameplay / interaction-related config factors (no config disables block interaction on sublevels):**
- `config/sable-common.toml`: `sub_level_tracking_range = 320.0` (line 10); `sub_levels_with_players_cannot_unload = true` (line 40); `sub_level_splitting = true` (line 2); `sub_level_splitting_heatmap_steps = 200` (line 6); `attempt_udp_networking = true` (line 38); `disable_udp_pipeline = false` (line 36); `sub_level_punch_cooldown_ticks = 3` (line 34); `verbose_serialization_logging = false` (line 44).
- `config/sable-server.toml`: `sub_level_substeps_per_tick = 2` (line 4); `sub_level_storage_pruning = false` (line 6).
- `config/create-server.toml`: `[kinetics.contraptions]` `survivalContraptionPickup = true` (193), `syncPlayerPickupHitboxWithContraptionHitbox = false` (229), `noDropWhenContraptionReplaceBlocks = false` (232); no interaction-disabling key.
- `config/aeronautics-server.toml`: physics thrust/airflow only; no chunk or interaction keys.
- `config/clockwork.toml`: pack Clockwork is Bonsai trinkets, unrelated to Sable/VS contraptions.
- No `interact` key in any config disables block interaction on sublevels.

---

## 4. Jar-level compat-code findings

Byte-level `strings`/constant-pool scan for `c2me|ishland|concurrently` across materialized jars in `mods/`:

| Jar | Files with hits | Finding |
|---|---|---|
| `sable-neoforge-1.21.1-2.0.6.jar` | **0** | No C2ME/ishland/concurrently references; no C2ME-gated `MixinPlugin` condition. Sable uses its own `inBounds` intercepts in `sable.mixins.json` (`plot.ServerChunkCacheMixin`, `plot.ChunkMapMixin`, `interaction_distance.PlayerMixin`, `entity.server_entities_tick.ChunkMapMixin`, etc.). |
| `create-aeronautics-bundled-1.21.1-1.3.3.jar` | **0** | No C2ME references. |
| `clockwork-neoforge-1.21.1-1.1.6.jar` | **0** | No C2ME references (and not Sable-based). |
| `aeronauticscompat-1.1.3.jar`, `immersive_portal_sable_bridge-0.1.jar` | **0** | No C2ME references. |
| **`sable_interaction_fix-1.0.0.jar`** | **2 classes** | `dev/antigravity/sablefix/mixin/PlotChunkHolderMixin.class`, `SubLevelChunkTickingMixin.class` → `com/ishland/c2me/rewrites/chunksystem/common/ducks/WorldChunkExtension`, `c2me$isBlockTicking`, `c2me$setBlockTicking`. |

**Compat code exists (Y) — in the local fix mod only**, and is defensive: both classes use `instanceof WorldChunkExtension` followed by interface calls inside `try { ... } catch (Throwable)` so the mod works with or without C2ME. Bytecode confirms the duck interface is implemented by C2ME's `com.ishland.c2me.rewrites.chunksystem.mixin.MixinWorldChunk` (`javap -p` on `META-INF/jars/c2me-neoforge-rewrites-chunk-system-...0.124.jar`): `public boolean c2me$isBlockTicking()`, `public void c2me$setBlockTicking(boolean)`, field `private boolean c2me$blockTicking`.

---

## 5. Contraption block-interaction: fix-mod efficacy + C2ME chunk-system overlap verdict

### 5.1 Fix-mod mixin inventory (from `sable_interaction_fix.mixins.json` + `javap -p -v`)

`required: true`, `injectors.defaultRequire: 1`, `compatibilityLevel: JAVA_21`, `client: ["client.ClientPunchFixMixin"]`, 6 common/server mixins:

| Mixin (priority) | Target class + methods | What it changes | C2ME overlap |
|---|---|---|---|
| `PlayerInteractionFixMixin` (500) | `net.minecraft.world.entity.player.Player#canInteractWithBlock`, `#canInteractWithEntity(AABB,D)` @Inject HEAD cancellable | Uses `Sable.HELPER.projectOutOfSubLevel` + `distanceToSqr` against `blockInteractionRange()+d` / `entityInteractionRange()+d` to allow interaction with blocks/entities projected out of a sublevel; wrapped in `catch (Throwable)` | None (no C2ME references); applies to Player, which C2ME does not replace |
| `ServerPlayerGameModeMixin` (500) | `ServerPlayerGameMode#destroyAndAck` TAIL, `#destroyBlock` RETURN | After destroying a block, sends `ClientboundBlockUpdatePacket` to player and to `ServerSubLevel.getTrackingPlayers()` via `ServerLevel.getPlayerByUUID` | None; fixes desync of broken blocks, not chunk loading |
| `PlotChunkHolderMixin` (default, `remap=false`) | `dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder#<init>` RETURN, `#blockChanged` TAIL | On init calls `c2me$setBlockTicking(true)`; on block change calls `broadcastChanges(chunk)` and re-sets `c2me$setBlockTicking(true)` if false | **Explicit C2ME duck** `WorldChunkExtension` (guarded `instanceof` + `catch Throwable`) |
| `SubLevelChunkTickingMixin` (1500) | `net.minecraft.world.level.chunk.LevelChunk#isTicking` `@WrapMethod`, `#setLoaded` RETURN | For `SubLevelContainer.inBounds(...)` returns `true` from `isTicking` and sets `c2me$setBlockTicking(true)` on load; otherwise delegates to original `Operation.call` | **Explicit C2ME duck** + priority 1500 (applied after C2ME's `MixinWorldChunk`) |
| `ChunkMapSubLevelCompatMixin` (1500) | `net.minecraft.server.level.ChunkMap#getVisibleChunkIfPresent(long)`, `#getUpdatingChunkIfPresent(long)` @Inject HEAD cancellable | If `SubLevelContainer.getContainer(level)` non-null and `.inBounds(x,z)` and `getChunkHolder(ChunkPos)` non-null, `setReturnValue(PlotChunkHolder)` (a `ChunkHolder` subclass) | **Directly intercepts the exact two methods C2ME `@Overwrite`s** |
| `ControlledContraptionEntityMixin` (1100) | Create `ControlledContraptionEntity#tickContraption` (WrapOperation on `discard()` and `Level.isLoaded`); `#getController` (WrapOperation on `Level.isLoaded` and `Level.getBlockEntity`) | Suppresses premature `discard()`, redirects `isLoaded`/`getBlockEntity` into Sable `SubLevelContainer.inBounds` + `LevelChunk.getBlockEntity` | None; targets Create class, not C2ME |
| `client.ClientPunchFixMixin` (500, client only) | `dev.ryanhcode.sable.network.client.ClientSubLevelPunchHelper#clientTryPunch` HEAD cancellable | Cancels client punch when shift-held or tool wrong for block state | Not loaded on dedicated server (expected) |

### 5.2 Decisive C2ME overlap evidence

Hypothesis under test: *"Fix mod's ChunkHolder/ChunkMap mixins target vanilla classes that C2ME replaced, so they apply to dead code → interactions broken."*

**Verdict: REFUTED by local class and log evidence.**

1. **C2ME does not swap `ChunkMap`/`LevelChunk` for replacement classes; it mixins into them.** `c2me-rewrites-chunk-system.mixins.json` contains `MixinThreadedAnvilChunkStorage` (target `net.minecraft.server.level.ChunkMap`) and `MixinWorldChunk` (target `net.minecraft.world.level.chunk.LevelChunk`). `javap -v` on `MixinThreadedAnvilChunkStorage` shows `@Overwrite` on `getUpdatingChunkIfPresent(long)` (delegates to `newSystem.getHolder(new ChunkPos(pos)).getUserData()`), `getVisibleChunkIfPresent(long)` (calls `getUpdatingChunkIfPresent`), and `updateChunkScheduling(...)` (delegates to `newSystem.vanillaIf$setLevel`). `debug.log:23333` confirms `Mixing MixinThreadedAnvilChunkStorage from c2me-rewrites-chunk-system.mixins.json into net.minecraft.server.level.ChunkMap`, and `debug.log:14611` confirms `Mixing MixinWorldChunk ... into net.minecraft.world.level.chunk.LevelChunk`.
2. **The fix mod's injectors are ordered after C2ME's overwrite.** C2ME's `MixinThreadedAnvilChunkStorage` has default priority 1000; `ChunkMapSubLevelCompatMixin` and `SubLevelChunkTickingMixin` have priority **1500**. `debug.log:23342` shows `ChunkMapSubLevelCompatMixin` applied after all C2ME `ChunkMap` mixins (`23327-23341`), and `debug.log:14615` shows `SubLevelChunkTickingMixin` applied after C2ME's `LevelChunk` mixins (`14611-14614`). Mixin applies higher priority later, so its `HEAD` injectors sit ahead of C2ME's overwritten body and short-circuit `TheChunkSystem` for Sable plot chunks. `debug.log:23378-23379` confirms both `@Inject` callbacks were generated and use `CallbackInfoReturnable`.
3. **The fix mod explicitly targets C2ME's duck interface**, proving it was authored *against* active C2ME rather than dead vanilla code (`PlotChunkHolderMixin`, `SubLevelChunkTickingMixin` call `c2me$isBlockTicking`/`c2me$setBlockTicking` on `instanceof WorldChunkExtension`).
4. **Zero mixin failures.** `sable_interaction_fix.mixins.json` has `"required": true` and `"defaultRequire": 1`; any missed injector would have aborted boot. All 6 server mixins log successful `Mixing ... into ...` lines (§2.4), with no `@Mixin target ... was not found`, overwrite conflict, or skipped injector in `debug.log`.

**Therefore:** in the current pack, C2ME chunk-system overlap is **not demonstrated as the cause** of broken contraption block interactions. Boot logs contain no interaction exceptions, no Sable `UnsupportedOperationException` (e.g. `Cannot change blocks in nonexistent plot holder`), and no C2ME×Sable error lines. Any live interaction failure is either (a) a gameplay/runtime path not exercised during these boots, (b) client-side (`ClientSubLevelPunchMixin`, Sable UDP pipeline), or (c) an ordering/edge case inside C2ME's `TheChunkSystem` not covered by the fix mod.

### 5.3 Residual gaps in the fix mod (where an interaction bug could still hide)

- `ChunkMapSubLevelCompatMixin` only covers `ChunkMap.getVisibleChunkIfPresent`/`getUpdatingChunkIfPresent`. C2ME's `TheChunkSystem.getHolder` and `updateChunkScheduling` are also called internally on C2ME worker threads; plot coords queried through those internal paths bypass the HEAD short-circuit. Sable's own `ServerChunkCacheMixin` intercepts `getChunkNow`, `getChunkFutureMainThread`, `hasChunk`, `getChunkForLighting`, `isPositionTicking`, which covers most main-thread access but not all async paths.
- `PlayerInteractionFixMixin` (priority 500) runs behind Sable's own `interaction_distance.PlayerMixin` (default priority 1000 in `sable.mixins.json`, also `@Inject HEAD cancellable` on `canInteractWithBlock`/`canInteractWithEntity`). Sable's injector short-circuits when `logicalPose().transformPositionInverse(eye)` is within `blockInteractionRange()+d` of the block AABB; the fix mod's `projectOutOfSubLevel` check is only reached when Sable's does not return `true`. Reach discrepancies on rotated/moving contraptions could come from this split logic, not C2ME.
- `ClientPunchFixMixin` (client-only) cannot be verified from server logs; if block breaking fails via Sable's UDP punch pipeline (`attempt_udp_networking=true`, `disable_udp_pipeline=false`), a server-boot-only audit cannot rule it out.
- `ServerPlayerGameModeMixin` sends block updates only to `ServerPlayerGameMode.player` and `ServerSubLevel.getTrackingPlayers()`; if a player is outside `sub_level_tracking_range = 320.0`, block state updates could desync visually.

---

## 6. Recommended live reproduction checks (from local evidence)

1. On the live host (JDK 25), confirm `natives_math` is enabled (`C2ME Modules Manager` no "Disabling ... incompatible Java version"); that is the only boot-log difference expected vs sandbox.
2. Reproduce broken block interaction and capture `latest.log` + `debug.log` for any of: `Cannot change blocks in nonexistent plot holder`, `UnsupportedOperationException`, `@Mixin target ... was not found ... sable_interaction_fix`, `failed to inject`, or `sable_sub_level_force_load_tickets` anomalies.
3. Compare with C2ME chunk-system rewrite disabled (temporary A/B) while keeping `sable_interaction_fix` installed; if the symptom disappears, the cause is C2ME `TheChunkSystem`/plot-chunk interaction, not the fix mod's target selection.
4. If client-side punch suspected, capture client log for `ClientPunchFixMixin` and test with `disable_udp_pipeline = true` in `config/sable-common.toml` (documented compatibility fallback).

---

## 7. Verdict & ranked latent risks (with mitigations)

| Rank | Latent risk | Evidence | Mitigation (config toggle / action) |
|---|---|---|---|
| 1 | C2ME `rewrites-chunk-system` (`TheChunkSystem`) async scheduling/IO vs Sable plot chunks at origin 10000 chunks (1,280,000 blocks) and moving contraption force-load tickets | Module active (`boot-final2.log:863`); `MixinThreadedAnvilChunkStorage` `@Overwrite`s holder lookup; fix mod intercepts only `ChunkMap` entrypoints; `asyncSerialization=true`, `autoSave.mode=ENHANCED`, `lowMemoryMode=false`, `syncPlayerTickets=true` | First-line A/B: set `[chunkSystem] useLegacyScheduling = true` (documented C2ME compatibility switch; restores neighbor-chunk loading semantics). If regressions persist, disable `c2me_rewrites_chunk_system` module via `config/c2me.toml` / module enable config rather than removing all C2ME. Keep `[chunkSystem] lowMemoryMode = false` and `syncPlayerTickets = true`. |
| 2 | Interaction-reach / punch pipeline split between Sable `interaction_distance.PlayerMixin` and fix `PlayerInteractionFixMixin` (priority 1000 vs 500) + client-only `ClientPunchFixMixin` | `javap` of both mixins; `sable-common.toml:36-38` UDP pipeline enabled; server logs cannot validate client punch | Live client log capture; A/B `disable_udp_pipeline = true` in `config/sable-common.toml`; verify `sub_level_tracking_range = 320.0` covers tracked players. |
| 3 | `natives_math` JDK gating | `boot-final2.log:886`, `debug.log:7212-7213` (`UnsupportedClassVersionError`, classfile 69.0 vs 65.0) — sandbox JDK 21 only | On live JDK 25 host confirm module initializes; no config change needed. If live host is also JDK 21, accept `c2me_opts_natives_math` disabled (math-only). |
| 4 | DistantHorizons × C2ME DFC duck `ClassCastException` on rough surface sampler | `boot-final2.log:2533-2534` | Cosmetic/LOD perf fallback; disable C2ME `vanillaWorldGenOptimizations.useDensityFunctionCompiler` (`c2me.toml:88`) only if LOD gen stutter is observed. Note C2ME already auto-disables `useEndBiomeCache` for biolith (`debug.log:9192`). |
| 5 | Immersive Portals × C2ME chunk loading / portal creation warning (baseline only) | `boot-baseline.log:3173`: `[Immersive Portals] Detected a mildly incompatible mod: C2ME ... Chunk loading and portal creation may not work normally` | Already moot in final boots (Immersive Portals removed); keep it removed or avoid portal-creation loads in Sable plot space. |
| 6 | Broken manifest of `sable_interaction_fix-1.0.0.jar` (CRLFCRLF) | `boot-final2.log:31,91` (Mods Optimizer), `debug.log:893` (NeoForge OK) | Normalize `META-INF/MANIFEST.MF` to CRLF (single CR) to silence Mods Optimizer error; no functional impact on Mixin loading. |

**Bottom line:** local evidence shows a clean C2ME + Sable + Aeronautics + `sable_interaction_fix` boot with active C2ME chunk-system rewrite, working fix-mod mixins (including explicit C2ME duck compat), and **no log or config evidence attributing broken contraption block interactions to C2ME**. The top latent risk is C2ME's async `TheChunkSystem` replacing vanilla holder lookups beneath Sable's plot-chunk hooks; validate by A/B toggling `chunkSystem.useLegacyScheduling` (then `c2me_rewrites_chunk_system`) during live gameplay.
