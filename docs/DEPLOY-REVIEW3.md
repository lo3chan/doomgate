# Review 3: DEPLOY-FIX2 `2c524fa` (DEPLOY-CHECKLIST.md)

Cross-check by Hy (Hy4.1 Flash) of commit `2c524fa`
(`[docs][deepseek-flash] DEPLOY-CHECKLIST: btrfs snapshot covers main world only — skyworld needs file backup`)
against `docs/DEPLOY-REVIEW2.md` ("Worst remaining rollback risk"),
current `docs/DEPLOY-CHECKLIST.md` §1/§5/§7, and the `aeroscapes-server`
repo at `/workspace/smoke/stargate-lab/aeroscapes-server`
(`scripts/btrfs_snapshot.sh`, `scripts/btrfs_restore.sh`, `README.md`,
`server/server.properties.example`, `worlds/`, `world-datapacks/`).

## Verdict

**APPROVE — the skyworld backup gap from `DEPLOY-REVIEW2.md` is closed.**
The builder's script claim is literally accurate, all named world dirs are
real with `aeroscapes_skyworld` the exact live name, §5 states the
snapshot-insufficiency and gives an unambiguous restore/fallback path, and
the diff is confined to §1/§5/§7 of `DEPLOY-CHECKLIST.md` (+39/-10).
Only minor hygiene caveats remain (below); no destructive rollback gap.

## 1. Script evidence — PASS

`scripts/btrfs_snapshot.sh` reads exactly one `LEVEL_NAME` and reflink-copies
only that directory:

- `:9-13`: `# Detect active level name from server.properties` /
  `LEVEL_NAME=$(grep '^level-name=' /data/server.properties 2>/dev/null | cut -d'=' -f2 | tr -d '\r')` /
  `if [ -z "$LEVEL_NAME" ]; then LEVEL_NAME="aeroscapes_world"; fi`.
- `:43-44`: `# Instant Btrfs Copy-on-Write reflink copy of the active level directory` /
  `cp --reflink=always -r "/data/${LEVEL_NAME}" "$TARGET_DIR"`.
- Overall behavior: `:15-23` skips unless `--force` or players online;
  `:33` target `/data/backups/snapshots/${SNAP_ID}`; `:36-47` rcon say /
  `save-off` / `save-all flush` / `sleep 1` / the single `cp` / `save-on`;
  `:52-53` prunes to 48 snapshots; `:55-57` `du -sh` + JSON status.
  No loop over worlds, no `aeroscapes_skyworld` reference anywhere in the file.
- Companion `scripts/btrfs_restore.sh:16-19,28-29,42-44` also uses
  `/data/${LEVEL_NAME}` alone (default `aeroscapes_world`), so the §5
  "restores `/data/aeroscapes_world` only" note is accurate too.

Checklist §1:81-91 quotes all of these correctly (`:10-13`, `:44`,
`cp --reflink=always -r`, `aeroscapes_skyworld` excluded, default
`aeroscapes_world`) and §5:482-484 repeats `:10-13,44`. Builder claim accurate.

## 2. World dir names proof — PASS

- `README.md:12-13`: "**Level:** `aeroscapes_world` (see `world-datapacks/` —
  content only, saves are not in this repo)"; `server/server.properties.example:27`:
  `level-name=aeroscapes_world` (matches the script default).
- `README.md:28-29`: `world-datapacks/aeroscapes_world/` = "Datapacks from the
  live world save"; `world-datapacks/world/` = "Datapacks from the legacy
  `world/` save"; `README.md:82`: "Live world saves (`aeroscapes_world`
  ~3.8 GiB, `world/`)".
- Exact skyworld name `aeroscapes_skyworld`: `README.md:30` —
  `worlds/aeroscapes_skyworld-template/` is "`aeroscapes_skyworld` save as a
  reusable template (playerdata/stats/advancements/session.lock removed)";
  repo tree `worlds/aeroscapes_skyworld-template/{level.dat,region,sublevels,datapacks,...}`
  is an actual world save; `TUNE-AUDIT-compat.md:259` also names
  `aeroscapes_skyworld` alongside Overworld/Dimension policy.

So §1:104-110's `for W in /data/aeroscapes_* /data/world; do [ -d "$W" ] &&
cp -a "$W" "$BACKUP/worlds/$(basename "$W")"; done` covers the real live
`aeroscapes_world`, `aeroscapes_skyworld`, and legacy `world/` saves, with
`$BACKUP/worlds/<world>` names matching §5 step 2b.

## 3. §5 Path 1 caution, restore step 2b, fallback — PASS

- §5:479-489 scopes snapshot success to `aeroscapes_world` only
  ("no manual gate removal is needed **for that world**") and explicitly warns
  snapshot restore alone is **insufficient** for `aeroscapes_skyworld` (or any
  other loaded world), requiring `$BACKUP/worlds/<world>` restore in the same
  rollback, with path 2 (keep jar, do not remove Doomgate) if the skyworld
  file backup is unavailable.
- §5:511-518 adds step 2b (`for W in "$BACKUP"/worlds/*`, skip
  `aeroscapes_world`, `rm -rf "/data/$name" && cp -a "$W" "/data/$name"`)
  before step 3's mods restore, so the jar is dropped only after all worlds
  are restored. Path 2 and explicit gate-removal fallback remain at §5:490-499,
  §5:537-541.
- `grep -ni snapshot` over §5 (lines 459-550): 13 hits, all either describing
  the main-world-only snapshot, its restore scope, or the 2b caution. **No
  residual "snapshot alone suffices" text.**

## 4. Diff scope — PASS

`git show 2c524fa --stat`: 1 file changed, `docs/DEPLOY-CHECKLIST.md`,
39 insertions(+), 10 deletions(-). Five hunks at `@@ -79,10 +79,16`
(§1 prose), `@@ -95,6 +101,13` (§1 `$BACKUP/worlds/` loop),
`@@ -463,9 +476,17` (§5 path 1 caution), `@@ -482,11 +503,19`
(§5 step 2b + restore-flow comment), `@@ -556,7 +585,7` (§7 sign-off
both-worlds wording). No other sections or files touched.

## Remaining minor gaps (non-blocking)

1. §1:106 discovery `ls -d /data/aeroscapes_*` omits `/data/world` even though
   the next loop backs it up; cosmetic mismatch.
2. §1:108 `/data/aeroscapes_*` and §5:513 `"$BACKUP"/worlds/*` are broad
   globs: if a non-loaded dir matches (e.g. `aeroscapes_skyworld-template`),
   it is copied and then restored into `/data/<name>` by step 2b. §1 also
   duplicates the full ~3.8 GiB `aeroscapes_world` into `$BACKUP/worlds/`.
   Filtering to loaded world names would be cleaner but is not a correctness
   failure for the Doomgate gap.
3. Pre-existing risk carried from `DEPLOY-REVIEW2.md` (not from `2c524fa`):
   `btrfs_restore.sh:32` stops Java via `rcon-cli stop`, leaving the 30-min
   `btrfs_snapshot_daemon.sh` loop live during the restore; it can take a
   mid-swap snapshot of `/data/aeroscapes_world`. Not a skyworld gap.
