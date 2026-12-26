# DEPLOY-CHECKLIST — repo → live (`aeroscapes-server`, host `itso`)

Date: 2026-12-26. Builder: `DEPLOY` (DeepSeek Flash).
Target: `lo3chan/aeroscapes-server`, local clone at
`/workspace/smoke/stargate-lab/aeroscapes-server`, **head sha at write time:
`3045a71c2c2a95b8d582e89e808384178ea785eb`** (`[tune] Docs: paired Sable
2.0.7/Sodium 0.8.15 prose refresh (checker note + runbook §3)`).

Scope: tune stack (mods/config/global_packs/defaultconfigs/datapacks +
client host-pack) + Doomgate 1.0.0 + paired Sable 2.0.7 (hot-patched
`priority=1500`) / Sodium 0.8.15 swap + EntityCulling client whitelist
delivery.

Source baseline (quoted from `aeroscapes-server` docs at the sha above):

- `README.md:3-6`: server on `itso` (Portainer endpoint 9, container
  `aeroscapes-server`, image `itzg/minecraft-server:latest`), snapshot of the
  live `/data` volume.
- `README.md:8-13`: MC 1.21.1, NeoForge `21.1.268` (`TYPE=NEOFORGE`), JDK 25,
  level `aeroscapes_world`.
- `README.md:19-31` counts: `mods/` **159** jars, `config/` **301** files,
  `global_packs/` **191** files, `client/mods/` **26** jars.
- `TUNE-FINAL-REPORT.md:114`: `world_datapacks/zzz_fix_*.zip` (**4** files) →
  `/data/aeroscapes_world/datapacks/`.

## 0. Path map (repo → live `/data`)

| Repo path | Live path | Source / note |
|---|---|---|
| `mods/` | `/data/mods/` | `README.md:19`, `:37`; `TUNE-FINAL-REPORT.md:113` |
| `config/` | `/data/config/` | `README.md:20`, `:37`; `TUNE-FINAL-REPORT.md:113` |
| `defaultconfigs/` | `/data/defaultconfigs/` | `README.md:24`, `:37-38`; `TUNE-FINAL-REPORT.md:113` |
| `global_packs/` | `/data/global_packs/` | `README.md:21`, `:37`; `TUNE-FINAL-REPORT.md:113` |
| `world_datapacks/zzz_fix_*.zip` | `/data/aeroscapes_world/datapacks/` | `TUNE-FINAL-REPORT.md:114` (4 zips) |
| `resourcepacks/` | `/data/resourcepacks/` | `README.md:22`, `:37` (`VillagerNews_CEM.zip`) |
| `client/` | `/data/automodpack/host-modpack/main/` | `README.md:26`: "AutoModpack client pack (`/data/automodpack/host-modpack/main`)" |
| `client/config/entityculling.json` | `/data/automodpack/host-modpack/main/config/entityculling.json` | `OPS-RUNBOOK.md:219-224` |
| `automodpack/automodpack-server.json`, `automodpack-client.json` | `/data/automodpack/` | `README.md:27`, `:38-39`; `TUNE-FINAL-REPORT.md:115` |
| `server/user_jvm_args.txt` | `/data/user_jvm_args.txt` | `TUNE-FINAL-REPORT.md:115`; live file shipped as `server/user_jvm_args.txt` |
| `server/server.properties.example` | `/data/server.properties` | merge keys only (§2.5); `README.md:40-41` says fresh copy needs a fresh `rcon.password` |
| `world-datapacks/aeroscapes_world/` | `/data/aeroscapes_world/datapacks/` (already live snapshot) | `README.md:28`: "Datapacks from the live world save" — do **not** bulk-overwrite; only zzz zips are new tune output |
| `world-datapacks/world/` | **not synced** (legacy `world/` save) | `README.md:29`: "Datapacks from the legacy `world/` save" (`isabels_aeroscapes_extras.zip`, `isabels_aeroscapes_structure_fixes.zip`) |
| `mods_disabled/` | **not synced** | live `mods_disabled/` does not load; just delete the retired DnT jar from live `/data/mods/` (§2.1) |
| `scripts/` | `/data/scripts/` | `README.md:23`, `:37`; live scripts reference `/data/scripts/btrfs_snapshot.sh` / `btrfs_snapshot_daemon.sh` (`scripts/entrypoint_wrapper.sh:8-10`, `scripts/btrfs_snapshot_daemon.sh:30`) |

Note the two similarly named repo dirs:

- `world-datapacks/aeroscapes_world/` = snapshot of the **live world save's**
  datapack folders (`altar_custom_repairs`, `ancient_aether_loot_fix`,
  `ancient_aether_recipes_fix`, `bat_membranes`) — already in the live world,
  not a tune delivery.
- `world_datapacks/` = the **4 tune fix zips** (`zzz_fix_biome_saplings.zip`,
  `zzz_fix_gyro_joystick.zip`, `zzz_fix_tags.zip`, `zzz_fix_wares.zip`) to
  copy into `/data/aeroscapes_world/datapacks/`.

## 1. Pre-step: pull repo and back up live state

On the deploy workstation (repo clone):

```sh
cd /workspace/smoke/stargate-lab/aeroscapes-server
git fetch origin
git checkout main && git pull --ff-only origin main
git log -1 --format='%H %ci %s'        # must match or supersede 3045a71...
git lfs pull                           # repo tracks jars/zips via Git LFS (README.md:98-103)
ls mods/*.jar | wc -l                  # expect 159
find config -type f | wc -l            # expect 301
ls client/mods/*.jar | wc -l           # expect 26
ls world_datapacks/zzz_fix_*.zip       # expect 4
```

On host `itso` (inside the container / `/data` volume):

1. Wait for **0 players online**; announce the restart. Flush saves:

   ```sh
   rcon-cli list
   rcon-cli save-all flush
   ```

2. Back up everything that will change. The house Btrfs snapshot tool
   (`scripts/btrfs_snapshot.sh`) snapshots **only the main world,
   `aeroscapes_world`** — it detects `LEVEL_NAME` from `level-name=` in
   `/data/server.properties`, defaulting to `aeroscapes_world` (`:10-13`),
   and copies `"/data/${LEVEL_NAME}"` alone (`:44`,
   `cp --reflink=always -r`). It does **not** snapshot `aeroscapes_skyworld`
   or any other loaded world. Doomgate gates placed in skyworld would survive
   a snapshot-only rollback while the restored mods drop the jar (see §5).
   Run the snapshot **and** take explicit `cp -a` copies of the mods/config
   trees **and every world save** (`aeroscapes_world`, `aeroscapes_skyworld`,
   plus any other `/data/<world>` dirs present):

   ```sh
   DATE=$(date +%Y-%m-%d)
   BACKUP=/data/backups/pre-tune-${DATE}
   mkdir -p "$BACKUP"
   cp -a /data/mods "$BACKUP/mods"
   cp -a /data/config "$BACKUP/config"
   cp -a /data/defaultconfigs "$BACKUP/defaultconfigs"
   cp -a /data/global_packs "$BACKUP/global_packs"
   cp -a /data/resourcepacks "$BACKUP/resourcepacks"
   cp -a /data/scripts "$BACKUP/scripts"
   cp -a /data/aeroscapes_world/datapacks "$BACKUP/world_datapacks"
   # ALL world saves (snapshot covers aeroscapes_world ONLY; this file copy
   # must include aeroscapes_skyworld and any other loaded /data/<world> dirs):
   ls -d /data/aeroscapes_*                     # discovery: worlds present
   mkdir -p "$BACKUP/worlds"
   for W in /data/aeroscapes_* /data/world; do
     [ -d "$W" ] && cp -a "$W" "$BACKUP/worlds/$(basename "$W")"
   done
   cp -a /data/automodpack/host-modpack/main "$BACKUP/host-pack-main"
   cp -a /data/server.properties "$BACKUP/server.properties"

   # House world snapshot (existing btrfs_snapshot.sh on host; takes CoW copy
   # of /data/aeroscapes_world into /data/backups/snapshots/world_<date>_<label>)
   # Usage per scripts/btrfs_snapshot.sh: LABEL arg, second arg --force to run
   # even with 0 online players (wait: the script skips when 0 players unless
   # --force is given).
   /data/scripts/btrfs_snapshot.sh pre-tune --force
   # Or from the repo copy: ./scripts/btrfs_snapshot.sh pre-tune --force
   ```

   Prep hashes for rollback jars (from `SABLE207-PREP.md` §5.2) are in §5.

## 2. Sync server files (server stopped or before restart)

Do these while the server is stopped (after clean stop, or stop it now with
`rcon-cli stop`, then restart once at §3).

### 2.1 `mods/` (159 jars) and deletions

Sync the full repo `mods/` snapshot to `/data/mods/`, then handle the moved
files explicitly:

```sh
cd /workspace/smoke/stargate-lab/aeroscapes-server
rsync -a --delete mods/ /data/mods/ "$@"     # rsync on host; if copying from a
                                             # workstation, copy repo to host first

# Explicit deletion list (also covered by --delete; verify absence):
rm -fv /data/mods/waystones-neoforge-1.21.1-21.1.48.jar \
       /data/mods/waystone_towers-1.21.1-NEOFORGE-1.0.9.jar \
       /data/mods/dnt-stronghold-overhaul-lite-edition-v1.jar \
       /data/mods/sable-neoforge-1.21.1-2.0.6.jar

# Do NOT sync repo mods_disabled/ to the live server. Live mods_disabled/ is
# inert; the DnT jar simply leaves /data/mods/ (it is parked in repo
# mods_disabled/ for the archive only).

# Verify the delivered set:
ls /data/mods/*.jar | wc -l                  # expect 159
ls /data/mods | grep -iE 'waystone'          # expect 0
ls /data/mods | grep -i 'dnt-stronghold'     # expect 0
ls /data/mods | grep -iE 'sable'             # expect sable-neoforge-1.21.1-2.0.7.jar + sable_interaction_fix-1.0.0.jar (bridge jar keeps its name)
ls /data/mods | grep -iE 'doomgate|forgified-fabric-api'
# expect doomgate-1.21.1-1.0.0.jar and forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar
javap -v -p -cp /data/mods/sable-neoforge-1.21.1-2.0.7.jar \
  dev.ryanhcode.sable.mixin.player_standup.PlayerMixin \
  | grep -A2 'org.spongepowered.asm.mixin.Mixin('
# expect priority=1500 (OPS-RUNBOOK.md:142-148)
```

Key jar provenance:

- Doomgate `doomgate-1.21.1-1.0.0.jar` (single main jar, no `-sources`/`-javadoc`).
- Sable `mods/sable-neoforge-1.21.1-2.0.7.jar` is the **hot-patched**
  `priority=1500` build (sha256 `3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`,
  13,035,749 B; `SABLE207-PREP.md:18`, `OPS-RUNBOOK.md:138-148`).
- `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar` added for
  KitchenProjectiles 1.0.17 (`TUNE-FINAL-REPORT.md:47`).
- Keep `mods/immersive_portal_sable_bridge-0.1.jar` and
  `mods/sable_interaction_fix-1.0.0.jar` (`OPS-RUNBOOK.md:36`, `:86-87`;
  `SABLE207-PREP.md:268-270`).
- No separate Veil jar: Sable 2.0.7 embeds Veil 4.6.0

### 2.2 `config/` (301 files, incl. tuned DH/IP)

```sh
rsync -a --delete config/ /data/config/
# Explicit spot checks after sync:
find /data/config -type f | wc -l               # expect 301
grep -nE 'realTimeUpdateDistanceRadiusInChunks|maxSyncOnLoadRequestDistance|maxGenerationRequestDistance' \
  /data/config/DistantHorizons.toml              # expect 64 / 256 / 256
grep -nE 'portalRenderLimit|indirectLoadingRadiusCap|dimStackPreset|checkModInfoFromInternet' \
  /data/config/immersive_portals.json            # expect 100 / 4 / (no dimStackPreset key) / false
ls /data/config/waystones-common.toml 2>/dev/null || echo 'waystones config removed OK'
```

Notes:

- 301-file tree includes tuned `DistantHorizons.toml` (DH radii 4096→256,
  realTime 256→64; `TUNE-FINAL-REPORT.md:58`) and tuned
  `immersive_portals.json` (`portalRenderLimit` 200→100,
  `indirectLoadingRadiusCap` 8→4, no `dimStackPreset` — required for the
  config to apply; `TUNE-FINAL-REPORT.md:65`, `TUNE-REVIEW-ipcfg.md`),
  plus pruned waystones entries in `reliable_remover.json` /
  `submarine_hull.json` (`TUNE-FINAL-REPORT.md:76`).
- Doomgate config is **not** in `/data/config/`:
  `defaultconfigs/doomgate-server.toml` is only the template for **new**
  worlds (`defaultconfigs/doomgate-server.toml` header: "Copied to
  `<world>/serverconfig/doomgate-server.toml` on world creation. Existing
  worlds keep their previously generated config"). The existing
  `aeroscapes_world` already generated its `doomgate-server.toml` under
  its world `serverconfig/` on first boot with the shipped defaults
  (`connectionDurationSeconds=300`, `allowInterdimensional=true`,
  `ipBridgeEnabled=true`, `fallbackTeleportEnabled=true`,
  `debugLogging=false`) — **no manual seeding needed** (`RELEASE.md:226`).

### 2.3 `defaultconfigs/` and `global_packs/`

```sh
rsync -a --delete defaultconfigs/ /data/defaultconfigs/
rsync -a --delete global_packs/ /data/global_packs/
find /data/defaultconfigs -type f               # expect doomgate-server.toml + biolith/general.json
find /data/global_packs -type f | wc -l         # expect 191
```

`global_packs/` is 191 files (the 3 paleoak overrides were dropped; do not
re-add them — `TUNE-FINAL-REPORT.md:9`, `:11`).

### 2.4 World datapacks (tune fix zips)

```sh
# Repo world_datapacks/*.zip (4 files) -> live world datapacks dir
cp -v /workspace/smoke/stargate-lab/aeroscapes-server/world_datapacks/zzz_fix_*.zip \
  /data/aeroscapes_world/datapacks/
# On-host from repo checkout:
# cp -v world_datapacks/zzz_fix_*.zip /data/aeroscapes_world/datapacks/

ls -1 /data/aeroscapes_world/datapacks/zzz_fix_*.zip   # expect 4:
# zzz_fix_biome_saplings.zip  zzz_fix_gyro_joystick.zip
# zzz_fix_tags.zip            zzz_fix_wares.zip
```

Source: `TUNE-FINAL-REPORT.md:114`; world is `/data/aeroscapes_world`
(`level-name=aeroscapes_world` in `server/server.properties.example`, and
`scripts/btrfs_snapshot.sh` reads `/data/${LEVEL_NAME}` defaulting to
`aeroscapes_world`). Do **not** delete or replace the existing live-world
snapshot packs already in that directory: `altar_custom_repairs`
(`world-datapacks/aeroscapes_world/altar_custom_repairs/`), `ancient_aether_*`,
and `bat_membranes`.

### 2.5 `server.properties` key-by-key merge (do NOT overwrite the file)

`server/server.properties.example` is sanitized: `rcon.password=CHANGE_ME`
and **the real password is not committed** (`README.md:40-41`, `:90-92`).
Never `cp` it over live `/data/server.properties` — that would wipe the
live RCON password (and any live-only keys). Edit only the tuned keys in
place:

| Key | Expected old → new value | Source |
|---|---|---|
| `max-tick-time` | `-1` → `120000` | `TUNE-REVIEW-config-apply.md:19`, `TUNE-FINAL-REPORT.md:60` |
| `rate-limit` | `0` → `1000` | `TUNE-REVIEW-config-apply.md:20`, `TUNE-FINAL-REPORT.md:60` |
| `spawn-protection` | `0` → `16` | `TUNE-REVIEW-config-apply.md:22`, `TUNE-FINAL-REPORT.md:60` |
| `entity-broadcast-range-percentage` | `100` → `75` | `TUNE-REVIEW-config-apply.md:18`, `TUNE-FINAL-REPORT.md:60` |
| `view-distance` | `12` → `10` | `TUNE-REVIEW-config-apply.md:23` |
| `region-file-compression` | `deflate` → `lz4` | `TUNE-REVIEW-config-apply.md:21` |
| `sync-chunk-writes` | keep `true` (review **rejected** `false`) | `TUNE-REVIEW-config-apply.md:24` |

Apply as a key-by-key in-place merge (preserves `rcon.password` and all
other live keys, e.g. seed/motd/port/whitelist state):

```sh
P=/data/server.properties
cp -a "$P" "/data/backups/pre-tune-$(date +%Y-%m-%d)/server.properties.orig"
set_kv() {  # replace existing "key=value" line in place (or append if absent)
  key="$1"; val="$2"
  if grep -q "^${key}=" "$P"; then
    sed -i "s|^${key}=.*|${key}=${val}|" "$P"
  else
    printf '%s=%s\n' "$key" "$val" >> "$P"
  fi
}
set_kv max-tick-time 120000
set_kv rate-limit 1000
set_kv spawn-protection 16
set_kv entity-broadcast-range-percentage 75
set_kv view-distance 10
set_kv region-file-compression lz4
# Do NOT touch: rcon.password, enable-rcon, rcon.port, sync-chunk-writes (=true)

grep -E '^(max-tick-time|rate-limit|spawn-protection|entity-broadcast-range-percentage|view-distance|region-file-compression|sync-chunk-writes|rcon.enable|enable-rcon)=' "$P"
# confirm rcon.password line still has the real (non-CHANGE_ME) value:
grep '^rcon.password=' "$P" | grep -vq 'CHANGE_ME' && echo 'rcon password preserved OK'
```

### 2.6 Other server-side files

```sh
# JVM args (ZGC, -Xmx6G -Xms6G, SoftMaxHeapSize=5G, gc.log directive)
cp -v server/user_jvm_args.txt /data/user_jvm_args.txt
# AutoModpack server/client JSONs (generateModpackOnStart=true etc.)
cp -v automodpack/automodpack-server.json automodpack/automodpack-client.json /data/automodpack/
# -Xlog gc file requires logs/ to exist before JVM start (TUNE-REVIEW-ffapi-ns-jvm.md §3)
mkdir -p /data/logs
```

### 2.7 `resourcepacks/` and `scripts/`

```sh
rsync -a --delete resourcepacks/ /data/resourcepacks/
rsync -a --delete scripts/ /data/scripts/     # preserves executable bits
ls /data/resourcepacks/VillagerNews_CEM.zip
ls -l /data/scripts/*.sh                      # 5 scripts (btrfs_* + entrypoint_wrapper)
```

`README.md:22`, `:37` → `/data/resourcepacks/`; `README.md:23`, `:37` plus
`scripts/entrypoint_wrapper.sh:8-10` and `scripts/btrfs_snapshot_daemon.sh:30`
→ `/data/scripts/*.sh` (the live 30-min daemon is already running).

## 3. Client delivery (AutoModpack host pack) — **before restart**

`generateModpackOnStart=true` regenerates `automodpack-content.json` from
the **live** `/data/automodpack/host-modpack/main` directory on restart; it
never reads the git checkout (`OPS-RUNBOOK.md:211-213`;
`NESTED-WHITELIST-REVIEW2.md` §2). Copy changed client files to live disk
**before** the restart:

```sh
cd /workspace/smoke/stargate-lab/aeroscapes-server
HOST=/data/automodpack/host-modpack/main

# EntityCulling render whitelist (explicit pre-restart copy required):
cp -v client/config/entityculling.json "$HOST/config/entityculling.json"
# Byte check (expect 2028 bytes, sha256 4d901992...):
sha256sum "$HOST/config/entityculling.json"

# Paired client Sodium swap (client-only: NOT in /data/mods):
rm -fv "$HOST/mods/sodium-neoforge-0.8.13+mc1.21.1.jar"
cp -v client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar "$HOST/mods/"
# General rule (all client/ changes; no --delete so manifest file survives):
rsync -a client/ "$HOST/"     # per OPS-RUNBOOK.md:222-223
# Remove any stale host-pack copies of the old Sable jar if present as a
# regular file/hardlink (Sable itself is served from /data/mods via /mods/*.jar):
rm -fv "$HOST/mods/sable-neoforge-1.21.1-2.0.6.jar"
# Do not add Lithium-Aegis (removed from client pack, TUNE-FINAL-REPORT.md §7);
# do not add Sodium/Iris to /data/mods (client-only, SABLE207-PREP.md:276).

ls "$HOST/mods" | grep -iE 'sable|sodium|iris'
# expect sable-neoforge-1.21.1-2.0.7.jar (server-synced copy or via /mods/*.jar),
# sodium-neoforge-0.8.15+mc1.21.1.jar, iris-neoforge-1.8.14-beta.1+mc1.21.1.jar;
# no 2.0.6 or 0.8.13.
```

The manifest `/data/automodpack/host-modpack/main/automodpack-content.json`
is regenerated on the restart in §4; verify its entries afterwards (also in
§4 checks).

## 4. Restart and verify first boot

### 4.1 Clean restart

Stop cleanly if not already stopped, then start the container:

```sh
rcon-cli save-all flush
rcon-cli stop            # or Portainer -> aeroscapes-server -> Stop
# then start (Portainer -> aeroscapes-server -> Start, or on host):
docker start aeroscapes-server
# Never kill -9 (RELEASE.md:227).
```

### 4.2 Server log greps (`/data/logs/latest.log`)

```sh
LOG=/data/logs/latest.log   # on host /data volume

# 1. Boot completion
grep -E 'Done \(' "$LOG"
# expect "Done (<time>s)! For help, type \"help\"" (sandbox baseline Done (8.940s) with 2.0.7)

# 2. Doomgate config loaded (existing world generated config)
grep -F 'Doomgate config loaded' "$LOG"
# expect: Doomgate config loaded (doomgate-server.toml); connectionDurationSeconds=300s,
# allowInterdimensional=true, ipBridgeEnabled=true, fallbackTeleportEnabled=true, debugLogging=false

# 3. IP config applied (no fallback to IPConfig)
grep -E 'iPortal Config Applied|Failed to load config' "$LOG"
# expect exactly one "iPortal Config Applied"; NO "Failed to load config ... IPConfig"

# 4. Sable 2.0.7 + embedded Veil 4.6.0 loaded
grep -E 'Found mod file "sable-neoforge-1\.21\.1-2\.0\.7\.jar"|Sable 2\.0\.7 \(sable\)|Veil 4\.6\.0 \(veil\)' "$LOG"
# expect all: Found mod file ..., Sable 2.0.7 (sable), Veil 4.6.0 (veil)

# 5. No mixin/fatal failures
grep -iE 'FATAL|Mixin apply for mod sable failed|Mixin apply for mod .* failed' "$LOG"
# expect 0 hits (NESTED-SABLE207-REVIEW.md:66-75)

# 6. No Doomgate space-location binding errors
grep -F 'Could not assign Space Location' "$LOG"
# expect 0 hits (also check 'Could not assign Address Region' = 0)

# 7. Recipe count loaded + no recipe parse errors
grep -E 'Loaded [0-9]+ recipes' "$LOG"     # expect "Loaded 16941 recipes" ([minecraft/RecipeManager])
grep -iE 'Parsing error loading recipe|Couldn.t parse recipe|Failed to load recipe' "$LOG"
# expect 0 hits

# 8. Residual ERROR triage (sandbox final baseline = 7: 2 sable_interaction_fix
# manifest-parse, 3 RuntimeDistCleaner client classes, 1 aeroscapes lush tag,
# 1 e4mc (sandbox only, not live); compare signatures, expect 0 NEW):
grep -c '/ERROR]' "$LOG"
grep -E '/ERROR]' "$LOG" | sed -E 's/^.*\[ERROR\] //' | sort | uniq -c
```

### 4.3 Host-pack manifest verification

```sh
HOST=/data/automodpack/host-modpack/main
grep -o 'config/entityculling.json' "$HOST/automodpack-content.json"   # non-empty
grep -o 'sodium-neoforge-0\.8\.15+mc1\.21\.1\.jar' "$HOST/automodpack-content.json"
grep -o 'doomgate-1\.21\.1-1\.0\.0\.jar' "$HOST/automodpack-content.json"
grep -o 'sable-neoforge-1\.21\.1-2\.0\.7\.jar' "$HOST/automodpack-content.json"
# expect no entries for sodium 0.8.13 / sable 2.0.6
```

Without the pre-restart copy of `client/config/entityculling.json`, clients
keep the default `entityWhitelist` even though the commit is on remote main
(`OPS-RUNBOOK.md:234-235`).

### 4.4 First player-join checks (Prism client)

In the Prism instance `logs/latest.log`:

```sh
LOG="$HOME/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances/zz-1.21.1/logs/latest.log"
grep -iE 'Sable 2\.0\.7|Veil 4\.6\.0|Sodium .*0\.8\.15' "$LOG"
# expect Sable 2.0.7, Veil 4.6.0, Sodium 0.8.15+mc1.21.1 loaded

grep -iE 'FATAL|InvalidInjection|Mixin apply for mod .* failed|incompatible|sable.*sodium|sodium.*sable' "$LOG"
# expect 0 hits; no FML incompatibility screen (Sable 2.0.7 + Sodium 0.8.15 is
# above Sable's incompatible (,0.8.14-beta.3+mc1.21.1) bound)

grep -o 'entityculling' "$LOG" | head -1      # EntityCulling loaded
```

In-game visual / functional smoke:

1. **Nested contraption rotation:** on a Sable sub-level, place a ship with
   a bearing/drill contraption (child parts on the ship), rotate the parent
   ship/bearing and confirm the nested child parts rotate and animate with
   the ship (Simulated#1452 / Sable#1707). Also test single vs two
   sub-levels. If nested rotation still fails, isolate Flywheel backend
   (`/flywheel backend flywheel:off|indirect|instanced`) and turn Sodium
   "Animate Only Visible Textures" off (`SABLE207-PREP.md` §5.5; not
   guaranteed fix).
2. **Doomgate dial smoke:** build/use two gates, or one gate plus known
   address. With default `randomize_addresses=false`, Overworld known
   address = `27,25,4,35,10,28,0` (Nether `27,23,4,34,12,28,0`; End
   `13,24,2,19,3,30,0`; `SJ-FINAL-REPORT.md` §7). Standalone gate build:
   14 ring + 9 chevron + 1 base blocks in the 7×7 pattern (`SJ-FINAL-REPORT.md`
   §7); right-click base to assemble, place `classic_dhd`, right-click top,
   click 6 symbols + origin `0`, reopen and press dial. Server-side check:
   `/doomgate stargateNetwork version` (expect version 23),
   `/doomgate stargateNetwork settings get`, `getAllStargates`,
   `address`. Walk through the open wormhole; verify travel + no
   `doomgate:iris_block` warnings in log.

## 5. Rollback

Backups are from §1 (`/data/backups/pre-tune-<date>/` for mods/config/
defaultconfigs/global_packs/resourcepacks/scripts/host-pack/datapacks/
properties, plus the pre-tune Btrfs world snapshot
`/data/backups/snapshots/world_<date>_pre-tune`).

**Doomgate rollback rule (read first).** Removing
`doomgate-1.21.1-1.0.0.jar` while keeping a world that contains placed
Doomgate blocks is destructive (`RELEASE.md:239-247`): those blocks
(`doomgate:gate_block`, `doomgate:chevron_block`, `doomgate:dhd_block`) have
no vanilla equivalent, so they become unknown/air and lose geometry/dialer
bindings; open IP-mode connections also leave orphaned `doomgate:`-tagged
global portals/loaders in `GlobalPortalStorage` that nothing sweeps once the
mod is gone. Therefore pick one of these two paths:

1. **Full rollback (default) — restore mods + config + world TOGETHER.**
   Restore every server tree from `$BACKUP` **and** restore
   `/data/aeroscapes_world` from the §1 pre-tune Btrfs snapshot (or a
   matching pre-deploy world backup), so world, mods, and configs all match
   the pre-deploy state. Restoring the `aeroscapes_world` snapshot removes
   everything placed there since it, including Doomgate blocks, so no manual
   gate removal is needed **for that world**.
   **Skyworld caution:** the §1 Btrfs snapshot covers `aeroscapes_world`
   only (`scripts/btrfs_snapshot.sh:10-13,44`), so snapshot restore alone is
   **insufficient** for `aeroscapes_skyworld` (or any other loaded world):
   gates placed there would remain while the restored `mods/` drops the
   Doomgate jar → destroyed blocks. In the same rollback, also restore
   `aeroscapes_skyworld` (and every other loaded world) from the §1
   `$BACKUP/worlds/<world>` file copy. If the skyworld file backup from §1 is
   unavailable, do **not** remove the Doomgate jar — use path 2 instead.
2. **Keep the current world — keep the Doomgate jar installed.** If you do
   not restore the world snapshot, do **not** remove the Doomgate mod while
   any placed gate blocks exist: either full-restore the world (path 1) or
   forward-fix with Doomgate retained (reverting Sable/Sodium/configs only is
   fine while the Doomgate jar stays). Removing Doomgate from the current
   world is safe only if you first, with Doomgate still installed, close every
   active connection and remove **all** placed Doomgate ring/chevron blocks
   and Doom Dialers in `aeroscapes_world`, `aeroscapes_skyworld`, and every
   loaded world; then stop and remove the jar. Leftover
   `world/data/doomgate.dat` is orphaned and harmless once no blocks remain.

Restore flow (path 1 — full rollback):

```sh
# 1. Stop the server cleanly first (rcon-cli save-all flush; rcon-cli stop).
DATE=$(date +%Y-%m-%d); BACKUP=/data/backups/pre-tune-${DATE}
# 2. Restore the main world from the pre-tune Btrfs snapshot (do this as part
#    of full rollback; scripts/btrfs_restore.sh restores /data/aeroscapes_world
#    only, stops the server itself, and takes a safety snapshot first):
ls /data/backups/snapshots/ | grep _pre-tune     # pick the pre-tune snapshot id
/data/scripts/btrfs_restore.sh <snapshot_id>
# 2b. Restore skyworld + any other worlds from §1 file backup (snapshot does
#     NOT cover them; omit this only if you accept keeping the Doomgate jar):
for W in "$BACKUP"/worlds/*; do
  [ -d "$W" ] || continue
  name=$(basename "$W")
  [ "$name" = "aeroscapes_world" ] && continue
  rm -rf "/data/$name" && cp -a "$W" "/data/$name"
done
# 3. Restore server files (mods/config/defaultconfigs/global_packs/
#    resourcepacks/scripts/datapacks/host-pack/properties):
rm -rf /data/mods /data/config /data/defaultconfigs /data/global_packs \
       /data/resourcepacks /data/scripts /data/aeroscapes_world/datapacks \
       /data/automodpack/host-modpack/main
cp -a "$BACKUP/mods" /data/mods
cp -a "$BACKUP/config" /data/config
cp -a "$BACKUP/defaultconfigs" /data/defaultconfigs
cp -a "$BACKUP/global_packs" /data/global_packs
cp -a "$BACKUP/resourcepacks" /data/resourcepacks
cp -a "$BACKUP/scripts" /data/scripts
cp -a "$BACKUP/world_datapacks" /data/aeroscapes_world/datapacks
cp -a "$BACKUP/host-pack-main" /data/automodpack/host-modpack/main
cp -a "$BACKUP/server.properties" /data/server.properties
# 4. Start container and re-run §4.2 greps (expect pre-tune state:
#    sable 2.0.6 patched + sodium 0.8.13 in host pack).
```

For path 2 (keep current world), do **not** run step 3's mods restore that
drops Doomgate while gates exist: preserve `doomgate-1.21.1-1.0.0.jar` and its
config (revert only the files you mean to change, e.g. the Sable/Sodium
pair), or forward-fix. Only if Doomgate must be removed from the kept world,
perform the gate-removal step above first.

- Sable/Sodium rollback jars (if reverting the paired swap): use `$BACKUP/mods`
  from §1, not the sandbox `/tmp/opencode/aero-boot/old-jars/` path (not on
  host `itso`). Sable 2.0.6 patched sha256 `ba6798ee…`, Sodium 0.8.13 sha256
  `575d187b…` (`OPS-RUNBOOK.md:205-207`; `SABLE207-PREP.md` §5.2). For the
  client host pack, restore the backed-up `$BACKUP/host-pack-main` (contains
  the pre-deploy Sodium 0.8.13 / Sable 2.0.6 copies); repo `client/` has no
  old Sable server jar to re-copy. Restart to regenerate
  `automodpack-content.json`.

## 6. Prism-side (players)

Primary manual step (do **not** rely on AutoModpack to delete stale files:
`nonModpackFilesToDelete: {}`, `OPS-RUNBOOK.md:249-253`): with the game
closed, verify/delete stale jars in the instance `mods/`:

```sh
MODS="$HOME/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances/zz-1.21.1/minecraft/mods"
ls -1 "$MODS" | grep -iE 'sable-neoforge|sodium-neoforge'
# Expect sable-neoforge-1.21.1-2.0.7.jar and
# sodium-neoforge-0.8.15+mc1.21.1.jar present; 2.0.6 / 0.8.13 absent.
# Delete stale copies if present:
ls -1 "$MODS" | grep -i 'sable-neoforge-1.21.1-2.0.6.jar' && rm -v "$MODS/sable-neoforge-1.21.1-2.0.6.jar"
ls -1 "$MODS" | grep -i 'sodium-neoforge-0.8.13+mc1.21.1.jar' && rm -v "$MODS/sodium-neoforge-0.8.13+mc1.21.1.jar"
# Bridge jar presence (AutoModpack-synced from server mods/):
ls -1 "$MODS" | grep -i 'immersive_portal_sable_bridge'
# If absent, reconnect to server once to sync, else check server logs.
```

Then launch once and confirm clean log (`OPS-RUNBOOK.md:279-306`):

```sh
LOG="$HOME/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances/zz-1.21.1/logs/latest.log"
grep -E "Mixin apply for mod sable failed|canPlayerFitWithinBlocksAndEntitiesWhen" "$LOG"   # expect 0 hits
grep -iE 'Sable 2\.0\.7|Sodium .*0\.8\.15' "$LOG"   # expect loaded 2.0.7 / 0.8.15
grep -inE 'incompatible|sable.*sodium|sodium.*sable' "$LOG"   # expect no sable/sodium hit
```

Heap recommendation (hygiene only, not a crash cause; `OPS-RUNBOOK.md:308-317`):
Prism → Edit instance → Settings → Java: **Maximum memory `6144 MiB`**,
**Minimum memory `2048 MiB`** (6G max / 2G min on a 16 GB machine; do not
exceed ~8G). The server runs `-Xmx6G -Xms6G` (`server/user_jvm_args.txt`).

## 7. Sign-off checklist

- [ ] Repo main pulled and `git lfs pull`; head sha recorded
- [ ] 0 players, `save-all flush`, pre-tune backup of mods/config/defaultconfigs/global_packs/resourcepacks/scripts/world datapacks/host-pack/properties + both worlds backed up (Btrfs snapshot = main `aeroscapes_world` only; file backup `$BACKUP/worlds/` = `aeroscapes_world` + `aeroscapes_skyworld` + any other loaded world)
- [ ] `/data/mods` = 159 jars (no waystones×2, no DnT, no Sable 2.0.6; Doomgate 1.0.0; Sable 2.0.7 patched priority=1500; FFAPI present)
- [ ] `/data/config` = 301 files incl. tuned DH/IP; `/data/defaultconfigs` has doomgate template; `/data/global_packs` = 191 files
- [ ] 4 `zzz_fix_*.zip` in `/data/aeroscapes_world/datapacks/`
- [ ] `server.properties` merged key-by-key; real `rcon.password` preserved
- [ ] `user_jvm_args.txt` + automodpack JSONs copied; `/data/logs` exists
- [ ] Host pack got `client/config/entityculling.json` + Sodium 0.8.15, stale 0.8.13/2.0.6 removed
- [ ] Clean restart; §4.2 greps pass; manifest has entityculling/sodium/doomgate/sable entries
- [ ] Player join: Sable 2.0.7 + Veil 4.6.0 + Sodium 0.8.15, no incompat/mixin crash, nested contraption rotation test, Doomgate dial smoke
- [ ] No `doomgate:iris_block` warnings; ≤ baseline ERROR signatures (0 new)
- [ ] Rollback rule understood: full rollback = mods+config+world together; keeping current world ⇒ keep Doomgate jar (never remove mod with placed blocks)

## Sources / verification limits

- Live paths quoted: `/data` volume (`README.md:5-6`), `/data/mods/`,
  `/data/config/`, `/data/defaultconfigs/`, `/data/global_packs/`
  (`README.md:19-24,37-39`; `TUNE-FINAL-REPORT.md:113`),
  `/data/automodpack/host-modpack/main/` (`README.md:26`;
  `OPS-RUNBOOK.md:209-235`), `/data/aeroscapes_world/datapacks/`
  (`TUNE-FINAL-REPORT.md:114`; `level-name=aeroscapes_world` in
  `server/server.properties.example`; `scripts/btrfs_snapshot.sh`),
  `/data/backups/snapshots` (`scripts/btrfs_snapshot.sh`), `/data/logs`
  (`scripts/btrfs_snapshot_daemon.sh`; `TUNE-REVIEW-ffapi-ns-jvm.md` §3).
- Recipe-boot line verified from the archive boot log: `Loaded 16941 recipes`
  (`[minecraft/RecipeManager]`), matching the §4.2 grep.
- Not verified from repo docs (flagged): whether the live `ERROR` residual
  count is 7 vs 6 (sandbox baseline 7 includes an e4mc-only error; measure
  live at deploy per `TUNE-FINAL-REPORT.md:123`). Live btrfs script path `/data/scripts/*.sh`
  is quoted by `scripts/entrypoint_wrapper.sh` and the 30-min daemon script,
  not directly from README.
