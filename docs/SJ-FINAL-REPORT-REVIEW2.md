# Review: `SJ-FINAL-REPORT.md` corrections (`d479eb9`)

Reviewer: Hy (`hy4.1-flash`), port-0 cross-family verification of Flash's
`d479eb9` against prescriptions in `SJ-FINAL-REPORT-REVIEW.md` (`d5b279f`),
`git show d479eb9`, current `SJ-FINAL-REPORT.md` (incl. later `38308c1` sha fill),
`SJ-SHA-REVIEW.md`, and read-only `doomgate-sj` git trees (`bd656b8`, `d68b363`).
REVIEW ONLY — `SJ-FINAL-REPORT.md` untouched by this review.

**Verdict: PASS WITH NIT — 7/8 prescriptions landed cleanly; row 12's `loot_table/blocks/` edit removed the typo but created a false "absent" claim.**

| # | Prescription | Evidence / new text | Result |
|---|---|---|---|
| 1 | Crit18 `PASS (partial)` + boot3 subset scope; row 15 consistency | §6 L137: "`18 PASS (partial: boot3 transcript proves version/settings/address×3/extragalactic/getAllStargates/debugInfo only; dial/disconnect/forceStellarUpdate not exercised — those sub-items USER-MANUAL)`"; row 15 (L99) remains "`DONE via RCON boot3: version 23; settings get …; address …; extragalactic …; getAllStargates responded (none registered); debugInfo …; gene syntax code-verified, not exercised`" — row 15's Expected cell never asks dial/disconnect, so `DONE` is consistent; criteria 12/13/17 stay in `USER-MANUAL: 11-17, 25, 26-client` | PASS (nit: row 15 doesn't itself repeat the dial/disconnect deferral, only §6 does) |
| 2 | Recipe counts 455 D / 57 M data JSONs (113 kept; 72+41 split) + Java classes separate | Row 7 (L90) & Appendix #1 (L205): "**data recipe JSONs 455 D / 57 M** (568 parent → **113 kept**: 57 modified + 56 untouched; 72 gate + 41 unrelated split); Java recipe classes counted separately (`LiquidizingRecipe.java` D, `CrystallizingRecipe.java` M; EMI/JEI liquidizing category classes D)"; 58 = 57 JSON + `CrystallizingRecipe.java`. Verified `git diff bd656b8^ bd656b8 -- .../recipe/` = 455 D / 57 M, 113 kept (57 M + 56 untouched); `LiquidizingRecipe.java`, `LiquidizingEmiRecipe.java`, `jei/LiquidizingRecipeCategory.java` D and `CrystallizingRecipe.java` M in same diff | PASS — counts exact vs `doomgate-sj` tree |
| 3 | Orphan counts restated reproducibly; "896" gone | §4 end (L101): "**892 tree-wide** (`naquadah`/`trinium` filenames across tracked tree; headline), **884** in `assets/` excluding `naquadria`, **938** `assets/` including `naquadria`; + **235** `naquadah` mentions in en_us.json"; row 14 (L97) points to §4 end. `git ls-tree -r d68b363` reproduces 892 / 884 / 938 and `grep -c naquadah en_us.json` = 235; `896` = 0 hits in file | PASS |
| 4 | `loot_table/block/` typo fixed; singular gone in context | `loot_table/block/` = 0 hits, replaced in row 12 (L95) with "`loot 185D/2M (184 block-loot, `loot_table/blocks/` absent)`" | **BOTCHED** — see below |
| 5 | Appendix #8 garble "SUCCESS/15" rewritten | L221: "`state is DONE: ProtectedBlock import deleted in bd656b8; SJ-FINAL clean build SUCCESS 36s from the committed tree (not either snapshot); post-c395e1b tree validated by boot3 compile + RCON command smoke (version/settings/address×3/extragalacticAddress/getAllStargates/debugInfo subset; dial/disconnect/forceStellarUpdate not exercised), with jar rebuild/hash pending re-record.`" Coherent; `SUCCESS/15` = 0 hits (later `38308c1` updated the trailing clause to the rebuilt jar) | PASS |
| 6 | Jar sha `PENDING-REBUILD-SHA` at `d479eb9`, later filled by `38308c1` | `git show d479eb9` sets `**PENDING-REBUILD-SHA**` with `0145cd4d…` labeled pre-`c395e1b`; `38308c1` replaces it with `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` (10,237,259 bytes, HEAD `3084a02`); current file 0 `PENDING-REBUILD-SHA`, on-disk jar `sha256sum` matches, `SJ-SHA-REVIEW` PASS | PASS |
| 7 | Crit24 `matter_projector` `80187df` note present | §6 L137: "24 post-fill nit `matter_projector` brass→andesite fixed in `80187df`"; `80187df` verified in `doomgate-sj` (1 file, `recipe/matter_projector.json`) | PASS |
| 8 | `d479eb9` file scope | `git show --stat d479eb9`: `docs/SJ-FINAL-REPORT.md` only (11 insertions, 13 deletions); `38308c1` likewise only that file | PASS |

**Botched correction / worst residual:** `docs/SJ-FINAL-REPORT.md:95` (row 12) now says
"`loot_table/blocks/` absent", but `doomgate-sj@d68b363` has **30 files under
`src/main/resources/data/doomgate/loot_table/blocks/`** (30 blocks + 9 chests = 39
remaining loot files); the review only meant singular `loot_table/block/` was absent.
Fix: "`loot_table/block/` (singular) absent; 30 `loot_table/blocks/*` remain".
Secondary residual: §6 criterion-6 iris RESULT ids still reflect `d68b363`
(pre-`9a4736d` material-name renames), and §1 pairs tested HEAD `d68b363` with
`3084a02` jar sha — both disclosed, not fill errors.

---

## Prior review preserved below

The file previously held the skeleton-corrections review (Hy/`hy4.1-flash`, on
`d6cbe16`, verdict PASS) and remains in git history at `5c00ac9`. It is preserved
verbatim after this marker.

# Review: `SJ-FINAL-REPORT.md` skeleton corrections (`d6cbe16`)

Reviewer: Hy (`hy4.1-flash`), port-0 cross-check of Flash's fix against
`SJ-FINAL-REPORT-REVIEW.md` (original nit list), `git show d6cbe16`, current
`SJ-FINAL-REPORT.md`, `doomgate-sj` commits/logs, and source docs.

**Verdict: PASS — all 8 verification points landed accurately; no botched fix.**

| # | Check | Source evidence | Result |
|---|---|---|---|
| 1 | §5 LICENSE attribution (`5429aa1` erratum vs `78718fb` canonical) | `git show 5429aa1:LICENSE.txt` = 442 lines / 21,186 bytes (438/20,850 canonical + 3-line erratum + 1 blank); `git show 78718fb:LICENSE.txt` = 438 / 20,850; `SJ-LICENSE-REVIEW` §1 confirms byte-identical to CC `legalcode.txt` | PASS — text now states both line/byte counts and erratum correctly |
| 2 | §6 P1 scope vs `6762aa9` diffstat | `git show --stat 6762aa9` in `doomgate-sj`: `README.md`, `gradle.properties`, `gradlew` (mode `100644→100755`), `en_us.json` (370 lines) | PASS — §2 and §6 P1 cell match file list and mode change |
| 3 | P2a boot evidence replaced | `SJ-FINAL-REPORT.md` has 1 `Enabled Gametest Namespaces` hit (line 137, P2a row), 0 `GAMETEST-HARNESS` hits; doomgate-sj `run/logs/2026-12-26-1.log.gz` L69 `Done (9.973s)!`, L71 `Enabled Gametest Namespaces: [doomgate]`, mod list `Doomgate 0.6.57-doomgate1 (doomgate)` | PASS — attributed to the real doomgate-sj P2a boot log, not the clean-room harness (log is an untracked runtime artifact, not committed) |
| 4 | §4 row 10 expected/snapshot split; row 7 WATER/LAVA flip | Row 10 expected cell is scrub-only, snapshot clause moved to Result (`PENDING-13 — snapshot only (recheck 21:41Z): 5 goauld_temple NBTs…`); row 7 names `CrystallizingRecipe.java` default-fluid `WATER`/`LAVA` flip | PASS — clean split; flip surfaced in both row 7 and new row 16 |
| 5 | Exact numbers `90 paths` and `938 naq/trinium-named` | `SJ-RENAME-REVIEW`: `common/sgjourney/**` subpackage (90 paths); `SJ-P2B-MIDFLIGHT` L59: `938 naq/trinium-named asset files` | PASS — both "~" qualifiers removed and scopes stated precisely |
| 6 | PENDING-21…25 placeholders vs review's missing-outcome list | Row 12/PENDING-21 step-7 data cleanup (loot, advancements, Patchouli, 9 non-naq recipes, non-`#c` tags); row 13/PENDING-22 `runData`; row 14/PENDING-23 client/asset smoke; row 15/PENDING-24 commands smoke; row 16/PENDING-25 crystallizing default-fluid flip | PASS — all 4 missing outcomes covered plus separate fluid-flip check; none left unreported |
| 7 | §7 DHD facing + coexistence reword | `SJ-FINAL-VERIFY` §3.1 step 3: "Place `classic_dhd` in front of the gate on the same level, facing the gate"; `SJ-FINAL-REPORT-REVIEW` §3(c) coexistence caveat | PASS — manual now says "facing the gate"; coexistence reword drops stale "same content under a new namespace" for content-divergent fork lineage |
| 8 | Completeness of nit set | Original review §1 had 7 wording nits (1–6 with 6 = two precision items), §2 had 4 missing outcomes, §3 optional (b)/(c) | PASS — all 7 nits, all 4 missing outcomes, and optional (b)/(c) applied; optional appendix (a) recipe-count delta note (`433/486/82` vs `448/501/67`) was not added, but was explicitly non-required |

No factual regressions introduced by `d6cbe16`. Unrelated working-tree changes
(`docs/SJ-BALANCE.md`, `docs/doomgate-ring.png`, `tools/render_ring_diagram.py`)
and `SJ-FINAL-REPORT.md` itself were left untouched (FINAL waiter agent owns it).
