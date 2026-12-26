"""Pictures of the three games at the Forge, the Still and the Workshop: textures/gui/game_art.png, 1024x1024.

Top half: the anvil and the flask in brass frames, 512 each. Then four crystals awake, 256 each, and the same four asleep.
The pictures are small models drawn by tools/preview/Icons.java. The layout must match client/MiniGameScreen.

Run: python3 tools/gui/game_art.py [folder with drawn pictures]
"""
import os
import subprocess
import sys
import tempfile

from PIL import Image

from wisp_icons import HERE, OUT, medal


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else None
    if not src:
        src = tempfile.mkdtemp()
        subprocess.run(["bash", os.path.join(HERE, "..", "preview", "icons.sh"), src], check=True)
    load = lambda n: Image.open(os.path.join(src, n + ".png")).convert("RGBA")
    brass, iron = load("frame0"), load("frame1")
    atlas = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    atlas.paste(medal(load("g_anvil"), brass, False), (0, 0))
    atlas.paste(medal(load("g_flask"), brass, False), (512, 0))
    for i in range(4):
        pic = load("g_c%d" % i)
        for row, (frame, asleep) in enumerate(((brass, False), (iron, True))):
            atlas.paste(medal(pic, frame, asleep).resize((256, 256), Image.LANCZOS), (i * 256, 512 + row * 256))
    atlas.save(os.path.join(OUT, "game_art.png"))
    with open(os.path.join(OUT, "game_art.png.mcmeta"), "w") as f:
        f.write('{"texture": {"blur": true}}\n')


if __name__ == "__main__":
    main()
