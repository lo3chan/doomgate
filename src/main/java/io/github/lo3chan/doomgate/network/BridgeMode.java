package io.github.lo3chan.doomgate.network;

import java.util.Locale;

/**
 * Immutable bridge choice for a connection (SPEC §8 {@code ConnectionRecord}).
 * Chosen once at establish and never changed for the lifetime of the connection.
 */
public enum BridgeMode {

    /** Immersive Portals global portal pair (seamless travel). */
    IP,

    /** Built-in swept-crossing fallback teleporter. */
    FALLBACK;

    /** Lenient name parse for NBT load; defaults to {@link #FALLBACK} if unknown/null. */
    public static BridgeMode fromName(String name) {
        if (name == null) {
            return FALLBACK;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return FALLBACK;
        }
    }
}
