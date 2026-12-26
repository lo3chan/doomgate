package io.github.lo3chan.doomgate.compat;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateMod;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Core-side launch shim for the Immersive Portals bridge (SPEC §10; Wave 7).
 *
 * <p><b>Classloader isolation:</b> this class lives in core ({@code compat}, <i>not</i>
 * {@code compat/ip}) and references <b>zero</b> Immersive Portals types — no imports,
 * no fields, no signatures. It can therefore be loaded, verified and ticked safely
 * on a server where Immersive Portals is absent (manual verification: the absence
 * grep over core sources is empty of IP package references outside {@code compat/ip},
 * and the only names here are Minecraft/NeoForge/Doomgate types that always exist).
 * The bridge itself ({@code compat.ip.PortalBridge}) is reached purely by name via
 * {@link Class#forName(String)} plus cached reflective {@link MethodHandle}s.
 *
 * <p><b>Guard (FIX-6):</b> every event first checks
 * {@code ModList.isLoaded("immersive_portals_core")} only. Cleanup must not depend on
 * {@code ipBridgeEnabled}: the shim lazily resolves the bridge class once when IP is
 * loaded and invokes its static hooks — {@code tick(ServerTickEvent.Post)} on each
 * server tick post-phase, {@code onServerStarted(ServerStartedEvent)} at startup, and
 * {@code onServerStopping(MinecraftServer)} on {@code ServerStoppingEvent}. The bridge
 * itself gates pair creation/connection reset on {@code ipBridgeEnabled} internally,
 * while startup orphan sweeps, mid-run disabled teardown, and server-stop teardown
 * always run. If resolution or the signature lookup fails (bridge absent / mismatched
 * build), the shim logs one WARN line and becomes a permanent no-op — it never
 * retries and never throws into the tick loop. The resulting no-pair IP connections
 * are covered by the fallback teleporter via {@code stargate.IpPairRegistry} (which
 * simply stays empty), so a shim failure is a loud degradation to fallback transport,
 * not a hole. Bridge-side failures are likewise contained here.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class IPTickShim {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Fully-qualified bridge class name; resolved lazily by string only. */
    private static final String BRIDGE_CLASS_NAME = "io.github.lo3chan.doomgate.compat.ip.PortalBridge";

    /** Optional-dependency modid guarding the reflective bridge (spike §8.1). */
    private static final String IMMERSIVE_PORTALS_MODID = "immersive_portals_core";

    /** Set once resolution has been attempted (successfully or not): resolve at most once. */
    private static volatile boolean resolveAttempted;

    /** Cached bridge hooks; null until resolved, and forever null when unavailable. */
    private static volatile MethodHandle tickHandle;
    private static volatile MethodHandle serverStartedHandle;
    private static volatile MethodHandle serverStoppingHandle;

    /** One-shot flags so failure logging never spams the tick loop. */
    private static volatile boolean unavailableLogged;
    private static volatile boolean tickFailureLogged;
    private static volatile boolean startedFailureLogged;
    private static volatile boolean stoppingFailureLogged;

    private IPTickShim() {
    }

    /** Drives the bridge once per server tick (Post: after entity/BE ticks). */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (!ipLoaded()) {
            return;
        }
        MethodHandle handle = resolveTickHandle();
        if (handle == null) {
            return; // absent/mismatched bridge: permanent no-op (logged once at resolve)
        }
        try {
            handle.invokeWithArguments(event);
        } catch (RuntimeException | LinkageError e) {
            logTickFailureOnce(e);
        } catch (Error e) {
            throw e; // genuine VM errors are not swallowed
        } catch (Throwable e) {
            // MethodHandle.invokeWithArguments declares Throwable; bridge hooks are
            // RuntimeException-guarded internally, so anything else is unexpected.
            logTickFailureOnce(e);
        }
    }

    /** Drives bridge startup reconciliation (orphan sweep + persisted-connection discard). */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!ipLoaded()) {
            return;
        }
        MethodHandle handle = resolveStartedHandle();
        if (handle == null) {
            return;
        }
        try {
            handle.invokeWithArguments(event);
        } catch (RuntimeException | LinkageError e) {
            logStartedFailureOnce(e);
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            logStartedFailureOnce(e);
        }
    }

    /** Server-stopping cleanup: tears down pairs + clears registry when IP is loaded. */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (!ipLoaded() || event == null || event.getServer() == null) {
            return;
        }
        MethodHandle handle = resolveStoppingHandle();
        if (handle == null) {
            return;
        }
        try {
            handle.invokeWithArguments(event.getServer());
        } catch (RuntimeException | LinkageError e) {
            logStoppingFailureOnce(e);
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            logStoppingFailureOnce(e);
        }
    }

    /**
     * ModList presence guard only (FIX-6): cleanup must run even when
     * {@code ipBridgeEnabled=false}; the bridge gates creation/reset internally.
     * Fails closed when the mod list is not ready. IP absent → never resolve.
     */
    private static boolean ipLoaded() {
        try {
            return ModList.get().isLoaded(IMMERSIVE_PORTALS_MODID);
        } catch (RuntimeException e) {
            return false; // mod list not ready: fail closed
        }
    }

    private static MethodHandle resolveTickHandle() {
        ensureResolved();
        return tickHandle;
    }

    private static MethodHandle resolveStartedHandle() {
        ensureResolved();
        return serverStartedHandle;
    }

    private static MethodHandle resolveStoppingHandle() {
        ensureResolved();
        return serverStoppingHandle;
    }

    /**
     * One-time lazy resolution of the bridge class and all hooks. Runs only after
     * the guard has passed at least once. Any failure leaves both handles null
     * forever (permanent no-op) after a single WARN line.
     */
    private static void ensureResolved() {
        if (resolveAttempted) {
            return;
        }
        synchronized (IPTickShim.class) {
            if (resolveAttempted) {
                return;
            }
            resolveAttempted = true; // set first: exactly one attempt, whatever happens
            try {
                Class<?> bridgeClass = Class.forName(BRIDGE_CLASS_NAME);
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                tickHandle = lookup.findStatic(bridgeClass, "tick",
                        MethodType.methodType(void.class, ServerTickEvent.Post.class));
                serverStartedHandle = lookup.findStatic(bridgeClass, "onServerStarted",
                        MethodType.methodType(void.class, ServerStartedEvent.class));
                serverStoppingHandle = lookup.findStatic(bridgeClass, "onServerStopping",
                        MethodType.methodType(void.class, MinecraftServer.class));
                LOGGER.debug("Doomgate IP bridge shim resolved {} hooks", BRIDGE_CLASS_NAME);
            } catch (ReflectiveOperationException | LinkageError e) {
                // Expected-absence signals (class/method missing, linkage surprise):
                // log once at WARN (IP detected, so drift must be visible)
                // and stay a permanent no-op. Other Errors propagate.
                tickHandle = null;
                serverStartedHandle = null;
                serverStoppingHandle = null;
                logUnavailableOnce(e);
            }
        }
    }

    private static void logUnavailableOnce(Throwable cause) {
        if (!unavailableLogged) {
            unavailableLogged = true;
            LOGGER.warn("Doomgate IP bridge unavailable via shim (reflective resolve failed); bridge is a permanent no-op"
                    + " — IP-mode connections will be fallback-transported (IpPairRegistry stays empty)", cause);
        }
    }

    private static void logTickFailureOnce(Throwable cause) {
        if (!tickFailureLogged) {
            tickFailureLogged = true;
            LOGGER.warn("Doomgate IP bridge tick hook failed (further failures suppressed)", cause);
        }
    }

    private static void logStartedFailureOnce(Throwable cause) {
        if (!startedFailureLogged) {
            startedFailureLogged = true;
            LOGGER.warn("Doomgate IP bridge server-started hook failed (further failures suppressed)", cause);
        }
    }

    private static void logStoppingFailureOnce(Throwable cause) {
        if (!stoppingFailureLogged) {
            stoppingFailureLogged = true;
            LOGGER.warn("Doomgate IP bridge server-stopping hook failed (further failures suppressed)", cause);
        }
    }
}
