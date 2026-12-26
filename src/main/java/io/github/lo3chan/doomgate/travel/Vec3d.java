package io.github.lo3chan.doomgate.travel;

import java.util.Objects;

/**
 * Immutable 3-vector in {@code double} precision (SPEC §9 pure core).
 *
 * <p>Pure Java: no Minecraft types. The later FallbackTeleporter wave adapts
 * {@code net.minecraft.world.phys.Vec3} to/from this record. All operations
 * return new instances; {@link #ZERO} normalizes to itself (see
 * {@link #normalized()}).
 */
public record Vec3d(double x, double y, double z) {

    public static final Vec3d ZERO = new Vec3d(0.0, 0.0, 0.0);

    /** World up, {@code (0,1,0)} — the {@code up} axis of every gate frame (SPEC §5.1). */
    public static final Vec3d UP = new Vec3d(0.0, 1.0, 0.0);

    public Vec3d add(Vec3d other) {
        Objects.requireNonNull(other, "other");
        return new Vec3d(x + other.x, y + other.y, z + other.z);
    }

    public Vec3d sub(Vec3d other) {
        Objects.requireNonNull(other, "other");
        return new Vec3d(x - other.x, y - other.y, z - other.z);
    }

    public Vec3d scale(double scalar) {
        return new Vec3d(x * scalar, y * scalar, z * scalar);
    }

    public Vec3d negate() {
        return scale(-1.0);
    }

    public double dot(Vec3d other) {
        Objects.requireNonNull(other, "other");
        return x * other.x + y * other.y + z * other.z;
    }

    public Vec3d cross(Vec3d other) {
        Objects.requireNonNull(other, "other");
        return new Vec3d(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x);
    }

    public double lengthSquared() {
        return dot(this);
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    /** Length of the projection onto the horizontal (XZ) plane. */
    public double horizontalLength() {
        return Math.hypot(x, z);
    }

    /**
     * Unit-length copy of this vector. The zero vector normalizes to
     * {@link #ZERO} rather than producing NaN components.
     */
    public Vec3d normalized() {
        double len = length();
        return len == 0.0 ? ZERO : scale(1.0 / len);
    }

    /** Component by axis index: 0 = x, 1 = y, 2 = z. */
    public double component(int axis) {
        return switch (axis) {
            case 0 -> x;
            case 1 -> y;
            case 2 -> z;
            default -> throw new IllegalArgumentException("axis must be 0, 1 or 2, got " + axis);
        };
    }
}
