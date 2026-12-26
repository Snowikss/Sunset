package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Sends the geometry of {@link CoreShape} to the game's buffers. */
public final class GlowTypes extends RenderType {
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(FadedWorld.id("textures/entity/white.png"));
    /** Additive light that hides nothing behind it. */
    public static final RenderType GLOW = create("fadedworld_glow", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** Layers of darkness one behind another. They write no depth: a near layer would cut holes in the ones behind it. */
    public static final RenderType GLOOM = create("fadedworld_gloom", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** Light that no fog dims: the bright side of the Wall fades by itself. */
    public static final RenderType SHINE = create("fadedworld_shine", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** The same light, but seen through walls and through fog. */
    public static final RenderType THROUGH = create("fadedworld_glow_through", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** Bodies drawn on a screen: plain colours, the near parts hide the far ones. */
    static final RenderType ON_SCREEN = create("fadedworld_on_screen", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    private static final java.util.Map<net.minecraft.resources.ResourceLocation, RenderType> WORN = new java.util.HashMap<>();

    /** The glowing pixels of worn armour. Armour is drawn a hair nearer than it is, so its glow has to be too. */
    static RenderType worn(net.minecraft.resources.ResourceLocation texture) {
        return WORN.computeIfAbsent(texture, t -> create("fadedworld_worn_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new TextureStateShard(t, false, false))
                        .setTransparencyState(ADDITIVE_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .createCompositeState(false)));
    }

    private static final net.minecraft.resources.ResourceLocation ASHES = FadedWorld.id("textures/entity/ashes.png");
    /** A body that turns to light: first the holes are cut by the alpha of the vertices, then the skin is laid over what is left. */
    static final RenderType HOLES = create("fadedworld_holes", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_ALPHA_SHADER)
                    .setTextureState(new TextureStateShard(ASHES, false, false))
                    .createCompositeState(false));
    private static final java.util.Map<net.minecraft.resources.ResourceLocation, RenderType> SKINS = new java.util.HashMap<>();

    static RenderType skin(net.minecraft.resources.ResourceLocation texture) {
        return SKINS.computeIfAbsent(texture, t -> create("fadedworld_skin", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_DECAL_SHADER)
                        .setTextureState(new TextureStateShard(t, false, false))
                        .setDepthTestState(EQUAL_DEPTH_TEST)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(false)));
    }

    private record Light(float[] v, int rgb, float a0, float a1, float a2, float a3) {}

    private static final List<Light> WAITING = new ArrayList<>();

    private GlowTypes() {
        super("fadedworld_unused", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    /** Draws opaque quads at once and keeps the light for {@link #flush}, because two buffers cannot be open together. */
    public static final class Painter implements CoreShape.Sink {
        private final PoseStack.Pose pose;
        private final VertexConsumer solid;
        private final int light;
        private final IntUnaryOperator tint;
        private final List<Light> lights = new ArrayList<>();

        public Painter(PoseStack ps, MultiBufferSource buffers, int light, IntUnaryOperator tint) {
            this.pose = ps.last();       // stays on the stack until flush
            this.solid = buffers.getBuffer(SOLID);
            this.light = light;
            this.tint = tint;
        }

        @Override
        public void solid(float[] v, float nx, float ny, float nz, int color, float glow) {
            int rgb = tint.applyAsInt(color);
            int l = LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * glow)), LightTexture.sky(light));
            // glowing faces take the normal that the game lights in full
            if (glow > 0.5F) {
                nx = nz = 0;
                ny = 1;
            }
            for (int i = 0; i < 12; i += 3) {
                solid.vertex(pose.pose(), v[i], v[i + 1], v[i + 2]).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255)
                        .uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l).normal(pose.normal(), nx, ny, nz).endVertex();
            }
        }

        @Override
        public void light(float[] v, int rgb, float a0, float a1, float a2, float a3) {
            lights.add(new Light(v, tint.applyAsInt(rgb), a0, a1, a2, a3));
        }

        /** Draws the light at once: for bodies on a screen, where {@link #drawLights} never comes. */
        public void now(MultiBufferSource buffers) {
            VertexConsumer vc = buffers.getBuffer(GLOW);
            for (Light q : lights) {
                float[] a = {q.a0, q.a1, q.a2, q.a3};
                for (int i = 0; i < 4; i++) {
                    vc.vertex(pose.pose(), q.v[i * 3], q.v[i * 3 + 1], q.v[i * 3 + 2])
                            .color(q.rgb >> 16 & 255, q.rgb >> 8 & 255, q.rgb & 255, (int) (Math.max(0, Math.min(1, a[i])) * 255)).endVertex();
                }
            }
        }

        /** Hands the light over to {@link #drawLights}. */
        public void flush() {
            for (Light q : lights) {
                float[] v = new float[12];
                Vector3f p = new Vector3f();
                for (int i = 0; i < 12; i += 3) {
                    pose.pose().transformPosition(q.v[i], q.v[i + 1], q.v[i + 2], p);
                    v[i] = p.x;
                    v[i + 1] = p.y;
                    v[i + 2] = p.z;
                }
                WAITING.add(new Light(v, q.rgb, q.a0, q.a1, q.a2, q.a3));
            }
        }
    }

    /** Light writes no depth, so it is drawn last in the frame: otherwise the Wall behind it would paint over it. */
    public static void drawLights(MultiBufferSource.BufferSource buffers) {
        if (WAITING.isEmpty()) return;
        VertexConsumer vc = buffers.getBuffer(GLOW);
        for (Light q : WAITING) {
            float[] a = {q.a0, q.a1, q.a2, q.a3};
            for (int i = 0; i < 4; i++) {
                vc.vertex(q.v[i * 3], q.v[i * 3 + 1], q.v[i * 3 + 2])
                        .color(q.rgb >> 16 & 255, q.rgb >> 8 & 255, q.rgb & 255, (int) (Math.max(0, Math.min(1, a[i])) * 255)).endVertex();
            }
        }
        WAITING.clear();
        buffers.endBatch(GLOW);
    }
}
