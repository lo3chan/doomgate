package io.github.lo3chan.doomgate.travel;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;

/**
 * Sable sub-level containment guard for fallback transport
 * (docs/SERVER-COMPAT.md §6 Wave-6b requirement 1, Wave-6b steer).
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
 * {@link MethodHandles} and cached; when sable is absent (or its API shape
 * differs) resolution fails once with {@code ClassNotFoundException} /
 * {@code NoSuchMethodException} and the guard is a permanent no-op returning
 * {@code false} for every entity. Mod presence is fixed for the JVM's life,
 * so caching the absent verdict is safe. This class never calls any
 * {@code sable$…} mixinterface method (SERVER-COMPAT §1c.4).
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

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile MethodHandle getContainingHandle; // (Level, Entity) -> Object, helper bound
    private static volatile MethodHandle getTrackingHandle;   // (Entity) -> Object, helper bound

    private SableGuard() {
    }

    /**
     * True iff sable reports this entity contained in a sub-level plot or
     * tracking one. False for null entities, when sable is absent, and on
     * any reflective failure (fail-open to vanilla behaviour in the absent
     * case; the guard must never break transport on a mod-less server).
     */
    public static boolean isSableAssociated(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        ensureResolved();
        if (!available) {
            return false;
        }
        try {
            Object containing = (Object) getContainingHandle.invoke(entity.level(), entity);
            if (containing != null) {
                return true;
            }
            Object tracking = (Object) getTrackingHandle.invoke(entity);
            return tracking != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Test/visibility hook: true iff sable was found and both handles bound. */
    static boolean isAvailable() {
        ensureResolved();
        return available;
    }

    private static void ensureResolved() {
        if (resolved) {
            return;
        }
        synchronized (SableGuard.class) {
            if (resolved) {
                return;
            }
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
                available = true;
            } catch (Throwable ignored) {
                // Sable absent (ClassNotFound) or API drift: permanent no-op.
                available = false;
                getContainingHandle = null;
                getTrackingHandle = null;
            }
            resolved = true;
        }
    }
}
