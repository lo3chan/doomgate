# Review — FIX-4 (`cc3d487`) Immersive Portals quaternion / fail-safe / strict tests

**Reviewer:** DeepSeek V4.1 Flash ("Flash", cross-checking Muse's FIX-4)
**Scope:** `docs/REVIEW-ipbridge.md` findings → commit `cc3d487` (`IPFrameRotation`, `PortalBridge`,
`IPTickShim`, `IpPairRegistry`, `FallbackTeleporter`, `IPBridgeGameTests`, `IpPairRegistryTest`),
cross-checked against Immersive Portals 6.0.7 source in
`/workspace/smoke/stargate-lab/ImmersivePortalsModForNeo/src/main/java` and Minecraft/NeoForge
21.1.248 decompiled in `build/tmp/nfsrc`. Review-only; no code edits.

**Overall verdict:** **APPROVE FIX-4.** The CRITICAL quaternion transpose is fixed and verified
independently end-to-end (N→E / N→S / E→N + reverse portal). Strict exit GameTests are honest and
not weakened; the IP front-only back-entry claim is source-confirmed. The pair-registry fail-safe
closes the REVIEW-ipbridge §5 walk-through hole for bridge/shim failure and mid-run disable, with
only LOW residual caveats (1 s grace at failure, no fail-safe GameTest, deferred stop-hook sweep,
static registry not cleared when the IP shim is inactive on a same-JVM world switch).

---

## 1. Verdict table

| # | Check | Verdict | Evidence / notes |
|---|---|---|---|
| 1 | `DQuaternion.matrixToQuaternion(x,y,z)` parameters are **columns** | **OK** | IP `DQuaternion.java:364-414`: `m00=x.x`, `m10=x.y`, `m20=x.z` ⇒ `x` is column 0; `m01=y.x`, `m11=y.y`, `m21=y.z` ⇒ `y` is column 1; `m02=z.x`, `m12=z.y`, `m22=z.z` ⇒ `z` is column 2. Callers pass columns: `PortalManipulation.getPortalOrientationQuaternion(axisW, axisH) = matrixToQuaternion(axisW, axisH, axisW×axisH)` (`PortalManipulation.java:402-408`; portal local→world basis `axisW*x+axisH*y+normal*z`, `Portal.java:1877`), and `DQuaternion.fromFacingVecs(axisW, axisH)` (`DQuaternion.java:416-421`). Source comment "rows" at `:361` is wrong; implementation is column-basis. |
| 2 | `DQuaternion` field/component order and `rotate()` convention | **OK** | Constructor/fields are `(x, y, z, w)` (`DQuaternion.java:27-37`), `rotationByRadians` constructs `(axis.x*s, axis.y*s, axis.z*s, cos)` (`:110-119`). `rotate(v)` = `this.hamiltonProduct((v,0)).hamiltonProduct(this.getConjugated())` (`:125-131`), standard active Hamilton rotation q·v·q⁻¹. Builder's tuple `(0,+√2/2,0,+√2/2)` is in `(x,y,z,w)` order and the GameTest checks `getX=0,getY=+s,getZ=0,getW=+s` — order matches IP. |
| 3 | `IPFrameRotation.quaternion` fixed code extracts columns correctly | **OK** | `IPFrameRotation.java:49-54`: `col0=(entry(0,0),entry(1,0),entry(2,0))`, `col1=(entry(0,1),entry(1,1),entry(2,1))`, `col2=(entry(0,2),entry(1,2),entry(2,2))`. `FrameRotation.entry(row,col)` is row-major `m[row*3+col]` (`FrameRotation.java:158-163`), verified by `apply` (`:140-147`) and `matrix()` (`:166-173`), and travel core's hand-checked `FrameRotationTest.perpendicularHandComputedNorthToEast` (`FrameRotationTest.java:231-243`). Chain is consistent. |
| 4 | Independent recomputation N→E, N→S, E→N | **OK** | See appendix. N→E: `R=R_y(+90°)`, `q=(x=0,y=+√2/2,z=0,w=+√2/2)`; N→S: `R=I`, `q=(0,0,0,1)`; E→N: `R=R_y(−90°)`, `q=(0,−√2/2,0,+√2/2)`. All satisfy `q.rotate(n_src)=−n_dst`, `q.rotate(right_src)=−right_dst`, `q.rotate(up)=up`. |
| 5 | IP end-to-end transform + reverse portal orientation | **OK** | `PortalAPI.setPortalTransformation`→`Portal.setRotation`→`setRotationTransformationD` (`fixFloatingPointErrorAccumulation` + normalization, leaves ±√2/2 unchanged; `DQuaternion.java:465-491`)→`Portal.transformPoint(pos)=destPos+rotation.rotate(pos−origin)` (`Portal.java:448-452,825-838,1179-1185`); velocity uses same `rotation.rotate` (`Portal.java:1044-1064`). N→E reverse portal B gets `axisW=−right_E`, `axisH=up`, `normal=+n_E`, `rotation=q*` (numbers in appendix). `createReversePortal` (`PortalManipulation.java:88-122`) is correct now. |
| 6 | `IpPairRegistry` concurrent set & registration paths | **OK with NIT** | `ConcurrentHashMap.newKeySet()` (`IpPairRegistry.java:38`), null-safe/idempotent (`:40-56`), zero IP imports. `PortalBridge.createPair` registers only after `PAIRS.put` (`:425-430`); `catch(RuntimeException)` unregisters before rollback (`:435-447`); `teardown` removes from `PAIRS`, unregisters immediately, and `finally` unregisters again (`:462-485`); `resetForServer` clears both `PAIRS` and registry on server identity change (`:600-608`). **NIT:** (a) `onServerStarted` on the *same* `MinecraftServer` instance (the GameTest simulated-restart path) does not hit the `server != activeServer` branch, so `PAIRS`/registry are not cleared there; core `StartupReconciler` removes all connection records and the next tick's teardown cleans both, so no live impact. (b) Registry is static and has no `ServerStoppingEvent`/shim-independent clear; on a new server in the same JVM with IP shim inactive, old UUIDs linger, but `StartupReconciler` discards persisted connections and UUID reuse is negligible. (c) In `createPair`, `PAIRS.put` precedes `register`; a throw between them (only an impossible `register` throw or a logger throw) would leave a `PAIRS` entry since the catch does not `PAIRS.remove` — theoretical NIT. |
| 7 | Fail-safe eligibility semantics | **OK** | `FallbackTeleporter.java:354-380,408-449`: FALLBACK records unchanged; live IP pair (`IpPairRegistry.isActive`) still exclusively owns transport; pair-less IP record with both BEs formed+OPEN, same connection id, mode == record mode and ≥20t (`IP_FAILSAFE_GRACE_TICKS`) becomes fallback-eligible. Re-checked per connection per tick and per direction before scanning; grace clock removed when pair active, when record becomes FALLBACK, or when connection disappears (`retainAll`, `:381-382`). Pair-present IP never double-transports. |
| 8 | Dimension mixing of `ipPairAbsentSince` clock | **OK (not a bug)** | Clock is `canonicalNow = server.overworld().getGameTime()` (`FallbackTeleporter.java:327-330`). In 1.21.1 all dimensions report the same value: overworld is created with `tickTime=true` (`MinecraftServer.java:367-369`), non-overworld levels are created with `DerivedLevelData(this.worldData, overworldData)` (`:408-417`) whose `getGameTime()` delegates to `wrapped` (overworld) and whose `setGameTime()` is a no-op (`DerivedLevelData.java:36-47,110-114`); `ServerLevel.tickTime()` increments only when `tickTime` is true (`ServerLevel.java:444-449`). Thus overworld clock is one global per-server tick counter; keying grace by connId and overworld time mixes no dimensions. **NIT:** if `server.overworld()==null` (never on a normal server), `canonicalNow=0` sticks and the grace never expires. |
| 9 | BE mode vs record mode (mid-connection mode change) | **OK with NIT** | `BridgeMode` is immutable per connection: set on both BEs and the record at dial (`GateBlockEntity.java:376-401`), persisted with both (`:671,698`), no mutation API. Eligibility now requires `BE mode == record mode` on both ends (`FallbackTeleporter.java:425-426`), and `PortalBridge.isBridgeReady` requires BE mode IP + record IP (`PortalBridge.java:337-344`). Config `ipBridgeEnabled=false` mid-run tears pairs down (registry empty) and leaves BE/record both IP, so fail-safe cover engages after 20t. Only corrupt/edited NBT could make BE/record modes disagree; then both transports are inert (fail-closed, no wrong teleport) — LOW/NIT. |
| 10 | Per-tick race between pair creation and fail-safe teleport | **OK (accepted residual)** | Both `PortalBridge.tick` and `FallbackTeleporter.tick` run on `ServerTickEvent.Post` on the server thread; there is no concurrent mutation between the eligibility check and the scan within one tick. The only overlap is across a tick boundary at the exact tick a late pair is created after fallback already processed an entity; 20t grace + `processDirection` recheck shrink it to that boundary. Documented in class javadoc. Residual caveat: on real failure the 20t grace is a ≤1 s walk-through window right after OPEN; acceptable tradeoff vs fighting same-tick pair creation, but worth a TESTING note. |
| 11 | Strict exit GameTests honesty | **OK (NIT tolerance)** | `IPBridgeGameTests.assertStrictExit` (`:484-518`): `signed>0.5` front, lateral `|u−(−1.5)|≤1.5` **plus sign-flip non-zero**, `dot(v, exitDir)>0.1` (stricter than prescription `>0`), radius `≤1.5` to expected exit point (u=−1.5, v=−0.5, signed=+1.25), vertical `|v+0.5|≤1.5`. Review prescribed `signed>0.5`, velocity `>0`, lateral mirror; final code matches/strengthens these. Entry uses u=+1.5 (prescription suggested +1.0; not a weakening). N→E and reverse E→N both tested; wrong `Rᵀ` fails side, velocity and lateral sign. **NIT:** lateral tolerance ±1.5 equals 100% of the 1.5 entry offset; the extra sign check + radius catch transpose, but ±0.75 would be crisper. "Retimed, not loosened": final thresholds are not relaxed to accommodate the interim `signed=+0.38`; own run passes `signed>0.5`. |
| 12 | Back-entry dropped claim | **OK** | IP `SpecialFlatPortalShape.canCollideWith` returns `false` unless `portal.isInFrontOfPortal(entityEyePos)` (`SpecialFlatPortalShape.java:184-194`; `Portal.isInFrontOfPortal` = `getDistanceToPlane(pos)>0`, `Portal.java:1078-1080`); `CollisionHelper.mayEntityCollideWithPortal` delegates to `portal.getPortalShape().canCollideWith` (`CollisionHelper.java:100-121`). Thus IP round portals are front-entry only; dropping the IP back-entry GameTest is source-justified. Fallback back-entry remains covered by `FallbackTravelGameTests.fallbackCrossesBackEntry` (`:140-179`, untouched by `cc3d487`). |
| 13 | Shim WARN-once | **OK** | `IPTickShim.java:174-179` logs one WARN on reflective resolution failure (previously debug), still one-shot, still zero IP types and same permanent no-op behavior; classloader isolation grep-clean. With `IpPairRegistry` empty on shim failure, fallback covers IP connections after grace. |
| 14 | Deferred: `PortalReconciler.isStale` probe | **LOW/NIT (unchanged)** | `PortalReconciler.java:145-149` still returns `false` on probe exception, so a consistently-throwing `isPortalValid()` portal survives periodic sweeps; startup sweep (`activeConnectionIds==null`) removes it unconditionally. Low probability; deferred item remains. |
| 15 | Deferred: `ServerStoppingEvent` teardown | **LOW + conditional MEDIUM note** | Still no stop hook. On normal stop with open gates, tagged portals persist in IP `GlobalPortalStorage` SavedData until next start's `onServerStarted` sweep (`PortalBridge.java:226-244`); startup sweep works when IP bridge is active (own run logged `removed 2 stale portal(s)`). Loaders are not persisted (`ImmPtlChunkTracking.additionalChunkLoaders` static list, `:128`) and IP clears them on `ServerCleanupEvent` from `MixinMinecraftServer.runServer() RETURN` (`MixinMinecraftServer.java:20-25`, listener `ImmPtlChunkTracking.java:46-49` → `cleanup` `:448-453`), so **no loader leak** across normal stop. **Conditional residual:** if the world is restarted with the IP mod present but the bridge disabled (`ipBridgeEnabled=false`) or the shim unable to resolve (version drift), `PortalBridge.onServerStarted` never runs its sweep; stale `doomgate:` portals loaded from IP SavedData remain teleportable even though core `StartupReconciler` closes/clears Doomgate gates. Requires open gate at stop/crash + inactive bridge on restart; LOW probability, but a real functional portal leak if hit. A `ServerStoppingEvent` teardown (plus a best-effort sweep whenever IP storage loads) would close it. |
| 16 | Tests — own run | **GREEN for FIX-4** | See §4. Initially hit only parallel ghost-preview compile/test failures; after FIX-5/ghost commits landed, `./gradlew test --rerun-tasks` = **84 tests, 0 failures** (includes `IpPairRegistryTest` 2/2, `FrameRotationTest` 15/15) and `runGameTestServer` = **35/35 required tests passed**, including all 6 IP tests (`ip_bridge_creates_pair_on_open`, `ip_bridge_entity_crosses_seamlessly`, `ip_bridge_teardown_removes_pair_and_loader`, `ip_frame_rotation_quaternion_hand_checks`, `ip_bridge_entity_crosses_same_facing`, `ip_bridge_entity_crosses_reverse_direction`). |

---

## 2. End-to-end quaternion appendix (numbers)

**Convention chain:** `FrameRotation.entry(row,col)` = active matrix `R[row][col]` (row-major) →
`IPFrameRotation` passes columns `(R·e_x, R·e_y, R·e_z)` to
`DQuaternion.matrixToQuaternion(x,y,z)` → `DQuaternion` stores `(x,y,z,w)` → `q.rotate(v)` =
`q·(v,0)·q*` (active Hamilton) → `Portal.setRotation(q)` stores
`q.fixFloatingPointErrorAccumulation().getNormalized()` → `Portal.transformPoint(pos)` =
`destPos + q.rotate(pos − origin)`; velocity and reverse portal use the same `q.rotate`.

Facing vectors (`Facing4.java:20-27`): `N: right=(1,0,0), n=(0,0,−1)`;
`E: right=(0,0,1), n=(1,0,0)`; `S: right=(−1,0,0), n=(0,0,1)`; up `(0,1,0)`.

### Case A — N → E (perpendicular, primary end-to-end walkthrough)

1. **FrameRotation** `R=B_dst(−1)·B_src(+1)ᵀ`:
   `B_src(+1)=[r_N,u,n_N]=[(1,0,0),(0,1,0),(0,0,−1)]`;
   `B_dst(−1)=[−r_E,u,−n_E]=[(0,0,−1),(0,1,0),(−1,0,0)]`.
   `R = [[0,0,1],[0,1,0],[−1,0,0]] = R_y(+90°)`.
   Checks: `R r_N=(0,0,−1)=−r_E`, `R n_N=(−1,0,0)=−n_E`, `R u=u`.
2. **IPFrameRotation columns** (fixed code):
   `col0=(entry(0,0),entry(1,0),entry(2,0))=(0,0,−1)`;
   `col1=(0,1,0)`; `col2=(entry(0,2),entry(1,2),entry(2,2))=(1,0,0)`.
3. **DQuaternion.matrixToQuaternion** with `x=col0, y=col1, z=col2`:
   `m00=0, m11=1, m22=0, m12=z.y=0, m21=y.z=0, m20=x.z=−1, m02=z.x=1, m01=0, m10=0`;
   `tr=1>0`, `S=2√2`; `qw=√2/2`, `qx=0`, `qy=(m02−m20)/S=(1−(−1))/2√2=+√2/2`, `qz=0`.
   **Result `DQuaternion(qx,qy,qz,qw) = (x=0, y=+√2/2, z=0, w=+√2/2)`** — matches builder's
   claimed tuple in IP's `(x,y,z,w)` order.
4. **`q.rotate` active Hamilton** (e.g. `q*(0,0,−1,0)*q* = (−1,0,0)`):
   `q.rotate(n_N)=q.rotate(0,0,−1)=(−1,0,0)=−n_E`;
   `q.rotate(r_N)=q.rotate(1,0,0)=(0,0,−1)=−r_E`;
   `q.rotate(up)=(0,1,0)=up`. Equivalent matrix is exactly `R`.
5. **Portal A creation**: origin `C_A`, `axisW=−r_N=(−1,0,0)`, `axisH=up`;
   `normal_A=axisW×axisH=(−x)×y=−z=n_N`. `setPortalTransformation(A, dstDim, C_B, q, 1.0)`
   stores `A.rotation=q` (`fixFloatingPointErrorAccumulation` snaps <1e‑7 to 0 and renormalizes;
   ±√2/2 stays ±√2/2).
   Entry point at A's plane with lateral `u=+1.5`, vertical `v=−0.5`, signed `d≈0`:
   `offset = 1.5 r_N + v·up + 0·n_N = (1.5,−0.5,0)`.
   `A.transformPoint = C_B + q.rotate(offset) = C_B + (0,−0.5,−1.5)`
   `= C_B − 1.5 r_E + v·up` ⇒ B-frame `u'=−1.5`, `v'=−0.5`, signed `0` (front plane).
   Entry velocity into A's front `+z = −n_N` maps to `q.rotate(0,0,1)=(1,0,0)=+n_E` (east,
   outward through B's front). The old row-fed `q'=(0,−√2/2,0,+√2/2)` gave `q'.rotate(+z)=(−1,0,0)`
   = `−n_E`, i.e. behind B's plane moving west — now excluded by the strict GameTest.
6. **Reverse portal B** (`createReversePortal(A)`):
   `B.origin=C_B`, `B.destDim=srcDim`, `B.destPos=C_A`;
   pre-rotation `axisW=−A.axisW=+r_N=(1,0,0)`, `axisH=up`;
   `rotatePortalBody(B, q)`: `B.axisW=q.rotate(1,0,0)=(0,0,−1)=−r_E`,
   `B.axisH=q.rotate(up)=up`;
   `B.normal=(−r_E)×up=(0,0,−1)×(0,1,0)=(1,0,0)=n_E` (front of B is east, matching the gate);
   `B.rotation=q*=(x=0,y=−√2/2,z=0,w=+√2/2)`.
   Inverse check: `q*.rotate(r_E)=q*.rotate(0,0,1)=(−1,0,0)=−r_N` (E→N mirror), and
   `q*.rotate(n_E)=q*.rotate(1,0,0)=(0,0,1)=−n_N`; reverse cross E→N maps
   entry offset `1.5 r_E` to `−1.5 r_N` (`u'=−1.5`) and entry velocity `−n_E=(−1,0,0)` to
   `+n_N=(0,0,−1)` (northbound out of A's front). GameTest
   `ip_bridge_entity_crosses_reverse_direction` asserts exactly this.

### Case B — N → S (opposite facing; identity)

`R=B_S(−1)·B_N(+1)ᵀ` maps `r_N→−r_S=+r_N`, `n_N→−n_S=−n_N`, `u→u` ⇒ `R=I`.
Columns `(1,0,0),(0,1,0),(0,0,1)` → `m00=m11=m22=1, tr=3, S=4`,
`q=(x=0,y=0,z=0,w=1)` (identity). `rotate(n_N)=n_N=(0,0,−1)=−n_S` (since `n_S=(0,0,1)`). Correct.

### Case C — E → N (perpendicular reverse direction of A)

`R=[[0,0,−1],[0,1,0],[1,0,0]]=R_y(−90°)` maps `r_E=+z→−r_N=−x`, `n_E=+x→−n_N=+z`, `u→u`.
Columns: `col0=(0,0,1)`, `col1=(0,1,0)`, `col2=(−1,0,0)`.
`m00=0,m11=1,m22=0,m12=0,m21=0,m20=x.z=1,m02=z.x=−1,m01=0,m10=0`; `tr=1>0`, `S=2√2`;
`qw=√2/2`, `qy=(−1−1)/(2√2)=−√2/2` ⇒ **`q=(x=0,y=−√2/2,z=0,w=+√2/2)`**.
`rotate(n_E)=+z=−n_N`, `rotate(r_E)=−x=−r_N`, `rotate(up)=up`. Correct.

---

## 3. Fail-safe audit details

- **Paths:** pair created → `IpPairRegistry.register(connId)` after `PAIRS.put`; pair torn down
  (connection gone, BE not OPEN, record not IP, bridge disabled mid-run, server identity reset) →
  `unregister` in `teardown` (before IP calls, and again in `finally`); creation failure →
  `unregister` in rollback catch; server identity change → `clear()` in `resetForServer`. Creation
  rollback calls `removeLoaderQuietly` on `loader != null` (flag now set before
  `addGlobalChunkLoader`, fixing §4b) and removes portals added; teardown removes loader first
  inside try/finally and puts `server.getLevel` inside the per-portal try (fixing §4b).
- **Shim failure / version drift:** `IPTickShim.ensureResolved` fails once → WARN, permanent no-op;
  `PortalBridge` hooks never run; registry empty; IP records reachable by fallback cover after 20t
  OPEN grace as long as BEs are IP/OPEN. (Caveat: stale tagged portals from a previous run are not
  swept in this case — see verdict row 15.)
- **Mid-run config disable (`ipBridgeEnabled=false`):** `PortalBridge.tick` tears down every pair
  via `teardownQuietly` (unregisters), then `FallbackTeleporter` sees pair-less IP connection and
  covers after grace. Re-enable: next `PortalBridge.tick` recreates pair and registers; fallback
  skips on the following tick and clears grace.
- **Per-tick race:** server-thread serial; only tick-boundary pair creation vs already-processed
  fallback entity can overlap, as documented. Not a same-tick data race.
- **Dimension clock:** verified shared via `DerivedLevelData` (verdict row 8); no nether/overworld
  mixing bug. `srcLevel.getGameTime()` used later for crossings/cooldowns also equals canonical
  overworld tick count.
- **Restart/stale IDs:** new server instance clears both `PAIRS` and registry in
  `resetForServer`; GameTest simulated restart calls `PortalBridge.onServerStarted` on the same
  server instance, so identity-gated clear does not fire, but `StartupReconciler` discards all
  connection records and next tick's bridge teardown cleans maps/registry. Static registry can
  outlive a same-JVM world switch when IP shim inactive; harmless in practice (UUID collision
  negligible; persisted connections discarded at core startup).

---

## 4. Own test runs (quoted / attributed)

Workspace was concurrently receiving FIX-5 (`153aeda`) and ghost-preview (`6ba92c0`) work; failures
were attributed by test name and are outside FIX-4.

1. First `./gradlew build` (15:07 UTC, in-flight untracked ghost preview):
   `src/main/java/io/github/lo3chan/doomgate/client/ghostpreview/ClientGhostPreview.java:163:
   error: cannot find symbol ... renderBuffers()` — **not FIX-4**; parallel agent fixed the file.
2. Next `./gradlew build` (15:09 UTC, before parallel ghost follow-up): `84 tests completed, 3 failed`
   — `GhostPreviewScoringTest > classifiesWrongKindWrongFacingAndSocketGaps`,
   `GhostPreviewScoringTest > infersCenterFromAnchorAndListsAllMissingCells`,
   `RecipeIntegrityTest > advancementAndLangStringsMatchTheme` (`THEME §4 ... ghost.hint.ring_preview`).
   All three are ghost-preview/theme work, **none FIX-4**. All FIX-4-related tests passed:
   `IpPairRegistryTest > clearDropsAllAndNullIsTolerated()`, `registerMakesActiveUnregisterRemoves()`,
   `FrameRotationTest` 15/15, `SweptCrossingTest` 15/15.
3. After FIX-5/ghost commits landed (15:12 UTC):
   ```
   ./gradlew test --rerun-tasks --console=plain
   BUILD SUCCESSFUL in 16s
   ```
   Test XML totals: **84 tests, 0 failures, 0 errors** (`IpPairRegistryTest` 2, `FrameRotationTest`
   15, `SweptCrossingTest` 15, `SJFrameMathTest` 12, `GhostPreviewScoringTest` 5, etc.).
   `./gradlew build` → `BUILD SUCCESSFUL` (tasks up-to-date after the clean test rerun).
4. `timeout 720 ./gradlew runGameTestServer --console=plain` (15:09–15:10 UTC):
   ```
   [minecraft/GameTestRunner]: Running test batch 'defaultBatch:0' (35 tests)...
   [io.gi.lo.do.co.ip.PortalBridge]: Doomgate IP portal pair created for connection ... (×14)
   [io.gi.lo.do.co.ip.PortalReconciler]: Doomgate IP reconciler removed 2 stale portal(s) from minecraft:overworld
   [minecraft/GameTestServer]: ========= 35 GAME TESTS COMPLETE IN 7.223 s ======================
   [minecraft/GameTestServer]: All 35 required tests passed :)
   BUILD SUCCESSFUL in 43s
   ```
   Includes all 6 `IPBridgeGameTests` (pair create, strict N→E cross, teardown, all-16 reflective
   quaternion hand-checks, same-facing cross, reverse E→N cross) and `StartupResetGameTests`.
   Observed 5 benign existing IP `ImmPtlChunkTickets` `Chunk loading failure` ERROR lines during
   rapid test pair creation/teardown (known IP-side noise from REVIEW-ipbridge; not a Doomgate leak).
   No test failure attributable to FIX-4.

---

## 5. Remaining items (ranked)

1. **[LOW, conditional MEDIUM] No `ServerStoppingEvent` teardown / shim-independent startup sweep**
   (verdict row 15): clean stop leaves tagged portals in IP SavedData; if next start has IP present
   but bridge inactive (config off or shim resolution failure), those stale portals are not swept
   and remain teleportable. Fix later with stop hook and/or a core-side sweep attempt independent
   of bridge activation.
2. **[LOW] No GameTest for fail-safe eligibility itself** (`IpPairRegistryTest` only covers set
   add/remove/clear). Add a GameTest: force IP record with no pair / fake shim failure, assert no
   fallback transport before 20t and transport after 20t; also assert live pair suppresses fallback.
3. **[LOW] 20t grace = ≤1 s walk-through window after OPEN when IP bridge is actually broken**
   (accepted/documented tradeoff to avoid same-tick oscillation). Consider shortening or immediate
   cover when shim resolution is known to have failed.
4. **[NIT] Static `IpPairRegistry` clear tied to `PortalBridge.resetForServer`** (not cleared by
   `StartupReconciler` or `ServerStoppingEvent`); same-JVM inactive-shim world switch leaves stale
   UUIDs. Harmless today; moving clear to a core lifecycle hook would be cleaner.
5. **[NIT] GameTest simulated restart on same server instance** does not clear `PAIRS`/registry in
   `onServerStarted` because `resetForServer` is identity-gated; core `StartupReconciler` +
   next-tick teardown compensate.
6. **[NIT] `assertStrictExit` lateral tolerance ±1.5** equals the full entry offset; sign check and
   radius keep it honest, but ±0.75 (or entry u=+1.0) would be tighter. No evidence final asserts
   were weakened vs REVIEW-ipbridge §test-tightening prescription.
7. **[NIT] Deferred `PortalReconciler.isStale` returns `false` on probe exception**; unchanged from
   previous review, low probability.
