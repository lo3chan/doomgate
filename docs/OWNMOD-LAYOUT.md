# OWNMOD-LAYOUT — own-mod source/build inventory for `aeroscapes_sable_usefix`

Read-only inventory for placing the new both-side NeoForge 1.21.1 use-clip fix mod.
Snapshot date: 2026-12-27. No changes made to `aeroscapes-server`.

## 1. Repo root layout & source locations

`/workspace/smoke/stargate-lab/aeroscapes-server` is a **deployment snapshot**
(mods/, config/, worlds/, scripts/), not a source tree: no `settings.gradle*`,
`build.gradle*`, `gradlew`, or `src/` exist; `git log --all -- '*.java'` is empty.

| Own mod | Source in repo? | Package / metadata | Repo jar(s) / LFS |
|---|---|---|---|
| `aeroscapes_tweaks-neoforge-1.21.1-1.0.0.jar` | **jar-only, no source in repo** | `com.booncraft.aeroscapes_tweaks`; MIT; authors `BoonCraft, Antigravity` | `mods/` + duplicate `client/mods/`, LFS `a0b8c1a802` |
| `aero_cam_sync-1.4.0.jar` | **jar-only, no source in repo** | `com.playsi.aero_cam_sync`; MIT; sable dep | `mods/`, LFS `335ecaf8ce` |
| `sable_interaction_fix-1.0.0.jar` | **jar-only, no source in repo** (decompiled copy only at `/tmp/opencode/usefix-decompile/fix` / `/tmp/opencode/nestc/sablefix`, evidence-only) | `dev.antigravity.sablefix`; MIT; author `Antigravity` | `mods/`, LFS `1fff568218` |
| `immersive_portal_sable_bridge-0.1.jar` | **jar-only, no source in repo** (upstream jar, extracted at `/tmp/opencode/bridge`) | `net.rebby.immersive_portal_sable_bridge`; All Rights Reserved; authors `Bunting_chj, Rebby` | `mods/`, LFS `0b5be065fc` |

Only source-present own mod in the workspace: `doomgate` in sibling repo
`/workspace/smoke/vanilla-stargate` (package `io.github.lo3chan.doomgate`).

## 2. Build system

- Own jars in `aeroscapes-server` have **no build files in the pack**; they are
  built elsewhere and manually copied into `mods/` then committed through Git LFS
  (`.gitattributes`: `*.jar filter=lfs`). `scripts/` contains only btrfs snapshot
  helpers — no build/copy script. `mods/` is the only server jar source.
- Source-present precedent (`/workspace/smoke/vanilla-stargate`): standalone
  Gradle project, wrapper **Gradle 8.9**, plugin **`net.neoforged.moddev` 2.0.106**
  (ModDevGradle, not NeoGradle), `minecraft_version=1.21.1`,
  `neo_version=21.1.248`, parchment 1.21 / 2024.07.28, Java 21 toolchain
  (`JavaLanguageVersion.of(21)`), `settings.gradle` has no shared includes.
  Runs: `client`, `server --nogui`, `gameTestServer`, `data`; `unitTest` enabled;
  JUnit 6.1.2 + `net.neoforged:testframework`. Output
  `build/libs/doomgate-1.21.1-<version>.jar`; deploy = copy jar into `mods/`
  (README "Building from source": `./gradlew build`,
  `./gradlew runGameTestServer`).

## 3. Own-mod source conventions

- **Packages**: custom own mod uses **`dev.antigravity.<short>`** (`dev.antigravity.sablefix`,
  mixins in `dev.antigravity.sablefix.mixin`, client mixin in `...mixin.client`).
  Third-party upstream jars use their own namespaces (`com.playsi`, `net.rebby`).
- **License headers**: none observed in decompiled `sablefix` sources (only CFR
  header) or in `doomgate` sources; metadata carries the license instead:
  `mod_license=MIT` / `license="MIT"`.
- **`META-INF/neoforge.mods.toml` template** (matches both `sablefix` and `doomgate`):
  `modLoader="javafml"`, `loaderVersion="[4,)"`, `license="MIT"`, then
  `[[mods]]` with `modId="..."`, `version="..."`, `displayName="..."`,
  `authors="..."`, `description='''...'''`; `[[mixins]]` with
  `config="<modid>.mixins.json"`.
- **Mixin config**: named `<modId>.mixins.json`; `sable_interaction_fix.mixins.json`
  uses `"required": true`, `"package": "dev.antigravity.sablefix.mixin"`,
  `"compatibilityLevel": "JAVA_21"`, `"minVersion": "0.8"`,
  `"client": ["client.ClientPunchFixMixin"]`,
  `"mixins": [...]`, `"injectors": {"defaultRequire": 1}`.
  `sablefix` manifest has `MixinConfigs: sable_interaction_fix.mixins.json`, but its
  `MANIFEST.MF` line endings are `CRLFCRLF`, which triggers a Mods Optimizer
  manifest-parse error — emit normal single-CRLF manifest.
- **Dependency format** (exact TOML string quotes, from `sable_interaction_fix` 1.0.0):
  ```toml
  [[dependencies.<modId>]]
  modId = "neoforge"
  type = "required"
  versionRange = "[21.1.0,)"
  ordering = "NONE"
  side = "BOTH"
  ```
  `minecraft` uses `versionRange = "[1.21.1,)"` there; `sable` uses
  `versionRange = "[2.0.0,)"`, `ordering = "AFTER"`, `side = "BOTH"`.
  (`doomgate` variant: `minecraft` `versionRange="[1.21.1,1.22)"`.)
  `aeroscapes_tweaks`: neoforge `"[21.1.60,)"`, minecraft `"[1.21.1, 1.22)"`,
  optional clockwork `"[1.1.6,)"`. Bridge: neoforge `"[21.1.228,)"`,
  minecraft `"[1.21.1]"`, sable `"[1.2.2,)"`, imm_ptl `"[6.0.7,)"`.

## 4. Test / boot harness

- **Own-mod Gradle configs**: none shipped for the jar-only mods. `doomgate`
  precedent has `runs.client { client(); systemProperty
  'neoforge.enabledGameTestNamespaces', project.mod_id }`, `runs.server {
  server(); programArgument '--nogui' }`, `runs.gameTestServer { type =
  "gameTestServer" }`, `runs.data`, and `unitTest`. `sablefix` has no gametest
  classes; only client/common mixins validated in dedicated-server boot logs
  (`CLIENTFIX-REVIEW-D.md`, `docs/C2ME-AERONAUTICS-LOCAL.md`).
- **Headless client precedent (CLIENTFIX)**: `/tmp/opencode/aero-client-verify/`
  contains NeoForge 21.1.268 installer client runtime, 169 mod jars, patched
  Sable, repo configs, Xvfb log (`xvfb.log`), 4 boot logs, and `launch.sh`.
  `launch.sh` is the boot command (run under Xvfb `:98`):
  ```sh
  cd /tmp/opencode/aero-client-verify/game
  java -Xmx4G -Xms2G -Dfml.earlyprogresswindow=false \
    -p <libraries>/cpw/mods/bootstraplauncher/...:<libraries>/cpw/mods/securejarhandler/... \
    cpw.mods.bootstraplauncher.BootstrapLauncher \
    --launchTarget forgeclient --fml.neoForgeVersion 21.1.268 \
    --fml.fmlVersion 4.0.45 --fml.mcVersion 1.21.1 \
    --fml.neoFormVersion 20240808.144430 \
    --username ReviewHy --version neoforge-21.1.268 \
    --gameDir /tmp/opencode/aero-client-verify/game \
    --assetsDir /tmp/opencode/aero-client-verify/mc/assets \
    --assetIndex 17 --accessToken 000... --userType legacy
  ```
  Server-side dense boot precedent: `/tmp/opencode/aero-boot/` with
  `boot-clientfix-{final,repro}.sh`: `(sleep 150; echo stop) | timeout 600
  ./run.sh nogui > boot-clientfix-final.log 2>&1` (dedicated server, not client).
  No `clienttest` directory exists; the above is the only client harness.

## 5. Recommended placement for `aeroscapes_sable_usefix`

- **Directory**: standalone Gradle project at
  `/workspace/smoke/stargate-lab/aeroscapes_sable_usefix/` (sibling to
  `aeroscapes-server` and `vanilla-stargate`), not inside the deployment pack.
  The pack has zero source/build conventions; keeping source in its own project
  matches how `doomgate` (and the out-of-repo own mods) are built, and avoids
  shipping source/gradle files in the server snapshot.
- **Package**: **`dev.antigravity.sableusefix`** (`...mixin`, `...mixin.client`),
  not `io.github.lo3chan`. Rationale: `sable_interaction_fix` — the adjacent
  custom own mod by Antigravity — uses `dev.antigravity.sablefix`; `lo3chan` is
  Doomgate's publisher/group namespace, not the pack's own-fix mod convention.
- **Build files to copy**: from `vanilla-stargate` (`settings.gradle`,
  `gradle.properties`, `build.gradle`, `gradlew`, `gradle/wrapper/*`,
  `src/main/resources/META-INF/neoforge.mods.toml` layout) — `sablefix` is
  jar-only with no source/build files, so `doomgate` is the nearest
  source-present both-side NeoForge 1.21.1 ModDevGradle analog. Adapt
  `mod_id=aeroscapes_sable_usefix`, `mod_name`, `mod_version=1.0.0`,
  `mod_group_id=dev.antigravity`, `mod_authors=Antigravity`, `mod_license=MIT`;
  add Sable compile dependency (`compileOnly`/`localRuntime` against
  `aeroscapes-server/mods/sable-neoforge-1.21.1-2.0.7.jar` or Modrinth maven);
  strip Doomgate/IP/SJ deps and copy `sablefix` dependency block
  (`neoforge [21.1.0,)`, `minecraft [1.21.1,)`, `sable [2.0.0,)` AFTER/BOTH) plus
  `[[mixins]] config="aeroscapes_sable_usefix.mixins.json"`.
- **Jar destination + LFS**: copy built jar to
  `/workspace/smoke/stargate-lab/aeroscapes-server/mods/aeroscapes_sable_usefix-1.0.0.jar`;
  `*.jar` is already `filter=lfs` via `.gitattributes`. **Do not copy to
  `client/mods/`** — both-side jar in server `mods/` syncs to clients via
  `automodpack/automodpack-server.json` `syncedFiles: ["/mods/*.jar"]`
  (`autoExcludeServerSideMods`/`autoExcludeUnnecessaryFiles` only exclude pure
  server-only content). No client-only assets/lang are expected; if none are
  added, this single `mods/` jar is the complete distribution.
