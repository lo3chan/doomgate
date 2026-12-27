# USEFIX-REVIEW3 — final verification of USEFIX foreign-hit guard

Reviewer: Hy (hy4.1-flash), 2026-12-27. **REVIEW ONLY — no code/artifact edits.**
Scope: `aeroscapes_sable_usefix` `d05b201` (on `8aba19a` / `5f80781`), pack
`aeroscapes-server` `9aed278` (on `fa1f051`), vanilla docs `51ea128` (on `2bf55af`),
against `USEFIX-REVIEW.md` reservation #1 and `USEFIX-REVIEW2.md` §1.

## Verdict

**Reservation #1 CLOSED for the defect REVIEW2 §1 proved** (dead `ci.isCancelled()`
guard removed; working fail-open guard for foreign `Type.BLOCK` hits added),
**with one named residual** — IP's HEAD-cancelled picks and its `Type.MISS`
portal-point `mc.hitResult` are still not skipped; this is a documented targeting
limitation, not a crash or join blocker. All artifact / evidence / doc-scope claims
recompute. **No ship-blockers.**

## 1. Guard logic — precise read

`GameRendererPickFixMixin.java:37-75` (bytecode offsets 0..98):

- **EntityHitResult → untouched** (`:51-54`, bytecode `29..37`: `instanceof
  EntityHitResult; ifeq 38; return`).
- **BlockHitResult → plot arbitration first** (`:55-60`, bytecode `38..73`):
  `BlockPos pos = blockHit.getBlockPos(); if (Sable.HELPER.getContaining(level, pos)
  != null) return;`. Sable 2.0.7 jar `javap -c` on
  `dev.ryanhcode.sable.ActiveSableCompanion`:
  `getContaining(Level, Vec3i)` → `(getX()>>4, getZ()>>4)` →
  `getContaining(Level, int, int)` → `SubLevelContainerHolder.sable$getPlotContainer()
  .getPlot(cx, cz)` → `.getSubLevel()`, returning `null` when the level is not a
  holder, container is null, or plot is null. So non-null = containing plot for
  `pos` (chunk-granular), null = main-level pos; plot hits (Sable-arbitrated)
  return untouched. ✓
- **Foreign-hit check** (`:61-74`, bytecode `74..98`):
  `if (blockHit.getType() == HitResult.Type.BLOCK && level.getBlockState(pos).isAir())
  return;` — `Type.BLOCK` + non-plot + main-level air → untouched. Not air →
  falls through to nearer-check. IP's `BlockManipulationClient.createMissedHitResult`
  is `BlockHitResult.miss(...)` (`Type.MISS`), so MISS hits keep the existing
  "any in-range plot hit beats a miss" path (`:89-91`), as the comment states. ✓
- **Genuine main hits / MISS → nearer-check** (`:81-124`, bytecode `99..447`):
  `bestDistSqr` from `distanceSquaredWithSubLevels(level, orig.getLocation(), eye)`
  (or `rangeSqr` for `null`/MISS), plot hit substituted only on
  `distSqr < bestDistSqr && distSqr <= rangeSqr`, single `mc.hitResult = best`
  write at bytecode `419-422`. ✓
- **Dead guard removed:** source grep `isCancelled|cancel` finds only the
  explanatory comment (`:39-42`); `javap -c` on the built class has **0**
  `isCancelled` references. Comment explains Mixin's per-injector `CallbackInfo`
  allocation and why IP's HEAD `cancel()` cannot reach this RETURN callback. ✓

### False-positive / false-negative analysis

- **Genuine main BLOCK hit misclassified foreign (false positive):** effectively
  impossible in normal play — the clip that produced `Type.BLOCK` read a non-air
  `BlockState` from the same main level in the same `pick(F)V` call, with no packet
  processing between clip and RETURN hook. If a race/desync ever triggers it, the
  outcome is `return` → usefix no-op → original (pre-fix) behavior for that target,
  **never a crash or a wrong substituted hit**: the safe fail-open direction. ✓
- **Foreign IP BLOCK hit misclassified genuine (false negative / residual):** if a
  remote-dimension `Type.BLOCK` hit's `pos` coincides with a non-air main-level
  block (same-dimension or overlapping-coordinate portal), `getContaining == null`
  and `isAir() == false`, so the guard passes and
  `distanceSquaredWithSubLevels` projects a foreign-space location against main
  poses; a nearer plot hit can then substitute over the IP hit. Narrow but real.
  Additionally, IP's actual `mc.hitResult` write at `pick(F)V` RETURN is
  `BlockHitResult.miss` (`Type.MISS` per `BlockManipulationClient` bytecode), which
  the guard intentionally lets through — so IP's portal-point targeting can still
  be overridden by a nearer plot hit, and IP's HEAD `WorldRenderInfo.isRendering()`
  cancel remains unobservable from this RETURN callback. `Type.BLOCK + air + containing`
  is sufficient for foreign BLOCK hits with no main counterpart, **not** for full
  IP-cancel observability; that would require `WorldRenderInfo.isRendering()` or a
  HEAD `cancellable=true` injector passing a flag to RETURN (REVIEW2 §1's suggested
  fix). No crash/join impact; manual portal + ship test remains the outstanding
  behavioral check.

## 2. Catch / ranges / scope unchanged from hardening

- `d05b201` diff scope: **1 file, 29 insertions / 10 deletions** —
  `GameRendererPickFixMixin.java` only; `META-INF/neoforge.mods.toml` untouched
  this round (jar-embedded toml still `sable [2.0.7,2.1.0)` AFTER BOTH,
  `minecraft [1.21.1]`, `neoforge [21.1.228,)`, `[[mixins]]` present). ✓
- `catch (Throwable t)` + `debugClip` gating + comment update preserved from
  `8aba19a`; bytecode exception table now has 6 contiguous sub-ranges covering
  `0..447 -> 450` (vs `8..426 -> 429` in `8aba19a`, because the new early returns
  split javac's ranges; the entire hook body incl. guard returns is now inside the
  try). Still one handler, no `finally`, one `mc.hitResult` write, fail-open on
  throw (`orig` or last validated `best`). ✓

## 3. Artifacts — exact recompute

- Built jar and pack jar both SHA-256
  `71c8efc332b0913e3b7efdc5a254717b1b3ff93964e5047fe86dc3ab626ff809`,
  **8984 B** (exact match to addendum). ✓
- `aeroscapes-server` `9aed278` stat: `mods/aeroscapes_sable_usefix-1.0.0.jar`
  only (2 insertions / 2 deletions); `git lfs ls-files` =
  `71c8efc332 * mods/aeroscapes_sable_usefix-1.0.0.jar`; LFS pointer oid/size =
  same SHA / 8984. ✓
- `gh api repos/lo3chan/aeroscapes-server/commits/main` and `git ls-remote`
  HEAD both `9aed278bc47e0b16368512f9734581c4b8f3744d` (= descendant of `fa1f051`). ✓

## 4. Evidence — independent rerun

- **Boot** `/tmp/opencode/aero-boot/boot-usefix-foreign.log`:
  `Done (20.116s)!`; `/ERROR\]` count **7 = 7** vs `boot-sable207.log`;
  normalized ERROR diff (timestamps, ms, `Worker-Main-N`, ANSI stripped) **rc=0
  identical**; `Sable Use Fix loaded` present; 0 `GameRendererPickFixMixin` /
  `InvalidInjection` on dedicated server. ✓
- **Client** `client-usefix-foreign.log` + fresh `game/logs/debug.log`:
  `debug.log:20004` `Mixing client.GameRendererPickFixMixin ... into
  net.minecraft.client.renderer.GameRenderer`; `Vanilla bootstrap took 11998
  milliseconds`; `grep -ciE "InvalidInjection|Mixin apply for mod|MixinApplyError|MixinTransformerError"`
  = **0** in both logs. Tail is the known benign post-apply Xvfb abort
  (`terminate called after throwing an instance of 'std::system_error'` /
  `what():  No error information` / `Aborted (core dumped)`), matching
  `USEFIX-REVIEW.md` §4 / CLIENTFIX precedent; exit 134, **0 InvalidInjection**. ✓
- **Checker** rerun `check_mod_compat.py --root /workspace/smoke/stargate-lab/aeroscapes-server`
  (exit 0): SERVER `160 | 414 | 305 | 0 | 0 | 0`, CLIENT `169 | 438 | 317 | 0 | 0 | 0`,
  `CLIENT_OLD_SABLE_2_0_7` historical 1 unchanged. ✓

## 5. Docs addendum `51ea128`

- Scope: **`docs/USEFIX-BUILD.md` only** (+66 lines); no other file touched. ✓
- Honestly states the dead-guard reason and the foreign-hit rule including that
  `MISS` hits (IP portal-point `BlockHitResult.miss`) keep the existing miss path,
  plus the earlier `aero_cam_sync` `PickScope` tilt limitation (`:325-328`).
- **Doc nit (non-blocking):** the residual IP-coincidence false-negative and the
  still-unobservable HEAD cancel are not spelled out as named limitations; the
  earlier section `:307-313` still describes the removed "IP cancel respect" guard
  as active (corrected by the new addendum, but not struck from the old section).

## Recommendation

Ship with the batch (`9aed278` is the correct head; no crash/join regression).
Reservation #1's dead-guard defect is closed; keep the named IP `Type.MISS` /
HEAD-cancel residual and `aero_cam_sync` tilt as follow-up items for manual
in-game portal+ship verification before wider rollout.
