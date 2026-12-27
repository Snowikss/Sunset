package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * SPOILERS. The Skulker: comes in packs, runs round its prey and hates to be looked at. It bites from behind and is gone again;
 * whoever keeps turning to it wins time.
 */
public class SkulkerEntity extends DarkMonster {
    private static final EntityDataAccessor<Boolean> TENSE = SynchedEntityData.defineId(SkulkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int CIRCLE = 0, RUSH = 1, AWAY = 2;

    private float tense, tenseOld;      // client
    private int plan, planLeft, patience = 60;
    private double angle;
    private int turn = 1;

    public SkulkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 6;
        setMaxUpStep(1.1F);
        turn = random.nextBoolean() ? 1 : -1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 15.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TENSE, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        tenseOld = tense;
        tense = Mth.clamp(tense + (entityData.get(TENSE) ? 0.12F : -0.12F), 0, 1);
    }

    public float tenseAmount(float partial) {
        float k = Mth.lerp(partial, tenseOld, tense);
        return k * k * (3 - 2 * k);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(0.8);
    }

    private void plan(int what, int ticks) {
        plan = what;
        planLeft = ticks;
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
                return getTarget() != null && getTarget().isAlive();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void start() {
                plan(CIRCLE, 0);
                Vec3 d = position().subtract(getTarget().position());
                angle = Math.atan2(d.z, d.x);
            }

            @Override
            public void tick() {
                if (getTarget() != null) hunt(getTarget());
            }

            @Override
            public void stop() {
                getNavigation().stop();
                entityData.set(TENSE, false);
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void hunt(LivingEntity target) {
        getLookControl().setLookAt(target, 40, 40);
        double d = distanceToSqr(target);
        planLeft--;
        switch (plan) {
            case RUSH -> {
                if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(target, 1.28);
                if (getBoundingBox().inflate(0.7, 0.4, 0.7).intersects(target.getBoundingBox()) && hasLineOfSight(target)) {
                    swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    play(ModSounds.SKULKER_BITE.get(), 0.9F);
                    doHurtTarget(target);
                    runOff(target, 34);
                } else if (planLeft <= 0) runOff(target, 20);
            }
            case AWAY -> {
                if (planLeft <= 0) {
                    plan(CIRCLE, 0);
                    patience = 50 + random.nextInt(50);
                }
            }
            default -> {
                if (d > 14 * 14) {
                    if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(target, 1.12);
                    return;
                }
                boolean watched = target instanceof Player p && isLookedAtBy(p, 20, 0.72);
                entityData.set(TENSE, watched);
                patience -= watched ? 1 : 3;
                if (tickCount % 8 == 0) {
                    angle += turn * 0.42;
                    if (random.nextInt(14) == 0 || horizontalCollision) turn = -turn;
                    Vec3 to = target.position().add(Math.cos(angle) * 6.5, 0, Math.sin(angle) * 6.5);
                    getNavigation().moveTo(to.x, to.y, to.z, 1.0);
                }
                if (patience <= 0) {
                    entityData.set(TENSE, false);
                    plan(RUSH, 90);
                    play(ModSounds.SKULKER_BREATH.get(), 0.9F);
                }
            }
        }
    }

    /** For the test: what it is busy with. */
    public String thoughts() {
        return "CRA".charAt(plan) + (getTarget() == null ? "-" : "") + (getNavigation().isDone() ? "." : "");
    }

    private void runOff(LivingEntity from, int ticks) {
        plan(AWAY, ticks);
        entityData.set(TENSE, false);
        Vec3 away = position().subtract(from.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize().yRot((random.nextFloat() - 0.5F) * 1.6F);
        angle = Math.atan2(away.z, away.x);
        getNavigation().moveTo(from.getX() + away.x * 9, getY(), from.getZ() + away.z * 9, 1.22);
    }

    private void play(SoundEvent sound, float volume) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, 0.92F + random.nextFloat() * 0.16F);
    }

    @Override
    protected double noticesOnErrand() {
        return 7;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean ok = super.hurt(source, amount);
        if (ok && isAlive() && !level().isClientSide && plan == RUSH && source.getEntity() instanceof LivingEntity e) runOff(e, 26);
        return ok;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        if (isAlive() && dazzled(120)) runOff(source, 40);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        if (isAlive()) runOff(source, 80);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SKULKER_BREATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 110;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.SKULKER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SKULKER_DEATH.get();
    }
}
