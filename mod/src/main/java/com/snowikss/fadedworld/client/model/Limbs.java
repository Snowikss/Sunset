package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** One side of a shadow: the long arm with its fingers and the leg. */
final class Limbs {
    final ModelPart arm, fore, hand, leg, shin;
    private final ModelPart[] near = new ModelPart[4], far = new ModelPart[4];

    Limbs(ModelPart root, ModelPart chest, String side) {
        arm = chest.getChild("arm_" + side);
        fore = arm.getChild("fore_" + side);
        hand = fore.getChild("hand_" + side);
        for (int i = 0; i < 4; i++) {
            near[i] = hand.getChild("finger_" + side + i);
            far[i] = near[i].getChild("finger_" + side + i + "b");
        }
        leg = root.getChild("leg_" + side);
        shin = leg.getChild("shin_" + side);
    }

    /** Fingers move one after another, as if playing on something. */
    void fingers(float time, float amount, float curl) {
        for (int i = 0; i < 4; i++) {
            float w = Mth.sin(time * 0.09F + i * 0.9F);
            near[i].xRot -= curl + w * amount;
            far[i].xRot -= curl + w * amount * 1.4F;
        }
    }
}
