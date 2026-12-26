package io.github.lo3chan.doomgate.travel;

import io.github.lo3chan.doomgate.DoomgateMod;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Game-bus subscriber that drives the live fallback teleporter once per
 * server tick (SPEC §9, Wave-6b).
 *
 * <p>{@link ServerTickEvent.Post} fires after all entity/block-entity ticks
 * for the tick, so {@link FallbackTeleporter} segments are exact one-tick
 * entity movements. One teleporter instance is kept per
 * {@link MinecraftServer} identity (a fresh instance on server change drops
 * stale prev-position/cooldown state across restarts in the same JVM).
 * Server thread only (the event fires there).
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class TravelServerTicker {

    private static MinecraftServer activeServer;
    private static FallbackTeleporter teleporter;

    private TravelServerTicker() {
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server != activeServer) {
            activeServer = server;
            teleporter = new FallbackTeleporter();
        }
        teleporter.tick(server);
    }
}
