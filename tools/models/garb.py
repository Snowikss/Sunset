"""What a player of each class wears over any clothes or armour: a mantle, shoulders, bracers, a parted skirt, and something
large and alive behind the back.
Run: python3 tools/models/garb.py. Preview: tools/preview/run.sh <folder> garb_all,garb_light,garb_shadow,garb_keeper,garb_binder
The slot icon of the Star of crossroads: tools/preview/run.sh <folder> star_icon, then python3 tools/models/garb.py <folder>

Only the body and the arms carry parts, so helmets and boots stay free and the player's own skin is seen. Every part that
moves by itself (cloth, rings, flames, blades) is listed by its name in client/model/PathGarb."""
import numpy as np
import os, sys
from PIL import Image
from kit import Model, noise, grain, ramp
from shard_armor import BRASS, OLD_BRASS, PALE, IRON, BLACK_IRON, ember, line, plate

Z3 = lambda n: np.zeros((n, 3))
FULL = lambda px: np.full(len(px.p), 255.)


def weave(px, seed, *stops):
    """Thick cloth: threads, long folds, a worn edge."""
    n = noise(px.p * (1, .35, 1), .8, seed)
    fold = .5 + .5 * np.sin(px.p[:, 0] * 1.9 + noise(px.p, .22, seed + 1) * 4)
    thread = ((np.floor(px.u * 2) + np.floor(px.v * 2)) % 2) * .07
    rgb = ramp(.14 + n * .42 + fold * .26 + thread, *stops)
    rgb[(np.minimum(px.u, px.w - px.u) < .5) & (grain(px.p, seed) > .7)] *= .72
    return rgb


def bare(px, a, *names):
    """The thin sides of a torn cloth are left out: they would stay in the air as a wire frame."""
    if px.part.startswith(names): a[:] = 0
    return a


# ==== shared shapes ================================================================================================
SIDES = ((-1, 'r'), (1, 'l'))


def limbs(r):
    """The arms: part, which way is outward, letter."""
    return [(r.part('right_arm', (-5, 2, 0)), -1, 'r'), (r.part('left_arm', (5, 2, 0)), 1, 'l')]


def out(part, s, x, y, z, w, h, d, mat, grow=0.0):
    """A box whose x is counted outward from the pivot of the arm."""
    return part.box(x if s > 0 else -x - w, y, z, w, h, d, mat, grow)


def ring(parent, name, pos, rot, radius, n, wide, deep, mat, skip=()):
    """A ring of n bars round z; it turns as one part."""
    q = parent.part(name, pos, rot)
    long = 2 * (radius + wide / 2) * np.tan(np.pi / n) + .04
    for i in range(n):
        if i not in skip: q.part(f'{name}_{i}', (0, 0, 0), (0, 0, i * 360 / n)).box(-long / 2, -radius - wide / 2, -deep / 2 + (i % 2) * .02, long, wide, deep, mat)
    return q


def skirt(b, mat, front, side, back, y=11.0, wide=3.9, gap=2.45):
    """Six panels round the legs; each one follows its own leg, so nothing pokes through."""
    for s, n in SIDES:
        if front: b.part(f'skirt_front_{n}', (s * gap, y, -2.75), (-3, 0, -s * 3)).box(-wide / 2, 0, -.25, wide, front, .5, mat)
        if side: b.part(f'skirt_side_{n}', (s * 4.45, y - .05, 0), (0, 0, -s * 6)).box(-.25, 0, -2.6, .5, side, 5.2, mat)
        if back: b.part(f'skirt_back_{n}', (s * 2.2, y, 2.75), (3, 0, -s * 2)).box(-2.2, 0, -.25 + s * .02, 4.4, back, .5, mat)


def picture(px, rows, cx, cy, scale=2):
    """Where the '1' of a small pixel picture falls."""
    rows = rows.split()
    h, w = len(rows), len(rows[0])
    col, row = np.floor((px.u - cx) * scale + w / 2).astype(int), np.floor((px.v - cy) * scale + h / 2).astype(int)
    on = (col >= 0) & (col < w) & (row >= 0) & (row < h)
    on[on] = [rows[q][c] == '1' for q, c in zip(row[on], col[on])]
    return on


def broad(px):
    """A wide face of a thin panel; the thin sides of cloth are left out."""
    return min(px.w, px.h) >= 1 and px.face not in ('up', 'down')


def cracked(base, seed, colour, glow_colour, much=.40):
    """A plate with thin living cracks."""
    def f(px):
        rgb, a = base(px)[:2]
        glow = Z3(len(px.p))
        k = line(px.p, .30, seed)
        on = (k < .32) & (px.edge > .5) & (noise(px.p, .4, seed + 1) > much)
        near = (k < .9) & (px.edge > .5) & (noise(px.p, .4, seed + 1) > much)
        rgb[near] *= .62
        rgb[on] = colour
        glow[on] = glow_colour
        return rgb, a, glow
    return f


def gemstone(low, mid, high, power=.8):
    def f(px):
        k = 1 - np.hypot(px.fu - .5, px.fv - .5)
        facet = np.where(px.fu + px.fv * .6 < .8, .10, -.26) + (px.face in ('down', 'west')) * .10 - (px.edge < .5) * .22
        rgb = ramp(k * .62 + facet + (grain(px.p, 3) - .5) * .12, low, mid, high)
        return rgb, FULL(px), rgb * power
    return f


def blade(low, high, edge, glow_edge, root=.0, tip=1.0, both=False):
    """A long flat blade that narrows to a point upward; its edges are lit."""
    def f(px):
        rgb = ramp(px.fv * .7 + noise(px.p, .7, 91) * .3, high, low)
        a, glow = FULL(px), Z3(len(px.p))
        if min(px.w, px.h) < .7 or px.face in ('up', 'down'):
            a[:] = 0
            return rgb, a, glow
        half = np.clip(px.fv * 1.9 + .06, 0, 1) * tip
        if both: half = np.minimum(half, np.clip((1 - px.fv) * 3.2 + .10, 0, 1))
        k = np.abs(px.fu - .5) * 2
        gone = k > half + .01
        rim = ((half - k) * px.w / 2 < .52) & ~gone
        ridge = np.abs(px.u - px.w / 2) < .3
        rgb[ridge] *= 1.35
        rgb[rim] = edge
        glow[rim] = glow_edge
        a[gone] = 0
        return rgb, a, glow
    return f


# ==== the Keeper of the Core: robes of the order, a small Core on the chest, rings of the great machine behind the head =
SLATE = ((13, 24, 38), (26, 46, 66), (44, 74, 98), (82, 122, 146))
GOLD_LINE, CYAN, CYAN_GLOW = (214, 164, 80), (150, 238, 252), (52, 158, 186)
SIGNS = ("01110 10001 10101 10001 01110", "00100 01010 10001 01010 00100", "10101 01110 11111 01110 10101", "11111 00100 01110 00100 11111")
CORE_SIGN = "00000100000 01000000010 00011111000 00110001100 00100100100 10101110101 00100100100 00110001100 00011111000 01000000010 00000100000"
ASH_STONE = plate([(54, 54, 62), (98, 98, 106), (144, 142, 146), (186, 182, 180), (224, 218, 208)], 81, (240, 228, 200), .82, (96, 92, 96))
KEEPER_STONE = cracked(ASH_STONE, 84, CYAN, (70, 200, 226), .34)
CRYSTAL = gemstone((24, 110, 146), (84, 208, 234), (232, 255, 255), .85)


def robe(px):
    """Dark slate cloth, a double brass border, signs of the Core that glow."""
    rgb, a, glow = weave(px, 41, *SLATE), FULL(px), Z3(len(px.p))
    if not broad(px): return rgb * .8, a, glow
    side = np.minimum(px.u, px.w - px.u)
    hem = px.h - px.v
    long = px.part.startswith('skirt') or px.part.startswith('stole')
    rgb[side < .5] = GOLD_LINE
    rgb[(side >= 1.0) & (side < 1.5) & (np.floor(px.v * 2) % 3 != 0)] = (128, 92, 48)
    if long:
        rgb[(hem < 2.0) & (hem >= 1.5)] = GOLD_LINE
        rgb[hem < 1.5] = np.where((np.floor(px.u[hem < 1.5] * 2) % 2 == 0)[:, None], (226, 180, 98), (92, 62, 34))
        a[(hem < .9) & (np.floor(px.u * 2) % 2 == 1)] = 0
        # one sign above the hem; higher up only its faint stitching
        signs = [y for y in np.arange(px.h - 4.1, 1.8, -3.4)]
        for n, y in enumerate(signs):
            on = picture(px, SIGNS[(n + px.seed) % 4], px.w / 2, y)
            rgb[on] = CYAN if n == 0 else (66, 112, 138)
            if n == 0: glow[on] = CYAN_GLOW
    else:
        rgb[(hem < .5)] = GOLD_LINE
    return rgb, a, glow


def spine(px):
    """The great sign of the Core on the back."""
    rgb, a, glow = robe(px)
    if px.face == 'south':
        on = picture(px, CORE_SIGN, px.w / 2, px.h / 2 + .4)
        rgb[on], glow[on] = CYAN, CYAN_GLOW
    return rgb, a, glow


def orbit(px):
    """Brass of the great machine: marks along the ring and a thread of light in its groove."""
    rgb, a = BRASS(px)[:2]
    glow = Z3(len(px.p))
    if px.face in ('north', 'south'):
        mid = np.abs(px.v - px.h / 2) < .3
        rgb[mid], glow[mid] = CYAN, (60, 176, 204)
        tick = (np.floor(px.u * 2) % 3 == 0) & ~mid
        rgb[tick] = (86, 54, 28)
    return rgb, a, glow


def keeper():
    m = Model('garb_keeper', (128, 128))
    b = m.root.part('body', (0, 0, 0))
    # the mantle and a high collar open in front
    b.part('mantle', (0, 0, 0)).box(-4.7, -.5, -2.75, 9.4, 3.4, 5.5, robe).box(-3.4, 2.7, 2.35, 6.8, 7.2, .5, spine)
    b.part('collar_back', (0, .2, 3.2), (-14, 0, 0)).box(-4.6, -4.6, 0, 9.2, 4.8, .7, robe)
    for s, n in SIDES:
        c = b.part(f'collar_{n}', (s * 4.7, .2, .6), (0, 0, s * 14))
        c.box(-.35, -3.8, -2.4, .7, 4.0, 5.2, robe)
        c.part(f'collar_edge_{n}', (0, -3.8, -2.4), (0, 0, 0)).box(-.45, -.5, -.3, .9, 4.4, .7, BRASS)
        # the stole falls from the shoulders to the knees
        b.part(f'stole_{n}', (s * 3.2, .2, -3.05), (0, 0, s * 4)).box(-1.4, 0, -.3 + s * .01, 2.8, 10.6, .6, robe)
        b.part(f'chain_{n}', (s * 2.0, 3.0, -3.45), (0, 0, s * 24)).box(-1.9, -.25, -.2, 3.8, .5, .4, OLD_BRASS)
    # the small Core: a round heart, its cage and a ring that turns round it
    c = b.part('heart', (0, 4.5, -3.9))
    c.part('heart_mount', (0, 0, .7)).box(-2.1, -2.1, 0, 4.2, 4.2, .6, OLD_BRASS)
    g = c.part('heart_stone', (0, 0, -.1))
    g.box(-1.3, -1.3, -.9, 2.6, 2.6, 1.8, CRYSTAL)
    g.part('heart_turned', (0, 0, 0), (0, 0, 45)).box(-1.3, -1.3, -1.15, 2.6, 2.6, 1.8, CRYSTAL)
    q = ring(c, 'heart_ring', (0, 0, -.1), (0, 0, 0), 2.45, 8, .7, 1.0, BRASS)
    for i in range(4): q.part(f'heart_tooth{i}', (0, 0, 0), (0, 0, i * 90)).box(-.4, -3.5, -.35, .8, 1.0, .7, BRASS)
    # the belt with the keys of the machine
    b.part('belt', (0, 10.3, 0)).box(-4.4, -.8, -2.6, 8.8, 1.7, 5.2, OLD_BRASS, .15)
    b.part('buckle', (0, 10.3, -3.0), (0, 0, 45)).box(-1.2, -1.2, -.3, 2.4, 2.4, .8, BRASS).box(-.6, -.6, -.6, 1.2, 1.2, .5, CRYSTAL)
    for i, (x, t, h) in enumerate(((3.1, -5, 3.2), (3.9, -14, 2.5))):
        b.part(f'sway_key{i}', (x, 11.1, -3.35 - i * .12), (0, 0, t)).box(-.2, 0, -.1, .4, h, .3, BRASS).box(-.7, 0, -.12, 1.4, 1.1, .3, OLD_BRASS).box(.1, h - .9, -.1, .8, .35, .3, BRASS)
    skirt(b, robe, 9.6, 8.4, 10.6)
    # the great rings behind the head: two that turn against each other, and splinters of the Core riding on them
    w = b.part('wheel', (0, -2.4, 6.0), (-6, 0, 0))
    big = ring(w, 'ring_big', (0, 0, 0), (0, 0, 0), 9.6, 20, 1.3, .8, orbit)
    for i in range(4):
        t = big.part(f'big_seat{i}', (0, 0, 0), (0, 0, i * 90 + 45))
        t.box(-1.3, -11.0, -.6, 2.6, 2.4, 1.2, OLD_BRASS)
        t.part(f'big_gem{i}', (0, -11.4, 0), (0, 0, 45)).box(-.85, -.85, -.8, 1.7, 1.7, 1.6, CRYSTAL)
        k = big.part(f'big_spike{i}', (0, 0, 0), (0, 0, i * 90))
        k.box(-.5, -12.4, -.3, 1.0, 2.4, .6, BRASS)
    small = ring(w, 'ring_small', (0, 0, -.9), (0, 0, 9), 7.3, 16, .9, .6, OLD_BRASS, (3, 4, 11, 12))
    for i in range(6): small.part(f'small_tick{i}', (0, 0, 0), (0, 0, i * 60 + 11)).box(-.35, -8.6, -.3, .7, 1.6, .6, BRASS)
    # splinters of the shell float above the shoulders
    for s, n in SIDES:
        f = b.part(f'hover_{n}', (s * 7.7, -5.2, .4), (0, 0, s * 16))
        f.box(-.9, -2.0, -.9, 1.8, 3.6, 1.8, CRYSTAL)
        f.part(f'hover_low_{n}', (0, 1.6, 0)).box(-.5, 0, -.5, 1.0, 1.5, 1.0, CRYSTAL).box(-.5, -5.0, -.5, 1.0, 1.4, 1.0, CRYSTAL)
        f.part(f'hover_band_{n}', (0, 0, 0)).box(-1.15, -.6, -1.15, 2.3, .7, 2.3, BRASS)
    for arm, s, n in limbs(m.root):
        p = arm.part(f'pauldron_{n}', (0, -1.6, 0), (0, 0, s * 10))
        out(p, s, -1.4, -1.3, -3.1, 5.6, 2.0, 6.2, KEEPER_STONE)
        out(p, s, -.6, -2.3, -2.3, 4.2, 1.2, 4.6, KEEPER_STONE)
        out(p, s, -1.7, .5, -3.35, 6.2, .7, 6.7, BRASS)
        out(p.part(f'plate_{n}', (s * 1.2, 1.1, 0), (0, 0, -s * 8)), s, -1.4, 0, -2.9, 4.6, 2.6, 5.8, KEEPER_STONE)
        out(p.part(f'plate_low_{n}', (s * 1.2, 3.3, 0), (0, 0, -s * 14)), s, -.6, 0, -2.6, 3.6, 2.0, 5.2, ASH_STONE)
        out(p, s, .8, -.6, -3.6, 1.8, 1.8, .7, CRYSTAL)
        out(arm, s, -1.45, 6.0, -2.45, 4.9, 3.2, 4.9, ASH_STONE)
        out(arm, s, -1.7, 5.5, -2.7, 5.4, .8, 5.4, BRASS)
        out(arm, s, -1.7, 8.9, -2.7, 5.4, .7, 5.4, BRASS)
        out(arm, s, 2.9, 6.6, -1.0, 1.0, 2.0, 2.0, CRYSTAL)
    m.build()


# ==== the bearer of light: the armour of a sun knight, blades of dawn behind the shoulders, live fire on them ========
PALE_CLOTH = ((158, 134, 112), (206, 190, 166), (236, 226, 206), (255, 250, 238))
SUN, SUN_GLOW = (250, 178, 66), (120, 66, 12)
WHITE_GOLD = plate([(150, 136, 122), (196, 184, 168), (228, 220, 206), (246, 241, 230), (255, 253, 246)], 101, (250, 200, 104), .90, (214, 158, 70))
SUN_GOLD = plate([(120, 72, 26), (186, 122, 44), (232, 172, 72), (252, 212, 116), (255, 240, 176)], 103, (255, 242, 184), .84, (140, 84, 30))
DAWN_BLADE = blade((196, 110, 34), (255, 204, 104), (255, 226, 140), (120, 74, 20), both=True)
LION = "0100000010 0110000110 0011111100 0111111110 1101111011 1111001111 0111111110 0010110100 0001111000 0000110000"
SUN_SIGN = "00000100000 01000100010 00100000100 00001110000 00011111000 11011111011 00011111000 00001110000 00100000100 01000100010 00000100000"


def flame(px):
    """A tongue of fire, white in the heart, open at the tip."""
    n = noise(px.p, 1.3, 105)
    k = np.abs(px.fu - .5) * 2
    rgb = ramp(px.fv * .85 + (1 - k) * .25 + (n - .5) * .5, (206, 62, 16), (250, 128, 30), (255, 206, 88), (255, 250, 214))
    a = FULL(px)
    if px.face in ('up', 'down'): a[:] = 0
    a[k > np.clip(px.fv * 2.4 + .10 + (n - .5) * .7, 0, 1.1)] = 0
    return rgb, a, rgb * .95


def dawn(px):
    """White cloth with a gold border; the long ends are burnt and still glow, a sun is stitched on the back."""
    rgb, a, glow = weave(px, 11, *PALE_CLOTH), FULL(px), Z3(len(px.p))
    if not broad(px): return rgb * .85, bare(px, a, 'skirt', 'cloak'), glow
    side = np.minimum(px.u, px.w - px.u)
    rgb[side < .5] = (206, 142, 58)
    rgb[(side >= 1.0) & (side < 1.5)] = (232, 186, 100)
    if px.part.startswith(('skirt', 'cloak_end')):
        end = .84 + .16 * noise(px.p * (1.5, 0, 1.5), 1, 5)
        gone, hot = px.fv > end, (px.fv > end - .05) & (px.fv <= end)
        rgb[(px.fv > end - .20) & ~gone] *= .45
        rgb[hot] = (248, 126, 36)
        glow[hot] = (232, 104, 26)
        a[gone] = 0
    if px.part == 'cloak' and px.face == 'south':
        on = picture(px, SUN_SIGN, px.w / 2, px.h / 2 + .5)
        rgb[on], glow[on] = SUN, SUN_GLOW
    if px.part.startswith('skirt_front'):
        on = picture(px, "00100 10101 01110 11111 01110 10101 00100", px.w / 2, px.h * .52)
        rgb[on], glow[on] = SUN, SUN_GLOW
    return rgb, a, glow


def lion(px):
    """The face of a lion on the shoulder; its eyes are lit."""
    rgb, a = SUN_GOLD(px)[:2]
    glow = Z3(len(px.p))
    if px.h > 4 and px.w > 4:
        on = picture(px, LION, px.w / 2, px.h / 2 + .1)
        rgb[~on & (px.edge > .5)] *= .52
        eyes = picture(px, "100001", px.w / 2, px.h / 2 - .4) & on
        rgb[eyes], glow[eyes] = (255, 246, 206), (255, 190, 80)
    return rgb, a, glow


def light():
    m = Model('garb_light', (128, 128))
    b = m.root.part('body', (0, 0, 0))
    b.part('gorget', (0, 0, 0)).box(-4.8, -.6, -2.9, 9.6, 2.2, 5.8, WHITE_GOLD).box(-4.3, -1.6, -2.4, 8.6, 1.2, 4.8, SUN_GOLD)
    b.part('plate_up', (0, 1.4, -2.7), (4, 0, 0)).box(-4.4, 0, -.7, 8.8, 4.2, 1.2, WHITE_GOLD)
    b.part('plate_mid', (0, 5.4, -2.6), (-3, 0, 0)).box(-3.7, 0, -.5, 7.4, 2.5, .9, SUN_GOLD)
    b.part('plate_low', (0, 7.7, -2.6), (-2, 0, 0)).box(-3.2, 0, -.45, 6.4, 2.3, .8, WHITE_GOLD)
    # a sun on the chest: rays that turn, a heart that breathes
    c = b.part('sun', (0, 4.0, -4.0))
    q = c.part('sun_rays', (0, 0, 0))
    for i in range(8):
        q.part(f'sun_ray{i}', (0, 0, 0), (0, 0, i * 45)).box(-.5, -3.3 - .5 * (i % 2 == 0), -.2 + (i % 2) * .05, 1.0, 1.9 + .5 * (i % 2 == 0), .5, SUN_GOLD)
    ring(c, 'sun_rim', (0, 0, -.1), (0, 0, 22.5), 1.75, 8, .6, .8, BRASS)
    g = c.part('sun_heart', (0, 0, -.2))
    g.box(-1.1, -1.1, -.7, 2.2, 2.2, 1.3, ember)
    g.part('sun_turned', (0, 0, 0), (0, 0, 45)).box(-1.1, -1.1, -.85, 2.2, 2.2, 1.3, ember)
    b.part('belt', (0, 10.4, 0)).box(-4.4, -.8, -2.6, 8.8, 1.6, 5.2, SUN_GOLD, .15)
    b.part('buckle', (0, 10.4, -3.1)).box(-1.5, -1.2, -.3, 3.0, 2.4, .6, WHITE_GOLD).box(-.7, -.6, -.5, 1.4, 1.2, .4, ember)
    skirt(b, dawn, 7.6, 7.8, 0)
    for s, n in SIDES: b.part(f'tasset_{n}', (s * 3.5, 10.9, -3.0), (-5, 0, -s * 9)).box(-1.7, 0, -.5, 3.4, 3.6, .7, WHITE_GOLD)
    k = b.part('cloak', (0, .3, 2.9), (5, 0, 0)).box(-4.9, 0, 0, 9.8, 11.0, .5, dawn)
    k.part('cloak_end', (0, 10.9, .02), (2, 0, 0)).box(-4.9, 0, 0, 9.8, 9.4, .46, dawn)
    # blades of dawn: a fan behind the shoulders, each floats by itself
    f = b.part('fan', (0, 1.6, 4.6), (-7, 0, 0))
    ring(f, 'fan_rim', (0, 0, 0), (0, 0, 0), 5.8, 16, .9, .7, SUN_GOLD, (6, 7, 8, 9, 10))
    for i in range(9):
        t = (i - 4) * 23
        long = (10.5, 8.0)[i % 2] - abs(i - 4) * .35
        f.part(f'blade_root{i}', (0, 0, (i % 2) * .5), (0, 0, t)).part(f'blade{i}', (0, -6.9, 0)).box(-(1.25, .95)[i % 2], -long, -.3, (2.5, 1.9)[i % 2], long, .6, DAWN_BLADE)
    for arm, s, n in limbs(m.root):
        p = arm.part(f'pauldron_{n}', (0, -1.7, 0), (0, 0, s * 9))
        out(p, s, -1.5, -1.4, -3.2, 5.8, 2.4, 6.4, WHITE_GOLD)
        out(p, s, -1.8, .9, -3.5, 6.4, .7, 7.0, SUN_GOLD)
        out(p.part(f'lion_{n}', (s * 4.2, .3, 0), (0, 0, -s * 12)), s, -.3, -1.2, -2.7, .9, 5.6, 5.4, lion)
        out(p.part(f'lame_{n}', (s * 1.0, 1.5, 0), (0, 0, -s * 8)), s, -1.2, 0, -2.8, 4.4, 2.2, 5.6, SUN_GOLD)
        # a bowl of living fire on the shoulder
        v = p.part(f'bowl_{n}', (s * 1.7, -1.4, 0), (0, 0, -s * 9))
        v.box(-1.3, -.7, -1.3, 2.6, .8, 2.6, SUN_GOLD).box(-1.9, -1.5, -1.9, 3.8, .9, 3.8, BRASS)
        for i, (x, z, w, h) in enumerate(((0, 0, 2.6, 5.0), (.7, .6, 1.8, 3.4), (-.7, -.6, 1.8, 3.8))):
            t = v.part(f'flame_{n}{i}', (x, -1.3, z), (0, i * 40, 0))
            t.box(-w / 2, -h, 0, w, h, .02, flame).box(0, -h, -w / 2, .02, h, w, flame)
        out(arm, s, -1.45, 5.6, -2.45, 4.9, 3.8, 4.9, WHITE_GOLD)
        out(arm, s, -1.7, 5.1, -2.7, 5.4, .8, 5.4, SUN_GOLD)
        out(arm, s, -1.7, 9.0, -2.7, 5.4, .7, 5.4, SUN_GOLD)
        out(arm, s, 3.2, 6.3, -.9, .7, 2.0, 1.8, ember)
    m.build()


# ==== the one of the shadows: a coat of torn night, a mantle of black feathers, broken wings of dark glass ============
NIGHT_CLOTH = ((9, 6, 16), (22, 15, 36), (42, 29, 64), (76, 56, 108))
VIOLET, VIOLET_GLOW = (150, 84, 232), (70, 24, 130)
DARK_GLASS = blade((14, 8, 26), (62, 34, 104), (138, 74, 220), (62, 20, 124), both=True)
NIGHT_IRON = cracked(BLACK_IRON, 118, VIOLET, (70, 24, 130), .52)
AMETHYST = gemstone((44, 14, 84), (150, 72, 232), (226, 180, 255), .45)


def night(px):
    """Torn cloth of the night: holes along the hem, a violet thread that smoulders in the tears."""
    rgb, a, glow = weave(px, 21, *NIGHT_CLOTH), FULL(px), Z3(len(px.p))
    if not broad(px): return rgb * .8, bare(px, a, 'skirt', 'tail'), glow
    side = np.minimum(px.u, px.w - px.u)
    seam = (side >= .5) & (side < 1.0) & (np.floor(px.v * 2) % 4 < 2)
    rgb[seam] = (104, 62, 156)
    if px.part.startswith(('skirt', 'tail', 'drop')):
        end = px.h * (.58 + .52 * noise(px.p * (1.2, 0, 1.2), 1, 31 + px.seed))
        gone, hot = px.v > end, (px.v > end - .55) & (px.v <= end)
        rgb[hot], glow[hot] = (146, 78, 214), (78, 26, 136)
        a[gone] = 0
        hole = (noise(px.p, .9, 37 + px.seed) > .80) & (px.fv > .35)
        a[hole] = 0
    return rgb, a, glow


def feather_dark(px):
    """A long black feather with a violet sheen at its tip."""
    k = np.abs(px.fu - .5) * 2
    rgb = ramp(px.fv * .5 + noise(px.p * (1, .3, 1), 1.2, 123) * .5, (10, 7, 18), (30, 21, 48), (72, 48, 108))
    rgb[k < .22] = (88, 66, 122)
    a, glow = FULL(px), Z3(len(px.p))
    if min(px.w, px.h) < .5 or px.face in ('up', 'down'):
        a[:] = 0
        return rgb, a, glow
    a[k > np.sqrt(np.clip(1.04 - px.fv ** 4, 0, 1)) + .04] = 0
    tip = (px.fv > .82) & (k < .5)
    rgb[tip], glow[tip] = (128, 72, 196), (52, 18, 96)
    return rgb, a, glow


def shade_eye(px):
    """The clasp: an eye with a slit."""
    rgb, a = BLACK_IRON(px)[:2]
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.u - px.w / 2, px.v - px.h / 2
        d = np.abs(x) / (px.w / 2 - .4) + (y / (px.h / 2 - .3)) ** 2
        inside = d < 1
        rgb[inside], glow[inside] = VIOLET, VIOLET_GLOW
        core = inside & (np.abs(x) < 1.1)
        rgb[core], glow[core] = (206, 150, 255), (110, 70, 140)
        slit = inside & (np.abs(x) < .3)
        rgb[slit], glow[slit] = (16, 6, 28), 0
    return rgb, a, glow


def shadow():
    m = Model('garb_shadow', (128, 128))
    b = m.root.part('body', (0, 0, 0))
    # the scarf, wound high, and the hood lying on the back
    b.part('wrap1', (0, -.3, 0), (4, 0, -3)).box(-4.7, -1.7, -3.1, 9.4, 1.8, 6.2, night)
    b.part('wrap2', (0, .9, 0), (-5, 0, 4)).box(-4.9, -1.0, -3.3, 9.8, 1.9, 6.6, night)
    b.part('hood', (0, .3, 3.0), (18, 0, 0)).box(-3.9, -1.2, 0, 7.8, 4.6, 2.2, night).box(-3.0, 3.4, .2, 6.0, 1.6, 1.6, night)
    b.part('coat', (0, 0, 0)).box(-4.3, 1.8, -2.35, 8.6, 9.0, 4.7, night)
    for s, n in SIDES:
        b.part(f'lapel_{n}', (s * 2.7, 1.6, -2.75), (0, 0, s * 9)).box(-1.2, 0, -.25, 2.4, 8.2, .5, NIGHT_IRON)
        b.part(f'cross_{n}', (0, 6.9, -2.85 - (s > 0) * .25), (0, 0, s * 38)).box(-5.0, -.6, -.2, 10.0, 1.1, .4, IRON)
    e = b.part('eye', (0, 2.9, -3.9))
    e.box(-2.3, -1.3, -.4, 4.6, 2.6, .8, shade_eye)
    for i, t in enumerate((-62, -25, 25, 62)): e.part(f'lash{i}', (0, .2, .1), (0, 0, t)).box(-.35, -3.2, -.25, .7, 2.0, .5, BLACK_IRON)
    b.part('belt', (0, 10.3, 0)).box(-4.5, -.7, -2.7, 9.0, 1.4, 5.4, IRON, .1)
    for i, x in enumerate((-3.2, -1.9)): b.part(f'vial{i}', (x, 11.0, -3.3), (0, 0, 5)).box(-.45, 0, -.45, .9, 1.7, .9, AMETHYST).box(-.3, -.5, -.3, .6, .6, .6, IRON)
    d = b.part('dagger', (3.2, 10.6, -3.2), (0, 0, -28))
    d.box(-.45, .2, -.3, .9, 5.0, .6, NIGHT_IRON).box(-1.1, -.4, -.4, 2.2, .7, .8, IRON).box(-.35, -2.6, -.35, .7, 2.3, .7, night).box(-.5, -3.2, -.5, 1.0, .8, 1.0, AMETHYST)
    skirt(b, night, 9.0, 11.0, 13.0)
    for n, x, turn, w, h in (('a', 2.4, 9, 3.4, 5.5), ('b', -1.6, -7, 3.0, 5.0)):
        q = b.part(f'sway_{n}', (x, 1.0, 5.0 if n == 'a' else 5.4), (16, 0, -turn)).box(-w / 2, 0, 0, w, h, .5, night)
        q = q.part(f'sway2_{n}', (0, h - .1, 0), (7, 0, turn * .6)).box(-w / 2, 0, .02, w, h, .5, night)
        q.part(f'tail_{n}', (0, h - .1, 0), (7, 0, turn * .5)).box(-w / 2, 0, .04, w, h + 2.5, .5, night)
    # the broken wings: blades of dark glass that hang behind the back and open with speed
    for s, n in SIDES:
        w = b.part(f'wing_{n}', (s * 1.6, 3.2, 5.6), (0, -s * 16, 0))
        for i, (t, r, long, wide) in enumerate(((28, 4.4, 11.5, 2.6), (52, 4.0, 13.5, 2.8), (77, 3.8, 12.0, 2.6), (103, 4.0, 9.5, 2.3), (128, 4.4, 7.0, 2.0))):
            w.part(f'glass_{n}{i}', (0, 0, i * .35), (0, 0, s * t)).box(-wide / 2, -r - long, -.3, wide, long, .6, DARK_GLASS)
    for arm, s, n in limbs(m.root):
        p = arm.part(f'pauldron_{n}', (0, -1.8, 0), (0, 0, s * 12))
        out(p, s, -1.5, -1.1, -3.0, 5.4, 1.9, 6.0, NIGHT_IRON)
        for i, (x, h) in enumerate(((.2, 3.0), (1.9, 4.2), (3.6, 3.2))):
            out(p.part(f'claw_{n}{i}', (s * x, -.9, 0), (0, 0, s * (6 + i * 15))), s, -.6, -h, -.6, 1.2, h, 1.2, NIGHT_IRON).box(-.35, -h - 1.3, -.35, .7, 1.4, .7, AMETHYST)
        for j in range(2):
            for i in range(4):
                out(p.part(f'plume_{n}{j}{i}', (s * (3.7 - j * .3), .6 + j * 1.6, -2.3 + i * 1.5), (0, 0, -s * (20 - j * 8))), s, 0, 0, -1.0, .1, 5.2, 2.0, feather_dark)
            for z, q in ((-3.1, 'f'), (3.1, 'b')):
                for i in range(2): out(p.part(f'plume_{q}{n}{j}{i}', (s * (.6 + i * 1.9), .6 + j * 1.6, z), (-9 if z < 0 else 9, 0, 0)), s, -1.0, 0, 0, 2.0, 4.8, .1, feather_dark)
        out(arm, s, -1.35, 5.2, -2.35, 4.7, 4.4, 4.7, night)
        out(arm, s, 1.6, 5.0, -2.6, 2.0, 4.4, 5.2, NIGHT_IRON)
        for i in range(3): out(arm.part(f'fin_{n}{i}', (s * 3.4, 5.6 + i * 1.5, 0), (0, 0, s * 48)), s, -.3, -2.2, -.4, .7, 2.4, .8, BLACK_IRON)
    m.build()


# ==== the Grower: a warden of the old wood, living branches over the shoulders, a mantle of leaves ====================
MOSS_CLOTH = ((22, 34, 20), (42, 64, 32), (72, 100, 46), (124, 150, 78))
LEAFY, SAP, SAP_GLOW = (126, 176, 74), (146, 222, 84), (50, 100, 18)


def bark(px):
    """Old wood: long furrows, a thread of living sap in some of them."""
    n = noise(px.p * (1.9, .35, 1.9), 1, 131)
    rgb = ramp(.08 + n * .8 + (grain(px.p, 132) - .5) * .12, (34, 22, 16), (74, 50, 32), (118, 84, 54), (164, 126, 84))
    rgb[(px.v < .5)] *= 1.15
    glow = Z3(len(px.p))
    k = line(px.p * (1, .45, 1), .32, 134)
    on = (k < .16) & (noise(px.p, .35, 135) > .60) & (px.edge > .4)
    rgb[on], glow[on] = SAP, SAP_GLOW
    return rgb, FULL(px), glow


def wood(px):
    rgb, a = bark(px)[:2]
    return rgb, a


def leaf_of(low, mid, high, vein):
    def f(px):
        """One leaf: pointed, with veins, lighter along the middle."""
        k = np.abs(px.fu - .5) * 2
        rgb = ramp((1 - k) * .4 + px.fv * .3 + noise(px.p, .9, 141 + px.seed) * .35, low, mid, high)
        a = FULL(px)
        if min(px.w, px.h) < .5 or px.face in ('up', 'down'):
            a[:] = 0
            return rgb, a
        half = np.where(px.fv < .38, .62 + px.fv, np.clip((1.04 - px.fv) / .66, 0, 1) ** .75)
        side = np.abs(((px.v - np.abs(px.u - px.w / 2) * .8) * 1.0) % 1.5) < .5
        rgb[side] *= .84
        rgb[np.abs(px.u - px.w / 2) < .3] = vein
        rgb[(k > half - .40)] *= .52
        rgb *= (.62 + .5 * np.clip(px.fv * 1.6, 0, 1))[:, None]
        a[k > half + .05] = 0
        return rgb, a
    return f


LEAF = leaf_of((30, 62, 26), (66, 118, 44), (128, 176, 72), (150, 190, 92))
LEAF_DEEP = leaf_of((20, 46, 28), (40, 86, 44), (76, 128, 62), (98, 146, 76))
LEAF_GOLD = leaf_of((92, 104, 26), (160, 164, 46), (216, 206, 92), (232, 220, 130))


def petal(px):
    rgb = ramp(px.fv * .7 + (1 - np.abs(px.fu - .5) * 2) * .2, (255, 236, 238), (252, 176, 190), (222, 98, 130))
    a = FULL(px)
    if px.face not in ('north', 'south'): a[:] = 0
    k = np.abs(px.fu - .5) * 2
    a[(k > .75) & ((px.fv < .2) | (px.fv > .7))] = 0
    return rgb, a, rgb * .12


def firefly(px):
    c = 1 - np.hypot(px.fu - .5, px.fv - .5) * 1.2
    rgb = ramp(c - (px.edge < .5) * .3, (150, 120, 30), (240, 196, 70), (255, 240, 160))
    return rgb, FULL(px), rgb * .42


def moss(px):
    """Woven moss with a border like a vine; the hem ends in long blades of grass."""
    rgb, a, glow = weave(px, 61, *MOSS_CLOTH), FULL(px), Z3(len(px.p))
    if not broad(px): return rgb * .85, bare(px, a, 'skirt', 'cloak'), glow
    if px.part.startswith(('skirt', 'cloak_end')):
        vine = px.w / 2 + (px.w / 2 - 1.2) * np.sin(px.v * 1.05 + px.seed)
        on = np.abs(px.u - vine) < .3
        rgb[on] = LEAFY
        bud = on & (np.floor(px.v * 2) % 6 == 0)
        rgb[bud], glow[bud] = SAP, SAP_GLOW
        gone = px.v > px.h * (.74 + .30 * noise(px.p * (2.4, 0, 2.4), 1, 65))
        rgb[(px.fv > .68)] *= 1.18
        a[gone] = 0
    return rgb, a, glow


def leather(px):
    rgb = ramp(.2 + noise(px.p, .8, 71) * .6, (58, 34, 20), (102, 64, 36), (148, 100, 58))
    seam = np.abs(px.edge - .75) < .26
    rgb[seam & (np.floor((px.u + px.v) * 2) % 2 == 0)] = (206, 170, 108)
    return rgb, FULL(px)


def leaves(parent, name, spots, mat, w, h):
    """Leaves hung on a line: (x, y, z, turn round y, lift)."""
    for i, (x, y, z, turn, lift) in enumerate(spots):
        parent.part(f'{name}{i}', (x, y, z), (-lift, turn, 0)).box(-w / 2, 0, i % 2 * .12, w, h - i % 2 * .7, .06, mat[(i * 7 + len(name)) % len(mat)])


def blossom(parent, name, pos, rot, size=1.0):
    f = parent.part(name, pos, rot)
    for i in range(5): f.part(f'{name}_petal{i}', (0, 0, 0), (14, 0, i * 72)).box(-.85 * size, -2.1 * size, 0, 1.7 * size, 1.9 * size, .06, petal)
    f.box(-.55 * size, -.55 * size, -.5, 1.1 * size, 1.1 * size, .8, firefly)
    return f


def binder():
    m = Model('garb_binder', (128, 128))
    b = m.root.part('body', (0, 0, 0))
    b.part('vest', (0, 0, 0)).box(-4.35, .4, -2.4, 8.7, 10.2, 4.8, moss)
    mix = (LEAF, LEAF_DEEP, LEAF, LEAF_GOLD, LEAF_DEEP)
    green = (LEAF, LEAF_DEEP)
    # the mantle: three rows of leaves, like the scales of a cone
    for r, (y, n) in enumerate(((3.2, 5), (1.4, 5), (-.3, 4))):
        for z, side in ((-2.75 - r * .18, 'f'), (2.75 + r * .18, 'b')):
            spots = [((i - (n - 1) / 2) * (8.6 / n), y, z, 0 if z < 0 else 180, 11 + r * 5) for i in range(n)]
            leaves(b, f'leaf_{side}{r}_', spots, green, 2.9, 4.4)
    b.part('ruff', (0, 0, 0)).box(-4.6, -1.0, -2.9, 9.2, 1.5, 5.8, bark)
    # a heart of amber wood held by roots
    c = b.part('seed', (0, 5.6, -3.7))
    c.part('seed_heart', (0, 0, 0)).box(-1.1, -1.4, -.7, 2.2, 2.8, 1.4, firefly).box(-.7, -1.9, -.5, 1.4, 3.8, 1.0, firefly)
    for i, (x, t) in enumerate(((-1.7, 14), (1.7, -14))): c.part(f'root{i}', (x, 0, .1), (0, 0, t)).box(-.45, -2.7, -.7, .9, 5.4, 1.2, wood)
    c.part('root_low', (0, 2.2, .1)).box(-1.5, -.4, -.6, 3.0, .8, 1.1, wood)
    c.part('root_top', (0, -2.2, .1)).box(-1.5, -.4, -.6, 3.0, .8, 1.1, wood)
    for s, n in SIDES: b.part(f'creeper_{n}', (s * 1.6, 7.0, -2.75), (0, 0, -s * 34)).box(-.4, 0, -.3, .8, 4.6, .6, bark)
    b.part('belt', (0, 10.4, 0), (0, 0, 2)).box(-4.5, -.7, -2.6, 9.0, 1.5, 5.2, wood)
    b.part('sway_pouch', (-4.5, 10.8, -.4), (0, 0, 6)).box(-1.4, 0, -1.7, 1.7, 3.2, 3.4, leather)
    l = b.part('sway_lamp', (3.2, 11.0, -3.3), (-4, 0, -4)).box(-.15, 0, -.15, .3, 1.4, .3, OLD_BRASS)
    l.part('lamp', (0, 1.4, 0)).box(-1.1, 0, -1.1, 2.2, .5, 2.2, wood).box(-.8, .5, -.8, 1.6, 2.0, 1.6, firefly).box(-1.1, 2.5, -1.1, 2.2, .5, 2.2, wood)
    skirt(b, moss, 8.6, 9.0, 0)
    leaves(b, 'hip_f', [(x, 10.9, -3.15, 0, 9) for x in (-3.4, -1.2, 1.0)], green, 2.8, 4.0)
    k = b.part('cloak', (0, .4, 3.3), (5, 0, 0)).box(-4.7, 0, 0, 9.4, 10.6, .5, moss)
    k.part('cloak_end', (0, 10.5, .02), (2, 0, 0)).box(-4.7, 0, 0, 9.4, 9.8, .46, moss)
    for r in range(3): leaves(k, f'cloak_leaf{r}_', [((i - 1.5 + .5 * (r % 2)) * 2.3, 4.0 + r * 3.0, .6, 180, 12) for i in range(4 - r % 2)], green, 2.7, 4.4)
    # living branches: they grow out of the shoulders and close over the head like antlers
    for s, n in SIDES:
        q = b.part(f'branch_{n}', (s * 2.6, 2.6, 4.4), (-10, 0, s * 44))
        for i, (turn, long, w) in enumerate(((0, 6.0, 1.7), (-20, 5.0, 1.4), (-26, 4.3, 1.1), (-30, 3.3, .8))):
            if i: q = q.part(f'branch_{n}{i}', (0, -ago + .2, 0), (0, 0, s * turn))
            q.box(-w / 2, -long, -w / 2, w, long, w, bark)
            t = q.part(f'twig_{n}{i}', (s * w * .3, -long * .55, 0), (12, 0, s * 52))
            t.box(-.35, -(3.6 - i * .4), -.35, .7, 3.6 - i * .4, .7, wood)
            for j, (y, a) in enumerate(((-1.6, 60), (-2.8, -50), (-3.4, 8))):
                t.part(f'spray_{n}{i}{j}', (0, y + i * .3, 0), (0, 0, 180 + a)).box(-1.2, 0, -.03 + j * .12, 2.4, 3.6, .06, mix[(i + j) % 5])
            q.part(f'spray_in_{n}{i}', (-s * w * .4, -long * .4, .1), (0, 0, 180 - s * 62)).box(-1.2, 0, 0, 2.4, 3.6, .06, mix[(i * 2 + 1) % 5])
            if i in (1, 3): blossom(q, f'blossom_{n}{i}', (0, -long + .3, -w / 2 - .4), (0, 0, i * 20), 1.05 if i == 1 else .85)
            if i in (0, 2):
                f = q.part(f'sway_fruit_{n}{i}', (s * .6, -long * .8, -.5), (0, 0, -s * (44 - i * 23)))
                f.box(-.12, 0, -.12, .24, 1.6, .24, wood).box(-.7, 1.5, -.7, 1.4, 1.7, 1.4, firefly).box(-.45, 1.1, -.45, .9, .5, .9, wood)
            ago = long
    for arm, s, n in limbs(m.root):
        p = arm.part(f'pauldron_{n}', (0, -1.6, 0), (0, 0, s * 11))
        out(p, s, -1.5, -1.3, -3.0, 5.5, 2.2, 6.0, bark)
        out(p, s, .2, -2.3, -2.0, 3.0, 1.2, 4.0, bark)
        for i in range(3): p.part(f'side_leaf_{n}{i}', (s * 3.9, .3, (i - 1) * 1.9), (0, 0, -s * 16)).box(-.03, 0, -1.3, .06, 4.6, 2.6, green[i % 2])
        leaves(p, f'fore_leaf_{n}', [(s * (.2 + i * 2.1), .4, -3.05, 0, 10) for i in range(2)], green, 2.8, 4.4)
        leaves(p, f'hind_leaf_{n}', [(s * (.2 + i * 2.1), .4, 3.05, 180, 10) for i in range(2)], green, 2.8, 4.4)
        if s > 0: blossom(p, 'blossom_top', (s * 1.8, -1.4, -3.2), (10, 0, 12), 1.2)
        else:
            for i, (x, z, h, w) in enumerate(((1.0, -1.2, 1.6, 2.2), (2.8, .6, 1.1, 1.8), (.6, 1.6, .9, 1.4))):
                out(p, s, x - .35, -2.3 - h, z - .35, .7, h, .7, PALE)
                out(p, s, x - w / 2, -2.9 - h, z - w / 2, w, .9, w, MUSHROOM)
        out(arm, s, -1.4, 5.4, -2.4, 4.8, 4.2, 4.8, bark)
        arm.part(f'vine_{n}', (s, 7.4, 0), (0, 0, s * 12)).box(-2.75, -.4, -2.75, 5.5, .8, 5.5, LIANA)
        arm.part(f'cuff_leaf_{n}', (s * 3.5, 5.6, 0), (0, 0, s * 26)).box(-.03, -3.6, -1.2, .06, 3.9, 2.4, UPLEAF)
    m.build()


def MUSHROOM(px):
    rgb = ramp(noise(px.p, .6, 151) * .5 + .3, (112, 40, 30), (190, 78, 50), (232, 132, 82))
    dot = noise(px.p, 1.4, 153) > .70
    glow = Z3(len(px.p))
    if px.face == 'down': rgb[dot], glow[dot] = (255, 240, 200), (110, 90, 50)
    return rgb, FULL(px), glow


def LIANA(px):
    rgb = ramp(.3 + .5 * (np.floor((px.u + px.v) * 2) % 3 == 0) + noise(px.p, 1, 155) * .2, (44, 78, 30), (96, 146, 56), (168, 204, 104))
    return rgb, FULL(px)


def UPLEAF(px):
    """A leaf that stands up."""
    px.fv, px.v = 1 - px.fv, px.h - px.v
    return LEAF(px)


if __name__ == '__main__':
    if len(sys.argv) > 1:
        from lanterns import save_icon, shrink
        save_icon('crossroads_star', *shrink(np.asarray(Image.open(os.path.join(sys.argv[1], 'star_icon.png')).convert('RGBA')), (34, 20, 18)))
    else:
        light(); shadow(); keeper(); binder()
