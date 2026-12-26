package io.github.lo3chan.doomgate.init;

import io.github.lo3chan.doomgate.DoomgateMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Creative tab "Doomgate" containing the Wave 3 blocks (the two automatic block items).
 * Title comes from the lang file ({@code itemGroup.doomgate}); never hardcoded English.
 *
 * <p>The tab is built inside the {@link RegisterEvent} handler (not at class load) to keep all
 * registry-time construction in one place and avoid touching block/item fields before the
 * BLOCK/ITEM register events have run.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModCreativeTabs {

    public static CreativeModeTab DOOMGATE_TAB;

    private ModCreativeTabs() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.CREATIVE_MODE_TAB, helper -> {
            DOOMGATE_TAB = CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.doomgate"))
                    .icon(() -> new ItemStack(ModBlocks.GATE_BLOCK))
                    .displayItems((parameters, output) -> {
                        output.accept(ModBlocks.GATE_BLOCK_ITEM);
                        output.accept(ModBlocks.CHEVRON_BLOCK_ITEM);
                        output.accept(ModDialer.DHD_BLOCK_ITEM);
                    })
                    .build();
            helper.register(ModBlocks.id("doomgate"), DOOMGATE_TAB);
        });
    }
}
