package com.snowikss.fadedworld.client.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** The part of a house of the Light's village that never moves, as plain quads (assets/fadedworld/houses/*.bin, written by
 * tools/models/candlehouses.py). Blocks are the unit; 0, 0, 0 is the middle of the floor, on top of the ground; the front looks
 * north. Faces nobody can ever see are left out. Meant to be built once, into the mesh of the chunks (by cell(), so that no
 * block carries more than its own cubic metre) or into one buffer, never vertex by vertex each frame. */
public final class HouseQuads {
    public final int count;
    /** x y z u v of four corners, then the normal: 23 numbers a quad. u and v are 0..1 of textures/block/candle_house_*.png. */
    public final float[] data;
    /** The least light of a quad, 0..15: windows, flames and the walls round them shine by themselves. */
    public final byte[] light;
    public static final int STRIDE = 23;

    private HouseQuads(int count) {
        this.count = count;
        data = new float[count * STRIDE];
        light = new byte[count];
    }

    public static HouseQuads read(InputStream stream) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(stream, 1 << 16))) {
            HouseQuads q = new HouseQuads(in.readInt());
            for (int i = 0; i < q.count; i++) {
                for (int k = 0; k < STRIDE; k++) q.data[i * STRIDE + k] = in.readFloat();
                q.light[i] = in.readByte();
            }
            return q;
        }
    }

    /** The block a quad belongs to, counted from the block in the middle of the floor: by its centre, a little inwards. */
    public int[] cell(int quad) {
        int o = quad * STRIDE;
        int[] out = new int[3];
        for (int k = 0; k < 3; k++) {
            float mid = (data[o + k] + data[o + 5 + k] + data[o + 10 + k] + data[o + 15 + k]) / 4 - data[o + 20 + k] * 0.01F;
            out[k] = (int) Math.floor(mid + (k == 1 ? 0 : 0.5F));
        }
        return out;
    }
}
