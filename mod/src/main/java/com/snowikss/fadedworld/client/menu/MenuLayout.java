package com.snowikss.fadedworld.client.menu;

/** Where the logo and the five plates stand: a column on the dark left side, so the valley stays open. */
public final class MenuLayout {
    public final int x, w, h = 22, logoX, logoY, logoW, logoH, shade;
    private final int top, step;

    public MenuLayout(int width, int height) {
        w = Math.max(140, Math.min(176, (int) (width * 0.36F)));
        x = Math.max(8, (int) (width * 0.055F));
        logoW = Math.min(width - 16, Math.max(w, Math.min(300, (int) (width * 0.44F))));
        logoH = logoW / 4;
        step = height < 220 ? 23 : 26;
        int all = logoH + 18 + step * 5;
        logoY = Math.max(2, (height - all) * 2 / 5);
        top = logoY + logoH + 18;
        logoX = Math.max(4, x - logoW / 22);
        shade = (int) (width * 0.62F);
    }

    public int y(int i) {
        return top + step * i;
    }
}
