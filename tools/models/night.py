"""What the Darkness gives: icons of her materials and of her favours, the blocks that work only beyond the Wall.
SPOILERS: play first. Run: python3 tools/models/night.py [sheet.png]"""
import json, os, sys
import numpy as np
from PIL import Image
import essences
from essences import ball, bake, box, crystal, cut, dots, length, mix, ring, rod, smin, stars, turn
from core import el
from kit import noise, ramp

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld')
SILVER, SILVER_D, INK = (186, 194, 216), (92, 98, 124), (12, 13, 24)
STARS = ((-4, 3, 1), (3.4, 5.4, .8), (1, -1.6, 1.2), (-2.4, -6.4, .8), (5, -4.6, .9), (-6.4, -2, .6))


# ==== her materials ===============================================================================================
def midnight():
    """A piece of an hour: black glass with a sky in it, held by a thin silver claw."""
    def loc(p): return turn(p, 2, -10)
    def scene(p):
        q = loc(p)
        return [np.minimum(crystal(q, (0, -10, 0), (0, 13.4, 0), 6.6, 6, .3, .5), crystal(q, (5.4, -10.4, 2), (9.6, 1.6, 2), 2.9, 5, .2, .5)),
                np.minimum.reduce([rod(q, (x, -12.8, 5), (x * 1.35, -4.4, 7), 1.2, .7) for x in (-5.4, 0, 5.4)] + [ring(q * [1, 1, .8], 7, 1.2, 1, -11.8)])]
    def paint(k, p, n):
        if k == 1: return mix(SILVER_D, SILVER, .5 + .5 * n[..., 1]), 0, .9
        y = p[..., 1]
        c = mix((60, 78, 132), (13, 15, 34), (y + 11) / 13)
        c = mix(c, (120, 140, 196), np.clip(1 - n[..., 2], 0, 1) ** 2 * .7)
        s = stars(p, STARS + ((-1, 9, .7),), 1.25)
        return mix(c, (238, 244, 255), s * 1.8), .5, .35
    bake('midnight', scene, paint, (8, 8, 18))


def hush_silk():
    """A skein of something woven out of quiet. One end always floats."""
    def loc(p): return turn(p, 2, 24)
    def scene(p):
        q = loc(p)
        roll = np.maximum(length(q[..., 1] * 1.15, q[..., 2]) - 6.6 - .5 * np.sin(q[..., 0] * 2.1) * .6, np.abs(q[..., 0]) - 8.6) * .8
        wave = 1.6 * np.sin(q[..., 0] * .42 + 1)
        tail = np.maximum(np.maximum(np.abs(q[..., 1] + 8.4 + wave) - .8, np.abs(q[..., 2] - 3) - 3.4), np.abs(q[..., 0] - 5.6) - 7.4) * .7
        return [roll, tail, np.maximum(length(q[..., 1] * 1.1, q[..., 2]) - 7.4, np.abs(q[..., 0]) - 1.5) * .8]
    def paint(k, p, n):
        q = loc(p)
        if k == 2: return mix(SILVER_D, SILVER, .5 + .5 * n[..., 1]), 0, .7
        c = mix((38, 44, 76), (128, 142, 188), .5 + .5 * np.sin(q[..., 0] * 2.1) * .6 + n[..., 1] * .3)
        s = stars(q, ((-6, 2, 1), (5, 3, .9), (-4.6, -3, .8), (6, -2, .8), (9, -8.4, .9)), 1.2)
        return mix(c, (240, 246, 255), s * 1.6), .2 + .5 * np.clip(s, 0, 1), .5
    bake('hush_silk', scene, paint, (16, 17, 32))


# ==== her favours =================================================================================================
def disc(p): return cut(p, 13.4, -2, 0, 2) - .4
def rim(p): return ring(p, 13.2, 1.3, 2, 0)
def plate(k, p, n):
    if k == 1: return mix(SILVER_D, SILVER, .5 + .5 * n[..., 1]), 0, .8
    return mix((30, 34, 60), (16, 17, 32), length(p[..., 0], p[..., 1]) / 13), .3, .2


def unseen():
    """A closed eye."""
    def scene(p):
        lid = np.maximum(np.abs(length(p[..., 0], p[..., 1] - 6.2) - 10) - 1.1, np.maximum(p[..., 1] - 1.4, np.abs(p[..., 2] - 1) - 1.4)) * .8
        lash = np.minimum.reduce([rod(p, (np.sin(a) * 10, 6.2 - np.cos(a) * 10, 1), (np.sin(a) * 14.4, 6.2 - np.cos(a) * 14.4, 1), .9, .5) for a in (-.75, -.38, 0, .38, .75)])
        return [disc(p), rim(p), np.minimum(lid, lash)]
    bake('unseen', scene, lambda k, p, n: (mix((150, 164, 206), (232, 238, 255), n[..., 1]), .4, .8) if k == 2 else plate(k, p, n), (8, 8, 16))


def untwisted():
    """A blade that is straight, and the crooked shadow it does not have any more."""
    def scene(p):
        q = turn(p, 2, -38)
        blade = np.maximum(box(q, (0, 2.4, 1.6), (1.7, 7, .8), .4), (np.abs(q[..., 0]) + q[..., 1] - 9.4) * .7)
        hilt = np.minimum(box(q, (0, -5, 1.6), (4, .9, 1), .4), rod(q, (0, -5, 1.6), (0, -9, 1.6), 1.1))
        drop = np.minimum.reduce([ball(p, c, r) for c, r in (((-7, 4, 1), 1.5), ((-8.4, -1.6, 1), 1.1), ((7.6, -4.6, 1), 1.3), ((4, -8.6, 1), 1))])
        return [disc(p), rim(p), blade, hilt, drop]
    def paint(k, p, n):
        if k == 2: return mix((160, 172, 208), (240, 244, 255), .5 + n[..., 0] * .5), .35, 1
        if k == 3: return SILVER_D, 0, .6
        if k == 4: return (132, 70, 190), .5, .6
        return plate(k, p, n)
    bake('untwisted', scene, paint, (8, 8, 16))


def her_eyes():
    """An open eye with a covered sun for a pupil."""
    def scene(p):
        half = lambda s: length(p[..., 0], p[..., 1] - 6.4 * s) - 11.2
        eye = np.maximum(np.maximum(half(1), half(-1)), np.abs(p[..., 2] - 1) - 1.2) * .8
        return [disc(p), rim(p), eye, ring(p, 3.2, .8, 2, 2.6)]
    def paint(k, p, n):
        d = length(p[..., 0], p[..., 1])
        if k == 2: return mix((14, 15, 28), (142, 156, 200), (d - 3) / 3), .4, .6
        if k == 3: return (236, 242, 255), .8, .4
        return plate(k, p, n)
    bake('her_eyes', scene, paint, (8, 8, 16))


# ==== blocks ======================================================================================================
def grid(n=32):
    y, x = np.mgrid[0:n, 0:n]
    return x, y, np.stack([x.ravel() / 2, y.ravel() / 2, np.zeros(n * n)], 1)


def save(name, rgb, a=None):
    n = rgb.shape[0]
    a = np.full(rgb.shape[:2], 255.) if a is None else a
    Image.fromarray(np.concatenate([np.clip(rgb, 0, 255), a[..., None]], 2).astype(np.uint8)).save(os.path.join(ASSETS, 'textures', 'block', name + '.png'))


def sky(seed, count, base=((9, 10, 22), (20, 24, 50), (44, 54, 98))):
    x, y, p = grid()
    rgb = ramp(noise(p, .3, seed) * .7 + noise(p, .9, seed + 1) * .3, *base).reshape(32, 32, 3)
    r = np.random.default_rng(seed)
    for i in range(count):
        a, b = r.integers(1, 31, 2)
        rgb[b, a] = (236, 242, 255) if i % 3 == 0 else (120, 136, 186)
        if i % 5 == 0:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): rgb[b + dy, a + dx] = np.maximum(rgb[b + dy, a + dx], (92, 106, 152))
    return rgb


def textures():
    x, y, p = grid()
    r = np.random.default_rng(3).random((32, 32, 1)) * 8
    stone = ramp(noise(p, .5, 811) * .6 + noise(p, 1.3, 812) * .4, (28, 29, 40), (52, 54, 72), (80, 84, 106)).reshape(32, 32, 3) + r
    seam = ((y % 16 < 1) | ((x + (y // 16) * 8) % 16 < 1))
    stone[seam] *= .5
    save('night_stone', stone)
    metal = ramp(noise(p * (1, 3, 1), .8, 821), (66, 70, 92), (120, 128, 154), (184, 192, 214)).reshape(32, 32, 3)
    save('night_silver', metal)
    save('night_deep', sky(831, 16))
    save('night_water', sky(841, 22, ((14, 17, 36), (30, 38, 74), (64, 80, 134))))
    ready = sky(841, 22, ((40, 52, 96), (84, 104, 166), (160, 184, 232)))
    save('night_water_ready', ready)
    # the curtain: heavy folds, stars that thicken toward the hem
    fold = .5 + .5 * np.sin(x / 32 * 2 * np.pi * 4 + .8 * np.sin(y / 32 * 2 * np.pi))
    cloth = ramp((fold * .75 + noise(p * (2, .3, 1), 1, 851).reshape(32, 32) * .25).ravel(), (12, 13, 24), (30, 34, 58), (62, 70, 106)).reshape(32, 32, 3)
    rng = np.random.default_rng(9)
    for i in range(11): cloth[rng.integers(0, 32), rng.integers(0, 32)] = (224, 232, 252) if i % 2 else (118, 132, 178)
    save('night_curtain', cloth)
    hem = cloth.copy(); a = np.full((32, 32), 255.)
    cut_at = 24 + 7 * noise(np.stack([np.arange(32) / 2, np.zeros(32), np.zeros(32)], 1), 1.1, 861)
    a[y > cut_at[None, :]] = 0
    hem[(y > cut_at[None, :] - 2) & (y <= cut_at[None, :])] *= .6
    for i in range(14): hem[rng.integers(8, 26), rng.integers(0, 32)] = (232, 238, 255)
    save('night_curtain_hem', hem, a)


def model(name, tex, elements, **kw):
    t = {k: 'fadedworld:block/' + v for k, v in tex.items()}
    json.dump({'parent': 'minecraft:block/block', **kw, 'textures': t, 'elements': elements}, open(os.path.join(ASSETS, 'models', 'block', name + '.json'), 'w'), separators=(',', ':'))


def item(name, parent=None):
    json.dump({'parent': 'fadedworld:block/' + parent} if parent else {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/' + name}},
              open(os.path.join(ASSETS, 'models', 'item', name + '.json'), 'w'), indent=1)


def states(name, variants):
    json.dump({'variants': variants}, open(os.path.join(ASSETS, 'blockstates', name + '.json'), 'w'), indent=1)


def models():
    turned = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    # the niche: a narrow arch of stone with a night behind it; it opens to the north
    nook = [el([1, 0, 2], [15, 2, 15], '#stone'), el([2, 2, 4], [4, 12, 14], '#stone'), el([12, 2, 4], [14, 12, 14], '#stone'), el([2, 2, 13], [14, 14, 15], '#stone'),
            el([2, 12, 4], [14, 14, 13], '#stone'), el([3.5, 14, 5], [12.5, 15.5, 14], '#stone'), el([4, 2, 12.4], [12, 12, 13], '#deep', faces='north'),
            el([4, 6.6, 6], [12, 7.2, 13], '#silver'), el([4, 2, 5], [12, 2.3, 13], '#deep', faces='up'),
            el([4, 10.5, 4.4], [5.5, 12, 6], '#stone'), el([10.5, 10.5, 4.4], [12, 12, 6], '#stone'),
            el([1.6, 2, 3.4], [2.6, 12.6, 4.4], '#silver'), el([13.4, 2, 3.4], [14.4, 12.6, 4.4], '#silver'), el([1.6, 12.6, 3.4], [14.4, 13.6, 4.4], '#silver'),
            # a small covered sun over the arch
            el([6.5, 13.2, 2.9], [9.5, 16, 3.9], '#stone'), el([7, 13.7, 2.6], [9, 15.5, 3], '#deep'), el([6.2, 12.9, 3.2], [9.8, 13.3, 4], '#silver'),
            el([5, 7.2, 8], [7, 9.4, 10], '#silver'), el([9.4, 7.2, 9], [10.8, 10, 10.4], '#stone')]
    model('night_nook', {'particle': 'night_stone', 'stone': 'night_stone', 'silver': 'night_silver', 'deep': 'night_deep'}, nook)
    states('night_nook', {f'facing={k}': {'model': 'fadedworld:block/night_nook', **({'y': v} if v else {})} for k, v in turned.items()})
    item('night_nook', 'night_nook')
    # the pool: a round basin; what lies in it cannot be seen
    c = [8, 0, 8]
    pool = lambda r45: [el([3, 0, 1], [13, 5, 3], '#stone', r45), el([3, 0, 13], [13, 5, 15], '#stone', r45), el([1, 0, 3], [3, 5, 13], '#stone', r45), el([13, 0, 3], [15, 5, 13], '#stone', r45)]
    base = pool(None) + [el([2, 0, 2], [4, 4.8, 4], '#stone'), el([12, 0, 2], [14, 4.8, 4], '#stone'), el([2, 0, 12], [4, 4.8, 14], '#stone'), el([12, 0, 12], [14, 4.8, 14], '#stone'),
           el([2.5, 0, 2.5], [13.5, 1, 13.5], '#stone'), el([4.5, 5, 1.4], [11.5, 5.5, 2.4], '#silver'), el([4.5, 5, 13.6], [11.5, 5.5, 14.6], '#silver'),
           el([1.4, 5, 4.5], [2.4, 5.5, 11.5], '#silver'), el([13.6, 5, 4.5], [14.6, 5.5, 11.5], '#silver')]
    for fill, (tex, h) in enumerate((('night_deep', 2.6), ('night_water', 4), ('night_water_ready', 4.4))):
        model(f'night_pool_{fill}', {'particle': 'night_stone', 'stone': 'night_stone', 'silver': 'night_silver', 'water': tex}, base + [el([3, 1, 3], [13, h, 13], '#water', faces='up')])
    states('night_pool', {f'fill={i}': {'model': f'fadedworld:block/night_pool_{i}'} for i in range(3)})
    item('night_pool', 'night_pool_1')
    for n, tex in (('', 'night_curtain'), ('_hem', 'night_curtain_hem')):
        model('night_curtain' + n, {'particle': 'night_curtain', 'cloth': tex, 'silver': 'night_silver'}, [el([0, 0, 7.5], [16, 16, 8.5], '#cloth', faces='north south')], render_type='minecraft:cutout', ambientocclusion=False)
    states('night_curtain', {f'axis={a},hem={str(h).lower()}': {'model': 'fadedworld:block/night_curtain' + ('_hem' if h else ''), **({'y': 90} if a == 'z' else {})} for a in 'xz' for h in (False, True)})
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:block/night_curtain_hem'}}, open(os.path.join(ASSETS, 'models', 'item', 'night_curtain.json'), 'w'), indent=1)
    item('midnight'); item('hush_silk')


THINGS, FAVOURS = (midnight, hush_silk), (unseen, untwisted, her_eyes)

if __name__ == '__main__':
    for f in THINGS: f()
    things, essences.OUT = essences.OUT, os.path.join(ASSETS, 'textures', 'mob_effect')
    os.makedirs(essences.OUT, exist_ok=True)
    for f in FAVOURS: f()
    textures(); models()
    if len(sys.argv) > 1:
        sheet = Image.new('RGBA', (5 * 264 + 8, 264), (26, 22, 32, 255))
        for i, f in enumerate(THINGS + FAVOURS):
            sheet.alpha_composite(Image.open(os.path.join(things if f in THINGS else essences.OUT, f.__name__ + '.png')).convert('RGBA').resize((256, 256), 0), (i * 264 + 8, 4))
        sheet.save(sys.argv[1])
