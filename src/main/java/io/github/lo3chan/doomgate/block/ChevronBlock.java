package io.github.lo3chan.doomgate.block;

import com.mojang.serialization.MapCodec;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Rune Locksocket ({@code chevron_block}) — replaces 9 of the 60 ring-band cells
 * (SPEC §3, §5; index 0 at top {@code (0,4)} is the Point of Origin socket).
 *
 * <p>Horizontal 4-way {@code FACING} state (default NORTH); must match every ring block
 * (SPEC §5.1: all 60 cells share one {@code FACING}). Placement facing (FIX-10):
 * {@link #getStateForPlacement} sets {@code FACING} opposite the player's look direction, so
 * placing from the front side gives every cell the same uniform facing; mixed-facing cells
 * fail detection and are flagged by the ghost preview.
 * No block entity: only the master {@link GateBlock} cell carries the {@code GateBlockEntity}.
 * Wave 3 scope: detection triggers only.
 *
 * <p>Lighting: the locksocket emits light level 7 standalone, independent of formed state.
 * The emerald rune core glows as soon as the block is placed — no assembled-ring dependency,
 * so the locksocket reads correctly during inventory-build staging as well as in a completed ring.
 */
public class ChevronBlock extends HorizontalDirectionalBlock {

    public static final MapCodec<ChevronBlock> CODEC = simpleCodec(ChevronBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ChevronBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !oldState.is(state.getBlock())) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        GateDetector.checkAndUpdate(level, pos, state.getValue(FACING));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !state.is(newState.getBlock())) {
            // Synchronous: the section already contains newState, so the gap is visible now.
            GateDetector.checkAndUpdate(serverLevel, pos, state.getValue(FACING));
        }
    }
}
