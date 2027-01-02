package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.client.model.LightGiant;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Light when it stands up. {@link Giant} thinks for it; here it only walks where it is told to and keeps the picture in step. */
public class LightGiantEntity extends Mob implements LightGiant {
    private static final EntityDataAccessor<Integer> STRIKE = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.INT), MOVE = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.INT),
            PHASE = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.INT), LOST = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.BOOLEAN), DOWN = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> BROKEN = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.FLOAT), RAY_X = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.FLOAT),
            RAY_Y = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.FLOAT), RAY_Z = SynchedEntityData.defineId(LightGiantEntity.class, EntityDataSerializers.FLOAT);
    /** Ticks to come out of the ground, and to change from one phase to the next. */
    static final int RISE = 70, CHANGE = 190;

    private int was, struck = -1;
    private float rise, riseO, broken, brokenO, phase = -1, phaseO;
    /** The server's wish: where to go, how fast, where to look. */
    Vec3 goal;
    double speed;
    Vec3 eyes;

    public LightGiantEntity(EntityType<? extends LightGiantEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STRIKE, 0);
        entityData.define(MOVE, 0);
        entityData.define(PHASE, 0);
        entityData.define(LOST, 0);
        entityData.define(HELD, false);
        entityData.define(DOWN, false);
        entityData.define(BROKEN, 0F);
        entityData.define(RAY_X, 0F);
        entityData.define(RAY_Y, 0F);
        entityData.define(RAY_Z, 0F);
    }

    void strike(int move, int ticks) {
        entityData.set(MOVE, move);
        entityData.set(STRIKE, ticks);
    }

    /** It is stuck in the middle of its blow. */
    void held(boolean on) {
        entityData.set(HELD, on);
    }

    void phase(int n) {
        entityData.set(PHASE, n);
    }

    /** It goes back into the ground. */
    void down(boolean on) {
        entityData.set(DOWN, on);
    }

    void broken(float part) {
        entityData.set(BROKEN, part);
    }

    void lost(int right, int left) {
        entityData.set(LOST, right | left << 4);
    }

    void ray(Vec3 to) {
        entityData.set(RAY_X, (float) to.x);
        entityData.set(RAY_Y, (float) to.y);
        entityData.set(RAY_Z, (float) to.z);
    }

    public Vec3 ray() {
        return new Vec3(entityData.get(RAY_X), entityData.get(RAY_Y), entityData.get(RAY_Z));
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            setDeltaMovement(Vec3.ZERO);
            if (eyes != null) {
                setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-(eyes.x - getX()), eyes.z - getZ())), 2.6F));
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
            }
            if (goal != null) {
                Vec3 d = goal.subtract(position());
                double n = d.length();
                if (n > 0.02) {
                    d = d.scale(Math.min(1, speed / n));
                    setPos(getX() + d.x, getY() + d.y, getZ() + d.z);
                }
            }
            return;
        }
        riseO = rise;
        rise = Mth.approach(rise, entityData.get(DOWN) ? 0 : 1, 1F / RISE);
        brokenO = broken;
        broken = Mth.approach(broken, entityData.get(BROKEN), 0.02F);
        int want = entityData.get(PHASE);
        if (phase < 0) phase = want;
        phaseO = phase;
        phase = Mth.approach(phase, want, 1F / CHANGE);
        int now = entityData.get(STRIKE);
        if (now != was) struck = now > 0 ? 0 : -1;
        else if (struck >= 0 && !(entityData.get(HELD) && struck >= now * 0.6F)) struck++;
        was = now;
    }

    @Override
    public float strikeAmount(float partial) {
        return struck < 0 || was <= 0 ? 0 : Math.min(1, (struck + (entityData.get(HELD) && struck >= was * 0.6F ? 0 : partial)) / was);
    }

    @Override
    public float alertAmount(float partial) {
        return 1;
    }

    @Override
    public int move() {
        return entityData.get(MOVE);
    }

    @Override
    public float riseAmount(float partial) {
        return Mth.lerp(partial, riseO, rise);
    }

    @Override
    public float brokenAmount(float partial) {
        return Mth.lerp(partial, brokenO, broken);
    }

    @Override
    public float phaseAmount(float partial) {
        return Math.max(0, Mth.lerp(partial, phaseO, phase));
    }

    @Override
    public int feathersLost(boolean right) {
        return right ? entityData.get(LOST) & 15 : entityData.get(LOST) >> 4;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        Entity by = source.getDirectEntity();
        if (by != null && by.getTags().contains(DuskBow.MARK)) return Giant.shot(by, source.getEntity());
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(14);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    protected void dropAllDeathLoot(DamageSource source) {}

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player who, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
        if (who instanceof net.minecraft.server.level.ServerPlayer p) Talk.click(p, this);
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }
}
