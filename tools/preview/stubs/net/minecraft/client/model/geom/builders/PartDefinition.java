package net.minecraft.client.model.geom.builders;
import net.minecraft.client.model.geom.*;
import java.util.*;
public class PartDefinition {
    private final List<float[]> cubes; private final PartPose pose; private final Map<String, PartDefinition> kids = new LinkedHashMap<>();
    PartDefinition(List<float[]> c, PartPose p) { cubes = c; pose = p; }
    public PartDefinition addOrReplaceChild(String n, CubeListBuilder b, PartPose p) { PartDefinition d = new PartDefinition(b.cubes, p); kids.put(n, d); return d; }
    ModelPart bake() { Map<String, ModelPart> m = new LinkedHashMap<>(); kids.forEach((k, v) -> m.put(k, v.bake())); return new ModelPart(cubes, m, pose); }
}
