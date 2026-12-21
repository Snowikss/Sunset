"""Item icons of the new materials, 32x32, drawn from flat facets with an outline. Run: python3 tools/models/materials.py"""
import math, os, random
from PIL import Image, ImageDraw
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld', 'textures', 'item')


def new(): return Image.new('RGBA', (32, 32), (0, 0, 0, 0))


def finish(img, name, line, seed=1, grain=9):
    """Slight grain, then a one pixel outline."""
    r, px, src = random.Random(seed), img.load(), img.copy().load()
    for y in range(32):
        for x in range(32):
            c = src[x, y]
            if c[3]:
                n = r.randint(-grain, grain)
                px[x, y] = tuple(max(0, min(255, v + n)) for v in c[:3]) + (c[3],)
            elif any(0 <= x + a < 32 and 0 <= y + b < 32 and src[x + a, y + b][3] > 200 for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = line + (255,)
    img.save(os.path.join(OUT, name + '.png'))


def facets(img, *shapes):
    d = ImageDraw.Draw(img)
    for color, pts in shapes: d.polygon(pts, fill=color + (255,))
    return d


def sparkle(img, x, y, c=(255, 255, 255)):
    px = img.load()
    for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)): px[x + a, y + b] = c + (255,)


def star_glass():
    i = new()
    facets(i, ((120, 172, 236), [(16, 2), (27, 13), (16, 16)]), ((196, 228, 255), [(16, 2), (5, 13), (16, 16)]),
           ((82, 124, 204), [(27, 13), (19, 29), (16, 16)]), ((146, 194, 246), [(5, 13), (13, 29), (16, 16)]), ((104, 150, 226), [(13, 29), (19, 29), (16, 16)]))
    px = i.load()
    for k in range(-6, 7):                       # a star caught inside
        for a, b in ((k, 0), (0, k)):
            px[16 + a, 15 + b] = (255, 255, 255, 255) if abs(k) < 4 else (226, 240, 255, 255)
    for a in (-1, 1):
        for b in (-1, 1): px[16 + a, 15 + b] = (238, 247, 255, 255)
    sparkle(i, 9, 11); finish(i, 'star_glass', (34, 52, 104), 2, 5)


def echo_crystal():
    i = new()
    facets(i, ((14, 92, 104), [(6, 17), (10, 12), (12, 28), (7, 27)]), ((40, 156, 158), [(10, 12), (13, 16), (12, 28)]),
           ((22, 116, 124), [(26, 19), (22, 14), (20, 28), (25, 28)]), ((70, 190, 184), [(22, 14), (19, 18), (20, 28)]),
           ((54, 184, 178), [(16, 2), (11, 9), (12, 29), (16, 30)]), ((16, 104, 116), [(16, 2), (21, 9), (20, 29), (16, 30)]), ((168, 250, 234), [(16, 2), (12, 9), (16, 13), (18, 8)]))
    d = ImageDraw.Draw(i)
    for y in (17, 21, 25): d.line([(13, y), (16, y + 1), (19, y)], fill=(200, 255, 246, 255))      # sound frozen in layers
    finish(i, 'echo_crystal', (4, 38, 48), 3, 7)


def dawn_prism():
    i = new()
    facets(i, ((255, 226, 150), [(16, 3), (4, 25), (16, 22)]), ((255, 150, 110), [(16, 3), (28, 25), (16, 22)]), ((176, 118, 226), [(4, 25), (28, 25), (16, 22)]))
    d = ImageDraw.Draw(i)
    d.line([(16, 4), (16, 21)], fill=(255, 250, 226, 255)); d.line([(5, 25), (16, 22), (27, 25)], fill=(255, 224, 214, 255))
    for k, c in enumerate(((255, 92, 92), (255, 190, 80), (120, 214, 160), (110, 150, 255))):
        d.line([(18 + k, 14 + k * 2), (22 + k, 19 + k)], fill=c + (255,))
    sparkle(i, 12, 13); finish(i, 'dawn_prism', (84, 34, 72), 4, 5)


def core_lens():
    i = new(); px = i.load()
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 15.5
            d, a = math.hypot(dx, dy), math.atan2(dy, dx)
            lit = -(dx + dy) / (d * 1.42 + .01)
            if 10 < d < 13.4:
                k = .72 + .28 * lit
                px[x, y] = (int(222 * k), int(166 * k), int(76 * k), 255)
                if abs((a / (math.pi / 4)) % 1 - .5) < .11: px[x, y] = (98, 68, 34, 255)
            elif d <= 10:
                k = d / 10
                px[x, y] = (255, int(236 - 110 * k), int(170 - 130 * k), 255)
                if 5.5 < math.hypot(x - 17.5, y - 17.5) < 7 and dx + dy > 6: px[x, y] = (255, 206, 120, 255)
    ImageDraw.Draw(i).line([(10, 14), (14, 10)], fill=(255, 255, 240, 255), width=2)
    finish(i, 'core_lens', (56, 34, 18), 5, 7)


def lumen_resin():
    i = new(); px = i.load()
    for y in range(32):
        for x in range(32):
            k = (y - 3) / 24                      # a heavy drop
            w = 10.5 * math.sin(min(1, max(0, k)) ** 1.35 * math.pi * .86)
            dx = x - 15.5
            if 0 < k < 1 and abs(dx) < w:
                t = max(0, min(1, .5 + dx / 24 + (k - .5) * .5))
                px[x, y] = (int(255 - 30 * t), int(226 - 104 * t), int(130 - 98 * t), 255)
    ImageDraw.Draw(i).line([(11, 17), (11, 21)], fill=(255, 252, 226, 255), width=2)
    for x, y in ((18, 16), (20, 20), (15, 23)): px[x, y] = px[x + 1, y] = (255, 250, 196, 255)
    px[17, 19] = px[18, 19] = (122, 62, 20, 255)
    finish(i, 'lumen_resin', (110, 56, 16), 6, 6)


def ash_thread():
    i = new(); d = ImageDraw.Draw(i)
    d.rectangle([8, 5, 23, 7], fill=(96, 80, 74, 255)); d.rectangle([8, 24, 23, 26], fill=(74, 60, 56, 255)); d.rectangle([13, 3, 18, 4], fill=(74, 60, 56, 255))
    for y in range(8, 24):                        # wound on a spool
        for x in range(10, 22):
            k = 1 - abs(x - 14.5) / 11
            c = (150, 144, 150) if (x + y * 2) % 5 else (92, 88, 96)
            i.putpixel((x, y), tuple(int(v * k) for v in c) + (255,))
    d.line([(21, 21), (25, 22), (27, 26), (25, 30)], fill=(168, 162, 168, 255))
    for x, y in ((12, 12), (17, 17), (14, 21)): i.putpixel((x, y), (236, 122, 54, 255))
    finish(i, 'ash_thread', (30, 26, 30), 7, 9)


def dusk_dust():
    i = new(); r = random.Random(8); px = i.load()
    for y in range(12, 28):
        w = 13.5 * math.sin((y - 11) / 17 * math.pi * .56)
        for x in range(32):
            if abs(x - 15.5) < w + r.uniform(-.8, .8):
                k = max(0, min(1, .5 + (x - 15.5) / 26 + (y - 20) / 22))
                a, b = (240, 138, 122), (88, 58, 140)
                c = tuple(int(a[q] * (1 - k) + b[q] * k) for q in range(3))
                px[x, y] = tuple(max(0, min(255, v + r.choice((-26, 0, 0, 22)))) for v in c) + (255,)
    for x, y in ((9, 8), (22, 6), (16, 9), (25, 12)): px[x, y] = (255, 190, 160, 255)
    for x, y in ((13, 16), (19, 20), (10, 23), (22, 24)): sparkle(i, x, y, (255, 226, 206))
    finish(i, 'dusk_dust', (40, 24, 62), 9, 4)


for f in (star_glass, echo_crystal, dawn_prism, core_lens, lumen_resin, ash_thread, dusk_dust): f()
