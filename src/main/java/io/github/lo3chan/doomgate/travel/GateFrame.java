package io.github.lo3chan.doomgate.travel;

import java.util.Objects;

/**
 * A gate's world frame (SPEC §5.1): center point plus the vertical facing's
 * orthonormal {@code (right, up, normal)} axes.
 *
 * <p>{@code center} is the continuous gate center {@code C} (block center of
 * the aperture center cell, {@code C_block + (0.5,0.5,0.5)} in MC terms; the
 * adapter wave supplies it). Front of the gate is the {@code +normal} side.
 *
 * <p>Pure Java value type; no Minecraft types.
 */
public record GateFrame(Vec3d center, Facing4 facing) {

    /** Lateral (in-plane) offsets of a point: {@code u} along {@code right}, {@code v} along {@code up}. */
    public record LateralOffsets(double u, double v) {
    }

    public GateFrame {
        Objects.requireNonNull(center, "center");
        Objects.requireNonNull(facing, "facing");
    }

    public static GateFrame of(Vec3d center, Facing4 facing) {
        return new GateFrame(center, facing);
    }

    /** Outward-facing unit normal (front direction). */
    public Vec3d normal() {
        return facing.normal();
    }

    /** Unit right vector, clockwise from normal viewed from above. */
    public Vec3d right() {
        return facing.right();
    }

    /** Unit up vector, {@code (0,1,0)}. */
    public Vec3d up() {
        return Vec3d.UP;
    }

    /**
     * Signed distance from the gate plane along the normal (SPEC §9.1):
     * {@code dot(p - center, normal)}. Positive on the front side, negative
     * behind the gate, zero in the plane.
     */
    public double signedDistance(Vec3d p) {
        Objects.requireNonNull(p, "p");
        return p.sub(center).dot(normal());
    }

    /**
     * Lateral offsets {@code (u, v)} of a point: {@code u} along
     * {@link #right()}, {@code v} along {@link #up()} (SPEC §9.1). The
     * aperture test is {@code hypot(u, v) <= 3.25}.
     */
    public LateralOffsets lateralOffsets(Vec3d p) {
        Objects.requireNonNull(p, "p");
        Vec3d rel = p.sub(center);
        return new LateralOffsets(rel.dot(right()), rel.dot(up()));
    }

    /**
     * Lateral component of {@code p - center} (SPEC §9.1
     * {@code lateral = rel - normal * dot(rel, normal)}): the in-plane
     * displacement from the center, with the normal component removed.
     */
    public Vec3d lateralVector(Vec3d p) {
        Objects.requireNonNull(p, "p");
        Vec3d rel = p.sub(center);
        return rel.sub(normal().scale(rel.dot(normal())));
    }

    /** World point at lateral offsets {@code (u, v)} and signed plane distance {@code d}. */
    public Vec3d pointAt(double u, double v, double d) {
        return center
                .add(right().scale(u))
                .add(up().scale(v))
                .add(normal().scale(d));
    }
}
