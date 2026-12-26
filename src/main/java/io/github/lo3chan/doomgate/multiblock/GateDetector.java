package io.github.lo3chan.doomgate.multiblock;

import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server-side multiblock detector for the Doomgate Ring (SPEC §5.4; Wave 3 minimal version).
 *
 * <p>Given any ring/socket block position (or the position where one was just removed) plus a
 * facing hint, the detector assumes the trigger cell is each of the 60 band offsets in turn,
 * derives the candidate center block {@code C_block}, and validates the whole structure:
 * <ul>
 *   <li>all 51 {@link GateGeometry#RING_OFFSETS} cells are {@code doomgate:gate_block};</li>
 *   <li>all 9 {@link GateGeometry#RUNE_SOCKET_OFFSETS} cells are {@code doomgate:chevron_block};</li>
 *   <li>every ring/socket cell's {@code FACING} equals the candidate ring facing;</li>
 *   <li>all 37 {@link GateGeometry#APERTURE_OFFSETS} cells are open ({@link #isOpenAperture(BlockState)});</li>
 *   <li>the block below the master cell {@code (0,-5)} is solid support.</li>
 * </ul>
 *
 * <p>Validation scans all cells per candidate to score matches and keep the first failure for
 * diagnostics; the first fully valid candidate wins (candidate cost is at most 60 * ~98 block
 * state reads, trivial for a block-change trigger, and will be cached in Wave 4).
 *
 * <p>Aperture check choice: {@code !state.isSolid()} ({@code BlockState.isSolid()} is the
 * legacy "full collision / blocks motion" flag). Air, fluids, plants and other non-solid
 * blocks pass; any solid block (stone, planks, glass, the ring blocks themselves) fails.
 * This is the SPEC's "air or replaceable (no solid blocks)" rule implemented as "no solid
 * blocks"; Wave 4 can tighten to {@code isAir() || canBeReplaced()} if the design demands it.
 */
public final class GateDetector {

    /** 51 ring + 9 sockets + 37 aperture cells + 1 solid-support check. */
    public static final int TOTAL_CHECKS = 51 + 9 + 37 + 1;

    private GateDetector() {
    }

    /**
     * Outcome of a detection attempt.
     *
     * @param valid          true iff the complete ring validated
     * @param center         candidate/actual center block {@code C_block}
     * @param facing         ring facing (outward front side)
     * @param master         master cell {@code center.below(5)} when valid, else null? (always computed for diagnostics)
     * @param failureReason  first failure description when invalid, else null
     * @param failurePos     world position of the first failing check when invalid, else null
     * @param matchedCells   number of passed checks out of {@link #TOTAL_CHECKS} (useful to pick the best candidate)
     */
    public record Result(
            boolean valid,
            BlockPos center,
            Direction facing,
            BlockPos master,
            @Nullable String failureReason,
            @Nullable BlockPos failurePos,
            int matchedCells) {

        public int totalChecks() {
            return TOTAL_CHECKS;
        }
    }

    /**
     * Server-side entry point: runs detection for a trigger position (placement, neighbor change,
     * or removal) and updates the {@link GateBlockEntity} at the matching master cell.
     *
     * @param triggerPos  position of the ring/socket block involved
     * @param facingHint  facing of that block (old state's facing for removals); if null the
     *                    current blockstate or all four horizontal facings are tried
     */
    public static Result checkAndUpdate(ServerLevel level, BlockPos triggerPos, @Nullable Direction facingHint) {
        List<Direction> facings = candidateFacings(level, triggerPos, facingHint);
        Result best = null;
        for (Direction facing : facings) {
            int facingIndex = facingIndex(facing);
            for (Offset bandOffset : GateGeometry.BAND_OFFSETS) {
                int[] delta = GateGeometry.worldDelta(bandOffset, facingIndex);
                BlockPos center = triggerPos.offset(-delta[0], -delta[1], -delta[2]);
                Result result = validate(level, center, facing);
                if (result.valid()) {
                    register(level, result);
                    return result;
                }
                if (best == null || result.matchedCells() > best.matchedCells()) {
                    best = result;
                }
            }
        }
        markUnformedNear(level, triggerPos);
        if (best == null) {
            Direction fallbackFacing = facingHint != null && facingHint.getAxis().isHorizontal() ? facingHint : Direction.NORTH;
            return new Result(false, triggerPos, fallbackFacing, masterPos(triggerPos),
                    "No candidate ring position for trigger", triggerPos, 0);
        }
        return best;
    }

    /**
     * Validates a complete ring at a proposed center and facing without touching any block entity.
     */
    public static Result validate(ServerLevel level, BlockPos centerBlock, Direction facing) {
        BlockPos center = centerBlock.immutable();
        BlockPos master = masterPos(center);
        int facingIndex = facingIndex(facing);
        int matched = 0;
        String firstFailure = null;
        BlockPos firstFailurePos = null;

        for (Offset offset : GateGeometry.RING_OFFSETS) {
            BlockPos pos = localPos(center, facingIndex, offset);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() == ModBlocks.GATE_BLOCK) {
                if (facingOf(state) == facing) {
                    matched++;
                } else if (firstFailure == null) {
                    firstFailure = "Mismatched FACING at " + describe(offset, pos) + ": expected " + facing.getName()
                            + ", found " + nameOf(facingOf(state));
                    firstFailurePos = pos;
                }
            } else if (firstFailure == null) {
                firstFailure = "Missing Doomgate Ring Block at " + describe(offset, pos) + " (found "
                        + state.getBlock().getName().getString() + ")";
                firstFailurePos = pos;
            }
        }

        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            BlockPos pos = localPos(center, facingIndex, offset);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() == ModBlocks.CHEVRON_BLOCK) {
                if (facingOf(state) == facing) {
                    matched++;
                } else if (firstFailure == null) {
                    firstFailure = "Mismatched FACING at Rune Locksocket " + describe(offset, pos) + ": expected "
                            + facing.getName() + ", found " + nameOf(facingOf(state));
                    firstFailurePos = pos;
                }
            } else if (firstFailure == null) {
                firstFailure = "Missing Rune Locksocket at " + describe(offset, pos) + " (found "
                        + state.getBlock().getName().getString() + ")";
                firstFailurePos = pos;
            }
        }

        for (Offset offset : GateGeometry.APERTURE_OFFSETS) {
            BlockPos pos = localPos(center, facingIndex, offset);
            BlockState state = level.getBlockState(pos);
            if (isOpenAperture(state)) {
                matched++;
            } else if (firstFailure == null) {
                firstFailure = "Aperture obstructed at " + describe(offset, pos) + " by "
                        + state.getBlock().getName().getString();
                firstFailurePos = pos;
            }
        }

        BlockState support = level.getBlockState(master.below());
        if (support.isSolid()) {
            matched++;
        } else if (firstFailure == null) {
            firstFailure = "No solid support below master at " + formatPos(master) + " (found "
                    + support.getBlock().getName().getString() + ")";
            firstFailurePos = master.below();
        }

        boolean valid = matched == TOTAL_CHECKS;
        return new Result(valid, center, facing, master, valid ? null : firstFailure,
                valid ? null : firstFailurePos, matched);
    }

    /**
     * Aperture rule: a cell is open iff it is not solid ({@code !state.isSolid()}).
     * See class javadoc for the rationale.
     */
    @SuppressWarnings("deprecation") // BlockState.isSolid() is the 1.21.1 legacy "full collision" flag
    public static boolean isOpenAperture(BlockState state) {
        return !state.isSolid();
    }

    /** Master cell of the gate whose center block is {@code centerBlock}: {@code (0,-5)} local. */
    public static BlockPos masterPos(BlockPos centerBlock) {
        return centerBlock.below(GateGeometry.CENTER_FROM_MASTER.v());
    }

    /** World position of a local offset relative to the center block for the given facing. */
    public static BlockPos localPos(BlockPos centerBlock, Direction facing, Offset offset) {
        return localPos(centerBlock, facingIndex(facing), offset);
    }

    private static BlockPos localPos(BlockPos centerBlock, int facingIndex, Offset offset) {
        int[] delta = GateGeometry.worldDelta(offset, facingIndex);
        return centerBlock.offset(delta[0], delta[1], delta[2]);
    }

    /**
     * Maps a Minecraft horizontal {@link Direction} to {@link GateGeometry}'s facing index
     * (0=NORTH, 1=EAST, 2=SOUTH, 3=WEST). Vertical directions are not valid gate facings and
     * fall back to NORTH.
     */
    public static int facingIndex(Direction facing) {
        return switch (facing) {
            case NORTH -> GateGeometry.FACE_NORTH;
            case EAST -> GateGeometry.FACE_EAST;
            case SOUTH -> GateGeometry.FACE_SOUTH;
            case WEST -> GateGeometry.FACE_WEST;
            default -> GateGeometry.FACE_NORTH;
        };
    }

    @Nullable
    private static Direction facingOf(BlockState state) {
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return state.getValue(HorizontalDirectionalBlock.FACING);
        }
        return null;
    }

    private static String nameOf(@Nullable Direction facing) {
        return facing == null ? "none" : facing.getName();
    }

    private static String describe(Offset offset, BlockPos pos) {
        String sign = offset.v() >= 0 ? "+" : "";
        return "local (" + (offset.u() >= 0 ? "+" : "") + offset.u() + "," + sign + offset.v() + ") world " + formatPos(pos);
    }

    private static String formatPos(BlockPos pos) {
        return "(" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ")";
    }

    private static List<Direction> candidateFacings(ServerLevel level, BlockPos triggerPos, @Nullable Direction facingHint) {
        if (facingHint != null && facingHint.getAxis().isHorizontal()) {
            return List.of(facingHint);
        }
        BlockState state = level.getBlockState(triggerPos);
        Direction stateFacing = facingOf(state);
        if (stateFacing != null) {
            return List.of(stateFacing);
        }
        List<Direction> all = new ArrayList<>(4);
        all.add(Direction.NORTH);
        all.add(Direction.EAST);
        all.add(Direction.SOUTH);
        all.add(Direction.WEST);
        return all;
    }

    private static void register(ServerLevel level, Result result) {
        BlockPos master = result.master();
        GateBlockEntity gate = getOrCreateGateBlockEntity(level, master);
        if (gate != null) {
            // Wave 4c: formation registers the deterministic address in ConnectionManager,
            // moves INVALID -> IDLE, and syncs the master BE to clients on change.
            gate.onFormed(level, result.center(), result.facing());
        }
    }

    @Nullable
    private static GateBlockEntity getOrCreateGateBlockEntity(ServerLevel level, BlockPos master) {
        BlockEntity existing = level.getBlockEntity(master);
        if (existing instanceof GateBlockEntity gate) {
            return gate;
        }
        BlockState state = level.getBlockState(master);
        if (state.getBlock() instanceof GateBlock gateBlock) {
            BlockEntity created = gateBlock.newBlockEntity(master, state);
            if (created instanceof GateBlockEntity gate) {
                level.setBlockEntity(gate);
                return gate;
            }
        }
        return null;
    }

    /**
     * Failure path: mark unformed any {@link GateBlockEntity} that could be the master for a
     * ring touching {@code triggerPos} (all 4 facings x 60 band offsets, deduplicated).
     */
    private static void markUnformedNear(ServerLevel level, BlockPos triggerPos) {
        Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        Set<BlockPos> visited = new HashSet<>();
        for (Direction facing : facings) {
            int facingIndex = facingIndex(facing);
            for (Offset bandOffset : GateGeometry.BAND_OFFSETS) {
                int[] delta = GateGeometry.worldDelta(bandOffset, facingIndex);
                BlockPos center = triggerPos.offset(-delta[0], -delta[1], -delta[2]);
                BlockPos master = masterPos(center);
                if (!visited.add(master)) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(master);
                if (be instanceof GateBlockEntity gate) {
                    // Wave 4c: invalidation unregisters the gate, closes any active
                    // connection on the peer BE, and resets this BE to INVALID.
                    // Dormant/unformed candidate BEs no-op inside onInvalidated.
                    gate.onInvalidated(level);
                }
            }
        }
    }
}
