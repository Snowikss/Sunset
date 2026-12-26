package com.snowikss.fadedworld.client.model;

/**
 * What the small light feels, as numbers that can flow one into another: the eyes, the brows, the mouth and the way it
 * carries itself. No game classes here, so that the preview draws the same faces.
 */
public final class WispFace {
    public static final int CALM = 0, CURIOUS = 1, JOY = 2, PROUD = 3, BORED = 4, SLEEP = 5, FRIGHT = 6, ANGER = 7, DREAD = 8, KINDS = 9;

    /** The numbers: upper lid 0..1, lower lid 0..1, slant of the upper lid (+ angry, - sad), bend of a closed eye (+ happy, - asleep), */
    private static final int LID = 0, CHEEK = 1, SLANT = 2, BEND = 3,
    /** size of the eye, of the pupil, height of the brow over the eye and its slant, */
            EYE = 4, PUPIL = 5, BROW = 6, FROWN = 7,
    /** bend of the mouth (+ smile), how open, how wide, */
            SMILE = 8, OPEN = 9, WIDE = 10,
    /** the body: stretched up (+) or sunk (-), tilted, hopping, trembling. */
            TALL = 11, TILT = 12, HOP = 13, SHAKE = 14,
    /** the palms: height of the right and of the left one (-1 at the hip, 1 over the shoulder), brought together before the chest 0..1. */
            RIGHT = 15, LEFT = 16, FORE = 17, N = 18;

    private static final float[][] FACES = {
            //            lid  cheek slant bend  eye   pupil brow  frown smile open wide  tall   tilt  hop   shake right left fore
            /* calm    */ {.06F, 0, 0, 0, 1.00F, .66F, 0, 0, .55F, 0, .13F, 0, 0, 0, 0, -.40F, -.55F, .15F},
            /* curious */ {0, 0, 0, 0, 1.14F, .74F, .55F, -.10F, .25F, .22F, .06F, .08F, .16F, 0, 0, .30F, -.50F, .55F},
            /* joy     */ {.55F, .62F, 0, 1, 1.05F, .70F, .35F, 0, 1.0F, .95F, .20F, .05F, 0, 1, 0, .95F, .95F, .05F},
            /* proud   */ {.16F, .22F, 0, .6F, 1.10F, .80F, .60F, 0, 1.15F, 0, .22F, .16F, -.10F, .15F, 0, -.30F, -.30F, .35F},
            /* bored   */ {.56F, 0, -.10F, -.4F, .98F, .60F, -.05F, -.12F, -.18F, 0, .11F, -.12F, .22F, 0, 0, -.85F, -.85F, .10F},
            /* sleep   */ {1, 0, 0, -1, 1.0F, .6F, 0, 0, .12F, .30F, .05F, -.18F, .14F, 0, 0, -.45F, -.45F, .95F},
            /* fright  */ {0, 0, 0, 0, 1.30F, .36F, .75F, -.45F, -.5F, .80F, .11F, -.10F, 0, 0, 1, .42F, .42F, .85F},
            /* anger   */ {.20F, .10F, .62F, 0, 1.08F, .58F, -.10F, .75F, -.65F, .45F, .19F, .06F, 0, 0, .35F, .15F, -.10F, .55F},
            /* dread   */ {.08F, .08F, -.34F, -.5F, 1.12F, .46F, .45F, -.60F, -.75F, 0, .14F, -.06F, .06F, 0, .55F, .05F, .05F, .90F}};

    private final float[] f;

    private WispFace(float[] f) {
        this.f = f;
    }

    public static WispFace of(int feeling) {
        return new WispFace(FACES[feeling < 0 || feeling >= KINDS ? CALM : feeling].clone());
    }

    /** A face part of the way from this one to the other. */
    public WispFace to(WispFace o, float k) {
        float[] g = new float[N];
        for (int i = 0; i < N; i++) g[i] = f[i] + (o.f[i] - f[i]) * k;
        return new WispFace(g);
    }

    // ------------------------------------------------------------------ the body

    /** Stretch of the whole body upwards; its width answers so that it stays as big. */
    public float tall(float time) {
        // asleep it breathes deep and slow, excited it bounces
        return 1 + f[TALL] + (f[TALL] < -0.14F ? 0.05F * (float) Math.sin(time * 0.07F) : 0) + 0.10F * f[HOP] * (float) Math.sin(time * 0.62F);
    }

    /** How far the tip of the flame leans to the side, in blocks for a flame one block high. */
    public float tilt(float time) {
        return f[TILT] + 0.10F * f[HOP] * (float) Math.sin(time * 0.31F);
    }

    /** Up, in blocks. */
    public float hop(float time) {
        return 0.09F * f[HOP] * Math.abs((float) Math.sin(time * 0.31F));
    }

    /** Sideways trembling, in blocks. */
    public float shake(float time) {
        return 0.008F * f[SHAKE] * (float) Math.sin(time * 2.7F);
    }

    /** Height of a palm, side -1 or 1: -1 at the hip, 1 over the shoulder. Hopping for joy it waves. */
    float hand(int side, float time) {
        return f[side < 0 ? RIGHT : LEFT] + 0.16F * f[HOP] * (float) Math.sin(time * 0.45F + side) + 0.05F * f[SHAKE] * (float) Math.sin(time * 1.9F + side * 2);
    }

    /** How far the palms are brought together before the chest. */
    float fore() {
        return f[FORE];
    }

    /** The same feeling with something in its palms. */
    public WispFace holding() {
        float[] g = f.clone();
        g[RIGHT] = g[LEFT] = -0.10F;
        g[FORE] = 0.80F;
        return new WispFace(g);
    }

    // ------------------------------------------------------------------ the face

    private static final int WHITE = 0xFFF4D6, RIM = 0x7A2A10, DARK = 0x2C110A, MOUTH = 0x5E1A0C, TONGUE = 0xF0785A;

    /**
     * A calm, almost flat shield just before the body, always upright: the flame above may lean, wave and stretch,
     * the face stays even. The stretch of the whole body is taken back here.
     */
    private record Skin(CoreShape.Sink out, float r, float high, float front, float mid, float tall) {
        float[] at(float a, float q, float lift) {
            float x = a - front, y = (q - mid) * 2.5F, wide = (float) Math.sqrt(tall);
            float d = r * (0.03F + lift - 0.35F * x * x - 0.10F * y * y), cos = (float) Math.cos(front), sin = (float) Math.sin(front);
            x *= r * wide;
            return new float[]{cos * d - sin * x, mid * high + y * r / tall, sin * d + cos * x};
        }

        void quad(float[] a, float[] b, float[] c, float[] d, int rgb) {
            out.solid(new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]}, 0, 1, 0, rgb, 1);
        }

        /** A stroke through points {a, q}, thinner at its ends. */
        void stroke(float[][] line, float half, float lift, int rgb) {
            float[] low = null, up = null;
            for (int i = 0; i < line.length; i++) {
                float t = 2F * i / (line.length - 1) - 1, w = half * (float) Math.sqrt(Math.max(0.12F, 1 - t * t * t * t));
                float[] l = at(line[i][0], line[i][1] - w, lift), u = at(line[i][0], line[i][1] + w, lift);
                if (low != null) quad(low, l, u, up, rgb);
                low = l;
                up = u;
            }
        }
    }

    /**
     * Draws the face.
     *
     * @param front the angle its face is turned to
     * @param mid   height of the eyes on the body, in parts of its height
     * @param lookX where the eyes go inside the face, -1..1 along growing angles; lookY -1..1 up
     */
    void draw(CoreShape.Sink out, float r, float high, float time, float front, float mid, float lookX, float lookY) {
        Skin skin = new Skin(out, r, high, front, mid, tall(time));
        float beat = time % 113, open = beat < 5 ? Math.abs(beat - 2.5F) / 2.5F : beat > 101 && beat < 105 ? Math.abs(beat - 103) / 2 : 1;
        float da = 0.185F * f[EYE], dq = 0.120F * f[EYE];
        float lid = 1 - (1 - f[LID]) * open;
        for (int e = -1; e <= 1; e += 2) {
            float a = front + e * 0.38F;
            if (lid + f[CHEEK] > 0.9F) shut(skin, a, mid, da, dq);
            else eye(skin, a, mid, da, dq, e, lid, lookX, lookY);
            if (Math.abs(f[BROW]) + Math.abs(f[FROWN]) > 0.12F) brow(skin, a, mid + dq * (1.28F + 0.45F * f[BROW]), da, dq, e);
        }
        mouth(skin, front + lookX * 0.05F, mid - 0.120F - 0.060F);
    }

    /** A closed eye: an arch when it is happy, a bowl when it sleeps. */
    private void shut(Skin s, float a, float q, float da, float dq) {
        float[][] line = new float[11][];
        for (int i = 0; i < line.length; i++) {
            float u = 2F * i / (line.length - 1) - 1;
            line[i] = new float[]{a + u * da * 0.92F, q + dq * f[BEND] * (0.42F - 0.80F * u * u) - dq * 0.1F};
        }
        s.stroke(line, 0.021F, 1.07F, DARK);
    }

    private void eye(Skin s, float a, float q, float da, float dq, int side, float lid, float lookX, float lookY) {
        patch(s, a, q, da, dq, side, lid, 0, 0, 1.13F, 1.10F, 0.10F, 1.03F, RIM);
        patch(s, a, q, da, dq, side, lid, 0, 0, 1, 1, 0, 1.05F, WHITE);
        float p = f[PUPIL], room = 1 - p * 0.86F;
        float x = lookX * room, y = lookY * room;
        patch(s, a, q, da, dq, side, lid, x, y, p, p * 1.02F, 0, 1.075F, DARK);
        // glints on the same side of both eyes
        patch(s, a, q, da, dq, side, lid, x - p * 0.34F, y + p * 0.40F, p * 0.34F, p * 0.30F, 0, 1.10F, 0xFFFFFF);
        patch(s, a, q, da, dq, side, lid, x + p * 0.36F, y - p * 0.42F, p * 0.17F, p * 0.15F, 0, 1.10F, 0xFFD9A0);
    }

    /** An ellipse inside the eye (all in parts of the eye), cut by the edge of the eye and by both lids; grow lets it stand out a little. */
    private void patch(Skin s, float a, float q, float da, float dq, int side, float lid, float cx, float cy, float rx, float ry, float grow, float lift, int rgb) {
        int n = 14;
        float[] low = null, up = null;
        for (int i = 0; i <= n; i++) {
            float t = 2F * i / n - 1, u = cx + t * rx, h = (float) Math.sqrt(Math.max(0, 1 - t * t)) * ry;
            float edge = grow > 0 ? 9 : (float) Math.sqrt(Math.max(0, 1 - u * u));
            float top = Math.min(1 - 2 * lid - f[SLANT] * (0.5F - 0.5F * u * side) * 1.5F + 0.25F * Math.abs(f[SLANT]) - 0.45F * Math.min(1, lid * 2.5F) * u * u, 1) + grow, bottom = -1 + 2 * f[CHEEK] * (1 - 0.35F * u * u) - grow;
            float y1 = Math.min(cy + h, Math.min(edge, top)), y0 = Math.max(cy - h, Math.max(-edge, bottom));
            if (y1 < y0) y1 = y0 = (y0 + y1) / 2;
            float[] l = s.at(a + u * da, q + y0 * dq, lift), v = s.at(a + u * da, q + y1 * dq, lift);
            if (low != null) s.quad(low, l, v, up, rgb);
            low = l;
            up = v;
        }
    }

    private void brow(Skin s, float a, float q, float da, float dq, int side) {
        float[][] line = new float[7][];
        for (int i = 0; i < line.length; i++) {
            float u = 2F * i / (line.length - 1) - 1;
            // side * u is -1 at the nose
            line[i] = new float[]{a + u * da * 0.85F, q + dq * (f[FROWN] * 0.62F * side * u - 0.16F * u * u)};
        }
        s.stroke(line, 0.017F, 1.09F, RIM);
    }

    private void mouth(Skin s, float a, float q) {
        float w = f[WIDE], bend = f[SMILE] * w * 0.26F, gape = f[OPEN] * 0.062F;
        int n = 12;
        if (gape < 0.006F) {
            float[][] line = new float[n + 1][];
            for (int i = 0; i <= n; i++) {
                float u = 2F * i / n - 1;
                line[i] = new float[]{a + u * w, q + bend * (u * u - 0.4F)};
            }
            s.stroke(line, 0.0135F, 1.06F, MOUTH);
            return;
        }
        // an open mouth: a smile hangs from its upper edge, a cry is round
        float[][][] p = new float[n + 1][3][];
        for (int i = 0; i <= n; i++) {
            float u = 2F * i / n - 1, h = (float) Math.sqrt(Math.max(0, 1 - u * u)), mid = q + bend * (u * u - 0.4F);
            float up = mid + gape * h * (f[SMILE] > 0.6F ? 0.12F : 0.75F), low = mid - gape * h;
            p[i][0] = s.at(a + u * w, low - 0.006F, 1.06F);
            p[i][1] = s.at(a + u * w, up + 0.006F, 1.06F);
        }
        for (int i = 0; i < n; i++) s.quad(p[i][0], p[i + 1][0], p[i + 1][1], p[i][1], MOUTH);
        if (f[SMILE] > 0.6F) for (int i = 3; i < n - 3; i++) {
            float[][] t = new float[4][];
            for (int k = 0; k < 2; k++) {
                float u = 2F * (i + k) / n - 1, h = (float) Math.sqrt(Math.max(0, 1 - 3.6F * u * u)), mid = q + bend * (u * u - 0.4F) - gape * 0.86F;
                t[k] = s.at(a + u * w, mid, 1.085F);
                t[2 + k] = s.at(a + u * w, mid + gape * 0.42F * h, 1.085F);
            }
            s.quad(t[0], t[1], t[3], t[2], TONGUE);
        }
    }
}
