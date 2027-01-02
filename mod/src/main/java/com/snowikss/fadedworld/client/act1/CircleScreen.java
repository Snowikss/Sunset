package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.ShadeHelper;
import com.snowikss.fadedworld.client.ClientEvents;
import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.CallingActionPacket;
import com.snowikss.fadedworld.network.CirclePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * The menu of act 1. A circle of six sectors before a tunnel that turns; a sector opens inside the same circle into a few round tokens,
 * and one sentence below tells about the token under the mouse. The hand with the sign opens it, in full only the first time.
 */
@OnlyIn(Dist.CLIENT)
public final class CircleScreen extends Screen {
    private static final ResourceLocation CIRCLE = gui("circle"), LIT = gui("circle_lit"), TUNNEL = gui("tunnel"), HAND = gui("hand");
    private static final int W = 1100, H = 619, CX = 550, CY = 292, FAR = 640, VIOLET = 0xB79AE8, AMBER = 0xF0C860, PALE = 0xFFD9D0E8, DIM = 0xFFA79BBE;
    /** Left upper corner and size of each lit sector in the picture, as tools/models/act1_menu.py prints them. */
    private static final int[][] BOX = {{443, 74, 215, 167}, {581, 105, 188, 188}, {581, 292, 188, 188}, {443, 344, 215, 167}, {332, 293, 188, 187}, {332, 105, 188, 187}};
    private static final String[] NAMES = {"Дом", "Тени", "Вылазки", "Воспоминания", "Умения", "Запасы"};
    private static final String[] WHERE = {"земля, ратуша и мы", "кто с тобой и чем занят", "за барьер и обратно", "то, что всплыло", "чему ты научишься", "что в карманах и дома"};
    /** Where the tokens lie and how large they are, in the measure of the picture. */
    private static final int ORBIT = 140, TOKEN = 50;
    private static boolean greeted;

    private final int opening;
    private final float[] glow = new float[6], lift = new float[6];
    private final ShadeHelper[] faces = new ShadeHelper[3];
    private List<List<CirclePacket.Token>> pages;
    private int age, chosen = -1, shown = -1, over = -1;
    private float deep;
    private long last;

    private CircleScreen(CirclePacket p) {
        super(Component.literal("Круг"));
        pages = p.pages();
        opening = greeted ? 4 : 16;
        greeted = true;
    }

    private static ResourceLocation gui(String name) {
        return FadedWorld.id("textures/gui/act1/" + name + ".png");
    }

    public static void ask(int what) {
        Net.CHANNEL.sendToServer(new CallingActionPacket(CallingActionPacket.ACT1 + what));
    }

    public static void onPacket(CirclePacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CircleScreen s) s.pages = p.pages();
        else if (mc.screen == null) {
            sound(greeted ? "circle.short" : "circle.open");
            mc.setScreen(new CircleScreen(p));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        age++;
        for (ShadeHelper f : faces) if (f != null) f.tickCount++;
        if (age % 20 == 0) ask(10); // the numbers live
    }

    // ------------------------------------------------------------------ where things are

    private float scale() {
        return height / (float) H;
    }

    private double px(double mx) {
        return (mx - width / 2F) / scale();
    }

    private double py(double my) {
        return my / scale() - CY;
    }

    /** What opens this sector, null = it is open. */
    private String locked(int i) {
        return pages != null && i < pages.size() && pages.get(i).size() == 1 && pages.get(i).get(0).action() == -2 ? pages.get(i).get(0).about() : null;
    }

    private static void padlock(GuiGraphics g, float k, int argb) {
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        g.fill(-9, -18, 9, -14, argb);
        g.fill(-12, -15, -8, -2, argb);
        g.fill(8, -15, 12, -2, argb);
        g.fill(-16, -2, 16, 20, argb);
        g.fill(-18, 0, 18, 18, argb);
        g.fill(-3, 4, 3, 9, 0xFF140D22);
        g.fill(-1, 8, 1, 14, 0xFF140D22);
        g.pose().popPose();
    }

    private List<CirclePacket.Token> tokens() {
        return shown < 0 || pages == null || shown >= pages.size() ? List.of() : pages.get(shown);
    }

    private static double angle(int i, int n) {
        return n == 2 ? Math.PI * i + Math.PI : -Math.PI / 2 + i * Math.PI * 2 / n;
    }

    /** The sector or the token under the mouse, -1 = none. */
    private int under(double mx, double my) {
        if (age < opening) return -1;
        double x = px(mx), y = py(my), r = Math.hypot(x, y);
        if (chosen < 0) return r < 66 || r > 222 ? -1 : Math.floorMod((int) Math.floor((Math.toDegrees(Math.atan2(y, x)) + 120) / 60), 6);
        int n = tokens().size();
        for (int i = 0; i < n; i++) if (Math.hypot(x - Math.cos(angle(i, n)) * ORBIT, y - Math.sin(angle(i, n)) * ORBIT) < TOKEN + 6) return i;
        return -1;
    }

    // ------------------------------------------------------------------ the picture

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.1F, (now - last) / 1000F), time = (age + pt) / 20F, s = scale();
        last = now;
        float in = Mth.clamp((age + pt) / opening, 0, 1), ease = 1 - (1 - in) * (1 - in) * (1 - in);
        deep += ((chosen >= 0 ? 1 : 0) - deep) * Math.min(1, dt * 10);
        if (chosen < 0 && deep < 0.03F) shown = -1;
        int was = over;
        over = under(mx, my);
        if (over != was && over >= 0) sound("circle.over");
        g.fill(0, 0, width, height, (int) (ease * 250) << 24 | 0x0B0813);
        RenderSystem.enableBlend();

        g.pose().pushPose();
        g.pose().translate(width / 2F, CY * s, 0);
        g.pose().scale(s, s, 1);
        // the tunnel turns, fast while the circle opens, and is large enough for the widest screen
        float wide = Math.max(1, width / s / 2 / FAR * 1.1F) * (1.25F - 0.25F * ease);
        g.pose().pushPose();
        g.pose().mulPose(Axis.ZP.rotationDegrees(time * 2.2F - (1 - ease) * 130));
        g.pose().scale(wide, wide, 1);
        g.setColor(0.8F, 0.8F, 0.8F, ease);
        g.blit(TUNNEL, -FAR, -FAR, FAR * 2, FAR * 2, 0, 0, 1024, 1024, 1024, 1024);
        g.pose().popPose();
        motes(g, time, ease, wide);

        float big = 1 + (1 - ease) * 0.5F;
        g.pose().scale(big, big, 1);
        g.setColor(1, 1, 1, ease);
        g.blit(CIRCLE, -CX, -CY, W, H, 0, 0, W, H, W, H);
        for (int i = 0; i < 6; i++) {
            glow[i] += ((chosen < 0 && i == over ? 1 : 0) - glow[i]) * Math.min(1, dt * 10);
            if (glow[i] < 0.01F) continue;
            g.setColor(1, 1, 1, ease * glow[i] * (i == 4 ? 1 : 0.6F) * (0.9F + 0.1F * Mth.sin(time * 3)));
            g.blit(LIT, BOX[i][0] - CX, BOX[i][1] - CY, BOX[i][2], BOX[i][3], i % 3 * 224, i / 3 * 224, BOX[i][2], BOX[i][3], 672, 448);
        }
        g.setColor(1, 1, 1, 1);
        // a chosen sector spreads over the whole ring
        if (deep > 0.02F) ring(g, 68, 68 + 150 * deep, (int) (deep * 238) << 24 | 0x100A1C);
        else for (int i = 0; i < 6; i++) if (locked(i) != null) {
            g.pose().pushPose();
            g.pose().translate(Math.cos(Math.toRadians(-90 + 60 * i)) * 146, Math.sin(Math.toRadians(-90 + 60 * i)) * 146, 0);
            disc(g, 42, 0xA00D0916);
            padlock(g, 1.1F, glow[i] > 0.5F ? 0xFFF0C860 : 0xFFB6A8D0);
            g.pose().popPose();
        }
        halo(g, time, ease);
        for (int i = 0; i < 6; i++) if (glow[i] > 0.05F) sparks(g, -90 + 60 * i, 30, 214, 60, glow[i], time, i == 4 ? AMBER : VIOLET);
        g.pose().popPose();

        if (in < 1 && opening > 4) {
            hand(g, in, s);
            return;
        }
        if (deep > 0.02F) tokens(g, s, dt, time);
        words(g, s);
    }

    /** Dust drawn into the circle along spirals, and embers that go round its rim. */
    private void motes(GuiGraphics g, float time, float k, float wide) {
        g.drawManaged(() -> {
            for (int i = 0; i < 120; i++) {
                float seed = i * 0.61803F % 1, life = (time * (0.05F + 0.05F * (i * 0.37F % 1)) + seed) % 1;
                double r = Mth.lerp(life * life, 600 * wide, 236), a = i * 2.39996 + life * 2.6 + time * 0.04;
                dot(g, r, a, 3 + 4.5F * (i * 0.73F % 1), i % 4 == 0 ? AMBER : i % 3 == 0 ? 0xE9E2F6 : VIOLET, k * 0.8F * Mth.sin(life * Mth.PI));
            }
            for (int i = 0; i < 46; i++) {
                float own = i * 0.4711F % 1, turn = (i % 2 == 0 ? 1 : -1) * (0.10F + 0.16F * own);
                double a = i * 2.39996 + time * turn, r = 231 + 34 * own + 5 * Math.sin(time * 1.3 + i * 2);
                float a1 = k * (0.45F + 0.45F * Mth.sin(time * (1.2F + own) + i));
                for (int t = 0; t < 4; t++) dot(g, r, a - Math.signum(turn) * t * 0.016, 6 - t * 1.2F, i % 3 == 0 ? AMBER : 0xC9AEF2, a1 * (1 - t * 0.25F));
            }
        });
    }

    /** The arcs in the centre live: a bright point runs along them. */
    private void halo(GuiGraphics g, float time, float k) {
        g.drawManaged(() -> {
            for (int i = 0; i < 26; i++) dot(g, 47, time * 1.1 - i * 0.045, 4.2F - i * 0.13F, i < 5 ? 0xFFFFFF : 0xC9B6F2, k * (1 - i / 26F) * 0.9F);
        });
    }

    private void sparks(GuiGraphics g, double degrees, float spread, float from, float reach, float k, float time, int rgb) {
        g.drawManaged(() -> {
            for (int i = 0; i < 22; i++) {
                float life = (time * (0.5F + 0.4F * (i * 0.37F % 1)) + i * 0.618F) % 1;
                double a = Math.toRadians(degrees + ((i * 0.7548F % 1) * 2 - 1) * spread + Math.sin(time + i) * 2);
                dot(g, from + reach * life, a, 5.5F * (1 - life) + 1.5F, i % 3 == 0 ? 0xFFF0D0 : rgb, k * (1 - life));
            }
        });
    }

    private static void dot(GuiGraphics g, double r, double a, float size, int rgb, float k) {
        int alpha = (int) (Mth.clamp(k, 0, 1) * 255);
        if (alpha < 5) return;
        int x = (int) Math.round(Math.cos(a) * r), y = (int) Math.round(Math.sin(a) * r), h = Math.max(1, Math.round(size / 2));
        g.fill(x - h, y - h, x + h, y + h, alpha << 24 | rgb);
        if (h > 1) g.fill(x - h * 2, y - h * 2, x + h * 2, y + h * 2, alpha / 7 << 24 | rgb);
    }

    private static void ring(GuiGraphics g, float in, float out, int argb) {
        g.drawManaged(() -> {
            int o = Math.round(out);
            for (int y = -o; y < o; y++) {
                float d = y + 0.5F;
                int x1 = Math.round((float) Math.sqrt(Math.max(0, out * out - d * d)));
                if (Math.abs(d) >= in) g.fill(-x1, y, x1, y + 1, argb);
                else {
                    int x0 = Math.round((float) Math.sqrt(in * in - d * d));
                    g.fill(-x1, y, -x0, y + 1, argb);
                    g.fill(x0, y, x1, y + 1, argb);
                }
            }
        });
    }

    /** Large before the eyes at first, then drawn up to its place on the circle. */
    private void hand(GuiGraphics g, float in, float s) {
        float k = Mth.clamp(in * 1.3F - 0.2F, 0, 1);
        k = k * k * (3 - 2 * k);
        float size = Mth.lerp(k, height / 110F, s);
        g.pose().pushPose();
        g.pose().translate(width / 2F, Mth.lerp(k, height * 0.52F, 32 * s), 50);
        g.pose().scale(size, size, 1);
        g.setColor(1, 1, 1, Mth.clamp(in * 5, 0, 1) * (1 - k * 0.6F));
        g.blit(HAND, -32, -28, 64, 56, 0, 0, 64, 56, 64, 56);
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    private void tokens(GuiGraphics g, float s, float dt, float time) {
        List<CirclePacket.Token> list = tokens();
        int n = list.size();
        for (int i = 0; i < n && i < lift.length; i++) {
            CirclePacket.Token t = list.get(i);
            boolean hot = chosen >= 0 && over == i;
            lift[i] += ((hot ? 1 : 0) - lift[i]) * Math.min(1, dt * 12);
            double a = angle(i, n) - (1 - deep) * 0.7;
            float x = width / 2F + (float) Math.cos(a) * ORBIT * s * deep, y = (CY + (float) Math.sin(a) * ORBIT * deep) * s, up = (0.4F + 0.6F * deep) * (1 + 0.1F * lift[i]);
            int rim = t.action() >= 0 ? AMBER : VIOLET, alpha = (int) (deep * 255) << 24;
            boolean shut = t.sign().equals("?") || t.sign().equals("lock");
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().pushPose();
            g.pose().scale(s * up, s * up, 1);
            disc(g, TOKEN + 2, alpha | (shut ? 0x3A2F50 : hot ? 0xB6A8D0 : 0x5E4F7C));
            disc(g, TOKEN, alpha | 0x140D22);
            disc(g, TOKEN - 7, alpha | (hot ? 0x3A2B5A : 0x21172F));
            if (t.part() >= 0) g.drawManaged(() -> {
                for (int k = 0; k < 90; k++) dot(g, TOKEN - 3.5, -Math.PI / 2 + k * Math.PI / 45, 4, k < t.part() * 90 ? AMBER : 0x3A3048, k < t.part() * 90 ? deep : deep * 0.5F);
            });
            if (lift[i] > 0.05F) sparks(g, 0, 180, TOKEN, 26, lift[i], time, rim);
            g.pose().popPose();
            sign(g, t, (TOKEN - 7) * s * up, shut);
            g.pose().popPose();
            if (deep > 0.6F) {
                Component name = Ink.of(t.title());
                g.drawString(font, name, Math.round(x - font.width(name) / 2F), Math.round(y + (TOKEN + 5) * s * up), hot ? 0xFF000000 | AMBER : shut ? DIM : PALE, true);
            }
        }
    }

    private static void disc(GuiGraphics g, int r, int argb) {
        g.drawManaged(() -> UiTheme.disc(g, 0, 0, r, argb));
    }

    private void sign(GuiGraphics g, CirclePacket.Token t, float r, boolean shut) {
        if (deep < 0.5F) return;
        if (t.sign().equals("lock")) padlock(g, r / 34, 0xFF8C7BB0);
        else if (t.sign().startsWith("shade:")) {
            int k = t.sign().charAt(6) - '0';
            if (faces[k] == null) faces[k] = List.of(ModEntities.SHADE_GARDENER, ModEntities.SHADE_SCOUT, ModEntities.SHADE_PORTER).get(k).get().create(minecraft.level);
            ShadeHelper who = faces[k];
            if (who != null) InventoryScreen.renderEntityInInventoryFollowsMouse(g, 0, Math.round(r * 0.9F), Math.max(4, Math.round(r * 1.75F / Math.max(1.7F, who.getBbHeight()))), (float) Math.sin(age * 0.05 + k) * 20, 0, who);
        } else if (t.sign().startsWith("icon:")) {
            int size = Math.round(r * 1.45F);
            StealthHud.icon(g, t.sign().charAt(5) - '0', -size / 2, -size / 2, size, 1);
        } else if (t.sign().startsWith("item:")) {
            float k = r * 1.25F / 16;
            g.pose().pushPose();
            g.pose().scale(k, k, 1);
            g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(t.sign().substring(5)))), -8, -8);
            g.pose().popPose();
        } else {
            Component c = Ink.big(t.sign());
            float k = Math.min(1.3F, r * 1.5F / Math.max(8, font.width(c)));
            g.pose().pushPose();
            g.pose().scale(k, k, 1);
            g.pose().translate(-font.width(c) / 2F, -5.5F, 0);
            g.drawString(font, c, 0, 0, shut ? 0xFF6F6585 : PALE, false);
            g.pose().popPose();
        }
    }

    /** The plate under the circle: where a sector leads; inside one, its name or what a click on a token does. */
    private void words(GuiGraphics g, float s) {
        int cx = width / 2, mid = Math.round(561 * s);
        List<CirclePacket.Token> list = tokens();
        boolean token = chosen >= 0 && over >= 0 && over < list.size() && !list.get(over).about().isEmpty();
        int i = chosen >= 0 ? chosen : over;
        if (i < 0) return;
        String by = chosen < 0 ? locked(i) : null;
        Component name = Ink.big(NAMES[i]), line = token ? Ink.of(list.get(over).about()) : chosen < 0 ? Ink.of(by == null ? WHERE[i] : by) : null;
        if (line == null) {
            g.drawString(font, name, cx - font.width(name) / 2, mid - 6, PALE, true);
            return;
        }
        int w = Math.max(token ? 0 : font.width(name), font.width(line)) + 24, h = token ? 19 : 32, y = Math.min(mid - h / 2, height - h - 3);
        UiTheme.shade(g, cx - w / 2, y, w, h);
        if (!token) g.drawString(font, name, cx - font.width(name) / 2, y + 5, by == null ? 0xFF000000 | AMBER : DIM, true);
        g.drawString(font, line, cx - font.width(line) / 2, y + h - 13, token && list.get(over).action() >= 0 ? 0xFF000000 | AMBER : PALE, false);
    }

    // ------------------------------------------------------------------ the hands

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = under(mx, my);
        if (button == 1 || chosen >= 0 && Math.hypot(px(mx), py(my)) < 64) {
            back();
            return true;
        }
        if (chosen < 0) {
            if (i >= 0 && locked(i) == null) choose(i);
            else if (i >= 0) sound("circle.lock");
            return true;
        }
        if (i < 0) {
            if (Math.hypot(px(mx), py(my)) > 235) back();
            return true;
        }
        int what = tokens().get(i).action();
        if (what < 0) return true;
        sound("circle.pick");
        ask(what);
        // a scene is looked at, not read
        if (what == 20 || what >= 40) onClose();
        return true;
    }

    private void back() {
        if (chosen < 0) onClose();
        else choose(-1);
    }

    /** For the tests too. */
    public void choose(int i) {
        sound(i < 0 ? "circle.back" : "circle.pick");
        chosen = i;
        if (i >= 0) {
            shown = i;
            java.util.Arrays.fill(lift, 0);
        }
    }

    private static void sound(String name) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.act1(name), 1, 0.8F));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && chosen >= 0) {
            choose(-1);
            return true;
        }
        if (ClientEvents.QUESTS_KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key >= 49 && key <= 54 && chosen < 0 && age >= opening && locked(key - 49) == null) {
            choose(key - 49);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
