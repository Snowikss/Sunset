package com.snowikss.fadedworld.act1;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;

/** Somebody of the Light's village, a living candle. It only walks where {@link Act1} sends it; its flame shows what it has noticed. */
public class LightVillager extends PathfinderMob implements com.snowikss.fadedworld.client.model.LightBeing {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LightVillager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(LightVillager.class, EntityDataSerializers.INT);

    private float alert, alertOld, call, callOld;

    public LightVillager(EntityType<? extends LightVillager> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, 0);
        entityData.define(STATE, 0);
    }

    public int kind() {
        return entityData.get(KIND);
    }

    void setKind(int kind) {
        entityData.set(KIND, kind);
    }

    /** 0 calm, 1 has noticed something, 2 raises the alarm. */
    public int state() {
        return entityData.get(STATE);
    }

    void setState(int state) {
        entityData.set(STATE, state);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        alertOld = alert;
        callOld = call;
        alert += ((state() == 1 ? 1 : 0) - alert) * 0.16F;
        call += ((state() == 2 ? 1 : 0) - call) * 0.20F;
    }

    @Override
    public float alertAmount(float partial) {
        return alertOld + (alert - alertOld) * partial;
    }

    @Override
    public float strikeAmount(float partial) {
        return callOld + (call - callOld) * partial;
    }

    /** The player may not touch them, and nobody else is there. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** The scout shows people through walls: a warm candle line, not a plain white one. */
    @Override
    public int getTeamColor() {
        return 0xFFB347;
    }
}
