package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.client.model.GlowTypes;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The end of an ignition as everyone sees it, with the flying camera or without: the world dims, light runs over the ground
 * and out of the Keepers into the Core, the Core shrinks to a point, and then the flash, a pillar up to the sky and the wave.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class IgnitionFx {
    private static final int AFTER = 130, STREAMS = 11, STEPS = 44;
    /** Share of the charge after which everything falls inwards. */
    private static final float FALL = 0.86F;

    private static BlockPos core = BlockPos.ZERO;
    /** Ticks of the charge; -1 = none. Then ticks since the flash; -1 = none. */
    private static int age = -1, after = -1;
    private static float total = 1;
    private static SoundInstance rise;

    /** The timer is over: the Core gathers strength for so many ticks. */
    static void begin(BlockPos at, float ticks) {
        Minecraft mc = Minecraft.getInstance();
        core = at;
        total = Math.max(20, ticks);
        age = 0;
        after = -1;
        Soundscape.hush((int) total);
        float near = near(mc);
        if (near > 0.05F) {
            // The recording is 12 s long and grows until its very end.
            float pitch = Mth.clamp(240 / total, 0.5F, 2);
            rise = new SimpleSoundInstance(ModSounds.CORE_IGNITE_RISE.get().getLocation(), SoundSource.BLOCKS, near, pitch, RandomSource.create(), false, 0,
                    SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            mc.getSoundManager().play(rise);
        }
    }

    /** The flash. */
    static void burst(BlockPos at) {
        silence();
        core = at;
        age = -1;
        after = 0;
    }

    private static void silence() {
        if (rise != null) Minecraft.getInstance().getSoundManager().stop(rise);
        rise = null;
    }

    public static boolean charging() {
        return age >= 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            silence();
            age = after = -1;
            return;
        }
        // The flash never came (the ignition was called off): let go after a while.
        if (age >= 0 && ++age > total + 100) {
            silence();
            age = -1;
        }
        if (after >= 0 && ++after > AFTER) after = -1;
        if (age >= 0) ScreenFx.tremble(near(mc) * ease(age / total) * (fall(0) > 0 ? 0.12F : 0.30F));
    }

    private static float near(Minecraft mc) {
        if (mc.player == null || mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return 0;
        return (float) Mth.clamp(1.4 - mc.player.position().distanceTo(Vec3.atCenterOf(core)) / 90, 0, 1);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float progress(float pt) {
        return age < 0 ? 0 : Math.min(1, (age + pt) / total);
    }

    /** 0 until the light falls inwards, 1 when it is all in. */
    private static float fall(float pt) {
        return ease((progress(pt) - FALL) / (0.97F - FALL));
    }

    /** How dark the world gets around the only light. */
    static float dim(float pt) {
        if (age >= 0) return near(Minecraft.getInstance()) * (0.42F * ease(progress(pt) * 2.2F) + 0.40F * fall(pt));
        return 0;
    }

    /** The Core swells and beats, shrinks to a point, and comes back bigger than it was. */
    public static float size(BlockPos at, float pt) {
        if (!at.equals(core)) return 1;
        if (age >= 0) {
            float k = progress(pt), t = age + pt;
            float beat = Math.max(0, Mth.sin(t * (0.16F + 0.22F * k)));
            return Mth.lerp(fall(pt), 1 + 0.14F * ease(k) + 0.07F * k * beat * beat, 0.22F);
        }
        if (after >= 0 && after < 40) {
            float t = (after + pt) / 40;
            return t < 0.12F ? Mth.lerp(t / 0.12F, 0.22F, 1.45F) : 1 + 0.45F * (1 - ease((t - 0.12F) / 0.88F));
        }
        return 1;
    }

    /** The light around the Core and the column over it follow the same breath. */
    static float glow(float pt) {
        if (age >= 0) return Mth.lerp(fall(pt), 1 + 0.9F * ease(progress(pt)), 0.05F);
        if (after >= 0) return 1 + 1.6F * (1 - ease((after + pt) / 70));
        return 1;
    }

    /** The Dark leans in while the light is being gathered. Only for the eye: the server keeps the real circle. */
    public static float squeeze() {
        return age < 0 ? 1 : 1 - 0.12F * ease(progress(0)) - 0.10F * fall(0);
    }

    // ---------------------------------------------------------------- light in the world

    /** The pose is already moved to world coordinates. */
    public static void draw(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp, float pt) {
        if (age < 0 && after < 0 || !ClientConfig.GLOW.get()) return;
        var s = mc.level.getBlockState(core);
        int stage = s.hasProperty(CoreBlock.GLOW) ? s.getValue(CoreBlock.GLOW) : 0;
        Vec3 heart = new Vec3(core.getX() + 0.5, core.getY() + CoreShape.center(stage, 0), core.getZ() + 0.5);
        if (heart.distanceToSqr(cp) > 200 * 200) return;
        VertexConsumer vc = buf.getBuffer(GlowTypes.GLOW);
        Matrix4f m = ps.last().pose();
        if (age >= 0) {
            float time = age + pt, k = progress(pt);
            float reach = Mth.clamp(ClientState.shownRadius - 1, 6, 26);
            for (int i = 0; i < STREAMS; i++) {
                // Each one sets out a little later than the one before.
                float head = ease((k - 0.03F - 0.018F * i) / 0.42F), tail = ease((k - FALL + 0.05F + 0.004F * i) / 0.13F);
                if (head <= 0.01F || tail >= 0.99F) continue;
                stream(m, vc, mc, heart, cp, i * Mth.TWO_PI / STREAMS + (i % 3) * 0.13F, reach * (0.82F + 0.18F * ((i * 7) % STREAMS) / STREAMS), head, tail, time, 0.35F + 0.65F * k);
            }
            for (Player p : mc.level.players()) {
                if (p.isSpectator() || p.isInvisible() || p.position().distanceToSqr(heart) > (reach + 6) * (reach + 6)) continue;
                float head = ease((k - 0.30F) / 0.25F), tail = ease((k - FALL + 0.03F) / 0.12F);
                if (head > 0.01F && tail < 0.99F) thread(m, vc, p.getPosition(pt).add(0, p.getBbHeight() * 0.62, 0), heart, cp, head, tail, time);
            }
        } else {
            pillar(m, vc, heart, cp, after + pt, CoreShape.radius(stage));
            wave(m, vc, mc, heart, cp, after + pt - 3);
        }
        buf.endBatch(GlowTypes.GLOW);
    }

    /** A vein of light over the ground, winding into the Core. */
    private static void stream(Matrix4f m, VertexConsumer vc, Minecraft mc, Vec3 heart, Vec3 cp, float angle, float reach, float head, float tail, float time, float power) {
        Vec3 p0 = null, s0 = null;
        float a0 = 0;
        double ground = Double.NaN;
        Vec3[] pts = new Vec3[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            float u = i / (float) STEPS, r = reach * (float) Math.pow(1 - u, 1.25);
            float a = angle + u * u * 2.6F + time * 0.004F + 0.10F * Mth.sin(u * 9 - time * 0.05F + angle * 3);
            double x = heart.x + Mth.cos(a) * r, z = heart.z + Mth.sin(a) * r;
            double y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)) + 0.12;
            y = Math.min(y, heart.y + 3);
            ground = Double.isNaN(ground) ? y : ground + (y - ground) * 0.35;
            float up = ease((u - 0.72F) / 0.28F);
            pts[i] = new Vec3(x, Mth.lerp(up, Math.max(ground, y), heart.y), z);
        }
        for (int i = 0; i <= STEPS; i++) {
            float u = i / (float) STEPS;
            Vec3 p = pts[i], dir = pts[Math.min(STEPS, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            Vec3 s = side(dir, cp.subtract(p));
            float pulse = 0.55F + 0.45F * Mth.sin(u * 22 - time * 0.42F + angle * 5);
            float al = power * pulse * ease(u * 6) * Mth.clamp((head * 1.05F - u) * 14, 0, 1) * Mth.clamp((u - tail) * 14 + (tail < 0.01F ? 1 : 0), 0, 1);
            if (p0 != null && (al > 0.004F || a0 > 0.004F)) {
                band(m, vc, p0, p, s0.scale(0.42), s.scale(0.42), a0 * 0.30F, al * 0.30F, 0.45F);
                band(m, vc, p0, p, s0.scale(0.09), s.scale(0.09), a0, al, 0.82F);
            }
            p0 = p;
            s0 = s;
            a0 = al;
        }
    }

    /** What every Keeper gives. */
    private static void thread(Matrix4f m, VertexConsumer vc, Vec3 from, Vec3 to, Vec3 cp, float head, float tail, float time) {
        Vec3 p0 = null, s0 = null;
        float a0 = 0;
        double len = from.distanceTo(to);
        for (int i = 0; i <= 28; i++) {
            float u = i / 28F, arch = Mth.sin(u * Mth.PI);
            Vec3 p = from.lerp(to, u).add(0, arch * (0.12 * len + 0.12 * Mth.sin(time * 0.11F + u * 6)), 0);
            Vec3 s = side(to.subtract(from), cp.subtract(p));
            float al = ease(u * 5) * Mth.clamp((head * 1.05F - u) * 10, 0, 1) * Mth.clamp((u - tail) * 10 + (tail < 0.01F ? 1 : 0), 0, 1) * (0.6F + 0.4F * Mth.sin(u * 14 - time * 0.5F));
            if (p0 != null) {
                band(m, vc, p0, p, s0.scale(0.16), s.scale(0.16), a0 * 0.35F, al * 0.35F, 0.55F);
                band(m, vc, p0, p, s0.scale(0.035), s.scale(0.035), a0, al, 0.95F);
            }
            p0 = p;
            s0 = s;
            a0 = al;
        }
    }

    /** Up to the sky: at once at full width, then thinner and thinner. */
    private static void pillar(Matrix4f m, VertexConsumer vc, Vec3 heart, Vec3 cp, float t, float size) {
        float rise = ease(t / 7), left = 1 - ease((t - 14) / (AFTER - 20));
        if (left <= 0) return;
        Vec3 s = side(new Vec3(0, 1, 0), new Vec3(cp.x - heart.x, 0, cp.z - heart.z));
        float shiver = 1 + 0.06F * Mth.sin(t * 1.7F);
        float[][] layers = {{4.2F, 0.16F, 0.30F}, {1.9F, 0.34F, 0.60F}, {0.7F, 0.85F, 0.95F}};     // half width, strength, whiteness
        double height = 190 * rise;
        for (float[] l : layers) {
            Vec3 w = s.scale(size * l[0] * (0.25F + 0.75F * left) * shiver);
            for (int i = 0; i < 12; i++) {
                float u0 = i / 12F, u1 = (i + 1) / 12F;
                band(m, vc, heart.add(0, u0 * height, 0), heart.add(0, u1 * height, 0), w, w, l[1] * left * (1 - u0 * u0), l[1] * left * (1 - u1 * u1), l[2]);
            }
        }
    }

    /** Rings of light that run away over the land, up the hills and down again. */
    private static void wave(Matrix4f m, VertexConsumer vc, Minecraft mc, Vec3 heart, Vec3 cp, float t) {
        for (int ring = 0; ring < 3; ring++) {
            float w = t - ring * 11, power = (1 - ring * 0.28F) * ease(w / 5) * (1 - ease((w - 30) / 65));
            if (w <= 0 || power <= 0.01F) continue;
            float r = 1.5F + w * 0.62F, tail = Math.min(r, 3.5F + w * 0.05F);
            int n = 96;
            Vec3 out0 = null, in0 = null;
            for (int i = 0; i <= n; i++) {
                float a = i * Mth.TWO_PI / n;
                Vec3 out = onGround(mc, heart, a, r), in = onGround(mc, heart, a, r - tail);
                if (out0 != null) {
                    // A bright edge that fades backwards, and a low curtain of light over it.
                    vertex(m, vc, in0, 0, 0.3F);
                    vertex(m, vc, out0, power * 0.55F, 0.5F);
                    vertex(m, vc, out, power * 0.55F, 0.5F);
                    vertex(m, vc, in, 0, 0.3F);
                    vertex(m, vc, out0, power * 0.8F, 0.8F);
                    vertex(m, vc, out0.add(0, 1.6, 0), 0, 0.4F);
                    vertex(m, vc, out.add(0, 1.6, 0), 0, 0.4F);
                    vertex(m, vc, out, power * 0.8F, 0.8F);
                }
                out0 = out;
                in0 = in;
            }
        }
    }

    private static Vec3 onGround(Minecraft mc, Vec3 heart, float a, float r) {
        double x = heart.x + Mth.cos(a) * r, z = heart.z + Mth.sin(a) * r;
        return new Vec3(x, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)) + 0.15, z);
    }

    private static Vec3 side(Vec3 dir, Vec3 toCamera) {
        Vec3 s = dir.cross(toCamera);
        double l = s.length();
        return l < 1.0E-4 ? new Vec3(1, 0, 0) : s.scale(1 / l);
    }

    /** Bright along the middle, nothing at the edges. */
    private static void band(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 sa, Vec3 sb, float a0, float a1, float white) {
        for (int k = -1; k <= 1; k += 2) {
            vertex(m, vc, a, a0, white);
            vertex(m, vc, a.add(sa.scale(k)), 0, white);
            vertex(m, vc, b.add(sb.scale(k)), 0, white);
            vertex(m, vc, b, a1, white);
        }
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, float a, float white) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(1F, 0.52F + 0.42F * white, 0.18F + 0.62F * white * white, Mth.clamp(a, 0, 1)).endVertex();
    }

    private IgnitionFx() {}
}
