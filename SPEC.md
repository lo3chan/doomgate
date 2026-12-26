# Doomgate — SPEC v0 (orchestrator draft, swarm-reviewed)

Name: **Doomgate** · modid `doomgate` · display "Doomgate"
(note: the local repo directory is still `vanilla-stargate` until integration; only the mod identity changes)
Minecraft **1.21.1**, **NeoForge 21.1.x**, Java **21**, ModDevGradle 2.x.

## Theme
Doctor Doom-inspired: a masked sorcerer-king styling and gunmetal + arcane green palette,
with original flavor text only (no copied slogans or art).
- name: Doomgate · modid `doomgate`
- Stargate ring → **Doomgate ring** (gunmetal/iron)
- chevrons → **rune locksockets** with emerald cores
- horizon → **green arcane-fire horizon** (not blue)
- DHD → **Doom Dialer** pedestal
- glyphs → **runes**

## Goal (user requirements, verbatim intent)
- A vanilla+ style addon/mod for Minecraft that lets people **build Stargate portals**.
- **No custom ores. No custom weapons.** (Also no custom tools/armor/food/mobs.)
- Recipes/progression must use **vanilla materials only**.
- Inspired by Stargate Journey (SJ) + its Immersive Portals (IP) compat addon
  "Instant Teleport" (modid `stargateportal`, by michelmuscle, 1.20.1 Forge only,
  no public source — jar decompiled for reference, see docs/REFERENCES.md).
- Target combo: SJ-style gates + seamless IP travel on 1.21.1 NeoForge.

## Architecture decision (v0, challenged by Wave-1 brainstorm)
**Standalone mod** (does NOT require SJ or IP). Both are **optional soft dependencies**:

1. **Core gate** (no external mods needed): player-built ring multiblock, DHD dialing,
   address network, event horizon, travel. Works in plain NeoForge.
2. **Immersive Portals bridge** (soft dep `immersive_portals_core`): when IP is present and
   a connection is established, create a pair of invisible global portals (bidirectional —
   fix Instant Teleport's one-way flaw) at the two gate openings so players/items walk
   through seamlessly. When IP absent: fallback instant teleport across the horizon plane.
3. **Stargate Journey compat** (soft dep `sgjourney`, later wave): when SJ is present,
   also bridge SJ connections (port of Instant Teleport idea onto SJ 0.6.5x API).
   Must never hard-crash if SJ/IP absent (classloader-safe: isolated compat classes,
   `ModList.isLoaded` guards, no SJ/IP types in core class signatures).

## Feature spec

### Building the gate (vanilla materials only)
- `gate_block` — the ring segment block. Recipe: iron blocks + ... (exact recipe is a
  Wave-1 decision; candidates: 4 iron_block + 1 diamond_block? keep end-game but vanilla).
- `chevron_block` — 9 placed around ring, hold a glowing gem (ender pearl? amethyst?).
  Candidate recipe uses vanilla diamond/ender pearl/redstone.
- Ring is **axis-aligned** vertical circle (radius TBD by brainstorm, ~outer 5, inner 3),
  facing one of 4 horizontal directions set by the base/first-placed block.
- Structure detection on placement/neighbour change; breaking any ring block deactivates
  and unregisters the gate. Preview/helper: advancement + JEI-optional (no JEI dep).
- `dhd_block` (Dial Home Device pedestal): crafted from vanilla (stone bricks? iron?
  comparator + redstone + ender pearl eye). GUI to enter a 7-symbol address or pick a
  known gate. Must be linkable by placing adjacent / right-click linking to nearest gate.

### Dialing & network
- Each gate gets a deterministic **address**: 6 symbols derived from dimension +
  coordinates + 1 Point-of-Origin symbol (SJ-style), over a 36-symbol glyph alphabet
  (visual only; glyphs drawn in GUI/texture, no item per glyph).
- Dialing a known address connects the two gates (same `SavedData` network registry,
  persisted per-world). Unknown address → dials out, fails with feedback (chevron red,
  hiss), no connection. Off-line/unloaded destination → timeout feedback.
- Connection lifetime: config seconds (default ~300s), manual close from DHD, close on
  break. Kawoosh: brief (<1s) non-traversable phase on establish (honour IT lesson).

### Event horizon & travel
- Horizon = portal plane inside ring (block entity on the gate master block, plus a
  translucent animated render; bulge effect optional if cheap).
- **Fallback travel**: entity whose bounding-box crosses the plane while open is moved to
  the destination gate's plane, velocity mirrored by relative facing, same scale;
  passengers/vehicles handled via `Entity.teleportTo` semantics carefully; items travel;
  per-entity cooldown to prevent ping-pong; no dup/loss of partial-crossing entities.
- **IP travel**: bidirectional global portal pair, `teleportable` only after kawoosh,
  cleaned up on terminate/break/world unload (orphan sweep on server start — IT lesson).
  No push-hack grace periods; rely on IP + a short post-cross cooldown in fallback only.
- Iris (stretch, Wave-late): `iris_block` plane of iron blocks toggled by redstone/DHD;
  blocks entities/items (simple AABB block in horizon plane), bullets/arrows stick thinking
  skipped — just entity collision + render.

### Vanilla+ constraints checklist
- [ ] No custom ore blocks/items anywhere (grep-able: no `ore` registrations).
- [ ] No weapons/tools/armor registrations.
- [ ] Every recipe ingredient is a vanilla `minecraft:` item.
- [ ] New blocks/items limited to: gate block, chevron, DHD, (iris), maybe glyph
      "address memorabilia" advancement only — no new consumables.
- [ ] Works in survival progression: gate is expensive but craftable without other mods.

### Config (NeoForge config, server-synced where relevant)
connectionDurationSeconds, allowInterdimensional (default true), requireDHD (default
false — ring click-dialing allowed in creative/op?), ipBridgeEnabled (default true),
maxOpenGatesPerPlayer?, fallbackTeleportEnabled (when IP present), debugLogging.

### Commands (small surface, vanilla+)
`/doomgate dial <address>`, `/doomgate close`, `/doomgate list` (op) — optional
if time; DHD GUI is the primary path. Coordinates are NOT teleported to by command.

## Non-goals
- SJ planets/dimensions, naquadah, weapons, ships, races, quests.
- Copying SJ textures/code (clean-room from API observation + our own design).
- Fabric support.

## Quality gates for every wave
1. `./gradlew build` green (compile + jar). GameTest where logic is testable headlessly.
2. Reviewer from a *different* model than the builder checks the diff (code review,
   correctness, vanilla+ checklist, no SJ/IP hard deps in core).
3. Commits per wave, messages prefixed `[wave N][builder-model]`.
4. Known-risk areas to verify early: ModDevGradle compileOnly IP/SJ via Modrinth maven,
   IP global portal API on NeoForge 6.0.7, SJ 0.6.5x connection event API.

## Wave plan (sequential swarms, builder→different-model reviewer)
1. Brainstorm×3 models → this SPEC revised to v1 (DeepSeek → Hy4.1 → Muse synthesis).
2. Scaffold: gradle/ModDevGradle, mod main, config, registries skeleton.
3. Ring/chevron/horizon blocks + BE + multiblock detector (+pure-logic unit tests).
4. Gate BE state machine + address codec + SavedData network registry.
5. DHD block/BE/menu/screen + dialing sequence + sync.
6. Horizon render + fallback teleport (entities/items/vehicles, cooldowns).
7. Immersive Portals bridge (bidirectional, cleanup) + fallback suppression.
8. Recipes/loot/tags/lang/advancements (vanilla progression), iris if time.
9. SJ compat bridge (soft dep) if time after core is solid.
10. GameTests, polish, README, release jar, GitHub push.
