package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for Wave 3 ring detection (SPEC §16 item 1, first two cases).
 *
 * <p>Uses the {@code doomgate:empty} 3x3x3 template from the GameTest harness
 * (docs/GAMETEST-HARNESS.md); the ring is built block-by-block via the helper around a
 * chosen center, including its solid support block below the master cell {@code (0,-5)}.
 * The two tests use different vertical bands (relative y 3..13 vs y 20..30) so their
 * 11x11 rings cannot collide even if the GameTest grid runs them in the same batch.
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class RingGameTests {

    private RingGameTests() {
    }

    /**
     * Builds a full valid ring (51 gate_block + 9 chevron_block, all FACING=NORTH) on a
     * solid support, lets the scheduled detection tick run, then asserts the master
     * GateBlockEntity is formed with the right center and facing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ringValidFormsAndRegisters(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 8, 0);
        BlockPos master = center.below(5); // relative (0,3,0)

        placeRing(helper, center, Direction.NORTH, null);

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GateBlockEntity be = helper.getBlockEntity(master);
                    helper.assertTrue(be.isFormed(), "GateBlockEntity at master " + master + " should be formed after valid ring");
                    helper.assertTrue(be.getFacing() == Direction.NORTH, "BE facing should be NORTH, got " + be.getFacing());
                    helper.assertTrue(be.getCenter().equals(helper.absolutePos(center)),
                            "BE center should be absolute " + helper.absolutePos(center) + ", got " + be.getCenter());

                    // Also exercise the detector directly: must validate the same ring.
                    GateDetector.Result result = GateDetector.validate(helper.getLevel(), helper.absolutePos(center), Direction.NORTH);
                    helper.assertTrue(result.valid(), "direct validate should pass, failure: " + result.failureReason());
                    helper.assertTrue(result.master().equals(helper.absolutePos(master)), "result master pos mismatch");
                })
                .thenSucceed();
    }

    /**
     * Same construction as the valid ring but with one ring cell omitted (the
     * {@code (+5,0)} gate_block cell). Asserts detection fails, reports the missing cell
     * in its first-failure reason, and leaves the master BE unformed.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ringMissingOneBlockFails(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 25, 0);
        BlockPos master = center.below(5); // relative (0,20,0)
        Offset missing = new Offset(5, 0);

        placeRing(helper, center, Direction.NORTH, missing);

        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    GateBlockEntity be = helper.getBlockEntity(master);
                    helper.assertTrue(!be.isFormed(), "GateBlockEntity at master must stay unformed when a ring block is missing");

                    BlockPos trigger = helper.absolutePos(center.offset(missing.u(), missing.v(), 0).offset(-1, 0, 0));
                    GateDetector.Result result = GateDetector.checkAndUpdate(helper.getLevel(), trigger, Direction.NORTH);
                    helper.assertTrue(!result.valid(), "ring with a missing block must fail detection");
                    helper.assertTrue(result.failureReason() != null && result.failureReason().contains("Missing"),
                            "failure reason should report the missing cell, got: " + result.failureReason());
                    BlockPos missingWorld = helper.absolutePos(center.offset(missing.u(), missing.v(), 0));
                    helper.assertTrue(missingWorld.equals(result.failurePos()),
                            "failurePos should be the missing cell " + missingWorld + ", got " + result.failurePos());
                    helper.assertTrue(!be.isFormed(), "BE must remain unformed after failed detection");
                })
                .thenSucceed();
    }

    /**
     * Standalone Rune Locksocket light emission: chevron_block emits light level 7 on placement
     * (emerald rune core glow, no formed-ring dependency), while gate_block stays unlit.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void chevronEmitsLight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockState chevronState = ModBlocks.CHEVRON_BLOCK.defaultBlockState();
        helper.setBlock(pos, chevronState);
        helper.assertTrue(chevronState.getLightEmission() == 7,
                "chevron_block should emit light 7 standalone, got " + chevronState.getLightEmission());
        helper.assertTrue(ModBlocks.GATE_BLOCK.defaultBlockState().getLightEmission() == 0,
                "gate_block must stay unlit");
        helper.succeed();
    }

    /**
     * Places solid support below the master, the ring band cells (gate_block), and the
     * locksocket cells (chevron_block) for a north-facing vertical ring at {@code center}.
     * If {@code skip} is non-null, that band cell is left as air.
     */
    private static void placeRing(GameTestHelper helper, BlockPos center, Direction facing, Offset skip) {
        helper.setBlock(center.offset(0, -6, 0), Blocks.STONE); // support under master (0,-5)
        BlockState gateState = ModBlocks.GATE_BLOCK.defaultBlockState().setValue(GateBlock.FACING, facing);
        BlockState chevronState = ModBlocks.CHEVRON_BLOCK.defaultBlockState().setValue(ChevronBlock.FACING, facing);
        for (Offset offset : GateGeometry.RING_OFFSETS) {
            if (offset.equals(skip)) {
                continue;
            }
            helper.setBlock(new BlockPos(center.getX() + offset.u(), center.getY() + offset.v(), center.getZ()), gateState);
        }
        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            if (offset.equals(skip)) {
                continue;
            }
            helper.setBlock(new BlockPos(center.getX() + offset.u(), center.getY() + offset.v(), center.getZ()), chevronState);
        }
    }
}
