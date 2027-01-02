package com.snowikss.fadedworld.client.act1;

/** The choice of the act: two windows in rings of stone, a day and a night. Only pictures; see {@link ActsScreen}. */
public final class ActsPicture extends Drawing {
    public static final float X = 152, Y = 6, R = 112;

    public float half = 550, time, seen;
    /** The window under the mouse, -1 = none; the one that is being entered. */
    public int over = -1, into = -1;
    public float mouseX, mouseY, dive;
    private final float[] hover = new float[2];
    private float lookX, lookY;

    public ActsPicture(Pen pen) {
        super(pen);
    }

    public void step(float dt) {
        time += dt;
        seen = Math.min(1, seen + dt * 1.3F);
        if (into >= 0) dive = Math.min(1, dive + dt * 1.25F);
        for (int i = 0; i < 2; i++) hover[i] += ((i == over || i == into ? 1 : 0) - hover[i]) * Math.min(1, dt * 8);
        lookX += (clamp(mouseX / 320, -1, 1) - lookX) * Math.min(1, dt * 6);
        lookY += (clamp(mouseY / 260, -1, 1) - lookY) * Math.min(1, dt * 6);
    }

    /** Middle and size of a window now: x, y, scale. */
    public float[] window(int i) {
        float k = ease(clamp(seen * 1.4F - i * 0.25F, 0, 1)), d = dive * dive * dive, side = i == 0 ? -1 : 1, x = side * X - lookX * 7, y = Y + 40 * (1 - k) + 3 * sin(time * 0.9F + i * 2) - lookY * 5;
        if (into >= 0 && i != into) x += side * 260 * d;
        if (i == into) {
            x = lerp(smooth(dive), x, 0);
            return new float[]{x, y, (1.05F + 7 * d) * k};
        }
        return new float[]{x, y, (0.75F + 0.25F * k) * (1 + 0.06F * hover[i])};
    }

    public float shown(int i) {
        return clamp(seen * 1.4F - i * 0.25F, 0, 1) * (i == into ? 1 : 1 - dive);
    }

    public void draw() {
        flat(-half - 5, -CY - 5, half + 5, H - CY + 5, 0x07050D, 0.42F * seen);
        for (int i = 0; i < 26; i++) { // dust between the day and the night
            float own = frac(i * 0.618F), life = frac(time * 0.05F * (0.6F + own) + own), x = (frac(i * 0.7548F + life * 0.1F) * 2 - 1) * half - lookX * 25 * own;
            spot(x, H - CY - life * H - lookY * 20 * own, 4 + 7 * own, x < 0 ? AMBER : VIOLET, seen * 0.5F * sin(life * 3.1416F));
        }
        for (int i = 0; i < 2; i++) if (i != into) window(i, window(i), shown(i));
        if (into >= 0) window(into, window(into), shown(into));
        if (dive > 0.55F) flat(-half - 5, -CY - 5, half + 5, H - CY + 5, 0x05030A, (dive - 0.55F) / 0.45F);
    }

    private void window(int i, float[] at, float f) {
        float x = at[0], y = at[1], k = at[2], h = hover[i], r = R * k;
        if (f <= 0.01F) return;
        boolean night = i == 1;
        int light = night ? VIOLET : AMBER;
        spot(x, y, r * (1.75F + 0.15F * h), light, f * (0.30F + 0.35F * h));
        sprite(DISC, x + 3 * k, y + 6 * k, r + 5, r + 5, 0, 0x030208, f * 0.6F, false);
        sprite(DISC, x, y, r, r, 0, night ? 0x0B0714 : 0x1A0F0A, f, false);
        // the depth inside turns and comes nearer
        for (int n = 0; n < 2; n++) {
            float life = frac(time * (0.05F + 0.12F * h) + n * 0.5F), zoom = 0.9F + 0.7F * life;
            round(x - lookX * 5 * k, y - lookY * 5 * k, r - 10 * k, time * (night ? 0.14F : -0.14F) + n, zoom, night ? 0xFFFFFF : 0xFFB070, f * (0.5F - 0.5F * cos(life * 6.2832F)));
        }
        if (night) glowAt(x, y, r * 1.05F, light, f * (0.5F + 0.3F * h), false);
        else spot(x, y, r * 0.95F, light, f * (0.45F + 0.25F * h));
        if (night) moon(x, y, k, f, h);
        else sun(x, y, k, f, h);
        ringOf(x, y, r - 11 * k, r + 7 * k, time * (night ? -0.06F : 0.06F) * (1 + 4 * h), mix(0xCFC4E4, night ? 0xE6DCFF : 0xFFE4BC, 0.3F + 0.7F * h), f);
        for (int n = 0; n < 20; n++) { // lights that go round the stone
            float own = frac(n * 0.4711F), dir = n % 2 == 0 ? 1 : -1, an = n * 2.39996F + time * dir * (0.15F + 0.25F * own) * (1 + h), far = r + (4 + 16 * own) * k;
            spot(x + cos(an) * far, y + sin(an) * far, (5 + 4 * own) * k, n % 3 == 0 ? WHITE : light, f * (0.35F + 0.65F * h) * (0.5F + 0.5F * sin(time * 2 + n)));
        }
    }

    /** A round piece of the tunnel. */
    private void round(float x, float y, float r, float an, float zoom, int rgb, float k) {
        int n = 32;
        for (int i = 0; i < n; i++) {
            float a0 = i * 6.28319F / n, a1 = (i + 1) * 6.28319F / n, u = 0.36F / zoom;
            set(x, y, x + cos(a0) * r, y + sin(a0) * r, x + cos(a1) * r, y + sin(a1) * r, x, y, 0.5F, 0.5F, 0.5F + cos(a0 + an) * u, 0.5F + sin(a0 + an) * u, 0.5F + cos(a1 + an) * u, 0.5F + sin(a1 + an) * u, 0.5F, 0.5F);
            pen.quad(TUNNEL, q, w, tone(rgb, k), false);
        }
    }

    private void sun(float x, float y, float k, float f, float h) {
        float r = 27 * k * (1 + 0.03F * sin(time * 1.7F));
        for (int i = 0; i < 12; i++) {
            float an = i * 0.5236F + time * 0.12F, r0 = r + 8 * k, r1 = r0 + (i % 2 == 0 ? 15 : 9) * k * (1 + 0.25F * h + 0.12F * sin(time * 2.3F + i * 1.9F));
            stroke(x + cos(an) * r0, y + sin(an) * r0, x + cos(an) * r1, y + sin(an) * r1, 4 * k, 0xFFD890, f, 0.25F);
        }
        spot(x, y, r * 2.6F, 0xFFA040, f * (0.7F + 0.3F * h));
        sprite(DISC, x, y, r, r, 0, 0xFFC76A, f, false);
        sprite(DISC, x - 2 * k, y - 3 * k, r * 0.78F, r * 0.78F, 0, 0xFFE3A4, f, false);
        spot(x, y, r * 1.2F, 0xFFF2D0, f * 0.5F);
        for (int i = 0; i < 9; i++) {
            float life = frac(time * 0.3F + i * 0.618F), an = i * 2.4F + life;
            spot(x + cos(an) * (r + 40 * k * life), y + sin(an) * (r + 40 * k * life), 5 * k, AMBER, f * (1 - life));
        }
    }

    private void moon(float x, float y, float k, float f, float h) {
        float r = 38 * k, lean = -0.42F + 0.03F * sin(time * 0.8F), c = cos(lean), l = sin(lean);
        glowAt(x, y, r * 2, LILAC, f * (0.5F + 0.3F * h), false);
        int n = 30; // a crescent of quads, so that the depth is seen through its bite
        for (int i = 0; i < n; i++) {
            float v0 = (i / (float) n - 0.5F) * 3.1416F, v1 = ((i + 1) / (float) n - 0.5F) * 3.1416F;
            for (int half = 0; half < 2; half++) { // the lit rim and the body
                float in = half == 0 ? 0.22F : 0.86F, out = half == 0 ? 0.86F : 1;
                float[] px = {-cos(v0) * r * out, -cos(v1) * r * out, -cos(v1) * r * in, -cos(v0) * r * in}, py = {sin(v0) * r, sin(v1) * r, sin(v1) * r, sin(v0) * r};
                set(0, 0, 0, 0, 0, 0, 0, 0, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F);
                for (int e = 0; e < 4; e++) {
                    q[e * 2] = x + 8 * k + px[e] * c - py[e] * l;
                    q[e * 2 + 1] = y + px[e] * l + py[e] * c;
                }
                pen.quad(DISC, q, w, tone(half == 0 ? mix(0xB6A6DE, 0xE6DCFF, h) : 0xF4EEFF, f), false);
            }
        }
        for (int i = 0; i < 12; i++) { // dust falls into the bite
            float life = frac(time * 0.22F + i * 0.618F), an = i * 1.7321F + life * 1.5F, far = (1 - life) * 52 * k;
            spot(x + 9 * k + cos(an) * far, y + sin(an) * far, 4.5F * k, i % 3 == 0 ? WHITE : VIOLET, f * sin(life * 3.1416F));
        }
    }
}
