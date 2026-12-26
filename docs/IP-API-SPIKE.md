# IP API Spike — Immersive Portals 6.0.7 (NeoForge 1.21.1) verified surface

Research-only spike for the later soft-dependency IP bridge builder. No code was
written against this API in this wave; every signature below was read in the
real 6.0.7 source (or the 6.0.7 release jar) and is cited `file:line`.

## Sources and shorthand

- **IP source root** `IP = /workspace/smoke/stargate-lab/ImmersivePortalsModForNeo/src/main/java/`
  - `PortalAPI.java` = `IP/qouteall/imm_ptl/core/api/PortalAPI.java`
  - `Portal.java` = `IP/qouteall/imm_ptl/core/portal/Portal.java`
  - `PortalManipulation.java` = `IP/qouteall/imm_ptl/core/portal/PortalManipulation.java`
  - `GlobalPortalStorage.java` = `IP/qouteall/imm_ptl/core/portal/global_portals/GlobalPortalStorage.java`
  - `GlobalPortalStorageClient.java` = same package
  - `ChunkLoader.java`, `ChunkVisibility.java`, `ImmPtlChunkTracking.java`,
    `ImmPtlChunkTickets.java`, `DimensionalChunkPos.java` = `IP/qouteall/imm_ptl/core/chunk_loading/`
  - `IPModEntry.java` = `IP/qouteall/imm_ptl/core/platform_specific/IPModEntry.java`
  - `IPModMain.java` = `IP/qouteall/imm_ptl/core/IPModMain.java`
  - `PortalRenderer.java` = `IP/qouteall/imm_ptl/core/render/renderer/PortalRenderer.java`
  - `ImmPtlNetworking.java` = `IP/qouteall/imm_ptl/core/network/ImmPtlNetworking.java`
  - `Helper.java` = `IP/qouteall/q_misc_util/Helper.java`,
    `DQuaternion.java` = `IP/qouteall/q_misc_util/my_util/DQuaternion.java`
- **Release jar cross-check**: `stargate-lab/releases/immersive_portals-6.0.7.jar`
  was unzipped during this spike: its `META-INF/neoforge.mods.toml` declares
  version `6.0.7` (×3 mod entries, see §8), `PortalAPI.class` is present, and
  **no `IPRegistry` class exists anywhere in the jar**. Source tree ⇒ jar agree.
- **IT** = Instant Teleport decompile,
  `/workspace/smoke/stargate-lab/refs/InstantTeleport/decompiled/com/stargateportal/IPPortalBridge.java`
  (SRG-obfuscated member names in the decompile: `m_20615_` = `create`,
  `m_6034_` = `setPos`, `m_9236_` = `level`, `m_213877_` = `isRemoved`).
- **Factcheck** = `docs/REVIEW-hy41-factcheck.md` row 5 (the "fields are
  protected" claim) — verdict in §2.
- Anything not directly read in source is marked **UNVERIFIED**.

## Verdict summary (read this first)

| Question | Answer |
|---|---|
| Fields vs setters (factcheck row 5) | **CONFIRMED, with precise exceptions.** `width/height/thickness/axisW/axisH/destination/teleportable/rotation/scaling/teleportChangesScale/crossPortalCollisionEnabled/visible` are all `protected` in 6.0.7 (`Portal.java:110-181`). There is **no field** `hasCrossPortalCollision` (field is `crossPortalCollisionEnabled:174`, NBT key `"hasCrossPortalCollision"`). Public *fields* that remain directly assignable: `dimensionTo:117`, `specificPlayerId:131`, `portalTag:153`, `isGlobalPortal:159` (do not set manually, see §1). `portalTag` has **no setter** — direct field write is the only path. |
| `createReversePortal` | **Real bidirectional primitive, but inert until registered.** It builds a fully-configured portal in the destination level (flipped `axisW`, conjugated rotation, inverted scale, copied visible/tag/teleportable/…) and returns it **unspawned and unregistered** (`PortalManipulation.java:88-117`). You must still `PortalAPI.addGlobalPortal(dstLevel, reverse)`. Forgetting it silently reproduces IT's one-way flaw. |
| Chunk loading path | `new ChunkLoader(new DimensionalChunkPos(dim, chunkPos), radius)` + `PortalAPI.addGlobalChunkLoader(server, loader)` (`PortalAPI.java:133-142`). Removal is **by object reference (`==`)**, not equality (`ImmPtlChunkTracking.java:588-592`) — the builder must retain the exact instances. |
| IT's `IPRegistry.PORTAL.get().create(level)` | **Does not exist on NeoForge 6.0.7** (no such class in source or jar). NeoForge equivalent: `Portal.ENTITY_TYPE.create(level)` (§1). |
| Client global-portal sync TODO | **Stale comment, sync is wired** (§8, with the exact quote). Remaining risk is visual/manual testing, not missing plumbing. |

---

## 1. Creating a portal entity on a `ServerLevel` (NeoForge)

**Registry object.** There is no `IPRegistry` holder class in the NeoForge
port (grep over the whole source tree: zero hits; jar zip listing: absent).
The entity type is a plain static on the entity class:

```java
public static final EntityType<Portal> ENTITY_TYPE = createPortalEntityType(Portal::new);
```
`Portal.java:82` (builder at `:91-105`: `MobCategory.MISC`, fire-immune,
tracking range 96, dimensions 1×1×0.85).

It is registered on NeoForge via a `RegisterEvent` listener, not a Fabric
registry call: `IPModEntry.java:25-26` →
`IPModMain.registerEntityTypesForge` (`IPModMain.java:173-175`) →
`registerEntityTypes` (`IPModMain.java:177-182`) under the id
**`immersive_portals:portal`** (namespace `immersive_portals`, not the modid).

**Factory call.** Canonical internal usage everywhere in the NeoForge source
(e.g. `PortalCommand.java:1242,1554,1793,1881,1943,2028,2648`):

```java
Portal portal = Portal.ENTITY_TYPE.create(serverLevel); // EntityType#create(Level), may be null — null-check it
```

IT's equivalent was `(Portal) IPRegistry.PORTAL.get().create(level)` — IT
`IPPortalBridge.java:90` (their `:91-94` null-check and log line are worth
keeping, translated). The direct constructor also exists if needed:
`Portal(EntityType<?> entityType, Level world)` (`Portal.java:205-209`), and
`PortalManipulation.placePortal` uses `new Portal(Portal.ENTITY_TYPE, world)`
(`PortalManipulation.java:389`) — but `ENTITY_TYPE.create(...)` is the
pattern IP itself uses for global portals.

**Spawn/add method — two disjoint paths, do not mix them:**

- *Normal (non-global) portal entity:* `level.addFreshEntity(entity)` —
  `PortalAPI.spawnServerEntity` (`PortalAPI.java:82-88`) is `@Deprecated`
  with the javadoc "Using `entity.level().addFreshEntity(entity)` is enough";
  `McHelper.spawnServerEntity` is just `addFreshEntity` + failure log
  (`McHelper.java:839-847`).
- *Global portal (what Doomgate wants):* **no `addFreshEntity` at all.**
  ```java
  public static void addGlobalPortal(ServerLevel world, Portal portal) // PortalAPI.java:106-111
  public static void removeGlobalPortal(ServerLevel world, Portal portal) // PortalAPI.java:113-118
  ```
  Both first call `McHelper.validateOnServerThread()` — call only on the
  server thread. Internally `GlobalPortalStorage.get(world).addPortal(portal)`
  (`PortalAPI.java:110`), and `addPortal` (`GlobalPortalStorage.java:171-180`)
  validates `!data.contains(portal)` and `portal.isPortalValid()`, then sets
  `portal.isGlobalPortal = true`, `portal.myUnsetRemoved()`, appends to
  `data`, and calls `onDataChanged()`. The class javadoc is explicit about
  the semantics: "Global portals are also entities but not added into world"
  (`Portal.java:75-77`), and "global portals are in GlobalPortalStorage and
  always loaded" (`Portal.java:155-158`).

**Ordering constraint that will bite:** `addPortal` validates
`isPortalValid()` (`Portal.java:967-998`) — requires non-null `dimensionTo`,
non-zero `width`/`height`, non-null `axisW`/`axisH` with `lengthSqr() > 0.9`,
non-null destination, origin above `minY-100`, and (server side) an existing
destination level inside its world border. `axisW/axisH` are `null` straight
out of `create()`. So: **fully configure first (origin, axes, size,
destination dim+pos, rotation, scale), then `addGlobalPortal`.** IT happens
to do exactly this order (`IPPortalBridge.java:96-108`).

## 2. Origin, orientation, size, scale — fields vs setters; the three `PortalAPI` setters

### 2.1 Per-property surface (6.0.7, verified)

| Property | Field (access) | Setter | Getter |
|---|---|---|---|
| Origin (center) | inherited `Entity.position` — no own field | `setOriginPos(Vec3)` `:584-587` (delegates to `setPos(Vec3)`; mixin updates cache) | `getOriginPos()` `:568-570` (= `position()`) |
| `axisW` | `protected Vec3 axisW` `:114` | `setAxisW(Vec3)` `:1414-1417` (assigns as-is, **no normalize**, `updateCache()`) | `getAxisW()` `:1410-1412` |
| `axisH` | `protected Vec3 axisH` `:115` | `setAxisH(Vec3)` `:1423-1426` (same caveat) | `getAxisH()` `:1419-1421` |
| `width` | `protected double width` `:110` | `setWidth(double)` `:786-789` | `getWidth()` `:1394-1396` |
| `height` | `protected double height` `:111` | `setHeight(double)` `:791-794` | `getHeight()` `:1398-1400` |
| `thickness` | `protected double thickness` `:112` | `setThickness(double)` `:796-799` | `getThickness()` `:1402-1404` |
| Orientation (bulk) | — | `setOrientation(Vec3,Vec3)` `:780-784` (**normalizes** both, `updateCache()`); `setOrientationAndSize(Vec3,Vec3,double,double)` `:769-778`; `setPortalSize(double,double,double)` `:801-806` | `getOrientationRotation()` `:808-810` (quaternion from axes) |
| Orientation via quaternion | — | `setOrientationRotation(DQuaternion)` `:812-818` (fix-up on server) | `PortalAPI.getPortalOrientationQuaternion(Portal)` `PortalAPI.java:74-76` / `setPortalOrientationQuaternion(Portal,DQuaternion)` `:78-80` → `PortalManipulation.java:402-414` |
| Dest dimension | **`public** ResourceKey<Level> dimensionTo` `:117` | `setDestinationDimension(ResourceKey<Level>)` `:593-595` and alias `setDestDim(ResourceKey<Level>)` `:1428-1430` | `getDestDim()` `:651-653` |
| Dest position | `protected Vec3 destination` `:119` | `setDestination(Vec3)` `:600-603` | `getDestPos()` `:576-578`, alias `getDestination()` `:1435-1437` |
| Rotation (dest transform, **not** orientation) | `protected @Nullable DQuaternion rotation` `:134` | `setRotation(@Nullable DQuaternion)` `:825-827` → `setRotationTransformationD` `:833-841` (null clears; non-null gets `fixFloatingPointErrorAccumulation()`); alias `setRotationTransformation(@Nullable DQuaternion)` `:829-831` | `getRotation()` `:744-746`, `getRotationD()` `:752-754` (non-null) |
| Other-side orientation | — | `setOtherSideOrientation(DQuaternion)` `:843-847` (= `setRotation(computeDeltaTransformation(getOrientationRotation(), other))`) | — |
| `scaling` | `protected double scaling = 1.0` `:136` | `setScaling(double)` `:1446-1449` (`updateCache()`); `setScaleTransformation(double)` `:849-851` (plain assign, no cache — this is the one `PortalAPI.setPortalTransformation` uses) | `getScaling()` `:1442-1444`, alias `getScale()` `:656-658` |
| `portalTag` | **`public @Nullable String portalTag` `:153`** | **none exists** (grep: no `setPortalTag`/`getPortalTag` in `portal/`) — assign the field directly, as IT does (`IPPortalBridge.java:106`) | field read |
| Shape | `protected @Nullable PortalShape portalShape` `:123` | `setPortalShape(PortalShape)` `:420-428` (planar ⇒ `thickness=0`); `setPortalShapeToDefault()` `:430-432` | `getPortalShape()` `:412-418` (defaults to `RectangularPortalShape.INSTANCE`) |
| `specificPlayerId` | `public @Nullable UUID` `:131` | none (field) | field |
| `isGlobalPortal` | `public boolean = false` `:159` | none — set by `addPortal` (`GlobalPortalStorage.java:176`) | `getIsGlobal()` `:661-663` |

Direct field writes like IT's `portal.axisW = …; portal.width = …`
(`IPPortalBridge.java:97-106`) will not compile against 6.0.7 — use the
setters. This confirms factcheck row 5 exactly, including that its setter
line references still match (`setAxisW :1414`, `setWidth/Height :786-791`,
`setIsVisible :674`, `setTeleportable :765`, `setScaling :1446`,
`setTeleportChangesScale :1609`, `setCrossPortalCollisionEnabled :1469`).

### 2.2 What each `PortalAPI` helper actually does internally

```java
// PortalAPI.java:61-72 — DESTINATION ONLY
public static void setPortalTransformation(Portal portal, ResourceKey<Level> destinationDimension,
        Vec3 destinationPosition, @Nullable DQuaternion rotation, double scale) {
    portal.setDestinationDimension(destinationDimension);
    portal.setDestination(destinationPosition);
    portal.setRotation(rotation);
    portal.setScaleTransformation(scale);
}
```
Sets dest dim/pos/rotation/scale. Touches **nothing** else: no origin, axes,
size, shape, tag, visibility, teleportable.

```java
// PortalAPI.java:32-44 — ORIGIN + ORIENTATION + SIZE ONLY
public static void setPortalPositionOrientationAndSize(Portal portal, Vec3 position,
        DQuaternion orientation, double width, double height) {
    portal.setOriginPos(position);
    portal.setOrientationAndSize(McHelper.getAxisWFromOrientation(orientation),
                                 McHelper.getAxisHFromOrientation(orientation), width, height);
}
```
Orientation quaternion ⇒ `axisW/axisH` via `McHelper.getAxisW/HFromOrientation`.

```java
// PortalAPI.java:46-59 — ORIGIN + AXES + SIZE FROM A FACE BOX ONLY
public static void setPortalOrthodoxShape(Portal portal, Direction facing, AABB portalArea) {
    Tuple<Direction, Direction> directions = Helper.getPerpendicularDirections(facing);
    Vec3 areaSize = Helper.getBoxSize(portalArea);
    AABB boxSurface = Helper.getBoxSurface(portalArea, facing);   // collapses box onto the `facing` face
    Vec3 center = boxSurface.getCenter();
    portal.setPos(center.x, center.y, center.z);
    portal.setAxisW(Vec3.atLowerCornerOf(directions.getA().getNormal()));
    portal.setAxisH(Vec3.atLowerCornerOf(directions.getB().getNormal()));
    portal.setWidth(Helper.getCoordinate(areaSize, directions.getA().getAxis()));
    portal.setHeight(Helper.getCoordinate(areaSize, directions.getB().getAxis()));
}
```
`Helper.getPerpendicularDirections` (`Helper.java:372-381`) returns the two
axes perpendicular to `facing`, **always as the POSITIVE directions**, and
**swaps their order when `facing` is negative** (`Helper.java:374-375`).
Sets no destination/rotation/scale/shape/tag/visibility. (The identical
bulk setter also exists on `PortalManipulation` as
`setPortalTransformation(Portal,ResourceKey,Vec3,@Nullable DQuaternion,double)`
at `PortalManipulation.java:40-52`, using `setDestDim`+`setScaling`+explicit
`updateCache()` — same result, one more cache refresh; prefer the
`PortalAPI` one IT used.)

### 2.3 Which fits an axis-aligned ring (facing N/S/E/W, square-ish plane) best?

**Recommendation: explicit setters for the signed frame + `setPortalTransformation`
for the destination** — i.e. translate IT's geometry (`IPPortalBridge.java:96-100`:
`axisW = -srcRight`, `axisH = srcUp`, `width = height = diameter`) into
`setOriginPos / setAxisW / setAxisH / setWidth / setHeight`, then
`PortalAPI.setPortalTransformation(...)`. Rationale, all verified above:

- You control the *signs* of `axisW/axisH` (your gate knows its right/up
  vectors). `setPortalOrthodoxShape` cannot express signed axes at all —
  both axes come out positive-cardinal (`Helper.java:377-380`).
- For negative facings it swaps W/H (`Helper.java:374-375`). For a square
  aperture (`width == height`) that's dimensionally harmless, but the
  resulting frame (and hence its normal `axisW × axisH`, `Portal.java:466-471`)
  differs from your signed frame — any destination rotation quaternion you
  computed for the signed frame would then be wrong.
- Orthodox is still a legitimate second choice, and IP itself pairs it with
  a destination write in `PortalManipulation.createOrthodoxPortal`
  (`PortalManipulation.java:250-264`: `setPortalOrthodoxShape` +
  `setDestination` + `setDestDim`). If the builder uses it, the destination
  rotation **must** be derived from the orthodox frame IP actually produced
  (e.g. via `adjustRotationToConnect` below), not copied from IT's
  `getRotationBetween(srcFwd, -dstFwd)` shortcut (`IPPortalBridge.java:271-286`).

Frame-consistent rotation helpers that exist if the builder wants IP to
derive the quaternion from the two portals' frames:
`PortalManipulation.adjustRotationToConnect(Portal, Portal)`
(`PortalManipulation.java:416-430`, sets A.rotation and B.rotation =
conjugate) and `computeDeltaTransformation(DQuaternion, DQuaternion)`
(`:494-503`). **UNVERIFIED:** which of these (vs. a hand-derived
frame-constrained quaternion) the builder should use for a roll-free exit —
that math is the bridge builder's unit-test job (see factcheck rows 3–4);
the *signatures* above are verified.

Shape note: default shape is rectangular (`Portal.java:412-418`). A 6×6
rectangular portal has corners at radius ≈4.24, outside a 3.5-radius circular
aperture (factcheck row 7; ring geometry is Doomgate's own spec, not IP's).
If the builder wants circular traversal bounds, `PortalManipulation.makePortalRound(Portal, int)`
(`PortalManipulation.java:505-519`) installs a `SpecialFlatPortalShape`
circle (unit-radius mesh scaled by width/height). It must be applied
**before** `createReversePortal` so the reverse inherits
`shape.getReverse()` (`PortalManipulation.java:104`). Whether a round shape
survives global-portal save/sync/render paths in 6.0.7 is **UNVERIFIED**
in-game (see also the "global portal can only be square" comment in §8).

## 3. Visibility — invisible yet teleportable

Field `protected boolean visible = true` (`Portal.java:181`), with the
authoritative javadoc directly above it (`Portal.java:178-180`):

> "If it's invisible, it will not be rendered. But collision, teleportation
> and chunk loading will still work."

Accessors: `isVisible()` (`Portal.java:666-668`),
`setIsVisible(boolean)` (`Portal.java:674-676`). The setter's javadoc warns:
"Don't use vanilla's `Entity#setInvisible(boolean)`. It has no effect on
portals" (`Portal.java:670-673`). NBT key is `"isVisible"`
(`Portal.java:335-340` read, `:393` write), so the flag persists in
`GlobalPortalStorage` and syncs to clients inside the global-portal packet.

**What the flag actually does, per side:**

- *Client render:* `PortalRenderer.shouldSkipRenderingPortal` skips the
  portal when `!portal.isVisible() && IPGlobal.maxPortalLayer != 0`
  (`PortalRenderer.java:134-137`). Default `maxPortalLayer = 5`
  (`IPConfig.java:27`, `IPGlobal.java:33`), so in normal configs an invisible
  portal renders **nothing** — no window, no tint. Edge case: if a user sets
  `maxPortalLayer = 0`, invisible portals are *force-rendered* (comment at
  `PortalRenderer.java:134`). Accepted risk; note it in TESTING.md.
- *Server teleport/collision:* `canTeleportEntity` (`Portal.java:681-710`)
  never checks `visible`. `canCollideWithEntity` delegates to it
  (`Portal.java:717-720`).
- *Server interaction:* invisible **disables** cross-portal block interaction:
  `isInteractableBy` returns false when `!isVisible()` (`Portal.java:733-735`).
  For Doomgate (own horizon render, no reach-through needed) that's desirable.
- *Chunk loading:* unaffected — the loaders that pull the destination in for
  nearby players filter on `broadcastToPlayer` only (`ChunkVisibility.java:193-198`),
  and `broadcastToPlayer` (`Portal.java:899-904`) checks only
  `specificPlayerId`. This matches the `:178-180` javadoc ("chunk loading
  will still work").

**Terminology warning for the bridge builder:** `setIsVisible(false)` does
**not** produce a "see-through window you can't walk through." It removes the
IP rendering entirely; the player sees Doomgate's own horizon (block-entity
render) covering the plane, and IP only acts when an entity crosses the
plane. That is exactly IT's design (`setIsVisible(false)`,
`IPPortalBridge.java:101`, over SJ's horizon). If a future wave wants a real
live window onto the destination gate, the portal must stay `visible=true`
(default) — a different design, **UNVERIFIED** visually/performance-wise here.

**Destination side:** `createReversePortal` copies visibility automatically
via `copyAdditionalProperties → to.setIsVisible(from.isVisible())`
(`PortalManipulation.java:280`) — **provided you call `setIsVisible(false)`
on A before creating the reverse.** If you flip visibility afterwards, set it
on both portals before `addGlobalPortal`. Precedent inside IP itself:
`PortalCommand` builds an invisible portal (`setIsVisible(false)` :2653),
calls `createReversePortal` (:2657), and spawns both (:2659-2660) — same
ordering rule.

## 4. Bidirectional pair — `createReversePortal` semantics and the A↔B sequence

API entry point (`PortalAPI.java:90-94`):

```java
public static <T extends Portal> T createReversePortal(T portal) {
    return (T) PortalManipulation.createReversePortal(portal, (EntityType<? extends Portal>) portal.getType());
}
```

Source of truth (`PortalManipulation.java:88-117`), line by line:

- `:89` `Level world = portal.getDestinationWorld();` — resolves to
  `server.getLevel(dimensionTo)` on the server (`Portal.java:1279-1292`).
  **Precondition: A's destination dimension must already be set** (i.e. call
  `setPortalTransformation` on A *before* `createReversePortal`), and that
  dimension must exist, or `entityType.create(null)` blows up.
- `:91` `T newPortal = entityType.create(world);` — created in the
  **destination level**, but **not spawned, not added to any storage**.
- `:93-95` B.destDim = A.origin level dim; B.pos = A.destPos;
  B.destination = A.originPos. (Linked back — yes.)
- `:96` `specificPlayerId` copied.
- `:98-100` B.width/height/thickness = A's × A.scaling (×1 for Doomgate ⇒ unchanged).
- `:101-102` `B.axisW = -A.axisW`; `B.axisH = A.axisH` (axes flipped — yes).
- `:104` `B.shape = A.shape.getReverse()`.
- `:106-110` if A.rotation ≠ null: both B axes are rotated by A.rotation
  (`rotatePortalBody`, `:119-122`) and `B.rotation = A.rotation.getConjugated()`.
  Note: the reverse rotation is the **conjugate**, not the same quaternion —
  this is the inverse transformation factcheck row 4 says a two-way pair
  needs. Do not hand-copy `R_s` onto both portals; let the API do it.
- `:112` `B.scaling = 1.0 / A.scaling`.
- `:114` `copyAdditionalProperties(B, A)` (`PortalManipulation.java:266-286`):
  copies `teleportable`, `teleportChangesScale`, `teleportChangesGravity`
  (field write, same class), `specificPlayerId`, cross-portal collision flag,
  `visible`, animation default (copied), and — with `includeSpecialProperties`
  — `portalTag` and `commandsOnTeleported`. **Not copied:** `interactable`,
  `fuseView`, `doRenderPlayer` (B gets defaults `true/false/true`,
  `Portal.java:148,161,176`). **UNVERIFIED** impact for Doomgate; with
  `visible=false`, interactability is moot (§3).

**Extra calls still required (the part IT never did):**

1. `PortalAPI.addGlobalPortal(srcLevel, A)` **and**
   `PortalAPI.addGlobalPortal(dstLevel, B)` — separate registrations in
   separate levels' storages (§1). `createReversePortal` does **not** do this.
2. Chunk loaders for both sides (§7), retaining the instances.
3. Later, the kawoosh flip on **both** portals (§5).

Contrast with `completeBiWayPortal` (`PortalManipulation.java:79-85`), which
wraps `createReversePortal` + `McHelper.spawnServerEntity(newPortal)` — that
is the *normal-entity* path (`addFreshEntity` into the dest level). It is
**not** what a global-portal pair wants; do not use it. Likewise
`createFlippedPortal` (`PortalAPI.java:96-100`, `PortalManipulation.java:132-156`)
makes a same-location, opposite-facing twin (bi-faced) — a different concept;
Doomgate needs reverse, not flipped.

**Sequence for pair A↔B** (full pseudo-code in §9):

1. `A = Portal.ENTITY_TYPE.create(srcLevel)`; null-check.
2. Configure A completely: origin/axes/size (`setOriginPos`, `setAxisW/H`,
   `setWidth/Height`), `setIsVisible(false)`, `setTeleportable(false)`,
   `setTeleportChangesScale(false)`, `setCrossPortalCollisionEnabled(true)`,
   `A.portalTag = "doomgate:<connId>"`, optional round shape.
3. `PortalAPI.setPortalTransformation(A, dstDim, dstPos, rotationQuat, 1.0)`.
4. `B = PortalAPI.createReversePortal(A)` — now living in `dstLevel`'s
   coordinate space, pointing back at A, inheriting §3/§5 flags and the tag.
5. `PortalAPI.addGlobalPortal(srcLevel, A)`; `PortalAPI.addGlobalPortal(dstLevel, B)`.
6. `addGlobalChunkLoader` ×2 (§7), instances stored on the connection record.
7. After kawoosh: flip `teleportable` on A **and** B + re-register both (§5).

## 5. `teleportable`, cross-portal collision, scaling toggles

| Flag | Field | Default | Setter | Getters | Effect |
|---|---|---|---|---|---|
| `teleportable` | `protected boolean teleportable` (`Portal.java:121`) | `true` | `setTeleportable(boolean)` `:765-767` | `getTeleportable()` `:761-763`, `isTeleportable()` `:1573-1575` | `canTeleportEntity` returns false immediately (`Portal.java:682-684`); also gates `canCollideWithEntity` (`:717-720`: "a non-teleportable portal disallows collision") and `isInteractableBy` (`:736`). Categorised in `CollisionHelper.java:464-466`. |
| cross-portal collision | `protected boolean crossPortalCollisionEnabled` (`Portal.java:174`) — **no field named `hasCrossPortalCollision`**; that string is only the NBT key (`Portal.java:315-316,389`) | `true` | `setCrossPortalCollisionEnabled(boolean)` `:1469-1471` | `isCrossPortalCollisionEnabled()` `:1465-1467`, `getHasCrossPortalCollision()` `:1601-1603` | Whether entities can collide with blocks/entities across the plane (`Portal.java:1462-1464`). IT set it `true` via the old field name (`IPPortalBridge.java:103`). |
| `scaling` | `protected double scaling` (`Portal.java:136`) | `1.0` | `setScaling(double)` `:1446-1449`, `setScaleTransformation(double)` `:849-851` | `getScaling()` `:1442-1444` | Destination-space scale in `getFullSpaceTransformation` (`Portal.java:1380-1389`). Set via the `scale` arg of `setPortalTransformation` (§2.2). |
| `teleportChangesScale` | `protected boolean teleportChangesScale` (`Portal.java:138`) | `true` | `setTeleportChangesScale(boolean)` `:1609-1611` | `getTeleportChangesScale()` `:1605-1607`, `isTeleportChangesScale()` `:1454-1456` | Whether a crossing entity's scale changes. Doomgate: `false` (1:1 gates), set **before** `createReversePortal` so B inherits it (`PortalManipulation.java:272`). |

**Runtime toggling — is IT's remove+re-add dance required?**

`setTeleportable` itself is a bare field write (`Portal.java:765-767`): no
cache update, no dirty flag, no sync. Consequences, each verified:

- *Server logic: immediate.* Teleport/collision checks read the live field
  (`Portal.java:682,717-720`), so the server instance obeys the flip the same
  tick — no re-registration needed for the server to start/stop teleporting.
- *Client copy + persistence: stale until storage is dirtied.* Global portals
  reach clients and disk only through `GlobalPortalStorage`:
  `onDataChanged()` (`GlobalPortalStorage.java:159-163`) sets `setDirty(true)`
  + `shouldReSync = true`; `tick()` (`:297-301`) then `syncToAllPlayers()`
  (`:193-200`) sending the full serialized storage. The **only** callers of
  `onDataChanged()` are `addPortal` (`:179`), `removePortal` (`:168`), and
  `removePortals` (`:190`). A bare `setTeleportable(true)` triggers none of
  them ⇒ clients keep the old serialized `teleportable=false`, and a restart
  reloads the old value from SavedData (§6).
- IT knew this: on activation it does `portal.teleportable = true` then
  `removeGlobalPortal` + `addGlobalPortal` (`IPPortalBridge.java:155-158`).
  `removePortal` (`GlobalPortalStorage.java:165-169`) does
  `data.remove + portal.remove(KILLED) + onDataChanged`; the immediately
  following `addPortal` (`:171-180`) re-validates, `myUnsetRemoved()`
  resurrects the entity (`Portal.java:1543-1545`), re-adds, and dirties
  again. Done back-to-back on the server thread there is no observable gap.

**Verdict:** with the `PortalAPI`-only surface, **yes — re-add (per portal,
both A and B) after flipping**, exactly as IT does. One alternative exists in
source: `GlobalPortalStorage.get(level).onDataChanged()` is `public`
(`GlobalPortalStorage.java:159-163`) and achieves dirty+resync without
remove/add churn — signature verified, but whether IP intends it as public
API for mods is **UNVERIFIED**; the remove+add pattern uses only documented
`PortalAPI` methods and mirrors IT, so the builder should default to that.
Cleanest of all: set `teleportable=false` **before the first**
`addGlobalPortal` (§4 step 2), so the initial state is correct on server,
clients, and disk, and only the single kawoosh flip needs the dance.

## 6. `GlobalPortalStorage` — access, tagging, persistence, orphan sweep

**Access.** Per-level `SavedData` (`GlobalPortalStorage.java:56`):

```java
public static GlobalPortalStorage get(ServerLevel world)   // :95-113
```
`world.getDataStorage().computeIfAbsent(factory…, "global_portal")` (`:111`)
— one storage per `ServerLevel`, lazily loaded from NBT on first `get()`.
The portal list itself is a **public field** `public List<Portal> data`
(`:59`, initialized `:132-135`), returned live by
`getGlobalPortals(Level)` (`:385-397`: server ⇒ `get(...).data`). Prefer the
managed mutators over touching `data` directly:

```java
public void addPortal(Portal portal)              // :171-180
public void removePortal(Portal portal)           // :165-169  (data.remove + remove(KILLED) + onDataChanged)
public void removePortals(Predicate<Portal> p)    // :182-191  (batch: removeIf, KILLED each match, one onDataChanged)
```

**Iteration/removal by tag.** `portalTag` is `public @Nullable String`
(`Portal.java:153`), persisted under NBT `"portalTag"` (`Portal.java:303-305`
read, `:381-383` write), and copied to the reverse portal
(`PortalManipulation.java:283`). IT used the constant tag `"stargateportal"`
(`IPPortalBridge.java:53`) and swept with
`storage.data.removeIf(p -> PORTAL_TAG.equals(p.portalTag))`
(`IPPortalBridge.java:262-263`) — note that direct `data.removeIf` bypasses
`portal.remove(KILLED)`, `onDataChanged()` (dirty/resync), and miscounts
(it increments per *level*, `:264`). The builder should use
`removePortals(predicate)` instead. Tag design (builder's choice, **any**
string works): constant prefix + connection UUID, e.g.
`"doomgate:" + connId`, assigned to A before `createReversePortal` so B
inherits it.

**Persistence across restarts.** `save(CompoundTag, HolderLookup.Provider)`
(`GlobalPortalStorage.java:266-295`) serializes every portal with
`saveWithoutId` plus an `"entity_type"` key, asserting
`portal.level() == currWorld` (`:276` — a global portal cannot migrate
levels). `fromNbt` (`:202-225`) rebuilds portals via
`entityType.create(currWorld)` + `load` (`:249-263`), marks them global,
then calls only `clearAbnormalPortals(server)` (`:224`), which removes
portals **solely** whose destination dimension no longer exists
(`:310-319`). ⇒ A crashed/killed session leaves Doomgate's invisible portals
in SavedData forever unless Doomgate sweeps them itself. (Factcheck row 23
confirmed the same.)

**Exact orphan-sweep procedure for Doomgate:**

1. *On server start* (connections map is empty ⇒ every `doomgate:` portal is
   an orphan): for each `server.getAllLevels()`, call
   `GlobalPortalStorage.get(level).removePortals(p -> p.portalTag != null && p.portalTag.startsWith("doomgate:"))`.
   `get()` triggers the SavedData load first, so sweeping after levels exist
   is sufficient. IT hooked this to Forge's `ServerStartedEvent`
   (`StargatePortalMod.java:38-41` per factcheck row 21; its sweep body is
   `IPPortalBridge.java:259-269`). The NeoForge 21.1.248 equivalents
   `net.neoforged.neoforge.event.server.ServerStartedEvent` /
   `ServerStoppingEvent` were verified present in the local NeoForge
   21.1.248 sources jar during this spike.
2. *On normal game/server close:* the per-connection `closeConnection` (§9)
   already removes both portals synchronously — no global sweep needed. As a
   belt-and-braces measure the builder may also sweep on `ServerStoppingEvent`,
   but any portal missed there is still caught by (1) on next start.
3. *Optional periodic reconcile* (brainstorm suggestion, **UNVERIFIED** as a
   requirement): re-check active connections every few seconds and remove
   `doomgate:` portals whose connId is no longer active or which fail
   `isPortalValid()`. This covers gate-break-while-chunk-unloaded cases that
   (1) only cleans at restart.

**Observed oddity — flag, don't copy.** `GlobalPortalStorage.init()` registers
a `ServerTickEvent.Post` listener that calls `onServerClose()` on **every**
level **every tick** (`GlobalPortalStorage.java:75-80`), and `onServerClose`
marks every stored portal `remove(UNLOADED_TO_CHUNK)` (`:378-382`). Global
portals are not world entities, so in practice the list is queried directly,
but the semantics look like a mis-ported stop hook. **UNVERIFIED** runtime
impact — the bridge builder should sanity-check global portals still teleport
after several ticks in a dev run (TESTING.md), and must not rely on
`onServerClose` for anything.

## 7. Chunk loading — keeping the destination gate loaded

`ChunkLoader` is a **final record**, not an interface
(`ChunkLoader.java:13-21`):

```java
public final record ChunkLoader(ResourceKey<Level> dimension, int x, int z, int radius) {
    public ChunkLoader(DimensionalChunkPos center, int radius) { this(center.dimension, center.x, center.z, radius); }
}
```
`radius` is in chunks: count = `(2r+1)²` (`ChunkLoader.java:40-42`).
`DimensionalChunkPos(ResourceKey<Level>, int, int)` / `(ResourceKey<Level>, ChunkPos)`
(`DimensionalChunkPos.java:15-23`). IP's own usage example:
`new ChunkLoader(new DimensionalChunkPos(dim, new ChunkPos(BlockPos.containing(pos))), radius)`
(`ChunkVisibility.java:113-121`).

**API (`PortalAPI.java:120-142`):**

```java
public static void addGlobalChunkLoader(MinecraftServer server, ChunkLoader chunkLoader)    // :133-135
public static void removeGlobalChunkLoader(MinecraftServer server, ChunkLoader chunkLoader) // :140-142
public static void addChunkLoaderForPlayer(ServerPlayer player, ChunkLoader chunkLoader)     // :120-123
public static void removeChunkLoaderForPlayer(ServerPlayer player, ChunkLoader chunkLoader) // :128-131
```

**How they work.** Global loaders live in a static list
(`ImmPtlChunkTracking.java:128`); `addGlobalAdditionalChunkLoader` (`:564-583`)
immediately marks every covered chunk for loading, and
`refreshAdditionalChunkLoaders` (`:331-361`) re-marks them every 13 ticks
(`tick`, `:380-385`) — loaders whose dimension vanished are dropped with an
error log (`:339-342`). Marking goes through `ImmPtlChunkTickets.markForLoading`
→ throttled `DistanceManager.addRegionTicket(TICKET_TYPE, pos, radius, pos)`
(`ImmPtlChunkTickets.java:236-244,317-324`; ticket radius 2 if
`IPGlobal.activeLoading` else 1; flush throttled to 4/tick, `:218-220`).
Region tickets make chunks **entity-ticking**, not merely loaded — mobs,
redstone, and block entities at the destination gate will tick for the whole
connection. `ChunkLoader.loadChunksAndDo(server, Runnable)`
(`ChunkLoader.java:118-128`) is IP's own pattern for "force-load, run when
ready, then remove (by the same `this` reference)" — useful if the builder
wants to validate the destination chunk before opening.

Separately, IP *already* pulls destination chunks to nearby players through
base loaders: `ChunkVisibility.foreachBaseChunkLoaders`
(`ChunkVisibility.java:182-226`) finds global portals within 256 chunks
(`:193-198`) and loads around the player's transformed position. So the
explicit global loader is mainly needed so the destination gate is
server-loaded/ticking **even when no player is near either gate** (e.g.
dialed remotely, kawoosh/horizon ticking, items arriving). Per-player loaders
(`ImmPtlChunkTracking.java:598-604`, also sets `shouldUpdateImmediately`) are
for forcing chunks to a specific player's client — Doomgate should not need
them if base loading works, but they are the fallback if a player reports
void/ghost terrain through the gate.

**Removal trap (worst gotcha candidate):** both remove methods match by
**reference identity** — "Note it removes chunk loader by reference, not
value equality" (`PortalAPI.java:126-127,137-139`; impl
`ImmPtlChunkTracking.java:591` `c == chunkLoader`, `:613` same per-player).
The record's `equals` is irrelevant. **The builder must store the exact
`ChunkLoader` instances on the connection record and pass those same objects
to `removeGlobalChunkLoader`.** A leaked loader force-ticks the gate area
until the server stops (`cleanup` clears the static list on
`ServerCleanupEvent`, `ImmPtlChunkTracking.java:448-452`).

**Cost/risk note.** Radius 2 ⇒ 25 chunks per gate side, each carrying a
region ticket of radius 1–2 (overlapping tickets merge in the
`DistanceManager`). Two gates ⇒ up to ~100+ entity-ticking chunks for the
connection's lifetime (default ~300 s per SPEC). Acceptable per connection;
dangerous if loaders leak or many connections open simultaneously. Also
`addTicket` silently no-ops when IP's `enableImmPtlChunkLoading` config is
off (`ImmPtlChunkTickets.java:237-239`) — if the destination never loads, check
that config; `ChunkLoader.isFullyLoaded(server)` (`ChunkLoader.java:44-46`)
is the probe.

## 8. NeoForge-specific gotchas vs Fabric IP

1. **Modid for the `ModList` guard: `"immersive_portals_core"`.** The 6.0.7
   jar's `neoforge.mods.toml` declares **three** modids in one jar:
   `immersive_portals_core` (`:13`), `q_misc_util` (`:33`), `imm_ptl` (`:53`)
   — all version `6.0.7` (verified in source toml and in the release jar).
   The `@Mod` entry class constant agrees:
   `MODID = "immersive_portals_core"` (`IPModEntry.java:22`). Doomgate's own
   `neoforge.mods.toml:28-33` already declares it as an optional dependency
   (`type="optional"`, `versionRange="[6.0.7,)"`, `ordering="AFTER"`), and
   `build.gradle:101-102` has it as `compileOnly` + `localRuntime` — the soft
   -dep wiring is in place; the remaining rule is classloading discipline:
   every class that *references* `PortalAPI`/`Portal`/`ChunkLoader`/
   `DQuaternion` (the latter lives in `qouteall.q_misc_util…`, i.e. the
   `q_misc_util` modid in the same jar) must only be loaded after
   `ModList.get().isLoaded("immersive_portals_core")` is true, with **no IP
   types in core class signatures** (SPEC §Architecture). **UNVERIFIED:**
   whether `isLoaded("immersive_portals_core")` alone guarantees
   `q_misc_util` classes are available — same jar, so in practice yes if the
   jar loaded at all.
2. **No `IPRegistry` on NeoForge.** Fabric IP exposes
   `qouteall.imm_ptl.core.platform_specific.IPRegistry.PORTAL` (a
   `RegistryObject`-style holder — what IT compiled against). The NeoForge
   port deleted it: entity types are `public static final` fields on the
   entity classes, registered through NeoForge `RegisterEvent`
   (`IPModEntry.java:25-26`). Translate IT's
   `IPRegistry.PORTAL.get().create(level)` → `Portal.ENTITY_TYPE.create(level)`.
   The NeoForge `platform_specific` package (`IPModEntry`, `O_O`, `IPConfig`,
   mirrors/mixins…) contains no registry holder. `PeripheralModMain.java:30`
   even carries `// TODO @Nick1st - Rework registry (Best would be at fabrics side)`.
3. **Entry points/events are NeoForge-flavoured.** `IPModEntry` is a plain
   `@Mod` class wiring `RegisterEvent`, `EntityRenderersEvent`,
   `FMLDedicatedServerSetupEvent` (`IPModEntry.java:19-41`); IP's own events
   are posted on `NeoForge.EVENT_BUS` as `de.nick1st.imm_ptl.events.*` types
   (e.g. `ReadPortalDataEvent`/`WritePortalDataEvent` from
   `Portal.java:344,408`, `ServerPortalTickEvent` from `Portal.java:929`).
   Doomgate's bridge should listen on `NeoForge.EVENT_BUS` with
   `net.neoforged.neoforge.event.server.ServerStartedEvent` etc. (§6).
4. **Client global-portal sync TODO — CONFIRMED present, DENIED as a defect.**
   Exact quote, `GlobalPortalStorage.java:325-326`:
   ```java
   // TODO @Nick1st - Actually sync
   // @Nick1st - Moved to client class
   ```
   followed by the commented-out old `receiveGlobalPortalSync` (`:327-351`).
   The live path was moved and wired: `GlobalPortalStorageClient.receiveGlobalPortalSync`
   (`GlobalPortalStorageClient.java:32-55`, called from
   `ImmPtlNetworking.GlobalPortalSyncPacket.handle()`,
   `ImmPtlNetworking.java:103-108`, registered in
   `Payloads.java:30`). Server sends on login
   (`GlobalPortalStorage.onPlayerLoggedIn`, `GlobalPortalStorage.java:137-148`)
   and on every change via `onDataChanged → tick → syncToAllPlayers`
   (`:159-163,297-301,193-200`). The only remaining TODO on that path is
   `// TODO @Nick1st Check` on `createSyncPacket` (`:152`). Static wiring is
   complete; actual rendering/sync behaviour still needs manual in-game
   testing (factcheck rows 2, 24).
5. **"Global portal can only be square"** — `convertNormalPortalIntoGlobalPortal`
   forces `setPortalShapeToDefault()` with the comment "global portal can
   only be square" (`GlobalPortalStorage.java:353-365`). `addPortal` itself
   does not enforce shape, so a round `SpecialFlatPortalShape` (§2.3) is not
   rejected at registration — but treat the comment as a warning and verify
   round global portals render/teleport correctly in-game. **UNVERIFIED.**
6. **Server-thread assertions.** `addGlobalPortal/removeGlobalPortal`
   (`PortalAPI.java:106-118`) and the per-player chunk-loader methods
   (`:120-131`) call `McHelper.validateOnServerThread()`. All bridge calls
   must happen synchronously on the server thread (connection
   establish/terminate handlers qualify; async executor threads do not).
7. **IT's other flaws to not port** (from `docs/REFERENCES.md:36-40` and the
   decompile): one-way portal only (§4), static `ConcurrentHashMap`s keyed by
   address string (`IPPortalBridge.java:55-65,111-112`), push-back grace hack
   (`:189-191,208-216`), and the leaky `data.removeIf` sweep (§6). Doomgate's
   bridge should key state by connection UUID → its own record holding both
   `Portal` instances and both `ChunkLoader` instances.

## 9. Minimal pseudo-sequence (verified signatures only)

Gate-ref fields (`level/center/right/up/dim`) are Doomgate-internal — the IP
calls and signatures are all from §§1–7. `rotationQuat` derivation is the
builder's math (**UNVERIFIED** here, §2.3); `D`/radius choices are Doomgate
design decisions, not IP facts.

```java
// ---- openConnection(connId, src, dst, server) ----
Portal a = Portal.ENTITY_TYPE.create(src.level);                       // Portal.java:82
a.setOriginPos(src.center);                                            // Portal.java:584
a.setAxisW(src.right.scale(-1)); a.setAxisH(src.up);                   // Portal.java:1414,1423 (IT:97-98)
a.setWidth(D); a.setHeight(D);                                         // Portal.java:786,791
a.setIsVisible(false); a.setTeleportable(false);                       // Portal.java:674,765
a.setCrossPortalCollisionEnabled(true); a.setTeleportChangesScale(false); // Portal.java:1469,1609
a.portalTag = "doomgate:" + connId;                                    // Portal.java:153 (public field, no setter)
PortalAPI.setPortalTransformation(a, dst.dim, dst.center, rotationQuat, 1.0); // PortalAPI.java:61-72
Portal b = PortalAPI.createReversePortal(a);                           // PortalAPI.java:90-94; inherits visible/tag/teleportable/scale-cfg
PortalAPI.addGlobalPortal(src.level, a);                               // PortalAPI.java:106-111 (server thread)
PortalAPI.addGlobalPortal(dst.level, b);                               // PortalAPI.java:106-111 — SEPARATE level!
ChunkLoader la = new ChunkLoader(new DimensionalChunkPos(src.dim, new ChunkPos(BlockPos.containing(src.center))), 2);
ChunkLoader lb = new ChunkLoader(new DimensionalChunkPos(dst.dim, new ChunkPos(BlockPos.containing(dst.center))), 2);
PortalAPI.addGlobalChunkLoader(server, la); PortalAPI.addGlobalChunkLoader(server, lb); // PortalAPI.java:133-135; RETAIN la/lb — removal is ==
// ---- activate after kawoosh (both portals, or clients/disk stay stale — §5) ----
a.setTeleportable(true); b.setTeleportable(true);
PortalAPI.removeGlobalPortal(src.level, a); PortalAPI.addGlobalPortal(src.level, a);
PortalAPI.removeGlobalPortal(dst.level, b); PortalAPI.addGlobalPortal(dst.level, b);
// ---- closeConnection(record) ----
PortalAPI.removeGlobalPortal(record.dstLevel, record.b);               // PortalAPI.java:113-118
PortalAPI.removeGlobalPortal(record.srcLevel, record.a);
PortalAPI.removeGlobalChunkLoader(server, record.lb);                  // SAME instances (§7)
PortalAPI.removeGlobalChunkLoader(server, record.la);
// ---- sweepOrphans(server) — on ServerStartedEvent (§6) ----
for (ServerLevel lvl : server.getAllLevels())
    GlobalPortalStorage.get(lvl).removePortals(p -> p.portalTag != null && p.portalTag.startsWith("doomgate:")); // GlobalPortalStorage.java:95-113,182-191
```

Count: ~20 executable lines for open+activate+close+sweep combined. Every IP
call above is source-verified in the sections cited; the only unverified
pieces are `rotationQuat` (builder's frame math), the signed-axis convention
(`-right` mirrors IT `IPPortalBridge.java:97` but the builder must confirm it
against Doomgate's own facing convention), portal diameter `D`, chunk-loader
radius `2`, and all in-game visual behaviour.

## Appendix: factcheck claim adjudication

`docs/REVIEW-hy41-factcheck.md` row 5 — *"IP 6.0.7 portal fields are protected
(use setters)"* — **CONFIRMED** for every field it names, with these
precisions the bridge builder needs:

- `axisW/axisH` `:114-115`, `width/height` `:110-111`, `teleportable` `:121`,
  `rotation` `:134`, `scaling` `:136`, `teleportChangesScale` `:138` — all
  `protected`; setters exist for all (table §2.1).
- `hasCrossPortalCollision` is **not a field at all**; the field is
  `crossPortalCollisionEnabled` (`:174`), setter
  `setCrossPortalCollisionEnabled` (`:1469`). IT's
  `portal.hasCrossPortalCollision = true` (`IPPortalBridge.java:103`) was
  written against the older Fabric/Forge API where it was a public field.
- `portalTag` `:153` is the exception: `public`, **no setter** — direct
  assignment is correct and required.
- `dimensionTo` `:117` is also public (with setters
  `setDestinationDimension`/`setDestDim` if preferred).
