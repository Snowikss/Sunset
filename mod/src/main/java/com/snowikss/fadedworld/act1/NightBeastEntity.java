package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.client.model.NightBeast;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** An animal of the night. Where the land is burnt it is burnt too, and angry; {@link Beasts} thinks for it. */
public class NightBeastEntity extends PathfinderMob implements NightBeast {
    private static final EntityDataAccessor<Integer> STRIKE = SynchedEntityData.defineId(NightBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ALERT = SynchedEntityData.defineId(NightBeastEntity.class, EntityDataSerializers.BOOLEAN), BURNT = SynchedEntityData.defineId(NightBeastEntity.class, EntityDataSerializers.BOOLEAN);

    public final int kind;
    private int struck = -1, was;
    private float alert, alertO, air, airO;
    /** Only the hands of a player of the Darkness can touch it, see Beasts. */
    boolean open;

    public NightBeastEntity(EntityType<? extends NightBeastEntity> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        setPersistenceRequired();
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STRIKE, 0);
        entityData.define(ALERT, false);
        entityData.define(BURNT, false);
    }

    void strike(int ticks) {
        entityData.set(STRIKE, ticks);
    }

    void alert(boolean on) {
        entityData.set(ALERT, on);
    }

    void burnt(boolean on) {
        entityData.set(BURNT, on);
    }

    public boolean burnt() {
        return entityData.get(BURNT);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        alertO = alert;
        alert = Mth.approach(alert, entityData.get(ALERT) ? 1 : 0, 0.1F);
        airO = air;
        air = Mth.approach(air, onGround() ? 0 : 1, 0.17F);
        int now = entityData.get(STRIKE);
        if (now != was) struck = now > 0 ? 0 : -1;
        else if (struck >= 0) struck++;
        was = now;
    }

    @Override
    public float strikeAmount(float partial) {
        return struck < 0 || was <= 0 ? 0 : Math.min(1, (struck + partial) / was);
    }

    @Override
    public float alertAmount(float partial) {
        float k = Mth.lerp(partial, alertO, alert);
        return k * k * (3 - 2 * k);
    }

    @Override
    public float airAmount(float partial) {
        return Mth.lerp(partial, airO, air);
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (p instanceof net.minecraft.server.level.ServerPlayer s) Beasts.click(s, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!open && source.getDirectEntity() != null && source.getDirectEntity().getTags().contains(DuskBow.MARK)) return Beasts.shot(this, source.getDirectEntity(), source.getEntity());
        return (open || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float far, float many, DamageSource source) {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(DamageSource source) {}

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }
}
