package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The three shadows: where they are found, where they stand and what they do. They cannot go into the light, so every way of theirs leads
 * around the barrier. They think when {@link Act1} does, and only while somebody is there.
 */
final class Crew {
    static final String[] NAMES = {"Плакальщица", "Рыскарь", "Прорва"};
    /** Where each of them is lost, and with how many things brought home it lets itself be heard (from the first minute, one after the other). */
    private static final List<Spot> LOST = Act1Map.LOST;
    private static final int[] HEARD = {0, 0, 0};
    private static final Spot BED = new Spot(-5, 0, 41), DROP = new Spot(0, 0, 44);
    private static final List<Spot> FLOWERS = List.of(new Spot(-5, 0, 39), new Spot(-6, 0, 40), new Spot(-7, 0, 40));
    private static final double FLOWER_SECONDS = 20;
    private static final int GROW = 20 * 40;

    private static final ShadeHelper[] BODY = new ShadeHelper[3];
    private static final Map<Spot, Boolean> GROWN = new HashMap<>();
    /** Seconds of light a flower still takes upon itself. */
    private static final Map<UUID, Double> SHIELD = new HashMap<>();
    private static final int[] WAY = new int[3];
    private static int grow, carried, sniff, finds;
    private static boolean found;
    private static Spot search, post, plot;

    static void clear() {
        Arrays.fill(BODY, null);
        Arrays.fill(WAY, 0);
        GROWN.clear();
        SHIELD.clear();
        grow = carried = sniff = finds = 0;
        found = false;
        search = post = plot = null;
    }

    /** The barrier has moved: nobody waits at the old one. */
    static void moved() {
        search = post = null;
    }

    static void discard() {
        for (ShadeHelper h : BODY) if (h != null) h.discard();
    }

    static void forget(UUID id) {
        SHIELD.remove(id);
    }

    static boolean home(Act1State s, int kind) {
        return (s.found >> kind & 1) != 0;
    }

    /** The one who can be heard crying in the dark now, or -1. */
    private static int lost(Act1State s) {
        for (int i = 0; i < 3; i++) if (!home(s, i)) return s.brought >= HEARD[i] ? i : -1;
        return -1;
    }

    /** Nothing grows here by itself: the Gardener's bed. */
    static boolean keepsFree(int x, int z) {
        for (Spot f : FLOWERS) if (Math.abs(f.x() - x) <= 1 && Math.abs(f.z() - z) <= 1) return true;
        return x == BED.x() && z == BED.z();
    }

    static Spot lostAt(Act1State s) {
        int i = lost(s);
        return i < 0 ? null : LOST.get(i);
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State state, Collection<ServerPlayer> active, int step) {
        int lost = lost(state);
        for (int i = 0; i < 3; i++) if (i == lost || home(state, i)) body(level, i, home(state, i) ? post(i) : LOST.get(i));
        for (Spot f : FLOWERS) if (!GROWN.containsKey(f)) flower(level, f, false);
        if (lost >= 0) cry(level, BODY[lost]);
        if (home(state, 0) && state.tending) tend(level);
        else if (home(state, 0)) garden(level, step);
        if (home(state, 1)) scout(level, state, step);
        else glow(false);
        if (home(state, 2)) porter(level, state, active);
    }

    private static Spot post(int kind) {
        return kind == 0 ? BED : kind == 1 ? lookout() : beside(Act1Map.holes(Act1.ring, false).get(0));
    }

    /** As near to the light as he dares, beside the porch of the hut while the light is that near. */
    private static Spot lookout() {
        return Act1.ring > 34 ? new Spot(8, 0, 40) : new Spot(4, 0, Act1.ring + 4);
    }

    /** In the dark, a step to the side of a hole in the barrier. */
    private static Spot beside(Spot hole) {
        double d = Math.hypot(hole.x(), hole.z()), round = Act1Map.round(Act1.ring), ux = hole.x() / d, uz = hole.z() / d;
        return new Spot((int) Math.round(ux * round - uz * 3), 0, (int) Math.round(uz * round + ux * 3));
    }

    private static void body(ServerLevel level, int kind, Spot at) {
        ShadeHelper h = BODY[kind];
        if (h != null && !h.isRemoved() && h.level() == level) return;
        EntityType<ShadeHelper> type = (kind == 0 ? ModEntities.SHADE_GARDENER : kind == 1 ? ModEntities.SHADE_SCOUT : ModEntities.SHADE_PORTER).get();
        h = type.create(level);
        Vec3 v = Act1.feet(at);
        h.moveTo(v.x, v.y, v.z, 180, 0);
        h.setYHeadRot(180);
        h.setYBodyRot(180);
        BODY[kind] = h;
        level.addFreshEntity(h);
    }

    private static void cry(ServerLevel level, ShadeHelper h) {
        if (h.tickCount % 60 < 4) level.sendParticles(ModParticles.DARK_WISP.get(), h.getX(), h.getY() + 2.2, h.getZ(), 6, 0.3, 0.4, 0.3, 0.01);
        ServerPlayer p = near(level, h, 7);
        if (p != null) face(h, p.getEyePosition());
    }

    private static ServerPlayer near(ServerLevel level, ShadeHelper h, double most) {
        return level.getNearestPlayer(h.getX(), h.getY(), h.getZ(), most, e -> !e.isSpectator()) instanceof ServerPlayer p ? p : null;
    }

    static void face(ShadeHelper h, Vec3 to) {
        h.getLookControl().setLookAt(to.x, to.y, to.z, 20, 20);
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - h.getX()), to.z - h.getZ()));
        h.setYRot(Mth.approachDegrees(h.getYRot(), yaw, 24));
        h.setYBodyRot(h.getYRot());
    }

    // ------------------------------------------------------------------ the Gardener

    /** At the edge of our land: what is near her grows faster. */
    private static void tend(ServerLevel level) {
        ShadeHelper h = BODY[0];
        if (plot == null || h.tickCount % 100 < 4) plot = Land.front(plot);
        boolean there = go(h, 0, plot, 0.7), fed = !Land.hungry();
        h.show(there && fed, false);
        Land.tend(there ? plot : null);
        if (!there) return;
        double d = Math.hypot(h.getX(), h.getZ());
        face(h, new Vec3(h.getX() * (d - 3) / d, h.getY() + 0.5, h.getZ() * (d - 3) / d));
        if (!fed && h.tickCount % 400 < 4) h.say("Земля голодная. Нужны припасы.");
    }

    private static void garden(ServerLevel level, int step) {
        ShadeHelper h = BODY[0];
        plot = null;
        Land.tend(null);
        Spot next = FLOWERS.stream().filter(f -> !GROWN.getOrDefault(f, false)).findFirst().orElse(null);
        boolean there = go(h, 0, BED, 0.7);
        h.show(there && next != null, false);
        if (!there) return;
        if (next == null) {
            ServerPlayer p = near(level, h, 6);
            if (p != null) face(h, p.getEyePosition());
            return;
        }
        Vec3 v = Act1.feet(next);
        face(h, v);
        if (h.tickCount % 12 < step) level.sendParticles(ModParticles.DARK_WISP.get(), v.x, v.y + 0.2, v.z, 2, 0.15, 0.1, 0.15, 0.005);
        if ((grow += step) < GROW) return;
        grow = 0;
        flower(level, next, true);
        level.playSound(null, at(next), com.snowikss.fadedworld.registry.ModSounds.act1("flower"), SoundSource.NEUTRAL, 0.8F, 1);
        h.say("Расцвёл. Возьми с собой.");
    }

    private static BlockPos at(Spot s) {
        return BlockPos.containing(Act1.feet(s));
    }

    private static void flower(ServerLevel level, Spot s, boolean grown) {
        GROWN.put(s, grown);
        level.setBlock(at(s), (grown ? Blocks.ALLIUM : Blocks.AIR).defaultBlockState(), 2 | 16);
    }

    /** @return true if the click was on a flower */
    static boolean use(ServerPlayer p, BlockPos pos) {
        for (Spot f : FLOWERS) if (GROWN.getOrDefault(f, false) && at(f).equals(pos)) {
            if (shield(p) > 0) {
                BODY[0].say("У тебя уже есть один.");
                return true;
            }
            flower(p.serverLevel(), f, false);
            SHIELD.put(p.getUUID(), FLOWER_SECONDS);
            p.serverLevel().playSound(null, pos, com.snowikss.fadedworld.registry.ModSounds.act1("flower"), SoundSource.NEUTRAL, 0.8F, 1.15F);
            Act1.say(p, "Цветок тьмы с тобой: первые " + (int) FLOWER_SECONDS + " секунд свет деревни не жжёт.", net.minecraft.ChatFormatting.LIGHT_PURPLE);
            return true;
        }
        return false;
    }

    static boolean flowerAt(BlockPos pos) {
        return FLOWERS.stream().anyMatch(f -> GROWN.getOrDefault(f, false) && at(f).equals(pos));
    }

    static double shield(ServerPlayer p) {
        return SHIELD.getOrDefault(p.getUUID(), 0.0);
    }

    /** @return whether the flower takes this moment of light upon itself */
    static boolean shielded(ServerPlayer p, double dt) {
        double left = shield(p);
        if (left <= 0) return false;
        if (left > dt) SHIELD.put(p.getUUID(), left - dt);
        else {
            SHIELD.remove(p.getUUID());
            p.serverLevel().sendParticles(ModParticles.DARK_WISP.get(), p.getX(), p.getY() + 1, p.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
            p.playNotifySound(SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 1, 0.7F);
        }
        return true;
    }

    // ------------------------------------------------------------------ the Scout

    private static void scout(ServerLevel level, Act1State state, int step) {
        ShadeHelper h = BODY[1];
        if (!state.searching) {
            sniff = 0;
            search = null;
            boolean there = go(h, 1, found ? DROP : lookout(), 0.95);
            if (found && there) hand(level, state);
            boolean watch = there && !found;
            h.show(watch, false);
            if (watch) face(h, new Vec3(0, h.getEyeY(), 0));
            // he calls them out now and then, not all the time
            glow(watch && h.tickCount % 400 < 180);
            return;
        }
        glow(false);
        if (found) {
            h.show(false, false);
            if (go(h, 1, DROP, 0.95)) hand(level, state);
            return;
        }
        if (search == null) {
            double a = h.getRandom().nextDouble() * Math.PI * 2, r = Act1.ring + 5 + h.getRandom().nextDouble() * 9;
            Spot s = new Spot((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
            if (!Act1.free(s)) return;
            search = s;
            sniff = 0;
        }
        boolean there = go(h, 1, search, 0.95);
        h.show(false, there);
        if (!there || (sniff += step) < 20 * 7) return;
        search = null;
        // every other time there is something, the first time for sure
        found = finds == 0 || h.getRandom().nextBoolean();
        finds++;
        h.say(found ? "Нашёл! Несу." : "Тут пусто. Дальше!");
    }

    private static void hand(ServerLevel level, Act1State state) {
        found = false;
        BODY[1].say("Вот, припас.");
        Act1.bring(level, 1, "Рыскарь принёс находку");
    }

    private static void glow(boolean on) {
        for (int i = 0; ; i++) {
            LightVillager v = Act1.villager(i);
            if (v == null) return;
            if (v.hasGlowingTag() != on) v.setGlowingTag(on);
        }
    }

    // ------------------------------------------------------------------ the Porter

    private static void porter(ServerLevel level, Act1State state, Collection<ServerPlayer> active) {
        ShadeHelper h = BODY[2];
        if (carried > 0) {
            h.show(false, true);
            if (!go(h, 2, DROP, 0.75)) return;
            int n = carried;
            carried = 0;
            Act1.bring(level, n, "Прорва донёс");
            return;
        }
        for (ServerPlayer p : active) {
            if (Act1.inside(p.position()) || p.distanceToSqr(h) > 4.5 * 4.5) continue;
            int n = Act1.take(p);
            if (n == 0) continue;
            carried = n;
            h.getNavigation().stop();
            h.say("Давай, донесу.");
            level.playSound(null, h.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.act1("take"), SoundSource.NEUTRAL, 1, 0.8F);
            return;
        }
        if (state.building && Hall.can(state)) {
            boolean there = go(h, 2, TownHall.SITE, 0.8);
            h.show(there, false);
            if (!there) return;
            face(h, new Vec3(0, h.getEyeY() + 1, 47));
            if (h.tickCount % 8 < 4) Hall.work(level, state);
            return;
        }
        if (post == null || h.tickCount % 40 < 4) {
            Spot best = post == null ? beside(Act1Map.holes(Act1.ring, false).get(0)) : post;
            double far = Double.MAX_VALUE;
            for (ServerPlayer p : active) if (Act1.inside(p.position())) for (Spot hole : Act1.holes(state)) {
                double d = p.distanceToSqr(Act1.feet(hole));
                if (d < far) {
                    far = d;
                    best = beside(hole);
                }
            }
            post = best;
        }
        h.show(false, false);
        if (go(h, 2, post, 0.85)) {
            ServerPlayer p = near(level, h, 8);
            face(h, p != null ? p.getEyePosition() : new Vec3(0, h.getEyeY(), 0));
        }
    }

    // ------------------------------------------------------------------ the player

    static void click(ServerPlayer p, ShadeHelper h) {
        if (!Act1.isHere(p.level()) || BODY[h.kind] != h) return;
        Act1State state = Act1State.get(p.server);
        p.serverLevel().playSound(null, h.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.act1(h.kind == 0 ? "gardener" : h.kind == 1 ? "scout" : "porter"), SoundSource.NEUTRAL, 0.9F, 1);
        if (!home(state, h.kind)) {
            state.found |= 1 << h.kind;
            // they set to work by themselves
            if (h.kind == 0) state.tending = true;
            if (h.kind == 2) state.building = true;
            state.setDirty();
            p.serverLevel().sendParticles(ParticleTypes.HEART, h.getX(), h.getY() + h.getBbHeight() + 0.3, h.getZ(), 4, 0.4, 0.2, 0.4, 0);
            h.say(new String[]{"Ты меня видишь? Тогда веди домой.", "Свой! Наконец-то свой!", "Я думал, про меня забыли."}[h.kind]);
            String what = new String[]{"пошла растить землю. ПКМ по ней: вернётся к цветам, с цветком свет какое-то время не жжёт.", "следит с края за жителями: они светятся сквозь стены. ПКМ по нему: пойдёт искать припасы.",
                    "ждёт у той дыры, что ближе к тебе. Подойди с припасами, он донесёт их сам. Наберётся шесть, и он возьмётся за ратушу."}[h.kind];
            for (ServerPlayer o : p.serverLevel().players()) Act1.say(o, NAMES[h.kind] + " теперь с вами: " + what, net.minecraft.ChatFormatting.LIGHT_PURPLE);
            return;
        }
        if (h.kind == 1) {
            state.searching = !state.searching;
            state.setDirty();
            h.say(state.searching ? "Понял. Иду искать!" : "Понял. Буду смотреть!");
        } else if (h.kind == 0) {
            state.tending = !state.tending;
            state.setDirty();
            h.say(state.tending ? "Пойду, разбужу землю." : "Хорошо. Вернусь к цветам.");
        }
        else if (Hall.finished(state)) h.say("Хороший дом вышел. Тёплый.");
        else {
            state.building = !state.building;
            state.setDirty();
            h.say(!state.building ? "Ладно, таскаю." : Hall.can(state) ? "Строить я люблю!" : "На часть дома надо " + TownHall.PRICE + " припасов. Жду.");
        }
    }

    static String hint(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (ShadeHelper h : new ShadeHelper[]{BODY[0], BODY[1], BODY[2], Talk.lady()}) {
            if (h == null || h.isRemoved() || h.distanceToSqr(p) > 16) continue;
            if (h.getBoundingBox().inflate(0.1).clip(eye, eye.add(look.scale(3.5))).isEmpty()) continue;
            if (h.kind > 2) return "ПКМ: поговорить";
            Act1State s = Act1State.get(p.server);
            return !home(s, h.kind) ? "ПКМ: позвать домой" : h.kind == 0 ? s.tending ? "ПКМ: пусть растит цветы" : "ПКМ: пусть растит землю" : h.kind == 1 ? s.searching ? "ПКМ: пусть следит" : "ПКМ: пусть ищет припасы" : Hall.finished(s) ? "ПКМ: поговорить" : s.building ? "ПКМ: пусть носит припасы" : "ПКМ: пусть строит ратушу";
        }
        OldRay r = Talk.ray();
        if (r != null && r.low() && r.distanceToSqr(p) < 64 && r.getBoundingBox().inflate(0.1).clip(eye, eye.add(look.scale(3.5))).isPresent()) return "ПКМ: поговорить";
        return "";
    }

    // ------------------------------------------------------------------ their feet

    /** @return whether it is there. The light lies in the middle, so a long way goes round it in short pieces. */
    private static boolean go(ShadeHelper h, int kind, Spot to, double speed) {
        Vec3 end = Act1.feet(to);
        double dx = end.x - h.getX(), dz = end.z - h.getZ(), d = Math.hypot(dx, dz);
        if (d < 1.3) {
            WAY[kind] = 0;
            if (!h.getNavigation().isDone()) h.getNavigation().stop();
            return true;
        }
        // stuck behind something for a minute: a shadow is where it wants to be
        if ((WAY[kind] += 4) > 20 * 75) {
            WAY[kind] = 0;
            h.teleportTo(end.x, end.y, end.z);
            return true;
        }
        if (!h.getNavigation().isDone() && h.tickCount % 20 >= 4) return false;
        double[] w = Act1Map.around(h.getX(), h.getZ(), end.x, end.z, Act1.ring);
        Vec3 next = w == null ? end : new Vec3(w[0], end.y, w[1]);
        h.getNavigation().moveTo(next.x, next.y, next.z, speed);
        return false;
    }

    // ------------------------------------------------------------------ for the tests

    /** All three are home and at their places. */
    static void gather(ServerLevel level, Act1State state) {
        state.found = 7;
        state.brought = 9;
        for (int i = 0; i < 3; i++) {
            body(level, i, post(i));
            Vec3 v = Act1.feet(post(i));
            BODY[i].moveTo(v.x, v.y, v.z, 180, 0);
        }
        flower(level, FLOWERS.get(0), true);
    }

    /** Somebody who waits for a word: the Porter, when there is enough to build with. */
    static Vec3 idleBuilder(Act1State s) {
        return BODY[2] != null && home(s, 2) && !s.building && Hall.can(s) ? BODY[2].position() : null;
    }

    static ShadeHelper helper(int kind) {
        return BODY[kind];
    }

    static BlockPos flowerSpot() {
        return at(FLOWERS.get(0));
    }

    private Crew() {}
}
