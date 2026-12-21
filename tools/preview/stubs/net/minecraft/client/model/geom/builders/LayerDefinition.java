package net.minecraft.client.model.geom.builders;
public class LayerDefinition {
    private final MeshDefinition m; public final int w, h;
    private LayerDefinition(MeshDefinition m, int w, int h) { this.m = m; this.w = w; this.h = h; }
    public static LayerDefinition create(MeshDefinition m, int w, int h) { return new LayerDefinition(m, w, h); }
    public net.minecraft.client.model.geom.ModelPart bakeRoot() { return m.getRoot().bake(); }
}
