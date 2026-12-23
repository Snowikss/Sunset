package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.CoreBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The round Core above its stone bowl. */
public class CoreRenderer implements BlockEntityRenderer<CoreBlockEntity> {
    public CoreRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CoreBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof CoreBlock)) return;
        float time = be.getLevel().getGameTime() % 720000 + partial;
        boolean mine = ClientState.hasCore && ClientState.core.equals(be.getBlockPos());
        be.animate(state.getValue(CoreBlock.GLOW), mine && ClientState.igniting ? 1 : 0, time);

        float y = CoreShape.center(be.glow(), time);
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + y, be.getBlockPos().getZ() + 0.5);
        ps.pushPose();
        ps.translate(0.5, y, 0.5);
        float size = com.snowikss.fadedworld.client.fx.IgnitionFx.size(be.getBlockPos(), partial);
        if (size != 1) ps.scale(size, size, size);
        GlowTypes.Painter painter = new GlowTypes.Painter(ps, buffers, LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above()), c -> c);
        CoreShape.core(painter, be.glow(), be.rush(), time, new float[]{(float) cam.x, (float) cam.y, (float) cam.z}, cam.lengthSqr() < 48 * 48);
        painter.flush();
        ps.popPose();
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
