package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.client.model.GlowTypes;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.QuestsPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Under the Core's task: a compass and the pinned quest with its distance. The pinned place also has a small light over it. */
@OnlyIn(Dist.CLIENT)
public final class QuestHud implements IGuiOverlay {
    private static final int W = 168, STRIP = 15;
    private static final String[] SIDES = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};

    public static QuestsPacket state = QuestsPacket.NONE;
    /** Lower edge in the last frame, 0 = not shown. */
    public static int bottom;
    private static String note = "";
    private static long noteAt, pinnedAt;
    /** Where the pinned one is shown: it slides after one that walks. */
    private static Vec3 shown;

    public static void onPacket(QuestsPacket p) {
        if (!p.note().isEmpty()) {
            note = p.note();
            noteAt = System.currentTimeMillis();
        }
        if (!p.pin().equals(state.pin())) {
            pinnedAt = System.currentTimeMillis();
            shown = null;
        }
        state = p;
    }

    public static void reset() {
        state = QuestsPacket.NONE;
        note = "";
        shown = null;
        bottom = 0;
        QuestArt.reset();
    }

    public static Quests.Quest pinned() {
        if (!state.pin().isEmpty()) for (Quests.Quest q : state.quests()) if (q.id().equals(state.pin())) return q;
        return null;
    }

    /** What the Epoch asks for next, shown while nothing is pinned. */
    private static Quests.Quest next() {
        for (Quests.Quest q : state.quests()) if (q.look() == Quests.GOAL && !q.id().equals("goal")) return q;
        return null;
    }

    /** Everything asked of the players is in the overworld. */
    static boolean here() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD;
    }

    static void tick() {
        Quests.Quest q = pinned();
        if (q == null || q.at() == null) shown = null;
        else shown = shown == null || shown.distanceToSqr(q.at()) > 24 * 24 ? q.at() : shown.lerp(q.at(), 0.15);
    }

    /** Clockwise from where the player looks, -180..180. */
    static float turn(Vec3 at, float pt) {
        var p = Minecraft.getInstance().player;
        Vec3 d = at.subtract(p.getPosition(pt));
        return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - p.getViewYRot(pt));
    }

    static String distance(Vec3 at) {
        Vec3 d = at.subtract(Minecraft.getInstance().player.position());
        return Math.round(Math.sqrt(d.x * d.x + d.z * d.z)) + " бл.";
    }

    static String clock(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        bottom = 0;
        Minecraft mc = Minecraft.getInstance();
        if (HudOverlay.hidden || mc.player == null || mc.options.hideGui || !ClientState.hasCore || QuietHud.crowded(w)) return;
        long now = System.currentTimeMillis();
        Quests.Quest q = pinned();
        boolean word = now - noteAt < 5000 && !note.isEmpty(), compass = here() && (ClientConfig.COMPASS.get() || q != null);
        if (!compass && !word && next() == null) return;
        int x = 6, y = Math.max(Math.max(HudOverlay.bottom, TaskHud.bottom) + 3, 6);
        if (FightOverlay.bottom > y && w / 2 - 130 < x + W) y = FightOverlay.bottom + 2;
        if (compass) {
            strip(g, mc, x, y, pt);
            y += STRIP + 2;
        }
        if (q != null) y = card(g, mc.font, q, x, y, now, pt);
        else if (word) {
            float k = Mth.clamp((5000 - (now - noteAt)) / 600F, 0.05F, 1);
            int a = (int) (255 * k) << 24;
            QuestArt.mark(g, x + 8, y + 6, 4, k);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(note, W - 20), x + 17, y + 2, a | 0xB8D888, true);
            y += 13;
        } else {
            Quests.Quest n = next();
            if (n != null) {
                QuestArt.mark(g, x + 8, y + 6, 3, 0.7F);
                g.drawString(mc.font, mc.font.plainSubstrByWidth("Дальше: " + n.title().replaceAll(" \\(.*\\)$", ""), W - 20), x + 17, y + 2, UiTheme.ASH, true);
                y += 13;
            }
        }
        bottom = y;
    }

    /** The sides of the world on a dark ribbon that melts away at both ends. */
    private static void strip(GuiGraphics g, Minecraft mc, int x, int y, float pt) {
        Font font = mc.font;
        float yaw = mc.player.getViewYRot(pt), half = W / 2F, per = half / 85F;
        int cx = x + W / 2;
        g.drawManaged(() -> {
            for (int i = 0; i < W; i += 4) {
                float k = edge((i + 2 - half) / half);
                g.fill(x + i, y, x + i + 4, y + 13, (int) (190 * k) << 24 | 0x161219);
                g.fill(x + i, y + 13, x + i + 4, y + 14, (int) (200 * k) << 24 | 0xB08848);
            }
            for (int a = 0; a < 360; a += 15) {
                float d = Mth.wrapDegrees(a - yaw);
                float k = edge(d * per / half);
                if (a % 45 != 0 && k > 0.05F) g.fill(Math.round(cx + d * per), y + 9, Math.round(cx + d * per) + 1, y + 13, (int) (150 * k) << 24 | 0xC8B890);
            }
        });
        for (int i = 0; i < 8; i++) {
            float d = Mth.wrapDegrees(i * 45 - yaw), k = edge(d * per / half);
            if (k < 0.1F) continue;
            int c = i == 4 ? 0xFFC870 : i % 2 == 0 ? 0xE8DFCC : 0x9A9080;
            g.drawString(font, SIDES[i], Math.round(cx + d * per - font.width(SIDES[i]) / 2F), y + 3, (int) (255 * k) << 24 | c, false);
        }
        // the notch in the middle: this is where you look
        for (int i = 0; i < 3; i++) g.fill(cx - 2 + i, y + i, cx + 3 - i, y + i + 1, 0xFFD9A85B);
        if (shown == null) return;
        float d = turn(shown, pt), px = Mth.clamp(d * per, -half + 6, half - 6);
        QuestArt.mark(g, Math.round(cx + px), y + 13, 4, 1);
        if (Math.abs(d * per) > half - 6) QuestArt.arrow(g, d < 0 ? x - 1 : x + W + 1, y + 13, d < 0 ? -90 : 90, QuestArt.MARK);
    }

    private static float edge(float f) {
        float k = Mth.clamp((1 - Math.abs(f)) * 2.2F, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static int card(GuiGraphics g, Font font, Quests.Quest q, int x, int y, long now, float pt) {
        boolean near = here() && shown != null;
        List<FormattedCharSequence> text = q.needs().isEmpty() ? font.split(Component.literal(q.text()), W - 38) : List.of();
        int lines = Math.min(3, text.size()), h = q.needs().isEmpty() ? Math.max(28, 17 + lines * 9) : 32;
        boolean away = !near && !q.where().isEmpty() && here();
        List<FormattedCharSequence> where = away ? font.split(Component.literal(q.where()), W - 38) : List.of();
        h += Math.min(2, where.size()) * 9;
        UiTheme.panel(g, x, y, W, h);
        float fresh = 1 - (now - pinnedAt) / 1200F;
        if (fresh > 0) g.fill(x + 1, y + 1, x + W - 1, y + h - 1, (int) (90 * fresh) << 24 | 0xFFC870);
        String right = near ? distance(shown) : q.seconds() > 0 ? clock(q.seconds()) : "";
        int tx = x + 32, ty = y + 5, rw = right.isEmpty() ? 0 : font.width(right) + 4;
        g.drawString(font, font.plainSubstrByWidth(q.title(), W - 38 - rw), tx, ty, 0xFFFFD27A, false);
        g.drawString(font, right, x + W - 6 - font.width(right), ty, UiTheme.ASH_DIM, false);
        if (near && Math.abs(shown.y - Minecraft.getInstance().player.getY()) > 6) {
            QuestArt.arrow(g, x + W - 9, ty + 14, shown.y > Minecraft.getInstance().player.getY() ? 0 : 180, 0xFF9A9080);
        }
        ty += 10;
        for (int i = 0; i < lines; i++, ty += 9) g.drawString(font, text.get(i), tx, ty, q.look() == Quests.RIDDLE ? 0xFFCDB6E6 : UiTheme.ASH, false);
        if (!q.needs().isEmpty()) {
            needs(g, font, q, tx, ty, W - 38);
            ty += 16;
        }
        for (int i = 0; i < Math.min(2, where.size()); i++, ty += 9) g.drawString(font, where.get(i), tx, ty, UiTheme.ASH_DIM, false);
        QuestArt.portrait(g, q, x + 16, y + h / 2, 24, true, now / 50F);
        return y + h;
    }

    /** What to bring: a picture and "in the bag / needed" for each. */
    static void needs(GuiGraphics g, Font font, Quests.Quest q, int x, int y, int w) {
        int end = x + w;
        for (Quests.Need n : q.needs()) {
            boolean ok = n.have() >= n.need();
            String c = q.needs().size() == 1 && n.need() == 1 ? font.plainSubstrByWidth(n.name(), w - 18) : Math.min(n.have(), 99) + "/" + n.need();
            if (x + 15 + font.width(c) > end) return;
            QuestArt.item(g, new ItemStack(n.item()), x + 6, y + 6, 0.8F);
            g.drawString(font, c, x + 15, y + 3, ok ? 0xFFB8D888 : UiTheme.ASH, false);
            x += 20 + font.width(c);
        }
    }

    /** Called by WorldRenderer: a small sign over the pinned place, seen through everything, the same size from any distance. */
    static void renderMark(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (shown == null || mc.player == null || !here() || HudOverlay.hidden || mc.options.hideGui) return;
        Camera cam = e.getCamera();
        float t = mc.player.tickCount + e.getPartialTick();
        Quests.Quest q = pinned();
        Vec3 d = shown.add(0, q != null && q.face() == Quests.PICTURE ? 1.6 : 2.4, 0).add(0, 0.08 * Mth.sin(t * 0.1F), 0).subtract(cam.getPosition());
        double dist = d.length();
        float k = (float) Mth.clamp((dist - 2.5) / 3, 0, 1);
        if (k <= 0) return;
        // Far ones are drawn nearer, or the edge of the world would cut them off.
        float size = (float) Math.min(dist, 40) * 0.016F;
        if (dist > 40) d = d.scale(40 / dist);
        Matrix4f m = e.getPoseStack().last().pose();
        Vector3f l = cam.getLeftVector(), u = cam.getUpVector();
        var buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(GlowTypes.THROUGH);
        diamond(vc, m, d, l, u, size * 2.3F, 0.16F * k);
        diamond(vc, m, d, l, u, size * 1.35F, 0.32F * k);
        diamond(vc, m, d, l, u, size * 0.8F, 0.95F * k);
        buf.endBatch(GlowTypes.THROUGH);
    }

    private static void diamond(VertexConsumer vc, Matrix4f m, Vec3 q, Vector3f l, Vector3f u, float s, float a) {
        float[][] c = {{0, -1.35F}, {1, 0}, {0, 1.35F}, {-1, 0}};
        for (float[] v : c) {
            float x = v[0] * s, y = v[1] * s;
            vc.vertex(m, (float) q.x + l.x() * x + u.x() * y, (float) q.y + l.y() * x + u.y() * y, (float) q.z + l.z() * x + u.z() * y).color(1F, 0.72F, 0.26F, a).endVertex();
        }
    }
}
