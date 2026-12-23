"""Draws the particle sprites of the mod. Run: python3 tools/gen_particles.py (needs Pillow)."""
import json
import math
import os
import random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld')


def sprite(size, fn):
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            u, v = (x + .5) / size * 2 - 1, (y + .5) / size * 2 - 1
            r, g, b, a = fn(u, v)
            px[x, y] = tuple(max(0, min(255, int(c * 255))) for c in (r, g, b, a))
    return img


def mote(k):
    def f(u, v):
        d = math.hypot(u, v)
        core = max(0, 1 - d / (.28 + .06 * k))
        halo = max(0, 1 - d) ** 2.2
        cross = max(0, 1 - abs(u) * 9) * max(0, 1 - abs(v) * 1.1) + max(0, 1 - abs(v) * 9) * max(0, 1 - abs(u) * 1.1)
        return 1, 1, 1, min(1, core + halo * .55 + cross * .35 * (k == 1))
    return f


def cloud(seed, power):
    r = random.Random(seed)
    blobs = [(r.uniform(-.45, .45), r.uniform(-.45, .45), r.uniform(.3, .55)) for _ in range(7)]

    def f(u, v):
        a = 0
        for x, y, s in blobs:
            a += max(0, 1 - math.hypot(u - x, v - y) / s) * .5
        return 1, 1, 1, min(1, a) * max(0, 1 - math.hypot(u, v)) ** power
    return f


def leaf(k):
    def f(u, v):
        c, s = math.cos(.6 + k), math.sin(.6 + k)
        x, y = u * c - v * s, u * s + v * c
        w = .42 * math.cos(x * 1.5) * (1 - .35 * x)
        inside = abs(x) < .82 and abs(y) < w
        shade = .82 if abs(y) < .09 else 1.0 if y < 0 else .9
        return shade, shade, shade, 1 if inside else 0
    return f


SPRITES = {
    'light_mote': [sprite(16, mote(k)) for k in range(3)],
    'firefly': [sprite(8, mote(0))],
    'dark_wisp': [sprite(32, cloud(40 + k, .7)) for k in range(4)],
    'mist': [sprite(32, cloud(60 + k, 1.1)) for k in range(3)],
    'leaf': [sprite(8, leaf(k)) for k in range(3)],
}

if __name__ == '__main__':
    os.makedirs(os.path.join(ROOT, 'textures', 'particle'), exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'particles'), exist_ok=True)
    for name, imgs in SPRITES.items():
        names = []
        for i, img in enumerate(imgs):
            n = f'{name}_{i}' if len(imgs) > 1 else name
            img.save(os.path.join(ROOT, 'textures', 'particle', n + '.png'))
            names.append('fadedworld:' + n)
        with open(os.path.join(ROOT, 'particles', name + '.json'), 'w') as fh:
            json.dump({'textures': names}, fh, indent=2)
            fh.write('\n')
