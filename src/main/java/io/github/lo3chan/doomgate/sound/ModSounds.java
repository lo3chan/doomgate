package io.github.lo3chan.doomgate.sound;

import io.github.lo3chan.doomgate.DoomgateMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NewRegistryEvent;

/**
 * Doomgate sound events (Wave 10b, SPEC §6.4/§7/§11/§16, cut-list #4).
 *
 * <p>All five events are registered under the {@code doomgate} namespace through a
 * {@link DeferredRegister}{@code <SoundEvent>} attached to the mod event bus by an
 * {@link EventBusSubscriber} (MOD bus) class, with no edit to {@link DoomgateMod}. Each
 * event wraps an <b>existing vanilla sound path</b> (no custom {@code .ogg} files, no
 * {@code assets/doomgate/sounds.json}): the client resolves {@link SoundEvent#getLocation()}
 * against vanilla's {@code assets/minecraft/sounds.json}, while the registry key
 * ({@code doomgate:kawoosh} etc.) only identifies the SoundEvent holder on the wire.
 *
 * <p><b>Vanilla path verification:</b> every path below was checked against the 1.21.1
 * vanilla {@code assets/minecraft/sounds.json} extracted from the Gradle
 * neoformruntime asset index ({@code indexes/17.json}, blob
 * {@code 09eab141cce7550f9a74c65db0e9abbb342cf50f}, 1613 entries):
 * <ul>
 *   <li>{@code block.end_portal.spawn} — present (sounds {@code block/end_portal/endportal});
 *       deep arcane surge, chosen for the 12-tick solid kawoosh.</li>
 *   <li>{@code block.beacon.activate} — present (sound {@code block/beacon/activate});
 *       rising power-up chime for threshold OPEN.</li>
 *   <li>{@code block.beacon.deactivate} — present (sound {@code block/beacon/deactivate});
 *       falling power-down for the collapse/close phase.</li>
 *   <li>{@code block.amethyst_block.chime} — present (sound {@code block/amethyst/shimmer});
 *       SPEC §7 mandated rune-lock chime.</li>
 *   <li>{@code block.fire.extinguish} — present (sound {@code random/fizz}); SPEC §6.4
 *       mandated dial-fault hiss.</li>
 * </ul>
 *
 * <p>Gate state sounds use a fixed 32-block range (heard around the ring); rune/error
 * feedback uses variable-range events (vanilla default 16 blocks). No config toggle exists
 * in {@code DoomgateConfig}; sounds are core feedback and always play (a config toggle is a
 * documented follow-up, not added here to avoid touching config).
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, DoomgateMod.MODID);

    /** DIALING -> GATEWARM: 12-tick solid kawoosh begins (deep end-portal surge). */
    public static final DeferredHolder<SoundEvent, SoundEvent> KAWOOSH = SOUNDS.register(
            "kawoosh",
            () -> SoundEvent.createFixedRangeEvent(ResourceLocation.withDefaultNamespace("block.end_portal.spawn"), 32.0F));

    /** GATEWARM -> OPEN: threshold stabilises (beacon power-up chime). */
    public static final DeferredHolder<SoundEvent, SoundEvent> GATE_CHIME = SOUNDS.register(
            "gate_chime",
            () -> SoundEvent.createFixedRangeEvent(ResourceLocation.withDefaultNamespace("block.beacon.activate"), 32.0F));

    /** OPEN -> CLOSING: collapse begins (beacon power-down). */
    public static final DeferredHolder<SoundEvent, SoundEvent> GATE_CLOSE = SOUNDS.register(
            "gate_close",
            () -> SoundEvent.createFixedRangeEvent(ResourceLocation.withDefaultNamespace("block.beacon.deactivate"), 32.0F));

    /** Dialer rune accepted; pitch rises with rune count (SPEC §7 amethyst chime). */
    public static final DeferredHolder<SoundEvent, SoundEvent> RUNE_LOCK = SOUNDS.register(
            "rune_lock",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("block.amethyst_block.chime")));

    /** Dialer fault status / timeout (SPEC §6.4 fire-extinguish hiss). */
    public static final DeferredHolder<SoundEvent, SoundEvent> DIAL_ERROR = SOUNDS.register(
            "dial_error",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("block.fire.extinguish")));

    /**
     * Attaches the {@link DeferredRegister} to this mod's event bus on {@link NewRegistryEvent},
     * which fires after mod construction and before {@code RegisterEvent}, so all five sound
     * events are registered without editing {@link DoomgateMod}'s constructor.
     */
    @SubscribeEvent
    public static void onNewRegistry(NewRegistryEvent event) {
        SOUNDS.register(ModLoadingContext.get().getActiveContainer().getEventBus());
    }

    private ModSounds() {
    }
}
