package io.github.lo3chan.doomgate.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lo3chan.doomgate.travel.SableGuard.State;
import org.junit.jupiter.api.Test;

/**
 * Absent-sable path of {@link SableGuard} (Wave-6b steer / SERVER-COMPAT §6)
 * plus the fail-closed drift decision (REVIEW-teleporter §3): sable is not
 * a dependency of this mod and is not on the unit-test classpath, so live
 * resolution must be the fail-open no-op. The sable-present drift path
 * cannot run against the real jar headlessly, so it is unit-tested through
 * the pure decision function {@link SableGuard#classify} — the same
 * function {@code ensureResolved} feeds its catch blocks into. The
 * sable-present containment path itself remains a manual-test scenario
 * (SERVER-COMPAT W10-3) on the live aeroscapes stack.
 */
class SableGuardTest {

    @Test
    void sableAbsentGuardIsNoOp() {
        // Null entity short-circuits before any reflective lookup.
        assertFalse(SableGuard.isSableAssociated(null),
                "null entity must never be sable-associated");
        // Forces the one-time reflective resolution: Class.forName(
        // "dev.ryanhcode.sable.Sable") must miss on this classpath.
        assertFalse(SableGuard.isAvailable(),
                "sable must be absent from the unit-test classpath (no hard dependency); "
                        + "if this fails, sable was added to the build and this test's premise changed");
        assertEquals(State.ABSENT, SableGuard.currentState(),
                "absent sable must classify ABSENT (fail-open), never BROKEN");
        assertFalse(SableGuard.isFailClosed(SableGuard.currentState()),
                "absent sable must not fail closed (core-only installs keep transporting)");
    }

    @Test
    void classifyAbsentFailsOpen() {
        assertEquals(State.ABSENT, SableGuard.classify(false, false));
        assertEquals(State.ABSENT, SableGuard.classify(false, true),
                "absence dominates: not-present is ABSENT regardless of the resolved flag");
        assertFalse(SableGuard.isFailClosed(SableGuard.classify(false, false)),
                "absent sable: guard is a no-op (vanilla behaviour)");
    }

    @Test
    void classifyPresentResolvedIsAvailable() {
        assertEquals(State.AVAILABLE, SableGuard.classify(true, true));
        assertFalse(SableGuard.isFailClosed(SableGuard.classify(true, true)),
                "present+resolved: per-entity sable answers decide containment");
    }

    @Test
    void classifyPresentUnresolvedFailsClosed() {
        // The REVIEW-teleporter §3 MAJOR: class present, API drifted
        // (HELPER missing / signature changed / unreflect denied) must be
        // CONTAINED (skip teleport), never silently fail-open.
        State drift = SableGuard.classify(true, false);
        assertEquals(State.BROKEN, drift);
        assertTrue(SableGuard.isFailClosed(drift),
                "present-but-unresolvable sable must fail CLOSED (treat every entity as contained)");
    }
}
