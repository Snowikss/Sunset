package com.snowikss.fadedworld.game;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Stand-in vanilla sounds of the Core's neighbours, all in one place so that they are easy to replace with our own. */
public final class SettlerSounds {
    public static SoundEvent talk() { return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; }

    public static SoundEvent happy() { return SoundEvents.ALLAY_ITEM_GIVEN; }

    public static SoundEvent upset() { return SoundEvents.ALLAY_HURT; }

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
