"""Ordinary animals of this world. In the light: woolback, stout, strider. In the Darkness: palehorn, burrower.
All share the same joints (body, neck, head, jaw, ear_r/l, leg_*, tail), see FaunaModel. Run: python3 tools/models/fauna.py [names]"""
import sys
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from lights import strip


def fur(a, b, c, seed, scale=(1.6, .35, 1.6), belly=None):
    """Short hair that lies along the body; the belly may be paler."""
    def mat(px):
        rgb = ramp(noise(px.p * scale, 1, seed) * .6 + noise(px.p, .35, seed + 1) * .4, a, b, c) + speck(px, seed + 2, 9)
        if belly is not None:
            k = np.clip((px.p[:, 1] - 12) / 7, 0, .75)[:, None] * (1 if px.face != 'down' else 0)
            rgb = rgb * (1 - k) + np.array(belly, float) * k
        return (rgb,)
    return mat


def hoofed(base, y0, dark=(34, 28, 28)):
    """Legs: the hair of the body above, bare and dark towards the ground."""
    def mat(px):
        rgb = base(px)[0]
        k = np.clip((px.p[:, 1] - y0) / 3, 0, .9)[:, None]
        return (rgb * (1 - k) + np.array(dark, float) * k,)
    return mat


def eyed(base, color, at, r=1.0, shine=(255, 236, 190), glow=0.0):
    """A head with an eye on each side (and seen a little from the front). at = z, y in the part."""
    def mat(px):
        rgb = base(px)[0]
        g = Z3(len(px.p))
        if px.face in ('east', 'west'):
            z, y = px.local[:, 2], px.local[:, 1]
            d = np.hypot(z - at[0], y - at[1])
            rgb[d < r + .45] *= .45
            rgb[d < r] = color
            hi = np.hypot(z - at[0] + .3, y - at[1] + .35) < .38
            rgb[hi] = shine
            if glow:
                g[d < r] = np.array(color, float) * glow
                g[hi] = shine
        return rgb, None, g
    return mat


def fringe(base, start=.3, seed=900):
    def mat(px):
        rgb = base(px)[0]
        a = np.full(len(px.p), 255.)
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.5, seed)
        if px.box.part.name.endswith('_tip'): a[px.fv > start + .7 * col] = 0
        return rgb, a
    return mat


def horny(a, b, seed=910, ring=1.4):
    def mat(px):
        rgb = ramp(noise(px.p, .8, seed), a, b) + speck(px, seed, 8)
        rgb[np.abs(np.sin((px.u + px.v) * ring)) < .25] *= .72
        return (rgb,)
    return mat


def legs(b, mat, foot, places, w, h, top=0, knee=None):
    """places: name -> x, z. The foot reaches the ground at y = 24."""
    for n, (x, y, z) in places.items():
        l = b.part(f'leg_{n}', (x, y, z))
        l.box(-w / 2, top, -w / 2, w, h - top, w, mat)
        if knee: l.box(-w / 2 - .25, h * .5, -w / 2 - .4, w + .5, 1.75, w + .6, mat)
        l.box(-w / 2 - .25, h - 1.5, -w / 2 - .75, w + .5, 1.5, w + 1, foot)


# ==== In the light ================================================================================================
def wool(px):
    """Thick curls the colour of cold ash, with a spark still caught here and there."""
    p = px.p
    curl = noise(p, .55, 921) * .5 + noise(p, 1.3, 922) * .5
    rgb = ramp(curl, (112, 100, 92), (178, 166, 150), (222, 212, 194), (240, 232, 214)) + speck(px, 923, 8)
    ring = np.abs(noise(p, .75, 924) - .5) < .035
    rgb[ring] *= .74
    glow = Z3(len(p))
    s = noise(np.floor(p * 2), 7.13, 925) > .965
    rgb[s] = (255, 178, 92)
    glow[s] = (190, 100, 36)
    return rgb, None, glow


SOOTY = fur((38, 32, 34), (64, 54, 54), (92, 80, 76), 930)


def woolback():
    m = Model('woolback', (128, 64))
    b = m.root.part('body', (0, 12, 0))
    b.box(-5, -5, -8, 10, 9, 16, wool).box(-6, -4, -6.5, 12, 7, 13, wool).box(-4.5, -6.5, -6.5, 9, 2, 12, wool).box(-4, -3.5, -9.25, 8, 6.5, 2, wool).box(-4, -3.5, 7.25, 8, 6.5, 2, wool)
    legs(b, SOOTY, horny((26, 22, 22), (50, 44, 42)), {'fr': (-3, 3, -5), 'fl': (3, 3, -5), 'br': (-3, 3, 5), 'bl': (3, 3, 5)}, 2, 9)
    n = b.part('neck', (0, -3, -8), (0, 0, 0)).box(-3, -3.5, -2.5, 6, 6, 4, wool)
    h = n.part('head', (0, -1.5, -2))
    f = eyed(SOOTY, (222, 150, 62), (-2.2, -1.6), .8)
    h.box(-2, -3.5, -5, 4, 4.5, 5.5, f).box(-1.5, -2, -7, 3, 3, 2.5, SOOTY).box(-2.5, -5, -3.5, 5, 2.25, 4.5, wool)
    h.part('jaw', (0, 1, -2)).box(-1.25, 0, -4.5, 2.5, 1, 4.5, SOOTY)
    H = horny((150, 104, 58), (214, 170, 104))
    for s, k in ((-1, 'r'), (1, 'l')):
        a = h.part(f'curl_{k}', (2.3 * s, -4, -1)).box(-.75 + .4 * s, -1, -1, 1.5, 2, 4, H)
        a.box(-.75 + .9 * s, -.5, 2, 1.5, 4, 1.75, H).box(-.75 + 1.2 * s, 2.5, -1, 1.5, 1.75, 3.5, H).box(-.6 + 1.5 * s, 1, -1.5, 1.2, 2, 1.25, H)
        h.part(f'ear_{k}', (2 * s, -2.8, .3), (0, 0, -62 * s)).box(-.5, 0, -.9, .75, 3.5, 1.75, SOOTY)
    b.part('tail', (0, -2, 9), (14, 0, 0)).box(-1.25, 0, -.75, 2.5, 4, 1.75, wool)
    m.build()


RUST = fur((70, 40, 28), (122, 74, 46), (170, 112, 70), 940, belly=(196, 166, 126))
MANE = fur((38, 26, 24), (70, 46, 36), (108, 74, 52), 945, (2, .2, 2))


def shield(px):
    """Bare thick skin on the back, cracked like the bed of a dry river."""
    rgb = ramp(noise(px.p, .4, 951) * .6 + noise(px.p, 1.2, 952) * .4, (72, 56, 50), (112, 90, 78), (150, 126, 106)) + speck(px, 953, 8)
    rgb[np.abs(noise(px.p, .45, 954) - .5) < .03] *= .5
    rgb[px.edge < .5] *= 1.18
    return (rgb,)


def stout():
    m = Model('stout', (160, 64))
    b = m.root.part('body', (0, 10, 0))
    b.box(-6.5, -6, -10, 13, 12, 20, RUST).box(-7.5, -4, -8, 15, 9, 9, RUST).box(-7, -4, 1, 14, 9, 8, RUST)
    for i, (z, w, d) in enumerate(((-9.5, 12, 6.5), (-3, 13, 6.5), (3.5, 11, 6))): b.box(-w / 2, -7.5 - (i == 1) * .75, z, w, 2.5, d, shield)
    for i in range(6): strip(b, f'ruff{i}', (0, -7.6 - (i in (2, 3)) * .6, -8.4 + i * 3.1), 180 * (i % 2), 3, 1, 2, fringe(MANE), 180)
    legs(b, hoofed(RUST, 19), horny((40, 34, 32), (84, 74, 66)), {'fr': (-4.5, 5, -6.5), 'fl': (4.5, 5, -6.5), 'br': (-4.5, 5, 6.5), 'bl': (4.5, 5, 6.5)}, 4, 9)
    n = b.part('neck', (0, -1, -9.5), (6, 0, 0)).box(-5, -4.5, -4, 10, 9.5, 6, RUST)
    h = n.part('head', (0, 0, -3.5), (4, 0, 0))
    h.box(-4, -4, -6, 8, 7.5, 7, eyed(RUST, (46, 26, 20), (-3.4, -1.6), .95)).box(-4.5, -5, -4.5, 9, 2, 5, shield)
    snout = fur((112, 74, 66), (158, 112, 98), (196, 150, 130), 956)

    def nose(px):
        rgb = snout(px)[0]
        if px.face == 'north': rgb[np.hypot(np.abs(px.local[:, 0]) - 1.4, px.local[:, 1] - .4) < .75] = (44, 24, 24)
        return (rgb,)
    h.box(-3, -1.5, -9, 6, 4.5, 3.5, nose)
    h.part('jaw', (0, 3, -4)).box(-2.5, 0, -4.5, 5, 1.5, 6, snout)
    for s, k in ((-1, 'r'), (1, 'l')):
        h.part(f'tusk_{k}', (3.4 * s, 1.8, -7.4), (24, 0, 24 * s)).box(-.6, -3.25, -.6, 1.2, 3.5, 1.2, horny((190, 172, 138), (236, 222, 190)))
        h.part(f'ear_{k}', (4 * s, -3.6, -1), (0, -16 * s, -58 * s)).box(-1.25, 0, -.5, 2.5, 4.5, .9, RUST)
    t = b.part('tail', (0, -4, 10), (12, 0, 0)).box(-.75, 0, -.5, 1.5, 6, 1.25, RUST)
    t.box(-1.25, 5.5, -1, 2.5, 3, 2.25, MANE)
    m.build()


DUSKY = fur((52, 50, 62), (88, 86, 98), (128, 124, 130), 960, (2, .6, 1))
GILT = fur((150, 86, 34), (212, 140, 58), (246, 194, 104), 965, (2, .6, 1))
SHANK = fur((150, 98, 52), (190, 132, 74), (222, 166, 102), 968)


def plume(px):
    rgb = np.where((px.fv < .3)[:, None], GILT(px)[0], DUSKY(px)[0])
    a = np.full(len(px.p), 255.)
    a[np.hypot((px.fu - .5) * 2, (px.fv - .42) * 1.7) > 1] = 0
    spot = np.hypot((px.fu - .5) * px.w, (px.fv - .22) * px.h) < .6
    rgb[spot] = (60, 40, 48)
    return rgb, a


def strider():
    m = Model("strider", (96, 48))
    b = m.root.part('body', (0, 12, 0), (-8, 0, 0))
    b.box(-3.5, -4, -4.5, 7, 7, 9, DUSKY).box(-3, -4.75, -3, 6, 1, 6, DUSKY).box(-2.75, -2, -5.5, 5.5, 4.5, 1.5, GILT).box(-2.5, 2.75, -3, 5, 1, 5.5, DUSKY)
    for s, k in ((-1, 'r'), (1, 'l')):
        w = b.part(f'wing_{k}', (3.5 * s, -2.8, -2.5), (0, 0, -6 * s))
        w.box(0 if s > 0 else -1, 0, -.5, 1, 4.5, 7, DUSKY).box(0 if s > 0 else -.75, 3.5, 3, .75, 1.75, 4.5, GILT)
        l = b.part(f'leg_f{k}', (1.9 * s, 2.8, .5), (8, 0, 0)).box(-1.25, -1, -1.25, 2.5, 3.5, 2.5, DUSKY).box(-.5, 2, -.5, 1, 7.25, 1, SHANK)
        l.box(-1.5, 8.6, -2.6, 1, .75, 2.75, SHANK).box(.5, 8.6, -2.6, 1, .75, 2.75, SHANK).box(-.5, 8.6, .2, 1, .75, 1.5, SHANK)
    n = b.part('neck', (0, -2.5, -3.5), (16, 0, 0)).box(-1.25, -6.5, -1.25, 2.5, 7.5, 2.5, GILT)
    h = n.part('head', (0, -6, 0), (-8, 0, 0))
    h.box(-1.75, -3.25, -2.5, 3.5, 3.5, 4, eyed(DUSKY, (30, 20, 22), (-.9, -1.7), .7))
    h.box(-.75, -1.9, -5, 1.5, 1.1, 2.75, SHANK)
    h.part('jaw', (0, -.8, -2.3)).box(-.6, 0, -2.2, 1.2, .6, 2.4, SHANK)
    for i in range(3): h.part(f'crest{i}', (0, -3, .2 + i * .9), (-26 - i * 20, 0, (i - 1) * 9)).box(-.75, -4 + i * .5, 0, 1.5, 4, 0, plume)
    t = b.part('tail', (0, -2.5, 4.2), (-38, 0, 0))
    for i in range(5): t.part(f'fan{i}', (0, 0, 0), (abs(i - 2) * -7, 0, (i - 2) * 24)).box(-1.5, -7, 0, 3, 7.5, 0, plume)
    m.build()


# ==== In the Darkness =============================================================================================
PALE = fur((58, 66, 84), (104, 116, 136), (158, 170, 186), 970, belly=(188, 196, 206))


def frost(px):
    """Pale hair; cold spots on the flanks that answer one another in the dark."""
    rgb = PALE(px)[0]
    glow = Z3(len(px.p))
    if px.face in ('east', 'west') and px.box.part.name == 'body':
        z, y = px.p[:, 2], px.p[:, 1]
        for i in range(9):
            cz, cy = -7 + i * 1.8, -.4 + 1.5 * np.sin(i * 1.9)
            d = np.hypot(z - cz, y - cy - 1)
            rgb[d < .85] = (150, 226, 240)
            glow[d < .85] = (70, 170, 196)
            glow[(d >= .85) & (d < 1.3)] = (14, 46, 58)
    return rgb, None, glow


def blade(px):
    k = 1 - px.fv
    rgb = ramp(k * .7 + .3 * noise(px.p * (2, .3, 2), 1, 975), (96, 108, 128), (170, 192, 206), (214, 244, 248))
    return rgb, None, np.array((60, 150, 176.)) * (k ** 2)[:, None]


def palehorn():
    m = Model('palehorn', (128, 64))
    b = m.root.part('body', (0, 0, 0))
    b.box(-3, -3.5, -8, 6, 7.5, 7, frost).box(-2.5, -3, -2, 5, 6, 6, frost).box(-3, -3.75, 3, 6, 7, 6, frost).box(-1.5, -5, -7.5, 3, 2, 5, frost)
    legs(b, hoofed(PALE, 14, (30, 32, 44)), horny((20, 22, 30), (44, 48, 60)), {'fr': (-2, 3, -6), 'fl': (2, 3, -6), 'br': (-2, 3, 6.5), 'bl': (2, 3, 6.5)}, 1.75, 21, 0, True)
    n = b.part('neck', (0, -2, -7), (26, 0, 0)).box(-1.5, -10, -1.75, 3, 11.5, 3.5, PALE)
    for i in range(4): strip(n, f'mane{i}', (0, -9 + i * 2.6, 1.6), 180, 2.5, 3, 3, fringe(PALE), 14)
    h = n.part('head', (0, -9.5, 0), (-14, 0, 0))
    h.box(-1.75, -3, -3, 3.5, 4, 4.5, eyed(PALE, (150, 232, 246), (-1.2, -1.2), .75, (240, 255, 255), .8)).box(-1.25, -1.75, -6.5, 2.5, 2.5, 4, PALE)
    h.part('jaw', (0, .7, -2.5)).box(-1, 0, -3.5, 2, .75, 4, PALE)
    for s, k in ((-1, 'r'), (1, 'l')):
        a = h.part(f'horn_{k}', (1.1 * s, -2.6, .3), (-24, 0, 17 * s)).box(-.5, -7, -1.25, 1, 7.5, 2.5, blade)
        a.part(f'horn_{k}2', (0, -6.6, 0), (30, 0, -10 * s)).box(-.4, -7, -.9, .8, 7.5, 1.8, blade)
        h.part(f'ear_{k}', (1.6 * s, -2.2, 1), (0, 0, 68 * s)).box(-.75, -3.75, -.35, 1.5, 4, .7, PALE)
    b.part('tail', (0, -2.5, 8.8), (22, 0, 0)).box(-.75, 0, -.5, 1.5, 4.5, 1, PALE).box(-1, 4, -.75, 2, 2.5, 1.5, blade)
    m.build()


PITCH = fur((18, 16, 22), (40, 36, 46), (70, 62, 74), 980, (1.8, .3, 1.8))


def slate(px):
    rgb = ramp(noise(px.p, .5, 985) * .6 + noise(px.p, 1.4, 986) * .4, (34, 34, 46), (66, 66, 82), (106, 104, 118)) + speck(px, 987, 8)
    if px.face != 'up': rgb[px.fv > .8 if px.face != 'down' else px.edge < .5] *= 1.35
    glow = Z3(len(px.p))
    vein = np.abs(noise(px.p, .5, 988) - .5) < .016
    rgb[vein] = (150, 110, 190)
    glow[vein] = (70, 40, 104)
    return rgb, None, glow


def pink(px):
    rgb = ramp(noise(px.p, .7, 991), (150, 92, 104), (206, 142, 150), (236, 184, 184)) + speck(px, 992, 7)
    return rgb, None, rgb * .12


def burrower():
    m = Model('burrower', (128, 64))
    b = m.root.part('body', (0, 16, 0))
    b.box(-5.5, -5, -8, 11, 9, 17, PITCH).box(-6.25, -3, -6, 12.5, 6.5, 13, PITCH)
    for i, (z, w) in enumerate(((-7.5, 10), (-3.5, 12), (.5, 12), (4.5, 10))): b.part(f'plate{i}', (0, -5, z), (9, 0, 0)).box(-w / 2, -1.5, 0, w, 2.5, 5, slate)
    for f, z in (('f', -5), ('b', 5.5)):
        for s, k in ((-1, 'r'), (1, 'l')):
            l = b.part(f'leg_{f}{k}', (4.5 * s, 3, z), (0, (-22 if f == 'f' else 14) * s, 0)).box(-1.75, -1, -1.75, 3.5, 6, 3.5, PITCH)
            if f == 'f':
                l.box(-2.25, 3.5, -3, 4.5, 1.5, 4, pink)
                for i in range(3): l.box(-2.1 + i * 1.55, 3.9, -5.75, 1.1, 1.1, 3, horny((168, 158, 146), (224, 214, 198)))
            else: l.box(-1.75, 4, -2.75, 3.5, 1, 2, pink)
    n = b.part('neck', (0, -.5, -7.5), (4, 0, 0)).box(-4, -3.5, -3.5, 8, 7, 5, PITCH)
    h = n.part('head', (0, 0, -3), (6, 0, 0))
    h.box(-3, -3, -4, 6, 5.5, 5, eyed(PITCH, (206, 176, 240), (-2.4, -1.0), .5, (255, 250, 255), .7)).box(-2, -1.5, -7, 4, 3.5, 3.5, PITCH)
    for i in range(9):
        a = i * 40
        h.part(f'star{i}', (0, .25, -7), (0, 0, a)).box(-.45, -2.9, -.9, .9, 2.2, .9, pink)
    h.box(-1, -.75, -7.6, 2, 2, 1, pink)
    h.part('jaw', (0, 2, -3.5)).box(-1.5, 0, -2.75, 3, 1, 4, PITCH)
    for s, k in ((-1, 'r'), (1, 'l')): h.part(f'ear_{k}', (2.8 * s, -2, .2), (0, 0, 50 * s)).box(-.75, -1.75, -.4, 1.5, 2, .8, PITCH)
    b.part('tail', (0, -1, 9), (56, 0, 0)).box(-1, 0, -.75, 2, 5, 1.5, pink)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (woolback, stout, strider, palehorn, burrower) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
