package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.GuideMesh;
import com.snowikss.fadedworld.entity.GuideEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A tall beast on stilts of bone, blindfolded, with six old lamps in its antlers. */
public class GuideModel extends HierarchicalModel<GuideEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("guide"), "main");
    public static final int LAMPS = 6;
    private static final String[] LEGS = {"fr", "bl", "fl", "br"};
    private final ModelPart root, body, neck, neck2, neck3, head, jaw, earR, earL;
    private final ModelPart[] leg = new ModelPart[4], shin = new ModelPart[4], foot = new ModelPart[4];
    private final ModelPart[] lamp = new ModelPart[LAMPS], lit = new ModelPart[LAMPS], out = new ModelPart[LAMPS];
    /** From the body to the branch the lamp hangs on. */
    private final ModelPart[][] way = new ModelPart[LAMPS][];
    private final Strips cloth = new Strips(), hair = new Strips();
    private float bow;

    public GuideModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        neck = body.getChild("neck");
        neck2 = neck.getChild("neck2");
        neck3 = neck2.getChild("neck3");
        head = neck3.getChild("head");
        jaw = head.getChild("jaw");
        earR = head.getChild("ear_r");
        earL = head.getChild("ear_l");
        for (int i = 0; i < 4; i++) {
            leg[i] = body.getChild("leg_" + LEGS[i]);
            shin[i] = leg[i].getChild("shin_" + LEGS[i]);
            foot[i] = shin[i].getChild("foot_" + LEGS[i]);
        }
        for (int s = 0; s < 2; s++) {
            String n = "horn_" + (s == 0 ? "r" : "l");
            ModelPart a = head.getChild(n), a1 = a.getChild(n + "1"), a2 = a.getChild(n + "2"), a4 = a2.getChild(n + "4");
            ModelPart[][] ways = {{a, a1}, {a, a2}, {a, a2, a4}};
            for (int j = 0; j < 3; j++) {
                int i = s * 3 + j;
                ModelPart[] w = new ModelPart[5 + ways[j].length];
                System.arraycopy(new ModelPart[]{body, neck, neck2, neck3, head}, 0, w, 0, 5);
                System.arraycopy(ways[j], 0, w, 5, ways[j].length);
                way[i] = w;
                lamp[i] = w[w.length - 1].getChild("lamp" + i);
                lit[i] = lamp[i].getChild("lamp" + i + "_lit");
                out[i] = lamp[i].getChild("lamp" + i + "_out");
            }
        }
        for (String s : new String[]{"r", "l"}) for (int i = 0; i < 5; i++) hang(cloth, body, "cloth_" + s + i);
        for (int i = 0; i < 3; i++) hang(hair, body, "tail" + i);
        for (int i = 0; i < 6; i++) hang(hair, i < 2 ? neck : i < 4 ? neck2 : neck3, "mane" + i);
        for (int i = 0; i < 2; i++) {
            hang(hair, head, "beard" + i);
            hang(hair, head, "knot" + i);
        }
    }

    private static void hang(Strips to, ModelPart from, String name) {
        ModelPart a = from.getChild(name).getChild(name + "_a");
        to.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return GuideMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(GuideEntity e, float limbSwing, float limbAmount, float partial) {
        bow = e.bowAmount(partial);
    }

    @Override
    public void setupAnim(GuideEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 17, walk = Math.min(1, limbAmount * 3.5F);
        int n = e.lit();
        float tired = 1 - Math.min(1, n / 3F);
        float breath = Mth.sin(t * 0.05F);

        // One diagonal pair of legs after the other; the foot comes off the ground on its way forward.
        float w = limbSwing * 0.5F;
        for (int i = 0; i < 4; i++) {
            float p = w + (i < 2 ? 0 : Mth.PI) + (i % 2 == 1 ? 0.35F : 0);
            float swing = Mth.sin(p) * walk, up = Math.max(0, Mth.cos(p)) * walk;
            leg[i].xRot += swing * 0.33F - up * 0.22F - bow * 0.10F;
            shin[i].xRot += up * 0.62F;
            foot[i].xRot += -swing * 0.2F + up * 0.35F;
        }
        // It strikes the ground with one forefoot when the head is down.
        float paw = bow * Math.max(0, Mth.sin(t * 0.16F));
        leg[2].xRot -= paw * 0.5F;
        shin[2].xRot += paw * 1.0F;

        body.y += Math.abs(Mth.sin(w)) * walk * 0.9F - 0.2F * breath;
        body.xRot += bow * 0.10F;
        body.zRot += Mth.cos(w) * walk * 0.025F;
        body.yRot += Mth.sin(w) * walk * 0.03F;
        float nod = Mth.sin(w * 2 - 0.6F) * walk * 0.05F;
        neck.xRot += 0.02F * breath + nod + tired * 0.42F + bow * 1.25F;
        neck2.xRot += nod * 0.6F + tired * 0.20F + bow * 0.50F;
        neck3.xRot += tired * 0.10F + bow * 0.22F;
        head.xRot += -nod - tired * 0.35F - bow * 1.25F + pitch * Mth.DEG_TO_RAD * 0.3F * (1 - bow);
        float y = Mth.clamp(Mth.wrapDegrees(yaw), -60, 60) * Mth.DEG_TO_RAD * (1 - bow);
        neck2.yRot += y * 0.3F;
        neck3.yRot += y * 0.3F;
        head.yRot += y * 0.35F;
        // Blind, it listens: the head tilts slowly, the ears turn one by one.
        head.zRot += Mth.sin(t * 0.021F) * 0.10F * (1 - walk);
        float ear = Math.max(0, Mth.sin(t * 0.07F) - 0.8F) * 2.2F, ear2 = Math.max(0, Mth.sin(t * 0.053F + 2) - 0.8F) * 2.2F;
        earR.zRot -= ear;
        earL.zRot += ear2;
        jaw.xRot += 0.03F + 0.05F * Math.max(0, Mth.sin(t * 0.09F)) * (1 - walk);

        for (int i = 0; i < LAMPS; i++) {
            lit[i].visible = i < n;
            out[i].visible = i >= n;
            upright(lamp[i], way[i]);
            lamp[i].xRot += Mth.sin(t * 0.09F + i * 1.9F) * (0.05F + walk * 0.16F);
            lamp[i].zRot += Mth.cos(t * 0.075F + i * 1.3F) * (0.05F + walk * 0.12F);
        }
        cloth.sway(t, 0.045F + walk * 0.06F, 0.06F);
        hair.sway(t, 0.07F + walk * 0.05F, 0.07F);
    }

    /** Undoes all turns on the way to a part, so that it hangs straight down. */
    private static void upright(ModelPart part, ModelPart[] way) {
        float[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1}, r = new float[9];
        for (ModelPart p : way) {
            float cx = Mth.cos(p.xRot), sx = Mth.sin(p.xRot), cy = Mth.cos(p.yRot), sy = Mth.sin(p.yRot), cz = Mth.cos(p.zRot), sz = Mth.sin(p.zRot);
            float[] q = {cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, -sy, cy * sx, cy * cx};
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) r[i * 3 + j] = m[i * 3] * q[j] + m[i * 3 + 1] * q[3 + j] + m[i * 3 + 2] * q[6 + j];
            System.arraycopy(r, 0, m, 0, 9);
        }
        // The inverse of a turn is its transpose; read the three angles back from it.
        part.yRot = (float) Math.asin(Mth.clamp(-m[2], -1, 1));
        part.xRot = (float) Math.atan2(m[5], m[8]);
        part.zRot = (float) Math.atan2(m[1], m[0]);
    }
}
