# USEFIX-REVIEW — cross-family review of `aeroscapes_sable_usefix` 1.0.0

Reviewer: Hy (hy4.1-flash), 2026-12-27. **REVIEW ONLY — no code edits.**
Baseline: `docs/USEFIX-DESIGN.md` (41e84f9); builder claims: `docs/USEFIX-BUILD.md` (e2fe20b);
source: `/workspace/smoke/stargate-lab/aeroscapes_sable_usefix` (`5f80781`);
pack commit `2dc4c32` (vanilla remote head `610d19f` before this batch).

## Verdict

**PASS with reservations (ship-safe, not join-breaking).** The single client mixin matches
USEFIX-DESIGN §4.2's target, annotation shape, re-clip math, hit substitution, and null/empty
guards; jar SHA/size and LFS oid recompute exactly; boot/client/checker evidence reproduces.
Three real caveats, none of which crash clients on join:
1. **Immersive Portals also `@Inject`s `GameRenderer.pick(F)V` at RETURN and substitutes
   `mc.hitResult`** — design §4.4 only checked Sable and `sable_interaction_fix`, not IP.
   Priority 1500 puts the fix after IP in practice, so it can override IP's cross-portal
   targeting near ships (and runs on IP's HEAD-cancelled pick with stale hitResult).
2. **No try/catch / safe-fail in the per-frame `pick` RETURN hook** — latent render-thread
   crash amplifier on any unexpected Sable/pose exception (design flagged this explicitly).
3. **Dependency ranges looser than design** (`sable [2.0.0,)` vs `[2.0.7,2.1.0)`),
   advertising compatibility with Sable versions that may lack the compile-linked APIs.

## 1. Design fidelity

### 1.1 One client mixin — exact quotes

`src/main/java/dev/antigravity/sableusefix/mixin/client/GameRendererPickFixMixin.java:33-37`:

```java
@Mixin(value = GameRenderer.class, priority = 1500)
public abstract class GameRendererPickFixMixin {

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void sableusefix$onPickReturn(float partialTick, CallbackInfo ci) {
```

`src/main/resources/aeroscapes_sable_usefix.mixins.json`:

```json
{
  "required": true,
  "package": "dev.antigravity.sableusefix.mixin",
  "compatibilityLevel": "JAVA_21",
  "minVersion": "0.8",
  "client": [
    "client.GameRendererPickFixMixin"
  ],
  "injectors": {
    "defaultRequire": 1
  }
}
```

`src/main/resources/META-INF/neoforge.mods.toml`:

```toml
[[mixins]]
config = "aeroscapes_sable_usefix.mixins.json"

[[dependencies.aeroscapes_sable_usefix]]
modId = "neoforge"
type = "required"
versionRange = "[21.1.0,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.aeroscapes_sable_usefix]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.aeroscapes_sable_usefix]]
modId = "sable"
type = "required"
versionRange = "[2.0.0,)"
ordering = "AFTER"
side = "BOTH"
```

Exactly one mixin class, client-only, `@Inject` RETURN `pick(F)V`, priority 1500,
`defaultRequire=1`, `compatibilityLevel=JAVA_21`, `required=true`, `[[mixins]]` present.
`javap -p -v` on the built class confirms
`@Mixin(value=[class Lnet/minecraft/client/renderer/GameRenderer;], priority=1500)` and
`@Inject(method=["pick(F)V"], at=[@At(value="RETURN")])`.
`SableUseFixMod.java` is a pure `@Mod` stub logging one line; `SubLevelClipProbe.java` is a
package-private utility (not a mixin).

### 1.2 Re-clip logic vs design §4.2

- **Fast paths:** `mc.level`/`mc.player` null check; `orig instanceof BlockHitResult blockHit
  && Sable.HELPER.getContaining(level, blockHit.getBlockPos()) != null` → keep (already plot);
  `orig instanceof EntityHitResult` → keep; `mc.getCameraEntity() == null` → keep. Matches design.
- **Plot-space ray construction** (`GameRendererPickFixMixin.java:58-62,73-85`):
  `blockRange = mc.player.blockInteractionRange()`; `eye =
  Sable.HELPER.getEyePositionInterpolated(cam, partialTick)`; `look =
  cam.getViewVector(partialTick)`; `end = eye.add(look.scale(blockRange))`;
  `new BoundingBox3d(eye, end)` (verified via `javap -c`: constructor calls `set(double×6)`
  which normalizes min/max with `Math.min`/`Math.max`, so negative-looking rays are fine);
  `Sable.HELPER.getAllIntersecting(level, bbox)`; pose =
  `(level instanceof LevelPoseProviderExtension ext) ? ext.sable$getPose(sub) : null`,
  fallback `sub.logicalPose()`, `if (pose == null) continue`;
  `plotFrom = pose.transformPositionInverse(eye)`, `plotTo = pose.transformPositionInverse(end)`;
  `new ClipContext(plotFrom, plotTo, Block.OUTLINE, Fluid.NONE, cam)`.
  This is the design's exact math and matches vanilla `GameRenderer.pick` + Sable's
  `clip_overwrite.GameRendererMixin` eye redirect + `camera_rotation.EntityMixin` view-vector
  rotation (both inherited because the RETURN inject runs inside Sable's pose-supplier wrap and
  `aero_cam_sync.PickScopeMixin`'s try/finally around `original.call`).
- **Per-sublevel traversal:** `SubLevelClipProbe.traversePlot(level, ctx)` replicates Sable's
  `BlockGetterMixin.originalClip` bytecode verbatim (`BlockGetter.traverseBlocks`,
  `getBlockState`, `getFluidState`, `getBlockShape`, `clipWithInteractionOverride`,
  `getFluidShape`, `fluidShape.clip`, `blockDistSqr <= fluidDistSqr ? blockHit : fluidHit`,
  miss = `BlockHitResult.miss(to, Direction.getNearest(from - to), BlockPos.containing(to))`),
  minus main-level arbitration and the `:119` start-in-plot guard — exactly as designed.
  Verified against Sable 2.0.7 jar `javap -c -p` for `originalClip`/`lambda$originalClip$0`.
- **Nearer-hit substitution** (`GameRendererPickFixMixin.java:64-100`):
  `best = orig`; if `orig == null || orig.getType() == MISS` then `bestDistSqr = rangeSqr`
  else `bestDistSqr = HELPER.distanceSquaredWithSubLevels(level, orig.getLocation(), eye)`;
  per candidate `distSqr = HELPER.distanceSquaredWithSubLevels(level, hit.getLocation(), eye)`,
  substitute only when `hit.getType() == BLOCK && distSqr < bestDistSqr && distSqr <= rangeSqr`;
  `mc.hitResult = best` on change.
  Handles: miss→plot hit substitute ✓; main block hit nearer→keep (strict `<`) ✓;
  plot BLOCK already present→fast-path keep ✓; plot traverse MISS (`hit.getType() != BLOCK`)
  →keep original ✓; `EntityHitResult`→keep ✓; empty sublevel list→`getAllIntersecting`
  returns `List.of()` on non-`SubLevelContainerHolder` and `ListBackedFilterIterator` over
  `allSubLevels` otherwise, no throw ✓.
- **`javap` API verification** against pack Sable `2.0.7` (`3b06595f…`) and nested companion
  `sable-companion-common-1.21.1-1.6.0.jar` — all called signatures exist:
  `Sable.HELPER` (`public static final ActiveSableCompanion`),
  `ActiveSableCompanion.getContaining(Level, Vec3i) -> SubLevel` (BlockPos is Vec3i),
  `getAllIntersecting(Level, BoundingBox3dc) -> Iterable<SubLevel>`,
  `getEyePositionInterpolated(Entity, float) -> Vec3`,
  `distanceSquaredWithSubLevels(Level, Position, Position) -> double`
  (verified bytecode: projects *both* points out of their containing plots before
  `distanceSquared`, so plot-space hit location vs main-projected eye is correct),
  `LevelPoseProviderExtension.sable$getPose(SubLevel) -> Pose3dc`,
  `SubLevel.logicalPose() -> Pose3dc`,
  `Pose3dc.transformPositionInverse(Vec3) -> Vec3`,
  `BoundingBox3d(Vec3, Vec3)`, `ClipContextExtension.sable$setIgnoreMainLevel(boolean)`.
- **Debug flag:** `Boolean.getBoolean("aeroscapes_sable_usefix.debugClip")` static final,
  default off; `logSubstitution` and `debugCrossCheck` return immediately when off. When on,
  `debugCrossCheck` runs the reporter's `sable$setIgnoreMainLevel(true)` clip and logs
  rate-limited `[debugClip] substituted ...` / `[debugClip] mismatch ...` on change. Sane.

### 1.3 Deviations from design

| Item | Design §4.2/§5.1 | Built | Impact |
|---|---|---|---|
| `neoforge` dep | `[21.1.228,)` | `[21.1.0,)` | Documented builder deviation #1 (orchestrator STEER); low risk, compiled 21.1.268 |
| `minecraft` dep | `[1.21.1]` | `[1.21.1,)` | Looser upper bound; benign for 1.21.1 pack |
| `sable` dep | `[2.0.7,2.1.0)` | `[2.0.0,)` | **Real:** declares support for Sable 2.0.0–2.0.6 without verifying `LevelPoseProviderExtension`/`Pose3dc` Vec3 overload/`ClipContextExtension`; pack pins 2.0.7 so no current break |
| `[[mixins]]` | verification item | present, `config = "aeroscapes_sable_usefix.mixins.json"` | Conformant (builder deviation #2) |
| Debug cross-check | §4.2 note / §5.3 | implemented behind `-Daeroscapes_sable_usefix.debugClip=true` | Conformant (builder deviation #5) |
| Runtime interaction logic | §4.2 algorithm | **unchanged** | No seed deviation |

Builder claim "no seed deviation in the runtime interaction logic" holds.

## 2. Priority / interaction analysis

- **Sable:** `clip_overwrite.BlockGetterMixin` is `@Mixin(..., priority=1100)` (`javap -v`),
  `clip_overwrite.GameRendererMixin` has default 1000. Fix at 1500 is applied after Sable
  (`debug.log`: Sable `clip_overwrite.GameRendererMixin` 00:17:54.560 → usefix 00:17:54.588);
  its RETURN inject sees the final vanilla+Sable result. ✓ intended.
- **`sable_interaction_fix`:** no `GameRenderer` mixin in its 7 mixins (§2 design, §4.4); no conflict.
- **Immersive Portals (`immersive_portals-6.0.7-all.jar`, `imm_ptl.mixins.json`, no `mixinPriority`):**
  `qouteall.imm_ptl.core.mixin.client.interaction.MixinGameRenderer_B` (CFR) has
  `@Mixin(value={GameRenderer.class})` (default priority 1000) with **two** hooks on
  `GameRenderer.pick(F)V`:
  - `@Inject(method="Lnet/minecraft/client/renderer/GameRenderer;pick(F)V", at=@At("HEAD"), cancellable=true)`:
    `if (level != null && WorldRenderInfo.isRendering()) ci.cancel();`
  - `@Inject(method="Lnet/minecraft/client/renderer/GameRenderer;pick(F)V", at=@At("RETURN"))`:
    `BlockManipulationClient.updatePointedBlock(partialTick);`

  `BlockManipulationClient.updatePointedBlock` sets
  `client.hitResult = BlockManipulationClient.createMissedHitResult(cameraPos, hitPos)` and
  `remoteHitResult` when a portal is within reach and closer than the current target — i.e.
  **IP also substitutes `mc.hitResult` at RETURN of `pick(F)V`.** This was missed by design §4.4
  ("no fix-mod mixin targets `GameRenderer`" is true, but IP is not a fix-mod).
  - **Actual order:** Mixin `InjectionInfo.order` defaults to 1000 (`@Inject(order=...)`),
    *not* `@Mixin(priority=...)`; both injectors have order=1000, so their relative order
    follows mixin application order (`MixinInfo.compareTo` sorts ascending by priority).
    `debug.log` shows IP `MixinGameRenderer_B` mixed at 00:17:54.508 and usefix at
    00:17:54.588 ⇒ **IP RETURN runs first, usefix RETURN runs last**. That is the safer of the
    two orders for preserving the fix, but it means usefix can overwrite IP's portal MISS with a
    Sable plot hit when a sublevel lies in the eye→end AABB (breaking cross-portal interaction
    near ships), and can substitute a plot hit on frames where IP HEAD cancelled `pick`
    (RETURN still fires; `mc.hitResult` is then the previous frame's stale result).
  - **Hardening note:** relying on `@Mixin(priority=1500)` for injector ordering is implicit;
    `@Inject(order=2000)` would make "after IP RETURN" explicit.
- **`immersive_portal_sable_bridge-0.1.jar`:** `immersive_portal_sable_bridge.mixins.json`
  lists no `GameRenderer` mixin (common/client lists checked); no direct conflict.
- **`aero_cam_sync.mixins.json:client.PickScopeMixin` / `DebugPickTailMixin`:**
  `PickScopeMixin` `@WrapMethod(pick(F)V)` pushes `renderPose(partialTick)` supplier in
  try/finally and opens `PickScope` with a tilted origin; usefix RETURN runs inside the
  `original.call` (pose supplier still on stack ✓), but its eye uses
  `getEyePositionInterpolated(cam, partialTick)` and ignores `PickScope`/tilt offset, so when
  camera tilt is active the fix's ray can differ from Sable's tilted ray and substitute an
  unintended plot hit. `DebugPickTailMixin` is diagnostic-only (no `hitResult` write).

## 3. Build artifacts & pack commit

- Recomputed `sha256sum build/libs/aeroscapes_sable_usefix-1.21.1-1.0.0.jar` =
  `00a176751435fdf12c3e21f396ab64c2b9d2a364abdda4028a9e3613909364b7`, size **8642** (matches).
- `unzip -l` contents: `dev/antigravity/sableusefix/SableUseFixMod.class`,
  `dev/antigravity/sableusefix/mixin/client/{GameRendererPickFixMixin,SubLevelClipProbe}.class`,
  `aeroscapes_sable_usefix.mixins.json`, `META-INF/neoforge.mods.toml`, `META-INF/MANIFEST.MF`
  (12 entries, dirs included); no vendored libraries or extra classes.
- `META-INF/neoforge.mods.toml` dep ordering: `neoforge [21.1.0,)` NONE BOTH,
  `minecraft [1.21.1,)` NONE BOTH, `sable [2.0.0,)` **AFTER BOTH** (sable declared last).
- `git -C aeroscapes-server show --stat 2dc4c32`: 1 file changed,
  `mods/aeroscapes_sable_usefix-1.0.0.jar | 3 +++`; LFS pointer
  `oid sha256:00a176751435fdf12c3e21f396ab64c2b9d2a364abdda4028a9e3613909364b7`, `size 8642`
  == built jar SHA; materialized `mods/aeroscapes_sable_usefix-1.0.0.jar` sha256 recomputed identical.

## 4. Evidence recomputes

- **Boot:** `/tmp/opencode/aero-boot/boot-usefix.log` line 2791
  `[00:17:47] [Server thread/INFO] [minecraft/DedicatedServer]: Done (11.626s)! For help, type "help"`;
  `grep -c "/ERROR\]"` = **7** vs `boot-sable207.log` = **7**; normalized diff (ANSI,
  timestamps, worker-thread id) **identical**, only `Worker-Main-7` vs `Worker-Main-1`.
  `Found mixin config MixinConfig[config=aeroscapes_sable_usefix.mixins.json, requiredMods=[]]`
  and `Sable Use Fix loaded: ...` present; zero usefix mixin errors in `boot-usefix.log` or
  `logs/debug.log`; no `Mixing ...GameRendererPickFixMixin...` on dedicated server (client
  section skipped). ✓
- **Client Xvfb:** the "Mixing ..." line is in
  `/tmp/opencode/aero-client-verify/game/logs/debug.log:20004` (not `client-usefix.log`):
  `[27Dec2026 00:17:54.588] [main/DEBUG] [mixin/]: Mixing client.GameRendererPickFixMixin from aeroscapes_sable_usefix.mixins.json into net.minecraft.client.renderer.GameRenderer`;
  `client-usefix.log:1131` `Vanilla bootstrap took 13536 milliseconds`,
  `:1623` `Sable Use Fix loaded...`, `:1855` `terminate called ... std::system_error` (Xvfb
  GLFW environmental limit after mixin apply).
  `grep -ciE "InvalidInjection|Mixin apply for mod|MixinApplyError|MixinTransformerError"` =
  **0** in both `client-usefix.log` and `game/logs/debug.log`. ✓
- **Checker:** `python3 aeroscapes-server/tools/check_mod_compat.py --root aeroscapes-server`
  → `| SERVER | 160 | 414 | 305 | 0 | 0 | ... |`,
  `| CLIENT | 169 | 438 | 317 | 0 | 0 | ... |`,
  `SERVER`/`CLIENT` "No triggered incompatibilities, missing requirements, or required version
  violations"; `CLIENT_OLD_SABLE_2_0_7` historical 1 (Sable×Sodium), unrelated. ✓
  (Note: `--root aeroscapes` from `aeroscapes-server` fails with `FileNotFoundError`; the
  correct invocation is `--root aeroscapes-server` from `stargate-lab` or `--root .` from
  `aeroscapes-server`.)

## 5. Project git state

- `aeroscapes_sable_usefix`: `git log -1` = `5f80781a683b414b6fc232a9083223844d85cb73`
  ("Initial source: aeroscapes_sable_usefix 1.0.0 (client Sable use-clip fix)", 14 files,
  794 insertions); `git status --short` clean.
- `vanilla-stargate` docs commit `e2fe20b2c915e311843a689155dee323d5011b78`
  `[tune][deepseek-flash] Sable use-clip fix build + boot + client evidence`:
  **scope = `docs/USEFIX-BUILD.md` only** (299 insertions, 1 file changed). No source or jar in
  vanilla repo; source stays in sibling standalone project, pack jar LFS-committed in
  `aeroscapes-server` `2dc4c32`.

## 6. Security / safety

- **No network or file IO:** no `java.io`, `java.net`, `Socket`, `Files`, `URL`, `ProcessBuilder`
  imports in `src/**`; only SLF4J logging behind the debug property.
- **Client-crash analysis (ranked):**
  1. `Root cause of worst behavioral risk`: IP RETURN substitution conflict described in §2 —
     cross-portal interaction regression near ships, and IP-cancelled-pick frames; no crash.
  2. **Uncaught exception in per-frame hook:** no `try/catch` anywhere in
     `GameRendererPickFixMixin` or `SubLevelClipProbe`. An exception in any called Sable API
     (`getContaining`, `getAllIntersecting`, `getEyePositionInterpolated`, `distanceSquaredWithSubLevels`,
     `sable$getPose`, `transformPositionInverse`, `traversePlot`) propagates out of
     `GameRenderer.pick(F)V` → `renderLevel` → render tick, producing a repeatable
     client-side crash while the triggering geometry persists. Mitigations present:
     `level`/`player`/`cam`/`pose` null checks, `getAllIntersecting` empty-list safe, and all
     Sable calls are ones Sable's own pick chain already invokes each frame on 2.0.7; no crash
     observed in Xvfb client boot. Still, a defensive `catch (Throwable)` with fail-open
     (`return` keeping original `mc.hitResult`) would eliminate the class of frame-loop crashes.
  3. **Dep-range over-permissiveness:** `sable [2.0.0,)` (see §1.3) could load on an older
     Sable lacking the compile-linked helper/pose APIs → `NoSuchMethodError` or failed mixin
     apply, i.e. loud boot failure rather than silent corruption; pack pins 2.0.7.
  4. **aero_cam_sync tilt divergence:** untilted eye ray when `PickScope` active (§2); wrong
     target selection, not a crash.
- **Would this break clients on join?** **No.** The mixin applies cleanly (`defaultRequire=1`
  satisfied in Xvfb client log), does no IO, and its fast paths are inert when no sub-level
  intersects the ray AABB; dedicated-server boot is byte-for-byte baseline on ERRORs. The
  realistic failure is conditional targeting interference with Immersive Portals /
  `aero_cam_sync` when aiming at portals or tilted camera near ships, plus latent uncaught
  exception fragility; manual in-game verification (USEFIX-BUILD §5.3) remains outstanding.

## 7. Recommendation

Ship as-is for the pinned pack (Sable 2.0.7, NeoForge 21.1.268), with two follow-ups worth
doing before any wider rollout: (a) guard `sableusefix$onPickReturn` with a fail-open
`try/catch (RuntimeException|LinkageError)` and consider `@Inject(order=2000)` so ordering
against IP's RETURN hook is explicit; (b) tighten `sable` to `[2.0.7,2.1.0)` as designed.
