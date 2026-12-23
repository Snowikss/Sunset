package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.FearDirector;
import com.snowikss.fadedworld.game.LightItems;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Folded one: a heap of something on the ground, whenever somebody looks. It moves only while nobody does.
 * Behind its victim it stands up to its full height, lets itself be seen once, and is gone. It never hurts anybody.
 */
public class FoldedEntity extends DarkMonster {
    private static final EntityDataAccessor<Byte> SHAPE = SynchedEntityData.defineId(FoldedEntity.class, EntityDataSerializers.BYTE);
    private static final byte HEAP = 0, CRAWL = 1, STAND = 2;
    private static final EntityDimensions TALL = EntityDimensions.scalable(0.7F, 3.4F);
    private static final double CLOSE = 2.7;

    private float heap = 1, heapOld = 1, stand, standOld;   // client
    private int life, stood, met, stared, flee;

    public FoldedEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SHAPE, HEAP);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SHAPE.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return isStanding() ? TALL : super.getDimensions(pose);
    }

    public boolean isStanding() {
        return entityData.get(SHAPE) == STAND;
    }

    private void shape(byte s) {
        if (entityData.get(SHAPE) != s) entityData.set(SHAPE, s);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte s = entityData.get(SHAPE);
        heapOld = heap;
        heap = Mth.clamp(heap + (s == HEAP ? 0.34F : -0.2F), 0, 1);
        standOld = stand;
        stand = Mth.clamp(stand + (s == STAND ? 0.08F : -0.34F), 0, 1);
    }

    public float heapAmount(float partial) {
        return smooth(Mth.lerp(partial, heapOld, heap));
    }

    public float standAmount(float partial) {
        return smooth(Mth.lerp(partial, standOld, stand));
    }

    private static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    /** The limbs reach far outside the hitbox, above all while it stands up. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 2.5, 1.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        life++;
        if (flee > 0) {
            shape(CRAWL);
            if (--flee == 0) vanish();
            return;
        }
        LivingEntity target = getTarget();
        boolean watched = false, lit = false;
        for (Player p : level().players()) {
            if (!isLookedAtBy(p, 40, 0.5)) continue;
            watched = true;
            lit |= LightItems.holdsLight(p) && distanceToSqr(p) < 10 * 10;
        }
        if (isStanding()) {
            standing(target, watched);
            return;
        }
        if (life > 20 * 180 && !watched) {
            discard();
            return;
        }
        if (watched) {
            still();
            // Whoever comes to look closer at the heap gets to see it.
            stared = target != null && distanceToSqr(target) < CLOSE * CLOSE ? stared + 1 : 0;
            if (stared > 30) rise();
            else if (lit && random.nextInt(160) == 0) runFrom(target);        // a light held on it for long is too much
            return;
        }
        stared = 0;
        if (target == null) {
            shape(getNavigation().isDone() ? HEAP : CRAWL);
            return;
        }
        if (distanceToSqr(target) < CLOSE * CLOSE) {
            rise();
            return;
        }
        shape(CRAWL);
        if (life % 8 == 0 || getNavigation().isDone()) getNavigation().moveTo(target, 0.95);
    }

    private void still() {
        if (entityData.get(SHAPE) != HEAP) {
            shape(HEAP);
            play(ModSounds.FOLDED_FOLD.get(), 0.35F);
        }
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private void rise() {
        still();
        if (!level().noCollision(this, TALL.makeBoundingBox(position()))) {       // no room to stand up: only the breath is heard
            if (life % 60 == 0 && getTarget() instanceof ServerPlayer p) p.playNotifySound(ModSounds.FOLDED_BREATH.get(), SoundSource.HOSTILE, 0.8F, 1);
            return;
        }
        shape(STAND);
        stood = met = 0;
        if (getTarget() instanceof ServerPlayer p) Net.to(p, new FxPacket(FxPacket.Kind.HUSH, blockPosition(), 7));
    }

    private void standing(LivingEntity target, boolean watched) {
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (target == null || ++stood > 180) {
            vanish();
            return;
        }
        Vec3 to = target.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, 12));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (stood % 60 == 14 && target instanceof ServerPlayer p) p.playNotifySound(ModSounds.FOLDED_BREATH.get(), SoundSource.HOSTILE, 0.9F, 0.95F + random.nextFloat() * 0.1F);
        if (met == 0 && !watched) {
            if (to.lengthSqr() > 6 * 6) shape(CRAWL);      // walked off without turning round: it follows again
            return;
        }
        if (stood < 10) return;                             // it needs a moment to unfold
        if (++met == 1 && target instanceof ServerPlayer p) {
            p.playNotifySound(ModSounds.FOLDED_FOLD.get(), SoundSource.HOSTILE, 0.8F, 0.8F);
            FearDirector.quiet(p.getUUID());
        }
        if (met == 16) target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0));
        if (met >= 26) vanish();
    }

    private void runFrom(LivingEntity who) {
        flee = 50;
        shape(CRAWL);
        play(ModSounds.FOLDED_FOLD.get(), 0.7F);
        Vec3 away = who == null ? new Vec3(random.nextGaussian(), 0, random.nextGaussian()) : position().subtract(who.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize().scale(14);
        getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.25);
    }

    private void play(SoundEvent sound, float volume) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, 0.92F + random.nextFloat() * 0.16F);
    }

    private void vanish() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.DARK_WISP.get(), getX(), getY() + getBbHeight() * 0.5, getZ(), 40, 0.3, getBbHeight() * 0.3, 0.3, 0.02);
            play(ModSounds.FOLDED_VANISH.get(), 0.7F);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean ok = super.hurt(source, amount);
        if (ok && isAlive() && !level().isClientSide && flee == 0) runFrom(source.getEntity() instanceof LivingEntity e ? e : null);
        return ok;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.FOLDED_FOLD.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FOLDED_VANISH.get();
    }
}
