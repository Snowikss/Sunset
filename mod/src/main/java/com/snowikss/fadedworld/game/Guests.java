package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * SPOILERS. Sometimes a few of them come to a Keeper's door, knock and wait. Without a yes they never go in; without any answer they leave after a while.
 * Inside they marvel at the big things, sit on the furniture made for them, and touch nothing.
 */
public final class Guests {
    private static final int GATHER = 1, WAIT = 2, IN = 3, OUT = 4;
    private static final double WELCOME = 12;
    private static final Random RANDOM = new Random();

    private static final class Guest {
        final Warmling w;
        BlockPos sight;
        /** seconds left at (or on the way to) the thing */
        int stay;
        boolean there;

        Guest(Warmling w) {
            this.w = w;
        }
    }

    record House(BlockPos door, Direction out) {}

    private static final List<Guest> GUESTS = new ArrayList<>();
    private static House house;
    private static UUID host;
    private static int phase, left, total;
    private static List<BlockPos> sights = List.of();
    private static final List<BlockPos> SEEN = new ArrayList<>();

    static void clear() {
        for (Guest g : GUESTS) release(g.w);
        GUESTS.clear();
        house = null;
        host = null;
        phase = 0;
        sights = List.of();
        SEEN.clear();
    }

    private static void release(Warmling w) {
        w.setChoice(Warmling.NOTHING);
        w.errand = 0;
    }

    static boolean has(Warmling w) {
        for (Guest g : GUESTS) if (g.w == w) return true;
        return false;
    }

    // ------------------------------------------------------------------ whose door

    private static boolean roofed(ServerLevel level, BlockPos q) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ()) > q.getY() + 2;
    }

    /** A bed under a roof and a wooden door that leads outside. */
    static House houseOf(ServerLevel level, BlockPos bed) {
        if (!level.isLoaded(bed) || !roofed(level, bed)) return null;
        House best = null;
        double bd = 1e9;
        for (BlockPos q : BlockPos.betweenClosed(bed.offset(-12, -5, -12), bed.offset(12, 3, 12))) {
            BlockState b = level.getBlockState(q);
            if (!(b.getBlock() instanceof DoorBlock d) || !d.type().canOpenByHand() || b.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            Direction f = b.getValue(DoorBlock.FACING);
            for (Direction out : new Direction[]{f, f.getOpposite()}) {
                boolean open = false;
                for (int i = 1; i <= 3; i++) open |= !roofed(level, q.relative(out, i));      // a porch is fine
                if (!open || !roofed(level, q.relative(out.getOpposite())) || !free(level, q.relative(out)) || !free(level, q.relative(out.getOpposite()))) continue;
                double dist = q.distSqr(bed);
                if (dist < bd) {
                    bd = dist;
                    best = new House(q.immutable(), out);
                }
            }
        }
        return best;
    }

    private static boolean free(ServerLevel level, BlockPos q) {
        return level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty();
    }

    /** What is worth looking at, by the name of its lines; null = nothing special. */
    private static String wonder(BlockState b) {
        Block k = b.getBlock();
        if (k instanceof GuestFurnitureBlock f) return f.seat > 0 ? "seat" : "ours";
        if (k instanceof ChestBlock || k instanceof BarrelBlock) return "chest";
        if (k instanceof AbstractFurnaceBlock) return "furnace";
        if (k instanceof CraftingTableBlock) return "bench";
        if (k instanceof BedBlock) return "bed";
        if (k instanceof FlowerPotBlock) return "flower";
        if (k == Blocks.BOOKSHELF || k == Blocks.LECTERN || k == Blocks.ENCHANTING_TABLE) return "books";
        if (k == Blocks.JUKEBOX || k == Blocks.ANVIL || k == Blocks.BREWING_STAND || k == Blocks.LOOM || k == Blocks.CAULDRON || k == Blocks.GRINDSTONE
                || (BuiltInRegistries.BLOCK.getKey(k).getNamespace().equals("fadedworld") && b.hasBlockEntity())) return "thing";
        return null;
    }

    private static List<BlockPos> sights(ServerLevel level, House h) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos in = h.door.relative(h.out.getOpposite(), 5);
        for (BlockPos q : BlockPos.betweenClosed(in.offset(-7, -2, -7), in.offset(7, 4, 7))) {
            BlockState b = level.getBlockState(q);
            if (wonder(b) == null || !roofed(level, q.below()) || q.distSqr(h.door) > 14 * 14) continue;
            if (place(level, q) != null) out.add(q.immutable());
        }
        return out;
    }

    /** Where to stand to look at it; on a seat, the seat itself. */
    private static Vec3 place(ServerLevel level, BlockPos q) {
        BlockState b = level.getBlockState(q);
        if (b.getBlock() instanceof GuestFurnitureBlock f && f.seat > 0) return new Vec3(q.getX() + 0.5, q.getY() + f.seat / 16.0, q.getZ() + 0.5);
        for (int down = 0; down <= 1; down++) for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos s = q.relative(d).below(down);
            if (free(level, s) && !level.getBlockState(s.below()).getCollisionShape(level, s.below()).isEmpty()) return Vec3.atBottomCenterOf(s);
        }
        return null;
    }

    // ------------------------------------------------------------------ the visit

    static void everySecond(ServerLevel level, WorldState s, long t, boolean calm) {
        if (GUESTS.isEmpty()) {
            if (calm && t > 2500 && t < 8200 && RANDOM.nextInt(40) == 0) maybe(level, s);
            return;
        }
        GUESTS.removeIf(g -> g.w.isRemoved() || g.w.isArmed() || g.w.sulk > 0 || g.w.tagLeft > 0);
        if (GUESTS.isEmpty() || !calm || !level.isLoaded(house.door)) {
            if (phase == IN || phase == OUT) door(level, true);     // whatever happens, nobody stays locked in
            clear();
            return;
        }
        for (Guest g : GUESTS) g.w.errand = 3;
        left--;
        switch (phase) {
            case GATHER -> gather(level);
            case WAIT -> await(level);
            case IN -> inside(level);
            default -> leave(level);
        }
    }

    private static void maybe(ServerLevel level, WorldState s) {
        for (ServerPlayer p : level.players()) {
            BlockPos bed = p.getRespawnPosition();
            if (p.isSpectator() || bed == null || p.getRespawnDimension() != level.dimension() || p.distanceToSqr(Vec3.atCenterOf(bed)) > 14 * 14) continue;
            if (Friends.level(s, p.getUUID()) < WELCOME || Border.distToCenter(s, Vec3.atCenterOf(bed)) > Math.max(16, CoreManager.safeRadius(s, s.radius))) continue;
            CompoundTag b = Friends.bond(s, p.getUUID());
            long day = level.getDayTime() / 24000 + 1;
            if (day < b.getLong("guestDay")) continue;
            House h = houseOf(level, bed);
            if (h == null) continue;
            boolean crowd = Rays.has(p, "kf3");
            List<Warmling> free = new ArrayList<>();
            for (Warmling w : Settlers.ALIVE) if (Friends.free(w) && w.distanceToSqr(Vec3.atCenterOf(h.door)) < 64 * 64) free.add(w);
            if (free.isEmpty()) continue;
            java.util.Collections.shuffle(free, RANDOM);
            b.putLong("guestDay", day + (Rays.has(p, "kf2") ? 2 : 4));
            s.setDirty();
            begin(h, p.getUUID(), free.subList(0, Math.min(free.size(), crowd ? 5 : 3)), crowd ? 130 : 90);
            return;
        }
    }

    private static void begin(House h, UUID who, List<Warmling> folk, int stay) {
        clear();
        house = h;
        host = who;
        total = stay;
        phase = GATHER;
        left = 45;
        for (Warmling w : folk) GUESTS.add(new Guest(w));
    }

    private static ServerPlayer host(ServerLevel level) {
        return host == null ? null : level.getServer().getPlayerList().getPlayer(host);
    }

    /** On the doorstep: the bravest in front, the rest behind and a little to the sides. */
    private static Vec3 step(int i) {
        Direction side = house.out.getClockWise();
        double far = 1.2 + (i + 1) / 2 * 0.85, off = i == 0 ? 0 : i % 2 == 0 ? 0.65 : -0.65;
        return Vec3.atBottomCenterOf(house.door).add(house.out.getStepX() * far + side.getStepX() * off, 0, house.out.getStepZ() * far + side.getStepZ() * off);
    }

    private static void gather(ServerLevel level) {
        int near = 0;
        for (int i = 0; i < GUESTS.size(); i++) {
            Warmling w = GUESTS.get(i).w;
            if (w.distanceToSqr(step(i)) < 2.2) near++;
            else Settlers.walk(w, step(i), 1.3);
        }
        if (near < GUESTS.size() && left > 0) return;
        GUESTS.removeIf(g -> {
            boolean lost = g.w.distanceToSqr(Vec3.atCenterOf(house.door)) > 36;
            if (lost) release(g.w);
            return lost;
        });
        if (GUESTS.isEmpty()) {
            clear();
            return;
        }
        phase = WAIT;
        left = 60;
        GUESTS.get(0).w.setChoice(Warmling.MAY_WE_IN);
        knock(level);
        Settlers.say(GUESTS.get(0).w, "folk.g.knock", 2, host(level));
    }

    private static void knock(ServerLevel level) {
        for (int i = 0; i < 3; i++) Scheduler.later(i * 5, () -> {
            if (house != null) level.playSound(null, house.door, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1.0F, 1.5F);
        });
    }

    private static void await(ServerLevel level) {
        for (int i = 0; i < GUESTS.size(); i++) {
            Warmling w = GUESTS.get(i).w;
            w.getNavigation().stop();
            w.setMood(Warmling.WAIT, 40);
            w.lookFor(Vec3.atCenterOf(house.door).add(0, 0.3, 0), 30);
        }
        if (left % 20 == 0 && left > 0) knock(level);
        if (left == 30 && GUESTS.size() > 1) Settlers.say(GUESTS.get(1).w, "folk.g.whisper", 1, host(level));
        ServerPlayer p = host(level);
        if (left > 0 && (p == null || p.distanceToSqr(Vec3.atCenterOf(house.door)) < 32 * 32)) return;
        // Nobody answers. It is not an offence.
        Settlers.say(GUESTS.get(0).w, "folk.g.later", 2);
        for (Guest g : GUESTS) g.w.setMood(Warmling.CALM, 0);
        clear();
    }

    /** @return true if the one was waiting at a door. */
    static boolean answer(ServerLevel level, ServerPlayer p, Warmling w, boolean yes) {
        if (phase != WAIT || !has(w)) return false;
        Warmling first = GUESTS.get(0).w;
        first.setChoice(Warmling.NOTHING);
        if (!yes) {
            Settlers.say(first, "folk.g.no", 2, p);
            for (Guest g : GUESTS) g.w.setMood(Warmling.CALM, 0);
            clear();
            return true;
        }
        phase = IN;
        left = total;
        sights = sights(level, house);
        door(level, true);
        for (Guest g : GUESTS) g.w.setMood(Warmling.JOY, 30);
        Settlers.say(first, "folk.g.in", 2, p);
        return true;
    }

    private static void door(ServerLevel level, boolean open) {
        BlockState b = level.getBlockState(house.door);
        if (!(b.getBlock() instanceof DoorBlock d) || d.isOpen(b) == open) return;
        if (!open && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(house.door).inflate(0.2)).isEmpty()) return;
        d.setOpen(null, level, b, house.door, open);
    }

    private static void inside(ServerLevel level) {
        if (left == total - 12) door(level, false);
        for (Guest g : GUESTS) {
            Warmling w = g.w;
            if (g.sight == null || --g.stay <= 0) next(level, g);
            if (g.sight == null) {
                // Nothing to look at: they look at the ceiling.
                BlockPos in = house.door.relative(house.out.getOpposite(), 2);
                if (w.distanceToSqr(Vec3.atBottomCenterOf(in)) > 5) Settlers.walk(w, Vec3.atBottomCenterOf(in), 1.1);
                else w.setMood(Warmling.WONDER, 40);
                continue;
            }
            Vec3 at = place(level, g.sight);
            String kind = wonder(level.getBlockState(g.sight));
            if (at == null || kind == null) {
                g.sight = null;
                continue;
            }
            if (!g.there) {
                if (w.distanceToSqr(at) > (kind.equals("seat") ? 3.5 : 1.6)) {
                    Settlers.walk(w, at, 1.1);
                    continue;
                }
                g.there = true;
                g.stay = kind.equals("seat") ? 16 + RANDOM.nextInt(10) : 6 + RANDOM.nextInt(4);
                w.getNavigation().stop();
                if (RANDOM.nextInt(3) > 0) Settlers.say(w, "folk.g." + kind, 1, host(level));
            }
            if (kind.equals("seat")) {
                Direction f = level.getBlockState(g.sight).getValue(GuestFurnitureBlock.FACING);
                w.setPos(at.x, at.y, at.z);
                Settlers.sit(w, at, g.sight.relative(f, 3), 40);
                if (g.stay % 9 == 4) w.setMood(Warmling.EAT, 22);
            } else {
                w.lookFor(Vec3.atCenterOf(g.sight), 30);
                w.setMood(Warmling.WONDER, 40);
            }
        }
        if (left > 0) return;
        phase = OUT;
        left = 25;
        door(level, true);
        ServerPlayer p = host(level);
        Warmling first = GUESTS.get(0).w;
        Settlers.say(first, "folk.g.thanks", 2, p);
        if (p == null) return;
        WorldState s = WorldState.get(level.getServer());
        Friends.warm(s, p.getUUID(), 4);
        if (first.distanceToSqr(p) < 16 * 16) Settlers.give(level, first, p, Friends.present(s, p.getUUID(), first.kind()));
    }

    /** Something nobody looks at now, better not seen yet; every second time a seat. */
    private static void next(ServerLevel level, Guest g) {
        g.there = false;
        g.stay = 14;
        g.sight = null;
        List<BlockPos> can = new ArrayList<>(sights);
        for (Guest o : GUESTS) if (o.sight != null) can.remove(o.sight);
        if (can.isEmpty()) return;
        List<BlockPos> seats = new ArrayList<>(can), fresh = new ArrayList<>(can);
        seats.removeIf(q -> !"seat".equals(wonder(level.getBlockState(q))));
        fresh.removeAll(SEEN);
        List<BlockPos> from = !seats.isEmpty() && RANDOM.nextBoolean() ? seats : !fresh.isEmpty() ? fresh : can;
        g.sight = from.get(RANDOM.nextInt(from.size()));
        SEEN.add(g.sight);
    }

    private static void leave(ServerLevel level) {
        int in = 0;
        for (int i = 0; i < GUESTS.size(); i++) {
            Warmling w = GUESTS.get(i).w;
            if (w.mood() != Warmling.JOY) w.setMood(Warmling.CALM, 0);
            Vec3 out = step(i).add(house.out.getStepX() * 2, 0, house.out.getStepZ() * 2);
            boolean inside = w.position().subtract(Vec3.atBottomCenterOf(house.door)).dot(new Vec3(house.out.getStepX(), 0, house.out.getStepZ())) < 0.7;
            if (!inside) {
                if (w.distanceToSqr(out) > 2) Settlers.walk(w, out, 1.2);
                continue;
            }
            in++;
            if (left > 0) Settlers.walk(w, out, 1.3);
            else {
                // Lost among the big things: comes out of the ash on the doorstep.
                level.sendParticles(ParticleTypes.WHITE_ASH, w.getX(), w.getY() + 0.4, w.getZ(), 30, 0.25, 0.3, 0.25, 0.02);
                w.setPos(out.x, out.y, out.z);
            }
        }
        if (in > 0 && left > 0) return;
        door(level, false);
        clear();
    }

    // ------------------------------------------------------------------ CI

    /** A small house in the sky with a chest, a stove and a chair; three come, knock, are let in and leave. */
    static String test(ServerLevel level, WorldState s) {
        BlockPos c = s.corePos.above(62);
        List<Warmling> folk = new ArrayList<>();
        for (Warmling w : Settlers.ALIVE) if (w != null && !w.isRemoved() && folk.size() < 3) folk.add(w);
        if (folk.size() < 3) return "Guests: nobody";
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 3, 6))) {
            boolean house = q.getZ() <= c.getZ() + 3, edge = Math.abs(q.getX() - c.getX()) == 3 || Math.abs(q.getZ() - c.getZ()) == 3;
            if (q.getY() < c.getY() || (house && (edge || q.getY() == c.getY() + 3))) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        }
        BlockPos d = c.offset(0, 0, 3);
        House none = houseOf(level, c);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(d, door, 2 | 16);
        level.setBlock(d.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        level.setBlock(c.offset(-2, 0, -2), Blocks.CHEST.defaultBlockState(), 2);
        level.setBlock(c.offset(2, 0, -2), Blocks.FURNACE.defaultBlockState(), 2);
        level.setBlock(c.offset(2, 0, 0), ModBlocks.GUEST.get("armchair").get().defaultBlockState(), 2);
        House h = houseOf(level, c);
        StringBuilder out = new StringBuilder("Guests: door ").append(none == null && h != null && h.out == Direction.SOUTH);
        if (h != null) {
            List<Vec3> back = new ArrayList<>();
            for (Warmling w : folk) back.add(w.position());
            begin(h, null, folk, 90);
            for (int i = 0; i < 3; i++) folk.get(i).setPos(step(i).x, step(i).y, step(i).z);
            gather(level);
            boolean asked = phase == WAIT && folk.get(0).choice() == Warmling.MAY_WE_IN && !level.getBlockState(d).getValue(DoorBlock.OPEN);
            answer(level, null, folk.get(0), true);
            boolean opened = phase == IN && level.getBlockState(d).getValue(DoorBlock.OPEN);
            int seen = sights.size();
            Guest g = GUESTS.get(0);
            g.sight = c.offset(2, 0, 0);
            g.stay = 9;
            folk.get(0).setPos(c.getX() + 1.5, c.getY(), c.getZ() + 0.5);
            left = total - 1;
            inside(level);
            boolean sits = folk.get(0).mood() == Warmling.SIT || folk.get(0).mood() == Warmling.EAT;
            left = 0;
            inside(level);
            left = 0;
            leave(level);
            boolean gone = phase == 0 && folk.get(0).getZ() > d.getZ() + 0.7;
            for (int i = 0; i < 3; i++) {
                folk.get(i).setPos(back.get(i).x, back.get(i).y, back.get(i).z);
                folk.get(i).setMood(Warmling.CALM, 0);
            }
            out.append(", asked ").append(asked).append(", opened ").append(opened).append(", sights ").append(seen).append(", sits ").append(sits).append(", left ").append(gone);
        }
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 3, 6))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        return out.toString();
    }

    private Guests() {}
}
