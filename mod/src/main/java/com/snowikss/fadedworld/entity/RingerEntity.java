package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Ambience;
import com.snowikss.fadedworld.game.Beasts;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** SPOILERS. The Deaf Ringer sees nobody and feels every step. A struck bell calls him louder than anything, and he does not stop in time. */
public class RingerEntity extends BeastEntity {
    private static final byte WALK = 2, SWING = 3, TOLL = 4, AIM = 5, CHARGE = 6;
    private static final int DAZED_TICKS = 105, TOLL_EVERY = 620, STRIKE = 34, TRUST = 900;
    private static final double PACE = 0.72;

    private float raise, raiseOld, struck, struckOld, daze, dazeOld, charge, chargeOld;    // client
    private final Map<BlockPos, Integer> bells = new HashMap<>();       // bell -> until when he does not believe it
    private final Map<UUID, Vec3> steps = new HashMap<>();
    private Vec3 heard;
    private BlockPos calling;
    private int heardAt, nextToll, strikes, ran, nextCharge;
    private Vec3 way = Vec3.ZERO;
    private boolean hitOnce, again;

    public RingerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected double life() {
        return 460;
    }

    @Override
    public Beasts.Kind kind() {
        return Beasts.Kind.RINGER;
    }

    @Override
    protected String greeting() {
        return "Здесь кто-то стоит. Кажется, он слушает пол.";
    }

    @Override
    protected String hint() {
        return "Он идёт на шум. Колокол громче любых шагов.";
    }

    @Override
    protected String guarded() {
        return "Железо держит удар";
    }

    @Override
    protected String helpless() {
        return "Оглушён, бей!";
    }

    @Override
    public double heart() {
        return 2;
    }

    // ------------------------------------------------------------------ client

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte m = mood();
        raiseOld = raise;
        struckOld = struck;
        dazeOld = daze;
        chargeOld = charge;
        raise = slide(raise, m == SWING || m == TOLL, 0.09F, 0.12F);
        struck = Math.max(0, struck - 0.05F);
        daze = slide(daze, m == OPEN, 0.14F, 0.05F);
        charge = slide(charge, m == AIM || m == CHARGE, 0.10F, 0.10F);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 70) struck = struckOld = 1;
        else super.handleEntityEvent(id);
    }

    public float raiseAmount(float partial) {
        return smooth(partial, raiseOld, raise);
    }

    public float struckAmount(float partial) {
        return struckOld + (struck - struckOld) * partial;
    }

    public float dazeAmount(float partial) {
        return smooth(partial, dazeOld, daze);
    }

    public float chargeAmount(float partial) {
        return smooth(partial, chargeOld, charge);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5);
    }

    // ------------------------------------------------------------------ hearing

    @Override
    protected void rest(ServerLevel level) {
        if (fading()) return;
        if (mood() != REST) mood(REST, 0);
        if (distanceToSqr(middle(0)) > 4 && tickCount % 10 == 0) getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, PACE);
        heard = null;
    }

    @Override
    protected void begun(ServerLevel level) {
        bells.clear();
        steps.clear();
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-halfX, -1, -halfZ), home.offset(halfX, Math.min(tall, 8), halfZ))) if (level.getBlockState(p).getBlock() instanceof BellBlock) bells.put(p.immutable(), 0);
        nextToll = tickCount + 380;
        nextCharge = tickCount + 120;
        if (fighting()) mood(WALK, 0);
    }

    /** The loudest thing in the hall: steps, blows, above all a struck bell. */
    private void listen(ServerLevel level, List<ServerPlayer> players) {
        for (Map.Entry<BlockPos, Integer> b : bells.entrySet()) {
            if (tickCount < b.getValue() || !(level.getBlockEntity(b.getKey()) instanceof BellBlockEntity e) || !e.shaking || e.ticks > 10) continue;
            calling = b.getKey();
            heard = Vec3.atBottomCenterOf(calling);
            heardAt = tickCount;
            nextCharge = Math.min(nextCharge, tickCount + 8);
            nextToll = Math.max(nextToll, tickCount + 160);
            return;
        }
        if (calling != null) {
            if (tickCount - heardAt < 160) return;
            calling = null;
        }
        double best = 0;
        for (ServerPlayer p : players) {
            Vec3 was = steps.put(p.getUUID(), p.position());
            double moved = was == null ? 0 : was.distanceTo(p.position()) / 5;       // blocks a tick
            double noise = p.isCrouching() ? 0 : moved > 0.24 ? 3 : moved > 0.05 ? 1.2 : 0;
            if (p.swinging) noise += 2;
            if (distanceToSqr(p) < 2.6 * 2.6) noise += 1;
            noise /= 1 + distanceTo(p) / 9;
            if (noise > best) {
                best = noise;
                heard = p.position();
                heardAt = tickCount;
            }
        }
    }

    // ------------------------------------------------------------------ the fight

    @Override
    protected void fight(ServerLevel level, List<ServerPlayer> players) {
        if (tickCount % 5 == 0) listen(level, players);
        switch (mood()) {
            case OPEN -> {
                getNavigation().stop();
                if (tickCount % 5 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 2, getZ(), 2, 0.4, 0.4, 0.4, 0.02);
                if (moodLeft == 0) {
                    mood(WALK, 0);
                    nextCharge = tickCount + 140 - 30 * lost();
                    nextToll = Math.max(nextToll, tickCount + 120);
                }
            }
            case SWING -> {
                if (heard != null && moodLeft > 8) face(heard, 8);
                if (moodLeft == 4) swing(level, players);
                if (moodLeft > 0) return;
                again = !again && lost() > 0;       // wounded, he swings twice
                mood(again ? SWING : WALK, again ? 18 : 0);
                if (again) play(ModSounds.RINGER_TELL.get(), 0.8F, 1.35F);
            }
            case TOLL -> toll(level, players);
            case AIM -> {
                getNavigation().stop();
                if (heard != null && moodLeft > 6) face(heard, 12);
                if (moodLeft == 0) {
                    way = Vec3.directionFromRotation(0, getYRot());
                    ran = 0;
                    hitOnce = false;
                    mood(CHARGE, 0);
                }
            }
            case CHARGE -> run(level, players);
            default -> walk(level, players);
        }
    }

    private void walk(ServerLevel level, List<ServerPlayer> players) {
        if (tickCount >= nextToll && calling == null) {
            getNavigation().stop();
            strikes = 0;
            mood(TOLL, STRIKE);
            play(ModSounds.RINGER_TELL.get(), 1.6F, 1);
            return;
        }
        if (heard == null) return;
        double d = Math.sqrt(distanceToSqr(heard.x, getY(), heard.z));
        if (tickCount - heardAt < 40 && d < 3.1 && calling == null) {
            getNavigation().stop();
            mood(SWING, 22);
            play(ModSounds.RINGER_TELL.get(), 1, 1.2F);
            return;
        }
        if (tickCount >= nextCharge && d > (calling != null ? 1 : 5.5) && tickCount - heardAt < 50 && clear(level, heard)) {
            mood(AIM, 26);
            play(ModSounds.RINGER_TELL.get(), 1.6F, 0.85F);
            return;
        }
        if (d < 1.5) {
            if (tickCount - heardAt > 60) {      // nobody here: he feels his way to another place
                heard = inside(middle(0).add((random.nextDouble() * 2 - 1) * halfX, 0, (random.nextDouble() * 2 - 1) * halfZ), 2);
                heardAt = tickCount - 60;
            }
        } else if (tickCount % 8 == 0 || getNavigation().isDone()) getNavigation().moveTo(heard.x, heard.y, heard.z, tickCount - heardAt < 60 ? PACE : PACE * 0.8);
    }

    private boolean clear(ServerLevel level, Vec3 to) {
        Vec3 from = position().add(0, 1.4, 0), at = new Vec3(to.x, getY() + 1.4, to.z);
        Vec3 d = at.subtract(from);
        if (d.length() < 2) return true;
        at = from.add(d.normalize().scale(d.length() - 1.6));
        return level.clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void swing(ServerLevel level, List<ServerPlayer> players) {
        level.broadcastEntityEvent(this, (byte) 70);
        play(ModSounds.RINGER_CRASH.get(), 1, 1.2F);
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        dust(level, position().add(ahead.scale(2)), 24);
        for (ServerPlayer p : players) {
            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() < 3.7 && (to.length() < 1.2 || to.normalize().dot(ahead) > 0.2) && Math.abs(p.getY() - getY()) < 3) strike(p, 8, ahead.scale(0.7), 0.3);
        }
    }

    /** Head down and straight ahead. A column, a wall or a bell stops him, and it costs him dearly. */
    private void run(ServerLevel level, List<ServerPlayer> players) {
        ran++;
        setDeltaMovement(way.x * 0.62, getDeltaMovement().y, way.z * 0.62);
        yBodyRot = yHeadRot = getYRot();
        if (ran % 4 == 0) {
            play(ModSounds.RINGER_STEP.get(), 1.3F, 0.9F);
            dust(level, position(), 6);
        }
        if (!hitOnce) for (ServerPlayer p : players) {
            if (!getBoundingBox().inflate(0.4, 0, 0.4).intersects(p.getBoundingBox())) continue;
            hitOnce = true;
            strike(p, 10, way.scale(1.1), 0.35);
        }
        BlockPos bell = null;
        for (BlockPos b : bells.keySet()) if (b.distToCenterSqr(getX(), b.getY() + 0.5, getZ()) < 1.9 * 1.9 && b.getY() < getY() + 4) bell = b;
        if (bell != null || ran > 3 && horizontalCollision) crash(level, bell);
        else if (ran > 44 || !hall().inflate(-0.6, 0, -0.6).contains(position())) {
            setDeltaMovement(Vec3.ZERO);
            mood(WALK, 0);
            nextCharge = tickCount + 160;
        }
    }

    private void crash(ServerLevel level, BlockPos bell) {
        setDeltaMovement(Vec3.ZERO);
        if (bell != null) bells.put(bell, tickCount + TRUST);
        if (calling != null) bells.put(calling, tickCount + TRUST);
        calling = null;
        heard = null;
        play(ModSounds.RINGER_CRASH.get(), 2.4F, 1);
        shake(level, 0.9F);
        dust(level, position().add(way.scale(0.9)).add(0, 2, 0), 40);
        level.broadcastEntityEvent(this, (byte) 70);
        bruise(getMaxHealth() * 0.03F);
        mood(OPEN, DAZED_TICKS);
    }

    /** Three strokes. Whoever hears the third one with nothing between them and the bell falls down. */
    private void toll(ServerLevel level, List<ServerPlayer> players) {
        if (moodLeft > 0) return;
        strikes++;
        level.broadcastEntityEvent(this, (byte) 70);
        play(ModSounds.RINGER_TOLL.get(), 2 + strikes * 0.5F, 0.94F + strikes * 0.03F);
        if (strikes < 3) {
            shake(level, 0.25F * strikes);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 12 * strikes, 0.6, 0.5, 0.6, 0.3);
            mood(TOLL, STRIKE);
            return;
        }
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, blockPosition(), Math.max(halfX, halfZ) + 4, 48);
        for (ServerPlayer p : players) {
            if (covered(level, p)) continue;
            strike(p, 12, p.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.9), 0.35);
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
        }
        nextToll = tickCount + TOLL_EVERY - 90 * lost();
        mood(WALK, 0);
    }

    /** Something solid between the bell and both the head and the body. */
    public boolean covered(ServerLevel level, ServerPlayer p) {
        Vec3 bell = position().add(0, 3, 0);
        for (Vec3 at : new Vec3[]{p.getEyePosition(), p.position().add(0, 0.8, 0)}) {
            if (level.clip(new ClipContext(bell, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return false;
        }
        return true;
    }

    /** Tests: the toll comes next. */
    public void hurryToll() {
        nextToll = tickCount;
        calling = null;
    }

    public boolean tolling() {
        return mood() == TOLL;
    }

    private void dust(ServerLevel level, Vec3 at, int n) {
        BlockState ground = level.getBlockState(getOnPos());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.15, at.z, n, 0.7, 0.2, 0.7, 0.1);
    }

    @Override
    protected void crumble(ServerLevel level, int t) {
        // the bell shakes faster and faster and cannot stop
        if (t % Math.max(4, 16 - t / 6) == 0) {
            dust(level, position(), 24);
            level.broadcastEntityEvent(this, (byte) 70);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 2.6, getZ(), 8 + t / 4, 0.5, 0.5, 0.5, 0.4);
        }
        level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.4, getZ(), 10, 0.6, 0.9, 0.6, 0.02);
    }

    /** Bronze and iron fly apart, the last ring goes out over the floor. */
    @Override
    protected void burst(ServerLevel level, Vec3 c) {
        play(ModSounds.RINGER_GONE.get(), 2.5F, 1);
        for (var s : List.of(net.minecraft.world.level.block.Blocks.GOLD_BLOCK, net.minecraft.world.level.block.Blocks.CHAIN, net.minecraft.world.level.block.Blocks.ANVIL))
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.defaultBlockState()), c.x, c.y, c.z, 60, 0.6, 0.8, 0.6, 0.35);
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36;
            level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a), getY() + 0.3, c.z + Math.sin(a), 0, Math.cos(a) * 0.3, 0.015, Math.sin(a) * 0.3, 1);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 30, 0.7, 1, 0.7, 0.05);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 1, c.z, 300, 3, 1.5, 3, 0.02);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.RINGER_STEP.get(), 1, 0.92F + random.nextFloat() * 0.12F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.RINGER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.RINGER_DEATH.get();
    }
}
