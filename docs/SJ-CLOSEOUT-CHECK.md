# Closeout dirty-tree check (`SJ-BALANCE` edit verdict)

Checker: Hy (`hy4.1-flash`, SJ-CLOSEOUT). Read-only investigation; no dirty SJ-BALANCE / PNG / script changes staged, committed, stashed, or reverted.

**Verdict: SJ-BALANCE.md dirty edit is CORRECT (commit in closeout), but INCOMPLETE — one sibling typo remains at line 183.** PNG + generator script: COMMIT together (deterministic, user-requested docs asset). No other dirty/untracked paths in `vanilla-stargate`.

---

## 1. `M docs/SJ-BALANCE.md` — exact diff, provenance, arithmetic

`git diff docs/SJ-BALANCE.md` = 1 line (+1/−1), §5 item 5 (line 315):

```diff
-5. **Crystal-works gatekeeping.** 25 crystal_base + 500 mB? (2,500 mB water) and a one-time crystallizer
+5. **Crystal-works gatekeeping.** 25 crystal_base + 2,500 mB water and a one-time crystallizer
```

- File mtime `2026-12-26 21:14:36Z`; `SJ-BALANCE-REVIEW.md` (`dc8a7ea`, `21:18:53Z`) explicitly says `§3.3 "25 mB water crystal works" is a typo for 25 crystal_base / 2,500 mB water (already fixed in the working copy)`. So this edit is precisely the "already fixed in the working copy" correction the reviewer saw — a real reviewer-requested typo fix (removes the garbled `500 mB?` hedge), **not** a 17→18 arithmetic rewrite.
- **Arithmetic verification against final shipped `doomgate-sj` HEAD `80187df` recipes** (`src/main/resources/data/doomgate/recipe/`):
  - `crystallizer.json` (`INI/BRB/IAI`): 4 `aether:zanite_gemstone` + 1 `create:polished_rose_quartz` + 2 `minecraft:water_bucket` + 1 `doomgate:reaction_chamber` + 1 `create:andesite_alloy` = **9 direct ingredients**.
  - `reaction_chamber.json` (`INI/RHR/INI`): 4 zanite + 2 PRQ + 2 redstone + 1 blaze_powder = **9 direct ingredients**.
  - Decomposed (substitute the 9 `reaction_chamber` ingredients for its 1 slot): 9 − 1 + 9 = **17 decomposed**; direct = 9 + 9 = **18 direct**. Matches `SJ-BALANCE-REVIEW.md` §3 finding "17 decomposed / 18 direct ingredients (analyst counts 17, omitting the intermediate `reaction_chamber` slot — cosmetic)" and §3.2's 8 zanite + 3 PRQ + 2 water buckets + 1 andesite alloy + 2 redstone + 1 blaze powder = 17 items. No arithmetic change needed there.
  - Water amount: `crystallizing/*.json` (`materialization`, `communication`, `control`, `transfer`, `energy`) all use `input_fluid = minecraft:water`, `amount = 100`; `crystal_base.json` = 4 ambrosium + 1 diamond. Pair crystals = 25 `crystal_base` × 100 mB = **2,500 mB water** ✓ (§3.2 lines 165–166 already state 2,500 mB).
- **INCOMPLETE scope:** line 183 (§3.3) still reads `Create brass/PRQ (132 brass + 14 PRQ + 25 mB water crystal works)` — the exact typo flagged by `dc8a7ea` §3. Needs one more line: `25 mB water` → `2,500 mB water` (or `25 crystal_base / 2,500 mB water`). Recommend applying that 1-line fix together with the dirty edit and committing both as one `SJ-BALANCE` correction in closeout.
- **Revert? No.** The committed line was factually garbled (`500 mB?`), so reverting would reintroduce a reviewer-noted typo.

## 2. `?? docs/doomgate-ring.png` (129,548 B) — COMMIT

- `git grep` over HEAD: zero markdown image refs to `doomgate-ring.png` in `README.md` or `docs/SJ-FINAL-REPORT.md`; the filename appears only in meta/review docs (`SJ-FINAL-REPORT-REVIEW2.md:21`, `SJ-PUSH2-PLAN.md:29,50,51,63`, `SJ-REMOTE-VERIFY.md:58–59`) describing it as an outstanding untracked docs asset. README §Features/§Build-a-gate describes the 51 ring blocks + 9 locksockets / 11×11 diagram this PNG illustrates, so it is a legitimate docs illustration asset, not a build/runtime artifact.
- Root `/workspace/smoke/doomgate-ring.png` is a byte-identical local copy (same SHA-256 as `docs/doomgate-ring.png` and the regenerated PNG); the `docs/` copy is the intended repo location. No `.gitattributes` / LFS filter applies; 129,548 B normal blob (~127 KiB) is fine.
- Recommended: commit `docs/doomgate-ring.png` as the docs image asset (optionally add a `![Doomgate ring placement](doomgate-ring.png)` link in `README.md` or `SJ-FINAL-REPORT.md` so it is actually referenced), and leave the `/workspace/smoke` root copy alone.

## 3. `?? tools/render_ring_diagram.py` (7,904 B) — COMMIT

- Deterministic stdlib-only PNG generator (seeded `random.Random(20261226)`, per-cell `Random(u*1000+v*77+5)`), writes `doomgate-ring.png` to argv[1] or cwd. Provenance: produced the exact PNG in `docs/` — `python3 tools/render_ring_diagram.py /tmp/opencode/test_ring.png` → `wrote ... 918x996 129548 bytes`, SHA-256 `f13e21b87bc5797601761b3fa129a0010adb4a335fc962835bce8e4df6828261`, **identical** to `docs/doomgate-ring.png` and `/workspace/smoke/doomgate-ring.png`.
- Fits existing `tools/` convention (`tools/generate_textures.py`). Commit alongside the PNG so the diagram is reproducible.

## 4. Other dirty trees

- `vanilla-stargate` `git status --porcelain` = exactly 3 paths: ` M docs/SJ-BALANCE.md`, `?? docs/doomgate-ring.png`, `?? tools/render_ring_diagram.py`. Nothing else.
- `doomgate-sj` HEAD `80187df`; 27 dirty paths = iris WIP (4 Java files, 6 lang JSONs, 4 item models, 8 iris textures, 4 iris recipes, `iris.json` tag). Expected iris-executor WIP — not touched by this check.

## 5. Closeout commit list recommendation

1. `docs/SJ-BALANCE.md` — commit dirty §5 fix + 1-line §3.3 `25 mB water` → `2,500 mB water` completion (do **not** revert).
2. `docs/doomgate-ring.png` + `tools/render_ring_diagram.py` — commit together as reproducible docs asset + generator (optionally add a markdown image reference).
3. This verdict doc only (`docs/SJ-CLOSEOUT-CHECK.md`) — committed here, no push.

Final push wave applies these; no stash/revert of dirty work.
