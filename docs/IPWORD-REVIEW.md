# IPWORD Cross-Family Review (Muse Ember)

Verdict: PASS — `ff96f40` removes the stale Step 2 wording flagged as the worst
(non-blocking) issue in `IPBEST-REVIEW.md` (`e9d6aba` L13-14) and replaces it
with applied-state wording that matches the repo/live split. No blocking
wording error; rollback quotes are complete for the values each step changes.

## Verified facts

- **Diff scope (`ff96f40`, parent `df8fbf6`):** 1 file, `OPS-RUNBOOK.md`
  (12 insertions, 13 deletions), 2 hunks only: `@@ -448,14 +448,12 @@`
  (Step 2, now L451-467) and `@@ -523,11 +523,10 @@` (Step 7, now L526-529).
  Both sit inside §3a (L338-544, §4 at L545). No changes to §3 (pre-3a), §4+,
  or Step 0/1/3-6/8/9 — Step 1/3/6/8 lines in the diff are context only.
  `config/immersive_portals.json` is untouched by this commit.
- **Wording accuracy, Step 2:** "repo … now `"enableImmPtlChunkLoading": false`
  (keep `"serverSideNormalChunkLoading": true`) plus `"maxPortalLayer": 2`
  (step 7); already flipped in repo — flip BACK only to roll back" matches the
  config at `4c9fe0e` and at `ff96f40` (identical values: `false` L47,
  `serverSideNormalChunkLoading: true` L43, `maxPortalLayer: 2` L3; the 4
  other quoted repo values `indirectLoadingRadiusCap: 4`,
  `lagAttackProof: true`, `enableServerPerformanceAdjustment: true`,
  `enableCrossPortalView: true` are L35/L4/L33/L21). "Live file … still runs
  the old values (`…true` **and** `…true`, `"maxPortalLayer": 5`) until
  deploy+restart (deploy carries the config sync)" matches the stipulated
  live pre-deploy `true`/`true`/`5` state and the values carried forward
  from the `df8fbf6` text. The no-deploy fallback ("otherwise set
  `"enableImmPtlChunkLoading": false` in the live file") is correctly
  conditional.
- **Wording accuracy, Step 7:** "`maxPortalLayer` 5→2 is already applied in
  repo; live … still runs `5` until deploy+restart" is accurate, and "keep
  the synced `"maxPortalLayer": 2` (or choose `3`)" preserves the original
  2-or-3 choice in applied-state terms. Sequence ("Only after steps 2-6")
  unchanged.
- **Rollback integrity:** Step 2 rollback now quotes all restored values
  explicitly — `"enableImmPtlChunkLoading": true` with
  `"serverSideNormalChunkLoading": true` (both flags `true`) **and**
  `"maxPortalLayer": 5` in the live file, restart, "even if errors drop but
  any portal is broken" (trigger text unchanged). Step 7 rollback quotes
  `"maxPortalLayer": 5` twice (initial sentence "in the live config and
  restart" and final "`restore prior IP values (`"maxPortalLayer": 5`)`") —
  complete for the value Step 7 changes. Portal test matrix
  ("OW↔Nether both ways, OW↔Aether both ways, multiple portals, and
  cross-portal view…") and success metric ("ImmPtl errors/min drops from
  ~28/min toward near-zero **with portals fully functional**…") are
  byte-identical pre/post `ff96f40` (verified by extraction comparison;
  in the diff they appear only as context, no deletions).
- **Greps (§3a):** `Do not flip` 0 hits, `currently has` 0 hits (in fact
  0 in the whole file); `APPLIED in repo` still present twice (Step 2 L451,
  Step 7 L526), both "(commit 4c9fe0e, pending live portal test)" — the
  pending-live-test qualifier is retained, no overclaim. Remaining `flip`
  hits are the new "already flipped in repo — flip BACK only to roll back"
  (L452); the only other `currently` in §3a is Step 8's pre-existing
  "currently NOT recommended".
- **Push/ancestry:** `gh api repos/lo3chan/aeroscapes-server/commits/main`
  returns `ff96f40bd2f38d1d149eebfd292aca2e70a446bd` (= `ls-remote
  origin/main`), and `ff96f40`'s sole parent is `df8fbf6` (ancestor check
  passes).

## Worst residual (non-blocking, inherited)

- **Bundled deploy confounds Step 2 attribution (pre-existing from
  `4c9fe0e`, now disclosed rather than introduced):** on the deploy path the
  Step 2 restart also syncs `maxPortalLayer: 2`, so the errors/min delta is
  a combined flag+layer fix, not the single-variable A/B the §3a attribution
  rules prescribe; only the live-only fallback path isolates the flag.
  `ff96f40` makes this transparent ("plus `"maxPortalLayer": 2` (step 7)")
  and Step 2 rollback restores both values, so rollback is safe either way.
- Nits: Step 7's "choose `3` as a lighter alternative" lacks a comparator
  (lighter than the old `5`, heavier than the synced `2`); Step 2 repeats
  "(deploy carries the config sync)" in consecutive sentences; Step 7's
  optional `enableCrossPortalView: false` rollback is covered only by the
  generic "restore prior IP values", not an explicit `true` quote.
