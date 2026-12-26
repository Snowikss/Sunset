"""The one who waits at the end of the first Epoch: geometry and materials. Run: python3 tools/models/extinct.py"""
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from lights import strip


def stone(px):
    """Skin burnt to slag: black plates, ash in the hollows, a few cracks where something is still warm."""
    p = px.p
    n = noise(p, .35, 801) * .6 + noise(p, 1.1, 802) * .4
    rgb = ramp(n, (16, 13, 16), (38, 32, 36), (68, 59, 60), (112, 101, 97)) + speck(px, 803, 10)
    vein = np.abs(noise(p * (1, .55, 1), .42, 804) - .5)
    rgb[vein < .035] = (9, 5, 7)
    rgb[px.edge < .5] *= 1.3
    ash = np.clip(-px.n[:, 1], 0, 1)[:, None] * noise(p, .6, 805)[:, None]
    rgb = rgb * (1 - .6 * ash) + np.array((150, 140, 132)) * .6 * ash
    glow = Z3(len(p))
    warm = (vein < .014) & (noise(p, .16, 806) > .56)
    glow[warm] = (150, 52, 18)
    rgb[warm] = (120, 44, 20)
    return rgb, None, glow


def bone(px):
    n = noise(px.p * (1, .4, 1), .8, 811)
    rgb = ramp(n, (58, 48, 46), (112, 98, 88), (160, 144, 126)) + speck(px, 812, 10)
    char = np.clip((noise(px.p, .3, 813) - .4) * 3, 0, .85)[:, None]
    rgb = rgb * (1 - char) + np.array((22, 17, 19)) * char
    rgb[px.edge < .5] *= 1.15
    return (rgb,)


def sun(px):
    """A core that went out: a ball of black glass, split, with the last coal at the bottom of the cracks."""
    p = px.local
    n = noise(p, .5, 821) * .6 + noise(p, 1.4, 822) * .4
    rgb = ramp(n, (6, 5, 8), (22, 18, 24), (46, 38, 44), (84, 72, 74))
    crack = np.minimum(np.abs(noise(p, .26, 823) - .5), np.abs(noise(p, .3, 824) - .52))
    glow = Z3(len(p))
    deep = np.clip((p[:, 1] + 5) / 9, .25, 1)              # the top has gone cold, the last coal lies below
    hot = np.clip(1 - crack / (.042 * deep), 0, 1) * deep
    k = hot > 0
    fire = ramp(hot, (70, 14, 6), (214, 74, 18), (255, 190, 96))
    glow[k] = fire[k]
    rgb[k] = fire[k]
    return rgb, None, glow


def gold(px):
    """What is left of a crown of rays: old gilding over iron, burnt at the broken ends."""
    n = noise(px.p, .7, 831) * .6 + noise(px.p, 2, 832) * .4
    rgb = ramp(n, (44, 30, 20), (104, 72, 34), (166, 122, 58), (214, 172, 96)) + speck(px, 833, 12)
    burnt = np.clip((noise(px.p, .22, 834) - .45) * 4, 0, .85)[:, None]
    rgb = rgb * (1 - burnt) + np.array((26, 20, 22)) * burnt
    rgb[px.edge < .5] *= 1.3
    return (rgb,)


def ray(px):
    rgb = gold(px)[0]
    a = np.full(len(px.p), 255.)
    half = px.w / 2 * (1 - px.fv * .9) if px.part.startswith('ray') else px.w / 2
    a[np.abs(px.u - px.w / 2) > half] = 0
    rgb[np.abs(px.u - px.w / 2) < .3] *= 1.35
    return rgb, a


def spike(px):
    rgb = gold(px)[0]
    return rgb, np.where(np.abs(px.u - px.w / 2) > px.w / 2 * (1 - px.fv * .9), 0., 255.)


def mask(px):
    """No face: a gilded disc with the features melted off, and two holes that kept looking."""
    rgb = gold(px)[0] * .9
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1] + 8.5          # the same on each of the boxes that make the disc
        ring = np.abs(np.hypot(x, y - 5) - 3.9) < .3
        rgb[ring] *= .45
        for s in (-1, 1):
            d = np.hypot((x - 1.45 * s) * 1.1, (y - 4.2) * .75)
            rgb[d < 1.15] = (6, 4, 6)
            glow[d < .42] = (255, 176, 92)
            run = (np.abs(x - 1.45 * s - .2 * np.sin(y * 1.4)) < .32) & (y > 4.6) & (y < 8 + s)
            rgb[run] = rgb[run] * .3
        split = np.abs(x + .35 * np.sin(y * 1.7)) < .2
        rgb[split] = (10, 6, 8)
    return rgb, None, glow


def cloth(px):
    """A mantle that was white and embroidered."""
    p = px.p
    fold = np.sin(px.u * 2.3 + noise(p * (1, .1, 1), .5, 841) * 5)
    rgb = ramp(np.clip(fold * .3 + .5 + (noise(p, .4, 842) - .5) * .7, 0, 1), (22, 18, 22), (56, 47, 50), (98, 86, 84), (142, 128, 120)) + speck(px, 843, 8)
    a = np.full(len(p), 255.)
    a[noise(p * (1.4, .4, 1.4), .9, 844 + px.seed) < .05 + .20 * px.fv] = 0
    glow = Z3(len(p))
    if px.box.part.name.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 845)
        end = .35 + .65 * col
        a[px.fv > end] = 0
        rim = (px.fv > end - .07) & (px.fv <= end)
        glow[rim] = (168, 58, 18)            # still smouldering along the edge
        rgb[rim] = (150, 60, 26)
    else:
        stitch = (np.abs(px.u - px.w / 2) < .5) & (np.sin(px.v * 3) > 0)
        rgb[stitch] = (150, 116, 62)
    return rgb, a, glow


def iron(px):
    rgb = ramp(noise(px.p, .9, 851), (22, 20, 24), (52, 47, 50), (92, 84, 82)) + speck(px, 852, 12)
    rgb[px.edge < .5] *= 1.3
    return (rgb,)


def chain(px):
    a = np.zeros(len(px.p))
    x, y = px.u - px.w / 2, px.v % 2.0
    a[(np.abs(np.abs(x) - .6) < .3) & (y > .3) & (y < 1.7) | (np.abs(x) < .6) & ((y < .4) | (y > 1.6))] = 255
    return iron(px)[0], a


def pane(px):
    """A Keeper's lantern without a light."""
    rgb = ramp(noise(px.p, .9, 861), (14, 13, 18), (36, 34, 42), (74, 70, 78))
    rgb[(px.edge < .5)] = (92, 70, 40)
    return (rgb,)


def ball(part, r, mat):
    """A round thing out of flat slices, each of two crossed boxes."""
    n = int(r * 2)
    for i in range(n):
        y = -r + i
        w = 2 * np.sqrt(max(0, r * r - (y + .5) ** 2))
        a, b = round(w * 2) / 2, round(w * .7 * 2) / 2
        part.box(-a / 2, y, -b / 2, a, 1, b, mat).box(-b / 2, y, -a / 2, b, 1, a, mat).box(-a * .43, y, -a * .43, a * .86, 1, a * .86, mat)


def lantern(parent, name, pivot, length):
    c = parent.part(name, pivot).box(-1, 0, 0, 2, length, 0, chain)
    c.box(-1.25, length, -1.25, 2.5, .75, 2.5, iron).box(-1, length + .75, -1, 2, 3, 2, pane).box(-1.25, length + 3.75, -1.25, 2.5, .5, 2.5, iron)
    return c


def extinct():
    m = Model('extinct', (256, 160))
    r = m.root
    for s, name in ((-1, 'r'), (1, 'l')):
        l = r.part(f'leg_{name}', (4 * s, -8, 0), (-16, 0, -3 * s))
        l.box(-2.5, -1, -2.5, 5, 9, 5, stone).box(-2, 8, -2, 4, 8, 4, stone).box(-2.5, 14, -3, 5, 3.5, 5, stone)
        k = l.part(f'shin_{name}', (0, 16, 0), (30, 0, 0))
        k.box(-1.5, 0, -1.5, 3, 9, 3, stone).box(-1, 8, -1, 2, 8, 2, bone)
        f = k.part(f'foot_{name}', (0, 15.5, 0), (-14, 0, 0))
        f.box(-2, -.5, -2.5, 4, 2, 4, stone)
        for i in range(3): f.part(f'toe_{name}{i}', ((i - 1) * 1.5, .5, -2.5), (0, -(i - 1) * 12, 0)).box(-.5, -.5, -4, 1, 1.5, 4, bone)
    b = r.part('body', (0, -8, 0))
    b.box(-6, -3, -3.5, 12, 4.5, 7, stone).box(-4, 1, -3, 8, 2, 6, stone).box(-6.5, -3.75, -4, 13, 1.5, 8, gold)
    for i in range(13):
        a = i * 360 / 13
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'hem{i}', (6.6 * x, -2.6, 4.9 * z), a, 4, 12, 9 + i * 5 % 7, cloth, -13)
    c = b.part('chest', (0, -3, 0), (22, 0, 0))
    for i in range(9): c.box(-1.25, -3 - i * 2.4, 4.4 - .35 * abs(i - 5), 2.5, 2, 2.5, bone)       # the spine
    for i in range(6):                                                                  # an open cage of ribs around the ball
        y, w = -5.5 - i * 2.5, (6, 7.5, 8.25, 8.5, 8.25, 7.5)[i]
        for s in (-1, 1):
            q = c.part(f'rib_{"r" if s < 0 else "l"}{i}', (1 * s, y, 5), (0, 0, 9 * s))
            q.box(0 if s > 0 else -w, -.5, -.5, w, 1.25, 1.25, bone)
            q.part(f'side_{"r" if s < 0 else "l"}{i}', (w * s, 0, 0)).box(-.6, -.5, -9.5, 1.2, 1.25, 10, bone)
            q.part(f'claw_{"r" if s < 0 else "l"}{i}', (w * s, 0, -9.5), (0, 24 * s, 0)).box(-(w * .52) if s > 0 else 0, -.5, -.5, w * .52, 1, 1, bone)
    ball(c.part('sun', (0, -11.5, -.5)), 6, sun)
    c.box(-11, -23.5, -3, 22, 4, 7, stone).box(-7, -25, -2.5, 14, 2, 6, stone).box(-3, -21, 3, 6, 6, 3, stone)
    for s, name in ((-1, 'r'), (1, 'l')):
        c.part(f'pad_{name}', (11 * s, -23, .5), (0, 0, 16 * s)).box(-3.5, -1.5, -4, 7, 1.5, 8, gold).box(-4.5, -.25, -4.5, 9, 1.25, 9, gold).box(-4, .75, -4, 8, 2.25, 8, stone).box(-2, -2.5, -2.5, 4, 1.25, 5, gold)
        for i in range(3): c.part(f'spike_{name}{i}', (s * (9.5 + i * 2.6), -25 + i * .9, .3), (180, 0, -(12 + i * 20) * s)).box(-1, 0, 0, 2, 6 - i, 0, spike)
        for i in range(3): strip(c, f'cape_{name}{i}', (s * (2 + i * 4), -23, 4.6), 180 - 6 * s * i, 4.5, 17, 13 + i * 3, cloth, -9)
    # the crown of a sun, standing behind the shoulders; a third of it is gone
    h = c.part('halo', (0, -28.5, 5.5), (-20, 0, 7))
    n = 18
    for i in range(n):
        if i in (3, 4, 5, 11, 14): continue
        a = 360 / n * i
        R = 11.5
        g = h.part(f'arc{i}', (R * np.sin(np.radians(a)), -R * np.cos(np.radians(a)), 0), (0, 0, a))
        g.box(-2.2, -.8, -.6, 4.4, 1.6, 1.2, gold)
        long = (7, 4)[i % 2]
        if i not in (7, 2): g.part(f'ray{i}', (0, -.8, 0), (180, 0, 0)).box(-1.25, 0, 0, 2.5, long, 0, ray)
    for i, (a, ln) in enumerate(((102, 5), (178, 8), (262, 6))):
        lantern(h.part(f'hook{i}', (11.5 * np.sin(np.radians(a)), -11.5 * np.cos(np.radians(a)), .3), (10, 0, -7)), f'lamp{i}', (0, 0, 0), ln)
    k = c.part('neck', (0, -23.5, -1.5), (30, 0, 0))
    k.box(-1.5, -5, -1.5, 3, 6, 3, bone)
    e = k.part('head', (0, -4.5, -.5), (-44, 0, 5))
    e.box(-3, -7, -2, 6, 7.5, 5, stone).box(-2.5, -8.5, -3, 5, 10, 1, mask).box(-5, -6, -3, 10, 5, 1, mask).box(-4.25, -7.5, -3, 8.5, 8, 1, mask)
    for i in range(3): strip(e, f'veil{i}', (1.9 * (i - 1), -6.5, 3.1), 180 - (i - 1) * 14, 2.5, 8, 7, cloth, -10)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = c.part(f'arm_{name}', (12.5 * s, -21, .5), (-26, 0, -12 * s))
        a.box(-2, -1, -2, 4, 7, 4, stone).box(-1.5, 6, -1.5, 3, 9, 3, stone)
        f = a.part(f'fore_{name}', (0, 14.5, 0), (-26, 0, 6 * s))
        f.box(-2, -1, -2, 4, 3, 4, stone).box(-1.5, 2, -1.5, 3, 12, 3, stone).box(-2.25, 10, -2.25, 4.5, 2, 4.5, gold)
        g = f.part(f'hand_{name}', (0, 14, 0), (6, 0, 0))
        g.box(-2.5, 0, -1, 5, 4, 2, stone)
        for i in range(4):
            q = g.part(f'finger_{name}{i}', (-2 + i * 1.33, 4, 0), (-14, 0, 8 - i * 5)).box(-.5, 0, -.5, 1, 4.5, 1, bone)
            q.part(f'finger_{name}{i}b', (0, 4.5, 0), (-24, 0, 0)).box(-.4, 0, -.4, .8, 4.5, .8, bone)
        g.part(f'thumb_{name}', (-2.5 * s, 1, 0), (-24, 0, 34 * s)).box(-.5, 0, -.5, 1, 4.5, 1, bone)
        lantern(f.part(f'cuff_{name}', (1.8 * s, 12, 0), (36, 0, 3 * s)), f'wrist_{name}', (0, 0, 0), 4 + s)
    m.build()


if __name__ == '__main__':
    extinct()
