# JAR-DRIFT Closeout Recheck (mechanical)

Date: 2026-12-26 · Re-verifier: JAR-DRIFT (DeepSeek Flash) · Read-only checks.

| Check | Expected | Observed | Verdict |
|---|---|---|---|
| doomgate-sj HEAD | 3084a02 (prune) | `3084a02ab33351e27e0ee543a3f8c069659cdd1e` — `[port-4] Prune orphaned naquadah/trinium/planet assets + dead lang keys (post-strip cleanup)` 2026-12-26T22:51:46Z | PASS |
| origin sync | 0/0 | `git rev-list --left-right --count HEAD...origin/main` = `0 0` | PASS |
| worktree status | clean | `git status --porcelain` empty | PASS |
| jar sha256 | ede41ee6…a55321fe9 | `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` `build/libs/doomgate-1.21.1-0.6.57-doomgate1.jar` | PASS |
| jar size | 10,237,259 | 10,237,259 bytes | PASS |
| timestamps | post-commit | all 3479 entries 12-26-2026 22:57 (commit 22:51:46Z) | PASS |
| mods.toml version | 0.6.57-doomgate1 | `META-INF/neoforge.mods.toml`: `modId="doomgate"`, `version="0.6.57-doomgate1"` | PASS |
| clean-room jar | a919d4ba… unchanged | `/workspace/smoke/stargate-lab/aeroscapes-server/mods/doomgate-1.21.1-1.0.0.jar` = `a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69` | PASS |

Verdict: no jar drift. HEAD matches 3084a02, jar matches expected sha and size, built from HEAD (post-commit timestamps + version 0.6.57-doomgate1), clean-room jar unchanged.
