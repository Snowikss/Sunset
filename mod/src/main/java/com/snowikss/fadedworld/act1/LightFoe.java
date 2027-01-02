package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.client.model.LightBeing;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** A creature of the Light that guards a beacon. {@link Foes} thinks for it. */
public class LightFoe extends PathfinderMob implements LightBeing {
    private static final EntityDataAccessor<Integer> STRIKE = SynchedEntityData.defineId(LightFoe.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ALERT = SynchedEntityData.defineId(LightFoe.class, EntityDataSerializers.BOOLEAN);

    public final int kind;
    private int struck = -1, was;
    private float alert, alertO;
    /** Only the hands of a player of the Darkness can hurt it, see Foes.hit. */
    boolean open;

    public LightFoe(EntityType<? extends LightFoe> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        setPersistenceRequired();
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes(int kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, FoePlan.health(kind)).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STRIKE, 0);
        entityData.define(ALERT, false);
    }

    /** A blow that lasts so many ticks; 0 = none. */
    void strike(int ticks) {
        entityData.set(STRIKE, ticks);
    }

    void alert(boolean on) {
        entityData.set(ALERT, on);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        alertO = alert;
        alert = Mth.approach(alert, entityData.get(ALERT) ? 1 : 0, 0.1F);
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
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || kind <= FoePlan.KNIGHT) return net.minecraft.world.InteractionResult.PASS;
        if (p instanceof net.minecraft.server.level.ServerPlayer s) Wild.click(s, this);
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!open && source.getDirectEntity() != null && source.getDirectEntity().getTags().contains(DuskBow.MARK)) return Foes.shot(this, source.getDirectEntity(), source.getEntity());
        return (open || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurt(source, amount);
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
