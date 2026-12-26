package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.WorldRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Draws {@link WallSkin} in the game and decides what else is seen in it. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class WallLife {
    /** The smoke is slow, so its shape is counted about thirty times a second, however many frames the game draws. */
    private static final long KEEP_NANOS = 30_000_000L;
    private static final float[] PLAIN = {1, 1, 1}, SHADER_TINT = {0.21F, 0.26F, 0.36F}, SHADER_LIGHT = {0.24F, 0.28F, 0.38F};
    private static float[] tint = PLAIN;
    private static float[] mesh = new float[7 * 4 * 8192];
    private static int size;
    private static long made;
    private static double madeX, madeZ;

    private static double angle, feet;
    private static float seen, seenO;
    private static int left, watched, rest = 1200;

    /** The pose is already moved to world coordinates. */
    public static void draw(Matrix4f m, VertexConsumer vc, Minecraft mc, Camera camera, float time, float pt) {
        if (!ClientConfig.WALL_DETAIL.get()) return;
        Vec3 cp = camera.getPosition();
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        double from = Math.hypot(cp.x - cx, cp.z - cz) - ClientState.shownRadius;
        boolean light = from > WallSkin.BACK;
        if (light ? outside(cp) <= 0 : WallSkin.presence(from) <= 0) return;
        long now = System.nanoTime();
        if (now - made > KEEP_NANOS || Math.abs(cp.x - madeX) + Math.abs(cp.z - madeZ) > 1) {
            made = now;
            madeX = cp.x;
            madeZ = cp.z;
            size = 0;
            // Shader packs brighten dark colours and make them pink, see Shaders.dark. At night the smoke must not shine by itself.
            tint = light ? lightTint() : Shaders.on() ? SHADER_TINT : PLAIN;
            float tone = light ? 1 : 0.45F + 0.55F * mc.level.getSkyDarken(pt);
            WallSkin.View view = new WallSkin.View(cx, cz, ClientState.shownRadius, cp.x, cp.y, cp.z, Math.toRadians(camera.getYRot() + 90), time, tone);
            float shape = Mth.lerp(pt, seenO, seen);
            for (int i = 0; i < WallSkin.sheets(); i++) {
                if (!light && i == WallSkin.sheets() - 1 && shape > 0.01F) WallSkin.figure(WallLife::keep, view, angle, feet, shape * 0.9F);
                WallSkin.sheet(WallLife::keep, view, a -> WallStir.at(a, time), i);
            }
        }
        for (int i = 0; i < size; i += 7) {
            vc.vertex(m, mesh[i] + (float) cx, mesh[i + 1], mesh[i + 2] + (float) cz).color(mesh[i + 3], mesh[i + 4], mesh[i + 5], mesh[i + 6]).endVertex();
        }
    }

    /** How much of the light side is seen: nothing until the eyes are behind the solid curtain. A scene keeps its own look. */
    public static float outside(Vec3 cp) {
        if (Cinema.playing()) return 0;
        double from = Math.hypot(cp.x - ClientState.core.getX() - 0.5, cp.z - ClientState.core.getZ() - 0.5);
        return (float) Mth.clamp((from - ClientState.shownRadius - WallSkin.BACK) / 1.2, 0, 1);
    }

    public static float[] lightTint() {
        return Shaders.on() ? SHADER_LIGHT : PLAIN;
    }

    private static void keep(double x, double y, double z, float r, float g, float b, float a) {
        if (size + 7 > mesh.length) mesh = java.util.Arrays.copyOf(mesh, mesh.length * 2);
        mesh[size++] = (float) (x - ClientState.core.getX() - 0.5);
        mesh[size++] = (float) y;
        mesh[size++] = (float) (z - ClientState.core.getZ() - 0.5);
        mesh[size++] = r * tint[0];
        mesh[size++] = g * tint[1];
        mesh[size++] = b * tint[2];
        mesh[size++] = a;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientState.hasCore) {
            seen = seenO = left = 0;
            return;
        }
        if (mc.isPaused()) return;
        seenO = seen;
        seen = Mth.clamp(seen + (left > 0 ? 0.02F : -0.05F), 0, 1);
        if (rest > 0) rest--;
        LocalPlayer p = mc.player;
        double edge = WorldRenderer.edgeDistance();
        boolean here = mc.level.dimension() == Level.OVERWORLD && edge > 3 && edge < 15 && ClientState.shownRadius > 12 && !Cinema.playing();
        if (left > 0) {
            left--;
            double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5, r = ClientState.shownRadius + 1.3;
            Vec3 to = new Vec3(cx + Math.cos(angle) * r - p.getX(), feet + 2 - p.getEyeY(), cz + Math.sin(angle) * r - p.getZ());
            if (seen > 0.5F && to.normalize().dot(p.getViewVector(1)) > 0.975) watched++;
            if (!here || watched > 30 || to.length() < 4.5) left = 0;
        } else if (here && rest == 0) {
            rest = 1400 + mc.level.random.nextInt(2600);
            double side = (3 + mc.level.random.nextDouble() * 4) * (mc.level.random.nextBoolean() ? 1 : -1);
            show(Math.atan2(p.getZ() - ClientState.core.getZ() - 0.5, p.getX() - ClientState.core.getX() - 0.5) + side / ClientState.shownRadius, 220);
        }
    }

    /** Only where there is ground about as high as the player's own, or it would hang in the air or stand below the earth. */
    public static void show(double at, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        double r = ClientState.shownRadius + 1.3;
        BlockPos.MutableBlockPos q = BlockPos.containing(ClientState.core.getX() + 0.5 + Math.cos(at) * r, mc.player.getY() + 3, ClientState.core.getZ() + 0.5 + Math.sin(at) * r).mutable();
        int y = q.getY(), low = y - 7;
        while (y > low && !(clear(mc, q.setY(y)) && !clear(mc, q.setY(y - 1)))) y--;
        if (y == low) return;
        angle = at;
        feet = y;
        left = ticks;
        watched = 0;
    }

    /** How clearly the one inside the Wall is seen now, 0 to 1. */
    public static float seen() {
        return seen;
    }

    private static boolean clear(Minecraft mc, BlockPos q) {
        return mc.level.getBlockState(q).getCollisionShape(mc.level, q).isEmpty();
    }

    private WallLife() {}
}
