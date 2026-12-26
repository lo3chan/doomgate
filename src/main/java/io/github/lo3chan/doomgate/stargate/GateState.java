package io.github.lo3chan.doomgate.stargate;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Gate lifecycle state machine (SPEC §7).
 *
 * <p>States and transitions (SPEC §7 diagram):
 * <pre>
 * INVALID  --(valid multiblock detected)--> IDLE
 * IDLE     --(1st..6th rune accepted)-----> DIALING
 * DIALING  --(buffer cleared / timeout)---> IDLE
 * DIALING  --(7th rune + Dial accepted)---> GATEWARM
 * DIALING  --(unknown/offline/busy/forbidden)--> DIALING   (feedback; buffer cleared)
 * GATEWARM --(12 ticks = 0.6s)------------> OPEN
 * GATEWARM --(abort/teardown during kawoosh)--> CLOSING
 * OPEN     --(timeout / Close / redstone fall)--> CLOSING
 * CLOSING  --(6-tick collapse complete)----> IDLE
 * ANY      --(ring/socket/DHD broken, world unload, teardown)--> INVALID
 * </pre>
 *
 * <p>All timers use {@code ServerLevel.getGameTime()}, never wall-clock time (§7).
 * {@link #GATEWARM} and {@link #CLOSING} are non-traversable; only {@link #OPEN}
 * admits traversal.
 */
public enum GateState {

    /** No registered gate/address; last connection torn down synchronously. */
    INVALID,

    /** Registered in {@code DoomgateSavedData}; DHD shows local address. No traversal. */
    IDLE,

    /** 7-slot rune buffer filling. No traversal. */
    DIALING,

    /** Kawoosh: 12 ticks (0.6 s) both ends together; opaque horizon; no traversal. */
    GATEWARM,

    /** Threshold open. Traversible (IP or fallback per immutable bridgeMode). */
    OPEN,

    /** 6-tick collapse; teardown already removed portals/loaders at transition start. No traversal. */
    CLOSING;

    /** Kawoosh duration in ticks (SPEC §7: 12 ticks = 0.6 s). */
    public static final int KAWOOSH_TICKS = 12;

    /** Collapse duration in ticks after OPEN -> CLOSING (SPEC §7: 6-tick collapse). */
    public static final int COLLAPSE_TICKS = 6;

    /** Crimson fault socket flash duration in ticks (SPEC §6.4: 30 ticks). */
    public static final int FAULT_FLASH_TICKS = 30;

    /** Dial response timeout in ticks (SPEC §6.4: 10 s at 20 ticks/s). */
    public static final int DIAL_TIMEOUT_TICKS = 200;

    /**
     * Whether a transition from {@code this} to {@code next} is allowed by SPEC §7.
     *
     * <p>Break/teardown from any state goes to {@link #INVALID}; {@code INVALID -> INVALID}
     * is allowed so that repeated teardown is idempotent. {@code DIALING -> DIALING} covers
     * further rune acceptance and dial failures that keep the buffer/dialer active.
     * {@code GATEWARM -> CLOSING} is the abort path if teardown happens during kawoosh.
     */
    public boolean canTransitionTo(GateState next) {
        if (next == null) {
            return false;
        }
        return switch (this) {
            case INVALID -> next == IDLE || next == INVALID;
            case IDLE -> next == DIALING || next == INVALID;
            case DIALING -> next == DIALING || next == IDLE || next == GATEWARM || next == INVALID;
            case GATEWARM -> next == OPEN || next == CLOSING || next == INVALID;
            case OPEN -> next == CLOSING || next == INVALID;
            case CLOSING -> next == IDLE || next == INVALID;
        };
    }

    /**
     * Guarded transition: returns {@code next} or throws {@link IllegalStateException}
     * on a transition not permitted by SPEC §7.
     */
    public GateState transitionTo(GateState next) {
        if (!canTransitionTo(next)) {
            throw new IllegalStateException(
                    "Illegal Doomgate gate state transition " + this + " -> " + next);
        }
        return next;
    }

    /** Alias of {@link #transitionTo(GateState)} with an explicit guard-style name. */
    public GateState requireTransitionTo(GateState next) {
        return transitionTo(next);
    }

    /** All states reachable from this one in a single transition (introspection/tests). */
    public Set<GateState> allowedNextStates() {
        EnumSet<GateState> allowed = EnumSet.noneOf(GateState.class);
        for (GateState candidate : values()) {
            if (canTransitionTo(candidate)) {
                allowed.add(candidate);
            }
        }
        return Collections.unmodifiableSet(allowed);
    }

    /** Only {@link #OPEN} permits traversal (SPEC §7 table). */
    public boolean isTraversable() {
        return this == OPEN;
    }

    /** {@code true} for states that hold a live/forming connection record. */
    public boolean isConnectedOrConnecting() {
        return this == GATEWARM || this == OPEN || this == CLOSING;
    }
}
