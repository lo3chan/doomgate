package io.github.lo3chan.doomgate.travel;

import java.util.Arrays;
import java.util.Objects;

/**
 * Proper (det&nbsp;=&nbsp;+1) frame rotation between two vertical gates
 * (SPEC §9.2).
 *
 * <p>The basis of a facing {@code f} at side sign {@code s ∈ {+1,-1}} is the
 * 3×3 matrix with columns
 * <pre>
 *   B(f, s) = [ s·right_f , up , s·normal_f ]
 * </pre>
 * ({@link #basisColumns(Facing4, int)}). Frame compositions flip both
 * horizontal axes, keeping each basis improper (det&nbsp;=&nbsp;&minus;1) so
 * their quotient is a proper rotation.
 *
 * <p><b>Canonical rotation (SPEC §9.2 literal):</b>
 * {@code R = B_dst(-1) · B_src(+1)ᵀ}, i.e. {@link #between(Facing4, Facing4)}.
 * It maps {@code normal_A → −normal_B}, {@code right_A → −right_B},
 * {@code up → up}, hence for a crossing side {@code s} also
 * {@code s·normal_A → −s·normal_B} and {@code s·right_A → −s·right_B} by
 * linearity. The per-side form {@code R_s = B_dst(-s) · B_src(s)ᵀ} (the
 * FC-row-4 correction of Hy's original {@code B_dst(-1)}-for-both-sides
 * algebra) is {@link #between(Facing4, Facing4, int)}; because flipping
 * {@code s} flips one horizontal column in <em>both</em> bases, the signs
 * cancel and {@code R_(+1) == R_(-1) == R} for every facing pair — the
 * SPEC §16 identity. One rotation therefore serves front and back crossings
 * alike (see {@code CrossingMath}: exit side still depends on {@code s}).
 *
 * <p><b>Yaw conventions.</b> For vertical 4-facing gates {@code R} is a pure
 * yaw about {@code +Y}. This class pins the sign conventions explicitly
 * because SPEC §9.2 asserts the shorthand
 * {@code facingB.toYRot() − facingA.toYRot()} (for which see
 * {@link #facingYawDeltaDegrees()}) while also warning to "flip sign if
 * mirrored in first visual test":
 * <ul>
 *   <li>{@link #yawDegrees()} — right-handed angle φ about {@code +Y} with
 *       {@code R_y(φ) = [[cosφ,0,sinφ],[0,1,0],[−sinφ,0,cosφ]]}, in
 *       {@code (-180, 180]}. {@code apply(v)} equals {@code R_y(yawDegrees)·v}.</li>
 *   <li>{@link #mcYawDeltaDegrees()} — amount to <em>add</em> to a Minecraft
 *       entity yaw (so a southbound traveller exiting an east-facing gate
 *       gets yaw −90°). MC yaw increases clockwise from above, opposite to
 *       the right-handed sense about {@code +Y}, so this is
 *       {@code −yawDegrees()} normalized. The later FallbackTeleporter
 *       camera code must use this, not the raw facing-delta shorthand.</li>
 *   <li>Relationship (all 16 pairs, normalized):
 *       {@code yawDegrees ≡ 180° − facingYawDeltaDegrees()}. The shorthand
 *       therefore coincides with {@code yawDegrees()} only for perpendicular
 *       facings, and is 180° off for same/opposite facings — the SPEC
 *       ambiguity this convention resolves. Vectors are authoritative:
 *       {@code R·n_A = −n_B} et al. hold by construction.</li>
 * </ul>
 *
 * <p>Immutable; pure Java, no Minecraft types.
 */
public final class FrameRotation {

    private final Facing4 srcFacing;
    private final Facing4 dstFacing;
    /** Row-major 3×3 matrix, length 9, never aliased. */
    private final double[] m;

    private FrameRotation(Facing4 srcFacing, Facing4 dstFacing, double[] matrix9) {
        this.srcFacing = srcFacing;
        this.dstFacing = dstFacing;
        this.m = matrix9.clone();
    }

    /**
     * Columns of {@code B(f, s) = [s·right, up, s·normal]}.
     *
     * @throws IllegalArgumentException if {@code s} is not {@code +1} or {@code -1}
     */
    public static Vec3d[] basisColumns(Facing4 facing, int s) {
        Objects.requireNonNull(facing, "facing");
        requireSide(s);
        return new Vec3d[] {
            facing.right().scale(s),
            Vec3d.UP,
            facing.normal().scale(s)
        };
    }

    /** Canonical SPEC §9.2 rotation {@code B_dst(-1) · B_src(+1)ᵀ}. */
    public static FrameRotation between(Facing4 src, Facing4 dst) {
        return between(src, dst, 1);
    }

    /** Canonical rotation between two gate frames (facings only; centers do not affect R). */
    public static FrameRotation between(GateFrame src, GateFrame dst) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        return between(src.facing(), dst.facing());
    }

    /**
     * Per-crossing-side rotation {@code R_s = B_dst(-s) · B_src(s)ᵀ}
     * (FC row 4 correction). Equal to {@link #between(Facing4, Facing4)}
     * for both {@code s = +1} and {@code s = -1}.
     *
     * @throws IllegalArgumentException if {@code s} is not {@code +1} or {@code -1}
     */
    public static FrameRotation between(Facing4 src, Facing4 dst, int s) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        requireSide(s);
        Vec3d[] srcCols = basisColumns(src, s);
        Vec3d[] dstCols = basisColumns(dst, -s);
        // R = B_dst · B_srcᵀ  ⇒  R[row][col] = Σ_k dstCols[k][row] · srcCols[k][col]
        double[] matrix = new double[9];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                double sum = 0.0;
                for (int k = 0; k < 3; k++) {
                    sum += dstCols[k].component(row) * srcCols[k].component(col);
                }
                matrix[row * 3 + col] = sum;
            }
        }
        return new FrameRotation(src, dst, matrix);
    }

    /** Per-side rotation between two gate frames; see {@link #between(Facing4, Facing4, int)}. */
    public static FrameRotation between(GateFrame src, GateFrame dst, int s) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        return between(src.facing(), dst.facing(), s);
    }

    private static void requireSide(int s) {
        if (s != 1 && s != -1) {
            throw new IllegalArgumentException("side s must be +1 or -1, got " + s);
        }
    }

    /** Source facing this rotation was built from (may be null only for a transposed generic copy). */
    public Facing4 srcFacing() {
        return srcFacing;
    }

    /** Destination facing this rotation was built to. */
    public Facing4 dstFacing() {
        return dstFacing;
    }

    /** Applies {@code R} to {@code v}: {@code R·v} (speed preserved; proper rotation). */
    public Vec3d apply(Vec3d v) {
        Objects.requireNonNull(v, "v");
        return new Vec3d(
                m[0] * v.x() + m[1] * v.y() + m[2] * v.z(),
                m[3] * v.x() + m[4] * v.y() + m[5] * v.z(),
                m[6] * v.x() + m[7] * v.y() + m[8] * v.z());
    }

    /** Matrix entry {@code R[row][col]}, row/col in {@code 0..2}. */
    public double entry(int row, int col) {
        if (row < 0 || row > 2 || col < 0 || col > 2) {
            throw new IllegalArgumentException("row/col must be in 0..2, got (" + row + "," + col + ")");
        }
        return m[row * 3 + col];
    }

    /** Deep copy of the matrix as {@code double[3][3]} row-major: {@code result[row][col] = R[row][col]}. */
    public double[][] matrix() {
        return new double[][] {
            {m[0], m[1], m[2]},
            {m[3], m[4], m[5]},
            {m[6], m[7], m[8]}
        };
    }

    /** Determinant of {@code R}; {@code +1} for every facing pair (SPEC §9.2). */
    public double determinant() {
        return m[0] * (m[4] * m[8] - m[5] * m[7])
                - m[1] * (m[3] * m[8] - m[5] * m[6])
                + m[2] * (m[3] * m[7] - m[4] * m[6]);
    }

    /** Transpose ({@code Rᵀ}, facings swapped). For a rotation matrix this is also the inverse. */
    public FrameRotation transpose() {
        double[] t = {
            m[0], m[3], m[6],
            m[1], m[4], m[7],
            m[2], m[5], m[8]
        };
        return new FrameRotation(dstFacing, srcFacing, t);
    }

    /** Inverse rotation; equals {@code transpose()} and {@code between(dst, src)} for facing-built instances. */
    public FrameRotation inverse() {
        return transpose();
    }

    /**
     * Right-handed yaw angle φ about {@code +Y} of this rotation, degrees in
     * {@code (-180, 180]}, such that {@code apply(v) = R_y(φ)·v} with
     * {@code R_y(φ) = [[cosφ,0,sinφ],[0,1,0],[−sinφ,0,cosφ]]} — i.e.
     * {@code atan2(R[0][2], R[0][0])} normalized. Valid for the pure-yaw
     * rotations built by {@code between(...)} (all vertical facing pairs).
     */
    public double yawDegrees() {
        return normalize180(Math.toDegrees(Math.atan2(entry(0, 2), entry(0, 0))));
    }

    /**
     * Amount to <b>add to a Minecraft entity yaw</b> degrees (normalized to
     * {@code (-180, 180]}): {@code −yawDegrees()}. MC yaw runs clockwise from
     * above, opposite to the right-handed {@code +Y} sense, so adding this
     * to the traveller's yaw faces them along {@code R·(their old facing)}.
     */
    public double mcYawDeltaDegrees() {
        return normalize180(-yawDegrees());
    }

    /**
     * Raw SPEC shorthand {@code dst.toYRot() − src.toYRot()} normalized to
     * {@code (-180, 180]}. Documented for traceability only: it is
     * <b>not</b> in general the rotation above — see class docs
     * ({@code yawDegrees ≡ 180° − facingYawDeltaDegrees()}).
     */
    public double facingYawDeltaDegrees() {
        Objects.requireNonNull(srcFacing, "srcFacing");
        Objects.requireNonNull(dstFacing, "dstFacing");
        return normalize180((double) dstFacing.mcYawDegrees() - (double) srcFacing.mcYawDegrees());
    }

    /** Normalizes degrees to {@code (-180, 180]} (so both 180 and −180 map to 180). */
    public static double normalize180(double degrees) {
        double a = degrees % 360.0;
        if (a <= -180.0) {
            a += 360.0;
        } else if (a > 180.0) {
            a -= 360.0;
        }
        return a;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof FrameRotation other && Arrays.equals(m, other.m);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(m);
    }

    @Override
    public String toString() {
        return "FrameRotation[" + srcFacing + "->" + dstFacing + " " + Arrays.toString(m) + "]";
    }
}
