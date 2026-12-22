package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Furnace, blast furnace, smoker: ore over a living flame over fuel, embers to a gold result socket; the Bag under it. */
@OnlyIn(Dist.CLIENT)
public class FadedFurnaceScreen<T extends AbstractFurnaceMenu> extends FadedContainerScreen<T> {

    public FadedFurnaceScreen(T menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void layout() {
        pitch = 20;
        int gx = 68, w = gx + 8 * pitch + 16 + 10;
        imageWidth = w;
        int top = 96;
        panels.add(new Panel(0, 8, w, top - 8, getTitle().getString()));
        place(0, 76, 24);
        place(1, 76, 66);
        place(2, 184, 45);
        round.add(1);
        round.add(2);
        gold.add(2);
        imageHeight = bagPanel(top + 12, w, gx);
        searchW = 0;
    }

    @Override
    protected void init() {
        super.init();
        button(8, 120, 52, "Сорт.", () -> send("sortbag", 0));
    }

    @Override
    protected void drawDecor(GuiGraphics g, int mx, int my) {
        int x = leftPos, y = topPos;
        float lit = menu.isLit() ? menu.getLitProgress() / 13F : 0;
        float burn = menu.getBurnProgress() / 24F;
        int fx = x + 84, fy = y + 53;
        // The flame: dark when out, grows with the fuel left.
        if (lit > 0) UiTheme.glow(g, fx, fy, 16, 0xFF7A2A, 0.4F + lit * 0.6F);
        UiTheme.disc(g, fx, fy + 2, 5, lit > 0 ? 0xFFB0401A : 0xFF2A2026);
        UiTheme.disc(g, fx, fy - 1, lit > 0.3F ? 4 : 3, lit > 0 ? 0xFFE07A2A : 0xFF2A2026);
        if (lit > 0.6F) UiTheme.disc(g, fx, fy - 4, 2, 0xFFFFC870);
        if (lit > 0) UiTheme.disc(g, fx, fy + 1, 2, 0xFFFFE6A8);
        g.drawString(font, "плавится", x + 100, y + 28, 0xFF6E6458, false);
        g.drawString(font, "топливо", x + 100, y + 70, 0xFF6E6458, false);
        emberLine(g, x + 108, x + 172, y + 52, burn);
        if (menu.getSlot(2).hasItem()) UiTheme.glow(g, x + 192, y + 53, 18, 0xFFB050, 0.8F);
    }
}
