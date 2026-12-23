package com.snowikss.fadedworld.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

/**
 * The bars at the top of the screen in a frame of this world. The words stand under the bar: what is happening on the first line,
 * what to do about it and how long is left on the second (everything after the first " · " of the name).
 */
final class EventBars {
    static void draw(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent bar = e.getBossEvent();
        String name = bar.getName().getString();
        int cut = name.indexOf(" · ");
        String what = cut < 0 ? name : name.substring(0, cut), todo = cut < 0 ? "" : name.substring(cut + 3);
        Font font = Minecraft.getInstance().font;
        GuiGraphics g = e.getGuiGraphics();
        int height = todo.isEmpty() ? 25 : 36, middle = g.guiWidth() / 2;
        int w = Math.max(182, Math.max(font.width(what), font.width(todo))) + 14, x = middle - w / 2, y = e.getY() - 9;
        int color = switch (bar.getColor()) {
            case RED -> 0xFFC8402E;
            case PURPLE, BLUE -> UiTheme.VIOLET;
            default -> UiTheme.GOLD;
        };
        UiTheme.panel(g, x, y, w, height);
        UiTheme.bar(g, x + 7, y + 5, w - 14, 5, bar.getProgress(), color);
        g.drawString(font, what, middle - font.width(what) / 2, y + 13, UiTheme.GOLD, true);
        g.drawString(font, todo, middle - font.width(todo) / 2, y + 24, UiTheme.ASH, true);
        e.setCanceled(true);
        e.setIncrement(height + 4);
        FightOverlay.noteBossBar(y + height);
    }

    private EventBars() {}
}
