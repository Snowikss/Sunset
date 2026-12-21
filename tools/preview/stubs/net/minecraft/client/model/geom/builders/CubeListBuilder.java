package net.minecraft.client.model.geom.builders;
import java.util.*;
public class CubeListBuilder {
    /** u, v, x, y, z, w, h, d, grow */
    public final List<float[]> cubes = new ArrayList<>();
    private int u, v;
    public static CubeListBuilder create() { return new CubeListBuilder(); }
    public CubeListBuilder texOffs(int u, int v) { this.u = u; this.v = v; return this; }
    public CubeListBuilder addBox(float x, float y, float z, float w, float h, float d) { cubes.add(new float[]{u, v, x, y, z, w, h, d, 0}); return this; }
    public CubeListBuilder addBox(float x, float y, float z, float w, float h, float d, CubeDeformation g) { cubes.add(new float[]{u, v, x, y, z, w, h, d, g.g()}); return this; }
}
