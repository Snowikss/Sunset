package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Companions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A little ball of fire the small light throws at who fights its Keeper. It burns that one only: no block, no bystander. */
public class EmberBolt extends Entity {
    private static final int LIFE = 40;
    private static final double SPEED = 0.55;

    private static final EntityDataAccessor<Integer> HUE = SynchedEntityData.defineId(EmberBolt.class, EntityDataSerializers.INT);

    private EmberWisp from;
    private LivingEntity foe;
    private float damage;

    public EmberBolt(EntityType<? extends EmberBolt> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void aim(EmberWisp from, LivingEntity foe, float damage) {
        this.from = from;
        entityData.set(HUE, from == null ? 0 : from.hue());
        this.foe = foe;
        this.damage = damage;
        // A little up and aside at first, so that it flies in a bow.
        setDeltaMovement(goal().subtract(position()).normalize().scale(SPEED).add((random.nextDouble() - 0.5) * 0.4, 0.22, (random.nextDouble() - 0.5) * 0.4));
    }

    private Vec3 goal() {
        return foe.position().add(0, foe.getBbHeight() * 0.6, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel l) {
            if (foe == null || !foe.isAlive() || foe.level() != l || tickCount > LIFE) {
                fizzle(l);
                return;
            }
            Vec3 way = goal().subtract(position());
            if (way.length() < 0.5 + foe.getBbWidth() / 2) {
                l.sendParticles(hue() < 2 ? ParticleTypes.FLAME : EmberWisp.spark(hue()), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.04);
                Companions.boltHit(from, foe, damage);
                discard();
                return;
            }
            setDeltaMovement(getDeltaMovement().lerp(way.normalize().scale(SPEED), 0.3));
            Vec3 next = position().add(getDeltaMovement());
            BlockPos b = BlockPos.containing(next);
            if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) {
                fizzle(l);
                return;
            }
            setPos(next);
        } else if (random.nextInt(2) == 0) {
            level().addParticle(EmberWisp.spark(hue()), getX(), getY(), getZ(), 0, 0.005, 0);
        }
    }

    private void fizzle(ServerLevel l) {
        l.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 4, 0.05, 0.05, 0.05, 0.01);
        discard();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HUE, 0);
    }

    /** Colour of the light that threw it. */
    public int hue() {
        return entityData.get(HUE);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
