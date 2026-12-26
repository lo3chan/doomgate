package io.github.lo3chan.doomgate.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.lo3chan.doomgate.DoomgateMod;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.stargate.GateState;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Green arcane-fire event horizon renderer for the master {@link GateBlockEntity} (SPEC §11,
 * THEME.md §2). Registered from {@code client/ClientModEvents} on {@code Dist.CLIENT} only;
 * no client-only class is loaded on a dedicated server or in headless GameTests.
 *
 * <p><b>Placement:</b> the BE sits at the master cell {@code (0,-5)}; the aperture center is
 * {@code C = BE + (0.5, 5.5, 0.5)} in the plane whose outward normal is {@code be.getFacing()},
 * with horizontal tangent {@code facing.getClockWise()} and vertical tangent {@code (0,1,0)}.
 * Radius is 3.5 blocks (7-block diameter, SPEC §5/§11). Double-sided via {@code NO_CULL}.
 *
 * <p><b>RenderType / alpha falloff:</b> custom composite render types based on the 1.21.1
 * unlit/emissive entity shader ({@link RenderStateShard#RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER})
 * with {@link RenderStateShard#NO_CULL} (both sides), {@link RenderStateShard#COLOR_WRITE}
 * (depth test on, depth write off), full-bright lightmap and up normal so lighting never darkens
 * the horizon. One translucent base pass and one additive crest/flash pass. The 16×16
 * {@code event_horizon.png} texture is fully opaque (alpha = 255 everywhere), so circular alpha
 * falloff is achieved shader-less by a radial disc mesh (32 sectors × 5 bands) whose outer rim
 * has per-vertex alpha fading smoothly to zero; the texture's own alpha is still honored by the
 * shader's discard threshold. All vertex tints come from the THEME palette and satisfy
 * {@code G > B > R}; multiplying/addition over the green-dominant texture preserves that rule.
 *
 * <p><b>State timing:</b> {@code GateBlockEntity.stateSinceGameTime} is persisted/synced in NBT
 * but has no public getter, and the BE must not be edited by this wave. We therefore track the
 * client {@link net.minecraft.world.level.Level#getGameTime()} when each state is first observed
 * (at most one sync-packet delay, normally the same tick) and derive kawoosh/collapse progress
 * from {@link GateState#KAWOOSH_TICKS} (12) and {@link GateState#COLLAPSE_TICKS} (6). No wall
 * clock is used. OPEN glow pulses over the 9 locked sockets of the complete ring (no synced
 * socket-count getter exists).
 *
 * <p><b>State → visual (SPEC §11):</b>
 * <ul>
 *   <li>INVALID / unformed / IDLE: nothing rendered (dormant ring cells also stay unformed).</li>
 *   <li>DIALING: faint small gathering precursor (SPEC §11 leaves this 1-tick state silent;
 *       a low-alpha swirl avoids a hard pop into the kawoosh).</li>
 *   <li>GATEWARM: 12-tick opaque center-outward kawoosh surge, outward bulge, {@code #C4FFE8}
 *       inner flash and {@code #5FFFC0} crest; entity blocking is server-authoritative.</li>
 *   <li>OPEN: full-radius translucent swirling green fire with UV/time scroll and socket pulse.</li>
 *   <li>CLOSING: 6-tick inward collapse, negative bulge, void tint and fade to zero.</li>
 * </ul>
 *
 * <p><b>Manual visual checks remaining (headless build cannot render):</b>
 * <ol>
 *   <li>Formed gate in IDLE shows no horizon; dormant ring cells never draw.</li>
 *   <li>Dial → GATEWARM shows a 0.6 s solid green surge with bright inner flash and outward bulge.</li>
 *   <li>OPEN shows a full 7-block circular green-dominant swirl (G &gt; B &gt; R, no blue),
 *       visible and correctly oriented from both front and back sides.</li>
 *   <li>Close → CLOSING collapses inward over 6 ticks, then vanishes on IDLE.</li>
 *   <li>Ring blocks occlude the rim; horizon is equally bright in lit and dark areas;
 *       no Z-fighting or square texture edges.</li>
 * </ol>
 */
public final class HorizonRenderer implements BlockEntityRenderer<GateBlockEntity> {

    private static final ResourceLocation HORIZON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(DoomgateMod.MODID, "textures/block/event_horizon.png");

    /** Radius of the 7-wide aperture (SPEC §5.1 / §11). */
    private static final float APERTURE_RADIUS = 3.5f;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final int SECTORS = 32;
    private static final int BANDS = 5;

    /** THEME.md §2 horizon palette: every entry satisfies G > B > R. */
    private static final int VOID_RGB = 0x0E3B32;
    private static final int BODY_RGB = 0x19A882;
    private static final int CREST_RGB = 0x5FFFC0;
    private static final int FLASH_RGB = 0xC4FFE8;

    /** Base translucent, unlit, double-sided, no depth write. */
    private static final RenderType BASE_TYPE = horizonRenderType("doomgate_horizon_base",
            RenderStateShard.TRANSLUCENT_TRANSPARENCY);

    /** Additive crest / establish-flash layer, same unlit double-sided state. */
    private static final RenderType CREST_TYPE = horizonRenderType("doomgate_horizon_crest",
            RenderStateShard.ADDITIVE_TRANSPARENCY);

    private GateState lastState;
    private long stateEnteredGameTime;

    public HorizonRenderer(BlockEntityRendererProvider.Context context) {
        // No stateless render dependencies; context is unused.
    }

    private static RenderType horizonRenderType(String name, RenderStateShard.TransparencyStateShard transparency) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.TRIANGLES,
                256, false, true, RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(HORIZON_TEXTURE, false, false))
                        .setTransparencyState(transparency)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(RenderStateShard.NO_OVERLAY)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static boolean hasHorizon(GateState state) {
        return state == GateState.DIALING || state == GateState.GATEWARM
                || state == GateState.OPEN || state == GateState.CLOSING;
    }

    @Override
    public boolean shouldRender(GateBlockEntity be, Vec3 cameraPos) {
        if (!be.isFormed() || !hasHorizon(be.getState())) {
            lastState = null; // reset the client-side state timer when the horizon disappears
            return false;
        }
        return true;
    }

    @Override
    public void render(GateBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        GateState state = be.getState();
        if (!be.isFormed() || !hasHorizon(state)) {
            return;
        }

        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        if (state != lastState) {
            lastState = state;
            stateEnteredGameTime = now;
        }
        float elapsed = Math.max(0.0f, (float) (now - stateEnteredGameTime) + partialTick);
        float time = (float) now + partialTick;
        Visual visual = visualFor(state, elapsed, time);

        // BE (0,-5) -> aperture center C_block + 0.5 = BE + (0.5, 5.5, 0.5).
        poseStack.pushPose();
        poseStack.translate(0.5f, 5.5f, 0.5f);
        PoseStack.Pose pose = poseStack.last();

        Direction facing = be.getFacing();
        Direction rightDir = facing.getClockWise();
        float[] right = {rightDir.getStepX(), 0.0f, rightDir.getStepZ()};
        float[] up = {0.0f, 1.0f, 0.0f};
        float[] normal = {facing.getStepX(), facing.getStepY(), facing.getStepZ()};

        emitDisc(buffers.getBuffer(BASE_TYPE), pose, right, up, normal, visual, time, false);
        if (visual.overlayAlpha() > 0.005f) {
            emitDisc(buffers.getBuffer(CREST_TYPE), pose, right, up, normal, visual, time, true);
        }
        poseStack.popPose();
    }

    private static Visual visualFor(GateState state, float elapsed, float time) {
        return switch (state) {
            case DIALING -> {
                float dial = clamp(elapsed / 20.0f, 0.0f, 1.0f);
                yield new Visual(0.30f + 0.25f * dial, 0.12f + 0.14f * dial, 0.05f,
                        0.020f, 1.2f, BODY_RGB, VOID_RGB, VOID_RGB, 0.04f, 0.0f, 0.0f);
            }
            case GATEWARM -> {
                // 12-tick kawoosh (SPEC §7): center-outward surge, solid fire, #C4FFE8 flash.
                float k = clamp(elapsed / GateState.KAWOOSH_TICKS, 0.0f, 1.0f);
                float surge = 1.0f - (1.0f - k) * (1.0f - k) * (1.0f - k);
                yield new Visual(0.38f + 0.62f * surge + 0.025f * sin(time * 0.9f),
                        0.96f, 0.90f * surge, 0.085f, 0.8f + 2.4f * (1.0f - k),
                        FLASH_RGB, CREST_RGB, VOID_RGB,
                        0.24f + 0.10f * sin(k * (float) Math.PI), 0.34f * (1.0f - 0.6f * k), 0.08f);
            }
            case OPEN -> {
                // Full swirl; glow pulses with the 9 locked sockets of a formed ring.
                float pulse = 0.5f + 0.5f * sin(time * 0.18f);
                yield new Visual(1.0f + 0.015f * sin(time * 0.12f), 0.80f + 0.06f * pulse,
                        0.14f + 0.05f * sin(time * 0.10f), 0.035f, 1.6f,
                        CREST_RGB, BODY_RGB, VOID_RGB, 0.16f + 0.09f * pulse, 0.0f, 0.045f);
            }
            case CLOSING -> {
                // 6-tick inward collapse (SPEC §7).
                float c = clamp(elapsed / GateState.COLLAPSE_TICKS, 0.0f, 1.0f);
                yield new Visual(Math.max(0.02f, 1.0f - c * c), 0.80f * (1.0f - c),
                        -0.35f * c, -0.09f, 2.2f + 2.0f * c,
                        BODY_RGB, VOID_RGB, VOID_RGB, 0.08f * (1.0f - c), 0.0f, 0.0f);
            }
            default -> new Visual(0.0f, 0.0f, 0.0f, 0.0f, 0.0f,
                    VOID_RGB, VOID_RGB, VOID_RGB, 0.0f, 0.0f, 0.0f);
        };
    }

    private static void emitDisc(VertexConsumer buffer, PoseStack.Pose pose,
                                 float[] right, float[] up, float[] normal,
                                 Visual visual, float time, boolean overlay) {
        Matrix4f matrix = pose.pose();
        float scale = visual.scale * (overlay ? 0.78f : 1.0f);
        float radius = APERTURE_RADIUS * scale;
        int centerRgb = overlay ? (visual.flashAlpha > 0.01f ? FLASH_RGB : CREST_RGB) : visual.centerRgb;
        int midRgb = overlay ? CREST_RGB : visual.midRgb;
        int rimRgb = overlay ? BODY_RGB : visual.rimRgb;
        float alphaBase = overlay ? visual.overlayAlpha() : visual.alpha;

        for (int band = 0; band < BANDS; band++) {
            float rn0 = (float) band / BANDS;
            float rn1 = (float) (band + 1) / BANDS;
            for (int sector = 0; sector < SECTORS; sector++) {
                float a0 = TWO_PI * sector / SECTORS;
                float a1 = TWO_PI * (sector + 1) / SECTORS;
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn0, a0, centerRgb, midRgb, rimRgb, alphaBase, overlay);
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn1, a0, centerRgb, midRgb, rimRgb, alphaBase, overlay);
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn0, a1, centerRgb, midRgb, rimRgb, alphaBase, overlay);
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn1, a1, centerRgb, midRgb, rimRgb, alphaBase, overlay);
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn0, a1, centerRgb, midRgb, rimRgb, alphaBase, overlay);
                emitVertex(buffer, matrix, right, up, normal, visual, time,
                        radius, rn1, a0, centerRgb, midRgb, rimRgb, alphaBase, overlay);
            }
        }
    }

    private static void emitVertex(VertexConsumer buffer, Matrix4f matrix,
                                   float[] right, float[] up, float[] normal, Visual visual,
                                   float time, float radius, float rn, float angle,
                                   int centerRgb, int midRgb, int rimRgb, float alphaBase,
                                   boolean overlay) {
        float r = radius * rn;
        float x = (float) Math.cos(angle) * r;
        float y = (float) Math.sin(angle) * r;
        float ripple = visual.ripple * (1.0f - rn * rn)
                * sin(time * 0.22f - rn * 6.0f + angle * 0.5f);
        float z = visual.bulge * (1.0f - rn * rn) + ripple;

        float px = right[0] * x + up[0] * y + normal[0] * z;
        float py = right[1] * x + up[1] * y + normal[1] * z;
        float pz = right[2] * x + up[2] * y + normal[2] * z;

        // Shader-less circular alpha falloff: solid interior, smooth fade to zero at rn = 1.
        float rimFactor = clamp((1.0f - rn) / 0.28f, 0.0f, 1.0f);
        float falloff = rimFactor * rimFactor * (3.0f - 2.0f * rimFactor);
        int alpha = clamp((int) (alphaBase * falloff * 255.0f), 0, 255);

        int rgb = rn < 0.5f
                ? blendRgb(centerRgb, midRgb, rn * 2.0f)
                : blendRgb(midRgb, rimRgb, (rn - 0.5f) * 2.0f);
        // Uniform swirl brightness modulation keeps G > B > R on every vertex.
        float shimmer = 0.90f + 0.10f * sin(angle * 3.0f + rn * 6.0f - time * 0.22f);
        int red = clamp((int) ((rgb >> 16 & 0xFF) * shimmer), 0, 255);
        int green = clamp((int) ((rgb >> 8 & 0xFF) * shimmer), 0, 255);
        int blue = clamp((int) ((rgb & 0xFF) * shimmer), 0, 255);
        int packedColor = (alpha << 24) | (red << 16) | (green << 8) | blue;

        // Polar UV spin + radial twist: continuous time-scrolled swirl, always within [0.02, 0.98].
        float uvAngle = angle + time * visual.uvSpin + (1.0f - rn) * visual.swirl
                + 0.03f * sin(time * 0.07f);
        float uvRadius = 0.44f * rn * (0.94f + 0.06f * sin(time * 0.11f + rn * 5.0f));
        float u = 0.5f + uvRadius * (float) Math.cos(uvAngle) + 0.02f * sin(time * 0.05f);
        float v = 0.5f + uvRadius * (float) Math.sin(uvAngle) + 0.02f * cos(time * 0.06f);

        buffer.addVertex(matrix, px, py, pz);
        buffer.setColor(packedColor);
        buffer.setUv(u, v);
        buffer.setUv1(0, 0);
        buffer.setLight(LightTexture.FULL_BRIGHT);
        buffer.setNormal(0.0f, 1.0f, 0.0f);
        // NO_CULL draws both sides; overlay flag only selects the palette/tint above.
    }

    private static int blendRgb(int a, int b, float t) {
        t = clamp(t, 0.0f, 1.0f);
        int ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
        int br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t + 0.5f);
        int g = (int) (ag + (bg - ag) * t + 0.5f);
        int bl = (int) (ab + (bb - ab) * t + 0.5f);
        return (r << 16) | (g << 8) | bl;
    }

    private static float clamp(float value, float min, float max) {
        return Math.min(max, Math.max(min, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.min(max, Math.max(min, value));
    }

    private static float sin(float radians) {
        return (float) Math.sin(radians);
    }

    private static float cos(float radians) {
        return (float) Math.cos(radians);
    }

    private record Visual(float scale, float alpha, float bulge, float uvSpin, float swirl,
                          int centerRgb, int midRgb, int rimRgb,
                          float crestAlpha, float flashAlpha, float ripple) {
        float overlayAlpha() {
            return crestAlpha + flashAlpha;
        }
    }
}
