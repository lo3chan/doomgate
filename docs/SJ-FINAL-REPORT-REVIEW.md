# Final accuracy review: `SJ-FINAL-REPORT.md` fills (SJ-FINAL, `2623766`)

Reviewer: Muse Ember (`muse-ember`), final accuracy reviewer. REVIEW ONLY — no
source files changed. Subject: `vanilla-stargate/docs/SJ-FINAL-REPORT.md` as filled by
SJ-FINAL (`2623766`), tested tree `doomgate-sj@d68b363cf669efebf8af12beb05e4e09f460a4e6`.
Method: read-only recomputation on pinned revs (`bd656b8`, `d68b363`) — `git diff
--name-status`, `git ls-tree`, `git grep <rev>`, NBT decompression scans — plus the
executor transcripts that survive on disk (`/tmp/sj-build.log`, `/tmp/sj-boot.log`,
`/tmp/sj-boot3.log`, `/tmp/sj-boot3-raw.log`, `/tmp/sj-rundata.log`,
`/tmp/doomgate-sj-jar.sha256`), `doomgate-sj/run/logs/*.log.gz`, current jar listing,
`SJ-STRIP-REVIEW2`, `SJ-FINAL-VERIFY` §6 criteria, and `USER-SMOKE.md` (`f059750`).
Note on ground truth at review time: `doomgate-sj` HEAD has since moved to `9a4736d`
(`80187df` matter_projector fix + iris renames, both post-fill), and the on-disk jar
was rebuilt after the fill. Pin-sensitive claims below are checked at `d68b363` (the
report's tested pin); post-fill drift is called out separately, not counted as fill error.

**Verdict: PASS WITH CORRECTIONS.** The fills are accurate in substance — strip counts,
boot/RCON/runData/build evidence, manual-item handling, and §8 maintenance all check
out against ground truth, with no clean-room (aeroscapes pack) cross-contamination.
Three amendments are needed: (1) the jar SHA-256 in §1/§6 is a **pre-NBT-fix** build
hash mislabeled as the `d68b363` jar hash (worst issue, §7 below); (2) criterion 18
is marked PASS in §6 without the subset qualifier its own §4 row 15 evidence requires;
(3) recipe counts `456`/`58` conflate Java recipe-type files with the `455`/`57`
data-JSON counts verified by `SJ-STRIP-REVIEW2`, and the `896` orphan-asset count is
not reproducible under any stated definition. No criterion is marked PASS without
evidence beyond item (2); client/EMI/in-game items are correctly left USER-MANUAL.

## 1. §4 strip outcomes — row by row

Verified exact against the `bd656b8` diff / `d68b363` tree (my own counts):

- **Row 1 dims**: `dimension/` 9 D + `dimension_type/` 10 D ✓; current jar has 0
  dimension/dimension_type JSONs ✓; 3 `data/minecraft/doomgate/space_location` stubs
  (overworld/the_nether/the_end) + `terra/nether/end` address_regions ✓ (REVIEW2 §2;
  other-mod space_locations such as ad_astra/ae2 remain in the jar, correctly not
  claimed deleted — only glacio stubs were). Boot1 zero planet keys + 3 registration
  lines verified in `/tmp/sj-boot.log` (§2 below).
- **Row 2 mobs**: exactly 7 removed `EntityInit` registrations — projectiles
  `jaffa_plasma`, `trinium_arrow`; living `mastadge`, `abydos_lizard`, `goauld`,
  `human`, `jaffa` ✓ report's "5 living + 2 projectiles" exact. Shells retained
  mob-free + Abydos city deleted consistent with REVIEW2 §§4,6 zero-ref scan.
- **Row 3 weapons/armor/tools**: **19 armor exact** — 18 `DeferredItem` armor fields
  (naquadah/trinium/jaffa/system_lord ×4 + jackal/falcon helmets) + `PERSONAL_SHIELD_EMITTER`
  (personal-shield chestplate) = 19 pieces, 5 materials ✓. **12 tools exact** —
  naquadah+trinium × (sword, pickaxe, axe, shovel, hoe, graver); the 6 kept gravers
  are the unrelated vanilla-material set in the 41 unrelated kept recipes
  (`SJ-STRIP-MAP` L152) ✓. Nit: "3 weapons + arrow/staff head" — only `kara_kesh` +
  `matok` weapon items are identifiable in the removed `ItemInit` registrations (plus
  `JAFFA_STAFF_HEAD` component and `TRINIUM_ARROW`); no `jaffa_staff` item id was ever
  registered at `bd656b8^`, so the third "weapon" / staff-head split is plan shorthand,
  likely double-labeling the head. Cosmetic; REVIEW2's zero-live-ref scan is the
  authoritative proof, and it passes.
- **Row 4 ores/tech**: 9 ore block registrations removed, exact names
  (`{naquadah,naquadria,trinium}_ore` × overworld/deepslate/nether) ✓; 4 raw/pure
  blocks (`raw_naquadah_block`, `raw_naquadria_block`, `raw_trinium_block`,
  `pure_naquadah_block` in loot deletions) ✓. The brief's "36 items" is the
  `SJ-STRIP-MAP` plan figure (36 naquadah-family items, `ItemInit.java:28-74`); the
  report neither repeats nor contradicts it (69 removed `ItemInit` DeferredItems
  total across all families). Spire bootstrap + 4 static JSONs deleted ✓ (row 13 grep:
  one comment remains at `PlacedFeatureInit.java:27`, exactly as reported).
- **Row 5 FE flip**: source default `true` at `d68b363` (`StargateJourneyConfig.java:117`)
  ✓; generated `run/config/doomgate-common.toml` line 4 `disable_energy_requirements = true`
  ✓. In-game past-kawoosh correctly USER-MANUAL in-row ✓.
- **Row 6 DHD**: inert `create:brass_ingot` (iron fallback) core/fuel slots at
  `ClassicDHDBlock:238-241` / `ClassicDHDEntity:84-91` ✓ per REVIEW2 §3; inert under
  power-free ✓.
- **Row 7 recipes — NUMBER MISMATCH (labeling)**: strict `data/doomgate/recipe/` diff
  is **455 D / 57 M**, 568 parent → **113 kept** (57 modified + 56 untouched), split
  72 gate + 41 unrelated per REVIEW2 §1 / map §6 — exactly as the brief states.
  The report instead says "**456** recipe-path deletions (455 output +
  LiquidizingRecipe.java), **58 modified**". The 456 is disclosed (455 JSON +
  `LiquidizingRecipe.java` D under `common/recipe/`), but the 58 silently adds
  `CrystallizingRecipe.java` (M) to the 57 JSON modifications — so the report does
  **not** match REVIEW2's 455/57 exactly, and Appendix #1's "mid-flight '57 modified'
  still to reconcile … 58 modified" never states the reconciliation (Java-file
  inclusion). The 72+41 kept split is omitted entirely. Spot-checks in the row
  (ring ABA/BQB/ABA count 2 iron/brass/PRQ, classic_dhd stone_button×3+zanite×4+comm+
  redstone, crystal_base ambrosium+diamond, crystallizing water100/lava100, iris INPUT
  substitution with kept RESULT ids) all verified ✓. Fix: state 455/57 JSON (+1/+1 Java).
- **Row 8 cartouches**: rewritten overworld×2/nether×1/end×1, 0 abydos/sgjourney ✓ REVIEW2 §2.
- **Row 9 `#c` tags**: 5 files emptied ✓; my `git grep d68b363` for
  `naquadah|naquadria|trinium` in `data/c/tags/item` = 0 ✓.
- **Row 10 NBT**: `c395e1b` touches 59 `.nbt` files ✓; my scan of all 61 kept NBTs
  (HEAD tree; NBTs untouched since `c395e1b`) finds **0 `sgjourney:`** ✓. Timeline
  check: classic pedestal palette at `bd656b8` still had 32× `sgjourney:`; boot3
  (22:14:41–22:15:10) placed the template OK on the rewritten worktree seconds before
  the `c395e1b` commit (22:15:23) — the report's narrative is accurate.
- **Row 11 compile**: `ProtectedBlock` import deleted in `bd656b8` ✓ REVIEW2 §4.
  "Rebuild after c395e1b SUCCESS" — see §7 (jar-build evidence does not survive).
- **Row 12 step-7**: loot **185 D / 2 M** exact = 184 `loot_table/blocks/*` + 1
  `entities/goauld.json`, modified = 2 chest tables ✓ (report's parenthetical
  "`loot_table/block/` absent" is a typo — the directory is `blocks/`, and it is
  indeed absent post-strip; remaining loot = 39 files). Advancements **32 D / 5 M**,
  60 → **28 remain** ✓. Patchouli **10 D** exact (planets×6 entries + category +
  getting_started/naquadah + 2 generator entries); remaining book content untouched,
  correctly not claimed deleted wholesale ✓. Id-resolution MISSING 0 (executor claim)
  corroborated by REVIEW2's zero-dangling-ref scans ✓.
- **Row 13 runData**: `/tmp/sj-rundata.log` — only provider `Registries`, HashCache
  `total files: 0 … written: 0`, BUILD SUCCESSFUL ✓ exactly as reported;
  `src/generated` at `d68b363` = 0 files ✓.
- **Row 14 client**: correctly USER-MANUAL, `runClient` not claimed ✓; manual
  missing-model grep instruction given ✓.
- **Row 15 commands**: every value in the RCON transcript (`/tmp/sj-boot3.log`)
  matches the row verbatim — version 23; settings `randomize=false` /
  `gen-solar=true`; addresses nether `-27-23-4-34-12-28-`, overworld
  `-27-25-4-35-10-28-`, end `-13-24-2-19-3-30-`; extragalactic nether
  `-1-35-6-31-15-28-32-`; `getAllStargates` → "No Doomgates could be located"
  (report honestly notes none registered); debugInfo dump in `sj-boot3-raw.log`
  L1251–1253 = exactly terra/nether/end `[Generated: false]` ✓; template place +
  both `execute if block` TEMPLATE_*_OK ✓ (server log `-2.log.gz` L77–78).
  Gene syntax "code-verified, not exercised" — accurate disclosure ✓.
- **Row 16 fluid flip**: `CrystallizingRecipe` WATER/LAVA ✓; shipped recipes at
  `d68b363` are `minecraft:water` 100 / `minecraft:lava` 100 ✓.
- **PENDING-20 / orphans**: glacio stubs 2 D ✓, shells kept ✓, `.port2b_tmp/` absent
  locally and on remote (404 in `SJ-REMOTE-VERIFY`) ✓. **Orphan counts — mismatch**:
  en_us "235 naquadah mentions" is exact (case-sensitive `grep -c naquadah` = 235
  lines) ✓, but "**896** naquadah/trinium-named asset files" (also row 14) is not
  reproducible: at `d68b363`, assets/ files matching naquadah|trinium = **884**,
  tree-wide = **892**, assets including naquadria-named = **938** (the midflight
  figure), jar entries ≈883–899 depending on directory/version inclusions.
  REVIEW2's "~611" uses yet a third scope. All counts agree the orphans are inert
  cosmetic leftovers; the report should either define its counting method or use a
  reproducible figure (884 excl. naquadria / 938 incl.). Minor.

## 2. Boot evidence

SJ-fork boots (the report's actual claims) — **verified exact**:

- Boot1 (`/tmp/sj-boot.log` = `run/logs/2026-12-26-4.log.gz`): `Done (13.524s)`,
  my counts **ERROR=0, FATAL=0, Could-not-assign=0, planet-dimension keys=0**, all
  three registration lines present after Done ✓ §6 P2b/Final rows exact.
- Boot3 (`2026-12-26-2.log.gz`, Done 2.672s, RCON on 25576): ERROR/FATAL 0 ✓;
  commands per §1 row 15 above ✓.
- Build/tests (`/tmp/sj-build.log`): `BUILD SUCCESSFUL in 36s`, 8 PASSED
  (2× SpaceLocationTest + 6× TrinaryTest) ✓. (Caveat on which tree that build
  used: §7.)

Aero-pack trajectory (brief §2) — **verified but NOT in this report, correctly so**:
my `grep -c '/ERROR'` counts on `/tmp/opencode/aero-boot` logs are baseline **38** →
ipfix **33** → final **29** → dnswap **28** → paleoak **25** → zzz1/zzz2/final2 **7**,
FATAL 0 throughout, final2 `Done (13.824s)` ✓ — the brief's trajectory is accurate
for the clean-room pack. But `SJ-FINAL-REPORT.md` contains no final2/trajectory/Xvfb/
zzz claim (grep: 0 hits; sole hotpatch hit is §8's "N/A here"). Those numbers belong
to the clean-room track and must not be imported into this fork report; the fill
correctly excludes them. (Counting note: aero logs use `[thread/ERROR]` format —
a space-` ERROR` grep returns 0 on every pack log.)

Inherited stale citation (§6 P2a row): `run/logs/2026-12-26-1.log.gz` `Done (9.973s)`
no longer exists on disk — that filename now holds the 22:18 post-fix boot
(Done 3.220s); the P2a log rotated away. `SJ-FINAL-REPORT-REVIEW2` attested it when
current, and the text predates the fill, but today the citation is unverifiable.

## 3. PENDING resolutions (P21–25) and client wording

Skeleton numbering (per `SJ-FINAL-REPORT-REVIEW2` §6): PENDING-21 step-7 cleanup =
row 12 ✓ filled (loot 185/2, advancements 32/5→28, Patchouli 10 D — verdicts above);
PENDING-22 runData = row 13 ✓ filled 0-files; PENDING-23 client smoke = row 14 ✓
correctly **still USER-MANUAL** (not filled as done); PENDING-24 commands = row 15 ✓
filled as subset (see criterion 18, §6); PENDING-25 fluid flip = row 16 ✓ DONE.
Traceability nit: the fill drops the PENDING-21…25 labels (rows cite Step G etc.),
so the mapping is implicit. Brief items "P4 hotpatch SHIP (priority proof + Xvfb
client pass)" and "P5 zzz outcome" are **clean-room pack pending items** — absent
from this report except §8's correct Sable-hotpatch N/A (see §5). The report does
not overclaim any client launch: no `runClient` pass is asserted anywhere ✓.

## 4. §7 manual steps vs `USER-SMOKE.md` (`f059750`)

**No contradictions found.** Concordances: one-gate-mod install + fresh world +
`doomgate-*.toml` rename ✓; identical 7×7 pattern (14 ring / 9 chevron / 1 base,
base bottom-centre facing you) ✓; DHD same-level, facing gate, ≤16 blocks,
right-click top ✓; 7th-click (PoO) auto-close, reopen, centre dial button ✓;
addresses Overworld 27,25,4,35,10,28,0 / Nether 27,23,4,34,12,28,0 /
End 13,24,2,19,3,30,0 (valid only while `randomize_addresses=false`) ✓;
`CREATIVE_ONLY` creative return ✓; gene target-before-`add` order ✓; EMI
Crystallizer=water / Advanced=lava, liquidizing tab ⇒ stale jar ✓; iris
`doomgate:copper_iris` exists at `d68b363` (11 iris items verified in `ItemInit`)
and transporter rings kept ✓ both docs agree. Report §7 is an abridged subset of
the smoke checklist (no error-feedback §5, break-cleanup, or transporter steps) —
omission, not contradiction; both pin `d68b363`. Post-fill drift only: smoke §6's
parenthetical "naquadah/trinium iris" names and the report's §6 criterion-6 list
were superseded by `9a4736d` (renamed to zanite/brass/andesite_alloy/thallasium
iris); `copper_iris` itself is unaffected.

## 5. §8 maintenance

All four bullets are fork-accurate with **no cross-contamination**: upstream rebase
(modid/package rename + strip + binary NBT palettes — verified in diff) ✓; EMI
plugin compileOnly silence (at `d68b363`: plugin registers exactly CRYSTALLIZING +
ADVANCED_CRYSTALLIZING, 0 `liquidiz` refs in `compat/emi`, jar 0 `dev/emi` ✓);
pack-id drift list matches REVIEW2's 11 external substitution ids ✓ (minor:
the specific "`#c:ingots/bronze|steel` refill" example matches no recipe/tag at
`d68b363` — the mechanism runs through rewritten doomgate tags → optional `#c`
refs; warning substance stands); **Sable hotpatch correctly marked N/A** — no
re-apply warning imported from the pack track (fork gates are SJ multiblocks) ✓.
License upkeep (§5) verified: `5429aa1` LICENSE.txt 442 lines / 21,186 bytes,
`78718fb` pure canonical 438 / 20,850 ✓ my `wc` counts.

## 6. PASS audit (criteria 1–26 vs FINAL-VERIFY §6)

Report §6 Final row — "PASS headless/static: 1-10, 18, 20-24; Static PASS/client
USER-MANUAL: 19; USER-MANUAL: 11-17, 25, 26-client" — matches SJ-FINAL's stated set
exactly, and the manual set is correctly manual (assembly/dial/travel/iris/
transporter/break §4 row 14 + §6 line 139; past-kawoosh criterion 25; client 26) ✓.
Evidence spot-checks: 1 tested pin `d68b363` ✓; 2 clean build 36s ✓ (§7 caveat);
3 tests 8/8 ✓; 5 jar/tree dims ✓; **6 correctly applied** — the 4-files RESULT-id
exemption (naquadah_iris / naquadah_copper_iris / naquadah_iron_iris / trinium_iris,
inputs zanite/brass/andesite_alloy/thallasium verified in the recipe JSONs) is
exactly the prescription in `SJ-FINAL-VERIFY-REVIEW2` and is disclosed in the row,
not hidden ✓; 8/9/10 boot1 ✓; 20 registration lines + RCON binding ✓; 21 cartouche ✓;
22 runData log ✓; 23 `#c` grep 0 ✓; 26-NBT PASS ✓ (my scan, §1 row 10).
Two qualifiers:

- **Criterion 18 PASS is overstated as written.** Criterion 18 (`SJ-FINAL-VERIFY` §6)
  includes `dial|disconnect|forceStellarUpdate` and transporter commands; the boot3
  transcript sent only version/settings/address×3/extragalactic/getAllStargates/
  debugInfo + template place — **no dial/disconnect was or could be exercised**
  (getAllStargates: no registered gate). Row 15's own text is honest (subset listed,
  gene "not exercised"), but §6's unqualified "18 PASS" should read "18 PASS (subset
  sent; dial/disconnect deferred to manual criteria 12/13/17)". Low severity — no
  false dial claim anywhere — but it is the one PASS without full-criterion evidence.
- **Criterion 24 at `d68b363`** carries the REVIEW2-noted nit (`matter_projector`
  pattern A = `create:brass_ingot` vs SJ-BALANCE §3.4 `andesite_alloy`); the report
  doesn't mention it. Fixed post-fill by `80187df`. PASS-with-nit at the pin.

## 7. Worst issue: release jar SHA is a pre-fix hash

Report §1: tested HEAD `d68b363`, jar SHA-256
`0145cd4d56b2cc3cc860e0ff7146e5bfa988de74c16fd4469996a000ab3ea446`.
That hash matches `/tmp/doomgate-sj-jar.sha256` **exactly** — but that file's mtime
is **22:10:55**, recording the jar from the 22:07 `clean build` on the
`bd656b8`+`d172924` tree. The NBT palette fix `c395e1b` (59 jar entries change
content) was committed at **22:15:23**, `d68b363` at 22:15:49, fill at 22:17:13.
Consequences:

- The recorded SHA **cannot** be the post-fix/`d68b363` jar hash: the 22:07 jar
  contains the 59 pre-fix NBTs with `sgjourney:` palettes. (The companion claim
  "jar-identical to `c395e1b` tree" is itself fine content-wise — `d68b363` touches
  only README/NOTICE, neither packaged in the jar — but identical-content still
  needs its own post-fix build+hash.)
- No post-fix jar build log or second sha record survives. The only post-rewrite
  build evidence is boot3's gradle `runServer` compile (22:14–22:15, on the
  rewritten worktree) — that proves the *tree* boots and the template places, but
  it is not a jar build, jar test, or hash. §4 row 11 / §6 / Appendix #1's
  "rebuild after c395e1b SUCCESS" is unsupported as a jar claim (Appendix #1 also
  has a garbled token: "SUCCESS/15 from the committed tree").
- The jar now on disk (`dad5b10c…`, built 22:19:42) is a post-`80187df` rebuild —
  also not `d68b363` — so the claimed hash is unverifiable from any surviving jar.

This does not invalidate the tree (c395 verified in git; boot3 template OK; HEAD
NBT scan clean), but anyone verifying a `d68b363` build against §1's hash will
mismatch. **Fix:** rebuild from `d68b363` in a clean copy, record the fresh SHA,
and amend §1/§6 (or label `0145cd4d…` explicitly as the pre-fix 22:07 build hash).

Post-fill drift (not fill faults, for the errata trail): `80187df` fixes the
matter_projector nit (§6 above); `9a4736d` renames the 4 naquadah/trinium iris
items (report §6 criterion-6 list + smoke §6 names superseded; orphan-asset counts
shift by 16 tree-wide / 12 assets). `SJ-MATTER-REVIEW` / `SJ-IRIS-RENAME` in
vanilla-stargate already document both.

## Required amendments (small; no re-strip or re-verification needed)

1. §1/§6 jar SHA: rebuild `d68b363`, publish correct hash (worst issue, §7).
2. §6 criterion 18: add "(subset sent; dial/disconnect not exercised)".
3. Row 7 / Appendix #1: state 455 D / 57 M data JSONs (+ LiquidizingRecipe.java D,
   CrystallizingRecipe.java M as the +1s); add the 72 gate + 41 unrelated split.
4. Row 12: `loot_table/block/` → `blocks/`; rows 14/§4-end: define or correct the
   896 orphan count (884 assets excl. naquadria / 938 incl. at `d68b363`); fix
   Appendix #1 garble "SUCCESS/15".
5. §6 P2a row: note the cited boot log has rotated away / is not archived.

---

## Prior review preserved below

The file previously held the skeleton review (Flash/deepseek-flash, on `27dad29`,
verdict PASS for landed facts with nits) and remains in git history at `2a231be`.
It is preserved verbatim after this marker so the final-accuracy review above does
not destroy the skeleton-review record in the working tree.

# Review: `SJ-FINAL-REPORT.md` skeleton (27dad29) vs cited source docs

Reviewer: Flash (`deepseek-flash`), port-0 cross-check. Read-only on `doomgate-sj` and the
source docs; this file only. Scope: landed-fact sections §2/§3/§5/§6, PENDING completeness in
§4, contradiction appendix, §7 manual. P2b is still uncommitted snapshot data and was not
treated as final.

**Verdict: PASS for the landed-fact skeleton — numbers and verdicts check out against the
source docs; a handful of wording/pinning nits and missing PENDING placeholders for step-7
data cleanup and datagen/client-smoke outcomes should be fixed before the final fill.**

## 1. Numbers check (landed facts) — accurate except noted nits

Verified correct against sources:
- §2: P1 `6762aa9` scope/text: `en_us.json` 370 diff lines in 1,228-key file (1228 keys per
  `SJ-STRIP-MAP`/midflight; 1,225 `.sgjourney.` segments per `SJ-RENAME-MAP`); lang baseline
  6 locales / 5,402 segments / per-locale counts 1,225+1,177+1,124+665+613+598 ✓.
- §3: 685 Java files, 2,817 own-package import lines, 695 literals, 10,469 `sgjourney:` refs,
  5,680 `.sgjourney.` segments, 4,714 files under `src/`; 7,135 files changed; 4,736 vs 4,737
  tree files (−1 `publish.config.json`); 549 `.sgjourney.` hits = `common.sgjourney`
  package/import lines; residuals 5 external stellarview imports, 18 `@author Povstalec`,
  1 docs URL, 1 log string; easy-miss singles all flipped ✓ (`SJ-RENAME-MAP`/`REVIEW`).
- §4 expected cells: 9 dims + 10 dim types + 9 planet SpaceLocations + 10 planet regions;
  7 entity types (2 projectiles + 5 living); 19 armor, 6 vanilla gravers kept; 9 ores + 4
  raw/pure blocks + 4 static spire JSONs; FE `disable_energy_requirements` false→true (or
  FE substitute); Classic DHD core/fuel-rod couplings at `ClassicDHDBlock.java:235` /
  `ClassicDHDEntity.java:83`; 455 deleted-output recipes and 45−2+15=58 substitutions;
  cartouche `{overworld,buried_gate}` rewritten off `sgjourney:abydos`; 5 `#c` umbrella
  files / 9 plain refs; 5 `goauld_temple` NBTs; ProtectedBlock import break ✓.
- §5: EMI 1.1.24 no-JEI / 26 custom JSONs + 2 `nbt_retaining` unreachable; 4 categories exact
  (`crystallizing`, `advanced_crystallizing`, `naquadah_liquidizing`,
  `naquadah_heavy_liquidizing`); 5 `compat/emi` classes, 0 `dev/emi`; built jar name; cleanup
  0 liquidiz refs + dead-guard nit retained; NOTICE 23 lines; canonical legal code 438 lines
  / 20,850 bytes; SPDX line; NOTICE premature-strip flag ✓.
- §6: P2b static snapshot row; 2 JUnit classes / 2 `@ParameterizedTest` methods / 8
  invocations (`SpaceLocationTest`, `TrinaryTest`, KEEP), 0 gametests, zero-test exit-0 trap;
  review-plan gaps (EMI, boot binding, datagen, `#c`, recipe, client) ✓.

Factual/wording nits:
1. **§5 license attribution**: "`5429aa1` shipped ... (438 lines / 20,850 bytes ...)" — at
   `5429aa1` `LICENSE.txt` was **442 lines / 21,186 bytes** (canonical 438/20,850 + 3-line
   erratum + blank). The 438/20,850 file is `78718fb`. Reword to "438-line/20,850-byte
   canonical legal code plus 3-line erratum; pure canonical at 78718fb".
2. **§6 P1 tests cell** says "en_us-only diff (see §2)", but §2 and the commit stat include
   `README.md`, `gradle.properties`, and a `gradlew` mode change (`100644→100755`). Say
   "reskin diff: en_us values + README/gradle.properties/gradlew mode".
3. **§6 P2a boot evidence attribution**: `Enabled Gametest Namespaces: [doomgate]` is from the
   clean-room `GAMETEST-HARNESS` log, not a recorded P2a SJ boot log; only `[doomgate]` is
   attributed to a P2a boot log, per `SJ-GAMETESTS §1.2` (which itself mixes the two).
   `SJ-RENAME-REVIEW` contains no boot evidence. Fix source column/wording.
4. **§4 row 10**: the "Expected per plan" cell mixes the plan expectation ("scrub complete
   incl. binary palettes") with the recheck snapshot ("5 `goauld_temple` NBTs still carried
   ..."); move the snapshot clause to a note/result column.
5. **§4 row 7**: expected/result should also surface `CrystallizingRecipe.java` default-fluid
   flip (`WATER`/`LAVA`) — flagged in `SJ-FINAL-VERIFY-REVIEW §4.6`, not currently in the
   skeleton.
6. Minor precision: `SJ-RENAME-REVIEW` says **90** paths (not "~90") for the `common.sgjourney`
   subpackage; midflight says **938 naq/trinium-named** asset files (skeleton "~938 naq-named").

## 2. PENDING completeness

Present and well-covered: PENDING-01 release metadata, -02 P1 jar/boot, -03 P2b commit,
-04 dims, -05 mobs, -06 weapons/armor/tools, -07 ores/tech, -08 FE flip, -09 DHD slots,
-10 recipes 455/58, -11 cartouches, -12 `#c` tags, -13 Goauld NBTs, -14 compile/build,
-15 EMI final category set + EMI present/absent build, -16 NOTICE/README tense/counts,
-17 final verification, -18/-19 manual smoke, -20 extra-scope/shells/`.port2b_tmp`/lang-assets.

Missing outcomes the final fill will need (no placeholder):
1. **Step-7 data cleanup outcome**: loot tables (185 D/2 M at snapshot; balance/map ~182
   removed-family), advancements (32 D/5 M snapshot vs map's 38), Patchouli (10 D), the 9
   non-naq removed mob/armor recipes, and non-`#c` tags (16 rewritten doomgate item tags to
   optional refs, dead `incorrect_for_*`/`trinium_arrow_can_break` tags). §4 has no row for
   these; only `#c` umbrella tags and lang/assets are tracked. Add a row/placeholder (e.g.
   PENDING-21) so the final report doesn't pass the fill-table while leaving step 7 unreported.
2. **Datagen/`runData` outcome** (strip-map step 5; verify-review gap #4): no explicit result
   cell/placeholder confirming zero regenerated naquadah configured/placed features. Could be
   folded into PENDING-07, but say so explicitly.
3. **Client/asset smoke outcome** (missing models/textures on substituted items, EMI/JEI GUI)
   — only implied by PENDING-17 if PREP2 adds it; no explicit placeholder.
4. **Commands smoke result**: gene syntax correction is acknowledged in §7 and appendix #6 ✓,
   but no dedicated result placeholder for command smoke (`stargateNetwork`,
   `extragalacticAddress`, `debugInfo`, corrected `gene <target> add <type>`); PENDING-17
   pass/fail may bundle it, but it is not named.

## 3. Contradictions appendix

All 8 entries are real and correctly summarized: 45 vs 58, unowned FE/depower gap,
`generate_random_solar_systems` refutation, `SJ-FORK-NOTES` license supersession, stale
README + **NOTICE tense at 78718fb included ✓**, reversed `gene` syntax + old `/sgjourney`,
2,104 vs 2,092 pair arithmetic, EMI worktree compile-state supersession.

Optional additions: (a) in entry 1, also note the related recipe-count delta
`SJ-STRIP-MAP` 433/486/82 (item/tag fields) vs `SJ-STRIP-REVIEW` 448/501/67 counting fluid
`id` fields — same root cause as the 15-file hole; (b) checklist §7/§2 manual DHD placement
should include "facing the gate" from `SJ-FINAL-VERIFY §3.1`; (c) §7 coexistence warning is
factually sane (different modids/namespaces load together, no duplicate-modid flag; duplicate
gates/items confuse), but "same content under a new namespace" becomes stale post-P2b — say
"same fork lineage" or "overlapping fork content".

## Worst issue

The final §4 fill table can be completed while **step-7 data cleanup** (loot tables,
advancements, Patchouli, non-`#c` tags) and **datagen/client-smoke verification** have no
placeholder, so the report could claim completeness without recording those strip-map outcomes.
Among factual nits, the only concrete misstatement is the §5 line/byte count attribution
(`5429aa1` 442/21,186 vs `78718fb` 438/20,850).
