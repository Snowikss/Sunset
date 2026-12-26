"""The bowl that calls a rare beast, the two wall trophies and the icons of the two unique parts.
The skins come from the beasts themselves, so run tools/models/beasts.py first. Run: python3 tools/models/trophies.py"""
import json, math, os
import numpy as np
from PIL import Image
import kit
import beasts
import extinct
from buildings import eight, fire, hoop, round_at, write_block
from lanterns import RES, box, save, save_icon, write

BLOCK = 'fadedworld:block/'


def skins(make, name):
    """Part name -> its boxes, and the painted texture, without painting anything again."""
    got = []
    build, kit.Model.build = kit.Model.build, lambda m: (m.pack(), got.append(m))
    try: make()
    finally: kit.Model.build = build
    return got[0], np.asarray(Image.open(os.path.join(kit.TEX, name + '.png')).convert('RGBA'))


def face(model, img, part, index=0, side='north'):
    b = next(p for p in model.parts if p.name == part).boxes[index]
    for name, u, v, w, h, *_ in b.faces():
        if name == side: return img[round((b.uv[1] + v) * 2):round((b.uv[1] + v + h) * 2), round((b.uv[0] + u) * 2):round((b.uv[0] + u + w) * 2)]


def tile(a, name, w, h=None):
    i = Image.fromarray(a).resize((w, h or w), Image.NEAREST)
    save(np.asarray(i, float), name)



def textures():
    m, t = skins(beasts.moth, 'moth')
    wing = np.concatenate([face(m, t, 'wing_l'), face(m, t, 'outer_l')], 1)
    tile(wing, 'trophy_wing', 64)
    tile(face(m, t, 'hind_l'), 'trophy_hind', 64)
    tile(face(m, t, 'mask'), 'trophy_mask', 16)
    tile(face(m, t, 'feeler_l'), 'trophy_feeler', 16)
    tile(face(m, t, 'head'), 'trophy_fur', 16)
    m, t = skins(beasts.ringer, 'ringer')
    b = next(i for i, x in enumerate(next(p for p in m.parts if p.name == 'bell').boxes) if x.s[1] == 14.25)
    tile(face(m, t, 'bell', b), 'trophy_bronze', 32)
    tile(face(m, t, 'bell', 6), 'trophy_bronze_side', 32)
    tile(face(m, t, 'hammer', 1, 'west'), 'trophy_iron', 16)
    tile(face(m, t, 'white_r1'), 'trophy_finger', 16)
    m, t = skins(extinct.extinct, 'extinct')
    for i, n in enumerate('abc'): tile(face(m, t, 'head', i + 1), 'trophy_face_' + n, 32)
    tile(face(m, t, 'arc0'), 'trophy_gold', 16)
    tile(face(m, t, 'ray0')[::-1], 'trophy_ray', 16)
    return wing


def board():
    """A slab of dark stone in a brass frame, flat on the wall."""
    o = [box([2, 1.5, 14.6], [14, 14.5, 16], 'stone'), box([3, 2.5, 14.2], [13, 13.5, 14.6], 'dark')]
    for y in (1, 13.8): o.append(box([1.5, y, 14.2], [14.5, y + 1.2, 16], 'brass'))
    for x in (1.3, 13.5): o.append(box([x, 1.2, 14.3], [x + 1.2, 14.8, 16], 'brass'))
    return o


def moth():
    o = board()
    for s in (-1, 1):
        for tex, y0, y1, long, tilt, z in (('wing', 3.2, 17.2, 15, 22.5, 12.2), ('hind', -2.4, 9.2, 10.5, 22.5, 13.0)):
            a, b = sorted((8 + s * .8, 8 + s * long))
            e = box([a, y0, z], [b, y1, z], tex, ('y', -s * tilt, [8 + s * .8, 8, z]), 'north south', whole=True)
            # the north side is seen from the front, where left and right change places
            for n, f in e['faces'].items():
                if (n == 'north') == (s > 0): f['uv'] = [16, 0, 0, 16]
            o.append(e)
        o.append(box([8 + s * 1.4 - 1.3, 12.2, 11.4], [8 + s * 1.4 + 1.3, 17.6, 11.4], 'feeler', ('z', -s * 22.5, [8 + s * 1.4, 12.2, 11.4]), 'north south', whole=True))
    o += [box([5.6, 5.4, 11.6], [10.4, 12.6, 14.4], 'fur'), box([6.2, 3.2, 12.2], [9.8, 5.4, 14.4], 'fur'), box([5.9, 6.0, 10.8], [10.1, 12.2, 11.8], 'mask', whole=True, faces='north')]
    o += [box([5.9, 6.0, 10.8], [10.1, 12.2, 11.7], 'fur', faces='east west up down')]
    return o


def bell():
    o = board()
    o += [box([7, 13, 8.4], [9, 14.4, 14.6], 'iron'), box([7.4, 11.8, 8.6], [8.6, 13.2, 10.2], 'iron')]
    z = 9.2
    for r, y0, y1, tex in ((2.6, 10.9, 12.0, 'side'), (3.7, 9.8, 11.0, 'side'), (4.3, 4.4, 9.9, 'side'), (4.9, 3.0, 4.5, 'side'), (5.6, 1.9, 3.1, 'side')): o += round_at(8, z, r, y0, y1, tex)
    o.append(box([6.2, 4.4, z - 4.36], [9.8, 9.9, z - 4.3], 'bronze', faces='north', whole=True))
    o += [box([7.5, .2, z - .5], [8.5, 2.4, z + .5], 'iron'), box([6.9, -.9, z - 1.1], [9.1, .6, z + 1.1], 'iron')]
    for s in (-1, 1):
        for i in range(4): o.append(box([8 + s * (1.5 + i * .85) - .32, 1.2, z - 5.95 + i * .45], [8 + s * (1.5 + i * .85) + .32, 3.7, z - 5.4 + i * .45], 'finger'))
    return o


def crown():
    """The gilded face under what is left of a crown of rays."""
    o, c = board(), [8, 6.8, 13]
    for turn, long in ((-45, 3), (-22.5, 5.5), (22.5, 4), (45, 5.5)):
        rot = ('z', turn, c)
        o.append(box([5.4, 13.0, 12.3], [10.6, 14.6, 13.5], 'gold', rot))
        o.append(box([6.6, 14.5, 12.9], [9.4, 14.5 + long, 12.9], 'ray', rot, 'north south', whole=True))
    for i, (n, w, y0, y1) in enumerate((('a', 5, 1.8, 11.8), ('b', 10, 4.3, 9.3), ('c', 8.5, 2.8, 10.8))):
        z = 11.2 + .02 * i
        o.append(box([8 - w / 2, y0, z], [8 + w / 2, y1, 14.4], 'gold', faces='east west up down south'))
        o.append(box([8 - w / 2, y0, z], [8 + w / 2, y1, 14.4], 'face_' + n, faces='north', whole=True))
    return o


def bowl(lit):
    """A wide shallow bowl on three stone steps, old wax over its rim."""
    o = [box([2, 0, 2], [14, 1.4, 14], 'stone'), box([3, 1.4, 3], [13, 2.2, 13], 'dark')] + eight(2.6, 2.2, 4.6, 'stone') + eight(3.2, 3.0, 3.6, 'brass')
    o += eight(4.8, 4.6, 5.8, 'stone') + hoop(5.0, 6.6, 5.6, 8.2, 'stone') + hoop(4.9, 6.9, 8.0, 8.8, 'brass')
    o += eight(5.4, 5.8, 7.2, 'coal' if lit else 'irond', 13 if lit else 0)
    for x, z, h in ((2.2, 6, 3), (13, 9.5, 4.2), (6.5, 1.3, 3.6), (9.4, 13.9, 2.6)): o.append(box([x, 8.6 - h, z], [x + .9, 8.95, z + .9], 'fur'))
    if lit: o += fire(7, 16, 4.6) + [box([4.2, 7, 6.2], [9.4, 13, 6.2], 'flame', ('y', 22.5, [7, 8, 6]), 'north south', 15, True), box([7, 7, 10.2], [12, 12.4, 10.2], 'flame', ('y', 22.5, [9, 8, 10]), 'north south', 15, True)]
    return o


def put(name, elements, **more):
    write_block(name, elements)
    path = os.path.join(RES, 'models', 'block', name + '.json')
    j = json.load(open(path))
    mine = {'wing': 'trophy_wing', 'hind': 'trophy_hind', 'mask': 'trophy_mask', 'feeler': 'trophy_feeler', 'fur': 'trophy_fur', 'bronze': 'trophy_bronze', 'side': 'trophy_bronze_side', 'finger': 'trophy_finger', 'face_a': 'trophy_face_a', 'face_b': 'trophy_face_b', 'face_c': 'trophy_face_c', 'gold': 'trophy_gold', 'ray': 'trophy_ray'}
    used = {f['texture'][1:] for e in elements for f in e['faces'].values()}
    j['textures'].update({k: BLOCK + v for k, v in mine.items() if k in used})
    j.update(more)
    write('block/' + name, j)


SLOT = {'gui': {'rotation': [8, 160, 0], 'translation': [0, 0, 0], 'scale': [.58, .58, .58]}, 'ground': {'translation': [0, 3, 0], 'scale': [.35, .35, .35]}, 'fixed': {'rotation': [0, 180, 0], 'scale': [.6, .6, .6]},
        'thirdperson_righthand': {'rotation': [70, 200, 0], 'translation': [0, 2, 0], 'scale': [.36, .36, .36]}, 'firstperson_righthand': {'rotation': [0, 200, 0], 'translation': [0, 2, 0], 'scale': [.36, .36, .36]}}


def outline(img):
    a = np.asarray(img).copy(); on = a[..., 3] > 110
    pad = np.pad(on, 1); near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
    return a[..., :3].astype(float), on, near & ~on


def icons(wing):
    # the outer half of the wing, torn off, its broken edge still glowing
    w = Image.fromarray(wing).crop((26, 0, wing.shape[1], wing.shape[0]))
    w = w.rotate(38, expand=True, resample=Image.NEAREST); w = w.crop(w.getbbox())
    k = 29 / max(w.size); w = w.resize((round(w.width * k), round(w.height * k)), Image.LANCZOS)
    c = Image.new('RGBA', (32, 32)); c.paste(w, ((32 - w.width) // 2, (32 - w.height) // 2))
    rgb, on, line = outline(c)
    rgb = np.clip((rgb - 110) * 1.25 + 126, 0, 255)
    y, x = np.mgrid[0:32, 0:32]
    edge = line.copy(); p = np.pad(edge, 1); touch = on & (p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:])
    hot = touch & ((x * 5 + y * 7) % 4 < 2) & (y > 13)
    rgb[hot] = (255, 150, 60)
    rgb[line] = (40, 24, 22)
    save_icon('moth_wing', rgb, on, line)
    # the clapper: an eye, a long stem, a heavy round end
    y, x = np.mgrid[0:128, 0:128] / 4 + .125
    u, v = (x - y + 0) / math.sqrt(2), (x + y - 32) / math.sqrt(2)      # v runs down to the right
    r = np.random.default_rng(5)
    stem = (np.abs(u) < 1.5 + .05 * (v + 10)) & (v > -12) & (v < 9)
    ball = np.hypot(u, (v - 10.5) / .92) < 6.2
    end = (np.abs(u) < 2.4) & (v > 15) & (v < 18.5)
    d = np.hypot(u, v + 14.6); eye = (d < 3.9) & (d > 1.7)
    band = (np.abs(u) < 2.5) & (np.abs(v + 9.8) < .9) | (np.abs(u) < 2.9) & (np.abs(v - 3.6) < .8)
    on = stem | ball | end | eye | band
    light = np.where(ball, .62 - (u * -.075 + (v - 10.5) * .06), .5 - u * -.16)
    light = np.where(eye, .5 + (u - v - 14) * .04, light)
    from lanterns import mix
    rgb = mix([(20, 18, 24), (46, 42, 50), (86, 80, 86), (142, 134, 132), (206, 198, 184)], np.clip(light, 0, 1))
    n = kit.noise(np.stack([x.ravel(), y.ravel(), np.zeros(x.size)], 1), .42, 9).reshape(x.shape)
    rust = n > .60; rgb[rust] = rgb[rust] * .55 + (74, 36, 16)
    rgb[band] = rgb[band] * .3 + np.array((176, 128, 62)) * .75
    worn = ball & (np.hypot(u - 2.2, v - 8.4) < 1.5); rgb[worn] = (232, 214, 168)
    a = np.where(on, 255, 0)
    rgb[~on] = (60, 52, 56)           # what the shrinking mixes in at the edge
    small = Image.fromarray(np.dstack([np.clip(rgb, 0, 255), a]).astype(np.uint8), 'RGBA').split()
    small = Image.merge('RGBA', [c.resize((32, 32), Image.BOX) for c in small])
    rgb, on, line = outline(small)
    rgb[line] = (12, 9, 14)
    save_icon('bell_tongue', np.clip(rgb + r.normal(0, 4, (32, 32, 1)), 0, 255), on, line)


if __name__ == '__main__':
    wing = textures()
    put('trophy_moth', moth(), display=SLOT)
    put('trophy_bell', bell(), display=SLOT)
    put('trophy_sun', crown(), display=SLOT)
    put('lure_bowl', bowl(False))
    put('lure_bowl_lit', bowl(True))
    icons(wing)
