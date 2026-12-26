package com.snowikss.fadedworld.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Chests, barrels, shulker boxes: the box on top with take all / quick stack / sort, the Bag and Belt under it. */
@OnlyIn(Dist.CLIENT)
public class FadedChestScreen<T extends AbstractContainerMenu> extends FadedContainerScreen<T> {
    private int rows, boxBottom, bagTop;

    public FadedChestScreen(T menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    /** The scout's pack has the menu of a shulker box; its name tells them apart, a renamed box closes with the key too and that is fine. */
    public boolean isPack() {
        return menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu && getTitle().getString().equals(Component.translatable("item.fadedworld.pack").getString());
    }

    @Override
    protected void layout() {
        int box = 0;
        for (Slot s : menu.slots) if (!(s.container instanceof Inventory)) box++;
        rows = Math.max(1, (box + 8) / 9);
        pitch = rows > 3 ? 18 : 20;
        int gx = 68, w = gx + 8 * pitch + 16 + 10;
        imageWidth = w;
        int gy = 34;
        boxBottom = Math.max(gy + (rows - 1) * pitch + 16 + 7, 88);
        panels.add(new Panel(0, 8, w, boxBottom - 8, getTitle().getString()));
        int k = 0;
        for (Slot s : menu.slots) {
            if (s.container instanceof Inventory) continue;
            SlotMover.place(s, gx + k % 9 * pitch, gy + k / 9 * pitch);
            k++;
        }
        bagTop = boxBottom + 12;
        imageHeight = bagPanel(bagTop, w, gx);
        searchX = gx - 1;
        searchY = 16;
        searchW = 8 * pitch + 18;
    }

    @Override
    protected void init() {
        super.init();
        button(8, 34, 52, "Взять всё", () -> send("takeall", 0));
        button(8, 51, 52, "Сложить", () -> send("deposit", 0));
        button(8, 68, 52, "Сорт.", () -> send("sortbox", 0));
        button(8, bagTop + 12, 52, "Сорт.", () -> send("sortbag", 0));
    }

    @Override
    protected void drawDecor(GuiGraphics g, int mx, int my) {
        arrowUp(g, leftPos + imageWidth / 2, topPos + boxBottom + 2);
    }
}
