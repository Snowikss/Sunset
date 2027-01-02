"""The Short "they have no names": one flight (tools/preview/run.sh OUT flight_0_480_1_1), letters of moonlit blocks, tools/audio/flight.py.
Run: python3 tools/flight_cut.py frames/ music.wav out.mp4 [--at 60,450]      The font is Press Start 2P (OFL), tools/fonts."""
import pathlib
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, FPS, N = 1080, 1920, 30, 480
FONTS = pathlib.Path(__file__).parent / 'fonts'
CYR, LAT = (ImageFont.truetype(str(FONTS / f'PressStart2P-{k}.ttf'), 8) for k in ('cyrillic', 'latin'))
TOP, LOW, EDGE = np.array((250, 253, 255)), np.array((150, 200, 240)), (26, 14, 52)
# text, size of a block, top, first frame, last frame, frames between letters
LINES = [('У НИХ', 13, 250, 3, 112, 2), ('НЕТ ИМЕНИ', 13, 384, 14, 112, 2), ('КАК БЫ ВЫ', 11, 196, 360, N, 2), ('ИХ НАЗВАЛИ?', 11, 308, 378, N, 2), ('ПИШИ В КОММЕНТАРИЯХ', 5, 424, 420, N, 0)]


def glyph(c, k):
    """A letter as the game would build it: every dot a small block, lit from above."""
    im = Image.new('L', (9, 9))
    ImageDraw.Draw(im).text((0, 0), c, font=LAT if c in '?!.,' else CYR, fill=255)
    on = np.array(im)[:8, :8] > 127
    out = np.zeros((11 * k, 11 * k, 4), 'uint8')
    for shift, paint in ((1, None), (0, True)):
        for y, x in zip(*np.nonzero(on)):
            a, b = (y + 1 + shift) * k, (x + 1 + shift) * k
            if paint is None:
                out[a:a + k, b:b + k] = (*EDGE, 235)
                continue
            tone = .93 + .07 * ((x * 7 + y * 13 + ord(c)) % 5) / 4
            out[a:a + k, b:b + k, :3] = np.clip((TOP * (1 - y / 7) + LOW * y / 7) * tone, 0, 255)
            out[a:a + k, b:b + k, 3] = 255
            e = max(1, k // 6)
            if y == 0 or not on[y - 1, x]:
                out[a:a + e, b:b + k, :3] = 255
            if y == 7 or not on[y + 1, x]:
                out[a + k - e:a + k, b:b + k, :3] = out[a + k - e:a + k, b:b + k, :3] * .8
    return Image.fromarray(out)


CACHE = {}


def letters(f):
    """All letters of one frame: each jumps up, a little too high, and sits down."""
    out = Image.new('RGBA', (W, H))
    for text, k, top, a, b, gap in LINES:
        if not a <= f < b:
            continue
        fade = min(1, (b - f) / 6) if b < N else 1
        x = (W - len(text) * 8 * k + k) // 2 - k
        for i, c in enumerate(text):
            t = (f - a - i * gap) / 7
            if c == ' ' or t < 0:
                continue
            t = min(1, t)
            jump = (1 - t) ** 2 * 5 - np.sin(np.pi * t) * 1.6 if k > 6 else 0
            g = CACHE.setdefault((c, k), glyph(c, k))
            alpha = min(1, t * 3 + .2) * fade
            out.alpha_composite(Image.merge('RGBA', (*g.split()[:3], g.getchannel('A').point(lambda v: int(v * alpha)))), (x + i * 8 * k, top - k + round(jump) * k))
    if out.getbbox() is None:
        return out
    m = out.getchannel('A')
    under = Image.new('RGBA', (W, H), (14, 6, 34, 0))
    small = m.resize((W // 8, H // 8))
    under.putalpha(small.filter(ImageFilter.GaussianBlur(7)).resize((W, H)).point(lambda v: min(255, int(v * .95))))
    halo = Image.new('RGBA', (W, H), (120, 190, 255, 0))
    halo.putalpha(small.filter(ImageFilter.GaussianBlur(2.2)).resize((W, H)).point(lambda v: int(v * .30)))
    under.alpha_composite(halo)
    under.alpha_composite(out)
    return under


if __name__ == '__main__':
    frames, music, out = sys.argv[1:4]
    if '--at' in sys.argv:
        for f in map(int, sys.argv[-1].split(',')):
            im = Image.open(f'{frames}/f{f:04d}.png').convert('RGBA').resize((W, H))
            im.alpha_composite(letters(f))
            im.convert('RGB').save(f'{pathlib.Path(out).with_suffix("")}_{f:04d}.png')
        sys.exit()
    graph = ("[0:v]format=gbrp,split[a][b];[b]scale=iw/4:-1,curves=all='0/0 0.62/0 1/0.7',gblur=sigma=9,scale=1080:1920[g];[a][g]blend=all_mode=screen:shortest=1,"
             'eq=gamma=1.08:contrast=1.06:saturation=1.12,vignette=PI/8[p];[p][1:v]overlay=format=auto,format=yuv420p[v]')
    p = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-framerate', str(FPS), '-i', f'{frames}/f%04d.png', '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-i', music,
                          '-filter_complex', graph, '-map', '[v]', '-map', '2:a', '-af', 'volume=-1dB', '-t', str(N / FPS), '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-maxrate', '9M', '-bufsize', '18M',
                          '-c:a', 'aac', '-b:a', '192k', '-ar', '48000', '-movflags', '+faststart', out], stdin=subprocess.PIPE)
    empty = bytes(W * H * 4)
    for f in range(N):
        im = letters(f)
        p.stdin.write(im.tobytes() if im.getbbox() else empty)
    p.stdin.close()
    sys.exit(p.wait())
