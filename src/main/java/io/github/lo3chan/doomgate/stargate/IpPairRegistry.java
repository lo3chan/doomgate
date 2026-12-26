package io.github.lo3chan.doomgate.stargate;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

/**
 * Core-side registry of connection ids that currently have a live Immersive
 * Portals portal pair (FIX-4 fail-safe, REVIEW-ipbridge §5).
 *
 * <p><b>Zero IP imports by design:</b> this class is core code loaded on every
 * server, IP present or not. The IP bridge ({@code compat.ip.PortalBridge},
 * isolated behind the reflective {@code compat.IPTickShim}) registers a
 * connection id here the moment its pair is fully created, and unregisters it
 * on every teardown path. The fallback teleporter consults this registry
 * (per tick, before scanning) to decide whether an {@code IP}-mode connection
 * has live IP transport: if no pair is active — shim resolution failed, pair
 * creation keeps throwing, or the bridge was disabled mid-run — the gate must
 * not become a walk-through hole, so after a short grace window the
 * connection becomes fallback-eligible instead (see
 * {@code travel.FallbackTeleporter}).
 *
 * <p>Static concurrent set: the bridge writes on the server thread via the
 * shim, the teleporter reads on the server thread too, but the concurrent set
 * keeps the signal safe if either side is ever called off-thread (tests,
 * shutdown hooks). {@code null} ids are tolerated ({@link #isActive} returns
 * {@code false}; {@link #register}/{@link #unregister} are no-ops) so callers
 * never need null guards around this signal.
 */
public final class IpPairRegistry {

    /** Connection ids with a live IP portal pair right now. */
    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

    private IpPairRegistry() {
    }

    /** True iff an IP portal pair is currently active for {@code connectionId}. */
    public static boolean isActive(@Nullable UUID connectionId) {
        return connectionId != null && ACTIVE.contains(connectionId);
    }

    /** Marks {@code connectionId} as having a live IP pair (idempotent). */
    public static void register(@Nullable UUID connectionId) {
        if (connectionId != null) {
            ACTIVE.add(connectionId);
        }
    }

    /** Marks {@code connectionId} as no longer having a live IP pair (idempotent). */
    public static void unregister(@Nullable UUID connectionId) {
        if (connectionId != null) {
            ACTIVE.remove(connectionId);
        }
    }

    /** Drops every active-pair mark (server identity change / startup reconciliation). */
    public static void clear() {
        ACTIVE.clear();
    }
}
