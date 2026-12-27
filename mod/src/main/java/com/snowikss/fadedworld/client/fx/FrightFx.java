package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.KnockerEntity;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Before a fright: somebody's words in the middle of a darkening screen. After it: black before the eyes for a moment, then a narrow view that opens in time with the heart, while the chest heaves. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class FrightFx {
    /** Seconds of each breath, as in tools/audio/effects.py (pant). */
    private static final float[] BREATHS = {.72F, .76F, .84F, .96F, 1.14F, 1.4F, 1.7F};
    private static final int BLACK_IN = 8, BLACK = 7, LIFE = 165;
    private static int age = -1, scare = -1, way;

    /** The words of each warning, and the tick at which each is said in its recording (sounds/voice/fourth). */
    private static final String[][] WORDS = {
            {"Обернись!", "Сейчас!", "Посмотри на него!"}, {"Не копай.", "Обернись!", "Он за спиной."},
            {"Тихо.", "Он уже рядом.", "Обернись!"}, {"Не слушай стук.", "Обернись!", "Скорее!"}};
    private static final int[][] SAID = {{0, 23, 46}, {0, 23, 46}, {0, 23, 46}, {0, 26, 49}};
    private static int warnAge = -1, words;
    private static float gone, goneO, going;

    static void warn(int which) {
        words = Math.floorMod(which, WORDS.length);
        warnAge = 0;
        gone = goneO = going = 0;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(FadedWorld.id("voice.fourth" + (words + 1)), SoundSource.VOICE, 1, 1,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    static void calm(float speed) {
        going = 0.07F * speed;
    }

    /** Everything falls silent for a moment, then the face, then black, then one catches one's breath. */
    static void begin(int how) {
        way = how;
        scare = 0;
        warnAge = -1;
        Minecraft.getInstance().getSoundManager().pause();
    }

    /** For tests and the film: the face is on the screen. */
    public static boolean faced() {
        return scare >= KnockerEntity.HIT && scare < KnockerEntity.HIT + ScareFace.LASTS;
    }

    static void stop() {
        if (scare >= 0) Minecraft.getInstance().getSoundManager().resume();
        age = warnAge = scare = -1;
    }

    static void tick() {
        if (scare >= 0) {
            scare++;
            var sounds = Minecraft.getInstance().getSoundManager();
            if (scare == KnockerEntity.HIT) sounds.play(new SimpleSoundInstance(ModSounds.KNOCKER_FACE.get().getLocation(), SoundSource.HOSTILE, ClientConfig.SOFT_SCARES.get() ? 0.15F : 1, 1,
                    SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
            if (scare == KnockerEntity.BREATHE) {
                sounds.resume();
                scare = -1;
                age = 0;
            }
        }
        if (age >= 0 && ++age > LIFE) age = -1;
        if (warnAge < 0) return;
        if (++warnAge > KnockerEntity.WARNING + 60) going = 0.07F;       // whatever became of it
        goneO = gone;
        gone += going;
        if (goneO >= 1) warnAge = -1;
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
        if (warnAge >= 0) warning(g, pt, w, h);
        if (scare >= 0 || age < 0) return;
        float k = (float) (double) ClientConfig.SCREEN_TINT.get(), t = age + pt;
        float black = t < BLACK_IN + BLACK ? 1 : Math.max(0, 1 - (t - BLACK_IN - BLACK) / 14);
        float rest = t < BLACK_IN ? 0 : Math.max(0, 1 - (t - BLACK_IN) / (LIFE - BLACK_IN));
        float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 0.52F)), 3);
        if (rest > 0) tunnel(g, w, h, Math.min(1, rest * 1.3F) * k, rest * (0.80F + 0.20F * beat));
        if (black > 0.01F) g.fill(0, 0, w, h, (int) (255 * black) << 24 | 0x020103);
    }

    /** Over everything, the hearts and the hotbar too. */
    @SubscribeEvent
    public static void face(RenderGuiEvent.Post e) {
        float s = scare + e.getPartialTick() - KnockerEntity.HIT;
        if (scare < 0 || s < 0) return;
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        var pose = e.getGuiGraphics().pose();
        pose.pushPose();
        pose.translate(0, 0, 800);          // the things in the hotbar stand in front of everything flat
        if (s < ScareFace.LASTS && !ClientConfig.SOFT_SCARES.get()) ScareFace.draw(e.getGuiGraphics(), s, way, (float) (double) ClientConfig.SCREEN_TINT.get(), w, h);
        else e.getGuiGraphics().fill(0, 0, w, h, 0xFF000000);
        pose.popPose();
    }

    private static void warning(GuiGraphics g, float pt, int w, int h) {
        float k = (float) (double) ClientConfig.SCREEN_TINT.get(), t = warnAge + pt, left = Mth.clamp(1 - Mth.lerp(pt, goneO, gone), 0, 1);
        float dark = Mth.clamp(t / KnockerEntity.WARNING, 0, 1) * left;
        tunnel(g, w, h, Math.min(1, dark * 1.4F) * k, 0.45F + 0.55F * dark);
        g.fill(0, 0, w, h, (int) (190 * dark * dark * k) << 24 | 0x020103);
        // The words stay even with the dark turned off: somebody may play without sound.
        int[] said = SAID[words];
        int i = t >= said[2] ? 2 : t >= said[1] ? 1 : 0;
        float since = t - said[i], a = Mth.clamp(since / 3, 0, 1) * left * (i == 2 ? Mth.clamp((KnockerEntity.WARNING - t) / 12, 0, 1) : 1);
        if (since < 0 || a < 0.04F) return;
        Font font = Minecraft.getInstance().font;
        String s = WORDS[words][i].toUpperCase(java.util.Locale.ROOT);
        float big = 3 + 0.5F * Math.max(0, 1 - since / 5);
        g.pose().pushPose();
        g.pose().translate(w / 2F + Mth.sin(t * 2.7F) * 0.5F, h * 0.30F + Mth.sin(t * 3.4F + 1) * 0.5F, 0);
        g.pose().scale(big, big, 1);
        int x = -font.width(s) / 2;
        g.drawString(font, s, x, -4, (int) (255 * a) << 24 | 0xEFE6D8, true);
        g.pose().popPose();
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
