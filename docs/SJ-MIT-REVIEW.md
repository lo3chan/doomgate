# Review: MIT LICENSE addition `58c7e8f` (clean-room Doomgate)

**Verdict: APPROVE — no blockers.** MIT text fidelity, in-repo license claims, GitHub license detection, and commit scope all check out. Not legal advice.

## 1. `LICENSE` text fidelity

Canonical source fetched to `/tmp/opencode/osi-mit.html` from `https://opensource.org/license/mit` (`SPDX short identifier: MIT`), with the `<div id="separator">` + `<div id="LicenseText">` body extracted to `/tmp/opencode/osi-mit-canonical.txt`; `git show 58c7e8f:LICENSE` saved to `/tmp/opencode/58c7e8f-LICENSE.txt`. Cross-checked against the SPDX license-list text (`spdx/license-list-data/main/text/MIT.txt`) and GitHub's choosealicense MIT template.

- Copyright line: `Copyright (c) 2026 lo3chan` (only difference from canonical placeholder `Copyright <YEAR> <COPYRIGHT HOLDER>`).
- Body (3 paragraphs, from `Permission is hereby granted...` through `...DEALINGS IN THE SOFTWARE.`): **word-for-word identical** to the canonical MIT body after whitespace normalization; diff vs OSI is line-wrapping only (21 lines with ~72-col wrapping vs OSI's 3 single-line paragraphs). Normalized body is an **exact match** to both `spdx-MIT.txt` (1020/1020 chars) and `choosealicense-MIT.txt`.
- **Straight-quotes claim: verified with a nuance.** The committed body uses straight ASCII `"Software"` and `"AS IS"` (4 quote marks total, no curly/typographic quotes, no smart dashes, no non-ASCII characters). OSI's webpage HTML renders those as curly `“Software”` and `“AS IS”` (U+201C/U+201D), whereas the SPDX and choosealicense canonical MIT texts use straight ASCII quotes — so the file matches the canonical SPDX/GitHub MIT text, differing from the OSI HTML rendering only in typographic quote style. No substantive wording change.

Total file: 21 lines, LF endings, no trailing whitespace, ends with newline.

## 2. Claim consistency

- `README.md:118` (under `## License` at `:116`): `**MIT** (\`mod_license=MIT\` in \`gradle.properties\`; \`license="MIT"\` in \`META-INF/neoforge.mods.toml\`).`
- `gradle.properties:33`: `mod_license=MIT`
- `src/main/resources/META-INF/neoforge.mods.toml:3`: `license="MIT"`
- `docs/RELEASE.md:10`: `| License | **MIT** (\`gradle.properties:33\`, \`neoforge.mods.toml:3\`) |`; `docs/RELEASE.md:326`: `MIT. Clean-room implementation; credits to Stargate Journey (Povstalec), Immersive Portals (qouteall / iPortalTeam), and the Instant Teleport addon idea for inspiration only.`
- `LICENSE` now resolves the previously noted missing-file housekeeping item. **All active license claims are MIT and mutually consistent.**

No repo file claims a conflicting mod license. `gradlew:6-18` and `gradlew.bat:4-16` carry the Gradle wrapper's standard Apache-2.0 header (`SPDX-License-Identifier: Apache-2.0`), which covers the wrapper script itself, not the mod. `docs/SJ-*` analysis docs discuss the **separate** `doomgate-sj` fork's CC BY-NC-SA 4.0 obligations and explicitly state that `vanilla-stargate` is MIT and that no SJ-derived material may be relicensed to MIT; `docs/SJ-FORK-NOTES.md:31` says "`vanilla-stargate` is MIT (`mod_license=MIT`, `neoforge.mods.toml` `license=\"MIT\"`, README §License)". The clean-room `README.md` License section makes no CC claim and does not conflate the two repos — wording is sane.

## 3. Push state

- `gh api /repos/lo3chan/doomgate/license` → `{"key":"mit","name":"MIT License","spdx_id":"MIT"}` (GitHub detects MIT; note bare `doomgate/license` 404s — correct endpoint is `repos/lo3chan/doomgate/license`).
- `gh api /repos/lo3chan/doomgate` → `license.spdx_id = MIT`, `default_branch = main`, `pushed_at = 2026-12-26T22:26:26Z`; remote `main` HEAD = `58c7e8fc7e023eb4667c8c8149495247cff3883c` (`[docs] Add MIT LICENSE (clean-room Doomgate)`).
- `git fetch --all --prune` + `git merge-base --is-ancestor 58c7e8f origin/main` → true; `origin/main` contains `58c7e8f` at tip.

## 4. Scope

`git show --stat 58c7e8f` = `LICENSE | 21 +++++++++++++++++++++`, 1 file changed, 21 insertions, 0 deletions. No source/asset/docs swept in. The ff push also carried the earlier local commit `7a4a12b` (`[port-3][hy4.1-flash] Review iris renames 9a4736d`) — expected per builder's push plan, not an accident of this commit.

## Worst issue

Non-blocking documentation staleness: `docs/REVIEW-wave2.md:44` still says "`mods.toml` declares `license=\"MIT\"` but there is no `LICENSE` file in the repo (minor housekeeping)". It is a historical Wave-2 review snapshot, not an active license claim, so it does not conflict with the shipped `LICENSE`; optionally annotate it as resolved by `58c7e8f`. Secondary nit: OSI's HTML uses curly quotes while the file (and SPDX/choosealicense canonical text) uses straight ASCII quotes — cosmetic only, no legal-text difference.
