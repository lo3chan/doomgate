# C2ME-neoforge × Create Aeronautics / Sable — Upstream Issue Search

Date: 2026-12-26
Target pack mod: `c2me-neoforge 0.4.0-alpha.0.124` (MC 1.21.1, NeoForge)
Repo: `RelativityMC/C2ME-neoforge` (108 issues total as listed via `gh issue list --state all`)

## Search method

`gh search issues --repo RelativityMC/C2ME-neoforge <term> --state all` was not
needed for state (default returns both; all searched with `gh search issues`):

| Term | Hits |
|---|---|
| `aeronautics` | 4 |
| `sable` | 4 |
| `valkyrien` | 1 |
| `physics` | 1 (#74) |
| `create` | 1 (#74; broad search also surfaced #37, #67, #79, #88, #89, #98, #104, #106, #112) |
| `sublevel` | 0 |
| `sub-level` / `sub level` | 0 |
| `contraption` | 3 (#37, #74, #79) |
| `机械动力` (Chinese "Create") | 2 (#88, #89) |
| `analog` | 1 (#110) |
| `0.124` | 1 (#109) |

README (via `gh api repos/RelativityMC/C2ME-neoforge/readme`) has no
incompatibilities section / no list of known incompatible mods. No issue
templates directory (404). Release notes were not checked exhaustively.

## Relevant issues

| Repo# | Title | State | URL | Relevance to 0.124 / 1.21.1 |
|---|---|---|---|---|
| RelativityMC/C2ME-neoforge#110 | Effective chunkban when a player used an analog transmission from Aeronautics | **OPEN** (created 2026-12-20) | https://github.com/RelativityMC/C2ME-neoforge/issues/110 | **High.** MC 1.21.1 NeoForge, "Mod version: 0.4.0-ALPHA". Player placed/used Create Aeronautics analog transmission, then permanent server-thread hang whenever that chunk loads (effectively chunkbanned) until C2ME removed. Commenter notes rotation propagation touching another chunk thread-unsafely. Maintainer (`ishland`): "Looks like a bug in create that caused a infinite recursion. Might be worth bringing this to their attention." Not reproduced by reporter. No workaround provided; no fix yet. |
| RelativityMC/C2ME-neoforge#109 | Server thread hangs forever after some time with Create Aeronautics Discovery | **OPEN** (created 2026-12-16) | https://github.com/RelativityMC/C2ME-neoforge/issues/109 | **High.** Exactly MC 1.21.1, "Mod version: 0.4.0-alpha.0.124 backport devbuild (from modrinth)". Server thread stuck in `ServerChunkCache.instrumentAwaitChunk` ← `Level.getChunk` ← NeoForge `ForcedChunkManager.forceChunk` ← Create Aeronautics Discovery 2.4.0 `LoadChunkStep.forceTickets`. Maintainer: "looks like Create Aeronautics Discovery is trying to load too many chunks at once"; requested reproduction without C2ME / minimal modlist. Still open; no workaround posted. Similar to open #98 (AE2 blocking `getChunk` chunk unload). |
| RelativityMC/C2ME-neoforge#74 | C2ME breaks aeronautics contraptions when running on a dedicated server | CLOSED 2026-06-24 | https://github.com/RelativityMC/C2ME-neoforge/issues/74 | **High (historical, fixed).** MC 1.21.1, C2ME 0.4.0-alpha.0.104 and .109, Aeronautics 1.3.0. Symptoms: Create Aeronautics sublevels stop ticking internally — contraptions can't disassemble, redstone stops, balloons not detected, physics assembler/burner fails. Workaround/test toggle: `useLegacyScheduling` (set true on 0.4.0-alpha.0.109+1.21.1). Fixed by commit `057dc44de99f4cfa2b62a94de95443755abba6e0` published as 0.4.0-alpha.0.112+1.21.1 (Modrinth `GzlGNw5O`), which is included in 0.124. |
| RelativityMC/C2ME-neoforge#79 | Potential C2ME and Sable Incompatibility | CLOSED 2026-07-03 | https://github.com/RelativityMC/C2ME-neoforge/issues/79 | **Medium (historical, external).** MC 1.21.1 NeoForge, C2ME 0.4.0-alpha.0.113. Contraption disassembly crashes when active Create Deployers loaded: `java.lang.UnsupportedOperationException: Cannot change blocks in nonexistent plot holder` (thrown from Sable); dedicated server then hangs saving / watchdog crash. Removing C2ME avoids it. Maintainer attributed to Sable bug ryanhcode/sable#571, "doesn't look like our problem anyways". Not fixed in C2ME; relies on Sable fix. |
| RelativityMC/C2ME-neoforge#89 | 与机械动力：宇航学一同加载后进入世界崩溃 (crash on entering world with Create Cosmonautics) | CLOSED 2026-08-14 | https://github.com/RelativityMC/C2ME-neoforge/issues/89 | **Medium (historical, fixed).** MC 1.21.1, C2ME 0.118; Create Cosmonautics mixin conflict crashes on world load (Create-Cosmonautics#105). Maintainer linked fixed build 0.4.0-alpha.0.120+1.21.1 (Modrinth `kvrPcTsz`); Cosmonautics tracker confirms fixed on C2ME side in 0.4.0-alpha.0.120+1.21.1. Included in 0.124. Also duplicate/feature request #88 closed for no info. |
| RelativityMC/C2ME-neoforge#67 | when c2me install with voxy-aero and sable, can cause rander freeze and game tick freeze | CLOSED 2026-06-05 | https://github.com/RelativityMC/C2ME-neoforge/issues/67 | **Low.** MC 1.21.1, C2ME 0.3.0+alpha.0.91, Voxy + Sable + Aeronautics 1.2.1. Chunks stop loading while flying large airship, then tick freeze. Maintainer: lighting crash, not related to C2ME; "Not our problem". |
| RelativityMC/C2ME-neoforge#30 | Crash with VS2 on Neoforge 1.21.1 | CLOSED 2025-07-22 | https://github.com/RelativityMC/C2ME-neoforge/issues/30 | **Low / legacy.** MC 1.21.1, C2ME 0.3.0+alpha.0.71, Valkyrien Skies 2 dev build. Duplicate mixins (same functionality in both mods) cause world-load crash; VS2 1.21.1 unreleased. Fixed/expected on VS side; not present in 0.124 era. Related: ValkyrienSkies/Valkyrien-Skies-2#1245. |
| RelativityMC/C2ME-neoforge#92 | Used C2ME ... 100% World Loading Hang / "One Chunk Load Only" | CLOSED 2026-09-07 | https://github.com/RelativityMC/C2ME-neoforge/issues/92 | **Low (indirect, Sable-adjacent).** MC 1.21.1, 0.4.0-alpha.0.120. Root cause was "Slabbed" deadlock, not Sable. But thread reveals Sable-specific lighting mod guidance: Lucis is "horrifically broken and should not be used"; use ScalableLux with `config/fml.toml`: `dependencyOverrides.sable = ["-scalablelux"]`. Also black 0-light chunk sections with C2ME+ScalableLux/Lucis resolved by dropping Lucis. |
| RelativityMC/C2ME-neoforge#37 | Crash with Create contraptions | CLOSED 2026-02-17 | https://github.com/RelativityMC/C2ME-neoforge/issues/37 | **Low.** MC 1.21.1, C2ME 0.3.0+alpha.0.85, base Create elevator contraption disassembly crash. Suggested toggle `fixes.enforceSafeWorldRandomAccess` disabled. Older base-Create issue, distinct from Aeronautics/Sable. |

Non-relevant #60 ("can you check if its doing weird stuff with sable i have a
theory") was closed as an empty unfilled template (no logs, no symptoms).

### Parent C2ME-fabric cross-check (brief)

- RelativityMC/C2ME-fabric#386 "c2me caused the ValkyrienSkies ship to disappear" — OPEN, MC 1.20.1, C2ME 0.2.0-alpha11.13 (old; not 1.21.1).
- C2ME-fabric#203, #271, #440 — closed VS2/Eureka issues, all older Fabric/1.20.x-era.
- No C2ME-fabric issues for Sable (Sable is NeoForge-only per its distribution here).
- The NeonForge repo does not reference a parent issue for #109/#110; those are standalone.

## Symptom-steered search: block interactions / right-click / breaking on contraptions

Triggered by pack report: "block interactions on contraptions is broken" (right-click
use / break / punch on Create/Sable contraptions). Searched C2ME-neoforge all 112
issue+PR records (fetched via core API, grepped title/body/comments) for `interact`,
`contraption`, `right click`, `punch`, `break block`, `block break`, `interaction`,
`plot`, plus Sable repo all 1730 issues (title/body) and comments on 201
interaction-related Sable issues, and broad GitHub issue search for `c2me sable`,
`c2me contraption`, `c2me sable interaction`.

### Directly on-symptom issues

| Repo# | Title | State | URL | Relevance |
|---|---|---|---|---|
| ryanhcode/sable#798 | [1.2.2] Sublevel blockstate changes are logical but not visually updated until reload / rebuild | OPEN | https://github.com/ryanhcode/sable/issues/798 | **Closest match to "block interactions broken".** MC 1.21.1, Sable 1.2.2, Create Aeronautics 1.2.1; body modlist includes `c2me-neoforge-mc1.21.1-0.3.0+alpha.0.91.jar` (old version, pre-0.4.0). Symptoms: breaking blocks removes them logically/collision but visual block remains; lever state functions but model does not update; redstone/hop per/capabilities work; client-side sublevel chunk/section mesh invalidation or block-update packets not refreshing. **C2ME not named as cause** in body or comments (0 comments); no workaround/resolution. Not confirmed to affect 0.124. |
| ryanhcode/sable#727 | Weirdly specific situation that causes a desync with C2ME | OPEN | https://github.com/ryanhcode/sable/issues/727 | **Explicitly requires C2ME** (created 2026-05-03). Disassembling contraption with a supported block (torch/button/lever/pressure plate) next to assembler: supported block duplicates and next placed block **desyncs and does not appear clientside**; without C2ME dupe happens but desync does not. MC 1.21.1-era; no C2ME version stated; no workaround. Block-visual-desync symptom overlaps. |
| ryanhcode/sable#963 | Suddenly sublevels stop reacting/updating from interactions | OPEN | https://github.com/ryanhcode/sable/issues/963 | **Symptom match, different root cause.** Sable 1.2.2 + Create Aeronautics 1.2.1. Sublevels stop reacting/updating; breaking blocks doesn't really work; interactions wonky; `/data` shows server state correct but client stale; relog doesn't fix; console shows block entities "invalid for ticking" at plot coordinates. Root-caused in comments to **Chunk Sending** (`chunksending-1.21-2.9`) packet-rate queue, not C2ME; fixed by increasing Chunk Sending max chunk packets/tick (5→10). C2ME is not in the minimal modlist. Keep as differential diagnosis, not a C2ME bug. |
| ryanhcode/sable#780 | Block interaction broken with multiple mods | OPEN | https://github.com/ryanhcode/sable/issues/780 | **Symptom match.** Cannot insert/extract items or fluids by hand from Functional Storage drawers / Create Crafts & Additions rolling mill on contraptions. No modlist/C2ME mention, 0 comments, no version/state detail. Unclear relevance. |
| ryanhcode/sable#1517 | Weird behaviour and crash when loading sublevel | CLOSED | https://github.com/ryanhcode/sable/issues/1517 | **Symptom match.** Assemble ship → unable to interact with anything on it, contraption diagram inert; reload crashes. No C2ME mention in body/comments; unresolved attribution. |
| ryanhcode/sable#1406 | [NeoForge 1.21.1] Physics Assembler cannot be interacted with after assembly; raycast hits main level | OPEN | https://github.com/ryanhcode/sable/issues/1406 | **Adjacent.** Sable 2.0.3, Create Aeronautics 1.3.0. Physics Assembler UI unresponsive after assembly, raycast hits main level instead of sublevel. Cause is Sable raycast clip; report includes a client-only patch (ClipContext cast / `sable$setIgnoreMainLevel(true)`), no C2ME mention. |
| ryanhcode/sable#1704 | Only addRegionTicket is guarded in plots: removeRegionTicket unloads a ship's plot chunk | OPEN | https://github.com/ryanhcode/sable/issues/1704 | **Mechanism-adjacent, no C2ME mention.** `ServerChunkCacheMixin` only guards `addRegionTicket`; `removeRegionTicket`, `updateChunkForced`, direct `DistanceManager.addTicket/removeTicket` still affect plot chunks and can unload a ship's chunk (plot holder level 31→45, dropped), causing `acquireGeneration` NPE / chunkholder null. Any ticket-managing mod (incl. C2ME's rewritten chunk system) could interact with this unguarded path; not confirmed against C2ME in the issue. |

### C2ME-neoforge issues relevant to chunk-system rewrite / interaction

| Repo# | Title | State | URL | Relevance |
|---|---|---|---|---|
| RelativityMC/C2ME-neoforge#101 | ChunkTicketLevelUpdatedEvent is never fired (updateChunkScheduling overwrite) — breaks CC: Tweaked monitor ticks | CLOSED 2026-10-27 | https://github.com/RelativityMC/C2ME-neoforge/issues/101 | **Strong mechanistic confirmation** that `c2me-rewrites-chunk-system`'s `MixinThreadedAnvilChunkStorage` `@Overwrite`s NeoForge's `ChunkMap.updateChunkScheduling` and omits `EventHooks.fireChunkTicketLevelUpdated`. Visible effect: blocks/state changes never update for consumers relying on that event (CC: Tweaked monitors freeze, old picture persists even after relog). **Reported on 0.4.0-alpha.0.123; fixed in 0.4.0-alpha.0.124** (reporter verified 0 events on .123 → 36 on .124; maintainer published `VACgDPOc` 1.21.1). Any Sable/NeoForge logic depending on that event would also be affected on builds < .124, not .124. |
| RelativityMC/C2ME-neoforge#105 | Server thread parks forever in `instrumentAwaitChunk` mid-game — with zero errors logged | CLOSED | https://github.com/RelativityMC/C2ME-neoforge/issues/105 | 0.4.0-alpha.0.124, MC 1.21.1; two hangs in one evening. Workaround: `[chunkSystem] recoverFromErrors = true` verified mitigation. Hang, not interaction. |
| RelativityMC/C2ME-neoforge#100 | [1.21.1] Door Issues | CLOSED 2026-12-07 | https://github.com/RelativityMC/C2ME-neoforge/issues/100 | 0.4.0-alpha.0.122; doors bug out visually after teleporting between chunks; removing C2ME avoided. Closed after maintainer asked for minimal mod set; no confirmed root cause/C2ME link. Not Sable. |
| RelativityMC/C2ME-neoforge#98 | Server thread hangs forever when a chunk unload runs inside a blocking getChunk (AE2 cables) | OPEN | https://github.com/RelativityMC/C2ME-neoforge/issues/98 | Chunk-system deadlock with mods blocking on `getChunk`; same class as #109 (Aeronautics Discovery force tickets). Hang, not interaction. |

### Sable issues mentioning C2ME (non-interaction but relevant)

- ryanhcode/sable#571 (OPEN) / C2ME-neoforge#79 (CLOSED): `Cannot change blocks in nonexistent plot holder` (`ServerChunkCache.handler$sable$blockChanged`) crash during contraption disassembly + Create Deployer race; multiple commenters say disabling C2ME prevented it; C2ME maintainer pointed to Sable #571 as Sable-side ("doesn't look like our problem anyways"). Still open, persistent through Sable 2.0.5+ per comments. This is a block-change/plot-holder interaction bug.
- ryanhcode/sable#1411 (OPEN): Create: New Age `ServerChunkCache.blockChanged` → same nonexistent plot holder exception; reporter has C2ME 0.4.0-alpha.0.116 + Smoothchunk, not reproduced on demand.
- ryanhcode/sable#1272 (OPEN): Sable `LevelAccelerator.grabChunkFast` synchronous chunk gen on server thread enters C2ME `instrumentAwaitChunk` (C2ME 0.4.0-alpha.0.120); chunk-gen blocking/hang, not interaction.
- ryanhcode/sable#634 (OPEN): C2ME causes creative physics staff moved objects to resist/spring and fling; removing C2ME fixes; no workaround/version confirmed.
- ryanhcode/sable#1548 (OPEN): "c2me holding sable from crashing" — with C2ME disabled, physics assembler crashes server-side; parity oddity, not interaction breakage.
- ryanhcode/sable#514 (CLOSED): C2ME + Sable + Twilight Forest crash entering TF dimension.
- ryanhcode/sable#1351 (OPEN): ScalableLux / C2ME OpenCL accelerator declared conflict; workaround via `dependencyOverrides.sable = ["-scalablelux"]` / remove ScalableLux (same as C2ME #92).
- ryanhcode/sable#1594 / #1574 / #1292 / #1155 / #745 / #604 etc. mention C2ME only in modlists/logs/diagnostics, no interaction link.

### Hypothesis test: does `c2me_rewrites_chunk_system` break Sable plot-chunk/SublevelChunk/ChunkHolder behavior?

**Not established by any upstream issue.** No issue in either repo reports that
disabling C2ME's `rewrites_chunk_system` module fixes block interactions on
contraptions. Evidence for the mechanism is indirect:
- C2ME #101 proves the rewrite replaces `ChunkMap.updateChunkScheduling` and
  previously dropped NeoForge's `ChunkTicketLevelUpdatedEvent` (fixed in 0.124).
- C2ME's module contains `MixinChunkHolder`, `MixinThreadedAnvilChunkStorage`,
  `MixinServerChunkManager`, `MixinChunkTicketManager`, `MixinWorldChunk`;
  Sable 2.0.x has `PlotChunkHolderMixin` / `SubLevelChunkTickingMixin` /
  `ChunkMapSubLevelCompatMixin` / `ServerChunkCacheMixin` per local custom
  `sable_interaction_fix` and Sable #1704, so mixin/behavior overlap is
  plausible but unproven.
- Config: `config/c2me.toml` in 0.124 has **no toggle to disable
  `rewrites_chunk_system`** (only `[chunkSystem]` knobs such as
  `useLegacyScheduling`, `syncPlayerTickets`, `asyncSerialization`,
  `recoverFromErrors`, etc.). `c2me-neoforge-rewrites-chunk-system` is a
  separate nested mod jar (`c2me_rewrites_chunk_system`); disabling it requires
  removing/excluding that nested module or not loading C2ME, not a documented
  c2me.toml key. `chunkSystem.useLegacyScheduling = true` is the only upstream
  compatibility toggle mentioned for Aeronautics contraptions (#74) and is
  deprecated.
- Pack's existing `sable_interaction_fix-1.0.0.jar` (custom, author
  "Antigravity") already mixes into Sable interaction paths
  (`PlayerInteractionFixMixin`, `ServerPlayerGameModeMixin`, `PlotChunkHolderMixin`,
  `SubLevelChunkTickingMixin`, `ChunkMapSubLevelCompatMixin`,
  `ControlledContraptionEntityMixin`, `ClientPunchFixMixin`). Its existence
  indicates known Sable 2.0.x interaction bugs independent of C2ME; a targeted
  A/B test (C2ME on/off, then `chunkSystem.useLegacyScheduling`) is needed to
  attribute the pack symptom.

## Verdict

- **Known bug between C2ME-neoforge and Create Aeronautics / Sable? YES.**
  Two **open, unresolved** issues directly on 1.21.1 and the 0.4.0-alpha line:
  - **#109** (exact version `0.4.0-alpha.0.124`): server thread permanent hang (`instrumentAwaitChunk` / `getChunk`) caused by Create Aeronautics Discovery `LoadChunkStep.forceTickets` force-loading chunks; maintainer suspects mod loading too many chunks at once. Symptom: hang / world stops ticking; must force-quit. No fix; no workaround posted (maintainer asks to reproduce without C2ME / minimal modlist).
  - **#110** (0.4.0-alpha, 1.21.1): placing/using an Aeronautics analog transmission leaves an effectively chunk-banned area — server thread hangs forever whenever that chunk loads, until C2ME is removed. Maintainer suspects infinite recursion in Create; reporter notes rotation propagation cross-chunk access. Symptom: hang / chunkban; no workaround or fix.
- **Solved historical incompatibilities present in earlier 0.4.0-alpha builds but fixed before/at 0.120** (so 0.124 includes fixes):
  - #74 (Aeronautics sublevels tick-broken on dedicated server; fixed by `057dc44` in 0.112; interim toggle `useLegacyScheduling`).
  - #89 (Create Cosmonautics mixin world-load crash in 0.118; fixed in 0.120).
  - #30 (VS2 mixin crash on 1.21.1; VS-side, 2025).
  - #79 (Sable `nonexistent plot holder` crash on disassembly; attributed to Sable #571, external).
- **Sable-specific risk**: direct C2ME↔Sable crashes are not open in this repo; #79 was routed to Sable. However Sable brings lighting-mod compat quirks (use ScalableLux via `dependencyOverrides.sable = ["-scalablelux"]`, avoid Lucis / #92) and Sable-dependent Aeronautics addons are implicated in #109.
- **Workarounds:**
  - No confirmed C2ME config toggle for #109/#110. For #74 test `useLegacyScheduling = true` (old, fixed anyway). For #37 `fixes.enforceSafeWorldRandomAccess = false` (old base-Create). For Sable lighting black chunks: switch from Lucis to ScalableLux using the `fml.toml` dependency override in #92.
  - Operational mitigation for #109/#110: avoid/remove the triggering Aeronautics block (analog transmission) or the addon (Create Aeronautics Discovery), and/or remove/disable C2ME if the hang occurs; back up worlds.
- **Confidence:** High for the existence and status of #109/#110 (bodies, stacktraces, dates and maintainer comments fetched directly via `gh issue view`; exact 0.124 match confirmed in #109). Medium for root-cause attribution (both are open, maintainer has not found C2ME-side fix; one suspects mod bug). High that #74/#89 are fixed in 0.124. Low relevance for #30/#37/#60/#67.

- **Symptom-steered verdict (block interactions on contraptions):**
  - **No upstream issue directly confirms C2ME 0.4.0-alpha.0.124 + Sable 2.0.6 breaking right-click/break/punch on contraptions.** The closest reports are Sable #798 (visual blockstate updates stale on sublevels; C2ME 0.91 only in modlist, not blamed), Sable #727 (C2ME-required clientside block desync after disassembly), Sable #963 (interaction updates freeze, but root cause Chunk Sending, not C2ME), Sable #780/#1517/#1406 (interaction broken, no C2ME attribution), and Sable #571/C2ME #79 (plot-holder blockChanged crash, multiple users blame C2ME, maintainer says Sable-side; still open).
  - **Chunk-system rewrite hypothesis is plausible but unproven upstream.** C2ME #101 shows `c2me-rewrites-chunk-system` overwrote a NeoForge chunk-scheduling path and suppressed `ChunkTicketLevelUpdatedEvent` in 0.123 (fixed in 0.124); Sable relies on custom plot `ChunkHolder`/chunk-map behavior (Sable #1704), so an interaction is mechanistically credible. No report shows fixing it by disabling that module, and 0.124 has no config toggle for it — only deprecated `chunkSystem.useLegacyScheduling=true` or removing/excluding the module/C2ME. Sable #963/#798 also point to chunk-packet/chunk-update pipelines (Chunk Sending / visual sync) as a competing cause independent of C2ME.
  - **Confidence:** Medium that there is a real C2ME-related block-sync/plot-holder class of bugs on older builds (Sable #571, #727, #798, C2ME #101); Low that `rewrites_chunk_system` in 0.124 specifically causes the current pack's interaction failure without a local A/B test (C2ME off / useLegacyScheduling on).
