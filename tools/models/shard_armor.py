"""Armour of Light and of Darkness: worn models and their textures. Run: python3 tools/models/shard_armor.py

Every piece hangs on a limb of the player, so the names of the first parts are those of HumanoidModel. The parts under
them are shown by slot, see client/model/ShardArmorModel: *_h helmet, *_c chestplate, *_l leggings, *_f boots."""
import numpy as np
from kit import Model, noise, grain, ramp

Z3 = lambda n: np.zeros((n, 3))


def line(p, scale, seed):
    """Distance, in pixels of the model, to a thin winding line."""
    n = noise(p, scale, seed)
    g = np.sqrt(sum((noise(p + d, scale, seed) - n) ** 2 for d in np.eye(3) * .5)) * 2
    return np.abs(n - .5) / np.maximum(g, .012)


# ==== materials ===================================================================================================
def plate(stops, seed, rim, soot, groove=None):
    """A forged plate: brushed, lit along the upper edge, sooty in the hollows, with an engraved line and worn rims."""
    def f(px):
        n = noise(px.p * (.5, 1.7, .5), 1, seed + px.seed) * .5 + noise(px.p, .35, seed) * .5
        t = .30 + n * .34 - px.fv * .16 + (grain(px.p, seed) - .5) * .10
        up = px.v < .5
        side = (px.u < .5) | (px.w - px.u < .5)
        low = px.h - px.v < .5
        t[side] += .10; t[low] -= .16
        rgb = ramp(t, *stops)
        rgb[up] = np.array(rim) * (.72 + .28 * grain(px.p, seed + 2)[up])[:, None]
        big = min(px.w, px.h) >= 3
        if groove is not None and big and px.face in ('north', 'south', 'west', 'east'):
            line = (np.abs(px.edge - 1.25) < .26)
            rgb[line] = np.array(groove) * (.8 + .4 * n[line])[:, None]
            rivet = (np.minimum(px.u, px.w - px.u) < 1) & (np.minimum(px.v, px.h - px.v) < 1) & (px.edge >= .5)
            rgb[rivet] = np.array(rim) * .8
        burnt = noise(px.p, .55, seed + 7) > soot
        rgb[burnt] *= .58
        chip = (px.edge < .5) & (grain(px.p, seed + 5) > .86)
        rgb[chip] *= .5
        return rgb, np.full(len(px.p), 255.)
    return f


BRASS = plate([(38, 22, 14), (92, 56, 28), (150, 98, 44), (206, 150, 70), (242, 204, 124)], 11, (255, 226, 150), .74, (70, 38, 20))
PALE = plate([(66, 56, 50), (122, 108, 94), (172, 158, 138), (212, 200, 178), (244, 236, 216)], 13, (222, 170, 88), .80, (150, 106, 54))
OLD_BRASS = plate([(24, 15, 12), (58, 36, 22), (98, 62, 32), (140, 94, 48), (182, 132, 72)], 17, (206, 156, 86), .66, (38, 22, 16))
IRON = plate([(8, 7, 11), (22, 19, 29), (40, 35, 52), (66, 58, 84), (104, 92, 130)], 23, (138, 124, 170), .70, (12, 9, 18))
BLACK_IRON = plate([(4, 3, 7), (13, 11, 18), (26, 22, 35), (44, 38, 58), (74, 65, 96)], 29, (92, 82, 118), .70)


def ash_cloth(px):
    """Thick woven cloth the colour of ash, darker and burnt toward the hem."""
    n = noise(px.p * (1, .3, 1), .7, 31)
    weave = ((np.floor(px.u * 2) + np.floor(px.v * 2)) % 2) * .09
    rgb = ramp(.28 + n * .5 + weave, (40, 35, 34), (82, 74, 68), (128, 117, 104), (164, 152, 134))
    return rgb, np.full(len(px.p), 255.)


def tabard(px):
    """The strip in front: ash cloth with a gold line and a sun; the hem has burnt away and still glows."""
    rgb, a = ash_cloth(px)
    glow = Z3(len(px.p))
    x = np.abs(px.fu - .5) * px.w
    rgb[(np.abs(px.w / 2 - x - .8) < .26)] = (190, 134, 60)
    end = .80 + .20 * noise(px.p * (1.6, 0, 0), 1, 5)
    if px.part.startswith('tabard'):
        d = np.hypot(px.u - px.w / 2, px.v - 2.6)
        rgb[(d < 1.3) | ((np.abs(d - 1.9) < .3) & ((np.floor(px.u * 2) + np.floor(px.v * 2)) % 2 == 0))] = (222, 166, 80)
        gone = px.fv > end
        hot = (px.fv > end - .09) & ~gone
        rgb[(px.fv > end - .26) & ~gone] *= .42
        rgb[hot] = (216, 96, 28); glow[hot] = (200, 84, 20)
        a[gone] = 0
    return rgb, a, glow


def ember(px):
    """Living light behind the bars."""
    c = 1 - np.hypot(px.fu - .5, px.fv - .5) * 1.5
    n = noise(px.p, 1.1, 41)
    rgb = ramp(c * .75 + n * .35, (176, 60, 18), (246, 146, 40), (255, 218, 118), (255, 250, 220))
    return rgb, np.full(len(px.p), 255.), rgb * .92


def crack(base, seed, colour):
    """Plate with a thin glowing crack across it."""
    def f(px):
        rgb, a = base(px)
        glow = Z3(len(px.p))
        k = line(px.p, .34, seed)
        on = (k < .3) & (px.edge > .5) & (noise(px.p, .5, seed + 1) > .35)
        near = (k < .8) & (px.edge > .5)
        rgb[near] = rgb[near] * .6 + np.array(colour) * .25
        rgb[on] = colour; glow[on] = np.array(colour) * .85
        return rgb, a, glow
    return f


def halo(px):
    """The broken sun behind the head: old brass outside, light along the inner side."""
    rgb, a = OLD_BRASS(px)
    glow = Z3(len(px.p))
    inner = px.local[:, 1] > px.box.o[1] + px.box.s[1] - .5
    rgb[inner] = (255, 208, 110); glow[inner] = (236, 160, 62)
    return rgb, a, glow


def ray(px):
    k = np.clip((px.local[:, 1] - px.box.o[1]) / px.box.s[1], 0, 1)
    rgb = ramp(1 - k * .8 + (grain(px.p, 3) - .5) * .15, (92, 56, 28), (200, 142, 64), (255, 232, 160))
    return rgb, np.full(len(px.p), 255.), rgb * (1 - k)[:, None] * .45


def hide(px):
    """Living black hide with violet veins."""
    n = noise(px.p, .5, 51) * .6 + noise(px.p, 1.5, 52) * .4
    rgb = ramp(n, (9, 7, 14), (24, 18, 34), (46, 36, 62)) + (grain(px.p, 53) - .5)[:, None] * 7
    glow = Z3(len(px.p))
    k = line(px.p, .30, 54)
    rgb[k < .75] = (52, 28, 82)
    hot = (k < .3) & (noise(px.p, .4, 55) > .45)
    rgb[hot] = (132, 58, 196); glow[hot] = (74, 24, 122)
    return rgb, np.full(len(px.p), 255.), glow


def rag(px):
    """Torn cloth: long folds, holes, a ragged end."""
    n = noise(px.p * (1.3, .10, 1.3), 1, 61)
    fold = .5 + .5 * np.sin(px.p[:, 0] * 2.3 + noise(px.p, .2, 62) * 4)
    rgb = ramp(n * .55 + fold * .4, (12, 10, 17), (28, 23, 38), (50, 42, 66), (72, 62, 90))
    a = np.full(len(px.p), 255.)
    if px.part.endswith(('_end_c', '_end_l', '_end_h')):
        gone = px.v > px.h * (.42 + .62 * noise(px.p * (1.1, 0, 1.1), 1, 63 + px.seed))
        a[gone & (px.face != 'down')] = 0
        if px.face == 'up': a[:] = 0
    if px.part.startswith('cloak'): a[noise(px.p * (1.2, .5, 1.2), .9, 64) < .15] = 0
    trim = (px.v < .5) & (px.face in ('north', 'south'))
    rgb[trim] *= 1.35
    return rgb, a


def hood(px):
    """The hood: open in front, the edge of the opening is lit a little."""
    rgb, a = rag(px)
    a[:] = 255
    if px.face == 'north':
        x, y = np.abs(px.u - px.w / 2), px.v
        half = 3.9 - np.clip(3.4 - y, 0, 3) * .75
        open_ = (x < half) & (y > 1.6)
        rim = (x < half + .6) & (y > 1.0) & ~open_
        rgb[rim] = (84, 70, 106)
        a[open_] = 0
    if px.face == 'up': a[:] = 0
    return rgb, a


def wraps(px):
    """Strips of grey cloth wound round a limb."""
    k = (px.p[:, 1] + (px.u * .28 if px.face in ('north', 'west') else (px.w - px.u) * .28)) % 1.6
    rgb = ramp(.35 + noise(px.p, .9, 71) * .5, (30, 26, 34), (66, 58, 68), (104, 94, 100))
    rgb[k < .5] *= .45
    rgb[(k >= .5) & (k < 1.0)] *= 1.2
    return rgb, np.full(len(px.p), 255.)


def eye(px):
    """The eye the ribs hold."""
    rgb, a, glow = hide(px)
    if px.face == 'north':
        x, y = px.u - px.w / 2, px.v - px.h / 2
        lid = 1.55 * np.sqrt(np.clip(1 - (x / (px.w / 2)) ** 2, 0, 1))
        d = np.hypot(x, y)
        inside = np.abs(y) < lid
        iris = ramp(d / 1.9, (250, 214, 255), (206, 104, 255), (110, 34, 176), (44, 12, 76))
        rgb[inside] = iris[inside]; glow[inside] = iris[inside] * .9
        slit = inside & (np.abs(x) < .5) & (np.abs(y) < 1.3)
        rgb[slit] = (6, 0, 12); glow[slit] = 0
    return rgb, a, glow


def thorn(px):
    k = np.clip((px.p[:, 1] - px.p[:, 1].min()) / 3, 0, 1)
    rgb = ramp(.25 + noise(px.p, .9, 81) * .4 + (px.edge < .5) * .3, (7, 6, 10), (32, 27, 42), (80, 70, 104), (150, 134, 186))
    return rgb, np.full(len(px.p), 255.)


# ==== the armour of Light =========================================================================================
def limbs(m):
    r = m.root
    return (r.part('head', (0, 0, 0)), r.part('hat', (0, 0, 0)), r.part('body', (0, 0, 0)), r.part('right_arm', (-5, 2, 0)),
            r.part('left_arm', (5, 2, 0)), r.part('right_leg', (-1.9, 12, 0)), r.part('left_leg', (1.9, 12, 0)))


def dawn():
    m = Model('dawn_armor', (128, 128))
    head, _, body, ra, la, rl, ll = limbs(m)

    h = head.part('helm_h', (0, 0, 0))
    h.box(-4.7, -8.9, -4.7, 9.4, 4.0, 9.4, PALE)
    h.box(-5.0, -5.4, -5.0, 10, 1.0, 10, OLD_BRASS)
    h.part('cheek_r_h', (-4.9, -4.5, -5.0), (0, 0, 4)).box(0, 0, 0, .9, 4.7, 6.2, PALE).box(.1, .3, -.25, 2.1, 3.6, .7, OLD_BRASS)
    h.part('cheek_l_h', (4.9, -4.5, -5.0), (0, 0, -4)).box(-.9, 0, 0, .9, 4.7, 6.2, PALE).box(-2.2, .3, -.25, 2.1, 3.6, .7, OLD_BRASS)
    h.part('nose_h', (0, -5.6, -5.0), (-5, 0, 0)).box(-.6, 0, -.6, 1.2, 4.0, .8, BRASS)
    h.part('nape1_h', (0, -4.6, 4.2), (16, 0, 0)).box(-4.6, 0, 0, 9.2, 2.6, .9, OLD_BRASS)
    h.part('nape2_h', (0, -2.4, 4.7), (28, 0, 0)).box(-4.9, 0, 0, 9.8, 2.6, .9, PALE)
    h.box(-.7, -10.0, -5.2, 1.4, 1.6, 9.6, OLD_BRASS)
    h.part('brow_h', (0, -7.2, -4.9), (0, 0, 45)).box(-1.1, -1.1, -.6, 2.2, 2.2, .8, ember)
    # the sun behind the head: eight pieces, one has broken off and hangs a little aside
    s = h.part('sun_h', (0, -6.6, 5.4), (-6, 0, 0))
    for i in range(8):
        if i in (3, 4): continue             # open below, where the neck is
        a = i * 45 + 22.5
        broken = i == 1
        p = s.part(f'sun{i}_h', (1.5, -1.3, .3) if broken else (0, 0, 0), (0, 0, a + (9 if broken else 0)))
        p.box(-2.75, -7.5, -.45, 5.5, 1.1, .9, halo)
        p.part(f'ray{i}_h', (0, -7.4, 0)).box(-.55, -(3.2 if i % 2 else 2.0), -.3, 1.1, 3.2 if i % 2 else 2.0, .6, ray)

    c = body.part('cuirass_c', (0, 0, 0))
    c.box(-4.45, -.3, -2.45, 8.9, 11.6, 4.9, ash_cloth)
    c.part('breast_r_c', (0, 2.6, -2.5), (0, 9, 0)).box(-4.7, -3.0, -1.1, 4.6, 6.4, 1.5, PALE)
    c.part('breast_l_c', (0, 2.6, -2.5), (0, -9, 0)).box(.1, -3.0, -1.1, 4.6, 6.4, 1.5, PALE)
    c.part('fauld1_c', (0, 5.8, -2.4), (-7, 0, 0)).box(-4.4, 0, -.9, 8.8, 2.2, 1.0, OLD_BRASS)
    c.part('fauld2_c', (0, 7.7, -2.4), (-7, 0, 0)).box(-4.2, 0, -.7, 8.4, 2.2, .9, PALE)
    c.box(-4.7, -.5, 1.9, 9.4, 6.2, 1.2, PALE)
    c.box(-4.3, 5.4, 1.8, 8.6, 4.0, 1.0, OLD_BRASS)
    c.box(-.7, -.2, 2.9, 1.4, 9.4, .8, OLD_BRASS)
    # the ember in its cage, the same work as the lantern
    g = c.part('cage_c', (0, 2.7, -3.6), (0, 0, 0))
    g.part('heart_c', (0, 0, 0), (0, 0, 45)).box(-1.4, -1.4, -.7, 2.8, 2.8, 1.4, ember)
    for i in range(8):
        g.part(f'ring{i}_c', (0, 0, 0), (0, 0, i * 45)).box(-1.15, -2.75, -.7, 2.3, .8, 1.3, BRASS)
    g.box(-.3, -2.3, -1.15, .6, 4.6, .5, OLD_BRASS)
    g.box(-2.3, -.3, -1.05, 4.6, .6, .4, OLD_BRASS)
    # a high collar, open in front
    c.part('collar_b_c', (0, -.2, 2.9), (-10, 0, 0)).box(-4.4, -2.4, 0, 8.8, 2.8, .8, OLD_BRASS)
    c.part('collar_r_c', (-4.6, 0, 0), (0, 0, -14)).box(-.6, -2.0, -2.6, .8, 2.4, 5.8, OLD_BRASS)
    c.part('collar_l_c', (4.6, 0, 0), (0, 0, 14)).box(-.2, -2.0, -2.6, .8, 2.4, 5.8, OLD_BRASS)

    for side, arm in ((-1, ra), (1, la)):
        n = 'r' if side < 0 else 'l'
        x0 = -3.35 if side < 0 else -1.35
        a = arm.part(f'arm_{n}_c', (0, 0, 0))
        a.box(x0, -2.3, -2.35, 4.7, 8, 4.7, ash_cloth)
        a.box(x0 - .25, 4.6, -2.6, 5.2, 4.2, 5.2, crack(PALE, 43, (255, 164, 60)))
        a.box(x0 - .45, 4.2, -2.8, 5.6, .9, 5.6, OLD_BRASS)
        a.box(x0 - .1, 8.8, -2.5, 4.9, 1.2, 5.0, OLD_BRASS)
        s = a.part(f'pauldron_{n}_c', (side * 1, -2.4, 0), (0, 0, side * 14))
        lo = lambda w, out: (-(w - 2.4) - out if side < 0 else -2.4 + out)
        s.box(lo(6.0, .3), -1.4, -3.3, 6.0, 2.2, 6.6, PALE)
        s.box(lo(4.6, 1.1), .5, -3.05, 4.6, 1.9, 6.1, OLD_BRASS)
        s.box(lo(3.8, 1.5), 2.1, -2.8, 3.8, 1.7, 5.6, PALE)
        if side > 0:       # the side that meets the blow is higher
            s.part('guard_c', (.3, -1.2, 0), (0, 0, -16)).box(-.5, -3.0, -2.9, .9, 3.2, 5.8, PALE)
        else:
            s.part('stud_c', (-.9, -1.5, 0), (0, 45, 0)).box(-1.1, -.8, -1.1, 2.2, 1.0, 2.2, OLD_BRASS).box(-.6, -1.5, -.6, 1.2, .9, 1.2, ember)

    b = body.part('belt_l', (0, 0, 0))
    b.box(-4.6, 10.3, -2.65, 9.2, 1.9, 5.3, OLD_BRASS)
    b.part('buckle_l', (0, 11.2, -2.9), (0, 0, 45)).box(-1.3, -1.3, -.5, 2.6, 2.6, .8, BRASS).box(-.6, -.6, -.75, 1.2, 1.2, .5, ember)
    b.part('tabard_l', (0, 12, -2.75), (-3, 0, 0)).box(-2.0, 0, -.2, 4.0, 8.6, .35, tabard)
    b.part('tabard_b_l', (0, 12, 2.75), (3, 0, 0)).box(-2.6, 0, -.15, 5.2, 8.2, .35, tabard)
    for side, leg in ((-1, rl), (1, ll)):
        n, e = ('r', 0) if side < 0 else ('l', .06)
        t = leg.part(f'thigh_{n}_l', (0, 0, 0))
        t.box(-2.3 - e, -.1, -2.3 - e, 4.6 + 2 * e, 8.2, 4.6 + 2 * e, ash_cloth)
        t.box(-2.35 + side * .1, .9, -2.95 - e, 4.6, 4.6, 1.0, PALE)
        k = t.part(f'knee_{n}_l', (side * .1, 6.4, -2.6), (0, 0, 45))
        k.box(-1.6, -1.6, -.9, 3.2, 3.2, 1.2, OLD_BRASS)
        t.part(f'tasset_{n}_l', (side * 2.5, -.6, 0), (0, 0, -side * 9)).box(-.5, 0, -2.5, 1.0, 3.0, 5.0, PALE).box(-.4, 2.8, -2.2, .8, 2.4, 4.4, OLD_BRASS)
        f = leg.part(f'boot_{n}_f', (0, 0, 0))
        f.box(-2.55 - e, 6.2, -2.55 - e, 5.1 + 2 * e, 5.0, 5.1 + 2 * e, crack(PALE, 47, (255, 164, 60)))
        f.box(-2.75 - e, 5.6, -2.75 - e, 5.5 + 2 * e, .9, 5.5 + 2 * e, OLD_BRASS)
        f.box(-2.65 - e, 10.4, -3.7, 5.3 + 2 * e, 1.75, 6.4, OLD_BRASS)
        f.part(f'toe_{n}_f', (0, 10.6, -3.6), (12, 0, 0)).box(-2.1, 0, -1.4, 4.2, 1.5, 1.8, PALE)
        w = f.part(f'wing_{n}_f', (side * 2.7, 7.4, .6), (24, 0, side * 10))
        w.box(-.25, -2.6, 0, .5, 3.0, 1.2, BRASS).box(-.25, -1.4, 1.1, .5, 2.2, 1.0, OLD_BRASS)
    m.build()


# ==== the armour of Darkness ======================================================================================
def dusk():
    m = Model('dusk_armor', (128, 128))
    head, _, body, ra, la, rl, ll = limbs(m)

    h = head.part('hood_h', (0, 0, 0))
    h.box(-4.9, -8.9, -4.8, 9.8, 9.2, 9.8, hood)
    h.part('peak_h', (0, -8.9, -4.6), (14, 0, 0)).box(-4.4, -.5, -1.7, 8.8, 1.7, 3.2, rag)
    h.part('crown_h', (0, -9.0, 1), (-8, 0, 0)).box(-3.6, -1.1, -4.2, 7.2, 1.7, 7.4, rag)
    t = h.part('tail_h', (0, -7.8, 4.6), (22, 0, 0)).box(-3.4, -.6, -.6, 6.8, 5.4, 2.6, rag)
    t.part('tail_end_h', (0, 4.6, .4), (-14, 0, 0)).box(-2.4, 0, -.2, 4.8, 5.6, 1.8, rag)
    # the lower half of the face behind black iron, the eyes stay the wearer's own
    k = h.part('mask_h', (0, -2.9, -4.9), (0, 0, 0))
    k.part('jaw_r_h', (0, 0, 0), (0, 13, 0)).box(-4.4, 0, -.8, 4.4, 3.3, 1.0, IRON)
    k.part('jaw_l_h', (0, 0, 0), (0, -13, 0)).box(0, 0, -.8, 4.4, 3.3, 1.0, IRON)
    for i, x in enumerate((-3.2, -1.9, -.65, .65, 1.9, 3.2)):
        k.part(f'fang{i}_h', (x, .4, -.9 + abs(x) * .23), (-8, 0, -x * 2.5)).box(-.35, 0, -.4, .7, 3.6 - abs(x) * .32, .6, thorn)
    # two horns, the left one is broken
    a = h.part('horn_r_h', (-3.9, -7.2, -2.2), (-14, 0, -46)).box(-1.2, -3.8, -1.2, 2.4, 4.4, 2.4, BLACK_IRON)
    a = a.part('horn_r2_h', (0, -3.6, 0), (-16, 0, 26)).box(-.9, -4.0, -.9, 1.8, 4.3, 1.8, IRON)
    a = a.part('horn_r3_h', (0, -3.8, 0), (-14, 0, 24)).box(-.5, -2.8, -.5, 1.0, 3.0, 1.0, thorn)
    a.part('horn_r4_h', (0, -2.6, 0), (-16, 0, 14)).box(-.28, -2.0, -.28, .56, 2.2, .56, thorn)
    a = h.part('horn_l_h', (3.9, -7.2, -2.2), (-14, 0, 46)).box(-1.2, -3.8, -1.2, 2.4, 4.4, 2.4, BLACK_IRON)
    a.part('horn_l2_h', (0, -3.6, 0), (-22, 0, -24)).box(-.7, -1.1, -.7, 1.4, 1.5, 1.4, thorn).box(-.6, -1.8, -.1, .5, .9, .6, thorn)

    c = body.part('coat_c', (0, 0, 0))
    c.box(-4.45, -.3, -2.45, 8.9, 11.9, 4.9, hide)
    c.part('eye_c', (0, 3.7, -2.9), (0, 0, 0)).box(-1.9, -1.7, -.6, 3.8, 3.4, 1.0, eye)
    # ribs come round from the back and do not quite close over the eye
    for i, (y, reach, drop) in enumerate(((.4, 4.2, 12), (2.5, 2.9, 5), (5.1, 2.9, -8), (7.2, 3.9, -14))):
        for side in (-1, 1):
            n = f'rib{i}{"r" if side < 0 else "l"}'
            r = c.part(n + '_c', (side * 4.7, y, 2.6), (0, 0, 0)).box(-.5, 0, -5.4, 1.0, 1.2, 5.6, BLACK_IRON)
            r = r.part(n + 'f_c', (0, .6, -5.2), (0, side * 10, side * drop))
            r.box(-.5 if side < 0 else .5 - reach, -.65, -.6, reach, 1.3, 1.1, IRON)
            r.part(n + 't_c', (-side * (reach - .5), 0, 0), (0, side * 16, side * drop * .6)).box(-.1 if side < 0 else -1.3, -.4, -.45, 1.4, .8, .8, thorn)
    for i in range(5):
        c.part(f'spine{i}_c', (0, .6 + i * 2.1, 2.5), (-30, 0, 0)).box(-.8, -.6, 0, 1.6, 1.5, 1.6 - i * .1, BLACK_IRON).box(-.3, -.3, 1.4, .6, .6, 1.5 - i * .2, thorn)
    c.part('scarf_c', (0, -.4, 0), (0, 0, 0)).box(-5.0, -1.3, -3.2, 10.0, 2.0, 6.6, rag)
    # two torn halves of a cloak
    for side in (-1, 1):
        n = 'r' if side < 0 else 'l'
        q = c.part(f'cloak_{n}_c', (side * 2.7, .4, 3.0), (6, 0, side * -3)).box(-2.6, 0, 0, 5.2, 8.4, .4, rag)
        q.part(f'cloak_{n}_end_c', (0, 8.3, 0), (4, 0, side * -2)).box(-2.5, 0, .02, 5.0, 10.6 if side < 0 else 8.4, .36, rag)

    for side, arm in ((-1, ra), (1, la)):
        n = 'r' if side < 0 else 'l'
        x0 = -3.35 if side < 0 else -1.35
        a = arm.part(f'sleeve_{n}_c', (0, 0, 0))
        a.box(x0, -2.3, -2.35, 4.7, 7.4, 4.7, hide)
        a.box(x0 - .12, 4.9, -2.47, 4.94, 3.8, 4.94, wraps)
        a.part(f'bracer_{n}_c', (side * 2.6 if side > 0 else -2.6 - .8, 4.4, 0)).box(-.5, 0, -2.1, 1.0, 4.6, 4.2, IRON)
        for j in range(3):
            a.part(f'hook_{n}{j}_c', (side * 3.3 + (.3 if side > 0 else -.4), 5.0 + j * 1.4, 1.2), (42, 0, side * 14)).box(-.35, -2.0 + j * .3, -.35, .7, 2.3 - j * .3, .7, thorn)
        a.box(x0 - .1, 8.6, -2.45, 4.9, 1.3, 4.9, BLACK_IRON)
        if side < 0:      # layers of rags on the right shoulder
            s = a.part('mantle_c', (-1, -2.6, 0), (0, 0, -16))
            s.box(-3.4, -.6, -3.0, 5.6, 1.8, 6.0, rag)
            s.part('mantle_end_c', (-2.6, .9, 0), (0, 0, 8)).box(-1.0, 0, -3.2, 2.2, 5.2, 6.4, rag)
        else:             # three claws grow out of the left one
            s = a.part('claws_c', (1, -2.5, 0), (0, 0, 14))
            s.box(-2.2, -.9, -2.9, 5.4, 2.0, 5.8, BLACK_IRON)
            s.box(-.6, .9, -2.7, 4.3, 1.8, 5.4, IRON)
            for j, z in enumerate((-1.9, 0, 1.9)):
                q = s.part(f'claw{j}_c', (1.6, -.7, z), (z * -9, 0, 34)).box(-.6, -2.6, -.6, 1.2, 2.8, 1.2, BLACK_IRON)
                q.part(f'claw{j}t_c', (0, -2.4, 0), (0, 0, -46)).box(-.4, -2.4, -.4, .8, 2.6, .8, thorn)

    b = body.part('sash_l', (0, 0, 0))
    b.box(-4.6, 10.4, -2.65, 9.2, 1.7, 5.3, wraps)
    b.part('clasp_l', (-1.6, 11.2, -2.9), (0, 0, 30)).box(-1.4, -.5, -.4, 2.8, 1.0, .7, IRON).box(-.4, -1.4, -.5, .8, 2.8, .7, thorn)
    b.part('front_end_l', (-1.5, 12, -2.8), (-3, 0, 4)).box(-1.7, 0, -.2, 3.4, 8.0, .35, rag)
    b.part('front2_end_l', (1.7, 12, -2.7), (-2, 0, -5)).box(-1.5, 0, -.2, 3.0, 5.6, .35, rag)
    for side, leg in ((-1, rl), (1, ll)):
        n, e = ('r', 0) if side < 0 else ('l', .06)
        t = leg.part(f'leg_{n}_l', (0, 0, 0))
        t.box(-2.3 - e, -.1, -2.3 - e, 4.6 + 2 * e, 8.6, 4.6 + 2 * e, hide)
        t.box(-2.42 - e, 3.0, -2.42 - e, 4.84 + 2 * e, 1.7, 4.84 + 2 * e, wraps)
        t.part(f'hip_{n}_end_l', (side * 2.5, -.4, 0), (0, 0, -side * 7)).box(-.25, 0, -2.5, .5, 7.0, 5.0, rag)
        k = t.part(f'kneecap_{n}_l', (side * .1, 5.9, -2.5), (-14, 0, 0)).box(-1.7, -1.4, -.7, 3.4, 2.8, 1.0, IRON)
        k.part(f'kneethorn_{n}_l', (0, -.6, -.6), (38, 0, 0)).box(-.4, -2.0, -.4, .8, 2.2, .8, thorn)
        f = leg.part(f'shoe_{n}_f', (0, 0, 0))
        f.box(-2.5 - e, 6.6, -2.5 - e, 5.0 + 2 * e, 4.6, 5.0 + 2 * e, wraps)
        f.box(-2.62 - e, 6.0, -2.62 - e, 5.24 + 2 * e, 1.1, 5.24 + 2 * e, BLACK_IRON)
        f.box(-2.6 - e, 10.5, -3.2, 5.2 + 2 * e, 1.65, 5.9, hide)
        for j, x in enumerate((-1.5, 0, 1.5)):
            f.part(f'toe_{n}{j}_f', (x, 11.2, -3.0), (0, -x * 8, 0)).box(-.55, -.6, -1.6 - (j == 1) * .5, 1.1, 1.5, 1.8 + (j == 1) * .5, IRON)
        f.part(f'spur_{n}_f', (0, 9.6, 2.5), (-58, 0, 0)).box(-.45, -2.4, -.45, .9, 2.6, .9, thorn)
    m.build()


if __name__ == '__main__':
    dawn()
    dusk()
