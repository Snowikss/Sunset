package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.network.GesturePacket;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** The player's own body while it strokes or scolds a small neighbour. It has one finger more than usual: the one to wag. */
public class GestureModel<T extends LivingEntity> extends PlayerModel<T> {
    private final ModelPart finger;
    public int kind;
    /** Ticks since the gesture began. */
    public float time;

    public GestureModel(boolean slim) {
        super(layer(slim).bakeRoot(), slim);
        finger = rightArm.getChild("finger");
    }

    private static LayerDefinition layer(boolean slim) {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, slim);
        // A piece of the hand's own skin.
        mesh.getRoot().getChild("right_arm").addOrReplaceChild("finger", CubeListBuilder.create().texOffs(44, 27).addBox(-0.75F, 0, -0.75F, 1.5F, 3.5F, 1.5F),
                PartPose.offset(slim ? -0.5F : -1, 9.8F, -1));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        super.setupAnim(e, limbSwing, limbAmount, age, yaw, pitch);
        float k = strength(kind, time);
        finger.visible = kind == GesturePacket.SCOLD;
        if (kind == GesturePacket.SCOLD) {
            float wag = wag(time);
            rightArm.xRot = Mth.lerp(k, rightArm.xRot, -1.9F + wag * 0.26F);
            rightArm.yRot = Mth.lerp(k, rightArm.yRot, -0.25F);
            rightArm.zRot = Mth.lerp(k, rightArm.zRot, wag * 0.32F);
            leftArm.xRot = Mth.lerp(k, leftArm.xRot, 0.35F);        // the other hand on the hip
            leftArm.zRot = Mth.lerp(k, leftArm.zRot, -0.75F);
            leftArm.yRot = Mth.lerp(k, leftArm.yRot, 0.5F);
            head.yRot += k * wag * 0.16F;
            head.xRot += k * 0.12F;
        } else if (kind == GesturePacket.SCARF) {
            // both hands draw it up from the neck, the head goes down behind them
            float up = Mth.clamp((time - 3) / 8, 0, 1);
            rightArm.xRot = Mth.lerp(k, rightArm.xRot, -1.35F - up * 0.75F);
            leftArm.xRot = Mth.lerp(k, leftArm.xRot, -1.35F - up * 0.75F);
            rightArm.yRot = Mth.lerp(k, rightArm.yRot, -0.62F);
            leftArm.yRot = Mth.lerp(k, leftArm.yRot, 0.62F);
            head.xRot += k * up * 0.4F;
        } else {
            rightArm.xRot = Mth.lerp(k, rightArm.xRot, -0.95F + stroke(time) * 0.22F);
            rightArm.yRot = Mth.lerp(k, rightArm.yRot, -0.35F);
            rightArm.zRot = Mth.lerp(k, rightArm.zRot, stroke(time) * 0.16F);
            head.zRot = k * 0.12F;
        }
        hat.copyFrom(head);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }

    public void showFinger(boolean on) {
        finger.visible = on;
    }

    /** Comes in and goes out softly. */
    public static float strength(int kind, float t) {
        float in = Mth.clamp(t / 7, 0, 1), out = Mth.clamp((GesturePacket.TICKS[kind] - t) / 8, 0, 1), k = Math.min(in, out);
        return k * k * (3 - 2 * k);
    }

    public static float wag(float t) {
        return Mth.sin(t * 0.72F);
    }

    public static float stroke(float t) {
        return Mth.sin(t * 0.42F);
    }
}
