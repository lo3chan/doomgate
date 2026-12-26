# Final Repo State Inventory

Snapshot: 2026-12-26T23:27:05Z (all three repos `git fetch`ed immediately prior).
Inventory agent: REPO-STATE (Hy4.1). Read-only across repos except this doc.

## 1. Summary

| Repo (remote) | Local HEAD | origin/main | ahead / behind | Porcelain |
|---|---|---|---|---|
| `/workspace/smoke/stargate-lab/aeroscapes-server` (lo3chan/aeroscapes-server) | `3fd0b6edec5b474fd2b9c1a99a3bce7b4e5b8bd6` | `3fd0b6edec5b474fd2b9c1a99a3bce7b4e5b8bd6` | 0 / 0 | clean (0) |
| `/workspace/smoke/doomgate-sj` (lo3chan/doomgate-sj) | `3084a02ab33351e27e0ee543a3f8c069659cdd1e` | `3084a02ab33351e27e0ee543a3f8c069659cdd1e` | 0 / 0 | clean (0) |
| `/workspace/smoke/vanilla-stargate` (lo3chan/doomgate) | `58e536969098bcaa22f8a7ae55e77d52ed5b02a8` | `58c7e8fc7e023eb4667c8c8149495247cff3883c` | 23 / 0 | clean (0) |

No worktree is dirty. `doomgate-sj` known `.port2b_tmp?` builder artifacts are gone (builder cleaned); only ignored Gradle/build/run dirs remain. No sandbox artifacts in tracked/untracked porcelain output anywhere.

## 2. Per-Repo Details

### aeroscapes-server
- HEAD: `3fd0b6e` `[tune] Docs: Sable in mods/ vs Sodium in client/mods/ path fix (§3)` (2026-12-26 23:26:00Z, age ~33s at snapshot)
- origin/main: identical, 0 ahead / 0 behind, clean.
- Last 5 commits:
  1. `3fd0b6e` `[tune] Docs: Sable in mods/ vs Sodium in client/mods/ path fix (§3)`
  2. `3045a71` `[tune] Docs: paired Sable 2.0.7/Sodium 0.8.15 prose refresh (checker note + runbook §3)`
  3. `3e52904` `[tune] Sable 2.0.6->2.0.7 (hot-patched priority1500) + Sodium 0.8.15 client (nested contraption render fix, Simulated#1452/Sable#1707)`
  4. `390e399` `[tune] Ship EntityCulling whitelist to clients via host-pack client/config`
  5. `beff7b8` `[tune] EntityCulling: render-whitelist Create contraptions (nested ship visuals)`

### doomgate-sj
- HEAD: `3084a02` `[port-4] Prune orphaned naquadah/trinium/planet assets + dead lang keys (post-strip cleanup)` (2026-12-26 22:51:46Z, ~35 min old)
- origin/main: identical, 0 ahead / 0 behind, clean. `.port2b_tmp*` absent; ignored `.gradle/`, `build/`, `run/` only.
- Last 5 commits:
  1. `3084a02` `[port-4] Prune orphaned naquadah/trinium/planet assets + dead lang keys (post-strip cleanup)`
  2. `9a4736d` `[port-3] Rename iris items to material names (zanite/brass/andesite_alloy/thallasium)`
  3. `80187df` `[port-2b-fix] matter_projector: brass_ingot -> andesite_alloy per SJ-BALANCE §3.4`
  4. `d68b363` `[port-2d] README finalize post-P2b: resolve 7 PENDING-VERIFY markers`
  5. `c395e1b` `[port-2b-fix] Scrub sgjourney: namespace from structure NBT palettes`

### vanilla-stargate (lo3chan/doomgate)
- HEAD (at snapshot): `58e5369` `[docs][muse-ember] Review live deploy checklist e0f6fe4` (2026-12-26 23:26:44Z, age ~21s)
- origin/main: `58c7e8f` `[docs] Add MIT LICENSE (clean-room Doomgate)`
- 23 ahead / 0 behind; clean working tree.
- Last 5 commits:
  1. `58e5369` `[docs][muse-ember] Review live deploy checklist e0f6fe4`
  2. `39fbc1f` `[tune][hy4.1-flash] Review runbook/checker prose refresh 3045a71`
  3. `e0f6fe4` `[docs] Live deploy checklist: repo -> container sync + restart verification`
  4. `ecf5019` `[tune][hy4.1-flash] Review client config delivery 390e399`
  5. `15187e8` `[tune][deepseek-flash] Review Sable 2.0.7 + Sodium 0.8.15 swap 3e52904`
- **Moving target / other agents active:** during this inventory HEAD advanced from `39fbc1f` (23:25:22Z) to `58e5369` (23:26:44Z) when `[muse-ember]` committed. Multiple review commits from `[hy4.1-flash]`, `[muse-ember]`, `[deepseek-flash]` landed within the last 10 minutes; another agent may still be mid-commit. Re-snapshot `git log origin/main..HEAD --oneline` immediately before orchestrator batch push. All pending subjects are legitimate docs/review/port-0/tune work; `[review]`-style subjects are fine.

## 3. Vanilla Pending Push List (`git log origin/main..HEAD --oneline`, 23 commits)

1. `58e5369` `[docs][muse-ember] Review live deploy checklist e0f6fe4`
2. `39fbc1f` `[tune][hy4.1-flash] Review runbook/checker prose refresh 3045a71`
3. `e0f6fe4` `[docs] Live deploy checklist: repo -> container sync + restart verification`
4. `ecf5019` `[tune][hy4.1-flash] Review client config delivery 390e399`
5. `15187e8` `[tune][deepseek-flash] Review Sable 2.0.7 + Sodium 0.8.15 swap 3e52904`
6. `3a2aac0` `[tune][hy4.1-flash] Review EntityCulling whitelist fix beff7b8`
7. `988c029` `[tune][deepseek-flash] Flywheel/splitting config toggles for nested contraption rendering`
8. `49ba902` `[tune][deepseek-flash] Sable 2.0.7 + Sodium remedy prep: patch applicability + version pairing`
9. `8ba955f` `[tune][hy4.1-flash] Local client-stack analysis: nested contraption rendering`
10. `3467996` `[port-0][hy4.1-flash] Verify rebuilt jar sha record 38308c1`
11. `38308c1` `[port-0][deepseek-flash] Record rebuilt Doomgate jar sha256 at HEAD 3084a02`
12. `7dac427` `[tune][muse-ember] Static analysis: Sable nested contraption rendering pose paths`
13. `0e26c9a` `[tune][deepseek-flash] Upstream issue mining: nested contraption rendering on Sable ships`
14. `6be0925` `[tune][hy4.1-flash] Local C2ME x Aeronautics/Sable evidence from pack logs+configs`
15. `8b600f4` `[tune][deepseek-flash] C2ME-neoforge upstream issue search re Aeronautics/Sable`
16. `0ab2787` `[port-0][deepseek-flash] Fix USER-SMOKE config section path + settings output format`
17. `281c173` `[port-0][hy4.1-flash] Verify USER-SMOKE corrections 79da1ff`
18. `66095df` `[tune][muse-ember] Aeronautics/Sable upstream issue search re C2ME`
19. `d479eb9` `[port-0][deepseek-flash] Correct final-report fills per accuracy review (crit18, counts, jar sha pending)`
20. `79da1ff` `[port-0][deepseek-flash] Fix USER-SMOKE false-fail traps (8-chevron, disconnect side, creative break)`
21. `d5b279f` `[port-0][muse-ember] Final accuracy review of SJ-FINAL-REPORT fills`
22. `df23f30` `[port-0][muse-ember] Review user smoke checklist f059750`
23. `2a231be` `[port-0][hy4.1-flash] Review MIT LICENSE addition 58c7e8f`

Count: **23**. (Was 22 at 23:25:22Z before `58e5369` landed.)

## 4. LFS Spot-Checks

### aeroscapes-server: 202 LFS-tracked files; ALL 202 materialized and sha256 == LFS oid (0 missing, 0 pointer mismatches)
- `mods/doomgate-1.21.1-1.0.0.jar`: oid `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69`, actual sha256 `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69`, 316518 bytes — MATCH (clean-room 1.0.0, same size as GitHub release asset).
- `mods/sable-neoforge-1.21.1-2.0.7.jar`: oid `3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`, actual sha256 identical, 13035749 bytes — MATCH (patched 2.0.7).
- `client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar`: oid `2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a`, actual sha256 identical, 1298426 bytes — MATCH.
- Full sweep of `git lfs ls-files --long`: 202/202 files present on disk with byte-for-byte sha256 equal to recorded LFS oid; no text-pointer-left-behind files. Deploy-safe.

### doomgate-sj
- `git lfs ls-files | wc -l` = **0** (no LFS objects; plain git repo). No pointer-vs-materialized risk.

## 5. Releases
- `gh release view v1.0.0 --repo lo3chan/doomgate`: `Doomgate v1.0.0`, tag `v1.0.0`, published 2026-12-26T15:36:17Z, 1 asset: `doomgate-1.21.1-1.0.0.jar` (316518 bytes, 1 download).
- `gh api repos/lo3chan/doomgate-sj/releases`: 0 releases (empty, as expected).

## 6. Verdict / Worst Issue
- **Worst issue:** vanilla-stargate has 23 unpushed commits and is a moving target — `[muse-ember]` committed `58e5369` mid-inventory, so another agent is actively committing; orchestrator must re-snapshot before batch push (or push only after all agents finish).
- LFS: no issues (202/202 match, 0 in doomgate-sj). Dirty trees: none. Releases: as expected.
