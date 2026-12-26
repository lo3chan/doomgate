package io.github.lo3chan.vanillagate;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common (server-synced where relevant) configuration for VanillaGate.
 * Fields mirror SPEC.md "Config" section; bridge/teleport toggles let the
 * optional Immersive Portals / fallback paths be disabled independently.
 */
public class CommonConfig {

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

    private CommonConfig() {
    }
}
