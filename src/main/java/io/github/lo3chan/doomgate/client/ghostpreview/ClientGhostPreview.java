package io.github.lo3chan.doomgate.client.ghostpreview;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.Candidate;
import io.github.lo3chan.doomgate.client.ghostpreview.GhostPreviewScoring.Cell;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Client ghost-preview overlay for ring assembly (SPEC §5.4, no helper item).
 *
 * <p>While the player holds a {@code gate_block} or {@code chevron_block} and targets a block,
 * {@link GhostPreviewScoring} infers the strictly unique best partial-ring interpretation on
 * {@code ClientLevel} (mirroring {@link GateDetector}'s 60-offset candidate generation and 98-check
 * scoring, client-side only). When two distinct centre/facing interpretations tie at the top, no
 * candidate is returned and the overlay stays silent rather than guessing an arbitrary centre.
 * Translucent wire boxes then mark only problem cells; correctly placed cells are skipped:
 * <ul>
 *   <li>missing {@code gate_block} cell → green {@code (0.20, 1.00, 0.40)};</li>
 *   <li>missing {@code chevron_block} locksocket → brighter emerald {@code (0.18, 0.83, 0.48)} at
 *       higher alpha (line width is clamped to 1 px on most GL drivers, so color/alpha distinguishes
 *       the two);</li>
 *   <li>wrong block or wrong {@code FACING} in a band cell → red {@code (1.00, 0.22, 0.18)}.</li>
 * </ul>
 * Aperture obstructions and missing solid plinth support are counted during scoring to match the
 * server detector, but are not outlined (SPEC §5.4 asks only for missing/misplaced ring cells).
 * Cells whose chunk is not loaded on the client ({@link net.minecraft.world.level.Level#isLoaded})
 * are reported as {@link GhostPreviewScoring#UNKNOWN}: excluded from match/mismatch counts and
 * never outlined, so they cannot masquerade as open air. The server detector loads/generates chunks
 * on demand, so this guard is a client-side advisory parity measure.
 *
 * <p><b>Known limitation (upstream placement convention):</b> {@code GateBlock} and
 * {@code ChevronBlock} have no {@code getStateForPlacement}, so survival placement always uses
 * {@code FACING=NORTH}. Trying the player's facing as a second candidate can therefore preview a
 * non-NORTH ring frame that current placement can never form; fixing the placement convention is
 * out of scope here.
 *
 * <p><b>Render stage / API:</b> {@link RenderLevelStageEvent.Stage#AFTER_PARTICLES} with a dedicated
 * unlit translucent line {@link RenderType} targeting {@link RenderStateShard#PARTICLES_TARGET},
 * emitting via vanilla {@link LevelRenderer#renderLineBox} into a short-lived
 * {@link MultiBufferSource.BufferSource} backed by its own {@link ByteBufferBuilder}. Unlike
 * {@code AFTER_TRANSLUCENT_BLOCKS}, {@code AFTER_PARTICLES} supplies the live level pose stack;
 * the camera translation is applied explicitly before emitting world-space boxes.
 *
 * <p><b>Perf:</b> inference runs at most on anchor/held/facing change or every 10 client ticks
 * (120 candidates × 98 cheap block-state reads); rendering only iterates the cached problem cells.
 *
 * <p>Registered by its own {@code @EventBusSubscriber(Dist.CLIENT)} — no edits to shared client
 * registration files. Headless build cannot verify visuals; see README/SPEC manual check list.
 */
@EventBusSubscriber(modid = DoomgateMod.MODID, value = Dist.CLIENT)
public final class ClientGhostPreview {

    private static final int REFRESH_TICKS = 10;
    private static final int HINT_THROTTLE_TICKS = 60;
    private static final double INSET = 0.03;

    private static final float RING_GREEN_R = 0.20f, RING_GREEN_G = 1.00f, RING_GREEN_B = 0.40f, RING_GREEN_A = 0.60f;
    private static final float SOCKET_GREEN_R = 0.18f, SOCKET_GREEN_G = 0.83f, SOCKET_GREEN_B = 0.48f, SOCKET_GREEN_A = 0.95f;
    private static final float MISPLACED_R = 1.00f, MISPLACED_G = 0.22f, MISPLACED_B = 0.18f, MISPLACED_A = 0.80f;

    /** Line render type matched to the AFTER_PARTICLES target; no depth write. */
    private static final RenderType GHOST_LINES = RenderType.create(
            "doomgate_ghost_preview_lines",
            DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,
            1536, false, false, CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(2.0)))
                    .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setOutputState(RenderStateShard.PARTICLES_TARGET)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private static String cacheKey;
    private static long lastComputeTick = Long.MIN_VALUE;
    @Nullable private static Candidate cached;

    @Nullable private static String lastHintCandidate;
    private static long lastHintTick = GhostPreviewScoring.NO_HINT_TICK;

    private ClientGhostPreview() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (mc.level == null || player == null || !player.isAlive()) {
            reset();
            return;
        }

        String heldKind = heldKind(player.getMainHandItem());
        if (heldKind == null) {
            reset();
            return;
        }
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            reset();
            return;
        }
        BlockPos anchor = hit.getBlockPos();
        Direction anchorFacing = anchorFacing(mc.level.getBlockState(anchor));
        Direction playerFacing = Direction.fromYRot(player.getYRot());
        int[] facings = {
                GateDetector.facingIndex(anchorFacing != null ? anchorFacing : playerFacing),
                GateDetector.facingIndex(playerFacing)
        };

        String key = mc.level.dimension().location() + "@" + System.identityHashCode(mc.level)
                + "|" + heldKind + "|" + anchor.getX() + "," + anchor.getY() + "," + anchor.getZ()
                + "|" + facings[0] + "," + facings[1];
        long now = mc.level.getGameTime();
        if (cached == null || !key.equals(cacheKey)
                || lastComputeTick < 0 || (now >= lastComputeTick && now - lastComputeTick >= REFRESH_TICKS)) {
            cached = GhostPreviewScoring.bestCandidate(
                    anchor.getX(), anchor.getY(), anchor.getZ(), facings,
                    (x, y, z, expectedFacing) -> {
                        BlockPos pos = new BlockPos(x, y, z);
                        // ClientLevel.getBlockState substitutes an all-air chunk for unloaded positions;
                        // isLoaded (ClientChunkCache.hasChunk, no forced load) keeps them UNKNOWN instead.
                        if (!mc.level.isLoaded(pos)) {
                            return GhostPreviewScoring.UNKNOWN;
                        }
                        return kindAt(mc.level.getBlockState(pos), expectedFacing);
                    });
            cacheKey = key;
            lastComputeTick = now;
        }

        Candidate candidate = cached;
        if (candidate == null || !candidate.hasIssues()) {
            lastHintCandidate = null;
            return;
        }

        // Legend hint: once per candidate change, throttled so it never spams the action bar.
        String candidateKey = candidate.centerX() + "," + candidate.centerY() + ","
                + candidate.centerZ() + "," + candidate.facing();
        if (GhostPreviewScoring.shouldShowHint(
                candidateKey, lastHintCandidate, now, lastHintTick, HINT_THROTTLE_TICKS)) {
            lastHintCandidate = candidateKey;
            lastHintTick = now;
            player.displayClientMessage(Component.translatable("ghost.hint.ring_preview"), true);
        }

        PoseStack pose = event.getPoseStack();
        Vec3 cameraPos = event.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        ByteBufferBuilder scratch = new ByteBufferBuilder(1536);
        try {
            MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(scratch);
            VertexConsumer buffer = buffers.getBuffer(GHOST_LINES);
            for (Cell cell : candidate.missing()) {
                emitCell(pose, buffer, cell);
            }
            for (Cell cell : candidate.misplaced()) {
                emitCell(pose, buffer, cell);
            }
            buffers.endBatch(GHOST_LINES);
        } finally {
            scratch.close();
            pose.popPose();
        }
    }

    private static void reset() {
        cacheKey = null;
        cached = null;
        lastComputeTick = GhostPreviewScoring.NO_HINT_TICK;
        lastHintCandidate = null;
        lastHintTick = GhostPreviewScoring.NO_HINT_TICK;
    }

    @Nullable
    private static String heldKind(ItemStack stack) {
        if (stack.is(ModBlocks.GATE_BLOCK_ITEM)) {
            return "gate_block";
        }
        if (stack.is(ModBlocks.CHEVRON_BLOCK_ITEM)) {
            return "chevron_block";
        }
        return null;
    }

    @Nullable
    private static Direction anchorFacing(BlockState state) {
        if ((state.getBlock() instanceof GateBlock || state.getBlock() instanceof ChevronBlock)
                && state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return state.getValue(HorizontalDirectionalBlock.FACING);
        }
        return null;
    }

    /**
     * Mirrors GateDetector's block-state classification, including FACING correctness.
     * For {@link GhostPreviewScoring#SUPPORT_QUERY}, answers the support cell's solidity directly
     * ({@code support.isSolid()} on the server), since a gate/chevron block is solid as support.
     */
    @SuppressWarnings("deprecation") // BlockState.isSolid() is the 1.21.1 legacy "full collision" flag
    private static String kindAt(BlockState state, int expectedFacing) {
        if (expectedFacing == GhostPreviewScoring.SUPPORT_QUERY) {
            return state.isSolid() ? GhostPreviewScoring.SOLID : GhostPreviewScoring.OPEN;
        }
        if (state.getBlock() instanceof GateBlock) {
            return GateDetector.facingIndex(state.getValue(GateBlock.FACING)) == expectedFacing
                    ? GhostPreviewScoring.GATE : GhostPreviewScoring.GATE_WRONG_FACING;
        }
        if (state.getBlock() instanceof ChevronBlock) {
            return GateDetector.facingIndex(state.getValue(ChevronBlock.FACING)) == expectedFacing
                    ? GhostPreviewScoring.CHEVRON : GhostPreviewScoring.CHEVRON_WRONG_FACING;
        }
        return GateDetector.isOpenAperture(state) ? GhostPreviewScoring.OPEN : GhostPreviewScoring.SOLID;
    }

    private static void emitCell(PoseStack pose, VertexConsumer buffer, Cell cell) {
        switch (cell.kind()) {
            case RING_MISSING -> LevelRenderer.renderLineBox(pose, buffer,
                    cell.x() + INSET, cell.y() + INSET, cell.z() + INSET,
                    cell.x() + 1 - INSET, cell.y() + 1 - INSET, cell.z() + 1 - INSET,
                    RING_GREEN_R, RING_GREEN_G, RING_GREEN_B, RING_GREEN_A);
            case SOCKET_MISSING -> LevelRenderer.renderLineBox(pose, buffer,
                    cell.x() + INSET, cell.y() + INSET, cell.z() + INSET,
                    cell.x() + 1 - INSET, cell.y() + 1 - INSET, cell.z() + 1 - INSET,
                    SOCKET_GREEN_R, SOCKET_GREEN_G, SOCKET_GREEN_B, SOCKET_GREEN_A);
            case RING_MISPLACED, SOCKET_MISPLACED -> LevelRenderer.renderLineBox(pose, buffer,
                    cell.x() + INSET, cell.y() + INSET, cell.z() + INSET,
                    cell.x() + 1 - INSET, cell.y() + 1 - INSET, cell.z() + 1 - INSET,
                    MISPLACED_R, MISPLACED_G, MISPLACED_B, MISPLACED_A);
        }
    }
}
