package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.client.model.mesh.GarbBinderMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbKeeperMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbLightMesh;
import com.snowikss.fadedworld.client.model.mesh.GarbShadowMesh;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The clothes of the classes: how they fit over what is worn under them and how every part of them lives. Same order as Rays.Branch. */
public final class PathGarb {
    public static final String[] TEXTURES = {"garb_light", "garb_shadow", "garb_keeper", "garb_binder"};
    public static final List<Supplier<LayerDefinition>> MESHES = List.of(GarbLightMesh::create, GarbShadowMesh::create, GarbKeeperMesh::create, GarbBinderMesh::create);
    /** The clothes sit on the body and on both arms. */
    public static final String[] ARMS = {"right_arm", "left_arm"};
    /** What is on the chest under the clothes. */
    public static final int BARE = 0, ARMOUR = 1, THICK = 2;

    /** How a part lives by itself. */
    private enum Kind {
        /** Cloth: a = how far forward (-1) or back (+1) a step pushes it, b = how much it flutters. */
        SWAY,
        /** A long cape: like cloth, but never lets the legs through. */
        CAPE,
        /** Turns round its own axis: a = speed. */
        SPIN,
        /** Hangs in the air: a = height in pixels, b = speed. */
        HOVER,
        /** Swells like breath: a = how much, b = speed. */
        PULSE,
        /** A tongue of fire. */
        FLAME,
        /** A blade of a wing: opens with speed, a = which way and how far. */
        WING,
        /** A panel of the skirt, goes with its own leg: a = -1 front, 0 side, 1 back; b = 0 right, 1 left. */
        SKIRT
    }

    private record Live(String path, Kind kind, float a, float b) {}

    private static final Live[][] ALIVE = {light(), shadow(), keeper(), binder()};

    private static List<Live> cloth() {
        List<Live> l = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            l.add(new Live("body/skirt_front_" + n, Kind.SKIRT, -1, i));
            l.add(new Live("body/skirt_side_" + n, Kind.SKIRT, 0, i));
            l.add(new Live("body/skirt_back_" + n, Kind.SKIRT, 1, i));
        }
        return l;
    }

    private static Live[] light() {
        List<Live> l = cloth();
        l.removeIf(e -> e.path.contains("back"));
        l.add(new Live("body/cloak", Kind.CAPE, 1, 0.8F));
        l.add(new Live("body/cloak/cloak_end", Kind.SWAY, 0.3F, 1.1F));
        l.add(new Live("body/sun/sun_rays", Kind.SPIN, 0.02F, 0));
        l.add(new Live("body/sun/sun_heart", Kind.PULSE, 0.08F, 0.10F));
        for (int i = 0; i < 9; i++) l.add(new Live("body/fan/blade_root" + i + "/blade" + i, Kind.HOVER, 0.45F, 0.07F));
        for (String n : new String[]{"r", "l"}) {
            String arm = n.equals("r") ? "right_arm" : "left_arm";
            for (int i = 0; i < 3; i++) l.add(new Live(arm + "/pauldron_" + n + "/bowl_" + n + "/flame_" + n + i, Kind.FLAME, 0, 0));
        }
        return l.toArray(new Live[0]);
    }

    private static Live[] shadow() {
        List<Live> l = cloth();
        for (String n : new String[]{"a", "b"}) {
            l.add(new Live("body/sway_" + n, Kind.SWAY, 1, 1));
            l.add(new Live("body/sway_" + n + "/sway2_" + n, Kind.SWAY, 0.5F, 1.4F));
            l.add(new Live("body/sway_" + n + "/sway2_" + n + "/tail_" + n, Kind.SWAY, 0.4F, 1.8F));
        }
        for (int i = 0; i < 5; i++) {
            l.add(new Live("body/wing_r/glass_r" + i, Kind.WING, -0.6F - i * 0.35F, 0));
            l.add(new Live("body/wing_l/glass_l" + i, Kind.WING, 0.6F + i * 0.35F, 0));
        }
        return l.toArray(new Live[0]);
    }

    private static Live[] keeper() {
        List<Live> l = cloth();
        l.add(new Live("body/wheel/ring_big", Kind.SPIN, 0.011F, 0));
        l.add(new Live("body/wheel/ring_small", Kind.SPIN, -0.019F, 0));
        l.add(new Live("body/heart/heart_ring", Kind.SPIN, 0.035F, 0));
        l.add(new Live("body/heart/heart_stone", Kind.PULSE, 0.07F, 0.09F));
        l.add(new Live("body/hover_r", Kind.HOVER, 0.7F, 0.06F));
        l.add(new Live("body/hover_l", Kind.HOVER, 0.7F, 0.06F));
        l.add(new Live("body/sway_key0", Kind.SWAY, -0.8F, 1.2F));
        l.add(new Live("body/sway_key1", Kind.SWAY, -0.8F, 1.5F));
        return l.toArray(new Live[0]);
    }

    private static Live[] binder() {
        List<Live> l = cloth();
        l.removeIf(e -> e.path.contains("back"));
        l.add(new Live("body/cloak", Kind.CAPE, 1, 0.8F));
        l.add(new Live("body/cloak/cloak_end", Kind.SWAY, 0.3F, 1.1F));
        l.add(new Live("body/seed/seed_heart", Kind.PULSE, 0.07F, 0.08F));
        l.add(new Live("body/sway_pouch", Kind.SWAY, 0.25F, 0.3F));
        l.add(new Live("body/sway_lamp", Kind.SWAY, -0.5F, 1));
        for (String n : new String[]{"r", "l"}) {
            String at = "body/branch_" + n;
            l.add(new Live(at, Kind.SWAY, 0.15F, 0.6F));
            l.add(new Live(at + "/sway_fruit_" + n + "0", Kind.SWAY, 0.3F, 1.6F));
            for (int i = 1; i < 4; i++) {
                at += "/branch_" + n + i;
                l.add(new Live(at, Kind.SWAY, 0.05F, 0.5F));
                if (i == 2) l.add(new Live(at + "/sway_fruit_" + n + "2", Kind.SWAY, 0.3F, 1.6F));
                else l.add(new Live(at + "/blossom_" + n + i, Kind.PULSE, 0.09F, 0.05F));
            }
        }
        return l.toArray(new Live[0]);
    }

    /**
     * The body and the arms have their pose already; amount is how fast the wearer walks, 0..1.
     * right, left: the turn of the legs, so that the skirt goes with them.
     */
    public static void move(ModelPart root, int path, int under, float limb, float amount, float age, float right, float left) {
        ModelPart body = root.getChild("body");
        body.xScale = under == BARE ? 1 : under == ARMOUR ? 1.15F : 1.10F;
        body.zScale = under == BARE ? 1 : under == ARMOUR ? 1.26F : 1.42F;
        for (String n : ARMS) {
            ModelPart arm = root.getChild(n);
            arm.xScale = under == BARE ? 1 : 1.12F;
            arm.zScale = under == BARE ? 1 : 1.18F;
        }
        float swing = (float) Math.sin(limb * 0.6662F), bob = Math.abs(swing), behind = Math.max(0, Math.max(right, left));
        int i = 0;
        for (Live e : ALIVE[path]) {
            ModelPart p = root;
            for (String n : e.path.split("/")) p = p.getChild(n);
            p.resetPose();
            float air = sin(age * 0.065F + i * 1.3F) * 0.035F + sin(age * 0.21F + i * 2.1F) * 0.05F * amount;
            switch (e.kind) {
                case SWAY -> {
                    // when the body leans forward, loose cloth still hangs straight down
                    p.xRot += e.a * amount * (0.40F + 0.08F * bob) + air * e.b - body.xRot * 0.7F;
                    p.zRot += sin(age * 0.05F + i * 1.7F) * 0.025F * e.b + swing * amount * 0.06F * e.b;
                }
                case CAPE -> {
                    p.xRot += Math.max(e.a * amount * (0.45F + 0.08F * bob), behind * 0.9F) + air * e.b - body.xRot * 0.7F;
                    p.zRot += swing * amount * 0.03F;
                }
                case SKIRT -> {
                    float leg = e.b == 0 ? right : left;
                    p.xRot += (e.a < 0 ? Math.min(0, leg) : e.a > 0 ? Math.max(0, leg) : leg * 0.6F) * 0.95F - body.xRot + air * 0.8F + e.a * amount * 0.10F;
                    p.zRot += sin(age * 0.05F + i * 1.7F) * 0.018F;
                }
                case SPIN -> p.zRot += age * e.a % ((float) Math.PI * 2);
                case HOVER -> {
                    p.y += sin(age * e.b + i * 0.9F) * e.a;
                    p.yRot += e.a > 0.5F ? sin(age * 0.021F + i) * 0.5F : 0;
                }
                case PULSE -> p.xScale = p.yScale = p.zScale = 1 + e.a * sin(age * e.b + i);
                case FLAME -> {
                    p.yScale = 1 + 0.22F * sin(age * 0.37F + i * 2.1F) + 0.12F * sin(age * 0.83F + i);
                    p.xScale = p.zScale = 1 - 0.10F * sin(age * 0.37F + i * 2.1F);
                    p.zRot += 0.10F * sin(age * 0.23F + i * 1.4F);
                }
                case WING -> {
                    p.zRot += e.a * (0.06F * sin(age * 0.055F + Math.abs(e.a) * 2) + 0.10F * amount);
                    p.xRot += 0.05F * sin(age * 0.055F + i) + 0.18F * amount;
                }
            }
            i++;
        }
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private PathGarb() {}
}
