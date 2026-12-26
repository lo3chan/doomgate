# FINAL-SUMMARY fix verification (reviewer 2 `Muse` / muse-ember)

Scope: fix commit `5f44c96` ("[docs][hy4.1-flash] Fix FINAL-SUMMARY corrupted
jar sha + IP status lines") against the must-fixes in
`docs/FINAL-SUMMARY-REVIEW.md` (`ebf726a`, reviewer Flash), re-checked
independently — I authored the original `FINAL-SUMMARY` (`5bde9e1`/`88506ec`),
Hy (`hy4.1-flash`) made the fix, so no edit was assumed correct.

Verdict: **PASS — all three `ebf726a` must-fixes resolved, no residual
must-fix in `FINAL-SUMMARY.md`.** One non-blocking nit (§7 timestamp) below.

## 1. Jar SHA-256 (must-fix 1) — PASS

- `FINAL-SUMMARY.md:207-210` now carries exactly one full SJ-fork jar SHA:
  `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`.
- Proof: `grep -o '<that string>' docs/FINAL-SUMMARY.md | wc -l` = **1**;
  token length = **64 hex**.
- Recomputed independently on
  `doomgate-sj/build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar`
  (`sha256sum` and streaming `hashlib.sha256`, 10,237,259 B) = identical
  64-hex value; also matches `docs/SJ-FINAL-REPORT.md` and
  `docs/SJ-SHA-REVIEW.md`.
- No second corrupted variant in `FINAL-SUMMARY.md`: the 82-hex duplicated
  string from the pre-fix `:204` occurs **0 times**; no `maxPortalLayer`-style
  leftover/other ≥64-hex token claims the SJ jar (the §8c `:425` truncated
  `ede41ee6…` at §8c `:425` is a valid abbreviation). The only other
  64-hex tokens in the doc are the labelled clean-room (`a919d4ba…`) and
  Sable/Sodium (`3b06595…`/`2cb58421…`) jars. (The 82-hex string still exists
  only in `FINAL-SUMMARY-REVIEW.md:28`, quoting the old error — expected.)

## 2. IP lines (must-fix 2) — PASS, with supersession note

- `FINAL-SUMMARY.md` (§6 `:309-320`, steps `:338-343`, status `:361-365`,
  §8a `:393-396`, §8d `:434-444`) now consistently states:
  `enableImmPtlChunkLoading=false`, `maxPortalLayer` **5→2**,
  `serverSideNormalChunkLoading` stays `true`, aeroscapes commit **`4c9fe0e`**
  (pushed; runbook note `df8fbf6`), sandbox-boot-verified with honest
  limitation (playerless boot proves config loads; behaviour unproven),
  live portal round-trip test **pending**, inert until deploy+restart.
- Rollback is explicit restore-**BOTH** at all three sites:
  `enableImmPtlChunkLoading=true` **and** `maxPortalLayer=5`. This matches
  `OPS-RUNBOOK.md` §3a as amended: step 2 rollback restores the flag, step 7
  rollback restores `maxPortalLayer=5` — FINAL's "recorded separately in
  steps 2 and 7" is accurate.
- Verified against aeroscapes **now** (`df8fbf6`, `config/immersive_portals.json`):
  `"maxPortalLayer": 2`, `"enableImmPtlChunkLoading": false`,
  `"serverSideNormalChunkLoading": true`; clean worktree. Commit `4c9fe0e`
  exists ("Best-attempt IP ticket fix: enableImmPtlChunkLoading=false,
  maxPortalLayer=2 (pending live portal test; rollback §3a)"), diff flips
  exactly those two values 5→2 / true→false, and is contained in
  `origin/main` (0 ahead / 0 behind) — "pushed" is true.
- Supersession (not a mismatch): `FINAL-SUMMARY-REVIEW.md` must-fix 2 said
  `5→3` because at its review end the IP edit was an **uncommitted worktree**
  diff at 3. The IP-BEST commit that actually landed chose **2**; Hy
  correctly followed the landed commit/config, not Flash's interim figure.
  No stale `5→3`, "`maxPortalLayer` cut", or "see aeroscapes git log" remains
  in `FINAL-SUMMARY.md` (all grep counts 0).

## 3. §7 heads (must-fix 3) — PASS at write time, drift listed only

`FINAL-SUMMARY.md:367-379` (snapshot `ebf726a` / `df8fbf6` / `3084a02`)
re-verified read-only (`git fetch origin` + `rev-list --count`):

| Repo | §7 claim | Re-check | Result |
|---|---|---|---|
| vanilla-stargate | `ebf726a`, 37 ahead / 0 behind, "+1 = 38 pending" | `origin/main..ebf726a` = 37; `origin/main..5f44c96` = 38 | exact at write time |
| aeroscapes-server | `df8fbf6`, 0/0 pushed clean | HEAD = `origin/main` = `df8fbf6`, 0/0, clean | exact |
| doomgate-sj | `3084a02`, 0/0 pushed clean | HEAD = `origin/main` = `3084a02`, 0/0, clean | exact |

Current drift (acceptable, caveated): vanilla HEAD is now `5f44c96`
(38 ahead) — precisely the "+1 for this fix commit" §7 predicted — and this
review adds one more. The "heads at write time" heading, "point-in-time
snapshot and may move with parallel agents" (`:369-373`), and "re-snapshot
… immediately before the orchestrator batch push" (`:384-386`) caveats are
present. Aeroscapes and doomgate-sj have not moved.

Nit (non-blocking): §7 says snapshot "2026-12-26 23:45 UTC" while `5f44c96`
committer time is 23:43:46Z. Heads/counts are exact regardless; timestamp
only.

## 4. §8a precondition + §4 prune decomposition — PASS

- §8a (`:393-396`): "**precondition: aeroscapes IP-best commit pushed** —
  `4c9fe0e` … `df8fbf6` verified pushed at write time" precedes the deploy
  pull — the precondition Flash §5(i) asked for is present (and satisfied).
- §4.7 (`:192-199`): 1,119 files = **1,111 D + 8 M**; **1,108 assets**
  (305 `.png` + 791 `.json` + 12 `.mcmeta`) + 3 `.ogg`
  (`matok_{holster,fire,engage}.ogg`) = 1,111 D; 8 M = 6 lang JSONs
  (`cs_cz/en_us/fr_fr/ja_jp/pt_br/ru_ru`) + `sounds.json` + `SoundInit.java`.
  Recomputed from `git show --name-status 3084a02` in doomgate-sj:
  `D=1111 (json 791, png 305, mcmeta 12, ogg 3), M=8` with the same file
  list — matches Flash's reconciliation and Hy's inserted text exactly.

## 5. Scope — PASS

`git show --stat 5f44c96` = **1 file** (`docs/FINAL-SUMMARY.md`,
51 insertions / 35 deletions). No other files touched.

## Residuals

- **Must-fix in `FINAL-SUMMARY.md`: none.**
- Nit: §7 "23:45 UTC" vs commit 23:43:46Z (above).
- Out of scope (not a FINAL defect): aeroscapes runbook §3a step 2 body
  still contains pre-existing live-only A/B framing below its "APPLIED in
  repo" header; FINAL's pointer to steps 2+7 for the split rollback values
  is nevertheless accurate. Left to that repo's reviewers.
