# Wave 8c-r review — client ghost preview, commit 6ba92c0

Reviewer: Muse (cross-checking Hy's Wave-8c; review only, no code edits).
Reviewed: `git show 6ba92c0`, `client/ghostpreview/{ClientGhostPreview,GhostPreviewScoring}.java`,
`multiblock/GateDetector.java` (server truth), `geometry/GateGeometry.java`,
`client/render/HorizonRenderer.java` (comparison), SPEC.md §5.4 + §3, THEME.md §2/§5,
`lang/en_us.json`, `GhostPreviewScoringTest.java`, and the NeoForge/MC 1.21.1 sources in
`build/moddev/artifacts/neoforge-21.1.248-sources.jar` (LevelRenderer, RenderType,
RenderStateShard, ByteBufferBuilder, Level/ClientLevel/ClientChunkCache,
RenderLevelStageEvent) plus FML 4.0.43 `EventBusSubscriber` bytecode via `javap`.
Own test run quoted in §5. Probes in §2 were run with jshell against `build/classes/java/main`.

## Verdict table

| # | Item | Verdict | Summary |
|---|---|---|---|
| 1 | 98-check scoring parity (51 ring / 9 socket / 37 aperture + 1 support) | **OK (notes)** | Predicate-for-predicate mirror of `GateDetector.validate`, with two 1-check-scale divergences: support-under-master when the support cell holds a gate/chevron block (ISSUE-4), and unloaded chunks reading as air client-side (ISSUE-3). |
| 2 | Facing: anchor-block FACING first, player facing second | **ISSUE (MINOR)** | Scoring (band desc) rescues most wrong-anchor cases; silent no-preview rather than all-red in the remainder. But the player-facing frame can preview rings that can never form given current placement (blocks always place NORTH — pre-existing Wave-3 root cause, perpetuated here). ISSUE-5. |
| 3 | Candidate inference soundness (60 offsets × ≤2 facings, ≥3-band OR anchor-match) | **ISSUE (MAJOR)** | Straight/collinear early builds tie between interpretations and iteration order picks a wrong centre confidently (jshell evidence §2). A solid plinth under the true master breaks the tie; without it the ghost sits in the wrong place until the arc curves. ISSUE-1. |
| 4 | `AFTER_PARTICLES` stage + GAME bus registration | **OK** | Stage exists and is dispatched on the main (GAME) bus; `@EventBusSubscriber` default bus is GAME — matches, despite being implicit. |
| 5 | `renderLineBox` + `POSITION_COLOR_NORMAL`/`LINES` RenderType | **OK** | Vanilla `LINES` uses the identical format/mode/shader; `renderLineBox` emits exactly position+color+normal. Deviations (width 2.0, COLOR_WRITE, PARTICLES_TARGET) are compatible. No crash/garbage expected. |
| 6 | Pose/camera transform | **OK (nit)** | Event pose stack is identity at `AFTER_PARTICLES`; the explicit `-camera` translate is correct, not a double transform. Float precision at extreme coordinates is the only nit. |
| 7 | Perf/state: cache, 10t refresh, hint throttle, tick driver | **ISSUE (MINOR)** | Cache key is complete for scoring inputs (camera correctly excluded); no throttle map, no leak; no tick event exists (render-driven). But the actionbar hint can never fire (long overflow) — ISSUE-2. 10t placement lag acceptable. |
| 8 | Tests | **OK (gap)** | Own run: full suite 84/84, ghost 5/5. Counts are hand-derived and check out — but test 4 never asserts the inferred centre, masking ISSUE-1. |
| 9 | Lang key `ghost.hint.ring_preview` + THEME voice | **OK (nit)** | Key present and exact; terminology/palette fine; prefix style inconsistent with other keys, voice flat but acceptable for a legend. (Currently dead text — see ISSUE-2.) |

No BLOCKERs. One MAJOR (ISSUE-1, ambiguous early-build inference), four MINORs, nits noted inline.
The render layer — the highest-risk unknown going in — is sound on source evidence.

## 1. Scoring vs detector semantics parity

**Structure mirrors exactly.** `GhostPreviewScoring.evaluate`
(`GhostPreviewScoring.java:111-160`) runs the same 51 ring + 9 socket + 37 aperture + 1 support
= 98 checks as `GateDetector.validate` (`GateDetector.java:123-182`, `TOTAL_CHECKS` at :47):

- Ring cell: match iff kind `GATE` (gate block + correct FACING); `OPEN` → missing; anything else
  (stone, chevron, wrong-facing) → misplaced. Server (:126-139) counts a match only for
  `gate_block` with `facingOf(state) == facing`. Client `kindAt`
  (`ClientGhostPreview.java:208-218`) reproduces this via `instanceof GateBlock` + FACING compare.
  `instanceof` vs server's `== ModBlocks.GATE_BLOCK` is equivalent here: single registration, no
  subclasses in tree (`grep "extends GateBlock|extends ChevronBlock"` = none).
- Socket cell: identical shape with `CHEVRON` (:124-135 vs detector :141-157).
- Aperture: match iff `OPEN`, and `kindAt` maps everything non-gate/non-chevron through
  `GateDetector.isOpenAperture(state)` = `!state.isSolid()` (:217; detector :190-192). Same
  predicate both sides: air/fluids/plants open, any solid (incl. ring blocks, glass) obstructed.
  A gate block sitting in an aperture cell correctly reads `GATE*`, not `OPEN`, on both sides.
- Support: `masterY = centerY - CENTER_FROM_MASTER.v()` (center−5), checks `centerY−6`
  (`GhostPreviewScoring.java:146-147`) = block below master `(0,-5)`, same cell as detector
  `master.below()` (:171, `masterPos` :195-197).

Deviations, both small:

- **ISSUE-4 (MINOR) — support cell holding a gate/chevron block.** Server passes support on
  `support.isSolid()` (:172); a full-cube gate/chevron block under the master passes. Client
  `kindAt` returns `GATE`/`CHEVRON` for those blocks, never `SOLID`, so
  `SOLID.equals(kindAt(...))` (`GhostPreviewScoring.java:147`) fails them. One matched-check
  undercount, tie-break only, and a bizarre build state — but it is a real parity break in the
  one place the prompt asked "identical?". Fix direction: answer the support query with
  `state.isSolid()` (e.g. a dedicated lookup or a `SOLID` return for gate/chevron when queried
  as support), not via the ring-kind strings.
- **ISSUE-3 (MINOR) — unloaded chunks read as air client-side.** `ClientGhostPreview.java:139`
  calls `mc.level.getBlockState(...)` with no loaded-chunk guard (`grep hasChunk|getChunkSource`
  in the package: no hits). On `ClientLevel`, `Level.getBlockState` (`Level.java:406-412`)
  forces `getChunk(..., requireChunk=true)`, and `ClientChunkCache.getChunk` (:73-82) returns
  the all-air `emptyChunk` for unloaded/out-of-view-range chunks. So cells in chunks the client
  hasn't been sent read `OPEN`: false green "missing" (and inflated aperture matches, deflated
  support) for candidates extending past the client's loaded area. The server (`ServerLevel`)
  loads/generates on demand, so server truth differs. Realistic exposure is narrow — the anchor
  is a targeted block within reach, and normal building happens inside loaded chunks — and the
  preview is advisory only, so MINOR. Cheap guard: skip/suppress a candidate when any of its 98
  cells is in an unloaded chunk (`level.hasChunkAt(pos)`), or treat unloaded as UNKNOWN rather
  than `OPEN`/`SOLID`. Outside build height both sides return void air — parity holds there.

Aperture obstructions and missing support are counted but deliberately not outlined
(`ClientGhostPreview.java:52-53,145-148`): a complete ring with a blocked aperture shows *no*
ghost and no hint, yet still won't form. That matches SPEC §5.4's sentence (missing/misplaced
*ring* cells only), so OK-by-spec; flagged here only as a UX gap — the player gets no hint
which non-ring check is failing.

## 2. Candidate inference soundness — ISSUE-1 (MAJOR)

Candidates are generated exactly like the server's (`GhostPreviewScoring.java:78-97` vs
`GateDetector.java:88-102`): each of the 60 `BAND_OFFSETS` tried as the anchor's offset,
`center = anchor − worldDelta(offset, facing)`. Qualification is
`anchorMatches || bandMatches >= 3` (:162-164, `MIN_BAND_MATCHES=3`); ranking is band desc,
then matchedChecks desc, then anchorMatches, with iteration order breaking remaining ties
(`isBetter`, :166-174 — strict `>`, so first-seen wins ties; facings iterate in array order,
offsets in `BAND_OFFSETS` order which starts at the top rows, v=+5 first).

The problem: **placed blocks outside a candidate's 98 cells cost it nothing**, and a straight
run of blocks fits several annulus rows at once. In open air (all aperture cells open, support
air) tied candidates tie on *every* scored quantity, so the winner is whichever interpretation
is encountered first — frequently wrong. jshell probes against the compiled classes (NORTH,
no support block, snapshot lookup = air elsewhere):

- Single gate block at true offset `(−1,+4)` (world `(4,69,5)`, true centre `(5,65,5)`, the
  exact setup of test 4): best centre = `(6,64,5)` — anchor reinterpreted as `(−2,+5)`,
  `band=1, matched=38`. Wrong centre, `anchorMatches=true`.
- Bottom pair `(0,−4),(1,−4)` (true centre `(0,64,0)`): best = `(2,55,0)`, band 2.
- Bottom triple: best = `(2,55,0)`, band 3, matched 40.
- Bottom triple + one up: best = `(3,56,0)`, band 4.
- Left column pair/triple `(−5,0),(−5,1)(,(−5,2))`: best = `(−3,60,0)` / `(−3,61,0)`.

So the lone-block preview the prompt anticipated is arbitrary (mathematically unavoidable from
one block: 51 ring interpretations all score identically), but the ambiguity persists to 3–4
*collinear* blocks — precisely the natural "start at the master/plinth and run along the bottom
row" workflow. Mitigation already latent in the scoring: if a solid plinth sits under the true
master, the true candidate gains the +1 support check and wins these ties (the probes have air
support; adding `SOLID` at `(0,58)` flips the bottom-triple case to the true centre). And once
the build curves around a corner, wrong interpretations lose band matches faster than the true
one, so the ghost snaps to the right centre mid-build. The failure mode is a confidently-drawn
full ring in the wrong place early on (or flicker between interpretations), not a permanent
wrong state — hence MAJOR, not BLOCKER.

Facing does not fix this: with anchor and player facings tried (≤2), a wrong-facing anchor does
not force a wrong candidate — band score dominates list order, and `isBetter` only honours
order on exact ties. The prompt's "misplaced chevron anchor → all-red" scenario resolves
differently in practice: if ≥3 correctly-faced blocks exist and either tried facing equals
their facing, the correct frame wins on band score; if neither tried facing matches (wrong-
facing anchor + player viewing from the side, §2-facing below), correctly-faced blocks score
band 0 in both frames, `anchorMatches` is false (wrong-facing kind ≠ expected kind), and the
result is *no preview at all*, not an all-red one. A lone wrong-facing chevron adopts its own
facing frame with itself green-correct and everything else missing — defensible guidance.
All-red requires blocks of the wrong kind/facing inside the winning frame's band, which is
exactly what red is for. So: wrong-anchor behaviour is acceptable UX, undocumented in
`ClientGhostPreview` javadoc (only `GhostPreviewScoring` mentions priority order, :69).

Suggested fix (review only, not applied): require a *strictly unique* winner — track the
runner-up and suppress the preview when (band, matchedChecks) tie at the top — and/or drop the
anchor-only qualification so band ≥ 3 is always required. Suppression on ties converts
"confidently wrong" into "silent until the build disambiguates", which is the right failure
mode for a guidance overlay. Plinth/support tie-break already helps real builds; keep it.

## 3. Render correctness on 1.21.1 — OK on source evidence

Checked against `neoforge-21.1.248-sources.jar` (the exact pinned version), not compiles-green
assumptions:

- **Stage exists and fires on the GAME bus.** `RenderLevelStageEvent.Stage.AFTER_PARTICLES`
  (`RenderLevelStageEvent.java:197`, registered with null RenderType, "needs to be called
  manually"). Class javadoc (:34-35): fired on `NeoForge.EVENT_BUS` (the GAME bus), client only.
  `LevelRenderer.renderLevel` dispatches it at `LevelRenderer.java:1192` (Fabulous branch, inside
  the `PARTICLES_TARGET.setupRenderState()` region :1189-1193) and `:1210` (Fast branch) —
  exactly one per frame. `ClientGhostPreview` filters `stage != AFTER_PARTICLES` (:106).
- **Bus registration correct, if implicit.** `@EventBusSubscriber(modid, value = Dist.CLIENT)`
  (`ClientGhostPreview.java:68`) omits `bus=`; FML 4.0.43 bytecode (`javap -v`) shows the
  `bus()` annotation default is `Bus.GAME`. Matches the event's bus. (Other doomgate GAME
  subscribers spell `bus = Bus.GAME` explicitly; `ClientModEvents` uses the same implicit form.
  Style nit only.) Contrast `HorizonRenderer`, which is not an event subscriber at all — it's a
  block-entity renderer registered in `ClientModEvents.onClientSetup` — so no bus precedent
  there either way.
- **`renderLineBox` vertex format matches.** The overload used (`ClientGhostPreview.java:222-233`)
  is `renderLineBox(PoseStack, VertexConsumer, 6×double, 4×float)`
  (`LevelRenderer.java:2285-2316`), delegating to the 12/13-arg form (:2318-2366) which emits
  `addVertex(pose,…).setColor(…).setNormal(pose,…)` and nothing else — exactly
  `DefaultVertexFormat.POSITION_COLOR_NORMAL`. Vanilla `RenderType.LINES`/`lines()` uses the
  identical format + `Mode.LINES` + `RENDERTYPE_LINES_SHADER` + `VIEW_OFFSET_Z_LAYERING` +
  `TRANSLUCENT_TRANSPARENCY` + `NO_CULL` (`RenderType.java:599-613`). Ghost deviations:
  `LineStateShard(OptionalDouble.of(2.0))` (GL clamps to 1px on most drivers — author already
  notes this, :47-49; no crash), `COLOR_WRITE` instead of `COLOR_DEPTH_WRITE` (no depth write,
  depth test still on — intended see-through ordering), and `PARTICLES_TARGET` output (below).
  `create(...,1536,false,false,...)` = vanilla `lines()`'s own defaults (affectsCrumbling=false,
  sortOnUpload=false, `RenderType.java:1125-1139`).
- **PARTICLES_TARGET is safe in both graphics modes.** The shard binds the particles target
  only `if (Minecraft.useShaderTransparency())`, else binds main (`RenderStateShard.java:312-320`).
  Fabulous: particles target was just cleared + depth-copied (:1187-1188) and is composited by
  the transparency chain after weather (:1229) — ghost lines drawn there appear, depth-tested
  against copied terrain depth. Fast: shard is a no-op and lines draw to the main target.
  `getParticlesTarget()` is never dereferenced when the target doesn't exist. No NPE path.
- **Buffer sizing cannot overflow.** `ByteBufferBuilder(1536)` grows by realloc in
  `ensureCapacity` (`ByteBufferBuilder.java:41-46`); 60 boxes × 24 verts × 28 B ≈ 40 KB is fine.
  `buffers.endBatch(GHOST_LINES)` (:173) draws synchronously and closes its `Result` before
  returning; closing the scratch builder in `finally` (:174-176) afterwards is the standard
  `MultiBufferSource.immediate` pattern. `hasIssues()` guard (:145) means the buffer is never
  empty-but-drawn in the normal path.
- **Pose/camera: correct, not double-transformed.** At `AFTER_PARTICLES` dispatch the level
  `PoseStack` is identity: freshly created (:1006), push/pop balanced throughout entity/BE/
  outline rendering, and `checkPoseStack` (:1151) asserts emptiness before the outline/debug
  passes that precede dispatch. The handler does `pushPose(); translate(−cameraPos)` (:161-162)
  with `cameraPos` from `event.getCamera()` (not player eye — correct for third-person/spectator),
  then emits world-space boxes. Vertex = pose · world = world − camera, which is precisely the
  camera-relative space the modelview expects (same idiom as BE rendering at :1063). The common
  bug (forgetting the translate, or translating *and* passing camera-relative coords) is not
  present. Nit: world coords pass through `float` in `renderLineBox` (:2336-2341) — at
  |coords| ≳ 30k the box edges can jitter a few cm. Vanilla's per-cell `translate(cell−cam)`
  with 0..1 verts would avoid it; not worth an ISSUE at normal build distances.

Residual risk is therefore only visual tuning (line width, alpha over bright blocks, depth
occlusion of red cells inside stone) — manual checks §7.

## 4. Perf / state

- **Cache key complete for scoring inputs.** `heldKind|anchorXYZ|facing0,facing1`
  (`ClientGhostPreview.java:133-134`) captures everything `bestCandidate` depends on except
  world state at non-anchor cells. Camera position is correctly *absent*: the candidate is a
  world-space object; the render translate uses the live event camera every frame, so boxes
  track correctly while serving from cache. Yaw within a quadrant likewise correctly absent.
- **10-tick refresh lag is acceptable.** Placement against the *targeted* anchor usually changes
  the hitResult block (new block becomes the aimed-at cell set changes) or the anchor, forcing
  recompute next frame; placing into a non-anchor cell at a fixed anchor/facings shows stale
  cells for ≤10 ticks (0.5 s). ISSUE-6 (MINOR, borderline nit): shorten by recomputing on
  block-change events or drop `REFRESH_TICKS` to ~2 — compute is ~120 candidates × 98 reads.
  Related nit: the key lacks level/dimension identity; a same-coords/same-held/same-facing
  candidate could theoretically survive a dimension swap inside the window (in practice the
  level-null/dead/no-hit `reset()` at :111-124 fires across transitions). Include the level
  reference in the key when touching this code.
- **No tick driver exists — and that's fine.** There is no `ClientTickEvent` subscriber
  (`grep ClientTickEvent` in the package: none); the render handler itself polls game time
  (:135) and recomputes at most every 10 ticks. Per-frame cost when idle is one string concat +
  small int array. Fine.
- **Hint throttle: no map, no leak — but dead.** State is a single `lastHintCandidate` string +
  `lastHintTick` long (:98-99); nothing keyed per-candidate accumulates. However
  `lastHintTick` initialises to `Long.MIN_VALUE` (:99) and the guard is
  `now - lastHintTick >= 60` (:153): `now - Long.MIN_VALUE` overflows negative for every
  reachable `now` (verified in jshell: `1000L - Long.MIN_VALUE = -9223372036854774808`, `>= 60`
  is false), and `lastHintTick` is only assigned inside the guarded block — so
  `ghost.hint.ring_preview` **never displays**, and `reset()` (:180-185) doesn't revive it
  (it clears `lastHintCandidate` but not `lastHintTick`). **ISSUE-2 (MINOR):** the legend hint is
  dead code; preview outlines still work, player must infer colours. Fix: sentinel-guard
  (`lastHintTick == Long.MIN_VALUE || …`) or init to `−HINT_THROTTLE_TICKS`, and reset it in
  `reset()`. (The identical `Long.MIN_VALUE` pattern at :95 for `lastComputeTick` is safe only
  by short-circuit accident — `cached == null` is evaluated first at :136; fragile, worth the
  same guard.)
- **Compute cost fine, allocation churn meh (nit).** `evaluate` allocates two lists + up to 60
  `Cell`s for *every* candidate (120× per recompute, only the winner's lists are kept,
  `GhostPreviewScoring.java:106-159`), and the client lambda allocates a `BlockPos` per lookup
  (:139). ~10⁴ small allocations twice a second while aiming — negligible, noted only because a
  scoring-only first pass (counts) + winner-only cell collection is trivial if this ever gets
  hot. Also `ClientGhostPreview` is main-hand only (:116) — offhand holders get no preview
  (nit; SPEC "while holding" is ambiguous).

## 5. Tests — own run

`./gradlew test` (run by this reviewer, tree at 6ba92c0): **BUILD SUCCESSFUL, 84 tests, 0
failures, 0 errors across 10 suites** (`build/test-results/test/*.xml`), including
`GhostPreviewScoringTest` **5/5** (`facingPriorityUsesAnchorFacingWhenItWins`,
`completeRingScoresAll98ChecksWithNoIssues`, `classifiesWrongKindWrongFacingAndSocketGaps`,
`anchorThresholdAcceptsSingleCorrectAnchorAndRejectsEmptyAir`,
`infersCenterFromAnchorAndListsAllMissingCells`). Compile was `UP-TO-DATE` from the author's
build; the test task executed fresh.

Counts are genuinely hand-derived, verified independently against `GateGeometry` tables
(60 = 51 + 9, sockets ⊂ band):

- Case 1 (:52-77): anchor `BAND_OFFSETS.get(20)` = `(−3,+2)` ring cell + ring(0) + ring(5) =
  3 distinct gate cells → band 3; support solid placed at `(cx, cy−6, cz)` → matched
  `3+37+1=41`; missing 57 = 48 ring + 9 sockets. ✓ (This case passes *because* its three blocks
  are non-collinear and support favours the true centre — see ISSUE-1.)
- Case 2 (:80-115): master + ring(0..4) + sockets(1,2) = 8 matches; misplaced 4 (stone,
  wrong-facing, chevron-in-ring, gate-in-socket); missing ring 42 = 51−6−3, socket 6 = 9−2−1;
  8+48+4 = 60 ✓.
- Case 3 (:118-137): full ring → 60 band, `51+9+37+1=98`, no issues ✓.
- Case 5 (:158-174): EAST geometry wins 4–0 on band score (name says "priority" but it tests
  scoring, not list order — priority only matters on exact ties, untested).

**Test gap (MINOR, enables ISSUE-1):** case 4 (:139-155) asserts `anchorMatches` and
`bandMatches==1` for the single-block scenario but never asserts `centerX/Y/Z` — and per §2
the returned centre is in fact wrong for that setup. The test as written enshrines "any centre
will do". Also the snapshot lookup ignores `expectedFacing` (:43-45), so client `kindAt`'s
FACING discrimination (the part that mirrors detector :127/:145) is untestable in this suite by
construction; no tie/ambiguity, socket-anchor, support-as-gate-block, or duplicate-facing
cases. Add centre assertions + a collinear-pairs/triples case (expecting suppression once
ISSUE-1 is fixed) when fixing.

## 6. Lang key / THEME voice — OK (nit)

`ghost.hint.ring_preview` present at `en_us.json:40` and the lookup string matches exactly
(`ClientGhostPreview.java:156`). Text: *"Missing ring segments glow green; locksockets glow
bright green; misplaced cells glow red."* Terminology ("locksockets") matches THEME §1/§5;
colours are green-dominant for the two greens (`G>B>R` holds: ring `#33FF66`, socket ≈ `#2ED47A`
≈ THEME emerald `#2FD47A`; red `#FF3830` vs fault crimson `#C83232` — brighter, acceptable for
an outline). No forbidden proper nouns. Nits: key lacks the `doomgate.` prefix used by sibling
keys (`message.doomgate.*`, `gui.doomgate.*`), and the register is flat-instructional rather
than imperious-monarch — acceptable for an actionbar legend, though a decretal phrasing would
fit THEME §5 better. All moot until ISSUE-2 is fixed (hint currently never shows).

## 7. Manual client checks (consolidated — headless cannot cover these)

1. Partial NORTH ring in the XY plane (placed blocks, the common path): green missing ring
   cells, brighter-green sockets, red for stone/wrong-facing/swapped cells, no outline on
   correctly placed cells. †
2. Graphics mode **Fabulous** and **Fast**: ghost visible in both, nothing garbled/missing
   after dimension loads (exercises both `AFTER_PARTICLES` dispatch branches + the
   `PARTICLES_TARGET` guard). †
3. Early build, plinth-first vs no-plinth: with solid support under the master the ghost should
   track the intended centre from the bottom row up; without it, expect wrong centre/flicker
   for 1–4 collinear bottom/left-column blocks (ISSUE-1) until the arc curves. †
4. Complete ring: no ghost. Ring complete but aperture blocked or support missing: still no
   ghost and gate stays INVALID (by spec; confirm no misleading green). †
5. Chunk-edge build (ring straddling the edge of client-loaded chunks / low render distance):
   watch for false-green cells in unloaded chunks (ISSUE-3). †
6. Wrong-facing anchor via `/setblock` (survival placement is always NORTH, see ISSUE-5):
   lone east-facing chevron → ghost adopts east frame, self not red; add north-faced blocks →
   ghost snaps north. Player viewing a stone anchor from the side → likely no preview (§2). †
7. Non-NORTH ring plane (ZY plane) from a stone/plinth anchor: preview may show an east/south
   frame that placed blocks (always NORTH) can never satisfy (ISSUE-5) — confirm behaviour
   before deciding the upstream placement-facing fix. †
8. Actionbar hint: currently **never** appears (ISSUE-2) — re-check after fix: once per
   candidate, ≥60t throttle, no spam while sweeping anchor across a partial ring. †
9. Placement immediacy: drop a block into a ghost cell while holding aim steady — cell should
   clear within ≤10 ticks (ISSUE-6). Offhand hold → no preview (expected, main-hand only). †
10. Far-from-origin build (|x|,|z| ≳ 30,000): outline jitter check (float precision nit, §3).

† = expected to expose the linked ISSUE; run after fixes to confirm resolution.

## Issue index

| ID | Sev | Location | One-liner |
|---|---|---|---|
| ISSUE-1 | MAJOR | `GhostPreviewScoring.java:162-174` (+ test `:139-155`) | Tied early-build candidates resolve by iteration order to a wrong centre (1–4 collinear blocks, no plinth); suppress on ties / drop anchor-only qualification. |
| ISSUE-2 | MINOR | `ClientGhostPreview.java:99,153,180-185` | `now - Long.MIN_VALUE` overflow → legend hint never fires. |
| ISSUE-3 | MINOR | `ClientGhostPreview.java:139` | Unloaded client chunks read as air → false missing/aperture parity break near chunk edges; no `hasChunkAt` guard. |
| ISSUE-4 | MINOR | `GhostPreviewScoring.java:147` + `ClientGhostPreview.java:208-218` vs `GateDetector.java:172` | Gate/chevron block as support cell: server `isSolid()` passes, client `SOLID.equals(kind)` fails (1 check). |
| ISSUE-5 | MINOR | `ClientGhostPreview.java:127-131`; root cause `GateBlock.java:44-47`, `ChevronBlock.java:30-33` (no `getStateForPlacement` → always NORTH) | Player-facing frames preview rings current placement can never form; wrong-facing-anchor UX itself is fine (no-preview, not all-red). |
| ISSUE-6 | MINOR/nit | `ClientGhostPreview.java:133-136` | ≤10t stale cells at fixed anchor; cache key lacks level/dimension. |

Verdict: **request changes** — fix ISSUE-1 (suppress ambiguous candidates) and ISSUE-2 (hint
sentinel) before treating the preview as build guidance; ISSUE-3/4 are cheap parity guards to
fold into the same pass. Render stage/bus/format/pose audit (§3) is clean on 1.21.1 sources.
