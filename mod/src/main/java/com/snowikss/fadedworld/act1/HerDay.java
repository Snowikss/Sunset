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
    static final int NONE = 0, COOK = 1, SWEEP = 2, FLOWERS = 3, REST = 4, TEA = 5, SHELVES = 6;

    /** One thing to do: the free place she walks to, where exactly she then stands and which way she looks (from houses/dusk_hearth_places.txt), for how many seconds. */
    private record Stop(int chore, Spot at, double x, double z, float yaw, int seconds) {}

    private static final int F = HomeLand.FLAT;
    private static final Spot IN = new Spot(0, F, -1);
    private static final Stop[] ROUND = {
            new Stop(COOK, IN, -1.79, -0.38, 102, 40), new Stop(TEA, IN, 1.30, 0.52, -68, 20), new Stop(REST, IN, 2.20, -0.47, 78, 45),
            new Stop(SWEEP, IN, 0, -0.60, 0, 24), flowers(0), new Stop(SHELVES, IN, 1.31, 1.74, -37, 22), new Stop(COOK, IN, -1.79, -0.38, 102, 24), flowers(1), new Stop(REST, IN, 2.20, -0.47, 78, 30)};

    /** The bed of flowers that is the n-th nearest to the door, seen from the side of the door. */
    private static Stop flowers(int n) {
        HomeLand land = Home.land();
        Spot b = land.things.values().stream().filter(t -> t.kind() == HomeLand.BLOOMS).map(HomeLand.Thing::at).sorted(java.util.Comparator.comparingDouble(t -> Math.hypot(t.x(), t.z() + 9))).skip(n).findFirst().orElseThrow();
        double a = Math.atan2(-9 - b.z(), -b.x()), x = b.x() + Math.cos(a) * 1.5, z = b.z() + Math.sin(a) * 1.5;
        return new Stop(FLOWERS, land.on((int) Math.round(x), (int) Math.round(z)), x, z, (float) Math.toDegrees(Math.atan2(x - b.x(), b.z() - z)), 24);
    }

    private static int stop, left, way;

    static void clear() {
        stop = left = way = 0;
    }

    /** On her way, not in the middle of a chore. */
    static boolean idle() {
        return left <= 0;
    }

    /** Every 4 ticks. `held`: somebody is talking to her. */
    static void tick(ServerLevel level, ShadeHelper she, boolean held) {
        if (held) {
            she.getNavigation().stop();
            return;
        }
        Stop s = ROUND[stop];
        Vec3 to = new Vec3(s.x + 0.5, Act1.feet(s.at).y, s.z + 0.5);
        if (left <= 0) {
            Vec3 foot = Act1.feet(s.at);
            double d = Math.hypot(foot.x - she.getX(), foot.z - she.getZ());
            she.chore(NONE);
            if (d > 1.3 || Math.abs(foot.y - she.getY()) > 1.5) {
                // whatever holds her up, after half a minute she is there
                if ((way += 4) > 20 * 30) she.teleportTo(foot.x, foot.y, foot.z);
                else if (she.getNavigation().isDone() || way % 20 < 4) she.getNavigation().moveTo(foot.x, foot.y, foot.z, 0.75);
                return;
            }
            she.getNavigation().stop();
            way = 0;
            left = s.seconds * 20;
            return;
        }
        left -= 4;
        // her place may lie between the furniture, where no path leads: the last step is made through it
        boolean done = left < 24;
        Vec3 want = done ? Act1.feet(s.at) : to, step = want.subtract(she.position());
        boolean there = step.horizontalDistance() < 0.05;
        she.noPhysics = true;
        she.setNoGravity(true);
        she.setDeltaMovement(Vec3.ZERO);
        she.setYRot(net.minecraft.util.Mth.approachDegrees(she.getYRot(), s.yaw, 30));
        she.setYBodyRot(she.getYRot());
        she.setYHeadRot(she.getYRot());
        she.chore(done || !there ? NONE : s.chore);
        if (!there && (!done || left < 12)) she.setPos(she.position().add(step.scale(Math.min(1, 0.34 / step.length()))));
        if (!done && there) signs(level, she, s);
        if (left <= 0) {
            Vec3 foot = Act1.feet(s.at);
            she.setPos(foot.x, foot.y, foot.z);
            she.noPhysics = false;
            she.setNoGravity(false);
            left = 0;
            stop = (stop + 1) % ROUND.length;
        }
    }

    private static void signs(ServerLevel level, ShadeHelper she, Stop s) {
        double a = Math.toRadians(s.yaw);
        Vec3 v = she.position().add(-Math.sin(a) * 0.8, 0, Math.cos(a) * 0.8);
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
            case TEA -> {
                if (left % 16 == 0) level.sendParticles(ParticleTypes.CLOUD, v.x, v.y + 1.2, v.z, 0, 0, 0.03, 0, 1);
            }
            default -> {}
        }
    }

    private HerDay() {}
}
