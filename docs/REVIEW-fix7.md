# Wave fix7-r review — FIX-7 (commit 6a18cfc) vs REVIEW-ghost.md

Reviewer: Flash (cross-checking Hy's FIX-7; review only, no code edits).
Reviewed: `git show 6a18cfc`, current
`client/ghostpreview/{ClientGhostPreview,GhostPreviewScoring}.java`,
`GhostPreviewScoringTest.java` (11 tests), `GateDetector.java` (server truth),
`GateGeometry.java`, and MC/NeoForge 1.21.1 sources from
`build/moddev/artifacts/neoforge-21.1.248-sources.jar` (`Level.isLoaded`,
`ChunkSource.hasChunk`, `ClientChunkCache.getChunk`).
Reviewed tree: current HEAD is `4564f9a`; both ghostpreview sources and the test are
unchanged since `6a18cfc` (`git log 6a18cfc..HEAD --` those paths is empty).
The parallel release wave's edits (`README.md`, `docs/RELEASE.md`, `docs/TESTING.md`,
`gradle.properties`, `mods.toml`) were ignored and are not part of this review or commit.

## Verdict table

| # | Issue | Verdict | Summary |
|---|---|---|---|
| 1 | Ambiguous/tied early-build candidates | **RESOLVED** | Strictly-unique top over `(bandMatches, matchedChecks, anchorMatches)` across distinct center/facing; ties return `null`. Collinear probes now suppress; solid plinth uniquely picks true centre. |
| 2 | Hint throttle `Long.MIN_VALUE` overflow | **RESOLVED** | Pure `shouldShowHint` + `NO_HINT_TICK` sentinel; first fire immediate, throttle subtraction overflow-free, `reset()` clears both hint fields and callers cover all inactive branches. |
| 3 | Unloaded chunks read as air | **RESOLVED (minor residual)** | `Level.isLoaded(pos)` exists in 1.21.1 and is non-forcing; cells map to `UNKNOWN`, excluded from counts and never rendered. Residual: candidates ranked on unequal known-cell subsets (MINOR, documented below); out-of-build-height reads `UNKNOWN` vs server void air. |
| 4 | Support cell parity | **RESOLVED** | `SUPPORT_QUERY` (=-1) bypasses ring-kind classification and answers `state.isSolid()`, exact mirror of `GateDetector`'s `support.isSolid()`. Test covers gate-block-as-support. |
| 5 | Player-facing frame / north-only placement | **OPEN (unchanged, documented)** | Placement convention untouched (no `getStateForPlacement` on `GateBlock`/`ChevronBlock`); limitation is now documented in `ClientGhostPreview` javadoc. Out of FIX-7 scope per review. |
| 6 | Cache key level identity / 10t staleness | **PARTIAL** | Key now includes `dimension().location() + "@" + System.identityHashCode(mc.level)`, so dimension change invalidates; 10-tick staleness unchanged. Nit: identity hash, not reference identity. |

Overall: **accept FIX-7** — ISSUE-1..4 resolved; ISSUE-6 partial (level/dimension key added, cadence unchanged); ISSUE-5 remains open/documented upstream placement limitation. No BLOCKER, no regression found; tests 11/11 green on my own run.

## 1. ISSUE-1 — tie suppression and traces

Implementation (`GhostPreviewScoring.bestCandidate`):
- `best == null` → set `best`, `ambiguous = false`.
- `sameRanking(candidate, best)` compares all three primary keys (`bandMatches`,
  `matchedChecks`, `anchorMatches`). If rankings tie and `sameInterpretation` is false
  (center XYZ or facing differs), set `ambiguous = true`.
- Otherwise `isBetter(candidate, best)` (strict `>` chain on band → checks → anchor)
  replaces best and clears `ambiguous = false`.
- Return `ambiguous ? null : best`.

Tuple comparison is correct and mirrors `isBetter`'s three keys exactly. A later
strictly-better candidate correctly clears ambiguity established by lower-ranked
earlier candidates (covered by `uniqueTopCandidateWinsEvenWhenLowerTiesExist`). Ties
across **same center, different facing**: `sameInterpretation` includes `facing`, so
such a tie is treated as ambiguous and suppressed. Geometrically a placed block's
single `FACING` cannot match two different candidate facings in the same cell, so
same-center/different-facing exact ties are nearly impossible with real blocks (only
contrived mixed-facing builds), but the correct/conservative branch is present.
Iteration order no longer decides anything on exact ties.

Hand/probe trace (`NORTH`, anchor = first placed cell, computed against compiled
`build/classes/java/main`):

- **Bottom triple, no plinth** — blocks local `(-1,-4),(0,-4),(1,-4)` at world
  `(-1,60,0),(0,60,0),(1,60,0)`, anchor `(-1,60,0)`, no support block.
  51 candidates qualify; all 51 tie at **band=3, matchedChecks=40**
  (3 band + 37 open aperture + 0 support), `anchorMatches=true`. Distinct
  interpretations are numerous, e.g. centers `(1,55,0)`, `(0,55,0)`, `(-1,55,0)`,
  `(2,56,0)`, `(-2,56,0)`, … (the old iteration-order winner was one of these, not
  the true center `(0,64,0)`). Since `sameRanking && !sameInterpretation` fires,
  `ambiguous=true` → **`bestCandidate` returns `null` ✓**. (Review doc's "two
  centers tie" undercounts; the suppression still covers the whole tied set.)
- **Bottom triple + solid plinth** — same blocks plus `SOLID` at `(0,58,0)`
  (below master `(0,59,0)`). True candidate center `(0,64,0)` scores
  **band=3, matchedChecks=41** (3 + 37 + 1 support). Next candidates, e.g.
  `(4,58,0)` / `(-4,58,0)`, score band=3, matchedChecks=40 (a shifted
  interpretation gets 1 misplaced cell instead of support); all other shifted
  centers score 40. Unique top → **returns `(0,64,0)`, NORTH, band=3,
  matchedChecks=41 ✓**. Solid plinth breaks the tie exactly as intended.
- **Other review probes now encoded in test**: bottom pair (`band=2, checks=39`,
  many ties → null), bottom triple + one up (null), left column pair/triple
  (null), lone gate at `(-1,+4)` from true center `(5,65,5)` (51 tied ring
  interpretations, band=1, checks=38 → null). All verified by the passing test.

Residual nuance (not a regression): `qualifies` still allows anchor-only matches,
so a lone/garbage anchor can qualify, but the tie-suppression stage now turns it
into silence instead of a confident wrong center. Complete valid rings remain
unique on 60 band matches. **ISSUE-1: RESOLVED.**

## 2. ISSUE-2 — hint throttle

`GhostPreviewScoring.shouldShowHint(candidateKey, lastHintCandidate, now,
lastHintTick, throttleTicks)`:
- `candidateKey == null` or equals `lastHintCandidate` → false (only hint once
  per candidate key; no spam while an unchanged candidate is shown).
- `lastHintTick < 0` → true: `NO_HINT_TICK = Long.MIN_VALUE` sentinel fires the
  first hint **immediately** on the first rendered frame with issues (no overflow
  subtraction happens on that path).
- Otherwise `now >= lastHintTick && now - lastHintTick >= throttleTicks`:
  guard rejects non-monotonic/reset clocks, and subtraction runs only for
  non-negative monotonic values, so no overflow path exists.

Client wiring: fields initialize `lastHintTick = GhostPreviewScoring.NO_HINT_TICK`;
on fire, sets `lastHintCandidate` and `lastHintTick = now`.
`reset()` now sets `lastHintTick = NO_HINT_TICK` and `lastHintCandidate = null`
(plus cache/tick reset). `reset()` callers are the render-path inactivity
branches: `mc.level == null || player == null || !player.isAlive()`, no held
gate/chevron, or no block hit result. All exit paths that should re-arm the hint
go through `reset()`; the no-issues branch clears `lastHintCandidate = null` but
leaves `lastHintTick` intact so the 60-tick cooldown still applies across
candidate/no-issue transitions (acceptable). All 8 assertions in
`hintThrottleFiresOnFirstSightWithoutOverflowAndRespectsCooldown` pass,
including first sight, same-candidate silence, 59 vs 60 tick boundary,
non-monotonic clock, and reset sentinel. **ISSUE-2: RESOLVED.**

## 3. ISSUE-3 — unloaded chunk guard

API verified in `neoforge-21.1.248-sources.jar`:
- `Level.isLoaded(BlockPos)` exists (`Level.java:829-833`):
  `isOutsideBuildHeight(pos) ? false : getChunkSource().hasChunk(
  SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))`.
- `ChunkSource.hasChunk(int,int)` (`ChunkSource.java:30-32`) is
  `getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null` — explicitly
  documented "without forcing a chunk load".
- `ClientChunkCache.getChunk(..., requireChunk=false)` returns `null` when the
  chunk is absent/out of view range (`ClientChunkCache.java:73-82`, line 81
  returns `requireChunk ? emptyChunk : null`). So on `ClientLevel`,
  `isLoaded(pos)` is true iff the client actually has a valid full chunk for that
  column (and y is within build height), with no forced load. Compiles
  (gradle compile up-to-date plus method present in pinned sources) and matches
  the comment in `ClientGhostPreview` better than a raw `hasChunk` overload call.

Behavior: lookup lambda checks `isLoaded(pos)` before `getBlockState` and returns
`UNKNOWN`. In `GhostPreviewScoring.evaluate`:
- ring/socket loops `continue` on `UNKNOWN` before match/missing/misplaced
  handling → excluded from `bandMatches` and from `missing`/`misplaced`;
- aperture loop only increments `apertureMatches` on `OPEN`, so `UNKNOWN` does
  not add a match (excluded from `matchedChecks`);
- support query gets `UNKNOWN` (not `SOLID`) via the unloaded guard before
  `kindAt`, so support does not count;
- `Cell` lists never contain `UNKNOWN` cells; the render loop only iterates
  `candidate.missing()` and `candidate.misplaced()` → **UNKNOWN is never
  rendered**.

Semantics note: client chunk presence can lag by a tick during chunk load/unload,
but that's inherent to client-side advisory display and acceptable. Test
`unloadedCellsAreExcludedFromCountsAndOverlay` confirms one unknown ring cell +
one unknown aperture cell gives band 59, matched `51+9+37+1-2 = 96`, zero
missing/misplaced, and still resolves the center.

Residual MINOR (documentation/design): candidates are compared by raw counts over
**different known subsets**. If unknown cells fall in candidate A's aperture but
not candidate B's, A cannot earn those aperture matches while B can; likewise
unknown band cells remove both match and mismatch evidence for one candidate.
Therefore a more-fully-loaded candidate can outrank a less-loaded true candidate
or break a would-be tie inconsistent with server truth near chunk edges. This is
inherent to excluding unknowns (better than false-green); severity **MINOR**,
worth one sentence in the javadoc (current javadoc says "ranked on known cells
only" but not the unequal-denominator consequence). Second nit: `isLoaded` is
false outside build height, so cells above/below world limits become `UNKNOWN`
(excluded) while the server sees void air (`OPEN`/missing) — narrow edge case at
a full ring near y limits; advisory only. Neither blocks the fix.
**ISSUE-3: RESOLVED (minor residual documented).**

## 4. ISSUE-4 — support parity

Server: `GateDetector.validate` checks support with
`BlockState support = level.getBlockState(master.below()); if (support.isSolid()) matched++;`
(`GateDetector.java`, support block after aperture loop), and aperture with
`isOpenAperture(state) = !state.isSolid()`.
Client: `GhostPreviewScoring.evaluate` queries support with
`lookup.kindAt(centerX, masterY - 1, centerZ, SUPPORT_QUERY)` where
`masterY = centerY - CENTER_FROM_MASTER.v()` → `centerY - 5`, minus 1 =
`centerY - 6`, i.e. the exact block below master `(0,-5)`. In
`ClientGhostPreview.kindAt`, `expectedFacing == SUPPORT_QUERY` is checked first and
returns `state.isSolid() ? SOLID : OPEN` — the identical `BlockState.isSolid()`
call as the detector, so a gate/chevron block (or any solid block) under the master
now passes on both sides. Ring/socket correctness and `isOpenAperture` parity are
unchanged. Test `gateBlockAsSupportCountsSolidLikeServerDetector` puts a gate block
at `(cx, cy-6, cz)`, asserts band 60 and `matchedChecks == 98` and no issues.
No divergence found; `SUPPORT_QUERY = -1` cannot collide with real facings 0..3.
**ISSUE-4: RESOLVED.**

## 5. ISSUE-6 — cache key / level identity / cadence

Key now:
`dimension().location() + "@" + System.identityHashCode(mc.level) + "|" + heldKind + "|"
+ anchorXYZ + "|" + facings[0] + "," + facings[1]`.

- **Dimension change with same pos/facing**: `dimension().location()` changes
  (e.g. `minecraft:overworld` → `minecraft:the_nether`), so `!key.equals(cacheKey)`
  forces recompute. Client dimension changes also replace the `ClientLevel` object
  and change its identity hash, and the null-level/transition render frames call
  `reset()` clearing `cached`/`cacheKey`. So no stale candidate survives a
  dimension change in any normal path. World logout/rejoin sets `mc.level == null`
  → `reset()`, preventing cross-world reuse; in the same client session a new
  `ClientLevel` also gets a different identity hash except for a 32-bit collision
  (theoretical only). Because the key stores only the hash, not the `Level`
  reference, a deterministic guarantee would be stronger (hold `private static
  Level cachedLevel` and add `mc.level != cachedLevel`, or key by reference
  equality); practical risk is negligible. Nit, not a leak.
- **Staleness (ISSUE-6 second half)**: `REFRESH_TICKS` is still 10 (≤0.5 s stale
  placement cells at a fixed anchor); no block-change hook added. This part is
  unchanged. Condition is overflow/monotonic-safe (`lastComputeTick < 0 ||
  (now >= lastComputeTick && now - lastComputeTick >= REFRESH_TICKS)`), with
  `reset()` setting sentinel.
- Held kind/anchor/facings still included; camera correctly excluded.

**ISSUE-6: PARTIAL** — level/dimension identity added in key, dimension swaps
invalidate; 10-tick refresh lag remains, and identity uses hash rather than
reference equality (nit).

## 6. ISSUE-5 — placement-facing limitation

No code change to `GateBlock` / `ChevronBlock` (`getStateForPlacement` still absent;
grep confirms survival placement always uses default NORTH), so player-facing
frames can still preview rings placement cannot satisfy. This is now explicitly
documented in `ClientGhostPreview` class javadoc ("Known limitation (upstream
placement convention)") and was out of FIX-7's stated scope. **ISSUE-5: OPEN**
(unchanged upstream issue; documented).

## 7. Tests — own run

Command: `./gradlew test --tests "*Ghost*"` in `/workspace/smoke/vanilla-stargate`
(tree HEAD `4564f9a`, ghostpreview/test unchanged from `6a18cfc`; release-wave
files dirty in working tree, not involved in this task). Result: **BUILD
SUCCESSFUL in 12s, 11/11 GhostPreviewScoringTest tests PASSED**, no lock
contention (configuration cache entry created; `compileJava`/`compileTestJava`
`UP-TO-DATE`). Output listed:
`facingPriorityUsesAnchorFacingWhenItWins`, `collinearEarlyBuildsWithoutPlinthAreSuppressed`,
`uniqueTopCandidateWinsEvenWhenLowerTiesExist`, `unloadedCellsAreExcludedFromCountsAndOverlay`,
`gateBlockAsSupportCountsSolidLikeServerDetector`, `completeRingScoresAll98ChecksWithNoIssues`,
`classifiesWrongKindWrongFacingAndSocketGaps`, `solidPlinthBreaksBottomTripleTieAndPicksTrueCenter`,
`ambiguousSingleAnchorIsSuppressedAndEmptyAirRejects`, `hintThrottleFiresOnFirstSightWithoutOverflowAndRespectsCooldown`,
`infersCenterFromAnchorAndListsAllMissingCells`.

Coverage assessment vs review gaps:
- Test count 11 (was 5). Centre assertions added to
  `infersCenterFromAnchorAndListsAllMissingCells`, `classifiesWrongKindWrongFacingAndSocketGaps`,
  `facingPriorityUsesAnchorFacingWhenItWins`, `solidPlinthBreaksBottomTripleTieAndPicksTrueCenter`,
  `uniqueTopCandidateWinsEvenWhenLowerTiesExist`, `unloadedCellsAreExcludedFromCountsAndOverlay`.
  Single-anchor test now asserts suppression (`assertNull`) rather than a wrong
  center. Nit: `completeRingScoresAll98ChecksWithNoIssues` still does not assert
  center (60 band matches makes wrong-center tie practically impossible, so not
  masking ambiguity).
- Review probe cases encoded: lone gate (`-1,+4`) suppression, bottom pair, bottom
  triple, bottom triple + one up, left column pair, left column triple, solid
  plinth disambiguation with exact center + checks 41, plus new
  unknown-cell/support-query/throttle/unique-top cases. `facingPriority` now adds
  plinth so EAST wins uniquely and asserts center. Good.
- Still not directly headless-tested: client `kindAt` facing discrimination
  (`Snapshot.kindAt` ignores expected facings and stores GATE/CHEVRON opaque, so
  `GATE_WRONG_FACING` remapping in `ClientGhostPreview` relies on code review),
  duplicate-facing inputs, same-center/different-facing ambiguity. Minor test
  gaps; no false confidence in the changed logic.

## Issue verdict index

| ID | Verdict | Evidence |
|---|---|---|
| ISSUE-1 | **RESOLVED** | `bestCandidate` unique-top + `sameRanking`/`sameInterpretation`; probe bottom triple = 51-way tie band 3/checks 40 → null; plinth true center band 3/checks 41 unique. |
| ISSUE-2 | **RESOLVED** | `shouldShowHint` sentinel branch + overflow-free throttle + `reset()` clears both fields; 8-case unit test passes. |
| ISSUE-3 | **RESOLVED** | `Level.isLoaded` verified in 1.21.1 sources, non-forcing; `UNKNOWN` skipped in band/socket/aperture/support and never in overlay lists; MINOR unequal-known-subset fairness note. |
| ISSUE-4 | **RESOLVED** | `SUPPORT_QUERY` → `state.isSolid()`, exact mirror of `GateDetector` support check; test covers gate-as-support. |
| ISSUE-5 | **OPEN** | No placement fix; limitation documented, out of scope. |
| ISSUE-6 | **PARTIAL** | Dimension + level identityHash added to cache key (dimension swap invalidates); 10t refresh lag unchanged; hash-vs-reference nit. |

Overall verdict: **accept FIX-7** (ISSUE-1..4 resolved; ISSUE-6 partial/nit; ISSUE-5
open upstream as before). No code changes made by this review; only this file added.
