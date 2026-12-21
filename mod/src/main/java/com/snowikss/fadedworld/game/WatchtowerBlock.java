package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.entity.DarkMonster;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Watchtower: shadows within 40 blocks glow through walls, and a bell rings when they come close. */
public class WatchtowerBlock extends Block {
    public static final int RANGE = 40;
    private static final Map<Long, Long> LAST_BELL = new HashMap<>();

    public WatchtowerBlock(Properties p) {
        super(p);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        level.scheduleTick(pos, this, 20);
        List<DarkMonster> mobs = level.getEntitiesOfClass(DarkMonster.class, new AABB(pos).inflate(RANGE, 24, RANGE));
        if (mobs.isEmpty()) return;
        for (DarkMonster m : mobs) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false));
        long now = level.getGameTime();
        Long last = LAST_BELL.get(pos.asLong());
        if (last == null || now - last > 200) {
            LAST_BELL.put(pos.asLong(), now);
            level.playSound(null, pos, ModSounds.BUILD_TOWER_BELL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }
}
