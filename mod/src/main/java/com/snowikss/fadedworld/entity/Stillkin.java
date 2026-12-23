package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.LightItems;
import com.snowikss.fadedworld.game.Quiet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** SPOILERS. One who looks after the quiet place. It never speaks and never harms; light and haste make it hide its face. */
public class Stillkin extends PathfinderMob {
    public static final int CALM = 0, TEND = 1, HIDE = 2, BOW = 3;
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(Stillkin.class, EntityDataSerializers.INT);

    /** Client side: how far each pose has got, 0..1. */
    private final float[] pose = new float[4], poseBefore = new float[4];

    // Server side only.
    public BlockPos home;
    private BlockPos bloom;
    private int poseLeft, rest = 40, bowAgain, lonely, crouched;
    private ServerPlayer follow;
    private int followLeft;

    public Stillkin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.16).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, CALM);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public int pose() {
        return entityData.get(POSE);
    }

    public void setPose(int p, int ticks) {
        entityData.set(POSE, p);
        poseLeft = ticks;
    }

    public float pose(int which, float partial) {
        float k = Mth.lerp(partial, poseBefore[which], pose[which]);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < pose.length; i++) {
                poseBefore[i] = pose[i];
                pose[i] = Mth.clamp(pose[i] + (pose() == i ? 0.07F : -0.05F), 0, 1);
            }
            return;
        }
        if (poseLeft > 0 && --poseLeft == 0) entityData.set(POSE, CALM);
        if (!isNoAi()) live((ServerLevel) level());
    }

    private void live(ServerLevel level) {
        if (home == null) {
            discard();
            return;
        }
        if (bowAgain > 0) bowAgain--;
        ServerPlayer near = null;
        double best = 16 * 16;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.distanceToSqr(this) > best) continue;
            best = p.distanceToSqr(this);
            near = p;
        }
        if (near == null && ++lonely > 1200) {
            fade();
            return;
        }
        if (near != null) lonely = 0;
        if (near != null && best < 9 * 9 && LightItems.holdsLight(near)) {
            // Light hurts the eyes: it covers its face and backs away.
            setPose(HIDE, 30);
            follow = null;
            if (tickCount % 10 == 0) {
                Vec3 away = position().subtract(near.position()).multiply(1, 0, 1).normalize().scale(4);
                Vec3 to = position().add(away);
                if (to.distanceToSqr(Vec3.atCenterOf(home)) < 100) getNavigation().moveTo(to.x, getY(), to.z, 1.3);
            }
            getLookControl().setLookAt(near);
            return;
        }
        if (pose() == HIDE || pose() == BOW) {
            getNavigation().stop();
            if (near != null) getLookControl().setLookAt(near);
            return;
        }
        crouched = near != null && best < 5 * 5 && near.isCrouching() ? crouched + 1 : 0;
        if (crouched > 15 && bowAgain == 0) {
            setPose(BOW, 50);
            bowAgain = 300;
            Quiet.bowed(near, this);
            return;
        }
        if (follow != null) {
            follow(level);
            return;
        }
        if (bloom != null) {
            if (distanceToSqr(Vec3.atBottomCenterOf(bloom)) < 1.9 * 1.9) {
                getNavigation().stop();
                getLookControl().setLookAt(Vec3.atCenterOf(bloom));
                if (pose() != TEND) setPose(TEND, 70);
                if (poseLeft == 1) {
                    Quiet.tended(level, bloom);
                    bloom = null;
                    rest = 60 + random.nextInt(160);
                }
            } else if (getNavigation().isDone() && !getNavigation().moveTo(bloom.getX() + 0.5, bloom.getY(), bloom.getZ() + 0.5, 1)) bloom = null;
            return;
        }
        if (near != null && best < 8 * 8) getLookControl().setLookAt(near);
        if (--rest > 0) return;
        rest = 40;
        if (near != null && random.nextInt(3) == 0 && Quiet.calm(com.snowikss.fadedworld.data.WorldState.get(level.getServer()), near)) {
            follow = near;
            followLeft = 400;
        } else bloom = Quiet.bloomToTend(level);
    }

    /** It walks behind, and stands still as long as it is looked at. */
    private void follow(ServerLevel level) {
        if (--followLeft <= 0 || follow.isRemoved() || follow.level() != level || follow.distanceToSqr(Vec3.atCenterOf(home)) > (Quiet.RADIUS + 1) * (Quiet.RADIUS + 1)) {
            follow = null;
            rest = 60;
            getNavigation().stop();
            return;
        }
        Vec3 to = position().add(0, 1.4, 0).subtract(follow.getEyePosition()).normalize();
        boolean seen = follow.getViewVector(1).dot(to) > 0.6;
        double d = distanceToSqr(follow);
        if (seen || d < 3.2 * 3.2) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(follow, 1.1);
        getLookControl().setLookAt(follow);
    }

    /** It is gone, without a sound. */
    public void fade() {
        if (isRemoved()) return;
        if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.1, getZ(), 60, 0.3, 0.7, 0.3, 0);
        discard();
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof ServerPlayer sp) {
            Quiet.onHit(sp);
            fade();
        }
        return true;
    }

    @Override
    public boolean canTrample(net.minecraft.world.level.block.state.BlockState state, BlockPos pos, float fall) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player p) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float a, float b, DamageSource s) {
        return false;
    }
}
