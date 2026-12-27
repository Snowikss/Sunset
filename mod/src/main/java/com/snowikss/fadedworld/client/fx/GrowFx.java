package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What the Grower leaves behind: a seed of light that flies to a plant, and flowers that stand on the ground for a moment. */
public final class GrowFx {

    /** Flies in an arc by the way it was given (its "speed" is the whole way), leaves a green thread and opens in petals. */
    private static final class Seed extends TextureSheetParticle {
        private final double fromX, fromY, fromZ, wayX, wayY, wayZ, arc;

        Seed(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            fromX = x;
            fromY = y;
            fromZ = z;
            wayX = dx;
            wayY = dy;
            wayZ = dz;
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            arc = 0.35 + far * 0.13;
            lifetime = Mth.clamp((int) (7 + far * 1.4), 8, 24);
            quadSize = 0.09F;
            alpha = 0.65F;
            hasPhysics = false;
            setColor(0.70F, 0.84F, 0.50F);
            pickSprite(sprites);
        }

        private Vec3 at(double k) {
            return new Vec3(fromX + wayX * k, fromY + wayY * k + Math.sin(Math.PI * k) * arc, fromZ + wayZ * k);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                open();
                remove();
                return;
            }
            Vec3 a = at((age - 1.0) / lifetime), b = at((double) age / lifetime);
            setPos(b.x, b.y, b.z);
            for (int i = 0; i < 3; i++) {
                Vec3 q = a.lerp(b, i / 3.0);
                level.addParticle(ModParticles.GROW_MOTE.get(), q.x, q.y, q.z, 0, 0, 0);
            }
        }

        private void open() {
            float turn = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < 6; i++) {
                float a = turn + i * Mth.TWO_PI / 6;
                level.addParticle(ModParticles.PETAL.get(), x + Mth.cos(a) * 0.12, y, z + Mth.sin(a) * 0.12, Mth.cos(a) * 0.055, 0.055, Mth.sin(a) * 0.055);
            }
            for (int i = 0; i < 3; i++) {
                level.addParticle(ModParticles.GROW_MOTE.get(), x + (random.nextDouble() - 0.5) * 0.5, y + (random.nextDouble() - 0.5) * 0.5, z + (random.nextDouble() - 0.5) * 0.5, 0, 0.02, 0);
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return FadeParticles.SOFT;
        }

        @Override
        protected int getLightColor(float pt) {
            return FadeParticles.glimmer(super.getLightColor(pt));
        }
    }

    /** A flower or a leaf that rises from the ground, stands and sinks away. It turns to the eyes only sideways, like something that has roots. */
    private static final class Bloom extends TextureSheetParticle {
        private final float size;
        private final boolean mirrored;

        Bloom(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            size = 0.42F + random.nextFloat() * 0.26F;
            mirrored = random.nextBoolean();
            lifetime = 55 + random.nextInt(40);
            hasPhysics = false;
            float k = 0.78F + random.nextFloat() * 0.1F;
            setColor(k, k, k);
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) remove();
        }

        @Override
        public void render(VertexConsumer vc, Camera camera, float pt) {
            float t = age + pt, up = Mth.clamp(t / 9, 0, 1), down = Mth.clamp((lifetime - t) / 14, 0, 1);
            // a little higher than it will stand, then back
            float grown = up < 1 ? up * (2.4F - 1.4F * up) : 1, high = size * grown * down, wide = size * (0.55F + 0.45F * Math.min(up, down)) / 2;
            if (high <= 0.01F) return;
            Vec3 eye = camera.getPosition();
            float px = (float) (x - eye.x), py = (float) (y - eye.y), pz = (float) (z - eye.z), sway = Mth.sin(t * 0.09F + (float) x) * 0.03F * high / size;
            Quaternionf turn = new Quaternionf().rotationY(-camera.getYRot() * Mth.DEG_TO_RAD);
            float u0 = mirrored ? getU1() : getU0(), u1 = mirrored ? getU0() : getU1();
            int light = getLightColor(pt);
            corner(vc, turn, -wide, 0, px, py, pz, u1, getV1(), light);
            corner(vc, turn, -wide + sway, high, px, py, pz, u1, getV0(), light);
            corner(vc, turn, wide + sway, high, px, py, pz, u0, getV0(), light);
            corner(vc, turn, wide, 0, px, py, pz, u0, getV1(), light);
        }

        private void corner(VertexConsumer vc, Quaternionf turn, float side, float up, float px, float py, float pz, float u, float v, int light) {
            Vector3f p = new Vector3f(side, up, 0).rotate(turn).add(px, py, pz);
            vc.vertex(p.x, p.y, p.z).uv(u, v).color(rCol, gCol, bCol, 1F).uv2(light).endVertex();
        }

        @Override
        public ParticleRenderType getRenderType() {
            return FadeParticles.SOFT;
        }
    }

    public record SeedProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new Seed(level, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record BloomProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new Bloom(level, x, y, z, sprites);
        }
    }

    private GrowFx() {}
}
