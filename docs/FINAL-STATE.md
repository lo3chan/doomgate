# FINAL-STATE — aeroscapes chain after parallel pushes

Verified read-only against `stargate-lab/aeroscapes-server` (origin `https://github.com/lo3chan/aeroscapes-server.git`).

## Ancestry (origin/main @ `9f620e7`)

Linear, no missing/reordered/duplicate commits:

- `ff96f40` → Runbook §3a step 2 past-tense (parent `df8fbf6`)
- `2dc4c32` → Add aeroscapes_sable_usefix 1.0.0
- `fa1f051` → Harden sable use-clip fix
- `9aed278` → Foreign-hit detection replaces cancel guard
- `edc9778` → Swap clean-room Doomgate for SJ fork
- `84ae18c` → Doomgate fork jar 0.6.57-doomgate1 → 1.0.0
- `0142f57` → IP indirect radius 2 + C2ME lowMemoryMode + drop orphan defaultconfig
- `9f620e7` → Use-clip fix: camera-derived ray (cam-sync tilt aware)

Each commit except `ff96f40` has the prior commit as its single parent.

## Local clone state

`HEAD == origin/main` (`0 0` ahead/behind), working tree clean.

## Mods inventory at HEAD

- `mods/doomgate*`: `mods/doomgate-1.21.1-1.0.0.jar` only (sha256 `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019`)
- `mods/aeroscapes_sable_usefix-1.0.0.jar` sha256 `f1b6abd4243a0d3e16d2a0afc01f4036fb886097798642837c754b788436baef`
- clean-room jar absent (`mods/*clean-room*` no match)
- counts: `mods/*.jar` = 160, `client/mods/*.jar` = 26

## Configs at HEAD

- `config/immersive_portals.json`: `indirectLoadingRadiusCap: 2`, `enableImmPtlChunkLoading: false`, `maxPortalLayer: 2`
- `config/c2me.toml`: `lowMemoryMode = true`
- `defaultconfigs/doomgate-server.toml` absent from worktree and `git ls-tree -r HEAD`; only `defaultconfigs/biolith/general.json` remains

## Checker rerun (`python3 tools/check_mod_compat.py`, exit 0)

| SERVER | 160 | 414 | 305 | 0 | 0 | 0 | 5 | 0 | 31 |
| CLIENT | 169 | 438 | 317 | 0 | 0 | 0 | 5 | 0 | 0 |

No triggered incompatibilities, missing requirements, or required version violations; 5 soft version mismatches only.

## Anomalies

None.
