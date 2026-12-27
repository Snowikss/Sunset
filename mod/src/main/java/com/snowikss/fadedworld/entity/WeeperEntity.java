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
 * The Weeper: a tall gaunt figure, heard crying from far away. Follows slowly without ever stopping,
 * then rears up and rushes. No screams: silence, then the dry crack of joints.
 * Freezes while someone looks at it holding a light; while frozen it is easy to hit.
 */
public class WeeperEntity extends DarkMonster {
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GUARDIAN = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LUNGING = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);
    /** Walking speeds, as parts of MOVEMENT_SPEED. A mob's real speed grows with the square of these: the rush is only a little faster than a sprinting player. */
    private static final double STALK = 0.83, REAR = 0.4, RUSH = 1.27;
    private static final int REAR_TICKS = 10, RUSH_TICKS = 26;

    private float hide, hideOld;   // client: how far the hands are raised
    private float lunge, lungeOld; // client: how far it has thrown itself into the rush
    private int frozenFor;
    private int hushAgain;
    /** A guardian: how long it has been held by a look, and until when no look holds it. */
    private int held, heldAgain;
    private int lungeLeft, lungeAgain = 40;

    public WeeperEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FROZEN, false);
        entityData.define(LUNGING, false);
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
        lungeOld = lunge;
        lunge = Mth.clamp(lunge + (entityData.get(LUNGING) ? 0.125F : -0.07F), 0, 1);
    }

    public float hideAmount(float partial) {
        float k = Mth.lerp(partial, hideOld, hide);
        return k * k * (3 - 2 * k);
    }

    public float lungeAmount(float partial) {
        float k = Mth.lerp(partial, lungeOld, lunge);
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
        goalSelector.addGoal(2, new MeleeAttackGoal(this, STALK, true) {
            private double pace = STALK;

            @Override
            public void start() {
                pace = STALK;
                super.start();
            }

            /** The path stays the goal's business; only the pace changes, and never at once. */
            @Override
            public void tick() {
                super.tick();
                double want = STALK;
                if (lungeLeft > 0) {
                    want = lungeLeft > RUSH_TICKS ? REAR : RUSH;
                    if (--lungeLeft == RUSH_TICKS) creak(ModSounds.WEEPER_LUNGE.get(), 1.0F);
                    if (lungeLeft == 0) entityData.set(LUNGING, false);
                } else if (lungeAgain == 0 && getTarget() != null && distanceToSqr(getTarget()) < 11 * 11 && hasLineOfSight(getTarget())) {
                    lungeLeft = REAR_TICKS + RUSH_TICKS;
                    lungeAgain = 110 + random.nextInt(70);
                    entityData.set(LUNGING, true);
                    creak(ModSounds.WEEPER_MOVE.get(), 0.7F);
                } else if (tickCount % 50 == 0) creak(ModSounds.WEEPER_MOVE.get(), 0.45F);
                // The goal looks for a new way only when its target has moved; behind somebody who stands still it would wait for no reason.
                LivingEntity target = getTarget();
                if (target != null && tickCount % 10 == 0 && getNavigation().isDone() && distanceToSqr(target) > 4) getNavigation().moveTo(target, pace);
                pace += (want - pace) * 0.25;
                getNavigation().setSpeedModifier(pace);
            }

            @Override
            public void stop() {
                super.stop();
                lungeLeft = 0;
                entityData.set(LUNGING, false);
            }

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
        if (isGuardian()) lit = stillHeld(lit);
        if (lit) frozenFor = Math.max(frozenFor, 16);      // long enough not to flicker at the edge of the view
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
    }

    /** The guardian of a Citadel bears the light: three seconds at most, then six seconds nothing holds it. */
    private boolean stillHeld(boolean lit) {
        if (tickCount < heldAgain) return false;
        held = lit ? held + 1 : Math.max(0, held - 1);
        if (held < 60) return lit;
        held = 0;
        heldAgain = tickCount + 120;
        return false;
    }

    /** Joints, never a voice. */
    private void creak(SoundEvent sound, float volume) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, 0.95F + random.nextFloat() * 0.1F);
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
        if (dazzled(140) && !isGuardian()) {
            frozenFor = 60;
            entityData.set(FROZEN, true);
        }
        super.hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        if (!isGuardian()) frozenFor = 60;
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
