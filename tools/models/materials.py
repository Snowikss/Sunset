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


def ball(img, cx, cy, rx, ry, light, dark, power=1.0):
    """A shaded ellipse, light from the upper left."""
    px = img.load()
    for y in range(32):
        for x in range(32):
            u, v = (x - cx) / rx, (y - cy) / ry
            if u * u + v * v <= 1:
                k = max(0, min(1, .5 + (u * .55 + v * .75) * .62)) ** power
                px[x, y] = tuple(int(light[q] * (1 - k) + dark[q] * k) for q in range(3)) + (255,)


def ash_loaf():
    i = new(); d = ImageDraw.Draw(i)
    ball(i, 15.5, 18, 13.5, 9.5, (206, 160, 104), (92, 60, 44))
    ball(i, 15, 15.5, 11.5, 6.5, (232, 194, 136), (160, 110, 72))
    for a in (8, 14, 20):                          # cuts with heat still inside
        d.line([(a, 18), (a + 4, 12)], fill=(96, 48, 30, 255), width=2); d.line([(a + 1, 17), (a + 3, 13)], fill=(255, 150, 62, 255))
    for x, y in ((6, 19), (11, 22), (17, 21), (24, 18), (22, 23), (12, 11), (19, 11), (26, 21)):
        d.rectangle([x, y, x + 1, y], fill=(186, 178, 176, 255))
    finish(i, 'ash_loaf', (52, 32, 28), 11, 6)


def ember_fruit():
    i = new(); d = ImageDraw.Draw(i)
    ball(i, 15.5, 18.5, 10.5, 10.5, (214, 84, 58), (72, 20, 40))
    d.polygon([(14, 9), (18, 9), (16, 12)], fill=(82, 26, 36, 255))
    d.line([(16, 10), (17, 4)], fill=(74, 52, 44, 255), width=2)
    d.polygon([(18, 7), (22, 3), (27, 4), (23, 8)], fill=(140, 132, 124, 255)); d.line([(19, 7), (25, 4)], fill=(96, 90, 88, 255))
    for line in ([(18, 27), (17, 22), (20, 19), (19, 15)], [(17, 22), (13, 20)], [(20, 19), (24, 18)]):
        d.line(line, fill=(255, 158, 60, 255))
    for x, y in ((17, 22), (20, 19)): i.putpixel((x, y), (255, 236, 170, 255))
    d.line([(9, 17), (10, 14), (12, 12)], fill=(250, 172, 142, 255), width=2)
    finish(i, 'ember_fruit', (44, 12, 26), 12, 6)


def baked_roots():
    i = new(); d = ImageDraw.Draw(i)
    def root(pts, w, light, dark):
        n = 40
        for k in range(n + 1):
            t = k / n; a, b, c = pts
            x = (1 - t) ** 2 * a[0] + 2 * t * (1 - t) * b[0] + t * t * c[0]; y = (1 - t) ** 2 * a[1] + 2 * t * (1 - t) * b[1] + t * t * c[1]
            r = w * (1 - t) ** .6 + .7
            d.ellipse([x - r, y - r, x + r, y + r], fill=dark + (255,)); d.ellipse([x - r, y - r, x + r * .35, y + r * .35], fill=light + (255,))
    root([(24, 9), (17, 16), (4, 19)], 4.6, (196, 118, 84), (122, 58, 56))
    root([(9, 9), (17, 14), (22, 28)], 4.8, (228, 166, 88), (150, 88, 48))
    for a, b in (((8, 12), (12, 9)), ((12, 15), (16, 12)), ((16, 20), (19, 17)), ((20, 15), (17, 13))): d.line([a, b], fill=(74, 40, 34, 255))
    for x, y in ((7, 5), (10, 4), (25, 4), (28, 6)): d.line([(9 if x < 15 else 25, 7), (x, y)], fill=(112, 122, 92, 255))
    finish(i, 'baked_roots', (46, 26, 26), 13, 6)


def hearth_stew():
    i = new(); d = ImageDraw.Draw(i)
    ball(i, 15.5, 16, 13.5, 12.5, (150, 104, 74), (52, 32, 34))
    d.rectangle([0, 0, 31, 14], fill=(0, 0, 0, 0))
    d.ellipse([2, 10, 29, 20], fill=(176, 126, 88, 255)); d.ellipse([4, 11, 27, 19], fill=(150, 66, 32, 255)); d.ellipse([5, 12, 26, 18], fill=(208, 104, 44, 255))
    for x, y, c in ((8, 13, (238, 180, 92)), (15, 12, (126, 146, 88)), (20, 14, (240, 190, 104)), (13, 15, (150, 70, 52)), (18, 16, (238, 180, 92))):
        d.rectangle([x, y, x + 2, y + 1], fill=c + (255,))
    for x in (10, 16, 22):                         # steam
        d.line([(x, 8), (x + 1, 6), (x, 4), (x + 1, 2)], fill=(214, 206, 200, 150))
    d.line([(10, 23), (21, 23)], fill=(222, 150, 74, 255)); d.line([(12, 25), (19, 25)], fill=(120, 74, 52, 255))
    finish(i, 'hearth_stew', (34, 20, 24), 14, 5)


def smoked_meat():
    i = new(); d = ImageDraw.Draw(i)
    d.line([(21, 21), (27, 27)], fill=(226, 214, 194, 255), width=4); d.ellipse([25, 23, 29, 27], fill=(238, 228, 210, 255)); d.ellipse([23, 26, 27, 30], fill=(206, 192, 172, 255))
    ball(i, 13.5, 13.5, 11, 11, (190, 92, 66), (66, 24, 30))
    ball(i, 19, 19, 6, 6, (142, 60, 48), (58, 22, 28))
    ball(i, 11.5, 11.5, 6, 6, (232, 146, 116), (170, 74, 62)); d.ellipse([10, 10, 13, 13], fill=(244, 222, 196, 255))
    for a in ((19, 7, 23, 11), (18, 11, 23, 16), (6, 19, 10, 23), (11, 19, 16, 24)): d.line(a, fill=(48, 20, 24, 255))
    finish(i, 'smoked_meat', (36, 14, 20), 15, 6)


def sun_comb():
    i = new(); d = ImageDraw.Draw(i)
    d.polygon([(3, 11), (10, 3), (22, 3), (29, 11), (29, 21), (22, 28), (10, 28), (3, 21)], fill=(178, 104, 34, 255))
    for x, y in ((12, 9), (20, 9), (8, 16), (16, 16), (24, 16), (12, 23), (20, 23)):      # open cells, brightest in the middle
        hot = math.hypot(x - 16, y - 16) / 11
        d.polygon([(x - 1, y - 3), (x + 1, y - 3), (x + 3, y - 1), (x + 3, y + 1), (x + 1, y + 3), (x - 1, y + 3), (x - 3, y + 1), (x - 3, y - 1)],
                  fill=(255, int(236 - 64 * hot), int(150 - 100 * hot), 255))
        d.line([(x - 1, y - 2), (x - 2, y - 1)], fill=(255, 250, 214, 255))
    d.line([(12, 24), (12, 29)], fill=(255, 186, 66, 255), width=2); d.line([(21, 24), (21, 30)], fill=(255, 200, 90, 255), width=2)
    finish(i, 'sun_comb', (92, 46, 14), 16, 5)


def light_shard():
    """A long splinter of daylight, thrown like a spear, with two chips that broke off."""
    i = new()
    facets(i, ((255, 214, 104), [(28, 2), (23, 14), (12, 22), (17, 11)]), ((255, 246, 196), [(28, 2), (17, 11), (9, 18), (12, 22), (20, 13)]),
           ((236, 160, 52), [(28, 2), (23, 14), (14, 24), (12, 22), (21, 13)]), ((255, 228, 140), [(9, 18), (12, 22), (3, 29)]), ((214, 132, 38), [(12, 22), (14, 24), (3, 29)]),
           ((255, 236, 160), [(9, 4), (12, 8), (9, 12), (7, 8)]), ((240, 176, 66), [(9, 4), (12, 8), (9, 12)]),
           ((255, 226, 140), [(24, 19), (27, 22), (23, 27), (21, 23)]), ((226, 150, 50), [(24, 19), (27, 22), (23, 27)]))
    d = ImageDraw.Draw(i)
    d.line([(27, 4), (13, 20)], fill=(255, 255, 240, 255))
    sparkle(i, 20, 9); finish(i, 'light_shard', (126, 70, 14), 21, 5)


def dark_shard():
    """A hooked thorn of black glass, a violet edge, a crack that is lit from inside."""
    i = new()
    facets(i, ((30, 18, 46), [(7, 30), (4, 21), (6, 12), (13, 5), (24, 2), (29, 5), (22, 8), (18, 13), (18, 19), (22, 25), (17, 30)]),
           ((58, 36, 88), [(6, 12), (13, 5), (24, 2), (29, 5), (18, 7), (12, 13)]), ((14, 8, 24), [(12, 13), (18, 7), (22, 8), (18, 13), (18, 19), (14, 22)]),
           ((44, 26, 68), [(7, 30), (4, 21), (6, 12), (12, 13), (14, 22), (12, 30)]), ((20, 11, 32), [(14, 22), (18, 19), (22, 25), (17, 30), (12, 30)]),
           ((66, 42, 100), [(24, 14), (29, 18), (25, 21)]))
    d = ImageDraw.Draw(i)
    d.line([(6, 12), (13, 5), (24, 2), (28, 4)], fill=(150, 104, 214, 255)); d.line([(4, 21), (6, 12)], fill=(112, 72, 172, 255))
    d.line([(9, 27), (11, 22), (9, 18), (13, 14), (14, 10)], fill=(206, 96, 255, 255)); d.line([(11, 22), (15, 24)], fill=(168, 66, 232, 255))
    for x, y in ((11, 21), (9, 18), (13, 14)): i.putpixel((x, y), (248, 208, 255, 255))
    finish(i, 'dark_shard', (6, 3, 12), 22, 4)


def smoldering_ember():
    """A round lump of coal, cracked and hot inside, one small tongue of fire and two sparks: the coal the small light sits on."""
    i = new(); px = i.load()
    d = ImageDraw.Draw(i)
    d.polygon([(12, 13), (13, 7), (17, 2), (17, 7), (21, 9), (20, 14)], fill=(232, 88, 24, 255)); d.polygon([(14, 13), (15, 9), (17, 6), (19, 11), (18, 14)], fill=(255, 196, 74, 255))
    for y in range(32):
        for x in range(32):
            dx, dy = (x - 15.5) / 11.8, (y - 20.5) / 9.3
            a = math.atan2(dy, dx); r = math.hypot(dx, dy) * (1 + .05 * math.sin(a * 5 + 1) + .04 * math.sin(a * 9))
            if r < 1:
                lit = max(0, min(1, .52 - dx * .32 - dy * .46))
                px[x, y] = tuple(int(p + (q - p) * lit) for p, q in zip((26, 14, 14), (112, 74, 62))) + (255,)
    for path in ([(6, 18), (10, 20), (13, 17), (17, 20), (22, 17), (26, 19)], [(10, 20), (11, 25), (15, 28)], [(17, 20), (19, 25), (24, 25)], [(13, 17), (14, 13)]):
        d.line(path, fill=(226, 76, 20, 255), width=2)
        d.line(path, fill=(255, 184, 66, 255))
    for x, y in ((10, 20), (17, 20), (19, 25)): px[x, y] = (255, 244, 190, 255)
    for x, y in ((8, 6), (24, 4)): px[x, y] = px[x, y + 1] = (255, 176, 60, 255)
    finish(i, 'smoldering_ember', (30, 12, 10), 23, 6)


def dark_blade():
    """A curved blade of night with a lit edge, brass guard, wrapped grip."""
    i = new()
    facets(i, ((26, 15, 42), [(11, 18), (17, 10), (25, 3), (30, 1), (29, 7), (23, 15), (14, 21)]), ((62, 38, 96), [(11, 18), (17, 10), (25, 3), (30, 1), (20, 12), (13, 19)]),
           ((92, 60, 34), [(3, 27), (9, 20), (12, 23), (5, 30)]))
    d = ImageDraw.Draw(i)
    d.line([(30, 2), (29, 7), (23, 15), (14, 21)], fill=(196, 112, 255, 255)); d.line([(28, 8), (23, 14)], fill=(246, 214, 255, 255))
    d.line([(15, 17), (19, 12), (18, 10)], fill=(150, 70, 220, 255)); d.line([(21, 11), (25, 6)], fill=(150, 70, 220, 255))
    d.line([(7, 15), (17, 25)], fill=(222, 168, 82, 255), width=3); d.line([(6, 15), (16, 25)], fill=(255, 224, 146, 255))
    for k in range(3): d.line([(5 + k * 2, 25 - k * 2), (8 + k * 2, 28 - k * 2)], fill=(48, 28, 20, 255))
    d.rectangle([2, 27, 5, 30], fill=(214, 160, 78, 255)); i.putpixel((3, 28), (206, 120, 255, 255)); i.putpixel((4, 28), (206, 120, 255, 255))
    facets(i, ((190, 100, 250), [(12, 18), (14, 20), (12, 22), (10, 20)])); i.putpixel((12, 19), (252, 226, 255, 255))
    finish(i, 'dark_blade', (8, 4, 16), 31, 4)


def core_key():
    """A heavy brass key; its head is a small Core held in a broken ring, its teeth are lit."""
    i = new(); d = ImageDraw.Draw(i)
    d.line([(15, 15), (27, 27)], fill=(196, 142, 66, 255), width=4); d.line([(15, 14), (27, 26)], fill=(250, 212, 128, 255))
    for x, y in ((21, 25), (25, 29)): d.line([(x + 1, y - 2), (x - 3, y + 2)], fill=(206, 152, 72, 255), width=3); d.rectangle([x - 4, y + 1, x - 3, y + 2], fill=(214, 134, 255, 255))
    for y in range(32):
        for x in range(32):
            dx, dy = x - 10.5, y - 10.5; r = math.hypot(dx, dy); lit = -(dx + dy) / (r * 1.42 + .01)
            if 6.4 < r < 9.2:
                k = .74 + .26 * lit; i.putpixel((x, y), (int(224 * k), int(166 * k), int(80 * k), 255))
                if abs((math.atan2(dy, dx) / (math.pi / 2)) % 1 - .5) < .09: i.putpixel((x, y), (84, 54, 34, 255))
            elif r <= 4.6:
                k = max(0, min(1, r / 4.6 - lit * .25)); i.putpixel((x, y), (255, int(248 - 110 * k), int(206 - 150 * k), 255))
    facets(i, ((250, 212, 128), [(14, 12), (17, 15), (15, 17), (12, 14)]))
    sparkle(i, 9, 9); finish(i, 'core_key', (58, 32, 20), 32, 5)


def relic_warm_heart():
    """A cold stone heart split open: warm inside, a brass band keeps the halves together."""
    i = new(); px = i.load(); d = ImageDraw.Draw(i)
    for y in range(32):
        for x in range(32):
            u, v = (x - 15.5) / 11.2, (15 - y) / 11.2 + .12
            if (u * u + v * v - 1) ** 3 - u * u * v ** 3 < 0:
                k = max(0, min(1, .5 + u * .3 - v * .4)); px[x, y] = tuple(int(a + (b - a) * k) for a, b in zip((150, 74, 66), (54, 20, 28))) + (255,)
    crack = [(17, 7), (14, 11), (18, 15), (14, 19), (16, 25)]
    d.line(crack, fill=(234, 84, 26, 255), width=5); d.line(crack, fill=(255, 176, 62, 255), width=3); d.line(crack, fill=(255, 248, 204, 255))
    d.line([(6, 18), (12, 21), (19, 21), (26, 17)], fill=(222, 168, 82, 255), width=2); d.line([(6, 17), (12, 20), (19, 20), (26, 16)], fill=(255, 222, 146, 255))
    d.line([(8, 9), (10, 7)], fill=(226, 156, 136, 255), width=2)
    finish(i, 'relic_warm_heart', (32, 10, 14), 33, 5)


def relic_dusk_eye():
    """An eye of dusk under heavy brass lids, a slit pupil, one drop below."""
    i = new(); px = i.load(); d = ImageDraw.Draw(i)
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 14.5
            lid = 9.6 * (1 - (abs(dx) / 14.6) ** 2)
            r = math.hypot(dx, dy)
            if abs(dy) < lid:
                px[x, y] = (226, 172, 86, 255) if dy < 0 else (166, 112, 52, 255)
                if abs(dy) < lid - 2.6:
                    px[x, y] = (58, 36, 92, 255) if dy < 0 else (92, 62, 140, 255)
                    if r < 6.2: k = r / 6.2; px[x, y] = (int(255 - 60 * k), int(214 - 140 * k), int(110 + 110 * k), 255)
                    if abs(dx) < 1.7 - abs(dy) * .24: px[x, y] = (14, 6, 22, 255)
    d.rectangle([11, 11, 12, 12], fill=(255, 255, 240, 255))
    for x, t in ((6, 7), (11, 3), (16, 2), (20, 3), (25, 7)): d.line([(x, t), (x + (x - 15.5) * -.12, t + 3)], fill=(250, 206, 120, 255))
    facets(i, ((190, 112, 246), [(16, 25), (18, 28), (16, 30), (14, 28)])); px[15, 28] = (244, 214, 255, 255)
    finish(i, 'relic_dusk_eye', (34, 18, 34), 34, 4)


def relic_dawn_shard():
    """A sliver of sunrise in a brass claw, on a cord."""
    i = new(); d = ImageDraw.Draw(i)
    d.arc([8, 0, 23, 13], 175, 365, fill=(150, 96, 60, 255), width=2)
    facets(i, ((255, 206, 128), [(16, 9), (10, 15), (16, 30)]), ((255, 140, 104), [(16, 9), (22, 15), (16, 30)]), ((255, 248, 214), [(16, 9), (13, 15), (16, 24), (18, 14)]), ((226, 92, 116), [(22, 15), (16, 30), (19, 17)]))
    d.line([(9, 12), (12, 10), (16, 8), (20, 10), (23, 12)], fill=(224, 168, 80, 255), width=3); d.line([(9, 11), (16, 7), (23, 11)], fill=(255, 226, 150, 255))
    d.line([(9, 12), (9, 17), (11, 20)], fill=(206, 150, 70, 255), width=2); d.line([(23, 12), (23, 17), (21, 20)], fill=(160, 106, 48, 255), width=2)
    for a, b in ((4, 22), (27, 24), (26, 6)): i.putpixel((a, b), (255, 220, 140, 255)); i.putpixel((a, b + 1), (255, 220, 140, 255))
    sparkle(i, 15, 14); finish(i, 'relic_dawn_shard', (92, 36, 34), 35, 4)


def relic_ash_feather():
    """A feather of ash that has not finished burning: its edge still glows."""
    i = new(); d = ImageDraw.Draw(i)
    facets(i, ((112, 106, 112), [(29, 2), (28, 11), (22, 19), (12, 25), (9, 23), (12, 14), (19, 6)]), ((176, 170, 172), [(29, 2), (19, 6), (12, 14), (9, 23), (18, 14)]))
    for a in ([(12, 17), (8, 14)], [(16, 10), (13, 7)], [(23, 18), (26, 20)], [(17, 22), (20, 25)]): d.line(a, fill=(140, 134, 138, 255), width=2)
    for k in range(5): d.line([(12 + k * 3.4, 21 - k * 3.6), (11 + k * 3.2, 15 - k * 2.9)], fill=(138, 130, 136, 255)); d.line([(12 + k * 3.4, 21 - k * 3.6), (18 + k * 2.6, 21 - k * 3.2)], fill=(78, 72, 82, 255))
    d.line([(3, 29), (12, 20), (28, 3)], fill=(236, 226, 214, 255))
    d.line([(28, 11), (22, 19), (13, 25)], fill=(232, 88, 28, 255), width=2); d.line([(28, 10), (22, 18), (14, 24)], fill=(255, 190, 84, 255))
    for x, y in ((27, 22), (23, 26), (29, 17), (18, 29)): i.putpixel((x, y), (255, 160, 60, 255))
    finish(i, 'relic_ash_feather', (38, 32, 38), 36, 6)


def siege_beacon():
    """A spiked iron torch with violet fire: planted in the ground, it calls the Citadel out."""
    i = new(); d = ImageDraw.Draw(i)
    facets(i, ((120, 50, 200), [(10, 13), (8, 7), (12, 9), (15, 1), (18, 7), (22, 4), (22, 13)]), ((206, 120, 255), [(12, 13), (12, 10), (15, 5), (18, 10), (20, 9), (19, 13)]), ((250, 224, 255), [(14, 13), (15, 9), (17, 13)]))
    d.polygon([(7, 12), (24, 12), (20, 19), (11, 19)], fill=(60, 56, 72, 255)); d.polygon([(7, 12), (13, 12), (13, 19), (11, 19)], fill=(98, 92, 114, 255))
    d.line([(6, 12), (25, 12)], fill=(222, 168, 82, 255), width=2); d.line([(6, 11), (25, 11)], fill=(255, 222, 146, 255))
    for x, s in ((6, -1), (25, 1)): d.line([(x, 12), (x + s * 2, 8)], fill=(132, 124, 150, 255), width=2)
    d.rectangle([14, 19, 17, 26], fill=(60, 56, 72, 255)); d.line([(14, 19), (14, 26)], fill=(110, 104, 128, 255)); d.rectangle([12, 21, 19, 22], fill=(214, 158, 76, 255))
    d.polygon([(13, 26), (18, 26), (16, 31), (15, 31)], fill=(98, 92, 114, 255))
    d.rectangle([15, 15, 16, 17], fill=(206, 120, 255, 255))
    finish(i, 'siege_beacon', (18, 12, 26), 37, 4)


def sphere():
    """A glass ball with slow mist inside, on three brass claws."""
    i = new(); px = i.load(); d = ImageDraw.Draw(i)
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 13.5; r = math.hypot(dx, dy)
            if r < 11.6:
                a = math.atan2(dy, dx) + r * .42; k = max(0, min(1, .5 + .5 * math.sin(a * 2) - (r / 11.6 - .5) * .5))
                px[x, y] = tuple(int(p + (q - p) * k) for p, q in zip((44, 58, 110), (190, 226, 246))) + (255,)
                if r > 10.4: px[x, y] = (150, 186, 226, 255) if dx + dy < 0 else (34, 40, 84, 255)
    d.arc([7, 5, 24, 22], 195, 250, fill=(255, 255, 255, 255), width=2)
    for x, y in ((20, 17), (12, 18), (17, 8)): px[x, y] = (255, 240, 190, 255)
    d.line([(6, 27), (25, 27)], fill=(222, 168, 82, 255), width=3); d.line([(6, 26), (25, 26)], fill=(255, 224, 148, 255))
    for l in ([(5, 27), (4, 20), (6, 18)], [(26, 27), (27, 20), (25, 18)], [(15, 27), (15, 22), (16, 21)]): d.line(l, fill=(214, 158, 76, 255), width=2)
    d.line([(8, 29), (23, 29)], fill=(140, 94, 44, 255), width=2)
    finish(i, 'sphere', (22, 22, 46), 38, 3)


def strange_candle():
    """A leaning candle in a pool of its own wax, in four states."""
    for name, top, fire in (('full', 10, 7), ('low', 10, 4), ('out', 10, 0), ('stub', 23, 3)):
        i = new(); d = ImageDraw.Draw(i)
        d.polygon([(5, 27), (9, 24), (22, 24), (27, 27), (23, 30), (8, 30)], fill=(196, 172, 128, 255)); d.line([(8, 25), (22, 25)], fill=(236, 218, 180, 255))
        for x, c in zip(range(11, 21), ((250, 238, 206), (246, 230, 194), (240, 222, 184), (232, 212, 172), (224, 202, 160), (214, 190, 148), (202, 176, 134), (190, 162, 120), (174, 146, 106), (156, 128, 92))):
            d.line([(x, top + (x % 3 == 0)), (x, 27)], fill=c + (255,))
        for x, y in ((12, 17), (17, 20), (19, 15)):
            if y > top: d.line([(x, y), (x, y + 5)], fill=(252, 242, 214, 255))
        d.line([(15, top - 2), (15, top)], fill=(48, 34, 30, 255), width=2)
        if fire:
            if name != 'out': d.rectangle([11, top, 20, top + 2], fill=(255, 196, 112, 255))
            y = top - 2
            d.polygon([(12, y), (13, y - fire * .6), (15.5, y - fire), (18, y - fire * .55), (19, y), (15.5, y + 1)], fill=(255, 150, 50, 255))
            d.polygon([(14, y), (15.5, y - fire * .62), (17, y)], fill=(255, 238, 176, 255))
        else: d.line([(15, 6), (16, 4), (15, 2)], fill=(120, 116, 122, 255))
        finish(i, 'strange_candle_' + name, (52, 32, 22), 41, 4)


for f in (strange_candle, dark_blade, core_key, relic_warm_heart, relic_dusk_eye, relic_dawn_shard, relic_ash_feather, siege_beacon, sphere,
          light_shard, dark_shard, smoldering_ember, star_glass, echo_crystal, dawn_prism, core_lens, lumen_resin, ash_thread, dusk_dust,
          ash_loaf, ember_fruit, baked_roots, hearth_stew, smoked_meat, sun_comb): f()
