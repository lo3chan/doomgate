package io.github.lo3chan.doomgate.compat;

import com.mojang.logging.LogUtils;
import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.DoomgateMod;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.Consumer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Core-side launch shim for the Stargate Journey compat bridge (SPEC §14; Wave 9).
 *
 * <p><b>Classloader isolation:</b> this class lives in core ({@code compat}, <i>not</i>
 * {@code compat/sj}) and references <b>zero</b> Stargate Journey and
 * Immersive Portals types — no imports, no fields, no signatures, not even in
 * strings other than plain modid literals. It can be loaded, verified and
 * ticked safely on a server where SJ and/or IP is absent. The bridge itself
 * ({@code compat.sj.SJPortalBridge}, the only SJ/IP-importing entry class) is
 * reached purely by name via {@link Class#forName(String)} plus cached
 * reflective {@link MethodHandle}s.
 *
 * <p><b>Event-bus registration:</b> SJ's custom events
 * ({@code StargateConnectionEvent.Establish/Terminate},
 * {@code StargateEvent.WormholeTravel}) are posted on
 * {@code NeoForge.EVENT_BUS} — the GAME bus — via SJ's own
 * {@code SGJourneyEvents} helpers, so this shim is a GAME-bus subscriber.
 * Because this class must never name SJ event classes, their
 * {@link Class} objects are recovered reflectively from the bridge methods'
 * declared parameter types at resolution time and listeners are registered
 * with {@code NeoForge.EVENT_BUS.addListener(...)} (unchecked casts only;
 * event objects are passed to the bridge handlers as {@link Object} via
 * {@link MethodHandle#invokeWithArguments}). No bridge method handle is ever
 * looked up by an SJ/IP class literal here.
 *
 * <p><b>Guard:</b> every entry point first checks
 * {@code ModList.isLoaded("sgjourney") && isLoaded("immersive_portals_core")}
 * and a post-load read of {@code ipBridgeEnabled} (mirroring
 * {@code compat.IPTickShim}). Only when all hold does the shim lazily resolve
 * the bridge class (once, cached) and its five static hooks:
 * {@code onConnectionEstablish}, {@code onConnectionTerminate},
 * {@code onWormholeTravel}, {@code onServerStarted} and
 * {@code tick(ServerTickEvent.Post)}. If resolution or listener registration
 * fails, the shim logs one debug line and becomes a permanent no-op — it
 * never retries and never throws into the event/tick loop. Bridge-side
 * failures are likewise contained here. When SJ or IP is absent the handles
 * are never resolved and this class is a forever no-op.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SJShim {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Fully-qualified bridge class name; resolved lazily by string only. */
    private static final String BRIDGE_CLASS_NAME = "io.github.lo3chan.doomgate.compat.sj.SJPortalBridge";

    /** Optional-dependency modid guarding the reflective bridge (SJ). */
    private static final String SJ_MODID = "sgjourney";

    /** Optional-dependency modid also required by the bridge (Immersive Portals). */
    private static final String IMMERSIVE_PORTALS_MODID = "immersive_portals_core";

    /** Set once resolution has been attempted (successfully or not): resolve at most once. */
    private static volatile boolean resolveAttempted;

    /** Cached bridge hooks; null until resolved, and forever null when unavailable. */
    private static volatile MethodHandle establishHandle;
    private static volatile MethodHandle terminateHandle;
    private static volatile MethodHandle wormholeTravelHandle;
    private static volatile MethodHandle serverStartedHandle;
    private static volatile MethodHandle tickHandle;

    /** One-shot flags so failure logging never spams the tick/event loop. */
    private static volatile boolean unavailableLogged;
    private static volatile boolean establishFailureLogged;
    private static volatile boolean terminateFailureLogged;
    private static volatile boolean travelFailureLogged;
    private static volatile boolean startedFailureLogged;
    private static volatile boolean tickFailureLogged;

    private SJShim() {
    }

    /** Drives the bridge once per server tick (Post: after entity/BE ticks). */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (!bridgeGuard()) {
            return;
        }
        MethodHandle handle = resolveTickHandle();
        if (handle == null) {
            return; // absent/mismatched bridge: permanent no-op (logged once at resolve)
        }
        invokeQuietly(handle, event, "tick");
    }

    /** Drives bridge startup reconciliation (orphan SJ-portal sweep). */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!bridgeGuard()) {
            return;
        }
        MethodHandle handle = resolveStartedHandle();
        if (handle == null) {
            return;
        }
        invokeQuietly(handle, event, "server-started");
    }

    /** ModList presence (both mods) + post-load config read. Fails closed on any error. */
    private static boolean bridgeGuard() {
        boolean loaded;
        try {
            loaded = ModList.get().isLoaded(SJ_MODID) && ModList.get().isLoaded(IMMERSIVE_PORTALS_MODID);
        } catch (RuntimeException e) {
            return false; // mod list not ready: fail closed
        }
        if (!loaded) {
            return false; // SJ and/or IP absent: never even attempt reflective resolution
        }
        try {
            Boolean enabled = DoomgateConfig.IP_BRIDGE_ENABLED.get();
            return enabled != null && enabled;
        } catch (RuntimeException e) {
            return false; // config not loaded yet: fail closed (post-load reads only)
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

    /**
     * One-time lazy resolution of the bridge class, its five hooks, and the
     * NeoForge listeners for the three SJ custom events. Runs only after the
     * guard has passed at least once. Any failure leaves all handles null
     * forever (permanent no-op) after a single debug line; partially
     * registered listeners null-check their handle and no-op.
     */
    private static void ensureResolved() {
        if (resolveAttempted) {
            return;
        }
        synchronized (SJShim.class) {
            if (resolveAttempted) {
                return;
            }
            resolveAttempted = true; // set first: exactly one attempt, whatever happens
            try {
                Class<?> bridgeClass = Class.forName(BRIDGE_CLASS_NAME);
                establishHandle = resolveByName(bridgeClass, "onConnectionEstablish");
                terminateHandle = resolveByName(bridgeClass, "onConnectionTerminate");
                wormholeTravelHandle = resolveByName(bridgeClass, "onWormholeTravel");
                serverStartedHandle = resolveByName(bridgeClass, "onServerStarted");
                tickHandle = resolveByName(bridgeClass, "tick");
                registerSjListeners(bridgeClass);
                LOGGER.debug("Doomgate SJ bridge shim resolved {} hooks and SJ event listeners", 5);
            } catch (ReflectiveOperationException | LinkageError e) {
                // Expected-absence signals (class/method missing, linkage surprise):
                // log once at debug and stay a permanent no-op. Other Errors propagate.
                establishHandle = null;
                terminateHandle = null;
                wormholeTravelHandle = null;
                serverStartedHandle = null;
                tickHandle = null;
                logUnavailableOnce(e);
            }
        }
    }

    /**
     * Finds a bridge hook by name and builds its handle from the method's own
     * declared parameter type — for the SJ-event hooks that parameter type is
     * an SJ class this shim must never name, so it is only ever handled as a
     * reflective {@link Class} object here.
     */
    private static MethodHandle resolveByName(Class<?> bridgeClass, String name)
            throws ReflectiveOperationException {
        for (Method method : bridgeClass.getDeclaredMethods()) {
            if (method.getName().equals(name)
                    && Modifier.isStatic(method.getModifiers())
                    && method.getParameterCount() == 1) {
                Class<?> eventType = method.getParameterTypes()[0];
                return MethodHandles.lookup().findStatic(bridgeClass, name,
                        MethodType.methodType(void.class, eventType));
            }
        }
        throw new NoSuchMethodException(bridgeClass.getName() + "." + name + "(top-level hook)");
    }

    /** Declared parameter type of a bridge hook, recovered reflectively (never named here). */
    private static Class<?> hookEventType(Class<?> bridgeClass, String name) throws ReflectiveOperationException {
        for (Method method : bridgeClass.getDeclaredMethods()) {
            if (method.getName().equals(name)
                    && Modifier.isStatic(method.getModifiers())
                    && method.getParameterCount() == 1) {
                return method.getParameterTypes()[0];
            }
        }
        throw new NoSuchMethodException(bridgeClass.getName() + "." + name);
    }

    /**
     * Registers the three SJ custom-event listeners on the GAME bus
     * ({@code NeoForge.EVENT_BUS} — where SJ posts them) without naming any
     * SJ type: event classes come from the bridge methods' declared parameter
     * types, events reach the bridge as {@link Object}. WormholeTravel uses
     * HIGH priority so our cancellation is visible to later listeners; SJ
     * itself reads the cancelled flag only after the whole post returns.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerSjListeners(Class<?> bridgeClass) throws ReflectiveOperationException {
        Class<?> establishType = hookEventType(bridgeClass, "onConnectionEstablish");
        Class<?> terminateType = hookEventType(bridgeClass, "onConnectionTerminate");
        Class<?> travelType = hookEventType(bridgeClass, "onWormholeTravel");
        NeoForge.EVENT_BUS.addListener((Class) establishType,
                (Consumer) (Object event) -> {
                    MethodHandle handle = establishHandle;
                    if (handle != null) {
                        invokeQuietly(handle, event, "establish");
                    }
                });
        NeoForge.EVENT_BUS.addListener((Class) terminateType,
                (Consumer) (Object event) -> {
                    MethodHandle handle = terminateHandle;
                    if (handle != null) {
                        invokeQuietly(handle, event, "terminate");
                    }
                });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (Class) travelType,
                (Consumer) (Object event) -> {
                    MethodHandle handle = wormholeTravelHandle;
                    if (handle != null) {
                        invokeQuietly(handle, event, "wormhole-travel");
                    }
                });
    }

    /** Invokes one bridge hook with the event as Object; contains bridge failures. */
    private static void invokeQuietly(MethodHandle handle, Object event, String hook) {
        try {
            handle.invokeWithArguments(event);
        } catch (RuntimeException | LinkageError e) {
            logHookFailureOnce(hook, e);
        } catch (Error e) {
            throw e; // genuine VM errors are not swallowed
        } catch (Throwable e) {
            logHookFailureOnce(hook, e);
        }
    }

    private static void logUnavailableOnce(Throwable cause) {
        if (!unavailableLogged) {
            unavailableLogged = true;
            LOGGER.debug("Doomgate SJ bridge unavailable via shim (reflective resolve failed); bridge is a permanent no-op",
                    cause);
        }
    }

    private static void logHookFailureOnce(String hook, Throwable cause) {
        switch (hook) {
            case "establish" -> {
                if (!establishFailureLogged) {
                    establishFailureLogged = true;
                    LOGGER.warn("Doomgate SJ bridge establish hook failed (further failures suppressed)", cause);
                }
            }
            case "terminate" -> {
                if (!terminateFailureLogged) {
                    terminateFailureLogged = true;
                    LOGGER.warn("Doomgate SJ bridge terminate hook failed (further failures suppressed)", cause);
                }
            }
            case "wormhole-travel" -> {
                if (!travelFailureLogged) {
                    travelFailureLogged = true;
                    LOGGER.warn("Doomgate SJ bridge wormhole-travel hook failed (further failures suppressed)", cause);
                }
            }
            case "server-started" -> {
                if (!startedFailureLogged) {
                    startedFailureLogged = true;
                    LOGGER.warn("Doomgate SJ bridge server-started hook failed (further failures suppressed)", cause);
                }
            }
            case "tick" -> {
                if (!tickFailureLogged) {
                    tickFailureLogged = true;
                    LOGGER.warn("Doomgate SJ bridge tick hook failed (further failures suppressed)", cause);
                }
            }
            default -> LOGGER.warn("Doomgate SJ bridge hook {} failed", hook, cause);
        }
    }
}
