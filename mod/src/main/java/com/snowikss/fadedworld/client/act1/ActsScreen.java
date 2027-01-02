package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Which act to play: act 0 is the usual list of worlds, act 1 has one world of its own that is made at the first press. */
@OnlyIn(Dist.CLIENT)
public final class ActsScreen extends Screen {
    private final Screen back;

    public ActsScreen(Screen back) {
        super(Component.literal("Какой акт играем?"));
        this.back = back;
    }

    private final Brush brush = new Brush();
    private final ActsPicture pic = new ActsPicture(brush);
    private long last;
    private boolean gone;

    @Override
    protected void init() {
        addRenderableWidget(new Pill(width / 2 - 42, height - 30, 84, 18, Component.literal("Назад"), b -> onClose()));
    }

    /** 0 and 1 = the acts, -1 = none. */
    private int under(double mx, double my) {
        float s = height / (float) Drawing.H;
        for (int i = 0; i < 2; i++) {
            float[] at = pic.window(i);
            if (pic.into < 0 && Math.hypot((mx - width / 2F) / s - at[0], my / s - Drawing.CY - at[1]) < (ActsPicture.R + 6) * at[2]) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = under(mx, my);
        if (i < 0 || button != 0) return super.mouseClicked(mx, my, button);
        enter(i);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 48 || key == 49) && pic.into < 0) {
            enter(key - 48);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** One falls into the window, and it opens. */
    public void enter(int act) {
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.snowikss.fadedworld.registry.ModSounds.act1("circle.open"), act == 0 ? 1.15F : 0.9F, 0.8F));
        pic.into = act;
    }

    public static void act1(Minecraft mc, Screen from) {
        if (mc.getLevelSource().levelExists(Act1.WORLD)) {
            mc.createWorldOpenFlows().loadLevel(from, Act1.WORLD);
            return;
        }
        // nobody walks in its overworld, so it is flat: it opens at once
        mc.createWorldOpenFlows().createFreshLevel(Act1.WORLD, new LevelSettings("Акт 1", GameType.SURVIVAL, false, Difficulty.NORMAL, false, new GameRules(), WorldDataConfiguration.DEFAULT),
                WorldOptions.defaultWithRandomSeed(), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (!FadedTitleScreen.backdrop(g, width, height, 0x60080610)) renderBackground(g);
        long now = System.nanoTime();
        float dt = CircleScreen.film > 0 ? CircleScreen.film : last == 0 ? 0 : Math.min(0.1F, (now - last) / 1e9F), s = height / (float) Drawing.H;
        last = now;
        int was = pic.over;
        pic.half = width / s / 2;
        pic.mouseX = CircleScreen.puppet != null ? CircleScreen.puppet[0] : (mx - width / 2F) / s;
        pic.mouseY = CircleScreen.puppet != null ? CircleScreen.puppet[1] : my / s - Drawing.CY;
        pic.over = under(pic.mouseX * s + width / 2F, (pic.mouseY + Drawing.CY) * s);
        if (pic.over != was && pic.over >= 0) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.snowikss.fadedworld.registry.ModSounds.act1("circle.over"), 1, 0.8F));
        pic.step(dt);
        brush.paint(g, 0, pic::draw);
        float left = pic.into >= 0 ? 1 - pic.dive * 2 : 1;
        Ink.draw(g, title.getString(), width / 2F, 78 * s, 30, 0xFFF0E8FC, pic.seen * left, 0.5F);
        for (int i = 0; i < 2; i++) {
            float[] at = pic.window(i);
            Ink.draw(g, "Акт " + i, width / 2F + at[0] * s, (Drawing.CY + at[1] + (ActsPicture.R + 34) * at[2]) * s, 26, pic.over != i ? 0xFFE4DCF2 : i == 0 ? 0xFFFFCB80 : 0xFFC9B2F6, pic.shown(i) * left, 0.5F);
        }
        if (pic.into < 0) super.render(g, mx, my, pt);
        if (pic.dive >= 1 && !gone && CircleScreen.film == 0) {
            gone = true;
            if (pic.into == 0) minecraft.setScreen(new SelectWorldScreen(back));
            else act1(minecraft, back);
        }
    }

    /** A plain button with round ends. */
    private static final class Pill extends Button {
        private Pill(int x, int y, int w, int h, Component text, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean on = isHoveredOrFocused();
            pill(g, getX(), getY(), width, height, on ? 0xFFB6A8D0 : 0xFF5E4F7C);
            pill(g, getX() + 1, getY() + 1, width - 2, height - 2, on ? 0xFF2A1F3E : 0xFF140D20);
            g.drawCenteredString(Minecraft.getInstance().font, Ink.of(getMessage()), getX() + width / 2, getY() + (height - 8) / 2, on ? 0xFFFFFFFF : 0xFFCFC4E2);
        }

        private static void pill(GuiGraphics g, int x, int y, int w, int h, int colour) {
            float r = h / 2F;
            for (int i = 0; i < h; i++) {
                float d = i + 0.5F - r;
                int in = Math.round(r - (float) Math.sqrt(r * r - d * d));
                g.fill(x + in, y + i, x + w - in, y + i + 1, colour);
            }
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }
}
