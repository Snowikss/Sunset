package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.ShadeHelper;
import com.snowikss.fadedworld.client.ClientEvents;
import com.snowikss.fadedworld.network.CallingActionPacket;
import com.snowikss.fadedworld.network.CirclePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.List;

/**
 * The menu of act 1: a circle of six sectors before a tunnel; a sector opens inside the same circle into a few round tokens,
 * and a plate below tells in a few words about what lies under the mouse. What is drawn is in {@link CirclePicture}; here are the words, the signs and the hands.
 */
@OnlyIn(Dist.CLIENT)
public final class CircleScreen extends Screen {
    private static final int AMBER = 0xFFF2C472, PALE = 0xFFE4DCF2, DIM = 0xFFA79BBE;
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[CirclePicture.TEXTURES.length];
    private static final String[] NAMES = {"Дом", "Тени", "Вылазки", "Воспоминания", "Умения", "Запасы"};
    private static final String[] WHERE = {"земля, ратуша и мы", "кто с тобой и чем занят", "за барьер и обратно", "то, что всплыло", "чему ты научишься", "что в карманах и дома"};
    /** Heights of the letters in the measure of the picture. */
    private static final float NAME = 21, LINE = 16;
    private static boolean greeted;
    /** For filming: seconds in each frame (0 = the real clock), and the mouse in the measure of the picture. */
    public static float film;
    public static float[] puppet;

    private final CirclePicture pic;
    private final Brush brush = new Brush();
    private final ShadeHelper[] faces = new ShadeHelper[3];
    private List<List<CirclePacket.Token>> pages;
    private int age;
    private boolean leaving;
    private long last;
    private String name = "", line = "";
    /** The height of a sign that is plain letters, 0 = the last sign was a picture. */
    private float letters;
    private int nameTint = PALE, lineTint = PALE;

    private CircleScreen(CirclePacket p) {
        super(Component.literal("Круг"));
        pic = new CirclePicture(brush);
        pages = p.pages();
        if (greeted) {
            pic.brief = true;
            pic.t = CirclePicture.SHORT;
            pic.all = 0;
        }
        greeted = true;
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
        if (film == 0) for (ShadeHelper f : faces) if (f != null) f.tickCount++;
        if (age % 20 == 0 && film == 0) ask(10); // the numbers live
    }

    // ------------------------------------------------------------------ where things are

    private float scale() {
        return height / (float) CirclePicture.H;
    }

    private float px(double mx) {
        return (float) (mx - width / 2F) / scale();
    }

    private float py(double my) {
        return (float) my / scale() - CirclePicture.CY;
    }

    /** What opens this sector, null = it is open. */
    private String locked(int i) {
        return pages != null && i < pages.size() && pages.get(i).size() == 1 && pages.get(i).get(0).action() == -2 ? pages.get(i).get(0).about() : null;
    }

    private List<CirclePacket.Token> tokens() {
        return pic.shown < 0 || pages == null || pic.shown >= pages.size() ? List.of() : pages.get(pic.shown);
    }

    /** The sector or the token under this point of the picture, -1 = none. */
    private int under(float x, float y) {
        if (leaving || pic.t < CirclePicture.READY) return -1;
        double r = Math.hypot(x, y);
        if (pic.chosen < 0) return r < 64 || r > 226 ? -1 : Math.floorMod((int) Math.floor((Math.toDegrees(Math.atan2(y, x)) + 120) / 60), 6);
        for (int i = 0; i < pic.tokens; i++) {
            float[] p = pic.token(i);
            if (Math.hypot(x - p[0], y - p[1]) < (CirclePicture.TOKEN + 5) * p[2]) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ the picture

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.nanoTime();
        float dt = film > 0 ? film : last == 0 ? 0 : Math.min(0.1F, (now - last) / 1e9F), s = scale();
        last = now;
        if (film > 0) for (ShadeHelper f : faces) if (f != null) f.tickCount = (int) (pic.time * 20);
        pic.half = width / s / 2;
        pic.mouseX = puppet != null ? puppet[0] : px(mx);
        pic.mouseY = puppet != null ? puppet[1] : py(my);
        for (int i = 0; i < 6; i++) pic.shut[i] = locked(i) != null;
        List<CirclePacket.Token> list = tokens();
        pic.tokens = Math.min(list.size(), pic.part.length);
        for (int i = 0; i < pic.tokens; i++) {
            CirclePacket.Token t = list.get(i);
            pic.part[i] = t.part();
            pic.barred[i] = t.sign().equals("?") || t.sign().equals("lock");
            pic.press[i] = t.action() >= 0;
        }
        int was = pic.over;
        pic.over = under(pic.mouseX, pic.mouseY);
        if (pic.over != was && pic.over >= 0) sound("circle.over");
        say(list);
        pic.step(dt, leaving ? -4.5F : pic.brief ? 3.4F : 1);
        if (leaving) {
            pic.all = Mth.clamp((pic.t - CirclePicture.SHORT) / 0.9F, 0, 1);
            if (pic.t <= CirclePicture.SHORT) {
                minecraft.setScreen(null);
                return;
            }
        } else pic.all = Math.min(1, pic.all + dt * 8);

        g.flush();
        g.pose().pushPose();
        g.pose().translate(width / 2F, CirclePicture.CY * s, 0);
        g.pose().scale(s, s, 1);
        brush.begin(g.pose().last().pose());
        pic.draw();
        brush.end();
        g.pose().popPose();

        if (pic.deep > 0.02F && !leaving) {
            for (int i = 0; i < pic.tokens; i++) token(g, list.get(i), i, s);
            g.flush();
        }
        g.pose().pushPose();
        g.pose().translate(width / 2F, CirclePicture.CY * s, 300);
        g.pose().scale(s, s, 1);
        brush.begin(g.pose().last().pose());
        pic.over();
        brush.end();
        g.pose().popPose();
        words(g, s);
    }

    private void token(GuiGraphics g, CirclePacket.Token t, int i, float s) {
        float[] p = pic.token(i);
        float k = p[2] * s, x = width / 2F + p[0] * s, y = (CirclePicture.CY + p[1]) * s;
        boolean hot = pic.chosen >= 0 && pic.over == i;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        letters = 0;
        sign(g, t, 35 * k, pic.barred[i]);
        g.pose().popPose();
        if (letters > 0) text(g, t.sign(), x, y, letters, pic.barred[i] ? 0xFF8F84A8 : PALE, Mth.clamp(pic.deep * 2 - 1, 0, 1));
        float seen = Mth.clamp((pic.deep - 0.6F) / 0.35F, 0, 1);
        if (seen > 0.05F) text(g, t.title(), x, y + (CirclePicture.TOKEN + 12) * k, LINE, hot ? AMBER : pic.barred[i] ? DIM : PALE, seen);
    }

    /** Letters `size` high in the measure of the picture, so that they fit it in every window, yet drawn point for point; x, y = their middle. */
    private void text(GuiGraphics g, String c, float x, float y, float size, int argb, float seen) {
        int alpha = Math.round((argb >>> 24) * seen * pic.all);
        if (alpha < 8 || c.isEmpty()) return;
        float one = (float) minecraft.getWindow().getGuiScale();
        int n = Ink.points(size * scale() * one);
        Component t = Ink.points(c, n);
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        g.pose().scale(1 / one, 1 / one, 1);
        g.drawString(font, t, Math.round(x * one - font.width(t) / 2F), Math.round(y * one + 3 - 0.52F * n), alpha << 24 | argb & 0xFFFFFF, true);
        g.pose().popPose();
    }

    /** How wide that is in the measure of the picture. */
    private float wide(String c, float size) {
        float k = scale() * (float) minecraft.getWindow().getGuiScale();
        return font.width(Ink.points(c, Ink.points(size * k))) / k;
    }

    /** What the plate says now; it keeps its words while it closes. */
    private void say(List<CirclePacket.Token> list) {
        boolean token = pic.chosen >= 0 && pic.over >= 0 && pic.over < list.size() && !list.get(pic.over).about().isEmpty();
        int i = pic.chosen >= 0 ? pic.chosen : pic.over;
        if (i < 0 || leaving) {
            pic.words = 0;
            return;
        }
        String by = pic.chosen < 0 ? locked(i) : null;
        name = token ? list.get(pic.over).title() : NAMES[i];
        line = token ? list.get(pic.over).about() : pic.chosen < 0 ? by == null ? WHERE[i] : by : "";
        nameTint = by != null ? DIM : AMBER;
        lineTint = token && list.get(pic.over).action() >= 0 ? AMBER : PALE;
        pic.words = Math.max(46, Math.max(wide(name, NAME), wide(line, LINE)) / 2 + 8);
    }

    private void words(GuiGraphics g, float s) {
        float seen = pic.wordsSeen(), x = width / 2F + pic.plaqueX() * s, y = (CirclePicture.CY + pic.plaqueY()) * s;
        if (seen <= 0) return;
        text(g, name, x, y - (line.isEmpty() ? 0 : 10) * s, NAME, nameTint, seen);
        text(g, line, x, y + 11 * s, LINE, lineTint, seen);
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

    private void sign(GuiGraphics g, CirclePacket.Token t, float r, boolean shut) {
        if (pic.deep < 0.5F) return;
        if (t.sign().equals("lock")) padlock(g, r / 34, 0xFFA99BC4);
        else if (t.sign().startsWith("shade:")) {
            int k = t.sign().charAt(6) - '0';
            if (faces[k] == null) faces[k] = List.of(ModEntities.SHADE_GARDENER, ModEntities.SHADE_SCOUT, ModEntities.SHADE_PORTER).get(k).get().create(minecraft.level);
            ShadeHelper who = faces[k];
            if (who != null) InventoryScreen.renderEntityInInventoryFollowsMouse(g, 0, Math.round(r * 0.9F), Math.max(4, Math.round(r * 1.75F / Math.max(1.7F, who.getBbHeight()))), (float) Math.sin(pic.time + k) * 20, 0, who);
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
            letters = Math.min(34, 34 * 62 / Math.max(1, wide(t.sign(), 34)));
        }
    }

    // ------------------------------------------------------------------ the hands

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        float x = px(mx), y = py(my);
        int i = under(x, y);
        if (button == 1 || pic.chosen >= 0 && Math.hypot(x, y) < 62) {
            back();
            return true;
        }
        if (pic.chosen < 0) {
            if (i >= 0) choose(i);
            return true;
        }
        if (i < 0) {
            if (Math.hypot(x, y) > 235) back();
            return true;
        }
        int what = tokens().get(i).action();
        if (what < 0) return true;
        sound("circle.pick");
        pic.beat(pic.token(i)[0], pic.token(i)[1], 0xFFBE62);
        ask(what);
        // a scene is looked at, not read
        if (what == 20 || what >= 40) minecraft.setScreen(null);
        return true;
    }

    private void back() {
        if (pic.chosen < 0) onClose();
        else choose(-1);
    }

    /** Opens a sector, -1 = closes it. For the tests too. */
    public void choose(int i) {
        if (i >= 0 && locked(i) != null) {
            sound("circle.lock");
            return;
        }
        sound(i < 0 ? "circle.back" : "circle.pick");
        pic.over = -1;
        pic.open(i);
    }

    /** Folds up first. */
    @Override
    public void onClose() {
        if (leaving) return;
        sound("circle.back");
        leaving = true;
        pic.brief = true;
        pic.t = Math.min(pic.t, CirclePicture.WHOLE);
    }

    private static void sound(String name) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.act1(name), 1, 0.8F));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && pic.chosen >= 0) {
            choose(-1);
            return true;
        }
        if (ClientEvents.QUESTS_KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key >= 49 && key <= 54 && pic.chosen < 0 && !leaving && pic.t >= CirclePicture.READY) {
            choose(key - 49);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** Gives the quads of the picture to the game, as many at once as have the same texture and the same way of mixing. */
    private static final class Brush implements CirclePicture.Pen {
        private Matrix4f at;
        private BufferBuilder buf;
        private int texture = -1;
        private boolean add;

        void begin(Matrix4f m) {
            at = m;
            texture = -1;
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }

        private void send() {
            if (texture < 0) return;
            if (TEXTURES[texture] == null) TEXTURES[texture] = FadedWorld.id("textures/gui/act1/" + CirclePicture.TEXTURES[texture] + ".png");
            RenderSystem.setShaderTexture(0, TEXTURES[texture]);
            if (add) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            BufferUploader.drawWithShader(buf.end());
        }

        @Override
        public void quad(int t, float[] xy, float[] uv, int argb, boolean more) {
            if (argb >>> 24 < 2) return;
            if (t != texture || more != add) {
                send();
                texture = t;
                add = more;
                buf = Tesselator.getInstance().getBuilder();
                buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            }
            for (int i = 0; i < 8; i += 2) buf.vertex(at, xy[i], xy[i + 1], 0).uv(uv[i], uv[i + 1]).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
        }

        void end() {
            send();
            texture = -1;
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
    }
}
