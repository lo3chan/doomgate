package io.github.lo3chan.doomgate.compat.ip;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.GateState;
import io.github.lo3chan.doomgate.stargate.IpPairRegistry;
import io.github.lo3chan.doomgate.travel.Facing4;
import io.github.lo3chan.doomgate.travel.FrameRotation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.chunk_loading.ChunkLoader;
import qouteall.imm_ptl.core.chunk_loading.DimensionalChunkPos;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.PortalManipulation;
import qouteall.q_misc_util.my_util.DQuaternion;

/**
 * Immersive Portals bridge: bidirectional invisible global-portal pairs for OPEN
 * {@link BridgeMode#IP} connections (SPEC §10.3/§10.4, verified against the
 * Immersive Portals 6.0.7 NeoForge API in {@code docs/IP-API-SPIKE.md}).
 *
 * <p><b>Classloader isolation (hard requirement):</b> this class lives in
 * {@code compat/ip} and is the only kind of class allowed to reference
 * {@code qouteall.imm_ptl.*} types. Core code never links against it: the core-side
 * {@code compat.IPTickShim} invokes {@link #tick(ServerTickEvent.Post)},
 * {@link #onServerStarted(ServerStartedEvent)} and {@link #onServerStopping(MinecraftServer)}
 * reflectively whenever the mod is loaded. The bridge's own config checks gate
 * creation/connection reset, while orphan sweeps and teardown cleanup always run
 * when IP is present (so stale portals cannot outlive a clean stop or a disabled
 * bridge). No method here returns or accepts an IP type in its signature (the
 * test introspection getters below expose booleans/counts/UUIDs only), so even the
 * {@code compat/ip} boundary stays auditable.
 *
 * <p><b>Creation sequence</b> (per connection, server thread, only once <i>both</i>
 * gate block entities are OPEN under a persisted IP record):
 * <ol>
 *   <li>{@code Portal.ENTITY_TYPE.create(srcLevel)} (NeoForge 6.0.7 has no
 *       {@code IPRegistry}; spike §1), null-checked.</li>
 *   <li>Signed explicit frame via setters (spike §2.3 recommendation over
 *       {@code setPortalOrthodoxShape}, which cannot express signed axes):
 *       origin = src gate centre, {@code axisW = −right_src},
 *       {@code axisH = up}, {@code width = height = 6.5} (diameter = 2 × the 3.25
 *       fallback clearance radius), round shape installed with
 *       {@code PortalManipulation.makePortalRound} <i>before</i> the reverse portal
 *       so it inherits the reversed shape (spike §2.3; rectangular 6.5×6.5 corners
 *       would poke outside the 3.5-radius aperture).</li>
 *   <li>{@code setIsVisible(false)} <i>before</i> {@code createReversePortal} so the
 *       reverse inherits invisibility (spike §3); {@code setScaling(1.0)},
 *       {@code setTeleportChangesScale(false)},
 *       {@code setCrossPortalCollisionEnabled(true)}; public field
 *       {@code portalTag = "doomgate:" + connId} assigned directly (no setter
 *       exists, spike §2.1).</li>
 *   <li>Destination via {@code PortalAPI.setPortalTransformation(a, dstDim, dstCenter,
 *       quaternion(R), 1.0)} where {@code R} is the travel core's
 *       {@link FrameRotation} (see {@link IPFrameRotation}).</li>
 *   <li>{@code b = PortalAPI.createReversePortal(a)} — fully configured but
 *       <i>inert</i> (unspawned/unregistered) until explicitly added (spike §4).</li>
 *   <li>{@code PortalAPI.addGlobalPortal(srcLevel, a)} <b>and</b>
 *       {@code PortalAPI.addGlobalPortal(dstLevel, b)} — separate levels' storages;
 *       forgetting the dst add is Instant Teleport's one-way flaw.</li>
 *   <li>Exactly one destination chunk loader (SERVER-COMPAT Wave-7 §6.2):
 *       {@code new ChunkLoader(new DimensionalChunkPos(dstDim, chunkPos(dstCenter)), 2)}
 *       registered via {@code PortalAPI.addGlobalChunkLoader}; the exact instance is
 *       retained on the pair record because removal is <b>by reference</b> (spike §7).
 *       The src side needs no loader: its chunks are loaded because the src gate and
 *       any approaching player are there.</li>
 * </ol>
 *
 * <p><b>Kawoosh / {@code teleportable} timing:</b> pairs are created only at OPEN,
 * i.e. after the 12-tick GATEWARM kawoosh has already completed on both block
 * entities, so the kawoosh non-traversability requirement is satisfied by
 * construction. {@code teleportable} is therefore set {@code true} <i>before the
 * first</i> {@code addGlobalPortal} (and before {@code createReversePortal}, so the
 * reverse inherits it): per spike §5 a bare post-hoc flip would leave client copies
 * and SavedData stale unless followed by the remove+re-add dance, whereas
 * set-before-add makes the initial state correct on server, clients and disk with
 * no dance at all. (If a future wave ever creates pairs at GATEWARM, it must flip
 * both portals with remove+re-add at OPEN instead.)
 *
 * <p><b>Teardown funnel:</b> {@link #teardown(UUID, MinecraftServer)} is the single
 * removal path (connection gone / either BE not OPEN / record no longer IP): both
 * global portals removed from their levels (fresh level resolution, null-guarded),
 * the retained chunk-loader instance removed by reference (first, so a level
 * lookup throw cannot skip it — REVIEW-ipbridge §4b), map entry cleared first
 * so teardown is idempotent. The per-connection state is removed from the map
 * <i>before</i> any IP call, so a throwing removal cannot resurrect or double-free
 * it. Pair liveness is mirrored into the core {@link IpPairRegistry} (register on
 * successful creation, unregister here on every path): that signal lets the
 * fallback teleporter cover an IP connection whose pair never (or no longer)
 * exists instead of leaving an OPEN walk-through hole (FIX-4 fail-safe,
 * REVIEW-ipbridge §5). Sable/DH handling: none in IP mode — fallback transport
 * skips IP records with a live pair, and the IP×Sable bridge jar owns ship
 * interaction (SERVER-COMPAT §6).
 *
 * <p><b>Startup reconciliation:</b> {@link #onServerStarted} always (IP present,
 * even when {@code ipBridgeEnabled=false}) drops any stale in-memory pairs from a
 * previous server in this JVM and sweeps orphan {@code doomgate:} portals from
 * every level's GlobalPortalStorage via {@link PortalReconciler}. When the bridge
 * is enabled it additionally closes loaded gate BEs that still carry a persisted
 * connection (public {@code closeGate()} drives the legal
 * OPEN/GATEWARM→CLOSING→IDLE and DIALING→IDLE paths) and discards all persisted
 * connection records via {@code removeAllConnections()} (SPEC §7/§8: connections
 * never auto-reopen). Core-side {@code StartupReconciler} performs the same gate/
 * connection reset unconditionally, so a disabled bridge still gets core cleanup.
 * Gate chunks that load only <i>after</i> startup are covered by the every-100-ticks
 * orphan-BE reset in {@link #tick}.
 *
 * <p><b>Exception safety:</b> every per-connection create/teardown is wrapped; one
 * bad pair logs a warning and never kills the tick loop, and {@link #tick} itself
 * is fully guarded. {@link #onServerStopping(MinecraftServer)} tears down every
 * registered pair and clears the core pair registry regardless of config, with a
 * per-pair catch plus an outer catch so stop never hangs or throws. Server thread
 * only (event-bus POST tick + GameTest/manual calls are on the server thread).
 */
public final class PortalBridge {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Portal diameter (blocks): 2 × fallback clearance radius 3.25 (SPEC §10.3). */
    static final double PORTAL_DIAMETER = 6.5;

    /** Destination chunk-loader radius in chunks: (2·2+1)² = 25 chunks (spike §7). */
    static final int CHUNK_LOADER_RADIUS = 2;

    /** Periodic reconciliation period in server ticks (SPEC §10.4: every 100 ticks). */
    static final long RECONCILE_PERIOD_TICKS = 100L;

    /** Retained runtime pair: both portal instances + the exact chunk-loader instance. */
    private static final class PairHandle {
        final UUID connectionId;
        final ResourceKey<Level> srcDim;
        final ResourceKey<Level> dstDim;
        final ServerLevel srcLevel;
        final ServerLevel dstLevel;
        final Portal srcPortal;
        final Portal dstPortal;
        final ChunkLoader dstLoader;

        PairHandle(UUID connectionId, ResourceKey<Level> srcDim, ResourceKey<Level> dstDim,
                   ServerLevel srcLevel, ServerLevel dstLevel, Portal srcPortal, Portal dstPortal,
                   ChunkLoader dstLoader) {
            this.connectionId = connectionId;
            this.srcDim = srcDim;
            this.dstDim = dstDim;
            this.srcLevel = srcLevel;
            this.dstLevel = dstLevel;
            this.srcPortal = srcPortal;
            this.dstPortal = dstPortal;
            this.dstLoader = dstLoader;
        }
    }

    /** A validated OPEN IP connection endpoint pair, resolved fresh each tick. */
    private record DesiredPair(ServerLevel srcLevel, ServerLevel dstLevel,
                               GateBlockEntity srcBe, GateBlockEntity dstBe) {
    }

    /** Live pairs keyed by connection UUID. Server thread only; no synchronization. */
    private static final Map<UUID, PairHandle> PAIRS = new LinkedHashMap<>();

    /** Server identity owning {@link #PAIRS}; a change drops stale pairs silently. */
    private static MinecraftServer activeServer;

    private PortalBridge() {
    }

    // ------------------------------------------------------------------
    // Entry points invoked reflectively by the core shim (compat.IPTickShim)
    // ------------------------------------------------------------------

    /**
     * Server-tick reconciliation entry (INVoked from {@code ServerTickEvent.Post} via
     * the core shim). Creates pairs for newly OPEN IP connections, tears down pairs
     * whose connection vanished or whose BEs left OPEN, and every 100 ticks runs the
     * storage reconcile + orphan-BE reset. Never throws into the tick loop.
     */
    public static void tick(ServerTickEvent.Post event) {
        if (event == null || event.getServer() == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        resetForServer(server);
        if (!IPCompat.isBridgeActive()) {
            // Defensive (the shim already gates): disabling the bridge mid-run tears
            // every pair down through the normal funnel instead of leaking portals.
            for (UUID connId : new ArrayList<>(PAIRS.keySet())) {
                teardownQuietly(connId, server);
            }
            return;
        }
        try {
            tickInternal(server);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP bridge tick failed; skipping this tick", e);
        }
    }

    /**
     * Server-start reconciliation hook (invoked reflectively from the core shim on
     * {@code ServerStartedEvent}): discard persisted connections, close loaded stale
     * gate BEs, and sweep orphan {@code doomgate:} portals from every level's
     * GlobalPortalStorage. Never throws into startup.
     */
    public static void onServerStarted(ServerStartedEvent event) {
        if (event == null || event.getServer() == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        resetForServer(server);
        try {
            int closedBases = 0;
            int discarded = 0;
            if (IPCompat.isBridgeActive()) {
                DoomgateSavedData data = DoomgateSavedData.get(server);
                List<ConnectionRecord> persisted = new ArrayList<>(data.connections());
                for (ConnectionRecord connection : persisted) {
                    closedBases += closeLoadedGateBe(server, connection.srcGateId(), "server-start reconciliation");
                    closedBases += closeLoadedGateBe(server, connection.dstGateId(), "server-start reconciliation");
                }
                discarded = data.removeAllConnections().size();
            }
            // Orphan sweep is independent of ipBridgeEnabled (REVIEW-fix4 LOW):
            // stale doomgate-tagged portals must never survive a restart merely
            // because the bridge config is off (or the shim was resolved while off).
            int swept = PortalReconciler.sweepOrphans(server);
            LOGGER.info("Doomgate IP startup reconciliation: closed {} loaded stale gate(s), "
                            + "discarded {} persisted connection(s), swept {} orphan portal(s)",
                    closedBases, discarded, swept);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP startup reconciliation failed", e);
        }
    }

    /**
     * Server-stop teardown hook (invoked reflectively from the core shim on
     * {@code ServerStoppingEvent} whenever IP is loaded, regardless of
     * {@code ipBridgeEnabled}). Removes every registered pair (both portals and
     * the retained loader by reference) through {@link #teardown} and clears the
     * core {@link IpPairRegistry}. Idempotent and exception-safe: per-pair failures
     * are caught/logged, an outer catch guards the loop, and stop never throws.
     */
    public static void onServerStopping(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            for (UUID connId : new ArrayList<>(PAIRS.keySet())) {
                teardownQuietly(connId, server);
            }
            IpPairRegistry.clear();
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP bridge server-stopping teardown failed", e);
        } finally {
            IpPairRegistry.clear(); // no live pair survives stop, whatever happened above
        }
    }

    // ------------------------------------------------------------------
    // Tick core
    // ------------------------------------------------------------------

    private static void tickInternal(MinecraftServer server) {
        DoomgateSavedData data = DoomgateSavedData.get(server);
        Map<UUID, DesiredPair> desired = new LinkedHashMap<>();
        for (ConnectionRecord connection : new ArrayList<>(data.connections())) {
            if (connection.bridgeMode() != BridgeMode.IP) {
                continue; // FALLBACK records are the fallback teleporter's (§9 single authority)
            }
            try {
                DesiredPair pair = resolveDesired(server, data, connection);
                if (pair != null) {
                    desired.put(connection.connId(), pair);
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate IP bridge skipped connection {}: {}", connection.connId(), e.toString());
            }
        }

        // Teardown funnel: anything registered but no longer desired (record gone,
        // closing, BE not OPEN, endpoint unresolvable this tick).
        for (UUID connId : new ArrayList<>(PAIRS.keySet())) {
            if (!desired.containsKey(connId)) {
                teardownQuietly(connId, server);
            }
        }

        // Create missing pairs; one failure must not block the others.
        for (Map.Entry<UUID, DesiredPair> entry : desired.entrySet()) {
            if (PAIRS.containsKey(entry.getKey())) {
                continue;
            }
            try {
                createPair(server, entry.getKey(), entry.getValue());
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate IP bridge failed to create portal pair for connection {}: {}",
                        entry.getKey(), e.toString());
            }
        }

        // Periodic reconciliation (SPEC §10.4): storage sweep against the active set
        // plus reset of loaded BEs left OPEN/GATEWARM/DIALING without a live record
        // (covers gate chunks that only loaded after server start).
        ServerLevel overworld = server.overworld();
        long now = overworld != null ? overworld.getGameTime() : 0L;
        if (now % RECONCILE_PERIOD_TICKS == 0L) {
            try {
                PortalReconciler.reconcile(server, desired.keySet());
                resetOrphanedGateBEs(server, data);
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate IP bridge periodic reconciliation failed", e);
            }
        }
    }

    /**
     * Resolves a persisted IP record to live endpoints, or null when the pair must
     * not (yet) exist: either level missing, either gate chunk/BE unloaded, either
     * BE unformed/not OPEN/not IP/not under this connection id.
     */
    @Nullable
    private static DesiredPair resolveDesired(MinecraftServer server, DoomgateSavedData data,
                                              ConnectionRecord connection) {
        GateRecord srcRecord = data.findGateById(connection.srcGateId()).orElse(null);
        GateRecord dstRecord = data.findGateById(connection.dstGateId()).orElse(null);
        if (srcRecord == null || dstRecord == null) {
            return null;
        }
        ServerLevel srcLevel = server.getLevel(srcRecord.dimension());
        ServerLevel dstLevel = server.getLevel(dstRecord.dimension());
        if (srcLevel == null || dstLevel == null) {
            return null;
        }
        GateBlockEntity srcBe = masterBe(srcLevel, srcRecord);
        GateBlockEntity dstBe = masterBe(dstLevel, dstRecord);
        if (srcBe == null || dstBe == null) {
            return null;
        }
        if (!isBridgeReady(srcBe, connection.connId()) || !isBridgeReady(dstBe, connection.connId())) {
            return null;
        }
        return new DesiredPair(srcLevel, dstLevel, srcBe, dstBe);
    }

    private static boolean isBridgeReady(GateBlockEntity be, UUID connectionId) {
        return be.isFormed()
                && be.isOpen()
                && be.getBridgeMode() == BridgeMode.IP
                && connectionId.equals(be.getConnectionId())
                && be.getCenter() != null;
    }

    /** Master BE for a registry record, or null when its chunk/BE is not loaded (never force-loads). */
    @Nullable
    private static GateBlockEntity masterBe(ServerLevel level, GateRecord record) {
        BlockPos master = GateDetector.masterPos(record.centerBlock());
        if (!level.isLoaded(master)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(master);
        return be instanceof GateBlockEntity gate ? gate : null;
    }

    // ------------------------------------------------------------------
    // Creation (SPEC §10.3 sequence; spike §§1-5,7,9)
    // ------------------------------------------------------------------

    private static void createPair(MinecraftServer server, UUID connectionId, DesiredPair desired) {
        ServerLevel srcLevel = desired.srcLevel();
        ServerLevel dstLevel = desired.dstLevel();
        GateBlockEntity srcBe = desired.srcBe();
        GateBlockEntity dstBe = desired.dstBe();

        Vec3 srcCenter = Vec3.atCenterOf(srcBe.getCenter());
        Vec3 dstCenter = Vec3.atCenterOf(dstBe.getCenter());
        Facing4 srcFacing = toFacing4(srcBe.getFacing());
        Facing4 dstFacing = toFacing4(dstBe.getFacing());
        if (srcFacing == null || dstFacing == null) {
            throw new IllegalStateException("non-horizontal gate facing src=" + srcBe.getFacing()
                    + " dst=" + dstBe.getFacing());
        }
        FrameRotation rotation = FrameRotation.between(srcFacing, dstFacing);
        DQuaternion rotationQuat = IPFrameRotation.quaternion(rotation);

        Portal a = Portal.ENTITY_TYPE.create(srcLevel);
        if (a == null) {
            throw new IllegalStateException("Portal.ENTITY_TYPE.create returned null for src level "
                    + srcLevel.dimension().location());
        }
        boolean srcAdded = false;
        boolean dstAdded = false;
        boolean loaderAdded = false;
        ChunkLoader loader = null;
        Portal b = null;
        try {
            // Signed frame (spike §2.3): axisW = -right_src makes axisW x axisH equal
            // the src front normal; the reverse portal then lands exactly on the dst
            // frame (axisW_dst = -right_dst, axisH = up, normal = dst front normal).
            a.setOriginPos(srcCenter);
            a.setAxisW(toVec(srcFacing.right()).scale(-1.0));
            a.setAxisH(new Vec3(0.0, 1.0, 0.0));
            a.setWidth(PORTAL_DIAMETER);
            a.setHeight(PORTAL_DIAMETER);
            PortalManipulation.makePortalRound(a, 30); // before reverse: B inherits shape.getReverse()
            a.setIsVisible(false);                     // before reverse: B inherits invisibility (spike §3)
            a.setTeleportable(true);                   // born at OPEN; set-before-add (spike §5, class javadoc)
            a.setTeleportChangesScale(false);          // before reverse: B inherits (spike §5)
            a.setCrossPortalCollisionEnabled(true);
            a.setScaling(1.0);
            a.portalTag = PortalReconciler.tagFor(connectionId); // public field, no setter (spike §2.1)

            PortalAPI.setPortalTransformation(a, dstLevel.dimension(), dstCenter, rotationQuat, 1.0);

            b = PortalAPI.createReversePortal(a);
            if (b == null) {
                throw new IllegalStateException("createReversePortal returned null");
            }

            PortalAPI.addGlobalPortal(srcLevel, a);
            srcAdded = true;
            PortalAPI.addGlobalPortal(dstLevel, b);
            dstAdded = true;

            // Single retained destination loader (SERVER-COMPAT Wave-7 §6.2): the exact
            // instance must be kept because removal matches by reference (spike §7).
            loader = new ChunkLoader(new DimensionalChunkPos(dstLevel.dimension(),
                    new ChunkPos(BlockPos.containing(dstCenter))), CHUNK_LOADER_RADIUS);
            // Flag BEFORE the call (REVIEW-ipbridge §4b LOW): IP adds the loader to
            // its static list first and resolves/marks chunks afterwards, so a throw
            // from addGlobalChunkLoader can still have registered the loader —
            // rollback must attempt removal whenever loader != null.
            loaderAdded = true;
            PortalAPI.addGlobalChunkLoader(server, loader);

            PAIRS.put(connectionId, new PairHandle(connectionId,
                    srcLevel.dimension(), dstLevel.dimension(), srcLevel, dstLevel, a, b, loader));
            // Fail-safe signal (FIX-4): from here on the core fallback teleporter
            // treats this connection as IP-transported (no fallback cover).
            IpPairRegistry.register(connectionId);
            LOGGER.debug("Doomgate IP portal pair created for connection {} ({} -> {}, loader radius {})",
                    connectionId, srcLevel.dimension().location(), dstLevel.dimension().location(),
                    CHUNK_LOADER_RADIUS);
        } catch (RuntimeException e) {
            // Creation is all-or-nothing: unwind whatever already registered so a
            // half-pair (the one-way flaw) can never survive a failed open.
            IpPairRegistry.unregister(connectionId); // never leave a stale active mark (FIX-4)
            if (loaderAdded && loader != null) {
                removeLoaderQuietly(server, loader, connectionId);
            }
            if (dstAdded) {
                removePortalQuietly(server, dstLevel.dimension(), dstLevel, b, connectionId, "dst (rollback)");
            }
            if (srcAdded) {
                removePortalQuietly(server, srcLevel.dimension(), srcLevel, a, connectionId, "src (rollback)");
            }
            throw e;
        }
    }

    // ------------------------------------------------------------------
    // Teardown funnel (SPEC §10.4)
    // ------------------------------------------------------------------

    /**
     * Single teardown path for one connection: removes both global portals and the
     * retained chunk-loader instance (by reference) and clears the pair record.
     * Idempotent (second call is a no-op) and exception-safe per portal.
     *
     * @return true iff a pair was registered (and has now been removed)
     */
    public static boolean teardown(UUID connectionId, MinecraftServer server) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(server, "server");
        PairHandle pair = PAIRS.remove(connectionId); // clear first: double-teardown safe
        // Fail-safe signal (FIX-4): no live pair from this moment on, whatever
        // happens below — the fallback teleporter may cover this connection.
        IpPairRegistry.unregister(connectionId);
        if (pair == null) {
            return false;
        }
        try {
            // Loader removal FIRST (REVIEW-ipbridge §4b LOW): it is by-reference
            // and needs no level resolution, so a throw from server.getLevel /
            // portal removal can no longer skip it and leak entity-ticking tickets.
            if (pair.dstLoader != null) {
                removeLoaderQuietly(server, pair.dstLoader, connectionId);
            }
            removePortalQuietly(server, pair.dstDim, pair.dstLevel, pair.dstPortal, connectionId, "dst");
            removePortalQuietly(server, pair.srcDim, pair.srcLevel, pair.srcPortal, connectionId, "src");
        } finally {
            IpPairRegistry.unregister(connectionId); // belt-and-braces on every exit path
        }
        return true;
    }

    private static void teardownQuietly(UUID connectionId, MinecraftServer server) {
        try {
            teardown(connectionId, server);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP bridge teardown failed for connection {}: {}",
                    connectionId, e.toString());
        }
    }

    private static void removePortalQuietly(MinecraftServer server, ResourceKey<Level> dimension,
                                            @Nullable ServerLevel storedLevel, @Nullable Portal portal,
                                            UUID connectionId, String side) {
        if (portal == null) {
            return;
        }
        // Guard level null/removed: re-resolve against the live server first, and
        // only fall back to the stored level when the dimension lookup yields null
        // on a server that still owns that exact level instance. The lookup itself
        // is inside the try (REVIEW-ipbridge §4b LOW): a throw from
        // server.getLevel must not escape and skip the caller's remaining cleanup.
        try {
            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                level = storedLevel;
            }
            if (level == null) {
                LOGGER.debug("Doomgate IP teardown skipped {} portal for connection {}: level {} unavailable",
                        side, connectionId, dimension.location());
                return;
            }
            PortalAPI.removeGlobalPortal(level, portal);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP teardown failed to remove {} portal for connection {}: {}",
                    side, connectionId, e.toString());
        }
    }

    private static void removeLoaderQuietly(MinecraftServer server, ChunkLoader loader, UUID connectionId) {
        try {
            PortalAPI.removeGlobalChunkLoader(server, loader); // same instance: removal is by reference
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP teardown failed to remove chunk loader for connection {}: {}",
                    connectionId, e.toString());
        }
    }

    // ------------------------------------------------------------------
    // Startup / orphan BE reset (public GateBlockEntity.closeGate only; no BE edits)
    // ------------------------------------------------------------------

    /** Closes one persisted connection's gate BE if loaded and in a closable state. */
    private static int closeLoadedGateBe(MinecraftServer server, UUID gateId, String reason) {
        try {
            GateRecord record = DoomgateSavedData.get(server).findGateById(gateId).orElse(null);
            if (record == null) {
                return 0;
            }
            ServerLevel level = server.getLevel(record.dimension());
            if (level == null) {
                return 0;
            }
            GateBlockEntity be = masterBe(level, record);
            if (be == null) {
                return 0; // chunk not loaded yet: the 100-tick orphan reset catches it later (IP mode)
            }
            GateState state = be.getState();
            if (state == GateState.OPEN || state == GateState.GATEWARM || state == GateState.DIALING) {
                return be.closeGate(reason) ? 1 : 0;
            }
            return 0;
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP startup BE reset failed for gate {}: {}", gateId, e.toString());
            return 0;
        }
    }

    /**
     * Resets loaded BEs stuck in OPEN/GATEWARM/DIALING with no live connection
     * record (post-restart chunks that loaded late). Record-backed gates are never
     * touched, in either bridge mode.
     */
    private static void resetOrphanedGateBEs(MinecraftServer server, DoomgateSavedData data) {
        for (GateRecord record : new ArrayList<>(data.gates())) {
            try {
                ServerLevel level = server.getLevel(record.dimension());
                if (level == null) {
                    continue;
                }
                GateBlockEntity be = masterBe(level, record);
                if (be == null) {
                    continue;
                }
                GateState state = be.getState();
                if (state != GateState.OPEN && state != GateState.GATEWARM && state != GateState.DIALING) {
                    continue;
                }
                UUID connId = be.getConnectionId();
                if (connId != null && data.findConnection(connId).isPresent()) {
                    continue; // live connection (IP or FALLBACK): not an orphan
                }
                be.closeGate("orphan gate reconciliation");
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate IP orphan BE reset failed for gate at {} {}: {}",
                        record.dimension().location(), record.centerBlock(), e.toString());
            }
        }
    }

    // ------------------------------------------------------------------
    // Server identity / test introspection (no IP types in any signature)
    // ------------------------------------------------------------------

    /**
     * Test fixture: adds a minimal valid global portal carrying {@code tag} to
     * {@code level}'s storage (no pair, no loader). Used by the sweep tests to
     * simulate a stale portal left behind by a previous run.
     */
    public static boolean addTaggedPortalForTest(ServerLevel level, String tag) {
        if (level == null || tag == null) {
            return false;
        }
        try {
            Portal portal = Portal.ENTITY_TYPE.create(level);
            if (portal == null) {
                return false;
            }
            Vec3 pos = Vec3.atCenterOf(level.getSharedSpawnPos());
            portal.setOriginPos(pos);
            portal.setAxisW(new Vec3(1.0, 0.0, 0.0));
            portal.setAxisH(new Vec3(0.0, 1.0, 0.0));
            portal.setWidth(1.0);
            portal.setHeight(1.0);
            portal.setDestinationDimension(level.dimension());
            portal.setDestination(pos);
            portal.setIsVisible(false);
            portal.setTeleportable(false);
            portal.portalTag = tag;
            PortalAPI.addGlobalPortal(level, portal);
            return true;
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate IP bridge test portal add failed for tag {}: {}", tag, e.toString());
            return false;
        }
    }

    /** Drops in-memory pairs when the owning server instance changes (restart in one JVM). */
    private static void resetForServer(MinecraftServer server) {
        if (server != activeServer) {
            if (activeServer != null && !PAIRS.isEmpty()) {
                LOGGER.debug("Doomgate IP bridge dropping {} pair record(s) from previous server instance",
                        PAIRS.size());
            }
            PAIRS.clear();
            IpPairRegistry.clear(); // stale marks belong to the previous server (FIX-4)
            activeServer = server;
        }
    }

    /** True iff a portal pair is currently registered for this connection. */
    public static boolean hasPair(UUID connectionId) {
        return connectionId != null && PAIRS.containsKey(connectionId);
    }

    /** Number of currently registered portal pairs. */
    public static int pairCount() {
        return PAIRS.size();
    }

    /** Snapshot of connection ids with a live portal pair. */
    public static Set<UUID> registeredConnectionIds() {
        return new LinkedHashSet<>(PAIRS.keySet());
    }

    /** True iff both portals of the pair report teleportable (server-side live values). */
    public static boolean isPairTeleportable(UUID connectionId) {
        PairHandle pair = connectionId == null ? null : PAIRS.get(connectionId);
        return pair != null && pair.srcPortal.getTeleportable() && pair.dstPortal.getTeleportable();
    }

    /** True iff the pair's destination chunk loader is registered (retained on the pair). */
    public static boolean hasChunkLoader(UUID connectionId) {
        PairHandle pair = connectionId == null ? null : PAIRS.get(connectionId);
        return pair != null && pair.dstLoader != null;
    }

    /** Count of {@code doomgate:}-tagged portals in one level's global-portal storage. */
    public static int taggedPortalCount(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        return PortalReconciler.taggedPortalCount(level);
    }

    /** Count of portals in one level tagged for exactly this connection. */
    public static int taggedPortalCount(ServerLevel level, UUID connectionId) {
        if (level == null || connectionId == null) {
            return 0;
        }
        return PortalReconciler.taggedPortalCount(level, connectionId);
    }

    // ------------------------------------------------------------------
    // Small adapters
    // ------------------------------------------------------------------

    private static Vec3 toVec(io.github.lo3chan.doomgate.travel.Vec3d v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    @Nullable
    private static Facing4 toFacing4(Direction facing) {
        return switch (facing) {
            case NORTH -> Facing4.NORTH;
            case EAST -> Facing4.EAST;
            case SOUTH -> Facing4.SOUTH;
            case WEST -> Facing4.WEST;
            default -> null;
        };
    }
}
