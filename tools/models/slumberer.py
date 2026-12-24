"""The Slumberer, an old giant of the world before the Darkness: geometry and materials. Run: python3 tools/models/slumberer.py

It lies with its chin on its paws; that is the resting pose, SlumbererModel lifts the head out of it.
In the game it is drawn three times as large, so one unit here is three pixels of a block there."""
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from beasts import column_cut


def moss_of(px, seed):
    p = px.p
    n = noise(p, .55, seed) * .55 + noise(p, 1.6, seed + 1) * .45
    return ramp(n, (38, 58, 30), (74, 104, 44), (112, 142, 62), (154, 176, 88)) + speck(px, seed + 2, 16)


def hide(px):
    """Coarse warm fur, combed downwards, with moss that has crept over everything that looks at the sky."""
    p = px.p
    hair = noise(p * (1.5, .3, 1.5), 1, 701) * .65 + noise(p, .25, 702) * .35
    rgb = ramp(hair, (50, 34, 24), (104, 72, 46), (156, 114, 74), (204, 164, 114)) + speck(px, 703, 13)
    pale = np.clip((p[:, 1] - 15) / 10, 0, 1)[:, None] * .35                 # the belly and the feet are lighter
    rgb = rgb * (1 - pale) + np.array((206, 172, 124)) * pale
    n = noise(p, .32, 704) * .7 + noise(p, 1.2, 705) * .3
    if px.part in ('body', 'thigh_r', 'thigh_l', 'shoulder_r', 'shoulder_l'):
        reach = .95 if px.face == 'down' else .62 - np.clip((p[:, 1] - 2) / 20, 0, 1) * .5 - .25 * px.fv
        k = n < reach
        edge = np.abs(n - reach) < .035
        rgb[k] = moss_of(px, 706)[k]
        rgb[edge] *= .62
        flower = k & (noise(np.floor(p * 1.0), 3.1, 709) > .93) & (px.face == 'down')
        rgb[flower] = (238, 196, 208)
    return (rgb,)


def face(px):
    """Short fur of the head; a lighter blaze runs from the brow to the nose."""
    p = px.p
    hair = noise(p * (1.6, .6, 1.6), 1, 711) * .6 + noise(p, .4, 712) * .4
    rgb = ramp(hair, (66, 44, 30), (120, 84, 54), (170, 128, 84)) + speck(px, 713, 11)
    x = np.abs(p[:, 0])
    k = np.clip(1.4 - x / (2.2 + noise(p, .8, 714)), 0, 1)[:, None] * .7
    if px.part in ('head', 'muzzle'): rgb = rgb * (1 - k) + ramp(hair, (182, 150, 108), (240, 216, 172)) * k
    if px.part == 'head' and px.face == 'down':
        g = noise(p, .5, 715) < .5
        rgb[g] = moss_of(px, 716)[g]
    if px.part == 'muzzle' and px.face in ('east', 'west', 'north'):
        dots = (np.sin(p[:, 1] * 4.2) > .75) & (np.sin((p[:, 2] + p[:, 0]) * 3.6) > .7) & (px.fv > .4)
        rgb[dots] = (62, 48, 44)
    return (rgb,)


def nose(px):
    rgb = ramp(noise(px.p, .9, 721), (30, 24, 28), (58, 46, 50)) + speck(px, 722, 6)
    if px.face == 'north':
        x, y = np.abs(px.local[:, 0]), px.fv
        rgb[(np.abs(x - 1.3) < .55) & (y > .45) & (y < .85)] = (10, 7, 10)
        rgb[(y < .2)] += 34
    return (rgb,)


def chin(px):
    rgb = face(px)[0]
    if px.face in ('north', 'east', 'west'): rgb[px.fv < .16] = (40, 26, 28)
    return (rgb,)


def lid(px):
    """Closed eyes: a soft fold with a dark line of lashes at the lower edge."""
    rgb = ramp(noise(px.p, .8, 731), (128, 88, 58), (176, 130, 88)) + speck(px, 732, 8)
    rgb[(np.sin(px.v * 4.2) > .86)] *= .8
    if px.face in ('north', 'up'): rgb[px.fv > .86] = (30, 20, 22)
    return (rgb,)


def iris(px):
    """An old lamp of an eye."""
    d = np.hypot((px.fu - .5), (px.fv - .5))
    if px.face != 'north': return np.tile((40., 28, 24), (len(px.p), 1)), None, Z3(len(px.p))
    ray = noise(np.stack([np.arctan2(px.fv - .5, px.fu - .5) * 3, d * 3, d * 0], 1), 1.5, 741)
    rgb = ramp(1 - d * 1.5 + (ray - .5) * .35, (120, 58, 10), (232, 146, 34), (255, 222, 120))
    glow = rgb * .8
    rim = px.edge < .5
    rgb[rim] = (44, 28, 22); glow[rim] = 0
    return rgb, None, glow


def pupil(px):
    rgb = np.tile((14., 9, 10), (len(px.p), 1))
    glow = Z3(len(px.p))
    if px.face == 'north':
        k = (px.fu > .45) & (px.fv < .42)
        rgb[k] = (255, 244, 214); glow[k] = (255, 244, 214)
    return rgb, None, glow


def horn(px):
    ring = np.sin(px.local[:, 1] * 3.4 + noise(px.p, .7, 751) * 1.4)
    rgb = ramp(noise(px.p, .9, 752) * .5 + ring * .22 + .3, (58, 46, 40), (118, 98, 78), (176, 154, 122), (212, 194, 160)) + speck(px, 753, 9)
    if px.part.endswith(('0', '1')):
        k = noise(px.p, .6, 754) < .42
        rgb[k] = moss_of(px, 755)[k]
    return (rgb,)


def claw(px):
    return (ramp(1 - px.fv * .5 - px.fu * .1, (52, 42, 40), (112, 96, 82), (164, 148, 124)) + speck(px, 761, 7),)


def bark(px):
    rgb = ramp(noise(px.p * (2, .5, 2), 1, 771), (46, 30, 32), (82, 54, 52), (116, 80, 72)) + speck(px, 772, 10)
    return (rgb,)


def blossom(px):
    n = noise(px.p, .9, 781) * .6 + noise(px.p, 2.1, 782) * .4
    rgb = ramp(n, (176, 104, 134), (226, 156, 180), (246, 198, 212), (255, 232, 236)) + speck(px, 783, 12)
    a = np.full(len(px.p), 255.)
    a[(noise(px.p, 1.7, 784) < .30) & (px.edge < 1.6)] = 0
    a[noise(px.p, 1.7, 785) < .16] = 0
    return rgb, a


def stone(px):
    rgb = ramp(noise(px.p, .8, 791), (74, 74, 78), (112, 112, 112), (148, 146, 140)) + speck(px, 792, 10)
    if px.face == 'down': rgb = rgb * .5 + moss_of(px, 793) * .5
    return (rgb,)


def cap(px):
    rgb = ramp(noise(px.p, .9, 801), (150, 84, 52), (198, 122, 72)) + speck(px, 802, 8)
    rgb[noise(px.p, 1.8, 803) > .76] = (240, 224, 196)
    return (rgb,)


def stalk(px):
    return (ramp(px.fv, (228, 214, 190), (176, 158, 134)) + speck(px, 804, 8),)


def brass(px):
    rgb = ramp(noise(px.p, .7, 811) * .6 + (1 - px.fv) * .4, (70, 46, 20), (144, 102, 40), (214, 168, 78)) + speck(px, 812, 8)
    rgb[px.fv > .85] *= .6
    k = noise(px.p, 1.1, 813) < .22
    rgb[k] = (78, 128, 104)
    return (rgb,)


def cord(px):
    return (np.where((np.sin(px.v * 6) > 0)[:, None], np.array((150., 40, 38)), np.array((104., 26, 30))),)


def grass(px):
    """Upright blades; the free end is the upper one."""
    col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 821)
    rgb = ramp(1 - px.fv * .8, (48, 72, 34), (100, 132, 54), (164, 184, 92)) + speck(px, 822, 14)
    a = np.where(px.fv < .75 * col + .05, 0, 255.)
    top = (px.fv < .75 * col + .22) & (col < .35)
    rgb[top] = (244, 206, 214)
    return rgb, a


def beard(px):
    hair = noise(px.p * (2.4, .3, 2.4), 1, 831)
    rgb = ramp(hair, (88, 74, 62), (156, 138, 114), (212, 196, 168)) + speck(px, 832, 12)
    k = noise(px.p, .5, 833) < .35
    rgb[k] = moss_of(px, 834)[k] * .85
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (2.2, .4, 2.2), .9, 835 + px.seed) < .06 + .24 * px.fv] = 0
    if px.box.part.name.endswith('_tip'): a[column_cut(px, 836, .25, .75)] = 0
    return rgb, a


def lump(part, w, y0, y1, z0, z1, cut):
    """A slice of a hill: two crossing boxes, no hard corner."""
    part.box(-w, y0, z0 + cut, 2 * w, y1 - y0, z1 - z0 - 2 * cut, hide)
    part.box(-w + cut, y0, z0, 2 * w - 2 * cut, y1 - y0, z1 - z0, hide)


def slumberer():
    m = Model('slumberer', (512, 128))
    r = m.root
    body = r.part('body', (0, 24, 0))
    for w, y0, y1, z0, z1, cut in ((17, -7, 0, -6, 29, 5), (16, -12, -7, -7, 28, 4.5), (13.5, -16.5, -12, -6, 25, 4), (10.5, -20, -16.5, -3, 21, 3.5), (6.5, -22.5, -20, 2, 16, 3)):
        lump(body, w, y0, y1, z0, z1, cut)
    # ---- what grew on its back while it slept
    tree = body.part('tree', (2.5, -22, 9), (4, 0, 7))
    tree.box(-1.25, -6, -1.25, 2.5, 7, 2.5, bark).box(-2, -.5, -2, 4, 1, 4, bark)
    top = tree.part('crown', (0, -6, 0), (-6, 0, -16))
    top.box(-1, -4, -1, 2, 4.5, 2, bark)
    top.box(-5, -8, -4.5, 10, 4, 9, blossom).box(-3.5, -10.5, -3, 7, 2.5, 6, blossom).box(-6.5, -6.5, -3, 4, 3, 6, blossom).box(3.5, -7, -2, 3.5, 3, 5, blossom)
    side = tree.part('bough', (0, -3.5, 0), (0, 30, 58))
    side.box(-.75, -5, -.75, 1.5, 5.5, 1.5, bark).box(-3, -8, -3, 6, 3.5, 6, blossom).box(-2, -9, -2, 4, 1, 4, blossom)
    body.part('rock0', (-7, -17, 17), (8, 25, -6)).box(-2.5, -4, -2, 5, 5, 4, stone).box(-1.5, -5, -1, 3, 1, 2.5, stone)
    body.part('rock1', (9.5, -13.5, 20), (-10, -20, 12)).box(-2, -3, -2, 4, 4, 4, stone)
    for i, (x, y, z, s) in enumerate(((-8.5, -16.5, 2, 1.0), (-10.5, -16.2, 4.5, .7), (-7, -19.5, 6, .6), (11.5, -12, 0, .9))):
        c = body.part(f'cap{i}', (x, y, z), (5, i * 40, -8 + i * 5))
        c.box(-.5 * s, -2.5 * s, -.5 * s, s, 2.6 * s, s, stalk).box(-1.75 * s, -3.75 * s, -1.75 * s, 3.5 * s, 1.4 * s, 3.5 * s, cap).box(-1.1 * s, -4.4 * s, -1.1 * s, 2.2 * s, .7 * s, 2.2 * s, cap)
    for i, (x, y, z) in enumerate(((-4, -22.5, 4), (5, -22.5, 14), (-3, -22.5, 14), (-9, -20, 9), (9, -20, 4), (8, -20, 17), (-11.5, -16.5, 12), (12, -16.5, 9), (0, -20, -1.5), (-14, -12, 6), (14.5, -12, 14), (6.5, -16.5, -4), (-6, -16.5, -4))):
        for j in range(2): body.part(f'tuft{i}_{j}', (x, y, z), (0, 25 + i * 31 + j * 90, 0)).box(-1.75, -3.25, 0, 3.5, 3.5, 0, grass)
    # ---- legs folded under it, the paws crossed in front
    for s, n in ((-1, 'r'), (1, 'l')):
        sh = body.part(f'shoulder_{n}', (12.5 * s, -8, -3), (0, 0, 7 * s))
        sh.box(-4.5, -5.5, -5, 9, 12, 11, hide).box(-3.5, -6.5, -3.5, 7, 1, 8, hide).box(-3.5, -3.5, -6.5, 7, 9, 1.5, hide)
        fo = body.part(f'fore_{n}', (11.5 * s, -3, -7), (0, (24 if s > 0 else 20) * s, 0))
        fo.box(-3.5, -2.5, -11, 7, 5.4, 14, hide).box(-3, -3.25, -8, 6, 1, 9, hide)
        pw = fo.part(f'paw_{n}', (0, .25, -11), (0, -8 * s, 0))
        pw.box(-4, -2.5, -5, 8, 5, 6.5, hide)
        for i in range(4):
            pw.box(-3.9 + i * 2, -1.6, -6.4, 1.8, 4, 2, hide).box(-3.4 + i * 2, .9, -7.6, .9, 1.4, 1.6, claw)
        th = body.part(f'thigh_{n}', (15 * s, -6, 19), (0, -6 * s, 6 * s))
        th.box(-4, -6.5, -7, 8.5 if s > 0 else 8, 12, 14, hide).box(-3, -8, -5, 6, 1.5, 10, hide)
        th.part(f'hind_{n}', (2.5 * s, 4, -6), (0, -10 * s, 0)).box(-3, -2, -6, 6, 4, 8, hide).box(-2.5, -.5, -7.2, 5, 2.4, 1.5, claw)
    tail = body.part('tail0', (-10, -3.5, 27), (0, 62, 0))
    k = tail
    for i, (w, L) in enumerate(((5, 8), (4.5, 8), (4, 7), (4.5, 6))):
        k.box(-w / 2, -w / 2 + (4 - w) * .2, -L, w, w, L + 1, hide if i < 3 else beard_box)
        if i < 3: k = k.part(f'tail{i + 1}', (0, .2, -L), (0, -26, 0))
    # ---- head
    neck = body.part('neck', (0, -11.5, -4))
    neck.box(-7, -6, -7, 14, 12, 9, hide).box(-5.5, -7, -5.5, 11, 1, 7, hide)
    head = neck.part('head', (0, .5, -6))
    head.box(-8, -6, -10, 16, 11, 11, face).box(-6.5, -7.5, -8.5, 13, 1.5, 9, face)
    head.box(-8.75, -.5, -7.5, 17.5, 5, 7, face)                                 # cheeks
    muz = head.part('muzzle', (0, -.5, -9.5))
    muz.box(-4.25, 0, -6.5, 8.5, 5.25, 7, face).box(-3, -1, -5, 6, 1.2, 5.5, face).box(-2.25, -.4, -7.25, 4.5, 2.8, 1.25, nose)
    jaw = head.part('jaw', (0, 4.5, -8.5))
    jaw.box(-3.75, 0, -6.5, 7.5, 2, 9, chin)
    for s, n in ((-1, 'r'), (1, 'l')):
        e = head.part(f'eye_{n}', (4.9 * s, -2.6, -10))
        e.box(-2, -1.75, -.25, 4, 3.5, .5, iris)
        e.part(f'pupil_{n}', (0, 0, -.3)).box(-.75, -.9, -.15, 1.5, 1.8, .3, pupil)
        head.part(f'lid_{n}', (4.9 * s, -4.6, -10)).box(-2.4, 0, -.85, 4.8, 4, 1.1, lid)
        head.part(f'under_{n}', (4.9 * s, -.5, -10)).box(-2.4, -.25, -.7, 4.8, .9, 1, face)
        head.part(f'brow_{n}', (4.9 * s, -4.9, -9.8), (0, 0, 7 * s)).box(-3, -1.5, -1.3, 6, 2, 2, face)
        ear = head.part(f'ear_{n}', (7.8 * s, -3, -3), (0, 12 * s, 38 * s))
        ear.box(0 if s > 0 else -5, -1.75, -.75, 5, 3.5, 1.5, face)
        ear.part(f'eartip_{n}', (4.75 * s, 0, 0), (0, 0, 16 * s)).box(0 if s > 0 else -4.5, -1.4, -.5, 4.5, 2.8, 1, face)
        h = head.part(f'horn_{n}0', (5.2 * s, -6.5, -2.5), (-14, 0, 28 * s))
        for i, (w, L) in enumerate(((4.6, 4.5), (4.4, 4.5), (4, 4.5), (3.4, 4.2), (2.7, 3.8), (1.8, 3.4))):
            h.box(-w / 2, -L, -w / 2, w, L + w * .3, w, horn)
            if i < 5: h = h.part(f'horn_{n}{i + 1}', (0, -L, 0), (-9, 0, 47 * s))
    for i in range(5):
        x = -3 + i * 1.5
        a = jaw.part(f'beard{i}', (x, 1.8, -5.5 + abs(i - 2) * .6), (0, -(i - 2) * 12, 0)).part(f'beard{i}_a', (0, 0, 0), (52, 0, 0)).box(-1, 0, 0, 2, 3, 0, beard)
        a.part(f'beard{i}_tip', (0, 3, 0), (10, 0, 0)).box(-1, 0, 0, 2, 2.5, 0, beard)
    bell = head.part('bell', (12.6, 1.5, -5.5))
    bell.box(-.3, -4, -.3, .6, 4.4, .6, cord).box(-1.6, .3, -1.6, 3.2, 2.8, 3.2, brass).box(-1, -.3, -1, 2, .6, 2, brass).box(-2, 3, -2, 4, .7, 4, brass)
    bell.part('clapper', (0, 2.5, 0)).box(-.5, 0, -.5, 1, 2, 1, claw)
    m.build()


def beard_box(px):
    return (beard(px)[0],)


if __name__ == '__main__': slumberer()
