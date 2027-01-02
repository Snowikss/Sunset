package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The arm that holds a thing in the first person. The game draws an arm only when the hand is empty, so lanterns and blades hung in the air.
 * The thing itself is still drawn by the game; we find out where its grip is and close a fist around it. Empty hands are drawn here too.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class HoldingArm {
    /** Where a thing is held, in the pixels of its model, and the way from the fist to the elbow. tools/preview draws the same (arm_hand). */
    private record Grip(Vector3f at, Vector3f way) {}

    private static final Vector3f FROM_BELOW = new Vector3f(0.42F, -0.72F, 0.55F);
    private static final Grip LANTERN = new Grip(new Vector3f(8, 15.4F, 8), new Vector3f(0.75F, -0.42F, 0.5F));
    private static final Grip GLAIVE = new Grip(new Vector3f(8, 3.2F, 8), FROM_BELOW);
    private static final Grip BLADE = new Grip(new Vector3f(8, -2.4F, 8), FROM_BELOW);
    private static final Grip TOOL = new Grip(new Vector3f(3.5F, 3.5F, 8), FROM_BELOW);
    private static final Grip THING = new Grip(new Vector3f(7, 3, 8), FROM_BELOW);
    private static final Grip BLOCK = new Grip(new Vector3f(8, 0, 8), FROM_BELOW);
    private static final float SCALE = 0.68F;

    /** Empty hands: small and low in the corners. The game's own pose is made for one hand; two of them stood like posts at the sides. */
    private static final Vector3f EMPTY = new Vector3f(-0.02F, 0.07F, 0), EMPTY_WAY = new Vector3f(0.55F, -0.5F, 0.6F);
    private static final float EMPTY_SCALE = 0.56F;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        ItemStack s = e.getItemStack();
        if (p == null || p.isInvisible() || p.isScoping() || p.isAutoSpinAttack() || s.is(Items.FILLED_MAP) || s.getItem() instanceof ProjectileWeaponItem) return;
        if (OwnBody.hidesHands(p, e.getInterpolatedPitch())) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
        boolean main = e.getHand() == InteractionHand.MAIN_HAND, left = (main ? p.getMainArm() : p.getMainArm().getOpposite()) == HumanoidArm.LEFT;
        PoseStack pose = e.getPoseStack();
        if (s.isEmpty()) {
            // a big map is held by both hands and drawn by the game; the second empty hand belongs to First-person Model and goes with it
            if (!main && (p.getMainHandItem().is(Items.FILLED_MAP) || !OwnBody.on())) return;
            e.setCanceled(true);
            pose.pushPose();
            follow(pose, p, s, e, left ? -1 : 1);
            arm(pose, renderer, p, e, left, new Vector3f(left ? -EMPTY.x : EMPTY.x, EMPTY.y, EMPTY.z), EMPTY_WAY, EMPTY_SCALE);
            pose.popPose();
            return;
        }
        BakedModel model = mc.getItemRenderer().getModel(s, p.level(), p, p.getId());
        Grip grip = grip(s, model);
        if (grip == null) return;
        pose.pushPose();
        if (follow(pose, p, s, e, left ? -1 : 1)) {
            PoseStack held = new PoseStack();
            model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, held, left);
            held.translate(-0.5F, -0.5F, -0.5F);
            arm(pose, renderer, p, e, left, held.last().pose().transformPosition(new Vector3f(grip.at).div(16)), grip.way, SCALE);
        }
        pose.popPose();
    }

    private static void arm(PoseStack pose, PlayerRenderer renderer, LocalPlayer p, RenderHandEvent e, boolean left, Vector3f fist, Vector3f way, float scale) {
        pose.translate(fist.x, fist.y, fist.z);
        // the arm's own long axis goes from the shoulder to the fist
        Vector3f y = new Vector3f(left ? way.x : -way.x, -way.y, -way.z).normalize(), x = new Vector3f(y.y, -y.x, 0).normalize();
        pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, new Vector3f(x).cross(y))));
        pose.scale(scale, scale, scale);
        pose.translate((left ? -6 : 6) / 16F, -10 / 16F, 0);
        if (left) renderer.renderLeftHand(pose, e.getMultiBufferSource(), e.getPackedLight(), p);
        else renderer.renderRightHand(pose, e.getMultiBufferSource(), e.getPackedLight(), p);
    }

    @Nullable
    private static Grip grip(ItemStack s, BakedModel model) {
        if (s.is(ModItems.LIGHT_LANTERN.get()) || s.is(ModItems.DARK_LANTERN.get())) return LANTERN;
        if (s.is(ModItems.DAWN_GLAIVE.get()) || s.is(ModItems.MOTH_GLAIVE.get())) return GLAIVE;
        if (s.is(ModItems.DARK_BLADE.get()) || s.is(ModItems.BELL_BLADE.get()) || s.is(ModItems.DUSK_BLADE.get())) return BLADE;
        if (model.isCustomRenderer()) return null;   // shields, tridents: their shape is not known here
        return s.getItem() instanceof TieredItem ? TOOL : model.isGui3d() ? BLOCK : THING;
    }

    /** The same steps as ItemInHandRenderer takes before it draws the thing; false = a movement we do not follow. */
    private static boolean follow(PoseStack pose, LocalPlayer p, ItemStack s, RenderHandEvent e, int side) {
        float down = -0.52F + e.getEquipProgress() * -0.6F;
        if (p.isUsingItem() && p.getUseItemRemainingTicks() > 0 && p.getUsedItemHand() == e.getHand()) {
            float left = p.getUseItemRemainingTicks() - e.getPartialTick() + 1, used = s.getUseDuration() - left + 1;
            switch (s.getUseAnimation()) {
                case NONE, BLOCK -> pose.translate(side * 0.56F, down, -0.72F);
                case EAT, DRINK -> {
                    float k = left / s.getUseDuration();
                    if (k < 0.8F) pose.translate(0, Mth.abs(Mth.cos(left / 4 * Mth.PI) * 0.1F), 0);
                    float near = 1 - (float) Math.pow(k, 27);
                    pose.translate(near * 0.6F * side, near * -0.5F, 0);
                    pose.mulPose(Axis.YP.rotationDegrees(side * near * 90));
                    pose.mulPose(Axis.XP.rotationDegrees(near * 10));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * near * 30));
                    pose.translate(side * 0.56F, down, -0.72F);
                }
                case BOW -> {
                    pose.translate(side * 0.56F, down, -0.72F);
                    pose.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
                    pose.mulPose(Axis.XP.rotationDegrees(-13.935F));
                    pose.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
                    float t = used / 20, k = Math.min(1, (t * t + t * 2) / 3);
                    if (k > 0.1F) pose.translate(0, Mth.sin((used - 0.1F) * 1.3F) * (k - 0.1F) * 0.004F, 0);
                    pose.translate(0, 0, k * 0.04F);
                    pose.scale(1, 1, 1 + k * 0.2F);
                    pose.mulPose(Axis.YN.rotationDegrees(side * 45));
                }
                default -> {
                    return false;
                }
            }
            return true;
        }
        float swing = e.getSwingProgress(), root = Mth.sqrt(swing) * Mth.PI;
        pose.translate(side * -0.4F * Mth.sin(root), 0.2F * Mth.sin(root * 2), -0.2F * Mth.sin(swing * Mth.PI));
        pose.translate(side * 0.56F, down, -0.72F);
        pose.mulPose(Axis.YP.rotationDegrees(side * (45 + Mth.sin(swing * swing * Mth.PI) * -20)));
        float blow = Mth.sin(root);
        pose.mulPose(Axis.ZP.rotationDegrees(side * blow * -20));
        pose.mulPose(Axis.XP.rotationDegrees(blow * -80));
        pose.mulPose(Axis.YP.rotationDegrees(side * -45));
        return true;
    }

    private HoldingArm() {}
}
