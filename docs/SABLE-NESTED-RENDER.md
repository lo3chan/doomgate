# Sable nested contraption rendering — static analysis of pose-inheritance break points

Agent NEST-A (Muse), 2026-12-26. Static analysis only; no client runtime was
available. Companion upstream-issue mining: `docs/NESTED-UPSTREAM.md` (NEST-B,
untracked parallel work — issue numbers below are cross-checked against it where
code evidence is independent).

## Versions / method

- Sable source: tag `mc1.21.1-2.0.6-neoforge` = commit `ad8b4d3`, cloned to
  `/tmp/opencode/sable-src` (upstream `main`/HEAD is 2.0.7, `b3ce94b`; not analyzed
  except for skew notes). Pack jar
  `sable-neoforge-1.21.1-2.0.6.jar` was CFR-decompiled for the key classes
  (`ContraptionVisualMixin`, `VisualizationEventHandlerMixin`,
  `FlywheelCompatNeoForge`) and matches the 2.0.6 source.
- Create 6.0.10 (pack jar, Flywheel 1.0.6 jar-in-jar) decompiled only where cited:
  `ContraptionVisual`, `ContraptionEntityRenderer`, `ContraptionMatrices`,
  `ControlledContraptionEntity`, `MechanicalBearingBlockEntity`, `Pose3dc`
  (from Sable Companion 1.6.0 jar-in-jar).
- Local mods decompiled: `immersive_portal_sable_bridge-0.1.jar`,
  `sable_interaction_fix-1.0.0.jar`.
- Plot geometry correction to the task brief: defaults are
  `logPlotSize=7` (128 chunks = 2048 blocks per plot side) and
  `DEFAULT_ORIGIN=10000` plots (`SubLevelContainer.java:38-44`), i.e. the
  plotyard starts at **20,480,000 blocks**, not ~1.28M. Entities/blocks on a
  ship hold these plot coordinates as their logical positions at all times.

## 1. How Sable poses things (the non-nested baseline)

There is no single "sub-level transform". Each render path applies the ship's
`ClientSubLevel.renderPose(partialTick)` (interpolated between `lastPose` and
`logicalPose`, `ClientSubLevel.java:299-328`) through a different mechanism:

| Path | Pose mechanism | Evidence |
|---|---|---|
| Ship chunk meshes | Per-section render data rendered with `SubLevelRenderData.getTransformation(cam)` = `T(pose.position-cam) * R(pose.orientation) * S`, vertices offset by `-rotationPoint` | `SubLevelRenderData.java:57-73`; `VanillaSubLevelRenderDispatcher.renderSectionLayer/renderAfterSections`; entry `mixin/sublevel_render/LevelRendererMixin.java` (`renderLevel` → `renderAfterSections`) |
| Ship block-entity vanilla renderers (BERs) | `LevelRendererMixin` (block_entity_render) wraps the vanilla BER call: un-translates to camera, multiplies by the same transformation matrix, renders the BE translated by blockPos − rotationPoint; plus a second pass via `VanillaSubLevelRenderDispatcher.renderBlockEntities` for section BEs | `mixin/sublevel_render/block_entity_render/LevelRendererMixin.java`, `VanillaSubLevelRenderDispatcher.java:231-260`, `VanillaSubLevelBlockEntityRenderer.renderSingleBE` |
| Ship BE Flywheel visuals (shafts, cogs, drills mounted directly on the ship) | `BlockEntityStorageMixin.sable$createVisual` redirects creation into a **per-sublevel `VisualEmbedding`**; `sable$updateEmbeddingTransforms` rewrites that embedding from `renderPose()` every Flywheel frame (`preFlywheelFrame`) | `neoforge/.../flywheel/BlockEntityStorageMixin.java`, `VisualManagerImplMixin`, `RenderDispatcherImplMixin:22` |
| Generic entities (players, mobs, items) | `LevelRendererMixin` (entity_rendering): position rewritten to `renderPose.transformPosition(entityPos)`, then rotation `rotateAround(pose.orientation, x,y,z)` around the entity point before `EntityRenderDispatcher.render` | `mixin/entity/entity_rendering/LevelRendererMixin.java` |
| Generic entity model rotation (non-retained only) | `EntityRenderDispatcherMixin` (entity_rotations_and_riding) additionally rotates around the eye — **skipped for entities in tag `sable:retain_in_sub_level`** | `EntitySubLevelUtil.shouldKick` (`api/entity/EntitySubLevelUtil.java:88`); tag includes `#sable:create_contraption` (all 5 Create contraption entity types) in the pack jar's `data/sable/tags/entity_type/retain_in_sub_level.json` |
| Create contraption, Flywheel structure + children + actors | `ContraptionVisualMixin.sable$setEmbeddingMatrices` (below) | `neoforge/.../create/contraptions/ContraptionVisualMixin.java:58` |
| Create contraption, vanilla fallback (Flywheel off/unsupported) | Generic entity path above + `ContraptionMatrices.setup` (`applyLocalTransforms` only; translation comes from the dispatcher pose stack) | CFR `ContraptionEntityRenderer`, `ContraptionMatrices` |

Key structural fact: **pose inheritance is one level deep everywhere.**
`Sable.HELPER.getContaining(entity)` is a single chunk→plot lookup
(`ActiveSableCompanion.java:112-114`); `EntitySubLevelRotationHelper` walks at
most one vehicle hop. Nothing composes `parentPose * childPose` in client code.
Nesting only works when the child's logical (plot) coordinates already live in
the parent's plot — then the single parent transform is implicitly correct.

## 2. Nested forms distinguished

### (a) Create contraption assembled ON a ship — the main case

Server: blocks are removed from the ship's plot chunk, a contraption entity
(`ControlledContraptionEntity` for bearing/piston/etc., `Oriented…`,
`Gantry…`, carriage) spawns **in plot coordinates**. Sable's
`AbstractContraptionEntityMixin` (neoforge create compat) registers it as a
`KinematicContraption` in the containing plot (`sable$addToPlot`, tick-init
inject), merges its mass/lift into the ship (`MergedMassTracker`,
`ServerSubLevel.prePhysicsTick:304ff`), and uploads it to Rapier as a kinematic
body mounted on the parent (`RapierPhysicsPipeline.add/updateContraptionPose`,
mountId = parent sub-level). Collision/interaction mixins
(`ContraptionColliderMixin`, `ContraptionHandlerClientMixin`) transform points
by the parent's `logicalPose` / inverse. Server motion is Create's own tick.

Client, Flywheel path: `ContraptionVisual` (Create) builds the block-model
structure instance and child BE/actor visuals inside its own `VisualEmbedding`.
Vanilla `setEmbeddingMatrices` sets
`T(entityPos − renderOrigin) * applyLocalTransforms`. Sable's mixin replaces it
when the entity is in plot bounds **and** a per-plot Flywheel render state
exists:

```
pos = lerp(entity.xo..getX)                    // plot coords
renderPose.transformPosition(pos)              // Pose3dc: R*(pos−rotationPoint)+position (mutates pos)
contraptionMatrix = T(pos − renderOrigin) * Q(ship orientation) * entity.applyLocalTransforms(pt)
embedding.transforms(contraptionMatrix)
```
(`ContraptionVisualMixin.java`, CFR-verified in pack jar.)

So the intended composition is `shipPose ∘ contraptionLocalPose`, and the
contraption's *own* rotation (bearing angle, piston extension, gantry offset)
must already be correct in plot space on the client — Sable adds nothing there.

Client, vanilla-fallback path: structure BEs/actors are drawn by
`ContraptionEntityRenderer` using `ContraptionMatrices` (dispatcher pose ×
`applyLocalTransforms`); ship pose comes only from the generic entity mixins
in §1. Note `ControlledContraptionEntity.lerpTo/teleportTo` are **no-ops**
(CFR): a bearing contraption's client angle/position does **not** come from
entity move packets. It comes from the controller BE on the ship
(`MechanicalBearingBlockEntity.tick/applyRotation` → `setAngle`, synced to
client via BE data `sendData`/`clientAngleDiff`). Piston/gantry client motion
is likewise driven by their controller BE / dedicated sync packets, not by
vanilla entity lerping.

### (b) Bonsai "Clockwork" ships-within-ships — does not exist in this pack

`clockwork-neoforge-1.21.1-1.1.6.jar` (mod id `clockwork`, authors Xylonity/
Joosh7889) contains no contraption, sub-level, or Sable classes (360 entries:
wings/dragonfly, drill item, crossbow mixins; the only "sable" byte-string is
inside an unrelated config description). It is not Create: Clockwork and not a
ship mod. **Ruled out as a layer.** (Aeronautics/Simulated in
`create-aeronautics-bundled-1.21.1-1.3.3.jar` do use Sable assembly —
`SimAssemblyHelper`, `SubLevelAssemblyHelperMixin` in the inner
aeronautics/simulated jarjars — a ship assembled that way is form (c).)

### (c) Sable sub-level assembled inside another sub-level — sibling, not child

`SubLevelAssemblyHelper.assembleBlocks` explicitly handles a containing
sub-level: it computes the anchor's world pose through the parent
(`containingPose.transformPosition(...)`, orientation copied), inherits the
parent's linear/angular velocity (`kickFromContainingSubLevel`), then calls
`container.allocateNewSubLevel(pose)` (`SubLevelAssemblyHelper.java:101`) — a
**new top-level plot in the same flat plotgrid**, with its own Rapier body.
`setSplitFrom` is a one-shot client-interpolation continuity hint
(`ClientboundRecentlySplitSubLevelPacket`, cleared after first send in
`SubLevelTrackingSystem:152-175`); there is no parent pointer and no per-frame
pose composition anywhere (grep-verified). Consequences:

- A nested ship will **not rigidly follow** parent rotation/translation. It
  keeps inherited velocity and then obeys its own physics (plus any
  Aeronautics joints/constraints Simulated adds between the bodies).
- Its rendering is correct for its own pose (its plot is looked up directly),
  so "child frozen in world while parent moves" or "child keeps old velocity
  vector" are expected physics outcomes, not render bugs — unless the child
  failed to load at all (group-loading issues, NEST-B #1619/#1606/#1387).

### (d) Level-1 moving BEs on the ship (often conflated with nesting)

Shafts/cogs/drills bolted directly to the ship are not contraptions; they are
ship BEs whose Flywheel visuals go through the per-sublevel embedding (§1,
row 3). This path has its own exact-stack upstream bugs (Simulated #1452
"mechanical parts only rendering in one sublevel", Sable #740/#302/#1281 from
NEST-B) and must be separated by test (§6) from true contraption nesting.

## 3. Server ticking: client-only freeze vs server freeze

Static evidence says plot-resident contraptions **should** tick server-side:

- Plot chunks report ticking: `ServerChunkCacheMixin.isPositionTicking`
  returns `chunk != null` for any in-bounds plot chunk (`:109-110`), which also
  drives BE tickers and (via `hasChunk`/`getChunkNow` overrides) makes
  `level.isLoaded(controllerPos)` / `level.getBlockEntity(controllerPos)`
  succeed for a bearing BE inside a plot — the two calls
  `ControlledContraptionEntity.tickContraption/getController` depend on.
- Plot entities are forced entity-ticking:
  `server_entities_tick/ServerLevelMixin` and `ChunkMapMixin` wrap
  `inEntityTickingRange` to return true whenever a plot chunk holder exists.
- Tracking: `plot/ChunkMapMixin.getPlayers` returns sub-level tracking players
  for plot chunks; `TrackedEntityMixin` projects entity position by
  `logicalPose` for distance checks, so move packets are sent.

Caveat: C2ME's rewritten chunk system can bypass vanilla `ServerChunkCache`
hooks. That is precisely what the local fix mod patches (§5). Without it (or if
its C2ME ducks fail), a controlled contraption on a ship can stall or discard
server-side — frozen in the world, hitbox included.

## 4. Ranked break-points for "nested parts frozen / not visualizing"

Confidence = how strongly static code supports the mechanism breaking in this
pack (not certainty it is the user's instance; see discriminators §6).

### R1 — Own-motion frozen while ship pose is correct (form a, client sync) — MEDIUM-HIGH

Mechanism: ship pose (`ContraptionVisualMixin` / generic entity path) is
applied correctly, but the contraption's local pose on the client never
advances because it is driven by the controller BE's synced state
(`ControlledContraptionEntity.lerpTo` no-op; bearing angle via
`MechanicalBearingBlockEntity.sendData` + `clientAngleDiff`; piston/gantry
via controller BE / `GantryContraptionUpdatePacket`). Any break in client
plot-BE data/ticking for that controller (C2ME client chunk handling, BE
update packets for plot chunks, Flywheel TickableVisual plan) leaves blocks
riding the ship with a frozen angle/extension. Server Rapier kinematic upload
and `ContraptionColliderMixin` use the server angle, so hitboxes/interaction
can move while the visual doesn't.
Evidence: CFR `ControlledContraptionEntity:167-175,194-215,245-257,290-297`;
`MechanicalBearingBlockEntity:268-323`; `ContraptionVisualMixin` (local pose
only from `applyLocalTransforms`).

### R2 — Flywheel contraption pose silently falls back to plot coordinates — MEDIUM (mechanism HIGH)

Mechanism: `ContraptionVisualMixin` returns without cancelling (vanilla
behaviour: embedding at `entityPos − renderOrigin` in **plot coordinates**,
~20.48M from the camera origin) whenever container is null, chunk out of
bounds, or `FlywheelCompatNeoForge.getInfo(plotCoord) == null` (`:58-60`).
That state is created **only** by `VisualizationEventHandlerMixin`
(`onEntityJoinLevel` TAIL → `createRenderInfo`, `:17-22`) and deleted by
`preVisualizationFrame` when the plot's sub-level is gone/UUID changed
(`FlywheelCompatNeoForge.java:34-63`). Unlike ship BEs
(`BlockEntityStorageMixin.sable$getOrCreateSubLevelEmbedding` lazily creates),
the contraption path has **no lazy creation/retry**. A missed join hook (entity
visual created before the client knew the containing sub-level, Flywheel
manager recreation, UUID churn after split/merge) leaves the contraption
structurally absent from the ship rather than frozen on it.
Evidence: `ContraptionVisualMixin.java:58`, `FlywheelCompatNeoForge.java:65,77`,
`VisualizationEventHandlerMixin.java:17-22` (CFR-identical in pack jar).
Carriage (train) bogeys have the identical state dependency
(`CarriageContraptionVisualMixin`).

### R3 — Vanilla-path culling of contained contraptions — MEDIUM-HIGH (mechanism HIGH)

`EntityRendererMixin.sable$shouldRender` (entity_rendering) replaces frustum
culling for any entity inside a sub-level with a **fixed ±2-block AABB** at
`renderPose.transformPosition(entity.position())`. Contraption entity types
are all in `retain_in_sub_level`, so this "contained" branch is exactly the
contraption case; a large/tall contraption whose anchor is off-frustum is
culled whole (structure BEs/actors on the vanilla path; Flywheel section
culling is separate). Symptom: vanishes/appears with camera angle, not frozen.
Matches Sable #1595 (NEST-B). Evidence: `mixin/entity/entity_rendering/EntityRendererMixin.java`
(`sable$shouldRender`), CFR `ContraptionEntityRenderer.shouldRender` →
`super.shouldRender`.

### R4 — Level-1 Flywheel BE embedding fragility (form d, frequently misreported as nesting) — MEDIUM

Ship BE visuals depend on a stored `VisualizationContext`
(`VisualManagerImplMixin.sable$preFramePlan`) consumed at
`onStartLevelRender` (`RenderDispatcherImplMixin:22` →
`BlockEntityStorageMixin.sable$preFlywheelFrame` →
`sable$updateEmbeddingTransforms`). Stale/wrong-level context or Flywheel
backend differences (instancing/indirect/off; Veil shaderlight) leave parts
at a stale embedding — frozen, invisible, or rendered on the wrong sub-level.
Exact-stack upstream reports exist (Sim #1452 on Sable 2.0.6 + Sodium 0.8.13 +
Flywheel indirect; Sable #740/#302/#1281, NEST-B), but which line fails cannot
be proven statically. Evidence: `BlockEntityStorageMixin.java`
(`sable$createVisual`, `sable$updateSubLevelEmbeddingsFrame`,
`sable$updateEmbeddingTransforms`).

### R5 — Nested sub-level is not parented (form c) — HIGH (proven design)

Assembling a ship on a ship allocates a sibling plot with inherited velocity
only (§2c). It will drift/rotate independently; expecting rigid attachment is
a category error. If instead the child is truly frozen in world space, look
at group loading/unloading (NEST-B #1619, #1606, #1387), not pose code.
Evidence: `SubLevelAssemblyHelper.assembleBlocks:69-177`,
`SubLevelTrackingSystem:152-175`.

### R6 — Server-side stall/discard of controlled contraptions under C2ME — MEDIUM-LOW in current pack

`ControlledContraptionEntity.tickContraption` discards/stalls when
`getController()` returns null; in plot coordinates that hinges on
`isLoaded`/`getBlockEntity` resolving through plot chunks (§3), which C2ME's
chunk rewrite can bypass. The pack's `sable_interaction_fix` patches exactly
this (§5), so residual risk is for contraption types it doesn't cover
(Oriented/Gantry/custom Aeronautics entities) or a mixin-apply failure.
Symptom if hit: frozen everywhere, hitbox included; contraption may vanish
(discard) rather than merely not render. Evidence: CFR
`ControlledContraptionEntity:194-257`; fix-mod classes in §5.

## 5. Bridge / fix-mod overlap — verdict (decompiled, not inferred)

**`immersive_portal_sable_bridge` — cannot freeze nested contraptions.**
`MixinVanillaSubLevelBlockEntityRenderer` contains a single `@Redirect` in
`renderSingleBE` (and its lambda) replacing
`RenderBuffers.bufferSource()` with the buffer source of the accessor's
`levelRenderer`. It does not touch pose stacks, matrices, or contraption
classes; its target is the *ship* BE renderer
(`VanillaSubLevelBlockEntityRenderer`), whereas contraption-internal BEs go
through Create's `BlockEntityRenderHelper` + `VirtualRenderWorld` (or Flywheel
children inside the contraption embedding). Worst case: ship BEs drawn into a
portal view's buffer — a draw-target mixup in portal views, not a frozen
nested rotation. Confidence HIGH.

**`sable_interaction_fix` — client punch mixin harmless; server mixins are pro-tick, not pro-freeze.**
- `client/ClientPunchFixMixin` (`ClientSubLevelPunchHelper.clientTryPunch`):
  cancels punching when shift-held or with digger/shear/adequate tools. No
  rendering/pose code. Cannot break nested BE rendering. Confidence HIGH.
- `ControlledContraptionEntityMixin` (priority 1100): wraps
  `tickContraption`/`getController` — returns plot-chunk existence/BE for
  in-plot `controllerPos` and **suppresses `discard()`** while the controller
  is in a plot. This is a server-side un-freeze for form (a) controlled
  contraptions (R6), the opposite of the symptom.
- `SubLevelChunkTickingMixin` + `PlotChunkHolderMixin`: force C2ME
  `c2me$setBlockTicking(true)` for plot chunks (`LevelChunk.isTicking` → true,
  `setLoaded`, `blockChanged`). Also pro-tick; completely swallowed try/catch
  means silent no-op if C2ME ducks are absent.
- `ChunkMapSubLevelCompatMixin`: returns `PlotChunkHolder` from
  `getVisibleChunkIfPresent`/`getUpdatingChunkIfPresent` for plot chunks.
None of these write transforms or suppress pose application. If anything,
their presence shifts suspicion *away* from server ticking for Controlled
types and toward R1/R2/R4 (client visual/sync). (NEST-B's "fix mod targets
interaction only" verdict is incomplete — it missed these common/server
mixins in the jar's mixin json.)

## 6. What static analysis cannot prove + runtime discriminators

Cannot prove statically: mixin apply/order vs Sodium/Iris/Immersive Portals/
Veil at runtime; Flywheel backend actually selected (instancing vs indirect
vs off changes which embedding implementation backs `embedding.transforms`);
whether `onEntityJoinLevel` fired before the client sub-level existed;
whether client plot-chunk BE tickers run (client chunks live in the plot
container, not the vanilla chunk-cache storage — `ClientChunkCacheMixin`
intercept; no Sable hook ticks client plot BEs was found, so client controller
sync may rely solely on server `sendData`); GPU/driver Veil shader failures;
and the exact meaning of the user's "frozen" (riding-but-not-rotating vs
world-frozen vs invisible).

| Observation on client | Points to |
|---|---|
| Contraption blocks ride ship correctly, don't rotate/extend; F3+B hitbox / collision **does** rotate; ship's own shafts spin | **R1** — client controller-BE angle/pos sync frozen (server fine) |
| Blocks ride + rotate, but inner BE/actor visuals (drill, saw, harvester) frozen/missing | Child-visual split: Flywheel children inherit embedding, vanilla BER list doesn't use it — check Flywheel backend on/off; if the "drill" is a level-1 ship BE, it's **R4** |
| Contraption absent from ship entirely; bearing BE on ship spins; outline/interaction ghost at ship | **R2** (state-null fallback to plot coords) — test rejoin/chunk reload/new entity join on that plot; if it appears when anchor is screen-centre, **R3** culling |
| Contraption visible only at some camera angles | **R3** (±2 AABB culling) |
| Child ship departs with initial velocity, doesn't follow parent rotation | **R5** by design (sibling plot) |
| Child ship/contraption frozen in world, hitbox frozen too, works off-ship in a plain world | **R6** server ticking/loading — isolated profile without C2ME, and without/with `sable_interaction_fix`, distinguishes |
| Ship's own shafts/cogs also frozen/invisible; second ship present makes it worse; only one ship's parts render | **R4** level-1 embedding (Sim #1452 class) — test `/flywheel backend flywheel:off`, Sodium "Animate Only Visible Textures" off, and (separate profile) Sable 2.0.7 + Sodium ≥0.8.14-beta.3 per NEST-B version bounds |
| Everything fine in single-ship world, breaks after Nether/IP round trip | Client sub-level lifecycle/desync (NEST-B #1681/#1582 class), not pose math |

## Bottom line

Sable poses a nested Create contraption correctly *iff* (i) its Flywheel
embedding receives ship pose via the fragile per-plot `RENDER_POSES` registry
(R2) or the generic entity path (R3), **and** (ii) its client-side local pose
— driven by the ship-mounted controller BE, not by entity packets — keeps
advancing (R1). The most likely explanation for "rides the ship but doesn't
rotate/move" is R1; for "missing/ghost" it is R2/R3; for a second ship it is
R5 by design. Neither local mod suppresses transforms: the bridge only swaps
a buffer source, the fix mod's contraption mixins actively prevent the
server-side discard/stall (R6) that C2ME would otherwise cause.
