"""Things the small neighbours build, in their own size. SPOILERS: play first. Run: python3 tools/models/village.py (needs numpy and Pillow).

Every piece is one block model whose wood and stone come from what the Keeper gave (8 woods, 5 stones)."""
import json, os
from core import el
from folk import RES, tile

MAIN = os.path.join(RES, '..', '..')
WOODS = {'oak': ((112, 86, 50), (150, 120, 74), (176, 144, 92)), 'spruce': ((72, 50, 30), (104, 76, 46), (128, 96, 60)), 'birch': ((158, 140, 98), (190, 172, 124), (212, 196, 150)),
         'jungle': ((118, 80, 56), (154, 110, 80), (178, 132, 98)), 'acacia': ((132, 66, 36), (166, 90, 50), (188, 110, 64)), 'dark_oak': ((44, 28, 16), (68, 44, 24), (88, 60, 36)),
         'mangrove': ((86, 34, 34), (118, 50, 46), (140, 66, 58)), 'cherry': ((190, 134, 128), (222, 172, 164), (236, 196, 188))}
BARK = {'oak': ((70, 54, 34), (106, 84, 52)), 'spruce': ((38, 26, 14), (62, 42, 24)), 'birch': ((170, 170, 164), (222, 222, 214)), 'jungle': ((66, 52, 22), (92, 74, 32)),
        'acacia': ((84, 78, 70), (112, 104, 94)), 'dark_oak': ((38, 28, 14), (64, 50, 30)), 'mangrove': ((62, 44, 32), (92, 72, 48)), 'cherry': ((44, 26, 34), (70, 42, 54))}
STONES = {'cobble': ((92, 90, 88), (128, 126, 122), (156, 154, 150)), 'bricks': ((98, 98, 98), (126, 126, 124), (144, 144, 142)), 'deepslate': ((50, 50, 56), (76, 76, 84), (98, 98, 106)),
          'sand': ((190, 170, 122), (216, 198, 150), (230, 216, 174)), 'clay': ((112, 62, 48), (150, 88, 70), (176, 112, 92))}
ROWS = {'cobble': (4, 6), 'bricks': (4, 8), 'deepslate': (4, 8), 'sand': (6, 16), 'clay': (3, 6)}

T = 'fadedworld:block/'
COMMON = {'metal': 'village_metal', 'red': 'village_red', 'pale': 'village_pale', 'blue': 'village_blue', 'leaf': 'village_leaf', 'soil': 'village_soil', 'straw': 'nest_roof',
          'glow': 'nest_glow', 'dark': 'nest_dark', 'water': 'village_water', 'bread': 'village_bread', 'clay': 'village_stone_clay', 'mud': 'village_mud', 'ash': 'village_ash'}


def textures():
    for i, (k, c) in enumerate(WOODS.items()):
        tile(f'village_wood_{k}', c, 300 + i, 4, 0, .74)
        tile(f'village_log_{k}', BARK[k], 320 + i, 0, 0)
        tile(f'village_end_{k}', (c[1], c[2], c[1]), 340 + i, 3, 3, .86)
    for i, (k, c) in enumerate(STONES.items()): tile(f'village_stone_{k}', c, 360 + i, *ROWS[k], .72)
    tile('village_metal', ((58, 60, 70), (88, 92, 104), (122, 126, 138)), 380)
    tile('village_red', ((150, 44, 38), (188, 62, 50), (204, 84, 66)), 381)
    tile('village_pale', ((206, 194, 166), (228, 218, 194), (240, 234, 214)), 382)
    tile('village_blue', ((52, 84, 120), (74, 114, 156), (98, 140, 178)), 383)
    tile('village_leaf', ((52, 92, 40), (84, 134, 58), (122, 168, 82)), 384)
    tile('village_soil', ((58, 40, 28), (82, 58, 40), (98, 72, 50)), 385)
    tile('village_water', ((40, 74, 128), (62, 104, 164), (96, 140, 194)), 386)
    tile('village_mud', ((66, 48, 36), (96, 70, 50), (122, 92, 66)), 388)
    tile('village_ash', ((92, 86, 84), (128, 120, 116), (160, 150, 142)), 389)
    tile('village_bread', ((150, 92, 42), (198, 134, 66), (224, 172, 102)), 387)


W, L, E, S, M = '#wood', '#log', '#end', '#stone', '#metal'


def log(x0, y0, z0, x1, y1, z1, axis='y'):
    """A log: bark around, rings on the two cut sides."""
    cut = {'y': ('up', 'down'), 'x': ('west', 'east'), 'z': ('north', 'south')}[axis]
    return [el([x0, y0, z0], [x1, y1, z1], L, faces=' '.join(f for f in 'north south east west up down'.split() if f not in cut)), el([x0, y0, z0], [x1, y1, z1], E, faces=' '.join(cut))]


def mug(x, y, z): return [el([x, y, z], [x + 1.5, y + 1.75, z + 1.5], M), el([x + .25, y + 1.5, z + .25], [x + 1.25, y + 1.8, z + 1.25], '#dark', faces='up'), el([x + 1.5, y + .4, z + .5], [x + 2, y + 1.4, z + 1], M)]


def fire_pit():
    o = []
    for x, z, w, d, h in ((5, 1.2, 3, 2, 2.2), (8.3, 1, 3, 2.2, 1.8), (12.4, 3.6, 2.2, 3, 2.3), (12.8, 7.2, 2, 3, 1.8), (11, 11.6, 3, 2.2, 2.2), (7.4, 12.8, 3, 2, 1.8), (3.8, 12, 3, 2.2, 2.3),
                          (1.4, 8.8, 2.2, 3, 1.9), (1.2, 5.2, 2, 3, 2.3), (2.8, 2.8, 2.2, 2.2, 1.7), (11, 2.4, 2, 2, 1.6), (11.8, 10, 2, 2, 1.6)):
        o.append(el([x, 0, z], [x + w, h, z + d], S))
    o += [el([3, 0, 3], [13, .5, 13], '#dark'), el([5, .5, 5], [11, 1, 11], '#glow', faces='up')]
    for a in (45, -45): o += [{**q, 'rotation': {'axis': 'y', 'angle': a, 'origin': [8, 1, 8]}} for q in log(3.5, .6, 7, 12.5, 2.4, 9, 'x')]
    flame = lambda f, t, r: {'from': f, 'to': t, 'shade': False, 'rotation': {'axis': 'y', 'angle': r, 'origin': [8, 8, 8], 'rescale': True},
                             'faces': {k: {'uv': [0, 0, 16, 16], 'texture': '#fire'} for k in ('north', 'south')}}
    o += [flame([3.5, 1.5, 8], [12.5, 11, 8], 45), flame([3.5, 1.5, 8], [12.5, 11, 8], -45)]
    # a pot over the fire
    for z in (2.6, 12.4): o += [el([7.4, 0, z], [8.6, 14, z + 1.1], W)]
    o += [el([7.5, 13, 1.8], [8.5, 14, 14.4], W), el([7.8, 11, 7.8], [8.2, 13, 8.2], M), el([5.75, 7.5, 5.75], [10.25, 11, 10.25], M), el([6.25, 10.5, 6.25], [9.75, 11.1, 9.75], '#bread', faces='up')]
    return o


def stump():
    return log(4, 0, 4, 12, 5, 12) + [el([3, 0, 6], [4, 1.5, 9], L), el([12, 0, 7], [13.2, 1.2, 10], L), el([6, 0, 12], [8.5, 1.4, 13], L), el([10.5, 5, 9.5], [11.7, 6, 10.7], '#red'), el([10.8, 4.6, 9.8], [11.4, 5.2, 10.4], '#pale')]


def bench():
    return [el([.5, 4, 4.5], [15.5, 5, 7.75], W), el([.5, 4, 8.25], [15.5, 5, 11.5], W), el([1.5, 0, 5], [3, 4, 11], L), el([13, 0, 5], [14.5, 4, 11], L), el([2.5, 2, 7.5], [13.5, 3, 8.5], L),
            el([1, 5, 11], [2, 10, 12], W), el([14, 5, 11], [15, 10, 12], W), el([.5, 7, 11.2], [15.5, 9.5, 11.9], W)]


def table():
    o = [el([0, 7, 1.5], [16, 8, 14.5], W), el([1, 6, 3], [15, 7, 4], L), el([1, 6, 12], [15, 7, 13], L)]
    for x in (1.5, 13): o += [el([x, 0, 3], [x + 1.5, 7, 4.5], L), el([x, 0, 11.5], [x + 1.5, 7, 13], L), el([x + .25, 2, 4.5], [x + 1.25, 3, 11.5], L)]
    o += [el([0, 8, 5.5], [16, 8.15, 10.5], '#red', faces='up north south'), el([6, 8.15, 6.5], [10.5, 10, 9.2], '#bread'), el([6.5, 10, 6.9], [10, 10.5, 8.8], '#bread')]
    return o + mug(2, 8, 3) + mug(12.5, 8, 11.5) + mug(11.5, 8, 3.2) + [el([2.5, 8, 11], [5, 8.4, 13.5], '#pale')]


def well():
    o = [el([2, 0, 2], [14, 6, 4], S), el([2, 0, 12], [14, 6, 14], S), el([2, 0, 4], [4, 6, 12], S), el([12, 0, 4], [14, 6, 12], S), el([1.5, 5.5, 1.5], [14.5, 6.75, 4.25], S), el([1.5, 5.5, 11.75], [14.5, 6.75, 14.5], S),
         el([1.5, 5.5, 4.25], [4.25, 6.75, 11.75], S), el([11.75, 5.5, 4.25], [14.5, 6.75, 11.75], S), el([4, 3.5, 4], [12, 4, 12], '#water', faces='up')]
    o += [el([2, 6.75, 7.25], [3.5, 16, 8.75], L), el([12.5, 6.75, 7.25], [14, 16, 8.75], L), el([1, 12.5, 7.4], [15.5, 13.6, 8.6], W), el([15.5, 11, 7.6], [16, 13.2, 8.4], M)]
    o += [el([7.8, 9, 7.8], [8.2, 12.5, 8.2], '#pale'), el([6.6, 6.5, 6.6], [9.4, 9, 9.4], W), el([6.4, 8, 6.4], [9.6, 8.5, 9.6], M)]
    return o + [el([0, 15.5, 2.5], [16, 17, 13.5], '#straw'), el([.5, 17, 4.25], [15.5, 18.5, 11.75], '#straw'), el([.25, 18.5, 6.25], [15.75, 19.75, 9.75], '#straw'), el([0, 19.6, 7.4], [16, 20.4, 8.6], W)]


def steps():
    return [el([1, 0, 2], [7, .75, 7], S), el([9, 0, 1], [14, .6, 5.5], S), el([8.5, 0, 7.5], [15, .8, 13], S), el([2, 0, 9], [7, .65, 14.5], S), el([7.8, 0, 14], [10, .5, 15.8], S)]


def lamp():
    return [el([6, 0, 6], [10, 1.5, 10], S), el([7.2, 1.5, 7.2], [8.8, 17, 8.8], L), el([7.4, 15, 3], [8.6, 16.2, 7.2], L), el([7.4, 12.8, 5.6], [8.6, 14, 6.8], L), el([7.8, 13.5, 3.8], [8.2, 15, 4.2], M),
            el([6.2, 13, 2.2], [9.8, 13.6, 5.8], M), el([6.6, 9.8, 2.6], [9.4, 13, 5.4], '#glow'), el([6.2, 9.2, 2.2], [9.8, 9.8, 5.8], M), el([6.3, 9.8, 2.3], [6.9, 13, 2.9], M), el([9.1, 9.8, 2.3], [9.7, 13, 2.9], M),
            el([6.3, 9.8, 5.1], [6.9, 13, 5.7], M), el([9.1, 9.8, 5.1], [9.7, 13, 5.7], M)]


def forge():
    """An open shed with a hearth: wider than its block, the neighbouring places stay free."""
    o = [el([-5, 0, 0], [21, 1, 16], S)]
    for x in (-4.5, 18.5): o += [el([x, 1, .75], [x + 2, 19, 2.75], L), el([x, 1, 13], [x + 2, 19, 15], L), el([x + .25, 17.5, 2.75], [x + 1.75, 19, 13], L)]
    o += [el([-5.5, 18.5, .5], [21.5, 20, 2.5], W), el([-5.5, 18.5, 13.25], [21.5, 20, 15.25], W)]
    # the hearth and its chimney
    o += [el([2, 1, 6.5], [14, 6, 15], S), el([2, 6, 13], [14, 13, 15], S), el([2, 6, 7], [4, 13, 13], S), el([12, 6, 7], [14, 13, 13], S), el([1.5, 12.5, 6], [14.5, 14.5, 15.25], S), el([3.5, 14.5, 8], [12.5, 18, 15], S),
          el([5, 18, 9], [11, 27, 14.5], S), el([4.5, 26.5, 8.5], [11.5, 28, 15], S), el([4, 6, 7.5], [12, 7, 13], '#glow'), el([5, 7, 8.5], [7.5, 8.2, 11], '#dark'), el([8.5, 7, 9.5], [11, 8, 12], '#dark'),
          el([4, 2, 6.2], [12, 5, 6.6], '#dark'), el([4.5, 2.3, 6], [11.5, 4.5, 6.3], '#glow')]
    # the roof in steps, open around the chimney
    for y, z0, z1 in ((20, -1.5, 3.5), (21.5, 1.5, 6), (23, 4, 8.5)): o.append(el([-7, y, z0], [23, y + 1.5, z1], '#straw'))
    for y, z0, z1 in ((20, 13, 17.5), (21.5, 10, 14.5), (23, 8.5, 12)): o += [el([-7, y, z0], [5, y + 1.5, z1], '#straw'), el([11, y, z0], [23, y + 1.5, z1], '#straw')]
    o += [el([-7.5, 24.5, 7.5], [5, 25.5, 9.5], W), el([11, 24.5, 7.5], [23.5, 25.5, 9.5], W)]
    # tongs, a horseshoe, a bucket
    o += [el([14.2, 8, 8], [14.6, 12, 8.6], M), el([14.2, 8, 9.2], [14.6, 12, 9.8], M), el([14.2, 7.6, 11], [14.7, 10.5, 13], M), el([15, 1, 3], [18, 4.5, 6], W), el([14.8, 3.6, 2.8], [18.2, 4.2, 6.2], M), el([15.3, 4, 3.3], [17.7, 4.55, 5.7], '#water', faces='up')]
    return o


def oven():
    """A clay oven with bread in its mouth."""
    return [el([1, 0, 2], [15, 5, 15], S), el([.5, 4.5, 1.5], [15.5, 5.75, 15.5], S), el([2, 5.75, 4], [14, 11, 15], '#clay'), el([3, 11, 5], [13, 13, 14.5], '#clay'), el([4.5, 13, 6.5], [11.5, 14, 13.5], '#clay'),
            el([5, 5.75, 3.6], [11, 9.5, 4.2], '#dark'), el([5.6, 5.8, 3.5], [10.4, 6.8, 4.1], '#glow'), el([4.2, 5.75, 3.2], [5.2, 9.6, 4.4], S), el([10.8, 5.75, 3.2], [11.8, 9.6, 4.4], S), el([4.2, 9.4, 3.2], [11.8, 10.6, 4.4], S),
            el([8.5, 13.5, 10], [11, 21, 12.5], S), el([8.1, 20.5, 9.6], [11.4, 21.6, 12.9], S), el([6.8, 6.6, 3], [9.4, 7.8, 5], '#bread'), el([5, 1, 1.6], [11, 4, 2.2], '#dark')] + log(5.4, 1, 1.4, 7.4, 2.8, 5, 'z') + log(8.2, 1, 1.4, 10.4, 3, 5, 'z')


def counter():
    o = [el([.5, 0, 5], [15.5, 7, 14], W), el([0, 7, 4], [16, 8, 15], L), el([1.5, 1.2, 4.7], [7.5, 6, 5.2], L), el([8.5, 1.2, 4.7], [14.5, 6, 5.2], L), el([6.2, 3.2, 4.4], [6.9, 4.2, 5], M), el([9.1, 3.2, 4.4], [9.8, 4.2, 5], M)]
    o += [el([.5, 8, 13.6], [1.7, 19, 14.8], L), el([14.3, 8, 13.6], [15.5, 19, 14.8], L), el([.5, 17, 13.4], [15.5, 18.2, 14], W), el([1, 12.5, 11.5], [15, 13.3, 14.4], W)]
    # pans on hooks, jars on the shelf, a board with a loaf and a knife
    o += [el([3, 14, 13], [6, 17, 13.5], M), el([4.2, 16.6, 13], [4.8, 18.6, 13.4], M), el([7, 14.8, 13], [9.2, 17, 13.5], M), el([7.8, 16.6, 13], [8.4, 18.6, 13.4], M), el([11, 13.3, 12], [12.4, 15.4, 13.4], '#red'), el([13, 13.3, 12], [14.4, 14.9, 13.4], '#blue')]
    return o + [el([2, 8, 6], [8, 8.5, 11], W), el([3, 8.5, 7.2], [7, 10.3, 9.8], '#bread'), el([7.2, 8.5, 6.4], [7.6, 8.8, 9.6], M), el([10.5, 8, 6.5], [14, 10.6, 10], M), el([10.9, 10.4, 6.9], [13.6, 10.7, 9.6], '#leaf', faces='up')]


def anvil():
    return log(4, 0, 4, 12, 4.5, 12) + [el([5.5, 4.5, 6], [10.5, 5.5, 10], M), el([6.5, 5.5, 7], [9.5, 7, 9], M), el([4, 7, 6], [12, 9.25, 10], M), el([2, 7.75, 7], [4, 9.25, 9], M), el([12, 7.5, 6.5], [13.5, 9.25, 9.5], M),
            el([6, 9.25, 7.6], [11, 9.75, 8.4], '#glow'), el([9.5, 9.25, 4.5], [10.2, 9.9, 9.5], W, ('y', 22.5, [10, 9, 7])), el([8.8, 9.25, 4], [11, 10.8, 5.5], M, ('y', 22.5, [10, 9, 7]))]


def rack():
    o = [el([1, 0, 9], [2.5, 13, 10.5], L), el([13.5, 0, 9], [15, 13, 10.5], L), el([.5, 0, 6.5], [3, 1, 13], L), el([13, 0, 6.5], [15.5, 1, 13], L), el([1, 9.5, 8.4], [15, 10.7, 9.2], W), el([1, 3, 8.4], [15, 4.2, 9.2], W)]
    for x in (3.6, 6.4): o += [el([x, 2, 7.6], [x + 1, 10, 8.2], M), el([x + .3, 2, 7.5], [x + .7, 9.4, 8.3], '#glow', faces='north'), el([x - .7, 10, 7.4], [x + 1.7, 10.7, 8.4], '#bread'), el([x + .1, 10.7, 7.6], [x + .9, 12.6, 8.2], W)]
    # a small shield and a helmet on the post
    return o + [el([9, 4, 7.4], [12.8, 9, 8.2], '#red'), el([9.8, 3, 7.4], [12, 4, 8.2], '#red'), el([10.4, 5.8, 7], [11.4, 7, 7.5], M), el([12.6, 13, 8], [15.8, 15.2, 11.5], M), el([12.3, 12.8, 7.7], [16.1, 13.4, 11.8], '#bread')]


def woodpile():
    o = [el([.5, 0, 4], [1.5, 10, 12], W), el([14.5, 0, 4], [15.5, 10, 12], W)]
    for y, xs in ((0, (1.7, 4.9, 8.1, 11.3)), (3, (3.2, 6.4, 9.6)), (6, (4.8, 8))):
        for x in xs: o += log(x, y, 4.5 - (x % 1), x + 3, y + 3, 12 - (x % 1), 'z')
    return o + [el([10.6, 6, 7], [11.4, 12, 7.8], W, ('z', 22.5, [11, 6, 7])), el([9.2, 10.3, 6.8], [12.6, 12.6, 8], M, ('z', 22.5, [11, 6, 7]))]


def stall():
    o = [el([1, 0, 4], [15, 7, 12], W), el([.5, 7, 3], [15.5, 8, 13], L), el([1, 8, 11.5], [2.2, 19, 12.7], L), el([13.8, 8, 11.5], [15, 19, 12.7], L), el([1, 8, 3.3], [2.2, 17, 4.5], L), el([13.8, 8, 3.3], [15, 17, 4.5], L)]
    for i in range(8):
        c = '#red' if i % 2 == 0 else '#pale'
        x = i * 2
        o += [el([x, 18.5, 9], [x + 2, 19.5, 14], c), el([x, 17.5, 4.5], [x + 2, 18.5, 9.5], c), el([x, 16.5, 1], [x + 2, 17.5, 5], c), el([x, 15 if i % 2 else 14.5, .8], [x + 2, 16.6, 1.2], c)]
    o += [el([2, 8, 4], [6, 9.5, 8], '#straw'), el([2.4, 9, 4.4], [3.9, 10.6, 5.9], '#red'), el([4.1, 9, 5.8], [5.6, 10.5, 7.3], '#red'), el([2.6, 9, 6.3], [3.9, 10.3, 7.6], '#leaf'), el([7, 8, 4.5], [9.5, 9.6, 8.5], '#bread'), el([7, 8, 9], [9.5, 9.6, 11.5], '#bread')]
    return o + mug(11, 8, 4.5) + mug(11.5, 8, 7.5)


def garden():
    o = [el([1, 0, 1], [15, 2.5, 15], '#soil')]
    o += [el([.5, 0, .5], [15.5, 3, 1.5], W), el([.5, 0, 14.5], [15.5, 3, 15.5], W), el([.5, 0, 1.5], [1.5, 3, 14.5], W), el([14.5, 0, 1.5], [15.5, 3, 14.5], W)]
    for x in (.3, 14.2):
        for z in (.3, 14.2): o.append(el([x, 0, z], [x + 1.5, 4.5, z + 1.5], L))
    for i, (x, z) in enumerate((x, z) for z in (3.2, 7, 10.8) for x in (2.8, 6.2, 9.6, 12)):
        k = i % 4
        if k == 0: o += [el([x, 2.5, z], [x + 2.4, 4.6, z + 2.4], '#leaf'), el([x + .5, 4.6, z + .5], [x + 1.9, 5.3, z + 1.9], '#pale')]
        elif k == 1: o += [el([x + .8, 2.5, z + .8], [x + 1.4, 7, z + 1.4], '#leaf'), el([x + .2, 7, z + .2], [x + 2, 8.4, z + 2], '#red'), el([x + .7, 8.2, z + .7], [x + 1.5, 8.7, z + 1.5], '#glow')]
        elif k == 2: o += [el([x + .3, 2.5, z + .3], [x + 1.7, 3.3, z + 1.7], '#bread'), el([x + .6, 3.2, z + .6], [x + 1.4, 6, z + 1.4], '#leaf'), el([x, 4.6, z + .7], [x + 2, 5.4, z + 1.3], '#leaf')]
        else: o += [el([x + .5, 2.5, z + .8], [x + 1.1, 6.2, z + 1.4], '#leaf'), el([x, 6.2, z + .3], [x + 1.6, 7.6, z + 1.9], '#blue')]
    return o


def birdhouse():
    return log(7, 0, 7, 9, 13, 9) + [el([6, 0, 6], [10, 1, 10], L), el([4, 13, 4], [12, 14, 12], W), el([4.75, 14, 4.75], [11.25, 20, 11.25], W), el([6.9, 16, 4.5], [9.1, 18.2, 5], '#dark'), el([7.6, 14.9, 3], [8.4, 15.5, 4.8], L),
            el([3.5, 19.5, 3.5], [12.5, 21, 12.5], '#straw'), el([4.75, 21, 4], [11.25, 22.3, 12], '#straw'), el([6.5, 22.3, 4], [9.5, 23.3, 12], '#straw')]


def clothesline():
    o = [el([.5, 0, 7.4], [1.7, 15, 8.6], L), el([14.3, 0, 7.4], [15.5, 15, 8.6], L), el([0, 0, 6.5], [2.2, 1, 9.5], L), el([13.8, 0, 6.5], [16, 1, 9.5], L), el([1.7, 13.6, 7.85], [14.3, 13.95, 8.15], '#pale')]
    for x, w, h, c in ((2.4, 3.6, 6, '#red'), (6.6, 2.2, 8, '#blue'), (9.4, 4.2, 5.5, '#pale')): o += [el([x, 13.9 - h, 7.7], [x + w, 14, 8.3], c), el([x + .3, 13.2, 7.4], [x + .7, 14.6, 8.6], W), el([x + w - .7, 13.2, 7.4], [x + w - .3, 14.6, 8.6], W)]
    return o + [el([5, 0, 3], [10, 3, 6.5], '#straw'), el([5.5, 2.5, 3.4], [9.5, 3.8, 6.1], '#pale')]


def signpost():
    return log(7, 0, 7, 9, 17, 9) + [el([6, 0, 6], [10, 1, 10], S), el([3, 12.5, 6], [13, 15.5, 7], W, ('y', 22.5, [8, 13, 7])), el([1.8, 13.2, 6.1], [3, 14.8, 6.9], W, ('y', 22.5, [8, 13, 7])), el([4, 8, 6], [14, 11, 7], W, ('y', -22.5, [8, 9, 7])),
            el([14, 8.7, 6.1], [15.2, 10.3, 6.9], W, ('y', -22.5, [8, 9, 7])), el([4.5, 13.7, 5.9], [11, 14.3, 6.1], '#dark', ('y', 22.5, [8, 13, 7]), 'north'), el([6, 9.2, 5.9], [12.5, 9.8, 6.1], '#dark', ('y', -22.5, [8, 9, 7]), 'north'),
            el([6.4, 17, 6.4], [9.6, 18, 9.6], '#straw')]


def barrel():
    return [el([4, 0, 4], [12, 10, 12], W), el([3.5, 2, 3.5], [12.5, 8, 12.5], W), el([3.3, 2.4, 3.3], [12.7, 3.3, 12.7], M), el([3.3, 6.7, 3.3], [12.7, 7.6, 12.7], M), el([4.7, 9.6, 4.7], [11.3, 10.1, 11.3], '#water', faces='up'),
            el([7.6, 9, 6], [8.4, 14, 6.8], L, ('x', 22.5, [8, 10, 7])), el([13, 0, 9], [15.5, 3, 12], '#straw')]


def statue():
    """A tall somebody in a long coat, a light in the raised hand. They do not remember who it was."""
    o = [el([1, 0, 1], [15, 2, 15], S), el([2.5, 2, 2.5], [13.5, 4, 13.5], S)]
    o += [el([5, 4, 6], [7.6, 9, 10], S), el([8.4, 4, 6], [11, 9, 10], S), el([4.5, 8, 5.5], [11.5, 19, 10.5], S), el([4, 8, 5], [12, 10, 11], S), el([2.5, 10, 6.2], [4.5, 18.5, 9.4], S)]
    o += [el([5.2, 19, 5.2], [10.8, 25, 10.8], S), el([4.7, 21, 6], [11.3, 25.8, 11.3], S), el([5.2, 25.8, 6.5], [10.8, 26.6, 11], S), el([6, 20, 5], [10, 24, 5.3], '#dark'), el([6.7, 21.9, 4.8], [7.4, 22.9, 5.2], '#glow'), el([8.6, 21.9, 4.8], [9.3, 22.9, 5.2], '#glow')]
    o += [el([11.5, 15.5, 6.2], [13.7, 18.5, 9.4], S), el([11.7, 15.7, 1], [13.5, 17.7, 6.2], S), el([11.2, 13, .2], [14, 13.6, 3], M), el([11.5, 13.6, .5], [13.7, 16.4, 2.7], '#glow'), el([11.2, 16.4, .2], [14, 17, 3], M)]
    return o + [el([5, 4, 2.6], [7, 5.2, 4], '#leaf'), el([5.5, 5.2, 2.9], [6.5, 6.1, 3.8], '#red'), el([9.5, 4, 2.8], [11.5, 4.8, 4], '#leaf'), el([10, 4.8, 3], [11, 5.8, 3.8], '#blue')]


def chair():
    """A chair for somebody big, made by somebody small: every board from another place, one leg longer, a flame cut into the back."""
    o = [el([2, 0, 2], [4, 8, 4], L), el([12, 0, 2.3], [14, 8, 4.3], L), el([2, 0, 12], [4, 27, 14], L), el([12, 0, 12], [14, 25.5, 14], L), el([11.6, 0, 1.9], [14.4, .9, 4.7], S)]
    o += [el([1.5, 8, 1.5], [14.5, 9.25, 14.2], W), el([2.4, 9.25, 2.4], [13.6, 10.4, 12], '#red'), el([2, 9.1, 2], [5, 10.6, 5], '#pale', faces='up north west'), el([2.6, 3, 4], [3.4, 4, 12], W), el([12.6, 3.6, 4], [13.4, 4.6, 12], W), el([4, 4.4, 2.7], [12, 5.4, 3.5], W)]
    # the back: three boards, none of them straight, with a small burning heart
    o += [el([1.4, 13, 11.6], [14.6, 16.5, 12.6], W), el([1, 17.6, 11.7], [14.2, 21, 12.7], W), el([1.8, 21.8, 11.6], [14.9, 24.6, 12.6], W)]
    o += [el([6.4, 17.9, 11.3], [9.6, 20.2, 11.8], '#glow'), el([7.2, 20.2, 11.3], [8.9, 21.4, 11.8], '#glow'), el([7.8, 21.4, 11.3], [8.5, 22.4, 11.8], '#glow')]
    # arms, and things tied on for beauty
    o += [el([1.2, 13.4, 3], [3.6, 14.5, 12], W), el([12.4, 13.1, 3], [14.8, 14.2, 12], W), el([1.8, 9.2, 3], [3, 13.4, 4.2], L), el([13, 9.2, 3], [14.2, 13.1, 4.2], L)]
    return o + [el([1.7, 27, 11.7], [4.3, 28.4, 14.3], '#straw'), el([11.7, 25.5, 11.7], [14.3, 26.9, 14.3], '#blue'), el([4, 24.6, 12], [5.5, 26, 13], '#red'), el([9, 24.6, 12], [10.6, 26.3, 13], '#leaf')]


def board():
    """A notice board under a straw roof, full of scraps with drawings."""
    o = [el([.5, 0, 7.2], [2.3, 19, 9], L), el([13.7, 0, 7.2], [15.5, 18, 9], L), el([0, 0, 6.2], [2.8, 1, 10], S), el([13.2, 0, 6.2], [16, 1, 10], S), el([1.5, 5.5, 7.6], [14.5, 17, 8.6], W), el([1, 5, 7.2], [15, 6, 9], L), el([1, 16.4, 7.2], [15, 17.4, 9], L)]
    o += [el([-1.5, 18, 4.6], [17.5, 19.2, 11.6], '#straw'), el([-.8, 19.2, 6], [16.8, 20.3, 10.2], '#straw'), el([-1.2, 20.1, 7.4], [17.2, 20.9, 8.8], W)]
    notes = ((2.3, 11.4, 3.8, 4.4), (6.7, 12.4, 3, 3.5), (10.4, 10.8, 3.4, 4.9), (2.8, 6.6, 3, 3.8), (6.3, 6.5, 3.6, 5), (10.7, 6.5, 2.8, 3.4))
    for i, (x, y, w, h) in enumerate(notes):
        z = 7.25 + .08 * (i % 2)
        o += [el([x, y, z], [x + w, y + h, 7.6], '#pale'), el([x + w / 2 - .35, y + h - .8, z - .35], [x + w / 2 + .35, y + h - .1, z], ('#red', '#blue', '#glow')[i % 3])]
        # a tiny figure that has come to grief, each in its own way
        cx, t = x + w / 2, z - .06
        d = lambda a, b, c, e: el([a, b, t], [c, e, z], '#dark', faces='north')
        if i % 3 == 0: o += [d(cx - .4, y + h - 2, cx + .4, y + h - 1.2), d(cx - .2, y + 1.2, cx + .2, y + h - 2), d(cx - 1, y + 1.9, cx + 1, y + 2.2), d(x + .5, y + .5, x + w - .5, y + .8)]
        elif i % 3 == 1: o += [d(x + .5, y + .7, x + 1.3, y + 1.5), d(x + 1.3, y + .95, x + w - .5, y + 1.25), d(cx - .2, y + 1.9, cx + .2, y + 2.6)]
        else: o += [d(cx - .4, y + .7, cx + .4, y + 1.5), d(cx - .2, y + 1.5, cx + .2, y + 2.7), d(cx - 1, y + 2.6, cx - .2, y + 2.9), d(cx + .2, y + 2.6, cx + 1, y + 2.9)]
    return o + [el([13.2, 1, 5], [14.8, 3.8, 6.6], '#pale'), el([13.7, 3.8, 5.5], [14.3, 4.9, 6.1], '#glow')]


def mud_keeper():
    """Somebody big and dear, from memory, out of mud. The nose was done last."""
    m = '#mud'
    o = [el([1.5, 0, 2], [14.5, 1.4, 14.5], m), el([3, 1.4, 3.5], [13, 2.3, 13], m), el([4.2, 2.3, 6], [7.4, 8.4, 10], m), el([8.5, 2.3, 5.6], [11.6, 8, 9.8], m), el([4, 2.3, 4.6], [7.4, 3.7, 6.4], m), el([8.6, 2.3, 4], [11.9, 3.7, 6], m)]
    o += [el([3.6, 8, 5.4], [12.2, 17, 11], m), el([3.2, 9, 5], [12.6, 12.4, 11.4], m), el([1.2, 9.6, 6.4], [3.8, 16.4, 9.4], m)]
    # the right hand is raised: it waves
    o += [el([12, 14, 6.4], [14.6, 17, 9.2], m), el([12.6, 16.6, 6.6], [15, 23.4, 9], m), el([12.2, 23, 6.4], [15.4, 25.6, 9.2], m)]
    o += [el([3.6, 17, 4.2], [12.4, 24.6, 12], m), el([4.2, 24.6, 5], [11.6, 25.8, 11.4], m), el([6.8, 19.4, 2], [9.2, 21.8, 4.4], m), el([4.8, 21.2, 3.8], [6.4, 23, 4.4], '#pale'), el([9.4, 21.5, 3.8], [11.4, 23.6, 4.4], '#pale'), el([5.4, 21.5, 3.5], [6.1, 22.3, 4], '#dark'), el([10.2, 22.1, 3.5], [11, 22.9, 4], '#dark')]
    o += [el([5.2, 18.1, 3.9], [10.8, 18.7, 4.4], '#dark', faces='north'), el([10.2, 18.5, 3.9], [11, 19.3, 4.4], '#dark', faces='north')]
    # straw for hair, a flower, a button
    o += [el([3.2, 25.2, 4.4], [12.8, 26.6, 12.2], '#straw'), el([5, 26.6, 6], [7, 28.4, 8], '#straw'), el([8.5, 26.6, 7], [10, 27.9, 9], '#straw'), el([11.6, 25.6, 4], [12.6, 28, 5], '#leaf'), el([11, 27.6, 3.4], [13.2, 29.4, 5.6], '#red')]
    return o + [el([7.4, 14, 4.9], [8.8, 15.4, 5.5], '#glow'), el([7.4, 10.4, 4.6], [8.8, 11.8, 5.1], '#blue'), el([1.8, 1.4, 3], [3, 2.2, 4.4], m), el([13, 1.4, 10], [14.2, 2.4, 11.6], m)]


def mound():
    """A little heap of ash with a carrot, a candle and a crooked stick."""
    o = [el([1, 0, 2.5], [15, 1.6, 13.5], '#ash'), el([2.4, 1.6, 3.6], [13.6, 3, 12.4], '#ash'), el([4, 3, 5], [12, 4.2, 11], '#ash'), el([2.4, 0, 1.2], [8, 1, 3], '#ash'), el([9, 0, 13], [13.6, 1.1, 15], '#ash')]
    o += [el([7.3, 4, 10.2], [8.7, 15, 11.6], L), el([4, 10.6, 10.4], [12.2, 12, 11.4], L), el([4.4, 9.2, 9.9], [5.4, 11.4, 10.4], '#red'), el([7, 11.8, 10], [9, 12.5, 11.8], '#pale')]
    o += [el([10.4, 3, 4.6], [12, 6, 6.2], '#pale'), el([10.9, 6, 5.1], [11.5, 7.3, 5.7], '#glow'), el([3.6, 3, 4.8], [4.8, 3.9, 8.6], '#bread'), el([3.9, 3.2, 3.6], [4.5, 3.8, 4.8], '#bread'), el([3.4, 3.1, 8.6], [5, 4, 9.8], '#leaf')]
    return o + [el([7, 4.2, 6], [8, 5, 7], '#blue'), el([6, 4.2, 7.4], [7, 5, 8.4], '#red')]


#        makes, depends on wood, on stone, ru, en
PIECES = {'fire_pit': (fire_pit, 0, 1, 'Костёр с котелком', 'Campfire with a Pot'), 'stump': (stump, 1, 0, 'Пенёк', 'Stump Seat'), 'bench': (bench, 1, 0, 'Лавочка', 'Little Bench'), 'table': (table, 1, 0, 'Маленький стол', 'Little Table'),
          'well': (well, 1, 1, 'Маленький колодец', 'Little Well'), 'steps': (steps, 0, 1, 'Каменные следки', 'Stepping Stones'), 'lamp': (lamp, 1, 0, 'Фонарик на столбе', 'Little Lamp Post'), 'forge': (forge, 1, 1, 'Маленькая кузня', 'Little Forge'),
          'anvil': (anvil, 1, 0, 'Маленькая наковальня', 'Little Anvil'), 'rack': (rack, 1, 0, 'Стойка с мечами', 'Little Sword Rack'), 'woodpile': (woodpile, 1, 0, 'Поленница', 'Woodpile'), 'stall': (stall, 1, 0, 'Прилавок', 'Little Stall'),
          'garden': (garden, 1, 0, 'Грядка', 'Garden Bed'), 'birdhouse': (birdhouse, 1, 0, 'Птичий домик', 'Birdhouse'), 'clothesline': (clothesline, 1, 0, 'Бельевая верёвка', 'Clothesline'), 'signpost': (signpost, 1, 0, 'Указатель', 'Signpost'),
          'oven': (oven, 0, 1, 'Маленькая печь', 'Little Oven'), 'counter': (counter, 1, 0, 'Кухонный столик', 'Kitchen Counter'), 'barrel': (barrel, 1, 0, 'Бочонок', 'Little Barrel'), 'statue': (statue, 0, 1, 'Каменная фигура', 'Stone Figure'),
          'chair': (chair, 1, 0, 'Большой стул', 'Big Chair'), 'board': (board, 1, 0, 'Доска «Как это вышло»', 'Board of Odd Ends'), 'mud_keeper': (mud_keeper, 0, 0, 'Глиняный Хранитель', 'Mud Keeper'), 'mound': (mound, 0, 0, 'Горка золы', 'Heap of Ash')}


def dump(path, o):
    path = os.path.join(MAIN, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(o, open(path, 'w'), separators=(',', ':'))


def build():
    textures()
    for name, (make, wood, stone, ru, en) in PIECES.items():
        id_ = 'village_' + name
        parts = make()
        for e in parts:
            for q in e['from'] + e['to']: assert -16 <= q <= 32, (name, e)
        used = {f['texture'][1:] for e in parts for f in e['faces'].values()}
        tex = {'wood': T + 'village_wood_spruce', 'log': T + 'village_log_spruce', 'end': T + 'village_end_spruce', 'stone': T + 'village_stone_cobble', 'fire': 'minecraft:block/campfire_fire', **{k: T + v for k, v in COMMON.items()}}
        tex = {k: v for k, v in tex.items() if k in used}
        tex['particle'] = T + ('village_wood_spruce' if wood else 'village_stone_cobble')
        dump(f'assets/fadedworld/models/block/{id_}.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': tex, 'elements': parts})
        big = max(max(e['to']) for e in parts) > 17
        dump(f'assets/fadedworld/models/item/{id_}.json', {'parent': f'fadedworld:block/{id_}', **({'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [.42] * 3}}} if big else {})})
        variants = {}
        for w in WOODS if wood else [None]:
            for s in STONES if stone else [None]:
                m, over, key = id_, {}, []
                if w: m += '_' + w; key.append(f'wood={w}'); over.update({k: T + f'village_{k}_{w}' for k in ('wood', 'log', 'end') if k in used}); over['particle'] = T + 'village_wood_' + w
                if s: m += '_' + s; key.append(f'stone={s}'); over.update({'stone': T + f'village_stone_{s}'}); over.setdefault('particle', T + 'village_stone_' + s)
                dump(f'assets/fadedworld/models/block/village/{m}.json', {'parent': f'fadedworld:block/{id_}', 'textures': over})
                for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)): variants[','.join([f'facing={f}'] + sorted(key))] = {'model': f'fadedworld:block/village/{m}', 'y': y}
        dump(f'assets/fadedworld/blockstates/{id_}.json', {'variants': variants})
        loot = json.load(open(os.path.join(MAIN, 'data/fadedworld/loot_tables/blocks/warm_nest.json')))
        loot['pools'][0]['entries'][0]['name'] = 'fadedworld:' + id_
        loot['pools'][0].pop('conditions', None)
        dump(f'data/fadedworld/loot_tables/blocks/{id_}.json', loot)
    for lang, k in (('ru_ru', 3), ('en_us', 4)):
        p = os.path.join(MAIN, f'assets/fadedworld/lang/{lang}.json')
        d = json.load(open(p))
        d.update({f'block.fadedworld.village_{n}': v[k] for n, v in PIECES.items()})
        json.dump(d, open(p, 'w'), ensure_ascii=False, indent=2)
        open(p, 'a').write('\n')
    p = os.path.join(MAIN, 'data/minecraft/tags/blocks/mineable/axe.json')
    d = json.load(open(p))
    d['values'] += [v for v in (f'fadedworld:village_{n}' for n in PIECES) if v not in d['values']]
    json.dump(d, open(p, 'w'), indent=2)


if __name__ == '__main__': build()
