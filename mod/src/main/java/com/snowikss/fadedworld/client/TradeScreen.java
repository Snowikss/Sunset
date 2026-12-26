package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.client.ui.FadedContainerScreen;
import com.snowikss.fadedworld.game.Trades;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.TradeActionPacket;
import com.snowikss.fadedworld.network.TradeStatePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Barter with the Core: tabs with icons, cards "what you give -> what you get", today's stock under each. */
@OnlyIn(Dist.CLIENT)
public class TradeScreen extends Screen {
    private static final int W = 308, H = 206, CARD_W = 144, CARD_H = 34, ROWS = 4;

    private TradeStatePacket state;
    private final Map<String, Long> flash = new HashMap<>();
    private String tab = "";
    private int scroll;

    private TradeScreen(TradeStatePacket state) {
        super(Component.literal("Обмен у Ядра"));
        this.state = state;
        if (!state.rows().isEmpty()) tab = state.rows().get(0).offer().category();
    }

    public static void onState(TradeStatePacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TradeScreen s) s.update(p);
        else if (p.open()) mc.setScreen(new TradeScreen(p));
    }

    private void update(TradeStatePacket p) {
        Map<String, Integer> before = new HashMap<>();
        for (var r : state.rows()) before.put(r.offer().id(), r.used());
        for (var r : p.rows()) {
            if (r.used() > before.getOrDefault(r.offer().id(), r.used())) flash.put(r.offer().id(), System.currentTimeMillis());
        }
        state = p;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2 + 4; }
    private int cardX(int i) { return left() + 8 + i % 2 * (CARD_W + 4); }
    private int cardY(int i) { return top() + 34 + (i / 2 - scroll) * (CARD_H + 3); }

    /** Category -> its first offer, whose goods are the icon of the tab. */
    private Map<String, Trades.Offer> tabs() {
        Map<String, Trades.Offer> out = new LinkedHashMap<>();
        for (var r : state.rows()) out.putIfAbsent(r.offer().category(), r.offer());
        return out;
    }

    private List<TradeStatePacket.Row> shown() {
        List<TradeStatePacket.Row> out = new ArrayList<>();
        for (var r : state.rows()) if (r.offer().category().equals(tab)) out.add(r);
        return out;
    }

    private int maxScroll() {
        return Math.max(0, (shown().size() + 1) / 2 - ROWS);
    }

    private int cardAt(double mx, double my) {
        int n = shown().size();
        for (int i = scroll * 2; i < Math.min(n, (scroll + ROWS) * 2); i++) {
            if (mx >= cardX(i) && mx < cardX(i) + CARD_W && my >= cardY(i) && my < cardY(i) + CARD_H) return i;
        }
        return -1;
    }

    private int owned(Trades.Offer o) {
        return minecraft.player == null ? 0 : o.owned(minecraft.player.getInventory());
    }

    private int possible(TradeStatePacket.Row r) {
        Trades.Offer o = r.offer();
        return state.stage() < o.stage() ? 0 : Math.max(0, Math.min(o.perDay() - r.used(), owned(o) / o.giveCount()));
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            var tabs = new ArrayList<>(tabs().keySet());
            int tw = tabs.isEmpty() ? 1 : (W - 16) / tabs.size();
            if (my >= top() + 10 && my < top() + 30 && mx >= left() + 8 && mx < left() + 8 + tw * tabs.size()) {
                tab = tabs.get((int) (mx - left() - 8) / tw);
                scroll = 0;
                sound(SoundEvents.BOOK_PAGE_TURN, 1.0F);
                return true;
            }
            int i = cardAt(mx, my);
            if (i >= 0) {
                var row = shown().get(i);
                int can = possible(row);
                if (can > 0) Net.CHANNEL.sendToServer(new TradeActionPacket(row.offer().id(), hasShiftDown() ? can : 1));
                sound(can > 0 ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.DISPENSER_FAIL, can > 0 ? 1.2F : 0.8F);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0x40100C14, 0xA0100C14);
        int x = left(), y = top();
        UiTheme.glow(g, x + W / 2, y, 60, 0xFFB050, 0.6F + 0.2F * (float) Math.sin(System.currentTimeMillis() / 600.0));
        FadedContainerScreen.roundRect(g, x, y, W, H, UiTheme.GOLD_DIM, FadedContainerScreen.BODY);
        FadedContainerScreen.outline(g, x + 2, y + 2, W - 4, H - 4, 0xFF33251A);
        String title = getTitle().getString();
        int pw = font.width(title) + 18, px = x + (W - pw) / 2;
        FadedContainerScreen.roundRect(g, px, y - 7, pw, 14, UiTheme.GOLD, 0xFF2A1C16);
        g.drawString(font, title, px + 9, y - 4, FadedContainerScreen.TITLE, false);

        drawTabs(g, mx, my);
        var rows = shown();
        for (int i = scroll * 2; i < Math.min(rows.size(), (scroll + ROWS) * 2); i++) drawCard(g, rows.get(i), cardX(i), cardY(i), i == cardAt(mx, my));
        if (maxScroll() > 0) {
            int h = ROWS * (CARD_H + 3) - 3, knob = h * ROWS / (ROWS + maxScroll());
            g.fill(x + W - 6, y + 34, x + W - 4, y + 34 + h, 0xFF2A2026);
            g.fill(x + W - 6, y + 34 + (h - knob) * scroll / maxScroll(), x + W - 4, y + 34 + (h - knob) * scroll / maxScroll() + knob, UiTheme.GOLD_DIM);
        }

        // What the player can pay with.
        Map<Item, Trades.Offer> pay = new LinkedHashMap<>();
        for (var r : state.rows()) pay.putIfAbsent(r.offer().give().get(0), r.offer());
        int cx = x + 8, cy = y + H - 21;
        for (var e : pay.entrySet()) {
            if (cx > x + 130) break;
            g.renderItem(new ItemStack(e.getKey()), cx, cy);
            String n = String.valueOf(owned(e.getValue()));
            g.drawString(font, n, cx + 18, cy + 5, UiTheme.ASH, false);
            cx += 24 + font.width(n);
        }
        g.drawString(font, "Shift: сразу всё", x + W - 9 - font.width("Shift: сразу всё"), cy, UiTheme.ASH_DIM, false);
        g.drawString(font, "Запас: каждое утро", x + W - 9 - font.width("Запас: каждое утро"), cy + 10, 0xFF6E6458, false);
        super.render(g, mx, my, pt);

        int hover = cardAt(mx, my);
        if (hover >= 0) g.renderComponentTooltip(font, tooltip(rows.get(hover)), mx, my);
    }

    private void drawTabs(GuiGraphics g, int mx, int my) {
        var tabs = tabs();
        if (tabs.isEmpty()) return;
        int tw = (W - 16) / tabs.size(), tx = left() + 8, ty = top() + 10;
        for (var e : tabs.entrySet()) {
            boolean on = e.getKey().equals(tab), over = mx >= tx && mx < tx + tw && my >= ty && my < ty + 20;
            FadedContainerScreen.roundRect(g, tx, ty, tw - 2, 20, on ? UiTheme.GOLD : over ? UiTheme.GOLD_DIM : FadedContainerScreen.RIM, on ? 0xFF3C2818 : FadedContainerScreen.HOLE);
            g.renderItem(new ItemStack(e.getValue().get()), tx + 2, ty + 2);
            g.drawString(font, font.plainSubstrByWidth(e.getKey(), tw - 23), tx + 20, ty + 6, on ? FadedContainerScreen.TITLE : UiTheme.ASH_DIM, false);
            tx += tw;
        }
    }

    private void drawCard(GuiGraphics g, TradeStatePacket.Row r, int x, int y, boolean over) {
        Trades.Offer o = r.offer();
        boolean locked = state.stage() < o.stage(), can = possible(r) > 0, enough = owned(o) >= o.giveCount();
        FadedContainerScreen.roundRect(g, x, y, CARD_W, CARD_H, over && can ? UiTheme.GOLD : can ? UiTheme.GOLD_DIM : 0xFF3A2C22, over && can ? 0xFF2C1F18 : 0xFF1C151A);
        FadedContainerScreen.socket(g, x + 5, y + 8, false, false);
        stack(g, o.give().get(0), o.giveCount(), x + 6, y + 9, enough || locked ? 0xFFFFFF : 0xFF7A5A);
        int c = can ? UiTheme.GOLD : 0xFF5A4A3A;
        g.fill(x + 26, y + 16, x + 32, y + 18, c);
        for (int i = 0; i < 4; i++) g.fill(x + 32 + i, y + 13 + i, x + 33 + i, y + 21 - i, c);
        FadedContainerScreen.socket(g, x + 39, y + 8, false, can);
        stack(g, o.get(), o.getCount(), x + 40, y + 9, 0xFFFFFF);

        int tx = x + 62, w = CARD_W - 66;
        List<FormattedCharSequence> name = font.split(new ItemStack(o.get()).getHoverName(), w);
        int ty = y + (name.size() > 1 ? 4 : 9);
        for (int i = 0; i < Math.min(2, name.size()); i++) g.drawString(font, name.get(i), tx, ty + i * 9, can ? UiTheme.ASH : UiTheme.ASH_DIM, false);
        // Today's stock: one notch per exchange that is left.
        int left = o.perDay() - r.used(), notch = Math.max(2, Math.min(9, w / o.perDay()));
        if (!locked) for (int i = 0; i < o.perDay() && (i + 1) * notch <= w; i++) g.fill(tx + i * notch, y + 26, tx + (i + 1) * notch - 1, y + 29, i < left ? 0xFFE0903A : 0xFF33272C);
        else g.drawString(font, "Разжигание " + o.stage(), tx, y + 24, 0xFF9C8FB8, false);
        if (!can) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, locked ? 0x90100C14 : 0x50100C14);

        long since = System.currentTimeMillis() - flash.getOrDefault(o.id(), 0L);
        if (since < 500) {
            float t = since / 500F;
            g.fill(x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, (int) (110 * (1 - t)) << 24 | 0xFFC870);
            for (int i = 0; i < 7; i++) {
                double a = i * Math.PI * 2 / 7;
                int sx = x + 48 + (int) (Math.cos(a) * 18 * t), sy = y + 17 + (int) (Math.sin(a) * 14 * t);
                g.fill(sx, sy, sx + 2, sy + 2, 0xFFFFE6A8);
            }
        }
    }

    private void stack(GuiGraphics g, Item item, int count, int x, int y, int color) {
        ItemStack s = new ItemStack(item);
        g.renderItem(s, x, y);
        if (count < 2) return;
        String n = String.valueOf(count);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.drawString(font, n, x + 17 - font.width(n), y + 9, 0xFF000000 | color, true);
        g.pose().popPose();
    }

    private List<Component> tooltip(TradeStatePacket.Row r) {
        Trades.Offer o = r.offer();
        List<Component> tip = new ArrayList<>();
        tip.add(new ItemStack(o.get()).getHoverName().copy().append(" ×" + o.getCount()).withStyle(ChatFormatting.GOLD));
        int have = owned(o), left = o.perDay() - r.used();
        var price = Component.literal("За: ");
        for (int i = 0; i < o.give().size(); i++) price.append(i == 0 ? "" : " или ").append(new ItemStack(o.give().get(i)).getHoverName());
        tip.add(price.append(" ×" + o.giveCount()).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("У тебя: " + have).withStyle(have >= o.giveCount() ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (state.stage() < o.stage()) tip.add(Component.literal("Откроется после разжигания " + o.stage()).withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (left <= 0) tip.add(Component.literal("На сегодня всё. Утром запас вернётся").withStyle(ChatFormatting.LIGHT_PURPLE));
        else tip.add(Component.literal("Осталось сегодня: " + left + " из " + o.perDay()).withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }
}
