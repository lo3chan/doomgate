package io.github.lo3chan.doomgate;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server configuration for Doomgate.
 *
 * <p>Registered as {@link net.neoforged.fml.config.ModConfig.Type#SERVER}: per-world
 * and synced from server to clients on connection (NeoForge 21.1 only syncs SERVER
 * configs; COMMON is not synced). The file name follows the mod id automatically
 * ({@code doomgate-server.toml}).
 *
 * <p>These {@link ModConfigSpec.ConfigValue} fields are holders only. Never call
 * {@code .get()} during mod construction (configs are not loaded yet and NeoForge
 * throws {@code IllegalStateException}). Values are safe to read after
 * {@code ModConfigEvent.Loading} has fired for {@link #SPEC} — in practice on the
 * server thread or from code invoked after player/connection config sync.
 *
 * <p>Fields mirror SPEC.md "Config" section; bridge/teleport toggles let the
 * optional Immersive Portals / fallback paths be disabled independently.
 */
public class DoomgateConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue CONNECTION_DURATION_SECONDS;
    public static final ModConfigSpec.BooleanValue ALLOW_INTERDIMENSIONAL;
    public static final ModConfigSpec.BooleanValue IP_BRIDGE_ENABLED;
    public static final ModConfigSpec.BooleanValue FALLBACK_TELEPORT_ENABLED;
    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");

        CONNECTION_DURATION_SECONDS = builder
                .comment("How long (in seconds) an established gate connection stays open before it closes automatically.")
                .defineInRange("connectionDurationSeconds", 300, 1, 86400);

        ALLOW_INTERDIMENSIONAL = builder
                .comment("Allow gate connections between different dimensions.")
                .define("allowInterdimensional", true);

        IP_BRIDGE_ENABLED = builder
                .comment("When Immersive Portals is present, create seamless portal pairs for open connections.")
                .define("ipBridgeEnabled", true);

        FALLBACK_TELEPORT_ENABLED = builder
                .comment("Allow fallback instant teleport across the event horizon when Immersive Portals is absent (or its bridge is disabled).")
                .define("fallbackTeleportEnabled", true);

        DEBUG_LOGGING = builder
                .comment("Enable verbose debug logging for dialing, connections and travel.")
                .define("debugLogging", false);

        builder.pop();

        SPEC = builder.build();
    }

    private DoomgateConfig() {
    }
}
