package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.act1.Act1Map;
import com.snowikss.fadedworld.client.fx.WallLife;
import com.snowikss.fadedworld.client.model.GlowTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The barrier of the light in act 1: a curtain that flows, not blocks. The blocks that hold the player are invisible; where they are missing
 * the curtain parts, and the edge of the gap burns.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Veil {
    private static final int COLUMNS = 300, FLOOR = 64, TOP = 15;
    private static final float STEP = 0.5F;
    private static final MultiBufferSource.BufferSource BUFFER = MultiBufferSource.immediate(new BufferBuilder(65536));
    /** Where the curtain begins over the ground in each column: 0, over a gap 3, and TOP where it is gone. Moves slowly to what the blocks say. */
    private static final float[] low = new float[COLUMNS];
    /** The same with round shoulders: a gap is an arch. */
    private static final float[] soft = new float[COLUMNS];
    private static boolean known;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null) return;
        if (!Act1.isHere(mc.level)) {
            known = false;
            return;
        }
        if (mc.player != null && near(mc) < 14 && (song == null || song.isStopped())) mc.getSoundManager().play(song = new Song());
        if (mc.level.getGameTime() % 5 != 0) return;
        for (int i = 0; i < COLUMNS; i++) {
            double a = i * Math.PI * 2 / COLUMNS, x = Math.cos(a) * Act1Map.RING, z = Math.sin(a) * Act1Map.RING;
            // the block of the ring that is nearest to this column
            int bx = 0, bz = 0;
            double best = 9;
            for (int cx = Mth.floor(x) - 1; cx <= Mth.floor(x) + 2; cx++) for (int cz = Mth.floor(z) - 1; cz <= Mth.floor(z) + 2; cz++) {
                double d = Math.hypot(cx - x, cz - z);
                if (d < best && Math.round(Math.hypot(cx, cz)) == Act1Map.RING) {
                    best = d;
                    bx = cx;
                    bz = cz;
                }
            }
            if (!mc.level.hasChunkAt(new BlockPos(bx, FLOOR, bz))) continue;
            float want = mc.level.getBlockState(new BlockPos(bx, FLOOR, bz)).is(Blocks.BARRIER) ? 0 : mc.level.getBlockState(new BlockPos(bx, FLOOR + 4, bz)).is(Blocks.BARRIER) ? 3 : TOP;
            low[i] = known ? low[i] + Mth.clamp(want - low[i], -0.5F, 0.5F) : want;
        }
        for (int i = 0; i < COLUMNS; i++) {
            float l = low[(i + COLUMNS - 1) % COLUMNS], r = low[(i + 1) % COLUMNS], m = low[i];
            soft[i] = m < 0.1F ? 0 : Math.min(l, r) < m ? m * 0.72F : m;
        }
        known = true;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || e.getProjectionMatrix().m23() == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !known || !Act1.isHere(mc.level)) return;
        Vec3 cp = e.getCamera().getPosition(), look = new Vec3(e.getCamera().getLookVector());
        float time = (mc.level.getGameTime() % 100000 + e.getPartialTick()) / 20F;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = BUFFER.getBuffer(GlowTypes.SHINE);
        float[] tint = WallLife.lightTint();
        for (int sheet = 0; sheet < 2; sheet++) for (int i = 0; i < COLUMNS; i++) {
            int j = (i + 1) % COLUMNS;
            double a = i * Math.PI * 2 / COLUMNS, dx = Math.cos(a) * Act1Map.RING + 0.5 - cp.x, dz = Math.sin(a) * Act1Map.RING + 0.5 - cp.z;
            if (dx * look.x + dz * look.z < -6) continue;
            float from = Math.min(soft[i], soft[j]) < 0.1F ? Math.max(soft[i], soft[j]) < 0.1F ? 0 : Math.max(soft[i], soft[j]) : Math.min(soft[i], soft[j]), fine = Math.hypot(dx, dz) > 40 ? STEP * 2 : STEP;
            if (from >= TOP) continue;
            for (float y = from; y < TOP; y += fine) {
                float up = Math.min(TOP, y + fine);
                point(vc, m, i, y, sheet, time, cp, tint);
                point(vc, m, i + 1, y, sheet, time, cp, tint);
                point(vc, m, i + 1, up, sheet, time, cp, tint);
                point(vc, m, i, up, sheet, time, cp, tint);
            }
        }
        BUFFER.endBatch(GlowTypes.SHINE);
        ps.popPose();
    }

    private static void point(VertexConsumer vc, Matrix4f m, int column, float y, int sheet, float t, Vec3 cp, float[] tint) {
        int i = column % COLUMNS;
        // whole waves round the ring, so that the ends meet
        float a = i * Mth.TWO_PI / COLUMNS, side = sheet == 0 ? 1 : -1;
        float fold = Mth.sin(a * 23 + t * 0.5F * side + y * 0.16F) * 0.5F + Mth.sin(a * 41 - t * 0.33F * side) * 0.3F;
        double r = Act1Map.RING + (sheet == 0 ? 0.25 : -0.3) + fold * 0.28;
        double x = Math.cos(a) * r + 0.5, z = Math.sin(a) * r + 0.5, h = FLOOR + y;
        // it leans away from whoever comes near, and brightens there
        double near = Math.exp(-((x - cp.x) * (x - cp.x) + (h - cp.y) * (h - cp.y) * 0.5 + (z - cp.z) * (z - cp.z)) / 7);
        double away = Math.hypot(cp.x - 0.5, cp.z - 0.5) > Act1Map.RING ? -0.45 : 0.45;
        x += Math.cos(a) * away * near;
        z += Math.sin(a) * away * near;
        // threads of light that run upwards, broad folds between them
        float thread = 0.5F + 0.5F * Mth.sin(a * 97 + Mth.sin(y * 0.35F - t * 0.9F + a * 11) * 1.3F * side);
        thread *= thread * thread;
        float flow = 0.5F + 0.5F * Mth.sin(y * 0.9F - t * 1.7F + Mth.sin(a * 37) * 3);
        float height = 1 - y / TOP;
        float k = (0.10F + 0.10F * (fold + 0.8F) + 0.34F * thread * (0.45F + 0.55F * flow)) * height * (0.55F + 0.45F * height);
        k += 0.24F * (float) Math.exp(-y * 1.8F);                                       // where it touches the ground
        k += (float) near * 0.10F;
        // the edge of a gap burns
        float mine = low[i], edge = Math.max(Math.abs(low[(i + 1) % COLUMNS] - mine), Math.abs(low[(i + COLUMNS - 1) % COLUMNS] - mine));
        if (edge > 1) k += 0.34F * (float) Math.exp(-Math.max(0, y - 3) * 1.6F);
        if (mine > 1 && mine < TOP) k += 0.34F * (float) Math.exp(-Math.max(0, y - soft[i]) * 2.2F);
        // close by it thins, or it would blind
        double far = Math.sqrt((x - cp.x) * (x - cp.x) + (z - cp.z) * (z - cp.z));
        k = Mth.clamp(k, 0, 0.8F) * (float) Mth.clamp(0.42 + far / 22, 0.42, 1);
        // gold below and in the folds, nearly white in the threads
        float white = Mth.clamp(thread * 0.6F + (float) near * 0.3F, 0, 1);
        vc.vertex(m, (float) x, (float) h, (float) z).color(tint[0], Mth.lerp(white, 0.74F, 0.95F) * tint[1], Mth.lerp(white, 0.38F, 0.80F) * tint[2], k).endVertex();
    }

    private static double near(Minecraft mc) {
        return Math.abs(Math.hypot(mc.player.getX() - 0.5, mc.player.getZ() - 0.5) - Act1Map.RING) + Math.max(0, mc.player.getY() - FLOOR - TOP);
    }

    private static Song song;

    private static final class Song extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
        private Song() {
            super(com.snowikss.fadedworld.registry.ModSounds.act1("veil"), net.minecraft.sounds.SoundSource.AMBIENT, net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || !Act1.isHere(mc.level)) {
                stop();
                return;
            }
            float want = (float) Mth.clamp(1 - near(mc) / 14, 0, 1);
            volume += Mth.clamp(want * want * 0.45F - volume, -0.02F, 0.02F);
            if (volume < 0.004F && want == 0) stop();
        }
    }

    private Veil() {}
}
