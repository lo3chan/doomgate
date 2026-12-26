package io.github.lo3chan.doomgate.network;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.dialing.DialingSequence;
import io.github.lo3chan.doomgate.menu.DoomDialerMenu;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Server-bound Doom Dialer payloads (SPEC §12): RunePress(int), Dial, Close, ReadLocal,
 * ClearRunes, KnownList, Extend. All handlers run on the server thread (NeoForge
 * main-thread wrapper + enqueueWork), validate the sender is the player with that dialer's
 * menu open and in reach, and reject out-of-range rune indices. Every change syncs through
 * the dialer BE's block-entity update tag, so the client screen renders from BE data (no
 * menu data slots).
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DialerPackets {

    private static final String NETWORK_VERSION = "2";
    /** Maximum interaction distance (blocks squared: 8 blocks) for packet validation. */
    private static final double MAX_REACH_SQR = 64.0;

    private DialerPackets() {
    }

    // ------------------------------------------------------------------
    // Payload types + codecs
    // ------------------------------------------------------------------

    public static final CustomPacketPayload.Type<RunePressPayload> RUNE_PRESS_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_rune_press"));
    public static final CustomPacketPayload.Type<DialPayload> DIAL_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_dial"));
    public static final CustomPacketPayload.Type<ClosePayload> CLOSE_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_close"));
    public static final CustomPacketPayload.Type<ReadLocalPayload> READ_LOCAL_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_read_local"));
    public static final CustomPacketPayload.Type<ClearRunesPayload> CLEAR_RUNES_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_clear_runes"));
    public static final CustomPacketPayload.Type<KnownListPayload> KNOWN_LIST_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_known_list"));
    public static final CustomPacketPayload.Type<ExtendPayload> EXTEND_TYPE =
            new CustomPacketPayload.Type<>(id("dialer_extend"));

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(DoomgateMod.MODID, path);
    }

    public record RunePressPayload(BlockPos pos, int rune) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, RunePressPayload> STREAM_CODEC =
                new StreamCodec<>() {
                    @Override
                    public RunePressPayload decode(FriendlyByteBuf buf) {
                        return new RunePressPayload(buf.readBlockPos(), buf.readVarInt());
                    }

                    @Override
                    public void encode(FriendlyByteBuf buf, RunePressPayload payload) {
                        buf.writeBlockPos(payload.pos());
                        buf.writeVarInt(payload.rune());
                    }
                };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return RUNE_PRESS_TYPE;
        }
    }

    public record DialPayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, DialPayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new DialPayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return DIAL_TYPE;
        }
    }

    public record ClosePayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, ClosePayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new ClosePayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return CLOSE_TYPE;
        }
    }

    public record ReadLocalPayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, ReadLocalPayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new ReadLocalPayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return READ_LOCAL_TYPE;
        }
    }

    public record ClearRunesPayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, ClearRunesPayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new ClearRunesPayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return CLEAR_RUNES_TYPE;
        }
    }

    public record KnownListPayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, KnownListPayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new KnownListPayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return KNOWN_LIST_TYPE;
        }
    }

    public record ExtendPayload(BlockPos pos) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, ExtendPayload> STREAM_CODEC =
                CustomPacketPayload.codec(
                        (payload, buf) -> buf.writeBlockPos(payload.pos()),
                        buf -> new ExtendPayload(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return EXTEND_TYPE;
        }
    }

    // ------------------------------------------------------------------
    // Registration (mod bus)
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);
        registrar.playToServer(RUNE_PRESS_TYPE, RunePressPayload.STREAM_CODEC, DialerPackets::handleRunePress);
        registrar.playToServer(DIAL_TYPE, DialPayload.STREAM_CODEC, DialerPackets::handleDial);
        registrar.playToServer(CLOSE_TYPE, ClosePayload.STREAM_CODEC, DialerPackets::handleClose);
        registrar.playToServer(READ_LOCAL_TYPE, ReadLocalPayload.STREAM_CODEC, DialerPackets::handleReadLocal);
        registrar.playToServer(CLEAR_RUNES_TYPE, ClearRunesPayload.STREAM_CODEC, DialerPackets::handleClearRunes);
        registrar.playToServer(KNOWN_LIST_TYPE, KnownListPayload.STREAM_CODEC, DialerPackets::handleKnownList);
        registrar.playToServer(EXTEND_TYPE, ExtendPayload.STREAM_CODEC, DialerPackets::handleExtend);
    }

    // ------------------------------------------------------------------
    // Handlers (server-authoritative)
    // ------------------------------------------------------------------

    private static void handleRunePress(RunePressPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer == null) {
                return;
            }
            int rune = payload.rune();
            if (rune < 1 || rune > 36) {
                return; // §12: server-authoritative rune indices 1..36 only
            }
            new DialingSequence(dialer).onRunePressed(rune);
        });
    }

    private static void handleDial(DialPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).onDial();
            }
        });
    }

    private static void handleClose(ClosePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).onClose();
            }
        });
    }

    private static void handleReadLocal(ReadLocalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).readLocal();
            }
        });
    }

    private static void handleClearRunes(ClearRunesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).onClear();
            }
        });
    }

    private static void handleKnownList(KnownListPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).readKnown();
            }
        });
    }

    private static void handleExtend(ExtendPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DoomDialerBlockEntity dialer = resolveOpenDialer(context, payload.pos());
            if (dialer != null) {
                new DialingSequence(dialer).onExtend();
            }
        });
    }

    @Nullable
    private static DoomDialerBlockEntity resolveOpenDialer(IPayloadContext context, BlockPos pos) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return null;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return null;
        }
        if (!(player.containerMenu instanceof DoomDialerMenu menu) || !menu.getDialerPos().equals(pos)) {
            return null;
        }
        double dx = player.getX() - (pos.getX() + 0.5);
        double dy = player.getY() - (pos.getY() + 0.5);
        double dz = player.getZ() - (pos.getZ() + 0.5);
        if (dx * dx + dy * dy + dz * dz > MAX_REACH_SQR) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof DoomDialerBlockEntity dialer ? dialer : null;
    }
}
