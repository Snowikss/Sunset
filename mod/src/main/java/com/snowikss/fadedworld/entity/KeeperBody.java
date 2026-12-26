package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.KeeperWatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/** What stands by the Core with a hand on it while its owner looks through somebody else's shoulder. One blow ends the look. */
public class KeeperBody extends LivingEntity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(KeeperBody.class, EntityDataSerializers.OPTIONAL_UUID);
    private final NonNullList<ItemStack> worn = NonNullList.withSize(6, ItemStack.EMPTY);

    public KeeperBody(EntityType<? extends KeeperBody> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
    }

    public void stand(ServerPlayer p, BlockPos core) {
        entityData.set(OWNER, Optional.of(p.getUUID()));
        Vec3 way = Vec3.atCenterOf(core).subtract(p.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        moveTo(p.getX(), p.getY(), p.getZ(), yaw, 0);
        yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
        // Copies to look at: they are never dropped.
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) setItemSlot(s, p.getItemBySlot(s).copy());
    }

    public Optional<UUID> owner() {
        return entityData.get(OWNER);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        // Nobody looks any longer: a leftover of a crash.
        ServerPlayer p = owner().map(id -> level.getServer().getPlayerList().getPlayer(id)).orElse(null);
        if (p == null || !KeeperWatch.watching(p)) {
            discard();
            return;
        }
        if (tickCount % 10 != 0) return;
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(blockPosition()).inflate(20), m -> m.getTarget() == null || m.getTarget() == this)) {
            if (m.distanceToSqr(this) < 2.6 * 2.6) {
                hurt(m.damageSources().mobAttack(m), 1);
                return;
            }
            m.getNavigation().moveTo(this, 1);
        }
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        // Not a blow: rain, a cactus, somebody's own fire.
        if (level().isClientSide || !(s.getEntity() instanceof LivingEntity by) || by instanceof net.minecraft.world.entity.player.Player) return false;
        UUID id = owner().orElse(null);
        discard();
        if (id != null && getServer() != null) KeeperWatch.struck(id, getServer());
        return true;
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
    public Iterable<ItemStack> getArmorSlots() {
        return worn.subList(2, 6);
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot s) {
        return worn.get(s == EquipmentSlot.MAINHAND ? 0 : s == EquipmentSlot.OFFHAND ? 1 : 2 + s.getIndex());
    }

    @Override
    public void setItemSlot(EquipmentSlot s, ItemStack i) {
        worn.set(s == EquipmentSlot.MAINHAND ? 0 : s == EquipmentSlot.OFFHAND ? 1 : 2 + s.getIndex(), i);
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
    }
}
