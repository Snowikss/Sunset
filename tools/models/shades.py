"""The Glutton and the Folded one: geometry and materials. Run: python3 tools/models/shades.py [glutton folded]"""
import math, sys
import numpy as np
from kit import Model, noise, grain, ramp
from mobs import Z3, speck, thorn


# ==== Glutton =====================================================================================================
def inside(px):
    """Faces that look into the hole of the belly."""
    x, y, z = np.abs(px.p[:, 0]).max(), px.p[:, 1].mean(), px.p[:, 2].mean()
    if px.face in ('east', 'west'): return x < 5.3 and z < 0 and abs(y - 3) < 5
    return x < 5.3 and z < 0 and (px.face == 'down' and y > 6 or px.face == 'up' and y < -1)


def fat(px):
    """Grey-violet hide stretched thin over what it has eaten: pale on the belly, tarry in the folds, stretch marks and veins."""
    if px.box.part.name == 'belly' and inside(px): return gut(px)
    p = px.p
    n = noise(p, .22, 201) * .6 + noise(p, .9, 202) * .4
    rgb = ramp(n, (38, 32, 44), (70, 60, 74), (104, 91, 98)) + speck(px, 203, 10)
    front = np.clip((-p[:, 2] + 2) / 12, 0, 1) * np.clip(1 - np.abs(p[:, 1] - 1) / 13, 0, 1)
    rgb = rgb * (1 - .55 * front[:, None]) + ramp(n, (96, 78, 84), (140, 118, 118), (172, 150, 142)) * .55 * front[:, None]
    fold = np.abs(np.sin(p[:, 1] * .62 + noise(p, .25, 204) * 2.4)) < .10          # the flesh hangs in rolls
    rgb[fold] *= .52
    mark = (np.abs(noise(p * (1, .22, 1), .8, 205) - .5) < .022) & (np.abs(p[:, 1]) < 9)
    rgb[mark] = rgb[mark] * .7 + (52, 26, 40)
    vein = np.abs(noise(p, .26, 206) - .5) < .014
    rgb[vein] = (40, 22, 52)
    tar = np.clip((p[:, 1] - 12) / 9, 0, .85)[:, None]
    rgb = rgb * (1 - tar) + np.array((14, 11, 17)) * tar
    tar = np.clip((-13 - p[:, 1]) / 7, 0, .75)[:, None] * (noise(p, .5, 207)[:, None] * .6 + .4)
    return (rgb * (1 - tar) + np.array((18, 14, 22)) * tar,)


def lip(px):
    """The two halves of the belly: hide outside, wet flesh at the edge and inside."""
    rgb = fat(px)[0]
    x = np.abs(px.p[:, 0])
    wet = ramp(noise(px.p, .8, 211), (52, 10, 20), (110, 28, 38), (156, 58, 58))
    if px.face in ('south', 'up', 'down') or (px.face in ('east', 'west') and x.mean() < 2): return (wet,)
    rim = x < 1.1 + .7 * noise(px.p, .9, 212)
    rgb[rim] = wet[rim]
    seam = (np.floor(px.p[:, 1] * 2) % 6 == 0) & (x < 3.4) & (x > 1.2)             # it was sewn up once
    rgb[seam] = (16, 12, 16)
    return (rgb,)


def gut(px):
    """Inside: a red-black cave, lit by what was swallowed."""
    n = noise(px.p, .5, 221) * .6 + noise(px.p, 1.4, 222) * .4
    rgb = ramp(n, (16, 3, 8), (58, 10, 18), (104, 26, 28))
    d = np.linalg.norm(px.p - np.array((0, 0, -5.5)), axis=1)
    k = np.clip(1.15 - d / 9.5, 0, 1)[:, None]
    glow = ramp(n, (120, 30, 10), (214, 92, 24)) * k ** 2
    return rgb, None, glow


def tooth(px):
    k = np.clip(np.abs(px.local[:, 0]) / 3, 0, 1)
    return (ramp(1 - k * .5 - px.fv * .3, (70, 54, 44), (150, 134, 108), (206, 194, 164)) + speck(px, 231, 10),)


def swallowed(px):
    """Somebody's lantern. Still burning."""
    glow = Z3(len(px.p))
    frame = (px.edge < .5)
    rgb = np.where(frame[:, None], np.array((92, 62, 30.)), np.array((250, 180, 80.)))
    glow[~frame] = (255, 190, 90)
    return rgb, None, glow


def small_face(px):
    rgb = fat(px)[0] * .85
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx, cy, r in ((-1.9, -3.4, .8), (1.9, -3.4, .8), (-.9, -4.6, .45), (1.0, -4.5, .45)):
            d = np.hypot(x - cx, y - cy)
            rgb[d < r + .5] *= .4
            glow[d < r * .62] = (255, 214, 150)
        cheek = (np.abs(np.sin(x * 1.6)) < .25) & (y > -2)
        rgb[cheek] *= .55
    return rgb, None, glow


def small_jaw(px):
    rgb = fat(px)[0] * .8
    if px.face == 'north':
        t = px.local[:, 1] < 1
        rgb[t] = np.where((np.floor(px.local[t, 0] * 2) % 3 != 0)[:, None], (172, 158, 130), (24, 8, 12))
    return (rgb,)


def nail(px):
    return (ramp(px.fv, (74, 62, 62), (26, 20, 26), (12, 10, 14)) + speck(px, 241, 8),)


def rag(px):
    n = noise(px.p * (1.2, .15, 1.2), 1, 251)
    rgb = ramp(n, (22, 18, 24), (48, 40, 44), (74, 63, 62)) + speck(px, 252, 9)
    a = np.full(len(px.p), 255.)
    down = np.clip(px.fv, 0, 1)
    a[noise(px.p * (1.4, .4, 1.4), .9, 253 + px.seed) < .06 + .28 * down] = 0
    if px.box.part.name.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 254)
        a[px.fv > .45 + .6 * col] = 0
    return rgb, a


def slab(part, y0, y1, w, z0, z1, mat, cut=2.0):
    """A rounded slice of the body: two crossing boxes, so there is no hard corner."""
    part.box(-w, y0, z0 + cut, 2 * w, y1 - y0, z1 - z0 - 2 * cut, mat)
    part.box(-w + cut, y0, z0, 2 * w - 2 * cut, y1 - y0, z1 - z0, mat)


def glutton():
    m = Model('glutton', (256, 128))
    r = m.root
    body = r.part('body', (0, 11, 0))
    # y below is counted from the hips
    slab(body, -2, 4, 10, -8, 7.5, fat, 2)
    belly = body.part('belly', (0, -1, 0))
    for s in (-1, 1):                                  # the walls round the hole
        belly.box(5 if s > 0 else -12, -14, -7.5, 7, 14, 14, fat)
        belly.box(12 if s > 0 else -14, -11.5, -6, 2, 11, 12, fat)
        belly.box(14 if s > 0 else -15, -9, -4, 1, 7, 8, fat)
        belly.box(5 if s > 0 else -10.5, -12.5, -10, 5.5, 13, 2.5, fat)
        belly.box(5 if s > 0 else -9, -9, -11, 4, 8, 1, fat)
    belly.box(-5, -14, 0, 10, 14, 6.5, gut)
    belly.box(-10, -14, 6.5, 20, 14.5, 2, fat).box(-7.5, -11.5, 8.5, 15, 10, 1.5, fat)
    belly.box(-5, -16, -9, 10, 2.5, 9, fat).box(-5, -.5, -9.5, 10, 1.5, 9.5, fat).box(-8, .5, -9, 16, 2, 4, fat)
    lamp = belly.part('lamp', (0, -10, -4.5), (0, 20, 8))
    lamp.box(-.25, -3.5, -.25, .5, 4, .5, nail).box(-1.5, .5, -1.5, 3, 4, 3, swallowed).box(-1, 0, -1, 2, .5, 2, nail)
    for s, name in ((-1, 'r'), (1, 'l')):
        f = belly.part(f'flap_{name}', (5.5 * s, -7, -9), (0, 0, 0))
        f.box(-5.5 if s > 0 else 0, -7, -1.5, 5.5, 14, 2, lip).box(-4.5 if s > 0 else .5, -5, -2.5, 4, 10, 1, lip)
        for i in range(6):
            y = -6 + i * 2.25 + (.9 if s > 0 else 0)
            L = (2, 3, 2.5, 3.5, 2.5, 2)[i]
            t = f.part(f'tooth_{name}{i}', (-5 * s, y, -.75), (0, 14 * s, (i - 2.5) * 5 * s))
            t.box(-L if s > 0 else 0, -.5, -.5, L, 1, 1, tooth)
    chest = body.part('chest', (0, -14, 0), (10, 0, 0))
    slab(chest, -6, 1, 10, -6.5, 7, fat, 2.5)
    slab(chest, -10, -5.5, 8.5, -3.5, 7.5, fat, 2)
    chest.box(-5.5, -12, 0, 11, 3, 7, fat).box(-3, -11.5, 6.5, 6, 6, 1.5, fat)
    for s in (-1, 1):
        chest.part(f'fold_{"r" if s < 0 else "l"}', (4.5 * s, -2, -6), (-12, 0, 4 * s)).box(-3.5, -2.5, -1.5, 7, 5.5, 3, fat)
    for i, (x, a, L) in enumerate(((-6, -28, 5), (-2.5, -10, 7), (2, 8, 6), (6, 26, 4.5))):
        k = chest.part(f'spike{i}', (x, -10.5, 4), (-38, 0, a))
        k.box(-.75, -L, -.75, 1.5, L + 1, 1.5, thorn).box(-.25, -L - 2, -.25, .5, 2, .5, thorn)
    head = chest.part('head', (0, -8.5, -3), (-8, 0, 0))
    head.box(-3.5, -6.5, -5, 7, 6, 6, small_face).box(-2.5, -7.5, -3.5, 5, 1, 4, fat).box(-4.5, -3, -3, 9, 3.5, 4, fat)
    jaw = head.part('jaw', (0, -.5, -1), (6, 0, 0))
    jaw.box(-3, 0, -4.5, 6, 2.5, 5, small_jaw).box(-2.5, 2.5, -3.5, 5, 1.5, 4, fat)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = chest.part(f'arm_{name}', (10.5 * s, -6, 1), (-4, 0, -21 * s))
        a.box(-3 if s > 0 else -4, -3, -3.5, 7, 7, 7, fat).box(-2.5, 3.5, -2.5, 5, 9, 5, fat)
        a.box(-1.5 if s > 0 else -3.5, 4, 1.5, 5, 6, 2, fat)
        fo = a.part(f'fore_{name}', (0, 12, 0), (-16, 0, 17 * s))
        fo.box(-3, -1, -3, 6, 6, 6, fat).box(-2.5, 5, -2.5, 5, 7, 5, fat)
        h = fo.part(f'hand_{name}', (0, 12, 0), (6, 0, 0))
        h.box(-3, 0, -2, 6, 3.5, 4, fat)
        for i in range(3):
            g = h.part(f'finger_{name}{i}', (-2 + i * 2, 3.5, -.5), (-8, 0, (1 - i) * 7))
            g.box(-.75, 0, -.75, 1.5, 3, 1.5, fat)
            g.part(f'finger_{name}{i}b', (0, 3, 0), (20, 0, 0)).box(-.5, 0, -.5, 1, 2.5, 1, nail)
        for j in range(2):
            c = a.part(f'rag_{name}{j}', (s * (3 if s > 0 else 3.5), -2, -2 + j * 3), (0, 90 * s, 0))
            k = c.part(f'rag_{name}{j}_a', (0, 0, 0), (-5, 0, 0)).box(-1.5, 0, 0, 3, 8, 0, rag)
            k.part(f'rag_{name}{j}_tip', (0, 8, 0), (4, 0, 0)).box(-1.5, 0, 0, 3, 5 + j * 2, 0, rag)
        lg = r.part(f'leg_{name}', (5.5 * s, 13, 0))
        lg.box(-3.5, -1, -3.5, 7, 6, 7, fat).box(-3, 5, -3, 6, 4, 6, fat)
        lg.box(-3.5, 9, -4.5, 7, 2, 8, fat)
        for i in range(3): lg.box(-3 + i * 2.25, 9.5, -5.5, 1.5, 1.5, 1.5, nail)
    for i in range(7):                                 # what is left of an apron
        x = -6.75 + i * 2.25
        k = body.part(f'apron{i}_a', (x, 2, -8.2 + abs(i - 3) * .35), (-3, -(i - 3) * 6, 0)).box(-1.25, 0, 0, 2.5, 5, 0, rag)
        k.part(f'apron{i}_tip', (0, 5, 0), (5, 0, 0)).box(-1.25, 0, 0, 2.5, 3 + i * 5 % 3, 0, rag)
    m.build()


# ==== The Folded one ==============================================================================================
def dry(px):
    """Skin like charred paper, drawn over sticks."""
    n = noise(px.p * (1.4, .25, 1.4), 1, 301) * .6 + noise(px.p, .5, 302) * .4
    rgb = ramp(n, (12, 11, 15), (32, 28, 34), (58, 51, 56)) + speck(px, 303, 9)
    crease = np.abs(np.sin(px.p[:, 1] * 1.7 + noise(px.p, .6, 304) * 3)) < .09
    rgb[crease] *= .5
    return (rgb,)


def joint(px):
    """Where it bends the skin has worn through to the bone."""
    n = noise(px.p, .9, 311)
    return (ramp(n, (40, 35, 38), (84, 75, 72), (126, 115, 104)) + speck(px, 312, 12),)


def pale(px):
    """Hands: the pale of the face going dark at the tips."""
    rgb = ramp(noise(px.p, .7, 321), (120, 114, 110), (166, 159, 150)) + speck(px, 322, 9)
    if px.part.endswith('b'): rgb = rgb * (1 - .8 * px.fv[:, None]) + np.array((14, 11, 14)) * .8 * px.fv[:, None]
    return (rgb,)


def blank(px):
    """A long face somebody has smoothed over: two thumb marks instead of eyes, a mouth pulled open downward and left like that."""
    p = px.local
    n = noise(px.p * (1.3, .5, 1.3), .7, 331)
    rgb = ramp(n, (126, 119, 114), (166, 158, 149), (192, 184, 173)) + speck(px, 332, 8)
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = p[:, 0], p[:, 1]
        for s in (-1, 1):
            d = np.hypot((x - s * 1.4) * .95, (y + 7.4 - s * .3) * .62 + (x - s * 1.4) * s * .22)
            k = np.clip(1.7 - d * 1.1, 0, 1)[:, None]
            rgb = rgb * (1 - .96 * k) + np.array((6, 4, 7)) * .96 * k
            glow[np.hypot(x - s * 1.3, y + 7.1 - s * .3) < .30] = (196, 188, 176)
            run = (np.abs(x - s * 1.5 - .2 * np.sin(y * 1.7)) < .28) & (y > -6.6) & (y < -3 + s)
            rgb[run] *= .5
        w = .55 + .55 * np.clip((y + 4.4) / 3, 0, 1)
        mouth = (np.abs(x + .12 * np.sin(y)) < w) & (y > -4.6 + .5 * np.abs(x)) & (y < .3 - .5 * np.abs(x))
        near = (np.abs(x) < w + .6) & (y > -5) & (y < .8)
        rgb[near] = rgb[near] * .62 + (10, 4, 6)
        rgb[mouth] = (3, 1, 3)
        thread = mouth & (np.abs(x - .3) < .26) & (noise(px.p, 1.3, 334) > .5)
        rgb[thread] = (92, 78, 74)
        crack = np.abs(noise(px.p, .42, 333) - .5) < .02
        rgb[crack] *= .5
    else:
        back = np.clip((p[:, 2] + 2.4) / 2, 0, 1)[:, None]                    # it is a mask of skin, behind it the head is burnt
        rgb = rgb * (1 - back) * .8 + dry(px)[0] * back
    return rgb, None, glow


def peel(px):
    """Skin that came off in long strips and dried."""
    n = noise(px.p * (1.4, .14, 1.4), 1, 341 + px.seed)
    rgb = ramp(n, (14, 12, 17), (38, 33, 39), (78, 68, 68)) + speck(px, 342, 8)
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (1.6, .3, 1.6), .9, 343 + px.seed) < .14 + .30 * px.fv] = 0
    if px.box.part.name.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 344)
        a[px.fv > .35 + .7 * col] = 0
    return rgb, a


def folded():
    m = Model('folded', (128, 48))
    r = m.root
    hips = r.part('hips', (0, -3, 0))
    hips.box(-2.5, -1.5, -1.5, 5, 3, 3, dry).box(-3, -1, -1, 6, 1, 2, joint)
    for s, name in ((-1, 'r'), (1, 'l')):
        th = hips.part(f'leg_{name}', (2 * s, .5, 0))
        th.box(-1, 0, -1, 2, 13, 2, dry).box(-1.25, 11.5, -1.25, 2.5, 2.5, 2.5, joint)
        sh = th.part(f'shin_{name}', (0, 13, 0))
        sh.box(-.75, 0, -.75, 1.5, 13, 1.5, dry)
        ft = sh.part(f'foot_{name}', (0, 13, 0))
        ft.box(-1, -.5, -3.5, 2, 1, 4.5, pale)
    a = hips.part('spine', (0, -1, .5))
    a.box(-1.5, -7, -1, 3, 7.5, 2, dry)
    b = a.part('waist', (0, -7, 0))
    b.box(-2, -6, -1.25, 4, 6.5, 2.5, dry)
    c = b.part('chest', (0, -6, 0))
    c.box(-3, -7.5, -1.5, 6, 8, 3, dry).box(-4.5, -7.5, -.75, 9, 1.5, 1.5, joint)
    for part, k in ((a, 3), (b, 3), (c, 4)):                              # a comb of vertebrae: in the heap it is the only thing sticking out
        for i in range(k): part.box(-.5, -1.75 - i * 2, 1 if part is a else 1.25 if part is b else 1.5, 1, 1, 1.5, joint)
    for i in range(4):
        w = 3.5 - i * .25
        for s in (-1, 1): c.box(w - .5 if s > 0 else -w, -5.75 + i * 1.5, -2, .5, .5, 3.5, joint).box(.5 if s > 0 else -w + .5, -5.75 + i * 1.5, -2, w - 1, .5, .5, joint)
    n = c.part('neck', (0, -7, 0))
    n.box(-.75, -6, -.75, 1.5, 6.5, 1.5, dry).box(-.5, -2.5, .5, 1, 1, .75, joint).box(-.5, -4.5, .5, 1, 1, .75, joint)
    n2 = n.part('nape', (0, -6, 0))
    n2.box(-.75, -5, -.75, 1.5, 5.5, 1.5, dry).box(-.5, -1.5, .5, 1, 1, .75, joint).box(-.5, -3.5, .5, 1, 1, .75, joint)
    h = n2.part('head', (0, -5, 0))
    h.box(-2.75, -10.5, -3, 5.5, 11, 4.5, blank).box(-2.25, -11, -2.5, 4.5, .5, 4, dry).box(-2, .5, -2.75, 4, 1, 3, blank)
    for i, (x, z, L) in enumerate(((-2.8, -1, 9), (-2.4, 1.2, 12), (-.8, 1.7, 13), (1, 1.7, 11), (2.4, 1.2, 13), (2.8, -.6, 8))):      # hair, what is left of it
        q = h.part(f'hair{i}', (x, -9.5, z), (0, (90, 130, 180, 180, 230, 270)[i], 0))
        q = q.part(f'hair{i}_a', (0, 0, 0), (-3, 0, 0)).box(-.75, 0, 0, 1.5, L, 0, peel)
        q.part(f'hair{i}_tip', (0, L, 0)).box(-.75, 0, 0, 1.5, L, 0, peel)
    for i in range(6):                                                    # and the skin of its back
        x = -2.5 + i
        q = (c if i % 2 else b).part(f'peel{i}_a', (x, -5, 1.7)).box(-1, 0, 0, 2, 7, 0, peel)
        q.part(f'peel{i}_tip', (0, 7, 0)).box(-1, 0, 0, 2, 6 + i % 3 * 2, 0, peel)
    for s, name in ((-1, 'r'), (1, 'l')):
        arm = c.part(f'arm_{name}', (4.25 * s, -6.5, 0))
        arm.box(-.75, -.5, -.75, 1.5, 14, 1.5, dry).box(-1, 12.5, -1, 2, 2, 2, joint)
        fo = arm.part(f'fore_{name}', (0, 13.5, 0))
        fo.box(-.75, 0, -.75, 1.5, 14, 1.5, dry)
        for j, (q, y) in enumerate(((arm, 1), (arm, 6), (fo, 1))):
            k = q.part(f'arm_{name}{j}_a', (0, y, .8)).box(-1, 0, 0, 2, 6, 0, peel)
            k.part(f'arm_{name}{j}_tip', (0, 6, 0)).box(-1, 0, 0, 2, 4 + j, 0, peel)
        ha = fo.part(f'hand_{name}', (0, 14, 0))
        ha.box(-1.5, 0, -.5, 3, 3, 1, pale)
        for i in range(4):
            g = ha.part(f'finger_{name}{i}', (-1.25 + i * .84, 3, 0), (-5, 0, 6 - i * 4))
            g.box(-.25, 0, -.25, .5, 3.5, .5, pale)
            g.part(f'finger_{name}{i}b', (0, 3.5, 0), (14, 0, 0)).box(-.25, 0, -.25, .5, 3.5, .5, pale)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (glutton, folded) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
