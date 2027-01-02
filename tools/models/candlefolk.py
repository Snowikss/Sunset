"""Act 1: the people of the Light's village. They are candles: wax for skin and hair, a small flame on the crown that tells
what they feel. The lady with the mirror, the old man with the horn, the boy with his goose.
Run: python3 tools/models/candlefolk.py [lady elder boy]."""
import sys, math
import numpy as np
from kit import Model, noise, ramp, _hash
from mobs import Z3, speck
from workers import aim, slab, cells, stuff, tile, dots, octagon, buckle, limb, palm, holds
from radiants import drum, ring, by, lum


# ---- materials: everything a warm evening has --------------------------------------------------------------------
def wax(lo, hi, seed, glow=.07):
    """Lit from inside: brighter where it is thin, at the edges."""
    def mat(px):
        t = .35 * cells(px, seed) + .65 * noise(px.p, .28, seed + 1)
        rgb = ramp(t, lo, hi) + speck(px, seed + 2, 4)
        rgb[px.edge < .5] *= 1.06
        return rgb * (1 - glow), None, rgb * glow
    return mat


SKIN = wax((226, 170, 128), (250, 212, 170), 711)
OLD = wax((208, 158, 120), (236, 196, 154), 721)
HONEY = wax((214, 138, 52), (248, 190, 96), 731, .12)
IVORY = wax((214, 196, 164), (250, 238, 212), 741, .08)
AMBER = wax((176, 84, 34), (226, 132, 60), 751, .12)
LINEN = stuff((196, 176, 146), (232, 216, 188), 761, .06)
RUST = stuff((136, 58, 38), (184, 88, 56), 771, .12)
WINE = stuff((92, 34, 40), (132, 54, 54), 781, .12)
OCHRE = stuff((172, 118, 44), (214, 158, 74), 791, .10)
MOSS = stuff((74, 82, 48), (112, 120, 72), 801, .10)
TEAL = stuff((40, 96, 98), (66, 136, 130), 811, .10)
LEATHER = stuff((84, 50, 32), (128, 82, 52), 821, 0, 1.25)
WOOD = stuff((112, 72, 42), (168, 116, 70), 831, .10)
GOLD = stuff((176, 122, 46), (236, 186, 92), 841, 0, 1.28)
DARK = stuff((52, 32, 26), (82, 54, 42), 851)
DOWN = stuff((214, 210, 202), (250, 248, 240), 861, 0, 1.05)
BEAK = stuff((214, 112, 34), (244, 152, 60), 871)
STRAW = stuff((178, 132, 62), (226, 182, 104), 881, .12)


def fire(y, tall):
    """One gradient over the whole flame: a dim red root, a white heart, a golden tip. y: where it stands."""
    def mat(px):
        k = np.clip((y - px.p[:, 1]) / tall + .07 * (cells(px, 891, .5) - .5), 0, 1)
        return lum(ramp(k, (214, 84, 34), (255, 170, 60), (255, 236, 168), (255, 250, 226), (255, 226, 130), (255, 182, 70)), .78)
    return mat


def trimmed(base, colour, rows, pattern=0):
    """Cloth with a woven band above the hem; pattern: little diamonds in it."""
    def mat(px):
        rgb = base(px)[0]
        if px.face in ('up', 'down'): return (rgb,)
        d = px.h - px.v
        band = (d > rows[0]) & (d < rows[1]); rgb[band] = np.array(colour) * (.92 + .12 * cells(px, 901, .5)[band])[:, None]
        if pattern: m = band & (np.floor(px.p[:, 0] * 2 + px.p[:, 2] * 2).astype(int) % 4 == np.floor(px.v * 2).astype(int) % 4); rgb[m] = pattern
        return (rgb,)
    return mat


COAT = trimmed(RUST, (226, 176, 88), (.5, 2.0), (132, 52, 40))
UNDER = trimmed(LINEN, (196, 110, 64), (.5, 1.0))
CAPE = trimmed(MOSS, (206, 160, 78), (.5, 1.5), (92, 92, 52))


def knit(px):
    """A jersey somebody has knitted for him: rows of stitches, a band of suns."""
    rgb = OCHRE(px)[0]
    if px.face not in ('up', 'down'):
        rgb *= np.where((np.floor(px.u * 2) + np.floor(px.v * 2)) % 2 == 0, 1.05, .93)[:, None]
        if px.h > 4:
            band = (px.v > 2.5) & (px.v < 5); rgb[band] = (238, 220, 184)
            x, y = np.floor(px.u * 2).astype(int) % 6, np.floor((px.v - 2.5) * 2).astype(int)
            sunny = band & (((x == 2) & (y > 0) & (y < 4)) | ((y == 2) & (x > 0) & (x < 4))); rgb[sunny] = (196, 84, 44)
    return (rgb,)


def mirror(px):
    """Polished silver: the evening sky in it, and a streak of light."""
    x, y = (px.p[:, 0], px.p[:, 1])
    k = np.clip((px.fv), 0, 1)
    rgb = ramp(k, (126, 168, 190), (232, 208, 168), (246, 178, 96))
    d = (px.u - px.v * .8 + 40) % 7
    rgb[d < 1.2] = (255, 250, 232); rgb[(d > 1.8) & (d < 2.3)] = (252, 234, 200)
    return rgb * .62, None, rgb * .38


def prism(px):
    rgb = ramp(cells(px, 911, .5), (150, 214, 220), (255, 236, 196))
    return rgb * .6, None, rgb * .4


def hollow(px): return tile((34, 20, 14), len(px.p)), None, Z3(len(px.p))


N0 = (0, 0, 0)
LINE, IRIS, WHITE, BLUSH = (92, 50, 36), (120, 62, 30), (255, 248, 232), (238, 136, 104)


def lady_face(px):
    rgb, _, glow = SKIN(px)
    if px.face == 'north':                                        # 12 x 14
        for s in (2, 7):
            dots(rgb, glow, px, [(s + 1, 6), (s + (0 if s < 5 else 2), 6)], LINE, N0)                      # lashes
            dots(rgb, glow, px, [(s, 7), (s + 2, 7), (s + 2, 8), (s, 8)], WHITE, N0)
            dots(rgb, glow, px, [(s + 1, 7), (s + 1, 8)], IRIS, N0)
            dots(rgb, glow, px, [(s, 4), (s + 1, 3), (s + 2, 4)], (176, 104, 60), N0)
        dots(rgb, glow, px, [(1, 7), (10, 7)], LINE, N0)
        dots(rgb, glow, px, [(1, 9), (2, 9), (9, 9), (10, 9)], BLUSH, N0)
        dots(rgb, glow, px, [(5, 11), (6, 11)], (190, 74, 62), N0); dots(rgb, glow, px, [(4, 10), (7, 10)], (206, 110, 84), N0)
    return rgb, None, glow


def elder_face(px):
    rgb, _, glow = OLD(px)
    if px.face == 'north':                                        # 15 x 14; his eyes are shut, he lives by his ears
        for s in (2, 9):
            dots(rgb, glow, px, [(s, 7), (s, 6), (s + 1, 8), (s + 2, 8), (s + 3, 7)], LINE, N0)
            dots(rgb, glow, px, [(s + 1, 10), (s + 2, 10)], (190, 130, 100), N0)
        dots(rgb, glow, px, [(1, 10), (13, 10), (1, 11), (13, 11)], (226, 132, 100), N0)
        dots(rgb, glow, px, [(5, 2), (6, 2), (8, 2), (9, 2), (5, 4), (9, 4)], (188, 134, 100), N0)
    return rgb, None, glow


def boy_face(px):
    rgb, _, glow = SKIN(px)
    if px.face == 'north':                                        # 13 x 12
        for s in (2, 8):
            dots(rgb, glow, px, [(s + a, b) for a in range(3) for b in (5, 6, 7)], WHITE, N0)
            dots(rgb, glow, px, [(s + a, b) for a in (0, 1) for b in (6, 7)] if s > 5 else [(s + a, b) for a in (1, 2) for b in (6, 7)], (64, 92, 78), N0)
            dots(rgb, glow, px, [(s + a, 4) for a in range(3)], LINE, N0)
            dots(rgb, glow, px, [(s + 1, 2), (s + (0 if s > 5 else 2), 2)], (188, 112, 52), N0)
        dots(rgb, glow, px, [(1, 8), (2, 9), (1, 9), (11, 8), (10, 9), (11, 9)], BLUSH, N0)
        dots(rgb, glow, px, [(5, 9), (6, 10), (7, 9)], (150, 66, 52), N0); dots(rgb, glow, px, [(6, 9)], WHITE, N0)
        dots(rgb, glow, px, [(4, 8), (8, 8), (3, 9)], (214, 150, 104), N0)
    return rgb, None, glow


# ---- shared pieces -----------------------------------------------------------------------------------------------
def flame(parent, at, k=1.0):
    """The wick and what burns on it. Parts: flame (the whole), flame_mid, flame_tip."""
    w = parent.part('wick', at); y = w.world[1, 3] - .5 * k; fi = fire(y, 6.6 * k)
    f = w.box(-.3, -1.2 * k, -.3, .6, 1.4 * k, .6, DARK).part('flame', (0, -.9 * k, 0))
    def lick(p, w, lo, hi): p.box(-w * k / 2, -hi * k, -w * k / 2, w * k, (hi - lo) * k, w * k, fi)
    for q in (f, f.part('flame_in', (0, 0, 0), (0, 45, 0))): lick(q, 1.5, -.3, .6); lick(q, 2.1, .5, 1.6); lick(q, 1.8, 1.5, 2.3)
    g = f.part('flame_mid', (0, -2.2 * k, 0), (0, 22, 0)); lick(g, 1.45, 0, .9); lick(g, 1.1, .8, 1.7)
    h = g.part('flame_tip', (0, -1.6 * k, 0), (0, 25, 0)); lick(h, .75, 0, 1.0); lick(h, .4, .9, 2.0)


def drip(parent, name, at, L, w, mat, rot=(0, 0, 0)):
    """A run of wax: thin above, a heavy drop at its end."""
    p = parent.part(name, at, rot).box(-w * .38, 0, -w * .38, w * .76, L, w * .76, mat)
    p.box(-w / 2, L - w * .9, -w / 2, w, w * 1.1, w, mat)
    return p


def skirt(parent, top, low, r0, r1, n, mat, w, t=.7, flat=.84, gap=0, name='pleat', steps=(0, .7, .25, 1.0)):
    for i in range(n):
        a = 2 * math.pi * (i + .5) / n; x, z = math.sin(a), math.cos(a)
        if gap and z < 0 and abs(x) < gap: continue
        slab(parent, f'{name}{i}', (x * r0, top, z * r0 * flat), (x * r1, low + steps[i % 4], z * r1 * flat), w, t, mat, (x, 0, z))


def shoe(leg, L, s, mat, sole=LEATHER, k=1.0):
    leg.part(f'foot_{"r" if s < 0 else "l"}', (0, L, 0)).box(-1.4 * k, -1.2 * k, -2.9 * k, 2.8 * k, 1.9 * k, 4.4 * k, mat).box(-1.5 * k, .5 * k, -3.1 * k, 3 * k, .5 * k, 4.7 * k, sole)


# ==== the lady with the mirror ====================================================================================
def lady():
    m = Model('candle_lady', (192, 160)); r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l, L = aim(r, f'leg_{n}', (1.5 * s, 4, 0), (1.6 * s, 23, 0)); l.box(-1, 0, -1, 2, L, 2, LINEN); shoe(l, L, s, RUST)
    hips = r.part('hips', (0, 1, 0))
    hips.box(-2.6, -.5, -2, 5.2, 18, 4, UNDER)
    skirt(hips, 0, 21.2, 2.5, 5.3, 16, UNDER, 2.25, .6)
    skirt(hips, -.4, 18.2, 2.9, 6.5, 16, COAT, 2.75, .8, .86, .42, 'coat', (0, 0, 0, 0))
    t = r.part('torso', (0, 1, 0), (1, 0, 0))
    t.box(-2.5, -8.5, -1.7, 5, 9, 3.4, RUST).box(-3.1, -10.2, -1.9, 6.2, 5.2, 3.8, RUST).box(-1.3, -9.8, -2.15, 2.6, 9.6, .5, LINEN)
    for i in range(4): t.box(-.35, -8.6 + i * 2.1, -2.5, .7, .7, .5, GOLD)
    t.box(-3, -1.1, -2.3, 6, 1.6, 4.6, WINE).box(-1.1, -1.4, -2.8, 2.2, 2.2, .7, GOLD)
    # a shawl of gold cloth, prisms hang from its corners
    sh = t.part('shawl', (0, -10, 0))
    for i, (x0, z0, x1, z1, y1, w) in enumerate(((-2.6, -1.6, -4.7, -2.6, 4.2, 3.4), (2.6, -1.6, 4.7, -2.6, 4.2, 3.4), (-3.2, 0, -5.6, 0, 3.6, 3.4), (3.2, 0, 5.6, 0, 3.6, 3.4), (-2.4, 1.6, -3.6, 3.1, 5.2, 3.6), (2.4, 1.6, 3.6, 3.1, 5.2, 3.6), (0, 1.8, 0, 3.5, 6.6, 3.8))):
        q, L = aim(sh, f'fold{i}', (x0, -11 + 1.4, z0), (x1, -9 + y1 - .6, z1), (x1, 0, z1 + .01)); q.box(-w / 2, 0, -.45, w, L, .8, trimmed(OCHRE, (246, 214, 140), (.4, 1.1)))
        if i in (0, 1, 4, 5, 6): d = q.part(f'glass{i}', (0, L, 0)); d.box(-.1, 0, -.1, .2, 1.2, .2, GOLD); d.part(f'gem{i}', (0, 1.7, 0), (0, 45, 45)).box(-.65, -.65, -.4, 1.3, 1.3, .8, prism)
    t.box(-2.3, -11.1, -1.7, 4.6, 1.5, 3.4, OCHRE).box(-.8, -10.4, -2.7, 1.6, 1.6, .8, GOLD).box(-.4, -10, -3, .8, .8, .5, AMBER)
    n_ = t.part('neck', (0, -10.4, 0)).box(-.9, -2.8, -.9, 1.8, 3.2, 1.8, SKIN)
    h = n_.part('head', (0, -2.4, -.2))
    h.box(-3, -7, -2.8, 6, 7, 5.6, lady_face).box(-.4, -3.3, -3.2, .8, 1.3, .5, SKIN).box(-2.1, 0, -2.3, 4.2, .5, 3.8, SKIN)
    # wax for hair: poured back, wound up into a tower, runs down at the temples
    h.box(-3.35, -7.7, -2.4, 6.7, 3.2, 5.7, HONEY).box(-3.2, -5, 1.2, 6.4, 4.4, 2, HONEY)
    for i, (x, L, z) in enumerate(((-2.7, 1.6, -3), (-1.5, 1.0, -3.1), (-.3, 1.4, -3.15), (.9, .8, -3.1), (2.5, 1.9, -3))): drip(h, f'fringe{i}', (x, -7.3, z), L, 1.15, HONEY)
    for s in (-1, 1):
        drip(h, f'lock_{"r" if s < 0 else "l"}', (3.3 * s, -5.6, -1.9), 7.4, 1.2, HONEY, (-4, 0, -3 * s)); drip(h, f'lock2_{"r" if s < 0 else "l"}', (3.35 * s, -5.2, -.3), 5, 1.1, HONEY, (0, 0, -3 * s))
        h.part(f'ring_{"r" if s < 0 else "l"}', (3.1 * s, -2.2, -.8)).box(-.25, 0, -.25, .5, 1.6, .5, GOLD).part(f'drop_{"r" if s < 0 else "l"}', (0, 2, 0), (0, 45, 45)).box(-.5, -.5, -.3, 1, 1, .6, prism)
    for i in range(5): drip(h, f'back{i}', (-2.5 + i * 1.25, -4, 3), (6.5, 9, 11.5, 8.4, 6.8)[i], 1.5, (HONEY, AMBER)[i % 2], (3, 0, 0))
    top = h.part('tower', (0, -7.3, .6), (-9, 0, 0)); y = 0
    for i, (w, hh) in enumerate(((5.6, 1.9), (4.8, 1.8), (3.9, 1.7), (3, 1.6))): drum(top.part(f'coil{i}', (0, 0, 0), (3 * (-1) ** i, 15 * i, 4 * (-1) ** i)), f'coil{i}_', y - hh, hh + .2, w, (HONEY, AMBER)[i % 2] if i < 3 else HONEY); y -= hh
    for i, (a, L) in enumerate(((20, 2.6), (140, 3.4), (250, 2.2))): drip(top, f'run{i}', (1.9 * math.sin(math.radians(a)), y + 1.6, 1.9 * math.cos(math.radians(a))), L, .9, IVORY)
    top.part('pin', (0, -3, 0), (0, 0, 62)).box(-.25, -5.4, -.25, .5, 10.8, .5, GOLD).box(-.6, -6.2, -.6, 1.2, 1.2, 1.2, GOLD)
    flame(top, (0, y, 0), 1.0)
    # the right hand leans on the pole with the mirror, the left one shades her eyes when she looks out
    P = (-6.7, -3.6, -7.6); GR = dict(curl=(-36, -104), thumb=(52, 30), spread=0)
    for n, el, wr, pt, fc, kw in (('r', (-5.6, -2.0, .8), holds(P, (.1, 0, -1), (1, 0, .1)), (.1, 0, -1), (1, 0, .1), GR), ('l', (5.0, -.6, .9), (4.7, 5.6, -3.0), (-.12, 1, -.25), (-1, -.1, .35), {})):
        s = -1 if n == 'r' else 1; a, L, f, K = limb(t, n, (3.3 * s, -8.4, 0), el, wr); a.box(-1.35, -.8, -1.35, 2.7, L + 1, 2.7, RUST)
        f.box(-1.2, -.5, -1.2, 2.4, K - 1.2, 2.4, RUST).box(-1.6, K - 2.9, -1.6, 3.2, 2.2, 3.2, trimmed(RUST, (226, 176, 88), (.4, 1.1))).box(-.75, K - 1.2, -.65, 1.5, 1.3, 1.3, SKIN)
        palm(f, n, wr, pt, fc, SKIN, **kw)
    p = by(m, 'hand_r'); q, _ = aim(p, 'pole', P, (P[0], 20, P[2]), (0, 0, 1))
    q.box(-.5, -15, -.5, 1, 42, 1, WOOD).box(-.8, 25.6, -.8, 1.6, 1.8, 1.6, GOLD).box(-.8, -2.6, -.8, 1.6, .7, 1.6, GOLD).box(-.8, 2.4, -.8, 1.6, .7, 1.6, GOLD)
    d = q.part('glass', (0, -19.4, 0), (0, 0, 0))
    for i, (w, hh) in enumerate(((9.2, 3.8), (8.5, 6.5), (6.5, 8.5), (3.8, 9.2))): d.box(-w / 2, -hh / 2, -.35 - .02 * i, w, hh, .5, mirror)
    for i in range(12):
        a = i * 30; e = d.part(f'rim{i}', (0, 0, 0), (0, 0, a)).box(-1.4, -5.3, -.7, 2.8, 1.2, 1.3, GOLD)
        e.box(-.5, -7.6 if i % 2 else -6.5, -.35, 1, 2.6, .6, GOLD)
    for s in (-1, 1): e = d.part(f'chain_{"r" if s < 0 else "l"}', (3.4 * s, 4.2, 0)).box(-.12, 0, -.12, .24, 2.6, .24, GOLD); e.part(f'bead_{"r" if s < 0 else "l"}', (0, 3.2, 0), (0, 45, 45)).box(-.7, -.7, -.4, 1.4, 1.4, .8, prism)
    m.build()


# ==== the old man with the horn ===================================================================================
def elder():
    m = Model('candle_elder', (192, 144)); r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l, L = aim(r, f'leg_{n}', (2.3 * s, 12, .4), (2.6 * s, 22.6, 0)); l.box(-1.6, 0, -1.6, 3.2, L, 3.2, DARK); shoe(l, L, s, LEATHER, DARK, 1.15)
    hips = r.part('hips', (0, 11, .5)); hips.box(-4, -1, -3, 8, 8.6, 6, WINE)
    skirt(hips, 11.6, 19.6, 4.1, 6.2, 16, WINE, 2.6, .8, .86)
    t = r.part('torso', (0, 11, .5), (13, 0, 0))
    t.box(-4.6, -9, -3.3, 9.2, 10, 7, OCHRE).box(-4.9, -1, -3.7, 9.8, 2, 7.6, LEATHER).box(-1.3, -1.3, -4.3, 2.6, 2.6, .8, GOLD)
    for x in (-3.3, 2.1): t.box(x, -.2, -4.6, 2.2, 2.6, 1.4, LEATHER)
    # his cape, and a hump under it
    t.box(-3.8, -9.6, 2.2, 7.6, 7, 3.2, CAPE)
    cp = t.part('cape', (0, -9.2, .4))
    for i in range(13):
        a = math.radians(-118 + i * 236 / 12); x, z = math.sin(a), math.cos(a); d = .6 * (i % 2)
        q, L = aim(cp, f'cape{i}', (x * 4.2, 2.1, .9 + z * 3.6), (x * 7.0, 11.4 + d, 2.3 + z * 6.2), (x, 0, z)); q.box(-1.55, 0, -.45, 3.1, L, .9, CAPE)
        q.part(f'cape_hem{i}', (0, L - .2, 0), (6, 0, 0)).box(-1.6, 0, -.4, 3.2, 3.6, .8, CAPE)
    for i in range(10):
        a = math.radians(i * 36 + 18); t.part(f'fur{i}', (4.3 * math.sin(a), -9.3, .2 + 3.7 * math.cos(a)), (0, i * 36 + 18, 0)).box(-1.5, -1.2, -1, 3, 2.4, 2, IVORY)
    n_ = t.part('neck', (0, -9.2, -1.6), (-7, 0, 0)).box(-1.3, -1.6, -1.3, 2.6, 2.4, 2.6, OLD)
    h = n_.part('head', (0, -1.2, -.8), (-4, 0, 4))
    h.box(-3.75, -7, -3.4, 7.5, 7, 6.8, elder_face).part('nose', (0, -2.9, -3.3), (-10, 0, 0)).box(-1.1, -1.2, -1.6, 2.2, 2.3, 1.9, OLD)
    # burnt low: a wide brim of wax that has run over, a stump of a wick
    lid = h.part('lid', (0, -6.6, 0)); drum(lid, 'lid_', -1.5, 1.9, 9.0, IVORY); drum(lid, 'lid2_', -2.3, 1, 7.4, IVORY); drum(lid, 'pool_', -2.36, .3, 5.2, HONEY)
    for i in range(15):
        a = i * 24 + 7; L = (1.6, 3.6, 2.4, 5.0, 2.0)[i % 5]; x, z = math.sin(math.radians(a)), math.cos(math.radians(a))
        if z < -.45: L = min(L, 1.5 if abs(x) < .6 else 2.6)
        drip(lid, f'run{i}', (4.15 * x, -.6, 4.0 * z), L, 1.35, IVORY)
    flame(lid, (0, -2.2, 0), .8)
    for s, n in ((-1, 'r'), (1, 'l')):
        h.part(f'brow_{n}', (2.1 * s, -5.0, -3.5), (-8, 0, 12 * s)).box(-1.6, -.5, -.7, 3.2, 1, 1, IVORY).box(-.5 + 1.4 * s, .2, -.7, 1, 1.3, .8, IVORY)
        h.part(f'whisker_{n}', (.3 * s, -1.5, -3.9), (-6, 0, -20 * s)).box(-.1 if s > 0 else -3.5, -.7, -.5, 3.6, 1.5, 1.1, IVORY)
    b = h.part('beard', (0, -1.6, -3.2), (-6, 0, 0))
    for i, (x, L, w) in enumerate(((-3, 5.6, 1.8), (-1.6, 8.6, 1.9), (0, 11.2, 2.1), (1.6, 9.2, 1.9), (3, 6.2, 1.8))): drip(b, f'beard{i}', (x, .2, -.1 * abs(x)), L, w, IVORY, (-3, 0, -1.5 * x))
    b.box(-3.6, -.4, -.8, 7.2, 3.6, 1.7, IVORY); b.part('bead', (0, 8, -1), (0, 0, 0)).box(-1.25, -.5, -.4, 2.5, 1, 2.2, GOLD)
    # the horn: grows out of a brass ear piece, curls back and opens like a flower over his shoulder
    hr = h.part('horn', (3.7, -3.4, .2), (0, 0, 0)); hr.box(-.3, -1.5, -1.5, 1, 3, 3, LEATHER)
    path = [((0.3, 0, 0), 1.3), ((2.6, .9, .1), 1.5), ((4.8, -.2, -.2), 1.9), ((5.9, -2.9, -1.0), 2.5), ((6.3, -5.7, -2.6), 3.5), ((6.4, -7.6, -4.6), 5.0)]
    O = hr.world[:3, 3]; M = hr.world[:3, :3]
    for i in range(5):
        A, B = (M @ np.array(path[j][0]) + O for j in (i, i + 1)); q, L = aim(hr, f'tube{i}', A, B, (0, .3, 1)); w = (path[i][1] + path[i + 1][1]) / 2; q.box(-w / 2, -.25, -w / 2, w, L + .5, w, GOLD)
        if i == 4: bell = q.part('bell', (0, L, 0))
    for i in range(8): bell.part(f'petal{i}', (0, -.3, 0), (0, i * 45, 0)).part(f'petal{i}a', (0, 0, 2.2), (34, 0, 0)).box(-1.75, 0, -.4, 3.5, 3.4, .7, GOLD)
    bell.box(-2, -.1, -2, 4, .3, 4, hollow)
    h.part('strap', (0, -7, 0)).box(-4, .4, -.5, .5, 6.4, 1, LEATHER).box(3.4, .4, -.5, .5, 3, 1, LEATHER)
    P = (-6.2, 10.4, -8.0)
    for n, el, wr, pt, fc, kw in (('r', (-6.6, 9.0, .6), holds(P, (.05, .25, -1), (0, 1, .25), 1.7, 1.5, .65), (.05, .25, -1), (0, 1, .25), dict(curl=(-40, -90), thumb=(30, 0))), ('l', (6.9, 9.4, .6), (4.6, 11.0, -5.2), (-1, .12, -.3), (-.3, 0, 1), dict(curl=(-16, -22)))):
        s = -1 if n == 'r' else 1; a, L, f, K = limb(t, n, (4.9 * s, 3.2, -1), el, wr); a.box(-1.7, -1, -1.7, 3.4, L + 1.4, 3.4, OCHRE)
        f.box(-1.5, -.6, -1.5, 3, K - .6, 3, OCHRE).box(-1.85, K - 2.0, -1.85, 3.7, 1.7, 3.7, IVORY)
        palm(f, n, wr, pt, fc, OLD, w=2.5, L=1.7, t=1.5, fw=.56, fl=2.3, **kw)
    c, _ = aim(by(m, 'hand_r'), 'cane', (P[0], P[1] - .2, P[2]), (P[0], 23.6, P[2] - .6), (0, 0, 1))
    c.box(-.55, 0, -.55, 1.1, 14, 1.1, WOOD).box(-.8, 12.8, -.8, 1.6, 1.3, 1.6, GOLD); ck = c.part('crook', (0, .2, 0), (0, 0, 0)).box(-2.3, -.6, -.65, 4.2, 1.3, 1.3, WOOD).box(-3.2, -.3, -.65, 1.3, 2.0, 1.3, WOOD)
    bl = c.part('bell_string', (0, 2, -.7)).box(-.1, 0, -.1, .2, 1.4, .2, LEATHER); bl.box(-.7, 1.2, -.7, 1.4, 1.5, 1.4, GOLD).box(-.9, 2.5, -.9, 1.8, .4, 1.8, GOLD)
    m.build()


# ==== the boy and his goose =======================================================================================
def boy():
    m = Model('candle_boy', (160, 128)); r = m.root
    for s, n in ((-1, 'r'), (1, 'l')):
        l, L = aim(r, f'leg_{n}', (1.5 * s, 15, 0), (1.7 * s, 23, 0)); l.box(-1.45, -.5, -1.5, 2.9, 4.6, 3, WINE).box(-.95, 3.4, -.95, 1.9, L - 3.4, 1.9, LINEN).box(-1.1, 4.8, -1.1, 2.2, .8, 2.2, TEAL); shoe(l, L, s, LEATHER, DARK, .95)
        if s < 0: l.box(-.9, 1.4, -1.75, 1.8, 1.8, .4, OCHRE)
    hips = r.part('hips', (0, 15, 0)); hips.box(-2.9, -1, -1.9, 5.8, 2.4, 3.8, WINE)
    t = r.part('torso', (0, 15, 0), (2, 0, 0))
    t.box(-3.3, -7.8, -2.3, 6.6, 8.2, 4.6, knit).box(-3.55, -.9, -2.5, 7.1, 1.5, 5, AMBER)
    sc = t.part('scarf', (0, -7.4, 0)); sc.box(-3, -1.3, -2.7, 6, 1.9, 5.4, TEAL).box(-2.6, .2, -3, 5.2, 1.2, 5.6, TEAL)
    for i, (x, L) in enumerate(((1.4, 5.2), (2.7, 3.8))):
        e = sc.part(f'end{i}', (x, .8, 2.7), (14, 0, -8 - 6 * i)).box(-.95, 0, -.3, 1.9, L, .7, trimmed(TEAL, (240, 222, 180), (.5, 1.2)))
        for j in range(3): e.box(-.85 + j * .65, L, -.2, .4, .8, .5, LINEN)
    n_ = t.part('neck', (0, -7.8, 0)).box(-.9, -1.4, -.9, 1.8, 1.6, 1.8, SKIN)
    h = n_.part('head', (0, -1, -.1), (0, 0, 3))
    h.box(-3.25, -6, -3, 6.5, 6, 6, boy_face).box(-.4, -2.4, -3.35, .8, .7, .5, SKIN)
    for s in (-1, 1): h.box(3.1 if s > 0 else -3.8, -3.6, -.8, .7, 1.7, 1.5, SKIN)
    h.box(-3.5, -6.9, -2.8, 7, 2.2, 6.1, HONEY).box(-3.4, -5, 1.6, 6.8, 3.4, 1.7, HONEY); drum(h, 'cap_', -7.9, 1.6, 6.2, HONEY)
    for i, (x, z, a, c, L) in enumerate(((-2.6, -2.9, 0, 10, 1.7), (-1.2, -3.1, 0, -8, 1.1), (.4, -3.15, 0, 6, 1.9), (1.8, -3.05, 0, -12, 1.2), (2.9, -2.6, 0, -6, 2.2), (-3.4, -1.6, 0, 8, 2.6), (3.5, -.9, 0, -8, 2.4), (-3.5, .6, 0, 8, 3.1))): drip(h, f'fringe{i}', (x, -6.6, z), L, 1.35, HONEY, (0, a, c))
    for i in range(5): drip(h, f'back{i}', (-2.6 + i * 1.3, -3.4, 3), (3.4, 2.4, 3.9, 2.8, 3.2)[i], 1.4, HONEY)
    for i, (x, z, a, c) in enumerate(((-2, 1, 20, -38), (2.1, .6, 10, 40), (.4, 2.4, 42, 8), (-.9, -1.4, -22, -20))): h.part(f'tuft{i}', (x, -7.2, z), (-a, 0, c)).box(-.7, -2.2, -.7, 1.4, 2.6, 1.4, HONEY)          # it stands up, he has not combed it
    flame(h.part('tower', (0, -7.8, 0)), (0, 0, 0), 1.15)
    sa = t.part('bag', (-3.3, -.6, .6), (0, 0, 4)).box(-1.3, 0, -1.9, 1.9, 3.8, 3.8, LEATHER).box(-1.6, -.3, -2.1, 2.3, 1.8, 4.2, LEATHER).box(-1.9, 1, -.5, .5, 1.1, 1, GOLD)
    for i, a in enumerate((-16, 4, 22)): sa.part(f'ear{i}', (-.4, .1, -.9 + i * .9), (a, 0, -8)).box(-.15, -3.2, -.15, .3, 3.3, .3, STRAW).box(-.4, -4.6, -.4, .8, 1.9, .8, STRAW)
    slab(t, 'strap', (-3.1, 14.5, -2.6), (2.9, 7.3, -2.5), .9, .5, LEATHER, (0, 0, -1))
    P = (-5.1, 11.2, -5.6)
    for n, el, wr, pt, fc, kw in (('r', (-4.5, 11.6, .7), holds(P, (.1, 0, -1), (1, 0, .1), 1.1, 1.1, .4), (.1, 0, -1), (1, 0, .1), dict(curl=(-36, -104), thumb=(52, 30), spread=0)), ('l', (4.5, 12.2, .5), (4.7, 16.0, -.9), (0, 1, -.15), (-1, 0, .15), {})):
        s = -1 if n == 'r' else 1; a, L, f, K = limb(t, n, (3.5 * s, 7.9, 0), el, wr); a.box(-1.25, -.9, -1.35, 2.5, L + 1.2, 2.7, knit)
        f.box(-1.15, -.5, -1.2, 2.3, K - .2, 2.4, knit).box(-1.35, K - 1.3, -1.4, 2.7, 1.1, 2.8, AMBER)
        palm(f, n, wr, pt, fc, SKIN, w=1.7, L=1.1, t=1.1, fw=.4, fl=1.6, **kw)
    c, _ = aim(by(m, 'hand_r'), 'crook', P, (P[0], 23, P[2]), (0, 0, 1)); c.box(-.4, -12, -.4, .8, 24.6, .8, WOOD)
    for i, (x, y, a, L) in enumerate(((0, -11.8, 20, 2), (.7, -13.6, 70, 2), (2.5, -14.3, 120, 2), (4.2, -13.4, 175, 2))): c.part(f'bend{i}', (x, y, 0), (0, 0, a)).box(-.4, -L, -.4, .8, L + .3, .8, WOOD)
    c.box(-.55, -9, -.55, 1.1, 1.6, 1.1, TEAL).part('ribbon', (0, -8, .4), (10, 0, 12)).box(-.45, 0, -.1, .9, 3.6, .25, TEAL)
    # the goose: an own root, she goes where she likes
    g = r.part('goose', (9.5, 24, -2), (0, 14, 0)); b = g.part('goose_body', (0, -5.4, 0))
    b.box(-2.4, -2.1, -3.6, 4.8, 4.4, 7, DOWN).box(-2, -1.6, -4.3, 4, 3.4, 8.4, DOWN).box(-1.7, 2, -2.8, 3.4, .6, 5, DOWN)
    b.part('goose_tail', (0, -1, 3.8), (26, 0, 0)).box(-1.5, -.6, 0, 3, 1.3, 2.4, DOWN).box(-.9, -.4, 2, 1.8, .9, 1.1, DOWN)
    for s, n in ((-1, 'r'), (1, 'l')):
        w = b.part(f'wing_{n}', (2.3 * s, -1.6, -2.4), (0, 0, -6 * s)); w.box(-.1 if s > 0 else -.7, 0, 0, .8, 3, 4.6, DOWN).box(0 if s > 0 else -.6, .5, 4.2, .6, 1.8, 2.2, IVORY)
        k = g.part(f'paw_{n}', (1.1 * s, -2.9, .3)).box(-.3, 0, -.3, .6, 2.6, .6, BEAK); k.part(f'web_{n}', (0, 2.5, 0)).box(-.95, 0, -1.9, 1.9, .4, 2.4, BEAK)
    k = b.part('goose_neck', (0, -1.2, -3.4), (-12, 0, 0)).box(-1.05, -4.4, -1.05, 2.1, 5.2, 2.1, DOWN); k2 = k.part('goose_neck2', (0, -4.2, 0), (16, 0, 0)).box(-.9, -4.2, -.9, 1.8, 4.6, 1.8, DOWN)
    k.box(-1.3, -1.6, -1.3, 2.6, .9, 2.6, TEAL).part('goose_bell', (0, -.7, -1.5)).box(-.55, 0, -.45, 1.1, 1.1, .9, GOLD)
    def gh(px):
        rgb, glow = DOWN(px)[0], Z3(len(px.p))
        if px.face in ('west', 'east'): dots(rgb, glow, px, [(2, 1), (3, 1), (2, 2), (3, 2)], (36, 26, 24), N0); dots(rgb, glow, px, [(2, 1)], WHITE, N0)
        return rgb, None, glow
    hd = k2.part('goose_head', (0, -4, 0), (-4, 0, 0)).box(-1.25, -2, -1.6, 2.5, 2.4, 3, gh)
    hd.box(-.8, -1.1, -3.9, 1.6, .8, 2.5, BEAK).part('goose_jaw', (0, -.3, -1.5)).box(-.7, 0, -2.1, 1.4, .5, 2.2, BEAK); hd.box(-.6, -1.7, -2.1, 1.2, .8, .9, BEAK)
    m.build()


if __name__ == '__main__':
    for n in sys.argv[1:] or ('lady', 'elder', 'boy'): globals()[n]()
