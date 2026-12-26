package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** What the Core's neighbours sound like. Each of the eight has a voice of its own (tools/audio/folk_voices.py). */
public final class SettlerSounds {
    /** Says a few words of its own language, unless it is already making a sound. */
    static void talk(Warmling w, float volume) { voice(w, ModSounds.FOLK_TALK, volume, false); }

    /** A cry of joy cuts the chatter short. */
    static void happy(Warmling w, float volume) { voice(w, ModSounds.FOLK_HAPPY, volume, true); }

    static void upset(Warmling w, float volume) { voice(w, ModSounds.FOLK_UPSET, volume, true); }

    private static void voice(Warmling w, List<RegistryObject<SoundEvent>> of, float volume, boolean first) {
        long now = w.level().getGameTime();
        if (!first && now < w.voiceUntil) return;
        w.voiceUntil = now + 40;
        w.level().playSound(null, w.getX(), w.getEyeY(), w.getZ(), of.get(Math.floorMod(w.kind(), of.size())).get(), SoundSource.NEUTRAL, volume,
                0.97F + w.getRandom().nextFloat() * 0.06F);
    }

    /** The Core speaks their language too, slowly and very low. Its recorded words go with the subtitle; here is only the hum under them. */
    static void coreTalk(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 at, boolean recorded) {
        if (!recorded) level.playSound(null, at.x, at.y, at.z, ModSounds.FOLK_TALK.get(0).get(), SoundSource.NEUTRAL, 1.4F, 0.55F + level.random.nextFloat() * 0.04F);
        level.playSound(null, at.x, at.y, at.z, ModSounds.CORE_HUM.get(), SoundSource.NEUTRAL, 0.35F, 1.2F);
    }

    public static SoundEvent puff() { return SoundEvents.FIRE_EXTINGUISH; }

    public static SoundEvent build() { return SoundEvents.WOOD_PLACE; }

    public static SoundEvent chirp() { return SoundEvents.PARROT_AMBIENT; }

    public static SoundEvent flap() { return SoundEvents.PARROT_FLY; }

    /** The instrument of each voice in the evening song. */
    public static SoundEvent voice(int kind) {
        return switch (kind) {
            case 0 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 1 -> SoundEvents.NOTE_BLOCK_HARP.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BASEDRUM.value();
            case 3 -> SoundEvents.NOTE_BLOCK_FLUTE.value();
            case 4 -> SoundEvents.NOTE_BLOCK_XYLOPHONE.value();
            case 5 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 6 -> SoundEvents.NOTE_BLOCK_GUITAR.value();
            default -> SoundEvents.NOTE_BLOCK_CHIME.value();
        };
    }

    private SettlerSounds() {}
}
