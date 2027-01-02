package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Glutton: slow, huge, hard to hurt through its hide. Anybody can walk away from it. Close to its prey it raises the arms,
 * opens the belly and comes down with all its weight; the open belly is the soft place. Light makes it open the belly by itself.
 */
public class GluttonEntity extends DarkMonster {
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(GluttonEntity.class, EntityDataSerializers.BYTE);
    private static final byte WALK = 0, REACH = 1, OPEN = 2;
    private static final double PACE = 0.52, REACH_DISTANCE = 3.4, SLAM_DISTANCE = 4.0;
    private static final int REACH_TICKS = 26, OPEN_TICKS = 36, DAZED_TICKS = 50;

    private float open, openOld, reach, reachOld;   // client
    private int phaseLeft, again = 30;
    /** One that is afraid of Keepers; ticks since it saw one. */
    private boolean coward, bribed;
    private int fright;

    public GluttonEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 25;
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 130.0)
                .add(Attributes.ATTACK_DAMAGE, 3.5)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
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

    public boolean isOpen() {
        return entityData.get(PHASE) != WALK;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte p = entityData.get(PHASE);
        openOld = open;
        open = Mth.clamp(open + (p == WALK ? -0.09F : p == REACH ? 0.055F : 0.2F), 0, 1);
        reachOld = reach;
        reach = Mth.clamp(reach + (p == REACH ? 0.055F : -0.3F), 0, 1);
        if (open > 0.4F && random.nextInt(3) == 0) {
            Vec3 at = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.9));
            level().addParticle(ModParticles.LIGHT_MOTE.get(), at.x + random.nextGaussian() * 0.2, getY() + 1.1 + random.nextDouble() * 0.6, at.z + random.nextGaussian() * 0.2, 0, 0.02, 0);
        }
    }

    public float openAmount(float partial) {
        return smooth(Mth.lerp(partial, openOld, open));
    }

    public float reachAmount(float partial) {
        return smooth(Mth.lerp(partial, reachOld, reach));
    }

    private static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, PACE, true) {
            @Override
            public void tick() {
                LivingEntity target = getTarget();
                if (target == null) return;
                if (isOpen()) {
                    getLookControl().setLookAt(target, 10, 20);
                    return;
                }
                super.tick();
                if (tickCount % 10 == 0 && getNavigation().isDone() && distanceToSqr(target) > 4) getNavigation().moveTo(target, PACE);
                if (again == 0 && distanceToSqr(target) < REACH_DISTANCE * REACH_DISTANCE && hasLineOfSight(target)) {
                    getNavigation().stop();
                    phase(REACH, REACH_TICKS);
                    play(ModSounds.GLUTTON_OPEN.get(), 1.0F);
                }
            }

            /** It never bites in passing: only the slam hurts, and the slam can be seen coming. */
            @Override
            protected void checkAndPerformAttack(LivingEntity target, double distance) {}
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.45));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setCoward() {
        coward = true;
    }

    public boolean isCoward() {
        return coward;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !coward && super.canAttack(target);
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(coward ? null : target);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Coward", coward);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        coward = tag.getBoolean("Coward");
    }

    /** Huge, slow, and it has just noticed that somebody is there. */
    private void cower() {
        ServerLevel level = (ServerLevel) level();
        Player p = level.getNearestPlayer(this, fright == 0 ? 10 : 48);
        if (fright == 0) {
            if (p == null || p.isSpectator() || !hasLineOfSight(p)) return;
            fright = 1;
            getNavigation().stop();
            level.playSound(null, blockPosition(), ModSounds.GLUTTON_HURT.get(), SoundSource.HOSTILE, 1.0F, 1.9F);
        }
        fright++;
        if (fright % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + getBbHeight(), getZ(), 5, 0.4, 0.1, 0.4, 0.1);
        if (fright < 28) {
            if (p != null) getLookControl().setLookAt(p, 30, 30);
            return;
        }
        if (p == null || fright > 600 || distanceToSqr(p) > 28 * 28) {
            level.sendParticles(ModParticles.DARK_WISP.get(), getX(), getY() + 1.2, getZ(), 40, 0.6, 1, 0.6, 0.03);
            discard();
            return;
        }
        if (fright % 15 == 13) {
            Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 16, 7, p.position());
            if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.15);
        }
    }

    /** It gives away what it has, if only nobody hits it again. */
    private void bribe(DamageSource source) {
        fright = Math.max(fright, 28);
        if (bribed || !(source.getEntity() instanceof ServerPlayer p)) return;
        bribed = true;
        var item = new net.minecraft.world.entity.item.ItemEntity(level(), getX(), getY() + 1.4, getZ(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 1 + random.nextInt(2)));
        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
        item.setDeltaMovement(to.scale(0.2 / Math.max(1, to.length())).add(0, 0.3, 0));
        item.setDefaultPickUpDelay();
        level().addFreshEntity(item);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Кажется, это взятка.").withStyle(net.minecraft.ChatFormatting.GRAY), true);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (coward) {
            cower();
            return;
        }
        if (again > 0) again--;
        if (phaseLeft == 0 || --phaseLeft > 0) return;
        if (entityData.get(PHASE) == REACH) {
            slam();
            phase(OPEN, OPEN_TICKS);
        } else {
            phase(WALK, 0);
            again = 45 + random.nextInt(25);
        }
    }

    private void slam() {
        ServerLevel level = (ServerLevel) level();
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        BlockPos under = getOnPos();
        BlockState ground = level.getBlockState(under);
        Vec3 at = position().add(ahead.scale(1.8));
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.15, at.z, 60, 1.1, 0.1, 1.1, 0.1);
        play(ModSounds.GLUTTON_SLAM.get(), 1.4F);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16))) {
            Net.to(p, new FxPacket(FxPacket.Kind.RUMBLE, blockPosition(), 0.8F));
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_DISTANCE, 1, SLAM_DISTANCE))) {
            if (e != getTarget() && !(e instanceof Player) || !canAttack(e) || !hasLineOfSight(e)) continue;
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() > SLAM_DISTANCE * SLAM_DISTANCE || to.lengthSqr() > 1 && to.normalize().dot(ahead) < 0.25) continue;
            if (!doHurtTarget(e)) continue;
            e.push(ahead.x * 0.7, 0.3, ahead.z * 0.7);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        }
    }

    private void play(SoundEvent sound, float volume) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, 0.94F + random.nextFloat() * 0.12F);
    }

    /** What the hide lets through. */
    public float softness() {
        return isOpen() ? 1.5F : 0.55F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount * softness());
        if (hit && coward && !level().isClientSide && isAlive()) bribe(source);
        return hit;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        if (dazzled(160)) dazzle(source, damage);
        else hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        dazzle(source, damage);
    }

    /** The swallowed light answers: the belly falls open and the blow is lost. */
    private void dazzle(ServerPlayer source, float damage) {
        if (entityData.get(PHASE) != OPEN) {
            getNavigation().stop();
            phase(OPEN, DAZED_TICKS);
            play(ModSounds.GLUTTON_OPEN.get(), 0.8F);
        }
        super.hurt(damageSources().playerAttack(source), damage * 1.5F);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) sl.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 1.4, getZ(), 40, 0.5, 0.6, 0.5, 0.04);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.GLUTTON_STEP.get(), 0.8F, 0.9F + random.nextFloat() * 0.15F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GLUTTON_BREATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 130;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.GLUTTON_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GLUTTON_DEATH.get();
    }
}
