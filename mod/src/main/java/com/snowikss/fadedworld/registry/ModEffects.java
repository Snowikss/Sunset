package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Favours for a time. What they do is in game/Umbra; their time runs only beyond the Wall. */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, FadedWorld.MODID);

    public static final RegistryObject<MobEffect> UNSEEN = reg("unseen", 0x8C9AD0);
    public static final RegistryObject<MobEffect> UNTWISTED = reg("untwisted", 0xDDE4FA);
    public static final RegistryObject<MobEffect> HER_EYES = reg("her_eyes", 0x5F6EA8);

    private static RegistryObject<MobEffect> reg(String name, int color) {
        return EFFECTS.register(name, () -> new Favour(color));
    }

    private static final class Favour extends MobEffect {
        Favour(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }
    }

    private ModEffects() {}
}
