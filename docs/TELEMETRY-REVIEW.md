# TELEMETRY-REVIEW — cross-check of Muse's TELEMETRY triage (1ea89dd) + GC log fix (4fb8318)

Reviewer: Flash (independent cross-check). Review only; no config change, no push.

## Verdict: PASS with two doc-accuracy caveats (backup step incomplete vs runbook; stale-boot-cause inference). No repo/config/GC-flag error found.

## 1. IP config ground truth — PASS
- Repo `config/immersive_portals.json` (aeroscapes-server): line 43 `"serverSideNormalChunkLoading": true`, line 47 `"enableImmPtlChunkLoading": true`; both confirmed by `nl`.
- `dimStackPreset` absent from repo config (`grep` 0 hits) and from mirror; absence is the correct form per `TUNE-REVIEW-ipcfg.md` (explicit `null` broke Gson load).
- File identity: `config/immersive_portals.json` is the IP config file — jar strings in `mods/immersive_portals-6.0.7-all.jar` include `immersive_portals.json` + `qouteall/imm_ptl/core/platform_specific/IPConfig`; `TUNE-REVIEW-ipcfg.md` cites `IPConfig` + `GsonConfigSerializer`. Deployed path `/data/config/immersive_portals.json` matches repo mirror layout.
- Caveat: neither `boot-sable207.log` nor `boot-telemetry-ipflip.log` contains an `applied config file immersive_portals.json` line. Actual lines are `Loading Immersive Portals config` (1022) and `iPortal Config Applied` (1023); triage cites only those real lines, so doc text is accurate. Boot log proves clean config load (no `Failed to load config` for IPConfig), not the file path itself.

## 2. Sandbox flip evidence — PASS
- Newest flip boot: `/tmp/opencode/aero-boot/boot-telemetry-ipflip.log` (mtime 23:30, flip script 23:28), script does `cd /tmp/opencode/aero-boot`, sleeps 105s then `stop`, logs to boot-telemetry-ipflip.log.
- `Done (7.976s)` (line 2778) matches builder; baseline `boot-sable207.log` `Done (8.940s)`.
- ERROR lines: 7 vs 7; normalized diff identical benign set: Mods Optimizer `sable_interaction_fix` parse ×2, RuntimeDistCleaner DEDICATED_SERVER ×3, TagLoader `aeroscapes:modifiers/presets/lush`, e4mc (only worker thread id/time differs). `ImmPtlChunkTickets` = 0 in both boots.
- `iPortal Config Applied`, `Loading Immersive Portals config`, `Immersive Portals Mod Initializing` all present in flip log.
- Mirror config restored: `/tmp/opencode/aero-boot/config/immersive_portals.json` currently has both flags `true`, matches backup `.orig`; differs from repo file only by trailing newline (repo has newline, mirror does not) — as doc states.
- Repo config unchanged (`git status` clean; diff vs origin/main empty).

## 3. GC fix (4fb8318) — PASS
- `git show 4fb8318`: `server/user_jvm_args.txt` only (1 line), old `logs/gc.log:time,uptime:filecount=5,filesize=10M` → new `-Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M`, all other flags unchanged. `server/run.sh` consumes `java @user_jvm_args.txt …`; matches triage.
- Sandbox proof file `/data/logs/gc.log` (not under aero-boot): `wc -lc` = 1833 lines / 212586 bytes, exactly as claimed. First line `[2026-12-26T23:28:41.648+0000][0.003s] Initializing The Z Garbage Collector`, last line `[2026-12-26T23:30:29.802+0000][108.157s] Metaspace used 288875K ...` — timestamps match doc. Sandbox JDK 21.0.13.1 (doc says valid JDK 21 sandbox / JDK 25 live; unified-logging syntax is valid on both).
- Mirror-relative `/tmp/opencode/aero-boot/logs/gc.log` untouched (mtime 23:15), proving absolute path write. Mirror `user_jvm_args.txt` restored byte-identical to `.orig`; backup copies exist in `/tmp/opencode/telemetry-backup/`.

## 4. Triage doc accuracy — PASS on telemetry facts; caveats on runbook-command parity
- Counts/values match telemetry upload: 4,822 total; ~23–28/min; 426/15 min lag-free window = 100% of ERRORs; 1,643 distinct coords up to 18×; all dimensions; memory 7.11–7.98 / 8.6 GB (83–93%), non-heap ~1.8–2.0 GB; live `Done (3.842s)`, 5 benign boot ERRORs; 6 ChunkSerializer; GC stale 19:11 17,566 B ×3. Config values (`indirectLoadingRadiusCap=4`, `lagAttackProof=true`, `enableServerPerformanceAdjustment=true`, `enableCrossPortalView=true`, `maxPortalLayer=5`) match repo file; `server.properties.example` has view-distance=10/spawn-protection=16 (sanitized, non-live) as doc says.
- Live-A/B-still-required honesty: present and correct (no players in sandbox ⇒ 0 tickets expected either way; proves only config load + boot, not ticket rate).
- **Caveat / fix in triage text:** Task C notes no compose and env-only values — verified accurate.
- **Step 0-2 vs OPS-RUNBOOK §3a (now at 174b948):**
  - Step 2 flip (`enableImmPtlChunkLoading=false`, normal stays true, same file path, rollback if errors unchanged or portals broken) is consistent. Step 1 (8.6→12G, heap stays 6G, 12884901888 check) consistent. Paths `/data/config/immersive_portals.json`, `/data/user_jvm_args.txt`, repo `server/user_jvm_args.txt` consistent.
  - **Gap (worst issue):** triage step 0a backup (`/data/automodpack/.telemetry-backup-*`, copies only `aeroscapes_world`, config, logs, user_jvm_args, server.properties) omits OPS-RUNBOOK required pieces: mods, defaultconfigs, global_packs, host-pack-main, world datapacks, **all world dirs including `/data/aeroscapes_skyworld`** (snapshot script covers `aeroscapes_world` only), and does not invoke `/data/scripts/btrfs_snapshot.sh` at all despite heading "backup, snapshot". Also omits §3a safety preamble (rcon save-all flush, 0 players, uid-1000 root-ownership check) and uses an unconfirmed `repos/aeroscapes-server/...` source path vs runbook's repo `server/user_jvm_args.txt`.
  - Minor: triage step 2 doesn't explicitly list cross-portal view in the portal matrix (runbook does), and calls step 0 "snapshot" without the script. Python rewrite in 2a drops any formatting/trailing newline nuance (functional JSON still valid).

## 5. Push states — PASS
- aeroscapes-server origin/main (now `174b948` runbook amendments on top) contains `4fb8318` as ancestor (`git log origin/main` and `git branch -r --contains 4fb8318`).
- vanilla-stargate `1ea89dd` is local only: absent from `origin/main` (`git show origin/main:docs/TELEMETRY-TRIAGE.md` fatal; origin/main is still `58c7e8f`); `git branch -r --contains 1ea89dd` empty.

## Bottom line
- IP evidence: valid; authoritative config file confirmed, flip load clean, mirror/repo restored.
- GC proof: fully reproduced (exact size/line count/timestamps, absolute-path write, restored mirror).
- Triage errors: (1) step 0 backup command in triage is materially weaker than OPS-RUNBOOK §3a (misses skyworld/mods/global_packs/etc and btrfs snapshot script); (2) minor inference "GC log stale ⇒ -Xlog not effective live" is unproven cause (CWD vs env override), though caveat for `JAVA_TOOL_OPTIONS` is given; (3) no `applied config file immersive_portals.json` boot line exists (doc did not claim it).
- Worst issue: incomplete backup recipe in triage step 0 could lose skyworld/other worlds if followed verbatim instead of runbook §3a.
