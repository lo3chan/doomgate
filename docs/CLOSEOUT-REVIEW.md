# CLOSEOUT-REVIEW — Cross-family recompute of CLOSEOUT-VERIFY (054841a)

Reviewer: Hy (`hy4.1-flash`). Target: `docs/CLOSEOUT-VERIFY.md` (commit `054841a`, DeepSeek Flash) against `stargate-lab/aeroscapes-server` (read-only; `git fetch --dry-run`, no push). Every quoted figure below was independently recomputed, not copied from the sweep.

## Verdict

**PASS (recompute fidelity).** Zero hash, count, checker, config, EntityCulling, runbook, or jar mismatches. The sweep's quoted values are exact and its stated command (`python3 tools/check_mod_compat.py --root .`) is accurate. One time-bounded claim has since gone stale due to a parallel commit, not a sweep error (see Drift).

## Independent recomputation

| Item | Sweep claim | Recomputed | Match |
|---|---|---|---|
| `mods/*.jar` | 159 | 159 (`ls -1`, `glob.glob`, `os.listdir` all 159) | yes |
| `client/mods/*.jar` | 26 | 26 (`ls -1`, `glob.glob`, `os.listdir` all 26) | yes |
| Hidden / non-`.jar` / `.jar.client` stragglers | none claimed | `mods/` non-jar `[]`, hidden `[]`; `client/mods/` non-jar `[]`, hidden `[]`; no `*.jar.client` anywhere | yes |
| Sable sha256 + LFS | `3b06595f…` | `3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090` both file and `git lfs ls-files --long` | yes |
| Doomgate sha256 / size / LFS | `a919d4ba…`, 316518 B | `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69`, 316518 B, LFS identical; `ls -l mods/doomgate*` exactly 1 jar | yes |
| Sodium sha512 | `6908e261…` | `6908e26136de93527135ac8985e2db6908a44f4d6177caae384a435a9cc1ca5f8f9bea8caa074ccee683284c5ee3512d30129011ae990eebacdab7a5ef8715a4` | yes |
| Sodium/Iris sha256 + LFS | `2cb58421…`, `60d5f8bf…` | identical file and LFS oids; `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` present | yes |
| Checker `python3 tools/check_mod_compat.py --root .` | exit 0; SERVER 159/413/304/0/0/0/5/0/30; CLIENT 168/437/316/0/0/0/5/0/0; `CLIENT_OLD_SABLE_2_0_7` 1; self-test PASS (22) | exact same exit 0 and all three summary rows; self-test PASS (22 cases); both findings sections "No triggered incompatibilities, missing requirements, or required version violations." | yes |
| `config/immersive_portals.json` | L3 `maxPortalLayer: 2`, L21 `enableCrossPortalView: true`, L43 `serverSideNormalChunkLoading: true`, L47 `enableImmPtlChunkLoading: false`, `dimStackPreset` absent (`grep` exit 1) | exact line numbers and values; `grep -n dimStackPreset` exit 1 | yes |
| `server/user_jvm_args.txt` | `-Xmx6G`, `-XX:SoftMaxHeapSize=5G`, `-Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M` | exact full-line match | yes |
| EntityCulling | both sha256 `4d901992…`, `diff -q` exit 0, 4 Create ids once per file (raw 2 each) | `4d901992a9658b0539a35196db4db7f11ff89a706839759a281bd9567ee885fa` both; `diff -q` 0; `grep -c` 2/file and JSON whitelist count 1/file for all 4 ids | yes |
| Runbook `APPLIED in repo` | 2 (Steps 2 at L451, 7 at L526) | 2 at L451 and L526 (unchanged after `ff96f40`) | yes |
| Runbook §3 paired lines | L202, L203, L242, L243, L261 | exact quoted text at those line numbers | yes |

## Doc fidelity / drift

- **No recompute mismatches, no count drifts, no overstated technical claims.** Sweep's "clean at sweep time" is supported: commit `054841a` at `23:45:55 UTC`, `df8fbf6` at `23:42:25 UTC`, clean `git status --porcelain=v1`, `main...origin/main` 0/0 at that moment.
- **Post-sweep head drift (parallel agent, note only):** the RUNBOOK-IPWORD fixer landed `ff96f40` (`[tune] Runbook §3a: Step 2 body past-tense after repo-applied IP fix`) at `23:46:16 UTC`, 21 s after the sweep commit. Repo HEAD/origin are now `ff96f40` with clean status (`## main...origin/main`, 0/0). Diff `df8fbf6..ff96f40` touches only `OPS-RUNBOOK.md` (12+/13-); it leaves `APPLIED in repo` count (2), Step 2/7 line numbers (451/526), §3 paired lines, and every checked config/jar/hash untouched. Thus CLOSEOUT-VERIFY's `## Drift` section ("HEAD remains `df8fbf6` throughout; git status clean; origin 0/0") is now **stale as a current-state statement**, though accurate for the sweep window.
- **Worst issue:** that unqualified HEAD claim — a reader at review time would see `df8fbf6` quoted as current while HEAD is `ff96f40`. Time-stamp the HEAD block or note `df8fbf6` as sweep-time HEAD; no re-sweep of checks is required.
