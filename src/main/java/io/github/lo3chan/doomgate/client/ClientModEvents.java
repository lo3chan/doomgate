package io.github.lo3chan.doomgate.client;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.client.render.HorizonRenderer;
import io.github.lo3chan.doomgate.init.ModBlockEntities;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only registration entry point (SPEC §11).
 *
 * <p>Annotated {@code @EventBusSubscriber(modid = "doomgate", value = Dist.CLIENT)} so this class
 * and its client-only imports are never loaded on a dedicated server or in headless GameTests.
 *
 * <p>Uses the 1.21.1 NeoForge / vanilla API {@link FMLClientSetupEvent} +
 * {@link BlockEntityRenderers#register} (the same registration pattern used by Stargate Journey's
 * {@code ClientModEvents}, verified against the 1.21.1 NeoForge runtime jars).
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, value = Dist.CLIENT)
public final class ClientModEvents {

    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // GATE_BLOCK_ENTITY is registered during the mod-bus RegisterEvent, before client setup.
        BlockEntityRenderers.register(ModBlockEntities.GATE_BLOCK_ENTITY, HorizonRenderer::new);
    }
}
