# Doomgate

**Buildable Stargate-style gates from vanilla materials only, ruled by a masked sorcerer-king — green arcane fire, seven runes, and thresholds that open by royal decree.**

> Doom commands the threshold: from iron and emerald, his majesty's servants raise ring and locksocket by hand. Every rune is a royal decree, and every horizon burns green at his word.

Doomgate is a standalone vanilla+ mod for Minecraft 1.21.1 / NeoForge. No custom ores, tools, weapons, armor, food, mobs, or glyph items: just three buildable blocks, shaped recipes using `minecraft:` ingredients only, and a deterministic 7-rune addressing scheme. Optional soft dependencies can upgrade instant travel into seamless portal travel, but the core works with zero other mods.

## Features

- **Doomgate Ring** — a 60-cell vertical annulus: **51 Doomgate Ring Blocks + 9 Rune Locksockets** replacing cells in the band (11×11 footprint, 7×7 / 37-cell circular aperture, master block at bottom-center `(0,-5)`). All ring and locksocket blocks share one horizontal `FACING` (the outward front side); a solid block must support the master cell.
- **Doom Dialer** — pedestal console linked to a formed ring, with a 36-rune keypad, 7-slot rune strip, Local Gate readout, Known Thresholds directory, Dial, Clear, Close Wormhole, and Extend +60s.
- **7-rune addressing** — 6 distinct runes from 36 (FNV-1a over dimension + exact gate center; 36P6 ≈ 1.4×10⁹ addresses) plus the universal Point of Origin (`0`) as the 7th/last rune. Deterministic: rebuilding at the same spot keeps the address; shifting by one block yields a new one.
- **Kawoosh & green arcane horizon** — 12-tick (0.6 s) opaque center-outward surge with bright inner flash blocks traversal, then a 6-tick inward collapse on close. Open horizon is a double-sided, green-dominant (`G > B > R`) translucent swirl rendered on the master block entity: no horizon block or item is registered. Locked sockets ignite emerald during dialing; faults flash crimson; offline/timeout shows amber.
- **Seamless travel with Immersive Portals** — when `immersive_portals_core` 6.0.7+ is present, an open connection creates a bidirectional invisible round global-portal pair (diameter 6.5) with a radius-2 destination chunk loader, tagged `doomgate:<connectionUUID>` and reconciled at startup and every 100 ticks.
- **Instant fallback teleport** — with no Immersive Portals (or `ipBridgeEnabled=false`), one swept two-sided crossing test handles players, items, mobs, projectiles, and root vehicles (with passengers), with proper frame rotation, velocity transform, anti-suffocation search, and a 20-tick game-time cooldown.
- **Learning without memorabilia** — Local Gate displays the bound gate's canonical address (copyable); successful connections auto-record the peer address in both ends' Known Thresholds directory; walking within 8 blocks of a formed gate commits its address to the directory.
- **Optional Stargate Journey compat** — `sgjourney` 0.6.56+ is declared as an optional soft dependency; the SJ bridge lives in isolated `compat/sj` classes (`compat.SJShim` reaches it reflectively) and never adds SJ types to core signatures. It pairs SJ gate ↔ SJ gate connections with IP portals (requires both SJ and IP; see the `CREATIVE_ONLY` return-trip warning in [docs/TESTING.md](docs/TESTING.md)).

## Requirements

| Component | Requirement |
|---|---|
| Minecraft | **1.21.1** (`[1.21.1, 1.22)`) |
| NeoForge | **21.1.248+** (`[21.1.248,)`) |
| Java | **21** |
| Optional: Immersive Portals | **6.0.7+** (`immersive_portals_core`) — **requires Cloth Config v15 (e.g. 15.0.140) at runtime**, which IP 6.0.7 does not declare itself; install Cloth Config alongside IP |
| Optional: Stargate Journey | **0.6.56+** (`sgjourney`) — compatibility only, never required |

Doomgate's SERVER config (`doomgate-server.toml`, per-world and synced to clients) is created automatically on first load; no pre-seeding is needed.

## Survival build cost

All recipes are shaped in a 3×3 grid using vanilla items only. Key: `I` = iron ingot, `S` = stone bricks, `D` = diamond, `R` = redstone, `E` = ender pearl.

| Output (yield) | Pattern | Per craft | Crafts / gate |
|---|---|---|---|
| `doomgate:gate_block` (×4) | `I S I` / `S D S` / `I S I` | 4 I + 4 S + 1 D | 13 (51 used, 1 surplus) |
| `doomgate:chevron_block` (×1) | `I R I` / `R E R` / `I S I` | 4 I + 3 R + 1 E + 1 S | 9 |
| `doomgate:dhd_block` (×1) | `R D R` / `I E I` / `I S I` | 4 I + 1 D + 2 R + 1 E + 1 S | 1 |

**First gate** (51 ring + 9 locksockets + 1 Doom Dialer = 23 crafting operations, 207 items):

| Iron ingot | Stone bricks | Diamond | Redstone | Ender pearl | **Total** |
|---:|---:|---:|---:|---:|---:|
| 92 (23 iron blocks) | 62 | 14 | 29 | 10 | **207** |

**A working pair (two gates):** **184 iron + 124 stone bricks + 28 diamond + 58 redstone + 20 ender pearls = 414 items.** Pre-Nether survival viable (Endermen drop pearls); no emerald ingredient — emerald is only the visual metaphor for the locksocket glow.

## How to build a Doomgate Ring

![Doomgate ring placement](docs/doomgate-ring.png)

1. **Craft the blocks** from the recipes above: 13 batches of Doomgate Ring Blocks (52 blocks; you will place 51), 9 Rune Locksockets, and 1 Doom Dialer.
2. **Choose a vertical plane** facing one of NORTH / SOUTH / EAST / WEST. The gate's `FACING` is the direction the horizon looks outward; every ring and locksocket block in the structure must be rotated to that same facing.
3. **Lay the 11×11 annulus** relative to the aperture center `(0,0)`: band cells are the 60 integer offsets with `3.5 < hypot(u,v) <= 5.5`, leaving a 37-cell open circular aperture (`hypot(u,v) <= 3.5`, row widths 3, 5, 7, 7, 7, 5, 3). Keep the aperture free of solid blocks. The bottom-center band cell `(0,-5)` is the **master cell** and needs a solid block underneath it (a plinth or terrain).
4. **Set the 9 Rune Locksockets** in the band, 40° apart clockwise from the top, replacing ring cells at these `(u,v)` offsets: `(0,+4)`, `(+3,+3)`, `(+4,+1)`, `(+4,-2)`, `(+2,-4)`, `(-2,-4)`, `(-4,-2)`, `(-4,+1)`, `(-3,+3)`. Index 0 at `(0,+4)` holds the Point of Origin; there is deliberately no bottom socket. Place Doomgate Ring Blocks in all remaining 51 band cells.
5. **Check formation:** detection runs on server block placement/removal. A valid ring registers a deterministic address and advances toward `IDLE`. An incomplete ring reports `INVALID` with a positional diagnostic (first failing cell). While holding a ring/locksocket block, a client-side translucent ghost preview shows the best-matching ring outline (missing cells and misplaced blocks highlighted) to guide placement.

## Linking the Doom Dialer

- Place the Doom Dialer **within Manhattan distance ≤4 of the nearest band cell** of a formed ring — it auto-links (retries briefly if the ring is completed a moment later).
- Or place it within ≤6 blocks and **right-click with an empty hand** to bind the nearest unbound formed gate in the same dimension.
- An unlinked Dialer reads `No bound threshold.` Linking is same-dimension; breaking the bound Dialer closes its gate.

## Dialing

1. Right-click the Doom Dialer to open the **Doom Dialer** GUI. Press **Local Gate** to read (and copy to clipboard) the bound gate's canonical 7-rune address, e.g. `8-29-27-10-3-1-0`.
2. Select **6 distinct runes (1–36)** from the keypad. Duplicate runes are rejected; the Point of Origin (`0`) is appended automatically as the 7th slot.
3. Press **Dial**. Each accepted rune ignites the corresponding locksocket (`Rune accepted: <n> of 7.`, `Locksocket <n> ignites.`). Seven runes sealed → seeking → 12-tick kawoosh (`Gatewarming — arcane fire gathers.`) → `Threshold open. Step forward by royal leave.`
4. **Known Thresholds** lists addresses auto-recorded on successful connections and learned by proximity (within 8 blocks of a formed gate); click an entry to fill the rune strip for one-click dialing.
5. While open, use **Extend +60s** (connection lifetime capped at 600 s), **Close Wormhole**, or let the `connectionDurationSeconds` timer expire. A redstone signal on the Dialer (rising edge) also closes the gate; re-powering it after collapse does not reopen it.

Rejected dials report: `No gate answers that address.` · `That gate is offline.` · `That gate is already engaged.` · `Interdimensional dialing is forbidden.` · `The threshold timed out.` On server restart all gates persist, but no connections are auto-reopened.

## Configuration

File: `doomgate-server.toml` (generated per world under `<world>/serverconfig/`, overriding `config/`, synced to clients). All fields are SERVER spec; values are read after config load on the server thread.

| Key | Type | Default | Range | Effect |
|---|---|---|---|---|
| `connectionDurationSeconds` | Int | `300` | `1..86400` | Seconds an established connection stays open before auto-closing |
| `allowInterdimensional` | Boolean | `true` | — | Permit connections between different dimensions |
| `ipBridgeEnabled` | Boolean | `true` | — | Create seamless Immersive Portals global-portal pairs when IP is present |
| `fallbackTeleportEnabled` | Boolean | `true` | — | Allow instant teleport when IP is absent or its bridge is disabled |
| `debugLogging` | Boolean | `false` | — | Verbose dialing / connection / travel debug logs |

Exactly one transport authority runs per connection: IP mode when IP is loaded and `ipBridgeEnabled=true`, otherwise fallback mode. `requireDHD`, `maxOpenGatesPerPlayer`, and `kawooshTicks` from early drafts are not part of V1.

## Compatibility notes

- **Classloader isolation:** Immersive Portals references stay inside `compat.ip.*` (core IP bridge) and `compat.sj.*` (SJ bridge, which also imports IP portal types); Stargate Journey references stay inside `compat.sj.*`. Core classes never carry IP or SJ types in signatures; the core shims (`compat.IPTickShim`, `compat.SJShim`) invoke the bridges reflectively only after confirming the respective mod is loaded, so a core-only install never links IP or SJ classes. Both optional deps are `compileOnly` + dev `localRuntime`, never required dependencies in `neoforge.mods.toml`.
- **Immersive Portals 6.0.7** requires **Cloth Config v15** at runtime (its own `mods.toml` omits that dependency); Doomgate does not force Cloth on core-only installs.
- **Sable / Sable–IP bridge / Distant Horizons (aeroscapes stack):** in fallback mode a reflective guard skips any root vehicle or player associated with a Sable sub-level/ship (no teleport, no damage); it is a no-op when Sable is absent and **fails closed** if Sable is loaded but its reflective API drifts. In IP mode Doomgate adds no Sable-specific handling — IP and the optional IP×Sable bridge own ship interaction. Exotic vehicle crossings are cut; ships never travel through gates as ships. One radius-2 destination chunk loader (25 chunks) per IP connection is removed by reference on teardown; Distant Horizons needs no Doomgate code or config changes.
- **AutoModpack distribution:** Doomgate is side `BOTH` (server logic + client GUI/render; no `side="SERVER"`). Dropping `doomgate-1.21.1-<version>.jar` into a server's `mods/` lets AutoModpack (`syncedFiles: /mods/*.jar`) sync it to clients automatically.

## Building from source

Requires **JDK 21** and an internet connection for Gradle / Modrinth Maven resolution.

```sh
./gradlew build                 # compile, JUnit tests (:test), jars
./gradlew runGameTestServer     # headless dedicated-server GameTests (namespace: doomgate)
```

`runGameTestServer` runs all `@GameTest` methods in `src/main/java/.../gametest` and `.../stargate`; always check the log for `All <N> required tests passed :)`. For a headless `./gradlew runServer`, set `eula=true` in `run/eula.txt` first. See [docs/TESTING.md](docs/TESTING.md) for automated coverage and the manual client/server checklist.

## Credits & inspiration

- **Stargate Journey** by Povstalec — inspiration for buildable gates and portal-network play.
- **Immersive Portals** by qouteall / iPortalTeam — optional seamless portal rendering.
- **Instant Teleport** addon idea — inspiration for the fallback teleport path.

This is a clean-room implementation: no assets, textures, glyph sheets, dialogue, or code copied from Stargate Journey, Immersive Portals, Instant Teleport, or Marvel. All runes, the mask emblem, and textures are original procedural art; flavor uses the Monarch / his majesty, not Marvel proper nouns.

## License

**MIT** (`mod_license=MIT` in `gradle.properties`; `license="MIT"` in `META-INF/neoforge.mods.toml`).
