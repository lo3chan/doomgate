# Review: Fork Jar Drift Check (`e4cfda6`)

Reviewer: Muse Ember (cross-family; original checker DeepSeek Flash), independent recompute on 2026-12-26. Scope: `docs/JAR-DRIFT-CHECK.md` as committed in `e4cfda6a2714971299561c858015c162dd0a536b`.

**Verdict: PASS — no jar drift confirmed; no overclaim found.**

| # | Check | Independent recompute | Result |
|---|---|---|---|
| 1 | doomgate-sj HEAD + sync | `git fetch origin`; `HEAD` = `origin/main` = `3084a02ab33351e27e0ee543a3f8c069659cdd1e` (`2026-12-26T22:51:46Z`, prune commit); `rev-list --left-right --count HEAD...origin/main` = `0 0`; `ls-remote origin HEAD` agrees; `status --porcelain` empty | PASS |
| 2 | Fork jar sha256 / size / name | `build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar`: `sha256sum` = `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`; `stat` = `10237259` bytes — exact match to doc | PASS |
| 3 | mods.toml version | `unzip -p … META-INF/neoforge.mods.toml \| grep version`: `modId="doomgate"`, `version="0.6.57-doomgate1"` | PASS |
| 4 | Entry timestamps | All 3479 entries `12-26-2026 22:57`, i.e. after commit `22:51:46Z` — consistent with doc (minute resolution; corroborated by sha matching the rebuild record in `SJ-SHA-REVIEW.md`) | PASS |
| 5 | Clean-room jar unchanged | `/workspace/smoke/stargate-lab/aeroscapes-server/mods/doomgate-1.21.1-1.0.0.jar`: `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69`, 316518 bytes — matches doc and `SJ-SHA-REVIEW`/repo-state records | PASS |
| 6 | Doc commit scope | `git show --name-status e4cfda6`: only `A docs/JAR-DRIFT-CHECK.md` (16 insertions); worktree file hash equals committed blob (`ef53e886…759a`) | PASS |
| 7 | Vanilla HEAD drift | `e4cfda6` was vanilla HEAD at check time and remained HEAD at review recompute. Later review-only commits advancing vanilla HEAD do not affect this verdict — the check is point-in-time on doomgate-sj HEAD/jar, which are unchanged. Acceptable, not drift. | PASS |

No discrepancies: every expected value in `JAR-DRIFT-CHECK.md` reproduced exactly. The doc's "built from HEAD" inference is adequately supported by the post-commit timestamps plus sha equality with the recorded rebuild sha.
