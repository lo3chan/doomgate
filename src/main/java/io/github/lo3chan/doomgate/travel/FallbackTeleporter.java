package io.github.lo3chan.doomgate.travel;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.IpPairRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/**
 * Live fallback (instant-teleport) transport wiring the pure Wave-6a travel
 * core into Minecraft entities (SPEC §9, REVIEW-travel §4 obligations 1-12).
 *
 * <p><b>Activation (single authority, SPEC §9):</b> a connection is transported
 * here only when its persisted record and both master BEs agree on its bridge
 * mode ({@link BridgeMode#FALLBACK}, or {@code IP} under the pair-less
 * fail-safe cover below), both BEs are formed+OPEN under the same
 * connection id, and the post-load {@code fallbackTeleportEnabled} server
 * config is on. Config values are read with the same try/catch pattern as
 * {@code GateBlockEntity} (never during construction; on the server thread
 * each tick). {@code IP} connections with a live portal pair are ignored
 * entirely — Wave 7 owns them.
 *
 * <p><b>Fail-safe cover for pair-less IP connections (FIX-4,
 * REVIEW-ipbridge §5 HIGH):</b> an {@code IP} connection with <i>no</i> active
 * pair in {@link IpPairRegistry} (shim resolve failure, pair creation throwing
 * every tick, or the bridge disabled mid-run) would otherwise be a
 * walk-through hole: the gate renders OPEN but nothing transports. Such a
 * connection therefore becomes fallback-eligible here once both gates have
 * been observed OPEN without a pair for {@link #IP_FAILSAFE_GRACE_TICKS}
 * (20t — long enough not to fight a pair being created in the same tick
 * window as OPEN, short enough to close the hole promptly). Eligibility is
 * re-checked per tick (registry lookup in the caller loop) and again per
 * direction before scanning, so a pair created after the grace window wins
 * immediately from the next tick. If the shim never resolves, the registry
 * stays empty and fallback covers the connection permanently. <b>Residual
 * race (accepted):</b> an entity exactly at the plane during the single tick
 * a late pair is created could in principle be acted on by both transports
 * (IP checks during entity movement, fallback on Post tick); the 20t grace
 * plus per-tick recheck shrink the overlap to that creation tick only.
 *
 * <p><b>Tick model:</b> driven by {@link TravelServerTicker} on
 * {@code ServerTickEvent.Post}, i.e. after entity ticks, so the segment
 * {@code prevPost -> currPost} is exactly one tick of travel. Entities have
 * no prev-position API, so this class keeps its own
 * {@code UUID -> (frameKey, pos)} table for the root vehicle of every scanned
 * entity. First sight in a frame seeds only (no crossing is inferred); a
 * stale entry from another gate never false-crosses; entries for entities
 * that leave every scanned volume are pruned at the end of the tick, which
 * bounds the map by the currently-scanned population. After a successful
 * teleport the entry is re-seeded immediately in the destination frame at
 * the (possibly anti-suffocation-adjusted) exit point, so a traveller can
 * never instantly re-cross back on a stale source-frame segment.
 *
 * <p><b>Fast-crossing prefilter (REVIEW-teleporter obligation #6):</b> the
 * per-tick entity query uses the true influence box (±4.5) <i>expanded
 * along the gate normal only</i> by {@link #MAX_STEP} (64 blocks), so an
 * entity moving up to 64 blocks/tick through the plane (core-tested at 50)
 * is observed on the tick it was seeded. Before {@link CrossingMath} runs,
 * the segment {@code prev -> curr} must additionally intersect the TRUE
 * unexpanded influence volume (slab test) — that intersection is the
 * perf guard keeping the sweep off entities that merely pass through the
 * long thin scan box beside the ring. Entities moving faster than
 * {@link #MAX_STEP} between ticks may tunnel undetected (documented
 * limit; see the constant). Perf note: per OPEN FALLBACK direction per
 * tick the scan box is 9 × 9 × 137 blocks (normal-facing gates), i.e.
 * entity-chunk lookups over ~9 chunks; cost scales with live entities in
 * those chunks, not with box volume directly.
 *
 * <p><b>External-teleport invalidation (REVIEW-teleporter §4 MAJOR):</b>
 * an entity seeded on one side of the plane and moved to the other side
 * by other means within one tick (ender pearl, {@code /tp}, waystone
 * warp) must NOT false-cross. Evidence from the 1.21.1 sources jar
 * ({@code Entity.java}): {@code moveTo(...)} → {@code setOldPosAndRot()}
 * and {@code absMoveTo(...)} pin {@code xo/yo/zo} (and {@code xOld/...})
 * to the DESTINATION, while normal movement ({@code move()} → {@code
 * setPos} → {@code setPosRaw}) never touches {@code xo/yo/zo}, and
 * {@code setPos} alone doesn't either. So {@code xo ≈ curr} with
 * {@code xo ≉ prev} identifies a moveTo-family write as the last position
 * write of the tick. Two exclusions where vanilla pins {@code xo} every
 * tick regardless: {@code ServerPlayer} roots and roots carrying a player
 * passenger (the connection tick {@code absMoveTo(firstGood...)} /
 * vehicle {@code absMoveTo} — {@code ServerGamePacketListenerImpl}), and
 * {@code ItemEntity}/{@code ExperienceOrb} whose tick pins
 * {@code xo = getX()} at tick start (indistinguishable from a pin).
 * Complement for those and for {@code setPos}-based teleports: a
 * displacement {@code |curr − prev| > MAX_STEP} is never trusted as a
 * one-tick segment (re-seed instead). Residuals, documented: short
 * ({@code ≤ MAX_STEP}) player teleports across the plane and
 * {@code setPos}-based mod teleports can still false-cross; a teleport
 * to the seeded position itself is harmless ({@code xo == prev}, and
 * {@code d0 == d1} never crosses); a pearl landing inside the influence
 * then walking across crosses legitimately (seeded at the landing spot).
 *
 * <p><b>Crossing:</b> strict {@link CrossingMath} segment test only — the
 * removed SPEC {@code |d1| < 0.05} in-plane clause is deliberately NOT
 * reintroduced (wave-6a-r erratum). An entity spawned exactly on the plane
 * moving off it crosses at {@code t=0} per core semantics; a stationary /
 * parallel in-plane entity never crosses ({@code d0 == d1}); standing
 * in-plane entities are additionally held by the 20-tick cooldown + the
 * post-teleport seeding above. Rejected crossings (blocked exit /
 * unavailable destination) keep the normal prev=current seeding in the
 * source frame — documented choice: the entity is already past the plane,
 * so the same crossing cannot re-fire next tick; it retries cleanly only
 * if it genuinely re-crosses. Rejections never acquire a cooldown.
 *
 * <p><b>Teleport mechanics (signatures verified in the 1.21.1 sources jar):</b>
 * <ul>
 *   <li>Only the root vehicle is processed/teleported once
 *       ({@link Entity#getRootVehicle()}); passengers are skipped as
 *       independent crossers and carried by vanilla
 *       {@code teleportPassengers()}. Same-dimension vehicle+passenger
 *       travel therefore works positionally. <b>Passenger camera
 *       (obligation #11, limitation):</b> passenger yaw/head rotations —
 *       notably a player passenger's camera — are NOT rotated by the
 *       frame transform; the rider keeps its pre-crossing yaw until its
 *       next movement packet / vehicle resync corrects it (one-tick view
 *       snap possible; manual-test item, do not half-fix by rotating
 *       passengers here — vanilla {@code teleportPassengers} re-seats them
 *       via {@code positionRider} after the root move). Cross-dimension
 *       vehicle travel drops passengers — vanilla {@code Entity.teleportTo}
 *       unrides in the cross-dimension branch (and {@code ServerPlayer}
 *       calls {@code stopRiding}) — likewise deferred/documented.</li>
 *   <li><b>Wide entities / point crossing (obligation #7, SPEC §9.1
 *       point model):</b> crossing is tested on the root's position POINT
 *       (feet centre), not its AABB. An entity wider than 1 block (iron
 *       golem 1.4, ravager 1.95) therefore triggers only when its CENTRE
 *       crosses the plane within the 3.25 travel radius: partial-body
 *       overlap (e.g. a golem whose leading edge is 0.2 past the plane
 *       while its centre is still in front) does not trigger early, and
 *       body parts can visually clip ring blocks near the aperture edge
 *       — by design per §9.1, asserted as-is by
 *       {@code fallbackWideEntityCentreCrossing}. No leading-edge sweep:
 *       offsetting the crossing point along the normal would corrupt the
 *       §9.3 exit lateral/offset math. The exit anti-suffocation test
 *       DOES use the full root AABB, so a wide entity whose exit is
 *       genuinely blocked is rejected (no teleport) rather than clipped
 *       into the destination ring.</li>
 *   <li>Players: {@code ServerPlayer.teleportTo(ServerLevel, x, y, z,
 *       newYaw, oldPitch)}; generic entities:
 *       {@code Entity.teleportTo(ServerLevel, x, y, z, Set.of(), newYaw,
 *       oldPitch)}. The {@code RelativeMovement} set is empty because the
 *       1.21.1 implementation ignores it entirely (both branches perform an
 *       absolute {@code moveTo}) — there is no DELTA member; X/Y/Z/Y_ROT/
 *       X_ROT only exist for the client-position packet, which the
 *       ServerPlayer overload handles with an empty (absolute) set.</li>
 *   <li>Yaw = old yaw + {@link FrameRotation#mcYawDeltaDegrees()} (NEVER the
 *       SPEC {@code toYRot} shorthand, always 180° off — wave-6a-r erratum),
 *       pitch passed unchanged for both crossing sides. {@code yRotO}/
 *       {@code xRotO}/{@code yHeadRot}/{@code yBodyRot} are pinned to the new
 *       rotations to avoid interpolation spin (obligation #1).</li>
 *   <li>Velocity is the entity's true delta-movement (explicit-velocity
 *       {@link CrossingMath#sweep} overload, obligation #3), transformed by
 *       the core, then applied to the effective entity after teleport
 *       (cross-dimension generic teleports create a new instance, resolved
 *       by UUID in the destination level).</li>
 *   <li>{@code ItemEntity} age/pickupDelay: captured before teleport.
 *       Same-dimension teleports keep the instance (values untouched) and
 *       cross-dimension teleports preserve them through vanilla
 *       {@code restoreFrom} NBT (ItemEntity saves Age/PickupDelay) — there
 *       is no public age setter and no pickup-delay getter in 1.21.1, so if
 *       the resulting item somehow lost its pickup delay entirely it is
 *       restored to the vanilla default delay; exact intra-tick delay is
 *       otherwise preserved by vanilla. Projectile shooter/owner UUID is
 *       captured and likewise preserved by {@code restoreFrom} (Projectile
 *       saves Owner); it is only re-applied if the owner was actually lost
 *       and can be resolved in the destination level.</li>
 * </ul>
 *
 * <p><b>Anti-suffocation (§9.3):</b> the root's AABB moved to the exit point
 * is tested with {@code ServerLevel.noBlockCollision(null, box)} (the
 * entity argument is null so the test is purely block shapes on the
 * destination level, including for cross-dimension exits); on collision it
 * steps along exitDir in 0.5 steps up to 3 blocks, then tries +1Y (at the
 * stepped position, then at the base exit); still blocked rejects the
 * crossing with no teleport, no damage and no cooldown.
 *
 * <p><b>Sable isolation (SERVER-COMPAT §6 Wave-6b):</b> before any sweep, a
 * root entity that {@link SableGuard} reports sable-associated (contained
 * in a sub-level plot — position is plot coordinates — or tracking a ship)
 * is skipped: no teleport, no damage, prev-position refreshed in the
 * source frame, debug-throttled log. The guard is reflective-only: a
 * no-op ONLY when sable is absent, and fail-CLOSED (treats every entity
 * as contained, skipping transport) when sable is present but its
 * reflective API drifted — see {@link SableGuard} (REVIEW-teleporter §3).
 * It applies to players too (the §9.3
 * player overload is not sable-wrapped). Consequently the
 * velocity-transform question for ship-standing entities never arises in
 * fallback mode (SERVER-COMPAT §6b-5).
 *
 * <p><b>Cooldowns:</b> {@link TravelCooldowns} keyed by root-vehicle UUID,
 * checked before sweeping and acquired (20 ticks, game time of the source
 * level) only after a successful teleport; mirrored into
 * {@code DoomgateSavedData} runtime cooldowns (exit gate id) per SPEC §8.
 * While cooling, prev-position is still refreshed in the current frame so
 * post-cooldown segments are never stale. Server-thread only; one instance
 * per {@link MinecraftServer} (owned by {@link TravelServerTicker}).
 *
 * <p><b>Destination load + reject feedback (obligations #9/#12):</b>
 * endpoint resolution force-loads the master chunk synchronously
 * ({@code Level.getChunkAt}, one chunk on the server thread — cheap map
 * hit once loaded) before rejecting, so a just-unloaded destination gate
 * reconnects instead of silently refusing. Rejections are logged at INFO
 * throttled per key (200t) plus the existing debug-throttled detail, and
 * a {@code ServerPlayer} root whose crossing is refused at the exit
 * (blocked/teleport-failed) gets a throttled (20t) action-bar
 * {@code message.doomgate.gate_offline} ("That gate is offline.").
 * Direction-level endpoint failures (peer closed/unresolvable) are
 * logged but produce no per-player message — no crossing was detected,
 * so there is no specific player to notify (documented residual).
 */
public final class FallbackTeleporter {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 20 ticks, SPEC §9.3. */
    static final long COOLDOWN_TICKS = TravelCooldowns.DEFAULT_COOLDOWN_TICKS;

    /**
     * Fail-safe grace (ticks) for pair-less {@code IP} connections: fallback
     * cover starts only after both gates have been observed formed+OPEN with
     * no active pair in {@link IpPairRegistry} for this long (FIX-4). 20t
     * (1s) covers the same-tick pair-creation window without leaving the
     * walk-through hole open for long; if no pair ever appears the cover is
     * simply permanent from then on.
     */
    static final long IP_FAILSAFE_GRACE_TICKS = 20L;

    /** Influence half-extent: aperture radius 3.5 + 1 block margin (§9.1), all axes. */
    private static final double INFLUENCE_HALF_EXTENT = 4.5;

    /**
     * Fast-crossing prefilter bound (blocks/tick): the per-tick scan box is
     * expanded along the gate normal by this much, prev-positions are
     * maintained inside the expanded zone, and segments longer than this
     * are distrusted (re-seeded, see external-move invalidation). 64
     * covers the pure core's 50 blocks/tick swept case with headroom —
     * vanilla elytra/projectile speeds are far below it; only modded or
     * hacked velocities exceed it, and those may tunnel undetected
     * (documented limit). Cost is linear in this value along one axis.
     */
    private static final double MAX_STEP = 64.0;

    /** Squared-distance epsilon for the {@code xo ≈ curr} pin test (moveTo copies doubles exactly). */
    private static final double XO_EPSILON_SQ = 1.0e-8;

    /** Anti-suffocation step along exitDir, 0.5-block increments up to 3 blocks (§9.3). */
    private static final double ANTI_SUFF_STEP = 0.5;
    private static final double ANTI_SUFF_MAX_STEP = 3.0;

    /** Identity of one gate frame for prev-position seeding (gate id + dim + center + facing). */
    private record FrameKey(UUID gateId, ResourceKey<Level> dimension, BlockPos centerBlock, Direction facing) {
    }

    /** One tick-old position sample, tagged with the frame it was taken in. */
    private record PrevEntry(FrameKey frame, Vec3d pos) {
    }

    /** A resolved connection endpoint: registry record + live master BE + frame. */
    private record Endpoint(GateRecord record, GateBlockEntity be, ServerLevel level,
                            GateFrame frame, FrameKey key) {
    }

    private final TravelCooldowns cooldowns = new TravelCooldowns();
    private final Map<UUID, PrevEntry> prevByEntity = new HashMap<>();
    /** Throttles repeated reject/offline debug logs (obligation #12). */
    private final Map<String, Long> lastRejectLogTick = new HashMap<>();
    /** Throttles INFO reject logs to once per 200 ticks per key (obligations #9/#12). */
    private final Map<String, Long> lastInfoLogTick = new HashMap<>();
    /** Throttles per-player action-bar gate-offline feedback (20t per player). */
    private final Map<UUID, Long> lastPlayerFeedbackTick = new HashMap<>();
    /**
     * Fail-safe grace clock: connection id -> canonical (overworld) game time
     * when the pair-less OPEN state was first observed by this teleporter.
     * Entry exists only while an {@code IP} connection has no active pair;
     * pruned to live connections each tick.
     */
    private final Map<UUID, Long> ipPairAbsentSince = new HashMap<>();

    // ------------------------------------------------------------------
    // Entry point (called from TravelServerTicker on ServerTickEvent.Post)
    // ------------------------------------------------------------------

    /** One server tick of fallback transport. Never throws into the tick loop. */
    public void tick(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        try {
            tickInternal(server);
        } catch (RuntimeException e) {
            LOGGER.warn("Doomgate fallback transport tick failed; skipping this tick", e);
        }
    }

    private void tickInternal(MinecraftServer server) {
        DoomgateSavedData data = DoomgateSavedData.get(server);
        ServerLevel overworld = server.overworld();
        long canonicalNow = overworld != null ? overworld.getGameTime() : 0L;
        cooldowns.pruneExpired(canonicalNow);
        data.pruneTravelCooldowns(canonicalNow);
        pruneRejectLogTicks(canonicalNow);

        if (!configBoolean(DoomgateConfig.FALLBACK_TELEPORT_ENABLED, false)) {
            prevByEntity.clear();
            return;
        }

        List<ConnectionRecord> connections = new ArrayList<>(data.connections());
        if (connections.isEmpty()) {
            prevByEntity.clear();
            ipPairAbsentSince.clear();
            return;
        }

        Set<UUID> processedRootsThisTick = new HashSet<>();
        Set<UUID> seenRootsThisTick = new HashSet<>();
        Set<UUID> currentConnIds = new HashSet<>();

        for (ConnectionRecord connection : connections) {
            currentConnIds.add(connection.connId());
            if (connection.bridgeMode() == BridgeMode.IP) {
                // Fail-safe eligibility is re-checked EVERY tick before any
                // scan (FIX-4): a live pair owns this connection (Wave 7,
                // §9 single authority); a pair-less IP connection is a
                // cover candidate, with the 20t OPEN grace enforced per
                // direction in processDirection.
                if (IpPairRegistry.isActive(connection.connId())) {
                    ipPairAbsentSince.remove(connection.connId());
                    continue;
                }
            } else if (connection.bridgeMode() != BridgeMode.FALLBACK) {
                continue;
            } else {
                ipPairAbsentSince.remove(connection.connId());
            }
            Optional<GateRecord> srcRecord = data.findGateById(connection.srcGateId());
            Optional<GateRecord> dstRecord = data.findGateById(connection.dstGateId());
            if (srcRecord.isEmpty() || dstRecord.isEmpty()) {
                continue;
            }
            // Both directions of the same connection in this tick; the
            // per-tick dedupe set makes double-processing impossible.
            processDirection(server, data, connection, srcRecord.get(), dstRecord.get(),
                    canonicalNow, processedRootsThisTick, seenRootsThisTick);
            processDirection(server, data, connection, dstRecord.get(), srcRecord.get(),
                    canonicalNow, processedRootsThisTick, seenRootsThisTick);
        }
        // Bound the grace clock: forget connections that no longer exist.
        ipPairAbsentSince.keySet().retainAll(currentConnIds);

        // Bound growth: forget entities that left every scanned influence
        // (teleported entities were added to seenRoots when re-seeded at dst).
        prevByEntity.keySet().retainAll(seenRootsThisTick);
    }

    // ------------------------------------------------------------------
    // One direction of one connection: scan src influence, transport crossers
    // ------------------------------------------------------------------

    private void processDirection(
            MinecraftServer server,
            DoomgateSavedData data,
            ConnectionRecord connection,
            GateRecord srcRecord,
            GateRecord dstRecord,
            long canonicalNow,
            Set<UUID> processedRootsThisTick,
            Set<UUID> seenRootsThisTick) {

        Endpoint src = resolveEndpoint(server, srcRecord);
        Endpoint dst = resolveEndpoint(server, dstRecord);
        if (src == null || dst == null) {
            String key = "endpoint-unresolvable-" + connection.connId();
            infoReject(server, key, "conn=" + connection.connId() + " endpoint-unresolvable src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            debugReject(server, "conn=" + connection.connId() + " endpoint-unresolvable src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            return;
        }
        // Per-direction pair recheck (FIX-4, belt-and-braces on top of the
        // caller-loop check): a pair registered since the loop test owns this
        // connection from here on; drop any grace clock so a later teardown
        // and re-cover re-arms the full grace window.
        boolean ipFailSafeCover = connection.bridgeMode() == BridgeMode.IP
                && !IpPairRegistry.isActive(connection.connId());
        if (connection.bridgeMode() == BridgeMode.IP && !ipFailSafeCover) {
            ipPairAbsentSince.remove(connection.connId());
            return; // live IP pair transports this connection (§9 single authority)
        }
        // Destination validation (§9.1): peer formed + OPEN, same connection,
        // and each BE's mode agreeing with the record mode (FALLBACK records
        // require FALLBACK BEs as before; IP fail-safe cover requires IP BEs).
        if (!src.be().isFormed() || !src.be().isOpen()
                || !dst.be().isFormed() || !dst.be().isOpen()
                || !connection.connId().equals(src.be().getConnectionId())
                || !connection.connId().equals(dst.be().getConnectionId())
                || src.be().getBridgeMode() != connection.bridgeMode()
                || dst.be().getBridgeMode() != connection.bridgeMode()) {
            String key = "endpoint-not-open-" + connection.connId();
            infoReject(server, key, "conn=" + connection.connId() + " endpoint-not-open src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            debugReject(server, "conn=" + connection.connId() + " endpoint-not-open src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            return;
        }
        if (ipFailSafeCover) {
            // Grace clock starts at the first pair-less OPEN observation
            // (both directions share it via the connection id). Before the
            // window elapses we must not fight a pair being created in the
            // same tick window as OPEN.
            long since = ipPairAbsentSince.computeIfAbsent(connection.connId(), k -> canonicalNow);
            if (canonicalNow - since < IP_FAILSAFE_GRACE_TICKS) {
                return;
            }
            debugReject(server, "conn=" + connection.connId()
                    + " IP fail-safe cover active (no pair in IpPairRegistry for >= "
                    + IP_FAILSAFE_GRACE_TICKS + "t OPEN)");
        } else {
            ipPairAbsentSince.remove(connection.connId());
        }

        ServerLevel srcLevel = src.level();
        long gameTime = srcLevel.getGameTime();
        // Fast-crossing prefilter (#6): scan the true influence box expanded
        // along the normal by MAX_STEP so entities moving up to 64 b/t are
        // observed/seeded; the TRUE box gates the sweep via segment test.
        AABB scanBox = influenceAabb(src.frame(), INFLUENCE_HALF_EXTENT + MAX_STEP);
        AABB trueInfluence = influenceAabb(src.frame(), INFLUENCE_HALF_EXTENT);

        List<Entity> candidates = srcLevel.getEntitiesOfClass(Entity.class, scanBox, entity ->
                entity.isAlive() && !entity.isRemoved()
                        && !(entity instanceof ArmorStand)
                        && !(entity instanceof Player player && player.isSpectator()));

        for (Entity entity : candidates) {
            try {
                processEntity(server, data, src, dst, entity, gameTime,
                        processedRootsThisTick, seenRootsThisTick, trueInfluence);
            } catch (IllegalArgumentException e) {
                // Non-finite positions/velocities are guarded before sweep;
                // anything else IllegalArgument is a per-entity data problem.
                LOGGER.warn("Doomgate fallback skipped entity {} at {}: {}", entity.getUUID(), src.key(), e.toString());
                prevByEntity.remove(entity.getUUID());
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate fallback skipped entity {} at {}: {}", entity.getUUID(), src.key(), e.toString());
            }
        }
    }

    private void processEntity(
            MinecraftServer server,
            DoomgateSavedData data,
            Endpoint src,
            Endpoint dst,
            Entity entity,
            long gameTime,
            Set<UUID> processedRootsThisTick,
            Set<UUID> seenRootsThisTick,
            AABB trueInfluence) {

        if (entity.isPassenger()) {
            return; // root vehicle is the (only) crosser; vanilla carries passengers
        }
        Entity root = entity.getRootVehicle();
        UUID rootId = root.getUUID();
        if (!processedRootsThisTick.add(rootId)) {
            seenRootsThisTick.add(rootId); // e.g. arrived/teleported this tick: keep its dst seed
            return;
        }
        seenRootsThisTick.add(rootId);

        Vec3d currPos = toVec3d(root.position());
        Vec3d velocity = toVec3d(root.getDeltaMovement());
        if (!isFinite(currPos) || !isFinite(velocity)) {
            debugReject(server, "nonfinite entity=" + rootId + " gate=" + src.key().gateId());
            prevByEntity.remove(rootId);
            return;
        }

        // Sable isolation (SERVER-COMPAT §6b-1): never transport a
        // sub-level-contained/tracking root (players included). Refresh
        // prev so leaving the ship later starts from a fresh segment.
        if (SableGuard.isSableAssociated(root)) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            debugReject(server, "sable-associated entity=" + rootId + " gate=" + src.key().gateId());
            return;
        }

        // Cooldown gate (obligation #4): refresh prev so the first segment
        // after expiry is fresh, then suppress any sweep this tick.
        if (cooldowns.isCooling(rootId, gameTime)) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            return;
        }

        PrevEntry prev = prevByEntity.get(rootId);
        if (prev == null || !prev.frame().equals(src.key())) {
            // First sight in this frame (or stale entry from another gate):
            // seed only — never infer a crossing without a same-frame segment.
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            return;
        }

        // External-teleport invalidation (REVIEW-teleporter §4): if the
        // entity was repositioned by other means this tick (xo pinned to
        // curr by a moveTo-family write, or an implausibly long one-tick
        // displacement), prev->curr is not a walked segment — re-seed.
        if (wasExternallyMoved(root, prev.pos(), currPos)) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            debugReject(server, "external-move-reseed entity=" + rootId + " gate=" + src.key().gateId());
            return;
        }

        // Fast-crossing perf prefilter (#6): only segments entering the
        // TRUE influence volume can produce a crossing (the crossing point
        // lies inside ±4.5); skip the sweep for passers-by in the scan box.
        if (!segmentIntersectsAabb(prev.pos(), currPos, trueInfluence)) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            return;
        }

        Optional<CrossingMath.CrossingResult> crossedOpt;
        try {
            crossedOpt = CrossingMath.sweep(src.frame(), dst.frame(), prev.pos(), currPos, velocity);
        } catch (IllegalArgumentException e) {
            prevByEntity.remove(rootId);
            debugReject(server, "sweep-rejected entity=" + rootId + " gate=" + src.key().gateId() + " " + e.getMessage());
            return;
        }
        if (crossedOpt.isEmpty()) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            return;
        }
        CrossingMath.CrossingResult crossing = crossedOpt.get();

        Vec3d exitPosRaw = crossing.exitPos();
        Vec3d exitDirVec = dst.frame().normal().scale(-crossing.side());
        Vec3 adjustedExit = findFreeExit(dst.level(), root, exitPosRaw, exitDirVec);
        if (adjustedExit == null) {
            // Reject: no teleport, no damage, no cooldown. Documented seeding
            // choice: prev = curr in the source frame (entity is past the
            // plane, so this segment cannot re-fire; a genuine re-crossing
            // retries cleanly).
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            infoReject(server, "exit-blocked-" + rootId + "-" + dst.key().gateId(),
                    "exit-blocked entity=" + rootId + " gate=" + src.key().gateId()
                            + " dst=" + dst.key().gateId());
            debugReject(server, "exit-blocked entity=" + rootId + " gate=" + src.key().gateId()
                    + " dst=" + dst.key().gateId());
            notifyGateOffline(root, gameTime);
            return;
        }

        float oldYaw = root.getYRot();
        float oldPitch = root.getXRot();
        float newYaw = normalizeYaw(oldYaw + (float) crossing.rotation().mcYawDeltaDegrees());
        Vec3 exitVelocity = toMcVec3(crossing.exitVelocity());

        boolean teleported = executeTeleport(dst.level(), root, adjustedExit, exitVelocity, newYaw, oldPitch);
        if (!teleported) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            infoReject(server, "teleport-failed-" + rootId + "-" + dst.key().gateId(),
                    "teleport-failed entity=" + rootId + " dst=" + dst.key().gateId());
            debugReject(server, "teleport-failed entity=" + rootId + " dst=" + dst.key().gateId());
            notifyGateOffline(root, gameTime);
            return;
        }

        // Success only now: acquire cooldown (20t) + mirror into SavedData (§8).
        cooldowns.tryAcquire(rootId, gameTime, COOLDOWN_TICKS);
        data.setTravelCooldown(rootId, gameTime, dst.record().id());

        // Seed prev in the DESTINATION frame at the actual exit point.
        prevByEntity.put(rootId, new PrevEntry(dst.key(), toVec3d(adjustedExit)));
    }

    // ------------------------------------------------------------------
    // Teleport mechanics
    // ------------------------------------------------------------------

    /**
     * Performs the actual entity move. Returns false only when vanilla
     * refuses the cross-dimension generic teleport (entity type cannot be
     * created in the destination level).
     */
    private static boolean executeTeleport(ServerLevel dstLevel, Entity root, Vec3 exitPos,
                                           Vec3 exitVelocity, float newYaw, float oldPitch) {
        // ItemEntity captures (see class docs for why vanilla itself preserves them).
        Integer itemAgeBefore = null;
        boolean itemHadPickupDelay = false;
        if (root instanceof ItemEntity item) {
            itemAgeBefore = item.getAge();
            itemHadPickupDelay = item.hasPickUpDelay();
        }
        UUID shooterBefore = root instanceof Projectile projectile && projectile.getOwner() != null
                ? projectile.getOwner().getUUID() : null;

        Entity effective;
        if (root instanceof ServerPlayer player) {
            player.teleportTo(dstLevel, exitPos.x, exitPos.y, exitPos.z, newYaw, oldPitch);
            player.setYHeadRot(newYaw);
            effective = player;
        } else {
            boolean ok = root.teleportTo(dstLevel, exitPos.x, exitPos.y, exitPos.z,
                    Set.of(), newYaw, oldPitch);
            if (!ok) {
                return false;
            }
            Entity inDst = dstLevel.getEntity(root.getUUID());
            effective = inDst != null ? inDst : root; // same-dimension: same instance
            effective.setYHeadRot(newYaw);
        }

        effective.setDeltaMovement(exitVelocity);
        effective.yRotO = newYaw;
        effective.xRotO = oldPitch;
        if (effective instanceof LivingEntity living) {
            living.yBodyRot = newYaw;
            living.yBodyRotO = newYaw;
            living.yHeadRotO = newYaw; // obligation #1 NIT: pin head-old too (no spin)
        }

        if (itemAgeBefore != null && effective instanceof ItemEntity itemAfter) {
            // Age has no public setter; same-instance and restoreFrom(NBT)
            // paths both preserve it. Restore a lost pickup delay to the
            // vanilla default only if vanilla dropped it entirely.
            if (itemHadPickupDelay && !itemAfter.hasPickUpDelay()) {
                itemAfter.setPickUpDelay(10);
            }
            if (itemAfter.getAge() != itemAgeBefore && effective != root) {
                LOGGER.debug("Doomgate item {} age changed across dimension teleport ({} -> {}); "
                        + "preserved by vanilla restoreFrom in the normal path", effective.getUUID(),
                        itemAgeBefore, itemAfter.getAge());
            }
        }
        if (shooterBefore != null && effective instanceof Projectile projectileAfter
                && (projectileAfter.getOwner() == null
                || !shooterBefore.equals(projectileAfter.getOwner().getUUID()))) {
            Entity shooter = dstLevel.getEntity(shooterBefore);
            if (shooter != null) {
                projectileAfter.setOwner(shooter);
            }
        }
        return true;
    }

    /**
     * Anti-suffocation search (§9.3): exit point, then +0.5..3.0 along
     * exitDir, then +1Y at the furthest step and at the base exit.
     * Returns null when every candidate is block-colliding.
     */
    @Nullable
    private static Vec3 findFreeExit(ServerLevel dstLevel, Entity root, Vec3d exitPos, Vec3d exitDir) {
        Vec3 base = toMcVec3(exitPos);
        Vec3 dir = toMcVec3(exitDir);
        AABB rootBox = root.getBoundingBox();
        Vec3 rootPos = root.position();

        for (double step = 0.0; step <= ANTI_SUFF_MAX_STEP + 1.0e-9; step += ANTI_SUFF_STEP) {
            Vec3 candidate = base.add(dir.scale(step));
            if (isFree(dstLevel, rootBox, rootPos, candidate)) {
                return candidate;
            }
        }
        Vec3 steppedUp = base.add(dir.scale(ANTI_SUFF_MAX_STEP)).add(0.0, 1.0, 0.0);
        if (isFree(dstLevel, rootBox, rootPos, steppedUp)) {
            return steppedUp;
        }
        Vec3 baseUp = base.add(0.0, 1.0, 0.0);
        if (isFree(dstLevel, rootBox, rootPos, baseUp)) {
            return baseUp;
        }
        return null;
    }

    private static boolean isFree(ServerLevel level, AABB box, Vec3 fromPos, Vec3 toPos) {
        AABB moved = box.move(toPos.x - fromPos.x, toPos.y - fromPos.y, toPos.z - fromPos.z);
        return level.noBlockCollision(null, moved);
    }

    // ------------------------------------------------------------------
    // Endpoint / frame resolution
    // ------------------------------------------------------------------

    /** Resolves record -> level -> master BE (no force-load), mirroring GateBlockEntity's peer lookup. */
    @Nullable
    private static Endpoint resolveEndpoint(MinecraftServer server, GateRecord record) {
        ServerLevel level = server.getLevel(record.dimension());
        if (level == null) {
            return null;
        }
        BlockPos master = GateDetector.masterPos(record.centerBlock());
        if (!level.isLoaded(master)) {
            // §9.1 destination force-load (#9): synchronously load the one
            // master chunk on the server thread (map hit once loaded;
            // generates if the chunk never existed — BE check below still
            // rejects then). World coords only, never plot/projected coords.
            try {
                level.getChunkAt(master);
            } catch (RuntimeException ignored) {
                // fall through to the BE check / reject below
            }
        }
        if (!(level.getBlockEntity(master) instanceof GateBlockEntity be)) {
            return null;
        }
        Facing4 facing4 = toFacing4(be.getFacing());
        if (facing4 == null || be.getCenter() == null) {
            return null;
        }
        // Continuous gate center C = C_block + (0.5, 0.5, 0.5) (GateFrame / SPEC §5.1).
        BlockPos centerBlock = be.getCenter();
        Vec3d center = new Vec3d(centerBlock.getX() + 0.5, centerBlock.getY() + 0.5, centerBlock.getZ() + 0.5);
        GateFrame frame = new GateFrame(center, facing4);
        FrameKey key = new FrameKey(record.id(), record.dimension(), centerBlock.immutable(), be.getFacing());
        return new Endpoint(record, be, level, frame, key);
    }

    private static Facing4 toFacing4(Direction facing) {
        return switch (facing) {
            case NORTH -> Facing4.NORTH;
            case EAST -> Facing4.EAST;
            case SOUTH -> Facing4.SOUTH;
            case WEST -> Facing4.WEST;
            default -> null;
        };
    }

    /** §9.1 influence AABB: center ±4.5 along right, up and normal (aperture 3.5 + 1 margin). */
    private static AABB influenceAabb(GateFrame frame) {
        return influenceAabb(frame, INFLUENCE_HALF_EXTENT);
    }

    /**
     * Influence-style AABB with {@code center ± INFLUENCE_HALF_EXTENT} along
     * right/up and {@code ± normalHalfExtent} along the normal. The scan
     * box passes {@code INFLUENCE_HALF_EXTENT + MAX_STEP} (#6 prefilter);
     * the segment gate passes the true {@link #INFLUENCE_HALF_EXTENT}.
     */
    private static AABB influenceAabb(GateFrame frame, double normalHalfExtent) {
        Vec3d c = frame.center();
        Vec3d r = frame.right().scale(INFLUENCE_HALF_EXTENT);
        Vec3d u = frame.up().scale(INFLUENCE_HALF_EXTENT);
        Vec3d n = frame.normal().scale(normalHalfExtent);
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            Vec3d p = c
                    .add(r.scale((i & 1) == 0 ? -1.0 : 1.0))
                    .add(u.scale((i & 2) == 0 ? -1.0 : 1.0))
                    .add(n.scale((i & 4) == 0 ? -1.0 : 1.0));
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * External-teleport detector (REVIEW-teleporter §4; evidence in class
     * javadoc): true when this tick's last position write was a
     * moveTo-family teleport ({@code xo/yo/zo} pinned to {@code curr} but
     * not to {@code prev}), or when the one-tick displacement exceeds the
     * {@link #MAX_STEP} trust bound. Players and player-carrying roots are
     * exempt from the xo test (connection tick pins their {@code xo} every
     * tick) but not from the displacement bound.
     */
    private static boolean wasExternallyMoved(Entity root, Vec3d prevPos, Vec3d currPos) {
        double dispSq = distSq(prevPos, currPos);
        if (dispSq > MAX_STEP * MAX_STEP) {
            return true;
        }
        if (distSq(root.xo, root.yo, root.zo, currPos) > XO_EPSILON_SQ) {
            return false; // xo stale: normal setPos movement (or no move)
        }
        if (distSq(root.xo, root.yo, root.zo, prevPos) <= XO_EPSILON_SQ) {
            return false; // xo == prev: no net move / teleport back to seed — harmless
        }
        if (root instanceof Player) {
            return false;
        }
        // ItemEntity/ExperienceOrb.tick pin xo=getX() at tick start: an xo
        // equal to curr is then indistinguishable from a teleport pin
        // (depends on relative ordering), so the displacement bound above
        // is their only external-move guard (documented residual).
        if (root instanceof ItemEntity || root instanceof ExperienceOrb) {
            return false;
        }
        return root.getSelfAndPassengers().noneMatch(passenger -> passenger instanceof Player);
    }

    /** Slab segment-vs-AABB test: does {@code a -> b} intersect the box? (perf prefilter, #6). */
    private static boolean segmentIntersectsAabb(Vec3d a, Vec3d b, AABB box) {
        double tMin = 0.0;
        double tMax = 1.0;
        double[][] axes = {
                {a.x(), b.x() - a.x(), box.minX, box.maxX},
                {a.y(), b.y() - a.y(), box.minY, box.maxY},
                {a.z(), b.z() - a.z(), box.minZ, box.maxZ},
        };
        for (double[] axis : axes) {
            double origin = axis[0];
            double direction = axis[1];
            double lo = axis[2];
            double hi = axis[3];
            if (direction == 0.0) {
                if (origin < lo || origin > hi) {
                    return false;
                }
                continue;
            }
            double t1 = (lo - origin) / direction;
            double t2 = (hi - origin) / direction;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) {
                return false;
            }
        }
        return true;
    }

    private static double distSq(Vec3d a, Vec3d b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        double dz = a.z() - b.z();
        return dx * dx + dy * dy + dz * dz;
    }

    private static double distSq(double x, double y, double z, Vec3d p) {
        double dx = x - p.x();
        double dy = y - p.y();
        double dz = z - p.z();
        return dx * dx + dy * dy + dz * dz;
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------

    private static Vec3d toVec3d(Vec3 v) {
        return new Vec3d(v.x, v.y, v.z);
    }

    private static Vec3 toMcVec3(Vec3d v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private static boolean isFinite(Vec3d v) {
        return Double.isFinite(v.x()) && Double.isFinite(v.y()) && Double.isFinite(v.z());
    }

    /** Normalizes an MC yaw to [0, 360). */
    private static float normalizeYaw(float yaw) {
        float wrapped = yaw % 360.0f;
        return wrapped < 0.0f ? wrapped + 360.0f : wrapped;
    }

    /** Post-load config read mirroring GateBlockEntity.queryBoolean (Wave-4c precedent). */
    private static boolean configBoolean(ModConfigSpec.BooleanValue value, boolean defaultValue) {
        try {
            Boolean current = value.get();
            return current != null ? current : defaultValue;
        } catch (RuntimeException ignored) {
            return defaultValue; // config not loaded yet: fail closed to the caller's default
        }
    }

    private static boolean debugEnabled() {
        return configBoolean(DoomgateConfig.DEBUG_LOGGING, false);
    }

    /** Debug-level reject logging, throttled to once per 20 ticks per key (obligation #12). */
    private void debugReject(MinecraftServer server, String message) {
        if (!debugEnabled()) {
            return;
        }
        ServerLevel overworld = server.overworld();
        long now = overworld != null ? overworld.getGameTime() : 0L;
        Long last = lastRejectLogTick.get(message);
        if (last == null || now - last >= COOLDOWN_TICKS) {
            lastRejectLogTick.put(message, now);
            LOGGER.debug("Doomgate fallback reject: {}", message);
        }
    }

    private void pruneRejectLogTicks(long now) {
        lastRejectLogTick.values().removeIf(tick -> now - tick > 200L);
        lastInfoLogTick.values().removeIf(tick -> now - tick > 200L);
        lastPlayerFeedbackTick.values().removeIf(tick -> now - tick > 200L);
    }

    /** INFO-level reject logging, throttled to once per 200 ticks per key (obligations #9/#12). */
    private void infoReject(MinecraftServer server, String key, String message) {
        ServerLevel overworld = server.overworld();
        long now = overworld != null ? overworld.getGameTime() : 0L;
        Long last = lastInfoLogTick.get(key);
        if (last == null || now - last >= 200L) {
            lastInfoLogTick.put(key, now);
            LOGGER.info("Doomgate fallback reject: {}", message);
        }
    }

    /** Throttled action-bar "That gate is offline." for a ServerPlayer root (obligations #9/#12). */
    private void notifyGateOffline(Entity root, long gameTime) {
        if (!(root instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        Long last = lastPlayerFeedbackTick.get(id);
        if (last != null && gameTime - last < COOLDOWN_TICKS) {
            return;
        }
        lastPlayerFeedbackTick.put(id, gameTime);
        player.sendSystemMessage(Component.translatable("message.doomgate.gate_offline"), true);
    }
}
