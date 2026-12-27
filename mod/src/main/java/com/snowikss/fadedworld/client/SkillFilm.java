package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.client.scheme.SkillSchemes;
import com.snowikss.fadedworld.game.Rays;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Plays the short scene of a skill in a window on its card. It starts anew with every other skill. */
final class SkillFilm {
    private String shown = "";
    private float since;

    /** The scene of a node of the Rays; a small bonus has the scene of what it gives. Null when there is none. */
    static String of(Rays.Node n) {
        if (SkillSchemes.has("ray:" + n.id())) return "ray:" + n.id();
        for (String stat : n.stats().keySet()) if (SkillSchemes.has("stat:" + stat)) return "stat:" + stat;
        return null;
    }

    /** t = the running time of the screen in ticks. */
    void draw(GuiGraphics g, String id, float t, int x, int y, int w, int h, int color) {
        if (!id.equals(shown)) {
            shown = id;
            since = t;
        }
        float time = t - since, k = w / 120F;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000 | color);
        g.fill(x, y, x + w, y + h, 0xFF0B0912);
        g.flush();
        g.enableScissor(x, y, x + w, y + h);
        // The stage is higher than the window: the sky is cut off, a little of the ground stays.
        float lift = Math.max(0, 60 - h / k);
        Matrix4f pose = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float up = y - lift * 0.55F * k;
        SkillSchemes.draw((x0, y0, c0, x1, y1, c1, x2, y2, c2) -> {
            b.vertex(pose, x + x0 * k, up + y0 * k, 0).color(c0).endVertex();
            b.vertex(pose, x + x1 * k, up + y1 * k, 0).color(c1).endVertex();
            b.vertex(pose, x + x2 * k, up + y2 * k, 0).color(c2).endVertex();
        }, id, time, color);
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        g.disableScissor();
    }
}
