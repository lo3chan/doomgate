package io.github.lo3chan.doomgate.menu;

import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.init.ModDialer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative Doom Dialer menu (SPEC §12).
 *
 * <p>Button-driven GUI: zero container slots for the dialer itself; the standard 36 player
 * inventory slots are declared (never rendered by {@link io.github.lo3chan.doomgate.client.screen.DoomDialerScreen})
 * so the menu follows normal container conventions. All actions arrive as custom payloads
 * ({@link io.github.lo3chan.doomgate.network.DialerPackets}) and are validated on the
 * server thread. Closing the screen (Esc) does NOT close an open threshold; only the
 * explicit Close action/button does.
 *
 * <p>The menu carries only the dialer block position, sent as client-side extra data
 * written by {@link DoomDialerBlockEntity#writeClientSideData}.
 */
public class DoomDialerMenu extends AbstractContainerMenu {

    private final BlockPos dialerPos;

    /** Client factory constructor (reads the position written by the server). */
    public DoomDialerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos());
    }

    /** Server constructor (and direct test constructor). */
    public DoomDialerMenu(int containerId, Inventory playerInventory, BlockPos dialerPos) {
        super(ModDialer.DHD_MENU, containerId);
        this.dialerPos = dialerPos.immutable();

        // Player inventory (27) + hotbar (9); no dialer storage slots.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, col * 18, 0));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, col * 18, 0));
        }
    }

    public BlockPos getDialerPos() {
        return dialerPos;
    }

    /** Resolves the dialer BE from the viewing player's level (client or server). */
    @Nullable
    public DoomDialerBlockEntity getDialer(Player player) {
        if (player == null || player.level() == null) {
            return null;
        }
        return player.level().getBlockEntity(dialerPos) instanceof DoomDialerBlockEntity be ? be : null;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player == null || player.level() == null) {
            return false;
        }
        if (!(player.level().getBlockEntity(dialerPos) instanceof DoomDialerBlockEntity)) {
            return false;
        }
        double dx = player.getX() - (dialerPos.getX() + 0.5);
        double dy = player.getY() - (dialerPos.getY() + 0.5);
        double dz = player.getZ() - (dialerPos.getZ() + 0.5);
        return dx * dx + dy * dy + dz * dz <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // No dialer storage slots; shift-click is a no-op.
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Deliberately does not call DialingSequence.onClose(): closing the GUI leaves the
        // threshold/connection alone (§12: Close button/redstone/timeout close it).
    }
}
