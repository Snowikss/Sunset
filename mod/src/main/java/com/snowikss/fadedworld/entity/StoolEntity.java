package com.snowikss.fadedworld.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A small stool that the neighbours bring for a guest of their meal: first over somebody's head, then on the ground, where one can sit on it. Never saved. */
public class StoolEntity extends Entity {
    private static final EntityDataAccessor<Boolean> CARRIED = SynchedEntityData.defineId(StoolEntity.class, EntityDataSerializers.BOOLEAN);
    /** Height of the seat (tools/models/furniture.py). */
    private static final double SEAT = 5 / 16.0;
    private static final int UNUSED = 800, AFTER = 60;

    /** Who brings it, null when it stands. */
    private Warmling carrier;
    /** The meal is over: it goes as soon as nobody sits on it. */
    public boolean over;
    private int empty;

    public StoolEntity(EntityType<? extends StoolEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(CARRIED, true);
    }

    public boolean carried() {
        return entityData.get(CARRIED);
    }

    public Warmling carrier() {
        return carrier;
    }

    public void carry(Warmling w) {
        carrier = w;
        over(w);
    }

    private void over(Warmling w) {
        setPos(w.getX(), w.getY() + w.getBbHeight() - 0.02, w.getZ());
        setYRot(w.yBodyRot);
    }

    public void put(Vec3 at, float yaw) {
        carrier = null;
        entityData.set(CARRIED, false);
        setPos(at);
        setYRot(yaw);
        empty = 0;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.6F, 1.3F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (carrier != null) {
            if (carrier.isRemoved() || !carrier.isAlive()) discard();
            else over(carrier);
            return;
        }
        empty = isVehicle() ? 0 : empty + 1;
        if (carried() || empty > (over ? AFTER : UNUSED)) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 6, 0.15, 0.1, 0.15, 0.01);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.4F, 1.5F);
            discard();
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (carried() || isVehicle() || player.isPassenger() || player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide) player.startRiding(this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public double getPassengersRidingOffset() {
        return SEAT - 0.24;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity e) {
        return position().add(0, 0.05, 0);
    }

    @Override
    public boolean isPickable() {
        return !carried();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
