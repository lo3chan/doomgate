package io.github.lo3chan.doomgate.travel;

import java.util.Objects;
import java.util.Optional;

/**
 * Swept segment crossing test and exit computation (SPEC §9.1 + §9.3) as
 * pure math. Positions are entity position points as given by the caller
 * (prev-tick and curr-tick positions); the MC adapter wave passes the
 * entity's position and delta-movement velocity.
 *
 * <p><b>Algorithm (SPEC §9.1):</b>
 * <pre>
 *   d0 = signedDistance_src(prev),  d1 = signedDistance_src(curr)
 *   crossing iff d0·d1 &lt;= 0 and d0 != d1
 *   s  = sign(d1 − d0)          (s=−1 front→through, s=+1 back→through)
 *   t  = d0 / (d0 − d1),  p = prev + t·(curr−prev)
 *   (u,v) = lateral offsets of p in the src frame; inside iff hypot(u,v) &lt;= 3.25
 * </pre>
 * <b>Exit (SPEC §9.3):</b>
 * <pre>
 *   R = FrameRotation.between(src, dst, s)      (== canonical R, §9.2)
 *   v' = R·v;  exitDir = −s·n_dst
 *   if (v'·exitDir &lt; 0.5) v' += 0.1·exitDir
 *   p' = C_dst + R·(p − C_src) + exitDir·1.25
 * </pre>
 * The exit lateral offsets in the dst frame are therefore {@code (−u, v)}
 * (magnitude preserved, right-axis mirrored by {@code R}), and the exit's
 * dst signed distance is exactly {@code −s·1.25}: front crossings exit on
 * the dst front side, back crossings on its back side, both moving outward.
 *
 * <p><b>Edge cases (decided where SPEC §9.1 is silent or ambiguous):</b>
 * <ul>
 *   <li><b>Endpoints on the plane ({@code d0·d1 == 0}):</b> the SPEC
 *       {@code <= 0} is taken literally. {@code d1 == 0} crosses at
 *       {@code t=1}; {@code d0 == 0} (entity starts the tick exactly in the
 *       plane) crosses at {@code t=0} in whichever direction it moves —
 *       its entry side is unknowable from the segment, and the segment
 *       itself is the only evidence available.</li>
 *   <li><b>Parallel / no normal motion ({@code d0 == d1}, incl. zero-length
 *       movement and sliding in the plane):</b> never a crossing; also
 *       guards the division by {@code d0 − d1}.</li>
 *   <li><b>In-plane proximity catch:</b> SPEC §9.1's second clause
 *       ({@code |d1| &lt; 0.05 && cooldownExpired}) is <em>not</em> applied
 *       here: it has no well-defined {@code s}/{@code t} for parallel
 *       motion and would teleport entities merely creeping parallel to
 *       (but not through) the plane. The strict segment test already
 *       catches every actual through-motion, including {@code d1 == 0}
 *       endpoints and entities spawned exactly in-plane. A spawn merely
 *       <em>near</em> the plane crosses normally when it next moves
 *       through. Cooldown gating stays the caller's job
 *       ({@link TravelCooldowns}); this class is stateless geometry.</li>
 *   <li><b>Aperture boundary:</b> {@code hypot(u,v)} exactly {@code 3.25}
 *       is inside (inclusive {@code <=}, no epsilon fudge); anything
 *       strictly greater is rejected, even if the segment crossed the
 *       plane — no teleport through the ring wall.</li>
 *   <li><b>Tunneling:</b> arbitrarily long segments (tested at 50 blocks)
 *       cross iff the interpolated plane point is inside the aperture.</li>
 * </ul>
 *
 * <p>Anti-suffocation scanning, destination-loaded checks and the actual
 * entity teleport are MC-side concerns of the later FallbackTeleporter
 * wave and are deliberately absent here.
 */
public final class CrossingMath {

    /** Physical aperture radius of the opening (SPEC §5.1): 3.5 blocks. */
    public static final double APERTURE_RADIUS = 3.5;

    /** Travel clearance radius: aperture minus 0.25 entity clearance (SPEC §9.1). */
    public static final double TRAVEL_RADIUS = 3.25;

    /** {@code STEP_OUT} (SPEC §9.3): exit displacement along exitDir, clears the dst plane. */
    public static final double STEP_OUT = 1.25;

    /** Outward-speed floor (SPEC §9.3): below this along exitDir, the nudge applies. */
    public static final double MIN_OUTWARD_SPEED = 0.5;

    /** Outward nudge magnitude added along exitDir when below {@link #MIN_OUTWARD_SPEED} (SPEC §9.3). */
    public static final double OUTWARD_NUDGE = 0.1;

    private CrossingMath() {
    }

    /**
     * Outcome of a detected crossing. {@link #crossed()} is always true for
     * a constructed result; absence of a crossing is
     * {@link Optional#empty()} from {@link #sweep}.
     *
     * @param side crossing side {@code s}: −1 = front→through, +1 = back→through (SPEC §9.1)
     * @param t interpolation parameter of the plane point on prev→curr, in [0,1]
     * @param crossingPoint interpolated point {@code p} in the src plane
     * @param u lateral offset of {@code p} along src {@code right}
     * @param v lateral offset of {@code p} along {@code up}
     * @param exitPos exit position {@code p'} in dst world coordinates (SPEC §9.3)
     * @param exitVelocity transformed velocity {@code v'} incl. outward nudge (SPEC §9.3)
     * @param rotation the {@code R_s} used (equal to canonical R for both sides)
     */
    public record CrossingResult(
            int side,
            double t,
            Vec3d crossingPoint,
            double u,
            double v,
            Vec3d exitPos,
            Vec3d exitVelocity,
            FrameRotation rotation) {

        public CrossingResult {
            if (side != 1 && side != -1) {
                throw new IllegalArgumentException("side must be +1 or -1, got " + side);
            }
            if (!Double.isFinite(t) || t < 0.0 || t > 1.0) {
                throw new IllegalArgumentException("t must be finite and in [0,1], got " + t);
            }
            Objects.requireNonNull(crossingPoint, "crossingPoint");
            Objects.requireNonNull(exitPos, "exitPos");
            Objects.requireNonNull(exitVelocity, "exitVelocity");
            Objects.requireNonNull(rotation, "rotation");
        }

        /** Always true: a {@code CrossingResult} exists only when a crossing was detected. */
        public boolean crossed() {
            return true;
        }
    }

    /**
     * Swept crossing test with explicit velocity (SPEC §9.1/§9.3).
     *
     * @param src source gate frame
     * @param dst destination gate frame
     * @param prevPos entity position at the previous tick
     * @param currPos entity position at the current tick
     * @param velocity entity velocity (blocks/tick, MC delta-movement semantics)
     * @return the crossing + exit, or empty if the segment does not cross
     *         the src plane within the 3.25 travel aperture at the plane point
     * @throws IllegalArgumentException if any input vector is non-finite
     */
    public static Optional<CrossingResult> sweep(
            GateFrame src, GateFrame dst, Vec3d prevPos, Vec3d currPos, Vec3d velocity) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        Objects.requireNonNull(prevPos, "prevPos");
        Objects.requireNonNull(currPos, "currPos");
        Objects.requireNonNull(velocity, "velocity");
        requireFinite(prevPos, "prevPos");
        requireFinite(currPos, "currPos");
        requireFinite(velocity, "velocity");

        double d0 = src.signedDistance(prevPos);
        double d1 = src.signedDistance(currPos);

        // Parallel / no normal motion (also zero-length movement and
        // in-plane sliding): no sign change possible, and d0-d1 would be 0.
        if (d0 == d1) {
            return Optional.empty();
        }
        // Strict sign change, or an endpoint exactly on the plane (SPEC <= 0).
        if (d0 * d1 > 0.0) {
            return Optional.empty();
        }

        int s = d1 > d0 ? 1 : -1; // sign(d1 - d0); d0 != d1 here
        double t = d0 / (d0 - d1);
        Vec3d p = prevPos.add(currPos.sub(prevPos).scale(t));

        GateFrame.LateralOffsets lateral = src.lateralOffsets(p);
        if (Math.hypot(lateral.u(), lateral.v()) > TRAVEL_RADIUS) {
            return Optional.empty();
        }

        // Per-side rotation R_s; equals canonical R for both s (SPEC §9.2).
        FrameRotation rotation = FrameRotation.between(src.facing(), dst.facing(), s);
        Vec3d exitDir = dst.normal().scale(-s);

        Vec3d exitVelocity = rotation.apply(velocity);
        if (exitVelocity.dot(exitDir) < MIN_OUTWARD_SPEED) {
            exitVelocity = exitVelocity.add(exitDir.scale(OUTWARD_NUDGE));
        }

        Vec3d exitPos = dst.center()
                .add(rotation.apply(p.sub(src.center())))
                .add(exitDir.scale(STEP_OUT));

        return Optional.of(new CrossingResult(
                s, t, p, lateral.u(), lateral.v(), exitPos, exitVelocity, rotation));
    }

    /**
     * Swept crossing test deriving velocity from the segment displacement
     * ({@code currPos − prevPos}, i.e. blocks-per-tick for a once-per-tick
     * position sample). Prefer the explicit-velocity overload when the
     * entity's true delta-movement is available.
     */
    public static Optional<CrossingResult> sweep(
            GateFrame src, GateFrame dst, Vec3d prevPos, Vec3d currPos) {
        Objects.requireNonNull(prevPos, "prevPos");
        Objects.requireNonNull(currPos, "currPos");
        return sweep(src, dst, prevPos, currPos, currPos.sub(prevPos));
    }

    private static void requireFinite(Vec3d v, String name) {
        if (!Double.isFinite(v.x()) || !Double.isFinite(v.y()) || !Double.isFinite(v.z())) {
            throw new IllegalArgumentException(name + " must be finite, got " + v);
        }
    }
}
