package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.network.AmbiencePacket;
import com.snowikss.fadedworld.network.FxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Camera shake, screen flashes, the cold tint beyond the Wall, and the list of running light waves. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class ScreenFx {
    public static final class Wave {
        public final Vec3 center;
        public final float reach, height;
        public final boolean dark;
        public final int life;
        public int age;

        Wave(Vec3 center, float reach, float height, boolean dark, int life) {
            this.center = center;
            this.reach = reach;
            this.height = height;
            this.dark = dark;
            this.life = life;
        }
    }

    public static final List<Wave> WAVES = new ArrayList<>();
    private static float shake;
    private static int flashColor;
    private static float flash, flashFade = 0.05F;
    private static float cold, coldO, danger, dangerO;

    public static void onFx(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 c = Vec3.atCenterOf(p.pos());
        double dist = Math.sqrt(mc.player.distanceToSqr(c));
        switch (p.kind()) {
            case LIGHT_WAVE -> {
                if (IgnitionFx.charging()) {
                    IgnitionFx.burst(p.pos());
                    WAVES.add(new Wave(c, p.strength() * 1.5F, 30, false, Math.max(50, (int) (p.strength() * 1.9F))));
                }
                WAVES.add(new Wave(c, p.strength(), 14, false, Math.max(30, (int) (p.strength() * 1.1F))));
                flash(0xFFD98A, 0.55F, 0.02F);
                addShake(near(dist, 160) * 1.2F);
            }
            case LIGHT_RING -> {
                WAVES.add(new Wave(c, p.strength(), 1.6F, false, 22));
                addShake(near(dist, 12) * 0.15F);
            }
            case DARK_WAVE -> {
                WAVES.add(new Wave(c, p.strength(), 9, true, 60));
                flash(0x1B0B2E, 0.55F, 0.015F);
                addShake(0.5F);
            }
            case HURT -> {
                flash(0x4A0A1E, 0.6F, 0.025F);
                addShake(0.4F + near(dist, 64));
            }
            case HUSH -> Soundscape.hush((int) (p.strength() * 20));
            case WALL_STIR -> WallStir.add(p.pos(), p.strength());
            case CHARGE -> IgnitionFx.begin(p.pos(), p.strength());
            case FRIGHT -> FrightFx.begin((int) p.strength());
            case WARN -> FrightFx.warn((int) p.strength());
            case CALM -> FrightFx.calm(p.strength());
            case RUMBLE -> addShake(p.strength() * near(dist, 32));
        }
    }

    private static float near(double dist, double range) {
        return (float) Mth.clamp(1 - dist / range, 0, 1);
    }

    private static void addShake(float s) {
        shake = Math.min(1.6F, shake + s);
    }

    /** Shakes at least this much. */
    static void tremble(float s) {
        shake = Math.max(shake, s);
    }

    private static void flash(int rgb, float strength, float fade) {
        flashColor = rgb;
        flash = strength;
        flashFade = fade;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            WAVES.clear();
            FrightFx.stop();
            shake = flash = cold = coldO = danger = dangerO = 0;
            return;
        }
        if (mc.isPaused()) return;
        FrightFx.tick();
        shake *= 0.9F;
        flash = Math.max(0, flash - flashFade);
        for (Wave w : WAVES) w.age++;
        WAVES.removeIf(w -> w.age > w.life);
        boolean core = ClientState.hasCore && mc.level.dimension() == Level.OVERWORLD;
        double edge = WorldRenderer.edgeDistance();
        coldO = cold;
        dangerO = danger;
        cold += ((core ? (float) Mth.clamp((2 - edge) / 10, 0, 1) : 0) - cold) * 0.05F;
        int ev = Soundscape.now.event();
        float want = !core ? 0 : ev == AmbiencePacket.SIEGE || ev == AmbiencePacket.CITADEL ? 0.7F : ev != AmbiencePacket.NONE ? 0.45F : 0;
        want = Math.max(want, core ? Math.max(0, Soundscape.now.tension() - 60) / 60F : 0);
        danger += (want - danger) * 0.03F;
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        float s = shake * (float) (double) ClientConfig.SCREEN_SHAKE.get();
        if (s < 0.01F) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = (float) (mc.level.getGameTime() % 10000 + e.getPartialTick());
        e.setPitch(e.getPitch() + Mth.sin(t * 2.3F) * s * 0.9F);
        e.setYaw(e.getYaw() + Mth.sin(t * 1.9F + 1) * s * 0.8F);
        e.setRoll(e.getRoll() + Mth.sin(t * 1.5F + 2) * s * 1.1F);
    }

    /** Drawn under the HUD text: tint, vignette, flash. */
    public static void draw(GuiGraphics g, float pt, int w, int h) {
        float k = (float) (double) ClientConfig.SCREEN_TINT.get();
        if (k > 0) tint(g, pt, w, h, k);
        FrightFx.draw(g, pt, w, h);
        Waking.draw(g, pt, w, h);
        Cinema.draw(g, pt, w, h);
    }

    private static void tint(GuiGraphics g, float pt, int w, int h, float k) {
        float dim = Math.max(IgnitionFx.dim(pt), Cinema.dim(pt)) * k;
        if (dim > 0.01F) {
            g.fill(0, 0, w, h, argb(dim * 0.5F, 0x05030A));
            vignette(g, w, h, dim, 0x030206);
        }
        float c = Mth.lerp(pt, coldO, cold) * k;
        if (c > 0.01F) {
            g.fill(0, 0, w, h, argb(c * 0.13F, 0x0C1230));
            vignette(g, w, h, c * 0.45F, 0x05040C);
        }
        float d = Mth.lerp(pt, dangerO, danger) * k;
        if (d > 0.01F) {
            long t = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() % 100000;
            vignette(g, w, h, d * (0.42F + 0.10F * Mth.sin((t + pt) * 0.09F)), 0x24082E);
        }
        float f = Math.max(0, flash - flashFade * pt) * k;
        if (f > 0.01F) {
            g.fill(0, 0, w, h, argb(f * 0.6F, flashColor));
            vignette(g, w, h, f, flashColor);
        }
    }

    private static void vignette(GuiGraphics g, int w, int h, float a, int rgb) {
        int edge = argb(a, rgb), none = rgb & 0xFFFFFF;
        int band = h / 3;
        g.fillGradient(0, 0, w, band, edge, none);
        g.fillGradient(0, h - band, w, h, none, edge);
        // GuiGraphics only has vertical gradients, so the sides are drawn in strips.
        int side = w / 5, strips = 24;
        for (int i = 0; i < strips; i++) {
            float k = 1 - (i + 0.5F) / strips;
            int col = argb(a * k * k * 0.8F, rgb);
            int x0 = side * i / strips, x1 = side * (i + 1) / strips;
            g.fill(x0, 0, x1, h, col);
            g.fill(w - x1, 0, w - x0, h, col);
        }
    }

    private static int argb(float a, int rgb) {
        return Mth.clamp((int) (a * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private ScreenFx() {}
}
