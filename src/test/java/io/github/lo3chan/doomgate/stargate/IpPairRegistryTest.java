package io.github.lo3chan.doomgate.stargate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pure-logic tests for the FIX-4 fail-safe pair-presence signal
 * ({@link IpPairRegistry}): register/unregister/clear semantics that the
 * fallback teleporter relies on to cover pair-less IP connections.
 */
class IpPairRegistryTest {

    @BeforeEach
    void setUp() {
        IpPairRegistry.clear();
    }

    @AfterEach
    void tearDown() {
        IpPairRegistry.clear();
    }

    @Test
    void registerMakesActiveUnregisterRemoves() {
        UUID conn = UUID.randomUUID();
        assertFalse(IpPairRegistry.isActive(conn), "unknown connection must be inactive");
        IpPairRegistry.register(conn);
        assertTrue(IpPairRegistry.isActive(conn), "registered connection must be active");
        IpPairRegistry.unregister(conn);
        assertFalse(IpPairRegistry.isActive(conn), "unregistered connection must be inactive");
        IpPairRegistry.unregister(conn); // idempotent
        assertFalse(IpPairRegistry.isActive(conn));
    }

    @Test
    void clearDropsAllAndNullIsTolerated() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        IpPairRegistry.register(a);
        IpPairRegistry.register(b);
        IpPairRegistry.clear();
        assertFalse(IpPairRegistry.isActive(a));
        assertFalse(IpPairRegistry.isActive(b));
        assertFalse(IpPairRegistry.isActive(null), "null id must never be active");
        IpPairRegistry.register(null); // no-op, must not throw
        IpPairRegistry.unregister(null); // no-op, must not throw
        assertFalse(IpPairRegistry.isActive(null));
    }
}
