package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** What the Darkness does at home all day long: she cooks, sweeps, sees to the flowers and sits down for a while. Whoever speaks to her is heard out, then she goes on. */
final class HerDay {
    static final int NONE = 0, COOK = 1, SWEEP = 2, FLOWERS = 3, REST = 4;

    /** One thing to do: where she stands, what she looks at, and for how many seconds. */
    private record Stop(int chore, Spot at, Spot to, int seconds) {}

    private static final int F = HomeLand.FLAT;
    private static final Stop[] ROUND = {
            new Stop(COOK, new Spot(1, F, 0), new Spot(3, F, 0), 40),
            new Stop(REST, new Spot(-1, F, 1), new Spot(0, F, -5), 30),
            new Stop(SWEEP, new Spot(0, F, -3), new Spot(0, F, -6), 14),
            new Stop(SWEEP, new Spot(1, F, -8), new Spot(4, F, -10), 14),
            new Stop(FLOWERS, new Spot(-5, F, -11), new Spot(-7, F, -12), 24),
            new Stop(FLOWERS, new Spot(5, F, -12), new Spot(7, F, -13), 24)};

    private static int stop, left, way;

    static void clear() {
        stop = left = way = 0;
    }

    /** Every 4 ticks. `held`: somebody is talking to her. */
    static void tick(ServerLevel level, ShadeHelper she, boolean held) {
        if (held) {
            she.getNavigation().stop();
            return;
        }
        Stop s = ROUND[stop];
        Vec3 to = Act1.feet(s.at);
        double d = Math.hypot(to.x - she.getX(), to.z - she.getZ());
        if (d > 1.1) {
            she.chore(NONE);
            // whatever holds her up, after half a minute she is there
            if ((way += 4) > 20 * 30) she.teleportTo(to.x, to.y, to.z);
            else if (she.getNavigation().isDone() || way % 20 < 4) she.getNavigation().moveTo(to.x, to.y, to.z, 0.75);
            return;
        }
        if (way > 0 || left <= 0) {
            she.getNavigation().stop();
            way = 0;
            if (left <= 0) left = s.seconds * 20;
        }
        she.chore(s.chore);
        Crew.face(she, Act1.feet(s.to).add(0, 0.8, 0));
        signs(level, she, s);
        if ((left -= 4) <= 0) {
            left = 0;
            she.chore(NONE);
            stop = (stop + 1) % ROUND.length;
        }
    }

    private static void signs(ServerLevel level, ShadeHelper she, Stop s) {
        Vec3 v = she.position().add(Act1.feet(s.to).subtract(she.position()).normalize().scale(1.1));
        switch (s.chore) {
            case COOK -> {
                if (left % 12 == 0) level.sendParticles(ModParticles.DARK_WISP.get(), v.x, v.y + 1.2, v.z, 2, 0.12, 0.1, 0.12, 0.01);
                if (left % 100 == 0) level.playSound(null, she.blockPosition(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.NEUTRAL, 0.5F, 0.7F);
            }
            case SWEEP -> {
                if (left % 20 == 0) {
                    level.sendParticles(ParticleTypes.ASH, v.x, v.y + 0.15, v.z, 6, 0.3, 0.05, 0.3, 0);
                    level.playSound(null, she.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.3F, 0.8F);
                }
            }
            case FLOWERS -> {
                if (left % 16 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, v.x, v.y + 0.9, v.z, 4, 0.2, 0.05, 0.2, 0);
                if (left % 80 == 0) level.sendParticles(ParticleTypes.WITCH, v.x, v.y + 0.4, v.z, 3, 0.3, 0.2, 0.3, 0);
            }
            default -> {}
        }
    }

    private HerDay() {}
}
