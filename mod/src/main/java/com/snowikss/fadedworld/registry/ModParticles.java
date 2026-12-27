package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Particles of the mod. Sprites are drawn by tools/gen_particles.py. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, FadedWorld.MODID);

    /** Warm glowing speck of the Core's light. */
    public static final RegistryObject<SimpleParticleType> LIGHT_MOTE = reg("light_mote");
    /** Curling scrap of Darkness. */
    public static final RegistryObject<SimpleParticleType> DARK_WISP = reg("dark_wisp");
    public static final RegistryObject<SimpleParticleType> FIREFLY = reg("firefly");
    public static final RegistryObject<SimpleParticleType> LEAF = reg("leaf");
    public static final RegistryObject<SimpleParticleType> MIST = reg("mist");
    /** The Grower's: a flower on the ground, a petal, a green speck, and the seed that flies to a plant (its speed is its whole way). */
    public static final RegistryObject<SimpleParticleType> BLOOM = reg("bloom");
    public static final RegistryObject<SimpleParticleType> PETAL = reg("petal");
    public static final RegistryObject<SimpleParticleType> GROW_MOTE = reg("grow_mote");
    public static final RegistryObject<SimpleParticleType> GROW_SEED = reg("grow_seed");

    private static RegistryObject<SimpleParticleType> reg(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    private ModParticles() {}
}
