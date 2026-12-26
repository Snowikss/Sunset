package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.GestureModel;
import com.snowikss.fadedworld.network.GesturePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * What the player's own hands do when they stroke or scold somebody, seen by everybody and in the first person.
 * The renderer's model is lent for one player and one frame and given back at once, so armour, held things and layers of other mods follow along;
 * if another mod keeps the renderer for itself, the gesture is simply not drawn.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Gestures {
    private static final class Gesture {
        final int kind;
        int age;

        Gesture(int kind) {
            this.kind = kind;
        }
    }

    private static final Map<Integer, Gesture> ACTIVE = new HashMap<>();
    @SuppressWarnings("unchecked")
    private static final GestureModel<AbstractClientPlayer>[] MODELS = new GestureModel[2];
    /** Held still by the CI pictures. */
    public static float frozen = -1;
    private static Field modelField;
    private static boolean broken;
    private static EntityModel<?> lent;

    public static void start(int player, int kind) {
        ACTIVE.put(player, new Gesture(kind));
    }

    public static boolean busy(int player) {
        return ACTIVE.containsKey(player);
    }

    public static void reset() {
        ACTIVE.clear();
    }

    private static float time(Gesture g, float partial) {
        return frozen >= 0 ? frozen : g.age + partial;
    }

    private static GestureModel<AbstractClientPlayer> model(AbstractClientPlayer p) {
        int i = "slim".equals(p.getModelName()) ? 1 : 0;
        if (MODELS[i] == null) MODELS[i] = new GestureModel<>(i == 1);
        return MODELS[i];
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || frozen >= 0) return;
        if (Minecraft.getInstance().level == null) ACTIVE.clear();
        ACTIVE.values().removeIf(g -> ++g.age >= GesturePacket.TICKS[g.kind]);
    }

    // ------------------------------------------------------------------ seen by others

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre e) {
        Gesture g = ACTIVE.get(e.getEntity().getId());
        if (g == null || broken || !(e.getEntity() instanceof AbstractClientPlayer p)) return;
        GestureModel<AbstractClientPlayer> m = model(p);
        m.kind = g.kind;
        m.time = time(g, e.getPartialTick());
        try {
            if (modelField == null) {
                // The only field of that kind there; looked up by type, because its name differs between the game and the workshop.
                for (Field f : LivingEntityRenderer.class.getDeclaredFields()) if (EntityModel.class.isAssignableFrom(f.getType())) modelField = f;
                modelField.setAccessible(true);
            }
            lent = e.getRenderer().getModel();
            modelField.set(e.getRenderer(), m);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;
            lent = null;
            FadedWorld.LOGGER.warn("Player gestures are off: {}", ex.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderPlayerEvent.Post e) {
        if (lent == null) return;
        try {
            modelField.set(e.getRenderer(), lent);
        } catch (ReflectiveOperationException ex) {
            broken = true;
        }
        lent = null;
    }

    // ------------------------------------------------------------------ seen by oneself

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        AbstractClientPlayer p = Minecraft.getInstance().player;
        Gesture g = p == null ? null : ACTIVE.get(p.getId());
        if (g == null || p.isInvisible() && g.kind != GesturePacket.SCARF) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        float t = time(g, e.getPartialTick()), k = GestureModel.strength(g.kind, t);
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        if (g.kind == GesturePacket.SCOLD) {
            // a raised finger, wagging from the wrist
            pose.translate(0.5, -1.6 + 0.78 * k, -0.95);
            pose.mulPose(Axis.XP.rotationDegrees(-14));
            pose.mulPose(Axis.ZP.rotationDegrees(10 + GestureModel.wag(t) * 15));
        } else if (g.kind == GesturePacket.SCARF) {
            // the forearm comes up across the face
            pose.translate(0.35, -1.15 + 0.95 * k * Math.min(1, t / 9), -0.55);
            pose.mulPose(Axis.ZP.rotationDegrees(48));
            pose.mulPose(Axis.XP.rotationDegrees(-32));
        } else {
            // an open hand going to and fro over a warm head
            pose.translate(0.46, -0.95 + 0.68 * k + Math.abs(GestureModel.stroke(t)) * 0.03, -0.4);
            pose.mulPose(Axis.YP.rotationDegrees(24 + GestureModel.stroke(t) * 11));
            pose.mulPose(Axis.XP.rotationDegrees(-66 + Mth.cos(t * 0.42F) * 5));
            pose.translate(0, GestureModel.stroke(t) * 0.05, 0);
        }
        GestureModel<AbstractClientPlayer> m = model(p);
        m.kind = g.kind;
        m.showFinger(g.kind == GesturePacket.SCOLD);
        m.rightArm.resetPose();
        m.rightArm.setPos(0, 0, 0);
        m.rightSleeve.copyFrom(m.rightArm);
        m.rightArm.visible = m.rightSleeve.visible = true;
        var skin = p.getSkinTextureLocation();
        m.rightArm.render(pose, e.getMultiBufferSource().getBuffer(RenderType.entitySolid(skin)), e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        m.rightSleeve.render(pose, e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(skin)), e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private Gestures() {}
}
