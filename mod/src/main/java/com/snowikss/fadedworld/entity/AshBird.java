package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.SettlerSounds;
import com.snowikss.fadedworld.game.Settlers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A small shy bird. Flies in arcs between perches; runs from haste, trusts stillness. */
public class AshBird extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> ALOFT = SynchedEntityData.defineId(AshBird.class, EntityDataSerializers.BOOLEAN);

    private Vec3 from, to;
    private int flight, flightTotal, rest = 60;
    /** The player it came to, if any. */
    public ServerPlayer friend;
    public boolean leaving;

    public AshBird(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.2);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ALOFT, false);
    }

    public boolean isAloft() {
        return entityData.get(ALOFT);
    }

    public void flyTo(Vec3 target) {
        from = position();
        to = target;
        flight = 0;
        flightTotal = Math.max(12, (int) (from.distanceTo(target) * 3.5));
        entityData.set(ALOFT, true);
        level().playSound(null, blockPosition(), SettlerSounds.flap(), SoundSource.NEUTRAL, 0.35F, 1.6F);
    }

    @Override
    public void tick() {
        noPhysics = true;
        setNoGravity(true);
        super.tick();
        if (level().isClientSide) return;
        setDeltaMovement(Vec3.ZERO);
        if (to != null) {
            flight++;
            double k = Math.min(1, flight / (double) flightTotal);
            double s = k * k * (3 - 2 * k);
            double arc = Math.sin(k * Math.PI) * Math.min(7, 1.5 + flightTotal * 0.06);
            setPos(Mth.lerp(s, from.x, to.x), Mth.lerp(s, from.y, to.y) + arc, Mth.lerp(s, from.z, to.z));
            turn(to.x - from.x, to.z - from.z);
            if (k >= 1) {
                to = null;
                rest = 60 + random.nextInt(200);
                entityData.set(ALOFT, false);
                if (leaving) discard();
            }
            return;
        }
        if (leaving) {
            flyTo(position().add(random.nextInt(24) - 12, 14, random.nextInt(24) - 12));
            return;
        }
        if (tickCount % 5 == 0) Settlers.birdWatch(this);
        if (to == null && friend == null && --rest <= 0) {
            Vec3 next = Settlers.perch(this, random.nextInt(3) == 0 ? 20 : 4);
            rest = 80;
            if (next != null) flyTo(next);
        }
        if (random.nextInt(220) == 0) chirp();
    }

    public void chirp() {
        level().playSound(null, blockPosition(), SettlerSounds.chirp(), SoundSource.NEUTRAL, 0.35F, 1.7F + random.nextFloat() * 0.3F);
    }

    public void turn(double dx, double dz) {
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity e) {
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
    public boolean causeFallDamage(float a, float b, DamageSource s) {
        return false;
    }
}
