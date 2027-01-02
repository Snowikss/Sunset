package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The letters of act 1: round and quiet (Nunito, SIL Open Font License, see assets/fadedworld/font). The game does not smooth letters when it makes
 * them smaller, so there is a font for every scale of the interface: one point of the letter is always one point of the window.
 */
@OnlyIn(Dist.CLIENT)
public final class Ink {
    private static final int SCALES = 6, LEAST = 10, MOST = 48;
    private static final Style[] TEXT = new Style[SCALES], BIG = new Style[SCALES], POINTS = new Style[(MOST - LEAST) / 2 + 1];

    static {
        for (int i = 0; i < SCALES; i++) {
            TEXT[i] = Style.EMPTY.withFont(FadedWorld.id("act1_" + (i + 1)));
            BIG[i] = Style.EMPTY.withFont(FadedWorld.id("act1_big_" + (i + 1)));
        }
        for (int i = 0; i < POINTS.length; i++) POINTS[i] = Style.EMPTY.withFont(FadedWorld.id("act1_px" + (LEAST + i * 2)));
    }

    private static int scale() {
        return Mth.clamp((int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()), 1, SCALES) - 1;
    }

    public static Component of(String s) {
        return Component.literal(s).withStyle(TEXT[scale()]);
    }

    public static Component of(Component c) {
        return c.copy().withStyle(TEXT[scale()]);
    }

    /** One and a half times as high: for names. */
    public static Component big(String s) {
        return Component.literal(s).withStyle(BIG[scale()]);
    }

    /** The nearest height that there is, in points of the window. */
    public static int points(float want) {
        return Mth.clamp(Math.round(want / 2) * 2, LEAST, MOST);
    }

    /** As high as this many points of the window; to be drawn where one unit is one point. */
    public static Component points(String s, int points) {
        return Component.literal(s).withStyle(POINTS[(points - LEAST) / 2]);
    }

    private Ink() {}
}
