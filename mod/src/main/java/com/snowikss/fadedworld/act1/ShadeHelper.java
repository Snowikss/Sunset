package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.client.model.ShadeWorker;
import com.snowikss.fadedworld.entity.Speaker;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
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

/** One of the three shadows of act 1, or the Darkness herself. They have no will of their own: {@link Crew} sends them about, {@link Talk} speaks for her. */
public class ShadeHelper extends PathfinderMob implements ShadeWorker, Speaker {
    public static final int GARDENER = 0, SCOUT = 1, PORTER = 2, LADY = 3, NAMELESS = 4;
    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.INT), LOOK = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.INT),
            IDLE = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WORK = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LOAD = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> CHORE = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> WORDS = SynchedEntityData.defineId(ShadeHelper.class, EntityDataSerializers.STRING);

    public final int kind;
    private float work, workO, load, loadO, busy, busyO, calm, calmO;
    private int chore, pastime;
    private int silentAt;

    public ShadeHelper(EntityType<? extends ShadeHelper> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        setPersistenceRequired();
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(WORK, false);
        entityData.define(LOAD, false);
        entityData.define(WORDS, "");
        entityData.define(CHORE, 0);
        entityData.define(JOB, 0);
        entityData.define(LOOK, 0);
        entityData.define(IDLE, 0);
    }

    void show(boolean work, boolean load) {
        entityData.set(WORK, work);
        entityData.set(LOAD, load);
    }

    /** What she is busy with, a number of {@link HerDay}. */
    void chore(int what) {
        entityData.set(CHORE, what);
    }

    /** Of a nameless one: its work, a number of {@link Folk}, and which of three looks it has. */
    void job(int what) {
        entityData.set(JOB, what);
    }

    void look(int n) {
        entityData.set(LOOK, n);
    }

    @Override
    public int jobKind() {
        return entityData.get(JOB);
    }

    /** It has settled down: 1 sits, 2 naps, 3 plays; 0 = it is up. */
    void idle(int what) {
        entityData.set(IDLE, what);
    }

    @Override
    public int idleKind() {
        return pastime;
    }

    @Override
    public float idleAmount(float partial) {
        return soft(Mth.lerp(partial, calmO, calm));
    }

    public int look() {
        return entityData.get(LOOK);
    }

    void say(String words) {
        entityData.set(WORDS, words);
        silentAt = tickCount + 40 + words.length() * 2;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            workO = work;
            loadO = load;
            busyO = busy;
            calmO = calm;
            int rest = entityData.get(IDLE);
            calm = Mth.approach(calm, rest != 0 && rest == pastime + 1 ? 1 : 0, 0.08F);
            if (calm == 0 && rest > 0) pastime = rest - 1;
            // one thing is put away before the next is taken up
            int next = entityData.get(CHORE);
            busy = Mth.approach(busy, next == chore && next != 0 ? 1 : 0, 0.08F);
            if (busy == 0) chore = next;
            work = Mth.approach(work, entityData.get(WORK) ? 1 : 0, 0.08F);
            load = Mth.approach(load, entityData.get(LOAD) ? 1 : 0, 0.1F);
        } else if (tickCount >= silentAt && !speech().isEmpty()) entityData.set(WORDS, "");
    }

    private static float soft(float k) {
        return k * k * (3 - 2 * k);
    }

    @Override
    public float workAmount(float partial) {
        return soft(Mth.lerp(partial, workO, work));
    }

    @Override
    public float loadAmount(float partial) {
        return soft(Mth.lerp(partial, loadO, load));
    }

    /** For the picture: the thing she does, and how far she is in it, 0 to 1. */
    public int chore() {
        return chore;
    }

    public float choreAmount(float partial) {
        return soft(Mth.lerp(partial, busyO, busy));
    }

    @Override
    public String speech() {
        return entityData.get(WORDS);
    }

    @Override
    public int choice() {
        return 0;
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (p instanceof ServerPlayer s) {
            if (kind == NAMELESS) Folk.click(s, this);
            else if (kind > PORTER) Talk.click(s, this);
            else Crew.click(s, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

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
}
