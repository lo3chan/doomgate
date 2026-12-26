package io.github.lo3chan.doomgate.dialing;

import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.address.AddressCodec;
import io.github.lo3chan.doomgate.address.RuneAddress;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side Doom Dialer dialing logic (SPEC §6.4, §12), driven by the menu payload
 * handlers and directly from GameTests.
 *
 * <p><b>Rune-entry contract:</b> the player enters six distinct runes (1..36) into slots
 * 1..6; the Point of Origin rune {@code 0} is auto-appended as the 7th symbol on Dial.
 * A repeated rune press is rejected (never appended, never canonicalized) and reported as
 * {@link DialerStatus#DUPLICATE} (renders THEME.md's "No gate answers that address.").
 *
 * <p><b>Codec layering contract (REVIEW-codec E2):</b> on Dial the six entered runes +
 * PoO are built strictly through {@link RuneAddress} (canonical string), then re-parsed
 * through the syntactic layer {@link AddressCodec#parseDialString(String, int[])} and
 * gated with {@link AddressCodec#isValid(int[])} before any registry lookup.
 *
 * <p><b>Status mapping (§6.4 / THEME.md verbatim):</b>
 * <ul>
 *   <li>not linked / ring gone → {@link DialerStatus#UNLINKED} ("No bound threshold.")</li>
 *   <li>unknown address → {@link DialerStatus#UNKNOWN} ("No gate answers that address.")</li>
 *   <li>own address → {@link DialerStatus#SELF} (same verbatim unknown-address line)</li>
 *   <li>interdimensional forbidden → {@link DialerStatus#FORBIDDEN}
 *       ("Interdimensional dialing is forbidden.")</li>
 *   <li>peer gate BE missing / level null / chunk unloaded / unformed →
 *       {@link DialerStatus#OFFLINE} ("That gate is offline.")</li>
 *   <li>peer BE or linked gate not IDLE → {@link DialerStatus#BUSY}
 *       ("That gate is already engaged.")</li>
 *   <li>{@link GateBlockEntity#tryBeginDial(String)} success → {@link DialerStatus#DIALING}
 *       ("Seven runes sealed. The Dialer seeks a gate."); peer address auto-recorded via
 *       {@link ConnectionManager#learnAddress(String)} (also re-recorded on OPEN by the BE).</li>
 * </ul>
 * Any failed Dial clears the rune buffer (§6.4 "buffer cleared"); a successful Dial also
 * clears the strip and keeps the target address for display. {@link #onClose()} calls the
 * linked gate's {@code closeGate("dialer")} from either end; closing the GUI screen itself
 * does NOT call it.
 */
public final class DialingSequence {

    /** SPEC §7/§12: Extend +60s button adds 1200 ticks (capped by GateBlockEntity at 600s lifetime). */
    public static final long EXTEND_TICKS = 60L * 20L;

    private final DoomDialerBlockEntity dialer;

    public DialingSequence(DoomDialerBlockEntity dialer) {
        this.dialer = dialer;
    }

    public DoomDialerBlockEntity dialer() {
        return dialer;
    }

    // ------------------------------------------------------------------
    // Rune entry
    // ------------------------------------------------------------------

    /** Handles a keypad rune press (server thread). Returns the resulting status. */
    public DialerStatus onRunePressed(int rune) {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return dialer.getLastStatus();
        }
        GateBlockEntity gate = dialer.resolveLinkedGate(level);
        if (gate == null || gate.getOwnAddress() == null) {
            return setStatus(DialerStatus.UNLINKED, 0, null);
        }
        if (rune < 1 || rune > RuneAddress.MAX_RUNE) {
            return dialer.getLastStatus(); // server-authoritative: ignore out-of-range indices
        }
        GateState gateState = gate.getState();
        if (gateState != GateState.IDLE) {
            if (gateState == GateState.OPEN) {
                return setStatus(DialerStatus.OPEN, 0, null);
            }
            return setStatus(DialerStatus.BUSY, 0, null);
        }
        if (dialer.getEnteredCount() >= RuneAddress.RUNE_COUNT) {
            return dialer.getLastStatus(); // strip full; press Dial or Clear
        }
        if (dialer.hasEnteredRune(rune)) {
            // Duplicate rejected with feedback; never append or canonicalize (§6.4).
            return setStatus(DialerStatus.DUPLICATE, 0, null);
        }
        dialer.appendRune(rune);
        int count = dialer.getEnteredCount();
        dialer.setTargetAddress(null);
        return setStatus(DialerStatus.RUNE_ACCEPTED, count, null);
    }

    /** Clears the rune strip and any pending target. */
    public DialerStatus onClear() {
        if (dialer.getLevel() instanceof ServerLevel) {
            dialer.clearRunes();
            dialer.setTargetAddress(null);
            return setStatus(DialerStatus.OK, 0, null);
        }
        return dialer.getLastStatus();
    }

    // ------------------------------------------------------------------
    // Dial
    // ------------------------------------------------------------------

    /** Handles the Dial button / action (server thread). */
    public DialerStatus onDial() {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return dialer.getLastStatus();
        }
        GateBlockEntity gate = dialer.resolveLinkedGate(level);
        if (gate == null || gate.getOwnAddress() == null) {
            return fail(DialerStatus.UNLINKED);
        }
        GateState gateState = gate.getState();
        if (gateState != GateState.IDLE) {
            return fail(gateState == GateState.OPEN ? DialerStatus.OPEN : DialerStatus.BUSY);
        }
        if (dialer.getEnteredCount() < RuneAddress.RUNE_COUNT) {
            return fail(DialerStatus.UNKNOWN);
        }

        // Build canonical string strictly via RuneAddress (6 entered + auto PoO 0 as 7th).
        int[] raw = new int[RuneAddress.LENGTH];
        for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
            raw[i] = dialer.runeAt(i);
        }
        raw[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        String canonical;
        try {
            canonical = new RuneAddress(raw).toString();
        } catch (IllegalArgumentException e) {
            return fail(DialerStatus.UNKNOWN);
        }

        // Codec layering contract (REVIEW-codec E2): syntactic parse then isValid gate.
        int[] parsed = new int[RuneAddress.LENGTH];
        if (!AddressCodec.parseDialString(canonical, parsed) || !AddressCodec.isValid(parsed)) {
            return fail(DialerStatus.UNKNOWN);
        }
        String validated;
        try {
            validated = new RuneAddress(parsed).toString();
        } catch (IllegalArgumentException e) {
            return fail(DialerStatus.UNKNOWN);
        }

        ConnectionManager manager = new ConnectionManager(level.getServer());
        if (validated.equals(gate.getOwnAddress())) {
            return fail(DialerStatus.SELF);
        }
        Optional<GateRecord> targetRecord = manager.lookup(validated);
        if (targetRecord.isEmpty()) {
            return fail(DialerStatus.UNKNOWN);
        }
        Optional<GateRecord> ownRecord = manager.lookup(gate.getOwnAddress());
        if (ownRecord.isPresent() && ownRecord.get().id().equals(targetRecord.get().id())) {
            return fail(DialerStatus.SELF);
        }
        GateRecord record = targetRecord.get();
        if (!record.dimension().equals(level.dimension()) && !allowInterdimensional()) {
            return fail(DialerStatus.FORBIDDEN);
        }

        // Destination resolution: offline (missing level/chunk/BE/unformed) vs busy (not IDLE).
        MinecraftServer server = level.getServer();
        ServerLevel peerLevel = server == null ? null : server.getLevel(record.dimension());
        if (peerLevel == null) {
            return fail(DialerStatus.OFFLINE);
        }
        BlockPos master = GateDetector.masterPos(record.centerBlock());
        if (!peerLevel.isLoaded(master)) {
            return fail(DialerStatus.OFFLINE);
        }
        BlockEntity peerBe = peerLevel.getBlockEntity(master);
        if (!(peerBe instanceof GateBlockEntity peer) || !peer.isFormed() || peer.getOwnAddress() == null) {
            return fail(DialerStatus.OFFLINE);
        }
        if (peer.getState() != GateState.IDLE) {
            return fail(DialerStatus.BUSY);
        }
        if (gate.getState() != GateState.IDLE) {
            return fail(DialerStatus.BUSY);
        }

        boolean started = gate.tryBeginDial(validated);
        if (!started) {
            // Re-classify a rejected beginDial (connection record race / config / busy).
            if (gate.getState() != GateState.IDLE || peer.getState() != GateState.IDLE) {
                return fail(DialerStatus.BUSY);
            }
            return fail(DialerStatus.UNKNOWN);
        }

        // §6.4 learning: successful dial auto-records the peer address (also at OPEN).
        manager.learnAddress(validated);
        dialer.resetOpenTrackingForNewDial();
        dialer.clearRunes();
        dialer.setTargetAddress(validated);
        dialer.setDialerStatus(DialerStatus.DIALING, 0, validated);
        return DialerStatus.DIALING;
    }

    // ------------------------------------------------------------------
    // Close / local readout
    // ------------------------------------------------------------------

    /** Close button: closes the linked gate's current connection from either end (§7). */
    public boolean onClose() {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        GateBlockEntity gate = dialer.resolveLinkedGate(level);
        if (gate == null) {
            return false;
        }
        boolean closed = gate.closeGate("dialer");
        if (closed) {
            dialer.markClosedByUser();
            dialer.setTargetAddress(null);
            dialer.setDialerStatus(DialerStatus.OK, 0, null);
        }
        return closed;
    }

    /**
     * Extend +60s button (§7/§12): extends the bound gate's OPEN lifetime by 60s (subject to
     * the 600s cap enforced by {@link GateBlockEntity#extendOpenTime(long)}), updating both
     * the BE expiry and the persisted connection record. Server revalidates the OPEN state.
     */
    public boolean onExtend() {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        GateBlockEntity gate = dialer.resolveLinkedGate(level);
        if (gate == null) {
            return false;
        }
        return gate.extendOpenTime(EXTEND_TICKS);
    }

    /**
     * Known Thresholds directory request (§12): reads the server-known addresses, truncates
     * to {@link DoomDialerBlockEntity#MAX_KNOWN_LIST}, and syncs them to the screen via the
     * dialer BE update tag.
     */
    public List<String> readKnown() {
        if (!(dialer.getLevel() instanceof ServerLevel level) || level.getServer() == null) {
            return List.of();
        }
        List<String> known = new ArrayList<>(new ConnectionManager(level.getServer()).knownAddresses());
        List<String> capped = known.size() > DoomDialerBlockEntity.MAX_KNOWN_LIST
                ? known.subList(0, DoomDialerBlockEntity.MAX_KNOWN_LIST) : known;
        dialer.setKnownList(capped);
        return List.copyOf(capped);
    }

    /**
     * Local Gate readout (§6.4/§12): canonical 7-rune address of the linked gate, or the
     * nearest formed gate within Manhattan 8 of the dialer when the dialer is unlinked.
     */
    @Nullable
    public String getLocalAddress() {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        GateBlockEntity gate = dialer.resolveLinkedGate(level);
        if (gate != null && gate.getOwnAddress() != null) {
            return gate.getOwnAddress();
        }
        if (level.getServer() == null) {
            return null;
        }
        ConnectionManager manager = new ConnectionManager(level.getServer());
        String bestAddress = null;
        int bestDistance = Integer.MAX_VALUE;
        for (GateRecord record : manager.allGates()) {
            if (!record.dimension().equals(level.dimension())) {
                continue;
            }
            BlockPos master = GateDetector.masterPos(record.centerBlock());
            if (!level.isLoaded(master)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(master);
            if (!(be instanceof GateBlockEntity candidate) || !candidate.isFormed()
                    || candidate.getOwnAddress() == null) {
                continue;
            }
            int distance = DoomDialerBlockEntity.distanceToBand(dialer.getBlockPos(), record);
            if (distance <= DoomDialerBlockEntity.PROXIMITY_LEARN_DISTANCE && distance < bestDistance) {
                bestDistance = distance;
                bestAddress = candidate.getOwnAddress();
            }
        }
        return bestAddress;
    }

    /**
     * "Local Gate" button: refreshes proximity learning, resolves the local address,
     * commits it to the known directory, and sets the LOCAL_READOUT status carrying it.
     */
    @Nullable
    public String readLocal() {
        if (!(dialer.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        dialer.learnNearbyGates(level);
        String address = getLocalAddress();
        if (address == null) {
            setStatus(DialerStatus.UNLINKED, 0, null);
            return null;
        }
        if (level.getServer() != null) {
            new ConnectionManager(level.getServer()).learnAddress(address);
        }
        setStatus(DialerStatus.LOCAL_READOUT, 0, address);
        return address;
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private DialerStatus fail(DialerStatus status) {
        dialer.clearRunes();
        dialer.setTargetAddress(null);
        return setStatus(status, 0, null);
    }

    private DialerStatus setStatus(DialerStatus status, int number, @Nullable String detail) {
        dialer.setDialerStatus(status, number, detail);
        return status;
    }

    private static boolean allowInterdimensional() {
        return queryBoolean(DoomgateConfig.ALLOW_INTERDIMENSIONAL, true);
    }

    private static boolean queryBoolean(ModConfigSpec.BooleanValue value, boolean defaultValue) {
        try {
            Boolean current = value.get();
            return current != null ? current : defaultValue;
        } catch (RuntimeException ignored) {
            return defaultValue;
        }
    }
}
