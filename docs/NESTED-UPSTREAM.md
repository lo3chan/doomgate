# Nested contraption rendering on Sable ships — upstream issue mining

Date: 2026-12-26. Agent: `NEST-B` (DeepSeek Flash).
Method: `gh search issues` / `gh issue view` / GitHub core API across the four repos below,
plus Modrinth v2 API (project + version/changelog), Sable GitHub compare `2.0.6-neoforge…2.0.7-neoforge`,
and jar metadata extraction (`neoforge.mods.toml`, jar-in-jar) from the pack jars.

Stack under test: MC **1.21.1** NeoForge 21.1.x, `sable-neoforge-1.21.1-2.0.6`,
`create-aeronautics-bundled-1.21.1-1.3.3` (Simulated + Aeronautics + Offroad),
`clockwork-neoforge-1.21.1-1.1.6`, `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124`,
Sodium **0.8.13** client (Iris 1.8.14-beta.1), Immersive Portals 6.0.7,
plus local `sable_interaction_fix-1.0.0`.

Symptom steered: **contraptions mounted on Sable ships (nested physics objects) do not
visualize rotation/movement** — i.e. nested sub-level / Create contraption parts stay
visually static, invisible, or render on the wrong sub-level, vs. actually not ticking or
not existing server-side.

## Upstream identities (verified)

| Layer | Mod / project | Versions in pack / latest | Repo / issues | Notes |
|---|---|---|---|---|
| Sable core | `sable` (`T9PomCSv`, slug `sable`, ryanhcode) | pack **2.0.6** (2026-10-03); latest 1.21.1-neoforge **2.0.7** (2026-12-20) | `ryanhcode/sable` | jar toml issueTrackerURL matches. 2.0.6 embeds Rapier 2.0.6 + Veil **4.3.2** + Sable Companion 1.6.0. 2.0.7 embeds Rapier 2.0.7 + Veil **4.6.0**. No 2.0.8/2.1 tag or release exists. |
| Simulated / Aeronautics | `create-aeronautics` bundled (`oWaK0Q19`, Simulated Team) | pack **1.3.3** (latest; no newer 1.21.1 file) | `Creators-of-Aeronautics/Simulated-Project` | 1.3.3 changelog = Iris hot-air/beam/rope/levitite visual fixes, swivel constraint-on-reload fix, honey glue explosion fix, packet validation; no nested/multi-sublevel render fix. |
| Pack "Clockwork" | `clockwork_mod` (`h3OPQqBm`, Joo5h / Bonsai Studios) | pack **1.1.6**; latest NeoForge 1.21.1 **1.1.7** (2026-11-06) | `bonsaistudi0s/clockwork` | Jar authors `Xylonity, Joosh7889`; only required dep is `knightlib [2.0.0,)`. It is **not** Create: Clockwork, not Sable/VS, not a contraption mod: dragonfly mount, crossbows, wings, potion sprayer, flamethrower, drill. Latest changelog = dragonfly repair sound/hint/animation flicker. |
| C2ME | `c2me-neoforge` | pack **0.4.0-alpha.0.124** | `RelativityMC/C2ME-neoforge` | Client rendering modules exist (e.g. `client_uncapvd`) but no chunk-mesh / contraption-render issue found. |

## Sable (`ryanhcode/sable`) — nested / visual / rotation hits

Relevance keyed to symptom on **2.0.6** (Sable 2.0.6 + Aero 1.3.3 + Sodium 0.8.13).

| # | Title | State | Created | Versions / stack in report | Symptom match & notes |
|---|---|---|---|---|---|
| #1452 | SU Sources such as windmills or waterwheels falsely think their network is consuming twice as much SU | open | 2026-08-08 | 2.0.3 | Not relevant (number-collision with Simulated #1452; do not confuse the two). |
| #1707 (PR) | Fix fancy renderer quad buffer leaks and section lookup wrap-around | **merged** 2026-12-17 → **2.0.7** | 2026-12-17 | 2.0.7 | **Only render fix between 2.0.6 and 2.0.7.** (a) `FancySubLevelRenderData#close` was empty → quad-buffer slices leaked as sub-levels are created/destroyed; (b) stale slices freed after `BucketRenderBuffer#clear`; (c) `getRenderSection`/`setDirty` only checked the flattened index → an out-of-bounds coordinate on one axis maps to a *different* section and dirties/returns the wrong one. Candidate mechanism for "parts update/render on the wrong sub-level" (cf. Simulated #1452) but PR cites no user issue; **not confirmed** as the fix for nested contraption rotation/movement. |
| #509 | Visual bug after creating a sub-level by detaching from other sub-level | open | 2026-04-25 | not stated | **High match (nested + visual).** Detached child leaves ghost shafts/rope-ends rendered with no physics; clears only on chunk reload. |
| #740 | Invisible Moving Blocks | open | 2026-05-04 | not stated | **High match.** Most moving Create blocks on sub-levels invisible (shafts, cogs, analog lever handle, mechanical piston shaft, steering wheel); commenter tested Sodium on/off — not Sodium. |
| #1281 | Heavy Visual bug with moving sub-levels and block parts | open | 2026-06-27 | not stated (repro'd with only Sable+Create+Aeronautics, with/without Sodium) | **High match.** Moving sub-levels + moving parts (shafts etc.) visual corruption. |
| #302 | Animated Parts of Certain Blocks not Rendering | open | 2026-04-20 | latest at report; bare Create+Sable+Aeronautics; Intel iGPU | **High match.** Shafts/cogwheels animated parts don't render on sub-levels; thread steers to **Flywheel backend** settings (`/flywheel backend …`). |
| #294 | Animated textures issue with Sodium | open | 2026-04-20 | Sodium 0.8.x-era | Animated textures on sub-levels don't animate because Sodium "Animate Only Visible Textures" — narrow, but Sodium-client-side animation/freeze match. |
| #1174 | BER-rendered content (link frequency items, nixie text, filter displays) invisible on sub-levels — Flywheel visuals work, vanilla BER path produces no output | open | 2026-06-12 | not stated | Medium-high: sub-level BER visuals absent while Flywheel visuals work → layer split (BER vs Flywheel/Veil). |
| #1356 | Some rendering issues I have noticed on sublevels | open | 2026-07-12 | not stated | Medium: Create Nixie glow / CC display on lectern not rendered on sub-levels. |
| #1595 | Contained entities culled with an undersized box: rope pulley elevators (and other tall/wide contraptions) vanish from certain view angles | open | 2026-09-29 | Sable 2.0.4 (root-caused in compiled 2.0.4 jar) | **High for "contraption mounted on ship vanishes".** `EntityRendererMixin.sable$shouldRender` "contained" branch uses fixed ±2-block AABB for entities inside a ship; tall/wide contraptions culled at certain angles. Reporter has a local ASM patch; upstream not merged. Also appended server-unload symptom in comments (2.0.5). |
| #1606 | Player inside a parent sub-level's bounding box causes the parent and all its children to be repeatedly unloaded | open | 2026-10-04 | Sable 2.0.5, NF 21.1.248, MC 1.21.1 | **High (nested).** Parent + attached child sub-levels dropped from chunk-holding queue; child moving into parent's bbox unloads group. Locally matching `sableviewdistance` mod in report. |
| #1619 | Sub-levels silently fail to load when their dependency chain is wider than the block-ticking radius (26-part build, 29 chunks, zero log output) | open | 2026-10-09 | Sable 2.0.5; refs `main` @ `d501fb3` (gradle 2.0.6) | **High (nested loading).** Transitively connected/intersecting sub-levels form one atomic load unit; any member outside ticking radius prevents whole group loading silently. Explains "nested ship/contraption missing, no error". |
| #1387 | Mutually-dependent sub-levels can never load again once the whole group is unloaded (jointed assembly permanently lost) | open | 2026-07-23 | Sable 2.0.3, Sable Companion, NF 21.1.233 | **High (nested).** Cyclic `loading_dependencies` among jointed sub-levels; group permanently invisible/unloadable until storage surgery; 4× sub-level airship ("Hellicarrier") example. |
| #1604 | Schematic And Quill captures the entire parent sub-level when selecting a nearby child sub-level | open | 2026-10-03 | not stated | Nested-selection bug (not rendering). |
| #1628 | Issues with placing a swivel bearing on a swivel bearing! Crash reports mentions coordinate system? | open | 2026-10-13 | **Sable 2.0.6 + Simulated 1.3.2**, NF 21.1.x | **High (exact-stack nested swivel).** Crash `IllegalArgumentException: the second body of this constraint is not a sub-level, but the second position is in the plotgrid!` in `PhysicsConstraintConfiguration.validateAnchors` ← `SwivelBearingBlockEntity.addConstraint` ← `checkPersistence`/tick; game freezes then crashes. |
| #1324 | Swivel bearing on a sublevel created via another swivel bearing causes sable to crashout | open | 2026-07-04 | not stated | **High (nested swivel).** Bearing holding another bearing sub-level flaps/crashes. |
| #1439 | Freeze state is not propogated to split sublevels | open | 2026-08-05 | not stated | Medium (nested/state): Physics Staff freeze lost when child splits off. |
| #897 | Levitite can't bear the weight of attached sub-levels | open | 2026-05-15 | not stated | Medium (nested physics): attached child sub-level weight not counted; ship sinks. |
| #434 | Entities not colliding with (vanilla Create) contraption on phys contraption | open | 2026-04-23 | not stated | Medium: minecart/armor stand pass through Create contraption sitting on a physics object (nested), mobs/player collide. |
| #657 | Dissasembling a swivel bearing on a turned contraption forces it to its original orientation | open | 2026-04-30 | not stated | Medium (rotation state/visual snap-back, not frozen render). |
| #1245 | Rotating Mechanical Bearing + Slime Blocks on Sublevel = Game Freeze | open | 2026-06-20 | not stated | Medium (freeze, not render). |
| #419 | Nested Locked Swivel Bearings Shaking | open | 2026-04-22 | not stated | Medium (nested physics jitter). |
| #1312 | Swivel Bearings ignore a tick of rotational power | open | 2026-07-02 | not stated | Medium (rotation power timing, not rendering). |
| #786 | Some sub-levels vanished completely, leaving only the last position in place | open | 2026-05-06 | Servercore present | Medium-high: sub-levels invisible/no render, location stale, "Cannot add a constraint between a sub-level and itself" spam; swivel-bearing/rope-attached sub-levels. |
| #1681 | Sub-levels vanish on the client after returning from the Nether through a portal ("Received a sub-level movement packet for a non-existent sub-level") | open | 2026-11-24 | **Sable 2.0.6 + Aero 1.3.2**, NF 21.1.265 (comment: 2.0.6 + Aero 1.3.3, NF 21.1.264) | **High (exact stack, client-only vanish).** Overworld airships invisible/uninteractable after Nether round-trip; server storage intact. Reproducible with two sub-levels (OW + Nether). |
| #1582 | Sub-level desync ("Received a sub-level movement packet for a non-existent sub-level") correlates with server tick lag, not with any specific add-on | open | 2026-09-22 | Sable 2.0.3 → 2.0.5, NF 21.1.244 | High: assembled contraption unresponsive/invisible client-side; race under server tick lag; related #805/#402/#1428. |
| #1722 | Removal pass skips half of sub-levels; empty sub-levels get a world-spanning AABB; unload of a removed body crashes the server (2.0.6) | open | 2026-12-16 | **Sable 2.0.6**, NF 21.1.x, dedicated | High (exact stack): removal iterator bug + world-spanning AABB → "abnormally large AABB" spam / zombie sub-levels. Root-caused with patch in report; not in 2.0.7 changelog. |
| #1607 | Moving sub-levels report wildly incorrect chunk footprints (1 → 2862 chunks on a 1-block contraption), which starves the visibility budget and unloads every other structure | open | 2026-10-04 | not stated | **High (nested visibility):** moving sub-level AABB footprint explodes and unloads other structures. |
| #1692 | Server JVM aborts (exit 134) in Rapier3D.getPose: "no entry found for key" at lib.rs:566 when a sub-level has no native body (2.0.6) | open | 2026-11-28 | Sable 2.0.6 | Medium (crash, not render). |
| #144 | Game completely breaks when trying to load chunks on contraptions | open | 2026-04-19 | reported 1.0.6/Aero 1.0.3; commenter says "still works on newest versions" | High for chunk-loader on sublevel; commenters report disabling **C2ME** fixes the world-load hang (not the save hang). Relevant C2ME cross-link, not rendering. |
| #1709 | [1.21.1 / NeoForge] Sable 2.0.6 embeds Veil 4.3.2 via Jar-in-Jar, causing incompatibility with Sodium 0.8.14+ (requires Veil >= 4.3.3) | open | 2026-12-07 | Sable 2.0.6 (Veil 4.3.2 embedded), Sodium 0.8.14-beta.3+ | **Explains the Sodium bound, not nested rendering.** 2.0.6 is the last Sable compatible with Sodium 0.8.13; matching jar toml was verified. |
| #1590 | Sable and Sodium versions don't match | open | 2026-09-26 | Sable + Sodium 0.8.x mismatch | Medium: Sable render mixins vs Sodium 0.8 API → PoseStack imbalance crash. |
| #1589 | Sable's Sodium renderer mixin mode skips RotaryConstraintHandle field in SwivelBearingBlockEntity, causing Create Aeronautics to crash | open | 2026-09-26 | **Sable 2.0.5 + Sodium 0.8.13 + Aero 1.3.1 + Transmission & Linkage 0.2.3**, NF 21.1.240 | **High (Sodium-client × Sable renderer path, exact Sodium version family).** With Sodium installed Sable switches to "Sodium renderer mixins" and skips an accessor field → crash with the swivel-bearing addon; without Sodium loads fine. |
| #1713 | Performance: mining lags while any Sable sub-level is loaded, even 1000 blocks away | open | 2026-12-08 | 2.0.6-era | Low (perf). |
| #1716 | Severe server lag: ServerSubLevelContainer.tick() takes 72% of the server thread (TPS 8, freezes up to 14s) in a world with no sub-levels built | open | 2026-12-13 | not stated | Low (perf). |
| #1614 | Game completely freezes when casting a spell on a sub-level | open | 2026-10-07 | not stated | Low. |

Closed / excluded (kept as counter-evidence, not symptom causes):
`#331 Visual bugs with Sodium` (closed Apr 2026, old 1.x), `#1335 Sub-level blocks completely invisible on GTX 1650` (closed Jul 2026; GPU-specific, not 2.0.6), `#820 Recursive update crash` (closed, old), `#1202 bearings third law` (closed), `#1160/#1272` C2ME sync `getChunk` stall (interaction, not render; see `docs/AERONAUTICS-C2ME-UPSTREAM.md`), `#571` plot-holder block-change crash (interaction).

## Simulated-Project / Create Aeronautics (`Creators-of-Aeronautics/Simulated-Project`)

Many "Sable bug" reports are redirected/duplicated here; `#1452` is the strongest stack match.

| # | Title | State | Created | Versions / stack in report | Symptom match & notes |
|---|---|---|---|---|---|
| #1452 | **mechanical parts/ block entity parts only rendering in one sublevel** | open | 2026-10-21 | **Sable 2.0.6, Sodium 0.8.13, Veil 4.3.2, Aero 1.3.2, Flywheel 1.0.6 (`flywheel:indirect`)**, NF 21.1.263, MC 1.21.1 | **Highest exact-stack match.** With ≥2 sub-levels, the first one with a lever/bearing/mechanical part renders *every* sub-level's parts; breaking it transfers rendering to the second; only one sub-level can render them; static world fine. Commenter (2026-10-28): persists with only Aeronautics + deps (no Sodium/Iris/extra mods); "does not happen on desktop". Unfixed, no patch. Sable 2.0.7 `#1707` section-lookup fix is the closest candidate, unconfirmed. |
| #948 | Rendering issues of elevators(create:contraption) in physical structures | open | 2026-05-05 | **Sable 1.2.2, Aero 1.2.1, Sodium 0.6.13, Iris**, Flywheel **off**, NF 21.1.224 | **High match (Create contraption inside a Sable structure).** Elevator contraption renders normally while moving when player outside; when player **inside** the elevator, moving structure fails to render (fully transparent) + screen shakes. Older stack, same class of bug. |
| #318 | Rendering of Aeronautics blocks with interactive/animateable parts broken on assembled sub-levels when Chloride is active | open | 2026-04-19 | Aero/Create 6.0.9-era; Sodium + Chloride | **High match + workaround.** Animated/interactable parts invisible on assembled sub-levels with Chloride. Workaround in thread: disable Chloride `Video Settings → Chloride → Entities → Max Entity Distance / Max Block Entity Distance`; one user reports same without rendering mods. |
| #286 | Invisible block entity (tires) on assembled contraption | open | 2026-04-19 | Flywheel 1.0.6, NeoForge 21.1.222 | **High match + workaround.** Tires invisible after assembly; resolved in comments by disabling **Chloride** entity-distance culling. |
| #367 | Animated Parts of blocks invisible on physics objects, Please help! | open | 2026-04-20 | not stated | **High match + workaround.** Shafts (including on block faces), cogs and other moving parts invisible on a physics object even with Sodium culling disabled; comments: `/flywheel backend flywheel:off` works. |
| #256 | Invisible block entities (cogs) on contraptions | open | 2026-04-19 | **Sable 1.0.6, Aero 1.0.3**, Flywheel 1.0.6, "no other mods installed, installing Sodium doesn't work" | **High match + workaround.** `/flywheel backend flywheel:off` fixes it; one commenter says it only delays/resets visuals, no permanent fix. |
| #751 | Shafts disappear when assembled | open | 2026-04-26 | Flywheel 1.0.6, Intel UHD 630 | **High match (animated parts missing).** Commenter root-causes to **Veil compute shader** `veil:light/indirect_sphere` failing to compile on Intel drivers (`readonly`/`writeonly` reserved words) → invisible shafts; also references `/flywheel backend` switches. |
| #702 | Moving parts appear invisible and OpenGL error spam when assembling a machine with moving parts | **closed** 2026-05-08 | 2026-04-25 | Aero/Create 6.0.10-era, Flywheel 1.0.6, Intel UHD 600 | **High match, resolved by backend switch.** `/flywheel backend flywheel:off` stops 1 GB error logs and invisibility; changing render distance also temporarily fixed. |
| #1442 | Contraptions become invisible after assembling them | **closed** 2026-10-07 | 2026-10-04 | NeoForge 21.1.248, MC 1.21.1 | Medium; reporter traced to another Create addon (`create: the air war`), not Sable/Aero core. |
| #1332 | Flywheel bug | open | 2026-07-18 | not stated | Low (empty template). |
| #1100 | flywheel | open | 2026-05-20 | not stated | Low (whether Flywheel can be disabled). |
| #387 | Create shafts turning invisible when Aeronautics is installed | open | 2026-04-20 | NeoForge 21.1.226, Flywheel 1.0.6, Create+Aero | Medium: shafts invisible only with Aeronautics; commenter traced to **Create: Pantographs & Wires** incompatibility; `/flywheel backend off` did not help them. |
| #467 | Large Physics entities occasionally become invisible when leaving their bounding box | open | 2026-04-21 | Flywheel 1.0.6, NeoForge 21.1.227 | **High for large ship/contraption vanish.** Invisible once outside bounding box / far from center; commenter ties to simulation distance. Related Sable #1595. |
| #565 | Contraption glitching when a borehead bearing is placed on a sublevel created by swivel bearing | open | 2026-04-22 | Aero/Create 6.0.9-era, Flywheel 1.0.6, NF 21.1.225 | **High (nested contraption rotation).** Borehead bearing contraption on a swivel-bearing child sub-level *shakes instead of rotating*; maintainer Cyvack: could not reproduce. |
| #1368 | Swivel Bearing Bug | open | 2026-08-10 | not stated | **High (nested swivels).** Chained swivel-bearing sub-levels: assembling/disassembling detaches child sub-level, structure reverts to blocks, placed blocks look invisible, then crash on rejoin. |
| #1436 | Nested Swivels cause issues with disassembly and sublevel splitting | open | 2026-09-23 | **Sable 2.0.5, Aero 1.3.2, Flywheel 1.0.6**, NF 21.1.242 | **High (nested).** Disassembling nested swivels in different order → parts of sub-level disappear/reappear on click, Redstone Links/Copycats lose data, rest of ship splits; repro schematic attached. Related #1434. |
| #532 | Tire collision or wheel mount suspension issue when in a nested sub-level via swivel bearing | open | 2026-04-22 | not stated | Nested sub-level collision (not render): wheels lose collision after swivel rotation; 3 confirmations. |
| #1318 | Assembling swivel bearings causes a visual glitch and a significant amount of lag | open | 2026-07-11 | **Sable 2.0.3, Aero 1.3.0**, Flywheel 1.0.6, NF 21.1.230 | **High match.** Assembly freezes ~1 min then visual glitch (water visible through blocks) + FPS drop; reproducible with only Create + Aero + Sable. |
| #1424 | Mobs ai and visual issues while on sub-levels | open | 2026-09-09 | Aero/Create 6.0.10-era, NF 21.1.250 | Medium: mobs on sub-levels can't move; small entities render pitch black. |
| #1459 | [Crash] NPE in AltitudeSensorMovementBehaviour.renderInContraption when MovementContext.position is null | open | 2026-10-27 | not stated | Medium (render path NPE on contraptions). |
| #1500 | Levitite blocks on sub-levels flicker with shaders enabled | open | 2026-12-19 | NeoForge 21.1.268, Iris 1.8.14-beta.1 | Medium: z-fighting under TAA shaders on sub-levels. |
| #1228 | Filled Balloon causes shadow/depth rendering artifacts with iris shader mod | open | 2026-06-14 | Sable 2.0.1/2.0.3, Iris 1.8.14-beta.1, Aero 1.3.0 | Medium: large airship shadow/depth artifact with Iris; scales with air amount. |
| #1401 | Cosmetic block-write events from other mods cause infinite-coordinate soft-hang on projection contraptions | open | 2026-08-26 | Create + Aero + Epic Fight, NF 21.1.248 | Medium: external cosmetic block-write events on projection contraptions cause coordinate-correction soft hang (not nested render). |
| #1489 | Bug with using torstion spring to create >2 sublevels | **closed** 2026-12-12 | 2026-12-04 | Aero/Create 6.0.10-era, NF 21.1.266 | Closed as intended: torsion spring only supports 2 swivel bearings/AIs; not a bug. |
| #1422 | Contraption entities on sublevels left in the world when the sublevel is removed | open | 2026-09-07 | Aero/Create 6.0.10-era, NF 21.1.248 | Medium (orphan contraption entities after `/sable remove`). |
| #1467 | simulated contraptions placing blocks in the original orientation of the contraption before it got simulated instead of the block face its placing at | open | 2026-11-10 | NeoForge 21.1.259, Flywheel 1.0.6 | Medium (orientation/rotation space bug on simulated contraptions). |
| #1033 | Attached simulated contraption's gravity not entirely accounted for by levitite | open | 2026-05-11 | Flywheel 1.0.6, NF 21.1.228 | Low-medium (nested physics, not render). |
| #1434 | Crash with nonexistent sublevel | open | 2026-09-20 | not stated | Low-medium (related to #1436 splitting/nested crash). |

## Clockwork (`bonsaistudi0s/clockwork`) — N/A layer

Repo has 6 open + 2 closed issues total: #6/#5 Modrinth metadata, #4 Overgeared potion-tooltip mixin crash, #3 crossbow/quiver ammo, #2 closed infinite-arrow quiver, #1 dragonfly item suggestion. Zero issues matching nested / visual / contraption / Sable / render / rotation.
Jar inspection (`clockwork-neoforge-1.21.1-1.1.6.jar`): only required dep `knightlib [2.0.0,)`; no `contraption`, `simulated` or `aeronautics` classes/strings; single `sable` byte-hit is a substring inside `ClockworkConfig.class` (not a Sable reference). Latest 1.1.7 only changes dragonfly repair/animation. **No clockwork layer involvement in nested contraption rendering.**

## C2ME-neoforge (`RelativityMC/C2ME-neoforge`) — client rendering relevance only

Searched: `rendering`, `render`, `visual`, `chunk mesh` (0), `mesh` (0), `sodium`, `iris`, `veil`, `flywheel`, `client`, `lighting`, `sable`, `aeronautics`, `sublevel`.

| # | Title | State | Versions | Rendering relevance |
|---|---|---|---|---|
| #67 | when c2me install with voxy-aero and sable, can cause rander freeze and game tick freeze | **closed** 2026-06-05 | C2ME 0.3.0-alpha.0.91, Voxy + Sable + Aero 1.2.1 | Closest "render freeze + Sable" hit, but old branch and maintainer dismissed as a lighting crash not related to C2ME ("Not our problem"). |
| #36 | [1.21.1] C2ME breaks GriefPrevention's/GriefDefender's claim editing visualizer | open | 1.21.1 | UI visualizer (claim rendering), not chunk mesh/contraption. |
| #57 | 1.21.1 - Sodium outdated class references errors | **closed** 2026-05-03 | 1.21.1 | Sodium class/mixin compatibility, not sub-level entities. |
| #105 | Server thread parks forever in `instrumentAwaitChunk` mid-game | **closed** 2026-11-07 | 0.4.0-alpha.0.124-era | Server chunk-system hang (chunk loading), not rendering. |
| #107 | [Bug/race] PrepareSpawnTask causes consolidatePriorityUpdates to run on a non-main netty thread | **closed** 2026-11-29 | 0.4.0-alpha.0.12x | Server chunk-system race (also in pack logs), not render. |
| #109 / #110 | Aero Discovery / analog transmission chunk hangs / chunkban | open | alpha.124 | Server-side chunk loading, not rendering. See `docs/C2ME-AERONAUTICS-UPSTREAM.md`. |
| #35 / #26 | chunk-gen fail/render errors; chunk toast | closed | old | Legacy chunk-gen errors, not contraption rendering. |

No C2ME issue links a **client chunk mesh / sub-level renderer** bug to nested contraption rendering. C2ME's optional `client_uncapvd` module only disables vanilla option caps; nothing in its tracker about sub-level meshes. **C2ME is not indicated for this symptom.**

## Version reality: Sable 2.0.6 vs 2.0.7 (and the Sodium bound)

- Modrinth / GitHub tags for 1.21.1-neoforge: latest is **2.0.7 (2026-12-20)**; there is no 2.0.8 or 2.1.
- 2.0.7 changelog: Veil 4.6.0 update; entity↔sub-level collision; sub-level storage edge cases; Create sticker constraint fix; chunk attachments in sub-level plots not saving; Fabric client chunk-unload event; Jade. **Only rendering commit is #1707** (fancy renderer quad-buffer leak + section lookup wrap-around), plus a bugfix for fancy renderer section lookup in `FancySubLevelRenderData`/`BucketRenderBuffer`. Nothing explicitly about nested/child sub-levels or Create contraption parts.
- Newer than 2.0.6? **Yes, 2.0.7 only.** But its jar toml declares Sodium `incompatible` for versions `(,0.8.14-beta.3+mc1.21.1)` ("Sable supports Sodium 0.8.14-beta.3+"), whereas **2.0.6** declares Sodium incompatible `(,0.8.12-alpha.2+mc1.21.1)`. Pack client has Sodium **0.8.13**, so 2.0.7 cannot load with it (this is the reported downgrade 2.0.7→2.0.6). Sable #1709 documents the reverse pairing: 2.0.6's embedded Veil 4.3.2 is incompatible with Sodium 0.8.14+ (needs Veil ≥4.3.3). So the only supported newer configuration is **Sodium 0.8.14-beta.3+ (or 0.8.14/0.8.15) + Sable 2.0.7 (which embeds Veil 4.6.0)**; you cannot mix 2.0.7 with Sodium 0.8.13.
- No changelog/release evidence that 2.0.7 fixes nested contraption rotation/movement visualization; #1707 is a plausible but unproven renderer fix. Do not present 2.0.7 as a confirmed fix for this symptom.

## Verdict

1. **Known bug upstream? YES, multiple open reports; exact-stack match exists.** `Simulated-Project#1452` is the closest (Sable 2.0.6 + Sodium 0.8.13 + Veil 4.3.2 + Aero 1.3.2 + Flywheel 1.0.6 indirect: mechanical/block-entity parts only render on one sub-level across multiple sub-levels). Sable-side sub-level rendering/visibility cluster: `#740`, `#1281`, `#302`, `#509` (ghost parts after detaching child sub-level), `#1174`, `#1356`, `#1595` (contained contraptions culled at view angles), `#1606`/`#1619`/`#1387` (parent-child/nested groups unloaded/fail to load), `#1628`/`#1324` (nested swivels), `#1681`/`#1582`/`#786` (client-side vanish/desync). Nested-specific physics/rotation: `#565` (borehead contraption on child sub-level shakes rather than rotates), Sim `#1436`/`#1368`/`#532`. **None are fixed in 2.0.6 or verified fixed in 2.0.7.**

2. **Which layer?** Primarily **Sable sub-level renderer / client sub-level lifecycle** (per-sub-level render data, section dirty/section lookup, contained-entity culling, parent/child loading & client packet handling), secondarily **Aeronautics/Create Simulated + Flywheel/Veil** for moving Create parts (animated shafts/cogs/block-entity parts, flywheel backend, Veil shader/light on sub-levels). **Not C2ME** (no render/mesh issue; C2ME only appears in old closed #67 and in chunk-loading hangs #109/#110, unrelated to visualization). **Not Clockwork** (trinket mod with no Sable/Create contraption integration).

3. **Fix-mod / bridge relevance:** `sable_interaction_fix-1.0.0` targets block interaction/reach/punch/chunk-holder paths only — no render mixins; it cannot address invisible/non-updating contraption visuals. `immersive_portal_sable_bridge-0.1` moves entities through IP portals; not a rendering fix. **No local fix mod addresses this symptom.**

4. **Evidence-based workarounds (non-exhaustive):**
   - Animated Create parts invisible on physics objects/sub-levels: try `/flywheel backend flywheel:off` (or `indirect`/`instanced`; Sim #256, #367, #702, #751; Sable #302). Note one user reports #256 only delays; #751 root-causes Veil compute shader failure on Intel drivers (pack's Veil is 4.3.2 in Sable 2.0.6).
   - With Sodium client: disable Sodium "Animate Only Visible Textures" (Sable #294); check Sodium/Create-addon culling (Chloride entity/block-entity distance if present; Sim #318/#286 — not in pack modlist, but same class).
   - Avoid/remove Farsight if present (Sable #574/#817); not in pack.
   - C2ME removal not predicted to fix rendering (only relevant to chunk-loader/save hangs on ships, Sable #144 comments).
   - If testing 2.0.7: must bump Sodium to ≥0.8.14-beta.3 (and let Sable 2.0.7 supply Veil 4.6.0; do not keep external Veil 4.3.2). Expect only #1707 changes, not a guaranteed nested fix.

5. **Suggested isolation (not run here):** same world/ship: (a) Flywheel backend off vs indirect vs instanced; (b) Sodium `Animate Only Visible Textures` off; (c) single sub-level vs parent+child vs two independent sub-levels (tests Sim #1452 / Sable #1707); (d) with/without C2ME (expected no change for rendering, only for server hangs); (e) full render-distance/reload comparison (Sable #509/#786); (f) if on 2.0.6 + Sodium 0.8.13, optionally test Sable 2.0.7 + Sodium 0.8.14-beta.3 (separate profile; valid supported combo) to see whether #1707 changes the symptom.

## Source links
- Sable: https://github.com/ryanhcode/sable/issues/740 , /1281 , /302 , /509 , /1174 , /1356 , /1595 , /1606 , /1619 , /1387 , /1607 , /1628 , /1324 , /1439 , /897 , /434 , /786 , /1681 , /1582 , /1722 , /1709 , /1590 , /1589 , /144 ; PR https://github.com/ryanhcode/sable/pull/1707
- Simulated: https://github.com/Creators-of-Aeronautics/Simulated-Project/issues/1452 , /948 , /318 , /286 , /367 , /256 , /751 , /702 , /387 , /467 , /565 , /1368 , /1436 , /532 , /1318 , /1424 , /1459 , /1500 , /1228 , /1422 , /1467
- Clockwork: https://github.com/bonsaistudi0s/clockwork/issues (1–6); https://modrinth.com/mod/clockwork_mod/versions
- C2ME: https://github.com/RelativityMC/C2ME-neoforge/issues/67 (and #36/#57/#105/#107/#109/#110; full table in `docs/C2ME-AERONAUTICS-UPSTREAM.md`)
- Sable versions: https://modrinth.com/mod/sable/versions ; compare https://github.com/ryanhcode/sable/compare/mc1.21.1-2.0.6-neoforge...mc1.21.1-2.0.7-neoforge
- Aeronautics versions: https://modrinth.com/mod/create-aeronautics/versions
