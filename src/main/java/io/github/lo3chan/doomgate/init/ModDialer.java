package io.github.lo3chan.doomgate.init;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.block.DoomDialerBlock;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.menu.DoomDialerMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Wave 5 registration subscriber: {@code doomgate:dhd_block} (+ automatic block item),
 * {@code doomgate:dhd_block_entity}, and the {@code doomgate:dhd_menu} menu type.
 *
 * <p>New subscriber class (no edits to {@link ModBlocks}/{@link ModBlockEntities} or
 * {@code DoomgateMod}), same mod-bus {@link RegisterEvent} pattern as Wave 3. All objects
 * are constructed inside the handler because registries are frozen at class load.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModDialer {

    public static DoomDialerBlock DHD_BLOCK;
    public static BlockItem DHD_BLOCK_ITEM;
    public static BlockEntityType<DoomDialerBlockEntity> DHD_BLOCK_ENTITY;
    public static MenuType<DoomDialerMenu> DHD_MENU;

    private ModDialer() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> {
            DHD_BLOCK = new DoomDialerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops());
            helper.register(ModBlocks.id("dhd_block"), DHD_BLOCK);
        });
        event.register(Registries.ITEM, helper -> {
            DHD_BLOCK_ITEM = new BlockItem(DHD_BLOCK, new Item.Properties());
            helper.register(ModBlocks.id("dhd_block"), DHD_BLOCK_ITEM);
        });
        event.register(Registries.BLOCK_ENTITY_TYPE, helper -> {
            DHD_BLOCK_ENTITY = BlockEntityType.Builder.of(DoomDialerBlockEntity::new, DHD_BLOCK).build(null);
            helper.register(ModBlocks.id("dhd_block_entity"), DHD_BLOCK_ENTITY);
        });
        event.register(Registries.MENU, helper -> {
            DHD_MENU = IMenuTypeExtension.create(DoomDialerMenu::new);
            helper.register(ModBlocks.id("dhd_menu"), DHD_MENU);
        });
    }
}
