"""The Darkness as she shows herself. SPOILERS: play first. Run: python3 tools/models/umbra.py (needs numpy and Pillow)."""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from kit import Model, grain, noise, ramp
from mobs import speck

Z3 = lambda n: np.zeros((n, 3))

FW, FH = 24, 32     # pixels of the face: twice as fine as the rest of her, the part is drawn at half size


def portrait():
    """The face, painted large and brought down to its pixels. Returns colours, alpha and glow."""
    K = 20
    im = Image.new('RGB', (FW * K, FH * K), (168, 170, 189))
    pts = lambda *q: [(x * K, y * K) for x, y in q]
    both = lambda q: (q, [(FW - x, y) for x, y in q])

    def soft(color, amount, blur, *polys):
        """A shade with soft edges."""
        m = Image.new('L', im.size)
        for q in polys: ImageDraw.Draw(m).polygon(pts(*q), fill=int(255 * amount))
        im.paste(Image.new('RGB', im.size, color), mask=m.filter(ImageFilter.GaussianBlur(blur * K)))

    dark, light = (104, 104, 132), (206, 208, 222)
    soft(light, .75, 1.6, [(8, 4), (16, 4), (15, 9), (12, 11), (9, 9)])                              # forehead
    soft(dark, .75, 1.1, *both([(0, 0), (3.6, 0), (3.3, 14), (4.6, 21), (8.5, 29), (0, 32)]))        # the sides turn away
    soft(dark, .50, .8, *both([(3.8, 19.5), (7.6, 22.5), (8.2, 25.5), (5.5, 24)]))                   # under the cheekbones
    soft(light, .60, .8, *both([(4.6, 18), (8.4, 18.2), (7.6, 20.2), (5.4, 19.6)]))                  # cheekbones
    soft(dark, .80, .55, *both([(4.6, 13), (9.8, 13.2), (9.9, 15.4), (4.8, 15.6)]))                  # eye sockets
    soft(dark, .40, .4, *both([(5.6, 17.3), (9.2, 17.2), (8.4, 18), (6.4, 18)]))
    soft(light, .85, .35, [(11.4, 13.5), (12.5, 13.5), (12.7, 20.6), (11.4, 20.6)])                  # the bridge of the nose
    soft(dark, .60, .35, [(12.8, 14), (13.4, 14.4), (13.9, 20.4), (13, 20.8)])
    soft((92, 88, 114), .85, .28, [(10.6, 21.2), (13.6, 21.2), (12.9, 21.9), (11.2, 21.9)])          # under its tip
    soft(dark, .45, .4, [(11.5, 22.3), (12.5, 22.3), (12.6, 23.4), (11.4, 23.4)])
    soft((84, 58, 84), .95, .16, [(9.7, 24.7), (11.3, 24), (12, 24.3), (12.7, 24), (14.3, 24.7), (12, 25.1)])     # lips
    soft((134, 100, 124), .95, .2, [(9.9, 24.9), (12, 25.2), (14.1, 24.9), (13, 26.3), (11, 26.3)])
    soft((44, 32, 52), .95, .1, [(9.6, 24.6), (12, 24.95), (14.4, 24.6), (12, 25.3)])
    soft(dark, .65, .35, [(10.8, 26.9), (13.2, 26.9), (12.8, 27.6), (11.2, 27.6)])
    soft(light, .50, .5, [(11, 28.2), (13, 28.2), (12.6, 29.6), (11.4, 29.6)])                       # chin
    glow = Image.new('RGB', im.size)
    for side in (0, 1):
        q = lambda p: pts(*both(p)[side])
        d = ImageDraw.Draw(im)
        d.polygon(q([(5.2, 15.6), (6.6, 14.7), (8.4, 14.8), (9.7, 16.2), (8.4, 17), (6.4, 16.9)]), fill=(150, 154, 176))
        iris = q([(6.5, 14.8), (8.5, 14.8), (8.5, 17), (6.5, 17)])
        d.polygon(iris, fill=(132, 150, 196)); ImageDraw.Draw(glow).polygon(iris, fill=(40, 50, 80))
        pupil = q([(7.1, 14.8), (8, 14.8), (8, 16.4), (7.1, 16.4)])
        d.polygon(pupil, fill=(16, 17, 30)); ImageDraw.Draw(glow).polygon(pupil, fill=(0, 0, 0))
        d.polygon(q([(4.2, 14.6), (6.4, 13.9), (8.6, 14), (10, 16), (8.5, 15), (6.6, 14.95), (5.2, 15.7)]), fill=(20, 19, 31))     # heavy lids
        d.polygon(q([(4.2, 11.6), (6.6, 10.5), (10, 11.6), (10, 12.2), (6.6, 11.4), (4.4, 12.2)]), fill=(46, 45, 64))               # brows
    out = Image.new('L', im.size)
    ImageDraw.Draw(out).polygon(pts((2.2, 0), (21.8, 0), (21.9, 15), (21, 20), (18.7, 25), (15.4, 29.6), (13.4, 31), (10.6, 31), (8.6, 29.6), (5.3, 25), (3, 20), (2.1, 15)), fill=255)
    small = lambda i: np.asarray(i.resize((FW, FH), Image.BOX), float)
    return small(im), np.where(small(out) > 127, 255., 0.), small(glow)


FACE = portrait()


def face(px):
    n = len(px.p)
    if px.face != 'north': return Z3(n), np.zeros(n)
    c, r = np.minimum((px.u * 2).astype(int), FW - 1), np.minimum((px.v * 2).astype(int), FH - 1)
    rgb = FACE[0][r, c] + speck(px, 702, 3)
    rgb *= (.66 + .34 * np.clip(px.fv / .34, 0, 1))[:, None]          # the shade of the hair
    return rgb / (.42 + .58 * px.ao)[:, None], FACE[1][r, c], FACE[2][r, c]


def flesh(px):
    rgb = ramp(noise(px.p, .5, 701), (150, 152, 172), (178, 180, 198), (190, 192, 208)) + speck(px, 702, 4)
    return rgb


def neck(px): return (flesh(px) * .84,)


def flesh1(px): return (flesh(px) * .8,)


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
    h.box(-2.5, -7.5, -3, 5, 5, 6, flesh1).box(-2, -2.5, -3, 4, 1.5, 5.5, flesh1).box(-1, -1, -3, 2, 1, 4, flesh1)
    h.part('face', (0, 0, -3.15)).box(-6, -15, 0, 12, 16, 1, face)       # UmbraModel draws it at half size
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
