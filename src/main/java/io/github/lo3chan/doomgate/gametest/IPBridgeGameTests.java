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
import io.github.lo3chan.doomgate.travel.Facing4;
import io.github.lo3chan.doomgate.travel.Vec3d;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import io.github.lo3chan.doomgate.stargate.IpPairRegistry;
import java.lang.reflect.Method;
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
import net.neoforged.neoforge.event.server.ServerStartedEvent;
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
 * The entity-crossing tests dial NORTH -&gt; EAST (perpendicular) and
 * NORTH -&gt; NORTH, with <b>strict FIX-4 exit asserts</b> (signed side-of-plane,
 * lateral mirror sign/magnitude, exit-velocity direction, ≤1.5 radius):
 * the pre-fix 4.0-radius centre assert passed even with the transposed
 * quaternion (Rᵀ) that sent the pig out of B's back (REVIEW-ipbridge §7).
 * Two later tests reuse the 302/314 and 325/337 bands <i>after</i> tests
 * (1)/(2) have finished and cleaned up (~t233/~t242), the same late-reuse
 * pattern as the Fallback bands above; a reflection-only hand-check test
 * pins the quaternion itself for all 16 facing pairs without referencing
 * IP types (classloader isolation, above).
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

    /**
     * (2) A no-gravity pig driven through the source plane emerges at the destination gate (IP transport).
     *
     * <p>FIX-4 strict version (REVIEW-ipbridge §7): entry is at lateral
     * {@code u=+1.5} (right of entry) and only 1.5 blocks in front of A's
     * plane, with a short 10-tick run at 0.6 b/t so the exit point is
     * predictable to ≤1.5 blocks. Asserts: signed distance to B's plane
     * {@code > +0.5} on the EAST front side (the transposed-quaternion bug
     * exited behind/west of the plane), lateral mirror {@code u'≈−1.5}
     * (sign-flipped, not same-sign), and exit velocity along {@code +n_E}
     * (bug: westbound into B's back). Entry velocity is southbound
     * ({@code +Z}) through the NORTH front; correct R maps it to eastbound.
     */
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
                    // Entry: u=+1.5 right-of-entry, 1.5 in front of A's NORTH plane.
                    Entity pig = spawnPig(helper, framePoint(centerA, Direction.NORTH, 1.5, -0.5, 1.5));
                    pigRef[0] = pig;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, framePoint(centerA, Direction.NORTH, 1.5, -0.5, 1.5), 1.5,
                            "pig should be seeded at A's front (u=+1.5) before crossing");
                    // Southbound (+Z) through the NORTH-facing source plane, in small
                    // per-tick steps so Immersive Portals' own movement/portal checks
                    // (not a scripted teleport) perform the transport.
                    pig.setDeltaMovement(0.0, 0.0, 0.6);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    helper.assertTrue(pig.isAlive() && !pig.isRemoved(),
                            "pig should still exist after crossing");
                    helper.assertTrue(pig.level() == helper.getLevel(),
                            "pig should be in the (same) destination level after crossing, got "
                                    + pig.level().dimension().location());
                    // Strict exit frame: front side, mirrored lateral, ≤1.5 radius.
                    assertStrictExit(helper, pig, centerB, Direction.EAST,
                            -1.5, +1.25, +1);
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

    /**
     * (4) FIX-4 hand-checks on the quaternion itself, all 16 facing pairs,
     * reached reflectively so this class still references zero IP types.
     * Pins REVIEW-ipbridge cases: N→N is 180° about Y; N→E is +90° about Y
     * with {@code q=(0,+√2/2,0,+√2/2)} (rows gave {@code q_y=−√2/2}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ip_frame_rotation_quaternion_hand_checks(GameTestHelper helper) {
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> {
                    assertIpPresent(helper);
                    assertIpQuaternionHandChecks(helper);
                })
                .thenSucceed();
    }

    /**
     * (5) Same-facing N→N front cross, reusing the finished test-(1) band
     * (302/314 NORTH/NORTH) after {@code ~t233} cleanup. Entry {@code u=+1.5}
     * front, southbound; strict exit: B front side, {@code u'≈−1.5}, velocity
     * along {@code +n_N} (northbound, −Z). This pair cannot detect the
     * transpose bug (symmetric R) — it guards the same-facing path itself.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void ip_bridge_entity_crosses_same_facing(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 302, 0);
        BlockPos centerB = new BlockPos(0, 314, 0);
        UUID[] connRef = new UUID[1];
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(250) // after test (1) finished+cleaned up (~t233); see class javadoc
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
                    assertOpenIp(helper, centerA, centerB, connRef[0]);
                    helper.assertTrue(PortalBridge.hasPair(connRef[0]),
                            "IP pair should exist before the crossing attempt");
                    Entity pig = spawnPig(helper, framePoint(centerA, Direction.NORTH, 1.5, -0.5, 1.5));
                    pigRef[0] = pig;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, framePoint(centerA, Direction.NORTH, 1.5, -0.5, 1.5), 1.5,
                            "pig should be seeded at A's front (u=+1.5) before crossing");
                    pig.setDeltaMovement(0.0, 0.0, 0.6); // southbound into NORTH front
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    helper.assertTrue(pig.isAlive() && !pig.isRemoved(),
                            "pig should still exist after crossing");
                    assertStrictExit(helper, pig, centerB, Direction.NORTH,
                            -1.5, +1.25, +1);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (6) Perpendicular REVERSE-direction front cross E→N (REVIEW-ipbridge
     * follow-up #1), reusing the finished test-(2) band (325/337
     * NORTH/EAST) after {@code ~t242} cleanup. Entry at B's EAST front
     * ({@code u=+1.5}, westbound into B); strict exit at A: NORTH front
     * side, {@code u'≈−1.5} in A's frame, velocity along {@code +n_N}.
     * This exercises the <i>reverse</i> portal body + conjugated rotation
     * that {@code createReversePortal} derives from our quaternion — the
     * back-entry variant originally planned here does not apply to IP:
     * IP portal entry is front-only ({@code SpecialFlatPortalShape
     * .canCollideWith} requires in-front-of-portal; empirically a pig
     * driven into A's back walked through untransported), while fallback
     * mode covers back-entry semantics (FallbackTravelGameTests).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void ip_bridge_entity_crosses_reverse_direction(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 325, 0);
        BlockPos centerB = new BlockPos(0, 337, 0);
        UUID[] connRef = new UUID[1];
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(260) // after test (2) finished+cleaned up (~t242); see class javadoc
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
                    // Reverse entry: B's EAST front, u=+1.5, 1.5 in front of B's plane.
                    Entity pig = spawnPig(helper, framePoint(centerB, Direction.EAST, 1.5, -0.5, 1.5));
                    pigRef[0] = pig;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, framePoint(centerB, Direction.EAST, 1.5, -0.5, 1.5), 1.5,
                            "pig should be seeded at B's front (u=+1.5) before reverse crossing");
                    pig.setDeltaMovement(-0.6, 0.0, 0.0); // westbound into EAST front
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    helper.assertTrue(pig.isAlive() && !pig.isRemoved(),
                            "pig should still exist after crossing");
                    assertStrictExit(helper, pig, centerA, Direction.NORTH,
                            -1.5, +1.25, +1);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (7) FIX-6 stopping teardown: with a live pair, invoking
     * {@link PortalBridge#onServerStopping} directly removes both tagged
     * portals + retained loader, clears the pair map and the core
     * {@link IpPairRegistry}, and is idempotent. Reuses the finished test-(6)
     * band (325/337) after {@code ~t300} cleanup.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void ip_bridge_server_stopping_tears_down_pairs(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 325, 0);
        BlockPos centerB = new BlockPos(0, 337, 0);
        UUID[] connRef = new UUID[1];

        helper.startSequence()
                .thenIdle(310)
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
                            "pair should be live before simulated server stop");
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 2,
                            "both tagged portals should be stored before simulated server stop");
                    helper.assertTrue(IpPairRegistry.isActive(connId),
                            "pair registry should mark the live pair active before simulated stop");

                    PortalBridge.onServerStopping(helper.getLevel().getServer());

                    helper.assertTrue(!PortalBridge.hasPair(connId),
                            "server-stopping teardown must remove the pair record");
                    helper.assertTrue(!PortalBridge.hasChunkLoader(connId),
                            "server-stopping teardown must remove the retained chunk loader");
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 0,
                            "server-stopping teardown must remove both tagged portals");
                    helper.assertTrue(PortalBridge.registeredConnectionIds().isEmpty(),
                            "server-stopping teardown must leave no registered pairs");
                    helper.assertTrue(!IpPairRegistry.isActive(connId),
                            "server-stopping teardown must clear the pair registry mark");

                    // Idempotent second call: still safe, still no pairs/portals.
                    PortalBridge.onServerStopping(helper.getLevel().getServer());
                    helper.assertTrue(!PortalBridge.hasPair(connId)
                                    && PortalBridge.taggedPortalCount(helper.getLevel(), connId) == 0,
                            "second server-stopping call must be an idempotent no-op");
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (8) FIX-6 sweep-even-when-disabled: seed a fake stale
     * {@code doomgate:}-tagged global portal, set {@code ipBridgeEnabled=false}
     * only for the synchronous startup hook call, and assert
     * {@link PortalBridge#onServerStarted} still sweeps it. Runs after every
     * other suite (~t430) because startup reconciliation is global.
     */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void ip_bridge_startup_sweep_runs_when_disabled(GameTestHelper helper) {
        helper.startSequence()
                .thenIdle(430)
                .thenExecute(() -> {
                    assertIpPresent(helper);
                    helper.assertTrue(PortalBridge.addTaggedPortalForTest(helper.getLevel(), "doomgate:stale-test"),
                            "test fixture should add a stale doomgate-tagged global portal");
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel()) >= 1,
                            "stale tagged portal should be present before disabled sweep");

                    Boolean previousIp = null;
                    try {
                        previousIp = DoomgateConfig.IP_BRIDGE_ENABLED.get();
                        DoomgateConfig.IP_BRIDGE_ENABLED.set(false);
                        helper.assertTrue(!Boolean.TRUE.equals(DoomgateConfig.IP_BRIDGE_ENABLED.get()),
                                "ipBridgeEnabled holder should read false during disabled sweep");
                        PortalBridge.onServerStarted(new ServerStartedEvent(helper.getLevel().getServer()));
                    } finally {
                        if (previousIp != null) {
                            try {
                                DoomgateConfig.IP_BRIDGE_ENABLED.set(previousIp);
                            } catch (RuntimeException ignored) {
                                // best-effort restore; set() without save() never touches the file
                            }
                        }
                    }
                    helper.assertTrue(PortalBridge.taggedPortalCount(helper.getLevel()) == 0,
                            "startup sweep must remove stale doomgate-tagged portals even with "
                                    + "ipBridgeEnabled=false, remaining="
                                    + PortalBridge.taggedPortalCount(helper.getLevel()));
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

    /**
     * FIX-4 strict exit asserts in the destination frame: signed side-of-plane
     * ({@code >+0.5} front / {@code <−0.5} back — the old bug exited behind
     * the plane on the wrong side), lateral mirror sign+magnitude
     * ({@code |u'−expectedU| ≤ 1.5} and sign-flipped vs the +1.5 entry), exit
     * velocity along the exit direction ({@code dot(v, exitSign·n_dst) > 0.1}),
     * and ≤1.5-block radius to the expected exit point.
     */
    private static void assertStrictExit(GameTestHelper helper, Entity pig, BlockPos centerB,
                                         Direction dstFacing, double expectedU,
                                         double expectedSigned, int exitSign) {
        Vec3 centreAbs = helper.absoluteVec(framePoint(centerB, dstFacing, 0.0, 0.0, 0.0));
        Vec3 offset = pig.position().subtract(centreAbs);
        Vec3 nrm = normalOf(dstFacing);
        Vec3 rgt = rightOf(dstFacing);
        double signed = offset.dot(nrm);
        double uExit = offset.dot(rgt);
        double vExit = offset.y;
        if (exitSign > 0) {
            helper.assertTrue(signed > 0.5,
                    "pig must exit on B's FRONT side (signed>0.5), signed=" + signed
                            + " u=" + uExit + " pos=" + pig.position() + " centreB=" + centreAbs);
        } else {
            helper.assertTrue(signed < -0.5,
                    "pig must exit on B's BACK side (signed<-0.5), signed=" + signed
                            + " u=" + uExit + " pos=" + pig.position() + " centreB=" + centreAbs);
        }
        helper.assertTrue(Math.abs(uExit - expectedU) <= 1.5,
                "lateral mirror: exit u should be ≈" + expectedU + " (entry +1.5 mirrored), got u=" + uExit
                        + " signed=" + signed + " pos=" + pig.position());
        helper.assertTrue(Math.signum(uExit) == Math.signum(expectedU) && uExit != 0.0,
                "lateral sign must be mirrored from +1.5 entry to " + expectedU + ", got u=" + uExit);
        Vec3 vel = pig.getDeltaMovement();
        double exitDot = vel.dot(nrm.scale(exitSign));
        helper.assertTrue(exitDot > 0.1,
                "pig must be moving away on the exit side, dot(v, exitDir)=" + exitDot + " v=" + vel
                        + " signed=" + signed);
        assertNearRel(helper, pig, framePoint(centerB, dstFacing, expectedU, -0.5, expectedSigned), 1.5,
                "pig should emerge at B's expected strict exit point (u=" + expectedU
                        + ", signed=" + expectedSigned + ")");
        helper.assertTrue(Math.abs(vExit + 0.5) <= 1.5,
                "exit vertical offset should stay ≈-0.5, got v=" + vExit);
    }

    /**
     * Reflection hand-checks of {@code IPFrameRotation.quaternionBetween} for
     * all 16 facing pairs: {@code rotate(n_src)=−n_dst},
     * {@code rotate(right_src)=−right_dst}, {@code rotate(up)=up}; plus the
     * pinned N→E quaternion {@code (0,+√2/2,0,+√2/2)} and N→N 180°-about-Y.
     * Reflection keeps this class free of IP type references (isolation).
     */
    private static void assertIpQuaternionHandChecks(GameTestHelper helper) {
        try {
            Class<?> cls = Class.forName("io.github.lo3chan.doomgate.compat.ip.IPFrameRotation");
            Method between = cls.getMethod("quaternionBetween", Facing4.class, Facing4.class);
            for (Facing4 src : Facing4.values()) {
                for (Facing4 dst : Facing4.values()) {
                    Object q = between.invoke(null, src, dst);
                    Method rotate = q.getClass().getMethod("rotate", Vec3.class);
                    String ctx = "IP quaternion " + src + "->" + dst;
                    assertVecNear(helper, toMcVec(dst.normal().negate()),
                            (Vec3) rotate.invoke(q, toMcVec(src.normal())), ctx + " R·n_src=-n_dst");
                    assertVecNear(helper, toMcVec(dst.right().negate()),
                            (Vec3) rotate.invoke(q, toMcVec(src.right())), ctx + " R·right_src=-right_dst");
                    assertVecNear(helper, toMcVec(Vec3d.UP),
                            (Vec3) rotate.invoke(q, toMcVec(Vec3d.UP)), ctx + " R·up=up");
                }
            }
            // Pinned hand-checks (REVIEW-ipbridge appendix cases 1+2).
            Object qNE = between.invoke(null, Facing4.NORTH, Facing4.EAST);
            double s = Math.sqrt(2.0) / 2.0;
            helper.assertTrue(Math.abs(comp(qNE, "getY") - s) < 1e-9,
                    "N->E quaternion qy must be +√2/2 (columns), got " + comp(qNE, "getY")
                            + " q=(" + comp(qNE, "getX") + "," + comp(qNE, "getY") + ","
                            + comp(qNE, "getZ") + "," + comp(qNE, "getW") + ")");
            helper.assertTrue(Math.abs(comp(qNE, "getX")) < 1e-9 && Math.abs(comp(qNE, "getZ")) < 1e-9
                            && Math.abs(comp(qNE, "getW") - s) < 1e-9,
                    "N->E quaternion must be (0,+√2/2,0,+√2/2), got q=(" + comp(qNE, "getX") + ","
                            + comp(qNE, "getY") + "," + comp(qNE, "getZ") + "," + comp(qNE, "getW") + ")");
            Object qNN = between.invoke(null, Facing4.NORTH, Facing4.NORTH);
            helper.assertTrue(Math.abs(Math.abs(comp(qNN, "getY")) - 1.0) < 1e-9
                            && Math.abs(comp(qNN, "getW")) < 1e-9,
                    "N->N quaternion must be 180° about Y (|qy|=1, qw=0), got q=(" + comp(qNN, "getX")
                            + "," + comp(qNN, "getY") + "," + comp(qNN, "getZ") + "," + comp(qNN, "getW") + ")");
        } catch (ReflectiveOperationException e) {
            helper.assertTrue(false, "reflective IPFrameRotation hand-check failed: " + e);
        }
    }

    private static double comp(Object quat, String getter) throws ReflectiveOperationException {
        return (Double) quat.getClass().getMethod(getter).invoke(quat);
    }

    private static Vec3 toMcVec(Vec3d v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private static void assertVecNear(GameTestHelper helper, Vec3 expected, Vec3 actual, String msg) {
        helper.assertTrue(expected.distanceTo(actual) < 1e-6,
                msg + " expected=" + expected + " got=" + actual);
    }

    // ------------------------------------------------------------------
    // Frame-relative placement (relative coords; rotation is identity in
    // this harness — see GateLifecycleGameTests, which relies on the same)
    // ------------------------------------------------------------------

    /** Unit right vector of a horizontal facing (clockwise from above, SPEC §5.1). */
    private static Vec3 rightOf(Direction facing) {
        return switch (facing) {
            case NORTH -> new Vec3(1.0, 0.0, 0.0);
            case EAST -> new Vec3(0.0, 0.0, 1.0);
            case SOUTH -> new Vec3(-1.0, 0.0, 0.0);
            case WEST -> new Vec3(0.0, 0.0, -1.0);
            default -> throw new IllegalArgumentException("not horizontal: " + facing);
        };
    }

    /** Unit front normal of a horizontal facing. */
    private static Vec3 normalOf(Direction facing) {
        return switch (facing) {
            case NORTH -> new Vec3(0.0, 0.0, -1.0);
            case EAST -> new Vec3(1.0, 0.0, 0.0);
            case SOUTH -> new Vec3(0.0, 0.0, 1.0);
            case WEST -> new Vec3(-1.0, 0.0, 0.0);
            default -> throw new IllegalArgumentException("not horizontal: " + facing);
        };
    }

    /** Point at lateral {@code u}, vertical offset {@code v} from centre, signed plane distance {@code d}. */
    private static Vec3 framePoint(BlockPos centerRel, Direction facing, double u, double v, double d) {
        Vec3 right = rightOf(facing);
        Vec3 normal = normalOf(facing);
        return new Vec3(
                centerRel.getX() + 0.5 + right.x * u + normal.x * d,
                centerRel.getY() + 0.5 + v,
                centerRel.getZ() + 0.5 + right.z * u + normal.z * d);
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
