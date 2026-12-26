package io.github.lo3chan.doomgate;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;

@Mod(DoomgateMod.MODID)
public class DoomgateMod {

    public static final String MODID = "doomgate";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DoomgateMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, DoomgateConfig.SPEC);
        modEventBus.addListener(this::onConfigLoading);
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != DoomgateConfig.SPEC) {
            return;
        }
        LOGGER.info("Doomgate config loaded ({}); connectionDurationSeconds={}s, allowInterdimensional={}, ipBridgeEnabled={}, fallbackTeleportEnabled={}, debugLogging={}",
                event.getConfig().getFileName(),
                DoomgateConfig.CONNECTION_DURATION_SECONDS.get(),
                DoomgateConfig.ALLOW_INTERDIMENSIONAL.get(),
                DoomgateConfig.IP_BRIDGE_ENABLED.get(),
                DoomgateConfig.FALLBACK_TELEPORT_ENABLED.get(),
                DoomgateConfig.DEBUG_LOGGING.get());
    }
}
