package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The gentle beasts of the burnt land: one sleeps and lets itself be stroked, one is shy and runs, and its fright is heard. */
final class Wild {
    private static final int CAT = 4, DEER = 5, EACH = 2;

    private static final class Beast {
        final int kind, part;
        LightFoe body;
        int clock;
        boolean fled;
        long purrs;

        Beast(int kind, int part) {
            this.kind = kind;
            this.part = part;
        }
    }

    private static final List<Beast> ALL = new ArrayList<>();

    static void clear() {
        ALL.clear();
    }

    static void discard() {
        for (Beast b : ALL) if (b.body != null) b.body.discard();
        ALL.clear();
    }

    /** Some free place in a part, not at its beacon. */
    static Spot place(ServerLevel level, int part) {
        HomeLand land = Home.land();
        Spot b = land.beacons.get(part);
        for (int t = 0; t < 80; t++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = 10 + level.random.nextDouble() * 20;
            int x = (int) Math.round(b.x() + Math.cos(a) * d), z = (int) Math.round(b.z() + Math.sin(a) * d);
            if (land.part(x, z) == part + 1 && land.free(x, z) && land.height(x, z) >= HomeLand.WATER) return land.on(x, z);
        }
        return null;
    }

    static void tick(ServerLevel level, Act1State s, Collection<ServerPlayer> active, int step) {
        for (int i = Home.ringOf(s) * 3; i < Home.ringOf(s) * 3 + 3; i++) {
            int p = i;
            if (Home.lit(s, i) && ALL.stream().noneMatch(b -> b.part == p)) for (int n = 0; n < EACH; n++) ALL.add(new Beast((i + n) % 2 == 0 ? DEER : CAT, i));
        }
        for (Beast b : new ArrayList<>(ALL)) {
            if (b.body == null || b.body.isRemoved() || b.body.level() != level) {
                Spot at = place(level, b.part);
                if (at == null) continue;
                b.body = ModEntities.LIGHT_FOES.get(b.kind).get().create(level);
                Vec3 v = Act1.feet(at);
                b.body.moveTo(v.x, v.y, v.z, level.random.nextInt(360), 0);
                level.addFreshEntity(b.body);
            }
            ServerPlayer near = null;
            for (ServerPlayer p : active) if (near == null || p.distanceToSqr(b.body) < near.distanceToSqr(b.body)) near = p;
            double d = near == null ? 99 : near.distanceTo(b.body);
            b.clock -= step;
            if (b.kind == CAT) {
                b.body.alert(d < 3 && near.isCrouching());
                if (d < 4) Crew.turn(b.body, near.getEyePosition(), 8);
                else if (b.clock <= 0) wander(level, b, 0.45, 20 * 25);
            } else {
                boolean fright = d < (near != null && near.isCrouching() ? 4 : 10);
                b.body.alert(d < 14);
                if (fright && !b.fled) {
                    level.playSound(null, b.body.blockPosition(), SoundEvents.ALLAY_HURT, SoundSource.NEUTRAL, 1.2F, 0.6F);
                    Foes.hear(b.body.position(), near.position(), 24);
                }
                b.fled = fright;
                if (fright && (b.body.getNavigation().isDone() || b.clock <= 0)) {
                    Vec3 away = b.body.position().subtract(near.position()).multiply(1, 0, 1).normalize().scale(12).add(b.body.position());
                    int x = Mth.floor(away.x), z = Mth.floor(away.z);
                    if (Home.ours(s, Home.land().part(x, z)) || Math.hypot(x, z) > s.ring - 4) wander(level, b, 1.35, 30);
                    else {
                        b.body.getNavigation().moveTo(away.x, 64 + Home.land().height(x, z), away.z, 1.35);
                        b.clock = 30;
                    }
                } else if (!fright && b.clock <= 0) wander(level, b, 0.6, 20 * 9);
            }
        }
    }

    private static void wander(ServerLevel level, Beast b, double speed, int rest) {
        b.clock = rest + level.random.nextInt(rest);
        Spot to = place(level, b.part);
        if (to == null) return;
        Vec3 v = Act1.feet(to), d = v.subtract(b.body.position());
        // not across the whole land at once
        if (d.horizontalDistance() > 14) {
            Vec3 w = b.body.position().add(d.scale(12 / d.horizontalDistance()));
            v = new Vec3(w.x, 64 + Home.land().height(Mth.floor(w.x), Mth.floor(w.z)), w.z);
        }
        b.body.getNavigation().moveTo(v.x, v.y, v.z, speed);
    }

    /** A hand on the sleeping one: in its shade the heat is gone. */
    static boolean click(ServerPlayer p, LightFoe who) {
        for (Beast b : ALL) if (b.body == who && b.kind == CAT) {
            long now = p.level().getGameTime();
            if (b.purrs > now) return true;
            b.purrs = now + 20 * 30;
            Home.cool(p, 1);
            p.serverLevel().sendParticles(ParticleTypes.HEART, who.getX(), who.getY() + 1, who.getZ(), 3, 0.3, 0.2, 0.3, 0);
            p.serverLevel().playSound(null, who.blockPosition(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 1.2F, 0.8F);
            return true;
        }
        return false;
    }

    static LightFoe first(int kind) {
        for (Beast b : ALL) if (b.kind == kind && b.body != null) return b.body;
        return null;
    }

    private Wild() {}
}
