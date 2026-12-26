package io.github.lo3chan.doomgate.compat.sj;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.compat.sj.SJFrameMath.Frame;
import io.github.lo3chan.doomgate.compat.sj.SJFrameMath.Vec;
import org.junit.jupiter.api.Test;

/**
 * Pure-logic tests for the SJ compat bridge geometry (no Minecraft bootstrap):
 * portal diameter clamping, the frame rotation
 * {@code R·srcForward = −dstForward}, {@code R·srcUp = dstUp},
 * {@code R·srcRight = −dstRight} (det +1) for axis-aligned and non-vertical
 * SJ frames, frame validation, and the wormhole-open predicate over SJ tick
 * counters. Frames use SJ's convention: right = forward × up
 * (SJ {@code CoordinateHelper.vecRight}), X = forward, Y = up, Z = right.
 */
class SJFrameMathTest {

    private static final double EPS = 1e-9;

    // Axis-aligned vertical gate frames (forward, up, right = forward x up).
    private static final Frame NORTH = Frame.of(0, 0, -1, 0, 1, 0, 1, 0, 0);
    private static final Frame SOUTH = Frame.of(0, 0, 1, 0, 1, 0, -1, 0, 0);
    private static final Frame EAST = Frame.of(1, 0, 0, 0, 1, 0, 0, 0, 1);
    private static final Frame WEST = Frame.of(-1, 0, 0, 0, 1, 0, 0, 0, -1);
    // Non-vertical (horizontal ring facing up): forward +Y, up -Z, right = F x U = -X.
    private static final Frame UP = Frame.of(0, 1, 0, 0, 0, -1, -1, 0, 0);

    private static void assertVec(Vec expected, Vec actual, String msg) {
        assertEquals(expected.x(), actual.x(), 1e-7, msg + " (x) expected " + expected + " got " + actual);
        assertEquals(expected.y(), actual.y(), 1e-7, msg + " (y) expected " + expected + " got " + actual);
        assertEquals(expected.z(), actual.z(), 1e-7, msg + " (z) expected " + expected + " got " + actual);
    }

    // ------------------------------------------------------------------
    // Rotation algebra
    // ------------------------------------------------------------------

    @Test
    void rotationMapsSrcBasisOntoMirroredDstBasis() {
        Frame[] frames = {NORTH, SOUTH, EAST, WEST, UP};
        for (Frame src : frames) {
            for (Frame dst : frames) {
                double[] r = SJFrameMath.rotationMatrix9(src, dst);
                String ctx = src.forward() + " -> " + dst.forward();
                assertVec(dst.forward().negate(), SJFrameMath.apply(r, src.forward().normalizedOrThrow("f")), ctx + " F");
                assertVec(dst.up(), SJFrameMath.apply(r, src.up().normalizedOrThrow("u")), ctx + " U");
                assertVec(dst.right().negate(), SJFrameMath.apply(r, src.right().normalizedOrThrow("r")), ctx + " R");
                assertEquals(1.0, SJFrameMath.determinant(r), 1e-7, ctx + " det=+1 (proper rotation)");
            }
        }
    }

    @Test
    void rotationPreservesSpeedAndIsItsOwnInversePairwise() {
        double[] r = SJFrameMath.rotationMatrix9(NORTH, EAST);
        Vec v = new Vec(0.3, -1.2, 2.5);
        Vec rotated = SJFrameMath.apply(r, v);
        assertEquals(v.length(), rotated.length(), 1e-7, "speed preserved");
        // R_east->north is the transpose/inverse of R_north->east.
        double[] inverse = SJFrameMath.rotationMatrix9(EAST, NORTH);
        assertVec(v, SJFrameMath.apply(inverse, rotated), "round trip");
    }

    @Test
    void sameFacingRotationKeepsUpAndFlipsForwardAndRight() {
        // Front entry exits the front: velocity -F maps to +F, up unchanged.
        double[] r = SJFrameMath.rotationMatrix9(NORTH, NORTH);
        assertVec(new Vec(0, 0, 1), SJFrameMath.apply(r, new Vec(0, 0, -1)), "front velocity flips to exit velocity");
        assertVec(new Vec(0, 1, 0), SJFrameMath.apply(r, new Vec(0, 1, 0)), "up preserved");
        assertVec(new Vec(-1, 0, 0), SJFrameMath.apply(r, new Vec(1, 0, 0)), "right mirrored");
    }

    @Test
    void scaledBasisVectorsAreNormalized() {
        Frame scaledSrc = Frame.of(0, 0, -7.5, 0, 3.0, 0, 2.0, 0, 0);
        double[] r = SJFrameMath.rotationMatrix9(scaledSrc, EAST);
        assertVec(EAST.forward().negate(), SJFrameMath.apply(r, new Vec(0, 0, -1)), "normalized src forward");
    }

    @Test
    void invalidFramesAreRejected() {
        // Zero vector.
        assertThrows(IllegalArgumentException.class,
                () -> SJFrameMath.rotationMatrix9(Frame.of(0, 0, 0, 0, 1, 0, 1, 0, 0), NORTH));
        // Non-orthogonal: up parallel to forward.
        assertThrows(IllegalArgumentException.class,
                () -> SJFrameMath.rotationMatrix9(Frame.of(0, 0, -1, 0, 0, -1, 1, 0, 0), NORTH));
        // Left-handed: right != forward x up.
        assertThrows(IllegalArgumentException.class,
                () -> SJFrameMath.rotationMatrix9(Frame.of(0, 0, -1, 0, 1, 0, -1, 0, 0), NORTH));
        // Non-finite.
        assertThrows(IllegalArgumentException.class,
                () -> SJFrameMath.rotationMatrix9(Frame.of(0, 0, Double.NaN, 0, 1, 0, 1, 0, 0), NORTH));
    }

    // ------------------------------------------------------------------
    // Diameter clamping
    // ------------------------------------------------------------------

    @Test
    void diameterClampsToSaneRangeWithCanonicalFallback() {
        assertEquals(5.0, SJFrameMath.clampDiameter(2.5), EPS, "SJ canonical inner radius 2.5 -> diameter 5.0");
        assertEquals(SJFrameMath.DEFAULT_DIAMETER, SJFrameMath.clampDiameter(0.0), EPS, "formless radius falls back");
        assertEquals(SJFrameMath.DEFAULT_DIAMETER, SJFrameMath.clampDiameter(-1.0), EPS, "negative radius falls back");
        assertEquals(SJFrameMath.DEFAULT_DIAMETER, SJFrameMath.clampDiameter(Double.NaN), EPS, "NaN radius falls back");
        assertEquals(SJFrameMath.DEFAULT_DIAMETER,
                SJFrameMath.clampDiameter(Double.POSITIVE_INFINITY), EPS, "infinite radius falls back");
        assertEquals(SJFrameMath.MIN_DIAMETER, SJFrameMath.clampDiameter(0.25), EPS, "tiny radius clamps to minimum");
        assertEquals(SJFrameMath.MAX_DIAMETER, SJFrameMath.clampDiameter(100.0), EPS, "huge radius clamps to maximum");
        assertEquals(6.0, SJFrameMath.clampDiameter(3.0), EPS, "ordinary radius doubles");
    }

    @Test
    void pairDiameterUsesSmallerUsableRadius() {
        assertEquals(5.0, SJFrameMath.diameterFor(2.5, 2.5), EPS);
        assertEquals(4.0, SJFrameMath.diameterFor(3.0, 2.0), EPS, "fits inside both apertures");
        assertEquals(5.0, SJFrameMath.diameterFor(0.0, 2.5), EPS, "unusable side falls back to canonical");
        assertEquals(5.0, SJFrameMath.diameterFor(Double.NaN, -2.0), EPS, "both unusable -> canonical");
    }

    // ------------------------------------------------------------------
    // Wormhole-open predicate (SJ StargateConnection counters)
    // ------------------------------------------------------------------

    @Test
    void openPredicateMatchesSjCounterSemantics() {
        // Kawoosh connection: openTime advances only after kawoosh ticks (SJ :597-603,703-706).
        assertFalse(SJFrameMath.isOpen(0, 12, true, false, false), "kawoosh still forming");
        assertTrue(SJFrameMath.isOpen(1, 60, true, false, false), "kawoosh done");
        // No-kawoosh connection: getOpenTime() returns connectionTime (SJ :705);
        // travel starts on the first tick, so connectionTime is the signal.
        assertFalse(SJFrameMath.isOpen(0, 0, false, false, false), "just established, no tick yet");
        assertTrue(SJFrameMath.isOpen(0, 1, false, false, false), "first tick already travelling");
        // Both gates reporting wormhole-open proves openness regardless of counters.
        assertTrue(SJFrameMath.isOpen(0, 0, true, true, true), "both gates open");
        assertFalse(SJFrameMath.isOpen(0, 0, true, true, false), "one gate still closed");
    }
}
