package com.snowikss.fadedworld.act1;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A whole chest somebody is carrying off, or has set down on the way; {@link Hauls} thinks for it. */
public class HaulChest extends Entity {
    private static final EntityDataAccessor<Integer> WHO = SynchedEntityData.defineId(HaulChest.class, EntityDataSerializers.INT);

    public HaulChest(EntityType<? extends HaulChest> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(WHO, -1);
    }

    void who(Entity e) {
        entityData.set(WHO, e == null ? -1 : e.getId());
    }

    /** Who carries it, or null while it stands on the ground. */
    public Entity who() {
        int id = entityData.get(WHO);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    public boolean isPickable() {
        return entityData.get(WHO) < 0;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (p instanceof ServerPlayer s) Hauls.lift(s, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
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
