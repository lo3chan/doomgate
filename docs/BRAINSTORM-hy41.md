# VanillaGate — Independent Brainstorm (Hy4.1 flash, wave 1b)

First-principles design, independent of any parallel document. All item ids are 1.21.1 vanilla `minecraft:` ids; all numbers are concrete proposals for SPEC v1.

---

## 0. Geometry baseline (everything else derives from this)

Vertical axis-aligned ring in a single 11×11 block plane, center `(cx, cy, cz)` with `cy = groundY + 3`, facing one of 4 horizontal directions (`gate_forward` = ±X/±Z, stored on the master BE at ring bottom).

- **Ring band**: integer offsets `(x, y)` with `3.5 < hypot(x, y) <= 5.5` → **exactly 60 `gate_block` positions**, local `y ∈ [-5, +5]`, `x ∈ [-5, +5]`.
- **Aperture**: `hypot(x, y) <= 3.5` must be air/walkable → **7-block circular opening**, from `groundY` to `groundY + 6`. Bottom two ring rows (`y = -5, -4`) embed into terrain or sit on a 2-high plinth.
- **9 chevron sockets** at `round(4.5·(cos θ_k, sin θ_k))`, `θ_k = 90° − 40°·k`, `k = 0..8`:
  `(0,4), (3,3), (4,1), (4,-2), (2,-4), (-2,-4), (-4,-2), (-4,1), (-3,3)` — all 9 distinct, all inside the ring band, top chevron at `(0,4)`.
- DHD links to a gate when placed within **4 blocks** (Manhattan) of any ring block, or by right-clicking the DHD with an empty hand to bind nearest unbound gate ≤6 blocks.
- Detection runs on placement/removal of any `gate_block`/`chevron_block`/`dhd_block` in the bounding volume; one mismatched block fails with a positional diagnostic ("missing gate_block at (+3,−2,0)"), rendered as a client-side ghost outline while holding a `gate_block` (no extra helper item).

---

## 1. Gameplay & progression

### Survival cost of the first gate

Calibrated so a first gate is a **mid-game, pre-Nether achievement**: ~15 diamonds, 100 iron ingots, 10 ender pearls — roughly 3–5 hours of a fresh vanilla world, after diamond gear, without requiring Nether quartz or a beacon.

### Player journey

| Stage | Player action | Gate-relevant milestone |
|---|---|---|
| 0–45 min | Wood → stone → iron; smelt ~100 iron ingots (≈25 `iron_block`, ~12–20 iron ore with Fortune III) | Iron reserve banked |
| 45–90 min | Diamond pickaxe + armor + shield; mine 16 diamonds (4–6 diamond ore with Fortune III) | Diamond budget banked |
| 90–150 min | Night Enderman hunts with water bucket (10 pearls), 38 redstone dust | All recipe ingredients in hand |
| 150–180 min | Craft 60 `gate_block` + 9 `chevron_block` + 1 `dhd_block`; build ring + chevrons + DHD | First gate registered; address revealed on DHD "Local Gate" tab |
| 180–240 min | **Cold start**: build a second ring at a distant base / Nether / End outpost, or join a server with an existing gate; dial from either DHD | First wormhole |

**Cold-start caveat (biggest structural stuck point):** one gate alone has nowhere to dial. Solo players must build **two** rings (double cost: 200 iron, 32 diamonds, 20 pearls). Multiplayer solves this socially. Mitigations without custom worldgen: (a) the DHD "Network" tab shows the *count* and *dimension* of registered gates (not addresses), so a solo player knows a second gate is worthwhile; (b) a gate you built yourself always reveals its own local address, so building gate #2 never soft-locks you; (c) tutorial advancements: "Diamond Ring" (first complete ring), "Point of Origin" (first DHD link), "Two-Way Street" (first connection).

### Where players get stuck (and the fix for each)

1. **Silent multiblock failure** on an 11×11 vertical wall (off-by-one, wrong facing, one corner gap). → Held-item ghost preview + exact offset error text, no redstone/tool debugging.
2. **Ender pearl bottleneck** (10 pearls before enchanting; competes with sword/armor diamonds). → Exactly 1 pearl per chevron, 1 for DHD; no pearl in `gate_block`; advancement hint names the water-bucket/Enderman trick. Do **not** push cost to amethyst or Nether quartz.
3. **Address discovery with no way to learn another gate's address in survival.** → See below.
4. **No destination / dialing a dead address** with no feedback. → Distinct red-chevron hiss + descriptive GUI/server message (see §3).
5. **Ring buried or floating** (bottom rows at `groundY−2`). → Ghost preview shows terrain cut; placement check requires the 7×7 aperture clear and allows solid blocks under bottom rows.

### Learning / copying another gate's address in survival

Chosen **ONE primary + ONE backup**:

- **PRIMARY — DHD "Local Gate" readout + visit-based address book (no items, no XP, no new registrations).**
  Right-clicking any DHD shows its bound gate's own 7-glyph address as a copyable rune string, plus a "Visited Gates" tab. Walking within **8 blocks** of a gate registers that gate's address into the player's personal `SavedData` address book (per-player UUID → set of gate UUIDs + last-seen positions). Clicking an entry auto-fills the dial buffer. Rationale: zero new items (satisfies "no new consumables" and vanilla+ checklist), zero XP/leather/feather gate, impossible to typo into a soft-lock, and it makes *physical travel* the discovery mechanic — the Stargate fantasy is "go there, read the DHD, come back with the address". Network tab deliberately withholds other gates' glyphs so exploration isn't skipped; gates you built yourself are auto-known.
- **BACKUP — Vanilla written-book inscription (`minecraft:book_and_quill` + `minecraft:paper` → `minecraft:written_book`), parsed by a DHD "Read Inscription" slot.**
  Cost per inscription: 4 `paper` + 1 `leather` + 1 `feather` + 1 `ink_sac` (all vanilla, no new item). A player writes the 7 glyph letters on page 1 of the vanilla book UI (or an anvil-renames `minecraft:paper` to the 7-glyph string) and hands it to a DHD slot; server parses the first 7 valid glyph characters with a strict regex and adds the address as a named entry. Rationale: allows signposts, mail, and trading of addresses without re-visiting; falls back cleanly because any DHD can always read its own local address. Rejected anvil-only as primary because it costs XP and forces exact manual transcription of 7 abstract glyphs before the player even knows the alphabet.

---

## 2. Exact recipes & total inventory cost

All recipes are shaped 3×3 grid crafting, vanilla ingredients only, **no Nether/End ingredients** so a first gate is possible before entering the Nether (ender pearls come from Overworld Endermen).

### `vanillagate:gate_block` (yields **4**)
```
I S I
S D S
I S I
```
`I` = `minecraft:iron_ingot` ×4, `S` = `minecraft:stone_bricks` ×4, `D` = `minecraft:diamond` ×1 → **4 gate_block** (1 iron + 1 stone_bricks + 0.25 diamond per block).

### `vanillagate:chevron_block` (yields **1**)
```
I R I
R E R
I S I
```
`I` = `minecraft:iron_ingot` ×4, `R` = `minecraft:redstone_dust` ×4, `E` = `minecraft:ender_pearl` ×1, `S` = `minecraft:stone_bricks` ×1 → **1 chevron_block**.

### `vanillagate:dhd_block` (yields **1**)
```
R D R
I E I
I S I
```
`R` = `minecraft:redstone_dust` ×2, `D` = `minecraft:diamond` ×1, `I` = `minecraft:iron_ingot` ×4, `E` = `minecraft:ender_pearl` ×1, `S` = `minecraft:stone_bricks` ×1.

### `vanillagate:iris_block` (stretch, yields **2**)
```
I B I
B R B
I B I
```
`I` = `minecraft:iron_ingot` ×4, `B` = `minecraft:iron_bars` ×4, `R` = `minecraft:redstone_dust` ×1 → 2 iris_block (37 needed to fill the 7×7 aperture → 19 crafts).

### Total inventory cost — first gate (60 + 9 + 1)

| Item (vanilla id) | gate_block ×60 (15 crafts) | chevron ×9 | DHD ×1 | **Total** | Practical source |
|---|---:|---:|---:|---:|---|
| `minecraft:iron_ingot` | 60 | 36 | 4 | **100** (25 iron blocks) | ~13–25 iron ore / 3–5 Fortune III veins |
| `minecraft:stone_bricks` | 60 | 9 | 1 | **70** | 70 stone ≈ 2 stacks cobble |
| `minecraft:diamond` | 15 | 0 | 1 | **16** | 4–6 diamond ore |
| `minecraft:redstone_dust` | 0 | 36 | 2 | **38** | 2–3 veins |
| `minecraft:ender_pearl` | 0 | 9 | 1 | **10** | 10 Overworld Enderman kills |
| **Total items** | 135 | 50 | 9 | **194** | ~16 crafting operations |

Second gate doubles to 200 iron / 140 stone_bricks / 32 diamond / 76 redstone / 20 pearls (388 items). No custom ore, tool, weapon, armor, or food anywhere.

---

## 3. Dialing UX

- **Alphabet & address**: 36 visually distinct glyphs (index 0..35, drawn on GUI/texture; no glyph items). Address = **7 symbols**: 6 deterministic glyphs + 1 fixed **Point-of-Origin** glyph (glyph 35, always last).
  - Codec: `h = SplitMix64(dimSalt(dimension.location()) ^ cellX * 0x9E3779B97F4A7C15L ^ cellZ * 0xBF58476D1CE4E5B9L ^ gateNonce)`, where `cellX = floor(x / 128)`, `cellZ = floor(z / 128)`, `gateNonce = 0` unless another gate already occupies that 6-glyph prefix (increment nonce until unique, registry-enforced). Six base-36 digits from `h` → 36⁶ ≈ 2.18×10⁹ address space; collision probability for 10⁴ gates < 0.002%.
  - Deterministic from `(dimension, position, nonce)` so a gate rebuilt at the same spot keeps its address via the SavedData nonce record.
- **Dial flow**: DHD GUI has a 7-slot rune strip + 36-glyph keypad + "Local Gate", "Visited Gates", "Dial", "Close" buttons. Player clicks glyphs 1..7 (or clicks a saved address to auto-fill). Each locked glyph lights the corresponding chevron with an ascending chime (`minecraft:block.amethyst_block.chime`, pitch `0.8 + 0.12·k`). Pressing "Dial" (or 7th glyph) resolves the address server-side.
- **Failure feedback (distinct, never silent)**:
  - Unknown address → chevrons 1..7 flash red for 1.5 s, `minecraft:block.fire.extinguish` hiss, GUI/toast `No gate at address <7 glyphs>`, buffer clears.
  - Known gate but chunk/gate offline → `Gate is offline` (amber chevron), retry after 5 s.
  - Destination dimension disabled by `allowInterdimensional=false` → `Interdimensional dialing disabled`.
  - No response in **10 s** → `Connection timed out`, portals cleaned.
  - Busy destination (already connected) → `Destination gate is in use`.
- **Timing & controls**:
  - Kawoosh **0.6 s** (12 ticks), non-traversable; horizon opaque/solid during this phase.
  - Connection lifetime default **300 s** (config range 60–1800); either DHD can click **"Extend +60s"** up to 600 s; **"Close Wormhole"** from either end; redstone falling edge on DHD closes; breaking any ring/chevron/DHD block closes immediately.
  - Opening: DHD GUI "Dial", or `/vanillagate dial <7 glyphs>` requiring the executor be within 5 blocks of a DHD (op bypass).
- **Creative-mode shortcuts (survival-safe)**:
  1. "All Gates" network tab lists every address (bypasses visit discovery) — `player.isCreative()` server-checked.
  2. "Skip Kawoosh" toggle (`0.6 s → 0 s`) — creative only.
  3. `/vanillagate list` (op) prints all addresses.
  - **Hard rule**: no creative shortcut creates a gate, teleports a player without a built ring, or changes connection duration for survival players. Server validates `isCreative()` on the command/GUI packet; client-side flags are ignored.

---

## 4. IP bridge + fallback teleport correctness

### What I expect to break in an Instant Teleport-style implementation (from `IPPortalBridge.java`)

| IT bug / hazard | Concrete failure | My design's fix |
|---|---|---|
| **Grace pushback** (`Entity.push` every tick, `GRACE_PERIOD_MS=10000`, `ConcurrentHashMap<UUID,Long>`) | Fights IP's seamless crossing, shoves players standing in front of the gate, uses wall-clock `System.currentTimeMillis()` (breaks on pause/lag), leaks UUID entries forever | **Zero pushback.** During kawoosh the IP portal has `teleportable=false`, `hasCrossPortalCollision=true` (IP itself blocks crossing). After kawoosh flip `teleportable=true` and **never touch entities** while IP bridge is authoritative. All timers use `ServerLevel.getGameTime()`. |
| **One-way portal** (only one `addGlobalPortal(srcLevel)`) | Entering destination gate to go back fails or drops player into vanilla SJ disintegration teleport | Build **two global portals** explicitly (one per gate plane), each with exact frame geometry: `axisW = -right`, `axisH = up`, `width = height = 6.0` (7-diameter aperture minus 0.5 margin), `setIsVisible(false)`, `scaling = 1.0`, `teleportChangesScale = false`, `hasCrossPortalCollision = true`. Register both in their respective `ServerLevel` via `PortalAPI.addGlobalPortal`. |
| **Arbitrary roll from `DQuaternion.getRotationBetween(srcFwd, -dstFwd)`** | Minimal rotation leaves arbitrary roll around the exit axis; player exits tilted/sideways, especially when gates face perpendicular directions | **Frame-constrained rotation**: build orthonormal basis matrices `B_s = [s·right, up, s·fwd]` (s = ±1 crossing side) and set `R_s = B_dst(-1) · B_src(s)^T`, so `R_s` maps `s·srcFwd → -s·dstFwd`, `srcUp → dstUp`, `s·srcRight → -s·dstRight`. Proves det=+1, upright exit for all 4×4 facing combinations. Use `R_s` for both IP `setPortalTransformation` and fallback velocity/camera transform. |
| **Static `ConcurrentHashMap` keyed by address string** | Two connections with same address string clobber each other; maps never bounded; cross-world leakage | Authoritative state is a single **`SavedData`** keyed by `connectionUUID`; all bridge/portal maps live in a per-`MinecraftServer` instance object, not statics. |
| **Orphan portals** (startup-only sweep by constant tag `"stargateportal"`) | Crash mid-session / gate break / dimension unload leaves invisible global portals catching entities | Tag each portal `"vanillagate:" + connectionUUID`. On `ServerStarting` **and every 100 ticks (5 s)**, reconcile `GlobalPortalStorage.get(level).data` against active `SavedData` connections: remove any portal whose tag starts with `"vanillagate:"` and whose connId is not active or whose portal is invalid (`!isPortalValid()`). On connection terminate/gate break, remove both portals + chunk loaders synchronously on server thread (`PortalAPI.add/removeGlobalPortal` assert server thread). |
| **Ping-pong / double teleport** | IP teleports entity to destination plane where the reverse portal's back face re-catches it; running fallback simultaneously doubles the move | **Single authority per connection**: `bridgeMode ∈ {IP, FALLBACK}` chosen at establish and immutable. When IP bridge active, fallback crossing detector is disabled. For fallback: per-entity `Map<UUID, Long> lastTeleportGameTime` with **20-tick (1 s) cooldown**, and exit position placed **1.25 blocks outward** from destination plane (`dstPos + (-s·dstFwd)·1.25` plus lateral offset preserved from entry point), so the entity's AABB does not straddle the plane on arrival. |
| **Plane crossing by center proximity** (IT's `AABB` sphere + dot test) | Tunneling at elytra/arrow speed; teleports entities walking beside the gate | **Swept segment test** in fallback: `d0 = (prevPos − srcPos)·srcFwd`, `d1 = (currPos − srcPos)·srcFwd`; cross when `d0·d1 <= 0` and `d0 != d1`, `s = sign(d1 − d0)`. Solve `t = d0/(d0−d1)`, intersection `p = prevPos + t·(currPos−prevPos)`; in-plane offset `(u,v)` from gate center must satisfy `hypot(u,v) <= 3.25` (aperture radius 3.5 minus 0.25 entity clearance). Also catch entities spawned inside the plane. Two-sided: `s=+1` and `s=−1` both accepted, with `R_s` as above. |
| **Velocity mirror / passenger loss** | Naive `-velocity` flips lateral motion; `Entity.teleportTo` on each passenger drops vehicles | Transform full velocity by `R_s` (`v' = R_s · v`, preserving speed and lateral/up components while flipping the normal), add small outward nudge `0.1·(-s·dstFwd)` if `v'·(-s·dstFwd) < 0.5`. For riding entities, find the **root vehicle** (walk `getVehicle()` to bottom), teleport root once with `Entity.teleportTo(destLevel, ...)`, then reconstruct passenger list if needed (verify in GameTest); carry `ItemEntity` age/pickupDelay and projectile `shooter` UUID. |
| **Chunk loading** | Destination gate in unloaded chunk → `getLevel(dim)` exists but BE is null → dial fails or player materializes inside terrain | On establish, validate destination BE exists by loading its chunk (`server.getLevel(dim).getChunk(cx, cz)`), then keep a **5×5 chunk (radius 2)** forced ticket at both gates for connection lifetime: `PortalAPI.addGlobalChunkLoader(server, ChunkLoader)` when IP is present; in fallback mode use NeoForge `ForgeChunkManager` ticket (validate API in wave 6). Release both on terminate. Confirm destination aperture is clear of solid blocks before opening. |
| **IP global portal persistence** | `GlobalPortalStorage` is a `SavedData` ("global_portal" NBT) — server restart reloads dead portals; IP 6.0.7's `clearAbnormalPortals` only checks destination dimension exists | Our reconcile sweep (every 100 ticks + startup) removes all stale `vanillagate:` portals; connections themselves are persisted in our `SavedData` with `expiresAtGameTime`, and not restarted automatically after a server crash (clean restart = all gates closed, documented). |

Classloader safety: all IP references live in `vanillagate/ip/IPBridge` / `IPCompat` classes loaded only when `ModList.get().isLoaded("immersive_portals_core")`; core classes have **zero IP/SJ types in signatures**, and core tests run with IP/SJ absent on classpath.

---

## 5. Headless test strategy (Alpine, no display, no GPU)

Environment: JDK 21.0.13.1 (musl), `-Djava.awt.headless=true`, `./gradlew test` (JUnit 5) + `./gradlew runGameTestServer` (dedicated server GameRunner, no GL context). Never load client-only classes (`Screen`, `BlockEntityRenderer`, `ModelBakery`) from tests; isolate registrations with `@EventBusSubscriber(Dist.CLIENT)`.

### Unit tests (JUnit 5, pure Java — fast, no MC bootstrap)
Keep codec/layout/frame math in pure-Java helper classes taking primitives/Vec3-like records so they test without a bootstrapped `Bootstrap.bootStrap()`.

1. `AddressCodecTest`: determinism; 7 symbols, glyph 35 PoO; 10,000 random `(dim, x, z, nonce)` → **0 collisions**; same 128-block cell with different nonces → distinct addresses; invalid/reversed/short address rejected.
2. `RingLayoutTest`: 60 ring offsets + 9 distinct chevron sockets for all 4 facings; rotation-group closure (rotating 4× gives identity); no ring block inside `hypot <= 3.5`; socket subset of ring band.
3. `FrameRotationTest`: `R_s` orthonormal, det = +1, maps `s·srcFwd → -s·dstFwd` and `srcUp → dstUp` for all 4×4 facing pairs and diagonal gates; `|R_s·v| == |v|`; `R_(+1)` and `R_(−1)` inverse-consistent; exit normal dot product positive.
4. `SweptCrossingTest`: 20-tick cooldown rejects ping-pong; front and back crossings both detected; high-speed segment (50 blocks/tick) crossing detected; off-aperture pass produces no teleport; tangential/grazing pass rejected.
5. `RecipeIntegrityTest`: parse generated recipe JSONs; every ingredient namespace is `minecraft`; totals match the §2 cost table; assert no `*_ore` registration, no sword/pickaxe/axe/shovel/hoe/armor item registration.

### GameTests (`@GameTest`, dedicated server, programmatic structure building)
1. `ring_valid_forms_and_registers` / `ring_missing_one_block_fails` / `ring_chevron_wrong_position_fails` / `breaking_ring_block_unregisters_and_closes`.
2. `dhd_links_within_4_blocks` / `dhd_local_address_matches_codec` / `visit_registers_address_in_player_book` (move a fake server player within 8 blocks).
3. `dial_unknown_address_red_chevron_no_connection` / `dial_known_address_connects_after_12_ticks` / `kawoosh_blocks_entity_at_tick_6` / `connection_timeout_closes` (short test config) / `close_from_destination_closes_both`.
4. `fallback_player_crosses_front_and_back` / `fallback_velocity_and_yaw_transform` / `fallback_cooldown_prevents_ping_pong` / `fallback_item_entity_crosses` / `fallback_fast_projectile_swept_crossing` / `fallback_passenger_vehicle_stays_together` / `fallback_aperture_blocked_no_teleport`.
5. `core_without_ip_uses_fallback` (verify `ModList.isLoaded` guard path), `ip_orphan_sweep_removes_unknown_tag` (only when IP is on the GameTest dev classpath).
6. `saveddata_persists_gates_and_connections_across_reload` (reload SavedData from NBT, assert addresses stable).

### Cannot be verified headlessly — MUST be flagged manual
- Immersive Portals **visual seamlessness**, cross-dimension view rendering, frustum/clip-plane artifacts, client `GlobalPortalSyncPacket` on login (IP source even has a `// TODO @Nick1st - Actually sync` in client sync handler — a real risk).
- Client GUI layout, glyph font legibility, ghost-preview rendering, translucent horizon/kawoosh shader, sound playback.
- Felt responsiveness of `hasCrossPortalCollision`, exit camera roll (unit math proves orthonormal, only a human sees "upright"), elytra smoothness, and TPS with many open gates.
- SJ compat bridge (requires SJ 0.6.56 + JEI + Mekanism + CC:Tweaked loaded together in a real client).
- Manual test checklist to ship in `docs/TESTING.md`: two gates in same dimension, two gates across Nether/End, perpendicular facings, 4 player simultaneity, item/boat/minecart/arrow crossing, break-ring-mid-traversal, server restart with open gate, /reload, and IP-vs-fallback toggled.

---

## 6. Top risks + cut list

### Top risks (ranked)
1. **IP 6.0.7 NeoForge API + compileOnly resolution** (Modrinth maven coordinates, Cloth Config runtime dep, client global-portal sync TODO in IP itself). Validate in wave 2/7 before writing bridge logic.
2. **Exit roll / bidirectional geometry**: wrong `DQuaternion` leads to sideways or upside-down exits; must use frame-constrained `R_s` and test all facing pairs.
3. **Destination chunk loading** for unloaded gates in fallback mode (`ForgeChunkManager` API stability in 1.21.1); wrong handling spawns players in void/unloaded terrain.
4. **Ping-pong duplication / double teleport** between IP and fallback, and with passengers/items; mitigated by immutable `bridgeMode` + 20-tick cooldown + 1.25-block outward offset.
5. **Optional-mod classloader safety**: any core class signature referencing IP/SJ crashes plain NeoForge installs; enforce isolation + GameTest with both absent.
6. **Cold-start solo progression** (2 gates = 32 diamonds) and address-discovery soft-lock; mitigated by local DHD readout, visit book, and written-book backup.
7. **Headless verification gap** for all client-side/IP-rendering behavior; must budget explicit manual testing.

### Cut list — drop first in this exact order if schedule slips
1. `iris_block` + redstone iris toggle (SPEC stretch).
2. SJ compat bridge (wave 9; highest external API churn, optional soft dep).
3. `/vanillagate` commands (DHD GUI is the primary path; op convenience only).
4. Kawoosh shader / bulge animation / extra sound polish (keep flat translucent horizon + 0.6 s solid phase + one chime/hiss).
5. Written-book inscription backup (§1) — primary DHD local readout + visit book still covers all survival discovery.
6. Forced 5×5 chunk loading in fallback mode (reduce to 3×3 or require destination area loaded; keep IP `addGlobalChunkLoader` if IP present).
7. Exotic entity handling (boats/minecarts/projectiles) — keep players + `ItemEntity` + passive mobs, document the rest as known limitation.
8. Creative-only shortcuts ("All Gates", "Skip Kawoosh").
9. Fallback teleport *while IP is present* (keep dual-mode only for core-only installs; never cut fallback itself).

**Never cut**: vanilla-only recipes, 60-block ring + 9 chevrons + DHD multiblock, deterministic 7-glyph address + `SavedData` registry, bidirectional travel, orphan portal reconciliation, kawoosh non-traversability, optional-dep isolation.
