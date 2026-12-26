package io.github.lo3chan.doomgate.client.ghostpreview;

import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.CHEVRON;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.GATE;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.GATE_WRONG_FACING;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.NO_HINT_TICK;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.OPEN;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.SOLID;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.SUPPORT_QUERY;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.UNKNOWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.Candidate;
import io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.CellKind;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Headless, pure-Java tests for client ghost-preview candidate inference and cell classification.
 */
class GhostPreviewScoringTest {

    private record Pos(int x, int y, int z) {
    }

    /** Stateless snapshot lookup; absent cells are open air, mirroring GateDetector's aperture rule. */
    private static final class Snapshot {
        final Map<Pos, String> cells = new HashMap<>();

        void put(int x, int y, int z, String kind) {
            cells.put(new Pos(x, y, z), kind);
        }

        void putLocal(int cx, int cy, int cz, int facing, Offset offset, String kind) {
            int[] d = GateGeometry.worldDelta(offset, facing);
            put(cx + d[0], cy + d[1], cz + d[2], kind);
        }

        /** Wraps the snapshot with a set of positions whose client chunk is unloaded (UNKNOWN). */
        GhostPreviewScoring.KindLookup lookupWithUnloaded(java.util.Set<Pos> unloaded) {
            return (x, y, z, expectedFacing) -> {
                Pos pos = new Pos(x, y, z);
                if (unloaded.contains(pos)) {
                    return UNKNOWN;
                }
                return kindAt(x, y, z, expectedFacing);
            };
        }

        /**
         * Snapshot lookup: absent cells are open air, and a SUPPORT_QUERY answers solidity
         * (any non-open block kind is solid, mirroring GateDetector's {@code support.isSolid()}).
         */
        private String kindAt(int x, int y, int z, int expectedFacing) {
            String kind = cells.getOrDefault(new Pos(x, y, z), OPEN);
            if (expectedFacing == SUPPORT_QUERY) {
                return OPEN.equals(kind) ? OPEN : SOLID;
            }
            return kind;
        }

        GhostPreviewScoring.KindLookup lookup() {
            return this::kindAt;
        }
    }

    private static final int NORTH = GateGeometry.FACE_NORTH;
    private static final int EAST = GateGeometry.FACE_EAST;

    @Test
    void infersCenterFromAnchorAndListsAllMissingCells() {
        int cx = 100, cy = 64, cz = -40;
        Offset anchorOffset = GateGeometry.BAND_OFFSETS.get(20);
        int[] ad = GateGeometry.worldDelta(anchorOffset, NORTH);
        int ax = cx + ad[0], ay = cy + ad[1], az = cz + ad[2];

        Snapshot snap = new Snapshot();
        snap.put(ax, ay, az, GATE);
        snap.putLocal(cx, cy, cz, NORTH, GateGeometry.RING_OFFSETS.get(0), GATE);
        snap.putLocal(cx, cy, cz, NORTH, GateGeometry.RING_OFFSETS.get(5), GATE);
        snap.put(cx, cy - 6, cz, SOLID); // support below master (0,-5)

        Candidate best = GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(cx, best.centerX());
        assertEquals(cy, best.centerY());
        assertEquals(cz, best.centerZ());
        assertEquals(NORTH, best.facing());
        assertTrue(best.anchorMatches());
        assertEquals(3, best.bandMatches());
        assertEquals(3 + 37 + 1, best.matchedChecks());
        assertEquals(57, best.missing().size());
        assertTrue(best.misplaced().isEmpty());
        assertEquals(48, best.missing().stream().filter(c -> c.kind() == CellKind.RING_MISSING).count());
        assertEquals(9, best.missing().stream().filter(c -> c.kind() == CellKind.SOCKET_MISSING).count());
    }

    @Test
    void classifiesWrongKindWrongFacingAndSocketGaps() {
        int cx = 0, cy = 70, cz = 0;
        Offset anchorOffset = GateGeometry.MASTER_OFFSET;
        int[] ad = GateGeometry.worldDelta(anchorOffset, NORTH);
        int ax = cx + ad[0], ay = cy + ad[1], az = cz + ad[2];

        Snapshot snap = new Snapshot();
        snap.put(ax, ay, az, GATE); // anchor at master
        for (int i = 0; i < 5; i++) {
            snap.putLocal(cx, cy, cz, NORTH, GateGeometry.RING_OFFSETS.get(i), GATE);
        }
        snap.put(cx, cy - 6, cz, SOLID); // solid support under master
        snap.putLocal(cx, cy, cz, NORTH, GateGeometry.RUNE_SOCKET_OFFSETS.get(1), CHEVRON);
        snap.putLocal(cx, cy, cz, NORTH, GateGeometry.RUNE_SOCKET_OFFSETS.get(2), CHEVRON);
        Offset ringA = GateGeometry.RING_OFFSETS.get(11);
        Offset ringB = GateGeometry.RING_OFFSETS.get(12);
        Offset ringC = GateGeometry.RING_OFFSETS.get(13);
        Offset socket = GateGeometry.RUNE_SOCKET_OFFSETS.get(0);
        snap.putLocal(cx, cy, cz, NORTH, ringA, SOLID);           // stone where ring block belongs
        snap.putLocal(cx, cy, cz, NORTH, ringB, GATE_WRONG_FACING); // wrong FACING
        snap.putLocal(cx, cy, cz, NORTH, ringC, CHEVRON);          // swapped socket block
        snap.putLocal(cx, cy, cz, NORTH, socket, GATE);            // ring block in socket cell

        Candidate best = GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(cx, best.centerX());
        assertEquals(cy, best.centerY());
        assertEquals(cz, best.centerZ());
        assertEquals(8, best.bandMatches());
        assertEquals(8 + 37 + 1, best.matchedChecks());
        assertEquals(4, best.misplaced().size());
        assertEquals(42, best.missing().stream().filter(c -> c.kind() == CellKind.RING_MISSING).count());
        assertEquals(6, best.missing().stream().filter(c -> c.kind() == CellKind.SOCKET_MISSING).count());
        assertEquals(3, best.misplaced().stream().filter(c -> c.kind() == CellKind.RING_MISPLACED).count());
        assertEquals(1, best.misplaced().stream().filter(c -> c.kind() == CellKind.SOCKET_MISPLACED).count());
    }

    @Test
    void completeRingScoresAll98ChecksWithNoIssues() {
        int cx = -12, cy = 80, cz = 33;
        Snapshot snap = new Snapshot();
        for (Offset o : GateGeometry.RING_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, GATE);
        }
        for (Offset o : GateGeometry.RUNE_SOCKET_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, CHEVRON);
        }
        snap.put(cx, cy - 6, cz, SOLID);

        Offset anchorOffset = GateGeometry.MASTER_OFFSET;
        int[] ad = GateGeometry.worldDelta(anchorOffset, NORTH);
        Candidate best = GhostPreviewScoring.bestCandidate(
                cx + ad[0], cy + ad[1], cz + ad[2], new int[] {NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(60, best.bandMatches());
        assertEquals(51 + 9 + 37 + 1, best.matchedChecks());
        assertFalse(best.hasIssues());
    }

    @Test
    void ambiguousSingleAnchorIsSuppressedAndEmptyAirRejects() {
        // Review §2 jshell case: lone gate at (-1,+4) from true center (5,65,5).
        int cx = 5, cy = 65, cz = 5;
        Offset offset = GateGeometry.RING_OFFSETS.get(7);
        int[] d = GateGeometry.worldDelta(offset, NORTH);
        int ax = cx + d[0], ay = cy + d[1], az = cz + d[2];

        Snapshot empty = new Snapshot();
        assertNull(GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, empty.lookup()));

        // 51 ring interpretations tie identically; no arbitrary iteration-order winner.
        empty.put(ax, ay, az, GATE);
        assertNull(GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, empty.lookup()));
    }

    @Test
    void facingPriorityUsesAnchorFacingWhenItWins() {
        int cx = 0, cy = 64, cz = 0;
        Offset anchorOffset = GateGeometry.MASTER_OFFSET;
        int[] ad = GateGeometry.worldDelta(anchorOffset, EAST);
        int ax = cx + ad[0], ay = cy + ad[1], az = cz + ad[2];

        Snapshot snap = new Snapshot();
        snap.put(ax, ay, az, GATE);
        for (int i = 0; i < 3; i++) {
            snap.putLocal(cx, cy, cz, EAST, GateGeometry.RING_OFFSETS.get(i), GATE);
        }
        // Solid plinth disambiguates the three shifted top-row EAST centres so EAST wins uniquely.
        snap.put(cx, cy - 6, cz, SOLID);

        Candidate best = GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {EAST, NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(cx, best.centerX());
        assertEquals(cy, best.centerY());
        assertEquals(cz, best.centerZ());
        assertEquals(EAST, best.facing());
        assertEquals(4, best.bandMatches());
    }

    /** Review §2 collinear-jshell cases: 1–4 straight blocks without a plinth are ambiguous. */
    @Test
    void collinearEarlyBuildsWithoutPlinthAreSuppressed() {
        int cx = 0, cy = 64, cz = 0;
        // Bottom pair (0,-4),(1,-4)
        assertNull(collinearCandidate(new int[][] {{0, -4}, {1, -4}}, cx, cy, cz, false));
        // Bottom triple (-1,-4),(0,-4),(1,-4)
        assertNull(collinearCandidate(new int[][] {{-1, -4}, {0, -4}, {1, -4}}, cx, cy, cz, false));
        // Bottom triple + one up
        assertNull(collinearCandidate(new int[][] {{-1, -4}, {0, -4}, {1, -4}, {0, -3}}, cx, cy, cz, false));
        // Left column pair / triple
        assertNull(collinearCandidate(new int[][] {{-5, 0}, {-5, 1}}, cx, cy, cz, false));
        assertNull(collinearCandidate(new int[][] {{-5, 0}, {-5, 1}, {-5, 2}}, cx, cy, cz, false));
    }

    @Test
    void solidPlinthBreaksBottomTripleTieAndPicksTrueCenter() {
        int cx = 0, cy = 64, cz = 0;
        Candidate best = collinearCandidate(
                new int[][] {{-1, -4}, {0, -4}, {1, -4}}, cx, cy, cz, true);
        assertNotNull(best);
        assertEquals(cx, best.centerX());
        assertEquals(cy, best.centerY());
        assertEquals(cz, best.centerZ());
        assertEquals(NORTH, best.facing());
        assertEquals(3, best.bandMatches());
        assertEquals(3 + 37 + 1, best.matchedChecks());
    }

    private static Candidate collinearCandidate(int[][] localCells, int cx, int cy, int cz, boolean plinth) {
        Snapshot snap = new Snapshot();
        for (int[] uv : localCells) {
            int[] d = GateGeometry.worldDelta(new Offset(uv[0], uv[1]), NORTH);
            snap.put(cx + d[0], cy + d[1], cz + d[2], GATE);
        }
        if (plinth) {
            snap.put(cx, cy - 6, cz, SOLID); // block below master (0,-5)
        }
        int[] anchorDelta = GateGeometry.worldDelta(new Offset(localCells[0][0], localCells[0][1]), NORTH);
        return GhostPreviewScoring.bestCandidate(
                cx + anchorDelta[0], cy + anchorDelta[1], cz + anchorDelta[2],
                new int[] {NORTH}, snap.lookup());
    }

    @Test
    void uniqueTopCandidateWinsEvenWhenLowerTiesExist() {
        // Many shifted interpretations tie low at (band=1, checks=38); the plinth-backed true
        // center strictly beats them all and must clear any earlier ambiguity flag.
        GhostPreviewScoring.KindLookup lookup = (x, y, z, expectedFacing) -> {
            if (expectedFacing == SUPPORT_QUERY) {
                return x == 0 && y == 58 && z == 0 ? SOLID : OPEN;
            }
            if ((x == 0 && y == 59 && z == 0) || (x == 1 && y == 60 && z == 0)) {
                return GATE;
            }
            return OPEN;
        };
        Candidate best = GhostPreviewScoring.bestCandidate(0, 59, 0, new int[] {NORTH}, lookup);
        assertNotNull(best);
        assertEquals(0, best.centerX());
        assertEquals(64, best.centerY());
        assertEquals(0, best.centerZ());
        assertEquals(2, best.bandMatches());
        assertEquals(2 + 37 + 1, best.matchedChecks());
    }

    @Test
    void unloadedCellsAreExcludedFromCountsAndOverlay() {
        int cx = 10, cy = 64, cz = 10;
        Snapshot snap = new Snapshot();
        for (Offset o : GateGeometry.RING_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, GATE);
        }
        for (Offset o : GateGeometry.RUNE_SOCKET_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, CHEVRON);
        }
        snap.put(cx, cy - 6, cz, SOLID);

        Offset unknownRing = GateGeometry.RING_OFFSETS.get(0);
        Offset unknownAperture = GateGeometry.APERTURE_OFFSETS.get(0);
        int[] rd = GateGeometry.worldDelta(unknownRing, NORTH);
        int[] ad = GateGeometry.worldDelta(unknownAperture, NORTH);
        java.util.Set<Pos> unloaded = java.util.Set.of(
                new Pos(cx + rd[0], cy + rd[1], cz + rd[2]),
                new Pos(cx + ad[0], cy + ad[1], cz + ad[2]));
        GhostPreviewScoring.KindLookup lookup = snap.lookupWithUnloaded(unloaded);

        Offset anchorOffset = GateGeometry.MASTER_OFFSET;
        int[] md = GateGeometry.worldDelta(anchorOffset, NORTH);
        Candidate evaluated = GhostPreviewScoring.evaluate(
                cx, cy, cz, NORTH, anchorOffset, lookup);
        assertEquals(59, evaluated.bandMatches()); // 60 band cells minus 1 unloaded ring cell
        assertEquals(51 + 9 + 37 + 1 - 2, evaluated.matchedChecks());
        assertEquals(0, evaluated.missing().size());
        assertEquals(0, evaluated.misplaced().size());

        Candidate best = GhostPreviewScoring.bestCandidate(
                cx + md[0], cy + md[1], cz + md[2], new int[] {NORTH}, lookup);
        assertNotNull(best);
        assertEquals(cx, best.centerX());
        assertEquals(cy, best.centerY());
        assertEquals(cz, best.centerZ());
        assertEquals(59, best.bandMatches());
    }

    @Test
    void gateBlockAsSupportCountsSolidLikeServerDetector() {
        int cx = 3, cy = 72, cz = -7;
        Snapshot snap = new Snapshot();
        for (Offset o : GateGeometry.RING_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, GATE);
        }
        for (Offset o : GateGeometry.RUNE_SOCKET_OFFSETS) {
            snap.putLocal(cx, cy, cz, NORTH, o, CHEVRON);
        }
        snap.put(cx, cy - 6, cz, GATE); // gate_block is solid -> server support check passes

        Offset anchorOffset = GateGeometry.MASTER_OFFSET;
        int[] md = GateGeometry.worldDelta(anchorOffset, NORTH);
        Candidate best = GhostPreviewScoring.bestCandidate(
                cx + md[0], cy + md[1], cz + md[2], new int[] {NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(60, best.bandMatches());
        assertEquals(51 + 9 + 37 + 1, best.matchedChecks());
        assertFalse(best.hasIssues());
    }

    @Test
    void hintThrottleFiresOnFirstSightWithoutOverflowAndRespectsCooldown() {
        int throttle = 60;
        assertFalse(GhostPreviewScoring.shouldShowHint(null, null, 1000L, NO_HINT_TICK, throttle));
        assertTrue(GhostPreviewScoring.shouldShowHint("c1", null, 1000L, NO_HINT_TICK, throttle));
        assertFalse(GhostPreviewScoring.shouldShowHint("c1", "c1", 5000L, 1000L, throttle));
        assertFalse(GhostPreviewScoring.shouldShowHint("c2", "c1", 1059L, 1000L, throttle));
        assertTrue(GhostPreviewScoring.shouldShowHint("c2", "c1", 1060L, 1000L, throttle));
        // Clock reset / non-monotonic game time cannot fire a hint.
        assertFalse(GhostPreviewScoring.shouldShowHint("c3", "c2", 900L, 1060L, throttle));
        // Reset sentinel re-enables the first-fire path immediately.
        assertTrue(GhostPreviewScoring.shouldShowHint("c3", null, 1L, NO_HINT_TICK, throttle));
    }
}
