package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Sound events are mapped in assets/fadedworld/sounds.json. Until the voiced .ogg files
 * exist, the voice events point at quiet vanilla sounds so every line still has a cue.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, FadedWorld.MODID);

    public static final RegistryObject<SoundEvent> VOICE_NARRATOR = reg("voice.narrator");
    public static final RegistryObject<SoundEvent> VOICE_CORE = reg("voice.core");
    public static final RegistryObject<SoundEvent> VOICE_DARKNESS = reg("voice.darkness");
    public static final RegistryObject<SoundEvent> CORE_HUM = reg("core.hum");
    public static final RegistryObject<SoundEvent> CORE_IGNITE = reg("core.ignite");
    public static final RegistryObject<SoundEvent> WHISPER = reg("entity.whisperer.whisper");
    public static final RegistryObject<SoundEvent> WEEP = reg("entity.weeper.weep");
    public static final RegistryObject<SoundEvent> WEEPER_LUNGE = reg("entity.weeper.lunge");
    public static final RegistryObject<SoundEvent> WALL_PULSE = reg("wall.pulse");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(FadedWorld.id(name)));
    }

    private ModSounds() {}
}
