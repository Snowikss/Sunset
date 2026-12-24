package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.client.model.mesh.GarbBinderMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbKeeperMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbLightMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbShadowMesh;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

import java.util.List;
import java.util.function.Supplier;

/** The clothes of the first path: how they fit over what is worn under them and how the loose ends move. Same order as Rays.Branch. */
public final class PathGarb {
    public static final String[] TEXTURES = {"garb_light", "garb_shadow", "garb_keeper", "garb_binder"};
    public static final List<Supplier<LayerDefinition>> MESHES = List.of(GarbLightMesh::create, GarbShadowMesh::create, GarbKeeperMesh::create, GarbBinderMesh::create);
    /** What is on the chest under the clothes. */
    public static final int BARE = 0, ARMOUR = 1, THICK = 2;

    /** The loose ends: name, how far forward (-1) or back (+1) a step pushes it, how much it flutters. */
    private record End(String path, float side, float flutter) {}

    private static final End[][] ENDS = {
            {new End("body/sway_back", 1, 1), new End("body/sway_front", -0.35F, 0.6F), new End("left_arm/cap/sway_side", 0, 0.5F)},
            {new End("body/sway_a", 1, 1), new End("body/sway_a/tail_a", 0.55F, 1.4F), new End("body/sway_a/tail_a/tail_a_end", 0.45F, 1.8F),
                    new End("body/sway_b", 0.9F, 1.1F), new End("body/sway_b/tail_b", 0.55F, 1.6F), new End("body/sway_b/tail_b/tail_b_end", 0.45F, 2)},
            {new End("body/strip_r/sway_r", -1, 0.7F), new End("body/strip_l/sway_l", -1, 0.7F)},
            {new End("body/sway_pouch", 0.25F, 0.3F), new End("body/sway_lamp", -0.5F, 1), new End("body/sway_feather0", -0.6F, 1.4F), new End("body/sway_feather1", -0.6F, 1.6F)}};

    /** The body and the arms have their pose already; amount is how fast the wearer walks, 0..1. */
    public static void move(ModelPart root, int path, int under, float limb, float amount, float age, boolean crouch) {
        float wide = under == BARE ? 1 : under == ARMOUR ? 1.15F : 1.10F, deep = under == BARE ? 1 : under == ARMOUR ? 1.26F : 1.42F;
        ModelPart body = root.getChild("body");
        body.xScale = wide;
        body.zScale = deep;
        if (path == 0) {
            ModelPart arm = root.getChild("left_arm");
            arm.xScale = under == BARE ? 1 : 1.12F;
            arm.zScale = under == BARE ? 1 : 1.18F;
        }
        float swing = (float) Math.sin(limb * 0.6662F), bob = (float) Math.abs(swing);
        int i = 0;
        for (End e : ENDS[path]) {
            ModelPart p = root;
            for (String n : e.path.split("/")) p = p.getChild(n);
            p.resetPose();
            float air = (float) Math.sin(age * 0.065F + i * 1.3F) * 0.035F + (float) Math.sin(age * 0.21F + i * 2.1F) * 0.05F * amount;
            // crouched, the body leans forward and loose cloth still hangs straight down
            p.xRot += e.side * amount * (0.52F + 0.10F * bob) + air * e.flutter + (crouch && i < 2 && path != 2 ? -0.35F : 0);
            p.zRot += (float) Math.sin(age * 0.05F + i * 1.7F) * 0.025F * e.flutter + swing * amount * 0.06F * e.flutter;
            i++;
        }
    }

    private PathGarb() {}
}
