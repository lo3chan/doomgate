# Cross-family verification of FINAL-STATE.md (198972c) — Hy (hy4.1-flash)

Verdict: **ACCEPT** — every claim in `docs/FINAL-STATE.md` reproduces independently against read-only `stargate-lab/aeroscapes-server`; no blocking defects, no anomalies.

## 1. Chain and remote HEAD
`git log --format='%h %p %s' -10 origin/main` yields the exact single-parent linear chain claimed, no merges or duplicates:

```
9f620e7 0142f57 [tune] Use-clip fix: camera-derived ray (cam-sync tilt aware)
0142f57 84ae18c [tune] IP indirect radius 2 + C2ME lowMemoryMode + drop orphan clean-room defaultconfig
84ae18c edc9778 [tune] Doomgate fork jar 0.6.57-doomgate1 -> 1.0.0 (ede41ee6 -> d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019)
edc9778 9aed278 [tune] Swap clean-room Doomgate 1.0.0 for SJ fork (doomgate-sj 3084a02, jar ede41ee6)
9aed278 fa1f051 [tune] Use-clip fix: replace ineffective cancel guard with foreign-hit detection (IP portal hits preserved)
fa1f051 2dc4c32 [tune] Harden sable use-clip fix: respect IP pick cancel, fail-safe catch, design dep ranges
2dc4c32 ff96f40 [tune] Add aeroscapes_sable_usefix 1.0.0: client use-clip hook for Sable sublevels (#1406)
ff96f40 df8fbf6 [tune] Runbook §3a: Step 2 body past-tense after repo-applied IP fix
```

`git ls-remote origin HEAD refs/heads/main` and `gh api repos/lo3chan/aeroscapes-server/commits?sha=main` both return `9f620e7e8671aab4b3559bfb4258638045c816e0`; `HEAD == origin/main`, `0 0` ahead/behind, worktree clean.

## 2. Inventory recount (HEAD = 9f620e7)
- `mods/*.jar` = **160** (worktree and `git ls-tree -r HEAD mods`); `client/mods/*.jar` = **26** (both). Matches doc.
- `mods/doomgate*`: only `mods/doomgate-1.21.1-1.0.0.jar`, sha256 `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019`; `git ls-tree -r --name-only HEAD mods | grep doomgate` returns that single path.
- `mods/aeroscapes_sable_usefix-1.0.0.jar` sha256 = `f1b6abd4243a0d3e16d2a0afc01f4036fb886097798642837c754b788436baef`, exact match.
- Clean-room jar absent: `git ls-tree -r --name-only HEAD mods | grep -i clean-room` → no match.

## 3. Configs at HEAD
- `git show HEAD:config/immersive_portals.json`: `maxPortalLayer: 2`, `indirectLoadingRadiusCap: 2`, `enableImmPtlChunkLoading: false`.
- `git show HEAD:config/c2me.toml`: `lowMemoryMode = true`.
- `defaultconfigs/doomgate-server.toml` absent from both worktree and `git ls-tree -r HEAD`; `defaultconfigs/` contains only `biolith/general.json`.

## 4. Checker rerun (`python3 tools/check_mod_compat.py`, exit 0)
```
| SERVER | 160 | 414 | 305 | 0 | 0 | 0 | 5 | 0 | 31 |
| CLIENT | 169 | 438 | 317 | 0 | 0 | 0 | 5 | 0 | 0 |
```
Exact match with the doc; zero incompatibilities, missing requirements, or required version violations on both actual sets, 5 soft version mismatches only.

## 5. Doc scope and cleanliness
- `git show --stat 198972c`: single commit on parent `a7df1ad`, `docs/FINAL-STATE.md` only (46 insertions, 0 deletions).
- `git status --porcelain` empty in both `/workspace/smoke/vanilla-stargate` and `stargate-lab/aeroscapes-server`.

## Non-blocking note
The checker also prints a third, counterfactual row `CLIENT_OLD_SABLE_2_0_7` with `1` incompat triggered (historical Sable 2.0.7/Sodium validation per `tools/check_mod_compat.py:11-12,1518`); the doc quotes only the actual SERVER/CLIENT rows, which is accurate.

## Anomalies
None.
