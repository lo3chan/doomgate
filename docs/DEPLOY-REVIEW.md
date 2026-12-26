# Review: live deploy checklist `e0f6fe4` (DEPLOY-CHECKLIST.md)

Cross-check by Muse (Ember) of Flash's `docs/DEPLOY-CHECKLIST.md` at
vanilla-stargate `e0f6fe4` against `aeroscapes-server` at
`3045a71c2c2a95b8d582e89e808384178ea785eb` (README layout + restore sketch,
`OPS-RUNBOOK.md`, `NESTED-WHITELIST-REVIEW2.md`, `server.properties.example`,
repo trees), RELEASE §5.2, the btrfs scripts, and
`/tmp/opencode/aero-boot/boot-sable207.log`. The checklist file is unchanged
between `e0f6fe4` and review-time HEAD (parallel commits touched other files).

## Verdict

**APPROVE WITH FIXES. Forward deploy (§0–§4): PASS — following it as written
will not break the server. Rollback (§5): fix the one path typo and rewrite
the placed-Doomgate guidance before relying on it.**

## 1. Path map (§0) vs README layout

Every forward repo→live path in §0 was verified against `README.md:19-31`
(layout), `:37-44` (restore sketch), `TUNE-FINAL-REPORT.md:111-116`, and
`OPS-RUNBOOK.md:209-224`:

- `mods/→/data/mods/`, `config/→/data/config/`,
  `defaultconfigs/→/data/defaultconfigs/`, `global_packs/→/data/global_packs/`,
  `world_datapacks/zzz_fix_*.zip→/data/aeroscapes_world/datapacks/`,
  `client/→/data/automodpack/host-modpack/main`,
  `automodpack/*.json→/data/automodpack/`,
  `server/user_jvm_args.txt→/data/user_jvm_args.txt`,
  `server/server.properties.example→/data/server.properties` (merge only),
  `scripts/→/data/scripts/`, `mods_disabled/` not synced — all correct, none
  invented.
- `client/mods→host-modpack/main/mods` (the `(?)`): correct. It follows from
  the `client/` root mapping (`README.md:26`) plus the general sync rule
  (`OPS-RUNBOOK.md:222-223`); §3's `$HOST/mods` usage is right.
- `world_datapacks/` vs `world-datapacks/` distinction (checklist §0 note):
  **correct** — underscore dir = the 4 tune zips to copy in; hyphen dir =
  snapshot of live-world datapack folders already in the live world.

Gaps/errata (omissions, not breakage):

- `resourcepacks/` (`README.md:22`, restore `:37` → `/data/resourcepacks/`)
  is absent from §0 and never synced in §2. Same for the `scripts/` sync
  itself (row exists; no §2 step — live path `/data/scripts/*.sh` is real per
  `scripts/entrypoint_wrapper.sh:8-10`, `btrfs_snapshot_daemon.sh:30`, and the
  live daemon is already running).
- §0's `world-datapacks/aeroscapes_world/` listing omits `altar_custom_repairs`
  (present on disk) and the legacy `world-datapacks/world/` row (`README.md:29`).
- `/data/modlist` (checklist §5, line 463) is a garbled/invented path — meant
  `/data/mods`.

## 2. Sync details (§2): counts, deletions, zips, properties

Counts recomputed at `3045a71` — **no drift**:

| Tree | Checklist | Actual |
|---|---|---|
| `mods/*.jar` | 159 | 159 |
| `config/` files | 301 | 301 |
| `global_packs/` files | 191 | 191 |
| `client/mods/*.jar` | 26 | 26 |
| `world_datapacks/*.zip` | 4 | 4 (below) |

- Deletion filenames exact vs `git log --diff-filter=D`: `7daf687` deleted
  `waystones-neoforge-1.21.1-21.1.48.jar` +
  `waystone_towers-1.21.1-NEOFORGE-1.0.9.jar`; `b40217e` deleted
  `dnt-stronghold-overhaul-lite-edition-v1.jar` (now parked in
  `mods_disabled/` under the same name — checklist's "delete from live
  `/data/mods`, don't sync `mods_disabled/`" is correct); `3e52904` deleted
  `sable-neoforge-1.21.1-2.0.6.jar`.
- `world_datapacks/` exact: `zzz_fix_biome_saplings.zip`,
  `zzz_fix_gyro_joystick.zip`, `zzz_fix_tags.zip`, `zzz_fix_wares.zip`. ✓
- `server.properties`: there is **no tracked `server.properties`** in the repo
  at `3045a71` (`git ls-files '*server.properties*'` → only
  `server/server.properties.example`). Diffing the example against the boot
  baseline (`server.properties.pre-updated`) differs only in the 6 tuned keys
  (plus the sandbox-only `online-mode=false→true` and the timestamp); diffing
  pre-updated → updated boot `server.properties` shows **exactly** the 6 keys
  in checklist §2.5 (`max-tick-time`, `rate-limit`, `spawn-protection`,
  `entity-broadcast-range-percentage`, `view-distance`,
  `region-file-compression`) with `sync-chunk-writes=true` unchanged. **Key
  list complete.** `rcon.password` preservation warning is present and emphatic
  (§2.5: never `cp` the example, key-by-key merge, verify non-`CHANGE_ME`
  afterwards). Nit: the §2.5 verify grep includes a stray harmless `rcon.enable`
  alternative.
- Spot checks §2.2 also pass on disk: DH 64/256/256, IP `portalRenderLimit=100`,
  `indirectLoadingRadiusCap=4`, no `dimStackPreset`,
  `checkModInfoFromInternet=false`, no `waystones-common.toml`.

## 3. Client host-pack (§3)

- EntityCulling copy target exact: `client/config/entityculling.json` →
  `/data/automodpack/host-modpack/main/config/entityculling.json`
  (`NESTED-WHITELIST-REVIEW2.md:73-75`, `OPS-RUNBOOK.md:220-221`). Repo file
  verified 2028 B, sha256 `4d901992…` as checklist states.
- Stale-jar filenames exact: `sodium-neoforge-0.8.13+mc1.21.1.jar` and
  `sable-neoforge-1.21.1-2.0.6.jar` (both deleted in `3e52904`).
- Order **copy-before-restart is correct** (`NESTED-WHITELIST-REVIEW2.md:14-17,68-80`;
  `OPS-RUNBOOK.md:211-215`): `generateModpackOnStart` regenerates from live
  disk only.
- Caveats: (a) the `rsync -a client/ "$HOST/"` no-`--delete` rationale
  ("so manifest file survives") is wrong — the manifest is regenerated on
  restart anyway; without `--delete` any *other* stale host-pack copy survives
  (for this deploy the only historical case, the Lithium-Aegis client copy,
  was already removed live in `4be8278`, so the named explicit `rm`s cover
  this deploy). (b) `rsync` breaks the shared-mod hardlinks described in
  `README.md:61-66` (contents identical at HEAD, so no immediate divergence;
  future server-jar updates would need the hardlink step). (c) `client/mods/`
  contains no Sable jar at HEAD — the checklist's hedged expectation
  ("via `/mods/*.jar`", §3) is the correct route.

## 4. Verification greps (§4) vs `boot-sable207.log`

Every server-side pattern verified literally in the boot log — **no pattern
fixes needed**:

- `Done (8.940s)! For help, type "help"` — exact, 1 hit.
- `Doomgate config loaded (doomgate-server.toml); connectionDurationSeconds=300s,
  allowInterdimensional=true, ipBridgeEnabled=true, fallbackTeleportEnabled=true,
  debugLogging=false` — exact, 1 hit.
- `iPortal Config Applied` — 1 hit; `Failed to load config` / `IPConfig` — 0.
- `Found mod file "sable-neoforge-1.21.1-2.0.7.jar"`, `Sable 2.0.7 (sable)`,
  `Veil 4.6.0 (veil)` — all present.
- `FATAL`, `Mixin apply for mod .* failed`, `Could not assign Space Location`,
  `Could not assign Address Region`, recipe-parse errors, `iris_block` — all 0.
- **Recipe line (builder's flagged unverified item): actual wording is
  `Loaded 16941 recipes` (`[minecraft/RecipeManager]`)** — the checklist grep
  `Loaded [0-9]+ recipes` is correct; only the "Sources / verification limits"
  caveat claiming the wording is inferred/unverified is stale and should be
  deleted.
- Residual ERROR count in this log is exactly 7 with the breakdown §4.2 #8
  states (2 `sable_interaction_fix` manifest, 3 RuntimeDistCleaner, 1 lush tag,
  1 e4mc-sandbox-only). Client-side §4.4/§6 greps are not in this server log;
  their wording is consistent with `OPS-RUNBOOK.md:279-306`.

## 5. Rollback (§5) + btrfs (§1)

- `scripts/btrfs_snapshot.sh` exists in the repo. Usage correct: `LABEL`=$1,
  `--force`=$2 (lines 4-5, 15-22 — skipped at 0 players unless `--force`),
  snapshots only `/data/${LEVEL_NAME}` (default `aeroscapes_world`, lines
  10-13, 44) to `/data/backups/snapshots/world_<datetime>_<label>` (lines
  28, 33). Checklist §1's `pre-tune --force` is right. Worth knowing: it
  assumes a running server (rcon `say`/`save-off`, lines 36-47) and prunes to
  the last 48 snapshots (line 53) — the checklist's pre-stop ordering is fine.
  `scripts/btrfs_restore.sh` likewise exists and restores only the world dir
  (its own safety snapshot + rcon stop, lines 28-44), as §5's comment states.
- The core WARN is accurate vs `RELEASE.md` §5.2: removing the jar with placed
  `gate_block`/`chevron_block`/`dhd_block` turns them unknown/air losing
  geometry/bindings, and open IP connections leave orphaned `doomgate:` portals
  nothing sweeps.
- **Defects to fix:**
  1. **Path typo (line 441):** restore dest `/data/automodpack/host-pack-main`
     ≠ backup source `/data/automodpack/host-modpack/main` (line 93). As
     written, rollback creates a stray dir and silently does **not** restore
     the host pack.
  2. The placed-gate guidance is muddled/inverted. The §5 code block restores
     mods/config/datapacks/host-pack/properties but **not the world** (btrfs
     restore is only an optional comment), and bullet 1's "restore pre-tune
     modlist+configs and no gates exist" is false for a kept current world.
     The safe options are distinct: (a) keep current world → remove gates with
     Doomgate still installed, then remove jar (RELEASE §5.2); or (b) restore
     the pre-tune world snapshot, accepting progress loss — no gate removal
     needed in the restored world. Bullet 2's "never restore a pre-placement
     backup without first removing gates" conflates the two. (For *this*
     first deploy the §1 backup predates any possible Doomgate blocks since
     the jar is new, so an immediate rollback is safe either way.)
  3. Rollback jars cited at `/tmp/opencode/aero-boot/old-jars/` (line 474) are
     a workstation/sandbox path, not reachable on host `itso`; the §1
     `$BACKUP/mods` copy is the reliable source, and repo `client/` contains
     no Sable jar to "re-copy" for the server side.

## 6. Recorded head sha

`git fetch origin` at review time: `origin/main` == local HEAD ==
`3045a71c2c2a95b8d582e89e808384178ea785eb` — **no drift**, no descendant
commits. The sha recorded in the checklist header is still current.

## Worst issue

The §5 rollback path: the `host-pack-main` destination typo makes the
host-pack restore a silent no-op, and the inverted placed-Doomgate wording on
top of a mods-only restore (world not restored) would, if invoked after
players built gates while keeping the current world, remove the jar under
placed gates and destroy them. The forward deploy itself (§0–§4) breaks
nothing: paths, counts, deletions, the rcon-safe properties merge, and the
copy-before-restart order are all verified correct.
