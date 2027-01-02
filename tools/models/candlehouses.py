"""Act 1: the houses of the Light's village. Every one has a candle for a chimney: wax runs over the roof and the flame on top
is the mood of the whole house. They stand on the plan of Act1Map.house: 7 x 7 blocks, walls 3 blocks high and one thick, a way
in at the front (-z) and one at the back.
Here 8 units are one block (the game draws them at scale 2). Run: python3 tools/models/candlehouses.py [tall stub goose lamp]."""
import sys, math, os, struct
import numpy as np
import kit
from kit import Model, noise, ramp, _hash
from mobs import speck
from workers import aim, slab, cells, stuff, unit
from radiants import drum, ring, lum
from candlefolk import IVORY, HONEY, AMBER, GOLD, WOOD, DARK, LEATHER, MOSS, WINE, TEAL, RUST, LINEN, STRAW, DOWN, OCHRE, fire, flame, mirror, prism, drip

LIGHTS = []                       # where lit windows are: the plaster round them catches the glow
Q = 1 / kit.D


def rnd(i, j=0, k=0, s=5): return float(_hash(np.int64(i + 500), np.int64(j + 500), np.int64(k + 500), s))


def warm(px, rgb, much=.55, far=7.5):
    g = np.zeros(len(px.p))
    for at, r in LIGHTS:
        d = np.linalg.norm(px.p - at, axis=1); g = np.maximum(g, np.exp(-np.maximum(0, d - r) ** 2 / (far * far * .5)))
    g = (np.floor(g * 9) / 9 * much)[:, None]
    return rgb * (1 - .35 * g), None, np.array((255, 158, 70)) * g * .62 * (.55 + .45 * px.ao)[:, None]


def plaster(lo, hi, seed):
    """Daub laid on by hand: soft patches, bare laths here and there, damp at the foot."""
    def mat(px):
        t = .55 * noise(px.p, .16, seed) + .25 * noise(px.p, .5, seed + 1) + .20 * cells(px, seed + 2, Q)
        rgb = ramp(t, lo, hi) + speck(px, seed + 3, 4)
        crack = np.abs(noise(px.p, .22, seed + 5) - .5) < .013; rgb[crack] *= .80
        bare = noise(px.p, .20, seed + 7) > .83; row = np.floor(px.p[:, 1] * 1.0) % 2 == 0
        rgb[bare] = np.where(row[bare][:, None], (150, 104, 66), (104, 70, 46))
        foot = np.clip((px.p[:, 1] - 16) / 9, 0, 1) * (.4 + .6 * noise(px.p, .4, seed + 9)); rgb *= (1 - .22 * foot)[:, None]
        return warm(px, rgb)
    return mat


CREAM = plaster((204, 176, 136), (242, 220, 182), 1011)
ROSE = plaster((190, 132, 104), (226, 172, 138), 1021)
BUTTER = plaster((210, 168, 98), (244, 208, 138), 1031)


def grained(lo, hi, seed, long=1):
    """Timber: streaks along the longer side of the face, a lighter worn edge."""
    def mat(px):
        a, b = (px.v, px.u) if px.h >= px.w else (px.u, px.v)
        q = np.stack([np.floor(b / Q), np.floor(a * .22 + _hash(np.floor(b / Q).astype(int), 3, px.seed, seed) * 7), np.full(len(a), px.seed)], 1).astype(np.int64)
        t = .6 * _hash(q[:, 0], q[:, 1], q[:, 2], seed + 1) + .4 * noise(px.p, .3, seed + 2)
        rgb = ramp(t, lo, hi); rgb[px.edge < Q] *= 1.16
        knot = (np.abs(b - px.seed % 5 * .4 - .6) < Q) & (np.abs(a % 9 - px.seed % 7) < Q * 1.5); rgb[knot] *= .6
        return warm(px, rgb, .5)
    return mat


BEAM = grained((72, 44, 32), (116, 74, 50), 1041)
PLANK = grained((126, 84, 50), (178, 126, 78), 1051)
DOORW = grained((60, 88, 84), (96, 130, 118), 1061)
DOORR = grained((132, 56, 40), (180, 88, 58), 1071)
DOORO = grained((166, 110, 40), (214, 158, 74), 1081)


def rock(px):
    """One field stone: a tone of its own, lichen, a lit brow."""
    s = px.seed; base = np.array([(132, 112, 100), (152, 130, 112), (116, 102, 98), (162, 142, 112), (140, 116, 104)][s % 5], float)
    t = .55 * noise(px.p, .5, 1091) + .45 * cells(px, 1092, Q); rgb = base * (.78 + .42 * t)[:, None]
    if px.face not in ('up', 'down'): rgb[px.v < Q * 1.5] *= 1.14; rgb[px.h - px.v < Q * 1.5] *= .80
    li = (noise(px.p, .45, 1093) > .72); rgb[li] = rgb[li] * .5 + np.array((126, 128, 74)) * .5
    return warm(px, rgb, .45)


def shingles(cols, seed, rh=2.0, sw=2.2, moss=.0):
    """Rows of wooden or clay tiles, every one with its tone, a shadow under the row above, a few slipped."""
    def mat(px):
        if px.face in ('up', 'down', 'west', 'east'): return warm(px, np.tile(np.array(cols[0], float) * .6, (len(px.u), 1)), .3)
        key = px.seed; row = np.floor((px.h - px.v) / rh).astype(int); inrow = (px.h - px.v) - row * rh          # from the lower edge up
        u = px.u + (row % 2) * sw / 2 + px.seed % 3 * .5; col = np.floor(u / sw).astype(int); inc = u - col * sw
        t = _hash(col, row, key, seed); k = np.minimum((t * len(cols)).astype(int), len(cols) - 1); rgb = np.array(cols, float)[k]
        rgb = rgb * (.86 + .22 * _hash(col, row, key, seed + 1))[:, None] * (.93 + .14 * cells(px, seed + 2, Q))[:, None]
        slip = (_hash(col, row, key, seed + 3) > .86) * Q; low = inrow - slip
        rgb[low < 0] *= .5; rgb[(low >= 0) & (low < Q)] *= 1.20
        rgb *= (1 - .42 * np.clip((inrow - rh * .55) / (rh * .45), 0, 1))[:, None]; rgb[inc < Q] *= .58
        corner = (low < Q) & ((inc < 2 * Q) | (inc > sw - Q)); rgb[corner] *= .6
        if moss: m = noise(px.p, .14, seed + 4) + .25 * cells(px, seed + 5, Q) > 1.07 - moss; rgb[m] = rgb[m] * .35 + np.array((104, 116, 62)) * .65
        return warm(px, rgb, .30, 5)
    return mat


TILES = shingles(((158, 70, 46), (182, 88, 54), (136, 58, 44), (196, 106, 62), (150, 78, 60)), 1101, moss=.16)
SLATE = shingles(((60, 84, 90), (76, 104, 106), (52, 70, 82), (92, 116, 110)), 1111, moss=.2)


def thatch(px):
    """Straw laid down the slope, darker layers, grey and mossy with the years."""
    v = px.v; i = np.floor(px.u / Q).astype(int)
    if px.face in ('up', 'down'): i = np.floor(px.p[:, 0] / Q).astype(int)
    lay = (px.h - v + 1.2 * _hash(i // 2, 1, px.seed, 1121)) % 4.5
    t = .5 * _hash(i, np.floor(v * .35 + _hash(i, 2, px.seed, 1122) * 3).astype(int), px.seed, 1123) + .3 * noise(px.p, .18, 1124) + .2 * cells(px, 1125, Q)
    rgb = ramp(t, (126, 88, 44), (186, 142, 74), (228, 188, 110)); rgb[lay < Q * 1.5] *= .66
    m = noise(px.p, .11, 1126) > .74; rgb[m] = rgb[m] * .55 + np.array((112, 120, 66)) * .45
    return warm(px, rgb, .35, 5)


def pane(px):
    """Old glass with a fire behind it: small leaded lozenges, brighter at the middle."""
    a, b = px.u - px.w / 2, px.v - px.h / 2
    k = np.clip(1.05 - .55 * np.hypot(a / px.w, b / px.h) * 2, 0, 1) * (.86 + .28 * _hash(np.floor((a + b) / 1.5).astype(int), np.floor((a - b) / 1.5).astype(int), px.seed, 1131))
    rgb, _, glow = lum(ramp(k, (196, 96, 30), (250, 166, 62), (255, 214, 120), (255, 244, 200)), .74)
    i, j = np.floor(a / Q).astype(int), np.floor(b / Q).astype(int); lead = ((i + j) % 8 == 0) | ((i - j) % 8 == 0)
    rgb[lead] *= .74; glow[lead] *= .66
    return rgb, None, glow


def petals(c):
    def mat(px): return (np.array(c, float) * (.82 + .3 * cells(px, 1141, Q))[:, None],)
    return mat


LEAF = petals((88, 112, 58)); PINKS = petals((232, 120, 118)); WHITES = petals((246, 226, 190)); BLUES = petals((118, 138, 204))


# ---- parts of a house: y goes up here (Y(3) is 3 units over the ground) -------------------------------------------
class House:
    def __init__(self, name, size):
        self.m = Model(name, size); self.r = self.m.root.part('house', (0, 24, 0)); self.n = 0; LIGHTS.clear()

    def id(self, s): self.n += 1; return f'{s}{self.n}'

    def side(self, k): return self.r.part(self.id('side'), (0, 0, 0), (0, -90 * k, 0))      # k: 0 front, 1 right hand (+x), 2 back, 3 left

    def bx(self, p, x0, y0, z0, x1, y1, z1, mat): p.box(x0, -y1, z0, x1 - x0, y1 - y0, z1 - z0, mat)

    def lit(self, p, x, y, z, r): LIGHTS.append(((p.world @ np.array((x, -y, z, 1)))[:3], r))


def window(h, p, x, y, w, t, z, box=None, shut=None):
    """A lit window in a wall whose outer face is at z: frame, panes, a sill, flowers, shutters."""
    a, b = x - w / 2, x + w / 2
    h.bx(p, a, y, z - .25, b, y + t, z + .3, pane); h.lit(p, x, y + t / 2, z - .5, max(w, t) * .42)
    for c in ((a - .8, y - .5, a + .3, y + t + .5), (b - .3, y - .5, b + .8, y + t + .5), (a - .8, y + t - .2, b + .8, y + t + .9)): h.bx(p, c[0], c[1], z - .9, c[2], c[3], z + .2, BEAM)
    h.bx(p, x - .3, y, z - .7, x + .3, y + t, z, BEAM); h.bx(p, a, y + t * .52, z - .65, b, y + t * .52 + .5, z, BEAM)
    h.bx(p, a - 1.3, y - 1.1, z - 1.8, b + 1.3, y - .2, z + .2, PLANK)
    if shut:
        for s in (-1, 1):
            q = p.part(h.id('shutter'), (x + s * (w / 2 + .7), -(y + t / 2), z - .6), (0, s * (14 + 10 * rnd(h.n)), 0))
            x0 = 0 if s > 0 else -w * .55; q.box(x0, -t / 2 - .3, -.35, w * .55, t + .6, .7, shut).box(x0 - .05, -t / 2 + .7, -.6, w * .55 + .1, .7, .4, BEAM).box(x0 - .05, t / 2 - 1.3, -.6, w * .55 + .1, .7, .4, BEAM)
    if box:
        h.bx(p, a - .6, y - 2.7, z - 3.0, b + .6, y - .9, z - .6, PLANK)
        for i in range(int(w * 1.1)):
            u = a + .2 + i * (w - .4) / max(1, int(w * 1.1) - 1); g = 1.0 + 1.5 * rnd(i, h.n); q = p.part(h.id('plant'), (u, -(y - 1.1), z - 1.8 - .5 * rnd(i, 2)), (-12 + 20 * rnd(i, 3), 40 * i, 16 * (rnd(i, 4) - .5)))
            q.box(-.25, -g, -.25, .5, g, .5, LEAF).box(-.7, -g - .5, -.7, 1.4, 1.0, 1.4, box[i % len(box)])
            if i % 2: q.box(-.5, .2, -1.4, 1, 1.6, .5, LEAF)


def stones(h, p, x0, x1, z, top=5, deep=1.0):
    """The foot of a wall out of field stones."""
    y = 0; j = 0
    while y < top:
        hh = 2.2 + .9 * rnd(j, h.n, 1); x = x0 - 1.5 * rnd(j, 7)
        while x < x1:
            w = 2.8 + 3.2 * rnd(int(x * 3), j, h.n); a, b = max(x, x0), min(x + w, x1)
            if b - a > .8: d = deep * (.55 + .7 * rnd(int(x * 5), j, 9)); h.bx(p, a + .08, y, z - d, b - .08, min(y + hh, top + .6) - .1, z + .3, rock)
            x += w
        y += hh; j += 1


def frame_wall(h, k, mat, W=28, y0=0, top=24, T=7, door=False, posts=(), braces=(), foot=5, gap=4):
    """One wall: daub between timbers; door: an opening 1 block wide and 2 high."""
    p = h.side(k); z = -W; e = W - (0 if k % 2 == 0 else T)                                     # the front and the back take the corners
    if door:
        for a, b in ((-e, -gap), (gap, e)): h.bx(p, a, y0, z, b, top, z + T, mat)
        h.bx(p, -gap, 16, z, gap, top, z + T, mat)
        for a, b in ((-gap - 1.9, -gap), (gap, gap + 1.9)): h.bx(p, a, 0, z - 1.1, b, 16.6, z + T + .6, BEAM)
        h.bx(p, -gap - 2.6, 16, z - 1.4, gap + 2.6, 18.2, z + T + .6, BEAM)
    else: h.bx(p, -e, y0, z, e, top, z + T, mat)
    if foot:
        for a, b in (((-W - .6, -gap - 2), (gap + 2, W + .6)) if door else ((-W - .6, W + .6),)): stones(h, p, a, b, z, foot)
    for s in (-1, 1): h.bx(p, s * (W - 1.6) - 1.9, y0 + foot, z - .9 - .05 * k, s * (W - 1.6) + 1.9, top, z + .2, BEAM)
    for x in posts: h.bx(p, x - 1.1, y0 + foot, z - .7, x + 1.1, top, z + .1, BEAM)
    h.bx(p, -W - .4, top - 2.2, z - .95, W + .4, top, z + .1, BEAM)
    for xa, ya, xb, yb in braces: slab(p, h.id('brace'), (p.world @ np.array((xa, -ya, z - .3, 1)))[:3], (p.world @ np.array((xb, -yb, z - .3, 1)))[:3], 1.7, .8, BEAM, p.world[:3, 2])
    return p


def leaf(h, p, W, mat, ang, side=-1, gap=4):
    """The door itself, standing open inwards on its strap hinges."""
    q = p.part(h.id('door'), (side * gap, 0, -W + 1), (0, -side * ang, 0)); x = 0 if side < 0 else -7.4
    q.box(x, -15.6, -.5, 7.4, 15.4, 1, mat)
    for y in (3, 12): q.box(x - .05, -y - .6, -.8, 6.4, 1.1, 1.6, DARK)
    q.box(x + (5.9 if side < 0 else .7), -8.2, -1.2, .9, .9, 2.4, GOLD)
    return q


def gable(h, prof, L, mat, t=1.6, seg=5, sag=1.6, turn=0, over=.9, lift=0, rag=True, wob=.5, skip=None):
    """A roof along z (turn 90: along x). prof: (half width, height) from the eaves to the ridge; it sags with the years."""
    p = h.r.part(h.id('roof'), (0, 0, 0), (0, turn, 0)); M = p.world
    def P(s, j, a):                                                                              # a: -1..1 along the ridge
        x, y = prof[j]; d = sag * (1 - a * a) * (.3 + .7 * j / (len(prof) - 1)); return (M @ np.array((s * (x + (.5 if j == 0 else 0)), -(y - d + lift + wob * (rnd(int(a * 9), j, s) - .5) * (j < len(prof) - 1)), a * L, 1)))[:3]
    for s in (-1, 1):
        for i in range(seg):
            a, b = -1 + 2 * i / seg, -1 + 2 * (i + 1) / seg
            for j in range(len(prof) - 1):
                if skip and skip(s, i, j): continue
                lo = (P(s, j, a) + P(s, j, b)) / 2; hi = (P(s, j + 1, a) + P(s, j + 1, b)) / 2; al = (P(s, j, b) - P(s, j, a) + P(s, j + 1, b) - P(s, j + 1, a)) / 2
                sl = lo - hi; nrm = unit(np.cross(sl, al)); nrm = nrm if nrm[1] < 0 else -nrm
                n0 = nrm * (.35 * (rnd(i, j, s + 3)))
                q, l = aim(p, h.id('course'), hi + n0, lo + n0 + nrm * .5, nrm); w = np.linalg.norm(al) + .3
                q.box(-w / 2, -over, -t / 2, w, l + over * 1.6, t, mat)
                if j == 0 and rag:                                                              # loose ends over the eaves
                    u = -w / 2
                    while u < w / 2 - .5:
                        c = min(1.6 + 1.4 * rnd(int(u * 7), i, s), w / 2 - u); q.box(u + .06, l + over * .5, -t / 2 - .12, c - .12, .6 + 1.5 * rnd(int(u * 5), i, s + 9), t * .8, mat); u += c
    return p, P


def ridge(h, p, P, top, seg, mat, w=3.4, t=1.5):
    for i in range(seg * 2):
        a, b = -1.03 + 2.06 * i / (seg * 2), -1.03 + 2.06 * (i + 1) / (seg * 2)
        A, B = P(1, top, a), P(1, top, b); mid = np.array((0, -.5 - .25 * (i % 2), 0))
        for s in (-1, 1): q, l = aim(p, h.id('cap'), A + mid, B + mid, (p.world[:3, 0] * s + np.array((0, -1.25, 0)))); q.box(-w / 2 + (.9 * s), -.2, -t / 2, w, l + .4, t, mat)


def gable_wall(h, prof, z, y0, mat, T=3, turn=0, timbers=True, inset=1.5):
    """The triangle under a roof, in steps of one board, with a king post and ties."""
    p = h.r.part(h.id('peak'), (0, 0, 0), (0, turn, 0)); s = -1 if z < 0 else 1
    xs, ys = [q[0] - inset for q in prof][::-1], [q[1] for q in prof][::-1]                    # np.interp wants rising x
    top = np.interp(0, xs, ys) - 1.2; y = y0; n = 0
    while y < top - .5:
        hh = min(1.5, top - y); w = np.interp(-(y + hh * .8), [-v for v in ys], xs)
        if w > .6: h.bx(p, -w, y, min(z, z - s * T), w, y + hh + .02, max(z, z - s * T), mat)
        y += hh; n += 1
    return p


def lit_wax(top, far):
    """The wax of a burning candle: near the flame the light goes through it."""
    def mat(px):
        t = .35 * cells(px, 1151, Q) + .65 * noise(px.p, .2, 1152); rgb = ramp(t, (214, 190, 150), (250, 236, 206))
        k = np.clip(1 - (px.p[:, 1] - top) / far, 0, 1) ** 1.6; k = (np.floor(k * 10) / 10)[:, None]; rgb[px.edge < Q] *= 1.05
        return rgb * (1 - .55 * k) * .92, None, np.array((255, 176, 84)) * .66 * k + rgb * .06
    return mat


def bees(px):
    """Beeswax that has flowed down and set: streaks along the fall, honey at the foot, light at the crown."""
    x, y, z = px.p.T; a = np.arctan2(x, z); flow = np.stack([np.sin(a) * 9, y * .05, np.cos(a) * 9], 1)
    t = .50 * noise(flow, .9, 1161) + .25 * noise(flow * (1, 3, 1), 2.1, 1162) + .25 * noise(px.p, .22, 1163)
    rgb = ramp(t * 1.1, (186, 112, 44), (226, 158, 76), (246, 196, 112), (254, 226, 156)) * (.95 + .1 * cells(px, 1164, Q))[:, None]
    k = (np.floor(np.clip(1 - (y + 38) / 52, .10, 1) ** 1.5 * 12) / 12)[:, None]                 # y = -38 at the crown
    return rgb * (1 - .34 * k), None, np.array((255, 164, 66)) * .50 * k * (.4 + .6 * px.ao)[:, None] + rgb * .05


def candle(h, x, z, y0, y1, w, k, runs=10, seed=1, mat=None):
    """The chimney: a candle as thick as a barrel, run over on all sides, and its flame."""
    c = h.r.part('candle', (x, 0, z), (3 * (rnd(seed) - .5), 0, 5 * (rnd(seed, 2) - .5)))
    mat = mat or lit_wax(24 - y1, 26 + w); y = y0; i = 0
    while y < y1: hh = min(5.5 + 2 * rnd(i, seed), y1 - y); drum(c, f'wax{i}_', -(y + hh), hh + .1, w * (1.10 - .045 * i), mat); y += hh; i += 1
    drum(c, 'rim_', -y1 - .7, 2.0, w * 1.12, mat); drum(c, 'melt_', -y1 - .8, .6, w * .84, HONEY)
    for j in range(runs):
        a = 2 * math.pi * (j + .4 * rnd(j, seed)) / runs; L = (y1 - y0) * (.25 + .7 * rnd(j, seed, 3)); g = 1.1 + 1.1 * rnd(j, seed, 4); q = c.part(f'run{j}', (math.sin(a) * w * .5, -y1, math.cos(a) * w * .5), (0, math.degrees(a), 0))
        q.box(-g / 2, -.6, -.7, g, L * .6, 1.5, mat).box(-g / 2 - .15, L * .5, -.6, g + .3, L * .5, 1.7, mat).box(-g / 2 - .3, L * .94, -.5, g + .6, 1.7, 1.9, mat)
    flame(c, (0, -y1 - .8, 0), k)
    return c


def lantern(parent, name, at, k=1.0, mat=GOLD):
    """A little lamp on a chain; at in the frame of its parent."""
    q = parent.part(name, at); q.box(-.12, 0, -.12, .24, 1.6 * k, .24, DARK).box(-1.1 * k, 1.5 * k, -1.1 * k, 2.2 * k, .6 * k, 2.2 * k, mat).box(-.8 * k, 2.0 * k, -.8 * k, 1.6 * k, 2.3 * k, 1.6 * k, pane).box(-1.0 * k, 4.2 * k, -1.0 * k, 2 * k, .5 * k, 2 * k, mat)
    return q


def sign(h, p, x, y, z, draw):
    """An iron arm over the street and what the house lives by."""
    a = p.part(h.id('arm'), (x, -y, z)); a.box(-.4, -.4, -9, .8, .8, 9.4, DARK).box(-.4, -2.4, -9.3, .8, 2.6, .8, GOLD); slab(a, h.id('stay'), (a.world @ np.array((0, 4, .4, 1)))[:3], (a.world @ np.array((0, .2, -6, 1)))[:3], .6, .6, DARK, a.world[:3, 0])
    s = a.part('sign', (0, .6, -5.6)); s.box(-.1, -.4, -2.2, .2, 1.8, .2, DARK).box(-.1, -.4, 2.0, .2, 1.8, .2, DARK); draw(s); return s


def inside(h, top=24, W=21):
    """What one sees through the door: joists and a lamp."""
    h.bx(h.r, -W - 1, top - .9, -W - 1, W + 1, top + 2.3, W + 1, PLANK)
    for x in (-14, -4.5, 4.5, 14): h.bx(h.r, x - 1, top - 2.6, -W, x + 1, top - .8, W, BEAM)
    lantern(h.r, 'lamp_in', (0, -top + 2.5, 0), 1.3)


def ivy(h, p, x, y0, y1, z, n, mat=LEAF, spread=2.4):
    for i in range(n):
        y = y0 + (y1 - y0) * i / n; q = p.part(h.id('ivy'), (x + spread * 2 * (rnd(i, h.n) - .5) * (1 - .5 * i / n), -y, z - .7), (8, 30 * (rnd(i, 3) - .5), 90 * rnd(i, 5))); w = 1.6 + 1.4 * rnd(i, 7); q.box(-w / 2, -w / 2, -.35, w, w, .6, mat)


# ---- light enough for the game ------------------------------------------------------------------------------------
LIVE = {'turn', 'wick', 'sign', 'lamp_door', 'vane', 'halo0', 'halo1', 'halo2'} | {f'{k}{i}' for k in ('hang', 'cloth', 'bee') for i in range(8)} | {f'thread{i}' for i in range(8)}
_SEEN = None


def _seen(i):
    """Which faces of box i can be seen at all, from the street or from the room inside."""
    boxes, inv, lo, hi, dirs = _SEEN; b = boxes[i]; M = b.part.world; out = []
    for name, fu, fv, w, h, o, U, V, N in b.faces():
        g = [.04, .28, .5, .72, .96]; P = np.array([np.array(o) + a * w * U + c * h * V for a in g for c in g]) @ M[:3, :3].T + M[:3, 3]; n = M[:3, :3] @ N; P = P + n * .04
        D = dirs[dirs @ n > .03]; ok = False
        keep = np.arange(len(boxes)) != i
        for k in range(0, len(D), 12):
            d = D[k:k + 12]; O = np.repeat(P, len(d), 0); R = np.tile(d, (len(P), 1)); near = np.full(len(O), 1e9)
            o2 = np.einsum('bij,nj->bni', inv[keep][:, :3, :3], O) + inv[keep][:, None, :3, 3]; r2 = np.einsum('bij,nj->bni', inv[keep][:, :3, :3], R); r2 = np.where(np.abs(r2) < 1e-9, 1e-9, r2)
            a, c = (lo[keep][:, None] - o2) / r2, (hi[keep][:, None] - o2) / r2; t0, t1 = np.minimum(a, c).max(2), np.maximum(a, c).min(2)
            near = np.where((t0 < t1) & (t1 > 1e-3), np.maximum(t0, 0), 1e9).min(0)
            away = near > 1e8
            away &= ~((R[:, 1] > 0) & (O[:, 1] + R[:, 1] * 400 > 24) & (O[:, 1] > 23.9))                # under the ground nobody stands
            if away.any(): ok = True; break
            for f in (.25, .5, .75, .98):
                q = O + R * (near * f)[:, None]
                if ((np.abs(q[:, 0]) < 20.5) & (np.abs(q[:, 2]) < 20.5) & (q[:, 1] > 1.5) & (q[:, 1] < 23.5) & (near > .2)).any(): ok = True; break
            if ok: break
        out.append(ok)
    return out


def finish(h):
    """Paints the house, then writes it in two pieces: the quads that never move and are ever seen (houses/<name>.bin, for the
    mesh of the chunk or one buffer) and a small mesh of what lives: flame, sign, lamp, vane, threads."""
    import multiprocessing as mp
    from PIL import Image
    global _SEEN
    m = h.m; m.pack(); m.paint(); m.java('Live', LIVE)
    alive = lambda p: p.name in LIVE or (p.parent is not None and alive(p.parent))
    boxes = [b for b in m.boxes if not alive(b.part)]; rng = np.random.default_rng(3); d = rng.normal(size=(96, 3)); d /= np.linalg.norm(d, axis=1)[:, None]
    _SEEN = boxes, np.array([np.linalg.inv(b.part.world) for b in boxes]), np.array([b.o for b in boxes]), np.array([b.o + b.s for b in boxes]), d
    if os.environ.get('FAST'): seen = [[True] * 6] * len(boxes)                                        # a look at it, not for the game
    else:
        with mp.get_context('fork').Pool(4) as pool: seen = pool.map(_seen, range(len(boxes)), 4)
    base, eyes = (np.asarray(Image.open(os.path.join(kit.TEX, m.name + e + '.png')), float) for e in ('', '_eyes'))
    W, H = m.size; out = []; faces = 0
    for b, ok in zip(boxes, seen):
        M = b.part.world
        for (name, fu, fv, w, hh, o, U, V, N), see in zip(b.faces(), ok):
            faces += 1
            if not see: continue
            u0, v0 = b.uv[0] + fu, b.uv[1] + fv; x0, y0, x1, y1 = (int(round(v * kit.D)) for v in (u0, v0, u0 + w, v0 + hh)); x0, y0 = min(x0, W * kit.D - 1), min(y0, H * kit.D - 1); cut = (slice(y0, max(y1, y0 + 1)), slice(x0, max(x1, x0 + 1)))
            g = eyes[cut][..., :3].mean(); a = base[cut][..., :3].mean(); light = min(15, int(round(21 * g / max(1, a + g))))
            q = []
            for s, t in ((0, 0), (0, 1), (1, 1), (1, 0)):
                p = M[:3, :3] @ (np.array(o) + s * w * U + t * hh * V) + M[:3, 3]; q += [-p[0] / 8, (24 - p[1]) / 8, p[2] / 8, (u0 + s * w) / W, (v0 + t * hh) / H]
            n = M[:3, :3] @ N; out.append(struct.pack('>23fB', *q, -n[0], -n[1], n[2], light))
    d = os.path.join(kit.MAIN, 'resources', 'assets', 'fadedworld', 'houses'); os.makedirs(d, exist_ok=True)
    open(os.path.join(d, m.name + '.bin'), 'wb').write(struct.pack('>i', len(out)) + b''.join(out))
    # one picture for the atlas of the blocks: the glow is laid in, how much a quad shines by itself stands in its last byte
    full = base.copy(); full[..., :3] = np.clip(base[..., :3] + eyes[..., :3], 0, 255); t = os.path.join(kit.TEX, '..', 'block'); Image.fromarray(full.astype(np.uint8)).save(os.path.join(t, m.name + '.png'))
    print(f'{m.name}: {faces} faces, {len(out)} are ever seen')


# ==== the house of the mirrors: narrow, two floors, a roof like a hat =============================================
def tall():
    h = House('candle_house_tall', (512, 320))
    br = ((-26, 6, -19, 21), (26, 6, 19, 21))
    p0 = frame_wall(h, 0, CREAM, door=True, posts=(-17,), braces=())
    p2 = frame_wall(h, 2, CREAM, door=True, posts=(-17, 17), braces=br)
    p1 = frame_wall(h, 1, CREAM, posts=(-9, 9), braces=br); p3 = frame_wall(h, 3, CREAM, posts=(-9, 9), braces=br)
    window(h, p0, 16, 9, 9, 9, -28, (PINKS, WHITES, PINKS), DOORW); window(h, p1, 0, 9, 10, 9, -28, (WHITES, BLUES), DOORW); window(h, p3, 0, 9, 10, 9, -28, (PINKS, WHITES), DOORW)
    leaf(h, p0, 28, DOORW, 72); leaf(h, p2, 28, DOORW, 66, 1); inside(h)
    # the upper floor leans out over the street on carved beams
    for k in range(4):
        p = h.side(k)
        for x in range(-27, 28, 9): h.bx(p, x - 1.1, 23.6, -31.6 - .01 * k, x + 1.1, 26.0, -26, BEAM)
        h.bx(p, -31, 26, -31 - .01 * k, 31, 28.2, -27, PLANK)
    U = 30
    u = [frame_wall(h, k, ROSE if k % 2 else CREAM, U, 28, 42, 3, foot=0, posts=(-13, 13) if k % 2 == 0 else (-15, 0, 15), braces=((-28, 29, -15, 41), (28, 29, 15, 41)) if k % 2 == 0 else ((-28, 29, -17, 41), (28, 29, 17, 41))) for k in range(4)]
    window(h, u[0], -6, 30.5, 8, 8, -U, None, None); window(h, u[0], 6, 30.5, 8, 8, -U, None, None); window(h, u[2], 0, 30.5, 9, 8, -U, None, DOORW)
    for k in (1, 3): window(h, u[k], -7.5, 31, 7, 7, -U); window(h, u[k], 7.5, 31, 7, 7, -U)
    prof = ((36, 38.5), (30.5, 43.5), (25, 52), (19, 62), (12, 73), (5.5, 83), (0, 90))
    rp, P = gable(h, prof, 35, TILES, seg=5, sag=2.6); ridge(h, rp, P, len(prof) - 1, 5, TILES)
    for z in (-30.5, 30.5):
        g = gable_wall(h, prof, z, 42, CREAM if z < 0 else ROSE)
        s = -1 if z < 0 else 1; f = h.side(0 if z < 0 else 2)
        h.bx(f, -1.1, 42, -31.3, 1.1, 84, -30.2, BEAM); h.bx(f, -18.5, 59, -31.2, 18.5, 61, -30.2, BEAM)
        for q in (-1, 1): slab(f, h.id('brace'), (f.world @ np.array((q * 15, -43, -30.9, 1)))[:3], (f.world @ np.array((q * 2, -58, -30.9, 1)))[:3], 1.7, .8, BEAM, f.world[:3, 2])
        # the great round window under the ridge: a lens, or an eye
        d = f.part(h.id('rose'), (0, -51, -31.4)); h.lit(d, 0, 0, -.5, 5)
        for i, (w, hh) in enumerate(((11, 4.6), (9.8, 7.4), (7.4, 9.8), (4.6, 11))): d.box(-w / 2, -hh / 2, -.5 - .02 * i, w, hh, .9, pane if z > 0 else mirror)
        for i in range(12): d.part(h.id('rim'), (0, 0, 0), (0, 0, i * 30)).box(-1.75, -6.5, -1.0, 3.5, 1.3, 1.6, GOLD)
        # barge boards
        for q in (-1, 1):
            for j in range(len(prof) - 1):
                A, B = np.array(P(q, j, -1 if z < 0 else 1)), np.array(P(q, j + 1, -1 if z < 0 else 1)); off = np.array((-q * .5, 1.3, s * .7)); slab(rp, h.id('barge'), B + off, A + off, 2.6, 1.1, BEAM, (0, 0, 1), .35)
    # a small roof of its own over the door, and the mirror maker's sign
    for i in range(6): a = -1 + i * .4; q = p0.part(h.id('hood'), (a * 7.5, -20.4 - .5 * (i % 2) * .4, -28.5), (-58, 0, 0)).box(-1.6, -.2, -.5, 3.15, 6.6 + .5 * rnd(i, 4), .9, TILES)
    for q in (-1, 1): slab(p0, h.id('hoodarm'), (q * 7.2, 24 - 16.5, -28.5), (q * 7.2, 24 - 17.6, -32), 1, 1, BEAM, (1, 0, 0))
    def draw(s):
        for i, (w, hh) in enumerate(((6.4, 2.8), (4.6, 4.6), (2.8, 6.4))): s.box(-.35 - .02 * i, 1.4 + (6.4 - hh) / 2, -w / 2, .7, hh, w, mirror)
        for i in range(8): s.part(h.id('srim'), (0, 4.6, 0), (i * 45, 0, 0)).box(-.6, -3.9, -1.5, 1.2, .9, 3, GOLD)
    sign(h, p0, -22, 21.5, -28.5, draw)
    lantern(p0, 'lamp_door', (7.5, -20, -31.5), 1.2)
    candle(h, 15, 9, 52, 88, 11, 2.3, 11)
    # prisms on threads under the eaves
    for i in range(6): q = h.r.part(f'thread{i}', (-33.5, -38.5, -25 + i * 10)); L = 3 + 3 * rnd(i, 6); q.box(-.1, 0, -.1, .2, L, .2, GOLD).part(f'glass{i}', (0, L + .8, 0), (0, 45, 45)).box(-.9, -.9, -.5, 1.8, 1.8, 1, prism)
    ivy(h, p0, -25.5, 4, 26, -28.6, 15); ivy(h, p1, 24, 3, 22, -28.6, 12)
    finish(h)


def spire(h, name, at, base, tiers, mat, t=1.6, over=.8, rag=True, wob=.5, step=.5):
    """A roof over a many-sided plan. tiers: (scale, height, dx, dz) from the eaves up."""
    p = h.r.part(name, at); M = p.world; n = len(base)
    def V(i, j):
        k, y, dx, dz = tiers[j]; x, z = base[i % n]; return (M @ np.array((x * k + dx, -y + wob * (rnd(i % n, j) - .5), z * k + dz, 1)))[:3]
    for j in range(len(tiers) - 1):
        for i in range(n):
            a, b, c, d = V(i, j), V(i + 1, j), V(i, j + 1), V(i + 1, j + 1); lo, hi = (a + b) / 2, (c + d) / 2; al = b - a; nr = unit(np.cross(lo - hi, al)); ou = lo - (M @ np.array((0, 0, 0, 1)))[:3]; ou[1] = -3; nr = nr if nr @ ou > 0 else -nr
            q, l = aim(p, h.id('tier'), hi, lo + nr * step, nr); w0, w1 = np.linalg.norm(d - c), np.linalg.norm(al)
            for f0, f1 in ((0, .5), (.5, 1)):                                                     # two widths, so that the corners close
                w = w0 + (w1 - w0) * (f0 + f1) / 2 + .7; q.box(-w / 2, l * f0 - over * (f0 == 0), -t / 2 + .05 * (f0 > 0), w, l * (f1 - f0) + over * (1 if f0 == 0 else 1.5), t, mat)
            if j == 0 and rag:
                u = -w1 / 2
                while u < w1 / 2 - .5: c_ = min(1.6 + 1.4 * rnd(int(u * 7), i), w1 / 2 - u); q.box(u + .06, l + over * .4, -t / 2 - .12, c_ - .12, .7 + 1.6 * rnd(int(u * 5), i, 9), t * .8, mat); u += c_
    return p, V


# ==== the burnt-down one: round-shouldered, the whole roof is wax, the whole house is a candle ====================
def stub():
    h = House('candle_house_stub', (512, 384))
    p0 = frame_wall(h, 0, BUTTER, door=True, posts=()); p2 = frame_wall(h, 2, BUTTER, door=True, posts=(16,)); p1 = frame_wall(h, 1, BUTTER, posts=(-14, 14)); p3 = frame_wall(h, 3, BUTTER, posts=(0,))
    window(h, p0, -16, 8.5, 10, 10, -28, (WHITES, PINKS, WHITES), DOORO); window(h, p0, 16, 8.5, 8, 9, -28, None, DOORO)
    window(h, p1, 0, 8.5, 11, 9, -28, (PINKS, WHITES), None); window(h, p3, -13, 8.5, 8, 9, -28, None, DOORO); window(h, p3, 13, 8.5, 8, 9, -28, (BLUES, WHITES)); window(h, p2, -15, 9, 8, 8, -28, None, DOORO)
    leaf(h, p0, 28, DOORO, 78); leaf(h, p2, 28, DOORO, 60, 1); inside(h)
    # corners rounded with buttresses of run wax
    W = bees; cs = ((-1, -1), (1, -1), (1, 1), (-1, 1))
    for i, (a, b) in enumerate(cs):
        q = h.r.part(f'corner{i}', (a * 27.4, 0, b * 27.4), (0, 0, 0))
        for j, (w, y0, y1) in enumerate(((6.4, 15, 27), (5.2, 7, 17), (7.0, 5.6, 8), (4.2, 0, 7), (9.0, 0, 1.4))): drum(q, f'c{i}_{j}_', -y1, y1 - y0, w - .6 * (i % 2), W)
    base = ((-34, -24), (-24, -34), (24, -34), (34, -24), (34, 24), (24, 34), (-24, 34), (-34, 24))
    wax = spire(h, 'roof', (0, 0, 0), base, ((.97, 21.6, 0, 0), (1.03, 24.6, 0, 0), (1.01, 28.6, 0, 0), (.95, 33, .1, 0), (.85, 37.6, .3, 0), (.73, 41.6, .5, .1), (.60, 45.4, .8, .2), (.47, 49.4, 1.1, .3), (.37, 54, 1.4, .4), (.33, 59, 1.5, .5)), W, 2.4, .5, False, .5, .05)[1]
    # it has run over the eaves: curtains of drops, the long ones between the windows
    for i in range(8):
        a, b = wax(i, 0), wax(i + 1, 0); L = np.linalg.norm(b - a); n = int(L / 2.6); nr = unit(np.array((a[0] + b[0], 0, a[2] + b[2]))); ang = math.degrees(math.atan2(-nr[0], -nr[2]))
        for j in range(n):
            f = (j + .5) / n; P = a + (b - a) * f - nr * .9; g = 2.2 + 1.3 * rnd(i, j, 2); l = (1.2 + 3.6 * rnd(i, j, 3) + (7 if rnd(i, j, 4) > .80 and abs(P[0]) > 9 else 0)) * (.5 if abs(P[0]) < 8 and i in (1, 5) else 1)
            q = h.r.part(f'drop{i}_{j}', P - np.array((0, 24, 0)), (0, ang, 0)); q.box(-g / 2, -3.0, -1.1, g, l + 2, 2.2, W).box(-g * .36, l - 1.2, -.85, g * .72, 2.0, 1.7, W).box(-g * .46, l + .5, -1.05, g * .92, 1.5, 2.1, W)
    # older runs down the slope, from the crown
    for i in range(34):
        k = i % 8; f = .12 + .76 * rnd(i, 21); j1 = 8 - i % 3; j0 = max(1, j1 - 2 - int(5 * rnd(i, 23))); g = 1.9 + 1.7 * rnd(i, 22)
        pt = lambda j: wax(k, j) * (1 - f) + wax(k + 1, j) * f
        for j in range(j1, j0, -1):
            A, B = pt(j), pt(j - 1); al = wax(k + 1, j) - wax(k, j); nr = unit(np.cross(B - A, al)); nr = nr if nr[1] < 0 else -nr
            slab(h.r, f'vein{i}_{j}', A + nr * .9, B + nr * .9, g * (1 + .07 * (j1 - j)), 1.9, W, nr, .5)
        h.r.part(f'bead{i}', B + nr * 1.0 - np.array((0, 24, 0)), (20, 40 * i, 10)).box(-g * .56, -1.2, -g * .56, g * 1.12, 2.3, g * 1.12, W)
    candle(h, 1.5, .5, 56, 68, 23, 3.9, 16, 7, bees)
    # two dormers that look like half-closed eyes
    for s, k in ((-1, 0), (1, 0), (0, 2)):
        p = h.side(k); x = s * 12.5; h.bx(p, x - 4.6, 28, -33.5, x + 4.6, 36.5, -20, BUTTER); window(h, p, x, 29.5, 6.4, 5.6, -33.5)
        for i in range(5): u = -1 + .5 * i; q = p.part(h.id('lid'), (x + u * 5, -37.6 + 1.5 * u * u, -28), (6, 0, u * 24)); q.box(-1.7, -1.2, -8.2 - .5 * (i % 2), 3.4, 2.2, 15, W).box(-1.1, .4, -8.5, 2.2, 1.6 + 2.2 * rnd(i, s + 3, k), 1.5, W)
    # a brass horn on the roof: he wants to hear the street
    v = h.r.part('mast', (-19, -40, 13)); v.box(-.5, -14, -.5, 1, 20, 1, GOLD); v = v.part('vane', (0, -14, 0), (0, 35, 0))
    for i, (w, l) in enumerate(((1.4, 3.4), (2.0, 3), (3.0, 2.4), (4.6, 1.8))): v.box(-w / 2, -w / 2 - .4 * i, -2 - sum(((3.4, 3, 2.4, 1.8)[:i + 1])), w, w, l, GOLD)
    v.box(-2.9, -4.2, -13.2, 5.8, 5.8, .9, GOLD); v.box(-2.3, -3.6, -13.3, 4.6, 4.6, .3, DARK); v.box(-.4, -.4, -2, .8, .8, 6, GOLD).box(-.3, -2.2, 3.4, .6, 4.4, 2.6, GOLD)
    def draw(s):
        for i in range(3): L = (4.6, 6.0, 3.8)[i]; q = s.part(f'taper{i}', (0, 1.6, -2.4 + 2.4 * i)); q.box(-.7, 0, -.7, 1.4, L, 1.4, IVORY).box(-.15, L, -.15, .3, .8, .3, DARK).box(-.45, L + .6, -.45, .9, 1.5, .9, pane)
        s.box(-.6, .9, -3.6, 1.2, .8, 7.2, WOOD)
    sign(h, p0, 24.2, 21.5, -28.5, draw); lantern(p0, 'lamp_door', (-7.6, -20.5, -33), 1.2)
    # a bench and a tub by the wall
    b = p1.part('bench', (15, 0, -33)); b.box(-7, -4.4, -2, 14, .9, 4, PLANK).box(-6, -3.6, -1.6, 1, 3.6, 3.2, BEAM).box(5, -3.6, -1.6, 1, 3.6, 3.2, BEAM).box(-7, -9, 1.6, 14, 2, .7, PLANK).box(-6, -8, 1.5, 1, 4, .9, BEAM).box(5, -8, 1.5, 1, 4, .9, BEAM)
    ivy(h, p3, -24, 3, 20, -28.6, 12); ivy(h, p2, 23, 3, 22, -28.6, 14)
    finish(h)


# ==== the one under the thatch: low, wide, half of it belongs to the goose =========================================
def goose():
    h = House('candle_house_goose', (512, 312))
    br = ((-25, 6, -19, 20), (25, 6, 19, 20))
    p0 = frame_wall(h, 0, CREAM, door=True, posts=(-18,)); p2 = frame_wall(h, 2, CREAM, door=True, posts=(17,)); p1 = frame_wall(h, 1, ROSE, posts=(-12, 12), braces=br); p3 = frame_wall(h, 3, ROSE, posts=(-12, 12), braces=br)
    window(h, p0, 16, 8, 10, 8.5, -28, (WHITES, PINKS, BLUES), DOORR); window(h, p1, 0, 8.5, 10, 9, -28, (PINKS, WHITES), DOORR); window(h, p3, 0, 8.5, 10, 9, -28, (BLUES, WHITES), DOORR); window(h, p2, -15, 9, 8, 8, -28, None, DOORR)
    leaf(h, p0, 28, DOORR, 74); leaf(h, p2, 28, DOORR, 62, 1); inside(h)
    # her own door, and a little ladder up to it
    h.bx(p0, -14.6, 5.4, -28.9, -8.4, 12.6, -27.8, BEAM); h.bx(p0, -13.6, 6.0, -29.1, -9.4, 11.6, -28.6, DARK)
    for i in range(4): w = 4.6 - i; h.bx(p0, -11.5 - w / 2 - .6, 12.2 + i * .9, -29.4, -11.5 + w / 2 + .6, 13.2 + i * .9, -28, PLANK)
    slab(p0, 'ramp', (-11.5, 24 - 5.9, -29), (-11.5, 23.6, -38), 4.6, .7, PLANK, (0, -1, -.6))
    for i in range(5): h.bx(p0, -13.6, .6 + i * 1.15, -37.4 + i * 1.75, -9.4, 1.5 + i * 1.15, -36.7 + i * 1.75, BEAM)
    # thatch: thick, low over the windows, lifted over the door like an eyebrow
    prof = ((36, 21.5), (33.5, 27.5), (27, 36), (19, 45), (9.5, 53), (0, 57.5))
    rp, P = gable(h, prof, 33.5, thatch, 3.6, 5, 3.0, 90, 1.2, .6, True, .9)
    for j, k in ((1, 2), (3, 2)):                                                                  # the rods that hold it down
        for s in (-1, 1):
            for i in range(10): a, b = -.96 + .192 * i, -.96 + .192 * (i + 1); up = np.array((0, -2.6, 0)); slab(rp, h.id('rod'), P(s, j + i % 2 * 0, a) + up, P(s, j, b) + up, .7, .7, BEAM, (0, -1, 0), .2)
    for i in range(12):                                                                            # the ridge: a plait of straw
        a, b = -1.02 + .17 * i, -1.02 + .17 * (i + 1)
        q, l = aim(rp, h.id('plait'), P(1, 5, a) + np.array((0, -1.6 - .5 * (i % 2), 0)), P(1, 5, b) + np.array((0, -1.6 - .5 * (i % 2), 0)), (0, -1, 0)); q.box(-3.2, -.3, -1.6, 6.4, l + .6, 3.4, thatch).box(-3.4, l * .4, -1.8, 6.8, .8, 3.8, BEAM)
    for z in (-28.5, 28.5):
        gable_wall(h, prof, z, 23.5, ROSE, turn=90, inset=2.5); k = 3 if z < 0 else 1; f = h.side(k)
        h.bx(f, -1.1, 24, -29.4, 1.1, 53, -28.3, BEAM); h.bx(f, -23, 33, -29.3, 23, 34.8, -28.3, BEAM)
        window(h, f, -6.5, 25, 6, 6.2, -28.5); window(h, f, 6.5, 25, 6, 6.2, -28.5)
        d = f.part(h.id('moon'), (0, -40.5, -29.2)); h.lit(d, 0, 0, 0, 2.6)
        for i, (w, hh) in enumerate(((6, 2.5), (4.2, 4.2), (2.5, 6))): d.box(-w / 2, -hh / 2, -.5 - .02 * i, w, hh, .9, pane)
        for i in range(8): d.part(h.id('mrim'), (0, 0, 0), (0, 0, i * 45)).box(-1.5, -3.9, -.9, 3, 1.0, 1.5, BEAM)
    # an eyebrow window in the thatch
    for s, x in ((-1, -13), (1, 12)):
        p = h.side(0); h.bx(p, x - 5, 30.5, -33, x + 5, 38, -20, CREAM); window(h, p, x, 31.8, 6.6, 5, -33)
        for i in range(7): u = -1 + i / 3; q = p.part(h.id('brow'), (x + u * 6.4, -39.4 + 3.2 * u * u, -27), (7, 0, u * 32)); q.box(-1.5, -1.8, -9.4 - .6 * (i % 2), 3.0, 3.4, 17, thatch)
    candle(h, 17, 2, 40, 67, 10, 2.1, 10, 4)
    # a nest on the roof, a wheel against the wall, pots by the door
    n = h.r.part('nest', (-18, -57.6, 0))
    for i in range(10): n.part(f'twig{i}', (0, 0, 0), (8 * (i % 3), i * 36, 6)).box(-4.4, -1.2 - .3 * (i % 3), -3.6, 8.8, .8, .8, STRAW)
    n.box(-3, -.9, -3, 6, .8, 6, STRAW)
    for i in range(3): n.part(f'egg{i}', (-1.2 + 1.2 * i, -1.5, .6 * (i % 2)), (0, 30 * i, 12)).box(-.7, -1, -.7, 1.4, 1.8, 1.4, DOWN)
    w = p1.part('wheel', (-16, -8, -30.2), (-9, 0, 12))
    for i in range(12): w.part(f'felly{i}', (0, 0, 0), (0, 0, i * 30)).box(-2.1, -7.8, -.7, 4.2, 1.4, 1.4, WOOD)
    for i in range(4): w.part(f'spoke{i}', (0, 0, 0), (0, 0, i * 45)).box(-.5, -7, -.4, 1, 14, .8, WOOD)
    w.box(-1.4, -1.4, -1.1, 2.8, 2.8, 2.2, BEAM)
    for i, (x, z, k) in enumerate(((7.5, -31.5, 1.2), (22.5, -32.5, 1.5), (26.5, -31.5, 1.0))):
        q = p0.part(f'pot{i}', (x, 0, z)); drum(q, f'pt{i}_', -3.2 * k, 3.2 * k, 3.4 * k, RUST); drum(q, f'pl{i}_', -3.7 * k, .9 * k, 4.0 * k, RUST)
        for j in range(6): t = q.part(f'sprig{i}_{j}', (0, -3.4 * k, 0), (18 * math.sin(j), 60 * j, 18 * math.cos(j * 2))); t.box(-.3, -3.4 * k - j % 3, -.3, .6, 3.4 * k + j % 3, .6, LEAF).box(-.9, -4.2 * k - j % 3, -.9, 1.8, 1.3, 1.8, (PINKS, WHITES, BLUES, LEAF)[(i + j) % 4])
    def draw(s):                                                                                   # a goose cut out of a board
        s.box(-.35, 3.4, -2.4, .7, 2.6, 5, DOWN).box(-.35, 1.0, -3.4, .7, 3.2, 1.3, DOWN).box(-.35, .6, -4.3, .7, 1.2, 2, DOWN).box(-.3, 1.0, -5.2, .6, .6, 1.0, OCHRE).box(-.35, 2.8, 2.2, .7, 1.4, 1.5, DOWN).box(-.3, 6, -.6, .6, 1.2, .5, OCHRE).box(-.3, 6, .7, .6, 1.2, .5, OCHRE).box(-.5, 3.9, -.6, 1, 1.2, 2.4, LINEN)
    sign(h, p0, -23.5, 20.6, -28.5, draw); lantern(p0, 'lamp_door', (-6.8, -19, -33.5), 1.15)
    ivy(h, p2, -24.5, 3, 20, -28.6, 12)
    finish(h)


# ==== a street lamp: the place of the fence posts and the lamp of the game =========================================
def lamp():
    h = House('candle_house_lamp', (96, 32)); r = h.r
    drum(r, 'foot', -1.4, 1.4, 6.4, WOOD); drum(r, 'step', -2.6, 1.3, 4.4, GOLD); drum(r, 'post', -15, 12.6, 1.8, BEAM); drum(r, 'knot', -8.6, 1, 2.6, GOLD); drum(r, 'cup', -16.6, 1.8, 3.6, GOLD)
    for i in range(4): q = r.part(f'curl{i}', (0, -14.6, 0), (0, 90 * i + 45, 0)); slab(q, f'curla{i}', (q.world @ np.array((0, 0, -.8, 1)))[:3], (q.world @ np.array((0, -2, -3, 1)))[:3], .6, .6, GOLD, q.world[:3, 0])
    drum(r, 'plate', -17.4, .9, 5.6, GOLD)
    for a in (-1, 1):
        for b in (-1, 1): r.box(a * 2.3 - .3, -23.4, b * 2.3 - .3, .6, 6.1, .6, GOLD)
    c = r.part('candle', (0, -17.4, 0)); drum(c, 'stub', -2.4, 2.4, 2.4, lit_wax(24 - 20, 6)); flame(c, (0, -2.4, 0), .62)
    drum(r, 'lid', -24.2, .9, 6.6, GOLD); drum(r, 'hat', -25.6, 1.5, 4.6, TEAL); drum(r, 'cap', -26.8, 1.3, 2.4, GOLD); r.box(-.3, -28.4, -.3, .6, 1.8, .6, GOLD)
    finish(h)


def taper(p, name, at, L, w, lean=0):
    """A small candle somebody has put there, burning."""
    q = p.part(name, at, (lean, 47 * L, lean * .7)); mat = lit_wax(q.world[1, 3] - L, 5); q.box(-w / 2, -L, -w / 2, w, L + .3, w, mat).box(-w * .62, -L - .25, -w * .4, w * 1.1, .8, w * .9, mat).box(w * .2, -L * .8, -w * .62, w * .45, L * .5, w * .4, mat)
    q.box(-.12, -L - .9, -.12, .24, .7, .24, DARK); f = fire(q.world[1, 3] - L - .5, 2.3); q.box(-.42, -L - 1.6, -.42, .84, 1.0, .84, f).box(-.26, -L - 2.4, -.26, .52, .9, .52, f); return q


# ==== the heart of the village: the first flame, all the others were lit from it. A globe of turning hoops in a wide bowl
def heart():
    h = House('candle_heart', (208, 128)); r = h.r; h.lit(r, 0, 14, 0, 6)
    for j, (R, n, y, hh, d) in enumerate(((11.9, 18, 0, 2.9, 4.0), (11.3, 16, 2.7, 2.7, 3.2))):                  # two rows of field stones
        for i in range(n):
            a = 360 * (i + .5 * j + .12 * rnd(i, j)) / n; w = 2 * math.pi * R / n * (.98 + .12 * rnd(i, j, 2)); q = r.part(h.id('stone'), (0, 0, 0), (0, a, 0)); g = .5 * rnd(i, j, 3)
            q.box(-w / 2, -y - hh - .4 * rnd(i, j, 4), R - d + g, w - .12, hh + .3 * rnd(i, j, 4), d, rock)
    drum(r, 'fill', -4.2, 4.2, 17.4, DARK)
    W = lit_wax(24 - 9, 13)
    drum(r, 'lake', -4.9, .9, 17.2, pane)                                                                          # molten light stands in the bowl
    for i in range(13):                                                                                            # and floes of wax on it
        a = 2.4 * i; R = 2.2 + 1.75 * math.sqrt(i) ; q = r.part(f'floe{i}', (R * math.sin(a), -5.0, R * math.cos(a)), (0, 50 * i, 0)); w = 1.6 + 1.5 * rnd(i, 31); q.box(-w / 2, -.35, -w * .4, w, .6, w * .8, W)
    for i in range(17):                                                                                            # run over the rim for a hundred years
        a = 21.2 * i + 9 * rnd(i, 1); g = 1.4 + 1.5 * rnd(i, 2); L = 1.2 + 3.4 * rnd(i, 3); q = r.part(f'over{i}', (0, -5.9, 0), (0, a, 0)); q.box(-g / 2, -.1, 8.2, g, 1.0, 4.0, W).box(-g / 2 + .05, .2, 11.6, g - .1, L, 1.1, W).box(-g * .6, L - .4, 11.45, g * 1.2, 1.3, 1.4, W)
    # four brass arms, bowed like the ribs of a boat, carry the globe; nothing stands in the middle
    for i in range(4):
        q = r.part(f'rib{i}', (0, 0, 0), (0, 90 * i + 45, 0)); pts = ((10.4, 5.0), (12.4, 8.0), (13.2, 12), (12.6, 16.2), (11.3, 18.4))
        for j in range(4): slab(q, f'rib{i}_{j}', (q.world @ np.array((0, -pts[j][1], pts[j][0], 1)))[:3], (q.world @ np.array((0, -pts[j + 1][1], pts[j + 1][0], 1)))[:3], 1.9 - .22 * j, 1.1, GOLD, q.world[:3, 0], .2)
        q.part(f'ball{i}', (0, -19.0, 11.0), (45, 0, 45)).box(-.95, -.95, -.95, 1.9, 1.9, 1.9, GOLD); q.box(-1.5, -6.6, 9.0, 3, 1.3, 2.4, GOLD)
    eq = ring(r, 'belt', (0, 24 - 17.2, 0), 10.9, 10.9, 1.3, GOLD, 20)                                            # the belt stands still
    for i in range(20): eq.part(f'mark{i}', (11.4 * math.sin(math.pi * i / 10), 0, 11.4 * math.cos(math.pi * i / 10)), (0, 18 * i, 0)).box(-.25, -.9, -.4, .5, 1.8, .7, DARK if i % 5 else prism)
    for k, (R, tilt) in enumerate(((9.9, 90), (8.8, 62), (7.7, 28))):
        o = r.part(f'halo{k}', (0, -17.2, 0), (0, 55 * k, 0)); g = ring(o, f'hoop{k}', o.world[:3, 3], R, R, (1.0, .85, .7)[k], GOLD, 18, (), (tilt, 0, 0))
        for e in range(4): a = math.pi * e / 2 + .4 * k; g.part(f'gem{k}_{e}', (R * math.sin(a), 0, R * math.cos(a)), (45, 30 * e, 45)).box(-.8, -.8, -.8, 1.6, 1.6, 1.6, prism)
    # the flame hangs in the middle of it, over a petal of wax that touches nothing
    c = r.part('candle', (0, -13.4, 0)); flame(c, (0, 0, 0), 1.75)
    for i in range(6): q = r.part(f'petal{i}', (0, -12.6, 0), (0, 60 * i, 0)).part(f'petala{i}', (0, 0, .8), (-28, 0, 0)); q.box(-1.0, -.3, 0, 2.0, .7, 2.6, W).box(-.7, -.9, 2.1, 1.4, .9, .8, W)
    # candles the villagers leave on the rim
    for i in range(14):
        a = math.radians(25.7 * i + 8 * rnd(i, 7)); L = 1.5 + 2.6 * rnd(i, 8); taper(r, f'taper{i}', (10.1 * math.sin(a), -5.7, 10.1 * math.cos(a)), L, 1.2 + .6 * rnd(i, 10), 5 * (rnd(i, 9) - .5))
    finish(h)


def straw(px):
    i = np.floor(px.u / Q).astype(int); t = .6 * _hash(i, np.floor(px.v * .3 + _hash(i, 2, px.seed, 1171) * 3).astype(int), px.seed, 1172) + .4 * noise(px.p, .25, 1173)
    return warm(px, ramp(t, (176, 124, 54), (232, 184, 92), (255, 224, 142)))


# ==== sheaves of the field: one block wide, two high ================================================================
def hay():
    h = House('candle_hay', (128, 64)); r = h.r
    for i, (x, z, ax, az, H, w) in enumerate(((-1.7, -1.3, 7, 6, 14.5, 3.7), (1.8, -1.1, 6, -7, 15.6, 3.5), (.1, 1.8, -8, 1, 14.2, 3.8))):
        q = r.part(f'sheaf{i}', (x * 1.15, 0, z * 1.15), (ax, 40 * i, az))
        drum(q, f'foot{i}_', -H * .44, H * .44, w * 1.28, straw, 3); drum(q, f'waist{i}_', -H * .58, H * .2, w * .98, straw, 2); drum(q, f'tie{i}_', -H * .54, 1.0, w * 1.1, RUST, 2)
        for j in range(9):
            a = j * 137.5; d = w * .1 + w * .36 * math.sqrt(j / 9); u = q.part(f'ear{i}_{j}', (d * math.sin(math.radians(a)), -H * .55, d * math.cos(math.radians(a))), (0, a, 0)).part(f'eara{i}_{j}', (0, 0, 0), (-7 - 13 * j / 9, 0, 0)); L = H * (.30 + .10 * rnd(i, j))
            u.box(-.5, -L, -.5, 1.0, L, 1.0, straw).box(-.85, -L - 1.7, -.8, 1.7, 2.5, 1.6, straw)
    p = r.part('fork', (3.1, 0, 2.6), (-9, 20, 11)); p.box(-.3, -15.4, -.3, .6, 15, .6, WOOD).box(-1.4, -15.8, -.3, 2.8, .6, .6, DARK)
    finish(h)


# ==== the second cover: crates and a sack, one block wide and two high ============================================
def crates():
    h = House('candle_crates', (128, 64)); r = h.r
    def crate(name, at, w, hh, d, turn, glow):
        q = r.part(name, at, (0, turn, 0)); q.box(-w / 2 + .3, -hh + .2, -d / 2 + .3, w - .6, hh - .4, d - .6, pane if glow else DARK)
        for y in range(3): a = hh / 3; q.box(-w / 2, -hh + a * y + .12, -d / 2, w, a - .5, d, PLANK)
        for a in (-1, 1):
            for b in (-1, 1): q.box(a * (w / 2 - .5) - .6, -hh, b * (d / 2 - .5) - .6, 1.2, hh, 1.2, BEAM)
        q.box(-w / 2 - .05, -hh - .5, -d / 2 - .05, w + .1, .7, d + .1, PLANK); return q
    crate('low', (0, 0, 0), 7.6, 6.6, 7.6, 4, False); crate('high', (-.5, -7.1, .3), 6.4, 5.4, 6.2, -13, True)
    k = r.part('sack', (.2, -12.9, .2), (0, 24, 4)); drum(k, 'sk_', -2.0, 2.0, 4.6, CLOTHS[1], 2); drum(k, 'sn_', -2.7, .9, 2.0, CLOTHS[1], 2); drum(k, 'sr_', -3.4, .9, 3.0, CLOTHS[1], 2); drum(k, 'st_', -2.5, .45, 2.3, RUST, 2)
    taper(r, 'taper0', (2.1, -12.9, -2.0), 1.9, 1.2)
    c = r.part('throw', (-2.6, -12.95, -2.9), (0, -13, 0)); c.box(-1.7, -.15, -.1, 3.4, .3, 2.4, CLOTHS[3]).box(-1.7, -.1, -.4, 3.4, 3.8, .3, CLOTHS[3]).box(-1.7, 3.2, -.45, 3.4, .6, .4, CLOTHS[2])
    finish(h)


# ==== what one comes for: a casket where the village keeps its light. Shut it shines through every gap =============
def casket(empty):
    h = House('candle_chest' + ('_empty' if empty else ''), (96, 48)); r = h.r
    for a in (-1, 1):
        for b in (-1, 1): r.box(a * 3.1 - .7, -.9, b * 2.3 - .7, 1.4, .9, 1.4, GOLD)
    r.box(-3.6, -4.3, -2.8, 7.2, .0 + 3.6, .6, DOORW).box(-3.6, -4.3, 2.2, 7.2, 3.6, .6, DOORW).box(-3.6, -4.3, -2.2, .6, 3.6, 4.4, DOORW).box(3.0, -4.3, -2.2, .6, 3.6, 4.4, DOORW).box(-3.0, -1.1, -2.2, 6, .5, 4.4, DARK)
    for x in (-3.0, 2.0): r.box(x, -4.4, -3.0, 1.0, 3.9, .4, GOLD).box(x, -4.4, 2.6, 1.0, 3.9, .4, GOLD)
    r.box(-3.75, -1.2, -2.95, 7.5, .6, 5.9, GOLD)
    if not empty: r.box(-3.1, -4.9, -2.3, 6.2, 3.9, 4.6, pane)                                     # the gap under the lid burns
    l = r.part('lid', (0, -4.9 if not empty else -4.4, 2.6), (0 if not empty else -104, 0, 0))
    for i, (w, hh, d, y) in enumerate(((7.4, 1.0, 5.7, 0), (7.4, .9, 4.7, .95), (7.4, .7, 3.0, 1.8))): l.box(-w / 2, -y - hh, -2.6 - d / 2, w, hh, d, DOORW)
    for x in (-3.0, 2.0): l.box(x, -1.2, -5.65, 1.0, 1.3, 6.1, GOLD).box(x, -2.1, -5.1, 1.0, 1.0, 5.0, GOLD).box(x, -2.7, -4.2, 1.0, .8, 3.2, GOLD)
    l.box(-3.8, -.45, -5.6, 7.6, .5, .7, GOLD).box(-3.8, -.45, -.3, 7.6, .5, .7, GOLD).box(-3.8, -.45, -4.9, .7, .5, 4.6, GOLD).box(3.1, -.45, -4.9, .7, .5, 4.6, GOLD).box(-3.1, -.3, -4.9, 6.2, .32, 4.6, DARK); l.box(-1.0, -1.1, -6.1, 2.0, 2.4, .7, GOLD); l.part('sun', (0, -3.0, -2.6), (0, 45, 0)).box(-.6, -.5, -.6, 1.2, .8, 1.2, GOLD if empty else pane)
    if not empty: l.box(-.3, -.3, -6.2, .6, 1.0, .2, pane)
    finish(h)


def chest(): casket(False)
def chest_empty(): casket(True)


# ==== overhead: a rope of lights from wall to wall, 6 blocks. 0,0,0 is between its ends, at their height ===========
def festoon():
    h = House('candle_festoon', (96, 32)); r = h.r; Y = lambda x: -7.0 * (1 - (x / 24) ** 2)
    for i in range(12):
        x0, x1 = -24 + 4 * i, -20 + 4 * i; slab(r, f'rope{i}', (x0, 24 - Y(x0), 0), (x1, 24 - Y(x1), 0), .35, .35, DARK, (0, 0, 1), .1); x = x0 + 2; ang = math.degrees(math.atan2(Y(x0) - Y(x1), 4))
        if i % 2: q = r.part(f'pen{i}', (x, -Y(x), 0), (0, 0, ang)); m = CLOTHS[(0, 2, 3, 4, 1, 0)[i // 2]]; q.box(-1.5, 0, -.15, 3, 1.3, .3, m).box(-1.0, 1.2, -.15, 2, 1.3, .3, m).box(-.5, 2.4, -.15, 1, 1.2, .3, m)
        else: lantern(r, f'hang{i // 2}', (x, -Y(x), 0), 1.0)
    finish(h)


# ==== what makes a street of it ====================================================================================
def leaves(lo, hi, seed, bud=.0):
    """A cushion of leaves with holes in it; here and there a bud that glows."""
    def mat(px):
        n = len(px.u); i, j = np.floor(px.u / Q).astype(int), np.floor(px.v / Q).astype(int); k = px.seed * 7 + {'north': 1, 'south': 2, 'east': 3, 'west': 4, 'up': 5, 'down': 6}[px.face]
        t = _hash(i // 2, (j + i // 2 % 2) // 2, k, seed); f = _hash(i, j, k, seed + 1); rim = np.clip(px.edge / 2.2, 0, 1)
        a = np.where((t * .6 + f * .4) < .30 + .42 * (1 - rim) , 0., 255.)
        up = np.clip((px.local[:, 1] * -1 + 4) / 8, 0, 1); rgb = ramp(.55 * t + .25 * f + .25 * up, lo, hi) * (.72 + .36 * up)[:, None]; glow = np.zeros((n, 3))
        if bud: m = (_hash(i // 2, j // 2, k, seed + 3) > 1 - bud) & (a > 0); rgb[m] = (150, 96, 44); glow[m] = (105, 92, 62)
        return rgb, a, glow
    return mat


CROWN = leaves((52, 78, 52), (128, 150, 78), 1181, .05); GILT = leaves((150, 96, 38), (236, 180, 84), 1191, .05)


def tree():
    h = House('candle_tree', (288, 160)); r = h.r
    pts = [(0, 0, 0), (.9, 7, -.4), (-.5, 14, .6), (.8, 21, .2), (.2, 28, -.3)]; V = lambda p: np.array((p[0], 24 - p[1], p[2]), float)
    for i in range(4):
        w = 5.4 - .8 * i
        for a in (0, 45): q, L = aim(r, f'trunk{i}_{a}', V(pts[i]), V(pts[i + 1]), (math.sin(math.radians(a + 20 * i)), 0, math.cos(math.radians(a + 20 * i)))); q.box(-w / 2, -.5, -w / 2, w, L + 1, w, BEAM)
    for i in range(6): a = math.radians(60 * i + 15); slab(r, f'root{i}', V((1.6 * math.sin(a), 3.6, 1.6 * math.cos(a))), V(((5.0 + rnd(i)) * math.sin(a), -.3, (5.0 + rnd(i)) * math.cos(a))), 2.0, 1.9, BEAM, (math.sin(a), 0, math.cos(a)), .4)
    tips = []
    for i in range(6):
        a = math.radians(60 * i + 40); b = pts[2 + i % 2]; R = 11 + 2.5 * rnd(i, 2); m = (b[0] + .5 * R * math.sin(a), b[1] + 6, b[2] + .5 * R * math.cos(a)); e = (b[0] + R * math.sin(a), b[1] + 11 + 4 * rnd(i, 3), b[2] + R * math.cos(a)); tips.append(e)
        slab(r, f'bough{i}', V(b), V(m), 2.0, 2.0, BEAM, (0, 0, 1), .4); slab(r, f'twig{i}', V(m), V(e), 1.4, 1.4, BEAM, (0, 0, 1), .3)
    n = 0
    for x, y, z, k in [(t[0], t[1] + 1, t[2], 9.5) for t in tips] + [(6 * math.sin(a), 38 + 2 * math.cos(2 * a), 6 * math.cos(a), 11) for a in (0, 1.57, 3.14, 4.7)] + [(0, 44, 0, 11.5), (-3, 48, 2, 8)]:
        for s in range(2): w = k * (1 - .1 * s); q = r.part(f'crown{n}', V((x + rnd(n) - .5, y, z + rnd(n, 2) - .5)) - np.array((0, 24, 0)), (40 * rnd(n, 3) - 20, 45 * s + 30 * n, 30 * rnd(n, 4) - 15)); q.box(-w / 2, -w * .38, -w / 2, w, w * .76, w, CROWN if (n // 2) % 4 else GILT); n += 1
    for i, e in enumerate(tips): lantern(r, f'hang{i}', (e[0] * .92, -e[1] + 3.5, e[2] * .92), .95)
    for i in range(8): a = 45 * i + 20; q = r.part(f'rim{i}', (0, 0, 0), (0, a, 0)); q.box(-2.9, -1.6 - .4 * rnd(i, 6), 6.6, 5.7, 1.9, 1.7, rock)
    finish(h)


def awning(cols):
    def mat(px):
        k = px.seed % len(cols); t = .5 * cells(px, 1201, Q) + .5 * noise(px.p, .4, 1202); rgb = np.array(cols[k], float) * (.84 + .28 * t)[:, None]; rgb[(np.floor(px.u / Q) % 2 == 0)] *= .96
        return warm(px, rgb, .5)
    return mat


CLOTHS = [awning([c]) for c in ((170, 66, 50), (244, 226, 190), (206, 150, 62), (62, 118, 116), (226, 168, 146))]


def stall():
    h = House('candle_stall', (224, 128)); r = h.r; h.lit(r, 0, 19, -3, 4)
    for x in (-11, 11):
        for z, t in ((-7, 21), (7, 25)): h.bx(r, x - .7, 0, z - .7, x + .7, t, z + .7, BEAM)
    h.bx(r, -12, 8, -7.6, 12, 9.1, 3.5, PLANK); h.bx(r, -11, 1, -6.6, 11, 8, -6, PLANK); h.bx(r, -12.3, 7.1, -7.9, 12.3, 8.2, -7.3, BEAM); h.bx(r, -11.4, 14, 6.4, 11.4, 14.8, 9.4, PLANK); h.bx(r, -11.6, 3, 6.6, 11.6, 24, 7.2, PLANK)
    for i in range(8):                                                                            # the striped awning with its tongues
        x = -10.9 + 3.12 * i; m = CLOTHS[i % 2]; A, B, C = np.array((x, 24 - 26.4, 8.5)), np.array((x, 24 - 24.6 + .5 * (i % 2) * .4, 0)), np.array((x, 24 - 20.8, -10.2))
        slab(r, f'cloth_a{i}', A, B, 3.1, .5, m, (0, -1, 0), .15); slab(r, f'cloth_b{i}', B, C, 3.1, .5, m, (0, -1, 0), .1); h.bx(r, x - 1.5, 18.9 - .3 * (i % 2), -10.6, x + 1.5, 21.1, -10.1, m); h.bx(r, x - .9, 18.2 - .3 * (i % 2), -10.58, x + .9, 19, -10.12, m)
    # goods: candles of all sizes, honey, a comb, rolls of wax
    for i in range(6): L = (2.4, 4.2, 3.2, 5.0, 2.8, 3.8)[i]; taper(r, f'taper{i}', (-10.4 + 1.75 * i, -9.1, -4.6 + 1.5 * (i % 2)), L, 1.3, 0)
    for i in range(4): q = r.part(f'jar{i}', (2.0 + 2.7 * i, -9.1, -5.0 + 1.3 * (i % 2)), (0, 30 * i, 0)); drum(q, f'jar{i}_', -2.3, 2.3, 2.1, pane, 2); drum(q, f'jl{i}_', -2.9, .7, 2.3, CLOTHS[i], 2)
    q = r.part('crate', (7, -9.1, -.2), (0, 12, 0)); q.box(-3, -2, -1.9, 6, 2, .5, PLANK).box(-3, -2, 1.4, 6, 2, .5, PLANK).box(-3, -2, -1.6, .5, 2, 3.2, PLANK).box(2.5, -2, -1.6, .5, 2, 3.2, PLANK)
    for i in range(6): q.part(f'apple{i}', (-1.8 + 1.5 * (i % 3), -1.9, -.6 + 1.3 * (i // 3)), (20 * i, 30 * i, 0)).box(-.7, -.7, -.7, 1.4, 1.4, 1.4, CLOTHS[0] if i % 3 else CLOTHS[2])
    for i in range(5): q = r.part(f'roll{i}', (-8 + 4 * i, -14.8, 8), (0, 0, 0)); drum(q, f'rl{i}_', -3 - i % 2, 3 + i % 2, 2.4, (HONEY, IVORY, AMBER)[i % 3], 2)
    lantern(r, 'hang0', (-6, -21.5, -8.6), 1.1); lantern(r, 'hang1', (6, -21.5, -8.6), 1.1)
    b = r.part('basket', (-13.9, 0, -5), (0, 20, 0)); drum(b, 'bk_', -3.6, 3.6, 5.0, straw); drum(b, 'bl_', -4.1, .8, 5.6, STRAW)
    for i in range(7): L = 2.5 + 2 * rnd(i, 2); q = b.part(f'posy{i}', (1.5 * math.sin(i * 2.2), -3.6, 1.5 * math.cos(i * 2.2)), (14 * math.cos(i * 2.2), 0, -14 * math.sin(i * 2.2))); q.box(-.2, -L, -.2, .4, L, .4, LEAF).box(-.8, -L - .8, -.8, 1.6, 1.1, 1.6, (PINKS, WHITES, BLUES)[i % 3])
    finish(h)


def hives():
    h = House('candle_hives', (160, 64)); r = h.r
    h.bx(r, -11.5, 3.6, -3.6, 11.5, 4.6, 3.6, PLANK)
    for x in (-9, 0, 9): h.bx(r, x - .8, 0, -3, x + .8, 3.7, -1.6, BEAM); h.bx(r, x - .8, 0, 1.6, x + .8, 3.7, 3, BEAM)
    for i, x in enumerate((-7.6, .2, 7.8)):
        q = r.part(f'skep{i}', (x, -4.6, .2), (0, 15 * i, 3 * (i - 1))); y = 0
        for j, w in enumerate((6.2, 6.5, 6.3, 5.7, 4.6, 3.0)[:6 if i != 1 else 5]): drum(q, f'sk{i}_{j}_', -y - 1.35, 1.4, w, straw); y += 1.3
        drum(q, f'top{i}_', -y - .9, 1.0, 1.4, STRAW); q.box(-.9, -2.0, -3.5, 1.8, 1.4, .6, DARK); q.box(-1.5, -.5, -4.4, 3, .5, 1.4, PLANK); q.box(-.4, -1.2, -3.55, .8, .5, .3, pane)
    for i in range(6):
        b = r.part(f'bee{i}', ((-7.6, .2, 7.8)[i % 3], -9 - 2.4 * rnd(i, 3), 0), (0, 60 * i, 0)); z = 4.6 + 2.2 * rnd(i, 4); b.box(-.9, -.5, -z - .5, 1.8, 1.0, 1.0, pane).box(-.35, -.55, -z - .55, .5, 1.1, 1.1, DARK).box(-.3, -1.2, -z - 1.1, .8, .15, 2.2, IVORY)
    for i in range(9): x = -11 + 2.7 * i; L = 1.4 + 2 * rnd(i, 5); q = r.part(f'weed{i}', (x, 0, -4.6 + 1.0 * rnd(i, 6)), (0, 40 * i, 9 * (rnd(i, 7) - .5))); q.box(-.2, -L, -.2, .4, L, .4, LEAF).box(-.7, -L - .8, -.7, 1.4, 1.0, 1.4, (WHITES, BLUES, PINKS)[i % 3])
    finish(h)


def cart():
    h = House('candle_cart', (176, 96)); r = h.r; t = r.part('tilt', (0, -6.6, 0), (-7, 0, 0))
    t.box(-5.6, -.6, -8.5, 11.2, 1, 16, PLANK)
    for s in (-1, 1): t.box(s * 5.4 - .4, -4.6, -8.5, .8, 1.6, 16, PLANK).box(s * 5.4 - .4, -2.4, -8.5, .8, 1.5, 16, PLANK).box(s * 5.5 - .6, -5.2, -8.8, 1.2, 5.6, 1, BEAM).box(s * 5.5 - .6, -5.2, 6.8, 1.2, 5.6, 1, BEAM).box(s * 4.2 - .5, -.2, -17.5, 1, 1, 11, BEAM)
    t.box(-5.4, -4.4, 7, 10.8, 4, .8, PLANK).box(-5, -.1, -17.3, 10, .8, .8, BEAM)
    for s in (-1, 1):
        w = r.part('wheel_' + ('l' if s > 0 else 'r'), (s * 7.2, -5.9, 1.5), (11 * s, 0, 0))
        for i in range(12): w.part(f'felly{s + 1}_{i}', (0, 0, 0), (30 * i, 0, 0)).box(-.65, -5.9, -1.6, 1.3, 1.2, 3.2, BEAM)
        for i in range(4): w.part(f'spoke{s + 1}_{i}', (0, 0, 0), (45 * i, 0, 0)).box(-.35, -5, -.4, .7, 10, .8, WOOD)
        w.box(-1.1, -1.1, -1.1, 2.2, 2.2, 2.2, GOLD)
    h.bx(r, -6.6, 5.4, 1, 6.6, 6.4, 2, BEAM)
    n = 0
    for z in (-6, -2.2, 1.6, 5.2):                                                                # a load of flowers for the square
        for x in (-3.6, -1.2, 1.2, 3.6):
            L = 2.4 + 2.6 * rnd(n, 2); q = t.part(f'fl{n}', (x + rnd(n) - .5, -.6, z + rnd(n, 3) - .5), (24 * (rnd(n, 4) - .5), 30 * n, 24 * (rnd(n, 5) - .5))); q.box(-.3, -L - 1, -.3, .6, L + 1, .6, LEAF).box(-1.1, -L - 1.8, -1.1, 2.2, 1.3, 2.2, (PINKS, WHITES, BLUES, PINKS, CLOTHS[2])[n % 5]).box(-.5, -L - 2.1, -.5, 1, .5, 1, pane if n % 3 == 0 else WHITES).box(-1.3, -L * .6, -.3, 2.6, .9, .5, LEAF); n += 1
    lantern(t, 'hang0', (4.2, .6, -16.6), 1.0)
    finish(h)


def laundry():
    h = House('candle_laundry', (176, 64)); r = h.r
    for s in (-1, 1): q = r.part(f'pole{s + 1}', (s * 19, 0, 0), (0, 0, -2 * s)); q.box(-.8, -20, -.8, 1.6, 20, 1.6, BEAM).box(-.6, -19.4, -2.6, 1.2, 1, 5.2, WOOD).box(-1.1, -20.8, -1.1, 2.2, 1, 2.2, GOLD); slab(r, f'strut{s + 1}', (s * 19, 24 - 7, 0), (s * 23, 24, 0), 1, 1, WOOD)
    rope = lambda x: 18.6 - 2.2 * (1 - (x / 19) ** 2)
    for i in range(8): x0, x1 = -19 + 4.75 * i, -19 + 4.75 * (i + 1); slab(r, f'rope{i}', (x0, 24 - rope(x0), 0), (x1, 24 - rope(x1), 0), .35, .35, STRAW, (0, 0, 1), .1)
    from candlefolk import knit
    def cl(i, x): q = r.part(f'cloth{i}', (x, -rope(x), 0), (0, 0, math.degrees(math.atan2(-2 * 2.2 * x / 361, 1)) * .8)); return q
    def pegs(q, xs):
        for x in xs: q.box(x - .25, -.6, -.5, .5, 1.5, 1, WOOD)
    q = cl(0, -14.5); q.box(-2.6, 0, -.35, 5.2, 6.4, .7, knit).box(-4.6, .2, -.3, 2.2, 5.0, .6, knit).box(2.4, .2, -.3, 2.2, 5.0, .6, knit).box(-2.65, 6.0, -.4, 5.3, .9, .8, AMBER); pegs(q, (-2, 2))
    q = cl(1, -6.2); pegs(q, (-3, 3))
    for j in range(4): q.box(-3.6 + 1.8 * j, 0, -.25 - .05 * (j % 2), 1.8, 9.4, .5, CLOTHS[(3, 1)[j % 2]])
    q = cl(2, .6); pegs(q, (-1.4, 1.4)); [q.box(x - .8, 0, -.35, 1.6, 3.6, .7, m).box(x - .8, 2.7, -1.5, 1.6, .95, 1.5, m) for x, m in ((-1.4, CLOTHS[0]), (1.4, CLOTHS[2]))]
    q = cl(3, 7.2); q.box(-2.9, 0, -.3, 5.8, 8.6, .6, CLOTHS[1]).box(-2.95, 7.2, -.35, 5.9, .9, .7, CLOTHS[0]).box(-4.8, .2, -.3, 2, 3.4, .6, CLOTHS[1]).box(2.8, .2, -.3, 2, 3.4, .6, CLOTHS[1]); pegs(q, (-2.4, 2.4))
    q = cl(4, 14.8); q.box(-2.6, 0, -.3, 5.2, 5.0, .6, CLOTHS[4]).box(-.9, 1.4, -.45, 1.8, 1.8, .9, CLOTHS[1]); pegs(q, (-2, 2))
    b = r.part('basket', (-9, 0, -5.5), (0, 25, 0)); drum(b, 'bk_', -3, 3, 5.6, straw); drum(b, 'bl_', -3.5, .8, 6.2, STRAW); b.box(-1.9, -4.2, -1.7, 3.4, 1.6, 3.2, CLOTHS[1]).box(-.8, -4.7, -.2, 2.8, 1.5, 2.4, CLOTHS[3])
    finish(h)


def garland():
    h = House('candle_garland', (128, 64)); r = h.r
    for s in (-1, 1):
        q = r.part(f'mast{s + 1}', (s * 27, 0, 0), (0, 0, 1.5 * s)); q.box(-.9, -31, -.9, 1.8, 31, 1.8, BEAM).box(-1.3, -32.2, -1.3, 2.6, 1.4, 2.6, GOLD).box(-.7, -33.6, -.7, 1.4, 1.5, 1.4, pane)
        for i in range(6): q.part(f'wind{s + 1}_{i}', (0, -3.5 - 4.6 * i, 0), (0, 0, 24)).box(-1.15, -.5, -1.1, 2.3, 1.0, 2.2, CLOTHS[(0, 1)[i % 2]])
        for i in range(5): a = 72 * i; r.part(f'st{s + 1}_{i}', (s * 27, 0, 0), (0, a, 0)).box(-1.4, -1.8, .9, 2.8, 1.9, 1.7, rock)
    Y = lambda x: 29.5 - 6.5 * (1 - (x / 27) ** 2)
    for i in range(14):
        x0, x1 = -27 + 54 * i / 14, -27 + 54 * (i + 1) / 14; slab(r, f'rope{i}', (x0, 24 - Y(x0), 0), (x1, 24 - Y(x1), 0), .35, .35, DARK, (0, 0, 1), .1)
        x = (x0 + x1) / 2; ang = math.degrees(math.atan2(Y(x0) - Y(x1), x1 - x0))
        if i % 2: q = r.part(f'pen{i}', (x, -Y(x), 0), (0, 0, ang)); m = CLOTHS[(0, 2, 3, 4, 1, 0, 2)[i // 2]]; q.box(-1.5, 0, -.15, 3, 1.3, .3, m).box(-1.0, 1.2, -.15, 2, 1.3, .3, m).box(-.5, 2.4, -.15, 1, 1.2, .3, m)
    for i in range(7): x = -27 + 54 * (2 * i + 1) / 14 - 1.93; lantern(r, f'hang{i}', (x, -Y(x), 0), 1.0) if i else None
    finish(h)


def bench():
    h = House('candle_bench', (128, 64)); r = h.r
    for s in (-1, 1): h.bx(r, s * 8 - .7, 0, -2.6, s * 8 + .7, 4, -1.2, BEAM); h.bx(r, s * 8 - .7, 0, 2, s * 8 + .7, 10, 3.2, BEAM); h.bx(r, s * 8.4 - .5, 6, -2.8, s * 8.4 + .5, 6.8, 2.6, PLANK); h.bx(r, s * 8.4 - .5, 4, -2.6, s * 8.4 + .5, 6, -1.8, BEAM)
    for z in (-2.9, -1.0, .9): h.bx(r, -9.2, 4, z, 9.2, 4.8, z + 1.7, PLANK)
    for y in (6.2, 8.4): h.bx(r, -9, y, 2.1, 9, y + 1.6, 2.9, PLANK)
    # somebody of wax sleeps on it; the tail ends in a little flame
    c = r.part('cat', (-1.0, -4.8, -.3), (0, 24, 0)); W = AMBER
    c.box(-2.2, -2.9, -1.8, 5.2, 2.9, 3.8, W).box(-1.6, -3.5, -1.3, 3.9, .9, 2.9, W).box(-4.9, -3.1, -2.7, 3.3, 2.9, 3.3, W).box(-5.15, -1.5, -1.9, .8, 1.0, 1.7, IVORY)
    for z in (-2.5, -.6): c.box(-4.2, -4.1, z, .7, 1.3, 1.1, W).box(-4.35, -3.7, z + .25, .3, .8, .6, CLOTHS[4])
    c.box(-4.98, -2.1, -2.35, .2, .3, .8, DARK).box(-4.98, -2.1, -.55, .2, .3, .8, DARK).box(-5.3, -1.6, -1.3, .3, .4, .5, DARK).box(-4.6, -.8, -3.4, 2.4, .8, 1.0, IVORY)
    c.box(2.6, -1.3, -2.9, 1.0, 1.1, 4.2, W).box(-1.4, -1.3, -3.3, 4.6, 1.1, 1.0, W); f = fire(c.world[1, 3] - 1.2, 2.4); c.box(-2.0, -2.2, -3.25, .9, 1.1, .9, f).box(-1.85, -3.1, -3.1, .6, 1.0, .6, f)
    taper(r, 'taper0', (7.0, -4.8, -.9), 2.8, 1.5); taper(r, 'taper1', (5.6, -4.8, .9), 1.5, 1.7)
    q = r.part('book', (4.7, -4.85, -1.3), (0, -24, 0)); q.box(-1.4, -.6, -1.1, 2.8, .6, 2.2, CLOTHS[0]).box(-1.3, -.5, -1.15, 2.7, .4, 2.2, IVORY)
    p = r.part('pot', (11.6, 0, 0)); drum(p, 'pt_', -3.4, 3.4, 4.0, RUST); drum(p, 'pl_', -4, 1.0, 4.7, RUST)
    for j in range(8): L = 3 + 3 * rnd(j, 3); t = p.part(f'sprig{j}', (0, -3.8, 0), (20 * math.sin(j), 45 * j, 20 * math.cos(j * 2))); t.box(-.25, -L, -.25, .5, L, .5, LEAF).box(-.9, -L - .9, -.9, 1.8, 1.2, 1.8, (PINKS, WHITES, BLUES)[j % 3])
    finish(h)


if __name__ == '__main__':
    for n in sys.argv[1:] or ('tall', 'stub', 'goose', 'lamp', 'heart', 'hay', 'crates', 'chest', 'chest_empty', 'festoon', 'tree', 'stall', 'hives', 'cart', 'laundry', 'garland', 'bench'): globals()[n]()
