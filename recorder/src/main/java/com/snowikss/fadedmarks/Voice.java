package com.snowikss.fadedmarks;

/** Whether somebody has been speaking in the voice chat. Written from its threads, read by the game. */
public final class Voice {
    /** Quieter than this is an open microphone, not speech. */
    private static final int SPEECH = 800;
    private static volatile boolean heard;

    private Voice() {
    }

    static void hear(short[] audio) {
        if (audio == null) return;
        for (short s : audio) {
            if (Math.abs(s) > SPEECH) {
                heard = true;
                return;
            }
        }
    }

    static boolean take() {
        boolean was = heard;
        heard = false;
        return was;
    }
}
