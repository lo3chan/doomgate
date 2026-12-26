# Review: doomgate-sj `d172924` README nits (Hy, cross-check of Flash)

Reviewed via `git -C /workspace/smoke/doomgate-sj show d172924` only; the worktree's FINAL executor activity was ignored as ground truth.
Sources: `SJ-README-REVIEW.md` (original nits), `SJ-STRIP-MAP.md` §3.1, `SJ-BALANCE.md` §3.2,
`SJ-EMI-POSTSTRIP.md` / `SJ-EMI-CLEANUP-REVIEW.md`, and `git grep` over README at `d172924`.

## Verdict

**ALL NITS LANDED** — approve `d172924` as-is; no botched nit, no out-of-scope edits.
`git show --stat`: `README.md | 14 ++++++++------` (1 file, 8 insertions / 6 deletions) ✓.

## Nit-by-nit

1. **Armor wording** ✓ — "all 19 armor pieces (5 material sets: 4 each of naquadah, trinium, jaffa, and system_lord armor, plus jackal/falcon helmets and the personal shield emitter)". `SJ-STRIP-MAP.md` §3.1: 19 armor items = 4×4 + 2 helmets + 1 shield emitter, and `ArmorMaterialInit.java:25-68` defines exactly **5** `ArmorMaterial`s (`NAQUADAH`, `TRINIUM`, `JAFFA`, `SYSTEM_LORD`, `PERSONAL_SHIELD`). "5 material sets" is accurate in that sense; slightly loose if read as 5 full 4-piece sets, but minor wording only, not an error.
2. **Water arithmetic** ✓ — marginal gate 1,200 mB (12 crystals × 100 mB), pair 2,500 mB (2 × 1,200 + 100 mB DHD comm crystal = 25 crystal crafts), ~1,250 mB/gate pair average (2,500 / 2). Matches `SJ-BALANCE.md` §3.2 (25 crystals, 2,500 mB water, ~225 direct items/13 diamonds per additional gate, DHD ~15 items). DHD row now states `100 mB (comm crystal)` instead of `—`; one-time crystallizer's 2 water buckets explicitly excluded from pair consumables.
3. **Softened lead-ins** ✓ — iris "per the rebalance design, the 11 iris variants **would be kept**"; transporters "**would be kept** and remapped per the rebalance design". `git grep 'are kept' d172924 -- README.md` returns only the verified 6 vanilla-tier gravers; no present-tense assertion remains for unverified iris/transporter items.
4. **EMI / JEI** ✓ — "with the `crystallizing` and `advanced_crystallizing` categories only (the liquidizing categories were stripped)" matches `SJ-EMI-POSTSTRIP.md` §1 (2 categories, 18 + 6 recipes, zero liquidizing refs). JEI dead-code note ("though its liquidizing category code may be dead post-strip") sits inside the JEI sub-clause, and the single **PENDING-VERIFY** marker is explicitly scoped to "final shipped JEI plugin/category state after P2b", leaving the EMI claim unhedged.
5. **Marker count** ✓ — `git grep 'PENDING-VERIFY' d172924 -- README.md` = **7** occurrences (L20 iris, L21 transporter, L23 JEI, L45 power, L49 costs, L65 NeoForge floor, L68 dependencies), same 7 topics as the original review.
6. **Scope** ✓ — README.md only, no source/config/doc edits.

## Bottom line

All six checks pass; no botched nit. The only residual caveat is the already-known one from `SJ-README-REVIEW.md`: the 7 PENDING-VERIFY markers must be resolved against the shipped jar before release.
