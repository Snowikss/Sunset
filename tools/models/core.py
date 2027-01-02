"""Block and item models around the Core: a low basalt bowl instead of a cage. Run: python3 tools/models/core.py"""
import json, os
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld', 'models')


def el(f, t, tex='#casing', rot=None, faces='north south east west up down'):
    (x0, y0, z0), (x1, y1, z1) = f, t

    def clip(*v):
        # beyond the block (taller than 16) the whole strip moves back onto the picture, otherwise it shrinks to a line and neighbours bleed in
        u0, v0, u1, v1 = v
        du, dv = (-min(a, b) if min(a, b) < 0 else min(0, 16 - max(a, b)) for a, b in ((u0, u1), (v0, v1)))
        return [round(max(0, min(16, q)), 3) for q in (u0 + du, v0 + dv, u1 + du, v1 + dv)]

    uv = {'north': clip(16 - x1, 16 - y1, 16 - x0, 16 - y0), 'south': clip(x0, 16 - y1, x1, 16 - y0), 'west': clip(z0, 16 - y1, z1, 16 - y0),
          'east': clip(16 - z1, 16 - y1, 16 - z0, 16 - y0), 'up': clip(x0, z0, x1, z1), 'down': clip(x0, 16 - z1, x1, 16 - z0)}
    e = {'from': f, 'to': t, 'faces': {k: {'uv': uv[k], 'texture': tex} for k in faces.split()}}
    if rot: e['rotation'] = {'axis': rot[0], 'angle': rot[1], 'origin': rot[2]}
    return e


def bowl():
    c, y45 = [8, 0, 8], lambda a: ('y', a, [8, 0, 8])
    o = [el([3, 0, 1], [13, 1.5, 15]), el([1, 0, 3], [15, 1.45, 13]),
         el([3, 0, 1], [13, 1.4, 15], rot=y45(45)), el([1, 0, 3], [15, 1.35, 13], rot=y45(45)),
         el([4.5, 1.5, 3], [11.5, 3, 13]), el([3, 1.4, 4.5], [13, 2.95, 11.5]), el([4.5, 1.4, 3], [11.5, 2.9, 13], rot=y45(45)),
         el([6, 2.9, 6], [10, 3.2, 10], '#ember', faces='up')]
    # four broken teeth lean away from the fire
    for x0, z0, axis, a, h in ((6.5, .5, 'x', -22.5, 7), (6.5, 13.5, 'x', 22.5, 5.5), (.5, 6.5, 'z', 22.5, 6), (13.5, 6.5, 'z', -22.5, 7.5)):
        w, d = (3, 2) if axis == 'x' else (2, 3)
        cx, cz = x0 + w / 2, z0 + d / 2
        o.append(el([x0, .5, z0], [x0 + w, h - 2, z0 + d], rot=(axis, a, [cx, 1, cz])))
        o.append(el([x0 + .5, h - 2, z0 + .5], [x0 + w - .5, h, z0 + d - .5], rot=(axis, a, [cx, 1, cz])))
    # glowing seams
    o += [el([7.6, .2, .9], [8.4, 1.2, 15.1], '#ember', faces='north south'), el([.9, .2, 7.6], [15.1, 1.2, 8.4], '#ember', faces='east west'),
          el([7.7, .2, .9], [8.3, 1.2, 15.1], '#ember', y45(45), 'north south'), el([.9, .2, 7.7], [15.1, 1.2, 8.3], '#ember', y45(45), 'east west')]
    return o


def ball(cy, r=5):
    """A stepped sphere for the item icon."""
    o, a, b, c = [], r, r * .8, r * .55
    for x, y, z in ((a, c, c), (c, a, c), (c, c, a), (b, b, c * .9), (b, c * .9, b), (c * .9, b, b)):
        o.append(el([8 - x, cy - y, 8 - z], [8 + x, cy + y, 8 + z], '#fire'))
    return o


def write(path, tex, elements, **kw):
    json.dump({'parent': 'minecraft:block/block', **kw, 'textures': tex, 'elements': elements}, open(os.path.join(OUT, path), 'w'), separators=(',', ':'))


T = 'fadedworld:block/'
write('block/core_dormant.json', {'particle': T + 'core_casing', 'casing': T + 'core_casing', 'ember': T + 'core_crystal_dim'}, bowl())
write('block/core_lit.json', {'particle': T + 'core_casing', 'casing': T + 'core_casing', 'ember': T + 'core_crystal_lit'}, bowl())
write('item/core.json', {'particle': T + 'core_casing', 'casing': T + 'core_casing', 'ember': T + 'core_crystal_lit', 'fire': T + 'core_crystal_lit'}, bowl() + ball(9.5))
