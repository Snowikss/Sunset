"""What a Keeper wears for the first path ever chosen: a small thing over any clothes or armour, one for each path.
Run: python3 tools/models/garb.py. Preview: tools/preview/run.sh <folder> garb_all,garb_light,garb_shadow,garb_keeper,garb_binder
The slot icon of the Star of crossroads: tools/preview/run.sh <folder> star_icon, then python3 tools/models/garb.py <folder>

Only the body and the arms carry parts, so helmets and boots stay free. The names that start with "sway" hang loose and
move with the steps, see client/model/PathGarb."""
import numpy as np
import os, sys
from PIL import Image
from kit import Model, noise, grain, ramp
from shard_armor import BRASS, OLD_BRASS, IRON, ember, line

Z3 = lambda n: np.zeros((n, 3))
FULL = lambda px: np.full(len(px.p), 255.)


def weave(px, seed, *stops):
    """Thick cloth: threads, long folds, a worn edge."""
    n = noise(px.p * (1, .35, 1), .8, seed)
    fold = .5 + .5 * np.sin(px.p[:, 0] * 1.9 + noise(px.p, .22, seed + 1) * 4)
    thread = ((np.floor(px.u * 2) + np.floor(px.v * 2)) % 2) * .07
    rgb = ramp(.14 + n * .42 + fold * .26 + thread, *stops)
    rgb[(px.edge < .5) & (grain(px.p, seed) > .7)] *= .72
    return rgb


def bare(px, a, name, keep):
    """The thin sides and the underside of a torn end: without this they stay in the air as a wire frame."""
    if name in px.part: a[(px.face in ('up', 'down')) | (px.fv > keep)] = 0
    return a


# ==== the bearer of light: half a cape on the left shoulder, burnt along the hem ====================================
PALE_CLOTH = ((132, 108, 84), (184, 162, 130), (220, 204, 172), (246, 236, 212))


def cape(px):
    rgb, a, glow = weave(px, 11, *PALE_CLOTH), FULL(px), Z3(len(px.p))
    if px.face in ('up', 'down') or min(px.w, px.h) < 1: return rgb, bare(px, a, 'sway', .8), glow
    band = np.abs(px.u - 1.0) < .3
    rgb[band] = (206, 138, 52)
    if px.part.startswith('sway'):
        end = .82 + .18 * noise(px.p * (1.5, 0, 1.5), 1, 5)
        gone, hot = px.fv > end, (px.fv > end - .07) & (px.fv <= end)
        rgb[(px.fv > end - .24) & ~gone] *= .40
        rgb[hot] = (232, 110, 32); glow[hot] = (214, 92, 24)
        a[gone] = 0
        # a small sun, stitched
        d = np.hypot(px.u - px.w / 2, px.v - 3.2)
        t = np.arctan2(px.v - 3.2, px.u - px.w / 2)
        sun = (d < 1.0) | ((d > 1.4) & (d < 2.4) & (np.cos(t * 8) > .45))
        if px.w > 4.5:
            rgb[sun] = (238, 176, 78); glow[sun] = (92, 52, 12)
    return rgb, a, glow


def light():
    m = Model('garb_light', (64, 64))
    r = m.root
    body, la = r.part('body', (0, 0, 0)), r.part('left_arm', (5, 2, 0))
    body.part('collar', (0, 0, 0)).box(-4.5, -1.0, -2.7, 9.0, 1.7, 5.4, cape)
    body.part('fold', (0, .4, -2.6), (0, 0, 10)).box(-4.2, -.5, -.45, 8.6, 1.5, .6, cape)
    body.part('sway_back', (1.4, .3, 2.6), (5, 0, -2)).box(-3.5, 0, 0, 7, 10.5, .5, cape)
    body.part('sway_front', (2.9, .5, -2.9), (-3, 0, -3)).box(-2, 0, -.2, 4, 6.5, .5, cape)
    s = la.part('cap', (0, -2.2, 0), (0, 0, 8))
    s.box(-1.6, -.7, -2.8, 5.2, 1.3, 5.6, cape)
    s.part('sway_side', (3.4, .3, 0), (0, 0, -7)).box(-.2, 0, -2.75, .5, 6.5, 5.5, cape)
    c = body.part('clasp', (-2.6, 1.0, -3.2), (0, 0, 0))
    c.part('clasp_heart', (0, 0, 0), (0, 0, 45)).box(-.8, -.8, -.45, 1.6, 1.6, .7, ember)
    for i in range(6): c.part(f'clasp{i}', (0, 0, 0), (0, 0, i * 60)).box(-.45, -2.1, -.2, .9, 1.1, .5, BRASS)
    for i in range(6): c.part(f'rim{i}', (0, 0, 0), (0, 0, i * 60 + 30)).box(-.8, -1.35, -.3, 1.6, .5, .6, OLD_BRASS)
    m.build()


# ==== the one of the shadows: a long torn scarf ====================================================================
NIGHT_CLOTH = ((16, 11, 26), (38, 27, 58), (68, 49, 98), (104, 80, 142))


def scarf(px):
    rgb, a, glow = weave(px, 21, *NIGHT_CLOTH), FULL(px), Z3(len(px.p))
    if px.face in ('up', 'down') or min(px.w, px.h) < 1: return rgb, bare(px, a, '_end', .5), glow
    stitch = (np.abs(px.v % 2.4 - 1.2) < .3) & (np.floor(px.u * 1) % 2 == 0) & (px.edge > .4)
    if px.part.startswith(('sway', 'tail')): stitch = (np.minimum(px.u, px.w - px.u) > .5) & (np.minimum(px.u, px.w - px.u) < 1.0) & (np.floor(px.v * 2) % 4 == 0)
    rgb[stitch] = (104, 62, 156); glow[stitch] = (34, 12, 62)
    if px.part.endswith('_end'):
        gone = px.v > px.h * (.50 + .58 * noise(px.p * (1.3, 0, 1.3), 1, 31 + px.seed))
        a[gone] = 0
        near = (px.v > px.h * .35) & ~gone
        rgb[near] *= .7
    return rgb, a, glow


def shadow():
    m = Model('garb_shadow', (64, 64))
    b = m.root.part('body', (0, 0, 0))
    b.part('wrap1', (0, -.1, 0), (4, 0, -3)).box(-4.5, -1.7, -3.0, 9.0, 1.7, 6.0, scarf)
    b.part('wrap2', (0, .9, 0), (-5, 0, 4)).box(-4.8, -1.0, -3.2, 9.6, 1.8, 6.3, scarf)
    b.part('knot', (2.7, .8, 3.0), (0, 0, 20)).box(-1.3, -1.2, -.4, 2.6, 2.4, 1.3, scarf)
    b.part('drop', (-1.2, 1.4, -3.1), (-4, 0, 9)).box(-1.5, 0, -.2, 3, 3.5, .5, scarf).part('drop_end', (0, 3.5, 0), (3, 0, 3)).box(-1.5, 0, -.18, 3, 3, .5, scarf)
    for n, x, turn, w, h in (('a', 2.2, 7, 3.5, 5), ('b', 3.3, -9, 3, 4)):
        q = b.part(f'sway_{n}', (x, 1.2, 3.5 if n == 'a' else 3.9), (14, 0, turn)).box(-w / 2, 0, 0, w, h, .5, scarf)
        q = q.part(f'tail_{n}', (0, h - .1, 0), (7, 0, -turn * .6)).box(-w / 2, 0, .02, w, h, .5, scarf)
        q.part(f'tail_{n}_end', (0, h - .1, 0), (7, 0, -turn * .5)).box(-w / 2, 0, .04, w, h + 1.5, .5, scarf)
    p = b.part('pin', (-1.6, .9, -3.6), (0, 0, 28))
    p.box(-1.1, -.35, -.35, 2.2, .7, .5, IRON).box(-.35, -1.6, -.3, .7, 3.2, .45, IRON)
    m.build()


# ==== the Keeper of the Core: a stole with signs that glow ==========================================================
SLATE_CLOTH = ((22, 40, 50), (42, 72, 86), (72, 112, 124), (120, 160, 166))
SIGNS = ("01110 10001 10101 10001 01110", "00100 01010 10001 01010 00100", "10101 01110 11111 01110 10101", "11111 00100 01110 00100 11111")

CORE_SIGN = "00000100000 01000000010 00011111000 00110001100 00100100100 10101110101 00100100100 00110001100 00011111000 01000000010 00000100000"


def stole(px):
    rgb, a, glow = weave(px, 41, *SLATE_CLOTH), FULL(px), Z3(len(px.p))
    if px.face in ('up', 'down') or min(px.w, px.h) < 1: return rgb, a, glow
    if px.face in ('north', 'south') and px.part != 'collar':
        side = np.minimum(px.u, px.w - px.u)
        rgb[side < .5] = (196, 148, 74)
        if px.part == 'plate': k = [(px.w / 2, 3.2, -1)]
        else: k = [(px.w / 2, y, i + (px.box.o[0] > 0)) for i, y in enumerate(np.arange(1.9, px.h - 1, 3.4))]
        for x, y, i in k:
            s = (CORE_SIGN if i < 0 else SIGNS[int(i) % 4]).split()
            n = len(s)
            col, row = np.floor((px.u - x) * 2 + n / 2).astype(int), np.floor((px.v - y) * 2 + n / 2).astype(int)
            on = (col >= 0) & (col < n) & (row >= 0) & (row < n)
            on[on] = [s[q][c] == '1' for q, c in zip(row[on], col[on])]
            rgb[on] = (92, 164, 178); glow[on] = (14, 56, 66)
        if px.part.startswith('sway'):
            hem = px.v > px.h - 1.4
            rgb[hem] = np.where((np.floor(px.u[hem] * 2) % 2 == 0)[:, None], (214, 168, 90), (120, 82, 40))
            a[hem & (px.v > px.h - .9) & (np.floor(px.u * 2) % 2 == 1)] = 0
    return rgb, a, glow


def crystal(px):
    k = 1 - np.hypot(px.fu - .5, px.fv - .5)
    rgb = ramp(k * .9 + (grain(px.p, 3) - .5) * .2, (22, 92, 112), (70, 186, 204), (206, 252, 255))
    return rgb, FULL(px), rgb * .7


def keeper():
    m = Model('garb_keeper', (64, 64))
    b = m.root.part('body', (0, 0, 0))
    b.part('collar', (0, 0, 0)).box(-4.4, -1.1, -1.9, 8.8, 1.6, 4.7, stole)
    for side in (-1, 1):
        n = 'r' if side < 0 else 'l'
        s = b.part(f'strip_{n}', (side * 2.9, -.7, -2.75), (0, 0, side * 2.5)).box(-1.4 + side * .01, 0, -.25, 2.8, 11.4, .5, stole)
        s.part(f'sway_{n}', (0, 11.3, 0), (-3, 0, 0)).box(-1.4 + side * .01, 0, -.24, 2.8, 5.6, .46, stole)
    b.part('plate', (0, .2, 2.7), (3, 0, 0)).box(-3.4, 0, -.1, 6.8, 6.4, .5, stole)
    b.part('chain', (0, 2.5, -3.0), (0, 0, 0)).box(-2.0, -.3, -.3, 4.0, .6, .5, OLD_BRASS)
    c = b.part('gem', (0, 2.6, -3.5), (0, 0, 0))
    c.part('stone', (0, 0, 0), (0, 0, 45)).box(-.95, -.95, -.6, 1.9, 1.9, 1.0, crystal)
    for i in range(6): c.part(f'mount{i}', (0, 0, 0), (0, 0, i * 60)).box(-.95, -1.8, -.3, 1.9, .6, .7, BRASS)
    m.build()


# ==== the binder: a woven strap with keepsakes of those who walk along ==============================================
MOSS_CLOTH = ((36, 48, 26), (66, 86, 42), (104, 128, 62), (156, 174, 96))


def strap(px):
    """Three strands, plaited."""
    along = px.v if px.h > px.w else px.u
    across = px.u if px.h > px.w else px.v
    k = np.stack([np.abs(across - min(px.w, px.h) * (.5 + .34 * np.sin(along * 1.5 + i * 2.094))) for i in range(3)])
    who = k.argmin(0)
    rgb = np.array([(126, 150, 74), (168, 128, 74), (84, 108, 58)], float)[who]
    rgb *= (1.12 - k.min(0) * .75)[:, None] * (.86 + .28 * grain(px.p, 6))[:, None]
    return rgb, FULL(px)


def moss(px):
    rgb, a = weave(px, 61, *MOSS_CLOTH), FULL(px)
    if px.part == 'fringe':
        if px.face in ('up', 'down'): a[:] = 0
        gone = px.v > px.h * (.6 + .5 * noise(px.p * (1.8, 0, 1.8), 1, 65))
        a[gone & (px.face not in ('up', 'down'))] = 0
    return rgb, a


def leather(px):
    rgb = ramp(.2 + noise(px.p, .8, 71) * .6, (58, 34, 20), (102, 64, 36), (148, 100, 58))
    seam = np.abs(px.edge - .75) < .26
    rgb[seam & (np.floor((px.u + px.v) * 2) % 2 == 0)] = (206, 170, 108)
    if px.face == 'north' and px.w > 2.6:       # the print of a paw
        paw = ('10101', '00000', '01110', '11111', '01110')
        col, row = np.floor(px.u * 2).astype(int) - 1, np.floor(px.v * 2).astype(int) - 1
        on = (col >= 0) & (col < 5) & (row >= 0) & (row < 5)
        on[on] = [paw[q][c] == '1' for q, c in zip(row[on], col[on])]
        rgb[on] = (226, 206, 150)
    return rgb, FULL(px)


def feather(px):
    k = np.abs(px.fu - .5) * 2
    rgb = ramp(1 - px.fv * .9 + (grain(px.p, 9) - .5) * .2, (62, 54, 48), (186, 172, 146), (240, 232, 208))
    rgb[k < .25] = (120, 98, 70)
    a = FULL(px)
    a[k > np.sqrt(np.clip(1.05 - (px.fv * 1.02) ** 3, 0, 1)) + .02] = 0
    return rgb, a


def firefly(px):
    c = 1 - np.hypot(px.fu - .5, px.fv - .5) * 1.2
    rgb = ramp(c, (92, 134, 40), (182, 230, 96), (246, 255, 206))
    return rgb, FULL(px), rgb * .85


def binder():
    m = Model('garb_binder', (64, 64))
    b = m.root.part('body', (0, 0, 0))
    b.part('ruff', (0, 0, 0)).box(-4.5, -1.1, -2.8, 9.0, 1.6, 5.6, moss)
    b.part('fringe', (0, .4, 0)).box(-4.5, 0, -3, 9, 2.5, 6, moss, .1)
    for z, n in ((-2.75, 'front'), (2.45, 'back')):
        s = 1 if n == 'front' else 1
        b.part(f'strap_{n}', (0, 5.6, z), (0, 0, -37 * s)).box(-1.0, -7.0, -.25, 2.0, 14.2, .6, strap)
    b.part('rope', (0, 10.4, 0), (0, 0, 2)).box(-4.4, -.5, -2.5, 8.8, 1.3, 5.0, strap)
    b.part('badge', (.4, 4.9, -3.2), (0, 0, -8)).box(-1.6, -1.7, -.3, 3.2, 3.4, .6, leather)
    p = b.part('sway_pouch', (4.5, 10.6, -.4), (0, 0, -6))
    p.box(-.3, 0, -1.7, 1.7, 3.4, 3.4, leather)
    l = b.part('sway_lamp', (-3.0, 11.0, -2.9), (-4, 0, 4)).box(-.15, 0, -.15, .3, 1.4, .3, OLD_BRASS)
    l.part('lamp', (0, 1.4, 0)).box(-.9, 0, -.9, 1.8, .5, 1.8, BRASS).box(-.65, .5, -.65, 1.3, 1.6, 1.3, firefly).box(-.9, 2.1, -.9, 1.8, .4, 1.8, OLD_BRASS)
    for i, (x, t, h) in enumerate(((2.2, -12, 5.0), (3.2, -22, 4.2))):
        b.part(f'sway_feather{i}', (x, 10.9, -2.95 - i * .1), (-4, 0, t)).box(-.8, 0, -.1, 1.6, h, .2, feather)
    m.build()


if __name__ == '__main__':
    if len(sys.argv) > 1:
        from lanterns import save_icon, shrink
        save_icon('crossroads_star', *shrink(np.asarray(Image.open(os.path.join(sys.argv[1], 'star_icon.png')).convert('RGBA')), (34, 20, 18)))
    else:
        light(); shadow(); keeper(); binder()
