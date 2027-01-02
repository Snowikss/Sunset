package com.snowikss.fadedworld.client.act1;

/** The frames of a conversation, see {@link TalkScreen}. */
public final class TalkPicture extends Drawing {
    public float half = 550, time;

    public TalkPicture(Pen pen) {
        super(pen);
    }

    /** The dark that grows to the right edge, with slow dust in it. */
    public void shade(float x, float k) {
        int n = 24;
        float from = x - 130, step = (half + 4 - from) / n;
        for (int i = 0; i < n; i++) flat(from + i * step, -CY - 2, from + (i + 1) * step, H - CY + 2, 0x0A0713, k * 0.66F * smooth(clamp(i / 9F, 0, 1)));
        for (int i = 0; i < 18; i++) {
            float own = frac(i * 0.618F), life = frac(time * 0.045F * (0.6F + own) + own);
            spot(x - 40 + (half - x + 40) * frac(i * 0.7548F) + 10 * sin(life * 7 + i), H - CY - life * H, 4 + 6 * own, i % 3 == 0 ? AMBER : VIOLET, k * 0.45F * sin(life * 3.1416F));
        }
    }

    public void portrait(float x0, float y0, float x1, float y1, float k) {
        float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
        spot(cx, cy, (x1 - x0) * 0.95F, VIOLET, k * (0.34F + 0.05F * sin(time * 1.3F)));
        panel(x0, y0, x1, y1, k);
        spot(cx, cy, (y1 - y0) * 0.6F, VIOLET, k * 0.4F);
    }

    /** Crosses with lights on the frame, over the portrait. */
    public void crosses(float x0, float y0, float x1, float y1, float k) {
        float cx = (x0 + x1) / 2;
        for (int s = 0; s < 2; s++) {
            float y = s == 0 ? y0 : y1;
            turned(DISC, cx, y, 9, 9, 0.7854F, 0.3F, 0.3F, 0.7F, 0.7F, 0xB5A8D0, k, false);
            turned(DISC, cx, y, 5, 5, 0.7854F, 0.3F, 0.3F, 0.7F, 0.7F, 0x191028, k, false);
            spot(cx, y, 15, AMBER, k * (0.6F + 0.3F * sin(time * 1.9F + s * 2)));
        }
    }

    /** How near one is to the other: a thread that glows as far as it has come. */
    public void thread(float x0, float x1, float y, float part, float k) {
        float end = x0 + (x1 - x0) * clamp(part, 0, 1);
        flat(x0, y - 1, x1, y + 1, 0x5A4C78, k * 0.8F);
        if (end > x0 + 1) {
            flat(x0, y - 1.5F, end, y + 1.5F, 0xF0B0D4, k);
            stroke(x0, y, end, y, 8, 0xE080B8, k * 0.6F);
        }
        spot(end, y, 13, 0xFFC0E0, k * (0.8F + 0.2F * sin(time * 3)));
    }

    /** What has been said; the newest breathes. */
    public void bubble(float x0, float y0, float x1, float y1, boolean mine, float k, boolean fresh) {
        int rim = mine ? 0xC89A58 : 0x8E78BE, body = mine ? 0x2E2119 : 0x1B132B;
        if (fresh) spotWide(x0, y0, x1, y1, mine ? AMBER : VIOLET, k * (0.16F + 0.04F * sin(time * 1.6F)));
        float c = 5;
        for (int n = 0; n < 2; n++) {
            float d = n * 1.6F;
            int rgb = n == 0 ? rim : body;
            float f = n == 0 ? k * 0.9F : k;
            flat(x0 + c, y0 + d, x1 - c, y1 - d, rgb, f);
            flat(x0 + d, y0 + c, x0 + c, y1 - c, rgb, f);
            flat(x1 - c, y0 + c, x1 - d, y1 - c, rgb, f);
        }
        for (int i = 0; i < 4; i++) { // stone corners
            float x = i % 2 == 0 ? x0 + 3.5F : x1 - 3.5F, y = i < 2 ? y0 + 3.5F : y1 - 3.5F;
            flat(x - 2.5F, y - 2.5F, x + 2.5F, y + 2.5F, rim, k);
        }
    }

    private void spotWide(float x0, float y0, float x1, float y1, int rgb, float k) {
        sprite(GLOW, (x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) * 0.72F, (y1 - y0) * 1.1F, 0, rgb, k, true);
    }

    /** The answer under the mouse. */
    public void answer(float x0, float y0, float x1, float y1, float k) {
        int n = 12;
        for (int i = 0; i < n; i++) flat(x0 + (x1 - x0) * i / n, y0, x0 + (x1 - x0) * (i + 1) / n, y1, 0x6E55A8, k * 0.62F * (1 - i / (float) n));
        flat(x0, y0, x0 + 3, y1, AMBER, k);
        spot(x0 + 1, (y0 + y1) / 2, 22, AMBER, k * 0.6F);
        for (int i = 0; i < 5; i++) {
            float life = frac(time * 0.5F + i * 0.618F);
            spot(x0 + (x1 - x0) * 0.6F * life, y0 + (y1 - y0) * frac(i * 0.37F + 0.2F), 4, i % 2 == 0 ? AMBER : LILAC, k * sin(life * 3.1416F) * 0.8F);
        }
    }
}
