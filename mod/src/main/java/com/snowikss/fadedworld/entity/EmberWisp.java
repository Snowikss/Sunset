package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.client.model.WispFace;
import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.game.Companions;
import com.snowikss.fadedworld.game.WispMoods;
import com.snowikss.fadedworld.game.WispTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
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
import org.joml.Vector3f;

import java.util.UUID;

/** A small companion light. All its logic lives in Companions; it only moves, glows and reacts. */
public class EmberWisp extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PALE = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.BOOLEAN);

    /** Colour by the class of its Keeper, see WispTree.hue; how many blocks further it shines beyond the Wall; whether it is burnt out for a while. */
    private static final EntityDataAccessor<Integer> HUE = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GLOW = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GREY = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.BOOLEAN);

    /** Skills opened on each path of its tree, see {@link #learned(java.util.Collection)}: they show on its body. */
    private static final EntityDataAccessor<Integer> LEARNED = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** The thing it wears, a kind of {@link com.snowikss.fadedworld.game.WispWearItem}, 0 for none. */
    private static final EntityDataAccessor<Integer> WEAR = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** What it brings to its Keeper, shown under it on the way back. */
    private static final EntityDataAccessor<ItemStack> CARRY = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.ITEM_STACK);

    /** What it is at, one of CALM, FIGHT, WORK. In the last two no blow or click catches on it. */
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);
    public static final int CALM = 0, FIGHT = 1, WORK = 2;

    /** The point it looks at; far below the world when it looks at whoever is near. */
    private static final EntityDataAccessor<Vector3f> LOOK = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.VECTOR3);
    private static final Vector3f NOWHERE = new Vector3f(0, -9999, 0);

    /** What its face shows, a kind of {@link WispFace}. */
    private static final EntityDataAccessor<Integer> FEEL = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** How low it burns, 0..100: for a hand held out to it, from weariness or from fear. */
    private static final EntityDataAccessor<Integer> LOW = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.INT);

    /** Direction to a lair it feels, as long as the feeling is strong (0..1). */
    private static final EntityDataAccessor<Vector3f> SCENT = SynchedEntityData.defineId(EmberWisp.class, EntityDataSerializers.VECTOR3);

    /** Only on the client, smoothed for the picture: how far the tip of the flame lags behind, where it looks, how grown it is. */
    public Vec3 sway = Vec3.ZERO, swayOld = Vec3.ZERO, gaze = new Vec3(0, 0, 1), gazeOld = gaze;
    public float grown, grownOld;
    /** Client, smoothed 0..1: how strongly it feels a lair, how angry it is. */
    public float chill, chillOld, anger, angerOld;
    private Vec3 drawn = Vec3.ZERO;
    /** Client: where the face is turned while the eyes look along {@link #gaze}, its feelings on the way from one to another, how sleepy it is. */
    public Vec3 face = gaze, faceOld = gaze;
    public WispFace feels = WispFace.of(WispFace.CALM), feelsOld = feels;
    public float doze, dozeOld, low, lowOld;

    /** Server: what is on its mind. */
    public final WispMoods.Mind mind = new WispMoods.Mind();

    public UUID owner;
    /** Trip for a gift: ticks left (0 = not on a trip) and where it goes. */
    public int fetchTicks;
    public Vec3 fetchAt;
    /** An order in hand: blocks still to take, whether it is wood, the foot of the tree, and what it has gathered. */
    public final java.util.ArrayDeque<BlockPos> job = new java.util.ArrayDeque<>();
    public boolean jobWood, jobCrop;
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
        entityData.define(HUE, 0);
        entityData.define(GLOW, 0);
        entityData.define(GREY, false);
        entityData.define(WEAR, 0);
        entityData.define(CARRY, ItemStack.EMPTY);
        entityData.define(MOOD, CALM);
        entityData.define(FEEL, WispFace.CALM);
        entityData.define(LOW, 0);
        entityData.define(LOOK, new Vector3f(NOWHERE));
        entityData.define(SCENT, new Vector3f());
    }

    public int wispLevel() {
        return entityData.get(LEVEL);
    }

    public void setWispLevel(int l) {
        entityData.set(LEVEL, l);
    }

    public int hue() {
        return entityData.get(HUE);
    }

    public void setHue(int kind) {
        entityData.set(HUE, kind);
    }

    public int glow() {
        return entityData.get(GLOW);
    }

    public void setGlow(int blocks) {
        entityData.set(GLOW, blocks);
    }

    public boolean isGrey() {
        return entityData.get(GREY);
    }

    public void setGrey(boolean grey) {
        entityData.set(GREY, grey);
    }

    /** A spark of its own fire. */
    public static ParticleOptions spark(int hue) {
        if (hue == WispHue.KEEPER) return ParticleTypes.SOUL_FIRE_FLAME;
        if (hue < WispHue.SHADOW) return ParticleTypes.SMALL_FLAME;
        int c = WispHue.main(hue);
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F), 0.7F);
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

    /** Counts of open skills by path, three bits each: Sense, Fervor, Ward. What stands on these paths depends on the class. */
    public static int learned(String kind, java.util.Collection<String> skills) {
        int all = 0;
        for (String id : skills) {
            WispTree.Skill s = WispTree.tree(kind).skill(id);
            if (s != null && s.path() != WispTree.Path.BLAZE) all += 1 << s.path().ordinal() * 3;
        }
        return all;
    }

    /** @param k 0..1, sent in steps of a twentieth */
    public void setLow(double k) {
        entityData.set(LOW, (int) Math.round(Math.max(0, Math.min(1, k)) * 20) * 5);
    }

    public int feel() {
        return entityData.get(FEEL);
    }

    public void setFeel(int f) {
        entityData.set(FEEL, f);
    }

    public int mood() {
        return entityData.get(MOOD);
    }

    public void setMood(int m) {
        entityData.set(MOOD, m);
    }

    /** Turns its face to the point, or to whoever is near for null. */
    public void lookAt(Vec3 at) {
        Vector3f v = at == null ? new Vector3f(NOWHERE) : at.toVector3f();
        if (v.distanceSquared(entityData.get(LOOK)) > 0.01F) entityData.set(LOOK, v);
    }

    public void setScent(Vec3 v) {
        Vector3f f = v.toVector3f();
        Vector3f was = entityData.get(SCENT);
        if (f.distanceSquared(was) > 0.0004F || f.lengthSquared() == 0 && was.lengthSquared() > 0) entityData.set(SCENT, f);
    }

    /** At work and in a fight the hand goes through it, to what is behind. */
    @Override
    public boolean isPickable() {
        return mood() == CALM && super.isPickable();
    }

    @Override
    public boolean skipAttackInteraction(net.minecraft.world.entity.Entity who) {
        if (!level().isClientSide) WispMoods.dodge(this);
        return true;
    }

    /** The whole flame leans to the lair and trembles, the more the nearer. */
    private Vec3 lean() {
        Vector3f s = entityData.get(SCENT);
        drawn = drawn.lerp(new Vec3(s.x, s.y, s.z), 0.08);
        double k = drawn.length();
        chillOld = chill;
        chill = (float) Math.min(1, k);
        angerOld = anger;
        anger += ((mood() == FIGHT ? 1 : 0) - anger) * 0.15F;
        double t = tickCount, shake = 0.02 * anger + 0.07 * k * k;
        Vec3 out = new Vec3(Math.sin(t * 2.3) * shake, 0, Math.cos(t * 1.9) * shake);
        if (k > 0.02) out = out.add(drawn.multiply(1, 0.5, 1).normalize().scale(0.13 + 0.27 * k));
        return out;
    }

    /** Its face goes after its eyes, but never so far that whoever is near sees only the back of its head: the eyes go the rest. */
    private Vec3 turned(Player near) {
        if (near == null) return gaze;
        double to = Math.atan2(near.getZ() - getZ(), near.getX() - getX()), look = Math.atan2(gaze.z, gaze.x);
        double off = Math.IEEEremainder(look - to, 2 * Math.PI), a = to + Math.max(-0.5, Math.min(0.5, off * 0.6));
        double flat = Math.sqrt(Math.max(0.05, 1 - gaze.y * gaze.y));
        return new Vec3(Math.cos(a) * flat, gaze.y * 0.6, Math.sin(a) * flat).normalize();
    }

    private void smooth() {
        swayOld = sway;
        gazeOld = gaze;
        grownOld = grown;
        Vec3 lag = new Vec3(xo - getX(), (yo - getY()) * 0.6, zo - getZ()).scale(3.2);
        lag = lag.add(lean());
        if (lag.length() > 0.45) lag = lag.normalize().scale(0.45);
        sway = sway.lerp(lag, 0.22);
        Vector3f look = entityData.get(LOOK);
        Player near = level().getNearestPlayer(this, 10);
        Vec3 to = look.y > -9000 ? new Vec3(look.x, look.y, look.z).subtract(position().add(0, 0.15, 0)) : near != null ? near.getEyePosition().subtract(position().add(0, 0.15, 0)) : getViewVector(1);
        if (to.lengthSqr() > 1.0E-4) {
            Vec3 next = gaze.lerp(to.normalize(), 0.3);
            // looking the opposite way: turn through the side, never through nothing
            gaze = next.lengthSqr() < 0.05 ? new Vec3(-gaze.z, 0, gaze.x) : next.normalize();
        }
        faceOld = face;
        Vec3 turn = turned(near);
        Vec3 now = face.lerp(turn, 0.3);
        face = now.lengthSqr() < 0.05 ? new Vec3(-face.z, 0, face.x) : now.normalize();
        feelsOld = feels;
        feels = feels.to(WispFace.of(feel()), 0.3F);
        dozeOld = doze;
        lowOld = low;
        low += (entityData.get(LOW) / 100F - low) * 0.12F;
        doze += ((feel() == WispFace.SLEEP ? 1 : 0) - doze) * 0.06F;
        grown = grown == 0 ? wispLevel() : grown + (wispLevel() + (mood() == FIGHT ? 0.6F : 0) - grown) * (mood() == FIGHT ? 0.2F : 0.05F);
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
            if (chill > 0.1F && random.nextFloat() < chill * 0.35F) {
                // sparks are drawn out of the flame, to where the lair is
                Vec3 go = drawn.normalize().scale(0.03 + 0.05 * chill);
                level().addParticle(chill > 0.5F || pale ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, getX(), getY() + 0.3, getZ(), go.x, go.y * 0.5 + 0.005, go.z);
            }
            if (random.nextInt(9) < 1 + lvl / 2) {
                level().addParticle(isGrey() ? ParticleTypes.SMOKE : pale && hue() < WispHue.SHADOW ? ParticleTypes.SOUL_FIRE_FLAME : spark(hue()),
                        getX() + (random.nextDouble() - 0.5) * 0.15, getY() + 0.36 + random.nextDouble() * 0.1, getZ() + (random.nextDouble() - 0.5) * 0.15, 0, 0.004, 0);
            }
            if (lvl >= 2 && !isGrey() && random.nextInt(6) == 0) {
                level().addParticle(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 0.15, getZ(), (random.nextDouble() - 0.5) * 0.02, 0.01, (random.nextDouble() - 0.5) * 0.02);
            }
            if (lvl >= 4 && !isGrey() && random.nextInt(4) == 0) {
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
