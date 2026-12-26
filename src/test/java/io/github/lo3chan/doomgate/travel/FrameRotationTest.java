package io.github.lo3chan.doomgate.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.geometry.GateGeometry;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * SPEC §16 {@code FrameRotationTest}: det=+1, {@code R·n_A=−n_B},
 * {@code R·up=up}, speed preserved, all 4×4 facing pairs,
 * {@code R_(+1)==R_(−1)}. No Minecraft bootstrap.
 */
class FrameRotationTest {

    private static final double EPS = 1e-9;

    private static void assertVecEquals(Vec3d expected, Vec3d actual, String msg) {
        assertEquals(expected.x(), actual.x(), EPS, msg + " (x) expected " + expected + " got " + actual);
        assertEquals(expected.y(), actual.y(), EPS, msg + " (y) expected " + expected + " got " + actual);
        assertEquals(expected.z(), actual.z(), EPS, msg + " (z) expected " + expected + " got " + actual);
    }

    private static Vec3d randomVec(Random rnd) {
        return new Vec3d(rnd.nextDouble() * 20.0 - 10.0,
                rnd.nextDouble() * 20.0 - 10.0,
                rnd.nextDouble() * 20.0 - 10.0);
    }

    // ------------------------------------------------------------------
    // Facing4 / Vec3d / GateFrame basics (SPEC §5.1 conventions)
    // ------------------------------------------------------------------

    @Test
    void facingVectorsMatchGateGeometryHelpers() {
        for (Facing4 f : Facing4.values()) {
            int i = f.index();
            assertEquals(GateGeometry.normalX(i), f.normal().x(), 0.0, f + " normalX");
            assertEquals(0.0, f.normal().y(), 0.0, f + " normalY");
            assertEquals(GateGeometry.normalZ(i), f.normal().z(), 0.0, f + " normalZ");
            assertEquals(GateGeometry.rightX(i), f.right().x(), 0.0, f + " rightX");
            assertEquals(0.0, f.right().y(), 0.0, f + " rightY");
            assertEquals(GateGeometry.rightZ(i), f.right().z(), 0.0, f + " rightZ");
            // right = clockwise of normal, unit, orthogonal, up always +Y
            assertVecEquals(Vec3d.UP, f.up(), f + " up");
            assertEquals(1.0, f.normal().length(), EPS, f + " |normal|");
            assertEquals(1.0, f.right().length(), EPS, f + " |right|");
            assertEquals(0.0, f.normal().dot(f.right()), EPS, f + " normal⊥right");
            assertEquals(Facing4.fromIndex(i), f);
            assertEquals(Facing4.fromGateGeometryIndex(i), f);
        }
        assertEquals(Facing4.NORTH, Facing4.EAST.counterClockwise());
        assertEquals(Facing4.EAST, Facing4.NORTH.clockwise());
        assertEquals(Facing4.SOUTH, Facing4.NORTH.opposite());
        assertEquals(Facing4.NORTH, Facing4.SOUTH.opposite());
        assertEquals(Facing4.WEST, Facing4.EAST.opposite());
        // MC toYRot: SOUTH=0, WEST=90, NORTH=180, EAST=270
        assertEquals(0, Facing4.SOUTH.mcYawDegrees());
        assertEquals(90, Facing4.WEST.mcYawDegrees());
        assertEquals(180, Facing4.NORTH.mcYawDegrees());
        assertEquals(270, Facing4.EAST.mcYawDegrees());
    }

    @Test
    void vec3dArithmetic() {
        Vec3d a = new Vec3d(1, 2, 3);
        Vec3d b = new Vec3d(-4, 5, 6);
        assertVecEquals(new Vec3d(-3, 7, 9), a.add(b), "add");
        assertVecEquals(new Vec3d(5, -3, -3), a.sub(b), "sub");
        assertVecEquals(new Vec3d(2, 4, 6), a.scale(2), "scale");
        assertVecEquals(new Vec3d(-1, -2, -3), a.negate(), "negate");
        assertEquals(-4 + 10 + 18, a.dot(b), EPS, "dot");
        // e_x × e_y = e_z (right-handed: X east, Y up, Z south)
        assertVecEquals(new Vec3d(0, 0, 1), new Vec3d(1, 0, 0).cross(new Vec3d(0, 1, 0)), "x×y=z");
        assertEquals(Math.sqrt(14.0), a.length(), EPS, "length");
        assertVecEquals(new Vec3d(0, 1, 0), new Vec3d(0, 5, 0).normalized(), "normalized axis");
        assertEquals(1.0, a.normalized().length(), EPS, "normalized unit");
        assertVecEquals(Vec3d.ZERO, Vec3d.ZERO.normalized(), "zero normalizes to zero, no NaN");
        assertEquals(5.0, new Vec3d(3, 99, 4).horizontalLength(), EPS, "horizontalLength ignores y");
    }

    @Test
    void gateFrameSignedDistanceAndLateralOffsets() {
        // NORTH gate at origin: normal (0,0,-1), right (1,0,0), up (0,1,0)
        GateFrame north = new GateFrame(Vec3d.ZERO, Facing4.NORTH);
        assertEquals(2.0, north.signedDistance(new Vec3d(0, 0, -2)), EPS, "front (+normal) side is positive");
        assertEquals(-2.0, north.signedDistance(new Vec3d(0, 0, 2)), EPS, "back side negative");
        assertEquals(0.0, north.signedDistance(new Vec3d(9, 9, 0)), EPS, "in plane");
        GateFrame.LateralOffsets lat = north.lateralOffsets(new Vec3d(3, -1, -7));
        assertEquals(3.0, lat.u(), EPS, "u along right (+X for NORTH)");
        assertEquals(-1.0, lat.v(), EPS, "v along up");
        assertVecEquals(new Vec3d(3, -1, 0), north.lateralVector(new Vec3d(3, -1, -7)), "lateral vector drops normal comp");
        assertVecEquals(new Vec3d(3, -1, -7), north.pointAt(3, -1, 7), "pointAt round-trips");
        // EAST gate: normal (1,0,0), right (0,0,1)
        GateFrame east = new GateFrame(new Vec3d(10, 64, 10), Facing4.EAST);
        assertEquals(4.0, east.signedDistance(new Vec3d(14, 64, 10)), EPS, "east front +X");
        assertEquals(-2.0, east.lateralOffsets(new Vec3d(10, 62, 8)).u(), EPS, "east u along +Z");
    }

    // ------------------------------------------------------------------
    // SPEC §9.2 / §16 core identities over all 16 facing pairs
    // ------------------------------------------------------------------

    @Test
    void determinantIsPlusOneAll16Pairs() {
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                assertEquals(1.0, r.determinant(), EPS, "det(R) " + src + "->" + dst);
                assertEquals(1.0, FrameRotation.between(src, dst, 1).determinant(), EPS, "det R_(+1) " + src + "->" + dst);
                assertEquals(1.0, FrameRotation.between(src, dst, -1).determinant(), EPS, "det R_(-1) " + src + "->" + dst);
            }
        }
    }

    @Test
    void rotationMapsNormalRightUpAll16Pairs() {
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                assertVecEquals(dst.normal().negate(), r.apply(src.normal()), "R·n_A=-n_B " + src + "->" + dst);
                assertVecEquals(dst.right().negate(), r.apply(src.right()), "R·right_A=-right_B " + src + "->" + dst);
                assertVecEquals(Vec3d.UP, r.apply(Vec3d.UP), "R·up=up " + src + "->" + dst);
                // Per-side images: R_s · (s·basis) = -s·(dst basis) — FC row 4 corrected mapping
                for (int s : new int[] {1, -1}) {
                    FrameRotation rs = FrameRotation.between(src, dst, s);
                    assertVecEquals(dst.normal().scale(-s), rs.apply(src.normal().scale(s)),
                            "R_s·s·n_A=-s·n_B s=" + s + " " + src + "->" + dst);
                    assertVecEquals(dst.right().scale(-s), rs.apply(src.right().scale(s)),
                            "R_s·s·right_A=-s·right_B s=" + s + " " + src + "->" + dst);
                }
            }
        }
    }

    @Test
    void speedPreservedSeededVectorsAll16Pairs() {
        Random rnd = new Random(12345L);
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                for (int i = 0; i < 50; i++) {
                    Vec3d v = randomVec(rnd);
                    assertEquals(v.length(), r.apply(v).length(), 1e-9,
                            "speed preserved " + src + "->" + dst + " v=" + v);
                }
                assertVecEquals(Vec3d.ZERO, r.apply(Vec3d.ZERO), "zero stays zero");
            }
        }
    }

    @Test
    void orthonormalColumnsAll16Pairs() {
        Random rnd = new Random(777L);
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                Vec3d[] basis = {new Vec3d(1, 0, 0), new Vec3d(0, 1, 0), new Vec3d(0, 0, 1)};
                for (int i = 0; i < 3; i++) {
                    assertEquals(1.0, r.apply(basis[i]).length(), EPS, "column " + i + " unit " + src + "->" + dst);
                    for (int j = i + 1; j < 3; j++) {
                        assertEquals(0.0, r.apply(basis[i]).dot(r.apply(basis[j])), EPS,
                                "columns " + i + "," + j + " orthogonal " + src + "->" + dst);
                    }
                }
                // Rᵀ·R = I on a seeded vector
                Vec3d v = randomVec(rnd);
                assertVecEquals(v, r.transpose().apply(r.apply(v)), "transpose undoes R " + src + "->" + dst);
                assertVecEquals(v, FrameRotation.between(dst, src).apply(r.apply(v)),
                        "between(dst,src) is inverse " + src + "->" + dst);
                assertEquals(FrameRotation.between(dst, src), r.inverse(), "inverse() == between(dst,src)");
            }
        }
    }

    @Test
    void perSideRotationsEqualCanonicalAll16Pairs() {
        // SPEC §16: R_(+1) == R_(−1). Sign flips in B_dst(-s)/B_src(s) cancel.
        Random rnd = new Random(42L);
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation canonical = FrameRotation.between(src, dst);
                FrameRotation plus = FrameRotation.between(src, dst, 1);
                FrameRotation minus = FrameRotation.between(src, dst, -1);
                assertEquals(canonical, plus, "R_(+1)==R " + src + "->" + dst);
                assertEquals(canonical, minus, "R_(-1)==R " + src + "->" + dst);
                assertEquals(plus.hashCode(), minus.hashCode(), "hash consistent");
                for (int i = 0; i < 10; i++) {
                    Vec3d v = randomVec(rnd);
                    assertVecEquals(plus.apply(v), minus.apply(v), "R_(+1)·v == R_(-1)·v " + src + "->" + dst);
                }
            }
        }
        assertNotEquals(FrameRotation.between(Facing4.NORTH, Facing4.EAST),
                FrameRotation.between(Facing4.NORTH, Facing4.SOUTH), "different pairs differ");
    }

    @Test
    void invalidSideRejected() {
        assertThrows(IllegalArgumentException.class, () -> FrameRotation.between(Facing4.NORTH, Facing4.SOUTH, 0));
        assertThrows(IllegalArgumentException.class, () -> FrameRotation.between(Facing4.NORTH, Facing4.SOUTH, 2));
        assertThrows(IllegalArgumentException.class, () -> FrameRotation.basisColumns(Facing4.NORTH, -2));
    }

    // ------------------------------------------------------------------
    // Hand-computed examples
    // ------------------------------------------------------------------

    @Test
    void oppositeFacingsAreIdentity() {
        // NORTH->SOUTH and EAST->WEST: -right_B=right_A, -n_B=n_A ⇒ R = I.
        Vec3d v = new Vec3d(2, -3, 5);
        assertVecEquals(v, FrameRotation.between(Facing4.NORTH, Facing4.SOUTH).apply(v), "N->S identity");
        assertVecEquals(v, FrameRotation.between(Facing4.EAST, Facing4.WEST).apply(v), "E->W identity");
        assertVecEquals(v, FrameRotation.between(Facing4.SOUTH, Facing4.NORTH).apply(v), "S->N identity");
    }

    @Test
    void sameFacingIsHalfTurn() {
        // NORTH->NORTH: R·right=-right, R·n=-n, R·up=up ⇒ (x,y,z)->(-x,y,-z).
        assertVecEquals(new Vec3d(-2, 3, -4),
                FrameRotation.between(Facing4.NORTH, Facing4.NORTH).apply(new Vec3d(2, 3, 4)), "N->N half-turn");
        assertVecEquals(new Vec3d(-1, 0, 0),
                FrameRotation.between(Facing4.EAST, Facing4.EAST).apply(new Vec3d(1, 0, 0)), "E->E flips x");
    }

    @Test
    void perpendicularHandComputedNorthToEast() {
        // src NORTH: right_A=e_x, n_A=-e_z. dst EAST: right_B=e_z, n_B=e_x.
        // R(e_x) = -right_B = -e_z;  R(e_z) = +n_B·(signs) = e_x;  R(e_y)=e_y.
        // ⇒ (x,y,z) -> (z, y, -x). Southbound traveller exits eastbound.
        FrameRotation r = FrameRotation.between(Facing4.NORTH, Facing4.EAST);
        assertVecEquals(new Vec3d(0, 0, -1), r.apply(new Vec3d(1, 0, 0)), "R·east = north");
        assertVecEquals(new Vec3d(1, 0, 0), r.apply(new Vec3d(0, 0, 1)), "R·south = east (velocity mirror, yaw 90)");
        assertVecEquals(new Vec3d(0, 1, 0), r.apply(new Vec3d(0, 1, 0)), "R·up = up");
        assertVecEquals(new Vec3d(3, -2, -5), r.apply(new Vec3d(5, -2, 3)), "(x,y,z)->(z,y,-x) on (5,-2,3)");
        // Inverse direction is the reverse 90° mirror: eastbound -> southbound? E->N: (x,y,z)->(-z,y,x)
        FrameRotation rev = FrameRotation.between(Facing4.EAST, Facing4.NORTH);
        assertVecEquals(new Vec3d(0, 0, 2), rev.apply(new Vec3d(2, 0, 0)), "E->N: east -> south");
    }

    // ------------------------------------------------------------------
    // Yaw conventions (SPEC §9.2 ambiguity pinned; see FrameRotation docs)
    // ------------------------------------------------------------------

    @Test
    void yawDegreesIsRightHandedAngleAboutY() {
        // Hand values from atan2(R[0][2], R[0][0]):
        assertEquals(0.0, FrameRotation.between(Facing4.NORTH, Facing4.SOUTH).yawDegrees(), EPS, "N->S identity yaw 0");
        assertEquals(180.0, FrameRotation.between(Facing4.NORTH, Facing4.NORTH).yawDegrees(), EPS, "N->N half-turn yaw 180");
        assertEquals(90.0, FrameRotation.between(Facing4.NORTH, Facing4.EAST).yawDegrees(), EPS, "N->E yaw +90 (math)");
        assertEquals(-90.0, FrameRotation.between(Facing4.NORTH, Facing4.WEST).yawDegrees(), EPS, "N->W yaw -90 (math)");

        Random rnd = new Random(99L);
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                double phi = Math.toRadians(r.yawDegrees());
                double cos = Math.cos(phi), sin = Math.sin(phi);
                for (int i = 0; i < 10; i++) {
                    Vec3d v = randomVec(rnd);
                    // R_y(phi) = [[cos,0,sin],[0,1,0],[-sin,0,cos]]
                    Vec3d expected = new Vec3d(cos * v.x() + sin * v.z(), v.y(), -sin * v.x() + cos * v.z());
                    assertVecEquals(expected, r.apply(v), "apply == R_y(yawDegrees)·v " + src + "->" + dst);
                }
                assertTrue(r.yawDegrees() > -180.0 && r.yawDegrees() <= 180.0, "yaw normalized (-180,180]");
            }
        }
    }

    @Test
    void mcYawDeltaAddsCorrectlyToEntityYaw() {
        // Hand values: N->E traveller exits eastbound: MC yaw delta -90.
        assertEquals(-90.0, FrameRotation.between(Facing4.NORTH, Facing4.EAST).mcYawDeltaDegrees(), EPS, "N->E mc delta -90");
        assertEquals(0.0, FrameRotation.between(Facing4.NORTH, Facing4.SOUTH).mcYawDeltaDegrees(), EPS, "N->S mc delta 0");
        assertEquals(180.0, FrameRotation.between(Facing4.NORTH, Facing4.NORTH).mcYawDeltaDegrees(), EPS, "N->N mc delta 180");

        Random rnd = new Random(2024L);
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                assertEquals(FrameRotation.normalize180(-r.yawDegrees()), r.mcYawDeltaDegrees(), EPS,
                        "mc delta == -yawDegrees " + src + "->" + dst);
                for (int i = 0; i < 10; i++) {
                    // Horizontal vectors only (MC yaw is undefined for vertical vectors).
                    Vec3d v = new Vec3d(rnd.nextDouble() * 4 - 2, 0, rnd.nextDouble() * 4 - 2);
                    if (v.horizontalLength() < 0.1) {
                        continue;
                    }
                    double before = mcYawOf(v);
                    double after = mcYawOf(r.apply(v));
                    double expected = (before + r.mcYawDeltaDegrees()) % 360.0;
                    if (expected < 0) {
                        expected += 360.0;
                    }
                    assertEquals(expected, after, 1e-6,
                            "MC yaw of R·v == yaw(v)+mcDelta " + src + "->" + dst + " v=" + v);
                }
            }
        }
    }

    @Test
    void facingYawShorthandRelationshipPinned() {
        // SPEC shorthand facingYawDelta = dst.toYRot-src.toYRot (normalized).
        // Pinned relationship: yawDegrees == normalize180(180 - facingYawDelta).
        // Same/opposite pairs differ by 180; perpendicular pairs coincide.
        assertEquals(90.0, FrameRotation.between(Facing4.NORTH, Facing4.EAST).facingYawDeltaDegrees(), EPS,
                "N->E shorthand +90 (coincides with math yaw for perpendicular)");
        assertEquals(180.0, FrameRotation.between(Facing4.NORTH, Facing4.SOUTH).facingYawDeltaDegrees(), EPS,
                "N->S shorthand 180 (rotation itself is identity, yaw 0)");
        for (Facing4 src : Facing4.values()) {
            for (Facing4 dst : Facing4.values()) {
                FrameRotation r = FrameRotation.between(src, dst);
                double expected = FrameRotation.normalize180(180.0 - r.facingYawDeltaDegrees());
                assertEquals(expected, r.yawDegrees(), EPS, "yaw ≡ 180−shorthand " + src + "->" + dst);
            }
        }
    }

    /** MC yaw (degrees, [0,360)) of a horizontal vector: dir = (−sin yaw, 0, cos yaw). */
    private static double mcYawOf(Vec3d v) {
        double deg = Math.toDegrees(Math.atan2(-v.x(), v.z()));
        return (deg % 360.0 + 360.0) % 360.0;
    }
}
