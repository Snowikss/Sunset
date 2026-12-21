package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.DuskCrucibleMesh;
import com.snowikss.fadedworld.client.model.mesh.EchoResonatorMesh;
import com.snowikss.fadedworld.client.model.mesh.LightDrillMesh;
import com.snowikss.fadedworld.client.model.mesh.ShadowMillMesh;
import com.snowikss.fadedworld.client.model.mesh.StarCollectorMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.function.Supplier;

/** The moving models of the Core machines. {@code turn} grows only while a machine works, so an idle one slows down and stops. */
public final class MachineModel {
    public enum Kind {
        LIGHT("light_drill", LightDrillMesh::create),
        SHADOW("shadow_mill", ShadowMillMesh::create),
        DUSK("dusk_crucible", DuskCrucibleMesh::create),
        STAR("star_collector", StarCollectorMesh::create),
        ECHO("echo_resonator", EchoResonatorMesh::create);

        public final String texture;
        public final ModelLayerLocation layer;
        public final Supplier<LayerDefinition> mesh;

        Kind(String texture, Supplier<LayerDefinition> mesh) {
            this.texture = texture;
            this.mesh = mesh;
            this.layer = new ModelLayerLocation(FadedWorld.id(texture), "main");
        }
    }

    public final Kind kind;
    public final ModelPart root;

    public MachineModel(Kind kind, ModelPart root) {
        this.kind = kind;
        this.root = root;
    }

    /**
     * @param turn  ticks of work done so far
     * @param power 0 = stands still, 1 = works
     * @param level 1..4, shown as lights on the base
     */
    public void animate(float turn, float power, int level) {
        root.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 1; i <= 4; i++) root.getChild("pip" + i).visible = i <= level;
        float t = turn * (0.85F + 0.15F * level);
        switch (kind) {
            case LIGHT -> {
                ModelPart bit = root.getChild("bit"), lamp = root.getChild("lamp"), hoop = root.getChild("hoop");
                bit.yRot = t * 0.22F;
                bit.y += Mth.sin(t * 0.09F) * 0.6F;
                lamp.yRot = -t * 0.05F;
                lamp.y += Mth.sin(t * 0.07F) * 0.5F - power * 1.0F;
                hoop.yRot = t * 0.08F;
                hoop.y = lamp.y;
            }
            case SHADOW -> {
                root.getChild("stone").yRot = t * 0.07F;
                ModelPart shaft = root.getChild("shaft");
                shaft.yRot = -t * 0.05F;
                for (int i = 0; i < 4; i++) {
                    ModelPart cloth = shaft.getChild("sail" + i).getChild("cloth" + i);
                    cloth.yRot += power * (0.30F + Mth.sin(t * 0.15F + i * 1.6F) * 0.12F);
                }
            }
            case DUSK -> {
                ModelPart orbit = root.getChild("orbit"), sun = orbit.getChild("sun"), moon = orbit.getChild("moon"), mote = root.getChild("mote");
                orbit.yRot = t * 0.035F;
                sun.y += Mth.sin(t * 0.06F) * 1.2F;
                moon.y -= Mth.sin(t * 0.06F) * 1.2F;
                sun.zRot = t * 0.05F;
                mote.yRot += t * 0.09F;
                mote.y += Mth.sin(t * 0.1F) * 0.7F + (1 - power) * 3;
                root.getChild("brew").yRot = -t * 0.02F;
            }
            case STAR -> {
                root.getChild("outer").yRot = t * 0.02F;
                root.getChild("mid").yRot = t * 0.035F;
                root.getChild("mid").zRot = t * 0.015F;
                root.getChild("inner").yRot = -t * 0.055F;
                ModelPart core = root.getChild("core");
                core.yRot = t * 0.04F;
                core.xRot = t * 0.017F;
                core.xScale = core.yScale = core.zScale = 0.8F + power * (0.2F + 0.08F * Mth.sin(t * 0.2F));
            }
            case ECHO -> {
                float hum = Mth.sin(t * 2.1F) * 0.018F * power * Math.max(0, Mth.sin(t * 0.06F));
                root.getChild("prong_r").zRot = hum;
                root.getChild("prong_l").zRot = -hum;
                ModelPart shard = root.getChild("shard");
                shard.yRot = t * 0.03F;
                shard.y += Mth.sin(t * 0.05F) * 0.8F + (1 - power) * 1.5F;
                for (int i = 0; i < 3; i++) {      // rings of sound run out of the shard and fade by shrinking
                    ModelPart w = root.getChild("wave" + i);
                    float k = (t * 0.018F + i / 3F) % 1F, s = 0.35F + 0.75F * Mth.sin(k * Mth.PI);
                    w.visible = power > 0.05F;
                    w.y = 9 + (k * 2 - 1) * 7;
                    w.xScale = w.zScale = s * power;
                    w.yRot = k * 1.5F;
                }
            }
        }
    }
}
