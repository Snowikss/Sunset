package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.CandleHouseBlock;
import com.snowikss.fadedworld.act1.HomeLand;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * The turning beams of the beacons at home. Each is a soft body of light in the air and a bright field on the ground, with dark behind every rock:
 * where it is dark in the picture, {@link HomeLand#hidden} says so to the server too.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Beams {
    private static final int R = HomeLand.BEAM, N = R * 2 + 2;
    /** For each beacon and each corner of a block around it: 1 = the lamp is seen from there. */
    private static final float[][] SEEN = new float[HomeLand.PARTS][];
    /** For filming: the time in seconds, in place of that of the world. */
    public static double film = -1;

    private static float[] seen(HomeLand land, int i) {
        if (SEEN[i] != null) return SEEN[i];
        Spot b = land.beacons.get(i);
        boolean[][] open = new boolean[N + 1][N + 1];
        for (int x = 0; x <= N; x++) for (int z = 0; z <= N; z++) open[x][z] = !land.hidden(b, b.x() + x - R - 1, b.z() + z - R - 1);
        float[] out = new float[N * N];
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) out[x * N + z] = ((open[x][z] ? 1 : 0) + (open[x + 1][z] ? 1 : 0) + (open[x][z + 1] ? 1 : 0) + (open[x + 1][z + 1] ? 1 : 0)) / 4F;
        return SEEN[i] = out;
    }

    static double seconds(float pt) {
        return film >= 0 ? film : (Minecraft.getInstance().level.getGameTime() + pt) / 20.0;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || Veil.view() == null || mc.level == null || mc.level.dimension() != Act1.DIMENSION) return;
        HomeLand land = Veil.land();
        Vec3 cam = e.getCamera().getPosition();
        double time = seconds(e.getPartialTick());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < HomeLand.PARTS; i++) {
            Spot s = land.beacons.get(i);
            if (Math.hypot(s.x() - cam.x, s.z() - cam.z) > 110) continue;
            var lamp = mc.level.getBlockState(new BlockPos(s.x(), 64 + s.y() + CandleHouseBlock.height(CandleHouseBlock.BEACON), s.z()));
            if (!lamp.is(ModBlocks.CANDLE_HOUSE.get()) || lamp.getValue(CandleHouseBlock.KIND) != CandleHouseBlock.BEACON) continue;
            ground(b, land, i, s, time, cam);
            for (int k = 0; k < HomeLand.arms(i); k++) air(b, land, i, s, HomeLand.angle(i, k, time), cam, (float) time);
        }
        BufferBuilder.RenderedBuffer done = b.endOrDiscardIfEmpty();
        if (done == null) return;
        mc.getMainRenderTarget().bindWrite(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        var stack = RenderSystem.getModelViewStack();
        stack.pushPose();
        stack.setIdentity();
        stack.mulPoseMatrix(new Matrix4f(Veil.view()));
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(e.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        BufferUploader.drawWithShader(done);
        stack.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }

    /** What it burns now: a field over the ground, block by block, with soft sides and the shadows of the rocks in it. */
    private static void ground(BufferBuilder b, HomeLand land, int i, Spot s, double time, Vec3 cam) {
        float[] seen = seen(land, i);
        for (int x = 0; x < N - 1; x++) for (int z = 0; z < N - 1; z++) {
            double mx = x - R - 0.5, mz = z - R - 0.5, far = Math.hypot(mx, mz);
            if (far < 2 || far > R || HomeLand.beam(i, time, Math.atan2(mz, mx), Math.min(far, R - 6)) <= 0 && far > 4) continue;
            int bx = s.x() + x - R, bz = s.z() + z - R;
            double y = 64 + Math.max(land.height(bx, bz), land.height(bx, bz) < HomeLand.WATER && land.bits.get(new Spot(bx, HomeLand.WATER - 1, bz)) == HomeLand.Bit.WATER ? HomeLand.WATER - 0.1 : -9) + 0.04;
            float[] a = new float[4];
            float any = 0;
            for (int c = 0; c < 4; c++) {
                int cx = x + (c == 1 || c == 2 ? 1 : 0), cz = z + (c > 1 ? 1 : 0);
                double dx = cx - R - 0.5, dz = cz - R - 0.5;
                a[c] = (float) HomeLand.beam(i, time, Math.atan2(dz, dx), Math.hypot(dx, dz)) * seen[cx * N + cz] * 0.62F;
                any += a[c];
            }
            if (any < 0.02F) continue;
            for (int c = 0; c < 4; c++) b.vertex(bx + (c == 1 || c == 2 ? 1 : 0) - cam.x, y - cam.y, bz + (c > 1 ? 1 : 0) - cam.z).color(1F, 0.78F, 0.40F, a[c]).endVertex();
        }
    }

    /** The beam itself: shells of a flat cone one in another, so its heart is bright and its sides fade; it ends where a rock stands in the way. */
    private static void air(BufferBuilder b, HomeLand land, int i, Spot s, double turn, Vec3 cam, float time) {
        double ox = s.x() + 0.5 - cam.x, oy = 64 + s.y() + HomeLand.LAMP + 0.5 - cam.y, oz = s.z() + 0.5 - cam.z;
        int rings = 12, sides = 14;
        for (int shell = 1; shell <= 4; shell++) {
            double wide = 0.25 * shell / 4, high = 0.10 * shell / 4;
            for (int q = 0; q < sides; q++) {
                double a0 = q * Math.PI * 2 / sides, a1 = (q + 1) * Math.PI * 2 / sides;
                for (int r = 0; r < rings; r++) {
                    double d0 = 0.6 + (R - 0.6) * r / rings, d1 = 0.6 + (R - 0.6) * (r + 1) / rings;
                    float f0 = glow(r / (float) rings, shell), f1 = glow((r + 1) / (float) rings, shell);
                    point(b, ox, oy, oz, turn, d0, wide * Math.cos(a0), high * Math.sin(a0), f0);
                    point(b, ox, oy, oz, turn, d0, wide * Math.cos(a1), high * Math.sin(a1), f0);
                    point(b, ox, oy, oz, turn, d1, wide * Math.cos(a1), high * Math.sin(a1), f1);
                    point(b, ox, oy, oz, turn, d1, wide * Math.cos(a0), high * Math.sin(a0), f1);
                }
            }
        }
        // the lamp flares towards the one who looks along the beam
        double toward = Math.cos(Math.atan2(-oz, -ox) - turn), flare = Math.pow(Math.max(0, toward), 24);
        double size = 0.7 + 2.6 * flare;
        Vec3 look = new Vec3(ox, oy, oz).normalize(), side = look.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(look);
        for (int k = 0; k < 16; k++) {
            double a0 = k * Math.PI / 8, a1 = (k + 1) * Math.PI / 8;
            Vec3 p0 = side.scale(Math.cos(a0) * size).add(up.scale(Math.sin(a0) * size)), p1 = side.scale(Math.cos(a1) * size).add(up.scale(Math.sin(a1) * size));
            float heart = (float) (0.35 + 0.5 * flare) * (0.92F + 0.08F * Mth.sin(time * 9 + i));
            for (int c = 0; c < 2; c++) b.vertex(ox, oy, oz).color(1F, 0.90F, 0.66F, heart).endVertex();
            b.vertex(ox + p0.x, oy + p0.y, oz + p0.z).color(1F, 0.70F, 0.30F, 0F).endVertex();
            b.vertex(ox + p1.x, oy + p1.y, oz + p1.z).color(1F, 0.70F, 0.30F, 0F).endVertex();
        }
    }

    private static float glow(float far, int shell) {
        return (0.13F - shell * 0.018F) * (1 - far) * (1 - far * 0.5F);
    }

    /** It leans down a little, so that it meets the ground at its end. */
    private static void point(BufferBuilder b, double ox, double oy, double oz, double turn, double far, double off, double up, float glow) {
        double a = turn + off;
        b.vertex(ox + Math.cos(a) * far, oy + up * far - far * 0.09, oz + Math.sin(a) * far).color(1F, 0.80F, 0.45F, glow).endVertex();
    }

    private Beams() {}
}
