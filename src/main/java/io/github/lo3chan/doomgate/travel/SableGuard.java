package io.github.lo3chan.doomgate.travel;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

/**
 * Sable sub-level containment guard for fallback transport
 * (docs/SERVER-COMPAT.md §6 Wave-6b requirement 1, Wave-6b steer;
 * fail-closed hardening per docs/REVIEW-teleporter.md §3).
 *
 * <p>Fallback teleport must never move a sable-associated root entity:
 * entities stored inside a sub-level carry <b>plot coordinates</b> as their
 * position (the plot grid sits ~20M blocks away), so SPEC §9.1 plane math
 * is meaningless for them, and entities merely <i>tracking</i> a ship
 * (standing on its deck, world position) get stick-dragged by sable each
 * tick, which would fight a teleport. Both cases are skipped by the
 * teleporter; falling/world-coordinate entities not in sub-levels are
 * unaffected.
 *
 * <p><b>Isolation:</b> reflection only — no sable imports, no sable types in
 * any signature (the helper instance and results are opaque {@link Object}s).
 * The evidence API (SERVER-COMPAT §1, sable 2.0.7) is:
 * {@code dev.ryanhcode.sable.Sable.HELPER} (an
 * {@code ActiveSableCompanion}) with
 * {@code getContaining(Level, Entity)} and {@code getTrackingSubLevel(Entity)},
 * each returning a sub-level or {@code null}. Handles are resolved once via
 * {@link MethodHandles} and cached. Mod presence is fixed for the JVM's
 * life, so caching the verdict is safe. This class never calls any
 * {@code sable$…} mixinterface method (SERVER-COMPAT §1c.4).
 *
 * <p><b>Fail-open vs fail-closed (REVIEW-teleporter §3 MAJOR):</b> the two
 * failure shapes are deliberately opposite:
 * <ul>
 *   <li><b>Sable ABSENT</b> ({@link ClassNotFoundException} for
 *       {@code dev.ryanhcode.sable.Sable}): fail OPEN — permanent no-op
 *       returning {@code false} for every entity. Correct for core-only
 *       installs; the guard must never break transport on a mod-less
 *       server.</li>
 *   <li><b>Sable PRESENT but unusable</b> (class loads, but {@code HELPER}
 *       is null/missing, a method signature drifted, {@code unreflect}
 *       access fails, static init throws, or a later invocation throws):
 *       fail CLOSED — {@link #isSableAssociated} returns {@code true} for
 *       every entity, so the teleporter skips every crossing rather than
 *       risking a plot-coordinate / ship-tracking world-space teleport
 *       (wrong-space teleport, desync, possible dupe). A one-time WARN is
 *       logged; operators on the aeroscapes stack see it immediately and
 *       can fix the sable version instead of silently losing the guard.</li>
 * </ul>
 * The decision is the pure function {@link #classify(boolean, boolean)}
 * (present?, resolved?) so the drift path is unit-testable without the
 * sable jar; live invocation-failure degradation flips
 * {@link State#AVAILABLE} → {@link State#BROKEN} permanently (idempotent
 * volatile write, one-time WARN under the class lock).
 *
 * <p>Callers pass the already-resolved root vehicle, which also covers
 * SERVER-COMPAT §6b-1's vehicle clause ({@code getContaining(level,
 * rootVehicle)}): the root <i>is</i> the top of the vehicle chain. The
 * guard applies to players exactly as to mobs/items — the SPEC §9.3 player
 * overload {@code ServerPlayer.teleportTo(ServerLevel,…) } is not
 * sable-wrapped, so without this guard a player aboard a sub-level would
 * be teleported out in world coordinates.
 */
public final class SableGuard {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** One-time resolution + per-invocation degradation state. */
    enum State {
        /** Sable class not on the classpath: fail-open no-op. */
        ABSENT,
        /** Sable present and both handles bound: ask sable per entity. */
        AVAILABLE,
        /** Sable present but unusable (drift/broken): fail-closed containment. */
        BROKEN
    }

    private static volatile boolean resolved;
    private static volatile State state = State.ABSENT;
    private static volatile MethodHandle getContainingHandle; // (Level, Entity) -> Object, helper bound
    private static volatile MethodHandle getTrackingHandle;   // (Entity) -> Object, helper bound
    private static volatile boolean warnedBroken;

    private SableGuard() {
    }

    /**
     * Pure resolution decision (unit-tested in {@code SableGuardTest}):
     * absent → fail-open {@link State#ABSENT}; present+resolved →
     * {@link State#AVAILABLE}; present but unresolved → fail-closed
     * {@link State#BROKEN}.
     */
    static State classify(boolean present, boolean resolvedOk) {
        if (!present) {
            return State.ABSENT;
        }
        return resolvedOk ? State.AVAILABLE : State.BROKEN;
    }

    /** True iff this state must be treated as sable-contained (fail-closed). */
    static boolean isFailClosed(State candidate) {
        return candidate == State.BROKEN;
    }

    /**
     * True iff sable reports this entity contained in a sub-level plot or
     * tracking one. False for null entities and when sable is absent.
     * True (fail-closed) when sable is present but its reflective API
     * cannot be resolved or invoked — see class javadoc.
     */
    public static boolean isSableAssociated(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        ensureResolved();
        State current = state;
        if (current == State.ABSENT) {
            return false;
        }
        if (isFailClosed(current)) {
            return true;
        }
        try {
            Object containing = (Object) getContainingHandle.invoke(entity.level(), entity);
            if (containing != null) {
                return true;
            }
            Object tracking = (Object) getTrackingHandle.invoke(entity);
            return tracking != null;
        } catch (Throwable t) {
            // Sable present, handles bound, invocation failed (drift in
            // impl behaviour / linkage): degrade permanently to fail-closed.
            state = State.BROKEN;
            warnBrokenOnce("invocation failed: " + t);
            return true;
        }
    }

    /** Test/visibility hook: true iff sable was found and both handles bound. */
    static boolean isAvailable() {
        ensureResolved();
        return state == State.AVAILABLE;
    }

    /** Test/visibility hook: current resolution state after one-time resolve. */
    static State currentState() {
        ensureResolved();
        return state;
    }

    private static void ensureResolved() {
        if (resolved) {
            return;
        }
        synchronized (SableGuard.class) {
            if (resolved) {
                return;
            }
            String failure = null;
            try {
                Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable");
                Object helper = sableClass.getField("HELPER").get(null);
                if (helper == null) {
                    throw new IllegalStateException("Sable.HELPER is null");
                }
                Class<?> helperClass = helper.getClass();
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                getContainingHandle = lookup
                        .unreflect(helperClass.getMethod("getContaining",
                                net.minecraft.world.level.Level.class, Entity.class))
                        .bindTo(helper);
                getTrackingHandle = lookup
                        .unreflect(helperClass.getMethod("getTrackingSubLevel", Entity.class))
                        .bindTo(helper);
                state = classify(true, true);
            } catch (ClassNotFoundException e) {
                // Sable absent: fail OPEN (permanent no-op, core-only installs).
                state = classify(false, false);
                getContainingHandle = null;
                getTrackingHandle = null;
            } catch (Throwable t) {
                // Sable class IS present (forName succeeded or its deps/init
                // failed) but the reflective surface drifted: fail CLOSED.
                state = classify(true, false);
                getContainingHandle = null;
                getTrackingHandle = null;
                failure = "resolution failed: " + t;
            }
            resolved = true; // volatile publication of handles/state above
            if (failure != null) {
                warnBrokenOnce(failure);
            }
        }
    }

    private static void warnBrokenOnce(String detail) {
        synchronized (SableGuard.class) {
            if (warnedBroken) {
                return;
            }
            warnedBroken = true;
        }
        LOGGER.warn("Doomgate SableGuard: sable is present but its reflective API is unusable ({}); "
                + "failing CLOSED — fallback gate transport will skip every crossing until the "
                + "sable version matches the expected dev.ryanhcode.sable.Sable.HELPER surface", detail);
    }
}
