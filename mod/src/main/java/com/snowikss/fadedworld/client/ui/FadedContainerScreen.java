package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.InvActionPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Base of our container windows: no grey box, separate dark panels with gold title plates,
 * own sockets (square, round, gold), a search field that dims what does not match.
 * Slots of the client copy of the menu are moved to our layout.
 */
@OnlyIn(Dist.CLIENT)
public abstract class FadedContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    public static final int BODY = 0xEE120D12;
    public static final int RIM = 0xFF5A422C;
    public static final int HOLE = 0xFF1A1318;
    public static final int TITLE = 0xFFFFE2A8;

    protected record Panel(int x, int y, int w, int h, String title) {}

    protected final List<Panel> panels = new ArrayList<>();
    protected final Set<Integer> round = new HashSet<>();
    protected final Set<Integer> gold = new HashSet<>();
    protected final Inventory playerInv;
    protected EditBox search;
    protected int searchX, searchY, searchW;
    protected int pitch = 20;

    protected FadedContainerScreen(T menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.playerInv = inv;
    }

    /** Sets imageWidth/imageHeight, panels and slot positions. Called before the screen is centred. */
    protected abstract void layout();

    @Override
    protected void init() {
        panels.clear();
        round.clear();
        gold.clear();
        layout();
        super.init();
        if (searchW > 0) {
            String keep = search != null ? search.getValue() : "";
            search = new EditBox(font, leftPos + searchX + 4, topPos + searchY + 2, searchW - 8, 9, Component.literal("Поиск"));
            search.setBordered(false);
            search.setMaxLength(40);
            search.setTextColor(UiTheme.ASH);
            search.setValue(keep);
            addRenderableWidget(search);
        }
    }

    // ---- layout helpers ----

    protected void place(int slotIndex, int x, int y) {
        if (slotIndex >= 0 && slotIndex < menu.slots.size()) SlotMover.place(menu.slots.get(slotIndex), x, y);
    }

    /** Bag (27 slots) as a 9x3 grid at gx,gy; the belt (hotbar) as a row at bx,by. */
    protected void placeBag(int gx, int gy, int bx, int by) {
        for (Slot s : menu.slots) {
            if (!(s.container instanceof Inventory)) continue;
            int i = s.getContainerSlot();
            if (i >= 9 && i < 36) SlotMover.place(s, gx + (i - 9) % 9 * pitch, gy + (i - 9) / 9 * pitch);
            else if (i < 9) SlotMover.place(s, bx + i * pitch, by);
        }
    }

    /** The Bag panel (title at y, width w): 3 rows from gx, the belt under them. Returns its bottom. */
    protected int bagPanel(int y, int w, int gx) {
        int gy = y + 12, by = gy + 3 * pitch + 4, bottom = by + 18 + 6;
        panels.add(new Panel(0, y, w, bottom - y, "Сумка"));
        placeBag(gx, gy, gx, by);
        return bottom;
    }

    /** A small gold arrow pointing up between two panels, centred at cx. */
    protected void arrowUp(GuiGraphics g, int cx, int y) {
        for (int i = 0; i < 4; i++) g.fill(cx - i, y + i, cx + i + 1, y + i + 1, UiTheme.GOLD);
    }

    protected void send(String action, int arg) {
        Net.CHANNEL.sendToServer(new InvActionPacket(action, menu.containerId, arg));
    }

    protected UiTheme.FadedButton button(int x, int y, int w, String text, Runnable press) {
        var b = new UiTheme.FadedButton(leftPos + x, topPos + y, w, 13, Component.literal(text), btn -> press.run());
        addRenderableWidget(b);
        return b;
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0x40100C14, 0xA0100C14);
        super.render(g, mx, my, pt);
        renderExtraTooltips(g, mx, my);
        renderTooltip(g, mx, my);
    }

    protected void renderExtraTooltips(GuiGraphics g, int mx, int my) {}

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        for (Panel p : panels) panel(g, leftPos + p.x, topPos + p.y, p.w, p.h, p.title);
        if (search != null) {
            int x = leftPos + searchX, y = topPos + searchY;
            roundRect(g, x, y, searchW, 13, search.isFocused() ? UiTheme.GOLD_DIM : RIM, HOLE);
            if (search.getValue().isEmpty() && !search.isFocused()) {
                g.drawString(font, "Поиск…", x + 4, y + 3, 0xFF6E6458, false);
            }
        }
        drawDecor(g, mx, my);
        for (Slot s : menu.slots) {
            if (!s.isActive()) continue;
            int x = leftPos + s.x - 1, y = topPos + s.y - 1;
            boolean sel = s.container instanceof Inventory && s.getContainerSlot() == playerInv.selected && s.getContainerSlot() < 9;
            socket(g, x, y, round.contains(s.index), gold.contains(s.index) || sel);
        }
    }

    /** Extra art under the slots (figures, circles, arrows). */
    protected void drawDecor(GuiGraphics g, int mx, int my) {}

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        // Search: dim what does not match, outline what does. Drawn over the items, under the carried stack.
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return;
        for (Slot s : menu.slots) {
            if (!s.isActive()) continue;
            boolean hit = s.hasItem() && matches(s.getItem(), q);
            var over = net.minecraft.client.renderer.RenderType.guiOverlay();
            if (hit) {
                int x = s.x - 1, y = s.y - 1;
                g.fill(over, x, y, x + 18, y + 1, UiTheme.GOLD);
                g.fill(over, x, y + 17, x + 18, y + 18, UiTheme.GOLD);
                g.fill(over, x, y, x + 1, y + 18, UiTheme.GOLD);
                g.fill(over, x + 17, y, x + 18, y + 18, UiTheme.GOLD);
            } else {
                g.fill(over, s.x, s.y, s.x + 16, s.y + 16, 0xC0100C14);
            }
        }
    }

    private static boolean matches(ItemStack st, String q) {
        if (st.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
        return BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().contains(q);
    }

    public void panel(GuiGraphics g, int x, int y, int w, int h, String title) {
        g.fill(x + 1, y, x + w - 1, y + h, BODY);
        g.fill(x, y + 1, x + 1, y + h - 1, BODY);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, BODY);
        g.fillGradient(x + 3, y + 3, x + w - 3, y + Math.min(h - 3, 26), 0x22FFB060, 0x00FFB060);
        roundOutline(g, x, y, w, h, UiTheme.GOLD_DIM);
        outline(g, x + 2, y + 2, w - 4, h - 4, 0xFF33251A);
        if (title != null && !title.isEmpty()) {
            int tw = font.width(title), pw = tw + 18, px = x + (w - pw) / 2, py = y - 7;
            roundRect(g, px, py, pw, 14, UiTheme.GOLD, 0xFF2A1C16);
            g.fill(px + 3, py + 6, px + 5, py + 8, UiTheme.GOLD);
            g.fill(px + pw - 5, py + 6, px + pw - 3, py + 8, UiTheme.GOLD);
            g.drawString(font, title, px + 9, py + 3, TITLE, false);
        }
    }

    public static void socket(GuiGraphics g, int x, int y, boolean isRound, boolean lit) {
        int rim = lit ? UiTheme.GOLD : RIM;
        if (isRound) {
            if (lit) UiTheme.disc(g, x + 9, y + 9, 11, 0x30FFC870);
            UiTheme.disc(g, x + 9, y + 9, 10, rim);
            UiTheme.disc(g, x + 9, y + 9, 9, HOLE);
            g.fill(x + 5, y + 3, x + 13, y + 4, 0xFF0C080B);
        } else {
            if (lit) roundOutline(g, x - 1, y - 1, 20, 20, 0x50FFC870);
            roundRect(g, x, y, 18, 18, rim, HOLE);
            g.fill(x + 2, y + 1, x + 16, y + 2, 0xFF0C080B);
            g.fill(x + 2, y + 16, x + 16, y + 17, 0xFF2A2026);
        }
    }

    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int rim, int fill) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        roundOutline(g, x, y, w, h, rim);
    }

    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
        g.fill(x, y + 2, x + 1, y + h - 2, c);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, c);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, c);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, c);
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    public static void ring(GuiGraphics g, int cx, int cy, int r, int c) {
        int steps = Math.max(24, (int) (r * 6.3));
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, c);
        }
    }

    /** A line of embers from x0 to x1 at y; the part up to frac is lit. */
    public static void emberLine(GuiGraphics g, int x0, int x1, int y, float frac) {
        g.fill(x0, y, x1, y + 2, 0xFF2A2026);
        int lit = x0 + Math.round((x1 - x0) * Math.max(0, Math.min(1, frac)));
        if (lit > x0) {
            g.fill(x0, y, lit, y + 2, 0xFFE0903A);
            g.fill(x0, y, lit, y + 1, 0xFFFFD890);
            UiTheme.disc(g, lit, y + 1, 2, 0xFFFFE6A8);
        }
        g.fill(x1, y - 3, x1 + 1, y + 5, 0xFF7A5A30);
        g.fill(x1 + 1, y - 2, x1 + 2, y + 4, 0xFF7A5A30);
        g.fill(x1 + 2, y - 1, x1 + 3, y + 3, 0xFF7A5A30);
        g.fill(x1 + 3, y, x1 + 4, y + 2, 0xFF7A5A30);
    }

    // ---- input ----

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (getFocused() instanceof EditBox box && box.isFocused()) {
            if (key == 256) {
                box.setFocused(false);
                setFocused(null);
                return true;
            }
            box.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (search != null && !search.isMouseOver(mx, my) && search.isFocused()) {
            search.setFocused(false);
            setFocused(null);
        }
        if (search != null && mx >= leftPos + searchX && mx < leftPos + searchX + searchW && my >= topPos + searchY && my < topPos + searchY + 13) {
            setFocused(search);
            search.setFocused(true);
            if (button == 1) search.setValue("");
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
