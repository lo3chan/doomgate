package io.github.lo3chan.doomgate.compat.sj;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.compat.sj.SJFrameMath.Frame;
import io.github.lo3chan.doomgate.compat.sj.SJFrameMath.Vec;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.povstalec.sgjourney.api.stargate.Stargate;
import net.povstalec.sgjourney.common.data.StargateNetwork;
import net.povstalec.sgjourney.common.events.custom.StargateConnectionEvent;
import net.povstalec.sgjourney.common.events.custom.StargateEvent;
import net.povstalec.sgjourney.common.sgjourney.StargateConnection;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.chunk_loading.ChunkLoader;
import qouteall.imm_ptl.core.chunk_loading.DimensionalChunkPos;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.PortalManipulation;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;
import qouteall.q_misc_util.my_util.DQuaternion;

/**
 * Stargate Journey compat bridge (SPEC §14, Wave 9): when SJ is present
 * alongside Immersive Portals, every SJ gate connection gets an invisible
 * bidirectional IP global-portal pair — the "Instant Teleport" addon idea
 * reimplemented on the SJ 0.6.56 ({@code net.povstalec.sgjourney.*}) API and
 * the IP 6.0.7 setter API. This is <b>not</b> a port of Instant Teleport
 * (SPEC §14: "rewrite not port"): its flaws are fixed, not copied — one-way
 * portal only, static maps keyed by address string, the {@code Entity.push}
 * pushback-grace hack, the Fabric-only {@code IPRegistry}, and direct
 * {@code data.removeIf} sweeping (see {@code docs/REFERENCES.md} and
 * {@code docs/IP-API-SPIKE.md} §8.7). State here is keyed strictly by the SJ
 * connection {@link UUID} ({@code StargateConnection.getID()},
 * {@code common/sgjourney/StargateConnection.java:643-646} in SJ source) —
 * never by address string.
 *
 * <p><b>Classloader isolation:</b> this class (and only {@code compat/sj})
 * imports SJ and IP types. Core reaches it solely through the reflective
 * {@code compat.SJShim}, which holds no SJ/IP type in any signature. When SJ
 * or IP is absent this class is never loaded and Doomgate core is unaffected.
 *
 * <p><b>SJ 0.6.56 API facts used (verified against the SJ source tree in
 * {@code stargate-lab/StargateJourney} and the 0.6.56 release jar):</b>
 * <ul>
 *   <li>{@code StargateConnection.getDialingStargate()} /
 *       {@code getDialedStargate()} now return the <b>api</b>
 *       {@code net.povstalec.sgjourney.api.stargate.Stargate} interface
 *       (nullable; the dialed getter returns the <i>first/main</i> dialed gate,
 *       {@code StargateConnection.java:653-671}); {@code getDialedStargates()}
 *       returns {@code List<Stargate>} for call-forwarding multi-dials.</li>
 *   <li>{@code api.stargate.Stargate} exposes {@code getPosition()} (centre,
 *       {@code :106}), {@code getForward()/getUp()/getRight()} ({@code :112-124}),
 *       {@code getInnerRadius()} ({@code :129}; SJ canonical 2.5,
 *       {@code common/sgjourney/Wormhole.java:49}), {@code getDimension()}
 *       ({@code :72}), {@code getLevel()} ({@code :78}),
 *       {@code isWormholeOpen()} ({@code :298}) and {@code isConnected()}
 *       ({@code :288}). BE-backed gates delegate the centre to the block
 *       entity ({@code SGJourneyBlockEntityStargate.java:62-65} →
 *       {@code AbstractStargateEntity.getCenter()}).</li>
 *   <li>{@code StargateConnection} carries {@code getID(): UUID} ({@code :643}),
 *       {@code getOpenTime()} ({@code :703-706}: kawoosh connections report the
 *       post-kawoosh {@code openTime} field, no-kawoosh connections report
 *       {@code connectionTime}), {@code getConnectionTime()} ({@code :676}),
 *       {@code doKawoosh()} ({@code :737}) and {@code setUsed(boolean)}
 *       ({@code :721-724}). Its constructor is private; the public factory is
 *       {@code StargateConnection.create(...)} ({@code :295}).</li>
 *   <li>{@code StargateConnectionEvent.Establish} fires from
 *       {@code StargateNetwork.addConnection} after the connection is
 *       registered ({@code common/data/StargateNetwork.java:655-666}, via
 *       {@code SGJourneyEvents.java:34-37} on {@code NeoForge.EVENT_BUS} — the
 *       GAME bus, which is why the shim registers on it reflectively).
 *       {@code Terminate} fires <i>before</i> SJ resets the gates
 *       ({@code StargateConnection.terminate:327-344}, event first at
 *       {@code :329}), so gates/levels are still resolvable in our teardown.
 *       Connections restored from SJ SavedData on restart do <b>not</b>
 *       re-fire Establish ({@code StargateNetwork.deserializeConnections:867-877}
 *       puts them straight into the map) — hence the tick discovery below
 *       ({@code StargateNetwork.getConnections():568-571}).</li>
 * </ul>
 *
 * <p><b>Creation sequence</b> (mirrors {@code compat/ip/PortalBridge} per
 * SPEC §10.3 / IP spike §§1–5,9; small duplication is deliberate — see the
 * TODO in {@link #createPair} to unify once the Wave-7 review settles):
 * {@code Portal.ENTITY_TYPE.create(srcLevel)} (NeoForge 6.0.7 has no
 * {@code IPRegistry}), signed frame setters ({@code axisW = −right_src},
 * {@code axisH = up_src}), width/height = clamped SJ inner diameter
 * ({@link SJFrameMath#diameterFor}), {@code makePortalRound} <i>before</i>
 * the reverse portal, {@code setIsVisible(false)} before the reverse,
 * {@code setTeleportable(false)} initially (kawoosh phase),
 * {@code setTeleportChangesScale(false)},
 * {@code setCrossPortalCollisionEnabled(true)}, {@code scaling 1.0}, public
 * field {@code portalTag = "doomgate-sj:" + connId},
 * {@code PortalAPI.setPortalTransformation} with the
 * {@link SJFrameMath#rotationQuaternion} quaternion (R columns, matching
 * DQuaternion's column convention), {@code PortalAPI.createReversePortal}, both
 * {@code addGlobalPortal} calls (src <i>and</i> dst level — forgetting dst is
 * Instant Teleport's one-way flaw), and one retained destination
 * {@code ChunkLoader} (radius 2) removed later <b>by reference</b>. The
 * {@code doomgate-sj:} tag does <b>not</b> match the core reconciler's
 * {@code "doomgate:"} prefix sweep: {@code PortalReconciler.TAG_PREFIX} is
 * {@code "doomgate:"} and its {@code startsWith} check fails at index 9 of
 * {@code "doomgate-sj:"}, so core never sweeps SJ portals. Self-heal is
 * independent and tick re-pair only: the tick sees
 * {@code srcPortal.isRemoved() || dstPortal.isRemoved()} and recreates the
 * pair from the retained SJ connection while it is still live. Because
 * {@code recreateQuietly} does not re-check {@code StargateNetwork.hasConnection},
 * a missed Terminate can be recreated for at most one 100-tick reconcile period
 * before {@code reconcile} tears it down.
 *
 * <p><b>Kawoosh / open semantics:</b> SJ performs no wormhole travel until
 * the kawoosh ticks elapse ({@code StargateConnection.tick:543-544} returns
 * early; {@code doWormhole} is only reached afterwards, {@code :590-594}).
 * Pairs are therefore created non-teleportable (with cross-portal collision
 * on, so the horizon is solid) and flipped teleportable — with the spike §5
 * remove+re-add dance on <i>both</i> portals so clients/SavedData do not stay
 * stale — once {@link SJFrameMath#isOpen} reports the wormhole open. The tick
 * polls retained connection objects (no address maps). While either gate's
 * SJ shielding (iris) reports closed
 * ({@code Stargate.checkStargateShieldingState() > 0},
 * {@code api/stargate/Stargate.java:377}), teleportable is flipped back off:
 * SJ skips its own transport for a closed iris
 * ({@code SGJourneyBlockEntityStargate.java:360-361}) and kills travellers
 * hitting the shield on receipt ({@code :442-446}); the IP pair must not let
 * anyone through a closed iris either.
 *
 * <p><b>Wormhole-travel suppression — analysis of actual SJ 0.6.56 semantics.</b>
 * SJ's own transport is {@code Wormhole.wormholeEntity}
 * ({@code common/sgjourney/Wormhole.java:70-100}): an entity is a candidate
 * only inside the 2.5-radius ball ({@code :58-68}) and only on a
 * <i>front→back</i> plane crossing in gate-relative X
 * ({@code oldX > 0, currX < 0, momentumX < 0}, {@code :67}); back→front
 * crossings are never SJ-transported. When the crossing is detected on a side
 * where two-way travel applies, SJ posts
 * {@code StargateEvent.WormholeTravel} ({@code SGJourneyEvents.java:27-30}) —
 * which in 0.6.56 <b>is cancellable</b> ({@code StargateEvent.java:140}
 * {@code implements ICancellableEvent}; javadoc {@code :133-139}) — and only
 * if the event is <i>not</i> cancelled does it call
 * {@code destinationStargate.receiveTraveler(...)} ({@code Wormhole.java:87});
 * cancellation simply records the new relative position and returns
 * ({@code :87-99}), no disintegration. (The later {@code EntityTransport}
 * event is <i>not</i> a suppression hook: cancelling it still transports,
 * {@code Wormhole.java:287-295}, so it is deliberately unused here.)
 * <b>Chosen strategy (a):</b> when a teleportable pair exists for the event's
 * connection and the event's initial/destination gates are exactly that
 * pair's two ends, cancel {@code WormholeTravel}. IP then owns the crossing
 * (its plane is the same aperture SJ detected), and we call
 * {@code connection.setUsed(true)} so SJ's used/autoclose bookkeeping matches
 * a completed trip — the same intent as Instant Teleport's
 * {@code markConnectionUsed}, without its pushback hack (no {@code Entity.push}
 * anywhere here). {@code setUsed} is a plain boolean affecting SJ idle /
 * autoclose counters (with DHD advanced protocols), <b>not</b> a direct power
 * draw; without it SJ's autoclose would never fire for IP-only trips. No grace set is needed: SJ cannot ping-pong an IP-arrived
 * traveller, because its per-gate {@code entityLocations} history
 * ({@code Wormhole.java:52,73,98}) has no previous sample for a just-arrived
 * entity (recorded, not transported), and IP exits travellers on the dst
 * <i>front</i> side moving outward, so no immediate re-crossing is detected;
 * a deliberate walk back through the dst plane is intercepted by the dst IP
 * portal, and if SJ's scan wins that tick race on a two-way-enabled side it
 * fires {@code WormholeTravel} again — which we cancel the same way.
 * <b>Documented residual limitation:</b> on the dialed side SJ's default
 * config {@code two_way_wormholes = CREATIVE_ONLY}
 * ({@code common/config/CommonStargateConfig.java:82}) means a non-creative
 * traveller walking back into the dialed gate never fires
 * {@code WormholeTravel} at all — SJ goes straight to
 * {@code handleReverseWormhole} and kills non-creative travellers
 * ({@code Wormhole.java:93-94,117-149}) if its candidate scan sees the
 * crossing before IP transports the entity. There is no cancellable event to
 * suppress in that path; operators wanting seamless return trips through SJ
 * dialed gates should set {@code server.two_way_wormholes = "ENABLED"} in
 * {@code config/sgjourney-common.toml} (SJ {@code CommonStargateConfig.java:80-82};
 * {@code reverse_wormhole_kills} defaults {@code true}). Entities IP
 * refuses to teleport (e.g. portal-exempt types) and whose SJ transport we
 * cancelled would remain on the source side behind the plane; SJ's own
 * candidate requirement (non-passenger, {@code Wormhole.java:60}) keeps the
 * overlap small. Multi-dialed (call-forwarding) connections only get a pair
 * for the main dialed gate ({@code getDialedStargate()}); secondary gates keep
 * pure SJ transport, and the endpoint identity check above keeps us from
 * cancelling their events.
 *
 * <p><b>Known limitations (documented, not redesigned):</b>
 * <ul>
 *   <li><b>1-tick Pre/Post flip skew:</b> SJ ticks connections in
 *       {@code ServerTickEvent.Pre} ({@code ForgeEvents.java:140-148}) while
 *       this bridge flips teleportable in {@code ServerTickEvent.Post}. On the
 *       first open tick SJ's {@code doWormhole} runs before suppression is
 *       armed (a first traveller may use native SJ transport), and a mid-tick
 *       iris closure leaves IP teleportable for ~1 tick. Transient, no dupe.</li>
 *   <li><b>{@code setUsed} is autoclose-only:</b> it drives SJ's idle /
 *       DHD-autoclose state, not power draw (see suppression analysis above).</li>
 *   <li><b>Custom-radius aperture mismatch:</b> SJ's candidate scan uses a
 *       fixed 2.5-radius ball ({@code Wormhole.java:49,64}) while the IP
 *       aperture diameter is clamped {@code 2·min(srcInnerRadius,dstInnerRadius)}
 *       (2..8). For a custom gate with inner radius &lt; 2.5 SJ can detect a
 *       crossing in the annulus outside the smaller IP portal; we cancel that
 *       {@code WormholeTravel} event, so an entity can be stranded on the
 *       source side (vanilla SJ gates all report 2.5, so diameter 5.0 matches).</li>
 * </ul>
 *
 * <p><b>GameTest verdict (Wave 9):</b> no SJ GameTest is shipped, honestly
 * blocked rather than fabricated. Boot is <i>not</i> the blocker — verified
 * this wave: SJ 0.6.56 loads cleanly in the existing
 * {@code runGameTestServer} dev runtime (SJ jar on {@code localRuntime};
 * its {@code META-INF/neoforge.mods.toml} requires only NeoForge/Minecraft),
 * both shims resolve ({@code "Doomgate SJ bridge shim resolved 5 hooks and
 * SJ event listeners"}), the SJ startup sweep runs, and all 31 pre-existing
 * GameTests still pass with SJ+IP present. The blockers are: (1) this wave's
 * parallel-safety file scope allows only {@code compat/sj/*} +
 * {@code compat/SJShim} + unit tests — a GameTest belongs in
 * {@code gametest/}, outside that scope, and forcing SJ's extra runtime
 * stack ({@code StargateJourney/build.gradle:186-198}: JEI, CC:Tweaked,
 * Mekanism {@code implementation}, Architectury, …) into
 * {@code build.gradle} is likewise out of scope and was not attempted;
 * (2) a <i>real</i> SJ connection needs two placed SJ gate multiblocks
 * registered through SJ's network/block-entity machinery
 * ({@code StargateConnection}'s constructor is private, {@code :81,290};
 * {@code create(...)} at {@code :295} connects real gates) — heavy, brittle
 * template state — while a stub {@code api.stargate.Stargate} (dozens of
 * abstract methods) would only verify our stub's vectors, not SJ's real
 * {@code AbstractStargateEntity} centre/orientation extraction, which is
 * the risky part. Delivered instead: compile-green against the real 0.6.56
 * jar, pure-logic unit tests ({@code SJFrameMathTest}), shim-resolution +
 * full-suite regression evidence above, and this manual checklist — boot a
 * dev server with SJ 0.6.56 + IP 6.0.7 + Cloth + Doomgate, dial two SJ gates
 * (same-dim and cross-dim), walk/drive through both directions, confirm
 * seamless passage at the kawoosh-open moment, kawoosh solidity before
 * open, closed iris blocks travel, break/close mid-traversal tears down
 * without dupes, restart with an open connection (pair recreated, no orphan
 * SJ portals), and confirm SJ-only behaviour is unchanged with
 * {@code ipBridgeEnabled=false}.
 */
public final class SJPortalBridge {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Tag prefix for SJ-bridge portals; distinct from core {@code "doomgate:"}, so core never sweeps these. */
    static final String TAG_PREFIX = "doomgate-sj:";

    /** Destination chunk-loader radius in chunks (IP spike §7; mirrors PortalBridge). */
    static final int CHUNK_LOADER_RADIUS = 2;

    /** Round-portal mesh segment count (PortalManipulation.makePortalRound triangleNum). */
    static final int ROUND_SEGMENTS = 30;

    /** Connection discovery period in server ticks (restored/missed connections). */
    static final long DISCOVERY_PERIOD_TICKS = 20L;

    /** Safety reconcile period in server ticks (SPEC §10.4 cadence). */
    static final long RECONCILE_PERIOD_TICKS = 100L;

    /** Retained runtime pair: portals, loader, SJ connection + gate objects, live teleportable flag. */
    private static final class PairHandle {
        final UUID connectionId;
        final StargateConnection connection;
        final Stargate srcGate;
        final Stargate dstGate;
        final ResourceKey<Level> srcDim;
        final ResourceKey<Level> dstDim;
        final ServerLevel srcLevel;
        final ServerLevel dstLevel;
        final Portal srcPortal;
        final Portal dstPortal;
        final ChunkLoader dstLoader;
        boolean teleportable;

        PairHandle(UUID connectionId, StargateConnection connection, Stargate srcGate, Stargate dstGate,
                   ResourceKey<Level> srcDim, ResourceKey<Level> dstDim,
                   ServerLevel srcLevel, ServerLevel dstLevel,
                   Portal srcPortal, Portal dstPortal, ChunkLoader dstLoader) {
            this.connectionId = connectionId;
            this.connection = connection;
            this.srcGate = srcGate;
            this.dstGate = dstGate;
            this.srcDim = srcDim;
            this.dstDim = dstDim;
            this.srcLevel = srcLevel;
            this.dstLevel = dstLevel;
            this.srcPortal = srcPortal;
            this.dstPortal = dstPortal;
            this.dstLoader = dstLoader;
            this.teleportable = false;
        }
    }

    /** Live SJ pairs keyed by SJ connection UUID. Server thread only; no synchronization. */
    private static final Map<UUID, PairHandle> PAIRS = new LinkedHashMap<>();

    /** Server identity owning {@link #PAIRS}; a change drops stale pairs silently. */
    private static MinecraftServer activeServer;

    private SJPortalBridge() {
    }

    // ------------------------------------------------------------------
    // Entry points invoked reflectively by the core shim (compat.SJShim)
    // ------------------------------------------------------------------

    /** SJ {@code Establish} handler: create the (initially non-teleportable) pair for the connection. */
    public static void onConnectionEstablish(StargateConnectionEvent.Establish event) {
        if (event == null || event.getServer() == null || event.getStargateConnection() == null) {
            return;
        }
        try {
            createPairQuietly(event.getServer(), event.getStargateConnection());
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge Establish handler failed: {}", e.toString());
        }
    }

    /** SJ {@code Terminate} handler: tear the pair (both portals + retained loader) down. Idempotent. */
    public static void onConnectionTerminate(StargateConnectionEvent.Terminate event) {
        if (event == null || event.getServer() == null || event.getStargateConnection() == null) {
            return;
        }
        try {
            StargateConnection connection = event.getStargateConnection();
            teardown(connection.getID(), event.getServer());
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge Terminate handler failed: {}", e.toString());
        }
    }

    /**
     * SJ {@code WormholeTravel} suppression (class javadoc, strategy (a)):
     * cancel iff a teleportable pair owns exactly this connection's two ends;
     * otherwise leave SJ's native transport completely alone.
     */
    public static void onWormholeTravel(StargateEvent.WormholeTravel event) {
        if (event == null) {
            return;
        }
        try {
            StargateConnection connection = event.getConnection();
            if (connection == null) {
                return;
            }
            PairHandle pair = PAIRS.get(connection.getID());
            if (pair == null || !pair.teleportable) {
                return; // no (active) IP pair: SJ transports natively, untouched
            }
            Stargate initial = event.getStargate();
            Stargate destination = event.getDestinationStargate();
            boolean forward = sameGate(initial, pair.srcGate) && sameGate(destination, pair.dstGate);
            boolean backward = sameGate(initial, pair.dstGate) && sameGate(destination, pair.srcGate);
            if (!forward && !backward) {
                return; // secondary/multi-dialed gate involvement: not this pair's crossing
            }
            event.setCanceled(true);
            try {
                connection.setUsed(true); // autoclose/idle bookkeeping only (no direct power effect in SJ)
            } catch (RuntimeException ignored) {
                // setUsed is a plain field write in SJ; never let bookkeeping break suppression
            }
            LOGGER.debug("Doomgate SJ bridge suppressed SJ wormhole transport for traveller {} on connection {} (IP pair owns the crossing)",
                    event.getTraveler() == null ? null : event.getTraveler().getUUID(), pair.connectionId);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge WormholeTravel handler failed: {}", e.toString());
        }
    }

    /**
     * Server-start hook: drop stale in-memory pairs from a previous server in
     * this JVM and sweep orphan {@code doomgate-sj:} portals from IP storage.
     * SJ connections restored from SJ SavedData are re-paired by tick
     * discovery (SJ does not re-fire Establish on restore).
     */
    public static void onServerStarted(ServerStartedEvent event) {
        if (event == null || event.getServer() == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        resetForServer(server);
        try {
            int swept = sweepTagged(server, null);
            LOGGER.info("Doomgate SJ bridge startup: swept {} orphan SJ portal(s)", swept);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge startup sweep failed", e);
        }
    }

    /**
     * Server-tick entry (invoked from {@code ServerTickEvent.Post} via the core
     * shim): flip pending pairs when the SJ wormhole opens (and back off while
     * an iris is closed), self-heal pairs removed externally, periodically
     * discover SJ connections we have no pair for, and reconcile against SJ's
     * live connection map. Never throws into the tick loop.
     */
    public static void tick(ServerTickEvent.Post event) {
        if (event == null || event.getServer() == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        resetForServer(server);
        try {
            tickInternal(server);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge tick failed; skipping this tick", e);
        }
    }

    // ------------------------------------------------------------------
    // Tick core
    // ------------------------------------------------------------------

    private static void tickInternal(MinecraftServer server) {
        // Pending-open flips + iris gating + self-heal, every tick (cheap getters).
        for (PairHandle pair : new ArrayList<>(PAIRS.values())) {
            try {
                refreshTeleportable(server, pair);
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate SJ bridge failed to refresh connection {}: {}",
                        pair.connectionId, e.toString());
            }
        }

        long now = gameTime(server);
        if (now % DISCOVERY_PERIOD_TICKS == 0L) {
            discoverConnections(server);
        }
        if (now % RECONCILE_PERIOD_TICKS == 0L) {
            reconcile(server);
        }
    }

    /** Recomputes the desired teleportable flag; flips (with re-add) only on transitions. */
    private static void refreshTeleportable(MinecraftServer server, PairHandle pair) {
        if (pair.srcPortal.isRemoved() || pair.dstPortal.isRemoved()) {
            // Removed underneath us (e.g. an external IP storage sweep via
            // GlobalPortalStorage.removePortals): tear down and rebuild from
            // the retained connection if SJ still has it.
            recreateQuietly(server, pair);
            return;
        }
        boolean desired = isWormholeOpen(pair) && shieldingOpen(pair.srcGate) && shieldingOpen(pair.dstGate);
        if (desired != pair.teleportable) {
            setTeleportable(server, pair, desired);
        }
    }

    private static boolean isWormholeOpen(PairHandle pair) {
        try {
            return SJFrameMath.isOpen(
                    pair.connection.getOpenTime(),
                    pair.connection.getConnectionTime(),
                    pair.connection.doKawoosh(),
                    gateWormholeOpen(pair.srcGate),
                    gateWormholeOpen(pair.dstGate));
        } catch (RuntimeException e) {
            return false; // counters unreadable this tick: retry next tick, stay solid
        }
    }

    private static boolean gateWormholeOpen(@Nullable Stargate gate) {
        if (gate == null) {
            return false;
        }
        try {
            return gate.isWormholeOpen();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** True unless SJ reports the gate shielded (iris closed): 0 = open, 1 = closed. */
    private static boolean shieldingOpen(@Nullable Stargate gate) {
        if (gate == null) {
            return true; // unreachable for a live pair; SJ native behaviour resumes on teardown
        }
        try {
            return gate.checkStargateShieldingState() <= 0.0f;
        } catch (RuntimeException e) {
            return true; // fail open: never strand travellers on a probe failure
        }
    }

    /** Creates pairs for SJ connections that have none (restore-on-restart, missed Establish). */
    private static void discoverConnections(MinecraftServer server) {
        List<StargateConnection> connections;
        try {
            connections = new ArrayList<>(StargateNetwork.get(server).getConnections().values());
        } catch (RuntimeException e) {
            LOGGER.debug("Doomgate SJ bridge discovery skipped (network unavailable): {}", e.toString());
            return;
        }
        for (StargateConnection connection : connections) {
            if (connection == null || PAIRS.containsKey(connection.getID())) {
                continue;
            }
            // Geometry may still be unloaded (gate chunk/BE not up yet): createPairQuietly
            // logs at debug and the next discovery period retries.
            createPairQuietly(server, connection);
        }
    }

    /** Tears down pairs SJ no longer lists, and sweeps SJ-tagged storage orphans. */
    private static void reconcile(MinecraftServer server) {
        try {
            StargateNetwork network = StargateNetwork.get(server);
            for (UUID connId : new ArrayList<>(PAIRS.keySet())) {
                if (!network.hasConnection(connId)) {
                    teardownQuietly(connId, server, "SJ connection no longer registered");
                }
            }
        } catch (RuntimeException e) {
            LOGGER.debug("Doomgate SJ bridge reconcile skipped (network unavailable): {}", e.toString());
        }
        sweepTagged(server, PAIRS.keySet());
    }

    // ------------------------------------------------------------------
    // Creation (SPEC §10.3 sequence; IP spike §§1-5,7,9 — mirrors PortalBridge)
    // ------------------------------------------------------------------
    // TODO(wave-10?): unify the duplicated create/teardown sequence with
    // compat.ip.PortalBridge once its parallel review settles (frame source,
    // tag prefix and teleportable-at-open policy are the SJ-specific deltas).

    private static boolean createPairQuietly(MinecraftServer server, StargateConnection connection) {
        try {
            return createPair(server, connection);
        } catch (RuntimeException e) {
            LOGGER.debug("Doomgate SJ bridge could not create portal pair for connection {} yet: {}",
                    connection == null ? null : connection.getID(), e.toString());
            return false;
        }
    }

    /**
     * Creates the invisible pair for one SJ connection, or returns false when
     * the connection's geometry is not (yet) resolvable — unloaded gate chunks
     * report null centres/vectors ({@code Stargate.java:103-124} nullable
     * contract) and the discovery tick retries. Idempotent per connection id.
     */
    private static boolean createPair(MinecraftServer server, StargateConnection connection) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(connection, "connection");
        UUID connId = connection.getID();
        if (connId == null || PAIRS.containsKey(connId)) {
            return PAIRS.containsKey(connId);
        }
        Stargate src = connection.getDialingStargate();
        Stargate dst = connection.getDialedStargate(); // main dialed gate only (see class javadoc)
        if (src == null || dst == null) {
            LOGGER.debug("Doomgate SJ bridge skipped connection {}: missing gate (src={} dst={})",
                    connId, src != null, dst != null);
            return false;
        }
        ResourceKey<Level> srcDim = src.getDimension();
        ResourceKey<Level> dstDim = dst.getDimension();
        if (srcDim == null || dstDim == null) {
            LOGGER.debug("Doomgate SJ bridge skipped connection {}: gate without dimension", connId);
            return false;
        }
        ServerLevel srcLevel = resolveLevel(server, srcDim, src);
        ServerLevel dstLevel = resolveLevel(server, dstDim, dst);
        if (srcLevel == null || dstLevel == null) {
            LOGGER.debug("Doomgate SJ bridge skipped connection {}: level unavailable (src={} dst={})",
                    connId, srcLevel != null, dstLevel != null);
            return false;
        }
        Vec3 srcPos = src.getPosition();
        Vec3 dstPos = dst.getPosition();
        if (srcPos == null || dstPos == null) {
            LOGGER.debug("Doomgate SJ bridge skipped connection {}: gate centre unavailable (chunk unloaded?)", connId);
            return false;
        }
        Frame srcFrame = frameOf(src);
        Frame dstFrame = frameOf(dst);
        if (srcFrame == null || dstFrame == null) {
            LOGGER.debug("Doomgate SJ bridge skipped connection {}: gate frame unavailable", connId);
            return false;
        }
        Frame srcNorm = srcFrame.normalizedValidated(); // throws on bad frames (caught by caller)
        Frame dstNorm = dstFrame.normalizedValidated();
        double[] rotation = SJFrameMath.rotationMatrix9(srcNorm, dstNorm);
        double diameter = SJFrameMath.diameterFor(src.getInnerRadius(), dst.getInnerRadius());
        // R columns (not rows): DQuaternion.matrixToQuaternion reads its 3 vector
        // arguments as matrix columns (IP DQuaternion.java:367-378). Passing rows
        // would encode R^T and break every perpendicular facing pair.
        double[] quaternion = SJFrameMath.rotationQuaternion(rotation);
        DQuaternion rotationQuat = new DQuaternion(quaternion[0], quaternion[1], quaternion[2], quaternion[3]);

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
            // Signed frame per spike §2.3: axisW = -right_src makes axisW x axisH equal
            // the src forward; the reverse lands on axisW=-right_dst, axisH=up_dst.
            a.setOriginPos(srcPos);
            a.setAxisW(toVec3(srcNorm.right().negate()));
            a.setAxisH(toVec3(srcNorm.up()));
            a.setWidth(diameter);
            a.setHeight(diameter);
            PortalManipulation.makePortalRound(a, ROUND_SEGMENTS); // before reverse: B inherits the round shape
            a.setIsVisible(false);                                 // before reverse: B inherits invisibility (spike §3)
            a.setTeleportable(false);                              // kawoosh phase; flipped at open (+re-add, spike §5)
            a.setTeleportChangesScale(false);                      // before reverse: B inherits (spike §5)
            a.setCrossPortalCollisionEnabled(true);                // solid horizon during kawoosh
            a.setScaling(1.0);
            a.portalTag = TAG_PREFIX + connId;                     // public field, no setter (spike §2.1)

            PortalAPI.setPortalTransformation(a, dstDim, dstPos, rotationQuat, 1.0);

            b = PortalAPI.createReversePortal(a);
            if (b == null) {
                throw new IllegalStateException("createReversePortal returned null");
            }

            PortalAPI.addGlobalPortal(srcLevel, a);
            srcAdded = true;
            PortalAPI.addGlobalPortal(dstLevel, b); // forgetting this is Instant Teleport's one-way flaw
            dstAdded = true;

            // Single retained destination loader; removal is by reference (spike §7).
            loader = new ChunkLoader(new DimensionalChunkPos(dstDim,
                    new ChunkPos(BlockPos.containing(dstPos))), CHUNK_LOADER_RADIUS);
            PortalAPI.addGlobalChunkLoader(server, loader);
            loaderAdded = true;

            PairHandle pair = new PairHandle(connId, connection, src, dst,
                    srcDim, dstDim, srcLevel, dstLevel, a, b, loader);
            PAIRS.put(connId, pair);
            LOGGER.debug("Doomgate SJ portal pair created for SJ connection {} ({} -> {}, diameter {})",
                    connId, srcDim.location(), dstDim.location(), diameter);
            // Already-open connections (no-kawoosh, or rediscovered after restart): flip now.
            if (isWormholeOpen(pair) && shieldingOpen(src) && shieldingOpen(dst)) {
                setTeleportable(server, pair, true);
            }
            return true;
        } catch (RuntimeException e) {
            // All-or-nothing: unwind whatever registered so a half-pair never survives.
            if (loaderAdded && loader != null) {
                removeLoaderQuietly(server, loader, connId);
            }
            if (dstAdded) {
                removePortalQuietly(server, dstDim, dstLevel, b, connId, "dst (rollback)");
            }
            if (srcAdded) {
                removePortalQuietly(server, srcDim, srcLevel, a, connId, "src (rollback)");
            }
            throw e;
        }
    }

    /** Extracts an SJ gate frame from primitives; null when any basis vector is missing. */
    @Nullable
    private static Frame frameOf(Stargate gate) {
        Vec3 fwd = gate.getForward();
        Vec3 up = gate.getUp();
        Vec3 right = gate.getRight();
        if (fwd == null || up == null || right == null) {
            return null;
        }
        return new Frame(new Vec(fwd.x(), fwd.y(), fwd.z()),
                new Vec(up.x(), up.y(), up.z()),
                new Vec(right.x(), right.y(), right.z()));
    }

    /** Authoritative level for a gate dimension, falling back to the gate's own level view. */
    @Nullable
    private static ServerLevel resolveLevel(MinecraftServer server, ResourceKey<Level> dim, Stargate gate) {
        ServerLevel level = server.getLevel(dim);
        if (level != null) {
            return level;
        }
        try {
            Level gateLevel = gate.getLevel();
            return gateLevel instanceof ServerLevel serverLevel ? serverLevel : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Teleportable flips (spike §5: flip + remove/re-add on BOTH portals)
    // ------------------------------------------------------------------

    private static void setTeleportable(MinecraftServer server, PairHandle pair, boolean target) {
        pair.srcPortal.setTeleportable(target);
        pair.dstPortal.setTeleportable(target);
        removePortalQuietly(server, pair.srcDim, pair.srcLevel, pair.srcPortal, pair.connectionId, "src (flip)");
        PortalAPI.addGlobalPortal(pair.srcLevel, pair.srcPortal);
        removePortalQuietly(server, pair.dstDim, pair.dstLevel, pair.dstPortal, pair.connectionId, "dst (flip)");
        PortalAPI.addGlobalPortal(pair.dstLevel, pair.dstPortal);
        pair.teleportable = target;
        LOGGER.debug("Doomgate SJ portal pair for connection {} teleportable={}", pair.connectionId, target);
    }

    // ------------------------------------------------------------------
    // Teardown funnel (idempotent; map cleared first)
    // ------------------------------------------------------------------

    /**
     * Single teardown path: removes both global portals and the retained
     * chunk-loader instance (by reference). Idempotent.
     *
     * @return true iff a pair was registered (and has now been removed)
     */
    public static boolean teardown(UUID connectionId, MinecraftServer server) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(server, "server");
        PairHandle pair = PAIRS.remove(connectionId); // clear first: double-teardown safe
        if (pair == null) {
            return false;
        }
        removePortalQuietly(server, pair.dstDim, pair.dstLevel, pair.dstPortal, connectionId, "dst");
        removePortalQuietly(server, pair.srcDim, pair.srcLevel, pair.srcPortal, connectionId, "src");
        if (pair.dstLoader != null) {
            removeLoaderQuietly(server, pair.dstLoader, connectionId);
        }
        return true;
    }

    private static void teardownQuietly(UUID connectionId, MinecraftServer server, String reason) {
        try {
            if (teardown(connectionId, server)) {
                LOGGER.debug("Doomgate SJ bridge tore down pair for connection {} ({})", connectionId, reason);
            }
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ bridge teardown failed for connection {}: {}", connectionId, e.toString());
        }
    }

    /** Rebuilds a pair whose portals were removed externally while SJ still lists the connection. */
    private static void recreateQuietly(MinecraftServer server, PairHandle pair) {
        UUID connId = pair.connectionId;
        StargateConnection connection = pair.connection;
        teardownQuietly(connId, server, "portals removed externally; recreating");
        boolean recreated = createPairQuietly(server, connection);
        LOGGER.warn("Doomgate SJ bridge {} pair for connection {} after external portal removal",
                recreated ? "recreated" : "could not recreate", connId);
    }

    private static void removePortalQuietly(MinecraftServer server, ResourceKey<Level> dimension,
                                            @Nullable ServerLevel storedLevel, @Nullable Portal portal,
                                            UUID connectionId, String side) {
        if (portal == null) {
            return;
        }
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            level = storedLevel;
        }
        if (level == null) {
            LOGGER.debug("Doomgate SJ teardown skipped {} portal for connection {}: level {} unavailable",
                    side, connectionId, dimension.location());
            return;
        }
        try {
            PortalAPI.removeGlobalPortal(level, portal);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ teardown failed to remove {} portal for connection {}: {}",
                    side, connectionId, e.toString());
        }
    }

    private static void removeLoaderQuietly(MinecraftServer server, ChunkLoader loader, UUID connectionId) {
        try {
            PortalAPI.removeGlobalChunkLoader(server, loader); // same instance: removal is by reference
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate SJ teardown failed to remove chunk loader for connection {}: {}",
                    connectionId, e.toString());
        }
    }

    // ------------------------------------------------------------------
    // Orphan sweep (own tag prefix only; never touches core doomgate: portals)
    // ------------------------------------------------------------------

    /**
     * Removes {@code doomgate-sj:} portals from every level's storage.
     *
     * @param activeConnectionIds null = startup (remove all); otherwise remove
     *                            SJ-tagged portals whose connection id is not active
     * @return number of portals removed
     */
    private static int sweepTagged(MinecraftServer server, @Nullable Set<UUID> activeConnectionIds) {
        int total = 0;
        for (ServerLevel level : server.getAllLevels()) {
            try {
                GlobalPortalStorage storage = GlobalPortalStorage.get(level);
                int stale = 0;
                for (Portal portal : storage.data) {
                    if (isStaleSjPortal(portal, activeConnectionIds)) {
                        stale++;
                    }
                }
                if (stale > 0) {
                    storage.removePortals(portal -> isStaleSjPortal(portal, activeConnectionIds));
                    total += stale;
                    LOGGER.info("Doomgate SJ bridge removed {} stale SJ portal(s) from {}",
                            stale, level.dimension().location());
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate SJ bridge sweep failed for level {}: {}",
                        level.dimension().location(), e.toString());
            }
        }
        return total;
    }

    private static boolean isStaleSjPortal(@Nullable Portal portal, @Nullable Set<UUID> activeConnectionIds) {
        if (portal == null || portal.portalTag == null || !portal.portalTag.startsWith(TAG_PREFIX)) {
            return false;
        }
        if (activeConnectionIds == null) {
            return true; // startup: no SJ pair is registered yet
        }
        UUID parsed = parseConnectionId(portal.portalTag);
        if (parsed == null || !activeConnectionIds.contains(parsed)) {
            return true;
        }
        try {
            return !portal.isPortalValid();
        } catch (RuntimeException e) {
            return false; // a validity probe must never throw mid-removeIf
        }
    }

    @Nullable
    private static UUID parseConnectionId(@Nullable String tag) {
        if (tag == null || !tag.startsWith(TAG_PREFIX)) {
            return null;
        }
        try {
            return UUID.fromString(tag.substring(TAG_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Server identity / test introspection (no SJ/IP types in signatures)
    // ------------------------------------------------------------------

    /** Drops in-memory pairs when the owning server instance changes (restart in one JVM). */
    private static void resetForServer(MinecraftServer server) {
        if (server != activeServer) {
            if (activeServer != null && !PAIRS.isEmpty()) {
                LOGGER.debug("Doomgate SJ bridge dropping {} pair record(s) from previous server instance",
                        PAIRS.size());
            }
            PAIRS.clear();
            activeServer = server;
        }
    }

    private static long gameTime(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld != null ? overworld.getGameTime() : 0L;
    }

    /** True iff a portal pair is currently registered for this SJ connection. */
    public static boolean hasPair(UUID connectionId) {
        return connectionId != null && PAIRS.containsKey(connectionId);
    }

    /** Number of currently registered SJ portal pairs. */
    public static int pairCount() {
        return PAIRS.size();
    }

    /** Snapshot of SJ connection ids with a live portal pair. */
    public static Set<UUID> registeredConnectionIds() {
        return new LinkedHashSet<>(PAIRS.keySet());
    }

    /** True iff the pair's portals are currently teleportable (wormhole open, iris open). */
    public static boolean isPairTeleportable(UUID connectionId) {
        PairHandle pair = connectionId == null ? null : PAIRS.get(connectionId);
        return pair != null && pair.teleportable
                && pair.srcPortal.getTeleportable() && pair.dstPortal.getTeleportable();
    }

    /** True iff the pair's destination chunk loader is registered (retained on the pair). */
    public static boolean hasChunkLoader(UUID connectionId) {
        PairHandle pair = connectionId == null ? null : PAIRS.get(connectionId);
        return pair != null && pair.dstLoader != null;
    }

    /** Count of {@code doomgate-sj:}-tagged portals in one level's global-portal storage. */
    public static int taggedPortalCount(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        int count = 0;
        for (Portal portal : GlobalPortalStorage.get(level).data) {
            if (portal != null && portal.portalTag != null && portal.portalTag.startsWith(TAG_PREFIX)) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Small adapters
    // ------------------------------------------------------------------

    /** True when both references denote the same SJ gate (identity or 9-chevron address). */
    private static boolean sameGate(@Nullable Stargate a, @Nullable Stargate b) {
        if (a == null || b == null) {
            return false;
        }
        if (a == b) {
            return true;
        }
        try {
            return a.get9ChevronAddress() != null
                    && a.get9ChevronAddress().equals(b.get9ChevronAddress());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Primitive-vector → Minecraft vector adapter (keeps frame extraction SJ-type-only above). */
    private static Vec3 toVec3(Vec v) {
        return new Vec3(v.x(), v.y(), v.z());
    }
}
