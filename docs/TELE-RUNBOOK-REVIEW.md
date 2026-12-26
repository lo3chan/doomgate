# Review: OPS-RUNBOOK §3a maintenance window vs telemetry §7/§9 (`f8b8a5d`)

Cross-check by Muse (Ember), reviewer — review only, no changes to
`aeroscapes-server` made. Subject: `f8b8a5dd336a8718e994f5794d7e0878cc86dde5`
"[tune] OPS-RUNBOOK: maintenance-window procedure from live telemetry (IP tickets A/B, memory, GC log)".

**Verdict: PASS WITH NITS — ship as procedure; no blocking telemetry-fidelity
deviations. One ops-completeness fix recommended before the window (Step 0
world-backup scope, §3 below).**

## 1. Copy fidelity — PASS (byte-identical)

- Source: `/tmp/opencode/uploads/af17c89d-…/Aeroscapes-Telemetry-Findings-2026-12-26.md`
- Repo copy: `TELEMETRY-2026-12-26-PRE-FIXES.md` (aeroscapes-server root)
- `cmp` → byte-identical; both **681 lines**
- sha256 (both): `0110fb4ac44843f4a17d75e872ae5ec86b4d1d43c6dc970569cd63a28726a986`

## 2. Procedure fidelity vs telemetry §7 (DeepSeek order) — PASS with nits

| Telemetry §7 element | Runbook §3a | Result |
|---|---|---|
| Step 0 backup + snapshot configs/logs, GC logging, host free RAM | Step 0 (`OPS-RUNBOOK.md:368-405`): full backup block, baseline greps, `free -g`; GC fix treated as precondition restart before Step 1 | PASS (nit: no Step-0 rollback line — telemetry: "restore prior JVM flags if logging problematic"; nit: `ls`/`tail` confirms GC writes, not rotation) |
| Step 1 limit 8.6→12 GB, heap stays 6 GB, ≥~4 GB free | Step 1 (`:417-433`) | PASS |
| **Limit-before-heap / NEVER 8G heap in 8.6G box** | Bold warning present (`:421-423`): non-heap ~1.8–2.0 GB, near-certain OOM-kill | PASS |
| Step 2 `enableImmPtlChunkLoading=false`, keep normal=true | Step 2 (`:435-451`), live `/data/config/immersive_portals.json` | PASS — see key check below |
| Portal matrix OW↔nether, OW↔aether both ways | "OW↔Nether both ways, OW↔Aether both ways, multiple portals, cross-portal view" (`:444-446`) | PASS (expanded beyond telemetry) |
| Rollback even if errors drop but portals broken | "`restore … even if errors drop but any portal is broken`" (`:449-451`) | PASS |
| Step 3 C2ME jar park (full A/B) **before** Step 4 `asyncSerialization` | Steps 3→4 in that order (`:453-477`); park = `/data/mods_disabled/`, correctly distinguished from archive-only repo `mods_disabled/` | PASS |
| `reduceLockRadius` absent in alpha.124 — do not apply old advice | "that option does not exist in alpha.124" (`:476-477`); repo `config/c2me.toml:120-123` confirms `[chunkSystem] asyncSerialization = "default"`, no such key | PASS |
| Step 5 heap 6→8 GB only with limit ≥12 GB | Step 5 (`:479-484`) | PASS (nit: `SoftMaxHeapSize=5G` in repo `server/user_jvm_args.txt` not addressed — telemetry §7 also omits it; operator should confirm intent before Step 5) |
| Step 6 view-distance 12→10 via container **env** | Step 6 (`:486-499`): env-forced/ITZg snap-back warning, stack 125 compose `VIEW_DISTANCE`, verify effective value | PASS |
| Step 7 optional portal-cost (`maxPortalLayer` 5→2/3, cross-view off) | Step 7 (`:501-504`): 5→3 and/or `enableCrossPortalView:false` | PASS (minor narrowing: offers 3 only, omits 2) |
| Step 8 `sync-chunk-writes=false` optional/late + data-loss caveat | Step 8 (`:506-514`): only if disk latency proven, "currently NOT recommended" on NVMe+LZ4, MC-177542, crash data-loss risk, restore backup only on corruption | PASS |
| 24 h soak metrics | Acceptance metrics present (near-zero ImmPtl/min, worst stall vs 5,476 ms baseline, mem margin, portals both ways) but phrased **inside** "If applied…" (`:509-514`); telemetry §1/§7 puts the soak after portal-cost tuning as the final step | NIT — make final 24 h soak unconditional |
| One variable per restart; log markers | Attribution rules + `$NOTES` start/end markers (`:350-358`), spark-start marker (`:409-412`), errors/min computation (`:413-415`) | PASS |

**IP config key check (against repo `config/immersive_portals.json`, current):**
`"serverSideNormalChunkLoading": true` and `"enableImmPtlChunkLoading": true`,
also `"indirectLoadingRadiusCap": 4`, `"lagAttackProof": true`,
`"enableServerPerformanceAdjustment": true`, `"enableCrossPortalView": true`,
`"maxPortalLayer": 5` — every quoted name/value in §3a Step 2 matches the repo
file exactly. No path/key errors.

Minor omissions (non-blocking): Step 4 drops telemetry's parenthetical
"later non-legacy scheduling as separate higher-risk test" (rollback to
`"default"` ≡ telemetry's `true` in this file's format is correct).

## 3. Ops-safety details — PASS with one substantive nit

- **chown 1000:1000 (telemetry §9 crash-loop):** present (`:360-366`) — 250,012
  root-owned files, `AccessDeniedException` on `/data/config/fml.toml`,
  `user_jvm_args.txt: Permission denied`; future helper writes as uid 1000 or
  `find /data -user root -exec chown 1000:1000 {} +`. Correctly adapts §9's
  literal helper-mount path `/gd` to live `/data`. Nit: verify step
  `find /data -maxdepth 2 -user root` is shallower than the full-tree record
  (0 root-owned of 250,012) — use an unbounded find pre-window.
- **btrfs_snapshot usage:** correct per `scripts/btrfs_snapshot.sh` — label arg,
  `--force` second arg bypasses the 0-player skip (`:10-13,44` semantics),
  `cp --reflink=always -r "/data/${LEVEL_NAME}"` into
  `/data/backups/snapshots/world_<timestamp>_<label>`. The runbook's
  0-players + `save-all flush` precondition plus `--force` call is right.
- **WORST ISSUE — Step 0 "Full world backup" scope:** the block copies only
  `aeroscapes_world/datapacks` and relies on the btrfs snapshot, which covers
  **only** `LEVEL_NAME` (`aeroscapes_world`). There is no file copy of
  `aeroscapes_skyworld` (or other `/data/<world>` dirs). Current
  `DEPLOY-CHECKLIST.md` §1 (vanilla `2c524fa`, landed minutes after `f8b8a5d`)
  explicitly requires `cp -a` of every world save because the snapshot cannot
  restore skyworld. Recommend adding the DEPLOY §1 worlds loop to §3a Step 0
  before the window; a rollback from the §3a backup alone would leave skyworld
  at whatever state it reached after the window.
- **Baseline greps:** exact — `grep -c ImmPtlChunkTickets "$LOG"` (baseline
  4,822) and `grep -c "Can't keep up"` (68) (`:391-392`), matching telemetry §6.
- **Spark RCON-empty quirk (§5):** stated accurately (`:407-412`) — RCON `spark`
  CLI stdout came back empty this session; drive/verify via log markers
  (`grep -iE 'spark|profiler'`), keep ≥900 s. Telemetry Step 2 lists a 5–10 min
  Spark; runbook's 900 s is a strengthening, not a deviation.

## 4. Scope / headings / remote — PASS

- `git show f8b8a5d --stat`: **2 files only** — `OPS-RUNBOOK.md` (+178) and
  `TELEMETRY-2026-12-26-PRE-FIXES.md` (+681); 859 insertions, nothing else.
- Parallel `server/user_jvm_args.txt` GC-log change is **not** in the commit
  (empty diff for that path in `f8b8a5d`); at review time it sits uncommitted
  in the aeroscapes working tree (`logs/gc.log`→`/data/logs/gc.log`, filecount
  5→3, filesize 10M→16M). §3a's conditional "after the gc.log fix commit is
  deployed" phrasing correctly forward-references it.
- Headings intact: `## 1, 2, 3, 3a, 4, 5, 6` — §3a sits between §3 (ends :336)
  and §4 (:516) with no renumbering; the doc has no top TOC to update. Nit:
  §6 Quick links does not yet list the new TELEMETRY evidence file.
- Remote: `git ls-remote origin HEAD` == `f8b8a5d…` exactly, and local HEAD ==
  `f8b8a5d` — equal, so the "head == f8b8a5d or descendant" condition holds.

## Summary of deviations / nits (none blocking)

1. Step 0 backup omits skyworld/other-worlds file copy — **worst issue**, fix before window.
2. 24 h soak conditional on applying `sync-chunk-writes=false` (should be unconditional final step).
3. Step 0: no GC-log rollback line; GC check confirms writes, not rotation.
4. Step 4: non-legacy-scheduling alternative omitted; Step 7: `maxPortalLayer` 2 dropped (3 kept).
5. Step 5: `SoftMaxHeapSize=5G` decision unstated (telemetry silent too).
6. §6 Quick links missing TELEMETRY entry; chown verify find is `-maxdepth 2` only.
