package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Greenhouse: crops within 6 blocks grow as if summer had come back. */
public class GreenhouseBlock extends Block {
    public GreenhouseBlock(Properties p) {
        super(p);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 60);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        level.scheduleTick(pos, this, 60);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-6, -2, -6), pos.offset(6, 2, 6))) {
            BlockState s = level.getBlockState(q);
            boolean crop = s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof SweetBerryBushBlock;
            if (!crop || !(s.getBlock() instanceof BonemealableBlock)) continue;
            if (r.nextInt(3) != 0) continue;
            s.randomTick(level, q.immutable(), r);
            if (r.nextInt(4) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.6, q.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, pos.getX() + r.nextDouble(), pos.getY() + 1.1, pos.getZ() + r.nextDouble(), 0, 0, 0);
    }
}
