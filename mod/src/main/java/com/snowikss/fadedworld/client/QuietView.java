package com.snowikss.fadedworld.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/** The air of the quiet place: the black fog beyond the Wall opens into a pale blue one. */
@OnlyIn(Dist.CLIENT)
public final class QuietView {
    private static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(0.62F, 0.76F, 0.98F), 0.7F);
    private static BlockPos at;
    /** 0 outside, 1 deep inside; changes slowly. */
    public static float inside;

    public static void set(BlockPos pos) {
        at = pos;
    }

    public static void reset() {
        at = null;
        inside = 0;
        QuietHud.reset();
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        float want = 0;
        if (at != null) {
            double dx = mc.player.getX() - at.getX() - 0.5, dz = mc.player.getZ() - at.getZ() - 0.5;
            want = (float) Mth.clamp(1.6 - Math.sqrt(dx * dx + dz * dz) / 18, 0, 1);
        }
        inside += Mth.clamp(want - inside, -0.02F, 0.02F);
        if (inside < 0.3F || at == null) return;
        var r = mc.level.random;
        double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 11;
        double x = at.getX() + 0.5 + Math.cos(a) * d, y = at.getY() + 0.3 + r.nextDouble() * 6, z = at.getZ() + 0.5 + Math.sin(a) * d;
        if (r.nextInt(3) == 0) mc.level.addParticle(MOTE, x, y, z, 0, 0.01, 0);
        else mc.level.addParticle(ParticleTypes.ASH, x, y + 2, z, 0, -0.01, 0);
    }

    static float fog(float far) {
        return Mth.lerp(inside, far, 44);
    }

    static void color(ViewportEvent.ComputeFogColor e) {
        e.setRed(Mth.lerp(inside, e.getRed(), 0.055F));
        e.setGreen(Mth.lerp(inside, e.getGreen(), 0.085F));
        e.setBlue(Mth.lerp(inside, e.getBlue(), 0.135F));
    }

    private QuietView() {}
}
