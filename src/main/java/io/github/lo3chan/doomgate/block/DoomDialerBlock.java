package io.github.lo3chan.doomgate.block;

import com.mojang.serialization.MapCodec;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.init.ModDialer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Doom Dialer ({@code doomgate:dhd_block}, SPEC §5.4/§12, THEME.md §1).
 *
 * <p>Horizontal 4-way {@code FACING} (default NORTH). Placement schedules a server tick
 * that performs the Manhattan ≤4 auto-link and proximity auto-learn; the BE ticker keeps
 * retrying the auto-link for a short window so ring detection ordering does not matter.
 *
 * <p>Use: on the server, learns nearby gate addresses, binds the nearest unbound formed
 * gate within Manhattan ≤6 when unlinked (empty-hand/any-hand right click, §5.4), and opens
 * the {@link io.github.lo3chan.doomgate.menu.DoomDialerMenu} when linked. If no gate can
 * be bound, shows "No bound threshold." as an actionbar message. All player-facing text is
 * translated via lang keys.
 */
public class DoomDialerBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final MapCodec<DoomDialerBlock> CODEC = simpleCodec(DoomDialerBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public DoomDialerBlock(Properties properties) {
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
        return new DoomDialerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModDialer.DHD_BLOCK_ENTITY) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof DoomDialerBlockEntity dialer && lvl instanceof ServerLevel serverLevel) {
                dialer.tickServer(serverLevel);
            }
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !oldState.is(state.getBlock())) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof DoomDialerBlockEntity dialer) {
            dialer.onPlaceServer(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        // Breaking the dialer removes its BE, which unlinks it naturally (§5.4); no gate
        // state is modified by losing a dialer.
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return handleUse(level, pos, player);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        InteractionResult result = handleUse(level, pos, player);
        if (result.consumesAction()) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static InteractionResult handleUse(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof DoomDialerBlockEntity dialer)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        dialer.onUseServer(serverLevel);
        if (!dialer.isLinked() || !dialer.validateLinkForUse(serverLevel)) {
            player.displayClientMessage(
                    Component.translatable("gui.doomgate.dialer.unlinked"), true);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(dialer);
        }
        return InteractionResult.CONSUME;
    }
}
