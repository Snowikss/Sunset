package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.io.IOException;

/** Gives the quads of a {@link Drawing} to the game, as many at once as have the same texture and the same way of mixing. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Brush implements Drawing.Pen {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[Drawing.TEXTURES.length];
    private static ShaderInstance shader;
    private Matrix4f at;
    private BufferBuilder buf;
    private int texture = -1;
    private boolean add;

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), FadedWorld.id("menu"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
    }

    /** Runs what draws, in the measure of the pictures, `z` above the page. */
    void paint(GuiGraphics g, float z, Runnable what) {
        g.flush();
        float s = g.guiHeight() / (float) Drawing.H;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2F, Drawing.CY * s, z);
        g.pose().scale(s, s, 1);
        at = g.pose().last().pose();
        texture = -1;
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        what.run();
        send();
        texture = -1;
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        g.pose().popPose();
    }

    private void send() {
        if (texture < 0) return;
        if (TEXTURES[texture] == null) TEXTURES[texture] = FadedWorld.id("textures/gui/act1/" + Drawing.TEXTURES[texture] + ".png");
        RenderSystem.setShader(shader == null ? GameRenderer::getPositionTexColorShader : () -> shader);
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
}
