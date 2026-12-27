package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Ambience;
import com.snowikss.fadedworld.game.Beasts;
import com.snowikss.fadedworld.game.LightFolk;
import com.snowikss.fadedworld.game.Rescue;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. A rare beast with a hall of its own. It fights only inside the hall, is hard to hurt until it makes its mistake,
 * and begins anew when everybody has left. Not saved with the world: game/Beasts puts it back.
 */
public abstract class BeastEntity extends DarkMonster {
    private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> COURSE = SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.BYTE);
    private static final byte CALM = 0, FIGHTS = 1, FALLS = 2;
    private static final double HEALTH = 420, MOST_LIFE = 1024;     // the game knows no attribute above that
    /** From the last blow to the burst of light, in ticks. */
    public static final int FALL = 78;
    /** In every beast mood 0 is rest and mood 1 is lying helpless. */
    public static final byte REST = 0, OPEN = 1;

    protected BlockPos home;
    protected int halfX = 10, halfZ = 10, tall = 10;
    protected int moodLeft, sinceOpen;
    private final ServerBossEvent bar;
    private final Set<UUID> fighters = new HashSet<>();
    private boolean fighting;
    private int seen, empty, fading;
    private int falling;        // client
    /** What it cannot fall below while it lies open this time; 0: nothing holds it. */
    private float floor;
    /** Life beyond what the attribute can hold: every wound counts so many times less. */
    private float thick = 1;

    protected BeastEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 60;
        setMaxUpStep(1.1F);
        bar = new ServerBossEvent(getType().getDescription(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public abstract Beasts.Kind kind();

    protected abstract void rest(ServerLevel level);

    protected abstract void fight(ServerLevel level, List<ServerPlayer> players);

    /** The fight starts, or everybody has gone. */
    protected void begun(ServerLevel level) {}

    /** What whispers to those who have not understood the hall yet. */
    protected abstract String greeting();

    protected abstract String hint();

    /** Its life against one player. */
    protected double life() {
        return HEALTH;
    }

    /** How much more life it has against this many, one is 1. */
    protected double company(int fighters) {
        return 1 + 0.7 * (fighters - 1);
    }

    /** The part of its life it has again after everybody has gone. */
    protected float restored() {
        return 1;
    }

    protected void reward(ServerLevel level, Set<UUID> fighters) {
        Beasts.gifts(level, this, fighters);
    }

    /** Under the name on the bar: why the blows do so little, and that now they do. */
    protected abstract String guarded();

    protected abstract String helpless();

    public void settle(BlockPos at, int hx, int hz, int h) {
        home = at;
        halfX = hx;
        halfZ = hz;
        tall = h;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOOD, REST);
        entityData.define(COURSE, CALM);
    }

    /** Known to the client too: the fight goes on. */
    public boolean fights() {
        return entityData.get(COURSE) == FIGHTS;
    }

    public boolean falls() {
        return entityData.get(COURSE) == FALLS;
    }

    /** Client: how much of the body has turned to light, 0 to 1. */
    public float fallen(float partial) {
        return falls() ? Math.min(1, (falling + partial) / FALL) : 0;
    }

    /** The middle of the body above the feet. */
    public abstract double heart();

    /** How much larger than its model it is drawn. */
    public float drawn() {
        return 1;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) falling = falls() ? falling + 1 : 0;
    }

    public byte mood() {
        return entityData.get(MOOD);
    }

    protected void mood(byte m, int ticks) {
        entityData.set(MOOD, m);
        moodLeft = ticks;
        if (m == OPEN) {
            sinceOpen = 0;
            floor = getMaxHealth() * (parts() - 1 - lost()) / parts();
        }
    }

    /** In how many falls it can be brought down at best. */
    protected int parts() {
        return 3;
    }

    /** How many of these parts are gone, from 0 to parts() - 1: the fewer are left, the angrier it is. */
    protected int lost() {
        return Math.max(0, Math.min(parts() - 1, (int) ((1 - getHealth() / getMaxHealth()) * parts() + 0.001)));
    }

    /** It has lost its part and does not lie there any longer. */
    protected void rouse(ServerLevel level) {
        moodLeft = 1;
        shake(level, 0.5F);
    }

    /** Tests: the next blow in the open is the last one. */
    public void spend() {
        setHealth(1);
        floor = 0;
    }

    public boolean isOpen() {
        return mood() == OPEN;
    }

    // ------------------------------------------------------------------ the hall

    protected AABB hall() {
        return new AABB(home).inflate(halfX, 0, halfZ).expandTowards(0, tall, 0).expandTowards(0, -1.5, 0);
    }

    protected Vec3 middle(double up) {
        return new Vec3(home.getX() + 0.5, home.getY() + up, home.getZ() + 0.5);
    }

    protected Vec3 inside(Vec3 v, double margin) {
        double x = Math.max(margin, halfX - margin), z = Math.max(margin, halfZ - margin);
        return new Vec3(Math.max(home.getX() + 0.5 - x, Math.min(home.getX() + 0.5 + x, v.x)), v.y, Math.max(home.getZ() + 0.5 - z, Math.min(home.getZ() + 0.5 + z, v.z)));
    }

    private static boolean counts(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Rescue.isFallen(p.getUUID());
    }

    protected List<ServerPlayer> guests(ServerLevel level) {
        return level.getEntitiesOfClass(ServerPlayer.class, hall(), BeastEntity::counts);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (fading > 0) {
            fade(level);
            return;
        }
        if (home == null) home = blockPosition();
        List<ServerPlayer> in = guests(level);
        if (!fighting) {
            seen = in.isEmpty() ? 0 : seen + 1;
            boolean close = in.stream().anyMatch(p -> p.distanceToSqr(middle(1)) < 49);
            if (seen > 0 && (close && seen > 20 || seen > 90)) begin(level, in);
            else {
                rest(level);
                return;
            }
        }
        for (ServerPlayer p : in) if (fighters.add(p.getUUID())) grow();
        if (tickCount % 10 == 0) {
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!in.contains(p)) bar.removePlayer(p);
            in.forEach(bar::addPlayer);
        }
        bar.setName(getType().getDescription().copy().append(" · " + (isOpen() ? helpless() : guarded())));
        bar.setColor(isOpen() ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PURPLE);
        bar.setProgress(Math.max(0, Math.min(1, getHealth() / getMaxHealth())));
        if (in.isEmpty()) {
            if (++empty > 260) calm(level);
            else rest(level);
            return;
        }
        empty = 0;
        if (moodLeft > 0) moodLeft--;
        if (++sinceOpen == 900 || sinceOpen == 2600) in.forEach(p -> p.displayClientMessage(LightFolk.quiet(hint()), true));
        fight(level, in);
    }

    private void begin(ServerLevel level, List<ServerPlayer> in) {
        fighting = true;
        entityData.set(COURSE, FIGHTS);
        shake(level, 0.6F);
        empty = sinceOpen = 0;
        fighters.clear();
        in.forEach(p -> p.displayClientMessage(LightFolk.quiet(greeting()), true));
        begun(level);
    }

    /** One more player: more life, the wounds stay as they are. */
    private void grow() {
        float part = getHealth() / getMaxHealth();
        grown(life() * company(fighters.size()));
        setHealth(getMaxHealth() * part);
    }

    private void grown(double life) {
        int left = Math.round(floor / getMaxHealth() * parts());
        life *= com.snowikss.fadedworld.Config.BOSS_LIFE.get();
        thick = (float) Math.max(1, life / MOST_LIFE);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(MOST_LIFE, life));
        if (floor > 0) floor = getMaxHealth() * left / parts();
    }

    private void calm(ServerLevel level) {
        float part = restored();
        fighting = false;
        entityData.set(COURSE, CALM);
        seen = empty = 0;
        fighters.clear();
        bar.removeAllPlayers();
        grown(life());
        setHealth(getMaxHealth() * part);
        mood(REST, 0);
        begun(level);
    }

    public boolean fighting() {
        return fighting;
    }

    // ------------------------------------------------------------------ wounds

    /** What gets through: little, until it lies open. */
    public float softness() {
        return isOpen() ? 1.5F : 0.2F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (fading > 0 || !(source.getEntity() instanceof Player p) || home != null && !hall().inflate(1).contains(p.position())) return false;
        boolean done = super.hurt(source, amount * softness());
        if (done && isOpen() && fading == 0 && floor > 0 && moodLeft > 1 && getHealth() <= floor + 0.05F && level() instanceof ServerLevel here) {
            setHealth(floor);
            rouse(here);
        }
        return done;
    }

    /** How much of a wound counts, when everything that makes blows stronger has been added. */
    public float limit(float amount) {
        float k = softness(), a = com.snowikss.fadedworld.game.Might.tame(amount / k) * k / thick;
        return isOpen() && floor > 0 ? Math.min(a, Math.max(0, getHealth() - floor)) : a;
    }

    /** Its own mistake costs it something too. */
    protected void bruise(float amount) {
        setHealth(Math.max(1, getHealth() - amount));
    }

    /** One blow of the beast. */
    protected boolean strike(LivingEntity e, float amount, Vec3 push, double up) {
        if (!e.hurt(damageSources().mobAttack(this), amount * (1 + 0.15F * lost()))) return false;
        e.push(push.x, up, push.z);
        e.hurtMarked = true;
        return true;
    }

    @Override
    public void die(DamageSource source) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.die(source);
            return;
        }
        if (fading > 0) return;
        // Everything falls silent; the light it has swallowed breaks out, eats the body and leaves the gifts.
        setHealth(1);
        fading = 1;
        entityData.set(COURSE, FALLS);
        mood(OPEN, 0);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop();
        ServerLevel here = (ServerLevel) level();
        Ambience.fx(here, FxPacket.Kind.HUSH, blockPosition(), 5, 40);
        shake(here, 1);
        play(getDeathSound(), 2.5F, 1);
        if (source.getEntity() instanceof ServerPlayer p) fighters.add(p.getUUID());
        bar.removeAllPlayers();
        Beasts.slain((ServerLevel) level(), this);
    }

    protected abstract void crumble(ServerLevel level, int t);

    /** The burst: the last sound, and what is left of it in the air. */
    protected abstract void burst(ServerLevel level, Vec3 heart);

    private void fade(ServerLevel level) {
        rest(level);
        crumble(level, ++fading);
        Vec3 heart = position().add(0, heart(), 0);
        if (fading > 20 && fading % 2 == 0) {
            // light is drawn in from all around, faster and faster
            for (int i = 0; i < 1 + fading / 20; i++) {
                Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize().scale(3 + random.nextDouble() * 2), in = out.scale(-0.055);
                level.sendParticles(ModParticles.LIGHT_MOTE.get(), heart.x + out.x, heart.y + out.y, heart.z + out.z, 0, in.x, in.y, in.z, 1);
            }
        }
        if (fading % 12 == 0) shake(level, 0.1F + fading * 0.004F);
        if (fading < FALL) return;
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), heart.x, heart.y, heart.z, 160, 0.5, 0.5, 0.5, 0.35);
        level.sendParticles(ParticleTypes.FLASH, heart.x, heart.y, heart.z, 1, 0, 0, 0, 0);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, BlockPos.containing(heart), 14, 48);
        shake(level, 1.2F);
        burst(level, heart);
        reward(level, fighters);
        for (UUID id : fighters) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) com.snowikss.fadedworld.game.Foes.written(p, this);
        }
        discard();
    }

    public boolean fading() {
        return fading > 0;
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    // ------------------------------------------------------------------ small things

    protected void play(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 1.5, getZ(), sound, SoundSource.HOSTILE, volume, pitch * (0.96F + random.nextFloat() * 0.08F));
    }

    protected void shake(ServerLevel level, float strength) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(28))) Net.to(p, new FxPacket(FxPacket.Kind.RUMBLE, blockPosition(), strength));
    }

    protected void face(Vec3 at, float step) {
        float want = (float) Math.toDegrees(Math.atan2(at.z - getZ(), at.x - getX())) - 90;
        setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), want, step));
        yBodyRot = yHeadRot = getYRot();
    }

    protected static float slide(float now, boolean on, float up, float down) {
        return Math.max(0, Math.min(1, now + (on ? up : -down)));
    }

    protected static float smooth(float partial, float old, float now) {
        float k = old + (now - old) * partial;
        return k * k * (3 - 2 * k);
    }

    /** A Dark lantern does not hide anybody here: it is the beast's own house. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return target.canBeSeenAsEnemy();
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        hurt(damageSources().playerAttack(source), damage);
    }

    @Override
    public void applyDarknessStage(int stage) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void checkDespawn() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    protected boolean canRide(net.minecraft.world.entity.Entity e) {
        return false;
    }
}
