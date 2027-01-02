package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The letters of act 1: round and a little old (Marmelad, SIL Open Font License, see assets/fadedworld/font). */
@OnlyIn(Dist.CLIENT)
public final class Ink {
    private static final Style TEXT = Style.EMPTY.withFont(FadedWorld.id("act1")), BIG = Style.EMPTY.withFont(FadedWorld.id("act1_big"));

    public static Component of(String s) {
        return Component.literal(s).withStyle(TEXT);
    }

    public static Component of(Component c) {
        return c.copy().withStyle(TEXT);
    }

    /** One and a half times as high: for names. */
    public static Component big(String s) {
        return Component.literal(s).withStyle(BIG);
    }

    private Ink() {}
}
