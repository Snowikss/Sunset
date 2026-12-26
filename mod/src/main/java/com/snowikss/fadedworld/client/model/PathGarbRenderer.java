package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.FallenFx;
import com.snowikss.fadedworld.game.ShardArmorItem;
import com.snowikss.fadedworld.network.GarbPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

/** Puts the clothes ({@link PathGarb}) and the glow ({@link PathAura}) of the first path on players. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class PathGarbRenderer {
    /** See Rays.look: the path in the two low bits, then 1 = clothes and 2 = glow. */
    private static final Map<UUID, Integer> LOOKS = new HashMap<>();
    private static final ModelLayerLocation[] LAYERS = new ModelLayerLocation[4];
    private static final ModelPart[] MODELS = new ModelPart[4];
    /** Cloth on the back: not over a cape, wings or a pack. */
    private static final String[][] CLOTH = {{"cloak"}, {"sway_a", "sway_b", "hood"}, {}, {"cloak"}};
    /** What stands behind the back: not with wings, and farther off when there is a pack on the back. */
    private static final String[][] BEHIND = {{"fan"}, {"wing_r", "wing_l"}, {"wheel"}, {"branch_r", "branch_l"}};
    /** What rises to the eyes: its own wearer does not see it in first person. */
    private static final String[][] TALL = {
            {"body/fan", "right_arm/pauldron_r/bowl_r", "left_arm/pauldron_l/bowl_l"},
            {"body/wing_r", "body/wing_l", "right_arm/pauldron_r/claw_r0", "right_arm/pauldron_r/claw_r1", "right_arm/pauldron_r/claw_r2",
                    "left_arm/pauldron_l/claw_l0", "left_arm/pauldron_l/claw_l1", "left_arm/pauldron_l/claw_l2"},
            {"body/wheel", "body/collar_back", "body/collar_r", "body/collar_l", "body/hover_r", "body/hover_l"},
            {"body/branch_r", "body/branch_l", "left_arm/pauldron_l/blossom_top"}};
    /** How far a thing worn on the back reaches behind the middle of the body, in pixels; 0 = nothing. Set by whoever draws such a thing. */
    public static ToDoubleFunction<Player> pack = p -> 0;
    private static boolean inWorld;

    static {
        for (int i = 0; i < 4; i++) LAYERS[i] = new ModelLayerLocation(FadedWorld.id(PathGarb.TEXTURES[i]), "main");
    }

    public static void onPacket(GarbPacket p) {
        if (p.fresh()) LOOKS.clear();
        LOOKS.putAll(p.looks());
    }

    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (int i = 0; i < 4; i++) e.registerLayerDefinition(LAYERS[i], PathGarb.MESHES.get(i));
    }

    /** Runs again when the resources are reloaded. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void add(EntityRenderersEvent.AddLayers e) {
        for (int i = 0; i < 4; i++) MODELS[i] = e.getEntityModels().bakeLayer(LAYERS[i]);
        for (String skin : e.getSkins()) {
            Object r = e.getSkin(skin);
            if (r instanceof LivingEntityRenderer lr) lr.addLayer(new Worn(lr));
        }
    }

    @SubscribeEvent
    public static void worldBegins(ViewportEvent.ComputeCameraAngles e) {
        inWorld = true;
    }

    @SubscribeEvent
    public static void worldEnds(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) inWorld = false;
    }

    private static final class Worn extends RenderLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> {
        Worn(RenderLayerParent<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer who, float limb, float amount, float partial, float age, float yaw, float pitch) {
            int look = LOOKS.getOrDefault(who.getUUID(), -1);
            if (look < 0 || who.isInvisible() || who.isSpectator()) return;
            int path = look & 3;
            if ((look & 4) != 0) {
                ItemStack chest = who.getItemBySlot(EquipmentSlot.CHEST);
                boolean wings = chest.getItem() instanceof ElytraItem;
                boolean cape = who.isCapeLoaded() && who.getCloakTextureLocation() != null && who.isModelPartShown(PlayerModelPart.CAPE);
                int under = chest.getItem() instanceof ShardArmorItem ? PathGarb.THICK : chest.getItem() instanceof ArmorItem ? PathGarb.ARMOUR : PathGarb.BARE;
                clothes(ps, buffers, light, getParentModel(), path, under, !wings && !cape, !wings, (float) pack.applyAsDouble(who), ownEyes(who), limb, Math.min(1, amount), age);
            }
            if ((look & 8) != 0) glow(ps, buffers, light, who, path, age);
        }

        private static boolean ownEyes(AbstractClientPlayer who) {
            Minecraft mc = Minecraft.getInstance();
            return inWorld && mc.getCameraEntity() == who && mc.options.getCameraType().isFirstPerson();
        }

        private void glow(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer who, int path, float age) {
            // lying, swimming or flying the body is turned, and a ring at the feet would stand on edge
            if (!who.hasPose(Pose.STANDING) && !who.hasPose(Pose.CROUCHING) || FallenFx.isFallen(who.getUUID())) return;
            boolean flat = RenderSystem.getProjectionMatrix().m23() == 0;
            if (inWorld && flat) return;        // the map of shadows of a shader pack
            aura(ps, buffers, light, path, age, who.isCrouching());
        }
    }

    /** The clothes of a path on a body that already stands in its pose. */
    private static void clothes(PoseStack ps, MultiBufferSource buffers, int light, HumanoidModel<?> on, int path, int under, boolean cloth, boolean behind, float pack, boolean ownEyes, float limb, float amount, float age) {
        ModelPart root = MODELS[path];
        ModelPart body = root.getChild("body");
        body.copyFrom(on.body);
        body.visible = on.body.visible;
        root.getChild("right_arm").copyFrom(on.rightArm);
        root.getChild("right_arm").visible = on.rightArm.visible;
        root.getChild("left_arm").copyFrom(on.leftArm);
        root.getChild("left_arm").visible = on.leftArm.visible;
        PathGarb.move(root, path, under, limb, amount, age, on.rightLeg.xRot, on.leftLeg.xRot);
        for (String n : TALL[path]) part(root, n).visible = !ownEyes;
        for (String n : CLOTH[path]) body.getChild(n).visible = cloth && pack <= 0;
        for (String n : BEHIND[path]) {
            ModelPart p = body.getChild(n);
            p.visible = behind && !ownEyes;
            p.z = pack <= 0 ? p.getInitialPose().z : Math.max(p.getInitialPose().z, pack / body.zScale + 1.8F);
        }
        root.render(ps, buffers.getBuffer(RenderType.armorCutoutNoCull(FadedWorld.id("textures/entity/" + PathGarb.TEXTURES[path] + ".png"))), light, OverlayTexture.NO_OVERLAY);
        root.render(ps, buffers.getBuffer(GlowTypes.worn(FadedWorld.id("textures/entity/" + PathGarb.TEXTURES[path] + "_eyes.png"))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private static ModelPart part(ModelPart root, String path) {
        for (String n : path.split("/")) root = root.getChild(n);
        return root;
    }

    private static void aura(PoseStack ps, MultiBufferSource buffers, int light, int path, float age, boolean crouch) {
        ps.pushPose();
        ps.translate(0, crouch ? 1.368 : 1.501, 0);
        ps.scale(-1, -1, 1);
        Matrix4f m = ps.last().pose();
        GlowTypes.Painter out = new GlowTypes.Painter(ps, buffers, light, c -> c);
        PathAura.draw(out, path, age, unit(m.m00(), m.m10(), m.m20()), unit(m.m01(), m.m11(), m.m21()), 1);
        if (inWorld) out.flush();
        else out.now(buffers);
        ps.popPose();
    }

    private static float[] unit(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-6F ? new float[3] : new float[]{x / l, y / l, z / l};
    }

    /** Clothes and glow for a figure on a screen, whatever its player wears in the world. */
    public static void figure(PoseStack ps, MultiBufferSource buffers, int light, HumanoidModel<?> on, int path, float amount, float age) {
        if (MODELS[path] == null) return;
        clothes(ps, buffers, light, on, path, PathGarb.BARE, true, true, 0, false, 1.2F, amount, age);
        aura(ps, buffers, light, path, age, false);
    }

    private PathGarbRenderer() {}
}
