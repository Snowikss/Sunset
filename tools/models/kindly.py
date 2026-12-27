"""Three kind guests: the Mender, the Hillock and the Sky Ray. Run: python3 tools/models/kindly.py [mender hillock sky_ray]"""
import sys
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from lights import brass, lit, strip


def tile(c, n):
    return np.tile(np.array(c, float), (n, 1))


def ragged(px, rgb, start=.45, seed=600, holes=.0):
    """The lower end of a strip hangs in shreds."""
    a = np.full(len(px.p), 255.)
    if px.box.part.name.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, seed)
        a[px.fv > start + .6 * col] = 0
    if holes: a[noise(px.p * (1.6, .5, 1.6), .9, seed + px.seed) < holes] = 0
    return rgb, a


# ==== Mender ======================================================================================================
DYES = np.array([(52, 62, 92), (38, 48, 74), (122, 56, 44), (156, 116, 58), (66, 88, 84), (92, 84, 104), (134, 122, 104)], float)


def weave(px, rgb, seed):
    """Warp and weft, wear, and the dust of the road."""
    t = (np.floor(px.u * 2) + np.floor(px.v * 2)) % 2
    rgb = rgb * (.94 + .09 * t)[:, None] * (.78 + .44 * noise(px.p, .45, seed))[:, None]
    return rgb + speck(px, seed + 1, 7)


def quilt(px):
    """Patches of a hundred coats; every seam is stitched with a thread that still shines."""
    cw, ch = 5.0, 4.5
    row = np.floor(px.p[:, 1] / ch)
    U = px.u + px.seed * 1.7 + row * 2.1
    col = np.floor(U / cw)
    k = noise(np.stack([col * 3.1 + px.seed, row * 5.3, np.zeros(len(U))], 1), 1.7, 611)
    rgb = DYES[np.minimum((k * 9.5 - 1.2).clip(0).astype(int), len(DYES) - 1)].copy()
    kind = noise(np.stack([col * 7.7, row * 2.9 + px.seed, np.ones(len(U))], 1), 1.9, 612)
    fu, fv = (U / cw) % 1, (px.p[:, 1] / ch) % 1
    dots = (kind > .60) & (np.hypot((fu * 4) % 1 - .5, (fv * 4) % 1 - .5) < .27)
    bars = (kind < .36) & (np.abs((fu * 5) % 1 - .5) < .17)
    rgb[dots | bars] = rgb[dots | bars] * .55 + (84, 76, 58)
    rgb = weave(px, rgb, 613)
    seam = (np.minimum(fu, 1 - fu) * cw < .3) | (np.minimum(fv, 1 - fv) * ch < .3)
    rgb[seam] *= .55
    glow = Z3(len(px.p))
    stitch = seam & (np.sin((px.u + px.p[:, 1]) * 4.2) > .35)
    rgb[stitch] = (206, 166, 92)
    glow[stitch & (noise(px.p, .25, 614) > .56)] = (150, 104, 44)
    low = np.clip((px.p[:, 1] - 18) / 7, 0, .6)[:, None]
    return rgb * (1 - low) + np.array((40, 35, 38)) * low, None, glow


def hem(px):
    return ragged(px, quilt(px)[0], .4, 621, .05)


def shawl(px):
    rgb = ramp(noise(px.p * (.5, 1.4, .5), 1, 631), (28, 34, 54), (48, 60, 88), (78, 92, 118))
    knit = np.abs(np.sin(px.u * 3.1 + np.abs(((px.v * 1.1) % 2) - 1) * 2.2)) < .22
    rgb[knit] *= .66
    return ragged(px, rgb + speck(px, 632, 6), .35, 633)


def linen(px):
    """Skin or cloth, it is all the same with her: old linen drawn over something thin."""
    rgb = ramp(noise(px.p * (1.2, .2, 1.2), 1, 641) * .6 + noise(px.p, .4, 642) * .4, (118, 102, 90), (170, 152, 130), (212, 196, 170)) + speck(px, 643, 6)
    wrap = np.abs(np.sin(px.p[:, 1] * 1.5 + px.p[:, 0] * .5)) < .12
    rgb[wrap] *= .74
    return (rgb,)


def face(px):
    """A rag doll's face that somebody loved to pieces: two buttons, a sewn smile, cheeks rubbed warm."""
    rgb = linen(px)[0]
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx, cy, r, c in ((-1.55, -4.6, 1.15, (56, 40, 34)), (1.55, -4.6, 1.3, (150, 104, 48))):
            d = np.hypot(x - cx, y - cy)
            rgb[d < r + .35] *= .5
            rgb[d < r] = c
            rgb[(d < r) & (d > r - .38)] = np.array(c) * 1.45
            holes = (np.abs(np.abs(x - cx) - .33) < .2) & (np.abs(np.abs(y - cy) - .33) < .2)
            rgb[holes] = (255, 214, 140)
            glow[holes] = (255, 196, 110)
        bend = -1.35 - .16 * x * x                                              # the corners go up
        smile = (np.abs(y - bend) < .26) & (np.abs(x) < 2.3)
        rgb[smile] = (120, 44, 38)
        cross = (np.abs(np.abs(x) - 2.2) < .26) & (np.abs(y - bend) < .7)
        rgb[cross] = (120, 44, 38)
        for s in (-1, 1):
            k = np.clip(1.25 - np.hypot(x - s * 2.35, y + 2.75), 0, 1)[:, None] * .55
            rgb = rgb * (1 - k) + np.array((188, 92, 72)) * k
        seam = (np.abs(x - .2 * np.sin(y)) < .22) & (y < -5.6)
        rgb[seam] = (206, 166, 92)
    return rgb, None, glow


def velvet(px):
    """The pincushion she wears for a hat."""
    rgb = ramp(noise(px.p, .5, 651), (74, 20, 26), (122, 36, 38), (164, 62, 52)) + speck(px, 652, 9)
    rib = np.abs(np.sin(np.arctan2(px.p[:, 0], px.p[:, 2] + .01) * 4)) < .12
    rgb[rib] = (196, 152, 82)
    return (rgb,)


def steel(px):
    return (ramp(px.fv, (196, 200, 208), (120, 126, 140)),)


def gold(px):
    rgb = ramp(noise(px.p, .5, 661), (196, 142, 62), (250, 214, 132))
    return rgb, None, rgb * .85


def bead(px):
    c = np.array([(255, 206, 120), (150, 206, 255), (255, 150, 120), (206, 255, 180)])[px.seed % 4]
    return tile(c, len(px.p)), None, tile(c * .8, len(px.p))


def reel(c):
    def mat(px):
        wind = .72 + .4 * (np.sin(px.p[:, 1] * 9 + noise(px.p, .6, 671) * 1.6) * .5 + .5)
        rgb = tile(c, len(px.p)) * wind[:, None]
        return rgb, None, rgb * .30
    return mat


def wood(px):
    q = px.p * (1.2, .3, 1.2)
    return (ramp(noise(q, 1, 681), (54, 38, 30), (92, 66, 46), (128, 96, 66)) + speck(px, 682, 7),)


def lock(px):
    """Hair of loose ends of yarn."""
    c = np.array(((168, 72, 48), (206, 150, 70), (150, 60, 44), (188, 120, 56), (120, 48, 44))[px.seed % 5], float)
    rgb = tile(c, len(px.p)) * (.7 + .5 * noise(px.p * (3, .3, 3), 1, 691))[:, None]
    return ragged(px, rgb, .3, 692)


def patch(px):
    c = DYES[(3, 2, 4, 6, 0, 5)[int(px.box.part.name[-1]) % 6]] * 1.35
    rgb = weave(px, tile(c, len(px.p)), 701)
    glow = Z3(len(px.p))
    e = (px.edge > .25) & (px.edge < .8) & (np.sin((px.u + px.v) * 5) > 0)
    rgb[e] = (240, 200, 120)
    glow[e] = (190, 138, 62)
    return rgb, None, glow


def mender():
    m = Model('mender', (160, 96))
    r = m.root
    skirt = r.part('skirt', (0, 24, 0))
    skirt.box(-3.25, -23, -2.75, 6.5, 4, 5.75, quilt).box(-8, -3, -7, 16, 3, 15, quilt).box(-7, -8, -6, 14, 5, 13, quilt).box(-5.5, -14, -5, 11, 6, 10, quilt).box(-4, -20, -3.5, 8, 6, 7, quilt)
    for i in range(14):
        a = i * 360 / 14
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(skirt, f'hem{i}', (6.6 * x, -9.5 + i % 3 * .7, .5 + 6.2 * z), a, 3.5, 6, 4, hem, -13)
    # what she has been sewing for ever: it drags behind her, one patch more for everybody she has helped
    q = skirt
    for i in range(3):
        q = q.part(f'train{i}', (0, -1.2, 7) if i == 0 else (0, 0, 7), (0, 0, 0))
        q.box(-6 + i * .5, 0, 0, 12 - i, .75, 7.25, quilt)
        for s in range(2): q.part(f'patch{i * 2 + s}', ((s * 2 - 1) * 2.6, -.3, 3.4 + s * .6), (0, 9 - 21 * s, 0)).box(-2, 0, -2, 4, .5, 4, patch)
    t = skirt.part('torso', (0, -19.5, 0), (13, 0, 0))
    t.box(-3, -9, -2.5, 6, 10, 5, quilt).box(-3.5, -6, -3, 7, 6, 6, quilt).box(-5, -12, -3, 10, 4, 6.5, shawl).box(-4, -13, -2.5, 8, 2, 5.5, shawl)
    for i in range(8):
        a = i * 45 + 22
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(t, f'shawl{i}', (4.4 * x, -10, .4 + 3 * z), a, 3.75, 6, 4, shawl, -10)
    # the rack with her reels
    rack = t.part('rack', (0, -8, 4), (-13, 0, 0))
    rack.box(-7.5, -7.5, .5, 15, 1, 1, wood).box(-7.5, .5, .5, 15, 1, 1, wood)
    for i, c in enumerate(((236, 178, 84), (122, 160, 214), (190, 78, 60))):
        s = rack.part(f'reel{i}', (-5 + i * 5, -3, 1.75))
        s.box(-1.5, -2.5, -1.5, 3, 5, 3, reel(c)).box(-2, -3.25, -2, 4, .75, 4, wood).box(-2, 2.5, -2, 4, .75, 4, wood)
    n = t.part('neck', (0, -12.5, -.5), (8, 0, 0)).box(-1, -3, -1, 2, 4, 2, linen)
    h = n.part('head', (0, -2.5, -.5), (-16, 0, 6))
    h.box(-3.25, -7, -3, 6.5, 7.25, 6, face).box(-2.5, .25, -2.5, 5, .75, 5, linen)
    h.box(-4, -9, -3.75, 8, 2.75, 7.5, velvet).box(-3.25, -10.5, -3, 6.5, 1.75, 6, velvet).box(-1.75, -11.25, -1.75, 3.5, 1, 3.5, velvet)
    for i, (x, z, a, c, L) in enumerate(((-2.2, -1.5, 14, -20, 3.5), (.4, -1.8, 16, 4, 4.5), (2.4, -.6, 6, 24, 3.25), (-1.0, 1.4, -18, -10, 4.0), (1.6, 1.8, -20, 16, 3.5))):
        h.part(f'pin{i}', (x, -10, z), (a, 0, c)).box(-.2, -L, -.2, .4, L, .4, steel).box(-.6, -L - 1, -.6, 1.2, 1.2, 1.2, bead)
    for i, (x, z, a) in enumerate(((-3.4, -1.9, -90), (-3.4, .3, -90), (-3.4, 2.4, -90), (3.4, -1.9, 90), (3.4, .3, 90), (3.4, 2.4, 90), (-2.2, 3.15, 0), (0, 3.15, 0), (2.2, 3.15, 0))): strip(h, f'lock{i}', (x, -6.4, z), a, 2.75, 5, 5 + i % 3, lock, -5)
    # three pairs of hands: one works, one holds, one keeps the thread out of the way
    for s, name in ((-1, 'r'), (1, 'l')):
        for k, (at, up, fo, L1, L2, w) in enumerate((((4.2, -10.5, -.5), (-38, 8 * s, -16 * s), (-58, 0, 26 * s), 9, 9, 1.75),
                                                     ((3.0, -5, -1), (-24, 0, -34 * s), (-74, 0, 48 * s), 7, 8, 1.25),
                                                     ((3.6, -11.5, 1.5), (-176, 0, 38 * s), (-52, 0, -56 * s), 11, 11, 1.25))):
            a = t.part(f'arm{k}_{name}', (at[0] * s, at[1], at[2]), up)
            a.box(-w / 2, -.5, -w / 2, w, L1 + .5, w, linen).box(-w / 2 - .4, -.8, -w / 2 - .4, w + .8, 3 if k else 4.5, w + .8, shawl if k != 1 else quilt)
            f = a.part(f'fore{k}_{name}', (0, L1, 0), fo)
            f.box(-w / 2 + .15, 0, -w / 2 + .15, w - .3, L2, w - .3, linen).box(-w / 2 - .1, -.75, -w / 2 - .1, w + .2, 1.5, w + .2, brass)
            g = f.part(f'hand{k}_{name}', (0, L2, 0), (14, 0, 0))
            g.box(-1, 0, -.5, 2, 1.75, 1, linen)
            for i in range(3): g.box(-1 + i * .75, 1.75, -.25, .5, 2.25 - i % 2 * .5, .5, linen)
    by = {p.name: p for p in m.parts}
    by['hand0_r'].part('needle', (0, 2.8, 0), (0, 0, 78)).box(-.3, -4, -.3, .6, 9, .6, gold).box(-.55, 4.2, -.35, 1.1, 1.4, .7, gold)
    sc = by['hand1_l'].part('scissors', (0, 2.6, 0), (0, 0, 0))
    for s, n2 in ((-1, 'r'), (1, 'l')): sc.part(f'blade_{n2}', (0, 0, 0), (0, 0, 12 * s)).box(-.35, 0, -.2, .7, 4.5, .4, steel).box(-.6, -1.6, -.3, 1.2, 1.4, .6, brass)
    m.build()


# ==== Hillock =====================================================================================================
def turf(px):
    """Living grass on top, earth with roots and pebbles below it."""
    n = noise(px.p, .35, 711) * .6 + noise(px.p, 1.1, 712) * .4
    green = ramp(n, (44, 68, 34), (82, 114, 48), (134, 156, 74)) + speck(px, 713, 11)
    earth = ramp(noise(px.p, .5, 714) * .6 + noise(px.p, 1.4, 715) * .4, (46, 34, 28), (82, 62, 46), (118, 94, 70)) + speck(px, 716, 10)
    if px.face == 'down': rgb = green
    elif px.face == 'up': rgb = earth * .7
    else:
        fringe = 1.4 + 2.6 * noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.1, 717)
        g = px.v < fringe
        rgb = np.where(g[:, None], green * (1.08 - .2 * (px.v / np.maximum(fringe, .1)))[:, None], earth)
        peb = noise(px.p * (1, 1.6, 1), .55, 718) > .80
        rgb[peb & ~g] = ramp(noise(px.p, 1.5, 719), (104, 98, 92), (150, 144, 134))[peb & ~g]
        root = np.abs(noise(px.p * (1, .45, 1), .4, 720) - .5) < .018
        rgb[root & ~g] = (146, 116, 80)
    if px.face == 'down':
        clover = noise(px.p, .9, 721) > .83
        rgb[clover] = (168, 178, 96)
    return (rgb,)


def hide(px):
    """Skin like the bark of a very old tree, moss in every fold."""
    p = px.p
    n = noise(p * (1, .5, 1), .7, 731) * .6 + noise(p, .3, 732) * .4
    rgb = ramp(n, (58, 48, 42), (98, 82, 66), (142, 124, 98)) + speck(px, 733, 9)
    fold = np.abs(np.sin(p[:, 1] * 1.1 + noise(p, .3, 734) * 5)) < .16
    rgb[fold] *= .66
    moss = noise(p, .4, 735) + (.22 if px.face == 'down' else 0) > .68
    rgb[moss] = ramp(noise(p, 1.1, 736), (56, 78, 40), (110, 132, 62))[moss]
    return (rgb,)


def visage(px):
    rgb = hide(px)[0]
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        m = (np.abs(y - (2.0 - .058 * x * x)) < .33) & (np.abs(x) < 5.2)
        rgb[m] = (32, 24, 22)
        rgb[(np.abs(y - (2.7 - .05 * x * x)) < .25) & (np.abs(x) < 4.6)] *= 1.22
        for s in (-1, 1): rgb[np.hypot((x - s * 1.4) / 1.1, y + 1.2) < .55] = (34, 26, 24)
    return (rgb,)


def eye(px):
    rgb = tile((36, 26, 20), len(px.p))
    glow = Z3(len(px.p))
    if px.face in ('north', 'east', 'west'):
        d = np.hypot((px.fu - .5) * px.w, (px.fv - .5) * px.h)
        k = np.clip(1.5 - d, 0, 1)[:, None]
        rgb = rgb * (1 - k) + np.array((255, 206, 108)) * k
        glow = np.array((244, 176, 78)) * k
        pupil = (np.abs((px.fu - .5) * px.w) < .8) & (np.abs((px.fv - .5) * px.h) < .3)
        rgb[pupil] = (58, 34, 18)
        glow[pupil] = 0
    return rgb, None, glow


def claw(px):
    return (ramp(noise(px.p, .7, 741), (92, 86, 80), (148, 140, 126)) + speck(px, 742, 8),)


def rock(px):
    rgb = ramp(noise(px.p, .5, 751) * .6 + noise(px.p, 1.5, 752) * .4, (76, 74, 76), (120, 117, 113), (164, 159, 149)) + speck(px, 753, 9)
    if px.face == 'down': rgb[noise(px.p, .7, 754) > .5] = (104, 126, 62)
    return (rgb,)


def moss(px):
    rgb = ramp(noise(px.p * (2, .3, 2), 1, 761 + px.seed), (46, 66, 36), (88, 112, 52), (140, 156, 82)) + speck(px, 762, 9)
    return ragged(px, rgb, .25, 763)


def rootlet(px):
    rgb = ramp(noise(px.p * (2, .3, 2), 1, 771), (70, 52, 40), (118, 92, 66)) + speck(px, 772, 8)
    rgb, a = ragged(px, rgb, .3, 773)
    a[noise(px.p * (2.2, .22, 2.2), 1, 774) < .42] = 0
    return rgb, a


def blades(px):
    """A tuft: every pixel column is a blade of its own height."""
    rgb = ramp(1 - px.fv, (54, 80, 36), (112, 142, 60), (172, 186, 98)) + speck(px, 781, 10)
    a = np.full(len(px.p), 255.)
    col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.9, 782)
    a[px.fv < .75 * col] = 0
    return rgb, a


def bark(px):
    rgb = ramp(noise(px.p * (1.6, .25, 1.6), 1, 791), (52, 40, 34), (88, 70, 54), (126, 104, 80)) + speck(px, 792, 8)
    return (rgb,)


def leaf(px):
    n = noise(px.p, .55, 801) * .55 + noise(px.p, 1.5, 802) * .45
    rgb = ramp(n, (92, 60, 32), (176, 112, 44), (232, 172, 72)) + speck(px, 803, 13)
    a = np.full(len(px.p), 255.)
    a[noise(px.p, 1.25, 804) < .27] = 0
    edge = (px.edge < .75) & (noise(px.p, 1.7, 805) < .5)
    a[edge] = 0
    return rgb, a


BLOOMS = [(226, 92, 78), (122, 164, 246), (252, 214, 120), (226, 150, 226), (244, 240, 226), (255, 158, 74)]


def bloom(px):
    """Something that was planted here by hand."""
    c = np.array(BLOOMS[int(px.box.part.name[5]) % 6], float)
    x, y = np.floor((px.u - px.w / 2) * 2) / 2 + .25, px.v
    rgb, a, glow = tile((74, 104, 46), len(px.p)), np.zeros(len(px.p)), Z3(len(px.p))
    a[(np.abs(x) < .45) & (y > 2.2)] = 255
    a[(np.abs(np.abs(x) - (y - 4.8) * -.9 - .4) < .5) & (y > 3.2) & (y < 5.4)] = 255
    d = np.hypot(x, y - 2.2)
    head = d < 2.15 - .5 * (np.sin(np.arctan2(y - 2.2, x) * 5) < -.4)
    a[head] = 255
    rgb[head] = (c * (1.1 - .22 * d[:, None]))[head]
    rgb[d < .75] = (255, 236, 160)
    glow[head] = rgb[head] * .38
    return rgb, a, glow


def hillock():
    m = Model('hillock', (320, 112))
    b = m.root.part('body', (0, 15, 0))
    b.box(-11, -6, -14, 22, 8, 28, hide).box(-9, 2, -11, 18, 1.5, 22, hide)
    b.box(-15, -10, -17, 30, 6, 35, turf).box(-13.5, -14, -14, 26, 5, 29, turf).box(-10.5, -17.5, -11, 21, 4.5, 22, turf).box(-6, -20.5, -6, 14, 4, 13, turf)
    b.box(8, -13, -13.5, 7, 6, 6, rock).box(10, -15.5, -11, 4, 4, 5, rock).box(-15.5, -12, 6, 5, 6, 7, rock).box(-9, -19, 5, 4, 3, 4, rock).box(2, -12, 14, 6, 5, 4.5, rock)
    for i in range(18):
        a = i * 20 + 7
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        k = 1 / max(abs(x) / 14.7, abs(z) / 17.2)
        strip(b, f'root{i}', (k * x, -5, .5 + k * z), 90 * round(a / 90), 5, 5, 5 + i % 3, rootlet, -3)
    tufts = ((-12, -14, -9), (12, -14, 3), (-11, -14, 11), (4, -14, -12.5), (-8, -17.5, -8), (8.5, -17.5, 7), (-13.6, -10, -15), (13.4, -10, 15), (-3, -20.5, 4), (6, -20.5, -4), (-9, -17.5, 1), (0, -17.5, 9))
    for i, (x, y, z) in enumerate(tufts):
        g = b.part(f'tuft{i}', (x, y, z), (0, 20 + i * 37, 0))
        g.box(-2.5, -4, 0, 5, 4.25, 0, blades).box(0, -4, -2.5, 0, 4.25, 5, blades)
    beds = ((-11.5, -14, -4), (-6, -17.5, -9.5), (9, -17.5, -5), (12, -14, 9), (-9.5, -17.5, 8), (1.5, -20.5, -4.5))
    for i, (x, y, z) in enumerate(beds):
        g = b.part(f'plant{i}', (x, y, z), (6 * (-1) ** i, 45 + i * 23, 0))
        g.box(-2.5, -6.5, 0, 5, 6.75, 0, bloom).box(0, -6.5, -2.5, 0, 6.75, 5, bloom)
    # the tree on its crown, with a lamp somebody hung there
    t = b.part('tree', (2.5, -20, 2.5), (6, 0, 12))
    t.box(-1.5, -8, -1.5, 3, 8.5, 3, bark).box(-2.25, -1.5, -2.25, 4.5, 2, 4.5, bark)
    t2 = t.part('tree2', (0, -7.5, 0), (-12, 0, -30))
    t2.box(-1.25, -8, -1.25, 2.5, 8.5, 2.5, bark)
    t2.part('crown0', (0, -9, 0), (4, 20, 14)).box(-6, -5, -5.5, 12, 6, 11, leaf).box(-4, -8, -4, 8, 3.5, 8, leaf)
    t3 = t.part('bough', (0, -6, 0), (0, 25, 64))
    t3.box(-.75, -10, -.75, 1.5, 10.5, 1.5, bark)
    t3.part('crown1', (0, -10, 0), (0, 0, -54)).box(-4, -3.5, -4, 8, 4.5, 7.5, leaf)
    k = t3.part('lamp', (0, -7, 0))
    k.box(-.25, 0, -.25, .5, 3.5, .5, brass).box(-1.25, 3.5, -1.25, 2.5, .75, 2.5, brass).box(-1.75, 4.25, -1.75, 3.5, .5, 3.5, brass).box(-1.5, 4.75, -1.5, 3, 3.5, 3, lit).box(-1.75, 8.25, -1.75, 3.5, .5, 3.5, brass)
    n = b.part('neck', (0, -3, -13), (-6, 0, 0)).box(-4.5, -4, -8, 9, 8, 10, hide)
    h = n.part('head', (0, -1, -7), (8, 0, 0))
    h.box(-6, -5, -9, 12, 9, 10, visage).box(-6.5, -7, -7.5, 13, 3, 8, turf).box(-4, -1, -10.5, 8, 4, 2, visage)
    h.box(-6.75, -4.75, -9.6, 5, 1.25, 2, hide).box(1.75, -4.75, -9.6, 5, 1.25, 2, hide)
    for s, name in ((-1, 'r'), (1, 'l')):
        h.part(f'eye_{name}', (4 * s, -2.5, -9)).box(-1.5, -1.1, -.4, 3, 2.2, 1, eye)
        h.part(f'lid_{name}', (4 * s, -3.8, -9)).box(-1.75, 0, -.7, 3.5, 2.7, 1, hide)
        strip(h, f'ear_{name}', (6 * s, -5, -2), 90 * s, 4, 4, 4, moss, -24)
    for i in range(5): strip(h, f'beard{i}', (-4 + i * 2, 3.5, -8 + (i % 2)), 0, 2.5, 3, 4 + (2 - abs(i - 2)) * 1.5, moss, 3)
    h.part('sprig', (1, -7, -4), (10, 30, 0)).box(-2, -4, 0, 4, 4.25, 0, blades).box(0, -4, -2, 0, 4.25, 4, blades)
    for f, z in (('f', -10), ('b', 11)):
        for s, name in ((-1, 'r'), (1, 'l')):
            l = b.part(f'leg_{f}{name}', (9.5 * s, 0, z), (0, -10 * s if f == 'f' else 10 * s, 0))
            l.box(-4, -2, -4, 8, 11, 8, hide)
            for i in range(3): l.box(-3.75 + i * 2.75, 6.5, -5.25, 2, 2.5, 2, claw)
    b.part('tail', (0, -3, 17), (-34, 0, 0)).box(-2, -1, -2, 4, 7, 4, hide)
    m.build()


# ==== Sky Ray =====================================================================================================
def night(px):
    """Above it is the sky it swims in: the stars lie on it as they lay before the sun went out. Below it is the colour of milk."""
    p = px.p
    top = ramp(noise(p * (1, 1, .6), .16, 811) * .6 + noise(p, .6, 812) * .4, (14, 18, 42), (32, 44, 86), (66, 88, 138)) + speck(px, 813, 5)
    glow = Z3(len(p))
    if px.face == 'up':
        low = ramp(noise(p, .2, 814) * .6 + noise(p, .8, 815) * .4, (150, 162, 186), (198, 208, 222), (234, 236, 236)) + speck(px, 816, 4)
        far = np.clip((np.abs(p[:, 0]) - 14) / 28, 0, .75)[:, None]
        return low * (1 - far) + top * far * 1.2, None, low * .10 * (1 - far)
    if px.face == 'down':
        milky = np.exp(-((p[:, 0] * .55 + p[:, 2] - 4 + 5 * np.sin(p[:, 0] * .12)) / 4.5) ** 2) * noise(p, .5, 817)
        top = top + (np.array((92, 104, 150)) * milky[:, None])
        glow += np.array((52, 64, 112)) * (milky ** 1.5)[:, None]
        cell = np.floor(p[:, [0, 2]] * 2)
        s = noise(np.stack([cell[:, 0], cell[:, 1], np.zeros(len(p))], 1), 7.31, 818)
        for lim, c in ((.90, (150, 180, 240)), (.955, (255, 238, 196))):
            top[s > lim] = c
            glow[s > lim] = np.array(c) * .9
    else:
        rim = px.v > px.h - .6
        top[rim] = (150, 164, 190)
    return top, None, glow


def smile(px):
    """The underside of a ray always looks as if it were glad to see you. This one is."""
    rgb, a, glow = night(px)
    if px.face == 'up':
        x, z = px.local[:, 0], px.local[:, 2]
        for s in (-1, 1):
            d = np.hypot(x - s * 3.1, (z + 9.6) * .8)
            rgb[d < 1.25] = (30, 34, 58)
            shine = np.hypot(x - s * 3.1 - .35, z + 10.0) < .5
            rgb[shine] = (255, 244, 214)
            glow[shine] = (255, 226, 160)
            blush = np.clip(1.6 - np.hypot(x - s * 4.7, z + 7.3), 0, 1)[:, None] * .45
            rgb = rgb * (1 - blush) + np.array((226, 146, 150)) * blush
            for i in range(4): rgb[(np.abs(z + 2.6 - i * 1.5 + .12 * np.abs(x)) < .28) & (np.abs(x - s * 3.4) < 1.5)] = (112, 122, 156)
        rgb[(np.abs(z + 6.7 + .13 * x * x) < .36) & (np.abs(x) < 2.7)] = (52, 54, 84)
    return rgb, a, glow


def veil(px):
    """The thin trailing edge, it ends in light."""
    k = px.local[:, 2] - px.box.o[2]
    k = np.clip(k / px.box.s[2], 0, 1)
    rgb = ramp(k, (40, 54, 100), (96, 122, 188), (190, 214, 250))
    a = np.full(len(px.p), 255.)
    col = noise(np.stack([np.floor(px.local[:, 0] * 2), np.full(len(k), px.seed), np.zeros(len(k))], 1), .9, 831)
    a[k > .3 + .75 * col] = 0
    return rgb, a, rgb * (.25 + .5 * k)[:, None]


def star(px):
    k = np.clip(px.edge / 1.2, 0, 1)[:, None]
    rgb = np.array((255, 214, 136)) * (1 - k) + np.array((255, 250, 228)) * k
    return rgb, None, rgb


def sky_ray():
    m = Model('sky_ray', (256, 64))
    b = m.root.part('body', (0, 12, 0))
    b.box(-6, -2, -12, 12, 4, 24, smile).box(-4, -3.25, -8, 8, 1.5, 18, night).box(-2, -4, -4, 4, 1, 12, night).box(-4.5, -1.5, -14, 9, 3, 2, night)
    b.box(-4, -1.25, 12, 8, 2.5, 5, night)
    for s, name in ((-1, 'r'), (1, 'l')):
        o = lambda x, w: x if s > 0 else -x - w
        h = b.part(f'horn_{name}', (4.5 * s, 0, -13), (8, -8 * s, 0)).box(-1, -1, -5, 2, 2, 5.5, night)
        h.part(f'horn_{name}b', (0, 0, -5), (26, 14 * s, 0)).box(-.75, -.75, -4, 1.5, 1.5, 4.5, night).box(-1, -1, -5.5, 2, 2, 2, star)
        w1 = b.part(f'wing_{name}1', (5.5 * s, 0, 0))
        w1.box(o(0, 10), -1.5, -9.5, 10, 3, 20, night).box(o(0, 10), 0, 10, 10, 0, 7, veil)
        w2 = w1.part(f'wing_{name}2', (10 * s, 0, 0))
        w2.box(o(0, 10), -1, -6, 10, 2, 15, night).box(o(0, 10), 0, 8.5, 10, 0, 7, veil)
        w3 = w2.part(f'wing_{name}3', (10 * s, 0, 0))
        w3.box(o(0, 8), -.75, -1.5, 8, 1.5, 10, night).box(o(0, 8), 0, 8, 8, 0, 6, veil)
        w4 = w3.part(f'wing_{name}4', (8 * s, 0, 0))
        w4.box(o(0, 5), -.5, 3, 5, 1, 5, night).box(o(0, 5), 0, 7.5, 5, 0, 5, veil)
        b.part(f'fin_{name}', (3 * s, 0, 15), (0, 24 * s, 0)).box(-1.5, -.5, 0, 3, 1, 6, night).box(-1.5, 0, 5.5, 3, 0, 5, veil)
    t = b
    for i in range(6):
        t = t.part(f'tail{i}', (0, 0, 16.5) if i == 0 else (0, 0, 8.5))
        w = 2.5 - i * .3
        t.box(-w / 2, -w / 2, 0, w, w, 9, night)
    e = t.part('beacon', (0, 0, 9.5))
    e.box(-1.5, -1.5, -.5, 3, 3, 3, star).box(-3, 0, -1, 6, 0, 8, veil).box(0, -3, -1, 0, 6, 8, veil)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (mender, hillock, sky_ray) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
