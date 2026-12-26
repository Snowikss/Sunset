package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.game.EventBlocks;
import com.snowikss.fadedworld.game.RiftBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The tear of the Split and its little sister, see {@link RiftShape}. */
public class RiftRenderer implements BlockEntityRenderer<RiftBlockEntity> {
    public RiftRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(RiftBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof EventBlocks.Rift)) return;
        boolean small = state.getValue(EventBlocks.Rift.SMALL);
        float size = small ? 0.62F : 1, time = be.getLevel().getGameTime() % 720000 + partial;
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY(), be.getBlockPos().getZ() + 0.5).scale(1 / size);
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.scale(size, size, size);
        GlowTypes.Painter painter = new GlowTypes.Painter(ps, buffers, LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above()), c -> c);
        RiftShape.draw(painter, be.open(partial), be.sealed(partial), time, new float[]{(float) cam.x, (float) cam.y, (float) cam.z}, small ? 50 : 75);
        painter.flush();
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(RiftBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
