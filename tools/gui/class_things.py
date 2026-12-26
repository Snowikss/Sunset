"""The things of the classes: the Core's ember (block, burning and out) and the coat of leaves of the Grower.
The bow of the Core is made with the other weapons: tools/models/shard_weapons.py.

python3 tools/gui/class_things.py
"""
import json, math, os, random
from PIL import Image, ImageDraw, ImageFilter

A = os.path.join(os.path.dirname(__file__), '../../mod/src/main/resources/assets/fadedworld/')


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def ember_textures():
    rnd = random.Random(7)
    for lit in (True, False):
        im = Image.new('RGBA', (32, 32))
        px = im.load()
        cells = [(rnd.random() * 32, rnd.random() * 32) for _ in range(11)]
        for y in range(32):
            for x in range(32):
                ds = sorted(math.hypot(min(abs(x - a), 32 - abs(x - a)), min(abs(y - b), 32 - abs(y - b))) for a, b in cells)
                crack = max(0, 1 - (ds[1] - ds[0]) / 2.2)
                n = rnd.random() * .16
                if lit:
                    c = mix((0x2C, 0x6E, 0x96), (0x7C, 0xD8, 0xF0), max(0, 1 - ds[0] / 7) + n)
                    c = mix(c, (0xFF, 0xF6, 0xD8), crack)
                else:
                    c = mix((0x2A, 0x2C, 0x34), (0x4C, 0x50, 0x5C), max(0, 1 - ds[0] / 7) + n)
                    c = mix(c, (0x15, 0x15, 0x1B), crack)
                px[x, y] = (*c, 255)
        im.save(A + 'textures/block/core_ember_%s.png' % ('lit' if lit else 'out'))


def ember_models():
    faces = ('north', 'south', 'east', 'west', 'up', 'down')

    def box(a, b, tex, turn=None):
        size = [b[i] - a[i] for i in range(3)]
        uv = {'north': (size[0], size[1]), 'south': (size[0], size[1]), 'east': (size[2], size[1]), 'west': (size[2], size[1]), 'up': (size[0], size[2]), 'down': (size[0], size[2])}
        e = {'from': a, 'to': b, 'faces': {f: {'texture': tex, 'uv': [0, 0, max(.5, uv[f][0]), max(.5, uv[f][1])]} for f in faces}}
        if turn:
            e['rotation'] = turn
        return e

    def round_(r, y0, y1, tex):
        """Eight sides out of two crossed boxes and the same turned by 45 degrees."""
        w = r * math.tan(math.pi / 8)
        out = []
        for t in (None, {'axis': 'y', 'angle': 45, 'origin': [8, 8, 8]}):
            out.append(box([8 - r, y0, 8 - w], [8 + r, y1, 8 + w], tex, t))
            out.append(box([8 - w, y0, 8 - r], [8 + w, y1, 8 + r], tex, t))
        return out

    for lit in (True, False):
        e = round_(4.6, 0, 1, '#dark') + round_(3.2, 1, 2, '#brass') + round_(4.2, 2, 2.7, '#dark') + round_(5, 2.7, 3.7, '#brass')
        # claws that hold it
        for a in (0, 1):
            for s in (-1, 1):
                x = 8 + s * 4.6
                lo, hi = ([x - .5, 3.4, 7.4], [x + .5, 6.6, 8.6]) if a == 0 else ([7.4, 3.4, x - .5], [8.6, 6.6, x + .5])
                e.append(box(lo, hi, '#dark'))
        ball = round_(2.6, 3.3, 4.2, '#heart') + round_(3.7, 4.2, 5.6, '#heart') + round_(4.0, 5.6, 7.6, '#heart') + round_(3.4, 7.6, 9, '#heart') + round_(2.1, 9, 9.9, '#heart')
        if lit:
            for b in ball:
                for f in b['faces'].values():
                    f['forge_data'] = {'block_light': 15, 'sky_light': 15}
                b['shade'] = False
        e += ball
        m = {'parent': 'minecraft:block/block', 'ambientocclusion': False,
             'textures': {'brass': 'fadedworld:block/lantern_brass', 'dark': 'fadedworld:block/lantern_brass_dark',
                          'heart': 'fadedworld:block/core_ember_' + ('lit' if lit else 'out'), 'particle': 'fadedworld:block/core_ember_' + ('lit' if lit else 'out')},
             'elements': e}
        json.dump(m, open(A + 'models/block/core_ember_%s.json' % ('lit' if lit else 'out'), 'w'), separators=(',', ':'))
    json.dump({'multipart': [{'when': {'fire': '0'}, 'apply': {'model': 'fadedworld:block/core_ember_out'}},
                             {'when': {'fire': '|'.join(map(str, range(1, 13)))}, 'apply': {'model': 'fadedworld:block/core_ember_lit'}}]},
              open(A + 'blockstates/core_ember.json', 'w'), indent=2)
    json.dump({'parent': 'fadedworld:block/core_ember_lit'}, open(A + 'models/item/core_ember.json', 'w'))
    d = json.load(open(A + 'dynamiclights/item/crossroads_star.json'))
    d['item'] = 'fadedworld:core_ember'
    d['luminance'] = 12
    json.dump(d, open(A + 'dynamiclights/item/core_ember.json', 'w'), indent=2)


def coat():
    """64x32, the skin of the old armour: leaves with holes, thicker on the shoulders, thorns and a few flowers."""
    rnd = random.Random(12)
    im = Image.new('RGBA', (64, 32))
    px = im.load()
    green = [(0x2E, 0x5A, 0x2A), (0x3F, 0x78, 0x34), (0x57, 0x98, 0x3E), (0x78, 0xB4, 0x4E)]
    parts = [(0, 0, 32, 16, .5), (16, 16, 40, 32, .82), (40, 16, 56, 32, .78), (0, 16, 16, 32, .7)]
    for x0, y0, x1, y1, thick in parts:
        for _ in range(int((x1 - x0) * (y1 - y0) * thick / 2.6)):
            x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
            c = rnd.choice(green)
            for dx, dy, k in ((0, 0, 0), (1, 0, .12), (0, 1, .3), (rnd.choice((-1, 1)), rnd.choice((-1, 1)), .2)):
                q = (x + dx, y + dy)
                if x0 <= q[0] < x1 and y0 <= q[1] < y1:
                    px[q] = (*mix(c, (0x14, 0x26, 0x14), k), 255)
        for _ in range(5):          # stems and thorns
            x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1 - 5)
            for k in range(6):
                if y + k < y1 and x0 <= x < x1:
                    px[x, y + k] = (0x4A, 0x36, 0x20, 255)
                x += rnd.choice((-1, 0, 0, 1))
        for _ in range(3):
            px[rnd.randrange(x0, x1), rnd.randrange(y0, y1)] = (*rnd.choice([(0xF2, 0xE8, 0xC0), (0xE8, 0xB0, 0x4A), (0xD8, 0xE8, 0x9A)]), 255)
    for x in range(8, 16):          # the face stays free
        for y in range(10, 16):
            px[x, y] = (0, 0, 0, 0)
    im.save(A + 'textures/entity/overgrown.png')


ember_textures()
ember_models()
coat()
