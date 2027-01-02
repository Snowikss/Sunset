package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.CallingActionPacket;
import com.snowikss.fadedworld.network.CirclePacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** The menu of act 1: a hand with a sign, the circle that opens out of it, six sectors, and a page beside it for the chosen one. */
@OnlyIn(Dist.CLIENT)
public final class CircleScreen extends Screen {
    private static final ResourceLocation CIRCLE = FadedWorld.id("textures/gui/act1/circle.png"), LIT = FadedWorld.id("textures/gui/act1/circle_lit.png"), HAND = FadedWorld.id("textures/gui/act1/hand.png");
    private static final int W = 1100, H = 619, CX = 550, CY = 292, VIOLET = 0xFFB79AE8, AMBER = 0xFFF0C860, PALE = 0xFFE9E2F6, DIM = 0xFFA79BBE;
    /** Left upper corner and size of each lit sector in the picture, as tools/models/act1_menu.py prints them. */
    private static final int[][] BOX = {{443, 74, 215, 167}, {581, 105, 188, 188}, {581, 292, 188, 188}, {443, 344, 215, 167}, {332, 293, 188, 187}, {332, 105, 188, 187}};
    private static final String[] NAMES = {"Дом", "Тени", "Вылазки", "Воспоминания", "Умения", "Запасы"};
    private static final int OPEN = 14;

    private record Row(int y, int h, int action) {}

    private List<List<CirclePacket.Line>> pages;
    private final float[] glow = new float[6];
    private final List<Row> rows = new ArrayList<>();
    private int age, chosen = -1, over = -1;
    private float aside;
    private long last;

    private CircleScreen(CirclePacket p) {
        super(Component.literal("Круг"));
        pages = p.pages();
    }

    public static void ask(int what) {
        Net.CHANNEL.sendToServer(new CallingActionPacket(CallingActionPacket.ACT1 + what));
    }

    public static void onPacket(CirclePacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CircleScreen s) s.pages = p.pages();
        else if (mc.screen == null) {
            mc.setScreen(new CircleScreen(p));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5F, 0.8F));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        age++;
        // the numbers on the pages live
        if (age % 20 == 0) ask(10);
    }

    private float scale() {
        return height / (float) H;
    }

    private float left() {
        return width / 2F - CX * scale() - aside * Math.min(width * 0.2F, 110);
    }

    private int sector(double mx, double my) {
        if (age < OPEN) return -1;
        double x = (mx - left()) / scale() - CX, y = my / scale() - CY, r = Math.hypot(x, y);
        if (r < 66 || r > 222) return -1;
        return Math.floorMod((int) Math.floor((Math.toDegrees(Math.atan2(y, x)) + 90 + 30) / 60), 6);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.1F, (now - last) / 1000F);
        last = now;
        aside += ((chosen >= 0 ? 1 : 0) - aside) * Math.min(1, dt * 9);
        float in = Mth.clamp((age + pt) / OPEN, 0, 1), ease = 1 - (1 - in) * (1 - in) * (1 - in), s = scale();
        g.fill(0, 0, width, height, (int) (ease * 236) << 24 | 0x0B0813);
        over = sector(mx, my);

        float big = 1 + (1 - ease) * 0.9F;
        g.pose().pushPose();
        g.pose().translate(left() + CX * s, CY * s, 0);
        g.pose().scale(s * big, s * big, 1);
        g.pose().translate(-CX, -CY, 0);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, ease);
        g.blit(CIRCLE, 0, 0, W, H, 0, 0, W, H, W, H);
        // the cave goes on at both sides as in a mirror: the circle moves aside, and some screens are very wide
        RenderSystem.disableCull();
        for (int edge : new int[]{0, W * 2}) {
            g.pose().pushPose();
            g.pose().translate(edge, 0, 0);
            g.pose().scale(-1, 1, 1);
            g.blit(CIRCLE, 0, 0, W, H, 0, 0, W, H, W, H);
            g.pose().popPose();
        }
        RenderSystem.enableCull();
        for (int i = 0; i < 6; i++) {
            glow[i] += ((i == over || i == chosen ? 1 : 0) - glow[i]) * Math.min(1, dt * 10);
            if (glow[i] < 0.01F) continue;
            g.setColor(1, 1, 1, ease * glow[i] * (i == 4 ? 1 : 0.55F) * (0.9F + 0.1F * Mth.sin((age + pt) * 0.15F)));
            g.blit(LIT, BOX[i][0], BOX[i][1], BOX[i][2], BOX[i][3], i % 3 * 224, i / 3 * 224, BOX[i][2], BOX[i][3], 672, 448);
        }
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
        sparks(g, s, ease, pt);

        // the hand: large before the eyes at first, then drawn up to its place on the circle
        if (in < 1) {
            float k = Mth.clamp(in * 1.25F, 0, 1);
            k = k * k * (3 - 2 * k);
            float hs = Mth.lerp(k, height / 110F, s), hx = Mth.lerp(k, width / 2F, left() + CX * s), hy = Mth.lerp(k, height * 0.52F, 32 * s);
            g.pose().pushPose();
            g.pose().translate(hx, hy, 50);
            g.pose().scale(hs, hs, 1);
            g.setColor(1, 1, 1, Mth.clamp(in * 5, 0, 1) * (1 - k * 0.6F));
            g.blit(HAND, -32, -28, 64, 56, 0, 0, 64, 56, 64, 56);
            g.setColor(1, 1, 1, 1);
            g.pose().popPose();
            return;
        }
        String name = over >= 0 ? NAMES[over] : chosen >= 0 ? NAMES[chosen] : "";
        g.drawCenteredString(font, name, Math.round(left() + CX * s), Math.round(560 * s) - 4, over >= 0 ? AMBER : PALE);
        if (chosen >= 0 && aside > 0.5F) page(g, mx, my);
    }

    /** Embers that rise slowly in front of the circle. */
    private void sparks(GuiGraphics g, float s, float k, float pt) {
        for (int i = 0; i < 26; i++) {
            float t = ((age + pt) * (0.0022F + i % 5 * 0.0007F) + i * 0.618F) % 1;
            int x = (int) ((i * 0.3819F % 1) * width + Mth.sin(t * 9 + i) * 8), y = (int) (height * (1.05F - t * 1.1F)), a = (int) (k * Mth.sin(t * Mth.PI) * 150);
            if (a > 4) g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, a << 24 | (i % 3 == 0 ? 0xF0C890 : 0xB79AE8));
        }
    }

    private void page(GuiGraphics g, int mx, int my) {
        rows.clear();
        if (pages == null || chosen >= pages.size()) return;
        int w = Mth.clamp(width * 36 / 100, 150, 230), x = width - w - 12, tall = 24;
        List<CirclePacket.Line> lines = pages.get(chosen);
        for (CirclePacket.Line l : lines) tall += font.split(Component.literal(l.text()), w - 24).size() * 10 + (l.action() >= 0 ? 12 : 5);
        int y = Math.max(8, (height - tall) / 2);
        g.fill(x, y, x + w, y + tall + 6, 0xE8120C1C);
        g.fill(x, y, x + w, y + 1, VIOLET);
        g.fill(x, y + tall + 5, x + w, y + tall + 6, VIOLET);
        for (int cx : new int[]{x - 1, x + w - 2}) for (int cy : new int[]{y - 1, y + tall + 4}) g.fill(cx, cy, cx + 3, cy + 3, PALE);
        g.drawCenteredString(font, NAMES[chosen], x + w / 2, y + 7, PALE);
        y += 22;
        for (CirclePacket.Line l : lines) {
            List<FormattedCharSequence> parts = font.split(Component.literal(l.text()), w - 24);
            int h = parts.size() * 10 + 7;
            boolean button = l.action() >= 0, hot = button && mx >= x + 7 && mx < x + w - 7 && my >= y && my < y + h;
            if (button) {
                g.fill(x + 7, y, x + w - 7, y + h, hot ? 0xFF3C2C5C : 0xFF241A38);
                g.fill(x + 7, y, x + 8, y + h, hot ? AMBER : VIOLET);
                rows.add(new Row(y, h, l.action()));
            }
            for (int i = 0; i < parts.size(); i++) g.drawString(font, parts.get(i), x + 12, y + (button ? 4 : 1) + i * 10, button ? hot ? AMBER : PALE : DIM, false);
            y += parts.size() * 10 + (button ? 12 : 5);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int w = Mth.clamp(width * 36 / 100, 150, 230), x = width - w - 12;
        if (chosen >= 0 && mx >= x) {
            for (Row r : rows) if (my >= r.y && my < r.y + r.h) {
                click();
                ask(r.action);
                // a scene is looked at, not read
                if (r.action == 20 || r.action >= 40) onClose();
                return true;
            }
            return true;
        }
        choose(sector(mx, my));
        return true;
    }

    /** For the tests too. */
    public void choose(int i) {
        if (i == chosen) i = -1;
        if (i >= 0) click();
        chosen = i;
        rows.clear();
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_HIT, 0.9F, 0.7F));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key >= org.lwjgl.glfw.GLFW.GLFW_KEY_1 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_6 && age >= OPEN) {
            choose(key - org.lwjgl.glfw.GLFW.GLFW_KEY_1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
