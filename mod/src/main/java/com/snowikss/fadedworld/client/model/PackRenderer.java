package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.PackMesh;
import com.snowikss.fadedworld.game.ShardArmorItem;
import com.snowikss.fadedworld.network.PackPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The scout's pack on a back and in a hand. The model: tools/models/pack.py, its movement: {@link PackShape}. */
public final class PackRenderer {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("pack"), "main");
    private static final ResourceLocation TEX = FadedWorld.id("textures/entity/pack.png"), EYES = FadedWorld.id("textures/entity/pack_eyes.png");
    private static final Map<UUID, Integer> WORN = new HashMap<>();

    public static void onPacket(PackPacket p) {
        if (p.fresh()) WORN.clear();
        WORN.putAll(p.worn());
    }

    /** Cells taken in the pack on this back, -1 without a pack. */
    public static int worn(UUID who) {
        return WORN.getOrDefault(who, -1);
    }

    /** How far the pack stands out from this back, in pixels of the model; 0 when nothing hangs there. */
    public static double depth(Player who) {
        ItemStack chest = who.getItemBySlot(EquipmentSlot.CHEST);
        if (worn(who.getUUID()) < 0 || chest.getItem() instanceof ElytraItem) return 0;
        return chest.getItem() instanceof ShardArmorItem ? 8.2 : chest.getItem() instanceof ArmorItem ? 7.7 : 6.9;
    }

    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(LAYER, PackMesh::create);
    }

    /** Runs again when the resources are reloaded. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void add(EntityRenderersEvent.AddLayers e) {
        ModelPart model = e.getEntityModels().bakeLayer(LAYER);
        for (String skin : e.getSkins()) {
            Object r = e.getSkin(skin);
            if (r instanceof LivingEntityRenderer lr) lr.addLayer(new OnBack(lr, model));
        }
    }

    private static void draw(ModelPart model, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        model.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay);
        model.render(ps, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private static final class OnBack extends RenderLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> {
        private final ModelPart model;

        OnBack(RenderLayerParent<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> parent, ModelPart model) {
            super(parent);
            this.model = model;
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer who, float limb, float amount, float partial, float age, float yaw, float pitch) {
            if (worn(who.getUUID()) < 0 || who.isInvisible() || who.isSpectator()) return;
            ItemStack chest = who.getItemBySlot(EquipmentSlot.CHEST);
            int under = chest.getItem() instanceof ShardArmorItem ? PathGarb.THICK : chest.getItem() instanceof ArmorItem ? PathGarb.ARMOUR : PathGarb.BARE;
            model.getChild("body").copyFrom(getParentModel().body);
            PackShape.move(model, under, limb, Math.min(1, amount), age);
            // Wings need the back for themselves: only the straps stay.
            model.getChild("body").getChild("bag").visible = !(chest.getItem() instanceof ElytraItem);
            draw(model, ps, buffers, light, OverlayTexture.NO_OVERLAY);
        }
    }

    /** In a hand, on the ground and in a frame; the slot has a picture of its own. */
    public static final class Held extends BlockEntityWithoutLevelRenderer {
        private static Held instance;
        private ModelPart model;

        private Held() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        public static Held get() {
            if (instance == null) instance = new Held();
            return instance;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext where, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
            if (model == null) {
                model = Minecraft.getInstance().getEntityModels().bakeLayer(LAYER);
                PackShape.move(model, PathGarb.BARE, 0, 0, 0);
                model.getChild("body").getChild("straps").visible = false;
            }
            ps.pushPose();
            // The middle of the bag, about 5 down and 4 back from the neck, goes to the middle of the block.
            ps.translate(0.5F, 0.5F, 0.5F);
            ps.scale(-1, -1, 1);
            ps.translate(0, -4.2F / 16, -4.4F / 16);
            draw(model, ps, buffers, light, overlay);
            ps.popPose();
        }
    }

    private PackRenderer() {}
}
