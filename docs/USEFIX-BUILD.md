# USEFIX-BUILD — aeroscapes_sable_usefix 1.0.0 (Sable use-clip interaction fix)

Agent USEFIX-BUILD (DeepSeek Flash), 2026-12-27. Implements `docs/USEFIX-DESIGN.md`
(41e84f9, chosen design A) exactly: one client mixin, `@Inject` at `RETURN` of
`GameRenderer.pick(F)V`, mixin priority **1500**, `defaultRequire = 1`, per-sub-level
plot-space re-clip with nearest-hit substitution.

## Verdict

- **Source project:** `/workspace/smoke/stargate-lab/aeroscapes_sable_usefix/`
  (standalone, local git commit `5f80781`).
- **Build:** `./gradlew build` green; jar
  `build/libs/aeroscapes_sable_usefix-1.21.1-1.0.0.jar`
  (SHA-256 `00a176751435fdf12c3e21f396ab64c2b9d2a364abdda4028a9e3613909364b7`, 8642 bytes).
- **Packed:** `mods/aeroscapes_sable_usefix-1.0.0.jar` in `aeroscapes-server`
  (byte-identical, LFS). Commit `2dc4c322da94321abc45a2214500025193a22f92`
  pushed ff `ff96f40..2dc4c32` to `origin/main`; `gh api` verified file added.
- **Server boot (21.1.268, aero-boot mirror):** `Done`, 7/7 ERROR lines matching
  `boot-sable207.log` baseline (only a worker thread id differs); mod loads stub
  clean, no client mixin applied on dedicated server, no usefix mixin errors.
- **Client boot (Xvfb, NeoForge 21.1.268):** mixin **APPLIED** into
  `GameRenderer`; 0 `InvalidInjection` / `Mixin apply for mod` lines in client log
  and `debug.log`; survived past vanilla bootstrap (`defaultRequire=1` target found).
- **Declaration checker:** 0 incompatibilities / 0 missing / 0 required version
  violations on SERVER and CLIENT sets (expected historical 1 on the
  `CLIENT_OLD_SABLE_2_0_7` validation set, unrelated to this mod).

## Design conformance and deviations

Mechanism, target, priority, and algorithm are unchanged from USEFIX-DESIGN §4.2:
no seed deviation in the runtime interaction logic. Deviations/decisions in
packaging and harness only:

1. **NeoForge dependency floor (orchestrator STEER `OWNMOD-REVIEW ea60ceb`):**
   `META-INF/neoforge.mods.toml` uses sablefix-style `versionRange = "[21.1.0,)"`
   (the reviewer-confirmed stable-API floor), while `gradle.properties` compiles
   against the pack runtime `neo_version=21.1.268` (not doomgate's 21.1.248).
   Sable dependency is `versionRange = "[2.0.0,)"`, `ordering = "AFTER"`,
   `side = "BOTH"` per task/sablefix template (design §4.2 suggested
   `[2.0.7,2.1.0)`); Minecraft `[1.21.1,)`, `side = "BOTH"`.
2. **`[[mixins]]` declaration present:** doomgate's template has no mixins block.
   Per the STEER, `neoforge.mods.toml` declares the config using the sablefix
   format (`[[mixins]] config = "aeroscapes_sable_usefix.mixins.json"`); no legacy
   manifest `MixinConfigs` attribute is emitted, and both server and client logs
   confirm FML discovers/loads the config (`Found mixin config ...`).
3. **Compile classpath for Sable companion classes:** Sable's `Pose3dc`,
   `BoundingBox3d`, and `JOMLConversion` live in the nested jarjar
   `META-INF/jarjar/sable-companion-common-1.21.1-1.6.0.jar` inside
   `sable-neoforge-1.21.1-2.0.7.jar`, not in the outer jar. `build.gradle` resolves
   the sibling pack jar via `files('../aeroscapes-server/mods/sable-neoforge-1.21.1-2.0.7.jar')`
   and extracts only that nested jar to `build/sable-nested/` via an
   `extractSableCompanion` task for `compileOnly`/`localRuntime`. No third-party
   jars are vendored into the source repo.
4. **Ship filename:** Gradle artifact follows the template
   (`aeroscapes_sable_usefix-1.21.1-1.0.0.jar`); it is copied into the pack as
   `mods/aeroscapes_sable_usefix-1.0.0.jar` per OWNMOD-LAYOUT §5 / USEFIX-DESIGN
   §5.1 (same convention as `sable_interaction_fix-1.0.0.jar`). Not copied to
   `client/mods/`.
5. **Debug cross-check:** USEFIX-DESIGN §4.2/§5.3 calls for an opt-in comparison
   against the reporter's `sable$setIgnoreMainLevel(true)` clip. Implemented in
   `SubLevelClipProbe.debugCrossCheck(...)` behind system property
   `-Daeroscapes_sable_usefix.debugClip=true` (default off, zero cost when off).
   When enabled it logs `[debugClip] substituted ...` on plot substitutions and
   `[debugClip] mismatch manual=... ignoreMainLevel=...` when the manual loop and
   the ignore-main-level clip disagree (rate-limited to changes).
6. **Harness maintenance:** the reused `/tmp/opencode/aero-client-verify/game`
   had stale symlinks to jars no longer in the pack (`sable 2.0.6`,
   `sodium 0.8.13`); repointed to the current pack jars (patched Sable 2.0.7
   SHA-256 `3b06595f…`, sodium 0.8.15) and added a symlink to the new jar. A
   stale `game/.mixin.out` directory was removed because it makes
   Bootstraplauncher fail pre-launch (`Invalid package name: ''`), unrelated to
   this mod. The client reaches vanilla bootstrap and then aborts in GLFW under
   Xvfb software GL (`terminate called ... std::system_error`), matching the
   CLIENTFIX-REVIEW-D precedent; that occurs after mixin apply.

`ClipContextExtension.sable$setIgnoreMainLevel(true)` is used only in the debug
cross-check path, not in the production substitution (production uses the manual
per-sub-level plot-space traversal).

## Sable / Minecraft APIs used (verified with `javap` against pack jars)

Sable jar: `/workspace/smoke/stargate-lab/aeroscapes-server/mods/sable-neoforge-1.21.1-2.0.7.jar`
(SHA-256 `3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`).
Vanilla/NeoForge compile artifact: NeoForge 21.1.268 / MC 1.21.1 merged jar.

| API | javap signature / note |
|---|---|
| Mixin target | `net.minecraft.client.renderer.GameRenderer#pick(float)` → `public void pick(float);` descriptor `pick(F)V` |
| Mixin annotation | `@Mixin(value = GameRenderer.class, priority = 1500)`; `@Inject(method = "pick(F)V", at = @At("RETURN"))` |
| Sable helper | `dev.ryanhcode.sable.Sable.HELPER` (`public static final dev.ryanhcode.sable.ActiveSableCompanion HELPER`) |
| Plot containment | `ActiveSableCompanion.getContaining(Level, Vec3i) -> SubLevel` (called with `BlockPos`, which is a `Vec3i`) |
| Intersecting sub-levels | `ActiveSableCompanion.getAllIntersecting(Level, BoundingBox3dc) -> Iterable<SubLevel>` |
| Eye for pick | `ActiveSableCompanion.getEyePositionInterpolated(Entity, float) -> Vec3` |
| Projected arbitration distance | `ActiveSableCompanion.distanceSquaredWithSubLevels(Level, Position, Position) -> double` (`Vec3` implements `Position`) |
| Bounds arg | `dev.ryanhcode.sable.companion.math.BoundingBox3d(Vec3, Vec3)` |
| Pose selection | `SubLevel.logicalPose() -> Pose3dc`; `LevelPoseProviderExtension.sable$getPose(SubLevel) -> Pose3dc` |
| Inverse transform | `Pose3dc.transformPositionInverse(Vec3) -> Vec3` (`Pose3dc` also has JOML overloads; the Vec3 default overload was used exactly as in §4.2) |
| Plot traversal | `BlockGetter.traverseBlocks(Vec3, Vec3, T, BiFunction<T, BlockPos, T>, Function<T, T>)`, `BlockGetter.getBlockState`, `getFluidState`, `clipWithInteractionOverride(Vec3, Vec3, BlockPos, VoxelShape, BlockState)` |
| Clip context | `new ClipContext(Vec3, Vec3, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, Entity)`; `ClipContext.getBlockShape/getFluidShape` |
| Debug cross-check | `ClipContextExtension.sable$setIgnoreMainLevel(boolean)` |
| Hit result field | `Minecraft.hitResult` public field; `HitResult.Type.MISS/BLOCK`, `BlockHitResult.miss(...)`, `EntityHitResult` |

`SubLevelClipProbe.traversePlot` replicates Sable's `BlockGetterMixin.originalClip`
bytecode (`traverseBlocks` with `clipWithInteractionOverride` + fluid shape clip,
`d0 <= d1 ? blockHit : fluidHit`, miss with `Direction.getNearest(from - to)` and
`BlockPos.containing(to)`), with no main-level arbitration and no start-in-plot
guard — the two suspect sub-causes of sable#1406 bypassed by construction.

## Build evidence

`./gradlew build --console=plain` (clean initial build completed
`BUILD SUCCESSFUL in 1m 19s`; warm re-check):

```text
> Task :compileJava
> Task :jar
> Task :assemble
> Task :build

BUILD SUCCESSFUL in 6s
5 actionable tasks: 5 up-to-date
```

Jar contents (`unzip -l build/libs/aeroscapes_sable_usefix-1.21.1-1.0.0.jar`):

```text
      8470  dev/antigravity/sableusefix/mixin/client/SubLevelClipProbe.class
      6259  dev/antigravity/sableusefix/mixin/client/GameRendererPickFixMixin.class
      1022  dev/antigravity/sableusefix/SableUseFixMod.class
       795  META-INF/neoforge.mods.toml
       234  aeroscapes_sable_usefix.mixins.json
```

`javap -p -v` on `GameRendererPickFixMixin.class`:

```text
org.spongepowered.asm.mixin.Mixin(
  value=[class Lnet/minecraft/client/renderer/GameRenderer;]
  priority=1500
)
org.spongepowered.asm.mixin.injection.Inject(
  method=["pick(F)V"]
  at=[@org.spongepowered.asm.mixin.injection.At(value="RETURN")]
)
```

`aeroscapes_sable_usefix.mixins.json`:
`required=true`, `package="dev.antigravity.sableusefix.mixin"`,
`compatibilityLevel="JAVA_21"`, `minVersion="0.8"`,
`client=["client.GameRendererPickFixMixin"]`, `injectors.defaultRequire=1`.

`META-INF/neoforge.mods.toml` `[[mixins]]` block (quoted format from sablefix):

```toml
[[mixins]]
config = "aeroscapes_sable_usefix.mixins.json"
```

## Dedicated-server boot evidence

Mirror `/tmp/opencode/aero-boot/` with jar copied into `mods/`, script
`boot-usefix.sh` (`(sleep 130; echo stop) | timeout 250 ./run.sh nogui > boot-usefix.log 2>&1`),
exit 0.

```text
[00:17:47] [Server thread/INFO] [minecraft/DedicatedServer]: Done (11.626s)! For help, type "help"
```

ERROR comparison vs `boot-sable207.log` baseline (timestamps stripped in diff; only
a worker thread-number token differs):

```text
baseline ERROR count: 7
usefix   ERROR count: 7
diff:
-[Worker-Main-7/ERROR] [minecraft/TagLoader]: Couldn't read tag list aeroscapes:modifiers/presets/lush ...
+[Worker-Main-1/ERROR] [minecraft/TagLoader]: Couldn't read tag list aeroscapes:modifiers/presets/lush ...
```

Same 7 baseline ERROR messages otherwise (2× `sable_interaction_fix` CRLF manifest
Mods Optimizer, 3× RuntimeDistCleaner client-class lines, TagLoader `lush`, e4mc).

Server log lines proving clean load and client-mixin absence on dedicated server:

```text
Found mixin config MixinConfig[config=aeroscapes_sable_usefix.mixins.json, requiredMods=[]]
Selecting config aeroscapes_sable_usefix.mixins.json
Preparing aeroscapes_sable_usefix.mixins.json (1)
[00:17:08] [modloading-worker-0/INFO] [de.an.sa.SableUseFixMod/]: Sable Use Fix loaded: client use-clip hook for Sable sub-levels
```

No `Mixing ...GameRendererPickFixMixin...` on the server (client section skipped by
design), and zero usefix mixin failure/InvalidInjection lines in `boot-usefix.log`
or `logs/debug.log`.

## Xvfb client boot evidence

Harness: `/tmp/opencode/aero-client-verify/launch.sh` under `DISPLAY=:98` (Xvfb),
client runtime NeoForge 21.1.268, game mods symlinked to the pack `mods/` +
`client/mods/` sets with patched Sable 2.0.7 and new
`aeroscapes_sable_usefix-1.21.1-1.0.0.jar` (symlink); script
`launch-usefix.sh` (`timeout 140 sh launch.sh > client-usefix.log 2>&1`).

Mixin apply line (target `GameRenderer` found; `defaultRequire=1` survived):

```text
[27Dec2026 00:17:54.588] [main/DEBUG] [mixin/]: Mixing client.GameRendererPickFixMixin from aeroscapes_sable_usefix.mixins.json into net.minecraft.client.renderer.GameRenderer
```

Config discovery / preparation and injector processing:

```text
[27Dec2026 00:17:24.117] ... Found mixin config MixinConfig[config=aeroscapes_sable_usefix.mixins.json, requiredMods=[]]
[27Dec2026 00:17:32.927] [mixin/]: Selecting config aeroscapes_sable_usefix.mixins.json
[27Dec2026 00:17:36.750] [mixin/]: Preparing aeroscapes_sable_usefix.mixins.json (1)
[27Dec2026 00:17:54.750] [mixin/]: aeroscapes_sable_usefix.mixins.json:client.GameRendererPickFixMixin from mod aeroscapes_sable_usefix->@Inject::sableusefix$onPickReturn(FLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V doesn't use it's CallbackInfo
```

Survival past bootstrap and mod construction:

```text
[00:17:54] [pool-10-thread-1/INFO] [minecraft/Bootstrap]: Vanilla bootstrap took 13536 milliseconds
[00:18:04] [modloading-worker-0/INFO] [de.an.sa.SableUseFixMod/]: Sable Use Fix loaded: client use-clip hook for Sable sub-levels
```

Failure scan across `client-usefix.log` and `game/logs/debug.log`:

```text
grep -ciE "InvalidInjection|Mixin apply for mod|MixinApplyError|MixinTransformerError" ...
client-usefix.log:0
debug.log:0
```

(Other packs' known startup warnings remain; no mixin-application failure lines for
this mod or others in these two logs.) After vanilla bootstrap the harness aborts
in native GLFW under Xvfb (`terminate called ... std::system_error`, exit 134) —
the same environmental limit documented for CLIENTFIX-REVIEW-D after mixin apply,
not a mixin/IP/sable error.

## Declaration checker evidence

`python3 tools/check_mod_compat.py --root .` in `aeroscapes-server` **after**
placing `mods/aeroscapes_sable_usefix-1.0.0.jar` (exit 0):

| Set | Top-level jars | Expanded jars | Present mod ids | Incompat | Required missing | Required version violation |
|---|---:|---:|---:|---:|---:|---:|
| SERVER | 160 | 414 | 305 | **0** | **0** | **0** |
| CLIENT | 169 | 438 | 317 | **0** | **0** | **0** |
| CLIENT_OLD_SABLE_2_0_7 | 169 | 438 | 317 | 1 | 0 | 0 |

The mod is included on both sides (SERVER jars 159→160, present ids 304→305;
CLIENT jars 168→169, present ids 316→317). The single
`CLIENT_OLD_SABLE_2_0_7` incompatibility is the known historical Sable-2.0.7 ×
Sodium declaration, not this mod (same 1 before and after).

## Artifacts / commits

- Source project: `/workspace/smoke/stargate-lab/aeroscapes_sable_usefix/`
  local git commit `5f80781` (no remote/push this round).
- Build output: `aeroscapes_sable_usefix-1.21.1-1.0.0.jar`
  (`00a176751435fdf12c3e21f396ab64c2b9d2a364abdda4028a9e3613909364b7`, 8642 B).
- Pack file: `aeroscapes-server/mods/aeroscapes_sable_usefix-1.0.0.jar` (same
  SHA-256); commit `2dc4c32` pushed ff to `origin/main` (`ff96f40..2dc4c32`),
  verified with `gh api repos/lo3chan/aeroscapes-server/commits/2dc4c32`.
- Docs commit in `vanilla-stargate`: `[tune][deepseek-flash] Sable use-clip fix
  build + boot + client evidence` (local only, no push).

## Manual in-game verification (design §5.3, host/client step)

World: grounded ship (assembled, stationary) carrying Physics Assembler, door,
furnace, crafting table, chest/toolbox. For each, test both stances — (i) standing
on main ground beside the ship, (ii) standing on the ship deck — with empty hand,
then with an item in hand; sneak variant for door/furnace.

- [ ] F3 crosshair target over each ship block shows the block (outline on ship
      block, not grass/air underneath); plot `BlockPos` ≈ 20.48M in debug.
- [ ] Right-click assembler (empty hand, hold): hold-and-drag UI appears;
      disassembly works.
- [ ] Right-click furnace / crafting table / chest: GUI opens. Door opens/closes.
- [ ] Right-click with a block/item on a ship block: item use/placement targets
      the ship (no ghost placement on main grass behind ship).
- [ ] Regression: punch/break ship blocks still works (no double-shove; fix-mod
      `ClientPunchFixMixin` interplay); break syncs to other tracking players;
      ship still punches/pushes from off-ship.
- [ ] Regression: aiming at main-level blocks near the ship still targets them
      (no false plot substitution when plot hit is farther); aiming at sky/mobs
      unchanged; seated-on-ship interactions unchanged (Sim#1215 is upstream).
- [ ] Debug cross-check: launch client with
      `-Daeroscapes_sable_usefix.debugClip=true`; on the repro geometry
      `grep "\[debugClip\] mismatch" logs/latest.log` returns nothing (manual
      loop agrees with the reporter's `sable$setIgnoreMainLevel(true)` clip);
      `[debugClip] substituted ...` lines show plot substitution.

## Rollback

Delete `aeroscapes_sable_usefix-1.0.0.jar` from
`aeroscapes-server/mods/` (and any synced client `mods/` copy, then restart
client/server), or revert pack commit `2dc4c32`. No configs, worlds, or other
mods are touched; Sable 2.0.7 and `sable_interaction_fix` remain unchanged.

## Addendum — USEFIX hardening (USEFIX-HARDEN, 2026-12-27, Muse Ember)

Applies the three reservations from `USEFIX-REVIEW.md` (256b192). Source project
local commit `8aba19a` (prior `5f80781`); diff scope = mixin `.java` +
`neoforge.mods.toml` only.

1. **Foreign-hit guard** (`GameRendererPickFixMixin.sableusefix$onPickReturn`):
   the old `ci.isCancelled()` check was dead (Mixin allocates a fresh
   `CallbackInfo` per injector, so IP HEAD `cancel()` never reaches this RETURN
   callback) and was removed in `d05b201`; the current guard returns on
   `EntityHitResult`, plot-containing `getContaining(level, pos) != null`, or
   `Type.BLOCK` + main-level `isAir()` (foreign hit), while genuine main
   `Type.BLOCK` proceeds to the nearer-check and `Type.MISS` to the miss path.
   **Residual (USEFIX-REVIEW3.md):** IP HEAD-cancel is unobservable from RETURN,
   and an IP remote `Type.BLOCK` hit at a pos coincidentally main-solid can
   bypass the guard (narrow, fail-open targeting limitation; no crash).
2. **Fail-safe catch:** the whole re-clip + substitution body is wrapped in
   `try { … } catch (Throwable t) { … }`; on exception, if system property
   `aeroscapes_sable_usefix.debugClip` is true the stack trace goes to
   `System.err`, otherwise it is swallowed silently — the per-frame hook can
   never crash the client, fails open keeping the original `mc.hitResult`.
   Existing null/empty guards unchanged.
3. **Design dependency ranges** (`META-INF/neoforge.mods.toml`, per
   USEFIX-DESIGN.md lines 400–402 / 465: "`sable [2.0.7,2.1.0) AFTER BOTH`,
   `minecraft [1.21.1]`, `neoforge [21.1.228,)`"):
   `sable [2.0.7,2.1.0)`, `neoforge [21.1.228,)`, `minecraft [1.21.1]` (exact).
   Replaces the looser `[2.0.0,)` / `[21.1.0,)` / `[1.21.1,)`.

- **aero_cam_sync limitation (closed by the later camera-origin addendum
  below):** the eye-ray historically ignored `aero_cam_sync`'s `PickScope` tilt.
  The re-clip ray now derives origin/direction from `Minecraft.gameRenderer`
  `getMainCamera()` (see addendum "Camera-derived re-clip ray"); tilted behavior
  still requires in-game confirmation.

New jar: `aeroscapes_sable_usefix-1.21.1-1.0.0.jar`, SHA-256
`fa0db54e36f9aa7693393092ea42d6f7c7c55bdbd6c8677a35d14a975034a121`, **8895 bytes**
(prior `00a17675…`, 8642 B). Packed as `mods/aeroscapes_sable_usefix-1.0.0.jar`
in `aeroscapes-server`, commit `fa1f051` pushed ff `2dc4c32..fa1f051`, `gh api`
verified (jar only, LFS oid = new SHA).

Re-verify evidence (new jar swapped into both harnesses):

- **Server boot** (`/tmp/opencode/aero-boot/boot-usefix-harden.log`):
  `[00:30:07] [Server thread/INFO] [minecraft/DedicatedServer]: Done (8.174s)!`;
  ERROR count **7 = 7** vs `boot-sable207.log`; normalized ERROR diff
  (timestamps + worker-thread id stripped) **identical**; stub clean
  (`Sable Use Fix loaded: …`), 0 `Mixing client.GameRendererPickFixMixin` and
  0 InvalidInjection on the dedicated server.
- **Xvfb client** (`client-usefix-harden.log`; stale `game/.mixin.out` +
  stale `debug.log` removed first, per §6 harness note):
  `[27Dec2026 00:32:05.026] [main/DEBUG] [mixin/]: Mixing
  client.GameRendererPickFixMixin from aeroscapes_sable_usefix.mixins.json into
  net.minecraft.client.renderer.GameRenderer`; `Vanilla bootstrap took 8575
  milliseconds`; `grep -ciE "InvalidInjection|Mixin apply for mod|
  MixinApplyError|MixinTransformerError"` = **0** in both
  `client-usefix-harden.log` and fresh `game/logs/debug.log` (exit 134 = known
  Xvfb GLFW abort after mixin apply).
- **Checker** (`check_mod_compat.py --root aeroscapes-server` after jar
  placement in the pack repo, exit 0): SERVER `160/414/305 | 0 | 0 | 0`,
  CLIENT `169/438/317 | 0 | 0 | 0` — 0 incompatibilities / missing / required
  version violations (`CLIENT_OLD_SABLE_2_0_7` historical 1 unchanged);
  pack Sable 2.0.7 ∈ `[2.0.7,2.1.0)`, NeoForge 21.1.268 ∈ `[21.1.228,)`,
  MC 1.21.1 ∈ `[1.21.1]`.

## Addendum — Foreign-hit guard replacing dead cancel check (USEFIX-FIX2, 2026-12-27, DeepSeek Flash)

Applies `USEFIX-REVIEW2.md` §1: the `ci.isCancelled()` guard was dead code
because Mixin allocates a fresh `CallbackInfo` per injector, so IP
`MixinGameRenderer_B`'s HEAD `cancel()` on its own cancellable callback never
reaches this non-cancellable RETURN callback. It is removed and replaced with
foreign-hit detection in `GameRendererPickFixMixin.sableusefix$onPickReturn`
(source project local commit `d05b201`, prior `8aba19a`; diff scope = mixin
`.java` only).

Guard logic before re-clip/substitution (inside the existing `try` /
`catch (Throwable)`):

- Current `mc.hitResult instanceof EntityHitResult` → return; never override
  entity targeting.
- Current `BlockHitResult`:
  - `getContaining(level, pos) != null` → already a Sable plot hit (the
    sub-level clip won) → return.
  - `getType() == BLOCK` and main-level `level.getBlockState(pos).isAir()` →
    return without substituting. (`BlockHitResult` carries no `BlockState` in
    1.21.1; a BLOCK result claims a non-air block at `pos`, so air in the main
    level at this non-plot position means the hit came from a foreign space —
    e.g. IP's remote-dimension `hitResult` written during portal rendering —
    and must be preserved.)
  - `getType() == BLOCK` with non-air main-level state → genuine main hit →
    existing `distanceSquaredWithSubLevels` nearer-hit comparison proceeds.
  - `getType() == MISS` (including IP's portal-point
    `BlockHitResult.miss`) → existing miss path proceeds (any in-range plot
    hit beats a miss).
- `orig == null` / MISS re-clip logic, try/catch fail-open catch,
  `debugClip` gating and dependency ranges (`sable [2.0.7,2.1.0)`,
  `minecraft [1.21.1]`, `neoforge [21.1.228,)`) are unchanged. The stale
  catch comment now reads that fail-open leaves `hitResult` as-is (either
  `orig` or the last validated plot `best`), since a throw after the single
  write can leave that valid `best` in place.

New jar: `aeroscapes_sable_usefix-1.21.1-1.0.0.jar`, SHA-256
`71c8efc332b0913e3b7efdc5a254717b1b3ff93964e5047fe86dc3ab626ff809`, **8984
bytes** (prior `fa0db54e…`, 8895 B). `javap -c` on the new class shows 0
`isCancelled` references and the `getBlockState`/`isAir` foreign check. Packed
as `mods/aeroscapes_sable_usefix-1.0.0.jar` in `aeroscapes-server`, commit
`9aed278` pushed ff `fa1f051..9aed278`, `gh api` + `ls-remote` verified (jar
only, LFS oid = new SHA).

Re-verify evidence (new jar swapped into both harnesses):

- **Server boot mirror** (`/tmp/opencode/aero-boot/boot-usefix-foreign.log`):
  `[00:42:14] [Server thread/INFO] [minecraft/DedicatedServer]: Done (20.116s)!`;
  ERROR count **7 = 7** vs `boot-sable207.log`; normalized ERROR diff
  (timestamps + worker-thread id stripped) **identical**; stub clean
  (`Sable Use Fix loaded: …`); 0 `GameRendererPickFixMixin` /
  `InvalidInjection` on the dedicated server.
- **Xvfb client** (`client-usefix-foreign.log`; stale `game/.mixin.out` +
  `game/logs/debug.log` removed first): `game/logs/debug.log:20004`
  `[27Dec2026 00:41:23.469] ... Mixing client.GameRendererPickFixMixin from
  aeroscapes_sable_usefix.mixins.json into
  net.minecraft.client.renderer.GameRenderer`; `Vanilla bootstrap took 11998
  milliseconds`; `grep -ciE "InvalidInjection|Mixin apply for mod|MixinApplyError|MixinTransformerError"`
  = **0** in both `client-usefix-foreign.log` and fresh `game/logs/debug.log`
  (exit 134 = known post-apply Xvfb GLFW abort).
- **Checker** (`check_mod_compat.py --root .` in `aeroscapes-server` after jar
  placement, exit 0): SERVER `160 | 414 | 305 | 0 | 0 | 0`, CLIENT
  `169 | 438 | 317 | 0 | 0 | 0`; 0 triggered incompatibilities / required
  missing / required version violations (`CLIENT_OLD_SABLE_2_0_7` historical
  1 unchanged).

## Addendum — Camera-derived re-clip ray (USEFIX-CAM, 2026-12-27, Hy4.1)

Closes the `aero_cam_sync.PickScope` tilt limitation noted in the hardening
addendum. Source project local commit `5cb7317` (prior `d05b201`); diff scope =
`GameRendererPickFixMixin.java` only (one import + origin/direction lines).
Everything else is untouched: foreign-hit guard, nearer-distance check,
`catch (Throwable)` fail-open + `debugClip`, priority 1500, dep ranges.

- **Before** (`GameRendererPickFixMixin.java:82-84`):
  `eye = Sable.HELPER.getEyePositionInterpolated(cam, partialTick);`
  `look = cam.getViewVector(partialTick);`
  `end = eye.add(look.scale(blockRange));`
- **After**:
  `Camera mainCamera = mc.gameRenderer.getMainCamera();`
  `eye = mainCamera.getPosition();`
  `forward = new org.joml.Vector3f(0.0F, 0.0F, -1.0F).rotate(mainCamera.rotation());`
  `look = new Vec3(forward.x(), forward.y(), forward.z());`
  `end = eye.add(look.scale(blockRange));`

Vanilla evidence (`javap -c`, NeoForge 21.1.268 client jar
`/tmp/opencode/aero-client-verify/mc/libraries/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-client.jar`,
matching `vanilla-stargate/build/moddev/artifacts/neoforge-21.1.248-merged.jar`
and sources `GameRenderer.java:798-834`): `GameRenderer.renderLevel(DeltaTracker)`
gets `DeltaTracker.getGameTimeDeltaPartialTick(true)` and calls `pick(F)V`
(first act), then `Camera.setup(BlockGetter, Entity, boolean, boolean, float)`
with that same partialTick; `Camera.setup` stores `partialTickTime`, posts
`ViewportEvent.ComputeCameraAngles` using `Entity.getViewYRot(partialTick)` /
`getViewXRot(partialTick)`, calls `setRotation(yaw, pitch, roll)` (which does
`FORWARDS.rotate(rotation, forwards)` with `FORWARDS = (0,0,-1)`), and calls
`setPosition(Mth.lerp(partialTick, xo, x), …, eyeHeightOld..eyeHeight)` for
`Camera.getPosition()`. Private `GameRenderer.pick(Entity,DDF)` derives
`Entity.getEyePosition(partialTick)` + `Entity.getViewVector(partialTick)` ×
`Math.max(blockInteractionRange, entityInteractionRange)`; our re-clip keeps
`blockInteractionRange` and the injected `partialTick` frame's interpolated
main camera, and rotating `(0,0,-1)` by `mainCamera.rotation()` also captures
`aero_cam_sync.CameraController.applyCameraRotation` (which mutates
`camera.rotation()` after `Camera.setup` without refreshing `forwards`).

**Static-verification honesty:** these checks prove build, mixin apply, and
clean boot only; tilted-camera in-game targeting under `aero_cam_sync` still
needs manual confirmation (USEFIX-BUILD §5.3).

New jar: `aeroscapes_sable_usefix-1.21.1-1.0.0.jar`, SHA-256
`f1b6abd4243a0d3e16d2a0afc01f4036fb886097798642837c754b788436baef`,
**9233 bytes** (prior `71c8efc3…`, 8984 B). Packed as
`mods/aeroscapes_sable_usefix-1.0.0.jar` in `aeroscapes-server`, commit
`9f620e7` pushed ff `0142f57..9f620e7` (descendant of `edc9778` incl. parallel
config/doomgate commits; jar file only), `gh api` verified (LFS oid = new SHA).

Re-verify evidence (new jar in both harnesses and the pack):

- **Server boot mirror** (`/tmp/opencode/aero-boot/boot-usefix-foreign.log`,
  overwritten by this run): `Done (8.482s)!`; `/ERROR\]` **7 = 7** vs
  `boot-sable207.log`, normalized ERROR diff (ANSI, timestamps,
  `Worker-Main-N`) identical; `Sable Use Fix loaded: …` present, 0
  `GameRendererPickFixMixin` / `InvalidInjection` on the dedicated server.
- **Xvfb client** (`client-usefix-foreign.log` + fresh `game/logs/debug.log`;
  stale `.mixin.out` and `debug.log` removed first): `debug.log:20010`
  `Mixing client.GameRendererPickFixMixin from aeroscapes_sable_usefix.mixins.json
  into net.minecraft.client.renderer.GameRenderer`; `Vanilla bootstrap took 12255
  milliseconds`; `grep -ciE "InvalidInjection|Mixin apply for mod|
  MixinApplyError|MixinTransformerError"` = **0** in both logs (exit 134 =
  known post-apply Xvfb GLFW abort).
- **Checker** (`check_mod_compat.py --root .` in `aeroscapes-server` after jar
  placement, exit 0): SERVER `160 | 414 | 305 | 0 | 0 | 0`, CLIENT
  `169 | 438 | 317 | 0 | 0 | 0`; 0 incompatibilities / missing / required
  version violations (`CLIENT_OLD_SABLE_2_0_7` historical 1 unchanged).
