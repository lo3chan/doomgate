package io.github.lo3chan.doomgate.init;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Wave 3 block-entity type registration: {@code doomgate:gate_block_entity} bound to
 * {@code doomgate:gate_block} (the master cell BE lives on a GateBlock).
 *
 * <p>Same no-main-edit mechanism as {@link ModBlocks}: static {@link RegisterEvent} subscriber on
 * the mod bus. The type is built inside the event handler (blocks are only available once the
 * BLOCK register event has fired; BLOCK is registered before BLOCK_ENTITY_TYPE in
 * {@code BuiltInRegistries} order). Static construction at class load would also fail because
 * registries are frozen during mod construction.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModBlockEntities {

    public static BlockEntityType<GateBlockEntity> GATE_BLOCK_ENTITY;

    private ModBlockEntities() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.BLOCK_ENTITY_TYPE, helper -> {
            GATE_BLOCK_ENTITY = BlockEntityType.Builder.of(GateBlockEntity::new, ModBlocks.GATE_BLOCK).build(null);
            helper.register(ModBlocks.id("gate_block_entity"), GATE_BLOCK_ENTITY);
        });
    }
}
