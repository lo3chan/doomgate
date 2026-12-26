package io.github.lo3chan.doomgate.stargate;

import io.github.lo3chan.doomgate.address.AddressCodec;
import io.github.lo3chan.doomgate.address.RuneAddress;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Thin Minecraft-type adapter onto the pure-Java addressing codec (SPEC §6.2).
 *
 * <p>The codec lives in {@code io.github.lo3chan.doomgate.address} and takes plain
 * primitives; this class is the single place where {@link ResourceKey}/{@link BlockPos}
 * are converted for encoding and where canonical strings are parsed. If the codec API
 * ever changes, only this file needs re-pointing. No block-entity types are referenced.
 */
public final class GateAddressing {

    private GateAddressing() {
    }

    /**
     * Deterministic address for a gate at {@code centerBlock} in {@code dimension}
     * (SPEC §6.2 FNV-1a over namespace hash, path hash, x, y, z).
     */
    public static RuneAddress addressFor(ResourceKey<Level> dimension, BlockPos centerBlock) {
        ResourceLocation location = dimension.location();
        return AddressCodec.encode(
                location.getNamespace(),
                location.getPath(),
                centerBlock.getX(),
                centerBlock.getY(),
                centerBlock.getZ());
    }

    /** Canonical dash-separated 7-rune string, e.g. {@code "12-34-5-8-21-30-0"} (§6.1). */
    public static String canonical(RuneAddress address) {
        return address.toString();
    }

    /** Strict canonical parse; empty for malformed input. */
    public static Optional<RuneAddress> parseCanonical(String canonical) {
        return RuneAddress.tryParse(canonical);
    }

    /** Dimension id string form used in SavedData NBT: {@code "namespace:path"}. */
    public static String dimensionId(ResourceKey<Level> dimension) {
        return dimension.location().toString();
    }

    /** Inverse of {@link #dimensionId(ResourceKey)}; empty if the string is malformed. */
    public static Optional<ResourceKey<Level>> dimensionFromId(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return Optional.empty();
        }
        return Optional.of(ResourceKey.create(Registries.DIMENSION, location));
    }
}
