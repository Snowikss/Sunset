package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.LightItems;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The Weeper: a tall gaunt figure, heard crying from far away. Moves in sudden jerks in the dark.
 * Freezes while someone looks at it holding a light; while frozen it is easy to hit.
 */
public class WeeperEntity extends DarkMonster {
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GUARDIAN = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private float hide, hideOld;   // client: how far the hands are raised
    private int jerk;          // >0 moving, <0 pausing
    private int frozenFor;
    private int hushAgain, lungeAgain;

    public WeeperEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FROZEN, false);
        entityData.define(GUARDIAN, false);
    }

    public boolean isGuardian() {
        return entityData.get(GUARDIAN);
    }

    public void setGuardian(boolean g) {
        entityData.set(GUARDIAN, g);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Guardian", isGuardian());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setGuardian(tag.getBoolean("Guardian"));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        hideOld = hide;
        hide = Mth.clamp(hide + (isFrozen() ? 0.2F : -0.12F), 0, 1);
    }

    public float hideAmount(float partial) {
        float k = Mth.lerp(partial, hideOld, hide);
        return k * k * (3 - 2 * k);
    }

    /** The arms reach far outside the hitbox. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.2);
    }

    public boolean isFrozen() {
        return entityData.get(FROZEN);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !isFrozen() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isFrozen() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean lit = false;
        for (Player p : level().players()) {
            if (LightItems.holdsLight(p) && isLookedAtBy(p, 24, 0.9)) {
                lit = true;
                break;
            }
        }
        if (lit) frozenFor = Math.max(frozenFor, 10);
        if (frozenFor > 0) frozenFor--;
        boolean frozen = frozenFor > 0;
        if (frozen && !isFrozen()) {
            level().playSound(null, blockPosition(), ModSounds.WEEPER_FREEZE.get(), SoundSource.HOSTILE, 0.8F, 1.0F);
        }
        entityData.set(FROZEN, frozen);
        if (frozen) {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            return;
        }
        if (hushAgain > 0) hushAgain--;
        if (lungeAgain > 0) lungeAgain--;
        if (getTarget() == null) return;
        if (hushAgain == 0 && getTarget() instanceof ServerPlayer p && distanceToSqr(p) < 20 * 20) hush(p);
        // Jerky approach: short bursts, then standing still.
        if (jerk == 0) jerk = -(15 + random.nextInt(25));
        if (jerk < 0) {
            jerk++;
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (jerk == 0) {
                jerk = 6 + random.nextInt(8);
                if (lungeAgain == 0 && distanceToSqr(getTarget()) < 7 * 7) {
                    lungeAgain = 160;
                    level().playSound(null, blockPosition(), ModSounds.WEEPER_LUNGE.get(), SoundSource.HOSTILE, 1.0F, 0.95F + random.nextFloat() * 0.1F);
                } else {
                    level().playSound(null, blockPosition(), ModSounds.WEEPER_MOVE.get(), SoundSource.HOSTILE, 0.6F, 0.9F + random.nextFloat() * 0.2F);
                }
            }
        } else {
            jerk--;
            if (jerk == 0) jerk = -(15 + random.nextInt(25));
            getNavigation().setSpeedModifier(1.9);
        }
    }

    /** The crying breaks off in the middle of a sob, and with it every other sound: this is how the player learns of being noticed. */
    private void hush(ServerPlayer p) {
        hushAgain = 20 * 45;
        p.connection.send(new ClientboundStopSoundPacket(ModSounds.WEEP.getId(), SoundSource.HOSTILE));
        Net.to(p, new FxPacket(FxPacket.Kind.HUSH, blockPosition(), 5));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isFrozen()) return false;
        boolean ok = super.doHurtTarget(target);
        if (ok && target instanceof LivingEntity le) {
            le.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
        }
        return ok;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Frozen in light it cannot dodge; in the dark it shrugs off part of the blow.
        return super.hurt(source, isFrozen() ? amount * 1.5F : amount * 0.75F);
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        frozenFor = 100;
        entityData.set(FROZEN, true);
        super.hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        frozenFor = 60;
        super.hurt(damageSources().playerAttack(source), damage);
        var push = position().subtract(source.position()).normalize().scale(1.2);
        setDeltaMovement(push.x, 0.4, push.z);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return getTarget() == null && !isFrozen() ? ModSounds.WEEP.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 260;
    }

    @Override
    protected float getSoundVolume() {
        return 1.4F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.WEEPER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.WEEPER_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.92F + random.nextFloat() * 0.16F;
    }
}
