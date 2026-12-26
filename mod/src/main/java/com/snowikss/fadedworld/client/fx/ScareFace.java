package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.KnockerEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * The face a hand's breadth away. It is there at once, without any approach, then the jaw falls open and it comes over the player.
 * The picture is a sheet of frames (tools/models/knocker_scare.py) on a net of points, so that it can be bent, torn and shaken.
 */
final class ScareFace {
    private static final ResourceLocation SHEET = FadedWorld.id("textures/gui/knocker_scare.png");
    private static final int FRAMES = 6, NET = 24;
    /** Ticks on the screen. */
    static final float LASTS = 17;
    /** Where the mouth is in a frame, from its top. */
    private static final float MOUTH = 0.66F;

    /** t: ticks since the face is there; k: strength of the distortion, 0 for those who turned effects off. */
    static void draw(GuiGraphics g, float t, int way, float k, int w, int h) {
        g.fill(0, 0, w, h, 0xF8000000);
        g.flush();
        float dive = Mth.clamp((t - 10) / (LASTS - 10), 0, 1);
        // The first blow fills the screen; then it hangs there shaking; then the mouth goes over the head.
        float size = way == KnockerEntity.HOLE ? Mth.lerp(Mth.clamp(t / 1.6F, 0, 1), 0.35F, 1.1F) : 1.06F + 0.12F * Mth.clamp(t / 2, 0, 1);
        size += 0.018F * Math.max(0, t - 2) + 6.5F * dive * dive * dive;
        int beat = (int) (t * 1.5F);           // it moves in jerks, like a film with frames missing
        float shake = k * (t < 1 ? 0.3F : 1) * (1 - dive * 0.5F);
        float roll = shake * 0.17F * wild(beat, 1), dx = shake * 0.06F * wild(beat, 2), dy = shake * 0.05F * wild(beat, 3);
        if (way == KnockerEntity.CEILING) {
            roll += Mth.PI;
            dy -= 0.55F * (1 - Mth.clamp(t / 1.5F, 0, 1));
        }
        int frame = t < 0.7F ? 1 : Math.min(FRAMES - 1, 2 + (int) (t * 0.8F));
        if (k > 0.05F && beat % 4 == 3 && dive == 0) frame = Math.max(0, frame - 3);        // the jaw snaps

        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, SHEET);
        float split = k * (0.012F + 0.05F * dive + (beat % 3 == 1 ? 0.02F : 0));
        // The ghosts to the left and right are the red and the blue part of the light.
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        if (split > 0) {
            net(g, frame, size * 1.02F, roll, dx - split, dy, t, k, 0.75F, 0.05F, 0.03F, 0.55F, w, h);
            net(g, Math.max(0, frame - 1), size * 1.02F, roll, dx + split, dy, t, k, 0.03F, 0.20F, 0.55F, 0.55F, w, h);
        }
        RenderSystem.defaultBlendFunc();
        net(g, frame, size, roll, dx, dy, t, k, 1, 1, 1, 0.94F, w, h);
        if (t < 2) {         // as if a lamp had been thrust into one's face
            RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
            net(g, frame, size, roll, dx, dy, t, k, 1, 0.97F, 0.9F, 0.7F * k * (1 - t / 2), w, h);
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.enableDepthTest();
        float end = Mth.clamp((t - LASTS + 2.5F) / 2.5F, 0, 1);
        if (end > 0) g.fill(0, 0, w, h, (int) (255 * end) << 24);
    }

    /** From -1 to 1, another one for every beat. */
    private static float wild(int beat, int salt) {
        double x = Math.sin(beat * 91.17 + salt * 47.3) * 43758.5453;
        return (float) ((x - Math.floor(x)) * 2 - 1);
    }

    private static void net(GuiGraphics g, int frame, float size, float roll, float dx, float dy, float t, float k, float r, float gr, float b, float a, int w, int h) {
        Matrix4f m = g.pose().last().pose();
        BufferBuilder v = Tesselator.getInstance().getBuilder();
        v.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < NET; i++) for (int j = 0; j < NET; j++) for (int c = 0; c < 4; c++) {
            float u = (i + (c == 2 || c == 3 ? 1 : 0)) / (float) NET, q = (j + (c == 1 || c == 2 ? 1 : 0)) / (float) NET;
            float x = u - 0.5F, y = q - MOUTH;
            // as through the bottom of a glass: what is in the middle comes nearer
            float far = x * x + y * y, bulge = 1 + k * 0.30F * Math.max(0, 0.3F - far);
            x *= bulge * 1.14F;
            y *= bulge;
            // torn across for a moment, a few bands at a time, each moved as a whole
            int beat = (int) (t * 1.5F), band = j / 2;
            if (beat % 3 == 1 && wild(beat * 31 + band, 9) > 0.3F) x += k * 0.07F * wild(beat + band * 7, 5);
            y += (MOUTH - 0.5F) * Mth.clamp((2.2F - size) / 0.9F, 0, 1);         // while it is whole, the whole of it is seen
            float s = size * h, cos = Mth.cos(roll), sin = Mth.sin(roll);
            float px = w / 2F + dx * h + (x * cos - y * sin) * s, py = h / 2F + dy * h + (x * sin + y * cos) * s;
            v.vertex(m, px, py, 0).uv((frame + Mth.clamp(u, 0.002F, 0.998F)) / FRAMES, q).color(r, gr, b, a).endVertex();
        }
        BufferUploader.drawWithShader(v.end());
    }

    private ScareFace() {}
}
