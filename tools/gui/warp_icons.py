"""Signs of distorted gear beside the hotbar: textures/gui/warp_icons.png (384x384, cells of 128).

Columns: tool, blade, armour. Row 0: whole, in brass. Row 1: eaten by the Darkness, in dark violet metal; the game lays it
over row 0 from below, as high as the thing is distorted. Row 2, column 0: a soft violet halo for the last tenth.
The pictures are small models drawn by tools/preview/Icons.java. The columns must match client/WarpHud.

Run: python3 tools/gui/warp_icons.py [folder with drawn pictures]
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image

from wisp_icons import BIG, CELL, HERE, OUT, medal

KINDS = ["w_tool", "w_blade", "w_armor"]


def violet(frame):
    a = np.asarray(frame, np.float32).copy()
    light = a[..., :3] @ np.array([.3, .59, .11], np.float32) / 255
    a[..., :3] = np.clip(light[..., None] * np.array([190, 130, 270]) + np.array([14, 6, 26]), 0, 255)
    return Image.fromarray(a.astype("uint8"))


def halo():
    y, x = np.mgrid[0:CELL, 0:CELL]
    r = np.hypot(x - 63.5, y - 63.5) / 64
    a = np.zeros((CELL, CELL, 4), "uint8")
    a[..., :3] = (176, 92, 255)
    a[..., 3] = 220 * np.clip(1 - r, 0, 1) ** 1.2
    return Image.fromarray(a)


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else None
    if not src:
        src = tempfile.mkdtemp()
        subprocess.run(["bash", os.path.join(HERE, "..", "preview", "icons.sh"), src], check=True)
    load = lambda n: Image.open(os.path.join(src, n + ".png"))
    brass = load("frame0").convert("RGBA")
    out = Image.new("RGBA", (CELL * 3, CELL * 3), (0, 0, 0, 0))
    for i, n in enumerate(KINDS):
        for row, (pic, frame) in enumerate(((n, brass), (n + "_dark", violet(brass)))):
            out.paste(medal(load(pic), frame, False).resize((CELL, CELL), Image.LANCZOS), (i * CELL, row * CELL))
    out.paste(halo(), (0, 2 * CELL))
    out.save(os.path.join(OUT, "warp_icons.png"))
    with open(os.path.join(OUT, "warp_icons.png.mcmeta"), "w") as f:
        f.write('{"texture": {"blur": true}}\n')


if __name__ == "__main__":
    main()
