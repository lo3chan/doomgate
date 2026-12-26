package io.github.lo3chan.doomgate.stargate;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

/**
 * Core-side startup reconciliation (SPEC §7/§8: gates persist, connections never auto-reopen).
 *
 * <p>Wave-7 added a startup reset inside the Immersive Portals bridge, which only runs when
 * IP is present. This subscriber is the unconditional core equivalent: it runs on every
 * {@link ServerStartedEvent} regardless of optional mods and carries <b>zero</b> IP imports.
 *
 * <p><b>Reset semantics (idempotent):</b>
 * <ol>
 *   <li>Collect the loaded master {@link GateBlockEntity}s for both endpoints of every
 *       persisted {@link ConnectionRecord} (same loaded-chunk check as the rest of the
 *       lifecycle; never force-loads), then any remaining registered gates. A BE already
 *       in DIALING/GATEWARM/OPEN is stale and is closed via the public
 *       {@code closeGate(reason)} API. Closing one end peer-notifies the other (DIALING
 *       aborts to IDLE; GATEWARM/OPEN collapse via CLOSING), so each pair is torn down on
 *       both ends. Re-closing an end that peer-notify already moved is skipped (idempotent).</li>
 *   <li>Call {@link DoomgateSavedData#removeAllConnections()} (via
 *       {@link ConnectionManager#data()}) to discard any remaining persisted connection
 *       records, including records whose endpoint chunks were not loaded at start.</li>
 * </ol>
 *
 * <p>Ordering relative to the optional IP reconciler does not matter for correctness: the
 * IP startup sweep is tag-based over its per-level portal storages, while this routine only
 * touches Doomgate's SavedData and loaded gate BEs. A chunk that is not loaded at server
 * start cannot be closed here (its serialized BE state remains until that chunk loads; the
 * public gate ticker will still time out an OPEN gate via its persisted expiry).
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class StartupReconciler {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Reason passed to {@link GateBlockEntity#closeGate(String)} during startup reset. */
    static final String RESET_REASON = "server-start reconciliation";

    private StartupReconciler() {
    }

    /** Game-bus subscriber entry point; delegates to {@link #resetOnServerStart(MinecraftServer)}. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (event == null || event.getServer() == null) {
            return;
        }
        try {
            resetOnServerStart(event.getServer());
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate core startup reconciliation failed", e);
        }
    }

    /**
     * Core startup reset routine (unconditional, any bridge mode, IP-present or absent).
     * Public so GameTests can invoke it directly to simulate a restart.
     *
     * @return number of stale loaded gate block entities closed (both ends counted)
     */
    public static int resetOnServerStart(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        ConnectionManager manager = new ConnectionManager(server);
        DoomgateSavedData data = manager.data();

        List<ConnectionRecord> persisted = new ArrayList<>(data.connections());
        List<GateRecord> gates = new ArrayList<>(data.gates());
        Set<GateBlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<GateBlockEntity> candidates = new ArrayList<>();

        for (ConnectionRecord connection : persisted) {
            collectLoadedGate(server, data, connection.srcGateId(), seen, candidates);
            collectLoadedGate(server, data, connection.dstGateId(), seen, candidates);
        }
        // Second pass: gates not referenced by any (or by a still-present) connection record,
        // e.g. an active BE whose connection record was dropped on load.
        for (GateRecord record : gates) {
            collectLoadedGate(server, data, record.id(), seen, candidates);
        }

        // Snapshot stale states before closing: peer-notify mutates the other end's state.
        List<GateBlockEntity> stale = new ArrayList<>();
        for (GateBlockEntity be : candidates) {
            if (isStaleActive(be.getState())) {
                stale.add(be);
            }
        }

        int closedGates = 0;
        for (GateBlockEntity be : stale) {
            try {
                if (!isStaleActive(be.getState())) {
                    // peer-notify already moved this end to CLOSING/IDLE: neutralized.
                    closedGates++;
                    continue;
                }
                boolean closed = be.closeGate(RESET_REASON);
                if (closed || !isStaleActive(be.getState())) {
                    closedGates++;
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate core startup gate close failed: {}", e.toString());
            }
        }

        int discarded = manager.data().removeAllConnections().size();

        LOGGER.info("Doomgate core startup reconciliation: closed {} stale gate BE(s), "
                + "discarded {} persisted connection(s)", closedGates, discarded);
        return closedGates;
    }

    private static boolean isStaleActive(GateState state) {
        return state == GateState.DIALING || state == GateState.GATEWARM || state == GateState.OPEN;
    }

    /** Resolves the loaded master BE for a registered gate id and adds it once to candidates. */
    private static void collectLoadedGate(
            MinecraftServer server,
            DoomgateSavedData data,
            UUID gateId,
            Set<GateBlockEntity> seen,
            List<GateBlockEntity> candidates) {
        try {
            GateRecord record = data.findGateById(gateId).orElse(null);
            if (record == null) {
                return;
            }
            ServerLevel level = server.getLevel(record.dimension());
            if (level == null) {
                return;
            }
            BlockPos master = GateDetector.masterPos(record.centerBlock());
            if (!level.isLoaded(master)) {
                return;
            }
            if (level.getBlockEntity(master) instanceof GateBlockEntity gate && seen.add(gate)) {
                candidates.add(gate);
            }
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate core startup gate resolution failed for {}: {}",
                    gateId, e.toString());
        }
    }
}
