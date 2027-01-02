package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The nameless shades: the little people of the Darkness's land. They live where the land is ours; for a keepsake one of them makes friends and takes work. */
final class Folk {
    static final int HAUL = 1, DIG = 2, GROW = 3, BUILD = 4, LAMPS = 5, WATCH = 6, JOBS = 6;
    static final String[] DOES = {"без дела", "носит осколки", "копает", "растит", "строит", "светит", "сторожит"};
    private static final String[] YES = {"Посижу.", "Носить? Ноги быстрые!", "Копать люблю.", "Полью, подрастёт.", "Где стучать?", "Зажгу, чтобы тебе было легче.", "Никто не пройдёт!"};
    private static final String[] WILD = {"Ты из дома с луной?", "Тсс. Там, за краем, горячо.", "Я потерял свою вещь. Не видал?", "Ой!", "Здесь раньше пели.", "А она правда вернулась?"};

    private static final class One {
        ShadeHelper body;
        /** Which of those who have joined, -1 = a wild one. */
        int friend;
        int clock, way, load;
        Spot to;

        One(int friend) {
            this.friend = friend;
        }
    }

    private static final List<One> ALL = new ArrayList<>();

    static void clear() {
        ALL.clear();
    }

    static void discard() {
        for (One o : ALL) if (o.body != null) o.body.discard();
        ALL.clear();
    }

    private static int job(Act1State s, One o) {
        return o.friend < 0 ? 0 : s.jobs[o.friend];
    }

    static int many(Act1State s, int job) {
        int n = 0;
        for (int i = 0; i < s.hired; i++) if (s.jobs[i] == job) n++;
        return n;
    }

    /** What the lamps of the shades give: on our own land the heat goes away faster. */
    static double rest(Act1State s) {
        return 1 + 0.6 * many(s, LAMPS);
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State s, int step) {
        int wild = Math.min(7, 2 + Home.taken(s));
        for (int i = 0; i < s.hired; i++) {
            int n = i;
            if (ALL.stream().noneMatch(o -> o.friend == n)) ALL.add(new One(n));
        }
        while (ALL.stream().filter(o -> o.friend < 0).count() < wild) ALL.add(new One(-1));
        for (One o : new ArrayList<>(ALL)) {
            if (o.body == null || o.body.isRemoved() || o.body.level() != level) {
                o.body = ModEntities.SHADE_NAMELESS.get().create(level);
                Spot at = Home.somewhere(s, level.random);
                Vec3 v = Act1.feet(at);
                o.body.moveTo(v.x, v.y, v.z, level.random.nextInt(360), 0);
                o.body.look(level.random.nextInt(3));
                level.addFreshEntity(o.body);
                o.to = null;
                o.load = 0;
            }
            if (o.body.jobKind() != job(s, o)) {
                // it changes its clothes in a puff of dusk
                level.sendParticles(ModParticles.DARK_WISP.get(), o.body.getX(), o.body.getY() + 0.5, o.body.getZ(), 24, 0.25, 0.35, 0.25, 0.02);
                o.body.job(job(s, o));
            }
            o.body.idle(0);
            live(level, s, o, step);
        }
    }

    private static boolean go(One o, Spot to, double speed) {
        int[] way = {o.way};
        boolean there = Crew.go(o.body, way, 0, to, speed);
        o.way = way[0];
        return there;
    }

    private static boolean home(ServerLevel level, Act1State s, One o) {
        o.body.show(false, true);
        if (!go(o, Crew.DROP, 0.9)) return false;
        int n = o.load % 10, sparks = o.load / 10;
        o.load = 0;
        s.stock += n;
        s.sparks += sparks;
        s.brought += n;
        s.setDirty();
        level.sendParticles(ModParticles.DARK_WISP.get(), o.body.getX(), o.body.getY() + 0.7, o.body.getZ(), 10, 0.2, 0.3, 0.2, 0.02);
        level.playSound(null, o.body.blockPosition(), ModSounds.act1("give"), SoundSource.NEUTRAL, 0.5F, 1.4F);
        o.body.show(false, false);
        return true;
    }

    private static void live(ServerLevel level, Act1State s, One o, int step) {
        ShadeHelper h = o.body;
        long now = level.getGameTime();
        int job = job(s, o);
        if (Foes.target() >= 0 && job != WATCH && o.friend >= 0) {
            // the Light is on our land: whoever does not fight hides at home
            o.to = null;
            h.show(false, o.load > 0);
            go(o, new Spot(-2 + o.friend * 2, HomeLand.FLAT, -12), 1.1);
            return;
        }
        if (o.load > 0) {
            home(level, s, o);
            return;
        }
        switch (job) {
            case HAUL -> {
                if (o.to == null || !Home.ripe(o.to)) o.to = Home.anyGift(s, h);
                if (o.to == null) idle(level, s, o, step);
                else {
                    boolean there = go(o, o.to, 0.95);
                    h.show(there, false);
                    if (!there) o.clock = 0;
                    else if ((o.clock += step) >= 24) {
                        if (Home.pluck(level, s, o.to)) o.load = 1;
                        o.to = null;
                    }
                }
            }
            case DIG, GROW -> {
                if (o.to == null) {
                    o.to = Home.somewhere(s, level.random);
                    o.clock = 0;
                }
                boolean there = go(o, o.to, 0.8);
                h.show(there, false);
                if (!there) return;
                o.clock += step;
                if (o.clock % 16 < step) {
                    Vec3 v = h.position().add(h.getLookAngle().multiply(0.6, 0, 0.6));
                    level.sendParticles(job == DIG ? ParticleTypes.CRIT : ModParticles.DARK_WISP.get(), v.x, v.y + 0.15, v.z, 4, 0.2, 0.1, 0.2, 0.02);
                    level.playSound(null, h.blockPosition(), job == DIG ? SoundEvents.AMETHYST_BLOCK_HIT : SoundEvents.BONE_MEAL_USE, SoundSource.NEUTRAL, 0.35F, 0.9F + level.random.nextFloat() * 0.3F);
                }
                if (o.clock < (job == DIG ? 20 * 55 : 20 * 25)) return;
                o.to = null;
                if (job == GROW) Home.ripen(level, h);
                else o.load = level.random.nextInt(5) == 0 ? 10 : 1;
            }
            case BUILD -> {
                Spot site = Works.waits(s) ? Works.PLACE[s.job] : s.building && Hall.can(s) ? Hall.SITE : null;
                if (site == null) {
                    idle(level, s, o, step);
                    return;
                }
                int side = o.friend % 2 == 0 ? 2 : -2;
                boolean there = go(o, Works.waits(s) ? new Spot(site.x() - Integer.signum(site.x()) * 3 + side, site.y(), site.z() - Integer.signum(site.z()) * 3) : new Spot(site.x() + side, site.y(), site.z()), 0.9);
                h.show(there, false);
                if (!there) return;
                Crew.face(h, Works.waits(s) ? Act1.feet(site).add(0, 1, 0) : new Vec3(0.5, h.getEyeY() + 1, 0.5));
                if ((o.clock += step) % 32 < step) {
                    if (Works.waits(s)) Works.work(level, s);
                    else Hall.work(level, s);
                }
            }
            case LAMPS -> {
                // from one thing of the glade to the next, and where it stands it glows
                if (o.to == null) {
                    double a = level.random.nextDouble() * Math.PI * 2, d = 12 + level.random.nextDouble() * 9;
                    int x = (int) (Math.cos(a) * d), z = (int) (Math.sin(a) * d);
                    if (!Home.land().free(x, z)) return;
                    o.to = Home.land().on(x, z);
                    o.clock = 0;
                }
                boolean there = go(o, o.to, 0.7);
                h.show(there, false);
                if (now % 8 < step) level.sendParticles(ParticleTypes.GLOW, h.getX(), h.getY() + 1.1, h.getZ(), 1, 0.2, 0.2, 0.2, 0);
                if (there && (o.clock += step) > 20 * 12) o.to = null;
            }
            case WATCH -> watch(level, s, o, step);
            default -> idle(level, s, o, step);
        }
    }

    /** It stands where our land ends, and whoever comes near from the other side is seen by everybody. */
    private static void watch(ServerLevel level, Act1State s, One o, int step) {
        ShadeHelper h = o.body;
        if (Foes.target() >= 0) {
            LightFoe foe = Foes.help(level, h, h.tickCount % 24 < 4 ? 1.2 : 0);
            h.show(foe != null, false);
            Spot b = Home.land().beacons.get(Foes.target());
            if (foe == null) go(o, new Spot(b.x() + 3, b.y(), b.z() - 2 + o.friend), 1.15);
            else {
                Crew.face(h, foe.getEyePosition());
                if (foe.distanceTo(h) > 2) h.getNavigation().moveTo(foe, 1.15);
            }
            return;
        }
        if (o.to == null) {
            int next = Home.nextBeacon(s);
            if (next < 0) {
                idle(level, s, o, step);
                return;
            }
            Spot b = Home.land().beacons.get(next);
            double d = Math.hypot(b.x(), b.z());
            // from its beacon towards the glade, as long as it is not ours
            for (double k = 1; k > 0 && o.to == null; k -= 0.02) {
                int x = (int) Math.round(b.x() * k), z = (int) Math.round(b.z() * k) + o.friend;
                if (Home.ours(s, Home.land().part(x, z)) && Home.land().free(x, z) && d * (1 - k) > 2) o.to = Home.land().on(x, z);
            }
            o.clock = 0;
            if (o.to == null) return;
        }
        boolean there = go(o, o.to, 0.9);
        h.show(there, false);
        if (!there) return;
        int next = Home.nextBeacon(s);
        if (next >= 0) Crew.face(h, Act1.feet(Home.land().beacons.get(next)));
        if (h.tickCount % 20 < step) for (LightFoe f : level.getEntitiesOfClass(LightFoe.class, h.getBoundingBox().inflate(26))) if (f.kind <= FoePlan.KNIGHT) f.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 40, 0, false, false));
        if ((o.clock += step) > 20 * 60) o.to = null;
    }

    private static void idle(ServerLevel level, Act1State s, One o, int step) {
        ShadeHelper h = o.body;
        h.show(false, false);
        if (o.to == null) {
            o.to = Home.somewhere(s, level.random);
            o.clock = 0;
        }
        ServerPlayer near = level.getNearestPlayer(h, 6) instanceof ServerPlayer p && !p.isSpectator() ? p : null;
        if (near != null && o.friend < 0) {
            // shy, but curious: it stands still and looks
            h.getNavigation().stop();
            Crew.face(h, near.getEyePosition());
            Crew.meet(near, h);
            return;
        }
        if (!go(o, o.to, 0.6)) return;
        h.idle(1 + Math.floorMod(h.getId() + o.to.x(), 3));
        if ((o.clock += step) > 20 * (14 + h.getId() % 12)) o.to = null;
    }

    // ------------------------------------------------------------------ the player

    private static One of(ShadeHelper h) {
        for (One o : ALL) if (o.body == h) return o;
        return null;
    }

    static void click(ServerPlayer p, ShadeHelper h) {
        One o = of(h);
        if (o == null || !Act1.isHere(p.level())) return;
        ServerLevel level = p.serverLevel();
        Act1State s = Act1State.get(p.server);
        level.playSound(null, h.blockPosition(), ModSounds.act1("scout"), SoundSource.NEUTRAL, 0.7F, 1.5F);
        if (o.friend >= 0) {
            s.jobs[o.friend] = (s.jobs[o.friend] + 1) % (JOBS + 1);
            s.setDirty();
            o.to = null;
            o.clock = 0;
            h.say(YES[s.jobs[o.friend]]);
            return;
        }
        int price = WorksPlan.hire(s.hired);
        if (s.hired >= WorksPlan.MOST || s.keeps < price) {
            h.say(s.hired >= WorksPlan.MOST ? "У тебя и так шумно." : WILD[level.random.nextInt(WILD.length)]);
            return;
        }
        s.keeps -= price;
        join(level, s, o);
    }

    private static void join(ServerLevel level, Act1State s, One o) {
        o.friend = s.hired++;
        s.jobs[o.friend] = HAUL;
        s.setDirty();
        o.to = null;
        level.sendParticles(ParticleTypes.HEART, o.body.getX(), o.body.getY() + 1.2, o.body.getZ(), 4, 0.3, 0.2, 0.3, 0);
        o.body.say("Это же моё! Я с тобой!");
        for (ServerPlayer p : level.players()) Act1.say(p, "Безымянная тень теперь своя. ПКМ по ней меняет дело.", ChatFormatting.LIGHT_PURPLE);
    }

    /** From the circle: whoever is nearest to the player comes. */
    static void call(ServerPlayer p, Act1State s) {
        One best = null;
        for (One o : ALL) if (o.friend < 0 && o.body != null && (best == null || o.body.distanceToSqr(p) < best.body.distanceToSqr(p))) best = o;
        if (best == null) ALL.add(best = new One(-1));
        if (best.body != null) join(p.serverLevel(), s, best);
        else {
            best.friend = s.hired++;
            s.jobs[best.friend] = HAUL;
        }
    }

    static String hint(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Act1State s = Act1State.get(p.server);
        for (One o : ALL) {
            if (o.body == null || o.body.isRemoved() || o.body.distanceToSqr(p) > 16 || o.body.getBoundingBox().inflate(0.15).clip(eye, eye.add(look.scale(3.5))).isEmpty()) continue;
            if (o.friend >= 0) return "ПКМ: дать другое дело (сейчас " + DOES[s.jobs[o.friend]] + ")";
            int price = WorksPlan.hire(s.hired);
            return s.hired >= WorksPlan.MOST ? "Безымянная тень" : s.keeps >= price ? "ПКМ: отдать памятки (" + price + "), пусть живёт с нами" : "Безымянная тень. Хочет памяток: " + price;
        }
        return "";
    }

    /** For the films: so many friends, each with the next job. */
    static void gather(ServerLevel level, Act1State s, int n) {
        for (int i = s.hired; i < Math.min(n, WorksPlan.MOST); i++) s.jobs[s.hired++] = i % JOBS + 1;
        s.setDirty();
    }

    static List<ShadeHelper> bodies() {
        return ALL.stream().filter(o -> o.body != null).map(o -> o.body).toList();
    }

    private Folk() {}
}
