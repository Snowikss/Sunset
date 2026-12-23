"""Ores, 32x32, with their models and block states: only the vein is drawn, with a clear ground. The block model lays it over the game's own stone, so an ore
always sits flush in the rock around it. Each vein is a small height map sunk into rough rock and lit from the top left,
and every ore has a shape of its own, not only a colour.
In stone the Core has warmed the vein (smouldering cracks), in deepslate the Darkness has grown around it (soot, dim violet).
Run: python3 tools/models/ores.py"""
import json, os, zlib
import numpy as np
from PIL import Image
ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets')
OUT = os.path.join(ASSETS, 'fadedworld', 'textures', 'block', 'ore')
N = 32
Y, X = np.mgrid[0:N, 0:N].astype(float)


def noise(r, cells):
    """Smooth noise 0..1 that repeats at the edges."""
    g = r.random((cells, cells)); u, v = X / N * cells, Y / N * cells
    a, b = u.astype(int), v.astype(int); s = lambda t: t * t * (3 - 2 * t); fu, fv = s(u - a), s(v - b)
    q = lambda i, j: g[(b + j) % cells, (a + i) % cells]
    return (q(0, 0) * (1 - fu) + q(1, 0) * fu) * (1 - fv) + (q(0, 1) * (1 - fu) + q(1, 1) * fu) * fv


def seg(x1, y1, x2, y2):
    """Distance to a line piece and the place along it."""
    dx, dy = x2 - x1, y2 - y1
    t = np.clip(((X - x1) * dx + (Y - y1) * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
    return np.hypot(X - x1 - t * dx, Y - y1 - t * dy), t


def gem(cx, cy, w, l, a):
    """A cut stone lying at angle a: flat facets that meet in ridges."""
    c, s = np.cos(a), np.sin(a)
    u, v = (X - cx) * c + (Y - cy) * s, -(X - cx) * s + (Y - cy) * c
    return (1 - np.abs(u) / l - np.abs(v) / w) * w * 1.15


# Each ore: (height above the rock, tone 0..1 that picks a second palette, how rough the rock around is)
def coal(r):
    h = np.full((N, N), -9.); p = [(9, 8), (22, 7), (15, 17), (25, 20), (7, 23), (18, 27)]
    for x, y in p:
        k = np.full((N, N), 9.); n = 5; a0 = r.random() * 6
        for j in range(n):
            a = a0 + j * 6.283 / n + r.uniform(-.3, .3); k = np.minimum(k, (r.uniform(3.4, 5.2) - (X - x) * np.cos(a) - (Y - y) * np.sin(a)) * r.uniform(.5, 1.1))
        h = np.maximum(h, np.minimum(k, 2.6 + ((X - x) * .16 + (Y - y) * r.uniform(-.2, .2))))
    return h, np.zeros((N, N)), .8


def iron(r):
    w = Y + X * .55 + noise(r, 4) * 7                      # banded iron: thin wavy sheets, broken by the rock
    band = np.abs((w / 5.2) % 1 - .5) * 2
    body = np.maximum(9.5 - np.hypot(X - 11, (Y - 10) * 1.25), 8.5 - np.hypot(X - 21, (Y - 22) * 1.25))
    return np.minimum((1 - band) * 3.6 - .7, body * .8), (band > .5) * 1., 1.1


def copper(r):
    h = np.full((N, N), -9.); tip = np.zeros((N, N))
    def grow(x, y, a, n, w, d):
        nonlocal h, tip
        x2, y2 = x + np.cos(a) * n, y + np.sin(a) * n
        q, t = seg(x, y, x2, y2); k = (w * (1 - .3 * t) - q) * 1.5
        tip = np.where(k > h, d * .3 + t * .25, tip); h = np.maximum(h, k)
        if d < 3:
            for s in (-1, 1): grow(x + (x2 - x) * r.uniform(.5, .8), y + (y2 - y) * r.uniform(.5, .8), a + s * r.uniform(.7, 1.1), n * .62, w * .8, d + 1)
            grow(x2, y2, a + r.uniform(-.4, .4), n * .6, w * .8, d + 1)
    grow(16, 17, .5, 7, 2.2, 0); grow(16, 17, 2.7, 7.5, 2.2, 0); grow(16, 17, 4.6, 7.5, 2.2, 0)
    return h, (tip + noise(r, 8) * .35 > .85) * 1., .7


def gold(r):
    h = np.full((N, N), -9.)                               # a thin vein that swells into nuggets
    way = [(1, 6), (5, 9), (8, 8), (12, 13), (17, 13), (20, 18), (25, 19), (30, 25)]
    for pts, w in ((way, 1.9), ([(12, 13), (10, 18), (12, 22), (9, 28)], 1.6), ([(17, 13), (21, 9), (24, 9), (28, 4)], 1.5)):
        for a, b in zip(pts, pts[1:]): h = np.maximum(h, (w - seg(*a, *b)[0]) * 1.5)
    for x, y in ((7, 9), (16, 13), (11, 21), (24, 19), (23, 9), (21, 27), (4, 17)):
        for j in range(3):
            q = r.uniform(1.5, 2.9); a, b = x + r.uniform(-2, 2), y + r.uniform(-2, 2)
            h = np.maximum(h, np.sqrt(np.maximum(0, q * q - (X - a) ** 2 - (Y - b) ** 2)) * 1.3 - .2)
    return h + (noise(r, 11) - .5) * 2.2, np.zeros((N, N)), .8


def redstone(r):
    h = np.full((N, N), -9.); t = np.zeros((N, N))
    for x, y, q in ((9, 10, 4.6), (15, 7, 3), (14, 13, 3.4), (6, 16, 2.6), (22, 21, 4.8), (17, 24, 3.2), (26, 15, 2.8), (27, 26, 2.2), (25, 6, 1.9), (7, 26, 2.3)):
        d = np.hypot(X - x, Y - y); k = np.where(d < q, np.sqrt(np.maximum(0, q * q - d * d)), -9)
        t = np.where(k > h, (np.hypot(X - x - q * .25, Y - y - q * .3) < q * .42) * 1., t); h = np.maximum(h, k)
    return h - .5, t, .9


def lapis(r):
    a = np.maximum(10 - np.hypot(X - 11, Y - 12), 8.5 - np.hypot(X - 23, Y - 22)); a = np.maximum(a, 5 - np.hypot(X - 26, Y - 6)) + (noise(r, 5) - .5) * 4
    ring = np.floor(a / 1.55) % 3                          # banded like an agate
    return np.minimum(a, 2.2) + (ring == 1) * .25, (ring == 0) * 1., 1.0


def diamond(r):
    h = np.full((N, N), -9.)
    for x, y, w, l, a in ((10, 11, 5.4, 8, .9), (22, 20, 5.6, 8.4, 2.3), (18, 9, 3.4, 5, 2.0), (12, 22, 3.8, 5.6, .3), (26, 9, 2.6, 4, .8), (5, 20, 2.4, 3.6, 1.7), (17, 28, 2.4, 3.4, .2)): h = np.maximum(h, gem(x, y, w, l, a))
    return h * .9, np.zeros((N, N)), .5


def emerald(r):
    h, face = np.full((N, N), -9.), np.full((N, N), -1.)
    for x, y, w, l, a in ((11, 12, 4.2, 11, 1.12), (21, 18, 3.8, 10.5, 1.95), (6, 25, 2.6, 6, .5), (25, 6, 2.5, 5.5, 2.5), (27, 28, 2, 4, .9)):
        c, s = np.cos(a), np.sin(a); u, v = (X - x) * c + (Y - y) * s, -(X - x) * s + (Y - y) * c
        k = np.minimum(w - np.abs(v), (l - np.abs(u) - np.abs(v) * .8) * 1.2)
        side = np.where(v > w * .3, .1, np.where(v < -w * .35, .7, .46))           # three flat sides, light from the top left
        side = np.where(l - np.abs(u) < w * 1.05 + np.abs(v) * .2, np.where(u < 0, .95, .22), side)   # the cut ends
        face = np.where((k > .2) & (k + 2 > h), side, face); h = np.where(k > .2, np.maximum(h, k + 2), h)
    return h, np.zeros((N, N)), .5, face


def quartz(r):
    h = np.full((N, N), -9.)                               # needles that fan out of the rock
    for x, y, a in ((9, 19, 4.4), (22, 29, 4.5), (23, 4, 1.9)):
        for j in range(4):
            b = a + (j - 1.5) * .72 + r.uniform(-.1, .1); l = r.uniform(4.6, 6); h = np.maximum(h, gem(x + np.cos(b) * l, y + np.sin(b) * l, 1.9, l, b) * 1.4)
    return h, np.zeros((N, N)), .4


def light(r):
    h = np.full((N, N), -9.)                               # splinters of a burst sun, all pointing away from one place
    for a, d, l, w in ((.3, 8, 7, 2.6), (1.3, 7, 5, 2.2), (2.2, 9, 7, 2.8), (3.3, 8, 6, 2.4), (4.2, 8, 7, 2.6), (5.2, 9, 6, 2.4)): h = np.maximum(h, gem(16 + np.cos(a) * d, 16 + np.sin(a) * d, w, l, a))
    return np.maximum(h, gem(16, 16, 3, 3, .8)) * 1.1, np.zeros((N, N)), .4


def dark(r):
    h = np.full((N, N), -9.); t = np.zeros((N, N))         # claws, bent like the shard that falls out
    for x, y, q, a in ((11, 12, 7, .4), (22, 21, 6.4, 3.4), (24, 7, 3.6, 2.2), (7, 25, 3.8, 5.2)):
        k = np.minimum(q - np.hypot(X - x, Y - y), np.hypot(X - x - np.cos(a) * q * .62, Y - y - np.sin(a) * q * .62) - q * .72) * 1.4
        h = np.maximum(h, k); t = np.maximum(t, (np.abs(np.hypot(X - x, Y - y) - q * .55) < .6) & (k > 0) & (noise(r, 9) > .35))
    return h, t, .5


# palettes: dark to light; the second one is taken where the tone is 1
P = dict(
    coal=(coal, ['0f0e12', '1c1b20', '2c2b31', '45434b', '6b6973'], None),
    iron=(iron, ['5a3a2c', '8a5f4a', 'b98c72', 'dbb69c', 'f6e0cd'], ['47281d', '6b3a26', '8f4f30', 'b06a42', 'c98a60']),
    copper=(copper, ['5c2a1c', '8f4429', 'c0633f', 'e08a5e', 'f8bd94'], ['1f4a40', '2f7062', '4b9c86', '7cc4aa', 'b8e6d0']),
    gold=(gold, ['6b3d0c', 'a8681a', 'dc9f2c', 'f8cd50', 'fff3ae'], None),
    redstone=(redstone, ['3c0408', '720a10', 'b01418', 'e2342a', 'ffb0a0'], ['720a10', 'b81a18', 'f04a2c', 'ff8048', 'ffc890']),
    lapis=(lapis, ['101c50', '1b2f80', '2a48ae', '4168d2', '7fa2f4'], ['3a5cc0', '5a82e0', '86a8f4', 'a8c4fc', 'd4e2ff']),
    diamond=(diamond, ['14505c', '2a8c98', '4fc4c8', '96ece6', 'f0fffc'], None),
    emerald=(emerald, ['0a3c20', '146a38', '24a058', '5ed88a', 'd2ffdc'], None),
    quartz=(quartz, ['6a5450', 'a08a84', 'cfbeb6', 'eee4dc', 'fffcf8'], None),
    nether_gold=(gold, ['6b3d0c', 'a8681a', 'dc9f2c', 'f8cd50', 'fff3ae'], None),
    light=(light, ['a8581a', 'e09a34', 'ffcf66', 'fff0b0', 'fffef0'], None),
    dark=(dark, ['0c0812', '1e1430', '36225a', '533a86', '8a68c0'], ['7a3cc0', '9a54e4', 'b878f8', 'd4a4ff', 'f0dcff']))
VANILLA = ('coal', 'iron', 'copper', 'gold', 'redstone', 'lapis', 'diamond', 'emerald')
SOOTY = ('quartz', 'nether_gold', 'dark')                  # no embers in the cracks, the Darkness is closer there
rgb = lambda s: tuple(int(s[k:k + 2], 16) for k in (0, 2, 4))


def shift(m, x, y):
    o = np.zeros_like(m); o[max(0, y):N + min(0, y), max(0, x):N + min(0, x)] = m[max(0, -y):N + min(0, -y), max(0, -x):N + min(0, -x)]; return o


def build(name, deep):
    r = np.random.default_rng(zlib.crc32(name.encode()) + deep)
    f, main, second = P[name]
    h, tone, rough, *face = f(r)
    if deep and not face: h, tone = h[::-1, ::-1], tone[::-1, ::-1]
    elif deep: h, face = h[:, ::-1], [face[0][:, ::-1]]
    rock = (noise(r, 7) * .6 + noise(r, 16) * .4) * 2 * rough
    ore = h > rock
    lone = ore & ~(shift(ore, 1, 0) | shift(ore, -1, 0) | shift(ore, 0, 1) | shift(ore, 0, -1)); ore &= ~lone
    gy, gx = np.gradient(np.where(ore, h, rock))
    lit = (gx + gy) * .62 / np.sqrt(1 + gx * gx * .5 + gy * gy * .5) + .5 + (noise(r, 16) - .5) * .22
    if face: lit = face[0] + (noise(r, 16) - .5) * .12
    lit = np.clip(lit, 0, .999)
    img = np.zeros((N, N, 4), np.uint8)
    near = np.full((N, N), 99.)                            # distance to the vein
    ys, xs = np.nonzero(ore)
    for x, y in zip(xs, ys): near = np.minimum(near, np.hypot(X - x, Y - y))
    # what the Core or the Darkness did to the rock around
    haze, ridge = r.random((N, N)), np.abs(noise(r, 4) + noise(r, 9) * .35 - .67)
    crack = (ridge < .075) & (near < 6) & (noise(r, 5) > (.6 if deep else .5))
    edge = (X > 0) & (Y > 0) & (X < N - 1) & (Y < N - 1)
    if deep:
        soot = ((near < 1.5) | (noise(r, 8) * 3.4 + haze * .8 > near) & (near < 4) | crack) & edge
        img[soot] = (22, 19, 27, 255); img[soot & (haze > .7)] = (32, 27, 40, 255)
        img[crack & soot & (near > 1) & (haze > .35)] = (84, 58, 118, 255); img[crack & soot & (near > 1) & (haze > .85)] = (150, 108, 200, 255)
    else:
        img[(near < 1.5) & edge] = (70, 66, 65, 255); img[(near < 1.1) & (shift(ore, 1, 0) | shift(ore, 0, 1))] = (50, 46, 46, 255)
        img[crack & edge] = (84, 58, 48, 255)
        img[crack & edge & (ridge < .05)] = (206, 92, 34, 255); img[crack & edge & (ridge < .02)] = (255, 178, 88, 255)
    for y, x in zip(*np.nonzero(ore)):
        pal = second if second and tone[y, x] > .5 else main
        c = np.array(rgb(pal[int(lit[y, x] * 5)])) * (.9 if deep else 1)
        img[y, x] = (*c.astype(int), 255)
    if name == 'coal':                                     # still smouldering between the lumps
        glow = ore & (h < 1.7) & (noise(r, 6) > (.7 if deep else .55)); img[glow] = (196, 74, 28, 255); img[glow & (h < 1.1)] = (255, 160, 70, 255)
    if name == 'lapis': img[ore & (haze > .965)] = (240, 208, 120, 255)
    return Image.fromarray(img)


def debris():
    """What is left of something older: a coil pressed into scorched rock. A whole picture, there is no rock behind it."""
    for side in (True, False):
        r = np.random.default_rng(5 + side)
        h = noise(r, 6) * 1.6 + noise(r, 16) * .9
        if side: h += np.maximum(0, 1.6 - np.abs((Y + noise(r, 4) * 5) % 8 - 4)) * 1.5
        else:
            a = np.arctan2(Y - 15.5, X - 15.5); d = np.hypot(X - 15.5, Y - 15.5); h += np.where(d < 14.5, np.maximum(0, 1.7 - np.abs((d - a / 6.2832 * 5) % 5 - 2.5)) * 1.7, 1)
        gy, gx = np.gradient(h); lit = np.clip((gx + gy) * .34 + .42 + (r.random((N, N)) - .5) * .12, 0, .999)
        pal = np.array([rgb(v) for v in ['1e1210', '38231e', '573831', '7a5446', 'a07c68']], np.uint8); img = pal[(lit * 5).astype(int)]
        glow = (h < .75) & (noise(r, 5) > .5); img[glow] = (96, 48, 150); img[glow & (h < .55)] = (168, 104, 240)
        Image.fromarray(img).save(os.path.join(ASSETS, 'minecraft', 'textures', 'block', 'ancient_debris_%s.png' % ('side' if side else 'top')))


def dump(o, *path):
    p = os.path.join(ASSETS, *path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as f: json.dump(o, f, indent=2); f.write('\n')


def templates():
    """Rock and vein in the same place, like the grass on the side of a grass block. The six faces turn the vein differently."""
    turns = ((0, 0), (1, 0), (0, 1), (1, 1))
    for t in range(2):
        f1, f2 = {}, {}
        for k, d in enumerate(('down', 'up', 'north', 'south', 'west', 'east')):
            u, v = turns[(k + t * 2 + (k // 4)) % 4]
            f1[d] = {'uv': [0, 0, 16, 16], 'texture': '#end' if k < 2 else '#rock', 'cullface': d}
            f2[d] = {'uv': [16 * u, 16 * v, 16 - 16 * u, 16 - 16 * v], 'texture': '#vein', 'cullface': d}
        dump({'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout_mipped', 'textures': {'particle': '#rock'},
              'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': f} for f in (f1, f2)]}, 'fadedworld', 'models', 'block', 'ore_%d.json' % t)


def wire(space, block, vein, rock, end=None):
    names = [block, block + '_turned']
    for t, n in enumerate(names):
        dump({'parent': 'fadedworld:block/ore_%d' % t, 'textures': {'rock': rock, 'end': end or rock, 'vein': 'fadedworld:block/ore/' + vein}}, space, 'models', 'block', n + '.json')
    dump({'variants': {'': [{'model': space + ':block/' + n} for n in names]}}, space, 'blockstates', block + '.json')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True); os.makedirs(os.path.join(ASSETS, 'minecraft', 'textures', 'block'), exist_ok=True)
    templates(); debris()
    for n in P:
        if n in VANILLA:
            for deep in (False, True): build(n, deep).save(os.path.join(OUT, ('deepslate_' if deep else '') + n + '.png'))
            wire('minecraft', n + '_ore', n, 'minecraft:block/stone')
            wire('minecraft', 'deepslate_' + n + '_ore', 'deepslate_' + n, 'minecraft:block/deepslate', 'minecraft:block/deepslate_top')
        else: build(n, n in SOOTY).save(os.path.join(OUT, n + '.png'))
    wire('minecraft', 'nether_quartz_ore', 'quartz', 'minecraft:block/netherrack')
    wire('minecraft', 'nether_gold_ore', 'nether_gold', 'minecraft:block/netherrack')
    wire('fadedworld', 'light_ore', 'light', 'minecraft:block/stone')
    wire('fadedworld', 'dark_ore', 'dark', 'fadedworld:block/shaded_stone')
