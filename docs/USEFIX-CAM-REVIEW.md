# USEFIX-CAM review — camera-derived re-clip ray (f1b6abd4…)

Reviewer: Muse (muse-ember), design author; fixer Hy. Scope: project
commit `5cb7317` (parent `d05b201`) + aeroscapes-server `9f620e7`
(packed jar `aeroscapes_sable_usefix-1.0.0.jar`) + vanilla docs `17dacf8`.
Review only; no code changed by reviewer.

## Verdict

**PASS with reservations.** The change is mechanically sound for the
first-person tilted case it targets, artifacts and evidence reproduce
exactly, and guards are untouched. Reservations: the ray is
**one frame stale** (see §2 — the builder's frame-order evidence was
right, the in-code comment is wrong), the old ray was not as "untilted"
as claimed (§1), and third-person/deviating camera modes are unhandled
and untested. In-game tilted targeting remains unconfirmed (docs say
so honestly).

## 1. Cam-sync mutation adjudication — claimed source is real, but not the only one

`aero_cam_sync-1.4.0.jar` (pack `mods/`, `javap -c -p`):

- `mixins.client.CameraMixin` is `@Inject(method="setup", at=TAIL)` on
  `Camera`; it calls `CameraController$Frame.applyTiltToCamera(camera, f)`
  → `CameraController.applyToCamera`, which (when `rotationActive()`)
  calls `applyCameraRotation(camera)`, and (when `posShiftActive()`)
  `camera.setPosition(computeCameraPosition(camera.getPosition(), f))`.
- `applyCameraRotation`: `tilt = effectiveTilt()` (copy of `smoothedTilt`,
  slerped by `wallScale` if < 0.999); then
  `tilt.mul(new Quaternionf(camera.rotation()))` and
  `camera.rotation().set(tilt)`. I.e. the **live rotation quaternion is
  mutated in place, post-setup; `forwards/up/left` are not refreshed**
  (no `setRotation` call). Therefore `(0,0,-1).rotate(mainCamera.rotation())`
  captures the tilt, whereas `camera.getLookVector()`/forwards would not.
  Builder's core mechanical claim is **correct**.

- However, cam-sync *also* tilts the entity view vector:
  `mixins.EntityLookMixin` `@Inject(getViewVector/getLookAngle, RETURN)`
  transforms the return by `TiltAccess.getLookTilt(player)` →
  `ClientTiltAccess.getClientLookTilt` = `rotationActive() ?
  CameraController.getSmoothedTilt() (= effectiveTilt()) : null`.
  And `mixins.client.SableEyeMixin` `@Inject(getEyePositionInterpolated,
  RETURN)` adds `aimEyeOffset` (pos-tilt based) to the old eye source.
  So the pre-fix ray (`HELPER.getEyePositionInterpolated(cam, f)` +
  `cam.getViewVector(f)`) was **already tilt-adjusted** when cam-sync's
  gates pass; the code comment "rather than using the untilted
  player-eye vector" overstates the delta.

- Adjudication: **not the wrong source.** Both paths share
  `effectiveTilt()`/`smoothedTilt`; `tilt.mul(vanillaRot)·(0,0,-1)` equals
  `tilt·(vanilla view vector)` modulo roll about the forward axis
  (roll leaves `(0,0,-1)` invariant). The real functional delta is the
  **origin**: first-person rendered camera position (incl. cam-sync's
  `setPosition` pos-shift from the previous setup) instead of current
  interpolated eye + aim offset — consistent with cam-sync's own
  `PickScopeMixin` (`@WrapMethod pick(F)V`), whose first-person
  `pickOrigin(f)` is likewise `getMainCamera().getPosition()`.
  Caveat: `CameraMixin` has extra gates (mod-enabled, vehicle,
  suppression, blacklist) that `EntityLookMixin` lacks, so the two
  sources can diverge in edge configs.

## 2. Frame order — builder's order claim was correct; 1-frame lag is real

`javap -c net.minecraft.client.renderer.GameRenderer` (merged
21.1.248; builder cited 21.1.268 client — same code): in
`renderLevel(DeltaTracker)`, `pick(F)V` is invoked at bytecode
offset **42**, `Camera.setup(...)` at offset **187**. There is no
earlier setup in the method. `Camera.setup` stores lerped position
`Mth.lerp(partialTick, xo, x)` + lerped eyeHeight via `setPosition`,
and `setRotation(yaw, pitch, roll)` sets
`rotation.rotationYXZ(π−yaw, −pitch, −roll)` and
`forwards = FORWARDS(0,0,-1).rotate(rotation)`.

Consequence: at our `@Inject(pick, RETURN)` (inside pick, hence also
inside cam-sync's `@WrapMethod` scope), `getMainCamera()` still holds
**the previous frame's** setup — previous partialTick lerp, previous
yaw/pitch/roll, previous smoothed tilt, previous pos-shift. The
in-file comment ("Main camera is set up for this render frame…",
mixin lines 83–87) and the addendum phrase "the injected
partialTick frame's interpolated main camera" are therefore
inaccurate, even though the addendum's own order evidence
("pick first, then Camera.setup") is correct.

Assessment: sound-but-stale. The re-clip ray lags the ray vanilla/
Sable just picked with (current partialTick) by one frame at any
fps. For click targeting this is normally imperceptible except on
fast flicks/high velocity; it also matches PickScope's own
first-person origin choice. Honest acceptance, not a blocker.
A current-frame alternative existed (keep interpolated eye /
EntityLook-tilted view vector), which is the trade-off the builder
implicitly made; this should be recorded, not hidden.

Third-person residual: origin/direction are taken from the main
camera unconditionally. Detached (zoom/mirrored-front/sleeping)
camera position/rotation deviates from vanilla's entity-eye pick
and from PickScope's third-person origin (`eye + tiltOffset`);
mirrored front view flips the derived forward. Untested in-game;
worst residual after in-game confirmation gap.

## 3. Guards unchanged

`5cb7317` diff = 1 file (`GameRendererPickFixMixin.java`, +10/−2):
one import + origin/direction lines only. Foreign-hit guard
(BLOCK-type resolving to air, lines 62–75), entity-hit return,
already-plot return, nearer-distance + range checks,
`catch (Throwable)` fail-open with `aeroscapes_sable_usefix.debugClip`,
priority 1500 (`@Mixin(priority = 1500)`), and dep ranges
(sable `[2.0.7,2.1.0)`, neoforge `[21.1.228,)`, minecraft `[1.21.1]`)
all verified unchanged in current source. `blockRange` still
`player.blockInteractionRange()` (vanilla private
`pick(Entity,DDF)` uses max(block, entity) × `getEyePosition(f)` +
`Entity.pick`/`getViewVector(f)` — verified in javap; keeping block
range is the design intent).

## 4. Artifacts — exact

- `sha256sum mods/aeroscapes_sable_usefix-1.0.0.jar` =
  `f1b6abd4243a0d3e16d2a0afc01f4036fb886097798642837c754b788436baef`,
  **9233 bytes** ✓ (also identical in `/tmp/opencode/aero-boot/mods/`).
- `9f620e7` touches only that jar; LFS pointer oid =
  `sha256:f1b6abd4…`, size 9233 ✓.
- `git ls-remote origin HEAD` = `9f620e7e8671…` — pushed head equals
  the reviewed commit; parent `0142f57` (parallel AERO-CONFIG) ✓
  descendant-or-equal satisfied (equal).

## 5. Evidence — reproduces, mod-state consistent despite parallel churn

- Boot: `/tmp/opencode/aero-boot/boot-usefix-foreign.log` —
  `Done (8.482s)!` (line 2685), `Sable Use Fix loaded` present,
  0 `GameRendererPickFixMixin`/`InvalidInjection`. Mod list at that
  boot: `aeroscapes_sable_usefix 1.0.0` with jar mtime 02:12:08 =
  the new jar (sha above), `doomgate 1.0.0` (fork swap already in) —
  claim integrity holds. Normalized ERROR lines vs
  `boot-sable207.log`: **7 = 7, identical** modulo timestamps/
  `Worker-Main-N` (reviewer rerun). Parallel `boot-config-tune.log`
  (02:16) reused the same mirror/jar sha and did not overwrite this
  log; its later mtime does not invalidate the 02:13–02:14 boot.
- Client: `game/logs/debug.log:20010` exact Mixing line for
  `client.GameRendererPickFixMixin … into GameRenderer`;
  `Vanilla bootstrap took 12255 milliseconds`;
  `InvalidInjection|MixinApplyError|…` count **0** in both client
  logs (reviewer grepped the actual files).
- Checker rerun (`tools/check_mod_compat.py --root .`, exit 0):
  SERVER `160 | 414 | 305 | 0 | 0 | 0`, CLIENT `169 | 438 | 317 | 0 | 0 | 0`
  — matches addendum verbatim.

## 6. Docs (17dacf8) honesty

Limitation text now states the camera-derived ray and explicitly
requires in-game confirmation for tilted behavior; the
static-verification honesty paragraph is present and accurate.
Minor inaccuracies to fix opportunistically (not blocking): the
"this render frame / injected partialTick frame's interpolated
main camera" wording (§2 above) and "untilted player-eye vector"
in the source comment (§1).

## Residuals (worst first)

1. Tilted in-game targeting under aero_cam_sync still unconfirmed
   (static/boot/client-mixin evidence only).
2. One-frame-stale camera ray by construction (see §2).
3. Third-person/mirrored/spectator camera modes take a detached
   camera ray diverging from vanilla + PickScope semantics.
