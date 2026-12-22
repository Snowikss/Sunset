package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Crafting table: 3x3 grid, a line of embers, the result in a gold socket; the Bag and Belt under it. */
@OnlyIn(Dist.CLIENT)
public class FadedCraftingScreen extends FadedContainerScreen<CraftingMenu> {
    private int top;

    public FadedCraftingScreen(CraftingMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void layout() {
        pitch = 20;
        int gx = 68, w = gx + 8 * pitch + 16 + 10;
        imageWidth = w;
        top = 96;
        panels.add(new Panel(0, 8, w, top - 8, getTitle().getString()));
        for (int i = 0; i < 9; i++) place(1 + i, 44 + i % 3 * 20, 26 + i / 3 * 20);
        place(0, 194, 46);
        round.add(0);
        gold.add(0);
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
        outlineGrid(g, x + 41, y + 23, 62, 62);
        emberLine(g, x + 112, x + 176, y + 53, menu.getSlot(0).hasItem() ? 1 : 0);
        UiTheme.glow(g, x + 202, y + 54, 18, 0xFFB050, menu.getSlot(0).hasItem() ? 0.9F : 0.3F);
    }

    private static void outlineGrid(GuiGraphics g, int x, int y, int w, int h) {
        roundOutline(g, x, y, w, h, 0xFF4A3622);
    }

}
