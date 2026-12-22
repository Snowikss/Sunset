"""Small friendly models. SPOILERS: play first. Run: python3 tools/models/folk.py (needs numpy and Pillow)."""
import json, math, os, random, sys
import numpy as np
from PIL import Image
from kit import Model, noise, grain, ramp

Z3 = lambda n: np.zeros((n, 3))


def speck(px, seed, amt):
    return (grain(px.p, seed) - .5)[:, None] * amt


def clay(px):
    """Baked ash: pale and soft, with thin warm cracks."""
    n = noise(px.p, .35, 3) * .6 + noise(px.p, 1.1, 4) * .4
    rgb = ramp(n, (122, 112, 108), (164, 152, 143), (194, 182, 168)) + speck(px, 5, 12)
    glow = Z3(len(px.p))
    crack = np.abs(noise(px.p, .3, 9) - .5) < .022
    rgb[crack] = (150, 78, 38)
    glow[crack] = (92, 42, 12)
    return rgb, None, glow


def face(px):
    rgb, a, glow = clay(px)
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        glow[:] = 0
        mask = ((x / 3.4) ** 4 + ((y + 3) / 2.5) ** 4) < 1
        rgb[mask] = ramp(noise(px.p[mask], .8, 7), (30, 24, 28), (46, 37, 40))
        for cx in (-1.75, 1.75):
            d = np.hypot((x - cx) / .95, (y + 3) / 1.3)
            eye = d < 1
            rgb[eye] = (120, 62, 20)
            glow[eye] = ramp(1 - d[eye], (150, 74, 22), (186, 112, 44), (190, 130, 60))
            glint = (np.abs(x - cx + .25) < .25) & (np.abs(y + 3.75) < .25)
            glow[glint] = (255, 240, 200)
        cheek = (np.abs(np.abs(x) - 2.75) < .5) & (np.abs(y + 1.25) < .25)
        rgb[cheek] = (196, 96, 66)
    return rgb, a, glow


def cloth(c, seed=0):
    dark, light = [v * .62 for v in c], [min(255, v * 1.18) for v in c]
    def mat(px):
        n = noise(px.p * (1.5, .6, 1.5), 1, 20 + seed)
        rgb = ramp(n, dark, c, light) + speck(px, 21 + seed, 10)
        weave = (np.floor(px.u * 2) + np.floor(px.v * 2)) % 2 == 0
        rgb[weave] *= .93
        return (rgb,)
    return mat


def poncho(px):
    n = noise(px.p * (1.4, .4, 1.4), 1, 31)
    rgb = ramp(n, (70, 60, 58), (98, 84, 76), (120, 104, 90)) + speck(px, 32, 10)
    a = np.full(len(px.p), 255.)
    if px.face in ('north', 'south', 'east', 'west'):
        hem = px.fv > .8
        rgb[hem & (np.floor(px.u * 2) % 3 != 0)] = (182, 142, 88)
        a[(px.fv > .88) & (grain(px.p * (1, 0, 1), 33) > .55)] = 0
    return rgb, a


def plain(*stops, seed=40, glow=None):
    def mat(px):
        rgb = ramp(noise(px.p, .9, seed), *stops) + speck(px, seed + 1, 10)
        return rgb, None, (Z3(len(px.p)) + glow if glow else None)
    return mat


WAX, FLAME = plain((206, 192, 160), (236, 226, 198)), plain((255, 190, 90), (255, 230, 150), glow=(255, 176, 70))
LEAF, STEM = plain((58, 96, 44), (96, 146, 66), seed=42), plain((70, 92, 46), (92, 116, 58), seed=43)
PETAL, STRAW = plain((214, 96, 104), (240, 150, 140), seed=44), plain((150, 112, 58), (196, 156, 88), (214, 178, 112), seed=45)
CRUST, REED = plain((140, 84, 38), (196, 130, 62), (222, 168, 96), seed=46), plain((150, 140, 84), (196, 184, 118), seed=47)
ACORN, EGG = plain((78, 52, 32), (120, 82, 48), seed=48), plain((190, 206, 206), (222, 232, 228), seed=49)
NIGHT, STAR = plain((34, 38, 74), (54, 58, 104), seed=50), plain((255, 236, 160), (255, 248, 210), glow=(255, 226, 140))
SCARVES = [(178, 58, 48), (96, 140, 62), (206, 150, 72), (72, 112, 152), (216, 122, 44), (196, 186, 164), (58, 136, 140), (92, 76, 148)]


def steel(px):
    """Dark hammered plate with worn, warm edges."""
    rgb = ramp(noise(px.p, .8, 60) * .6 + grain(px.p, 61) * .4, (74, 76, 88), (112, 116, 128), (158, 162, 170)) + speck(px, 62, 8)
    rgb[px.edge < .5] = (176, 178, 180)
    return (rgb,)


BRASS = plain((150, 98, 40), (204, 146, 62), (238, 190, 100), seed=63)
POT = plain((132, 70, 46), (172, 98, 64), (196, 122, 84), seed=65)
EMBLEM = plain((120, 62, 20), (150, 80, 28), seed=66, glow=(110, 60, 20))
WOOD = plain((84, 58, 38), (124, 88, 56), seed=67)


def blade(px):
    rgb = ramp(px.fv * .5 + noise(px.p, .7, 69) * .5, (126, 132, 146), (188, 194, 204), (226, 228, 230))
    glow = Z3(len(px.p))
    core = np.abs(px.v - px.h / 2) < .3
    if px.face in ('west', 'east'):
        rgb[core] = (255, 190, 100)
        glow[core] = (214, 122, 44)
    return rgb, None, glow


def gear(body, head, arms):
    """What the brave ones put on: a pot and a ladle at first, real things once there is a forge."""
    h = head.part('pot', (0, -4.5, 0), (0, 0, 5))
    h.box(-4.5, -3, -4, 9, 3, 8, POT).box(-5, -.5, -4.5, 10, 1, 9, POT).box(-2.5, -3.5, -2, 5, .5, 4, POT)
    h = head.part('helm', (0, -4.5, 0))
    h.box(-4.5, -3, -4, 9, 3.5, 8, steel).box(-5, 0, -4.5, 10, .75, 9, BRASS).box(-.5, .5, -4.25, 1, 2, .75, BRASS)
    h.box(-4.75, .5, -2.5, .75, 3.5, 4.5, steel).box(4, .5, -2.5, .75, 3.5, 4.5, steel).box(-3, .5, 3.5, 6, 2.5, .75, steel).box(-.5, -3.75, -4.25, 1, 3, 8.5, BRASS)
    b = body.part('cuirass', (0, -3.5, 0))
    b.box(-3.25, -2.5, -2.75, 6.5, 4.5, 5.5, steel).box(-3.5, 1.5, -3, 7, .75, 6, BRASS).box(-1, -1.5, -3, 2, 2, .5, EMBLEM)
    for n, s in (('r', -1), ('l', 1)):
        arms[n].part(f'plate_{n}', (.75 * s, 0, 0)).box(-1.25, -.75, -1.25, 2.5, 2, 2.5, steel)
    k = arms['r'].part('ladle', (-.75, 4.25, 0))
    k.box(-.25, -.25, -6, .5, .5, 7, WOOD).box(-1, -.75, -8, 2, 1.5, 2, WOOD)
    k = arms['r'].part('hammer', (-.75, 4.25, 0))
    k.box(-.25, -.25, -5, .5, .5, 6, WOOD).box(-1, -1.75, -6.5, 2, 3.5, 2, steel)
    k = arms['r'].part('snack', (-.75, 4.5, -.5))
    k.box(-1.25, -1, -2, 2.5, 1.5, 2.5, CRUST)
    k = arms['r'].part('sword', (-.75, 4.25, 0))
    k.box(-.25, -.5, -1, .5, 1, 2.5, WOOD).box(-.75, -1.75, -1.75, 1.5, 3.5, .75, BRASS).box(-.25, -.75, -8.5, .5, 1.5, 6.75, blade).box(-.25, -.25, -9.25, .5, .5, .75, blade)


def warmling():
    m = Model('warmling', (128, 128))
    r = m.root
    body = r.part('body', (0, 21, 0))
    body.box(-2.5, -6, -2, 5, 6, 4, clay)
    body.box(-3, -6.25, -2.5, 6, 5, 5, poncho)
    head = body.part('head', (0, -6, 0))
    head.box(-4, -6.5, -3.5, 8, 6.5, 7, face).box(-3.5, -7, -3, 7, .5, 6, clay)
    arms = {}
    m.worn = {'pot', 'helm', 'cuirass', 'plate_r', 'plate_l', 'ladle', 'sword', 'hammer', 'snack'} | {f'hat{i}' for i in range(8)}
    for s, n in ((-1, 'r'), (1, 'l')):
        arms[n] = body.part(f'arm_{n}', (3 * s, -5, 0), (0, 0, -10 * s))
        arms[n].box(-1.5 if s < 0 else 0, 0, -.75, 1.5, 4.5, 1.5, clay)
        r.part(f'leg_{n}', (1.25 * s, 21, 0)).box(-1, 0, -1.25, 2, 3, 2.5, clay)
    for i, c in enumerate(SCARVES):
        k = body.part(f'scarf{i}', (0, -6, 0))
        k.box(-3, -.5, -2.75, 6, 1.5, 5.5, cloth(c, i), .15).box(1, .5, 2.75, 1.5, 4, .5, cloth(c, i))
    hat = lambda i, rot=(0, 0, 0): head.part(f'hat{i}', (0, -7, 0), rot)
    h = hat(0)                                                  # a candle to read by
    h.box(-1.5, -.5, -1.5, 3, .5, 3, WAX).box(-1, -3, -1, 2, 2.5, 2, WAX).box(-.5, -4.5, -.5, 1, 1.5, 1, FLAME)
    h = hat(1)                                                  # a sprout in bloom
    h.box(-.5, -4, -.5, 1, 4, 1, STEM).box(-3, -2, -.75, 2.5, .5, 1.5, LEAF).box(.5, -3, -.75, 2.5, .5, 1.5, LEAF)
    h.box(-1.5, -5, -1.5, 3, 1, 3, PETAL).box(-.5, -5.5, -.5, 1, .5, 1, STAR)
    h = hat(2, (-6, 0, 4))                                      # a loaf
    h.box(-3, -2.5, -2, 6, 2.5, 4, CRUST).box(-2.5, -3, -1.5, 5, .5, 3, CRUST)
    h = hat(3)                                                  # pan pipes
    for i, x in enumerate((-2.5, -1.25, 0, 1.25)): h.box(x, -5 + i, -.5, 1, 5 - i, 1, REED)
    h.box(-3, -1.5, -.75, 6, .5, 1.5, cloth((72, 112, 152)))
    h = hat(4)                                                  # an acorn cap
    h.box(-4, -1, -3.5, 8, 2, 7, ACORN, .3).box(-3, -2.5, -2.5, 6, 1.5, 5, ACORN).box(-.5, -4.5, -.5, 1, 2, 1, ACORN)
    h = hat(5)                                                  # a nest
    h.box(-3.5, -1.5, -3, 7, 1.5, 6, STRAW).box(-3.5, -2.5, -3, 7, 1, 1, STRAW).box(-3.5, -2.5, 2, 7, 1, 1, STRAW)
    h.box(-3.5, -2.5, -2, 1, 1, 4, STRAW).box(2.5, -2.5, -2, 1, 1, 4, STRAW).box(-1.5, -2.75, -1, 1.5, 1.25, 1.5, EGG).box(.25, -2.5, -.25, 1.5, 1, 1.5, EGG)
    h = hat(6, (8, 0, 0))                                       # a big leaf against the rain
    h.box(-5, -1, -5, 10, .5, 10, LEAF).box(-.5, -1.5, -6, 1, .5, 12, STEM).box(-.5, -.5, -.5, 1, 1, 1, STEM)
    h = hat(7, (0, 0, 0))                                       # the night sky
    h.box(-4, -1, -4, 8, 1, 8, NIGHT).box(-2.5, -3.5, -2.5, 5, 2.5, 5, NIGHT)
    t = h.part('hat7_tip', (0, -3.5, 0), (-16, 0, 12))
    t.box(-1.5, -3, -1.5, 3, 3, 3, NIGHT).box(-.75, -4.5, -.75, 1.5, 1.5, 1.5, STAR)
    gear(body, head, arms)
    m.build()


def feather(px):
    n = noise(px.p * (1, 1, .5), 1.1, 61)
    rgb = ramp(n, (136, 130, 134), (186, 180, 178), (222, 216, 208)) + speck(px, 62, 14)
    rgb[(np.floor(px.v * 2) % 4 == 0)] *= .88
    glow = Z3(len(px.p))
    if 'tip' in px.part or 'tail' in px.part:
        k = np.clip((px.fu if 'tip' in px.part else px.fv) * 1.0, 0, 1)
        edge = px.edge < .5
        rgb[edge] = (236, 150, 72)
        glow[edge] = (92, 46, 14)
    return rgb, None, glow


def bird_head(px):
    rgb, a, glow = feather(px)
    if px.face in ('west', 'east'):
        x, y = px.local[:, 2], px.local[:, 1]
        eye = (np.abs(x + 1) < .5) & (np.abs(y + 1.25) < .5)
        rgb[eye] = (24, 18, 22)
    return rgb, a, glow


def ash_bird():
    m = Model('ash_bird', (32, 32))
    r = m.root
    b = r.part('body', (0, 21.5, 0))
    b.box(-1.5, -1.5, -2, 3, 3, 4.5, feather)
    h = b.part('head', (0, -1, -1.5))
    h.box(-1.25, -2.5, -1.75, 2.5, 2.5, 2.5, bird_head).box(-.25, -1.25, -2.75, .5, .5, 1, CRUST)
    b.part('tail', (0, -.5, 2.5), (14, 0, 0)).box(-1, 0, 0, 2, .5, 3, feather)
    for s, n in ((-1, 'r'), (1, 'l')):
        w = b.part(f'wing_{n}', (1.5 * s, -1, -.5))
        w.box(-3 if s < 0 else 0, 0, -1, 3, .5, 3, feather)
        w.part(f'wing_{n}_tip', (3 * s, 0, 0)).box(-3 if s < 0 else 0, 0, -.5, 3, .5, 2, feather)
        r.part(f'leg_{n}', (.75 * s, 23, .25)).box(-.25, 0, -.25, .5, 1, .5, CRUST)
    m.build()


# ---- the little house: a block model in three building steps -----------------------------------------------------
RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld')


def tile(name, stops, seed, rows=0, cols=0, edge=.62):
    rnd = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:16, 0:16]
    p = np.stack([xx.ravel(), yy.ravel(), np.zeros(256)], 1)
    img = ramp(noise(p, .45, seed), *stops).reshape(16, 16, 3) + (rnd.random((16, 16)) - .5)[..., None] * 14
    if rows:
        img[yy % rows == rows - 1] *= edge
        if cols: img[((xx + (yy // rows) * (cols // 2)) % cols == 0)] *= edge + .1
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(os.path.join(RES, 'textures', 'block', name + '.png'))


def nest():
    from core import el
    tile('nest_wall', ((132, 112, 94), (164, 142, 116), (184, 162, 134)), 201, 4, 6, .82)
    tile('nest_roof', ((92, 66, 42), (138, 102, 60), (170, 130, 78)), 202, 3, 4)
    tile('nest_wood', ((74, 50, 34), (104, 74, 48)), 203, 0, 0)
    tile('nest_dark', ((26, 20, 26), (38, 30, 36)), 204)
    tile('nest_glow', ((255, 176, 74), (255, 216, 126)), 205)
    T = 'fadedworld:block/'
    tex = {'particle': T + 'nest_roof', 'wall': T + 'nest_wall', 'roof': T + 'nest_roof', 'wood': T + 'nest_wood'}
    base = [el([2, 0, 2], [14, 1, 14], '#wood')]
    posts = [el([x, 1, z], [x + 1.5, 8, z + 1.5], '#wood') for x in (2.5, 12) for z in (2.5, 12)]
    beams = [el([2.5, 8, z], [13.5, 9, z + 1.5], '#wood') for z in (2.5, 12)]
    pile = base + [el([3, 1, 9], [13, 2.5, 10.5], '#wood'), el([3.5, 1, 11], [12, 2.5, 12.5], '#wood'), el([3.3, 2.5, 9.8], [12.6, 4, 11.3], '#wood'),
                   el([4, 1, 3.5], [8, 3.5, 7], '#roof'), el([9.5, 1, 4], [12, 3, 6.5], '#wall')]
    walls = [el([3, 1, 3], [13, 8, 13], '#wall'), el([2.5, 1, 2.5], [4, 8.5, 4], '#wood'), el([12, 1, 2.5], [13.5, 8.5, 4], '#wood'),
             el([2.5, 1, 12], [4, 8.5, 13.5], '#wood'), el([12, 1, 12], [13.5, 8.5, 13.5], '#wood')]
    roof = [el([1, 8, .5], [15, 9.5, 15.5], '#roof'), el([2.5, 9.5, 1], [13.5, 11, 15], '#roof'), el([4, 11, 1.5], [12, 12.5, 14.5], '#roof'),
            el([5.75, 12.5, 2], [10.25, 13.75, 14], '#roof'), el([7.25, 13.75, 1.5], [8.75, 14.5, 14.5], '#wood')]
    # the door looks north; round-ish window beside it, one more on each side, a chimney
    front = [el([4.75, 1, 2.4], [8.25, 6.5, 3.2], '#wood'), el([5.25, 1, 2.2], [7.75, 6, 3.2], '#door'), el([7, 3.2, 1.9], [7.5, 3.7, 2.3], '#roof'),
             el([9.25, 3.5, 2.6], [11.75, 6, 3.2], '#wood'), el([9.65, 3.9, 2.4], [11.35, 5.6, 3.2], '#window'),
             el([2.6, 3.5, 6.5], [3.2, 6.5, 9.5], '#wood'), el([2.4, 4, 7], [3.2, 6, 9], '#window'),
             el([12.8, 3.5, 6.5], [13.4, 6.5, 9.5], '#wood'), el([12.8, 4, 7], [13.6, 6, 9], '#window'),
             el([10.5, 11, 9.5], [12.5, 15.5, 11.5], '#wall'), el([10.25, 15.2, 9.25], [12.75, 16, 11.75], '#wood')]
    for name, el_, extra in (('warm_nest_0', pile, {}), ('warm_nest_1', base + posts + beams + [el([3, 1, 3], [13, 4, 13], '#wall')], {}),
                             ('warm_nest_2', base + walls + roof + front, {'door': T + 'nest_dark', 'window': T + 'nest_dark'}),
                             ('warm_nest_2_lit', base + walls + roof + front, {'door': T + 'nest_dark', 'window': T + 'nest_glow'})):
        json.dump({'parent': 'minecraft:block/block', 'textures': {**tex, **extra}, 'elements': el_}, open(os.path.join(RES, 'models', 'block', name + '.json'), 'w'), separators=(',', ':'))
    json.dump({'parent': 'fadedworld:block/warm_nest_2_lit'}, open(os.path.join(RES, 'models', 'item', 'warm_nest.json'), 'w'))
    v = {}
    for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for s in range(3):
            for lit in ('false', 'true'):
                v[f'facing={f},lit={lit},step={s}'] = {'model': f'fadedworld:block/warm_nest_{s}' + ('_lit' if s == 2 and lit == 'true' else ''), 'y': y}
    json.dump({'variants': v}, open(os.path.join(RES, 'blockstates', 'warm_nest.json'), 'w'), indent=1)


def stake():
    from core import el
    tile('nest_ribbon', ((150, 40, 34), (196, 62, 48), (222, 92, 66)), 206)
    T = 'fadedworld:block/'
    tex = {'particle': T + 'nest_wood', 'wall': T + 'nest_wall', 'roof': T + 'nest_roof', 'wood': T + 'nest_wood', 'ribbon': T + 'nest_ribbon'}
    post = [el([7, 0, 7], [9, 13, 9], '#wood'), el([6.6, 9.5, 6.6], [9.4, 11.5, 9.4], '#ribbon'), el([9.2, 6, 7.6], [10.7, 11, 8.1], '#ribbon'), el([10.4, 5, 7.7], [11.6, 9.5, 8.2], '#ribbon')]
    piles = [[], [el([3, 0, 10], [8, 2, 12], '#roof'), el([3.5, 2, 10.2], [7.5, 3.5, 11.8], '#roof')], [el([10, 0, 3.5], [13, 3, 6.5], '#wall'), el([10.5, 0, 10], [13, 2.5, 12.5], '#wall')],
             [el([3, 0, 3.5], [6, 3, 6.5], '#wall'), el([3.5, 3, 4], [5.8, 5, 6.2], '#wall'), el([4, 3.5, 10.3], [7, 5, 11.6], '#wood')]]
    for i in range(4):
        json.dump({'parent': 'minecraft:block/block', 'textures': tex, 'elements': post + sum(piles[:i + 1], [])}, open(os.path.join(RES, 'models', 'block', f'village_stake_{i}.json'), 'w'), separators=(',', ':'))
    json.dump({'variants': {f'pile={i}': {'model': f'fadedworld:block/village_stake_{i}'} for i in range(4)}}, open(os.path.join(RES, 'blockstates', 'village_stake.json'), 'w'), indent=1)
    json.dump({'parent': 'fadedworld:block/village_stake_0'}, open(os.path.join(RES, 'models', 'item', 'village_stake.json'), 'w'))


if __name__ == '__main__':
    for f in (warmling, ash_bird, nest, stake):
        if not sys.argv[1:] or f.__name__ in sys.argv[1:]: f()
