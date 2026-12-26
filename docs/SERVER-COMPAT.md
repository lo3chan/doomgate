# Server compat spike: Sable / IP-Sable bridge / Distant Horizons (aeroscapes)

Date: 2026-12-26. Scope: RESEARCH ONLY (no code changes). Deployment target is the
`aeroscapes-server` snapshot (`docs/SERVER-TARGET.md`); IP source at
`stargate-lab/ImmersivePortalsModForNeo`.

## Provenance / method

- In the server clone, `mods/*.jar` are Git-LFS pointers (131-byte stub files), not
  materialized jars. Byte-identical public copies were fetched from the Modrinth CDN;
  **sha256 of each download matches the LFS `oid` in the pointer exactly**:
  - `sable-neoforge-1.21.1-2.0.7.jar` — 13,035,732 B, sha256 `ab8727c5…b7716` ✔ matches its pointer
  - `immersive_portal_sable_bridge-0.1.jar` — 180,797 B, sha256 `0b5be065…a0d` ✔ matches
  - `DistantHorizons-3.4.1-1.21.1-fabric-neoforge.jar` — 30,175,105 B, sha256 `8aa27764…86d0d3` ✔ matches
- Evidence below is: `zipfile` entry listings, `javap` signatures, CFR decompilation of
  the small bridge jar + targeted sable/DH/vanilla classes, server `config/*.toml|json`
  keys (line numbers), IP source `file:line`. Anything not provable headlessly is
  marked **UNVERIFIED**.

## Verdicts up front

| Question | Verdict |
|---|---|
| Fallback-teleport an entity standing **on** a sable ship (world-space position) | **Safe in mechanics, weird in feel.** `teleportTo` with world coords is identity through sable's wrap; but ship stick-drag applies for a tick and velocity includes ship motion. Prefer skipping (see §7). |
| Fallback-teleport an entity **stored inside** a sub-level (plot coords) | **Never triggered naturally** (position is ~20M blocks away, outside any gate AABB) — and **must be explicitly skipped** if it ever were. |
| Fallback-teleport **into** a sub-level | **Doomgate never does this by design** (destinations are gate exits in world coords). Ship parked over the exit gate: vanilla anti-suffocation can't see ship blocks — known limitation, manual-test only. |
| IP seamless crossing while standing on a moving ship | Player-on-deck crosses **as a person, alone**; the ship itself can **never** go through a portal (bridge does not and cannot move plots). Collision composition + tracking are handled by the bridge jar, not by Doomgate. |
| Distant Horizons + global portals / loader radius 2 | **No server-side conflict.** DH-IP support is client-render anchoring only. Radius-2 loader (25 chunks) is dwarfed by IP's own per-player portal loaders. Main DH risk is visual pop through the gate, manual-test only. |

---

## 1. Sable (`sable-neoforge-1.21.1-2.0.7.jar`, modid `sable`)

### What it is

- `META-INF/neoforge.mods.toml`: modid `sable`, version `2.0.7`, "Interactive moving
  block structures with physics"; requires NeoForge `[21.1.228,)`, MC `[1.21.1]`.
  Jar: 1,274 entries / 829 classes, plus nested jarjar: `sable-sable_rapier-…-2.0.7.jar`
  (7.6 MB, Rapier physics in Rust via JNI), `sable-companion-common`, `veil-neoforge-4.6.0`.
- A **sub-level** is a set of normal level chunks + block-entities + entities stored in a
  **LevelPlot** in a reserved far-away "plot grid", posed at a dynamic position/rotation
  (`Pose3d`: `logicalPose()`/`lastPose()`) in a real level, ticked by a Rapier physics
  pipeline, and networked to nearby players. `sable-common.toml:2,10,40`:
  `sub_level_splitting=true`, `sub_level_tracking_range=320.0`,
  `sub_levels_with_players_cannot_unload=true`. `sable-server.toml:4`:
  `sub_level_substeps_per_tick=2`.

### Containment model (the load-bearing part)

Plot grid geometry (`javap -constants SubLevelContainer`; CFR of
`dev.ryanhcode.sable.api.sublevel.SubLevelContainer`):
`DEFAULT_ORIGIN=10000`, `DEFAULT_LOG_PLOT_SIZE=7` (plot = 128×128 chunks),
`DEFAULT_LOG_SIZE_LENGTH=7`. `getPlot(chunkX,chunkZ)` computes
`plotX=(chunkX>>7)-originX`, so plots live at chunk coords ≳1.28M (block ≈20.5M) —
no sane gate overlaps them. Entities aboard a ship have `entity.position()` **in plot
coordinates**; their world-space appearance is `pose.transformPosition(plotPos)`.

Public-ish API (`javap dev.ryanhcode.sable.Sable` → `public static final
ActiveSableCompanion HELPER`, implements companion `SableCompanion`):

```
ActiveSableCompanion:
  SubLevel getContaining(Level, Position|Vec3i|ChunkPos|double,double|Entity|BlockEntity)
  SubLevel getContainingClient(...)                      // client mirror
  SubLevel getTrackingSubLevel(Entity)
  SubLevel getLastTrackingSubLevelID-based lookup        // getLastTrackingSubLevel(Entity)
  SubLevel getVehicleSubLevel(Entity)                    // = getContaining(vehicle)
  SubLevel getTrackingOrVehicleSubLevel(Entity)
  Vec3     projectOutOfSubLevel(Level, Vec3|Position)    // plot pos -> world pos
  boolean  isInPlotGrid(Level, int chunkX, int chunkZ)
  Iterable<SubLevel> getAllIntersecting(Level, BoundingBox3dc)
```

Semantics (CFR `ActiveSableCompanion`, lines cited from decompile):

- `getContaining(level, pos)` = plot lookup by chunk:
  `container.getPlot(floor(x)>>4, floor(z)>>4)?.getSubLevel()` — i.e. *"is this
  position physically stored in a plot?"*, not *"is it near a ship?"*.
  `getContaining(entity)` = same via `entity.chunkPosition()`.
- `projectOutOfSubLevel`: if `getContaining(level,pos)==null` → **identity**
  (`dest.set(pos)`); else `pose.transformPosition(pos)`.
- `getTrackingSubLevel(entity)` = per-entity stored field
  `((EntityMovementExtension)entity).sable$getTrackingSubLevel()`
  (`mixinterface/entity/entity_sublevel_collision/EntityMovementExtension`, javap'd).
  Set in `mixin/entity/entity_sublevel_collision/EntityMixin.sable$collideRedirect`
  when the entity collides **on top of** a sub-level (`verticalCollisionBelow`), and
  recomputed every tick in `sable$tickInject` (Entity.tick TAIL):
  containing≠null → tracking=null; else vehicle≠null → tracking =
  vehicleContaining ?? vehicleTracking. The stick mixin
  (`entities_stick_sublevels/EntityMixin.sable$updateSubLevelPosition`, tick RETURN)
  clears tracking on the server when the entity has no plot-lerp target — so tracking
  is **per-tick derived, not a persistent flag a teleport must manually clear**, and
  Doomgate must not call `sable$setTrackingSubLevel` (internal mixinterface).
- Tick side-effect to know: `sable$tickInject` **kills** entities whose type is in
  sable's `DESTROY_WHEN_LEAVING_PLOT` tag when they are plot-contained but their AABB
  no longer intersects the plot bounds (inflated 1.0). An atomic teleport out of the
  plot makes `getContaining==null` before the next check → no kill; a *partial*
  move (e.g. velocity-only nudges) could trip it. **UNVERIFIED** which entity types
  are in that tag (tag JSON not inspected).

### What breaks on `teleportTo` / portal crossing

Sable has exactly one teleport hook. CFR
`dev/ryanhcode/sable/mixin/entity/teleport_players/ServerPlayerMixin` (registered in
`sable.mixins.json` as `entity.teleport_players.ServerPlayerMixin`):

```java
@Mixin(ServerPlayer.class)
@WrapMethod(method={"teleportTo(DDD)V"})
void sable$teleportTo(double x,y,z, Operation original) {
    Vector3d globalPos = Sable.HELPER.projectOutOfSubLevel(serverLevel(), new Vector3d(x,y,z));
    original.call(globalPos.x, globalPos.y, globalPos.z);
}
@WrapMethod(method={"teleportTo(LServerLevel;DDDLjava/util/Set;FF)Z"}) // same projection
```

Sable's contract: **`ServerPlayer.teleportTo` arguments are plot coordinates** and are
projected out before vanilla runs. World-coord arguments → identity (plot lookup
misses). Vanilla 1.21.1 signatures (javap on neoforge-21.1.248 merged jar +
CFR of `ServerPlayer`): the SPEC §9.3 player overload
`teleportTo(ServerLevel,double,double,double,float,float)` is **not** wrapped by sable
(same-dim: `connection.teleport(...)` only + `stopRiding()`; cross-dim:
`changeDimension(...)`). The `(ServerLevel,…,Set,…,FF)` overload is wrapped; the
5-arg one is not. Generic `Entity.teleportTo(ServerLevel,…,Set,…)` (mobs/items/
vehicles) has **no sable wrap at all** (`teleportTo` string occurs in only 2 sable
classes: the mixin above and a Create contraption mixin).

Sable also overwrites vanilla nether-portal math for plot entities
(`mixin/portal/EntityMixin.getRelativePortalPosition` uses
`getContaining(level, rectangle.minCorner)` + `transformPositionInverse`;
`NetherPortalBlockMixin` projects the entity pos before `WorldBorder.clampToBounds`) —
proof sable assumes "entity position may be plot coords" everywhere vanilla teleports.

Stick-drag: `entities_stick_sublevels/player/ServerPlayerMixin` (@Inject tick HEAD)
drags a tracking player by `pose ∘ lastPose⁻¹` each tick. If such a player is
teleported away mid-tick by Doomgate's travel tick, at most one HEAD-drag can apply
before tracking recomputes/clears (entities_stick `EntityMixin` tick RETURN clears
server tracking when `plotPosition==null`). **UNVERIFIED** exact tick ordering
(Doomgate travel tick vs player tick) — manual test.

### (a) Fallback teleport into/out of a sub-level — verdict

- **Out of plot → world:** naturally impossible to trigger (plot positions never
  satisfy a world-space gate influence AABB, SPEC §9.1). If forced, world-coord
  `teleportTo` extracts the entity atomically; tracking self-clears next tick.
  Verdict: **safe but must be guarded against** — see §7 requirement 6b-1.
- **Standing on a ship (world pos, tracking≠null) → through gate:** mechanics safe
  (identity projection; §9.3 5-arg overload unwrapped by sable). Feel issues are the
  stick-drag tick + transformed ship velocity in `v'`. Verdict: **safe to allow,
  safer to skip** — §7 requirement 6b-1 covers both cases with one check.
- **Into a ship/plot:** Doomgate destinations are world gate exits only. If a ship is
  parked over the exit, SPEC §9.3's anti-suffocation AABB test
  (`level.getBlockState`) does **not** see pose-projected ship blocks — the entity can
  arrive intersecting the hull and be pushed out (or suffocate) by sable collision
  next tick. **UNVERIFIED**; accept as documented limitation (exotic vehicles already
  cut, SPEC §17 #7), manual-test scenario W10-4.

### (c) What Doomgate must AVOID (sable)

1. Teleporting a root vehicle that is plot-contained (`getContaining(vehicle)!=null`)
   or whose passenger chain is — vanilla would carry plot-positioned passengers to
   world coords while their plot chunks/ship stay behind, desyncing sable's
   plot-lerp (`sable$getPlotPosition/setPlotPosition/plotLerpTo`, client packets).
2. Passing plot coords to `teleportTo` *relying* on sable's projection (only the
   `Set`/DDD overloads project; the SPEC 5-arg does not). Always pass world coords.
3. Assuming SPEC §9.3 anti-suffocation sees ship hulls at the exit (it can't).
4. Treating "tracking!=null" as persistent state to clear, or calling any
   `sable$…` mixinterface method from core code (classloader isolation, SPEC §10).
5. Force-loading destination chunks by plot coords / assuming IP/global loaders
   treat plot chunks as normal chunks (see bridge amplification, §2).

---

## 2. `immersive_portal_sable_bridge-0.1.jar` (modid `immersive_portal_sable_bridge`)

`META-INF/neoforge.mods.toml`: modid `immersive_portal_sable_bridge` v`0.1`, authors
"Bunting_chj, Rebby"; requires `sable [1.2.2,)`, `imm_ptl [6.0.7,)`, neoforge
`[21.1.228,)`, side BOTH. 37 jar entries → **15 classes** + empty `Config` spec.
`immersive_portal_sable_bridge.mixins.json`: `"required": true`,
`defaultRequire=1`, plugin registers a **MixinSquared** adjuster
(`ImmersivePortalsSableBridgeMixinAdjuster`) so several mixins *wrap other mods'
mixins* (`@TargetHandler`). 9 server + 3 client mixins. CFR summary:

| Bridge mixin (target) | What it actually does |
|---|---|
| `immersive_portals.McHelperMixin` → IP `McHelper.traverseEntities`, `.adjustVehicle` | Reimplements traverse with SectionPos bounds; **skips IP vehicle adjustment when the vehicle `SableCompanion.INSTANCE.isInPlotGrid(vehicle)`** |
| `immersive_portals.MixinChunkLoader` → IP `ChunkLoader.foreachChunkPos/getChunkNum` | After the normal (2r+1)² chunks, also emits **every loaded plot chunk of every sub-level intersecting the loader's full-height bounds** (`getAllIntersecting`), at Chebyshev dist from loader center to ship pose; chunk count grows identically |
| `immersive_portals.MixinChunkTickets` → IP `ImmPtlChunkTickets.flushThrottling` | Suppresses throttling flush for plot-grid chunks (`!isInPlotGrid(level, chunkPos)`) |
| `immersive_portals.MixinEntitySync` → IP `EntitySync` | Chunk for plot entities = `Sable.HELPER.projectOutOfSubLevel(entity.position())` chunk |
| `immersive_portals.MixinTrackedEntity` (2000, wraps IP's) | Tracked-entity chunk = world-projected chunk via containing sub-level pose |
| `immersive_portals.MixinSquaredEntity` (900, `Entity.move`→`collide`) | **Collision composition**: call original (sable's) collide first, *then* `PortalCollisionHandler.handleCollision` on the result — fixes "both mods redirect the same call, one silently loses" |
| `immersive_portals.MixinSquaredEntity_2` (2000, wraps IP `MixinEntity.onSetPos`) | Disables IP's setPos path when old **or** new pos `isInPlotGrid` |
| `sable.MixinServerPlayerRiding` (2000, wraps sable `ServerPlayerMixin.sable$adjustTeleportPacket`) | Sets IP packet dimension (`ip_setPlayerDimension`) before sable sends its adjusted teleport packet |
| `sable.SublevelTrackingSystemMixin` (900) → sable `SubLevelTrackingSystem` | `shouldLoad`: also true when `ImmPtlChunkTracking.isPlayerWatchingChunk(...)` (player viewing ship **through a portal** counts); `collectPlayers`: all server players, not just same-level; `getPlayerByUUID` fallback to global player list |
| client: `MixinImmPtlViewArea`, `LevelRendererAccessor`, `MixinVanillaSubLevelBlockEntityRenderer` | Plot-chunk dirty marking into IP view area; BE render buffer-source redirect |

What it does **not** do (no mixin exists for any of these): move a sub-level's pose
through a portal, transform plot chunks across dimensions, or ferry a ship's
block-entities through. Upstream Modrinth page (retrieved 2026-12-26) says exactly
this: *"NOTE: THIS MOD WILL BE DEPRICATED WITH THE RELEASE OF IPSABLE & IS UNSUITABLE
FOR SABLE 2.0"*; known bugs: *"Sable physics objects can have visual artifacts behind
portals; worlds can rarely be stuck on the saving screen when exiting with 2 portals
and a sable physics object on the same chunk; **Sable physics objects cannot go
through portals**."* A community fork (`make-it-compatible-sable`, ported to Sable 2.0)
repeats the inherited limit: vehicles can be *seen* through portals, can't *drive
through* them.

**2.0.7 reality check (static):** the bridge's sable targets still exist in 2.0.7 —
`Sable.HELPER: ActiveSableCompanion` with `getContaining/isInPlotGrid/projectOutOfSubLevel`
(javap above), `SubLevelTrackingSystem.shouldLoad(Player,Vector3dc)` and
`collectPlayers(Vector3d,Collection)` are private-but-present (javap `-p`), and
sable's `ServerPlayerMixin.sable$adjustTeleportPacket(...)` exists (private, javap
`-p`). With `required:true`/`defaultRequire:1`, a missing target would crash startup —
so the stack presumably boots. But signature drift (e.g. `collectPlayers` body) is
**UNVERIFIED** at runtime; treat bridge-on-2.0.7 as *present but not guaranteed*, and
**Doomgate must not depend on the bridge being installed or effective** (it is not
declared anywhere in Doomgate; if the operator later swaps it for IPSable/the 2.0
fork, Doomgate IP portals must keep working — they will: the bridge only patches
IP↔sable interaction, Doomgate only creates IP global portals).

### (b) IP seamless crossing while standing on a moving ship — verdict

- Ship hull: **never crosses** (plots/poses are not entities; IP teleports entities —
  `ServerTeleportationManager.java:739-755` same-dim `moveTo`, cross-dim
  `changeEntityDimension`; players `:385-400` `setPos`/`changePlayerDimension` +
  `adjustVehicle`, which the bridge *skips* for plot vehicles).
- Player standing on deck (world position, tracking≠null): crossing the gate plane in
  world space **will** trip IP like any walker; IP moves the player alone to the far
  side; the bridge's tracking mixin keeps the ship networked/visible to that player
  through the portal, and collision composition prevents the deck/portal collision
  fight. One-tick stick-drag residue possible (**UNVERIFIED**).
- Player *inside* the ship's enclosed hull (plot position): portal plane checks use
  plot coords → never trips. Ship sails "through" the gate's world projection
  carrying its interior passengers with it — visually the ship passes through the
  invisible portal plane with **no interaction**. This matches the bridge's known
  limit and SPEC §17 #7 (exotic vehicles cut). **UNVERIFIED** runtime feel
  (render artifacts behind portals are an upstream known bug).

---

## 3. Distant Horizons 3.4.1 (modid `distanthorizons`)

### From IP source side

`grep -ri "distant"` / `"\bsable\b"` / `"sub[_-]?level"` over
`ImmersivePortalsModForNeo/src` → **0 matches** for all three. IP knows nothing about
DH or sable; all accommodation is done by the other mods. (IP server config on this
server, `config/immersive_portals.json:35,43,47`: `indirectLoadingRadiusCap=8`,
`serverSideNormalChunkLoading=true`, `enableImmPtlChunkLoading=true`;
`disabledWarnings` includes `create` :52-57.)

### From the DH jar (hash-matched, §Provenance)

DH ships an explicit IP accessor. Jar scan: `imm_ptl` occurs in exactly 5 classes
(`AbstractDhMixinPlugin`, `AbstractImmersivePortalsAccessor`,
`IImmersivePortalsAccessor`, fabric+neoforge `MixinImmersivePortalsRenderStates`);
`teleportTo` → 0 hits; IP `ChunkLoader` → 0 hits; `GlobalPortal` → 0 hits.

- `IImmersivePortalsAccessor`: `MOD_ID_ARRAY={"imm_ptl_core","immersive_portals",
  "immersive_portals_core"}`, `INJECTION_CLASS="qouteall.imm_ptl.core.render.context_management.RenderStates"`;
  methods `isRenderingPortal()`, `getActualPlayerBlockPos/ChunkPos`, `getActualClientLevelWrapper()`, `getActualCameraPos()`.
- NeoForge accessor (`AbstractImmersivePortalsAccessorCommon_neoforge`, CFR): static
  volatile `actualBlockPos/actualChunkPos/actualLevel/actualCameraPos` + warning if
  the mixin hasn't run in 5,000 ms (*"Distant Horizons: Immersive Portals Mixin Fail…
  rendering may fail or look corrupted"*).
- Client pseudo-mixin `MixinImmersivePortalsRenderStates` (@Pseudo, neoforge mixins
  json `client` list) @Inject HEAD of IP `RenderStates.updatePreRenderInfo`
  (exists: `RenderStates.java:86-99`, saves original player pos/dim before portal
  rendering) → `saveVolatileOriginals()` snapshots the **real** (pre-portal-render)
  player/camera/level. I.e. DH anchors LOD generation/quality to the actual player
  while IP renders through portals. Applied only if the IP class is present
  (`AbstractDhMixinPlugin.shouldApplyDhMixinInnerLogic`, CFR). **Client-side render
  only; no server teleport/chunk-loader hooks.**

### From server config (`config/DistantHorizons.toml`)

- Server: `realTimeUpdateDistanceRadiusInChunks=256` (:6),
  `maxSyncOnLoadRequestDistance=4096` (:15), `synchronizeOnLoad=true` (:18),
  `maxGenerationRequestDistance=4096` (:27), `sendLevelKeys=true` (:31),
  `generationRequestRateLimit=20` (:40), `enableRealTimeUpdates=true` (:47).
- World gen (common): `chunkGeneratorMode="FEATURES"` (:281) — per the config's own
  comment (:275-280) only `INTERNAL_SERVER` asks the server to generate/load/save
  vanilla chunks; FEATURES generates LOD data internally. `generatorPlan=
  "SURFACE_THEN_CHUNKS"` (:313), `limitIfServerUnhealthy=true` (:256),
  `pauseIfMovingQuickly=true` (:318). **So DH distant-gen does not force-load server
  chunks around gates.**
- Threads: `numberOfThreads=6` (:120), `threadPriority=5` (:134) — config comment
  (:132-133) explicitly warns about DH-vs-C2ME thread starvation; this server runs
  C2ME. Operator tuning issue, not Doomgate-caused; gate loaders add no DH threads.
- Client render: `lodOnlyMode=false` (:356), `ignoredDimensionCsv=""` (:714, DH active
  in every dimension incl. skyworld), `lodChunkRenderDistanceRadius=256` (:840),
  `useCameraPositionForQualityDropOff=true` (:796) — note DH's own comment (:790-795):
  *"Disabling helps multi-camera mods render correctly (ie Immersive Portals…)"*.
  With it **true** (current server value), LOD quality drop-off follows the main
  camera; through-portal LODs may pop/lag in detail. Visual only.

### Chunk-loader radius 2 — risk assessment

- SPEC §10.3 adds **one** dst `ChunkLoader(radius=2)` = 25 chunks
  (`ChunkLoader.java:40-42` count `(2r+1)²`; `foreachChunkPos` :48-59), refreshed by
  IP every 13 ticks as region tickets (SPIKE §7 / `ImmPtlChunkTickets`), removed
  **by reference** (`PortalAPI.java:137-142`).
- IP *already* loads far more for any player looking at a global portal:
  `ChunkVisibility.getGeneralDirectPortalLoader` for global portals (:102-121) uses
  radius `min(indirectLoadingRadiusCap*2=16, …)` around the player's transformed
  position, and `getNearbyPortals` includes global portals within 256 chunks
  (:80-85, called with 256 at :197). Doomgate's loader only adds value when **no
  player is near either gate** (remote-dialed gate keeps ticking; dest BE/redstone
  alive) — exactly the SPIKE §7 rationale. **No double-loading problem with DH**:
  DH LODs are data, not ticked chunks; the loader's 25 entity-ticking chunks are
  noise next to IP's own tickets. The real risks are (i) **leaked loader** (never
  removed → gate area force-ticks forever; with the sable bridge, plus every plot
  chunk of any ship intersecting that area — §2), and (ii) many simultaneous
  connections. Both are teardown-discipline issues (SPEC §10.4 funnel), not DH.
- Mitigation baked in: keep radius **2** (never raise to "be safe"), keep
  `ipBridgeEnabled` config-disable (SPEC §13), retain the exact `ChunkLoader`
  instance on the connection record and remove by reference. Optional operator
  suggestion (not Doomgate config): `useCameraPositionForQualityDropOff=false`
  client-side if portal LOD pop is objectionable — test first; do **not** switch DH
  to `INTERNAL_SERVER` gen mode on this server.

---

## 4. Other server mods touching teleport / dimensions / entities

Scan: all 162 filenames in `aeroscapes-server/mods/`; `doomgate`/`stargate` → **none
present** (no SJ, no prior Doomgate). Relevant hits:

| Mod (jar) | Touchpoints | Conflict with Doomgate? |
|---|---|---|
| `waystones-neoforge-1.21.1-21.1.48.jar` + `waystone_towers-1.21.1- NEOFORGE-1.0.9.jar` | Own warp system; `config/waystones-common.toml`: `enableCooldowns=true` (:57), XP costs (interdimensional 27 XP, :59), `warpPlateCooldownTime=20` (:18), `transportPets=DISABLED` (:62), `transportLeashed=ENABLED` (:65), `entityDenyList=["minecraft:wither"]` (:67) | **None structural.** Separate SavedData/cooldowns/XP; Doomgate hooks no waystone events and waystones hooks no portal events. Coincidence: both use a 20-tick-scale cooldown — independent implementations, no shared state. Edge case only: waystone warp *into* a gate aperture (manual test W10-9). Jar contents **UNVERIFIED** (LFS pointer; config is the evidence). |
| `sable_interaction_fix-1.0.0.jar` (11 KB) | Name implies a sable interaction tweak; not on Modrinth (search: 0 hits) | **UNVERIFIED contents** (custom/local jar, LFS pointer only). Doomgate calls no sable interaction APIs, so expected risk **low**; inspect the jar on the host before release if access allows. |
| `aeronauticscompat-1.1.3.jar`, `create-aeronautics-bundled-1.21.1-1.3.3.jar`, `clockwork-neoforge-1.21.1-1.1.6.jar`, `create-1.21.1-6.0.10.jar`, `sable-*` vehicles | Create Aeronautics ships **on** sable sub-levels | Covered by §1/§2: exotic-vehicle crossings are cut (SPEC §17 #7). No separate Doomgate handling. |
| `Chunky-NeoForge-1.4.23.jar` | Pre-generation only | None at runtime. |
| Aether / BetterEnd / Amplified Nether / skyworld dims | Extra dimensions | SERVER-TARGET already requires dimension-agnostic addressing (dim string in codec); IP global portals already serve this server. No Doomgate change. |
| Sodium 0.8.13 + Iris 8.14 (client) | Already in SERVER-TARGET:20 | IP notes cross-portal entity rendering auto-disables with Iris (IP `en_us.json:198`); sable declares sodium `<0.8.14-beta.3` incompatible (`sable` mods.toml) — **pre-existing server tension, not Doomgate-caused, UNVERIFIED** version-ID ordering. Doomgate action: none (plain translucent quad horizon, per SERVER-TARGET). |

**Name/API collision check (Doomgate side):** modid `doomgate`
(`src/main/resources/META-INF/neoforge.mods.toml:6`, optional deps only on
`immersive_portals_core`/`sgjourney`); SavedData name `"doomgate"`
(`network/DoomgateSavedData.java:86`, `computeIfAbsent(..., DATA_NAME)` :176) on the
overworld storage — no other mod on this server can own that name without owning the
modid; IP's own global-portal SavedData is a different name (`"global_portal"`,
SPIKE §10.2 item 6). Travel cooldowns are Doomgate-runtime state
(`travel/TravelCooldowns`, SPEC §8) — waystones' cooldowns are its own; sable/IP
cooldowns (IP portal cooldown, sable punch cooldown `sable-common.toml:34`) are
likewise disjoint. **Confirmed: no modid / SavedData / cooldown namespace collision.**

---

## 5. Per-mod risk table

| Mod | Risk to Doomgate | Severity | Where mitigated |
|---|---|---|---|
| Sable 2.0.7 | Plot-coordinate entities misdetected/misteleported by fallback; stick-drag tick residue; exit-gate hull blindness; `DESTROY_WHEN_LEAVING_PLOT` types | **Medium** (wrong-space teleport would be bad; guards are cheap) | §7 6b-1/6b-3; W10-3/4 |
| IP×Sable bridge 0.1 | Deprecated/"unsuitable for Sable 2.0" upstream; loader amplification to ship plots; rare stuck-saving-screen bug (2 portals + ship same chunk); visual artifacts | **Medium** (server-stack risk, not Doomgate code) | §7 7-2; W10-5/6. Doomgate must work with or without it |
| Distant Horizons 3.4.1 | Through-portal LOD pop (camera-quality-drop-off=true); mixin-fail warning if IP RenderStates target drifts; thread contention with C2ME (pre-existing) | **Low** (visual only) | §7 7-3; W10-7/8 |
| Waystones (+towers) | Warp-into-aperture edge case; leashed-mob transport near gates | **Low** | W10-9 |
| `sable_interaction_fix` (custom) | Unknown mixin targets could touch entity interaction near gates | **Low, UNVERIFIED** | Inspect jar pre-release if possible |
| Sodium/Iris (client) | Horizon/shaderpack assumptions; cross-portal entity render quality | **Low** (already accepted in SERVER-TARGET) | Plain quad horizon |

---

## 6. Builder requirements to bake into Wave 6b / Wave 7

### Wave 6b — `travel/FallbackTeleporter.java` (SPEC §9)

1. **Sable containment guard (the one must-have).** Before teleporting the root
   entity, skip the crossing (no teleport, no damage, debug-log) when the root is
   sable-associated: `getContaining(level, root) != null` **OR**
   `getTrackingSubLevel(root) != null` **OR** (root is a vehicle)
   `getContaining(level, rootVehicle) != null`. Evidence: §1 — positions in plot
   space make SPEC §9.1 math meaningless, and tracking entities get stick-dragged.
   Implementation constraint: **no hard sable dependency in core** — use a tiny
   guarded reflective helper (resolve `dev.ryanhcode.sable.Sable.HELPER` +
   `getContaining(Level,Entity)` / `getTrackingSubLevel(Entity)` reflectively from a
   `compat`-style isolated class; no-op + catch-all when sable absent). Do *not*
   hardcode plot-grid coordinates (origin/log sizes are sable internals), and do not
   call any `sable$…` mixinterface method. (Alternative considered: compileOnly sable
   + `ModList.isLoaded("sable")` shim like §10's IP isolation — cleaner types, but
   adds a build dependency for one guard; reflection keeps 6b dependency-free.
   Builder's call, either satisfies this requirement if isolated.)
2. **Pass world coordinates only** to `teleportTo` (SPEC §9.3 exit `p'` is world
   space). Keep the SPEC §9.3 player overload
   `ServerPlayer.teleportTo(ServerLevel,x,y,z,yRot,xRot)` — it is *not* sable-wrapped
   (§1), so no double-projection surprise; and for generic entities keep
   `Entity.teleportTo(ServerLevel,…,Set,…)`. Never rely on sable's projection.
3. **Root-vehicle rule + plot check ordering:** resolve root vehicle first
   (SPEC §9.3), apply guard 6b-1 to the root *and* its vehicle chain; if the player
   is a passenger, teleporting the player overload directly would `stopRiding`
   (vanilla) and split the pair — teleport the root only.
4. **Destination validation stays vanilla:** SPEC §9.1 force-load/validate at world
   exit coords only. Do not use IP chunk loaders in fallback mode, and do not load
   chunks by any projected/plot position. (SPEC §17 cut #6 already deprioritizes
   forced loading beyond validation.)
5. **Velocity:** `v' = R·v` per SPEC §9.3 unchanged; note in code comment that for a
   (guard-skipped) ship-standing entity this never runs — guard 6b-1 makes the
   ship-velocity question moot in fallback mode.

### Wave 7 — `compat/ip/*` (SPEC §10)

1. **No sable handling in IP mode.** Fallback tick is already disabled
   (`gate.ipBridgeActive`, SPEC §9/§10.4); IP's own teleport
   (`ServerTeleportationManager` setPos/moveTo/changeDimension) + the bridge's
   collision/tracking mixins own ship interaction. Doomgate adds nothing sable-aware
   here — in particular, do not teleport root vehicles out from under IP.
2. **Chunk loader discipline:** exactly the SPEC §10.3 single dst
   `ChunkLoader(radius=2)` (if the builder follows SPIKE §7's ×2 sketch, both stay
   radius 2); retain the exact instance(s) on the connection record; remove **by
   reference** in the single `teardown(connUUID)` funnel (`PortalAPI.java:140-142`).
   Expect the sable bridge to amplify `foreachChunkPos` to intersecting ships'
   plot chunks (§2) — a ship parked at the destination will force-tick its plots for
   the connection's life; that's inherent to the stack, not a leak, but a *leaked*
   loader makes it permanent. Orphan sweep (SPEC §10.4, tag `doomgate:`) must also
   not resurrect loaders.
3. **DH posture:** no DH code, no DH config writes. Keep `ipBridgeEnabled=true`
   default + config-disableable (SPEC §13). If QA sees DH's "Immersive Portals Mixin
   Fail" chat warning, that's DH's RenderStates pseudo-mixin not running (IP version
   drift) — log it in the test report, don't chase it in Doomgate.
4. **Bridge independence:** Wave 7 must not require
   `immersive_portal_sable_bridge` (no modid check, no behavior change when absent).
   Test matrix includes bridge-present (live server) config only as a manual scenario.

## 7. Manual-test scenarios to add to the Wave-10 checklist

On the live aeroscapes stack (Sable 2.0.7 + bridge 0.1 + DH 3.4.1 + IP 6.0.7),
in addition to SERVER-TARGET's existing items (airship near gate, DH LOD active,
skyworld pair, 4-player crossing):

- **W10-3 Ship-deck crossing, fallback mode** (`ipBridgeEnabled=false`): stand/walk
  on a *parked* ship deck through the aperture → expect **no teleport** (guard 6b-1),
  no rubber-band, no velocity spike; step off the ship, walk through → normal
  fallback crossing. Repeat standing on a *moving* ship sailing through the gate line.
- **W10-4 Ship over exit gate, fallback mode:** park ship hull/deck over the far-side
  exit; cross → record outcome (push-out vs suffocation vs clean arrival). Any
  suffocation = documented limitation, decide accept-or-mitigate before release.
- **W10-5 Ship-deck crossing, IP mode:** same as W10-3 with bridge on → player crosses
  alone, ship stays; check no stuck-to-deck drag after arrival, ship still visible/
  networked through the portal, no saving-screen hang on disconnect/server stop with
  ship in the gate chunk (upstream bridge bug).
- **W10-6 Ship parked at destination gate, IP mode:** open connection with a large
  ship intersecting the destination loader area → watch tick time/chunk counts;
  close gate → plot chunks should unload again (loader removed by reference).
- **W10-7 DH looking through gate:** with DH LODs loaded at both ends, look through
  the open gate cross-dimension; check LOD pop/blank horizon duration, DH mixin-fail
  warning absence, and behavior with `useCameraPositionForQualityDropOff` toggled.
- **W10-8 DH + fallback teleport:** fallback-cross to a far dimension; check DH
  horizon re-sync (no permanent void), no chunk-loading stall.
- **W10-9 Waystone warp into aperture:** warp-stone/plate teleport arriving inside a
  gate's influence AABB (both modes) → no duping/loss, cooldowns independent.
- **W10-10 Interior-of-ship sail-through:** enclosed ship sails through the gate's
  world projection → expect no interaction, no crash, no stranded passengers on
  disassembly at the far side.

## 8. UNVERIFIED list (needs runtime/manual evidence)

1. Bridge 0.1 mixin effectiveness on Sable **2.0.7** (upstream: "unsuitable for
   Sable 2.0"); targets exist statically, runtime behavior unproven.
2. Tick-order residue: sable stick-drag (`ServerPlayerMixin` tick HEAD) vs Doomgate
   travel tick vs IP teleport tick — one-tick rubber-band possible.
3. Ship hull occupying a fallback exit: push-out vs suffocation outcome.
4. Which entity types are in sable's `DESTROY_WHEN_LEAVING_PLOT` tag (tag JSON not
   inspected); a `teleportTo` out of plot is atomic, so expected non-issue.
5. `sable_interaction_fix-1.0.0.jar` contents (custom, not public; LFS pointer only).
6. Waystones jar internals (config-file evidence used instead).
7. Sodium 0.8.13 (client, per SERVER-TARGET) vs sable's `≥0.8.14-beta.3`
   incompatibility bound — pre-existing server tension, version ordering unverified.
8. DH through-portal LOD quality with `useCameraPositionForQualityDropOff=true`
   (visual; §3 config comment suggests false is better for IP — test, don't guess).
9. Whether IP's `collectPlayers` wrap in the bridge still matches sable 2.0.7's
   `SubLevelTrackingSystem.collectPlayers(Vector3d, Collection<UUID>)` body.
