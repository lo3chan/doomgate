# USEFIX-EVIDENCE review — commit d5904c5

Independent verification date: 2026-12-27. Reviewer: Flash (cross-family; evidence authored by Hy4.1).

## Verdict

**PASS** — every load-bearing claim in `USEFIX-EVIDENCE.md` reproduced independently against GitHub API/`gh` and the materialized jars. No factual overstatement found; minor caveats noted below.

## 1. Upstream issues

- **ryanhcode/sable#1406:** `OPEN`, createdAt `2026-07-27T18:46:26Z`, `closedAt: null`, `labels: []`, `closedByPullRequestsReferences: []`. Root-cause sentence is **verbatim**: "The normal Minecraft hit result points at main-level air or grass underneath the Sable sub-level, so `PhysicsAssemblerBlock.useWithoutItem` is never reached." Versions match exactly (MC 1.21.1, NF 21.1.240, Create 6.0.10, Aero/Simulated 1.3.0, Sable 2.0.3, Java 21). Patch authorship/SHA-256 quote matches body. Single comment (AstroShotRacing, association NONE, 2026-08-23) matches; no maintainer reply, no linked PR.
- **Creators-of-Aeronautics/Simulated-Project#1483** (doc shorthand "Simulated#1483"): `OPEN`, `type: bug` + `wrong repo: sable`, created `2026-11-27T15:20:28Z`, 0 comments, reporter AlkSur. Stack quoted verbatim: `RapierPhysicsPipeline.assertBodyValid(RapierPhysicsPipeline.java:578)` → `applyImpulse(RapierPhysicsPipeline.java:452)` → `ServerboundPunchSubLevelPacket.handle(ServerboundPunchSubLevelPacket.java:147)`. Class names exist in the Sable 2.0.7 jar (`dev/ryanhcode/sable/network/packets/tcp/ServerboundPunchSubLevelPacket.class`); line numbers cannot be verified without Rapier source (doc quotes the issue, does not assert independent verification — acceptable).

## 2. Sable 2.0.7 changelog

Modrinth `2.0.7+mc1.21.1` changelog and GitHub release `mc1.21.1-2.0.7-neoforge` body are identical to the doc quote (Veil 4.6.0, entity↔sub-level collision, storage edge cases, stickers, plot chunk attachments, Fabric unloading events, Jade). Grep for clip/raycast/use/punch: **none present**. 2.0.6 changelog also matches the doc (Strider/fluid entity + Fabric networking mixin tweak). Verdict: **no upstream fix claimed in 2.0.7**.

## 3. `sable_interaction_fix-1.0.0.jar` spot-check

SHA-256 `1fff568218fcc661e0a3e5262068ce03e754a645ac893e1724afafe2a93754b2` matches; 11 entries. `mixins.json` read directly: `required: true`, `package: dev.antigravity.sablefix.mixin`, `JAVA_21`, `defaultRequire: 1`, client `[client.ClientPunchFixMixin]`, mixins `[PlayerInteractionFixMixin, ServerPlayerGameModeMixin, PlotChunkHolderMixin, SubLevelChunkTickingMixin, ChunkMapSubLevelCompatMixin, ControlledContraptionEntityMixin]`. `neoforge.mods.toml` matches (modId, version 1.0.0, Antigravity, MIT, deps `sable [2.0.0,) AFTER`). No config files/classes.

`javap -p -v` independently confirms:
- `client.ClientPunchFixMixin` → `@Mixin(ClientSubLevelPunchHelper, priority=500)`, `@Inject(method=["clientTryPunch"], at=HEAD, cancellable=true)`. Note: its signature contains `BlockHitResult` only (method parameter), no clip logic.
- `PlayerInteractionFixMixin` → `@Mixin(Player, priority=500)`, `@Inject(method=["canInteractWithBlock"], HEAD, cancellable)` and `canInteractWithEntity(AABB,D)Z`, same priority.
- `ServerPlayerGameModeMixin` (`ServerPlayerGameMode`, 500); `PlotChunkHolderMixin` (`PlotChunkHolder`, `remap=false`, default 1000); `SubLevelChunkTickingMixin` (`LevelChunk`, 1500); `ChunkMapSubLevelCompatMixin` (`ChunkMap`, 1500); `ControlledContraptionEntityMixin` (`ControlledContraptionEntity`, 1100).
- Constant-pool/strings scan of all 8 classes: **no `ClipContext`, `ClipContextExtension`, `BlockGetter`, `GameRenderer`, or `useItem`/`useWithoutItem` references**; only `BlockHitResult` as a parameter in `ClientPunchFixMixin`. Gap confirmation is sound.

## 4. Sable 2.0.7 priority proofs

- `clip_overwrite.BlockGetterMixin`: `@Mixin(BlockGetter, priority=1100)`, `default BlockHitResult clip(ClipContext)` — **confirmed**.
- `ClipContextExtension` interface: `sable$setIgnoreMainLevel(boolean)` and `sable$isIgnoreMainLevel()` present; `BlockGetterMixin` bytecode references both — **confirmed**.
- `clip_overwrite.GameRendererMixin` and `clip_overwrite.ClipContextMixin` exist with default priority (no explicit `priority` in `@Mixin`); `compatibility.create.raycast.RaycastHelperMixin` exists in jar; `sable.mixins.json`/`sable-neoforge.mixins.json` entries match the doc listing.

## 5. Fidelity / caveats

- Minor: repo shorthand "Simulated#1483" could spell out `Creators-of-Aeronautics/Simulated-Project` for direct lookup; not an error.
- Minor: Rapier stack line numbers (`:578`, `:452`, `:147`) are quoted from the issue, not independently verifiable from shipped jars; doc appropriately presents them as the reported stack.
- No overstated claims found; SHA-256 hashes, priorities, mixin inventory, issue states/quotes all reproduce.
