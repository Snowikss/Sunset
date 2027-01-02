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
 * over the land of the Darkness. They think when {@link Act1} does, and only while somebody is there.
 */
final class Crew {
    static final String[] NAMES = {"Плакальщица", "Рыскарь", "Прорва"};
    /** Where each of them is lost, and with how many things brought home it lets itself be heard (from the first minute, one after the other). */
    private static Spot lostPlace(int i) {
        return Home.land().lost.get(i);
    }

    static final Spot DROP = new Spot(2, HomeLand.FLAT, -14);
    private static final Spot BED = new Spot(-11, HomeLand.FLAT, 4), LOOKOUT = new Spot(-6, HomeLand.FLAT, 12);
    private static final List<Spot> FLOWERS = List.of(new Spot(-12, HomeLand.FLAT, 2), new Spot(-13, HomeLand.FLAT, 1), new Spot(-12, HomeLand.FLAT, 6));
    private static final double FLOWER_SECONDS = 20;
    private static final int GROW = 20 * 40;

    private static final ShadeHelper[] BODY = new ShadeHelper[3];
    private static final Map<Spot, Boolean> GROWN = new HashMap<>();
    /** Seconds of light a flower still takes upon itself. */
    private static final Map<UUID, Double> SHIELD = new HashMap<>();
    private static final int[] WAY = new int[3];
    private static int grow, carried, sniff, finds, tilled;
    private static boolean found;
    private static Spot search, plot;

    static void clear() {
        Arrays.fill(BODY, null);
        Arrays.fill(WAY, 0);
        GROWN.clear();
        SHIELD.clear();
        grow = carried = sniff = finds = 0;
        found = false;
        search = plot = null;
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
    static int lost(Act1State s) {
        for (int i = 0; i < 3; i++) if (!home(s, i) && Home.ours(s, i + 1)) return i;
        return -1;
    }

    static Spot lostAt(Act1State s) {
        int i = lost(s);
        return i < 0 ? null : lostPlace(i);
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State state, Collection<ServerPlayer> active, int step) {
        int lost = lost(state);
        for (int i = 0; i < 3; i++) if (i == lost || home(state, i)) body(level, i, home(state, i) ? post(i) : lostPlace(i));
        for (Spot f : FLOWERS) if (!GROWN.containsKey(f)) flower(level, f, false);
        if (lost >= 0) cry(level, BODY[lost]);
        if (Foes.target() >= 0) {
            for (int i = 0; i < 3; i++) if (home(state, i)) defend(level, i);
            return;
        }
        if (home(state, 0) && state.tending) tend(level, state);
        else if (home(state, 0)) garden(level, step);
        if (home(state, 1)) scout(level, state, step);
        if (home(state, 2)) porter(level, state, active);
    }

    /** They leave everything and run to the beacon the Light has come for. */
    private static void defend(ServerLevel level, int i) {
        ShadeHelper h = BODY[i];
        boolean now = h.tickCount % (i == 2 ? 36 : 24) < 4;
        LightFoe foe = Foes.help(level, h, now ? i == 2 ? 3 : 1.5 : 0);
        h.show(foe != null, false);
        if (foe == null) {
            Spot b = Home.land().beacons.get(Foes.target());
            go(h, i, new Spot(b.x() + (i - 1) * 3, b.y(), b.z() + 3), 1.1);
        } else {
            face(h, foe.getEyePosition());
            if (foe.distanceTo(h) > 2.4) h.getNavigation().moveTo(foe, 1.1);
            else h.getNavigation().stop();
        }
    }

    private static Spot post(int kind) {
        return kind == 0 ? BED : kind == 1 ? LOOKOUT : Hall.SITE;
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
        if (p == null) return;
        face(h, p.getEyePosition());
        meet(p, h);
    }

    /** What one thinks at the sight of each of them: in act 0 they were the ones to run from. The last is the nameless one. */
    private static final String[] KNOWN = {"Это же Плакальщица. От её плача мы в тот раз бежали без оглядки.", "Рыскарь! Он же всегда кидался первым…", "Прорва. Этот глотал всё подряд. А сейчас сидит и вздыхает?", "Маленькая. И даже не убегает."};
    private static final String[] FEARS = {"Не уходи… Я только плачу, я не трогаю.", "Не бей! Я ничего не брал!", "Я тебя не съем. Я и тогда не хотел.", "…"};

    /** The first sight of one of them, once for each player and each kind; the very first of all is the greatest surprise. */
    static void meet(ServerPlayer p, ShadeHelper h) {
        Act1State s = Act1State.get(p.server);
        int kind = Math.min(h.kind, 3);
        String me = p.getStringUUID(), key = me + "_met" + kind;
        if (s.seen.contains(key)) return;
        boolean first = !s.seen.contains(me + "_surprised");
        s.seen.putBoolean(key, true);
        s.seen.putBoolean(me + "_surprised", true);
        s.setDirty();
        p.playNotifySound(net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 0.8F, 1.1F);
        com.snowikss.fadedworld.game.Voices.sayTo(p, "self", first ? "Стой. Они же были злые…" : KNOWN[kind], 60);
        h.say(FEARS[kind]);
        if (!first) return;
        com.snowikss.fadedworld.game.Voices.sayTo(p, "self", KNOWN[kind], 70);
        com.snowikss.fadedworld.game.Voices.sayTo(p, "darkness", Act1Story.broken("Со света их видно такими. А теперь ты смотришь отсюда.", Act1Story.clarity(s) + 0.3), 90);
    }

    private static ServerPlayer near(ServerLevel level, ShadeHelper h, double most) {
        return level.getNearestPlayer(h.getX(), h.getY(), h.getZ(), most, e -> !e.isSpectator()) instanceof ServerPlayer p ? p : null;
    }

    static void face(ShadeHelper h, Vec3 to) {
        turn(h, to, 24);
    }

    static void turn(net.minecraft.world.entity.Mob h, Vec3 to, float most) {
        h.getLookControl().setLookAt(to.x, to.y, to.z, 20, 20);
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - h.getX()), to.z - h.getZ()));
        h.setYRot(Mth.approachDegrees(h.getYRot(), yaw, most));
        h.setYBodyRot(h.getYRot());
    }

    // ------------------------------------------------------------------ the Gardener

    /** She walks over the land that has come back and wakes what sleeps in it: the gifts ripen twice as fast. */
    private static void tend(ServerLevel level, Act1State state) {
        ShadeHelper h = BODY[0];
        if (plot == null) {
            plot = Home.somewhere(state, h.getRandom());
            tilled = 0;
        }
        boolean there = go(h, 0, plot, 0.7);
        h.show(there, false);
        if (!there) return;
        if (h.tickCount % 12 < 4) level.sendParticles(ModParticles.DARK_WISP.get(), h.getX(), h.getY() + 0.2, h.getZ(), 3, 0.8, 0.1, 0.8, 0.01);
        if ((tilled += 4) > 20 * 14) plot = null;
    }

    private static void garden(ServerLevel level, int step) {
        ShadeHelper h = BODY[0];
        plot = null;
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
        if ((grow += step) < (Works.level(Act1State.get(level.getServer()), WorksPlan.FLOWERS) >= 1 ? GROW / 2 : GROW)) return;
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
            double lasts = lasts(p);
            SHIELD.put(p.getUUID(), lasts);
            p.serverLevel().playSound(null, pos, com.snowikss.fadedworld.registry.ModSounds.act1("flower"), SoundSource.NEUTRAL, 0.8F, 1.15F);
            Act1.say(p, "Цветок тьмы с тобой: первые " + (int) lasts + " секунд свет деревни не жжёт.", net.minecraft.ChatFormatting.LIGHT_PURPLE);
            return true;
        }
        return false;
    }

    private static double lasts(ServerPlayer p) {
        return FLOWER_SECONDS * (Works.level(Act1State.get(p.server), WorksPlan.FLOWERS) >= 1 ? 1.75 : 1);
    }

    /** From the big flower house: one for the way. */
    static void give(ServerPlayer p) {
        SHIELD.put(p.getUUID(), lasts(p));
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
            boolean there = go(h, 1, found ? DROP : LOOKOUT, 0.95);
            if (found && there) hand(level, state);
            boolean watch = there && !found;
            h.show(watch, false);
            if (watch) face(h, Act1.feet(Raids.GATE).add(0, 1.5, 0));
            return;
        }
        if (found) {
            h.show(false, false);
            if (go(h, 1, DROP, 0.95)) hand(level, state);
            return;
        }
        if (search == null) {
            search = Home.somewhere(state, h.getRandom());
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
        BODY[1].say("Вот, осколок.");
        Act1.bring(level, 1, "Рыскарь принёс находку");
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
        if (Works.waits(state)) {
            Spot site = Works.PLACE[state.job];
            boolean there = go(h, 2, new Spot(site.x() - Integer.signum(site.x()) * 3, site.y(), site.z() - Integer.signum(site.z()) * 3), 0.85);
            h.show(there, false);
            if (!there) return;
            face(h, Act1.feet(site).add(0, 1.5, 0));
            if (h.tickCount % 8 < 4) Works.work(level, state);
            return;
        }
        if (state.building && Hall.can(state)) {
            boolean there = go(h, 2, Hall.SITE, 0.8);
            h.show(there, false);
            if (!there) return;
            face(h, new Vec3(0.5, h.getEyeY() + 1, 0.5));
            if (h.tickCount % 8 < 4) Hall.work(level, state);
            return;
        }
        h.show(false, false);
        if (go(h, 2, Hall.SITE, 0.85)) {
            ServerPlayer p = near(level, h, 8);
            face(h, p != null ? p.getEyePosition() : Act1.feet(HomeLand.WAKE).add(0, 1.5, 0));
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
            String what = new String[]{"будит землю, и осколки ночи растут вдвое быстрее. ПКМ по ней: вырастит у дома цветы, с цветком луч какое-то время не жжёт.", "сторожит врата. ПКМ по нему: пойдёт рыскать по нашей земле за осколками ночи.",
                    "строит. Подойди к нему с ношей, донесёт сам. Наберётся шесть осколков ночи, и он возьмётся за дом."}[h.kind];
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
            h.say(!state.building ? "Ладно, таскаю." : Hall.can(state) ? "Строить я люблю!" : "На часть дома надо " + TownHall.PRICE + " осколков ночи. Жду.");
        }
    }

    static String hint(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (ShadeHelper h : new ShadeHelper[]{BODY[0], BODY[1], BODY[2], Talk.lady()}) {
            if (h == null || h.isRemoved() || h.distanceToSqr(p) > 16) continue;
            if (h.getBoundingBox().inflate(0.1).clip(eye, eye.add(look.scale(3.5))).isEmpty()) continue;
            if (h.kind > 2) return "ПКМ: поговорить";
            Act1State s = Act1State.get(p.server);
            return !home(s, h.kind) ? "ПКМ: позвать домой" : h.kind == 0 ? s.tending ? "ПКМ: пусть растит цветы" : "ПКМ: пусть будит землю" : h.kind == 1 ? s.searching ? "ПКМ: пусть сторожит" : "ПКМ: пусть ищет осколки" : Hall.finished(s) ? "ПКМ: поговорить" : s.building ? "ПКМ: пусть носит находки" : "ПКМ: пусть строит дом";
        }
        OldRay r = Talk.ray();
        if (r != null && r.low() && r.distanceToSqr(p) < 64 && r.getBoundingBox().inflate(0.1).clip(eye, eye.add(look.scale(3.5))).isPresent()) return "ПКМ: поговорить";
        return Folk.hint(p);
    }

    // ------------------------------------------------------------------ their feet

    private static boolean go(ShadeHelper h, int kind, Spot to, double speed) {
        return go(h, WAY, kind, to, speed);
    }

    /** way[kind]: how long it has been on its way. @return whether it is there. */
    static boolean go(ShadeHelper h, int[] way, int kind, Spot to, double speed) {
        Vec3 end = Act1.feet(to);
        double dx = end.x - h.getX(), dz = end.z - h.getZ(), d = Math.hypot(dx, dz);
        if (d < 1.3) {
            way[kind] = 0;
            if (!h.getNavigation().isDone()) h.getNavigation().stop();
            return true;
        }
        // stuck behind something for a minute: a shadow is where it wants to be
        if ((way[kind] += 4) > 20 * 40) {
            way[kind] = 0;
            h.teleportTo(end.x, end.y, end.z);
            return true;
        }
        if (!h.getNavigation().isDone() && h.tickCount % 20 >= 4) return false;
        // a long way is walked in pieces, round the tree in the middle
        Vec3 next = end;
        if (d > 18) {
            double x = h.getX() + dx / d * 14, z = h.getZ() + dz / d * 14, mid = Math.hypot(x, z);
            if (mid < 15) {
                x *= 15 / Math.max(mid, 1);
                z *= 15 / Math.max(mid, 1);
            }
            next = new Vec3(x, 64 + Home.land().height(Mth.floor(x), Mth.floor(z)), z);
        }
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
