package net.minecraft.client.model;
import net.minecraft.client.model.geom.ModelPart;
public abstract class HierarchicalModel<T> extends EntityModel<T> {
    public HierarchicalModel() {}
    public HierarchicalModel(java.util.function.Function<net.minecraft.resources.ResourceLocation, net.minecraft.client.renderer.RenderType> f) {}
    public abstract ModelPart root();
}
