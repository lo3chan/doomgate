package io.github.lo3chan.doomgate.compat.sj;

import java.util.Objects;

/**
 * Pure-Java frame math for the Stargate Journey compat bridge: portal sizing,
 * the frame-constrained rotation between two SJ gate frames, and the
 * wormhole-open predicate. No Minecraft, SJ or IP types anywhere — every input
 * is a primitive ({@code double} components / {@code int} tick counters /
 * {@code boolean} flags), so the whole class is unit-testable without a
 * Minecraft bootstrap (SPEC §16 style, cf. {@code travel.FrameRotationTest}).
 *
 * <p><b>SJ frame convention (verified in SJ 0.6.56 source, branch {@code main}):</b>
 * SJ relative coordinates are X&nbsp;=&nbsp;forward, Y&nbsp;=&nbsp;up,
 * Z&nbsp;=&nbsp;right ({@code api/stargate/Stargate.java:132-145}
 * {@code toStargateCoords}), and right is <i>derived</i> as
 * {@code forward × up} ({@code common/misc/CoordinateHelper.java:138-141,165}),
 * so a gate frame {@code (forward, up, right)} is a right-handed orthonormal
 * basis (det&nbsp;+1: {@code up × (forward × up) = forward} for orthonormal
 * inputs). The rotation below,
 * <pre>
 *   R = [ -dstForward | dstUp | -dstRight ] · [ srcForward | srcUp | srcRight ]ᵀ
 * </pre>
 * maps {@code srcForward → −dstForward}, {@code srcUp → dstUp},
 * {@code srcRight → −dstRight} (det&nbsp;+1). This is exactly SJ's own traveller
 * transform: {@code CoordinateHelper.Relative.rotateVector}
 * ({@code common/misc/CoordinateHelper.java:163-172}) mirrors forward and right
 * and preserves up, and the receiving gate uses the same mirrored basis in
 * {@code Stargate.fromStargateCoords(..., mirror=true)}
 * ({@code api/stargate/Stargate.java:155-162}). Front entry (velocity along
 * {@code −srcForward}) therefore exits the destination front moving along
 * {@code +dstForward}, and back entry exits the back — the same SPEC §9.2
 * algebra as Doomgate's {@code travel.FrameRotation}, generalized from
 * vertical 4-facing gates to arbitrary SJ orientations (SJ gates may be
 * mounted non-vertically; {@code common/block_entities/stargate/
 * AbstractStargateEntity.java:1404-1410} already special-cases non-REGULAR
 * orientations for its centre height).
 */
public final class SJFrameMath {

    /** SJ canonical inner radius ({@code common/sgjourney/Wormhole.java:49} {@code INNER_RADIUS = 2.5}). */
    public static final double DEFAULT_INNER_RADIUS = 2.5;

    /** Portal diameter used when neither gate reports a usable inner radius: 2 × 2.5. */
    public static final double DEFAULT_DIAMETER = 2.0 * DEFAULT_INNER_RADIUS;

    /** Sane clamp range for the IP portal diameter (blocks). */
    public static final double MIN_DIAMETER = 2.0;
    public static final double MAX_DIAMETER = 8.0;

    /** Orthonormality tolerance applied after normalizing an SJ frame vector triple. */
    private static final double ORTHO_TOLERANCE = 1e-3;

    private SJFrameMath() {
    }

    /** Immutable primitive 3-vector (centre offsets, basis vectors, test vectors). */
    public record Vec(double x, double y, double z) {

        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }

        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        public double dot(Vec other) {
            Objects.requireNonNull(other, "other");
            return x * other.x + y * other.y + z * other.z;
        }

        public Vec cross(Vec other) {
            Objects.requireNonNull(other, "other");
            return new Vec(
                    y * other.z - z * other.y,
                    z * other.x - x * other.z,
                    x * other.y - y * other.x);
        }

        public Vec scale(double s) {
            return new Vec(x * s, y * s, z * s);
        }

        public Vec negate() {
            return scale(-1.0);
        }

        /**
         * Unit vector in the same direction.
         *
         * @throws IllegalArgumentException if non-finite or (near-)zero — SJ reports
         *                                  {@code <= 0} inner radius / null vectors for
         *                                  formless gates ({@code Stargate.java:127-129})
         */
        public Vec normalizedOrThrow(String role) {
            if (!isFinite()) {
                throw new IllegalArgumentException(role + " vector is not finite: " + this);
            }
            double len = length();
            if (!(len > 1e-9)) {
                throw new IllegalArgumentException(role + " vector is (near-)zero: " + this);
            }
            return scale(1.0 / len);
        }
    }

    /** One gate's SJ frame: forward, up, right (each a unit vector after normalization). */
    public record Frame(Vec forward, Vec up, Vec right) {

        public Frame {
            Objects.requireNonNull(forward, "forward");
            Objects.requireNonNull(up, "up");
            Objects.requireNonNull(right, "right");
        }

        /** Frame from raw basis components, as extracted from SJ vectors by the bridge. */
        public static Frame of(double fx, double fy, double fz,
                               double ux, double uy, double uz,
                               double rx, double ry, double rz) {
            return new Frame(new Vec(fx, fy, fz), new Vec(ux, uy, uz), new Vec(rx, ry, rz));
        }

        /**
         * Normalized copy, validated as a right-handed orthonormal SJ frame.
         *
         * @throws IllegalArgumentException on non-finite/zero vectors, non-unit
         *                                  (after normalization) or non-orthogonal triples,
         *                                  or {@code right ≠ forward × up} beyond tolerance
         */
        public Frame normalizedValidated() {
            Vec f = forward.normalizedOrThrow("forward");
            Vec u = up.normalizedOrThrow("up");
            Vec r = right.normalizedOrThrow("right");
            if (Math.abs(f.dot(u)) > ORTHO_TOLERANCE
                    || Math.abs(f.dot(r)) > ORTHO_TOLERANCE
                    || Math.abs(u.dot(r)) > ORTHO_TOLERANCE) {
                throw new IllegalArgumentException("SJ frame is not orthogonal: F·U=" + f.dot(u)
                        + " F·R=" + f.dot(r) + " U·R=" + u.dot(r) + " frame=" + this);
            }
            Vec expectedRight = f.cross(u);
            double drift = Math.max(Math.abs(expectedRight.x() - r.x()),
                    Math.max(Math.abs(expectedRight.y() - r.y()),
                            Math.abs(expectedRight.z() - r.z())));
            if (drift > ORTHO_TOLERANCE) {
                throw new IllegalArgumentException("SJ frame is not right-handed (right != forward x up): "
                        + "expected " + expectedRight + " got " + r);
            }
            return new Frame(f, u, r);
        }
    }

    // ------------------------------------------------------------------
    // Portal sizing
    // ------------------------------------------------------------------

    /**
     * Clamped portal diameter for one gate inner radius: {@code clamp(2·r)}.
     * Non-finite or non-positive radii (SJ formless gates report {@code <= 0},
     * {@code api/stargate/Stargate.java:127-129}) fall back to the SJ canonical
     * inner radius 2.5 ({@code Wormhole.java:49}), i.e. diameter 5.0.
     */
    public static double clampDiameter(double innerRadius) {
        double radius = usableRadius(innerRadius);
        return Math.max(MIN_DIAMETER, Math.min(MAX_DIAMETER, 2.0 * radius));
    }

    /**
     * Portal diameter for a gate pair: derived from the <i>smaller</i> usable
     * inner radius so the round IP portal fits inside both SJ apertures
     * (SJ wormhole travel itself gates on the shared {@code Wormhole.INNER_RADIUS}
     * 2.5 ball, {@code Wormhole.java:49-65}).
     */
    public static double diameterFor(double srcInnerRadius, double dstInnerRadius) {
        double radius = Math.min(usableRadius(srcInnerRadius), usableRadius(dstInnerRadius));
        return Math.max(MIN_DIAMETER, Math.min(MAX_DIAMETER, 2.0 * radius));
    }

    private static double usableRadius(double innerRadius) {
        return Double.isFinite(innerRadius) && innerRadius > 0.0
                ? innerRadius
                : DEFAULT_INNER_RADIUS;
    }

    // ------------------------------------------------------------------
    // Frame rotation R (row-major 3x3, length 9)
    // ------------------------------------------------------------------

    /**
     * Row-major 3×3 matrix of {@code R} with
     * {@code R·srcForward = −dstForward}, {@code R·srcUp = dstUp},
     * {@code R·srcRight = −dstRight} (det&nbsp;+1 for right-handed frames).
     * Computed as {@code B_dst' · B_srcᵀ} with columns
     * {@code B_src = [F_s | U_s | R_s]}, {@code B_dst' = [−F_d | U_d | −R_d]}:
     * {@code R[row][col] = Σ_k B_dst'[k][row] · B_src[k][col]}.
     *
     * @throws IllegalArgumentException if either frame fails validation
     */
    public static double[] rotationMatrix9(Frame src, Frame dst) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        Frame s = src.normalizedValidated();
        Frame d = dst.normalizedValidated();
        Vec[] srcCols = {s.forward(), s.up(), s.right()};
        Vec[] dstCols = {d.forward().negate(), d.up(), d.right().negate()};
        double[] m = new double[9];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                double sum = 0.0;
                sum += component(dstCols[0], row) * component(srcCols[0], col);
                sum += component(dstCols[1], row) * component(srcCols[1], col);
                sum += component(dstCols[2], row) * component(srcCols[2], col);
                m[row * 3 + col] = sum;
            }
        }
        return m;
    }

    /** Applies a row-major 3×3 matrix: {@code R·v}. */
    public static Vec apply(double[] matrix9, Vec v) {
        Objects.requireNonNull(matrix9, "matrix9");
        Objects.requireNonNull(v, "v");
        if (matrix9.length != 9) {
            throw new IllegalArgumentException("matrix9 must have length 9, got " + matrix9.length);
        }
        return new Vec(
                matrix9[0] * v.x() + matrix9[1] * v.y() + matrix9[2] * v.z(),
                matrix9[3] * v.x() + matrix9[4] * v.y() + matrix9[5] * v.z(),
                matrix9[6] * v.x() + matrix9[7] * v.y() + matrix9[8] * v.z());
    }

    /** Determinant of a row-major 3×3 matrix (+1 for every {@link #rotationMatrix9} output). */
    public static double determinant(double[] m) {
        Objects.requireNonNull(m, "m");
        if (m.length != 9) {
            throw new IllegalArgumentException("matrix must have length 9, got " + m.length);
        }
        return m[0] * (m[4] * m[8] - m[5] * m[7])
                - m[1] * (m[3] * m[8] - m[5] * m[6])
                + m[2] * (m[3] * m[7] - m[4] * m[6]);
    }

    // ------------------------------------------------------------------
    // Wormhole-open predicate (SJ 0.6.56 tick counters)
    // ------------------------------------------------------------------

    /**
     * Whether the wormhole is past its kawoosh and IP travel may be enabled,
     * from SJ tick counters plus both gates' open flags.
     *
     * <p>Semantics (verified in {@code common/sgjourney/StargateConnection.java}):
     * with a kawoosh, {@code getOpenTime()} returns the {@code openTime} field
     * which only advances once {@code connectionTime} passes the kawoosh ticks
     * ({@code :597-603,703-706}), and {@code StargateConnection.tick} returns
     * before any wormhole travel until then ({@code :543-544}); without a
     * kawoosh, {@code getOpenTime()} returns {@code connectionTime} directly
     * ({@code :705}) and travel starts on the first tick — so for
     * no-kawoosh connections the connection-time counter is the right signal.
     * Either gate reporting {@code isWormholeOpen()} (kawoosh done,
     * {@code api/stargate/Stargate.java:296-298}; BE-backed by
     * {@code openTime > 0}, {@code AbstractStargateEntity.java:1281-1284})
     * on <i>both</i> ends also proves openness regardless of counter skew.
     */
    public static boolean isOpen(int openTime, int connectionTime, boolean doKawoosh,
                                 boolean srcGateOpen, boolean dstGateOpen) {
        if (srcGateOpen && dstGateOpen) {
            return true;
        }
        return doKawoosh ? openTime > 0 : connectionTime > 0;
    }

    /** Component access helper for {@link Vec} by axis index (0=x, 1=y, 2=z). */
    private static double component(Vec v, int axis) {
        return switch (axis) {
            case 0 -> v.x();
            case 1 -> v.y();
            case 2 -> v.z();
            default -> throw new IllegalArgumentException("axis must be 0..2, got " + axis);
        };
    }
}
