"""Pictures of the four classes: textures/gui/class_portraits.png (4 portraits in a row, order of Rays.Branch),
class_icons.png (skills in round windows, awake above, asleep below) and its small copy class_icons_small.png.

The portraits are scenes from tools/preview/Preview.java ("classes"), the skills are small models from Icons.java.
The order of ORDER must match RaysScreen's icon numbers from 100 on.

Run: python3 tools/gui/class_art.py [folder with drawn pictures]
"""
import os
import subprocess
import sys
import tempfile

from PIL import Image, ImageFilter

import rays_icons

ORDER = ["c_veil", "c_flare", "c_bow", "c_bloom", "c_beam", "c_watch", "c_ember", "c_sprout", "c_hour"]
TOOLS = os.path.join(rays_icons.HERE, "..", "preview")


def save(im, name):
    im.save(os.path.join(rays_icons.OUT, name + ".png"))
    with open(os.path.join(rays_icons.OUT, name + ".png.mcmeta"), "w") as f:
        f.write('{"texture": {"blur": true}}\n')


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else None
    if not src:
        src = tempfile.mkdtemp()
        subprocess.run(["bash", os.path.join(TOOLS, "icons.sh"), src], check=True)
        subprocess.run(["bash", os.path.join(TOOLS, "run.sh"), src, "classes"], check=True)
    save(Image.open(os.path.join(src, "classes.png")).convert("RGB").resize((1280, 480), Image.LANCZOS), "class_portraits")
    load = lambda n: Image.open(os.path.join(src, n + ".png")).convert("RGBA")
    for name, cell in (("class_icons", 128), ("class_icons_small", 48)):
        atlas = Image.new("RGBA", (cell * len(ORDER), cell * 2), (0, 0, 0, 0))
        for i, n in enumerate(ORDER):
            for row in range(2):
                im = rays_icons.window(load(n), False, row == 1).resize((cell, cell), Image.LANCZOS)
                if cell < 100:
                    im = im.filter(ImageFilter.UnsharpMask(.8, 60, 0))
                atlas.paste(im, (i * cell, row * cell))
        save(atlas, name)


if __name__ == "__main__":
    main()
