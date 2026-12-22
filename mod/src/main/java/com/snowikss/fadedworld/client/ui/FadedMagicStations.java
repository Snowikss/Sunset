package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Optional;

/** Stations with their own controls: anvil (name field), enchanting table (three offers), stonecutter (recipe grid), beacon (powers). */
@OnlyIn(Dist.CLIENT)
public final class FadedMagicStations {

    public static class Anvil extends FadedStationScreen<AnvilMenu> {
        private EditBox name;
        private ItemStack lastFirst = ItemStack.EMPTY;

        public Anvil(AnvilMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 40, 48);
            place(1, 92, 48);
            result(2, 196, 48);
        }

        @Override
        protected void init() {
            super.init();
            name = new EditBox(font, leftPos + 44, topPos + 25, 168, 9, Component.literal("Имя"));
            name.setBordered(false);
            name.setMaxLength(50);
            name.setTextColor(UiTheme.ASH);
            name.setResponder(this::onName);
            ItemStack first = menu.getSlot(0).getItem();
            lastFirst = first.copy();
            name.setValue(first.isEmpty() ? "" : first.getHoverName().getString());
            name.setEditable(!first.isEmpty());
            addRenderableWidget(name);
        }

        private void onName(String s) {
            Slot slot = menu.getSlot(0);
            if (!slot.hasItem()) return;
            String v = s;
            if (!slot.getItem().hasCustomHoverName() && v.equals(slot.getItem().getHoverName().getString())) v = "";
            if (menu.setItemName(v)) minecraft.player.connection.send(new ServerboundRenameItemPacket(v));
        }

        @Override
        protected void containerTick() {
            super.containerTick();
            ItemStack first = menu.getSlot(0).getItem();
            if (!ItemStack.matches(first, lastFirst)) {
                lastFirst = first.copy();
                name.setValue(first.isEmpty() ? "" : first.getHoverName().getString());
                name.setEditable(!first.isEmpty());
            }
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            int x = leftPos, y = topPos;
            roundRect(g, x + 40, y + 22, 176, 14, name != null && name.isFocused() ? UiTheme.GOLD_DIM : RIM, HOLE);
            g.drawCenteredString(font, "+", x + 74, y + 52, UiTheme.GOLD_DIM);
            emberLine(g, x + 120, x + 184, y + 55, menu.getSlot(2).hasItem() ? 1 : 0);
            resultGlow(g, 2, 196, 48);
            int cost = menu.getCost();
            if (cost > 0) {
                boolean creative = minecraft.player.getAbilities().instabuild;
                String t;
                int col;
                if (cost >= 40 && !creative) {
                    t = "Слишком дорого";
                    col = 0xFFE06050;
                } else {
                    t = "Цена: " + cost + " ур. опыта";
                    col = creative || minecraft.player.experienceLevel >= cost ? 0xFF90E070 : 0xFFE06050;
                }
                g.drawCenteredString(font, t, x + W / 2, y + 78, col);
            }
        }
    }

    public static class Enchanting extends FadedStationScreen<EnchantmentMenu> {
        public Enchanting(EnchantmentMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 24, 28);
            roundSlot(1, 24, 60);
        }

        private int rowY(int k) {
            return topPos + 20 + k * 23;
        }

        private int rowAt(double mx, double my) {
            for (int k = 0; k < 3; k++) {
                if (mx >= leftPos + 56 && mx < leftPos + W - 8 && my >= rowY(k) && my < rowY(k) + 20) return k;
            }
            return -1;
        }

        private boolean available(int k) {
            int cost = menu.costs[k];
            if (cost <= 0) return false;
            var p = minecraft.player;
            return p.getAbilities().instabuild || (menu.getGoldCount() >= k + 1 && p.experienceLevel >= cost);
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            int x = leftPos;
            label(g, "лазурит", 32, 80);
            int hover = rowAt(mx, my);
            for (int k = 0; k < 3; k++) {
                int y = rowY(k), cost = menu.costs[k];
                boolean ok = available(k);
                int rim = ok && hover == k ? UiTheme.GOLD : ok ? UiTheme.GOLD_DIM : RIM;
                roundRect(g, x + 56, y, W - 64, 20, rim, ok && hover == k ? 0xFF2E2016 : HOLE);
                if (cost <= 0) continue;
                // Lapis cost as small blue gems, level cost on the right.
                for (int i = 0; i <= k; i++) UiTheme.disc(g, x + 64 + i * 6, y + 10, 2, ok ? 0xFF4A7AE0 : 0xFF3A3A50);
                Enchantment e = Enchantment.byId(menu.enchantClue[k]);
                String clue = e == null ? "…" : e.getFullname(menu.levelClue[k]).getString() + " …?";
                String lv = cost + " ур.";
                g.drawString(font, font.plainSubstrByWidth(clue, W - 120 - font.width(lv)), x + 84, y + 6, ok ? UiTheme.ASH : 0xFF6E6458, false);
                g.drawString(font, lv, x + W - 14 - font.width(lv), y + 6, ok ? 0xFF90E070 : 0xFF7A5050, false);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            int k = rowAt(mx, my);
            if (k >= 0 && available(k) && menu.clickMenuButton(minecraft.player, k)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, k);
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }
    }

    public static class Stonecutter extends FadedStationScreen<StonecutterMenu> {
        private static final int COLS = 8, ROWS = 3, GX = 54, GY = 22;
        private int scroll;

        public Stonecutter(StonecutterMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            place(0, 24, 44);
            result(1, 216, 44);
        }

        private int indexAt(double mx, double my) {
            int cx = (int) Math.floor((mx - leftPos - GX) / 18), cy = (int) Math.floor((my - topPos - GY) / 18);
            if (mx < leftPos + GX || my < topPos + GY || cx >= COLS || cy >= ROWS) return -1;
            int i = (scroll + cy) * COLS + cx;
            return i < menu.getNumRecipes() ? i : -1;
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            int x = leftPos, y = topPos;
            List<StonecutterRecipe> recipes = menu.getRecipes();
            int hover = indexAt(mx, my);
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int i = (scroll + r) * COLS + c;
                    int sx = x + GX + c * 18, sy = y + GY + r * 18;
                    boolean has = i < recipes.size();
                    socket(g, sx, sy, false, has && (i == menu.getSelectedRecipeIndex() || i == hover));
                    if (has) g.renderItem(recipes.get(i).getResultItem(minecraft.level.registryAccess()), sx + 1, sy + 1);
                }
            }
            int pages = Math.max(0, (recipes.size() + COLS - 1) / COLS - ROWS);
            if (pages > 0) {
                g.fill(x + GX + COLS * 18 + 3, y + GY, x + GX + COLS * 18 + 5, y + GY + ROWS * 18, 0xFF2A2026);
                int ty = y + GY + Math.round((ROWS * 18 - 10) * scroll / (float) pages);
                g.fill(x + GX + COLS * 18 + 2, ty, x + GX + COLS * 18 + 6, ty + 10, UiTheme.GOLD_DIM);
            }
            if (!menu.hasInputItem()) label(g, "положи камень слева", 126, 80);
            resultGlow(g, 1, 216, 44);
        }

        @Override
        protected void renderExtraTooltips(GuiGraphics g, int mx, int my) {
            int i = indexAt(mx, my);
            if (i >= 0 && menu.getCarried().isEmpty()) {
                g.renderTooltip(font, menu.getRecipes().get(i).getResultItem(minecraft.level.registryAccess()), mx, my);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            int i = indexAt(mx, my);
            if (i >= 0 && menu.clickMenuButton(minecraft.player, i)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            int pages = Math.max(0, (menu.getNumRecipes() + COLS - 1) / COLS - ROWS);
            scroll = Math.max(0, Math.min(pages, scroll - (int) Math.signum(delta)));
            return true;
        }
    }

    public static class Beacon extends FadedStationScreen<BeaconMenu> {
        private MobEffect primary, secondary;
        private UiTheme.FadedButton confirm;

        public Beacon(BeaconMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        protected void placeTop() {
            result(0, 214, 60);
        }

        @Override
        protected void init() {
            super.init();
            primary = menu.getPrimaryEffect();
            secondary = menu.getSecondaryEffect();
            confirm = button(170, 26, 76, "Зажечь", () -> {
                minecraft.getConnection().send(new ServerboundSetBeaconPacket(Optional.ofNullable(primary), Optional.ofNullable(secondary)));
                minecraft.player.closeContainer();
            });
        }

        @Override
        protected void containerTick() {
            super.containerTick();
            if (confirm != null) confirm.active = menu.hasPayment() && primary != null;
        }

        /** Options: [tier][i] -> effect; tier 3 = secondary (regeneration or the primary at level II). */
        private MobEffect[] options(int tier) {
            if (tier < 3) return BeaconBlockEntity.BEACON_EFFECTS[tier];
            return primary == null ? new MobEffect[]{BeaconBlockEntity.BEACON_EFFECTS[3][0]} : new MobEffect[]{BeaconBlockEntity.BEACON_EFFECTS[3][0], primary};
        }

        private int[] iconPos(int tier, int i) {
            return new int[]{leftPos + 14 + i * 24 + (tier == 3 ? 0 : 0), topPos + 20 + tier * 18};
        }

        private boolean unlocked(int tier) {
            return menu.getLevels() > tier;
        }

        @Override
        protected void drawDecor(GuiGraphics g, int mx, int my) {
            String[] names = {"I", "II", "III", "IV"};
            for (int tier = 0; tier < 4; tier++) {
                MobEffect[] opts = options(tier);
                g.drawString(font, names[tier], leftPos + 64, topPos + 24 + tier * 18, unlocked(tier) ? UiTheme.GOLD : 0xFF4A4038, false);
                for (int i = 0; i < opts.length; i++) {
                    int[] p = iconPos(tier, i);
                    MobEffect e = opts[i];
                    boolean sel = tier < 3 ? e == primary : e == secondary;
                    boolean hov = mx >= p[0] && mx < p[0] + 18 && my >= p[1] && my < p[1] + 18;
                    socket(g, p[0], p[1], false, sel || (hov && unlocked(tier)));
                    g.blit(p[0] + 1, p[1] + 1, 0, 16, 16, minecraft.getMobEffectTextures().get(e));
                    if (!unlocked(tier)) g.fill(p[0] + 1, p[1] + 1, p[0] + 17, p[1] + 17, 0xB0100C14);
                    if (tier == 3 && e == primary) g.drawString(font, "II", p[0] + 11, p[1] + 10, 0xFFFFFFFF, true);
                }
            }
            label(g, "плата: слиток/самоцвет", 190, 84);
            label(g, "ступени: " + menu.getLevels(), 208, 46);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            for (int tier = 0; tier < 4; tier++) {
                if (!unlocked(tier)) continue;
                MobEffect[] opts = options(tier);
                for (int i = 0; i < opts.length; i++) {
                    int[] p = iconPos(tier, i);
                    if (mx >= p[0] && mx < p[0] + 18 && my >= p[1] && my < p[1] + 18) {
                        if (tier < 3) {
                            primary = opts[i];
                            if (secondary != null && secondary != BeaconBlockEntity.BEACON_EFFECTS[3][0]) secondary = null;
                        } else {
                            secondary = opts[i];
                        }
                        return true;
                    }
                }
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        protected void renderExtraTooltips(GuiGraphics g, int mx, int my) {
            for (int tier = 0; tier < 4; tier++) {
                MobEffect[] opts = options(tier);
                for (int i = 0; i < opts.length; i++) {
                    int[] p = iconPos(tier, i);
                    if (mx >= p[0] && mx < p[0] + 18 && my >= p[1] && my < p[1] + 18) {
                        Component n = opts[i].getDisplayName();
                        if (tier == 3 && opts[i] == primary) n = Component.literal(n.getString() + " II");
                        g.renderTooltip(font, n, mx, my);
                    }
                }
            }
        }
    }

    private FadedMagicStations() {}
}
