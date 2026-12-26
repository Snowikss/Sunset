"""The two lanterns: block models for the hand and the world, animated hearts, icons are made from the same models.

Run: python3 tools/models/lanterns.py (needs numpy and Pillow), then tools/preview/run.sh <folder> lantern_icons and
python3 tools/models/lanterns.py icons <folder>.

The Light lantern: a warm brass turret with an ember that floats over a bowl. The Darkness lantern: iron claws that hold
a living eye. Each has three states: burning, running low, out."""
import json, math, os, sys
import numpy as np
from PIL import Image

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld')
STATES = ('full', 'low', 'out')


# ---- textures ----------------------------------------------------------------------------------------------------
def save(a, name, frames=0, time=3):
    path = os.path.join(RES, 'textures', 'block', name + '.png')
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA').save(path)
    if frames:
        with open(path + '.mcmeta', 'w') as f: json.dump({'animation': {'frametime': time, 'interpolate': True}}, f)


def rgba(rgb, a=None):
    h, w = rgb.shape[:2]
    return np.dstack([rgb, np.full((h, w), 255.0) if a is None else a])


def mix(stops, t):
    t = np.clip(t, 0, 1) * (len(stops) - 1)
    i = np.minimum(t.astype(int), len(stops) - 2)
    s = np.array(stops, float)
    return s[i] * (1 - (t - i)[..., None]) + s[i + 1] * (t - i)[..., None]


def metal(name, stops, seed, wear):
    """Two pixels a unit. Every piece starts at the top left corner, so each gets its own lit edge."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:32, 0:32]
    t = .50 - y * .016 + r.normal(0, .045, (32, 32)) + r.normal(0, .05, (1, 32))
    t[0] += .34; t[:, 0] += .16; t[1] += .05
    t[r.random((32, 32)) < wear] -= .22
    save(rgba(mix(stops, t)), name)


def pane():
    """A window of thin brass: a pointed arch with a drop hanging in it, a low rail; everything else is open. 12x14 pixels."""
    rows = ('############', '#####..#####', '####.##.####', '###..##..###', '##...##...##', '##........##', '#..........#', '#..........#', '#..........#', '#..........#', '#..........#', '#.#.#..#.#.#', '#.#.#..#.#.#', '############')
    a = np.zeros((32, 32, 4))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == '.': continue
            below = y + 1 < 14 and rows[y + 1][x] == '.'
            a[y, x] = (*((226, 172, 86) if y in (0, 13) or (y == 11) else (112, 70, 32) if below else (164, 108, 48)), 255)
    save(a, 'lantern_pane')


def ember(name, power, n=8):
    """The heart of the Light lantern: a facetted ember, brighter lines run over it. 16x16, n frames."""
    out = []
    for f in range(n):
        p = f / n * 2 * math.pi
        y, x = np.mgrid[0:16, 0:16] / 16.0
        d = np.abs((x * 4 + 0) % 1 - .5) * .5
        wave = .5 + .5 * np.sin(x * 9 + np.sin(y * 7 + p) * 1.6 + p) * np.cos(y * 8 - p)
        t = .38 + .55 * wave - d * .3
        out.append(mix([(74, 26, 14), (176, 66, 20), (250, 158, 48), (255, 224, 132), (255, 252, 226)], t * power + (1 - power) * .06 * wave))
    save(rgba(np.concatenate(out)), name, n)


def flame(name, power, n=8):
    """Tongues around the ember, one plane. The outline breathes."""
    out = []
    for f in range(n):
        p = f / n * 2 * math.pi
        y, x = np.mgrid[0:16, 0:16] + .5
        cx = (x - 8) - np.sin(y * .55 + p) * .7 * (1 - y / 16)
        top = 16 - 15.5 * power * (.86 + .14 * np.sin(p))
        h = np.clip((y - top) / max(1, 16 - top), 0, 1)
        w = 5.4 * power ** .5 * np.sin(np.clip(h, 0, 1) ** .75 * math.pi * .86) + .2
        k = 1 - np.abs(cx) / np.maximum(w, .01)
        rgb = mix([(214, 84, 22), (252, 160, 46), (255, 222, 126), (255, 250, 220)], k * .9 + h * .25)
        out.append(rgba(rgb, ((k > 0) & (y > top)) * 255.0))
    save(np.concatenate(out), name, n)


def eye(name, openness, glow, n=24):
    """The heart of the Darkness lantern: a black pupil, a violet iris, veins. It looks around and blinks. 16x16, n frames."""
    r = np.random.default_rng(5)
    veins = r.random((16, 16))
    look = [0, 0, 0, 0, 0, 1.6, 1.8, 1.8, 1.8, 1.7, .4, 0, 0, 0, 0, -1.6, -1.8, -1.8, -1.8, -1.2, 0, 0, 0, 0]
    lid = [1] * 11 + [.5, .05, .55] + [1] * 10
    out = []
    for f in range(n):
        p = f / n * 2 * math.pi
        y, x = np.mgrid[0:16, 0:16] + .5
        dx, dy = x - 8, y - 8
        o = openness * lid[f % 24]
        half = 5.6 * o * np.sqrt(np.clip(1 - (dx / 7.4) ** 2, 0, 1))
        inside = np.abs(dy) < half
        ix = dx - look[f % 24]
        d = np.hypot(ix, dy)
        iris = mix([(255, 236, 255), (226, 132, 255), (142, 48, 214), (58, 14, 96)], (d - 1.2) / 4.6 + .10 * np.sin(np.arctan2(dy, ix) * 9 + p) - .06 * np.sin(p))
        rgb = np.where((d < 5.6)[..., None], iris, np.array((34, 10, 56.0)))
        rgb = np.where(((np.abs(ix) < 1.0 - np.abs(dy) * .17) & (np.abs(dy) < 4.6))[..., None], np.array((6, 0, 12.0)), rgb)      # a slit
        skin = mix([(10, 6, 18), (24, 13, 38), (46, 22, 74)], veins * .7) + (veins > .87)[..., None] * np.array((92, 30, 150)) * (.55 + .45 * math.sin(p)) * glow
        rim = (np.abs(np.abs(dy) - half) < .8) & (np.abs(dx) < 7.4)
        skin = np.where(rim[..., None], skin * .3 + np.array((112, 44, 168)) * (.35 + .65 * glow), skin)
        out.append(np.where(inside[..., None], rgb * (.35 + .65 * glow), skin))
    save(rgba(np.concatenate(out)), name, n, 5)


def lid():
    """What the eye sits in: black hide with violet veins."""
    r = np.random.default_rng(9)
    v = r.random((16, 16))
    save(rgba(mix([(12, 7, 20), (28, 15, 44), (58, 26, 92)], v * .8) + (v > .86)[..., None] * np.array((84, 24, 140.0))), 'lantern_lid')


def wisps(name, power, n=8):
    """Dark smoke with a violet edge that leaks between the claws."""
    out = []
    for f in range(n):
        p = f / n * 2 * math.pi
        y, x = np.mgrid[0:16, 0:16] + .5
        cx = x - 8 - np.sin(y * .7 - p) * 2.0 * (1 - y / 16)
        w = 3.6 * power * (y / 16) ** .6 * (1 + .25 * np.sin(y * 1.1 + p * 1))
        k = 1 - np.abs(cx) / np.maximum(w, .01)
        out.append(rgba(mix([(176, 78, 240), (96, 34, 156), (30, 10, 52)], k), ((k > 0) & (y > 16 - 15 * power)) * 255.0))
    save(np.concatenate(out), name, n)


def textures():
    metal('lantern_brass', [(52, 30, 18), (108, 68, 32), (166, 112, 50), (220, 168, 84), (255, 230, 160)], 1, .05)
    metal('lantern_brass_dark', [(34, 20, 14), (72, 44, 24), (112, 72, 34), (158, 108, 52), (208, 156, 84)], 2, .08)
    metal('lantern_iron', [(8, 7, 12), (24, 21, 32), (42, 37, 54), (74, 66, 92), (124, 112, 150)], 3, .10)
    metal('lantern_iron_dark', [(4, 3, 7), (13, 11, 18), (26, 22, 34), (46, 40, 60), (80, 70, 102)], 4, .12)
    pane()
    for s, p in zip(STATES, (1, .62, .16)): ember('lantern_ember_' + s, p)
    for s, p in zip(STATES[:2], (1, .5)): flame('lantern_flame_' + s, p)
    for s, o, g in zip(STATES, (1, .48, .0), (1, .55, .12)): eye('lantern_eye_' + s, o, g)
    lid()
    for s, p in zip(STATES[:2], (1, .55)): wisps('lantern_wisps_' + s, p)


# ---- models ------------------------------------------------------------------------------------------------------
def box(f, t, tex, rot=None, faces='north south east west up down', lit=0, whole=False, shade=True):
    """whole = the face shows the whole texture; otherwise the piece takes as much of it as it is big."""
    size = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
    d = [t[i] - f[i] for i in range(3)]
    fs = {}
    for n in faces.split():
        a, b = size[n]
        fs[n] = {'texture': '#' + tex, 'uv': [0, 0, 16, 16] if whole else [0, 0, round(min(16, max(.5, d[a])), 3), round(min(16, max(.5, d[b])), 3)]}
    e = {'from': [round(v, 3) for v in f], 'to': [round(v, 3) for v in t], 'faces': fs}
    if rot: e['rotation'] = {'axis': rot[0], 'angle': rot[1], 'origin': rot[2] if len(rot) > 2 else [8, 8, 8]}
    if lit: e['forge_data'] = {'block_light': lit, 'sky_light': lit}
    if lit or not shade: e['shade'] = False
    return e


def slab(r, y0, y1, tex, turn=False):
    return box([8 - r, y0, 8 - r], [8 + r, y1, 8 + r], tex, ('y', 45, [8, 8, 8]) if turn else None)


def octagon(r, y0, y1, tex):
    """Two crossed bars and two turned ones make eight sides."""
    k = r * .414
    o = []
    for turn in (None, ('y', 45, [8, 8, 8])):
        o += [box([8 - r, y0, 8 - k], [8 + r, y1, 8 + k], tex, turn), box([8 - k, y0, 8 - r], [8 + k, y1, 8 + r], tex, turn)]
    return o


def ring(cy, r, w, tex, z=8, thick=.5):
    """An upright ring of eight bars."""
    k = r * .414 + w * .25
    o = []
    for turn in (None, ('z', 45, [8, cy, z])):
        for s in (-1, 1):
            a, b = sorted((s * r, s * (r - w)))
            o += [box([8 - k, cy + a, z - thick / 2], [8 + k, cy + b, z + thick / 2], tex, turn), box([8 + a, cy - k, z - thick / 2], [8 + b, cy + k, z + thick / 2], tex, turn)]
    return o


def light(state):
    B, K = 'brass', 'dark'
    o = octagon(3.9, 0, .8, K) + octagon(3.3, .8, 1.5, B)
    for x in (4.7, 10.5):
        for z in (4.7, 10.5): o += [box([x, 1.5, z], [x + .8, 8.3, z + .8], B), box([x - .2, 4.6, z - .2], [x + 1, 5.2, z + 1], K)]
    for a, b, n in (([5.5, 1.5, 5.1], [10.5, 8.3, 5.1], 'north south'), ([5.5, 1.5, 10.9], [10.5, 8.3, 10.9], 'north south'), ([5.1, 1.5, 5.5], [5.1, 8.3, 10.5], 'east west'), ([10.9, 1.5, 5.5], [10.9, 8.3, 10.5], 'east west')):
        e = box(a, b, 'pane', faces=n)
        for f in e['faces'].values(): f['uv'] = [0, 0, 6, 7]
        o.append(e)
    # the roof: eaves, two steps, a crown with a small window of light
    o += octagon(4.3, 8.3, 9, B) + octagon(3.4, 9, 9.9, K) + octagon(2.5, 9.9, 10.8, B)
    o += [slab(1.1, 10.8, 11.9, K), slab(1.1, 10.8, 11.9, K, True), slab(1.45, 11.9, 12.3, B)]
    for x in (4.7, 10.5):
        for z in (4.7, 10.5): o += [box([x, 8.8, z], [x + .8, 10, z + .8], B), box([x + .2, 10, z + .2], [x + .6, 10.8, z + .6], B)]
    o += ring(13.9, 1.75, .55, B)
    # the bowl and the ember over it
    o += [slab(1.5, 1.5, 2.1, K), slab(.6, 2.1, 2.6, B)]
    lit = {'full': 15, 'low': 9, 'out': 0}[state]
    r = {'full': 1.25, 'low': .95, 'out': .8}[state]
    y = {'full': 4.9, 'low': 4.2, 'out': 3.2}[state]
    o += [box([8 - r, y - r, 8 - r], [8 + r, y + r, 8 + r], 'heart', ('y', 45, [8, 8, 8]), lit=lit, whole=True), box([8 - r * .72, y - r * 1.4, 8 - r * .72], [8 + r * .72, y + r * 1.4, 8 + r * .72], 'heart', lit=lit, whole=True)]
    if state != 'out':
        for turn in (45, -45): o.append(box([5.6, 2.4, 8], [10.4, 8.1, 8], 'aura', ('y', turn, [8, 8, 8]), 'north south', lit, True))
    return o


def dark(state):
    I, K = 'iron', 'dark'
    # a thorn below, a turned plate
    o = [slab(.35, 0, .9, I), slab(.7, .9, 1.7, K, True), slab(1.2, 1.7, 2.4, I), slab(2.5, 2.4, 3, K), slab(2.5, 2.4, 3, I, True), slab(1.5, 3, 3.5, K, True)]
    # four claws: out, up, in over the heart. One of them is broken
    for side, (axis, s) in enumerate((('x', -1), ('x', 1), ('z', -1), ('z', 1))):
        def put(a0, a1, y0, y1, w, tex, ang=0, pivot=None):
            a, b = sorted((8 + s * a0, 8 + s * a1))
            lo, hi = ([8 - w, y0, a], [8 + w, y1, b]) if axis == 'x' else ([a, y0, 8 - w], [b, y1, 8 + w])
            rot = None
            if ang:
                # leaning outward is a turn of its own sign on each side
                g = (ang * s) if axis == 'x' else (-ang * s)
                rot = (axis, g, [8, pivot[1], 8 + s * pivot[0]] if axis == 'x' else [8 + s * pivot[0], pivot[1], 8])
            o.append(box(lo, hi, tex, rot))
        broken = side == 1
        put(2.2, 3.1, 2.6, 5.4, .55, I, 22.5, (2.6, 2.7))
        put(3.3, 4.2, 5.0, 8.2 if not broken else 7.0, .5, K)
        put(3.1, 4.4, 5.9, 6.7, .7, I)
        put(4.2, 5.4, 6.1, 6.5, .2, I)                                    # a thorn to the side
        if broken: put(3.45, 3.95, 7.0, 8.0, .25, I, -22.5, (3.7, 7.0)); continue
        put(3.2, 4.0, 7.9, 10.6, .42, I, -45, (3.7, 8.1))
        put(3.6, 4.1, 8.0, 10.3 + side * .35, .2, K, 22.5, (3.8, 8.1))     # and one that sticks up like a horn
    # the cap where the claws meet, and the chain
    o += [slab(1.9, 9.8, 10.4, K), slab(1.9, 9.8, 10.4, I, True), slab(1.0, 10.4, 11.2, I), slab(.45, 11.2, 11.8, K, True)]
    o += ring(12.5, .95, .4, I, thick=.4)
    o += [box([7.8, 12.9, 6.9], [8.2, 13.3, 9.1], I), box([7.8, 14.7, 6.9], [8.2, 15.1, 9.1], I), box([7.8, 12.9, 6.9], [8.2, 15.1, 7.3], I), box([7.8, 12.9, 8.7], [8.2, 15.1, 9.1], I)]
    lit = {'full': 13, 'low': 7, 'out': 0}[state]
    r = {'full': 2.0, 'low': 1.7, 'out': 1.4}[state]
    y = {'full': 6.4, 'low': 6.0, 'out': 5.1}[state]
    # a ball of three crossed boxes, turned so that its four eyes look out between the claws
    k, turn = r * .74, ('y', 45, [8, 8, 8])
    for a, faces in (((r, k, k), 'east west'), ((k, k, r), 'north south')):
        lo, hi = [8 - a[0], y - a[1], 8 - a[2]], [8 + a[0], y + a[1], 8 + a[2]]
        o += [box(lo, hi, 'heart', turn, faces, lit, True), box(lo, hi, 'lid', turn, ' '.join(f for f in 'north south east west up down'.split() if f not in faces), lit // 2, True)]
    o.append(box([8 - k, y - r, 8 - k], [8 + k, y + r, 8 + k], 'lid', turn, lit=lit // 2, whole=True))
    if state != 'out':
        for turn in (45, -45): o.append(box([5.4, 3.4, 8], [10.6, 10.4, 8], 'aura', ('y', turn, [8, 8, 8]), 'north south', lit, True))
        for x, yy, z, q in ((5.9, 8.3, 6.6, .3), (9.8, 7.6, 9.6, .35), (6.2, 4.3, 9.9, .25)):      # splinters that hang in the air
            o.append(box([x - q, yy - q, z - q], [x + q, yy + q, z + q], 'aura', ('y', 45, [x, yy, z]), lit=lit))
    return o


DISPLAY = {
    'thirdperson_righthand': {'rotation': [72, 0, 0], 'translation': [0, -1.0, -4.3], 'scale': [.62, .62, .62]},
    'thirdperson_lefthand': {'rotation': [72, 0, 0], 'translation': [0, -1.0, -4.3], 'scale': [.62, .62, .62]},
    'firstperson_righthand': {'rotation': [0, 24, -4], 'translation': [-.4, 4.4, 0], 'scale': [.44, .44, .44]},
    'firstperson_lefthand': {'rotation': [0, 24, -4], 'translation': [-.4, 4.4, 0], 'scale': [.44, .44, .44]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2.5, 0], 'scale': [.5, .5, .5]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [.9, .9, .9]},
    'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [.8, .8, .8]},
}


def write(path, o):
    path = os.path.join(RES, 'models', path + '.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(o, f, separators=(',', ':'))


def beacon(tier):
    """The Light lantern left on the ground for good. A stronger one stands on a wider foot, the strongest is ringed by small embers."""
    o = json.loads(json.dumps(light('full')))     # some pieces share one origin
    if tier == 1: return o
    for e in o:
        e['from'][1] += 1; e['to'][1] += 1
        if 'rotation' in e: e['rotation']['origin'][1] += 1
    o += octagon(5.6, 0, 1, 'brass')
    if tier == 3:
        for x, z in ((3, 3), (3, 13), (13, 3), (13, 13)):
            o += [box([x - .7, 0, z - .7], [x + .7, 2.6, z + .7], 'dark'), box([x - .9, 2.6, z - .9], [x + .9, 3.1, z + .9], 'brass'),
                  box([x - .55, 3.7, z - .55], [x + .55, 4.8, z + .55], 'heart', ('y', 45, [x, 4, z]), lit=15, whole=True)]
    return o


def models():
    T = 'fadedworld:block/lantern_'
    for name, make, tex in (('light', light, {'brass': 'brass', 'dark': 'brass_dark', 'pane': 'pane', 'heart': 'ember_%s', 'aura': 'flame_%s'}),
                            ('dark', dark, {'iron': 'iron', 'dark': 'iron_dark', 'heart': 'eye_%s', 'lid': 'lid', 'aura': 'wisps_%s'})):
        def block(path, state, elements):
            t = {k: T + (v % state if '%' in v else v) for k, v in tex.items() if not (state == 'out' and k == 'aura')}
            t['particle'] = T + tex['dark']
            write(path, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': t, 'display': DISPLAY, 'elements': elements})
        icon = lambda s: {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'fadedworld:item/{name}_lantern_{s}'}}
        for s in STATES:
            block(f'block/{name}_lantern_{s}', s, make(s))
            # flat and readable in a slot, whole in the hand and in the world
            write(f'item/{name}_lantern_{s}', {'parent': 'minecraft:item/handheld', 'gui_light': 'front', 'loader': 'forge:separate_transforms',
                                               'base': {'parent': f'fadedworld:block/{name}_lantern_{s}'}, 'perspectives': {'gui': icon(s)}})
        # "drained" is set in client/ClientEvents: 0 burns, 0.5 runs low, 1 is out
        write(f'item/{name}_lantern', icon('full') | {'overrides': [{'predicate': {'fadedworld:drained': v}, 'model': f'fadedworld:item/{name}_lantern_{s}'} for v, s in zip((0, .5, 1), STATES)]})
        if name == 'light':
            for k in (1, 2, 3): block(f'block/light_beacon_{k}', 'full', beacon(k))
    write('item/light_beacon', {'parent': 'fadedworld:block/light_beacon_1'})
    with open(os.path.join(RES, 'blockstates', 'light_beacon.json'), 'w') as f:
        json.dump({'variants': {f'tier={k}': {'model': f'fadedworld:block/light_beacon_{k}'} for k in (1, 2, 3)}}, f, indent=2)


# ---- icons -------------------------------------------------------------------------------------------------------
def shrink(a, outline):
    """A 512x512 cut-out to 32x32: hard edges, a dark outline, a bit more contrast than the model has."""
    a = a.astype(float).reshape(32, 16, 32, 16, 4).transpose(0, 2, 1, 3, 4).reshape(32, 32, 256, 4)
    cover = (a[..., 3] > 0).sum(2)
    rgb = (a[..., :3] * (a[..., 3:] > 0)).sum(2) / np.maximum(cover, 1)[..., None]
    on = cover > 100
    grey = rgb.mean(2, keepdims=True)
    rgb = np.clip((grey + (rgb - grey) * 1.15 - 90) * 1.25 + 94, 0, 255)
    near = np.zeros_like(on)
    near[1:] |= on[:-1]; near[:-1] |= on[1:]; near[:, 1:] |= on[:, :-1]; near[:, :-1] |= on[:, 1:]
    line = near & ~on
    rgb[line] = outline
    return rgb, on, line


def save_icon(name, rgb, on, line):
    Image.fromarray(np.dstack([rgb, (on | line) * 255.0]).astype(np.uint8), 'RGBA').save(os.path.join(RES, 'textures', 'item', name + '.png'))


def icons(folder):
    for name in ('light', 'dark'):
        for s in STATES:
            rgb, on, line = shrink(np.asarray(Image.open(os.path.join(folder, f'{name}_lantern_{s}.png')).convert('RGBA')), (38, 24, 14) if name == 'light' else (12, 9, 20))
            if name == 'dark' and s != 'out':      # the pupil is too thin to survive the shrinking
                row, col = np.unravel_index(np.argmax(np.where(on, rgb.sum(2), 0)[14:23, 12:20]), (9, 8))
                row, col = row + 14, col + 12
                if s == 'full':
                    rgb[row - 1:row + 2, col - 1:col + 2] = (226, 150, 255)
                    rgb[row - 2:row + 3, col] = (22, 6, 34)
                else:                                  # half closed
                    rgb[row, col - 1:col + 2] = (170, 100, 208)
                    rgb[row, col] = (22, 6, 34)
            save_icon(f'{name}_lantern_{s}', rgb, on, line)


if __name__ == '__main__':
    if sys.argv[1:2] == ['icons']: icons(sys.argv[2])
    else:
        textures()
        models()
