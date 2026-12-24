"""Pictures of the «Лучи» screen: textures/gui/rays_art.png, 16 cells in a row, 5 rows, and its small copy rays_art_small.png.

Rows 0-1: the 18 pictures in round windows, awake then asleep (36 cells); then the same in diamond windows (36 cells);
cells 72-75: round frame, crowned frame, left and right halves of the diamond frame (plain metal, tinted by the screen).
The pictures are small models drawn by tools/preview/Icons.java. The order must match RaysScreen's icon numbers 0-17.

Run: python3 tools/gui/rays_icons.py [folder with drawn pictures]
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ORDER = ["r_spark", "r_flame", "r_sun", "r_pick", "wick", "r_hand", "r_heart", "mark", "r_sword", "r_feather", "r_shield",
         "r_moon", "r_food", "r_home", "r_crystal", "r_bond", "r_paw", "r_leaf"]
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "mod", "src", "main", "resources", "assets", "fadedworld", "textures", "gui")
BIG = 512


def window(pic, diamond, asleep):
    side = 340 if diamond else 452
    pic = pic.convert("RGB").resize((side, side), Image.LANCZOS)
    a = np.asarray(pic, np.float32)
    b = np.asarray(pic.filter(ImageFilter.GaussianBlur(14)), np.float32)
    a = 255 - (255 - a) * (255 - np.clip(b - 70, 0, 255) * .45) / 255
    if asleep:
        grey = a @ np.array([.3, .59, .11], np.float32)
        a = (a * .22 + grey[..., None] * np.array([.68, .68, .84]) * .78) * .98
    else:
        a = np.clip(a * 1.08 + 4, 0, 255)
    # Around the picture the window keeps its background: the colour of the picture's corner.
    pad = (BIG - side) // 2
    full = np.empty((BIG, BIG, 3), np.float32)
    full[:] = a[:12, :12].mean((0, 1))
    soft = Image.new("L", (side, side), 0)
    ImageDraw.Draw(soft).rectangle([10, 10, side - 11, side - 11], fill=255)
    m = np.asarray(soft.filter(ImageFilter.GaussianBlur(6)), np.float32)[..., None] / 255
    inner = full[pad:pad + side, pad:pad + side]
    inner[:] = inner * (1 - m) + a * m
    y, x = np.mgrid[0:BIG, 0:BIG] - BIG / 2
    r = (np.abs(x) + np.abs(y)) / 214 if diamond else np.hypot(x, y) / 204
    full *= np.clip(1.25 - np.clip(r - .66, 0, 1) * 1.4, .35, 1)[..., None]
    out = Image.fromarray(np.clip(full, 0, 255).astype("uint8")).convert("RGBA")
    m = Image.new("L", (BIG, BIG), 0)
    c, k = BIG / 2, 218 if diamond else 204
    d = ImageDraw.Draw(m)
    if diamond:
        d.polygon([(c, c - k), (c + k, c), (c, c + k), (c - k, c)], fill=255)
    else:
        d.ellipse([c - k, c - k, c + k, c + k], fill=255)
    out.putalpha(m.filter(ImageFilter.GaussianBlur(1.5)))
    return out


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else None
    if not src:
        src = tempfile.mkdtemp()
        subprocess.run(["bash", os.path.join(HERE, "..", "preview", "icons.sh"), src], check=True)
    load = lambda n: Image.open(os.path.join(src, n + ".png")).convert("RGBA")
    cells = [window(load(n), dia, asleep) for dia in (False, True) for asleep in (False, True) for n in ORDER]
    frames = [load("rays_frame%d" % i) for i in range(3)]
    left, right = frames[2].copy(), frames[2].copy()
    left.paste((0, 0, 0, 0), (BIG // 2, 0, BIG, BIG))
    right.paste((0, 0, 0, 0), (0, 0, BIG // 2, BIG))
    cells += [frames[0], frames[1], left, right]
    # Two sizes: the game has no smooth reduction for a picture on a screen, and the nodes of a far view are tiny.
    for name, cell in (("rays_art", 128), ("rays_art_small", 48)):
        atlas = Image.new("RGBA", (cell * 16, cell * 5), (0, 0, 0, 0))
        for i, im in enumerate(cells):
            small = im.resize((cell, cell), Image.LANCZOS)
            if cell < 100:
                small = small.filter(ImageFilter.UnsharpMask(.8, 60, 0))
            atlas.paste(small, (i % 16 * cell, i // 16 * cell))
        atlas.save(os.path.join(OUT, name + ".png"))
        with open(os.path.join(OUT, name + ".png.mcmeta"), "w") as f:
            f.write('{"texture": {"blur": true}}\n')


if __name__ == "__main__":
    main()
