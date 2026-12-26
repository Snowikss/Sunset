"""Block models of the buildings at the Core, in the look of the lanterns: ash stone, dark brass, iron, a living light inside.

Run: python3 tools/models/buildings.py (needs numpy and Pillow). Previews: MODEL=distiller tools/preview/run.sh <folder> building"""
import json, math, os
import numpy as np
from lanterns import RES, box, mix, rgba, ring, save, write


# ---- textures ----------------------------------------------------------------------------------------------------
def stone():
    """Ash stone with worn edges and a few cracks, two pixels a unit."""
    r = np.random.default_rng(31)
    y, x = np.mgrid[0:32, 0:32]
    rough = r.random((16, 16)).repeat(2, 0).repeat(2, 1)
    t = .42 + (rough - .5) * .26 + r.normal(0, .05, (32, 32)) - y * .004
    t[0] += .26; t[:, 0] += .12; t[-1] -= .16; t[:, -1] -= .10
    for x0, y0 in ((6, 4), (21, 11), (13, 22)):
        for k in range(9): t[min(31, y0 + k), min(31, x0 + int(2 * math.sin(k * .9)))] -= .26
    save(rgba(mix([(30, 26, 30), (62, 56, 60), (98, 90, 92), (136, 126, 124), (178, 166, 158)], t)), 'building_stone')


def liquid(name, stops, n=12):
    """It slowly turns over; bubbles go up. 16x16, n frames."""
    out = []
    for f in range(n):
        p = f / n * 2 * math.pi
        y, x = np.mgrid[0:16, 0:16] / 16.0
        t = .50 + .20 * np.sin(x * 7 + np.sin(y * 6 + p) * 1.7 + p) + .16 * np.cos(y * 9 + p) - y * .18
        rgb = mix(stops, t)
        for k in range(4):
            by, bx = int((1 - (f / n + k * .27) % 1) * 15), (3 + k * 5) % 15
            rgb[by, bx] = stops[-1]
        rgb[0] = stops[-1]
        out.append(rgb)
    save(rgba(np.concatenate(out)), name, n, 4)


def glass():
    """Mostly open: lit edges and two strokes of sheen."""
    a = np.zeros((32, 32, 4))
    a[0, :] = (214, 226, 232, 255); a[:, 0] = (150, 168, 182, 255)
    for k in range(6): a[3 + k, 3] = (240, 248, 252, 255)
    for k in range(3): a[4 + k, 5] = (196, 214, 226, 255)
    save(a, 'building_glass')


def coal():
    """Lumps of coal with live cracks. 16x16, 8 frames."""
    r = np.random.default_rng(12)
    h = r.random((8, 8)).repeat(2, 0).repeat(2, 1)
    out = []
    for f in range(8):
        y, x = np.mgrid[0:16, 0:16]
        crack = np.abs(np.sin(x * .9 + np.sin(y * .7) * 1.5) * np.cos(y * .8 - x * .2)) < .20
        hot = mix([(180, 50, 14), (250, 130, 34), (255, 220, 120)], .5 + .4 * np.sin(h * 9 + f / 8 * 2 * math.pi))
        out.append(np.where(crack[..., None], hot, mix([(20, 12, 12), (54, 34, 30), (92, 60, 50)], h)))
    save(rgba(np.concatenate(out)), 'building_coal', 8, 4)


def soil():
    r = np.random.default_rng(14)
    save(rgba(mix([(28, 18, 16), (56, 38, 28), (84, 60, 40)], r.random((16, 16)))), 'building_soil')


def plant():
    """A bush of dark leaves with small warm buds."""
    rows = ('................', '......b.........', '.....llb...b....', '..b..ld...lld...', '.lld..d..ld.....', '..ldd.d.ld..b...', '....ldddd..lld..', '.b...ddl..ld....', 'lld...d.lld..b..',
            '..ldd.dddl..lld.', '....lddl..lldd..', '.ll...d..ldd....', '..lldddldd......', '.....ddd...ll...', '..llldddllld....', '....dddddd......')
    c = {'l': (120, 176, 92), 'd': (52, 104, 62), 'b': (255, 206, 110)}
    a = np.zeros((16, 16, 4))
    for y, row in enumerate(rows):
        for x, k in enumerate(row):
            if k != '.': a[y, x] = (*c[k], 255)
    save(a, 'building_plant')


def panes():
    """A window of the greenhouse: brass bars, a sheen on the glass, the rest is open. Two pixels a unit."""
    a = np.zeros((32, 32, 4))
    for k in (0, 7, 8, 15, 16, 23, 24, 31): a[:, k] = (150, 104, 50, 255)
    for k in (0, 1, 15, 31): a[k, :] = (196, 146, 72, 255)
    for x0, y0 in ((2, 4), (10, 19), (18, 5), (26, 20), (3, 21), (19, 22)):
        for k in range(4): a[y0 + k, x0 + 3 - k] = (206, 232, 226, 255)
    save(a, 'building_panes')


def sky():
    """Night enamel with a few stars pricked into it."""
    r = np.random.default_rng(17)
    y, x = np.mgrid[0:32, 0:32]
    a = mix([(16, 18, 44), (28, 34, 78), (48, 60, 120), (92, 112, 180)], .42 - y * .012 + r.normal(0, .05, (32, 32)) + (y == 0) * .4)
    for k in range(16): a[r.integers(2, 31), r.integers(1, 31)] = ((255, 236, 180), (214, 228, 255))[k % 2]
    save(rgba(a), 'building_sky')


def light_block():
    """Honey light under a brass lattice; the same on every side, it tiles."""
    y, x = np.mgrid[0:32, 0:32]
    r = np.random.default_rng(19)
    cx, cy = (x % 16) - 7.5, (y % 16) - 7.5
    d = np.abs(cx) + np.abs(cy)
    a = mix([(255, 252, 226), (255, 226, 138), (246, 178, 74), (206, 122, 42)], d / 15 + r.normal(0, .03, (32, 32)) - (cx + cy < -4) * .10)
    bar = (np.abs(d - 8) < .6)
    a = np.where(bar[..., None], np.array((190, 128, 56.0)), a)
    edge = (x % 16 == 0) | (y % 16 == 0) | (x % 16 == 15) | (y % 16 == 15)
    a = np.where(edge[..., None], mix([(96, 58, 30), (150, 100, 46), (214, 160, 80)], .5 + ((x % 16 == 0) | (y % 16 == 0)) * .4 - .3 + r.normal(0, .06, (32, 32))), a)
    save(rgba(a), 'light_block')


def textures():
    stone()
    glass()
    liquid('building_light', [(150, 72, 18), (232, 140, 38), (255, 204, 92), (255, 246, 206)])
    liquid('building_dark', [(12, 5, 22), (44, 18, 78), (104, 44, 168), (214, 142, 255)])
    liquid('building_water', [(22, 66, 110), (54, 128, 178), (120, 200, 230), (232, 252, 255)])
    coal(); soil(); plant(); panes(); sky(); light_block()


# ---- pieces ------------------------------------------------------------------------------------------------------
def round_at(x, z, r, y0, y1, tex, lit=0, sides='north south east west up down'):
    """Eight sides around any middle."""
    k, o = r * .414, []
    for turn in (None, ('y', 45, [x, 8, z])):
        o += [box([x - r, y0, z - k], [x + r, y1, z + k], tex, turn, sides, lit), box([x - k, y0, z - r], [x + k, y1, z + r], tex, turn, sides, lit)]
    return o


def foot():
    """The same foot under every building: a step of ash stone with a brass seam."""
    o = [box([.3, 0, .3], [15.7, 2, 15.7], 'stone'), box([.6, 2, .6], [15.4, 2.5, 15.4], 'dark'), box([1, 2.5, 1], [15, 3.2, 15], 'stone')]
    for x in (0, 13.8):
        for z in (0, 13.8): o.append(box([x, .4, z], [x + 2.2, 2.8, z + 2.2], 'brass'))
    return o


# ---- the distiller -----------------------------------------------------------------------------------------------
def distiller():
    """Two flasks, one of night and one of day, a fire between them and a pipe that lets one drip into the other."""
    o = foot()
    for x, liq, level in ((4.1, 'night', 9.4), (11.9, 'day', 8.2)):
        o += round_at(x, 8, 2.5, 3.2, 4.0, 'dark')
        o += round_at(x, 8, 2.75, 4.2, level, liq, 13)
        o += round_at(x, 8, 3.05, 4.0, 10.6, 'glass', sides='north south east west')
        o += round_at(x, 8, 3.25, 6.2, 6.7, 'brass')                             # a hoop round the belly
        o += round_at(x, 8, 2.6, 10.6, 11.3, 'brass') + round_at(x, 8, 1.7, 11.3, 12.0, 'dark')
        o += round_at(x, 8, .95, 12.0, 14.0, 'glass', sides='north south east west') + [box([x - .55, 11.8, 7.45], [x + .55, 14.2, 8.55], liq, lit=13)]
        o += round_at(x, 8, 1.35, 13.8, 15.4, 'brass')
    # the pipe between them and the drop that has not decided yet
    o += [box([4.6, 14.1, 7.4], [11.4, 15.1, 8.6], 'dark'), box([7.0, 13.7, 7.0], [9.0, 15.5, 9.0], 'brass'), box([7.5, 12.6, 7.5], [8.5, 13.7, 8.5], 'dark')]
    o += [box([7.0, 9.4, 7.0], [8.0, 11.9, 9.0], 'night', ('y', 45, [8, 8, 8]), lit=14), box([8.0, 9.4, 7.0], [9.0, 11.9, 9.0], 'day', ('y', 45, [8, 8, 8]), lit=15)]
    # the burner
    o += [box([6.9, 3.2, 6.9], [9.1, 4.4, 9.1], 'iron'), box([7.2, 4.4, 7.2], [8.8, 5.8, 8.8], 'day', ('y', 45, [8, 8, 8]), lit=15)]
    for s in (-1, 1): o += [box([8 + s * 1.5 - .25, 3.2, 7.6], [8 + s * 1.5 + .25, 6.4, 8.4], 'iron'), box([7.6, 3.2, 8 + s * 1.5 - .25], [8.4, 6.4, 8 + s * 1.5 + .25], 'iron')]
    # taps to the front and the back, the depth of the block
    for s in (-1, 1):
        z = 8 + s * 4.4
        for x, liq in ((4.1, 'night'), (11.9, 'day')):
            a, b = sorted((8 + s * 2.9, 8 + s * 5.2))
            o += [box([x - .5, 4.6, a], [x + .5, 5.6, b], 'brass'), box([x - .3, 3.9, z + s * .2 - .3], [x + .3, 4.6, z + s * .2 + .3], 'dark'), box([x - .8, 5.6, z - .25], [x + .8, 6.0, z + .25], 'iron')]
            o += [box([x - 1.1, 3.2, z + s * .4 - 1.0], [x + 1.1, 3.6, z + s * .4 + 1.0], 'iron'), box([x - .8, 3.6, z + s * .4 - .7], [x + .8, 3.7, z + s * .4 + .7], liq, lit=12)]
    return o


# ---- the others --------------------------------------------------------------------------------------------------
def eight(r, y0, y1, tex, lit=0, sides='north south east west up down'): return round_at(8, 8, r, y0, y1, tex, lit, sides)


def hoop(a, b, y0, y1, tex, lit=0):
    """An open eight-sided ring from radius a to b: a wall of a bowl or its rim."""
    o, w = [], b * math.tan(math.pi / 8)
    for turn in (None, ('y', 45, [8, 8, 8])):
        for s in (-1, 1):
            p, q = sorted((8 + s * a, 8 + s * b))
            o += [box([8 - w, y0, p], [8 + w, y1, q], tex, turn, lit=lit), box([p, y0, 8 - w], [q, y1, 8 + w], tex, turn, lit=lit)]
    return o


def across(elements):
    """The same pieces turned to the other axis."""
    o = []
    for e in elements:
        e = dict(e, **{k: [e[k][2], e[k][1], e[k][0]] for k in ('from', 'to')})
        names = {'north': 'west', 'west': 'north', 'south': 'east', 'east': 'south', 'up': 'up', 'down': 'down'}
        e['faces'] = {names[k]: v for k, v in e['faces'].items()}
        if 'rotation' in e:
            q = e['rotation']
            e['rotation'] = {'axis': {'x': 'z', 'z': 'x', 'y': 'y'}[q['axis']], 'angle': -q['angle'], 'origin': q['origin'][::-1]}
        o.append(e)
    return o


def four(make):
    """make(s) gives a piece on the south or the north side; the result has it on all four."""
    o = make(-1) + make(1)
    return o + across(o)


def fire(y0, y1, half, tex='flame'):
    return [box([8 - half, y0, 8], [8 + half, y1, 8], tex, ('y', a, [8, 8, 8]), 'north south', 15, True) for a in (45, -45)]


def hearth():
    """A round bowl of ash stone full of live coal, four brass claws keep it."""
    o = foot() + eight(5.0, 3.2, 4.2, 'dark') + eight(5.8, 4.2, 5.4, 'stone') + hoop(5.5, 6.5, 5.4, 9.0, 'stone') + eight(5.7, 8.0, 8.4, 'coal', 13)
    o += hoop(5.4, 6.8, 8.6, 9.6, 'brass')
    for x, y, z, k, t in ((6, 8.9, 6.4, 1.5, 22.5), (10, 8.8, 7, 1.6, 45), (7.2, 8.9, 10, 1.6, 0), (10.2, 8.7, 10.4, 1.3, -22.5), (8, 9.8, 8.2, 1.5, 45)):
        o.append(box([x - k, y - k * .8, z - k], [x + k, y + k * .8, z + k], 'coal', ('y', t, [x, y, z]), lit=13))
    o += fire(9.0, 16, 4.2) + [box([4.2, 8.8, 6.2], [9.4, 13.6, 6.2], 'flame', ('y', 22.5, [7, 8, 6]), 'north south', 15, True), box([7, 8.8, 10.2], [12, 13.2, 10.2], 'flame', ('y', 22.5, [9, 8, 10]), 'north south', 15, True)]
    def vent(s):
        a, b = sorted((8 + s * 6.3, 8 + s * 6.7)); c, d = sorted((8 + s * 6.6, 8 + s * 7.0))
        return [box([6.7, 5.9, a], [9.3, 7.9, b], 'day', lit=14), box([6.2, 7.9, c], [9.8, 8.4, d], 'brass'), box([6.2, 5.4, c], [9.8, 5.9, d], 'brass')] + [box([x - .2, 5.9, c], [x + .2, 7.9, d], 'dark') for x in (6.6, 8, 9.4)]
    o += four(vent)
    for sx in (-1, 1):                                          # claws on the corners
        for sz in (-1, 1):
            x, z = 8 + sx * 5.6, 8 + sz * 5.6
            o += [box([x - .7, 3.2, z - .7], [x + .7, 10.4, z + .7], 'dark'), box([x - .95, 6.2, z - .95], [x + .95, 7.0, z + .95], 'brass'), box([x - .5 - sx * .5, 10.4, z - .5 - sz * .5], [x + .5 - sx * .5, 12.2, z + .5 - sz * .5], 'brass')]
    return o


def forge():
    """A squat furnace with a mouth on every side, an anvil on its back, a blank still glowing on it."""
    o = foot() + [box([1.8, 3.2, 1.8], [14.2, 9.2, 14.2], 'stone'), box([1.2, 9.2, 1.2], [14.8, 10.2, 14.8], 'dark')]
    for x in (1.3, 13.1):
        for z in (1.3, 13.1): o.append(box([x, 3.2, z], [x + 1.6, 9.2, z + 1.6], 'iron'))
    def mouth(s):
        a, b = sorted((8 + s * 6.0, 8 + s * 6.3)); c, d = sorted((8 + s * 6.1, 8 + s * 6.8))
        return [box([5.0, 4.2, a], [11.0, 7.6, b], 'coal', lit=15, whole=True), box([6.0, 7.6, a], [10.0, 8.3, b], 'day', lit=15), box([4.2, 3.4, c], [11.8, 4.2, d], 'brass'), box([4.2, 4.2, c], [5.0, 7.6, d], 'brass'),
                box([11.0, 4.2, c], [11.8, 7.6, d], 'brass'), box([5.0, 7.6, c], [6.0, 8.4, d], 'brass'), box([10.0, 7.6, c], [11.0, 8.4, d], 'brass'), box([5.8, 8.3, c], [10.2, 9.0, d], 'brass')] + [box([x - .2, 4.2, c], [x + .2, 7.8, d], 'iron') for x in (6.6, 8, 9.4)]
    o += four(mouth)
    o += [box([4.6, 10.2, 5.6], [11.4, 11.0, 10.4], 'iron'), box([6.0, 11.0, 6.6], [10.0, 12.6, 9.4], 'irond'), box([3.6, 12.6, 5.4], [12.0, 14.6, 10.6], 'iron'), box([12.0, 13.0, 6.4], [13.6, 14.6, 9.6], 'iron'), box([13.6, 13.6, 7.2], [15.0, 14.6, 8.8], 'irond')]
    o += [box([4.4, 14.6, 7.3], [9.6, 15.3, 8.7], 'day', lit=15), box([9.6, 14.6, 7.6], [11.6, 15.1, 8.4], 'irond')]
    o += [box([2.2, 10.2, 11.4], [4.6, 11.8, 13.2], 'iron', ('y', 22.5, [3.4, 11, 12.3])), box([4.4, 10.6, 12.0], [10.2, 11.2, 12.6], 'dark', ('y', 22.5, [3.4, 11, 12.3]))]          # the hammer, put down for a moment
    return o


def cleansing():
    """A still pool in a stone bowl, a crystal hangs over it in a brass ring and drips."""
    o = foot() + eight(4.2, 3.2, 4.4, 'dark') + eight(5.6, 4.4, 5.6, 'stone') + hoop(5.8, 6.8, 5.6, 7.8, 'stone') + eight(6.1, 6.6, 7.2, 'water', 11)
    o += hoop(5.7, 7.0, 7.5, 8.4, 'brass')
    k = ring(10.4, 5.5, .9, 'brass', thick=1.1)
    o += [e for e in k if e['to'][1] > 8 or 'rotation' in e]
    o += [box([7.6, 14.0, 7.6], [8.4, 15.0, 8.4], 'dark'), box([7.2, 13.4, 7.2], [8.8, 14.2, 8.8], 'brass'), box([7.0, 10.4, 7.0], [9.0, 13.4, 9.0], 'water', ('y', 45, [8, 8, 8]), lit=15), box([7.4, 9.6, 7.4], [8.6, 10.4, 8.6], 'water', ('y', 45, [8, 8, 8]), lit=15),
          box([7.7, 8.4, 7.7], [8.3, 9.0, 8.3], 'water', lit=15)]
    o += [box([7.3, 15.0, 7.3], [8.7, 16, 8.7], 'brass', ('y', 45, [8, 8, 8]))]
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = 8 + sx * 5.7, 8 + sz * 5.7
            o += [box([x - .6, 3.2, z - .6], [x + .6, 5.6, z + .6], 'dark'), box([x - .4, 5.6, z - .4], [x + .4, 6.6, z + .4], 'water', ('y', 45, [x, 6, z]), lit=13)]
    return o


def greenhouse():
    """A little glass house with a steep roof; the bushes inside have warm buds."""
    o = [box([.3, 0, .3], [15.7, 2, 15.7], 'stone'), box([.6, 2, .6], [15.4, 2.6, 15.4], 'dark'), box([1.4, 2.6, 1.4], [14.6, 3.6, 14.6], 'soil')]
    for x in (.8, 14.0):
        for z in (.8, 14.0): o += [box([x, 2.4, z], [x + 1.2, 10.4, z + 1.2], 'brass')]
    def wall(s):
        a, b = sorted((8 + s * 6.2, 8 + s * 7.3))
        z = 8 + s * 6.7
        w = box([2.0, 2.6, z], [14.0, 9.6, z], 'panes', faces='north south'); w['faces'] = {k: dict(v, uv=[0, 0, 16, 9]) for k, v in w['faces'].items()}
        return [w, box([1.2, 9.6, a], [14.8, 10.5, b], 'brass')]
    o += four(wall)
    # the roof: two panes leaning on the ridge, gables of brass
    for s in (-1, 1):
        e = box([8 - (0 if s > 0 else 9.4), 15.2, .9], [8 + (9.4 if s > 0 else 0), 15.2, 15.1], 'panes', ('z', -s * 22.5, [8, 15.2, 8]), 'up down')
        e['faces'] = {k: dict(v, uv=[0, 0, 12, 16]) for k, v in e['faces'].items()}
        for q in ('from', 'to'): e[q][0] = round(8 + (e[q][0] - 8) * .83, 3)
        o.append(e)
        for z in (.7, 14.5): o.append(box([8 - (0 if s > 0 else 7.9), 14.7, z], [8 + (7.9 if s > 0 else 0), 15.4, z + .8], 'brass', ('z', -s * 22.5, [8, 15.2, 8])))
        o.append(box([7.7, 10.4, 8 + s * 6.7 - .3], [8.3, 14.9, 8 + s * 6.7 + .3], 'dark'))
    o += [box([7.4, 14.9, .5], [8.6, 15.9, 15.5], 'brass'), box([7.7, 13.2, 7.7], [8.3, 15, 8.3], 'dark'), box([7.0, 11.4, 7.0], [9.0, 13.2, 9.0], 'day', ('y', 45, [8, 8, 8]), lit=15)]
    for x, z, h in ((4.8, 4.8, 9.2), (11.2, 5.0, 8.0), (5.0, 11.2, 7.8), (11.0, 11.0, 9.6), (8, 8, 8.6)):
        for a in (45, -45): o.append(box([x - 2.6, 3.6, z], [x + 2.6, h, z], 'plant', ('y', a, [x, 8, z]), 'north south', 7, True))
    return o


def observatory():
    """A round tower under a dome of night enamel; a brass telescope looks out of its slit."""
    o = foot() + eight(6.4, 3.2, 4.0, 'dark') + eight(5.9, 4.0, 8.4, 'stone') + eight(6.6, 8.4, 9.4, 'brass')
    o += eight(6.1, 9.4, 11.0, 'sky') + eight(5.4, 11.0, 12.4, 'sky') + eight(4.3, 12.4, 13.6, 'sky') + eight(2.8, 13.6, 14.5, 'sky') + eight(1.2, 14.5, 15.2, 'brass') + [box([7.6, 15.2, 7.6], [8.4, 16, 8.4], 'star', ('y', 45, [8, 8, 8]), lit=13)]
    def window(s):
        a, b = sorted((8 + s * 5.7, 8 + s * 6.05)); c, d = sorted((8 + s * 5.9, 8 + s * 6.35))
        return [box([7.1, 5.0, a], [8.9, 7.4, b], 'star', lit=12), box([6.5, 4.6, c], [7.1, 7.8, d], 'brass'), box([8.9, 4.6, c], [9.5, 7.8, d], 'brass'), box([6.5, 7.4, c], [9.5, 8.0, d], 'brass'), box([6.5, 4.4, c], [9.5, 5.0, d], 'brass')]
    o += four(window)
    turn = lambda: ('x', 22.5, [8, 11.4, 8])                    # it looks up to the south
    o += [box([6.9, 9.7, 11.0], [9.1, 13.4, 14.2], 'dark'), box([6.9, 10.4, 7.0], [9.1, 12.6, 14.0], 'dark', ('x', -22.5, [8, 11.4, 8])), box([6.6, 10.2, 13.0], [9.4, 12.8, 14.8], 'brass', ('x', -22.5, [8, 11.4, 8])),
          box([7.1, 10.7, 14.8], [8.9, 12.3, 15.0], 'star', ('x', -22.5, [8, 11.4, 8]), lit=15), box([6.7, 10.3, 10.6], [9.3, 12.7, 11.2], 'brass', ('x', -22.5, [8, 11.4, 8]))]
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = 8 + sx * 5.9, 8 + sz * 5.9
            o += [box([x - .5, 3.2, z - .5], [x + .5, 5.0, z + .5], 'dark'), box([x - .55, 5.2, z - .55], [x + .55, 6.3, z + .55], 'sky', ('y', 45, [x, 6, z]))]
    return o


def watchtower():
    """A narrow tower with teeth; a brass bell hangs under the roof, four lights watch the corners."""
    o = foot() + eight(5.2, 3.2, 4.2, 'stone') + eight(4.3, 4.2, 9.0, 'stone') + eight(5.0, 9.0, 9.6, 'dark') + [box([2.2, 9.6, 2.2], [13.8, 10.4, 13.8], 'stone')]
    def side(s):
        a, b = sorted((8 + s * 4.1, 8 + s * 4.45)); c, d = sorted((8 + s * 4.7, 8 + s * 5.8)); e, f = sorted((8 + s * 4.4, 8 + s * 5.0))
        return [box([7.4, 5.4, a], [8.6, 7.9, b], 'day', lit=14), box([6.9, 7.9, a], [9.1, 8.4, sorted((8 + s * 4.1, 8 + s * 4.8))[1]] if s > 0 else [9.1, 8.4, b], 'brass'),
                box([6.6, 10.4, c], [9.4, 11.6, d], 'stone'), box([5.4, 8.0, e], [6.2, 9.6, f], 'stone'), box([9.8, 8.0, e], [10.6, 9.6, f], 'stone')]
    o += four(side)
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = 8 + sx * 5.0, 8 + sz * 5.0
            o += [box([x - .9, 10.4, z - .9], [x + .9, 11.2, z + .9], 'dark'), box([x - .55, 11.2, z - .55], [x + .55, 12.6, z + .55], 'day', ('y', 45, [x, 12, z]), lit=15), box([x - .8, 12.6, z - .8], [x + .8, 13.1, z + .8], 'brass')]
            x, z = 8 + sx * 2.9, 8 + sz * 2.9
            o.append(box([x - .35, 10.4, z - .35], [x + .35, 14.0, z + .35], 'dark'))
    o += [box([4.0, 13.8, 4.0], [12.0, 14.4, 12.0], 'sky'), box([5.2, 14.4, 5.2], [10.8, 14.9, 10.8], 'sky'), box([6.4, 14.9, 6.4], [9.6, 15.3, 9.6], 'sky'), box([7.5, 15.3, 7.5], [8.5, 16, 8.5], 'brass', ('y', 45, [8, 8, 8]))]
    o += eight(.9, 13.1, 13.8, 'brass') + eight(1.4, 12.0, 13.1, 'brass') + eight(2.0, 11.3, 12.0, 'brass') + [box([7.6, 10.7, 7.6], [8.4, 11.1, 8.4], 'iron')]
    return o


def trap():
    """An iron maw set into the ground: teeth all round, a piece of night for bait."""
    o = [box([.6, 0, .6], [15.4, 1.6, 15.4], 'irond')] + eight(7.2, 1.6, 2.6, 'iron') + eight(5.6, 2.6, 3.0, 'night', 6)
    def jaw(s):
        o = []
        for x, h in ((4.6, 5.6), (8, 7.4), (11.4, 5.6)):
            z, t = 8 + s * 5.0, ('x', s * 22.5, [x, 2.0, 8 + s * 5.0])
            o += [box([x - .9, 2.0, z - .7], [x + .9, 2.0 + h * .5, z + .7], 'iron', t), box([x - .6, 2.0 + h * .5, z - .45], [x + .6, 2.0 + h * .8, z + .45], 'irond', t), box([x - .3, 2.0 + h * .8, z - .25], [x + .3, 2.0 + h * 1.08, z + .25], 'iron', t)]
        return o
    o += four(jaw)
    for x in (1.2, 12.8):
        for z in (1.2, 12.8): o += [box([x, 1.0, z], [x + 2, 3.6, z + 2], 'iron'), box([x + .5, 3.6, z + .5], [x + 1.5, 4.2, z + 1.5], 'night', lit=11)]
    # the bait: a ball of night that looks back
    k, turn = 1.75, ('y', 45, [8, 8, 8])
    for (a, faces) in (((2.4, k, k), 'east west'), ((k, k, 2.4), 'north south')):
        lo, hi = [8 - a[0], 7.2 - a[1], 8 - a[2]], [8 + a[0], 7.2 + a[1], 8 + a[2]]
        o += [box(lo, hi, 'eye', turn, faces, 12, True), box(lo, hi, 'lid', turn, ' '.join(f for f in 'north south east west up down'.split() if f not in faces), 6, True)]
    o.append(box([8 - k, 4.8, 8 - k], [8 + k, 9.6, 8 + k], 'lid', turn, lit=6, whole=True))
    o += [box([7.7, 3.0, 7.7], [8.3, 4.8, 8.3], 'iron')]
    return o


def caught(tex, n, side):
    """What the trap holds shows on its floor."""
    spots = ((3.9, 5.6, 22.5), (3.6, 9.4, -22.5), (5.2, 11.6, 45))[:n]
    o = []
    for x, z, a in spots:
        x = x if side < 0 else 16 - x
        k, h = (.75, 1.3) if tex == 'coal' else (.5, 2.4)
        o.append(box([x - k, 3.0, z - k], [x + k, 3.0 + h, z + k], tex, ('y', a, [x, 4, z]), lit=13))
    return o


def warden():
    """A small sun held in two brass rings on a pillar, with a shield on each side: it stands in the way of the Root."""
    o = foot() + eight(4.6, 3.2, 4.0, 'dark') + eight(3.2, 4.0, 5.0, 'stone') + eight(2.2, 5.0, 6.2, 'brass')
    z = ring(10.8, 4.9, .8, 'brass', thick=.9)
    o += z + across(ring(10.8, 4.0, .7, 'dark', thick=.8))
    r = 1.9
    o += [box([8 - r, 10.8 - r, 8 - r], [8 + r, 10.8 + r, 8 + r], 'day', ('y', 45, [8, 8, 8]), lit=15, whole=True), box([8 - r * .72, 10.8 - r * 1.4, 8 - r * .72], [8 + r * .72, 10.8 + r * 1.4, 8 + r * .72], 'day', lit=15, whole=True),
          box([8 - r * 1.35, 10.8 - r * .7, 8 - r * .7], [8 + r * 1.35, 10.8 + r * .7, 8 + r * .7], 'day', lit=15, whole=True), box([8 - r * .7, 10.8 - r * .7, 8 - r * 1.35], [8 + r * .7, 10.8 + r * .7, 8 + r * 1.35], 'day', lit=15, whole=True)]
    def shield(s):
        a, b = sorted((8 + s * 6.0, 8 + s * 6.9)); c, d = sorted((8 + s * 6.7, 8 + s * 7.3))
        return [box([5.0, 4.6, a], [11.0, 8.4, b], 'stone'), box([5.8, 3.2, a], [10.2, 4.6, b], 'stone'), box([4.7, 8.0, c], [11.3, 8.8, d], 'brass'), box([7.6, 3.6, c], [8.4, 8.0, d], 'brass'), box([6.9, 5.6, c], [9.1, 6.6, sorted((8 + s * 6.7, 8 + s * 7.5))[1]] if s > 0 else [9.1, 6.6, d], 'day', lit=14)]
    return o + four(shield)


def hold_fire(lit):
    """An old lamp from beyond the Wall: a bowl on a waisted pillar, four iron prongs hold the fire. Out, only cold coal is left."""
    o = [box([3.4, 0, 3.4], [12.6, 1.4, 12.6], 'stone')] + eight(3.8, 1.4, 2.4, 'dark') + eight(2.0, 2.4, 6.6, 'stone') + eight(2.7, 3.9, 4.7, 'brass') + eight(3.0, 6.6, 7.4, 'stone')
    o += eight(3.6, 7.4, 8.0, 'dark') + hoop(3.5, 4.4, 8.0, 10.2, 'stone') + eight(3.7, 9.0, 9.5, 'coal' if lit else 'irond', 13 if lit else 0) + hoop(3.4, 4.7, 10.0, 10.7, 'brass')
    for s in (3.0, 12.3): o += [box([7.6, 9.2, s], [8.4, 13.6, s + .7], 'iron', ('y', 45, [8, 8, 8])), box([s, 9.2, 7.6], [s + .7, 13.6, 8.4], 'iron', ('y', 45, [8, 8, 8]))]
    for x, z, k, t in ((6.6, 7.0, 1.1, 22.5), (9.4, 7.6, 1.2, 45), (7.8, 9.6, 1.1, 0)):
        o.append(box([x - k, 9.2, z - k], [x + k, 9.2 + k * 1.7, z + k], 'coal' if lit else 'irond', ('y', t, [x, 9, z]), lit=13 if lit else 0))
    return o + (fire(9.4, 16, 3.4) if lit else [])


def write_block(name, elements, **more):
    L, B = 'fadedworld:block/lantern_', 'fadedworld:block/building_'
    t = {'stone': B + 'stone', 'glass': B + 'glass', 'day': B + 'light', 'night': B + 'dark', 'water': B + 'water', 'star': B + 'water', 'coal': B + 'coal', 'soil': B + 'soil', 'plant': B + 'plant', 'panes': B + 'panes', 'sky': B + 'sky',
         'brass': L + 'brass', 'dark': L + 'brass_dark', 'iron': L + 'iron', 'irond': L + 'iron_dark', 'flame': L + 'flame_full', 'eye': L + 'eye_full', 'lid': L + 'lid'}
    used = {f['texture'][1:] for e in elements for f in e['faces'].values()}
    write('block/' + name, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': dict({k: v for k, v in t.items() if k in used}, particle=t['irond' if name.startswith('shadow_trap') else 'stone']), 'elements': elements})


def models():
    for name, make in (('distiller', distiller), ('hearth', hearth), ('ember_forge', forge), ('cleansing_workshop', cleansing), ('greenhouse', greenhouse), ('observatory', observatory),
                       ('watchtower', watchtower), ('shadow_trap', trap), ('light_warden', warden)): write_block(name, make())
    write_block('hold_fire', hold_fire(True))
    write_block('hold_fire_out', hold_fire(False))
    parts = [{'apply': {'model': 'fadedworld:block/shadow_trap'}}]
    for what, tex, side in (('embers', 'coal', -1), ('shards', 'night', 1)):
        for n in (1, 2, 3):
            write_block(f'shadow_trap_{what}_{n}', caught(tex, n, side))
            parts.append({'when': {what: str(n)}, 'apply': {'model': f'fadedworld:block/shadow_trap_{what}_{n}'}})
    with open(os.path.join(RES, 'blockstates', 'shadow_trap.json'), 'w') as f: json.dump({'multipart': parts}, f, indent=2)


if __name__ == '__main__':
    textures()
    models()
