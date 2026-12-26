# Final program summary — Doomgate clean-room, Aeroscapes tune, SJ fork, nested fix, telemetry

Date: 2026-12-26. Consolidation writer: `FINAL-SUMMARY` (Muse).
Scope: entire program outcome across three repos, evidence-based from committed
docs and git history cited inline. Items requiring the user in-game or on host
`itso` are marked **USER-MANUAL / PENDING** — they have not been run headlessly
and are not claimed done.

Repos (do not merge the two Doomgate codebases):

| Repo | Remote | What it is |
|---|---|---|
| `vanilla-stargate` (this repo) | `lo3chan/doomgate` | Clean-room MIT Doomgate + all program docs |
| `aeroscapes-server` (`stargate-lab/aeroscapes-server` locally) | `lo3chan/aeroscapes-server` | Live-server pack snapshot (mods/config/client host-pack) |
| `doomgate-sj` | `lo3chan/doomgate-sj` | SJ-derived fork (CC BY-NC-SA 4.0), second implementation |

---

## 1. Clean-room Doomgate (`lo3chan/doomgate`, in `vanilla-stargate`)

**Status: shipped first. v1.0.0 released** — GitHub release `v1.0.0`
("Doomgate v1.0.0", published 2026-12-26T15:36:17Z, asset
`doomgate-1.21.1-1.0.0.jar`, 316,518 bytes; `docs/REPO-STATE.md` §5).
Jar SHA-256 `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69`
(`docs/REPO-STATE.md` §4 LFS spot-check; same oid in `aeroscapes-server`
`mods/doomgate-1.21.1-1.0.0.jar`). License MIT (`docs/RELEASE.md`, `:10`).

What it is (`docs/RELEASE.md` §6 notes draft; `docs/SPEC-V1.md` §6,
`docs/TESTING.md`):

- **Annulus gates:** buildable ring, 60-cell vertical annulus (51 Ring Blocks
  + 9 Rune Locksockets), 11×11 footprint / 7×7 aperture, Doom Dialer (DHD)
  GUI/keypad, kawoosh + green arcane horizon. Vanilla materials only; no
  custom ores/tools/mobs/glyph items.
- **FNV addressing:** deterministic FNV-1a over (dimension namespace/path,
  exact centre x/y/z) → 6 distinct runes of 36 + Point of Origin `0` as
  slot 7, dimension-aware; rebuilding at the same spot keeps the address
  (`docs/SPEC-V1.md` §6; `docs/TESTING.md:11` FNV-1a/golden-vector tests).
- **IP bridge + fallback:** optional Immersive Portals 6.0.7+ seamless travel
  (bidirectional invisible round global portal pair, diameter 6.5, radius-2
  destination chunk loader tagged `doomgate:<connectionUUID>`, reconciled at
  startup and periodically), and an instant fallback teleport when IP is
  absent/`ipBridgeEnabled=false`. Core works with zero other mods.
- **SJ-compat shim:** isolated optional `compat/sj` bridge (SJ 0.6.56+ soft
  dep, never required). IP/SJ types only inside `compat/` (grep gate,
  `docs/RELEASE.md` §1.2).

Release gates (`docs/RELEASE.md` §1.1, final v1.0.0 run): **90 JUnit tests**
(10 suites, 0 failures) and **39 GameTests** (9 classes;
`All 39 required tests passed :)`).

Current role — stated honestly: clean-room shipped first and is the gate mod
carried in the live pack snapshot (159 jars incl.
`doomgate-1.21.1-1.0.0.jar`; deploy path in `docs/DEPLOY-CHECKLIST.md`).
The SJ fork (§4) is a **second, independent SJ-derived implementation**; it
did not supersede the clean-room jar in the Aeroscapes pack, and the two
must not both be installed in one world ("pick ONE gate mod",
`docs/SJ-FINAL-REPORT.md` §7 at HEAD). Live deploy of the clean-room jar is
still **USER-MANUAL** via `docs/DEPLOY-CHECKLIST.md` (§8a below).

## 2. Aeroscapes tune stack (`aeroscapes-server`)

Source: `aeroscapes-server/TUNE-FINAL-REPORT.md` (finalized post-push at
`fb7760a`), which traces each item to its commit/review. Summary:

- **Audits → updates (16):** `6fd1377` updated 16 server jars (BetterEnd/
  BetterNether, Distant Horizons 3.5.0, Jade, Quark, Biome Replacer, C2ME
  alpha.124, Collective, Reconnectible Chains 3.0.0, Create Deep Seas,
  ModernFix, Moonlight Lib, MRU, Sound Physics Remastered,
  Supplementaries, WorldWeaver); 16/16 SHA-512 verified vs Modrinth.
- **Config/perf:** DH radii 4096→256 / real-time 256→64, DH threads/bandwidth
  (`3cb1198`); server.properties watchdog `max-tick-time -1→120000`,
  `rate-limit 0→1000`, `spawn-protection 0→16`,
  `entity-broadcast-range-percentage 100→75`, `view-distance 12→10`,
  `region-file-compression deflate→lz4` (`sync-chunk-writes` kept `true`);
  compass throttles and other reviewed tweaks (`TUNE-REVIEW-config-apply.md`).
- **IPConfig fix:** `dimStackPreset: null` was rejected by Gson and forced
  whole-config fallback (`Failed to load config ... IPConfig`); omitting the
  key entirely (`678aaf5`) made the tuned values live
  (`portalRenderLimit 200→100`, `indirectLoadingRadiusCap 8→4`, etc.).
- **JVM ZGC:** kept `-XX:+UseZGC -XX:+ZGenerational -Xmx6G -Xms6G`, added
  `ExplicitGCInvokesConcurrent`, `SoftMaxHeapSize=5G`, GC log directive
  (`3908112`; later absolute-path fix `4fb8318`, §6).
- **Orphan cleanup:** `439813a` removed 116 files / 50 orphan config entries
  (census 214 entries / 516 jar records, `TUNE-ORPHANS.md`); twin-config
  contradictions resolved in `00e70c7`.
- **`.jar.client` fix:** EMF/ETF/LootBeams moved from inert server
  `mods/*.jar.client` to `client/mods/*.jar` (`6ca3dc4`; AutoModpack
  `/mods/*.jar` never synced `.jar.client` names).
- **Nature's Spirit pin:** NS 2.4.3 renamed its package and broke
  `natures_delight`'s mixin (4 FATAL); reverted and pinned at **2.3.2**
  (`59c1d3a`, `TUNE-NS.md`). Revisit trigger recorded in
  `TUNE-FINAL-REPORT.md` §7.
- **FFAPI:** `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar` added
  (`e48638b`) so KitchenProjectiles 1.0.17 loads (initial attempt failed
  2 FATAL without it).
- **Boot trajectory (verified logs):** **38 → 33 → 29 → 28 → 25 → 7**
  `/ERROR]` lines, 0 FATAL throughout; final pushed tree
  `Done (13.824s), 7 ERRORs` (`boot-final2.log`), residual 7 benign
  (2× `sable_interaction_fix` manifest-parse, 3× RuntimeDistCleaner client
  classes, 1× lush tag, 1× sandbox-only e4mc).
- **DnT → Yungs swap:** retired 1.21.4 DnT jar to `mods_disabled/`, promoted
  `YungsBetterStrongholds-1.21.1-NeoForge-5.1.3.jar` (`b40217e`); the
  `dnt_stronghold_protected` ERROR disappeared.
- **Waystones + Waystone Towers removal:** jars + `waystones-common.toml`
  removed (`7daf687`, rebased from `cdebae2`), then 38 stale
  `waystones:*` entries pruned from `reliable_remover.json` and 44 keys from
  `submarine_hull.json` (`9c15056`); clean boot has 0 waystone mentions.
  Also: 4 `zzz_fix_*.zip` datapacks retained, 3 redundant paleoak overrides
  dropped (`a614545`, `9747b24`, `de63939`).
- **Vanilla docs closeout:** program docs live in `vanilla-stargate/docs/`
  (`DEPLOY-CHECKLIST.md`, `TELEMETRY-TRIAGE.md`, `REPO-STATE.md`, and this
  summary); pending-push accounting in §7.

Net pack state at tune-final: 159 server jars / 26 client jars / 301 config
files / 191 `global_packs` files / 4 zzz zips (`TUNE-FINAL-REPORT.md` P3;
counts re-verified in `docs/REPO-STATE.md` §4 / `docs/DEPLOY-CHECKLIST.md`).

## 3. Client crash fix — Sable `PlayerMixin` vs Immersive Portals

Root cause (`aeroscapes-server/TUNE-FINAL-REPORT.md` §5;
`CLIENTFIX-FORENSICS.md`): Sable `player_standup.PlayerMixin` (priority 1000)
and IP `MixinPlayer_Collision` (priority 1000) both target
`Player::canPlayerFitWithinBlocksAndEntitiesWhen` →
`MixinApplyError`/`InvalidInjectionException`, `Process exited with code 2`
in the user Prism log (2,998 lines, 0 OOM, GL 4.6 healthy). The
`immersive_portal_sable_bridge-0.1` jar was already loaded and is **not** the
fix (kept, monitor-only).

Fix: one-class hot-patch setting Sable `PlayerMixin` `@Mixin priority=1500`
(ascending application: 1500 runs after IP's 1000 `@Overwrite`, so Sable's
`@WrapOperation` targets the merged method). First shipped on Sable 2.0.6
(`9ba6ae9`, rebased from `a909278`; independent review **SHIP**,
`CLIENTFIX-REVIEW-D.md` at `fb7760a`). **Reapply per Sable version:** the
patch must be re-applied after any future Sable jar swap, and verified with
the `javap` check expecting `priority=1500`
(`TUNE-FINAL-REPORT.md` P4, `OPS-RUNBOOK.md` §3).

Superseded bundle: **Sable 2.0.7 hot-patched `priority=1500` + Sodium
0.8.15** (`3e52904`; details §5). Patched 2.0.7 jar SHA-256
`3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`
(13,035,749 B); Sodium 0.8.15 SHA-256
`2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a`.
The same commit updated the compat checker (`tools/check_mod_compat.py`),
and `3045a71` refreshed its prose note for the paired versions. Rule of
record (`aeroscapes-server/OPS-RUNBOOK.md` §3): never update Sable or
Sodium independently; re-check the pair (and Iris 1.8.14-beta.1) and
re-apply the hot-patch on any swap. User Prism launch verification of the
crash fix remains **USER-MANUAL** (§8b).

## 4. Doomgate-SJ fork (`lo3chan/doomgate-sj`)

Source: `docs/SJ-FINAL-REPORT.md` **at committed HEAD** (read via
`git show HEAD:docs/SJ-FINAL-REPORT.md`; a parallel agent edits the worktree
copy — its uncommitted text is not used here), plus fork commits.

Timeline:

1. **Phase 1 — names-only reskin** (`6762aa9`): display names in
   `en_us.json` only; modid stayed `sgjourney`.
2. **Phase 2a — rename** (`76a08b7`): `sgjourney` → `doomgate` everywhere
   (modid, package root `io.github.lo3chan.doomgate`, resource namespaces,
   lang keys); registry entry names kept. Review verdict PASS, no must-fix
   runtime residuals (`SJ-RENAME-REVIEW`). Consequence: MODID-derived
   saved-data/config filenames flip, so old SJ worlds/configs are orphaned.
3. **License hardening:** `5429aa1` shipped canonical CC BY-NC-SA 4.0 legal
   code (438 lines / 20,850 bytes) plus a defective-deed erratum inline
   (442 lines / 21,186 bytes at that commit); `78718fb` made
   `LICENSE.txt` pure canonical legal code and moved the erratum to a
   23-line `NOTICE` (upstream deed omits NonCommercial; legal code governs).
   License is **CC BY-NC-SA 4.0, never MIT** for the fork.
4. **Phase 2b — strip + rebalance** (`bd656b8`, plus NBT fix `c395e1b`):
   removed 9 planet dimensions + 10 dimension types (3 vanilla stubs +
   terra/nether/end regions kept), 7 mob entity types, weapons/19 armor
   pieces/tools, 9 ores + naquadah/trinium tech (fluids, generators, ZPM);
   FE flip option (a): `disable_energy_requirements` default
   `false→true`; DHD naquadah core/fuel-rod slots → inert placeholder.
   Recipes: **455 deleted / 113 kept** data recipe JSONs (568 parent;
   57 modified + 56 untouched; Java recipe classes counted separately).
   Balance: first gate pair ≈ **465 direct items / 27 diamonds**
   (`SJ-BALANCE`, exact PASS per `SJ-FINAL-REPORT.md` Appendix 7).
   Iris/transporter kept; `80187df` fixed `matter_projector`
   brass→andesite_alloy per `SJ-BALANCE` §3.4.
5. **EMI plugin (native, Phase 2c `ec70417`):** `@EmiEntrypoint`,
   `compileOnly` EMI (0 `dev/emi` classes bundled) because the pack ships
   EMI 1.1.24 and no JEI. Post-strip shipped categories are exactly two —
   Crystallizer + Advanced Crystallizer (liquidizing categories deleted
   with their blocks; `SJ-EMI-CLEANUP-REVIEW`).
6. **Iris renames** (`9a4736d`): iris items renamed to material names —
   `zanite_iris`, `brass_iris`, `andesite_alloy_iris`, `thallasium_iris`
   (4 items; inputs substituted, result ids kept per REVIEW2 exemption).
7. **Asset prune** (`3084a02` `[port-4]`): orphaned
   naquadah/trinium/planet assets + dead lang keys removed —
   `git show --stat` = **1,119 files changed (1,111 deletions, 8
   modifications)**. Scope reconciliation: the **1,108 assets deleted**
   (305 `.png` + 791 `.json` + 12 `.mcmeta`) plus **3 `.ogg`** sound
   deletions (`sounds/matok_{holster,fire,engage}.ogg`) = **1,111 D**;
   the **8 M** are 6 lang JSONs (`cs_cz`, `en_us`, `fr_fr`, `ja_jp`,
   `pt_br`, `ru_ru`) + `sounds.json` + `SoundInit.java` (dead-key edits).
8. **FINAL gates PASS** (`SJ-FINAL-REPORT.md` §6): clean build SUCCESS,
   JUnit PASS (`./gradlew test` SUCCESS; 8/8 invocations),
   `runData` SUCCESS with 0 naquadah/trinium generated files, fresh-world
   boots `Done` with 0 ERROR/FATAL, RCON command subset (version 23,
   settings, addresses, getAllStargates, debugInfo) exercised; jar
   contains 113 recipes and 0 planet dimensions. Client/visual/dial/travel
   items are USER-MANUAL (§7 of that report, criteria 11–17, 19, 25).
9. **Jar:** `doomgate-1.21.1-0.6.57-doomgate1.jar` SHA-256
   **`ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`**
   (10,237,259 bytes; recomputed `sha256sum` on disk = same 64-hex value,
   `docs/SJ-SHA-REVIEW.md`) at HEAD `3084a02`.
10. **USER-SMOKE corrected** (`79da1ff`): three false-fail traps fixed —
    8-chevron config gating, disconnect-side rule, creative-mode break —
    with follow-ups `0ab2787` (config path/settings format) and verifications
    `281c173`, `3467996`. `docs/USER-SMOKE.md` is the corrected manual
    checklist (all boxes still unchecked).

**Status: pushed, manual smoke pending user.** `3084a02` == `origin/main`
(0 ahead / 0 behind, clean; `docs/REPO-STATE.md` §2). No GitHub release
exists for `doomgate-sj` (0 releases; `docs/REPO-STATE.md` §5) — tagging
one is an open decision (§8e). The in-game `USER-SMOKE.md` pass has **not**
been run (**USER-MANUAL**, §8c).

## 5. Nested contraption rendering — analysis and shipped remedy

Symptom (`docs/NESTED-UPSTREAM.md`): Create contraptions mounted on Sable
ships (nested sub-levels) "do not visualize rotation/movement" — parts stay
visually static, invisible, or render on the wrong sub-level, vs. not
ticking server-side.

Static analysis (`docs/SABLE-NESTED-RENDER.md`): pose inheritance is one
level deep everywhere; nothing composes `parentPose * childPose` in client
code (a nested ship is a sibling plot with inherited velocity, R5 by
design). Ranked break-points: **R1** (MEDIUM-HIGH) own-motion frozen while
ship pose is correct — contraption local pose is driven by the controller
BE's synced client state, so a client plot-BE sync break freezes the visual
while hitboxes move; **R2** Flywheel contraption pose silently falls back
to plot coordinates when the per-plot render-info state was never created;
**R4** level-1 Flywheel BE embedding fragility. Discriminator table in
`SABLE-NESTED-RENDER.md` §6 (e.g. "rides ship but doesn't rotate, hitbox
does rotate" → R1; "only one ship's parts render" → R4/Simulated#1452 class).

Upstream evidence (`docs/NESTED-UPSTREAM.md`,
`docs/C2ME-AERONAUTICS-UPSTREAM.md`):

- **Simulated#1452** (exact-stack match, open): mechanical/block-entity
  parts only render in one sub-level — stack Sable 2.0.6, Sodium 0.8.13,
  Veil 4.3.2, Aero 1.3.2, Flywheel 1.0.6 `indirect`, NF 21.1.263.
- **Sable#1406** (adjacent, open): Physics Assembler interaction raycast
  hits the main level instead of the sub-level (use-clip) — evidence of the
  client sub-level interaction/pose class, **not** claimed as the render
  root cause.
- **Flywheel desync class:** Sable #1681/#1582 (client sub-level vanish/
  desync packets), #740/#1281/#302 (Flywheel backend workarounds in
  threads). C2ME and Clockwork were excluded for this symptom
  (`NESTED-UPSTREAM.md` verdicts 2–3); neither local fix mod addresses
  rendering.

Remedy shipped in `aeroscapes-server`:

- **Paired bundle** `3e52904`: Sable 2.0.6→2.0.7 (hot-patched
  `priority=1500`, §3) + Sodium 0.8.15 client. Prep facts
  (`docs/SABLE207-PREP.md`): 2.0.7 `PlayerMixin.class` is byte-identical to
  pristine 2.0.6, so the same ASM tool reapplies unchanged; bridge targets
  exist byte-identical; Sable 2.0.7's only render change vs 2.0.6 is
  **Sable #1707** (fancy-renderer quad-buffer leak + section lookup
  wrap-around), plus embedded Veil 4.3.2→4.6.0. Honest limit (both docs):
  #1707 is a plausible candidate, **not a confirmed fix** for nested
  rotation.
- **EntityCulling whitelist delivery:** `beff7b8` added the four Create
  contraption IDs to `entityWhitelist` in `config/entityculling.json`
  (removes EntityCulling's render cull for contraptions — the R3
  visibility-popping class; does not affect R1/R2/R4 or Sable's own ±2-block
  culling per `docs/NESTED-CONFIG.md` §4/§6). `390e399` shipped the client
  copy at `client/config/entityculling.json`; delivery to players requires
  the explicit pre-restart host-pack copy (`docs/DEPLOY-CHECKLIST.md` §3,
  `OPS-RUNBOOK.md` client-pack deploy note) — **USER-MANUAL/operator** (§8a).
- **Paired-version rule** recorded in `OPS-RUNBOOK.md` §3: never update
  Sable or Sodium independently (Sable 2.0.7 refuses Sodium
  `<0.8.14-beta.3+mc1.21.1`; embedded-Veil coupling); re-check Iris and
  re-apply the hot-patch on any swap.

**User in-game verify pending** (**USER-MANUAL**, §8b): nested contraption
rotation test (single vs two sub-levels; Flywheel backend isolation and
Sodium "Animate Only Visible Textures" off if it persists, per
`docs/DEPLOY-CHECKLIST.md` §4.4 / `docs/SABLE207-PREP.md` §5.5).

## 6. Live telemetry (2026-12-26, pre-fixes) — triage and runbooks

Source: user telemetry export (pack baseline `b42991f`), triaged in
`docs/TELEMETRY-TRIAGE.md`; live-side mirror
`aeroscapes-server/TELEMETRY-2026-12-26-PRE-FIXES.md`.

Findings → status (`docs/TELEMETRY-TRIAGE.md` table):

- **P1 (dominant):** `ImmPtlChunkTickets` **4,822** errors (~23–28/min
  steady, even in a lag-free Spark window where they were 100% of ERRORs;
  1,643 distinct coords, up to 18 repeats, all dimensions). Both IP
  chunk-loading flags true on live.
- **P2:** exploration stalls — `Can't keep up` ×68, worst 5,476 ms/109
  ticks, clustered on new-terrain push; 0 in the lag-free Spark window.
- **P3:** memory thin — heap `-Xmx6G` inside an 8.6 GB container, 83%
  (2 players) → 93% (3 players), ~1.8–2.0 GB non-heap. Limit-first rule:
  never raise heap inside 8.6G; container limit raise is a live-only edit.
- **P4/P5:** Waystones-removal residue self-healing (ignore); boot clean
  live (`Done (3.842s)`, 0 FATAL/mixin/config failures).

What was done repo-side:

- **IP ticket fix — repo-applied best-attempt (user-approved, applied and
  committed 2026-12-26 as aeroscapes `4c9fe0e`, pushed; runbook note `df8fbf6`):**
  `config/immersive_portals.json` now has `enableImmPtlChunkLoading=false` and
  `maxPortalLayer` **5→2** (`serverSideNormalChunkLoading` stays `true`).
  Sandbox-boot-verified: the same flip in the mirror boots clean
  (`Done (7.976s)`, same 7 benign ERRORs, 0 `Failed to load config`,
  0 `ImmPtlChunkTickets` in a playerless boot) — honest limitation: that
  proves only that the flipped config loads; portal/chunk-ticket behaviour
  under players is unproven. Effective on next deploy+restart; the live
  portal round-trip test is pending. **Rollback = restore BOTH values:**
  `enableImmPtlChunkLoading=true` **and** `maxPortalLayer=5` (recorded
  separately in `OPS-RUNBOOK.md` §3a steps 2 and 7).
- **GC log fix pushed:** `4fb8318` changed `server/user_jvm_args.txt` to
  `-Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M`
  (absolute path; was relative and stale live since 19:11 pre-final-boot).
  Sandbox-verified: 212,586-byte fresh `gc.log` (1,833 lines) written to the
  absolute path. Live deploy still pending (§8d); if still stale live,
  suspect a `JAVA_TOOL_OPTIONS` override (`docs/TELEMETRY-TRIAGE.md` Task B).
- **Container/env live-only notes:** repo has no compose/stack files; the
  8.6 GB limit and `VIEW_DISTANCE=12`/`SPAWN_PROTECTION=0` env-forcing live
  only in Portainer stack 125 on `itso`. Editing the repo
  `server.properties.example` does nothing live (`docs/TELEMETRY-TRIAGE.md`
  Task C).

Runbooks ready (operator action, not yet executed):

- **`OPS-RUNBOOK.md` §3a maintenance window (steps 0–9, one variable per
  restart):** step 0 backup/baseline (+ GC deploy verify) → step 1 container
  limit 8.6→12 GB (heap stays 6 GB) → **step 2 IP flag test**
  (repo-applied best-attempt per above — `enableImmPtlChunkLoading=false`
  + `maxPortalLayer` 5→2 in repo config, commit `4c9fe0e` pushed; at the
  window: deploy + restart + portal matrix OW↔Nether/Aether both ways,
  30–60 min; rollback = restore BOTH `enableImmPtlChunkLoading=true` and
  `maxPortalLayer=5`, even if errors drop but portals break, per §3a steps
  2 and 7) → step 3
  **C2ME jar park A/B only if step 2 left errors unchanged** → step 4
  `asyncSerialization=false` only if step 3 implicates C2ME → step 5 heap
  6→8 GB only after limit ≥12 GB (revisit `SoftMaxHeapSize`) → step 6
  `VIEW_DISTANCE` env 12→10 → step 7 optional portal-cost tuning → step 8
  optional/late `sync-chunk-writes=false` (not recommended) → step 9 24 h
  soak. Includes timestamped window-boundary notes and the helper-as-root
  ownership warning (250,012 root-owned files incident).
- **`docs/DEPLOY-CHECKLIST.md`:** repo→live sync per path map (mods 159,
  config 301, global_packs 191, 4 zzz zips, host-pack `client/` copy before
  restart — including `client/config/entityculling.json` and Sodium 0.8.15),
  key-by-key `server.properties` merge (real `rcon.password` preserved),
  **both-worlds backup** (Btrfs snapshot covers `aeroscapes_world` only;
  `aeroscapes_skyworld` + every other loaded world need explicit `cp -a`
  file copies), first-boot greps, and **rollback paths** (full rollback =
  mods+config+world together; keeping the current world ⇒ never remove the
  Doomgate jar with placed blocks).

**Status: runbook ready; the IP ticket fix is a repo-applied, pushed
best-attempt commit (`4c9fe0e`: `enableImmPtlChunkLoading=false`,
`maxPortalLayer` 5→2) and inert until deployed/restarted; the live
maintenance window itself — including the live portal round-trip test — is
an operator action (§8d), not done.**

## 7. Repo states (heads at write time)

Snapshot at write time 2026-12-26 23:53 UTC (`git fetch origin` then
`git log -1` and `git rev-list --left-right --count origin/main...HEAD` per
repo); heads below are a point-in-time snapshot and may move with parallel
agents. `vanilla-stargate` is a moving target (parallel review/correction
agents active); this fix commit lands on top of the vanilla head below, adding
one pending push.

| Repo | HEAD at write time | Subject | Ahead/behind vs `origin/main` |
|---|---|---|---|
| `vanilla-stargate` (`lo3chan/doomgate`) | `f3f27e4b0da9a3ec9b224760eb36b8580eaf164d` | `[docs][hy4.1-flash] Audit FINAL-SUMMARY pending actions completeness` | **47 ahead / 0 behind** (unpushed; +1 for this fix commit = 48 pending batch push) |
| `aeroscapes-server` (`lo3chan/aeroscapes-server`) | `ff96f40bd2f38d1d149eebfd292aca2e70a446bd` | `[tune] Runbook §3a: Step 2 body past-tense after repo-applied IP fix` | 0 / 0 (pushed, clean; IP-best `4c9fe0e` included) |
| `doomgate-sj` (`lo3chan/doomgate-sj`) | `3084a02ab33351e27e0ee543a3f8c069659cdd1e` | `[port-4] Prune orphaned naquadah/trinium/planet assets + dead lang keys (post-strip cleanup)` | 0 / 0 (pushed, clean) |

Caveat: these are write-time snapshots only; re-run `git fetch origin` +
`git log -1` on each repo immediately before any push/deploy decision.

Notes (from `docs/REPO-STATE.md`, re-verified heads above): aeroscapes LFS
202/202 files materialized with sha256 == LFS oid (zero mismatches);
`doomgate-sj` has 0 LFS files; `lo3chan/doomgate` has release `v1.0.0`,
`lo3chan/doomgate-sj` has 0 releases. Vanilla pending-push list: re-snapshot
`git log origin/main..HEAD` immediately before the orchestrator batch push
(this commit is **not** pushed — batch push at closeout, per instructions).

## 8. Pending user actions (exact list)

All items below are **USER-MANUAL / operator** and outstanding at write time.

a. **Deploy repo → live per `docs/DEPLOY-CHECKLIST.md`** (host `itso`):
   **precondition DONE ✓:** aeroscapes IP-best commit `4c9fe0e`
   (`enableImmPtlChunkLoading=false`, `maxPortalLayer` 5→2; runbook alignment
   `df8fbf6`, body past-tense `ff96f40`) is pushed — verified at write time
   (aeroscapes HEAD `ff96f40`, 0 ahead / 0 behind); then pull
   `aeroscapes-server` + `git lfs pull` and **record the deployed head sha**;
   0 players, `save-all flush`;
   pre-tune backup of mods/config/defaultconfigs/global_packs/
   resourcepacks/scripts/host-pack/properties **and both worlds**
   (`aeroscapes_world` Btrfs snapshot + `cp -a` copies of
   `aeroscapes_world`, `aeroscapes_skyworld`, and any other loaded world);
   sync `/data/mods` (159 jars: Doomgate 1.0.0, patched Sable 2.0.7
   `priority=1500`, FFAPI; no Waystones/Towers/DnT/Sable 2.0.6),
   `/data/config` (301 tuned files), `/data/defaultconfigs`,
   `/data/global_packs` (191), 4 `zzz_fix_*.zip`, `user_jvm_args.txt`,
   automodpack JSONs, `/data/logs` exists; key-by-key `server.properties`
   merge preserving the real `rcon.password`; **host-pack copy before restart**
   (`client/config/entityculling.json` + Sodium 0.8.15 into
   `/data/automodpack/host-modpack/main/`, stale 0.8.13/2.0.6 removed);
   clean restart; run the §4.2 log greps (Done, `iPortal Config Applied`,
   no mixin/FATAL, no space-location binding errors, recipe count, ≤7
   baseline ERROR signatures, 0 `doomgate:iris_block` warnings) and §4.3
   manifest checks.
   **Deploy rollback rule understood:** full rollback = mods + config + worlds
   together; keeping the current world ⇒ keep the Doomgate 1.0.0 jar (never
   remove the mod while clean gates are placed); Btrfs snapshot covers
   `aeroscapes_world` only, so `aeroscapes_skyworld` and any other loaded world
   must be restored from the §1 file backup.
b. **Prism stale-jar deletion + nested-contraption visual test:** with the
   game closed, delete stale `sable-neoforge-1.21.1-2.0.6.jar` and
   `sodium-neoforge-0.8.13+mc1.21.1.jar` from the Prism instance `mods/`
   if present (AutoModpack does not reliably delete them;
   `nonModpackFilesToDelete: {}`), confirm 2.0.7/0.8.15 + bridge jar present,
   launch once and grep clean; then in-game: rotate a ship bearing/drill
   contraption on a Sable sub-level (single vs two sub-levels) and confirm
   nested parts rotate/animate; if not, isolate Flywheel backend
   (`/flywheel backend flywheel:off|indirect|instanced`) and Sodium
   "Animate Only Visible Textures" off; set Prism heap 6144 MiB max /
   2048 MiB min (hygiene only, not a crash cause). Also do the Doomgate dial
   smoke (`docs/DEPLOY-CHECKLIST.md` §4.4).
c. **Doomgate-SJ `USER-SMOKE.md` in-game pass:** fresh world, install only
   the fork jar (`ede41ee6…`, one gate mod only), build gates A/B, dial
   A→B and B→A with travel both ways, error-feedback cases, disconnect
   (dialing-side), iris and transporter checks, break cleanup, commands
   smoke, and the EMI Crystallizer check — filling the §9 report table and
   sending `logs/latest.log` (`docs/USER-SMOKE.md`). Setup details: fresh
   world in creative with cheats/operator, confirm freshly generated
   `config/doomgate-common.toml` defaults (`disable_energy_requirements=true`,
   `generate_random_solar_systems=true`), `/give` the gate parts
   (`classic_stargate_ring_block` 14, `classic_stargate_chevron_block` 9,
   `classic_stargate_base_block` 1, `classic_dhd` 1); verify first-gate-pair
   cost ≈465 direct items / 27 diamonds. Not yet run in any form.
d. **Maintenance-window telemetry steps (`OPS-RUNBOOK.md` §3a, steps 0–9,
   one variable per restart):** step 0 backup/baseline + deploy GC args
   (`4fb8318`) and verify fresh `/data/logs/gc.log*`; step 1 container
   limit 8.6→12 GB in Portainer stack 125 (heap stays 6 GB; only if ≥~4 GB
   host RAM free); **step 2 IP flag test (repo-applied best-attempt, §6):**
   deploy the repo values (`4c9fe0e`; `enableImmPtlChunkLoading=false`,
   `serverSideNormalChunkLoading=true`, `maxPortalLayer` 5→2) live, restart,
   30–60 min with portal matrix (OW↔Nether, OW↔Aether, both directions) +
   fresh exploration, measure `ImmPtlChunkTickets`/min vs ~25/min baseline —
   the live portal round-trip test is pending;
   **rollback = restore BOTH values** (`enableImmPtlChunkLoading=true`,
   `maxPortalLayer=5`) if portals broken even if errors drop, per `OPS-RUNBOOK.md`
   §3a steps 2 and 7;
   **step 3 C2ME jar park A/B only if needed** (rows unchanged after
   step 2), then steps 4–9 as written in §3a.
   **Portainer live-only edits (stack 125 on `itso`; repo has no compose/stack
   files):** only the container memory limit (step 1: 8.6→12 GB) and
   env-forced `VIEW_DISTANCE` (step 6: 12→10) / `SPAWN_PROTECTION` (0→16) are
   editable live; editing repo `server.properties.example` does nothing live,
   and `VIEW_DISTANCE=12`/`SPAWN_PROTECTION=0` are re-written from container
   env every boot. Decide the `VIEW_DISTANCE` 12→10 and `SPAWN_PROTECTION`
   0→16 gameplay tradeoff (telemetry §10 item 5; operator's call).
   **Optional 900 s Spark profile** during a heavy/stalling exploration window
   (`rcon-cli "spark profiler --timeout 900"`; OPS-RUNBOOK §3a step 2;
   telemetry §10 item 4 — the last profile window was lag-free) to capture
   `Can't keep up` stall attribution. Known quirk (OPS-RUNBOOK.md:424-428): RCON `spark` CLI returns empty stdout, so drive/verify via log markers instead. **Helper-as-root guard:** future helper
   writes to `/data` must run as uid 1000 or `find /data -user root -exec chown
   1000:1000 {} +` afterwards (250,012 root-owned files incident; verify
   `find /data -maxdepth 2 -user root`).
e. **Optional / undecided:** (i) tag a `doomgate-sj` GitHub release
   (none exists; undecided); (ii) bump the fork version off
   `0.6.57-doomgate1` (`doomgate-1.21.1-0.6.57-doomgate1.jar` at HEAD
   `3084a02`; undecided).
f. **Fork-vs-clean-room deployment decision (`docs/FORK-DEPLOY.md`, commit
   `eef8470`):** before any swap, census the live world for placed
   `doomgate:gate_block`/`chevron_block`/`dhd_block`, stored clean item stacks,
   and `data/doomgate.dat` gate records; choose (a) swap
   `doomgate-1.21.1-1.0.0.jar` → `doomgate-1.21.1-0.6.57-doomgate1.jar` only if
   census = 0, or (b) keep clean-room live and trial the fork in a fresh world
   (also an MIT vs CC BY-NC-SA-4.0 license decision). Zero registry overlap:
   swapping with clean gates present **destroys** them (blocks/BEs are
   unregistered under the fork, `data/doomgate.dat` becomes an inert orphan —
   gates vanish, not convert); if swapping with clean gates present, follow
   the 7-step migration (backup, catalogue, dismantle/accept loss, swap both
   server and client jars and park clean config templates, test-boot a world
   copy, announce address reset, rollback); never remove the Doomgate 1.0.0
   jar with placed gates.

---

*Evidence rule: every sha/number above is traced to a doc or commit cited
inline (`docs/REPO-STATE.md`, `docs/RELEASE.md`, `docs/DEPLOY-CHECKLIST.md`,
`docs/TELEMETRY-TRIAGE.md`, `docs/SJ-FINAL-REPORT.md` at HEAD,
`docs/NESTED-UPSTREAM.md`, `docs/SABLE207-PREP.md`,
`docs/SABLE-NESTED-RENDER.md`, `docs/USER-SMOKE.md`, and
`aeroscapes-server` `TUNE-FINAL-REPORT.md`/`OPS-RUNBOOK.md`). Nothing
USER-MANUAL is claimed verified.*
