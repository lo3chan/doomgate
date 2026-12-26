# Doomgate fork — final report (SJ fork of Stargate Journey 0.6.57)

Status: **SKELETON — pending Phase 2b verification.** Landed phases are filled from the
reviewed docs cited inline; every post-P2b result is a numbered `PENDING-NN` placeholder
to fill from the committed P2b strip + `SJ-FINAL-VERIFY` run. Do not ship numbers from
mid-flight snapshots (tree was moving; see §4 note).

Repo split (do not merge): clean-room MIT `vanilla-stargate` (this repo) vs the fork
`doomgate-sj` (SJ-derived, CC BY-NC-SA 4.0). This report lives in `vanilla-stargate/docs/`
as the port-0 record; the fork code lives in `doomgate-sj`.

---

## 1. Summary

Doomgate is a fork of **Stargate Journey 0.6.57-alpha** (source `stargate-lab/StargateJourney`
@ `626edacb`, MC 1.21.1 / NeoForge 21.1.248, per `SJ-RENAME-MAP`), produced in phases:

1. **Phase 1 — names-only display reskin** (`6762aa9`): display names in `en_us.json` only;
   modid `sgjourney` unchanged (§2).
2. **Phase 2a — modid/package rename** (`76a08b7`): `sgjourney` → `doomgate` everywhere
   (modid, Java package root, resource namespaces, lang keys); registry entry *names* kept (§3).
3. **Phase 2b — strip + rebalance** (in flight at last snapshots; committed result PENDING):
   remove planet dimensions, mobs, weapons/armor, ores/naquadah tech; keep gates/DHDs/
   dialing/travel; substitute naquadah-family recipe ingredients per `SJ-BALANCE` (§4).
4. **Phase 2c — EMI plugin + license hardening** (`ec70417`, `5429aa1`, `78718fb`): native EMI
   recipe categories (pack has EMI, no JEI) and canonical CC BY-NC-SA legal code + `NOTICE` (§5).

License: **CC BY-NC-SA 4.0** (Attribution-NonCommercial-ShareAlike) — never MIT
(`SJ-FORK-NOTES`, `SJ-FORK-REVIEW`). Fork history at last landed docs:
`c22a414` baseline → `6762aa9` P1 → `76a08b7` P2a → `5429aa1` docs → `ec70417` P2c EMI →
`78718fb` docs. **Release status: PENDING-01** (P2b commit, final jar name/version + SHA-256,
push/release decision — `SJ-PUSH-PLAN` records `origin/main` still at `76a08b7`).

## 2. Phase 1 — display-name reskin (landed, `6762aa9`)

- Scope (commit stat): `en_us.json` reskinned (370 diff lines within a 1,228-key file)
  plus `README.md`/`gradle.properties` and a `gradlew` mode change (`100644→100755`);
  modid stayed `sgjourney`, mechanics/code/assets upstream.
- Effect preserved through P2a: `SJ-RENAME-REVIEW` §6 confirms en_us keys flipped to
  `*.doomgate.*` with the Phase-1 reskinned values kept (e.g.
  `"block.doomgate.universe_stargate": "Universe Doomgate"`); non-English locales keep
  original values under flipped keys.
- Lang baseline (upstream, `SJ-RENAME-MAP` §2a): 6 locales, 5,402 `.sgjourney.` key segments
  (en_us 1,225; cs_cz 1,177; ru_ru 1,124; pt_br 665; ja_jp 613; fr_fr 598).
- Jar/boot evidence for P1 itself is not recorded in the reviewed docs: **PENDING-02**
  (archive jar name + boot log line if relied on for release notes; P2a boot evidence in §6).

## 3. Phase 2a — modid/package rename (landed, `76a08b7`)

Map (`SJ-RENAME-MAP`): 685 Java files, 2,817 own-package import lines, 695 `"…sgjourney…"`
literals, 10,469 `sgjourney:` refs in resource JSON, 5,680 `.sgjourney.` segments,
4,714 files under `src/`. MODID is a single constant (`StargateJourney.java:112`).

Review verdict (`SJ-RENAME-REVIEW`): **PASS, no must-fix runtime residuals.**
Diffstat 7,135 files changed (4,736 vs parent 4,737 tree files; −1 = deleted
`publish.config.json`); entry names kept (`doomgate:universe_stargate`, …), published
ids/`publish.config.json` removed pending new platform ids. Coords:
`mod_id=doomgate`, `mod_group_id=io.github.lo3chan.doomgate`, `mod_name=Doomgate`.

Accepted residuals (cosmetic/internal, review §2): all 549 `.sgjourney.` hits are
`common.sgjourney` package/import lines (`common/sgjourney/**` subpackage, 90 paths); identifiers
`StargateJourney` class, `sgjourneyLocation()`, `SGJourney*` classes; internal tag
`doomgate:is_sgjourney`; one log-only `"SGJourneyTransporter…"` string; 5 external
`net.povstalec.stellarview.*` imports, 18 `@author Povstalec` comments, 1 docs URL.
Easy-miss singles all flipped: `MODID`, `RegionUpdateHelper:129` bare `"doomgate"`,
`doomgate-client.toml`/`doomgate-common.toml`, 2 `.mtl` refs, `logoFile="doomgate_large.png"`.
Consequence (map §1b): MODID-derived saved-data/config filenames flip, so existing SJ
worlds/configs are orphaned — fork-acceptable, state in release notes.
Known doc-only leftover at review: fork `README.md` still carried Phase-1 text
("Mod ID remains `sgjourney`") — flagged in `SJ-RENAME-REVIEW` §8; docs commits
`5429aa1`/`78718fb` supersede the modid claim (verify README counts finally: PENDING-16).

## 4. Phase 2b — strip + rebalance (PENDING — fill after P2b lands)

Plan sources: `SJ-STRIP-MAP` §6 (steps 1–7) as amended by `SJ-STRIP-REVIEW` §7, recipes per
`SJ-BALANCE` §2–§4. Mid-flight snapshots (`SJ-P2B-MIDFLIGHT`, `SJ-P2B-RECHECK`, HEAD
`78718fb`, worktree only, 1,229 status lines at recheck) observed steps B–F done, G in
flight, with open items below — these are **snapshots, not results**. Fill every cell from
the committed P2b tree + final-verify evidence (commit: `PENDING-03`):

| # | Item | Expected per plan (map/balance/review) | Result |
|---|---|---|---|
| 1 | Dimensions removed | 9 planet `dimension/` + 10 `dimension_type/`, 9 planet SpaceLocations, 10 planet AddressRegions, planet biomes/worldgen/sky code deleted; keep 3 vanilla stubs + `terra/nether/end` regions + `universal` defaults (no network Java surgery) | PENDING-04 |
| 2 | Mobs removed | 7 entity types (2 projectiles + 5 living), entity classes/renderers/models/`Layers`, capabilities, mob structures' spawners deleted; gate/dialing code untouched | PENDING-05 |
| 3 | Weapons/armor/tools removed | Staff/matok, arrows, swords; 19 armor; naquadah/trinium tools; keep 6 vanilla gravers; TabInit icons/body repointed in same pass | PENDING-06 |
| 4 | Ores/materials/tech removed | 9 ores + 4 raw/pure blocks, spire worldgen bootstrap **and** 4 static JSONs, naquadah/trinium items/blocks/fluids/cables/generators/liquidizers/ZPM deleted | PENDING-07 |
| 5 | FE flip | `server.disable_energy_requirements` default `false→true` (power-free option a) **or** tested FE substitute (option b); fresh config shows `true`; gates dialable past kawoosh | PENDING-08 |
| 6 | DHD slots | Classic DHD hardcoded naquadah core/fuel-rod slots (`ClassicDHDBlock.java:235`, `ClassicDHDEntity.java:83`, `DHDCrystalMenu` fuel-rod routing) removed/substituted; empty slots OK only under power-free | PENDING-09 |
| 7 | Recipe substitutions | 455 deleted-output recipes (`SJ-BALANCE` §4); **58** kept-output recipes needing substitution (review-corrected: 45 − 2 liquidizing + 15 fluid-only crystallizing), incl. water (basic) / lava (advanced) crystallizing, brass/PRQ/zanite/ambrosium/diamond map, iris remaps; `CrystallizingRecipe.java` default-fluid flip (`WATER`/`LAVA`) (`SJ-FINAL-VERIFY-REVIEW` §4.6) | PENDING-10; default-fluid flip PENDING-25 |
| 8 | Cartouche tables | `cartouche_{overworld,buried_gate}` rewritten off deleted `sgjourney:abydos` to vanilla dims (`minecraft:the_nether`/`the_end`/overworld) — prune-alone leaves empty tables (`SJ-STRIP-REVIEW` §2) | PENDING-11 |
| 9 | `#c` umbrella tags | 5 files (`buckets, ingots, nuggets, purified_ores, raw_materials`) pruned of 9 plain refs to deleted naquadah tags — still present at recheck snapshot | PENDING-12 |
| 10 | Goauld NBT outcome | Structure NBT scrub complete incl. binary palettes (`sgjourney:` → `doomgate:`) | PENDING-13 — snapshot only (recheck 21:41Z): 5 `goauld_temple` NBTs still carried `sgjourney:liquid_naquadah`/`naquadah_power_cell` |
| 11 | Compile/build | `ProtectedBlock.java:10` unused import of deleted `AbstractZPMHolderEntity` fixed (only unresolved import at recheck); `./gradlew build` green | PENDING-14 |
| 12 | Step-7 data cleanup | Loot tables (snapshot 185 D/2 M; balance/map ~182 removed-family), advancements (snapshot 32 D/5 M vs map's 38; deleted/kept set reconciled), Patchouli data (snapshot 10 D), 9 non-naq removed mob/armor recipes, non-`#c` tags (16 doomgate item tags rewritten to optional refs; dead `incorrect_for_*`/`trinium_arrow_can_break` tags; no dangling refs) | PENDING-21 |
| 13 | Datagen/`runData` bootstrap | Spire bootstrap removed from `FeatureInit`/`PlacedFeatureInit` + 4 static spire JSONs deleted; `./gradlew runData` regenerates zero naquadah configured/placed features (`SJ-FINAL-VERIFY-REVIEW` §4.4) | PENDING-22 |
| 14 | Client/asset smoke | Missing models/textures on substituted items; EMI/JEI GUI functional (`SJ-FINAL-VERIFY-REVIEW` §4.8) | PENDING-23 |
| 15 | Commands smoke | `/doomgate stargateNetwork` (`address`/`extragalacticAddress`/`debugInfo`), corrected `gene <target> add <type>` syntax (`SJ-FINAL-VERIFY-REVIEW` §1) | PENDING-24 |
| 16 | Crystallizing default fluid | `CrystallizingRecipe.java` default-fluid flip `WATER` (basic)/`LAVA` (advanced) verified (`SJ-FINAL-VERIFY-REVIEW` §4.6) | PENDING-25 |

Also confirm at P2b commit (mid-flight flags, not results): `ad_astra` glacio stub deletions
(deliberate extra-scope, auto-region fallback), `GOAULD_TEMPLE`/`JAFFA_HOUSE` mob-free shells
retained vs map's delete, `.port2b_tmp/` scratch excluded, lang/asset orphans
(0 lang files touched; 938 naq/trinium-named asset files at snapshot) disposition **PENDING-20**.

## 5. Phase 2c — EMI plugin + license hardening (landed, with P2b sequencing)

EMI (`ec70417`, reviewer verdict **SHIP** in `SJ-EMI-REVIEW`): native plugin
(`@EmiEntrypoint`, `compileOnly` EMI, 0 `dev/emi` classes bundled) because the pack ships
EMI 1.1.24 and no JEI — SJ's JEI-only plugin never registers there (`SJ-EMI-NOTE`:
26 custom recipe JSONs + 2 `nbt_retaining` unreachable as-is). At `ec70417` it registered
4 categories (crystallizing, advanced_crystallizing, naquadah_liquidizing,
naquadah_heavy_liquidizing), javap-verified against the exact pack jar; known accepted gap:
`nbt_retaining_shaped_recipe` (2 recipes, JEI parity). Post-P2b the liquidizing categories
must be stripped with their blocks/types — worktree cleanup verified complete
(`SJ-EMI-CLEANUP-REVIEW`: 0 liquidiz refs in `compat/emi`, dead-guard nit retained harmless),
but the **final shipped category set + build with EMI present/absent is PENDING-15**
(expected: crystallizing + advanced only).

License (PASS in `SJ-LICENSE-REVIEW` / `SJ-LICENSE-REVIEW2`): `5429aa1` shipped canonical
CC BY-NC-SA 4.0 legal code (438 lines / 20,850 bytes) plus a 3-line erratum + blank
separator — `LICENSE.txt` at that commit was 442 lines / 21,186 bytes — + README;
`78718fb` hardened it — pure canonical `LICENSE.txt` at 438 lines / 20,850 bytes
(byte-identical to `legalcode.txt`, erratum moved to `NOTICE`), 23-line `NOTICE` (© Povstalec, upstream source,
defective-deed erratum: upstream deed omits NonCommercial, legal code governs), README
`SPDX-License-Identifier: CC-BY-NC-SA-4.0`. Open flag: NOTICE "changes made" listed the
strip before any P2b commit existed (`SJ-LICENSE-REVIEW2` §3) — becomes accurate only when
P2b lands; final NOTICE/README tense + counts **PENDING-16**. Platform note (not CC law):
Modrinth/CurseForge fork eligibility ("substantially divergent" / permission) is separate
from CC rights (`SJ-FORK-REVIEW` §2).

## 6. Verification evidence (per phase; final verification PENDING)

| Phase | Build | Boot | Tests / other evidence | Source |
|---|---|---|---|---|
| P1 reskin `6762aa9` | PENDING-02 | PENDING-02 | reskin diff: en_us values + `README.md`/`gradle.properties`/`gradlew` mode (`100644→100755`); see §2 | commit stat `6762aa9`; `SJ-RENAME-REVIEW` §6 |
| P2a rename `76a08b7` | — (review greps) | `run/logs/2026-12-26-1.log.gz`: `Done (9.973s)!` (L69) + `Enabled Gametest Namespaces: [doomgate]` (L71) | PASS: 0 `sgjourney:` / 0 `.sgjourney.` in resources, inner dirs/counts match | doomgate-sj P2a boot log (`run/logs/2026-12-26-1.log.gz`); `SJ-RENAME-REVIEW` |
| P2b strip | PENDING-14 | PENDING-17 | Static scans only at snapshot (0 dangling init fields; 1 compile break); no build run in parallel tree | `SJ-P2B-MIDFLIGHT/RECHECK` |
| P2c EMI `ec70417` | built jar `doomgate-1.21.1-0.6.57-doomgate1.jar` (5 `compat/emi` classes, 0 `dev/emi`) | n/a (client EMI, compileOnly) | API/semantics javap-verified vs pack jar; worktree liquidiz cleanup 0 hits | `SJ-EMI-REVIEW`; `SJ-EMI-CLEANUP-REVIEW` |
| License `5429aa1`/`78718fb` | n/a | n/a | Byte-identical canonical legal code; erratum + SPDX checked | `SJ-LICENSE-REVIEW(2)` |
| Final | PENDING-17 | PENDING-17 | 18 criteria in `SJ-FINAL-VERIFY` (45b72ed) **under correction** — review found missing EMI/boot-binding/datagen/`#c`/recipe/client checks; corrected count + pass/fail PENDING-17. SJ ships 0 gametests; 2 JUnit classes / 2 parameterized methods / 8 invocations (`SpaceLocationTest`, `TrinaryTest`, KEEP) — zero-test `runGameTestServer` exit-0 trap applies | `SJ-FINAL-VERIFY(-REVIEW)`; `SJ-GAMETESTS` |

Manual in-game smoke result (gate build/dial/travel/iris/transporter/break — §7):
**PENDING-18** (iris/transporter survival outcome **PENDING-19**).

## 7. User manual steps

**Install — pick ONE gate mod.** Replace the `sgjourney` jar with the Doomgate jar
(`mods/`); do not install both. The modids differ (`doomgate:*` vs `sgjourney:*`, so
NeoForge will not flag a duplicate modid) and the two can technically coexist, but the
fork is a different design — after P2b it lacks SJ dimensions/mobs/weapons/ores, so both
installed is content-divergent; pick one per world. Existing SJ worlds/configs do not carry over (saved-data filenames are
MODID-derived; configs are now `doomgate-common.toml`/`doomgate-client.toml`), so start
a fresh world or expect orphaned SJ data. EMI users: crystallizing recipes appear under
the Doomgate EMI categories (server-safe when EMI absent).

**Build a classic gate (24 blocks, one plane, 7×7):** 14 `classic_stargate_ring_block` +
9 `classic_stargate_chevron_block` + 1 `classic_stargate_base_block` in this pattern
(`R`=ring, `C`=chevron, `B`=base, `.`=air), base at bottom-centre facing you; empty
aperture/corners or assembly refuses with "Incorrect setup". Right-click the base
(empty hand) to assemble, place `classic_dhd` in front on the same level, facing the gate
(≤16 blocks), right-click its top to open the dialer.

```text
y=6:  .  C  R  C  R  C  .
y=5:  R  R  .  .  .  R  R
y=4:  C  .  .  .  .  .  C
y=3:  R  .  .  .  .  .  R
y=2:  R  .  .  .  .  .  R
y=1:  C  R  .  .  .  R  C
y=0:  .  R  C  B  C  R  .
```

Costs after rebalance (design, `SJ-BALANCE` §3; verify in-game): first pair = 2 classic
gates + 1 `classic_dhd` ≈ 465 direct items / 27 diamonds (ring yield 2; water-based
crystallizing, then lava for advanced).

**Dial/travel smoke:** click the 6 symbols + Point of Origin `0` on the DHD (screen
auto-closes after the 7th click), reopen, press the centre dial button. Known galactic
addresses (`SJ-FINAL-VERIFY` §3.2, requires `randomize_addresses=false` default):
Overworld `27,25,4,35,10,28,0`; Nether `27,23,4,34,12,28,0`; End `13,24,2,19,3,30,0`.
Walk through the open wormhole (creative return works under default
`CREATIVE_ONLY` two-way wormholes). Server-side equivalents: `/doomgate stargateNetwork
address|extragalacticAddress|getAllStargates|dial|disconnect|version|settings get` —
note correct gene syntax is `/doomgate gene <target> add <type>` (review correction).

**EMI check:** open EMI, search a crystal (e.g. transfer crystal) — recipe shows under
Crystallizer with `minecraft:water` input; advanced crystals under Advanced Crystallizer
with lava. If liquidizing tabs still appear post-P2b, that is PENDING-15 failing.

## 8. Maintenance warnings

- **No automatic upstream merges.** SJ updates will not cherry-pick cleanly onto the fork:
  modid/package rename + strip + rebalance diverge every touched file, and binary NBT
  palettes do not text-merge. Rebase = re-run rename/strip scripts + full §6 verification.
- **EMI plugin tracks SJ recipe types.** Any upstream change to crystallizing recipe
  fields/types, workstations, or textures breaks `compat/emi` silently (compileOnly —
  server boot never exercises it); retest with EMI present after any recipe change.
- **Naquadah-free drift.** Gate recipes now depend on pack ids (Create brass/PRQ,
  Aether ambrosium/zanite, Galosphere palladium, BetterEnd thallasium for optional irises)
  and empty `#c:` tags were remapped by hand — pack updates that rename/remove those ids
  or refill `#c:ingots/bronze|steel` silently break or duplicate recipes. Re-run the
  id-resolution grep (§6/PENDING-17) on every pack update.
- Sable-style hotpatching of placed gates is **N/A here** (SJ-style multiblock gates, not
  Sable assemblies); removing the fork jar with gates placed destroys their block/entity
  data — remove placed gates first, keep the jar, or restore from backup.

## Appendix — doc-vs-doc contradictions / superseded claims (resolved or flagged)

1. Kept-recipe substitution count: `SJ-STRIP-MAP` 45 vs `SJ-STRIP-REVIEW` **58**
   (45 − 2 liquidizing + 15 fluid-only) — use 58; mid-flight "57 modified" still to
   reconcile at PENDING-10.
2. Power ownership: `SJ-BALANCE` deletes all power tech and calls the DHD "the gate power
   source" without the FE flip; `SJ-STRIP-REVIEW` §4.3 FAILs this cross-doc gap — the
   P2b FE flip (PENDING-08) is the resolution, not either doc alone.
3. `SJ-STRIP-MAP` mechanism "`generate_random_solar_systems=true` auto-creates regions"
   REFUTED in `SJ-STRIP-REVIEW` §1.2 (default path is unconditional); keep-`true` harmless.
4. `SJ-FORK-NOTES` "copy upstream `LICENSE.txt` verbatim" superseded by
   `SJ-FORK-REVIEW` §1 → canonical legal code shipped (`5429aa1`/`78718fb`).
5. `SJ-RENAME-REVIEW` §8 stale fork README (Phase-1 modid text) vs `76a08b7`; NOTICE strip
   tense at `78718fb` vs same-commit README (`SJ-LICENSE-REVIEW2` §3) — PENDING-16.
6. Command syntax: map/plan `gene add <type> <target>` reversed; correct order in
   `SJ-FINAL-VERIFY-REVIEW` §1 (also `/sgjourney …` in map predates the rename).
7. `SJ-BALANCE` pair arithmetic 2,104 items vs review-corrected 2,092 (0.57% overcount,
   `SJ-BALANCE-REVIEW` §1) — proposed 465/27 diamonds unaffected (exact PASS).
8. EMI worktree compile state: `SJ-EMI-REVIEW` §5 snapshot "does not compile" superseded
   by `SJ-EMI-CLEANUP-REVIEW` "fully applied" (later snapshot, same worktree) — final
   state is PENDING-14/15 from the committed tree, not either snapshot.
