package io.github.lo3chan.doomgate.compat.ip;

import io.github.lo3chan.doomgate.travel.Facing4;
import io.github.lo3chan.doomgate.travel.FrameRotation;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import qouteall.q_misc_util.my_util.DQuaternion;

/**
 * Converts Doomgate's pure-Java {@link FrameRotation} (travel core) into the
 * Immersive Portals {@link DQuaternion} consumed by
 * {@code PortalAPI.setPortalTransformation} (SPEC §10.3, spike §2).
 *
 * <p><b>Rotation semantics.</b> An IP portal's space transformation is
 * {@code destPos + rotation.rotate(worldOffset)} (IP {@code Portal.transformPoint}),
 * so the quaternion handed to {@code setPortalTransformation} must be exactly the
 * world-to-world rotation {@code R} of SPEC §9.2: it maps a traveller crossing the
 * source gate to the destination gate with {@code R·n_A = −n_B},
 * {@code R·right_A = −right_B}, {@code R·up = up} (front entry exits the far front,
 * back entry exits the far back, velocity rotated by the same {@code R}). For
 * vertical four-facing gates {@code R} is a pure yaw about {@code +Y}, but this
 * conversion is matrix-general, not yaw-special-cased: it feeds the three
 * <i>columns</i> of {@code R} to {@link DQuaternion#matrixToQuaternion(Vec3, Vec3, Vec3)}.
 * Despite the IP source comment calling its parameters "the 3 rows", the
 * implementation reads them as <b>columns</b>: with parameters {@code (x,y,z)} it
 * sets {@code m02=z.x, m20=x.z, m12=z.y, m21=y.z, …} (IP {@code DQuaternion.java}
 * {@code matrixToQuaternion}, lines 367–378), and IP's own callers
 * ({@code fromFacingVecs}, {@code PortalManipulation}) pass basis vectors as
 * columns. Feeding rows instead encodes {@code Rᵀ = R⁻¹}: invisible for
 * same/opposite facings (symmetric {@code R}) but a 180° yaw error for every
 * perpendicular pair (wrong exit side, velocity, lateral mirror, and a backwards
 * reverse portal body) — REVIEW-ipbridge CRITICAL, FIX-4.
 * The reverse portal needs no quaternion of its own:
 * {@code PortalAPI.createReversePortal} conjugates this rotation and rotates the
 * reverse portal body by it (spike §4), which is the correct inverse transform.
 *
 * <p>Isolated in {@code compat/ip} like every other IP-typed class (SPEC §10).
 */
public final class IPFrameRotation {

    private IPFrameRotation() {
    }

    /**
     * Quaternion of the full 3x3 rotation matrix {@code R} (columns in order:
     * {@code col0 = R·e_x}, {@code col1 = R·e_y}, {@code col2 = R·e_z}).
     * {@code DQuaternion.matrixToQuaternion} treats its three parameters as the
     * matrix columns (see class docs), so passing rows would encode {@code Rᵀ}.
     */
    public static DQuaternion quaternion(FrameRotation rotation) {
        Objects.requireNonNull(rotation, "rotation");
        Vec3 col0 = new Vec3(rotation.entry(0, 0), rotation.entry(1, 0), rotation.entry(2, 0));
        Vec3 col1 = new Vec3(rotation.entry(0, 1), rotation.entry(1, 1), rotation.entry(2, 1));
        Vec3 col2 = new Vec3(rotation.entry(0, 2), rotation.entry(1, 2), rotation.entry(2, 2));
        return DQuaternion.matrixToQuaternion(col0, col1, col2);
    }

    /** Convenience: quaternion for {@code R = B_dst(-1) · B_src(+1)ᵀ} between two facings. */
    public static DQuaternion quaternionBetween(Facing4 srcFacing, Facing4 dstFacing) {
        return quaternion(FrameRotation.between(srcFacing, dstFacing));
    }
}
