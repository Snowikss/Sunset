package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Stations that are only slots and a bit of art: brewing stand, grindstone, smithing table, cartography table. */
@OnlyIn(Dist.CLIENT)
public final class FadedSimpleStations {

    public static class Brewing extends FadedStationScreen<BrewingStandMenu> {
        public Brewing(BrewingStandMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            roundSlot(0, 98, 64);
            roundSlot(1, 122, 70);
            roundSlot(2, 146, 64);
            place(3, 122, 22);
            roundSlot(4, 50, 22);
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            int x = leftPos, y = topPos;
            int ticks = menu.getBrewingTicks();
            float brew = ticks > 0 ? 1 - ticks / 400F : 0;
            // Drops falling from the ingredient to the bottles.
            g.fill(x + 129, y + 41, x + 131, y + 62, 0xFF2A2026);
            int lit = Math.round(21 * brew);
            if (lit > 0) g.fill(x + 129, y + 41, x + 131, y + 41 + lit, 0xFFC090F0);
            if (ticks > 0) UiTheme.glow(g, x + 130, y + 78, 22, 0x9060E0, 0.6F);
            // Blaze fuel, 20 charges.
            UiTheme.bar(g, x + 40, y + 44, 36, 5, menu.getFuel() / 20F, 0xFFE0903A);
            label(g, "огонь", 58, 52);
        }
    }

    public static class Grindstone extends FadedStationScreen<GrindstoneMenu> {
        public Grindstone(GrindstoneMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 70, 26);
            place(1, 70, 64);
            result(2, 184, 45);
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            emberLine(g, leftPos + 100, leftPos + 172, topPos + 52, menu.getSlot(2).hasItem() ? 1 : 0);
            resultGlow(g, 2, 184, 45);
            label(g, "снимает чары, возвращает опыт", 136, 86);
        }
    }

    public static class Smithing extends FadedStationScreen<SmithingMenu> {
        public Smithing(SmithingMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 30, 40);
            place(1, 62, 40);
            place(2, 94, 40);
            result(3, 190, 40);
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            emberLine(g, leftPos + 120, leftPos + 178, topPos + 47, menu.getSlot(3).hasItem() ? 1 : 0);
            resultGlow(g, 3, 190, 40);
            label(g, "шаблон", 38, 62);
            label(g, "основа", 70, 72);
            label(g, "добавка", 102, 62);
        }
    }

    public static class Cartography extends FadedStationScreen<CartographyTableMenu> {
        public Cartography(CartographyTableMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 70, 26);
            place(1, 70, 64);
            result(2, 184, 45);
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            emberLine(g, leftPos + 100, leftPos + 172, topPos + 52, menu.getSlot(2).hasItem() ? 1 : 0);
            resultGlow(g, 2, 184, 45);
            label(g, "карта", 78, 16 + 2);
            label(g, "бумага, стекло или карта", 136, 86);
        }
    }

    private FadedSimpleStations() {}
}
