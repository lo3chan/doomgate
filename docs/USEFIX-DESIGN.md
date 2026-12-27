# Sable use-clip interaction fix — design (sable#1406 gap analysis)

Agent USEFIX-DESIGN (Muse), 2026-12-27. **Design only — no code written.**
Symptom (user-confirmed in testing ~1 month ago): right-click ("use") on blocks
mounted on Sable ships/contraptions does nothing, with `sable_interaction_fix-1.0.0`
installed. Upstream anchor: ryanhcode/sable#1406 (open).

## TL;DR verdict

- **Mechanism is client-side, in the `hitResult` clip — not server-side.** Vanilla
  use is driven entirely by `Minecraft.hitResult`, produced once per frame by
  `GameRenderer.pick(float)` → `Entity.pick(...)` → `Level.clip(...)`. Sable
  overwrites that clip (`BlockGetterMixin`, priority 1100) to also test sub-level
  plots and arbitrate main-vs-sub by distance. In the #1406 geometry the
  arbitration returns the **main-level** hit (grass/air), so the plot block's
  `useItemOn`/`useWithoutItem` is never reached — client-side prediction already
  consumes the click on the wrong block, and the packet (if any) carries the
  main-level pos.
- **The server use path is already plot-capable end-to-end** (packet carries plot
  `BlockPos` + relative hit location; reach gate patched by Sable itself and by
  the fix mod; block state/BE resolve through plot chunks). A server-only mixin
  cannot recover a hit the client never produced. §1.3 traces this.
- **Gap pinpoint:** no mixin in Sable or in `sable_interaction_fix` re-checks the
  result of `GameRenderer.pick` / `BlockGetter.clip`. The fix mod covers only
  downstream gates (server reach, destroy-sync, punch suppression) that sit
  *after* a correct plot hit exists. §2 maps every fix-mod mixin.
- **Chosen design (A):** new small both-sides jar `aeroscapes_sable_usefix` with **one
  client mixin**: `@Inject` at `RETURN` of `GameRenderer.pick(F)V`
  (priority 1500). If `mc.hitResult` is not already a plot block, it re-clips
  per intersecting sub-level in plot space (SableRaycastHelper pattern, no
  main-level arbitration) and substitutes the hit when the plot hit is nearer
  in projected space. Exact targets/pseudocode: §4.

## 0. Sources / versions actually inspected

| Artifact | How |
|---|---|
| Sable 2.0.7 source | `git archive mc1.21.1-2.0.7-neoforge` (`b3ce94b`) from `/tmp/opencode/sable-src` → `/tmp/opencode/sable207-src`. Working tree was at 2.0.6 (`ad8b4d3`); tag objects were present locally, no clone needed. `git diff 2.0.3..2.0.7` over all clip/punch/interaction paths below is **empty** — #1406 (reported on 2.0.3) is unchanged in 2.0.7. |
| Pack Sable jar | `stargate-lab/aeroscapes-server/mods/sable-neoforge-1.21.1-2.0.7.jar` (sha256 `3b06595f…`, differs from upstream `ab8727c5…` — the pack's priority hot-patch precedent, `player_standup/PlayerMixin`; clip priorities verified identical via `javap -v`, §4.4). |
| `sable_interaction_fix-1.0.0.jar` | CFR 0.152 (`stargate-lab/refs/tooling/cfr.jar`) — all 7 mixin classes decompiled (§2). `mixins.json`: `required=true`, `defaultRequire=1`, client section has only `ClientPunchFixMixin`; toml depends `sable [2.0.0,) AFTER BOTH`, no upper bound. |
| Vanilla 1.21.1 | NeoForge 21.1.248 sources jar (`vanilla-stargate/build/moddev/artifacts/neoforge-21.1.248-sources.jar`): `GameRenderer`, `Minecraft`, `MultiPlayerGameMode`, `ServerPlayerGameMode`, `ServerGamePacketListenerImpl`, `Player`, `Entity`, `FriendlyByteBuf`, `BlockGetter`. |
| Simulated 1.3.3 (nested jarjar in bundled Aero jar) | CFR: `PhysicsAssemblerBlock`, `PhysicsAssemblerGUIHandler`, `SimClickInteractions`. |
| Lithium-Aegis 1.0 (pack) | CFR `world.raycast.BlockGetterMixin` + boot `debug.log` mixin order (§1.4). |
| Sable Companion 1.6.0 (jarjar in Sable jar) | CFR `Pose3dc` transform semantics (§1.2). |
| #1406 | `gh issue view 1406 --repo ryanhcode/sable` (body + 1 comment; patch zip SHA in body). |

## 1. Mechanism trace

### 1.1 Client: how `hitResult` is (supposed to be) produced

Vanilla chain (1.21.1):

1. `GameRenderer.renderLevel` → `pick(float)` (`GameRenderer.java:798`): ranges
   from `player.blockInteractionRange()` / `entityInteractionRange()`, calls
   private `pick(Entity, double, double, float)` (`:813`), stores result in
   `Minecraft.hitResult` (`:805`).
2. Private pick: `entity.pick(d0, partialTick, false)` (`:817`) → `Entity.pick`
   (`Entity.java:1656`): `level.clip(new ClipContext(eye, eye+look*dist,
   Block.OUTLINE, Fluid.NONE, this))`.
3. Back in pick: block-vs-entity arbitration by `distanceToSqr` (`:818,831`),
   then `filterHitResult(hit, eye, blockInteractionRange)` (`:836`) converts
   out-of-range hits to `BlockHitResult.miss(...)` (location = hit location).

Sable's modifications to exactly this chain (`mixin/clip_overwrite/`):

- `GameRendererMixin` (default priority 1000): redirects `getEyePosition` in
  pick to `HELPER.getEyePositionInterpolated` (`:41-44` — projected main-world
  eye when the player tracks a sub-level), redirects the two `distanceToSqr`
  comparisons to `HELPER.distanceSquaredWithSubLevels` (`:36-39`, `:31-34`),
  and wraps the `pick(F)` call in `renderLevel` to push a pose supplier
  (`ClientSubLevel.renderPose(f)`) for the duration of the pick (`:46-53`).
- `EntityMixin` (clip_overwrite): same eye redirection inside `Entity.pick`.
- `camera_rotation/EntityMixin`: `calculateViewVector` return rotated by the
  tracked sub-level's orientation (pose-supplier aware).
- **`BlockGetterMixin` (`@Overwrite` on `BlockGetter.clip`, priority 1100)** —
  the core. Logic (`BlockGetterMixin.java:48-134`):
  - If `sable$doNotProject()`, vanilla clip.
  - If clip start/end lie inside a plot, project them out to main coords via
    `pose.transformPosition` (`:65-87`; new plain `ClipContext`, extension
    flags reset — fine, vanilla pick sets none).
  - Main result: `originalClip(self, ctx)` unless
    `sable$isIgnoreMainLevel()` (`:92-98`); `minDistance` = main hit distance.
  - For each sub-level from `HELPER.getAllIntersecting(level, bbox(from,to))`
    (`:101-102`): inverse-transform from/to into plot space
    (`pose.transformPositionInverse`, `:116-117`), **skip if the projected
    start is not inside that sub-level's plot** (`:119-120`), clip in plot
    space against `subLevel.getLevel()` (`:123-124`).
  - Arbitration (`:127`): sub hit replaces main iff
    `subDistance < minDistance || mainIsMiss`, sub distance measured in plot
    space from plot-space start (`:125`). Under a rigid pose (scale 1) this is
    the same ray parameter as the main distance — geometrically sound *when
    the candidate is enumerated and traversed*.
  - `originalClip` (`:137-154`) replicates vanilla `traverseBlocks` on the
    given `BlockGetter`. For the sub-clip that is the same `ClientLevel`
    object; `getBlockState(plotPos)` resolves to plot chunks via Sable's
    `ClientChunkCacheMixin` redirect.

### 1.2 The #1406 failure, precisely

Reporter diagnostic (#1406 body): normal hit `BlockPos{8,-60,3}` (main-level
air/ground) vs Sable-only hit (same clip with `sable$setIgnoreMainLevel(true)`)
`BlockPos{x=20481032, y=128, z=20481032}`, block `simulated:physics_assembler`,
BE present, `containingClient=true`. Their client-only patch (second clip with
ignore-main-level, then `SimClickInteractions.PHYSICS_ASSEMBLER_MANAGER.startHold`)
restored the hold-and-drag UI in-game. Commenter: *"literally everything else
(e.g crafting table, ladder, furnace, toolbox etc.) excluding the doors can't be
interacted with unless the physics object becomes a stationary non-physics
object"* — i.e. general `use`, not assembler-specific.

What this proves and does not prove:

- **Proven:** the plot hit *exists* under the same clip machinery when the
  main-level result is suppressed. Candidate enumeration, plot traversal and
  plot chunk resolution all work in that geometry. The failure is therefore
  **inside the main-vs-sub arbitration of `BlockGetterMixin.clip`
  (`:89-131`) when `ignoreMainLevel=false`** — either the sub candidate loses
  the distance comparison (`:127`) or is skipped (`:105` ignore-predicate —
  not set by vanilla pick; `:119` start-in-plot guard). Static analysis
  cannot distinguish those two sub-causes for every geometry (both are
  bypassed by the validated ignore-main-level clip, and §4's fix bypasses
  both by construction). Flagged honestly rather than guessed.
- **Not** a server problem (§1.3), **not** Lithium (§1.4), and **not** the
  reach gate (§2 — that gate is only evaluated after a packet arrives).
- Simulated side confirms the client gate: `PhysicsAssemblerBlock.useWithoutItem`
  (Simulated CFR `:116-131`) on the client calls
  `PHYSICS_ASSEMBLER_MANAGER.startHold(level, player, pos)` only when the
  client-side `performUseItemOn` resolves *the assembler's own block state* at
  the hit pos. With a main-level grass hit, `blockstate` is grass,
  `useWithoutItem` is grass's (PASS), the manager never starts, and (empty
  hand) no packet payload matters. Same for any block: wrong hit ⇒ wrong
  (or no) `useItemOn`/`useWithoutItem` dispatch on both sides.

Why punch/break *appear* to work in the pack while use does not: they share
`hitResult`, so they share the flaw — but their geometries differ (deck blocks
immediately below a standing player's eye usually win the arbitration, and the
fix mod's destroy-sync then makes breaking feel correct; §2). `use` on
deck-level/far-side blocks is where main-level grass/air wins. This is
consistent with the fix mod's existence (break-focused) and the user's report
(use broken ~1 month ago, break apparently serviceable).

Punch-specific paths (for completeness, Q1 "paths the existing fix hooks"):

- Client: `punching/MultiPlayerGameModeMixin` injects `startDestroyBlock` HEAD
  → `ClientSubLevelPunchHelper.clientTryPunch(mc.hitResult, …)` (`:25-28`);
  `punching/MinecraftMixin` (paddle items) does its **own**
  `getPlayerPOVHitResult` clip (`ItemInvoker`) and punches if fluid. Neither
  re-derives a sub-level hit for use.
- `ClientSubLevelPunchHelper.clientTryPunch` (`network/client/…:20-68`) takes
  the hitResult as given, resolves `getContaining(level, hitLocation)`, and
  sends `ServerboundPunchSubLevelPacket(punchedBlock, localPos, dir)`. Server
  handler applies impulse via Rapier (`ServerboundPunchSubLevelPacket.handle`).
  Punching therefore inherits whatever hitResult contains; it has no
  independent correct raycast.
- Server break: `ServerPlayerGameMode.handleBlockBreakAction` reach gate is
  `player.canInteractWithBlock(pos, 1.0)` (`ServerPlayerGameMode.java:143`) —
  the gate the fix mod and Sable both patch (§2). There is no server raycast
  for break either; the packet pos is trusted subject to that gate.

Create-specific raycasts (`RaycastHelperMixin` → `SableRaycastHelper.
rayCastUntilWithSublevels`, neoforge `mixinhelper/.../raycasts/
SableRaycastHelper.java:26-55`) already do per-sublevel inverse-transform
traversal with **no start-in-plot guard** — the pattern §4 reuses. But they
are predicate-based (Create `RaycastHelper`, used by deployers/cranks/etc.),
start from raw `player.getEyePosition()`, and cannot produce a vanilla
`BlockHitResult` for `mc.hitResult`. Residual: interactions whose *internal*
logic re-raycasts via Create helpers from raw eye may still misbehave
(Simulated#1276 class) — out of scope for this fix, noted in §6.

### 1.3 Server: use path traced — plot-capable, no raycast, no gap

1. Client `Minecraft.startUseItem` (`Minecraft.java:1712`) switches on
   `hitResult` type (`:1732`); BLOCK → `gameMode.useItemOn(player, hand,
   blockHitResult)` (`:1754-1756`).
2. Client `MultiPlayerGameMode.useItemOn` (`MultiPlayerGameMode.java:300`):
   world-border check on `result.getBlockPos()` (`:302`, FAIL before any
   packet), else `startPrediction` → `performUseItemOn` (`:314+`): fires
   NeoForge `RightClickBlock` event, resolves `level.getBlockState(blockpos)`
   (plot-resolved client-side), calls `blockstate.useItemOn` /
   `useWithoutItem` for prediction (assembler `startHold` happens here).
   Packet: `ServerboundUseItemOnPacket(hand, result, sequence)` — wire format
   writes pos + direction + **float(location − pos)** (`FriendlyByteBuf.java:731-739`),
   so plot coords serialize correctly (relative floats are small).
3. Server `ServerGamePacketListenerImpl.handleUseItemOn` (`:1123`): gates in
   order — `canInteractWithBlock(blockpos, 1.0)` (`:1133`); cursor sanity
   `|hitLoc − center(pos)| < 1.0000001` per component (`:1134-1137`);
   `blockpos.getY() < maxBuildHeight`; `serverlevel.mayInteract(player,
   blockpos)` (`ServerLevel.java:806`: spawn-protection +
   `getWorldBorder().isWithinBounds(pos)`).
4. `ServerPlayerGameMode.useItemOn` (`:340`): `level.getBlockState(blockpos)`
   (plot-resolved server-side via Sable's chunk-cache mixins) → event →
   `blockstate.useItemOn`, else on `PASS_TO_DEFAULT_BLOCK_INTERACTION` +
   main hand → `blockstate.useWithoutItem` (`:366-374`) → else item `useOn`.
   **No raycast exists server-side in the use path** — by vanilla design the
   server trusts the client's pos subject to the gates above.

Gate audit for plot pos `x,z ≈ 20,480,000…` (plot grid: `DEFAULT_ORIGIN=10000`
plots, plot side `2^7` chunks = 2048 blocks, grid side `2^7`=128 plots —
`SubLevelContainer.java:36-44`):

- Reach (`canInteractWithBlock`): covered twice (§2). Vanilla body is
  `AABB(pos).distanceToSqr(eye) < (range+slop)²` (`Player.java:2293`) — false
  for a main-level eye vs plot pos; Sable's `interaction_distance.PlayerMixin`
  (`:32-44`) inverse-transforms the eye into plot space and returns true when
  close; fix mod's version projects the pos out instead. Both only ever
  *upgrade* to true.
- Cursor sanity: plot hit location minus plot center is by construction
  within ±1 per component (face point) — passes.
- World border: default border half-size 29,999,984; furthest default-grid
  plot corner `(10000+127)·2048 ≈ 20,740,096 < 29,999,984` — passes on both
  client (`MultiPlayerGameMode:302`) and server (`mayInteract`). (Grid
  geometry is config-dependent in principle; default is safe — §6 risk.)
- Build height: plot Y is the ship's normal Y range — passes.

**Conclusion: if the packet arrived with the plot pos, use would work today.**
The packet arrives with the main pos (or the click is consumed client-side on
the main block and never targets the plot block). Hence client-side fix;
server-only design (B) is insufficient, not merely inferior (§4.3).

### 1.4 Ruled out: Lithium-Aegis clip overwrite

Pack has `Lithium-Aegis-1.21.1-1.0.jar` with `world.raycast.BlockGetterMixin`
— a `@Overwrite` of `BlockGetter.clip` (CFR-verified, default priority 1000,
`mixin.world.raycast=true` by default, no pack config override found).
Sable's overwrite is priority **1100** with the source comment *"priority is
currently higher simply to take priority over lithium"* (`BlockGetterMixin.java:33-35`).
Boot evidence (`/tmp/opencode/aero-boot/logs/debug.log:13128-13129`): Lithium's
mixin mixes first, then Sable's `clip_overwrite.BlockGetterMixin` mixes into
`BlockGetter` — Sable's overwrite wins; no conflict warning for `clip` (only
an unrelated `getTemperature` conflict at `:14161`). The packaged 2.0.7 jar
retains priority 1100 (`javap -v`). Lithium is therefore not the cause here —
but §4's design deliberately does not depend on who wins that fight (it
traverses plot space directly, §4.2).

## 2. Existing fix-mod coverage map (`sable_interaction_fix-1.0.0`, CFR)

`mixins.json`: `required=true`, `defaultRequire=1`, `client=[client.ClientPunchFixMixin]`,
common = the other five (+ `ControlledContraptionEntityMixin`). All handlers
below verified by decompilation; priorities from `@Mixin` annotations.

| Class (priority) | Target class + method | What it changes | Relevance to use-gap |
|---|---|---|---|
| `PlayerInteractionFixMixin` (500) | `Player.canInteractWithBlock(BlockPos,double)` HEAD inject; `canInteractWithEntity(AABB,double)` HEAD inject | If pos/AABB-center is in a plot (`HELPER.getContaining`), compares eye to `projectOutOfSubLevel(center)`; sets return `true` when within `range+slop`. Uses raw `getEyePosition()` (no interpolation/projection); on-ship server case falls through to vanilla (which then sees plot eye vs plot pos — true). Never sets false. | Covers the **server reach gate** for both use (`handleUseItemOn:1133`) and break (`handleBlockBreakAction:143`) — but only *after* a packet with plot pos arrives. Duplicates Sable's own `interaction_distance.PlayerMixin` (default priority) which inverse-transforms the eye (`PlayerMixin.java:32-44`). Downstream of the gap. |
| `ServerPlayerGameModeMixin` (500) | `ServerPlayerGameMode.destroyAndAck(BlockPos,int,String)` TAIL inject; `destroyBlock(BlockPos)` RETURN inject | After a successful destroy of a plot pos, sends `ClientboundBlockUpdatePacket` to the breaker + all `ServerSubLevel.getTrackingPlayers()`. Destroy-sync only. | No `useItemOn` hook at all. Break-path cosmetic sync (C2ME may drop the vanilla resync). Downstream. |
| `client.ClientPunchFixMixin` (500, client) | `ClientSubLevelPunchHelper.clientTryPunch(BlockHitResult,Level,boolean)` HEAD inject | Cancels the punch impulse packet when sneaking, or holding `DiggerItem`/`ShearsItem`, or a tool `isCorrectToolForDrops`/`getDestroySpeed>1` for the hit block — so real mining isn't double-handled as a shove. | Punch-only suppression; consumes no hitResult correction. Client. Downstream. |
| `ChunkMapSubLevelCompatMixin` (1500) | `ChunkMap.getVisibleChunkIfPresent(long)`, `getUpdatingChunkIfPresent(long)` HEAD injects | Returns Sable `PlotChunkHolder` for in-bounds plot chunks (C2ME chunk-system compat). | Chunk visibility/ticking for plot chunks under C2ME. Orthogonal to clip. |
| `PlotChunkHolderMixin` (remap=false) | `PlotChunkHolder.<init>` RETURN; `blockChanged(BlockPos)` TAIL | Forces C2ME `WorldChunkExtension.c2me$setBlockTicking(true)`; swallowed try/catch. | Plot BE/block ticking under C2ME (cf. C2ME#74 bandaid). Orthogonal. |
| `SubLevelChunkTickingMixin` (1500) | `LevelChunk.isTicking(BlockPos)` `@WrapMethod`; `LevelChunk.setLoaded(boolean)` RETURN | Plot chunks always ticking (+ C2ME duck force). | Same. Orthogonal. |
| `ControlledContraptionEntityMixin` (1100) | `ControlledContraptionEntity.tickContraption` wraps of `discard()`/`Level.isLoaded`; `getController` wraps of `isLoaded`/`getBlockEntity` | Plot-chunk existence/BE for in-plot `controllerPos`; suppresses premature `discard()`. | Keeps ship-mounted Create contraptions ticking on server. Orthogonal to player use raycast. |

**Exact uncovered gap:** nothing in the fix mod (or in Sable, §1.2) touches
`GameRenderer.pick`, `Minecraft.hitResult`, `BlockGetter.clip`,
client `MultiPlayerGameMode.useItemOn`, `Minecraft.startUseItem`, or server
`handleUseItemOn`/`ServerPlayerGameMode.useItemOn`. The mod's own toml
description ("block breaking, mining cooldown lockouts, and interaction reach
calculation") matches its coverage: reach *calculation* (canInteract) yes;
reach *targeting* (which block the ray selects) no. `defaultRequire=1` +
successful boots ⇒ its targets exist on 2.0.6/2.0.7; the gap is absence of a
hook, not a failed apply.

## 3. Sable APIs available for the fix (2.0.7, file:line)

- `Sable.HELPER.getContaining(level, …)` — overloads for chunk/section/
  `BlockPos`/`Position`/`Vector3dc`/entity/BE (`ActiveSableCompanion.java:67-120`);
  plot lookup by chunk coords (`container.getPlot(x,z)`).
- `HELPER.getAllIntersecting(level, BoundingBox3dc)` (`:50-65`): server →
  `SubLevelPhysicsSystem.queryIntersecting` (ticket manager); client →
  `SubLevelContainer.queryIntersecting` (`SubLevelContainer.java:507`):
  filters `allSubLevels` by `subLevel.boundingBox()` (pose-transformed plot
  bounds, `SubLevel.java:126-134,167-169`; updated on tick,
  `ClientSubLevel.java:134,147`).
- `HELPER.projectOutOfSubLevel(level, pos)` (`:171-205`) and
  `distanceSquaredWithSubLevels(level, a, b)` (`:273+`) — both project each
  point out of its containing plot first; the correct cross-space distance
  for arbitration (Sable's own pick redirects already use it).
- `HELPER.getEyePositionInterpolated(entity, partialTick)` (`:469-487`) —
  projected eye when tracking/vehicled on a client sub-level, else raw eye;
  exactly what pick uses.
- `HELPER.runIncludingSubLevels(...)` (`:207+`) — origin-point variant
  (try origin, try projected, try each intersecting sub-level inverse);
  usable for pos→plot resolution but not a raycast.
- `Pose3dc.transformPosition / transformPositionInverse` (Companion 1.6.0,
  CFR): `R·(p − rotationPoint)·scale + position` and inverse
  (`Pose3dc.java:42-61` in companion-src decompile). Rigid at scale 1.
- `ClipContextExtension` (`mixinterface/clip_overwrite/ClipContextExtension.java:8-23`;
  impl `ClipContextMixin.java:13-63`): `sable$setIgnoreMainLevel(true)` →
  `BlockGetterMixin.java:92-94` skips the main clip (reporter's validated
  path); `sable$setDoNotProject(true)`; `sable$setIgnoredSubLevel` /
  `sable$setSubLevelIgnoring(pred)` used by camera zoom (`CameraMixin.java:106`).
- `LevelPoseProviderExtension` (`sable$getPose(subLevel)`, push/pop on
  `ClientLevel` — `ClientLevelMixin.java` clip_overwrite): during
  `GameRenderer.pick` the top of stack is `renderPose(f)`; outside pick it is
  `logicalPose`. Any fix code running inside pick inherits render-pose
  consistency for free.
- `SableRaycastHelper.rayCastUntilWithSublevels(level, start, end, predicate)`
  (neoforge mixinhelper, §1.2) — precedent pattern: main trace + per-sublevel
  inverse traces, nearest wins, **no start-in-plot guard**.
- `SubLevelContainer.inBounds/getChunk/getChunkHolder` (used by fix mod) and
  `SubLevel.boundingBox()/logicalPose()/lastPose()` — server/common utilities.
- Render-side analog **not** usable for interaction: `ContraptionVisualMixin`
  (neoforge `compatibility/create/contraptions/…:58`) applies
  `renderPose` to Flywheel embeddings — pose *application* for drawing.
  The interaction analog is the `clip_overwrite` package above
  (`GameRendererMixin` pose supplier + `BlockGetterMixin`), which is where
  §4 hooks.

## 4. Chosen design

### 4.1 Decision: (A) new small both-sides mod, one client mixin

New jar `aeroscapes_sable_usefix` (mod id `aeroscapes_sable_usefix`, per
`docs/OWNMOD-LAYOUT.md` §5), distributed in the pack's
both-sides `mods/` (AutoModpack sync precedent: `sable_interaction_fix` lives
there). **Effective code is a single client mixin**; no server mixin in v1
(§1.3 proves none is needed; adding one would be risk without benefit).
Removable by deleting one jar; survives Sable bumps as long as the public
`GameRenderer.pick(F)V` + Sable helper APIs exist (compile-time linked).

### 4.2 Exact target and algorithm

**Target:** `net.minecraft.client.renderer.GameRenderer#pick(F)V` (public,
`GameRenderer.java:798`), `@Inject(method="pick", at=@At("RETURN"))`,
client section only, `defaultRequire=1`, mixin priority **1500**.

Why this target:

- `pick(F)V` sets `Minecraft.hitResult` as its last act; a RETURN inject sees
  the final vanilla+Sable result and can substitute before any consumer
  (outline, `startUseItem`, break/punch, assembler manager) reads it that
  frame. One hook fixes use + break + punch targeting simultaneously.
- It executes *inside* Sable's `renderLevel` pose-supplier wrap
  (`GameRendererMixin.java:46-53` pops only after `pick(F)` returns), so
  `LevelPoseProviderExtension.sable$getPose` yields `renderPose(f)` —
  consistent with the eye/look Sable used.
- Versus `@WrapMethod` on private `pick(Entity,DDF)HitResult`: private
  descriptor is more fragile across MC patches and its ordering vs Sable's
  redirects inside the method is murkier. Versus `@ModifyReturnValue` on
  `BlockGetter.clip`: clip is called from everywhere (AI, explosions,
  particles) — a global return-modifier doing a second raycast per clip is
  a perf/reentrancy hazard; pick is once per frame. Versus hooking
  `Minecraft.startUseItem` HEAD: fixes only use, not outline/break, and the
  assembler manager also reads `hitResult` on tick.

Priority rationale: Sable's `clip_overwrite.GameRendererMixin` is priority
1000 (default, `javap`-verified in pack jar); fix-mod precedents use 1500 for
"must run after Sable" (`ChunkMapSubLevelCompatMixin`, `SubLevelChunkTickingMixin`)
and 1100 (same as Sable clip / `ControlledContraptionEntityMixin`). 1500 puts
this hook after Sable's pick-internal redirects under any ordering
interpretation; functionally the RETURN inject is order-insensitive vs those
redirects (they happen inside the wrapped call). No fix-mod mixin targets
`GameRenderer`, so no fix-mod interaction.

**Algorithm** (handler sketch; `mc = Minecraft.getInstance()`):

```
onPickReturn(float partialTick):
  if mc.level==null or mc.player==null: return
  HitResult orig = mc.hitResult
  if orig instanceof BlockHitResult bhr and HELPER.getContaining(mc.level, bhr.getBlockPos()) != null: return  // already plot: Sable clip won
  if orig is EntityHitResult: return                                       // never override entity targeting
  Entity cam = mc.getCameraEntity(); if cam==null: return
  double blockRange = mc.player.blockInteractionRange()                   // mirrors pick(F) :802
  Vec3 eye  = HELPER.getEyePositionInterpolated(cam, partialTick)         // mirrors pick redirect
  Vec3 look = cam.getViewVector(partialTick)
  Vec3 end  = eye.add(look.scale(blockRange))
  best = (orig instanceof BlockHitResult) ? orig : null                    // MISS-converted hits carry location; treat distance of miss point below
  bestD2 = (orig != null) ? HELPER.distanceSquaredWithSubLevels(level, orig.getLocation(), eye) : INF
  if orig==null or orig.getType()==MISS: bestD2 = blockRange*blockRange   // any in-range plot hit beats a miss
  for sub in HELPER.getAllIntersecting(mc.level, new BoundingBox3d(eye, end)):
     pose = (level instanceof LevelPoseProviderExtension e) ? e.sable$getPose(sub) : sub.logicalPose()
     pf = pose.transformPositionInverse(eye); pt = pose.transformPositionInverse(end)
     ctx = new ClipContext(pf, pt, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, cam)
     hit = traversePlot(level, ctx)        // replicate BlockGetterMixin.originalClip :137-154 verbatim (BlockGetter.traverseBlocks is public static)
     if hit.getType() != BLOCK: continue
     d2 = HELPER.distanceSquaredWithSubLevels(mc.level, hit.getLocation(), eye)
     if d2 < bestD2 and d2 <= blockRange*blockRange: best = hit; bestD2 = d2
  if best != orig: mc.hitResult = best
```

Notes / invariants:

- `traversePlot` uses `level.getBlockState(plotPos)` on the same `ClientLevel`
  (plot-resolved by Sable's chunk-cache mixin) and `clipWithInteractionOverride`
  — identical factory to Sable's `originalClip`, minus main-level arbitration
  and minus the `:119` start-in-plot guard (the two suspect sub-causes, §1.2).
  Cross-check in testing: also run the reporter's
  `sable$setIgnoreMainLevel(true)` clip behind a debug flag; results must
  agree on the repro geometry.
- `mc.hitResult` is a public field (`Minecraft.java:355`) — direct assignment,
  no accessor mixin needed.
- Packet safety: substituted hit has plot pos + plot face location ⇒ wire
  relative floats small (§1.3.2), cursor-sanity passes (§1.3.3), client
  `performUseItemOn` resolves plot block state ⇒ assembler `startHold` and
  GUI blocks dispatch correctly; server gates pass (§1.3.3).
- Perf: fast-paths (already-plot hit, entity hit, no intersecting sub-level)
  bound the extra work; `getAllIntersecting` client-side is a list filter
  over loaded sub-levels (Sable's clip already pays it per clip call).

**Failure mode if target missing:** `defaultRequire=1` (fix-mod precedent) ⇒
loud boot crash (`InvalidMixinException`) rather than silent no-op. Acceptable
because the pack pins MC 1.21.1 / Sable 2.0.7; toml pins
`sable [2.0.7,2.1.0) AFTER BOTH`, `minecraft [1.21.1]`,
`neoforge [21.1.228,)`. A Sable/MC bump that changes `pick(F)V` or removes
`ClipContextExtension`/HELPER APIs fails at build (compile link) or boot
(require), never silently at runtime in-game.

### 4.3 Alternatives rejected

- **(B) Server-only mixin** (`handleUseItemOn` / `ServerPlayerGameMode.useItemOn`):
  insufficient by construction — the server never raycasts use (§1.3.4) and
  cannot reconstruct the intended plot block from a main-level pos + cursor
  floats. Would only help a hypothetical future gate failure; §1.3 shows all
  gates already pass for plot pos. Revisit only if in-game testing (§5.3)
  shows packets arriving with plot pos yet use still dropped — then suspect
  order is documented in §6.
- **(C) Patch the Sable jar directly:** precedent exists (pack 2.0.7 differs
  from upstream; ASM priority patch in `/tmp/opencode/aero-inspect/`).
  Editing `BlockGetterMixin.clip` arbitration/guard in-place avoids a new
  mod, but: bytecode/CFR-recompile surgery on the most safety-critical class
  in the stack, redo required on every Sable bump, breaks upstream sha
  parity for support reports, and a logic fix (not just priority) can't be
  done with the existing priority-patch tooling. (A) is additive, revertible
  by jar deletion, and survives bumps that keep public APIs.
- **(D) Extend `sable_interaction_fix` jar:** no source for that mod exists
  in this workspace (jar-only in pack `mods/`; decompiled §2). Adding a new
  mixin class + `mixins.json` edit to a source-less binary is the worst of
  (C) — same fragility, on an artifact whose provenance we don't control.
  (A) preferred; if the fix-mod source repo is located on the host, folding
  this one mixin into it as a module is a packaging detail, not a design
  change (§5.1).

### 4.4 Mixin-priority evidence (pack jars, `javap -v`)

| Mixin | Priority |
|---|---|
| Sable `clip_overwrite.BlockGetterMixin` | 1100 (explicit; beats Lithium-Aegis raycast @Overwrite default 1000, §1.4) |
| Sable `clip_overwrite.GameRendererMixin`, `punching.*`, `interaction_distance.PlayerMixin`, `clip_overwrite.ClientLevelMixin` | 1000 (default, no priority element) |
| Fix mod: `PlayerInteractionFixMixin`, `ServerPlayerGameModeMixin`, `client.ClientPunchFixMixin` | 500 |
| Fix mod: `ControlledContraptionEntityMixin` | 1100 |
| Fix mod: `ChunkMapSubLevelCompatMixin`, `SubLevelChunkTickingMixin` | 1500 |
| **This design: `GameRendererPickFixMixin`** | **1500** (after Sable 1000; no collision with fix-mod targets) |

## 5. Build + test plan

### 5.1 Module placement

Finding (corroborated by the parallel inventory `docs/OWNMOD-LAYOUT.md`,
commit `f4e0257`): **no sources exist in this workspace** for
`aeroscapes_tweaks`, `aero_cam_sync`, or `sable_interaction_fix` — all
jar-only in the pack deployment snapshot
`stargate-lab/aeroscapes-server/mods/` (`git log --all -- '*.java'` empty
there; packages `com.booncraft.aeroscapes_tweaks…`, `com.playsi.aero_cam_sync…`,
`dev.antigravity.sablefix…`). The only source-present own mod locally is
`doomgate` (`vanilla-stargate/`, ModDevGradle 2.0.106, NeoForge 21.1.248,
MC 1.21.1, Parchment 2024.07.28, Java 21). Adopting `OWNMOD-LAYOUT.md` §5's
placement verbatim (standalone project + `dev.antigravity.*` convention of
the adjacent fix mod, jar copied into pack `mods/` only, LFS-committed):

```
stargate-lab/aeroscapes_sable_usefix/          # standalone Gradle project, sibling to aeroscapes-server (NOT inside the pack)
  build.gradle / settings.gradle / gradle.properties / gradlew   # copied from vanilla-stargate; strip doomgate/IP/SJ deps
  src/main/java/dev/antigravity/sableusefix/SableUseFixMod.java   # @Mod stub + log line (fix-mod precedent)
  src/main/java/dev/antigravity/sableusefix/mixin/client/GameRendererPickFixMixin.java  # §4.2, priority 1500
  src/main/java/dev/antigravity/sableusefix/mixin/client/SubLevelClipProbe.java         # §4.2 traverse + debug cross-check (package-private util)
  src/main/resources/aeroscapes_sable_usefix.mixins.json   # required=true, defaultRequire=1, JAVA_21, client:[...GameRendererPickFixMixin]
  src/main/resources/META-INF/neoforge.mods.toml  # mod_id=aeroscapes_sable_usefix; deps sable [2.0.7,2.1.0) AFTER BOTH (tighter than fixmod's [2.0.0,) — §4.2 APIs), neoforge [21.1.228,), minecraft [1.21.1]
```

Conventions from `OWNMOD-LAYOUT.md` §3: package `dev.antigravity.sableusefix`
(mixins under `.mixin`, client under `.mixin.client`); single-CRLF manifest
(fixmod's CRLFCRLF trips Mods Optimizer); `<modId>.mixins.json` naming.
Compile dep: `compileOnly`/`localRuntime` against pack
`mods/sable-neoforge-1.21.1-2.0.7.jar`.

Ship: built jar → `stargate-lab/aeroscapes-server/mods/aeroscapes_sable_usefix-1.0.0.jar`
only (`*.jar` already LFS via `.gitattributes`; AutoModpack
`syncedFiles: ["/mods/*.jar"]` syncs it to clients — same channel as
`sable_interaction_fix`). Do **not** copy to `client/mods/` (the
`aeroscapes_tweaks` duplicate there is the anomaly, not the pattern; a
`mods/`-only both-sides jar is the complete distribution).

### 5.2 Automated checks

1. **Build:** `./gradlew build` in the new module; verify jar contains only
   the two classes + configs; `javap` the mixin descriptor against
   `GameRenderer.pick(F)V` in the 1.21.1 client jar.
2. **Compat scan (CLIENTFIX precedent):** `stargate-lab/aeroscapes-server/tools/check_mod_compat.py`
   over SERVER + CLIENT sets with the new jar present — expect 0 incompat /
   0 missing; confirm classifier treats it as BOTH (client mixin, server-loadable jar).
3. **Dedicated-server boot:** existing aero-boot harness (`/tmp/opencode/aero-boot`):
   jar in `mods/` must boot clean (client mixin skipped on server; grep log
   for `aeroscapes_sable_usefix` mixin errors / `defaultRequire` failures).
4. **Client Xvfb boot (CLIENTFIX precedent):** `/tmp/opencode/aero-client-verify/launch.sh`
   under Xvfb with jar in the client `game/mods`: grep `debug.log` for
   `Mixing …GameRendererPickFixMixin… into net.minecraft.client.renderer.GameRenderer`
   and zero `InvalidMixinException`. This proves apply, not behavior.
5. **GameTest: limited value, do not oversell.** The harness
   (`docs/GAMETEST-HARNESS.md`: `runGameTestServer`, `@GameTestHolder`) is
   server-only and cannot exercise client `pick`. A server GameTest *can*
   prove the downstream half: assemble a plot block via Sable's assembly API
   in-test and assert `level.getBlockState(plotPos)` + BE resolve, and (if a
   player instance can be obtained safely) `canInteractWithBlock(plotPos)`
   from a main-level eye returns true. **Mock-player caveat (pack precedent):**
   synthetic GameTest players crash IP mixins headlessly
   (`docs/TESTING.md:114`; pig-proxy substitution in
   `FallbackTravelGameTests`, `docs/REVIEW-teleporter.md:69`) — driving
   `ServerPlayerGameMode.useItemOn` with a mock/FakePlayer in this pack is
   expected to hit that class of failure, not a use-fix failure. Recommend:
   GameTest only for the block-resolution assertion; end-to-end use proven
   manually (5.3). Sable's own `game_test` mixins (structure bounds ∩ plots)
   exist server-side if assembly-in-test is attempted.

### 5.3 Manual in-game verification (user / host XE2 step)

World: grounded ship (assembled, stationary) carrying: Physics Assembler,
door, furnace, crafting table, chest/toolbox — the #1406 commenter's list.
For each, two stances: (i) standing on main ground beside the ship,
(ii) standing on the ship deck. Empty hand, then with item in hand; sneak
variant for door/furnace.

- [ ] F3 crosshair target over each ship block shows the block (outline on
      the ship block, not grass/air beneath) — plot `BlockPos` ≈ 20.48M in debug.
- [ ] Right-click assembler (empty hand, hold): drag UI appears; disassembly works.
- [ ] Right-click furnace/crafting table/chest: GUI opens. Door opens/closes.
- [ ] Right-click with a block/item on a ship block: item use/placement
      targets the ship (no ghost placement on main grass behind ship).
- [ ] Regression: punch/break ship blocks still works (no double-shove —
      fix-mod `ClientPunchFixMixin` interplay), break syncs to other tracking
      players, ship still punches/pushes from off-ship.
- [ ] Regression: aiming at main-level blocks near the ship still targets
      them (no false plot substitution when plot hit is farther); aiming at
      sky/mobs unchanged; seated-onship interactions unchanged (Sim#1215 is
      upstream, not this fix's promise).
- [ ] Debug cross-check (dev build flag): manual-loop hit == ignore-main-level
      clip hit on the repro geometry (§4.2 note).

## 6. Risks and residuals

- **Exact sub-cause within Sable's arbitration unresolved** (distance-loss vs
  `:119` guard-skip, §1.2). Mitigated by construction: §4.2 bypasses both.
  If in-game testing shows the manual loop also missing hits in some
  geometry, debug discriminator: log candidate enumeration
  (`getAllIntersecting` result), guard outcome, and both distances.
- **Perf:** one extra guarded clip per frame in the worst case (aiming at
  main blocks with a ship intersecting the ray bounds). Bounded by
  `getAllIntersecting` emptiness; Sable already enumerates per clip.
  Watch client FPS near many-ship areas.
- **Create-internal raycasts** (`RaycastHelper` from raw eye, §1.2) are not
  fixed by a `hitResult` substitution — hand-crank/wrench-class issues
  (Simulated#1276) may persist independently. Separate follow-up if reported.
- **Seated players** (Simulated#1215): vehicle-relative eye/look is handled
  for sub-level vehicles by `getEyePositionInterpolated`, but seated-on-
  contraption orientations are upstream-flaky; not promised fixed.
- **World-border assumption:** §1.3 gate math uses default grid (128 plots/
  side from origin 10000 ⇒ max ≈20.74M < 29,999,984). A config enlarging
  `logSideLength` beyond ~14 (16384 plots ⇒ >54M) would put plots outside
  the vanilla border and *both* client use and server `mayInteract` would
  (correctly per vanilla mechanics) refuse — that would need a different,
  border-aware fix and is out of scope.
- **Version pinning:** loud failure (`defaultRequire=1`) on MC/Sable bump is
  intentional (§4.2). On the next Sable bump, re-verify: `pick(F)V` signature,
  `HELPER` API names, `ClipContextExtension`, and re-run §5.2.2–5.2.4 before
  shipping. Sable 2.0.8+ may also fix #1406 upstream — check before porting.
- **Trust model unchanged:** vanilla use already trusts client pos subject to
  server reach/cursor/border gates; this fix only makes the honest client
  send the plot pos it is aiming at. No new server trust surface.
- **LevelAccelerator / C2ME stalls (#1160/#1272), disassembly races (#571):**
  orthogonal upstream issues (block-change neighbour sampling, deployer
  races) — this fix neither causes nor cures them; `AERONAUTICS-C2ME-UPSTREAM.md`
  remains the tracker for those.

## Evidence index (primary citations)

Sable 2.0.7 (`common/src/main/java/dev/ryanhcode/sable/…` unless noted):
`mixin/clip_overwrite/BlockGetterMixin.java:33-35,48,65-98,101-131,137-154`;
`mixin/clip_overwrite/GameRendererMixin.java:31-53`;
`mixin/clip_overwrite/ClipContextMixin.java:50-57`;
`mixinterface/clip_overwrite/ClipContextExtension.java:17`;
`mixin/interaction_distance/PlayerMixin.java:32-58`;
`ActiveSableCompanion.java:50-65,67-120,171-205,273-287,469-487`;
`network/client/ClientSubLevelPunchHelper.java:20-68`;
`mixin/punching/{MinecraftMixin,MultiPlayerGameModeMixin}.java`;
`network/packets/tcp/ServerboundPunchSubLevelPacket.java` (handle);
`api/sublevel/SubLevelContainer.java:36-44,507`;
`neoforge/…/mixinhelper/compatibility/create/raycasts/SableRaycastHelper.java:26-55`;
`neoforge/…/mixin/compatibility/create/big_outlines_interaction/BigOutlinesMixin.java:25`;
`api/SubLevelAssemblyHelper.java:69-137` (plot-center placement);
`sublevel/SubLevel.java:126-169`; `sublevel/ClientSubLevel.java:134,147`.
Vanilla 1.21.1 (NeoForge 21.1.248 sources): `client/renderer/GameRenderer.java:798-843`;
`client/Minecraft.java:355,1712-1770`; `client/multiplayer/MultiPlayerGameMode.java:300-360`;
`server/network/ServerGamePacketListenerImpl.java:1123-1150`;
`server/level/ServerPlayerGameMode.java:143,340-380`;
`world/entity/player/Player.java:2293-2296`; `world/entity/Entity.java:1656-1661`;
`network/FriendlyByteBuf.java:711-741`; `server/level/ServerLevel.java:806-808`.
Pack artifacts: `sable_interaction_fix-1.0.0.jar` (CFR, §2); Lithium-Aegis
`world.raycast.BlockGetterMixin` (CFR) + `aero-boot/logs/debug.log:13128-13129`;
Simulated `PhysicsAssemblerBlock.java:116-131` (CFR). Upstream: sable#1406
body+comment via `gh`.
