"""Act 1: three shadows as they see themselves. The Gardener (Weeper), the Scout (Skulker), the Porter (Glutton).
Run: python3 tools/models/workers.py [gardener scout porter]. No lanterns on them: light burns shadows."""
import sys, math
import numpy as np
from kit import Model, noise, ramp, _hash
from mobs import Z3, speck


# ---- building: everything is given in model space, the parts still hang on each other so that they can be animated -----
def aim(parent, name, a, b, out=(0, 0, 1)):
    """A part at a whose y axis goes to b and whose z axis looks along out; returns it and the length."""
    a, b = np.array(a, float), np.array(b, float)
    y = b - a; L = np.linalg.norm(y); y /= L
    z = np.array(out, float); z = z - y * (z @ y); z /= np.linalg.norm(z)
    M = parent.world[:3, :3]
    R = M.T @ np.stack([np.cross(y, z), y, z], 1)
    at = M.T @ (a - parent.world[:3, 3])
    rot = math.atan2(R[2, 1], R[2, 2]), -math.asin(max(-1, min(1, R[2, 0]))), math.atan2(R[1, 0], R[0, 0])
    return parent.part(name, at, [math.degrees(r) for r in rot]), L


def unit(v): v = np.array(v, float); return v / np.linalg.norm(v)


def limb(parent, n, sh, el, wr):
    """An arm with a true elbow: both bones share the hinge (their x axis), so neither is rolled about itself and xRot only
    bends. aim() alone rolls a forearm that points forward by chance, for out=(0, 0, 1) is then almost its own axis."""
    sh, el, wr = (np.array(v, float) for v in (sh, el, wr)); u, f = unit(el - sh), unit(wr - el)
    x = np.cross(f, u) + .12 * np.array([1, 0, 0]); x = unit(x)
    a, A = aim(parent, f'arm_{n}', sh, el, np.cross(x, u)); b, B = aim(a, f'fore_{n}', el, wr, np.cross(x, f))
    return a, A, b, B


def unrolled(upper, a, b):
    """The out for aim() that gives a forearm a to b the same roll as its upper arm."""
    u, f = upper.world[:3, 1], unit(np.array(b, float) - np.array(a, float)); z = upper.world[:3, 2]
    return z - (u + f) * (z @ f) / (1 + u @ f)


def palm(fore, n, at, point, face, mat, w=1.9, L=1.6, t=1.2, count=4, fw=.44, fl=2.1, curl=(-10, -14), thumb=(20, 0), spread=2):
    """A hand at the wrist: point = where the fingers go, face = where the palm looks. The thumb is on the right side of it."""
    g, _ = aim(fore, f'hand_{n}', at, np.array(at, float) + unit(point), -np.array(face, float)); g.box(-w / 2, -.3, -t / 2, w, L + .3, t, mat)
    k = g.part(f'palm_{n}', (0, L - .1, 0)); step = (w - fw) / max(1, count - 1)
    for i in range(count):
        q = k.part(f'finger_{n}{i}', ((i - (count - 1) / 2) * step, 0, .1), (curl[0], 0, -spread * (i - (count - 1) / 2))); l = fl * (.50, .58, .60, .54)[i % 4 if n == 'r' else 3 - i % 4]
        q.box(-fw / 2, 0, -fw / 2, fw, l, fw, mat); q.part(f'finger_{n}{i}b', (0, l - .08, 0), (curl[1], 0, 0)).box(-fw / 2 + .03, 0, -fw / 2 + .03, fw - .06, fl * .46, fw - .06, mat)
    o = -1 if n == 'r' else 1
    h = g.part(f'thumb_{n}', (o * (w / 2 - .1), .35, -t * .2), (-thumb[0], 0, -o * (34 - thumb[1]))); h.box(-.3, 0, -.3, .6, fl * .42, .6, mat).part(f'thumb_{n}b', (0, fl * .4, 0), (-thumb[0] * .8, 0, o * 24)).box(-.26, 0, -.26, .52, fl * .34, .52, mat)
    return g


def holds(at, point, face, L=1.6, t=1.2, r=.5):
    """Where the wrist is when the hand has a staff of radius r at this point."""
    return np.array(at, float) - unit(point) * (L + r * .3) - unit(face) * (t / 2 + r * .95)


def slab(parent, name, a, b, w, t, mat, out=(0, 0, 1), over=0.0):
    """A box of width w and thickness t from a to b; over lengthens both ends."""
    p, L = aim(parent, name, a, b, out)
    return p.box(-w / 2, -over, -t / 2, w, L + 2 * over, t, mat)


# ---- materials ---------------------------------------------------------------------------------------------------
def tile(c, n): return np.tile(np.array(c, float), (n, 1))


def cells(px, seed, size=1.0):
    q = np.floor(px.p / size + 500.01).astype(np.int64)
    return _hash(q[:, 0], q[:, 1], q[:, 2], seed + px.seed % 3)


def stuff(lo, hi, seed, fold=0.0, edge=1.12):
    """Cloth or skin in quiet square patches of tone; fold: strength of the vertical folds."""
    def mat(px):
        t = .45 * cells(px, seed) + .55 * noise(px.p, .3, seed + 1)
        rgb = ramp(t, lo, hi) + speck(px, seed + 2, 6)
        if fold: rgb *= (1 - fold * (np.floor(px.u + px.seed) % 2))[:, None]
        rgb[px.edge < .5] *= edge
        return (rgb,)
    return mat


SKIN = stuff((118, 104, 112), (158, 142, 146), 11)
ARM = stuff((104, 84, 112), (146, 122, 146), 21)
GLOVE = stuff((46, 34, 50), (70, 52, 72), 31)
CREAM = stuff((158, 142, 134), (206, 190, 174), 41, .07)
APRON = stuff((146, 128, 122), (190, 172, 158), 51, .08)
PLUM = stuff((78, 50, 92), (122, 82, 134), 61, .14)
DUSK = stuff((76, 56, 84), (112, 84, 116), 71, .14)
POCKET = stuff((88, 74, 84), (118, 102, 108), 81, .05)
LEATHER = stuff((70, 46, 38), (112, 78, 58), 91, 0, 1.3)
BRASS = stuff((148, 106, 60), (204, 158, 94), 101, 0, 1.25)
STRAW = stuff((136, 106, 76), (182, 148, 104), 111, .12)
WOOD = stuff((134, 98, 64), (190, 148, 98), 121, .10)
LEAF = stuff((84, 88, 62), (124, 126, 84), 131)
STEM = stuff((66, 76, 54), (88, 98, 66), 141)
HIDE = stuff((66, 52, 62), (98, 80, 90), 151)
BONE = stuff((142, 124, 120), (188, 168, 156), 161)
SCARF = stuff((100, 58, 112), (150, 94, 156), 171, .10)
STONE = stuff((84, 74, 88), (126, 112, 122), 181)
DARK = stuff((40, 32, 44), (64, 52, 66), 191)
WRAP = stuff((142, 124, 122), (184, 164, 152), 201, .05)
OVERALL = stuff((70, 46, 62), (100, 70, 88), 211, .10)
IRON = stuff((96, 94, 108), (150, 146, 158), 221, 0, 1.25)
INSIDE = stuff((26, 18, 26), (34, 24, 34), 231)


def petal(px):
    rgb = ramp(cells(px, 241, .5), (150, 98, 178), (206, 158, 224))
    return rgb, None, rgb * .16


def middle(px):
    rgb = tile((250, 214, 130), len(px.p))
    return rgb, None, rgb * .4


def hair(px):
    rgb = ramp(noise(px.p * (2, .12, 2), 1, 251 + px.seed), (22, 16, 26), (50, 38, 56)) + speck(px, 252, 5)
    rgb[px.edge < .5] *= 1.2
    return (rgb,)


def roll(px):
    """The bedroll: wool outside, a spiral on both ends."""
    rgb = ramp(noise(px.p, .4, 261) * .5 + cells(px, 262) * .5, (104, 72, 104), (146, 108, 140)) + speck(px, 263, 6)
    if px.face in ('west', 'east'):
        rgb[:] = (96, 64, 98)
        art = ('11111111', '1......1', '1.1111.1', '1.1..1.1', '1.1.11.1', '1.1....1', '1.111111', '1.......')
        i, j = np.minimum((px.fu * 8).astype(int), 7), np.minimum((px.fv * 8).astype(int), 7)
        rgb[np.array([art[b][a] == '1' for a, b in zip(i, j)])] = (158, 120, 152)
    else: rgb[(np.floor(px.v) % 3) == 0] *= .86
    return (rgb,)


def rope(px):
    rgb = ramp(cells(px, 271, .5), (138, 104, 66), (194, 154, 102))
    rgb[((px.u + px.v) % 1.5) < .5] *= .72
    return (rgb,)


def compass(px):
    rgb = tile((214, 200, 176), len(px.p))
    x, y = (px.fu - .5) * px.w, (px.fv - .5) * px.h
    rgb[(np.abs(x + y) < .4)] = (150, 70, 90)
    rgb[np.hypot(x, y) < .4] = (70, 46, 40)
    return (rgb,)


def embroidered(px):
    """The apron of the Gardener: a purple band near the hem."""
    rgb = APRON(px)[0]
    if px.face == 'north': rgb[(px.v > px.h - 2.1) & (px.v < px.h - 1.4)] = (116, 78, 124)
    return (rgb,)


def stitched(px):
    """The big pocket stands where the torn belly was; its stitches are a flower now."""
    rgb = OVERALL(px)[0] * 1.12
    if px.face == 'north':
        x, y = (px.fu - .5) * px.w, (px.fv - .55) * px.h
        for k in range(6):
            a = k * np.pi / 3 + .52
            rgb[np.hypot(x - 2.1 * np.cos(a), y - 2.1 * np.sin(a)) < .95] = (176, 142, 168)
        rgb[np.hypot(x, y) < .8] = (214, 176, 116)
        rim = (px.edge > .5) & (px.edge < 1.01) & (np.floor((px.u + px.v) * 1) % 2 == 0)
        rgb[rim] = (164, 132, 150)
        rgb[px.v > px.h - .5] = (138, 92, 136)
    return (rgb,)


def dots(rgb, glow, px, at, c, g=None):
    """Single texture pixels (half a unit each), counted from the left upper corner of the face."""
    i, j = np.floor(px.u * 2).astype(int), np.floor(px.v * 2).astype(int)
    for x, y in at:
        m = (i == x) & (j == y)
        rgb[m] = np.array(c) * (.34 if g is None else 1)         # the glow is laid over the colour: together they make c
        glow[m] = np.array(c) * .68 if g is None else g


EYE, EYE2 = (255, 226, 160), (255, 194, 110)


def gardener_face(px):
    rgb, glow = SKIN(px)[0] * 1.22, Z3(len(px.p))
    if px.face == 'north':                                        # 10 x 13 pixels
        for s in (1, 6):
            dots(rgb, glow, px, [(s + a, 5) for a in range(3)], (58, 42, 60), (0, 0, 0))
            dots(rgb, glow, px, [(s + a, 6) for a in range(3)], EYE)
            dots(rgb, glow, px, [(s, 7), (s + 2, 7)], EYE2)
            dots(rgb, glow, px, [(s + 1, 7), (s + 1, 6)], (104, 62, 66), (0, 0, 0))
        dots(rgb, glow, px, [(1, 4), (2, 3), (8, 4), (7, 3)], (92, 70, 88), (0, 0, 0))
        dots(rgb, glow, px, [(0, 9), (1, 9), (8, 9), (9, 9)], (206, 136, 152), (0, 0, 0))
        dots(rgb, glow, px, [(3, 10), (4, 11), (5, 11), (6, 10)], (128, 70, 90), (0, 0, 0))
    return rgb, None, glow


def scout_face(px):
    rgb, glow = BONE(px)[0], Z3(len(px.p))
    if px.face == 'north':                                        # 14 x 19 pixels
        dots(rgb, glow, px, [(x, y) for x in (6, 7) for y in range(0, 9)] + [(5, 2), (8, 4), (5, 5), (8, 7)], (62, 46, 56), (0, 0, 0))
        for s in (2, 9):
            dots(rgb, glow, px, [(s + a, 9) for a in range(3)], (74, 54, 64), (0, 0, 0))
            dots(rgb, glow, px, [(s + a, b) for a in range(3) for b in (10, 11)], EYE)
            dots(rgb, glow, px, [(s + 1, 11), (s + 1, 12)], (96, 58, 44), (0, 0, 0))
            dots(rgb, glow, px, [(s, 12), (s + 2, 12)], EYE2)
        dots(rgb, glow, px, [(6, 13), (7, 13), (6, 14), (7, 14)], (62, 42, 54), (0, 0, 0))
        dots(rgb, glow, px, [(3, 15), (4, 16), (5, 16), (6, 15), (7, 15), (8, 16), (9, 16), (10, 15)], (84, 56, 66), (0, 0, 0))
        dots(rgb, glow, px, [(1, 13), (1, 14), (2, 14), (12, 13), (12, 14), (11, 14)], (190, 136, 142), (0, 0, 0))
    return rgb, None, glow


def porter_face(px):
    rgb, glow = DARK(px)[0], Z3(len(px.p))
    if px.face == 'north':                                        # 18 x 16 pixels
        for s in (3, 12):
            dots(rgb, glow, px, [(s + a, b) for a in range(3) for b in (6, 7)], EYE)
            dots(rgb, glow, px, [(s + a, 8) for a in range(3)], EYE2)
            dots(rgb, glow, px, [(s + a, 4) for a in range(3)], (104, 86, 100), (0, 0, 0))
        dots(rgb, glow, px, [(6, 10), (7, 11), (8, 11), (9, 11), (10, 11), (11, 10)], (150, 122, 130), (0, 0, 0))
        dots(rgb, glow, px, [(2, 10), (3, 10), (14, 10), (15, 10)], (122, 76, 96), (0, 0, 0))
    return rgb, None, glow


def flower(parent, name, a, b, n=3, big=1.0):
    """A sprig: a stem from a to b with blossoms of crossed petals near its top."""
    p, L = aim(parent, name, a, b)
    p.box(-.25, 0, -.25, .5, L, .5, STEM)
    for i in range(n):
        y = L - i * 1.35 * big
        x = (0, .8, -.8)[i % 3] * big
        q = p.part(f'{name}_b{i}', (x, y, (-.4, .3, .1)[i % 3]), (0, i * 50, 15 * i))
        s = big
        q.box(-.9 * s, -.3 * s, -.3 * s, 1.8 * s, .6 * s, .6 * s, petal).box(-.3 * s, -.9 * s, -.3 * s, .6 * s, 1.8 * s, .6 * s, petal).box(-.3 * s, -.3 * s, -.9 * s, .6 * s, .6 * s, 1.8 * s, petal)
        q.box(-.35 * s, -.35 * s, -1.0 * s, .7 * s, .7 * s, .3 * s, middle)
    return p


def octagon(parent, name, x, w, d, mat):
    """A round thing along x, made of four crossed boxes."""
    for i in range(4): parent.part(f'{name}{i}', (0, 0, 0), (45 * i, 0, 0)).box(x - .015 * i, -d / 2, -d * .207, w + .03 * i, d, d * .414, mat)


def buckle(parent, name, at, w, h, t=.5):
    p = parent.part(name, np.linalg.inv(parent.world)[:3, :3] @ (np.array(at, float) - parent.world[:3, 3]))
    return p.box(-w / 2, -h / 2, -t, w, .6, t, BRASS).box(-w / 2, h / 2 - .6, -t, w, .6, t, BRASS).box(-w / 2, -h / 2 + .6, -t, .6, h - 1.2, t, BRASS).box(w / 2 - .6, -h / 2 + .6, -t, .6, h - 1.2, t, BRASS)


def fingers(hand, side, n, w, L, mat, spread=5, curl=-8):
    for i in range(n):
        x = (i - (n - 1) / 2) * (w + .15)
        f = hand.part(f'finger_{side}{i}', (x, 0, 0), (curl, 0, -spread * (i - (n - 1) / 2)))
        f.box(-w / 2, 0, -w / 2, w, L * (.6, .55)[i % 2], w, mat)
        f.part(f'finger_{side}{i}b', (0, L * (.6, .55)[i % 2] - .1, 0), (curl * 1.5, 0, 0)).box(-w / 2 + .05, 0, -w / 2 + .05, w - .1, L * .45, w - .1, mat)


# ==== the Gardener ================================================================================================
def gardener():
    m = Model('shade_gardener', (160, 128))
    r = m.root
    hips = r.part('hips', (0, -5, 0))
    for s, n in ((-1, 'r'), (1, 'l')):
        leg, L = aim(r, f'leg_{n}', (1.5 * s, 6, 0), (1.5 * s, 22.5, 0))
        leg.box(-.9, 0, -.9, 1.8, L, 1.8, SKIN).box(-1.25, L - .5, -2.6, 2.5, 2, 4, WRAP)
    hips.box(-2.4, 0, -1.9, 4.8, 20, 3.8, DUSK)
    for ring, (k, mat, top, low, n, w) in enumerate(((1.0, DUSK, -5, 15.5, 16, 2.15), (.9, PLUM, 8, 18.6, 14, 2.1))):
        for i in range(n):
            a = 2 * np.pi * (i + .5) / n
            x, z = math.sin(a), math.cos(a)
            f = (top + 5) / 23
            y = low + (.0, .8, .3, 1.1)[i % 4]
            slab(hips, f'pleat{ring}_{i}', (x * (2.7 + 2.3 * f) * k, top, z * (2.1 + 2.0 * f) * k), (x * 4.9 * k, y, z * 4.2 * k), w, .7, mat, (x, 0, z))
    ap, L = aim(hips, 'apron', (0, -4.6, -2.75), (0, 8.5, -4.35), (0, 0, 1))
    ap.box(-2.9, 0, -.35, 5.8, L, .6, embroidered)
    for s, n in ((-1, 'r'), (1, 'l')):
        ap.box(1.65 * s - 1.1, 5.2, -1.15, 2.2, 3.4, .8, POCKET).box(1.65 * s - 1.25, 4.8, -1.3, 2.5, .8, 1.05, APRON)
        for i in range(3):
            x = 1.65 * s + (i - 1) * .7
            base = ap.world @ np.array((x, 5, -.75, 1)); tip = ap.world @ np.array((x + (i - 1) * .55, 1.7 + i % 2 * .9, -1.0, 1))
            flower(ap, f'pick_{n}{i}', base[:3], tip[:3], 2, .55)
    t = r.part('torso', (0, -5, 0), (4, 0, 0))
    t.box(-2.3, -6.6, -1.6, 4.6, 7, 3.2, DUSK).box(-2, -5.2, -1.95, 4, 5, .5, APRON).box(-2.6, -.7, -2.1, 5.2, 1.3, 4.2, APRON)
    t.box(-.6, -.8, -3.6, 1.2, 1.3, 1.6, CREAM)                                    # the bow
    for s, n in ((-1, 'r'), (1, 'l')):
        t.part(f'bow_{n}', (.5 * s, -.2, -3.1), (0, 0, -18 * s)).box(0 if s > 0 else -2, -.6, -.3, 2, 1.2, .6, CREAM)
        t.part(f'tail_{n}', (.3 * s, .2, -3.2), (-5, 0, -12 * s)).box(-.5, 0, -.25, 1, 4.5 + s, .5, CREAM)
    t.box(-2.9, -7.4, -1.9, 5.8, 1.6, 3.8, CREAM)
    n_ = t.part('neck', (0, -7, 0), (2, 0, 0)).box(-.9, -2.6, -.9, 1.8, 3, 1.8, SKIN)
    h = n_.part('head', (0, -2.2, -.2), (2, 0, 5))
    h.box(-2.5, -6.5, -2.5, 5, 6.5, 5, gardener_face).box(-.3, -2.7, -2.75, .6, .7, .3, SKIN).box(-1.7, 0, -2.2, 3.4, .5, 3.4, SKIN)
    h.box(-2.8, -7.1, -2.3, 5.6, 2.6, 5.4, hair)
    strands = [(-2.9, -2.0, 9.5), (-3.0, -.7, 13), (-3.0, .7, 11), (-2.9, 2.1, 14), (2.9, -2.0, 11.5), (3.0, -.7, 9), (3.0, .7, 14), (2.9, 2.1, 12),
               (-1.9, 2.9, 15), (-.6, 3.1, 17), (.7, 3.0, 14.5), (1.9, 2.9, 16)]
    for i, (x, z, L) in enumerate(strands):
        q = h.part(f'hair{i}', (x, -6.6, z), (z * 1.3, 0, -x * 1.2))
        q.box(-.6, 0, -.6, 1.2, L * .55, 1.2, hair)
        q.part(f'hair{i}_tip', (0, L * .55 - .1, 0), (0, 0, x * .9)).box(-.5, 0, -.5, 1, L * .45, 1, hair)
    for i, (x, L, a) in enumerate(((-2.0, 2.6, 8), (-1.0, 1.7, -6), (1.9, 2.3, -10))):
        h.part(f'lock{i}', (x, -6.5, -2.6), (-3, 0, a)).box(-.5, 0, -.3, 1, L, .6, hair)
    hat = h.part('hat', (0, -6.3, .2), (-9, 0, -7))
    for i, (w, d) in enumerate(((11.5, 7.5), (9.8, 9.8), (7.5, 11.5))): hat.box(-w / 2, -.9 + i * .06, -d / 2, w, .7, d, STRAW)
    hat.box(-3.3, -2.0, -3.3, 6.6, 1.3, 6.6, PLUM).box(-3.1, -3.9, -3.1, 6.2, 2, 6.2, STRAW).box(-2.4, -4.6, -2.4, 4.8, .8, 4.8, STRAW)
    for i, (x, y, z, s) in enumerate(((2.3, -1.9, -3.7, 1), (3.5, -2.9, -3.1, .8), (3.9, -1.5, -3.2, .85), (4.3, .3, -3.6, .7), (4.6, 1.9, -3.5, .6))):
        q = hat.part(f'bloom{i}', (x, y, z), (0, -25, 12 * i))
        q.box(-1.3 * s, -.45 * s, -.4, 2.6 * s, .9 * s, .8, petal).box(-.45 * s, -1.3 * s, -.45, .9 * s, 2.6 * s, .9, petal).box(-.4 * s, -.4 * s, -.75, .8 * s, .8 * s, .5, middle)
    for i, (x, y, a) in enumerate(((1.2, -3.0, 40), (4.6, -3.7, -35), (5.3, -.6, -70), (5.2, 1.1, 60))):
        hat.part(f'leaf{i}', (x, y, -3.3), (10, -20, a)).box(-.5, -1.1, -.25, 1, 2.2, .5, LEAF)
    # the right hand carries the can, the left one holds up what she has just grown
    P = (6.5, -5.0, -7.6); pt, fc = (-.15, -.1, -1), (-1, 0, .15)
    for s, n, el, wr in ((-1, 'r', (-5.3, -1.2, .6), holds((-5.6, 9.9, -1.2), (0, 1, 0), (1, 0, 0), 1.5, 1.1, .4)), (1, 'l', (5.2, -1.8, .4), holds(P, pt, fc, 1.5, 1.1, .3))):
        if s < 0: a, L = aim(t, f'arm_{n}', (3.3 * s, -11, 0), el); f, K = aim(a, f'fore_{n}', el, wr)
        else: a, L, f, K = limb(t, n, (3.3 * s, -11, 0), el, wr)
        a.box(-1.45, -.6, -1.5, 2.9, 3.4, 3, CREAM).box(-1.15, 2.6, -1.2, 2.3, L - 3.4, 2.4, CREAM).box(-1.4, L - 1.5, -1.45, 2.8, 2, 2.9, PLUM)
        L = K
        f.box(-.85, 0, -.85, 1.7, L - 1.5, 1.7, ARM).box(-1.2, L - 2.2, -1.2, 2.4, 2.4, 2.4, GLOVE)
        if s > 0:
            g = palm(f, n, wr, pt, fc, GLOVE, w=1.9, L=1.5, t=1.1, fw=.42, fl=2.1, curl=(-44, -100), thumb=(50, 30), spread=0)
            flower(g, 'gift', (6.4, -2.9, -7.4), (8.0, -11.6, -8.6), 3, 1.15); break
        palm(f, n, wr, (0, 1, 0), (1, 0, 0), GLOVE, w=1.9, L=1.5, t=1.1, fw=.42, fl=2.3, curl=(-40, -100), thumb=(50, 30), spread=0)
    fr = [p for p in m.parts if p.name == 'hand_r'][0]
    w = aim(fr, 'can', (-5.6, 9.4, -1.2), (-5.6, 20, -1.2), (.45, 0, 1))[0]
    w.box(-.4, 0, -2.5, .8, .8, 5, BRASS).box(-.4, .5, -2.9, .8, 3.2, .8, BRASS).box(-.4, .5, 2.1, .8, 3.2, .8, BRASS)
    w.box(-2, 3.5, -2.9, 4, 5.4, 5.8, BRASS).box(-2.3, 3.2, -3.2, 4.6, .8, 6.4, WOOD).box(-2.25, 8.4, -3.15, 4.5, .7, 6.3, WOOD).box(-1.5, 3.1, -2.4, 3, .2, 4.8, INSIDE)
    sp = w.part('spout', (0, 7.4, -2.6), (58, 0, 0)).box(-.6, -6.5, -.6, 1.2, 6.5, 1.2, BRASS)
    sp.part('rose', (0, -6.4, 0), (20, 0, 0)).box(-1.2, -1, -1.2, 2.4, 1.1, 2.4, BRASS).box(-.8, -1.15, -.8, 1.6, .3, 1.6, INSIDE)
    for s in (-1, 1):                                                             # a flower scratched on both sides
        for dy, dz in ((0, 0), (-.8, 0), (.8, 0), (0, -.8), (0, .8)): w.box(2.0 if s > 0 else -2.15, 5.7 + dy, dz - .35, .15, .7, .7, petal)
    m.build()


# ==== the Scout ===================================================================================================
def scout():
    m = Model('shade_scout', (160, 128))
    b = m.root.part('body', (0, 8, 3), (0, 0, 0))
    b.box(-3.4, -3, -3, 6.8, 6, 8, HIDE).box(-2.9, -2.6, -8, 5.8, 5.2, 6, HIDE)
    tail, L = aim(b, 'tail', (0, 6.5, 7), (0, 3.2, 12), (0, 1, 0))
    tail.box(-1.5, 0, -1.5, 3, L, 3, HIDE)
    slab(tail, 'tail_tip', (0, 3.5, 11.6), (.8, -1.2, 14.2), 2.1, 2.1, BONE, (0, 1, 0))
    c = b.part('chest', (0, -.5, -7), (5, 0, 0))
    c.box(-4, -3.6, -8.5, 8, 7.6, 9.5, HIDE).box(-1.4, -4.3, -8, 2.8, 1, 9, BONE)
    for i in range(5): c.part(f'comb{i}', (0, -4.0, -7 + i * 2), (-24, 0, 0)).box(-.45, -3.9 + abs(i - 2) * .75, -.45, .9, 4.2 - abs(i - 2) * .75, .9, BONE)
    b.box(-1.1, -3.6, -6, 2.2, .8, 4, BONE)
    n = c.part('neck', (0, -.8, -8), (-14, 0, 0)).box(-2, -2, -4, 4, 4, 5, HIDE)
    h = n.part('head', (0, -1, -3.6), (16, 0, 13))                               # tilted like a curious dog's
    h.box(-3.5, -4, -4.5, 7, 9.5, 4.5, scout_face).box(-3.2, -3.7, 0, 6.4, 8, 1.2, HIDE).box(-.9, 2.3, -5.1, 1.8, 1.3, .7, HIDE)
    h.box(-3.8, -4.7, -3.8, 7.6, 1.6, 5.2, PLUM)
    for s, k in ((-1, 'r'), (1, 'l')):
        g = h.part(f'glass_{k}', (1.95 * s, -4.3, -4.4), (-24, -6 * s, 0))
        g.box(-1.8, -1.4, -.9, 3.6, .7, 1.3, BRASS).box(-1.8, .9, -.9, 3.6, .7, 1.3, BRASS).box(-1.8, -.7, -.9, .7, 1.6, 1.3, BRASS).box(1.1, -.7, -.9, .7, 1.6, 1.3, BRASS)                # no lens: his eyes shine through the frame
        h.box(3.5 if s > 0 else -4, -3.9, -4, .5, 1.2, 5, LEATHER)
        e = h.part(f'ear_{k}', (3.3 * s, -4.2, -.6), (0, 0, 28 * s)).box(-.8, -3.4, -.5, 1.6, 3.6, 1, HIDE)
        e.box(-.5, -4.4, -.35, 1, 1.1, .7, BONE)
    sc = c.part('scarf', (0, -.4, -8), (-10, 0, 0))
    sc.box(-4.5, -4.2, -1.6, 9, 2, 3.4, SCARF).box(-4.5, 2.8, -1.6, 9, 2, 3.4, SCARF).box(-4.9, -3.4, -1.3, 2, 7.2, 3, SCARF).box(2.9, -3.4, -1.3, 2, 7.2, 3, SCARF)
    for i, (x, L, a) in enumerate(((2.2, 8, -7), (3.9, 6, -15))):
        e = sc.part(f'end{i}', (x, 3.6, -1.7), (-7, 0, a)).box(-1.4, 0, -.5, 2.8, L, .8, SCARF)
        for j in range(3): e.box(-1.3 + j * .95, L, -.4, .6, 1 + j % 2 * .5, .6, PLUM)
    # the baggage
    b.box(-3.7, -3.3, -.9, 7.4, 6.6, 1.3, LEATHER).box(-4.3, -3.9, -12.3, 8.6, 8.4, 1.3, LEATHER)
    buckle(b, 'buckle', (4.45, 7.0, -8.6), 1.9, 1.9)
    rl = b.part('roll', (0, -5.8, 2.2), (0, 0, 0))
    octagon(rl, 'roll', -4.6, 9.2, 5.6, roll)
    rl.box(-4.75, -2, -2, 9.5, 4, 4, roll)
    for x in (-2.8, 1.8):
        octagon(rl, 'belt_' + ('r' if x < 0 else 'l'), x, 1.1, 6.1, LEATHER)
    for s, k in ((-1, 'r'), (1, 'l')):
        q = b.part(f'bag_{k}', (3.6 * s, -1.6, 1.4), (0, 0, -4 * s))
        x = 0 if s > 0 else -2.8
        q.box(x, 0, -3, 2.8, 5.8, 6, LEATHER).box(x - .25, -.5, -3.25, 3.3, 2.8, 6.5, LEATHER)
        o = x + 2.95 if s > 0 else x - .45
        for z in (-2.2, 1.3): q.box(o, 1.3, z, .5, 1.6, .9, BRASS)
        w = q.part(f'compass_{k}', (3.1 * s, 3.9, 0))
        octagon(w, f'case_{k}', -.3, .6, 3.2, BRASS)
        w.box(-.5, -1, -1, 1, 2, 2, compass)
    # hands in front, feet behind: one hand is lifted, he is about to run off and look
    for s, k, el, wr in ((-1, 'r', (-6.3, 12.5, -7.2), (-5.4, 21.5, -11.5)), (1, 'l', (6.6, 11.5, -8.6), (5.6, 17.0, -15.8))):
        a, L = aim(c, f'arm_{k}', (4.2 * s, 6, -10.5), el)
        a.box(-1.5, -1.2, -1.5, 3, L + 1.6, 3, HIDE).box(-1.7, L - 1.8, -1.7, 3.4, 1.4, 3.4, LEATHER)
        f, L = aim(a, f'fore_{k}', el, wr)
        f.box(-1.15, -.6, -1.15, 2.3, L + .6, 2.3, STONE).box(-1.35, L - 3.4, -1.35, 2.7, 2.2, 2.7, WRAP)
        g, _ = aim(f, f'hand_{k}', wr, (wr[0], wr[1] + 1.6 if s < 0 else wr[1] + 2.2, wr[2] - (3 if s < 0 else 1.2)))
        g.box(-1.5, -.5, -.7, 3, 2.2, 1.4, BONE)
        fingers(g.part(f'palm_{k}', (0, 1.5, 0)), k, 3, .85, 2.3, BONE, 9, 10 if s < 0 else -16)
    for s, k, kn, an in ((-1, 'r', (-4.6, 14, 2.4), (-4.2, 22.4, 8.2)), (1, 'l', (4.8, 13.4, 4.6), (4.4, 22.4, 10.6))):
        a, L = aim(b, f'leg_{k}', (3 * s, 8, 6), kn)
        a.box(-1.7, -1.5, -1.9, 3.4, L + 2, 3.8, HIDE)
        f, L = aim(a, f'shin_{k}', kn, an)
        f.box(-1.1, -.8, -1.1, 2.2, L + .8, 2.2, STONE).box(-1.3, L * .45, -1.3, 2.6, 1.3, 2.6, WRAP)
        g, L = aim(f, f'foot_{k}', an, (an[0], 22.95, an[2] - 6.2))
        g.box(-1.4, -1.2, -1, 2.8, L + 1.2, 2, BONE)
    m.build()


# ==== the Porter ==================================================================================================
def porter():
    m = Model('shade_porter', (320, 176))
    r = m.root
    for s, k in ((-1, 'r'), (1, 'l')):
        l = r.part(f'leg_{k}', (5 * s, 14, 0))
        l.box(-3.6, 0, -3.5, 7.2, 9, 7, DARK)
        for i in range(3): l.box(-3.5 + i * 2.4, 7.4, -5.6, 2.1, 2.6, 2.6, DARK)
        l.box(-3.8, 4, -3.7, 7.6, 2, 7.4, WRAP)
    b = r.part('body', (0, 14, 0))
    b.box(-9.5, -14, -6.5, 19, 15, 13, OVERALL).box(-8.6, -12.5, -8, 17.2, 12.5, 2, OVERALL).box(-8.5, -12, 6, 17, 11.5, 2, OVERALL).box(-10.3, -11, -5.2, 20.6, 10.5, 10.4, OVERALL)
    for side, (x0, z0, yaw, n) in enumerate(((0, -7.6, 180, 7), (0, 7.4, 0, 7), (-10, 0, -90, 4), (10, 0, 90, 4))):
        for i in range(n):
            u = (i - (n - 1) / 2) * 2.65
            a = math.radians(yaw); o = (math.sin(a), math.cos(a))
            x, z = x0 + o[1] * u, z0 - o[0] * u
            slab(b, f'hem{side}_{i}', (x - o[0] * .3, 12.5, z - o[1] * .3), (x + o[0] * .5, 17.8 + (i * 5 % 3) * .8, z + o[1] * .5), 2.5, .8, (OVERALL, DUSK)[i % 2], (o[0], 0, o[1]))
    b.box(-10.6, -6.6, -8.5, 21.2, 1.8, 17, LEATHER)                              # the belt
    # the pocket with his planks
    k = b.part('pocket', (0, -7.4, -8.2), (3, 0, 0))
    k.box(-6, 0, -2.6, 12, 9.6, 2.6, stitched).box(-6.4, -.8, -3, 12.8, 1.7, 3.2, LEATHER).box(-5.6, -1, -2.6, 11.2, .3, 2.3, INSIDE)
    for i in range(6): k.part(f'fringe{i}', (-5 + i * 2, 9.4, -1.6), (-4, 0, 0)).box(-.85, 0, -.4, 1.7, 1.2 + i * 5 % 3 * .6, .8, SCARF)
    for i, (x, z, w, L, a) in enumerate(((-4.0, -1.6, 2.2, 3.4, -5), (-1.4, -2.0, 2.8, 7.2, -2), (-1.9, -.8, 2.4, 9, 3), (1.6, -1.7, 2.5, 5.2, 4), (4.2, -1.3, 2.2, 3.2, 9))):
        k.part(f'plank{i}', (x, 0, z), (0, 0, a)).box(-w / 2, -L, -.45, w, L + 1, .9, WOOD)
    for s, n in ((-1, 'r'), (1, 'l')): buckle(b, f'hook_{n}', (7.0 * s, 8.3, -8.6), 2.6, 3.2, .7)
    c = b.part('chest', (0, -13, 0), (3, 0, 0))
    c.box(-9, -9, -6, 18, 10, 12, STONE).box(-10.5, -8, -5, 21, 7, 10, STONE).box(-7, -10.5, -4.5, 14, 2.4, 9, STONE).box(-7.5, -6, -7, 15, 7, 1.6, OVERALL).box(-8, -7, 5.4, 16, 8, 1.8, OVERALL)
    for s, n in ((-1, 'r'), (1, 'l')):
        c.box(5.6 * s - 1.1, -10.9, -7.6, 2.2, 11, 1, LEATHER).box(5.6 * s - 1.1, -11.3, -7.4, 2.2, .9, 15, LEATHER).box(5.6 * s - 1.1, -10.9, 6.8, 2.2, 11, 1, LEATHER)
        buckle(c, f'clip_{n}', (5.6 * s, -3.4, -7.6), 3, 2.8, .7)
    sc = c.part('scarf', (0, -9.6, -1), (6, 0, 0))
    sc.box(-6.4, -1.9, -5.6, 12.8, 2.6, 11, SCARF).box(-5.7, -3.2, -5, 11.4, 1.8, 9.8, SCARF)
    for s, n in ((-1, 'r'), (1, 'l')): sc.part(f'wrap_{n}', (5.6 * s, -.6, -5.9), (0, 0, -32 * s)).box(-6.6 if s > 0 else 0, -1, -1 - .05 * s, 6.6, 2.5, 1.7, SCARF)
    sc.part('knot', (0, 3.3, -6.6), (0, 0, 45)).box(-1.5, -1.5, -1, 3, 3, 1.8, SCARF)
    h = c.part('head', (0, -11.6, -2.6), (4, 0, -5))
    h.box(-4.5, -7.6, -4.5, 9, 8, 8.5, porter_face).box(-4, -8.2, -3.8, 8, .9, 7, DARK).box(-4.9, -5, -1.2, .7, 2.6, 2.6, DARK).box(4.2, -5, -1.2, .7, 2.6, 2.6, DARK)
    for i, (x, z, y, tx) in enumerate(((3.5, 4.5, -19.5, 4.5), (6, 5.5, -17.5, 8), (1.2, 5.4, -16.8, .4))): flower(c, f'grown{i}', (x, -7, z), (tx, y, z + .6), 3, 1.3)
    # arms like logs; the left hand waves a little
    for s, n, el, wr in ((-1, 'r', (-14.6, 6, -.5), (-15.2, 14.6, -3)), (1, 'l', (14.8, 5.5, -1), (15.0, 13.8, -4.5))):
        a, L = aim(c, f'arm_{n}', (11 * s, -5.5, 0), el)
        a.box(-4.2, -2.6, -4.4, 8.4, 7.6, 8.8, STONE).box(-3.8, 4.6, -4, 7.6, L - 3.6, 8, STONE).box(-4.5, 3.6, -4.7, 9, 1.4, 9.4, DUSK)
        f, L = aim(a, f'fore_{n}', el, wr)
        f.box(-4.1, -1, -4.3, 8.2, L, 8.6, STONE).box(-4.4, 1.2, -4.6, 8.8, 2.1, 9.2, WRAP).box(-4.3, 4.4, -4.5, 8.6, 1.8, 9, WRAP)
        g = f.part(f'hand_{n}', (0, L - 1, 0), (-4, 0, 0)).box(-3.4, 0, -3.4, 6.8, 3, 6.8, DARK)
        fingers(g.part(f'palm_{n}', (0, 2.8, -1.2)), n, 3, 2.0, 3.4, DARK, 3, -9)
        g.part(f'thumb_{n}', (-3.2 * s, .8, -1), (-10, 0, 14 * s)).box(-.9, 0, -.9, 1.8, 3.2, 1.8, DARK)
    # a coil of rope over the left shoulder
    for j, (x, w, L) in enumerate(((7.4, 2.5, 12.6), (8.6, 2.7, 14), (9.9, 2.4, 11.8))):
        N, mid = 16, -7.4 + L / 2
        pts = []
        for i in range(N):
            a = 2 * np.pi * i / N
            pts.append((x + w * math.sin(a), mid - L / 2 * math.cos(a), -7.9 - .25 * j + 1.1 * max(0, math.cos(a)) ** 2))
        co = c.part(f'coil{j}', (0, 0, 0))
        for i in range(N): slab(co, f'coil{j}_{i}', pts[i], pts[(i + 1) % N], .95, .95, rope, (0, 0, 1), .2)
    # the mallet on his belt, where others would hang a lantern
    q = b.part('mallet', (8.4, -6.2, -9.4), (0, 0, -6)).box(-.55, -1.6, -.5, 1.1, 9, 1.1, WOOD).box(-2.3, 5.6, -1.4, 4.6, 3, 2.8, WOOD)
    q.box(-2.45, 5.45, -1.55, .9, 3.3, 3.1, IRON).box(1.55, 5.45, -1.55, .9, 3.3, 3.1, IRON)
    # seen only at work: the same mallet in his fist and the bundle he carries
    m.worn |= {'held', 'load'} | {f'load{i}' for i in range(7)}
    q = [p for p in m.parts if p.name == 'hand_r'][0].part('held', (0, 3.6, -1.4), (-90, 0, 0))
    q.box(-.7, -3.4, -.7, 1.4, 14, 1.4, WOOD).box(-1.9, 8.4, -3.4, 3.8, 4, 6.8, WOOD).box(-2.05, 8.25, -3.7, 4.1, 4.3, 1.2, IRON).box(-2.05, 8.25, 2.5, 4.1, 4.3, 1.2, IRON)
    q = c.part('load', (0, 1.2, -14.5))
    for i, (y, z, L, a) in enumerate(((0, -2.6, 30, 1), (0, 0, 27, -2), (0, 2.6, 31, 1), (-2, -1.5, 28, -3), (-2, 1.3, 29, 2), (-4, -.4, 25, 4))):
        q.part(f'load{i}', (i % 3 - 1, y, z), (0, a, 0)).box(-L / 2, -1, -1.25, L, 1.9, 2.5, WOOD)
    q.part('load6', (0, 0, 0)).box(-6.6, -5.3, -4.2, 1, 6.6, 8.2, rope).box(5.6, -5.3, -4.2, 1, 6.6, 8.2, rope)
    m.build()


NIGHTCLOTH = stuff((40, 36, 78), (80, 72, 132), 241, .12); LINING = stuff((20, 16, 38), (34, 28, 58), 251); MITT = stuff((96, 88, 148), (142, 134, 190), 261); TAG = stuff((196, 184, 168), (232, 224, 206), 271)


def starry(px):
    """The hem of a cloak that was cut out of the night: a few stars still hang in it, more of them near the ground."""
    rgb = NIGHTCLOTH(px)[0]; glow = Z3(len(px.p)); i, j = np.floor(px.p[:, 0] * 2 + 400).astype(np.int64), np.floor(px.p[:, 1] * 2 + 400).astype(np.int64); k = np.floor(px.p[:, 2] * 2 + 400).astype(np.int64)
    m = _hash(i, j, k, 281) > 1.012 - .045 * np.clip((px.p[:, 1] - 12) / 12, 0, 1); rgb[m] = (120, 126, 170); glow[m] = (150, 172, 210); return rgb, None, glow


def nobody(px):
    """Two round eyes in the dark of a hood and nothing else."""
    rgb, glow = LINING(px)[0], Z3(len(px.p))
    if px.face == 'north':                                        # 9 x 7 pixels
        for s in (1, 6): dots(rgb, glow, px, [(s, 2), (s + 1, 2), (s, 3), (s + 1, 3), (s, 4), (s + 1, 4)], (206, 224, 255)); dots(rgb, glow, px, [(s + (s > 3), 2)], (250, 252, 255))
    return rgb, None, glow


def bit(px):
    t = .5 * cells(px, 291, .5) + .5 * noise(px.p, .6, 292); rgb = ramp(t, (70, 92, 176), (136, 176, 240), (226, 240, 255)); return rgb * .45, None, rgb * .6


def nameless(build=True):
    """The smallest of them: nobody has given it a name, so the label on its neck is blank. It carries what it finds against its chest."""
    m = Model('shade_nameless', (256, 64)); r = m.root; b = r.part('body', (0, 24, 0)); W = starry
    for i, (y, h, w) in enumerate(((-1.7, 1.7, 7.4), (-3.9, 2.3, 7.0), (-6.2, 2.4, 6.2), (-7.8, 1.7, 5.2))):
        for j in range(3): b.part(f'skirt{i}_{j}', (0, 0, 0), (0, 60 * j, 0)).box(-w / 2, y - .01 * j, -w * .29, w, h + .02 * j, w * .58, W)
    for i in range(12):
        a = 30 * i; L = 1.5 + 1.1 * float(_hash(np.int64(i), np.int64(3), np.int64(1), 7)); s = math.sin(math.radians(a)); c = math.cos(math.radians(a))
        b.part(f'hem{i}', (3.35 * s, -2.1, 3.35 * c), (0, a, 0)).part(f'hemt{i}', (0, 0, 0), (9, 0, 0)).box(-.95, 0, -.25, 1.9, L, .5, W)
    c = b.part('cape', (0, -7.6, 0)); [c.part(f'cape{j}', (0, 0, 0), (0, 60 * j, 0)).box(-2.9, 0, -1.7, 5.8, 1.5, 3.4, NIGHTCLOTH) for j in range(3)]
    h = b.part('head', (0, -7.6, 0)); h.box(-2.6, -4.6, -2.0, 5.2, 4.8, 4.6, NIGHTCLOTH).box(-2.2, -5.3, -1.8, 4.4, .9, 4.2, NIGHTCLOTH).box(-2.25, -4.15, -2.12, 4.5, 3.5, .3, nobody)
    for s in (-1, 1): h.box(s * 2.55 - .45, -4.7, -2.75, .9, 4.6, 2.2, NIGHTCLOTH)
    h.box(-2.5, -5.2, -2.8, 5.0, .95, 1.9, NIGHTCLOTH).box(-2.4, -.5, -2.6, 4.8, .7, 1.2, NIGHTCLOTH)
    for s in (0, 1): h.part('lid_' + 'rl'[s], ((-1.25, 1.25)[s], -3.15, -2.2)).box(-.52, 0, -.12, 1.04, 1.6, .2, LINING)
    t = h.part('tip', (0, -5.0, .6), (-46, 0, 0)); t.box(-1.7, -2.0, -1.5, 3.4, 2.4, 3, NIGHTCLOTH); t = t.part('tip1', (0, -1.8, 0), (-38, 0, 0)); t.box(-1.1, -2.0, -1.0, 2.2, 2.2, 2, NIGHTCLOTH); t = t.part('tip2', (0, -1.8, 0), (-34, 0, 0)); t.box(-.6, -1.9, -.55, 1.2, 2.1, 1.1, W).box(-.35, -2.5, -.35, .7, .8, .7, bit)
    k = b.part('tag', (.9, -7.0, -3.0), (-4, 0, -9)); k.box(-.1, -.5, -.05, .2, .8, .1, BRASS).box(-.95, .2, -.14, 1.9, 2.3, .28, TAG).box(-.3, .4, -.2, .6, .5, .1, BRASS)
    for n, s in (('r', -1), ('l', 1)):
        sh, el, wr = (s * 2.5, 17.4, -.6), (s * 3.9, 19.2, -2.2), (s * 1.75, 18.8, -3.9); a, A, f, F = limb(b, n, sh, el, wr)
        a.box(-.95, -.4, -.95, 1.9, A + .5, 1.9, NIGHTCLOTH); f.box(-.9, -.2, -.9, 1.8, F - .1, 1.8, NIGHTCLOTH).box(-1.05, F - .7, -1.05, 2.1, .7, 2.1, W)
        palm(f, n, wr, (-s * .8, -.15, -.5), (-s * .5, 0, .9), MITT, w=1.2, L=.8, t=.9, count=2, fw=.55, fl=1.1)
    g = b.part('gift', (0, -5.7, -5.0), (14, 30, 8)); g.box(-1.1, -1.3, -1.0, 2.2, 2.6, 2.0, bit).part('gift1', (.3, -.9, .2), (20, 30, 30)).box(-.8, -.9, -.8, 1.6, 1.8, 1.6, bit); m.worn |= {'gift', 'gift1', 'lid_r', 'lid_l'}
    if build: m.build()
    return m


if __name__ == '__main__':
    for n in sys.argv[1:] or ('gardener', 'scout', 'porter'): globals()[n]()
