package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Ambience;
import com.snowikss.fadedworld.game.Beasts;
import com.snowikss.fadedworld.game.Crowd;
import com.snowikss.fadedworld.game.Finale;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. The one who waits at the end of the Epoch. What went out long ago cannot bear the old bowls burning around it:
 * when enough of them are lit it kneels. Every quarter of its life it stands up again and has learnt one more thing.
 */
public class ExtinctEntity extends BeastEntity {
    private static final double HEALTH = 240;
    private static final byte WALK = 2, SWEEP = 3, SLAM = 4, DRAW = 5, RAIN = 6;
    private static final int KNEELS = 170, SWEEP_TELL = 26, SLAM_TELL = 34, DRAW_TELL = 84, RAIN_TELL = 24, RAIN_FALLS = 34;
    private static final double PACE = 0.62, WAVE_SPEED = 0.42, WAVE_FAR = 17, REACH = 5.6;

    private float raise, raiseOld, both, bothOld, daze, dazeOld, draw, drawOld, struck, struckOld;    // client

    private int nextSweep, nextBig, nextDraw, big;
    /** The ring on the floor: where it began and how far it is, or null. */
    private Vec3 wave;
    private double waveAt;
    private final Set<UUID> waveHit = new HashSet<>();
    private final List<Vec3> marks = new ArrayList<>();
    private int marksLeft;
    /** It stands up when its life falls to this. */
    private float floor;

    public ExtinctEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 200;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return BeastEntity.createAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.FOLLOW_RANGE, 60);
    }

    @Override
    protected double life() {
        return HEALTH;
    }

    @Override
    protected double company(int fighters) {
        return Crowd.finaleLife(fighters);
    }

    /** It is not one of the beasts with a hall in the world. */
    @Override
    public Beasts.Kind kind() {
        return null;
    }

    @Override
    protected String greeting() {
        return "Оно повернулось к тебе. Чаши вокруг ещё помнят огонь.";
    }

    @Override
    protected String hint() {
        return "Постой рядом с погасшей чашей: она загорится. Когда чаш хватит, оно не устоит.";
    }

    // ------------------------------------------------------------------ client

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte m = mood();
        raiseOld = raise;
        bothOld = both;
        dazeOld = daze;
        drawOld = draw;
        struckOld = struck;
        raise = slide(raise, m == SWEEP, 0.08F, 0.10F);
        both = slide(both, m == SLAM || m == RAIN, 0.06F, 0.16F);
        daze = slide(daze, m == OPEN, 0.08F, 0.05F);
        draw = slide(draw, m == DRAW, 0.05F, 0.08F);
        struck = Math.max(0, struck - 0.07F);
        if (m == DRAW && draw > 0.3F) for (int i = 0; i < 4; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 5 + random.nextDouble() * 9;
            Vec3 from = position().add(Math.cos(a) * r, random.nextDouble() * 4, Math.sin(a) * r), to = sun().subtract(from);
            level().addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, to.x * 0.09, to.y * 0.09, to.z * 0.09);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 70) struck = struckOld = 1;
        else super.handleEntityEvent(id);
    }

    public float raiseAmount(float partial) {
        return smooth(partial, raiseOld, raise);
    }

    public float bothAmount(float partial) {
        return smooth(partial, bothOld, both);
    }

    public float dazeAmount(float partial) {
        return smooth(partial, dazeOld, daze);
    }

    public float drawAmount(float partial) {
        return smooth(partial, drawOld, draw);
    }

    public float struckAmount(float partial) {
        return struckOld + (struck - struckOld) * partial;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5);
    }

    /** The black sun in its ribs. */
    public Vec3 sun() {
        return position().add(0, heart(), 0);
    }

    @Override
    public double heart() {
        return 3.6;
    }

    @Override
    public float drawn() {
        return 1.7F;
    }

    @Override
    protected String guarded() {
        return "Удары вязнут в шлаке";
    }

    @Override
    protected String helpless() {
        return "На коленях, бей!";
    }

    // ------------------------------------------------------------------ the fight

    /** How many quarters of its life are gone, 0 to 3. */
    private int learnt() {
        return Math.max(0, Math.min(3, (int) ((1 - getHealth() / getMaxHealth()) * 4 + 0.001)));
    }

    @Override
    protected void rest(ServerLevel level) {
        if (fading()) return;
        if (mood() != REST) mood(REST, 0);
        wave = null;
        marks.clear();
        if (distanceToSqr(middle(0)) > 4 && tickCount % 10 == 0) getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, PACE);
    }

    @Override
    protected void begun(ServerLevel level) {
        wave = null;
        marks.clear();
        if (!fighting()) return;
        mood(WALK, 0);
        nextSweep = tickCount + 40;
        nextBig = tickCount + 110;
        nextDraw = tickCount + 260;
        play(ModSounds.EXTINCT_WAKE.get(), 2.5F, 1);
        shake(level, 0.5F);
    }

    /** Whoever comes back finds it as wounded as they left it, up to the last quarter it has stood up in. */
    @Override
    protected float restored() {
        return (4 - learnt()) / 4F;
    }

    @Override
    protected void fight(ServerLevel level, List<ServerPlayer> players) {
        moveWave(level, players);
        moveMarks(level, players);
        ServerPlayer near = nearest(players);
        switch (mood()) {
            case OPEN -> {
                getNavigation().stop();
                if (tickCount % 4 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), sun().y - 1.6, getZ(), 3, 0.6, 0.5, 0.6, 0.03);
                if (moodLeft == 0) rise(level);
            }
            case SWEEP -> {
                getNavigation().stop();
                if (moodLeft > 10) face(near.position(), 6);
                if (moodLeft == 4) sweep(level, players);
                if (moodLeft == 0) mood(WALK, 0);
            }
            case SLAM -> {
                getNavigation().stop();
                if (moodLeft == 5) slam(level);
                if (moodLeft == 0) mood(WALK, 0);
            }
            case RAIN -> {
                getNavigation().stop();
                if (moodLeft == 4) mark(level, players);
                if (moodLeft == 0) mood(WALK, 0);
            }
            case DRAW -> inhale(level, players);
            default -> walk(level, near, players.size());
        }
    }

    private ServerPlayer nearest(List<ServerPlayer> players) {
        ServerPlayer best = players.get(0);
        for (ServerPlayer p : players) if (distanceToSqr(p) < distanceToSqr(best)) best = p;
        return best;
    }

    private void walk(ServerLevel level, ServerPlayer near, int keepers) {
        double d = Math.sqrt(distanceToSqr(near));
        int learnt = learnt();
        if (learnt >= 2 && tickCount >= nextDraw && wave == null) {
            mood(DRAW, DRAW_TELL);
            nextDraw = tickCount + 460;
            nextBig = Math.max(nextBig, tickCount + DRAW_TELL + 60);
            play(ModSounds.EXTINCT_DRAW.get(), 2.6F, 1);
            return;
        }
        if (tickCount >= nextBig && wave == null) {
            boolean rain = learnt >= 1 && big++ % 2 == 0;
            mood(rain ? RAIN : SLAM, rain ? RAIN_TELL : SLAM_TELL);
            nextBig = tickCount + Crowd.finaleRest(keepers) - (learnt >= 3 ? 40 : 0);
            play(ModSounds.EXTINCT_TELL.get(), 2, rain ? 1.15F : 0.9F);
            return;
        }
        if (d < REACH - 1.2 && tickCount >= nextSweep) {
            mood(SWEEP, SWEEP_TELL);
            nextSweep = tickCount + 62;
            play(ModSounds.EXTINCT_TELL.get(), 1.4F, 1.25F);
            return;
        }
        if (d < 3) {
            getNavigation().stop();
            face(near.position(), 5);
        } else if (tickCount % 8 == 0 || getNavigation().isDone()) getNavigation().moveTo(near, PACE);
    }

    private void sweep(ServerLevel level, List<ServerPlayer> players) {
        level.broadcastEntityEvent(this, (byte) 70);
        play(ModSounds.EXTINCT_SWEEP.get(), 1.6F, 1);
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        for (int i = -4; i <= 4; i++) {
            Vec3 q = position().add(ahead.yRot(i * 0.22F).scale(REACH - 1));
            level.sendParticles(ParticleTypes.LARGE_SMOKE, q.x, q.y + 1.2, q.z, 2, 0.2, 0.3, 0.2, 0.01);
        }
        for (ServerPlayer p : players) {
            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() < REACH && (to.length() < 1.6 || to.normalize().dot(ahead) > 0.1) && p.getY() - getY() < 4) strike(p, 6, ahead.scale(0.8), 0.32);
        }
    }

    /** Both hands come down and a ring runs over the floor. It can be jumped over, and stone stops it. */
    private void slam(ServerLevel level) {
        level.broadcastEntityEvent(this, (byte) 70);
        play(ModSounds.EXTINCT_SLAM.get(), 2.6F, 1);
        shake(level, 0.7F);
        wave = position().add(Vec3.directionFromRotation(0, getYRot()).scale(2));
        waveAt = 1;
        waveHit.clear();
    }

    private void moveWave(ServerLevel level, List<ServerPlayer> players) {
        if (wave == null) return;
        waveAt += WAVE_SPEED;
        if (waveAt > WAVE_FAR) {
            wave = null;
            return;
        }
        int n = (int) (waveAt * 5);
        for (int i = 0; i < n; i++) {
            double a = (i + tickCount % 2 * 0.5) * Math.PI * 2 / n;
            far(level, players, i % 3 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LARGE_SMOKE, wave.add(Math.cos(a) * waveAt, 0.25, Math.sin(a) * waveAt), 1, 0.03);
        }
        for (ServerPlayer p : players) {
            Vec3 to = p.position().subtract(wave).multiply(1, 0, 1);
            if (Math.abs(to.length() - waveAt) > 0.65 || p.getY() > home.getY() + 0.45 || waveHit.contains(p.getUUID()) || !sees(level, wave.add(0, 0.6, 0), p.position().add(0, 0.6, 0))) continue;
            waveHit.add(p.getUUID());
            strike(p, 5, to.normalize().scale(0.5), 0.42);
        }
    }

    /** The lanterns are shaken out: something falls where everybody stands now, and at a few places more. */
    private void mark(ServerLevel level, List<ServerPlayer> players) {
        level.broadcastEntityEvent(this, (byte) 70);
        marks.clear();
        for (ServerPlayer p : players) marks.add(new Vec3(p.getX(), home.getY(), p.getZ()));
        for (int i = 0; i < Crowd.finaleRain(players.size()) + 2 * learnt(); i++) {
            Vec3 by = players.get(random.nextInt(players.size())).position();
            marks.add(inside(new Vec3(by.x + (random.nextDouble() - 0.5) * 12, home.getY(), by.z + (random.nextDouble() - 0.5) * 12), 3));
        }
        marksLeft = RAIN_FALLS;
    }

    private void moveMarks(ServerLevel level, List<ServerPlayer> players) {
        if (marks.isEmpty()) return;
        marksLeft--;
        for (Vec3 m : marks) {
            for (int i = 0; i < 5; i++) {
                double a = tickCount * 0.21 + i * Math.PI * 2 / 5;
                far(level, players, ParticleTypes.SOUL_FIRE_FLAME, m.add(Math.cos(a) * 1.8, 0.15, Math.sin(a) * 1.8), 1, 0.01);
            }
            far(level, players, ParticleTypes.SMOKE, m.add(0, 0.5 + marksLeft * 0.3, 0), 2, 0.12);
        }
        if (marksLeft > 0) return;
        for (Vec3 m : marks) {
            far(level, players, ParticleTypes.EXPLOSION, m.add(0, 0.6, 0), 1, 0);
            far(level, players, ParticleTypes.SOUL, m.add(0, 0.6, 0), 8, 0.7);
            level.playSound(null, m.x, m.y, m.z, ModSounds.EXTINCT_SWEEP.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.1F, 0.7F);
        }
        for (ServerPlayer p : players) {
            for (Vec3 m : marks) if (p.position().subtract(m).horizontalDistance() < 1.9 && p.getY() < m.y + 2.5) {
                strike(p, 5, Vec3.ZERO, 0.4);
                break;
            }
        }
        marks.clear();
    }

    /** The sun inside pulls everything to itself. Behind stone it has no hold. */
    private void inhale(ServerLevel level, List<ServerPlayer> players) {
        getNavigation().stop();
        if (moodLeft < DRAW_TELL - 24 && moodLeft > 0) for (ServerPlayer p : players) {
            Vec3 to = position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() < 2.4 || !sees(level, sun(), p.getEyePosition())) continue;
            Vec3 pull = to.normalize().scale(p.isCrouching() ? 0.035 : 0.065);
            p.push(pull.x, 0, pull.z);
            p.hurtMarked = true;
        }
        if (moodLeft > 0) return;
        play(ModSounds.EXTINCT_SLAM.get(), 2.4F, 0.75F);
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, blockPosition(), 9, 48);
        for (ServerPlayer p : players) {
            if (distanceToSqr(p) > 7.5 * 7.5 || !sees(level, sun(), p.getEyePosition())) continue;
            strike(p, 8, p.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.2), 0.4);
        }
        mood(WALK, 0);
    }

    private boolean sees(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private static void far(ServerLevel level, List<ServerPlayer> players, ParticleOptions what, Vec3 at, int n, double spread) {
        for (ServerPlayer p : players) level.sendParticles(p, what, true, at.x, at.y, at.z, n, spread, spread, spread, 0.01);
    }

    // ------------------------------------------------------------------ the light brings it down

    /** Enough bowls burn: it falls on its knees. @return false if it is down already */
    public boolean dazzle(ServerLevel level) {
        if (isOpen() || fading() || !fighting()) return false;
        wave = null;
        marks.clear();
        floor = getMaxHealth() * (3 - learnt()) / 4F;
        getNavigation().stop();
        play(ModSounds.EXTINCT_KNEEL.get(), 2.6F, 1);
        shake(level, 0.6F);
        mood(OPEN, KNEELS);
        return true;
    }

    private void rise(ServerLevel level) {
        mood(WALK, 0);
        nextSweep = tickCount + 50;
        nextBig = tickCount + 60;
        nextDraw = Math.max(nextDraw, tickCount + 160);
        play(ModSounds.EXTINCT_WAKE.get(), 2.2F, 1.1F);
        Vec3 c = position();
        for (ServerPlayer p : guests(level)) {
            if (p.distanceToSqr(c) > 36) continue;
            Vec3 away = p.position().subtract(c).multiply(1, 0, 1).normalize();
            p.push(away.x * 0.9, 0.3, away.z * 0.9);
            p.hurtMarked = true;
        }
    }

    /** One kneeling costs it no more than a quarter, however sharp the blade is. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean guarded = isOpen() && !fading() && floor > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (guarded) amount = Math.min(amount, Math.max(0, getHealth() - floor) / softness());
        boolean done = super.hurt(source, amount);
        if (done && guarded && getHealth() <= floor + 0.05F && level() instanceof ServerLevel level) {
            setHealth(floor);
            rise(level);
        }
        return done;
    }

    @Override
    protected void reward(ServerLevel level, Set<UUID> fighters) {
        Finale.won(level, this, fighters);
    }

    /** The coal in its chest catches fire for the last time, then the light leaves it. */
    @Override
    protected void crumble(ServerLevel level, int t) {
        Vec3 h = sun();
        level.sendParticles(ParticleTypes.ASH, getX(), getY() + 2, getZ(), 16, 1, 1.4, 1, 0.02);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), h.x, h.y - 1.4, h.z, 2 + t / 6, 0.3 + t * 0.012, 0.3 + t * 0.012, 0.3 + t * 0.012, 0.03);
        if (t % 16 == 0) level.broadcastEntityEvent(this, (byte) 70);
    }

    /** The crown comes apart and the coal inside is free. */
    @Override
    protected void burst(ServerLevel level, Vec3 c) {
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, blockPosition(), 20, 64);
        for (var s : List.of(net.minecraft.world.level.block.Blocks.GILDED_BLACKSTONE, net.minecraft.world.level.block.Blocks.BLACKSTONE, net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s.defaultBlockState()), c.x, c.y, c.z, 90, 0.9, 1.6, 0.9, 0.35);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 1, c.z, 400, 4, 2, 4, 0.02);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.EXTINCT_STEP.get(), 1.3F, 0.92F + random.nextFloat() * 0.12F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.EXTINCT_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.EXTINCT_DEATH.get();
    }
}
