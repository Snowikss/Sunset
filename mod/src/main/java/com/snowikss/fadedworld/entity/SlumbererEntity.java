package com.snowikss.fadedworld.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The giant at the end of the field in Memory. The room tells it what to do; it only lies there, asleep or not. Never saved. */
public class SlumbererEntity extends PathfinderMob {
    public static final int ASLEEP = 0, STIRRING = 1, LISTENING = 2;
    /** How many times larger than its mesh it is drawn. */
    public static final float SIZE = 3;
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(SlumbererEntity.class, EntityDataSerializers.INT);
    private float stir, stirBefore, watch, watchBefore;

    public SlumbererEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setNoAi(true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOOD, ASLEEP);
    }

    public int mood() {
        return entityData.get(MOOD);
    }

    public void setMood(int mood) {
        entityData.set(MOOD, mood);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        stirBefore = stir;
        watchBefore = watch;
        int m = mood();
        // It rises quickly enough to be a warning and lies down again without haste.
        stir += ((m == ASLEEP ? 0 : 1) - stir) * (m == ASLEEP ? 0.08F : 0.2F);
        watch += ((m == LISTENING ? 1 : 0) - watch) * (m == LISTENING ? 0.22F : 0.08F);
    }

    public float stirAmount(float partial) {
        return Mth.lerp(partial, stirBefore, stir);
    }

    public float watchAmount(float partial) {
        return Mth.lerp(partial, watchBefore, watch);
    }

    /** Head, paws, horns and the tree reach far out of the box that stops the player. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(5, 5, 5);
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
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
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
