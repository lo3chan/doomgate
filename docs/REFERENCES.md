# References gathered by orchestrator (verified locally 2026-12-26)

All paths relative to workspace `/workspace/smoke/`.

## Cloned / downloaded
| Thing | Location | Notes |
|---|---|---|
| Stargate Journey source | `stargate-lab/StargateJourney` (`Povstalec/StargateJourney`, branch `main`) | `main` **is** 1.21.1: MC 1.21.1, NeoForge 21.1.248, Java 21, ModDevGradle 2.0.106, modid `sgjourney`, v0.6.57-alpha. Parchment 2024.07.28. Deps: JEI, CC:Tweaked, Mekanism (Modrinth maven), stellarview. |
| SJ release jar 0.6.56 (1.21.1 NeoForge) | `stargate-lab/releases/sgjourney-1.21.1-0.6.56.jar` | Modrinth `sgjourney` latest 1.21.1. |
| Instant Teleport jar | `stargate-lab/refs/InstantTeleport/stargateportal-0.1.0.jar` + `decompiled/` (CFR 0.152) | CF project 1488970 by michelmuscle. **Only 1.20.1 Forge builds exist** (files 7773954, 8587830). No GitHub repo under `michelmuscle`. 12.7 KB, 5 classes, modid `stargateportal`. |
| Immersive Portals NeoForge source | `stargate-lab/ImmersivePortalsModForNeo` (`iPortalTeam/ImmersivePortalsModForNeo`) | **This** is the 1.21.1 NeoForge line: mod 6.0.7, MC 1.21.1, Neo 21.1.152. (Old `qouteall/ImmersivePortalsModForForge` cloned too is 1.16.5 Forge — ignore.) |
| IP release jar 6.0.7 | `stargate-lab/releases/immersive_portals-6.0.7.jar` | Modrinth `immersive-portals-neoforge` HbBv6YVB, modid `immersive_portals_core`, requires Cloth Config (project 9s6osm5g). |
| CFR decompiler | `stargate-lab/refs/tooling/cfr.jar` | |
| JDK | system `openjdk21-jdk` via apk | Box is Alpine/musl — glibc Temurin does NOT run here. `java/javac 21.0.13.1`. |
| Old IP Forge clone (1.16, ignore) | `stargate-lab/ImmersivePortalsModForForge` | Reference only. |

## Instant Teleport — how it works (from CFR decompile, `com.stargateportal`)
- `ConnectionHandler`: NeoForge(old Forge) listens `StargateConnectionEvent.Establish`
  → `IPPortalBridge.createPortal(conn, server)`; `.Terminate` → `removePortal`.
- `IPPortalBridge.createPortal`: from SJ `StargateConnection` gets dialing/dialed
  `Stargate` objects (level, position, forward/up/right vectors, inner radius,
  dimension, 9-chevron address). Creates IP `Portal` via
  `IPRegistry.PORTAL.get().create(level)`, sets origin/axisW/axisH/width/height =
  inner diameter, `setIsVisible(false)` (invisible!), `teleportable=false` initially,
  `hasCrossPortalCollision=true`, `scaling=1`, tag `"stargateportal"`, then
  `PortalAPI.setPortalTransformation(portal, dstDim, dstPos, rotationQuat, 1.0)` and
  `PortalAPI.addGlobalPortal(srcLevel, portal)`.
- `TickHandler.tickServer`: when `conn.getOpenTime() > 0` (kawoosh done) flips
  `teleportable=true` (re-adds global portal). Tracks entities near portal on both
  sides; plays `SoundInit.WORMHOLE_ENTER`; **pushes entities back** (`Entity.push`)
  if they linger in the horizon >grace (10 s) — hacky; relies on SJ disintegration
  beyond that. `WormholeHandler` on `StargateEvent.WormholeTravel` →
  `markEntityTeleported` (grace stamp so SJ's own teleport doesn't double-move).
- `cleanupOrphanedPortals` on startup: strips leftover global portals with its tag
  from every level's `GlobalPortalStorage`.
- **Flaws to fix in ours**: one-way only (no reverse portal — can only exit via SJ
  vanilla teleport or not at all); static `ConcurrentHashMap` state keyed by address
  string (collisions); push-back grace hack; version-locked to SJ 1.20.1 API
  (`common.sgjourney.StargateConnection`, `Stargate.get9ChevronAddress()` etc.) which
  changed in SJ 0.6.55 ("rewrote the whole API for Stargates", new `api/stargate/`).

## SJ 1.21.1 API surface (source, branch main)
- `net.povstalec.sgjourney.common.events.custom.StargateConnectionEvent`
  (Establish / Terminate[feedback]) — still fired; carries `MinecraftServer` +
  `common.sgjourney.StargateConnection`.
- `...common.events.custom.StargateEvent` incl. `WormholeTravel`.
- New public API: `api/stargate/Stargate.java` (808 lines), `api/stargate/BlockEntityStargate.java`,
  `api/dhd/DHD.java`, `api/dhd/BlockEntityDHD.java`, `api/transporter/*`.
  Builders must read these before writing any SJ-compat code; do not assume
  1.20.1-era method names.

## Immersive Portals (NeoForge 6.0.7) API verified via `javap` on release jar
Package `qouteall.imm_ptl.core.*` (same as Fabric + old Forge fork):
- `PortalAPI.setPortalTransformation(Portal, ResourceKey<Level>, Vec3, DQuaternion, double)`
- `PortalAPI.setPortalPositionOrientationAndSize(Portal, Vec3, DQuaternion, double width, double height)`
- `PortalAPI.setPortalOrthodoxShape(Portal, Direction, AABB)`
- `PortalAPI.addGlobalPortal(ServerLevel, Portal)` / `removeGlobalPortal(...)`
- `PortalAPI.createReversePortal(Portal)` → bidirectional pair support
- `PortalAPI.createFlippedPortal/copyPortal`, `teleportEntity(Entity, ServerLevel, Vec3)`
- `PortalAPI.addGlobalChunkLoader/removeGlobalChunkLoader(server, ChunkLoader)` — keep
  destination chunks loaded while a gate is open (candidate: yes for open gates).
- Portal entity fields used by IT: `axisW, axisH, width, height, scaling,
  teleportChangesScale, hasCrossPortalCollision, teleportable, portalTag`, `setIsVisible`.
- Global portals persist via `GlobalPortalStorage` per level — ours must tag + sweep orphans.
- Modrinth maven coords to try for compileOnly: `maven.modrinth:immersive-portals-neoforge:<versionId>`
  with repo `https://api.modrinth.com/maven`. SJ: `maven.modrinth:sgjourney:<versionId>`.
  Fallback: flat file dep on jars in `libs/` (not committed).

## Environment
- GitHub auth: `lo3chan` (gh CLI, repo/workflow scopes).
- Models for swarms (OpenCode Go): builder/reviewer rotation —
  `opencode-go/deepseek-v4-pro`, `opencode-go/hy4-flash` (Hy4.1 flash),
  `opencode-go/muse-ember-1.1`, cheap helpers `deepseek-v4.1-flash-fast`.
