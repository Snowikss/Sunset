package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.act1.Act1Map;
import com.snowikss.fadedworld.act1.HomeLand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * The barrier of the light in act 1: a dome of glass and golden lines over the whole village (shaders/core/veil). The blocks that hold the
 * player are invisible; where they are missing the glass is torn, and the edge of the gap burns. See it without the game: tools/act1/veil/look.js.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Veil {
    private static final int COLUMNS = 300, ROWS = 48, TOP = 15;
    /** The ground it stands on; at home the valley lies lower in places, so the light comes from deeper down. */
    private static int floor = 64;
    /** Where the curtain begins over the ground in each column: 0, over a gap 3, and TOP where it is gone. Moves slowly to what the blocks say. */
    private static final float[] low = new float[COLUMNS];
    /** The same with round shoulders: a gap is an arch. */
    private static final float[] soft = new float[COLUMNS];
    private static boolean known, land;
    /** Where the blocks are, and where the dome is seen: it slides after them, flaring up. */
    private static int ring = HomeLand.WALL[0];
    private static float size = ring, sizeBefore = ring, speed, fall, fallBefore;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null) return;
        StealthHud.tick();
        if (!Act1.isHere(mc.level)) {
            known = false;
            return;
        }
        boolean raid = mc.level.dimension() == Act1.RAID;
        if (raid != land) {
            land = raid;
            known = false;
            ring = raid ? com.snowikss.fadedworld.act1.RaidLand.REACH : HomeLand.WALL[0];
            floor = raid ? 64 : 58;
        }
        sizeBefore = size;
        fallBefore = fall;
        if (!known) size = sizeBefore = ring;
        if (size > ring) {
            // it holds for a moment, then it slides
            fall = Math.min(1, fall + 0.12F);
            if (fall > 0.9F) speed = Math.min(0.055F, speed + 0.004F);
            size = Math.max(ring, size - speed);
        } else if (size < ring) {
            fall = Math.min(1, fall + 0.12F);
            if (fall > 0.9F) speed = Math.min(0.16F, speed + 0.004F);
            size = Math.min(ring, size + speed);
        } else {
            speed = 0;
            fall = Math.max(0, fall - 0.035F);
        }
        if (mc.player != null && near(mc) < 14 && (song == null || song.isStopped())) mc.getSoundManager().play(song = new Song());
        if (mc.level.getGameTime() % 5 != 0) return;
        // where it stands now is read from the blocks as well: on this side there is never a hole
        if (raid) ring = com.snowikss.fadedworld.act1.RaidLand.REACH;
        else {
            for (int r : HomeLand.WALL) if (mc.level.getBlockState(new BlockPos(r, 64 + land().height(r, 0) + 5, 0)).is(Blocks.BARRIER)) ring = r;
            java.util.Arrays.fill(low, 0);
        }
        if (raid) for (int i = 0; i < COLUMNS; i++) {
            double a = i * Math.PI * 2 / COLUMNS, x = Math.cos(a) * ring, z = Math.sin(a) * ring;
            // one way in, where the road comes out of the woods
            low[i] = Math.abs(x) < 2.6 && z > 0 ? 8.5F : 0;
        }
        for (int i = 0; i < COLUMNS; i++) {
            float l = low[(i + COLUMNS - 1) % COLUMNS], r = low[(i + 1) % COLUMNS], m = low[i];
            float arch = m < 0.1F ? 0 : Math.min(l, r) < m ? m * 0.72F : m;
            changed |= arch != soft[i];
            soft[i] = arch;
        }
        known = true;
    }

    private static HomeLand plan;

    /** The land by the plan, the same as on the server: made once, when somebody first comes home. */
    static HomeLand land() {
        if (plan == null) plan = new HomeLand();
        return plan;
    }

    /** Where the light stands now. */
    static int ring() {
        return ring;
    }

    // ------------------------------------------------------------------ the picture

    private static ShaderInstance shader;
    private static VertexBuffer dome;
    private static Matrix4f view;
    private static boolean changed = true;

    /** Upright as far as the blocks go, then it closes over the village; the very top stays open. */
    private static void build() {
        changed = false;
        float[] high = new float[ROWS + 1], wide = new float[ROWS + 1], along = new float[ROWS + 1];
        for (int k = 0; k <= ROWS; k++) {
            high[k] = k < 20 ? k * 0.5F : 10 + (k - 20) * 11.5F / (ROWS - 20);
            wide[k] = (float) (Act1Map.RING * Math.cbrt(1 - Math.pow(high[k] / 24, 3)));
            if (k > 0) along[k] = along[k - 1] + (float) Math.hypot(high[k] - high[k - 1], wide[k] - wide[k - 1]);
        }
        BufferBuilder b = new BufferBuilder(COLUMNS * ROWS * 4 * 24);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < COLUMNS; i++) for (int k = 0; k < ROWS; k++) for (int c = 0; c < 4; c++) {
            int column = i + (c == 1 || c == 2 ? 1 : 0), row = k + (c > 1 ? 1 : 0);
            float a = column % COLUMNS * Mth.TWO_PI / COLUMNS;
            b.vertex(Mth.cos(a) * wide[row], high[row], Mth.sin(a) * wide[row]).uv(column / (float) COLUMNS, along[row]).color(Math.min(1, (low[column % COLUMNS] >= TOP ? 32 : soft[column % COLUMNS]) / 32), 0, 0, 1).endVertex();
        }
        if (dome == null) dome = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        dome.bind();
        dome.upload(b.end());
        VertexBuffer.unbind();
    }

    /** How the camera is turned, kept for what is drawn at the very end. */
    static Matrix4f view() {
        return view;
    }

    /** At the very end, over the finished picture: so a shader pack has no say in it. */
    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        // at the last stage the pose no longer holds the turn of the camera
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY && e.getProjectionMatrix().m23() != 0) view = new Matrix4f(e.getPoseStack().last().pose());
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shader == null || view == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !known || !Act1.isHere(mc.level)) return;
        if (changed || dome == null) build();
        Vec3 cam = e.getCamera().getPosition();
        // the dome is made once for the smallest ring; all its measures grow with it
        float scale = Mth.lerp(e.getPartialTick(), sizeBefore, size) / Act1Map.RING;
        shader.safeGetUniform("Scale").set(scale);
        shader.safeGetUniform("Fall").set(Mth.lerp(e.getPartialTick(), fallBefore, fall));
        shader.safeGetUniform("Mid").set((float) (0.5 - cam.x) / scale, (float) (floor - cam.y) / scale, (float) (0.5 - cam.z) / scale);
        shader.safeGetUniform("Time").set((mc.level.getGameTime() % 100000 + e.getPartialTick()) / 20F);
        shader.safeGetUniform("Alarm").set(StealthHud.alarm());
        mc.getMainRenderTarget().bindWrite(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        dome.bind();
        dome.drawWithShader(view, e.getProjectionMatrix(), shader);
        VertexBuffer.unbind();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }

    @Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void shaders(RegisterShadersEvent e) throws IOException {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), FadedWorld.id("veil"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
        }

        /** The sky of act 1 is that of any night, only without the square clouds: they would cut through the dome. */
        @SubscribeEvent
        public static void sky(RegisterDimensionSpecialEffectsEvent e) {
            e.register(FadedWorld.id("act1"), new DimensionSpecialEffects(Float.NaN, true, DimensionSpecialEffects.SkyType.NORMAL, false, false) {
                @Override
                public Vec3 getBrightnessDependentFogColor(Vec3 color, float day) {
                    return color.multiply(day * 0.94F + 0.06F, day * 0.94F + 0.06F, day * 0.91F + 0.09F);
                }

                /**
                 * In act 1 the dark must be seen: under the light in which the watchers see well everything is blue and dim, and where it begins,
                 * there is a clear warm edge. The brightness a player has set moves it only a little.
                 */
                @Override
                public void adjustLightmapColors(net.minecraft.client.multiplayer.ClientLevel level, float partial, float a, float b, float c, int block, int sky, org.joml.Vector3f colors) {
                    boolean raid = level.dimension() == Act1.RAID;
                    float gamma = Minecraft.getInstance().options.gamma().get().floatValue(), t = (block - 5) / 10F, dim = (raid ? 0.9F : 1.1F) * (0.90F + 0.25F * gamma) * (sky < 8 ? 0.85F : 1) * (1 + 0.06F * Math.min(block, 4));
                    // the drawn things of the Darkness: no warm edge, their own colours, only more or less of them
                    if (sky == COOL) colors.set(Mth.lerp(block / 15F, 0.36F, 1), Mth.lerp(block / 15F, 0.38F, 1), Mth.lerp(block / 15F, 0.60F, 1));
                    else if (block < 5) colors.set(0.330F * dim, 0.380F * dim, 0.620F * dim);
                    else colors.set(Mth.lerp(t, 0.80F, 1), Mth.lerp(t, 0.60F, 0.92F), Mth.lerp(t, 0.36F, 0.74F));
                    colors.set(before(colors.x, gamma), before(colors.y, gamma), before(colors.z, gamma));
                }

                /** What the game must be given so that this comes out of its brightness. */
                private float before(float want, float gamma) {
                    float lo = 0, hi = 1;
                    for (int i = 0; i < 10; i++) {
                        float m = (lo + hi) / 2, n = 1 - m;
                        if (Mth.lerp(gamma, m, 1 - n * n * n * n) < want) lo = m;
                        else hi = m;
                    }
                    return (lo + hi) / 2;
                }

                @Override
                public boolean isFoggyAt(int x, int z) {
                    return false;
                }
            });
        }

        private Setup() {}
    }

    /** A sky light that nothing in this world has by itself; see CandleHouseRenderer. */
    static final int COOL = 1;

    private static double near(Minecraft mc) {
        return Math.abs(Math.hypot(mc.player.getX() - 0.5, mc.player.getZ() - 0.5) - size) + Math.max(0, mc.player.getY() - floor - TOP * size / Act1Map.RING);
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
