package io.github.lo3chan.doomgate.travel;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/**
 * Absent-sable path of {@link SableGuard} (Wave-6b steer / SERVER-COMPAT §6):
 * sable is not a dependency of this mod and is not on the unit-test
 * classpath, so resolution must fail closed to a no-op (returns false).
 * The sable-present path (real sub-level containment) cannot be exercised
 * headlessly without adding sable to the build — it is a manual-test
 * scenario (SERVER-COMPAT W10-3) on the live aeroscapes stack.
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
    }
}
