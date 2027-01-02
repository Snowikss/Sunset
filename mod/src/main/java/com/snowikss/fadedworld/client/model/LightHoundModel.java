package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightHoundMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** A lean runner with its nose to the trail. It crouches, and then it is in the air with both claws out. */
public class LightHoundModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_hound"), "main");
    private final Turn[] crouch, leap, track;
    private final ModelPart[] mane;

    public LightHoundModel(ModelPart root) {
        super(root);
        for (String s : new String[]{"r", "l"}) know("body/chest/arm_" + s + "/fore_" + s + "/hand_" + s, "body/leg_" + s + "/shin_" + s + "/hock_" + s + "/foot_" + s, "body/chest/neck/head/skull/ear_" + s);
        know("body/chest/neck/head/skull/jaw", "body/tail/tail_b/tail_c");
        crouch = pose("body + 0 3.4 1.5; body -5 0 0; chest 12 0 0; neck 16 0 0; skull -22 0 0; jaw 10 0 0; arm_r -44 0 0; fore_r 20 0 0; hand_r 14 0 0; arm_l -44 0 0; fore_l 20 0 0; hand_l 14 0 0; leg_r -34 0 0; shin_r 42 0 0; hock_r -22 0 0; leg_l -34 0 0; shin_l 42 0 0; hock_l -22 0 0; tail 26 0 0");
        leap = pose("body + 0 -9 0; body -24 0 0; chest -6 0 0; neck 26 0 0; skull 44 0 0; jaw 28 0 0; arm_r -62 0 14; fore_r -24 0 0; hand_r 22 0 0; arm_l -78 0 -14; fore_l -14 0 0; hand_l 22 0 0; leg_r 52 0 0; shin_r -40 0 0; leg_l 40 0 0; shin_l -34 0 0; tail 24 0 0");
        track = pose("body + 0 0.8 0; chest 10 0 0; neck 44 0 0; skull -6 0 0; arm_r -12 0 0; arm_l -12 0 0; tail 14 0 0");
        mane = row("body", "mane", 4);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float run = Math.min(1, amount * 1.6F), w = swing * 0.80F, free = strike > 0 ? 0 : 1;
        float gallop = smooth((amount - 0.75F) / 0.25F);          // at full speed both hands go together
        part("body").y -= Math.abs(Mth.sin(w)) * run * 1.3F;
        part("body").xRot += Mth.sin(w * 2 + 0.6F) * run * 0.03F + Mth.sin(w) * gallop * 0.12F;
        part("chest").xRot -= Mth.sin(w) * gallop * 0.16F;
        part("body").zRot += Mth.sin(w) * run * 0.03F * (1 - gallop);
        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            float front = i == 0 ? 0 : Mth.lerp(gallop, Mth.PI, 0.5F), rear = i == 0 ? Mth.lerp(gallop, Mth.PI, 2.6F) : Mth.lerp(gallop, 0, 3.1F);
            float a = Mth.sin(w + front), ua = Math.max(0, Mth.cos(w + front)), b = Mth.sin(w + rear), ub = Math.max(0, Mth.cos(w + rear)), k = run * (0.48F + 0.22F * gallop);
            part("arm_" + n).xRot += a * k - ua * run * 0.18F;
            part("fore_" + n).xRot += ua * run * 0.15F - Math.max(0, a) * run * 0.2F;
            part("hand_" + n).xRot += ua * run * 0.55F;
            part("leg_" + n).xRot += b * k - ub * run * 0.15F;
            part("shin_" + n).xRot += ub * run * 0.45F;
            part("hock_" + n).xRot -= ub * run * 0.30F;
            part("foot_" + n).xRot += ub * run * 0.45F;
            part("ear_" + n).xRot -= run * 0.12F - 0.05F * Mth.sin(t * 0.07F + i * 2) - alert * 0.4F;
        }
        float pant = Mth.sin(t * 0.42F);
        part("chest").zScale = 1 + 0.012F * pant;
        part("jaw").xRot += 0.06F * pant * free + run * 0.12F;
        part("neck").yRot += yaw * 0.5F + alert * 0.34F * Mth.sin(t * 0.09F);
        part("skull").yRot += 0;
        part("skull").xRot += pitch * 0.5F + alert * 0.05F * Mth.sin(t * 0.9F);
        part("tail").yRot += 0.12F * Mth.sin(t * 0.11F) + run * 0.10F * Mth.sin(w);
        part("tail_b").xRot += 0.14F * Mth.sin(t * 0.13F - 0.8F);
        part("tail_c").yScale = 1 + 0.2F * Mth.sin(t * 0.5F);
        for (int i = 0; i < mane.length; i++) {                   // splinters that hang in the heat above its neck
            mane[i].y += 0.5F * Mth.sin(t * 0.08F + i * 1.7F);
            mane[i].yRot += t * 0.03F * (i % 2 == 0 ? 1 : -1);
        }
        add(track, alert * free);
        add(crouch, lift());
        add(leap, hit());
    }

    public static LayerDefinition createBodyLayer() {
        return LightHoundMesh.create();
    }
}
