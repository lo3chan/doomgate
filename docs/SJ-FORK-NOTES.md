# SJ fork (`doomgate-sj`) — license & attribution notes

Scope: legal/attribution constraints for a **names-only reskin fork** of Stargate Journey (`sgjourney`, Povstalec a.k.a. Woldericz_Junior), kept strictly separate from the clean-room MIT `vanilla-stargate` repo. Not legal advice; platform moderation has final say.

## 1. Binding license terms

- **Exact license:** `Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License` (CC BY-NC-SA 4.0). Verified in three independent places:
  - `stargate-lab/StargateJourney/LICENSE.txt:1` (title),
  - `stargate-lab/StargateJourney/gradle.properties:35` (`mod_license=Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License`, injected into `license="${mod_license}"` in `src/main/templates/META-INF/neoforge.mods.toml:14`),
  - Modrinth API `GET https://api.modrinth.com/v2/project/sgjourney` → `license.id = "CC-BY-NC-SA-4.0"`, `url = https://creativecommons.org/licenses/by-nc-sa/4.0/`, `source_url = https://github.com/Povstalec/StargateJourney`.
- **Warning — upstream `LICENSE.txt` has a copy/paste defect:** its "Adapt" line says *"for any purpose, even commercially"* and it omits the NonCommercial bullet; that is the CC BY-SA deed text, not CC BY-NC-SA. The title, `gradle.properties`, Modrinth license metadata, and the canonical CC deed all say **NonCommercial**. Treat commercial use as **prohibited**; do not rely on that stray line.
- **Obligations (canonical CC BY-NC-SA 4.0 deed / legal code):**
  - *Attribution:* give appropriate credit (creator + attribution parties, copyright/license/disclaimer notices, link to the licensed material and to the license), and **indicate if changes were made**, retaining indications of previous modifications. Do not imply licensor endorsement.
  - *NonCommercial:* no use primarily intended for commercial advantage or monetary compensation (no paid mods, paywalled early access, ad/monetization-dependent distribution of SJ-derived material).
  - *ShareAlike:* adaptations must be distributed under **the same license** (CC BY-NC-SA 4.0); compatible licenses per `https://creativecommons.org/compatiblelicenses` only.
  - *No additional restrictions:* no extra legal terms or effective technological measures (DRM, EULA clauses) restricting others from doing what the license permits.
  - *Notices:* third-party/public-domain elements and exceptions (fair use) are unaffected; no warranties; publicity/privacy/moral rights and trademarks are **not** granted by the license.
- **Modified jar distribution (reskin):** **Permitted** for non-commercial distribution as an adaptation/derivative — Share + Adapt are explicitly granted — provided the whole adaptation (code + reskinned assets) is released under CC BY-NC-SA 4.0, attribution and change indication are included, no additional restrictions are applied, and downstream recipients get the same freedoms. A names-only reskin is still an adaptation; do not strip upstream credits from the jar (`CREDITS.txt`, `neoforge.mods.toml` `credits` field) or from Modrinth/GitHub pages.

## 2. What must stay in `doomgate-sj`

- `LICENSE.txt`: **verbatim copy** of upstream `LICENSE.txt` (including the defective Adapt line — copy verbatim for fidelity, but pair it with the canonical CC BY-NC-SA 4.0 link and a note that the official deed/legal code governs), and do **not** edit it to say MIT.
- `CREDITS.txt`: preserved verbatim (lists TakeruDavis, tehgreatdoge, AngelaTheSephira, Otwnt, Kranyolsu, Carter Addon Pack sound credits, diesieben07, TelepathicGrunt, SquidDev, and ~15 others). Also keep the upstream `neoforge.mods.toml` `credits` list or superset it, and preserve any third-party asset credits (Carter Addon Pack licensing link).
- `gradle.properties`: `mod_license=Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License` (so `license="..."` in `neoforge.mods.toml` is correct), `mod_authors` retaining `Povstalec a.k.a. Woldericz_Junior` alongside the fork author; add a fork-specific `mod_id`/`mod_name` (do **not** reuse `sgjourney`).
- `README.md`: attribution block (see §5 NOTICE draft), explicit link to the canonical license, upstream GitHub + Modrinth/CurseForge source links, and a clear "changes made" statement.
- `CHANGELOG.md` (or release notes): explicitly mark modifications (what was renamed/reskinned vs. upstream version it forked from) — CC 4.0 requires indicating modifications and retaining indications of prior modifications.
- Modrinth/GitHub project metadata: license set to `CC-BY-NC-SA-4.0`, derivative-content disclosure naming Stargate Journey and linking upstream.

## 3. Red lines (must NOT do)

- **No relicensing to MIT.** `vanilla-stargate` is MIT (`mod_license=MIT`, `neoforge.mods.toml` `license="MIT"`, README §License). ShareAlike forbids putting CC BY-NC-SA-derived code/assets under MIT or any license lacking attribution + NonCommercial + ShareAlike.
- **No merging `doomgate-sj` into `vanilla-stargate`.** Two separate repos, separate git histories, separate artifacts, separate mod IDs; keep `vanilla-stargate` pure clean-room MIT (README already states no SJ assets/code copied). Any cross-pollination from the fork into the MIT repo taints it.
- **No commercial use** of SJ-derived material, and no commercial exploitation of Stargate Journey / Modrinth / CurseForge trademarks, logos, names, or branding; no implication of Povstalec endorsement. Treat "Stargate" franchise marks as separate IP not licensed by CC.
- **No removal or obfuscation** of `LICENSE.txt`, `CREDITS.txt`, author/credit fields, or license links; no "we made this from scratch" claims about reskinned SJ content.
- **No extra restrictions** (DRM, EULA, no-fork clauses) on downstream users of the fork.

## 4. Publishing notes (verified)

- **GitHub:** public fork under CC BY-NC-SA 4.0 is fine — the license grants redistribution of adaptations; keep GitHub's license detection pointed at CC BY-NC-SA 4.0, not MIT, and keep upstream notices in the fork's README.
- **Modrinth:** API project `sgjourney` (`qlc8dxM6`) declares `CC-BY-NC-SA-4.0` and links `https://github.com/Povstalec/StargateJourney`; its description body contains **no custom fork/reupload permission statement** (only wiki/modpack/discord links). Verified from `https://modrinth.com/legal/rules` (last modified 2026-08-13):
  - §4 *Copyright and Reuploads*: direct reuploads from another source require explicit author permission; the restriction does not apply if explicit permission is granted **or** it is a *"license-abiding 'fork'"*, defined as *"modified copies of a project which have diverged substantially from the original project"*. You must meaningfully credit each original source. **Verdict:** CC BY-NC-SA alone does not guarantee Modrinth publication of a names-only reskin — it must be license-abiding and *substantially divergent*; otherwise ask Povstalec for explicit permission first.
  - §5 + Content Disclosures: set correct license metadata and the **"Contains Derivative Content"** disclosure (name + link to Stargate Journey + brief summary of differences).
  - §6 *AI*: cannot publish if primarily/entirely AI-generated output, AI images in gallery/icon/description are prohibited, and "Contains AI-generated content" disclosure applies if a substantial portion of code/assets/description is AI-produced. Moderation also treats AI-generated contributions as not counting toward fork divergence.
- **CurseForge (brief):** moderation policies require license compliance or explicit permission, correct credit/link to original, and **functional in-game changes** for forks; outright cloning/re-uploading even under an open license is prohibited. Names-only changes are high rejection risk; get explicit permission or add real functional divergence.

## 5. Separation checklist & README NOTICE draft

Copy verbatim into `doomgate-sj`:
- [ ] `LICENSE.txt` (verbatim upstream file; add pointer to canonical CC BY-NC-SA 4.0 deed in README)
- [ ] `CREDITS.txt` (verbatim upstream file, including Carter Addon Pack sound credits)
- [ ] Upstream `credits` string from `src/main/templates/META-INF/neoforge.mods.toml` (or superset)
- [ ] `gradle.properties` `mod_license` = CC BY-NC-SA 4.0; `mod_authors` includes `Povstalec a.k.a. Woldericz_Junior`; distinct `mod_id`/`mod_name`
- [ ] `README.md` attribution block + license link + "modified from upstream" statement; `CHANGELOG.md` marking changes
- [ ] No MIT license file, no `sgjourney` mod ID, no upstream logo/trademark in branding, no files copied into `vanilla-stargate`

NOTICE draft (paste into `doomgate-sj/README.md`):

> **Attribution & license:** Doomgate: Stargate Journey (this fork) is a modified, non-commercial adaptation of **Stargate Journey** by **Povstalec a.k.a. Woldericz_Junior** ([source](https://github.com/Povstalec/StargateJourney), [Modrinth](https://modrinth.com/mod/sgjourney), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/sgjourney)), originally released under the **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License** ([full deed](https://creativecommons.org/licenses/by-nc-sa/4.0/); legal code: https://creativecommons.org/licenses/by-nc-sa/4.0/legalcode). **Changes made:** names-only reskin / Doomgate theming; see `CHANGELOG.md` and `CREDITS.txt` for upstream contributors and third-party asset credits. This fork is distributed under the same CC BY-NC-SA 4.0 license for non-commercial use, with no additional restrictions; it is not endorsed by or affiliated with Povstalec, Modrinth, or the Stargate franchise owners. Upstream `LICENSE.txt` and `CREDITS.txt` are included verbatim; where discrepancies exist, the canonical CC BY-NC-SA 4.0 deed and legal code govern.

### Sources
- `stargate-lab/StargateJourney/LICENSE.txt`, `CREDITS.txt`, `README.md`, `gradle.properties`, `publish.config.json`, `src/main/templates/META-INF/neoforge.mods.toml`
- `vanilla-stargate/README.md`, `gradle.properties`, `src/main/resources/META-INF/neoforge.mods.toml`
- `https://api.modrinth.com/v2/project/sgjourney`
- `https://creativecommons.org/licenses/by-nc-sa/4.0/`
- `https://modrinth.com/legal/rules`, `https://support.modrinth.com/en/articles/16567675-content-disclosures`
- `https://support.curseforge.com/support/solutions/articles/9000197279`, `https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2`
