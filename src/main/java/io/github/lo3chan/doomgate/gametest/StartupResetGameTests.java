package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.compat.ip.PortalBridge;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import io.github.lo3chan.doomgate.stargate.StartupReconciler;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTest for core-side startup reconciliation (Wave-7 follow-up): an OPEN
 * connection between two loaded gates is reset by {@link StartupReconciler#resetOnServerStart}
 * regardless of Immersive Portals presence; both BEs leave OPEN and collapse to IDLE, the
 * persisted connection map is emptied immediately, a second reset is a no-op, and — in the
 * dev runtime where IP is loaded — the IP reconciler's own startup sweep leaves zero
 * {@code doomgate:}-tagged portals in storage.
 *
 * <p>Bands: ring centers at relative Y 359/371 (12 apart). Absolute origins sit near
 * Y=-60, so rel 371 puts the ring top at ~316, under the world build max 319 (highest legal
 * center ~371, same evidence as IPBridgeGameTests). These bands overlap the Fallback/IP
 * suites' top pair (348/360) vertically, so the rings are placed late at idle 350 — after
 * every Fallback test (~t160), IP-bridge test (~t265) and the late dialer follow-up tests
 * (~t160) have completed and cleaned up. Dialing is likewise late, keeping this test's
 * connection out of the early global-empty assertion windows of the persistence/dialer
 * suites (~tick 0-41).
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class StartupResetGameTests {

    private StartupResetGameTests() {
    }

    /** Simulated restart: core reset closes both ends, clears connections, IP sweep clears tags. */
    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void startupResetClosesOpenGatesAndClearsConnections(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 359, 0);
        BlockPos centerB = new BlockPos(0, 371, 0);
        UUID[] connRef = new UUID[1];

        helper.startSequence()
                .thenIdle(350) // late placement: see class javadoc
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.isFormed() && beB.isFormed(),
                            "both rings should be formed before dialing");
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.tryBeginDial(addressB), "dial A -> B should begin");
                    UUID connId = beA.getConnectionId();
                    helper.assertTrue(connId != null, "dial should assign a connectionId");
                    connRef[0] = connId;
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.data().findConnection(connId).isPresent(),
                            "connection record should be persisted while DIALING");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 10)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.OPEN && beB.getState() == GateState.OPEN,
                            "both gates should be OPEN before simulated restart, got A="
                                    + beA.getState() + " B=" + beB.getState());
                    UUID connId = connRef[0];
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.data().findConnection(connId).isPresent(),
                            "connection record should persist while OPEN");
                    if (ModList.get().isLoaded("immersive_portals_core")) {
                        helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) >= 2,
                                "IP bridge should have stored tagged portals for the open connection");
                    }

                    int closed = StartupReconciler.resetOnServerStart(helper.getLevel().getServer());
                    helper.assertTrue(closed >= 2,
                            "core startup reset should close both stale gate ends, closed=" + closed);
                    helper.assertTrue(manager.data().connections().isEmpty(),
                            "core startup reset must discard all persisted connections immediately");
                    helper.assertTrue(beA.getState() == GateState.CLOSING
                                    || beA.getState() == GateState.IDLE,
                            "source gate should leave OPEN on reset, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.CLOSING
                                    || beB.getState() == GateState.IDLE,
                            "destination gate should leave OPEN on reset, got " + beB.getState());

                    if (ModList.get().isLoaded("immersive_portals_core")) {
                        // Separate IP reconciler startup sweep: tag-based orphan removal.
                        PortalBridge.onServerStarted(new ServerStartedEvent(helper.getLevel().getServer()));
                        helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 0,
                                "IP reconciler startup sweep must remove this connection's tagged portals");
                        helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel()) == 0,
                                "IP reconciler startup sweep must leave zero doomgate-tagged portals");
                    }
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 10)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE && beB.getState() == GateState.IDLE,
                            "both gates should collapse to IDLE, got A=" + beA.getState() + " B=" + beB.getState());
                    helper.assertTrue(!beA.isOpen() && !beB.isOpen(),
                            "neither gate may report open after restart reset");
                    helper.assertTrue(beA.getConnectionId() == null && beB.getConnectionId() == null,
                            "connection ids must be cleared on both ends after collapse");
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.data().connections().isEmpty(),
                            "connection manager must remain empty after collapse");

                    int secondReset = StartupReconciler.resetOnServerStart(helper.getLevel().getServer());
                    helper.assertTrue(secondReset == 0,
                            "second startup reset must be an idempotent no-op, closed=" + secondReset);

                    manager.unregisterGate(expectedAddress(helper, centerA));
                    manager.unregisterGate(expectedAddress(helper, centerB));
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------
    // Helpers (same ring harness pattern as the other GameTest suites)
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
        for (Offset offset : GateGeometry.APERTURE_OFFSETS) {
            helper.setBlock(new BlockPos(center.getX() + offset.u(), center.getY() + offset.v(), center.getZ()), Blocks.AIR);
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
        MinecraftServer server = helper.getLevel().getServer();
        return new ConnectionManager(server);
    }
}
