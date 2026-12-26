package io.github.lo3chan.doomgate.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit tests for the SPEC §5.3 geometry tables and §5.1/§5.2 formulas.
 * No Minecraft bootstrap required.
 */
class GateGeometryTest {

    @Test
    void bandHas60UniqueCellsMatchingAnnulusFormula() {
        assertEquals(60, GateGeometry.BAND_OFFSETS.size(), "60-cell band");
        assertEquals(60, new HashSet<>(GateGeometry.BAND_OFFSETS).size(), "band cells distinct");

        Set<Offset> formula = new HashSet<>();
        for (int v = -5; v <= 5; v++) {
            for (int u = -5; u <= 5; u++) {
                double d = Math.hypot(u, v);
                if (d > 3.5 && d <= 5.5) {
                    formula.add(new Offset(u, v));
                }
            }
        }
        assertEquals(60, formula.size(), "formula sanity");
        assertEquals(formula, new HashSet<>(GateGeometry.BAND_OFFSETS), "hardcoded band == 3.5 < hypot <= 5.5");
    }

    @Test
    void ringHas51CellsAndIsBandMinusSockets() {
        assertEquals(51, GateGeometry.RING_OFFSETS.size(), "51 gate_block cells");
        assertEquals(51, new HashSet<>(GateGeometry.RING_OFFSETS).size(), "ring cells distinct");

        Set<Offset> expectedRing = new HashSet<>(GateGeometry.BAND_OFFSETS);
        expectedRing.removeAll(new HashSet<>(GateGeometry.RUNE_SOCKET_OFFSETS));
        assertEquals(expectedRing, new HashSet<>(GateGeometry.RING_OFFSETS));
        assertEquals(51, expectedRing.size());

        for (Offset offset : GateGeometry.RING_OFFSETS) {
            assertFalse(GateGeometry.isSocket(offset), "ring cell must not be a socket: " + offset);
            assertTrue(GateGeometry.isRing(offset));
            assertTrue(GateGeometry.isBand(offset));
        }
    }

    @Test
    void socketsAre9DistinctBandCellsWithExpectedOrderAndDistances() {
        List<Offset> sockets = GateGeometry.RUNE_SOCKET_OFFSETS;
        assertEquals(9, sockets.size(), "9 locksockets");
        assertEquals(9, new HashSet<>(sockets).size(), "sockets distinct");

        assertEquals(new Offset(0, 4), sockets.get(0), "index 0 is top locking socket (PoO)");
        List<Offset> expected = List.of(
                new Offset(0, 4), new Offset(3, 3), new Offset(4, 1),
                new Offset(4, -2), new Offset(2, -4), new Offset(-2, -4),
                new Offset(-4, -2), new Offset(-4, 1), new Offset(-3, 3));
        assertEquals(expected, sockets, "socket table exact (SPEC §5.3)");

        for (int i = 0; i < sockets.size(); i++) {
            Offset s = sockets.get(i);
            assertTrue(GateGeometry.isBand(s), "socket must be in band: " + s);
            assertTrue(GateGeometry.isSocket(s));
            assertFalse(GateGeometry.isRing(s), "socket replaces a ring cell, must not be in ring set");
            assertEquals(i, GateGeometry.socketIndex(s));
            double d = Math.hypot(s.u(), s.v());
            // SPEC quotes the rounded upper bound 4.472; exact sqrt(20) = 4.47213595...
            assertTrue(d >= 4.0 && d <= Math.sqrt(20.0) + 1e-9,
                    "socket distance from center in [4.0, sqrt(20)=~4.472], got " + d + " at " + s);
        }
    }

    @Test
    void apertureHas37CellsDisjointFromBand() {
        assertEquals(37, GateGeometry.APERTURE_OFFSETS.size(), "37 aperture cells");
        assertEquals(37, new HashSet<>(GateGeometry.APERTURE_OFFSETS).size(), "aperture cells distinct");

        Set<Offset> formula = new HashSet<>();
        for (int v = -7; v <= 7; v++) {
            for (int u = -7; u <= 7; u++) {
                if (Math.hypot(u, v) <= 3.5) {
                    formula.add(new Offset(u, v));
                }
            }
        }
        assertEquals(37, formula.size());
        assertEquals(formula, new HashSet<>(GateGeometry.APERTURE_OFFSETS), "aperture == hypot <= 3.5");

        Set<Offset> band = new HashSet<>(GateGeometry.BAND_OFFSETS);
        for (Offset a : GateGeometry.APERTURE_OFFSETS) {
            assertTrue(GateGeometry.isAperture(a));
            assertFalse(band.contains(a), "aperture cell must not be in band: " + a);
            assertTrue(Math.hypot(a.u(), a.v()) <= 3.5);
        }
        // Row widths 3,5,7,7,7,5,3 for v=+3..-3
        int[] expectedWidths = {3, 5, 7, 7, 7, 5, 3};
        int index = 0;
        for (int v = 3; v >= -3; v--) {
            int width = 0;
            for (int u = -3; u <= 3; u++) {
                if (formula.contains(new Offset(u, v))) {
                    width++;
                }
            }
            assertEquals(expectedWidths[index++], width, "aperture row width at v=" + v);
        }
    }

    @Test
    void fourFoldRotationClosesBandAndAperture() {
        Set<Offset> band = new HashSet<>(GateGeometry.BAND_OFFSETS);
        Set<Offset> aperture = new HashSet<>(GateGeometry.APERTURE_OFFSETS);

        for (Offset o : band) {
            for (int turns = 1; turns <= 4; turns++) {
                Offset r = GateGeometry.rotate(o, turns);
                assertTrue(band.contains(r), "band rotated by " + turns * 90 + " deg leaves band: " + r);
            }
        }
        for (Offset o : aperture) {
            for (int turns = 1; turns <= 4; turns++) {
                Offset r = GateGeometry.rotate(o, turns);
                assertTrue(aperture.contains(r), "aperture rotated by " + turns * 90 + " deg leaves aperture: " + r);
            }
        }
        // rotating all cells gives exactly the same sets
        assertEquals(band, rotateAll(band, 1));
        assertEquals(aperture, rotateAll(aperture, 1));
        assertEquals(band, rotateAll(band, 2));
        assertEquals(band, rotateAll(band, 3));
        // mirror (u -> -u) keeps band/aperture invariant too
        assertEquals(band, mirrorAll(band));
        assertEquals(aperture, mirrorAll(aperture));
    }

    @Test
    void masterAndCenterRelations() {
        Offset master = GateGeometry.MASTER_OFFSET;
        assertEquals(new Offset(0, -5), master, "master at (0,-5)");
        assertTrue(GateGeometry.isRing(master), "master cell is a gate_block ring cell");
        assertTrue(GateGeometry.isBand(master));
        assertFalse(GateGeometry.isSocket(master), "master must not be a socket");
        assertTrue(GateGeometry.isAperture(new Offset(0, 0)), "center is an aperture cell");
        assertFalse(GateGeometry.isBand(new Offset(0, 0)));

        Offset centerFromMaster = GateGeometry.CENTER_FROM_MASTER;
        assertEquals(new Offset(0, 5), centerFromMaster);
        assertEquals(new Offset(0, 0), new Offset(master.u() + centerFromMaster.u(), master.v() + centerFromMaster.v()));
        assertEquals(5, GateGeometry.centerFromMasterDelta()[1]);
        assertEquals(0, GateGeometry.centerFromMasterDelta()[0]);
        assertEquals(0, GateGeometry.centerFromMasterDelta()[2]);
    }

    @Test
    void frameVectorsMatchMinecraftHorizontalFacing() {
        // NORTH: n=(0,-1), right=EAST=(+1,0)
        assertEquals(0, GateGeometry.normalX(GateGeometry.FACE_NORTH));
        assertEquals(-1, GateGeometry.normalZ(GateGeometry.FACE_NORTH));
        assertEquals(1, GateGeometry.rightX(GateGeometry.FACE_NORTH));
        assertEquals(0, GateGeometry.rightZ(GateGeometry.FACE_NORTH));
        // EAST: n=(+1,0), right=SOUTH=(0,+1)
        assertEquals(1, GateGeometry.normalX(GateGeometry.FACE_EAST));
        assertEquals(0, GateGeometry.normalZ(GateGeometry.FACE_EAST));
        assertEquals(0, GateGeometry.rightX(GateGeometry.FACE_EAST));
        assertEquals(1, GateGeometry.rightZ(GateGeometry.FACE_EAST));
        // SOUTH: n=(0,+1), right=WEST=(-1,0)
        assertEquals(0, GateGeometry.normalX(GateGeometry.FACE_SOUTH));
        assertEquals(1, GateGeometry.normalZ(GateGeometry.FACE_SOUTH));
        assertEquals(-1, GateGeometry.rightX(GateGeometry.FACE_SOUTH));
        assertEquals(0, GateGeometry.rightZ(GateGeometry.FACE_SOUTH));
        // WEST: n=(-1,0), right=NORTH=(0,-1)
        assertEquals(-1, GateGeometry.normalX(GateGeometry.FACE_WEST));
        assertEquals(0, GateGeometry.normalZ(GateGeometry.FACE_WEST));
        assertEquals(0, GateGeometry.rightX(GateGeometry.FACE_WEST));
        assertEquals(-1, GateGeometry.rightZ(GateGeometry.FACE_WEST));

        for (int f = 0; f < 4; f++) {
            // right = clockwise rotation of normal: (nx,nz) -> (-nz, nx)
            assertEquals(-GateGeometry.normalZ(f), GateGeometry.rightX(f));
            assertEquals(GateGeometry.normalX(f), GateGeometry.rightZ(f));
            // worldDelta(0,-5) = (0,-5,0) regardless of facing
            int[] master = GateGeometry.worldDelta(GateGeometry.MASTER_OFFSET, f);
            assertEquals(0, master[0]);
            assertEquals(-5, master[1]);
            assertEquals(0, master[2]);
            // worldDelta(+1,0) == right
            int[] right = GateGeometry.worldDelta(new Offset(1, 0), f);
            assertEquals(GateGeometry.rightX(f), right[0]);
            assertEquals(0, right[1]);
            assertEquals(GateGeometry.rightZ(f), right[2]);
            // rotating facing clockwise advances frame index
            assertEquals((f + 1) & 3, GateGeometry.rotateFacingClockwise(f));
        }
    }

    @Test
    void tablesConsistent() {
        assertTrue(GateGeometry.tablesConsistent());
        assertNotNull(GateGeometry.bandSet());
        assertEquals(60, GateGeometry.bandSet().size());
        assertEquals(51, GateGeometry.ringSet().size());
        assertEquals(9, GateGeometry.socketSet().size());
        assertEquals(37, GateGeometry.apertureSet().size());
    }

    private static Set<Offset> rotateAll(Set<Offset> cells, int turns) {
        Set<Offset> out = new HashSet<>();
        for (Offset o : cells) {
            out.add(GateGeometry.rotate(o, turns));
        }
        return out;
    }

    private static Set<Offset> mirrorAll(Set<Offset> cells) {
        Set<Offset> out = new HashSet<>();
        for (Offset o : cells) {
            out.add(GateGeometry.mirrorU(o));
        }
        return out;
    }
}
