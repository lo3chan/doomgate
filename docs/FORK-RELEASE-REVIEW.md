# Cross-family verification of FORK-RELEASE — Doomgate 1.0.0 (Flash / deepseek-v4.1-flash)

Verdict: **ACCEPT** — release commit, GitHub release/asset, pack swap, boot evidence, checker and docs all verify; no blocking issue found.

## 1. Source commit and GitHub release identity
- `git -C doomgate-sj show --stat e64dfd2`: parent `3084a02ab33351e27e0ee543a3f8c069659cdd1e`, exactly one file changed — `gradle.properties` 1 insertion / 1 deletion (`mod_version=0.6.57-doomgate1` → `mod_version=1.0.0`). No other file in the commit.
- `gh api repos/lo3chan/doomgate-sj/git/ref/heads/main` → `e64dfd2df3cf33e337e8229f79dda4eeab29751f`; `.../git/refs/tags/v1.0.0` → same `e64dfd2...`; release `v1.0.0` (`Doomgate 1.0.0`, published 2026-12-27T02:15:14Z, `target_commitish: main`) points at that tag.

## 2. Release asset (independent download + recompute)
- `gh release view v1.0.0 --repo lo3chan/doomgate-sj --json assets`: single asset `doomgate-1.21.1-1.0.0.jar`, size `10237254`, digest `sha256:d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019`.
- Downloaded asset from the release (`gh release download v1.0.0 ... -D /tmp/opencode/frv/`): `stat -c %s` = `10237254`; recomputed `sha256sum` = `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019` — exact match to the expected hash and release API digest.

## 3. Pack plane (aeroscapes 84ae18c)
- `git -C aeroscapes-server show 84ae18c`: parent `edc9778a60b1e1060e519d4739f1f7fbc4a54630`; stat = two files changed, 3 insertions / 3 deletions — `mods/doomgate-1.21.1-0.6.57-doomgate1.jar` deleted (LFS pointer: `ede41ee6...21fe9`, size 10237259) and `mods/doomgate-1.21.1-1.0.0.jar` added (LFS pointer: `oid sha256:d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019`, size 10237254). No other paths touched.
- Materialized `aeroscapes-server/mods/doomgate-1.21.1-1.0.0.jar` sha256 recomputed = `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019`; `git lfs ls-files` = `d334ae2002 * mods/doomgate-1.21.1-1.0.0.jar`; HEAD tree pointer matches.
- Exactly one Doomgate jar in `mods/` (`doomgate-1.21.1-1.0.0.jar`); clean-room/0.6.57 jar absent from worktree and HEAD tree.
- `unzip -p ... META-INF/neoforge.mods.toml`: `modId="doomgate"`, `version="1.0.0"`, license `Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License`; `computercraft`/`stellarview` optional. `doomgate-sj/build/libs/doomgate-1.21.1-1.0.0.jar` also hashes to `d334ae20...7019`.

## 4. Boot evidence
- Dedicated release boot `/tmp/opencode/aero-boot/boot-release100.log` (mtime 02:12): `Doomgate 1.0.0 (doomgate)` line 663, `Found mod file "doomgate-1.21.1-1.0.0.jar"` line 341, AutoModpack generated content for `/mods/doomgate-1.21.1-1.0.0.jar`, mods-optimizer migration line `doomgate (version 0.6.57-doomgate1 -> 1.0.0)`; Done line `[02:11:42] [Server thread/INFO] [minecraft/DedicatedServer]: Done (8.671s)! For help, type "help"`; `FATAL` count = **0**.
- Normalized ERROR set vs `boot-fork-swap.log` (0.6.57 fork boot): both 7 raw `/ERROR]` lines, 7 unique normalized signatures, **diff empty** (identical pre-existing benign set: 2× Mods Optimizer `sable_interaction_fix-1.0.0.jar`, 3× `RuntimeDistCleaner`, 1× `e4mc`, 1× `TagLoader` lush preset). Zero new ERRORs introduced by 1.0.0.
- Parallel-agent note: newer `/tmp/opencode/aero-boot/boot-usefix-foreign.log` (02:14, USEFIX-CAM) also loads `Doomgate 1.0.0 (doomgate)` with Done `(8.482s)`, `FATAL` 0, and the same 7/7 normalized ERROR set; it has one stale AutoModpack line referencing `doomgate-1.21.1-0.6.57-doomgate1.jar`, and the shared boot mirror `/tmp/opencode/aero-boot/mods/` currently holds the 0.6.57 jar (mtime 02:13) — parallel-builder workspace churn, not a defect in e64dfd2/84ae18c/release asset. The clean 1.0.0 evidence is `boot-release100.log`.

## 5. Checker rerun on aeroscapes current HEAD (head drift)
- Head drift during review: verified `84ae18c` first, then parallel AERO-CONFIG builder pushed `0142f57` (`[tune] IP indirect radius 2 + C2ME lowMemoryMode + drop orphan clean-room defaultconfig`) at 02:18; `0142f57` touches only `config/c2me.toml`, `config/immersive_portals.json`, `defaultconfigs/doomgate-server.toml` — Doomgate jar pointer untouched (tree blob `c8e944c` = 1.0.0 LFS pointer).
- `python3 tools/check_mod_compat.py --root .` rerun at `0142f57`: `| SERVER | 160 | 414 | 305 | 0 | 0 | 0 | 5 | 0 | 31 |` and "No triggered incompatibilities, missing requirements, or required version violations." CLIENT `0/0/0`; only historical `CLIENT_OLD_SABLE_2_0_7` simulation has its intentional 1 sable→sodium incompat. Also note worktree has a staged parallel USEFIX `mods/aeroscapes_sable_usefix-1.0.0.jar` change (unrelated).

## 6. Vanilla docs 9e9146a
- Scope: `git show 9e9146a` touches exactly `docs/FORK-DEPLOY.md` and `docs/SJ-FINAL-REPORT.md` (2 files, +12/-5).
- `FORK-DEPLOY.md`: comparison table updated to fork `doomgate-1.21.1-1.0.0.jar`, size 10,237,254, sha256 `d334ae20...7019`, mods.toml `version="1.0.0"` CC-BY-NC-SA-4.0; added 2026-12-27 update naming pack `84ae18c`, release commit `e64dfd2`, GitHub `v1.0.0`; `0.6.57-doomgate1` mention explicitly framed "pre-release ... now superseded" and clean-room column marked historical baseline. Accurate.
- `SJ-FINAL-REPORT.md §1`: release-status paragraph now states current jar `doomgate-1.21.1-1.0.0.jar` sha256 `d334ae20...7019`, 10,237,254 bytes, built from `e64dfd2`, release `v1.0.0`, pack `84ae18c`; old `0.6.57-doomgate1` jar `ede41ee6...21fe9` explicitly labeled "Superseded". Accurate.
- Remaining `0.6.57` mentions classified: `FORK-DEPLOY.md:28` (superseded pre-release); `SJ-FINAL-REPORT.md:1,17` (upstream base Stargate Journey 0.6.57-alpha — correct); `SJ-FINAL-REPORT.md:34` (transition from `0.6.57-doomgate1` to 1.0.0 + superseded sha — correct); `SJ-FINAL-REPORT.md:135` (historical P2c build filename at that milestone — correct). Old sha `ede41ee6...21fe9` remains in historical rows `SJ-FINAL-REPORT.md:94,221` tied to `3084a02` (2026-12-26) — historical, not current-state claims.

## Worst issue (non-blocking, informational)
Shared boot mirror `/tmp/opencode/aero-boot/mods/` currently contains the old `doomgate-1.21.1-0.6.57-doomgate1.jar` (parallel builder churn; `boot-usefix-foreign.log` consequently carries a stale AutoModpack 0.6.57 line while loading 1.0.0). Also two historical rows in SJ-FINAL-REPORT (§lines 94/221) retain the old `ede41ee6...21fe9` hash without an explicit "superseded" word, though tied to the historical `3084a02` build. Neither affects the release/pack/docs claims; re-sync the boot mirror before further boot tests if used as evidence.
