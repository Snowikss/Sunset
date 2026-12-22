package com.snowikss.fadedworld.client;

import com.mojang.logging.LogUtils;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Main menu of the Faded World: a dark sky over a dead horizon, a dim Core breathing in the middle,
 * embers drifting up, the logo, and a short column of buttons.
 */
@OnlyIn(Dist.CLIENT)
public class FadedTitleScreen extends Screen {
    public static final ResourceLocation LOGO = FadedWorld.id("textures/gui/logo.png");
    private static final int LOGO_W = 512, LOGO_H = 128;
    private static boolean firstOpen = true;

    private record Ember(float x, float y, float speed, float sway, float phase, int size) {}

    private final List<Ember> embers = new ArrayList<>();
    private final Random random = new Random();
    private int[] horizon = new int[0];
    private int[][] stars = new int[0][];
    private final long openedAt = System.currentTimeMillis();
    private final boolean fadeIn;

    public FadedTitleScreen() {
        super(Component.literal("Угасший мир"));
        fadeIn = firstOpen;
        firstOpen = false;
    }

    @Override
    protected void init() {
        int bw = 180, bh = 20, gap = 4;
        int x = width / 2 - bw / 2;
        int y = (int) (height * 0.58);
        addRenderableWidget(new UiTheme.FadedButton(x, y, bw, bh, Component.literal("Одиночная игра"),
                b -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new UiTheme.FadedButton(x, y + (bh + gap), bw, bh, Component.literal("Сетевая игра"),
                b -> minecraft.setScreen(new JoinMultiplayerScreen(this))));
        // The replay mod adds its button to the vanilla menu only, so ours has its own one.
        boolean replays = ModList.get().isLoaded("replaymod");
        if (replays) addRenderableWidget(new UiTheme.FadedButton(x, y + 2 * (bh + gap), bw / 2 - 2, bh, Component.literal("Повторы"), b -> openReplays()));
        addRenderableWidget(new UiTheme.FadedButton(replays ? x + bw / 2 + 2 : x, y + 2 * (bh + gap), replays ? bw / 2 - 2 : bw, bh, Component.literal("Моды"),
                b -> minecraft.setScreen(new net.minecraftforge.client.gui.ModListScreen(this))));
        addRenderableWidget(new UiTheme.FadedButton(x, y + 3 * (bh + gap), bw / 2 - 2, bh, Component.literal("Настройки"),
                b -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        addRenderableWidget(new UiTheme.FadedButton(x + bw / 2 + 2, y + 3 * (bh + gap), bw / 2 - 2, bh, Component.literal("Выход"),
                b -> minecraft.stop()));
        // A dead horizon: a few layers of low hills, generated once per size.
        Random r = new Random(7);
        horizon = new int[width + 1];
        double a = r.nextDouble() * 10, b2 = r.nextDouble() * 10;
        for (int i = 0; i <= width; i++) {
            double n = Math.sin(i / 37.0 + a) * 9 + Math.sin(i / 13.0 + b2) * 4 + Math.sin(i / 5.0) * 1.5;
            horizon[i] = (int) (height * 0.86 + n);
        }
        stars = new int[90][];
        for (int i = 0; i < stars.length; i++) stars[i] = new int[]{r.nextInt(Math.max(1, width)), r.nextInt(Math.max(1, (int) (height * 0.7))), r.nextInt(1000)};
    }

    /** Opens the list of replays. By reflection: the replay mod is only in the pack for filming. */
    private static void openReplays() {
        try {
            Class<?> mod = Class.forName("com.replaymod.replay.ReplayModReplay");
            Class<?> viewer = Class.forName("com.replaymod.replay.gui.screen.GuiReplayViewer");
            Object screen = viewer.getConstructor(mod).newInstance(mod.getField("instance").get(null));
            viewer.getMethod("display").invoke(screen);
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().error("Could not open the list of replays", e);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void tick() {
        if (embers.size() < 60 && random.nextInt(2) == 0) {
            embers.add(new Ember(width / 2F + (random.nextFloat() - 0.5F) * width * 0.9F, height + 4,
                    0.25F + random.nextFloat() * 0.6F, 6 + random.nextFloat() * 14, random.nextFloat() * 6.28F, random.nextInt(3) == 0 ? 2 : 1));
        }
        List<Ember> next = new ArrayList<>();
        for (Ember e : embers) {
            float y = e.y() - e.speed();
            if (y > -4) next.add(new Ember(e.x(), y, e.speed(), e.sway(), e.phase(), e.size()));
        }
        embers.clear();
        embers.addAll(next);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long t = System.currentTimeMillis();
        float time = (t - openedAt) / 1000F;
        // Sky.
        g.fillGradient(0, 0, width, height, 0xFF050308, 0xFF1C1022);
        for (int[] s : stars) {
            float tw = 0.5F + 0.5F * Mth.sin(time * 1.3F + s[2]);
            int a = (int) (40 + 120 * tw);
            g.fill(s[0], s[1], s[0] + 1, s[1] + 1, (a << 24) | 0xE8E0FF);
        }
        // The Core: a dim sphere that breathes.
        int cx = width / 2, cy = (int) (height * 0.19);
        float breath = 0.75F + 0.25F * Mth.sin(time * 1.1F);
        int big = (int) (Math.min(width, height) * 0.30);
        UiTheme.glow(g, cx, cy, big, 0xFF8A3A, breath);
        UiTheme.glow(g, cx, cy, big / 2, 0xFFC060, breath);
        int core = Math.max(6, big / 6);
        UiTheme.disc(g, cx, cy, core, 0xFF3A1A0C);
        UiTheme.disc(g, cx, cy, core - 2, 0xFF8A3A14);
        UiTheme.disc(g, cx - core / 4, cy - core / 4, core / 2, (int) (0x90 * breath) << 24 | 0xFFC070);
        UiTheme.disc(g, cx - core / 3, cy - core / 3, Math.max(1, core / 6), 0xD0FFF0C8);
        // Embers.
        for (Ember e : embers) {
            float x = e.x() + Mth.sin(time + e.phase()) * e.sway() * 0.3F;
            float life = Mth.clamp((height - e.y()) / height, 0, 1);
            int a = (int) (220 * (1 - life));
            int col = (a << 24) | (life < 0.5F ? 0xFFB050 : 0xFF6A30);
            g.fill((int) x, (int) e.y(), (int) x + e.size(), (int) e.y() + e.size(), col);
        }
        // Horizon: three layers, nearer ones darker.
        for (int layer = 2; layer >= 0; layer--) {
            int color = layer == 2 ? 0xFF1A1220 : layer == 1 ? 0xFF100A14 : 0xFF07050A;
            int lift = layer * 14;
            for (int i = 0; i < width; i++) g.fill(i, horizon[(i * (layer + 1) / 2 + layer * 40) % horizon.length] - lift + layer * 4, i + 1, height, color);
        }
        // Mist over the horizon.
        g.fillGradient(0, (int) (height * 0.70), width, height, 0x00000000, 0xA0050308);
        // Logo.
        int lw = Math.min(380, (int) (width * 0.62));
        int lh = lw * LOGO_H / LOGO_W;
        int lx = cx - lw / 2, ly = (int) (height * 0.38) - lh / 2;
        g.pose().pushPose();
        g.blit(LOGO, lx, ly, lw, lh, 0, 0, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        g.pose().popPose();
        g.drawCenteredString(font, "Ядро ждёт своих Хранителей", cx, ly + lh + 2, 0xFFB8A88C);
        super.render(g, mx, my, pt);
        g.drawString(font, "Угасший мир · Forge 1.20.1", 4, height - 10, 0xFF6A6070, false);
        String v = "fadedworld " + net.minecraftforge.fml.ModList.get().getModContainerById(FadedWorld.MODID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("");
        g.drawString(font, v, width - font.width(v) - 4, height - 10, 0xFF6A6070, false);
        // Fade in from black the first time.
        if (fadeIn && time < 2F) {
            int a = (int) (255 * (1 - time / 2F));
            g.fill(0, 0, width, height, a << 24);
        }
    }
}
