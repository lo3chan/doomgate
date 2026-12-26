package io.github.lo3chan.doomgate.blockentity;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.dialing.DialerStatus;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.init.ModDialer;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/**
 * Doom Dialer block entity (Wave 5, SPEC §5.4/§6.4/§12).
 *
 * <p>Holds the persistent link snapshot to a Doomgate Ring ({@code linkedCenter} +
 * {@code linkedDimension} + {@code linkedGateFacing} + cached canonical address) and the
 * runtime dialer session state (entered 6+PoO rune buffer, target address, last status).
 *
 * <p><b>Persistence choice:</b> the link snapshot (and cached linked address) is saved to
 * NBT; the rune buffer / target / last status are runtime-only and are carried to clients
 * in the update tag ({@link #getUpdateTag}) so the screen renders from BE sync without a
 * separate menu data stream. A reload drops an in-progress buffer and resets the status to
 * {@link DialerStatus#OK}.
 *
 * <p>Linking (§5.4): placement auto-links the nearest unbound formed gate whose band cell
 * is within Manhattan 4 of the dialer (retried for a short window by the BE ticker so
 * placement ordering relative to ring detection does not matter); right-click/use on an
 * unlinked dialer binds the nearest unbound formed gate within Manhattan 6. "Unbound"
 * means no other loaded dialer BE in the same dimension has a link snapshot pointing at
 * that gate center. Distance is exact: minimum Manhattan distance from the dialer block
 * position to any of the 60 band cells (51 ring + 9 locksocket) computed from
 * {@link GateGeometry#BAND_OFFSETS} for the record's facing.
 *
 * <p>Proximity auto-learn (§6.4/§1.1): when placed/used and periodically while ticking
 * (every 20 ticks in the same dimension), records whose band is within Manhattan 8 of the
 * dialer (or of a player, for the walking-near-a-gate clause) are committed to the
 * per-world known-thresholds directory via {@link ConnectionManager#learnAddress(String)}.
 */
public class DoomDialerBlockEntity extends BlockEntity implements MenuProvider {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Placement auto-link retry window (ticks). */
    private static final int AUTO_LINK_RETRY_TICKS = 20;
    /** Ticks between proximity auto-learn scans while ticking. */
    private static final int PROXIMITY_SCAN_INTERVAL = 20;
    /** SPEC §5.4: placement links within Manhattan 4 of any band cell. */
    public static final int PLACE_LINK_MAX_DISTANCE = 4;
    /** SPEC §5.4: right-click binds nearest unbound gate within Manhattan 6. */
    public static final int USE_LINK_MAX_DISTANCE = 6;
    /** SPEC §6.4/§1.1: proximity auto-learn radius. */
    public static final int PROXIMITY_LEARN_DISTANCE = 8;
    /** Maximum number of known-threshold addresses synced to the screen (§12). */
    public static final int MAX_KNOWN_LIST = 20;

    // ---- persistent link snapshot ----
    @Nullable private BlockPos linkedCenter;
    @Nullable private ResourceKey<Level> linkedDimension;
    @Nullable private Direction linkedGateFacing;
    @Nullable private String linkedAddress;

    // ---- runtime dialer session (synced via update tag, not persisted) ----
    /** Indices 0..5 user-entered runes (0 = empty slot); index 6 is always PoO 0. */
    private final int[] enteredRunes = new int[RuneAddress.LENGTH];
    private int enteredCount;
    private DialerStatus lastStatus = DialerStatus.OK;
    private int statusNumber;
    @Nullable private String statusDetail;
    @Nullable private String targetAddress;
    /** Server-truncated snapshot of the known-thresholds directory for the screen (§12). */
    private final List<String> knownList = new ArrayList<>();

    // ---- runtime timeout tracking (server-only, never persisted) ----
    /** True when the player closed the current connection through this Dialer. */
    private boolean closedByUser;
    /** True once this Dialer observed its bound gate OPEN in the current connection. */
    private boolean sawOpenThisSession;
    /** Gate expiry observed while OPEN, used to distinguish timeout from early manual close. */
    private long observedOpenUntilGameTime;

    // ---- runtime linking bookkeeping ----
    private int autoLinkTicks;
    private int proximityCounter;

    // ---- runtime redstone edge tracking (server-only, never persisted) ----
    /** Last observed redstone power state; unpowered -> powered closes the bound gate (§12). */
    private boolean redstonePowered;

    public DoomDialerBlockEntity(BlockPos pos, BlockState state) {
        super(ModDialer.DHD_BLOCK_ENTITY, pos, state);
    }

    // ------------------------------------------------------------------
    // MenuProvider (server opens DoomDialerMenu; pos travels as extra data)
    // ------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.doomgate.dialer.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new io.github.lo3chan.doomgate.menu.DoomDialerMenu(containerId, playerInventory, worldPosition);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    // ------------------------------------------------------------------
    // Link snapshot accessors
    // ------------------------------------------------------------------

    public boolean isLinked() {
        return linkedCenter != null && linkedDimension != null && linkedGateFacing != null;
    }

    @Nullable
    public BlockPos getLinkedCenter() {
        return linkedCenter;
    }

    @Nullable
    public ResourceKey<Level> getLinkedDimension() {
        return linkedDimension;
    }

    @Nullable
    public Direction getLinkedGateFacing() {
        return linkedGateFacing;
    }

    @Nullable
    public String getLinkedAddress() {
        return linkedAddress;
    }

    // ------------------------------------------------------------------
    // Runtime dialer session accessors
    // ------------------------------------------------------------------

    public int getEnteredCount() {
        return enteredCount;
    }

    /** Rune at slot {@code index} (0..5 entered, 6 PoO=0); returns 0 for empty slots. */
    public int runeAt(int index) {
        if (index < 0 || index >= RuneAddress.LENGTH) {
            return 0;
        }
        return enteredRunes[index];
    }

    public boolean hasEnteredRune(int rune) {
        for (int i = 0; i < enteredCount; i++) {
            if (enteredRunes[i] == rune) {
                return true;
            }
        }
        return false;
    }

    public DialerStatus getLastStatus() {
        return lastStatus;
    }

    public int getStatusNumber() {
        return statusNumber;
    }

    @Nullable
    public String getStatusDetail() {
        return statusDetail;
    }

    @Nullable
    public String getTargetAddress() {
        return targetAddress;
    }

    /** Unmodifiable up-to-{@link #MAX_KNOWN_LIST} known-thresholds snapshot for the screen. */
    public List<String> getKnownList() {
        return List.copyOf(knownList);
    }

    // ------------------------------------------------------------------
    // Server-side session setters (called by DialingSequence)
    // ------------------------------------------------------------------

    /** Appends a validated rune to the strip (caller checks range/duplicates/full). */
    public void appendRune(int rune) {
        if (enteredCount >= RuneAddress.RUNE_COUNT || rune < 1 || rune > RuneAddress.MAX_RUNE) {
            return;
        }
        enteredRunes[enteredCount++] = rune;
        enteredRunes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        syncToClients();
    }

    /** Clears the 6 user rune slots (PoO stays fixed at slot 7). */
    public void clearRunes() {
        Arrays.fill(enteredRunes, 0);
        enteredRunes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        enteredCount = 0;
        syncToClients();
    }

    public void setDialerStatus(DialerStatus status, int number, @Nullable String detail) {
        this.lastStatus = status == null ? DialerStatus.OK : status;
        this.statusNumber = number;
        this.statusDetail = detail;
        syncToClients();
    }

    public void setTargetAddress(@Nullable String targetAddress) {
        this.targetAddress = targetAddress;
        syncToClients();
    }

    /** Replaces the synced known-thresholds list, truncated to {@link #MAX_KNOWN_LIST}. */
    public void setKnownList(List<String> addresses) {
        knownList.clear();
        int limit = Math.min(addresses.size(), MAX_KNOWN_LIST);
        for (int i = 0; i < limit; i++) {
            String address = addresses.get(i);
            if (address != null && !address.isBlank()) {
                knownList.add(address);
            }
        }
        syncToClients();
    }

    /** Called on a successful dial to reset timeout-vs-close tracking for the new connection. */
    public void resetOpenTrackingForNewDial() {
        closedByUser = false;
        sawOpenThisSession = false;
        observedOpenUntilGameTime = 0L;
    }

    /** Called when this Dialer's Close packet succeeds, so the transition to IDLE is not TIMEOUT. */
    public void markClosedByUser() {
        closedByUser = true;
    }

    /**
     * Handles a server-side neighbor change (SPEC §12 redstone close). Tracks the signal
     * state and closes the bound gate on the rising edge (unpowered -> powered); falling
     * edges only update the flag. A second pulse after collapse is a no-op while IDLE and
     * never reopens or redials. Runtime-only tracking, not persisted.
     *
     * @return true iff this call actually closed the bound gate
     */
    public boolean onRedstoneSignalChanged(boolean powered) {
        boolean risingEdge = powered && !redstonePowered;
        redstonePowered = powered;
        if (!risingEdge || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        GateBlockEntity gate = resolveLinkedGate(serverLevel);
        if (gate == null) {
            return false;
        }
        boolean closed = gate.closeGate("redstone");
        if (closed) {
            debugLog("dialer at {} closed bound gate via redstone", worldPosition);
        }
        return closed;
    }

    // ------------------------------------------------------------------
    // Gate resolution / linking
    // ------------------------------------------------------------------

    @Nullable
    public GateBlockEntity resolveLinkedGate(ServerLevel serverLevel) {
        if (!isLinked() || serverLevel == null) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        if (server == null) {
            return null;
        }
        ServerLevel targetLevel = server.getLevel(linkedDimension);
        if (targetLevel == null) {
            return null;
        }
        BlockPos master = GateDetector.masterPos(linkedCenter);
        if (!targetLevel.isLoaded(master)) {
            return null;
        }
        BlockEntity be = targetLevel.getBlockEntity(master);
        if (be instanceof GateBlockEntity gate && gate.isFormed()) {
            return gate;
        }
        return null;
    }

    /**
     * Returns true when the dialer can open its menu: linked and either the gate resolves
     * or its chunk is currently unloaded. If the same-dimension master cell is loaded but
     * no longer a formed gate, the stale link is cleared and the status becomes UNLINKED.
     */
    public boolean validateLinkForUse(ServerLevel serverLevel) {
        if (!isLinked()) {
            return false;
        }
        GateBlockEntity gate = resolveLinkedGate(serverLevel);
        if (gate != null) {
            String address = gate.getOwnAddress();
            if (address != null && !address.equals(linkedAddress)) {
                linkedAddress = address;
                syncToClients();
            }
            return true;
        }
        MinecraftServer server = serverLevel.getServer();
        ServerLevel targetLevel = server == null ? null : server.getLevel(linkedDimension);
        BlockPos master = GateDetector.masterPos(linkedCenter);
        boolean sameLevelBroken = targetLevel != null && targetLevel.isLoaded(master);
        if (sameLevelBroken || targetLevel == null) {
            clearLink(serverLevel);
            return false;
        }
        // Other-dimension gate chunk currently unloaded: keep the link snapshot (offline).
        return true;
    }

    public void clearLink(@Nullable ServerLevel level) {
        linkedCenter = null;
        linkedDimension = null;
        linkedGateFacing = null;
        linkedAddress = null;
        targetAddress = null;
        Arrays.fill(enteredRunes, 0);
        enteredRunes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        enteredCount = 0;
        lastStatus = DialerStatus.UNLINKED;
        statusNumber = 0;
        statusDetail = null;
        closedByUser = false;
        sawOpenThisSession = false;
        observedOpenUntilGameTime = 0L;
        syncToClients();
    }

    /** Called by the block's scheduled placement tick (server thread). */
    public void onPlaceServer(ServerLevel level) {
        learnNearbyGates(level);
        if (!isLinked()) {
            autoLinkTicks = AUTO_LINK_RETRY_TICKS;
            tryAutoLink(level);
        }
    }

    /** Called by block use on the server thread: proximity learn + right-click bind (§5.4). */
    public void onUseServer(ServerLevel level) {
        learnNearbyGates(level);
        if (!isLinked() && !validateLinkForUse(level)) {
            tryBindNearest(level, USE_LINK_MAX_DISTANCE);
        } else if (isLinked()) {
            validateLinkForUse(level);
        }
    }

    /** Attempts placement auto-link within Manhattan 4 of any band cell. */
    public boolean tryAutoLink(ServerLevel level) {
        return tryBindNearest(level, PLACE_LINK_MAX_DISTANCE);
    }

    /**
     * Finds and binds the nearest unbound formed gate whose band cell is within
     * {@code maxDistance} Manhattan blocks of this dialer (server thread only).
     */
    public boolean tryBindNearest(ServerLevel level, int maxDistance) {
        if (isLinked() || level.getServer() == null) {
            return false;
        }
        ConnectionManager manager = new ConnectionManager(level.getServer());
        GateRecord best = null;
        GateBlockEntity bestGate = null;
        int bestDistance = Integer.MAX_VALUE;
        for (GateRecord record : manager.allGates()) {
            if (!record.dimension().equals(level.dimension())) {
                continue;
            }
            GateBlockEntity gate = resolveRecord(level, record);
            if (gate == null || gate.getOwnAddress() == null) {
                continue;
            }
            if (isBoundByOtherDialer(level, record.centerBlock())) {
                continue;
            }
            int distance = distanceToBand(worldPosition, record);
            if (distance <= maxDistance && distance < bestDistance) {
                bestDistance = distance;
                best = record;
                bestGate = gate;
            }
        }
        if (best == null) {
            return false;
        }
        bind(level, best, bestGate.getOwnAddress());
        debugLog("dialer at {} bound to gate {} at {} (distance {})",
                worldPosition, best.canonicalAddress(), best.centerBlock(), bestDistance);
        return true;
    }

    private void bind(ServerLevel level, GateRecord record, @Nullable String address) {
        linkedCenter = record.centerBlock().immutable();
        linkedDimension = record.dimension();
        linkedGateFacing = record.facing();
        linkedAddress = address != null ? address : record.canonicalAddress();
        autoLinkTicks = 0;
        if (lastStatus == DialerStatus.UNLINKED) {
            lastStatus = DialerStatus.OK;
            statusNumber = 0;
            statusDetail = null;
        }
        syncToClients();
    }

    @Nullable
    private static GateBlockEntity resolveRecord(ServerLevel level, GateRecord record) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            return null;
        }
        ServerLevel targetLevel = server.getLevel(record.dimension());
        if (targetLevel == null) {
            return null;
        }
        BlockPos master = GateDetector.masterPos(record.centerBlock());
        if (!targetLevel.isLoaded(master)) {
            return null;
        }
        BlockEntity be = targetLevel.getBlockEntity(master);
        if (be instanceof GateBlockEntity gate && gate.isFormed()) {
            return gate;
        }
        return null;
    }

    /** True if any other loaded dialer BE in this level already links to {@code centerBlock}. */
    private boolean isBoundByOtherDialer(ServerLevel level, BlockPos centerBlock) {
        BlockPos min = centerBlock.offset(-11, -11, -11);
        BlockPos max = centerBlock.offset(11, 11, 11);
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (!level.isLoaded(new BlockPos(x, centerBlock.getY(), z))) {
                    continue;
                }
                for (int y = min.getY(); y <= max.getY(); y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (p.equals(worldPosition)) {
                        continue;
                    }
                    if (!level.getBlockState(p).is(ModDialer.DHD_BLOCK)) {
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof DoomDialerBlockEntity other && other != this && other.isLinked()
                            && centerBlock.equals(other.linkedCenter)
                            && level.dimension().equals(other.linkedDimension)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Minimum Manhattan distance from {@code pos} to any of the gate's 60 band cells. */
    public static int distanceToBand(BlockPos pos, GateRecord record) {
        int facingIndex = GateDetector.facingIndex(record.facing());
        int min = Integer.MAX_VALUE;
        for (GateGeometry.Offset offset : GateGeometry.BAND_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            BlockPos cell = record.centerBlock().offset(delta[0], delta[1], delta[2]);
            int manhattan = Math.abs(cell.getX() - pos.getX())
                    + Math.abs(cell.getY() - pos.getY())
                    + Math.abs(cell.getZ() - pos.getZ());
            if (manhattan < min) {
                min = manhattan;
            }
        }
        return min;
    }

    // ------------------------------------------------------------------
    // Proximity auto-learn (§6.4 / §1.1)
    // ------------------------------------------------------------------

    /** Commits addresses of all formed gates whose band is within 8 blocks of this dialer. */
    public void learnNearbyGates(ServerLevel level) {
        if (level.getServer() == null) {
            return;
        }
        ConnectionManager manager = new ConnectionManager(level.getServer());
        for (GateRecord record : manager.allGates()) {
            if (!record.dimension().equals(level.dimension())) {
                continue;
            }
            if (distanceToBand(worldPosition, record) <= PROXIMITY_LEARN_DISTANCE) {
                manager.learnAddress(record.canonicalAddress());
            }
        }
    }

    /** Commits addresses of gates a player is standing within 8 blocks of (walking clause). */
    private void learnNearbyPlayerGates(ServerLevel level) {
        if (level.getServer() == null || level.players().isEmpty()) {
            return;
        }
        ConnectionManager manager = new ConnectionManager(level.getServer());
        for (GateRecord record : manager.allGates()) {
            if (!record.dimension().equals(level.dimension())) {
                continue;
            }
            for (ServerPlayer player : level.players()) {
                if (distanceToBand(player.blockPosition(), record) <= PROXIMITY_LEARN_DISTANCE) {
                    manager.learnAddress(record.canonicalAddress());
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Server ticker
    // ------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, DoomDialerBlockEntity be) {
        if (level instanceof ServerLevel serverLevel) {
            be.tickServer(serverLevel);
        }
    }

    /** One server tick: placement-link retries, proximity scans, and gate phase status sync. */
    public void tickServer(ServerLevel level) {
        if (!isLinked()) {
            if (autoLinkTicks > 0) {
                autoLinkTicks--;
                tryAutoLink(level);
            }
        }
        if (++proximityCounter >= PROXIMITY_SCAN_INTERVAL) {
            proximityCounter = 0;
            learnNearbyPlayerGates(level);
        }
        if (!isLinked()) {
            return;
        }
        GateBlockEntity gate = resolveLinkedGate(level);
        if (gate == null) {
            // Same-dimension master cell loaded but no longer a formed gate: drop stale link.
            if (linkedDimension != null && linkedDimension.equals(level.dimension()) && linkedCenter != null) {
                BlockPos master = GateDetector.masterPos(linkedCenter);
                if (level.isLoaded(master)) {
                    clearLink(level);
                }
            }
            return;
        }
        String address = gate.getOwnAddress();
        if (address != null && !address.equals(linkedAddress)) {
            linkedAddress = address;
            syncToClients();
        }
        GateState state = gate.getState();
        if (state == GateState.GATEWARM && lastStatus != DialerStatus.GATEWARM) {
            lastStatus = DialerStatus.GATEWARM;
            statusNumber = 0;
            statusDetail = null;
            syncToClients();
        } else if (state == GateState.OPEN) {
            // Capture the live expiry each OPEN tick; used to tell timeout from early manual close.
            long openUntil = gate.getOpenUntilGameTime();
            if (openUntil > 0) {
                observedOpenUntilGameTime = openUntil;
                sawOpenThisSession = true;
            }
            if (lastStatus != DialerStatus.OPEN) {
                lastStatus = DialerStatus.OPEN;
                statusNumber = 0;
                statusDetail = null;
                syncToClients();
            }
        } else if (state == GateState.IDLE
                && (lastStatus == DialerStatus.DIALING || lastStatus == DialerStatus.GATEWARM
                        || lastStatus == DialerStatus.OPEN)) {
            // OPEN -> IDLE is a timeout iff the gate's expiry has passed and the player did not
            // close it via this Dialer (Close packet marks closedByUser and sets OK immediately).
            // A remote/redstone early close has gameTime < observedOpenUntilGameTime -> OK.
            boolean timedOut = lastStatus == DialerStatus.OPEN
                    && sawOpenThisSession
                    && !closedByUser
                    && observedOpenUntilGameTime > 0L
                    && level.getGameTime() >= observedOpenUntilGameTime;
            lastStatus = timedOut ? DialerStatus.TIMEOUT : DialerStatus.OK;
            statusNumber = 0;
            statusDetail = null;
            targetAddress = null;
            closedByUser = false;
            sawOpenThisSession = false;
            observedOpenUntilGameTime = 0L;
            syncToClients();
        }
    }

    // ------------------------------------------------------------------
    // NBT + client sync
    // ------------------------------------------------------------------

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        writeRuntimeTag(tag);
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (linkedCenter != null) {
            tag.putLong("LinkedCenter", linkedCenter.asLong());
        }
        if (linkedDimension != null) {
            tag.putString("LinkedDimension", GateAddressing.dimensionId(linkedDimension));
        }
        if (linkedGateFacing != null) {
            tag.putString("LinkedFacing", linkedGateFacing.getName());
        }
        if (linkedAddress != null) {
            tag.putString("LinkedAddress", linkedAddress);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.linkedCenter = tag.contains("LinkedCenter", Tag.TAG_LONG)
                ? BlockPos.of(tag.getLong("LinkedCenter")) : null;
        this.linkedDimension = tag.contains("LinkedDimension", Tag.TAG_STRING)
                ? GateAddressing.dimensionFromId(tag.getString("LinkedDimension")).orElse(null) : null;
        Direction facing = tag.contains("LinkedFacing", Tag.TAG_STRING)
                ? Direction.byName(tag.getString("LinkedFacing")) : null;
        this.linkedGateFacing = facing != null && facing.getAxis().isHorizontal() ? facing : null;
        if (this.linkedCenter == null || this.linkedDimension == null || this.linkedGateFacing == null) {
            this.linkedCenter = null;
            this.linkedDimension = null;
            this.linkedGateFacing = null;
        }
        this.linkedAddress = tag.contains("LinkedAddress", Tag.TAG_STRING)
                && !tag.getString("LinkedAddress").isBlank() ? tag.getString("LinkedAddress") : null;

        // Runtime fields (present in update tags / optional saves; absent on plain reload).
        Arrays.fill(this.enteredRunes, 0);
        this.enteredRunes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        this.enteredCount = 0;
        if (tag.contains("EnteredRunes", Tag.TAG_INT_ARRAY)) {
            int[] saved = tag.getIntArray("EnteredRunes");
            int limit = Math.min(saved.length, RuneAddress.RUNE_COUNT);
            for (int i = 0; i < limit; i++) {
                int v = saved[i];
                if (v >= 1 && v <= RuneAddress.MAX_RUNE) {
                    this.enteredRunes[this.enteredCount++] = v;
                }
            }
        }
        this.lastStatus = DialerStatus.OK;
        if (tag.contains("LastStatus", Tag.TAG_STRING)) {
            try {
                this.lastStatus = DialerStatus.valueOf(tag.getString("LastStatus"));
            } catch (IllegalArgumentException ignored) {
                this.lastStatus = DialerStatus.OK;
            }
        }
        this.statusNumber = tag.getInt("StatusNumber");
        this.statusDetail = tag.contains("StatusDetail", Tag.TAG_STRING)
                ? tag.getString("StatusDetail") : null;
        this.targetAddress = tag.contains("TargetAddress", Tag.TAG_STRING)
                && !tag.getString("TargetAddress").isBlank() ? tag.getString("TargetAddress") : null;
        this.knownList.clear();
        if (tag.contains("KnownList", Tag.TAG_LIST)) {
            ListTag list = tag.getList("KnownList", Tag.TAG_STRING);
            int limit = Math.min(list.size(), MAX_KNOWN_LIST);
            for (int i = 0; i < limit; i++) {
                String address = list.getString(i);
                if (!address.isBlank()) {
                    this.knownList.add(address);
                }
            }
        }
        this.closedByUser = false;
        this.sawOpenThisSession = false;
        this.observedOpenUntilGameTime = 0L;
        this.redstonePowered = false;
    }

    private void writeRuntimeTag(CompoundTag tag) {
        int[] runes = new int[RuneAddress.LENGTH];
        for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
            runes[i] = i < enteredCount ? enteredRunes[i] : 0;
        }
        runes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        tag.putIntArray("EnteredRunes", runes);
        tag.putString("LastStatus", lastStatus.name());
        tag.putInt("StatusNumber", statusNumber);
        if (statusDetail != null) {
            tag.putString("StatusDetail", statusDetail);
        }
        if (targetAddress != null) {
            tag.putString("TargetAddress", targetAddress);
        }
        ListTag knownTag = new ListTag();
        for (String address : knownList) {
            knownTag.add(StringTag.valueOf(address));
        }
        tag.put("KnownList", knownTag);
    }

    private void syncToClients() {
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            BlockState state = getBlockState();
            serverLevel.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private static boolean queryBoolean(ModConfigSpec.BooleanValue value, boolean defaultValue) {
        try {
            Boolean current = value.get();
            return current != null ? current : defaultValue;
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }

    private static void debugLog(String format, Object... args) {
        if (queryBoolean(DoomgateConfig.DEBUG_LOGGING, false)) {
            LOGGER.debug(format, args);
        }
    }
}
