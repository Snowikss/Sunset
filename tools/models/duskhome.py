"""Act 1: the home of the Darkness. She was always there, under the trees and under the stones, so her people live under them:
the town hall is the hollow of a night tree that wakes with the land, the Porter lives under a boulder, the Scout in a nest on a
snag, the Gardener under a flower. No fire anywhere: moonlight that has been kept in glass, stone and petals.
8 units are one block, the front is -z, the same files as tools/models/candlehouses.py. FAST=1 leaves out the search for hidden faces.
Run: python3 tools/models/duskhome.py [tree0 tree1 tree2 porter scout gardener cap caps willow lamp gate menhir blooms seat]."""
import sys, math
import numpy as np
import kit
from kit import noise, ramp, _hash
from workers import slab, cells
from radiants import drum, ring, lum
import os
import candlehouses as light
from candlehouses import House, rnd, LIGHTS, Q, LIVE

UP = np.array((0, -1, 0))
FREE = {}                                                       # name: what must stay open, a test on a block (x, y, z) of the game


def finish(h):
    """Paints and writes the model. SOLID=1 only works out which blocks nobody can walk through: houses/<name>.txt."""
    if not os.environ.get('SOLID'): light.finish(h); return
    alive = lambda p: p.name in LIVE or (p.parent is not None and alive(p.parent)); soft = {NIGHT, TEAL, DUSK, TEALSTEM, moon, gills, *RAGS}
    full = {}; g = (np.arange(8) + .5) / 8; G = np.stack(np.meshgrid(g, g, g, indexing='ij'), -1).reshape(-1, 3)
    for b in h.m.boxes:
        if alive(b.part) or b.mat in soft or b.part.name.startswith(('fg', 'fr', 'sp', 'bf')) and b.part.name[2:3].isdigit() or sorted(b.s)[1] < 1.2: continue
        M = b.part.world; I = np.linalg.inv(M); C = np.array([[b.o[k] + (b.s[k] if c >> k & 1 else 0) for k in range(3)] for c in range(8)]) @ M[:3, :3].T + M[:3, 3]; C = np.stack([-C[:, 0] / 8 + .5, (24 - C[:, 1]) / 8, C[:, 2] / 8 + .5], 1)
        lo, hi = np.floor(C.min(0)).astype(int), np.floor(C.max(0)).astype(int)
        for x in range(lo[0], hi[0] + 1):
            for y in range(max(0, lo[1]), hi[1] + 1):
                for z in range(lo[2], hi[2] + 1):
                    W = G + (x, y, z); L = np.stack([-(W[:, 0] - .5) * 8, 24 - W[:, 1] * 8, (W[:, 2] - .5) * 8], 1) @ I[:3, :3].T + I[:3, 3]; m = ((L >= b.o) & (L <= b.o + b.s)).all(1)
                    if m.any(): full[x, y, z] = full.get((x, y, z), False) | m
    free = FREE.get(h.m.name, lambda x, y, z: False); cells = sorted(c for c, m in full.items() if m.mean() >= (.13 if h.m.name == 'dusk_hearth' else .24) and not free(*c))
    open(os.path.join(kit.MAIN, 'resources', 'assets', 'fadedworld', 'houses', h.m.name + '.txt'), 'w').write(''.join(f'{x} {y} {z}\n' for x, y, z in cells))
    print(f'{h.m.name}: {len(cells)} solid blocks')


def V(x, y, z): return np.array((x, 24 - y, z), float)


# ---- materials: cold light, everything else soft and deep --------------------------------------------------------
def cool(px, rgb, much=.5, far=9):
    """What the lit windows give to the wood round them."""
    g = np.zeros(len(px.p))
    for at, r in LIGHTS:
        d = np.linalg.norm(px.p - at, axis=1); g = np.maximum(g, np.exp(-np.maximum(0, d - r) ** 2 / (far * far * .5)))
    g = (np.floor(g * 9) / 9 * much)[:, None]
    return rgb * (1 - .3 * g), None, np.array((92, 168, 214)) * g * .6 * (.55 + .45 * px.ao)[:, None]


def mossy(rgb, px, much, seed=2011):
    up = np.clip(-px.n[:, 1], 0, 1); m = noise(px.p, .13, seed) * .7 + .3 * cells(px, seed + 1, Q) + .34 * up > 1.02 - much
    t = cells(px, seed + 2, Q); rgb[m] = ramp(t[m], (44, 92, 92), (92, 150, 124)); return rgb


def wood(lo, hi, seed, moss=0.0):
    def mat(px):
        a, b = (px.v, px.u) if px.h >= px.w else (px.u, px.v); k = np.floor(b / Q).astype(int)
        q = np.floor(a * .16 + _hash(k // 2, 3, px.seed, seed) * 7).astype(int)
        t = .45 * _hash(k, q, px.seed, seed + 1) + .30 * noise(px.p, .22, seed + 2) + .25 * _hash(k // 3, q // 2, px.seed, seed + 3)
        rgb = ramp(t, lo, hi); rgb[(_hash(k, 9, px.seed, seed + 4) > .86)] *= .70; rgb[px.edge < Q] *= 1.14
        if moss: rgb = mossy(rgb, px, moss)
        return cool(px, rgb)
    return mat


BARK = wood((50, 42, 74), (122, 106, 148), 2021, .30); BARE = wood((50, 42, 74), (122, 106, 148), 2021)
TIMBER = wood((58, 48, 82), (104, 88, 126), 2031); BOARD = wood((124, 112, 146), (186, 174, 196), 2041); PLUM = wood((92, 44, 92), (150, 84, 134), 2051)
PALE = wood((168, 168, 196), (222, 222, 236), 2061)


def stone(px):
    s = px.seed; base = np.array([(98, 104, 134), (116, 118, 146), (88, 96, 126), (126, 126, 150)][s % 4], float)
    t = .5 * noise(px.p, .28, 2071) + .25 * noise(px.p, .9, 2072) + .25 * cells(px, 2073, Q); rgb = base * (.72 + .5 * t)[:, None]
    rgb[px.edge < Q] *= 1.13; crack = np.abs(noise(px.p, .2, 2074) - .5) < .012; rgb[crack] *= .7
    return cool(px, mossy(rgb, px, .36, 2075), .4)


def moon(px):
    """Glass with moonlight kept behind it."""
    a, b = px.u - px.w / 2, px.v - px.h / 2; k = np.clip(1.05 - .5 * np.hypot(a / px.w, b / px.h) * 2, 0, 1) * (.86 + .28 * _hash(np.floor(px.u / 1.5).astype(int), np.floor(px.v / 1.5).astype(int), px.seed, 2081))
    return lum(ramp(k, (60, 116, 178), (118, 196, 226), (186, 236, 240), (240, 255, 250)), .74)


def pearl(px):
    """The moon that rests in the tree."""
    t = .6 * noise(px.p, .28, 2091) + .4 * cells(px, 2092, Q); return lum(ramp(t * 1.2, (150, 190, 226), (214, 236, 246), (255, 255, 244)), .80)


SILVER = lambda px: (ramp(.5 * cells(px, 2101, Q) + .5 * noise(px.p, .5, 2102), (132, 140, 172), (226, 232, 246)),)


def leaves(lo, hi, seed, star=.0, ink=(214, 232, 255)):
    """A cushion of night leaves with holes; here and there a star has stayed in it."""
    def mat(px):
        n = len(px.u); i, j = np.floor(px.u / Q).astype(int), np.floor(px.v / Q).astype(int); k = px.seed * 7 + {'north': 1, 'south': 2, 'east': 3, 'west': 4, 'up': 5, 'down': 6}[px.face]
        t = _hash(i // 3, (j + i // 3 % 2) // 3, k, seed); f = _hash(i, j, k, seed + 1); rim = np.clip(px.edge / 3.5, 0, 1)
        a = np.where(t * .6 + f * .4 < .27 + .46 * (1 - rim), 0., 255.)
        up = np.clip(.5 - px.local[:, 1] / max(px.box.s[1], 1), 0, 1); rgb = ramp(.45 * t + .2 * f + .4 * up, lo, hi) * (.66 + .46 * up)[:, None]; glow = rgb * .10
        if star: m = (_hash(i, j, k, seed + 3) > 1 - star) & (a > 0); rgb[m] = (70, 78, 104); glow[m] = np.array(ink) * .72
        return rgb, a, glow
    return mat


NIGHT = leaves((34, 38, 92), (102, 104, 190), 2111, .006); TEAL = leaves((24, 66, 92), (84, 160, 164), 2121, .005); DUSK = leaves((84, 48, 116), (196, 118, 178), 2131, .006, (255, 224, 240))
FOLIAGE = (NIGHT, TEAL, NIGHT, DUSK)


def petal(lo, hi, shine, seed):
    def mat(px):
        t = .5 * noise(px.p, .25, seed) + .25 * cells(px, seed + 1, Q); vein = np.floor(np.abs(px.u - px.w / 2) / Q).astype(int) % 5 == 0; rgb = ramp(t + .35 * px.fv, lo, hi); rgb[vein] *= .86; g = np.clip(px.fv - .35, 0, 1)[:, None] * .5
        return cool(px, rgb, .4) if not shine else (rgb * (1 - g * .6), None, np.array(shine, float) * g + rgb * .06)
    return mat


VIOLET = petal((82, 62, 150), (160, 130, 216), (150, 130, 230), 2141); ROSE = petal((134, 64, 130), (222, 134, 186), (220, 120, 180), 2151); INK = petal((48, 50, 110), (98, 104, 176), None, 2161)


def capmat(px):
    """The skin of a big mushroom, with spots that shine."""
    up = px.face == 'down'; u, v = (px.u, px.v); c = np.floor(u / 4.2).astype(int), np.floor(v / 4.2).astype(int); t = .6 * noise(px.p, .18, 2171) + .4 * cells(px, 2172, Q); rgb = ramp(t, (92, 48, 116), (164, 84, 156), (206, 124, 176)); glow = np.zeros((len(u), 3))
    d = np.hypot(u - c[0] * 4.2 - 1 - 2.2 * _hash(c[0], c[1], px.seed, 2173), v - c[1] * 4.2 - 1 - 2.2 * _hash(c[0], c[1], px.seed, 2174)); m = (d < .5 + 1.0 * _hash(c[0], c[1], px.seed, 2175)) & (_hash(c[0], c[1], px.seed, 2176) > .45)
    rgb[m] = (70, 110, 126); glow[m] = (110, 180, 176); return rgb, None, glow


def gills(px):
    k = np.floor(px.u / Q).astype(int) % 3 == 0; rgb = ramp(cells(px, 2181, Q), (84, 178, 190), (168, 232, 222)); rgb[k] *= .6; return lum(rgb, .6)


STALK = lambda px: cool(px, ramp(.5 * noise(px.p * (1, .2, 1), .8, 2191) + .5 * cells(px, 2192, Q), (146, 138, 178), (214, 206, 226)), .6)


def weave(px):
    """A nest woven out of reeds."""
    i, j = np.floor(px.u / 1.5).astype(int), np.floor(px.v / 1.0).astype(int); over = (i + j) % 2; t = _hash(i, j, px.seed, 2201); rgb = ramp(.25 + .5 * t + .25 * over, (70, 62, 104), (122, 110, 156), (184, 172, 206)); rgb[(px.v / 1.0 % 1 < .5) & (over == 0)] *= .72
    return cool(px, rgb, .5)


def cloth(c):
    def mat(px): t = .5 * cells(px, 2211, Q) + .5 * noise(px.p, .4, 2212); rgb = np.array(c, float) * (.8 + .36 * t)[:, None]; rgb[(np.floor(px.u / Q) % 2 == 0)] *= .95; return (rgb,)
    return mat


RAGS = [cloth(c) for c in ((132, 72, 138), (196, 190, 220), (74, 134, 150), (210, 130, 168), (86, 84, 160))]


def skyglass(px):
    """A door into the night: depth and stars."""
    g = np.floor(px.p / 1.0) * 1.0; t = np.floor((noise(g, .10, 2221) * .6 + noise(g, .3, 2222) * .4) * 12) / 12; rgb = ramp(t * 1.15, (18, 14, 52), (62, 40, 128), (120, 84, 190), (110, 190, 220)); s = _hash(np.floor(px.p[:, 0] / Q).astype(int), np.floor(px.p[:, 1] / Q).astype(int), 1, 2223) > .985; rgb[s] = (244, 248, 255); return lum(rgb, .72)


def spiral(px):
    """A stone somebody carved long ago: a spiral that holds light."""
    rgb, _, glow = stone(px)
    if px.face == 'north' and px.w > 6:
        a, b = px.u - px.w / 2, px.v - px.h * .36; r = np.hypot(a, b); m = (np.abs(((r - .42 * np.arctan2(b, a)) % (.84 * math.pi)) - 1) < .36) & (r < px.w * .40) & (r > .5); rgb = rgb.copy(); glow = np.zeros_like(rgb) if glow is None else glow.copy(); rgb[m] *= .4; glow[m] = (120, 206, 222)
    return rgb, None, glow


# ---- shapes ------------------------------------------------------------------------------------------------------
def chain(p, name, pts, ws, mat, flat=1.0):
    """A limb of wood through points (y up), thinner and thinner; two boxes crossed make it round."""
    for i in range(len(pts) - 1):
        A, B = V(*pts[i]), V(*pts[i + 1]); w = (ws[i] + ws[i + 1]) / 2; d = B - A; o = np.cross(d, (0.3, .2, 1)) if abs(d[2]) > abs(d[0]) else np.cross(d, (1, .2, .3)); o = np.cross(d, o)
        if np.linalg.norm(o) < 1e-3: o = np.array((0, 0, 1))
        slab(p, f'{name}_{i}', A, B, w, w * flat * .72, mat, o, w * .16); slab(p, f'{name}_{i}x', A, B, w * .72, w * flat, mat, o, w * .10)


def at(r, name, a, R, y, c=(0, 0), tilt=0):
    """A part on a wall R from the middle, looking out; a in degrees from the front, towards +x."""
    t = math.radians(a); return r.part(name, (c[0] + R * math.sin(t), -y, c[1] - R * math.cos(t)), (tilt, -a, 0))


def porthole(h, q, w, mat=moon, rim=None, cross=True):
    """A round window of glass w wide in a ring of wood."""
    LIGHTS.append(((q.world @ np.array((0, 0, -1, 1)))[:3], w * .5))
    for i, (a, b) in enumerate(((1, .42), (.88, .68), (.68, .88), (.42, 1))): q.box(-w * a / 2, -w * b / 2, -.6 - .03 * i, w * a, w * b, 1.2, mat)
    n = 12
    for i in range(n): q.part(h.id('rim'), (0, 0, 0), (0, 0, 360 / n * i)).box(-w * .165, -w / 2 - w * .13, -1.5 - .2 * (i % 2), w * .33, w * .17, 2.6, rim or TIMBER)
    if cross: q.box(-.35, -w / 2, -1.0, .7, w, .8, TIMBER).box(-w / 2, -.35, -1.0, w, .7, .8, TIMBER)


def pod(parent, name, where, k=1.0, drop=3.0):
    """Their lamp: a drop of moonlight in a cage of silver."""
    q = parent.part(name, where); q.box(-.15, 0, -.15, .3, drop, .3, SILVER); y = drop
    q.box(-.9 * k, y, -.9 * k, 1.8 * k, .7 * k, 1.8 * k, SILVER)
    for i, (w, hh) in enumerate(((2.0, .9), (2.9, 1.6), (2.3, 1.0), (1.2, .8))): q.box(-w * k / 2, y + .6 * k, -w * k / 2, w * k, hh * k, w * k, moon); y += hh * k * .95
    for a in (-1, 1): q.box(a * 1.55 * k - .15, drop + .4, -.2, .3, 3.9 * k, .4, SILVER)
    q.box(-.25, y + .5 * k, -.25, .5, 1.2 * k, .5, SILVER); return q


def bell(p, name, where, L, lean, mat, k=1.0, heart=moon):
    """A flower that hangs its head and shines downwards."""
    q = p.part(name, where, (lean[0], lean[1], lean[2])); q.box(-.25, -L, -.25, .5, L, .5, TEALSTEM); t = q.part(name + 't', (0, -L, 0), (38, 0, 0)); t.box(-.22, -1.8 * k, -.22, .45, 1.9 * k, .45, TEALSTEM)
    b = t.part(name + 'b', (0, -1.8 * k, 0), (100, 0, 0)); b.box(-.8 * k, -2.0 * k, -.8 * k, 1.6 * k, 1.1 * k, 1.6 * k, mat).box(-1.3 * k, -3.2 * k, -1.3 * k, 2.6 * k, 1.4 * k, 2.6 * k, mat).box(-.5 * k, -3.7 * k, -.5 * k, 1.0 * k, .9 * k, 1.0 * k, heart)
    q.box(-1.3, -L * .45, -.3, 2.6, .5, .7, TEALSTEM)


TEALSTEM = lambda px: (ramp(cells(px, 2231, Q), (40, 92, 92), (92, 156, 134)),)


def sprout(p, name, x, z, seed, k=1.0, kinds=(VIOLET, ROSE)):
    for i in range(3): L = (3 + 3.5 * rnd(i, seed)) * k; bell(p, f'{name}{i}', (x + 2.0 * (rnd(i, seed, 2) - .5), 0, z + 2.0 * (rnd(i, seed, 3) - .5)), L, (10 * (rnd(i, seed, 4) - .5), 360 * rnd(i, seed, 5), 14 * (rnd(i, seed, 6) - .5)), kinds[(seed + i) % len(kinds)], .8 * k)


def fungus(p, name, x, y, z, k, lean=0, seed=1):
    """A small mushroom that lights the ground under it."""
    q = p.part(name, (x, -y, z), (lean, 50 * seed, lean * .6)); q.box(-.5 * k, -2.6 * k, -.5 * k, k, 2.7 * k, k, STALK).box(-1.5 * k, -2.75 * k, -1.5 * k, 3 * k, .4 * k, 3 * k, gills).box(-1.8 * k, -3.6 * k, -1.8 * k, 3.6 * k, .95 * k, 3.6 * k, capmat).box(-1.1 * k, -4.3 * k, -1.1 * k, 2.2 * k, .8 * k, 2.2 * k, capmat)


# ==== the night tree: the hollow where it all begins, and the town hall it becomes =================================
def tree(stage):
    h = House(f'dusk_tree{stage}', ((640, 512), (832, 704), (1024, 1024))[stage]); r = h.r; N = 20
    YS = [0, 13, 26, 40, 56, 72, 88, 104, 122][:(6, 8, 9)[stage]]; RS = np.interp
    cx = lambda y: (7 * math.sin(y / 38), 5 * math.sin(y / 50 + .2) * (y > 26))
    rad = lambda y: float(RS(y, (0, 12, 26, 40, 60, 80, 104, 122), (44, 37, 33, 29, 23.5, 20, 17.5, 15)))
    def P(a, y, more=0.0):                                                                           # a: degrees from the front
        t = math.radians(a); R = rad(y) * (1 + .09 * math.sin(3 * t + y * .035) + .045 * math.sin(7 * t - y * .05)) + more; c = cx(y); return np.array((c[0] + R * math.sin(t), y, c[1] - R * math.cos(t)))
    spots = [(4, 62, 9), (-62, 44, 8), (70, 52, 8)][:(0, 2, 3)[stage]] + ([(150, 48, 8), (-130, 60, 7), (-28, 88, 7)] if stage == 2 else [])
    for a, y, w in spots: LIGHTS.append((V(*P(a, y, 2)), w * .5))
    LIGHTS.append((V(0, 12, -38), 9)); LIGHTS.append((V(0, 15, 0), 12))
    for j in range(len(YS) - 1):
        for i in range(N):
            a0, a1 = 360 / N * (i + .5), 360 / N * (i + .5)                                            # two staves stay out for the door
            if j < 2 and i in (0, N - 1): continue
            A, B = P(a0, YS[j]), P(a1 + 1.2 * j, YS[j + 1]); w = 2 * math.pi * rad(YS[j]) / N * 1.16; t = math.radians(a0); top = j == len(YS) - 2 and stage == 0
            if top: B = A + (B - A) * (.45 + .9 * rnd(i, 3))                                            # the broken top
            slab(r, f'st{j}_{i}', V(*A), V(*B), w, 5.5, BARK if j < 3 or i % 3 == 0 else BARE, (math.sin(t), 0, -math.cos(t)), .9)
    # ribs of old wood climb over the staves
    for i in range(7):
        a = 32 + 49 * i; pts = [P(a + 16 * k + 5 * math.sin(k + i), y, .8) for k, y in enumerate((20, 34, 50, 68, 84)[:4 if stage == 0 else 5])]; chain(r, f'rib{i}', pts, (8, 7, 6, 5, 3.5), BARK, .8)
    drum(r, 'ceil_', -37, 3, 57, BOARD); [r.box(-26, -35, z - 1.5, 52, 2.6, 3, TIMBER) for z in (-14, 0, 14)]
    # the roots: they hold the hill, and two of them hold the way to the door like open arms
    arms = [(-37, 1.0, 16), (37, 1.0, -16), (66, 1.1, 10), (-68, 1.15, -12), (100, .95, 14), (-104, 1.0, -14), (135, 1.15, -10), (-140, 1.1, 14), (172, 1.0, 12)]
    for i, (a, k, bend) in enumerate(arms):
        pts = []
        for R, y, s in ((27, 40 * (1 if abs(a) > 40 else .95), 0), (38, 24, .15), (49, 11, .45), (62, 4.5, .9), (76, 1.2, 1.5), (88, -2, 2.1)):
            t = math.radians(a + bend * s * (1 if abs(a) > 40 else -.95)); pts.append((R * k * math.sin(t), y + 1.5 * math.sin(i * 3 + R), -R * k * math.cos(t)))
        chain(r, f'root{i}', pts, (15, 13, 10.5, 8, 5.5, 3), BARK)
        q = math.radians(a + bend * (1 if abs(a) > 40 else -1) + math.copysign(16, a)); chain(r, f'twigroot{i}', [pts[2], (60 * k * math.sin(q), 5, -60 * k * math.cos(q)), (72 * k * math.sin(q + .1), -1.5, -72 * k * math.cos(q + .1))], (6.5, 4.5, 2.5), BARK)
    # one root has lifted itself: a small arch to walk under
    chain(r, 'arch', [(-34, 30, 20), (-52, 35, 32), (-68, 27, 42), (-78, 12, 47), (-82, -2, 48)], (10, 9, 8, 7, 6), BARK)
    # the door, round, in a frame of bent wood
    d = r.part('door', (0, -12.2, -38.5))
    for i in range(18): a = 360 / 18 * i; d.part(h.id('frame'), (0, 0, 0), (0, 0, a)).box(-2.9, -14.6, -3.2 - .4 * (i % 2), 5.8, 4.0, 7.5, TIMBER if i % 3 else BARK)
    l = d.part('doorleaf', (10.3, 0, -2), (0, 62 if stage else 74, 0)); [l.box(-20.6 + (20.6 - w) / 2, y, -.8, w, 3.5, 1.6, PLUM) for y, w in ((-10.4, 9), (-7, 15.5), (-3.5, 19.5), (0, 20.6), (3.5, 19.5), (7, 15.5))]; [l.box(-19, y, -1.2, 18, 1.0, 2.4, SILVER) for y in (-5.2, 5)]; l.box(-18, -.8, -1.9, 1.5, 1.5, 3.8, SILVER)
    for i in range(3): a = 9 - 1.2 * i; r.box(-a - 2, -1.6 + .6 * i, -43 - 5 * i, 2 * a + 4, 1.8, 6, stone)
    # what one sees from the door: the floor, the place of the scrap, a shelf
    r.box(-27, -.5, -25, 54, .6, 50, BOARD)
    s = r.part('bowl', (0, 0, 14)); drum(s, 'bs_', -5, 5, 9, stone); drum(s, 'bt_', -7, 2.2, 13, stone); drum(s, 'bw_', -7.4, .8, 11, moon); LIGHTS.append((V(0, 12, 14), 6))
    for i in range(3): s.part(f'star{i}', (3.2 * math.sin(2.1 * i), -11 - 3 * i, 3.2 * math.cos(2.1 * i)), (45, 30 * i, 45)).box(-1.1, -1.1, -1.1, 2.2, 2.2, 2.2, pearl)
    for n, (a, y, w) in enumerate(spots): p = P(a, y, 5.2); q = r.part(h.id('win'), (p[0], -y, p[2]), (-4, -a, 0)); porthole(h, q, w); q.box(-w * .6, w * .62, -3.4, w * 1.2, 1, 3, TIMBER); [q.box(-w * .5 + 1.7 * i, w * .62 - 1.6 - .8 * rnd(i, n), -3, 1.3, 1.5 + .8 * rnd(i, n), 1.3, (VIOLET, ROSE)[i % 2]) for i in range(int(w * .6))]
    if stage == 0:
        for i, pts in enumerate(([(14, 52, -4), (30, 66, -8), (40, 84, -4), (38, 96, 2)], [(-16, 48, 4), (-32, 58, 10), (-40, 72, 8)], [(4, 50, 14), (10, 66, 28), (22, 74, 38)])): chain(r, f'bough{i}', pts, (8, 5.5, 3.5, 2), BARK)
        chain(r, 'tw0', [(30, 66, -8), (40, 68, -20), (52, 76, -24)], (3.6, 2.6, 1.6), BARK); chain(r, 'tw1', [(-32, 58, 10), (-44, 58, 2), (-52, 66, -6)], (3.4, 2.4, 1.4), BARK)
        for i, (x, y, z) in enumerate(((52, 76, -24), (-40, 73, 8))): q = r.part(f'bud{i}', (x, -y, z), (20, 40 * i, 10)); q.box(-4, -3, -4, 8, 6, 8, NIGHT)     # it is not dead
        pod(r, 'hang0', (16, -19, -50), 1.2, 3); chain(r, 'hook', [(24, 0, -46), (25, 14, -49), (22, 21, -50), (15.5, 20, -50)], (3, 2.4, 1.8, 1.2), BARK)
        finish(h); return
    # shelves of fungus climb round the trunk to a gallery over the door
    gy = 46
    for i in range(12): a = 158 - 9.4 * i; y = 4 + (gy - 8) * i / 11; p = P(a, y, 5.5); q = r.part(f'step{i}', (p[0], -y, p[2]), (0, -a, 0)); q.box(-6.4, -1.4, -6.5, 12.8, 1.6, 12, capmat).box(-5, -1.6, -8.0, 10, 1.4, 2, capmat).box(-5.6, .2, -6, 11.2, .7, 11, gills)
    G = 44
    for i in range(13):
        a = -66 + 11 * i; p = P(a, gy); R0 = rad(gy); q = at(r, f'gal{i}', a, R0 - 3, gy, cx(gy)); q.box(-5.4, -1.2, -G + R0 + 3.2, 10.8, 2.2, G - R0 + 1, BOARD if i % 2 else PALE).box(-5.0, .9, -G + R0 + 4, 10, 1.6, 2, TIMBER)
        q.box(-.9, -10.5 - 1.5 * rnd(i, 3), -G + R0 + 3.9, 1.7, 10 + 1.5 * rnd(i, 3), 1.7, TIMBER); q.part(h.id('rail'), (0, -9.2, -G + R0 + 4.8), (0, 0, 5 * (rnd(i, 4) - .5))).box(-5.0, -.8, -.8, 10, 1.5, 1.5, BARK)
        if i % 2 == 0: slab(r, f'strut{i}', V(*P(a, gy - 15, 1)), V(*(P(a, gy, G - R0 - 4))) + (0, 2, 0), 2.6, 2.4, TIMBER, (math.cos(math.radians(a)), 0, math.sin(math.radians(a))))
    for i, a in enumerate((-50, -24, 24, 50)): t = math.radians(a); c = cx(gy); pod(r, f'hang{i}', (c[0] + 41 * math.sin(t), -gy + 1, c[1] - 41 * math.cos(t)), 1.25, 3 + 2 * (i % 2))
    top = YS[-1]; c = cx(top); tips = []
    nb, reach, rise = ((6, 38, 26), (9, 66, 34))[stage - 1]
    for i in range(nb):
        a = math.radians(360 / nb * i + 24); k = .82 + .3 * rnd(i, 11); y0 = top - 14 + 12 * rnd(i, 12); y1 = y0 + rise * (.55 + .7 * rnd(i, 13)); p = lambda f, y, t=0: (c[0] + reach * k * f * math.sin(a + t), y, c[1] - reach * k * f * math.cos(a + t))
        pts = [p(.05, y0 - 12), p(.34, y0 + rise * .22, .1), p(.70, y0 + (y1 - y0) * .62, .16), p(1, y1, .08)]; w = 13 if stage == 2 else 9; chain(r, f'bough{i}', pts, (w, w * .74, w * .5, w * .26), BARK); tips.append((pts[-1], pts[2]))
        chain(r, f'twig{i}', [pts[2], p(.84, y1 - 6, -.28), p(.98, y1 + 3, -.42)], (w * .42, w * .3, w * .16), BARK); tips.append((p(.98, y1 + 4, -.42), None))
    chain(r, 'leader', [(c[0], top - 10, c[1]), (c[0] + 4, top + 22, c[1] + 2), (c[0] - 3, top + (48 if stage == 2 else 18), c[1])], (16, 10, 5), BARK)
    n = 0; clumps = []
    if stage == 1:
        for t, m in tips: clumps.append((t[0], t[1] + 2, t[2], 17))
        clumps += [(c[0], top + 24, c[1], 20), (c[0] + 10, top + 16, c[1] + 8, 16)]
    else:
        for t, m in tips:
            clumps.append((t[0], t[1] + 5, t[2], 31))
            if m: clumps.append((m[0], m[1] + 13, m[2], 27))
        for i in range(9): a = math.radians(40 * i + 8); clumps.append((c[0] + 41 * math.sin(a), top + 44 + 5 * math.sin(3 * i), c[1] - 41 * math.cos(a), 35))
        for i in range(6): a = math.radians(60 * i + 30); clumps.append((c[0] + 22 * math.sin(a), top + 62 + 4 * math.cos(2 * i), c[1] - 22 * math.cos(a), 34))
        clumps += [(c[0] + 4, top + 76, c[1], 31), (c[0] - 8, top + 72, c[1] + 6, 26)]
    for m, (x, y, z, k) in enumerate(clumps):
        if stage == 2 and z < -44 and abs(x - c[0]) < 24 and y < top + 30: continue                       # room for the moon
        for s in range(2): w = k * (1 - .16 * s); q = r.part(f'crown{n}', (x + 3 * (rnd(n) - .5), -y - 2 * s, z + 3 * (rnd(n, 2) - .5)), (24 * rnd(n, 3) - 12, 45 * s + 30 * n, 24 * rnd(n, 4) - 12)); q.box(-w / 2, -w * .36, -w / 2, w, w * .72, w, FOLIAGE[m % 4]); n += 1
    hang = [t for t in clumps if t[1] < top + (40 if stage == 2 else 20)]
    for i in range((14, 54)[stage - 1]):
        x, y, z, k = hang[i % len(hang)]; a = 2.4 * i; x, z = x + k * .42 * math.sin(a), z + k * .42 * math.cos(a); L = (8 + 12 * rnd(i, 21)) * (1, 1.7)[stage - 1]; q = r.part(f'strand{i}', (x, -y + k * .2, z)); q.box(-.3, 0, -.3, .6, L, .6, TEALSTEM).box(-.6, L, -.6, 1.2, 1.5, 1.2, moon if i % 3 else pearl); [q.box(-1.1, L * f, -.25, 2.2, 1.2, .5, FOLIAGE[i % 4]) for f in (.25, .5, .75)]
    if stage == 2:                                                                                    # the moon that came to rest in it
        m = r.part('hang4', (c[0], -top - 20, c[1] - 52), (0, 0, 0)); R = 12.5
        for s in (-1, 1): m.box(s * 7 - .2, 0, -.2, .4, 9.4, .4, SILVER)
        q = m.part('crescent', (0, 19, 0), (0, 0, 24))
        for i in range(17): a = math.radians(-128 + 16 * i); w = 7.0 * math.cos((i - 8) / 8 * 1.42) + .7; slab(q, f'cr{i}', (q.world @ np.array(((R - w / 2) * math.sin(a), (R - w / 2) * math.cos(a), 0, 1)))[:3], (q.world @ np.array(((R - w / 2) * math.sin(a + .28), (R - w / 2) * math.cos(a + .28), 0, 1)))[:3], w, 3.2 - .02 * i, pearl, np.cross(q.world[:3, 2], (q.world[:3, :3] @ np.array((math.cos(a), -math.sin(a), 0)))) * 0 + q.world[:3, 2], .3)
    for i in range(16): a = 23 + 20.5 * i; t = math.radians(a); k = 46 + 12 * rnd(i, 31); fungus(r, f'fg{i}', k * math.sin(t), 0, -k * math.cos(t), 1.1 + 1.0 * rnd(i, 32), 9 * (rnd(i, 33) - .5), i)
    finish(h)


def tree0(): tree(0)
def tree1(): tree(1)
def tree2(): tree(2)


# ==== the Porter: whoever carries stones sleeps best under one =====================================================
def porter():
    h = House('dusk_porter', (704, 448)); r = h.r
    LIGHTS.append((V(13, 13, -27), 5)); LIGHTS.append((V(-10, 15, -18), 8))
    for i, (x, z, ax, az) in enumerate(((-26, -25, -5, 5), (26, -25, -5, -5), (-26, 24, 5, 5), (26, 24, 5, -5), (-29, 0, 0, 7), (29, 0, 0, -7))):
        q = r.part(f'men{i}', (x, 0, z), (ax, 12 * i, az)); w = 9 + 2 * rnd(i, 2); q.box(-w / 2, -28, -4, w, 29, 8, stone).box(-w / 2 - 1, -11, -5, w + 1.6, 12, 9.6, stone)
    for x0, x1, z in ((2, 24, -24), (-23, 23, 22)):
        n = int((x1 - x0) / 4)
        for i in range(n): x = x0 + (x1 - x0) * (i + .5) / n; r.box(x - 2, -27, z - 1.2 + .5 * (i % 2), 3.9, 27, 2.4, BOARD if i % 3 else PALE)
    for s in (-1, 1):
        for i in range(11): z = -21 + 4 * i; r.box(s * 24 - 1.2 + .4 * (i % 2), -27, z - 2, 2.4, 27, 3.9, BOARD if i % 3 else PALE)
    for a in ((2.6, -27, -24, 2.8, 27, 3.4), (-23, -27.5, -25.4, 47, 3, 3.2), (-24, -27.5, 20.8, 48, 3, 3)): r.box(*a, TIMBER)
    porthole(h, r.part('win0', (13.5, -14, -25.6)), 10); porthole(h, r.part('win1', (25.6, -14, 2), (0, -90, 0)), 10); porthole(h, r.part('win2', (-25.6, -14, 4), (0, 90, 0)), 9)
    r.box(-24, -.5, -23, 48, .6, 46, BOARD)
    # the boulder, with a garden of its own on top
    for i, (d, y, hh, n) in enumerate(((72, 27, 7, 3), (68, 33, 8, 3), (54, 40, 7, 3), (34, 46, 5, 2))):
        for k in range(n): q = r.part(f'rock{i}_{k}', (1.5 * i - 2, -y, 1.2 * i), (2.0 * (rnd(i, k) - .5), 37 * k + 14 * i, 3 * (rnd(i, k, 2) - .5) - 2)); q.box(-d / 2, -hh, -d * .33, d, hh, d * .66, stone)
    for i in range(7): a = 2.4 * i; R = 6 + 3.2 * i; fungus(r, f'fr{i}', R * math.sin(a), 46 - .42 * R, R * math.cos(a), 1.3 + 1.2 * rnd(i, 3), 8 * (rnd(i, 4) - .5), i)
    for i in range(6): a = 1.9 * i + .6; R = 10 + 3 * i; q = r.part(f'bush{i}', (R * math.sin(a), -46 + .32 * R, R * math.cos(a)), (0, 50 * i, 0)); q.box(-4, -4, -4, 8, 6, 8, FOLIAGE[i % 4])
    for i in range(14): x = -34 + 5.2 * i; L = 3 + 6 * rnd(i, 6); r.box(x, -28.5 + .2, -33.4 + 2.5 * abs(math.sin(i * 1.7)) + .06 * x * x / 6, 1.6, L, .7, TEAL)                    # moss hanging over the eaves
    # the open half is his workshop
    for s in ((-22, 0), (-4, 0)): r.box(s[0], -9, -14, 1.6, 9, 9, TIMBER)
    r.box(-23.5, -10.5, -15, 22.5, 1.7, 11, PALE); q = r.part('plank', (-13, -11, -11), (0, 14, 0)); q.box(-9, -1, -2, 18, 1, 4, BOARD); q.part('saw', (3, -1, 0), (0, 0, -24)).box(0, -3.2, -.2, 9, 3, .4, SILVER).box(-3, -4, -.7, 3.4, 4.4, 1.4, PLUM)
    for i in range(7): q = r.part(f'log{i}', (-16 + 5.6 * (i % 4) - (2.8 if i > 3 else 0) + (5.6 if i > 3 else 0), -2.9 - 4.9 * (i // 4), 14)); drum(q.part(f'lg{i}', (0, 0, -7), (90, 0, 0)), f'l{i}_', -9, 18, 5.6, BARE, 2)
    for i in range(5): r.part(f'pl{i}', (-33.5 - .5 * (i % 2), -1 - 1.6 * i, -13), (0, 4 * (rnd(i) - .5), 0)).box(-2.6, -1.3, -11, 5.2, 1.3, 24, BOARD if i % 2 else PALE)
    pod(r, 'hang0', (-11, -27, -19), 1.5, 4)
    # a crane with a stone on its rope: he is not done yet
    c = r.part('crane', (38, 0, -20), (0, -38, 0)); c.box(-1.6, -46, -1.6, 3.2, 46, 3.2, TIMBER).box(-3.5, -3, -3.5, 7, 3, 7, stone); w = c.world
    slab(c, 'jib', (w @ np.array((0, -44, 8, 1)))[:3], (w @ np.array((0, -47, -24, 1)))[:3], 2.6, 2.6, TIMBER, w[:3, 0]); slab(c, 'jibs', (w @ np.array((0, -30, 0, 1)))[:3], (w @ np.array((0, -45, -13, 1)))[:3], 1.8, 1.8, TIMBER, w[:3, 0])
    g = c.part('hang1', (0, -46, -22)); g.box(-.3, 0, -.3, .6, 26, .6, PALE).box(-5, 26, -4, 10, 8, 8, stone).box(-5.2, 25.8, -.6, 10.4, 8.4, 1.2, PALE).box(-.6, 25.6, -4.2, 1.2, 8.6, 8.4, PALE)
    for i in range(4): sprout(r, f'sp{i}', (-36, 38, 30, -30)[i], (16, 8, 28, 27)[i], i + 3, 1.1)
    finish(h)


# ==== the Scout: a nest on a snag, from where everything is seen ====================================================
def scout():
    h = House('dusk_scout', (448, 288)); r = h.r; LIGHTS.append((V(33, 60, -12), 6))
    chain(r, 'snag', [(-10, -2, 4), (-12, 18, 3), (-5, 42, 5), (-9, 66, 2), (4, 88, 0), (22, 98, -1), (36, 95, 0), (40, 88, 0)], (19, 15, 13, 11.5, 9, 7, 4.5, 2), BARK)
    for i in range(6): a = math.radians(60 * i + 10); chain(r, f'rt{i}', [(-11 + 4 * math.sin(a), 12, 4 - 4 * math.cos(a)), (-11 + 15 * math.sin(a), 4, 4 - 15 * math.cos(a)), (-11 + 27 * math.sin(a + .2), -2, 4 - 27 * math.cos(a + .2))], (9, 6.5, 3), BARK)
    for i, p in enumerate(([(-8, 62, 4), (-22, 74, 8), (-28, 90, 6)], [(3, 86, 2), (-6, 102, 10), (-4, 114, 12)], [(20, 97, 0), (26, 110, -6), (36, 118, -6)], [(-22, 74, 8), (-36, 78, 2)])): chain(r, f'br{i}', p, (6, 4, 2), BARK)
    for i, (x, y, z, k) in enumerate(((-29, 94, 6, 17), (-4, 116, 12, 19), (36, 119, -6, 17), (-38, 80, 2, 12), (14, 106, 2, 15))):
        for s in range(2): w = k * (1 - .15 * s); r.part(f'lf{i}_{s}', (x, -y - s, z), (8 * s, 45 * s + 20 * i, 6)).box(-w / 2, -w * .3, -w / 2, w, w * .6, w, FOLIAGE[i % 4])
    # the nest: a drop woven out of reeds, patched with cloth
    n = r.part('nest', (33, -92, 0), (0, 0, 2)); n.box(-.8, -4, -.8, 1.6, 6, 1.6, PALE); y = 0
    for i, d in enumerate((7, 13, 19, 24, 27.5, 29, 28.5, 26, 21, 14, 7)): drum(n, f'ns{i}_', y, 4.3, d, weave); y += 4.1
    for i, (yy, d) in enumerate(((8.6, 20.5), (24.5, 30.4), (36.5, 23))): drum(n, f'hoop{i}_', yy, 1.3, d, PALE)
    porthole(h, n.part('hole', (0, 22, -14.6)), 11, moon, PALE, False); n.part('hole2', (14.6, 20, 0), (0, -90, 0)); porthole(h, n.part('hole3', (-14.2, 18, 0), (0, 90, 0)), 7, moon, PALE)
    n.box(-7, 31, -19, 14, 1.3, 7, BOARD); [n.part(f'patch{i}', (0, 0, 0), (0, a, 0)).box(-3.5, yy, -14.9 + .2 * i, 7, 6, .5, RAGS[c]) for i, (a, yy, c) in enumerate(((52, 26, 3), (-48, 12, 2), (-60, 29, 0), (150, 20, 1)))]
    pod(n, 'hang0', (0, 44, 0), 1.2, 4); n.box(-9, 9.5, -14, 18, 1, 5, TIMBER); [n.box(-8.5 + 3.5 * i, 10.3, -14.3, 3.2, 2.5, .5, RAGS[(0, 1)[i % 2]]) for i in range(5)]
    # up there by a rope ladder
    for s in (-3.4, 3.4): r.box(33 + s - .3, -61, -18.6, .6, 61, .6, PALE)
    for i in range(12): r.part(f'rung{i}', (33, -3.5 - 4.8 * i, -18.3), (0, 0, 5 * (rnd(i) - .5))).box(-4.3, -.6, -.7, 8.6, 1.2, 1.4, BOARD)
    # his look-out round the trunk, with the long glass
    for i in range(12): a = 30 * i; q = at(r, f'dk{i}', a, 5, 46, (-6, 5)); q.box(-5.4, -1.6, -15, 10.8, 1.7, 13, BOARD if i % 2 else PALE); q.box(-.7, -9.5, -14.6, 1.4, 8, 1.4, TIMBER) if i != 3 else None; q.box(-4.8, -9.6, -14.4, 9.6, 1.2, 1.1, BARK) if i not in (3,) else None
    for i in range(4): a = math.radians(90 * i + 45); slab(r, f'ds{i}', V(-7 + 3 * math.sin(a), 32, 4 - 3 * math.cos(a)), V(-6 + 15 * math.sin(a), 45, 5 - 15 * math.cos(a)), 2, 2, TIMBER, (math.cos(a), 0, math.sin(a)))
    t = at(r, 'glass', -25, 12, 55, (-6, 5), 12); t.box(-.5, 0, -.5, 1, 8, 1, TIMBER).box(-1.5, -2.4, -6, 3, 3, 8, PLUM).box(-1.2, -2.1, -13, 2.4, 2.4, 7.5, SILVER).box(-1.6, -2.5, -14, 3.2, 3.2, 1.4, SILVER).box(-1, -1.9, -14.2, 2, 2, .4, moon)
    for i in range(3): q = r.part(f'cloth{i}', (8 + 7 * i, -93 - 1.5 * i, -2.5), (0, 0, 0)); q.box(-2.6, 0, -.25, 5.2, 8, .5, RAGS[(3, 2, 0)[i]]).box(-2.6, 8, -.25, 2, 2.6, .5, RAGS[(3, 2, 0)[i]]).box(.6, 8, -.25, 2, 2.6, .5, RAGS[(3, 2, 0)[i]])
    b = r.part('pack', (14, 0, -12), (0, 30, 0)); b.box(-4, -7, -3, 8, 7, 6, RAGS[4]).box(-4.3, -8, -3.3, 8.6, 2.4, 6.6, RAGS[0]).box(-5, -10.5, -1.8, 10, 3.4, 3.6, RAGS[1]).box(-1, -6, -3.5, 2, 2, .7, SILVER)
    for i in range(6): a = 1.05 * i; fungus(r, f'fg{i}', -11 + 20 * math.sin(a), 0, 4 - 20 * math.cos(a), 1.1 + rnd(i, 5), 6, i)
    for i in range(3): sprout(r, f'sp{i}', (4, 24, -32)[i], (20, 10, -8)[i], i + 9, 1.1)
    finish(h)


# ==== the Gardener: she planted her own roof =======================================================================
def gardener():
    h = House('dusk_gardener', (512, 208)); r = h.r; N = 18; R = 23
    LIGHTS.append((V(0, 12, -24), 7)); [LIGHTS.append((V(23 * math.sin(a), 13, -23 * math.cos(a)), 4)) for a in (.95, -.95, 2.2, -2.2)]
    for i in range(N):
        if i in (0, N - 1): continue
        q = at(r, f'wl{i}', 360 / N * (i + .5), R, 0); q.box(-4.3, -22, -1, 8.6, 22, 2.4, weave); q.box(3.2, -22.5, -1.9, 2, 22.5, 3.6, TIMBER); q.box(-4.4, -3, -2.0, 8.8, 3, 3.4, stone)
    r.box(-22, -.5, -22, 44, .6, 44, BOARD)
    for a, w in ((54, 8.5), (-54, 8.5), (126, 8), (-126, 8)): porthole(h, at(r, h.id('win'), a, R + 1.6, 13), w)
    d = r.part('door', (0, -10.6, -23.5))
    for i in range(16): d.part(h.id('frame'), (0, 0, 0), (0, 0, 22.5 * i)).box(-2.3, -11.4, -1.8, 4.6, 2.6, 4.4, TIMBER)
    l = d.part('doorleaf', (-8.4, 0, -1), (0, -70, 0)); [l.box((17 - w) / 2, y, -.6, w, 3.1, 1.2, PLUM) for y, w in ((-8.6, 8), (-5.6, 13), (-2.6, 16.2), (.4, 17), (3.4, 15.6), (6.4, 12))]; l.box(14, -1, -1.4, 1.2, 1.2, 2.8, SILVER)
    # the roof: a bellflower upside down, two rows of petals
    for lay, (n, off, mat, k, dy) in enumerate(((9, 0, INK, 1.05, 0), (9, 20, VIOLET, 1.0, 2.2))):
        for i in range(n):
            a = math.radians(40 * i + off); pts = [(3, 54), (13, 49), (25, 38), (33, 25), (40, 17 + 2.5 * rnd(i, lay))]; ws = (7, 15, 22, 21, 11)
            for j in range(4): A, B = (V(p[0] * k * math.sin(a), p[1] + dy, -p[0] * k * math.cos(a)) for p in (pts[j], pts[j + 1])); nrm = np.cross(B - A, (math.cos(a), 0, math.sin(a))); nrm = nrm if nrm[1] < 0 else -nrm; slab(r, f'pt{lay}_{i}_{j}', A, B, (ws[j] + ws[j + 1]) / 2, 1.3, mat if (i + lay) % 3 or lay == 0 else ROSE, nrm, .9)
            e = V(41.5 * k * math.sin(a), 18 + dy, -41.5 * k * math.cos(a)) - np.array((0, 24, 0))
            if lay: r.part(f'dew{i}', e, (45, 0, 45)).box(-1.1, -1.1, -1.1, 2.2, 2.2, 2.2, moon)
    chain(r, 'stem', [(0, 50, 0), (2, 62, 0), (8, 72, -2), (17, 75, -4), (23, 70, -5)], (7, 5, 4, 3, 2), TEALSTEM); pod(r, 'hang0', (23, -70, -5), 1.7, 2); [r.part(f'sl{i}', (1, -57, 0), (0, 120 * i, 0)).part(f'sla{i}', (0, 0, -2), (-35, 0, 0)).box(-3, -1, -15, 6, 1.2, 15, TEALSTEM) for i in range(3)]
    # beds with what she grows, a barrel of dew, a rack of pots
    for i, (x, z, a) in enumerate(((31, -33, 30), (-32, -32, -30), (43, 6, 84))):
        b = r.part(f'bed{i}', (x, 0, z), (0, a, 0)); b.box(-10, -3.4, -4.5, 20, 3.4, 1.2, BOARD).box(-10, -3.4, 3.3, 20, 3.4, 1.2, BOARD).box(-10, -3.4, -3.4, 1.2, 3.4, 6.8, PALE).box(8.8, -3.4, -3.4, 1.2, 3.4, 6.8, PALE).box(-8.9, -2.8, -3.4, 17.8, 2.8, 6.8, TIMBER)
        for j in range(4): q = b.part(f'bp{i}_{j}', (-6.8 + 4.5 * j, -2.6, 0)); sprout(q, f'bf{i}_{j}_', 0, 0, 5 * i + j, 1.15, ((VIOLET, ROSE), (ROSE, ROSE), (VIOLET, INK))[i])
    b = r.part('barrel', (-41, 0, 2)); drum(b, 'bb_', -11, 11, 10, BOARD); drum(b, 'b1_', -9, 1.2, 10.8, SILVER); drum(b, 'b2_', -3.5, 1.2, 10.8, SILVER); drum(b, 'bw_', -11.3, .6, 8.6, moon)
    c = r.part('can', (-33, 0, -14), (0, 130, 0)); drum(c, 'cc_', -5, 5, 5.4, SILVER); slab(c, 'spout', (c.world @ np.array((0, -2, -2, 1)))[:3], (c.world @ np.array((0, -6.5, -8, 1)))[:3], 1.1, 1.1, SILVER, c.world[:3, 0]); c.box(-.5, -7.5, -.5, 1, .9, 5, SILVER).box(-.5, -7.5, 3.8, 1, 5, .9, SILVER)
    for i in range(8): a = math.radians(95 + 24 * i); fungus(r, f'fg{i}', 33 * math.sin(a), 0, -33 * math.cos(a), 1.2 + 1.2 * rnd(i, 7), 7 * (rnd(i, 8) - .5), i)
    finish(h)


# ==== what grows and stands between them ===========================================================================
def cap():
    h = House('dusk_cap', (416, 320)); r = h.r; LIGHTS.append((V(1, 34, 0), 11))
    chain(r, 'stalk', [(-3, -1, 1), (-1, 12, 0), (2, 25, -1), (1, 37, 0)], (11, 8.5, 7.5, 8), STALK, 1.1); [r.part(f'skirt{i}', (1.5, -27, 0), (0, 45 * i, 0)).part(f'ska{i}', (0, 0, -3), (28, 0, 0)).box(-2.8, 0, -.3, 5.6, 5 + rnd(i), .6, STALK) for i in range(8)]
    q = r.part('hat', (1, -36, 0), (3, 0, -5)); drum(q, 'gl_', -.6, 1.2, 41, gills); drum(q, 'rim_', -2.6, 4.4, 45, capmat, 4) if 0 else None
    for i, (d, y, hh) in enumerate(((46, -4.4, 4), (43, -8.6, 4.6), (35, -12.6, 4.6), (24, -16, 4), (12, -18.4, 3))): drum(q, f'ct{i}_', y, hh, d, capmat)
    for i in range(10): a = 36 * i; q.part(f'lip{i}', (0, 0, 0), (0, a, 0)).box(-3 - rnd(i), -1, -22.6, 6 + 2 * rnd(i), 2.2 + 2.2 * rnd(i, 2), 1.4, capmat)
    for i in range(5): a = 1.3 * i; fungus(r, f'fg{i}', 11 * math.sin(a), 0, -11 * math.cos(a), 1.2 + 1.3 * rnd(i, 3), 8, i)
    finish(h)


def caps():
    h = House('dusk_caps', (96, 64)); r = h.r
    for i, (x, z, k) in enumerate(((0, 0, 2.6), (5, -3, 1.7), (-5, -2, 1.9), (2, 5, 1.4), (-4, 5, 1.1), (7, 3, 1.0))): fungus(r, f'f{i}', x, 0, z, k, 8 * (rnd(i, 3) - .5), i)
    finish(h)


def willow():
    h = House('dusk_willow', (416, 256)); r = h.r
    chain(r, 'trunk', [(4, -2, 0), (1, 14, 1), (-4, 32, 0), (-1, 50, -2), (3, 62, 0)], (15, 11.5, 10, 9, 6), BARK)
    for i in range(6): a = math.radians(60 * i + 15); chain(r, f'rt{i}', [(3 * math.sin(a) + 3, 9, -3 * math.cos(a)), (13 * math.sin(a) + 3, 3, -13 * math.cos(a)), (22 * math.sin(a + .2) + 3, -2, -22 * math.cos(a + .2))], (7, 5, 2.5), BARK)
    C = []
    for i in range(7): a = math.radians(360 / 7 * i); e = (22 * math.sin(a), 68 + 5 * math.sin(2 * i), -22 * math.cos(a)); chain(r, f'bw{i}', [(-1, 48 + i, -1), (12 * math.sin(a), 64, -12 * math.cos(a)), e], (6, 4, 2), BARK); C.append((*e, 20))
    C += [(0, 76, 0, 27), (6, 82, 4, 18)]
    for i, (x, y, z, k) in enumerate(C):
        for s in range(2): w = k * (1 - .14 * s); r.part(f'lf{i}_{s}', (x, -y - s, z), (6 * s, 45 * s + 25 * i, 5)).box(-w / 2, -w * .26, -w / 2, w, w * .52, w, TEAL if i % 3 else NIGHT)
    for i in range(46):
        a = 2.39996 * i; R = 12 + 20 * math.sqrt((i + 1) / 46); y = 70 - .18 * R; L = (24 + 30 * rnd(i, 4)) * (.7 + .3 * R / 32); q = r.part(f'st{i}', (R * math.sin(a), -y, -R * math.cos(a)), (0, 50 * i, 0)); q.box(-.3, 0, -.3, .6, L, .6, TEALSTEM); m = (TEAL, NIGHT, TEAL)[i % 3]
        for j in range(int(L / 4.5)): q.box(-1.4 if j % 2 else -.1, 2 + 4.5 * j, -.3, 1.6, 3, .6, m)
        q.box(-.55, L, -.55, 1.1, 1.6, 1.1, moon)
    finish(h)


def lamp():
    h = House('dusk_lamp', (96, 48)); r = h.r; LIGHTS.append((V(0, 15, -6), 4))
    chain(r, 'hook', [(0, -1, 2), (-1, 9, 3), (1, 18, 2), (0, 25, -1), (0, 26, -5), (0, 23.5, -7)], (4, 3.2, 2.8, 2.3, 1.8, 1.2), BARK)
    for i in range(5): a = math.radians(72 * i); chain(r, f'rt{i}', [(1.2 * math.sin(a), 3, 2 - 1.2 * math.cos(a)), (6 * math.sin(a), -.6, 2 - 6 * math.cos(a))], (2.4, 1.2), BARK)
    pod(r, 'hang0', (0, -23.6, -7), 1.75, 2.2); r.box(-1.8, -14, .8, 3.6, 1.2, 3.8, RAGS[3]); fungus(r, 'fg0', 3.6, 0, -1.5, 1.0); fungus(r, 'fg1', -3.2, 0, 4, .8)
    finish(h)


def gate(awake=True):
    h = House('dusk_gate' + ('' if awake else '_asleep'), (352, 224)); r = h.r; cy, R = 27, 25
    for i in range(20):
        a = 18 * i + 9; q = r.part(f'seg{i}', (0, -cy, 0), (0, 0, a)); k = 1 + .25 * rnd(i, 2); q.box(-4.6, -R - 7 * k, -4.5 - rnd(i, 3), 9.2, 8.5 * k, 9 + 2 * rnd(i, 4), stone); q.box(-1.1, -R - 4, -6.1, 2.2, 2.2, 12.2, moon if i % 2 and (awake or i == 9) else SILVER)
        LIGHTS.append(((q.world @ np.array((0, -R - 3, -6, 1)))[:3], 1.5)) if i % 2 and awake else None
    for i in range(7): a = (i - 3) / 3.5; w = 2 * (R + 1) * math.sqrt(max(.03, 1 - a * a)); r.box(-w / 2, -cy - (R * 2 / 7) * (i - 2.5) * -1 - 7.3, -.6, w, R * 2 / 7 + .1, 1.2, skyglass if awake else stone) if awake or i < 2 else None
    for s in (-1, 1): q = r.part(f'men{s + 1}', (s * 35, 0, 3), (0, -12 * s, -6 * s)); q.box(-6, -40, -4, 12, 41, 8, spiral).box(-4.4, -46, -3, 8.6, 7, 6, stone).box(-7, -9, -5, 14, 10, 10, stone)
    for i in range(3): w = 40 + 9 * i; r.box(-w / 2, -3.4 + 1.1 * i, -9 - 5 * i, w, 3.6 - 1.1 * i, 14 + 7 * i, stone)
    chain(r, 'vine', [(-38, -1, -4), (-37, 22, -7), (-27, 46, -6), (-8, 60, -5), (12, 61, -4), (26, 52, -6), (34, 42, -7)], (7, 6, 5, 4.5, 3.5, 2.5, 1.5), BARK)
    for i, (x, y, z) in enumerate(((-28, 48, -6), (-7, 62, -5), (14, 62, -4), (29, 51, -6))): q = r.part(f'lf{i}', (x, -y, z), (0, 40 * i, 8)); q.box(-5, -3.2, -5, 10, 6.4, 10, FOLIAGE[i]); q.box(-.3, 3, -2, .6, 7 + 3 * i % 5, .6, TEALSTEM).box(-.6, 9 + 3 * i % 5, -2.2, 1.2, 1.6, 1.2, moon)
    for i in range(4): sprout(r, f'sp{i}', (-44, 45, -30, 33)[i], (-6, -4, -18, -17)[i], i + 1, 1.2)
    finish(h)


def gate_asleep(): gate(False)


def fir():
    """A tree of the dark wood."""
    h = House('dusk_fir', (256, 192)); r = h.r; chain(r, 'trunk', [(0, -2, 0), (1, 20, 1), (-1, 44, 0), (0, 74, 0)], (8, 6, 4, 1.5), BARE)
    for i in range(7):
        y = 20 + 9.4 * i; w = 33 - 4.1 * i
        for s in range(2): r.part(f'lf{i}_{s}', (1.2 * math.sin(i * 2), -y - s, 1.2 * math.cos(i * 3)), (4 * math.sin(i), 45 * s + 23 * i, 4 * math.cos(i * 2))).box(-w / 2, -4.5, -w / 2, w, 9, w, TEAL if i % 3 else NIGHT)
    for i in range(6): a = 1.05 * i; r.box(13 * math.sin(a) - .5, -17 + 2 * rnd(i), 13 * math.cos(a) - .5, 1, 1.5, 1, moon)
    finish(h)


def oak():
    """A crooked one with a round head."""
    h = House('dusk_oak', (288, 160)); r = h.r; chain(r, 'trunk', [(-3, -2, 0), (-1, 12, 1), (4, 26, 0), (1, 40, -2)], (11, 8, 6.5, 4), BARK)
    C = [(1, 52, -2, 27)]
    for i in range(4): a = math.radians(90 * i + 30); e = (4 + 17 * math.sin(a), 40 + 5 * (i % 2), -17 * math.cos(a)); chain(r, f'b{i}', [(3, 24 + 2 * i, 0), (3 + 9 * math.sin(a), 33 + 2 * i, -9 * math.cos(a)), e], (5, 3.5, 2), BARK); C.append((*e, 22))
    for i, (x, y, z, k) in enumerate(C):
        for s in range(2): w = k * (1 - .15 * s); r.part(f'lf{i}_{s}', (x, -y - s, z), (6 * s, 45 * s + 25 * i, 5)).box(-w / 2, -w * .33, -w / 2, w, w * .66, w, (DUSK, NIGHT, NIGHT, DUSK, TEAL)[i])
    finish(h)


def menhir():
    h = House('dusk_menhir', (128, 64)); r = h.r; q = r.part('m', (0, 0, 0), (-4, 6, 4)); q.box(-5.5, -24, -3.5, 11, 25, 7, spiral).box(-4, -28.5, -2.8, 7.6, 5.5, 5.6, stone).box(-6.4, -7, -4.4, 12.6, 8, 8.8, stone)
    sprout(r, 'a', -8, -4, 4, 1.0); fungus(r, 'f0', 7, 0, -5, 1.5, 6); fungus(r, 'f1', 9, 0, -2, 1.0, -6, 3); finish(h)


def blooms():
    h = House('dusk_blooms', (160, 32)); r = h.r
    for i in range(6): a = 2.4 * i; R = 2 + 1.9 * i * .8; sprout(r, f's{i}_', R * math.sin(a), R * math.cos(a), i + 2, 1.0 + .5 * rnd(i, 3))
    for i in range(10): a = 36 * i; q = r.part(f'fern{i}', (7 * math.sin(i * 1.7), 0, 7 * math.cos(i * 2.3)), (0, a, 0)).part(f'ferna{i}', (0, 0, 0), (-52 + 20 * rnd(i), 0, 0)); q.box(-1.2, -7, -.3, 2.4, 7, .5, TEAL)
    finish(h)


def seat():
    """Where they sit when the work is done: a bowl of moonwater with stools round it."""
    h = House('dusk_seat', (224, 48)); r = h.r; LIGHTS.append((V(0, 6, 0), 8))
    for i in range(12): q = r.part(f'rs{i}', (0, 0, 0), (0, 30 * i, 0)); q.box(-2.6, -3.6 - .8 * rnd(i, 2), 6.4, 5.2, 4.4, 3, stone)
    drum(r, 'w_', -3.2, 3, 13.6, moon); [r.part(f'lily{i}', (3.4 * math.sin(2.1 * i), -3.4, 3.4 * math.cos(2.1 * i)), (0, 50 * i, 0)).box(-1.4, -.2, -1.4, 2.8, .4, 2.8, TEALSTEM).box(-.7, -1.2, -.7, 1.4, 1.1, 1.4, (ROSE, VIOLET, ROSE)[i]) for i in range(3)]
    for i in range(5): a = math.radians(72 * i + 20); q = r.part(f'stool{i}', (18 * math.sin(a), 0, -18 * math.cos(a)), (0, -72 * i - 20, 0)); drum(q, f'sl{i}_', -4.4, 4.4, 5.6, BARE); drum(q, f'sc{i}_', -5.8, 1.5, 7.4, RAGS[(0, 3, 2, 4, 1)[i]])
    t = r.part('table', (17, 0, 5)); finish(h)


def piece():
    """What is left where the Light has torn the night: a lump of it, still warm, half a block wide."""
    h = House('dusk_piece', (64, 32)); r = h.r; LIGHTS.append((V(0, 2, 0), 5))
    for i, (x, y, z, w, t, a) in enumerate(((0, 1.6, 0, 2.6, 3.0, 20), (1.5, 1.0, .7, 1.7, 2.0, 50), (-1.4, .9, .9, 1.6, 1.8, 75), (.2, .8, -1.6, 1.5, 1.6, 10), (-.3, 3.2, .1, 1.3, 1.9, 40))): r.part(f'lump{i}', (x, -y, z), (14 * (i % 3 - 1), a, 18 * (i % 2) - 9)).box(-w / 2, -t / 2, -w / 2, w, t, w, moon if i % 2 == 0 else skyglass)
    for i in range(5): a = 72 * i + 15; r.part(f'rag{i}', (1.5 * math.sin(math.radians(a)), 0, 1.5 * math.cos(math.radians(a))), (0, a, 0)).part(f'ragt{i}', (0, -.2, 0), (6, 0, 0)).box(-.9, -.1, 0, 1.8, .3, 1.8 + 1.2 * rnd(i, 3), RAGS[4])
    finish(h)


def pool(level):
    """Moonwater in the grass: first a ring of stones, then a spring that falls out of a stone crescent."""
    h = House(f'dusk_pool{level}', (256, 128) if level == 2 else (192, 64)); r = h.r; R = (11, 15)[level - 1]; LIGHTS.append((V(0, 6, 0), R * .9))
    for i in range(n := (13, 18)[level - 1]):
        a = 360 / n * i; q = r.part(f'rim{i}', (0, 0, 0), (3 * (rnd(i, 1) - .5), a, 0)); w = 2 * math.pi * R / n * .98; t = 2.6 + 1.5 * rnd(i, 2)
        q.box(-w / 2, -t, R - 1.5, w, t + .5, 3.2, stone)
        if level == 2: q.box(-w / 2 - .2, -t - .9, R - 1.9, w + .4, 1.0, 4.0, SILVER if i % 3 == 0 else stone)
    drum(r, 'water_', -2.0, 2.0, 2 * R - 1, moon, 5); [drum(r.part(f'ripple{j}', (1.5 * j - 1, 0, 2 * j - 3)), f'rp{j}_', -2.12 - .03 * j, .2, 5.5 - 1.2 * j, pearl, 3) for j in range(2)]
    for i in range(3 + 2 * level): a = 1.3 + 2.4 * i; d = R * .62; q = r.part(f'lily{i}', (d * math.sin(a), -2.15, d * math.cos(a)), (0, 50 * i, 0)); q.box(-1.5, -.2, -1.5, 3, .4, 3, TEALSTEM); q.box(-.7, -1.3, -.7, 1.4, 1.2, 1.4, (ROSE, VIOLET)[i % 2]) if i % 2 == 0 else None
    for i in range(4 + 3 * level):
        a = 40 * i + 8; x, z = (R + 2.6) * math.sin(math.radians(a)), (R + 2.6) * math.cos(math.radians(a)); L = 6 + 5 * rnd(i, 5); q = r.part(f'reed{i}', (x, 0, z), (0, a, 0)).part(f'reedt{i}', (0, 0, 0), (8 + 8 * rnd(i, 6), 0, 0)); q.box(-.3, -L, -.3, .6, L, .6, TEALSTEM).box(-.6, -L - 2.4, -.6, 1.2, 2.6, 1.2, PLUM if i % 2 else moon)
    if level == 1: fungus(r, 'fg0', -R - 1, 1, 5, 1.0); finish(h); return
    # the crescent, open to the front, its lower horn holds the spring
    P = [V(13 * math.sin(math.radians(a)) * .95, 18 - 13.5 * math.cos(math.radians(a)), R - .5) for a in range(-38, 231, 30)]; W = (5.5, 5.8, 5.6, 5.2, 4.6, 3.8, 3.0, 2.2, 1.5)
    for i in range(len(P) - 1): slab(r, f'moon{i}', P[i], P[i + 1], W[i], W[i] * .7, stone, (0, 0, 1), .5); slab(r, f'glow{i}', P[i] + (0, 0, -W[i] * .36), P[i + 1] + (0, 0, -W[i] * .36), W[i] * .34, .5, moon, (0, 0, 1), .3)
    r.part('foot', (0, 0, R + .5)).box(-7, -6, -3, 14, 6.5, 7, stone).box(-5, -8, -2, 10, 2.4, 5.5, stone)
    e = P[-1]; pod(r, 'hang0', (e[0], e[1] - 24 + .5, e[2] - .2), 1.15, 2.0)
    c = r.part('spout', (0, -8.6, R - 2.2)); c.box(-2.6, 0, -2.6, 5.2, 1.2, 4, SILVER).box(-1.5, -.2, -3.0, 3, .5, 4.2, moon).box(-1.3, 0, -3.2, 2.6, 6.8, .5, moon)
    for s in (-1, 1): q = r.part(f'men{s}', (s * (R + 3), 0, 3), (0, -s * 20, s * 4)); q.box(-2, -10 - 2 * s, -1.5, 4, 11 + 2 * s, 3, stone).box(-.8, -8, -1.75, 1.6, 1.6, .5, moon)
    for i in range(5): sprout(r, f'sp{i}_', (R + 4.5) * math.sin(2.2 + i * .75), (R + 4.5) * math.cos(2.2 + i * .75), i + 5, .9)
    finish(h)


def pool1(): pool(1)
def pool2(): pool(2)


# ==== on the border: what the Light has left there, and what was there before it ====================================
ASH = wood((92, 84, 92), (176, 166, 168), 2301); CHAR = wood((38, 32, 40), (82, 70, 78), 2311)


def beacon(lit=True):
    """The Light has set up a lamp on the land it wants. It looks round and round; where it looks nothing of ours grows."""
    L = light; h = House('candle_beacon' + ('' if lit else '_out'), (224, 128)); r = h.r; W = L.lit_wax(-4, 26) if lit else L.IVORY
    for i, (d, y, hh) in enumerate(((27, 0, 2.2), (21, 2, 2.4), (14.5, 4.2, 2.6), (9, 6.6, 3))): drum(r, f'md{i}_', -y - hh, hh + .2, d, W)
    for i in range(14): a = 25.7 * i + 9 * rnd(i, 2); g = 1.6 + 1.5 * rnd(i, 3); q = r.part(f'run{i}', (0, 0, 0), (0, a, 0)); q.box(-g / 2, -2.6, 11, g, 2.7, 3.2 + 2 * rnd(i, 4), W).box(-g / 2, -5, 8, g, 3, 3, W)
    for i in range(3):
        a = math.radians(120 * i + 60); slab(r, f'leg{i}', V(8.5 * math.sin(a), 3, -8.5 * math.cos(a)), V(2.6 * math.sin(a), 22.5, -2.6 * math.cos(a)), 1.5, 1.3, L.GOLD, (math.sin(a), 0, -math.cos(a)), .3); r.part(f'foot{i}', (8.5 * math.sin(a), -3.4, -8.5 * math.cos(a)), (0, 45, 0)).box(-1.5, -1, -1.5, 3, 2, 3, L.GOLD)
    ring(r, 'tie', (0, 24 - 13, 0), 5.4, 5.4, .9, L.GOLD, 12); drum(r, 'plate_', -24, 1.5, 7.4, L.GOLD); drum(r, 'plat2_', -24.9, 1, 5, L.DARK)
    for i in range(5): a = 1.26 * i + .5; L.taper(r, f'taper{i}', (9 * math.sin(a), -4.3, 9 * math.cos(a)), 1.6 + 2.2 * rnd(i, 6), 1.2) if lit else r.part(f'taper{i}', (9 * math.sin(a), -4.3, 9 * math.cos(a)), (0, 40 * i, 0)).box(-.6, -2.2, -.6, 1.2, 2.3, 1.2, W)
    t = r.part('turn', (0, -25, 0)); g = L.pane if lit else L.DARK
    drum(t, 'lb_', -1.2, 1.2, 6.2, L.GOLD); drum(t, 'lens_', -6.6, 5.6, 4.4, g); drum(t, 'lt_', -7.9, 1.4, 6.4, L.GOLD); drum(t, 'lu_', -9.1, 1.3, 3.6, L.GOLD); t.box(-.6, -11, -.6, 1.2, 2, 1.2, L.GOLD)
    for s in (-1, 1):                                                                             # two eyes, one before and one behind
        q = t.part(f'eye{s + 1}', (0, -3.9, 0), (0, 0 if s < 0 else 180, 0))
        for i, (w, hh) in enumerate(((5.6, 2.6), (4.2, 4.2), (2.6, 5.6))): q.box(-w / 2, -hh / 2, -3.9 - .02 * i, w, hh, 1.6, g)
        for i in range(8): q.part(f'er{s + 1}_{i}', (0, 0, 0), (0, 0, 45 * i)).box(-1.3, -3.6, -4.5, 2.6, .9, 2.4, L.GOLD)
    for s in (-1, 1): t.box(s * 3.6 - .4, -6.8, -2.2, .8, 6, 4.4, L.mirror)
    finish(h)


def beacon_out(): beacon(False)


def scorched():
    """A tree the Light has looked at for too long."""
    h = House('dusk_scorched', (192, 96)); r = h.r; chain(r, 'trunk', [(0, -2, 0), (2, 14, 1), (-2, 30, 0), (3, 44, -2), (1, 54, 0)], (9, 7, 5.5, 4, 1.6), ASH)
    for i, pts in enumerate(([(0, 24, 0), (11, 34, -4), (18, 33, -8), (24, 40, -9)], [(-1, 32, 0), (-10, 41, 5), (-19, 42, 6)], [(2, 42, -2), (9, 50, 4), (12, 60, 5)], [(1, 18, 1), (-7, 24, -7), (-13, 22, -12)])): chain(r, f'b{i}', pts, (4.5, 3, 2, 1.2), ASH if i % 2 else CHAR)
    for i in range(5): a = 1.26 * i; chain(r, f'rt{i}', [(2 * math.sin(a), 6, -2 * math.cos(a)), (8 * math.sin(a), 1.6, -8 * math.cos(a)), (14 * math.sin(a + .2), -2, -14 * math.cos(a + .2))], (4.6, 3.2, 1.6), CHAR)
    finish(h)


def pillar():
    """What is left of a bridge both sides once walked over."""
    h = House('dusk_pillar', (256, 128)); r = h.r
    for j in range(8):
        for k in range(2): q = r.part(f'dr{j}_{k}', (.8 * (rnd(j, 3) - .5), -5.2 * j, .8 * (rnd(j, 4) - .5)), (0, 45 * k + 9 * j, 1.5 * (rnd(j, 5) - .5))); w = 15 - .35 * j + (3 if j in (0, 7) else 0); q.box(-w / 2, -5.3, -w * .36, w, 5.3, w * .72, stone)
    for i in range(6): r.part(f'ar{i}', (0, -41, 0), (0, 0, 0)).box(-6, -2.2 - 1.9 * i - 1.5 * (rnd(i) - .5), -7 - 2.6 * i, 12 - .9 * i * rnd(i, 2), 4.2, 5, stone)
    r.box(-7, -46, -4, 14, 4.5, 13, stone); r.part('carve', (0, -18, -6.1)).box(-4, -4, -.5, 8, 11, 1.4, spiral)
    for i in range(5): q = r.part(f'iv{i}', (-6 + 3 * i, -40 + 4 * rnd(i), -7.2), (0, 0, 4)); q.box(-.3, 0, 0, .6, 9 + 9 * rnd(i, 7), .5, TEALSTEM); [q.box(-1.3, 2 + 4 * k, -.3, 2.6, 2, .7, TEAL) for k in range(3)]
    for i in range(4): a = 1.6 * i; r.part(f'rub{i}', (13 * math.sin(a), 0, 12 * math.cos(a)), (8, 50 * i, 6)).box(-3 - rnd(i), -3.4, -2.5, 6.5, 5, 5, stone)
    finish(h)


def boat():
    """A small boat, long enough for two."""
    h = House('dusk_boat', (192, 96)); r = h.r
    for s in (-1, 1):
        for j, (y, w) in enumerate(((.5, 3.2), (2.6, 4.8), (4.7, 5.8))):
            P = [(0, y + 2.2 + .6 * j, -15 - .9 * j), (w * .72, y + .5, -9), (w, y, 0), (w * .78, y + .4, 8), (w * .35, y + 1.2, 12.5)]
            for k in range(4): A, B = P[k], P[k + 1]; slab(r, f'pl{s + 1}{j}{k}', V(s * A[0], A[1] + 1.1, A[2]), V(s * B[0], B[1] + 1.1, B[2]), 2.5, .8, (BOARD, PLUM, TIMBER)[j], (s, -.25, 0), .25)
    r.box(-3.1, -1.2, -11, 6.2, 1.0, 22, TIMBER); r.box(-4.9, -5, -4, 9.8, .9, 2.8, PALE).box(-4.4, -5, 5, 8.8, .9, 2.8, PALE)
    chain(r, 'prow', [(0, 2, -14.6), (0, 10, -18), (0, 15, -17.2), (0, 15.5, -14)], (2.4, 2, 1.6, 1), TIMBER); pod(r, 'hang0', (0, -15, -14), .9, 1)
    for s in (-1, 1): q = r.part(f'oar{s + 1}', (s * 3, -6, 1), (0, 8 * s, 0)); q.box(-.4, -.4, -9, .8, .8, 16, PALE).box(-1.3, -.3, 7, 2.6, .6, 5, PALE)
    r.part('rug', (0, -5.4, 6.4)).box(-3, -.5, -1.6, 6, .8, 3.2, RAGS[3]); finish(h)


# what has to stay open for the feet, in blocks of the game (x is turned round there); the door looks to -z
for _s in range(3): FREE[f'dusk_tree{_s}'] = lambda x, y, z: y < 3 and abs(x) <= 1 and z < 0 or y < 4 and math.hypot(x, z) < 3.3 and not (x == 0 and z == 2 and y < 1)
FREE['dusk_gate'] = lambda x, y, z: abs(x) <= 2 and 0 <= y <= 5 or y == 0 and z < -1
FREE['dusk_gate_asleep'] = FREE['dusk_gate']
FREE['dusk_gardener'] = lambda x, y, z: y < 3 and (math.hypot(x, z) < 2.5 or x == 0 and z < 0)
FREE['dusk_porter'] = lambda x, y, z: y < 3 and (abs(x) <= 2 and abs(z) <= 1 or x in (1, 2) and z <= -2 and not (y == 1 and z == -2 and x == 2) and False)
ALL = 'tree0 tree1 tree2 porter scout gardener cap caps willow lamp gate gate_asleep fir oak menhir blooms seat beacon beacon_out scorched pillar boat piece pool1 pool2'.split()

if __name__ == '__main__':
    for n in sys.argv[1:] or ALL: globals()[n]()
