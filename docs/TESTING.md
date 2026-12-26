# Doomgate — Testing & Manual Checklist

Automated tests prove **server truth**; a real client proves **visual truth**. Headless GameTests cannot render the horizon, run the Doom Dialer screen, or show Immersive Portals cross-dimension views, so every item in the manual checklist below must be checked on a client/server pair. See `docs/GAMETEST-HARNESS.md` for the harness recipe and `docs/REVIEW-*.md` for the reviews this checklist consolidates.

## 1. Automated coverage summary

**JUnit 5 (`src/test/java`, pure Java / `./gradlew test`):** 10 suites, **90 tests**, all passing (0 failures) in the v1.0.0 release run result XMLs (`build/test-results/test/TEST-*.xml`, 2026-12-26).

| Suite | Tests | What it proves |
|---|---:|---|
| `address.AddressCodecTest` | 12 | FNV-1a determinism, 6 distinct runes + PoO `0`, golden vectors, canonical round-trip, collision audit |
| `geometry.GateGeometryTest` | 8 | 60 band cells, 9 distinct in-band sockets, 37-cell aperture, 4-fold rotation closure |
| `multiblock.RingLayoutTest` | 5 | Ring/socket/aperture layout invariants |
| `travel.FrameRotationTest` | 15 | det=+1, `R·n_A=−n_B`, `R·up=up`, speed preserved, all 16 facing pairs, `mcYawDeltaDegrees` |
| `travel.SweptCrossingTest` | 15 | Front/back crossings, 50 blocks/tick tunneling, aperture 3.25 boundary, 20-tick cooldown, exit 1.25 |
| `travel.SableGuardTest` | 4 | Absent-Sable no-op, present-but-drifted fail-closed behavior |
| `data.RecipeIntegrityTest` | 6 | All ingredients `minecraft:`, exact 207-item gate totals, no ore/weapon registrations |
| `client.ghostpreview.GhostPreviewScoringTest` | 11 | Ghost-preview candidate inference and missing/misplaced cell classification (pure Java) |
| `compat.sj.SJFrameMathTest` | 12 | SJ bridge frame geometry: portal diameter clamping, `R·forward/up/right` rotation, quaternion columns |
| `stargate.IpPairRegistryTest` | 2 | Fail-safe IP pair-presence register/unregister/clear semantics for the fallback teleporter |

**Headless GameTests (`src/main/java/.../gametest` and `.../stargate`, namespace `doomgate`, `template="empty"`):** **39 `@GameTest` methods**, all 39 passed in the v1.0.0 release run `./gradlew runGameTestServer` (`run/logs/latest.log`: `39 GAME TESTS COMPLETE IN 7.743 s`, `All 39 required tests passed :)`).

| Class | Count | Test names |
|---|---:|---|
| `DoomgateGameTests` | 1 | `placedBlockIsPresent` |
| `RingGameTests` | 3 | `ringValidFormsAndRegisters`, `ringMissingOneBlockFails`, `chevronEmitsLight` |
| `GateLifecycleGameTests` | 5 | `formedRingRegistersAddress`, `breakingRingBlockUnregisters`, `beginDialOpensBothEnds`, `closeFromDestinationClosesBoth`, `dialUnknownAndSelfRejected` |
| `DialerGameTests` | 9 | `dialer_links_within_4_blocks`, `dhd_local_address_matches_codec`, `dial_unknown_address_no_connection`, `dial_known_opens`, `dialer_binds_on_use_within_6`, `breaking_bound_dialer_closes_gate`, `dialer_timeout_status`, `extend_adds_time`, `redstone_close_closes_gate` |
| `FallbackTravelGameTests` | 9 | `fallbackPlayerCrossesFront`, `fallbackCrossesBackEntry`, `fallbackVelocityAndYawTransform`, `fallbackCooldownPreventsPingpong`, `fallbackItemCrosses`, `fallbackApertureBlockedNoTeleport`, `fallbackExternalTeleportNoFalseCross`, `fallbackFastCross50PerTick`, `fallbackWideEntityCentreCrossing` |
| `IPBridgeGameTests` | 8 | `ip_bridge_creates_pair_on_open`, `ip_bridge_entity_crosses_seamlessly`, `ip_bridge_teardown_removes_pair_and_loader`, `ip_frame_rotation_quaternion_hand_checks`, `ip_bridge_entity_crosses_same_facing`, `ip_bridge_entity_crosses_reverse_direction`, `ip_bridge_server_stopping_tears_down_pairs`, `ip_bridge_startup_sweep_runs_when_disabled` |
| `SoundGameTests` | 1 | `soundEventsRegisteredAndTickerSurvivesTransitions` |
| `StargatePersistenceGameTests` | 2 | `saveddataPersistsGatesAndDirectory`, `gateStateTransitionsMatchSpec` |
| `StartupResetGameTests` | 1 | `startupResetClosesOpenGatesAndClearsConnections` |

Older agent review runs recorded **62/62 JUnit and 24 GameTests** (`docs/REVIEW-dialer.md` §2.4, `docs/REVIEW-teleporter.md` §6); subsequent fix waves expanded coverage to the v1.0.0 release-run counts above (**90 JUnit / 39 GameTests**, 2026-12-26).

**Harness caveats (from `docs/GAMETEST-HARNESS.md`, `docs/REVIEW-dialer.md` §2.4, `docs/REVIEW-teleporter.md` §5):**
- GameTests must live in `src/main/java` under `@GameTestHolder("doomgate")`; `runGameTestServer` only loads the main source set, and `neoforge.enabledGameTestNamespaces=doomgate` must stay aligned.
- Always grep the log for `All .* required tests passed` — Gradle can exit 0 when zero tests are registered (`IllegalArgumentException: No test functions were given!`).
- Headless GameTests use Pig proxies for player/travel cases; the real `ServerPlayer.teleportTo` branch is **not** exercised by automation. Packet-path security, client GUI layout/click handling, camera/rendering, and felt portal smoothness are manual-only.
- A fresh checkout needs `eula=true` in `run/eula.txt` before `./gradlew runServer`.

---

## 2. Manual checklist

### Group 1 — Client visual: horizon states & locksocket emissive

- [ ] `IDLE`: formed ring shows **no** horizon; dormant ring cells never draw. Expected: clean 7×7 aperture, gunmetal ring, dark recessed socket beds.
- [ ] `DIALING`: faint low-alpha gathering precursor inside the aperture. Expected: no hard pop into the kawoosh; 7-slot strip and lit keypad match entered runes.
- [ ] `GATEWARM` (12 ticks / 0.6 s): opaque center-outward kawoosh surge with outward bulge and `#C4FFE8` inner flash. Expected: entities cannot cross during the surge; no blue-dominant pixel.
- [ ] `OPEN` (front view): full-radius swirling translucent teal-green fire with crest highlights and socket pulse. Expected: green-dominant (`G > B > R`), animated UV scroll, ring occludes the rim, no Z-fighting or square texture edges.
- [ ] `OPEN` (back view): view from the opposite side of the same gate. Expected: equally bright, correctly oriented double-sided disc (`NO_CULL`).
- [ ] `CLOSING` (6 ticks): inward collapse with negative bulge and fade to void, then vanish on `IDLE`. Expected: traversal stops immediately at close start.
- [ ] Locksocket emissive feedback: emerald `#2FD47A` sequential ignition while dialing, 30-tick crimson `#C83232` flash on unknown/duplicate address, offline amber `#D08B2A` on offline/timeout. Expected: socket 0 (top) holds PoO; colors match `docs/THEME.md` §2; horizon equally bright in lit and dark areas (Sodium 0.8.13 + Iris 8.14).

### Group 2 — Dialer GUI & interaction

- [ ] Rune grid legibility: 6×6 keypad (1–36) + 7-slot strip (6 runes + PoO `0`) + status readout fit the 300×216 panel. Expected: every number, button label (`Local Gate`, `Dial`, `Clear`, `Close Wormhole`, `Known Thresholds`, `Extend +60s`), and THEME status line is readable at default GUI scale.
- [ ] `Local Gate` readout & clipboard: click with a bound gate. Expected: canonical 7-rune address shown and copied to clipboard; `No bound threshold.` when unlinked.
- [ ] Known Thresholds list: open overlay after connecting to a peer and after walking within 8 blocks of another gate. Expected: both addresses appear, scrolling works past 10 rows, clicking a row clears the strip and fills its 6 runes, PoO stays as slot 7.
- [ ] `Extend +60s`: button active only while `OPEN`; click at 300 s default. Expected: connection extends by 60 s on **both** ends, total lifetime capped at 600 s, repeated clicks beyond cap are no-ops.
- [ ] Proximity learn: walk within 8 blocks of a formed gate in the same dimension, then open a Dialer elsewhere. Expected: that gate's address is persisted in the directory across relog (no new item given).
- [ ] GUI click handling & packet security: press runes/dial/close/clear; with a hacked client send rune `0`, `37`, `-1`, another dialer's `BlockPos`, or out-of-reach coords. Expected: normal clicks drive server-authoritative state; invalid packets are silently ignored with no state corruption or teleport.
- [ ] Sensory/teardown cues: accepted-rune chime + `Locksocket <n> ignites.`, unknown-address hiss + crimson flash, `The threshold timed out.` on expiry, breaking a bound Dialer while `OPEN`, redstone signal on the DHD closing its gate (rising edge), Doom Dialer in the creative tab with its pedestal/sigil/mask texture. Expected: all present; gate closes on DHD break and on redstone power (a second pulse after collapse stays IDLE); timeout message shown.

### Group 3 — Immersive Portals seamless travel (IP 6.0.7-all + Cloth Config v15)

*Prerequisite: `immersive_portals_core` 6.0.7 (`-all` jar bundling `q_misc_util`) and Cloth Config 15.x installed; `ipBridgeEnabled=true`. IP's client global-portal sync is statically wired but visually UNVERIFIED (`docs/IP-API-SPIKE.md` §8).*

- [ ] Client sync on login: log in while a gate pair is already `OPEN`. Expected: both invisible global portals sync to the client; walking through is seamless immediately (no relog or chunk reload required).
- [ ] Same-dimension pair: dial two gates in the same dimension and walk both directions, front and back. Expected: view through the aperture is continuous, no screen flash, no push-back grace, correct facing/yaw on arrival.
- [ ] Cross-dimension pair (Nether and End): dial Overworld↔Nether and Overworld↔End with `allowInterdimensional=true`. Expected: cross-dimension view through the gate, seamless both-way travel, no desync or client dimension mismatch.
- [ ] Perpendicular facings (N↔E, S↔W): dial gates at 90°. Expected: camera yaw rotates by `mcYawDeltaDegrees()`, pitch unchanged, horizon upright, no roll.
- [ ] 4 players crossing simultaneously (same-dim and cross-dim). Expected: all four arrive on the exit side with no dupes, losses, or stuck clients.
- [ ] Items, boats, minecarts, and arrows crossing an IP gate. Expected: items/arrows cross; **ships/vehicles stay on their side** (exotic vehicle crossings are cut, `SERVER-COMPAT.md` §2); no crash or desync.
- [ ] Elytra / high-speed crossing & camera uprightness. Expected: smooth cross-portal collision and flight continuity; camera remains upright with no one-tick spin.
- [ ] Break a ring block mid-traversal (player standing in the aperture as the gate closes). Expected: portals + loader removed synchronously; player is not duplicated, lost, or stranded; IP-independent fallback does not double-process.
- [ ] Server restart with an open gate, then `/reload`. Expected: no connections auto-reopen, gates persist in `DoomgateSavedData`, startup sweep removes `doomgate:`-tagged orphan portals from IP SavedData, no stale portal view or phantom collision.
- [ ] Chunk-loader leak check after many dials (20+ open/close cycles, including cross-dim). Expected: destination radius-2 (25-chunk) loader is removed by reference on every teardown; forced chunks unload after close; tick time does not climb.
- [ ] Round global portal rendering in-game (spike §8 marked UNVERIFIED: IP's `convertNormalPortalIntoGlobalPortal` comment warns "global portal can only be square"). Expected: `makePortalRound` diameter-6.5 portal fits inside the 7-block aperture with no rectangular corner overhang; if it does not, log the upstream IP limitation.

### Group 4 — Fallback instant teleport (IP absent or `ipBridgeEnabled=false`)

- [ ] Player crossing front and back through an open fallback gate. Expected: arrival at `−s·1.25` outward on the exit side, yaw delta applied, pitch unchanged, no immediate re-trigger (20-tick cooldown).
- [ ] Item entities, passive mobs, and projectiles crossing. Expected: age/pickupDelay and projectile shooter preserved; count and velocity correct; no dupes.
- [ ] Elytra fast crossing (~20–50 blocks/tick). Expected: swept segment test catches the crossing without tunneling; no velocity corruption.
- [ ] Vehicle + passenger (boat/minecart) same-dimension crossing. Expected: root vehicle teleports once, rider stays seated; passenger camera yaw may snap one tick (documented limitation).
- [ ] External teleport near a gate (`/tp`, ender pearl, waystone warp) from one side of the plane to the other within one tick. Expected: `prevPos` invalidation suppresses false gate crossings (documented residuals for short `≤64` block player teleports / `setPos`-based mod teleports).
- [ ] Sable guard: stand/walk on a parked ship deck through the aperture, then step off and cross; repeat on a moving ship sailing through the gate line. Expected: **no teleport** while ship-associated (no rubber-band, no velocity spike); normal crossing once on foot.

### Group 5 — Stargate Journey compatibility (Wave 9, isolated `compat/sj`)

*Topology: the bridge pairs **SJ gate ↔ SJ gate** connections with invisible IP global-portal pairs — it listens for SJ `StargateConnectionEvent.Establish/Terminate`, and for each SJ connection creates an IP pair between that connection's dialing and dialed SJ gates (`compat/sj/SJPortalBridge.java`). It does **not** pair a Doomgate Ring with an SJ gate. Doomgate's own gates remain standalone.*

> **⚠ `CREATIVE_ONLY` return-trip warning (SJ 0.6.56 default):** SJ ships `config/sgjourney-common.toml` with `[server] two_way_wormholes = "CREATIVE_ONLY"` and `reverse_wormhole_kills = true`. On the dialed gate, a non-creative traveller walking back into the wormhole bypasses `StargateEvent.WormholeTravel` entirely and goes straight to `handleReverseWormhole`, which kills `LivingEntity` with `Float.MAX_VALUE` damage if SJ's candidate scan wins the tick race before IP transports the entity — there is no cancellable event for the bridge to suppress. For the manual test, either **set `two_way_wormholes = "ENABLED"`** in `config/sgjourney-common.toml` or **test return travel in creative mode**.

- [ ] With SJ 0.6.56+ and IP 6.0.7 installed, dial two **SJ** gates (same-dimension and cross-dimension) and walk through front and back in both directions. Expected: connection establishes via the isolated SJ listener, the invisible IP pair mirrors the SJ aperture, traversal is seamless both ways with correct exit facing/velocity on perpendicular gate orientations, and teardown releases both ends with no core classloading of SJ types.
- [ ] Kawoosh/iris/teardown/restart cases: before the SJ kawoosh completes, the horizon is solid (not teleportable); a closed SJ iris disables the IP pair; breaking/closing mid-traversal removes both portals synchronously with no dupes; a server restart with an open SJ connection re-pairs it via tick discovery (SJ does not re-fire Establish on restore).
- [ ] With `ipBridgeEnabled=false` (or IP absent): SJ gates behave exactly as SJ-only (native transport); with SJ absent: no startup crash or missing-class errors, Doomgate fallback works standalone.
- [ ] Boot with SJ + JEI + Mekanism + CC:Tweaked (and without IP). Expected: no startup crash, no missing-class errors when SJ or IP is absent.

### Group 6 — Server-specific: `aeroscapes-server` stack

- [ ] AutoModpack client sync: drop `doomgate-1.21.1-<version>.jar` (side `BOTH`) into server `mods/`, launch a client with AutoModpack. Expected: jar syncs to clients automatically; Doom Dialer GUI and horizon render on the client; no `side="SERVER"` mismatch.
- [ ] Skyworld gate pair (`aeroscapes_skyworld` and/or non-Overworld dimensions). Expected: dimension-agnostic FNV-1a addressing registers and dials across dimensions; seamless IP or fallback travel works.
- [ ] 162-mod boot with Doomgate added (`NeoForge 21.1.268`, JDK 25 runtime, `-Xmx6G`, ZGC), then soak with several open gates. Expected: clean boot with no fatal/missing-dep crash, stable TPS and memory, no modid/SavedData/cooldown collision (`doomgate` vs `global_portal`).
- [ ] Sable ship parked at/near an open gate, IP mode (with `immersive_portal_sable_bridge` 0.1): player on deck crosses, then close gate. Expected: player crosses alone, ship stays; ship still visible through the portal; no stuck-to-deck rubber-band and no saving-screen hang on disconnect (upstream bridge bug); plot chunks unload after close.
- [ ] Sable hull parked over the fallback exit gate (`ipBridgeEnabled=false`): cross to that exit. Expected: record outcome — push-out vs suffocation vs clean arrival; hull is invisible to vanilla anti-suffocation (`SERVER-COMPAT.md` §1/§7 W10-4).
- [ ] Sable interior-of-ship sail-through: an enclosed ship sails through the gate's world projection. Expected: no interaction, no crash, no stranded passengers (ships cannot travel through portals, `SERVER-COMPAT.md` §7 W10-10).
- [ ] Distant Horizons 3.4.1 LOD active while looking through an open cross-dimension gate. Expected: LODs render without permanent void/blank horizon, no DH "Immersive Portals Mixin Fail" warning; test `useCameraPositionForQualityDropOff=false` if portal LOD pop is objectionable; fallback cross to a far dimension re-syncs DH horizon with no chunk-loading stall.
- [ ] Waystone warp arriving inside a gate's influence AABB (both modes). Expected: no duping/loss; Doomgate's 20-tick travel cooldown stays independent of Waystone cooldowns.
- [ ] Mock-player IP crash note (dev-only, **not** a release item): `run/crash-reports/crash-2026-12-26_14.14.14-server.txt` and `..._14.16.43-server.txt` show `UnsupportedOperationException: Payload imm_ptl:dim_int_id_sync / i:r may not be sent to the client!` from IP mixins firing on synthetic GameTest mock players. Expected: does not occur with real connected clients; do not "fix" Doomgate for it.

### Group 7 — Known limitations (verify documented behavior, do not treat as bugs)

- [ ] **Vanilla-asset sounds:** five `SoundEvent`s (`kawoosh`, `gate_chime`, `gate_close`, `rune_lock`, `dial_error`) map to vanilla sound events (no custom `.ogg`); covered by `SoundGameTests`. Expected: dial/kawoosh/close/rune/error cues play via `GateSoundTicker`; no missing-sound log spam.
- [ ] **Wide entities:** crossing is tested on the root's position point (feet center) inside radius 3.25, not the AABB. Expected: an iron golem (1.4 wide) or ravager (1.95) triggers only when its center crosses; edges may clip ring blocks near the aperture rim, while the exit anti-suffocation test still uses the full AABB (`fallbackWideEntityCentreCrossing` asserts this).
- [ ] **Fallback movers faster than 64 blocks/tick:** `MAX_STEP = 64` bounds the fast-crossing prefilter. Expected: up to 64 blocks/tick (core tested at 50) crosses; faster movers may tunnel undetected.
- [ ] **Passenger camera yaw on fallback:** root vehicle rotations change, passenger yaws are not rotated; cross-dimension generic `Entity.teleportTo` / `ServerPlayer.teleportTo` unrides passengers. Expected: same-dim rider stays seated with a possible one-tick view snap; cross-dim vehicle drops passengers (documented deferral).
- [ ] **Ghost preview (client):** while holding a ring/locksocket block, a translucent overlay shows the best-matching ring candidates (missing/misplaced cells outlined; tied candidates suppressed). Expected: incomplete rings also show the server `INVALID` diagnostic (first failing cell); preview is client-only scoring over the same detector geometry.
- [ ] **Iris stretch cut:** `doomgate:iris_block` is cut from V1 (SPEC §17 first cut) and is not registered; no recipe, loot table, block tag, or lang key ships for it (the texture remains as an inert future asset). Expected: no iris block in creative tab or crafting output, and no `Unknown registry key ... doomgate:iris_block` boot log errors.
- [ ] **Sable exit hull blindness & guard fail-closed:** anti-suffocation cannot see pose-projected ship blocks, and if Sable is loaded with a drifted reflective API `SableGuard` treats all entities as ship-associated. Expected: fallback crossings are skipped (no wrong-space teleport) rather than corrupting plot entities; log shows the guard state under `debugLogging=true`.
