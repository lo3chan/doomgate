# Review: 78718fb (SJ-P2docs2 license hardening) — PASS with one accuracy flag

Verdict: **APPROVE with a factual correction** (NOTICE premature strip claim). Scope, canonical fidelity, upstream-defect erratum, attribution, and SPDX line all check out; no P2b/P2c WIP swept into the commit. Not legal advice.

## 1. Scope — clean

`git show --stat 78718fb` in `/workspace/smoke/doomgate-sj`:

```
 LICENSE.txt |  4 ----
 NOTICE      | 23 +++++++++++++++++++++++
 README.md   |  6 ++++--
 3 files changed, 27 insertions(+), 6 deletions(-)
```

Only `LICENSE.txt`, `NOTICE`, `README.md`. The P2b/P2c edits present in the working tree are uncommitted and excluded.

## 2. LICENSE.txt fidelity — byte-identical to canonical legal code

Re-fetched `https://creativecommons.org/licenses/by-nc-sa/4.0/legalcode.txt` to `/tmp/opencode/cc-byncsa-legalcode.txt` and compared against `git show 78718fb:LICENSE.txt` (`/tmp/opencode/78718fb-LICENSE.txt`):

- Fetched: **438 lines / 20850 bytes**; commit blob: **438 lines / 20850 bytes**.
- `diff -u` output: **empty** (byte-identical; no diff to quote).
- The 4 removed lines were the 3-line fork erratum + blank separator, so `LICENSE.txt` now starts directly with `Attribution-NonCommercial-ShareAlike 4.0 International`, which also avoids the licensee `CC_FALSE_POSITIVE_REGEX` (`^Attribution-(NonCommercial|NoDerivatives)`) issue flagged in `SJ-LICENSE-REVIEW.md`.

## 3. NOTICE accuracy — erratum sound; changes-made tense premature

`NOTICE` at 78718fb (23 lines) states:

> `Original work: Stargate Journey (c) Povstalec (a.k.a. Woldericz_Junior)`
> `Source: https://github.com/Povstalec/StargateJourney`

Attribution © Povstalec and upstream URL are present; legal-code and deed URLs are correct; `(CC deeds are summaries and have no legal value.)` matches `SJ-FORK-REVIEW.md` §5; §3(a) no-additional-restrictions and non-endorsement statements are present.

**Upstream defect erratum — accurate.** Comparison against `stargate-lab/StargateJourney/LICENSE.txt` (19 lines, deed summary, no SJ addendum):

- Line 5: `Adapt — remix, transform, and build upon the material for any purpose, even commercially.`
- Lines 8–14: `Under the following terms:` lists only `Attribution`, `ShareAlike`, `No additional restrictions` — **the NonCommercial bullet is entirely omitted**, matching the CC BY-SA 4.0 deed rather than BY-NC-SA 4.0.
- Line 1 title and `gradle.properties:35` (`mod_license=Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License`) plus Modrinth `CC-BY-NC-SA-4.0` establish the declared license. NOTICE's "omitted the NonCommercial term and carried BY-SA 'even commercially' wording, contradicting its declared CC BY-NC-SA 4.0 license (gradle.properties, Modrinth metadata)" is supported; "the unmodified canonical CC BY-NC-SA 4.0 legal code, which governs" follows `SJ-FORK-REVIEW.md` §1/§5.

**Flag — premature/incorrect tense in "Changes made (CC BY-NC-SA 4.0 §3(a))":**

> `Names-only reskin ("Doomgate" display names / en_us text), mod ID and Java package rename sgjourney -> doomgate, and content strip (removed extra planet dimensions, mobs, weapons/armor, and ores). Other code, mechanics, and assets remain upstream's.`

At commit 78718fb the committed history is only `c22a414` baseline → `6762aa9` P1 names-only reskin → `76a08b7` P2a modid/package rename → `5429aa1` docs → `ec70417` P2c EMI → `78718fb` docs. **No P2b content-strip commit exists at 78718fb**; the strip is uncommitted working-tree WIP. So "removed ..." describes changes not present in the distributed commit, and directly contradicts the README in the very same commit ("names-only reskin", "All gameplay, code, and assets are original Stargate Journey"; `git show 78718fb:README.md` lines 1, 18–21). CC §3(a) requires indicating *changes actually made*; describing in-flight/intended removals as completed is inaccurate for a released artifact. Fix by either rewording the strip clause as pending/planned (if P2b is not part of this release) or landing/indicating the strip and updating README in the same commit. Non-blocking for license validity, but it is a factual misstatement in the attribution notice.

## 4. README SPDX line and NOTICE pointer — good

- Line 39 of `git show 78718fb:README.md`, in `## License and credit`: `SPDX-License-Identifier: CC-BY-NC-SA-4.0` — exact SPDX ID spelling/case for Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (per SPDX license list).
- Line 20: "`LICENSE.txt` is the canonical CC BY-NC-SA 4.0 legal code; the fork erratum is in `NOTICE` (see below)." Line 41: "this fork's `LICENSE.txt` is the unmodified canonical CC BY-NC-SA 4.0 legal code, which governs the work, and the erratum is recorded in `NOTICE`." NOTICE pointer is present and consistent with the erratum relocation.
- Minor note (non-blocking): the SPDX identifier sits in the License section rather than the first lines of the file; human-readable and valid as a license notice, but top-of-file tool scanners (e.g. REUSE-style header checks) would not detect it.
