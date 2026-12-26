package io.github.lo3chan.doomgate.stargate;

import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for the Wave-4b registry/state/persistence layer.
 *
 * <p>Lives in {@code stargate} (not {@code gametest}) to respect the Wave-4b package
 * ownership boundary; NeoForge's {@code @GameTestHolder("doomgate")} scan registers it
 * automatically regardless of package. Template is the shared 3x3x3 {@code empty}
 * structure; the registry logic is value-based and does not require placed blocks.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class StargatePersistenceGameTests {

    private StargatePersistenceGameTests() {
    }

    /**
     * SPEC §16 SavedData item: register 2 gates + learn 1 address via
     * {@link ConnectionManager}/{@link DoomgateSavedData} on the test server, serialize
     * to a {@link CompoundTag}, load a fresh instance, and assert lookup/directory
     * round-trip equality. Also checks collision policy (first registration kept) and
     * the persisted connection record shape.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void saveddataPersistsGatesAndDirectory(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        HolderLookup.Provider registries = server.registryAccess();
        ConnectionManager manager = new ConnectionManager(server);
        DoomgateSavedData live = manager.data();

        helper.assertTrue(live == DoomgateSavedData.get(server),
                "ConnectionManager backing data must be the per-server SavedData instance");

        // Deterministic, value-based test gates (no blocks required; no BE imports).
        ResourceKey<Level> dim = Level.OVERWORLD;
        BlockPos center1 = new BlockPos(4096, 64, 4096);
        BlockPos center2 = new BlockPos(-4096, 70, -3000);
        BlockPos center3 = new BlockPos(1234, 80, -1234);
        RuneAddress address1 = GateAddressing.addressFor(dim, center1);
        RuneAddress address2 = GateAddressing.addressFor(dim, center2);
        RuneAddress learned = GateAddressing.addressFor(dim, center3);

        // Codec-independent shape assertions (SPEC §6.1): 7 symbols, PoO=0 last,
        // first six in 1..36 and distinct, canonical string parses back identically.
        assertAddressShape(helper, address1, "address1");
        assertAddressShape(helper, address2, "address2");
        assertAddressShape(helper, learned, "learned");
        helper.assertTrue(address1.equals(RuneAddress.parse(address1.toString())),
                "canonical address string must round-trip through RuneAddress.parse");

        // Idempotent repeated runs: clean any previous test registration first.
        manager.unregisterGate(address1);
        manager.unregisterGate(address2);
        manager.forgetAddress(learned.toString());

        // Register 2 gates.
        GateRecord record1 = manager.registerGate(address1, dim, center1, Direction.NORTH).orElse(null);
        GateRecord record2 = manager.registerGate(address2, dim, center2, Direction.EAST).orElse(null);
        helper.assertTrue(record1 != null, "gate 1 should register");
        helper.assertTrue(record2 != null, "gate 2 should register");
        helper.assertTrue(manager.lookup(address1).map(r -> r.equals(record1)).orElse(false),
                "lookup(address1) must return the registered gate 1");
        helper.assertTrue(manager.lookup(address2).map(r -> r.equals(record2)).orElse(false),
                "lookup(address2) must return the registered gate 2");

        // Collision policy: same address at a different center is rejected; first kept.
        helper.assertTrue(
                manager.registerGate(address1, dim, center2, Direction.SOUTH).isEmpty(),
                "duplicate address at a different center must be rejected");
        helper.assertTrue(
                manager.lookup(address1).map(r ->
                        r.id().equals(record1.id())
                                && r.centerBlock().equals(center1.immutable())
                                && r.facing() == Direction.NORTH).orElse(false),
                "collision rejection must keep the first registration untouched");
        // Same-spot re-registration keeps the gate UUID.
        Optional<GateRecord> sameSpot = manager.registerGate(address1, dim, center1, Direction.NORTH);
        helper.assertTrue(sameSpot.isPresent() && sameSpot.get().id().equals(record1.id()),
                "same-spot re-registration must keep the existing gate id");

        // Learn 1 address into the directory.
        helper.assertTrue(manager.learnAddress(learned),
                "learnAddress should add a new canonical address");
        helper.assertTrue(!manager.learnAddress(learned),
                "learnAddress should report false for an already-known address");
        helper.assertTrue(manager.isAddressKnown(learned),
                "isAddressKnown(learned) must be true after learning");
        helper.assertTrue(manager.knownAddresses().contains(learned.toString()),
                "knownAddresses must contain the canonical learned string");

        // Persisted active connection record (SPEC §8): valid gates, one per gate.
        UUID connId = UUID.nameUUIDFromBytes(
                "doomgate-wave4b-persistence-test".getBytes(StandardCharsets.UTF_8));
        ConnectionRecord connection = new ConnectionRecord(
                connId, record1.id(), record2.id(), BridgeMode.FALLBACK, 1234L, 7234L);
        helper.assertTrue(live.addConnection(connection),
                "connection between the two registered gates should be accepted");
        helper.assertTrue(!live.addConnection(new ConnectionRecord(
                        UUID.randomUUID(), record1.id(), record2.id(), BridgeMode.IP, 1L, 2L)),
                "second active connection on the same gate must be rejected");

        // Serialize live SavedData to NBT and load a fresh instance.
        CompoundTag saved = live.save(new CompoundTag(), registries);
        helper.assertTrue(saved.contains("Gates"), "saved NBT must contain Gates list");
        helper.assertTrue(saved.contains("KnownThresholds"), "saved NBT must contain KnownThresholds list");
        DoomgateSavedData reloaded = DoomgateSavedData.load(saved, registries);

        // Round-trip equality: gates, addressIndex, directory, connection record.
        helper.assertTrue(reloaded.findGate(address1).map(r -> r.equals(record1)).orElse(false),
                "reloaded lookup(address1) must equal the live gate 1 record");
        helper.assertTrue(reloaded.findGate(address2).map(r -> r.equals(record2)).orElse(false),
                "reloaded lookup(address2) must equal the live gate 2 record");
        helper.assertTrue(reloaded.gates().equals(live.gates()),
                "reloaded gates must equal live gates");
        helper.assertTrue(reloaded.addressIndex().equals(live.addressIndex()),
                "reloaded addressIndex must be rebuilt equal to live addressIndex");
        helper.assertTrue(reloaded.knownAddresses().equals(live.knownAddresses()),
                "reloaded knownThresholds must equal live directory");
        helper.assertTrue(reloaded.isAddressKnown(learned),
                "reloaded isAddressKnown(learned) must be true");
        helper.assertTrue(reloaded.isAddressKnown(learned.toString()),
                "reloaded string isAddressKnown must be true");
        helper.assertTrue(reloaded.findConnection(connId).map(c -> c.equals(connection)).orElse(false),
                "reloaded connection record must round-trip");
        helper.assertTrue(reloaded.findConnectionForGate(record1.id()).isPresent(),
                "reloaded connection must be findable by source gate");
        helper.assertTrue(!reloaded.isDirty(), "freshly loaded SavedData must not be dirty");

        // Cleanup so repeated GameTest runs are deterministic.
        helper.assertTrue(manager.unregisterGate(address1).isPresent(), "cleanup gate 1");
        helper.assertTrue(manager.unregisterGate(address2).isPresent(), "cleanup gate 2");
        helper.assertTrue(manager.forgetAddress(learned.toString()), "cleanup learned address");
        helper.assertTrue(live.connections().isEmpty(),
                "unregistering a gate must remove its active connection record");
        helper.assertTrue(manager.lookup(address1).isEmpty(), "unregistered gate 1 must be gone");
        helper.assertTrue(!manager.isAddressKnown(learned), "forgotten address must be absent");

        helper.succeed();
    }

    /** SPEC §7 transition table + timer constants checked directly. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gateStateTransitionsMatchSpec(GameTestHelper helper) {
        helper.assertTrue(GateState.KAWOOSH_TICKS == 12, "GATEWARM kawoosh must be 12 ticks");
        helper.assertTrue(GateState.COLLAPSE_TICKS == 6, "CLOSING collapse must be 6 ticks");
        helper.assertTrue(GateState.FAULT_FLASH_TICKS == 30, "fault flash must be 30 ticks");
        helper.assertTrue(GateState.DIAL_TIMEOUT_TICKS == 200, "dial timeout must be 10s = 200 ticks");

        helper.assertTrue(GateState.INVALID.canTransitionTo(GateState.IDLE), "INVALID -> IDLE");
        helper.assertTrue(GateState.IDLE.canTransitionTo(GateState.DIALING), "IDLE -> DIALING");
        helper.assertTrue(GateState.DIALING.canTransitionTo(GateState.IDLE), "DIALING -> IDLE");
        helper.assertTrue(GateState.DIALING.canTransitionTo(GateState.GATEWARM), "DIALING -> GATEWARM");
        helper.assertTrue(GateState.GATEWARM.canTransitionTo(GateState.OPEN), "GATEWARM -> OPEN");
        helper.assertTrue(GateState.OPEN.canTransitionTo(GateState.CLOSING), "OPEN -> CLOSING");
        helper.assertTrue(GateState.CLOSING.canTransitionTo(GateState.IDLE), "CLOSING -> IDLE");

        // Any state can be torn down to INVALID (break/world unload from ANY state).
        for (GateState state : GateState.values()) {
            helper.assertTrue(state.canTransitionTo(GateState.INVALID),
                    state + " must be able to transition to INVALID on teardown");
            helper.assertTrue(state.isTraversable() == (state == GateState.OPEN),
                    state + " traversal must be true only for OPEN");
        }
        helper.assertTrue(GateState.GATEWARM.canTransitionTo(GateState.OPEN),
                "GATEWARM must reach OPEN");
        helper.assertTrue(!GateState.IDLE.canTransitionTo(GateState.OPEN),
                "IDLE -> OPEN must be illegal");

        boolean threw = false;
        try {
            GateState.IDLE.transitionTo(GateState.OPEN);
        } catch (IllegalStateException expected) {
            threw = true;
        }
        helper.assertTrue(threw, "illegal transition must throw IllegalStateException");
        helper.assertTrue(GateState.DIALING.transitionTo(GateState.GATEWARM) == GateState.GATEWARM,
                "legal transition guard must return the target state");
        helper.succeed();
    }

    private static void assertAddressShape(GameTestHelper helper, RuneAddress address, String label) {
        helper.assertTrue(address.rune(RuneAddress.LENGTH - 1) == RuneAddress.POINT_OF_ORIGIN,
                label + " must end with Point of Origin 0");
        boolean[] seen = new boolean[RuneAddress.MAX_RUNE + 1];
        for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
            int rune = address.rune(i);
            helper.assertTrue(rune >= 1 && rune <= RuneAddress.MAX_RUNE,
                    label + " rune " + i + " must be in 1..36");
            helper.assertTrue(!seen[rune], label + " runes must be distinct");
            seen[rune] = true;
        }
    }
}
