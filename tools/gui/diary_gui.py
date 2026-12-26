"""The open book of quests: textures/gui/diary.png (1200x900, three pixels for one of the screen).

0,0 1200x636: the book, leather with brass, two scorched pages. Below it, all in screen units times three:
y 213: ribbon of the open tab (92x28), x 96 the ribbon of a closed one, x 192 a wax seal (24x24),
x 220 a divider (150x9), x 220 y 224 a plate for a button (96x16) and x 220 y 242 the same under the pointer.
The numbers must match client/QuestScreen. Run: python3 tools/gui/diary_gui.py
"""
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), "../../mod/src/main/resources/assets/fadedworld/textures/gui/diary.png")
S, W, H = 3, 400, 212
RND = np.random.default_rng(7)


def noise(w, h, cell, octaves=4):
    out, amp, total = np.zeros((h, w), np.float32), 1.0, 0.0
    for _ in range(octaves):
        small = RND.random((h // cell + 3, w // cell + 3)).astype(np.float32)
        big = np.asarray(Image.fromarray(small).resize(((w // cell + 3) * cell, (h // cell + 3) * cell), Image.BICUBIC))
        out += amp * big[:h, :w]
        total += amp
        amp *= 0.55
        cell = max(2, cell // 2)
    return out / total


def ramp(t, stops):
    t = np.clip(t, 0, 1)
    return np.stack([np.interp(t, [s[0] for s in stops], [s[1][i] for s in stops]) for i in range(3)], -1)


def mask(w, h, box, r):
    im = Image.new("L", (w, h))
    ImageDraw.Draw(im).rounded_rectangle([box[0], box[1], box[2] - 1, box[3] - 1], r, fill=255)
    return np.asarray(im, np.float32) / 255


def over(base, rgb, a):
    a = np.clip(a, 0, 1)
    base[..., :3] = base[..., :3] * (1 - a[..., None]) + rgb * a[..., None]
    base[..., 3] = base[..., 3] + (1 - base[..., 3]) * a


def blur(a, r):
    return np.asarray(Image.fromarray((np.clip(a, 0, 1) * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(r)), np.float32) / 255


def frame(base, m, inner, light=1.0):
    """A bevelled brass line between two masks."""
    line = np.clip(m - inner, 0, 1)
    up = blur(m, 2)
    gy, gx = np.gradient(up)
    lit = np.clip(0.5 + (gx + gy) * 7, 0, 1) * light       # light from the upper left
    over(base, ramp(lit, [(0, (52, 32, 16)), (.45, (128, 86, 40)), (.8, (206, 156, 82)), (1, (255, 226, 160))]), line)


def dome(base, cx, cy, r):
    y, x = np.mgrid[0:base.shape[0], 0:base.shape[1]]
    dx, dy = (x - cx) / r, (y - cy) / r
    d = np.hypot(dx, dy)
    k = np.clip(1 - np.hypot(dx + .35, dy + .4) / 1.4, 0, 1)
    over(base, np.zeros(3), np.clip((1.25 - d) * 3, 0, .6))
    over(base, ramp(k, [(0, (48, 28, 12)), (.4, (140, 92, 42)), (.75, (220, 168, 88)), (1, (255, 240, 200))]), np.clip((1 - d) * r / 1.5, 0, 1))


def book():
    w, h = W * S, H * S
    a = np.zeros((h, w, 4), np.float32)
    cover = mask(w, h, (0, 0, w, h), 18)
    grain = noise(w, h, 24, 5)
    over(a, ramp(grain, [(.25, (30, 17, 15)), (.6, (58, 33, 26)), (.85, (82, 48, 34))]), cover)
    frame(a, mask(w, h, (5, 5, w - 5, h - 5), 15), mask(w, h, (10, 10, w - 10, h - 10), 12))
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    for side in (0, 1):
        x0, x1 = (24, 594) if side == 0 else (606, w - 24)
        y0, y1 = 21, h - 21
        # the pages underneath, each a little further out
        for k in range(4, 0, -1):
            o = k * 3
            m = mask(w, h, (x0 - (o if side == 0 else 0), y0 - 2 + k, x1 + (o if side else 0), y1 + k * 2), 5)
            over(a, np.array((30, 20, 14)), blur(m, 2) * .5)
            over(a, np.array((150 - 13 * k, 126 - 13 * k, 92 - 11 * k)), m)
        n, fine, big = noise(w, h, 40, 5), noise(w, h, 5, 2), noise(w, h, 150, 3)
        m = mask(w, h, (x0, y0, x1, y1), 5)
        out = np.minimum(np.minimum(x - x0 if side == 0 else x1 - x, 999), np.minimum(y - y0, y1 - y))
        inner = x1 - x if side == 0 else x - x0
        paper = ramp(.55 * n + .25 * fine + .35 * big, [(.3, (160, 134, 96)), (.55, (190, 165, 124)), (.8, (211, 189, 148))])
        paper *= (1 - .55 * np.exp(-inner / 26) - .10 * np.exp(-inner / 120))[..., None]        # into the fold
        paper *= (1 + .05 * np.exp(-((inner - 90) / 60) ** 2))[..., None]
        burn = out + (n - .5) * 46 + (big - .5) * 50                    # ragged, like a page out of a fire
        paper *= (1 - .55 * np.exp(-np.clip(burn, 0, None) / 17))[..., None]
        over(a, np.zeros(3), blur(m, 5) * .55)
        over(a, paper, m)
        char = m * np.clip((5 - burn) / 5, 0, 1)
        over(a, np.array((26, 15, 12)), char * .93)
        ember = m * np.exp(-((burn - 3) / 2.6) ** 2) * np.clip((big - .47) * 7, 0, 1)
        over(a, np.array((255, 120, 34)), blur(ember, 5) * .55)
        over(a, ramp(fine, [(.3, (226, 84, 20)), (.8, (255, 206, 110))]), ember * .95)
    fold = np.exp(-((x - w / 2) / 7) ** 2) * mask(w, h, (0, 15, w, h - 15), 3)
    over(a, np.array((20, 11, 9)), fold * .9)
    for cx in (17, w - 17):
        for cy in (17, h - 17):
            dome(a, cx, cy, 13)
    return a


def ribbon(on):
    w, h = 92 * S, 28 * S
    a = np.zeros((h, w, 4), np.float32)
    m, inner = mask(w, h, (3, 3, w - 3, h + 30), 12), mask(w, h, (7, 7, w - 7, h + 30), 9)
    y = np.mgrid[0:h, 0:w][0]
    weave = .55 + .3 * noise(w, h, 18, 3)
    c = [(.4, (74, 24, 20)), (.75, (138, 48, 32)), (1, (170, 70, 42))] if on else [(.4, (32, 20, 22)), (.75, (56, 36, 36)), (1, (72, 48, 44))]
    over(a, ramp(weave * (1 - .35 * y / h) + .1, c), m)
    frame(a, m, inner, 1 if on else .55)
    return a


def seal():
    n = 24 * S
    a = np.zeros((n, n, 4), np.float32)
    y, x = np.mgrid[0:n, 0:n]
    dx, dy = (x - n / 2 + .5) / (n / 2), (y - n / 2 + .5) / (n / 2)
    ang, d = np.arctan2(dy, dx), np.hypot(dx, dy)
    edge = .84 + .045 * np.sin(ang * 5 + 1) + .035 * np.sin(ang * 9)
    over(a, np.zeros(3), np.clip((edge + .12 - np.hypot(dx - .05, dy - .07)) * 6, 0, .45))
    hgt = np.clip((edge - d) * 5, 0, 1) - .5 * np.clip((.60 - d) * 12, 0, 1)
    star = np.abs(dx) ** .6 + np.abs(dy) ** .6
    hgt = hgt + .55 * np.clip((.62 - star) * 9, 0, 1)
    hgt = blur(hgt / 1.2, 1.6)
    gy, gx = np.gradient(hgt)
    lit = np.clip(.45 + (gx + gy) * 3.2, 0, 1)
    over(a, ramp(lit, [(0, (70, 10, 10)), (.45, (160, 34, 24)), (.8, (222, 88, 56)), (1, (255, 190, 150))]), np.clip((edge - d) * n / 3, 0, 1))
    return a


def divider():
    w, h = 150 * S, 9 * S
    a = np.zeros((h, w, 4), np.float32)
    y, x = np.mgrid[0:h, 0:w]
    k = np.abs(x - w / 2 + .5) / (w / 2)
    ink = np.array((96, 62, 34))
    over(a, ink, (np.abs(y - h / 2 + .5) < 1.6 * (1 - k)) * np.clip((1 - k) * 2.5, 0, .9))
    d = np.abs(x - w / 2 + .5) + np.abs(y - h / 2 + .5)
    over(a, np.array((190, 165, 124)), (d < 16).astype(np.float32))
    over(a, np.array((150, 56, 30)), (d < 11).astype(np.float32))
    for s in (-1, 1):
        d = np.abs(x - w / 2 + .5 - s * 24) + np.abs(y - h / 2 + .5)
        over(a, ink, (d < 5).astype(np.float32))
    return a


def plate(over_it):
    w, h = 96 * S, 16 * S
    a = np.zeros((h, w, 4), np.float32)
    m, inner = mask(w, h, (0, 0, w, h), 9), mask(w, h, (4, 4, w - 4, h - 4), 6)
    y = np.mgrid[0:h, 0:w][0] / h
    lo, hi = ((112, 40, 26), (168, 70, 40)) if over_it else ((70, 34, 26), (104, 52, 36))
    over(a, ramp(1 - y + .15 * (noise(w, h, 12, 3) - .5), [(0, lo), (1, hi)]), m)
    frame(a, m, inner)
    return a


def main():
    sheet = np.zeros((900, 1200, 4), np.float32)

    def put(p, x, y):
        sheet[y * S:y * S + p.shape[0], x * S:x * S + p.shape[1]] = p
    put(book(), 0, 0)
    put(ribbon(True), 0, 213)
    put(ribbon(False), 96, 213)
    put(seal(), 192, 213)
    put(divider(), 220, 213)
    put(plate(False), 220, 224)
    put(plate(True), 220, 242)
    sheet[..., 3] *= 255
    im = Image.fromarray(np.clip(sheet, 0, 255).astype("uint8"))
    im.quantize(256, Image.Quantize.FASTOCTREE, dither=Image.Dither.FLOYDSTEINBERG).save(OUT)
    open(OUT + ".mcmeta", "w").write('{"texture": {"blur": true}}\n')
    print(os.path.getsize(OUT) // 1024, "KB")


if __name__ == "__main__":
    main()
