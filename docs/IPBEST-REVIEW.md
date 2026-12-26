# IP-BEST Cross-Family Review (Flash)

Verdict: PASS — repo state, runbook status lines, and boot evidence are accurate; no blocking issue.

## Verified facts
- **Config at HEAD (`config/immersive_portals.json`):** `enableImmPtlChunkLoading: false` (L47), `maxPortalLayer: 2` (L3); `serverSideNormalChunkLoading: true` (L43) and `enableCrossPortalView: true` (L21) kept; `dimStackPreset` absent; JSON parses. `git diff 174b948..HEAD` for this file shows exactly those 2 key changes, nothing else.
- **Boot (`/tmp/opencode/aero-boot/boot-ipbest2.log`):** `[23:40:56] ... Done (8.700s)! For help, type "help"`; `[23:40:19] [modloading-worker-0/INFO] [iPortal/]: iPortal Config Applied`; `ImmPtlChunkTickets` occurrences in boot-ipbest2.log = 0 (only class-metadata/mixin TRACE lines in `logs/debug.log`, no ticket warnings); `FATAL` = 0. Timestamp-normalized (regex strips timestamps/ANSI/worker IDs) unique-ERROR diff vs `boot-sable207.log`: identical (7 unique ERROR signatures both, `identical True`). Mirror config ctime 23:41:37 is after boot-ipbest2 closed (23:41:36), so the boot ran with the changed mirror config (false/2), subsequently restored.
- **Runbook (`OPS-RUNBOOK.md`):** §3a Step 2 (L451) and Step 7 (L526) say `APPLIED in repo (commit 4c9fe0e, pending live portal test)`; `4c9fe0e` exists and its subject matches (`[tune] Best-attempt IP ticket fix: enableImmPtlChunkLoading=false, maxPortalLayer=2 (pending live portal test; rollback §3a)`). Rollback values intact: Step 2 "restore `"enableImmPtlChunkLoading": true` (both flags `true`)", Step 7 "restore `"maxPortalLayer": 5`". Diff 174b948..HEAD in OPS-RUNBOOK.md is limited to the 2 status lines (4 lines total).
- **Mirror restored:** `/tmp/opencode/aero-boot/config/immersive_portals.json` has `maxPortalLayer: 5` (L3) and `enableImmPtlChunkLoading: true` (L47), differing from repo only in those 2 keys — intentional.
- **Commit scope:** `4c9fe0e` = `OPS-RUNBOOK.md` + `config/immersive_portals.json`; `df8fbf6` = `OPS-RUNBOOK.md` only, subject `[tune] Runbook §3a: record IP-best commit 4c9fe0e`; HEAD `df8fbf6` == `origin/main` via `gh api`; LFS n/a for config text.
- **Honesty:** commit message and runbook retain "pending live portal test"; no claim that tickets were cured pre-live (boot only shows clean startup with config applied).

## Worst issue (non-blocking)
- Minor stale wording in the untouched §3a Step 2 body ("currently has ... `enableImmPtlChunkLoading`: true ... Do not flip these in the repo as part of this doc commit") still describes the live file accurately but reads as if the repo is unflipped; the APPLIED prefix clarifies it. No evidence or scope overclaim.
