"""Entity models of the mod: geometry and materials. Run: python3 tools/models/mobs.py (needs numpy and Pillow)."""
import math, sys
import numpy as np
from kit import Model, noise, grain, ramp

Z3 = lambda n: np.zeros((n, 3))


def speck(px, seed, amt):
    return (grain(px.p, seed) - .5)[:, None] * amt


# ==== Whisperer ===================================================================================================
def smoke(px):
    """Shadow flesh: almost black, with violet veins; dissolves toward the ground."""
    n = noise(px.p, .35, 3) * .6 + noise(px.p, 1.1, 4) * .4
    rgb = ramp(n, (8, 7, 12), (22, 18, 30), (42, 35, 56)) + speck(px, 5, 7)
    vein = np.abs(noise(px.p, .28, 9) - .5) < .022
    rgb[vein] = (44, 32, 66)
    top = px.edge < .5
    rgb[top] *= 1.25
    a = 240 - np.clip((px.p[:, 1] - 2) / 20, 0, 1) * 150
    return rgb, a


def bone(px):
    n = noise(px.p, .8, 13)
    rgb = ramp(n, (38, 34, 46), (74, 68, 82), (104, 97, 108)) + speck(px, 6, 12)
    return rgb, np.full(len(px.p), 245.)


def void(px):
    return Z3(len(px.p)) + (3, 2, 6), np.full(len(px.p), 250.)


def shroud(px):
    """Torn cloth, thinner and more ragged toward the end."""
    q = px.p * (1.4, .12, 1.4)
    n = noise(q, 1, 21 + px.seed)
    rgb = ramp(n, (7, 6, 11), (21, 17, 31), (30, 25, 42)) + speck(px, 7, 6)
    down = np.clip((px.p[:, 1] + 6) / 28, 0, 1)
    a = 225 - down * 165
    hole = noise(px.p * (1.6, .35, 1.6), .8, 31 + px.seed) < .12 + .42 * down
    tip = (px.box.part.name.endswith('_tip')) & (px.fv > .55 + .45 * noise(px.p * (2, 0, 2), 1, 5 + px.seed))
    a[hole | tip] = 0
    return rgb, a


def wisp_hair(px):
    """Smoke strands that rise from the skull."""
    n = noise(px.p * (1.5, .25, 1.5), 1, 41 + px.seed)
    rgb = ramp(n, (8, 6, 12), (30, 23, 44))
    a = 210 * np.clip(px.fv * 1.1 if px.box.part.name.endswith('_tip') else .55 + px.fv * .45, 0, 1)
    a[noise(px.p * (1.8, .5, 1.8), 1, 51 + px.seed) < .30 - .15 * px.fv] = 0
    return rgb, a


def whisper_face(px):
    rgb, a = smoke(px)
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx in (-1.25, 1.25):
            d = np.hypot((x - cx) * .9, (y + 4.6) * .8)
            rgb[d < 1.15] = (1, 1, 2)
            pupil = (np.abs(x - cx) < .5) & (np.abs(y + 4.5) < .5)
            glow[pupil] = (225, 228, 255)
            glow[(d < .8) & ~pupil] = (9, 8, 20)
        # skin pulled down in long folds toward the open jaw
        fold = (np.abs(np.sin(x * 3.1)) < .28) & (y > -3.2)
        rgb[fold] *= .45
        a[:] = 250
    return rgb, a, glow


def whisper_jaw(px):
    rgb, a = smoke(px)
    a[:] = 245
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        mouth = np.abs(x) < 1.05 - .05 * y
        rgb[mouth] = (0, 0, 1)
        thread = mouth & (np.abs((x + .25) % 1) < .5) & (noise(px.p, 1.2, 8) > .35)
        rgb[thread] = (52, 44, 62)       # strands of skin across the mouth
    return rgb, a


def finger(px):
    rgb, a = smoke(px)
    k = np.clip(px.fv, 0, 1)[:, None] if px.part.endswith('b') else 0
    return rgb * (1 - .5 * k) + np.array((70, 62, 84)) * .5 * k, np.full(len(px.p), 235.)


def arm(parent, side, name, pivot, rot, up, low, thick, mat, hand_mat, fmat, elbow, flen):
    """A long arm: shoulder, forearm, palm and four two-jointed fingers with a thumb."""
    s = side
    a = parent.part(f'arm_{name}', pivot, rot)
    t = thick
    a.box(-t / 2 - .25, -1, -t / 2 - .25, t + .5, 3, t + .5, mat).box(-t / 2, 2, -t / 2, t, up - 2, t, mat)
    f = a.part(f'fore_{name}', (0, up, 0), elbow)
    q = t - .5
    f.box(-t / 2, -.5, -t / 2, t, 2, t, mat).box(-q / 2, 1.5, -q / 2, q, low - 1.5, q, mat)
    h = f.part(f'hand_{name}', (0, low, 0), (0, 0, 0))
    h.box(-1.5, 0, -.5, 3, 2.5, 1, hand_mat)
    for i in range(4):
        x = -1.25 + i * .84
        ln = flen * (1, 1.15, 1.1, .85)[i]
        ln = round(ln * 2) / 2
        g = h.part(f'finger_{name}{i}', (x, 2.5, 0), (-6, 0, (6 - i * 4)))
        g.box(-.25, 0, -.25, .5, ln, .5, fmat)
        g.part(f'finger_{name}{i}b', (0, ln, 0), (18, 0, 0)).box(-.25, 0, -.25, .5, ln, .5, fmat)
    g = h.part(f'thumb_{name}', (-1.5 * s, .5, 0), (-10, 0, 28 * s))
    g.box(-.25, 0, -.25, .5, round(flen * 1.4) / 2 + 1, .5, fmat)
    return a


def ribs(part, y0, n, wide, z0, z1, mat, step=1.5, shrink=.35):
    """Ribs that wrap the chest and leave a gap at the breastbone."""
    for i in range(n):
        y = y0 + i * step
        w = wide - max(0, i - 1) * shrink
        w = round(w * 2) / 2
        d = z1 - z0
        for s in (-1, 1):
            part.box(w - .5 if s > 0 else -w, y, z0, .5, .5 if i % 2 else 1, d, mat)
            ln = w - .5 - i * .0
            part.box(.5 if s > 0 else -w + .5, y + (.5 if i > 1 else 0), z0 - .5, ln - .5, .5, .5, mat)


def whisperer():
    m = Model('whisperer', (128, 64))
    r = m.root
    body = r.part('body', (0, -1, 0), (4, 0, 0))
    body.box(-2.5, -1.5, -1.5, 5, 2.5, 3, smoke).box(-1.5, -5, -1, 3, 3.5, 2, smoke)
    chest = body.part('chest', (0, -4.5, 0), (9, 0, 0))
    chest.box(-2, -9, -1, 4, 9, 2.5, void)
    ribs(chest, -8.5, 6, 3.5, -1.5, 1.5, bone)
    chest.box(-.5, -8.5, -2.25, 1, 6, .5, bone)
    for i in range(6): chest.box(-.5, -9 + i * 1.75, 1.5, 1, 1, 1, bone)
    chest.box(-5, -10.5, -1, 10, 1.5, 2, smoke).box(-3.5, -9.5, 1, 7, 7, .5, smoke)
    neck = chest.part('neck', (0, -10.5, .25), (12, 0, 0))
    neck.box(-.75, -4, -.75, 1.5, 4.5, 1.5, smoke).box(-.5, -3, .5, 1, 1, .5, bone).box(-.5, -1.5, .5, 1, 1, .5, bone)
    head = neck.part('head', (0, -3.5, 0), (-20, 0, 0))
    head.box(-2.5, -8, -3, 5, 6.5, 5.5, whisper_face).box(-2, -9, -2, 4, 1, 4, smoke).box(-2, -1.5, -1.5, 4, 1.5, 3.5, smoke)
    head.box(-2.5, -1.5, -3, .5, 2, 1.5, smoke).box(2, -1.5, -3, .5, 2, 1.5, smoke)
    jaw = head.part('jaw', (0, -1.5, .5), (6, 0, 0))
    jaw.box(-2, 0, -3.5, 4, 5, 3, whisper_jaw)
    for i, (x, z, a, h) in enumerate(((-2, 1.5, -14, 7), (-.75, 2.25, -4, 9), (.75, 2.25, 6, 8), (2, 1.5, 15, 7), (-1.5, -.5, -8, 5), (1.5, -.5, 9, 6))):
        s = head.part(f'strand{i}', (x, -8, z), (-14 if z > 0 else -4, 0, a))
        s.box(-.75, -h, 0, 1.5, h, 0, wisp_hair)
        s.part(f'strand{i}_tip', (0, -h, 0), (-16, 0, a * .4)).box(-.75, -h, 0, 1.5, h, 0, wisp_hair)
    for side, name in ((-1, 'r'), (1, 'l')):
        arm(chest, side, name, (4.75 * side, -9.75, 0), (-6, 0, -4 * side), 11, 12, 2, smoke, smoke, finger, (-12, 0, 0), 3)
        lg = r.part(f'leg_{name}', (1.5 * side, 0, 0), (0, 0, 0))
        lg.box(-1, 0, -1, 2, 11, 2, smoke)
        lg.part(f'shin_{name}', (0, 11, 0), (4, 0, 0)).box(-.75, -.5, -.75, 1.5, 12, 1.5, smoke)
    # the shroud hangs from the hips in torn strips
    for i in range(9):
        t = i / 9 * 2 * math.pi
        x, z = math.sin(t) * 2.7, -math.cos(t) * 1.8
        c = body.part(f'cloth{i}', (x, -.5, z), (0, -math.degrees(t), 0))
        L = 9 + (i * 5) % 4
        k = c.part(f'cloth{i}_a', (0, 0, 0), (-7, 0, 0)).box(-1.25, 0, 0, 2.5, L, 0, shroud)
        k.part(f'cloth{i}_tip', (0, L, 0), (5, 0, 0)).box(-1.25, 0, 0, 2.5, L + 1, 0, shroud)
    for side, name in ((-1, 'r'), (1, 'l')):    # and from the shoulders
        for j in range(2):
            c = chest.part(f'cape_{name}{j}', (side * (1.5 + j * 2), -10, 1.6), (8, 0, -3 * side))
            c.box(-1, 0, 0, 2, 11, 0, shroud)
            c.part(f'cape_{name}{j}_tip', (0, 11, 0), (4, 0, 0)).box(-1, 0, 0, 2, 10, 0, shroud)
    m.build()


# ==== Weeper ======================================================================================================
def skin(px):
    """Drowned, stretched skin with bruises and dark veins."""
    n = noise(px.p, .4, 61) * .65 + noise(px.p, 1.3, 62) * .35
    rgb = ramp(n, (92, 86, 84), (134, 126, 118), (168, 160, 147)) + speck(px, 63, 14)
    bruise = noise(px.p, .22, 64)
    k = np.clip((bruise - .55) * 4, 0, .75)[:, None]
    rgb = rgb * (1 - k) + np.array((70, 52, 72)) * k
    vein = np.abs(noise(px.p, .3, 65) - .5) < .018
    rgb[vein] = rgb[vein] * .55 + (18, 12, 28)
    # hands and feet are stained dark
    if any(s in px.part for s in ('hand', 'finger', 'thumb', 'fore')):
        far = np.clip((px.local[:, 1] - 5) / 8, 0, 1) if 'fore' in px.part else np.ones(len(px.p))
        rgb = rgb * (1 - .78 * far[:, None]) + np.array((14, 10, 14)) * .78 * far[:, None]
    if 'shin' in px.part:
        far = np.clip((px.local[:, 1] - 4) / 8, 0, 1)[:, None]
        rgb = rgb * (1 - .7 * far) + np.array((20, 15, 17)) * .7 * far
    rgb[px.edge < .5] *= 1.06
    return (rgb,)


def claw(px):
    rgb = ramp(1 - px.fv if px.part.endswith('b') else np.ones(len(px.p)), (120, 108, 96), (22, 16, 20), (16, 12, 15))
    return (rgb + speck(px, 66, 8),)


def ribskin(px):
    rgb = skin(px)[0]
    return (rgb * 1.12 + (8, 7, 4),)


def hollow(px):
    n = noise(px.p, .7, 67)
    return (ramp(n, (30, 21, 26), (58, 44, 48)),)


def face(px):
    rgb = skin(px)[0] * 1.12
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx in (-1.5, 1.5):
            d = np.hypot((x - cx) * .85, (y + 3.6) * .8)
            rgb[d < 1.55] = rgb[d < 1.55] * .35 + (16, 8, 14)
            rgb[d < 1.1] = (4, 2, 4)
            pupil = (np.abs(x - cx) < .3) & (np.abs(y + 3.5) < .5)
            glow[pupil] = (255, 236, 214)
            glow[(d < .9) & ~pupil] = (34, 14, 12)
            wob = .22 * np.sin(y * 2.2 + cx)       # tears that burned into the skin
            tear = (np.abs(x - cx - wob) < .5) & (y > -3)
            rgb[tear] = (12, 7, 10)
            side = (np.abs(x - cx - wob + .75) < .25) & (y > -2) & (grain(px.p, 71) > .4)
            rgb[side] = (44, 30, 36)
        rgb[(np.abs(x) < .3) & (y > -2.8) & (y < -1.4)] *= .5
    return rgb, None, glow


def jaw_mat(px):
    rgb = skin(px)[0] * 1.05
    if px.face in ('down', 'north'):
        y = px.local[:, 1]
        if px.face == 'down': rgb[:] = (26, 6, 10)
        else:
            top = y < .75
            rgb[top] = np.where((np.floor(px.local[top, 0] * 2) % 2 == 0)[:, None], (178, 164, 132), (28, 8, 12))
    return (rgb,)


def maw(px):
    return (Z3(len(px.p)) + (12, 3, 6),)


def hair(px):
    n = noise(px.p * (2.6, .16, 2.6), 1, 81 + px.seed)
    rgb = ramp(n, (7, 6, 8), (22, 19, 22), (46, 41, 43)) + speck(px, 82, 5)
    a = np.full(len(px.p), 255.)
    if min(px.box.s) < .4:
        tip = px.box.part.name.endswith('_tip')
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.7, 83)
        if tip: a[px.fv > .35 + .75 * col] = 0
        a[(grain(px.p * (1, .22, 1), 84 + px.seed) < .10) & (px.fv > .2)] = 0
    return rgb, a


def cap(px):
    rgb, a = hair(px)
    if px.face == 'north': a[(px.fv > .35 + .6 * noise(px.p * (1.5, 0, 0), 1, 86)) & (np.abs(px.local[:, 0]) < 2.2)] = 0
    if px.face == 'up': a[:] = 0
    return rgb, a


def dress(px):
    """A burial dress, once white."""
    q = px.p * (1.2, .1, 1.2)
    n = noise(q, 1, 91) * .6 + noise(px.p, .35, 92) * .4
    rgb = ramp(n, (74, 68, 64), (122, 114, 104), (158, 149, 134)) + speck(px, 93, 13)
    down = np.clip((px.p[:, 1] + 10) / 28, 0, 1)
    stain = np.clip(down * 1.25 + noise(px.p, .5, 94) * .6 - .55, 0, .88)[:, None]
    rgb = rgb * (1 - stain) + np.array((30, 23, 24)) * stain
    lace = (np.floor(px.p[:, 1] * 2) % 7 == 0) & (np.floor(px.p[:, 0] * 2 + px.p[:, 2] * 2) % 2 == 0)
    rgb[lace] *= .72
    a = np.full(len(px.p), 255.)
    if min(px.box.s) < .4:
        hole = noise(px.p * (1.3, .4, 1.3), .9, 95 + px.seed) < .06 + .26 * down
        a[hole] = 0
        if px.box.part.name.endswith('_tip'):
            col = noise(np.stack([np.floor(px.u), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 96)
            a[px.fv > .45 + .6 * col] = 0
    elif px.box.inflate:
        a[noise(px.p, .45, 97) < .34] = 0
    return rgb, a


def thorn(px):
    n = noise(px.p, .9, 101)
    rgb = ramp(n, (12, 9, 16), (40, 28, 54)) + speck(px, 102, 8)
    glow = Z3(len(px.p))
    crack = np.abs(noise(px.p, .7, 103) - .5) < .06
    glow[crack] = (118, 34, 96)
    return rgb, None, glow


def ember_heart(px):
    d = np.hypot(px.fu - .5, px.fv - .5)
    glow = ramp(1 - d * 1.5, (60, 6, 30), (210, 40, 90), (255, 170, 190))
    return glow * .6, None, glow


def weeper():
    m = Model('weeper', (128, 64))
    r = m.root
    hips = r.part('hips', (0, -4, 1), (0, 0, 0))
    hips.box(-3, -1.5, -1.5, 6, 3.5, 3.5, dress)
    for i in range(10):
        t = (i + .5) / 10 * 2 * math.pi
        x, z = math.sin(t) * 3.1, .25 - math.cos(t) * 2.1
        c = hips.part(f'skirt{i}', (x, 0, z), (0, -math.degrees(t), 0))
        L = 8 + (i * 7) % 3
        k = c.part(f'skirt{i}_a', (0, 0, 0), (-9, 0, 0)).box(-1.5, 0, 0, 3, L, 0, dress)
        k.part(f'skirt{i}_tip', (0, L, 0), (5, 0, 0)).box(-1.5, 0, 0, 3, L + (i * 3) % 4 - 1, 0, dress)
    for side, name in ((-1, 'r'), (1, 'l')):
        lg = r.part(f'leg_{name}', (1.75 * side, -3, 1), (-6, 0, 0))
        lg.box(-1.25, 0, -1.25, 2.5, 13, 2.5, skin)
        sh = lg.part(f'shin_{name}', (0, 13, 0), (12, 0, 0))
        sh.box(-1, -.5, -1.25, 2, 2, 2, skin).box(-.75, 1, -.75, 1.5, 12, 1.5, skin)
        ft = sh.part(f'foot_{name}', (0, 13, 0), (-6, 0, 0))
        ft.box(-1, 0, -3, 2, 1, 4, skin)
    up = r.part('upper', (0, -5, 1), (20, 0, 0))
    up.box(-2, -6, -1, 4, 6.5, 2.5, skin).box(-.5, -5.5, 1.5, 1, 1, .5, ribskin).box(-.5, -3.5, 1.5, 1, 1, .5, ribskin)
    chest = up.part('chest', (0, -5.5, 0), (12, 0, 0))
    chest.box(-3, -8, -1.5, 6, 8, 3.5, hollow)
    ribs(chest, -7, 5, 3.5, -1.5, 2, ribskin, 1.5, .25)
    chest.box(-3.5, -8.5, -2, 7, 1.5, 4.5, skin).box(-4.5, -9, -1, 9, 1.5, 2.5, skin)
    chest.box(-3.5, -8.5, -2, 7, 6, 4, dress, .35)
    for i in range(5): chest.box(-.5, -8.5 + i * 1.75, 2, 1, 1, 1 if i in (0, 1) else .75 // .5 * .5, ribskin)
    chest.box(-3, -7, 2, 2, 4, .5, skin).box(1, -7, 2, 2, 4, .5, skin)
    neck = chest.part('neck', (0, -8.5, .25), (22, 0, 0))
    neck.box(-1, -4, -1, 2, 4.5, 2, skin).box(-.5, -3.5, 1, 1, 1, .5, ribskin).box(-.5, -1.75, 1, 1, 1, .5, ribskin)
    head = neck.part('head', (0, -3.5, 0), (-34, 0, 0))
    head.box(-3, -7.5, -3.5, 6, 7, 6, face).box(-2, -.5, -3, 4, .5, 4, maw)
    jaw = head.part('jaw', (0, -.5, 0), (10, 0, 0))
    jaw.box(-2, .5, -3.25, 4, 1.5, 3.5, jaw_mat).box(-1.5, 2, -3, 3, .5, 2, skin)
    head.box(-3, -7.5, -3.5, 6, 6, 6, cap, .3)
    strands = [(-2.5, -3.9, 0, 8), (-1.25, -4, 0, 6), (2.5, -3.9, 0, 9),       # over the face, one eye peeks out
               (-3.4, -2, 75, 9), (-3.4, 0, 90, 10), (3.4, -2, -75, 8), (3.4, 0, -90, 11),
               (-2.6, 2.8, 170, 11), (-1, 2.9, 180, 12), (.8, 2.9, 180, 11), (2.6, 2.8, 190, 12)]
    for i, (x, z, ry, L) in enumerate(strands):
        c = head.part(f'hair{i}', (x, -7, z), (0, ry, 0))
        k = c.part(f'hair{i}_a', (0, 0, 0), (-3, 0, 0)).box(-1, 0, 0, 2, L, 0, hair)
        k.part(f'hair{i}_tip', (0, L, 0), (4, 0, 0)).box(-1, 0, 0, 2, L, 0, hair)
    for side, name in ((-1, 'r'), (1, 'l')):
        arm(chest, side, name, (4.75 * side, -8, .25), (-40, 0, -5 * side), 12, 13, 2, skin, skin, claw, (-14, 0, 0), 2.5)
    # only the guardians of Citadels wear these
    crown = head.part('crown', (0, -7, -.5), (0, 0, 0))
    for i in range(9):
        t = i / 9 * 2 * math.pi
        k = crown.part(f'thorn{i}', (math.sin(t) * 3.2, 0, -math.cos(t) * 3.2), (18, -math.degrees(t), 0))
        L = (5, 7, 4.5, 6, 8)[i % 5]
        k.box(-.5, -L, -.5, 1, L + 1, 1, thorn)
        k.part(f'thorn{i}b', (0, -L, 0), (-26, 0, 0)).box(-.25, -L * .5 // .5 * .5, -.25, .5, L * .5 // .5 * .5, .5, thorn)
    heart = chest.part('heart', (0, -4.5, -2), (0, 0, 45))
    heart.box(-1, -1, -.5, 2, 2, 1, ember_heart)
    for i, (x, y, a) in enumerate(((-4, -9, -30), (4, -9, 30), (-2.5, -9, -12), (2.5, -9, 12))):
        chest.part(f'spike{i}', (x, y, 1), (-25, 0, a)).box(-.5, -6, -.5, 1, 6, 1, thorn)
    m.build()


# ==== The one that walks behind ===================================================================================
def imprint(px):
    n = noise(px.p, .3, 111) * .6 + noise(px.p, 1, 112) * .4
    rgb = ramp(n, (9, 8, 15), (22, 18, 34), (38, 31, 56)) + speck(px, 113, 7)
    glow = Z3(len(px.p))
    crack = np.abs(noise(px.p, .24, 114) - .5) < .013
    glow[crack] = (56, 38, 92)
    a = 225 - np.clip((px.p[:, 1] - 12) / 12, 0, 1) * 130
    a[(grain(px.p, 115) < .55 * np.clip((px.p[:, 1] - 15) / 9, 0, 1))] = 0
    return rgb, a, glow


def imprint_face(px):
    rgb, a, glow = imprint(px)
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        rgb[(np.abs(x) < 3.2) & (y > -6)] = (4, 3, 7)
        glow[:] = 0
        for cx in (-1.75, 1.75):
            glow[(np.abs(x - cx) < .75) & (np.abs(y + 3.75) < .3)] = (176, 146, 246)
    return rgb, a, glow


def old_cloth(px):
    n = noise(px.p * (1.2, .15, 1.2), 1, 121)
    rgb = ramp(n, (20, 16, 27), (45, 36, 54), (64, 53, 70)) + speck(px, 122, 8)
    hem = (px.p[:, 1] > -7.5) & (px.p[:, 1] < -6.8)
    a = np.full(len(px.p), 232.)
    if min(px.box.s) < .4:
        d = np.clip((px.p[:, 1] - 4) / 18, 0, 1)
        a -= d * 110
        a[noise(px.p * (1.4, .35, 1.4), .9, 123 + px.seed) < .08 + .34 * d] = 0
        if px.box.part.name.endswith('_tip'):
            col = noise(np.stack([np.floor(px.u), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 124)
            a[px.fv > .4 + .65 * col] = 0
    return rgb, a


def hood_front(px):
    rgb, a = old_cloth(px)
    if px.face == 'north': a[(np.abs(px.local[:, 0]) < 3) & (px.local[:, 1] > -7)] = 0
    if px.face == 'up': a[:] = 0
    return rgb, a


def dead_lamp(px):
    rgb = ramp(noise(px.p, 1, 131), (30, 26, 32), (66, 56, 58))
    glow = Z3(len(px.p))
    if px.face not in ('up', 'down'):
        g = (px.fu > .25) & (px.fu < .75) & (px.fv > .25) & (px.fv < .8)
        rgb[g] = (12, 10, 18)
        glow[g & (grain(px.p, 132) > .7)] = (40, 30, 70)
    return rgb, None, glow


def echo():
    m = Model('shadow_echo', (128, 32))
    r = m.root
    head = r.part('head', (0, 0, 0))
    head.box(-3.5, -7.5, -3.5, 7, 7.5, 7, imprint_face)
    r.part('hat', (0, 0, 0))
    hood = head.part('hood', (0, 0, 0))
    hood.box(-4, -8, -4, 8, 8.5, 8, hood_front, .3).box(-2.5, -8.5, 2, 5, 5, 3.5, old_cloth).box(-1.5, -7.5, 5, 3, 3.5, 2, old_cloth)
    body = r.part('body', (0, 0, 0))
    body.box(-4, 0, -2, 8, 12, 4, imprint)
    body.box(-4.5, -.5, -2.5, 9, 3, 5, old_cloth).box(-.5, 2.5, -2.5, 1, 1.5, .5, dead_lamp)
    body.box(-4, 9, -2, 8, 1.5, 4, old_cloth, .25)
    for i in range(4):
        c = body.part(f'cloak{i}', (-3.4 + i * 2.27, 1, 2.6), (5, 0, 0))
        c.box(-1.25, 0, 0, 2.5, 10, 0, old_cloth)
        c.part(f'cloak{i}_tip', (0, 10, 0), (4, 0, 0)).box(-1.25, 0, 0, 2.5, 10 - i % 2 * 2, 0, old_cloth)
    lamp = body.part('lamp', (4.6, 10.5, -.5), (0, 0, -6))
    lamp.box(-.25, 0, -.25, .5, 1.5, .5, dead_lamp).box(-1.25, 1.5, -1.25, 2.5, 3.5, 2.5, dead_lamp)
    for side, name in ((-1, 'right'), (1, 'left')):
        a = r.part(f'{name}_arm', (5 * side, 2, 0))
        a.box(-2.5 if side < 0 else -.5, -2, -1.5, 3, 11.5, 3, imprint)
        a.box(-3 if side < 0 else -.5, -2.5, -2, 3.5, 4, 4, old_cloth)
        lg = r.part(f'{name}_leg', (1.9 * side, 12, 0))
        lg.box(-1.75, 0, -1.75, 3.5, 12, 3.5, imprint)
    # pieces of the outline that never quite come back together
    for i, (x, y, z, s) in enumerate(((-6.5, -1, 1, 1.5), (-7.5, 3, 2, 1), (6.5, 0, 2, 1), (5.5, -4, 3, 1.5), (-5, -6, 3, 1))):
        body.part(f'shard{i}', (x, y, z), (20 * i, 35, 15)).box(-s / 2, -s / 2, -s / 2, s, s, s, imprint)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (whisperer, weeper, echo) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
