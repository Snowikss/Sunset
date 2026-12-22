package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.client.model.GlowTypes;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.LightItems;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Draws the Wall of Darkness, the label above the Core and the thread of light between partners. */
@OnlyIn(Dist.CLIENT)
public final class WorldRenderer {

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        drawWorld(e, mc);
        GlowTypes.drawLights(mc.renderBuffers().bufferSource());
        Choices.render(e);
    }

    private static void drawWorld(RenderLevelStageEvent e, Minecraft mc) {
        if (mc.level == null || mc.player == null || !ClientState.hasCore) return;
        if (mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        Camera cam = e.getCamera();
        Vec3 cp = cam.getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        float time = (mc.level.getGameTime() % 100000) + e.getPartialTick();

        com.snowikss.fadedworld.client.fx.SkyFx.skyBehindWorld(ps, mc, time, e.getPartialTick());
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        drawWall(ps.last().pose(), buf.getBuffer(GlowTypes.GLOOM), cp, time, false);
        buf.endBatch(GlowTypes.GLOOM);
        // An almost invisible sheet that only marks the depth, so clouds and rain beyond the Wall are not drawn over it.
        drawWall(ps.last().pose(), buf.getBuffer(RenderType.debugQuads()), cp, time, true);
        buf.endBatch(RenderType.debugQuads());
        drawThreads(ps, buf, mc, e.getPartialTick());
        ps.popPose();

        drawLabel(ps, buf, mc, cp);
        drawCaption(ps, buf, mc, cp, e.getPartialTick());
        buf.endBatch();
    }

    private static void drawWall(Matrix4f m, VertexConsumer vc, Vec3 cp, float time, boolean depth) {
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        double r = ClientState.shownRadius;
        double dCam = Math.sqrt((cp.x - cx) * (cp.x - cx) + (cp.z - cz) * (cp.z - cz));
        if (Math.abs(dCam - r) > 96) return;
        int segs = Mth.clamp((int) (r * 2.2), 48, 720);
        float y0 = (float) cp.y - 48, y1 = (float) cp.y + 9;
        float[] layerAlpha = {0.18F, 0.35F, 0.55F, 0.75F, 0.9F};
        float dark = com.snowikss.fadedworld.client.fx.Shaders.dark(), rC = 0.03F * dark, gC = 0.02F * dark;
        for (int layer = depth ? layerAlpha.length - 1 : 0; layer < layerAlpha.length; layer++) {
            double rr = r + layer * 1.4;
            for (int i = 0; i < segs; i++) {
                double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
                double x0 = cx + Math.cos(a0) * rr, z0 = cz + Math.sin(a0) * rr;
                double x1 = cx + Math.cos(a1) * rr, z1 = cz + Math.sin(a1) * rr;
                double mx = (x0 + x1) / 2 - cp.x, mz = (z0 + z1) / 2 - cp.z;
                if (mx * mx + mz * mz > 110 * 110) continue;
                // Every value depends on the angle of the corner itself, so neighbouring pieces join without stripes.
                float al0 = layerAlpha[layer] * strength(i, segs, layer, time) * near(x0 - cp.x, z0 - cp.z), al1 = layerAlpha[layer] * strength(i + 1, segs, layer, time) * near(x1 - cp.x, z1 - cp.z);
                if (depth) al0 = al1 = al0 + al1 > 1 ? 0.012F : 0;
                if (depth && al0 == 0) continue;
                float b0 = blue(i, segs, time) * dark, b1 = blue(i + 1, segs, time) * dark;
                vc.vertex(m, (float) x0, y0, (float) z0).color(rC, gC, b0, al0).endVertex();
                vc.vertex(m, (float) x1, y0, (float) z1).color(rC, gC, b1, al1).endVertex();
                vc.vertex(m, (float) x1, y1, (float) z1).color(rC, gC, b1, al1 * 0.85F).endVertex();
                vc.vertex(m, (float) x0, y1, (float) z0).color(rC, gC, b0, al0 * 0.85F).endVertex();
                if (depth) continue;
                // Above eye level it thins out into tongues of dark flame: the sky over the light stays open.
                float t0 = y1 + tongue(i, segs, layer, time), t1 = y1 + tongue(i + 1, segs, layer, time);
                vc.vertex(m, (float) x0, y1, (float) z0).color(rC, gC, b0, al0 * 0.85F).endVertex();
                vc.vertex(m, (float) x1, y1, (float) z1).color(rC, gC, b1, al1 * 0.85F).endVertex();
                vc.vertex(m, (float) x1, t1, (float) z1).color(rC, gC, b1, 0F).endVertex();
                vc.vertex(m, (float) x0, t0, (float) z0).color(rC, gC, b0, 0F).endVertex();
            }
        }
    }

    /** Far pieces melt away instead of ending with a sharp edge. */
    private static float near(double dx, double dz) {
        return Mth.clamp((float) (106 - Math.sqrt(dx * dx + dz * dz)) / 46, 0, 1);
    }

    private static float strength(int i, int segs, int layer, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return (0.88F + 0.12F * Mth.sin(time * 0.03F + a * 11 + layer)) * (ClientState.igniting ? 0.8F : 1);
    }

    private static float blue(int i, int segs, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return 0.055F + 0.018F * Mth.sin(time * 0.02F + a * 5);
    }

    private static float tongue(int i, int segs, int layer, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return 20 + layer * 2 + 7 * Mth.sin(a * 9 + time * 0.021F + layer) + 5 * Mth.sin(a * 23 - time * 0.034F + layer * 2);
    }

    /** A thin glowing thread between partners standing within 16 blocks. */
    private static void drawThreads(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, float pt) {
        Player me = mc.player;
        VertexConsumer vc = buf.getBuffer(RenderType.lines());
        Matrix4f m = ps.last().pose();
        boolean any = false;
        for (Player o : mc.level.players()) {
            if (o == me || o.isSpectator() || o.distanceToSqr(me) > 16 * 16 || Gestures.frozen >= 0) continue;
            Vec3 a = me.getPosition(pt).add(0, 1.1, 0), b = o.getPosition(pt).add(0, 1.1, 0);
            Vec3 n = b.subtract(a).normalize();
            int steps = 12;
            for (int i = 0; i < steps; i++) {
                double t0 = i / (double) steps, t1 = (i + 1) / (double) steps;
                double sag0 = Math.sin(t0 * Math.PI) * 0.35, sag1 = Math.sin(t1 * Math.PI) * 0.35;
                Vec3 p0 = a.lerp(b, t0).subtract(0, sag0, 0), p1 = a.lerp(b, t1).subtract(0, sag1, 0);
                vc.vertex(m, (float) p0.x, (float) p0.y, (float) p0.z).color(1F, 0.85F, 0.45F, 0.55F).normal(ps.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
                vc.vertex(m, (float) p1.x, (float) p1.y, (float) p1.z).color(1F, 0.85F, 0.45F, 0.55F).normal(ps.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
            }
            any = true;
        }
        if (any) buf.endBatch(RenderType.lines());
    }

    private static void drawLabel(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp) {
        if (ClientState.label.isEmpty()) return;
        var core = mc.level.getBlockState(ClientState.core);
        // from the second stage on the Core floats above, and the label hangs over the bowl
        int glow = core.hasProperty(CoreBlock.GLOW) ? core.getValue(CoreBlock.GLOW) : 0;
        Vec3 pos = Vec3.atBottomCenterOf(ClientState.core).add(0, glow >= 2 ? 1.0 : 2.0, 0);
        if (pos.distanceToSqr(cp) > 32 * 32) return;
        Font font = mc.font;
        ps.pushPose();
        ps.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f m = ps.last().pose();
        int y = -ClientState.label.size() * 10;
        for (String line : ClientState.label) {
            float x = -font.width(line) / 2F;
            font.drawInBatch(line, x, y, 0xFFFFFFFF, false, m, buf, Font.DisplayMode.SEE_THROUGH, 0x40000000, LightTexture.FULL_BRIGHT);
            y += 10;
        }
        ps.popPose();
    }

    /** True while the companion's words are drawn above it, so the overlay does not repeat them. */
    static boolean captionShown;

    private static void drawCaption(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp, float pt) {
        captionShown = false;
        ClientState.Sub sub = null;
        for (ClientState.Sub s : ClientState.SUBS) if (s.voice.equals("wisp")) sub = s;
        if (sub == null) return;
        com.snowikss.fadedworld.entity.EmberWisp wisp = null;
        double best = 16 * 16;
        for (var w : mc.level.getEntitiesOfClass(com.snowikss.fadedworld.entity.EmberWisp.class, mc.player.getBoundingBox().inflate(16))) {
            double d = w.distanceToSqr(mc.player);
            if (d < best) {
                best = d;
                wisp = w;
            }
        }
        if (wisp == null) return;
        captionShown = true;
        float age = sub.age + pt;
        int shown = Math.min(sub.text.length(), (int) (sub.text.length() * age / Math.max(10, sub.ticks * 0.6F)) + 1);
        float alpha = sub.age > sub.ticks ? Math.max(0, 1 - (age - sub.ticks) / 20F) : Math.min(1, age / 6F);
        if (alpha <= 0.05F) return;
        Vec3 pos = wisp.getPosition(pt).add(0, 0.55, 0);
        Font font = mc.font;
        var lines = font.split(net.minecraft.network.chat.Component.literal(sub.text.substring(0, shown)), 130);
        ps.pushPose();
        ps.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.012F, -0.012F, 0.012F);
        int y = -lines.size() * 10;
        for (var line : lines) {
            font.drawInBatch(line, -font.width(line) / 2F, y, (int) (alpha * 255) << 24 | 0xFFD79A, false, ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH,
                    (int) (alpha * 90) << 24, LightTexture.FULL_BRIGHT);
            y += 10;
        }
        ps.popPose();
    }

    public static boolean holdingDarkLantern() {
        Player p = Minecraft.getInstance().player;
        return p != null && LightItems.holdingDarkLantern(p);
    }

    /** Distance from the player to the wall (positive = inside the light). */
    public static double edgeDistance() {
        Player p = Minecraft.getInstance().player;
        if (p == null || !ClientState.hasCore) return 999;
        double dx = p.getX() - ClientState.core.getX() - 0.5, dz = p.getZ() - ClientState.core.getZ() - 0.5;
        return ClientState.shownRadius - Math.sqrt(dx * dx + dz * dz);
    }

    private WorldRenderer() {}
}
