package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.dialing.DialerStatus;
import io.github.lo3chan.doomgate.dialing.DialingSequence;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.init.ModDialer;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wave 5 Doom Dialer GameTests (SPEC §16 item 2/3, §12): placement linking within Manhattan
 * 4 of a band cell, local address readout matching the codec, unknown-address dial leaves
 * both gate BEs IDLE with status UNKNOWN, and known-address dial opens both gates with the
 * peer address in the known directory.
 *
 * <p>Headless server truth only: GUI layout, screen widgets, and packet rendering are not
 * exercised here. Rings are built block-by-block (same pattern as {@link RingGameTests})
 * in unique relative Y bands (150, 160, 172, 184/196, 208/220) so no two instances overlap in
 * the shared GameTest world. Pair/dial tests idle 40 ticks first to stay out of the
 * persistence GameTest's synchronous cleanup window (same rule as GateLifecycleGameTests).
 * The Wave-5 review follow-up tests (break teardown, timeout status, extend) reuse the
 * 160/172, 184/196 and 208/220 bands late (idle 100) after the original tests owning those
 * bands have finished and cleaned up, avoiding the near-build-height band ceiling (~371
 * relative; see IPBridgeGameTests class javadoc). The timeout test forces expiry via
 * reflection on GateBlockEntity's private openUntilGameTime (test-only; no production
 * setter exists) and invokes the dialer tick once so it observes the mutated expiry.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class DialerGameTests {

    private DialerGameTests() {
    }

    /** Placement within Manhattan 4 of a ring/band cell links the dialer to that gate. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dialer_links_within_4_blocks(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 160, 2);
        placeRing(helper, center, Direction.NORTH);
        // Top band cell is at center + (0,+5,0); place the dialer one block off the ring plane.
        BlockPos dialerPos = new BlockPos(0, 165, 3);
        helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);

        helper.startSequence()
                .thenIdle(4)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    String expectedAddress = expectedAddress(helper, center);
                    helper.assertTrue(dialer.isLinked(), "dialer placed within Manhattan 4 of a band cell must auto-link");
                    helper.assertTrue(helper.absolutePos(center).equals(dialer.getLinkedCenter()),
                            "linked center must be the ring center block, got " + dialer.getLinkedCenter());
                    helper.assertTrue(helper.getLevel().dimension().equals(dialer.getLinkedDimension()),
                            "linked dimension must be the dialer's dimension");
                    helper.assertTrue(Direction.NORTH == dialer.getLinkedGateFacing(),
                            "linked facing snapshot must be NORTH, got " + dialer.getLinkedGateFacing());
                    helper.assertTrue(expectedAddress.equals(dialer.getLinkedAddress()),
                            "linked address must match codec address " + expectedAddress
                                    + ", got " + dialer.getLinkedAddress());

                    cleanup(helper, center, null);
                })
                .thenSucceed();
    }

    /** The Dialer's local address readout equals the codec canonical address of the bound gate. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dhd_local_address_matches_codec(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 172, 2);
        placeRing(helper, center, Direction.NORTH);
        BlockPos dialerPos = new BlockPos(0, 177, 3);
        helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);

        helper.startSequence()
                .thenIdle(4)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    String expected = expectedAddress(helper, center);
                    DialingSequence sequence = new DialingSequence(dialer);
                    String readLocal = sequence.getLocalAddress();
                    helper.assertTrue(expected.equals(readLocal),
                            "getLocalAddress() must equal codec address " + expected + ", got " + readLocal);
                    String readout = sequence.readLocal();
                    helper.assertTrue(expected.equals(readout),
                            "readLocal() must return codec address " + expected + ", got " + readout);
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.LOCAL_READOUT,
                            "status must be LOCAL_READOUT after readLocal, got " + dialer.getLastStatus());
                    helper.assertTrue(expected.equals(dialer.getStatusDetail()),
                            "LOCAL_READOUT detail must carry the canonical address, got " + dialer.getStatusDetail());
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.isAddressKnown(expected),
                            "local readout/proximity must commit the address to the known directory");
                    helper.assertTrue(GateState.IDLE == masterBE(helper, center).getState(),
                            "gate should stay IDLE after readout");

                    cleanup(helper, center, expected);
                })
                .thenSucceed();
    }

    /** Entering an unregistered address leaves status UNKNOWN and both gates IDLE (no connection). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void dial_unknown_address_no_connection(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 184, 2);
        BlockPos centerB = new BlockPos(0, 196, 2);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        BlockPos dialerPos = new BlockPos(0, 189, 3);
        helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);

        helper.startSequence()
                .thenIdle(40) // stay clear of the persistence GameTest cleanup window
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should be linked to gate A");
                    helper.assertTrue(beA.isFormed() && beB.isFormed(), "both rings should be formed");

                    String unknown = GateAddressing.canonical(GateAddressing.addressFor(
                            helper.getLevel().dimension(), new BlockPos(7777, 64, -7777)));
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.lookup(unknown).isEmpty(),
                            "unknown test address must not be registered");
                    int[] runes = RuneAddress.parse(unknown).runes();

                    DialingSequence sequence = new DialingSequence(dialer);
                    // Duplicate press must be rejected without appending (§6.4).
                    helper.assertTrue(sequence.onRunePressed(runes[0]) == DialerStatus.RUNE_ACCEPTED,
                            "first rune should be accepted");
                    helper.assertTrue(sequence.onRunePressed(runes[0]) == DialerStatus.DUPLICATE,
                            "duplicate rune press must be rejected");
                    helper.assertTrue(dialer.getEnteredCount() == 1,
                            "duplicate press must not append to the buffer, count=" + dialer.getEnteredCount());
                    helper.assertTrue(sequence.onRunePressed(0) == DialerStatus.DUPLICATE
                                    || dialer.getEnteredCount() == 1,
                            "invalid/duplicate rune must not change the strip");
                    // Enter the remaining distinct runes 2..6 (buffer still holds rune 1).
                    for (int i = 1; i < RuneAddress.RUNE_COUNT; i++) {
                        helper.assertTrue(sequence.onRunePressed(runes[i]) == DialerStatus.RUNE_ACCEPTED,
                                "rune " + runes[i] + " should be accepted");
                    }
                    helper.assertTrue(dialer.getEnteredCount() == 6,
                            "six distinct runes should fill the strip");
                    helper.assertTrue(dialer.runeAt(6) == RuneAddress.POINT_OF_ORIGIN,
                            "7th slot (PoO) must stay fixed at 0");

                    DialerStatus result = sequence.onDial();
                    helper.assertTrue(result == DialerStatus.UNKNOWN,
                            "unknown address dial must return UNKNOWN, got " + result);
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.UNKNOWN,
                            "dialer status must be UNKNOWN, got " + dialer.getLastStatus());
                    helper.assertTrue(dialer.getEnteredCount() == 0,
                            "buffer must be cleared after failed dial (§6.4)");
                    helper.assertTrue(beA.getState() == GateState.IDLE,
                            "source gate A must stay IDLE, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.IDLE,
                            "other gate B must stay IDLE, got " + beB.getState());
                    helper.assertTrue(beA.getConnectionId() == null && beB.getConnectionId() == null,
                            "no connection id may be set on either gate for an unknown address");
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(manager.lookup(addressA).map(record ->
                                    manager.data().findConnectionForGate(record.id()).isEmpty()).orElse(false),
                            "no connection record may be created for gate A by an unknown dial");
                    helper.assertTrue(manager.lookup(addressB).map(record ->
                                    manager.data().findConnectionForGate(record.id()).isEmpty()).orElse(false),
                            "no connection record may be created for gate B by an unknown dial");

                    cleanup(helper, centerA, null);
                    cleanup(helper, centerB, null);
                })
                .thenSucceed();
    }

    /** Dialing a registered peer through the Dialer sequence opens both gates and learns the address. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void dial_known_opens(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 208, 2);
        BlockPos centerB = new BlockPos(0, 220, 2);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        BlockPos dialerPos = new BlockPos(0, 213, 3);
        helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);

        helper.startSequence()
                .thenIdle(40) // see class javadoc
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should link to gate A");
                    helper.assertTrue(addressA.equals(dialer.getLinkedAddress()),
                            "dialer linked address should be gate A's address");
                    helper.assertTrue(beA.isFormed() && beB.isFormed(), "both rings should be formed");

                    ConnectionManager manager = manager(helper);
                    // Clean preconditions for deterministic directory assertion.
                    manager.forgetAddress(addressA);
                    manager.forgetAddress(addressB);

                    int[] runes = RuneAddress.parse(addressB).runes();
                    DialingSequence sequence = new DialingSequence(dialer);
                    for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
                        helper.assertTrue(sequence.onRunePressed(runes[i]) == DialerStatus.RUNE_ACCEPTED,
                                "rune index " + i + " should be accepted");
                    }
                    helper.assertTrue(sequence.onDial() == DialerStatus.DIALING,
                            "known address dial should return DIALING");
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.DIALING,
                            "dialer status should be DIALING, got " + dialer.getLastStatus());
                    helper.assertTrue(addressB.equals(dialer.getTargetAddress()),
                            "target address should be recorded");
                    helper.assertTrue(beA.getState() == GateState.DIALING && beB.getState() == GateState.DIALING,
                            "both gate BEs should enter DIALING immediately");
                    helper.assertTrue(manager.isAddressKnown(addressB),
                            "successful dial must auto-record the peer address");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.OPEN,
                            "source gate A should be OPEN after kawoosh, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.OPEN,
                            "destination gate B should be OPEN after kawoosh, got " + beB.getState());
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.OPEN,
                            "dialer status should sync to OPEN, got " + dialer.getLastStatus());
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.isAddressKnown(addressA) && manager.isAddressKnown(addressB),
                            "both addresses should be in the known directory after OPEN");

                    // Dialer close tears the connection down on both ends.
                    DialingSequence sequence = new DialingSequence(dialer);
                    helper.assertTrue(sequence.onClose(), "Dialer close should close the open connection");
                    helper.assertTrue(beA.getState() == GateState.CLOSING && beB.getState() == GateState.CLOSING,
                            "both gates should be CLOSING after dialer close");

                    cleanup(helper, centerA, addressA);
                    cleanup(helper, centerB, addressB);
                })
                .thenSucceed();
    }

    /** Right-click/use bind path: unlinked dialer binds nearest unbound gate within Manhattan 6. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dialer_binds_on_use_within_6(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 150, 2);
        placeRing(helper, center, Direction.NORTH);
        // Top band cell is at relative (0,155,2); (0,160,2) is Manhattan 5 away: >4 so
        // placement auto-link must not fire, but <=6 so the use-bind path must succeed.
        BlockPos dialerPos = new BlockPos(0, 160, 2);
        helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);

        helper.startSequence()
                .thenIdle(4)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    helper.assertTrue(!dialer.isLinked(),
                            "dialer 5 blocks from the band must not auto-link on placement (limit 4)");
                    dialer.onUseServer(helper.getLevel());
                    helper.assertTrue(dialer.isLinked(),
                            "use on an unlinked dialer must bind the nearest unbound gate within Manhattan 6");
                    String expectedAddress = expectedAddress(helper, center);
                    helper.assertTrue(expectedAddress.equals(dialer.getLinkedAddress()),
                            "use-bound address must match codec address, got " + dialer.getLinkedAddress());
                    cleanup(helper, center, expectedAddress);
                })
                .thenSucceed();
    }

    /** SPEC §7/§12: breaking the bound DHD while OPEN closes both gate ends and the connection. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void breaking_bound_dialer_closes_gate(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 184, 2);
        BlockPos centerB = new BlockPos(0, 196, 2);
        BlockPos dialerPos = new BlockPos(0, 189, 3);

        helper.startSequence()
                .thenIdle(100) // earlier tests owning bands 184/196 are done and cleaned up
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                    helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should link to gate A");
                    helper.assertTrue(beA.isFormed() && beB.isFormed(), "both rings should form");
                    DialingSequence sequence = new DialingSequence(dialer);
                    int[] runes = RuneAddress.parse(addressB).runes();
                    for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
                        helper.assertTrue(sequence.onRunePressed(runes[i]) == DialerStatus.RUNE_ACCEPTED,
                                "rune " + i + " should be accepted");
                    }
                    helper.assertTrue(sequence.onDial() == DialerStatus.DIALING,
                            "dial should begin DIALING");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    helper.assertTrue(beA.getState() == GateState.OPEN && beB.getState() == GateState.OPEN,
                            "both gates should be OPEN before dialer break");
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(manager.lookup(addressA)
                                    .map(r -> manager.data().findConnectionForGate(r.id()).isPresent())
                                    .orElse(false),
                            "connection record should exist while OPEN");

                    helper.setBlock(dialerPos, Blocks.AIR); // breaking the bound DHD (§7/§12)
                    helper.assertTrue(beA.getState() == GateState.CLOSING,
                            "source gate should enter CLOSING when its bound dialer breaks, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.CLOSING,
                            "peer gate should enter CLOSING when the bound dialer breaks, got " + beB.getState());
                    helper.assertTrue(manager.lookup(addressA)
                                    .map(r -> manager.data().findConnectionForGate(r.id()).isEmpty())
                                    .orElse(true),
                            "connection record must be removed synchronously at teardown");
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 4)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE, "source should collapse to IDLE, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.IDLE, "peer should collapse to IDLE, got " + beB.getState());
                    helper.assertTrue(!beA.isOpen() && !beB.isOpen(), "neither end may remain traversable");
                    helper.assertTrue(manager(helper).lookup(addressA)
                                    .map(r -> manager(helper).data().findConnectionForGate(r.id()).isEmpty())
                                    .orElse(true),
                            "connection record must stay gone after collapse");
                    cleanup(helper, centerA, addressA);
                    cleanup(helper, centerB, addressB);
                })
                .thenSucceed();
    }

    /** SPEC §6.4/§12: natural OPEN expiry transitions the dialer to TIMEOUT status. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void dialer_timeout_status(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 208, 2);
        BlockPos centerB = new BlockPos(0, 220, 2);
        BlockPos dialerPos = new BlockPos(0, 213, 3);

        helper.startSequence()
                .thenIdle(100) // earlier tests owning bands 208/220 are done and cleaned up
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                    helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should link to gate A");
                    DialingSequence sequence = new DialingSequence(dialer);
                    int[] runes = RuneAddress.parse(addressB).runes();
                    for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
                        sequence.onRunePressed(runes[i]);
                    }
                    helper.assertTrue(sequence.onDial() == DialerStatus.DIALING, "dial should begin");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.isOpen() && beB.isOpen(), "both gates should be OPEN before expiry");
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.OPEN,
                            "dialer should show OPEN before expiry, got " + dialer.getLastStatus());
                    long past = helper.getLevel().getGameTime() - 1L;
                    forceOpenUntil(beA, past);
                    forceOpenUntil(beB, past);
                    // Let the dialer observe the forced expiry while the gate is still OPEN.
                    dialer.tickServer(helper.getLevel());
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 6)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE, "source should be IDLE after timeout, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.IDLE, "peer should be IDLE after timeout, got " + beB.getState());
                    helper.assertTrue(dialer.getLastStatus() == DialerStatus.TIMEOUT,
                            "dialer status must be TIMEOUT after natural expiry, got " + dialer.getLastStatus());
                    helper.assertTrue(manager(helper).lookup(addressA)
                                    .map(r -> manager(helper).data().findConnectionForGate(r.id()).isEmpty())
                                    .orElse(true),
                            "connection record must be gone after timeout");
                    cleanup(helper, centerA, addressA);
                    cleanup(helper, centerB, addressB);
                })
                .thenSucceed();
    }

    /** SPEC §7/§12: Extend +60s advances BE expiry and connection record consistently. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void extend_adds_time(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 160, 2);
        BlockPos centerB = new BlockPos(0, 172, 2);
        BlockPos dialerPos = new BlockPos(0, 165, 3);

        helper.startSequence()
                .thenIdle(100) // earlier tests owning bands 160/172 are done and cleaned up
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                    helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should link to gate A");
                    DialingSequence sequence = new DialingSequence(dialer);
                    int[] runes = RuneAddress.parse(addressB).runes();
                    for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
                        sequence.onRunePressed(runes[i]);
                    }
                    helper.assertTrue(sequence.onDial() == DialerStatus.DIALING, "dial should begin");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    helper.assertTrue(beA.isOpen() && beB.isOpen(), "both gates should be OPEN before extend");
                    long beforeA = beA.getOpenUntilGameTime();
                    long beforeB = beB.getOpenUntilGameTime();
                    helper.assertTrue(beforeA == beforeB && beforeA > helper.getLevel().getGameTime(),
                            "both ends should share a future expiry before extend");
                    ConnectionManager manager = manager(helper);
                    var record = manager.lookup(addressA);
                    helper.assertTrue(record.isPresent(), "gate A record should exist");
                    var connBefore = manager.data().findConnectionForGate(record.get().id());
                    helper.assertTrue(connBefore.isPresent(), "connection record should exist before extend");
                    helper.assertTrue(connBefore.get().expiresAtGameTime() == beforeA,
                            "connection record expiry should mirror BE openUntil");

                    helper.assertTrue(new DialingSequence(dialer).onExtend(),
                            "onExtend should succeed while OPEN");
                    long afterA = beA.getOpenUntilGameTime();
                    long afterB = beB.getOpenUntilGameTime();
                    helper.assertTrue(afterA == beforeA + DialingSequence.EXTEND_TICKS,
                            "source BE openUntil should advance by +1200 ticks, delta=" + (afterA - beforeA));
                    helper.assertTrue(afterB == afterA,
                            "peer BE openUntil should mirror the extended expiry");
                    var connAfter = manager.data().findConnectionForGate(record.get().id());
                    helper.assertTrue(connAfter.isPresent() && connAfter.get().expiresAtGameTime() == afterA,
                            "connection record expiresAt must match extended BE expiry");

                    cleanup(helper, centerA, addressA);
                    cleanup(helper, centerB, expectedAddress(helper, centerB));
                })
                .thenSucceed();
    }

    /** SPEC §12: rising-edge redstone power on the Dialer closes both ends; no reopen later. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void redstone_close_closes_gate(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 184, 2);
        BlockPos centerB = new BlockPos(0, 196, 2);
        BlockPos dialerPos = new BlockPos(0, 189, 3);
        BlockPos powerPos = dialerPos.offset(1, 0, 0);

        helper.startSequence()
                .thenIdle(100) // earlier tests owning bands 184/196 are done and cleaned up
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                    helper.setBlock(dialerPos, ModDialer.DHD_BLOCK);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    DoomDialerBlockEntity dialer = helper.getBlockEntity(dialerPos);
                    String addressB = expectedAddress(helper, centerB);
                    helper.assertTrue(dialer.isLinked(), "dialer should link to gate A");
                    DialingSequence sequence = new DialingSequence(dialer);
                    int[] runes = RuneAddress.parse(addressB).runes();
                    for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
                        helper.assertTrue(sequence.onRunePressed(runes[i]) == DialerStatus.RUNE_ACCEPTED,
                                "rune " + i + " should be accepted");
                    }
                    helper.assertTrue(sequence.onDial() == DialerStatus.DIALING, "dial should begin");
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.OPEN && beB.getState() == GateState.OPEN,
                            "both gates should be OPEN before redstone power");
                    // Rising edge: placing an adjacent redstone block powers the Dialer.
                    helper.setBlock(powerPos, Blocks.REDSTONE_BLOCK);
                    helper.assertTrue(helper.getBlockState(powerPos).is(Blocks.REDSTONE_BLOCK),
                            "redstone block should be placed beside the dialer");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.CLOSING && beB.getState() == GateState.CLOSING,
                            "redstone rising edge must put both gates CLOSING, got A="
                                    + beA.getState() + " B=" + beB.getState());
                })
                .thenIdle(GateState.COLLAPSE_TICKS + 4)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    String addressA = expectedAddress(helper, centerA);
                    ConnectionManager manager = manager(helper);
                    helper.assertTrue(beA.getState() == GateState.IDLE,
                            "source gate should collapse to IDLE after redstone close, got " + beA.getState());
                    helper.assertTrue(beB.getState() == GateState.IDLE,
                            "peer gate should collapse to IDLE after redstone close, got " + beB.getState());
                    helper.assertTrue(manager.lookup(addressA)
                                    .map(r -> manager.data().findConnectionForGate(r.id()).isEmpty())
                                    .orElse(true),
                            "connection record must be gone after redstone close");
                    // Falling edge, then a second rising edge while IDLE: must stay IDLE.
                    helper.setBlock(powerPos, Blocks.AIR);
                })
                .thenIdle(1)
                .thenExecute(() -> helper.setBlock(powerPos, Blocks.REDSTONE_BLOCK))
                .thenIdle(6)
                .thenExecute(() -> {
                    GateBlockEntity beA = masterBE(helper, centerA);
                    GateBlockEntity beB = masterBE(helper, centerB);
                    helper.assertTrue(beA.getState() == GateState.IDLE && beB.getState() == GateState.IDLE,
                            "a second redstone rising edge while IDLE must not reopen the gates, got A="
                                    + beA.getState() + " B=" + beB.getState());
                    helper.setBlock(powerPos, Blocks.AIR);
                    cleanup(helper, centerA, expectedAddress(helper, centerA));
                    cleanup(helper, centerB, expectedAddress(helper, centerB));
                })
                .thenSucceed();
    }

    private static void forceOpenUntil(GateBlockEntity be, long gameTime) {
        try {
            Field field = GateBlockEntity.class.getDeclaredField("openUntilGameTime");
            field.setAccessible(true);
            field.setLong(be, gameTime);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("failed to force GateBlockEntity openUntilGameTime for test", e);
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static void cleanup(GameTestHelper helper, BlockPos center, String forgetAddress) {
        ConnectionManager manager = manager(helper);
        String address = expectedAddress(helper, center);
        GateBlockEntity be = masterBE(helper, center);
        if (be.isFormed() && be.getState() != GateState.IDLE) {
            be.closeGate("test cleanup");
        }
        manager.unregisterGate(address);
        if (forgetAddress != null) {
            manager.forgetAddress(forgetAddress);
        }
    }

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
