package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.TalkActionPacket;
import com.snowikss.fadedworld.network.TalkPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** A conversation: a panel on the right with the one who speaks, what has been said, and the answers. The world goes on behind it. */
@OnlyIn(Dist.CLIENT)
public final class TalkScreen extends Screen {
    private static final int VIOLET = 0xFFB79AE8, PALE = 0xFFE9E2F6, AMBER = 0xFFF0C860, DIM = 0xFF8E84A4;

    private record Bubble(String text, boolean mine, String who) {}

    private final List<Bubble> history = new ArrayList<>();
    private TalkPacket now;
    private int age;
    private float open;
    private boolean sent;

    private TalkScreen() {
        super(Component.literal("Разговор"));
    }

    public static void onPacket(TalkPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.id() < 0) {
            if (mc.screen instanceof TalkScreen t) {
                t.now = null;
                mc.setScreen(null);
            }
            return;
        }
        // whoever only stands by is not torn out of another window
        if (!(mc.screen instanceof TalkScreen) && mc.screen != null) return;
        TalkScreen t = mc.screen instanceof TalkScreen s ? s : new TalkScreen();
        boolean fresh = t.now == null || t.now.revision() != p.revision() || t.now.id() != p.id();
        boolean same = t.now != null && t.now.line().equals(p.line());
        if (t.now == null || !same) {
            t.history.add(new Bubble(p.line(), false, ""));
            t.age = 0;
        }
        if (fresh && !p.said().isEmpty() && (t.now == null || !t.now.said().equals(p.said()))) t.history.add(new Bubble(p.said(), p.partner(), p.partner() ? "" : p.with()));
        t.now = p;
        t.sent = false;
        if (mc.screen != t) mc.setScreen(t);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        age++;
        if (now != null && minecraft.level != null && minecraft.level.getEntity(now.entity()) == null) onClose();
    }

    private int panel() {
        return Mth.clamp(width * 2 / 5, 168, 250);
    }

    private record Row(String text, int kind, String id, boolean bye) {}

    private List<Row> rows() {
        List<Row> out = new ArrayList<>();
        if (now == null) return out;
        for (TalkPacket.Answer a : now.answers()) out.add(new Row(a.text(), now.partner() ? TalkPacket.PROPOSE : TalkPacket.CHOOSE, a.id(), false));
        if (!now.partner() && !now.said().isEmpty()) out.add(new Row(now.with() + ": " + now.said(), TalkPacket.ACCEPT, "", false));
        out.add(new Row(now.partner() ? "Отойти" : "Попрощаться", TalkPacket.CLOSE, "", true));
        return out;
    }

    private int rowTop(List<Row> rows, int i) {
        int y = height - 12;
        for (int k = rows.size() - 1; k >= i; k--) y -= rowHeight(rows.get(k)) + 3;
        return y;
    }

    private int rowHeight(Row r) {
        return font.split(Component.literal(r.text), panel() - 40).size() * 10 + 7;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (now == null) return;
        open += (1 - open) * 0.2F;
        int w = panel(), x = width - (int) (w * open);
        g.fillGradient(x - 24, 0, x, height, 0x00000000, 0x00000000);
        g.fill(x, 0, width, height, 0xE00F0A18);
        g.fill(x, 0, x + 1, height, VIOLET);
        // the one who speaks
        int top = Math.min(96, height / 3);
        g.fillGradient(x + 1, 0, width, top, 0xFF2A1F3E, 0xFF140E20);
        if (minecraft.level != null && minecraft.level.getEntity(now.entity()) instanceof LivingEntity who) {
            g.enableScissor(x + 1, 0, width, top);
            // a wide one is shown whole, the others down to the chest
            boolean wide = who.getBbWidth() > 2;
            float size = wide ? w * 0.13F : top * 0.75F;
            int ex = x + w / 2, ey = wide ? top * 7 / 10 : (int) (size * (who.getBbHeight() + 0.33F));
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, ex, ey, (int) size, (float) Math.sin(age * 0.03) * 12 + 18, -6, who);
            g.disableScissor();
            g.pose().pushPose();
            g.pose().translate(0, 0, 400); // over the portrait
            g.drawString(font, who.getType().getDescription(), x + 8, top - 12, PALE, true);
            g.pose().popPose();
        }
        g.fill(x + 1, top, width, top + 1, VIOLET);
        // how near you are: a thread that fills
        int cw = 46, cx = width - cw - 8;
        g.fill(cx, top - 8, cx + cw, top - 5, 0xFF3A3048);
        g.fill(cx, top - 8, cx + cw * Mth.clamp(now.close(), 0, 100) / 100, top - 5, 0xFFE0A0C8);
        List<Row> rows = rows();
        // what has been said, the newest at the bottom
        int low = rowTop(rows, 0) - 6, y = low;
        g.enableScissor(x + 1, top + 2, width, low + 2);
        for (int i = history.size() - 1; i >= 0 && y > top; i--) {
            Bubble b = history.get(i);
            boolean last = !b.mine && i == lastLine();
            String text = last ? b.text.substring(0, Math.min(b.text.length(), age * 2)) : b.text;
            List<FormattedCharSequence> lines = font.split(Component.literal((b.who.isEmpty() ? "" : b.who + ": ") + b.text), w - 44);
            List<FormattedCharSequence> shown = font.split(Component.literal((b.who.isEmpty() ? "" : b.who + ": ") + text), w - 44);
            int bw = 0, bh = lines.size() * 10 + 6;
            for (FormattedCharSequence l : lines) bw = Math.max(bw, font.width(l));
            y -= bh + 4;
            int bx = b.mine ? width - bw - 18 : x + 10;
            g.fill(bx - 4, y, bx + bw + 4, y + bh, b.mine ? 0xFF3A2C22 : last ? 0xFF2E2344 : 0xFF1E1730);
            g.fill(b.mine ? bx + bw + 4 : bx - 5, y, b.mine ? bx + bw + 5 : bx - 4, y + bh, b.mine ? AMBER : VIOLET);
            for (int k = 0; k < shown.size(); k++) g.drawString(font, shown.get(k), bx, y + 4 + k * 10, last || b.mine ? PALE : DIM, false);
        }
        g.disableScissor();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = rowTop(rows, i), rh = rowHeight(r);
            boolean over = mx >= x + 8 && mx < width - 8 && my >= ry && my < ry + rh;
            g.fill(x + 8, ry, width - 8, ry + rh, over ? 0xFF43345F : 0xFF21192F);
            g.fill(x + 8, ry, x + 9, ry + rh, r.bye ? DIM : AMBER);
            g.drawString(font, r.bye ? "Esc" : String.valueOf(i + 1), x + 13, ry + 4, r.bye ? DIM : AMBER, false);
            List<FormattedCharSequence> lines = font.split(Component.literal(r.text), w - 40);
            for (int k = 0; k < lines.size(); k++) g.drawString(font, lines.get(k), x + (r.bye ? 34 : 24), ry + 4 + k * 10, r.bye ? DIM : PALE, false);
        }
    }

    private int lastLine() {
        for (int i = history.size() - 1; i >= 0; i--) if (!history.get(i).mine && history.get(i).who.isEmpty()) return i;
        return -1;
    }

    /** The whole line at once, if it is still being written. */
    private boolean hurry() {
        int i = lastLine();
        if (i < 0 || age * 2 >= history.get(i).text.length()) return false;
        age = 1000;
        return true;
    }

    private void pick(Row r) {
        if (sent || now == null) return;
        if (r.kind == TalkPacket.CLOSE) {
            onClose();
            return;
        }
        sent = true;
        if (r.kind == TalkPacket.CHOOSE) history.add(new Bubble(r.text, true, ""));
        Net.CHANNEL.sendToServer(new TalkActionPacket(now.id(), now.revision(), r.kind, r.id));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        List<Row> rows = rows();
        int x = width - panel();
        for (int i = 0; i < rows.size(); i++) {
            int ry = rowTop(rows, i);
            if (mx >= x + 8 && mx < width - 8 && my >= ry && my < ry + rowHeight(rows.get(i))) {
                pick(rows.get(i));
                return true;
            }
        }
        hurry();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        List<Row> rows = rows();
        if (key == 257 || key == 335 || key == 32) {                    // Enter, Space: on
            if (!hurry() && rows.size() == 2 && !rows.get(0).bye) pick(rows.get(0));
            return true;
        }
        if (key >= 49 && key <= 52 && key - 49 < rows.size() && !rows.get(key - 49).bye) {
            pick(rows.get(key - 49));
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** For the test: the answer with this number. */
    public void press(int i) {
        pick(rows().get(i));
    }

    @Override
    public void removed() {
        if (now != null) Net.CHANNEL.sendToServer(new TalkActionPacket(now.id(), now.revision(), TalkPacket.CLOSE, ""));
        now = null;
    }
}
