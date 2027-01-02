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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The animals of the night. The light has burnt them, and it hurts, so they bite; nobody kills them: a few cuts of dusk or a quiet hand from
 * behind take the burn off, and all of them are well again where the land is ours.
 */
final class Beasts {
    static final int SNAIL = 0, HERON = 1, TOAD = 2, FOX = 3, PUFF = 4, KINDS = 5, EACH = 3;

    /** strength, speed when it hunts, reach, ticks of a blow and of the rest after it, the heat of a blow. */
    private record Kind(double health, double speed, double reach, int blow, int rest, double heat) {}

    private static final Kind[] ARE = {new Kind(24, 0.6, 2.1, 24, 50, 0.20), new Kind(14, 1.0, 2.4, 18, 32, 0.14), new Kind(14, 1.1, 2.3, 24, 40, 0.15), new Kind(16, 1.45, 2.5, 26, 28, 0.17), new Kind(6, 1.3, 1.3, 10, 18, 0.06)};

    private static final class Beast {
        final int kind, part;
        NightBeastEntity body;
        ServerPlayer prey;
        double noticed, hurt;
        int clock, blow = -1, rest;
        boolean landed, healed;
        long gave;

        Beast(int kind, int part) {
            this.kind = kind;
            this.part = part;
        }
    }

    private static final List<Beast> ALL = new ArrayList<>();
    private static final Map<UUID, Long> SWUNG = new HashMap<>();

    static void clear() {
        ALL.clear();
        SWUNG.clear();
    }

    static void discard() {
        for (Beast b : ALL) if (b.body != null) b.body.discard();
        clear();
    }

    static void tick(ServerLevel level, Act1State s, Collection<ServerPlayer> active, int step) {
        int ring = Home.ringOf(s);
        for (int i = 0; i < Math.min(HomeLand.PARTS, ring * 3 + 3); i++) {
            int p = i;
            if (ALL.stream().noneMatch(b -> b.part == p)) for (int n = 0; n < EACH; n++) ALL.add(new Beast((i + n * 2) % KINDS, i));
        }
        for (Beast b : ALL) {
            if (b.body == null || b.body.isRemoved() || b.body.level() != level) {
                Spot at = Wild.place(level, b.part);
                if (at == null) continue;
                b.body = ModEntities.NIGHT_BEASTS.get(b.kind).get().create(level);
                Vec3 v = Act1.feet(at);
                b.body.moveTo(v.x, v.y, v.z, level.random.nextInt(360), 0);
                b.blow = -1;
                b.prey = null;
                b.body.burnt(Home.lit(s, b.part) && !b.healed);
                level.addFreshEntity(b.body);
            }
            boolean burnt = Home.lit(s, b.part) && !b.healed;
            if (burnt != b.body.burnt()) {
                b.body.burnt(burnt);
                b.hurt = 0;
                level.sendParticles(burnt ? ParticleTypes.FLAME : ModParticles.DARK_WISP.get(), b.body.getX(), b.body.getY() + 0.6, b.body.getZ(), 30, 0.4, 0.5, 0.4, 0.04);
            }
            if (burnt) angry(level, s, b, active, step);
            else calm(level, b, active, step);
        }
    }

    // ------------------------------------------------------------------ burnt

    private static boolean allowed(Act1State s, Beast b, double x, double z) {
        return Home.land().part(Mth.floor(x), Mth.floor(z)) == b.part + 1 && Math.hypot(x, z) < s.ring - 2;
    }

    private static void angry(ServerLevel level, Act1State s, Beast b, Collection<ServerPlayer> active, int step) {
        NightBeastEntity me = b.body;
        Kind k = ARE[b.kind];
        if (b.rest > 0) b.rest -= step;
        if (b.blow >= 0) {
            b.blow += step;
            me.getNavigation().stop();
            if (b.prey != null && b.blow < k.blow() * 0.4) Crew.turn(me, b.prey.position(), 20);
            if (!b.landed && b.blow >= k.blow() * 0.5) {
                b.landed = true;
                land(level, b, active);
            }
            if (b.blow >= k.blow()) {
                b.blow = -1;
                b.rest = k.rest();
                me.strike(0);
            }
            return;
        }
        // who has nothing to answer with yet is left in peace
        ServerPlayer best = null;
        double near = 1e9;
        if (Foes.armed(s)) for (ServerPlayer p : active) {
            double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ(), d = Math.hypot(dx, dz);
            if (d >= near || d > 13 || Raids.hidden(p.getUUID(), level.getGameTime()) || !allowed(s, b, p.getX(), p.getZ()) || Math.abs(p.getY() - me.getY()) > 6) continue;
            if (!FoePlan.sees(me.getYRot(), dx, dz, p.isShiftKeyDown(), b.prey == p) || d > 2 && !me.hasLineOfSight(p)) continue;
            near = d;
            best = p;
        }
        b.noticed = Mth.clamp(b.noticed + (best == null ? -0.3 : 1.0) * step / 20, 0, 1);
        if (b.noticed >= 1 && best != null) b.prey = best;
        if (b.noticed <= 0 || b.prey != null && !active.contains(b.prey)) b.prey = null;
        me.alert(b.noticed > 0.3);
        if (b.prey != null && best == b.prey) {
            Crew.turn(me, b.prey.position(), 16);
            if (near < k.reach() && b.rest <= 0) {
                b.blow = 0;
                b.landed = false;
                me.strike(k.blow());
            } else if (near > k.reach() * 0.75) me.getNavigation().moveTo(b.prey, k.speed());
            else me.getNavigation().stop();
        } else if (!allowed(s, b, me.getX(), me.getZ())) {
            if (me.getNavigation().isDone()) wander(level, b, 1, 20);
        } else if ((b.clock -= step) <= 0) wander(level, b, 0.5, 20 * 7);
        if (level.getGameTime() % 24 < step) level.sendParticles(ParticleTypes.SMOKE, me.getX(), me.getY() + me.getBbHeight() * 0.7, me.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
    }

    private static void land(ServerLevel level, Beast b, Collection<ServerPlayer> active) {
        NightBeastEntity me = b.body;
        Kind k = ARE[b.kind];
        level.playSound(null, me.blockPosition(), b.kind == TOAD || b.kind == SNAIL ? SoundEvents.SLIME_ATTACK : b.kind == FOX ? SoundEvents.FOX_BITE : SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 0.9F, b.kind == SNAIL ? 0.5F : 0.9F);
        if (b.kind == TOAD) for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            level.sendParticles(ParticleTypes.FLAME, me.getX() + Math.cos(a), me.getY() + 0.1, me.getZ() + Math.sin(a), 0, Math.cos(a), 0.02, Math.sin(a), 0.14);
        }
        for (ServerPlayer p : active) {
            double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ();
            if (Math.hypot(dx, dz) > k.reach() + 0.5 || Math.abs(p.getY() - me.getY()) > 1.8 || Raids.hidden(p.getUUID(), level.getGameTime()) || b.kind != TOAD && FoePlan.facing(me.getYRot(), dx, dz) < 0.4) continue;
            Home.scorch(p, k.heat() * (Raids.cool(p.getUUID(), level.getGameTime()) ? 0.5 : 1));
            p.knockback(0.35, -dx, -dz);
            p.hurtMarked = true;
            p.level().broadcastDamageEvent(p, level.damageSources().mobAttack(me));
        }
    }

    // ------------------------------------------------------------------ well again

    private static void calm(ServerLevel level, Beast b, Collection<ServerPlayer> active, int step) {
        NightBeastEntity me = b.body;
        b.prey = null;
        b.noticed = 0;
        if (b.blow >= 0) me.strike(0);
        b.blow = -1;
        ServerPlayer near = active.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(me))).orElse(null);
        double d = near == null ? 99 : near.distanceTo(me);
        boolean start = b.kind == PUFF && d < 3 && !near.isCrouching();
        me.alert(start);
        b.clock -= step;
        if (start && me.onGround()) {
            // the round birds go up all at once and come down a little further on
            Vec3 away = me.position().subtract(near.position()).multiply(1, 0, 1).normalize();
            me.setDeltaMovement(away.x * 0.4, 0.55, away.z * 0.4);
            me.hurtMarked = true;
            level.playSound(null, me.blockPosition(), SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, 0.8F, 1.3F);
        } else if (d < 4 && b.kind != PUFF) Crew.turn(me, near.getEyePosition(), 8);
        else if (b.clock <= 0) wander(level, b, b.kind == SNAIL ? 0.3 : 0.6, 20 * (b.kind == SNAIL ? 20 : 9));
        if (b.kind == PUFF && !me.onGround() && me.getDeltaMovement().y < -0.08) me.setDeltaMovement(me.getDeltaMovement().multiply(1, 0.6, 1));
    }

    private static void wander(ServerLevel level, Beast b, double speed, int rest) {
        b.clock = rest + level.random.nextInt(rest);
        Spot to = Wild.place(level, b.part);
        if (to == null) return;
        Vec3 v = Act1.feet(to), d = v.subtract(b.body.position());
        if (d.horizontalDistance() > 11) {
            Vec3 w = b.body.position().add(d.scale(9 / d.horizontalDistance()));
            v = new Vec3(w.x, 64 + Home.land().height(Mth.floor(w.x), Mth.floor(w.z)), w.z);
        }
        b.body.getNavigation().moveTo(v.x, v.y, v.z, speed);
    }

    private static Beast of(Entity who) {
        for (Beast b : ALL) if (b.body == who) return b;
        return null;
    }

    private static void heal(ServerPlayer p, Beast b) {
        b.healed = true;
        b.blow = -1;
        b.prey = null;
        b.body.strike(0);
        b.body.alert(false);
        Act1State s = Act1State.get(p.server);
        s.stock++;
        s.setDirty();
        p.serverLevel().playSound(null, b.body.blockPosition(), ModSounds.act1("lamp_out"), SoundSource.NEUTRAL, 1, 1.3F);
        p.serverLevel().sendParticles(ParticleTypes.HEART, b.body.getX(), b.body.getY() + b.body.getBbHeight(), b.body.getZ(), 4, 0.3, 0.2, 0.3, 0);
        Act1.say(p, "Ожог сошёл. Осколок ночи +1.", ChatFormatting.LIGHT_PURPLE);
    }

    /** A hand on it. On a burnt one only if it has not noticed anybody. */
    static void click(ServerPlayer p, NightBeastEntity who) {
        Beast b = of(who);
        if (b == null || p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        if (who.burnt()) {
            if (b.noticed < 0.5 && b.blow < 0) heal(p, b);
            else Act1.say(p, "Ему больно, он не даётся. Подойди сзади и тихо.", ChatFormatting.GRAY);
            return;
        }
        long now = level.getGameTime();
        level.sendParticles(ParticleTypes.HEART, who.getX(), who.getY() + who.getBbHeight(), who.getZ(), 2, 0.3, 0.2, 0.3, 0);
        if (b.gave > now) return;
        b.gave = now + 20 * 60;
        switch (b.kind) {
            case SNAIL -> {
                Home.cool(p, 1);
                Act1.say(p, "Под её деревцем прохладно.", ChatFormatting.LIGHT_PURPLE);
            }
            case TOAD -> gift(p, MobEffects.JUMP, 1, "Ноги сами просятся прыгать.");
            case FOX -> gift(p, MobEffects.MOVEMENT_SPEED, 0, "Лис бежит, и тебе легче бежать.");
            case PUFF -> gift(p, MobEffects.SLOW_FALLING, 0, "Ты весишь как пушинка.");
            default -> {
                Spot g = Home.nextGift(p, Act1State.get(p.server));
                if (g == null) return;
                // it points with its beak, and there is a thread in the air for a moment
                Vec3 to = Act1.feet(g), from = who.getEyePosition();
                Crew.turn(who, to, 180);
                for (int i = 0; i < 60; i++) {
                    Vec3 at = from.lerp(to, i / 60.0);
                    level.sendParticles(ModParticles.DARK_WISP.get(), at.x, at.y + Math.sin(i * Math.PI / 60) * 2, at.z, 2, 0.05, 0.05, 0.05, 0);
                }
                Act1.say(p, "Цапля смотрит туда, где лежит осколок.", ChatFormatting.LIGHT_PURPLE);
            }
        }
    }

    private static void gift(ServerPlayer p, net.minecraft.world.effect.MobEffect what, int much, String words) {
        p.addEffect(new MobEffectInstance(what, 20 * 40, much, false, false, true));
        Act1.say(p, words, ChatFormatting.LIGHT_PURPLE);
    }

    // ------------------------------------------------------------------ the blade and the bow

    static void hit(ServerPlayer p, Entity who) {
        Act1State s = Act1State.get(p.server);
        if (!(who instanceof NightBeastEntity e) || p.isSpectator() || !Foes.armed(s) || !p.getMainHandItem().is(ModItems.DUSK_BLADE.get())) return;
        long now = p.level().getGameTime();
        if (SWUNG.getOrDefault(p.getUUID(), 0L) > now || p.distanceTo(e) > 4.5) return;
        SWUNG.put(p.getUUID(), now + FoePlan.SWING);
        cut(p, of(e), FoePlan.BLADE * (1 + 0.25 * s.blade));
    }

    static boolean shot(NightBeastEntity who, Entity arrow, Entity by) {
        Float pull = Foes.landed(arrow);
        arrow.discard();
        if (pull == null || !(by instanceof ServerPlayer p)) return false;
        cut(p, of(who), FoePlan.BLADE * FoePlan.ARROW * pull);
        return true;
    }

    private static void cut(ServerPlayer p, Beast b, double much) {
        if (b == null || !b.body.burnt()) return;
        NightBeastEntity e = b.body;
        ServerLevel level = p.serverLevel();
        e.invulnerableTime = 0;
        e.open = true;
        e.hurt(level.damageSources().playerAttack(p), 0.01F);
        e.open = false;
        level.sendParticles(ModParticles.DARK_WISP.get(), e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, 0.9F);
        b.noticed = 1;
        b.prey = p;
        b.hurt += much;
        if (b.hurt >= ARE[b.kind].health()) heal(p, b);
    }

    /** For the films: the first of this kind, burnt or well. */
    static NightBeastEntity first(int kind, boolean burnt) {
        for (Beast b : ALL) if (b.kind == kind && b.body != null && b.body.burnt() == burnt) return b.body;
        return null;
    }

    private Beasts() {}
}
