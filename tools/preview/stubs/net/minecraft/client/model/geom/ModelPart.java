package net.minecraft.client.model.geom;
import java.util.*;
import java.util.stream.Stream;
public class ModelPart {
    public float x, y, z, xRot, yRot, zRot, xScale = 1, yScale = 1, zScale = 1; public boolean visible = true;
    public final List<float[]> cubes; public final Map<String, ModelPart> children; private final PartPose init;
    public ModelPart(List<float[]> c, Map<String, ModelPart> k, PartPose p) { cubes = c; children = k; init = p; resetPose(); }
    public void resetPose() { x = init.x; y = init.y; z = init.z; xRot = init.xRot; yRot = init.yRot; zRot = init.zRot; xScale = yScale = zScale = 1; }
    public ModelPart getChild(String n) { ModelPart p = children.get(n); if (p == null) throw new NoSuchElementException("Can't find part " + n); return p; }
    public boolean hasChild(String name) { return children.containsKey(name); }
    public Stream<ModelPart> getAllParts() { return Stream.concat(Stream.of(this), children.values().stream().flatMap(ModelPart::getAllParts)); }
}
