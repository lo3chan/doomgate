package io.github.lo3chan.doomgate.stargate;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Server-side, value-based gate registry logic (SPEC §6.3/§6.4/§7/§8).
 *
 * <p>Deliberately carries <b>zero block-entity imports</b>: callers (Wave 4c lifecycle /
 * detector) pass plain values — {@link RuneAddress} (canonical string adapter in
 * {@link GateAddressing}), {@link ResourceKey}&lt;{@link Level}&gt;, {@link BlockPos} center
 * block, and horizontal {@link Direction} facing. State lives in {@link DoomgateSavedData}
 * (one instance per server); this manager holds no static/global maps.
 *
 * <p><b>Collision policy (SPEC §6.3/§8):</b> first registration wins.
 * <ul>
 *   <li>If the address is already registered at the <i>same</i> dimension + center block
 *       (same-spot rebuild), the existing gate id is kept; a changed facing is updated in
 *       place (and marked dirty), otherwise the existing record is returned unchanged.</li>
 *   <li>If the address is already registered at a <i>different</i> center, or another gate
 *       already occupies the same dimension + center, registration is rejected (returns
 *       empty), the first record is kept untouched, and a warning is logged.</li>
 * </ul>
 *
 * <p><b>Learning (SPEC §6.4):</b> the local-gate readout resolves via
 * {@link #lookup(RuneAddress)} (gates/addressIndex); the known-thresholds directory
 * ({@link #learnAddress}, {@link #knownAddresses}, {@link #isAddressKnown}) is the global
 * persisted set used by both successful-connection auto-record and proximity auto-learn.
 *
 * <p><b>Threading:</b> server thread only. All Minecraft world/SavedData logic and DHD
 * packets are server-authoritative and run on the server thread, so no locks are taken;
 * calls off the server thread log a warning (defensive signal only, no mutation guard).
 */
public final class ConnectionManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private final MinecraftServer server;
    private final DoomgateSavedData data;

    public ConnectionManager(MinecraftServer server) {
        this.server = Objects.requireNonNull(server, "server");
        this.data = DoomgateSavedData.get(server);
    }

    /** Backing per-server SavedData instance (same object as {@link DoomgateSavedData#get}). */
    public DoomgateSavedData data() {
        return data;
    }

    /** Server game time (ticks) used for {@code registeredAtGameTime} (SPEC §7: game time only). */
    private long gameTime() {
        return server.overworld().getGameTime();
    }

    private void warnIfOffThread(String method) {
        if (!server.isSameThread()) {
            LOGGER.warn("ConnectionManager.{} called off the server thread; registry is server-thread only",
                    method);
        }
    }

    // ------------------------------------------------------------------
    // Registry
    // ------------------------------------------------------------------

    /**
     * Registers a gate at {@code centerBlock} with the deterministic address for its
     * dimension/center. Value-based: no block entity is touched.
     *
     * @return the registered (new or same-spot refreshed) record, or empty if rejected by the
     *         collision policy (existing first gate preserved)
     */
    public Optional<GateRecord> registerGate(
            RuneAddress address,
            ResourceKey<Level> dimension,
            BlockPos centerBlock,
            Direction facing) {
        warnIfOffThread("registerGate");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(centerBlock, "centerBlock");
        Objects.requireNonNull(facing, "facing");
        if (!facing.getAxis().isHorizontal()) {
            LOGGER.warn("Rejecting Doomgate gate {} at {} {}: facing {} is not horizontal",
                    address, dimension.location(), centerBlock, facing);
            return Optional.empty();
        }
        BlockPos center = centerBlock.immutable();

        Optional<GateRecord> existing = data.findGate(address);
        if (existing.isPresent()) {
            GateRecord first = existing.get();
            if (first.dimension().equals(dimension) && first.centerBlock().equals(center)) {
                // Same-spot rebuild: keep gate id, refresh facing if it changed.
                if (first.facing() == facing) {
                    return Optional.of(first);
                }
                GateRecord refreshed = new GateRecord(
                        first.id(), first.dimension(), first.centerBlock(), facing,
                        first.address(), first.registeredAtGameTime());
                if (!data.putGate(refreshed)) {
                    return Optional.empty();
                }
                return Optional.of(refreshed);
            }
            LOGGER.warn("Rejecting Doomgate gate registration for address {} at {} {}: "
                            + "address already registered to gate {} at {} {} (keeping first)",
                    address, dimension.location(), center,
                    first.id(), first.dimension().location(), first.centerBlock());
            return Optional.empty();
        }

        Optional<GateRecord> centerOwner = data.findGateAt(dimension, center);
        if (centerOwner.isPresent()) {
            GateRecord first = centerOwner.get();
            LOGGER.warn("Rejecting Doomgate gate registration for address {} at {} {}: "
                            + "center already registered to gate {} address {} (keeping first)",
                    address, dimension.location(), center,
                    first.id(), first.canonicalAddress());
            return Optional.empty();
        }

        GateRecord record = new GateRecord(
                UUID.randomUUID(), dimension, center, facing, address, gameTime());
        if (!data.putGate(record)) {
            LOGGER.warn("Rejecting Doomgate gate registration for address {}: registry collision", address);
            return Optional.empty();
        }
        return Optional.of(record);
    }

    /** String overload of {@link #registerGate(RuneAddress, ResourceKey, BlockPos, Direction)}. */
    public Optional<GateRecord> registerGate(
            String canonicalAddress,
            ResourceKey<Level> dimension,
            BlockPos centerBlock,
            Direction facing) {
        Optional<RuneAddress> parsed = GateAddressing.parseCanonical(canonicalAddress);
        if (parsed.isEmpty()) {
            LOGGER.warn("Rejecting Doomgate gate registration: malformed address '{}'", canonicalAddress);
            return Optional.empty();
        }
        return registerGate(parsed.get(), dimension, centerBlock, facing);
    }

    /**
     * Unregisters a gate by address. Removes its {@code GateRecord}, addressIndex entry, and
     * any active ConnectionRecord + runtime cooldown reference (SPEC §8). Returns the removed
     * record if present.
     */
    public Optional<GateRecord> unregisterGate(RuneAddress address) {
        warnIfOffThread("unregisterGate");
        return data.removeGate(address);
    }

    /** String overload of {@link #unregisterGate(RuneAddress)}. */
    public Optional<GateRecord> unregisterGate(String canonicalAddress) {
        warnIfOffThread("unregisterGate");
        return data.removeGate(canonicalAddress);
    }

    /** Looks up the registered gate for an address (canonical gate lookup). */
    public Optional<GateRecord> lookup(RuneAddress address) {
        return data.findGate(address);
    }

    /** String overload of {@link #lookup(RuneAddress)}; malformed strings return empty. */
    public Optional<GateRecord> lookup(String canonicalAddress) {
        return data.findGate(canonicalAddress);
    }

    /** Looks up the gate at an exact dimension/center (used for center collision checks). */
    public Optional<GateRecord> lookupAt(ResourceKey<Level> dimension, BlockPos centerBlock) {
        return data.findGateAt(dimension, centerBlock);
    }

    /** Unmodifiable snapshot of all registered gates. */
    public Collection<GateRecord> allGates() {
        return data.gates();
    }

    // ------------------------------------------------------------------
    // Directory / learning (§6.4)
    // ------------------------------------------------------------------

    /** Commits an address to the per-world known-thresholds directory; true iff newly added. */
    public boolean learnAddress(RuneAddress address) {
        warnIfOffThread("learnAddress");
        return data.learnAddress(address);
    }

    /** String overload of {@link #learnAddress(RuneAddress)}; invalid strings rejected. */
    public boolean learnAddress(String canonicalAddress) {
        warnIfOffThread("learnAddress");
        return data.learnAddress(canonicalAddress);
    }

    /** Removes an address from the known-thresholds directory; true iff it was present. */
    public boolean forgetAddress(String canonicalAddress) {
        warnIfOffThread("forgetAddress");
        return data.forgetAddress(canonicalAddress);
    }

    /** Unmodifiable snapshot of canonical known address strings. */
    public Set<String> knownAddresses() {
        return data.knownAddresses();
    }

    /** {@code true} iff {@code address} is in the known-thresholds directory. */
    public boolean isAddressKnown(RuneAddress address) {
        return data.isAddressKnown(address);
    }

    /** String overload of {@link #isAddressKnown(RuneAddress)}. */
    public boolean isAddressKnown(String canonicalAddress) {
        return data.isAddressKnown(canonicalAddress);
    }
}
