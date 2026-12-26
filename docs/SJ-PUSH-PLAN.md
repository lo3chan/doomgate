# Doomgate-SJ — Final Push Plan

Author: `SJ-PREP3` (DeepSeek Flash) · Prep only, no pushes/tags · Read-only snapshot of `/workspace/smoke/doomgate-sj` at 2026-12-26.

Repo: `https://github.com/lo3chan/doomgate-sj` (note: `vanilla-stargate` origin is `lo3chan/doomgate`, different repo).

## 1. Current state (doomgate-sj)

- HEAD: `78718fb6faf13b9888437bef012a31643b1edffe` — `[port-2d] Harden license files: pure canonical CC BY-NC-SA legal code, erratum to NOTICE, SPDX line`
- `origin/main` (after fetch): `76a08b7abd34910e7ecf52acd81521ed44d29f6d` — `[port-2a] Rename modid/package sgjourney->doomgate`
- Ahead by **3**, behind by **0** (`git rev-list --left-right --count origin/main...HEAD` → `0 3`). Clean fast-forward, no divergence, no force push needed.
- Ahead commits since last push (`git log origin/main..HEAD`):
  1. `5429aa1` `[port-2d] Docs: canonical CC BY-NC-SA legal code (fix defective deed), README modid doomgate`
  2. `ec70417` `[port-2c] EMI plugin for crystallizing recipes (EmiEntrypoint, compileOnly EMI)`
  3. `78718fb` `[port-2d] Harden license files: pure canonical CC BY-NC-SA legal code, erratum to NOTICE, SPDX line`
- Dirty worktree snapshot: **1228** paths via `git status --porcelain | wc -l` (1041 `D`, 186 `M`, 1 `??` `.port2b_tmp/` scripts dir). This is the uncommitted **P2b strip+rebalance WIP** (plus `.port2b_tmp/` helper scripts). **Excluded from the commit list above**; it will become a new P2b commit when it lands. Snapshot only — P2b strip executor edits this tree in parallel, so counts will change.
- Note: `build/libs/` contains stale `sgjourney-*` and `doomgate-*` jars, untracked/ignored.

## 2. Pending-landing commits before push

| Item | State | Action |
|---|---|---|
| P2b strip+rebalance | **Uncommitted WIP** (see §1) | Strip executor commits; do not include in current 3-commit plan until it lands |
| P2c EMI (`ec70417`) | ✓ committed locally | In ahead list |
| P2docs (`5429aa1`), P2docs2 (`78718fb`) | ✓ committed locally | In ahead list |

### Push order (after P2b lands and is committed)

1. **Build + boot gates** — execute steps 1–2 of the `SJ-FINAL-VERIFY.md` plan (clean tree; refresh `build/libs` so no stale `sgjourney-*` artifacts are referenced):
   - Step 1 build gate: `./gradlew build` (compile + tests + jar) exits 0; confirm no leftover `sgjourney` modid/jar in fresh output.
   - Step 2 boot/GameTest gate: server boot + GameTests per `SJ-GAMETESTS.md` (no recipe/loot/tag parse errors for stripped content, modid `doomgate` loads). *(Prep note: `docs/SJ-FINAL-VERIFY.md` was not present in `/workspace/smoke/vanilla-stargate/docs` at prep time; follow it when the orchestrator publishes/points to it.)*
   - Do not push if either gate fails.
2. **Push main**: `git push origin main` (fast-forward from `76a08b7` to new HEAD including P2b + P2c + docs). Never force-push.
3. **Verify remote**:
   - `gh api repos/lo3chan/doomgate-sj/commits/main --jq .sha` (or `gh api repos/lo3chan/doomgate-sj/git/ref/heads/main`) must equal pushed HEAD sha.
   - `gh api repos/lo3chan/doomgate-sj/license` — record expected `license.spdx_id` / detection: per `SJ-LICENSE-REVIEW.md` and `SJ-LICENSE-REVIEW2.md`, GitHub licensee excludes NC/ND CC licenses from its catalog (and canonical `LICENSE.txt` now starts with `Attribution-NonCommercial-ShareAlike 4.0 International`, avoiding the old false-positive regex), so **expected result is `Other` (NOASSERTION)**, not `CC-BY-NC-SA-4.0`. If GitHub happens to detect `CC-BY-NC-SA-4.0`, also record as acceptable. Must NOT report a permissive license (MIT/Apache/etc.). Record actual `license.key`/`spdx_id`.

## 3. LFS and push size

- **LFS verdict: NO.** `.gitattributes` has no `filter=lfs` lines (only eol=lf rules for `src/generated/**`). `git lfs ls-files` → **0** files; no tracked `.jar`/binary assets via LFS. Only tracked jar is `gradle/wrapper/gradle-wrapper.jar` (normal git blob, expected).
- Build artifacts: not committed — `build` is in `.gitignore`; `build/libs/*.jar` untracked ✓.
- Push size estimate:
  - Existing 3 ahead commits (`76a08b7..HEAD`): 8 files, +740 / −19 (~`LICENSE.txt` 443 lines dominates; small).
  - Pending P2b WIP (uncommitted at snapshot): ~1227 files, +1884 / −34052 → roughly tens of MB uncompressed at most, likely <1–2 MB packed (mostly deletions of JSON/Java/assets); no large binaries added. Check `git diff --stat` and newly added files (e.g. textures) before pushing.

## 4. Post-push checklist

- [ ] `gh api repos/lo3chan/doomgate-sj/commits/main` head sha == pushed local HEAD sha.
- [ ] `gh api repos/lo3chan/doomgate-sj/license` recorded (`Other` expected; not a permissive SPDX).
- [ ] `git status` clean; `git log origin/main..HEAD` empty.
- [ ] **README counts final recount**: README currently carries rename/strip-related counts (blocks/items/lang/modid mentions) written before P2b content strip; re-run the count greps / registry surface recount against post-P2b tree (per `REVIEW-final.md` → strip scope) and amend README counts in a follow-up docs commit if they drifted; also revisit NOTICE "changes made" tense (already indicates strip in 78718fb — ensure accurate once P2b lands).
- [ ] **Release/tag: none in this plan.** No version tag planned until the user decides. Optional `v0.1.0-doomgate` tag after final verify — **DO NOT create or push any tag without explicit orchestrator go.** (Version bump in `gradle.properties` + `neoforge.mods.toml` is a separate user decision.)
- [ ] No push to any repo other than `doomgate-sj` (`origin`); `vanilla-stargate` push not requested.

## 5. Rollback

- Pre-push `origin/main` sha to restore if needed: **`76a08b7abd34910e7ecf52acd81521ed44d29f6d`**.
- If bad push (fast-forward, so normal rollback): `git push --force-with-lease origin 76a08b7abd34910e7ecf52acd81521ed44d29f6d:main` only on orchestrator approval (or `git revert` of P2b commit preferred to preserve history). No tags exist to delete.
