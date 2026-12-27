package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.ClientConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Before the very first game: there will be scary things. Opens by itself once, later from the corner of the main menu. */
@OnlyIn(Dist.CLIENT)
public class ScareWarning extends Screen {
    private static final int W = 330, H = 178;
    private static final String[] WORDS = {
            "В этой сборке есть внезапные испуги, громкие резкие звуки, страшные мобы, темнота и мерцающий свет.",
            "Если тебе такое нельзя или не хочется, испуги можно смягчить: лицо на весь экран не появится, а звук станет тихим. Сами враги останутся.",
            "Передумать можно в любой момент: надпись «О страшном» в углу главного меню."};
    /** The tests open their screens themselves. */
    private static final boolean SKIP = System.getProperty("fadedworld.shots") != null || System.getProperty("fadedworld.scare") != null;
    private final Screen back;
    private int age;

    public ScareWarning(Screen back) {
        super(Component.literal("Осторожно, будет страшно"));
        this.back = back;
    }

    static boolean due() {
        return !SKIP && !ClientConfig.WARNED.get();
    }

    @Override
    protected void init() {
        int w = Math.min(W, width - 8), y = (height + H) / 2 - 30, half = (w - 36) / 2;
        addRenderableWidget(new UiTheme.FadedButton((width - w) / 2 + 14, y, half, 18, Component.literal("Играть как есть"), b -> choose(false)));
        addRenderableWidget(new UiTheme.FadedButton((width + w) / 2 - 14 - half, y, half, 18, Component.literal("Смягчить испуги"), b -> choose(true)));
    }

    private void choose(boolean soft) {
        ClientConfig.SOFT_SCARES.set(soft);
        onClose();
    }

    @Override
    public void onClose() {
        ClientConfig.WARNED.set(true);
        minecraft.setScreen(back);
    }

    @Override
    public void tick() {
        age++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (minecraft.level != null || !FadedTitleScreen.backdrop(g, width, height, 0xB0080510)) g.fill(0, 0, width, height, 0xE0080510);
        int w = Math.min(W, width - 8), x = (width - w) / 2, y = (height - H) / 2;
        UiTheme.panel(g, x, y, w, H);
        // two eyes that open and close over the title
        float open = Mth.clamp(Mth.sin((age + pt) * 0.05F) * 3 + 2.4F, 0, 1);
        for (int side = -1; side <= 1; side += 2) {
            UiTheme.glow(g, width / 2 + side * 11, y + 16, 9, 0xFF8A38, 0.7F * open);
            int tall = Math.round(3 * open);
            if (tall > 0) g.fill(width / 2 + side * 11 - 2, y + 16 - tall, width / 2 + side * 11 + 2, y + 16 + tall, 0xFFFFD27A);
        }
        g.drawCenteredString(font, title, width / 2, y + 30, 0xFFFFD27A);
        int ty = y + 46;
        for (int i = 0; i < WORDS.length; i++) {
            for (FormattedCharSequence l : font.split(Component.literal(WORDS[i]), w - 28)) {
                g.drawString(font, l, x + 14, ty, i == 2 ? UiTheme.ASH_DIM : UiTheme.ASH, false);
                ty += 10;
            }
            ty += 4;
        }
        super.render(g, mx, my, pt);
    }
}
