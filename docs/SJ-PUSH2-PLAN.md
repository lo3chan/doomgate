# SJ-PUSH2-PLAN — vanilla-stargate final closeout inventory

Author: `SJ-PREP6` (DeepSeek Flash) · Read-only inventory except this file · 2026-12-26 UTC.
Repo: `/workspace/smoke/vanilla-stargate` → `https://github.com/lo3chan/doomgate` (`origin`).
Pair repo: `/workspace/smoke/doomgate-sj` → `https://github.com/lo3chan/doomgate-sj`.

## 1. Sync + ahead/behind

- `git fetch origin` (main only): `origin/main` = **`2623766f076cc133d89916a35df4603c6799db31`**
  (`[port-final] Fill SJ-FINAL-REPORT post-P2b verification (SJ-FINAL gates)`). `gh api` matches.
- `git rev-list --left-right --count origin/main...HEAD` before this plan commit: **`0 3`** (0 behind, 3 ahead).
- Ahead commits since `2623766` (`git log origin/main..HEAD`):

| # | Hash | Subject | Added file |
|---|---|---|---|
| 1 | `cce4f3a` | `[port-0][deepseek-flash] Map iris entry renames (naquadah_iris -> doomgate_iris)` | `docs/SJ-IRIS-RENAME.md` |
| 2 | `b33150c` | `[port-0][deepseek-flash] Add remote post-push verification (SJ-REMOTE-VERIFY)` | `docs/SJ-REMOTE-VERIFY.md` |
| 3 | `26de3c6` | `[port-2b][hy4.1-flash] Review matter_projector ingredient fix 80187df` | `docs/SJ-MATTER-REVIEW.md` |

Note: the expected ~15-commit batch was already pushed in the FINAL push (`2623766` is
the tip; SJ-FINAL-VERIFY corrections/reviews/README/EMI work are ancestors of `2623766`).
Only these 3 docs commits are unpushed. This plan commit adds one more (see §6).
No `docs/SJ-SMOKE-CHECKLIST*` exists in the working tree or ahead list (searched `docs/`).

## 2. Dirty worktree (left untouched, not staged/committed)

- ` M docs/SJ-BALANCE.md` — 1-line fix in §3 item 5: `25 crystal_base + 500 mB? (2,500 mB water)`
  → `25 crystal_base + 2,500 mB water` (FINAL residual noted in SJ-REMOTE-VERIFY.md).
- `?? docs/doomgate-ring.png` — 129,548 bytes (`git check-ignore` does not ignore it).
- `?? tools/render_ring_diagram.py` — 7,904 bytes.

Per instructions these residuals are **not** cleaned, stashed, or committed by SJ-PREP6;
orchestrator should decide whether to commit them in the closeout push.

## 3. Divergence risk

- Remote new commits since last fetch: **none**. `git log 2623766..origin/main` empty;
  `gh api repos/lo3chan/doomgate/branches/main` = `2623766f076c…`.
- Ahead/remote file overlap: **none** (remote advanced 0 commits). Fast-forward push possible.
- Pair repo `doomgate-sj`: remote `main` = **`80187df1e0bf62d843dcae72193f897fc8513686`**
  (`[port-2b-fix] matter_projector: brass_ingot -> andesite_alloy per SJ-BALANCE §3.4`),
  local HEAD same, 0 ahead/0 behind locally. **But** local worktree has 27 dirty paths
  (modified `CommonIrisConfig.java`, `ItemInit.java`, `TabInit.java`, `StargateIrisItem.java`,
  lang/model/recipe/tag JSON — the iris rename executor WIP). The planned iris executor
  push has NOT landed yet; wait for it before final verification.

## 4. LFS / binary check

- No root `.gitattributes` in vanilla-stargate (no `filter=lfs` anywhere; `git check-attr`
  returns nothing for `docs/doomgate-ring.png`).
- `docs/doomgate-ring.png` is currently **untracked**, not in `git ls-tree HEAD docs/`; if
  committed it would be a normal 129,548-byte blob (~127 KiB) — fine without LFS.
- All tracked `docs/*.md` are plain text blobs ≤ 46 KB; no LFS needed.

## 5. Recommended closeout sequence

1. **Wait for iris executor push on `doomgate-sj`**: confirm the WIP iris-rename changes
   are committed and `git fetch origin` shows `doomgate-sj` remote `main` advanced past
   `80187df`; verify gh api head equals local `HEAD` and worktree clean/expected.
2. **Fetch vanilla-stargate**: `git -C vanilla-stargate fetch origin`; if remote `main`
   moved, **rebase** local ahead commits onto `origin/main` (or ff-merge if clean); resolve
   any overlap (currently none). Decide dirty residuals (`SJ-BALANCE.md`,
   `doomgate-ring.png`, `render_ring_diagram.py`) — commit separately or leave.
3. **Push vanilla `main`**: `git -C vanilla-stargate push origin main` (fast-forward, no
   force). This pushes `cce4f3a`, `b33150c`, `26de3c6`, plus this `SJ-PUSH2-PLAN.md` commit
   and any accepted residual commits.
4. **Verify remote heads**: `gh api repos/lo3chan/doomgate/branches/main --jq .commit.sha`
   and `gh api repos/lo3chan/doomgate-sj/branches/main --jq .commit.sha`; both must equal
   local `git rev-parse HEAD` of the respective repos; confirm `origin/main..HEAD` empty.
5. **Final user report**: include ahead counts before/after (vanilla: 4 docs commits
   including this plan commit; doomgate-sj: iris executor commit(s)), both remote `main`
   SHA + subject/timestamps, dirty/residual status, and confirmation no tags created.

## 6. Self-reference

This file is committed on `vanilla-stargate` `main` as part of the unpushed stack, so the
ahead count after its commit is **4** (the 3 listed in §1 + this plan commit). The
push in §5 step 3 then clears all 4 to 0 ahead.
