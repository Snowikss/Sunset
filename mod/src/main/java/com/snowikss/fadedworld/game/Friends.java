package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * SPOILERS. How fond the neighbours are of each Keeper (0-100) and what they do about it: small wishes shown as an icon, better trifles,
 * a visit to the Keeper's house, a tug at the sleeve before the Wall and, for a close friend once a day, a hand out of the Darkness.
 * An ignored wish costs nothing. Long walks in the Darkness cool them down a little, but never below most of what was once earned.
 */
public final class Friends {
    static final double FRIEND = 35, CLOSE = 70;
    private static final double KEEP = 0.6;
    private static final int LIFT_TICKS = 120;
    private static final Random RANDOM = new Random();
    private static final Item[] WISHES = {Items.APPLE, Items.BREAD, Items.STICK, Items.COBBLESTONE, Items.COAL, Items.WHEAT, Items.FEATHER, Items.STRING, Items.SUGAR_CANE,
            Items.POPPY, Items.DANDELION, Items.CLAY_BALL, Items.BONE, Items.EGG, Items.PAPER, Items.TORCH, Items.GLASS, Items.CARROT, Items.POTATO, Items.OAK_SAPLING, Items.FLINT};

    private static Warmling asker, escort;
    private static UUID askedOf, escorted;
    private static int askLeft, escortLeft;
    private static boolean tugged;
    private static final Map<UUID, Long> TUG_AGAIN = new HashMap<>();
    private static final Map<UUID, Double> LAST_DIST = new HashMap<>();

    private static final class Rescuers {
        final List<Warmling> who = new ArrayList<>();
        int age, held;
    }

    private static final Map<UUID, Rescuers> RESCUES = new HashMap<>();

    static void clear() {
        asker = escort = null;
        askedOf = escorted = null;
        askLeft = escortLeft = 0;
        TUG_AGAIN.clear();
        LAST_DIST.clear();
        RESCUES.clear();
    }

    static void forget(UUID id) {
        LAST_DIST.remove(id);
        TUG_AGAIN.remove(id);
        RESCUES.remove(id);
    }

    // ------------------------------------------------------------------ fondness

    private static CompoundTag bond(WorldState s, UUID id) {
        CompoundTag all = s.settlers.getCompound("bonds");
        s.settlers.put("bonds", all);
        CompoundTag b = all.getCompound(id.toString());
        all.put(id.toString(), b);
        return b;
    }

    static double level(WorldState s, UUID id) {
        return bond(s, id).getDouble("v");
    }

    static void warm(WorldState s, UUID id, double by) {
        CompoundTag b = bond(s, id);
        double v = b.getDouble("v"), peak = b.getDouble("peak");
        // What was lost comes back twice as fast.
        v = Math.min(100, v + (v < peak ? by * 2 : by));
        b.putDouble("v", v);
        b.putDouble("peak", Math.max(peak, v));
        s.setDirty();
    }

    private static void cool(WorldState s, UUID id, double by) {
        CompoundTag b = bond(s, id);
        double v = b.getDouble("v"), floor = b.getDouble("peak") * KEEP;
        if (v <= floor) return;
        b.putDouble("v", Math.max(floor, v - by));
        s.setDirty();
    }

    /** Once per game day for this player and this thing. */
    private static boolean today(ServerLevel level, WorldState s, UUID id, String what) {
        CompoundTag b = bond(s, id);
        long day = level.getDayTime() / 24000 + 1;
        if (b.getLong(what) == day) return false;
        b.putLong(what, day);
        s.setDirty();
        return true;
    }

    static boolean busy(Warmling w) {
        if (w == escort) return true;
        for (Rescuers r : RESCUES.values()) if (r.who.contains(w)) return true;
        return false;
    }

    // ------------------------------------------------------------------ every second

    static void everySecond(ServerLevel level, WorldState s, boolean calm) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double d = Border.distToCenter(s, p.position());
            Double last = LAST_DIST.put(p.getUUID(), d);
            if (d > s.radius && level.getGameTime() % 1200 < 20) cool(s, p.getUUID(), 0.4);
            if (last != null && escort == null && d > last + 0.8 && d > s.radius - 7 && d < s.radius) maybeEscort(level, s, p);
        }
        if (escort != null) escortSecond(level, s);
        if (asker != null) askSecond(level, s, calm);
        else if (calm && level.getGameTime() % 100 < 20 && RANDOM.nextInt(80) == 0) ask(level, s);
        if (calm && level.getGameTime() % 600 < 20) visit(level, s);
    }

    private static boolean free(Warmling w) {
        return w != null && !w.isRemoved() && w.sulk == 0 && w.tagLeft == 0 && w.errand == 0 && w.homeward == 0 && !w.isArmed() && w != asker && !busy(w);
    }

    private static Warmling nearestFree(Vec3 at, double dist) {
        Warmling best = null;
        double bd = dist * dist;
        for (Warmling w : Settlers.ALIVE) {
            if (!free(w) || w.distanceToSqr(at) >= bd) continue;
            bd = w.distanceToSqr(at);
            best = w;
        }
        return best;
    }

    // ------------------------------------------------------------------ a wish

    static void ask(ServerLevel level, WorldState s) {
        ServerPlayer p = Settlers.nearestTo(level, s.corePos, Math.max(14, CoreManager.safeRadius(s, s.radius)));
        if (p == null) return;
        CompoundTag b = bond(s, p.getUUID());
        long day = level.getDayTime() / 24000 + 1;
        int n = b.getLong("askDay") == day ? b.getInt("asked") : 0;
        if (n >= 3) return;
        Warmling w = nearestFree(p.position(), 40);
        if (w == null) return;
        // Mostly something the Keeper already carries: a wish is not an errand.
        List<Item> has = new ArrayList<>();
        for (Item i : WISHES) if (p.getInventory().countItem(i) > 0) has.add(i);
        Item want = !has.isEmpty() && RANDOM.nextInt(4) > 0 ? has.get(RANDOM.nextInt(has.size())) : WISHES[RANDOM.nextInt(WISHES.length)];
        b.putLong("askDay", day);
        b.putInt("asked", n + 1);
        s.setDirty();
        asker = w;
        askedOf = p.getUUID();
        askLeft = 150;
        w.setIcon(new ItemStack(want));
        Settlers.say(w, "folk.f.wish", 2, p);
    }

    private static void askSecond(ServerLevel level, WorldState s, boolean calm) {
        ServerPlayer p = askedOf == null ? null : level.getServer().getPlayerList().getPlayer(askedOf);
        if (asker.isRemoved() || asker.sulk > 0 || asker.isArmed() || !calm || p == null || p.level() != level || --askLeft <= 0) {
            if (!asker.isRemoved()) {
                asker.setIcon(ItemStack.EMPTY);
                if (calm && askLeft <= 0) Settlers.say(asker, "folk.f.never", 1);
            }
            asker = null;
            return;
        }
        if (asker.tagLeft > 0) return;
        asker.errand = 2;
        asker.lookFor(p.getEyePosition(), 30);
        double d = asker.distanceToSqr(p);
        if (Border.distToCenter(s, p.position()) > Math.max(14, CoreManager.safeRadius(s, s.radius)) + 2) return;       // waits at home for the Keeper to return
        if (d > 3.2 * 3.2) Settlers.walk(asker, p.position(), 1.5);
        else {
            asker.getNavigation().stop();
            if (askLeft % 6 == 0) asker.setMood(Warmling.JOY, 24);
        }
    }

    /** @return true if this was what the one wished for. */
    static boolean grant(ServerPlayer p, WorldState s, Warmling w, ItemStack held) {
        if (w != asker || held.isEmpty() || !held.is(w.icon().getItem())) return false;
        if (!p.isCreative()) held.shrink(1);
        w.setIcon(ItemStack.EMPTY);
        asker = null;
        w.errand = 3;
        w.getNavigation().stop();
        w.setMood(Warmling.JOY, 100);
        warm(s, p.getUUID(), 6);
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.HEART, w.getX(), w.getY() + 1.1, w.getZ(), 4, 0.3, 0.2, 0.3, 0);
        level.playSound(null, w.blockPosition(), SettlerSounds.happy(), SoundSource.NEUTRAL, 0.8F, 1.2F);
        Settlers.say(w, "folk.f.thanks", 2, p);
        // Comes back a little later with something in return.
        if (RANDOM.nextInt(3) == 0) Scheduler.later(400 + RANDOM.nextInt(400), () -> {
            if (!w.isRemoved() && !p.hasDisconnected() && w.distanceToSqr(p) < 14 * 14) {
                Settlers.give(level, w, p, present(s, p.getUUID(), w.kind()));
                Settlers.say(w, "folk.gift", 2, p);
            }
        });
        return true;
    }

    /** What they bring depends on how fond they are. Pleasant, never a source of anything. */
    static ItemStack present(WorldState s, UUID id, int kind) {
        double v = level(s, id);
        if (v >= CLOSE && RANDOM.nextInt(5) == 0) return new ItemStack(ModItems.LIGHT_SHARD.get());
        if (v < FRIEND || RANDOM.nextInt(3) == 0) return Settlers.gift(kind);
        return switch (RANDOM.nextInt(6)) {
            case 0 -> new ItemStack(Items.ARROW, 6);
            case 1 -> new ItemStack(Items.COAL, 3);
            case 2 -> new ItemStack(Items.IRON_NUGGET, 5);
            case 3 -> new ItemStack(Items.GOLDEN_CARROT);
            case 4 -> new ItemStack(Items.LANTERN);
            default -> new ItemStack(Items.COOKIE, 4);
        };
    }

    // ------------------------------------------------------------------ a visit to the Keeper's house

    private static void visit(ServerLevel level, WorldState s) {
        for (ServerPlayer p : level.players()) {
            BlockPos bed = p.getRespawnPosition();
            if (bed == null || p.getRespawnDimension() != level.dimension() || level(s, p.getUUID()) < FRIEND) continue;
            if (Border.distToCenter(s, Vec3.atCenterOf(bed)) > Math.max(16, CoreManager.safeRadius(s, s.radius)) || p.distanceToSqr(Vec3.atCenterOf(bed)) > 20 * 20) continue;
            Warmling w = nearestFree(Vec3.atCenterOf(bed), 48);
            if (w == null || !today(level, s, p.getUUID(), "visit")) continue;
            w.errand = 22;
            Settlers.walk(w, Vec3.atBottomCenterOf(bed), 1.3);
            Scheduler.later(400, () -> {
                if (w.isRemoved() || p.hasDisconnected() || w.isArmed()) return;
                Settlers.give(level, w, p, present(s, p.getUUID(), w.kind()));
                Settlers.say(w, "folk.f.visit", 2, p);
            });
            return;
        }
    }

    // ------------------------------------------------------------------ a tug at the sleeve

    private static void maybeEscort(ServerLevel level, WorldState s, ServerPlayer p) {
        long now = level.getGameTime();
        if (now < TUG_AGAIN.getOrDefault(p.getUUID(), 0L) || level(s, p.getUUID()) < FRIEND || NightEvents.isActive()) return;
        Warmling w = nearestFree(p.position(), 40);
        if (w == null) return;
        TUG_AGAIN.put(p.getUUID(), now + 20 * 60 * 12);
        escort = w;
        escorted = p.getUUID();
        escortLeft = 40;
        tugged = false;
        Settlers.say(w, "folk.f.dont", 2, p);
    }

    private static void escortSecond(ServerLevel level, WorldState s) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(escorted);
        Warmling w = escort;
        if (w.isRemoved() || p == null || --escortLeft <= 0) {
            if (!w.isRemoved()) w.errand = 0;
            escort = null;
            return;
        }
        w.errand = 2;
        w.lookFor(p.getEyePosition(), 30);
        double d = Border.distToCenter(s, p.position());
        if (d < s.radius - 9) {
            // Listened.
            w.setMood(Warmling.JOY, 60);
            escortLeft = Math.min(escortLeft, 3);
            return;
        }
        if (d > s.radius - 1 || Border.distToCenter(s, w.position()) > s.radius - 2) {
            // It will not go further. Stands at the edge and looks after the Keeper.
            w.getNavigation().stop();
            if (escortLeft > 12) {
                escortLeft = 12;
                Settlers.say(w, "folk.f.wait", 2, p);
            }
            return;
        }
        if (w.distanceToSqr(p) > 2.4 * 2.4) {
            Settlers.walk(w, p.position(), 2.0);
            return;
        }
        if (tugged) return;
        tugged = true;
        Vec3 home = Vec3.atCenterOf(s.corePos).subtract(p.position()).multiply(1, 0, 1).normalize();
        p.push(home.x * 0.35, 0.05, home.z * 0.35);
        p.hurtMarked = true;
        level.playSound(null, w.blockPosition(), SettlerSounds.upset(), SoundSource.NEUTRAL, 0.5F, 1.5F);
        if (level(s, p.getUUID()) >= CLOSE) Settlers.give(level, w, p, new ItemStack(Items.TORCH, 4));
        Settlers.say(w, "folk.f.tug", 2, p);
    }

    // ------------------------------------------------------------------ a hand out of the Darkness

    /** For a close friend, not far from the light and once a day. A partner needs none of this and lifts better. */
    static boolean willRescue(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (!com.snowikss.fadedworld.Config.CORE_LIFE.get() || s.corePos == null || p.level() != p.server.overworld() || p.isSpectator()) return false;
        if (level(s, p.getUUID()) < CLOSE || Settlers.count(s) < 2 || Border.distToCenter(s, p.position()) > s.radius + 24) return false;
        if (Math.abs(p.getY() - s.corePos.getY()) > 24 || !today(p.serverLevel(), s, p.getUUID(), "saved")) return false;
        RESCUES.put(p.getUUID(), new Rescuers());
        return true;
    }

    /** Every tick for someone who fell. @return true when they have lifted them. */
    static boolean pull(ServerPlayer p) {
        Rescuers r = RESCUES.get(p.getUUID());
        if (r == null) return false;
        ServerLevel level = p.serverLevel();
        WorldState s = WorldState.get(p.server);
        r.age++;
        r.who.removeIf(Warmling::isRemoved);
        if (r.age % 20 == 1) {
            for (int i = 0; i < Settlers.KINDS && r.who.size() < 2; i++) {
                Warmling w = Settlers.ALIVE[i];
                if (!Settlers.awake(s, i) || (w != null && (w.sulk > 0 || busy(w)))) continue;
                if (w == null || w.isRemoved()) w = Settlers.comeOut(level, s, i);
                if (w == null) continue;
                w.tagLeft = 0;
                r.who.add(w);
                if (r.who.size() == 1) Settlers.say(w, "folk.f.run", 2, p);
            }
        }
        int near = 0;
        for (int i = 0; i < r.who.size(); i++) {
            Warmling w = r.who.get(i);
            w.errand = 3;
            w.lookFor(p.getEyePosition(), 10);
            if (w.distanceToSqr(p) < 2.6 * 2.6) {
                near++;
                if (r.age % 20 == 0) w.setMood(Warmling.JOY, 25);
            } else if (r.age % 10 == 0) {
                if (r.age > 240 && w.distanceToSqr(p) > 9 * 9) {
                    // Too far to run: they come out of the ash right there.
                    level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 0.4, p.getZ(), 40, 0.8, 0.3, 0.8, 0.02);
                    w.moveTo(p.getX() + (i == 0 ? 1 : -1), p.getY(), p.getZ(), 0, 0);
                } else Settlers.walk(w, p.position(), 2.1);
            }
        }
        if (near == 0) return false;
        // Drags towards the light, inch by inch.
        if (Border.distToCenter(s, p.position()) > 6 && r.age % 4 == 0) {
            Vec3 home = Vec3.atCenterOf(s.corePos).subtract(p.position()).multiply(1, 0, 1).normalize();
            p.push(home.x * 0.07, 0, home.z * 0.07);
            p.hurtMarked = true;
        }
        if (++r.held < LIFT_TICKS) return false;
        Settlers.say(r.who.get(0), "folk.f.lifted", 2, p);
        for (Warmling w : r.who) w.setMood(Warmling.JOY, 80);
        RESCUES.remove(p.getUUID());
        return true;
    }

    static void endRescue(UUID id) {
        RESCUES.remove(id);
    }

    // ------------------------------------------------------------------ admin / CI

    static String test(WorldState s) {
        UUID id = new UUID(7, 7);
        for (int i = 0; i < 20; i++) warm(s, id, 6);
        double top = level(s, id);
        for (int i = 0; i < 1000; i++) cool(s, id, 0.4);
        double low = level(s, id);
        warm(s, id, 6);
        String r = "Friends: top " + (int) top + ", after the dark " + (int) low + ", again " + (int) level(s, id) + ", present " + !present(s, id, 0).isEmpty();
        s.settlers.getCompound("bonds").remove(id.toString());
        return r;
    }

    private Friends() {}
}
