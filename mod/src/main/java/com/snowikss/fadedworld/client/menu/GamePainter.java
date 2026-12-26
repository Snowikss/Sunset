package com.snowikss.fadedworld.client.menu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

/** Draws the main menu with the game's own means. */
@OnlyIn(Dist.CLIENT)
public final class GamePainter implements MenuPainter {
    private static final String[] PICTURES = {"sky", "far", "middle", "near", "sun", "halo", "mist", "fx", "plates"};
    private static final Map<String, ResourceLocation> PLACES = new HashMap<>();

    static {
        for (String s : PICTURES) PLACES.put(s, FadedWorld.id("textures/gui/menu/" + s + ".png"));
    }

    private final GuiGraphics g;

    public GamePainter(GuiGraphics g) {
        this.g = g;
    }

    /** All pictures are in their places; without one of them the old menu is shown. */
    public static boolean ready() {
        var all = Minecraft.getInstance().getResourceManager();
        return PLACES.values().stream().allMatch(p -> all.getResource(p).isPresent());
    }

    @Override
    public void triangles(String picture, float[] v, int n, int argb, boolean add) {
        if ((argb >>> 24) == 0 || n < 12) return;
        // also sends what the game has gathered before, so the order stays
        g.setColor((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        RenderSystem.enableBlend();
        if (add) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, PLACES.get(picture));
        var pose = g.pose().last().pose();
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
        for (int i = 0; i + 3 < n; i += 4) b.vertex(pose, v[i], v[i + 1], 0).uv(v[i + 2], v[i + 3]).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, 1);
    }

    @Override
    public void text(String s, float x, float y, int argb) {
        if ((argb >>> 24) < 10) return; // the game draws almost clear words as solid ones
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.drawString(Minecraft.getInstance().font, s, 0, 0, argb, true);
        g.pose().popPose();
    }
}
