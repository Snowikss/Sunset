package com.snowikss.fadedworld.client.model;

/** Colour of the small light by the class of its Keeper: the same fire, painted over by its brightness. Kinds are those of WispTree.hue. */
public final class WispHue {
    public static final int FIRE = 0, LIGHT = 1, SHADOW = 2, KEEPER = 3, BINDER = 4;
    /** From the darkest edge to the white heart. */
    private static final int[][] RAMP = {null, null,
            {0x12061F, 0x4A1C8C, 0x9A48F0, 0xD49CFF, 0xFBF0FF},
            {0x04121F, 0x135A92, 0x38AEF0, 0x9CE2FF, 0xF2FCFF},
            {0x06170A, 0x1C6A2C, 0x4CC84E, 0xB4F27C, 0xF8FFE6}};
    /** One colour for a glow, a spark or a sign. */
    private static final int[] MAIN = {0xFFA23C, 0xFFC860, 0xA050F0, 0x50BEF5, 0x5ACD55};

    public static int main(int kind) {
        return MAIN[kind < 0 || kind >= MAIN.length ? 0 : kind];
    }

    public static int at(int kind, int rgb) {
        if (kind == LIGHT) return CoreShape.mix(rgb, 0xFFF2B0, 0.16F);     // the ordinary fire, only brighter
        if (kind <= 0 || kind >= RAMP.length) return rgb;
        float bright = ((rgb >> 16 & 255) * 0.42F + (rgb >> 8 & 255) * 0.46F + (rgb & 255) * 0.12F) / 255, x = Math.min(3.999F, bright * 4.25F);
        int[] ramp = RAMP[kind];
        return CoreShape.mix(ramp[(int) x], ramp[(int) x + 1], x - (int) x);
    }

    /** Burnt out: ash with a little of its warmth left. */
    public static int ash(int rgb) {
        int l = ((rgb >> 16 & 255) * 42 + (rgb >> 8 & 255) * 46 + (rgb & 255) * 12) / 100;
        l = 34 + l * 116 / 255;
        return l << 16 | l * 24 / 25 << 8 | l * 24 / 25;
    }

    private WispHue() {}
}
