package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * SPOILERS. Once in a while one of the neighbours goes hunting for the common pot.
 * The rule for the Keepers' animals: if there is any doubt that a beast is wild, it is left alone. It must have been born by the world itself,
 * never touched, fed or lured by a player, unnamed, not on a lead, in the open with no fence near, and one of many.
 */
public final class Hunt {
    private static final Set<EntityType<?>> GAME = Set.of(EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT);
    private static final String KEPT = "fw_kept";
    private static final int HERD = 4, FENCE = 14, OPEN_CELLS = 420;
    private static final Random RANDOM = new Random();
    static Warmling hunter;
    private static Animal prey;
    private static int left, swings;

    static void clear() {
        hunter = null;
        prey = null;
    }

    /** A player has had something to do with this animal: it belongs to somebody now. */
    public static void keep(Entity e) {
        if (e instanceof Animal && GAME.contains(e.getType())) e.getPersistentData().putBoolean(KEPT, true);
    }

    static void everySecond(ServerLevel level, WorldState s, long t, boolean calm) {
        if (level.getGameTime() % 60 < 20) for (ServerPlayer p : level.players()) {
            // Whoever follows a Keeper's wheat is on the way to a pen.
            for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(12), a -> GAME.contains(a.getType()) && (a.isFood(p.getMainHandItem()) || a.isFood(p.getOffhandItem())))) keep(a);
        }
        if (hunter != null) {
            chase(level, s, calm);
            return;
        }
        if (!calm || !Config.LIFE_HUNT.get() || t < 3000 || t > 9000 || Settlers.count(s) < 3) return;
        long day = level.getDayTime() / 24000;
        if (day < s.settlers.getLong("huntDay") || RANDOM.nextInt(60) != 0) return;
        Animal a = find(level, s);
        // Every other day at most, and a fruitless look also counts for a while.
        s.settlers.putLong("huntDay", day + (a == null ? 1 : 2));
        s.setDirty();
        if (a == null) return;
        for (int k : new int[]{Settlers.PLAY, Settlers.STARS, Settlers.BREAD, Settlers.NAMES}) {
            Warmling w = Settlers.ALIVE[k];
            if (w == null || w.isRemoved() || w.sulk > 0 || w.errand > 0 || w.tagLeft > 0 || w.isArmed()) continue;
            hunter = w;
            prey = a;
            left = 75;
            swings = 0;
            w.armedTicks = 0;
            w.setGear(Village.built(s, Village.FORGE) != null ? Warmling.FORGED : Warmling.POT);
            Settlers.say(w, "folk.h.go", 2);
            return;
        }
    }

    private static Animal find(ServerLevel level, WorldState s) {
        double r = Math.max(14, CoreManager.safeRadius(s, s.radius)) + 6;
        List<Animal> near = level.getEntitiesOfClass(Animal.class, new AABB(s.corePos).inflate(r, 12, r), a -> Border.distToCenter(s, a.position()) < r && GAME.contains(a.getType()));
        List<Animal> wild = new ArrayList<>();
        for (Animal a : near) if (untouched(a)) wild.add(a);
        // Costly looks at the ground only for a few of them.
        for (int i = 0; i < 6 && !wild.isEmpty(); i++) {
            Animal a = wild.remove(RANDOM.nextInt(wild.size()));
            int herd = level.getEntitiesOfClass(Animal.class, a.getBoundingBox().inflate(32), o -> o.getType() == a.getType() && untouched(o)).size();
            if (herd >= HERD && inTheOpen(level, a.blockPosition())) return a;
        }
        return null;
    }

    static boolean untouched(Animal a) {
        MobSpawnType born = a.getSpawnType();
        return a.isAlive() && !a.isBaby() && !a.isLeashed() && !a.hasCustomName() && !a.isPersistenceRequired() && !a.isVehicle() && !a.isPassenger() && !a.isInLove()
                && !a.getPersistentData().getBoolean(KEPT) && (born == MobSpawnType.NATURAL || born == MobSpawnType.CHUNK_GENERATION);
    }

    /** No fence, wall, gate or door anywhere near, and from here one can walk far away: not a pen, not a pit, not a barn. */
    static boolean inTheOpen(ServerLevel level, BlockPos at) {
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-FENCE, -3, -FENCE), at.offset(FENCE, 4, FENCE))) {
            BlockState b = level.getBlockState(q);
            if (b.is(BlockTags.FENCES) || b.is(BlockTags.WALLS) || b.is(BlockTags.FENCE_GATES) || b.is(BlockTags.TRAPDOORS) || b.getBlock() instanceof DoorBlock || b.is(Blocks.HAY_BLOCK) || b.is(Blocks.FARMLAND)) return false;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(at.immutable());
        seen.add(at.immutable());
        while (!queue.isEmpty()) {
            if (seen.size() >= OPEN_CELLS) return true;
            BlockPos p = queue.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = p.relative(d).above(dy);
                if (!level.isLoaded(q) || !empty(level, q) || empty(level, q.below())) continue;
                // A step up needs room over the head.
                if (dy == 1 && !empty(level, p.above())) break;
                if (seen.add(q)) queue.add(q);
                break;
            }
        }
        return false;
    }

    private static boolean empty(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    private static void chase(ServerLevel level, WorldState s, boolean calm) {
        Warmling w = hunter;
        if (w.isRemoved()) {
            clear();
            return;
        }
        w.errand = 3;
        if (!calm || prey == null || !untouched(prey) || --left <= 0 || Border.distToCenter(s, prey.position()) > s.radius - 6) {
            home(w, calm ? "folk.h.lost" : null);
            return;
        }
        w.lookFor(prey.getEyePosition(), 30);
        if (w.armedTicks < Warmling.ARMING) return;
        if (w.distanceToSqr(prey) > 2.4 * 2.4) {
            Settlers.walk(w, prey.position(), 1.7);
            return;
        }
        w.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, w.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.4F, 1.6F);
        if (++swings < 3) return;
        // Once more, right before: it may have walked into somebody's yard on the way.
        if (!inTheOpen(level, prey.blockPosition())) {
            home(w, "folk.h.lost");
            return;
        }
        level.sendParticles(ParticleTypes.POOF, prey.getX(), prey.getY() + 0.5, prey.getZ(), 16, 0.3, 0.3, 0.3, 0.02);
        prey.discard();
        Household.stock(s, 4);
        w.setMood(Warmling.JOY, 80);
        home(w, "folk.h.got");
    }

    private static void home(Warmling w, String line) {
        w.setGear(Warmling.UNARMED);
        w.getNavigation().stop();
        if (line != null) Settlers.say(w, line, 2);
        clear();
    }

    // ------------------------------------------------------------------ CI

    /** One cow after another on a meadow in the sky: which of them would be hunted. Only the first may be. */
    static String test(ServerLevel level, WorldState s) {
        BlockPos c = s.corePos.above(50);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-15, -1, -15), c.offset(15, -1, 15))) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        StringBuilder b = new StringBuilder("Hunt:");
        for (int i = 0; i < 6; i++) {
            Animal a = EntityType.COW.create(level);
            a.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
            if (i != 1) a.finalizeSpawn(level, level.getCurrentDifficultyAt(c), MobSpawnType.NATURAL, null, null);
            a.setAge(0);
            if (i == 2) a.setCustomName(net.minecraft.network.chat.Component.literal("Зорька"));
            if (i == 3) keep(a);
            if (i == 4) level.setBlock(c.offset(6, 0, 0), Blocks.OAK_FENCE.defaultBlockState(), 2);
            if (i == 5) for (BlockPos q : BlockPos.betweenClosed(c.offset(-4, 0, -4), c.offset(4, 1, 4)))
                if (Math.abs(q.getX() - c.getX()) == 4 || Math.abs(q.getZ() - c.getZ()) == 4) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            b.append(' ').append(untouched(a) && inTheOpen(level, c) ? "wild" : "kept");
            if (i == 4) level.setBlock(c.offset(6, 0, 0), Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-15, -1, -15), c.offset(15, 1, 15))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        return b.toString();
    }

    private Hunt() {}
}
