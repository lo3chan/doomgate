# Review: doomgate-sj README draft `e504257` — PASS as pending-P2b draft, minor nits

Reviewer: Muse (muse-ember), cross-check of Flash's README rewrite.
Scope: committed README only, via `git -C /workspace/smoke/doomgate-sj show e504257`
(128-line diff, README.md only). P2b worktree in that tree ignored as ground truth;
cross-read at `e504257` where noted. Sources: `SJ-BALANCE.md` (costs/substitutions),
`SJ-STRIP-MAP.md` + `SJ-STRIP-REVIEW.md` (removals/network/FE), `SJ-FINAL-VERIFY.md` §3
(manual steps), plus `SJ-LICENSE-REVIEW2.md`, `SJ-EMI-CLEANUP-REVIEW.md`,
`SJ-EMI-POSTSTRIP.md` for license/EMI markers. No build run (review only).

## Verdict

**APPROVE as a pending-P2b draft; do not ship until the 7 PENDING-VERIFY markers are
resolved by the strip commit.** All load-bearing claims (footprint, addresses, costs,
substitutions, license, install) check out against the source docs. One minor factual
wording error (`19 armor sets`, §1) and several present-tense over-assertions that the
adjacent markers only partly soften (§2). No invented features.

## 1. Claims accuracy

| README claim | Verdict |
|---|---|
| 24-block ring, vertical 7×7, **14 ring + 9 chevron/Rune Locksocket + 1 base**, aperture/corners air, right-click base to assemble (L9) | ✓ Matches `SJ-FINAL-VERIFY §3.1` (14+9+1, empty-hand-or-item assembly, `Incorrect setup` on bad layout) and strip-map §1.1. Branding verified in lang at `e504257` (`block.doomgate.classic_stargate_chevron_block` = "Classic Doomgate Rune Locksocket Block"). "Empty hand" is narrower than §3.1 ("or any ordinary item") but not false. |
| Doom Dialer: right-click top, 39-symbol screen, 6 symbols + PoO `0`, centre dial button (L10, L97) | ✓ `SJ-FINAL-VERIFY §3.2`: screen auto-closes after 7th (PoO) click, reopen + centre button dials. README Quick test states the reopen step. |
| Known addresses Overworld `[27,25,4,35,10,28,0]`, Nether `[27,23,4,34,12,28,0]`, End MW `[13,24,2,19,3,30,0]`, End Pegasus `[14,30,6,13,17,23,0]`, 8ch/9ch also work (L14–18) | ✓ Exact match to `SJ-FINAL-VERIFY §3.2` table and strip-review §2 (terra/nether/milky_way + end milky_way/pegasus region symbols). |
| `randomize_addresses=false` condition stated (L10, L18) | ✓ Stated as default and as hard condition ("If enabled, these fixed sequences no longer apply") — matches §3.2 (datapack values hold only while false). |
| Kawoosh lethal surge; Auto Dialer stores address with kawoosh on/off toggle (L19) | ✓ At `e504257`: `AutoDialerItem.doKawoosh/stack` component + tooltip `tooltip.doomgate.auto_dialer.kawoosh_on/off` ("Kawoosh will/will not form…"); `doKawoosh` param threaded through `Stargate`/`DHD` engage APIs. |
| 6 vanilla-tier gravers kept (L22, L29) | ✓ Strip-map §3.1 KEEP (6 vanilla `GraverItem`s; naquadah/trinium gravers removed) and SJ-BALANCE §4 kept list. |
| 9 planet dimensions removed; surviving targets Overworld/Nether/End; other dims get auto region via default fallback (L27) | ✓ 9 dims (strip-map §1.1); fallback wording correctly avoids the refuted `generate_random_solar_systems` mechanism (strip-review §1.2: unconditional default path). Minor overbreadth: template dims with `generate_address_region:false` intentionally get none — README's closing "that has a region" qualifier covers this adequately for a README. |
| 7 entity types removed (L28) | ✓ 5 living named + 2 projectiles = 7 (`EntityInit`, strip-map §2.1). |
| **"all 19 armor sets" removed (L29)** | ✗ **Minor inaccuracy:** 19 is the armor *item/piece* count (4 naquadah + 4 trinium + 4 jaffa + 4 system_lord + jackal/falcon helmets + shield emitter = 19 entries, strip-map §3.1), i.e. ~4 full sets, not 19 sets. Fix: "all 19 armor pieces/items". |
| Substitution table (L34–43): iron/copper alloy→brass, naquadah ingot→zanite, naquadah/refined→polished rose quartz, pure_naquadah→diamond (crystal_base), crafting_crystal→ambrosium, rods→brass sheet, wire→copper sheet, nuggets→brass nugget, liquid→water 100 mB basic, heavy→lava 100 mB advanced, trinium deleted (iris→thallasium) | ✓ Matches SJ-BALANCE §2 map and §3.1/§3.4 amounts. "Rod/sheet parts" row is a fair compression (rod→brass_sheet, wire→copper_sheet). |
| Power: no FE source/cable; gates meant to dial with `disable_energy_requirements=true` (L45) | ✓ Design intent per strip-review §4.3 option (a). At `e504257` the source default is still `false` (`StargateJourneyConfig.java:128-130`) — the marker (below) is load-bearing and correctly placed. |
| Intro presents strip/rebalance as done (L3, L27–30 "What's NOT in") | ⚠ Tense nit, same class as `SJ-LICENSE-REVIEW2 §3` flagged in NOTICE: at `e504257` the committed tree is pre-strip, so these read as completed facts. Acceptable for a draft whose commit message says "pending P2b verify" and which ships only with/after the P2b commit; must not be released against the pre-strip tree as-is. |

## 2. PENDING-VERIFY markers (7) — adequacy

Exactly 7 markers (L20, L21, L23, L45, L49, L63, L66). All cover genuinely
post-strip-unknown facts; two lead sentences over-assert before their marker.

| # | Marker | Adequate? |
|---|---|---|
| 1 | Iris variants shipped (L20) | **Needed.** SJ-BALANCE §3.4 remaps all 11 (bronze→zinc, steel→palladium, naquadah→zanite, naquadah_copper→brass, naquadah_iron→andesite alloy, trinium→thallasium — README list exact ✓), but strip-map §3.1 leaves naquadah/trinium irises "delete or rebalance". Nit: lead "the 11 iris variants **are kept**" asserts the design outcome before the marker; prefer "per the rebalance design, … would be kept". |
| 2 | Transporter survival (L21) | **Needed.** SJ-BALANCE §3.4 keeps/remaps rings + panel/remote; survival unknown until P2b (verified present at `e504257`, unproven post-strip). Same lead-verb nit ("**are kept** and remapped"). Quick-test L100 correctly conditional ("if present"). Transport rings are **not** promised as shipped — ✓ per marker + conditional test step. |
| 3 | Final EMI category set (L23) | **Over-cautious post-strip, honest at `e504257`.** Committed tree still registers 4 categories (crystallizing, advanced, both liquidizing). EMI reviews of the P2b worktree (`SJ-EMI-CLEANUP-REVIEW`, `SJ-EMI-POSTSTRIP`) + `SJ-FINAL-VERIFY §6.19` establish the post-strip set is exactly crystallizing + advanced. Narrow/drop this marker at the strip commit rather than carrying it into release. Gap: the same sentence's JEI claim ("JEI also works via Stargate Journey's JEI plugin", true at `e504257`) has no marker of its own — post-strip JEI survival should ride on this marker or be resolved with it. |
| 4 | Power default `true` + stays open past kawoosh (L45) | **Essential.** Source default at `e504257` is still `false`; strip-review §4.3/§4.1 shows gates are undialable without the flip. Correctly tied to `SJ-FINAL-VERIFY §2.2/§6.9,25` verification. |
| 5 | Cost figures vs final recipes (L49) | **Essential.** Figures are SJ-BALANCE *proposed* (§3), not shipped recipes at `e504257`. Framing "Proposed … from SJ-BALANCE.md §3.2" ✓. |
| 6 | NeoForge floor may rise (L63) | **Genuinely uncertain, low risk.** `21.1.248` / `[21.1.248,)` verified in `gradle.properties` + mods.toml template at `e504257`. Marker appropriate until strip build confirms. |
| 7 | Final dependency list (L66) | **Needed.** Verified at `e504257`: mods.toml requires only neoforge+minecraft, CC/StellarView optional; `build.gradle` references JEI/EMI/Stellar/CC + Mekanism `implementation` with runtime-only generators/Architectury/Potentials/Stellaris. Post-strip pruning unknown. |

## 3. Costs

465 direct items / 27 diamonds / 2,500 mB water pair, ~577 raw-decomposed,
~225 items + 13 diamonds per additional gate, ~15 items + 1 diamond DHD,
17-item one-time crystal works — all match SJ-BALANCE §3.2 exactly, and the
arithmetic re-verifies independently (structure 290 + crystals 175 = 465;
25 crystal_base diamonds + 2 control = 27; 25 × 100 mB = 2,500; works
8 zanite + 3 PRQ + 2 buckets + 1 andesite + 2 redstone + 1 blaze = 17).
Framed as proposed + marker ✓. Two presentation nits: (a) per-additional-gate
water "~1,250 mB" (L54) is the pair average including the DHD crystal — a
marginal gate needs 12 crystals = 1,200 mB; (b) the DHD row's water "—"
hides its comm crystal's 100 mB (inside the 2,500 total), and the crystal-works
ingredient list sits under the Water column. Neither changes the headline figures.

## 4. License

✓ Passes per `SJ-LICENSE-REVIEW2`. L5 + L107 SPDX `CC-BY-NC-SA-4.0` (top-of-file
placement now also present), Povstalec (a.k.a. Woldericz_Junior) credit, upstream
defective BY-SA deed erratum (NC omitted), fork `LICENSE.txt` = unmodified canonical
legal code which governs (438 lines / 20,850 bytes at `e504257`, byte-identical per
REVIEW2), NOTICE pointer for erratum + changes-made, deed-has-no-legal-value note,
non-endorsement, upstream URL, `CREDITS.txt` exists. Carry-over: NOTICE's "removed…"
changes-made tense flagged in REVIEW2 §3 becomes true only once P2b lands — same
ship-with-strip caveat as §1.

## 5. Install

✓ Sane. Mod ID `doomgate` ≠ `sgjourney`, no `incompatible` dep in mods.toml at
`e504257`, so "can technically coexist, but do not install both" is accurate and the
replace-the-jar guidance is right. NeoForge `21.1.248+` range and Java 21
(`build.gradle:70` toolchain 21) verified. Fresh-world/config incompatibility
(`doomgate-common.toml`/`doomgate-client.toml`, registered names verified) correct.
EMI/JEI optional-for-browsing correct (EMI compileOnly, JEI not required in mods.toml).

## 6. Tone, structure, quick test

Clear What's-in / What's-not / costs / install / build / quick-test / license layout;
no invented features (transporters/irises conditional, EMI/JEI scoped to recipe
browsing). Quick test is a faithful condensation of `SJ-FINAL-VERIFY §3`: gate
diagram byte-equivalent to §3.1, dial flow (§3.2 steps 1–6 incl. screen-close +
reopen + centre button, wrong address `1,2,3,4,5,6,0`), creative
`two_way_wormholes="CREATIVE_ONLY"` return, iris install/block-via-`basic_interface`
or N/A, connected-break refusal at default `can_break_connected_stargate=false`
then disconnect+break + `getAllStargates` unregister, and server commands incl.
`debugInfo` expecting exactly 3 regions `terra`/`nether`/`end`. Omissions are
condensation, not errors (incomplete/duplicate-symbol sub-checks, 8-chevron
optional step, transporterNetwork command). Gene command syntax in §4 is
correctly out of scope here.

## Bottom line

Ship-blocking: none in the README text itself. Before release: (1) land P2b, then
resolve all 7 markers against the shipped jar (EMI marker should collapse to the
known 2-category set; JEI sentence resolved with it); (2) fix "19 armor sets" →
"19 armor pieces/items"; (3) soften iris/transporter lead verbs to design language
until confirmed. Pending-marker adequacy: **sufficient for a draft** — every
post-strip unknown is flagged, with the EMI marker merely over-cautious.
