package com.snowikss.fadedworld.client;

import com.mojang.math.Axis;
import com.snowikss.fadedworld.network.BoardPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/** The notes of the neighbours, pinned a little askew. */
@OnlyIn(Dist.CLIENT)
public class BoardScreen extends Screen {
    private static final int W = 340, H = 214, NOTE_W = 152, NOTE_H = 52, PAGE = 6;
    private static final int PAPER = 0xFFE6D8B4, PAPER_OLD = 0xFFD3C196, INK = 0xFF3A2A1C, EDGE = 0xFF8C7448;
    private final List<String> notes;
    private final int total;
    private int page;

    private BoardScreen(BoardPacket p) {
        super(Component.literal("Доска: как это было"));
        notes = p.notes();
        total = p.total();
    }

    public static void open(BoardPacket p) {
        Minecraft.getInstance().setScreen(new BoardScreen(p));
    }

    private int pages() {
        return Math.max(1, (notes.size() + PAGE - 1) / PAGE);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double by) {
        page = Mth.clamp(page + (by < 0 ? 1 : -1), 0, pages() - 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (super.keyPressed(key, scan, mods)) return true;
        if (!minecraft.options.keyInventory.matches(key, scan)) return false;
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int w = Math.min(W, width - 4), x = (width - w) / 2, y = Math.max(2, (height - H) / 2);
        UiTheme.panel(g, x, y, w, H);
        g.drawCenteredString(font, title, width / 2, y + 8, UiTheme.GOLD);
        if (notes.isEmpty()) g.drawCenteredString(font, "Пусто. Светлячки ждут.", width / 2, y + H / 2, UiTheme.ASH_DIM);
        for (int i = 0; i < PAGE && page * PAGE + i < notes.size(); i++) {
            note(g, notes.get(page * PAGE + i), width / 2 + (i % 2 == 0 ? -NOTE_W - 4 : 4), y + 24 + i / 2 * (NOTE_H + 6), page * PAGE + i);
        }
        String foot = "Всего записано: " + total + (pages() > 1 ? "   ·   лист " + (page + 1) + " из " + pages() + ", колесо мыши" : "");
        g.drawCenteredString(font, foot, width / 2, y + H - 15, UiTheme.ASH_DIM);
        super.render(g, mx, my, pt);
    }

    private void note(GuiGraphics g, String note, int x, int y, int n) {
        int cut = note.indexOf('|');
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + NOTE_W / 2.0F, y + 4, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((n * 37 % 5 - 2) * 0.55F));
        pose.translate(-NOTE_W / 2.0F, -4, 0);
        g.fill(2, 2, NOTE_W + 2, NOTE_H + 2, 0x60000000);
        g.fill(0, 0, NOTE_W, NOTE_H, EDGE);
        g.fill(1, 1, NOTE_W - 1, NOTE_H - 1, n % 3 == 1 ? PAPER_OLD : PAPER);
        g.fill(NOTE_W / 2 - 2, 2, NOTE_W / 2 + 2, 6, 0xFFB5482A);
        g.fill(NOTE_W / 2 - 1, 2, NOTE_W / 2 + 1, 4, 0xFFE88A55);
        g.drawString(font, "День " + note.substring(0, Math.max(0, cut)), 5, 4, 0xFF8A5A2C, false);
        int ty = 15;
        for (FormattedCharSequence l : font.split(Component.literal(note.substring(cut + 1)), NOTE_W - 10)) {
            if (ty > NOTE_H - 9) break;
            g.drawString(font, l, 5, ty, INK, false);
            ty += 9;
        }
        pose.popPose();
    }
}
