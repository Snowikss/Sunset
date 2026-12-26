package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the Sooter spits: a slow lump of soot with a fire inside. A blow in time sends it back. */
public class SootClot extends ThrowableProjectile implements net.minecraft.world.entity.projectile.ItemSupplier {
    private static final float DAMAGE = 4, RETURNED = 10;

    public SootClot(EntityType<? extends SootClot> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public net.minecraft.world.item.ItemStack getItem() {
        return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIRE_CHARGE);
    }

    @Override
    protected float getGravity() {
        return 0.025F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) level().addParticle(ParticleTypes.LARGE_SMOKE, getX() + random.nextGaussian() * 0.1, getY() + 0.2 + random.nextGaussian() * 0.1, getZ() + random.nextGaussian() * 0.1, 0, 0, 0);
            level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 0, 0, 0);
        } else if (tickCount > 120) discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (!super.canHitEntity(e)) return false;
        return getOwner() instanceof Player ? e instanceof Monster : e instanceof Player;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        Entity owner = getOwner();
        if (owner instanceof Player p) hit.getEntity().hurt(damageSources().playerAttack(p), RETURNED);
        else if (hit.getEntity() instanceof LivingEntity e && e.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), DAMAGE)) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0));
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2, getZ(), 18, 0.3, 0.2, 0.3, 0.03);
        sl.playSound(null, blockPosition(), ModSounds.SOOTER_SPLAT.get(), SoundSource.HOSTILE, 0.9F, 0.95F + random.nextFloat() * 0.1F);
        discard();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public float getPickRadius() {
        return 0.6F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !(source.getEntity() instanceof Player p) || getOwner() == p) return false;
        setOwner(p);
        Vec3 look = p.getLookAngle();
        setDeltaMovement(look.scale(1.1).add(0, 0.08, 0));
        hurtMarked = true;
        level().playSound(null, blockPosition(), ModSounds.SOOTER_HURT.get(), SoundSource.PLAYERS, 0.8F, 1.5F);
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
