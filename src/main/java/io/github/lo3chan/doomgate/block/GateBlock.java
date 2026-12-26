package io.github.lo3chan.doomgate.block;

import com.mojang.serialization.MapCodec;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Doomgate Ring Block — the 51 gateshell cells of the 60-cell annulus (SPEC §3, §5).
 *
 * <p>Horizontal 4-way {@code FACING} state (default NORTH, matching the ring's outward-facing
 * front). All 60 ring/socket blocks must share the same {@code FACING}.
 *
 * <p>Wave 3 scope: detection triggers only (schedule a {@link GateDetector} check on the server
 * for the next tick). No horizon rendering, dialing, or state machine logic.
 *
 * <p>Block entity note: {@link #newBlockEntity} returns a {@link GateBlockEntity} for every
 * placed gate block cell because the sealed {@code BlockEntityType} is bound to this block.
 * Only the one at the master cell {@code (0,-5)} is authoritative; the detector writes to that
 * one and leaves stray per-cell instances dormant.
 */
public class GateBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final MapCodec<GateBlock> CODEC = simpleCodec(GateBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public GateBlock(Properties properties) {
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

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GateBlockEntity(pos, state);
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
            // The chunk section already holds newState here, so validation sees the gap at once.
            // Synchronous so a broken ring is marked unformed without waiting a tick.
            GateDetector.checkAndUpdate(serverLevel, pos, state.getValue(FACING));
        }
    }
}
