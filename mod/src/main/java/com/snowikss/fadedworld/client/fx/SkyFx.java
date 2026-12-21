package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.game.CoreBlock;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Everything drawn into the sky and around the Core: the dark dome, northern lights, falling stars, halo, rays and waves. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class SkyFx {
    private static float dome;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientState.hasCore || mc.level.dimension() != Level.OVERWORLD) return;
        float time = (mc.level.getGameTime() % 1000000) + e.getPartialTick();
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (ClientConfig.SKY.get()) sky(e.getPoseStack(), mc, time, e.getPartialTick());
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            light(e.getPoseStack(), e.getCamera(), mc, time, e.getPartialTick());
        }
    }

    // ------------------------------------------------------------------ sky

    private static void sky(PoseStack ps, Minecraft mc, float time, float pt) {
        double edge = WorldRenderer.edgeDistance();
        dome += ((float) Mth.clamp((3 - edge) / 14, 0, 1) - dome) * 0.02F;
        float night = Mth.clamp((mc.level.getStarBrightness(pt) - 0.05F) * 2.2F, 0, 1) * (1 - mc.level.getRainLevel(pt));
        Matrix4f m = ps.last().pose();
        begin();
        if (dome > 0.01F) darkDome(m, time);
        float aurora = night * (1 - dome) * Math.min(1, ClientState.stage * 0.3F);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        if (aurora > 0.02F) aurora(m, time, aurora);
        if (night * (1 - dome) > 0.3F) fallingStar(m, time, night * (1 - dome));
        if (dome > 0.4F) watchers(m, time, (dome - 0.4F) / 0.6F);
        end();
    }

    private static void darkDome(Matrix4f m, float time) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 24, rows = 6;
        for (int r = 0; r < rows; r++) {
            float p0 = -0.35F + r * (Mth.HALF_PI + 0.35F) / rows, p1 = -0.35F + (r + 1) * (Mth.HALF_PI + 0.35F) / rows;
            for (int i = 0; i < seg; i++) {
                float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
                domeVertex(b, m, a0, p0, time);
                domeVertex(b, m, a1, p0, time);
                domeVertex(b, m, a1, p1, time);
                domeVertex(b, m, a0, p1, time);
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void domeVertex(BufferBuilder b, Matrix4f m, float a, float p, float time) {
        float up = Mth.clamp(p / Mth.HALF_PI, 0, 1);
        float swirl = 0.5F + 0.5F * Mth.sin(a * 3 + time * 0.006F + up * 5) * Mth.sin(a * 5 - time * 0.004F);
        float red = 0.030F + 0.035F * swirl * (1 - up), green = 0.018F + 0.012F * swirl, blue = 0.055F + 0.070F * swirl * (1 - up * 0.6F);
        b.vertex(m, Mth.cos(a) * Mth.cos(p) * 60, Mth.sin(p) * 60, Mth.sin(a) * Mth.cos(p) * 60).color(red, green, blue, dome * 0.94F).endVertex();
    }

    /** Ribbons of northern lights; each ignition makes them brighter. */
    private static void aurora(Matrix4f m, float time, float power) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 56;
        for (int k = 0; k < 3; k++) {
            float base = -2.2F + k * 0.55F;
            float px = 0, py = 0, pz = 0, ph = 0, pa = 0, pw = 0;
            for (int i = 0; i <= seg; i++) {
                float f = i / (float) seg;
                float a = base + f * 2.6F + Mth.sin(time * 0.0016F + k) * 0.3F;
                float wave = Mth.sin(f * 9 + time * 0.007F + k * 2) * 0.10F + Mth.sin(f * 21 - time * 0.011F) * 0.035F;
                float dist = 50 + k * 4;
                float x = Mth.cos(a + wave) * dist, z = Mth.sin(a + wave) * dist;
                float y = 24 + k * 5 + Mth.sin(f * 5 + time * 0.004F + k) * 4;
                float h = 11 + 5 * Mth.sin(f * 13 + time * 0.013F + k * 3);
                float al = Mth.sin(f * Mth.PI) * (0.55F + 0.45F * Mth.sin(f * 34 + time * 0.03F + k)) * power * 0.34F;
                float warm = 0.5F + 0.5F * Mth.sin(f * 4 + k * 1.7F + time * 0.002F);
                if (i > 0) {
                    b.vertex(m, px, py, pz).color(0.25F + 0.55F * pw, 0.95F - 0.25F * pw, 0.70F - 0.35F * pw, pa).endVertex();
                    b.vertex(m, x, y, z).color(0.25F + 0.55F * warm, 0.95F - 0.25F * warm, 0.70F - 0.35F * warm, al).endVertex();
                    b.vertex(m, x, y + h, z).color(0.45F, 0.35F, 0.95F, 0F).endVertex();
                    b.vertex(m, px, py + ph, pz).color(0.45F, 0.35F, 0.95F, 0F).endVertex();
                }
                px = x;
                py = y;
                pz = z;
                ph = h;
                pa = al;
                pw = warm;
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static float hash(long n) {
        long h = n * 0x9E3779B97F4A7C15L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static void fallingStar(Matrix4f m, float time, float power) {
        long slot = (long) (time / 160);
        if (hash(slot) > 0.45F) return;
        float t = (time % 160) / 14F - hash(slot + 77) * 8;
        if (t < 0 || t > 1) return;
        float a = hash(slot + 11) * Mth.TWO_PI, p = 0.5F + hash(slot + 23) * 0.6F, da = (hash(slot + 31) - 0.5F) * 0.7F;
        Vector3f head = dir(a + da * t, p - 0.35F * t), tail = dir(a + da * (t - 0.28F), p - 0.35F * (t - 0.28F));
        Vector3f side = new Vector3f(head).cross(tail).normalize().mul(0.16F);
        float al = Mth.sin(t * Mth.PI) * power;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(m, head.x + side.x, head.y + side.y, head.z + side.z).color(1F, 0.96F, 0.85F, al).endVertex();
        b.vertex(m, head.x - side.x, head.y - side.y, head.z - side.z).color(1F, 0.96F, 0.85F, al).endVertex();
        b.vertex(m, tail.x, tail.y, tail.z).color(1F, 0.8F, 0.5F, 0F).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    private static Vector3f dir(float a, float p) {
        return new Vector3f(Mth.cos(a) * Mth.cos(p), Mth.sin(p), Mth.sin(a) * Mth.cos(p)).mul(55);
    }

    private static void watchers(Matrix4f m, float time, float power) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 5; i++) {
            float period = 420 + i * 90;
            long slot = (long) ((time + i * 137) / period);
            float t = ((time + i * 137) % period) / period;
            if (hash(slot * 7 + i) > 0.35F || t > 0.55F) {
                continue;
            }
            float open = Mth.clamp(Math.min(t * 12, (0.55F - t) * 14), 0, 1);
            if (Math.abs(t - 0.3F) < 0.012F) open = 0.05F;
            float a = hash(slot * 13 + i) * Mth.TWO_PI, p = 0.10F + hash(slot * 17 + i) * 0.35F;
            for (int s = -1; s <= 1; s += 2) {
                Vector3f c = dir(a + s * 0.035F, p);
                Vector3f right = new Vector3f(c).cross(0, 1, 0).normalize().mul(0.75F);
                float hgt = 0.34F * open;
                float al = 0.42F * power * open;
                for (int q = 0; q < 2; q++) {
                    float y = q == 0 ? hgt : -hgt;
                    b.vertex(m, c.x - right.x, c.y, c.z - right.z).color(0.55F, 0.42F, 0.85F, 0F).endVertex();
                    b.vertex(m, c.x + right.x, c.y, c.z + right.z).color(0.55F, 0.42F, 0.85F, 0F).endVertex();
                    b.vertex(m, c.x, c.y + y, c.z).color(0.80F, 0.72F, 1F, al).endVertex();
                }
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    // ------------------------------------------------------------------ light in the world

    private static void light(PoseStack ps, Camera cam, Minecraft mc, float time, float pt) {
        Vec3 cp = cam.getPosition();
        var s = mc.level.getBlockState(ClientState.core);
        int glow = s.getBlock() instanceof CoreBlock ? s.getValue(CoreBlock.GLOW) : 0;
        Vec3 c = Vec3.atBottomCenterOf(ClientState.core).add(0, CoreShape.center(glow, time), 0).subtract(cp);
        boolean near = c.lengthSqr() < 160 * 160;
        if (ScreenFx.WAVES.isEmpty() && !near) return;
        Matrix4f m = ps.last().pose();
        begin();
        RenderSystem.enableDepthTest();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        if (near && ClientConfig.GLOW.get()) {
            if (glow > 0) {
                Vector3f left = cam.getLeftVector(), up = cam.getUpVector();
                // The sphere has a corona of its own: this is the wide, soft light around it.
                float size = CoreShape.radius(glow), boost = ClientState.igniting ? 1.35F : 1;
                float power = (0.14F + glow * 0.05F) * boost;
                halo(m, c, left, up, size * 3.2F * boost, power * (0.9F + 0.1F * Mth.sin(time * 0.09F)));
                rays(m, c, left, up, size * 3.6F * boost, power * 0.8F, time);
                if (ClientState.igniting) beam(m, c, size, time);
            }
        }
        for (ScreenFx.Wave w : ScreenFx.WAVES) wave(m, w, cp, pt);
        end();
    }

    private static void halo(Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float size, float a) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int ring = 0; ring < 3; ring++) {
            float r = size * (0.35F + ring * 0.5F), al = a * (0.45F - ring * 0.13F);
            for (int i = 0; i < 28; i++) {
                float a0 = i * Mth.TWO_PI / 28, a1 = (i + 1) * Mth.TWO_PI / 28;
                b.vertex(m, (float) c.x, (float) c.y, (float) c.z).color(1F, 0.78F - ring * 0.1F, 0.42F - ring * 0.08F, al).endVertex();
                corner(b, m, c, l, u, Mth.cos(a0) * r, Mth.sin(a0) * r);
                corner(b, m, c, l, u, Mth.cos(a1) * r, Mth.sin(a1) * r);
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void rays(Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float size, float a, float time) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 11; i++) {
            float ang = i * Mth.TWO_PI / 11 + time * (i % 2 == 0 ? 0.0035F : -0.0026F);
            float len = size * (0.65F + 0.35F * Mth.sin(time * 0.03F + i * 2.1F)), w = 0.05F + 0.03F * (i % 3);
            b.vertex(m, (float) c.x, (float) c.y, (float) c.z).color(1F, 0.86F, 0.55F, a).endVertex();
            corner(b, m, c, l, u, Mth.cos(ang - w) * len, Mth.sin(ang - w) * len);
            corner(b, m, c, l, u, Mth.cos(ang + w) * len, Mth.sin(ang + w) * len);
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void corner(BufferBuilder b, Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float x, float y) {
        b.vertex(m, (float) c.x + l.x * x + u.x * y, (float) c.y + l.y * x + u.y * y, (float) c.z + l.z * x + u.z * y).color(1F, 0.55F, 0.2F, 0F).endVertex();
    }

    /** The column of light during an ignition: two turning shells that fade with height. */
    private static void beam(Matrix4f m, Vec3 c, float size, float time) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int s = 0; s < 2; s++) {
            float r = size * (s == 0 ? 0.35F : 0.75F), al = s == 0 ? 0.5F : 0.2F, h = 70;
            for (int i = 0; i < 8; i++) {
                float a0 = i * Mth.TWO_PI / 8 + time * 0.02F * (s == 0 ? 1 : -1), a1 = a0 + Mth.TWO_PI / 8;
                float x0 = (float) c.x + Mth.cos(a0) * r, z0 = (float) c.z + Mth.sin(a0) * r, x1 = (float) c.x + Mth.cos(a1) * r, z1 = (float) c.z + Mth.sin(a1) * r;
                b.vertex(m, x0, (float) c.y, z0).color(1F, 0.82F, 0.45F, al).endVertex();
                b.vertex(m, x1, (float) c.y, z1).color(1F, 0.82F, 0.45F, al).endVertex();
                b.vertex(m, x1, (float) c.y + h, z1).color(1F, 0.6F, 0.25F, 0F).endVertex();
                b.vertex(m, x0, (float) c.y + h, z0).color(1F, 0.6F, 0.25F, 0F).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void wave(Matrix4f m, ScreenFx.Wave w, Vec3 cp, float pt) {
        float t = Math.min(1, (w.age + pt) / w.life);
        float r = w.reach * (1 - (1 - t) * (1 - t));
        float a = (1 - t) * 0.7F;
        if (w.dark) RenderSystem.defaultBlendFunc();
        Vec3 c = w.center.subtract(cp);
        int seg = Mth.clamp((int) (r * 2), 24, 160);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float red = w.dark ? 0.10F : 1F, green = w.dark ? 0.04F : 0.78F, blue = w.dark ? 0.18F : 0.40F;
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            float x0 = (float) c.x + Mth.cos(a0) * r, z0 = (float) c.z + Mth.sin(a0) * r, x1 = (float) c.x + Mth.cos(a1) * r, z1 = (float) c.z + Mth.sin(a1) * r;
            float y = (float) c.y - 0.5F;
            b.vertex(m, x0, y, z0).color(red, green, blue, a).endVertex();
            b.vertex(m, x1, y, z1).color(red, green, blue, a).endVertex();
            b.vertex(m, x1, y + w.height, z1).color(red, green, blue, 0F).endVertex();
            b.vertex(m, x0, y + w.height, z0).color(red, green, blue, 0F).endVertex();
            // The part below the ground line shows on slopes.
            b.vertex(m, x0, y, z0).color(red, green, blue, a).endVertex();
            b.vertex(m, x1, y, z1).color(red, green, blue, a).endVertex();
            b.vertex(m, x1, y - w.height, z1).color(red, green, blue, 0F).endVertex();
            b.vertex(m, x0, y - w.height, z0).color(red, green, blue, 0F).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        if (w.dark) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }

    private static void begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    private static void end() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }

    private SkyFx() {}
}
