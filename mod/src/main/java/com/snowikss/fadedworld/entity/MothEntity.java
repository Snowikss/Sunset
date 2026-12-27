package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Beasts;
import com.snowikss.fadedworld.game.LightItems;
import com.snowikss.fadedworld.game.LureBowlBlock;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** SPOILERS. Mother Moth: she cannot help it, she has to go to the light. A burning bowl is a better light than a lantern in a hand. */
public class MothEntity extends BeastEntity {
    private static final byte CIRCLE = 2, TELL = 3, DIVE = 4, GUST = 5;
    private static final int DOWN_TICKS = 110;

    private float down, downOld, dive, diveOld, gust, gustOld;       // client
    private final List<BlockPos> bowls = new ArrayList<>();
    private final Set<UUID> hit = new HashSet<>();
    private BlockPos bowl;
    private UUID prey;
    private Vec3 aim = Vec3.ZERO;
    private double angle;
    private int dives;
    private boolean twice;

    public MothEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public Beasts.Kind kind() {
        return Beasts.Kind.MOTH;
    }

    @Override
    protected String greeting() {
        return "Наверху шуршит что-то очень большое.";
    }

    @Override
    protected String hint() {
        return "Чаши на полу пахнут маслом. Она всё время косится на них.";
    }

    @Override
    protected String guarded() {
        return "Пыль на крыльях гасит удары";
    }

    @Override
    protected String helpless() {
        return "Крылья опалены, бей!";
    }

    @Override
    public double heart() {
        return 0.9;
    }

    // ------------------------------------------------------------------ client

    @Override
    public void tick() {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
        if (!level().isClientSide) return;
        byte m = mood();
        downOld = down;
        diveOld = dive;
        gustOld = gust;
        down = slide(down, m == OPEN, 0.10F, 0.05F);
        dive = slide(dive, m == DIVE, 0.16F, 0.08F);
        gust = slide(gust, m == GUST || m == TELL, 0.10F, 0.07F);
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.WHITE_ASH, getX() + random.nextGaussian() * 1.8, getY() + 1 + random.nextGaussian(), getZ() + random.nextGaussian() * 1.8, 0, -0.03, 0);
    }

    public float downAmount(float partial) {
        return smooth(partial, downOld, down);
    }

    public float diveAmount(float partial) {
        return smooth(partial, diveOld, dive);
    }

    public float gustAmount(float partial) {
        return smooth(partial, gustOld, gust);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.5);
    }

    // ------------------------------------------------------------------ flight

    @Override
    public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) return;
        if (fading()) {
            move(MoverType.SELF, getDeltaMovement());
            return;
        }
        if (isOpen()) setDeltaMovement(getDeltaMovement().multiply(0.8, 1, 0.8).add(0, -0.06, 0));
        move(MoverType.SELF, getDeltaMovement());
        if (!isOpen()) setDeltaMovement(getDeltaMovement().scale(0.94));
        else if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
    }

    private void fly(Vec3 to, double speed, double turn) {
        Vec3 d = to.subtract(position());
        double n = d.length();
        Vec3 want = n < 0.05 ? Vec3.ZERO : d.scale(Math.min(speed, n * 0.3) / n);
        setDeltaMovement(getDeltaMovement().lerp(want, turn));
    }

    @Override
    protected void rest(ServerLevel level) {
        if (fading()) return;
        if (mood() != REST) mood(REST, 0);
        fly(middle(Math.max(2, tall - 5)), 0.2, 0.08);
        if (tickCount % 90 == 0) play(ModSounds.MOTH_FLUTTER.get(), 0.7F, 0.9F);
    }

    @Override
    protected void begun(ServerLevel level) {
        bowls.clear();
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-halfX, -1, -halfZ), home.offset(halfX, 4, halfZ))) if (level.getBlockState(p).getBlock() instanceof LureBowlBlock) bowls.add(p.immutable());
        mood(CIRCLE, 80);
        bowl = null;
        dives = 0;
        twice = false;
    }

    private static boolean burns(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof LureBowlBlock && s.getValue(LureBowlBlock.LIT);
    }

    private BlockPos burning(ServerLevel level) {
        BlockPos best = null;
        for (BlockPos p : bowls) if (burns(level, p) && (best == null || p.distToCenterSqr(position()) < best.distToCenterSqr(position()))) best = p;
        return best;
    }

    private ServerPlayer choose(List<ServerPlayer> players) {
        List<ServerPlayer> lit = players.stream().filter(LightItems::holdsLight).toList();
        List<ServerPlayer> of = lit.isEmpty() ? players : lit;
        return of.get(random.nextInt(of.size()));
    }

    @Override
    protected void fight(ServerLevel level, List<ServerPlayer> players) {
        switch (mood()) {
            case OPEN -> {
                if (tickCount % 4 == 0) level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8, getZ(), 3, 1.2, 0.2, 1.2, 0.01);
                if (moodLeft == 0) {
                    setDeltaMovement(0, 0.35, 0);
                    play(ModSounds.MOTH_FLUTTER.get(), 1.4F, 1.1F);
                    mood(CIRCLE, 70);
                }
            }
            case TELL -> {
                ServerPlayer p = prey(players);
                if (bowl == null && p != null && moodLeft > 6) aim = p.position().add(0, 0.4, 0);
                face(aim, 14);
                fly(position().add(0, 0.6, 0), 0.05, 0.2);
                if (moodLeft == 0) {
                    hit.clear();
                    mood(DIVE, 46);
                    play(ModSounds.MOTH_DIVE.get(), 1.5F, 1);
                    if (bowl == null) {     // it goes through the place where the prey stood
                        Vec3 on = aim.subtract(position()).multiply(1, 0, 1);
                        aim = inside(aim.add(on.normalize().scale(3.5)), 1.5);
                    }
                }
            }
            case DIVE -> dive(level, players);
            case GUST -> gust(level, players);
            default -> circle(level, players);
        }
    }

    private ServerPlayer prey(List<ServerPlayer> players) {
        for (ServerPlayer p : players) if (p.getUUID().equals(prey)) return p;
        return players.isEmpty() ? null : players.get(0);
    }

    private void circle(ServerLevel level, List<ServerPlayer> players) {
        angle += 0.035;
        double rx = Math.max(2, halfX - 4), rz = Math.max(2, halfZ - 4), up = Math.min(tall - 4, 5.5) + Math.sin(tickCount * 0.06) * 0.7;
        Vec3 to = middle(up).add(Math.cos(angle) * rx, 0, Math.sin(angle) * rz);
        fly(to, 0.34, 0.10);
        ServerPlayer near = players.stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElseThrow();
        face(near.position(), 7);
        if (tickCount % 30 == 0) play(ModSounds.MOTH_FLUTTER.get(), 1, 1);
        BlockPos fire = burning(level);
        if (fire != null && moodLeft > 14) moodLeft = 14;           // nothing else matters to her any more
        if (moodLeft > 0) return;
        if (fire == null && ++dives % 3 == 0) {
            mood(GUST, 70);
            play(ModSounds.MOTH_GUST.get(), 1.8F, 1);
            return;
        }
        bowl = fire;
        ServerPlayer p = choose(players);
        prey = p.getUUID();
        aim = fire != null ? Vec3.atBottomCenterOf(fire).add(0, 0.5, 0) : p.position();
        mood(TELL, fire != null ? 16 : 28 - 4 * lost());
        play(ModSounds.MOTH_TELL.get(), 1.5F, 1);
    }

    private void dive(ServerLevel level, List<ServerPlayer> players) {
        Vec3 d = aim.subtract(position());
        double n = d.length();
        if (n > 0.1) setDeltaMovement(getDeltaMovement().lerp(d.scale(Math.min(0.72, n) / n), 0.3));
        face(aim, 20);
        for (ServerPlayer p : players) {
            if (!hit.contains(p.getUUID()) && getBoundingBox().inflate(0.5, 0.2, 0.5).intersects(p.getBoundingBox())) {
                hit.add(p.getUUID());
                Vec3 push = getDeltaMovement().multiply(1, 0, 1).normalize().scale(0.8);
                strike(p, 9, push, 0.3);
            }
        }
        if (bowl != null && !burns(level, bowl)) bowl = null;
        if (bowl != null && (n < 1.5 || moodLeft == 0)) {
            burn(level);
            return;
        }
        if (moodLeft > 0 && n >= 1.2 && !horizontalCollision) return;
        twice = !twice && lost() > 0 && burning(level) == null;        // wounded, she turns round and comes again
        if (twice) {
            mood(TELL, 20);
            play(ModSounds.MOTH_TELL.get(), 1.2F, 1.2F);
        } else mood(CIRCLE, 60 + random.nextInt(40) - 12 * lost());
    }

    private void burn(ServerLevel level) {
        LureBowlBlock.spend(level, bowl);
        Vec3 at = Vec3.atCenterOf(bowl);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.5, at.z, 50, 0.8, 0.5, 0.8, 0.06);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.8, at.z, 24, 0.8, 0.5, 0.8, 0.03);
        play(ModSounds.MOTH_BURN.get(), 2, 1);
        shake(level, 0.5F);
        bruise(getMaxHealth() * 0.03F);
        bowl = null;
        Vec3 off = middle(0).subtract(position()).multiply(1, 0, 1);
        if (off.lengthSqr() > 0.01) setDeltaMovement(off.normalize().scale(0.3).add(0, 0.12, 0));
        mood(OPEN, DOWN_TICKS);
    }

    /** From the middle of the hall she raises a wind: it puts bowls out and pushes everybody to the walls. */
    private void gust(ServerLevel level, List<ServerPlayer> players) {
        fly(middle(Math.min(tall - 4, 4)), 0.4, 0.15);
        face(position().add(Vec3.directionFromRotation(0, getYRot() + 40)), 6);
        if (moodLeft < 56) {
            for (ServerPlayer p : players) {
                Vec3 d = p.position().subtract(position()).multiply(1, 0, 1);
                double n = Math.max(1, d.length());
                p.push(d.x / n * 0.055, 0, d.z / n * 0.055);
                p.hurtMarked = true;
            }
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                level.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * 2, home.getY() + 0.4 + random.nextDouble(), getZ() + Math.sin(a) * 2, 0, Math.cos(a), 0.02, Math.sin(a), 0.5);
            }
            if (moodLeft == 40) for (BlockPos p : bowls) if (burns(level, p)) LureBowlBlock.spend(level, p);
        }
        if (moodLeft == 0) mood(CIRCLE, 90);
    }

    /** A flash in a hand is a light too: she comes for it. */
    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        super.onLightFlash(source, damage);
        if (mood() == CIRCLE) {
            prey = source.getUUID();
            moodLeft = Math.min(moodLeft, 10);
        }
    }

    @Override
    protected void crumble(ServerLevel level, int t) {
        // down for a moment, then something lifts her one last time
        setDeltaMovement(0, t < 22 ? -0.14 : Math.min(0.055, (t - 22) * 0.004), 0);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.8, getZ(), 14, 1.6, 0.4, 1.6, 0.02);
        if (t > 15) level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 0.8, getZ(), 2 + t / 30, 1.3, 0.3, 1.3, 0.02);
    }

    /** Hundreds of small wings fly up, the pale dust comes down for a long time. */
    @Override
    protected void burst(ServerLevel level, Vec3 c) {
        play(ModSounds.MOTH_GONE.get(), 2.5F, 1);
        for (int i = 0; i < 90; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble();
            level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r * 1.6, c.y + random.nextGaussian() * 0.3, c.z + Math.sin(a) * r * 1.6, 0, Math.cos(a) * (0.05 + r * 0.16), 0.05 + random.nextDouble() * 0.16, Math.sin(a) * (0.05 + r * 0.16), 1);
        }
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 40, 1.4, 0.3, 1.4, 0.08);
        level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 2, c.z, 400, 4, 1.8, 4, 0.02);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.MOTH_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MOTH_DEATH.get();
    }
}
