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

/** A conversation: a light column on the right with the one who speaks, what has been said, and the answers. The world goes on behind it. */
@OnlyIn(Dist.CLIENT)
public final class TalkScreen extends Screen {
    private static final int PALE = 0xFFD9D0E8, AMBER = 0xFFF0C860, DIM = 0xFFA79BBE;

    private record Bubble(String text, boolean mine, String who, float born) {}

    private void tell(String text, boolean mine, String who) {
        history.add(new Bubble(text, mine, who, pic.time));
    }

    private final Brush brush = new Brush();
    private final TalkPicture pic = new TalkPicture(brush);
    private final float[] warm = new float[8];
    private long last;
    private float filmed;

    private final List<Bubble> history = new ArrayList<>();
    private TalkPacket now;
    private int age, answers;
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
            t.tell(p.line(), false, "");
            t.age = 0;
            t.filmed = 0;
        }
        if (fresh && !p.said().isEmpty() && (t.now == null || !t.now.said().equals(p.said()))) t.tell(p.said(), p.partner(), p.partner() ? "" : p.with());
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
        if (CircleScreen.film == 0) age++;
        if (now != null && minecraft.level != null && minecraft.level.getEntity(now.entity()) == null) onClose();
    }

    private int panel() {
        return Mth.clamp(width * 37 / 100, 150, 230);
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

    private static final int TOP = 14, FACE = 60;

    /** The height of the first answer: under the newest bubble, or as low as the answers still fit. */
    private int rowTop(List<Row> rows, int i) {
        int y = answers;
        for (int k = 0; k < i; k++) y += rowHeight(rows.get(k)) + 3;
        return y;
    }

    private int rowHeight(Row r) {
        return font.split(Ink.of(r.text), panel() - 30).size() * 10 + 6;
    }

    private String words(Bubble b) {
        return (b.who.isEmpty() ? "" : b.who + ": ") + b.text;
    }

    private int bubbleHeight(Bubble b) {
        return font.split(Ink.of(words(b)), panel() - 34).size() * 10 + 8;
    }

    private boolean written() {
        int i = lastLine();
        return i < 0 || age * 2 >= history.get(i).text.length();
    }

    private static int fade(int colour, float k) {
        return (int) ((colour >>> 24) * Mth.clamp(k, 0, 1)) << 24 | colour & 0xFFFFFF;
    }

    private float u(float x) {
        return (x - width / 2F) * Drawing.H / height;
    }

    private float v(float y) {
        return y * Drawing.H / height - Drawing.CY;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (now == null) return;
        long time = System.nanoTime();
        float dt = CircleScreen.film > 0 ? CircleScreen.film : last == 0 ? 0 : Math.min(0.1F, (time - last) / 1e9F);
        last = time;
        open += (1 - open) * Math.min(1, dt * 7);
        pic.time += dt;
        if (CircleScreen.film > 0) {
            filmed += dt * 20;
            age = (int) filmed;
            if (CircleScreen.puppet != null) {
                mx = Math.round(CircleScreen.puppet[0] * height / Drawing.H + width / 2F);
                my = Math.round((CircleScreen.puppet[1] + Drawing.CY) * height / Drawing.H);
            }
        }
        pic.half = u(width);
        final int w = panel(), x = left() + (int) ((1 - open) * 30);
        // only a shade that grows to the edge: the world and the one who speaks stay in sight
        brush.paint(g, 0, () -> pic.shade(u(x), open));

        // the one who speaks, whole in the frame
        int fw = FACE;
        if (minecraft.level != null && minecraft.level.getEntity(now.entity()) instanceof LivingEntity who) {
            boolean tall1 = who.getBbHeight() > 8, wide = who.getBbWidth() > 2 && !tall1;
            if (wide) fw = 92;
            float right = x + fw;
            brush.paint(g, 0, () -> pic.portrait(u(x), v(TOP), u(right), v(TOP + FACE), open));
            float size = tall1 ? 13 : wide ? 12 : FACE / 1.42F;
            int ex = x + fw / 2, ey = wide ? TOP + FACE * 6 / 10 : (int) (TOP + size * (who.getBbHeight() + 0.42F));
            g.enableScissor(x + 1, TOP + 1, x + fw - 1, TOP + FACE - 1);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, ex, ey, (int) size, (float) Math.sin(age * 0.03) * 12 + 18, -6, who);
            g.disableScissor();
            brush.paint(g, 400, () -> pic.crosses(u(x), v(TOP), u(right), v(TOP + FACE), open)); // over the portrait
            int tx = x + fw + 10, ty = TOP + 16, tw = width - 10 - tx;
            for (FormattedCharSequence l : font.split(Ink.big(who.getType().getDescription().getString()), tw)) {
                g.drawString(font, l, tx, ty, PALE, false);
                ty += 14;
            }
            // how near you are, in words and as a thread
            float near = ty + 4.5F;
            brush.paint(g, 0, () -> pic.thread(u(tx), u(tx + tw), v(near), now.close() / 100F, open));
            g.drawString(font, Ink.of("Близость " + now.close()), tx, ty + 10, DIM, false);
        }

        // what has been said: the newest line in full light, two before it in half
        List<Row> rows = rows();
        int need = 0;
        for (Row r : rows) need += rowHeight(r) + 3;
        int y = TOP + FACE + 12, room = height - 8 - need - y, first = history.size(), tall = 0;
        while (first > 0 && history.size() - first < 3) {
            int h = bubbleHeight(history.get(first - 1)) + 5;
            if (first < history.size() && tall + h > room) break;
            tall += h;
            first--;
        }
        for (int i = first; i < history.size(); i++) {
            Bubble b = history.get(i);
            boolean newest = i == history.size() - 1, last = !b.mine && i == lastLine();
            float born = Mth.clamp((pic.time - b.born) / 0.26F, 0, 1), k = (last || i == history.size() - 1 ? 1 : 0.5F) * born;
            String all = words(b), text = last ? all.substring(0, Math.min(all.length(), age * 2)) : all;
            int bw = 0, bh = bubbleHeight(b);
            for (FormattedCharSequence l : font.split(Ink.of(all), w - 34)) bw = Math.max(bw, font.width(l));
            int bx = b.mine ? x + w - bw - 14 : x;
            int top = y + Math.round(5 * (1 - born)), wide = bw + 14;
            brush.paint(g, 0, () -> pic.bubble(u(bx), v(top), u(bx + wide), v(top + bh - 1), b.mine, k, newest));
            List<FormattedCharSequence> shown = font.split(Ink.of(text), w - 34);
            for (int n = 0; n < shown.size(); n++) g.drawString(font, shown.get(n), bx + 7, top + 4 + n * 10, fade(PALE, k), false);
            y += bh + 5;
        }
        answers = Math.min(y + 3, height - 8 - need);
        // the answers come when the line is finished
        if (!written()) return;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = rowTop(rows, i), rh = rowHeight(r);
            boolean over = over(rows, i, mx, my);
            if (i < warm.length) {
                warm[i] += ((over ? 1 : 0) - warm[i]) * Math.min(1, dt * 12);
                float heat = warm[i];
                if (heat > 0.02F) brush.paint(g, 0, () -> pic.answer(u(x), v(ry), u(x + w), v(ry + rh), heat));
            }
            g.drawString(font, Ink.of(r.bye ? "Esc" : String.valueOf(i + 1)), x + 7, ry + 3, r.bye ? DIM : AMBER, false);
            List<FormattedCharSequence> lines = font.split(Ink.of(r.text), w - 30);
            for (int k = 0; k < lines.size(); k++) g.drawString(font, lines.get(k), x + (r.bye ? 30 : 20), ry + 3 + k * 10, over ? 0xFFFFFFFF : r.bye ? DIM : PALE, false);
        }
    }

    private int left() {
        return width - panel() - 10;
    }

    private boolean over(List<Row> rows, int i, double mx, double my) {
        int ry = rowTop(rows, i);
        return mx >= left() && mx < width - 10 && my >= ry && my < ry + rowHeight(rows.get(i));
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
        if (r.kind == TalkPacket.CHOOSE) tell(r.text, true, "");
        if (CircleScreen.film == 0) Net.CHANNEL.sendToServer(new TalkActionPacket(now.id(), now.revision(), r.kind, r.id));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        List<Row> rows = rows();
        if (hurry()) return true;
        for (int i = 0; i < rows.size(); i++) {
            if (over(rows, i, mx, my)) {
                pick(rows.get(i));
                return true;
            }
        }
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
