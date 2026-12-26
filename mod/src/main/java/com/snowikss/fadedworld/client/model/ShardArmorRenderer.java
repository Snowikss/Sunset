package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.DawnArmorMesh;
import com.snowikss.fadedworld.client.model.mesh.DuskArmorMesh;
import com.snowikss.fadedworld.game.ShardArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The worn armour of Light and Darkness: one model a side, its parts are shown by slot; a second pass lets the light in it glow. */
public final class ShardArmorRenderer {
    private static final Map<ShardArmorItem.Side, ModelLayerLocation> LAYERS = new EnumMap<>(ShardArmorItem.Side.class);
    private static final Map<ShardArmorItem.Side, Worn> MODELS = new EnumMap<>(ShardArmorItem.Side.class);
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static {
        for (var s : ShardArmorItem.Side.values()) LAYERS.put(s, new ModelLayerLocation(FadedWorld.id(s.id + "_armor"), "main"));
    }

    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(LAYERS.get(ShardArmorItem.Side.DAWN), DawnArmorMesh::create);
        e.registerLayerDefinition(LAYERS.get(ShardArmorItem.Side.DUSK), DuskArmorMesh::create);
    }

    /** Runs again when the resources are reloaded. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addGlow(EntityRenderersEvent.AddLayers e) {
        for (var side : ShardArmorItem.Side.values()) MODELS.put(side, new Worn(e.getEntityModels().bakeLayer(LAYERS.get(side)), side));
        for (String skin : e.getSkins()) {
            Object r = e.getSkin(skin);
            if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr) lr.addLayer(new Glow(lr));
        }
        Object stand = e.getRenderer(net.minecraft.world.entity.EntityType.ARMOR_STAND);
        if (stand instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr) lr.addLayer(new Glow(lr));
    }

    private static Worn model(ShardArmorItem.Side side) {
        return MODELS.computeIfAbsent(side, s -> new Worn(Minecraft.getInstance().getEntityModels().bakeLayer(LAYERS.get(s)), s));
    }

    public static IClientItemExtensions extension() {
        return new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity who, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                // asked of the item: this object is made while the item itself is still being built
                Worn m = model(((ShardArmorItem) stack.getItem()).side);
                m.dress(slot);
                return m;
            }
        };
    }

    /** The first parts on every limb end in the letter of their slot, see tools/models/shard_armor.py. */
    static final class Worn extends HumanoidModel<LivingEntity> {
        private static final String[][] DAWN = {{"head", "helm_h"}, {"body", "cuirass_c"}, {"right_arm", "arm_r_c"}, {"left_arm", "arm_l_c"}, {"body", "belt_l"},
                {"right_leg", "thigh_r_l"}, {"left_leg", "thigh_l_l"}, {"right_leg", "boot_r_f"}, {"left_leg", "boot_l_f"}};
        private static final String[][] DUSK = {{"head", "hood_h"}, {"body", "coat_c"}, {"right_arm", "sleeve_r_c"}, {"left_arm", "sleeve_l_c"}, {"body", "sash_l"},
                {"right_leg", "leg_r_l"}, {"left_leg", "leg_l_l"}, {"right_leg", "shoe_r_f"}, {"left_leg", "shoe_l_f"}};

        private final ShardArmorItem.Side side;
        private final Map<Character, List<ModelPart>> pieces = new java.util.HashMap<>();
        private final List<ModelPart> front = new ArrayList<>(), back = new ArrayList<>();

        Worn(ModelPart root, ShardArmorItem.Side side) {
            super(root);
            this.side = side;
            for (String[] n : side == ShardArmorItem.Side.DAWN ? DAWN : DUSK) {
                pieces.computeIfAbsent(n[1].charAt(n[1].length() - 1), k -> new ArrayList<>()).add(root.getChild(n[0]).getChild(n[1]));
            }
            ModelPart body = root.getChild("body");
            if (side == ShardArmorItem.Side.DAWN) {
                front.add(body.getChild("belt_l").getChild("tabard_l"));
                back.add(body.getChild("belt_l").getChild("tabard_b_l"));
            } else {
                front.add(body.getChild("sash_l").getChild("front_end_l"));
                front.add(body.getChild("sash_l").getChild("front2_end_l"));
                back.add(body.getChild("coat_c").getChild("cloak_r_c"));
                back.add(body.getChild("coat_c").getChild("cloak_l_c"));
            }
        }

        void dress(EquipmentSlot slot) {
            char c = switch (slot) {
                case HEAD -> 'h';
                case CHEST -> 'c';
                case LEGS -> 'l';
                default -> 'f';
            };
            pieces.forEach((k, parts) -> parts.forEach(p -> p.visible = k == c));
        }

        /** Which limbs take part; the game does the same for its own armour. */
        void limbs(EquipmentSlot slot) {
            setAllVisible(false);
            head.visible = slot == EquipmentSlot.HEAD;
            body.visible = slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS;
            rightArm.visible = leftArm.visible = slot == EquipmentSlot.CHEST;
            rightLeg.visible = leftLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay, float r, float g, float b, float a) {
            // cloth goes with the legs under it instead of letting them through
            float ahead = Math.min(rightLeg.xRot, leftLeg.xRot) - body.xRot, behind = Math.max(rightLeg.xRot, leftLeg.xRot) - body.xRot;
            for (ModelPart p : front) p.xRot = Math.max(-1.5F, Math.min(0, ahead)) - 0.05F;
            for (ModelPart p : back) p.xRot = Math.min(1.2F, Math.max(0, behind) * (side == ShardArmorItem.Side.DUSK ? 0.7F : 1)) + 0.08F;
            super.renderToBuffer(pose, out, light, overlay, r, g, b, a);
        }
    }

    private static final class Glow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        Glow(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T who, float limb, float amount, float partial, float age, float yaw, float pitch) {
            for (EquipmentSlot slot : SLOTS) {
                ItemStack s = who.getItemBySlot(slot);
                if (!(s.getItem() instanceof ShardArmorItem a) || a.getEquipmentSlot() != slot) continue;
                Worn m = model(a.side);
                getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) m);
                m.dress(slot);
                m.limbs(slot);
                RenderType type = GlowTypes.worn(FadedWorld.id("textures/entity/" + a.side.id + "_armor_eyes.png"));
                m.renderToBuffer(pose, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        }
    }

    private ShardArmorRenderer() {}
}
