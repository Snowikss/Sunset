package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.GlowTypes;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Shows the ore the small light has found, to its Keeper only: the block glows through the stone, sparks run to it from
 * the light, and while it is out of sight an arrow by the crosshair says where to turn.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class OreGuide {
    private static BlockPos pos;
    private static int left, age;

    public static void show(BlockPos at, int ticks) {
        if (ticks <= 0) {
            left = Math.min(left, 8);
            return;
        }
        pos = at;
        left = ticks;
        age = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || pos == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || left <= 0) {
            pos = null;
            left = 0;
            return;
        }
        if (mc.isPaused()) return;
        age++;
        left--;
        if (mc.level.getBlockState(pos).isAir()) left = Math.min(left, 8);
    }

    /** Fades in and out. */
    private static float strength(float pt) {
        return Mth.clamp(Math.min((age + pt) / 8F, (left - pt) / 8F), 0, 1);
    }

    /** Called by WorldRenderer. */
    static void render(RenderLevelStageEvent e) {
        if (pos == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = e.getPartialTick(), t = age + pt, k = strength(pt);
        if (k <= 0) return;
        Camera cam = e.getCamera();
        Vec3 cp = cam.getPosition();
        var buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(GlowTypes.THROUGH);
        PoseStack ps = e.getPoseStack();
        Matrix4f m = ps.last().pose();
        Vec3 o = Vec3.atLowerCornerOf(pos).subtract(cp);
        float pulse = 0.75F + 0.25F * Mth.sin(t * 0.2F);
        // Nothing of it may reach behind the camera: some shader packs draw such points mirrored, on the opposite side of the screen.
        Vector3f ahead = cam.getLookVector();
        boolean seen = before(ahead, Vec3.atCenterOf(pos).subtract(cp), 1.2);

        // The block: a soft body and bright edges.
        float a = -0.01F, b = 1.01F;
        float[][] c = new float[8][];
        for (int i = 0; i < 8; i++) c[i] = new float[]{(float) o.x + ((i & 1) == 0 ? a : b), (float) o.y + ((i & 2) == 0 ? a : b), (float) o.z + ((i & 4) == 0 ? a : b)};
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        if (seen) for (int[] f : faces) for (int i : f) vc.vertex(m, c[i][0], c[i][1], c[i][2]).color(1F, 0.66F, 0.22F, 0.13F * k * pulse).endVertex();
        if (seen) for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) {
            if ((i & bit) == 0) beam(vc, m, c[i], c[i | bit], 0.022F, 0.9F * k * pulse);
        }

        // Sparks from the light (it hangs before its Keeper, on the way to the ore) to the block.
        Vec3 eye = mc.player.getEyePosition(pt), to = Vec3.atCenterOf(pos), way = to.subtract(eye);
        double dist = way.length();
        if (dist > 1.5) {
            Vec3 from = eye.add(way.scale(hover(dist) / dist)).add(0, -0.55, 0);
            Vector3f lv = cam.getLeftVector(), uv = cam.getUpVector();
            int n = Mth.clamp((int) (dist * 2.5), 4, 28);
            for (int i = 0; i < n; i++) {
                float f = (i + (t * 0.12F) % 1F) / n;
                double wob = Math.sin(f * 9 + t * 0.1) * 0.06 * Math.sin(Math.PI * f);
                Vec3 q = from.lerp(to, f).add(wob, wob, 0).subtract(cp);
                if (!before(ahead, q, 0.4)) continue;
                quad(vc, m, q, lv, uv, 0.030F + 0.012F * (i % 3), 0.9F * k);
                quad(vc, m, q, lv, uv, 0.085F, 0.22F * k);
            }
        }
        buf.endBatch(GlowTypes.THROUGH);
    }

    private static boolean before(Vector3f look, Vec3 d, double least) {
        return d.x * look.x() + d.y * look.y() + d.z * look.z() > least;
    }

    /** How far from its Keeper's eyes the light hangs while pointing. Shared with the server side in Companions. */
    private static double hover(double dist) {
        return com.snowikss.fadedworld.game.Companions.pointDistance(dist);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 q, Vector3f l, Vector3f u, float s, float a) {
        for (int i = 0; i < 4; i++) {
            float x = (i == 0 || i == 3 ? -s : s), y = i < 2 ? -s : s;
            vc.vertex(m, (float) q.x + l.x() * x + u.x() * y, (float) q.y + l.y() * x + u.y() * y, (float) q.z + l.z() * x + u.z() * y)
                    .color(1F, 0.78F, 0.36F, a).endVertex();
        }
    }

    /** A thin bar along one axis: two crossed strips. */
    private static void beam(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float w, float alpha) {
        int axis = Math.abs(a[0] - b[0]) > 0.5F ? 0 : Math.abs(a[1] - b[1]) > 0.5F ? 1 : 2;
        for (int side = 1; side <= 2; side++) {
            float[] d = new float[3];
            d[(axis + side) % 3] = w;
            vc.vertex(m, a[0] - d[0], a[1] - d[1], a[2] - d[2]).color(1F, 0.74F, 0.3F, alpha).endVertex();
            vc.vertex(m, a[0] + d[0], a[1] + d[1], a[2] + d[2]).color(1F, 0.74F, 0.3F, alpha).endVertex();
            vc.vertex(m, b[0] + d[0], b[1] + d[1], b[2] + d[2]).color(1F, 0.74F, 0.3F, alpha).endVertex();
            vc.vertex(m, b[0] - d[0], b[1] - d[1], b[2] - d[2]).color(1F, 0.74F, 0.3F, alpha).endVertex();
        }
    }

    /** The arrow by the crosshair, only while the ore is off the middle of the view. */
    public static void overlay(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (pos == null || mc.player == null || mc.options.hideGui) return;
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 d = Vec3.atCenterOf(pos).subtract(cam.getPosition());
        double dist = d.length();
        if (dist < 1.2) return;
        d = d.scale(1 / dist);
        Vector3f look = cam.getLookVector(), up = cam.getUpVector(), lv = cam.getLeftVector();
        double fwd = d.x * look.x() + d.y * look.y() + d.z * look.z();
        if (fwd > 0.88) return;
        double right = -(d.x * lv.x() + d.y * lv.y() + d.z * lv.z()), top = d.x * up.x() + d.y * up.y() + d.z * up.z();
        double ang = Math.atan2(-top, right);
        int alpha = (int) (230 * strength(pt));
        if (alpha < 8) return;
        float r = 38 + 2 * Mth.sin((age + pt) * 0.3F);
        g.pose().pushPose();
        g.pose().translate(w / 2F + Math.cos(ang) * r, h / 2F + Math.sin(ang) * r, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) ang));
        for (int i = 0; i < 9; i++) g.fill(i - 5, -(9 - i), i - 4, 9 - i, alpha / 2 << 24 | 0x2A1206);
        for (int i = 0; i < 7; i++) g.fill(i - 4, -(7 - i), i - 3, 7 - i, alpha << 24 | 0xFFB84C);
        g.pose().popPose();
        String s = Math.round(dist) + " бл.";
        int tx = w / 2 + (int) (Math.cos(ang) * (r + 24)), ty = h / 2 + (int) (Math.sin(ang) * (r + 16));
        g.drawString(mc.font, s, tx - mc.font.width(s) / 2, ty - 4, alpha << 24 | 0xFFE0A0);
    }

    private OreGuide() {}
}
