package io.github.lo3chan.vanillagate;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(VanillaGateMod.MODID)
public class VanillaGateMod {

    public static final String MODID = "vanillagate";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VanillaGateMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC, "vanillagate-common.toml");
        LOGGER.info("VanillaGate (vanillagate) initializing; connectionDurationSeconds={}s, allowInterdimensional={}, ipBridgeEnabled={}, fallbackTeleportEnabled={}, debugLogging={}",
                CommonConfig.CONNECTION_DURATION_SECONDS.get(),
                CommonConfig.ALLOW_INTERDIMENSIONAL.get(),
                CommonConfig.IP_BRIDGE_ENABLED.get(),
                CommonConfig.FALLBACK_TELEPORT_ENABLED.get(),
                CommonConfig.DEBUG_LOGGING.get());
    }
}
