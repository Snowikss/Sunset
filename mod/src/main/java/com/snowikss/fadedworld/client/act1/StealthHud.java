package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.network.StealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
    private static final int AMBER = 0xFFF2C472, PALE = 0xFFE4DCF2;
    private static final Set<String> PUT_AWAY = Set.of("minecraft:player_health", "minecraft:armor_level", "minecraft:food_level", "minecraft:experience_bar", "minecraft:hotbar",
            "fadedworld:faded_hud", "fadedworld:faded_task", "fadedworld:faded_calling", "fadedworld:faded_quests", "fadedworld:faded_marks", "fadedworld:wisp_guard",
            "fadedworld:wisp_key", "fadedworld:ore_guide", "fadedworld:quiet_cards", "fadedworld:darkness_vignette");

    private static StealthPacket now;
    private static long at;

    /** In the light, where one tiptoes: for the music. */
    public static String hint() {
        return now == null ? "" : now.hint();
    }

    public static boolean inLight() {
        return now != null && now.inside();
    }

    /** 0..1: the village is awake; its flames stand high. */
    public static float alarm() {
        return awake;
    }

    private static float awake;

    /** Goes on also while the screen itself is hidden. */
    static void tick() {
        StealthPacket p = puppet != null ? puppet : now;
        awake += ((here() && p != null && p.mood() == 2 ? 1 : 0) - awake) * 0.07F;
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

    private static final Brush brush = new Brush();
    private static final HudPicture pic = new HudPicture(brush);
    private static long last;
    private static int oldStock, oldLand, oldHall, lately, oldCarried;
    private static long changed;
    /** For filming: shown in place of what the server says. */
    public static StealthPacket puppet;
    private static final int[] REST = {45, 18, 60};
    private static final net.minecraft.resources.ResourceLocation ICONS = FadedWorld.id("textures/gui/act1/icons.png");

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!here() || now == null || mc.player == null || mc.options.hideGui || mc.screen instanceof TalkScreen || mc.screen instanceof CircleScreen || System.currentTimeMillis() - at > 2000 && puppet == null) return;
        Arts.screen(g, pt, w, h);
        StealthPacket p = puppet != null ? puppet : now;
        long time = System.nanoTime();
        float dt = CircleScreen.film > 0 ? CircleScreen.film : Math.min(0.1F, (time - last) / 1e9F), s = h / (float) Drawing.H, mid = w / 2F;
        last = time;

        pic.half = w / s / 2;
        pic.mood = p.mood();
        pic.notice = p.notice();
        pic.toward = Float.isNaN(p.toward()) ? Float.NaN : (float) Math.toRadians(p.toward() - mc.player.getViewYRot(pt));
        pic.budget = p.budget();
        pic.inside = p.inside();
        pic.eats = p.inside() && p.light() >= 5;
        pic.full = p.carried() / (float) Math.max(1, p.most());
        pic.packed = p.carried() >= p.most();
        if (p.carried() != oldCarried) {
            if (p.carried() > oldCarried) pic.fill();
            oldCarried = p.carried();
        }
        int n = Math.min(p.skills().length, REST.length), known = 0;
        if (pic.rest.length != n) pic.rest = new float[n];
        for (int i = 0; i < n; i++) {
            pic.rest[i] = p.skills()[i] <= 0 ? p.skills()[i] : Math.min(1, p.skills()[i] / (float) REST[i]);
            if (p.skills()[i] >= 0) known++;
        }
        // the card tells of one line of the work: the one that has just moved
        if (p.stock() != oldStock || p.land() != oldLand || p.hall() != oldHall) {
            lately = p.hall() != oldHall ? 2 : p.stock() != oldStock ? 0 : 1;
            oldStock = p.stock();
            oldLand = p.land();
            oldHall = p.hall();
            changed = System.currentTimeMillis();
        }
        int what = System.currentTimeMillis() - changed < 5000 ? lately : p.stock() < p.goal() ? 0 : p.hall() < 100 ? 2 : 1;
        pic.raid = !p.raid().isEmpty() && !p.raid().startsWith("Уровень"); // between raids the level is in the circle
        String line = pic.raid ? p.raid() : what == 0 ? "Вынесено " + Math.min(p.stock(), p.goal()) + " из " + p.goal() : what == 1 ? "Земля " + Math.min(p.land(), p.landGoal()) + " из " + p.landGoal() : "Ратуша " + p.hall() + "%";
        pic.part = pic.raid ? p.raidPart() : what == 0 ? p.stock() / (float) Math.max(1, p.goal()) : what == 1 ? p.land() / (float) Math.max(1, p.landGoal()) : p.hall() / 100F;
        double dx = p.tx() - mc.player.getX(), dz = p.tz() - mc.player.getZ();
        pic.way = (float) (Math.atan2(-dx, dz) - Math.toRadians(mc.player.getViewYRot(pt)));
        var task = Ink.split(p.task(), 17, HudPicture.CARD - 98);
        pic.cardX = pic.half - 14 - HudPicture.CARD;
        pic.card = !p.task().isEmpty() || pic.raid; // nothing to do: no card
        pic.cardY = HudPicture.FLOOR - 14 - (pic.card ? Math.max(92, 58 + task.size() * 21) : 0);
        boolean note = Notes.place(pic, mc);
        pic.step(dt);
        brush.paint(g, 0, pic::draw);

        // the words
        String word = p.mood() == 2 ? "Тревога " + p.seconds() : p.mood() == 3 ? "Ищут " + p.seconds() : "";
        Ink.draw(g, word, mid, (HudPicture.EYE + 49 + Drawing.CY) * s, 18, p.mood() == 2 ? 0xFFFF8A70 : PALE, pic.eyeSeen(), 0.5F);
        Ink.draw(g, "Сила тени", mid, (HudPicture.BAR + Drawing.CY) * s, 14, 0xFFF4ECFF, pic.barSeen(), 0.5F);
        Ink.draw(g, p.carried() + "/" + p.most(), (88 * s), (HudPicture.BAG + 10 + Drawing.CY) * s, 21, pic.packed ? AMBER : PALE, 1, 0);
        for (int i = 0, k = 0; i < n; i++) {
            int rest = p.skills()[i];
            if (rest < 0) continue;
            float x = mid + HudPicture.skillX(k++, known) * s, y = (HudPicture.SKILL + Drawing.CY) * s;
            if (rest > 0) Ink.draw(g, String.valueOf(rest), x, y, 18, PALE, 1, 0.5F);
            else Ink.draw(g, String.valueOf(i + 1), x + 21 * s, y + 19 * s, 15, 0xFFCFC4E2, 1, 0.5F);
        }
        if (pic.card) {
            float tx = mid + (pic.cardX + 76) * s, ty = pic.cardY + 21;
            for (int i = 0; i < task.size(); i++) Ink.draw(g, task.get(i), Ink.height(17), tx, (ty + i * 21 + Drawing.CY) * s, PALE, 1, 0);
            Ink.draw(g, line, tx, (HudPicture.FLOOR - 44 + Drawing.CY) * s, 15, pic.raid ? AMBER : 0xFFB4A8CC, 1, 0);
            Ink.draw(g, Math.round(Math.hypot(dx, dz)) + " м", mid + (pic.cardX + 40) * s, ((pic.cardY + HudPicture.FLOOR - 14) / 2 + 29 + Drawing.CY) * s, 14, PALE, 1, 0.5F);
        }
        String menu = com.snowikss.fadedworld.client.ClientEvents.QUESTS_KEY.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT) + ": круг";
        Ink.draw(g, menu, mid + (pic.half - 16) * s, (pic.cardY - 13 + Drawing.CY) * s, 17, 0xFFD2C8E6, 1, 1);
        if (note) Notes.words(g, pic, s);
        Ink.draw(g, p.hint(), mid, h / 2F + 40 * s, 18, AMBER, 1, 0.5F);
    }

    /** 0 hide, 1 dash, 2 cool, 3 the bag, 4 the light; drawn by tools/models/act1_icons.py. */
    static void icon(GuiGraphics g, int i, int x, int y, int size, float k) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(k, k, k, 1);
        g.blit(ICONS, x, y, size, size, i * 32, 0, 32, 32, 160, 32);
        g.setColor(1, 1, 1, 1);
    }
}
