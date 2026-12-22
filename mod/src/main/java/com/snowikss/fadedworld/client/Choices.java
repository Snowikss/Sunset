package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.ChoicePacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Two small plates over somebody who waits for an answer. No window: the player looks at one and presses "use".
 * They are seen through walls, because the question is often asked from behind a door.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Choices {
    private static final ResourceLocation TEX = FadedWorld.id("textures/gui/choices.png");
    /** By Warmling.choice(): columns of the picture and words. */
    private static final int[][] SIGN = {{}, {0, 1}, {2, 3}};
    private static final String[][] WORD = {{}, {"Входите!", "Не сейчас"}, {"Отругать", "Простить"}};
    private static final double REACH = 16;
    private static int hovered = -1;
    private static boolean hoveredFirst;

    /** Called by WorldRenderer right after the Wall of Darkness, which would cover them otherwise. */
    static void render(RenderLevelStageEvent e) {
        hovered = -1;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.isSpectator()) return;
        Camera cam = e.getCamera();
        Vec3 eye = cam.getPosition(), look = new Vec3(cam.getLookVector()), right = new Vec3(cam.getLeftVector()).scale(-1), up = new Vec3(cam.getUpVector());
        // First which plate is looked at, then the drawing: only one may shine.
        double best = 1;
        for (Entity q : mc.level.entitiesForRendering()) {
            if (!(q instanceof Warmling w) || w.choice() == 0 || w.distanceTo(mc.player) > REACH) continue;
            for (int i = 0; i < 2; i++) {
                double size = size(w, eye, e.getPartialTick());
                Vec3 d = plate(w, i, size, eye, right, e.getPartialTick()).subtract(eye);
                double t = d.dot(look);
                if (t <= 0) continue;
                Vec3 off = d.subtract(look.scale(t));
                double miss = Math.max(Math.abs(off.dot(right)), Math.abs(off.dot(up))) / (size * 0.62);
                if (miss < best) {
                    best = miss;
                    hovered = w.getId();
                    hoveredFirst = i == 0;
                }
            }
        }
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        // "No depth test" of a render type only means that it does not switch the test on.
        RenderSystem.disableDepthTest();
        for (Entity q : mc.level.entitiesForRendering())
            if (q instanceof Warmling w && w.choice() != 0 && w.distanceTo(mc.player) <= REACH) draw(e.getPoseStack(), buf, mc.font, cam, w, right, e.getPartialTick());
        buf.endBatch();
        RenderSystem.enableDepthTest();
    }

    /** Far plates grow a little, so that they are always easy to press. */
    private static double size(Warmling w, Vec3 eye, float partial) {
        return Mth.clamp(w.getEyePosition(partial).distanceTo(eye) * 0.085, 0.3, 1.1);
    }

    private static Vec3 plate(Warmling w, int i, double size, Vec3 eye, Vec3 right, float partial) {
        double up = w.getBbHeight() + 0.55 + size / 2 + (w.speech().isEmpty() ? 0 : 0.45) + Math.sin((w.tickCount + partial) * 0.09 + i) * 0.02;
        return w.getPosition(partial).add(0, up, 0).add(right.scale((i == 0 ? -0.58 : 0.58) * size));
    }

    private static void draw(PoseStack ps, MultiBufferSource buf, Font font, Camera cam, Warmling w, Vec3 right, float partial) {
        Vec3 eye = cam.getPosition();
        double size = size(w, eye, partial);
        if (!w.speech().isEmpty()) {
            // The question itself is heard through the door too.
            var lines = font.split(net.minecraft.network.chat.Component.literal(w.speech()), 150);
            Vec3 at = w.getPosition(partial).add(0, w.getBbHeight() + 0.35 + lines.size() * 0.22, 0).subtract(eye);
            ps.pushPose();
            ps.translate(at.x, at.y, at.z);
            ps.mulPose(cam.rotation());
            ps.scale(-0.022F, -0.022F, 0.022F);
            for (int k = 0; k < lines.size(); k++)
                font.drawInBatch(lines.get(k), -font.width(lines.get(k)) / 2F, k * 10, 0xFFFFE3B0, false, ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0xB0140C10, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
        for (int i = 0; i < 2; i++) {
            boolean on = hovered == w.getId() && hoveredFirst == (i == 0);
            Vec3 at = plate(w, i, size, eye, right, partial).subtract(eye);
            float half = (float) size / 2 * (on ? 1.14F : 1);
            ps.pushPose();
            ps.translate(at.x, at.y, at.z);
            ps.mulPose(cam.rotation());
            Matrix4f m = ps.last().pose();
            float u = SIGN[w.choice()][i] / 4F, v = on ? 0.5F : 0;
            // The camera's own x goes to the left, hence the mirrored picture.
            VertexConsumer c = buf.getBuffer(RenderType.textSeeThrough(TEX));
            int a = on ? 255 : 225;
            c.vertex(m, half, half, 0).color(255, 255, 255, a).uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
            c.vertex(m, half, -half, 0).color(255, 255, 255, a).uv(u, v + 0.5F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            c.vertex(m, -half, -half, 0).color(255, 255, 255, a).uv(u + 0.25F, v + 0.5F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            c.vertex(m, -half, half, 0).color(255, 255, 255, a).uv(u + 0.25F, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
            if (on) {
                String word = WORD[w.choice()][i];
                float s = (float) size * 0.03F;
                ps.translate(0, half + s * 12, 0);
                ps.scale(-s, -s, s);
                font.drawInBatch(word, -font.width(word) / 2F, 0, 0xFFFFE3B0, false, ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0xB0241810, LightTexture.FULL_BRIGHT);
            }
            ps.popPose();
        }
    }

    @SubscribeEvent
    public static void press(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || hovered < 0) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        Minecraft mc = Minecraft.getInstance();
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || mc.player == null) return;
        Net.CHANNEL.sendToServer(new ChoicePacket(hovered, hoveredFirst));
        mc.player.playSound(net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.6F, hoveredFirst ? 1.3F : 1.0F);
    }

    private Choices() {}
}
