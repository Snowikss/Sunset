package com.snowikss.fadedworld.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** World loading and connecting screens: our sky behind the vanilla text, a breathing Core and a hint of the day. */
@OnlyIn(Dist.CLIENT)
public final class LoadingDecor {
    private static final String[] HINTS = {
            "Ядро помнит, кто его кормил.",
            "Фонарь Света выжигает Тьму, пока горит.",
            "Не ходите во Тьму поодиночке. Или ходите, но слушайте шёпот внимательнее.",
            "Машины не спят. Сундук рядом с ними тоже.",
            "Книга Хранителя открывается клавишей J.",
            "Древо Лучей открывается клавишей K.",
            "Ранец на спине открывается клавишей X. Снаряжение в нём не искажается.",
            "Упавшего напарника можно поднять, если присесть рядом.",
            "Ночью не каждый огонь во Тьме тёплый.",
            "Тьма учится. Меняйте привычки.",
    };
    private static int hint = -1;

    public static boolean decorates(Screen s) {
        return s instanceof ReceivingLevelScreen || s instanceof LevelLoadingScreen || s instanceof ConnectScreen
                || s instanceof GenericDirtMessageScreen || s instanceof ProgressScreen;
    }

    /** Drawn before the screen: replaces the dirt with our sky. */
    public static void background(GuiGraphics g, Screen s) {
        int w = s.width, h = s.height;
        if (FadedTitleScreen.backdrop(g, w, h, 0x9C080510)) return;
        g.fillGradient(0, 0, w, h, 0xFF050308, 0xFF1C1022);
    }

    /** Drawn after the screen: a breathing Core above the text and the hint line at the bottom. */
    public static void foreground(GuiGraphics g, Screen s) {
        int w = s.width, h = s.height;
        float time = (System.currentTimeMillis() % 100000L) / 1000F;
        float breath = 0.7F + 0.3F * Mth.sin(time * 1.6F);
        int cx = w / 2, cy = h / 2 - 50;
        if (FadedTitleScreen.isBroken()) { // the valley has its own sun
            UiTheme.glow(g, cx, cy, 46, 0xFF9A40, breath);
            UiTheme.disc(g, cx, cy, 7, 0xFF8A3A14);
            UiTheme.disc(g, cx - 2, cy - 2, 3, (int) (0xB0 * breath) << 24 | 0xFFD090);
        }
        if (hint < 0) hint = (int) (Math.random() * HINTS.length);
        var font = Minecraft.getInstance().font;
        g.drawCenteredString(font, HINTS[hint], s.width / 2, s.height - 30, 0xFFB8A88C);
    }

    public static void reset() {
        hint = -1;
    }

    private LoadingDecor() {}
}
