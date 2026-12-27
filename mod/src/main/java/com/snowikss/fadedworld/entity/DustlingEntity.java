package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * SPOILERS. The Dustling, small kin of Mother Moth: walks wrapped in its wings, opens them as a warning and throws itself where the prey stood.
 * Whoever steps aside finds it on the ground, helpless for a moment. A torch or a flash is stronger than its hunger.
 */
public class DustlingEntity extends DarkMonster {
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(DustlingEntity.class, EntityDataSerializers.BYTE);
    private static final byte WALK = 0, TELL = 1, LEAP = 2, DOWN = 3, LURED = 4;
    private static final double PACE = 0.86, REACH = 12, SPEED = 0.78;
    private static final int TELL_TICKS = 20, DOWN_TICKS = 36, DAZED_TICKS = 55, LURED_TICKS = 70;

    private float open, openOld, leap, leapOld, down, downOld;      // client
    private final Set<BlockPos> seen = new HashSet<>();             // torches it has already had enough of
    private BlockPos lure;
    private Vec3 aim = Vec3.ZERO, from = Vec3.ZERO;
    private int phaseLeft, again = 30;

    public DustlingEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 36.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, WALK);
    }

    private byte phase() {
        return entityData.get(PHASE);
    }

    private void phase(byte phase, int ticks) {
        entityData.set(PHASE, phase);
        phaseLeft = ticks;
        setNoGravity(phase == LEAP);
    }

    public boolean isHelpless() {
        return phase() == DOWN || phase() == LURED;
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoGravity(false);        // saved in the middle of a leap
    }

    // ------------------------------------------------------------------ client

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte p = phase();
        openOld = open;
        leapOld = leap;
        downOld = down;
        open = Mth.clamp(open + (p == WALK ? -0.08F : 0.14F), 0, 1);
        leap = Mth.clamp(leap + (p == LEAP ? 0.25F : -0.2F), 0, 1);
        down = Mth.clamp(down + (p == DOWN ? 0.2F : -0.12F), 0, 1);
        if (random.nextInt(p == WALK ? 6 : 2) == 0) level().addParticle(ParticleTypes.WHITE_ASH, getRandomX(0.9), getRandomY(), getRandomZ(0.9), 0, -0.02, 0);
    }

    public float openAmount(float partial) {
        return smooth(Mth.lerp(partial, openOld, open));
    }

    public float leapAmount(float partial) {
        return smooth(Mth.lerp(partial, leapOld, leap));
    }

    public float downAmount(float partial) {
        return smooth(Mth.lerp(partial, downOld, down));
    }

    private static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2);
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Goal() {
            {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return phase() == WALK && getTarget() != null && getTarget().isAlive();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void tick() {
                LivingEntity target = getTarget();
                if (target == null) return;
                getLookControl().setLookAt(target, 30, 30);
                double d = distanceToSqr(target);
                if (again == 0 && d < REACH * REACH && hasLineOfSight(target)) {
                    getNavigation().stop();
                    aim = target.position();
                    phase(TELL, TELL_TICKS);
                    play(ModSounds.MOTH_TELL.get(), 0.9F, 1.5F);
                } else if (d < 3 * 3) getNavigation().stop();
                else if (tickCount % 10 == 0 || getNavigation().isDone() && tickCount % 4 == 0) getNavigation().moveTo(target, PACE);
            }

            @Override
            public void stop() {
                getNavigation().stop();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return phase() == WALK && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected double noticesOnErrand() {
        return 9;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (again > 0) again--;
        switch (phase()) {
            case WALK -> {
                if (getTarget() != null && tickCount % 20 == 0 && random.nextInt(3) == 0) lookForLight();
            }
            case TELL -> {
                LivingEntity target = getTarget();
                if (target != null && phaseLeft > 6) aim = target.position();
                face(aim, 20);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (--phaseLeft <= 0) spring();
            }
            case LEAP -> fly();
            case LURED -> hover();
            default -> {
                setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
                if (--phaseLeft <= 0) {
                    phase(WALK, 0);
                    again = 35 + random.nextInt(30);
                }
            }
        }
    }

    private void face(Vec3 at, float turn) {
        Vec3 d = at.subtract(position());
        if (d.multiply(1, 0, 1).lengthSqr() < 0.04) return;
        setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90, turn));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    private void spring() {
        from = position();
        Vec3 way = aim.subtract(from).multiply(1, 0, 1);
        aim = aim.add(way.lengthSqr() < 0.01 ? Vec3.ZERO : way.normalize().scale(2));       // it flies a little past the place
        phase(LEAP, 40);
        play(ModSounds.MOTH_DIVE.get(), 1, 1.4F);
    }

    private void fly() {
        Vec3 way = aim.subtract(position()).multiply(1, 0, 1);
        double all = Math.max(0.5, aim.subtract(from).multiply(1, 0, 1).length()), left = way.length(), k = Mth.clamp(1 - left / all, 0, 1);
        double height = Mth.lerp(k, from.y, aim.y) + Math.sin(k * Math.PI) * Math.min(1.7, all * 0.28);
        Vec3 step = left < 0.01 ? Vec3.ZERO : way.scale(Math.min(SPEED, left) / left);
        setDeltaMovement(step.x, Mth.clamp(height - getY(), -0.7, 0.7), step.z);
        face(aim, 30);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35, 0.1, 0.35))) {
            if (e != getTarget() && !(e instanceof Player) || !canAttack(e)) continue;
            if (!doHurtTarget(e)) continue;
            e.push(step.x * 0.6, 0.2, step.z * 0.6);
            e.hurtMarked = true;
            setDeltaMovement(step.scale(-0.4).add(0, 0.2, 0));
            phase(WALK, 0);
            again = 55 + random.nextInt(35);
            return;
        }
        if (--phaseLeft <= 0 || left < 0.35 || horizontalCollision && phaseLeft < 37) fall(DOWN_TICKS);
    }

    private void fall(int ticks) {
        phase(DOWN, ticks);
        getNavigation().stop();
        play(ModSounds.MOTH_FLUTTER.get(), 1, 1.6F);
        ((ServerLevel) level()).sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.6, getZ(), 30, 0.8, 0.3, 0.8, 0.02);
    }

    private static boolean burns(BlockState s) {
        return s.getBlock() instanceof TorchBlock || s.getBlock() instanceof BaseFireBlock || s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT);
    }

    private void lookForLight() {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(blockPosition().offset(-7, -2, -7), blockPosition().offset(7, 3, 7))) {
            if (!burns(level().getBlockState(p)) || seen.contains(p) || best != null && p.distSqr(blockPosition()) >= best.distSqr(blockPosition())) continue;
            best = p.immutable();
        }
        if (best == null) return;
        lure = best;
        seen.add(best);
        phase(LURED, LURED_TICKS + 60);
        getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, PACE);
    }

    /** It stands before the flame with its wings open and sees nothing else. */
    private void hover() {
        if (lure == null || !burns(level().getBlockState(lure)) || --phaseLeft <= 0) {
            phase(WALK, 0);
            again = 30;
            return;
        }
        Vec3 at = Vec3.atBottomCenterOf(lure);
        if (at.subtract(position()).multiply(1, 0, 1).lengthSqr() < 2.2 * 2.2) {
            getNavigation().stop();
            phaseLeft = Math.min(phaseLeft, LURED_TICKS);
        }
        face(at, 12);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, blockPosition(), sound, SoundSource.HOSTILE, volume, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean helpless = isHelpless();
        boolean ok = super.hurt(source, helpless ? amount * 1.5F : amount);
        if (ok && !level().isClientSide && phase() == LURED) {      // pain wakes it
            phase(WALK, 0);
            again = 25;
        }
        return ok;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        if (isAlive() && phase() != DOWN && dazzled(160)) fall(DOWN_TICKS);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
        if (isAlive()) fall(DAZED_TICKS);
    }

    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return false;
    }

    @Override
    public float getVoicePitch() {
        return 1.45F + random.nextFloat() * 0.15F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.MOTH_FLUTTER.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 150;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.MOTH_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MOTH_DEATH.get();
    }
}
