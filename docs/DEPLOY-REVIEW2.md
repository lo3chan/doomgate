# Review 2: DEPLOY-FIX `661bb20` (DEPLOY-CHECKLIST.md)

Cross-check by Hy (Hy4.1 Flash) of commit `661bb20`
(`[docs][deepseek-flash] Fix DEPLOY-CHECKLIST rollback section per review`)
against the prescriptions in `docs/DEPLOY-REVIEW.md` (`58e5369`), current
`docs/DEPLOY-CHECKLIST.md` §0/§1/§2/§4/§5/§7, the `aeroscapes-server` repo
trees at `/workspace/smoke/stargate-lab/aeroscapes-server` (`README.md:19-31`,
`:37-39`; `scripts/*`), and `RELEASE.md` §5.2.

## Verdict

**APPROVE. All 6 prescriptions implemented correctly; no botched fix.** The
remaining rollback risk is that the Btrfs snapshot/restore covers only the
primary level (`aeroscapes_world`), not `aeroscapes_skyworld`, so path 1 can
still destroy Doomgate blocks placed in other loaded worlds.

## Prescription-by-prescription verification

| # | Prescription | Result | Evidence |
|---|---|---|---|
| 1 | §5 restore dest fixed to `/data/automodpack/host-modpack/main`, source==dest consistent | **PASS** | `DEPLOY-CHECKLIST.md:494` removes `/data/automodpack/host-modpack/main`; `:502` `cp -a "$BACKUP/host-pack-main" /data/automodpack/host-modpack/main`. §1 line 98 backs up `/data/automodpack/host-modpack/main` → `"$BACKUP/host-pack-main"`; §5 line 518 cites the same `$BACKUP/host-pack-main`. No `host-pack-main` stray live path remains. |
| 2 | `/data/modlist` garble removed + sentence coherent | **PASS** | `grep -n modlist docs/DEPLOY-CHECKLIST.md` → 0 hits. The old bullet ("restore the pre-tune `/data/modlist` + configs and no gates exist") was deleted wholesale in `661bb20`; §5 now states the two coherent paths (full restore of mods+config+world, or keep world + keep Doomgate jar). |
| 3 | §2 additions (`resourcepacks/`, `scripts/`, `altar_custom_repairs` + legacy `world/` note) cite real repo paths | **PASS** | `resourcepacks/VillagerNews_CEM.zip` exists (95,839 B); `scripts/*.sh` = exactly **5** (`btrfs_list_snapshots.sh`, `btrfs_restore.sh`, `btrfs_snapshot.sh`, `btrfs_snapshot_daemon.sh`, `entrypoint_wrapper.sh`), matching §2.7 `ls -l /data/scripts/*.sh # 5 scripts`. `scripts/entrypoint_wrapper.sh:8-10` references `/data/scripts/btrfs_snapshot_daemon.sh`; `scripts/btrfs_snapshot_daemon.sh:30` calls `/data/scripts/btrfs_snapshot.sh` — both citations exact. `world-datapacks/aeroscapes_world/altar_custom_repairs/` exists (alongside `ancient_aether_loot_fix`, `ancient_aether_recipes_fix`, `bat_membranes`); `world-datapacks/world/` exists, and §0's legacy `world/` row matches `README.md:29`. §0/§2.7/§5/§7 all consistent with `README.md:22-23,37`. |
| 4 | Rollback rewrite: together-restore default OR keep-world+keep-jar; manual gate removal only for uninstall; `$BACKUP` provenance; no stale `/tmp` source | **PASS** | §5:462-478 sets "Full rollback (default) — restore mods + config + world TOGETHER" and "Keep the current world — keep the Doomgate jar installed" as the only two paths; manual gate removal (with Doomgate installed, then jar removal) is scoped to "Only if Doomgate must be removed from the kept world" (§5:511-512). §5:514-521 uses `$BACKUP/mods` and `$BACKUP/host-pack-main`. `grep -n '/tmp' §5` has a single hit at :515 explicitly negating `/tmp/opencode/aero-boot/old-jars/` ("not on host `itso`") — informational, not an operational source. §7 sign-off bullet updated to match. |
| 5 | Recipe caveat deleted + `Loaded 16941 recipes` cited | **PASS** | Stale "Not verified from repo docs (flagged): exact NeoForge log wording for 'Loaded N recipes' (inferred ...)" removed; replaced at `:582` with "Recipe-boot line verified from the archive boot log: `Loaded 16941 recipes` (`[minecraft/RecipeManager]`), matching the §4.2 grep." §4.2 `:382` updated to `# expect "Loaded 16941 recipes" ([minecraft/RecipeManager])`. |
| 6 | Scope: `661bb20` = `DEPLOY-CHECKLIST.md` only | **PASS** | `git show 661bb20 --stat` → `docs/DEPLOY-CHECKLIST.md | 142 ++++---`, 1 file changed, 93 insertions, 49 deletions; no other paths touched. |

## Botched fixes / new defects

None found. Checked for regressions introduced by the diff:

- §5 step 2 calls `/data/scripts/btrfs_restore.sh <snapshot_id>` which matches
  `btrfs_restore.sh:3-13` (`SNAP_ID="$1"`, path `/data/backups/snapshots/${SNAP_ID}`);
  step 3 deletes/restores `/data/scripts` only afterwards, so the invoked script
  is not deleted mid-call.
- §1 backup names (`$BACKUP/mods`, `/config`, `/defaultconfigs`, `/global_packs`,
  `/resourcepacks`, `/scripts`, `/world_datapacks`, `/host-pack-main`,
  `/server.properties`) all match §5's `cp -a` restore sources 1:1.
- §5's `cp -a "$BACKUP/world_datapacks" /data/aeroscapes_world/datapacks`
  correctly restores the datapacks directory that step 3's `rm -rf` removed,
  after the world restore.
- Pre-existing (not from `661bb20`) minor caveats carried forward from
  `DEPLOY-REVIEW.md`: §3's `rsync -a client/ "$HOST/"` no-`--delete` rationale
  ("so manifest file survives") is inaccurate, and `rsync` breaks shared-mod
  hardlinks; `scripts/btrfs_restore.sh:13` has unescaped quotes in an error-path
  `echo` (not hit when the snapshot directory exists).

## Worst remaining rollback risk

**Path 1 (full rollback) only restores `aeroscapes_world`, because
`scripts/btrfs_snapshot.sh:10-13,44` and `btrfs_restore.sh:14-17,39-42` operate
on `/data/${LEVEL_NAME}` alone.** §5:466-468 claims "Restoring the world
snapshot removes everything placed since it, including Doomgate blocks", but
if players built gates during play in `aeroscapes_skyworld` (explicitly
considered in path 2 at §5:476) or another loaded world, the full rollback
removes the Doomgate jar while those gates remain in the un-restored world —
the exact destructive failure mode the rewrite is meant to prevent. Mitigation:
restore all loaded worlds (or include them in the pre-tune backup/restore), or
use path 2/manual gate removal across every loaded world before removing the
jar. Secondary operational gap: path 1's step 1 uses `rcon-cli stop` (Java
stop) rather than stopping the container, so the 30-min
`btrfs_snapshot_daemon.sh` loop stays live during the restore and could take a
snapshot mid-swap.
