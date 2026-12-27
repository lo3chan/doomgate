# Cross-family verification of AERO-CONFIG commit 0142f57 — Hy (hy4.1-flash)

Verdict: **ACCEPT** — scope, values, orphan removal, boot evidence and mirror restoration all check out; no blocking defect.

## 1. Commit scope and remote
- `git -C aeroscapes-server show --stat 0142f57`: exactly 3 files — `config/c2me.toml` (1+/1-), `config/immersive_portals.json` (1+/1-), `defaultconfigs/doomgate-server.toml` deleted (23 lines); 2 insertions(+), 25 deletions(-). Parent `0142f57^` = `84ae18cf7d2c29f82fda768a17799f47d1bba1f6` as claimed.
- `gh api repos/lo3chan/aeroscapes-server/commits?sha=main --jq '.[0].sha'` → `0142f57b725cb09e5713a678413e8551b36181b0`; `gh api repos/lo3chan/aeroscapes-server/compare/0142f57...main` → `status: identical, ahead_by: 0, behind_by: 0`. Remote main head == 0142f57 (descendant-or-equal holds).

## 2. Values at HEAD (full `git diff 0142f57^..0142f57` audited)
- `config/immersive_portals.json:35` = `"indirectLoadingRadiusCap": 2` (was 4). All other keys intact: `maxPortalLayer` 2 (line 3), `serverSideNormalChunkLoading` true (line 43), `enableImmPtlChunkLoading` false (line 47); `dimStackPreset` absent (0 matches).
- `config/c2me.toml:181` = `lowMemoryMode = true` (was `"default"`, which evaluates false per `(Default: false)` comment line 176). `asyncSerialization = "default"` (line 123) and `useLegacyScheduling = "default"` (line 175, evaluates false so lowMemoryMode is effective) unchanged. Diff for both files contains only those two single-line edits plus the 23-line deletion.

## 3. Orphan removal and fork config registration
- `git -C aeroscapes-server ls-tree 0142f57 defaultconfigs/` → only `040000 tree ... defaultconfigs/biolith`; no `defaultconfigs/doomgate-server.toml` at HEAD.
- Spot-check of fork source confirms `FORK-SWAP-REVIEW.md:28`: `doomgate-sj/src/main/java/io/github/lo3chan/doomgate/StargateJourney.java:158-159` registers only `ModConfig.Type.CLIENT` (`doomgate-client.toml`) and `ModConfig.Type.COMMON` (`doomgate-common.toml`); `StargateJourneyConfig.java:15,82` builds `COMMON_CONFIG`. Zero `ModConfig.Type.SERVER` or `doomgate-server` references in fork Java sources. No other doomgate defaultconfig needed; mirror generated `config/doomgate-common.toml` (31774 bytes, `disable_energy_requirements = true`).

## 4. Boot evidence (`/tmp/opencode/aero-boot/boot-config-tune.log`)
- Builder booted a temporary copy `/tmp/opencode/aero-boot-tune-own` (since removed) with tuned config; `/tmp/opencode/aero-boot` itself stayed untouched baseline.
- `Done (9.008s)! For help, type "help"` (line 2668), `iPortal Config Applied` (line 1027), `Config chunkSystem.lowMemoryMode changed from false to true` (line 867), `Space Locations registered` (line 2705), `FATAL` count 0.
- Normalized ERROR diff vs `boot-fork-swap.log`: both have 7 unique ERROR signatures; renormalizing the boot-root path (`/tmp/opencode/aero-boot` vs `/tmp/opencode/aero-boot-tune-own`) yields **empty diff / 7-of-7 identical** (raw diff shows only 2 `Mods Optimizer` lines with the game-dir path; remaining 5 are RuntimeDistCleaner DISTXFORM notices, plus TagLoader/e4mc pre-existing baseline signatures). No new ERRORs.
- `doomgate (version 1.0.0 -> 0.6.57-doomgate1)` at line 1545 (`CommonHooks/WP`, world mod-list delta): **non-blocking, not a bad jar at boot**. `boot-config-tune.log` line 207 and 341 show `doomgate | 0.6.57-doomgate1` and `Found mod file "doomgate-1.21.1-0.6.57-doomgate1.jar"`; mirror jar sha256 = `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` (fork jar). The parallel `boot-release100.log` at 02:10 ran the 1.0.0 clean-room jar (`doomgate (version 0.6.57-doomgate1 -> 1.0.0)`) and wrote 1.0.0 into `aeroscapes_world` mod list; when the fork jar was restored at 02:13, the next boot emitted the reverse warning — identical to line 1540 in `boot-fork-swap.log`.

## 5. Mirror restoration (builder claim verified)
- `/tmp/opencode/aero-boot/config/immersive_portals.json:35` = `"indirectLoadingRadiusCap": 4`, `/tmp/opencode/aero-boot/config/c2me.toml:219` = `lowMemoryMode = "default"`; `diff` vs `/tmp/opencode/aero-boot/pre-tune-backup/config/{immersive_portals.json,c2me.toml}` is **empty**. Mirror baseline restored as claimed.

## Worst issue (non-blocking)
- Local boot mirror `/tmp/opencode/aero-boot` still carries stale clean-room orphan files `config/doomgate-server.toml` (617 B) and `defaultconfigs/doomgate-server.toml` (951 B), and its IP config baseline is `maxPortalLayer: 5` / `enableImmPtlChunkLoading: true` vs repo HEAD's `2` / `false`. Neither affects the commit (fork never reads doomgate-server.toml; repo HEAD files and tuned-boot log verify the commit directly), but a fresh sync from repo to mirror would exercise HEAD's stricter IP keys.
