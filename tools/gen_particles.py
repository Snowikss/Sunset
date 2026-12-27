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


def drawn(rows, colours):
    """A small picture by letters, centred at the bottom of a 16x16 sprite: a flower that stands on the ground."""
    img = Image.new('RGBA', (16, 16))
    left, top = (16 - len(rows[0])) // 2, 16 - len(rows)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.':
                h = colours[c]
                img.putpixel((left + x, top + y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
    return img


GREEN = {'g': '4f9a3c', 'd': '2f6b34', 'l': '8fd05a'}
BLOOMS = [
    # daisy
    drawn(['..ww..w..', '.wwyyww..', '.wyyoyw..', '..wyyww..', '..wwww...', '....g....', '....g..l.', '.l..g.lg.', '.gl.ggd..', '..ggg....', '...dg....'],
          {**GREEN, 'w': 'f6f1e4', 'y': 'f4c542', 'o': 'd9892b'}),
    # bellflower
    drawn(['....g....', '...ggg...', '..gg.gg..', '..b...b..', '.bcb.bcb.', '.bbb.bbb.', '.v.v.v.v.', '....g....', '.l..g..l.', '..ggggg..', '...dd....'],
          {**GREEN, 'b': '7f86ea', 'c': 'b4bcff', 'v': '5a5cc4'}),
    # poppy of dawn
    drawn(['..rr.rr..', '.rrprprr.', '.rppkprr.', '..rpkpr..', '...rrr...', '....g....', '....g.l..', '.l..ggg..', '..ggg....', '...dg....'],
          {**GREEN, 'r': 'e2616f', 'p': 'f79aa0', 'k': '5a2a3c'}),
    # sprout with two leaves
    drawn(['.ll...ll.', 'lggl.lggl', '.dggggggd', '..ddggd..', '....g....', '....g....', '...dg....'], GREEN),
    # fern
    drawn(['......ll.', '.ll..lg..', 'l..l.gl..', '.gglgg...', '.ldggdll.', 'l..ggd..l', '...dg....'], GREEN),
    # golden spikes
    drawn(['....y....', '...yhy...', '.y..y..y.', 'yhy.g.yhy', '.y.yhy.y.', '.g..y..g.', '..g.g.g..', '..gdgdg..', '...ggg...', '...dg....'],
          {**GREEN, 'y': 'f0b63c', 'h': 'ffe28a'}),
]


def petal(k):
    def f(u, v):
        c, s = math.cos(.7 + k * 1.3), math.sin(.7 + k * 1.3)
        x, y = u * c - v * s, u * s + v * c
        inside = (x / .8) ** 2 + (y / (.34 + .16 * x)) ** 2 < 1
        shade = .84 + .16 * max(0, min(1, x + .5))
        return shade, shade, shade, 1 if inside else 0
    return f


SPRITES = {
    'bloom': BLOOMS,
    'petal': [sprite(8, petal(k)) for k in range(3)],
    'light_mote': [sprite(16, mote(k)) for k in range(3)],
    'firefly': [sprite(8, mote(0))],
    'dark_wisp': [sprite(32, cloud(40 + k, .7)) for k in range(4)],
    'mist': [sprite(32, cloud(60 + k, 1.1)) for k in range(3)],
    'leaf': [sprite(8, leaf(k)) for k in range(3)],
}
# Other particles that wear the sprites of an old one.
ALSO = {'grow_mote': 'light_mote', 'grow_seed': 'light_mote'}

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
    for name, of in ALSO.items():
        with open(os.path.join(ROOT, 'particles', name + '.json'), 'w') as fh:
            json.dump({'textures': [f'fadedworld:{of}_{i}' for i in range(len(SPRITES[of]))]}, fh, indent=2)
            fh.write('\n')
