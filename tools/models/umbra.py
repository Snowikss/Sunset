"""The Darkness as she shows herself. SPOILERS: play first. Run: python3 tools/models/umbra.py (needs numpy and Pillow)."""
import math
import numpy as np
from kit import Model, grain, noise, ramp
from mobs import speck

Z3 = lambda n: np.zeros((n, 3))

# One letter is one pixel of the face (12 by 15), the last three rows are the chin.
FACE = '''
aaaaaaaaaaaa
aassssssssaa
asshhhhhhssa
asshhhhhhssa
ssssssssssss
akkksssskkka
alllssssllla
lWipdssdpiWl
aWipdHHdpiWa
asddsHHsddsa
assssHHssssa
aassnssnssaa
aasssSSsssaa
aassmmmmssaa
aaassrrssaaa'''.split()
TONE = {'s': (171, 173, 190), 'h': (180, 182, 199), 'H': (190, 192, 208), 'a': (146, 147, 168), 'd': (142, 141, 163), 'k': (92, 90, 110), 'l': (24, 23, 34),
        'W': (112, 116, 140), 'i': (150, 164, 200), 'p': (20, 21, 34), 'n': (130, 130, 152), 'S': (158, 159, 178), 'm': (92, 74, 96), 'r': (138, 116, 138)}


def flesh(px):
    rgb = ramp(noise(px.p, .5, 701), (150, 152, 172), (178, 180, 198), (190, 192, 208)) + speck(px, 702, 4)
    return rgb


def head(px):
    rgb, glow = flesh(px), Z3(len(px.p))
    if px.face == 'north':
        c = np.floor((px.local[:, 0] + 3) * 2).astype(int)
        r = np.floor((px.local[:, 1] + 7.5) * 2).astype(int)
        for i in range(len(rgb)):
            k = FACE[min(r[i], 14)][min(max(c[i], 0), 11)]
            rgb[i] = TONE[k]
            if k == 'i': glow[i] = (44, 54, 84)
        rgb *= (.80 + .2 * np.clip((px.local[:, 1] + 8) / 3, 0, 1))[:, None]      # the shade of the hair, softer than the baked one
        rgb /= (.42 + .58 * px.ao)[:, None]
    return rgb, None, glow


def neck(px): return (flesh(px) * .84,)


def palm(px):
    """Pale at the wrist, ink at the fingertips."""
    y = px.local[:, 1] + (3 if 'finger' in px.part else 0)
    k = np.clip((y - .5) / 4.5 + (noise(px.p, 1.4, 711) - .5) * .5, 0, 1)[:, None]
    return (flesh(px) * (1 - k) + np.array((15, 14, 23)) * k,)


def night(px):
    """Cloth the colour of the hour after midnight. Toward the ground there are stars in it, and then it is no longer cloth."""
    p = px.p
    n = noise(p * (1.7, .10, 1.7), 1, 721 + px.seed % 5) * .7 + noise(p, .5, 722) * .3
    rgb = ramp(n, (11, 12, 21), (24, 27, 44), (44, 50, 76)) + speck(px, 723, 4)
    a, glow = np.full(len(p), 255.), Z3(len(p))
    low = np.clip((p[:, 1] - 5) / 19, 0, 1)
    rgb = rgb * (1 - .45 * low)[:, None]
    s = grain(p, 724)
    star = s > 1 - .016 * low - .001
    big = s > 1 - .0035 * low
    rgb[star], glow[star] = (112, 124, 160), (84, 96, 134)
    rgb[big], glow[big] = (222, 230, 250), (200, 212, 244)
    if px.part.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.5, 725)
        a[px.fv > .5 + .55 * col] = 0
        a[(grain(p, 726) < (px.fv - .35) * .8)] = 0
    return rgb, a, glow


def bodice(px):
    """The upper dress is plain, closed to the chin, with one dull seam of silver."""
    rgb = ramp(noise(px.p * (1.5, .3, 1.5), 1, 731), (15, 16, 26), (27, 30, 47), (43, 48, 70)) + speck(px, 732, 4)
    x, y = np.abs(px.p[:, 0]), px.p[:, 1]
    if px.face == 'north':
        rgb[(x < .5) & (np.floor(y * 2) % 3 == 0)] = (126, 134, 160)
        fold = np.abs(x - 1.6 - np.clip(y, -3, 8) * -.12) < .28
        rgb[fold] = rgb[fold] * .55
    return (rgb,)


def silver(px):
    rgb = ramp(noise(px.p * (.8, 2, .8), 1, 741), (72, 77, 98), (126, 134, 160), (184, 192, 214)) + speck(px, 742, 8)
    return (rgb,)


def hair(px):
    n = noise(px.p * (2.6, .14, 2.6), 1, 751 + px.seed)
    rgb = ramp(n, (6, 6, 11), (17, 18, 29), (42, 47, 70)) + speck(px, 752, 4)
    a = np.full(len(px.p), 255.)
    if min(px.box.s) < .4:
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.7, 753)
        if px.part.endswith('_tip'): a[px.fv > .45 + .6 * col] = 0
    return rgb, a


def fringe(px):
    """Parted in the middle, drawn aside like a curtain."""
    rgb, a = hair(px)
    x, y = np.abs(px.local[:, 0]), px.v
    a[y > .5 + (x / 3.3) ** 2.4 * 5] = 0
    if px.face == 'up': a[:] = 0
    return rgb, a


def corona(px):
    """The rim of a covered sun."""
    rgb = np.tile(np.array((9., 9, 15)), (len(px.p), 1)) + speck(px, 761, 5)
    glow = Z3(len(px.p))
    if px.face in ('north', 'south', 'up'):
        lit = (px.v > px.h - .5) if px.face != 'up' else np.ones(len(px.p), bool)
        rgb[lit], glow[lit] = (74, 80, 102), (112, 120, 150)
    return rgb, None, glow


def umbra():
    m = Model('umbra', (192, 128))
    r = m.root
    body = r.part('body', (0, 6, 0))
    # under the strips there is a plain gown, so that nothing shows between them
    for y, h, w, d in ((-1, 4, 6, 4), (2.5, 4.5, 7.5, 5.5), (6.5, 5, 9, 7), (11, 5, 10.5, 8.5)): body.box(-w / 2, y, -d / 2, w, h, d, night)
    for i in range(16):
        t = i / 16 * 2 * math.pi
        rx, rz = 2.9, 2.0
        c = body.part(f'skirt{i}', (math.sin(t) * rx, -.4, -math.cos(t) * rz), (0, -math.degrees(t), 0))
        a = c.part(f'skirt{i}_a', (0, 0, 0), (-12.5 - 1.5 * (i % 2), 0, 0)).box(-1.6, 0, 0, 3.2, 10, 0, night)
        a.part(f'skirt{i}_tip', (0, 10, 0), (-4, 0, 0)).box(-1.9, 0, 0, 3.8, 9.5, 0, night)
    chest = body.part('chest', (0, 0, 0))
    chest.box(-2.75, -4, -1.6, 5.5, 4.5, 3.2, bodice).box(-3.25, -8, -1.9, 6.5, 4.5, 3.8, bodice).box(-4.25, -8.5, -1.5, 8.5, 1.6, 3, bodice)
    chest.box(-3, -.6, -1.85, 6, .9, 3.7, silver)
    nk = chest.part('neck', (0, -8.4, 0))
    nk.box(-1.15, -2.4, -1.15, 2.3, 2.8, 2.3, neck).box(-1.6, -1.5, -1.5, 3.2, 1.8, 3, bodice).box(-1.7, -1.7, -1.6, 3.4, .5, 3.2, silver)
    h = nk.part('head', (0, -2.1, 0))
    h.box(-3, -7.5, -3, 6, 6, 6, head).box(-2.5, -1.5, -3, 5, 1, 5, head).box(-2, -.5, -3, 4, .5, 4, head)
    h.box(-3.3, -7.9, -2.7, 6.6, 5.5, 6.1, hair).box(-3.15, -3, -.6, 6.3, 3.2, 3.9, hair).box(-2.7, -8.4, -2.3, 5.4, .8, 5.2, hair)
    h.part('fringe', (0, -7.9, -3.3)).box(-3.5, 0, 0, 7, 5, .5, fringe)
    for i, (x, z, a, w, l) in enumerate(((-3.25, -1.6, 82, 2.4, 9), (-3.3, 1.2, 96, 3, 13), (-2.4, 3.4, 160, 3, 15), (-.8, 3.6, 176, 3, 17), (.8, 3.65, -176, 3, 16), (2.4, 3.4, -160, 3, 15), (3.3, 1.2, -96, 3, 13), (3.25, -1.6, -82, 2.4, 9))):
        c = h.part(f'lock{i}', (x, -5.5, z), (0, a, 0))
        k = c.part(f'lock{i}_a', (0, 0, 0), (-5, 0, 0)).box(-w / 2, 0, 0, w, l, 0, hair)
        k.part(f'lock{i}_tip', (0, l, 0), (-5, 0, 0)).box(-w / 2, 0, 0, w, l * .75, 0, hair)
    # it stands behind the head and does not turn with it
    halo = chest.part('halo', (0, -14.6, 4.6))
    n, R = 24, 7.45
    for i in range(n):
        t = i / n * 360
        thick = 1 + 1 * (.5 - .5 * math.cos(math.radians(t))) ** 1.5       # heavier below: a sun that is almost covered
        if i in (3, 4): continue                                             # and broken in one place
        thick = round(thick * 2) / 2
        halo.part(f'arc{i}', (0, 0, 0), (0, 0, t)).box(-1, -R - thick, 0, 2, thick, .5, corona)
    for s, q in ((-1, 'r'), (1, 'l')):
        a = chest.part(f'arm_{q}', (4.2 * s, -7.6, 0), (-10, 0, -4 * s))
        a.box(-1.1, -.6, -1.2, 2.2, 7.4, 2.4, bodice)
        f = a.part(f'fore_{q}', (0, 6.4, 0), (-68, 42 * s, 0))
        f.box(-1, 0, -1, 2, 5.4, 2, bodice).box(-1.25, 4.4, -1.25, 2.5, 1, 2.5, silver)
        f.part(f'sleeve_{q}', (0, 1, 1), (58, 0, 0)).box(-1.3, 0, 0, 2.6, 6, 0, night).part(f'sleeve_{q}_tip', (0, 6, 0), (5, 0, 0)).box(-1.3, 0, 0, 2.6, 5, 0, night)
        p = f.part(f'hand_{q}', (0, 5.3, 0), (12, 0, 0))
        p.box(-.6, 0, -.85, 1.2, 2.2, 1.7, palm)
        for i in range(4): p.part(f'finger_{q}{i}', (0, 2.1, -.63 + i * .42), (0, 0, 0)).box(-.35, 0, -.2, .7, 2.4 - abs(i - 1.4) * .35, .4, palm)
        p.part(f'thumb_{q}', (0, .5, -.8), (-28, 0, 0)).box(-.3, 0, -.4, .6, 1.8, .5, palm)
    m.build()


if __name__ == '__main__': umbra()
