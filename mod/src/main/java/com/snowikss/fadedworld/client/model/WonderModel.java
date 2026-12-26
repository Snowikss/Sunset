package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.CastMesh;
import com.snowikss.fadedworld.client.model.mesh.LoneDoorMesh;
import com.snowikss.fadedworld.client.model.mesh.WellMesh;
import com.snowikss.fadedworld.entity.WonderEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** The three things that stand beyond the Wall and wait: a cast of somebody, a door, a well. */
public class WonderModel extends HierarchicalModel<WonderEntity> {
    public static final ModelLayerLocation[] LAYER = new ModelLayerLocation[WonderEntity.KINDS];

    static {
        for (int i = 0; i < LAYER.length; i++) LAYER[i] = new ModelLayerLocation(FadedWorld.id(WonderEntity.NAME[i]), "main");
    }

    private final ModelPart root;
    private final int kind;
    private float open, shake;

    public WonderModel(ModelPart root, int kind) {
        super(RenderType::entityCutout);
        this.root = root;
        this.kind = kind;
    }

    public static LayerDefinition create(int kind) {
        return switch (kind) {
            case WonderEntity.CAST -> CastMesh.create();
            case WonderEntity.DOOR -> LoneDoorMesh.create();
            default -> WellMesh.create();
        };
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(WonderEntity e, float limbSwing, float limbAmount, float partial) {
        open = e.openAmount(partial);
        shake = e.shakeAmount(partial);
    }

    @Override
    public void setupAnim(WonderEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        if (kind == WonderEntity.CAST) cast(e.pose(), age);
        else if (kind == WonderEntity.DOOR) {
            ModelPart leaf = root.getChild("leaf");
            float k = open * open * (3 - 2 * open);
            leaf.yRot = 1.9F * k + shake * 0.03F * Mth.sin(age * 2.6F);
            leaf.getChild("knocker").getChild("knock_ring").xRot = -0.9F * shake * Math.abs(Mth.sin(age * 0.9F));
            root.getChild("inside").visible = open > 0.02F;
            root.getChild("glow").visible = open < 0.02F;
        } else {
            ModelPart rope = root.getChild("rim").getChild("beam").getChild("rope");
            rope.zRot += Mth.sin(age * 0.04F) * 0.06F + shake * 0.35F * Mth.sin(age * 0.5F) - 0.07F;
            rope.xRot += Mth.cos(age * 0.033F) * 0.06F;
        }
    }

    /** How it stood when the ash came down. As it fills with the player it trembles and opens. */
    private void cast(int pose, float age) {
        ModelPart b = root.getChild("body"), h = b.getChild("head");
        ModelPart ar = b.getChild("arm_r"), al = b.getChild("arm_l"), lr = root.getChild("leg_r"), ll = root.getChild("leg_l");
        ModelPart fr = ar.getChild("fore_r"), fl = al.getChild("fore_l"), sr = lr.getChild("shin_r"), sl = ll.getChild("shin_l");
        switch (pose) {
            case WonderEntity.POINTS -> {
                ar.xRot = -1.5F;
                fr.xRot = -0.08F;
                al.xRot = 0.15F;
                fl.xRot = -0.35F;
                lr.xRot = -0.18F;
                ll.xRot = 0.2F;
                sl.xRot = 0.12F;
            }
            case WonderEntity.KNEELS -> {
                // Lower by a third, one knee on the ground: a crouching player fits in.
                b.y += 5;
                b.xRot = 0.32F;
                h.xRot = -0.25F;
                lr.y += 5;
                ll.y += 5;
                lr.xRot = -1.45F;
                sr.xRot = 1.5F;
                ll.xRot = 0.25F;
                sl.xRot = 1.25F;
                ar.xRot = -0.9F;
                fr.xRot = -0.7F;
                al.xRot = -0.5F;
                fl.xRot = -0.9F;
            }
            default -> {
                // Shades its eyes with a hand.
                ar.xRot = -1.95F;
                ar.zRot = -0.25F;
                fr.xRot = -0.85F;
                fr.zRot = 0.55F;
                al.xRot = -0.2F;
                fl.xRot = -0.2F;
                h.xRot = -0.06F;
                lr.xRot = 0.08F;
                ll.xRot = -0.1F;
            }
        }
        float s = 1 + 0.02F * shake * Mth.sin(age * 1.9F);
        b.xScale = s + open * 0.35F;
        b.zScale = s + open * 0.35F;
        b.zRot += shake * 0.02F * Mth.sin(age * 2.3F);
    }
}
