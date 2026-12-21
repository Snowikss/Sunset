package com.snowikss.fadedworld.client.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The round body of the Core, built from square "pixels" laid on a sphere: a burning inside, a crust of stone plates that
 * comes apart as the Core wakes up, tongues of flame and a halo. Pure geometry: it knows nothing about Minecraft, so the
 * same code draws the previews in tools/preview.
 */
public final class CoreShape {
    /** Receives quads. Positions are in blocks, relative to the centre of the sphere. */
    public interface Sink {
        /** An opaque quad; {@code glow} 0 = lit by the world, 1 = shines by itself. {@code v} holds 4 points (12 numbers). */
        void solid(float[] v, float nx, float ny, float nz, int rgb, float glow);

        /** An additive quad with a colour strength for each of the 4 corners. */
        void light(float[] v, int rgb, float a0, float a1, float a2, float a3);
    }

    // glow of the Core:                              0      1      2      3      4
    private static final float[] RADIUS =          {0.45F, 0.52F, 0.80F, 1.35F, 2.00F};
    private static final float[] CENTER =          {0.78F, 0.98F, 2.30F, 3.45F, 4.30F};
    private static final float[] HEAT =            {0.00F, 0.34F, 0.58F, 0.80F, 1.00F};
    private static final float[] GAP =             {0.00F, 0.05F, 0.22F, 0.75F, 1.20F};
    private static final float[] PLATE =           {1.00F, 0.95F, 0.80F, 0.42F, 0.00F};
    private static final float[] CORONA =          {0.00F, 0.10F, 0.28F, 0.62F, 1.00F};

    private static final int INNER = 26, CRUST = 14, PLATES = 22;
    private static final float THICK = 0.055F;

    private static final class Cell {
        final float[] dir = new float[12];       // corner directions
        float[] mid;
        float height, shade, edge;
        boolean[] wall = new boolean[4];
    }

    private static final class Plate {
        float[] dir;
        float spin, tilt;
        final List<Cell> cells = new ArrayList<>();
    }

    /** A ball of cells; the slow noise is worked out once per tick and shared by everything drawn with it. */
    private static final class Ball {
        final List<Cell> cells = new ArrayList<>();
        final float[] heat, vein;
        int tick = -1;

        Ball(int n) {
            for (int f = 0; f < 6; f++)
                for (int i = 0; i < n; i++)
                    for (int j = 0; j < n; j++) cells.add(cell(f, i, j, n));
            heat = new float[cells.size()];
            vein = new float[cells.size()];
        }

        void boil(int now) {
            if (now == tick) return;
            tick = now;
            float t = now * 0.012F;
            for (int i = 0; i < heat.length; i++) {
                float x = cells.get(i).mid[0], y = cells.get(i).mid[1], z = cells.get(i).mid[2];
                float n = noise(x * 2.4F + 20, y * 2.4F + t, z * 2.4F - t) * 0.6F + noise(x * 5.5F - t * 2, y * 5.5F, z * 5.5F + 7 + t) * 0.4F;
                heat[i] = (n - 0.5F) * 0.75F;
                vein[i] = 1 - Math.abs(noise(x * 3.2F + t, y * 3.2F + 40, z * 3.2F) - 0.5F) * 2 > 0.88F ? 0.16F : 0;
            }
        }
    }

    private static final Ball BIG = new Ball(INNER), SMALL = new Ball(6);
    private static final List<Plate> CRUST_PLATES = new ArrayList<>();

    static {
        float[][] seeds = new float[PLATES][];
        for (int i = 0; i < PLATES; i++) {
            double y = 1 - (i + 0.5) * 2 / PLATES, a = i * 2.399963 + hash(i, 1, 0) * 0.5;
            y = Math.max(-0.98, Math.min(0.98, y + (hash(i, 2, 0) - 0.5) * 0.14));
            double r = Math.sqrt(1 - y * y);
            seeds[i] = new float[]{(float) (Math.cos(a) * r), (float) y, (float) (Math.sin(a) * r)};
            Plate p = new Plate();
            p.dir = seeds[i];
            p.spin = hash(i, 3, 0) * 2 - 1;
            p.tilt = hash(i, 4, 0) * 2 - 1;
            CRUST_PLATES.add(p);
        }
        for (int f = 0; f < 6; f++)
            for (int i = 0; i < CRUST; i++)
                for (int j = 0; j < CRUST; j++) {
                    Cell c = cell(f, i, j, CRUST);
                    int own = nearest(seeds, c.mid);
                    float n = noise(c.mid[0] * 3.1F, c.mid[1] * 3.1F, c.mid[2] * 3.1F);
                    c.height = Math.round(n * 3) / 3F * 0.045F;
                    c.shade = 0.62F + 0.5F * noise(c.mid[0] * 6F + 9, c.mid[1] * 6F, c.mid[2] * 6F) + (hash(f * 311 + i, j, 5) - 0.5F) * 0.24F;
                    float d0 = -2, d1 = -2;
                    for (float[] s : seeds) {
                        float d = s[0] * c.mid[0] + s[1] * c.mid[1] + s[2] * c.mid[2];
                        if (d > d0) {
                            d1 = d0;
                            d0 = d;
                        } else if (d > d1) d1 = d;
                    }
                    c.edge = d0 - d1;
                    for (int e = 0; e < 4; e++) {
                        // look at the neighbour across this edge
                        int a = e * 3, b = (e + 1) % 4 * 3;
                        float[] q = new float[3];
                        for (int k = 0; k < 3; k++) q[k] = c.dir[a + k] + c.dir[b + k] - c.mid[k];
                        c.wall[e] = nearest(seeds, snap(q, CRUST)) != own;
                    }
                    CRUST_PLATES.get(own).cells.add(c);
                }
    }

    /** Smooth value of a table at a fractional glow. */
    private static float at(float[] t, float g) {
        g = Math.max(0, Math.min(t.length - 1, g));
        int i = Math.min(t.length - 2, (int) g);
        float k = g - i;
        k = k * k * (3 - 2 * k);
        return t[i] + (t[i + 1] - t[i]) * k;
    }

    /** Height of the sphere's centre above the bottom of the block. */
    public static float center(float glow, float time) {
        return at(CENTER, glow) + (float) Math.sin(time * 0.035F) * 0.02F * Math.min(1, glow);
    }

    public static float radius(float glow) {
        return at(RADIUS, glow);
    }

    /**
     * @param glow   0 extinguished stone, 1 smouldering, 2 cracking open, 3 blazing sphere, 4 small sun; fractions are transitions
     * @param rush   0..1, extra pulse while the Core is being ignited
     * @param time   in ticks
     * @param detail false for far away: no flames
     */
    public static void core(Sink out, float glow, float rush, float time, float[] toCamera, boolean detail) {
        float heat = at(HEAT, glow), r = at(RADIUS, glow);
        float beat = (float) Math.pow(Math.max(0, Math.sin(time * 0.055F)), 3);
        float pulse = 1 + 0.018F * Math.min(1, glow) * beat + 0.05F * rush * (float) Math.sin(time * 0.5F);
        float warm = Math.min(1.15F, heat + rush * 0.15F + 0.07F * beat * Math.min(1, glow));
        if (glow > 0.01F) surface(out, r * pulse, warm, time, false, toCamera);
        crust(out, r, glow, heat, beat, rush, time);
        float c = at(CORONA, glow) * (1 + 0.12F * beat) + rush * 0.25F;
        if (c <= 0.01F) return;
        if (detail && glow > 2.05F) flames(out, r * pulse, glow, time, toCamera);
        halo(out, r, c, warm, toCamera, time, glow);
        stem(out, r, glow, time);
    }

    /** Threads of fire between the stone bowl and the sphere once it has risen. */
    private static void stem(Sink out, float r, float glow, float time) {
        float k = Math.max(0, Math.min(1, glow - 1));
        float low = 0.2F - center(glow, time), high = -r * 0.96F;
        if (k <= 0 || high - low < 0.1F) return;
        int segs = 14;
        for (int i = 0; i < 5; i++) {
            float[] prev = null;
            for (int j = 0; j <= segs; j++) {
                float u = j / (float) segs, y = low + (high - low) * u;
                float a = i * 1.2566F + u * 3.2F - time * 0.05F, d = 0.03F + 0.16F * (float) Math.pow(2 * u - 1, 2) * (0.6F + 0.4F * r);
                float x = (float) Math.cos(a) * d, z = (float) Math.sin(a) * d, w = 0.035F + 0.012F * (float) Math.sin(time * 0.3F + j);
                float[] row = {x - w, y, z, x + w, y, z, x, y, z - w, x, y, z + w};
                if (prev != null) {
                    float b = 0.55F * k * (0.7F + 0.3F * (float) Math.sin(time * 0.25F - u * 9 + i));
                    out.light(join(prev, 0, 3, row, 3, 0), 0xFFA040, b, b, b, b);
                    out.light(join(prev, 6, 9, row, 9, 6), 0xFFA040, b, b, b, b);
                }
                prev = row;
            }
        }
    }

    /** The burning inside: every pixel boils on its own. Used by the Core and by its smaller kin. */
    public static void surface(Sink out, float r, float heat, float time, boolean small, float[] cam) {
        Ball ball = small ? SMALL : BIG;
        ball.boil((int) time);
        float sin = (float) Math.sin(time * 0.006F), cos = (float) Math.cos(time * 0.006F);
        float[] v = new float[12];
        for (int i = 0; i < ball.heat.length; i++) {
            Cell c = ball.cells.get(i);
            float mx = c.mid[0] * cos - c.mid[2] * sin, mz = c.mid[0] * sin + c.mid[2] * cos;
            if (mx * cam[0] + c.mid[1] * cam[1] + mz * cam[2] < r * 0.9F) continue;      // the far side
            float k = heat * 0.78F + ball.heat[i] + ball.vein[i] * heat;
            for (int q = 0; q < 12; q += 3) {
                v[q] = (c.dir[q] * cos - c.dir[q + 2] * sin) * r;
                v[q + 1] = c.dir[q + 1] * r;
                v[q + 2] = (c.dir[q] * sin + c.dir[q + 2] * cos) * r;
            }
            out.solid(v, 0, 1, 0, fire(k), 1);
        }
    }

    private static void crust(Sink out, float r, float glow, float heat, float beat, float rush, float time) {
        float size = at(PLATE, glow);
        if (size < 0.03F) return;
        float gap = at(GAP, glow) + (0.03F * r * beat + 0.12F * r * rush * (0.5F + 0.5F * (float) Math.sin(time * 0.35F))) * Math.min(1, glow);
        float free = Math.max(0, Math.min(1, (glow - 1.4F) / 1.4F));      // plates leave their place and orbit
        free = free * free * (3 - 2 * free);
        float[] v = new float[12];
        for (Plate p : CRUST_PLATES) {
            float drift = gap * (1 + p.spin * 0.45F * Math.min(1, glow)) + (float) Math.sin(time * 0.04F + p.tilt * 9) * 0.02F * free;
            float orbit = time * (0.007F + 0.003F * p.spin) * free;
            float cs = (float) Math.cos(orbit), sn = (float) Math.sin(orbit);
            float roll = free * (time * 0.012F * p.spin + p.tilt);
            float rc = (float) Math.cos(roll), rs = (float) Math.sin(roll);
            float flat = 1 - 0.55F * free;
            float px = p.dir[0], py = p.dir[1] * flat, pz = p.dir[2];
            float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
            float base = r * 1.02F, k = 0.45F + 0.55F * r / RADIUS[0];     // the crust gets thicker with size
            float ox = px / pl * (base + drift), oy = py / pl * (base + drift), oz = pz / pl * (base + drift);
            for (Cell c : p.cells) {
                float top = r * 1.05F + (THICK + c.height) * k, bottom = r * 1.02F;
                float[] lo = new float[12];
                for (int q = 0; q < 12; q += 3) {
                    place(c.dir, q, top, p, base, size, rc, rs, ox, oy, oz, cs, sn, v);
                    place(c.dir, q, bottom, p, base, size, rc, rs, ox, oy, oz, cs, sn, lo);
                }
                float[] n = normal(v);
                float hot = Math.max(0, heat * 1.25F - c.edge * 7F) * Math.min(1, glow);
                boolean crack = c.edge < 0.035F && hash((int) (c.mid[0] * 90), (int) (c.mid[1] * 90), (int) (c.mid[2] * 90)) > 0.35F;
                int stone = crack && glow < 0.5F ? shade(0x1B1718, 1) : shade(0x6A605B, c.shade * (0.72F + 7F * c.height));
                out.solid(v.clone(), n[0], n[1], n[2], mix(stone, 0xD8501A, Math.min(0.7F, hot * 0.8F)), Math.min(1, hot * 0.9F));
                // the broken sides, glowing where they face the fire
                for (int e = 0; e < 4; e++) {
                    if (!c.wall[e]) continue;
                    int a = e * 3, b = (e + 1) % 4 * 3;
                    float[] w = {v[a], v[a + 1], v[a + 2], lo[a], lo[a + 1], lo[a + 2], lo[b], lo[b + 1], lo[b + 2], v[b], v[b + 1], v[b + 2]};
                    float[] m = normal(w);
                    out.solid(w, m[0], m[1], m[2], mix(shade(0x3A3230, c.shade), 0xFF7A22, Math.min(0.85F, heat * 1.3F)), Math.min(1, heat * 1.6F));
                }
                if (glow > 0.6F) {        // underside, seen once the plate has lifted off
                    float[] u = {lo[9], lo[10], lo[11], lo[6], lo[7], lo[8], lo[3], lo[4], lo[5], lo[0], lo[1], lo[2]};
                    out.solid(u, -n[0], -n[1], -n[2], mix(shade(0x4A2A20, c.shade), 0xE05A18, Math.min(0.45F, heat * (0.25F + 0.5F * c.shade * c.shade))), Math.min(0.85F, heat * 1.1F));
                }
            }
        }
    }

    private static void place(float[] dir, int q, float len, Plate p, float base, float size, float rc, float rs,
                              float ox, float oy, float oz, float cs, float sn, float[] to) {
        float x = (dir[q] * len - p.dir[0] * base) * size, y = (dir[q + 1] * len - p.dir[1] * base) * size, z = (dir[q + 2] * len - p.dir[2] * base) * size;
        float x1 = x * rc - y * rs, y1 = x * rs + y * rc;
        x = x1 + ox;
        y = y1 + oy;
        z += oz;
        to[q] = x * cs - z * sn;
        to[q + 1] = y;
        to[q + 2] = x * sn + z * cs;
    }

    /** Short tongues of fire on the surface and a few big loops that rise and fall back. */
    private static void flames(Sink out, float r, float glow, float time, float[] cam) {
        float[] view = unit(cam);
        float k = Math.min(1, (glow - 2) / 1.2F);
        int count = 130;
        for (int i = 0; i < count; i++) {
            float life = (time * 0.028F + hash(i, 7, 0)) % 1F;
            int turn = (int) Math.floor(time * 0.028F + hash(i, 7, 0));
            float[] d = randomDir(i, turn);
            float[] s = side(d, hash(i, turn, 9) * 6.28F);
            float grow = (float) Math.sin(life * Math.PI);
            float len = r * (0.08F + 0.20F * hash(i, turn, 11)) * grow * k, w = r * 0.055F * (0.6F + 0.6F * grow);
            // seen from above a tongue is only a flat patch, so it fades there
            float b = 0.75F * grow * Math.max(0, 1 - 1.5F * Math.max(0, d[0] * view[0] + d[1] * view[1] + d[2] * view[2]));
            if (b < 0.02F) continue;
            float lift = life * 0.10F * r;
            float[] v = new float[12];
            for (int a = 0; a < 3; a++) {
                float up = a == 1 ? lift : 0;
                v[a] = d[a] * r * 0.99F - s[a] * w;
                v[3 + a] = d[a] * r * 0.99F + s[a] * w;
                v[6 + a] = d[a] * (r + len) + s[a] * w * 0.35F + up;
                v[9 + a] = d[a] * (r + len) - s[a] * w * 0.35F + up;
            }
            out.light(v, 0xFF9A30, b, b, 0, 0);
        }
        float sun = Math.max(0, Math.min(1, glow - 3));
        if (sun <= 0) return;
        for (int i = 0; i < 6; i++) {
            float phase = time * 0.004F + i / 6F;
            int turn = (int) Math.floor(phase);
            float grow = (float) Math.sin((phase - turn) * Math.PI) * sun;
            float[] d = randomDir(i + 200, turn), s = side(d, hash(i, turn, 13) * 6.28F);
            float[] t = {d[1] * s[2] - d[2] * s[1], d[2] * s[0] - d[0] * s[2], d[0] * s[1] - d[1] * s[0]};
            float span = 0.30F + 0.22F * hash(i, turn, 15), high = r * (0.22F + 0.28F * hash(i, turn, 16)) * grow;
            int segs = 12;
            float[] prev = null;
            for (int j = 0; j <= segs; j++) {
                float u = j / (float) segs, a = (u - 0.5F) * 2 * span, h = r * 0.98F + high * (float) Math.sin(u * Math.PI);
                float c = (float) Math.cos(a), q = (float) Math.sin(a), w = r * 0.032F * (1.3F - (float) Math.sin(u * Math.PI) * 0.6F);
                float[] row = new float[12];
                for (int x = 0; x < 3; x++) {
                    float m = (d[x] * c + s[x] * q) * h, o = (d[x] * c + s[x] * q) * (h + w * 1.6F);
                    row[x] = m - t[x] * w;
                    row[3 + x] = m + t[x] * w;
                    row[6 + x] = m;
                    row[9 + x] = o;
                }
                if (prev != null) {
                    float b = 0.8F * grow;
                    out.light(join(prev, 0, 3, row, 3, 0), 0xFFB347, b, b, b, b);
                    out.light(join(prev, 6, 9, row, 9, 6), 0xFFD98A, b, b, b, b);
                }
                prev = row;
            }
        }
    }

    private static float[] join(float[] p, int a, int b, float[] q, int c, int d) {
        return new float[]{p[a], p[a + 1], p[a + 2], p[b], p[b + 1], p[b + 2], q[c], q[c + 1], q[c + 2], q[d], q[d + 1], q[d + 2]};
    }

    /** A soft halo that always faces the camera, with slow rays when the Core is a sun. */
    static void halo(Sink out, float r, float c, float heat, float[] cam, float time, float glow) {
        float[] f = {cam[0], cam[1], cam[2]};
        float l = (float) Math.sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2]);
        if (l < 1.0E-4F) return;
        for (int i = 0; i < 3; i++) f[i] /= l;
        float[] s = side(f, 0), t = {f[1] * s[2] - f[2] * s[1], f[2] * s[0] - f[0] * s[2], f[0] * s[1] - f[1] * s[0]};
        int color = mixf(0xFF5A18, 0xFFC060, heat), segs = 40;
        float[] rings = {0.80F, 1.12F, 1.45F, 2.1F}, power = {0.55F, 0.42F, 0.15F, 0};
        float reach = 0.75F + 0.35F * c;
        for (int i = 0; i < segs; i++) {
            float a0 = i * 6.2831853F / segs, a1 = (i + 1) * 6.2831853F / segs;
            for (int q = 0; q < 3; q++) {
                float r0 = r * (q == 0 ? rings[q] : 1 + (rings[q] - 1) * reach), r1 = r * (1 + (rings[q + 1] - 1) * reach);
                out.light(disc(s, t, a0, a1, r0, r1), color, power[q] * c, power[q] * c, power[q + 1] * c, power[q + 1] * c);
            }
        }
        float rays = Math.max(0, glow - 2.6F) / 1.4F;
        if (rays <= 0) return;
        for (int i = 0; i < 14; i++) {
            float a = i * 6.2831853F / 14 + time * 0.0025F * (i % 2 == 0 ? 1 : -0.7F) + hash(i, 21, 0) * 0.3F;
            float w = 0.05F + 0.05F * hash(i, 22, 0), far = r * (1.7F + 0.9F * hash(i, 23, 0) + 0.18F * (float) Math.sin(time * 0.03F + i * 2));
            float b = 0.10F * rays;
            out.light(disc(s, t, a - w, a + w, r * 0.95F, far), 0xFFD080, b, b, 0, 0);
        }
    }

    private static float[] disc(float[] s, float[] t, float a0, float a1, float r0, float r1) {
        float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
        float[] v = new float[12];
        for (int k = 0; k < 3; k++) {
            v[k] = (s[k] * c0 + t[k] * s0) * r0;
            v[3 + k] = (s[k] * c1 + t[k] * s1) * r0;
            v[6 + k] = (s[k] * c1 + t[k] * s1) * r1;
            v[9 + k] = (s[k] * c0 + t[k] * s0) * r1;
        }
        return v;
    }

    // ------------------------------------------------------------------ helpers

    private static Cell cell(int face, int i, int j, int n) {
        Cell c = new Cell();
        int[][] o = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int k = 0; k < 4; k++) {
            float[] d = onSphere(face, (i + o[k][0]) * 2F / n - 1, (j + o[k][1]) * 2F / n - 1);
            System.arraycopy(d, 0, c.dir, k * 3, 3);
        }
        c.mid = onSphere(face, (i + 0.5F) * 2 / n - 1, (j + 0.5F) * 2 / n - 1);
        return c;
    }

    /** Cube face to sphere, with angles evened out so that pixels have nearly the same size. Corners go counter-clockwise. */
    private static float[] onSphere(int face, float a, float b) {
        a = (float) Math.tan(a * Math.PI / 4);
        b = (float) Math.tan(b * Math.PI / 4);
        float[] d = switch (face) {
            case 0 -> new float[]{1, a, b};
            case 1 -> new float[]{-1, b, a};
            case 2 -> new float[]{b, 1, a};
            case 3 -> new float[]{a, -1, b};
            case 4 -> new float[]{a, b, 1};
            default -> new float[]{b, a, -1};
        };
        return unit(d);
    }

    /** Centre of the cell that contains a direction. */
    private static float[] snap(float[] q, int n) {
        float ax = Math.abs(q[0]), ay = Math.abs(q[1]), az = Math.abs(q[2]);
        int face;
        float a, b;
        if (ax >= ay && ax >= az) {
            face = q[0] > 0 ? 0 : 1;
            a = (q[0] > 0 ? q[1] : q[2]) / ax;
            b = (q[0] > 0 ? q[2] : q[1]) / ax;
        } else if (ay >= az) {
            face = q[1] > 0 ? 2 : 3;
            a = (q[1] > 0 ? q[2] : q[0]) / ay;
            b = (q[1] > 0 ? q[0] : q[2]) / ay;
        } else {
            face = q[2] > 0 ? 4 : 5;
            a = (q[2] > 0 ? q[0] : q[1]) / az;
            b = (q[2] > 0 ? q[1] : q[0]) / az;
        }
        int i = Math.max(0, Math.min(n - 1, (int) ((Math.atan(a) * 4 / Math.PI + 1) * n / 2)));
        int j = Math.max(0, Math.min(n - 1, (int) ((Math.atan(b) * 4 / Math.PI + 1) * n / 2)));
        return onSphere(face, (i + 0.5F) * 2 / n - 1, (j + 0.5F) * 2 / n - 1);
    }

    private static int nearest(float[][] seeds, float[] d) {
        int best = 0;
        float bd = -9;
        for (int i = 0; i < seeds.length; i++) {
            float k = seeds[i][0] * d[0] + seeds[i][1] * d[1] + seeds[i][2] * d[2];
            if (k > bd) {
                bd = k;
                best = i;
            }
        }
        return best;
    }

    private static float[] unit(float[] d) {
        float l = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        return new float[]{d[0] / l, d[1] / l, d[2] / l};
    }

    private static float[] normal(float[] v) {
        float ax = v[3] - v[0], ay = v[4] - v[1], az = v[5] - v[2], bx = v[9] - v[0], by = v[10] - v[1], bz = v[11] - v[2];
        float[] n = {ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx};
        return n[0] * n[0] + n[1] * n[1] + n[2] * n[2] < 1.0E-12F ? new float[]{0, 1, 0} : unit(n);
    }

    private static float[] randomDir(int i, int turn) {
        double y = hash(i, turn, 31) * 2 - 1, a = hash(i, turn, 32) * Math.PI * 2, r = Math.sqrt(1 - y * y);
        return new float[]{(float) (Math.cos(a) * r), (float) y, (float) (Math.sin(a) * r)};
    }

    /** A unit vector across {@code d}, turned around it by an angle. */
    private static float[] side(float[] d, float angle) {
        float[] a = Math.abs(d[1]) < 0.95F ? unit(new float[]{d[2], 0, -d[0]}) : unit(new float[]{0, -d[2], d[1]});
        float[] b = {d[1] * a[2] - d[2] * a[1], d[2] * a[0] - d[0] * a[2], d[0] * a[1] - d[1] * a[0]};
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        return new float[]{a[0] * c + b[0] * s, a[1] * c + b[1] * s, a[2] * c + b[2] * s};
    }

    /** Fire colours from dead coal (0) to white heat (1). */
    private static final int[] FIRE = {0x1A0A08, 0x4A140A, 0x9A2C0C, 0xDB5410, 0xF98A1E, 0xFFBE46, 0xFFE58C, 0xFFF9DC};

    public static int fire(float k) {
        k = Math.max(0, Math.min(0.999F, k)) * (FIRE.length - 1);
        k = Math.round(k * 3) / 3F;          // a limited palette, like pixel art
        int i = Math.min(FIRE.length - 2, (int) k);
        return mix(FIRE[i], FIRE[i + 1], k - i);
    }

    private static int mixf(int a, int b, float k) {
        return mix(a, b, Math.max(0, Math.min(1, k)));
    }

    public static int mix(int a, int b, float k) {
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        int c = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return r << 16 | g << 8 | c;
    }

    private static int shade(int c, float k) {
        int r = Math.min(255, (int) ((c >> 16 & 255) * k)), g = Math.min(255, (int) ((c >> 8 & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
        return r << 16 | g << 8 | b;
    }

    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536F;
    }

    private static float noise(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        fz = fz * fz * (3 - 2 * fz);
        float o = 0;
        for (int k = 0; k < 8; k++) {
            int a = k & 1, b = k >> 1 & 1, c = k >> 2;
            o += (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz) * hash(ix + a, iy + b, iz + c);
        }
        return o;
    }

    private CoreShape() {}
}
