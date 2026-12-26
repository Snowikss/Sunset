package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One soft drifting particle with a few characters. */
public final class FadeParticles extends TextureSheetParticle {
    public enum Style { LIGHT, DARK, FIREFLY, LEAF, MIST, PETAL, GROW }

    /** The game's translucent particles, but they hide nothing that is drawn after them. */
    static final ParticleRenderType SOFT = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textures) {
            ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT.begin(builder, textures);
            // Our kind is drawn after the game's own ones, and a thing that flies into the bag leaves the depth test off: for that moment everything shone through stone.
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(false);
        }

        @Override
        public void end(Tesselator tesselator) {
            ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT.end(tesselator);
            RenderSystem.depthMask(true);
        }

        @Override
        public String toString() {
            return "FADEDWORLD_SOFT";
        }
    };

    private static final float[][] PETALS = {{0.88F, 0.84F, 0.78F}, {0.84F, 0.63F, 0.67F}, {0.84F, 0.72F, 0.46F}, {0.66F, 0.65F, 0.82F}, {0.58F, 0.74F, 0.44F}};

    private final Style style;
    private final float baseSize, maxAlpha, spin, phase;
    /** Drifted into a solid block: its edges would stick out of the stone and blink there. */
    private boolean buried;

    private FadeParticles(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, Style style) {
        super(level, x, y, z);
        this.style = style;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.hasPhysics = falls();
        this.phase = random.nextFloat() * Mth.TWO_PI;
        this.roll = this.oRoll = glows() ? 0 : phase;
        pickSprite(sprites);
        switch (style) {
            case LIGHT -> {
                baseSize = 0.05F + random.nextFloat() * 0.07F;
                maxAlpha = 0.95F;
                spin = 0;
                lifetime = 30 + random.nextInt(40);
                friction = 0.95F;
                float k = random.nextFloat();
                setColor(1.0F, 0.72F + 0.2F * k, 0.32F + 0.38F * k);
            }
            case DARK -> {
                baseSize = 0.25F + random.nextFloat() * 0.45F;
                maxAlpha = 0.55F;
                spin = (random.nextFloat() - 0.5F) * 0.06F;
                lifetime = 40 + random.nextInt(50);
                friction = 0.96F;
                float k = random.nextFloat() * 0.05F;
                setColor(0.05F + k, 0.03F + k * 0.5F, 0.09F + k * 1.6F);
            }
            case FIREFLY -> {
                baseSize = 0.05F + random.nextFloat() * 0.03F;
                maxAlpha = 1.0F;
                spin = 0;
                lifetime = 120 + random.nextInt(120);
                friction = 0.98F;
                setColor(0.78F, 1.0F, 0.38F);
            }
            case LEAF -> {
                baseSize = 0.07F + random.nextFloat() * 0.05F;
                maxAlpha = 1.0F;
                spin = 0.05F + random.nextFloat() * 0.08F;
                lifetime = 160 + random.nextInt(80);
                friction = 0.97F;
                int c = BiomeColors.getAverageFoliageColor(level, BlockPos.containing(x, y, z));
                float k = 0.8F + random.nextFloat() * 0.25F;
                setColor(Math.min(1, (c >> 16 & 255) / 255F * k), Math.min(1, (c >> 8 & 255) / 255F * k), Math.min(1, (c & 255) / 255F * k));
            }
            case PETAL -> {
                baseSize = 0.06F + random.nextFloat() * 0.04F;
                maxAlpha = 1.0F;
                spin = (random.nextFloat() - 0.5F) * 0.22F;
                lifetime = 34 + random.nextInt(26);
                friction = 0.95F;
                float[] c = PETALS[random.nextInt(PETALS.length)];
                setColor(c[0], c[1], c[2]);
            }
            case GROW -> {
                baseSize = 0.045F + random.nextFloat() * 0.045F;
                maxAlpha = 0.5F;
                spin = 0;
                lifetime = 14 + random.nextInt(14);
                friction = 0.95F;
                float k = random.nextFloat();
                setColor(0.46F + 0.20F * k, 0.76F, 0.38F + 0.10F * k);
            }
            default -> {
                baseSize = 1.6F + random.nextFloat() * 1.8F;
                maxAlpha = 0.13F;
                spin = (random.nextFloat() - 0.5F) * 0.008F;
                lifetime = 160 + random.nextInt(120);
                friction = 1.0F;
                setColor(0.92F, 0.94F, 0.98F);
            }
        }
        this.quadSize = baseSize;
        this.alpha = 0;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        float t = age * 0.08F + phase;
        switch (style) {
            case LIGHT, GROW -> yd += 0.0006;
            case DARK -> {
                xd += Mth.sin(t * 1.3F) * 0.0012;
                zd += Mth.cos(t * 1.1F) * 0.0012;
                yd += 0.0008;
            }
            case FIREFLY -> {
                xd += Mth.sin(t) * 0.0022 + (random.nextFloat() - 0.5F) * 0.002;
                yd += Mth.cos(t * 0.7F) * 0.0012;
                zd += Mth.cos(t * 1.2F) * 0.0022 + (random.nextFloat() - 0.5F) * 0.002;
            }
            case LEAF, PETAL -> {
                if (!onGround) {
                    xd += Mth.sin(t * 1.6F) * 0.0035;
                    zd += Mth.cos(t * 1.3F) * 0.0025;
                    yd = Math.max(-0.045, yd - (style == Style.PETAL ? 0.005 : 0.003));
                } else {
                    xd = zd = 0;
                }
            }
            default -> { }
        }
        move(xd, yd, zd);
        if (!falls()) {
            BlockPos at = BlockPos.containing(x, y, z);
            buried = level.getBlockState(at).isSolidRender(level, at);
        }
        xd *= friction;
        zd *= friction;
        if (!falls()) yd *= friction;
        if (!(falls() && onGround)) roll += spin;
        float life = age / (float) lifetime;
        float fade = Math.min(1, Math.min(life * 6, (1 - life) * 4));
        if (style == Style.FIREFLY) fade *= Mth.clamp(0.5F + Mth.sin(t * 1.9F) * 0.9F, 0, 1);
        if (style == Style.LIGHT) fade *= 0.8F + 0.2F * Mth.sin(t * 4);
        alpha = maxAlpha * fade;
        if (style == Style.DARK) quadSize = baseSize * (0.6F + life * 0.9F);
        if (style == Style.LIGHT || style == Style.GROW) quadSize = baseSize * (1 - life * 0.5F);
    }

    /** The light of the place, but never less than that of a far candle. */
    static int glimmer(int light) {
        return LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light));
    }

    private boolean falls() {
        return style == Style.LEAF || style == Style.PETAL;
    }

    private boolean glows() {
        return style == Style.LIGHT || style == Style.FIREFLY || style == Style.GROW;
    }

    /** A puff close to the eyes would fill the screen with squares, so it melts there. */
    @Override
    public void render(VertexConsumer vc, Camera camera, float pt) {
        if (buried) return;
        if (style != Style.DARK && style != Style.MIST) {
            super.render(vc, camera, pt);
            return;
        }
        double d = camera.getPosition().distanceTo(new Vec3(Mth.lerp(pt, xo, x), Mth.lerp(pt, yo, y), Mth.lerp(pt, zo, z)));
        float near = Mth.clamp(((float) d - 1 - quadSize) / (1.5F + quadSize), 0, 1);
        if (near <= 0) return;
        float full = alpha;
        alpha = full * near;
        super.render(vc, camera, pt);
        alpha = full;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return falls() ? ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT : SOFT;
    }

    @Override
    protected int getLightColor(float pt) {
        // The green ones only glimmer: in full light a shader pack makes lamps of them at night.
        if (style == Style.GROW) return glimmer(super.getLightColor(pt));
        return glows() ? 0xF000F0 : super.getLightColor(pt);
    }

    public record Provider(SpriteSet sprites, Style style) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new FadeParticles(level, x, y, z, dx, dy, dz, sprites, style);
        }
    }
}
