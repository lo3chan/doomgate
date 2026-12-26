package io.github.lo3chan.doomgate.blockentity;

import io.github.lo3chan.doomgate.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Minimal GateBlockEntity for Wave 3 (SPEC §15 wave-3 row: fields only; full state machine is Wave 4+).
 *
 * <p>Attached logically to the master cell {@code (0,-5)} of the ring; the block at the master cell
 * is a {@code gate_block}, and the detector writes {@code formed}/{@code facing}/{@code center}
 * there when the multiblock validates (or clears {@code formed} on failure).
 */
public class GateBlockEntity extends BlockEntity {

    private boolean formed;
    private Direction facing = Direction.NORTH;
    private BlockPos center;
    private long formedTick;

    public GateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GATE_BLOCK_ENTITY, pos, state);
        this.center = pos;
    }

    public boolean isFormed() {
        return formed;
    }

    public Direction getFacing() {
        return facing;
    }

    public BlockPos getCenter() {
        return center;
    }

    public long getFormedTick() {
        return formedTick;
    }

    /** Marks this master BE as belonging to a valid, complete ring centered at {@code center}. */
    public void markFormed(BlockPos center, Direction facing, long gameTime) {
        boolean changed = !this.formed || !this.center.equals(center) || this.facing != facing;
        this.formed = true;
        this.center = center.immutable();
        this.facing = facing;
        this.formedTick = gameTime;
        if (changed) {
            setChanged();
        }
    }

    /** Clears the formed flag (ring invalid / broken). */
    public void markUnformed() {
        if (this.formed) {
            this.formed = false;
            this.formedTick = 0L;
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Formed", formed);
        tag.putString("Facing", facing.getName());
        tag.putLong("Center", center.asLong());
        tag.putLong("FormedTick", formedTick);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.formed = tag.getBoolean("Formed");
        Direction loadedFacing = Direction.byName(tag.getString("Facing"));
        this.facing = loadedFacing != null && loadedFacing.getAxis().isHorizontal() ? loadedFacing : Direction.NORTH;
        this.center = tag.contains("Center", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Center")) : this.worldPosition;
        this.formedTick = tag.getLong("FormedTick");
    }
}
