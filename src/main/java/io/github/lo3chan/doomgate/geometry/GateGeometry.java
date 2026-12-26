package io.github.lo3chan.doomgate.geometry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java geometry for the Doomgate Ring (SPEC §5, Hy 60-cell annulus, winner).
 *
 * <p>All coordinates are local integer offsets {@code (u, v)} in the ring's vertical plane:
 * {@code u} along {@code right = facing.getClockWise()} and {@code v} along {@code up = +Y}.
 * World block position: {@code blockPos(u,v) = C_block + right*u + up*v}, where {@code C_block}
 * is the center block position (an aperture cell) and the assembled structure spans 11x11.
 *
 * <p><b>Naming note (intentional, differs from SPEC §5.3's heading):</b> SPEC §5.3 labels the
 * 60-cell annulus table "RING_OFFSETS", but the SPEC text also says 51 {@code gate_block}
 * cells plus 9 {@code chevron_block} cells replace 9 of the 60 band cells.
 * This class therefore exposes:
 * <ul>
 *   <li>{@link #BAND_OFFSETS} — the full 60-cell annulus ({@code 3.5 < hypot(u,v) <= 5.5}),
 *       exactly the 60-entry table in SPEC §5.3;</li>
 *   <li>{@link #RUNE_SOCKET_OFFSETS} — the 9 locksocket cells ({@code chevron_block}),
 *       index 0 (top, {@code (0,4)}) through index 8, 40 degrees apart clockwise;</li>
 *   <li>{@link #RING_OFFSETS} — the 51 {@code gate_block} cells: {@code BAND_OFFSETS} minus
 *       {@code RUNE_SOCKET_OFFSETS};</li>
 *   <li>{@link #APERTURE_OFFSETS} — the 37 open cells ({@code hypot(u,v) <= 3.5}, 7x7 circle).</li>
 * </ul>
 *
 * <p>No Minecraft types are referenced here; the class is safe to use from plain JUnit tests.
 */
public final class GateGeometry {

    /** Local offset in the gate plane: {@code u} along right, {@code v} along up. */
    public record Offset(int u, int v) {
        public Offset {
            // no validation: offsets are plain integer coordinates
        }
    }

    /** Master block cell (bottom-center of the band); the GateBlockEntity lives here. */
    public static final Offset MASTER_OFFSET = new Offset(0, -5);

    /**
     * Offset from the master cell to the center block {@code C_block}.
     * {@code C_block = master + (0,+5,0)} (vertical gates; facing-independent).
     */
    public static final Offset CENTER_FROM_MASTER = new Offset(0, 5);

    // ------------------------------------------------------------------
    // Facing frame (pure integer math mirroring Minecraft's Direction).
    // Index order chosen here: 0 = NORTH, 1 = EAST, 2 = SOUTH, 3 = WEST.
    // (This is NOT Minecraft's Direction ordinal / 2D data order; the
    //  detector maps Direction -> this index explicitly.)
    // ------------------------------------------------------------------

    public static final int FACE_NORTH = 0;
    public static final int FACE_EAST = 1;
    public static final int FACE_SOUTH = 2;
    public static final int FACE_WEST = 3;

    /** Outward-facing normal X for a horizontal facing index. */
    public static int normalX(int facing) {
        return switch (facing & 3) {
            case FACE_NORTH -> 0;
            case FACE_EAST -> 1;
            case FACE_SOUTH -> 0;
            default -> -1; // WEST
        };
    }

    /** Outward-facing normal Z for a horizontal facing index. */
    public static int normalZ(int facing) {
        return switch (facing & 3) {
            case FACE_NORTH -> -1;
            case FACE_EAST -> 0;
            case FACE_SOUTH -> 1;
            default -> 0; // WEST
        };
    }

    /**
     * Right vector X ({@code facing.getClockWise()}) for a horizontal facing index.
     * NORTH -> EAST (+X), EAST -> SOUTH (+Z), SOUTH -> WEST (-X), WEST -> NORTH (-Z).
     */
    public static int rightX(int facing) {
        return switch (facing & 3) {
            case FACE_NORTH -> 1;
            case FACE_EAST -> 0;
            case FACE_SOUTH -> -1;
            default -> 0; // WEST
        };
    }

    /** Right vector Z ({@code facing.getClockWise()}) for a horizontal facing index. */
    public static int rightZ(int facing) {
        return switch (facing & 3) {
            case FACE_NORTH -> 0;
            case FACE_EAST -> 1;
            case FACE_SOUTH -> 0;
            default -> -1; // WEST
        };
    }

    /**
     * World delta {@code {dx, dy, dz}} for a local offset in a gate with the given facing:
     * {@code right*u + up*v}.
     */
    public static int[] worldDelta(Offset local, int facing) {
        return new int[] {
                rightX(facing) * local.u(),
                local.v(),
                rightZ(facing) * local.u()
        };
    }

    /** World delta from the master cell to the center block {@code C_block}; always {@code {0,5,0}}. */
    public static int[] centerFromMasterDelta() {
        return new int[] {0, CENTER_FROM_MASTER.v(), 0};
    }

    // ------------------------------------------------------------------
    // Hardcoded tables (SPEC §5.3)
    // ------------------------------------------------------------------

    /** 60-cell annulus, SPEC §5.3 order (v descending). Immutable, insertion-ordered. */
    public static final List<Offset> BAND_OFFSETS = List.of(
            // v = +5
            o(-2, 5), o(-1, 5), o(0, 5), o(1, 5), o(2, 5),
            // v = +4
            o(-3, 4), o(-2, 4), o(-1, 4), o(0, 4), o(1, 4), o(2, 4), o(3, 4),
            // v = +3
            o(-4, 3), o(-3, 3), o(-2, 3), o(2, 3), o(3, 3), o(4, 3),
            // v = +2
            o(-5, 2), o(-4, 2), o(-3, 2), o(3, 2), o(4, 2), o(5, 2),
            // v = +1
            o(-5, 1), o(-4, 1), o(4, 1), o(5, 1),
            // v = 0
            o(-5, 0), o(-4, 0), o(4, 0), o(5, 0),
            // v = -1
            o(-5, -1), o(-4, -1), o(4, -1), o(5, -1),
            // v = -2
            o(-5, -2), o(-4, -2), o(-3, -2), o(3, -2), o(4, -2), o(5, -2),
            // v = -3
            o(-4, -3), o(-3, -3), o(-2, -3), o(2, -3), o(3, -3), o(4, -3),
            // v = -4
            o(-3, -4), o(-2, -4), o(-1, -4), o(0, -4), o(1, -4), o(2, -4), o(3, -4),
            // v = -5
            o(-2, -5), o(-1, -5), o(0, -5), o(1, -5), o(2, -5)
    );

    /** 9 Rune Locksocket cells ({@code chevron_block}), index 0 = top (0,4), 40 degrees clockwise. */
    public static final List<Offset> RUNE_SOCKET_OFFSETS = List.of(
            o(0, 4),    // 0
            o(3, 3),    // 1
            o(4, 1),    // 2
            o(4, -2),   // 3
            o(2, -4),   // 4
            o(-2, -4),  // 5
            o(-4, -2),  // 6
            o(-4, 1),   // 7
            o(-3, 3)    // 8
    );

    /** 51 {@code gate_block} cells: the 60-cell band minus the 9 locksockets. SPEC §5.3 order preserved. */
    public static final List<Offset> RING_OFFSETS = buildRingOffsets();

    /** 37 aperture cells: {@code hypot(u,v) <= 3.5}, derived (not hardcoded), v descending. */
    public static final List<Offset> APERTURE_OFFSETS = buildApertureOffsets();

    private static final Set<Offset> BAND_SET = Set.copyOf(new LinkedHashSet<>(BAND_OFFSETS));
    private static final Set<Offset> RING_SET = Set.copyOf(new LinkedHashSet<>(RING_OFFSETS));
    private static final Set<Offset> SOCKET_SET = Set.copyOf(new LinkedHashSet<>(RUNE_SOCKET_OFFSETS));
    private static final Set<Offset> APERTURE_SET = Set.copyOf(new LinkedHashSet<>(APERTURE_OFFSETS));

    private GateGeometry() {
    }

    private static Offset o(int u, int v) {
        return new Offset(u, v);
    }

    private static List<Offset> buildRingOffsets() {
        List<Offset> ring = new ArrayList<>(BAND_OFFSETS.size() - RUNE_SOCKET_OFFSETS.size());
        Set<Offset> sockets = new LinkedHashSet<>(RUNE_SOCKET_OFFSETS);
        for (Offset offset : BAND_OFFSETS) {
            if (!sockets.contains(offset)) {
                ring.add(offset);
            }
        }
        return List.copyOf(ring);
    }

    private static List<Offset> buildApertureOffsets() {
        List<Offset> aperture = new ArrayList<>();
        for (int v = 3; v >= -3; v--) {
            for (int u = -3; u <= 3; u++) {
                if (Math.hypot(u, v) <= 3.5) {
                    aperture.add(o(u, v));
                }
            }
        }
        return List.copyOf(aperture);
    }

    // ------------------------------------------------------------------
    // Membership / lookup helpers
    // ------------------------------------------------------------------

    public static boolean isBand(Offset offset) {
        return BAND_SET.contains(offset);
    }

    public static boolean isRing(Offset offset) {
        return RING_SET.contains(offset);
    }

    public static boolean isSocket(Offset offset) {
        return SOCKET_SET.contains(offset);
    }

    public static boolean isAperture(Offset offset) {
        return APERTURE_SET.contains(offset);
    }

    /** Index 0..8 of a locksocket offset, or -1 if not a socket. */
    public static int socketIndex(Offset offset) {
        return RUNE_SOCKET_OFFSETS.indexOf(offset);
    }

    public static Offset masterOffset() {
        return MASTER_OFFSET;
    }

    /** {@code true} if all tables are internally consistent (band = ring + sockets, sizes correct). */
    public static boolean tablesConsistent() {
        return BAND_OFFSETS.size() == 60
                && RING_OFFSETS.size() == 51
                && RUNE_SOCKET_OFFSETS.size() == 9
                && APERTURE_OFFSETS.size() == 37
                && BAND_SET.size() == 60
                && RING_SET.size() == 51
                && SOCKET_SET.size() == 9
                && APERTURE_SET.size() == 37
                && BAND_SET.containsAll(SOCKET_SET)
                && BAND_SET.containsAll(RING_SET)
                && RING_SET.contains(MASTER_OFFSET);
    }

    // ------------------------------------------------------------------
    // Pure rotation / mirror helpers for the offset plane
    // ------------------------------------------------------------------

    /** Rotate 90 degrees counter-clockwise in the (u right, v up) plane: (u,v) -> (-v,u). */
    public static Offset rotate90(Offset offset) {
        return new Offset(-offset.v(), offset.u());
    }

    /** Rotate by {@code quarterTurns} * 90 degrees CCW in the (u,v) plane. */
    public static Offset rotate(Offset offset, int quarterTurns) {
        int turns = Math.floorMod(quarterTurns, 4);
        Offset result = offset;
        for (int i = 0; i < turns; i++) {
            result = rotate90(result);
        }
        return result;
    }

    /** Mirror across the v axis (left/right): (u,v) -> (-u,v). */
    public static Offset mirrorU(Offset offset) {
        return new Offset(-offset.u(), offset.v());
    }

    /** Rotate a horizontal facing index 90 degrees clockwise ({@code facing.getClockWise()}). */
    public static int rotateFacingClockwise(int facing) {
        return (facing + 1) & 3;
    }

    /** Immutable view of the raw band offsets, kept for external consumers. */
    public static Set<Offset> bandSet() {
        return Collections.unmodifiableSet(BAND_SET);
    }

    public static Set<Offset> ringSet() {
        return Collections.unmodifiableSet(RING_SET);
    }

    public static Set<Offset> socketSet() {
        return Collections.unmodifiableSet(SOCKET_SET);
    }

    public static Set<Offset> apertureSet() {
        return Collections.unmodifiableSet(APERTURE_SET);
    }
}
