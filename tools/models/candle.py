"""SPOILERS. The strange candle: the wax has run down into a small hooded figure that sits in an iron dish and holds its own light.

Run: python3 tools/models/candle.py, then tools/preview/run.sh <folder> candle_icons and python3 tools/models/candle.py icons <folder>.
It burns down: tall and short, each with a high flame, a low one and none; at the end only a pool of wax with two hands in it."""
import math, os, sys
import numpy as np
from PIL import Image
from lanterns import DISPLAY, box, flame, mix, octagon, rgba, save, save_icon, shrink, slab, write

FLAMES = ('full', 'low', 'out')
WAX = [(128, 78, 52), (190, 136, 88), (232, 192, 134), (250, 226, 178), (255, 246, 220)]


def textures():
    r = np.random.default_rng(21)
    y, x = np.mgrid[0:32, 0:32]
    run = np.repeat(r.normal(0, 1, (1, 32)), 32, 0)                  # threads of wax that ran down
    for name, base in (('candle_wax', .62), ('candle_wax_dark', .40)):
        t = base - y * .016 + run * .03 + r.normal(0, .012, (32, 32))
        t[0] += .20; t[1] += .08; t[:, 0] += .07
        save(rgba(mix(WAX, t)), name)
    # the wax right under the flame lets the light through
    t = .95 - y * .055 + run * .03
    save(rgba(mix([(150, 92, 60), (222, 146, 78), (252, 204, 128), (255, 240, 200)], t)), 'candle_wax_lit')
    save(rgba(mix([(14, 9, 10), (30, 20, 20), (52, 36, 32)], r.random((32, 32)))), 'candle_soot')
    # the face: only the hollows of two closed eyes
    a = mix([(20, 12, 12), (40, 26, 24), (62, 42, 36)], .3 + .5 * r.random((8, 8)))
    a[3, 1:3] = a[3, 5:7] = a[4, 1:3] = a[4, 5:7] = (255, 206, 128)
    a[2, 1:3] = a[2, 5:7] = (150, 84, 44)
    save(rgba(np.kron(a, np.ones((2, 2, 1)))), 'candle_face')
    b = a.copy(); b[2:5] = a[:1]
    save(rgba(np.kron(b, np.ones((2, 2, 1)))), 'candle_face_out')
    for s, p in zip(FLAMES, (1, .55)): flame('candle_flame_' + s, p)


def dish():
    o = octagon(3.7, 0, .5, 'dark') + octagon(3.2, .5, .75, 'wax2')
    for turn in (None, ('y', 45, [8, 8, 8])):                         # a raised rim
        for a, b in (([4.0, .4, 6.4], [4.5, 1.2, 9.6]), ([11.5, .4, 6.4], [12, 1.2, 9.6]), ([6.4, .4, 4.0], [9.6, 1.2, 4.5]), ([6.4, .4, 11.5], [9.6, 1.2, 12])): o.append(box(a, b, 'iron', turn))
    # the ring for a finger, at the back
    for a, b in (([7.6, .6, 1.6], [8.4, 1.1, 4.2]), ([7.6, 2.8, 1.6], [8.4, 3.3, 3.4]), ([7.6, 1.1, 1.3], [8.4, 2.8, 1.8]), ([7.6, 1.1, 3.4], [8.4, 2.9, 3.9])): o.append(box(a, b, 'iron'))
    o += [box([5.3, .7, 9.2], [7.2, 1.15, 11.1], 'wax'), box([9.4, .7, 6.2], [11.2, 1.0, 8.6], 'wax2'), box([5.0, .7, 5.6], [6.6, .95, 7.4], 'wax')]
    return o


def figure(short, state):
    lit = {'full': 15, 'low': 9, 'out': 0}[state]
    k = -2.2 if short else 0                                          # it sinks into itself
    o = octagon(2.55, .7, 1.9, 'wax2') + octagon(2.2, 1.9, 4.6 + k, 'wax')
    top = 'lit' if lit else 'wax'
    o += [slab(1.75, 4.6 + k, 6.0 + k, top), slab(1.75, 4.6 + k, 6.0 + k, top, True), slab(1.35, 6.0 + k, 6.5 + k, 'wax2', True)]
    # the hood, bent forward over what it holds; the face lies deep in it
    lean = ('x', 22.5 if short else 0, [8, 6.4 + k, 8])
    hood = lambda a, b, t, lit=0, **q: box(a, b, t, lean if short else None, lit=lit, **q)
    o += [hood([6.5, 6.3 + k, 6.5], [9.5, 8.9 + k, 7.3], 'wax'), hood([6.4, 6.3 + k, 7.0], [7.0, 8.9 + k, 9.7], 'wax'), hood([9.0, 6.3 + k, 7.0], [9.6, 8.9 + k, 9.7], 'wax'),
          hood([6.5, 8.5 + k, 6.6], [9.5, 9.3 + k, 9.9], top, lit // 2), hood([7.0, 9.3 + k, 6.9], [9.0, 9.9 + k, 9.1], top, lit // 2), hood([7.0, 6.4 + k, 7.3], [9.0, 8.5 + k, 9.05], 'face', lit // 3, whole=True),
          hood([7.75, 9.9 + k, 7.75], [8.25, 11.0 + k, 8.25], 'soot')]
    # arms round the knees, small hands one over the other
    o += [box([5.6, 3.3 + k * .6, 8.2], [6.5, 5.6 + k, 9.6], 'wax'), box([9.5, 3.3 + k * .6, 8.2], [10.4, 5.6 + k, 9.6], 'wax'),
          box([5.9, 3.2 + k * .6, 9.6], [8.4, 4.0 + k * .6, 10.5], 'wax'), box([7.6, 3.5 + k * .6, 9.9], [10.1, 4.3 + k * .6, 10.8], 'wax2'),
          box([5.9, .7, 9.4], [7.6, 3.0 + k * .5, 10.7], 'wax'), box([8.4, .7, 9.4], [10.1, 2.8 + k * .5, 10.6], 'wax')]
    # drops that have run down and stopped
    for x, z, a, b in ((6.1, 6.0, 1.2, 5.4), (9.6, 5.9, 2.0, 5.0), (5.45, 7.2, .8, 3.9), (10.1, 7.6, .9, 4.4), (7.6, 5.4, 1.0, 4.6)): o.append(box([x, a, z], [x + .5, max(a + .6, b + k), z + .5], 'wax'))
    for x, z, n in ((6.6, 9.75, 1.0), (9.0, 9.7, 1.6), (6.25, 8.0, 1.3)): o.append(hood([x, 8.6 - n + k, z], [x + .4, 8.6 + k, z + .4], top))
    if lit:
        up, w, h = 9.9 + k, (2.6 if state == 'full' else 1.9), (6.4 if state == 'full' else 4.0)
        z = 8 + (1.2 if short else 0) * .9
        for turn in (45, -45): o.append(box([8 - w, up, z], [8 + w, up + h, z], 'aura', ('y', turn, [8, 8, z]), 'north south', lit, True))
    return o


def stub():
    """Nobody is there any more: a pool, a black wick, the hands."""
    return octagon(2.7, .7, 1.2, 'wax') + octagon(1.7, 1.2, 1.7, 'wax2') + [
        box([7.7, 1.7, 7.7], [8.2, 2.7, 8.2], 'soot', ('z', 22.5, [8, 1.7, 8])), box([6.0, 1.1, 9.5], [8.3, 1.9, 10.4], 'wax'), box([7.6, 1.4, 9.8], [9.9, 2.2, 10.7], 'wax'),
        box([5.6, 1.0, 6.4], [6.8, 1.6, 7.8], 'wax'), box([9.2, 1.0, 6.0], [10.6, 1.5, 7.2], 'wax2')]


# value of "drained" (StrangeCandleItem.look) from which a look counts
LOOKS = [(0, 'full'), (.125, 'low'), (.25, 'out'), (.5, 'short_full'), (.625, 'short_low'), (.75, 'short_out'), (1, 'stub')]


def models():
    T = 'fadedworld:block/'
    show = dict(DISPLAY)
    for hand in ('righthand', 'lefthand'):
        show['firstperson_' + hand] = {'rotation': [0, 14, 0], 'translation': [-.2, 3.6, .2], 'scale': [.56, .56, .56]}
        show['thirdperson_' + hand] = {'rotation': [72, 0, 0], 'translation': [0, 1.2, -3.2], 'scale': [.62, .62, .62]}
    for _, name in LOOKS:
        s = name.split('_')[-1]
        tex = {'iron': T + 'lantern_iron', 'dark': T + 'lantern_iron_dark', 'wax': T + 'candle_wax', 'wax2': T + 'candle_wax_dark', 'lit': T + 'candle_wax_lit', 'soot': T + 'candle_soot',
               'face': T + ('candle_face_out' if s == 'out' else 'candle_face'), 'particle': T + 'candle_wax'}
        if s in ('full', 'low'): tex['aura'] = T + 'candle_flame_' + s
        write('block/strange_candle_' + name, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': tex, 'display': show,
                                               'elements': dish() + (stub() if s == 'stub' else figure('short' in name, s))})
        write('item/strange_candle_' + name, {'parent': 'minecraft:item/handheld', 'gui_light': 'front', 'loader': 'forge:separate_transforms', 'base': {'parent': 'fadedworld:block/strange_candle_' + name},
                                              'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/strange_candle_' + name}}}})
    write('item/strange_candle', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/strange_candle_full'},
                                  'overrides': [{'predicate': {'fadedworld:drained': v}, 'model': 'fadedworld:item/strange_candle_' + n} for v, n in LOOKS]})


def icons(folder):
    for _, name in LOOKS:
        save_icon('strange_candle_' + name, *shrink(np.asarray(Image.open(os.path.join(folder, f'strange_candle_{name}.png')).convert('RGBA')), (40, 24, 20)))


if __name__ == '__main__':
    if sys.argv[1:2] == ['icons']: icons(sys.argv[2])
    else: textures(); models()
