package net.minecraft.client.model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
/** Only walking and looking around; enough for a preview. */
public class HumanoidModel<T> extends EntityModel<T> {
    public final ModelPart head, hat, body, rightArm, leftArm, rightLeg, leftLeg, all;
    public HumanoidModel(ModelPart r, java.util.function.Function<net.minecraft.resources.ResourceLocation, net.minecraft.client.renderer.RenderType> f) {
        all = r; head = r.getChild("head"); hat = r.getChild("hat"); body = r.getChild("body"); rightArm = r.getChild("right_arm"); leftArm = r.getChild("left_arm"); rightLeg = r.getChild("right_leg"); leftLeg = r.getChild("left_leg");
    }
    public void setupAnim(T e, float s, float a, float age, float yaw, float pitch) {
        head.yRot = yaw * Mth.DEG_TO_RAD; head.xRot = pitch * Mth.DEG_TO_RAD;
        rightArm.xRot = Mth.cos(s * .6662F + Mth.PI) * a; leftArm.xRot = Mth.cos(s * .6662F) * a;
        rightLeg.xRot = Mth.cos(s * .6662F) * 1.4F * a; leftLeg.xRot = Mth.cos(s * .6662F + Mth.PI) * 1.4F * a;
    }
}
