package io.github.lo3chan.doomgate.client.ghostpreview;

import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.CHEVRON;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.GATE;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.GATE_WRONG_FACING;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.OPEN;
import static io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.SOLID;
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

        GhostPreviewScoring.KindLookup lookup() {
            return (x, y, z, expectedFacing) -> cells.getOrDefault(new Pos(x, y, z), OPEN);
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
    void anchorThresholdAcceptsSingleCorrectAnchorAndRejectsEmptyAir() {
        int cx = 5, cy = 65, cz = 5;
        Offset offset = GateGeometry.RING_OFFSETS.get(7);
        int[] d = GateGeometry.worldDelta(offset, NORTH);
        int ax = cx + d[0], ay = cy + d[1], az = cz + d[2];

        Snapshot empty = new Snapshot();
        assertNull(GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, empty.lookup()));

        // Even without 3 matching band cells, a correctly typed anchor qualifies.
        empty.put(ax, ay, az, GATE);
        Candidate single = GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {NORTH}, empty.lookup());
        assertNotNull(single);
        assertTrue(single.anchorMatches());
        assertEquals(1, single.bandMatches());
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

        Candidate best = GhostPreviewScoring.bestCandidate(ax, ay, az, new int[] {EAST, NORTH}, snap.lookup());
        assertNotNull(best);
        assertEquals(EAST, best.facing());
        assertEquals(4, best.bandMatches());
    }
}
