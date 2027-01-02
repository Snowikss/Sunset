package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import com.snowikss.fadedworld.client.UiTheme;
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

    @Override
    protected void init() {
        int d = 84, gap = 46, x = width / 2, y = height / 2 - d / 2 - 8;
        addRenderableWidget(new Round(x - gap / 2 - d, y, d, Component.literal("Акт 0"), false, b -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new Round(x + gap / 2, y, d, Component.literal("Акт 1"), true, b -> act1(minecraft, this)));
        addRenderableWidget(new Pill(x - 42, Math.min(height - 24, y + d + 44), 84, 18, Component.literal("Назад"), b -> onClose()));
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
        if (!FadedTitleScreen.backdrop(g, width, height, 0x90080610)) renderBackground(g);
        g.drawCenteredString(font, Ink.big(title.getString()), width / 2, Math.max(8, height / 2 - 84), 0xFFE9E2F6);
        super.render(g, mx, my, pt);
    }

    /** A round window with the sign of the act: a small sun or the moon that is nearly eaten. It wakes under the mouse. */
    private static final class Round extends Button {
        private final boolean shade;
        private float hover;

        private Round(int x, int y, int d, Component text, boolean shade, OnPress press) {
            super(x, y, d, d, text, press, DEFAULT_NARRATION);
            this.shade = shade;
        }

        @Override
        protected boolean clicked(double mx, double my) {
            return super.clicked(mx, my) && Math.hypot(mx - getX() - width / 2F, my - getY() - width / 2F) <= width / 2F;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            hover += ((isHoveredOrFocused() ? 1 : 0) - hover) * 0.2F;
            int cx = getX() + width / 2, cy = getY() + width / 2, r = width / 2 - 2, light = shade ? 0xB79AE8 : 0xFFC870;
            UiTheme.glow(g, cx, cy, r + 8 + Math.round(8 * hover), light, 0.5F + 0.7F * hover);
            UiTheme.disc(g, cx, cy, r, shade ? 0xFF8C7BB0 : 0xFFB08848);
            UiTheme.disc(g, cx, cy, r - 1, 0xFF0F0A18);
            UiTheme.disc(g, cx, cy, r - 4, shade ? 0xFF3A2E54 : 0xFF4A3820);
            UiTheme.disc(g, cx, cy, r - 5, shade ? 0xFF171026 : 0xFF1A130E);
            float time = System.currentTimeMillis() % 1000000 / 1000F;
            int sign = r * 2 / 5;
            UiTheme.glow(g, cx, cy, sign * 2, light, 0.8F + 0.8F * hover);
            if (shade) UiTheme.crescent(g, cx, cy, sign, 0xFF000000 | (hover > 0.5F ? 0xE9E2F6 : 0xB6A8D0));
            else {
                UiTheme.disc(g, cx, cy, sign * 3 / 5, hover > 0.5F ? 0xFFFFE9B8 : 0xFFF0C070);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4 + time * 0.15 * (0.4 + hover);
                    for (int k = sign * 4 / 5; k <= sign + 1; k++) {
                        int px = (int) Math.round(cx + Math.cos(a) * k), py = (int) Math.round(cy + Math.sin(a) * k);
                        g.fill(px, py, px + 1, py + 1, 0xFFE0A858);
                    }
                }
            }
            // sparks that go round the rim
            for (int i = 0; i < 3; i++) {
                double a = time * (0.5 + hover) * (shade ? -1 : 1) + i * Math.PI * 2 / 3;
                int px = (int) Math.round(cx + Math.cos(a) * (r - 2)), py = (int) Math.round(cy + Math.sin(a) * (r - 2));
                g.fill(px - 1, py - 1, px + 1, py + 1, 0xFF000000 | light);
            }
            g.drawCenteredString(Minecraft.getInstance().font, Ink.big(getMessage().getString()), cx, getY() + width + 8, hover > 0.5F ? 0xFF000000 | light : 0xFFE9E2F6);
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
