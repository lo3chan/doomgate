package io.github.lo3chan.doomgate.compat.ip;

import io.github.lo3chan.doomgate.DoomgateConfig;
import net.neoforged.fml.ModList;

/**
 * Presence/config guard for the Immersive Portals bridge (SPEC §10).
 *
 * <p>This class deliberately references <b>no</b> Immersive Portals types: it only
 * asks the mod list whether {@code immersive_portals_core} is loaded and reads the
 * post-load {@code ipBridgeEnabled} server-config holder. It is therefore safe to
 * load in any environment and is the single guard the reflective core shim and
 * {@link PortalBridge} share.
 */
public final class IPCompat {

    /** Modid declared by the Immersive Portals 6.0.7 NeoForge jar (spike §8.1). */
    public static final String IMMERSIVE_PORTALS_MODID = "immersive_portals_core";

    private IPCompat() {
    }

    /** True iff Immersive Portals is present on the mod list. No IP types are touched. */
    public static boolean isAvailable() {
        try {
            return ModList.get().isLoaded(IMMERSIVE_PORTALS_MODID);
        } catch (RuntimeException e) {
            return false; // mod list not ready (very early classloading): fail closed
        }
    }

    /**
     * Post-load read of {@code ipBridgeEnabled} (SPEC §13: never during construction).
     * Fails closed (false) when the config is not loaded yet or the value is null.
     */
    public static boolean isBridgeEnabled() {
        try {
            Boolean current = DoomgateConfig.IP_BRIDGE_ENABLED.get();
            return current != null && current;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Combined guard used by the bridge tick and the core shim. */
    public static boolean isBridgeActive() {
        return isAvailable() && isBridgeEnabled();
    }
}
