package com.snowikss.fadedworld.client.act1;

import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.StealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/** The screen of act 1: an eye that opens as somebody notices, the time left in the light, the pockets. The panels of act 0 are put away. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class StealthHud implements IGuiOverlay {
    private static final int VIOLET = 0xFFB79AE8, AMBER = 0xFFF0C860, RED = 0xFFE8604A, PALE = 0xFFE9E2F6, GROOVE = 0xB0120C1C;
    private static final Set<String> PUT_AWAY = Set.of("minecraft:player_health", "minecraft:armor_level", "minecraft:food_level", "minecraft:experience_bar", "minecraft:hotbar",
            "fadedworld:faded_hud", "fadedworld:faded_task", "fadedworld:faded_calling", "fadedworld:faded_quests", "fadedworld:faded_marks", "fadedworld:wisp_guard",
            "fadedworld:wisp_key", "fadedworld:ore_guide", "fadedworld:quiet_cards", "fadedworld:darkness_vignette");

    private static StealthPacket now;
    private static long at;
    private static float notice, budget = 1;

    public static void onPacket(StealthPacket p) {
        now = p;
        at = System.currentTimeMillis();
    }

    private static boolean here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && Act1.isHere(mc.level);
    }

    @SubscribeEvent
    public static void putAway(RenderGuiOverlayEvent.Pre e) {
        if (here() && e.getOverlay().id().getPath().equals("crosshair") && Minecraft.getInstance().screen != null) e.setCanceled(true);
        else if (here() && PUT_AWAY.contains(e.getOverlay().id().toString())) e.setCanceled(true);
    }

    /** The bag of act 0 is of no use here, so 1, 2 and 3 are the skills. */
    @SubscribeEvent
    public static void keys(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.START || !here() || mc.screen != null) return;
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) while (mc.options.keyHotbarSlots[i].consumeClick())
            if (i < 3) com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.CallingActionPacket(com.snowikss.fadedworld.network.CallingActionPacket.ACT1 + i));
    }

    /** The eyes of the shadow: the distance is violet, not black. */
    @SubscribeEvent
    public static void sky(ViewportEvent.ComputeFogColor e) {
        if (!here()) return;
        e.setRed(0.10F);
        e.setGreen(0.07F);
        e.setBlue(0.17F);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!here() || now == null || mc.player == null || mc.options.hideGui || mc.screen instanceof TalkScreen || mc.screen instanceof CircleScreen || System.currentTimeMillis() - at > 2000) return;
        StealthPacket p = now;
        Font font = mc.font;
        notice += (p.notice() - notice) * 0.15F;
        budget += (p.budget() - budget) * 0.15F;
        int mood = p.mood() == 2 ? RED : p.mood() == 1 ? AMBER : VIOLET;

        // the edges: gold when the light eats, red in an alarm
        if (p.inside() && p.light() >= 5) edges(g, w, h, 0xFFD890, 0.10F + 0.30F * (1 - budget));
        if (p.mood() == 2) edges(g, w, h, 0xC03020, 0.22F);

        int cx = w / 2, y = 20;
        eye(g, cx, y, notice, mood);
        String word = p.mood() == 2 ? "Тревога! Ещё " + p.seconds() + " с" : p.mood() == 1 ? "Тебя замечают: " + Math.round(p.notice() * 100) + "%"
                : p.notice() > 0.04F ? "На тебя косятся: " + Math.round(p.notice() * 100) + "%" : p.mood() == 3 ? "Настороже ещё " + p.seconds() + " с" : "Тебя не видят";
        plate(g, font, word, cx, y + 14, mood == VIOLET ? PALE : mood);
        if (notice > 0.04F && !Float.isNaN(p.toward())) pointer(g, cx, h / 2, p.toward() - mc.player.getViewYRot(pt), mood, Mth.clamp(notice * 1.6F, 0.25F, 1));

        // in a narrow window the card stands above the line of the pockets
        task(g, mc, font, p, pt, w, h, w / 2 + 150 > w - 174 ? h - 66 : h - 6);
        Notes.render(g, mc, w);

        // what the light does to you, in words, and how much is left
        boolean eats = p.inside() && p.light() >= 5;
        int bw = 150, bx = cx - bw / 2, by = h - 34;
        UiTheme.bar(g, bx, by - 1, bw, 6, budget, budget < 0.25F ? RED : eats ? AMBER : VIOLET);
        String state = eats ? "Свет жжёт! Выдержишь ещё " + p.burn() + " с" : !p.inside() ? "За барьером ты в безопасности" : p.budget() < 0.99F ? "Ты в тени, силы возвращаются" : "Ты в тени";
        plate(g, font, state, cx, by - 12, eats ? budget < 0.25F ? RED : AMBER : PALE);
        // the pockets
        String pockets = "Карманы " + p.carried() + "/" + p.most();
        int pw = font.width(Ink.of(pockets)) + 6 + p.most() * 10, px = cx - pw / 2, py = by - 26;
        g.fill(px - 3, py - 2, px + pw + 1, py + 10, GROOVE);
        g.drawString(font, Ink.of(pockets), px, py, p.carried() > 0 ? AMBER : PALE, false);
        px += font.width(Ink.of(pockets)) + 6;
        for (int i = 0; i < p.most(); i++) {
            UiTheme.disc(g, px + i * 10 + 4, py + 4, 3, i < p.carried() ? AMBER : 0xFF3A3048);
            if (i >= p.carried()) UiTheme.disc(g, px + i * 10 + 4, py + 4, 2, 0xFF140D20);
        }
        skills(g, font, p, cx, h);
        if (!p.hint().isEmpty()) plate(g, font, p.hint(), cx, h / 2 + 14, AMBER);
    }

    private static int oldStock, oldLand, oldHall, lately;
    private static long changed;

    /** Lower right, as the pinned quest of act 0: where to, how far, and one line of progress, the one that has just moved. */
    private static void task(GuiGraphics g, Minecraft mc, Font font, StealthPacket p, float pt, int sw, int sh, int floor) {
        long now = System.currentTimeMillis();
        if (p.stock() != oldStock || p.land() != oldLand || p.hall() != oldHall) {
            lately = p.hall() != oldHall ? 2 : p.stock() != oldStock ? 0 : 1;
            oldStock = p.stock();
            oldLand = p.land();
            oldHall = p.hall();
            changed = now;
        }
        int what = now - changed < 5000 ? lately : p.stock() < p.goal() ? 0 : p.hall() < 100 ? 2 : 1;
        boolean raid = !p.raid().isEmpty() && !p.raid().startsWith("Уровень"); // between raids the level is in the circle
        String line = raid ? p.raid() : what == 0 ? "Вынесено " + Math.min(p.stock(), p.goal()) + " из " + p.goal() : what == 1 ? "Земля " + p.land() + " из " + p.landGoal() : "Ратуша " + p.hall() + "%";
        float part = raid ? p.raidPart() : what == 0 ? p.stock() / (float) Math.max(1, p.goal()) : what == 1 ? p.land() / (float) Math.max(1, p.landGoal()) : p.hall() / 100F;
        int w = sw >= 540 ? 168 : 150, x = sw - w - 6;
        var text = font.split(Ink.of(p.task()), w - 40);
        int h = 26 + text.size() * 10, y = floor - h;
        UiTheme.shade(g, x, y, w, h);
        // the way, in a round window on the left
        double dx = p.tx() - mc.player.getX(), dz = p.tz() - mc.player.getZ();
        int cx = x + 17, cy = y + h / 2 - 5;
        UiTheme.disc(g, cx, cy, 11, UiTheme.SILVER_DIM);
        UiTheme.disc(g, cx, cy, 10, 0xFF1D1430);
        g.pose().pushPose();
        g.pose().translate(cx + 0.5F, cy + 0.5F, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getViewYRot(pt)));
        for (int i = 0; i < 5; i++) g.fill(-i - 1, -6 + i, i + 1, -5 + i, AMBER);
        g.fill(-1, -1, 1, 5, AMBER);
        g.pose().popPose();
        String far = Math.round(Math.hypot(dx, dz)) + " м";
        g.drawString(font, Ink.of(far), cx - font.width(Ink.of(far)) / 2, cy + 14, UiTheme.SILVER, false);
        int tx = x + 34, ty = y + 5;
        for (var l : text) {
            g.drawString(font, l, tx, ty, PALE, false);
            ty += 10;
        }
        g.drawString(font, Ink.of(line), tx, ty + 1, raid ? AMBER : 0xFFA79BBE, false);
        UiTheme.bar(g, tx, ty + 11, w - 40, 4, part, raid ? AMBER : VIOLET);
        String menu = com.snowikss.fadedworld.client.ClientEvents.QUESTS_KEY.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT) + ": круг";
        g.drawString(font, Ink.of(menu), x + w - font.width(Ink.of(menu)), y - 11, 0xFFA79BBE, true);
    }

    private static final String[] SKILLS = {"Уйти во тьму", "Проскользнуть", "Прохлада"};

    /** At the bottom, in place of the hotbar: the key, the name, and how long it still rests. */
    private static void skills(GuiGraphics g, Font font, StealthPacket p, int cx, int h) {
        int n = 0, w = 0, gap = 4;
        for (int i = 0; i < p.skills().length && i < SKILLS.length; i++) if (p.skills()[i] >= 0) {
            n++;
            w += font.width(Ink.of(SKILLS[i])) + 24;
        }
        if (n == 0) return;
        int x = cx - (w + gap * (n - 1)) / 2, y = h - 20;
        for (int i = 0; i < p.skills().length && i < SKILLS.length; i++) {
            int rest = p.skills()[i];
            if (rest < 0) continue;
            int bw = font.width(Ink.of(SKILLS[i])) + 24;
            UiTheme.shade(g, x, y, bw, 15);
            g.drawString(font, Ink.of(String.valueOf(rest == 0 ? i + 1 : rest)), x + 6, y + 4, rest == 0 ? AMBER : 0xFF8A7FA0, false);
            g.drawString(font, Ink.of(SKILLS[i]), x + 20, y + 4, rest == 0 ? PALE : 0xFF6F6585, false);
            x += bw + gap;
        }
    }

    /** Words on a dark strip: they are read over grass and lamps alike. */
    private static void plate(GuiGraphics g, Font font, String text, int cx, int y, int colour) {
        int w = font.width(Ink.of(text));
        g.fill(cx - w / 2 - 3, y - 2, cx + w / 2 + 3, y + 10, GROOVE);
        g.drawString(font, Ink.of(text), cx - w / 2, y, colour, false);
    }

    /** Shut while nobody looks, wide open at the alarm. */
    private static void eye(GuiGraphics g, int cx, int cy, float open, int colour) {
        int half = 16;
        float tall = 1 + 8 * Mth.clamp(open, 0, 1);
        for (int x = -half; x <= half; x++) {
            int e = Math.round(tall * (1 - x * x / (float) (half * half)));
            g.fill(cx + x, cy - e - 1, cx + x + 1, cy + e + 2, GROOVE);
            g.fill(cx + x, cy - e - 1, cx + x + 1, cy - e, colour);
            g.fill(cx + x, cy + e + 1, cx + x + 1, cy + e + 2, colour);
        }
        int r = Math.round(Math.min(tall - 1, 5));
        if (r > 0) UiTheme.disc(g, cx, cy, r, colour);
    }

    /** A short mark around the crosshair, on the side of the one who notices. */
    private static void pointer(GuiGraphics g, int cx, int cy, float turn, int colour, float k) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        int c = (int) (k * 255) << 24 | colour & 0xFFFFFF;
        for (int i = 0; i < 6; i++) g.fill(-i - 1, -44 + i, i + 1, -43 + i, c);
        g.pose().popPose();
    }

    private static void edges(GuiGraphics g, int w, int h, int rgb, float k) {
        int c = (int) (Mth.clamp(k, 0, 1) * 255) << 24 | rgb, none = rgb, d = h / 5;
        g.fillGradient(0, 0, w, d, c, none);
        g.fillGradient(0, h - d, w, h, none, c);
    }
}
