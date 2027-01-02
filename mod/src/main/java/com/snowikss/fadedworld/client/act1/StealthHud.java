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
    private static final int VIOLET = 0xFFB79AE8, AMBER = 0xFFF0C860, RED = 0xFFE8604A, PALE = 0xFFD9D0E8, GROOVE = 0xB0120C1C;
    private static final Set<String> PUT_AWAY = Set.of("minecraft:player_health", "minecraft:armor_level", "minecraft:food_level", "minecraft:experience_bar", "minecraft:hotbar",
            "fadedworld:faded_hud", "fadedworld:faded_task", "fadedworld:faded_calling", "fadedworld:faded_quests", "fadedworld:faded_marks", "fadedworld:wisp_guard",
            "fadedworld:wisp_key", "fadedworld:ore_guide", "fadedworld:quiet_cards", "fadedworld:darkness_vignette");

    private static StealthPacket now;
    private static long at;
    private static float notice, budget = 1;

    /** In the light, where one tiptoes: for the music. */
    public static boolean inLight() {
        return now != null && now.inside();
    }

    public static void onPacket(StealthPacket p) {
        if (now != null && p.mood() != now.mood()) {
            // eyes on you; or nobody looks for you any more
            String what = p.mood() == 1 && now.mood() != 2 ? "notice" : p.mood() == 0 && now.mood() >= 2 ? "calm" : null;
            if (what != null) Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.snowikss.fadedworld.registry.ModSounds.act1(what), 1, 0.8F));
        }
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

        int cx = w / 2, y = 18;
        // where nobody can see you there is nothing to say about it
        if (p.inside() || p.mood() != 0 || p.notice() > 0.04F) {
            eye(g, cx, y, notice, mood);
            String word = p.mood() == 2 ? "Тревога, " + p.seconds() + " с" : p.mood() == 1 || p.notice() > 0.04F ? Math.round(p.notice() * 100) + "%" : p.mood() == 3 ? "Ищут, " + p.seconds() + " с" : "";
            if (!word.isEmpty()) g.drawCenteredString(font, Ink.of(word), cx, y + 13, mood == VIOLET ? PALE : mood);
        }
        if (notice > 0.04F && !Float.isNaN(p.toward())) pointer(g, cx, h / 2, p.toward() - mc.player.getViewYRot(pt), mood, Mth.clamp(notice * 1.6F, 0.25F, 1));

        task(g, mc, font, p, pt, w, h, h - 6);
        Notes.render(g, mc, w);
        bag(g, font, p, h);
        skills(g, font, p, cx, h);
        // how long the light can still be borne: only while it matters
        if (p.inside() || budget < 0.985F) {
            boolean eats = p.inside() && p.light() >= 5, low = budget < 0.25F;
            int bw = 92, bx = cx - bw / 2 + 7, by = h - 44;
            icon(g, 4, bx - 17, by - 5, 14, low && System.currentTimeMillis() / 250 % 2 == 0 ? 0.5F : eats ? 1 : 0.55F);
            UiTheme.bar(g, bx, by - 3, bw, 11, budget, low ? 0xFFA84434 : eats ? 0xFFA87C38 : 0xFF6E55A0);
            var name = Ink.of("Сила тени");
            g.pose().pushPose();
            g.pose().translate(bx + bw / 2F, by - 1, 0);
            g.pose().scale(0.8F, 0.8F, 1);
            g.drawString(font, name, -font.width(name) / 2, 0, PALE, false);
            g.pose().popPose();
        }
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

    private static final net.minecraft.resources.ResourceLocation ICONS = FadedWorld.id("textures/gui/act1/icons.png");
    private static final int[] REST = {45, 18, 60};

    /** 0 hide, 1 dash, 2 cool, 3 the bag, 4 the light; drawn by tools/models/act1_icons.py. */
    static void icon(GuiGraphics g, int i, int x, int y, int size, float k) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(k, k, k, 1);
        g.blit(ICONS, x, y, size, size, i * 32, 0, 32, 32, 160, 32);
        g.setColor(1, 1, 1, 1);
    }

    private static int oldCarried;
    private static long bumped;

    /** Lower left: the bag and how full it is; it hops when something falls into it. */
    private static void bag(GuiGraphics g, Font font, StealthPacket p, int h) {
        long now = System.currentTimeMillis();
        if (p.carried() != oldCarried) {
            oldCarried = p.carried();
            bumped = now;
        }
        float hop = Math.max(0, 1 - (now - bumped) / 350F);
        icon(g, 3, 8, h - 32 - Math.round(4 * Mth.sin(hop * Mth.PI)), 24, 1);
        g.drawString(font, Ink.of(p.carried() + "/" + p.most()), 36, h - 21, p.carried() >= p.most() ? AMBER : PALE, true);
    }

    /** At the bottom, in place of the hotbar: a round picture for each skill with its key; while it rests, the seconds, and the rim fills again. */
    private static void skills(GuiGraphics g, Font font, StealthPacket p, int cx, int h) {
        int n = 0;
        for (int i = 0; i < p.skills().length && i < REST.length; i++) if (p.skills()[i] >= 0) n++;
        int x = cx - (n * 30 - 30) / 2, y = h - 19;
        for (int i = 0; i < p.skills().length && i < REST.length; i++) {
            int rest = p.skills()[i];
            if (rest < 0) continue;
            UiTheme.disc(g, x, y, 13, rest == 0 ? UiTheme.SILVER : UiTheme.SILVER_DIM);
            UiTheme.disc(g, x, y, 12, 0xFF1A1228);
            icon(g, i, x - 8, y - 8, 16, rest == 0 ? 1 : 0.35F);
            if (rest > 0) {
                int full = Math.round((1 - rest / (float) REST[i]) * 40);
                for (int k = 0; k < full; k++) {
                    double a = -Math.PI / 2 + k * Math.PI / 20;
                    int dx = (int) Math.round(Math.cos(a) * 12.5), dy = (int) Math.round(Math.sin(a) * 12.5);
                    g.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, VIOLET);
                }
                g.drawCenteredString(font, Ink.of(String.valueOf(rest)), x, y - 4, PALE);
            } else {
                UiTheme.disc(g, x + 10, y + 9, 5, 0xFF1A1228);
                g.drawCenteredString(font, Ink.of(String.valueOf(i + 1)), x + 11, y + 5, 0xFFA79BBE);
            }
            x += 30;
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
