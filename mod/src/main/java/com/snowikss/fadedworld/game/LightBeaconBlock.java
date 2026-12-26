package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Light beacon placed from the Light lantern ("Beacon" mode). It cleanses Darkness around it for good and keeps it
 * from growing back, until Darkness reaches a stage stronger than the beacon (tier + 2).
 */
public class LightBeaconBlock extends Block {
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 1, 3);
    public static final int MAX_RADIUS = 10;
    private static final VoxelShape SHAPE = Block.box(3.5, 0, 3.5, 12.5, 14, 12.5);

    public LightBeaconBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(TIER, 1));
    }

    public static int radiusFor(int tier) {
        return 4 + tier * 2;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TIER);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel sl && !old.is(this)) {
            int r = radiusFor(state.getValue(TIER));
            LightItems.cleanseArea(sl, pos, r, 400, false);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(2) == 0) {
            level.addParticle(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5 + r.nextGaussian() * 0.1, pos.getY() + 0.9, pos.getZ() + 0.5 + r.nextGaussian() * 0.1, 0, 0.03, 0);
        }
    }
}
