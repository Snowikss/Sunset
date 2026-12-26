"""The Guide and the Candler: geometry and materials. Run: python3 tools/models/lights.py [guide candler]"""
import sys
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck


# ==== Shared ======================================================================================================
def brass(px):
    rgb = ramp(noise(px.p, .6, 401), (44, 32, 24), (92, 68, 40), (142, 108, 60)) + speck(px, 402, 12)
    rgb[px.edge < .5] *= 1.22
    green = noise(px.p, .5, 403) > .74
    rgb[green] = rgb[green] * .6 + (22, 36, 32)
    return (rgb,)


def fire(px):
    """White heart, amber skin."""
    k = np.clip(px.fv, 0, 1)[:, None]
    rgb = np.array((255, 246, 214.)) * k + np.array((255, 178, 84.)) * (1 - k)
    return rgb, None, rgb


def wick(px):
    return (np.tile(np.array((24, 18, 16.)), (len(px.p), 1)),)


def cloth(px):
    """Linen that has been outside for a very long time, with a woven border and a row of rings."""
    q = px.p * (1.3, .16, 1.3)
    rgb = ramp(noise(q, 1, 411) * .6 + noise(px.p, .4, 412) * .4, (62, 55, 54), (108, 97, 88), (150, 137, 118)) + speck(px, 413, 8)
    a = np.full(len(px.p), 255.)
    if px.box.part.name.endswith('_tip'):
        band = np.abs(px.fv - .38) < .09
        rgb[band] = rgb[band] * .35 + (74, 26, 20)
        ring = np.abs(np.hypot(px.u - px.w / 2, (px.fv - .38) * px.h) - .75) < .3
        rgb[ring] = (186, 150, 86)
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 414)
        a[px.fv > .62 + .5 * col] = 0
    a[noise(px.p * (1.5, .5, 1.5), .9, 415 + px.seed) < .10 + .12 * px.fv] = 0
    return rgb, a


# ==== Guide =======================================================================================================
def bone(px):
    """Pale wood or bone, one cannot tell: long fibres, grey in the hollows, dark at the hooves."""
    p = px.p
    n = noise(p * (1.1, .2, 1.1), .9, 421) * .6 + noise(p, .35, 422) * .4
    rgb = ramp(n, (66, 58, 54), (126, 115, 102), (182, 169, 146)) + speck(px, 423, 9)
    fibre = np.abs(np.sin(p[:, 0] * 2.1 + p[:, 2] * 1.9 + noise(p, .3, 424) * 5)) < .13
    rgb[fibre] *= .74
    crack = np.abs(noise(p, .3, 425) - .5) < .012
    rgb[crack] = (40, 34, 36)
    k = np.clip((p[:, 1] - 8) / 15, 0, .85)[:, None]
    return (rgb * (1 - k) + np.array((30, 27, 30)) * k,)


def knot(px):
    return (ramp(noise(px.p, .9, 431), (52, 46, 46), (104, 94, 86), (150, 138, 122)) + speck(px, 432, 12),)


def hoof(px):
    return (ramp(px.fv, (46, 41, 43), (20, 18, 21)) + speck(px, 433, 7),)


def heart(px):
    """What is between the ribs. Banked embers, not a fire."""
    n = noise(px.p, .55, 441) * .65 + noise(px.p, 1.5, 442) * .35
    rgb = ramp(n, (30, 16, 12), (96, 40, 16), (186, 92, 32))
    glow = ramp(n, (0, 0, 0), (92, 36, 10), (236, 142, 58))
    return rgb, None, glow


def blind(px):
    """The strip of cloth across its eyes: clean, knotted, and somebody has changed it lately."""
    rgb = ramp(noise(px.p * (.5, 2.2, .5), 1, 451), (58, 18, 16), (112, 36, 28), (150, 62, 44)) + speck(px, 452, 6)
    fold = np.abs(np.sin(px.p[:, 1] * 3 + px.p[:, 2] * .5)) < .16
    rgb[fold] *= .7
    return (rgb,)


def glass(px):
    """An old lamp without a fire: soot behind the panes."""
    rgb = ramp(noise(px.p, .9, 461), (22, 21, 26), (48, 46, 52)) + speck(px, 462, 6)
    rgb[(px.edge < .5)] = (92, 68, 40)
    return (rgb,)


def lit(px):
    e = px.edge < .5
    k = np.clip(px.fv, 0, 1)[:, None]
    rgb = np.array((255, 206, 122.)) * (1 - k) + np.array((255, 240, 196.)) * k
    glow = rgb.copy()
    rgb[e] = (120, 88, 48)
    glow[e] = 0
    return rgb, None, glow


def mane(px):
    """Ash grass that grows down its neck."""
    rgb = ramp(noise(px.p * (1.6, .15, 1.6), 1, 471 + px.seed), (58, 54, 56), (112, 105, 100), (166, 157, 144)) + speck(px, 472, 8)
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (2, .3, 2), .9, 473 + px.seed) < .16 + .3 * px.fv] = 0
    if px.box.part.name.endswith('_tip'):
        col = noise(np.stack([np.floor(px.u * 2), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.3, 474)
        a[px.fv > .3 + .7 * col] = 0
    return rgb, a


def strip(part, name, at, yaw, w, top, tip, mat, lean=-4):
    a = part.part(name, at, (0, yaw, 0)).part(f'{name}_a', (0, 0, 0), (lean, 0, 0)).box(-w / 2, 0, 0, w, top, 0, mat)
    a.part(f'{name}_tip', (0, top, 0)).box(-w / 2, 0, 0, w, tip, 0, mat)


def guide():
    m = Model('guide', (256, 64))
    r = m.root
    b = r.part('body', (0, -17, 0))
    # a narrow chest, a hollow belly, a high rump
    b.box(-3.5, -4.5, -11, 7, 8, 7, bone).box(-3, -5, 5, 6, 7, 7, bone).box(-2.5, -5.5, -12, 5, 3, 24, bone)
    b.box(-2.5, 2.5, -10, 5, 2.5, 4, bone)
    b.box(-2, -2.5, -4, 4, 5, 9, heart)
    for i in range(5):
        z = -3.75 + i * 1.95
        for s in (-1, 1):
            b.box(3 if s > 0 else -4, -4.5, z, 1, 7.5 - abs(i - 1) * .5, 1, bone)
            b.box(.75 if s > 0 else -3.5, 3 - abs(i - 1) * .5, z, 2.75, 1, 1, bone)
    for i in range(10): b.box(-.5, -7 + abs(i - 3) * .15, -11 + i * 2.4, 1, 2, 1, knot)
    for fb, z in (('f', -8), ('b', 8.5)):
        for s, name in ((-1, 'r'), (1, 'l')):
            up = b.part(f'leg_{fb}{name}', (3 * s, 0, z), (6 if fb == 'f' else -10, 0, -3 * s))
            up.box(-1.5, -2.5, -2, 3, 9, 4, bone).box(-1, 6.5, -1, 2, 11, 2, bone).box(-1.5, 16, -1.5, 3, 3, 3, knot)
            lo = up.part(f'shin_{fb}{name}', (0, 18, 0), (-9 if fb == 'f' else 16, 0, 3 * s))
            lo.box(-.75, 0, -.75, 1.5, 19, 1.5, bone).box(-1, 17, -1, 2, 2, 2, knot)
            ft = lo.part(f'foot_{fb}{name}', (0, 19, 0), (3 if fb == 'f' else -6, 0, 0))
            ft.box(-1.5, 0, -2, 1.25, 4, 3.5, hoof).box(.25, 0, -2, 1.25, 4, 3.5, hoof)
    # the cloth over its back
    for s, name in ((-1, 'r'), (1, 'l')):
        for i in range(5): strip(b, f'cloth_{name}{i}', (2.8 * s, -5.6, -7.2 + i * 3), 90 * s, 3, 8, 6 + (i * 3 + (s > 0)) % 4, cloth, -11)
    b.box(-3, -5.9, -8.7, 6, .5, 15, cloth)
    for i in range(3): strip(b, f'tail{i}', ((i - 1) * 1.1, -4, 12), 180 + (i - 1) * 14, 1.5, 9, 8 + i % 2 * 4, mane)
    # neck
    n1 = b.part('neck', (0, -3, -10), (38, 0, 0))
    n1.box(-2, -10, -2, 4, 11, 4, bone)
    n2 = n1.part('neck2', (0, -9.5, 0), (-10, 0, 0))
    n2.box(-1.5, -9, -1.75, 3, 9.5, 3.5, bone)
    n3 = n2.part('neck3', (0, -8.5, 0), (6, 0, 0))
    n3.box(-1.25, -8, -1.5, 2.5, 8.5, 3, bone)
    for i, (q, y) in enumerate(((n1, -4), (n1, -8.5), (n2, -4), (n2, -8), (n3, -3.5), (n3, -7))):
        q.box(-.5, y, 1.5, 1, 1.25, 1, knot)
        strip(q, f'mane{i}', (0, y, 1.7), 180, 3, 6, 5 + i % 3 * 2, mane)
    h = n3.part('head', (0, -7.5, -.5), (22, 0, 0))
    h.box(-2.25, -4, -3.5, 4.5, 5, 5, bone).box(-1.75, -3, -9, 3.5, 3.5, 6, bone).box(-1.25, -2.25, -11, 2.5, 2.5, 2.5, bone)
    h.box(-2.5, -3.5, -4, 5, 2.25, 5.5, blind).box(-2, -3.25, -5, 4, 1.75, 1.5, blind)
    for i in range(2): strip(h, f'knot{i}', (.5 - i, -2.6, 1.6), 180 + (i * 2 - 1) * 16, 1.25, 5, 5 + i * 2, blindrag)
    h.part('jaw', (0, .5, -3), (5, 0, 0)).box(-1.25, 0, -6.5, 2.5, 1, 6.5, bone)
    for i in range(2): strip(h, f'beard{i}', ((i - .5) * 1.4, 1.2, -5 + i), 0, 1.5, 4, 4 + i * 2, mane)
    for s, name in ((-1, 'r'), (1, 'l')):
        h.part(f'ear_{name}', (2.2 * s, -3, .5), (20, 0, 62 * s)).box(-.75, -4, -.25, 1.5, 4, .75, bone)
        a = h.part(f'horn_{name}', (1.5 * s, -4, -.5), (-14, 0, 34 * s))
        a.box(-.75, -9, -.75, 1.5, 9.5, 1.5, bone)
        t1 = a.part(f'horn_{name}1', (0, -4, 0), (38, 0, 22 * s)).box(-.5, -7, -.5, 1, 7.5, 1, bone)
        a2 = a.part(f'horn_{name}2', (0, -8.5, 0), (-10, 0, 26 * s)).box(-.5, -9, -.5, 1, 9.5, 1, bone)
        a2.part(f'horn_{name}3', (0, -4, 0), (44, 0, -34 * s)).box(-.5, -6, -.5, 1, 6.5, 1, bone)
        a3 = a2.part(f'horn_{name}4', (0, -8.5, 0), (0, 0, -42 * s)).box(-.25, -7, -.25, .75, 7.5, .75, bone)
        for j, (q, y, chain) in enumerate(((t1, -6.6, 4), (a2, -8.2, 6), (a3, -6.6, 3))):
            i = j + (0 if s < 0 else 3)
            # hooks are straightened out by the model every frame, whatever the head does
            k = q.part(f'lamp{i}', (0, y, 0))
            k.box(-.25, 0, -.25, .5, chain, .5, brass).box(-1, chain, -1, 2, .75, 2, brass).box(-1.75, chain + .75, -1.75, 3.5, .5, 3.5, brass)
            k.box(-1.75, chain + 4.75, -1.75, 3.5, .5, 3.5, brass)
            k.part(f'lamp{i}_out', (0, chain, 0)).box(-1.5, 1.25, -1.5, 3, 3.5, 3, glass)
            k.part(f'lamp{i}_lit', (0, chain, 0)).box(-1.5, 1.25, -1.5, 3, 3.5, 3, lit)
    m.build()


def blindrag(px):
    rgb = blind(px)[0]
    a = np.full(len(px.p), 255.)
    if px.box.part.name.endswith('_tip'): a[px.fv > .7 + .4 * noise(px.p * (3, 0, 3), 1, 453)] = 0
    return rgb, a


# ==== Candler =====================================================================================================
def wax(px):
    """Old wax that has run and set many times over; thinner and redder towards the flames on the back."""
    p = px.p
    run = noise(p * (1.5, .12, 1.5), 1, 501)
    n = run * .65 + noise(p, .3, 502) * .35
    rgb = ramp(n, (106, 84, 66), (170, 146, 112), (212, 194, 156), (232, 220, 190)) + speck(px, 503, 5)
    drip = np.abs(noise(p * (1.7, .10, 1.7), 1, 504) - .5) < .035
    rgb[drip] *= .72
    lip_ = np.abs(np.sin(p[:, 1] * .55 + run * 5)) < .10
    rgb[lip_] = rgb[lip_] * .82
    warm = np.clip(1 - np.linalg.norm(p - np.array((0, -9, 5)), axis=1) / 11, 0, 1)[:, None]
    rgb = rgb * (1 - .35 * warm) + np.array((226, 120, 58)) * .35 * warm
    soot = np.clip((p[:, 1] - 17) / 8, 0, .8)[:, None] * (.5 + .5 * noise(p, .5, 505)[:, None])
    return (rgb * (1 - soot) + np.array((38, 31, 30)) * soot,)


def runs(px):
    """A curtain of hanging drops."""
    rgb = wax(px)[0]
    a = np.full(len(px.p), 255.)
    col = noise(np.stack([np.floor(px.u), np.full(len(px.u), px.seed), np.zeros(len(px.u))], 1), 1.7, 511)
    a[px.fv > .25 + .85 * col] = 0
    return rgb, a


def mask(px):
    """There was a face here. It ran down; one eye is under the wax, in the other something still burns."""
    rgb = wax(px)[0]
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx, cy, w, h in ((1.4, -4.6, 1.0, 1.3), (-1.5, -3.6, .9, .35)):
            d = np.hypot((x - cx) / w, (y - cy - .22 * (x - cx)) / h)
            k = np.clip(1.6 - d, 0, 1)[:, None]
            rgb = rgb * (1 - .93 * k) + np.array((24, 12, 10)) * .93 * k
        glow[np.hypot(x - 1.35, y + 4.2) < .42] = (255, 186, 96)
        tear = (np.abs(x - 1.5 - .25 * np.sin(y * 1.2)) < .55) & (y > -3.4) & (y < .6)
        rgb[tear] = rgb[tear] * .5 + np.array((240, 226, 196)) * .5
        mouth = (np.abs(x + .1) < 1.7 - .5 * np.abs(y + .9)) & (np.abs(y + .9 - .18 * x) < .42)
        rgb[mouth] = (34, 18, 16)
        thread = mouth & (np.sin(x * 6) > .45)
        rgb[thread] = (196, 172, 134)
    return rgb, None, glow


def hood(px):
    rgb = ramp(noise(px.p * (1.2, .4, 1.2), 1, 521) * .7 + noise(px.p, .4, 522) * .3, (30, 25, 28), (58, 48, 48), (88, 74, 68)) + speck(px, 523, 9)
    spill = noise(px.p * (1.6, .14, 1.6), 1, 524) > .70                          # wax that ran over it
    rgb[spill] = wax(px)[0][spill] * .9
    return (rgb,)


def taper(px):
    """One candle. Its upper end is lit through."""
    rgb = ramp(noise(px.p * (1.8, .15, 1.8), 1, 531 + px.seed), (166, 142, 108), (214, 196, 160), (240, 230, 204)) + speck(px, 532, 4)
    k = np.clip(1 - px.v / 3.0, 0, 1)[:, None] if px.face not in ('up', 'down') else np.zeros((len(px.p), 1))
    if px.face == 'down': k += 1                                                 # 'down' is the top face, y points down
    rgb = rgb * (1 - .6 * k) + np.array((255, 178, 92)) * .6 * k
    return rgb, None, np.array((190, 92, 30)) * k ** 2


def candle(part, name, at, rot, h, w=2.0):
    c = part.part(name, at, rot)
    c.box(-w / 2, -h, -w / 2, w, h + 1, w, taper).box(-w / 2 - .5, -.5, -w / 2 - .5, w + 1, 1.5, w + 1, wax)
    c.box(-.25, -h - .75, -.25, .5, .75, .5, wick)
    c.part(f'{name}_fire', (0, -h - .5, 0)).box(-.5, -2.25, -.5, 1, 2.25, 1, fire).box(-.25, -3.25, -.25, .5, 1, .5, fire)
    return c


def candler():
    m = Model('candler', (128, 96))
    r = m.root
    # no feet: a spill of wax that it drags along
    base = r.part('base', (0, 24, 0))
    base.box(-7, -1.5, -6, 14, 1.5, 13, wax).box(-8.5, -1, -3.5, 17, 1, 9, wax).box(-5.5, -4, -5, 11, 3, 11, wax).box(-3, -1, 7, 6, 1, 4, wax)
    skirt = r.part('skirt', (0, 20.5, .5))
    skirt.box(-6, -2.5, -3, 12, 3, 7, wax).box(-4.5, -3, -5.25, 9, 3.5, 11, wax).box(-5, -6, -3.5, 10, 4, 7.5, wax).box(-3.75, -6, -4.5, 7.5, 4, 9.5, wax).box(-4.25, -9, -3.25, 8.5, 4, 7, wax).box(-3, -9, -4, 6, 4, 8.5, wax)
    for i in range(10):
        a = (i + .5) * 36
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(skirt, f'run{i}', (4.9 * x, -8.5 + i % 3, .3 + 4.7 * z), a, 3.25, 5, 4, runs, -9)
    t = skirt.part('torso', (0, -8.5, 0), (24, 0, 0))
    t.box(-4, -7, -3, 8, 8, 6.5, wax).box(-5, -11.5, -3, 10, 5.5, 7.5, wax)
    hump = t.part('hump', (0, -9.5, 3.5), (-20, 0, 0))
    hump.box(-4.5, -3, -3, 9, 7, 5, hood).box(-3.5, -4.5, -3, 7, 3, 4, hood).box(-3, -1, 1.5, 6, 4, 1.5, hood)
    spots = ((0, -4, 0, 7, 0, 0), (-2.6, -3.7, -.6, 5, 2, -7), (2.5, -3.6, -.4, 6, 0, 8), (-4, -2.2, 1, 3.5, -6, -16), (4, -2, .8, 4.5, -4, 17),
             (-1.4, -2.8, 2, 4, -16, -4), (1.6, -2.6, 2.1, 3, -20, 6), (-3, -.5, 2.4, 2.5, -34, -14), (3.1, -.2, 2.3, 2.5, -36, 14))
    for i, (x, y, z, L, a, c) in enumerate(spots): candle(hump, f'candle{i}', (x, y, z), (a, 0, c), L, 2 if i < 3 else 1.5)
    n = t.part('neck', (0, -10.5, -1.5), (30, 0, 0)).box(-1.5, -3, -1.5, 3, 4, 3, wax)
    h = n.part('head', (0, -2.5, -.5), (-46, 0, 5))
    h.box(-3, -7.5, -3.5, 6, 8, 6, mask).box(-3.5, -8.5, -2.5, 7, 6.5, 6.5, hood).box(-2, .5, -3, 4, 1.5, 3.5, wax).box(-1, 2, -2.5, 2, 1.5, 1.5, wax)
    h.box(-3.5, -8.75, -4, 7, 1.5, 2, hood)
    for i in range(3): strip(h, f'drop{i}', (-2 + i * 2, -.3, -3.6), 0, 1.75, 3, 3, runs, 2)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = t.part(f'arm_{name}', (5 * s, -9.5, -.5), (-44, 6 * s, -9 * s))
        a.box(-1.5, -1.5, -1.5, 3, 11, 3, wax)
        strip(a, f'sleeve_{name}', (0, 4, 1.4), 180, 3, 5, 4, runs, -14)
        f = a.part(f'fore_{name}', (0, 9, 0), (-30, 0, 22 * s))
        f.box(-1, 0, -1, 2, 8.5, 2, wax)
        g = f.part(f'hand_{name}', (0, 8.5, 0), (24, 0, 0))
        g.box(-1.5, 0, -.75, 3, 2.5, 1.5, wax)
        for i in range(3): g.box(-1.5 + i * 1.1, 2.5, -.5, .75, 2.5 - i % 2 * .5, .75, wax)
    gift = t.part('gift', (0, -1.5, -14), (-24, 0, 0))
    gift.box(-2.5, 0, -2.5, 5, .75, 5, brass).box(-3, -.75, -3, 6, .75, 1, brass).box(-3, -.75, 2, 6, .75, 1, brass).box(-3, -.75, -2, 1, .75, 4, brass).box(2, -.75, -2, 1, .75, 4, brass)
    candle(gift, 'present', (0, 0, 0), (0, 0, 0), 4)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (guide, candler) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
