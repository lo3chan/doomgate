package io.github.lo3chan.doomgate.travel;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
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
 * here only when its persisted record and both master BEs agree on
 * {@link BridgeMode#FALLBACK}, both BEs are formed+OPEN under the same
 * connection id, and the post-load {@code fallbackTeleportEnabled} server
 * config is on. Config values are read with the same try/catch pattern as
 * {@code GateBlockEntity} (never during construction; on the server thread
 * each tick). {@code IP} connections are ignored entirely — Wave 7 owns them.
 *
 * <p><b>Tick model:</b> driven by {@link TravelServerTicker} on
 * {@code ServerTickEvent.Post}, i.e. after entity ticks, so the segment
 * {@code prevPost -> currPost} is exactly one tick of travel. Entities have
 * no prev-position API, so this class keeps its own
 * {@code UUID -> (frameKey, pos)} table for the root vehicle of every scanned
 * entity. First sight in a frame seeds only (no crossing is inferred); a
 * stale entry from another gate never false-crosses; entries for entities
 * that leave every influence AABB are pruned at the end of the tick, which
 * bounds the map by the currently-scanned population. After a successful
 * teleport the entry is re-seeded immediately in the destination frame at
 * the (possibly anti-suffocation-adjusted) exit point, so a traveller can
 * never instantly re-cross back on a stale source-frame segment.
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
 *       travel therefore works positionally; passenger camera yaw is not
 *       rotated (deferred, REVIEW obligation #11) and cross-dimension
 *       vehicle travel drops passengers — vanilla
 *       {@code Entity.teleportTo} unrides in the cross-dimension branch —
 *       which is likewise deferred/documented.</li>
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
 * source frame, debug-throttled log. The guard is reflective-only and a
 * no-op when sable is absent, and it applies to players too (the §9.3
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
 */
public final class FallbackTeleporter {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 20 ticks, SPEC §9.3. */
    static final long COOLDOWN_TICKS = TravelCooldowns.DEFAULT_COOLDOWN_TICKS;

    /** Influence half-extent: aperture radius 3.5 + 1 block margin (§9.1), all axes. */
    private static final double INFLUENCE_HALF_EXTENT = 4.5;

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
            return;
        }

        Set<UUID> processedRootsThisTick = new HashSet<>();
        Set<UUID> seenRootsThisTick = new HashSet<>();

        for (ConnectionRecord connection : connections) {
            if (connection.bridgeMode() != BridgeMode.FALLBACK) {
                continue; // IP connections are Wave 7's, never fallback-transported (§9 single authority)
            }
            Optional<GateRecord> srcRecord = data.findGateById(connection.srcGateId());
            Optional<GateRecord> dstRecord = data.findGateById(connection.dstGateId());
            if (srcRecord.isEmpty() || dstRecord.isEmpty()) {
                continue;
            }
            // Both directions of the same connection in this tick; the
            // per-tick dedupe set makes double-processing impossible.
            processDirection(server, data, connection, srcRecord.get(), dstRecord.get(),
                    processedRootsThisTick, seenRootsThisTick);
            processDirection(server, data, connection, dstRecord.get(), srcRecord.get(),
                    processedRootsThisTick, seenRootsThisTick);
        }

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
            Set<UUID> processedRootsThisTick,
            Set<UUID> seenRootsThisTick) {

        Endpoint src = resolveEndpoint(server, srcRecord);
        Endpoint dst = resolveEndpoint(server, dstRecord);
        if (src == null || dst == null) {
            debugReject(server, "conn=" + connection.connId() + " endpoint-unresolvable src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            return;
        }
        // Destination validation (§9.1): peer formed + OPEN, same connection,
        // FALLBACK on both BEs (record mode was checked by the caller).
        if (!src.be().isFormed() || !src.be().isOpen()
                || !dst.be().isFormed() || !dst.be().isOpen()
                || !connection.connId().equals(src.be().getConnectionId())
                || !connection.connId().equals(dst.be().getConnectionId())
                || src.be().getBridgeMode() != BridgeMode.FALLBACK
                || dst.be().getBridgeMode() != BridgeMode.FALLBACK) {
            debugReject(server, "conn=" + connection.connId() + " endpoint-not-open-fallback src="
                    + srcRecord.canonicalAddress() + " dst=" + dstRecord.canonicalAddress());
            return;
        }

        ServerLevel srcLevel = src.level();
        long gameTime = srcLevel.getGameTime();
        AABB influence = influenceAabb(src.frame());

        List<Entity> candidates = srcLevel.getEntitiesOfClass(Entity.class, influence, entity ->
                entity.isAlive() && !entity.isRemoved()
                        && !(entity instanceof ArmorStand)
                        && !(entity instanceof Player player && player.isSpectator()));

        for (Entity entity : candidates) {
            try {
                processEntity(server, data, src, dst, entity, gameTime,
                        processedRootsThisTick, seenRootsThisTick);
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
            Set<UUID> seenRootsThisTick) {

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
            debugReject(server, "exit-blocked entity=" + rootId + " gate=" + src.key().gateId()
                    + " dst=" + dst.key().gateId());
            return;
        }

        float oldYaw = root.getYRot();
        float oldPitch = root.getXRot();
        float newYaw = normalizeYaw(oldYaw + (float) crossing.rotation().mcYawDeltaDegrees());
        Vec3 exitVelocity = toMcVec3(crossing.exitVelocity());

        boolean teleported = executeTeleport(dst.level(), root, adjustedExit, exitVelocity, newYaw, oldPitch);
        if (!teleported) {
            prevByEntity.put(rootId, new PrevEntry(src.key(), currPos));
            debugReject(server, "teleport-failed entity=" + rootId + " dst=" + dst.key().gateId());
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
            return null;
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
        Vec3d c = frame.center();
        Vec3d r = frame.right().scale(INFLUENCE_HALF_EXTENT);
        Vec3d u = frame.up().scale(INFLUENCE_HALF_EXTENT);
        Vec3d n = frame.normal().scale(INFLUENCE_HALF_EXTENT);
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
    }
}
