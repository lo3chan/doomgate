# Review: rebuilt Doomgate jar SHA record (`38308c1`)

Reviewer: Hy (`hy4.1-flash`), port-0 cross-check of Flash's `SJ-FINAL-REPORT.md`
sha256 update against the jar on disk, `git show 38308c1`, and `doomgate-sj`
HEAD after `git fetch --all`.

**Verdict: PASS — recorded SHA, size, HEAD/date context, and jar contents all verified; no staleness.**

| # | Check | Evidence | Result |
|---|---|---|---|
| 1 | Jar sha256 + size | `/workspace/smoke/doomgate-sj/build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar` recomputed `sha256sum` = `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`; `stat -c %s` = `10237259` (10,237,259 bytes) | PASS — exact match to record |
| 2 | `META-INF/neoforge.mods.toml` | `unzip -p` shows `modId="doomgate"`, `displayName="Doomgate"`, `version="0.6.57-doomgate1"` | PASS |
| 3 | EMI classes | `compat/emi`: 4 `.class` files (`DoomgateEmiCategories$1`, `DoomgateEmiCategories`, `CrystallizingEmiRecipe`, `DoomgateEmiPlugin`) + 1 dir entry; `dev/emi`: 0 entries | PASS |
| 4 | Pruned data | `data/doomgate/dimension/` and `data/doomgate/dimension_type/` are directory entries only (0 files); `data/doomgate/recipe/*.json` = 113 | PASS — dimensions absent/empty, 113 recipes remain (matches ~113 post-strip claim) |
| 5 | `38308c1` scope + text | `git show --stat 38308c1`: only `docs/SJ-FINAL-REPORT.md` (3 insertions, 3 deletions); replaces `PENDING-REBUILD-SHA` (0 hits remain in file) with full `ede41ee6…21fe9` + 10,237,259 bytes, adds final prune HEAD `3084a02`, clean `./gradlew clean build` SUCCESS on 2026-12-26, and updates rows 11 / §7 appendix to the rebuilt jar; supersedes `0145cd4d…` as pre-`c395e1b` | PASS — context accurate (`3084a02` dated 2026-12-26 22:51:46 +0000; commit `38308c1` 22:58:08 +0000; jar entries 22:57) |
| 6 | `doomgate-sj` HEAD currency | `git fetch --all` then `git rev-parse HEAD` and `origin/main` = `3084a02ab33351e27e0ee543a3f8c069659cdd1e`; `git log --oneline 3084a02..HEAD` empty; `git status --porcelain` clean | PASS — no commits since rebuild, jar matches HEAD tree and is not stale |

No regressions or stale claims introduced by `38308c1`.
