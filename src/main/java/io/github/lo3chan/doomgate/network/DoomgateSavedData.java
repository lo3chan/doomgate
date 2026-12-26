package io.github.lo3chan.doomgate.network;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * Per-server persistent Doomgate registry (SPEC §8).
 *
 * <p>SavedData id {@link #DATA_NAME} = {@code "doomgate"}, stored on the overworld's
 * {@code DimensionDataStorage} via {@link #get(MinecraftServer)}. This class contains
 * <b>no static</b> gate/portal maps; the single instance is owned by Minecraft's
 * per-server SavedData storage. Active IP bridge handles live in a future per-server
 * runtime object keyed by connection UUID (Wave 4c/7), not here.
 *
 * <p><b>Shape choices where SPEC §8 leaves the form open:</b>
 * <ul>
 *   <li>{@code gates}: {@code Map<UUID, GateRecord>} with {@code GateRecord}
 *       {id, dimension, centerBlock, facing, address ({@link RuneAddress}), registeredAtGameTime}.</li>
 *   <li>{@code addressIndex}: {@code Map<String, UUID>} canonical address -&gt; gate UUID.
 *       <b>Not persisted</b>; rebuilt from {@code gates} on load (SPEC §8 lookup invariant).</li>
 *   <li>{@code knownThresholds}: chosen as the <b>global directory</b> {@code Set<String>}
 *       of canonical address strings (SPEC §8 allows per-player map OR global). Proximity
 *       auto-learn (§6.4 secondary) and successful-connection auto-record both insert here.
 *       The "Local Gate" readout (§6.4 primary) needs no separate persisted list: it resolves
 *       through {@code gates}/{@code addressIndex}. Stored in NBT as a string list; ordering is
 *       insertion order ({@link LinkedHashSet}) for deterministic saves/tests.</li>
 *   <li>{@code connections}: {@code Map<UUID, ConnectionRecord>} keyed by connection UUID
 *       (never address string). Persisted per SPEC §8 <b>but never auto-reopened</b> on load
 *       (SPEC §7: gates persist, all connections closed cleanly on server start); startup
 *       reconciliation (Wave 4c/7) is responsible for calling {@link #removeAllConnections()}
 *       after tearing down any runtime state. Persisted fields: connId, srcGateId, dstGateId,
 *       bridgeMode (IP/FALLBACK, immutable at establish), openedAtGameTime, expiresAtGameTime.</li>
 *   <li>{@code travelCooldowns}: runtime-only {@code Map<UUID, CooldownEntry>} (entity UUID -&gt;
 *       {lastCrossGameTime, exitGateId}); explicitly <b>not persisted</b> per SPEC §8.</li>
 *   <li>NBT layout (root of the SavedData's {@code data} compound, FormatVersion 1):
 *       <pre>
 *       FormatVersion: int
 *       Gates: list of compound {
 *         Id: UUID, Address: canonical string, Dimension: "ns:path",
 *         X/Y/Z: int, Facing: direction name, RegisteredAt: long }
 *       KnownThresholds: list of canonical address strings
 *       Connections: list of compound {
 *         ConnId: UUID, SrcGateId: UUID, DstGateId: UUID,
 *         BridgeMode: "IP"|"FALLBACK", OpenedAt: long, ExpiresAt: long }
 *       </pre>
 *       Gate address is stored canonically as a string (task/§8 address-index form) and parsed
 *       back through {@link RuneAddress#parse(String)}. Dimension is the id string
 *       {@code "namespace:path"} (task requirement), converted via {@link GateAddressing}.</li>
 *   <li>Collision policy: first registration wins. {@link #putGate(GateRecord)} rejects an
 *       address already owned by a different gate UUID (and the load path applies the same
 *       keep-first rule) and never overwrites the existing gate.</li>
 * </ul>
 *
 * <p><b>Threading:</b> server thread only. Minecraft's SavedData has no internal
 * synchronization and is mutated/saved on the server thread; no locks are taken here.
 * Callers (registry, dialing, lifecycle, packets) must run on the server thread.
 */
public final class DoomgateSavedData extends SavedData {

    /** SavedData id (SPEC §8: {@code "doomgate"}), one per server on the overworld. */
    public static final String DATA_NAME = "doomgate";

    /** Current NBT layout version. */
    public static final int FORMAT_VERSION = 1;

    /** Fallback travel cooldown in ticks (SPEC §9.3: 20 ticks). */
    public static final int TRAVEL_COOLDOWN_TICKS = 20;

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final SavedData.Factory<DoomgateSavedData> FACTORY =
            new SavedData.Factory<>(DoomgateSavedData::new, DoomgateSavedData::load);

    // ------------------------------------------------------------------
    // Nested value types (SPEC §8)
    // ------------------------------------------------------------------

    /**
     * A registered gate (SPEC §8). Address is the immutable {@link RuneAddress} value
     * (canonical string is {@code address.toString()}).
     */
    public record GateRecord(
            UUID id,
            ResourceKey<Level> dimension,
            BlockPos centerBlock,
            Direction facing,
            RuneAddress address,
            long registeredAtGameTime) {

        public GateRecord {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(centerBlock, "centerBlock");
            Objects.requireNonNull(facing, "facing");
            Objects.requireNonNull(address, "address");
            if (!facing.getAxis().isHorizontal()) {
                throw new IllegalArgumentException("Gate facing must be horizontal, got " + facing);
            }
            centerBlock = centerBlock.immutable();
        }

        /** Canonical dash-separated address string (SPEC §6.1). */
        public String canonicalAddress() {
            return address.toString();
        }
    }

    /**
     * An active connection record (SPEC §8). {@code bridgeMode} is immutable at establish.
     * Persisted, but never auto-reopened after restart.
     */
    public record ConnectionRecord(
            UUID connId,
            UUID srcGateId,
            UUID dstGateId,
            BridgeMode bridgeMode,
            long openedAtGameTime,
            long expiresAtGameTime) {

        public ConnectionRecord {
            Objects.requireNonNull(connId, "connId");
            Objects.requireNonNull(srcGateId, "srcGateId");
            Objects.requireNonNull(dstGateId, "dstGateId");
            Objects.requireNonNull(bridgeMode, "bridgeMode");
        }
    }

    /** Runtime-only travel cooldown entry (SPEC §8/§9.3); never persisted. */
    public record CooldownEntry(long lastCrossGameTime, UUID exitGateId) {
        public CooldownEntry {
            Objects.requireNonNull(exitGateId, "exitGateId");
        }
    }

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------

    private final Map<UUID, GateRecord> gates = new LinkedHashMap<>();
    private final Map<String, UUID> addressIndex = new HashMap<>();
    private final Set<String> knownThresholds = new LinkedHashSet<>();
    private final Map<UUID, ConnectionRecord> connections = new LinkedHashMap<>();
    private final transient Map<UUID, CooldownEntry> travelCooldowns = new HashMap<>();

    public DoomgateSavedData() {
    }

    /** Gets (or creates and caches) the single per-server instance from the overworld storage. */
    public static DoomgateSavedData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    // ------------------------------------------------------------------
    // Gates registry
    // ------------------------------------------------------------------

    /** Looks up a gate by canonical address; empty if unknown. */
    public Optional<GateRecord> findGate(RuneAddress address) {
        if (address == null) {
            return Optional.empty();
        }
        UUID id = addressIndex.get(address.toString());
        return id == null ? Optional.empty() : Optional.ofNullable(gates.get(id));
    }

    /** String form of {@link #findGate(RuneAddress)}; malformed strings return empty. */
    public Optional<GateRecord> findGate(String canonicalAddress) {
        return GateAddressing.parseCanonical(canonicalAddress).flatMap(this::findGate);
    }

    /** Looks up a gate by its UUID. */
    public Optional<GateRecord> findGateById(UUID id) {
        return id == null ? Optional.empty() : Optional.ofNullable(gates.get(id));
    }

    /** Finds the gate at an exact dimension/center, if registered. */
    public Optional<GateRecord> findGateAt(ResourceKey<Level> dimension, BlockPos centerBlock) {
        if (dimension == null || centerBlock == null) {
            return Optional.empty();
        }
        BlockPos center = centerBlock.immutable();
        for (GateRecord record : gates.values()) {
            if (record.dimension().equals(dimension) && record.centerBlock().equals(center)) {
                return Optional.of(record);
            }
        }
        return Optional.empty();
    }

    /**
     * Inserts or updates a gate record, maintaining {@code addressIndex}. Rejects (returns
     * {@code false}, keeping the existing first-registered gate) when the record's canonical
     * address is already owned by a different gate UUID. Marks dirty on success.
     */
    public boolean putGate(GateRecord record) {
        Objects.requireNonNull(record, "record");
        if (!putGateInternal(record)) {
            LOGGER.warn("Rejecting Doomgate gate {}: address {} already registered to another gate",
                    record.id(), record.canonicalAddress());
            return false;
        }
        setDirty();
        return true;
    }

    /** Collision-checked insert/update without dirty flag (used by load and putGate). */
    private boolean putGateInternal(GateRecord record) {
        String key = record.canonicalAddress();
        UUID addressOwner = addressIndex.get(key);
        if (addressOwner != null && !addressOwner.equals(record.id())) {
            return false;
        }
        GateRecord previous = gates.get(record.id());
        if (previous != null) {
            String oldKey = previous.canonicalAddress();
            if (!oldKey.equals(key) && record.id().equals(addressIndex.get(oldKey))) {
                addressIndex.remove(oldKey);
            }
        }
        gates.put(record.id(), record);
        addressIndex.put(key, record.id());
        return true;
    }

    /**
     * Removes a gate by canonical address, its {@code addressIndex} entry, its active
     * connection record(s), and runtime cooldown references (SPEC §8 breaking-gate invariant).
     * Marks dirty only if a gate was removed.
     */
    public Optional<GateRecord> removeGate(RuneAddress address) {
        if (address == null) {
            return Optional.empty();
        }
        String key = address.toString();
        UUID id = addressIndex.get(key);
        if (id == null) {
            return Optional.empty();
        }
        GateRecord removed = gates.remove(id);
        addressIndex.remove(key);
        if (removed != null) {
            removeGateSideState(id);
            setDirty();
            return Optional.of(removed);
        }
        return Optional.empty();
    }

    /** String form of {@link #removeGate(RuneAddress)}; malformed strings return empty. */
    public Optional<GateRecord> removeGate(String canonicalAddress) {
        return GateAddressing.parseCanonical(canonicalAddress).flatMap(this::removeGate);
    }

    /** Removes a gate by UUID (same side-effect policy as {@link #removeGate(RuneAddress)}). */
    public Optional<GateRecord> removeGateById(UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        GateRecord removed = gates.get(id);
        return removed == null ? Optional.empty() : removeGate(removed.address());
    }

    private void removeGateSideState(UUID gateId) {
        connections.values().removeIf(c ->
                c.srcGateId().equals(gateId) || c.dstGateId().equals(gateId));
        travelCooldowns.values().removeIf(c -> c.exitGateId().equals(gateId));
    }

    /** Unmodifiable snapshot of all registered gates. */
    public Collection<GateRecord> gates() {
        return Collections.unmodifiableList(new ArrayList<>(gates.values()));
    }

    /** Unmodifiable snapshot of the rebuilt/persisted address index. */
    public Map<String, UUID> addressIndex() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(addressIndex));
    }

    // ------------------------------------------------------------------
    // Known thresholds directory (§6.4 learning)
    // ------------------------------------------------------------------

    /** Adds a canonical address string to the global directory; invalid strings are rejected. */
    public boolean learnAddress(String canonicalAddress) {
        Optional<RuneAddress> parsed = GateAddressing.parseCanonical(canonicalAddress);
        return parsed.isPresent() && learnAddress(parsed.get());
    }

    /** Adds a gate address to the global directory; returns true iff it was newly added. */
    public boolean learnAddress(RuneAddress address) {
        if (address == null) {
            return false;
        }
        if (!knownThresholds.add(address.toString())) {
            return false;
        }
        setDirty();
        return true;
    }

    /** Removes a learned address string; returns true iff it was present. */
    public boolean forgetAddress(String canonicalAddress) {
        Optional<RuneAddress> parsed = GateAddressing.parseCanonical(canonicalAddress);
        if (parsed.isEmpty()) {
            return false;
        }
        if (!knownThresholds.remove(parsed.get().toString())) {
            return false;
        }
        setDirty();
        return true;
    }

    /** Unmodifiable snapshot of the known-thresholds directory (canonical strings). */
    public Set<String> knownAddresses() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(knownThresholds));
    }

    /** {@code true} iff the given canonical string is a valid address present in the directory. */
    public boolean isAddressKnown(String canonicalAddress) {
        Optional<RuneAddress> parsed = GateAddressing.parseCanonical(canonicalAddress);
        return parsed.isPresent() && knownThresholds.contains(parsed.get().toString());
    }

    /** {@code true} iff the address is present in the directory. */
    public boolean isAddressKnown(RuneAddress address) {
        return address != null && knownThresholds.contains(address.toString());
    }

    // ------------------------------------------------------------------
    // Connections (§8; persisted but not auto-reopened)
    // ------------------------------------------------------------------

    /**
     * Adds an active connection record. Enforces: connId unique, src != dst, both gates
     * registered, and at most one active connection per gate (SPEC §8 invariant).
     */
    public boolean addConnection(ConnectionRecord record) {
        Objects.requireNonNull(record, "record");
        if (!addConnectionInternal(record)) {
            LOGGER.warn("Rejecting Doomgate connection {}: invariant violated ({} -> {})",
                    record.connId(), record.srcGateId(), record.dstGateId());
            return false;
        }
        setDirty();
        return true;
    }

    private boolean addConnectionInternal(ConnectionRecord record) {
        if (connections.containsKey(record.connId())) {
            return false;
        }
        if (record.srcGateId().equals(record.dstGateId())) {
            return false;
        }
        if (!gates.containsKey(record.srcGateId()) || !gates.containsKey(record.dstGateId())) {
            return false;
        }
        for (ConnectionRecord existing : connections.values()) {
            if (involvesGate(existing, record.srcGateId())
                    || involvesGate(existing, record.dstGateId())) {
                return false;
            }
        }
        connections.put(record.connId(), record);
        return true;
    }

    private static boolean involvesGate(ConnectionRecord connection, UUID gateId) {
        return connection.srcGateId().equals(gateId) || connection.dstGateId().equals(gateId);
    }

    public Optional<ConnectionRecord> findConnection(UUID connId) {
        return connId == null ? Optional.empty() : Optional.ofNullable(connections.get(connId));
    }

    /** The single active connection involving {@code gateId}, if any (SPEC §8 invariant). */
    public Optional<ConnectionRecord> findConnectionForGate(UUID gateId) {
        if (gateId == null) {
            return Optional.empty();
        }
        for (ConnectionRecord connection : connections.values()) {
            if (involvesGate(connection, gateId)) {
                return Optional.of(connection);
            }
        }
        return Optional.empty();
    }

    /** Removes one connection by connId; returns true iff it existed. */
    public boolean removeConnection(UUID connId) {
        if (connId == null || connections.remove(connId) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    /** Removes all connections involving a gate, returning the removed records. */
    public List<ConnectionRecord> removeConnectionsForGate(UUID gateId) {
        if (gateId == null) {
            return List.of();
        }
        List<ConnectionRecord> removed = new ArrayList<>();
        connections.values().removeIf(c -> {
            if (involvesGate(c, gateId)) {
                removed.add(c);
                return true;
            }
            return false;
        });
        if (!removed.isEmpty()) {
            setDirty();
        }
        return List.copyOf(removed);
    }

    /**
     * Removes all persisted connection records (startup cleanup funnel for "no connections
     * auto-reopened", SPEC §7/§8). Returns the removed records.
     */
    public List<ConnectionRecord> removeAllConnections() {
        if (connections.isEmpty()) {
            return List.of();
        }
        List<ConnectionRecord> removed = List.copyOf(connections.values());
        connections.clear();
        setDirty();
        return removed;
    }

    /** Unmodifiable snapshot of active connection records. */
    public Collection<ConnectionRecord> connections() {
        return Collections.unmodifiableList(new ArrayList<>(connections.values()));
    }

    // ------------------------------------------------------------------
    // Travel cooldowns (§8 runtime only; §9.3)
    // ------------------------------------------------------------------

    /** Records a crossing cooldown for an entity at {@code gameTime}. Never persisted. */
    public void setTravelCooldown(UUID entityId, long lastCrossGameTime, UUID exitGateId) {
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(exitGateId, "exitGateId");
        travelCooldowns.put(entityId, new CooldownEntry(lastCrossGameTime, exitGateId));
    }

    /** Returns the active cooldown entry, pruning it once {@link #TRAVEL_COOLDOWN_TICKS} elapsed. */
    public Optional<CooldownEntry> getTravelCooldown(UUID entityId, long currentGameTime) {
        if (entityId == null) {
            return Optional.empty();
        }
        CooldownEntry entry = travelCooldowns.get(entityId);
        if (entry == null) {
            return Optional.empty();
        }
        if (currentGameTime - entry.lastCrossGameTime() >= TRAVEL_COOLDOWN_TICKS) {
            travelCooldowns.remove(entityId);
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    /** Prunes all expired travel cooldowns (game-time clock). */
    public void pruneTravelCooldowns(long currentGameTime) {
        travelCooldowns.values().removeIf(
                entry -> currentGameTime - entry.lastCrossGameTime() >= TRAVEL_COOLDOWN_TICKS);
    }

    /** Clears runtime cooldowns (e.g. on server start/teardown). */
    public void clearTravelCooldowns() {
        travelCooldowns.clear();
    }

    // ------------------------------------------------------------------
    // NBT persistence (SPEC §8)
    // ------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("FormatVersion", FORMAT_VERSION);

        ListTag gatesTag = new ListTag();
        for (GateRecord record : gates.values()) {
            CompoundTag gateTag = new CompoundTag();
            gateTag.putUUID("Id", record.id());
            gateTag.putString("Address", record.canonicalAddress());
            gateTag.putString("Dimension", GateAddressing.dimensionId(record.dimension()));
            gateTag.putInt("X", record.centerBlock().getX());
            gateTag.putInt("Y", record.centerBlock().getY());
            gateTag.putInt("Z", record.centerBlock().getZ());
            gateTag.putString("Facing", record.facing().getName());
            gateTag.putLong("RegisteredAt", record.registeredAtGameTime());
            gatesTag.add(gateTag);
        }
        tag.put("Gates", gatesTag);

        ListTag knownTag = new ListTag();
        for (String address : knownThresholds) {
            knownTag.add(StringTag.valueOf(address));
        }
        tag.put("KnownThresholds", knownTag);

        ListTag connectionsTag = new ListTag();
        for (ConnectionRecord connection : connections.values()) {
            CompoundTag connectionTag = new CompoundTag();
            connectionTag.putUUID("ConnId", connection.connId());
            connectionTag.putUUID("SrcGateId", connection.srcGateId());
            connectionTag.putUUID("DstGateId", connection.dstGateId());
            connectionTag.putString("BridgeMode", connection.bridgeMode().name());
            connectionTag.putLong("OpenedAt", connection.openedAtGameTime());
            connectionTag.putLong("ExpiresAt", connection.expiresAtGameTime());
            connectionsTag.add(connectionTag);
        }
        tag.put("Connections", connectionsTag);

        return tag;
    }

    /**
     * Deserializes a fresh instance. Never marks the instance dirty. {@code addressIndex} is
     * rebuilt from {@code gates}; duplicate addresses keep the first gate (collision policy);
     * malformed entries are logged and skipped rather than failing the whole load.
     *
     * <p>Travel cooldowns are not read (runtime only). Connection records are loaded as
     * persisted per SPEC §8 but are <b>not</b> auto-reopened (SPEC §7); callers must not
     * create portals from them and should discard them during startup reconciliation.
     */
    public static DoomgateSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DoomgateSavedData data = new DoomgateSavedData();
        if (tag == null || tag.isEmpty()) {
            return data;
        }
        int version = tag.getInt("FormatVersion");
        if (version > FORMAT_VERSION) {
            LOGGER.warn("DoomgateSavedData format version {} is newer than supported {}; loading best-effort",
                    version, FORMAT_VERSION);
        }

        ListTag gatesTag = tag.getList("Gates", Tag.TAG_COMPOUND);
        for (int i = 0; i < gatesTag.size(); i++) {
            CompoundTag gateTag = gatesTag.getCompound(i);
            try {
                if (!gateTag.hasUUID("Id")
                        || !gateTag.contains("Address", Tag.TAG_STRING)
                        || !gateTag.contains("Dimension", Tag.TAG_STRING)
                        || !gateTag.contains("Facing", Tag.TAG_STRING)) {
                    LOGGER.warn("Skipping malformed DoomgateSavedData gate entry at index {}", i);
                    continue;
                }
                UUID id = gateTag.getUUID("Id");
                RuneAddress address = RuneAddress.parse(gateTag.getString("Address"));
                Optional<ResourceKey<Level>> dimension =
                        GateAddressing.dimensionFromId(gateTag.getString("Dimension"));
                if (dimension.isEmpty()) {
                    LOGGER.warn("Skipping gate {} with malformed dimension id '{}'",
                            id, gateTag.getString("Dimension"));
                    continue;
                }
                Direction facing = Direction.byName(gateTag.getString("Facing"));
                if (facing == null || !facing.getAxis().isHorizontal()) {
                    LOGGER.warn("Skipping gate {} with invalid facing '{}'",
                            id, gateTag.getString("Facing"));
                    continue;
                }
                BlockPos center = new BlockPos(
                        gateTag.getInt("X"), gateTag.getInt("Y"), gateTag.getInt("Z"));
                GateRecord record = new GateRecord(
                        id, dimension.get(), center, facing, address,
                        gateTag.getLong("RegisteredAt"));
                if (!data.putGateInternal(record)) {
                    LOGGER.warn("DoomgateSavedData load: duplicate address {} at gate {} rejected; keeping first",
                            record.canonicalAddress(), id);
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Skipping malformed DoomgateSavedData gate entry at index {}", i, e);
            }
        }

        ListTag knownTag = tag.getList("KnownThresholds", Tag.TAG_STRING);
        for (int i = 0; i < knownTag.size(); i++) {
            String raw = knownTag.getString(i);
            Optional<RuneAddress> parsed = GateAddressing.parseCanonical(raw);
            if (parsed.isEmpty()) {
                LOGGER.warn("Skipping malformed known threshold '{}'", raw);
                continue;
            }
            data.knownThresholds.add(parsed.get().toString());
        }

        ListTag connectionsTag = tag.getList("Connections", Tag.TAG_COMPOUND);
        for (int i = 0; i < connectionsTag.size(); i++) {
            CompoundTag connectionTag = connectionsTag.getCompound(i);
            try {
                if (!connectionTag.hasUUID("ConnId")
                        || !connectionTag.hasUUID("SrcGateId")
                        || !connectionTag.hasUUID("DstGateId")) {
                    LOGGER.warn("Skipping malformed DoomgateSavedData connection at index {}", i);
                    continue;
                }
                ConnectionRecord record = new ConnectionRecord(
                        connectionTag.getUUID("ConnId"),
                        connectionTag.getUUID("SrcGateId"),
                        connectionTag.getUUID("DstGateId"),
                        BridgeMode.fromName(connectionTag.getString("BridgeMode")),
                        connectionTag.getLong("OpenedAt"),
                        connectionTag.getLong("ExpiresAt"));
                if (!data.addConnectionInternal(record)) {
                    LOGGER.warn("DoomgateSavedData load: stale/invalid connection {} skipped "
                            + "(gates missing or invariant conflict)", record.connId());
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Skipping malformed DoomgateSavedData connection at index {}", i, e);
            }
        }

        data.setDirty(false);
        return data;
    }

    /**
     * Factory accessor (package-private use by future persistence helpers). The static
     * {@link #get(MinecraftServer)} is the normal way to obtain the per-server instance.
     */
    public static SavedData.Factory<DoomgateSavedData> factory() {
        return FACTORY;
    }
}
