# Review: OPS-RUNBOOK §3a amendments (`174b948`)

Cross-check by Hy (flash), reviewer — review only, no changes to
`aeroscapes-server`. Subject: `174b948573fe559a7e7cadcc1a1db567bb9509aa`
"[tune] Runbook §3a amendments: all-worlds backup + review nits", cross-checked
against `TELE-RUNBOOK-REVIEW.md` (`732ae77` nits + worst issue), current
`OPS-RUNBOOK.md` §3a, `server/user_jvm_args.txt`, `scripts/btrfs_snapshot.sh`,
`config/c2me.toml`, `README.md`, and `DEPLOY-CHECKLIST.md` §1.

**Verdict: PASS — 6/6 amendments verified; no botched items.** All five
`732ae77` nits including the worst Step-0 world-backup gap are addressed;
non-blocking residuals noted below.

## 1. Step 0 all-worlds backup — PASS

- Explicit snapshot-scope prose at `OPS-RUNBOOK.md:368-377`: `scripts/btrfs_snapshot.sh`
  snapshots **only the main world `aeroscapes_world`**, detects `LEVEL_NAME`
  from `level-name=` in `/data/server.properties` (default `aeroscapes_world`),
  copies `cp --reflink=always -r "/data/${LEVEL_NAME}"` alone into
  `/data/backups/snapshots/world_<timestamp>_<label>`, skips on 0 players unless
  `--force`; explicitly does **not** cover `aeroscapes_skyworld` or other
  `/data/<world>` dirs. Matches `scripts/btrfs_snapshot.sh:10-13,15-16,44`
  exactly.
- `$BACKUP/worlds` loop (`:389-395`) is verbatim the `DEPLOY-CHECKLIST.md:104-110`
  loop: `ls -d /data/aeroscapes_*` discovery, `mkdir -p "$BACKUP/worlds"`,
  `for W in /data/aeroscapes_* /data/world; do [ -d "$W" ] && cp -a "$W" "$BACKUP/worlds/$(basename "$W")"; done`.
  POSIX-sh syntactically sane: unmatched globs stay literal and are skipped by
  `[ -d "$W" ]`; quoting handles spaces; `basename` yields distinct targets.
- Paths live-correct per `README.md:12,30,82` (`aeroscapes_world`,
  `aeroscapes_skyworld`, legacy `world/`) and `DEPLOY-CHECKLIST.md` §1.
  Redundant but harmless: `aeroscapes_world` is copied twice (datapacks line
  388 plus full-world loop).

## 2. Step 9 soak unconditional — PASS

`Step 8` (`:532-537`) is now toggle-only (`sync-chunk-writes=false`, caveat,
rollback); `Step 9 — 24 h soak (unconditional final step)` (`:539-544`) states
"Run after step 7 / the last applied change regardless of whether any optional
change (step 8 toggle, this or earlier) was applied" and retains all acceptance
metrics (near-zero ImmPtl ERRORs/min, no abnormal `Can't keep up` worst vs
5,476 ms baseline, memory margin, portals OK both ways). Reads as the final
step independent of the toggle.

## 3. Step 0 GC rollback + writes/rotation verification — PASS

- Rollback line (`:420-421`): "**Rollback (GC logging, telemetry §7 step 0):**
  if GC logging causes problems, restore prior JVM flags from
  `$BACKUP/user_jvm_args.txt` and restart." `$BACKUP/user_jvm_args.txt` is
  indeed in the Step-0 snapshot list (`:397`), so the path and backup
  consistency hold; mirrors telemetry §7 step 0 / §9 ("Restore prior JVM flags
  if logging problematic").
- Writes + rotation wording (`:409-418`): "confirm fresh GC log **writes after
  restart** (file grows) **and** rotation files exist across restarts
  (`filecount=3`; rotated `gc.log.*` files present, not just a single file)",
  with `ls -l /data/logs/gc.log*   # gc.log + rotated files exist; fresh mtime/size`.
  Matches deployed flag `-Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M`
  in `server/user_jvm_args.txt`.

## 4. Step 4 non-legacy scheduling — PASS

`:492-497`: "**Separate higher-risk alternative (own restart):** test non-legacy
scheduling (`useLegacyScheduling=false` in the same `[chunkSystem]` block) as
its own experiment; measure the same workload, then roll back to legacy
(`useLegacyScheduling=true`)." `[chunkSystem]` spans `config/c2me.toml:120-189`
and `useLegacyScheduling = "default"` is at `:175` in that block; telemetry §7
documents live effective `useLegacyScheduling=true`, so `false` → `true` is the
correct experiment/rollback direction. `reduceLockRadius` warning intact.

## 5. Step 7 `maxPortalLayer` 5→2 or 3 — PASS

`:526-530`: "lower `"maxPortalLayer": 5` → `2` or `3` and/or set
`"enableCrossPortalView": false`"; restores prior IP values on rollback.
Matches telemetry §7 ("5→2/3") and closes review nit #4.

## 6. Step 5 `SoftMaxHeapSize=5G` note — PASS

Ground truth `grep -o 'SoftMaxHeapSize[^ ]*' server/user_jvm_args.txt` →
`SoftMaxHeapSize=5G` (full flag `-XX:SoftMaxHeapSize=5G`). Runbook `:502-506`
quotes `-XX:SoftMaxHeapSize=5G` accurately, explains that raising `-Xmx` to 8G
while SoftMax stays 5G leaves a 5G soft cap, directs revisiting
`SoftMaxHeapSize` in the **same change** (raise proportionally, e.g. 7G, or
remove), and gives `grep SoftMax /data/user_jvm_args.txt` verification.

## Scope / headings / remote — PASS

- `git show 174b948 --unified=0`: exactly **8 hunks**, new-side line ranges
  370-377, 389-395, 411-413, 416, 420-422, 492-497, 502-507, 527-544 — all
  inside §3a (`## 3a` at :338, next `## 4` at :546). One file changed
  (`OPS-RUNBOOK.md`, +52/-22). No §3 (pre-3a) or §4+ edits.
- Headings intact: `## 1, 2, 3, 3a, 4, 5, 6`; no renumbering.
- Push check (`gh api repos/lo3chan/aeroscapes-server/commits/main`): `main`
  HEAD == `174b948573fe559a7e7cadcc1a1db567bb9509aa` (parent `4fb8318`),
  matching local `HEAD`, `origin/main`, `origin/HEAD` — 174b948 is origin/main
  HEAD, as required.

## Residual (non-blocking)

1. **Worst residual:** GC rollback may not restore *pre-GC* flags if the
   `gc.log` fix (`4fb8318`, already in `origin/main`) was deployed before the
   Step-0 backup — then `$BACKUP/user_jvm_args.txt` already contains the new
   rotating `gc.log` flags. The procedure implies deploy-after-backup
   ("After the gc.log fix commit ... is deployed"), so this only bites an
   operator who skipped ordering; adding "snapshot before deploying the GC
   fix, or keep the pre-fix flags separately" would close it.
2. Step-0 backup omits `/data/resourcepacks` and `/data/scripts` present in
   `DEPLOY-CHECKLIST.md` §1 (no tuning step edits them; matters only for full
   restore). Also `find /data -maxdepth 2 -user root` ownership check remains
   shallow, and §6 Quick links still lacks the TELEMETRY evidence file — both
   carried over from `732ae77`, out of scope for these 6 amendments.
