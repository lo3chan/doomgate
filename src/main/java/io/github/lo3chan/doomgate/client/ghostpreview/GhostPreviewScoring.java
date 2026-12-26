package io.github.lo3chan.doomgate.client.ghostpreview;

import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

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
 * anchor match. <b>A strictly unique top interpretation is required:</b> if another distinct
 * interpretation (different center or facing) ties the winner on all three ranking keys, the
 * result is {@code null} (no preview) rather than an arbitrary iteration-order winner. This
 * suppresses confident wrong-centre ghosts on early collinear builds (1–4 blocks in a row without
 * a solid plinth under the master), where several centres score identically; a solid plinth adds
 * the support check and disambiguates the true centre.
 *
 * <p><b>Unloaded cells:</b> {@link KindLookup} may return {@link #UNKNOWN} when a cell's chunk is
 * not loaded on the client. Unknown cells are excluded from both match and mismatch counts and are
 * never added to the overlay cell lists; candidates are ranked on known cells only and remain
 * subject to the same tie-suppression rule. The server detector loads/generates chunks on demand
 * and therefore never sees {@code UNKNOWN}, so the client preview is advisory parity only.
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
    /** Cell whose chunk is not loaded on the client: excluded from scoring and never outlined. */
    public static final String UNKNOWN = "unknown";

    /**
     * Special {@code expectedFacing} value for the support-cell query in {@link KindLookup}:
     * asks whether the cell is solid ({@code SOLID} / {@code OPEN} / {@code UNKNOWN}), matching
     * {@code GateDetector}'s {@code support.isSolid()} instead of the ring-kind strings (a
     * gate/chevron block placed as support is solid on the server).
     */
    public static final int SUPPORT_QUERY = -1;

    /** Sentinel for "no hint shown yet" in the pure throttle decision. */
    public static final long NO_HINT_TICK = Long.MIN_VALUE;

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

    /**
     * Pure kind lookup by integer world coordinates, aware of the candidate ring's facing.
     * Returns {@link #UNKNOWN} for cells whose chunk is not loaded on the client. When
     * {@code expectedFacing == SUPPORT_QUERY}, answers the solid-support question instead of
     * classifying a ring/socket cell.
     */
    @FunctionalInterface
    public interface KindLookup {
        String kindAt(int x, int y, int z, int expectedFacing);
    }

    /**
     * Strictly unique winning candidate interpretation of {@code anchor}, or {@code null} when no
     * candidate meets the heuristic threshold OR the top score is tied between distinct
     * interpretations (see class javadoc).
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
        boolean ambiguous = false;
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
                if (best == null) {
                    best = candidate;
                    ambiguous = false;
                } else if (sameRanking(candidate, best)) {
                    if (!sameInterpretation(candidate, best)) {
                        ambiguous = true;
                    }
                } else if (isBetter(candidate, best)) {
                    best = candidate;
                    ambiguous = false;
                }
            }
        }
        return ambiguous ? null : best;
    }

    /**
     * Pure actionbar-hint throttle decision (client calls this with {@link #NO_HINT_TICK} as the
     * initial/reset {@code lastHintTick}). Fires once per candidate change, at most once per
     * {@code throttleTicks}, without subtraction overflow on the initial sentinel.
     */
    public static boolean shouldShowHint(@Nullable String candidateKey, @Nullable String lastHintCandidate,
                                         long now, long lastHintTick, int throttleTicks) {
        if (candidateKey == null || candidateKey.equals(lastHintCandidate)) {
            return false;
        }
        if (lastHintTick < 0) {
            return true; // NO_HINT_TICK sentinel: first hint since start/reset
        }
        return now >= lastHintTick && now - lastHintTick >= throttleTicks;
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
            if (UNKNOWN.equals(kind)) {
                continue; // unloaded chunk: exclude from match/mismatch counts and from overlay
            }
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
            if (UNKNOWN.equals(kind)) {
                continue;
            }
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
        boolean supportSolid = SOLID.equals(
                lookup.kindAt(centerX, masterY - 1, centerZ, SUPPORT_QUERY));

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

    private static boolean sameRanking(Candidate a, Candidate b) {
        return a.bandMatches() == b.bandMatches()
                && a.matchedChecks() == b.matchedChecks()
                && a.anchorMatches() == b.anchorMatches();
    }

    private static boolean sameInterpretation(Candidate a, Candidate b) {
        return a.centerX() == b.centerX() && a.centerY() == b.centerY()
                && a.centerZ() == b.centerZ() && a.facing() == b.facing();
    }

    /**
     * One inferred ring interpretation and its problem cells to outline.
     *
     * @param bandMatches    matching cells among the 60 band cells (51 ring + 9 sockets), on known cells
     * @param matchedChecks  total matches out of {@code 51 + 9 + 37 + 1 = 98} on known cells,
     *                       mirroring GateDetector when every cell's chunk is loaded
     * @param anchorMatches  anchor cell holds its expected block kind with the candidate FACING
     * @param missing        open band cells needing placement (unknown cells excluded)
     * @param misplaced      occupied band cells with the wrong kind or wrong FACING (unknown cells excluded)
     */
    public record Candidate(int centerX, int centerY, int centerZ, int facing,
                            int bandMatches, int matchedChecks, boolean anchorMatches,
                            List<Cell> missing, List<Cell> misplaced) {
        public boolean hasIssues() {
            return !missing.isEmpty() || !misplaced.isEmpty();
        }
    }
}
