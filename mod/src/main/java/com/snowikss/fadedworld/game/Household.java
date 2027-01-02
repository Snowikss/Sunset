package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.StoolEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModEntities;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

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
    /** Stools for the Keepers who have come to eat with them, and by how many seconds the meal has been made longer for them. */
    private static final Map<UUID, StoolEntity> STOOLS = new HashMap<>();
    private static final Map<UUID, Vec3> PLACES = new HashMap<>();
    private static final int GUESTS = 4, LONGER = 20;
    private static final double COMES = 8;
    private static int longer, waited;
    /** Those who were invited and said yes: for them the two strongest drag a real chair. */
    private static final java.util.Set<UUID> HONOUR = new java.util.LinkedHashSet<>();

    static void honour(ServerPlayer p) {
        HONOUR.add(p.getUUID());
    }

    /** Somebody cooks right now and there is still time to call a guest. */
    static boolean cooking() {
        return fire != null && !eating;
    }

    static BlockPos hearth() {
        return fire;
    }

    static void clear() {
        for (StoolEntity e : STOOLS.values()) {
            if (e.carrier() != null) e.discard();
            e.over = true;
        }
        STOOLS.clear();
        PLACES.clear();
        longer = 0;
        waited = 0;
        cook = null;
        fire = null;
        left = 0;
        eating = false;
        HONOUR.clear();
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
            // A guest is being called just now.
            if (Together.asking() && waited++ < 25) {
                left = 1;
                return;
            }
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
        guests(level, table, seats, Village.tops(level, s, table));
        for (int i = 0; i < Settlers.KINDS; i++) {
            Warmling w = Settlers.ALIVE[i];
            if (!free(w)) continue;
            w.errand = 2;
            if (carries(w)) continue;
            Vec3 seat = i < seats.size() && !Together.taken(level, seats.get(i)) ? seats.get(i) : beside(level, table, w).add((i % 3 - 1) * 0.9, 0, 0);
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

    // ------------------------------------------------------------------ a stool for whoever has come

    private static boolean carries(Warmling w) {
        for (StoolEntity e : STOOLS.values()) if (e.carrier() == w || e.helper() == w) return true;
        return false;
    }

    /** Whoever comes to the table gets a stool brought, and whoever sits down on it eats with them. */
    private static void guests(ServerLevel level, BlockPos table, List<Vec3> seats, List<Vec3> tops) {
        boolean wait = false;
        for (ServerPlayer p : level.players()) {
            StoolEntity e = STOOLS.get(p.getUUID());
            if (e == null) {
                if (left > 5 && STOOLS.size() < GUESTS && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !Rescue.isFallen(p.getUUID())
                        && p.distanceToSqr(Vec3.atCenterOf(table)) < (HONOUR.contains(p.getUUID()) ? 24 * 24 : COMES * COMES)) bring(level, p, table, seats, tops);
                // Somebody who said yes is still on the way.
                if (HONOUR.contains(p.getUUID()) && p.isAlive() && p.distanceToSqr(Vec3.atCenterOf(table)) < 64 * 64) wait = true;
                continue;
            }
            Warmling w = e.carrier();
            if (w != null) {
                wait = true;
                Vec3 at = PLACES.get(p.getUUID());
                w.lookFor(at, 30);
                double dx = w.getX() - at.x, dz = w.getZ() - at.z;
                Warmling second = e.helper();
                if (second != null) {
                    // side by side, one on each side of the chair
                    Vec3 way = at.subtract(w.position().add(second.position()).scale(0.5)).multiply(1, 0, 1);
                    Vec3 side = way.lengthSqr() < 0.3 ? new Vec3(0.75, 0, 0) : new Vec3(-way.z, 0, way.x).normalize().scale(0.75);
                    second.lookFor(at, 30);
                    second.errand = 2;
                    if (way.lengthSqr() > 1.2 && e.tickCount < 400) {
                        Settlers.walk(w, at.add(side), 1.05);
                        Settlers.walk(second, at.subtract(side), 1.05);
                        if (e.tickCount % 60 < 20) level.playSound(null, e.blockPosition(), SoundEvents.WOOD_STEP, SoundSource.NEUTRAL, 0.6F, 0.7F);
                        continue;
                    }
                    second.getNavigation().stop();
                    second.setMood(Warmling.JOY, 40);
                } else if (dx * dx + dz * dz > 1.4 && w.distanceToSqr(at) < 20 * 20 && e.tickCount < 240) {
                    Settlers.walk(w, at, 1.5);
                    continue;
                }
                w.getNavigation().stop();
                e.put(at, (float) Math.toDegrees(Math.atan2(table.getZ() + 0.5 - at.z, table.getX() + 0.5 - at.x)) - 90);
                w.setMood(Warmling.JOY, 40);
                Settlers.say(w, second == null ? "folk.m.stool" : HONOUR.size() > 1 ? "folk.din.both" : "folk.din.you", 2, p);
            } else if (p.getVehicle() == e) {
                wait = true;
                if (!e.getTags().contains("used")) {
                    e.addTag("used");
                    Warmling next = nearest(level, p.position());
                    if (next != null) Settlers.say(next, "folk.m.seated", 1, p);
                    if (e.shape() == StoolEntity.CHAIR) Together.fed(p);
                }
                if (left % 4 != 0) continue;
                p.getFoodData().eat(feast ? 2 : 1, 0.4F);
                Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(0.35)).add(0, -0.2, 0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(feast ? Items.COOKED_BEEF : Items.BREAD)), mouth.x, mouth.y, mouth.z, 5, 0.06, 0.05, 0.06, 0.03);
                level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.4F, 1.0F + RANDOM.nextFloat() * 0.1F);
            }
        }
        // Nobody gets up while a guest is still eating.
        if (wait && left <= 1 && longer < LONGER) {
            left++;
            longer++;
        }
    }

    private static Warmling nearest(ServerLevel level, Vec3 to) {
        Warmling best = null;
        for (Warmling w : Settlers.ALIVE) if (free(w) && w.level() == level && !carries(w) && (best == null || w.distanceToSqr(to) < best.distanceToSqr(to))) best = w;
        return best;
    }

    private static void bring(ServerLevel level, ServerPlayer p, BlockPos table, List<Vec3> seats, List<Vec3> tops) {
        Vec3 at = place(level, p, table, seats, tops);
        Warmling w = at == null ? null : nearest(level, p.position());
        StoolEntity e = w == null ? null : ModEntities.STOOL.get().create(level);
        if (e == null) return;
        Warmling second = null;
        if (HONOUR.contains(p.getUUID())) {
            for (Warmling o : Settlers.ALIVE) if (o != w && free(o) && o.level() == level && !carries(o) && (second == null || o.distanceToSqr(w) < second.distanceToSqr(w))) second = o;
            if (second != null) {
                e.setShape(StoolEntity.CHAIR);
                second.stopHop();
                second.setMood(Warmling.CALM, 0);
                // They fetch it from behind somewhere: the chair appears a few steps away from the table.
                Vec3 out = at.subtract(Vec3.atBottomCenterOf(table)).multiply(1, 0, 1).normalize();
                Vec3 from = at.add(out.scale(4.5));
                BlockPos q = BlockPos.containing(from);
                if (Guests.free(level, q) && !level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty()) {
                    Vec3 side = new Vec3(-out.z, 0, out.x).scale(0.75);
                    w.setPos(from.add(side));
                    second.setPos(from.subtract(side));
                }
            }
        }
        w.stopHop();
        w.setMood(Warmling.CALM, 0);
        e.carry(w, second);
        level.addFreshEntity(e);
        STOOLS.put(p.getUUID(), e);
        PLACES.put(p.getUUID(), at);
        level.playSound(null, w.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.5F, 1.4F);
    }

    /** A free spot at the table, the nearest to the guest: nobody sits there and there is something to stand on. */
    private static Vec3 place(ServerLevel level, ServerPlayer p, BlockPos table, List<Vec3> seats, List<Vec3> tops) {
        Vec3 best = null;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            BlockPos q = table.offset(dx, 0, dz);
            int far = dx * dx + dz * dz;
            if (far < 2 || far > 10 || !level.getBlockState(q).getCollisionShape(level, q).isEmpty() || !level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()
                    || !level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(q).isEmpty()) continue;
            Vec3 at = Vec3.atBottomCenterOf(q);
            boolean taken = PLACES.containsValue(at);
            for (Vec3 s : seats) taken |= Math.abs(s.x - at.x) < 0.7 && Math.abs(s.z - at.z) < 0.7;
            // right at the boards and not behind somebody's back, then near to the guest
            if (!taken && (best == null || cost(at, tops, p) < cost(best, tops, p))) best = at;
        }
        return best;
    }

    private static double cost(Vec3 at, List<Vec3> tops, ServerPlayer p) {
        double near = 9;
        for (Vec3 t : tops) near = Math.min(near, t.distanceTo(at));
        return near * 8 + at.distanceTo(p.position());
    }

    /** For the pictures: the meal begins now, already cooked. False when there is nobody or nowhere to eat. */
    static boolean mealNow(ServerLevel level, WorldState s) {
        clear();
        cook = null;
        fire = null;
        start(level, s);
        if (fire == null) return false;
        eating = true;
        left = EATING;
        feast = true;
        return true;
    }

    /** For the tests: how many chairs for the big stand. */
    static long chairs() {
        return STOOLS.values().stream().filter(e -> e.shape() == StoolEntity.CHAIR && e.carrier() == null).count();
    }

    /** For the tests: how many stools stand, and how many are sat on. */
    static String stools() {
        long down = STOOLS.values().stream().filter(e -> e.carrier() == null).count(), used = STOOLS.values().stream().filter(StoolEntity::isVehicle).count();
        return "stools " + STOOLS.size() + ", stand " + down + ", used " + used;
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
