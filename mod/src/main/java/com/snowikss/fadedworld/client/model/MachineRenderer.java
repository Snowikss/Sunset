package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.MachineBlock;
import com.snowikss.fadedworld.game.MachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Draws the Core machines, both standing in the world and as items. */
public class MachineRenderer implements BlockEntityRenderer<MachineBlockEntity> {
    private final Map<MachineModel.Kind, MachineModel> models = new EnumMap<>(MachineModel.Kind.class);

    public MachineRenderer(BlockEntityRendererProvider.Context ctx) {
        this(ctx.getModelSet());
    }

    private MachineRenderer(EntityModelSet set) {
        for (MachineModel.Kind k : MachineModel.Kind.values()) models.put(k, new MachineModel(k, set.bakeLayer(k.layer)));
    }

    @Override
    public void render(MachineBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof MachineBlock block)) return;
        be.animate(state.getValue(MachineBlock.WORKING), be.getLevel().getGameTime() % 720000 + partial);
        draw(block, be.turn(), be.power(), state.getValue(MachineBlock.LEVEL), ps, buffers, light, overlay);
    }

    private void draw(MachineBlock block, float turn, float power, int level, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        MachineModel m = models.get(MachineModel.Kind.valueOf(block.kind().toUpperCase(Locale.ROOT)));
        m.animate(turn, power, level);
        String path = "textures/entity/" + m.kind.texture;
        ps.pushPose();
        ps.translate(0.5F, 1.5F, 0.5F);      // models stand on y = 24 with y pointing down
        ps.scale(-1, -1, 1);
        m.root.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(FadedWorld.id(path + ".png"))), light, overlay);
        m.root.render(ps, buffers.getBuffer(RenderType.eyes(FadedWorld.id(path + "_eyes.png"))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    /** The item form. */
    public static final class Item extends BlockEntityWithoutLevelRenderer {
        private static Item instance;
        private MachineRenderer renderer;

        private Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        public static Item get() {
            if (instance == null) instance = new Item();
            return instance;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext where, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
            if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof MachineBlock block)) return;
            if (renderer == null) renderer = new MachineRenderer(Minecraft.getInstance().getEntityModels());
            float time = net.minecraft.Util.getMillis() % 3_600_000L / 50F;
            renderer.draw(block, time * 0.5F, 1, 1, ps, buffers, light, overlay);
        }
    }
}
