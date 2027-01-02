package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.menu.GamePainter;
import com.snowikss.fadedworld.client.menu.MenuLayout;
import com.snowikss.fadedworld.client.menu.MenuPlate;
import com.snowikss.fadedworld.client.menu.MenuScene;
import com.snowikss.fadedworld.registry.ModSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Main menu of the Faded World: the valley of the old sun (client/menu/MenuScene) and five stone plates, each with its own
 * story when it is pressed (client/menu/MenuPlate). If anything there throws or a picture is missing, the older, simpler menu
 * is drawn instead for the rest of the session: a dark sky, a dim Core, plain buttons. Nobody may be locked out by a picture.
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

    /** The new menu could not be drawn: only the old one from now on. */
    private static boolean broken;
    private static boolean failNow;
    private static MenuScene scene;
    private MenuPlate[] plates;
    private MenuLayout layout;

    public static boolean isBroken() {
        return broken;
    }

    /** For the test in Shots: true = the new menu throws at the next frame, false = all is well again. */
    public static void testFail(boolean on) {
        failNow = on;
        broken = false;
    }

    private static void giveUp(Throwable t) {
        if (failNow) FadedWorld.LOGGER.info("Menu test: the old menu takes over");
        else if (!broken) FadedWorld.LOGGER.error("The new main menu cannot be drawn, the old one is shown", t);
        broken = true;
    }

    private static float seconds() {
        return (net.minecraft.Util.getMillis() % 86_400_000L) / 1000F;
    }

    /** The valley behind other screens, darkened; false = the caller draws its own background. */
    static boolean backdrop(GuiGraphics g, int w, int h, int veil) {
        if (broken) return false;
        try {
            if (scene == null) {
                if (!GamePainter.ready()) throw new IllegalStateException("pictures are missing");
                scene = new MenuScene();
            }
            scene.out = 0;
            scene.draw(new GamePainter(g), w, h, seconds(), 0, 0, true);
            g.fill(0, 0, w, h, veil);
            return true;
        } catch (RuntimeException | LinkageError e) {
            giveUp(e);
            return false;
        }
    }

    public FadedTitleScreen() {
        super(Component.literal("Угасший мир"));
        fadeIn = firstOpen;
        firstOpen = false;
    }

    @Override
    protected void init() {
        if (!broken && scene == null) {
            if (GamePainter.ready()) scene = new MenuScene();
            else giveUp(new IllegalStateException("pictures are missing"));
        }
        if (scene != null) scene.out = 0;
        if (plates == null) {
            plates = new MenuPlate[5];
            for (int i = 0; i < 5; i++) plates[i] = new MenuPlate(MenuPlate.Story.values()[i], i);
        }
        for (MenuPlate p : plates) p.back();
        layout = new MenuLayout(width, height);
        plate(0, "Одиночная игра", () -> minecraft.setScreen(new SelectWorldScreen(this)));
        plate(1, "Сетевая игра", () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
        plate(2, "Моды", () -> minecraft.setScreen(new net.minecraftforge.client.gui.ModListScreen(this)));
        plate(3, "Настройки", () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
        plate(4, "Выход", () -> minecraft.stop());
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

    private void plate(int i, String words, Runnable open) {
        addRenderableWidget(new Plate(plates[i], layout.x, layout.y(i), layout.w, layout.h, words, open));
    }

    /** A button that first plays its story and only then opens the screen. A second press does not wait. */
    private final class Plate extends UiTheme.FadedButton {
        private final MenuPlate plate;
        private final Runnable open;
        private double at = 12;
        private boolean opened, wasLit;
        private int waited;

        Plate(MenuPlate plate, int x, int y, int w, int h, String words, Runnable open) {
            super(x, y, w, h, Component.literal(words), b -> { });
            this.plate = plate;
            this.open = open;
        }

        @Override
        public void onClick(double mx, double my) {
            at = (mx - getX()) * MenuPlate.W / getWidth();
            super.onClick(mx, my);
        }

        @Override
        public void onPress() {
            if (opened) return;
            if (broken) {
                go();
                return;
            }
            boolean again = plate.busy();
            for (MenuPlate p : plates) if (p != plate && p.busy()) return;
            plate.press((float) at);
            at = 12;
            if (again) return;
            boolean calm = minecraft.options.hideLightningFlash().get();
            switch (plate.story) {
                case KINDLE -> {
                    sound(SoundEvents.FLINTANDSTEEL_USE, 0.8F, 0.7F);
                    sound(SoundEvents.FIRECHARGE_USE, 0.7F, 0.45F);
                    if (!calm) scene.kick();
                }
                case LINK -> sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1);
                case TURN -> {
                    sound(SoundEvents.PISTON_EXTEND, 1.5F, 0.35F);
                    sound(SoundEvents.CHAIN_STEP, 0.8F, 0.8F);
                }
                case BREAK -> sound(SoundEvents.DEEPSLATE_BREAK, 0.7F, 1);
                case SNUFF -> sound(SoundEvents.CANDLE_EXTINGUISH, 0.8F, 1);
            }
        }

        private void go() {
            opened = true;
            open.run();
        }

        /** Our own sounds instead of the click, except in the old menu. */
        @Override
        public void playDownSound(SoundManager sounds) {
            if (broken) super.playDownSound(sounds);
        }

        void step() {
            waited = plate.busy() ? waited + 1 : 0;
            // the story lasts half a second; a window that is not drawn at all must not hold the button for ever
            if (!opened && (plate.done() || plate.busy() && (broken || waited > 60))) go();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (!broken) {
                try {
                    boolean lit = isHoveredOrFocused();
                    if (lit && !wasLit && !plate.busy()) sound(ModSounds.UI_RAYS_HOVER.get(), 0.7F, 0.25F);
                    wasLit = lit;
                    String words = getMessage().getString();
                    plate.draw(new GamePainter(g), getX(), getY(), getWidth(), getHeight(), words, font.width(words), lit, seconds());
                    return;
                } catch (RuntimeException | LinkageError e) {
                    giveUp(e);
                }
            }
            super.renderWidget(g, mx, my, pt);
        }
    }

    private void sound(SoundEvent s, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    /** For the test in Shots: the button number i. */
    public Button button(int i) {
        return (Button) children().get(i);
    }

    /** The old sun does not mind being poked. */
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button == 0 && overScares(mx, my)) {
            minecraft.setScreen(new ScareWarning(this));
            return true;
        }
        if (broken || scene == null || button != 0 || !scene.overSun(mx, my)) return false;
        scene.kick();
        sound(SoundEvents.FIRECHARGE_USE, 0.55F, 0.3F);
        return true;
    }

    private static final String SCARES = "О страшном";

    private boolean overScares(double mx, double my) {
        return mx >= width - font.width(SCARES) - 6 && my >= height - 24 && my < height - 12;
    }

    private void scares(GuiGraphics g, int mx, int my) {
        g.drawString(font, SCARES, width - font.width(SCARES) - 4, height - 22, overScares(mx, my) ? 0xFFFFD27A : 0xFFB0A090, false);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void tick() {
        // Screens change here, never in the middle of a frame.
        if (ScareWarning.due() && System.currentTimeMillis() - openedAt > 1500) {
            minecraft.setScreen(new ScareWarning(this));
            return;
        }
        for (var c : List.copyOf(children())) if (c instanceof Plate p) p.step();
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
        if (!broken) {
            try {
                valley(g, mx, my);
                super.render(g, mx, my, pt);
                corners(g);
                scares(g, mx, my);
                return;
            } catch (RuntimeException | LinkageError e) {
                giveUp(e);
            }
        }
        old(g, mx, my, pt);
    }

    private void valley(GuiGraphics g, int mx, int my) {
        if (failNow) throw new IllegalStateException("test of the old menu");
        GamePainter p = new GamePainter(g);
        for (MenuPlate q : plates) if (q.story == MenuPlate.Story.SNUFF) scene.out = q.progress();
        scene.draw(p, width, height, seconds(), Mth.clamp(mx * 2F / width - 1, -1, 1), Mth.clamp(my * 2F / height - 1, -1, 1), false);
        p.shade(0, 0, layout.shade, height, 0xB0080510);
        RenderSystem.enableBlend();
        g.blit(LOGO, layout.logoX, layout.logoY, layout.logoW, layout.logoH, 0, 0, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        g.drawString(font, "Ядро ждёт своих Хранителей", layout.x + 2, layout.logoY + layout.logoH + 2, 0xFFC8B492);
    }

    private void corners(GuiGraphics g) {
        g.drawString(font, "Угасший мир · Forge 1.20.1", 4, height - 10, 0xFF8A7A88, false);
        String v = "fadedworld " + net.minecraftforge.fml.ModList.get().getModContainerById(FadedWorld.MODID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("");
        g.drawString(font, v, width - font.width(v) - 4, height - 10, 0xFF8A7A88, false);
        float time = (System.currentTimeMillis() - openedAt) / 1000F;
        if (fadeIn && time < 1.5F) g.fill(0, 0, width, height, (int) (255 * (1 - time / 1.5F)) << 24);
    }

    /** The menu as it was before the valley: needs nothing but the logo. The plates are plain buttons in it. */
    private void old(GuiGraphics g, int mx, int my, float pt) {
        g.setColor(1, 1, 1, 1);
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
        scares(g, mx, my);
        // Fade in from black the first time.
        if (fadeIn && time < 2F) {
            int a = (int) (255 * (1 - time / 2F));
            g.fill(0, 0, width, height, a << 24);
        }
    }
}
