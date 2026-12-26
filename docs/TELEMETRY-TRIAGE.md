# TELEMETRY-TRIAGE — live telemetry findings (2026-12-26, pack b42991f) → actions

Source: user telemetry export `/tmp/opencode/uploads/.../Aeroscapes-Telemetry-Findings-2026-12-26.md`
(§6 P1/P3, §7 steps, §9). Live server dominant issue: `ImmPtlChunkTickets` 4,822 errors
(~25/min steady, even with zero tick lag), IP config both chunk-loading flags true,
GC log stale since deploy, container 8.6G vs heap 6G (83–93% used).

Builder: TELEMETRY (Muse). Tasks A–D below. Repo config for IP flags is **unchanged**
pending the live A/B (step 2); only the GC JVM-args file was changed + pushed.

## Finding → status table

| ID | Finding (telemetry §6) | Status after this triage | Next action |
|---|---|---|---|
| P1 | Immersive Portals chunk-ticket failures: 4,822× `ImmPtlChunkTickets`, ~23–28/min steady incl. lag-free Spark window (426/15 min = 100% of ERRORs), repeated same coords (1,643 distinct, up to 18×), all dimensions | **Sandbox evidence collected (Task A); live A/B still required.** Flip boots clean headless, but no players ⇒ no portal/chunk-ticket traffic exercised. Repo `config/immersive_portals.json` UNCHANGED (both flags still `true`). | Live step 2 (§7): `enableImmPtlChunkLoading=false`, keep normal=`true`, restart in maintenance window, 30–60 min incl. portal round-trips OW↔nether, OW↔aether both ways + 5–10 min fresh exploration; measure errors/min. Roll back if portals broken even if errors drop. Include cross-portal view checks (`enableCrossPortalView` behavior: both sides, look/walk through). |
| P2 | Exploration stalls: `Can't keep up` ×68, worst 5,476 ms/109 ticks, clustered on new-terrain push; 0 in lag-free Spark window | Unchanged, mitigation-only. `view-distance=12` is env-forced (stack 125), `sync-chunk-writes=true` on NVMe+LZ4 likely minor (DeepSeek: demote to optional/late, small data-loss risk) | Step 6 (after A/B): view 12→10 via container env (~29% fewer view columns). Do NOT touch sync-writes unless disk latency proven. Keep view constant during steps 2–3 so error baseline stays attributable. |
| P3 | Memory thin: heap `-Xmx6G` in 8.6 GB container, 83% (2 players) → 93% (3 players); ~1.8–2.0 GB non-heap by subtraction; GC log stale ⇒ pauses unverifiable | **Limit-first rule confirmed:** never raise heap inside 8.6G limit (8G heap + ~2G non-heap > limit ⇒ near-certain OOM-kill). Container limit `8.6→12G` (heap stays 6G) is a **live Portainer stack 125 edit** — repo has no compose (Task C). GC logging now fixed in repo + sandbox-verified (Task B) ⇒ step 0 GC part done repo-side, live deploy pending. | Step 1: verify ≥~4 GB host RAM truly free on `itso` (32 GB shared), then stack 125 limit 8.6→12G. Heap 6→8G only later (step 5) with limit ≥12G. |
| P4 | Waystones-removal residue: 6× `ChunkSerializer` recoverable, self-healing, 0 new in profile window | Clean / ignore. Confirmed no action. | None. |
| P5 | Boot health clean: `Done (3.842s)`, 0 FATAL / mixin / config-load failures; 5 benign boot ERRORs (Mods Optimizer sable_interaction_fix parse ×2 + RuntimeDistCleaner ×3) | Clean confirmed live; sandbox boots reproduce the same benign signature (7 ERROR lines incl. TagLoader lush + e4mc, see Task A) | None. |
| P6 (GC log) | `/data/logs/gc.log*` stale 19:11 pre-final-boot, 17,566 B ×3 frozen — consistent with `-Xlog` flags not being applied live (cause unproven: CWD-relative path vs env override) | **Fixed in repo + sandbox-verified (Task B):** `server/user_jvm_args.txt` now `gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M`, pushed `4fb8318`. Live deploy = step 0 below. | Deploy args file to live `/data/user_jvm_args.txt`, restart (step 0/1/2 window), verify mtime advances; if still stale, check effective flags (`jcmd`/cmdline) for a `JAVA_TOOL_OPTIONS` override. |

## Task A — IP flag sandbox A/B (evidence only, NO repo config change)

Authoritative file (repo + live + mirror all the same path): `config/immersive_portals.json`
(deployed to live `/data/config/immersive_portals.json`). Current repo values:

- `"serverSideNormalChunkLoading": true` (line 43)
- `"enableImmPtlChunkLoading": true` (line 47)
- `dimStackPreset`: **absent by design** (correct form — explicit `null` breaks Gson
  config load and silently falls back to defaults; see `TUNE-REVIEW-ipcfg.md` in
  aeroscapes-server). Absent ⇒ field stays Java `null` ⇒ default dim-stack path.
  Mirror `/tmp/opencode/aero-boot/config/immersive_portals.json` is byte-identical
  to repo except trailing newline.

Sandbox procedure (mirror only, run precedent `boot-sable207` / `run.sh nogui`):

1. Backed up mirror config + `user_jvm_args.txt` to `/tmp/opencode/telemetry-backup/*.orig`.
2. Mirror only: `enableImmPtlChunkLoading: true → false` (normal kept `true`).
3. Combined boot with Task-B GC args (one boot validates both): 
   `/tmp/opencode/aero-boot/boot-telemetry-ipflip.sh` → `boot-telemetry-ipflip.log`.

Verdict:

- **Done (7.976s)**, exit 0. Baseline `boot-sable207.log`: Done (8.940s).
- ERRORs: **7 = 7**, identical benign set (Mods Optimizer `sable_interaction_fix` ×2,
  RuntimeDistCleaner ×3, TagLoader `aeroscapes:modifiers/presets/lush`, e4mc).
  0 FATAL, 0 `Failed to load config` for IPConfig — flipped config loads fine.
- IP lines present and healthy: `Loading Immersive Portals config`,
  `iPortal Config Applied`, `Immersive Portals Mod Initializing`,
  `Bedrock Replacement … null` ×4 (same as baseline), `Server performance level: good`.
- `ImmPtlChunkTickets` = **0** in this short boot — expected either way (no players,
  no portal/chunk-ticket traffic). Baseline also 0.

**Limitation (honest):** the sandbox proves only that the flipped config loads and the
server boots to Done headless. It proves **nothing** about packet/portal behavior,
chunk-ticket error rate, or portal round-trips. The live A/B with players traversing
portals both directions remains required (telemetry §7 step 2). Repo config unchanged.

Mirror config restored to `enableImmPtlChunkLoading=true` after the boot (verified).

## Task B — GC log fix (applied, pushed, sandbox-verified)

Source file: `server/user_jvm_args.txt` (repo root of aeroscapes-server; consumed by
`server/run.sh` via `java @user_jvm_args.txt …`, deployed to live `/data/user_jvm_args.txt`).

- Before: `-Xlog:gc*:file=logs/gc.log:time,uptime:filecount=5,filesize=10M` (relative path;
  mirrors CWD-dependent — works in sandbox where CWD = server dir, stale live at
  `/data/logs/gc.log*` 19:11, 17,566 B ×3). Stale live log is **consistent with** the
  flags not being applied (e.g. CWD-relative resolution or an env override), but the
  exact cause is unproven — do not treat it as established until step 0 checks
  effective VM flags.
- After: `-Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M`
  (absolute ⇒ CWD-independent; rotation 3×16M). Rest of line unchanged
  (`-XX:+UseZGC -XX:+ZGenerational … -Xmx6G -Xms6G -XX:SoftMaxHeapSize=5G`).
  Syntax is the standard unified-logging form, valid on JDK 21 (sandbox) and JDK 25 (live).

Sandbox proof (same combined boot; mirror CWD `/tmp/opencode/aero-boot`, `/data/logs`
created empty first):

- New file `/data/logs/gc.log` written during boot: **212,586 bytes, 1,833 lines**.
- Head/tail lines carry boot timestamps:
  `[2026-12-26T23:28:41.648+0000][0.003s] Initializing The Z Garbage Collector` …
  `[2026-12-26T23:30:29.802+0000][108.157s] Metaspace used 288875K …`
- Mirror-relative `logs/gc.log` untouched this boot (mtime 23:15, prior boot) ⇒ writes
  went to the absolute path, as intended. Sample head saved to
  `/tmp/opencode/telemetry-backup/gc-head.txt`.
- Mirror `user_jvm_args.txt` restored to original after boot; repo file is the fixed source.

Commit: aeroscapes-server `4fb8318` "[tune] Fix GC log flags: absolute rotating gc.log
(stale since deploy)" — **pushed** to `origin/main` (1 file; on top of parallel
OPS-RUNBOOK `f8b8a5d`, fetched/ff first).

Caveat for live step 0: if `/data/logs/gc.log` is *still* stale after deploying this
file, suspect an env-level override (`JAVA_TOOL_OPTIONS`/`JVM_ARGS` in stack 125)
shadowing the file — check effective VM flags before blaming the file flags.

## Task C — Container / env inventory (report only)

Repo root has **no compose/stack/docker files** (checked: `ls` root, `find -iname
"*compose*" -o "*stack*" -o "docker*"` ⇒ none; `grep -ri VIEW_DISTANCE|mem_limit|memory:`
over compose/stack-like files ⇒ no hits in repo config). Therefore:

- **Container memory limit (8.6 GB) and `VIEW_DISTANCE=12` are live-only**, defined in
  Portainer stack 125 compose on host `itso` (telemetry §2/§9: `VIEW_DISTANCE=12`,
  `SPAWN_PROTECTION=0` rewrite `server.properties` from container env every boot via
  itzg entrypoint). Repo `server/server.properties.example` carries sanitized
  non-authoritative values (`view-distance=10`, `spawn-protection=16`) — editing it
  does nothing live.
- Repo is source-of-truth for pack content (mods/config/global_packs/`server/` incl.
  `user_jvm_args.txt`), **not** for container limit/env. Steps 1 (limit→12G) and 6
  (view 12→10) are live Portainer stack 125 edits; record the applied values back into
  the runbook after the fact. Runbook-only until someone mirrors the stack compose into the repo.

## Live steps 0–2 — runbook-ready commands (maintenance window, players off/warned)

Order per telemetry §7 (DeepSeek-refined): backup+snapshot+GC → limit → IP flag A/B.
One variable per restart where practical. Verify the live paths exist before overwriting.

### Step 0 — preconditions, backup, snapshot, baseline, GC logging deploy

Authoritative procedure: **OPS-RUNBOOK §3a Step 0** (aeroscapes-server repo).
This section mirrors its commands; if they diverge, the runbook wins.

**Safety preamble (from §3a):** warn players, confirm `rcon-cli list` shows 0
online, and run `rcon-cli save-all flush` before snapshot/backup. Earlier a
root helper wrote root-owned files under `/data` → `AccessDeniedException` on
`fml.toml`/`user_jvm_args.txt` crash-loop; any helper writing to `/data` must run
as uid 1000, then `chown 1000:1000` and verify `find /data -maxdepth 2 -user root`.

**Snapshot scope note (from §3a):** `/data/scripts/btrfs_snapshot.sh` snapshots
**only the main world `aeroscapes_world`** (detects `level-name=` in
`/data/server.properties`, defaults to `aeroscapes_world`; skips when 0 players
online unless second arg `--force`). It does **not** cover `aeroscapes_skyworld`
or other loaded `/data/<world>` dirs — the `cp -a` loop below must cover every
world save.

```sh
# 0a. Full backup + snapshot per OPS-RUNBOOK §3a Step 0 (all worlds, mods, packs)
DATE=$(date +%Y-%m-%d_%H%M%S)
BACKUP=/data/backups/pre-maint-${DATE}
mkdir -p "$BACKUP"
cp -a /data/mods "$BACKUP/mods"
cp -a /data/config "$BACKUP/config"
cp -a /data/defaultconfigs "$BACKUP/defaultconfigs"
cp -a /data/global_packs "$BACKUP/global_packs"
cp -a /data/automodpack/host-modpack/main "$BACKUP/host-pack-main"
cp -a /data/aeroscapes_world/datapacks "$BACKUP/world_datapacks"
# ALL world saves (snapshot covers aeroscapes_world ONLY; includes aeroscapes_skyworld + any other /data/<world>):
ls -d /data/aeroscapes_*                     # discovery: worlds present (incl. skyworld)
mkdir -p "$BACKUP/worlds"
for W in /data/aeroscapes_* /data/world; do
  [ -d "$W" ] && cp -a "$W" "$BACKUP/worlds/$(basename "$W")"
done
cp -a /data/server.properties "$BACKUP/server.properties"
cp -a /data/user_jvm_args.txt "$BACKUP/user_jvm_args.txt"
cp -a /data/logs "$BACKUP/logs"
/data/scripts/btrfs_snapshot.sh pre-maint-${DATE} --force
ls -la "$BACKUP" "$BACKUP/worlds"          # verify non-empty worlds incl. skyworld

# 0b. Baseline metrics to compare steps 1–2 against (run BEFORE restart, players on is fine)
LOG=/data/logs/latest.log
grep -c ImmPtlChunkTickets "$LOG"          # baseline 4,822 (~23–28/min)
grep -c "Can't keep up" "$LOG"             # baseline 68
grep -oE "Can't keep up!.*" "$LOG" | tail -n 5   # note worst stall
free -g                                    # host free RAM (32 GB shared)
cat /sys/fs/cgroup/memory.max              # current container limit (~8.6G)
date -u

# 0c. Deploy fixed GC args (repo commit 4fb8318). Verify the live file path first:
#     source file = repo server/user_jvm_args.txt (aeroscapes-server repo, consumed by server/run.sh)
ls -la /data/user_jvm_args.txt && cat /data/user_jvm_args.txt
cp /path/to/aeroscapes-server/server/user_jvm_args.txt /data/user_jvm_args.txt  # substitute confirmed repo checkout path
#    fallback if live args come from stack env JAVA_TOOL_OPTIONS/JVM_ARGS instead:
#    put the same -Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M there.

# 0d. Host RAM headroom for step 1 (32 GB shared host — need >=~4 GB truly free)
free -h; docker stats --no-stream aeroscapes-server
```

After the step-0 restart (combine with step 1 or 2 restart to save downtime),
per §3a verify fresh writes **and** rotation files across restarts (`filecount=3`):

```sh
ls -l /data/logs/gc.log*        # gc.log + rotated files exist; mtime must be NOW, size growing
tail -n 5 /data/logs/gc.log*
head -n 3 /data/logs/gc.log      # timestamps during THIS boot
# If still stale: inspect effective flags (needs jcmd in container):
docker exec aeroscapes-server sh -c 'cat /proc/1/cmdline | tr "\0" " "; echo'
docker exec aeroscapes-server jcmd 1 VM.flags 2>/dev/null | tr ' ' '\n' | grep -i log
```

### Step 1 — container limit 8.6G → 12G (live Portainer stack 125 edit)

```sh
# 0d above must show >=~4 GB host RAM free. Then in Portainer (endpoint 9, stack 125):
#   Stacks -> aeroscapes-server -> Edit -> deploy.resources.limits.memory: 8.6G -> 12G
#   (heap stays -Xmx6G; do NOT raise heap in this step). Redeploy/restart.
docker inspect -f '{{.HostConfig.Memory}}' aeroscapes-server   # expect 12884901888 (12 GiB)
docker stats --no-stream aeroscapes-server                     # usage vs 12G limit, 1–2 h
grep -c ImmPtlChunkTickets /data/logs/latest.log               # expect unchanged ~25/min
```

Rollback: stack memory limit back to 8.6G, redeploy.

### Step 2 — IP flag A/B (`enableImmPtlChunkLoading=false`, normal stays true)

```sh
# 2a. Flip on LIVE config only (repo config stays true until this passes):
python3 - <<'EOF'
import json
p='/data/config/immersive_portals.json'
d=json.load(open(p)); assert d['serverSideNormalChunkLoading'] is True
d['enableImmPtlChunkLoading']=False
json.dump(d, open(p,'w'), indent=2); print(d['enableImmPtlChunkLoading'], d['serverSideNormalChunkLoading'])
EOF
grep -n "enableImmPtlChunkLoading\|serverSideNormalChunkLoading\|dimStackPreset" /data/config/immersive_portals.json
# expect: serverSideNormalChunkLoading true / enableImmPtlChunkLoading false / dimStackPreset absent

# 2b. Restart stack 125 (maintenance window), then verify boot + GC log (step 0d checks)
# 2c. Test 30–60 min WITH PLAYERS (portal matrix per OPS-RUNBOOK §3a Step 2):
#     - portal round-trips OW<->Nether and OW<->Aether, BOTH directions, multiple/linked portals
#     - cross-portal view (`enableCrossPortalView` behavior): stand on both sides, look/walk through, ship/gate crossing if available
#     - 5–10 min fresh-terrain exploration; watch for stuck "loading chunks" on portal entry
#     - optional 900 s Spark during exploration (`rcon-cli "spark profiler --timeout 900"`, note RCON stdout may be empty; verify via log markers)
# 2d. Measure (compare to 0b baseline ~25/min):
grep -c ImmPtlChunkTickets /data/logs/latest.log; grep "Can't keep up" /data/logs/latest.log | tail -5
docker stats --no-stream aeroscapes-server; ls -la /data/logs/gc.log*
```

Success: errors/min ≪ baseline (≈0 target) **and** portals work both ways.
Rollback (even if errors drop but portals broken): restore both flags to `true`
(re-run 2a with `True`), restart. If errors unchanged with portals OK, restore flags
and proceed to step 3 (C2ME jar A/B) per telemetry §7 — do not stack more variables.

## Commits

- aeroscapes-server: `4fb8318` "[tune] Fix GC log flags: absolute rotating gc.log (stale since deploy)" — **pushed** (`server/user_jvm_args.txt` only).
- vanilla-stargate: this doc, "[tune][muse-ember] Telemetry triage: IP ticket A/B sandbox evidence + GC log fix + container/env inventory" — local commit, **no push**.
