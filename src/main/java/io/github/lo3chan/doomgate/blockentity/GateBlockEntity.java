package io.github.lo3chan.doomgate.blockentity;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.init.ModBlockEntities;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/**
 * Master gate block entity (Wave 4c lifecycle integration, SPEC §6.4/§7/§8).
 *
 * <p>Every {@code gate_block} cell carries one of these (the sealed BE type is bound to
 * {@code GateBlock}), but only the master cell {@code (0,-5)} is authoritative: the detector
 * writes {@code formed}/{@code facing}/{@code center} there, and only that instance ever
 * registers an address, changes state, or syncs to clients. Dormant per-cell instances stay
 * {@code formed=false} forever and their ticker short-circuits.
 *
 * <p><b>Registry wiring:</b> {@link #onFormed(ServerLevel, BlockPos, Direction)} derives the
 * deterministic address via {@link GateAddressing#addressFor} (dimension +
 * {@code centerBlock} from this BE) and registers it through
 * {@link ConnectionManager#registerGate}; {@link #onInvalidated(ServerLevel)} unregisters it
 * (which also removes its persisted connection record) and notifies the peer BE. Peer BE
 * lookup is done from this side (record dimension/center -&gt; master cell -&gt; BE), because
 * Wave-4b {@code ConnectionManager} is value-based and exposes no BE callbacks. Connection
 * records are created/removed through {@code ConnectionManager.data()} (the Wave-4b
 * {@code DoomgateSavedData} API): there is no connection API on the manager itself.
 *
 * <p><b>§7 sequence choices where SPEC §7 leaves initiation ownership open:</b>
 * <ul>
 *   <li>The <b>initiator</b> owns validation and record creation:
 *       {@link #tryBeginDial(String)} / {@link #beginDial(String)} (the two names are the same
 *       path; Wave 5 should call {@code tryBeginDial}) validate formed/IDLE/registered/peer/
 *       busy/interdimensional, create the persisted {@code ConnectionRecord} (openedAt =
 *       dial tick + 1 DIALING tick + {@link GateState#KAWOOSH_TICKS}, expiresAt = openedAt +
 *       {@code connectionDurationSeconds*20}), then set <b>both</b> ends to {@link GateState#DIALING}
 *       with mirrored dialed/connId/bridgeMode/openUntil fields. {@code dialSource} marks the
 *       initiator. The rune-buffer phase of §7 is compressed: the Wave-5 Dialer collects the
 *       7 runes and calls this once the 7th rune + Dial is accepted, so BE-side DIALING is a
 *       one-tick "seeking" state before the ticker moves both ends to GATEWARM together.</li>
 *   <li><b>Each end ticks itself:</b> DIALING -&gt; GATEWARM on the next server tick of each BE,
 *       GATEWARM -&gt; OPEN after {@link GateState#KAWOOSH_TICKS} ticks via
 *       {@link #completeKawoosh(long)} (which also auto-records both addresses in the known
 *       directory, §7 OPEN row), OPEN -&gt; CLOSING at {@code openUntilGameTime} or on
 *       {@link #closeGate(String)} from either end, CLOSING -&gt; IDLE after
 *       {@link GateState#COLLAPSE_TICKS} ticks. Aborting a DIALING gate goes straight to IDLE
 *       (buffer cleared, §7 DIALING row); GATEWARM/OPEN aborts go through CLOSING.</li>
 *   <li>{@code bridgeMode} is chosen at dial time (immutable for the connection, §7 GATEWARM):
 *       {@link BridgeMode#IP} iff the Immersive Portals mod is loaded and
 *       {@code ipBridgeEnabled} is set, else {@link BridgeMode#FALLBACK}. No IP classes are
 *       referenced; Wave 7 hooks portal creation at GATEWARM-&gt;OPEN, Wave 6 hooks travel at OPEN.</li>
 * </ul>
 *
 * <p><b>Persistence choices:</b> {@code openUntilGameTime}, {@code connectionId},
 * {@code dialSource} and {@code stateSinceGameTime} are persisted, mirroring the Wave-4b
 * persisted {@code ConnectionRecord} shape (persisted {@code expiresAtGameTime}, never
 * auto-reopened). Consistent consequence: BE state is persisted too — startup reconciliation
 * that discards persisted connections (SPEC §7/§8) must also reset loaded OPEN/GATEWARM BEs;
 * that hook is a Wave-5/7 TODO, not done here. Wave-3 NBT keys ({@code Formed}, {@code Facing},
 * {@code Center}, {@code FormedTick}) are unchanged; new keys are additive and absent keys load
 * as defaults (state INVALID, no addresses).
 *
 * <p><b>Client sync:</b> the update tag is the full persisted tag (small); the master BE sends
 * it via {@code sendBlockUpdated(UPDATE_CLIENTS)} on every state/address/formed change (server
 * only). Dormant BEs never change fields, so they never initiate sync.
 */
public class GateBlockEntity extends BlockEntity {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Default connection duration used only if the server config is not loaded yet (mirrors DoomgateConfig default 300s). */
    private static final long FALLBACK_DURATION_SECONDS = 300L;

    // ---- Wave-3 fields (keys unchanged for save compat) ----
    private boolean formed;
    private Direction facing = Direction.NORTH;
    private BlockPos center;
    private long formedTick;

    // ---- Wave-4c lifecycle fields ----
    private GateState state = GateState.INVALID;
    @Nullable private String ownAddress;
    @Nullable private String dialedAddress;
    private long openUntilGameTime;
    private BridgeMode bridgeMode = BridgeMode.FALLBACK;
    @Nullable private UUID connectionId;
    private boolean dialSource;
    private long stateSinceGameTime;

    public GateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GATE_BLOCK_ENTITY, pos, state);
        this.center = pos;
    }

    // ------------------------------------------------------------------
    // Getters (Wave-5/6 API)
    // ------------------------------------------------------------------

    public boolean isFormed() {
        return formed;
    }

    public Direction getFacing() {
        return facing;
    }

    public BlockPos getCenter() {
        return center;
    }

    public long getFormedTick() {
        return formedTick;
    }

    /** Current §7 lifecycle state of this (master) gate. Dormant BEs report {@link GateState#INVALID}. */
    public GateState getState() {
        return state;
    }

    /** This gate's own canonical address, or null when unformed/unregistered. */
    @Nullable
    public String getOwnAddress() {
        return ownAddress;
    }

    /** Peer canonical address of the current/pending connection, or null when not connected/dialing. */
    @Nullable
    public String getDialedAddress() {
        return dialedAddress;
    }

    /** True iff the threshold is traversable right now (state OPEN, SPEC §7). */
    public boolean isOpen() {
        return state == GateState.OPEN;
    }

    /** Bridge chosen for the current connection (FALLBACK when none); immutable while connected. */
    public BridgeMode getBridgeMode() {
        return bridgeMode;
    }

    /** Game time at which an OPEN connection auto-closes; 0 when no connection is scheduled. */
    public long getOpenUntilGameTime() {
        return openUntilGameTime;
    }

    /** Persisted connection UUID (§8 ConnectionRecord key), or null when not connected/dialing. */
    @Nullable
    public UUID getConnectionId() {
        return connectionId;
    }

    // ------------------------------------------------------------------
    // Formation lifecycle (detector hooks)
    // ------------------------------------------------------------------

    /** Marks this master BE as belonging to a valid, complete ring centered at {@code center}. Field-only; see {@link #onFormed}. */
    public void markFormed(BlockPos center, Direction facing, long gameTime) {
        boolean changed = !this.formed || !this.center.equals(center) || this.facing != facing;
        this.formed = true;
        this.center = center.immutable();
        this.facing = facing;
        this.formedTick = gameTime;
        if (changed) {
            setChanged();
        }
    }

    /** Clears the formed flag (ring invalid / broken). Field-only; the detector failure path uses {@link #onInvalidated}. */
    public void markUnformed() {
        if (this.formed) {
            this.formed = false;
            this.formedTick = 0L;
            if (this.state != GateState.INVALID) {
                this.state = GateState.INVALID;
            }
            setChanged();
        }
    }

    /**
     * Formation hook (detector success): marks formed, derives the deterministic address from
     * this BE's dimension/center, registers it with the {@link ConnectionManager}, stores
     * {@code ownAddress}, and moves INVALID -&gt; IDLE. Re-detection of an already-formed ring
     * (neighbor ticks) is idempotent and never resets an in-flight connection state.
     *
     * @return true iff formed/facing/center/ownAddress/state changed (client sync was sent)
     */
    public boolean onFormed(ServerLevel level, BlockPos center, Direction facing) {
        boolean wasFormed = this.formed;
        Direction wasFacing = this.facing;
        BlockPos wasCenter = this.center;
        String wasOwn = this.ownAddress;
        GateState wasState = this.state;

        markFormed(center, facing, level.getGameTime());

        ConnectionManager manager = manager(level);
        if (manager != null) {
            RuneAddress address = GateAddressing.addressFor(level.dimension(), this.center);
            String canonical = address.toString();
            // Center moved without an intervening invalidate (defensive): drop the stale registration first.
            if (this.ownAddress != null && !this.ownAddress.equals(canonical)) {
                manager.unregisterGate(this.ownAddress);
                clearConnectionFields();
                this.ownAddress = null;
                if (this.state != GateState.INVALID) {
                    transitionTo(GateState.INVALID, level.getGameTime());
                }
            }
            Optional<GateRecord> registered = manager.registerGate(address, level.dimension(), this.center, this.facing);
            if (registered.isPresent()) {
                this.ownAddress = canonical;
                if (this.state == GateState.INVALID) {
                    transitionTo(GateState.IDLE, level.getGameTime());
                }
            } else {
                // Collision policy (first registration wins): stay formed physically but unregistered.
                LOGGER.warn("Doomgate gate at {} keeps no registration for colliding address {}; staying INVALID",
                        this.center, canonical);
                this.ownAddress = null;
            }
        }

        boolean changed = this.formed != wasFormed || this.facing != wasFacing
                || !this.center.equals(wasCenter)
                || !java.util.Objects.equals(this.ownAddress, wasOwn) || this.state != wasState;
        if (changed) {
            syncToClients();
        }
        return changed;
    }

    /** Formation hook for an already-{@link #markFormed marked} BE; delegates to {@link #onFormed(ServerLevel, BlockPos, Direction)}. */
    public boolean onFormed(ServerLevel level) {
        return onFormed(level, this.center, this.facing);
    }

    /**
     * Invalidation hook (detector failure path): notifies the peer BE (if any) to close/abort,
     * unregisters this gate (removing its persisted connection record), and resets this BE to
     * INVALID/unformed with all connection fields cleared.
     *
     * @return true iff this BE was formed/registered/connected and changed (client sync was sent)
     */
    public boolean onInvalidated(ServerLevel level) {
        if (!this.formed && this.ownAddress == null && this.dialedAddress == null
                && this.state == GateState.INVALID) {
            return false; // dormant per-cell BE or already invalidated: no registry/sync work
        }
        long now = level.getGameTime();
        ConnectionManager manager = manager(level);

        // Capture the peer record BEFORE unregistering (unregister removes the connection record).
        GateRecord peerRecord = null;
        if (manager != null) {
            if (this.ownAddress != null) {
                Optional<GateRecord> ownRecord = manager.lookup(this.ownAddress);
                if (ownRecord.isPresent()) {
                    Optional<ConnectionRecord> connection =
                            manager.data().findConnectionForGate(ownRecord.get().id());
                    if (connection.isPresent()) {
                        UUID peerId = connection.get().srcGateId().equals(ownRecord.get().id())
                                ? connection.get().dstGateId() : connection.get().srcGateId();
                        peerRecord = manager.data().findGateById(peerId).orElse(null);
                    }
                }
            }
            if (peerRecord == null && this.dialedAddress != null) {
                peerRecord = manager.lookup(this.dialedAddress).orElse(null);
            }
        }

        GateBlockEntity peer = findMasterBE(level, peerRecord);
        if (peer != null && peer != this) {
            peer.applyRemoteClose(now);
        }

        if (manager != null && this.ownAddress != null) {
            manager.unregisterGate(this.ownAddress);
        }

        this.formed = false;
        this.formedTick = 0L;
        this.ownAddress = null;
        clearConnectionFields();
        transitionTo(GateState.INVALID, now); // legal from every state (§7 teardown)
        syncToClients();
        return true;
    }

    // ------------------------------------------------------------------
    // Dial / close API (Wave-5 Dialer entry points; no IP/teleport calls here)
    // ------------------------------------------------------------------

    /**
     * Validates and begins a one-shot dial to {@code canonicalAddress} (§7 IDLE -&gt; DIALING on
     * both ends; the ticker then advances GATEWARM -&gt; OPEN). Returns false without any state
     * change when: not server-side, not formed/registered, not IDLE, address malformed, target
     * is this gate, target unknown/unregistered, target BE offline/unformed/busy, either gate
     * already has an active connection, or interdimensional dialing is config-forbidden.
     */
    public boolean tryBeginDial(@Nullable String canonicalAddress) {
        if (!(this.level instanceof ServerLevel level) || canonicalAddress == null) {
            return false;
        }
        if (!this.formed) {
            return false;
        }
        if (this.ownAddress == null) {
            onFormed(level); // heal Wave-3-format migrated BEs that were formed before registration existed
        }
        if (this.ownAddress == null || this.state != GateState.IDLE) {
            return false;
        }
        Optional<RuneAddress> parsed = GateAddressing.parseCanonical(canonicalAddress);
        if (parsed.isEmpty()) {
            return false;
        }
        String targetCanonical = parsed.get().toString();
        if (targetCanonical.equals(this.ownAddress)) {
            return false;
        }
        ConnectionManager manager = manager(level);
        if (manager == null) {
            return false;
        }
        Optional<GateRecord> ownRecord = manager.lookup(this.ownAddress);
        Optional<GateRecord> targetRecord = manager.lookup(parsed.get());
        if (ownRecord.isEmpty() || targetRecord.isEmpty()) {
            return false;
        }
        if (targetRecord.get().id().equals(ownRecord.get().id())) {
            return false;
        }
        if (!targetRecord.get().dimension().equals(level.dimension())
                && !queryBoolean(DoomgateConfig.ALLOW_INTERDIMENSIONAL, true)) {
            return false;
        }
        if (manager.data().findConnectionForGate(ownRecord.get().id()).isPresent()
                || manager.data().findConnectionForGate(targetRecord.get().id()).isPresent()) {
            return false;
        }
        GateBlockEntity peer = findMasterBE(level, targetRecord.get());
        if (peer == null || peer == this || !peer.formed || peer.ownAddress == null
                || peer.state != GateState.IDLE) {
            return false; // offline (chunk/BE unavailable), unregistered, or busy destination (§6.4)
        }

        long now = level.getGameTime();
        BridgeMode mode = chooseBridgeMode();
        UUID connId = UUID.randomUUID();
        long openedAt = now + 1 + GateState.KAWOOSH_TICKS; // one DIALING tick, then the kawoosh (§7)
        long expiresAt = openedAt + connectionDurationTicks();
        ConnectionRecord record = new ConnectionRecord(
                connId, ownRecord.get().id(), targetRecord.get().id(), mode, openedAt, expiresAt);
        if (!manager.data().addConnection(record)) {
            return false;
        }

        this.dialedAddress = targetCanonical;
        this.connectionId = connId;
        this.dialSource = true;
        this.bridgeMode = mode;
        this.openUntilGameTime = expiresAt;
        transitionTo(GateState.DIALING, now);
        syncToClients();

        peer.dialedAddress = this.ownAddress;
        peer.connectionId = connId;
        peer.dialSource = false;
        peer.bridgeMode = mode;
        peer.openUntilGameTime = expiresAt;
        peer.transitionTo(GateState.DIALING, now);
        peer.syncToClients();

        debugLog("dial begun {} -> {} (conn {}, bridge {})", this.ownAddress, targetCanonical, connId, mode);
        return true;
    }

    /** {@link RuneAddress} overload of {@link #tryBeginDial(String)}. */
    public boolean tryBeginDial(@Nullable RuneAddress address) {
        return address != null && tryBeginDial(address.toString());
    }

    /**
     * Task-named core initiation entry: identical validation/state path to
     * {@link #tryBeginDial(String)} (both ends enter DIALING; GATEWARM/OPEN follow on the ticker).
     * Wave 5 should prefer {@code tryBeginDial}.
     */
    public boolean beginDial(@Nullable String canonicalAddress) {
        return tryBeginDial(canonicalAddress);
    }

    /** {@link RuneAddress} overload of {@link #beginDial(String)}. */
    public boolean beginDial(@Nullable RuneAddress address) {
        return address != null && tryBeginDial(address.toString());
    }

    /**
     * Closes this gate's connection from either end (§7: DIALING abort -&gt; IDLE; GATEWARM/OPEN
     * -&gt; CLOSING on both ends, connection record removed synchronously at transition start).
     * The peer BE is notified via record lookup. Returns false when there is nothing to close.
     */
    public boolean closeGate(@Nullable String reason) {
        if (!(this.level instanceof ServerLevel level) || !this.formed) {
            return false;
        }
        long now = level.getGameTime();
        String why = reason == null || reason.isBlank() ? "closed" : reason;
        ConnectionManager manager = manager(level);

        if (this.state == GateState.DIALING) {
            GateRecord peerRecord = manager != null && this.dialedAddress != null
                    ? manager.lookup(this.dialedAddress).orElse(null) : null;
            removeConnectionRecord(manager);
            clearConnectionFields();
            transitionTo(GateState.IDLE, now);
            syncToClients();
            GateBlockEntity peer = findMasterBE(level, peerRecord);
            if (peer != null && peer != this) {
                peer.applyRemoteClose(now);
            }
            debugLog("dial aborted at {} ({})", this.ownAddress, why);
            return true;
        }
        if (this.state == GateState.GATEWARM || this.state == GateState.OPEN) {
            GateRecord peerRecord = manager != null && this.dialedAddress != null
                    ? manager.lookup(this.dialedAddress).orElse(null) : null;
            removeConnectionRecord(manager); // §7 CLOSING: teardown removed portals synchronously (Wave-7 hook)
            transitionTo(GateState.CLOSING, now);
            syncToClients();
            GateBlockEntity peer = findMasterBE(level, peerRecord);
            if (peer != null && peer != this) {
                peer.applyRemoteClose(now);
            }
            debugLog("gate closing at {} -> {} ({})", this.ownAddress, this.dialedAddress, why);
            return true;
        }
        return false;
    }

    /** {@link #closeGate(String)} with reason {@code "closed"}. */
    public boolean closeGate() {
        return closeGate("closed");
    }

    /**
     * Extends the OPEN connection by {@code ticks} (SPEC §7/§12 Extend +60s), capped so the
     * total connection lifetime from {@code openedAtGameTime} never exceeds 600s. Updates this
     * BE's {@code openUntilGameTime}, the persisted {@code ConnectionRecord.expiresAtGameTime}
     * (remove/re-add through the existing public SavedData API), and the loaded peer BE expiry
     * so both ends stay consistent. Returns false unless formed, OPEN, and actually extended.
     */
    public boolean extendOpenTime(long ticks) {
        if (!(this.level instanceof ServerLevel level) || !this.formed || this.state != GateState.OPEN
                || ticks <= 0 || this.openUntilGameTime <= 0) {
            return false;
        }
        long now = level.getGameTime();
        ConnectionManager manager = manager(level);
        Optional<ConnectionRecord> existingRecord = manager != null && this.connectionId != null
                ? manager.data().findConnection(this.connectionId) : Optional.empty();
        long maxLifetimeTicks = 600L * 20L;
        long cap = existingRecord.isPresent()
                ? existingRecord.get().openedAtGameTime() + maxLifetimeTicks
                : now + maxLifetimeTicks;
        long extended = Math.min(this.openUntilGameTime + ticks, cap);
        if (extended <= this.openUntilGameTime) {
            return false;
        }
        if (existingRecord.isPresent()) {
            ConnectionRecord old = existingRecord.get();
            ConnectionRecord updated = new ConnectionRecord(old.connId(), old.srcGateId(), old.dstGateId(),
                    old.bridgeMode(), old.openedAtGameTime(), extended);
            manager.data().removeConnection(old.connId());
            if (!manager.data().addConnection(updated)) {
                manager.data().addConnection(old); // preserve the active record on unexpected failure
                return false;
            }
        }
        this.openUntilGameTime = extended;
        syncToClients();
        if (manager != null && this.dialedAddress != null) {
            GateRecord peerRecord = manager.lookup(this.dialedAddress).orElse(null);
            GateBlockEntity peer = findMasterBE(level, peerRecord);
            if (peer != null && peer != this
                    && (peer.state == GateState.OPEN || peer.state == GateState.GATEWARM)) {
                peer.openUntilGameTime = extended;
                peer.syncToClients();
            }
        }
        debugLog("gate extended at {} to {} (+{} ticks, cap 600s lifetime)",
                this.ownAddress, extended, ticks);
        return true;
    }

    /**
     * GATEWARM -&gt; OPEN transition (§7 combined with {@link GateState#KAWOOSH_TICKS}), called by
     * the ticker when the kawoosh timer expires on this end. Idempotent: the initiator re-adds
     * its connection record only if it is missing (healing), and both ends auto-record the peer
     * address in the known-thresholds directory.
     */
    public boolean completeKawoosh(long gameTime) {
        if (this.state != GateState.GATEWARM || !this.formed) {
            return false;
        }
        long warmStartedAt = this.stateSinceGameTime;
        transitionTo(GateState.OPEN, gameTime);
        syncToClients();

        if (this.level instanceof ServerLevel level) {
            ConnectionManager manager = manager(level);
            if (manager != null) {
                if (this.dialSource && this.connectionId != null && this.ownAddress != null
                        && this.dialedAddress != null
                        && manager.data().findConnection(this.connectionId).isEmpty()) {
                    Optional<GateRecord> own = manager.lookup(this.ownAddress);
                    Optional<GateRecord> peer = manager.lookup(this.dialedAddress);
                    if (own.isPresent() && peer.isPresent() && this.openUntilGameTime > 0) {
                        manager.data().addConnection(new ConnectionRecord(
                                this.connectionId, own.get().id(), peer.get().id(), this.bridgeMode,
                                warmStartedAt + GateState.KAWOOSH_TICKS, this.openUntilGameTime));
                    }
                }
                if (this.ownAddress != null) {
                    manager.learnAddress(this.ownAddress);
                }
                if (this.dialedAddress != null) {
                    manager.learnAddress(this.dialedAddress);
                }
            }
        }
        debugLog("gate open {} <-> {} until {} (bridge {})",
                this.ownAddress, this.dialedAddress, this.openUntilGameTime, this.bridgeMode);
        return true;
    }

    /** {@link #completeKawoosh(long)} at the current level game time. */
    public boolean completeKawoosh() {
        return this.level instanceof ServerLevel level && completeKawoosh(level.getGameTime());
    }

    // ------------------------------------------------------------------
    // Server ticker (registered by GateBlock.getTicker; master BE only acts)
    // ------------------------------------------------------------------

    /** Standard ticker entry: dormant/unformed BEs return immediately. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, GateBlockEntity be) {
        be.tickServer(level.getGameTime());
    }

    /**
     * One server tick of the §7 state machine at {@code gameTime} (all timers are game time).
     * Public so GameTests/Wave-5 code can drive it directly with an advancing clock.
     */
    public void tickServer(long gameTime) {
        if (this.level == null || this.level.isClientSide() || !this.formed) {
            return;
        }
        switch (this.state) {
            case DIALING -> {
                if (this.dialedAddress != null && this.connectionId != null) {
                    // One-shot dial: both ends enter GATEWARM together on their next tick (§7).
                    transitionTo(GateState.GATEWARM, gameTime);
                    syncToClients();
                } else if (gameTime - this.stateSinceGameTime >= GateState.DIAL_TIMEOUT_TICKS) {
                    clearConnectionFields();
                    transitionTo(GateState.IDLE, gameTime);
                    syncToClients();
                }
            }
            case GATEWARM -> {
                if (gameTime - this.stateSinceGameTime >= GateState.KAWOOSH_TICKS) {
                    completeKawoosh(gameTime);
                }
            }
            case OPEN -> {
                if (this.openUntilGameTime > 0 && gameTime >= this.openUntilGameTime) {
                    closeGate("timeout");
                }
            }
            case CLOSING -> {
                if (gameTime - this.stateSinceGameTime >= GateState.COLLAPSE_TICKS) {
                    clearConnectionFields();
                    transitionTo(GateState.IDLE, gameTime);
                    syncToClients();
                }
            }
            default -> {
                // INVALID / IDLE: nothing scheduled.
            }
        }
    }

    // ------------------------------------------------------------------
    // Client sync (BE update tag/packet; master only ever sends changes)
    // ------------------------------------------------------------------

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
    }

    /** setChanged + client update via sendBlockUpdated; server-side only, master changes only. */
    private void syncToClients() {
        setChanged();
        if (this.level instanceof ServerLevel serverLevel) {
            BlockState blockState = getBlockState();
            serverLevel.sendBlockUpdated(this.worldPosition, blockState, blockState, Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------
    // Persistence (Wave-3 keys unchanged; Wave-4c keys additive)
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Formed", formed);
        tag.putString("Facing", facing.getName());
        tag.putLong("Center", center.asLong());
        tag.putLong("FormedTick", formedTick);
        tag.putString("GateState", state.name());
        if (ownAddress != null) {
            tag.putString("OwnAddress", ownAddress);
        }
        if (dialedAddress != null) {
            tag.putString("DialedAddress", dialedAddress);
        }
        // Persisted (not runtime-only) to mirror the persisted ConnectionRecord.expiresAtGameTime (§8).
        tag.putLong("OpenUntil", openUntilGameTime);
        tag.putString("BridgeMode", bridgeMode.name());
        if (connectionId != null) {
            tag.putUUID("ConnectionId", connectionId);
        }
        tag.putBoolean("DialSource", dialSource);
        tag.putLong("StateSince", stateSinceGameTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.formed = tag.getBoolean("Formed");
        Direction loadedFacing = Direction.byName(tag.getString("Facing"));
        this.facing = loadedFacing != null && loadedFacing.getAxis().isHorizontal() ? loadedFacing : Direction.NORTH;
        this.center = tag.contains("Center", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Center")) : this.worldPosition;
        this.formedTick = tag.getLong("FormedTick");

        GateState loadedState = GateState.INVALID;
        try {
            loadedState = GateState.valueOf(tag.getString("GateState"));
        } catch (RuntimeException ignored) {
            loadedState = GateState.INVALID; // Wave-3 saves predate the key
        }
        this.state = loadedState;
        this.ownAddress = validCanonicalOrNull(tag.contains("OwnAddress", Tag.TAG_STRING) ? tag.getString("OwnAddress") : null);
        this.dialedAddress = validCanonicalOrNull(tag.contains("DialedAddress", Tag.TAG_STRING) ? tag.getString("DialedAddress") : null);
        this.openUntilGameTime = tag.getLong("OpenUntil");
        this.bridgeMode = BridgeMode.fromName(tag.getString("BridgeMode"));
        this.connectionId = tag.hasUUID("ConnectionId") ? tag.getUUID("ConnectionId") : null;
        this.dialSource = tag.getBoolean("DialSource");
        this.stateSinceGameTime = tag.getLong("StateSince");
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private void transitionTo(GateState next, long gameTime) {
        this.state = this.state.transitionTo(next); // §7 guard: illegal transitions throw (dev-visible)
        this.stateSinceGameTime = gameTime;
    }

    private void clearConnectionFields() {
        this.dialedAddress = null;
        this.connectionId = null;
        this.dialSource = false;
        this.openUntilGameTime = 0L;
        this.bridgeMode = BridgeMode.FALLBACK;
    }

    /** Peer-side close application: DIALING aborts to IDLE; GATEWARM/OPEN collapse via CLOSING (§7). */
    private void applyRemoteClose(long gameTime) {
        if (!this.formed) {
            return;
        }
        switch (this.state) {
            case DIALING -> {
                clearConnectionFields();
                transitionTo(GateState.IDLE, gameTime);
                syncToClients();
            }
            case GATEWARM, OPEN -> {
                transitionTo(GateState.CLOSING, gameTime);
                syncToClients();
            }
            default -> {
                // IDLE/CLOSING/INVALID: nothing to close.
            }
        }
    }

    private void removeConnectionRecord(@Nullable ConnectionManager manager) {
        if (manager != null && this.connectionId != null) {
            manager.data().removeConnection(this.connectionId);
        }
    }

    @Nullable
    private ConnectionManager manager(ServerLevel level) {
        MinecraftServer server = level.getServer();
        return server == null ? null : new ConnectionManager(server);
    }

    /**
     * Resolves the master BE for a registry record by dimension + center -&gt; master cell.
     * Returns null when the dimension/chunk/BE is unavailable (offline) without forcing loads.
     */
    @Nullable
    private static GateBlockEntity findMasterBE(ServerLevel fromLevel, @Nullable GateRecord record) {
        if (record == null) {
            return null;
        }
        MinecraftServer server = fromLevel.getServer();
        if (server == null) {
            return null;
        }
        ServerLevel peerLevel = server.getLevel(record.dimension());
        if (peerLevel == null) {
            return null;
        }
        BlockPos master = GateDetector.masterPos(record.centerBlock());
        if (!peerLevel.isLoaded(master)) {
            return null;
        }
        BlockEntity be = peerLevel.getBlockEntity(master);
        return be instanceof GateBlockEntity gate ? gate : null;
    }

    private static BridgeMode chooseBridgeMode() {
        boolean ipPresent = ModList.get().isLoaded("immersive_portals_core");
        if (ipPresent && queryBoolean(DoomgateConfig.IP_BRIDGE_ENABLED, true)) {
            return BridgeMode.IP;
        }
        return BridgeMode.FALLBACK;
    }

    private static long connectionDurationTicks() {
        try {
            Integer seconds = DoomgateConfig.CONNECTION_DURATION_SECONDS.get();
            if (seconds != null && seconds > 0) {
                return seconds * 20L;
            }
        } catch (RuntimeException ignored) {
            // Config not loaded yet (early construction): fall through to the documented default.
        }
        return FALLBACK_DURATION_SECONDS * 20L;
    }

    private static boolean queryBoolean(ModConfigSpec.BooleanValue value, boolean defaultValue) {
        try {
            Boolean current = value.get();
            return current != null ? current : defaultValue;
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }

    @Nullable
    private static String validCanonicalOrNull(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return GateAddressing.parseCanonical(raw).map(RuneAddress::toString).orElse(null);
    }

    private void debugLog(String format, Object... args) {
        if (queryBoolean(DoomgateConfig.DEBUG_LOGGING, false)) {
            LOGGER.debug(format, args);
        }
    }
}
