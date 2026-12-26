package io.github.lo3chan.doomgate.sound;

import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.dialing.DialerStatus;
import io.github.lo3chan.doomgate.init.ModDialer;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.GateRecord;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateState;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server-side polling sound feedback for gates and Doom Dialers (Wave 10b, SPEC §6.4/§7/
 * cut-list #4). Observes state transitions each tick instead of hooking block-entity code,
 * so it needs zero edits to {@link GateBlockEntity}, {@link DoomDialerBlockEntity} or the
 * teleporter.
 *
 * <p>Runs on {@code ServerTickEvent.Post} (GAME bus, server thread). Each tick it resolves
 * every registered gate via {@link ConnectionManager#allGates()} (the same record -&gt;
 * dimension/center -&gt; master-cell -&gt; BE pattern used by the gate/teleporter code) and
 * compares its {@link GateState} with the last observed state:
 * <ul>
 *   <li>DIALING -&gt; GATEWARM: {@code doomgate:kawoosh} at the gate, vol 1.0, pitch 1.0.</li>
 *   <li>GATEWARM -&gt; OPEN: {@code doomgate:gate_chime}, vol 0.7, pitch 1.0.</li>
 *   <li>OPEN -&gt; CLOSING: {@code doomgate:gate_close}, vol 0.8, pitch 1.0 (covers timeout,
 *       manual close, and peer-driven close; CLOSING -&gt; IDLE is silent).</li>
 * </ul>
 *
 * <p>Linked dialers are discovered by scanning loaded blocks within Manhattan-inclusive
 * ±11 of each registered gate's center every {@link #DISCOVERY_INTERVAL} ticks (covers the
 * ±5 band plus the 6-block use-link radius), then polled every tick:
 * <ul>
 *   <li>Entered-rune count increases: {@code doomgate:rune_lock} at the dialer, vol 0.6,
 *       pitch {@code 0.9 + 0.05 * count}.</li>
 *   <li>Status first becomes UNKNOWN/SELF/DUPLICATE/BUSY/OFFLINE/FORBIDDEN:
 *       {@code doomgate:dial_error}, vol 0.7, pitch 1.0.</li>
 *   <li>Status first becomes TIMEOUT: {@code doomgate:dial_error}, vol 0.7, pitch 0.8
 *       (deliberately lower-pitched than a direct fault so the timeout reads distinctly;
 *       chosen over silence because SPEC §6.4 defines TIMEOUT as player-facing feedback).</li>
 * </ul>
 *
 * <p>First sight of any gate/dialer only records its baseline state (no sound), so
 * loading a world or crossing chunk borders never replays stale cues. Tracking maps are
 * bounded to currently-resolvable entries: entries whose level/BE is unavailable or that
 * throw are swallowed and pruned every tick, and dialers that unlink/disappear are dropped.
 * Sounds are always on (no config gate); failure of one entity's playback never breaks
 * the tick loop or other entities. Server thread only.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class GateSoundTicker {

    /** Ticks between linked-dialer discovery scans around registered gates. */
    static final int DISCOVERY_INTERVAL = 5;
    /** Horizontal/vertical scan radius around a gate center (band ±5 + link/use radius 6). */
    private static final int DISCOVERY_RADIUS = 11;

    private record DialerKey(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private record DialerSnapshot(int runeCount, DialerStatus status) {
    }

    private static MinecraftServer activeServer;
    private static int discoveryCountdown;
    private static final Map<UUID, GateState> LAST_GATE_STATE = new HashMap<>();
    private static final Map<DialerKey, DialerSnapshot> LAST_DIALER = new HashMap<>();

    private GateSoundTicker() {
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        pollServer(event.getServer());
    }

    /**
     * One polling pass over all registered gates and tracked linked dialers. Public so
     * GameTests can drive it directly; the event subscriber calls it once per server tick.
     * Never throws into the tick loop.
     */
    public static void pollServer(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (server != activeServer) {
            activeServer = server;
            LAST_GATE_STATE.clear();
            LAST_DIALER.clear();
            discoveryCountdown = 0;
        }
        ConnectionManager manager;
        try {
            manager = new ConnectionManager(server);
        } catch (RuntimeException e) {
            return;
        }

        if (discoveryCountdown-- <= 0) {
            discoveryCountdown = DISCOVERY_INTERVAL - 1;
            discoverDialers(server, manager);
        }

        pollGates(server, manager);
        pollDialers(server);
    }

    // ------------------------------------------------------------------
    // Gates
    // ------------------------------------------------------------------

    private static void pollGates(MinecraftServer server, ConnectionManager manager) {
        Set<UUID> seen = new HashSet<>();
        try {
            for (GateRecord record : manager.allGates()) {
                UUID id = record.id();
                try {
                    ServerLevel level = server.getLevel(record.dimension());
                    if (level == null) {
                        LAST_GATE_STATE.remove(id);
                        continue;
                    }
                    BlockPos master = GateDetector.masterPos(record.centerBlock());
                    if (!level.isLoaded(master)) {
                        LAST_GATE_STATE.remove(id);
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(master);
                    if (!(be instanceof GateBlockEntity gate) || !gate.isFormed()) {
                        LAST_GATE_STATE.remove(id);
                        continue;
                    }
                    seen.add(id);
                    GateState current = gate.getState();
                    GateState previous = LAST_GATE_STATE.put(id, current);
                    if (previous == null || previous == current) {
                        continue; // first observation is baseline-only; steady states are silent
                    }
                    playGateTransition(level, master, previous, current);
                } catch (RuntimeException e) {
                    LAST_GATE_STATE.remove(id); // swallow + prune per-entry
                }
            }
        } catch (RuntimeException ignored) {
            // registry enumeration failure: leave existing entries to prune naturally
        }
        LAST_GATE_STATE.keySet().retainAll(seen);
    }

    private static void playGateTransition(ServerLevel level, BlockPos pos,
                                           GateState previous, GateState current) {
        if (previous == GateState.DIALING && current == GateState.GATEWARM) {
            play(level, pos, ModSounds.KAWOOSH.get(), 1.0F, 1.0F);
        } else if (previous == GateState.GATEWARM && current == GateState.OPEN) {
            play(level, pos, ModSounds.GATE_CHIME.get(), 0.7F, 1.0F);
        } else if (previous == GateState.OPEN && current == GateState.CLOSING) {
            play(level, pos, ModSounds.GATE_CLOSE.get(), 0.8F, 1.0F);
        }
        // CLOSING -> IDLE (and all other transitions) are intentionally silent.
    }

    // ------------------------------------------------------------------
    // Dialers
    // ------------------------------------------------------------------

    private static void discoverDialers(MinecraftServer server, ConnectionManager manager) {
        try {
            for (GateRecord record : manager.allGates()) {
                try {
                    ServerLevel level = server.getLevel(record.dimension());
                    if (level == null) {
                        continue;
                    }
                    BlockPos center = record.centerBlock();
                    BlockPos min = center.offset(-DISCOVERY_RADIUS, -DISCOVERY_RADIUS, -DISCOVERY_RADIUS);
                    BlockPos max = center.offset(DISCOVERY_RADIUS, DISCOVERY_RADIUS, DISCOVERY_RADIUS);
                    for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                        BlockPos immutable = pos.immutable();
                        if (!level.isLoaded(immutable)) {
                            continue;
                        }
                        if (!level.getBlockState(immutable).is(ModDialer.DHD_BLOCK)) {
                            continue;
                        }
                        if (!(level.getBlockEntity(immutable) instanceof DoomDialerBlockEntity dialer)
                                || !dialer.isLinked()) {
                            continue;
                        }
                        DialerKey key = new DialerKey(record.dimension(), immutable);
                        LAST_DIALER.putIfAbsent(key, snapshot(dialer)); // baseline only on discovery
                    }
                } catch (RuntimeException ignored) {
                    // skip this gate's neighbourhood; next scan retries
                }
            }
        } catch (RuntimeException ignored) {
            // registry enumeration failure
        }
    }

    private static void pollDialers(MinecraftServer server) {
        Set<DialerKey> seen = new HashSet<>();
        for (DialerKey key : new java.util.ArrayList<>(LAST_DIALER.keySet())) {
            try {
                ServerLevel level = server.getLevel(key.dimension());
                if (level == null || !level.isLoaded(key.pos())) {
                    LAST_DIALER.remove(key);
                    continue;
                }
                BlockEntity be = level.getBlockEntity(key.pos());
                if (!(be instanceof DoomDialerBlockEntity dialer) || !dialer.isLinked()) {
                    LAST_DIALER.remove(key);
                    continue;
                }
                seen.add(key);
                DialerSnapshot current = snapshot(dialer);
                DialerSnapshot previous = LAST_DIALER.put(key, current);
                if (previous == null) {
                    continue;
                }
                int count = current.runeCount();
                if (count > previous.runeCount() && count > 0) {
                    float pitch = 0.9F + 0.05F * count;
                    play(level, key.pos(), ModSounds.RUNE_LOCK.get(), 0.6F, pitch);
                }
                if (current.status() != previous.status()) {
                    if (isDialError(current.status())) {
                        play(level, key.pos(), ModSounds.DIAL_ERROR.get(), 0.7F, 1.0F);
                    } else if (current.status() == DialerStatus.TIMEOUT) {
                        play(level, key.pos(), ModSounds.DIAL_ERROR.get(), 0.7F, 0.8F);
                    }
                }
            } catch (RuntimeException e) {
                LAST_DIALER.remove(key); // swallow + prune per-entry
            }
        }
        LAST_DIALER.keySet().retainAll(seen);
    }

    private static boolean isDialError(DialerStatus status) {
        return status == DialerStatus.UNKNOWN
                || status == DialerStatus.SELF
                || status == DialerStatus.DUPLICATE
                || status == DialerStatus.BUSY
                || status == DialerStatus.OFFLINE
                || status == DialerStatus.FORBIDDEN;
    }

    private static DialerSnapshot snapshot(DoomDialerBlockEntity dialer) {
        return new DialerSnapshot(dialer.getEnteredCount(), dialer.getLastStatus());
    }

    private static void play(ServerLevel level, BlockPos pos, @Nullable SoundEvent event,
                             float volume, float pitch) {
        if (event == null) {
            return;
        }
        // null player = broadcast to all tracking clients around pos (server-side playSound).
        level.playSound(null, pos, event, SoundSource.BLOCKS, volume, pitch);
    }
}
