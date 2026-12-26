package io.github.lo3chan.doomgate.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * SPEC §16 {@code SweptCrossingTest}: front/back crossings, 50 blocks/tick
 * tunneling, off-aperture rejection, 20-tick cooldown, exit 1.25 clears the
 * plane. Pure segments in/out — no Minecraft bootstrap.
 *
 * <p>Frames used below (SPEC §5.1): src NORTH at origin-ish with
 * {@code n=(0,0,-1)} (front = −Z side), {@code right=(1,0,0)}; dst SOUTH at
 * (100,64,100) gives {@code R=I} for hand-checking; dst EAST gives the
 * perpendicular 90° mirror.
 */
class SweptCrossingTest {

    private static final double EPS = 1e-9;

    private static final GateFrame SRC_NORTH = new GateFrame(new Vec3d(0, 64, 0), Facing4.NORTH);
    private static final GateFrame DST_SOUTH = new GateFrame(new Vec3d(100, 64, 100), Facing4.SOUTH);
    private static final GateFrame DST_EAST = new GateFrame(new Vec3d(100, 64, 100), Facing4.EAST);

    private static void assertVecEquals(Vec3d expected, Vec3d actual, String msg) {
        assertEquals(expected.x(), actual.x(), EPS, msg + " (x) expected " + expected + " got " + actual);
        assertEquals(expected.y(), actual.y(), EPS, msg + " (y) expected " + expected + " got " + actual);
        assertEquals(expected.z(), actual.z(), EPS, msg + " (z) expected " + expected + " got " + actual);
    }

    private static CrossingMath.CrossingResult requireCrossed(
            Optional<CrossingMath.CrossingResult> result, String msg) {
        assertTrue(result.isPresent(), msg + " — expected crossing, got empty");
        assertTrue(result.get().crossed(), "crossed() true for a present result");
        return result.get();
    }

    // ------------------------------------------------------------------
    // Front / back crossings, exact exit math (R = I hand case)
    // ------------------------------------------------------------------

    @Test
    void frontCrossingOppositeGates() {
        // prev front (z=-2, d=+2) -> curr back (z=+2, d=-2): s=-1, t=0.5, p=center.
        // R=I (N->S), exitDir=-s·n_dst = +n_dst = (0,0,1), exit = C_dst + (0,0,1.25).
        var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, 0.5)), "front crossing");
        assertEquals(-1, r.side(), "s=-1 front→through");
        assertEquals(0.5, r.t(), EPS, "t");
        assertVecEquals(new Vec3d(0, 64, 0), r.crossingPoint(), "plane point");
        assertVecEquals(new Vec3d(100, 64, 101.25), r.exitPos(), "exit 1.25 out of dst front");
        assertVecEquals(new Vec3d(0, 0, 0.5), r.exitVelocity(), "velocity unchanged, no nudge (0.5 not < 0.5)");
    }

    @Test
    void backCrossingOppositeGates() {
        // prev back (z=+2) -> curr front (z=-2): s=+1. exitDir=-n_dst=(0,0,-1).
        var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, 2), new Vec3d(0, 64, -2), new Vec3d(0, 0, -2)), "back crossing");
        assertEquals(1, r.side(), "s=+1 back→through");
        assertEquals(0.5, r.t(), EPS, "t");
        assertVecEquals(new Vec3d(100, 64, 98.75), r.exitPos(), "exit 1.25 out of dst back");
        assertVecEquals(new Vec3d(0, 0, -2), r.exitVelocity(), "velocity unchanged (outward 2 >= 0.5)");
    }

    @Test
    void perpendicularFrontAndBackHandComputed() {
        // N->E mirror: (x,y,z)->(z,y,-x). Front: southbound (0,0,2) -> eastbound (2,0,0);
        // exitDir=+n_dst=(1,0,0), exit=(101.25,64,100).
        var front = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_EAST,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, 2)), "perpendicular front");
        assertEquals(-1, front.side());
        assertVecEquals(new Vec3d(2, 0, 0), front.exitVelocity(), "southbound exits eastbound (yaw 90 mirror)");
        assertVecEquals(new Vec3d(101.25, 64, 100), front.exitPos(), "exit east of dst center");
        assertEquals(FrameRotation.between(Facing4.NORTH, Facing4.EAST, -1), front.rotation(), "per-side R used");

        // Back: northbound (0,0,-2) -> westbound (-2,0,0); exitDir=-n_dst=(-1,0,0).
        var back = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_EAST,
                new Vec3d(0, 64, 2), new Vec3d(0, 64, -2), new Vec3d(0, 0, -2)), "perpendicular back");
        assertEquals(1, back.side());
        assertVecEquals(new Vec3d(-2, 0, 0), back.exitVelocity(), "northbound exits westbound");
        assertVecEquals(new Vec3d(98.75, 64, 100), back.exitPos(), "exit west of dst center");
    }

    @Test
    void lateralOffsetsPreservedMagnitudeMirroredRight() {
        // Crossing point at src lateral (u=+2 along +X, v=+1): R·(2,1,0 rel) under N->E
        // = 2·(-right_dst) + up = (0,1,-2). Exit adds exitDir·1.25 = (+1.25,0,0).
        var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_EAST,
                new Vec3d(2, 65, -2), new Vec3d(2, 65, 2), new Vec3d(0, 0, 1)), "off-center front");
        assertEquals(2.0, r.u(), EPS, "src u");
        assertEquals(1.0, r.v(), EPS, "src v");
        assertVecEquals(new Vec3d(101.25, 65, 98), r.exitPos(), "exit = C_dst + (0,1,-2) + (1.25,0,0)");
        GateFrame.LateralOffsets dstLat = DST_EAST.lateralOffsets(r.exitPos());
        assertEquals(-2.0, dstLat.u(), EPS, "dst u mirrored by R");
        assertEquals(1.0, dstLat.v(), EPS, "dst v preserved");
    }

    @Test
    void exitClearsPlaneByStepOutOnCorrectSide() {
        // For every tested geometry: dst signed distance of exit == -s * 1.25 exactly,
        // i.e. |distance| = STEP_OUT > 0 on the exit side (SPEC §9.3/§16).
        record Case(GateFrame dst, Vec3d prev, Vec3d curr, Vec3d vel) {
        }
        var caseList = java.util.List.of(
                new Case(DST_SOUTH, new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, 1)),
                new Case(DST_SOUTH, new Vec3d(0, 64, 2), new Vec3d(0, 64, -2), new Vec3d(0, 0, -1)),
                new Case(DST_EAST, new Vec3d(1, 65, -3), new Vec3d(1, 65, 3), new Vec3d(0, 0, 2)),
                new Case(DST_EAST, new Vec3d(-1, 63, 3), new Vec3d(-1, 63, -3), new Vec3d(0, 0, -2)),
                new Case(new GateFrame(new Vec3d(-50, 10, 200), Facing4.WEST),
                        new Vec3d(0, 64, -1), new Vec3d(0, 64, 1), new Vec3d(0, 0, 1)));
        for (Case c : caseList) {
            var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, c.dst(), c.prev(), c.curr(), c.vel()),
                    "exit-clear case dst=" + c.dst().facing());
            double signed = c.dst().signedDistance(r.exitPos());
            assertEquals(-r.side() * CrossingMath.STEP_OUT, signed, EPS,
                    "exit signed distance = -s·1.25, dst=" + c.dst().facing() + " side=" + r.side());
            assertTrue(Math.abs(signed) > 0, "exit strictly off the dst plane");
            // Exit velocity gains no inward component along exitDir after the nudge rule.
            Vec3d exitDir = c.dst().normal().scale(-r.side());
            assertTrue(r.exitVelocity().dot(exitDir) >= CrossingMath.MIN_OUTWARD_SPEED - EPS,
                    "exit velocity outward >= 0.5 (all cases here start outward >= 1, no nudge)");
        }
    }

    // ------------------------------------------------------------------
    // Tunneling, aperture, no-cross cases
    // ------------------------------------------------------------------

    @Test
    void tunnelingFiftyBlocksPerTick() {
        // 50-block straight shot through the center: segment test must catch it.
        var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -25), new Vec3d(0, 64, 25), new Vec3d(0, 0, 50)), "50b/t straight");
        assertEquals(0.5, r.t(), EPS, "t midpoint");
        assertVecEquals(new Vec3d(0, 64, 0), r.crossingPoint(), "plane point at center");
        assertVecEquals(new Vec3d(0, 0, 50), r.exitVelocity(), "speed 50 preserved (R=I)");

        // Diagonal 50-ish block shot: plane point still at center by interpolation.
        var diag = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(-10, 64, -25), new Vec3d(10, 64, 25)), "50b/t diagonal (displacement velocity)");
        assertEquals(0.5, diag.t(), EPS, "diagonal t");
        assertVecEquals(new Vec3d(0, 64, 0), diag.crossingPoint(), "diagonal plane point");
    }

    @Test
    void offApertureRejected() {
        // Crosses the plane 4 blocks along right: outside 3.25 travel radius.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(4, 64, -2), new Vec3d(4, 64, 2)).isEmpty(), "u=4 rejected");
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 68, -2), new Vec3d(0, 68, 2)).isEmpty(), "v=4 rejected");
        // Fast segment whose interpolated plane point is outside (lateral drift in flight):
        // prev x=0 (inside), but at z=0 (t=0.5) x=5 → rejected.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -25), new Vec3d(10, 64, 25)).isEmpty(),
                "plane point at u=5 rejected despite inside endpoints");
    }

    @Test
    void apertureBoundaryInclusive() {
        // Exactly 3.25 along u: inside (SPEC hypot <= 3.25, no epsilon).
        var edgeU = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(3.25, 64, -1), new Vec3d(3.25, 64, 1)), "u=3.25 exactly inside");
        assertEquals(3.25, edgeU.u(), EPS);
        var edgeV = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 67.25, -1), new Vec3d(0, 67.25, 1)), "v=3.25 exactly inside");
        assertEquals(3.25, edgeV.v(), EPS);
        // Just outside: rejected.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(3.250001, 64, -1), new Vec3d(3.250001, 64, 1)).isEmpty(), "u=3.250001 rejected");
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 67.26, -1), new Vec3d(0, 67.26, 1)).isEmpty(), "v=3.26 rejected");
        // Diagonal just inside/outside via hypot: (2.3, 2.3) → r≈3.252 > 3.25 rejected;
        // (2.29, 2.29) → r≈3.238 < 3.25 inside.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(2.3, 66.3, -1), new Vec3d(2.3, 66.3, 1)).isEmpty(), "hypot(2.3,2.3)>3.25 rejected");
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(2.29, 66.29, -1), new Vec3d(2.29, 66.29, 1)).isPresent(), "hypot(2.29,2.29)<3.25 inside");
    }

    @Test
    void sameSideParallelAndZeroLengthNoCross() {
        // Same side both ticks.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -4), new Vec3d(0, 64, -1)).isEmpty(), "front→front");
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, 4), new Vec3d(0, 64, 1)).isEmpty(), "back→back");
        // Parallel to plane (d0 == d1 != 0).
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(-2, 64, -2), new Vec3d(2, 64, -2)).isEmpty(), "parallel front, d0==d1");
        // Sliding inside the plane itself (d0 == d1 == 0): no normal motion, no cross.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(-1, 64, 0), new Vec3d(1, 64, 0)).isEmpty(), "in-plane slide d0==d1==0");
        // Zero-length movement, off-plane and on-plane.
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(1, 64, -1), new Vec3d(1, 64, -1)).isEmpty(), "zero-length front");
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, 0), new Vec3d(0, 64, 0)).isEmpty(), "zero-length on plane");
        // Slow approach that stops short of the plane (near-plane proximity alone never crosses).
        assertTrue(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -0.06), new Vec3d(0, 64, -0.03)).isEmpty(), "|d1|<0.05 but never crossed → no teleport");
    }

    // ------------------------------------------------------------------
    // Plane-endpoint edge cases (SPEC <= 0 taken literally)
    // ------------------------------------------------------------------

    @Test
    void endpointsExactlyOnPlane() {
        // Lands exactly on the plane: t=1, front crossing.
        var landing = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 0), new Vec3d(0, 0, 1)), "d1==0 landing");
        assertEquals(-1, landing.side(), "s=-1");
        assertEquals(1.0, landing.t(), EPS, "t=1");

        // Starts exactly on the plane moving to the back: t=0, s=-1 (SPEC <= includes it).
        var fromPlaneBack = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, 0), new Vec3d(0, 64, 2), new Vec3d(0, 0, 1)), "d0==0 → back");
        assertEquals(-1, fromPlaneBack.side(), "s=-1 (moving front→back off the plane)");
        assertEquals(0.0, fromPlaneBack.t(), EPS, "t=0");

        // Starts exactly on the plane moving to the front: t=0, s=+1.
        var fromPlaneFront = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, 0), new Vec3d(0, 64, -2), new Vec3d(0, 0, -1)), "d0==0 → front");
        assertEquals(1, fromPlaneFront.side(), "s=+1 (moving back→front off the plane)");
        assertEquals(0.0, fromPlaneFront.t(), EPS, "t=0");
    }

    // ------------------------------------------------------------------
    // Velocity nudge rule (SPEC §9.3)
    // ------------------------------------------------------------------

    @Test
    void outwardNudgeBelowThresholdOnly() {
        // R=I (N->S), front crossing: exitDir=(0,0,1).
        // Outward speed 0.1 < 0.5 → +0.1 along exitDir ⇒ 0.2.
        var slow = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, 0.1)), "slow outward");
        assertVecEquals(new Vec3d(0, 0, 0.2), slow.exitVelocity(), "0.1 + nudge 0.1");

        // Exactly 0.5 is NOT < 0.5 → unchanged (boundary).
        var edge = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, 0.5)), "outward exactly 0.5");
        assertVecEquals(new Vec3d(0, 0, 0.5), edge.exitVelocity(), "no nudge at exactly 0.5");

        // Zero velocity → pure nudge along exitDir.
        var zero = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), Vec3d.ZERO), "zero velocity");
        assertVecEquals(new Vec3d(0, 0, 0.1), zero.exitVelocity(), "zero velocity gets 0.1 exitDir");

        // Perpendicular-heavy velocity (outward comp 0) under mirror N->E:
        // v=(0,-1,0) falling straight down crossing front: R·v=(0,-1,0), dot exitDir(east)=0 <0.5
        // ⇒ +(0.1,0,0). Downward component preserved.
        var falling = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_EAST,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, -1, 0)), "falling perpendicular");
        assertVecEquals(new Vec3d(0.1, -1, 0), falling.exitVelocity(), "falling preserved + east nudge");
    }

    @Test
    void fallingComponentPreservedThroughMirror() {
        // Southbound + falling through N gate: exits eastbound, still falling (SPEC §9.3).
        var r = requireCrossed(CrossingMath.sweep(SRC_NORTH, DST_EAST,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, -0.5, 2)), "falling southbound");
        assertVecEquals(new Vec3d(2, -0.5, 0), r.exitVelocity(), "(0,-0.5,2) -> (2,-0.5,0)");
    }

    @Test
    void nonFiniteInputsRejected() {
        assertThrows(IllegalArgumentException.class, () -> CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(Double.NaN, 0, 0), new Vec3d(0, 64, 2), new Vec3d(0, 0, 1)));
        assertThrows(IllegalArgumentException.class, () -> CrossingMath.sweep(SRC_NORTH, DST_SOUTH,
                new Vec3d(0, 64, -2), new Vec3d(0, 64, 2), new Vec3d(0, 0, Double.POSITIVE_INFINITY)));
    }

    // ------------------------------------------------------------------
    // Cooldown semantics (SPEC §9.3, grouped here per SPEC §16)
    // ------------------------------------------------------------------

    @Test
    void cooldownTwentyTicksSemantics() {
        TravelCooldowns cooldowns = new TravelCooldowns();
        UUID entity = UUID.randomUUID();
        assertFalse(cooldowns.isCooling(entity, 100), "never acquired");
        assertTrue(cooldowns.tryAcquire(entity, 100), "first acquire at t=100 (default 20t)");
        assertTrue(cooldowns.isCooling(entity, 100), "cooling same tick");
        assertTrue(cooldowns.isCooling(entity, 119), "cooling at t+19");
        assertFalse(cooldowns.tryAcquire(entity, 119), "re-acquire blocked at t+19");
        // Failed attempt must NOT extend: expiry stays 120, so t=120 acquires.
        assertFalse(cooldowns.isCooling(entity, 120), "expired at exactly t+20");
        assertTrue(cooldowns.tryAcquire(entity, 120), "re-acquire at t+20 boundary");
        assertEquals(140, cooldowns.expiryTick(entity).orElseThrow(), "new expiry 120+20");
        assertEquals(20, cooldowns.remainingTicks(entity, 120), "full window remaining at acquire tick");
    }

    @Test
    void cooldownCustomDurationClearAndPrune() {
        TravelCooldowns cooldowns = new TravelCooldowns();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertTrue(cooldowns.tryAcquire(a, 0, 5), "custom 5t acquire");
        assertTrue(cooldowns.isCooling(a, 4), "a cooling at 4");
        assertFalse(cooldowns.isCooling(a, 5), "a free at 5");
        // Per-entity independence.
        assertTrue(cooldowns.tryAcquire(a, 10, 5));
        assertTrue(cooldowns.tryAcquire(b, 10, 5), "different entity unaffected");
        assertEquals(2, cooldowns.size(), "two entries");
        // Prune expired only.
        cooldowns.pruneExpired(14);
        assertEquals(2, cooldowns.size(), "nothing expired at 14 (expiry 15)");
        cooldowns.pruneExpired(15);
        assertEquals(0, cooldowns.size(), "both pruned at expiry 15");
        // prune alias + clear.
        assertTrue(cooldowns.tryAcquire(a, 100));
        cooldowns.prune(119);
        assertEquals(1, cooldowns.size(), "prune(119) keeps entry expiring 120");
        cooldowns.clear(a);
        assertEquals(0, cooldowns.size(), "clear(uuid) drops entry");
        assertFalse(cooldowns.isCooling(a, 100), "cleared entity not cooling");
        // Zero cooldown never blocks.
        assertTrue(cooldowns.tryAcquire(b, 50, 0));
        assertTrue(cooldowns.tryAcquire(b, 50, 0), "zero cooldown re-acquires same tick");
        assertFalse(cooldowns.isCooling(b, 50), "zero cooldown not cooling");
        assertThrows(IllegalArgumentException.class, () -> cooldowns.tryAcquire(b, 0, -1), "negative cooldown rejected");
        assertEquals(20, TravelCooldowns.DEFAULT_COOLDOWN_TICKS, "SPEC COOLDOWN_TICKS=20");
    }
}
