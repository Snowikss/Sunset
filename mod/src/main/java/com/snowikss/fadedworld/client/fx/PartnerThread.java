package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.client.model.GlowTypes;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The light between partners. It flares up for a few seconds when they meet and shows again beyond the Wall when they are about
 * to walk too far from each other: there, staying close calms the fear. A soft swaying ribbon with sparks running along it, hidden by walls like everything else.
 */
public final class PartnerThread {
    private static final double NEAR = 16, APART = 24;
    private static final int MEETING = 120;
    private static final Map<UUID, Link> LINKS = new HashMap<>();
    /** For screenshots: draws a thread to this point as if a partner stood there. */
    public static Vec3 demo;

    private static final class Link {
        boolean together;
        int meeting;
        float glow, oldGlow;
    }

    /** Once a client tick. */
    public static void tick(Minecraft mc) {
        LINKS.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
        if (!ClientConfig.PARTNER_THREAD.get()) {
            LINKS.clear();
            return;
        }
        for (Player o : mc.level.players()) {
            if (o == mc.player) continue;
            Link k = LINKS.computeIfAbsent(o.getUUID(), id -> new Link());
            double d = o.distanceTo(mc.player);
            if (!k.together && d < NEAR * 0.75) {
                k.together = true;
                k.meeting = MEETING;
            } else if (d > APART) {
                k.together = false;
            }
            if (k.meeting > 0) k.meeting--;
            boolean seen = !o.isSpectator() && !mc.player.isSpectator() && !o.isInvisible() && d < NEAR;
            float want = !seen ? 0 : k.meeting > 0 ? 1 : WorldRenderer.edgeDistance() < 0 ? (float) Mth.clamp((d - 8) / 5, 0, 1) * 0.7F : 0;
            k.oldGlow = k.glow;
            k.glow += Mth.clamp(want - k.glow, -0.025F, 0.06F);
            if (k.glow > 0.3F && mc.level.random.nextInt(5) == 0) {
                Vec3 p = point(heart(mc.player, 1), heart(o, 1), 0.15F + mc.level.random.nextFloat() * 0.7F, mc.level.getGameTime());
                mc.level.addParticle(ModParticles.LIGHT_MOTE.get(), p.x, p.y, p.z, 0, 0.004, 0);
            }
        }
    }

    /** The pose is already moved to world coordinates. */
    public static void draw(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp, float pt) {
        VertexConsumer vc = null;
        float time = mc.level.getGameTime() % 100000 + pt;
        for (Player o : mc.level.players()) {
            Link k = LINKS.get(o.getUUID());
            float glow = k == null ? 0 : Mth.lerp(pt, k.oldGlow, k.glow);
            if (glow < 0.01F || com.snowikss.fadedworld.client.Gestures.frozen >= 0) continue;
            if (vc == null) vc = buf.getBuffer(GlowTypes.GLOW);
            ribbon(ps.last().pose(), vc, heart(mc.player, pt), heart(o, pt), cp, time, glow);
        }
        if (demo != null) {
            vc = buf.getBuffer(GlowTypes.GLOW);
            ribbon(ps.last().pose(), vc, mc.player.getPosition(pt).add(0, 0.6, 0), demo, cp, time, 1);
        }
        if (vc != null) buf.endBatch(GlowTypes.GLOW);
    }

    private static Vec3 heart(Player p, float pt) {
        return p.getPosition(pt).add(0, p.getBbHeight() * 0.6, 0);
    }

    /** Hangs a little and sways like a hair in the air. */
    private static Vec3 point(Vec3 a, Vec3 b, float t, float time) {
        double len = a.distanceTo(b), arch = Math.sin(t * Math.PI);
        double sway = Math.sin(time * 0.05 + t * 7) * 0.05 * len * 0.3, lift = Math.sin(time * 0.037 + t * 5) * 0.04 * len * 0.3;
        Vec3 along = b.subtract(a), side = new Vec3(-along.z, 0, along.x).normalize();
        return a.lerp(b, t).add(side.scale(sway * arch)).add(0, (lift - 0.035 * len) * arch, 0);
    }

    private static void ribbon(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 cp, float time, float glow) {
        int steps = Mth.clamp((int) (a.distanceTo(b) * 4), 12, 56);
        for (int layer = 0; layer < 2; layer++) {
            float width = layer == 0 ? 0.13F : 0.028F, power = glow * (layer == 0 ? 0.28F : 0.85F);
            Vec3 p0 = null, s0 = null;
            float a0 = 0;
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                Vec3 p = point(a, b, t, time), dir = point(a, b, Math.min(1, t + 0.02F), time).subtract(point(a, b, Math.max(0, t - 0.02F), time));
                Vec3 s = dir.cross(cp.subtract(p)).normalize().scale(width * (0.45 + 0.55 * Math.sin(t * Math.PI)));
                // Nothing at the ends, so it never sticks out of a body or cuts across the screen; two pulses run from heart to heart.
                float ends = Mth.clamp(Math.min(t, 1 - t) * 5, 0, 1);
                float pulse = pulse(t, time * 0.014F) + pulse(1 - t, time * 0.011F + 0.4F);
                float al = Math.min(1, power * ends * ends * (0.35F + 0.65F * pulse));
                if (p0 != null) {
                    for (int side = -1; side <= 1; side += 2) {
                        vertex(m, vc, p0, a0);
                        vertex(m, vc, p0.add(s0.scale(side)), 0);
                        vertex(m, vc, p.add(s.scale(side)), 0);
                        vertex(m, vc, p, al);
                    }
                }
                p0 = p;
                s0 = s;
                a0 = al;
            }
        }
    }

    private static float pulse(float t, float at) {
        float d = Math.abs(t - Mth.frac(at) * 1.4F + 0.2F);
        return Math.max(0, 1 - d * 5);
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, float a) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(1F, 0.80F, 0.46F, a).endVertex();
    }

    private PartnerThread() {}
}
