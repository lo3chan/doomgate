# Cross-family verification of FORK-SWAP commit edc9778 — Hy (hy4.1-flash)

Verdict: **ACCEPT** — every material, scope, boot, config and checker claim holds; no blocking defect found.

## 1. Commit scope and remote
- `git -C aeroscapes-server show --stat edc9778`: exactly two LFS pointer changes — `mods/doomgate-1.21.1-1.0.0.jar` deleted (3 lines) and `mods/doomgate-1.21.1-0.6.57-doomgate1.jar` added (3 lines); 2 files changed, 3 insertions(+), 3 deletions(-).
- Parent `edc9778^` = `9aed278bc47e0b16368512f9734581c4b8f3744d` (`[tune] Use-clip fix: ...`), as claimed.
- `gh api repos/lo3chan/aeroscapes-server/commits/main --jq .sha` and `git fetch origin main` → `edc9778a60b1e1060e519d4739f1f7fbc4a54630`; remote main == local commit.

## 2. Jar identity (independent recompute)
- `sha256sum aeroscapes-server/mods/doomgate-1.21.1-0.6.57-doomgate1.jar` = `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`; `stat -c %s` = `10237259`; identical hash for boot mirror `/tmp/opencode/aero-boot/mods/doomgate-1.21.1-0.6.57-doomgate1.jar` and `doomgate-sj/build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar`.
- LFS pointer in `git show edc9778 -- mods/doomgate-1.21.1-0.6.57-doomgate1.jar`: `oid sha256:ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`, `size 10237259`; `git lfs ls-files` → `ede41ee6a2 * mods/doomgate-1.21.1-0.6.57-doomgate1.jar`.
- `ls mods/ | grep -i doomgate`: exactly one jar (fork); `git status --short -- mods/` clean. Clean-room jar absent from worktree `mods/` and still in history (`git log --all --oneline -- mods/doomgate-1.21.1-1.0.0.jar` → `edc9778`, `ffd1696`).

## 3. Boot evidence (`/tmp/opencode/aero-boot/boot-fork-swap.log`)
- Done line: `[00:55:17] [Server thread/INFO] [minecraft/DedicatedServer]: Done (7.287s)! For help, type "help"`.
- `grep -c FATAL` = **0**.
- Normalized ERROR diff vs `boot-sable207.log`: **empty**. Both logs have 7 `ERROR]` lines; after stripping ANSI codes and `[HH:MM:SS[.mmm]] [thread/ERROR]` prefixes, `sorted -u` sets are identical (7/7 in both, 0 symmetric difference). Residual signatures are pre-existing: two `Mods Optimizer` "invalid manifest format (line 3)" for `sable_interaction_fix-1.0.0.jar`, three `RuntimeDistCleaner/DISTXFORM` client-class-on-server notices, one `TagLoader` lush preset, one `e4mc` error.
- Fork loaded lines present and real: `Found mod file "doomgate-1.21.1-0.6.57-doomgate1.jar"` (line 341), `Doomgate 0.6.57-doomgate1 (doomgate)` (line 663, mod list), `generated content for /mods/doomgate-1.21.1-0.6.57-doomgate1.jar` (AutoModpack, line 1349), `doomgate (version 1.0.0 -> 0.6.57-doomgate1)` (line 1540), `[io.gi.lo.do.StargateJourney/]: Space Locations registered` (line 2644).
- Config/data generation: `/tmp/opencode/aero-boot/config/doomgate-common.toml` created (31774 bytes) with `disable_energy_requirements = true` on line 4; `/tmp/opencode/aero-boot/aeroscapes_world/data/` contains `doomgate-stargate_network.dat`, `doomgate-transporter_network.dat`, `doomgate-universe.dat`.

## 4. Checker rerun
- `python3 tools/check_mod_compat.py --root .` in `aeroscapes-server`: `| SERVER | 160 | 414 | 305 | 0 | 0 | 0 | 5 | 0 | 31 |` and "No triggered incompatibilities, missing requirements, or required version violations." CLIENT likewise 0/0/0; only the historical `CLIENT_OLD_SABLE_2_0_7` set has its intentional 1 incompat (Sable/Sodium).
- Fork `META-INF/neoforge.mods.toml` declares only `computercraft` `optional [1.113.1,)` (BOTH) and `stellarview` `optional [0.5.2,0.6.0)` (CLIENT) beyond required neoforge/minecraft; absent optional deps generate no SERVER/CLIENT findings (benign, matching builder's checker output byte-for-byte).

## 5. Deploy-note accuracy
- Builder's live boot-log greps are accurate (fork version line and `Space Locations registered` verified above).
- Stale `doomgate-server.toml` ignored claim is correct: fork `StargateJourney.java:158-159` registers only `ModConfig.Type.CLIENT` (`doomgate-client.toml`) and `ModConfig.Type.COMMON` (`doomgate-common.toml`), with `StargateJourneyConfig.COMMON_CONFIG` built from `COMMON_BUILDER`; no SERVER config. Clean-room mod's per-world `serverconfig/doomgate-server.toml` and `defaultconfigs/doomgate-server.toml` are therefore orphaned/not read by the fork, confirming `FORK-DEPLOY.md` §3.

## Worst issue (non-blocking)
`defaultconfigs/doomgate-server.toml` is still tracked in `aeroscapes-server` (and `config/doomgate-server.toml` remains in the boot mirror) after the swap — a harmless clean-room orphan that no longer applies; optionally remove in a later cleanup commit. Pre-existing (baseline-identical) boot ERROR signatures remain, so the swap introduces zero new ERRORs or FATALs.
