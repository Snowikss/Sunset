package com.snowikss.fadedworld.act1;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What one bumps into where a house of the Light's village is drawn: not seen itself, yet it holds and throws shade. Thin = the post of a lamp. */
public class CandleWallBlock extends Block {
    private static final VoxelShape POST = Block.box(6, 0, 6, 10, 16, 10);
    private final boolean thin;

    public CandleWallBlock(Properties p, boolean thin) {
        super(p);
        this.thin = thin;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return thin ? POST : super.getShape(s, g, p, c);
    }

    @Override
    public int getLightBlock(BlockState s, BlockGetter g, BlockPos p) {
        return thin ? 0 : 15;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState s, BlockGetter g, BlockPos p) {
        return thin;
    }

    @Override
    public float getShadeBrightness(BlockState s, BlockGetter g, BlockPos p) {
        return 1;
    }
}
