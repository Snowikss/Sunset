package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * SPOILERS. The Sooter: keeps its distance and spits burning soot. The clot is slow and can be struck back at it;
 * a flash makes it choke on its own smoke.
 */
public class SooterEntity extends DarkMonster {
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(SooterEntity.class, EntityDataSerializers.BYTE);
    private static final byte WALK = 0, AIM = 1, CHOKE = 2;
    private static final int AIM_TICKS = 24, CHOKE_TICKS = 60;
    private static final double NEAR = 6, FAR = 14;

    private float aim, aimOld, choke, chokeOld;     // client
    private int phaseLeft, again = 40;

    public SooterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, WALK);
    }

    private void phase(byte phase, int ticks) {
        entityData.set(PHASE, phase);
        phaseLeft = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte p = entityData.get(PHASE);
        aimOld = aim;
        chokeOld = choke;
        aim = Mth.clamp(aim + (p == AIM ? 0.07F : -0.25F), 0, 1);
        choke = Mth.clamp(choke + (p == CHOKE ? 0.15F : -0.1F), 0, 1);
        double top = getY() + 2.35;
        if (random.nextInt(p == WALK ? 5 : 2) == 0) level().addParticle(ParticleTypes.SMOKE, getX() + random.nextGaussian() * 0.12, top, getZ() + random.nextGaussian() * 0.12, 0, 0.03, 0);
        if (p == AIM && random.nextInt(2) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getX() + random.nextGaussian() * 0.12, top, getZ() + random.nextGaussian() * 0.12, 0, 0.04, 0);
        if (p == CHOKE) level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), top - 0.2, getZ(), random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
    }

    public float aimAmount(float partial) {
        float k = Mth.lerp(partial, aimOld, aim);
        return k * k * (3 - 2 * k);
    }

    public float chokeAmount(float partial) {
        return Mth.lerp(partial, chokeOld, choke);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Goal() {
            {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return entityData.get(PHASE) != CHOKE && getTarget() != null && getTarget().isAlive();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void tick() {
                if (getTarget() != null) duel(getTarget());
            }

            @Override
            public void stop() {
                getNavigation().stop();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void duel(LivingEntity target) {
        getLookControl().setLookAt(target, 30, 30);
        if (entityData.get(PHASE) == AIM) {
            Vec3 to = target.position().subtract(position());
            setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90, 12));
            setYBodyRot(getYRot());
            return;
        }
        double d = distanceTo(target);
        boolean sees = hasLineOfSight(target);
        if (again == 0 && sees && d < FAR + 2) {
            getNavigation().stop();
            phase(AIM, AIM_TICKS);
            play(ModSounds.SOOTER_RATTLE.get(), 0.9F);
            return;
        }
        if (tickCount % 12 != 0) return;
        if (d > FAR || !sees) getNavigation().moveTo(target, 0.88);
        else if (d < NEAR) {
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(6);
            getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 0.92);
        } else if (random.nextInt(3) == 0) {       // it shuffles sideways, not to be a post
            Vec3 side = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot(random.nextBoolean() ? 1.57F : -1.57F).scale(4);
            getNavigation().moveTo(getX() + side.x, getY(), getZ() + side.z, 0.75);
        }
    }

    @Override
    protected double noticesOnErrand() {
        return FAR;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (again > 0) again--;
        if (phaseLeft == 0 || --phaseLeft > 0) return;
        boolean ready = entityData.get(PHASE) == AIM;
        phase(WALK, 0);
        again = 60 + random.nextInt(45);
        if (ready && getTarget() != null && canAttack(getTarget())) spit(getTarget());
    }

    private void spit(LivingEntity target) {
        SootClot clot = new SootClot(ModEntities.SOOT_CLOT.get(), level());
        clot.setOwner(this);
        clot.setPos(getX(), getY() + 2.3, getZ());
        double dx = target.getX() - getX(), dz = target.getZ() - getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        clot.shoot(dx, target.getY(0.5) - clot.getY() + flat * 0.17, dz, 0.85F, 2.5F);
        level().addFreshEntity(clot);
        play(ModSounds.SOOTER_SPIT.get(), 1.2F);
    }

    private void play(SoundEvent sound, float volume) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, 0.94F + random.nextFloat() * 0.12F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, entityData.get(PHASE) == CHOKE ? amount * 1.5F : amount);
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        if (!isAlive() || !dazzled(160)) return;
        getNavigation().stop();
        phase(CHOKE, CHOKE_TICKS);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        getNavigation().stop();
        phase(CHOKE, CHOKE_TICKS);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.8, getZ(), 24, 0.3, 0.4, 0.3, 0.03);
            sl.sendParticles(ParticleTypes.SMALL_FLAME, getX(), getY() + 1.8, getZ(), 16, 0.3, 0.3, 0.3, 0.04);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SOOTER_RATTLE.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.SOOTER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SOOTER_DEATH.get();
    }
}
