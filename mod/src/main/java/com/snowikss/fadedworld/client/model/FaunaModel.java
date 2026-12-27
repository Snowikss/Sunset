package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.BurrowerMesh;
import com.snowikss.fadedworld.client.model.mesh.PalehornMesh;
import com.snowikss.fadedworld.client.model.mesh.StoutMesh;
import com.snowikss.fadedworld.client.model.mesh.StriderMesh;
import com.snowikss.fadedworld.client.model.mesh.WoolbackMesh;
import com.snowikss.fadedworld.entity.FaunaEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** The ordinary animals: one set of joints for all of them, how far each reaches down to graze is its own. */
public class FaunaModel extends HierarchicalModel<FaunaEntity> {
    public static final String[] NAME = FaunaEntity.NAME;
    public static final int WOOLBACK = 0, STOUT = 1, STRIDER = 2, PALEHORN = 3, BURROWER = 4;
    public static final ModelLayerLocation[] LAYER = new ModelLayerLocation[NAME.length];
    /** Neck and head when the mouth is at the ground. */
    private static final float[] BOW = {1.05F, 0.42F, 1.9F, 1.75F, 0.25F}, NOD = {0.15F, 0.25F, -0.55F, -0.75F, 0.2F}, STRIDE = {0.6F, 0.42F, 0.7F, 0.55F, 0.6F};

    static {
        for (int i = 0; i < NAME.length; i++) LAYER[i] = new ModelLayerLocation(FadedWorld.id(NAME[i]), "main");
    }

    private final int kind;
    private final ModelPart root, body, neck, head, jaw, tail;
    private final ModelPart[] leg, ear, wing, soft;
    private final Strips hair = new Strips();
    private float graze;
    private boolean shorn;

    public FaunaModel(ModelPart root, int kind) {
        super(RenderType::entityCutout);
        this.kind = kind;
        this.root = root;
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        tail = body.getChild("tail");
        leg = kind == STRIDER ? kids(body, "leg_fr", "leg_fl") : kids(body, "leg_fr", "leg_bl", "leg_fl", "leg_br");
        ear = kind == STRIDER ? new ModelPart[0] : kids(head, "ear_r", "ear_l");
        wing = kind == STRIDER ? kids(body, "wing_r", "wing_l") : new ModelPart[0];
        soft = kind == STRIDER ? kids(head, "crest0", "crest1", "crest2") : kind == BURROWER ? kids(body, "plate0", "plate1", "plate2", "plate3") : new ModelPart[0];
        if (kind == STOUT) for (int i = 0; i < 6; i++) hang(body, "ruff" + i);
        if (kind == PALEHORN) for (int i = 0; i < 4; i++) hang(neck, "mane" + i);
    }

    private static ModelPart[] kids(ModelPart of, String... names) {
        ModelPart[] p = new ModelPart[names.length];
        for (int i = 0; i < p.length; i++) p[i] = of.getChild(names[i]);
        return p;
    }

    private void hang(ModelPart from, String name) {
        ModelPart a = from.getChild(name).getChild(name + "_a");
        hair.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition create(int kind) {
        return switch (kind) {
            case WOOLBACK -> WoolbackMesh.create();
            case STOUT -> StoutMesh.create();
            case STRIDER -> StriderMesh.create();
            case PALEHORN -> PalehornMesh.create();
            default -> BurrowerMesh.create();
        };
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(FaunaEntity e, float limbSwing, float limbAmount, float partial) {
        graze = e.grazeAmount(partial);
        shorn = e.isShorn();
    }

    @Override
    public void setupAnim(FaunaEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 13, walk = Math.min(1, limbAmount * 1.8F), breath = Mth.sin(t * 0.07F);
        float w = limbSwing * STRIDE[kind] * 1.6F;
        for (int i = 0; i < leg.length; i++) leg[i].xRot += Mth.sin(w + (i < leg.length / 2 ? 0 : Mth.PI)) * walk * (kind == PALEHORN ? 0.55F : 0.75F);
        body.y -= Math.abs(Mth.sin(w)) * walk * (kind == STRIDER ? 0.9F : 0.5F);
        body.zRot += Mth.sin(w) * walk * (kind == STOUT ? 0.05F : 0.02F);
        body.xScale = (shorn ? 0.8F : 1) + breath * 0.008F;

        float look = 1 - graze;
        neck.xRot += graze * BOW[kind] + look * (pitch * Mth.DEG_TO_RAD * 0.4F + breath * 0.02F) + Mth.sin(w * 2) * walk * 0.05F;
        neck.yRot += look * yaw * Mth.DEG_TO_RAD * 0.4F;
        head.xRot += graze * NOD[kind] + look * pitch * Mth.DEG_TO_RAD * 0.4F;
        head.yRot += look * yaw * Mth.DEG_TO_RAD * 0.45F;
        jaw.xRot += 0.04F + Math.max(0, Mth.sin(t * 0.35F)) * 0.22F * graze;
        if (kind == STRIDER) {
            // the head stays where it is until the body has caught up
            neck.z += Mth.sin(w * 2) * walk * 0.8F;
            head.xRot += graze * Math.max(0, Mth.sin(t * 0.5F)) * 0.35F;
        }
        for (int i = 0; i < ear.length; i++) {
            float k = i == 0 ? 1 : -1;
            ear[i].zRot += k * (Math.max(0, Mth.sin(t * 0.06F + i * 2.4F) - 0.85F) * 2.6F + Mth.sin(w * 2) * walk * 0.08F);
        }
        for (int i = 0; i < wing.length; i++) wing[i].zRot += (i == 0 ? 1 : -1) * (e.onGround() ? walk * 0.12F : 0.9F + 0.5F * Mth.sin(t * 1.4F));
        for (int i = 0; i < soft.length; i++) soft[i].xRot += kind == STRIDER ? Mth.sin(t * 0.09F - i) * 0.06F + graze * 0.2F : Mth.sin(w + i) * walk * 0.05F + 0.03F * Mth.sin(t * 0.07F - i * 0.8F);
        tail.zRot += Mth.sin(t * 0.11F) * 0.16F + Mth.sin(w) * walk * 0.15F;
        hair.sway(t, 0.04F + walk * 0.05F, 0.06F);
    }
}
