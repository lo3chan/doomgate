package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.compat.ip.PortalBridge;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for the Wave-7 Immersive Portals bridge (SPEC §10): a
 * bidirectional invisible portal pair plus one destination chunk loader is
 * created when an IP-mode connection reaches OPEN, an entity crossing the
 * source plane is transported by Immersive Portals itself, and closing the
 * gate tears the pair and loader down again.
 *
 * <p>These tests only run meaningfully in the dev runtime, where Immersive
 * Portals is on the runtime classpath ({@code localRuntime}) and the default
 * config picks {@link BridgeMode#IP} at dial time. Every execute step first
 * asserts the mod is loaded, so an IP-absent run fails loudly instead of
 * silently testing nothing. All bridge assertions go through
 * {@link PortalBridge} introspection getters (booleans/counts only — this test
 * class references no Immersive Portals types, keeping the core-side
 * classloader isolation grep-clean; see SPEC §10).
 *
 * <p><b>Bands (deviation from the ≥400 brief, evidence-backed):</b> GameTest
 * instance origins sit at absolute Y≈−60 and the overworld build max is
 * Y=319, so a relative centre at 400 lands at absolute 340 — above the world,
 * where blocks cannot exist (first run: "Missing block entity" at rel 395).
 * The highest legal ring centre is rel ≈371, and only that single slot sits
 * above the FallbackTravelGameTests ladder (233..360). This suite therefore
 * reuses Fallback's three top pairs — 302/314, 325/337, 348/360 — but places
 * its rings <i>late</i> (idle 190/205/220, after every Fallback test has
 * completed and cleaned up by ~tick 160), so no live neighbour ring is ever
 * overwritten (instances sit 8 apart in X while a ring spans 11; see
 * FallbackTravelGameTests). Dial steps are likewise late, keeping this
 * suite's IP connection records out of other suites' early global-empty
 * checks (persistence cleanup, dialer unknown-address assert, ~tick 0-41).
 * The entity-crossing test dials NORTH -&gt; EAST so a transposed/inverted
 * frame rotation would misplace the exit and fail the geometry assert.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class IPBridgeGameTests {

    private IPBridgeGameTests() {
    }

    /** (1) OPEN in IP mode creates the tagged pair in both levels' storage, teleportable, with loader. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void ip_bridge_creates_pair_on_open(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 302, 0);
        BlockPos centerB = new BlockPos(0, 314, 0);
        UUID[] connRef = new UUID[1];

        helper.startSequence()
                .thenIdle(190) // late placement: Fallback owners of these bands are done by ~t160 (class javadoc)
                .thenExecute(() -> {
                    assertIpPresent(helper);
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    connRef[0] = beginDialIp(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 10)
                .thenExecute(() -> {
                    UUID connId = connRef[0];
                    assertOpenIp(helper, centerA, centerB, connId);
                    helper.assertTrue(PortalBridge.hasPair(connId),
                            "IP bridge should have registered a portal pair for connection " + connId);
                    helper.assertTrue(PortalBridge.isPairTeleportable(connId),
                            "both portals of the pair should be teleportable (created post-kawoosh, born teleportable)");
                    helper.assertTrue(PortalBridge.hasChunkLoader(connId),
                            "the retained destination chunk loader should be registered for connection " + connId);
                    int taggedHere = PortalBridge.taggedPortalCount(helper.getLevel());
                    helper.assertTrue(taggedHere >= 2,
                            "level storage should hold at least the pair's 2 doomgate-tagged portals, got "
                                    + taggedHere);
                    int taggedMine = PortalBridge.taggedPortalCount(helper.getLevel(), connId);
                    helper.assertTrue(taggedMine == 2,
                            "exactly this connection's 2 tagged portals (one per level; same level here) "
                                    + "should be stored, got " + taggedMine);
                    cleanupPair(helper, centerA, centerB);
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 10)
                .thenExecute(() -> {
                    // Bridge tick (Post) must have torn the pair down once CLOSING began.
                    helper.assertTrue(!PortalBridge.hasPair(connRef[0]),
                            "pair should be torn down after close");
                })
                .thenSucceed();
    }

    /** (2) A no-gravity pig driven through the source plane emerges at the destination gate (IP transport). */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void ip_bridge_entity_crosses_seamlessly(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 325, 0);
        BlockPos centerB = new BlockPos(0, 337, 0);
        UUID[] connRef = new UUID[1];
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(205) // late placement (see class javadoc)
                .thenExecute(() -> {
                    assertIpPresent(helper);
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.EAST);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    connRef[0] = beginDialIp(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 10)
                .thenExecute(() -> {
                    assertOpenIp(helper, centerA, centerB, connRef[0]);
                    helper.assertTrue(PortalBridge.hasPair(connRef[0]),
                            "IP pair should exist before the crossing attempt");
                    Entity pig = spawnPig(helper, framePoint(centerA, Direction.NORTH, 0.0, -0.5, 2.5));
                    pigRef[0] = pig;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, framePoint(centerA, Direction.NORTH, 0.0, -0.5, 2.5), 1.5,
                            "pig should be seeded at A's front before crossing");
                    // Southbound (+Z) through the NORTH-facing source plane, in small
                    // per-tick steps so Immersive Portals' own movement/portal checks
                    // (not a scripted teleport) perform the transport.
                    pig.setDeltaMovement(0.0, 0.0, 0.35);
                })
                .thenIdle(16)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    helper.assertTrue(pig.isAlive() && !pig.isRemoved(),
                            "pig should still exist after crossing");
                    helper.assertTrue(pig.level() == helper.getLevel(),
                            "pig should be in the (same) destination level after crossing, got "
                                    + pig.level().dimension().location());
                    assertNearRel(helper, pig, frontExitOf(centerB, Direction.EAST), 4.0,
                            "pig should emerge at B's (EAST) front exit after IP transport");
                    double distToSrc = pig.position().distanceTo(
                            helper.absoluteVec(frontOf(centerA, Direction.NORTH)));
                    helper.assertTrue(distToSrc > 10.0,
                            "pig must have left the source gate area via the portal, distToSrc=" + distToSrc
                                    + " pos=" + pig.position());
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /** (3) closeGate tears the pair and the retained chunk loader down (storage + bridge maps empty for this conn). */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void ip_bridge_teardown_removes_pair_and_loader(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 348, 0);
        BlockPos centerB = new BlockPos(0, 360, 0);
        UUID[] connRef = new UUID[1];

        helper.startSequence()
                .thenIdle(220) // late placement (see class javadoc)
                .thenExecute(() -> {
                    assertIpPresent(helper);
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    connRef[0] = beginDialIp(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 10)
                .thenExecute(() -> {
                    UUID connId = connRef[0];
                    assertOpenIp(helper, centerA, centerB, connId);
                    helper.assertTrue(PortalBridge.hasPair(connId), "pair should exist while OPEN");
                    helper.assertTrue(PortalBridge.hasChunkLoader(connId), "loader should exist while OPEN");
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 2,
                            "both tagged portals should be stored while OPEN");

                    helper.assertTrue(masterBE(helper, centerA).closeGate("test teardown"),
                            "closeGate should succeed from OPEN");
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 10)
                .thenExecute(() -> {
                    UUID connId = connRef[0];
                    helper.assertTrue(!PortalBridge.hasPair(connId),
                            "bridge pair record should be removed by teardown");
                    helper.assertTrue(!PortalBridge.hasChunkLoader(connId),
                            "retained chunk loader should be removed (by reference) at teardown");
                    helper.assertTrue(!PortalBridge.registeredConnectionIds().contains(connId),
                            "bridge should hold no record for the closed connection");
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 0,
                            "level storage should hold no portal tagged for the closed connection");
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE && beB.getState() == GateState.IDLE,
                            "both gates should collapse to IDLE, got A=" + beA.getState() + " B=" + beB.getState());
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    private static void assertIpPresent(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("immersive_portals_core"),
                "IP bridge tests require Immersive Portals on the dev runtime classpath");
    }

    private static void assertFormed(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        helper.assertTrue(masterBE(helper, centerA).isFormed(), "ring A should be formed");
        helper.assertTrue(masterBE(helper, centerB).isFormed(), "ring B should be formed");
    }

    private static void assertOpenIp(GameTestHelper helper, BlockPos centerA, BlockPos centerB, UUID connId) {
        GateBlockEntity beA = masterBE(helper, centerA);
        GateBlockEntity beB = masterBE(helper, centerB);
        helper.assertTrue(beA.isOpen() && beB.isOpen(),
                "both ends should be OPEN, got A=" + beA.getState() + " B=" + beB.getState());
        helper.assertTrue(beA.getBridgeMode() == BridgeMode.IP && beB.getBridgeMode() == BridgeMode.IP,
                "both ends must be BridgeMode.IP with default config + IP present, got A="
                        + beA.getBridgeMode() + " B=" + beB.getBridgeMode());
        helper.assertTrue(connId != null && connId.equals(beA.getConnectionId())
                        && connId.equals(beB.getConnectionId()),
                "both ends should share the dialed connectionId " + connId);
    }

    /**
     * Dials A -&gt; B as an IP connection: forces the post-load {@code ipBridgeEnabled}
     * holder true for the single synchronous dial call (config reads are cached;
     * {@code set()} without {@code save()} never writes the file), then restores the
     * previous value. The bridge choice is immutable on both BEs + record afterwards.
     * Mirrors the FallbackTravelGameTests inverse helper in the same style.
     */
    private static UUID beginDialIp(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        GateBlockEntity beA = masterBE(helper, centerA);
        String addressB = expectedAddress(helper, centerB);

        Boolean previousIp = null;
        try {
            previousIp = DoomgateConfig.IP_BRIDGE_ENABLED.get();
            DoomgateConfig.IP_BRIDGE_ENABLED.set(true);
        } catch (RuntimeException ignored) {
            previousIp = null; // fall through: file default is true, dial below still validates
        }
        boolean begun;
        try {
            begun = beA.tryBeginDial(addressB);
        } finally {
            if (previousIp != null) {
                try {
                    DoomgateConfig.IP_BRIDGE_ENABLED.set(previousIp);
                } catch (RuntimeException ignored) {
                    // best-effort restore; set() without save() never touches the file
                }
            }
        }
        helper.assertTrue(begun, "IP dial should begin");
        helper.assertTrue(beA.getBridgeMode() == BridgeMode.IP,
                "dialed connection must be IP mode, got " + beA.getBridgeMode());
        UUID connId = beA.getConnectionId();
        helper.assertTrue(connId != null, "dial should assign a connectionId");
        return connId;
    }

    private static void cleanupPair(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        try {
            masterBE(helper, centerA).closeGate("test cleanup");
        } catch (RuntimeException ignored) {
            // already closed/not formed: unregister below still cleans the registry
        }
        ConnectionManager manager = manager(helper);
        manager.unregisterGate(expectedAddress(helper, centerA));
        manager.unregisterGate(expectedAddress(helper, centerB));
    }

    private static Entity spawnPig(GameTestHelper helper, Vec3 relPos) {
        Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, relPos);
        pig.setNoGravity(true);
        pig.setDeltaMovement(0.0, 0.0, 0.0);
        return pig;
    }

    private static void assertNearRel(GameTestHelper helper, Entity entity, Vec3 relExpected,
                                      double maxDist, String message) {
        Vec3 expected = helper.absoluteVec(relExpected);
        double dist = entity.position().distanceTo(expected);
        helper.assertTrue(dist <= maxDist,
                message + " dist=" + dist + " pos=" + entity.position() + " expected=" + expected);
    }

    // ------------------------------------------------------------------
    // Frame-relative placement (relative coords; rotation is identity in
    // this harness — see GateLifecycleGameTests, which relies on the same)
    // ------------------------------------------------------------------

    /** Point at lateral {@code u}, vertical offset {@code v} from centre, signed plane distance {@code d}. */
    private static Vec3 framePoint(BlockPos centerRel, Direction facing, double u, double v, double d) {
        double rightX = 0.0, rightZ = 0.0, normalX = 0.0, normalZ = 0.0;
        switch (facing) {
            case NORTH -> { rightX = 1.0; normalZ = -1.0; }
            case EAST -> { rightZ = 1.0; normalX = 1.0; }
            case SOUTH -> { rightX = -1.0; normalZ = 1.0; }
            case WEST -> { rightZ = -1.0; normalX = -1.0; }
            default -> throw new IllegalArgumentException("not horizontal: " + facing);
        }
        return new Vec3(
                centerRel.getX() + 0.5 + rightX * u + normalX * d,
                centerRel.getY() + 0.5 + v,
                centerRel.getZ() + 0.5 + rightZ * u + normalZ * d);
    }

    /** Feet position 2 blocks in front of the plane, centred (feet at centre-block Y, v=-0.5). */
    private static Vec3 frontOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, 2.0);
    }

    /** Expected core exit point 1.25 in front of the plane, centred (STEP_OUT). */
    private static Vec3 frontExitOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, 1.25);
    }

    // ------------------------------------------------------------------
    // Ring placement / lookup (generalised from GateLifecycleGameTests)
    // ------------------------------------------------------------------

    private static void placeRing(GameTestHelper helper, BlockPos centerRel, Direction facing) {
        helper.setBlock(centerRel.offset(0, -6, 0), Blocks.STONE); // solid support under master (0,-5)
        BlockState gateState = ModBlocks.GATE_BLOCK.defaultBlockState().setValue(GateBlock.FACING, facing);
        BlockState chevronState = ModBlocks.CHEVRON_BLOCK.defaultBlockState().setValue(ChevronBlock.FACING, facing);
        int facingIndex = GateDetector.facingIndex(facing);
        for (Offset offset : GateGeometry.RING_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            helper.setBlock(new BlockPos(centerRel.getX() + delta[0],
                    centerRel.getY() + delta[1], centerRel.getZ() + delta[2]), gateState);
        }
        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            helper.setBlock(new BlockPos(centerRel.getX() + delta[0],
                    centerRel.getY() + delta[1], centerRel.getZ() + delta[2]), chevronState);
        }
        // Clear this ring's aperture explicitly: bands are reused from finished
        // Fallback tests (class javadoc), and a neighbour instance's leftover ring
        // block can intrude into the aperture edge (instances are 8 apart in X,
        // rings span 11), which would fail detector validation as "obstructed".
        for (Offset offset : GateGeometry.APERTURE_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            helper.setBlock(new BlockPos(centerRel.getX() + delta[0],
                    centerRel.getY() + delta[1], centerRel.getZ() + delta[2]), Blocks.AIR);
        }
    }

    private static GateBlockEntity masterBE(GameTestHelper helper, BlockPos centerRel) {
        return helper.getBlockEntity(centerRel.below(5)); // master cell (0,-5)
    }

    private static String expectedAddress(GameTestHelper helper, BlockPos centerRel) {
        return GateAddressing.canonical(GateAddressing.addressFor(
                helper.getLevel().dimension(), helper.absolutePos(centerRel)));
    }

    private static ConnectionManager manager(GameTestHelper helper) {
        return new ConnectionManager(helper.getLevel().getServer());
    }
}
