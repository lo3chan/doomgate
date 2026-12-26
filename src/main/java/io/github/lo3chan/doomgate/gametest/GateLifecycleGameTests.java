package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for the Wave-4c GateBlockEntity lifecycle wiring (SPEC §6.4/§7/§8):
 * registration on formation, unregistration on ring break, dial -&gt; kawoosh -&gt; OPEN on both
 * ends, close-from-destination, and unknown/self dial rejection.
 *
 * <p>Uses the shared {@code doomgate:empty} template and builds rings block-by-block like
 * {@link RingGameTests} (north-facing only). Every ring gets a unique relative Y band
 * (centers 42/59/76 singles, 93+110 and 127+144 pairs): GameTest instances sit only 8 blocks
 * apart in X while a ring spans 11, so same-band rings in neighbouring instances overwrite
 * each other (the reason RingGameTests separates its bands at y=8 vs y=25). State progression
 * relies on the real server BE ticker registered by {@code GateBlock.getTicker} (GameTest
 * chunks tick block entities), advanced via {@code thenIdle} ticks — no manual clock synthesis
 * needed. Addresses always come from {@link GateAddressing}, never hardcoded. The pair tests idle
 * 40 ticks before dialing: all tests in a batch interleave on one server with one shared
 * SavedData, and the Wave-4b persistence test's synchronous cleanup asserts the global connection
 * map is empty — dialing late keeps this test's real connection record out of its cleanup window.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class GateLifecycleGameTests {

    private GateLifecycleGameTests() {
    }

    /** (a) A formed ring registers its codec address in ConnectionManager and its BE goes IDLE. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void formedRingRegistersAddress(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 42, 0);
        placeRing(helper, center, Direction.NORTH);

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GateBlockEntity be = masterBE(helper, center);
                    String expected = expectedAddress(helper, center);
                    helper.assertTrue(be.isFormed(), "master BE should be formed");
                    helper.assertTrue(be.getState() == GateState.IDLE,
                            "formed master BE should be IDLE after registration, got " + be.getState());
                    helper.assertTrue(expected.equals(be.getOwnAddress()),
                            "BE ownAddress should be codec address " + expected + ", got " + be.getOwnAddress());

                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.lookup(expected).isPresent(),
                            "manager.lookup(ownAddress) should find the registered gate");
                    manager.lookup(expected).ifPresent(record -> {
                        helper.assertTrue(record.centerBlock().equals(helper.absolutePos(center)),
                                "record center should be absolute center, got " + record.centerBlock());
                        helper.assertTrue(record.facing() == Direction.NORTH,
                                "record facing should be NORTH, got " + record.facing());
                        helper.assertTrue(record.dimension().equals(helper.getLevel().dimension()),
                                "record dimension should be the test level dimension");
                        helper.assertTrue(record.canonicalAddress().equals(expected),
                                "record canonical address mismatch");
                    });
                    manager.unregisterGate(expected); // cleanup shared SavedData
                })
                .thenSucceed();
    }

    /** (b) Breaking one (non-master) ring block unregisters the gate and unforms the master BE. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void breakingRingBlockUnregisters(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 59, 0);
        placeRing(helper, center, Direction.NORTH);
        String expected = expectedAddress(helper, center);

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(masterBE(helper, center).isFormed(), "ring should form first");
                    helper.assertTrue(manager(helper).lookup(expected).isPresent(),
                            "gate should be registered before the break");
                    helper.setBlock(5, 59, 0, Blocks.AIR); // the (+5,0) ring cell, not the master
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    GateBlockEntity be = masterBE(helper, center);
                    helper.assertTrue(!be.isFormed(), "master BE must be unformed after a ring block breaks");
                    helper.assertTrue(be.getState() == GateState.INVALID,
                            "master BE must be INVALID after invalidation, got " + be.getState());
                    helper.assertTrue(be.getOwnAddress() == null,
                            "ownAddress must be cleared after invalidation, got " + be.getOwnAddress());
                    helper.assertTrue(manager(helper).lookup(expected).isEmpty(),
                            "address must be unregistered after the break");
                })
                .thenSucceed();
    }

    /** (c) beginDial to a registered peer: both ends DIALING, then OPEN after the kawoosh ticks. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void beginDialOpensBothEnds(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 93, 0);
        BlockPos centerB = new BlockPos(0, 110, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);

        helper.startSequence()
                .thenIdle(40) // see class javadoc: stay out of the persistence test's cleanup window
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.isFormed() && beB.isFormed(), "both rings should form");
                    helper.assertTrue(beA.tryBeginDial(addressB), "tryBeginDial to registered peer should succeed");
                    helper.assertTrue(beA.getState() == GateState.DIALING,
                            "initiator should be DIALING right after beginDial, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.DIALING,
                            "peer should be DIALING right after beginDial, got " + beB.getState());
                    helper.assertTrue(addressB.equals(beA.getDialedAddress()),
                            "initiator dialedAddress should be the peer address");
                    helper.assertTrue(expectedAddress(helper, centerA).equals(beB.getDialedAddress()),
                            "peer dialedAddress should mirror the initiator address");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.OPEN,
                            "initiator should be OPEN after kawoosh ticks, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.OPEN,
                            "peer should be OPEN after kawoosh ticks, got " + beB.getState());
                    helper.assertTrue(beA.isOpen() && beB.isOpen(), "isOpen() should be true on both ends");
                    helper.assertTrue(beA.getOpenUntilGameTime() == beB.getOpenUntilGameTime()
                                    && beA.getOpenUntilGameTime() > helper.getLevel().getGameTime(),
                            "both ends should share a future openUntilGameTime");
                    helper.assertTrue(beA.getConnectionId() != null
                                    && beA.getConnectionId().equals(beB.getConnectionId()),
                            "both ends should share one connectionId");
                    helper.assertTrue(beA.getBridgeMode() == beB.getBridgeMode(),
                            "bridgeMode must agree on both ends (immutable at establish)");

                    ConnectionManager manager = manager(helper);
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    var recordA = manager.lookup(addressA);
                    helper.assertTrue(recordA.isPresent(), "gate A record should exist");
                    helper.assertTrue(manager.data().findConnectionForGate(recordA.get().id()).isPresent(),
                            "a persisted connection record should exist while OPEN");
                    helper.assertTrue(manager.isAddressKnown(addressA) && manager.isAddressKnown(addressB),
                            "both addresses should be auto-recorded in the known directory on OPEN");

                    beA.closeGate("test cleanup");
                    manager.unregisterGate(addressA);
                    manager.unregisterGate(addressB);
                })
                .thenSucceed();
    }

    /** (d) closeGate invoked on the destination closes/collapses both ends back to IDLE. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void closeFromDestinationClosesBoth(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 127, 0);
        BlockPos centerB = new BlockPos(0, 144, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);

        helper.startSequence()
                .thenIdle(40) // see class javadoc: stay out of the persistence test's cleanup window
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.tryBeginDial(addressB), "dial should begin");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.isOpen() && beB.isOpen(), "both ends should be OPEN before close");

                    helper.assertTrue(beB.closeGate("destination close"),
                            "closeGate from the destination should succeed");
                    helper.assertTrue(beB.getState() == GateState.CLOSING,
                            "destination should be CLOSING right after close, got " + beB.getState());
                    helper.assertTrue(beA.getState() == GateState.CLOSING,
                            "source should be CLOSING right after destination close, got " + beA.getState());

                    ConnectionManager manager = manager(helper);
                    var recordA = manager.lookup(expectedAddress(helper, centerA));
                    helper.assertTrue(recordA.isPresent()
                                    && manager.data().findConnectionForGate(recordA.get().id()).isEmpty(),
                            "connection record must be removed synchronously at CLOSING start");
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 4)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE,
                            "source should collapse to IDLE, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.IDLE,
                            "destination should collapse to IDLE, got " + beB.getState());
                    helper.assertTrue(beA.getDialedAddress() == null && beB.getDialedAddress() == null,
                            "dialedAddress must be cleared on both ends after close");
                    helper.assertTrue(!beA.isOpen() && !beB.isOpen(), "neither end may stay traversable");

                    ConnectionManager manager = manager(helper);
                    manager.unregisterGate(expectedAddress(helper, centerA));
                    manager.unregisterGate(expectedAddress(helper, centerB));
                })
                .thenSucceed();
    }

    /** (e) Unknown and self addresses are rejected without leaving IDLE (§6.4). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dialUnknownAndSelfRejected(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 76, 0);
        placeRing(helper, center, Direction.NORTH);

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GateBlockEntity be = masterBE(helper, center);
                    String own = expectedAddress(helper, center);
                    BlockPos farCenter = new BlockPos(9999, 64, 9999);
                    String unknown = GateAddressing.canonical(
                            GateAddressing.addressFor(helper.getLevel().dimension(), farCenter));
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.lookup(unknown).isEmpty(),
                            "far-center address must be unregistered for this test");
                    helper.assertTrue(!be.tryBeginDial(unknown), "dial to unknown address must be rejected");
                    helper.assertTrue(!be.tryBeginDial(own), "dial to own address must be rejected");
                    helper.assertTrue(!be.tryBeginDial("not-an-address"), "malformed address must be rejected");
                    helper.assertTrue(be.getState() == GateState.IDLE,
                            "rejected dials must leave the gate IDLE, got " + be.getState());
                    helper.assertTrue(be.getDialedAddress() == null,
                            "rejected dials must not set dialedAddress");
                    manager.unregisterGate(own); // cleanup shared SavedData
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------
    // Helpers (mirrors RingGameTests placement; north-facing only)
    // ------------------------------------------------------------------

    private static void placeRing(GameTestHelper helper, BlockPos center, Direction facing) {
        helper.setBlock(center.offset(0, -6, 0), Blocks.STONE); // solid support under master (0,-5)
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
        return helper.getBlockEntity(centerRelative.below(5)); // master cell (0,-5)
    }

    private static String expectedAddress(GameTestHelper helper, BlockPos centerRelative) {
        return GateAddressing.canonical(GateAddressing.addressFor(
                helper.getLevel().dimension(), helper.absolutePos(centerRelative)));
    }

    private static ConnectionManager manager(GameTestHelper helper) {
        return new ConnectionManager(helper.getLevel().getServer());
    }
}
