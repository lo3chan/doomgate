# USEFIX-REVIEW2 — final cross-family review of USEFIX hardening

Reviewer: Flash (deepseek-v4.1-flash), 2026-12-27. **REVIEW ONLY.**
Scope: `aeroscapes_sable_usefix` `8aba19a` (on `5f80781`), pack `aeroscapes-server`
`fa1f051` (on `2dc4c32`), vanilla docs `2bf55af` (on `256b192`), against
`docs/USEFIX-REVIEW.md` reservations, `USEFIX-DESIGN.md:400-402,465`, and
`USEFIX-BUILD.md` addendum.

## Verdict

**PASS on catch / ranges / artifacts / evidence; FAIL on the cancel guard claim.**

Reservations 2 and 3 are genuinely fixed and all artifact/evidence claims recompute.
Reservation 1 is **not fixed**: `if (ci.isCancelled()) return;` is dead code and the
hook still executes on Immersive Portals' HEAD-cancelled `pick(F)V`. No crash or
join blocker; blocks only claiming `USEFIX-REVIEW.md` reservation #1 closed.

## 1. Cancel guard (reservation 1) — INEFFECTIVE

- IP side is as claimed: `javap -v` on `qouteall/imm_ptl/core/mixin/client/interaction/MixinGameRenderer_B.class`
  from `immersive_portals-6.0.7.jar` shows
  `@Inject(method="Lnet/minecraft/client/renderer/GameRenderer;pick(F)V", at=@At("HEAD"), cancellable=true)`
  on `onUpdateTargetedEntity` (cancels when `level != null && WorldRenderInfo.isRendering()`).
  There is a separate RETURN injector `onUpdateTargetedEntityFinish` (no cancellable,
  default priority 1000 mixin; usefix is 1500, so IP applies first).
- **But `ci` in usefix's RETURN handler is a fresh `CallbackInfo` belonging to
  usefix's own injector, not IP's HEAD CallbackInfo.** `sponge-mixin-0.16.4+mixin.0.8.7`
  `CallbackInjector.inject`/`instanceCallbackInfo` allocates a new `CallbackInfo(name,
  cancellable)` per injector, passing `this.cancellable`; usefix's `@Inject` has no
  `cancellable=true` (`javap -v` on the mixin class; source `:36`), so its CallbackInfo
  is created with `cancellable=false` and `cancelled=false` in its own allocated local.
  IP's HEAD `cancel()` only sets IP's own CallbackInfo field (`onUpdateTargetedEntity`'s
  local); nothing shares or propagates that boolean to usefix's RETURN callback.
  `CallbackInfo.isCancelled()` is a plain field read, so it returns **false every time**.
- Worse, `BeforeReturn.find` scans every `InsnNode` with opcode RETURN in the current
  method (no skip of injected returns; verified from the Mixin jar bytecode). Since IP
  (priority 1000) injects its HEAD cancellation code (including an early `RETURN`)
  before usefix (priority 1500), usefix's RETURN point is placed before that injected
  early return too, so on IP-cancelled picks the usefix body runs with `orig` =
  previous stale `mc.hitResult` and can overwrite `mc.hitResult` during portal rendering.
  That is precisely the case reservation #1 intended to prevent.
- Guard placement itself is clean: bytecode offset 0-7 (`aload_2; isCancelled; ifeq;
  return`) is before the try range (exception table starts at offset 8), and the check
  cannot throw. The issue is semantics, not placement.

## 2. Catch scope (reservation 2) — CORRECT

- Source: `try {` line 42 through line 106; `catch (Throwable t)` lines 107-112.
  Bytecode exception table covers offsets 8..426 -> 429, i.e. every line from the
  `mc.level`/`mc.player` check through all Sable calls (`getContaining`,
  `getEyePositionInterpolated`, `distanceSquaredWithSubLevels`, `getAllIntersecting`,
  `sable$getPose`, `logicalPose`, `transformPositionInverse`), `traversePlot`, the
  single `mc.hitResult = best` write (offset 398-404), `logSubstitution`, and
  `debugCrossCheck`. The guard/cancel return is outside the try.
- Catch body logs `t.printStackTrace(System.err)` only when
  `Boolean.getBoolean("aeroscapes_sable_usefix.debugClip")`; silent otherwise. No
  `finally`, no catch around guard returns, no return value to corrupt. No
  double-substitution: single `best` local, one post-loop write. Only nit: the comment
  "keep orig hitResult" is not strictly true if an exception occurs after the
  `mc.hitResult = best` write (in `logSubstitution`/`debugCrossCheck`); result remains
  the new valid `best`, still fail-safe. Catch includes `Error`/`ThreadDeath` (broad,
  per request; per-frame hook cannot crash the client).

## 3. Dependency ranges (reservation 3) — EXACT

`META-INF/neoforge.mods.toml` (source and jar-embedded):
`sable [2.0.7,2.1.0)` ordering AFTER side BOTH; `minecraft [1.21.1]`;
`neoforge [21.1.228,)`. Matches `USEFIX-DESIGN.md` lines 400-402 and 465 verbatim
(`sable [2.0.7,2.1.0) AFTER BOTH`, `minecraft [1.21.1]`, `neoforge [21.1.228,)`).
`[[mixins]] config = "aeroscapes_sable_usefix.mixins.json"` present. Pack versions
Sable 2.0.7 / NeoForge 21.1.268 / MC 1.21.1 all satisfy.

## 4. Artifacts / commit scope — MATCH

- `build/libs/aeroscapes_sable_usefix-1.21.1-1.0.0.jar` and pack
  `mods/aeroscapes_sable_usefix-1.0.0.jar`: both size **8895**, SHA-256
  `fa0db54e36f9aa7693393092ea42d6f7c7c55bdbd6c8677a35d14a975034a121` (exact).
  Jar contains updated `GameRendererPickFixMixin.class` (`javap -c` shows
  `CallbackInfo.isCancelled` first, then try/catch handler) and updated toml.
- `git lfs ls-files` shows `fa0db54e36 * mods/aeroscapes_sable_usefix-1.0.0.jar`;
  pointer in `fa1f051` = same oid + size 8895. `fa1f051` touches only
  `mods/aeroscapes_sable_usefix-1.0.0.jar`. `gh api
  repos/lo3chan/aeroscapes-server/commits/main` = `fa1f051dfe60…`; `ls-remote` head
  same. Source commit `8aba19a` diff = mixin `.java` + toml only.

## 5. Evidence recompute — MATCH

- Server boot `/tmp/opencode/aero-boot/boot-usefix-harden.log`:
  `[00:30:07] ... Done (8.174s)!`; ERROR count 7 vs `boot-sable207.log` 7;
  independent timestamp/worker-id normalized diff = identical; stub
  `Sable Use Fix loaded: client use-clip hook for Sable sub-levels` present; 0
  `GameRendererPickFixMixin`/`InvalidInjection` on dedicated server.
- Client `/tmp/opencode/aero-client-verify/game/logs/debug.log` (mtime 00:32:21):
  line 20003 `[27Dec2026 00:32:05.026] ... Mixing client.GameRendererPickFixMixin
  ... into net.minecraft.client.renderer.GameRenderer`; line 19888 `Vanilla bootstrap
  took 8575 milliseconds`; line 20238 confirms handler uses CallbackInfo; grep -ciE
  `InvalidInjection|Mixin apply for mod|MixinApplyError|MixinTransformerError` = 0 in
  both debug.log and client-usefix-harden.log. Exit 134 = known post-apply Xvfb abort.
- Checker rerun (`check_mod_compat.py --root .` in `aeroscapes-server`, exit 0):
  SERVER `160 | 414 | 305 | 0 | 0 | 0`; CLIENT `169 | 438 | 317 | 0 | 0 | 0`;
  `CLIENT_OLD_SABLE_2_0_7` historical finding 1 unchanged.

## 6. Vanilla addendum `2bf55af` — SCOPED

Only `docs/USEFIX-BUILD.md` (+59 lines). Addendum describes cancel guard, catch,
ranges, and includes the `aero_cam_sync` limitation sentence mentioning `PickScope`
tilt (lines 325-326). Claims about guard are inaccurate per §1, but doc scope itself
is clean.

## Recommendation

Do not change the ship decision for the mod's use-clip behavior (ranges/jar/evidence
all reproduce; no crash regression). Before marking `USEFIX-REVIEW.md` reservation #1
closed, either replace the dead `ci.isCancelled()` check with an actually working
skip (e.g. an explicit IP-render-state check / `@WrapMethod` ordering that keeps
RETURN semantics) or record reservation #1 as still open in the addendum.
