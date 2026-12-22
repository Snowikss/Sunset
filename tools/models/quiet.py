"""The quiet place beyond the Wall. SPOILERS: play first. Run: python3 tools/models/quiet.py (needs numpy and Pillow)."""
import json, math, os, sys
import numpy as np
from PIL import Image
from core import el
from folk import RES, speck
from kit import Model, noise, ramp

T = 'fadedworld:block/'
DATA = os.path.join(RES, '..', '..', 'data')
Z3 = lambda n: np.zeros((n, 3))


# ==== the one who tends the blooms ================================================================================
def robe(px):
    """Dusk-blue cloth that frays and thins toward the ground."""
    n = noise(px.p * (1.5, .13, 1.5), 1, 11 + px.seed)
    rgb = ramp(n, (30, 34, 50), (58, 66, 92), (92, 102, 132)) + speck(px, 12, 8)
    down = np.clip((px.p[:, 1] - 10) / 14, 0, 1)
    rgb *= (1 - .35 * down)[:, None]
    a = 255 - down * 45
    if px.part.endswith('_tip'): a[px.fv > .66 + .34 * noise(px.p * (2, 0, 2), 1, 13 + px.seed)] = 0
    return rgb, a


def veil(px):
    """Thin pale cloth: something may be under it, and may be not."""
    n = noise(px.p * (1.8, .16, 1.8), 1, 21 + px.seed)
    rgb = ramp(n, (122, 134, 166), (170, 182, 208), (212, 220, 236)) + speck(px, 22, 7)
    a = np.full(len(px.p), 236.)
    if px.part.endswith('_tip'):
        a -= px.fv * 70
        a[px.fv > .7 + .3 * noise(px.p * (2.2, 0, 2.2), 1, 23 + px.seed)] = 0
    glow = Z3(len(px.p))
    if px.part == 'front':       # one closed eye, sewn with a light thread
        x, y = px.local[:, 0], px.local[:, 1]
        lid = np.abs(y - (4.4 - .16 * x ** 2)) < .3
        lash = (np.abs(np.abs(x) - 1.25) < .26) & (y > 4.2) & (y < 5.4) | (np.abs(x) < .26) & (y > 4.4) & (y < 6)
        m = (lid & (np.abs(x) < 2.1)) | lash
        rgb[m] = (62, 78, 122)
        glow[m] = (58, 84, 140)
    return rgb, a, glow


def dark(px):
    n = noise(px.p, .5, 31)
    return ramp(n, (9, 11, 19), (20, 24, 38)) + speck(px, 32, 5), np.full(len(px.p), 255.)


def hand(px):
    n = noise(px.p, .9, 33)
    return ramp(n, (30, 36, 54), (58, 68, 92)) + speck(px, 34, 6), np.full(len(px.p), 255.)


def petal(px):
    n = noise(px.p, 1.2, 41)
    rgb = ramp(n, (166, 192, 236), (216, 230, 250), (244, 248, 255))
    return rgb, None, rgb * .62


def stalk(px): return ramp(noise(px.p, 1, 42), (48, 70, 84), (84, 112, 120)), None


def stillkin():
    m = Model('stillkin', (128, 64))
    r = m.root
    body = r.part('body', (0, 10, 0))
    body.box(-2.5, 0, -1.75, 5, 13, 3.5, dark)
    for i in range(9):
        t = i / 9 * 2 * math.pi
        c = body.part(f'robe{i}', (math.sin(t) * 2.6, -1, -math.cos(t) * 1.9), (0, -math.degrees(t), 0))
        k = c.part(f'robe{i}_a', (0, 0, 0), (-9, 0, 0)).box(-1.5, 0, 0, 3, 8, 0, robe)
        k.part(f'robe{i}_tip', (0, 8, 0), (4, 0, 0)).box(-1.5, 0, 0, 3, 7, 0, robe)
    chest = body.part('chest', (0, 0, 0), (9, 0, 0))
    chest.box(-2.75, -12, -1.75, 5.5, 12.5, 3.5, robe).box(-3.75, -12.5, -1.5, 7.5, 2, 3, robe)
    neck = chest.part('neck', (0, -12.5, 0), (14, 0, 0))
    neck.box(-.75, -2.5, -.75, 1.5, 3, 1.5, dark)
    head = neck.part('head', (0, -2, 0), (-8, 0, 0))
    head.box(-2, -5.5, -2.25, 4, 5.5, 4.5, dark).box(-2.25, -6, -2.5, 4.5, 2, 5, veil)
    head.part('front', (0, -5.75, -2.6), (-4, 0, 0)).box(-2.25, 0, 0, 4.5, 8, 0, veil).part('front_tip', (0, 8, 0), (3, 0, 0)).box(-2.25, 0, 0, 4.5, 5, 0, veil)
    for i, (x, z, a, w, l) in enumerate(((-2.35, -1.2, 90, 2.6, 8), (-2.35, 1.3, 90, 2.6, 10), (-1.1, 2.6, 180, 2.4, 12), (1.1, 2.6, 180, 2.4, 13), (2.35, 1.3, -90, 2.6, 10), (2.35, -1.2, -90, 2.6, 8))):
        c = head.part(f'veil{i}', (x, -5.75, z), (0, a, 0))
        k = c.part(f'veil{i}_a', (0, 0, 0), (-5, 0, 0)).box(-w / 2, 0, 0, w, l, 0, veil)
        k.part(f'veil{i}_tip', (0, l, 0), (3, 0, 0)).box(-w / 2, 0, 0, w, l * .7, 0, veil)
    for s, n in ((-1, 'r'), (1, 'l')):
        a = chest.part(f'arm_{n}', (3.6 * s, -11.5, 0), (-28, 0, 0))
        a.box(-1, 0, -1, 2, 8, 2, robe)
        f = a.part(f'fore_{n}', (0, 7.5, 0), (-62, 0, 22 * s))
        f.box(-.75, 0, -.75, 1.5, 7, 1.5, hand).box(-1.25, 0, -1.25, 2.5, 3.5, 2.5, robe)
        f.part(f'sleeve_{n}', (0, 3, 1.2), (52, 0, 0)).box(-1.25, 0, 0, 2.5, 6, 0, robe)
        for i, x in enumerate((-.6, 0, .6)): f.part(f'finger_{n}{i}', (x, 7, 0), (-8, 0, -8 * x)).box(-.25, 0, -.25, .5, 3, .5, hand)
    b = chest.part('bloom', (0, -5.5, -9), (6, 0, 0))
    b.box(-.25, -1, -.25, .5, 6, .5, stalk).box(-.75, -2, -.75, 1.5, 1.5, 1.5, petal)
    for i in range(5): b.part(f'petal{i}', (0, -1, 0), (0, i * 72, 0)).part(f'petal{i}_a', (0, 0, -.6), (-34, 0, 0)).box(-.75, -.25, -2.25, 1.5, .5, 2.25, petal)
    m.build()


# ==== blocks ======================================================================================================
def grid(n=16):
    y, x = np.mgrid[0:n, 0:n]
    return x, y, np.stack([x.ravel(), y.ravel(), np.zeros(n * n)], 1).astype(float)


def save(rgb, a, name, folder='block'):
    img = np.concatenate([np.clip(rgb, 0, 255), a[..., None]], 2).astype(np.uint8)
    Image.fromarray(img).save(os.path.join(RES, 'textures', folder, name + '.png'))


def flat(name, stops, seed, scale=.5, jitter=10, n=16):
    x, y, p = grid(n)
    rgb = ramp(noise(p, scale, seed), *stops).reshape(n, n, 3) + (np.random.default_rng(seed).random((n, n)) - .5)[..., None] * jitter
    save(rgb, np.full((n, n), 255.), name)


def bark():
    x, y, p = grid()
    n = noise(p * (1.1, .16, 1), 1, 71) * .75 + noise(p, .9, 72) * .25
    rgb = ramp(n, (19, 22, 35), (39, 45, 66), (66, 76, 103)).reshape(16, 16, 3) + (np.random.default_rng(7).random((16, 16)) - .5)[..., None] * 7
    full = np.full((16, 16), 255.)
    save(rgb, full, 'silent_wood')
    r = np.hypot(x - 7.5, y - 7.5)
    save(ramp((np.sin(r * 2.1) * .5 + .5).ravel(), (20, 23, 36), (52, 60, 82)).reshape(16, 16, 3) * np.where(r > 7, .6, 1)[..., None], full, 'silent_wood_top')
    # a closed eye stands upright, like a scar
    shut = rgb.copy()
    dx = np.abs(x - 7 - np.round(np.sin(y / 15 * math.pi) * 1.2))
    slit = (dx < 1) & (y > 2) & (y < 13)
    shut[(dx < 2) & (y > 1) & (y < 14)] *= .55
    shut[slit] = (104, 120, 158)
    shut[(dx == 2) & (y % 3 == 1) & (y > 2) & (y < 13)] = (66, 78, 108)
    save(shut, full, 'silent_wood_shut')
    lids = rgb.copy()
    w = 4.6 * np.sin(np.clip((y - 1) / 13, 0, 1) * math.pi)
    d = np.abs(x - 7.5)
    lids[d < w + 1] *= .5
    lids[d < w] = (150, 172, 214)
    save(lids, full, 'silent_wood_open')
    eye, a = np.zeros((16, 16, 3)), np.zeros((16, 16))
    m = d < w
    eye[m] = (156, 184, 232)
    iris = np.hypot(d, y - 7.5) < 3.1
    eye[iris & m] = (214, 232, 255)
    eye[(d < 1) & (np.abs(y - 7.5) < 2.6) & m] = (10, 12, 24)
    a[m] = 255
    save(eye, a, 'silent_eye')
    mouth = rgb.copy()
    e = ((x - 7.5) / 5.2) ** 2 + ((y - 8) / 6.8) ** 2
    mouth[e < 1.35] *= .5
    mouth[e < 1] = (3, 4, 9)
    mouth[(e >= 1) & (e < 1.2) & ((x + y) % 3 > 0)] = (84, 98, 132)
    save(mouth, full, 'quiet_hollow')


def crown():
    x, y, p = grid()
    n = noise(p, .55, 81)
    rgb = ramp(n, (66, 74, 98), (112, 122, 150), (166, 176, 202)).reshape(16, 16, 3) + (np.random.default_rng(8).random((16, 16)) - .5)[..., None] * 26
    a = np.where(np.random.default_rng(9).random((16, 16)) + n.reshape(16, 16) * .5 < .36, 0, 255.)
    save(rgb, a, 'silent_crown')
    # threads: one pixel of 32 wide, no two alike; the last block lets them end at different heights
    n, rnd = 32, np.random.default_rng(12)
    for name in ('silent_veil', 'silent_veil_end'):
        rgb, a = np.zeros((n, n, 3)), np.zeros((n, n))
        for i, c in enumerate((3, 8, 11, 17, 20, 26, 29)):
            end = n if name == 'silent_veil' else (14, 27, 9, 31, 19, 24, 12)[i]
            for yy in range(end):
                xx = c + round(math.sin((yy / n + i * .37) * 2 * math.pi) * (.9 if i % 2 else .5))     # joins the next block
                tone = (.62, 1, .74, .9, .66, .95, .7)[i]
                rgb[yy, xx] = np.array((134, 148, 184)) * tone
                a[yy, xx] = 255
            if end < n: rgb[end - 1, xx] = (214, 226, 248)       # a pale drop at the tip
        save(rgb, a, name)


def lit(e, by=12):
    """The element glows by itself."""
    e['forge_data'] = {'block_light': by, 'sky_light': by, 'ambient_occlusion': False}
    e['shade'] = False
    return e


def model(name, tex, elements, item=True):
    for e in elements:
        for f in e['faces'].values():       # parts outside the block still need some texture
            for a, b in ((0, 2), (1, 3)):
                if abs(f['uv'][a] - f['uv'][b]) < .01: f['uv'][a], f['uv'][b] = (15, 16) if f['uv'][a] > 8 else (0, 1)
    json.dump({'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'particle': next(iter(tex.values())), **tex}, 'elements': elements},
              open(os.path.join(RES, 'models', 'block', name + '.json'), 'w'), separators=(',', ':'))
    if item: put('models/item/' + name + '.json', {'parent': T + name})


def put(path, o, root=RES):
    path = os.path.join(root, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(o, open(path, 'w'), indent=1, ensure_ascii=False)


FULL = lambda t, **k: el([0, 0, 0], [16, 16, 16], t, **k)


def bloom(stage):
    o = [el([7.6, 0, 7.6], [8.4, [3, 7, 8][stage], 8.4], '#stem'), el([5, 0, 7], [7.6, .6, 9], '#stem'), el([8.4, 0, 6.2], [11.2, .6, 8], '#stem'), el([7, 0, 8.4], [8.6, .6, 11.4], '#stem')]
    if stage == 1: o += [el([7, 6.5, 7], [9, 9.5, 9], '#petal'), el([7.3, 9.5, 7.3], [8.7, 10.4, 8.7], '#petal'), el([6.7, 6, 6.7], [9.3, 7.2, 9.3], '#stem')]
    if stage == 2:
        o += [lit(el([6.9, 8, 6.9], [9.1, 9, 9.1], '#heart'), 15)]
        for f, t, ax, a in (([6.7, 8, 2.8], [9.3, 8.7, 7], 'x', 22.5), ([6.7, 8, 9], [9.3, 8.7, 13.2], 'x', -22.5), ([2.8, 8, 6.7], [7, 8.7, 9.3], 'z', -22.5), ([9, 8, 6.7], [13.2, 8.7, 9.3], 'z', 22.5)):
            o.append(lit(el(f, t, '#petal', (ax, a, [8, 8.2, 8]))))
        for x0, z0 in ((5, 5), (9, 5), (5, 9), (9, 9)): o.append(lit(el([x0 - .4, 8.1, z0 - .4], [x0 + 2.4, 8.7, z0 + 2.4], '#petal'), 9))
    return o


def fruit(i):
    """A heavy drop on a stalk; what is inside shows through."""
    o = [el([7.5, 13, 7.5], [8.5, 16, 8.5], '#stem'), el([6.5, 12.3, 6.5], [9.5, 13.3, 9.5], '#stem')]
    w = [(12.5, 1.6), (11, 2.4), (9, 3.1), (6, 3.4), (4, 2.7), (3, 1.7)] if i != 1 else [(12.5, 1.4), (11, 1.9), (8, 2.4), (5, 2.6), (3, 2), (1.8, 1.2)]
    if i == 2: w = [(12.5, 2), (11, 3), (9, 3.8), (6.6, 3.8), (5, 2.8), (4, 1.4)]
    for (y1, r), (y0, _) in zip(w, w[1:]): o.append(lit(el([8 - r, y0, 8 - r], [8 + r, y1, 8 + r], '#skin'), 8))
    return o + [lit(el([7, w[-1][0] - 1, 7], [9, w[-1][0], 9], '#core'), 15), *[lit(el([8 - s, 6.2, z], [8 + s, 8.6, z + .3], '#core'), 15) for s, z in ((.9, 8 - w[3][1] - .15), (.9, 8 + w[3][1] - .15))]]


def sprout():
    o = [el([7.5, 0, 7.5], [8.5, 7, 8.5], '#stem', ('z', -22.5, [8, 0, 8])), el([9.8, 6, 7.5], [10.8, 11, 8.5], '#stem'), el([7, 10.5, 7.5], [10.8, 11.5, 8.5], '#stem'),
         lit(el([6.4, 6.6, 7.1], [8.2, 9.8, 8.9], '#petal'), 13), el([6.6, 9.6, 7.3], [8, 10.6, 8.7], '#stem')]
    for y, a in ((3.5, 45), (7.5, -45)): o.append(el([8.5, y, 7], [13, y + .5, 9.5], '#leaf', ('y', a, [9, y, 8])))
    return o + [el([5, 0, 6.6], [7.5, .7, 9], '#stem'), el([8.5, 0, 8], [10.8, .7, 10], '#stem')]


def item_petal():
    n = 32
    x, y, p = grid(n)
    u, v = (x - 15.5 + (y - 15.5)) / 1.414, (y - 15.5 - (x - 15.5)) / 1.414
    w = 8.2 * np.sqrt(np.clip(1 - (v / 14) ** 2, 0, 1)) * (.62 + .38 * np.clip(-v / 14 + .3, 0, 1))
    m = np.abs(u) < w
    t = np.clip(noise(p, .16, 91).reshape(n, n) * .5 + (-v / 28 + .35), 0, 1)
    rgb = ramp(t.ravel(), (74, 96, 158), (150, 180, 232), (232, 242, 255)).reshape(n, n, 3)
    rgb[np.abs(u - .06 * v) < .6] = (246, 250, 255)
    rgb[(np.abs(u) > w - 1.4) & m] *= .72
    save(rgb, np.where(m, 255., 0), 'hush_petal', 'item')
    put('models/item/hush_petal.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/hush_petal'}})


NAMES = {'block.fadedworld.silent_wood': ('Молчащее дерево', 'Silent Wood'), 'block.fadedworld.silent_crown': ('Молчащая крона', 'Silent Crown'), 'block.fadedworld.silent_veil': ('Бледные нити', 'Pale Threads'),
         'block.fadedworld.hush_bloom': ('Тихоцвет', 'Hush Bloom'), 'block.fadedworld.quiet_fruit': ('Тихий плод', 'Quiet Fruit'), 'block.fadedworld.quiet_hollow': ('Дупло', 'Hollow'),
         'block.fadedworld.quiet_sprout': ('Тихий росток', 'Quiet Sprout'), 'item.fadedworld.hush_petal': ('Лепесток тихоцвета', 'Hush Petal'), 'entity.fadedworld.stillkin': ('Тихий', 'Stillkin')}


def blocks():
    bark(); crown(); item_petal()
    flat('quiet_stem', ((36, 52, 66), (62, 88, 100), (92, 122, 130)), 101)
    flat('quiet_petal', ((150, 178, 228), (204, 222, 250), (240, 246, 255)), 102)
    flat('quiet_heart', ((224, 238, 255), (255, 255, 255)), 103)
    for i, c in enumerate((((44, 62, 122), (84, 118, 186), (142, 178, 232)), ((70, 42, 104), (116, 76, 158), (172, 132, 210)), ((26, 78, 92), (54, 126, 138), (114, 186, 190)))): flat(f'quiet_fruit_{i}', c, 104 + i, .4)
    W = {'side': T + 'silent_wood', 'end': T + 'silent_wood_top'}
    ends, sides = {'faces': 'up down'}, {'faces': 'north south east west'}
    cube = [FULL('#side', **sides), FULL('#end', **ends)]
    model('silent_wood', W, cube)
    model('silent_wood_shut', {**W, 'side': T + 'silent_wood_shut'}, cube, False)
    e = .02
    model('silent_wood_open', {**W, 'side': T + 'silent_wood_open', 'eye': T + 'silent_eye'},
          cube + [lit(el([0, 0, -e], [16, 16, 16 + e], '#eye', faces='north south'), 15), lit(el([-e, 0, 0], [16 + e, 16, 16], '#eye', faces='west east'), 15)], False)
    put('blockstates/silent_wood.json', {'variants': {f'eye={i}': {'model': T + 'silent_wood' + s} for i, s in enumerate(('', '_shut', '_open'))}})
    put('models/block/silent_crown.json', {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:cutout_mipped', 'textures': {'all': T + 'silent_crown'}})
    put('models/item/silent_crown.json', {'parent': T + 'silent_crown'})
    put('blockstates/silent_crown.json', {'variants': {'': {'model': T + 'silent_crown'}}})
    put('models/block/silent_veil.json', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': T + 'silent_veil'}})
    put('models/item/silent_veil.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': T + 'silent_veil'}})
    put('models/block/silent_veil_end.json', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': T + 'silent_veil_end'}})
    # a woody stalk, a little crooked, thicker at the branch
    model('silent_veil_stalk', {'stem': T + 'quiet_stem'}, [el([7, 10, 7], [9, 16, 9], '#stem'), el([7.4, 5, 7.2], [9, 10.5, 8.8], '#stem'), el([7.5, 0, 7.5], [8.5, 5.5, 8.5], '#stem'),
          el([8.6, 6, 7.6], [11.5, 6.6, 8.4], '#stem', ('z', 22.5, [8.6, 6, 8])), el([4.8, 11, 7.5], [7.4, 11.7, 8.3], '#stem', ('z', -22.5, [7.4, 11, 8]))], False)
    put('blockstates/silent_veil.json', {'variants': {f'part={i}': {'model': T + 'silent_veil' + s} for i, s in enumerate(('', '_end', '_stalk'))}})
    B = {'stem': T + 'quiet_stem', 'petal': T + 'quiet_petal', 'heart': T + 'quiet_heart'}
    for i in range(3): model(f'hush_bloom_{i}', B, bloom(i), False)
    put('blockstates/hush_bloom.json', {'variants': {f'stage={i}': [{'model': T + f'hush_bloom_{i}', 'y': y} for y in (0, 90, 180, 270)] for i in range(3)}})
    for i in range(3): model(f'quiet_fruit_{i}', {'skin': T + f'quiet_fruit_{i}', 'stem': T + 'quiet_stem', 'core': T + 'quiet_heart'}, fruit(i), False)
    put('blockstates/quiet_fruit.json', {'variants': {f'kind={i}': {'model': T + f'quiet_fruit_{i}'} for i in range(3)}})
    model('quiet_hollow', {**W, 'mouth': T + 'quiet_hollow'}, [FULL('#side', faces='south east west'), FULL('#end', **ends), FULL('#mouth', faces='north'),
          el([1.6, 3, -1], [3.2, 13, 0], '#side'), el([12.8, 3, -1], [14.4, 13, 0], '#side'), el([3, .6, -1.2], [13, 2.2, 0], '#side'), el([3.6, 13.6, -1], [12.4, 15, 0], '#side')], False)
    put('blockstates/quiet_hollow.json', {'variants': {f'facing={f}': {'model': T + 'quiet_hollow', 'y': y} for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    model('quiet_sprout', {'stem': T + 'silent_wood', 'leaf': T + 'silent_crown', 'petal': T + 'quiet_petal'}, sprout())
    put('blockstates/quiet_sprout.json', {'variants': {'': {'model': T + 'quiet_sprout'}}})
    loot = json.load(open(os.path.join(DATA, 'fadedworld/loot_tables/blocks/light_warden.json')))
    for n in ('silent_wood', 'silent_crown', 'silent_veil', 'quiet_sprout'):
        loot['pools'][0]['entries'][0]['name'] = 'fadedworld:' + n
        put(f'fadedworld/loot_tables/blocks/{n}.json', loot, DATA)
    put('fadedworld/loot_tables/blocks/hush_bloom.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'fadedworld:hush_petal'}],
        'conditions': [{'condition': 'minecraft:block_state_property', 'block': 'fadedworld:hush_bloom', 'properties': {'stage': '2'}}]}]}, DATA)
    put('fadedworld/recipes/quiet_sprout.json', {'type': 'minecraft:crafting_shaped', 'pattern': [' P ', 'PSP', ' P '],
        'key': {'P': {'item': 'fadedworld:hush_petal'}, 'S': {'item': 'fadedworld:dark_shard'}}, 'result': {'item': 'fadedworld:quiet_sprout', 'count': 1}}, DATA)
    axe = os.path.join(DATA, 'minecraft/tags/blocks/mineable/axe.json')
    d = json.load(open(axe))
    if 'fadedworld:silent_wood' not in d['values']: d['values'].append('fadedworld:silent_wood')
    json.dump(d, open(axe, 'w'), indent=2)
    for i, lang in enumerate(('ru_ru', 'en_us')):
        f = os.path.join(RES, 'lang', lang + '.json')
        d = json.load(open(f))
        d.update({k: v[i] for k, v in NAMES.items()})
        json.dump(d, open(f, 'w'), ensure_ascii=False, indent=2)
        open(f, 'a').write('\n')


if __name__ == '__main__':
    for f in (stillkin, blocks):
        if not sys.argv[1:] or f.__name__ in sys.argv[1:]: f()
