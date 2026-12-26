package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.geom.ModelPart;

/** How the pack sits over what is worn under it and how its loose ends move. The model: tools/models/pack.py. */
public final class PackShape {
    public static final String TEXTURE = "pack";
    private static final String[] LOOSE = {"sway_lamp", "belt_r/sway_end_r", "belt_l/sway_end_l"};

    /** The body has its pose already; amount is how fast the wearer walks, 0..1. The thickness under it is as in {@link PathGarb}. */
    public static void move(ModelPart root, int under, float limb, float amount, float age) {
        ModelPart body = root.getChild("body"), straps = body.getChild("straps"), bag = body.getChild("bag");
        straps.xScale = under == PathGarb.BARE ? 1 : under == PathGarb.ARMOUR ? 1.15F : 1.10F;
        straps.zScale = under == PathGarb.BARE ? 1 : under == PathGarb.ARMOUR ? 1.30F : 1.48F;
        bag.resetPose();
        bag.z += under == PathGarb.BARE ? 0 : under == PathGarb.ARMOUR ? 0.8F : 1.3F;
        float step = (float) Math.sin(limb * 1.3324F);
        bag.y += step * amount * 0.12F;
        int i = 0;
        for (String path : LOOSE) {
            ModelPart p = bag;
            for (String n : path.split("/")) p = p.getChild(n);
            p.resetPose();
            p.xRot += (float) Math.sin(age * 0.06F + i * 1.9F) * 0.04F + (float) Math.sin(limb * 0.6662F + i) * 0.35F * amount;
            p.zRot += (float) Math.sin(age * 0.047F + i * 1.1F) * 0.03F - Math.abs(step) * 0.10F * amount * (i == 0 ? 1 : 0);
            i++;
        }
    }

    private PackShape() {}
}
