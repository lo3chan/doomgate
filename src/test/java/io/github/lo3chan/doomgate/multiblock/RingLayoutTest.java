package io.github.lo3chan.doomgate.multiblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure offset-set logic for the ring layout (which cells are gate_block, which are
 * chevron_block, which are aperture, and where the master sits). Minecraft-dependent
 * layout validation (actual BlockStates / FACING / BE formation) belongs in GameTests.
 */
class RingLayoutTest {

    @Test
    void ringAndSocketsPartitionBand() {
        Set<Offset> ring = new HashSet<>(GateGeometry.RING_OFFSETS);
        Set<Offset> sockets = new HashSet<>(GateGeometry.RUNE_SOCKET_OFFSETS);
        Set<Offset> band = new HashSet<>(GateGeometry.BAND_OFFSETS);

        assertTrue(ring.stream().noneMatch(sockets::contains), "ring and sockets disjoint");
        Set<Offset> union = new HashSet<>(ring);
        union.addAll(sockets);
        assertEquals(band, union, "band = 51 gate_block + 9 chevron_block cells");
        assertEquals(51, ring.size());
        assertEquals(9, sockets.size());
        assertEquals(60, band.size());
    }

    @Test
    void noPlacementOverlapsApertureOrExceeds11x11() {
        Set<Offset> aperture = new HashSet<>(GateGeometry.APERTURE_OFFSETS);
        for (Offset o : GateGeometry.BAND_OFFSETS) {
            assertFalse(aperture.contains(o), "band cell inside aperture: " + o);
            assertTrue(Math.abs(o.u()) <= 5 && Math.abs(o.v()) <= 5, "band cell within 11x11: " + o);
            assertTrue(!o.equals(new Offset(0, 0)), "center never part of band");
        }
    }

    @Test
    void socketOrderFollowsSpecTableAndAngularSpacing() {
        // index 0 is the top locking socket holding the Point of Origin
        assertEquals(new Offset(0, 4), GateGeometry.RUNE_SOCKET_OFFSETS.get(0));
        Set<Integer> indices = new HashSet<>();
        for (Offset s : GateGeometry.RUNE_SOCKET_OFFSETS) {
            int idx = GateGeometry.socketIndex(s);
            assertTrue(idx >= 0 && idx < 9, "socket index in 0..8");
            assertTrue(indices.add(idx), "indices unique");
        }
        assertEquals(9, indices.size());
        assertEquals(-1, GateGeometry.socketIndex(new Offset(0, 0)));
        assertEquals(-1, GateGeometry.socketIndex(GateGeometry.MASTER_OFFSET));

        // Sockets 1..8 match round(4.5*cos(theta)), round(4.5*sin(theta)) with theta = 90 - 40k.
        // (Socket 0 is deliberately at (0,4) instead of the rounded (0,5), per SPEC §5.3.)
        for (int k = 1; k < 9; k++) {
            double theta = Math.toRadians(90.0 - 40.0 * k);
            int u = (int) Math.round(4.5 * Math.cos(theta));
            int v = (int) Math.round(4.5 * Math.sin(theta));
            assertEquals(new Offset(u, v), GateGeometry.RUNE_SOCKET_OFFSETS.get(k),
                    "socket " + k + " formula match");
        }
    }

    @Test
    void masterIsBottomCenterRingCell() {
        assertEquals(new Offset(0, -5), GateGeometry.masterOffset());
        assertTrue(GateGeometry.isRing(GateGeometry.masterOffset()), "master is a gate_block cell");
        // bottom band row v=-5 has 5 cells; master is the middle one
        int bottomRow = 0;
        for (Offset o : GateGeometry.BAND_OFFSETS) {
            if (o.v() == -5) {
                bottomRow++;
            }
        }
        assertEquals(5, bottomRow);
        // every socket lies on distinct side/top rows, never on the bottom master row
        for (Offset s : GateGeometry.RUNE_SOCKET_OFFSETS) {
            assertTrue(s.v() > -5, "no socket on bottom row (SPEC: deliberately no bottom socket)");
        }
    }

    @Test
    void socketToRingCountsForEachRow() {
        Map<Integer, Integer> ringPerRow = new HashMap<>();
        for (Offset o : GateGeometry.RING_OFFSETS) {
            ringPerRow.merge(o.v(), 1, Integer::sum);
        }
        // Band row widths: 5,7,6,6,4,4,4,6,6,7,5 (v=+5..-5).
        // Sockets at v=+4 (0,4), v=+3 (3,3 & -3,3), v=+1 (4,1 & -4,1),
        // v=-2 (4,-2 & -4,-2), v=-4 (2,-4 & -2,-4).
        assertEquals(5, ringPerRow.get(5));
        assertEquals(6, ringPerRow.get(4));
        assertEquals(4, ringPerRow.get(3));
        assertEquals(6, ringPerRow.get(2));
        assertEquals(2, ringPerRow.get(1));
        assertEquals(4, ringPerRow.get(0));
        assertEquals(4, ringPerRow.get(-1));
        assertEquals(4, ringPerRow.get(-2));
        assertEquals(6, ringPerRow.get(-3));
        assertEquals(5, ringPerRow.get(-4));
        assertEquals(5, ringPerRow.get(-5));
        int total = ringPerRow.values().stream().mapToInt(Integer::intValue).sum();
        assertEquals(51, total);
    }
}
