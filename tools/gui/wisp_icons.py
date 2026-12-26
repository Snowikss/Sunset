"""Pictures of the small light's screens: textures/gui/wisp_atlas.png (1024x1408, cells of 128) and wisp_panel.png.

First the pictures in brass frames (open), then the same, asleep, in iron, then a bright empty frame,
then the same frame without colour (the game paints it as the small light of the class) and its white shine.
The pictures are small models drawn by tools/preview/Icons.java. The order must match client/WispArt.ORDER.

Run: python3 tools/gui/wisp_icons.py [folder with drawn pictures]
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ORDER = ["ore", "pull", "zeal", "vein", "fetch", "dash", "mark", "sheaf", "shield", "balls", "ward", "home", "wick", "warmth",
         "find", "wood", "mine", "crop", "follow", "tree",
         "ram", "heat", "burn", "finish", "mail", "saver", "dome", "glow", "stash", "aura", "bless", "grow", "rich", "trees", "feast", "thorn", "prick", "petal",
         "k_light", "k_shadow", "k_keeper", "k_binder"]
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "mod", "src", "main", "resources", "assets", "fadedworld", "textures", "gui")
CELL, BIG = 128, 512


def disc(r, blur=1.5):
    m = Image.new("L", (BIG, BIG), 0)
    ImageDraw.Draw(m).ellipse([BIG / 2 - r, BIG / 2 - r, BIG / 2 + r, BIG / 2 + r], fill=255)
    return m.filter(ImageFilter.GaussianBlur(blur))


def medal(pic, frame, asleep):
    """The picture in a round window with a shadow under the frame."""
    side = 452
    pic = pic.convert("RGB").resize((side, side), Image.LANCZOS)
    bright = pic.filter(ImageFilter.GaussianBlur(14))
    a, b = np.asarray(pic, np.float32), np.asarray(bright, np.float32)
    a = 255 - (255 - a) * (255 - np.clip(b - 70, 0, 255) * .45) / 255          # light spills over
    if asleep:
        grey = a @ np.array([.3, .59, .11], np.float32)
        a = (a * .25 + grey[..., None] * np.array([.70, .70, .82]) * .75) * .80
    y, x = np.mgrid[0:side, 0:side]
    r = np.hypot(x - side / 2, y - side / 2) / 202
    a *= np.clip(1.25 - np.clip(r - .62, 0, 1) * 1.5, .35, 1)[..., None]
    canvas = Image.new("RGB", (BIG, BIG))
    canvas.paste(Image.fromarray(np.clip(a, 0, 255).astype("uint8")), ((BIG - side) // 2,) * 2)
    out = Image.new("RGBA", (BIG, BIG), (0, 0, 0, 0))
    out.paste(canvas, (0, 0), disc(204))
    return Image.alpha_composite(out, frame)


def bare(frame):
    """The frame in grey, to be multiplied by a colour, and the shine that stays white over any colour."""
    a = np.asarray(frame, np.float32)
    grey = a[..., :3].max(-1) / 255
    paint = np.clip(.30 + (grey - .45) * 1.35, .12, 1) * 255
    shine = np.clip((grey - .90) / .10, 0, 1) * .55 * a[..., 3]
    white = np.full_like(grey, 255)
    return (Image.fromarray(np.stack([paint, paint, paint, a[..., 3]], -1).astype("uint8")),
            Image.fromarray(np.stack([white, white, white, shine], -1).astype("uint8")))


def panel():
    """The plate behind the orders: night, a brass edge, bosses at the corners."""
    w, h, s = 512, 256, 2
    W, H = w * s, h * s
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    k = np.exp(-(((x - W / 2) / (W * .42)) ** 2 + ((y - H * .42) / (H * .5)) ** 2))
    base = np.stack([16 + 26 * k, 12 + 15 * k, 22 + 20 * k], -1)
    rnd = np.random.default_rng(4)
    base += rnd.normal(0, 1.1, (H, W, 1))
    im = Image.fromarray(np.clip(base, 0, 255).astype("uint8")).convert("RGBA")
    d = ImageDraw.Draw(im)
    for _ in range(90):
        px, py = rnd.uniform(20, W - 20), rnd.uniform(20, H - 20)
        c = int(rnd.uniform(50, 120))
        d.ellipse([px - 1, py - 1, px + 1, py + 1], fill=(c + 30, c + 10, c, 255))
    m = Image.new("L", (W, H), 0)
    ImageDraw.Draw(m).rounded_rectangle([8, 8, W - 9, H - 9], 26, fill=255)
    im.putalpha(m.point(lambda v: v * 246 // 255))
    d = ImageDraw.Draw(im)
    for inset, col, wd in ((8, (52, 34, 18), 14), (10, (122, 84, 40), 8), (11, (214, 160, 84), 3), (24, (60, 42, 30), 2)):
        d.rounded_rectangle([inset, inset, W - 1 - inset, H - 1 - inset], max(6, 34 - inset), outline=col + (255,), width=wd)
    for cx in (26, W - 27):
        for cy in (26, H - 27):
            for r, col in ((17, (52, 34, 18)), (14, (150, 104, 50)), (9, (226, 174, 96)), (4, (255, 230, 170))):
                d.ellipse([cx - r - (14 - r) * .2, cy - r - (14 - r) * .3, cx + r - (14 - r) * .2, cy + r - (14 - r) * .3], fill=col + (255,))
    return im.resize((w, h), Image.LANCZOS)


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else None
    if not src:
        src = tempfile.mkdtemp()
        subprocess.run(["bash", os.path.join(HERE, "..", "preview", "icons.sh"), src], check=True)
    load = lambda n: Image.open(os.path.join(src, n + ".png"))
    brass, iron, gold = (load("frame%d" % i).convert("RGBA") for i in range(3))
    atlas = Image.new("RGBA", (1024, 1408), (0, 0, 0, 0))
    put = lambda im, i: atlas.paste(im.resize((CELL, CELL), Image.LANCZOS), (i % 8 * CELL, i // 8 * CELL))
    for i, n in enumerate(ORDER):
        put(medal(load(n), brass, False), i)
        put(medal(load(n), iron, True), len(ORDER) + i)
    put(gold, 2 * len(ORDER))
    for i, im in enumerate(bare(gold)):
        put(im, 2 * len(ORDER) + 1 + i)
    os.makedirs(OUT, exist_ok=True)
    atlas.save(os.path.join(OUT, "wisp_atlas.png"))
    panel().save(os.path.join(OUT, "wisp_panel.png"))
    for n in ("wisp_atlas", "wisp_panel"):
        with open(os.path.join(OUT, n + ".png.mcmeta"), "w") as f:
            f.write('{"texture": {"blur": true}}\n')


if __name__ == "__main__":
    main()
