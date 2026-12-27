package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Hanging things made of two pieces each: hair, torn cloth, smoke. */
final class Strips {
    private final List<ModelPart[]> parts = new ArrayList<>();

    /** Strips named name0, name1... that hang on an extra joint name0_a so that they swing outward whatever way they face. */
    static Strips hung(ModelPart parent, String name, int count) {
        Strips s = new Strips();
        for (int i = 0; i < count; i++) {
            ModelPart a = parent.getChild(name + i).getChild(name + i + "_a");
            s.add(a, a.getChild(name + i + "_tip"));
        }
        return s;
    }

    /** Petals of three pieces: name0_a, name0_b, name0_tip. */
    static Strips petals(ModelPart parent, String name, int count) {
        Strips s = new Strips();
        for (int i = 0; i < count; i++) {
            ModelPart a = parent.getChild(name + i).getChild(name + i + "_a");
            s.add(a, a.getChild(name + i + "_b").getChild(name + i + "_tip"));
        }
        return s;
    }

    void add(ModelPart top, ModelPart tip) {
        parts.add(new ModelPart[]{top, tip});
    }

    void sway(float time, float amount, float speed) {
        for (int i = 0; i < parts.size(); i++) {
            float a = Mth.sin(time * speed + i * 1.7F), b = Mth.sin(time * speed - 0.9F + i * 1.7F);
            ModelPart[] p = parts.get(i);
            p[0].xRot += a * amount;
            p[0].zRot += b * amount * 0.4F;
            p[1].xRot += b * amount * 1.6F;
        }
    }

    /** Leans every strip the same way, for example hair falling forward. */
    void lean(float x) {
        for (ModelPart[] p : parts) p[0].xRot += x;
    }
}
