package io.github.lo3chan.doomgate.dialing;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Doom Dialer status/feedback states (SPEC §6.4, §12; THEME.md §3 strings verbatim).
 *
 * <p>{@link #OK} is the neutral resting state (renders no status line). Every other state
 * maps to one lang key; {@link #SELF} and {@link #DUPLICATE} intentionally reuse the
 * unknown-address string ("No gate answers that address.") because THEME.md defines no
 * separate player-facing text for dialing one's own gate or pressing a repeated rune.
 */
public enum DialerStatus {

    /** Neutral / idle: no status line. */
    OK("", false, false),

    /** Rune accepted into the strip; statusNumber = 1-based count (1..6). */
    RUNE_ACCEPTED("gui.doomgate.dialer.status.rune_accepted", false, true),

    /** Seven runes sealed, dial accepted; gate BE is DIALING. */
    DIALING("gui.doomgate.dialer.status.runes_sealed", false, false),

    /** Linked gate is in GATEWARM (kawoosh). */
    GATEWARM("gui.doomgate.dialer.status.gatewarm", false, false),

    /** Linked gate is OPEN. */
    OPEN("gui.doomgate.dialer.status.open", false, false),

    /** No registered gate has that address (also used for incomplete/duplicate dial attempts). */
    UNKNOWN("gui.doomgate.dialer.error.unknown_address", true, false),

    /** Dialing the linked gate's own address; reuses the unknown-address string. */
    SELF("gui.doomgate.dialer.error.unknown_address", true, false),

    /** Source or destination gate is already connected / not IDLE. */
    BUSY("gui.doomgate.dialer.error.busy", true, false),

    /** Destination chunk unloaded / BE missing / unformed. */
    OFFLINE("gui.doomgate.dialer.error.destination_offline", true, false),

    /** Cross-dimension dial rejected by config (§6.4). */
    FORBIDDEN("gui.doomgate.dialer.error.interdimensional", true, false),

    /** Threshold timed out (§6.4). */
    TIMEOUT("gui.doomgate.dialer.error.timed_out", true, false),

    /** Dialer has no bound gate (or the bound ring is gone). */
    UNLINKED("gui.doomgate.dialer.unlinked", true, false),

    /** Local Gate readout; statusDetail holds the canonical address. */
    LOCAL_READOUT("gui.doomgate.dialer.local_address", false, false),

    /** Repeated rune press rejected; reuses the unknown-address string (§6.4). */
    DUPLICATE("gui.doomgate.dialer.error.unknown_address", true, false);

    private final String langKey;
    private final boolean error;
    private final boolean takesCount;

    DialerStatus(String langKey, boolean error, boolean takesCount) {
        this.langKey = langKey;
        this.error = error;
        this.takesCount = takesCount;
    }

    public String langKey() {
        return langKey;
    }

    public boolean isError() {
        return error;
    }

    /** Amber (offline/unlinked) vs crimson (other faults); only meaningful when {@link #isError()}. */
    public boolean isOfflineTone() {
        return this == OFFLINE || this == UNLINKED;
    }

    /**
     * Translated status component, or {@code null} when there is nothing to show ({@link #OK}).
     */
    @Nullable
    public Component describe(int statusNumber, @Nullable String statusDetail) {
        if (this == OK) {
            return null;
        }
        if (takesCount) {
            return Component.translatable(langKey, statusNumber);
        }
        if (this == LOCAL_READOUT) {
            return Component.translatable(langKey, statusDetail == null ? "-" : statusDetail);
        }
        return Component.translatable(langKey);
    }
}
