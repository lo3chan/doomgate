package io.github.lo3chan.doomgate.client;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.client.screen.DoomDialerScreen;
import io.github.lo3chan.doomgate.init.ModDialer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Client-only menu screen registration for the Doom Dialer (Wave 5).
 *
 * <p>{@code @EventBusSubscriber(value = Dist.CLIENT, bus = MOD)} keeps all client screen
 * types off dedicated-server class loading; GameTests never load this class.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientDialerEvents {

    private ClientDialerEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModDialer.DHD_MENU, DoomDialerScreen::new);
    }
}
