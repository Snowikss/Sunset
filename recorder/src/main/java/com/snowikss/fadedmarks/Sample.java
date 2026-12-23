package com.snowikss.fadedmarks;

/** What happened during one second of the recording. Only facts; what they mean is decided by {@link Analyzer}. */
public final class Sample {
    public static final float NO_SOUND = -100;

    public final int second;
    /** Any key, mouse button or camera turn. */
    public boolean input;
    public boolean moving;
    public boolean digging;
    public int placed;
    public boolean screen;
    public boolean paused;
    /** A mob is after somebody nearby, the player was hurt or hit something. */
    public boolean danger;
    /** Something unpleasant was heard nearby. */
    public boolean scary;
    /** Microphone level in OBS, dB. */
    public float mic = NO_SOUND;
    /** Somebody speaks in the voice chat, the player included. */
    public boolean voice;

    public Sample(int second) {
        this.second = second;
    }

    public static String csvHeader() {
        return "second,input,moving,digging,placed,screen,paused,danger,scary,mic,voice";
    }

    public String csv() {
        return second + "," + bit(input) + "," + bit(moving) + "," + bit(digging) + "," + placed + "," + bit(screen) + "," + bit(paused) + ","
                + bit(danger) + "," + bit(scary) + "," + Math.round(mic) + "," + bit(voice);
    }

    private static int bit(boolean b) {
        return b ? 1 : 0;
    }
}
