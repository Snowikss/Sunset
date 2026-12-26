package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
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
    private static final net.minecraft.resources.ResourceLocation SUN = new net.minecraft.resources.ResourceLocation("textures/environment/sun.png");
    private static final net.minecraft.resources.ResourceLocation MOON = new net.minecraft.resources.ResourceLocation("textures/environment/moon_phases.png");
    private static float dome;

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGH) // our sky covers everything, so the Wall comes after it
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientState.hasCore || mc.level.dimension() != Level.OVERWORLD) return;
        float time = (mc.level.getGameTime() % 1000000) + e.getPartialTick();
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (ClientConfig.SKY.get() && !Shaders.on()) sky(e.getPoseStack(), mc, time, e.getPartialTick(), 1);
            if (ClientConfig.SKY.get() && Shaders.on() && Math.max(dome, day(mc, e.getPartialTick()) * (1 - dome)) > 0.5F) {
                seal(new Matrix4f(e.getPoseStack().last().pose()).scale(mc.options.getEffectiveRenderDistance() * 16 * 1.76F / 60));
            }
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            light(e.getPoseStack(), e.getCamera(), mc, time, e.getPartialTick());
        }
    }

    // ------------------------------------------------------------------ sky

    /**
     * Shader packs shine rays of light from every piece of sky that has no depth, and a burnt-out sun must not blind anybody.
     * So the sky gets a depth: farther than the land and than our own sky, which is drawn over it later. No colour is written.
     */
    private static void seal(Matrix4f m) {
        begin();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(false, false, false, false);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 24, rows = 10;
        for (int r = 0; r < rows; r++) {
            float p0 = -Mth.HALF_PI + r * Mth.PI / rows, p1 = -Mth.HALF_PI + (r + 1) * Mth.PI / rows;
            for (int i = 0; i < seg; i++) {
                float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
                for (float[] k : new float[][]{{a0, p0}, {a1, p0}, {a1, p1}, {a0, p1}}) {
                    b.vertex(m, Mth.cos(k[0]) * Mth.cos(k[1]) * 60, Mth.sin(k[1]) * 60, Mth.sin(k[0]) * Mth.cos(k[1]) * 60).color(0F, 0F, 0F, 1F).endVertex();
                }
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.colorMask(true, true, true, true);
        end();
    }

    /** Shader packs paint their own sky over ours, so with them ours is hung behind the finished landscape instead. */
    public static void skyBehindWorld(PoseStack ps, Minecraft mc, float time, float pt) {
        if (!ClientConfig.SKY.get() || !Shaders.on()) return;
        RenderSystem.enableDepthTest();
        float scale = mc.options.getEffectiveRenderDistance() * 16 * 1.6F / 60;
        sky(ps, mc, time, pt, scale);
    }

    /** How much of the day there is in the sky: 1 at noon, a third at sunset, 0 at night. */
    public static float day(Minecraft mc, float pt) {
        return Mth.clamp(Mth.cos(mc.level.getTimeOfDay(pt) * Mth.TWO_PI) * 2.5F + 0.35F, 0, 1);
    }

    /** With a burnt-out sun there is no blue sky: by day smoke hangs over the world, dark above and like cooling embers at the horizon. */
    private static void smoke(Matrix4f m, float time, float power) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 36, rows = 10;
        for (int r = 0; r < rows; r++) {
            float p0 = -0.35F + r * (Mth.HALF_PI + 0.35F) / rows, p1 = -0.35F + (r + 1) * (Mth.HALF_PI + 0.35F) / rows;
            for (int i = 0; i < seg; i++) {
                float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
                smokeVertex(b, m, a0, p0, time, power);
                smokeVertex(b, m, a1, p0, time, power);
                smokeVertex(b, m, a1, p1, time, power);
                smokeVertex(b, m, a0, p1, time, power);
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void smokeVertex(BufferBuilder b, Matrix4f m, float a, float p, float time, float power) {
        float up = Mth.clamp(p / Mth.HALF_PI, 0, 1), low = (1 - up) * (1 - up) * (1 - up);
        float drift = 0.88F + 0.12F * Mth.sin(a * 2 + time * 0.0011F + up * 6) * Mth.sin(a * 5 - time * 0.0007F + up * 3);
        float dark = drift * (Shaders.on() ? 0.5F : 1);
        b.vertex(m, Mth.cos(a) * Mth.cos(p) * 60, Mth.sin(p) * 60, Mth.sin(a) * Mth.cos(p) * 60)
                .color(Mth.lerp(low, 0.225F, SMOKE[0]) * dark, Mth.lerp(low, 0.185F, SMOKE[1]) * dark, Mth.lerp(low, 0.195F, SMOKE[2]) * dark, 0.93F * power).endVertex();
    }

    private static java.util.List<int[]> husk;

    /** The pixels of the sun's own texture that are not black: x, z, red, green, blue. */
    private static java.util.List<int[]> readHusk(Minecraft mc) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        try (var in = mc.getResourceManager().open(SUN); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            for (int x = 0; x < Math.min(64, image.getWidth()); x++) {
                for (int z = 0; z < Math.min(64, image.getHeight()); z++) {
                    int c = image.getPixelRGBA(x, z), red = c & 255, green = c >> 8 & 255, blue = c >> 16 & 255;
                    if (red > 6) out.add(new int[]{x, z, red, green, blue});
                }
            }
        } catch (java.io.IOException e) {
            com.snowikss.fadedworld.FadedWorld.LOGGER.warn("No picture of the sun", e);
        }
        return out;
    }

    /** Smoke at the horizon; the fog of the distance takes the same colour. */
    public static final float[] SMOKE = {0.45F, 0.33F, 0.265F};

    /** The burnt-out sun hangs in front of the smoke: a cooled crust with cracks and a faint glow of heat around it. */
    private static void burntSun(PoseStack ps, Minecraft mc, float pt, float scale) {
        float tilt = Shaders.on() ? Shaders.sunPath() : 0, power = (1 - mc.level.getRainLevel(pt)) * (1 - dome);
        if (Float.isNaN(tilt) || power < 0.02F) return;
        ps.pushPose();
        ps.scale(scale, scale, scale);
        Matrix4f m = turnSky(ps, mc, pt, tilt);
        begin();
        // The size of the disc in textures/environment/sun.png, at 58 blocks instead of the 100 of the game's own sky.
        float y = 58, r = 10.6F, wide = 17.4F;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 32; i++) {
            float a0 = i * Mth.TWO_PI / 32, a1 = (i + 1) * Mth.TWO_PI / 32;
            b.vertex(m, 0, y, 0).color(0.030F, 0.014F, 0.010F, 0.97F * power).endVertex();
            b.vertex(m, Mth.cos(a0) * r, y, Mth.sin(a0) * r).color(0.045F, 0.018F, 0.010F, 0.97F * power).endVertex();
            b.vertex(m, Mth.cos(a1) * r, y, Mth.sin(a1) * r).color(0.045F, 0.018F, 0.010F, 0.97F * power).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 32; i++) {
            float a0 = i * Mth.TWO_PI / 32, a1 = (i + 1) * Mth.TWO_PI / 32;
            for (int ring = 0; ring < 2; ring++) {
                float in = ring == 0 ? r * 0.98F : r * 1.25F, out = ring == 0 ? r * 1.25F : r * 2.4F;
                float ai = (ring == 0 ? 0.34F : 0.12F) * power, ao = ring == 0 ? 0.12F * power : 0;
                b.vertex(m, Mth.cos(a0) * in, y, Mth.sin(a0) * in).color(0.85F, 0.36F, 0.14F, ai).endVertex();
                b.vertex(m, Mth.cos(a1) * in, y, Mth.sin(a1) * in).color(0.85F, 0.36F, 0.14F, ai).endVertex();
                b.vertex(m, Mth.cos(a1) * out, y, Mth.sin(a1) * out).color(0.85F, 0.36F, 0.14F, ao).endVertex();
                b.vertex(m, Mth.cos(a0) * out, y, Mth.sin(a0) * out).color(0.85F, 0.36F, 0.14F, ao).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
        // Drawn pixel by pixel as plain colour: shader packs light and fog everything that has a texture.
        if (husk == null) husk = readHusk(mc);
        float px = wide * 2 / 64;
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int[] q : husk) {
            float x = -wide + q[0] * px, z = -wide + q[1] * px;
            b.vertex(m, x, y, z).color(q[2], q[3], q[4], (int) (255 * power)).endVertex();
            b.vertex(m, x + px, y, z).color(q[2], q[3], q[4], (int) (255 * power)).endVertex();
            b.vertex(m, x + px, y, z + px).color(q[2], q[3], q[4], (int) (255 * power)).endVertex();
            b.vertex(m, x, y, z + px).color(q[2], q[3], q[4], (int) (255 * power)).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        end();
        ps.popPose();
    }

    /** Turns the pose the way the game turns its sky: the sun is up along y, the moon down. */
    private static Matrix4f turnSky(PoseStack ps, Minecraft mc, float pt, float tilt) {
        ps.mulPose(Axis.YP.rotationDegrees(-90));
        ps.mulPose(Axis.ZP.rotationDegrees(tilt));
        ps.mulPose(Axis.XP.rotationDegrees(mc.level.getTimeOfDay(pt) * 360));
        return ps.last().pose();
    }

    /** One phase takes a square of this many pixels in moon_phases.png, the disc has this radius in it: see tools/gen_moon.py. */
    private static final int MOON_TILE = 64, MOON_DISC = 26;
    private static final int[][] moons = new int[8][];

    /** The pixels of one phase, row by row, as red, green and blue in one number; -1 outside the disc. */
    private static int[] readMoon(Minecraft mc, int phase) {
        int[] out = new int[MOON_TILE * MOON_TILE];
        java.util.Arrays.fill(out, -1);
        try (var in = mc.getResourceManager().open(MOON); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            // A resource pack may bring a moon of another size: then every pixel is taken from the matching place.
            float su = image.getWidth() / (MOON_TILE * 4F), sv = image.getHeight() / (MOON_TILE * 2F);
            for (int v = 0; v < MOON_TILE; v++) {
                for (int u = 0; u < MOON_TILE; u++) {
                    float dx = u + 0.5F - MOON_TILE / 2F, dy = v + 0.5F - MOON_TILE / 2F;
                    if (dx * dx + dy * dy > MOON_DISC * MOON_DISC) continue;
                    int c = image.getPixelRGBA((int) ((phase % 4 * MOON_TILE + u + 0.5F) * su), (int) ((phase / 4 * MOON_TILE + v + 0.5F) * sv));
                    out[v * MOON_TILE + u] = (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255;
                }
            }
        } catch (java.io.IOException e) {
            FadedWorld.LOGGER.warn("No picture of the moon", e);
        }
        return out;
    }

    /** The moon is whole: silver, with its dark side faintly seen, a soft halo, a ring of frost and a few sparks that go round it. */
    private static void moon(PoseStack ps, Minecraft mc, float time, float pt, float scale) {
        boolean shaders = Shaders.on();
        float tilt = shaders ? Shaders.sunPath() : 0;
        if (Float.isNaN(tilt)) return;
        float height = -Mth.cos(mc.level.getTimeOfDay(pt) * Mth.TWO_PI) * Mth.cos(tilt * Mth.DEG_TO_RAD);
        float power = (1 - mc.level.getRainLevel(pt)) * (1 - dome) * ease((height + 0.16F) / 0.16F) * (1 - 0.6F * day(mc, pt));
        if (power < 0.02F) return;
        int phase = mc.level.getMoonPhase();
        if (moons[phase] == null) moons[phase] = readMoon(mc, phase);
        float full = (1 + Mth.cos(phase * Mth.PI / 4)) / 2;
        // Low over the land it is large and copper, high up it is clean silver.
        float low = 1 - ease(height / 0.45F);
        float red = 1, green = 1 - 0.20F * low, blue = 1 - 0.42F * low;
        ps.pushPose();
        ps.scale(scale, scale, scale);
        Matrix4f m = turnSky(ps, mc, pt, tilt);
        float y = -58, px = 58 * 0.4F / MOON_TILE * (1.03F + 0.14F * low), r = MOON_DISC * px;
        begin();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float breath = 0.94F + 0.06F * Mth.sin(time * 0.021F);
        float glow = (0.10F + 0.32F * full) * breath * power * (shaders ? 0.45F : 1);
        moonRing(b, m, y, r * 0.96F, r * 1.22F, 0.62F * red, 0.74F * green, blue, glow, glow * 0.42F);
        moonRing(b, m, y, r * 1.22F, r * 1.75F, 0.52F * red, 0.66F * green, blue, glow * 0.42F, glow * 0.14F);
        moonRing(b, m, y, r * 1.75F, r * 2.7F, 0.42F * red, 0.56F * green, blue, glow * 0.14F, 0);
        // The ring: a pale blue inside, a breath of warmth outside, as frost in the air makes it.
        float frost = (0.03F + 0.12F * full) * power * (1 - low) * (shaders ? 0.45F : 1);
        moonRing(b, m, y, r * 2.12F, r * 2.24F, 0.95F, 0.80F, 0.62F, 0, frost);
        moonRing(b, m, y, r * 2.24F, r * 2.42F, 0.60F, 0.76F, 1, frost, 0);
        for (int i = 0; i < 14; i++) {
            float a = hash(i * 31 + 5) * Mth.TWO_PI + time * (0.00025F + 0.0004F * hash(i * 17 + 3)), d = r * (1.25F + 1.15F * hash(i * 13 + 9));
            float shine = Math.max(0, Mth.sin(time * (0.018F + 0.02F * hash(i * 7 + 1)) + i * 2.4F));
            float al = shine * shine * power * 0.75F * (shaders ? 0.6F : 1), size = px * (0.5F + 0.5F * hash(i * 11 + 2));
            if (al < 0.02F) continue;
            float x = Mth.cos(a) * d, z = Mth.sin(a) * d;
            b.vertex(m, x - size, y, z).color(0.86F, 0.92F, 1F, al).endVertex();
            b.vertex(m, x, y, z - size).color(0.86F, 0.92F, 1F, al).endVertex();
            b.vertex(m, x + size, y, z).color(0.86F, 0.92F, 1F, al).endVertex();
            b.vertex(m, x, y, z + size).color(0.86F, 0.92F, 1F, al).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        // The night of the shader pack turns silver into cream; the glow around it needs no help.
        if (shaders) {
            red *= Mth.lerp(low, 0.55F, 1);
            green *= Mth.lerp(low, 0.80F, 1);
            blue *= Mth.lerp(low, 1.15F, 1);
        }
        // Drawn pixel by pixel as plain colour, like the sun. It is solid: no star shines through its dark side.
        RenderSystem.defaultBlendFunc();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int[] picture = moons[phase];
        for (int i = 0; i < picture.length; i++) {
            if (picture[i] < 0) continue;
            float cr = moonTone((picture[i] >> 16 & 255) / 255F, shaders) * red, cg = moonTone((picture[i] >> 8 & 255) / 255F, shaders) * green;
            float cb = moonTone((picture[i] & 255) / 255F, shaders) * blue;
            // The game shows the picture mirrored along x.
            float x = (MOON_TILE / 2F - i % MOON_TILE) * px, z = (i / MOON_TILE - MOON_TILE / 2F) * px;
            b.vertex(m, x, y, z).color(cr, cg, cb, power).endVertex();
            b.vertex(m, x - px, y, z).color(cr, cg, cb, power).endVertex();
            b.vertex(m, x - px, y, z + px).color(cr, cg, cb, power).endVertex();
            b.vertex(m, x, y, z + px).color(cr, cg, cb, power).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        end();
        ps.popPose();
    }

    /** Shader packs lift dark colours and burn out light ones: the seas and the craters would drown in white. */
    private static float moonTone(float c, boolean shaders) {
        return shaders ? 0.62F * c * Mth.sqrt(c) : c;
    }

    private static void moonRing(BufferBuilder b, Matrix4f m, float y, float in, float out, float red, float green, float blue, float ai, float ao) {
        for (int i = 0; i < 48; i++) {
            float a0 = i * Mth.TWO_PI / 48, a1 = (i + 1) * Mth.TWO_PI / 48;
            b.vertex(m, Mth.cos(a0) * in, y, Mth.sin(a0) * in).color(red, green, blue, ai).endVertex();
            b.vertex(m, Mth.cos(a1) * in, y, Mth.sin(a1) * in).color(red, green, blue, ai).endVertex();
            b.vertex(m, Mth.cos(a1) * out, y, Mth.sin(a1) * out).color(red, green, blue, ao).endVertex();
            b.vertex(m, Mth.cos(a0) * out, y, Mth.sin(a0) * out).color(red, green, blue, ao).endVertex();
        }
    }

    private static void sky(PoseStack ps, Minecraft mc, float time, float pt, float scale) {
        double edge = WorldRenderer.edgeDistance();
        dome += ((float) Mth.clamp((3 - edge) / 14, 0, 1) - dome) * 0.02F;
        float night = Mth.clamp((mc.level.getStarBrightness(pt) - 0.05F) * 2.2F, 0, 1) * (1 - mc.level.getRainLevel(pt));
        Matrix4f m = new Matrix4f(ps.last().pose()).scale(scale);
        float day = day(mc, pt) * (1 - dome);
        if (day > 0.01F) {
            begin();
            smoke(m, time, day);
        }
        burntSun(ps, mc, pt, scale);
        moon(ps, mc, time, pt, scale);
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
        float dark = Shaders.dark();
        float red = 0.055F + 0.085F * swirl * (1 - up), green = 0.035F + 0.030F * swirl, blue = 0.100F + 0.150F * swirl * (1 - up * 0.6F);
        b.vertex(m, Mth.cos(a) * Mth.cos(p) * 60, Mth.sin(p) * 60, Mth.sin(a) * Mth.cos(p) * 60).color(red * dark, green * dark, blue * dark, dome * 0.94F).endVertex();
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
                float y = 32 + k * 5 + Mth.sin(f * 5 + time * 0.004F + k) * 4;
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

    /** For screenshots: one pair stays open in the south. */
    public static boolean demoWatchers = Boolean.getBoolean("fadedworld.demoSky");
    private static final int EYE_U = 40, EYE_V = 18;

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static void watchers(Matrix4f m, float time, float power) {
        BufferBuilder b = null;
        for (int i = 0; i < 5; i++) {
            float period = 460 + i * 90, at = time + i * 137;
            long slot = (long) (at / period);
            float age = at % period, stay = 230 + 60 * hash(slot * 5 + i);
            boolean demo = demoWatchers && i == 0;
            if (!demo && (hash(slot * 7 + i) > 0.35F || age > stay)) continue;
            // They part slowly, look, blink once and close even slower.
            float blink = 95 + 60 * hash(slot * 3 + i);
            float a = hash(slot * 13 + i) * Mth.TWO_PI, p = 0.10F + hash(slot * 17 + i) * 0.35F;
            if (demo) {
                a = Mth.HALF_PI;
                p = 0.28F;
            }
            for (int s = -1; s <= 1; s += 2) {
                float own = age - (s > 0 ? 9 : 0);
                float open = Math.min(ease(own / 75F), ease((stay - own) / 90F)) * (0.80F + 0.12F * Mth.sin(time * 0.013F + i));
                open *= 1 - 0.95F * ease(1 - Math.abs(own - blink) / 7F);
                if (demo) open = 0.9F;
                if (s > 0) open *= 0.88F;
                if (open < 0.02F) continue;
                if (b == null) {
                    b = Tesselator.getInstance().getBuilder();
                    b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                }
                watcher(b, m, a, p, s, open, time, power, i + slot % 7);
            }
        }
        if (b != null) BufferUploader.drawWithShader(b.end());
    }

    /** One of a pair, never quite the same as the other: soft lids, a dim uneven iris, a slit, and smoke drifting across. */
    private static void watcher(BufferBuilder b, Matrix4f m, float a, float p, int s, float open, float time, float power, float seed) {
        Vector3f c = dir(a + s * 0.036F, p + (s > 0 ? 0.001F : 0));
        Vector3f right = new Vector3f(c).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(c).normalize();
        float size = s > 0 ? 0.93F : 1, tilt = 0.07F * s + 0.03F;
        float strength = 0.42F * power * (Shaders.on() ? 0.6F : 1);
        float cos = Mth.cos(tilt) * size, sin = Mth.sin(tilt) * size;
        float[][] row = new float[2][EYE_U + 1];
        float ix = 0.10F * Mth.sin(seed * 5 + time * 0.004F), iy = 0.05F * open;
        for (int v = 0; v <= EYE_V; v++) {
            float y = -0.5F + 1.1F * v / EYE_V;
            float[] now = row[v & 1], old = row[v - 1 & 1];
            for (int u = 0; u <= EYE_U; u++) {
                float x = -1 + 2F * u / EYE_U;
                now[u] = strength * eye(x, y, open, s, ix, iy, time, seed) * (0.25F + 0.75F * drift(x * size + s * 1.9F + seed, y * 1.4F, time));
            }
            if (v == 0) continue;
            float y0 = y - 1.1F / EYE_V;
            for (int u = 0; u < EYE_U; u++) {
                if (old[u] + old[u + 1] + now[u] + now[u + 1] < 0.004F) continue;
                float x0 = -1 + 2F * u / EYE_U, x1 = x0 + 2F / EYE_U;
                eyeVertex(b, m, c, right, up, x0, y0, cos, sin, old[u]);
                eyeVertex(b, m, c, right, up, x1, y0, cos, sin, old[u + 1]);
                eyeVertex(b, m, c, right, up, x1, y, cos, sin, now[u + 1]);
                eyeVertex(b, m, c, right, up, x0, y, cos, sin, now[u]);
            }
        }
    }

    private static void eyeVertex(BufferBuilder b, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float x, float y, float cos, float sin, float al) {
        float h = x * cos - y * sin, v = x * sin + y * cos;
        b.vertex(m, c.x + right.x * h + up.x * v, c.y + right.y * h + up.y * v, c.z + right.z * h + up.z * v).color(0.66F, 0.47F, 0.63F, al).endVertex();
    }

    private static float drift(float x, float y, float time) {
        return 0.5F + 0.5F * Mth.sin(x * 1.3F + time * 0.011F + 1.7F * Mth.sin(y * 1.1F - time * 0.007F)) * Mth.sin(y * 2.1F + x * 0.7F - time * 0.009F);
    }

    private static float eye(float u, float v, float open, int side, float ix, float iy, float time, float seed) {
        float arch = 1 - u * u;
        if (arch <= 0) return 0;
        float lid = open * 0.50F * arch * (1 - 0.1F * side * u), under = open * 0.27F * arch;
        float inside = ease((lid - v) / 0.16F) * ease((v + under) / 0.12F) * ease(arch / 0.25F);
        float dx = u - ix, dy = v - iy, r = Mth.sqrt(dx * dx + dy * dy), turn = (float) Mth.atan2(dy, dx);
        float streak = 0.86F + 0.14F * Mth.sin(turn * 7 + seed) * Mth.sin(turn * 4 - seed * 2 + time * 0.01F);
        float iris = ease((0.46F - r) / 0.20F) * (0.45F + 0.55F * ease(r / 0.32F)) * streak;
        float sx = dx / 0.11F, sy = dy / 0.32F;
        float slit = 1 - ease((1 - Mth.sqrt(sx * sx + sy * sy)) / 0.6F);
        float halo = 0.10F * open * arch * ease(1 - Math.abs(v) / 0.5F);
        return inside * (0.13F + 0.87F * iris) * slit + halo;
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
            if (glow == 0 && Cinema.far()) {
                // Seen from the dark land: the last spark there is.
                float power = 0.30F + 0.08F * Mth.sin(time * 0.13F) + 0.05F * Mth.sin(time * 0.37F);
                halo(m, c, cam.getLeftVector(), cam.getUpVector(), 2.6F, power);
                rays(m, c, cam.getLeftVector(), cam.getUpVector(), 3.4F, power * 0.6F, time);
            }
            if (glow > 0) {
                Vector3f left = cam.getLeftVector(), up = cam.getUpVector();
                // The sphere has a corona of its own: this is the wide, soft light around it.
                float size = CoreShape.radius(glow), boost = (ClientState.igniting ? 1.35F : 1) * IgnitionFx.glow(pt);
                float power = (0.14F + glow * 0.05F) * boost;
                halo(m, c, left, up, size * 3.2F * boost, power * (0.9F + 0.1F * Mth.sin(time * 0.09F)));
                rays(m, c, left, up, size * 3.6F * boost, power * 0.8F, time);
                if (ClientState.igniting) beam(m, c, size * Math.min(1.5F, IgnitionFx.glow(pt)), time);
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

    /** Soft blades of light: bright along the middle, nothing at the edges. */
    private static void rays(Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float size, float a, float time) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 13; i++) {
            float ang = i * Mth.TWO_PI / 13 + time * (i % 2 == 0 ? 0.0035F : -0.0026F);
            float len = size * (0.6F + 0.4F * Mth.sin(time * 0.03F + i * 2.1F)), w = 0.07F + 0.04F * (i % 3), mid = len * 0.55F;
            for (int side = -1; side <= 1; side += 2) {
                b.vertex(m, (float) c.x, (float) c.y, (float) c.z).color(1F, 0.86F, 0.55F, a).endVertex();
                corner(b, m, c, l, u, Mth.cos(ang) * mid, Mth.sin(ang) * mid, a * 0.45F);
                corner(b, m, c, l, u, Mth.cos(ang + side * w) * mid, Mth.sin(ang + side * w) * mid, 0);
                corner(b, m, c, l, u, Mth.cos(ang) * mid, Mth.sin(ang) * mid, a * 0.45F);
                corner(b, m, c, l, u, Mth.cos(ang) * len, Mth.sin(ang) * len, 0);
                corner(b, m, c, l, u, Mth.cos(ang + side * w) * mid, Mth.sin(ang + side * w) * mid, 0);
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void corner(BufferBuilder b, Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float x, float y) {
        corner(b, m, c, l, u, x, y, 0);
    }

    private static void corner(BufferBuilder b, Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float x, float y, float a) {
        b.vertex(m, (float) c.x + l.x * x + u.x * y, (float) c.y + l.y * x + u.y * y, (float) c.z + l.z * x + u.z * y).color(1F, 0.62F, 0.28F, a).endVertex();
    }

    private static final float[][] BEAM = {   // half width, red, green, blue, strength
            {1.50F, 1F, 0.45F, 0.15F, 0.16F}, {0.62F, 1F, 0.68F, 0.30F, 0.30F}, {0.20F, 1F, 0.94F, 0.75F, 0.55F}};

    /** The column of light during an ignition: soft layers turned to the camera and threads of light climbing around them. */
    private static void beam(Matrix4f m, Vec3 c, float size, float time) {
        float len = Math.max(0.01F, Mth.sqrt((float) (c.x * c.x + c.z * c.z)));
        float sx = (float) -c.z / len, sz = (float) c.x / len;
        float height = 80;
        int seg = 20;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] k : BEAM) {
            for (int i = 0; i < seg; i++) {
                float t0 = i / (float) seg, t1 = (i + 1) / (float) seg;
                float a0 = k[4] * fade(t0, time), a1 = k[4] * fade(t1, time);
                float w0 = size * k[0] * (1 - 0.55F * t0), w1 = size * k[0] * (1 - 0.55F * t1);
                float y0 = (float) c.y + t0 * height, y1 = (float) c.y + t1 * height;
                for (int side = -1; side <= 1; side += 2) {
                    b.vertex(m, (float) c.x, y0, (float) c.z).color(k[1], k[2], k[3], a0).endVertex();
                    b.vertex(m, (float) c.x + sx * w0 * side, y0, (float) c.z + sz * w0 * side).color(k[1], k[2], k[3], 0F).endVertex();
                    b.vertex(m, (float) c.x + sx * w1 * side, y1, (float) c.z + sz * w1 * side).color(k[1], k[2], k[3], 0F).endVertex();
                    b.vertex(m, (float) c.x, y1, (float) c.z).color(k[1], k[2], k[3], a1).endVertex();
                }
            }
        }
        for (int s = 0; s < 4; s++) {
            float px = 0, py = 0, pz = 0, pa = 0;
            for (int i = 0; i <= 60; i++) {
                float t = i / 60F, y = t * 26;
                float turn = y * 0.55F - time * 0.07F + s * Mth.HALF_PI, r = size * (1.25F - 0.7F * t);
                float x = (float) c.x + Mth.cos(turn) * r, z = (float) c.z + Mth.sin(turn) * r;
                float a = 0.7F * (1 - t) * Mth.clamp(0.5F + 0.5F * Mth.sin(y * 0.8F - time * 0.16F + s * 1.7F), 0.1F, 1);
                if (i > 0) {
                    float w = 0.035F * size;
                    b.vertex(m, px - sx * w, py, pz - sz * w).color(1F, 0.86F, 0.55F, pa).endVertex();
                    b.vertex(m, px + sx * w, py, pz + sz * w).color(1F, 0.86F, 0.55F, pa).endVertex();
                    b.vertex(m, x + sx * w, (float) c.y + y, z + sz * w).color(1F, 0.86F, 0.55F, a).endVertex();
                    b.vertex(m, x - sx * w, (float) c.y + y, z - sz * w).color(1F, 0.86F, 0.55F, a).endVertex();
                }
                px = x;
                py = (float) c.y + y;
                pz = z;
                pa = a;
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static float fade(float t, float time) {
        return (1 - t) * (1 - t) * (0.88F + 0.12F * Mth.sin(t * 40 - time * 0.25F));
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
