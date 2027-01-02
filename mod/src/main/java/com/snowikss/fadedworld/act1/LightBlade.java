package com.snowikss.fadedworld.act1;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** A feather of the giant: a mark on the ground, then it falls, then it stands there for a while and burns down. */
public class LightBlade extends Entity {
    public static final int WARN = 22, FALL = 5, LANDS = WARN + FALL, FADE = 14;
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(LightBlade.class, EntityDataSerializers.INT);

    public LightBlade(EntityType<? extends LightBlade> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(LIFE, 20 * 14);
    }

    /** How long it is there, the fall included. */
    public int life() {
        return entityData.get(LIFE);
    }

    void life(int ticks) {
        entityData.set(LIFE, ticks);
    }

    /** It stands and throws a shadow. */
    boolean stands() {
        return tickCount > LANDS && tickCount < life() - FADE;
    }

    /** Burnt away by the ray, or called back. */
    void end() {
        life(Math.min(life(), tickCount + FADE));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount >= life()) discard();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3, 30, 3);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
}
