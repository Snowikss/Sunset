"""Mother Moth and the Deaf Ringer: geometry and materials. Run: python3 tools/models/beasts.py [moth ringer]"""
import sys
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from lights import strip


def column_cut(px, seed, start, spread):
    """The ragged lower end of a strip."""
    col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, seed)
    return px.fv > start + spread * col


# ==== Mother Moth =================================================================================================
def down(px):
    """Soft grey-white fur with darker rings and a little rust in it."""
    p = px.p
    hair = noise(p * (2.4, .5, 2.4), 1, 601)
    rgb = ramp(hair * .6 + noise(p, .3, 602) * .4, (92, 82, 78), (158, 146, 134), (212, 203, 188), (236, 230, 218)) + speck(px, 603, 12)
    ring = np.abs(np.sin(p[:, 1] * .42 + noise(p, .4, 604) * 1.4)) < .16
    rgb[ring] = rgb[ring] * .55 + (30, 16, 12)
    return (rgb,)


def fluff(px):
    rgb = down(px)[0]
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (2.2, .4, 2.2), .9, 605 + px.seed) < .10 + .30 * px.fv] = 0
    if px.box.part.name.endswith('_tip'): a[column_cut(px, 606, .25, .75)] = 0
    return rgb, a


def abdomen(px):
    """Rings of fur over tight skin; something shines through between them."""
    rgb = down(px)[0]
    glow = Z3(len(px.p))
    if px.face not in ('up', 'down'):
        seam = np.clip((px.fv - .72) / .28, 0, 1)
        n = noise(px.p, .8, 611)
        skin = ramp(n, (74, 34, 30), (142, 78, 56), (206, 138, 92))
        k = (seam > .15 + .25 * n)
        rgb[k] = skin[k]
        glow[k] = (skin * (.25 + .45 * n[:, None]))[k]
    return rgb, None, glow


def porcelain(px):
    """A woman's face, calm, with closed eyes. It is a mask, and it is too small for the head behind it."""
    p = px.local
    rgb = ramp(noise(px.p, .6, 621), (196, 186, 172), (226, 219, 206), (243, 238, 228)) + speck(px, 622, 4)
    if px.face == 'north':
        x, y = p[:, 0], p[:, 1] - px.box.o[1]
        h = px.h
        for s in (-1, 1):
            cx = s * 1.25
            lid = (np.abs(y - (h * .47 + .32 * ((x - cx) / .9) ** 2 * -1 + .32)) < .27) & (np.abs(x - cx) < .95)
            rgb[lid] = (58, 38, 38)
            lash = (np.abs(x - cx) < .95) & (y > h * .52) & (y < h * .52 + .9) & (np.sin(x * 9) > .55)
            rgb[lash] = (92, 66, 62)
            run = (np.abs(x - cx - s * .12 * np.sin(y * 2)) < .26) & (y > h * .54) & (y < h * .93)
            rgb[run] = rgb[run] * .45 + (18, 10, 12)
            brow = (np.abs(y - h * .28 - .14 * s * (x - cx)) < .2) & (np.abs(x - cx) < .8)
            rgb[brow] *= .78
        nose = (np.abs(x) < .3) & (y > h * .42) & (y < h * .66)
        rgb[nose] = rgb[nose] * .88
        mouth = (np.abs(y - h * .79) < .27) & (np.abs(x) < .8)
        rgb[mouth] = (112, 44, 44)
        crack = (np.abs(x - 1.2 + .5 * np.sin(y * 1.8) + y * .15) < .15) & (y < h * .45)
        rgb[crack] = (40, 28, 30)
    else: rgb *= .72
    return (rgb,)


def eye(px):
    """Behind the mask, the real ones: black and faceted."""
    q = np.floor(px.p * 1.4)
    cell = noise(q, 2.7, 631)
    rgb = ramp(cell, (10, 7, 12), (30, 20, 30), (66, 40, 46))
    glow = Z3(len(px.p))
    k = cell > .72
    glow[k] = (118, 40, 26)
    return rgb, None, glow


def feather(px):
    """Antennae: a stem with combs on both sides."""
    x, y = px.u - px.w / 2, px.v
    rgb = ramp(noise(px.p, 1, 641), (70, 54, 46), (142, 122, 102), (196, 180, 156))
    k = 1 - np.abs(px.fv - .45) * 1.5
    a = np.where((np.abs(x) < .3) | ((np.abs(x) < px.w * .5 * k) & (np.floor(y * 2 + np.abs(x) * 1.2) % 2 == 0)), 255., 0.)
    return rgb, a


def chitin(px):
    rgb = ramp(noise(px.p * (1, .4, 1), .8, 651), (34, 24, 26), (74, 54, 50), (118, 92, 80)) + speck(px, 652, 10)
    rgb[px.edge < .5] *= 1.2
    return (rgb,)


def hand(px):
    """Two of its limbs end in hands. Long, white, well kept."""
    k = px.fv[:, None] if px.part.endswith('b') else np.zeros((len(px.p), 1))
    rgb = ramp(noise(px.p, .7, 661), (160, 148, 138), (202, 191, 178), (226, 217, 204))
    return (rgb * (1 - .7 * k) + np.array((36, 22, 26)) * .7 * k,)


def swaddle(px):
    """What it carries: a bundle in its own silk. It does not move."""
    n = noise(px.p * (1, 2.6, 1), .8, 671)
    rgb = ramp(n, (120, 112, 104), (182, 174, 162), (224, 218, 206))
    band = np.abs(np.sin(px.p[:, 1] * 2.2 + px.p[:, 0] * .7)) < .2
    rgb[band] *= .66
    return (rgb,)


SPAN = (26, 22)          # length of the inner and the outer plate of the fore wing


def wing(px):
    """Fore and hind wings: ash white and rust, veins, a big eye that watches, burnt holes along the rim."""
    name = px.box.part.name
    hind = 'hind' in name
    total = 26 if hind else sum(SPAN)
    x = np.abs(px.local[:, 0]) + (SPAN[0] if 'outer' in name else 0)
    H = px.box.s[1]
    a = x / total
    b = (px.local[:, 1] - px.box.o[1]) / H                                      # 0 top, 1 bottom
    q = np.stack([x, b * H, np.full(len(x), 3. if hind else 0.)], 1)
    wob = (noise(q, .22, 681) - .5)
    if hind:
        top, low = .02 + .10 * a ** 2, .55 + .45 * np.sin(np.clip(a * 2.7 + .25, 0, np.pi)) + .05 * np.sin(a * 26)
        inside = (b > top) & (b < low) & (a < .97 - .25 * (b - .45) ** 2)
        ex, ey, er = 13.5, H * .52, 4.6
    else:
        top = .50 * (1 - a) ** 1.6 + .02 * np.sin(a * 9)
        low = .60 + .30 * np.sin(np.clip(a * 2.6, 0, np.pi)) - .22 * np.clip(a - .72, 0, 1) * 3 + .03 * np.sin(a * 34)
        inside = (b > top) & (b < low) & (a < 1 - .30 * np.clip(b - .2, 0, 1) ** 1.3)
        ex, ey, er = 29, H * .45, 5.4
    ang = np.arctan2(b * H - H * .5, x + 3)
    n = noise(q, .35, 682) * .5 + noise(q * (.4, 1.6, 1), .8, 683) * .5
    rgb = ramp(n, (112, 100, 92), (174, 162, 146), (218, 209, 192))
    # bands that follow the rim
    r = np.hypot(x * .9, (b - .5) * H * 1.1) / total + wob * .10
    for at, w, c in ((.34, .030, (96, 48, 34)), (.42, .014, (52, 32, 30)), (.80, .045, (108, 56, 36)), (.90, .030, (44, 30, 30))):
        k = np.clip(1 - np.abs(r - at) / w, 0, 1)[:, None]
        rgb = rgb * (1 - .85 * k) + np.array(c, float) * .85 * k
    vein = np.abs(np.sin(ang * 11 + wob * 1.2)) < .10 + .10 * (1 - a)
    rgb[vein] *= .62
    rgb *= (.78 + .3 * np.clip(a * 1.6, 0, 1))[:, None]
    d = np.hypot(x - ex, b * H - ey)
    glow = Z3(len(x))
    for rad, c in ((er * 1.18, (46, 28, 28)), (er, (196, 142, 78)), (er * .80, (122, 52, 34)), (er * .60, (14, 9, 12))):
        k = d < rad
        rgb[k] = np.array(c, float) + speck(px, 684, 10)[k]
    ring = (np.abs(d - er * .90) < er * .09)
    glow[ring] = (150, 86, 34)
    spark = np.hypot(x - ex + er * .22, b * H - ey + er * .22) < er * .15
    rgb[spark] = (244, 236, 214); glow[spark] = (230, 206, 160)
    hole = (noise(q, .55, 685) > .80 - .10 * np.clip(r - .7, 0, 1) * 3) & (r > .55) & (d > er * 1.3)
    near = (noise(q, .55, 685) > .73 - .10 * np.clip(r - .7, 0, 1) * 3) & (r > .55) & (d > er * 1.3)
    rgb[near] *= .4
    edge = ~((b > top + .035) & (b < low - .035))
    rgb[edge] *= .6
    alpha = np.where(inside & ~hole, 255., 0.)
    glow[alpha == 0] = 0
    return rgb, alpha, glow


def moth():
    m = Model('moth', (256, 128))
    r = m.root
    b = r.part('body', (0, 0, 0))
    b.box(-4, -6, -3.5, 8, 9, 8, down).box(-3, -7, -2.5, 6, 11, 6, down).box(-4.5, -4.5, -2.5, 9, 6, 6, down)
    for i in range(12):                                                  # the ruff
        a = i * 30 + 15
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'ruff{i}', (3.2 * x, -5.6, .5 + 3.2 * z), a, 3.25, 3, 3 + i % 3, fluff, 32)
    for i in range(8):
        a = i * 45
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'coat{i}', (3.4 * x, .6, .5 + 3.2 * z), a, 3.5, 3, 3 + i % 2, fluff, 14)
    q = b
    for i, (w, L) in enumerate(((7, 5.5), (7.5, 6), (6.5, 6), (5, 5.5), (3, 4.5))):
        q = q.part(f'tail{i}', (0, 2.8 if i == 0 else Lp - .5, .6 if i == 0 else 0), (14 if i else 6, 0, 0))
        q.box(-w / 2, 0, -w / 2, w, L, w, abdomen).box(-w / 2 - .5, .75, -w / 2 + .75, w + 1, L - 2.5, w - 1.5, down)
        Lp = L
    n = b.part('neck', (0, -6, -.5))
    h = n.part('head', (0, -1.5, -.5), (0, 0, 0))
    h.box(-3, -5.5, -2.5, 6, 6.5, 5.5, down).box(-2, -6.5, -1.5, 4, 1, 4, down)
    for s, name in ((-1, 'r'), (1, 'l')):
        h.part(f'eye_{name}', (3 * s, -2.8, -.6), (0, -14 * s, 0)).box(-1 if s > 0 else -1.5, -2.25, -1.75, 2.5, 4.5, 4, eye)
        an = h.part(f'feeler_{name}', (1.3 * s, -5.8, -1.8), (24, 0, 26 * s))
        an.box(-2.25, -8, 0, 4.5, 8, 0, feather)
        an.part(f'feeler_{name}2', (0, -8, 0), (26, 0, 10 * s)).box(-1.75, -7, 0, 3.5, 7, 0, feather)
    h.part('mask', (0, -2.3, -2.9), (4, 0, 0)).box(-2.25, -3, -.75, 4.5, 6, 1, porcelain).box(-1.5, 3, -.75, 3, .75, .75, porcelain).box(-1.75, -3.75, -.5, 3.5, .75, .75, porcelain)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = b.part(f'arm_{name}', (3.4 * s, -3.6, -2.4), (-32, 0, -20 * s))
        a.box(-.75, 0, -.75, 1.5, 9, 1.5, chitin)
        f = a.part(f'fore_{name}', (0, 8.8, 0), (-78, 0, 42 * s))
        f.box(-.5, 0, -.5, 1, 9, 1, hand)
        g = f.part(f'hand_{name}', (0, 9, 0), (18, 0, 0))
        g.box(-1.25, 0, -.5, 2.5, 2.25, 1, hand)
        for i in range(4):
            k = g.part(f'finger_{name}{i}', (-1 + i * .67, 2.25, 0), (-8, 0, 6 - i * 4)).box(-.25, 0, -.25, .5, 2.75, .5, hand)
            k.part(f'finger_{name}{i}b', (0, 2.75, 0), (-20, 0, 0)).box(-.25, 0, -.25, .5, 2.75, .5, hand)
        for i in range(2):                                              # the other legs hang and twitch
            l = b.part(f'leg_{name}{i}', (3 * s, -1 + i * 2.4, -2.6 + i), (-34 + i * 26, 0, -48 * s))
            l.box(-.5, 0, -.5, 1, 9, 1, chitin)
            l.part(f'shin_{name}{i}', (0, 9, 0), (30, 0, 62 * s)).box(-.25, 0, -.25, .75, 11, .75, chitin)
        w = b.part(f'wing_{name}', (2.6 * s, -4, 3.6), (0, 0, 0))
        w.box(0 if s > 0 else -SPAN[0], -22, 0, SPAN[0], 34, 0, wing)
        w.part(f'outer_{name}', (SPAN[0] * s, 0, 0)).box(0 if s > 0 else -SPAN[1], -22, 0, SPAN[1], 34, 0, wing)
        b.part(f'hind_{name}', (2.4 * s, -.5, 3.9), (0, 0, 0)).box(0 if s > 0 else -26, -4, 0, 26, 28, 0, wing)
    c = b.part('bundle', (0, -.5, -6.6), (10, 0, 16))
    c.box(-1.75, -3, -1.75, 3.5, 6.5, 3.5, swaddle).box(-1.25, -4.25, -1.25, 2.5, 1.5, 2.5, swaddle).box(-1.25, 3.5, -1.25, 2.5, 1.25, 2.5, swaddle)
    m.build()


# ==== Deaf Ringer =================================================================================================
CRACK = lambda y: 1.5 + 1.1 * np.sin(y * .9) + .5 * np.sin(y * 2.3 + 1)


def bronze(px):
    """An old church bell: green in the hollows, bright where the hammer lands, a belt of letters nobody can read."""
    p = px.p
    y = px.local[:, 1]
    n = noise(p, .4, 701) * .6 + noise(p * (1, .3, 1), .9, 702) * .4
    rgb = ramp(n, (42, 32, 26), (86, 64, 42), (132, 98, 56), (168, 128, 74)) + speck(px, 703, 10)
    green = np.clip((noise(p * (1, .22, 1), .8, 704) - .48) * 4, 0, .8)[:, None]
    rgb = rgb * (1 - green) + ramp(n, (34, 62, 56), (62, 104, 92), (98, 142, 122)) * green
    if px.face not in ('up', 'down'):
        for at, w in ((-3.2, .3), (-7.6, .3), (-11.6, .3)):
            k = np.abs(y - at) < w
            rgb[k] *= 1.35
            rgb[np.abs(y - at - .55) < .27] *= .55
        text = (y > -7) & (y < -3.9)
        u = np.floor(px.u * 2)
        sign = noise(np.stack([u, np.floor(y * 2), np.full(len(u), 1. * px.seed)], 1), 1.9, 705) > .6
        k = text & sign & (u % 5 != 0)
        rgb[k] = rgb[k] * .4 + (20, 12, 8)
    if px.face == 'east': pass
    return (rgb,)


def cracked(px):
    """The front of the bell, with the crack."""
    rgb = bronze(px)[0]
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        d = np.abs(x - CRACK(y))
        w = .25 + .05 * np.clip(y + 14, 0, 14)
        rgb[d < w + .5] *= .6
        rgb[d < w] = (8, 5, 8)
        side = (np.abs(x - CRACK(y) - (y + 6) * .9) < .26) & (y > -6) & (y < -3.4)
        rgb[side] = (12, 8, 10)
    return (rgb,)


def ember_crack(px):
    """Shown only while it is stunned: a light behind the crack. Somebody's."""
    n = len(px.p)
    a, glow, rgb = np.zeros(n), Z3(n), Z3(n) + (255, 170, 90)
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        d = np.abs(x - CRACK(y))
        k = d < .75 + .05 * np.clip(y + 14, 0, 14)
        a[k] = 255
        glow[k] = (np.array((255, 178, 92)) * np.clip(1.25 - d / 1.3, .3, 1)[:, None])[k]
        rgb[k] = glow[k]
    return rgb, a, glow


def hollow(px):
    return (Z3(len(px.p)) + (9, 7, 10) + speck(px, 711, 5),)


def iron(px):
    rgb = ramp(noise(px.p, .8, 721), (26, 24, 28), (56, 52, 56), (92, 86, 86)) + speck(px, 722, 12)
    rust = noise(px.p, .6, 723) > .62
    rgb[rust] = rgb[rust] * .5 + (66, 32, 18)
    rgb[px.edge < .5] *= 1.25
    return (rgb,)


def chain(px):
    """Flat links."""
    a = np.zeros(len(px.p))
    x, y = px.u - px.w / 2, px.v % 2.0
    link = (np.abs(x) < 1) & ((np.abs(np.abs(x) - .75) < .3) & (y > .25) & (y < 1.75) | (np.abs(y - .25) < .3) | (np.abs(y - 1.75) < .3))
    a[link] = 255
    return iron(px)[0], a


def cassock(px):
    """Black church cloth, wine-dark in the folds, wax and dust on it."""
    p = px.p
    fold = np.sin(p[:, 0] * 1.1 + p[:, 2] * .9 + noise(p * (1, .1, 1), .6, 731) * 5)
    rgb = ramp(np.clip(fold * .3 + .45 + (noise(p, .5, 732) - .5) * .5, 0, 1), (13, 10, 14), (34, 25, 32), (62, 44, 50), (86, 66, 66)) + speck(px, 733, 7)
    dust = np.clip((p[:, 1] - 8) / 18, 0, .6)[:, None] * noise(p, .5, 734)[:, None]
    rgb = rgb * (1 - dust) + np.array((112, 100, 92)) * dust
    wax = noise(p * (1.7, .14, 1.7), 1, 735) > .83
    rgb[wax] = (170, 156, 128)
    return (rgb,)


def hem(px):
    rgb = cassock(px)[0]
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (1.5, .4, 1.5), .9, 736 + px.seed) < .06 + .16 * px.fv] = 0
    if px.box.part.name.endswith('_tip'): a[column_cut(px, 737, .4, .65)] = 0
    return rgb, a


def flesh(px):
    """Hands of somebody who has pulled wet ropes all his life."""
    n = noise(px.p, .5, 741) * .6 + noise(px.p, 1.3, 742) * .4
    rgb = ramp(n, (74, 60, 60), (122, 104, 98), (164, 146, 134)) + speck(px, 743, 10)
    vein = np.abs(noise(px.p, .4, 744) - .5) < .02
    rgb[vein] = (66, 44, 56)
    if px.part.endswith('b'): rgb *= (1 - .55 * px.fv)[:, None]
    return (rgb,)


def white(px):
    """The fingers that hold the rim from inside. They are not his."""
    rgb = ramp(noise(px.p, .8, 751), (150, 140, 132), (196, 186, 174), (220, 212, 200))
    rgb *= (.75 + .3 * px.fv)[:, None]
    tip = (px.face == 'north') & (px.fv > .72)
    rgb[tip] = (74, 40, 40)
    return (rgb,)


def rounded(part, y0, y1, r, mat, front=None):
    """An eight-sided ring made of three boxes."""
    k = r * .62
    h = y1 - y0
    part.box(-k, y0, -r, 2 * k, h, 2 * r, front or mat).box(-r, y0, -k, 2 * r, h, 2 * k, mat)
    d = r * .83
    part.box(-d, y0, -d, 2 * d, h, 2 * d, mat)


def ringer():
    m = Model('ringer', (256, 160))
    r = m.root
    for s, name in ((-1, 'r'), (1, 'l')):
        l = r.part(f'leg_{name}', (4 * s, 4, 0))
        l.box(-2.5, 0, -2.5, 5, 10, 5, cassock).box(-2, 9, -2, 4, 8, 4, cassock).box(-2.5, 17, -4.5, 5, 3, 7, iron)
    b = r.part('body', (0, 6, 0))
    b.box(-7, -4, -4.5, 14, 5, 9, cassock).box(-7.5, -8, -5, 15, 5, 10, cassock)
    b.box(-8, -4.75, -5.5, 16, 1.75, 11, iron)
    for i in range(14):
        a = i * 360 / 14
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'hem{i}', (7 * x, -2.8, 4.4 * z), a, 3.75, 9, 5 + i * 5 % 4, hem, -7)
    for i, (x, z) in enumerate(((-6, -5.4), (-2.2, -5.9), (2.6, -5.9), (6.4, -5))):       # small bells on the belt
        k = b.part(f'bell{i}', (x, -3, z)).box(-.25, 0, -.25, .5, 1.5 + i % 2, .5, iron)
        y = 1.5 + i % 2
        k.box(-.75, y, -.75, 1.5, 1, 1.5, bronze).box(-1.25, y + 1, -1.25, 2.5, 1.75, 2.5, bronze)
    c = b.part('chest', (0, -7.5, 0), (14, 0, 0))
    c.box(-8, -7, -5, 16, 8, 10, cassock).box(-10, -13, -5, 20, 7, 11, cassock).box(-8.5, -15, -3.5, 17, 2.5, 9, cassock)
    c.box(-6, -11, 5.5, 12, 9, 2, cassock)
    for s in (-1, 1):                                                   # crossed chains
        c.part(f'chain_{"r" if s < 0 else "l"}', (0, -6, -5.3), (0, 0, 40 * s)).box(-1.25, -9, 0, 2.5, 18, 0, chain)
        c.part(f'back_{"r" if s < 0 else "l"}', (0, -6, 7.7), (0, 0, 40 * s)).box(-1.25, -8, 0, 2.5, 16, 0, chain)
        strip(c, f'cape_{"r" if s < 0 else "l"}', (5 * s, -13.5, 5.8), 180 - 12 * s, 8, 12, 11, hem, -5)
    n = c.part('neck', (0, -13, -1.5), (-6, 0, 0))
    n.box(-2, -4, -2, 4, 5, 4, flesh)
    # the bell sits over the shoulders; its lip is at y = 0 of this part
    h = n.part('bell', (0, 1, -1))
    rounded(h, -1.5, .5, 8, bronze)
    rounded(h, -4, -1.5, 7, bronze)
    rounded(h, -12, -4, 6, bronze)
    rounded(h, -14, -12, 5, bronze)
    h.box(-3, -15, -3, 6, 1, 6, bronze)
    h.box(-3.9, -14, -6.25, 7.8, 14.25, .5, cracked)
    h.part('crack', (0, 0, -.12)).box(-3.9, -14, -6.25, 7.8, 14.25, .5, ember_crack)
    h.box(-5.5, .45, -5.5, 11, .25, 11, hollow)
    h.box(-.75, -17.5, -2, 1.5, 3, 1.25, iron).box(-.75, -17.5, .75, 1.5, 3, 1.25, iron).box(-.75, -18.5, -2, 1.5, 1.25, 4, iron)
    for s, name in ((-1, 'r'), (1, 'l')):
        for i in range(4):
            f = h.part(f'white_{name}{i}', (s * (3.3 + i * 1.0) - .4, .5, -7.6 + i * .32), (0, 14 * s, 3 * s))
            f.box(-.4, -2.6 - (i in (1, 2)) * .6, -.75, .8, 3 + (i in (1, 2)) * .6, .75, white)
    t = h.part('tongue', (0, -2, -1.5))
    t.box(-.5, 0, -.5, 1, 7, 1, iron).box(-1.5, 6.5, -1.5, 3, 3.5, 3, iron).box(-1, 10, -1, 2, 1, 2, iron)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = c.part(f'arm_{name}', (10.5 * s, -11, 0), (-6, 0, -11 * s))
        a.box(-2 if s > 0 else -4, -2.5, -3.5, 6, 6, 7, cassock).box(-2 if s > 0 else -3, 3, -2.5, 5, 10, 5, cassock)
        for i in range(3): strip(a, f'cuff_{name}{i}', ((s * .5) + (i - 1) * 2, 11, 2.4 if i == 1 else 0), (90, 180, 270)[i], 4, 4, 4 + i, hem, -10)
        f = a.part(f'fore_{name}', (.5 * s, 12.5, 0), (-18, 0, 9 * s))
        f.box(-2, 0, -2, 4, 11, 4, flesh).box(-2.5, 7.5, -2.5, 5, 2.5, 5, iron)
        g = f.part(f'hand_{name}', (0, 11, 0), (8, 0, 0))
        g.box(-2.5, 0, -1.5, 5, 4, 3, flesh)
        for i in range(4):
            q = g.part(f'finger_{name}{i}', (-1.9 + i * 1.25, 4, -.3), (-22, 0, 5 - i * 3)).box(-.5, 0, -.5, 1, 3, 1, flesh)
            q.part(f'finger_{name}{i}b', (0, 3, 0), (-46, 0, 0)).box(-.5, 0, -.5, 1, 2.5, 1, flesh)
        if s < 0:                                                       # the hammer grew into the right hand
            k = g.part('hammer', (0, 3, -1), (-86, 0, 0))
            k.box(-1, -9, -1, 2, 22, 2, iron).box(-3, 11, -5, 6, 6, 10, iron).box(-3.5, 11.5, -6, 7, 5, 2, iron).box(-3.5, 11.5, 4, 7, 5, 2, iron)
        else:
            k = g.part('leash', (0, 3, 0)).box(-1.25, 0, 0, 2.5, 8, 0, chain)
            k.part('leash2', (0, 8, 0)).box(-1.25, 0, 0, 2.5, 8, 0, chain)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (moth, ringer) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
