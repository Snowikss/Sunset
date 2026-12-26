package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** After a fright: black before the eyes for a moment, then a narrow view that opens in time with the heart, while the chest heaves. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class FrightFx {
    /** Seconds of each breath, as in tools/audio/effects.py (pant). */
    private static final float[] BREATHS = {.72F, .76F, .84F, .96F, 1.14F, 1.4F, 1.7F};
    private static final int BLACK_IN = 8, BLACK = 7, LIFE = 165;
    private static int age = -1;

    static void begin() {
        age = 0;
    }

    static void stop() {
        age = -1;
    }

    static void tick() {
        if (age >= 0 && ++age > LIFE) age = -1;
    }

    /** 0 at the start of a breath, 1 when the lungs are full. */
    private static float chest(float t) {
        t = t / 20 - 0.05F;
        for (float d : BREATHS) {
            if (t < d) return t < 0 ? 0 : t < d * 0.4F ? Mth.sin(t / (d * 0.4F) * Mth.HALF_PI) : 0.5F + 0.5F * Mth.cos((t - d * 0.4F) / (d * 0.6F) * Mth.PI);
            t -= d;
        }
        return 0;
    }

    static void draw(GuiGraphics g, float pt, int w, int h) {
        if (age < 0) return;
        float k = (float) (double) ClientConfig.SCREEN_TINT.get(), t = age + pt;
        float black = t < BLACK_IN ? t / BLACK_IN : t < BLACK_IN + BLACK ? 1 : Math.max(0, 1 - (t - BLACK_IN - BLACK) / 14);
        float rest = t < BLACK_IN ? 0 : Math.max(0, 1 - (t - BLACK_IN) / (LIFE - BLACK_IN));
        float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 0.52F)), 3);
        if (rest > 0) tunnel(g, w, h, Math.min(1, rest * 1.3F) * k, rest * (0.80F + 0.20F * beat));
        if (black > 0.01F) g.fill(0, 0, w, h, (int) (250 * black * k) << 24 | 0x020103);
    }

    /** Dark rings from the edge of the screen towards the middle. */
    private static void tunnel(GuiGraphics g, int w, int h, float a, float deep) {
        int bx = (int) (w * 0.42F * deep), by = (int) (h * 0.46F * deep), steps = 40;
        for (int i = 0; i < steps; i++) {
            float q = 1 - (i + 0.5F) / steps;
            int c = (int) (255 * a * q * q * 0.9F) << 24 | 0x030104;
            int x0 = bx * i / steps, x1 = bx * (i + 1) / steps, y0 = by * i / steps, y1 = by * (i + 1) / steps;
            g.fill(x0, y0, w - x0, y1, c);
            g.fill(x0, h - y1, w - x0, h - y0, c);
            g.fill(x0, y1, x1, h - y1, c);
            g.fill(w - x1, y1, w - x0, h - y1, c);
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (age < 0) return;
        float t = age + (float) e.getPartialTick(), s = (1 - t / (LIFE + 1)) * (float) (double) ClientConfig.SCREEN_SHAKE.get();
        e.setPitch(e.getPitch() - chest(t) * 2.6F * s);
        e.setRoll(e.getRoll() + Mth.sin(t * 0.21F) * 0.9F * s);
    }

    private FrightFx() {}
}
