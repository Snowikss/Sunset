"""Icons of the world's own materials (dusk dust, resin, thread, star glass, echo crystal) and of the Core lens and Dawn prism.

Each one is a small solid model marched ray by ray with a warm key light and a cool one from behind, then brought down
to 32x32 with an outline, so that every material has its own shape and not only its own colour.
Run: python3 tools/models/essences.py [sheet.png]   (the sheet is a big preview, nothing of it goes into the mod)
"""
import os, sys
import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld', 'textures', 'item')
N, SS = 32, 6
KEY = np.array([-.52, .68, .52]); KEY /= np.linalg.norm(KEY)
BACK = np.array([.72, -.1, -.35]); BACK /= np.linalg.norm(BACK)
BRASS, BRASS_D, ASH, ASH_D, CORK = (214, 154, 70), (150, 98, 42), (118, 108, 118), (74, 66, 78), (142, 96, 60)


def length(*a): return np.sqrt(sum(x * x for x in a))
def mix(a, b, k):
    k = np.clip(k, 0, 1)[..., None]
    return np.asarray(a, float) * (1 - k) + np.asarray(b, float) * k
def turn(p, axis, deg):
    c, s = np.cos(np.radians(deg)), np.sin(np.radians(deg))
    i, j = [(1, 2), (2, 0), (0, 1)][axis]
    q = p.copy(); q[..., i] = c * p[..., i] + s * p[..., j]; q[..., j] = -s * p[..., i] + c * p[..., j]
    return q
def smin(a, b, k):
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b + (a - b) * h - k * h * (1 - h)
def ball(p, c, r): return length(*(p[..., i] - c[i] for i in range(3))) - r
def box(p, c, h, r=0.):
    q = [np.abs(p[..., i] - c[i]) - h[i] + r for i in range(3)]
    return length(*(np.maximum(v, 0) for v in q)) + np.minimum(np.maximum(np.maximum(q[0], q[1]), q[2]), 0) - r
def rod(p, a, b, ra, rb=None):
    a, b = np.asarray(a, float), np.asarray(b, float); rb = ra if rb is None else rb
    d = b - a; t = np.clip(((p - a) @ d) / (d @ d), 0, 1)
    return length(*np.moveaxis(p - a - t[..., None] * d, -1, 0)) - (ra + (rb - ra) * t)
def ring(p, r, w, axis=2, y=0.):
    o = [i for i in range(3) if i != axis]
    return length(length(p[..., o[0]], p[..., o[1]]) - r, p[..., axis] - y) - w
def cut(p, r, y0, y1, axis=1):
    """A round disc or bottle part, capped."""
    o = [i for i in range(3) if i != axis]
    return np.maximum(length(p[..., o[0]], p[..., o[1]]) - r, np.abs(p[..., axis] - (y0 + y1) / 2) - (y1 - y0) / 2)
def crystal(p, foot, tip, r, sides=5, spin=0., taper=.62):
    """A crystal: a prism with a pointed end."""
    foot, tip = np.asarray(foot, float), np.asarray(tip, float)
    d = tip - foot; ln = np.linalg.norm(d); d /= ln
    u = np.cross(d, [0, 0, 1.]); u /= np.linalg.norm(u); w = np.cross(d, u)
    q = p - foot; h, x, y = q @ d, q @ u, q @ w
    best = -h
    for i in range(sides):
        a = spin + i * 2 * np.pi / sides
        side = x * np.cos(a) + y * np.sin(a)
        best = np.maximum(best, np.maximum(side - r, (side + (h - ln * taper) * r / (ln * (1 - taper)) - r) * .8))
    return best


def march(scene, paint):
    """scene(p) gives a list of distances; paint(k, p, n) the colour, own light 0..1 and shine of part k."""
    m = N * SS
    g = (np.arange(m) + .5) / SS - N / 2
    x, y = np.meshgrid(g, -g)
    p = np.stack([x, y, np.full_like(x, 24.)], -1)
    for _ in range(90):
        p[..., 2] -= np.clip(np.min(scene(p), 0), -1, 4) * .8
        if p[..., 2].max() < -40: break
    ds = np.stack(scene(p)); hit = (ds.min(0) < .12) & (p[..., 2] > -30); part = ds.argmin(0)
    e = .12
    n = np.stack([np.min(scene(p + np.eye(3)[i] * e), 0) - np.min(scene(p - np.eye(3)[i] * e), 0) for i in range(3)], -1)
    n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
    ao = np.clip(.45 + np.min(scene(p + n * 2.2), 0) / 2.2 * .6, .35, 1)
    half = KEY + [0, 0, 1]; half = half / np.linalg.norm(half)
    lit = np.clip(n @ KEY, 0, 1); rim = np.clip(n @ BACK, 0, 1) + .35 * np.clip(1 - n[..., 2], 0, 1) ** 3
    img = np.zeros((m, m, 3))
    for k in range(len(ds)):
        w = hit & (part == k)
        if not w.any(): continue
        col, own, shine = paint(k, p[w], n[w])
        col = np.broadcast_to(np.asarray(col, float), (w.sum(), 3)); own = np.broadcast_to(own, w.sum())[:, None]
        body = col * (.34 + .86 * lit[w][:, None]) * ao[w][:, None] + np.array([120, 104, 190]) * .4 * rim[w][:, None]
        img[w] = body * (1 - own) + col * own + 255 * shine * (np.clip(n[w] @ half, 0, 1) ** 36)[:, None]
    return np.clip(img, 0, 255), hit


def bake(name, scene, paint, line, over=None, contrast=1.12):
    img, hit = march(scene, paint)
    a = hit.reshape(N, SS, N, SS).mean((1, 3))
    c = (img * hit[..., None]).reshape(N, SS, N, SS, 3).sum((1, 3)) / np.maximum(hit.reshape(N, SS, N, SS).sum((1, 3)), 1)[..., None]
    c = np.clip((c - 110) * contrast + 112, 0, 255)
    out = np.zeros((N, N, 4), np.uint8); on = a > .42
    out[on, :3] = c[on]; out[on, 3] = 255
    pad = np.pad(on, 1); near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
    out[near & ~on] = line + (255,)
    if over: over(out)
    Image.fromarray(out).save(os.path.join(OUT, name + '.png'))


def dots(out, *pts):
    for x, y, c in pts: out[y, x] = tuple(c) + (255,)


def stars(p, pts, r):
    """How close to one of the stars drawn on the plane of the picture."""
    return np.max([np.clip(1 - length(p[..., 0] - x, p[..., 1] - y) / (r * s), 0, 1) for x, y, s in pts], 0)


def dusk_dust():
    """A little flask with a whole sunset settled in it, layer on layer."""
    def loc(p): return turn(p, 2, -14)
    def scene(p):
        q = loc(p)
        body = smin(ball(q * [1, 1.08, 1], (0, -4.2, 0), 9.3), cut(q, 3.3, 2, 8.4) - .3, 2.6)
        return [np.maximum(body, -(q[..., 1] + 12.4)), ring(q, 3.7, 1.05, 1, 7.2), cut(q, 2.7, 8, 12.2) - .5,
                np.minimum(rod(q, (3.6, 7, 1.5), (6.8, 2.2, 5.5), .5), ball(q, (6.9, 1, 5.8), 1.5))]
    def paint(k, p, n):
        q = loc(p)
        if k == 1: return BRASS, 0, .8
        if k == 2: return CORK, 0, 0
        if k == 3: return (250, 206, 120), .2, .8
        y = q[..., 1] + .9 * np.sin(q[..., 0] * .55 + 1) + .35 * np.sin(q[..., 0] * 1.9)
        c = mix((66, 36, 108), (142, 62, 150), (y + 12) / 3.2)
        c = mix(c, (236, 92, 104), (y + 8.6) / 2.4); c = mix(c, (255, 176, 84), (y + 5.4) / 2); c = mix(c, (255, 240, 178), (y + 3) / 1.2)
        glass = y > -1.4
        c = np.where(glass[..., None], mix((48, 46, 78), (128, 142, 186), 1 - n[..., 2]), c)
        s = stars(q, ((-4, -8, 1), (3, -9.6, 1), (5.4, -6, .8), (-1, -5.6, .8)), 1.1)
        return mix(c, (255, 244, 214), s * 1.6), np.where(glass, .15, .62), .9
    bake('dusk_dust', scene, paint, (28, 16, 44), lambda o: dots(o, (15, 15, (255, 226, 170)), (18, 13, (255, 170, 120))))


def lumen_resin():
    """A piece of a dead branch; the light has bled out of it and hangs in heavy drops."""
    def loc(p): return turn(p, 2, -72)
    def scene(p):
        q = loc(p); a = np.arctan2(q[..., 2], q[..., 0])
        wood = cut(q, 3.7 + .35 * np.sin(q[..., 1] * .5), -13.4 + .7 * np.sin(a * 3), 13 + .7 * np.sin(a * 4)) + .35 * np.sin(a * 7 + .5 * np.sin(q[..., 1] * .8)) - .4
        sap = smin(ball(p * [1, 1.15, 1], (-3, 3.4, 2.4), 5.2), rod(p, (-3, 3, 3.6), (-2.6, -6.6, 3.6), 2.2, 5.3), 2.4)
        sap = np.minimum(sap, smin(ball(p, (7, 5.4, 2.6), 2.7), rod(p, (7.2, 4, 3), (7.4, -1.8, 3.4), 1., 2.6), 1.5))
        return [wood * .8, sap, rod(p, (7.6, -9, 3.6), (7.6, -10.8, 3.6), .7, 1.7)]
    def paint(k, p, n):
        if k == 0:
            q = loc(p); a = np.arctan2(q[..., 2], q[..., 0]); end = np.abs(q[..., 1]) > 12.4
            c = mix((58, 42, 44), (152, 118, 98), .5 - .5 * np.sin(a * 7 + .5 * np.sin(q[..., 1] * .8)))
            return np.where(end[..., None], (206, 164, 112), c), 0, .1
        big = np.clip(1 - length(p[..., 0] + 1.2, p[..., 1] + 7.4) / 4.6, 0, 1); small = np.clip(1 - length(p[..., 0] - 7.8, p[..., 1] + 1.8) / 2.6, 0, 1)
        c = mix((150, 58, 10), (246, 158, 36), (n[..., 2] - .1) * 1.15); c = mix(c, (255, 248, 190), np.maximum(big, small * .8) * 1.5)
        return c, .55, 1.6
    bake('lumen_resin', scene, paint, (52, 22, 14), lambda o: dots(o, (12, 18, (112, 48, 12)), (13, 17, (112, 48, 12)), (13, 18, (92, 36, 12)), (14, 19, (112, 48, 12)),
                                                                   (12, 16, (150, 74, 18)), (15, 17, (150, 74, 18))))


def ash_thread():
    """A twisted hank of ash-grey yarn, tied in the middle; its loose end is still burning down."""
    def loc(p): return turn(p, 2, -40)
    def strands(q):
        y = q[..., 1]; w = 1.5 + 3.4 * np.abs(np.cos(y * .165)) ** .8
        a = y * .42
        ds = []
        for i in range(3):
            t = a + i * 2 * np.pi / 3
            ds.append(length(q[..., 0] - np.cos(t) * w * .62, q[..., 2] - np.sin(t) * 2.4) - (1.15 + w * .28))
        return np.maximum(np.min(ds, 0) * .72, np.abs(y) - 11.8)
    def scene(p):
        q = loc(p)
        loop = np.minimum(length(length(q[..., 0], (q[..., 1] - 11.4) * 1.1) - 3.2, q[..., 2]) - 1.7, length(length(q[..., 0], (q[..., 1] + 11.4) * 1.1) - 3.2, q[..., 2]) - 1.7)
        tail = np.minimum(rod(p, (-1, -1, 4), (5.4, -5.6, 5), .95), np.minimum(rod(p, (5.4, -5.6, 5), (8.6, -4.8, 5), .95), rod(p, (8.6, -4.8, 5), (10.6, -8.6, 5), .95, .8)))
        return [smin(strands(q), loop, 1.2), cut(q, 4.3, -1.7, 1.7) - .5, tail, ball(p, (11, -10, 5), 1.7)]
    def paint(k, p, n):
        q = loc(p)
        if k == 1: return mix(BRASS_D, BRASS, .5 + .5 * np.sin(q[..., 1] * 3.6)), 0, .5
        if k == 3: return mix((255, 120, 30), (255, 236, 160), n[..., 2]), .85, 0
        if k == 2: return mix((196, 188, 192), (255, 130, 40), (p[..., 0] - 7.4) / 3.2), np.clip((p[..., 0] - 7) / 4, 0, .8), 0
        fib = np.sin(q[..., 1] * 2.3 + q[..., 0] * 1.7)
        c = mix((120, 112, 124), (226, 218, 218), .5 + .5 * fib)
        s = stars(q, ((-2.4, 6.6, 1), (2, -6.4, 1), (1.6, 12.8, 1), (-1.8, -12.6, 1)), 1.4)
        return mix(c, (255, 140, 50), s * 1.8), np.clip(s * 1.3, 0, .8), .05
    bake('ash_thread', scene, paint, (30, 25, 33))


def star_glass():
    """A broken pane with a piece of the night sky left inside and a constellation in it."""
    EDGE = [(-10.5, 3.5), (-5.2, 12.6), (3.6, 9.4), (11.4, 12.4), (9.2, 1.2), (12.2, -6.4), (2.6, -13.2), (-4.4, -7.8), (-11.4, -9.2)]
    TRI = [(EDGE[i], EDGE[(i + 1) % len(EDGE)]) for i in range(len(EDGE))]
    def flat(x, y):
        d = np.full(x.shape, 1e9); inside = np.zeros(x.shape, bool)
        for (ax, ay), (bx, by) in TRI:
            ex, ey = bx - ax, by - ay; t = np.clip(((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey), 0, 1)
            d = np.minimum(d, length(x - ax - t * ex, y - ay - t * ey))
            c = (ay > y) != (by > y)
            with np.errstate(divide='ignore', invalid='ignore'): inside ^= c & (x < ex * (y - ay) / (ey if ey else 1e-9) + ax)
        return np.where(inside, -d, d)
    def loc(p): return turn(turn(p, 1, 16), 0, -12)
    def scene(p):
        q = loc(p); f = flat(q[..., 0], q[..., 1])
        slab = np.maximum(f, np.abs(q[..., 2]) - 2.2)
        return [np.maximum(slab, (f + np.abs(q[..., 2]) - .9) * .7)]
    pts = ((-6, 7, 1.1), (-1.6, 3.6, .9), (3.6, 5.4, 1.5), (5.6, -1.6, .9), (.4, -5.8, 1.2), (-6.4, -3.4, .8))
    def paint(k, p, n):
        q = loc(p); x, y = q[..., 0], q[..., 1]; f = flat(x, y)
        c = mix((16, 18, 58), (54, 48, 130), .5 + .5 * np.sin(x * .32 + y * .42 + 1)); c = mix(c, (92, 150, 214), np.clip(1 - np.abs(y - x * .7 + 1.5) / 4.2, 0, 1) * .75)
        line = np.min([rod(np.stack([x, y, 0 * x], -1), a[:2] + (0,), b[:2] + (0,), 0) for a, b in zip(pts, pts[1:])], 0)
        c = mix(c, (170, 206, 255), np.clip(1.1 - line * 1.7, 0, 1) * .7)
        c = mix(c, (255, 255, 244), stars(q, pts, 1.75) * 2.4)
        rim = np.clip((f + 1.7) / .9, 0, 1)
        return mix(c, (206, 236, 255), rim), .55 + .1 * rim, .7
    bake('star_glass', scene, paint, (14, 16, 46), lambda o: dots(o, (19, 10, (255, 255, 255))), 1.2)


def echo_crystal():
    """Two blades of one crystal on a stone foot, like a tuning fork; the sound between them has frozen in ripples."""
    def scene(p):
        foot = smin(ball(p * [1, 1.5, 1], (0, -17, 0), 7), ball(p * [1, 1.3, 1], (-5.6, -15.6, 1), 3.8), 1.5) + .4 * np.sin(p[..., 0] * 1.3) * np.sin(p[..., 1] * 1.6 + p[..., 2])
        a = crystal(p, (-2.6, -11, 0), (-9.4, 13.4, 0), 3.2, 5, .5)
        b = crystal(p, (2.8, -11, 0), (8.6, 10, -1), 3.0, 5, 1.1)
        c = crystal(p, (4.6, -10, 3), (11.4, -1.4, 4), 1.9, 5, .3)
        waves = np.min([length(p[..., 1] - y + .11 * (p[..., 0] + .2) ** 2, p[..., 2] - 1) - .55 for y in (10.6, 6.6, 2.6)], 0) * .7
        waves = np.maximum(waves, np.abs(p[..., 0] + .1) - 5.4)
        return [foot, a, b, c, waves]
    def paint(k, p, n):
        if k == 0: return mix(ASH_D, ASH, .5 + .5 * n[..., 1]), 0, .1
        if k == 4: return (206, 255, 240), .85, 0
        up = np.clip((p[..., 1] + 11) / 22, 0, 1)
        c = mix((8, 62, 78), (54, 208, 192), up * .9 + .28 * (n[..., 0] < -.15)); c = mix(c, (214, 255, 240), np.clip(up * 1.7 - 1.05, 0, 1))
        return c, .38, 1.1
    bake('echo_crystal', scene, paint, (6, 28, 38), None, 1.18)


def core_lens():
    """A thick bulging glass in a clawed brass ring; the Core's fire is caught inside and burns through."""
    def loc(p): return turn(turn(p, 1, -34), 0, 20)
    def scene(p):
        q = loc(p)
        glass = np.maximum(ball(q, (0, 0, -8), 14), ball(q, (0, 0, 8), 14))
        frame = np.maximum(np.abs(length(q[..., 0], q[..., 1]) - 11.6) - 1.0, np.abs(q[..., 2]) - 2.6) - .5
        cl = []
        for a in (90, 210, 330):
            c, s = np.cos(np.radians(a)), np.sin(np.radians(a))
            cl.append(smin(rod(q, (c * 13.6, s * 13.6, 0), (c * 12, s * 12, 3.6), 1.7, 1.4), rod(q, (c * 12, s * 12, 3.6), (c * 8, s * 8, 4.8), 1.3, .6), .8))
        return [glass, frame, np.min(cl, 0)]
    def paint(k, p, n):
        q = loc(p)
        if k == 1:
            a = np.arctan2(q[..., 1], q[..., 0]); return mix((206, 142, 60), (92, 56, 30), (np.sin(a * 6 + 1) > .95) * 1.), .02, 1.6
        if k == 2: return (240, 190, 100), .1, 1
        r = length(q[..., 0], q[..., 1]) / 10; a = np.arctan2(q[..., 1], q[..., 0])
        ray = np.clip(np.sin(a * 5 + r * 3.2), 0, 1) * (1 - r)
        c = mix((255, 252, 226), (255, 176, 52), r * 2.3); c = mix(c, (206, 60, 22), (r - .36) * 2.2); c = mix(c, (74, 18, 34), (r - .82) * 4); c = mix(c, (255, 232, 150), ray * .9)
        return c, .72, 1.5
    bake('core_lens', scene, paint, (44, 22, 20), lambda o: dots(o, (10, 11, (255, 255, 246)), (11, 10, (255, 255, 246))), 1.15)


def dawn_prism():
    """A thick wedge of clear glass with brass corners: one ray goes in white and comes out as a whole morning."""
    def loc(p): return turn(turn(p, 1, 24), 0, 14)
    def tri(q, r):
        return np.max([(q[..., 0] * np.cos(np.radians(a)) + (q[..., 1] + 2) * np.sin(np.radians(a))) - r for a in (30, 150, 270)], 0)
    def scene(p):
        q = loc(p)
        glass = np.maximum(tri(q, 6.4), np.abs(q[..., 2]) - 3.6)
        corners = np.min([np.maximum(np.maximum(tri(q, 7), np.abs(q[..., 2]) - 4.3), ball(q, c, 4.9)) for c in ((0, 11.6, 0), (-12, -8.8, 0), (12, -8.8, 0))], 0)
        return [glass, corners]
    def paint(k, p, n):
        if k == 1: return (232, 172, 82), .1, 1.2
        q = loc(p); x, y = q[..., 0], q[..., 1]; front = n[..., 2] > .8
        c = mix((255, 150, 120), (255, 246, 208), (y + 7) / 12)
        c = mix(c, (150, 96, 226), np.clip((-y - 2.6) / 5, 0, 1) * .9)
        inner = np.clip(1.2 - np.abs(tri(q, 5.2)) * 1.6, 0, 1); c = mix(c, (255, 250, 236), inner * .55)
        side = mix((112, 60, 156), (226, 112, 140), (y + 8) / 16)
        return np.where(front[..., None], c, side), np.where(front, .94, .4), .5
    def light(o):
        def put(x, y, c):
            if 0 <= x < N and 0 <= y < N: o[y, x] = tuple(c) + (255,)
        for x in range(0, 9): put(x, 20 - x // 3, (255, 253, 236))
        for x in range(9, 21): put(x, 17 - (x - 9) // 6, tuple(int(v * .45 + 255 * .55) for v in o[17 - (x - 9) // 6, x, :3]))
        for i, c in enumerate(((255, 84, 76), (255, 186, 62), (104, 220, 140), (118, 128, 255))):
            for x in range(20, 32): put(x, round(14.4 + i + (x - 20) * .38), c)
    bake('dawn_prism', scene, paint, (62, 26, 54), light, 1.12)


ALL = (dusk_dust, lumen_resin, ash_thread, star_glass, echo_crystal, core_lens, dawn_prism)

if __name__ == '__main__':
    for f in ALL: f()
    if len(sys.argv) > 1:
        sheet = Image.new('RGBA', (len(ALL) * 264 + 8, 312), (26, 22, 32, 255))
        for i, f in enumerate(ALL):
            im = Image.open(os.path.join(OUT, f.__name__ + '.png')).convert('RGBA')
            sheet.alpha_composite(im.resize((256, 256), 0), (i * 264 + 8, 4)); sheet.alpha_composite(im, (i * 264 + 100, 270))
        sheet.save(sys.argv[1])
