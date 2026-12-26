# Aeronautics / Sable (+ Clockwork) × C2ME — upstream issue search

Date: 2026-12-26. Searches via Modrinth API + `gh search issues` / `gh issue view`.
Pack stack under test: MC 1.21.1 NeoForge, `create-aeronautics-bundled-1.21.1-1.3.3`,
`sable-neoforge-1.21.1-2.0.6`, `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124`,
plus local `sable_interaction_fix-1.0.0`.
Steered symptom: **block interactions on contraptions broken** (can't use/break
blocks mounted on Sable ships/sub-levels), reported *with* the interaction-fix installed.

## Upstream repos (Modrinth metadata authoritative; jar tomls use placeholder URLs)

| Mod | Modrinth | Source / issues | Notes |
|---|---|---|---|
| Create Aeronautics 1.3.3 | `oWaK0Q19`, slug `create-aeronautics`, author ryanhcode / Simulated Team | `https://github.com/Creators-of-Aeronautics/Simulated-Project` (`source_url`+`issues_url`) | Bundled jar = Simulated+Aeronautics+Offroad. Body lists only Iris visual issue; no C2ME warning. |
| Sable 2.0.6 | `T9PomCSv`, slug `sable`, ryanhcode | `https://github.com/ryanhcode/sable` (toml agrees) | Physics engine under Aeronautics. Modrinth warning: "incredibly intrusive… prone to many compatibility issues". |
| C2ME alpha.124 | — | `https://github.com/RelativityMC/C2ME-neoforge` (toml `issueTrackerURL`) | Cross-checked there too; several direct hits below. |
| Pack "clockwork" 1.1.6 | `h3OPQqBm`, slug `clockwork_mod` | **none** — `source_url`/`issues_url` both null | See premise correction below. |

**Premise correction — pack Clockwork is NOT Create: Clockwork and NOT Sable-based.**
Jar authors "Xylonity, Joosh7889", dep only `knightlib [2.0.0,)`, content = Bonsai
trinkets (dragonfly mount, crossbows, flamethrower…). No Valkyrien Skies, no Sable.
Classic Create: Clockwork (`84USeAvk`) is ValkyrienSkies/Clockwork, Fabric/Forge,
MC ≤1.20.1 only — a different mod that is not in this pack.

## Searches run

- Sable repo: `c2me`, `chunk`, `aeronautics`, `interact`, `interaction`, `right click`,
  `block interaction`, `cannot break` (0), `punch`, `use block`, `reach`, `plot holder`
- Simulated-Project: `c2me`, `concurrently` (0), `chunk loading`, `chunk`, `crash`,
  same interaction terms, `c2me interact` (0)
- C2ME-neoforge: `sable`, `aeronautics`, `clockwork` (0), interaction terms
- ValkyrienSkies/Clockwork (for completeness): `c2me` (0), `interact`

## Issue table — interaction-on-contraption symptom first

Relevance = to "use/break blocks on Sable contraptions broken" on sable **2.0.6** +
c2me **alpha.124** specifically.

| Repo# | Title | State | Versions in report | Relevance |
|---|---|---|---|---|
| sable#1406 | Physics Assembler cannot be interacted with after assembly; raycast hits main level | open | Sable 2.0.3, Aero 1.3.0, NF 21.1.240 | **HIGH.** Empty-hand right-click never reaches `useWithoutItem`; normal clip hits main-level air, Sable-only hit unused. Commenter: "literally everything else… can't be interacted with unless the physics object becomes a stationary non-physics object." Client patch (2nd clip, `sable$setIgnoreMainLevel(true)`) validated but version-locked to Simulated 1.3.0; pack is 1.3.3. |
| sable#780 | Block interaction broken with multiple mods | open | none stated; body truncated | **MEDIUM-HIGH title, LOW evidence.** Hand insert/pull broken for Functional Storage Drawers etc.; AE2 paths fine. No versions/comments — corroborates pattern only. |
| sable#484 | pipes from pipez unable to be interacted with on physics objects | open | not stated | MEDIUM. After assembly: GUI/wrench unreachable, only break/place works. |
| sable#571 (+#465/#1092/#1096/#1635/#1733 cluster) | `Cannot change blocks in nonexistent plot holder` — disassembly vs Deployer race | open | 1.1.3 → still on **2.0.5, and 2.0.6** (2026-12-19 comment) | **HIGH for block-changing on contraptions.** Disassembly while any Deployer places blocks = crash. Reporters split: one says disabling C2ME stopped it (15 assemblies OK), others say persists w/o C2ME. C2ME aggravates/widens, not sole cause. |
| sable#1160 / #1272 | `LevelAccelerator.grabChunkFast` sync chunk-gen on server thread; "punching is suspected" | open | **2.0.3 + C2ME alpha.104; still on 2.0.5 + alpha.120** (fluid-spread trigger) | **HIGH, mechanism-level.** Every block change (incl. every punch/break near chunk frontier) samples neighbours; unloaded neighbour → synchronous `getChunk(create=true)` → `managedBlock` stall, minutes under C2ME async worldgen → watchdog kill. Fix suggested upstream (`getChunkNow`, skip unloaded) not landed; 2.0.7 notes don't claim it. Looks/feels like broken interaction + freeze. |
| Simulated#1483 | Sable **2.0.6**: "Body has been removed" handling `sable:punch_sub_level` | open | Aero bundled 1.3.2 + **Sable 2.0.6** + Rapier 2.0.6, NF 21.1.264 | **HIGH, exact-stack.** Punching a sub-level fails server-side (`applyImpulse` on removed Rapier body); server survives. Pack Aero 1.3.3 (one patch up), same Sable — no evidence 1.3.3 fixes it. |
| Simulated#1276 | Various interactable Create blocks don't work after assembling a large physics object | open | Aero 1.3.0, **C2ME alpha.107 in modlist** | MEDIUM-HIGH. Redstone-link freq assignment places block instead; hand crank spins forever; **persists in a brand-new world**. Reporter did not isolate C2ME — do not attribute to C2ME. |
| Simulated#1215 | unable to interact with blocks when seated on a simulated contraption | open | Aero 1.2.1, no C2ME in list | MEDIUM. Seated-only: valves/levers/typewriter unreachable. Upstream-inherent, not C2ME. |
| sable#963 | Suddenly sublevels stop reacting to interactions (breaks look client-only) | open | Sable 1.2.2 + **ChunkSending** | MEDIUM as pattern, **N/A as cause**: traced to ChunkSending per-tick packet cap starving Sable chunk packets (raising cap fixed it). Pack has **no** chunksending jar (verified) — excluded directly, but shows chunk-packet backlog mimics this symptom. |
| sable#1715 | Game crashes with breaking simulated blocks | open | Dec 2026, none stated | MEDIUM. Breaking sails/casings/copycats on contraptions crashes (no crash report generated). |
| sable#1257 / #627 | melee reach of mob on simulated object incorrect / sleeping-bag reach | open | — | LOW-MEDIUM. Reach math on sub-levels is upstream-flaky in both directions (too long here). |
| sable#240 | Non Functional Entity Block interactions (villagers/bees on sub-levels) | open | Apr 2026 | LOW-MEDIUM. Block-entity interactions on sub-levels nonfunctional generally. |
| Simulated#952 | Use/Place remapped off right-click doesn't interact as intended | open | — | LOW unless pack rebinds use. Assembler UI stuck + wand dead with alt-bind. |

### C2ME-specific issues (the ×C2ME question proper)

| Repo# | Title | State | Versions | Finding |
|---|---|---|---|---|
| C2ME#74 | C2ME breaks aeronautics contraptions on dedicated server | **closed** | Aero 1.3.0, C2ME alpha.104/.109, NF 21.1.234 | Sublevel internal ticks stop: can't disassemble, redstone dead, balloon undetected. ishland: try devbuild + `useLegacyScheduling`. Closed by commit `057dc44` "fix: bandaid for create aeronautics" → **alpha.112 devbuild (2026-06-24)**. Pack alpha.124 postdates it (presumed included; not binary-verified). |
| sable#634 | Incompatibility with C2ME | open, **no comments** | none stated; MP server | Creative-staff moving blocks gets spring resistance/fling **only with C2ME**; removing C2ME fixes. Untriaged. |
| sable#727 | Weirdly specific desync with C2ME | open, no comments | none stated | Supported-block dupe on disassembly + client desync of next placed block; desync requires C2ME. |
| sable#514 | Conflict between C2ME, Sable, and Twilight Forest | **closed** | Apr 2026, none stated | Crash entering TF dimension. Closed ~1 week later, no resolution text in thread. Weak evidence for current stack. |
| sable#1351 | Incompatibility with scalablelux/c2me opencl accelerator | open | Jul 2026 | GPU chunk-gen blocked. Comment: removing ScalableLux from Sable toml worked. Pack has no scalablelux/lucis (verified) → N/A now. |
| C2ME#79 | Potential C2ME and Sable Incompatibility | closed | C2ME alpha.113 backport | Same plot-holder crash on disassembly w/ active Deployers; removing C2ME prevented it. ishland closed → "Probably sable#571, not our problem." |
| C2ME#67 | c2me + voxy-aero + sable → render/tick freeze on airship | closed | C2ME alpha.91 | ishland: lighting crash, "not our problem", reproduce w/o C2ME. Dismissed. |
| C2ME#109 | Server thread hangs with Create Aeronautics Discovery | open | **C2ME alpha.124** (pack version), NF 21.1.268 | Server thread parked in `getChunk` via Discovery's force-ticket load. ishland: looks like Discovery loading too many chunks; try w/o C2ME. Different mod (Discovery), but proves alpha.124 still has getChunk-stall interactions on Aero-adjacent paths. |
| C2ME#110 | Effective chunkban after Aeronautics analog transmission | open | "0.4.0-ALPHA" unspecified | Server thread hangs every load of one chunk; removing C2ME fixed. ishland leans Create infinite-recursion; reporter suspects thread-unsafe chunk access. Vague. |

Counter-evidence (don't cherry-pick): sable#1548 — reporter says C2ME *prevented* a
physics-assembler crash (crash only with C2ME disabled), no versions given. And
sable#571 reporters exist on both sides of "without C2ME it still happens".

### Excluded / false positives

Aero#778/#632 (c2me only in pasted stack/modlist; #778 is the sable#571 exception,
#632 slime-ball crash, sable 1.1.3), Aero#546 (Leaves Be Gone, closed; commenter
guessed C2ME/Lithium), sable#261 (disconnects; c2me in modlist only),
sable#630 (CB Multipart — not in pack), C2ME#37 (Create *elevator* contraption
right-click crash, alpha.85, closed — not Sable sub-levels), C2ME#60/#92 (no sable
mechanism / Slabbed mod's fault), Simulated#1043 (VR-only chest access).

## Does the shipped `sable_interaction_fix` cover the upstream-known paths?

Jar inspection (class strings): hooks are Player reach (`blockInteractionRange`/
`entityInteractionRange`), `ServerPlayerGameMode` destroy path,
`ClientSubLevelPunchHelper.clientTryPunch` (client punch), `PlotChunkHolder` and
`LevelChunk` ticking vs C2ME's `WorldChunkExtension` duck, `ChunkMap`
visible/updating-chunk, and `ControlledContraptionEntity` block-entity lookup.
`defaultRequire=1` + successful boot ⇒ targets exist on sable 2.0.6; a silent
missing-target no-op is unlikely (toml range is sable `[2.0.0,)`, no upper bound).
Gaps vs upstream reports above: it does **not** hook the client use-item clip path
(sable#1406's failing path — only punching), and cannot fix sable#1160/#1272
(`LevelAccelerator` neighbour sampling runs on every block change server-side,
fix or not). Semantic mismatch 2.0.6↔2.0.7 can't be ruled out from tracker data;
2.0.7 release notes (2026-12-20) claim only entity-collision, chunk-attachment
saving, plot-unload events (Fabric), Jade — **no interaction/`LevelAccelerator` fix**.

## Verdicts per pair

- **Aeronautics × C2ME: CONFIRMED-BUGGY historically, residual risk open.**
  C2ME#74 (ticking stops on dedicated server) is the canonical case; band-aided in
  alpha.112, pack alpha.124 should contain it. But sable#571/#634/#727 remain open
  against Aero-stack + C2ME, and Aero#1276/#1215 show interaction breakage in the
  Aero layer itself (C2ME presence unproven there). Not a blanket incompatibility —
  the pair boots and runs; specific paths (disassembly, seated use, large-object
  assembly, deployer-adjacent block changes) are broken.
- **Sable × C2ME: CONFIRMED, strongest evidence, still open.**
  Multiple independent reports where removing C2ME removes the symptom
  (#634, #727, #571-for-some, C2ME#79/#110), plus the `LevelAccelerator` sync-load
  stall (#1160/#1272) that C2ME's async worldgen turns from hiccup into watchdog
  kill. Affects sable 2.0.3–2.0.6 + C2ME alpha.104–.124; no fix in 2.0.7 notes.
- **Clockwork × C2ME: N/A — wrong mod in pack.** Pack jar has no upstream tracker
  and no physics/chunk mechanism to conflict; classic Create: Clockwork has zero
  C2ME hits and isn't installed. No evidence either way; nothing to action.

## Workarounds (upstream-sourced)

1. **Remove C2ME** — only confirmed fix for sable#634/#727, partial for #571. Last resort.
2. **Stay ≥ C2ME alpha.112** for the Aeronautics bandaid (#74); try `useLegacyScheduling`
   (ishland's suggestion) if sublevel ticking stops on the dedicated server — verify the key in pack config.
3. **sable#1406 fix direction**: client-side second clip with `ClipContextExtension`
   `sable$setIgnoreMainLevel(true)` → `PHYSICS_ASSEMBLER_MANAGER`. Shipped external patch is
   locked to Simulated 1.3.0 (pack 1.3.3 needs a port); the local fix mod doesn't cover this path.
4. **Chunk-frontier stalls** (#1272/#1160): no config workaround upstream; suggested
   engine fix is non-loading neighbour lookup (`getChunkNow`). Avoid block changes/deployer
   activity at the loaded-chunk frontier near contraptions meanwhile.
5. **ScalableLux**: if added later, `dependencyOverrides.sable = ["-scalablelux"]` in
   `config/fml.toml` (ishland, C2ME#92); Lucis called "horrifically broken". Not in pack today.
6. ChunkSending cap raise fixes sable#963 — N/A, not installed; keep it that way.
7. Sable 2.0.7 upgrade is **not** evidence-based for this symptom (notes above).

## Suggested isolation test (not done here)

A/B on same world/ship: (a) C2ME removed, (b) interaction-fix removed, (c) seated vs
standing, (d) punch vs use vs break, (e) at chunk frontier vs fully loaded area.
Upstream predicts: use-on-assembler fails in all variants (#1406), break/punch stalls
only near frontier with C2ME (#1272), disassembly crash only with simultaneous
deployer activity (#571).
