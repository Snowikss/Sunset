package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.QuestsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A new quest flies in from above, stays for a few seconds and goes away: from then on it is in the book, with a dot until it has been seen there. */
@OnlyIn(Dist.CLIENT)
final class QuestBanner {
    private record Banner(Quests.Quest quest, String head, String title, String text, boolean done) {}

    private static final int W = 176, IN = 450, STAY = 5200, OUT = 400;
    /** One that comes back sooner than this is not new. */
    private static final long FORGET = 20 * 60 * 1000;

    private static final Map<String, Long> known = new HashMap<>();
    /** The most seconds seen for each one that has a deadline: what is left is a share of it. */
    private static final Map<String, Integer> longest = new HashMap<>();
    /** Ids not looked at in the book yet. */
    static final Set<String> unread = new HashSet<>();
    private static final Deque<Banner> queue = new ArrayDeque<>();
    private static Banner shown;
    private static long since;
    private static boolean started;

    static void reset() {
        known.clear();
        unread.clear();
        longest.clear();
        queue.clear();
        shown = null;
        started = false;
    }

    /** The same request with other words is another one only for riddles: the rest of them count time and things in the text. */
    private static String key(Quests.Quest q) {
        return q.id() + "|" + plain(q.title()) + (q.look() == Quests.RIDDLE ? "|" + q.text() : "");
    }

    /** "Something (2 of 3)" without the count. */
    static String plain(String title) {
        return title.replaceAll(" \\(.*\\)$", "");
    }

    static float share(Quests.Quest q) {
        return Mth.clamp(q.seconds() / (float) Math.max(1, longest.getOrDefault(q.id(), q.seconds())), 0, 1);
    }

    static void onPacket(QuestsPacket p, Quests.Quest pinnedBefore) {
        long now = System.currentTimeMillis();
        List<Quests.Quest> fresh = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Quests.Quest q : p.quests()) {
            ids.add(q.id());
            if (q.seconds() > 0) longest.merge(q.id(), q.seconds(), Math::max);
            if (q.look() == Quests.MARK || q.look() == Quests.UNASKED || q.look() == Quests.GOAL_AHEAD || q.look() == Quests.GOAL_DONE || q.id().equals("goal")) continue;
            Long last = known.put(key(q), now);
            if (last == null || now - last > FORGET) fresh.add(q);
        }
        unread.removeIf(id -> !id.startsWith("foe:") && !ids.contains(id));
        longest.keySet().retainAll(ids);
        if (!p.note().isEmpty() && pinnedBefore != null) queue.add(new Banner(pinnedBefore, "Закреплённое задание", p.note(), "", true));
        // What was there before the player came in is not news.
        if (started) {
            fresh.forEach(q -> unread.add(q.id()));
            if (fresh.size() > 2) queue.add(new Banner(fresh.get(0), "Новые задания", "Новых заданий: " + fresh.size(), "Все они в дневнике.", false));
            else for (Quests.Quest q : fresh) queue.add(new Banner(q, head(q), plain(q.title()), q.text(), false));
        }
        started = true;
    }

    /** Killed for the first time. */
    static void foe(Quests.Quest q) {
        unread.add(q.id());
        queue.add(new Banner(q, "Новая запись о врагах", q.title(), q.where(), false));
    }

    private static String head(Quests.Quest q) {
        return q.look() == Quests.EVENT ? "Временное событие" : q.look() >= Quests.GOAL ? "Новая цель" : q.look() == Quests.PLACE ? "Новое место" : q.look() == Quests.RIDDLE ? "Новая загадка" : "Новая просьба";
    }

    static void render(GuiGraphics g, Minecraft mc, int w) {
        long now = System.currentTimeMillis();
        if (shown != null && now - since > IN + STAY + OUT) shown = null;
        if (shown == null) {
            // An open screen would hide it, and the big cards in the middle would lie over it.
            if (queue.isEmpty() || mc.screen != null || QuietHud.crowded(w)) return;
            shown = queue.poll();
            since = now;
        }
        Font font = mc.font;
        List<FormattedCharSequence> text = shown.text.isEmpty() ? List.of() : font.split(Component.literal(shown.text), W - 48);
        // For a place it says where, seen from the Core: this used to be a line in the chat.
        Vec3 at = shown.quest.at();
        String where = shown.done || shown.text.isEmpty() || at == null || shown.quest.look() != Quests.EVENT && shown.quest.look() != Quests.PLACE ? "" : QuestHud.side(at) + ", " + QuestHud.distance(at);
        int lines = Math.min(2, text.size()), h = 32 + lines * 9 + (where.isEmpty() ? 0 : 11) + (shown.done ? 0 : 11);
        // In the middle, but beside the panels of the corner and under the bars of a fight.
        int x = Math.max((w - W) / 2, Math.min(180, w - W - 4)), rest = Math.max(6, Math.max(FightOverlay.bottom, FightOverlay.bars) + 3);
        long t = now - since;
        float in = Mth.clamp(t / (float) IN, 0, 1), out = Mth.clamp((t - IN - STAY) / (float) OUT, 0, 1);
        // comes down a little too far and settles
        float b = in - 1, k = (1 + 2.4F * b * b * b + 1.4F * b * b) * (1 - out * out);
        int y = Math.round(Mth.lerp(k, -h - 8, rest));

        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        UiTheme.panel(g, x, y, W, h);
        float flash = 1 - (t - IN) / 900F;
        if (t > IN && flash > 0) g.fill(x + 1, y + 1, x + W - 1, y + h - 1, (int) (80 * flash) << 24 | 0xFFC870);
        int tx = x + 42, ty = y + 6;
        g.drawString(font, shown.head, tx, ty, shown.done ? 0xFFB8D888 : UiTheme.ASH_DIM, false);
        ty += 11;
        g.drawString(font, font.plainSubstrByWidth(shown.title, W - 48), tx, ty, shown.done ? 0xFFB8D888 : 0xFFFFD27A, false);
        ty += 11;
        for (int i = 0; i < lines; i++, ty += 9) g.drawString(font, text.get(i), tx, ty, shown.quest.look() == Quests.RIDDLE ? 0xFFCDB6E6 : UiTheme.ASH, false);
        if (!where.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(where, W - 48), tx, ty + 2, 0xFFE8A060, false);
            ty += 11;
        }
        if (!shown.done) g.drawString(font, font.plainSubstrByWidth("В дневнике: " + ClientEvents.QUESTS_KEY.getTranslatedKeyMessage().getString(), W - 48), tx, ty + 2, UiTheme.GOLD_DIM, false);
        QuestArt.portrait(g, shown.quest, x + 22, y + h / 2, 32, false, now / 50F);
        g.pose().popPose();
    }

    private QuestBanner() {}
}
