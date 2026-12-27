# SJ-FINAL-REPORT superseded hash-tag verification (Flash)

Commit: `8cb0d92` (`8cb0d92dff07a4beb2e48ca6f889083001d5a1a1`) — "[port-0][muse-ember] Tag historical 0.6.57 jar rows as superseded by 1.0.0".

Verdict: **PASS** — historical 0.6.57 hashes are correctly labeled superseded; hashes intact; scope is exactly the two historical rows; new hash prefix matches the 1.0.0 release jar.

## Diff scope
- `git show --stat 8cb0d92`: 1 file changed, `docs/SJ-FINAL-REPORT.md`, 2 insertions / 2 deletions; 2 hunks (line 94 and line 221 only, no other rows altered).
- Line 94 (table row 11): old `sha256 ede41ee6…21fe9` kept unchanged; appended `— SUPERSEDED (0.6.57-doomgate1 jar) by 1.0.0 jar d334ae20… at e64dfd2; historical record`.
- Line 221 (final state note): old full SHA-256 `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` kept unchanged; appended the same `— SUPERSEDED ... d334ae20… at e64dfd2; historical record`.

## Hash greps (all `ede41ee6` occurrences at HEAD, python-recomputed)
| Line | Old hash token | Nearest superseded label | Span distance | Origin |
|---|---|---|---|---|
| 34 | `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` | preceding `Superseded:` (mixed case) | 50 chars | pre-existing from `9e9146a`, not touched here |
| 94 | `ede41ee6…21fe9` | following `SUPERSEDED` | 3 chars | added by `8cb0d92` |
| 221 | `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` | following `SUPERSEDED` | 4 chars | added by `8cb0d92` |

All 3 occurrences are tied to a superseded label within ≤50 chars (the two commit-changed rows within 3/4 chars). Line 34 was not part of `8cb0d92`; it is already explicitly framed as the superseded pre-release jar from `edc9778`.

## New SHA consistency
- Cited new prefix `d334ae20…` occurs 3× (lines 34, 94, 221), matching the 1.0.0 jar SHA-256 `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019` recorded in `FORK-RELEASE-REVIEW.md` §2/§6.
- Full old SHA-256 on line 221 remains byte-identical before/after (`ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9`).
