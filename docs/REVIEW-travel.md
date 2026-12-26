# Review — Wave 6a travel math (`c5de448`) vs SPEC §9

**Reviewer:** DeepSeek V4.1 Flash ("Flash", cross-checking Muse's travel math)
**Scope:** `SPEC.md` §9 (9.1–9.3), §5.1, §16; commit `c5de448`; current `src/main/java/io/github/lo3chan/doomgate/travel/*.java`; `src/test/java/io/github/lo3chan/doomgate/travel/*.java`; `geometry/GateGeometry.java` facing helpers; Minecraft 1.21.1 `Direction`/`Entity` decompiled in `build/tmp/nfsrc` (NeoForge 21.1.248).
**Overall verdict:** **APPROVE implementation; no code changes requested.** All hand-checked rotations, crossings, exit signs, and cooldown boundaries pass. The code has **no sign error**. Three SPEC errata are required (2 MAJOR, 1 MINOR), and Wave-6b still owes **12 caller-side obligations**. Note: the prompt's parenthetical "front-entry (s=+1), back-entry (s=−1)" is **reversed** relative to SPEC §9.1 and the code; SPEC/code use `s=−1` for front→through and `s=+1` for back→through.

---

## 1. Verdict table

| # | Check | Verdict | File:line | Severity | Finding |
|---|---|---|---|---|---|
| 1 | `Facing4` vectors match `GateGeometry` and MC `Direction` | OK | `Facing4.java:20-27,57-64`; `GateGeometry.java:72-112`; MC `Direction.java:33-36,189-197,341-343` | — | `normal` = `f.getNormal()`, `right` = `f.getClockWise()` (N→E→S→W→N), `up=(0,1,0)`. `mcYawDegrees` S=0,W=90,N=180,E=270 verified from `Direction.toYRot()` (`data2d`: S=0,W=1,N=2,E=3). |
| 2 | Basis `B(f,s)=[s·right, up, s·normal]` | OK | `FrameRotation.java:76-84` | — | Columns orthonormal; `det B(f,s) = (r×u)·n = −1` for all four facings (improper reflection basis). |
| 3 | Canonical `R = B_dst(−1)·B_src(+1)ᵀ` | OK | `FrameRotation.java:105-128` | — | Maps `right_src→−right_dst`, `up→up`, `normal_src→−normal_dst`; `det R = (−1)(−1)=+1`; handedness preserved (see §2.1). |
| 4 | `R_s = B_dst(−s)·B_src(s)ᵀ` identity `R_(+1)==R_(−1)` | OK | `FrameRotation.java:105-128`; `FrameRotationTest.java:186-205` | — | `B(f,s)=B(f,1)·diag(s,1,s)`; `D_(−s)D_s=diag(−1,1,−1)` for both `s=±1`, so `R_s = B_dst(1)diag(−1,1,−1)B_src(1)ᵀ = R`. |
| 5 | `det=+1` and handedness all 16 pairs | OK | `FrameRotation.java:175-180`; `FrameRotationTest.java:118-130,151-183` | — | All 16 pairs det=+1, orthonormal columns, `RᵀR=I`, `between(dst,src)=R⁻¹`. |
| 6 | Exit lateral mapping `(−u,v)` follows from `R` | OK | `CrossingMath.java:182-184`; `FrameRotation.java:20-24` | — | `R(u·r_src+v·up)=−u·r_dst+v·up`; not an independent sign choice. Verified in `lateralOffsetsPreservedMagnitudeMirroredRight`. |
| 7 | MC yaw convention | OK | `Facing4.java:20-27`; `FrameRotation.java:203-226`; MC `Direction.java:341-343`, `Entity.java:1616-1624` | — | MC yaw 0=south(+Z), 90=west(−X), 180=north(−Z), 270=east(+X); increases clockwise from above, opposite to right-handed `+Y`. `yawDegrees()` is right-handed φ; `mcYawDeltaDegrees()=−yawDegrees()` is the correct entity-yaw delta. |
| 8 | SPEC yaw shorthand `dst.toYRot()−src.toYRot()` | **ISSUE (SPEC)** | `SPEC.md:30,316,328` | **MAJOR** | Shorthand is **180° off from the correct MC entity-yaw delta for all 16 pairs** (not just same/opposite). Code's `mcYawDeltaDegrees()` is correct; Wave-6b must use it, not the shorthand. See §2.2. |
| 9 | Pitch handling | OK | `FrameRotation.java:20-24,105-128` | — | `R·up=up` and `R` preserves the Y component; MC pitch `xRot` is unchanged for both `s=±1` (no sign flip for back crossings because `R_(+1)=R_(−1)`). |
| 10 | Swept crossing test | OK | `CrossingMath.java:140-171` | — | `d0==d1` → empty; `d0·d1>0` → empty; `s=sign(d1−d0)`; `t=d0/(d0−d1)`; interpolated plane point `p`; aperture at `p`. |
| 11 | Aperture boundary `hypot<=3.25` inclusive | OK | `CrossingMath.java:53-56,169` | — | Exact `<=` with no epsilon; `3.25` accepted, `3.250001` rejected; diagonal `(2.3,2.3)` rejected, `(2.29,2.29)` accepted. |
| 12 | On-plane endpoints `d0==0` / `d1==0` | OK | `CrossingMath.java:34-39,156-165` | — | `d1==0` crosses at `t=1`; `d0==0` moving off-plane crosses at `t=0` with `s` from motion direction; `d0==d1==0` (stationary/parallel in-plane) returns empty. Documented and tested. |
| 13 | Exclusion of SPEC `|d1|<0.05` in-plane catch | OK (code) / **ISSUE (SPEC)** | `CrossingMath.java:43-51`; `SPEC.md:300` | **MAJOR (SPEC)** | SPEC clause teleports near-plane **non-crossers** and has undefined `s`/`t` for parallel `d0==d1`. Exclusion is safe for the caller **provided** Wave-6b handles spawn-on-plane policy and does not reintroduce the naive catch. See §2.3. |
| 14 | Exit position `p'=C_dst+R(p−C_src)+(−s·n_dst)·1.25` | OK | `CrossingMath.java:175-184` | — | Front `s=−1` → `exitDir=+n_dst`, `d'=+1.25`; back `s=+1` → `exitDir=−n_dst`, `d'=−1.25`. Both outward. Prompt labels reversed; code matches SPEC. |
| 15 | Velocity `v'=R·v` + nudge iff `v'·exitDir<0.5` | OK | `CrossingMath.java:177-180` | — | `(R·v)·n_dst = −v·n_src`; for a real crossing this is positive along `exitDir` for both sides. `0.5` boundary not nudged; `<0.5` adds `0.1·exitDir`. |
| 16 | Anti-suffocation | OK (out of scope) | `CrossingMath.java:61-63`; `SPEC.md:326` | — | Deliberately caller-side; pure core returns `p'` only. Wave-6b obligation #7. |
| 17 | Cooldown `[t,t+20)` semantics | OK | `TravelCooldowns.java:54-98` | — | Acquire at `t` sets expiry `t+20`; cooling while `expiry>now`; free at `t+20`; failed acquire does not extend; `c=0` never blocks; negative rejected. |
| 18 | Cooldown persistence / thread confinement | OK (out of scope) | `TravelCooldowns.java:14-22`; `SPEC.md:327` | — | In-memory only; caller must persist in `DoomgateSavedData.travelCooldowns`, prune, and confine to server thread. |
| 19 | Influence AABB prefilter | OK (out of scope) | `SPEC.md:296` | — | Pure core has no influence-AABB prefilter; Wave-6b obligation #5. |
| 20 | Tests run + coverage | OK (nit gaps) | `FrameRotationTest.java`, `SweptCrossingTest.java` | NIT | 30/30 pass (15+15). Hand-derived, not snapshots. Minor gaps listed in §2.5. |
| 21 | SPEC §9.3 "arrival is on the front side" wording | **ISSUE (SPEC)** | `SPEC.md:327` | **MINOR** | Back crossings (`s=+1`) arrive on the **back** side (`d'=−1.25`), moving outward; still no re-trigger. Caller must not assume front-side arrival. |
| 22 | Non-finite inputs | OK | `CrossingMath.java:147-149,203-208` | — | NaN/Inf vectors throw `IllegalArgumentException`; caller should guard/sanitize before ticking. |

---

## 2. Adversarial judgments

### 2.1 Basis algebra, `R_s` identity, determinant, handedness

`B(f,s) = [s·r_f, u, s·n_f]` (columns). For all four facings, `r_f × u = −n_f`, so:

```
det B(f,s) = (s·r_f × u) · (s·n_f) = s² (r_f × u)·n_f = (−n_f)·n_f = −1
```

`B` is an improper reflection basis. Since `B_src(+1)` is orthogonal, `B_src(+1)ᵀ = B_src(+1)⁻¹`, so `R = B_dst(−1)·B_src(+1)ᵀ` maps the source basis columns to the destination basis columns:

```
R·r_src = −r_dst,   R·u = u,   R·n_src = −n_dst
det R = det B_dst(−1) · det B_src(+1) = (−1)(−1) = +1
```

Handedness check: `r_src × u = −n_src`, so `R(r_src × u) = R(−n_src) = +n_dst`. Meanwhile `(R·r_src) × (R·u) = (−r_dst) × u = −(r_dst × u) = −(−n_dst) = +n_dst`. Cross-product orientation is preserved; `R` is a proper rotation.

Per-side form: write `B(f,s) = B(f,1)·D_s` with `D_s = diag(s,1,s)`. Then:

```
R_s = B_dst(−s)·B_src(s)ᵀ
    = B_dst(1)·D_(−s)·D_s·B_src(1)ᵀ
    = B_dst(1)·diag(−s², 1, −s²)·B_src(1)ᵀ
    = B_dst(1)·diag(−1, 1, −1)·B_src(1)ᵀ
    = B_dst(−1)·B_src(1)ᵀ = R
```

So `R_(+1) == R_(−1) == R` for every facing pair. The code's `between(src,dst,s)` builds `B_dst(−s)·B_src(s)ᵀ` literally and therefore matches the identity.

### 2.2 MC yaw/pitch derivation and the SPEC shorthand error

From the MC 1.21.1 decompile:

- `Direction.toYRot()` = `(data2d & 3) * 90`; constructor `data2d` values are `SOUTH=0, WEST=1, NORTH=2, EAST=3` → `S=0, W=90, N=180, E=270` (`Direction.java:33-36,341-343`). `Facing4.mcYawDegrees()` matches exactly.
- `Entity.calculateViewVector(xRot, yRot)` = `(−sin(yRot)·cos(xRot), −sin(xRot), cos(yRot)·cos(xRot))` (`Entity.java:1616-1624`). Thus yaw 0 looks `+Z` (south), yaw 90 looks `−X` (west), yaw 180 looks `−Z` (north), yaw 270 looks `+X` (east). MC yaw increases **clockwise** viewed from above, opposite to the right-handed `+Y` sense.
- `R_y(φ) = [[cosφ,0,sinφ],[0,1,0],[−sinφ,0,cosφ]]` maps south `(0,0,1)` to `(sinφ,0,cosφ)`; at `φ=+90°` that is east `(1,0,0)`. So a right-handed rotation by `φ` changes MC yaw by `−φ`. Therefore `mcYawDeltaDegrees() = normalize180(−yawDegrees())` is correct.

Raw SPEC shorthand `Δ = dst.toYRot() − src.toYRot()`:

| Pair | `yawDegrees` (right-handed) | Correct MC delta `−yawDegrees` | SPEC shorthand `dst−src` | Shorthand error |
|---|---:|---:|---:|---:|
| N→S | 0 | 0 | 0−180 = −180 ≡ 180 | 180° |
| N→E | +90 | −90 | 270−180 = +90 | 180° |
| N→N | 180 | 180 | 0−0 = 0 | 180° |
| N→W | −90 | +90 | 90−180 = −90 | 180° |

In general `mcYawDeltaDegrees() = normalize180(facingYawDeltaDegrees() − 180)`, so the shorthand is **always 180° off** for MC entity yaw. The code's `facingYawDeltaDegrees()` is documented as traceability only and is not used by `CrossingMath`; `CrossingMath` returns the `FrameRotation` and the caller must use `mcYawDeltaDegrees()`.

Pitch: `R` preserves the Y component (`R·u=u`, and `R` is a pure yaw about `+Y`), and horizontal magnitude is preserved, so the angle below horizontal `xRot` is unchanged. For back crossings `s=+1`, `R_(+1)=R_(−1)` still preserves Y; **pitch does not flip**. Wave-6b must pass `oldXRot` unchanged for both sides.

### 2.3 CrossingMath edge semantics and exclusion of `|d1|<0.05`

SPEC §9.1's second clause `(Math.abs(d1) < 0.05 && cooldownExpired)` is problematic as written:

1. It teleports an entity that is merely **near** the plane (e.g. standing still at `d=0.03` in front) once cooldown expires, even though it never crossed.
2. For parallel motion `d0==d1` (including in-plane sliding `d0==d1==0`), `s=sign(0)=0` is not a valid side and `t=d0/(d0−d1)` divides by zero. The clause gives no defined `s`/`t`.
3. It conflates "spawned on plane" with "creeping parallel to plane".

`CrossingMath` excludes it and uses the strict segment test `d0·d1<=0 && d0!=d1`. This is **safe and preferable** for the pure core:

- Actual through-motion is always caught, including `d0==0` moving off-plane (`t=0`, `s` from motion direction) and `d1==0` landing (`t=1`).
- Stationary/parallel in-plane motion (`d0==d1==0`) returns empty instead of dividing by zero or teleporting a non-crosser.
- Near-plane non-crossers (`|d1|<0.05`, same side) return empty; they cross normally on the tick they actually cross.
- An entity spawned exactly on the plane and moving off-plane **will** teleport immediately with `s` determined by its motion direction. An entity spawned exactly on-plane and stationary/parallel will **not** teleport until it moves off-plane.

Caller-side consequences are listed in §4 (obligations #3, #4). In particular, Wave-6b must **not** naively re-add the SPEC proximity clause; if it wants a spawn catch, it must gate it on "first tick / no prior side" + cooldown and define `s` from velocity/facing rather than `d1−d0` when `d0==d1`.

### 2.4 Exit formula signs and prompt label reversal

SPEC §9.1 and the code define `s = sign(d1−d0)` with `s=−1` for front→through and `s=+1` for back→through. The prompt's "front-entry (s=+1), back-entry (s=−1)" is reversed. With SPEC's `s`:

- Front crossing `s=−1`: `exitDir = −s·n_dst = +n_dst`; `d' = (p'−C_dst)·n_dst = −s·1.25 = +1.25` (dst front side), moving outward along `+n_dst`.
- Back crossing `s=+1`: `exitDir = −n_dst`; `d' = −1.25` (dst back side), moving outward along `−n_dst`.

The lateral part of `p'` is `R(p−C_src)`; since `p` is on the src plane, `p−C_src = u·r_src + v·u`, and `R` maps it to `−u·r_dst + v·u`, so the dst lateral offsets are `(−u, v)`. The `±1.25` term is purely normal, so `d' = −s·1.25` exactly.

Velocity: `v' = R·v`. For a real crossing, `(R·v)·n_dst = v·(Rᵀ·n_dst) = v·(−n_src) = −v·n_src`. Front crossing has `v·n_src < 0` → `v'·n_dst > 0` along `exitDir=+n_dst`; back crossing has `v·n_src > 0` → `v'·n_dst < 0` along `exitDir=−n_dst`. So the through-component is outward in both cases. The nudge applies iff `v'·exitDir < 0.5`, adding `0.1·exitDir`; `0.5` exactly is not nudged.

### 2.5 Test verdict (own run)

Command: `./gradlew test --tests "*travel*" --console=plain` in `/workspace/smoke/vanilla-stargate`.

- `BUILD SUCCESSFUL`; `build/test-results/test/TEST-io.github.lo3chan.doomgate.travel.FrameRotationTest.xml`: **15 tests, 0 failures, 0 errors, 0 skipped**.
- `build/test-results/test/TEST-io.github.lo3chan.doomgate.travel.SweptCrossingTest.xml`: **15 tests, 0 failures, 0 errors, 0 skipped**.
- **Total: 30/30 pass.**

Coverage vs §16:

- `FrameRotationTest`: det=+1 all 16, `R·n_A=−n_B`, `R·right_A=−right_B`, `R·up=up`, speed preserved, all 4×4 pairs, `R_(+1)==R_(−1)`, yaw/mcYawDelta/shorthand relationship. Good.
- `SweptCrossingTest`: front/back crossings, 50 blocks/tick tunneling (straight + diagonal), off-aperture rejection (including fast lateral drift), 20-tick cooldown `[t,t+20)` boundaries, exit `1.25` clears plane for multiple facings, aperture `3.25±ε`, on-plane endpoints, nudge threshold, non-finite inputs, falling component. Good.
- **Hand-derived vs snapshot:** the perpendicular velocity expectations are genuinely hand-derived, not snapshots. Verified independently: N→E `R(x,y,z)=(z,y,−x)`, so `(0,0,2)→(2,0,0)` and `(0,−0.5,2)→(2,−0.5,0)`; exit `(101.25,64,100)` and lateral `(101.25,65,98)` with dst `(u,v)=(−2,1)` all match the arithmetic in §3.
- **Minor gaps (NIT):** no exact diagonal `hypot=3.25` boundary test (only `(2.3,2.3)` / `(2.29,2.29)`); no test of `isCooling` pruning side effect on `size()` or `remainingTicks` after expiry; no test of spawn-on-plane stationary-with-velocity (pure core returns empty by design); no test of cooldown↔sweep integration or AABB/anti-suffocation (caller-side by design). None block approval.

---

## 3. Hand-check arithmetic appendix

Facing vectors: `N: n=(0,0,−1), r=(1,0,0)`; `E: n=(1,0,0), r=(0,0,1)`; `S: n=(0,0,1), r=(−1,0,0)`; `W: n=(−1,0,0), r=(0,0,−1)`.

### Case 1 — N→N (expect 180° yaw flip)

`R·r_N = −r_N = (−1,0,0)`. `R·n_N = −n_N = (0,0,1)`. Since `n_N=(0,0,−1)`, `R·(0,0,−1)=(0,0,1)` ⇒ `R·(0,0,1)=(0,0,−1)`. `R·u=u`.

```
R = diag(−1, 1, −1),  det = (−1)(1)(−1) = +1
R·(0,0,1) = (0,0,−1)          // southbound velocity flips to northbound
yawDegrees = atan2(R[0][2], R[0][0]) = atan2(0,−1) = 180°
mcYawDelta = normalize180(−180) = 180°   // yaw 0 (south) → 180 (north)
```

Front crossing `s=−1`: `exitDir=+n_dst=(0,0,−1)`; `v=(0,0,1)` → `v'=(0,0,−1)`, `v'·exitDir=1≥0.5` no nudge. Correct.

### Case 2 — N→S (expect identity)

`R·r_N = −r_S = −(−1,0,0)=(1,0,0)`. `R·n_N = −n_S = (0,0,−1)`; since `n_N=(0,0,−1)`, `R·(0,0,−1)=(0,0,−1)` ⇒ `R·(0,0,1)=(0,0,1)`. `R·u=u`.

```
R = I,  det = +1
R·(0,0,1) = (0,0,1)           // southbound stays southbound
yawDegrees = atan2(0,1) = 0°,  mcYawDelta = 0°
```

Front crossing `s=−1`: `exitDir=+n_S=(0,0,1)`; `v=(0,0,1)` → `v'=(0,0,1)`, outward. Correct.

### Case 3 — N→E

`R·r_N = −r_E = (0,0,−1)`. `R·n_N = −n_E = (−1,0,0)`; `R·(0,0,−1)=(−1,0,0)` ⇒ `R·(0,0,1)=(1,0,0)`. `R·u=u`.

```
R = [[0,0,1],[0,1,0],[−1,0,0]],  R(x,y,z) = (z, y, −x)
det = 0·(1·0−0·0) − 0·(0·0−0·(−1)) + 1·(0·0−1·(−1)) = +1
R·(0,0,1) = (1,0,0)           // southbound → eastbound
yawDegrees = atan2(1,0) = +90°,  mcYawDelta = −90°  // yaw 0 → 270 (east)
```

Front crossing `s=−1`: `exitDir=+n_E=(1,0,0)`; `v=(0,0,2)` → `v'=(2,0,0)`, `v'·exitDir=2≥0.5`. Correct.

### Case 4 — E→S

`R·r_E = −r_S = (1,0,0)`. `R·n_E = −n_S = (0,0,−1)`; `n_E=(1,0,0)` ⇒ `R·(1,0,0)=(0,0,−1)`. `R·u=u`.

```
R = [[0,0,1],[0,1,0],[−1,0,0]],  R(x,y,z) = (z, y, −x)
det = +1
R·(1,0,0) = (0,0,−1)          // eastbound → northbound
yawDegrees = +90°,  mcYawDelta = −90°  // yaw 270 (east) → 180 (north)
```

Front crossing through E gate: entity moves from front `+X` to back `−X`, `v=(−1,0,0)` westbound; `R·v=(0,0,1)` southbound; `exitDir=+n_S=(0,0,1)`; `v'·exitDir=1≥0.5`. Correct. (Back crossing `v=(1,0,0)` → `v'=(0,0,−1)`, `exitDir=−n_S=(0,0,−1)`, dot=1.) Correct.

### Case 5 — Exit position/velocity front and back (N→S, `C_src=(0,64,0)`, `C_dst=(100,64,100)`)

Front: `prev=(0,64,−2)` → `d0=+2`; `curr=(0,64,2)` → `d1=−2`. `s=sign(−4)=−1`; `t=2/(2−(−2))=0.5`; `p=(0,64,0)`; `u=0,v=0`. `R=I`; `exitDir=+n_S=(0,0,1)`.

```
p' = (100,64,100) + I·(0,0,0) + (0,0,1)·1.25 = (100,64,101.25)
d' = (p'−C_dst)·n_S = (0,0,1.25)·(0,0,1) = +1.25 = −s·1.25
v=(0,0,0.5) → v'=(0,0,0.5), dot exitDir=0.5 (not <0.5) → no nudge
v=(0,0,0.1) → dot=0.1<0.5 → v'=(0,0,0.2)
```

Back: `prev=(0,64,2)` → `d0=−2`; `curr=(0,64,−2)` → `d1=+2`. `s=sign(+4)=+1`; `t=0.5`; `p=(0,64,0)`. `exitDir=−n_S=(0,0,−1)`.

```
p' = (100,64,100) + (0,0,−1)·1.25 = (100,64,98.75)
d' = (0,0,−1.25)·(0,0,1) = −1.25 = −s·1.25
v=(0,0,−2) → v'=(0,0,−2), dot exitDir=2≥0.5 → no nudge
```

### Case 6 — Perpendicular lateral mapping N→E

`prev=(2,65,−2)` → `d0=2`; `curr=(2,65,2)` → `d1=−2`. `s=−1`; `t=0.5`; `p=(2,65,0)`; `u=2` (along `r_N=+X`), `v=1`. `R(x,y,z)=(z,y,−x)`.

```
p−C_src = (2,1,0) → R·(2,1,0) = (0,1,−2)
exitDir = +n_E = (1,0,0)
p' = (100,64,100) + (0,1,−2) + (1.25,0,0) = (101.25,65,98)
dst rel = (1.25,1,−2); r_E=(0,0,1) → u' = −2, v' = 1 = (−u, v)
```

### Case 7 — Aperture boundary

`hypot(3.25,0)=3.25 <= 3.25` accepted. `hypot(3.250001,0)>3.25` rejected. `hypot(2.3,2.3)=sqrt(10.58)=3.25269>3.25` rejected. `hypot(2.29,2.29)=sqrt(10.4882)=3.23855<3.25` accepted.

### Case 8 — On-plane endpoints

- `d0=0, d1=−2` (N gate, `prev z=0`, `curr z=2`): `s=sign(−2)=−1`, `t=0/(0−(−2))=0`, `p=prev`; front→through; `exitDir=+n_S=(0,0,1)`.
- `d0=0, d1=+2` (`prev z=0`, `curr z=−2`): `s=+1`, `t=0`, `p=prev`; back→through; `exitDir=−n_S=(0,0,−1)`.
- `d0=+2, d1=0` (`prev z=−2`, `curr z=0`): `s=−1`, `t=2/(2−0)=1`, `p=curr`.
- `d0=d1=0` (in-plane slide): returns empty (no division by zero).

### Case 9 — Cooldown `[t,t+20)`

Acquire at `t=100`, `c=20` → expiry `120`. `isCooling` true while `120>now`, i.e. `now∈[100,119]`; false at `now=120` (and prunes). `tryAcquire(119)` returns false and leaves expiry `120`; `tryAcquire(120)` returns true and sets expiry `140`. Blocked interval is exactly `[100,120)`.

---

## 4. Wave-6b caller-side obligations (12)

1. **Yaw application:** compute `newYaw = oldYaw + rotation.mcYawDeltaDegrees()` (normalize to `[0,360)`), **not** SPEC's `dst.toYRot()−src.toYRot()` shorthand (always 180° off). Pass `newYaw` and `oldXRot` to `ServerPlayer.teleportTo(level,x,y,z,newYaw,oldXRot)` / `Entity.teleportTo(level,x,y,z,Set.of(),newYaw,oldXRot)`; update `yRotO`/`yHeadRot`/`yBodyRot` as appropriate to avoid interpolation spin.
2. **Pitch application:** pass `xRot` unchanged for both `s=±1`; `R` preserves up, so no pitch sign flip on back crossings.
3. **Velocity application:** pass the entity's true `getDeltaMovement()` to the explicit-velocity `CrossingMath.sweep(src,dst,prev,curr,velocity)` overload (not `curr−prev`), then `setDeltaMovement(exitVelocity)` after teleport. Preserve falling Y; preserve `ItemEntity` age/pickupDelay and projectile `shooter` UUID.
4. **Cooldown interaction:** check `TravelCooldowns.isCooling(uuid, gameTime)` before sweeping; call `tryAcquire` only after a successful teleport (after anti-suffocation); rejected/offline crossings must not set cooldown; prune expired entries; persist the map in `DoomgateSavedData.travelCooldowns`; confine to server thread; decide root-vehicle vs passenger cooldown keying.
5. **Plane-straddle / spawn-on-plane policy:** pure core returns empty for `d0==d1` (stationary/parallel in-plane) and catches `d0==0` moving off-plane with `s` from direction. Caller must decide policy for an entity spawned exactly on the plane (leave/push/teleport) and must **not** reintroduce SPEC's naive `|d1|<0.05` catch (teleports near-plane non-crossers; undefined `s`/`t` for parallel). If a spawn catch is desired, gate it on first tick/no prior side + cooldown and define `s` from velocity/facing.
6. **Influence AABB prefilter:** implement the §9.1 influence AABB around endpoint A (aperture radius 3.5 + 1 block margin along normal) to select candidate entities; pure core has no prefilter.
7. **AABB-vs-point / vehicles:** pure core uses entity position points `prevPos`/`currPos` per SPEC §9.1 (no AABB corners in the crossing test). For vehicles, pass the **root vehicle** position and teleport the root once; vanilla carries passengers; skip passengers as independent crossers. If wide-entity ring-wall clipping matters, add a caller-side AABB clearance check (not in SPEC). Use the entity/root AABB for anti-suffocation.
8. **Anti-suffocation insertion point:** after `sweep` returns `p'` and before teleport/cooldown: test entity AABB at `p'` for solid blocks; if blocked, step further along `exitDir` up to 3 blocks; then try `+Y` one block; if still blocked, reject the crossing (no teleport, no damage, no cooldown). Use root vehicle AABB for vehicles.
9. **Destination validation:** verify destination gate BE valid and destination area loaded (force-load chunk); if unreachable reject with `"That gate is offline."` feedback, no teleport/damage. Enforce single authority per connection: disable fallback when IP bridge is active.
10. **Exit-side awareness:** front crossing `s=−1` exits dst front at `d'=+1.25`; back crossing `s=+1` exits dst back at `d'=−1.25`; both move outward and do not re-trigger. Do not assume arrival is always on the front side despite SPEC §9.3 wording.
11. **Vehicle/passenger camera:** teleport root vehicle once and apply `v'`/yaw to it; decide whether to rotate passenger yaws too (especially a player passenger's camera) and avoid double-processing passengers.
12. **Robustness/feedback:** guard/sanitize non-finite entity positions/velocity before `sweep` (pure core throws `IllegalArgumentException`); throttle repeated `"That gate is offline."`/blocked feedback so a rejected entity does not spam every tick.

---

## 5. SPEC errata (for orchestrator)

**E1 — MAJOR (`SPEC.md:300`): remove/replace the `|d1|<0.05` in-plane catch.**
The clause `|| (Math.abs(d1) < 0.05 && cooldownExpired)` teleports near-plane non-crossers and has no defined `s`/`t` for parallel `d0==d1`. Replace with the strict segment test `d0*d1 <= 0 && d0 != d1`; if a spawn-on-plane catch is required, specify it separately with explicit `s` and cooldown semantics.

**E2 — MAJOR (`SPEC.md:30,316,328`): correct the yaw shorthand.**
`facingB.toYRot() − facingA.toYRot()` is not the MC entity-yaw delta; it is always 180° off. The right-handed rotation angle is `yawDegrees = normalize180(180° − (dst.toYRot() − src.toYRot()))`, and the MC entity-yaw delta to add is `mcYawDeltaDegrees = normalize180((dst.toYRot() − src.toYRot()) − 180°) = −yawDegrees`. Wave-6b must use `FrameRotation.mcYawDeltaDegrees()`. Pitch is unchanged.

**E3 — MINOR (`SPEC.md:327`): "Arrival is on the front side" is only true for front crossings.**
Back crossings (`s=+1`) arrive on the destination **back** side at `d'=−1.25`, moving outward; they still do not re-trigger. Reword to "arrival is on the exit side (`d'=−s·1.25`) moving outward".
