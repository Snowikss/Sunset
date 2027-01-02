package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Settlers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of those who live near the Core. It walks, speaks in lines above its head and reacts; what it wants is decided in Settlers. */
public class Warmling extends PathfinderMob implements Speaker {
    public static final int CALM = 0, SIT = 1, JOY = 2, SULK = 3, POINT = 4, EAT = 5, COOK = 6, BUILD = 7, TEND = 8, SORRY = 9, PURR = 10, WAIT = 11, WONDER = 12;
    /** What it asks; the player answers with one of two plates (client/Choices). */
    public static final int NOTHING = 0, MAY_WE_IN = 1, FORGIVE = 2, HELP = 8, EAT_WITH_US = 9;
    public static final int UNARMED = 0, POT = 1, FORGED = 2;
    /** How long it takes to get ready; the drawing (WarmlingModel.gear) follows the same clock. */
    public static final int ARMING = 66;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SPEECH = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<ItemStack> ICON = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> GEAR = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> CHOICE = SynchedEntityData.defineId(Warmling.class, EntityDataSerializers.INT);

    /** Client side: how far it has got with its gear, and which gear that was. */
    private int armed, armedBefore, lastGear = POT;

    // Server side only: short-lived plans, forgotten together with the entity.
    public int speechLeft, moodLeft, quiet, wander, sulk, tagLeft, homeward, errand, armedTicks, cooldown, dizzy;
    public Vec3 lookAt;
    public int lookLeft;
    private static final int HOP = 8;
    private Vec3 hopFrom, hopTo;
    private int hop;

    public Warmling(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, 0);
        entityData.define(MOOD, CALM);
        entityData.define(SPEECH, "");
        entityData.define(GEAR, UNARMED);
        entityData.define(ICON, ItemStack.EMPTY);
        entityData.define(CHOICE, NOTHING);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    /** Game time until which its last sound goes on. Server only. */
    public long voiceUntil;

    public int kind() {
        return entityData.get(KIND);
    }

    public void setKind(int k) {
        entityData.set(KIND, k);
    }

    public int mood() {
        return entityData.get(MOOD);
    }

    public void setMood(int m, int ticks) {
        entityData.set(MOOD, m);
        moodLeft = ticks;
    }

    /** The gear it wears, or still takes off. */
    public int gear() {
        int g = entityData.get(GEAR);
        return g != UNARMED ? g : lastGear;
    }

    public boolean isArmed() {
        return entityData.get(GEAR) != UNARMED;
    }

    public void setGear(int g) {
        entityData.set(GEAR, g);
    }

    public float armed(float partial) {
        return armedBefore + (armed - armedBefore) * partial;
    }

    /** What it wishes for, shown over its head. */
    public ItemStack icon() {
        return entityData.get(ICON);
    }

    public void setIcon(ItemStack s) {
        entityData.set(ICON, s);
    }

    public int choice() {
        return entityData.get(CHOICE);
    }

    public void setChoice(int c) {
        entityData.set(CHOICE, c);
    }

    public String speech() {
        return entityData.get(SPEECH);
    }

    public void setSpeech(String text, int ticks) {
        entityData.set(SPEECH, text);
        speechLeft = ticks;
    }

    public void lookFor(Vec3 at, int ticks) {
        lookAt = at;
        lookLeft = ticks;
    }

    /** A small jump onto a seat. Called again while it sits, it only keeps it in place. */
    public void hopTo(Vec3 seat) {
        if (seat.equals(hopTo)) return;
        setDeltaMovement(Vec3.ZERO);
        if (distanceToSqr(seat) < 0.01) return;
        hopFrom = position();
        hopTo = seat;
        hop = 0;
    }

    public void stopHop() {
        hopTo = null;
    }

    private void hop() {
        double k = ++hop / (double) HOP;
        Vec3 at = hopFrom.lerp(hopTo, k);
        setPos(at.x, at.y + Math.sin(k * Math.PI) * 0.3, at.z);
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        if (hop >= HOP) hopTo = null;
    }

    @Override
    public void tick() {
        super.tick();
        updateSwingTime();
        if (level().isClientSide) {
            armedBefore = armed;
            if (isArmed()) {
                lastGear = entityData.get(GEAR);
                armed = Math.min(ARMING, armed + 1);
            } else armed = Math.max(0, armed - 3);
            if (random.nextInt(24) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.6), getY() + 0.3 + random.nextDouble() * 0.6, getRandomZ(0.6), 0, 0.005, 0);
            return;
        }
        if (hopTo != null) hop();
        if (speechLeft > 0 && --speechLeft == 0) entityData.set(SPEECH, "");
        if (moodLeft > 0 && --moodLeft == 0) entityData.set(MOOD, CALM);
        if (quiet > 0) quiet--;
        if (lookLeft > 0) {
            lookLeft--;
            if (lookAt != null) getLookControl().setLookAt(lookAt.x, lookAt.y, lookAt.z);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Settlers.onUse(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** The Keepers' fields are safe from its feet. */
    @Override
    public boolean canTrample(net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos, float fall) {
        return false;
    }

    /** A hit does not hurt it, but it takes offence. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof ServerPlayer sp) Settlers.onHit(sp, this);
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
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
    public boolean canBeLeashed(Player p) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float a, float b, DamageSource s) {
        return false;
    }
}
