"""wisp_sky.png (512x512): the sky behind the small light's tree. The light sits at (256, 420); three tongues of glow
rise from it along the paths (gold up-left, red up, teal up-right), with drifting embers and stars. Edges fade out.

Run: python3 tools/gui/wisp_gui.py. The icons are in rays_atlas.png (rays_gui.py). Angles must match WispTree.Path.
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "mod", "src", "main", "resources", "assets", "fadedworld",
                   "textures", "gui", "wisp_sky.png")
S, OX, OY = 512, 256, 420
PATHS = [(-128, -3, (255, 190, 90)), (-90, 0, (255, 110, 70)), (-52, 3, (80, 205, 220))]


def main():
    rnd = random.Random(11)
    k = 4
    glow = Image.new("RGB", (S // k, S // k))
    d = ImageDraw.Draw(glow)
    for ang, bend, col in PATHS:
        for i in range(26, -1, -1):
            f = i / 26
            a = math.radians(ang + bend * f * 3 + math.sin(f * 5) * 4)
            r, w = 30 + f * 320, 58 * math.sin(math.pi * (0.18 + 0.74 * f)) + 6
            x, y = (OX + math.cos(a) * r) / k, (OY + math.sin(a) * r) / k
            c = tuple(int(v * (0.30 - 0.17 * f)) for v in col)
            d.ellipse([x - w / k, y - w / k, x + w / k, y + w / k], fill=c)
    glow = glow.filter(ImageFilter.GaussianBlur(7)).resize((S, S), Image.BICUBIC)
    img = np.asarray(glow, np.float32) * 1.25
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    core = np.exp(-(np.hypot(xx - OX, yy - OY) / 95) ** 2)[..., None]
    img += core * np.array([150, 82, 30], np.float32)

    over = Image.new("RGBA", (S * 2, S * 2), (0, 0, 0, 0))
    o = ImageDraw.Draw(over)
    for ang, bend, col in PATHS:  # thin tongues of flame along each path
        for j in range(7):
            pts, ph, side = [], rnd.uniform(0, 6), (j - 3) * 3.2
            for i in range(30):
                f = i / 29
                a = math.radians(ang + bend * f * 3 + side * math.sin(math.pi * f) + math.sin(f * 7 + ph) * 2.2)
                r = 26 + f * rnd.uniform(300, 304)
                pts.append(((OX + math.cos(a) * r) * 2, (OY + math.sin(a) * r) * 2))
            for i in range(29):
                o.line(pts[i:i + 2], fill=(*col, int(52 * (1 - i / 29))), width=3)
    for _ in range(150):  # embers
        a, r = math.radians(rnd.uniform(-160, -20)), 50 + rnd.random() ** 0.8 * 330
        x, y, q = (OX + math.cos(a) * r) * 2, (OY + math.sin(a) * r) * 2, rnd.uniform(1, 3.4)
        o.ellipse([x - q, y - q, x + q, y + q], fill=(255, rnd.randrange(150, 225), 110, rnd.randrange(70, 190)))
    for _ in range(300):
        x, y = rnd.uniform(0, S * 2), rnd.uniform(0, S * 2)
        o.ellipse([x - 1, y - 1, x + 1, y + 1], fill=(205, 205, 250, rnd.randrange(40, 150)))
    ov = np.asarray(over.resize((S, S), Image.LANCZOS), np.float32)
    al = ov[..., 3:] / 255
    img = np.clip(img * (1 - al) + ov[..., :3] * al + np.array([8, 6, 14]), 0, 255)
    edge = np.minimum(np.minimum(xx, S - 1 - xx), np.minimum(yy, S - 1 - yy)) / 80
    out = np.dstack([img, np.clip(edge, 0, 1) * 255]).astype("uint8")
    Image.fromarray(out, "RGBA").save(OUT)
    with open(OUT + ".mcmeta", "w") as f:
        f.write('{"texture": {"blur": true}}\n')


if __name__ == "__main__":
    main()
