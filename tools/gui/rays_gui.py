"""Textures of the «Лучи» screen (concept A «Созвездие»).

  rays_atlas.png  512x128: row 0-1 node icons (32 px, white masks, tinted in game), row 2 node shapes
                  (disc, ring, double ring, diamond, diamond left/right edge, soft glow, star).
  rays_sky.png    512x512: the sky behind the tree. The Core is in the middle, each path has its own sky in its
                  direction (Светоносец up-left: warm rays, Теневик up-right: violet smoke, Хранитель down-right:
                  teal crystals, Озеленитель down-left: green fireflies). Edges fade out.

Run: python3 tools/gui/rays_gui.py   (writes into mod/src/main/resources/assets/fadedworld/textures/gui/)
The icon order must match RaysScreen.ICONS.
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(__file__))
from rays_icons import icon  # noqa: E402

ICONS = ["spark", "flame", "sun", "pick", "lantern", "hand", "heart", "eye", "sword", "feather",
         "shield", "moon", "food", "home", "crystal", "bond", "paw", "leaf",
         "magnet", "haste", "comet", "look", "burst", "amulet"]
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "mod", "src", "main", "resources", "assets", "fadedworld",
                   "textures", "gui")
SS = 4  # supersampling


def mask(draw_fn, size=32):
    big = Image.new("L", (size * SS, size * SS), 0)
    draw_fn(ImageDraw.Draw(big), size * SS)
    return big.resize((size, size), Image.LANCZOS)


def white(m):
    im = Image.new("RGBA", m.size, (255, 255, 255, 0))
    im.putalpha(m)
    return im


def atlas():
    out = Image.new("RGBA", (512, 128), (0, 0, 0, 0))
    for i, k in enumerate(ICONS):
        m = mask(lambda d, s, k=k: icon(d, k, s / 2, s / 2, s * 0.40, 255))
        out.paste(white(m), ((i % 16) * 32, (i // 16) * 32))
    shapes = [
        lambda d, s: d.ellipse([s * .03, s * .03, s * .97, s * .97], fill=255),                       # 0 disc
        lambda d, s: d.ellipse([s * .03, s * .03, s * .97, s * .97], outline=255, width=int(s * .09)),  # 1 ring
        lambda d, s: (d.ellipse([s * .03, s * .03, s * .97, s * .97], outline=255, width=int(s * .08)),
                      d.ellipse([s * .17, s * .17, s * .83, s * .83], outline=160, width=int(s * .04))),  # 2 double ring
        lambda d, s: d.polygon([(s / 2, s * .02), (s * .98, s / 2), (s / 2, s * .98), (s * .02, s / 2)], fill=255),  # 3 diamond
        lambda d, s: d.line([(s / 2, s * .04), (s * .04, s / 2), (s / 2, s * .96)], fill=255, width=int(s * .09)),  # 4 left edge
        lambda d, s: d.line([(s / 2, s * .04), (s * .96, s / 2), (s / 2, s * .96)], fill=255, width=int(s * .09)),  # 5 right edge
    ]
    for i, f in enumerate(shapes):
        out.paste(white(mask(f)), (i * 32, 64))
    # 6: soft glow
    y, x = np.mgrid[0:32, 0:32]
    r = np.hypot(x - 15.5, y - 15.5) / 16
    g = np.clip(1 - r, 0, 1) ** 2.2
    out.paste(white(Image.fromarray((g * 255).astype("uint8"))), (6 * 32, 64))
    # 7: four-point star (flare)
    def star(d, s):
        c = s / 2
        d.polygon([(c, 0), (c + s * .08, c - s * .08), (s, c), (c + s * .08, c + s * .08), (c, s),
                   (c - s * .08, c + s * .08), (0, c), (c - s * .08, c - s * .08)], fill=255)
    out.paste(white(mask(star)), (7 * 32, 64))
    return out


def sky():
    S = 512
    rnd = random.Random(7)
    c = S / 2
    img = np.zeros((S, S, 3), np.float32)
    paths = {  # angle on screen, colour
        "light": (-135, (255, 190, 90)),
        "shadow": (-45, (160, 100, 235)),
        "keeper": (45, (70, 210, 215)),
        "binder": (135, (110, 215, 100)),
    }
    # Nebulae: soft colour clouds along each path.
    neb = Image.new("RGB", (S // 4, S // 4))
    d = ImageDraw.Draw(neb)
    for _, (ang, col) in paths.items():
        a = math.radians(ang)
        for k in range(7):
            rr = (0.25 + k * 0.1) * c / 4
            px = (c + math.cos(a) * c * (0.22 + k * 0.1)) / 4
            py = (c + math.sin(a) * c * (0.22 + k * 0.1)) / 4
            d.ellipse([px - rr, py - rr, px + rr, py + rr], fill=tuple(int(v * 0.16) for v in col))
    neb = neb.filter(ImageFilter.GaussianBlur(9)).resize((S, S), Image.BILINEAR)
    img += np.asarray(neb, np.float32) * 1.6

    over = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    o = ImageDraw.Draw(over)
    # Светоносец: warm rays from the Core.
    a0 = math.radians(-135)
    for i in range(11):
        a = a0 + (i - 5) * 0.075
        o.line([(c + math.cos(a) * 40, c + math.sin(a) * 40), (c + math.cos(a) * 260, c + math.sin(a) * 260)],
               fill=(255, 205, 120, 22 + rnd.randrange(14)), width=5 + rnd.randrange(5))
    # Теневик: smoke curls.
    for _ in range(40):
        a = math.radians(-45 + rnd.uniform(-28, 28))
        r = rnd.uniform(0.25, 0.95) * c
        x, y = c + math.cos(a) * r, c + math.sin(a) * r
        s = rnd.uniform(10, 30)
        o.arc([x - s, y - s * .6, x + s, y + s * .6], rnd.randrange(0, 180), rnd.randrange(200, 360),
              fill=(170, 120, 240, 55), width=2)
    # Хранитель: crystal facets.
    for _ in range(30):
        a = math.radians(45 + rnd.uniform(-28, 28))
        r = rnd.uniform(0.25, 0.95) * c
        x, y = c + math.cos(a) * r, c + math.sin(a) * r
        s = rnd.uniform(6, 16)
        o.polygon([(x, y - s), (x + s * .5, y), (x, y + s * .7), (x - s * .5, y)], outline=(110, 230, 230, 70))
    # Озеленитель: vines and fireflies.
    for _ in range(6):
        a = math.radians(135 + rnd.uniform(-22, 22))
        pts = []
        for k in range(14):
            r = (0.2 + k * 0.055) * c
            aa = a + math.sin(k * 0.9 + rnd.random()) * 0.08
            pts.append((c + math.cos(aa) * r, c + math.sin(aa) * r))
        o.line(pts, fill=(110, 200, 90, 40), width=2)
    for _ in range(70):
        a = math.radians(135 + rnd.uniform(-30, 30))
        r = rnd.uniform(0.22, 0.97) * c
        x, y = c + math.cos(a) * r, c + math.sin(a) * r
        o.ellipse([x - 1.5, y - 1.5, x + 1.5, y + 1.5], fill=(190, 255, 150, 150))
    # Stars everywhere.
    for _ in range(420):
        x, y = rnd.uniform(0, S), rnd.uniform(0, S)
        o.point((x, y), fill=(210, 210, 255, rnd.randrange(50, 190)))
    ov = np.asarray(over, np.float32)
    al = ov[..., 3:4] / 255
    img = img * (1 - al) + ov[..., :3] * al

    # Base colour and a fade to transparent towards the edge.
    base = np.array([8, 6, 14], np.float32)
    img = np.clip(img + base, 0, 255)
    y, x = np.mgrid[0:S, 0:S]
    r = np.hypot(x - c + .5, y - c + .5) / c
    alpha = np.clip((1.0 - r) / 0.25, 0, 1)
    out = np.dstack([img, alpha * 255]).astype("uint8")
    return Image.fromarray(out, "RGBA")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    atlas().save(os.path.join(OUT, "rays_atlas.png"))
    sky().save(os.path.join(OUT, "rays_sky.png"))
    for n in ("rays_atlas", "rays_sky"):
        with open(os.path.join(OUT, n + ".png.mcmeta"), "w") as f:
            f.write('{"texture": {"blur": true}}\n')
    print("written to", os.path.normpath(OUT))
