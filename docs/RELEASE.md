# Doomgate v1.0.0 — Release Runbook

Exact runbook for the final release wave (builder + orchestrator) to publish **v1.0.0** and update the user's server repo. Written 2026-12-26; **docs only** (wave 10c made no code/build changes and did not touch `aeroscapes-server`).

| Item | Value (verified in tree) |
|---|---|
| Mod id / name | `doomgate` / Doomgate |
| Release version | **1.0.0** (from `0.1.0`; first server release) |
| Minecraft / NeoForge / Java | `1.21.1` / `21.1.248+` / `21` |
| License | **MIT** (`gradle.properties:33`, `neoforge.mods.toml:3`) |
| Source repo | `https://github.com/lo3chan/doomgate.git` (branch `main`, no tags yet) |
| Release artifact | `build/libs/doomgate-1.21.1-1.0.0.jar` (side `BOTH`) |
| Server repo | `https://github.com/lo3chan/aeroscapes-server.git`, local clone `/workspace/smoke/stargate-lab/aeroscapes-server` |
| Server target | host `itso`, Portainer endpoint 9, container `aeroscapes-server` (itzg image, `/data` volume) |

> **Execution split:** a builder/orchestrator can do §1–4 and §6 from this sandbox. §5 and §7 are **manual** for the user (orchestrator cannot reach host `itso`, and there is no live client here).
>
> **Tree note:** ghost preview landed in commit `6ba92c0` ("Client ghost preview for ring placement...") while this runbook was being written; wave 10c only adds this file. Release builder must still start from a clean `git status --porcelain` and reconcile stale docs before publishing (README line 56 and `docs/TESTING.md` Group 7 still say ghost preview is not implemented; `docs/TESTING.md` counts and "No sounds yet" are stale too).

---

## 1. Pre-release gates (all must pass)

Run from `/workspace/smoke/vanilla-stargate` on JDK 21 with network access for Gradle/Modrinth maven.

### 1.1 Build, JUnit, GameTests

```sh
cd /workspace/smoke/vanilla-stargate
./gradlew build
./gradlew test
timeout 900 ./gradlew runGameTestServer --console=plain
grep -E "GAME TESTS COMPLETE IN|All [0-9]+ required tests passed" run/logs/latest.log
```

**Zero-test caveat (`docs/GAMETEST-HARNESS.md`):** Gradle can exit `0` when **zero** GameTests are registered (`IllegalArgumentException: No test functions were given!`). Never trust the exit code alone — the grep above must show `All <N> required tests passed :)` with the expected non-zero N. A failing required test does exit non-zero. (If `run/logs/latest.log` is missing because Gradle exited before boot, the grep fails — also a gate failure.)

Also confirm JUnit actually ran (not skipped/up-to-date-empty):

```sh
ls build/test-results/test/TEST-*.xml | wc -l
grep -ho 'tests="[0-9]*"' build/test-results/test/TEST-*.xml
```

**Current known counts (re-derive at release time — volatile as fix commits/untracked WIP land):**
- **JUnit (final v1.0.0 run):** 10 suites / **90 tests**, 0 failures (XML-verified; includes `GhostPreviewScoringTest` = 11, `SJFrameMathTest` = 12, `IpPairRegistryTest` = 2). `docs/TESTING.md` §1 updated to these counts for the release.
- **GameTests (final v1.0.0 run):** **39 `@GameTest` methods** across 9 classes; `run/logs/latest.log` shows `39 GAME TESTS COMPLETE IN 7.743 s` and `All 39 required tests passed :)`. `docs/TESTING.md` §1 updated to these counts for the release.
- **Textures/sounds drift:** `SoundGameTests` (wave 10b) and vanilla-asset sounds are in the tree, so `docs/TESTING.md` Group 7's "No sounds yet" line is also stale; fix TESTING.md before publishing if release notes link it.

### 1.2 Static grep gates

`rg` (ripgrep) is installed in this sandbox; BusyBox `grep` does **not** support `--include/--exclude-dir`.

```sh
cd /workspace/smoke/vanilla-stargate

# (a) IP/SJ types only inside compat/ -> must print NOTHING
rg -n -i -g '!**/compat/**' 'qouteall|povstalec' src

# (b) No vanillagate leftovers in active source/build/config -> must print NOTHING
#     (historical mentions in docs/BRAINSTORM-hy41.md, docs/REVIEW-*.md are intentional records)
rg -n -i 'vanillagate' src build.gradle gradle.properties settings.gradle tools README.md

# (c) No ore registrations -> must print NOTHING
rg -n '_ore|ore_block' src/main/java src/main/resources/data
```

Current expected output: (a) zero (all `qouteall`/`povstalec` hits are under `src/main/java/io/github/lo3chan/doomgate/compat/{ip,sj}/`); (b) zero; (c) zero.

### 1.3 Jar content check

Before the bump (sanity) and again after §3 (on `1.0.0`):

```sh
cd /workspace/smoke/vanilla-stargate
unzip -l build/libs/doomgate-1.21.1-1.0.0.jar \
  | grep -E 'META-INF/neoforge.mods.toml|assets/doomgate/textures/|assets/doomgate/lang/en_us.json'
unzip -p build/libs/doomgate-1.21.1-1.0.0.jar META-INF/neoforge.mods.toml | grep '^version='
unzip -l build/libs/doomgate-1.21.1-1.0.0.jar | tail -2
```

Expected: `META-INF/neoforge.mods.toml`, 5 textures (`gate_block.png`, `chevron_block.png`, `iris_block.png`, `event_horizon.png`, `dhd_block.png`), `assets/doomgate/lang/en_us.json`; `version="1.0.0"`; ~174 entries current. `iris_block.png` is an inert orphan texture only — the block is not registered and (post-FIX-8) no recipe/loot/tag/lang data ships for it (TESTING Group 7); no iris boot warnings are expected.

Optional cleanup: `./gradlew clean build` drops stale ignored `build/libs/vanillagate-1.21.1-0.1.0*.jar` files that predate the rename (see `docs/REVIEW-wave2.md:42`).

---

## 2. Version bump: `0.1.0` → `1.0.0`

**Decision:** bump to **1.0.0** for the first server release.

**How version flows:** `build.gradle:12` sets `version = mod_version`; `build.gradle:27` sets `archivesName = "${mod_id}-${minecraft_version}"`, producing `doomgate-1.21.1-1.0.0.jar`. There is **no** `processResources`/`expand` in `build.gradle`, so `META-INF/neoforge.mods.toml` carries a **literal** `version="0.1.0"` (`neoforge.mods.toml:7`) that must be edited by hand — otherwise the jar filename says 1.0.0 while the mod metadata says 0.1.0.

### Exhaustive `0.1.0` occurrences (8 lines, 6 files)

Command used (excludes `.git`, `build`, `run`):

```sh
cd /workspace/smoke/vanilla-stargate
rg -n --hidden -g '!.git/**' -g '!build/**' -g '!run/**' '0\.1\.0' .
```

| File:line | Content | Action |
|---|---|---|
| `gradle.properties:35` | `mod_version=0.1.0` | **EDIT → 1.0.0** |
| `src/main/resources/META-INF/neoforge.mods.toml:7` | `version="0.1.0"` | **EDIT → 1.0.0** (literal, no expansion) |
| `docs/REFERENCES.md:10` | InstantTeleport reference jar `stargateportal-0.1.0.jar` | leave (unrelated jar name) |
| `docs/REVIEW-wave2.md:13` | historical build jar `doomgate-1.21.1-0.1.0.jar` | leave (historical record) |
| `docs/REVIEW-wave2.md:35` | historical metadata-consistency note | leave |
| `docs/REVIEW-wave2.md:42` | historical stale `vanillagate-...-0.1.0.jar` note | leave |
| `docs/REVIEW-wave2.md:53` | historical jar listing | leave |
| `docs/REVIEW-wave2d.md:38` | historical dev-run mod list `Doomgate 0.1.0` | leave |

No version literals in `README.md` or `docs/TESTING.md` (they use `<version>` placeholders); `settings.gradle` has no version. No root `.gitattributes`.

### Exact edits and verification

```sh
cd /workspace/smoke/vanilla-stargate
sed -i 's/^mod_version=0\.1\.0$/mod_version=1.0.0/' gradle.properties
sed -i 's/^version="0\.1\.0"$/version="1.0.0"/' src/main/resources/META-INF/neoforge.mods.toml

# verify: must show mod_version=1.0.0 and version="1.0.0"
grep -n '^mod_version=' gradle.properties
grep -n '^version=' src/main/resources/META-INF/neoforge.mods.toml

# exact re-run of exhaustive grep: should now list only the 6 docs lines above
rg -n --hidden -g '!.git/**' -g '!build/**' -g '!run/**' '0\.1\.0' .
```

Re-run gates §1.1–1.3 after the bump. Suggested commit: `Bump version to 1.0.0 for release` (then tag `v1.0.0` at that commit).

---

## 3. Build release jar, record sha256

```sh
cd /workspace/smoke/vanilla-stargate
./gradlew clean build
./gradlew test
timeout 900 ./gradlew runGameTestServer --console=plain
grep -E "GAME TESTS COMPLETE IN|All [0-9]+ required tests passed" run/logs/latest.log

ls -l build/libs/doomgate-1.21.1-1.0.0.jar
sha256sum build/libs/doomgate-1.21.1-1.0.0.jar | tee /tmp/doomgate-1.21.1-1.0.0.jar.sha256
unzip -p build/libs/doomgate-1.21.1-1.0.0.jar META-INF/neoforge.mods.toml | grep '^version='
unzip -l build/libs/doomgate-1.21.1-1.0.0.jar | grep -E 'META-INF/neoforge.mods.toml|assets/doomgate/textures/'
```

- `build.gradle:137-140` also builds `doomgate-1.21.1-1.0.0-sources.jar` and `-javadoc.jar`. **Publish only the main jar** to the server/GitHub release.
- **Publishing status as-is:** `build.gradle` applies `maven-publish` and defines a `publishing { publications { mavenJava(MavenPublication) { artifactId = mod_id; from components.java } } }` block (`build.gradle:142-149`), but there is **no publishing repository, no signing, and no Modrinth/CurseForge task**. Do not run `./gradlew publish`; distribution = GitHub Release asset + server repo + AutoModpack.
- Suggested release command (after review of notes in §6):
  ```sh
  git tag -a v1.0.0 -m "Doomgate v1.0.0" && git push origin main v1.0.0
  gh release create v1.0.0 build/libs/doomgate-1.21.1-1.0.0.jar \
    --repo lo3chan/doomgate --title "Doomgate v1.0.0" \
    --notes-file /tmp/doomgate-1.0.0-notes.md
  ```
  Put the sha256 from `/tmp/doomgate-1.21.1-1.0.0.jar.sha256` in the release notes.

---

## 4. Update `aeroscapes-server` repo (runbook only — do NOT run in wave 10c)

Repo: `https://github.com/lo3chan/aeroscapes-server.git`, branch `main`, partial clone (`blob:none`), local clone `/workspace/smoke/stargate-lab/aeroscapes-server`. Currently **162 tracked mod files** (`159 .jar` + `3 .jar.client`), 1 prior commit.

### 4.1 Git LFS verdict: `*.jar` is already covered

`/workspace/smoke/stargate-lab/aeroscapes-server/.gitattributes`:

```
*.jar filter=lfs diff=lfs merge=lfs -text
*.jar.client filter=lfs diff=lfs merge=lfs -text
*.zip filter=lfs diff=lfs merge=lfs -text
```

Verified: `git check-attr filter diff merge text -- mods/doomgate-1.21.1-1.0.0.jar` reports `filter: lfs`, `diff: lfs`, `merge: lfs`, `text: unset`; existing `mods/*.jar` are LFS pointers (`version https://git-lfs.github.com/spec/v1`). **No `git lfs track` change is needed.**

> **Blocker in this sandbox:** `git lfs` is **not installed** here (`git: 'lfs' is not a git command`) and the clone has no LFS filter configured locally. Run the add/commit/push section below on a machine **with git-lfs installed** (or install git-lfs first); otherwise `git add` on the jar fails/commits wrong content. Never commit the raw jar bypassing LFS.

### 4.2 Commit style in this repo

Only one commit exists: `a0d062c Fix client/server skew: serve current CreativeCore/DistantHorizons/geckolib/knightlib versions, sync clockwork` — imperative sentence case, no `[wave]` prefix. Match it.

### 4.3 Steps (on a git-lfs-capable checkout)

```sh
cd /workspace/smoke/stargate-lab/aeroscapes-server
git lfs install --local
git pull --ff-only origin main

# copy the release jar only (main jar, not -sources/-javadoc)
cp /workspace/smoke/vanilla-stargate/build/libs/doomgate-1.21.1-1.0.0.jar mods/

git add mods/doomgate-1.21.1-1.0.0.jar
git status --short          # expect: A  mods/doomgate-1.21.1-1.0.0.jar
git lfs ls-files | grep doomgate   # expect doomgate-1.21.1-1.0.0.jar listed

git commit -m "Add Doomgate 1.0.0 to server mods"
git push origin main

# verify the stored blob is an LFS pointer, not the jar bytes
git cat-file -p HEAD:mods/doomgate-1.21.1-1.0.0.jar | head -3
```

Expected pointer header: `version https://git-lfs.github.com/spec/v1`, `oid sha256:...`, `size ...` matching `/tmp/doomgate-1.21.1-1.0.0.jar.sha256`.

### 4.4 AutoModpack / side declaration verdict

- `src/main/resources/META-INF/neoforge.mods.toml`: the `[[mods]]` entry declares **no** `side`; all four dependency blocks are `side="BOTH"` (`neoforge.mods.toml:19,26,33,40`). **No `side="SERVER"` anywhere** (verified grep). Doomgate is `BOTH` (server logic + client GUI/render).
- `automodpack/automodpack-server.json`: `syncedFiles` includes `/mods/*.jar` (line 8), `autoExcludeServerSideMods: true` (line 25), `requireAutoModpackOnClient: true` (line 27), `generateModpackOnStart: true` (line 5). Because Doomgate is BOTH, it is **not** auto-excluded and syncs to clients automatically from `/data/mods/`.
- **No edits** to `automodpack-server.json`, `automodpack-client.json`, or `client/mods/` are required for Doomgate. (The 23 jars in repo `client/mods/` are the client-only/host-pack archive; Doomgate reaches clients through `syncedFiles` `/mods/*.jar`.)
- Do **not** add Stargate Journey to the server as part of this release (`docs/SERVER-TARGET.md`).

---

## 5. Live server deploy (manual, user on host `itso`)

Target: Portainer endpoint 9 → container `aeroscapes-server` (itzg/minecraft-server, `/data` volume); NeoForge `21.1.268`, MC `1.21.1`, worlds `aeroscapes_world` + `aeroscapes_skyworld`.

### 5.1 Deploy steps

1. Confirm the `aeroscapes-server` repo push from §4 succeeded and the jar sha256 matches `/tmp/doomgate-1.21.1-1.0.0.jar.sha256`.
2. Announce/maintain: wait until **0 players online** (or schedule a restart); run `save-all flush` in the server console / rcon. Optionally take a Btrfs snapshot (existing `scripts/btrfs_snapshot.sh` daemon/CLI on host) or Portainer volume backup.
3. Copy the jar into the live mods dir: `/data/mods/doomgate-1.21.1-1.0.0.jar` (single main jar; do not copy `-sources`/`-javadoc`). Verify on-host: `sha256sum /data/mods/doomgate-1.21.1-1.0.0.jar`.
4. **No config seeding needed:** `doomgate-server.toml` is generated per-world under `<world>/serverconfig/` on first load (README line 76); no changes to `/data/config` or `/data/defaultconfigs` are needed.
5. Restart the container cleanly: Portainer → `aeroscapes-server` → Restart (or `docker restart aeroscapes-server` from a host shell; let it stop via normal shutdown, do not kill -9).
6. Watch `/data/logs/latest.log` (see §7 for lines to grep). Expected boot markers include:
   - `Doomgate config loaded (doomgate-server.toml); connectionDurationSeconds=300s, allowInterdimensional=true, ipBridgeEnabled=true, fallbackTeleportEnabled=true, debugLogging=false`
   - `Doomgate core startup reconciliation: closed ... stale gate BE(s), discarded ... persisted connection(s)`
   - `Doomgate IP startup reconciliation: closed ... loaded stale gate(s), discarded ..., swept ... orphan portal(s)` (IP 6.0.7-all is present on this server)
   - `Done (X.XXXs)! For help, type "help"` and no fatal/missing-dependency crash.
   - SJ bridge startup line is **not** expected here because `sgjourney` is not installed on aeroscapes (soft-dep absent is fine, no missing-class errors).
   - No `doomgate:iris_block` warnings are expected post-FIX-8 (dangling iris recipe/loot/tags deleted; only the inert texture remains, TESTING Group 7) — any such parse error is a regression, not benign noise.
7. AutoModpack regenerates the host pack on start (`generateModpackOnStart=true`); a client connecting afterwards should receive the jar per `/mods/*.jar`. Check `/data/automodpack/host-modpack/main/automodpack-content.json` for the doomgate entry.

### 5.2 Rollback (read the WARN first)

**WARN — removing Doomgate from a world with placed Doomgate blocks/dialers is destructive.** Doomgate blocks (`doomgate:gate_block`, `doomgate:chevron_block`, `doomgate:dhd_block`) have no vanilla equivalent. If the jar is removed and those chunks load/save without the mod, the block states and block entities cannot resolve — they become unknown/air and the placed ring/dialer **geometry and dialer bindings are lost** (chunk block-entity errors/unknown registry warnings; those chunks can be left corrupted for the mod's data). Also, if the jar is removed while a connection is **OPEN** in IP mode, Doomgate's `doomgate:`-tagged invisible IP global portals and their radius-2 chunk loaders remain orphaned in IP's `GlobalPortalStorage` — Doomgate's reconciler is gone, so nothing sweeps them until Doomgate is reinstalled.

**Safe rollback = remove all placed gates first, or keep the jar installed:**

1. While Doomgate is still installed: close every active connection (Dialer **Close Wormhole**, let `connectionDurationSeconds` expire, or break the Dialer) and remove **all** placed Doomgate ring blocks, locksockets, and Doom Dialers in every world (`aeroscapes_world`, `aeroscapes_skyworld`, and any other loaded worlds). If no Doomgate blocks were ever placed, skip the removal step.
2. Stop the server cleanly (`save-all flush`, then stop/restart via Portainer).
3. Remove `/data/mods/doomgate-1.21.1-1.0.0.jar`.
4. Start the server and confirm `Done` with no doomgate lines.
5. Leftover `world/data/doomgate.dat` (SavedData) is orphaned and harmless once no Doomgate blocks remain; leaving it in place allows a clean reinstall later. (If blocks/dialers were removed first, the world is clean; if blocks were already stripped by an uninstall, the SavedData still references them harmlessly until reinstalled, but those chunks' blocks are gone.)

Always restore from the pre-deploy snapshot if an unplanned rollback happened while gates were placed or open.

---

## 6. GitHub Release v1.0.0 — notes draft

Save as `/tmp/doomgate-1.0.0-notes.md` and pass to `gh release create` (§3). Based on git history waves 1–10 (features: geometry/addressing/saved data, ring blocks, recipes/loot/advancements, dialer GUI/packets, fallback teleport, IP bridge, horizon renderer, textures, SJ compat, vanilla-asset sounds).

```markdown
# Doomgate v1.0.0

**Buildable Stargate-style gates from vanilla materials only, ruled by a masked sorcerer-king — green arcane fire, seven runes, and thresholds that open by royal decree.**

Doomgate is a standalone vanilla+ mod for Minecraft 1.21.1 / NeoForge. No custom ores,
tools, weapons, armor, food, mobs, or glyph items: just three buildable blocks, shaped
recipes using `minecraft:` ingredients only, and a deterministic 7-rune addressing scheme.
Optional soft dependencies upgrade instant travel into seamless portal travel; the core
works with zero other mods.

## Highlights

- **Doomgate Ring** — 60-cell vertical annulus (51 Ring Blocks + 9 Rune Locksockets);
  11×11 footprint, 7×7/37-cell aperture, master at bottom-center, shared horizontal FACING.
- **Doom Dialer** — pedestal GUI with 36-rune keypad, 7-slot rune strip, Local Gate readout
  (copyable), Known Thresholds directory, Dial / Clear / Close Wormhole / Extend +60s;
  redstone falling edge closes; links within 4 blocks or right-click within 6.
- **7-rune addressing** — deterministic 6 distinct runes of 36 + universal Point of Origin
  (`0`) appended as slot 7; dimension-aware; rebuilding at the same spot keeps the address.
- **Kawoosh & green arcane horizon** — 12-tick opaque surge, 6-tick collapse, double-sided
  green swirl renderer on the master block entity; locksocket emerald/crimson/amber states;
  vanilla-asset kawoosh/chime/close/rune-chime/error sounds (no custom `.ogg` needed).
- **Seamless travel with Immersive Portals 6.0.7+** — bidirectional invisible round global
  portal pair (diameter 6.5) + radius-2 destination chunk loader tagged
  `doomgate:<connectionUUID>`, reconciled at startup and every 100 ticks.
- **Instant fallback teleport** — with IP absent or `ipBridgeEnabled=false`: swept
  two-sided crossing for players, items, mobs, projectiles, and root vehicles (passengers),
  frame rotation, velocity transform, anti-suffocation, 20-tick cooldown; fail-closed
  Sable guard skips ship-associated entities.
- **Learning without memorabilia** — Known Thresholds records peers on successful
  connections and by walking within 8 blocks of a formed gate.
- **Optional Stargate Journey compat (0.6.56+)** — isolated `compat/sj` bridge pairs
  SJ gate ↔ SJ gate connections with IP portals when both SJ and IP are present; SJ is
  never required. See the `CREATIVE_ONLY` return-trip warning in docs/TESTING.md.
- **Persistence** — gates and directory stored in world SavedData; connections never
  auto-reopen on restart; startup reconciliation closes stale gates and sweeps orphan portals.
- **Server-ready / AutoModpack** — side `BOTH`, per-world SERVER config synced to clients,
  verified against the 162-mod aeroscapes stack (IP 6.0.7-all + Cloth Config 15, Sable /
  IP-Sable bridge, Distant Horizons; no SJ needed).

## Requirements

| Component | Requirement |
|---|---|
| Minecraft | 1.21.1 (`[1.21.1, 1.22)`) |
| NeoForge | 21.1.248+ (`[21.1.248,)`) |
| Java | 21 |
| Optional: Immersive Portals | 6.0.7+ (`immersive_portals_core`) — requires Cloth Config v15 at runtime |
| Optional: Stargate Journey | 0.6.56+ (`sgjourney`) — compat only, never required |

## Install

- **Client/server (both sides):** drop `doomgate-1.21.1-1.0.0.jar` into `mods/`.
- **AutoModpack servers:** dropping the jar into server `mods/` syncs it to clients
  (`syncedFiles: /mods/*.jar`; side `BOTH`, not auto-excluded).
- **Config:** `doomgate-server.toml` is generated per world under `<world>/serverconfig/`
  (synced to clients). No pre-seeding required.

**SHA-256:** `<paste output of /tmp/doomgate-1.21.1-1.0.0.jar.sha256>`

## Known limitations

See [docs/TESTING.md](docs/TESTING.md) Group 7 (wide entities, >64 blocks/tick fallback
movers, passenger camera yaw on fallback, iris block not registered in V1, Sable
exit-hull blindness, plus any remaining manual-only gaps). Automated suites cover server
truth; visual, GUI, IP cross-dimension view, and Sable/DH scenarios are verified by the
manual checklist in docs/TESTING.md.

## License

MIT. Clean-room implementation; credits to Stargate Journey (Povstalec), Immersive Portals
(qouteall / iPortalTeam), and the Instant Teleport addon idea for inspiration only.
```

---

## 7. Post-release verification checklist

### 7.1 Release artifacts

- [ ] GitHub Release `v1.0.0` exists on `lo3chan/doomgate` with asset `doomgate-1.21.1-1.0.0.jar`.
- [ ] Downloaded asset sha256 matches the recorded value; `unzip -p ... META-INF/neoforge.mods.toml | grep '^version='` → `version="1.0.0"`.
- [ ] `mods/doomgate-1.21.1-1.0.0.jar` on `lo3chan/aeroscapes-server` main is an LFS pointer with matching oid/size.

### 7.2 Server boot log (host `itso`, `/data/logs/latest.log`)

```sh
grep -E "Doomgate config loaded|Doomgate core startup reconciliation|Doomgate IP startup reconciliation|Done \(" /data/logs/latest.log
```

- [ ] `Doomgate config loaded (doomgate-server.toml); connectionDurationSeconds=300s, allowInterdimensional=true, ipBridgeEnabled=true, fallbackTeleportEnabled=true, debugLogging=false`
- [ ] `Doomgate core startup reconciliation: closed 0 stale gate BE(s), discarded 0 persisted connection(s)` (or the real counts on a populated world)
- [ ] `Doomgate IP startup reconciliation: closed ... swept 0 orphan portal(s)`
- [ ] `Done (X.XXXs)! For help, type "help"` — no fatal crash-report, no missing/unsupported dependency, no missing-class errors (SJ absent is expected).
- [ ] No `doomgate:iris_block` recipe/loot/tag parse warnings (post-FIX-8 the dangling data is deleted), no `doomgate` error cascade.

### 7.3 First-dial smoke

- [ ] `aeroscapes_world`: build a Doomgate ring + Dialer, confirm formation/address, dial a second gate, open, cross seamlessly via IP 6.0.7 (or fallback if IP disabled), close; confirm no crash and log lines sane (`debugLogging` can be toggled in `doomgate-server.toml` + `/reload` or restart).
- [ ] Restart with gates placed; confirm gates persist and connections do **not** auto-reopen (`Doomgate core startup reconciliation`), gates still usable after restart.
- [ ] `aeroscapes_skyworld` (and cross-dimension to `aeroscapes_world`): gate pair registers/dials across dimensions; IP or fallback travel works.
- [ ] 162-mod stack soak: boot clean, TPS/memory stable with a gate open; Sable ship near/in gate, DH LOD check per docs/TESTING.md Group 6.
- [ ] Doomgate config file generated in `<world>/serverconfig/doomgate-server.toml` on both worlds after first load.

### 7.4 AutoModpack client sync

- [ ] On a fresh client (no Doomgate installed), connect with AutoModpack: `doomgate-1.21.1-1.0.0.jar` is downloaded to the client `mods/`; `/data/automodpack/host-pack/main/automodpack-content.json` (host path `/data/automodpack/host-modpack/main/automodpack-content.json` per README) lists it.
- [ ] Client shows Doom Dialer GUI + horizon render; no `side` mismatch / auto-excluded-server-mod warning; jar sha256 matches server jar.
- [ ] Confirm `requireAutoModpackOnClient` still enforced and no duplicate mod id errors on client boot.

### 7.5 Manual test record

- [ ] Execute docs/TESTING.md Groups 1–7 on a client/server pair (after reconciling stale items: counts, "No sounds yet", and "Ghost preview not implemented" now that `6ba92c0` landed); record pass/fail and any upstream limitations (IP round portal rendering, SJ `CREATIVE_ONLY`) in the release notes or a follow-up issue.

---

## Runbook authoring notes (what wave 10c could not verify here)

- **Host itso / Portainer:** no access from this sandbox; Portainer UI labels and container restart commands above are per `aeroscapes-server` README (`itzg/minecraft-server:latest`, `/data` volume, Portainer endpoint 9) but not executed live.
- **Git LFS:** `git-lfs` is absent in this sandbox, so the server-repo add/commit/push was only checked structurally (`git check-attr` confirms `*.jar filter=lfs`, existing jars are pointers); execute §4 on a git-lfs-equipped machine.
- **AutoModpack regeneration:** `generateModpackOnStart=true` and `/mods/*.jar` sync are read from `automodpack-server.json` and README; live regeneration/host-pack content path (`/data/automodpack/host-modpack/main/automodpack-content.json`) is per README and not live-verified here.
- **Counts:** JUnit 84 tests / 10 files (as of `6ba92c0`), GameTests 35 (latest `run/logs/latest.log`); re-derive at release time.
