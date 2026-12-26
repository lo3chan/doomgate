package io.github.lo3chan.doomgate.init;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Wave 3 block + automatic block-item registration.
 *
 * <p>Registration mechanism (no main-class edit): a {@code @EventBusSubscriber(modid = "doomgate",
 * bus = MOD)} class with a static {@link RegisterEvent} handler. Frameworks discovers the class
 * automatically during mod construction, so {@code DoomgateMod} does not need to attach anything.
 *
 * <p>Blocks and block items are constructed <b>inside</b> the {@link RegisterEvent} handler, not in
 * static field initializers: {@code @EventBusSubscriber} classes are loaded during mod construction,
 * which happens after registries are frozen — constructing a {@code Block} then throws
 * {@code IllegalStateException: Registry is already frozen} (NeoForge intrusive holders).
 * The static fields are populated when the BLOCK / ITEM register events fire (BLOCK before ITEM,
 * matching {@code BuiltInRegistries} registration order), and are stable before any gameplay code
 * or GameTest touches them.
 *
 * <p>Only two of the four SPEC blocks exist in Wave 3: {@code doomgate:gate_block} and
 * {@code doomgate:chevron_block}. {@code dhd_block} / {@code iris_block} arrive in later waves.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModBlocks {

    public static GateBlock GATE_BLOCK;
    public static ChevronBlock CHEVRON_BLOCK;
    public static BlockItem GATE_BLOCK_ITEM;
    public static BlockItem CHEVRON_BLOCK_ITEM;

    private ModBlocks() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(DoomgateMod.MODID, path);
    }

    /** Iron-like metal properties for both ring blocks (SPEC: hardness ~ metal, correct tool drops). */
    private static BlockBehaviour.Properties metalProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> {
            GATE_BLOCK = new GateBlock(metalProperties());
            CHEVRON_BLOCK = new ChevronBlock(metalProperties().lightLevel(state -> 7));
            helper.register(id("gate_block"), GATE_BLOCK);
            helper.register(id("chevron_block"), CHEVRON_BLOCK);
        });
        event.register(Registries.ITEM, helper -> {
            GATE_BLOCK_ITEM = new BlockItem(GATE_BLOCK, new Item.Properties());
            CHEVRON_BLOCK_ITEM = new BlockItem(CHEVRON_BLOCK, new Item.Properties());
            helper.register(id("gate_block"), GATE_BLOCK_ITEM);
            helper.register(id("chevron_block"), CHEVRON_BLOCK_ITEM);
        });
    }
}
