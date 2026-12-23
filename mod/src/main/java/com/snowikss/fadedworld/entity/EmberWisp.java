package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.game.Companions;
import com.snowikss.fadedworld.game.WispTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** A small companion light. All its logic lives in Companions; it only moves, glows and reacts. */
public class EmberWisp extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PALE = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.BOOLEAN);

    /** Skills opened on each path of its tree, see {@link #learned(java.util.Collection)}: they show on its body. */
    private static final EntityDataAccessor<Integer> LEARNED = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** The thing it wears, a kind of {@link com.snowikss.fadedworld.game.WispWearItem}, 0 for none. */
    private static final EntityDataAccessor<Integer> WEAR = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** What it brings to its Keeper, shown under it on the way back. */
    private static final EntityDataAccessor<ItemStack> CARRY = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.ITEM_STACK);

    /** Only on the client, smoothed for the picture: how far the tip of the flame lags behind, where it looks, how grown it is. */
    public Vec3 sway = Vec3.ZERO, swayOld = Vec3.ZERO, gaze = new Vec3(0, 0, 1), gazeOld = gaze;
    public float grown, grownOld;

    public UUID owner;
    /** Trip for a gift: ticks left (0 = not on a trip) and where it goes. */
    public int fetchTicks;
    public Vec3 fetchAt;
    /** An order in hand: blocks still to take, whether it is wood, the foot of the tree, and what it has gathered. */
    public final java.util.ArrayDeque<BlockPos> job = new java.util.ArrayDeque<>();
    public boolean jobWood;
    public BlockPos jobFoot;
    public final java.util.List<ItemStack> loot = new java.util.ArrayList<>();
    public int lookTicks, lookCooldown, abilityCooldown, loopTicks, pointTicks;
    public BlockPos pointAt;
    /** Set while it points at ore: then it hangs before its Keeper instead of flying into the stone. */
    public boolean pointOre;

    public EmberWisp(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LEVEL, 1);
        entityData.define(PALE, false);
        entityData.define(LEARNED, 0);
        entityData.define(WEAR, 0);
        entityData.define(CARRY, ItemStack.EMPTY);
    }

    public int wispLevel() {
        return entityData.get(LEVEL);
    }

    public void setWispLevel(int l) {
        entityData.set(LEVEL, l);
    }

    public int learned() {
        return entityData.get(LEARNED);
    }

    public void setLearned(int l) {
        entityData.set(LEARNED, l);
    }

    public int wear() {
        return entityData.get(WEAR);
    }

    public void setWear(int kind) {
        entityData.set(WEAR, kind);
    }

    /** Counts of open skills by path, three bits each: Sense, Fervor, Ward. */
    public static int learned(java.util.Collection<String> skills) {
        int all = 0;
        for (String id : skills) {
            WispTree.Skill s = WispTree.skill(id);
            if (s != null) all += 1 << s.path().ordinal() * 3;
        }
        return all;
    }

    private void smooth() {
        swayOld = sway;
        gazeOld = gaze;
        grownOld = grown;
        Vec3 lag = new Vec3(xo - getX(), (yo - getY()) * 0.6, zo - getZ()).scale(3.2);
        if (lag.length() > 0.45) lag = lag.normalize().scale(0.45);
        sway = sway.lerp(lag, 0.22);
        Player near = level().getNearestPlayer(this, 10);
        Vec3 to = near != null ? near.getEyePosition().subtract(position().add(0, 0.15, 0)) : getViewVector(1);
        if (to.lengthSqr() > 1.0E-4) {
            Vec3 next = gaze.lerp(to.normalize(), 0.3);
            // looking the opposite way: turn through the side, never through nothing
            gaze = next.lengthSqr() < 0.05 ? new Vec3(-gaze.z, 0, gaze.x) : next.normalize();
        }
        grown = grown == 0 ? wispLevel() : grown + (wispLevel() - grown) * 0.05F;
        if (grownOld == 0) grownOld = grown;
    }

    public ItemStack carried() {
        return entityData.get(CARRY);
    }

    public void carry(ItemStack s) {
        entityData.set(CARRY, s);
    }

    public boolean isPale() {
        return entityData.get(PALE);
    }

    public void setPale(boolean p) {
        entityData.set(PALE, p);
    }

    @Override
    public void tick() {
        noPhysics = true;
        setNoGravity(true);
        super.tick();
        if (level().isClientSide) {
            smooth();
            int lvl = wispLevel();
            boolean pale = entityData.get(PALE);
            if (random.nextInt(9) < 1 + lvl / 2) {
                level().addParticle(pale ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
                        getX() + (random.nextDouble() - 0.5) * 0.15, getY() + 0.36 + random.nextDouble() * 0.1, getZ() + (random.nextDouble() - 0.5) * 0.15, 0, 0.004, 0);
            }
            if (lvl >= 2 && random.nextInt(6) == 0) {
                level().addParticle(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 0.15, getZ(), (random.nextDouble() - 0.5) * 0.02, 0.01, (random.nextDouble() - 0.5) * 0.02);
            }
            if (lvl >= 4 && random.nextInt(4) == 0) {
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.15, getZ(), 0, 0, 0);
            }
            return;
        }
        Companions.tickWisp(this);
    }

    /** Moves smoothly toward a point (no physics: it passes through blocks like light). */
    public void glideTo(Vec3 target, double speed) {
        Vec3 d = target.subtract(position());
        double len = d.length();
        if (len > 24) {
            setPos(target.x, target.y, target.z);
            return;
        }
        Vec3 step = d.scale(Math.min(1.0, speed));
        setDeltaMovement(step);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && player instanceof ServerPlayer sp && Companions.feedWisp(sp, this, player.getItemInHand(hand))) {
            return InteractionResult.CONSUME;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void chirp(float pitch) {
        level().playSound(null, blockPosition(), ModSounds.WISP_CHIRP.get(), SoundSource.NEUTRAL, 0.7F, Math.max(0.8F, Math.min(1.3F, 0.6F + pitch * 0.35F)));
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
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity e) {
    }

    @Override
    public boolean causeFallDamage(float a, float b, DamageSource s) {
        return false;
    }
}
