package com.snowikss.fadedworld.client.act1;

/** What is seen while one sneaks: the eye above, the bag, the skills, the strength of the shadow, the way. Only pictures; the words are laid on by {@link StealthHud}. */
public final class HudPicture extends Drawing {
    public static final float TOP = -CY, FLOOR = H - CY, EYE = TOP + 50, SKILL = FLOOR - 36, BAR = FLOOR - 88, BAG = FLOOR - 44, CARD = 304;
    private static final int ALARM = 0xFF5A3C;

    public float half = 550;
    /** 0 calm, 1 noticed, 2 alarm, 3 they search. */
    public int mood;
    public float notice, toward = Float.NaN, budget = 1, full;
    public boolean inside, eats, packed;
    /** For each skill: -1 = not learnt, 0 = ready, else how much of the rest is still ahead, 0..1. */
    public float[] rest = {};
    /** The card of the task: its left upper corner, the way to go in radians (0 = up), and how far the work is. */
    public float cardX, cardY, way, part;
    public boolean raid, card = true;
    /** The note at the upper right. */
    public float noteX, noteY, noteBottom, noteSeen, noteFlash;
    public int noteTint = VIOLET;
    public float time;
    private float awake, open, eyeSeen, barSeen, hop = 1, turn, shown, heat;
    private final float[] ready = new float[8];

    public HudPicture(Pen pen) {
        super(pen);
    }

    public void step(float dt) {
        time += dt;
        awake += ((mood == 2 ? 1 : 0) - awake) * Math.min(1, dt * 3);
        float k = Math.min(1, dt * 8);
        open += (clamp(mood == 2 ? 1 : notice, 0, 1) - open) * k;
        eyeSeen += ((inside || mood != 0 || notice > 0.04F ? 1 : 0) - eyeSeen) * Math.min(1, dt * 5);
        barSeen += ((inside || budget < 0.985F ? 1 : 0) - barSeen) * Math.min(1, dt * 5);
        heat += ((eats ? 1 : 0) - heat) * k;
        shown += (part - shown) * Math.min(1, dt * 4);
        hop = Math.min(1, hop + dt * 2.2F);
        turn += (float) Math.IEEEremainder(way - turn, Math.PI * 2) * Math.min(1, dt * 12);
        for (int i = 0; i < rest.length && i < ready.length; i++) ready[i] = rest[i] == 0 ? Math.min(1, ready[i] + dt * 1.6F) : 0;
    }

    /** Something has fallen into the bag. */
    public void fill() {
        hop = 0;
    }

    public float alarm() {
        return awake;
    }

    public float eyeSeen() {
        return eyeSeen;
    }

    public float barSeen() {
        return barSeen;
    }

    public static float skillX(int i, int n) {
        return (i - (n - 1) / 2F) * 62;
    }

    public void draw() {
        flat(-2000, 0, -1999, 1, 0, 1); // the game takes up its mixing with the first stroke
        edges();
        if (eyeSeen > 0.02F) eye(eyeSeen);
        if (open > 0.03F && !Float.isNaN(toward)) pointer();
        bag();
        int n = 0, at = 0;
        for (float r : rest) if (r >= 0) n++;
        for (int i = 0; i < rest.length; i++) if (rest[i] >= 0) skill(i, skillX(at++, n));
        if (barSeen > 0.02F) bar(barSeen);
        if (card) card();
        if (noteSeen > 0.01F) note();
    }

    /** The light bites at the edges of the sight; an alarm beats in them. */
    private void edges() {
        float light = heat * (0.16F + 0.5F * (1 - budget)) * (0.9F + 0.1F * sin(time * 5)), alarm = mood == 2 ? 0.30F + 0.10F * sin(time * 5) : 0;
        for (int p = 0; p < 2; p++) {
            float k = p == 0 ? light : alarm;
            if (k < 0.01F) continue;
            int rgb = p == 0 ? 0xFFC568 : 0xC8281C;
            for (int i = 0; i < 9; i++) for (int s = -1; s <= 1; s += 2) { // soft clouds along the upper and the lower edge, and at the sides
                float x = (i - 4) / 4F * half, sway = 16 * sin(time * 0.9F + i * 1.7F + s);
                spotSoft(x, s < 0 ? TOP - 50 + sway : FLOOR + 50 + sway, 190, rgb, k * 1.5F);
                if (i < 5) spotSoft(s * (half + 50 + sway), TOP + i * H / 4F, 190, rgb, k * 1.5F);
            }
        }
    }

    private void spotSoft(float x, float y, float r, int rgb, float k) {
        glowAt(x, y, r, rgb, k, false);
    }

    /** The eye of the circle: shut while nobody looks; its rays light one after another as somebody notices. */
    private void eye(float k) {
        int tint = mood == 2 ? ALARM : mood == 1 || notice > 0.04F ? AMBER : VIOLET;
        float[] s = THING[4];
        float beat = mood == 2 ? 0.06F * sin(time * 9) : 0, size = (0.60F + beat) * (0.7F + 0.3F * k), y = EYE + 3 * sin(time * 1.2F) - 30 * (1 - k), o = Math.max(0.10F, open), hw = s[2] / 2 * size, hh = s[3] / 2 * size;
        float u = 204 / 612F, v = 172 / 344F, du = s[4] / 612, dv = s[5] / 344;
        sprite(GLOW, 0, y, 74, 46, 0, 0x06030C, 0.75F * k, false);
        glowAt(0, y, 90, tint, k * (0.18F + 0.5F * open), false);
        // the eye itself is the middle half of the picture, the rays are around it
        turned(THINGS, 0, y, hw, hh * 0.56F * o, 0, u, v + dv * 0.22F, u + du, v + dv * 0.78F, mood == 2 ? 0xFFB0A0 : WHITE, k, false);
        if (mood == 2) turned(THINGS, 0, y, hw, hh * 0.56F * o, 0, u, v + dv * 0.22F, u + du, v + dv * 0.78F, ALARM, k * 0.6F, true);
        if (o > 0.15F) spot(1, y, 24 * size * (0.6F + 0.4F * o), tint, k * o);
        for (int i = 0; i < 10; i++) {
            float an = -1.5708F + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.62832F, lit = clamp(open * 10 - i, 0, 1), flick = mood == 2 ? 0.75F + 0.25F * sin(time * 12 + i) : 1;
            float r0 = 34, r1 = r0 + 7 + 5 * lit, ex = 1.12F, ey = 0.82F;
            stroke(cos(an) * r0 * ex, y + sin(an) * r0 * ey, cos(an) * r1 * ex, y + sin(an) * r1 * ey, 3.4F, lit > 0 ? tint : 0x6A5C86, k * (0.35F + 0.65F * lit * flick));
            if (lit > 0.5F) spot(cos(an) * (r1 - 3) * ex, y + sin(an) * (r1 - 3) * ey, 10, tint, k * lit * 0.6F * flick);
        }
    }

    /** An arc of light round the middle of the sight, on the side of the one who notices. */
    private void pointer() {
        int tint = mood == 2 ? ALARM : AMBER;
        float k = clamp(open * 1.5F, 0.3F, 1), wide = 0.16F + 0.26F * open;
        for (int i = -10; i < 10; i++) {
            float a0 = toward - 1.5708F + i * wide / 10, a1 = toward - 1.5708F + (i + 1) * wide / 10, f = 1 - Math.abs(i + 0.5F) / 10, r = 62 + 2 * sin(time * 4);
            stroke(cos(a0) * r, 17 + sin(a0) * r, cos(a1) * r, 17 + sin(a1) * r, 2 + 4 * f, tint, k * (0.25F + 0.75F * f));
        }
        spot(cos(toward - 1.5708F) * 70, 17 + sin(toward - 1.5708F) * 70, 13, tint, k);
    }

    private void bag() {
        float[] s = THING[5];
        float up = sin(hop * 3.1416F) * 13 * (1 - hop), wide = 1 + 0.16F * sin(hop * 9.4F) * (1 - hop), size = 0.62F, x = -half + 48, y = BAG - up, v = 172 / 344F, u = 408 / 612F;
        sprite(GLOW, x, BAG + 24, 50, 18, 0, 0x04020A, 0.7F, false);
        spot(x, y, 50, packed ? AMBER : VIOLET, 0.16F + 0.12F * full + 0.5F * (1 - hop));
        turned(THINGS, x, y, s[2] / 2 * size * wide, s[3] / 2 * size / wide, 0, u, v, u + s[4] / 612, v + s[5] / 344, WHITE, 1, false);
        if (full > 0) {
            spot(x + 5, y - 23, 8 + 14 * full, AMBER, 0.35F + 0.5F * full);
            for (int i = 0; i < 6; i++) {
                float life = frac(time * 0.35F + i * 0.618F);
                spot(x + 5 + 14 * sin(i * 2.4F) * life, y - 23 - 24 * life, 4, i % 2 == 0 ? AMBER : LILAC, (1 - life) * full);
            }
        }
        if (hop < 1) for (int i = 0; i < 12; i++) {
            float an = i * 0.5236F, r = 20 + 34 * hop;
            spot(x + cos(an) * r, y + sin(an) * r * 0.8F, 6, i % 2 == 0 ? AMBER : LILAC, 1 - hop);
        }
    }

    private void skill(int i, float x) {
        boolean on = rest[i] == 0;
        float y = SKILL, flash = on ? 1 - ready[i] : 0, r = 22 * (1 + 0.16F * flash), k = on ? 1 : 0.9F;
        sprite(DISC, x + 1.5F, y + 3, r + 2, r + 2, 0, 0x04020A, 0.55F, false);
        if (on) spot(x, y, r + 20, VIOLET, 0.28F + 0.05F * sin(time * 1.6F + i) + 0.7F * flash);
        sprite(DISC, x, y, r, r, 0, 0x100A1C, k, false);
        sprite(DISC, x, y, r - 5, r - 5, 0, on ? 0x2A1E44 : 0x15101F, k, false);
        turned(ICONS, x, y, 14, 14, 0, i * 0.2F, 0, i * 0.2F + 0.2F, 1, on ? WHITE : 0x5A5070, 1, false);
        ringOf(x, y, r - 5, r + 2, time * (on ? 0.25F : 0.05F) * (i % 2 == 0 ? 1 : -1), on ? 0xE2D8F4 : 0x6E6484, 1);
        if (!on) { // the rim fills again
            float done = 1 - rest[i];
            int n = Math.round(48 * done);
            for (int j = 0; j < n; j++) {
                float a0 = -1.5708F + j * 0.1309F;
                stroke(x + cos(a0) * (r - 1.5F), y + sin(a0) * (r - 1.5F), x + cos(a0 + 0.14F) * (r - 1.5F), y + sin(a0 + 0.14F) * (r - 1.5F), 2.6F, LILAC, 0.9F);
            }
            float a0 = -1.5708F + n * 0.1309F;
            spot(x + cos(a0) * (r - 1.5F), y + sin(a0) * (r - 1.5F), 9, WHITE, 0.9F);
        } else if (flash > 0) for (int j = 0; j < 14; j++) {
            float an = j * 0.4488F, far = r + 26 * ready[i];
            spot(x + cos(an) * far, y + sin(an) * far, 7, LILAC, flash);
        }
    }

    /** How long the shadow still holds in the light: a violet stream that the light turns to gold and burns away. */
    private void bar(float k) {
        float hw = 104, h = 9, x0 = -hw, end = x0 + 2 * hw * clamp(budget, 0, 1), y = BAR;
        boolean low = budget < 0.25F;
        int rgb = low ? ALARM : mix(0x8A62E0, 0xE08A30, heat);
        float beat = low ? 0.75F + 0.25F * sin(time * 9) : 1;
        sprite(GLOW, 0, y, hw * 1.25F, 30, 0, 0x04020A, 0.75F * k, false);
        pill(x0 - 3, y, hw + 3, h + 3, 0x8F82A8, k);
        pill(x0 - 1.5F, y, hw + 1.5F, h + 1.5F, 0x0E0918, k);
        if (budget > 0.01F) {
            pill2(x0, end, y, h, mix(0, rgb, 0.72F), k * beat);
            for (int i = 0; i < 9; i++) { // it flows
                float life = frac(time * 0.22F + i / 9F), x = x0 + (end - x0) * life;
                sprite(GLOW, x, y + 2 * sin(time * 2 + i * 2), 26, 7, 0, mix(rgb, WHITE, 0.35F), k * 0.5F * sin(life * 3.1416F), true);
            }
            spot(end - 2, y, 20, mix(rgb, WHITE, 0.4F), k * (0.55F + 0.3F * heat) * beat);
            if (heat > 0.05F) for (int i = 0; i < 9; i++) {
                float life = frac(time * 0.9F + i * 0.618F);
                spot(end + 14 * life * sin(i * 2.4F), y - 30 * life, 5, i % 2 == 0 ? AMBER : 0xFF8A40, heat * k * (1 - life));
            }
        }
        for (int s = -1; s <= 1; s += 2) { // stone caps
            turned(DISC, s * (hw + 5), y, 7, 7, 0.7854F, 0.3F, 0.3F, 0.7F, 0.7F, 0xB5A8D0, k, false);
            turned(DISC, s * (hw + 5), y, 4, 4, 0.7854F, 0.3F, 0.3F, 0.7F, 0.7F, 0x191028, k, false);
            spot(s * (hw + 5), y, 9, rgb, k * 0.8F);
        }
    }

    private void pill(float x0, float y, float x1, float h, int rgb, float k) {
        flat(x0 + h * 0.5F, y - h, x1 - h * 0.5F, y + h, rgb, k);
        flat(x0, y - h * 0.55F, x0 + h * 0.5F, y + h * 0.55F, rgb, k);
        flat(x1 - h * 0.5F, y - h * 0.55F, x1, y + h * 0.55F, rgb, k);
    }

    private void pill2(float x0, float x1, float y, float h, int rgb, float k) {
        flat(x0, y - h, x1, y + h, rgb, k);
        flat(x0, y - h, x1, y - h * 0.45F, mix(rgb, WHITE, 0.22F), k);
    }

    /** Where to go: a needle of light in a stone ring, and the line of the work. */
    private void card() {
        float x0 = cardX, y0 = cardY, x1 = half - 14, y1 = FLOOR - 14, cx = x0 + 40, cy = (y0 + y1) / 2 - 9;
        panel(x0, y0, x1, y1, 1);
        sprite(DISC, cx, cy, 24, 24, 0, 0x0D0818, 1, false);
        spot(cx, cy, 34, VIOLET, 0.35F);
        ringOf(cx, cy, 19, 26, -turn * 0.25F + time * 0.05F, 0xE2D8F4, 1);
        float s = sin(turn), c = -cos(turn), push = 1.5F * sin(time * 3);
        // the needle: its point and its tail
        for (int side = -1; side <= 1; side += 2) {
            float nx = -c * 6.5F * side, ny = s * 6.5F * side;
            set(cx + s * (16 + push), cy + c * (16 + push), cx + nx - s * 5, cy + ny - c * 5, cx - s * 1, cy - c * 1, cx + s * (16 + push), cy + c * (16 + push), 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F);
            pen.quad(DISC, q, w, tone(side < 0 ? 0xFFD78A : 0xC98A3C, 1), false);
        }
        stroke(cx - s * 3, cy - c * 3, cx - s * 14, cy - c * 14, 2.4F, VIOLET, 0.9F);
        spot(cx + s * 13, cy + c * 13, 13, AMBER, 0.75F);
        float l0 = x0 + 76, l1 = x1 - 18, y = y1 - 15, end = l0 + (l1 - l0) * clamp(shown, 0, 1);
        flat(l0, y - 1.5F, l1, y + 1.5F, 0x4A3E62, 0.8F);
        int tint = raid ? AMBER : VIOLET;
        if (end > l0 + 1) {
            flat(l0, y - 1.5F, end, y + 1.5F, tint, 1);
            stroke(l0, y, end, y, 7, tint, 0.55F);
            spot(end, y, 11, mix(tint, WHITE, 0.4F), 0.9F);
            float run = frac(time * 0.3F);
            spot(l0 + (end - l0) * run, y, 9, WHITE, 0.6F * sin(run * 3.1416F));
        }
    }

    private void note() {
        float k = clamp(noteSeen, 0, 1), cy = (noteY + noteBottom) / 2, x = noteX + 30;
        panel(noteX, noteY, half - 14, noteBottom, k);
        if (noteFlash > 0) for (int i = 0; i < 5; i++) spot(noteX + (half - 14 - noteX) * (i + 0.5F) / 5, cy, 60, noteTint, 0.35F * noteFlash * k);
        // a small moon
        spot(x, cy, 30, noteTint, k * (0.45F + 0.1F * sin(time * 2)));
        sprite(DISC, x, cy, 11, 11, 0, noteTint, k, false);
        sprite(DISC, x + 5, cy - 3, 9.5F, 9.5F, 0, 0x181026, k, false);
        for (int i = 0; i < 5; i++) {
            float an = time * 0.7F + i * 1.2566F;
            spot(x + cos(an) * 17, cy + sin(an) * 17, 5, i % 2 == 0 ? noteTint : LILAC, k * (0.5F + 0.4F * sin(time * 2 + i)));
        }
    }
}
