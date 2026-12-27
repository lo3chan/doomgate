# OWNMOD-REVIEW — independent verification of `OWNMOD-LAYOUT.md` (f4e0257)

Verdict: **APPROVE with one builder flag** (`neo_version` alignment) and two minor fidelity nits. All core jar-only, convention, harness, and placement claims reproduce.

## 1. Jar-only claim — CONFIRMED
`find /workspace/smoke/stargate-lab/aeroscapes-server -path ./.git -prune -o \( -type d -name src -o -name 'build.gradle*' -o -name 'settings.gradle' -o -name 'gradlew' -o -name '*.java' \) -print` → empty; `git log --all -- '*.java'` → empty. `scripts/` has 4 `btrfs_*.sh` + `entrypoint_wrapper.sh` (no build/copy). `.gitattributes`: `*.jar filter=lfs diff=lfs merge=lfs -text`.

Exact filenames (`ls mods/`, `ls client/mods/`) and LFS OIDs (`git cat-file -p HEAD:<path>`):
| mod | `mods/` | `client/mods/` | LFS oid sha256 prefix | 2 sample class paths (`unzip -l`) |
|---|---|---|---|---|
| aeroscapes_tweaks | `aeroscapes_tweaks-neoforge-1.21.1-1.0.0.jar` | **same jar, duplicate** | `a0b8c1a802` | `com/booncraft/aeroscapes_tweaks/AeroscapesTweaks.class`; `com/booncraft/aeroscapes_tweaks/mixin/ScopeCrossbowMixin.class` |
| aero_cam_sync | `aero_cam_sync-1.4.0.jar` | — | `335ecaf8ce` | `com/playsi/aero_cam_sync/AeroCamSync.class`; `com/playsi/aero_cam_sync/ClipNet.class` |
| sablefix | `sable_interaction_fix-1.0.0.jar` | — | `1fff568218` | `dev/antigravity/sablefix/SableInteractionFixMod.class`; `dev/antigravity/sablefix/mixin/PlayerInteractionFixMixin.class` |
| bridge | `immersive_portal_sable_bridge-0.1.jar` | — | `0b5be065fc` | `net/rebby/immersive_portal_sable_bridge/ImmersivePortalSableBridge.class`; `net/rebby/immersive_portal_sable_bridge/Config.class` |

Metadata verified from each jar's `META-INF/neoforge.mods.toml`: MIT + `authors="BoonCraft, Antigravity"`; `aero_cam_sync` MIT + `sable` `[1.1.1,)` AFTER; `sablefix` MIT + `authors="Antigravity"`; bridge `license="All Rights Reserved"`, `authors="Bunting_chj, Rebby"`.

## 2. Build template + VERSION-ALIGNMENT FLAG
`vanilla-stargate`: `gradle-wrapper.properties` `gradle-8.9-bin.zip`; `build.gradle` `id 'net.neoforged.moddev' version '2.0.106'`, `java.toolchain.languageVersion = JavaLanguageVersion.of(21)`; `gradle.properties` `minecraft_version=1.21.1`, `neo_version=21.1.248`, `neo_version_range=[21.1.248,)`, `loader_version_range=[4,)`, `parchment 1.21 / 2024.07.28`; `settings.gradle` root-only (`rootProject.name = 'doomgate'`). Runs: `client`, `server` (`--nogui`), `gameTestServer` (`type = "gameTestServer"`), `data`, `unitTest { enable() }`, JUnit BOM 6.1.2 + `net.neoforged:testframework`. README "Building from source": `./gradlew build`, `./gradlew runGameTestServer`.

**FLAG (absent from doc §5):** pack runtime is **NeoForge 21.1.268** (`/tmp/opencode/aero-client-verify/launch.sh:3` `--fml.neoForgeVersion 21.1.268` / `--version neoforge-21.1.268`; `/tmp/opencode/aero-boot/run.sh:6` `21.1.268`), while the copy template compiles against **21.1.248** and sets `neo_version_range=[21.1.248,)`. Builder must set `neo_version=21.1.268` in the copied `gradle.properties` so dev runs/compile classpath match pack runtime; keep the TOML `neoforge` range at `[21.1.0,)` per `sablefix` (do **not** leave `neo_version_range=[21.1.248,)` as the generated dependency floor, which would contradict `[21.1.0,)`). Same MC 1.21.1 minor → no compile-time MC API break, but compiling against 21.1.248 while declaring a `[21.1.0,)` floor can admit APIs added after 21.1.0 (runtime `NoSuchMethodError` on older 21.1.x); 20 patch versions of drift also make dev runs differ from production. `testframework:${project.neo_version}` follows `neo_version`.

## 3. Conventions — CONFIRMED
`sable_interaction_fix.mixins.json` (from jar): `"required": true`, `"package": "dev.antigravity.sablefix.mixin"`, `"compatibilityLevel": "JAVA_21"`, `"minVersion": "0.8"`, `"client": ["client.ClientPunchFixMixin"]`, `"injectors": {"defaultRequire": 1}`. `sable_interaction_fix` TOML: `neoforge [21.1.0,)`, `minecraft [1.21.1,)`, `sable [2.0.0,)` `ordering = "AFTER"`, `side = "BOTH"`; `[[mixins]] config = "sable_interaction_fix.mixins.json"`; `MixinConfigs: sable_interaction_fix.mixins.json` in manifest. `od -c` of `META-INF/MANIFEST.MF` shows every line ending `\r  \r  \n` (CRLFCRLF) — minor, Mods Optimizer manifest-parse error (`C2ME-AERONAUTICS-LOCAL.md:65-71`), NeoForge loads it fine; emit single CRLF. Other ranges quoted in doc (`aeroscapes_tweaks` `[21.1.60,)`, `[1.21.1, 1.22)`, clockwork optional `[1.1.6,)`; bridge `[21.1.228,)`, `[1.21.1]`, `[1.2.2,)`, `[6.0.7,)`) all match jar TOMLs.

## 4. Harness precedent — CONFIRMED
`/tmp/opencode/aero-client-verify/launch.sh` exists (14858 bytes, executable): `cd /tmp/opencode/aero-client-verify/game`, `java -Xmx4G -Xms2G -Dfml.earlyprogresswindow=false`, `cpw.mods.bootstraplauncher.BootstrapLauncher`, `'--launchTarget' 'forgeclient'`, `'--fml.neoForgeVersion' '21.1.268'`, `'--fml.fmlVersion' '4.0.45'`, `'--fml.mcVersion' '1.21.1'`, `'--username' 'ReviewHy'`, `'--version' 'neoforge-21.1.268'`; `xvfb.log`, 4 `client-launch*.log`, 169 jars total under `game/` (167 in `game/mods/`). `Xvfb :98` documented in `CLIENTFIX-REVIEW-D.md:138`. `/tmp/opencode/aero-boot/boot-clientfix-{final,repro}.sh` both exist: `(sleep 150; echo stop) | timeout 600 ./run.sh nogui > boot-clientfix-{final,repro}-nobridge.log 2>&1` (dedicated server). No `clienttest` directory.

## 5. Placement verdict — SOUND
`/workspace/smoke/stargate-lab/aeroscapes_sable_usefix/` sibling standalone Gradle project + `dev.antigravity.sableusefix` package matches the only custom own-mod namespace (`dev.antigravity.sablefix`) and avoids adding source/build files to the deployment snapshot. `automodpack/automodpack-server.json` rechecked: `syncedFiles` includes `"/mods/*.jar"`, `autoExcludeServerSideMods: true`, `autoExcludeUnnecessaryFiles: true`, `acceptedLoaders: ["neoforge"]` → a `side="BOTH"` jar in `mods/` syncs to clients; `*.jar` LFS auto-applies. MIT license convention holds in both `sablefix` TOML and `doomgate` (`mod_license=MIT`, toml `license="MIT"`). `sable-neoforge-1.21.1-2.0.7.jar` present in `mods/` satisfies `[2.0.0,)`.

## 6. Doc fidelity nits
- §3 claims the TOML template "matches both `sablefix` and `doomgate`" including `[[mixins]]`; `doomgate`'s `src/main/resources/META-INF/neoforge.mods.toml` has **no** `[[mixins]]` block (Doomgate ships no mixins). `[[mixins]]` is sablefix-specific and required for the new mod.
- §1/§2 "only duplicate `client/mods/`" and "do not copy to `client/mods/`" are accurate about current AutoModpack sync, but `client/mods/aeroscapes_tweaks-...jar` is the one historical manual-client fallback; skipping it is fine only while `syncedFiles: ["/mods/*.jar"]` stays intact.
- §4 `launch.sh` snippet is abbreviated (`<libraries>`, omits `--add-opens`/`--width`/`--height`); not misleading.
