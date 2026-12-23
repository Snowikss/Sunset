package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.WorldRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/**
 * The spark of the end rod, which all pillars of light are made of. The Wall hides the land behind it, but not these signals:
 * a spark beyond the Wall is drawn on the near side of it, just as small and in the same direction.
 */
public final class SignalLight extends SimpleAnimatedParticle {
    private SignalLight(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites, 0.0125F);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        quadSize *= 0.75F;
        lifetime = 60 + random.nextInt(12);
        setFadeColor(15916745);
        setSpriteFromAge(sprites);
    }

    @Override
    public void move(double dx, double dy, double dz) {
        setBoundingBox(getBoundingBox().move(dx, dy, dz));
        setLocationFromBoundingbox();
    }

    @Override
    public void render(VertexConsumer vc, Camera cam, float pt) {
        double t = ClientState.hasCore ? toWall(cam.getPosition()) : 1;
        if (t >= 1) {
            super.render(vc, cam, pt);
            return;
        }
        Vec3 c = cam.getPosition();
        double x0 = x, y0 = y, z0 = z, xo0 = xo, yo0 = yo, zo0 = zo;
        float size = quadSize;
        x = c.x + (x - c.x) * t;
        y = c.y + (y - c.y) * t;
        z = c.z + (z - c.z) * t;
        xo = c.x + (xo - c.x) * t;
        yo = c.y + (yo - c.y) * t;
        zo = c.z + (zo - c.z) * t;
        quadSize = (float) (size * t);
        super.render(vc, cam, pt);
        x = x0;
        y = y0;
        z = z0;
        xo = xo0;
        yo = yo0;
        zo = zo0;
        quadSize = size;
    }

    /** The part of the way from the eyes to the spark before the Wall; 1 when the Wall is not between them or the spark is inside. */
    private double toWall(Vec3 c) {
        double r = WorldRenderer.curtain();
        double px = c.x - ClientState.core.getX() - 0.5, pz = c.z - ClientState.core.getZ() - 0.5;
        double dx = x - c.x, dz = z - c.z;
        double ex = px + dx, ez = pz + dz;
        if (ex * ex + ez * ez <= r * r) return 1;
        double qa = dx * dx + dz * dz, qb = px * dx + pz * dz, qc = px * px + pz * pz - r * r;
        double disc = qb * qb - qa * qc;
        if (qa < 1.0E-4 || disc <= 0) return 1;
        double root = Math.sqrt(disc), t = qc > 0 ? (-qb - root) / qa : (-qb + root) / qa;
        return t <= 0 || t >= 1 ? 1 : Math.max(0.02, t * 0.97);
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new SignalLight(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
