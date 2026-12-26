package io.github.lo3chan.doomgate.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for Doomgate, run by {@code ./gradlew runGameTestServer}.
 *
 * <p>Registration (NeoForge 1.21.1): {@link GameTestHolder} on this class makes
 * {@code GameTestHooks} pick up every {@link GameTest}-annotated method automatically
 * when the gametest system is enabled (GameTestServer run, IDE, or
 * {@code -Dneoforge.enableGameTest=true}). {@code @GameTestHolder("doomgate")} sets the
 * template namespace, which must match {@code neoforge.enabledGameTestNamespaces}
 * (already set to the mod id for all run configs in build.gradle).
 *
 * <p>Template: {@code @PrefixGameTestTemplate(false)} keeps the structure name exactly
 * {@code doomgate:empty} (data/doomgate/structure/empty.nbt, a 3x3x3 all-air structure)
 * instead of prefixing it with the class name. See docs/GAMETEST-HARNESS.md.
 *
 * <p>These classes are inert in a normal/production launch: gametests are only
 * registered when the gametest system is enabled.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class DoomgateGameTests {

    private DoomgateGameTests() {
    }

    /**
     * Trivial harness smoke test: proves the headless GameTestServer boots, registers
     * this test under the {@code doomgate} namespace, places the structure, ticks, and
     * that a block set by the test is readable back from the world.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void placedBlockIsPresent(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, Blocks.STONE);
        helper.assertBlockPresent(Blocks.STONE, 1, 1, 1);
        helper.assertTrue(
                helper.getBlockState(new BlockPos(1, 1, 1)).is(Blocks.STONE),
                "placed stone missing at relative 1,1,1");
        helper.succeed();
    }
}
