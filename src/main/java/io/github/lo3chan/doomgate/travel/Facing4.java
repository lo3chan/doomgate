package io.github.lo3chan.doomgate.travel;

import io.github.lo3chan.doomgate.geometry.GateGeometry;

/**
 * The four horizontal facings of a vertical gate (SPEC §5.1), as a pure-Java
 * enum mirroring Minecraft's horizontal {@code Direction} frame.
 *
 * <p>Conventions are <em>imported</em>, not re-derived, from the Wave-3
 * {@link GateGeometry} helpers so travel math can never drift from ring
 * geometry:
 * <ul>
 *   <li>{@code normal} = outward-facing direction (front side),</li>
 *   <li>{@code right} = {@code facing.getClockWise()} — NORTH&rarr;EAST(+X),
 *       EAST&rarr;SOUTH(+Z), SOUTH&rarr;WEST(&minus;X), WEST&rarr;NORTH(&minus;Z),</li>
 *   <li>{@code up} = {@code (0,1,0)} always (see {@link #up()}).</li>
 * </ul>
 *
 * <p>Declaration order and {@link #index()} both follow
 * {@code GateGeometry.FACE_*}: NORTH=0, EAST=1, SOUTH=2, WEST=3 (clockwise
 * order). This is deliberately <b>not</b> Minecraft's {@code Direction}
 * ordinal order; the later MC adapter wave maps {@code Direction} to this
 * enum explicitly.
 *
 * <p>{@link #mcYawDegrees()} is Minecraft's {@code Direction.toYRot()}
 * convention (entity yaw that faces along {@code normal}: SOUTH=0, WEST=90,
 * NORTH=180, EAST=270). It is used only to document the yaw relationships in
 * {@link FrameRotation}; rotations themselves are built from the vectors.
 */
public enum Facing4 {
    NORTH(GateGeometry.FACE_NORTH, 180),
    EAST(GateGeometry.FACE_EAST, 270),
    SOUTH(GateGeometry.FACE_SOUTH, 0),
    WEST(GateGeometry.FACE_WEST, 90);

    private final int index;
    private final Vec3d normal;
    private final Vec3d right;
    private final int mcYawDegrees;

    Facing4(int index, int mcYawDegrees) {
        this.index = index;
        this.mcYawDegrees = mcYawDegrees;
        this.normal = new Vec3d(GateGeometry.normalX(index), 0.0, GateGeometry.normalZ(index));
        this.right = new Vec3d(GateGeometry.rightX(index), 0.0, GateGeometry.rightZ(index));
    }

    /** Index matching {@code GateGeometry.FACE_*} (NORTH=0, EAST=1, SOUTH=2, WEST=3). */
    public int index() {
        return index;
    }

    /** Outward-facing unit normal: front of the gate faces this way (SPEC §5.1). */
    public Vec3d normal() {
        return normal;
    }

    /** Unit {@code right = facing.getClockWise()} vector (clockwise from above, SPEC §5.1). */
    public Vec3d right() {
        return right;
    }

    /** Unit up vector, {@code (0,1,0)} for every vertical facing. */
    public static Vec3d up() {
        return Vec3d.UP;
    }

    /** Minecraft {@code toYRot()} yaw (degrees) of an entity facing along {@link #normal()}. */
    public int mcYawDegrees() {
        return mcYawDegrees;
    }

    /** Next facing 90° clockwise from above ({@code getClockWise()}): N&rarr;E&rarr;S&rarr;W&rarr;N. */
    public Facing4 clockwise() {
        return values()[(index + 1) & 3];
    }

    /** Next facing 90° counter-clockwise from above. */
    public Facing4 counterClockwise() {
        return values()[(index + 3) & 3];
    }

    /** Facing opposite this one. */
    public Facing4 opposite() {
        return values()[(index + 2) & 3];
    }

    /** Facing by {@code GateGeometry} index; the index is masked with {@code & 3} like the GateGeometry helpers. */
    public static Facing4 fromIndex(int index) {
        return values()[index & 3];
    }

    /** Alias for {@link #fromIndex(int)}, named for the Wave-3 convention it consumes. */
    public static Facing4 fromGateGeometryIndex(int index) {
        return fromIndex(index);
    }
}
