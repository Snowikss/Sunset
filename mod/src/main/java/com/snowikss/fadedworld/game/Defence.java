package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

/**
 * SPOILERS. When the dark comes to the Core some of the neighbours hide and some put a helmet on.
 * They only ever help: a shadow gets a few bites from them in its whole life, never the last one, so a siege is still won by the Keepers.
 */
public final class Defence {
    private static final Random RANDOM = new Random();
    private static final int MAX_BITES = 5;
    /** They leave a shadow at least this share of its health. */
    private static final float SPARE = 0.4F;
    private static final String BITES = "fw_bites";
    private static int calm, bites;
    private static List<DarkMonster> foes = List.of();

    static boolean brave(int kind) {
        return kind == Settlers.NAMES || kind == Settlers.BREAD || kind == Settlers.PLAY || kind == Settlers.STARS;
    }

    static void clear() {
        calm = bites = 0;
        foes = List.of();
    }

    private static double leash(WorldState s) {
        return Math.max(12, CoreManager.safeRadius(s, s.radius)) + 4;
    }

    static void everySecond(ServerLevel level, WorldState s) {
        double r = leash(s);
        foes = level.getEntitiesOfClass(DarkMonster.class, new AABB(s.corePos).inflate(r, 14, r), m -> m.isAlive() && !m.isHarmless() && Border.distToCenter(s, m.position()) < r);
        boolean event = NightEvents.active == NightEvents.Kind.SIEGE || NightEvents.active == NightEvents.Kind.ROOT;
        if (!event && foes.isEmpty()) {
            if (++calm == 6) standDown(s);
            return;
        }
        calm = 0;
        int gear = Village.built(s, Village.FORGE) != null ? Warmling.FORGED : Warmling.POT;
        for (int i = 0; i < Settlers.KINDS; i++) {
            if (!brave(i) || !Settlers.awake(s, i)) continue;
            Warmling w = Settlers.ALIVE[i];
            if (w == null || w.isRemoved()) w = Settlers.comeOut(level, s, i);
            if (w == null || w.sulk > 0 || Friends.busy(w)) continue;
            w.errand = 3;
            if (w.isArmed()) continue;
            w.tagLeft = 0;
            w.homeward = 0;
            w.getNavigation().stop();
            w.setMood(Warmling.CALM, 0);
            w.armedTicks = 0;
            w.setGear(gear);
            Settlers.say(w, "folk.d.arm", 2);
            Warmling ww = w;
            Scheduler.later(33, () -> clank(level, ww, 1.5F));
            if (gear == Warmling.FORGED) Scheduler.later(45, () -> clank(level, ww, 1.1F));
        }
    }

    private static void clank(ServerLevel level, Warmling w, float pitch) {
        if (!w.isRemoved()) level.playSound(null, w.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.8F, pitch);
    }

    private static void standDown(WorldState s) {
        boolean fought = bites > 0;
        if (fought) Village.afterFight(s);
        bites = 0;
        for (Warmling w : Settlers.ALIVE) {
            if (w == null || w.isRemoved() || !w.isArmed()) continue;
            w.setGear(Warmling.UNARMED);
            w.errand = 6;
            w.getNavigation().stop();
            if (!fought) continue;
            w.setMood(Warmling.JOY, 100);
            Settlers.say(w, "folk.d.won", 2);
            fought = false;
        }
    }

    static void tick(ServerLevel level, WorldState s) {
        boolean think = level.getGameTime() % 5 == 0;
        for (int i = 0; i < Settlers.KINDS; i++) {
            Warmling w = Settlers.ALIVE[i];
            if (w == null || w.isRemoved() || !w.isArmed()) continue;
            w.armedTicks++;
            if (w == Hunt.hunter) continue;
            if (w.cooldown > 0) w.cooldown--;
            if (w.dizzy > 0 && --w.dizzy == 0) w.setMood(Warmling.CALM, 0);
            if (think && w.armedTicks > Warmling.ARMING && w.dizzy == 0 && !Friends.busy(w)) fight(level, s, w, i);
        }
    }

    private static void fight(ServerLevel level, WorldState s, Warmling w, int i) {
        DarkMonster foe = null;
        double bd = 1e9;
        for (DarkMonster m : foes) {
            if (!m.isAlive() || m.getPersistentData().getInt(BITES) >= MAX_BITES) continue;
            double d = m.distanceToSqr(w);
            if (d < bd) {
                bd = d;
                foe = m;
            }
        }
        if (foe != null) {
            w.lookFor(foe.getEyePosition(), 10);
            if (bd > 2.2 * 2.2) {
                Settlers.walk(w, foe.position(), 1.7);
                return;
            }
            if (w.cooldown > 0) return;
            w.cooldown = 26 + RANDOM.nextInt(10);
            bite(level, w, foe);
            return;
        }
        BlockPos root = NightEvents.rootHead();
        if (root != null && Border.distToCenter(s, Vec3.atCenterOf(root)) < leash(s) + 6) {
            // They cannot cut the Root, but it crawls slower while somebody hits it with a ladle.
            w.lookFor(Vec3.atCenterOf(root), 10);
            if (w.distanceToSqr(Vec3.atCenterOf(root)) > 6) Settlers.walk(w, Vec3.atBottomCenterOf(root), 1.5);
            else if (w.cooldown == 0) {
                w.cooldown = 30;
                w.swing(InteractionHand.MAIN_HAND);
                NightEvents.annoyRoot();
                level.sendParticles(ParticleTypes.CRIT, root.getX() + 0.5, root.getY() + 0.6, root.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.1);
            }
            return;
        }
        // Nobody yet: a very small guard around the Core, facing out.
        double a = i / (double) Settlers.KINDS * Math.PI * 2 + 0.3;
        Vec3 c = Vec3.atBottomCenterOf(s.corePos), post = c.add(Math.cos(a) * 4, 0, Math.sin(a) * 4);
        if (post.subtract(w.position()).multiply(1, 0, 1).lengthSqr() > 2.5) {
            if (w.getNavigation().isDone()) Settlers.walk(w, post, 1.4);
        } else w.lookFor(c.add(Math.cos(a) * 14, 1.2, Math.sin(a) * 14), 10);
    }

    private static void bite(ServerLevel level, Warmling w, DarkMonster foe) {
        w.getNavigation().stop();
        w.swing(InteractionHand.MAIN_HAND);
        CompoundTag d = foe.getPersistentData();
        d.putInt(BITES, d.getInt(BITES) + 1);
        bites++;
        float room = foe.getHealth() - foe.getMaxHealth() * SPARE;
        float hit = Math.min(w.gear() == Warmling.FORGED ? 2.0F : 1.0F, room / 1.5F);       // some shadows take half as much again
        if (hit > 0.1F) foe.hurt(level.damageSources().mobAttack(w), hit);
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false));
        level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY() + 0.6, foe.getZ(), 8, 0.3, 0.3, 0.3, 0.15);
        level.playSound(null, w.blockPosition(), w.gear() == Warmling.FORGED ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.BAMBOO_WOOD_HIT, SoundSource.NEUTRAL, 0.6F, 1.5F);
        if (RANDOM.nextInt(6) == 0) {
            // Sits down with stars before its eyes and gets up again.
            w.dizzy = 90;
            w.setMood(Warmling.SIT, 95);
            level.sendParticles(ParticleTypes.WAX_OFF, w.getX(), w.getY() + 1.2, w.getZ(), 8, 0.3, 0.1, 0.3, 0.2);
            Settlers.say(w, "folk.d.dizzy", 2);
        } else if (RANDOM.nextInt(4) == 0) Settlers.say(w, "folk.d.bite", 1);
    }

    // ------------------------------------------------------------------ admin / CI

    private static DarkMonster testFoe;

    static String test(ServerLevel level, WorldState s) {
        BlockPos at = Settlers.openSpot(level, s, 5, 8, 60);
        if (at == null) at = s.corePos.offset(3, 0, 3);
        testFoe = NightEvents.spawnAtPos(level, s, ModEntities.WEEPER.get(), at.getX(), at.getZ());
        if (testFoe != null) testFoe.setNoAi(true);
        return "Defence: foe " + (testFoe != null) + "; " + Hunt.test(level, s) + "; " + Mischief.test(level, s) + "; " + Guests.test(level, s);
    }

    static String testReport() {
        int armed = 0;
        for (Warmling w : Settlers.ALIVE) if (w != null && !w.isRemoved() && w.isArmed()) armed++;
        String r = "Defence: armed " + armed + ", bites " + bites + ", foe alive " + (testFoe != null && testFoe.isAlive());
        if (testFoe != null) testFoe.discard();
        testFoe = null;
        return r;
    }

    private Defence() {}
}
