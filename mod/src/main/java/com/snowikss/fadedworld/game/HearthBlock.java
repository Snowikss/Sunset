package com.snowikss.fadedworld.game;

import net.minecraft.sounds.SoundSource;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Hearth, the first base building: within 6 blocks it slowly heals, takes away fear and concern. */
public class HearthBlock extends Block {
    public HearthBlock(Properties p) {
        super(p);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 40);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        level.scheduleTick(pos, this, 40);
        WorldState ws = WorldState.get(level.getServer());
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(6))) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
            FearDirector.calm(p.getUUID());
            PlayerRecord rec = ws.player(p.getUUID());
            if (rec.concern > 0) {
                rec.concern = Math.max(0, rec.concern - 1);
                ws.setDirty();
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(5) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, ModSounds.BUILD_HEARTH.get(), SoundSource.BLOCKS, 0.9F, 0.9F + r.nextFloat() * 0.2F, false);
        if (r.nextInt(2) == 0) level.addParticle(ModParticles.LIGHT_MOTE.get(), pos.getX() + r.nextDouble(), pos.getY() + 1.1, pos.getZ() + r.nextDouble(), 0, 0.03, 0);
        level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 1.0, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.02, 0);
        if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.05, 0);
    }
}
