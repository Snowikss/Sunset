package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** The small light on a screen: the very model that flies in the world. */
public final class WispPortrait {
    private record Quad(float[] v, int rgb, float[] a) {}

    private record Pen(List<Quad> body, List<Quad> light, boolean pale, int hue) implements CoreShape.Sink {
        private int tint(int rgb) {
            if (hue < 0) return rgb;        // clothes
            if (hue >= WispHue.SHADOW) return pale ? CoreShape.mix(WispHue.at(hue, rgb), 0xFFFFFF, 0.22F) : WispHue.at(hue, rgb);
            return pale ? DarkMobRenderers.Wisp.pale(rgb) : WispHue.at(hue, rgb);
        }

        @Override
        public void solid(float[] v, float nx, float ny, float nz, int rgb, float glow) {
            body.add(new Quad(v, tint(rgb), new float[]{1, 1, 1, 1}));
        }

        @Override
        public void light(float[] v, int rgb, float a0, float a1, float a2, float a3) {
            light.add(new Quad(v, tint(rgb), new float[]{a0, a1, a2, a3}));
        }
    }

    /** @param r radius of its body in pixels; x, y is the middle of the head, the body hangs four times that far below */
    public static void draw(GuiGraphics g, float x, float y, float r, int hue, int level, int learned, int wear, float time) {
        List<Quad> body = new ArrayList<>(), light = new ArrayList<>();
        boolean pale = level >= 6;
        float[] face = look(time), still = new float[3];
        WispShape.draw(new Pen(body, light, pale, hue), level, learned, pale, wear, time, face, still, new float[]{0, 0, 1});
        WispWear.draw(new Pen(body, light, false, -1), wear, level, time, face, still);

        g.flush();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, 100);
        float s = r / WispShape.size(level);
        ps.scale(s, -s, s);
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        // the light first, so that the body covers it and the face stays clean
        send(buffers.getBuffer(GlowTypes.THROUGH), ps.last().pose(), light);
        buffers.endBatch(GlowTypes.THROUGH);
        send(buffers.getBuffer(GlowTypes.ON_SCREEN), ps.last().pose(), body);
        buffers.endBatch(GlowTypes.ON_SCREEN);
        ps.popPose();
        // whatever the screen draws next goes over it
        RenderSystem.clear(256, Minecraft.ON_OSX);     // the depth buffer
    }

    /** It looks at you and glances aside now and then. */
    private static float[] look(float time) {
        double a = 0.30 * Math.sin(time * 0.021) + 0.22 * Math.sin(time * 0.053);
        return new float[]{(float) Math.sin(a), 0.05F, (float) Math.cos(a)};
    }

    private static void send(VertexConsumer to, Matrix4f pose, List<Quad> quads) {
        for (Quad q : quads) for (int i = 0; i < 4; i++) {
            to.vertex(pose, q.v[i * 3], q.v[i * 3 + 1], q.v[i * 3 + 2])
                    .color(q.rgb >> 16 & 255, q.rgb >> 8 & 255, q.rgb & 255, (int) (Math.max(0, Math.min(1, q.a[i])) * 255)).endVertex();
        }
    }

    private WispPortrait() {}
}
