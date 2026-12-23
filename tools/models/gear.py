"""Tools, weapons and metals, 32x32. Every tier has a shape of its own: iron is forged plate with an ember seam from the
Core, diamond is raw crystal held in brass claws. Handles are ash wood wound with cord. Run: python3 tools/models/gear.py"""
import os, random, zlib
from PIL import Image, ImageDraw
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld', 'textures', 'item', 'gear')
S = 4                                             # drawn larger, then each pixel takes its commonest colour
K = .70711
WOOD, CORD, BRASS = ['2e221d', '4d3a30', '6d5545', '8d7360'], ['5a4a44', '8c7a70'], ['3e2a16', '7c5726', 'b98a42', 'ecc87e']
IRON = ['2f3036', '565961', '888c95', 'b9bdc4', 'e9ecef']
CRYSTAL = ['104852', '23828e', '49bcc0', '98ece4', 'f0fffb']
EMBER = ['a83c14', 'f08030', 'ffd488']
rgb = lambda s: tuple(int(s[k:k + 2], 16) for k in (0, 2, 4))


class Icon:
    """Points are given as (a, b): a runs up the handle to the top right, b across it to the bottom right."""
    def __init__(self, flat=False):
        self.i = Image.new('RGBA', (32 * S, 32 * S), (0, 0, 0, 0)); self.d = ImageDraw.Draw(self.i); self.flat = flat

    def at(self, p):
        a, b = p
        return (a * S, b * S) if self.flat else ((16 + (a + b) * K) * S, (16 + (b - a) * K) * S)

    def poly(self, c, *pts): self.d.polygon([self.at(p) for p in pts], fill=rgb(c) + (255,)); return self
    def line(self, c, w, *pts): self.d.line([self.at(p) for p in pts], fill=rgb(c) + (255,), width=int(w * S)); return self

    def save(self, name, line='17141a', grain=5):
        r, src, out = random.Random(zlib.crc32(name.encode())), self.i.load(), Image.new('RGBA', (32, 32), (0, 0, 0, 0))
        px = out.load()
        for y in range(32):
            for x in range(32):
                n = {}
                for v in range(S):
                    for u in range(S): c = src[x * S + u, y * S + v]; n[c] = n.get(c, 0) + 1
                if sum(k for c, k in n.items() if c[3]) * 2 >= S * S:
                    c = max((c for c in n if c[3]), key=n.get); g = r.randint(-grain, grain)
                    px[x, y] = tuple(max(0, min(255, q + g)) for q in c[:3]) + (255,)
        s = out.copy().load()
        for y in range(32):
            for x in range(32):
                if not s[x, y][3] and any(0 <= x + a < 32 and 0 <= y + b < 32 and s[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): px[x, y] = rgb(line) + (255,)
        os.makedirs(OUT, exist_ok=True); out.save(os.path.join(OUT, name + '.png'))


def handle(i, top, bottom=-18.5):
    i.poly(WOOD[1], (bottom, -1.5), (top, -1.3), (top, 1.3), (bottom, 1.5)).poly(WOOD[3], (bottom, -1.5), (top, -1.3), (top, -.3), (bottom, -.4))
    i.poly(WOOD[0], (bottom, .9), (top, .8), (top, 1.4), (bottom, 1.6))
    for a in (-14, -11.8, -9.6): i.poly(CORD[0], (a, -1.9), (a + 1.3, -1.9), (a + 1.9, 1.9), (a + .6, 1.9)).poly(CORD[1], (a, -1.9), (a + 1.3, -1.9), (a + 1.5, -.3), (a + .3, -.3))
    i.poly(BRASS[1], (bottom - 1, -1.9), (bottom + 1.6, -1.9), (bottom + 1.6, 1.9), (bottom - 1, 1.9)).poly(BRASS[2], (bottom - 1, -1.9), (bottom + 1.6, -1.9), (bottom + 1.6, -.4), (bottom - 1, -.4))


def iron_pickaxe():
    i = Icon(); handle(i, 12)
    for s in (-1, 1):                              # two forged beaks, a flat bevel above and a dark one below
        up, lo = (IRON[4], IRON[2]) if s < 0 else (IRON[3], IRON[1])
        i.poly(lo, (12.5, 0), (11.2, 6 * s), (7.6, 11.5 * s), (2.4, 15 * s), (5.2, 9.6 * s), (6.8, 5.4 * s), (6.6, 0))
        i.poly(up, (12.5, 0), (11.2, 6 * s), (7.6, 11.5 * s), (2.4, 15 * s), (6.8, 10 * s), (9, 5.6 * s), (9.6, 0))
        i.line(EMBER[1], .9, (9.3, 3.6 * s), (8.6, 6.4 * s), (6.9, 9.6 * s))
    i.poly(IRON[1], (13.6, -2.8), (13.6, 2.8), (5.6, 2.8), (5.6, -2.8)).poly(IRON[3], (13.6, -2.8), (13.6, .4), (5.6, .4), (5.6, -2.8))
    i.poly(EMBER[0], (11.2, 0), (9.6, 1.6), (8, 0), (9.6, -1.6)).poly(EMBER[2], (10.4, 0), (9.6, .8), (8.8, 0), (9.6, -.8))
    i.save('iron_pickaxe')


def diamond_pickaxe():
    i = Icon(); handle(i, 10)
    for s in (-1, 1):                              # long shards, each broken off at its own angle
        for x, y in (((9.8, 1), (13.6, 6.4)), ((9, 3), (9.8, 11.4)), ((7.6, 4), (1.4, 14.6))):
            (a, b), (c, e) = x, y; w = 1.9; m = ((a + c * 1.1) / 2.1, (b + e * 1.1) / 2.1); n = ((e - b), -(c - a)); q = (n[0] ** 2 + n[1] ** 2) ** .5; n = (n[0] / q * w, n[1] / q * w)
            A, B, T = (a, b * s), (c, e * s), (m[0], m[1] * s)
            i.poly(CRYSTAL[3 if s < 0 else 2], A, (T[0] + n[0], T[1] + n[1] * s), B, T).poly(CRYSTAL[1 if s < 0 else 0], A, (T[0] - n[0], T[1] - n[1] * s), B, T)
            i.line(CRYSTAL[4], .8, T, B)
        i.poly(BRASS[2] if s < 0 else BRASS[1], (11.4, 0), (11, 3 * s), (8.6, 5.6 * s), (5, 6 * s), (6.6, 3.4 * s), (6.4, 0))
    i.poly(BRASS[1], (12, -2.4), (12, 2.4), (5, 2.2), (5, -2.2)).poly(BRASS[3], (12, -2.4), (12, -1), (5, -1), (5, -2.2))
    i.poly(CRYSTAL[2], (10.6, 0), (8.6, 1.7), (6.6, 0), (8.6, -1.7)).poly(CRYSTAL[4], (10.2, 0), (8.6, -.2), (7.4, 0), (8.6, -1.4))
    i.save('diamond_pickaxe', '0e1c22')


def hilt(i, wide):
    i.poly(WOOD[1], (-15.5, -1.4), (-7, -1.4), (-7, 1.4), (-15.5, 1.4))
    for a in (-14.4, -12.2, -10): i.poly(CORD[1], (a, -1.6), (a + 1.2, -1.6), (a + 1.6, 0), (a + .4, 0)).poly(CORD[0], (a + .4, 0), (a + 1.6, 0), (a + 2, 1.6), (a + .8, 1.6))
    i.poly(BRASS[1], (-19, 0), (-17, -2.3), (-14.8, 0), (-17, 2.3)).poly(BRASS[3], (-19, 0), (-17, -2.3), (-14.8, 0), (-17, -.2))
    for s in (-1, 1): i.poly(BRASS[2 if s < 0 else 1], (-7.8, 0), (-7.6, wide * .6 * s), (-4.4, wide * s), (-4.6, wide * .5 * s), (-4.4, 0))


def iron_sword():
    i = Icon()
    i.poly(IRON[4], (-5, 0), (-5, -2.4), (-1, -2.9), (4, -2.3), (11, -3), (18.6, 0)).poly(IRON[2], (-5, 0), (-5, 2.4), (-1, 2.9), (4, 2.3), (11, 3), (18.6, 0))
    i.poly(IRON[3], (-5, -1.1), (11, -1.3), (16, 0), (-5, 0)).poly(IRON[1], (-5, 1.6), (4, 1.4), (11, 1.9), (17, .7), (11, 3), (4, 2.3), (-1, 2.9), (-5, 2.4))
    i.line(EMBER[0], 1.5, (-5, 0), (8, 0)).line(EMBER[1], .9, (-5, 0), (5, 0))     # the Core still glows in the groove
    hilt(i, 6.4); i.poly(EMBER[1], (-4.4, 0), (-6.1, 1.6), (-7.8, 0), (-6.1, -1.6)).poly(EMBER[2], (-5.2, 0), (-6.1, .8), (-7, 0), (-6.1, -.8))
    i.save('iron_sword')


def diamond_sword():
    i = Icon()
    for c, d, pts in ((1, 0, ((-5, 1), (2, 4.6), (7.5, 1.4))), (3, 2, ((-5, -1), (0, -4.8), (6, -1.2))), (2, 1, ((3, 1), (12, 4), (14, .6)))): i.poly(CRYSTAL[c], *pts).poly(CRYSTAL[d], pts[0], pts[1], ((pts[0][0] + pts[2][0]) / 2, pts[0][1]))
    i.poly(CRYSTAL[3], (-5, 0), (-5, -2), (7, -3.2), (18.8, 0)).poly(CRYSTAL[1], (-5, 0), (-5, 2), (9, 3), (18.8, 0)).poly(CRYSTAL[2], (-5, 0), (-5, 1), (9, 1.4), (18.8, 0))
    i.line(CRYSTAL[4], .9, (-4, -.2), (18, -.1)).poly(CRYSTAL[4], (7, -3.2), (10, -.4), (18.8, 0))
    hilt(i, 5); i.poly(BRASS[3], (-1.6, -3.4), (-5, -4.6), (-5, -2.2)).poly(BRASS[2], (-1.6, 3.4), (-5, 4.6), (-5, 2.2))
    i.poly(CRYSTAL[2], (-4.4, 0), (-6.1, 1.6), (-7.8, 0), (-6.1, -1.6)).poly(CRYSTAL[4], (-4.8, 0), (-6.1, -.2), (-7, 0), (-6.1, -1.2))
    i.save('diamond_sword', '0e1c22')


def raw_iron():
    i = Icon(True); O = ['47281d', '8a5f4a', 'b98c72', 'dbb69c', 'f6e0cd']
    # a broken lump: a light top, a dark side, the thin sheets of the ore showing on the break
    i.poly(O[2], (3, 17), (6, 9), (13, 4), (21, 5), (27, 11), (29, 20), (24, 27), (13, 28), (5, 24))
    i.poly(O[4], (6, 9), (13, 4), (21, 5), (17, 10), (9, 13)).poly(O[3], (3, 17), (6, 9), (9, 13), (8, 21), (5, 24)).poly(O[3], (21, 5), (27, 11), (22, 14), (17, 10))
    i.poly(O[1], (22, 14), (27, 11), (29, 20), (24, 27), (20, 22))
    for k in range(3): i.line(O[1], 1.2, (9, 16 + k * 4), (14, 14.4 + k * 4), (21, 16.6 + k * 3.4)); i.line(O[3], .9, (9, 17.4 + k * 4), (14, 15.8 + k * 4), (21, 18 + k * 3.4))
    for k in range(2): i.line(O[0], 1.2, (22.4, 18 + k * 4), (28, 15.4 + k * 4.4))
    i.line(EMBER[0], 1.7, (15, 10), (13, 15), (17, 19), (15, 27)).line(EMBER[1], 1, (13.4, 14), (16.6, 19), (15.6, 24)); i.save('raw_iron', '2a1812')


def iron_ingot():
    i = Icon(True)
    i.poly(IRON[1], (2, 18), (6, 24), (24, 17), (30, 21), (28, 14), (22, 9)).poly(IRON[4], (2, 17), (20, 8), (27, 12), (8, 21)).poly(IRON[3], (6, 17.4), (20, 10.4), (23.5, 12.4), (9, 19.4))
    i.poly(IRON[2], (8, 21), (27, 12), (30, 19), (11, 28)).poly(IRON[1], (2, 17), (8, 21), (11, 28), (4, 23)).poly(IRON[1], (10.4, 26), (29.4, 17), (30, 19), (11, 28))
    i.poly(EMBER[0], (12.4, 15.8), (15.6, 12.4), (18.4, 13), (15, 16.6)).poly(EMBER[1], (13.6, 15.4), (15.8, 13.2), (17.2, 13.4), (15, 15.8))   # the Keeper's stamp
    i.save('iron_ingot')


if __name__ == '__main__':
    for f in (iron_pickaxe, diamond_pickaxe, iron_sword, diamond_sword, raw_iron, iron_ingot): f()
