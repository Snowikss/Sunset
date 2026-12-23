"""Tools, weapons, metals and gems, 32x32, laid over the game's own pictures by name. Every tier has a shape of its own:
wood is a bent root, stone is chipped flakes tied on with cord, iron is forged plate with an ember seam from the Core, gold
is curled and carries a sun, diamond is raw crystal in brass claws, netherite is a black hook the Darkness has cracked.
Run: python3 tools/models/gear.py"""
import math, os, random, zlib
import numpy as np
from PIL import Image, ImageDraw
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'minecraft', 'textures', 'item')
S = 4                                             # drawn larger, then each pixel takes its commonest colour
K = .70711
WOOD, CORD, BRASS = ['2e221d', '4d3a30', '6d5545', '8d7360'], ['5a4a44', '8c7a70'], ['3e2a16', '7c5726', 'b98a42', 'ecc87e']
IRON = ['2f3036', '565961', '888c95', 'b9bdc4', 'e9ecef']
CRYSTAL = ['104852', '23828e', '49bcc0', '98ece4', 'f0fffb']
STRING = 'b8aca0'                                 # a bowstring gets no dark outline, or it turns into a rope in the hand
EMBER = ['a83c14', 'f08030', 'ffd488']
ROOT = ['3a2619', '5c3d28', '86603f', 'b48a5c', 'dcb988']
FLINT = ['2a292d', '474549', '69676b', '918f91', 'c2c0bd']
GOLD = ['6b3d0c', 'a8681a', 'dc9f2c', 'f8cd50', 'fff3ae']
NIGHT = ['0d0a11', '201a28', '3a3246', '5d526e', '9487a8']
VIOLET = ['5a2c90', 'a45cf0', 'e6c4ff']
COPPER = ['5c2a1c', '8f4429', 'c0633f', 'e08a5e', 'f8bd94']
rgb = lambda s: tuple(int(s[k:k + 2], 16) for k in (0, 2, 4))


class Icon:
    """Points are given as (a, b): a runs up the handle to the top right, b across it to the bottom right."""
    def __init__(self, flat=False, size=(32, 32), squeeze=True):
        self.w, self.h = size; self.flat, self.squeeze, self.org, self.clip = flat, squeeze, (0, 0), None
        self.i = Image.new('RGBA', (self.w * S, self.h * S), (0, 0, 0, 0)); self.d = ImageDraw.Draw(self.i)

    def at(self, p):
        a, b = p
        if self.flat: return (a + self.org[0]) * S, (b + self.org[1]) * S
        up = a - b
        if up > 15 and self.squeeze: up = 15 + (up - 15) * .6       # wide axe heads stay inside the picture
        return (16 + (a + b) * K) * S, (16 - up * K) * S

    def poly(self, c, *pts): self.d.polygon([self.at(p) for p in pts], fill=rgb(c) + (255,)); return self
    def line(self, c, w, *pts): self.d.line([self.at(p) for p in pts], fill=rgb(c) + (255,), width=int(w * S)); return self

    def plate(self, pal, pts, bevel=1.6, base=.55, chips=0.):
        """A solid piece: bevelled along its edges and lit from the top left. chips makes the faces uneven, as in broken stone."""
        q = [self.at(p) for p in pts]; w, n = self.w * S, self.h * S
        m = Image.new('L', (w, n), 0); ImageDraw.Draw(m).polygon(q, fill=255); m = np.array(m) > 0
        y, x = np.mgrid[0:n, 0:w].astype(float); d = np.full((n, w), 1e9)
        for (x1, y1), (x2, y2) in zip(q, q[1:] + q[:1]):
            dx, dy = x2 - x1, y2 - y1; t = np.clip(((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
            d = np.minimum(d, np.hypot(x - x1 - t * dx, y - y1 - t * dy))
        gy, gx = np.gradient(np.minimum(d, bevel * S)); lit = base + (gx + gy) * .3
        if chips:                                 # flat flakes: every spot takes the tone of its nearest centre
            r = np.random.default_rng(int(abs(sum(a * 7 + b * 13 for a, b in pts)) * 10)); c = r.random((26, 2)) * (w, n)
            k = np.argmin([(x - a) ** 2 + (y - b) ** 2 for a, b in c], 0); lit = lit + (r.random(26)[k] - .5) * chips
        c = np.array([rgb(v) for v in pal], np.uint8)[(np.clip(lit, 0, .99) * 5).astype(int)]
        a = np.array(self.i); a[m] = np.dstack([c, np.full((n, w), 255, np.uint8)])[m]
        self.i = Image.fromarray(a); self.d = ImageDraw.Draw(self.i); return self

    def save(self, name, line='17141a', grain=5, folder=OUT):
        r, src, out = random.Random(zlib.crc32(name.encode())), self.i.load(), Image.new('RGBA', (self.w, self.h), (0, 0, 0, 0))
        px, thin = out.load(), set()
        for y in range(self.h):
            for x in range(self.w):
                n = {}
                for v in range(S):
                    for u in range(S): c = src[x * S + u, y * S + v]; n[c] = n.get(c, 0) + 1
                if sum(k for c, k in n.items() if c[3]) * 2 >= S * S:
                    c = max((c for c in n if c[3]), key=n.get); thin |= {(x, y)} if c[:3] == rgb(STRING) else set(); g = r.randint(-grain, grain)
                    px[x, y] = tuple(max(0, min(255, q + g)) for q in c[:3]) + (255,)
        s = out.copy().load()
        for y in range(32 if line else 0):
            for x in range(32):
                if not s[x, y][3] and any(0 <= x + a < 32 and 0 <= y + b < 32 and s[x + a, y + b][3] and (x + a, y + b) not in thin for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): px[x, y] = rgb(line) + (255,)
        os.makedirs(folder, exist_ok=True); out.save(os.path.join(folder, name + '.png'))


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


def mirror(half): return half + [(a, -b) for a, b in reversed(half) if b]


def branch(i, top, pal=ROOT, cap=None):
    """A plain crooked stick, for the poor tiers; a dark wrapped one with a cap for the rich."""
    i.plate(pal, [(-19, -1.2), (-12, -1.7), (-4, -1.1), (top, -1.4), (top, 1.3), (-3, 1.6), (-11, 1.1), (-19, 1.6)], 1.3, .45)
    if cap:
        for a in (-14, -11, -8): i.poly(cap[1], (a, -1.8), (a + 1.2, -1.8), (a + 1.8, 1.8), (a + .6, 1.8))
        i.plate(cap, [(-20, 0), (-18.6, -2.2), (-16.4, -1.8), (-16.4, 1.8), (-18.6, 2.2)], 1.2)
    else: i.poly(pal[0], (-8, -.4), (-6.6, -1), (-5.6, .2), (-7, .6))


def ties(i, a, w=2.3):
    """Cord wound crosswise around a head."""
    for k in (0, 2.4): i.line(CORD[1], 1.2, (a + k, -w), (a + k + 2, w)); i.line(CORD[0], 1, (a + k + 2, -w), (a + k, w))


def ember(i, *pts): return i.line(EMBER[0], 1.7, *pts).line(EMBER[1], 1, *pts)
def rift(i, *pts): return i.line(VIOLET[0], 1.8, *pts).line(VIOLET[1], 1, *pts)
def sun(i, a, b, q):
    for r, c in ((q, GOLD[1]), (q * .8, GOLD[4]), (q * .5, EMBER[1])): i.poly(c, *[(a + r * math.cos(t * .5236), b + r * math.sin(t * .5236)) for t in range(12)])


# ---- wood: roots and carved boards
def wooden(kind):
    i = Icon()
    if kind == 'sword':
        i.plate(ROOT, [(-6, -2.2), (3, -2.8), (12, -2.2), (17.6, -.6), (15, 1.6), (6, 2.4), (-6, 2)], 1.4, .62); i.line(ROOT[1], .8, (-3, .2), (4, -.4), (12, .3))
        branch(i, -5); i.plate(ROOT, [(-7.6, -5.6), (-5, -5), (-4.4, 5), (-6.8, 5.8)], 1.2, .4); ties(i, -7.6, 1.8)
    else:
        if kind == 'shovel': i.plate(ROOT, mirror([(18.6, 0), (17, 3), (12, 4.4), (7, 3.6), (5, 1.4)]), 1.5, .62); i.line(ROOT[1], .9, (16, 0), (8, .4))
        branch(i, 12 if kind != 'shovel' else 7)
        if kind == 'pickaxe': i.plate(ROOT, [(11.6, -3), (9.8, -8), (4.6, -13.6), (6, -7.4), (7.4, -3), (7, 3), (5, 8), (1, 12.4), (7.8, 9.4), (11, 4), (12.6, 0)], 1.5, .6)
        if kind == 'axe': i.plate(ROOT, [(12.4, 1.6), (13.4, -3), (13, -9), (8.6, -11.4), (4, -9.6), (6, -3), (6.4, 1.6)], 1.6, .62); i.line(ROOT[1], .8, (11, -2), (9.6, -8)); i.line(ROOT[1], .8, (8, -2), (7, -7))
        if kind == 'hoe': i.plate(ROOT, [(12.8, 2), (13, -3), (10.4, -9), (4.6, -12), (7, -7.4), (9, -2.6), (8.8, 2)], 1.4, .6)
        ties(i, 7.4 if kind != 'shovel' else 3.6)
    i.save('wooden_' + kind, '1e130c')


# ---- stone: knapped flakes lashed to a split stick
def stone(kind):
    i = Icon()
    if kind == 'sword':
        i.plate(FLINT, [(-6, -2), (-3, -3.6), (0, -2.8), (3, -4), (6.4, -2.9), (10, -3.5), (14, -1.7), (18, .4), (13, 2.4), (10, 1.9), (6, 3.6), (3, 2.6), (-1, 3.5), (-6, 2)], 1.9, .55, .5)
        branch(i, -4); i.plate(ROOT, [(-6.8, -5), (-4.8, -5.2), (-4.6, 4.8), (-6.4, 5.2)], 1, .45); ties(i, -7.8, 1.9); ember(i, (1, -.4), (4, .5), (8, -.3))
    elif kind == 'shovel':
        i.plate(FLINT, [(18.4, -.6), (16.4, -3.4), (13, -4.2), (11, -5.2), (7, -4.2), (4.6, -2), (4.6, 2), (7.6, 4.4), (10, 4), (13, 4.8), (16.8, 2.6)], 1.9, .55, .5)
        branch(i, 7.4); ties(i, 4.2); ember(i, (15, 1), (12.4, -.6), (10, .6))
    else:
        branch(i, 13)
        if kind == 'pickaxe':
            i.plate(FLINT, [(12.6, -1.6), (11.8, -5), (9.6, -8), (7, -11.6), (2.2, -14.4), (4.4, -9.8), (5.2, -6), (6.6, -3.4), (6.6, 3), (5, 6.4), (4, 9.6), (.6, 13), (6.4, 11.2), (9, 8.4), (11.6, 4.4), (12.6, 1.4)], 1.7, .55, .5)
            ember(i, (9.4, -4), (8, -6.6), (6.6, -9.6))
        if kind == 'axe':
            i.plate(FLINT, [(12.4, 3.4), (13, -2), (14.6, -6), (13.4, -9.4), (10, -12), (5.4, -12.2), (1.6, -9.4), (3.4, -7), (5.2, -5.6), (6, -1), (6.6, 3.8), (9.4, 4.6)], 1.9, .55, .5)
            ember(i, (11.6, -5), (9, -6.4), (6.4, -9))
        if kind == 'hoe':
            i.plate(FLINT, [(12.8, 2.6), (13.4, -2), (12, -6), (9.4, -9), (3.4, -12.6), (5.6, -8), (7, -4.6), (8, 2.6)], 1.7, .55, .5); ember(i, (10.6, -4.4), (8.4, -7), (6.4, -9.4))
        ties(i, 7.4, 2.5)
    i.save('stone_' + kind, '161418')


def iron_more(kind):
    i = Icon()
    if kind == 'shovel':
        i.plate(IRON, mirror([(18.8, 0), (16, 3.8), (11, 4.9), (6.4, 4), (5, 1.6)]), 1.5, .7); handle(i, 8); i.plate(IRON, mirror([(10.4, 0), (8.4, 1.5), (4, 1.9)]), 1, .5); ember(i, (15.6, 0), (11.4, 0))
    else:
        handle(i, 13)
        if kind == 'axe':
            i.plate(IRON, [(12.4, 2.6), (12.6, -2.6), (15.2, -8), (12.4, -11.6), (7.6, -13), (2.6, -11.6), (-.4, -8), (5.4, -5.6), (6.4, -2.4), (6.4, 2.6), (9.4, 5.2)], 1.8, .66); ember(i, (11.6, -5.6), (9, -7.6), (5.6, -8.2))
        else: i.plate(IRON, [(12.6, 2.8), (13, -3), (11.4, -8), (8, -11.6), (2, -13.6), (5.8, -9), (7.8, -4), (7.4, 2.8)], 1.6, .66); ember(i, (10.4, -3.6), (9, -7), (6.4, -9.8))
        i.plate(IRON, [(13.6, -2.2), (13.6, 2.2), (6, 2.2), (6, -2.2)], 1.2, .5); i.poly(EMBER[1], (11, 0), (9.8, 1.2), (8.6, 0), (9.8, -1.2))
    i.save('iron_' + kind)


# ---- gold: everything curls, and there is a sun in the middle
def golden(kind):
    i = Icon(); dark = ['2a1712', '43241a', '603627', '7f4d38', '9c6a50']
    if kind == 'sword':
        i.plate(GOLD, [(-5, -1.8), (0, -3.4), (5, -1.9), (10, -3.4), (15, -1.6), (18.8, .4), (14, 2.2), (9.6, 1.6), (5, 3.4), (0, 1.8), (-5, 2)], 1.5, .64); i.line(EMBER[1], .8, (-2, -.5), (4, .5), (10, -.7))
        branch(i, -5, dark, GOLD)
        for s in (-1, 1): i.plate(GOLD, [(-7.4, 0), (-7, 4 * s), (-4.6, 6.8 * s), (-1.8, 6.2 * s), (-3.4, 5 * s), (-4.4, 3 * s), (-4, 0)], 1)
        sun(i, -5.6, 0, 2.6)
    elif kind == 'shovel':
        i.plate(GOLD, mirror([(19, 0), (16, 1.6), (15, 4.6), (10, 5.4), (6, 3.4), (7.4, 1.6)]), 1.5, .64); branch(i, 8, dark, GOLD); sun(i, 8.4, 0, 2.9)
    else:
        branch(i, 13, dark, GOLD)
        if kind == 'pickaxe':
            for s in (-1, 1): i.plate(GOLD, [(12, 0), (12.4, 5 * s), (9.6, 10 * s), (4, 13.4 * s), (.2, 12 * s), (1.2, 9.6 * s), (3.6, 10.8 * s), (6.6, 8 * s), (7.6, 4 * s), (7, 0)], 1.4, .62)
        if kind == 'axe': i.plate(GOLD, [(12, 2), (12, -3), (15.6, -6.4), (16, -8.8), (13.8, -9.4), (11, -12.4), (6, -13), (1.6, -10.6), (.4, -7), (2.4, -5.4), (3.6, -7), (6.4, -4.4), (6.6, 2)], 1.7, .62)
        if kind == 'hoe': i.plate(GOLD, [(12.4, 2.6), (13, -3), (11, -8.4), (6.4, -12), (1.4, -12), (.6, -9.6), (2.6, -8.6), (3.6, -10), (6.6, -7.6), (8, -3), (7.4, 2.6)], 1.4, .62)
        sun(i, 9.8, 0, 3.3)
    i.save('golden_' + kind, '34190a')


def shard(i, a, b, w):
    """One raw crystal from a to b."""
    dx, dy = b[0] - a[0], b[1] - a[1]; q = math.hypot(dx, dy); n = (dy / q * w, -dx / q * w); m = (a[0] + dx * .5, a[1] + dy * .5)
    p, o = (m[0] + n[0], m[1] + n[1]), (m[0] - n[0], m[1] - n[1])
    if p[1] - p[0] * 0 > o[1]: p, o = o, p
    i.poly(CRYSTAL[3], a, p, b, m).poly(CRYSTAL[1], a, o, b, m).line(CRYSTAL[4], .8, m, b)


def diamond_more(kind):
    i = Icon(); claws = [(12, -2.6), (12.4, 2.6), (5.6, 2.4), (5.6, -2.4)]
    handle(i, 12 if kind != 'shovel' else 6)
    if kind == 'shovel':
        shard(i, (6, -1.6), (15, -4.6), 2.3); shard(i, (6, 1.6), (15.6, 4.2), 2.3); shard(i, (5, 0), (19.4, 0), 3.2)
        i.plate(BRASS + ['ecc87e'], mirror([(9, 0), (8, 1.6), (10, 4), (6, 4), (3.4, 1.8)]), 1.1)
    else:
        if kind == 'axe':
            for b, w in (((15.4, -8.4), 2.2), ((11, -13), 2.8), ((5.4, -12.4), 2.6), ((.6, -8.4), 2)): shard(i, (9, -1), b, w)
            shard(i, (9, 1), (9.6, 6.2), 1.6)
        else:
            for a, b, w in (((10, -1), (12.6, -8), 1.7), ((9.4, -2), (8, -12), 2), ((8.6, -4), (1.8, -13), 1.9)): shard(i, a, b, w)
        i.plate(BRASS + ['ecc87e'], [(12.6, 2.4), (13, -2), (11, -5), (10, -2.6), (8.6, -5.4), (7.6, -2.8), (5.4, -4.6), (5.4, 2.4)], 1.1); i.poly(CRYSTAL[3], (10.6, 0), (9, 1.4), (7.4, 0), (9, -1.4)).poly(CRYSTAL[4], (10.2, 0), (9, 0), (9, -1.2))
    i.save('diamond_' + kind, '0e1c22')


# ---- netherite: hooks and barbs, black, with the Darkness showing through
def netherite(kind):
    i = Icon(); dark = ['120e14', '241c24', '3a2e36', '55454e', '6f5d66']
    if kind == 'sword':
        i.plate(NIGHT, [(-5, -2.4), (1, -3), (2.4, -5), (5, -3), (10, -3.6), (11.6, -5.2), (14, -2.8), (19, 1.6), (13, 2.2), (6, 2), (3.4, 4), (2, 2.4), (-5, 2.2)], 1.7, .5); rift(i, (-4, 0), (2, -.6), (5, .4), (10, -.8), (14, -.2))
        branch(i, -5, dark, NIGHT)
        for s in (-1, 1): i.plate(NIGHT, [(-7.6, 0), (-7.8, 3 * s), (-9.6, 6.8 * s), (-5.6, 4.8 * s), (-3.6, 2 * s), (-3.8, 0)], 1.1, .6)
        i.poly(VIOLET[1], (-4.6, 0), (-5.8, 1.3), (-7, 0), (-5.8, -1.3)).poly(VIOLET[2], (-5.2, 0), (-5.8, 0), (-5.8, -.9))
    elif kind == 'shovel':
        i.plate(NIGHT, mirror([(16, 0), (18.8, 2.6), (14, 4.6), (11, 4), (8.4, 6.2), (6.6, 3), (4.6, 1.6)]), 1.6, .5); branch(i, 7, dark, NIGHT); i.plate(NIGHT, mirror([(9.6, 0), (7.6, 1.8), (4, 2)]), 1, .6); rift(i, (15, 0), (12.6, .8), (10, -.4))
    else:
        branch(i, 13, dark, NIGHT)
        if kind == 'pickaxe':
            i.plate(NIGHT, [(14.4, 0), (12.6, -3), (13.4, -6), (10.4, -8.4), (6, -13), (-.6, -14.4), (3.6, -10), (5, -7), (3.8, -4.6), (6.6, -3), (6.6, 3), (3.8, 4.6), (5, 7), (3.6, 10), (-.6, 14.4), (6, 13), (10.4, 8.4), (13.4, 6), (12.6, 3)], 1.6, .5)
            for s in (-1, 1): rift(i, (9.6, 1.6 * s), (9.4, 5 * s), (7, 8 * s), (5.4, 11 * s))
        if kind == 'axe':
            i.plate(NIGHT, [(12.6, 2), (12, -3), (14.4, -6), (17, -7.4), (13.6, -10.8), (9.6, -10.4), (8, -13.4), (4, -12), (-2, -10.6), (2, -7.4), (3.4, -4.4), (6.4, -3), (6.4, 2), (7.6, 6), (10.4, 3.4)], 1.7, .5); rift(i, (9.8, -1), (9, -4.6), (11, -7), (12.4, -8.6)); rift(i, (9, -4.6), (5, -8.6))
        if kind == 'hoe': i.plate(NIGHT, [(12.6, 3), (14, -1), (12.6, -5), (13, -8), (9, -10), (4.6, -13.4), (-1.6, -13.6), (3, -9.6), (6.8, -5.4), (7.2, 3)], 1.6, .5); rift(i, (10, 0), (10, -4), (8, -8), (4.4, -11))
        i.poly(VIOLET[1], (11, 0), (9.6, 1.4), (8.2, 0), (9.6, -1.4)).poly(VIOLET[2], (10.4, 0), (9.6, 0), (9.6, -1))
    i.save('netherite_' + kind, '060409')


# ---- raw metals, ingots, gems: the same shapes as in the ores
def metals():
    def new(): return Icon(True)
    i = new()                                      # copper: a broken twig of metal, green at the tips
    for a, b, w in (((15, 28), (16, 17), 3.4), ((16, 18), (8, 9), 3), ((16, 18), (23, 8), 3), ((11, 13), (4, 15), 2.4), ((20, 13), (28, 15), 2.4), ((15, 22), (24, 25), 2.6), ((15, 24), (6, 24), 2.4)):
        dx, dy = b[0] - a[0], b[1] - a[1]; q = math.hypot(dx, dy); n = (-dy / q * w * .75, dx / q * w * .75); e = (b[0] + dx / q, b[1] + dy / q)
        i.plate(COPPER, [(a[0] + n[0], a[1] + n[1]), (b[0] + n[0], b[1] + n[1]), e, (b[0] - n[0], b[1] - n[1]), (a[0] - n[0], a[1] - n[1])], 1.6, .6)
    for x, y in ((7, 8), (24, 7), (4, 15), (28, 15), (25, 25), (5, 24)): i.plate(['1f4a40', '2f7062', '4b9c86', '7cc4aa', 'b8e6d0'], [(x + 2.7 * math.cos(t), y + 2.7 * math.sin(t)) for t in range(0, 7)], 1.3, .6)
    i.save('raw_copper', '2a130c')
    i = new()                                      # gold: grown together nuggets
    for x, y, q in ((6, 13, 3.4), (22, 7, 3.4), (26, 14, 3), (25, 23, 4.4), (7, 23, 3), (18, 19, 7.4), (11, 15, 5.4), (15, 27, 2.6)):
        i.plate(GOLD, [(x + q * math.cos(t * .6283), y + q * math.sin(t * .6283)) for t in range(10)], q * .6, .72)
    i.save('raw_gold', '3a200a')
    i = new(); i.plate(['0f0e12', '1c1b20', '2c2b31', '4a484f', '77757f'], [(4, 17), (8, 8), (15, 4), (24, 6), (29, 14), (26, 24), (17, 28), (7, 25)], 5, .45, .5); ember(i, (12, 9), (15, 14), (12, 19), (16, 25)); ember(i, (15, 14), (22, 17)); i.save('coal', '08070a')
    i = new(); i.plate(['120d0b', '241a16', '3a2b24', '574338', '7d6555'], [(3, 22), (6, 15), (22, 4), (28, 8), (28, 14), (11, 28), (5, 27)], 3.2, .5, .3)
    for k in (0, 5, 10): i.line('120d0b', 1, (8 + k, 17 - k * .72), (12 + k, 23 - k * .72))
    ember(i, (9, 23), (15, 18), (21, 13)); i.save('charcoal', '0a0605')
    i = new()                                      # diamond: two grown-together octahedra
    for x, y, w, h in ((13, 15, 9, 13), (23.5, 21, 5.6, 8)):
        i.poly(CRYSTAL[3], (x, y - h), (x - w, y), (x - w * .2, y + h * .12)).poly(CRYSTAL[2], (x, y - h), (x + w, y), (x - w * .2, y + h * .12)).poly(CRYSTAL[1], (x - w, y), (x, y + h), (x - w * .2, y + h * .12)).poly(CRYSTAL[0], (x + w, y), (x, y + h), (x - w * .2, y + h * .12))
        i.line(CRYSTAL[4], .9, (x, y - h + 1), (x - w * .2, y + h * .12), (x - w + 1, y))
    i.save('diamond', '08242a')
    i = new(); g = ['0a3c20', '146a38', '24a058', '5ed88a', 'd2ffdc']      # emerald: a six-sided pillar broken off below
    i.poly(g[3], (9, 11), (13, 13), (11, 28), (6, 25)).poly(g[2], (13, 13), (20, 12), (19, 29), (11, 28)).poly(g[1], (20, 12), (24, 8), (24, 25), (19, 29)).poly(g[4], (9, 11), (13, 5), (21, 3), (24, 8), (20, 12), (13, 13)).line(g[4], .8, (10.6, 14), (9, 24)); i.save('emerald', '062414')
    i = new(); q = ['5c4a48', '9a8480', 'cbb8b0', 'ece0d8', 'fffaf4']
    for a, b, w in (((14, 26), (6, 8), 3), ((18, 27), (27, 11), 3), ((16, 29), (16, 2), 4)): i.poly(q[4], (a[0] - w, a[1]), (b[0] - w, b[1] + 5), b, (b[0], b[1] + 6), a).poly(q[2], (a[0] + w, a[1]), (b[0] + w, b[1] + 5), b, (b[0], b[1] + 6), a)
    i.save('quartz', '2e2020')
    i = new()                                      # lapis: a cut eye of banded stone
    for r, c in ((13, '1b2f80'), (11.4, '4168d2'), (9.6, '1b2f80'), (8, '7fa2f4'), (6.2, '2a48ae'), (4.4, 'a8c4fc'), (2.4, 'f0d078')): i.poly(c, *[(16 + r * math.cos(t * .628) * (1.04 + .1 * math.sin(t * 2)), 16 + r * math.sin(t * .628) * .92) for t in range(10)])
    for x, y in ((9, 9), (23, 12), (21, 23), (8, 20)): i.poly('f0d078', (x, y), (x + 1, y), (x + 1, y + 1), (x, y + 1))
    i.save('lapis_lazuli', '0a1236')
    i = new(); q = ['3c0408', '720a10', 'b01418', 'e2342a', 'ffb0a0']      # redstone: a spill of glass drops
    for x, y, r in ((7, 23, 3.6), (25, 24, 3.4), (12, 17, 4.4), (21, 16, 5), (16, 25, 5), (14, 8, 3), (24, 8, 2.2), (5, 14, 1.8), (28, 15, 1.6)):
        i.plate(q, [(x + r * math.cos(t * .628), y + r * math.sin(t * .628)) for t in range(10)], r * .55, .62).poly('ff8048', (x, y), (x + r * .5, y), (x + r * .3, y + r * .5), (x, y + r * .4))
    i.save('redstone', '240206')
    i = new()                                      # copper is poured into a round cake
    i.plate(COPPER, [(16 + 13.4 * math.cos(t * .3927), 18.6 + 9 * math.sin(t * .3927)) for t in range(16)], 2.4, .3); i.plate(COPPER, [(16 + 13 * math.cos(t * .3927), 14.6 + 8.2 * math.sin(t * .3927)) for t in range(16)], 1.4, .68)
    i.plate(COPPER, [(16 + 8 * math.cos(t * .3927), 14.8 + 4.8 * math.sin(t * .3927)) for t in range(16)], 1, .5); i.poly('4b9c86', (24, 19), (28, 16), (28.6, 20), (25, 22)).poly('7cc4aa', (4, 17), (6, 20), (5, 22), (3.4, 20)); i.save('copper_ingot', '2a130c')
    i = new()                                      # gold: a stepped bar with a sun
    i.plate(GOLD, [(2, 21), (20, 11), (30, 16), (30, 20), (12, 30), (2, 25)], 1.4, .3); i.plate(GOLD, [(4, 17), (18, 8), (27, 12), (27, 15), (12, 24), (4, 20)], 1.2, .5); i.plate(GOLD, [(4, 17), (18, 8.6), (27, 12.6), (12, 21)], 1.1, .7)
    i.poly(EMBER[0], (12.4, 15.4), (16, 12), (20, 13.4), (16, 17.4)).poly(EMBER[2], (14, 15), (16, 13), (18.2, 13.8), (16, 16)); i.save('gold_ingot', '3a200a')
    i = new(); i.plate(NIGHT, [(2, 19), (8, 10), (21, 7), (30, 13), (28, 21), (13, 28), (4, 25)], 1.6, .35); i.plate(NIGHT, [(3.6, 18), (9, 10.6), (21, 8), (28.6, 13), (23, 19), (9, 22)], 1.6, .55); rift(i, (8, 19), (12, 15), (17, 16), (20, 11), (25, 12)); rift(i, (17, 16), (18, 24)); i.save('netherite_ingot', '060409')
    i = new(); i.plate(['1e1210', '38231e', '5a3c34', '7d5a4c', 'a98672'], [(4, 20), (6, 9), (12, 11), (17, 4), (22, 9), (29, 10), (24, 16), (27, 25), (17, 23), (11, 28)], 2, .5, .4); rift(i, (9, 13), (14, 17), (20, 14)); i.save('netherite_scrap', '0e0706')
    for n, p, o in (('iron_nugget', IRON, '17141a'), ('gold_nugget', GOLD, '3a200a')): i = new(); i.plate(p, [(9, 18), (11, 12), (17, 9), (23, 13), (22, 20), (15, 23)], 3, .66); i.save(n, o)


# ---- bow and crossbow: ash wood and horn, brass at the tips, the Core's ember in the grip. They shoot towards -b
def arrow(i, nock, tip):
    i.line(WOOD[0], 1.7, (.5, nock), (.5, tip)).line(WOOD[3], .9, (-.1, nock), (-.1, tip))
    for s in (-1, 1): i.poly(IRON[3 if s > 0 else 2], (0, nock - .6), (1.9 * s, nock + .6), (1.9 * s, nock - 3), (0, nock - 4.6))
    i.plate(FLINT, [(0, tip - 3.6), (2.7, tip + 1.6), (0, tip + .8), (-2.7, tip + 1.6)], .9, .8)


def bow(name, pull):
    i = Icon(squeeze=False); tip, back = 18 - pull * 1.3, .4 + pull * 1.5
    nock = back + (0, 5, 7.5, 10)[pull]
    i.line(STRING, 1.3, (tip, back), (0, nock), (-tip, back))
    for s in (-1, 1):
        i.plate(ROOT, [(0, -9.8), (6 * s, -9.4), (12 * s, -6.6 + pull * .5), ((tip + 1.4) * s, back - .8), ((tip - .6) * s, back + 1), (11 * s, -3.8 + pull * .5), (6 * s, -6.4), (0, -7)], 1.2, .5)
        i.plate(['5c4a48', '9a8480', 'cbb8b0', 'ece0d8', 'fffaf4'], [(5 * s, -10), (12.4 * s, -7 + pull * .5), (tip * s, back - 1.6), (12 * s, -5.8 + pull * .5), (6 * s, -8.6)], .8, .5)
        i.plate(BRASS + ['ecc87e'], [((tip - 2) * s, back - 2.6), ((tip + 1.6) * s, back - 1), ((tip + .4) * s, back + 1.4), ((tip - 3) * s, back - .6)], .9)
        i.line(CORD[0], 1.1, (7.4 * s, -9.8), (7.8 * s, -5.6)); i.line(CORD[1], .8, (8.6 * s, -9.4), (9 * s, -5.2))
    i.plate(BRASS + ['ecc87e'], [(-4, -10.6), (4, -10.6), (4.4, -6.4), (-4.4, -6.4)], 1.1); i.poly(EMBER[1], (0, -10), (1.5, -8.5), (0, -7), (-1.5, -8.5)).poly(EMBER[2], (0, -9.4), (.7, -8.6), (0, -8), (-.7, -8.6))
    if pull: arrow(i, nock, nock - 20)
    i.save(name)


def crossbow(name, pull, load=None):
    i = Icon(squeeze=False); nock = (-2.6, 1, 4.6, 8)[pull]; tip, back = 16 - pull * .7, -1.6 + pull * .7
    i.plate(ROOT, [(-2.6, -9), (2.6, -9), (3, 6), (2, 10), (2.6, 18), (-2.6, 18), (-2, 10), (-3, 6)], 1.4, .4)
    i.line(WOOD[0], 1.2, (0, -8), (0, 8)); i.plate(BRASS + ['ecc87e'], [(-2.9, 16), (2.9, 16), (2.4, 19.4), (-2.4, 19.4)], 1)
    for s in (-1, 1):
        i.plate(IRON, [(0, -11), (7 * s, -9.6), (13 * s, -5.6), ((tip + 1) * s, back - .6), ((tip - 1) * s, back + .8), (11.6 * s, -3.8), (6 * s, -7), (0, -8)], 1.2, .55)
        i.plate(BRASS + ['ecc87e'], [((tip - 1.6) * s, back - 2.4), ((tip + 1.6) * s, back - .8), (tip * s, back + 1.4), ((tip - 2.6) * s, back - .4)], .9)
    i.line(STRING, 1.3, (tip, back), (0, nock), (-tip, back))
    if load == 'arrow': arrow(i, 8, -11)
    if load == 'firework':
        i.plate(['5a1410', '8a2018', 'c03424', 'e85a3a', 'ffb090'], [(-2.8, 6), (2.8, 6), (2.8, -8), (0, -14.6), (-2.8, -8)], 1.4, .5)
        for b in (3, -1, -5): i.line(IRON[4], 1.1, (-2.6, b), (2.6, b - 1.6))
    i.plate(BRASS + ['ecc87e'], [(-3.4, -11), (3.4, -11), (3.2, -7.6), (-3.2, -7.6)], 1) if load != 'firework' else None
    if not load: i.poly(EMBER[1], (0, -10.6), (1.3, -9.3), (0, -8), (-1.3, -9.3))
    i.save(name)


def arrows():
    i = Icon(); i.line(WOOD[0], 1.8, (-15, .5), (13, .5)).line(WOOD[3], .9, (-15, -.1), (13, -.1))
    for s in (-1, 1): i.poly(IRON[4 if s < 0 else 2], (-18.4, 2.6 * s), (-16, 0), (-8, 0), (-11.4, 2.6 * s))
    i.plate(FLINT, [(19, 0), (12, -3.8), (13.4, 0), (12, 3.8)], 1.4, .62); i.line(CORD[1], 1, (12, -1.3), (11, 1.4)); i.line(CORD[1], 1, (10.4, -1.3), (9.4, 1.4)); i.save('arrow')


if __name__ == '__main__':
    for f in (iron_pickaxe, diamond_pickaxe, iron_sword, diamond_sword, raw_iron, iron_ingot, metals): f()
    for f in (wooden, stone, golden, netherite):
        for k in ('sword', 'pickaxe', 'axe', 'shovel', 'hoe'): f(k)
    for f in (iron_more, diamond_more):
        for k in ('axe', 'shovel', 'hoe'): f(k)
    for n, k in (('bow', 0), ('bow_pulling_0', 1), ('bow_pulling_1', 2), ('bow_pulling_2', 3)): bow(n, k)
    for n, k, l in (('standby', 0, None), ('pulling_0', 1, None), ('pulling_1', 2, None), ('pulling_2', 3, None), ('arrow', 3, 'arrow'), ('firework', 3, 'firework')): crossbow('crossbow_' + n, k, l)
    arrows()
