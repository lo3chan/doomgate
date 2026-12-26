# Review — SJ-FORK-NOTES.md (`bfc3380`)

Verdict: **Substantially accurate; approve with the corrections below.** License identification, NonCommercial conclusion, attribution checklist and NOTICE draft are sound. Three items need fixing: do not copy the defective deed verbatim as the fork's governing license notice without a correction, reclassify the distinct mod ID as practical (not license-required), and sharpen the CC-rights vs Modrinth-platform distinction. Not legal advice.

## 1. License identification — correct, but "stray Adapt line" understates the defect

`stargate-lab/StargateJourney/LICENSE.txt` is **not** the CC BY-NC-SA 4.0 legal code and contains **no SJ-added header/footer addendum or extra permission**. It is a 19-line **deed summary** with:

- Title line 1: `Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License`
- Line 5: `Adapt — remix, transform, and build upon the material for any purpose, even commercially.`
- Lines 8–14: `Under the following terms:` lists **Attribution, ShareAlike, No additional restrictions — but omits the NonCommercial bullet entirely**.

This body matches the **CC BY-SA 4.0 deed**, whose exact text is `Adapt — remix, transform, and build upon the material for any purpose, even commercially.` The canonical **CC BY-NC-SA 4.0 deed** says instead:

> `Adapt — remix, transform, and build upon the material`
> `NonCommercial — You may not use the material for commercial purposes`

So the analyst is right that the line is copied BY-SA deed text and that the title, `gradle.properties:35` (`mod_license=Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License`), Modrinth metadata and legal code all establish **CC BY-NC-SA 4.0, commercial use prohibited**. However, it is not merely one "stray Adapt line": the whole NonCommercial condition bullet is missing from the deed body. Also note the file is a deed summary, not legal code (the deed itself states it has no legal value); the license is the named CC BY-NC-SA 4.0 legal code.

**Required correction to §2/§5:** copying `LICENSE.txt` *verbatim* into the fork, including `even commercially`, risks the fork's own shipped license notice contradicting its NonCommercial claim. Better: ship the canonical CC BY-NC-SA 4.0 legal code (or canonical NC deed) as `LICENSE.txt`, or if upstream fidelity is required keep it only as `LICENSE.upstream.txt` plus a prominent erratum pointing to the canonical legal code as governing. Do not leave the defective text as the sole `LICENSE.txt` with only a README footnote.

## 2. Modrinth §4 claim — rule quote accurate; distinguish platform rule from CC rights

Verified against `https://modrinth.com/legal/rules` (last modified 2026-08-13), §4:

> `Content may not be directly reuploaded from another source without explicit permission from the original author. If explicit permission has been granted, or it is a license-abiding "fork", this restriction does not apply. We define "forks" as modified copies of a project which have diverged substantially from the original project.`
> `When uploading content you have the necessary permissions to distribute but did not author yourself, you must make a meaningful effort to credit each original source properly.`

API `GET https://api.modrinth.com/v2/project/sgjourney` confirms `license.id = "CC-BY-NC-SA-4.0"`, `source_url = "https://github.com/Povstalec/StargateJourney"`, and the description/body contains **no fork/reupload permission grant** (only wiki/modpack/links). §5 metadata/disclosures and §6 AI rules also match the notes; the "AI contributions don't count toward divergence" point is a reasonable inference from the AI-usage article ("forks are judged based on the original content added upon the source work"), not a verbatim rule.

One clarification: CC BY-NC-SA 4.0 **does permit redistribution/adaptation anywhere, including on Modrinth**, if §3 conditions are met. Modrinth §4 is an independent **platform eligibility rule**: a license-abiding names-only reskin is legal under CC but may still be rejected as not "substantially divergent." The notes' verdict ("ask permission first") is right, but phrase it as platform policy layered on top of the CC grant, not as a limit on CC rights. "License-abiding" and "substantially divergent" are Modrinth's own conditions, not CC requirements. (CurseForge claims were not re-verified in this pass.)

## 3. Must-keep list vs CC BY-NC-SA 4.0 §3

§3(a) requires, when Sharing (including modified): retain creator identification (pseudonym if designated); copyright notice; notice referring to the license; notice referring to the warranty disclaimer; URI/hyperlink to the Licensed Material where reasonably practicable; indicate modifications and retain prior modification indications; indicate the license and include text or URI/hyperlink to it; all may be satisfied in any **reasonable manner** (§3(a)(3)). §3(b) adds: Adapter's License must be CC BY-NC-SA 4.0 **or later version** or a BY-NC-SA Compatible License; include its text/URI; no additional/effective-technological restrictions.

The analyst's §1 obligation bullets cover the substance well. Minor gaps to tighten:
- State the "any reasonable manner" standard and that a link to the legal code/README can satisfy notice elements.
- ShareAlike permits **CC BY-NC-SA 4.0 or later** (not only 4.0 exact).
- Copyright/disclaimer notices are "if supplied by Licensor"; upstream supplies no separate copyright line in its repo files (only the deed's `No warranties are given`), so the draft's legal-code link covers the disclaimer, but adding `© Povstalec` / "provided without warranties; see §5" would be cleaner.
- Mention §3(a)(4): remove attribution info if the licensor requests (reasonable practicability).

## 4. Distinct mod ID — practical, not license-required

"Add a fork-specific `mod_id`/`mod_name` (do not reuse `sgjourney`)" is **not** a CC BY-NC-SA obligation. It is good engineering/platform hygiene: avoids FML/NeoForge duplicate-mod-ID collisions if both mods are installed, and avoids Modrinth/CurseForge duplicate-project/confusion issues. Move it from §2 "what must stay" license items into a clearly labelled **practical/technical** section. Same for the project-title/branding cautions (those are trademark/platform, not CC).

## 5. NOTICE draft — near paste-ready

Good: creator name `Povstalec a.k.a. Woldericz_Junior` matches `mod_authors`; upstream GitHub/Modrinth/CurseForge links match; states license name + links to deed and legal code; states **changes made** (names-only reskin / Doomgate theming + pointer to CHANGELOG/CREDITS); states same license, non-commercial, no additional restrictions, and non-endorsement. Fixes:
- Replace "the canonical CC BY-NC-SA 4.0 deed and legal code govern" with "**the CC BY-NC-SA 4.0 legal code governs**" — a CC deed explicitly has no legal value and is not the license.
- "Changes made" is terse; once the fork actually changes names/assets, list the concrete scope/upstream version in CHANGELOG and reference it (satisfies "indicate changes" more clearly).
- Consider adding a one-line warranty disclaimer and `© Povstalec` if you want belt-and-suspenders §3(a) compliance; not strictly required given the legal-code link.

## Bottom line

Worst misstatement: presenting **verbatim copying of the defective `LICENSE.txt` (with `even commercially`) as a requirement** while also saying commercial use is prohibited — fix that to avoid shipping a self-contradictory license notice. Second: treating the distinct mod ID as a license must-keep rather than practical hygiene. Facts and source citations are otherwise verified.
