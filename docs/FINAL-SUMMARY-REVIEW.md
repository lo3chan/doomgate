# FINAL-SUMMARY accuracy review (reviewer `Flash` / deepseek-flash)

Scope: `docs/FINAL-SUMMARY.md` at commit `5bde9e1` ("Final program summary"),
spot-checked against `docs/REPO-STATE.md`, `docs/RELEASE.md`, `docs/TESTING.md`,
`docs/SPEC-V1.md`, `docs/TELEMETRY-TRIAGE.md`, `docs/DEPLOY-CHECKLIST.md`,
`docs/SJ-FINAL-REPORT.md` (HEAD `38308c1` update), `docs/USER-SMOKE.md`,
`docs/NESTED-*.md`/`SABLE207-PREP.md`, `aeroscapes-server` `TUNE-FINAL-REPORT.md`/
`OPS-RUNBOOK.md`, and `git log`/`git show` in all three repos. A parallel edit
landed during review: `88506ec` (Muse, "Final summary: record IP ticket fix as
repo-applied best-attempt") — noted where it supersedes `5bde9e1`.

Verdict: **PASS with one must-fix figure corruption** (fork jar SHA-256 at
`FINAL-SUMMARY.md:204`) and doc-consistency follow-ups on IP rollback wording,
the `§7` head table, and the not-yet-committed Aeroscapes IP config edit.

## 1. Number/sha verification (all traceable unless marked)

| Claim in FINAL-SUMMARY | Source check | Result |
|---|---|---|
| Clean-room release `v1.0.0`, `2026-12-26T15:36:17Z`, `doomgate-1.21.1-1.0.0.jar`, 316,518 B | `docs/REPO-STATE.md:90`; jar sha `a919d4ba…04cd69` at `:81` | MATCH |
| 90 JUnit tests (10 suites) / 39 GameTests (9 classes) | `docs/RELEASE.md:46-47`, `docs/TESTING.md:7,22` | MATCH |
| Pack counts 159 server jars / 26 client jars / 301 config / 191 global_packs / 4 zzz zips | `TUNE-FINAL-REPORT.md` P3 (`:9`) and `:18`; `DEPLOY-CHECKLIST.md:21-22` | MATCH |
| Boot trajectory 38→33→29→28→25→7; residual 7 (2 sable_interaction_fix, 3 RuntimeDistCleaner, 1 lush tag, 1 sandbox e4mc) | `TUNE-FINAL-REPORT.md:18,171` | MATCH |
| Sable 2.0.7+Sodium 0.8.15 bundle `3e52904`; patched sha `3b06595…` 13,035,749 B; Sodium sha `2cb584…`; prose `3045a71` | `SABLE207-PREP.md:18,91`; aeroscapes `git show 3e52904` | MATCH |
| Sable/IP crash 2,998-line Prism log, 0 OOM, GL 4.6; bridge not the fix | `TUNE-FINAL-REPORT.md:86-88` | MATCH |
| SJ fork: 455 D / 113 kept recipes (568 parent, 57 M + 56 untouched), 7 mob types, 19 armor, 465 items/27 diamonds, license 438/20,850 B (442/21,186 at `5429aa1`, 23-line NOTICE), commits `6762aa9`/`76a08b7`/`5429aa1`/`78718fb`/`ec70417`/`bd656b8` | `SJ-FINAL-REPORT.md:34,85,117-124,170`; doomgate-sj git log | MATCH |
| SJ jar 10,237,259 B | `build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar`; `SJ-FINAL-REPORT.md:34` | MATCH |
| **SJ jar SHA-256 at `:204`** `ede41ee6a26350a462246bdc06a4c06e27ef6b6bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` | actual/both reports: `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` (64 hex) | **FAIL — 82 hex, duplicated middle segment** |
| USER-SMOKE commits `79da1ff`, `0ab2787`, `281c173`, `3467996`; 34 unchecked / 0 checked boxes | vanilla git log (`port-0` commits exist); `docs/USER-SMOKE.md` | MATCH |
| Telemetry 4,822 ImmPtlChunkTickets, 1,643 distinct / ≤18 repeats, `Can't keep up` ×68 worst 5,476 ms/109 ticks, 83→93%, ~1.8–2.0 GB non-heap, `Done (3.842s)`, `Done (7.976s)`, 212,586 B/1,833 lines gc.log, 250,012 root-owned | `docs/TELEMETRY-TRIAGE.md:15-20,44,80`; `OPS-RUNBOOK.md:362` | MATCH |
| Simulated#1452 stack incl. NF 21.1.263; Sable#1707 only render change 2.0.6→2.0.7 | `docs/NESTED-UPSTREAM.md:80,35` | MATCH |
| Commits `9ba6ae9`/`a909278`, `6ca3dc4`, `00e70c7`, `59c1d3a`, `e48638b`, `439813a`, `678aaf5`, `3908112`, `b40217e`, `7daf687`, `9c15056`, `4fb8318`, `beff7b8`, `390e399`, `3045a71`, `174b948` | aeroscapes git log | MATCH |

No other invented/untraceable figures found. Nit (not false): `§4.8` "JUnit PASS
(`8/8 invocations`)" elides the `2 JUnit` test count from `SJ-FINAL-REPORT.md:137`.

## 2. Asset-prune reconciliation (`3084a02`)

`git show --stat 3084a02` = **1,119 files changed, 95 insertions(+), 21,154
deletions(-)**; `--name-status` = **1,111 D + 8 M**. Exact decomposition:

- Deleted (`D`, 1,111): **1,108 assets** = 305 `.png` + 791 `.json` (models/
  blockstates/stellarview/etc.) + 12 `.mcmeta`; plus **3 `.ogg`** sound
  deletions (`sounds/matok_{holster,fire,engage}.ogg`).
- Modified (`M`, 8): 6 lang JSONs (`cs_cz`, `en_us`, `fr_fr`, `ja_jp`, `pt_br`,
  `ru_ru`) + `sounds.json` + `SoundInit.java`.

So "1,108 assets deleted" (asset prune) and "1,119 files changed (1,111 D / 8 M)"
are both correct at different scope; FINAL-SUMMARY's figure is accurate. Optional
clarification for readers: 1,111 D = 1,108 assets + 3 ogg; 8 M include the 6
lang files' dead-key edits.

## 3. IP steer compliance

- At `5bde9e1`, `§6` said repo `config/immersive_portals.json` was **unchanged**
  (both flags `true`) and `§8d` described step 2 as a live-only A/B — stale vs
  the steer.
- **Already fixed** by `88506ec` (landed during this review): `§6` now says
  "IP ticket fix — repo-applied best-attempt (applied 2026-12-26)" with
  `enableImmPtlChunkLoading=false` + `maxPortalLayer` cut; `§8d` says
  "repo-applied best-attempt … deploy those repo values".
- Outstanding defects in the corrected wording:
  1. **No sha to cite:** at review end aeroscapes HEAD is still `174b948`; the
     IP change exists only as an **uncommitted worktree diff** (`M
     config/immersive_portals.json`: `maxPortalLayer 5→3`,
     `enableImmPtlChunkLoading true→false`). FINAL-SUMMARY cites "see aeroscapes
     git log" / no commit — must add the IP-BEST commit sha once it lands (and
     ensure it is committed+pushed before the deploy pull in `§8a`).
  2. **Rollback pointer mismatch:** FINAL-SUMMARY says "rollback = restore both
     values per runbook §3a" (`:314`, `:335`, `:428`), but `OPS-RUNBOOK.md` §3a
     step 2 still says "Do **not** flip these in the repo", lists `maxPortalLayer:
     5`, and its rollback only restores `enableImmPtlChunkLoading: true`.
     Either update runbook §3a step 2 to the repo-applied values + explicit
     rollback (`enableImmPtlChunkLoading=true`, `maxPortalLayer=5`), or state
     those two rollback values directly in FINAL-SUMMARY and drop/qualify the
     "per §3a" pointer.
  3. Minor: state the actual cut (`maxPortalLayer 5→3`) instead of "`maxPortalLayer`
     cut".

## 4. Heads table currency (`§7`, `:367-369`)

Recorded at `5bde9e1`: vanilla `d3242d0` (33 ahead/0 behind), aeroscapes
`174b948` (0/0), doomgate-sj `3084a02` (0/0). At review end (read-only fetch of
`origin`):

- `vanilla-stargate`: HEAD now **`88506ec`** = **36 ahead / 0 behind**
  `origin/main` `58c7e8f`; +3 commits since `d3242d0` (`5bde9e1` summary,
  `05a6364` triage verify, `88506ec` IP wording). Worktree clean at check.
  `§7` table (and "adding one pending push") is stale — re-snapshot before the
  batch push.
- `aeroscapes-server`: HEAD **`174b948`** = `origin/main`, 0/0, but worktree has
  the uncommitted IP config edit (see §3). `§7`'s "0/0 pushed" hides that pending
  change.
- `doomgate-sj`: HEAD **`3084a02`** = `origin/main`, 0/0, clean — matches.

## 5. Pending-actions `§8` completeness

Covers deploy (`a`), Prism stale-jar removal + nested-contraption test +
Doomgate dial smoke (`b`), SJ `USER-SMOKE` pass (`c`), maintenance window steps
0–9 (`d`), fork release tag/version (`e`). Live-only Portainer edits are
covered: limit 8.6→12 GB named in `§8d` step 1; `VIEW_DISTANCE` env 12→10 is
step 6 via the "steps 4–9 as written in §3a" reference (`§6` names both
live-only env-forcing vars); `SPAWN_PROTECTION=0` noted in `§6`. Missing /
should add: (i) committing + pushing the Aeroscapes IP config change (currently
worktree-only) as a precondition to `§8a` pull; (ii) updating `OPS-RUNBOOK.md`
§3a step 2 to match repo-applied `enableImmPtlChunkLoading=false` +
`maxPortalLayer=3` and its explicit rollback values; (iii) optionally name
`VIEW_DISTANCE` env 12→10 inline in `§8d`.

## Must-fix lines

1. `docs/FINAL-SUMMARY.md:204` — replace the 82-hex corrupted jar SHA with
   `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`.
2. `docs/FINAL-SUMMARY.md:305-314`, `:332-335`, `:421-428` — cite the actual
   aeroscapes IP-BEST commit sha (or state worktree-uncommitted / pending
   commit), record `maxPortalLayer 5→3`, and fix the rollback pointer to
   explicit restore-both values (runbook §3a step 2 currently contradicts the
   repo-applied state).
3. `docs/FINAL-SUMMARY.md:367-369` (`§7`) — refresh heads/ahead counts
   (vanilla HEAD `88506ec`, 36 ahead; aeroscapes pending uncommitted IP edit).
