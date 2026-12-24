package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.MiniGames;
import com.snowikss.fadedworld.network.MiniGamePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;

/** The three games of {@link MiniGames}. The world goes on around it; a blow closes it. Pictures: tools/gui/game_art.py. */
@OnlyIn(Dist.CLIENT)
public abstract class MiniGameScreen extends Screen {
    private static final ResourceLocation ART = new ResourceLocation(FadedWorld.MODID, "textures/gui/game_art.png");
    private static final int W = 210, H = 222;
    /** The test pictures play by themselves. */
    public static boolean itself;

    protected final Random random;
    private final long id;
    private long last = System.currentTimeMillis(), ended;
    private boolean sent;
    private String verdict = "";
    /** Milliseconds since the first frame. A long pause between two frames does not count in full. */
    protected float time;

    private MiniGameScreen(String title, long id) {
        super(Component.literal(title));
        this.id = id;
        this.random = new Random(id);
    }

    public static void open(MiniGamePacket p) {
        Minecraft.getInstance().setScreen(switch (p.kind()) {
            case FORGE -> new Forge(p.id());
            case STILL -> new Still(p.id(), p.light());
            case LENS -> new Lens(p.id());
        });
    }

    protected abstract String task();

    protected abstract void play(GuiGraphics g, float dt, int mx, int my);

    protected abstract void press(int button);

    protected final void over(int score, String words) {
        if (sent) return;
        sent = true;
        ended = System.currentTimeMillis();
        verdict = words;
        Net.CHANNEL.sendToServer(new MiniGamePacket.Result(id, Mth.clamp(score, 0, 100)));
    }

    protected final boolean isOver() {
        return sent;
    }

    protected final int cx() {
        return width / 2;
    }

    protected final int cy() {
        return (height - H) / 2 + 112;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.player == null) return;
        if (minecraft.player.hurtTime > 0 || !minecraft.player.isAlive() || sent && System.currentTimeMillis() - ended > 1300) onClose();
    }

    @Override
    public void removed() {
        if (!sent) {
            sent = true;
            Net.CHANNEL.sendToServer(new MiniGamePacket.Result(id, -1));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float dt = Math.min(100, now - last);
        last = now;
        time += dt;
        g.fillGradient(0, 0, width, height, 0x50100C14, 0x90100C14);
        int x = (width - W) / 2, y = (height - H) / 2;
        WispArt.panel(g, x, y, W, H);
        g.drawCenteredString(font, title, cx(), y + 14, UiTheme.GOLD);
        play(g, dt, mx, my);
        g.drawCenteredString(font, sent ? verdict : task(), cx(), y + H - 22, sent ? 0xFFFFE2A8 : UiTheme.ASH);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!sent && button <= 1) press(at(mx, my));
        return true;
    }

    /** The part of the game under the mouse; only the crystals have parts. */
    protected int at(double mx, double my) {
        return -1;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE && !sent) {
            press(-1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    protected static void sound(SoundEvent s, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    protected static void art(GuiGraphics g, float x, float y, int size, int u, int v, int cell, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.pose().pushPose();
        g.pose().translate(x - size / 2F, y - size / 2F, 0);
        g.blit(ART, 0, 0, size, size, u, v, cell, cell, 1024, 1024);
        g.pose().popPose();
        g.setColor(1, 1, 1, 1);
    }

    /** A smooth part of a ring; angles in radians, each edge has its own colour. */
    protected static void arc(GuiGraphics g, float cx, float cy, float r0, float r1, float from, float to, int inner, int outer) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var pose = g.pose().last().pose();
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int n = Math.max(6, (int) (Math.abs(to - from) * 14));
        for (int i = 0; i <= n; i++) {
            float a = from + (to - from) * i / n, c = Mth.cos(a), s = Mth.sin(a);
            b.vertex(pose, cx + c * r0, cy + s * r0, 0).color(inner).endVertex();
            b.vertex(pose, cx + c * r1, cy + s * r1, 0).color(outer).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    /** A ring with soft edges. */
    protected static void ring(GuiGraphics g, float cx, float cy, float r, float half, float soft, int rgb, float alpha) {
        int full = (int) (255 * Mth.clamp(alpha, 0, 1)) << 24 | rgb;
        arc(g, cx, cy, Math.max(0, r - half - soft), Math.max(0, r - half), 0, Mth.TWO_PI, rgb, full);
        arc(g, cx, cy, Math.max(0, r - half), r + half, 0, Mth.TWO_PI, full, full);
        arc(g, cx, cy, r + half, r + half + soft, 0, Mth.TWO_PI, full, rgb);
    }

    protected static void spot(GuiGraphics g, float cx, float cy, float r, int rgb, float alpha) {
        arc(g, cx, cy, 0, r, 0, Mth.TWO_PI, (int) (255 * Mth.clamp(alpha, 0, 1)) << 24 | rgb, rgb);
    }

    /** Strike when the falling ring of heat lies on the mark. The mark is somewhere else every time. */
    private static final class Forge extends MiniGameScreen {
        private static final int BLOWS = 5, SIZE = 156;
        private static final float FULL = 60, FINE = 2.8F, GOOD = 7;
        private final int[] marks = new int[BLOWS];
        private int blow, points;
        private float clock = -700, target, flash;

        Forge(long id) {
            super("Ковка", id);
            aim();
        }

        private void aim() {
            target = 20 + random.nextFloat() * 24;
        }

        private float radius() {
            return FULL - Math.max(0, clock) / (1500 - blow * 90) * (FULL - 4);
        }

        @Override
        protected String task() {
            return "Бей, когда кольца сойдутся";
        }

        @Override
        protected void press(int button) {
            if (clock < 0 || blow >= BLOWS) return;
            float off = Math.abs(radius() - target);
            marks[blow] = off <= FINE ? 2 : off <= GOOD ? 1 : -1;
            points += Math.max(0, marks[blow]);
            flash = marks[blow] > 0 ? marks[blow] : 0;
            sound(marks[blow] > 0 ? ModSounds.BUILD_FORGE_STRIKE.get() : SoundEvents.STONE_HIT, marks[blow] == 2 ? 1.15F : 0.9F, 0.8F);
            next();
        }

        private void next() {
            clock = -500;
            aim();
            if (++blow == BLOWS) over(points * 10, points >= 8 ? "Чистая работа!" : points >= 3 ? "Готово!" : "Металл остыл");
        }

        @Override
        protected void play(GuiGraphics g, float dt, int mx, int my) {
            float x = cx(), y = cy() - 6;
            art(g, x, y, SIZE, 0, 0, 512, 1);
            flash = Math.max(0, flash - dt / 260);
            if (flash > 0) spot(g, x, y - 6, 56, 0xFFD890, flash * 0.45F);
            if (blow < BLOWS) {
                clock += dt;
                float r = radius(), near = 1 - Mth.clamp(Math.abs(r - target) / 16, 0, 1);
                ring(g, x, y, target, 1.6F, 3, 0xFFE2A8, 0.55F + 0.45F * near);
                if (clock >= 0) {
                    ring(g, x, y, r, 1.2F, 4, 0xFF7A2A, 0.95F);
                    if (itself && r <= target) press(0);
                    else if (r < target - GOOD - 1) {
                        marks[blow] = -1;
                        next();
                    }
                }
            }
            for (int i = 0; i < BLOWS; i++) {
                float a = Mth.HALF_PI + (2 - i) * 0.30F, px = x + Mth.cos(a) * 72, py = y + Mth.sin(a) * 72;
                spot(g, px, py, 6, 0x120C10, 1);
                spot(g, px, py, 5, 0x120C10, 1);
                if (marks[i] > 0) {
                    spot(g, px, py, marks[i] == 2 ? 11 : 8, marks[i] == 2 ? 0xFFE9A8 : 0xFF9A3A, 0.9F);
                    spot(g, px, py, 4, 0xFFFFFF, marks[i] == 2 ? 1 : 0.6F);
                } else if (marks[i] < 0) spot(g, px, py, 6, 0x8A8F9C, 0.7F);
            }
        }
    }

    /** Something runs round the glass; the mouse leads a light after it. */
    private static final class Still extends MiniGameScreen {
        private static final int SIZE = 156;
        private static final float LONG = 8000, WIDE = 0.50F;
        private final boolean light;
        private final float[] wave = new float[4];
        private float lens = -Mth.HALF_PI, caught, clock = -900, burn;

        Still(long id, boolean light) {
            super("Перегонка", id);
            this.light = light;
            for (int i = 0; i < wave.length; i++) wave[i] = random.nextFloat() * Mth.TWO_PI;
        }

        private float runner() {
            float t = Math.max(0, clock) / 1000;
            return -Mth.HALF_PI + (random(0) ? 1 : -1) * (0.75F * t + 1.3F * (Mth.sin(t * 1.1F + wave[1]) - Mth.sin(wave[1])) + 0.5F * (Mth.sin(t * 2.3F + wave[2]) - Mth.sin(wave[2])));
        }

        private boolean random(int i) {
            return wave[i] > Mth.PI;
        }

        @Override
        protected String task() {
            return light ? "Веди свет мышью за Тьмой" : "Веди тень мышью за светом";
        }

        @Override
        protected void press(int button) {}

        @Override
        protected void play(GuiGraphics g, float dt, int mx, int my) {
            float x = cx(), y = cy() - 6, gy = y + 1.8F, glass = 39;
            int prey = light ? 0x8A48E0 : 0xFFD070, hunter = light ? 0xFFD070 : 0x9A5BF0, done = light ? 0xFFC45A : 0x7A3AD0;
            art(g, x, y, SIZE, 512, 0, 512, 1);
            float run = runner();
            if (!isOver()) {
                clock += dt;
                float want = itself ? run + 0.12F : (float) Math.atan2(my - gy, mx - x);
                if (itself || Math.hypot(mx - x, my - gy) > 6) lens += Mth.wrapDegrees((want - lens) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * Math.min(1, dt / 45);
                boolean on = Math.abs(Mth.wrapDegrees((run - lens) * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD < WIDE;
                burn += ((on ? 1 : 0) - burn) * Math.min(1, dt / 120);
                if (on && clock > 0) caught += dt;
                if (clock >= LONG) {
                    int score = (int) (caught / LONG * 112);
                    sound(ModSounds.MACHINE_DUSK.get(), light ? 1.3F : 0.8F, 0.6F);
                    over(score, score >= 90 ? "Чисто, как слеза!" : score >= 60 ? "Хорошая перегонка" : "Мутновато, но сойдёт");
                }
            }
            // what was caught colours the glass
            spot(g, x, gy, glass, done, 0.10F + 0.85F * Mth.clamp(caught / LONG, 0, 1));
            float px = x + Mth.cos(run) * 28, py = gy + Mth.sin(run) * 28;
            if (!isOver()) {
                float beat = 1 + 0.12F * Mth.sin(time / 90);
                spot(g, px, py, 15 * beat, prey, 0.9F);
                spot(g, px, py, 7 * beat, light ? 0x0A0410 : 0xFFFFFF, 1);
                if (burn > 0.05F) for (int i = 0; i < 5; i++) {
                    float k = (time / 420 + i / 5F) % 1, a = run + (i - 2) * 0.5F;
                    spot(g, px + Mth.cos(a) * k * 13, py + Mth.sin(a) * k * 13 - k * 7, 3.2F * (1 - k), hunter, burn);
                }
            }
            int strong = (int) (150 + 105 * burn) << 24 | hunter;
            arc(g, x, gy, 24, 43, lens - WIDE, lens + WIDE, hunter, (int) (30 + 70 * burn) << 24 | hunter);
            arc(g, x, gy, 43, 47, lens - WIDE, lens + WIDE, strong, strong);
            arc(g, x, gy, 47, 52, lens - WIDE, lens + WIDE, strong, hunter);
            // the time that is left burns down along the frame
            float left = 1 - Mth.clamp(clock / LONG, 0, 1);
            if (left > 0) arc(g, x, y, 60, 62.5F, -Mth.HALF_PI, -Mth.HALF_PI + Mth.TWO_PI * left, 0xFFFFC46A, 0xFFFFC46A);
        }
    }

    /** Four crystals sing one after another; touch them in the same order. Three rounds, one mistake is forgiven. */
    private static final class Lens extends MiniGameScreen {
        private static final int SIZE = 66, FAR = 52, FIRST = 3, ROUNDS = 3;
        private static final int[][] AT = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        private static final int[] COLOURS = {0xFFC24A, 0x4FD0DC, 0xE85A48, 0xA878F0};
        private static final float[] NOTES = {0.8F, 1.0F, 1.2F, 1.5F};
        private final int[] song = new int[FIRST + ROUNDS - 1];
        private final float[] lit = new float[4];
        private int round, sung, touched;
        private boolean spare = true, listening;
        private float clock = -800;

        Lens(long id) {
            super("Очищение", id);
            for (int i = 0; i < song.length; i++) {
                song[i] = random.nextInt(4);
                if (i > 0 && song[i] == song[i - 1]) song[i] = (song[i] + 1 + random.nextInt(3)) % 4;
            }
        }

        @Override
        protected String task() {
            return listening ? "Повтори: мышь или стрелки" : "Смотри и запоминай";
        }

        private void sing(int i) {
            lit[i] = 1;
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, NOTES[i], 1);
        }

        private void replay(float pause) {
            listening = false;
            sung = touched = 0;
            clock = -pause;
        }

        @Override
        protected int at(double mx, double my) {
            for (int i = 0; i < 4; i++) if (Math.hypot(mx - cx() - AT[i][0] * FAR, my - cy() + 6 - AT[i][1] * FAR) < SIZE / 2.0) return i;
            return -1;
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            int i = switch (key) {
                case com.mojang.blaze3d.platform.InputConstants.KEY_UP, com.mojang.blaze3d.platform.InputConstants.KEY_W -> 0;
                case com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT, com.mojang.blaze3d.platform.InputConstants.KEY_D -> 1;
                case com.mojang.blaze3d.platform.InputConstants.KEY_DOWN, com.mojang.blaze3d.platform.InputConstants.KEY_S -> 2;
                case com.mojang.blaze3d.platform.InputConstants.KEY_LEFT, com.mojang.blaze3d.platform.InputConstants.KEY_A -> 3;
                default -> -1;
            };
            if (i < 0) return super.keyPressed(key, scan, mods);
            if (!isOver()) press(i);
            return true;
        }

        @Override
        protected void press(int i) {
            if (!listening || i < 0) return;
            clock = 0;
            if (song[touched] != i) {
                sound(ModSounds.UI_RAYS_DENIED.get(), 1, 0.8F);
                if (!spare) {
                    over(round * 33, round >= 2 ? "Почти чисто" : "Свет сбился");
                    return;
                }
                spare = false;
                replay(700);
                return;
            }
            sing(i);
            if (++touched < FIRST + round) return;
            if (++round == ROUNDS) over(100, "Чисто!");
            else replay(800);
        }

        @Override
        protected void play(GuiGraphics g, float dt, int mx, int my) {
            float x = cx(), y = cy() - 6;
            if (!isOver()) {
                clock += dt;
                if (!listening && clock >= 0) {
                    clock = -(560 - round * 50);
                    if (sung < FIRST + round) sing(song[sung++]);
                    else {
                        listening = true;
                        clock = 0;
                    }
                } else if (listening && itself && clock > 400) press(song[touched]);
            }
            int over = listening ? at(mx, my) : -1;
            for (int i = 0; i < 4; i++) {
                float px = x + AT[i][0] * FAR, py = y + AT[i][1] * FAR;
                if (!isOver()) lit[i] = Math.max(0, lit[i] - dt / 480);
                float k = isOver() && round == ROUNDS ? 1 : Mth.clamp(lit[i] * 1.6F, 0, 1);
                if (k > 0) spot(g, px, py, 50, COLOURS[i], k * 0.6F);
                int size = SIZE + Math.round(k * 5) + (over == i ? 3 : 0);
                art(g, px, py, size, i * 256, 768, 256, 1);
                if (k > 0) art(g, px, py, size, i * 256, 512, 256, k);
            }
            for (int i = 0; i < ROUNDS; i++) {
                float a = -Mth.HALF_PI + i * Mth.TWO_PI / 3, px = x + Mth.cos(a) * 9, py = y + Mth.sin(a) * 9;
                spot(g, px, py, 6, i < round ? 0xFFD070 : 0x4A4E5A, 1);
                if (i < round) spot(g, px, py, 3, 0xFFFFFF, 1);
            }
        }
    }
}
