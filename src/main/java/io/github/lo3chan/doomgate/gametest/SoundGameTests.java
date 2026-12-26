package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.dialing.DialingSequence;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.init.ModDialer;
import io.github.lo3chan.doomgate.sound.GateSoundTicker;
import io.github.lo3chan.doomgate.sound.ModSounds;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for Wave 10b sound feedback. Sound itself is client-perceptual, so
 * this asserts only what a server can prove: all five {@link ModSounds} registry entries
 * resolve to non-null {@link net.minecraft.sounds.SoundEvent}s whose underlying locations
 * are the intended vanilla sound paths, and {@link GateSoundTicker#pollServer} walks
 * kawoosh/chime/close/rune-lock transitions (plus a steady OPEN gate) without throwing.
 *
 * <p>Bands: reuses the top pair 359/371 late (idle 420), after Fallback (~t160),
 * IP-bridge (~t265) and StartupReset (~t393) have completed and cleaned up; see
 * {@link StartupResetGameTests} for the build-height limit (~371 relative).
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class SoundGameTests {

    private SoundGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void soundEventsRegisteredAndTickerSurvivesTransitions(GameTestHelper helper) {
        // 1. Registry entries non-null and backed by verified vanilla sound paths.
        helper.assertTrue(ModSounds.SOUNDS.getEntries().size() == 5,
                "expected 5 registered doomgate sound events, got " + ModSounds.SOUNDS.getEntries().size());
        assertSound(helper, "kawoosh", ModSounds.KAWOOSH.get());
        assertSound(helper, "gate_chime", ModSounds.GATE_CHIME.get());
        assertSound(helper, "gate_close", ModSounds.GATE_CLOSE.get());
        assertSound(helper, "rune_lock", ModSounds.RUNE_LOCK.get());
        assertSound(helper, "dial_error", ModSounds.DIAL_ERROR.get());
        helper.assertTrue("block.end_portal.spawn".equals(ModSounds.KAWOOSH.get().getLocation().getPath()),
                "kawoosh should wrap vanilla block.end_portal.spawn");
        helper.assertTrue("block.beacon.activate".equals(ModSounds.GATE_CHIME.get().getLocation().getPath()),
                "gate_chime should wrap vanilla block.beacon.activate");
        helper.assertTrue("block.beacon.deactivate".equals(ModSounds.GATE_CLOSE.get().getLocation().getPath()),
                "gate_close should wrap vanilla block.beacon.deactivate");
        helper.assertTrue("block.amethyst_block.chime".equals(ModSounds.RUNE_LOCK.get().getLocation().getPath()),
                "rune_lock should wrap vanilla block.amethyst_block.chime");
        helper.assertTrue("block.fire.extinguish".equals(ModSounds.DIAL_ERROR.get().getLocation().getPath()),
                "dial_error should wrap vanilla block.fire.extinguish");

        BlockPos centerA = new BlockPos(0, 359, 0);
        BlockPos centerB = new BlockPos(0, 371, 0);
        BlockPos dialerPos = new BlockPos(0, 364, 3);

        helper.startSequence()
                .thenIdle(420) // late placement: see class javadoc
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                    helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.isFormed() && beB.isFormed(),
                            "both rings should be formed before sound transition test");
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    helper.assertTrue(dialer.isLinked(), "dialer within 4 of top band cell should link");
                    GateSoundTicker.pollServer(helper.getLevel().getServer()); // baseline IDLE

                    // Rune entry: count 0 -> 1 triggers rune_lock path.
                    DialingSequence sequence = new DialingSequence(dialer);
                    String unknown = GateAddressing.canonical(GateAddressing.addressFor(
                            helper.getLevel().dimension(), new BlockPos(8888, 64, -8888)));
                    int rune = RuneAddress.parse(unknown).runes()[0];
                    helper.assertTrue(sequence.onRunePressed(rune) != null, "rune press should return a status");
                    GateSoundTicker.pollServer(helper.getLevel().getServer());

                    // DIALING -> GATEWARM (kawoosh) -> OPEN (chime).
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.tryBeginDial(addressB), "dial A -> B should begin");
                })
                .thenIdle(1)
                .thenExecute(() -> GateSoundTicker.pollServer(helper.getLevel().getServer()))
                .thenIdle(GateState.KAWOOSH_TICKS + 2)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    helper.assertTrue(beA.getState() == GateState.OPEN,
                            "gate A should be OPEN after kawoosh, got " + beA.getState());
                    GateSoundTicker.pollServer(helper.getLevel().getServer()); // steady OPEN: must not throw
                    helper.assertTrue(beA.closeGate("sound test close"), "close should begin collapse");
                })
                .thenIdle(1)
                .thenExecute(() -> GateSoundTicker.pollServer(helper.getLevel().getServer())) // OPEN -> CLOSING
                .thenIdle(GateState.COLLAPSE_TICKS + 2)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    helper.assertTrue(beA.getState() == GateState.IDLE,
                            "gate A should collapse to IDLE, got " + beA.getState());
                    GateSoundTicker.pollServer(helper.getLevel().getServer()); // CLOSING -> IDLE silent
                    ConnectionManager manager = manager(helper);
                    manager.unregisterGate(expectedAddress(helper, centerA));
                    manager.unregisterGate(expectedAddress(helper, centerB));
                })
                .thenSucceed();
    }

    private static void assertSound(GameTestHelper helper, String path, net.minecraft.sounds.SoundEvent event) {
        helper.assertTrue(event != null, "sound event " + path + " must be non-null after registration");
        ResourceLocation location = event.getLocation();
        helper.assertTrue(location != null && "minecraft".equals(location.getNamespace()),
                "sound " + path + " must point at a vanilla minecraft sound, got " + location);
    }

    private static void placeRing(GameTestHelper helper, BlockPos center, Direction facing) {
        helper.setBlock(center.offset(0, -6, 0), Blocks.STONE);
        BlockState gateState = ModBlocks.GATE_BLOCK.defaultBlockState().setValue(GateBlock.FACING, facing);
        BlockState chevronState = ModBlocks.CHEVRON_BLOCK.defaultBlockState().setValue(ChevronBlock.FACING, facing);
        for (Offset offset : GateGeometry.RING_OFFSETS) {
            helper.setBlock(new BlockPos(center.getX() + offset.u(), center.getY() + offset.v(), center.getZ()), gateState);
        }
        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            helper.setBlock(new BlockPos(center.getX() + offset.u(), center.getY() + offset.v(), center.getZ()), chevronState);
        }
    }

    private static GateBlockEntity masterBE(GameTestHelper helper, BlockPos centerRelative) {
        return helper.getBlockEntity(centerRelative.below(5));
    }

    private static String expectedAddress(GameTestHelper helper, BlockPos centerRelative) {
        return GateAddressing.canonical(GateAddressing.addressFor(
                helper.getLevel().dimension(), helper.absolutePos(centerRelative)));
    }

    private static ConnectionManager manager(GameTestHelper helper) {
        return new ConnectionManager(helper.getLevel().getServer());
    }
}
