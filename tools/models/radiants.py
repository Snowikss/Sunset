"""Act 1: the creatures of the Light. Four that fight (the Lamplighter, the Hound, the Bellringer, the Knight) and two that do not
(the Moth Deer, the Lamp Cat). Run: python3 tools/models/radiants.py [lamplighter hound bellringer knight moth_deer lamp_cat]
They are kin of the Core: plates of dark stone over something that burns. Same way of building as workers.py."""
import sys, math
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from workers import aim, slab, cells, dots, stuff, tile, IRON, LEATHER, WOOD, unrolled


def lum(rgb, k=.66): return rgb * (1 - k), None, rgb * k


# ---- materials ---------------------------------------------------------------------------------------------------
def sun(px):
    """The fire itself: square patches from amber to white."""
    t = .55 * cells(px, 301, .75) + .45 * noise(px.p, .35, 302)
    return lum(ramp(t * 1.15 - .05, (214, 104, 22), (255, 170, 52), (255, 214, 112), (255, 248, 214)))


def ember(px):
    return lum(ramp(cells(px, 303, .5), (236, 128, 34), (255, 196, 90)))


def stone_(seed, lo, hi, crack):
    def mat(px):
        t = .5 * cells(px, seed, 1.5) + .5 * noise(px.p, .25, seed + 1)
        rgb = ramp(t, lo, hi) + speck(px, seed + 2, 6)
        rgb[px.edge < .5] *= 1.28
        glow = Z3(len(px.p))
        if crack:
            q = np.floor(px.p * 2) / 2
            k = np.abs(noise(q, .17, seed + 3) - .5)
            k2 = noise(q, .08, seed + 4) > .5
            rgb[(k < .02) & k2] *= .7
            m = (k < crack) & k2
            rgb[m] = (96, 48, 14); glow[m] = (168, 104, 34)
        return rgb, None, glow
    return mat


STONE = stone_(311, (46, 39, 50), (96, 84, 98), .007)
SMOOTH = stone_(321, (40, 34, 44), (80, 70, 84), 0)
PLATE = stone_(331, (62, 53, 64), (118, 104, 116), .005)
GOLD = stuff((156, 104, 44), (226, 172, 88), 341, 0, 1.3)
BRONZE = stuff((122, 76, 36), (176, 120, 58), 351, 0, 1.25)
COAT = stuff((48, 38, 44), (76, 62, 68), 361, .16)
IVORY = stuff((176, 158, 134), (226, 210, 184), 371)


def hem(px):
    """Cloth that smoulders at its lower edge."""
    rgb, glow = COAT(px)[0], Z3(len(px.p))
    k = px.v > px.h - .5 - 1.2 * cells(px, 381, .5)
    if px.face not in ('up', 'down'):
        rgb[k] = (110, 52, 18); glow[k] = (150, 80, 26)
    return rgb, None, glow


def bell(px):
    """Old gold, turned in rings; the light inside comes out through the cracks."""
    t = .4 * cells(px, 391, 1) + .6 * noise(px.p, .3, 392)
    rgb = ramp(t, (138, 84, 32), (196, 134, 58), (236, 184, 100)) + speck(px, 393, 6)
    y = np.floor(px.p[:, 1] * 2) / 2
    rgb[(y % 5) < .5] *= .62
    rgb[(y % 5 >= .5) & (y % 5 < 1)] *= 1.2
    glow = Z3(len(px.p))
    q = np.floor(px.p * 2) / 2
    k = np.abs(noise(q, .13, 394) - .5)
    rgb[k < .03] *= .5
    m = k < .014
    rgb[m] = (130, 70, 20); glow[m] = (125, 110, 60)
    return rgb, None, glow


def mirror(px):
    """Polished until it shows nothing but light."""
    if px.face != 'north': return GOLD(px)
    d = px.p[:, 0] * .8 + px.p[:, 1] * .55
    q = np.floor(d * 2) / 2
    t = .5 + .5 * np.sin(q * .42) * .8 + .15 * np.sin(q * 1.7)
    rgb = ramp(t, (96, 104, 124), (164, 172, 186), (236, 234, 224)) + speck(px, 401, 4)
    return rgb, None, rgb * np.clip(t - .55, 0, 1)[:, None] * .7


def mask(slits, teeth=False):
    """A stone face; slits: (x, y, length, slant) in texture pixels from the middle and the top."""
    def mat(px):
        rgb, _, glow = PLATE(px)
        if px.face == 'north':
            i, j = np.floor((px.u - px.w / 2) * 2), np.floor(px.v * 2)
            for s in (-1, 1):
                for x, y, n, sl in slits:
                    for a in range(n):
                        cx = s * (x + a) - (1 if s < 0 else 0)
                        cy = y - int(a * sl)
                        m = (i == cx) & (j == cy)
                        rgb[m] = (90, 76, 46); glow[m] = (165, 154, 110)
                        m = (i == cx) & ((j == cy - 1) | (j == cy + 1)) & (glow.sum(1) == 0)
                        rgb[m] *= .45
        return rgb, None, glow
    return mat


def crest(px):
    """A sun with rays, cast on the front of things."""
    rgb, glow = GOLD(px)[0], Z3(len(px.p))
    if px.face == 'north':
        x, y = (px.fu - .5) * px.w, (px.fv - .5) * px.h
        r, a = np.hypot(x, y), np.arctan2(y, x)
        R = min(px.w, px.h) / 2
        m = (r < R * .42) | ((r < R * .95) & (np.abs((a / (np.pi / 4) + .5) % 1 - .5) < .16))
        rgb[m] = (100, 72, 30); glow[m] = (155, 130, 66)
    return rgb, None, glow


# ---- shapes ------------------------------------------------------------------------------------------------------
def drum(parent, name, y, h, d, mat, n=4):
    """A round thing standing upright, d wide."""
    for i in range(n): parent.part(f'{name}{i}', (0, 0, 0), (0, 45 * i, 0)).box(-d / 2, y - .01 * i, -d * .207, d, h + .02 * i, d * .414, mat)


def ring(parent, name, mid, rx, rz, t, mat, n=12, skip=(), tilt=(0, 0, 0)):
    p = parent.part(name, np.linalg.inv(parent.world)[:3, :3] @ (np.array(mid, float) - parent.world[:3, 3]), tilt)
    P = lambda i: (p.world @ np.array((rx * math.sin(2 * np.pi * i / n), 0, rz * math.cos(2 * np.pi * i / n), 1)))[:3]
    for i in range(n):
        if i not in skip: slab(p, f'{name}_{i}', P(i), P(i + 1), t, t, mat, p.world[:3, 1], .1)
    return p


def shard(parent, name, at, size, rot, mat=None):
    parent.part(name, np.linalg.inv(parent.world)[:3, :3] @ (np.array(at, float) - parent.world[:3, 3]), rot).box(-size[0] / 2, -size[1] / 2, -size[2] / 2, *size, mat or PLATE)


def by(m, name): return [p for p in m.parts if p.name == name][0]


def claws(hand, side, n, w, L, mat, tip=None, curl=-10, spread=8):
    for i in range(n):
        k = i - (n - 1) / 2
        f = hand.part(f'finger_{side}{i}', (k * (w + .2), 0, 0), (curl, 0, -spread * k)).box(-w / 2, 0, -w / 2, w, L * .55, w, mat)
        f.part(f'finger_{side}{i}b', (0, L * .55 - .1, 0), (curl * 2, 0, 0)).box(-w / 2 + .05, 0, -w / 2 + .05, w - .1, L * .5, w - .1, tip or mat)


# ==== the Lamplighter =============================================================================================
def lamplighter():
    m = Model('light_lamplighter', (256, 128))
    r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l, L = aim(r, f'leg_{n}', (2.1 * s, -2, 0), (2.5 * s, 10.5, -.9)); l.box(-1.3, -1, -1.4, 2.6, L + 1, 2.8, SMOOTH)
        k, L = aim(l, f'shin_{n}', (2.5 * s, 10.5, -.9), (2.6 * s, 22, .4))
        k.box(-1, 0, -1, 2, L, 2, SMOOTH).box(-1.5, -1.3, -1.7, 3, 3, 3.2, STONE).box(-1.5, L - 4, -1.5, 3, 4, 3, STONE).box(-1.6, L - .2, -3.6, 3.2, 2.2, 5.4, STONE)
    hips = r.part('hips', (0, -2, 0))
    hips.box(-3.4, -2, -2.4, 6.8, 3.4, 4.8, SMOOTH).box(-3.9, -2.6, -2.9, 7.8, 1.5, 5.8, LEATHER).box(-1.1, -2.9, -3.4, 2.2, 2.1, .8, GOLD)
    for i in range(13):                                                           # the coat is open in front
        a = math.radians(32 + i * 296 / 12); x, z = math.sin(a + np.pi), math.cos(a + np.pi)
        slab(hips, f'coat{i}', (3.5 * x, -3.6, 2.5 * z), (6.2 * x, 11.5 + (i * 3 % 4) * 1.1 + (2.4 if z > .4 else 0), 4.6 * z + (1.2 if z > 0 else 0)), 2.5, .6, hem, (x, 0, z))
    t = r.part('torso', (0, -4, 0), (9, 0, 0))
    t.box(-3.1, -11.5, -2.2, 6.2, 12, 4.4, SMOOTH).box(-3.9, -11.8, -2.8, 7.8, 8, 5.6, COAT).box(-3.5, -4.5, -2.6, 7, 5, 5.2, COAT).box(-.35, -11, -3.05, .7, 11, .4, ember)
    for i in range(4): t.box(.9, -10 + i * 2.6, -3.2, .9, .9, .5, GOLD)
    for s, n in ((-1, 'r'), (1, 'l')):
        t.part(f'pad_{n}', (4.2 * s, -11.8, 0), (0, 0, 18 * s)).box(-2.6, -1.4, -3.2, 5.2, 1.7, 6.4, PLATE).box(-2.2, -2.3, -2.6, 4.4, 1.2, 5.2, STONE)
        t.part(f'collar_{n}', (2.0 * s, -11.5, .4), (8, -24 * s, 12 * s)).box(-1.9, -5, -.5, 3.8, 5.4, 1, hem)
    t.part('collar_b', (0, -11.5, 2.3), (-12, 0, 0)).box(-3, -5.6, -.5, 6, 6, 1, hem)
    nk = t.part('neck', (0, -11.5, -.4), (4, 0, 0)).box(-1, -2.5, -1, 2, 3, 2, ember)
    h = nk.part('head', (0, -2.2, -.4), (4, 0, -6))
    h.box(-2.5, -6.2, -2.5, 5, 6, 5, sun)
    face = mask(((1, 5, 3, .5),))
    h.box(-2.9, -6.4, -3.3, 5.8, 4.4, 1.1, face).box(-1.1, -2.1, -3.6, 2.2, 1.9, 1.2, PLATE).box(-.6, -3.9, -4.2, 1.2, 2.6, 1, PLATE)
    for s, n in ((-1, 'r'), (1, 'l')): h.part(f'cheek_{n}', (2.6 * s, -3, -1.4), (0, 14 * s, 5 * s)).box(-.5, -2.6, -1.4, 1, 5, 2.9, STONE)
    h.box(-2.8, -5.8, 1.4, 5.6, 5, 1.5, STONE)
    hat = h.part('hat', (0, -6.3, 0), (-7, 0, 5))
    drum(hat, 'brim', -.5, .8, 10.6, SMOOTH); drum(hat, 'band', -2, 1.6, 6.6, GOLD); drum(hat, 'pipe', -7, 5.1, 6.2, STONE)
    top = hat.part('hat_top', (0, -6.8, 0), (-5, 0, 11)); drum(top, 'top', -2.2, 2.3, 6.5, STONE)
    for i, (x, z, a) in enumerate(((-1.4, -.6, -8), (.9, .3, 10), (.1, -1.4, 2))): top.part(f'flame{i}', (x, -2.0, z), (0, 20 * i, a)).box(-.7, -2.4 - i * .6, -.7, 1.4, 2.6 + i * .6, 1.4, sun)
    # the right hand holds the pole, the left one the shears for shadows
    sh = lambda s: t.world[:3, :3] @ np.array((4.6 * s, -10.6, 0)) + t.world[:3, 3]
    el, wr = (-8.4, -5.5, 1.4), (-9.4, -5.0, -7.2)
    a, L = aim(t, 'arm_r', sh(-1), el); a.box(-1.5, -1, -1.6, 3, L + 1.5, 3.2, COAT).box(-1.8, L - 2, -1.9, 3.6, 2.2, 3.8, PLATE)
    f, L = aim(a, 'fore_r', el, wr, (0, -1, 0)); f.box(-1.1, 0, -1.1, 2.2, L - 1, 2.2, COAT).box(-1.5, L - 4, -1.5, 3, 3.2, 3, STONE)
    g = f.part('hand_r', (0, L, 0)).box(-1.2, -1, -1.2, 2.4, 2.4, 2.4, SMOOTH)
    p, L = aim(g, 'pole', (-9.4, 22, -7.4), (-9.4, -27, -7.4), (0, 0, 1))
    p.box(-.65, 0, -.65, 1.3, L, 1.3, WOOD).box(-.9, 0, -.9, 1.8, 2.4, 1.8, GOLD).box(-.9, L - 9, -.9, 1.8, 1.4, 1.8, GOLD).box(-.9, 23, -.9, 1.8, 5.5, 1.8, LEATHER)
    p.box(-.5, L - 1, -7.2, 1, 1, 8, GOLD).box(-.5, L - 4, -5, 1, 3.5, .9, GOLD)
    k = p.part('lamp', (0, L - .6, -6.6), (180, 0, 0))                            # y points down here
    k.box(-.3, 0, -.3, .6, 2.6, .6, GOLD)
    drum(k, 'cap', 2.4, 1.2, 4.2, GOLD); drum(k, 'lid', 3.5, 1, 7.2, PLATE); k.box(-2.3, 4.5, -2.3, 4.6, 6.6, 4.6, sun); drum(k, 'foot', 11, 1.2, 7, PLATE); drum(k, 'knob', 12.1, 1, 3, GOLD)
    for x in (-1, 1):
        for z in (-1, 1): k.box(2.35 * x - .45, 4.4, 2.35 * z - .45, .9, 6.7, .9, GOLD)
    el, wr = (8.2, -4.6, 1.8), (8.4, 3.6, -3.0)
    a, L = aim(t, 'arm_l', sh(1), el); a.box(-1.5, -1, -1.6, 3, L + 1.5, 3.2, COAT).box(-1.8, L - 2, -1.9, 3.6, 2.2, 3.8, PLATE)
    f, L = aim(a, 'fore_l', el, wr); f.box(-1.1, 0, -1.1, 2.2, L - 1, 2.2, COAT).box(-1.5, L - 4, -1.5, 3, 3.2, 3, STONE)
    g = f.part('hand_l', (0, L - 1, 0)).box(-1.2, 0, -1, 2.4, 2.2, 2, SMOOTH)
    for s, n in ((-1, 'a'), (1, 'b')):
        b, L = aim(g, f'shear_{n}', (8.4, 7.2, -4.2), (8.4 + 2.6 * s, 18.5, -8.2), (1, 0, .3))
        b.box(-.4, 0, -.9, .8, L, 1.8, IRON).box(-.45, 1, -.25, .9, L - 1.4, .5, ember)
        c, L = aim(b, f'grip_{n}', (8.4, 7.2, -4.2), (8.4 - 1.5 * s, 3.6, -2.9), (1, 0, .3)); c.box(-.5, -.4, -.6, 1, L, 1.2, GOLD)
    m.build()


# ==== the Hound ===================================================================================================
def hound():
    m = Model('light_hound', (192, 128))
    b = m.root.part('body', (0, 8, 3))
    b.box(-2.2, -2.6, -6, 4.4, 4.6, 9, sun).box(-2.8, -3, 1, 5.6, 5.6, 5, sun)
    for i in range(4): b.part(f'rib{i}', (0, -3, -5.4 + i * 2.7), (8, 0, 0)).box(-2.9 + i * .12, -.6, -1, 5.8 - i * .24, 4.6 - i * .5, 1.9, STONE).box(-1, -1.5 - (i % 2) * .5, -.6, 2, 1.4, 1.4, PLATE)
    b.box(-3.3, -3.6, 2.6, 6.6, 5, 4.4, STONE)
    c = b.part('chest', (0, -.6, -6), (4, 0, 0))
    c.box(-3, -3, -7.5, 6, 6.6, 8, sun).box(-3.3, 1.6, -7.8, 6.6, 3.6, 8.4, SMOOTH).box(-2.6, -3, -8.3, 5.2, 5.6, 1, STONE).box(-3.7, -3.8, -3.4, 7.4, 6.4, 3, STONE).box(-3.9, -3.6, -7.2, 7.8, 7, 3.2, STONE).box(-2, 2.8, -8, 4, 2.2, 6.5, PLATE).box(-1.2, -4.8, -7, 2.4, 1.4, 6.4, PLATE)
    for i in range(3): c.part(f'spine{i}', (0, -4.2, -6 + i * 2.4), (-38, 0, 0)).box(-.5, -4.6 + i * .8, -.6, 1, 4.8 - i * .8, 1.2, PLATE)
    nk, L = aim(c, 'neck', (0, 5.0, -9.4), (0, -2.6, -14.6)); nk.box(-1.9, -1, -2, 3.8, L + 1, 4, sun).box(-2.4, .2, -2.5, 4.8, 2.6, 5, STONE).box(-2.3, 4, -2.4, 4.6, 2.8, 4.8, STONE)
    hd, _ = aim(nk, 'head', (0, -3.4, -14.4), (0, 6.6, -15.4))                     # its y axis points down again
    hd = hd.part('skull', (0, 0, 0), (0, 0, 0))
    hd.box(-2.3, -2.3, -3.5, 4.6, 4.4, 5, sun).box(-2.8, -2.9, -3.2, 5.6, 2.6, 5, STONE).box(-2.9, -2.6, -4.2, 5.8, 3, 1.6, mask(((1, 3, 4, .5),)))
    hd.box(-1.5, -1.2, -9.6, 3, 2, 6, PLATE).box(-1, -1.8, -9.2, 2, .8, 5.4, STONE).box(-1.1, .7, -9.2, 2.2, .7, 5.6, ember)
    for i in range(3):
        for s in (-1, 1): hd.box(1.25 * s - .3, .6, -9.3 + i * 1.7, .6, 1.5 - i * .25, .7, IVORY)
    j = hd.part('jaw', (0, 1.6, -3), (20, 0, 0)).box(-1.4, 0, -6, 2.8, 1.2, 6.4, STONE).box(-1, -.35, -5.6, 2, .5, 5, ember)
    for i in range(2):
        for s in (-1, 1): j.box(1.05 * s - .25, -1.1, -5.7 + i * 1.8, .5, 1.3, .6, IVORY)
    for s, n in ((-1, 'r'), (1, 'l')):
        hd.part(f'ear_{n}', (2 * s, -2.4, .6), (-62, 0, 16 * s)).box(-.7, -5.6, -.6, 1.4, 5.8, 1.2, STONE).box(-.35, -6.8, -.35, .7, 1.4, .7, ember)
    ring(nk, 'collar', (0, 1.2, -12.1), 4.2, 4.2, .8, GOLD, 12, tilt=(0, 0, 0))
    for i in range(3): shard(nk, f'link{i}', (.3 * (i % 2), 6.3 + i * 1.5, -14.6 - i * .2), (1.5 if i % 2 else .6, 1.8, .6 if i % 2 else 1.5), (0, 0, 0), IRON)
    for i, (x, y, z) in enumerate(((3.4, -3.2, -9.2), (-3.5, -4.6, -8.2), (2.2, -6.4, -10), (-2.4, -1.6, -5.8))): shard(b, f'mane{i}', (x, y, z), (1.3, 2.6, 1.3), (20 * i, 30 * i, 24), (PLATE, sun)[i % 2])
    tl, L = aim(b, 'tail', (0, 6.5, 9.6), (0, 2.4, 15), (0, 1, 0)); tl.box(-.9, 0, -.9, 1.8, L, 1.8, STONE)
    t2, L = aim(tl, 'tail_b', (0, 2.4, 15), (0, -3.6, 18), (0, 1, 0)); t2.box(-.65, 0, -.65, 1.3, L, 1.3, sun).box(-.9, 1.4, -.9, 1.8, 1.8, 1.8, PLATE)
    shard(t2, 'tail_c', (0, -5.2, 18.6), (1.7, 2.6, 1.7), (20, 30, 0), sun)
    for s, n in ((-1, 'r'), (1, 'l')):
        P = [(3.4 * s, 7, -7.4), (4.0 * s, 14.2, -5.2), (3.9 * s, 21.6, -7.2)]
        a, L = aim(c, f'arm_{n}', P[0], P[1]); a.box(-1.3, -1.6, -1.9, 2.6, L + 1.6, 3.8, SMOOTH)
        f, L = aim(a, f'fore_{n}', P[1], P[2]); f.box(-.8, -.6, -.8, 1.6, L, 1.6, SMOOTH).box(-1.15, 1, -1.2, 2.3, 3.6, 2.4, SMOOTH).box(-1.3, L - 2.8, -1.4, 2.6, 2.4, 2.8, GOLD)
        g, _ = aim(f, f'hand_{n}', P[2], (P[2][0], 23.0, P[2][2] - 3.4)); g.box(-1.6, -.8, -.9, 3.2, 2.8, 1.8, GOLD)
        claws(g.part(f'palm_{n}', (0, 1.9, .1)), n, 3, .85, 3.8, GOLD, ember, 9, 9)
        P = [(2.8 * s, 7, 7.4), (4.0 * s, 14, 4.4), (3.7 * s, 18.6, 9.8), (3.7 * s, 22.4, 8.2)]
        a, L = aim(b, f'leg_{n}', P[0], P[1]); a.box(-1.5, -1.6, -2.3, 3, L + 1.8, 4.6, SMOOTH)
        f, L = aim(a, f'shin_{n}', P[1], P[2]); f.box(-.9, -.6, -.9, 1.8, L + .8, 1.8, SMOOTH).box(-1.2, 1, -1.3, 2.4, 3.4, 2.6, STONE)
        h, L = aim(f, f'hock_{n}', P[2], P[3]); h.box(-.9, -.4, -.9, 1.8, L + .6, 1.8, STONE)
        g, _ = aim(h, f'foot_{n}', P[3], (P[3][0], 23.1, P[3][2] - 3.2)); g.box(-1.4, -.9, -.9, 2.8, 2.8, 1.8, PLATE)
        claws(g.part(f'toes_{n}', (0, 1.8, .2)), n + 'f', 3, .7, 1.9, ember, None, 6, 8)
    m.build()


# ==== the Bellringer ==============================================================================================
def bellringer():
    m = Model('light_bellringer', (320, 176))
    r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l = r.part(f'leg_{n}', (4.4 * s, 14, 0)); l.box(-2.4, 0, -2.4, 4.8, 8.4, 4.8, STONE).box(-3, 7.4, -4.6, 6, 2.6, 7.6, STONE)
        for i in range(3): l.box(-2.9 + i * 2, 8.4, -5.6, 1.7, 1.6, 1.6, PLATE)
    b = r.part('body', (0, 16, 0))
    for i, (y, h, d, mat) in enumerate(((-.4, 1.2, 24, GOLD), (-3.6, 3.4, 22.6, bell), (-8.2, 4.8, 20.2, bell), (-9.4, 1.3, 20.6, GOLD), (-16.4, 7.2, 18, bell), (-21, 4.8, 15.6, bell), (-22.2, 1.3, 16.2, GOLD), (-24.4, 2.4, 12.4, bell))): drum(b, f'tier{i}_', y, h, d, mat)
    drum(b, 'inside', .7, .3, 20, sun)
    b.box(-3.6, -16.2, -9.9, 7.2, 7.2, 1.2, crest)
    for i, (x, y, w, h) in enumerate(((.2, -9.2, .8, 2.4), (1.0, -7.6, .8, 2.6), (.3, -5.4, .8, 2.2), (-.6, -3.6, .9, 3.4))): b.box(x, y, -11.55 if y > -4 else -10.4, w, h, .5, sun)
    b.box(-.9, .5, -.9, 1.8, 4, 1.8, IRON).box(-1.8, 3.8, -1.8, 3.6, 2.6, 3.6, GOLD)
    for i in range(6):                                                            # plates of stone that grow over the gold
        a = math.radians(25 + i * 60); x, z = math.sin(a), math.cos(a)
        slab(b, f'over{i}', (8.3 * x, -7.5, 8.3 * z), (9.5 * x, .5 + i * 7 % 5, 9.5 * z), 4.4 - i % 2, 1.2, STONE, (x, 0, z))
    c = b.part('chest', (0, -23.6, 0), (6, 0, 0))
    c.box(-6.6, -2.6, -4, 13.2, 3.4, 8, STONE).box(-4, -4, -3, 8, 2, 6.4, PLATE)
    for s, n in ((-1, 'r'), (1, 'l')): c.part(f'pad_{n}', (7 * s, -1.4, 0), (0, 0, 22 * s)).box(-3, -2.2, -3.8, 6, 2.8, 7.6, PLATE).box(-2.4, -3.2, -3, 4.8, 1.4, 6, STONE)
    h = c.part('head', (0, -3.4, -2), (8, 0, 5))
    h.box(-2.7, -5.4, -2.7, 5.4, 5.6, 5.4, sun).box(-3.1, -5.6, -3.4, 6.2, 3.6, 1.1, mask(((1, 4, 4, .34),))).box(-2.6, -1.9, -3.2, 5.2, 2, 1, STONE)
    h.box(-3.4, -6.8, -3.2, 6.8, 1.8, 6.6, STONE).box(-3.3, -5.2, -1.8, 1, 5, 5, STONE).box(2.3, -5.2, -1.8, 1, 5, 5, STONE).box(-2.9, -5.2, 2.2, 5.8, 5, 1.2, STONE)
    for i, (w, hh) in enumerate(((5, 1.4), (3.6, 1.4), (2.2, 1.8))): h.box(-w / 2, -8 - i * 1.3, -w / 2 + .2, w, hh, w, (PLATE, GOLD, PLATE)[i])    # a small bell for a hat
    ring(h, 'halo', h.world[:3, :3] @ np.array((0, -6, 4.4)) + h.world[:3, 3], 5.6, 5.6, .8, sun, 12, (3, 4), (-82, 0, 0))
    for s, n, el, wr in ((-1, 'r', (-14.4, .5, -1), (-15.2, 7.4, -8)), (1, 'l', (14.6, .2, -2), (14.2, 3.6, -10.5))):
        a, L = aim(c, f'arm_{n}', (8 * s, -8, 0), el); a.box(-2, -1, -2.1, 4, L + 1.6, 4.2, SMOOTH).box(-2.5, L - 2.4, -2.6, 5, 3, 5.2, PLATE)
        f, L = aim(a, f'fore_{n}', el, wr, unrolled(a, el, wr)); f.box(-1.6, -.5, -1.7, 3.2, L, 3.4, sun).box(-2.2, 1.6, -2.3, 4.4, L - 3.4, 4.6, STONE).box(-2.5, L - 2.2, -2.6, 5, 1.6, 5.2, GOLD)
        g = f.part(f'hand_{n}', (0, L - .6, 0)).box(-1.9, 0, -1.9, 3.8, 3.4, 3.8, SMOOTH)
        q, L = aim(g, f'mallet_{n}', (wr[0], wr[1] + 2.2, wr[2] + 1.5), (wr[0] + .6 * s, wr[1] - 9.5, wr[2] - 7), (1, 0, 0))
        q.box(-.7, -2.4, -.7, 1.4, L + 2.4, 1.4, WOOD)
        k = q.part(f'log_{n}', (0, L, 0)); k.box(-2.4, -2.4, -4.4, 4.8, 4.8, 8.8, WOOD).box(-2.7, -2.7, -3.4, 5.4, 5.4, 1.3, GOLD).box(-2.7, -2.7, 2.1, 5.4, 5.4, 1.3, GOLD).box(-1.7, -1.7, -4.7, 3.4, 3.4, 9.4, ember)
    m.build()


# ==== the Knight ==================================================================================================
def knight():
    m = Model('light_knight', (320, 192))
    r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l, L = aim(r, f'leg_{n}', (3.6 * s, 3, 0), (4.4 * s, 12.6, -1.2)); l.box(-2.5, -1, -2.6, 5, L + 1, 5.2, STONE)
        k, L = aim(l, f'shin_{n}', (4.4 * s, 12.6, -1.2), (4.6 * s, 21.4, .6))
        k.box(-1.9, 0, -2, 3.8, L, 4, sun).box(-2.6, 2, -2.8, 5.2, L - 2, 5.4, PLATE).box(-2.9, -2, -3.4, 5.8, 3.6, 5.4, STONE).box(-1, -2.6, -4, 2, 4.2, 1.2, GOLD).box(-2.8, L - .2, -4.6, 5.6, 2.8, 7.4, STONE)
    hips = r.part('hips', (0, 3, 0)).box(-5.6, -3, -3.6, 11.2, 4.4, 7.2, STONE).box(-6.1, -3.6, -4.1, 12.2, 1.6, 8.2, GOLD)
    for i, (x, z, a) in enumerate(((-4.2, -3.8, 180), (0, -4.2, 180), (4.2, -3.8, 180), (-6, 0, -90), (6, 0, 90), (-4, 3.8, 0), (0, 4, 0), (4, 3.8, 0))):
        o = (math.sin(math.radians(a)), math.cos(math.radians(a)))
        slab(hips, f'skirt{i}', (x, 1.4, z), (x + o[0] * 1.6, 8.6 + (i == 1) * 2, z + o[1] * 1.6), 4, 1, PLATE if i != 1 else crest, (-o[0], 0, -o[1]))
    t = r.part('torso', (0, .4, 0), (5, 0, 0))
    t.box(-5, -14, -3.4, 10, 14, 6.8, sun).box(-5.4, -5.6, -3.9, 10.8, 2.6, 7.8, STONE).box(-5.2, -2.6, -3.8, 10.4, 2.4, 7.6, STONE)
    t.box(-7.4, -14.6, -4.6, 14.8, 8.4, 9.2, STONE).box(-5.6, -13.6, -5.5, 11.2, 7, 1.4, PLATE).box(-2.4, -12.6, -6.1, 4.8, 4.8, .9, crest).box(-6.4, -15.8, -4, 12.8, 1.8, 8, PLATE)
    for i in range(5): slab(t, f'cape{i}', (-5.4 + i * 2.7, -13.5, 5.2), (-6.6 + i * 3.3, 15.5 + (i * 2 % 3) * 1.4, 10.4), 3.5, .7, hem, (0, 0, 1))
    for s, n in ((-1, 'r'), (1, 'l')):
        p = t.part(f'pad_{n}', (9 * s, -13.6, 0), (0, 0, 14 * s))
        p.box(-4, -2.8, -5, 8, 5, 10, PLATE).box(-3.4, -4.2, -4.2, 6.8, 1.6, 8.4, STONE).box(-4.3, 1.6, -5.3, 8.6, 1.3, 10.6, GOLD)
        p.part(f'spike_{n}', (2 * s, -4, 0), (0, 0, 24 * s)).box(-.9, -4.4, -.9, 1.8, 4.6, 1.8, STONE).box(-.5, -5.8, -.5, 1, 1.5, 1, ember)
    h = t.part('head', (0, -15.6, -1.2), (-3, 0, 0))
    h.box(-2.9, -7.2, -2.9, 5.8, 7.4, 5.8, sun).box(-3.5, -8.4, -3.4, 7, 2.6, 7, STONE).box(-3.6, -6, -3.9, 7.2, 3, 1.2, mask(((1, 3, 5, .2),))).box(-3.3, -2.6, -4.1, 6.6, 3, 1.4, STONE).box(-.6, -8.8, -4.5, 1.2, 9, 1.2, GOLD)
    for x in (-3.7, 2.7): h.box(x, -6, -2.8, 1, 6.2, 6, PLATE)
    h.box(-3, -6, 2.6, 6, 6.2, 1, PLATE)
    for i in range(5): h.part(f'plume{i}', (0, -8.2, -2.6 + i * 1.7), (-16 - i * 13, 0, 0)).box(-.7, -4.8 + abs(i - 1) * .5, -.7, 1.4, 5 - abs(i - 1) * .5, 1.4, sun)
    el, wr = (-12.8, .2, 1.2), (-13, 8.2, -3.4)
    a, L = aim(t, 'arm_r', (-9.4, -11, .4), el); a.box(-2.2, 0, -2.3, 4.4, L + 1, 4.6, STONE)
    f, L = aim(a, 'fore_r', el, wr); f.box(-1.8, -.5, -1.9, 3.6, L, 3.8, sun).box(-2.6, 1, -2.7, 5.2, L - 1.6, 5.4, PLATE).box(-2.9, -1.6, -3, 5.8, 2.4, 6, STONE)
    g = f.part('hand_r', (0, L - .4, 0)).box(-2.1, 0, -2.1, 4.2, 3, 4.2, STONE); claws(g.part('palm_r', (0, 2.8, -.5)), 'r', 3, 1.25, 3.2, STONE, PLATE, -26, 3)
    el, wr = (12.6, -1.2, -1.4), (9.2, 2.2, -9.0)
    a, L = aim(t, 'arm_l', (9.4, -11, .4), el); a.box(-2.2, 0, -2.3, 4.4, L + 1, 4.6, STONE)
    f, L = aim(a, 'fore_l', el, wr, unrolled(a, el, wr)); f.box(-1.8, -.5, -1.9, 3.6, L, 3.8, sun).box(-2.6, 1, -2.7, 5.2, L - 1.6, 5.4, PLATE).box(-2.9, -1.6, -3, 5.8, 2.4, 6, STONE)
    g = f.part('hand_l', (0, L, 0)).box(-1.9, -.5, -1.9, 3.8, 2.6, 3.8, STONE)
    s, L = aim(g, 'shield', (5.6, -12.5, -11.6), (5.6, 20, -12.6), (-.16, 0, 1))
    s.box(-5.2, 0, -.9, 10.4, L, 1.8, mirror).box(-5.6, -1.2, -1.2, 11.2, 1.6, 2.4, GOLD).box(-5.6, L - .4, -1.2, 11.2, 1.6, 2.4, GOLD).box(-3.4, L / 2 - 5.6, -1.9, 6.8, 6.8, 1.2, crest)
    for q, n in ((-1, 'r'), (1, 'l')):
        w = s.part(f'wing_{n}', (5.1 * q, 0, 0), (0, -24 * q, 0))
        x = 0 if q > 0 else -4.6
        w.box(x, 1.6, -.8, 4.6, L - 3.2, 1.6, mirror).box(x + (4.2 if q > 0 else -.8), .8, -1.1, 1.2, L - 1.6, 2.2, GOLD).box(x, .6, -1.05, 4.6, 1.2, 2.1, GOLD).box(x, L - 2, -1.05, 4.6, 1.2, 2.1, GOLD)
    for i, (x, y) in enumerate(((-4.6, 1.2), (4.6, 1.2), (-4.6, L - 1.4), (4.6, L - 1.4))): s.box(x - 1.3, y - 1.3, -1.7, 2.6, 2.6, 1, STONE)
    sp = s.part('ray', (0, -1, 0)); sp.box(-1, -4, -.6, 2, 4, 1.2, GOLD)
    for q, n in ((-1, 'r'), (1, 'l')): sp.part(f'ray_{n}', (2.6 * q, .2, 0), (0, 0, 28 * q)).box(-.7, -3.4, -.5, 1.4, 3.4, 1, GOLD)
    m.build()


# ==== the Moth Deer ===============================================================================================
FUR = stuff((190, 146, 106), (240, 202, 158), 411, .05)
FLUFF = stuff((232, 210, 180), (255, 246, 228), 421, .10)
SOCK = stuff((92, 62, 58), (132, 94, 84), 431)
SOFT = (255, 222, 150)


def back(px):
    """Fur with pale spots that glow a little in the dusk."""
    rgb, glow = FUR(px)[0], Z3(len(px.p))
    m = noise(np.floor(px.p) + .5, .9, 441) > .76
    rgb[m] = np.array(SOFT) * .8; glow[m] = np.array(SOFT) * .3
    return rgb, None, glow


def wing(px):
    """A moth's wing: cut out of a flat piece, two eyes of light on it. u goes from the root to the tip."""
    f = px.local[:, 2] / px.box.s[2] if px.box.s[2] > px.box.s[0] else px.fu
    g = (px.local[:, 1] - px.box.o[1]) / px.box.s[1]
    qf, qg = np.floor(f * 28) / 28, np.floor(g * 26) / 26
    t = noise(px.p, .5, 451) * .5 + .5 * np.sin(qf * 16 + qg * 5) ** 2
    rgb = ramp(t, (150, 120, 112), (208, 180, 158), (240, 224, 202))
    a = np.full(len(px.p), 255.)
    a[(qg < .30 - .30 * qf) | (qg > .62 + .42 * np.sin(qf * 2.9 + .25)) | (qf > .97 - .25 * np.abs(qg - .35))] = 0
    glow = Z3(len(px.p))
    for cf, cg, R in ((.68, .36, .15), (.42, .72, .10)):
        d = np.hypot(qf - cf, qg - cg)
        rgb[d < R] = (92, 64, 78)
        m = d < R * .62
        rgb[m] = np.array(SOFT) * .5; glow[m] = np.array(SOFT) * .5
    edge = (qg > .55 + .42 * np.sin(qf * 2.9 + .25)) | (qf > .9 - .25 * np.abs(qg - .35))
    rgb[edge] *= .62
    return rgb, a, glow


def plume(px):
    rgb = ramp(cells(px, 461, .5), (214, 176, 116), (255, 226, 160))
    return rgb * .75, None, rgb * .25


def deer_head(px):
    rgb, glow = FUR(px)[0], Z3(len(px.p))
    if px.face in ('west', 'east'):                                # 9 pixels long, 8 high; the front is at the right end of the west side
        i = np.floor((px.local[:, 2] - px.box.o[2]) * 2); j = np.floor(px.v * 2)
        m = (i < 4) & (j > 2) & (j < 7); rgb[m] = (34, 24, 32)
        m = (i == 1) & (j == 3); rgb[m] = (150, 130, 100); glow[m] = (105, 110, 110)
        m = (i == 3) & (j == 6); rgb[m] = (110, 80, 60)
    if px.face == 'north':                                          # the eyes reach round the corners: big, dark and frightened
        i, j = np.floor(px.u * 2), np.floor(px.v * 2); e = np.minimum(i, np.floor(px.w * 2 - .01) - i)
        m = (e < 2) & (j > 2) & (j < 7); rgb[m] = (34, 24, 32)
        m = (e == 1) & (j == 3); rgb[m] = (150, 130, 100); glow[m] = (105, 110, 110)
    return rgb, None, glow


def moth_deer():
    m = Model('light_moth_deer', (192, 128))
    b = m.root.part('body', (0, 7, 3))
    b.box(-2.5, -2.6, -8, 5, 5.2, 11, back).box(-2.9, -3.0, 1, 5.8, 5.6, 5, back).box(-2.3, -2.5, 5.8, 4.6, 4.6, 1.2, back).box(-2, -3.6, -6, 4, 1.1, 10.6, back).box(-2.1, 2.1, -6.6, 4.2, 1, 9, FLUFF)
    c = b.part('chest', (0, 0, -7), (-4, 0, 0)).box(-2.9, -3.2, -4.6, 5.8, 6.6, 5.6, back).box(-2.2, -2.4, -5.6, 4.4, 6.4, 1.4, FLUFF)
    nk, L = aim(c, 'neck', (0, 4.6, -10.4), (0, -1.6, -13.2)); nk.box(-2.1, -1, -2.3, 4.2, L + 1.2, 4.6, FUR)
    n2, L2 = aim(nk, 'neck_b', (0, -1.6, -13.2), (0, -7.8, -14.6)); n2.box(-1.6, -.4, -1.8, 3.2, L2 + .6, 3.6, FUR)
    for ring_, (k, y0, R, l, N) in enumerate(((nk, .6, 2.5, 4.6, 12), (nk, 3.4, 2.1, 4.0, 11), (n2, .4, 1.9, 3.2, 10))):     # the fluffy collar of a moth
        for i in range(N):
            a = 2 * math.pi * (i + .5 * ring_) / N; x, z = math.sin(a), math.cos(a)
            A = k.world @ np.array((R * x * .9, y0 + 1.6, R * z, 1)); B = k.world @ np.array((R * x * 1.75, y0 + 1.6 - l, R * z * 1.75, 1)); O = k.world[:3, :3] @ np.array((x, 0, z))
            slab(k, f'ruff{ring_}_{i}', A[:3], B[:3], 1.7, 1.3, FLUFF, O)
    hd, _ = aim(n2, 'head', (0, -8.6, -14.4), (0, 1.4, -14.0)); hd = hd.part('skull', (0, 0, 0), (10, 0, 7))
    hd.box(-2.3, -2.9, -3.2, 4.6, 4.5, 5, deer_head).box(-1.5, -1.3, -5.2, 3, 2.7, 2.4, FUR).box(-1.15, -.7, -7, 2.3, 2, 2.4, FUR).box(-.8, -.9, -7.4, 1.6, 1, .8, SOCK).box(-1.2, 1.1, -6.4, 2.4, .6, 4, FLUFF).box(-1.6, -3.3, -2.2, 3.2, .7, 3.4, FLUFF)
    for s, n in ((-1, 'r'), (1, 'l')):
        e = hd.part(f'ear_{n}', (2.1 * s, -2.0, .9), (-14, 0, 66 * s)).box(-.9, -4.4, -.35, 1.8, 4.6, .7, FUR).box(-.5, -3.8, -.55, 1, 3.4, .3, FLUFF)
        # feathers of a moth where a deer has antlers
        A = hd.world[:3, :3] @ np.array((.9 * s, -2.4, -1)) + hd.world[:3, 3]
        pts = [A, A + (2.0 * s, -4.2, -.6), A + (5.0 * s, -8.0, .4), A + (8.2 * s, -9.6, 2.6)]
        par = hd
        for i in range(3):
            q, L = aim(par, f'horn_{n}{i}', pts[i], pts[i + 1]); q.box(-.4, 0, -.4, .8, L + .2, .8, SOCK)
            for j in range(3):
                for k in (-1, 1):
                    if i == 0 and j == 0: continue
                    l = (3.0, 3.6, 2.6)[i] - j * .25
                    q.part(f'barb_{n}{i}{j}{"a" if k < 0 else "b"}', (0, L * (j + .5) / 3, 0), (0, 0, -52 * k)).box(0 if k > 0 else -l, -.3, -.3, l, .6, .6, plume)
            par = q
        P = [(2.2 * s, 8, -8.6), (2.4 * s, 15, -7.4), (2.3 * s, 22.4, -8.2)]
        if s > 0: P = [P[0], (2.4, 14.4, -10.4), (2.3, 20.6, -7.4)]                # one foot lifted
        a, L = aim(c, f'arm_{n}', P[0], P[1]); a.box(-1.1, -1.5, -1.4, 2.2, L + 1.6, 2.8, FUR)
        f, L = aim(a, f'fore_{n}', P[1], P[2]); f.box(-.7, 0, -.7, 1.4, L, 1.4, SOCK).box(-.9, L - .4, -1.2, 1.8, 1.9, 2.1, SOCK)
        P = [(2.4 * s, 7, 7.4), (2.8 * s, 14, 5.6), (2.6 * s, 17.4, 9.6), (2.6 * s, 22.4, 8.6)]
        a, L = aim(b, f'leg_{n}', P[0], P[1]); a.box(-1.3, -1.8, -2, 2.6, L + 2, 4, back)
        f, L = aim(a, f'shin_{n}', P[1], P[2]); f.box(-.8, -.4, -.9, 1.6, L + .8, 1.8, FUR)
        g, L = aim(f, f'hock_{n}', P[2], P[3]); g.box(-.7, -.3, -.7, 1.4, L + .3, 1.4, SOCK).box(-.9, L - .4, -1.2, 1.8, 1.9, 2.1, SOCK)
        w = b.part(f'wing_{n}', (3.3 * s, -3.0, -6.5), (4, 5 * s, -6 * s)).box(0, -4, 0, 0, 16, 18, wing)
        b.part(f'under_{n}', (3.1 * s, -1.0, -5), (-22, 4 * s, -5 * s)).box(0, -3, 0, 0, 12, 12, wing)
    b.part('tail', (0, -2, 6.4), (-40, 0, 0)).box(-1.2, -1, -1, 2.4, 4.6, 2.2, FLUFF)
    m.build()


# ==== the Lamp Cat ================================================================================================
def coat(px):
    """Ginger and cream, in soft stripes."""
    p = px.p
    t = .5 + .5 * np.sin(np.floor(p[:, 2] * 1.0) * .95 + 2.2 * noise(p, .25, 471))
    rgb = np.where((t > .68)[:, None], ramp(cells(px, 472), (178, 104, 62), (206, 128, 78)), ramp(cells(px, 473), (224, 164, 110), (246, 194, 140))) + speck(px, 474, 6)
    belly = np.clip((p[:, 1] - 21) / 2, 0, 1)[:, None]
    rgb = rgb * (1 - belly) + np.array((246, 226, 200)) * belly
    rgb[px.edge < .5] *= 1.06
    return (rgb,)


CREAMY = stuff((232, 212, 188), (252, 240, 222), 481)
SHADE = stuff((92, 62, 108), (134, 94, 146), 491, .16)


def dozing(px):
    rgb, glow = coat(px)[0], Z3(len(px.p))
    if px.face == 'north':                                         # 16 x 12 pixels
        dots(rgb, glow, px, [(6, 0), (6, 1), (7, 0), (8, 0), (9, 1), (9, 0), (7, 2), (8, 2)], (178, 104, 62), (0, 0, 0))
        for s in (2, 10): dots(rgb, glow, px, [(s, 6), (s + 1, 7), (s + 2, 7), (s + 3, 6)], (70, 40, 40), (0, 0, 0))     # shut, and quite content
        dots(rgb, glow, px, [(1, 8), (2, 8), (13, 8), (14, 8)], (238, 150, 130), (0, 0, 0))
    return rgb, None, glow


def lit_(px): return lum(ramp(1 - px.fv, (255, 190, 96), (255, 236, 180)), .6)


def lamp_cat():
    m = Model('light_lamp_cat', (192, 112))
    b = m.root.part('body', (0, 24, 1))
    b.box(-5, -8, -6, 10, 7.6, 13, coat).box(-5.7, -6.8, -5, 11.4, 6.8, 11, coat).box(-4, -8.7, -4.6, 8, 1, 10, coat).box(-4.4, -7, 6.6, 8.8, 6.8, 1.2, coat).box(-4.6, -5.4, -7, 9.2, 5.2, 1.6, CREAMY)
    for s, n in ((-1, 'r'), (1, 'l')):
        b.part(f'paw_{n}', (2.3 * s, -1.9, -6.6), (0, 8 * s, 0)).box(-1.5, -.9, -2.6, 3, 2.7, 4, CREAMY)
        b.part(f'haunch_{n}', (5.2 * s, -3.6, 3.4), (-8, 0, 0)).box(-1.5, -2.8, -3, 3, 6, 6.4, coat)
    h = b.part('head', (0, -7.4, -5.8), (9, -8, 7))
    h.box(-4, -4.4, -4, 8, 6.2, 6, dozing).box(-4.5, -2.4, -3.2, 9, 3.8, 4.4, coat).box(-1.7, -.7, -4.7, 3.4, 1.9, 1.2, CREAMY).box(-.5, -1, -5, 1, .7, .8, stuff((196, 108, 108), (216, 128, 124), 501))
    for s, n in ((-1, 'r'), (1, 'l')):
        e = h.part(f'ear_{n}', (2.6 * s, -4.1, -1.2), (0, 0, 10 * s)).box(-1.4, -1.5, -.6, 2.8, 1.8, 1.4, coat).box(-.9, -2.7, -.5, 1.8, 1.4, 1.2, coat).box(-.4, -3.5, -.4, .8, 1, 1, coat).box(-.7, -1.5, -.8, 1.4, 1.5, .3, stuff((214, 140, 126), (232, 160, 142), 511))
        for i in range(2): h.part(f'whisker_{n}{i}', (1.9 * s, .1 + i * .6, -4.4), (0, 16 * s, (-6 + i * 16) * s)).box(0 if s > 0 else -4, 0, 0, 4, .25, .25, CREAMY)
    # the tail goes up and bends over like the neck of a desk lamp
    P = [(0, 20, 8.6), (0, 14.5, 12), (0, 7, 12.6), (0, 1, 9.6), (0, -.8, 4.4)]
    q = b
    for i in range(4):
        q, L = aim(q, f'tail{i}', P[i], P[i + 1], (0, 1, .5) if i > 2 else (0, 0, 1)); q.box(-1.25 + i * .12, -.5, -1.25 + i * .12, 2.5 - i * .24, L + .6, 2.5 - i * .24, coat)
    k = q.part('shade', (0, 0, 0)); M = np.linalg.inv(q.world)
    k.pivot = (M @ np.array((0, -.6, 3.6, 1)))[:3]; R = M[:3, :3]
    k.rot = [math.atan2(R[2, 1], R[2, 2]), -math.asin(max(-1, min(1, R[2, 0]))), math.atan2(R[1, 0], R[0, 0])]
    k.world = q.world @ np.block([[R, k.pivot[:, None]], [np.zeros((1, 3)), np.ones((1, 1))]])
    k = k.part('lamp', (0, 0, 0), (-7, 0, 0))
    drum(k, 'top', -.9, 1, 4, GOLD)
    for i, d in enumerate((6, 8.4, 10.8, 13)): drum(k, f'cloth{i}_', i * 1.35, 1.45, d, SHADE)
    drum(k, 'rim', 5.3, .7, 13.6, GOLD); drum(k, 'glow', 5.75, .35, 11.6, lit_); k.box(-1.3, 5.6, -1.3, 2.6, 2.4, 2.6, lit_)
    for i in range(12):
        a = math.radians(i * 30 + 15); k.part(f'tassel{i}', (6.3 * math.sin(a), 5.9, 6.3 * math.cos(a)), (0, i * 30 + 15, 0)).box(-.35, 0, -.35, .7, 1.5 + i % 2 * .5, .7, GOLD)
    m.build()


if __name__ == '__main__':
    for n in sys.argv[1:] or ('lamplighter', 'hound', 'bellringer', 'knight', 'moth_deer', 'lamp_cat'): globals()[n]()
