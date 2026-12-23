package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

/**
 * SPOILERS. The neighbours look after themselves: twice a day one cooks and everybody sits down to eat, in between they tend their own beds.
 * Nobody ever starves and nobody has to be fed; food that a Keeper brings only makes the next meal a feast.
 */
final class Household {
    private static final Random RANDOM = new Random();
    private static final int COOKING = 25, EATING = 28, MAX_PANTRY = 16;
    private static Warmling cook;
    private static BlockPos fire;
    private static int left;
    private static boolean eating, feast;

    static void clear() {
        cook = null;
        fire = null;
        left = 0;
        eating = false;
    }

    static void stock(WorldState s, int n) {
        s.settlers.putInt("pantry", Math.min(MAX_PANTRY, s.settlers.getInt("pantry") + n));
        s.setDirty();
    }

    /** Food goes to the common pot. */
    static boolean accept(ServerPlayer p, WorldState s, Warmling w, ItemStack food) {
        if (!food.isEdible() || s.settlers.getInt("pantry") >= MAX_PANTRY) return false;
        if (!p.isCreative()) food.shrink(1);
        stock(s, 2);
        w.setMood(Warmling.JOY, 50);
        Settlers.say(w, "folk.m.give", 2, p);
        return true;
    }

    private static boolean free(Warmling w) {
        return w != null && !w.isRemoved() && w.sulk == 0 && w.tagLeft == 0 && w.homeward == 0 && !w.isArmed() && w.icon().isEmpty() && !Friends.busy(w);
    }

    static void everySecond(ServerLevel level, WorldState s, long t, boolean calm) {
        if (!calm) {
            clear();
            return;
        }
        if (fire == null) {
            int meal = t >= 1200 && t < 2400 ? 0 : t >= 10300 && t < 11300 ? 1 : -1;
            long key = level.getDayTime() / 24000 * 2 + meal + 1;
            if (meal >= 0 && s.settlers.getLong("meal") != key) {
                s.settlers.putLong("meal", key);
                s.setDirty();
                start(level, s);
            } else if (RANDOM.nextInt(150) == 0) tend(level, s);
            return;
        }
        left--;
        if (!eating) {
            if (!free(cook) || !level.isLoaded(fire)) {
                clear();
                return;
            }
            cook.errand = 3;
            Vec3 at = beside(level, fire, cook);
            cook.lookFor(Vec3.atCenterOf(fire), 30);
            if (cook.distanceToSqr(at) > 2.2 && left > 6) {
                Settlers.walk(cook, at, 1.3);
                return;
            }
            cook.getNavigation().stop();
            cook.setMood(Warmling.COOK, 30);
            level.sendParticles(ParticleTypes.CLOUD, fire.getX() + 0.5, fire.getY() + 1.1, fire.getZ() + 0.5, 2, 0.12, 0.05, 0.12, 0.01);
            if (left % 5 == 0) level.playSound(null, fire, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 0.7F, 1.4F);
            if (left > 0) return;
            eating = true;
            left = EATING;
            feast = s.settlers.getInt("pantry") > 0;
            if (feast) stock(s, -1);
            Settlers.say(cook, feast ? "folk.m.feast" : "folk.m.ready", 2);
            level.playSound(null, fire, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.6F, 1.2F);
            return;
        }
        BlockPos table = Village.built(s, Village.TABLE) != null ? Village.built(s, Village.TABLE) : fire;
        List<Vec3> seats = Village.seats(level, s, Village.built(s, Village.TABLE) != null ? table : Village.built(s, Village.FIRE) != null ? Village.built(s, Village.FIRE) : table);
        for (int i = 0; i < Settlers.KINDS; i++) {
            Warmling w = Settlers.ALIVE[i];
            if (!free(w)) continue;
            w.errand = 2;
            Vec3 seat = i < seats.size() ? seats.get(i) : beside(level, table, w).add((i % 3 - 1) * 0.9, 0, 0);
            if (w.mood() != Warmling.EAT && w.distanceToSqr(seat) > 4) {
                Settlers.walk(w, seat, 1.4);
                continue;
            }
            Settlers.sit(w, seat, table, 40);
            w.setMood(Warmling.EAT, 40);
            if ((left + i) % 3 == 0) {
                Vec3 mouth = w.position().add(w.getLookAngle().multiply(1, 0, 1).scale(0.3)).add(0, 0.55, 0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(feast ? Items.COOKED_BEEF : Items.BREAD)), mouth.x, mouth.y, mouth.z, 4, 0.05, 0.05, 0.05, 0.03);
                level.playSound(null, w.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.25F, 1.6F + i * 0.05F);
            }
            if (left == 8 && RANDOM.nextInt(3) == 0) Settlers.say(w, "folk.m.after", 1);
        }
        if (left <= 0) clear();
    }

    private static void start(ServerLevel level, WorldState s) {
        List<BlockPos> places = Village.stoves(level, s);
        if (places.isEmpty()) return;
        Warmling w = Settlers.ALIVE[Settlers.BREAD];
        for (int i = 0; i < Settlers.KINDS && !free(w); i++) w = Settlers.ALIVE[i];
        if (!free(w)) return;
        cook = w;
        fire = places.get(0);
        left = COOKING;
        eating = false;
        Settlers.say(w, "folk.m.cook", 1);
    }

    /** Where to stand at a stove: its front side, or the nearest free one. */
    private static Vec3 beside(ServerLevel level, BlockPos p, Warmling w) {
        var bs = level.getBlockState(p);
        if (bs.getBlock() instanceof VillagePieceBlock) {
            BlockPos q = p.relative(bs.getValue(VillagePieceBlock.FACING));
            if (level.getBlockState(q).getCollisionShape(level, q).isEmpty()) return Vec3.atBottomCenterOf(q);
        }
        Vec3 d = w.position().subtract(Vec3.atBottomCenterOf(p)).multiply(1, 0, 1);
        return Vec3.atBottomCenterOf(p).add((d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize()).scale(1.3));
    }

    /** Somebody bends over their own beds for a while. The Keepers' fields are none of their business. */
    private static void tend(ServerLevel level, WorldState s) {
        List<BlockPos> beds = Village.beds(level, s);
        Warmling w = Settlers.ALIVE[Settlers.FLOWERS];
        if (!free(w) || w.errand > 0) w = Settlers.worker(RANDOM.nextInt(Settlers.KINDS), s.corePos);
        if (beds.isEmpty() || !free(w)) return;
        BlockPos bed = beds.get(RANDOM.nextInt(beds.size()));
        Vec3 at = beside(level, bed, w);
        Warmling who = w;
        who.errand = 14;
        who.lookFor(Vec3.atCenterOf(bed), 280);
        Settlers.walk(who, at, 1.2);
        Scheduler.later(110, () -> {
            if (!free(who) || who.distanceToSqr(at) > 6) return;
            who.getNavigation().stop();
            who.setMood(Warmling.TEND, 150);
            level.sendParticles(ParticleTypes.SPLASH, bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5, 14, 0.3, 0.1, 0.3, 0);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, bed.getX() + 0.5, bed.getY() + 0.7, bed.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0);
            Settlers.say(who, "folk.m.tend", 1);
        });
    }

    private Household() {}
}
