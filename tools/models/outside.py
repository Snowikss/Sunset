"""Who and what one may meet beyond the Wall without a fight: the Surveyor, the cast, the door, the well.
Run: python3 tools/models/outside.py [surveyor cast lone_door well plumb]"""
import sys
import numpy as np
from kit import Model, noise, ramp
from mobs import speck
from lights import brass, strip


# ==== Surveyor ====================================================================================================
def coat(px):
    """Sewn from two halves: linen that the light has bleached, and felt that has drunk soot. The seam runs down the middle."""
    p = px.p
    weave = noise(p * (1.4, .2, 1.4), 1, 601) * .6 + noise(p, .45, 602) * .4
    pale = ramp(weave, (104, 94, 82), (158, 145, 124), (200, 187, 160))
    dark = ramp(weave, (24, 23, 30), (44, 43, 54), (70, 68, 80))
    rgb = np.where((p[:, 0] > 0)[:, None], pale, dark) + speck(px, 603, 8)
    seam = np.abs(p[:, 0]) < .3
    rgb[seam] = (122, 88, 50)
    stitch = (np.abs(np.abs(p[:, 0]) - .8) < .3) & (np.sin(p[:, 1] * 2.6) > .3)
    rgb[stitch] = (170, 128, 70)
    a = np.full(len(p), 255.)
    if min(px.box.s) < .4:
        fold = np.abs(np.sin(px.u * 2.1 + px.seed)) < .18
        rgb[fold] *= .78
        if px.box.part.name.endswith('_tip'):
            hem = np.abs(px.fv - .55) < .07
            rgb[hem] = rgb[hem] * .4 + (70, 48, 26)
            col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 604)
            a[px.fv > .68 + .4 * col] = 0
    return rgb, a


def shank(px):
    """Thin legs in wound cloth."""
    rgb = ramp(noise(px.p * (.8, 1.2, .8), .9, 611), (48, 43, 42), (84, 75, 68), (118, 106, 92)) + speck(px, 612, 8)
    wind = np.abs(np.sin(px.p[:, 1] * 1.5 + px.p[:, 0] * .5 + px.p[:, 2] * .4)) < .2
    rgb[wind] *= .6
    return (rgb,)


def skin(px):
    return (ramp(noise(px.p, .7, 621), (58, 52, 54), (92, 84, 82), (128, 118, 110)) + speck(px, 622, 8),)


def tube(px):
    """Dark brass, turned; bands and a scale on it."""
    rgb = brass(px)[0]
    if px.face not in ('north', 'south'):
        z = px.p[:, 2]
        rgb[np.abs(np.sin(z * 1.55)) < .14] *= .55
    return (rgb,)


def glass_of(rgb0, hot, seed):
    def mat(px):
        x, y = (px.fu - .5) * 2, (px.fv - .5) * 2
        d = np.hypot(x, y)
        k = np.clip(1.15 - d, 0, 1)[:, None]
        base = np.array(rgb0, float) * (.25 + .9 * k)
        glow = np.array(hot, float) * k ** 1.4
        core = np.hypot(x + .3, y + .3) < .22
        base[core] = (255, 252, 240)
        rim = d > .98
        base[rim] = (40, 32, 26)
        glow[rim] = 0
        return base, None, glow
    return mat


amber = glass_of((255, 186, 92), (236, 150, 60), 1)
cold = glass_of((120, 170, 220), (70, 120, 190), 2)


def ring(px):
    """The graduated circle under the tube."""
    rgb = brass(px)[0] * 1.12
    if px.face in ('west', 'north', 'east', 'south'):
        tick = np.abs((px.u * 2) % 2 - .5) < .5
        rgb[tick & (px.fv < .6)] = (34, 27, 24)
    return (rgb,)


def felt(px):
    rgb = ramp(noise(px.p * (1, .6, 1), .8, 631), (34, 30, 33), (60, 53, 54), (88, 78, 74)) + speck(px, 632, 8)
    if px.edge.size and px.h > 3: rgb[px.edge < .5] *= .75
    return (rgb,)


def paper(px):
    rgb = ramp(noise(px.p, .8, 641), (158, 142, 110), (200, 184, 148), (226, 212, 178)) + speck(px, 642, 5)
    line = (np.abs((px.v * 1.0) % 1.25 - .6) < .24) & (px.edge > .5) & (noise(px.p * (2, 0, 2), 1.6, 643 + px.seed) > .35)
    if px.h > 2 and px.w > 2: rgb[line] = rgb[line] * .45
    return (rgb,)


def scroll(px):
    if px.face in ('up', 'down') and px.h < 3.1:
        d = np.hypot(px.u - px.w / 2, px.v - px.h / 2)
        rgb = np.where((np.sin(d * 5.5) > 0)[:, None], np.array((206, 190, 152.)), np.array((112, 96, 72.)))
        return (rgb,)
    rgb = ramp(noise(px.p * (1.6, .2, 1.6), 1, 651 + px.seed), (138, 122, 94), (184, 168, 132), (214, 200, 166)) + speck(px, 652, 6)
    band = np.abs(px.fv - .5) < .08
    rgb[band] = (104, 40, 30)
    return (rgb,)


def staff(px):
    """A measuring rod: pale and dark by turns, with small marks."""
    y = px.local[:, 1]
    pale = np.floor((y + 100) / 4) % 2 == 0
    rgb = np.where(pale[:, None], np.array((196, 182, 152.)), np.array((52, 42, 44.)))
    rgb *= (.78 + .4 * noise(px.p * (2, .3, 2), 1, 661))[:, None]
    rgb[(np.abs((y + 100) % 1 - .25) < .25) & (px.u < px.w * .45)] *= .6
    return (rgb,)


def cord(px):
    return (np.tile(np.array((150, 128, 92.)), (len(px.p), 1)) * (.7 + .5 * (np.sin(px.p[:, 1] * 6) > 0))[:, None],)


def leather(px):
    rgb = ramp(noise(px.p, .7, 671), (46, 32, 25), (80, 56, 40), (112, 82, 56)) + speck(px, 672, 7)
    rgb[px.edge < .5] *= .7
    return (rgb,)


def surveyor():
    m = Model('surveyor', (192, 96))
    r = m.root
    b = r.part('body', (0, 0, 0))
    for s, name in ((-1, 'r'), (1, 'l')):
        up = r.part(f'leg_{name}', (2.2 * s, 1, 0), (-22, 0, -3 * s))
        up.box(-1.25, -1, -1.25, 2.5, 11.5, 2.5, shank)
        lo = up.part(f'shin_{name}', (0, 10, 0), (38, 0, 0))
        lo.box(-.9, 0, -.9, 1.8, 14, 1.8, shank).box(-1.3, -1.2, -1.3, 2.6, 2.4, 2.6, leather)
        ft = lo.part(f'foot_{name}', (0, 13.6, 0), (-16, 0, 3 * s))
        for i in (-1, 0, 1): ft.box(-.5 + i * 1.25, 0, -4 + abs(i), 1, .9, 4.5 - abs(i), skin)
        ft.box(-.5, 0, 0, 1, .9, 2.5, skin)
    b.box(-4, -11, -2.5, 8, 13, 5, coat).box(-4.75, -12, -3, 9.5, 5, 6, coat).box(-4.25, -1.5, -2.75, 8.5, 1.75, 5.5, leather).box(-1, -1.75, -3.25, 2, 2.25, .75, brass)
    for i in range(12):
        a = (i + .5) * 30
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'tail{i}', (3.6 * x, .2, 2.4 * z), a, 2.75, 8, 7 + i % 3 * 1.5, coat, -7)
    b.box(-5.75, -.5, -1.5, 1.75, 4.5, 3.5, leather)
    # what it carries on its back
    pack = b.part('pack', (0, -10.5, 3), (-8, 0, 0))
    pack.box(-4.5, 0, 0, 9, 1, 1, leather).box(-4.5, 8, 0, 9, 1, 1, leather).box(-4, -1, 0, 1, 11.5, 1, staff).box(3, -1, 0, 1, 11.5, 1, staff)
    for i, (x, y, rot, L) in enumerate(((-2.4, 9.5, -6, 15), (.4, 9.5, 3, 18), (3, 9.5, 11, 13))):
        pack.part(f'scroll{i}', (x, y, 2.4), (0, 0, rot)).box(-1.25, -L, -1.25, 2.5, L, 2.5, scroll)
    pack.part('roll', (0, 9.6, 2.5), (0, 0, 90)).box(-1.5, -6, -1.5, 3, 12, 3, felt).box(-1.75, -3.5, -1.75, 3.5, 1, 3.5, leather).box(-1.75, 2.5, -1.75, 3.5, 1, 3.5, leather)
    # a long neck, wound up in a scarf, and an instrument for a head
    n = b.part('neck', (0, -11.5, -1), (34, 0, 0))
    n.box(-1.5, -7, -1.5, 3, 8, 3, skin).box(-2.75, -2, -2.5, 5.5, 3, 5, coat).box(-2.25, -4.25, -2.1, 4.5, 2.75, 4.2, coat)
    for i in range(2): strip(n, f'scarf{i}', (1.4 - i * 2.8, -2.5, 2.3), 180 + (i * 2 - 1) * 14, 2.25, 7, 6 + i * 3, coat, -20)
    n2 = n.part('neck2', (0, -6.5, 0), (-22, 0, 0)).box(-1.1, -5, -1.1, 2.2, 6, 2.2, skin)
    h = n2.part('head', (0, -5, 0), (-12, 0, 0))
    h.box(-3.5, -1, -3.5, 7, 1, 7, ring).box(-1.25, -2, -1.25, 2.5, 1.25, 2.5, brass)
    h.box(-3.4, -5.5, -1, 1, 4.75, 2, brass).box(2.4, -5.5, -1, 1, 4.75, 2, brass)
    e = h.part('scope', (0, -4.4, 0))
    e.box(-2, -2, -4.5, 4, 4, 9, tube).box(-2.4, -2.4, -6.5, 4.8, 4.8, 2.5, tube).box(-2.25, -2.25, 4, 4.5, 4.5, 1.5, tube).box(-3.1, -.6, -.6, 6.2, 1.2, 1.2, brass)
    e.box(-1.9, -1.9, -6.75, 3.8, 3.8, .3, amber).box(-1.5, -1.5, 5.35, 3, 3, .3, cold)
    e.part('lid', (0, -2.4, -6.9), (0, 0, 0)).box(-2.4, 0, -.3, 4.8, 4.8, .35, tube)
    # the second, smaller eye hangs on the side and is turned by hand
    e.part('small', (2.9, .3, -3.5), (0, -8, 0)).box(-.25, -1.1, -2.4, 2.2, 2.2, 4, tube).box(.05, -.8, -2.6, 1.6, 1.6, .3, amber)
    hat = h.part('hat', (0, -6.7, .4), (-7, 0, 5))
    hat.box(-6.5, 0, -6.5, 13, .6, 13, felt).box(-7.25, .1, -4, 14.5, .4, 8, felt).box(-4, .1, -7.25, 8, .4, 14.5, felt)
    hat.box(-3.25, -3, -3.25, 6.5, 3.2, 6.5, felt).box(-3.4, -.9, -3.4, 6.8, .9, 6.8, leather).box(-2.5, -4.2, -2.2, 5, 1.5, 4.7, felt)
    hat.part('feather', (3.6, -.6, 1), (-24, 0, 24)).box(-.5, -7, 0, 1.2, 7, .25, paper)
    # arms: the right one has the rod, the left one the book
    for s, name in ((-1, 'r'), (1, 'l')):
        a = b.part(f'arm_{name}', (4.9 * s, -10.5, 0), (-26, 0, -12 * s))
        a.box(-1.4, -1.2, -1.4, 2.8, 11, 2.8, coat)
        f = a.part(f'fore_{name}', (0, 9.2, 0), (-48, 0, 9 * s))
        f.box(-1.75, 0, -1.75, 3.5, 6, 3.5, coat).box(-.9, 5.5, -.9, 1.8, 4.5, 1.8, skin)
        g = f.part(f'hand_{name}', (0, 9.8, 0))
        g.box(-1.1, 0, -.8, 2.2, 1.8, 1.6, skin)
        for i in range(3): g.box(-1.1 + i * .8, 1.6, -.6, .6, 2.6 - i % 2 * .5, .7, skin)
        if s < 0:
            k = g.part('rod', (0, 1.8, -.9), (70, 0, 0))
            k.box(-.6, -25, -.6, 1.2, 46, 1.2, staff).box(-.9, 20, -.9, 1.8, 3, 1.8, brass).box(-1, -26, -1, 2, 1.5, 2, brass)
            k.box(-.5, -24.5, -6, 1, .8, 5.5, brass)
            q = k.part('plumb', (0, -24, -5.6))
            q.box(-.15, 0, -.15, .3, 11, .3, cord).box(-.8, 11, -.8, 1.6, 1.8, 1.6, brass).box(-.45, 12.8, -.45, .9, 1.4, .9, brass)
        else:
            k = g.part('book', (0, 2.2, -1), (58, 0, 0))
            k.box(-4.25, -.4, -3, 8.5, .5, 6, leather).box(-3.9, -.95, -2.7, 3.8, .6, 5.4, paper).box(.1, -.95, -2.7, 3.8, .6, 5.4, paper)
    m.build()


# ==== Cast ========================================================================================================
def shell(px):
    """Ash that has set around somebody who is no longer there: cracked, thin, and hollow where the face was."""
    p = px.p
    n = noise(p, .5, 701) * .6 + noise(p, 1.4, 702) * .4
    rgb = ramp(n, (62, 60, 64), (106, 103, 104), (156, 151, 146)) + speck(px, 703, 10)
    vein = np.abs(noise(p, .32, 704) - .5)
    rgb[vein < .035] = (30, 27, 32)
    glow = np.zeros((len(p), 3))
    hot = (vein < .013)
    glow[hot] = (150, 98, 46)
    a = np.full(len(p), 255.)
    a[noise(p, .42, 705) > .74] = 0
    if px.box.part.name == 'head' and px.face == 'north':
        d = np.hypot(px.local[:, 0] / 2.7, (px.local[:, 1] + 3.8) / 3.1)
        a[d < 1] = 0
        rgb[(d >= 1) & (d < 1.25)] *= .5
    return rgb, a, glow


def inner(px):
    rgb = np.tile(np.array((20, 18, 23.)), (len(px.p), 1)) + speck(px, 706, 5)
    glow = np.zeros((len(px.p), 3))
    glow[noise(px.p, .9, 707) > .8] = (60, 36, 16)
    return rgb, None, glow


def rubble(px):
    return (ramp(noise(px.p, .7, 711), (54, 52, 56), (92, 89, 90), (134, 129, 126)) + speck(px, 712, 12),)


def cast():
    m = Model('cast', (128, 96))
    r = m.root
    b = r.part('body', (0, 12, 0))
    b.box(-4, -12, -2, 8, 12, 4, shell).box(-3.5, -11.5, 1, 7, 11, .75, inner)
    h = b.part('head', (0, -12, 0)).box(-4, -8, -4, 8, 8, 8, shell).box(-3.5, -7.5, 2.75, 7, 7, .75, inner)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = b.part(f'arm_{name}', (5 * s, -10, 0)).box(-1 if s > 0 else -3, -2, -2, 4, 7, 4, shell)
        a.part(f'fore_{name}', (1 * s, 5, 0)).box(-2, 0, -2, 4, 5, 4, shell).box(-1.5, 5, -1.25, 3, 1.5, 2.5, shell)
        l = r.part(f'leg_{name}', (2 * s, 12, 0)).box(-2, 0, -2, 4, 6, 4, shell)
        l.part(f'shin_{name}', (0, 6, 0)).box(-2, 0, -2, 4, 6, 4, shell)
    for i, (x, z, w, t) in enumerate(((-6, -3, 4, 1.5), (3, 2, 5, 1.25), (-3, 4, 3, 2), (4, -5, 3, 1), (-7, 2, 3, 1), (-1, -7, 2, 1))):
        r.part(f'bit{i}', (x, 24, z), (0, i * 37, 0)).box(-w / 2, -t, -w / 2, w, t, w, rubble)
    m.build()


# ==== Door ========================================================================================================
def oak(px):
    """Boards that were painted once."""
    p = px.p
    board = np.floor((p[:, 0] + 8) / 3.5)
    g = noise(np.stack([p[:, 0] * 2.4 + board * 9, p[:, 1] * .16, p[:, 2]], 1), 1, 721)
    rgb = ramp(g, (40, 32, 32), (74, 60, 54), (106, 88, 74)) + speck(px, 722, 8)
    paint = noise(p * (.6, .4, .6), 1, 723) > .52
    rgb[paint] = rgb[paint] * .45 + np.array((44, 66, 74)) * .8
    if px.face in ('north', 'south'): rgb[np.abs((p[:, 0] + 8) % 3.5) < .3] *= .4
    return (rgb,)


def post(px):
    return (ramp(noise(px.p * (1.6, .15, 1.6), 1, 731), (34, 29, 31), (62, 53, 52), (92, 80, 72)) + speck(px, 732, 8),)


def under(px):
    """Light through the crack below and through the keyhole: there is a room behind it. There is no room behind it."""
    rgb = np.tile(np.array((255, 206, 128.)), (len(px.p), 1))
    return rgb, None, np.tile(np.array((244, 172, 84.)), (len(px.p), 1))


def beyond(px):
    """A long lit passage: frames within frames, a far window, and somebody small standing against it."""
    x, y = (px.fu - .5) * 2, (px.fv - .56) * 2
    d = np.maximum(np.abs(x), np.abs(y) * .92)
    depth = np.clip(1 / np.maximum(d, .12), 1, 9)
    k = np.clip((depth - 1) / 6, 0, 1)
    rgb = ramp(k, (92, 52, 30), (176, 104, 50), (246, 188, 104), (255, 240, 200))
    wall = np.abs(x) > np.abs(y) * .92
    rgb[wall] *= .84
    rgb[(~wall) & (y > 0)] *= .72
    rgb[np.abs((depth * 1.6) % 1 - .5) < .10] *= .62
    far = d < .2
    rgb[far] = (255, 246, 214)
    man = ((np.abs(x + .02) < .075) & (y > -.12) & (y < .2)) | (np.hypot(x + .02, y + .15) < .075)
    rgb[man] = (62, 34, 24)
    return rgb, None, rgb * .85


def lone_door():
    m = Model('lone_door', (128, 64))
    r = m.root
    f = r.part('frame', (0, 24, 0))
    f.box(-9.5, -35, -2, 2.5, 35, 4, post).box(7, -35, -2, 2.5, 35, 4, post).box(-10.5, -37.5, -2.5, 21, 3, 5, post).box(-9.5, -1, -4, 19, 1, 8, rubble)
    f.box(-12, 0 - 2, -3, 3, 2, 5, rubble).box(8.5, -3, -1, 4, 3, 4, rubble)
    f.part('nail', (0, -34.5, -2.4), (0, 0, 9)).box(-3, 0, -.4, 6, 2.5, .4, brass)
    d = r.part('leaf', (-7, 22.9, 0))
    d.box(0, -33.4, -.9, 14, 32.6, 1.8, oak)
    for y in (-28, -7): d.box(0, y, -1.2, 10, 1.4, 2.4, brass)
    d.box(11.2, -17.5, -1.25, 2, 4, 2.5, brass).box(11.8, -17, -2.6, 1, 1, 5.2, brass).box(12, -15.2, -1.4, .5, 1, .3, under)
    k = d.part('knocker', (7, -23.5, -1))
    k.box(-1.25, -1.25, -.5, 2.5, 2.5, .5, brass)
    k.part('knock_ring', (0, 0, -.6)).box(-1.75, 0, -.4, .6, 3.5, .6, brass).box(1.15, 0, -.4, .6, 3.5, .6, brass).box(-1.75, 3.2, -.5, 3.5, .9, .8, brass)
    r.part('glow', (0, 23, 0)).box(-7, -.75, -.4, 14, .7, .8, under)
    r.part('inside', (0, 23, 0)).box(-7, -34, .3, 14, 33.4, .3, beyond)
    m.build()


# ==== Well ========================================================================================================
def masonry(px):
    p = px.p
    row = np.floor(p[:, 1] / 3)
    along = p[:, 0] if px.face in ('north', 'south') else p[:, 2]
    cell = np.floor((along + row % 2 * 2.5) / 5)
    tone = noise(np.stack([row * 3.1, cell * 5.3, np.full(len(p), px.seed)], 1), 1, 741)
    rgb = ramp(tone * .6 + noise(p, .6, 742) * .4, (48, 46, 52), (84, 81, 86), (124, 119, 118)) + speck(px, 743, 10)
    if px.face not in ('up', 'down'):
        rgb[(np.abs(p[:, 1] % 3) < .4) | (np.abs((along + row % 2 * 2.5) % 5) < .4)] *= .45
    worn = np.clip((14.8 - p[:, 1]) / 2, 0, .4)[:, None]
    return (rgb * (1 - worn) + np.array((168, 160, 150)) * worn,)


def deep(px):
    """No bottom. Something is looking up, or it is the sky of another place."""
    x, z = px.p[:, 0], px.p[:, 2]
    d = np.hypot(x, z)
    rgb = np.tile(np.array((9, 9, 15.)), (len(x), 1))
    glow = np.zeros((len(x), 3))
    star = noise(np.floor(px.p * 2) * 3.7, 1, 751) > .86
    glow[star & (d < 6.5)] = (120, 150, 190)
    halo = np.clip(1 - np.abs(d - 4.6) / 1.6, 0, 1)[:, None] * (.4 + .6 * noise(px.p, .6, 752)[:, None])
    glow += halo * (34, 52, 84)
    return rgb + glow * .5, None, glow


def well():
    m = Model('well', (128, 96))
    r = m.root
    b = r.part('rim', (0, 24, 0))
    for i in range(8):
        q = b.part(f'side{i}', (0, 0, 0), (0, i * 45, 0))
        h = (10, 9, 10, 7, 9, 10, 8, 10)[i]
        q.box(-4.4, -h, -10.5, 8.8, h, 3.5, masonry)
        if h >= 9: q.box(-4.75, -h - 1.25, -11, 9.5, 1.5, 4.5, masonry)
    b.box(-7.5, -2.5, -7.5, 15, .5, 15, deep)
    for i, (x, z, w, t) in enumerate(((-13, 3, 4, 3), (11, 8, 3, 2), (9, -12, 5, 2), (-9, -12, 3, 1.5))):
        b.part(f'stone{i}', (x, 0, z), (0, i * 33, 0)).box(-w / 2, -t, -w / 2, w, t, w, rubble)
    a = b.part('beam', (0, -9, 0), (0, 28, 4))
    a.box(-11, -17, -1, 2, 19, 2, post).box(-12, -18.5, -1.25, 18, 2, 2.5, post)
    a.part('brace', (-9.5, -9, 0), (0, 0, 48)).box(-.6, -10, -.6, 1.2, 10, 1.2, post)
    k = a.part('rope', (3.5, -16.6, 0)).box(-.3, 0, -.3, .6, 11, .6, cord)
    k.part('hook', (0, 11, 0)).box(-.5, 0, -.5, 1, 1.5, 1, brass).box(-.4, 1.3, -.4, .8, .8, 2.4, brass).box(-.4, 0, 1.3, .8, 1.6, .8, brass)
    m.build()


# ==== Plumb =======================================================================================================
def drop(px):
    """Smoked glass on a point, with something heavy and lit moving inside."""
    n = noise(px.p, 1.1, 761)
    rgb = ramp(n, (22, 26, 44), (52, 74, 116), (126, 160, 196))
    glow = np.zeros((len(px.p), 3))
    hot = n > .66
    glow[hot] = (110, 150, 196)
    rgb[px.edge < .3] *= 1.5
    return rgb, None, glow


def plumb():
    m = Model('plumb', (32, 32))
    g = m.root.part('grip', (0, 6, 0))
    g.box(-3.5, -.6, -.6, 7, 1.2, 1.2, leather).box(-4.2, -.8, -.8, 1, 1.6, 1.6, brass).box(3.2, -.8, -.8, 1, 1.6, 1.6, brass).box(-.6, .3, -.6, 1.2, 1, 1.2, brass)
    k = m.root.part('line', (0, 7, 0))
    k.box(-.15, 0, -.15, .3, 8, .3, cord).box(-1.1, 7.6, -1.1, 2.2, .8, 2.2, brass).box(-1, 8.4, -1, 2, 2.6, 2, drop).box(-.6, 11, -.6, 1.2, 1.2, 1.2, brass).box(-.25, 12.2, -.25, .5, 1.2, .5, brass)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (surveyor, cast, lone_door, well, plumb) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
