package io.github.lo3chan.doomgate.client.ghostpreview;

import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure, stateless candidate inference + cell scoring for the client ghost preview (SPEC §5.4).
 *
 * <p>Mirrors {@code GateDetector}'s candidate generation on the client without touching
 * {@link net.minecraft.world.level.Level}: given a targeted anchor block and one or more candidate
 * facings, every one of the 60 {@link GateGeometry#BAND_OFFSETS} is tried as the anchor's position
 * in the ring plane, deriving {@code center = anchor - worldDelta(offset, facing)} exactly as the
 * server detector does. Each candidate is then scored against the SPEC §5.3/§5.4 layout:
 * 51 ring cells (expect {@code gate_block}), 9 locksocket cells (expect {@code chevron_block}),
 * 37 aperture cells (expect open / non-solid), and solid support under the master cell {@code (0,-5)}.
 *
 * <p><b>Heuristic (client-only, never authoritative):</b> a candidate qualifies when the anchor
 * itself matches the cell kind expected at its inferred offset (including matching FACING), OR
 * at least {@link #MIN_BAND_MATCHES} of the 60 band cells match. Among qualifying candidates,
 * higher band matches win first (ring evidence must dominate the 37 mostly-air aperture cells),
 * then higher total matched checks (mirroring {@code GateDetector.Result.matchedCells}), then
 * anchor match, with candidate order as a deterministic tie-breaker.
 *
 * <p>No Minecraft classes are referenced here; all lookups go through {@link KindLookup}, so this
 * can be unit tested headlessly with a plain integer-coordinate snapshot.
 */
public final class GhostPreviewScoring {

    /** Cell kind strings produced by {@link KindLookup}; mirror the server's block-state checks. */
    public static final String GATE = "gate";
    public static final String GATE_WRONG_FACING = "gate_wrong_facing";
    public static final String CHEVRON = "chevron";
    public static final String CHEVRON_WRONG_FACING = "chevron_wrong_facing";
    public static final String OPEN = "open";
    public static final String SOLID = "solid";

    /** Minimum number of matching band cells when the anchor itself does not match its expected kind. */
    public static final int MIN_BAND_MATCHES = 3;

    private GhostPreviewScoring() {
    }

    /** Cell categories that the client overlay highlights. */
    public enum CellKind {
        RING_MISSING,
        SOCKET_MISSING,
        RING_MISPLACED,
        SOCKET_MISPLACED
    }

    /** A single world cell to outline, with the reason it is highlighted. */
    public record Cell(int x, int y, int z, CellKind kind) {
    }

    /** Pure kind lookup by integer world coordinates, aware of the candidate ring's facing. */
    @FunctionalInterface
    public interface KindLookup {
        String kindAt(int x, int y, int z, int expectedFacing);
    }

    /**
     * Winning candidate interpretation of {@code anchor}, or {@code null} when no candidate meets
     * the heuristic threshold.
     *
     * @param anchorX/Y/Z       targeted anchor block position
     * @param candidateFacings  gate facing indices (0=NORTH..3=WEST), in priority order
     * @param lookup            stateless cell-kind lookup
     */
    public static Candidate bestCandidate(int anchorX, int anchorY, int anchorZ,
                                          int[] candidateFacings, KindLookup lookup) {
        Objects.requireNonNull(candidateFacings, "candidateFacings");
        Objects.requireNonNull(lookup, "lookup");
        Candidate best = null;
        int seenFacings = 0;
        for (int facing : candidateFacings) {
            int bit = 1 << (facing & 3);
            if ((seenFacings & bit) != 0) {
                continue;
            }
            seenFacings |= bit;
            for (Offset offset : GateGeometry.BAND_OFFSETS) {
                int[] delta = GateGeometry.worldDelta(offset, facing);
                Candidate candidate = evaluate(
                        anchorX - delta[0], anchorY - delta[1], anchorZ - delta[2],
                        facing, offset, lookup);
                if (!qualifies(candidate)) {
                    continue;
                }
                if (best == null || isBetter(candidate, best)) {
                    best = candidate;
                }
            }
        }
        return best;
    }

    /**
     * Scores one proposed center + facing and collects its missing/misplaced band cells.
     * Correctly placed cells are deliberately excluded (the overlay only draws problems).
     */
    public static Candidate evaluate(int centerX, int centerY, int centerZ, int facing,
                                     Offset anchorOffset, KindLookup lookup) {
        List<Cell> missing = new ArrayList<>();
        List<Cell> misplaced = new ArrayList<>();
        int ringMatches = 0;
        int socketMatches = 0;

        for (Offset offset : GateGeometry.RING_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facing);
            int x = centerX + delta[0], y = centerY + delta[1], z = centerZ + delta[2];
            String kind = lookup.kindAt(x, y, z, facing);
            if (GATE.equals(kind)) {
                ringMatches++;
            } else if (OPEN.equals(kind)) {
                missing.add(new Cell(x, y, z, CellKind.RING_MISSING));
            } else {
                misplaced.add(new Cell(x, y, z, CellKind.RING_MISPLACED));
            }
        }

        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facing);
            int x = centerX + delta[0], y = centerY + delta[1], z = centerZ + delta[2];
            String kind = lookup.kindAt(x, y, z, facing);
            if (CHEVRON.equals(kind)) {
                socketMatches++;
            } else if (OPEN.equals(kind)) {
                missing.add(new Cell(x, y, z, CellKind.SOCKET_MISSING));
            } else {
                misplaced.add(new Cell(x, y, z, CellKind.SOCKET_MISPLACED));
            }
        }

        int apertureMatches = 0;
        for (Offset offset : GateGeometry.APERTURE_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facing);
            if (OPEN.equals(lookup.kindAt(centerX + delta[0], centerY + delta[1],
                    centerZ + delta[2], facing))) {
                apertureMatches++;
            }
        }

        int masterY = centerY - GateGeometry.CENTER_FROM_MASTER.v();
        boolean supportSolid = SOLID.equals(lookup.kindAt(centerX, masterY - 1, centerZ, facing));

        int bandMatches = ringMatches + socketMatches;
        int[] anchorDelta = GateGeometry.worldDelta(anchorOffset, facing);
        String anchorKind = lookup.kindAt(centerX + anchorDelta[0],
                centerY + anchorDelta[1], centerZ + anchorDelta[2], facing);
        boolean anchorMatches = GateGeometry.isSocket(anchorOffset)
                ? CHEVRON.equals(anchorKind)
                : GATE.equals(anchorKind);

        return new Candidate(centerX, centerY, centerZ, facing, bandMatches,
                bandMatches + apertureMatches + (supportSolid ? 1 : 0),
                anchorMatches, List.copyOf(missing), List.copyOf(misplaced));
    }

    private static boolean qualifies(Candidate candidate) {
        return candidate.anchorMatches() || candidate.bandMatches() >= MIN_BAND_MATCHES;
    }

    private static boolean isBetter(Candidate a, Candidate b) {
        if (a.bandMatches() != b.bandMatches()) {
            return a.bandMatches() > b.bandMatches();
        }
        if (a.matchedChecks() != b.matchedChecks()) {
            return a.matchedChecks() > b.matchedChecks();
        }
        return a.anchorMatches() && !b.anchorMatches();
    }

    /**
     * @param bandMatches    matching cells among the 60 band cells (51 ring + 9 sockets)
     * @param matchedChecks  total matches out of {@code 51 + 9 + 37 + 1 = 98}, mirroring GateDetector
     * @param anchorMatches  anchor cell holds its expected block kind with the candidate FACING
     * @param missing        open band cells needing placement
     * @param misplaced      occupied band cells with the wrong kind or wrong FACING
     */
    public record Candidate(int centerX, int centerY, int centerZ, int facing,
                            int bandMatches, int matchedChecks, boolean anchorMatches,
                            List<Cell> missing, List<Cell> misplaced) {
        public boolean hasIssues() {
            return !missing.isEmpty() || !misplaced.isEmpty();
        }
    }
}
