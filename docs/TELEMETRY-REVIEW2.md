# TELEMETRY-REVIEW2 — cross-check of triage alignment fix (`d3242d0`)

Reviewer: Hy (flash), independent cross-check — review only, no config change, no push.
Subject: `d3242d08795cb08780eaecb7308fbebe3662e8b0`
"[tune][deepseek-flash] Align triage Step 0 backup with runbook §3a + wording fixes",
checked against the prescriptions in `TELEMETRY-REVIEW.md` (`36855b4`), current
`OPS-RUNBOOK.md` §3a in `aeroscapes-server` (after `174b948`),
`scripts/btrfs_snapshot.sh`, `docs/TELEMETRY-TRIAGE.md`, and `git show d3242d0`.

**Verdict: PASS — 4/4 checks clean.** All `36855b4` prescriptions addressed;
Step 0a is a command-for-command mirror of §3a Step 0 (no understated backup
items), the GC cause inference is softened, cross-portal view is present in both
required places, and the commit is scoped to the triage doc only. Non-blocking
residuals listed in §5.

## 1. Step 0 fidelity vs OPS-RUNBOOK §3a — PASS

`TELEMETRY-TRIAGE.md:119-190` now declares §3a authoritative and mirrors it:

- **Safety preamble (`:124-128`):** warn players, confirm `rcon-cli list` shows 0
  online, `rcon-cli save-all flush` before snapshot/backup, uid-1000 requirement
  for helpers writing `/data`, `chown 1000:1000`, verify
  `find /data -maxdepth 2 -user root`. Matches §3a `:360-366` (triage's
  "before snapshot/backup" is no weaker than "before the first snapshot").
- **Snapshot-scope note (`:130-135`):** `btrfs_snapshot.sh` snapshots only
  `aeroscapes_world`, detects `level-name=` in `/data/server.properties`,
  defaults to `aeroscapes_world`, skips at 0 players unless `--force`, does not
  cover `aeroscapes_skyworld` or other `/data/<world>` dirs, so the `cp -a` loop
  must cover every world. Verified against `scripts/btrfs_snapshot.sh:10-13,15-16,44`
  (`cp --reflink=always -r "/data/${LEVEL_NAME}"` alone).
- **Full tree list + all-worlds loop (`:137-158`) vs §3a `:379-399`:** identical
  command sequence — `DATE`, `BACKUP=/data/backups/pre-maint-${DATE}`,
  `mkdir -p "$BACKUP"`, then `cp -a` of `/data/mods`, `/data/config`,
  `/data/defaultconfigs`, `/data/global_packs`,
  `/data/automodpack/host-modpack/main` (→ `host-pack-main`),
  `/data/aeroscapes_world/datapacks` (→ `world_datapacks`), `ls -d /data/aeroscapes_*`,
  `mkdir -p "$BACKUP/worlds"`,
  `for W in /data/aeroscapes_* /data/world; do [ -d "$W" ] && cp -a "$W" "$BACKUP/worlds/$(basename "$W")"; done`
  (covers `aeroscapes_skyworld` + any other loaded world), `/data/server.properties`,
  `/data/user_jvm_args.txt`, `/data/logs`, and
  `/data/scripts/btrfs_snapshot.sh pre-maint-${DATE} --force`. Only additions are
  explanatory comments and a final `ls -la "$BACKUP" "$BACKUP/worlds"` check.
  **No §3a item is missing** — the abbreviated-copy understatement flagged in
  `36855b4` is fully resolved.
- **Snapshot flags:** `pre-maint-${DATE}` as `$1` (label), `--force` as `$2`;
  matches script usage (`FORCE="${2:-}"`, bypass on `FORCE != "--force" &&
  LABEL != "--force"`) and is needed because the preamble establishes 0 players
  online. Correct.
- **0b baseline (`:160-167`):** exact §3a `:401-406` commands plus `date -u`.
- **0c/0d + post-restart GC verification (`:169-190`):** triage-specific
  additions, consistent with §3a `:409-418` (`ls -l /data/logs/gc.log*`,
  `tail -n 5 /data/logs/gc.log*`, rotation files across restarts) and §3a Step 1
  `free -g` headroom prerequisite; extra `head -n 3` and `jcmd`/cmdline flags
  checks serve the softened GC-cause caveat.

Divergences (none understate §3a):
1. `:172` uses placeholder `/path/to/aeroscapes-server/server/user_jvm_args.txt`
   instead of §3a's repo `server/user_jvm_args.txt` (an improvement over the old
   unconfirmed `repos/...` path, but still requires operator substitution).
2. §3a's window-boundary notes file (`NOTES=/data/logs/maintenance-window-notes.txt`,
   `step-N <label> start|end` markers at `:353-358`) and Spark log-marker/grep
   procedure (`:423-428`) are only abbreviated in triage (`:224`); triage `:117`
   does state "one variable per restart where practical".
3. §3a's GC-logging rollback (restore `$BACKUP/user_jvm_args.txt` and restart,
   `:420-421`) is not restated in Step 0, though that backup is now taken in 0a.

## 2. GC inference softening — PASS

`grep -nE "ineffective|not effective"` on `TELEMETRY-TRIAGE.md`: **0 hits**.
Remaining instances are consistent-with phrasing:
- P6 row (`:20`): "consistent with `-Xlog` flags not being applied live (cause
  unproven: CWD-relative path vs env override)".
- Task B (`:68-71`): "Stale live log is **consistent with** the flags not being
  applied (e.g. CWD-relative resolution or an env override), but the exact cause
  is unproven — do not treat it as established until step 0 checks effective VM
  flags."
- P3 row (`:17`) still says "GC log stale ⇒ pauses unverifiable" — a factual
  statement about missing evidence, not a claim that `-Xlog` was ineffective;
  consistent with the Task B softening. Step 0 `:187-189` provides the
  effective-flags check.

## 3. Cross-portal view — PASS

- P1 next-action (`:15`): "Include cross-portal view checks
  (`enableCrossPortalView` behavior: both sides, look/walk through)."
- Step 2c matrix (`:220-222`): "portal matrix per OPS-RUNBOOK §3a Step 2" including
  "cross-portal view (`enableCrossPortalView` behavior): stand on both sides,
  look/walk through, ship/gate crossing if available" — matches §3a `:459-462`.
Sensible: `enableCrossPortalView` stays `true` during the A/B (only
`enableImmPtlChunkLoading` is flipped), so checking visual/physical traversal
from both sides in both directions is the right regression gate for portal
integrity, not just entry/teleport success.

## 4. Scope — PASS

`git show --stat d3242d0`: `docs/TELEMETRY-TRIAGE.md | 80 +++...---`,
61 insertions / 19 deletions, **1 file changed**. No config, script, GC-flag, or
runbook edits in this commit.

## 5. Worst residual

No blocking issue. The main residual is the `/path/to/aeroscapes-server/...`
placeholder in 0c (a copied-verbatim `cp` would fail harmlessly, with no data
loss because 0a already backed up `/data/user_jvm_args.txt`), plus the omitted
`$NOTES` window markers / GC rollback restatement; triage `:121-122` makes §3a
authoritative, so following the runbook covers both.
