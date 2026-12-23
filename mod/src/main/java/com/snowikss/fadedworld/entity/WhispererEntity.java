package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.game.CoreManager;
import com.snowikss.fadedworld.game.LightItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The Whisperer: a tall shadow at the edge of your sight. Never attacks. Vanishes when you look at it for a moment
 * or shine a light at it; whispers and puts out torches nearby.
 */
public class WhispererEntity extends DarkMonster {
    private int life;
    private int watched;
    private boolean retreating;

    public WhispererEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public void setRetreating(boolean r) {
        this.retreating = r;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 64.0F, 1.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(2) == 0) {
                level().addParticle(ModParticles.DARK_WISP.get(), getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.01, 0);
            }
            return;
        }
        life++;
        if (life > 20 * 60) {
            vanish();
            return;
        }
        if (retreating && life > 100) {
            BlockPos c = CoreManager.center;
            if (c != null && life % 20 == 1) {     // a new path every tick made it stumble in place
                Vec3 away = position().subtract(Vec3.atCenterOf(c)).multiply(1, 0, 1).normalize().scale(10);
                int x = Mth.floor(getX() + away.x), z = Mth.floor(getZ() + away.z);
                getNavigation().moveTo(x + 0.5, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 0.8);
            }
            if (life > 260) {
                vanish();
                return;
            }
        }
        boolean seen = false;
        for (Player p : level().players()) {
            if (LightItems.holdsLight(p) && isLookedAtBy(p, 10, 0.9)) {
                vanish();
                return;
            }
            if (isLookedAtBy(p, 64, 0.97)) seen = true;
        }
        watched = seen ? watched + 1 : Math.max(0, watched - 1);
        if (watched > (retreating ? 60 : 12)) {
            vanish();
            return;
        }
        if (life % 90 == 0) {
            level().playSound(null, blockPosition(), ModSounds.WHISPER.get(), SoundSource.HOSTILE, 0.8F, 0.85F + random.nextFloat() * 0.25F);
        }
        if (life % 120 == 60) extinguishTorch();
    }

    private void extinguishTorch() {
        BlockPos me = blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(me.offset(-5, -2, -5), me.offset(5, 3, 5))) {
            var s = level().getBlockState(p);
            if (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH)) {
                level().destroyBlock(p, true);
                ((ServerLevel) level()).sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.7, p.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.01);
                return;
            }
        }
    }

    public void vanish() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.DARK_WISP.get(), getX(), getY() + 1.2, getZ(), 30, 0.25, 0.8, 0.25, 0.02);
            sl.playSound(null, blockPosition(), ModSounds.WHISPERER_VANISH.get(), SoundSource.HOSTILE, 0.8F, 1.0F);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRemoved()) vanish();
        return false;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        vanish();
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        vanish();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
