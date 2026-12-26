package io.github.lo3chan.doomgate.compat.ip;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;

/**
 * Orphan sweep for Doomgate's Immersive Portals global portals (SPEC §10.4, spike §6).
 *
 * <p>Every portal this mod creates carries the public {@code portalTag}
 * {@code "doomgate:" + connectionId} (assigned to the forward portal before
 * {@code createReversePortal}, so the reverse inherits it). Global portals live in
 * per-level SavedData and survive crashes/restarts, so leftovers must be swept by
 * Doomgate itself:
 *
 * <ul>
 *   <li>{@link #sweepOrphans(MinecraftServer)} — on server start the connections map
 *       is (after startup reconciliation) empty, so <i>every</i> {@code doomgate:}
 *       portal in every level is an orphan.</li>
 *   <li>{@link #reconcile(MinecraftServer, Set)} — periodic (every 100 ticks from
 *       {@link PortalBridge}): removes {@code doomgate:} portals whose connection id
 *       is no longer active or which fail {@code isPortalValid()}.</li>
 * </ul>
 *
 * <p>Removal always goes through {@link GlobalPortalStorage#removePortals} (batch
 * predicate), never direct {@code data.removeIf}: the managed mutator kills each
 * matched portal entity and dirties/resyncs the storage in one {@code onDataChanged}.
 * Counts are taken before removal because {@code removePortals} returns void.
 */
public final class PortalReconciler {

    /** Tag prefix stamped on every Doomgate portal (SPEC §10.4). */
    public static final String TAG_PREFIX = "doomgate:";

    private static final Logger LOGGER = LogUtils.getLogger();

    private PortalReconciler() {
    }

    /** The {@code portalTag} for one connection ({@code "doomgate:" + connId}). */
    public static String tagFor(UUID connectionId) {
        Objects.requireNonNull(connectionId, "connectionId");
        return TAG_PREFIX + connectionId;
    }

    /**
     * Startup sweep: removes every {@code doomgate:}-tagged portal from every level.
     *
     * @return total number of orphan portals removed across all levels
     */
    public static int sweepOrphans(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return sweep(server, null);
    }

    /**
     * Periodic reconcile: removes {@code doomgate:} portals whose connection id is
     * not in {@code activeConnectionIds}, whose tag does not parse as a connection
     * id, or which are no longer valid portals.
     *
     * @return total number of stale portals removed across all levels
     */
    public static int reconcile(MinecraftServer server, Set<UUID> activeConnectionIds) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(activeConnectionIds, "activeConnectionIds");
        return sweep(server, activeConnectionIds);
    }

    /** Number of {@code doomgate:}-tagged portals currently stored in one level (introspection/tests). */
    public static int taggedPortalCount(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        int count = 0;
        for (Portal portal : GlobalPortalStorage.get(level).data) {
            if (isDoomgatePortal(portal)) {
                count++;
            }
        }
        return count;
    }

    /** Number of portals stored in one level tagged for exactly this connection. */
    public static int taggedPortalCount(ServerLevel level, UUID connectionId) {
        Objects.requireNonNull(level, "level");
        String tag = tagFor(connectionId);
        int count = 0;
        for (Portal portal : GlobalPortalStorage.get(level).data) {
            if (tag.equals(portal.portalTag)) {
                count++;
            }
        }
        return count;
    }

    private static int sweep(MinecraftServer server, @Nullable Set<UUID> activeConnectionIds) {
        int total = 0;
        for (ServerLevel level : server.getAllLevels()) {
            try {
                GlobalPortalStorage storage = GlobalPortalStorage.get(level);
                int before = 0;
                for (Portal portal : storage.data) {
                    if (isStale(portal, activeConnectionIds)) {
                        before++;
                    }
                }
                if (before > 0) {
                    storage.removePortals(portal -> isStale(portal, activeConnectionIds));
                    total += before;
                    LOGGER.info("Doomgate IP reconciler removed {} stale portal(s) from {}",
                            before, level.dimension().location());
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Doomgate IP reconciler failed for level {}: {}",
                        level.dimension().location(), e.toString());
            }
        }
        return total;
    }

    /** True when the portal carries a Doomgate tag (public field; no setter exists). */
    static boolean isDoomgatePortal(Portal portal) {
        return portal != null && portal.portalTag != null && portal.portalTag.startsWith(TAG_PREFIX);
    }

    /**
     * @param activeConnectionIds null means "startup: nothing is active" (sweep all)
     */
    private static boolean isStale(Portal portal, @Nullable Set<UUID> activeConnectionIds) {
        if (!isDoomgatePortal(portal)) {
            return false;
        }
        if (activeConnectionIds == null) {
            return true; // startup sweep: connections map is empty by definition
        }
        UUID parsed = parseConnectionId(portal.portalTag);
        if (parsed == null || !activeConnectionIds.contains(parsed)) {
            return true;
        }
        try {
            return !portal.isPortalValid();
        } catch (RuntimeException e) {
            // Fail closed (REVIEW-ipbridge §4 / REVIEW-fix4 deferred isStale probe):
            // a consistently throwing validity probe must not keep an orphan alive.
            LOGGER.warn("Doomgate IP reconciler portal validity probe failed for tag {}; treating as stale: {}",
                    portal.portalTag, e.toString());
            return true;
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
}
