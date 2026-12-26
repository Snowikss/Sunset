package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.network.PassagePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Torn places in the Wall: a pointed opening down to the ground, its edge glows pale, a few dark threads still hold it together.
 * The curtain and the smoke leave it free, see WorldRenderer.drawWall and WallSkin.hole.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class WallTear {
    private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.55F, 0.68F, 0.95F), 0.8F);
    private static final double HIGH = 5.4;
    private static final int STEPS = 26;

    private static final class Tear {
        final PassagePacket.Tear place;
        double ground = Double.NaN, angle;
        float grow, growO;
        boolean gone;

        Tear(PassagePacket.Tear place) {
            this.place = place;
        }
    }

    private static final List<Tear> TEARS = new ArrayList<>();
    private static int ticks;
    /** 0 to 1, how much the player walks on a way through the Wall: the murk is thinner there. Changes slowly. */
    public static float way;

    static {
        WallSkin.hole = WallTear::hole;
    }

    public static void set(List<PassagePacket.Tear> places) {
        for (Tear t : TEARS) t.gone = !places.contains(t.place);
        for (PassagePacket.Tear p : places) {
            boolean known = false;
            for (Tear t : TEARS) known |= t.place.equals(p);
            if (!known) TEARS.add(new Tear(p));
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        TEARS.clear();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        way += Mth.clamp((mc.player != null && walks(mc.player.position()) ? 1 : 0) - way, -0.02F, 0.04F);
        if (TEARS.isEmpty()) return;
        if (mc.level == null || mc.player == null || !ClientState.hasCore || mc.isPaused() || mc.level.dimension() != Level.OVERWORLD) return;
        ticks++;
        TEARS.removeIf(t -> t.gone && t.grow <= 0);
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5, r = ClientState.shownRadius;
        for (Tear t : TEARS) {
            t.angle = Math.atan2(t.place.z() - cz, t.place.x() - cx);
            double ux = Math.cos(t.angle), uz = Math.sin(t.angle);
            if (Double.isNaN(t.ground) || ticks % 20 == 0) {
                double top = Double.NaN;
                for (int k = 0; k < 3; k++) {
                    int x = Mth.floor(cx + ux * (r + k * 2.8)), z = Mth.floor(cz + uz * (r + k * 2.8));
                    if (!mc.level.hasChunk(x >> 4, z >> 4)) continue;
                    double y = ground(mc.level, x, z);
                    top = Double.isNaN(top) ? y : Math.max(top, y);
                }
                t.ground = top;
            }
            t.growO = t.grow;
            boolean open = !t.gone && !Double.isNaN(t.ground) && Math.hypot(t.place.x() - cx, t.place.z() - cz) > r;
            t.grow = Mth.clamp(t.grow + (open ? 0.02F : -0.04F), 0, 1);
            if (t.grow < 0.5F) continue;
            // Pale specks along both sides of the way and around the place show how far one may go.
            double px = mc.player.getX(), pz = mc.player.getZ();
            var random = mc.level.random;
            double end = Math.hypot(t.place.x() - cx, t.place.z() - cz) - t.place.radius();
            for (int i = 0; i < 3; i++) {
                double x, z;
                if (end > r && random.nextInt(2) == 0) {
                    double d = r + random.nextDouble() * (end - r), side = (random.nextBoolean() ? 1 : -1) * t.place.half();
                    x = cx + ux * d - uz * side;
                    z = cz + uz * d + ux * side;
                } else {
                    double a = random.nextDouble() * Math.PI * 2;
                    x = t.place.x() + Math.cos(a) * t.place.radius();
                    z = t.place.z() + Math.sin(a) * t.place.radius();
                }
                if (Math.hypot(x - px, z - pz) > 28 || !mc.level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) continue;
                double y = ground(mc.level, Mth.floor(x), Mth.floor(z)) + random.nextDouble() * 1.8;
                mc.level.addParticle(PALE, x, y, z, 0, 0.01, 0);
            }
        }
    }

    private static boolean walks(Vec3 p) {
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        for (Tear t : TEARS) {
            double dx = t.place.x() - cx, dz = t.place.z() - cz, d = Math.hypot(dx, dz), along = ((p.x - cx) * dx + (p.z - cz) * dz) / d;
            if (t.grow > 0.5F && along > ClientState.shownRadius && along < d - t.place.radius() + 2 && Math.abs((p.x - cx) * dz - (p.z - cz) * dx) / d < t.place.half() + 1) return true;
        }
        return false;
    }

    /** The ground one could walk on near the player: not the treetops, and not a roof or an island high above the head. */
    private static int ground(Level level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        int top = down(level, at), head = Mth.floor(Minecraft.getInstance().player.getY()) + 8;
        if (top <= head || solid(level, at.setY(head))) return top;
        // Something hangs overhead, look below it; over an abyss the high one is the only ground there is.
        int low = down(level, at);
        return low > head - 48 ? low : top;
    }

    private static int down(Level level, BlockPos.MutableBlockPos at) {
        for (int i = 0; i < 56 && !solid(level, at); i++) at.move(0, -1, 0);
        return at.getY() + 1;
    }

    private static boolean solid(Level level, BlockPos at) {
        BlockState b = level.getBlockState(at);
        return !b.getFluidState().isEmpty() || b.blocksMotion() && !b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS);
    }

    private static float grown(Tear t) {
        float k = Mth.lerp(Minecraft.getInstance().getFrameTime(), t.growO, t.grow);
        return k * k * (3 - 2 * k);
    }

    private static double wide(Tear t) {
        return t.place.half() + 0.5;
    }

    /** Across the opening: 0 in the middle, 1 and more at the side and beyond. */
    private static double across(Tear t, double angle) {
        return Math.IEEEremainder(angle - t.angle, Math.PI * 2) * ClientState.shownRadius / (wide(t) * Math.max(0.05, grown(t)));
    }

    private static double top(Tear t, double u) {
        double k = 1 - Math.pow(Math.min(1, Math.abs(u)), 1.5);
        return t.ground + HIGH * grown(t) * k * (1 + 0.07 * Math.sin(u * 9 + t.angle * 7) + 0.05 * Math.sin(u * 23));
    }

    /** Whether something is torn between two angles, so that this piece of the Wall has to be cut finer. */
    public static boolean near(double a0, double a1) {
        for (Tear t : TEARS) {
            if (t.grow <= 0 || Double.isNaN(t.ground)) continue;
            double u0 = across(t, a0), u1 = across(t, a1);
            if (Math.min(Math.abs(u0), Math.abs(u1)) <= 1 || u0 * u1 < 0 && Math.abs(u0 - u1) < 12) return true;
        }
        return false;
    }

    /** From what height on the Wall hangs at this angle, or NaN where it is whole. */
    public static double lowest(double angle) {
        for (Tear t : TEARS) {
            if (t.grow <= 0 || Double.isNaN(t.ground)) continue;
            double u = across(t, angle);
            if (Math.abs(u) < 1) return top(t, u);
        }
        return Double.NaN;
    }

    /** 0 where the smoke stays, 1 inside of an opening. */
    private static double hole(double angle, double y) {
        for (Tear t : TEARS) {
            if (t.grow <= 0 || Double.isNaN(t.ground)) continue;
            double u = across(t, angle);
            if (Math.abs(u) < 1) return Mth.clamp((top(t, u) + 0.3 - y) / 0.6, 0, 1) * Mth.clamp((1 - Math.abs(u)) / 0.12, 0, 1);
        }
        return 0;
    }

    /** The throat, the glowing edge and the threads. The pose is already moved to world coordinates. */
    public static void draw(Matrix4f m, VertexConsumer vc, Vec3 cp, float time) {
        double r = ClientState.shownRadius, cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        float tone = Shaders.dark();
        for (Tear t : TEARS) {
            float k = grown(t);
            if (k <= 0.01F || Double.isNaN(t.ground)) continue;
            Pen pen = new Pen(m, vc, t, cx, cz, r, wide(t) * k);
            double far = Math.hypot(cx + Math.cos(t.angle) * r - cp.x, cz + Math.sin(t.angle) * r - cp.z);
            if (far > 110) continue;
            float seen = (float) Mth.clamp((110 - far) / 50, 0, 1), away = (float) Mth.clamp((far - 3) / 4, 0, 1);
            double back = WallSkin.BACK;
            // It is dark out there: a thin veil hangs in the opening while one looks from the light.
            if (Math.hypot(cp.x - cx, cp.z - cz) < r) for (int i = 0; i < STEPS; i++) {
                double u0 = u(i), u1 = u(i + 1);
                pen.color(0.020F * tone, 0.030F * tone, 0.075F * tone);
                pen.at(u0, back, t.ground - 2, 0.42F * away);
                pen.at(u1, back, t.ground - 2, 0.42F * away);
                pen.at(u1, back, top(t, u1), 0.42F * away);
                pen.at(u0, back, top(t, u0), 0.42F * away);
            }
            for (int i = 0; i < STEPS; i++) {
                double u0 = u(i), u1 = u(i + 1), y0 = top(t, u0), y1 = top(t, u1);
                pen.color(0.045F * tone, 0.040F * tone, 0.095F * tone);
                pen.at(u0, -0.1, y0, 0.25F * seen);
                pen.at(u1, -0.1, y1, 0.25F * seen);
                pen.at(u1, back, y1, 0.8F * seen);
                pen.at(u0, back, y0, 0.8F * seen);
            }
            pen.color(0.46F * tone, 0.58F * tone, 0.90F * tone);
            for (double depth : new double[]{-0.1, back - 0.15}) for (int i = 0; i < STEPS; i++) {
                double u0 = u(i), u1 = u(i + 1), y0 = top(t, u0), y1 = top(t, u1);
                float a0 = seen * (0.42F + 0.18F * Mth.sin(time * 0.05F + (float) u0 * 5)), a1 = seen * (0.42F + 0.18F * Mth.sin(time * 0.05F + (float) u1 * 5));
                for (double wide : new double[]{0.55, -0.16}) {
                    pen.at(u0, depth, y0, a0);
                    pen.at(u1, depth, y1, a1);
                    pen.away(u1, depth, y1, wide);
                    pen.away(u0, depth, y0, wide);
                }
            }
            pen.color(0.030F * tone, 0.024F * tone, 0.055F * tone);
            for (int n = 0; n < 5; n++) {
                double part = 0.42 + n * 0.115, side = Math.pow(1 - part, 1 / 1.5) * 0.97, depth = 0.6 + n * 1.9 % 4.4;
                double sway = 0.10 * Math.sin(time * 0.03 + n * 2.1), tilt = 0.35 * Math.sin(n * 1.7);
                for (int i = 0; i < 12; i++) {
                    double v0 = -1 + i / 6.0, v1 = -1 + (i + 1) / 6.0;
                    double y0 = t.ground + HIGH * k * part + v0 * tilt * 0.4 - (1 - v0 * v0) * (0.45 + sway), y1 = t.ground + HIGH * k * part + v1 * tilt * 0.4 - (1 - v1 * v1) * (0.45 + sway);
                    double thick = 0.035 + 0.05 * Math.abs(v0), thin = 0.035 + 0.05 * Math.abs(v1);
                    pen.at(v0 * side, depth, y0 - thick, 0.85F * away * seen);
                    pen.at(v1 * side, depth, y1 - thin, 0.85F * away * seen);
                    pen.at(v1 * side, depth, y1 + thin, 0.85F * away * seen);
                    pen.at(v0 * side, depth, y0 + thick, 0.85F * away * seen);
                }
            }
        }
    }

    private static double u(int i) {
        return -1 + 2.0 * i / STEPS;
    }

    private static final class Pen {
        final Matrix4f m;
        final VertexConsumer vc;
        final Tear t;
        final double cx, cz, r, wide;
        float red, green, blue;

        Pen(Matrix4f m, VertexConsumer vc, Tear t, double cx, double cz, double r, double wide) {
            this.m = m;
            this.vc = vc;
            this.t = t;
            this.cx = cx;
            this.cz = cz;
            this.r = r;
            this.wide = wide;
        }

        void color(float red, float green, float blue) {
            this.red = red;
            this.green = green;
            this.blue = blue;
        }

        void at(double u, double depth, double y, float alpha) {
            double a = t.angle + u * wide / r;
            vc.vertex(m, (float) (cx + Math.cos(a) * (r + depth)), (float) y, (float) (cz + Math.sin(a) * (r + depth))).color(red, green, blue, alpha).endVertex();
        }

        /** The faded side of the glow, away from the middle of the opening. */
        void away(double u, double depth, double y, double by) {
            double sx = u * wide, sy = y - t.ground - HIGH * 0.25, d = Math.max(0.1, Math.hypot(sx, sy));
            at(u + sx / d * by / wide, depth, y + sy / d * by, 0);
        }
    }

    private WallTear() {}
}
