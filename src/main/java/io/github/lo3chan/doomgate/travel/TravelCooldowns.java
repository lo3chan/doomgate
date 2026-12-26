package io.github.lo3chan.doomgate.travel;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Pure per-entity travel-cooldown logic (SPEC §9.3): after a teleport the
 * entity is suppressed from re-triggering a crossing for
 * {@link #DEFAULT_COOLDOWN_TICKS} (20) game ticks, keyed by entity UUID.
 *
 * <p>Time is an opaque game-tick counter passed in by the caller
 * ({@code ServerLevel.getGameTime()} in the MC wave) — this class never
 * reads a Minecraft or wall clock, so it is unit-testable as-is.
 * Persistence ({@code DoomgateSavedData.travelCooldowns}) and entity
 * marking stay in the later FallbackTeleporter wave.
 *
 * <p>Semantics: acquiring at tick {@code t} with cooldown {@code c} blocks
 * re-acquisition for ticks {@code [t, t+c)} — {@link #isCooling} is true
 * while {@code t + c > now} and false from {@code t + c} on. Expired
 * entries are pruned lazily on lookup (SPEC §9.3) and in bulk by
 * {@link #pruneExpired(long)}. A failed {@link #tryAcquire} does <b>not</b>
 * extend the existing expiry. A cooldown of 0 never blocks.
 *
 * <p>Not thread-safe: confine to the server thread, like the rest of the
 * fallback tick.
 */
public final class TravelCooldowns {

    /** SPEC §9.3 {@code COOLDOWN_TICKS}. */
    public static final long DEFAULT_COOLDOWN_TICKS = 20L;

    private final Map<UUID, Long> expiryByEntity = new HashMap<>();

    /**
     * Tries to start the default 20-tick cooldown for {@code entityId} at
     * {@code gameTimeTick}. Returns {@code true} (and records the cooldown)
     * iff the entity is not currently cooling.
     */
    public boolean tryAcquire(UUID entityId, long gameTimeTick) {
        return tryAcquire(entityId, gameTimeTick, DEFAULT_COOLDOWN_TICKS);
    }

    /**
     * Tries to start a {@code cooldownTicks}-tick cooldown for
     * {@code entityId} at {@code gameTimeTick}.
     *
     * @return {@code true} if acquired (any previous entry had expired);
     *         {@code false} if still cooling — the existing expiry is left
     *         unchanged, so failed attempts never extend the cooldown
     */
    public boolean tryAcquire(UUID entityId, long gameTimeTick, long cooldownTicks) {
        Objects.requireNonNull(entityId, "entityId");
        if (cooldownTicks < 0) {
            throw new IllegalArgumentException("cooldownTicks must be >= 0, got " + cooldownTicks);
        }
        Long expiry = expiryByEntity.get(entityId);
        if (expiry != null && expiry > gameTimeTick) {
            return false;
        }
        expiryByEntity.put(entityId, gameTimeTick + cooldownTicks);
        return true;
    }

    /**
     * Whether {@code entityId} is still cooling at {@code gameTimeTick}.
     * An expired entry for this entity is pruned as a side effect (SPEC
     * §9.3: prune expired on each lookup).
     */
    public boolean isCooling(UUID entityId, long gameTimeTick) {
        Objects.requireNonNull(entityId, "entityId");
        Long expiry = expiryByEntity.get(entityId);
        if (expiry == null) {
            return false;
        }
        if (expiry > gameTimeTick) {
            return true;
        }
        expiryByEntity.remove(entityId, expiry);
        return false;
    }

    /** Remaining cooling ticks for {@code entityId} at {@code gameTimeTick}; 0 if not cooling. */
    public long remainingTicks(UUID entityId, long gameTimeTick) {
        Objects.requireNonNull(entityId, "entityId");
        Long expiry = expiryByEntity.get(entityId);
        if (expiry == null || expiry <= gameTimeTick) {
            return 0L;
        }
        return expiry - gameTimeTick;
    }

    /** Recorded expiry tick for {@code entityId}, if an entry is present (possibly already expired). */
    public OptionalLong expiryTick(UUID entityId) {
        Objects.requireNonNull(entityId, "entityId");
        Long expiry = expiryByEntity.get(entityId);
        return expiry == null ? OptionalLong.empty() : OptionalLong.of(expiry);
    }

    /** Removes every entry expired at {@code gameTimeTick} (expiry {@code <= gameTimeTick}). */
    public void pruneExpired(long gameTimeTick) {
        expiryByEntity.values().removeIf(expiry -> expiry <= gameTimeTick);
    }

    /** Alias for {@link #pruneExpired(long)}. */
    public void prune(long gameTimeTick) {
        pruneExpired(gameTimeTick);
    }

    /** Drops any cooldown entry for {@code entityId}. */
    public void clear(UUID entityId) {
        Objects.requireNonNull(entityId, "entityId");
        expiryByEntity.remove(entityId);
    }

    /** Drops all cooldown entries. */
    public void clearAll() {
        expiryByEntity.clear();
    }

    /** Number of recorded entries (including not-yet-pruned expired ones). */
    public int size() {
        return expiryByEntity.size();
    }
}
