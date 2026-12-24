package com.snowikss.fadedworld.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The bars at the top of the screen in a frame of this world. The words stand under the bar: what is happening on the first line,
 * what to do about it and how long is left on the second (everything after the first " · " of the name).
 */
final class EventBars {
    private record Bar(LerpingBossEvent event, int y) {}

    /** The bars of this frame: noted where the game would draw them, painted by {@link FightOverlay}, above the fight panels. */
    private static final List<Bar> BARS = new ArrayList<>();

    static void note(CustomizeGuiOverlayEvent.BossEventProgress e) {
        int y = e.getY() - 9, height = height(e.getBossEvent());
        if (BARS.size() < 8) BARS.add(new Bar(e.getBossEvent(), y));
        e.setCanceled(true);
        e.setIncrement(height + 4);
        FightOverlay.noteBossBar(y + height);
    }

    private static int height(LerpingBossEvent bar) {
        return bar.getName().getString().contains(" · ") ? 36 : 25;
    }

    static void draw(GuiGraphics g, Font font, int screen) {
        for (Bar b : BARS) {
            String name = b.event.getName().getString();
            int cut = name.indexOf(" · ");
            String what = cut < 0 ? name : name.substring(0, cut), todo = cut < 0 ? "" : name.substring(cut + 3);
            int w = Math.max(182, Math.max(font.width(what), font.width(todo))) + 14, x = screen / 2 - w / 2, y = b.y;
            // on a narrow screen it steps aside from the panel of the Core
            if (HudOverlay.bottom > 0 && x < HUD_RIGHT) x = Math.max(x, Math.min(HUD_RIGHT, screen - w - 2));
            int middle = x + w / 2;
            int color = switch (b.event.getColor()) {
                case RED -> 0xFFC8402E;
                case PURPLE, BLUE -> UiTheme.VIOLET;
                default -> UiTheme.GOLD;
            };
            UiTheme.panel(g, x, y, w, height(b.event));
            UiTheme.bar(g, x + 7, y + 5, w - 14, 5, b.event.getProgress(), color);
            g.drawString(font, what, middle - font.width(what) / 2, y + 13, UiTheme.GOLD, true);
            g.drawString(font, todo, middle - font.width(todo) / 2, y + 24, UiTheme.ASH, true);
        }
        BARS.clear();
    }

    private static final int HUD_RIGHT = 178;

    private EventBars() {}
}
