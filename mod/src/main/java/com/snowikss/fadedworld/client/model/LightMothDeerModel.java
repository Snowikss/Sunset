package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightMothDeerMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Steps as if the ground could wake up. Frightened, it throws its wings open and everybody sees where it stands. */
public class LightMothDeerModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_moth_deer"), "main");
    private final Turn[] fright, graze;

    public LightMothDeerModel(ModelPart root) {
        super(root);
        for (String s : new String[]{"r", "l"}) know("body/chest/arm_" + s + "/fore_" + s, "body/leg_" + s + "/shin_" + s + "/hock_" + s, "body/wing_" + s, "body/under_" + s, "body/chest/neck/neck_b/head/skull/ear_" + s, "body/chest/neck/neck_b/head/skull/horn_" + s + "0/horn_" + s + "1/horn_" + s + "2");
        know("body/tail");
        fright = pose("wing_r 34 -72 0; wing_l 34 72 0; under_r 4 -66 0; under_l 4 66 0; neck -10 0 0; skull -6 -14 0; ear_r 0 0 24; ear_l 0 0 -24; tail -50 0 0; body + 0 1.4 1; arm_r -10 0 6; arm_l -10 0 -6; leg_r -12 0 0; shin_r 20 0 0; hock_r -8 0 0; leg_l -12 0 0; shin_l 20 0 0; hock_l -8 0 0");
        graze = pose("neck 62 0 0; neck_b 30 0 0; head 4 0 0; chest 6 0 0");
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = Math.min(1, amount * 2), w = swing * 0.70F, calm = (1 - walk) * (1 - alert);
        // It stands with one foot lifted, ready to go; walking it forgets about that.
        float even = Math.max(walk, smooth(Mth.sin(t * 0.03F) * 2));
        ModelPart ar = part("arm_r"), al = part("arm_l"), fr = part("fore_r"), fl = part("fore_l");
        al.xRot = Mth.lerp(even, al.xRot, ar.xRot);
        al.yRot = Mth.lerp(even, al.yRot, -ar.yRot);
        al.zRot = Mth.lerp(even, al.zRot, -ar.zRot);
        fl.y = Mth.lerp(even, fl.y, fr.y);
        fl.xRot = Mth.lerp(even, fl.xRot, fr.xRot);
        fl.yRot = Mth.lerp(even, fl.yRot, -fr.yRot);
        fl.zRot = Mth.lerp(even, fl.zRot, -fr.zRot);
        part("body").y -= Math.abs(Mth.sin(w)) * walk * 0.7F;
        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            float s = i == 0 ? 1 : -1, a = Mth.sin(w) * s, ua = Math.max(0, Mth.cos(w) * s), ub = Math.max(0, -Mth.cos(w) * s);
            part("arm_" + n).xRot += (a * 0.42F - ua * 0.22F) * walk;
            part("fore_" + n).xRot += ua * 0.85F * walk;
            part("leg_" + n).xRot += (-a * 0.38F - ub * 0.12F) * walk;
            part("shin_" + n).xRot += ub * 0.40F * walk;
            part("hock_" + n).xRot += ub * 0.35F * walk;
            // Folded wings breathe; frightened ones beat.
            float open = 0.05F + 0.05F * Mth.sin(t * 0.05F), beat = alert * 0.42F * Mth.sin(t * 0.62F);
            part("wing_" + n).yRot -= s * (open + beat);
            part("under_" + n).yRot -= s * (open * 0.7F + beat * 0.8F);
            part("wing_" + n).zRot += s * 0.02F * Mth.sin(w * 2) * walk;
            float tick = Math.max(0, Mth.sin(t * 0.045F + i * 2.2F) - 0.9F) * 7 * Mth.sin(t * 1.3F);
            part("ear_" + n).zRot += s * (tick * 0.6F + 0.06F * Mth.sin(t * 0.06F));
            for (int j = 1; j < 3; j++) part("horn_" + n + j).xRot += 0.06F * Mth.sin(t * 0.07F - j * 0.8F + i) + alert * 0.10F * Mth.sin(t * 1.1F + j);
        }
        part("neck").xRot += walk * 0.07F * Mth.sin(w * 2) + calm * 0.02F * Mth.sin(t * 0.04F);
        part("neck").yRot += yaw * 0.4F;
        part("head").yRot += 0;
        part("skull").yRot += yaw * 0.4F + calm * 0.18F * Mth.sin(t * 0.026F);
        part("skull").xRot += pitch * 0.4F;
        part("tail").zRot += 0.3F * Mth.sin(t * 0.5F) * Math.max(0, Mth.sin(t * 0.07F));
        add(graze, calm * smooth(Mth.sin(t * 0.03F) * 3 - 1.2F));
        add(fright, alert);
        part("body").x += alert * 0.10F * Mth.sin(t * 2.3F);      // it trembles
    }

    public static LayerDefinition createBodyLayer() {
        return LightMothDeerMesh.create();
    }
}
