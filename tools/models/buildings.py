"""Block models of the buildings at the Core, in the look of the lanterns: ash stone, dark brass, iron, a living light inside.

Run: python3 tools/models/buildings.py (needs numpy and Pillow). Previews: MODEL=distiller tools/preview/run.sh <folder> building"""
import math
import numpy as np
from lanterns import DISPLAY, box, metal, mix, rgba, ring, save, write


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


def textures():
    stone()
    glass()
    liquid('building_light', [(150, 72, 18), (232, 140, 38), (255, 204, 92), (255, 246, 206)])
    liquid('building_dark', [(12, 5, 22), (44, 18, 78), (104, 44, 168), (214, 142, 255)])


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


def models():
    L, B = 'fadedworld:block/lantern_', 'fadedworld:block/building_'
    t = {'stone': B + 'stone', 'glass': B + 'glass', 'day': B + 'light', 'night': B + 'dark', 'brass': L + 'brass', 'dark': L + 'brass_dark', 'iron': L + 'iron', 'particle': B + 'stone'}
    write('block/distiller', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': t, 'elements': distiller()})


if __name__ == '__main__':
    textures()
    models()
