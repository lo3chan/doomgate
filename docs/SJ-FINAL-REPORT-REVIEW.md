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
