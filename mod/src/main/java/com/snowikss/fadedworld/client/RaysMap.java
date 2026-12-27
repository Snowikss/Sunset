package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Rays;

import java.util.HashMap;
import java.util.Map;

/** Where the skills of the Rays tree stand on the screen. Made by tools/gui/rays_layout.py, which keeps them from touching; do not edit. */
final class RaysMap {
    /** Half the size of the whole tree and of a plain skill, in the units of the table. */
    static final float W = 142, H = 100, R = 7.6F;

    private static final Object[] TABLE = {
            "l1", -20.4F, -15.5F, "lm20", -47.4F, -17.6F, "l2", -24.0F, -35.2F, "lm30", -73.8F, -20.5F, "lb", -54.0F, -36.7F,
            "lm32", -20.7F, -55.0F, "lm40", -97.3F, -20.5F, "lm41", -74.1F, -39.7F, "lkey", -49.2F, -59.4F, "lm43", -20.4F, -74.2F,
            "lm50", -116.5F, -21.4F, "lm51", -92.9F, -44.1F, "l3", -71.2F, -66.8F, "lm53", -37.8F, -82.5F, "lm60", -118.7F, -40.5F,
            "l4", -92.1F, -68.7F, "lm62", -56.9F, -81.1F, "l7", -113.4F, -79.6F, "s1", 25.5F, -17.7F, "sm20", 22.7F, -38.3F,
            "s2", 53.3F, -15.7F, "sm30", 18.3F, -56.8F, "sd", 52.3F, -45.8F, "sm32", 80.2F, -18.3F, "sm40", 20.2F, -75.9F,
            "sm41", 55.1F, -65.7F, "skey", 75.1F, -51.5F, "sm43", 99.9F, -20.5F, "sm50", 39.3F, -77.8F, "sm51", 72.6F, -73.6F,
            "s3", 97.3F, -44.9F, "sm53", 119.0F, -21.4F, "sm60", 53.7F, -90.5F, "s4", 95.7F, -66.1F, "sm62", 117.0F, -40.5F,
            "s7", 114.8F, -80.4F, "k1", 24.5F, 16.9F, "km20", 51.9F, 16.0F, "k2", 20.6F, 36.5F, "km30", 81.3F, 17.5F,
            "kb", 55.3F, 45.3F, "km32", 18.1F, 56.5F, "km40", 100.3F, 20.4F, "km41", 82.5F, 38.3F, "kkey", 49.0F, 67.5F,
            "km43", 20.0F, 75.6F, "km50", 119.4F, 21.4F, "km51", 99.8F, 46.6F, "k3", 70.9F, 74.9F, "km53", 36.3F, 85.8F,
            "km60", 119.3F, 40.6F, "k4", 93.4F, 67.6F, "km62", 55.3F, 88.8F, "k7", 114.7F, 78.5F, "b1", -25.0F, 18.9F,
            "bm20", -22.2F, 38.5F, "bh", -51.4F, 15.3F, "bm30", -18.4F, 57.1F, "bg", -52.5F, 46.4F, "bm32", -79.1F, 17.9F,
            "bm40", -19.7F, 76.2F, "bm41", -49.5F, 73.8F, "bkey", -80.1F, 46.3F, "bm43", -98.1F, 20.3F, "bm50", -35.6F, 87.0F,
            "bm51", -73.3F, 79.4F, "bl", -103.2F, 48.6F, "bm53", -117.3F, 21.3F, "bm60", -54.4F, 92.3F, "bt", -94.1F, 67.5F,
            "bm62", -124.7F, 39.0F, "b7", -114.4F, 80.0F, "ls2", 0.0F, -22.3F, "ls3", 0.0F, -45.0F, "ls4", 0.0F, -67.6F,
            "ls5", 0.0F, -90.1F, "sk2", 37.6F, 0.0F, "sk3", 69.0F, 0.0F, "sk4", 93.5F, 0.0F, "sk5", 117.2F, 0.0F,
            "kb2", 0.0F, 22.3F, "kb3", 0.0F, 45.0F, "kb4", 0.0F, 67.7F, "kb5", 0.0F, 90.1F, "bl2", -35.2F, 0.0F,
            "bl3", -67.4F, 0.0F, "bl4", -91.0F, 0.0F, "bl5", -114.7F, 0.0F, "kf1", 39.9F, 30.9F, "kf2", 66.1F, 28.7F,
            "kf3", 35.9F, 49.6F, "kf4", 73.0F, 54.9F, "sf1", 39.8F, -30.3F, "sf2", 37.2F, -58.7F, "sf3", 66.1F, -31.2F,
            "b2", -39.6F, 31.3F, "b3", -37.3F, 59.1F, "b5", -64.6F, 30.4F, "b4", -64.7F, 62.3F
    };
    private static final Map<String, float[]> AT = new HashMap<>();

    static {
        for (int i = 0; i < TABLE.length; i += 3) AT.put((String) TABLE[i], new float[]{(Float) TABLE[i + 1], (Float) TABLE[i + 2]});
    }

    static float[] at(Rays.Node n) {
        float[] p = AT.get(n.id());
        if (p != null) return p;
        // A new skill nobody has found a place for yet: on its ring, by its angle.
        double a = Math.toRadians(n.angle());
        return new float[]{(float) Math.cos(a) * W * n.ring() / Rays.RINGS, (float) Math.sin(a) * H * n.ring() / Rays.RINGS};
    }

    private RaysMap() {}
}
