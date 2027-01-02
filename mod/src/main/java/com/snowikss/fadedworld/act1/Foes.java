package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The guards of the beacons: who stands where, what they see, how they strike and are struck. They never set a foot on land that is ours. */
final class Foes {
    private static final int AGAIN = 20 * 60 * 6;

    private static final class Guard {
        final int beacon, kind;
        LightFoe body;
        ServerPlayer prey;
        double noticed;
        /** Ticks: since the blow began (-1 none), until the next one, until it may be there again. */
        int blow = -1, rest, pause;
        long back;
        boolean landed;
        /** It has come to take a part back: our land does not stop it. */
        boolean comes;
        /** It has no beacon to guard: it wanders round this place. */
        Spot den;
        Vec3 lost;

        Guard(int beacon, int kind) {
            this.beacon = beacon;
            this.kind = kind;
        }
    }

    private static final List<Guard> ALL = new ArrayList<>();
    private static final Map<UUID, Long> SWUNG = new HashMap<>(), CUT_OFF = new HashMap<>();

    static void clear() {
        target = -1;
        calm = FoePlan.CALM;
        ALL.clear();
        SWUNG.clear();
        CUT_OFF.clear();
    }

    static void discard() {
        target = -1;
        calm = Math.max(calm, 20 * 90);
        for (Guard g : ALL) if (g.body != null) g.body.discard();
        ALL.clear();
    }

    /** The first blade is given by the house, together with the gate. */
    static boolean armed(Act1State s) {
        return s.stage >= 1;
    }

    /** The lamplighter has cut the shadow off: no skills for a while. */
    static boolean shadowless(UUID id, long now) {
        return CUT_OFF.getOrDefault(id, 0L) > now;
    }

    /** Somebody at this beacon is awake. */
    static boolean guarded(int beacon) {
        for (Guard g : ALL) if (!g.comes && g.den == null && g.beacon == beacon && g.body != null && g.body.isAlive() && g.prey != null) return true;
        return false;
    }

    static int alive(int beacon) {
        int n = 0;
        for (Guard g : ALL) if (g.beacon == beacon && g.den == null && g.body != null && g.body.isAlive()) n++;
        return n;
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State s, Collection<ServerPlayer> active, int step) {
        arrows(level);
        HomeLand land = Home.land();
        long now = level.getGameTime();
        int ring = Home.ringOf(s);
        for (int i = ring * 3; i < ring * 3 + 3; i++) {
            int b = i;
            if (Home.lit(s, i) && armed(s) && ALL.stream().noneMatch(g -> !g.comes && g.beacon == b)) {
                for (int k : FoePlan.GUARDS[i]) ALL.add(new Guard(i, k));
                for (int k : FoePlan.ROAM[i]) {
                    Guard g = new Guard(i, k);
                    g.den = Wild.place(level, i);
                    if (g.den != null) ALL.add(g);
                }
            }
        }
        attack(level, s, land, active, step);
        for (Guard g : new ArrayList<>(ALL)) {
            if (g.comes) {
                if (g.body.isAlive() && !g.body.isRemoved()) think(level, s, land, g, active, step);
                else ALL.remove(g);
                continue;
            }
            if (!Home.lit(s, g.beacon)) {
                // without its beacon it has nothing to live on
                if (g.body != null && g.body.isAlive()) fade(level, g.body);
                ALL.remove(g);
                continue;
            }
            if (g.body == null || g.body.isRemoved() || g.body.level() != level || !g.body.isAlive()) {
                if (g.back == 0) g.back = g.body == null ? now : now + AGAIN;
                if (now < g.back) continue;
                g.back = 0;
                g.prey = null;
                g.noticed = 0;
                g.blow = -1;
                g.body = type(g.kind).create(level);
                Vec3 v = Act1.feet(post(land, g, level));
                g.body.moveTo(v.x, v.y, v.z, level.random.nextFloat() * 360, 0);
                level.addFreshEntity(g.body);
            }
            think(level, s, land, g, active, step);
        }
    }

    private static net.minecraft.world.entity.EntityType<LightFoe> type(int kind) {
        return ModEntities.LIGHT_FOES.get(kind).get();
    }

    /** Some free place round its beacon, on land that is still burnt. */
    private static Spot post(HomeLand land, Guard g, ServerLevel level) {
        Spot b = g.den != null ? g.den : land.beacons.get(g.beacon);
        for (int t = 0; t < 40; t++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = 4.5 + level.random.nextDouble() * (g.den != null ? 10 : 6);
            int x = (int) Math.round(b.x() + Math.cos(a) * d), z = (int) Math.round(b.z() + Math.sin(a) * d);
            if (land.part(x, z) == g.beacon + 1 && land.free(x, z) && Math.abs(land.height(x, z) - b.y()) < 5) return land.on(x, z);
        }
        return new Spot(b.x() + 3, land.height(b.x() + 3, b.z()), b.z());
    }

    private static boolean allowed(HomeLand land, Act1State s, Guard g, double x, double z) {
        if (g.comes) return Math.hypot(x, z) < s.ring - 1;
        Spot b = g.den != null ? g.den : land.beacons.get(g.beacon);
        return Math.hypot(x - b.x(), z - b.z()) < FoePlan.LEASH && !Home.ours(s, land.part(Mth.floor(x), Mth.floor(z))) && Math.hypot(x, z) < s.ring - 1;
    }

    private static void think(ServerLevel level, Act1State s, HomeLand land, Guard g, Collection<ServerPlayer> active, int step) {
        LightFoe me = g.body;
        FoePlan.Kind k = FoePlan.KINDS[g.kind];
        if (g.rest > 0) g.rest -= step;
        // a blow goes its way, whatever happens
        if (g.blow >= 0) {
            g.blow += step;
            me.getNavigation().stop();
            if (g.prey != null && g.blow < k.blow() * 0.4) face(me, g.prey.position(), 20);
            if (!g.landed && g.blow >= k.blow() * FoePlan.LANDS) {
                g.landed = true;
                land(level, s, g, active);
            }
            if (g.blow >= k.blow()) {
                g.blow = -1;
                g.rest = k.rest();
                me.strike(0);
            }
            return;
        }
        // whom it sees
        ServerPlayer best = null;
        double near = 1e9;
        long now = level.getGameTime();
        for (ServerPlayer p : active) {
            double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ(), d = Math.hypot(dx, dz);
            if (d >= near || Raids.hidden(p.getUUID(), now) || !allowed(land, s, g, p.getX(), p.getZ()) || Math.abs(p.getY() - me.getY()) > 7) continue;
            if (!FoePlan.sees(me.getYRot(), dx, dz, p.isShiftKeyDown(), g.prey == p) || d > 2 && !me.hasLineOfSight(p)) continue;
            near = d;
            best = p;
        }
        if (best == null) g.noticed = Math.max(0, g.noticed - step / 20.0 * 0.25);
        else {
            g.noticed = Math.min(1, g.noticed + step / 20.0 / (near < 5 ? 0.5 : 1.4));
            g.lost = best.position();
        }
        boolean knew = g.prey != null;
        if (g.noticed >= 1 && best != null) g.prey = best;
        if (g.noticed <= 0 || g.prey != null && !active.contains(g.prey)) g.prey = null;
        if (g.prey != null && !knew) level.playSound(null, me.blockPosition(), ModSounds.act1("notice"), SoundSource.HOSTILE, 1, g.kind == FoePlan.HOUND ? 0.7F : 0.9F);
        me.alert(g.noticed > 0.3);
        if (g.prey != null && best == g.prey) {
            face(me, g.prey.position(), 14);
            if (near < k.reach() && g.rest <= 0) {
                g.blow = 0;
                g.landed = false;
                me.strike(k.blow());
                level.playSound(null, me.blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 0.6F, 1.5F - g.kind * 0.2F);
            } else if (near > k.reach() * 0.8) me.getNavigation().moveTo(g.prey, k.speed());
            else me.getNavigation().stop();
        } else if (g.noticed > 0 && g.lost != null && allowed(land, s, g, g.lost.x, g.lost.z)) {
            // it goes to look where it saw somebody last
            if (me.position().distanceTo(g.lost) > 1.6) {
                if (me.getNavigation().isDone()) me.getNavigation().moveTo(g.lost.x, g.lost.y, g.lost.z, 0.8);
            } else me.setYRot(me.getYRot() + 8);
        } else if (g.comes) {
            Vec3 b = Act1.feet(land.beacons.get(g.beacon));
            if (Math.hypot(b.x - me.getX(), b.z - me.getZ()) > 3.4) {
                if (me.getNavigation().isDone() || now % 20 < step) me.getNavigation().moveTo(b.x, b.y, b.z, 0.8);
            } else {
                me.getNavigation().stop();
                face(me, b, 20);
                relit += step;
                level.sendParticles(ParticleTypes.END_ROD, b.x, b.y + 1 + relit * 2.5 / FoePlan.RELIGHT, b.z, 3, 0.4, 0.3, 0.4, 0.02);
            }
        } else {
            if (!allowed(land, s, g, me.getX(), me.getZ())) {
                Spot to = post(land, g, level);
                Vec3 v = Act1.feet(to);
                if (me.getNavigation().isDone()) me.getNavigation().moveTo(v.x, v.y, v.z, 1);
            } else if (me.getNavigation().isDone() && (g.pause -= step) <= 0) {
                g.pause = 60 + level.random.nextInt(120);
                Vec3 v = Act1.feet(post(land, g, level));
                me.getNavigation().moveTo(v.x, v.y, v.z, 0.55);
            }
        }
        // the border of our land is the end of its world
        if (!g.comes && Home.ours(s, land.part(me.getBlockX(), me.getBlockZ()))) {
            Spot b = land.beacons.get(g.beacon);
            Vec3 away = new Vec3(b.x() - me.getX(), 0, b.z() - me.getZ()).normalize().scale(0.35);
            me.getNavigation().stop();
            me.setDeltaMovement(away.x, me.getDeltaMovement().y, away.z);
            if (level.getGameTime() % 20 < step) level.sendParticles(ParticleTypes.SMOKE, me.getX(), me.getY() + 0.5, me.getZ(), 8, 0.4, 0.5, 0.4, 0.02);
        }
    }

    // ------------------------------------------------------------------ the Light wants its land back

    private static int target = -1, calm = FoePlan.CALM, relit, stuck;

    /** The beacon the Light is on its way to, or -1. */
    static int target() {
        return target;
    }

    static int relit() {
        return relit * 100 / FoePlan.RELIGHT;
    }

    private static void attack(ServerLevel level, Act1State s, HomeLand land, Collection<ServerPlayer> active, int step) {
        if (target < 0) {
            if (active.isEmpty() || s.ending == 1 || Home.taken(s) < 3 || s.raids < 1 || Home.blooming() || (calm -= step) > 0) return;
            List<Integer> ours = new ArrayList<>();
            for (int i = 0; i < HomeLand.PARTS; i++) if (!Home.lit(s, i)) ours.add(i);
            begin(level, s, land, ours.get(level.random.nextInt(ours.size())));
            return;
        }
        List<Guard> here = ALL.stream().filter(g -> g.comes && g.body.isAlive()).toList();
        if (relit >= FoePlan.RELIGHT) {
            int lost = target;
            for (Guard g : here) fade(level, g.body);
            ALL.removeIf(g -> g.comes);
            target = -1;
            calm = FoePlan.CALM;
            Home.lose(level, s, lost);
        } else if (here.isEmpty() || (stuck += step) > 20 * 60 * 5) {
            for (Guard g : here) fade(level, g.body);
            ALL.removeIf(g -> g.comes);
            target = -1;
            calm = FoePlan.CALM;
            s.held++;
            s.stock += 4;
            s.keeps++;
            s.setDirty();
            for (ServerPlayer p : level.players()) {
                p.playNotifySound(ModSounds.act1("raid_won"), SoundSource.PLAYERS, 0.8F, 1.1F);
                Act1.say(p, "Отбились! После них осталось: осколки +4, памятка +1.", ChatFormatting.GOLD);
            }
        }
    }

    static void begin(ServerLevel level, Act1State s, HomeLand land, int at) {
        target = at;
        relit = stuck = 0;
        Spot b = land.beacons.get(at);
        double turn = Math.atan2(b.z(), b.x());
        for (int k : FoePlan.wave(Home.taken(s))) {
            Guard g = new Guard(at, k);
            g.comes = true;
            g.body = type(k).create(level);
            Spot from = null;
            for (int t = 0; t < 60 && from == null; t++) {
                double a = turn + (level.random.nextDouble() - 0.5) * 0.5, d = s.ring - 3 - level.random.nextDouble() * 5;
                int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
                if (land.free(x, z) && land.height(x, z) >= HomeLand.WATER) from = land.on(x, z);
            }
            if (from == null) from = new Spot(b.x() + 4, land.height(b.x() + 4, b.z()), b.z());
            Vec3 v = Act1.feet(from);
            g.body.moveTo(v.x, v.y, v.z, 0, 0);
            level.addFreshEntity(g.body);
            level.sendParticles(ParticleTypes.FLASH, v.x, v.y + 1, v.z, 1, 0, 0, 0, 0);
            ALL.add(g);
        }
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(ModSounds.act1("alarm"), SoundSource.NEUTRAL, 1, 0.8F);
            Act1.say(p, "Свет идёт назад: «" + HomeLand.PART.get(at).name() + "». Не дай им зажечь маяк!", ChatFormatting.GOLD);
        }
    }

    /** A shadow of ours strikes whoever of them is near. */
    static LightFoe help(ServerLevel level, ShadeHelper h, double much) {
        Guard near = null;
        for (Guard g : ALL) if (g.comes && g.body.isAlive() && g.body.distanceTo(h) < 12 && (near == null || g.body.distanceTo(h) < near.body.distanceTo(h))) near = g;
        if (near == null) return null;
        LightFoe foe = near.body;
        if (much <= 0 || foe.distanceTo(h) > 3.2) return foe;
        foe.invulnerableTime = 0;
        foe.open = true;
        foe.hurt(level.damageSources().mobAttack(h), (float) much);
        foe.open = false;
        level.sendParticles(ModParticles.DARK_WISP.get(), foe.getX(), foe.getY() + 1, foe.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
        level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 0.7F, 0.7F);
        if (!foe.isAlive()) fell(level, Act1State.get(level.getServer()), near);
        return foe;
    }

    /** Something has cried out in fright: whoever is near goes to look. */
    static void hear(Vec3 from, Vec3 there, double far) {
        for (Guard g : ALL) if (!g.comes && g.prey == null && g.body != null && g.body.isAlive() && g.body.position().distanceTo(from) < far) {
            g.noticed = Math.max(g.noticed, 0.9);
            g.lost = there;
        }
    }

    private static void face(LightFoe me, Vec3 to, float turn) {
        me.getLookControl().setLookAt(to.x, to.y + 1.2, to.z, 30, 30);
        me.setYRot(Mth.approachDegrees(me.getYRot(), (float) Math.toDegrees(Math.atan2(-(to.x - me.getX()), to.z - me.getZ())), turn));
        me.setYBodyRot(me.getYRot());
    }

    // ------------------------------------------------------------------ their blows

    private static void land(ServerLevel level, Act1State s, Guard g, Collection<ServerPlayer> active) {
        LightFoe me = g.body;
        FoePlan.Kind k = FoePlan.KINDS[g.kind];
        boolean round = g.kind == FoePlan.BELL;
        Vec3 at = me.position();
        if (round) {
            level.playSound(null, me.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2, 0.6F);
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20;
                level.sendParticles(ParticleTypes.END_ROD, at.x + Math.cos(a) * 2, at.y + 0.3, at.z + Math.sin(a) * 2, 0, Math.cos(a), 0.02, Math.sin(a), 0.35);
            }
            // whoever hears it knows now where to go
            for (Guard o : ALL) if (o.beacon == g.beacon && o != g && o.body != null && o.body.isAlive() && o.prey == null && g.prey != null) {
                o.noticed = 1;
                o.lost = g.prey.position();
            }
        } else level.playSound(null, me.blockPosition(), g.kind == FoePlan.KNIGHT ? SoundEvents.SHIELD_BLOCK : SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.9F, g.kind == FoePlan.HOUND ? 1.3F : 0.8F);
        long now = level.getGameTime();
        for (ServerPlayer p : active) {
            double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ(), d = Math.hypot(dx, dz);
            if (d > k.reach() + 0.7 || Math.abs(p.getY() - me.getY()) > 2.2 || Raids.hidden(p.getUUID(), now) || !round && FoePlan.facing(me.getYRot(), dx, dz) < 0.5) continue;
            Home.scorch(p, k.heat() * (Raids.cool(p.getUUID(), now) ? 0.5 : 1));
            p.knockback(k.push(), -dx, -dz);
            p.hurtMarked = true;
            p.level().broadcastDamageEvent(p, level.damageSources().mobAttack(me));
            level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
            if (g.kind == FoePlan.LAMPLIGHTER) {
                CUT_OFF.put(p.getUUID(), now + 20 * 6);
                Act1.say(p, "Он отрезал тебе тень. Сейчас отрастёт.", ChatFormatting.GRAY);
            }
        }
    }

    private static void fade(ServerLevel level, LightFoe e) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 24, 0.4, 0.8, 0.4, 0.03);
        level.sendParticles(ModParticles.DARK_WISP.get(), e.getX(), e.getY() + 1, e.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        level.playSound(null, e.blockPosition(), ModSounds.act1("lamp_out"), SoundSource.HOSTILE, 1, 0.7F);
        e.discard();
    }

    // ------------------------------------------------------------------ the blade of the player

    /** A cut at whoever it was. */
    static void hit(ServerPlayer p, Entity who) {
        Giant.hit(p, who);
        Beasts.hit(p, who);
        Act1State s = Act1State.get(p.server);
        if (!(who instanceof LightFoe foe) || !foe.isAlive() || p.isSpectator() || !armed(s) || !p.getMainHandItem().is(ModItems.DUSK_BLADE.get())) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        if (SWUNG.getOrDefault(p.getUUID(), 0L) > now || p.distanceTo(foe) > 4.5) return;
        SWUNG.put(p.getUUID(), now + FoePlan.SWING);
        Guard g = ALL.stream().filter(x -> x.body == foe).findFirst().orElse(null);
        if (g == null) return;
        boolean aware = g.prey != null, busy = g.blow >= 0 || g.rest > 0;
        double cos = FoePlan.facing(foe.getYRot(), p.getX() - foe.getX(), p.getZ() - foe.getZ());
        wound(p, s, g, cos, FoePlan.cut(g.kind, cos, busy, aware) * (1 + 0.25 * s.blade) * (s.ending == 2 ? 2 : 1));
    }

    private static void wound(ServerPlayer p, Act1State s, Guard g, double cos, double cut) {
        ServerLevel level = p.serverLevel();
        LightFoe foe = g.body;
        boolean aware = g.prey != null;
        Vec3 c = foe.position().add(0, foe.getBbHeight() * 0.6, 0);
        if (cut <= 0) {
            level.playSound(null, foe.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1, 1.3F);
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.2);
        } else {
            foe.invulnerableTime = 0;
            foe.open = true;
            foe.hurt(level.damageSources().playerAttack(p), (float) cut);
            foe.open = false;
            level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y, c.z, cut > FoePlan.BLADE ? 26 : 12, 0.3, 0.4, 0.3, 0.06);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            level.playSound(null, foe.blockPosition(), aware ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.9F);
            // a cut from behind in the middle of its lift breaks the blow off
            if (g.blow >= 0 && !g.landed && cos < -0.3) {
                g.blow = -1;
                g.rest = 20;
                foe.strike(0);
            }
        }
        g.noticed = 1;
        g.prey = p;
        g.lost = p.position();
        if (!foe.isAlive()) fell(level, s, g);
    }

    // ------------------------------------------------------------------ the bow

    private static final Map<Entity, Float> FLYING = new java.util.WeakHashMap<>();

    static void flies(Entity arrow, float pull) {
        FLYING.put(arrow, pull);
    }

    /** An arrow of dusk has found one of them. */
    static Float landed(Entity arrow) {
        return FLYING.remove(arrow);
    }

    static boolean shot(LightFoe foe, Entity arrow, Entity by) {
        Guard g = ALL.stream().filter(x -> x.body == foe).findFirst().orElse(null);
        Float pull = FLYING.remove(arrow);
        arrow.discard();
        if (g == null || pull == null || !(by instanceof ServerPlayer p)) return false;
        double cos = FoePlan.facing(foe.getYRot(), -arrow.getDeltaMovement().x, -arrow.getDeltaMovement().z);
        wound(p, Act1State.get(p.server), g, cos, FoePlan.cut(g.kind, cos, g.blow >= 0 || g.rest > 0, g.prey != null) * FoePlan.ARROW * pull);
        return true;
    }

    /** A trail of dusk behind each; what has stuck somewhere is gone soon. */
    private static void arrows(ServerLevel level) {
        for (Entity a : new ArrayList<>(FLYING.keySet())) {
            if (a.isRemoved() || a.tickCount > 80 || a.tickCount > 6 && a.getDeltaMovement().lengthSqr() < 0.01) {
                FLYING.remove(a);
                a.discard();
            } else if (a.level() == level) level.sendParticles(ModParticles.DARK_WISP.get(), a.getX(), a.getY(), a.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
        }
    }

    // ------------------------------------------------------------------ what one carries here

    static boolean own(net.minecraft.world.item.ItemStack i) {
        return i.is(ModItems.DUSK_BLADE.get()) || i.is(ModItems.DUSK_BOW.get());
    }

    /** The blade comes with the first part of the house, the bow with the second. */
    static void arm(ServerPlayer p, Act1State s) {
        if (s.stage >= 1) have(p, ModItems.DUSK_BLADE.get());
        if (s.stage >= 2) have(p, ModItems.DUSK_BOW.get());
    }

    private static void have(ServerPlayer p, net.minecraft.world.item.Item what) {
        var bag = p.getInventory();
        if (p.containerMenu.getCarried().is(what) || bag.contains(new net.minecraft.world.item.ItemStack(what))) return;
        bag.add(new net.minecraft.world.item.ItemStack(what));
    }

    static void disarm(ServerPlayer p) {
        p.getInventory().clearOrCountMatchingItems(Foes::own, -1, p.inventoryMenu.getCraftSlots());
    }

    private static void fell(ServerLevel level, Act1State s, Guard g) {
        g.back = level.getGameTime() + AGAIN;
        s.sparks++;
        s.felled++;
        s.setDirty();
        level.sendParticles(ParticleTypes.FLASH, g.body.getX(), g.body.getY() + 1, g.body.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.DARK_WISP.get(), g.body.getX(), g.body.getY() + 1, g.body.getZ(), 40, 0.5, 0.8, 0.5, 0.08);
        level.playSound(null, g.body.blockPosition(), ModSounds.act1("lamp_out"), SoundSource.HOSTILE, 1, 0.6F);
        for (ServerPlayer p : level.players()) Act1.say(p, "Погас. Искра твоя.", ChatFormatting.LIGHT_PURPLE);
    }

    static LightFoe roamer() {
        for (Guard g : ALL) if (g.den != null && g.body != null && g.body.isAlive()) return g.body;
        return null;
    }

    /** For the tests and films: the first guard of this beacon. */
    static LightFoe guard(int beacon) {
        for (Guard g : ALL) if (g.beacon == beacon && g.body != null) return g.body;
        return null;
    }

    private Foes() {}
}
