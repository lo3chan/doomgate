# Review — Immersive Portals bridge (Wave 7, `d5975a4`)

Scope: cross-check Muse's Wave-7 IP bridge commit `d5975a4` against
`SPEC.md` §10 and the verified API surface in `docs/IP-API-SPIKE.md`.
Review-only (no code edits). All IP-source citations are relative to
`IP = /workspace/smoke/stargate-lab/ImmersivePortalsModForNeo/src/main/java/`
(6.0.7 source, cross-checked against the release jar in the spike).

Reviewed files: `compat/ip/{PortalBridge,PortalReconciler,IPCompat,IPFrameRotation}.java`,
`compat/IPTickShim.java`, `gametest/IPBridgeGameTests.java`, plus read-only
checks of `GateBlockEntity`, `FallbackTeleporter`, `FrameRotation`, `BridgeMode`.
The bridge files are unchanged from `d5975a4` (verified `git diff d5975a4 -- compat/ip
compat/IPTickShim.java gametest/IPBridgeGameTests.java` is empty at commit time).

## Verdict table

| # | Area | Verdict | Evidence / notes |
|---|---|---|---|
| 1 | Creation sequence vs spike §4/§9 | **OK** | `PortalBridge.java:369-416`: `ENTITY_TYPE.create` null-checked (`369-373`); `setOriginPos`/`setAxisW(-right_src)`/`setAxisH(up)`/`setWidth(6.5)`/`setHeight(6.5)` (`383-387`); `makePortalRound(30)` **before** reverse (`388`); `setIsVisible(false)` before reverse (`389`); `setTeleportable(true)` (`390`); `setTeleportChangesScale(false)` before reverse (`391`); `setCrossPortalCollisionEnabled(true)` (`392`, correct setter name — IP field is `crossPortalCollisionEnabled`, `Portal.java:174`, setter `:1469`); `setScaling(1.0)` (`393`); `portalTag` direct field (`394`, `Portal.java:153`); `setPortalTransformation(a,dstDim,dstCenter,quat,1.0)` before reverse (`396`, signature `PortalAPI.java:61-72`); `createReversePortal` (`398`, `PortalAPI.java:90-94` / `PortalManipulation.java:88-117`); **both** `addGlobalPortal` calls (`403-405`); one dst `ChunkLoader(dstDim, dstChunkPos, radius=2)` retained on `PairHandle` (`410-416`), matches SPEC §10.3 / SERVER-COMPAT §6.2. No missing call per spike sequence. Shape inverse inherited (`SpecialFlatPortalShape.getReverse` at `SpecialFlatPortalShape.java:143-145`, copied at `PortalManipulation.java:104`); visibility/flags/tag inherited via `copyAdditionalProperties` (`:270-285`). |
| 2 | Quaternion conversion / frame orientation | **ISSUE — CRITICAL** `IPFrameRotation.java:39-42` | **Transposed rotation.** `DQuaternion.matrixToQuaternion(x,y,z)` treats `x,y,z` as the matrix **columns** (despite its source comment "rows"): `m02=z.x`, `m20=x.z`, `m12=z.y`, `m21=y.z` at `DQuaternion.java:367-378`; its own callers pass basis vectors as columns (`PortalManipulation.java:402-408`, `DQuaternion.fromFacingVecs:416-421`), and `rotate` is standard active Hamilton (`DQuaternion.java:125-131`). `IPFrameRotation` feeds **rows** of `R`, so IP receives `Rᵀ = R⁻¹`. Same/opposite facings have symmetric diagonal `R` and silently pass; **all perpendicular facing pairs** (N↔E, E↔S, S↔W, W↔N, and reverses) get yaw inverted by 180°: wrong exit side, wrong velocity direction, wrong lateral mirror, and `createReversePortal` rotates B's body by the wrong quaternion (`PortalManipulation.java:106-110,119-122`) so B's `axisW` is `+right_dst` instead of `-right_dst` and B's normal is `-n_dst` (backwards). See hand-check appendix. |
| 2b | `axisW = -right_src` convention | **OK** | IP plane normal is `axisW.cross(axisH)` (`Portal.java:466-470`). With `axisW=-right_src`, `axisH=up`, `normal = (-right_src)×up = n_src` (verified N: `(-x)×y=-z`). With a **correct** `R`, `createReversePortal` gives B `axisW = R(-A.axisW) = R(right_src) = -right_dst`, `axisH=up`, normal `n_dst`. The builder's axis choice is right; the transpose bug corrupts B's body orientation. |
| 3 | `teleportable=true` born-true-at-add | **OK** (no stale client/disk copy) | Pairs are created only once both BEs are OPEN (post-kawoosh): `PortalBridge.java:329-335` (`be.isOpen()` required), so kawoosh non-traversability is by construction. `addGlobalPortal` → `GlobalPortalStorage.addPortal` appends and calls `onDataChanged()` (`GlobalPortalStorage.java:171-180`), which sets `setDirty(true)` + `shouldReSync=true` (`:159-163`). Client sync serialises via `storage.save(...)` (`:150-156,193-200,297-301`), and `Portal.saveWithoutId` writes the live `teleportable` field (`Portal.java:366`); SavedData likewise saves true. `setTeleportable(true)` before `createReversePortal` is inherited by B (`PortalManipulation.java:271`). No remove+re-add dance needed for born-at-OPEN pairs. (If a future wave creates pairs at GATEWARM with `teleportable=false`, spike §5's flip + remove/add on both sides will be required.) |
| 4a | Teardown funnel / map-remove-first / both portals | **OK** | `PortalBridge.java:447-459`: `PAIRS.remove` first, idempotent; removes **both** portals. IP has no auto-cascade: `GlobalPortalStorage.removePortal` only removes one portal + `remove(KILLED)` + `onDataChanged` (`GlobalPortalStorage.java:165-169`), so both-removal is required and done (also in creation rollback `PortalBridge.java:420-431`). Level lifetime: fresh `server.getLevel(dim)` with stored-level fallback, null-guarded (`471-495`). Exceptions from portal removal are caught per side (`489-494`). |
| 4b | Loader removal ordering / exception safety | **ISSUE — LOW** `PortalBridge.java:412-413`, `454-458` | In `createPair`, `loaderAdded = true` is set **after** `addGlobalChunkLoader`. IP adds the loader to its static list **first** (`ImmPtlChunkTracking.java:568`) and only then resolves/marks chunks; if that call throws after line 568, rollback sees `loaderAdded=false` and never removes the loader (leaked entity-ticking tickets until server stop). Also `teardown` catches `RuntimeException` inside each portal removal but `server.getLevel(dimension)` in `removePortalQuietly` (`:480`) is outside its `try`; an unexpected throw there skips the subsequent loader removal. Make loader removal unconditional (set flag before call or remove on `loader != null`; put loader removal in `finally` / remove loader first). |
| 4c | Server-stop / persistence | **OK with note** `PortalBridge.java:219-241,541-566` | No `ServerStoppingEvent` teardown hook (SPEC §10.4 lists "server stopping" in the funnel), so open-gate portals remain in `GlobalPortalStorage` SavedData across stop/crash until next start's `onServerStarted` sweep (`PortalReconciler.sweepOrphans`, `PortalBridge.java:234`). This is safe: portals are tagged `doomgate:` and swept at startup; loaders are **not** persisted (static list `ImmPtlChunkTracking.java:128`), and IP clears them on `ServerCleanupEvent` posted from `MinecraftServer.runServer() RETURN` (`MixinMinecraftServer.java:20-25`, listener `ImmPtlChunkTracking.java:46-49`), so no cross-session loader leak on normal stop. The 100-tick orphan-BE reset exists (`PortalBridge.java:541-566`) and is called every 100 ticks (`:288-297`), covering chunks that load after startup; this path is gated on IP bridge active, which is fine for IP-mode gates (unconditional core reset landed separately in `aa24d39`, outside this commit). Optional hardening: remove portals/loaders on `ServerStoppingEvent` so the IP SavedData never carries dead portals across a clean stop. |
| 5 | Reflective shim isolation | **OK** (isolation/caching) / **ISSUE — HIGH fail-safe** | `IPTickShim` references zero IP types, `@EventBusSubscriber(GAME)`, guards `ModList.isLoaded("immersive_portals_core")` + post-load config (`IPTickShim.java:108-124`), resolves `PortalBridge` once via `Class.forName` + cached static `MethodHandle`s (`:141-166`), never throws into tick (`:73-83,96-104`), one-shot failure logs. **But the failure path is a player-visible transport hole:** on `ReflectiveOperationException | LinkageError` (IP version drift / class missing) it logs at **debug** and becomes a permanent no-op (`:158-173`). Meanwhile `GateBlockEntity.chooseBridgeMode()` still selects `BridgeMode.IP` purely from `ModList + ipBridgeEnabled` (`GateBlockEntity.java:779-785`), and `FallbackTeleporter` hard-skips every non-FALLBACK record (`FallbackTeleporter.java:310-313`) and requires FALLBACK on both BEs (`:357-369`). Same hole on per-connection `createPair` failure (caught, logged WARN **every tick**, retried forever, mode stays IP: `PortalBridge.java:272-283`) and on mid-run `ipBridgeEnabled=false`: `PortalBridge.tick` tears down all pairs (`PortalBridge.java:198-205`) but BEs/records stay IP. Result: gate renders OPEN (horizon is client-side render only; aperture is air), players walk through and fall with no teleport, no message — seamless walk-through fails while server-only tests pass. |
| 6a | Reconciler API / signature / null guards | **OK** | Uses `GlobalPortalStorage.get(level).removePortals(Predicate)` (`PortalReconciler.java:105-114`, IP signature `GlobalPortalStorage.java:182-191`, void return; pre-count handles logging). Null-tag safe: `isDoomgatePortal` checks `portal != null && portalTag != null && startsWith` (`:127-129`); `parseConnectionId` null/prefix/UUID-guarded (`:152-162`); `taggedPortalCount(level, connId)` non-null `tag.equals(null)` safe (`:89-98`). |
| 6b | 100-tick reconcile perf | **OK / NIT** | Every 100t iterates `server.getAllLevels()` + each storage's global-portal list twice (`PortalReconciler.java:101-123`); global portal list is small, `GlobalPortalStorage.get` is a SavedData map hit. `resetOrphanedGateBEs` copies `data.gates()` each 100t and does `isLoaded` + BE lookup per registered gate (`PortalBridge.java:541-566`) — negligible for normal gate counts in a 162-mod server, linear in registered gates. NIT: `isStale` catches probe exceptions and returns `false` (keeps portal, `PortalReconciler.java:145-149`); a portal whose `isPortalValid()` consistently throws would never be swept. |
| 6c | Startup BE reset / late chunks | **OK** | `onServerStarted` closes loaded stale BEs then discards connections (`PortalBridge.java:224-237`); unloaded-chunk gates return 0 (`:521-524`) and are covered later by `resetOrphanedGateBEs` on the 100t tick, whose path is present in code (`:541-566`, called at `:293`) and verified by test logs (2 stale sweeps in run below). |
| 7 | Tests | **GREEN, but entity-cross test is a false-negative** | Own run quotes below: JUnit 65/65 pass; GameTestServer 31/31 pass, including 3 IP bridge tests + 1 startup-reset test. However the N→E pig test **cannot detect the quaternion transpose**: it asserts only `assertNearRel(..., frontExitOf(centerB,EAST), 4.0)` (`IPBridgeGameTests.java:163-164`). Expected point is 1.25 east of B's plane; with the bug the pig exits moving **west** (into B's back side) at low residual speed (~0.1 b/t after crossing late in the 16-tick idle), landing ~1.8 blocks west of the expected point — inside the 4.0 radius. `distToSrc > 10` only checks the 12-block gate separation. Tighten to signed side-of-plane (`dot(pos-C_B, n_B) > 0.5`), velocity direction (`dot(v, n_B) > 0`), and non-zero lateral offset mirror check; add reverse B→A. |

## Hand-check appendix — quaternion cases

IP pipeline facts read from source:

- Portal plane normal: `getNormal() = axisW.cross(axisH).normalize()` (`Portal.java:466-470`).
- Space transform: `transformPoint(pos) = destPos + rotation.rotate(pos - origin)` (`Portal.java:448-452`); velocity transform uses `transformVelocityRelativeToPortal = transformLocalVec(rotation.rotate(v))` (`Portal.java:1037-1050`, `:1180-1189`, `:457-460`); scaling is 1.
- Reverse portal: `B.origin=A.dest`, `B.axisW=-A.axisW`, `B.axisH=A.axisH`, then `rotatePortalBody(B, A.rotation)` and `B.rotation=A.rotation.conjugated()` (`PortalManipulation.java:88-122`).
- `DQuaternion.matrixToQuaternion(x,y,z)` (`DQuaternion.java:364-414`) is **column-basis**: with rows-as-inputs the matrix it encodes is transpose. Test with basis columns of `R_y(+90)`: `x=(0,0,-1), y=(0,1,0), z=(1,0,0)` → `m02=1, m20=-1`, `qy=(1-(-1))/(2√2)=+√2/2`, `q=(0,+√2/2,0,√2/2)` = `+90°` about `+Y`, which `rotate` maps `e_x→-e_z, e_z→+e_x` (matches `rotationByDegrees(+Y,90)`). Feeding **rows** `(0,0,1),(0,1,0),(-1,0,0)` instead gives `qy=-√2/2` = `-90°` about `+Y`, a 180° yaw error for perpendicular pairs.
- `FrameRotation.between(src,dst)` builds `R[row][col]` as standard active matrix (`FrameRotation.java:86-109`); `IPFrameRotation.java:39-42` passes `(R[0][0],R[0][1],R[0][2])`, `(R[1][0],...)`, `(R[2][0],...)` = rows.

### Case 1 — N → N (same facing; expected 180° about Y)

`right_N=+x`, `n_N=-z`, up=`+y`; `B_src(+1)=[+x,+y,-z]`; `B_dst(-1)=[-x,+y,+z]`.
`R = B_dst(-1)·B_src(+1)ᵀ = diag(-1,+1,-1)` (symmetric, equals its transpose).

Rows fed to `matrixToQuaternion`: `x=(-1,0,0)`, `y=(0,1,0)`, `z=(0,0,-1)`.
`tr=-1`, `m11>m22` branch: `S=4`, `qw=0, qy=1, qx=qz=0` → `q=(0,1,0,0)` = 180° about `+Y`.
`rotate(q)`: `right_N→-right_N`, `up→up`, `n_N=-z→+z=-n_N`. **Correct** — because `R=Rᵀ`, the transpose bug is invisible for same/opposite facings (and for N/S, R=identity).

### Case 2 — N → E (perpendicular; expected yaw +90° math / MC yaw −90°)

`src=N`: `right=+x`, `n=-z`; `dst=E`: `right=+z`, `n=+x`.
FrameRotation gives
`R = [[0,0,1],[0,1,0],[-1,0,0]] = R_y(+90°)`,
i.e. `R e_x=-e_z=-right_E`, `R e_y=e_y`, `R e_z=+e_x`, `R n_N=R(-e_z)=-e_x=-n_E` (matches `FrameRotationTest.perpendicularHandComputedNorthToEast`, `FrameRotation.java:166-183`).
Required quaternion: `q=(0,+√2/2,0,+√2/2)` (right-handed +90° about +Y).
`IPFrameRotation.quaternion` instead passes rows `x=(0,0,1)`, `y=(0,1,0)`, `z=(-1,0,0)`:
`m02=z.x=-1`, `m20=x.z=+1` → `qy=(-1-1)/(2√2)=-√2/2` →
`q_actual=(0,-√2/2,0,+√2/2)` = **`R_y(-90°) = Rᵀ`**.

| Vector | Desired `R` | Actual `Rᵀ` | Consequence |
|---|---|---|---|
| velocity into A front `-n_N=+e_z` | `+e_x = +n_E` (out B front, east) | `-e_x = -n_E` (into B back, west) | wrong exit side + velocity reversed |
| `n_N=-e_z` | `-n_E=-e_x` | `+e_x=+n_E` | portal transform mirrored 180° |
| `right_N=+x` | `-right_E=-e_z` | `+right_E=+z` | lateral offset not mirrored (u stays + instead of −) |
| A front lateral point `p=C_A+(u,v,d)` | exit near `C_B+(-u_right_E+...)` front | appears at B plane with `+u_right_E`, exits back | pig test still within `4.0` tolerance |

Reverse portal consequence: `B` starts `axisW=+x` (=`right_N`), then `rotatePortalBody(B, q_actual)` gives `B.axisW=Rᵀ(+x)=+right_E=(0,0,1)` (should be `-right_E`), `B.axisH=up`; `B.normal = +right_E×up = -e_x = -n_E` — B's front normal points **backwards**. `B.rotation=R` (conjugate of wrong `Rᵀ`), so reverse crossings are also wrong.

**Fix:** pass the three **columns** of `R` into `matrixToQuaternion` (or transpose `FrameRotation` first):
`col0=(entry(0,0),entry(1,0),entry(2,0))`, `col1=(entry(0,1),entry(1,1),entry(2,1))`, `col2=(entry(0,2),entry(1,2),entry(2,2))`.
With that, N→E returns `q=(0,+√2/2,0,+√2/2)`; and `createReversePortal` yields B `axisW = R(+right_N) = -right_E`, `axisH=up`, `normal=+n_E`, rotation `Rᵀ`, which is the exact inverse transform. Add hand assertions in IP bridge tests.

## Own test run (quoted)

Ran on the tree containing `d5975a4` bridge files plus the in-flight FIX-1/FIX-3 work that was present in the working
tree at run time (subsequently committed as `aa24d39` / `027288a`; `git diff d5975a4` over the bridge files is empty).

```
./gradlew test
> Task :test UP-TO-DATE
BUILD SUCCESSFUL in 6s
```
JUnit XML results re-run during the GameTest build: 65 tests, 0 failures/errors
(AddressCodec 12, RecipeIntegrity 6, GateGeometry 8, RingLayout 5, FrameRotation 15,
SableGuard 4, SweptCrossing 15).

```
timeout 720 ./gradlew runGameTestServer --console=plain
[Server thread/INFO] [minecraft/GameTestServer]: 31 tests are now running at position 13126582, -59, 5406590!
[Server thread/INFO] [minecraft/GameTestRunner]: Running test batch 'defaultBatch:0' (31 tests)...
[Server thread/DEBUG] [io.gi.lo.do.co.IPTickShim/]: Doomgate IP bridge shim resolved io.github.lo3chan.doomgate.compat.ip.PortalBridge hooks
[Server thread/INFO] [io.gi.lo.do.co.ip.PortalBridge/]: Doomgate IP startup reconciliation: closed 0 loaded stale gate(s), discarded 0 persisted connection(s), swept 0 orphan portal(s)
...
[Server thread/INFO] [minecraft/GameTestServer]: ========= 31 GAME TESTS COMPLETE IN 4.025 s ======================
[Server thread/INFO] [minecraft/GameTestServer]: All 31 required tests passed :)
BUILD SUCCESSFUL in 38s
```
`31 required tests` includes all 3 `IPBridgeGameTests` (source `@GameTest` count: 31 total including 3 IP + 1
`StartupResetGameTests`; 10 `Doomgate IP portal pair created` debug lines from IP-mode dials in the suites) and
the startup reset test logged `PortalReconciler removed 2 stale portal(s)`.
No test failures are attributable to the in-flight fixes; everything was green.

Entity-cross test verdict: it **is** real IP server transport (`BridgeMode.IP`, `FallbackTeleporter.java:311-312`
skips IP records, `PortalBridge.java:403-416` pair exists; pig moved >10 blocks to B). It is **not** a sufficient
correctness oracle — see row 7: 4.0-block tolerance masked the transposed quaternion (wrong side/direction).

Chunk-loading ERROR lines observed (the "builder noted" noise):
```
[Server thread/ERROR] [qo.im.co.ch.ImmPtlChunkTickets/]: Chunk loading failure ServerWorld minecraft:overworld Test Level [820411, 337910] {}
[Server thread/ERROR] [qo.im.co.ch.ImmPtlChunkTickets/]: Chunk loading failure ServerWorld minecraft:overworld Test Level [820415, 337914] {}
```
Source: `ImmPtlChunkTickets.java:190-211` logs every time a waiting chunk's entity-ticking future resolves to a
failure. In GameTest this happens while rapidly created/closed test pairs race ticket flush on the test level
(benign, 2 occurrences across 10 pairs). Live-server risk: it is IP's own ERROR log on an actual chunk-load failure
(e.g. destination chunk invalid/unload race while a ticket is pending), not a per-tick spam from Doomgate: once the
future fails the chunk is removed from `waitingForLoading`, and `markForLoading` does not re-queue an existing
`chunkPosToTicketInfo` entry (`ImmPtlChunkTickets.java:111-140`) until `purge` removes it. Still chatty/noisy at
ERROR level during transient load failures and worth mentioning in TESTING.md; not a leak.

## Follow-up fixes (ranked)

1. **[CRITICAL — blocking] Fix `IPFrameRotation` matrix orientation** (`IPFrameRotation.java:39-42`). Pass
   columns (or transpose `FrameRotation`) to `DQuaternion.matrixToQuaternion`. Add a focused test: for all 16
   facing pairs compute `q = IPFrameRotation.quaternion(...)` and assert `q.rotate(n_src) == -n_dst`,
   `q.rotate(right_src) == -right_dst`, `q.rotate(up) == up` (uses `q_misc_util` on the IP-present runtime; if unit
   test classpath lacks IP, put the assertion in an IP GameTest or a pure reflection helper). Strengthen
   `ip_bridge_entity_crosses_seamlessly`: assert `dot(pig - C_B, n_E) > 0.5` (front side), `dot(velocity, n_E) > 0`
   (moving out front), spawn pig with lateral offset `u=+1.0` and assert exit lateral `u'≈-1.0` (mirror), and repeat
   the reverse direction E→N.
2. **[HIGH — fail-safe] Never leave an OPEN IP-mode connection without transport.**
   - Add core API `GateBlockEntity.downgradeBridgeModeToFallback(UUID connId, String reason)` (or a
     `ConnectionManager` helper): validate `connId == connectionId`, `formed`, `OPEN/GATEWARM`; set
     `bridgeMode = FALLBACK` on both loaded BEs and `syncToClients()`; replace the `ConnectionRecord` through the
     existing `removeConnection/addConnection` public API with the same expiry and `BridgeMode.FALLBACK`. Call it
     from `PortalBridge.tickInternal` when `createPair` throws (after rollback) and from `PortalBridge.tick` when
     `!IPCompat.isBridgeActive()` tears a pair down; stop retrying per tick once downgraded (or mark connection
     FALLBACK in the record). Signal/message to players is optional ("gate offline" exists in fallback reject path).
   - Dial-time guard: expose `IPTickShim.isBridgeOperational()` (returns true after cached handle resolution
     succeeded; no IP types in signature) and have `GateBlockEntity.chooseBridgeMode()` require it in addition to
     `ModList` + config when IP is present (shim may resolve lazily on server thread). Change
     `IPTickShim.logUnavailableOnce` from `LOGGER.debug` to `LOGGER.warn` when IP is detected loaded and config
     enabled, so version drift is visible.
   - Optional belt-and-braces: in `FallbackTeleporter.tickInternal`, if a record is `IP` but
     `!IPTickShim.isBridgeOperational()` (unknown → don't), treat it as fallback-eligible. Core `IPTickShim` is
     IP-type-free, so this keeps classloader isolation.
   - GameTest: force IP-mode dial with bridge explicitly unavailable (e.g. test hook / config) and assert fallback
     transports or gate is not left OPEN-without-pair; check both BEs and the record flip to FALLBACK.
3. **[LOW] Make loader add/remove failure-proof** (`PortalBridge.java:412-413,454-458`). Set `loaderAdded=true`
   before `addGlobalChunkLoader` (or unconditionally attempt `removeLoaderQuietly` when `loader != null` in the
   catch), and remove the loader in a `finally` (or first) in `teardown` so a throw from `server.getLevel` or
   portal cleanup cannot skip by-reference removal. Optionally verify removal/rollback via `ImmPtlChunkTracking`
   probe and have reconcile drop duplicate `doomgate:<activeConn>` portals not equal to the current `PairHandle`.
4. **[LOW/NIT] Reconciler robustness**: `isStale` returns false if `isPortalValid()` throws
   (`PortalReconciler.java:145-149`); consider treating repeated probe failures as stale after N sweeps or logging
   at debug, so an invalid portal cannot survive forever. Consider `ServerStoppingEvent` teardown to keep IP
   SavedData clean across clean stops (SPIKE §6 step 2 belt-and-braces).
5. **[DOC] TESTING.md**: note the IP `Chunk loading failure` ERROR log is IP-side transient chunk-load noise, and
   repeat the manual tests with a **perpendicular** pair (N→E and E→N) once (1) lands; same-facing gates alone
   hide the rotation error.
