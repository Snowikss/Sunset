package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import com.snowikss.fadedworld.client.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
        int w = Math.min(220, width - 40), x = (width - w) / 2, y = height / 2 - 44;
        boolean begun = minecraft.getLevelSource().levelExists(Act1.WORLD);
        addRenderableWidget(new UiTheme.FadedButton(x, y, w, 24, Component.literal("Акт 0"), b -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new UiTheme.FadedButton(x, y + 46, w, 24, Component.literal(begun ? "Акт 1, продолжить" : "Акт 1"), b -> act1(minecraft, this)));
        addRenderableWidget(new UiTheme.FadedButton(x + w / 4, y + 100, w / 2, 20, Component.literal("Назад"), b -> onClose()));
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
        int y = height / 2 - 44;
        g.drawCenteredString(font, title, width / 2, y - 28, 0xFFE9E2F6);
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, "Ядро, стена и тьма снаружи", width / 2, y + 28, 0xFF9A92A8);
        g.drawCenteredString(font, "По ту сторону: за тьму, проба", width / 2, y + 74, 0xFF9A92A8);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }
}
