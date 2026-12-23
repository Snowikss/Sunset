package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** A work station: its own panel on top (slots placed by the subclass), the Bag and Belt under it. */
@OnlyIn(Dist.CLIENT)
public abstract class FadedStationScreen<T extends AbstractContainerMenu> extends FadedContainerScreen<T> {
    protected static final int W = 68 + 8 * 20 + 16 + 10;
    protected int topH = 96;

    protected FadedStationScreen(T menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    /** Places the station's own slots (coordinates inside the top panel, which starts at y=8). */
    protected abstract void placeTop();

    @Override
    protected void layout() {
        pitch = 20;
        imageWidth = W;
        placeTop();
        panels.add(0, new Panel(0, 8, W, topH - 8, getTitle().getString()));
        imageHeight = bagPanel(topH + 12, W, 68);
        searchW = 0;
    }

    @Override
    protected void init() {
        super.init();
        button(8, topH + 24, 52, "Сорт.", () -> send("sortbag", 0));
    }

    protected void result(int slot, int x, int y) {
        place(slot, x, y);
        round.add(slot);
        gold.add(slot);
    }

    protected void roundSlot(int slot, int x, int y) {
        place(slot, x, y);
        round.add(slot);
    }

    protected void resultGlow(GuiGraphics g, int slot, int x, int y) {
        if (menu.getSlot(slot).hasItem()) UiTheme.glow(g, leftPos + x + 8, topPos + y + 8, 18, 0xFFB050, 0.8F);
    }

    protected void label(GuiGraphics g, String s, int cx, int y) {
        g.drawCenteredString(font, s, leftPos + cx, topPos + y, 0xFF6E6458);
    }
}
