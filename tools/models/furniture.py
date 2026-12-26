"""Little furniture for small guests. The Keeper crafts it and puts it at home. Run: python3 tools/models/furniture.py (needs numpy and Pillow).

Every piece has a wood (8) and a cloth (6); planks and dyes in the hand change them in place."""
import json, os
from core import el
from folk import RES, tile
from village import MAIN, WOODS, T, W, L, dump, log
from PIL import Image, ImageDraw

CLOTHS = {'red': ((132, 40, 38), (168, 56, 50), (190, 78, 66)), 'gold': ((166, 116, 44), (206, 154, 66), (228, 184, 98)), 'green': ((66, 90, 54), (92, 120, 74), (118, 146, 94)),
          'blue': ((52, 74, 108), (74, 102, 142), (100, 130, 166)), 'pale': ((186, 174, 150), (214, 204, 182), (232, 224, 206)), 'pink': ((174, 104, 116), (208, 140, 148), (226, 170, 174))}
TRIM = {'red': 'gold', 'gold': 'pale', 'green': 'gold', 'blue': 'pale', 'pale': 'gold', 'pink': 'pale'}
C, G, M = '#cloth', '#trim', '#metal'


def stool():
    o = [el([3.5, 3, 3.5], [12.5, 4, 12.5], W), el([4, 4, 4], [12, 5, 12], C), el([3.7, 3.8, 3.7], [12.3, 4.3, 12.3], G)]
    for x in (4, 10.5):
        for z in (4, 10.5): o.append(el([x, 0, z], [x + 1.5, 3, z + 1.5], L))
    return o + [el([5.2, 1, 4.4], [10.8, 1.7, 5.1], L), el([5.2, 1, 10.9], [10.8, 1.7, 11.6], L)]


def armchair():
    o = [el([2, 1.5, 3], [14, 3.5, 13], W), el([3.75, 3.5, 2.6], [12.25, 5, 11], C), el([3.75, 3.4, 2.4], [12.25, 3.9, 2.8], G)]
    o += [el([2.5, 3.5, 11], [13.5, 13, 13.2], C), el([3.5, 13, 11.2], [12.5, 14.2, 13], C), el([2, 3.5, 12.8], [14, 12, 13.8], W)]
    for x in (1.5, 12.25): o += [el([x, 1.5, 2.8], [x + 2.25, 7, 12], C), el([x - .2, 7, 2.6], [x + 2.45, 7.7, 11.2], W), el([x + .4, 2.4, 2.5], [x + 1.85, 6.3, 2.8], G)]
    for x, z in ((2, 3.2), (12.5, 3.2), (2, 11.5), (12.5, 11.5)): o.append(el([x, 0, z], [x + 1.5, 1.5, z + 1.5], L))
    return o + [el([5, 5, 8.6], [11, 9.6, 10.4], G, ('x', -22.5, [8, 5, 10])), el([7.6, 10.6, 10.8], [8.4, 11.4, 11.1], G)]


def sofa():
    o = [el([0, 1.5, 3], [16, 3.5, 13], W), el([1.8, 3.5, 2.6], [7.9, 5, 11], C), el([8.1, 3.5, 2.6], [14.2, 5, 11], C), el([1.8, 3.4, 2.4], [14.2, 3.9, 2.8], G)]
    o += [el([.5, 3.5, 11], [15.5, 10.8, 13.2], C), el([0, 3.5, 12.8], [16, 10, 13.8], W), el([.2, 10.6, 11.4], [15.8, 11.4, 13.6], W), el([7.7, 4, 10.7], [8.3, 10.4, 11], G)]
    for x in (0, 14.2): o += [el([x, 1.5, 2.8], [x + 1.8, 7, 12], C), el([x, 7, 2.6], [x + 1.8, 7.7, 11.4], W)]
    for x in (.5, 14): o += [el([x, 0, z], [x + 1.5, 1.5, z + 1.5], L) for z in (3.2, 11.5)]
    return o + [el([2.2, 5, 8.4], [6, 8.8, 10], G, ('x', -22.5, [8, 5, 10])), el([10.4, 5, 8.4], [14, 8.4, 9.8], '#pale', ('x', -22.5, [8, 5, 10]))]


def tea_table():
    o = [el([1.5, 5, 1.5], [14.5, 6, 14.5], W), el([.8, 5.1, 3.5], [15.2, 5.9, 12.5], W), el([3.5, 5.1, .8], [12.5, 5.9, 15.2], W), el([7, 1, 7], [9, 5, 9], L), el([4, 0, 7], [12, 1, 9], L), el([7, 0, 4], [9, 1, 12], L)]
    o += [el([4, 6, 4], [12, 6.15, 12], C, faces='up north south east west'), el([4.6, 6.1, 4.6], [11.4, 6.25, 11.4], G, faces='up'), el([5.1, 6.15, 5.1], [10.9, 6.35, 10.9], C, faces='up')]
    # a teapot with steam-warm light inside, cups, a plate of biscuits
    o += [el([6.5, 6.3, 6.5], [9.5, 8.8, 9.5], '#pale'), el([7, 8.8, 7], [9, 9.3, 9], C), el([7.6, 9.3, 7.6], [8.4, 10, 8.4], M), el([9.5, 7, 7.6], [10.8, 7.7, 8.4], '#pale'), el([10.4, 7.5, 7.6], [11, 8.7, 8.4], '#pale'), el([5.5, 7, 7.7], [6.5, 8.3, 8.3], '#pale')]
    for x, z in ((3, 11), (11.5, 3), (12, 10.5)): o += [el([x - .4, 6, z - .4], [x + 1.9, 6.3, z + 1.9], G), el([x, 6.3, z], [x + 1.5, 7.6, z + 1.5], '#pale'), el([x + .2, 7.3, z + .2], [x + 1.3, 7.65, z + 1.3], '#soil', faces='up')]
    return o + [el([2.6, 6, 2.6], [5.8, 6.35, 5.8], '#pale'), el([3, 6.35, 3], [4.2, 6.9, 4.2], '#bread'), el([4.3, 6.35, 4], [5.5, 6.9, 5.2], '#bread'), el([3.4, 6.9, 3.6], [4.6, 7.4, 4.8], '#bread')]


def daybed():
    o = [el([2, 1.5, 0], [14, 2.5, 16], W), el([2.5, 2.5, .4], [13.5, 4, 15.4], '#pale'), el([2.2, 2.6, .2], [13.8, 4.4, 9.6], C), el([2.1, 2.5, 8.6], [13.9, 4.5, 9.9], G), el([4, 4, 11], [12, 5.4, 14.8], '#pale')]
    for x in (1.2, 13.3): o += log(x, 0, -.2, x + 1.5, 5, 1.3) + log(x, 0, 14.6, x + 1.5, 8.5, 16.1)
    o += [el([2.4, 2.5, 15], [13.6, 7.5, 15.8], W), el([2.4, 2.5, 0], [13.6, 4.2, .6], W)]
    return o + [el([5.5, 5, 12], [6.5, 5.9, 12.9], C), el([6, 4.4, 2.5], [10, 4.7, 6.5], G, faces='up north south east west'), el([1, 8.5, 14.4], [2.9, 9.4, 16.3], G), el([13.1, 8.5, 14.4], [15, 9.4, 16.3], G)]


def floor_lamp():
    o = [el([4.5, 0, 4.5], [11.5, 1, 11.5], L), el([5.5, 1, 5.5], [10.5, 1.8, 10.5], W), el([7.4, 1.8, 7.4], [8.6, 10, 8.6], L), el([6.7, 9, 6.7], [9.3, 12.6, 9.3], '#glow')]
    o += [el([3.2, 9.4, 3.2], [12.8, 10.4, 12.8], G, faces='north south east west'), el([3.8, 10.4, 3.8], [12.2, 12.4, 12.2], C), el([4.8, 12.4, 4.8], [11.2, 14.4, 11.2], C), el([5.8, 14.4, 5.8], [10.2, 15.2, 10.2], G), el([7.5, 15.2, 7.5], [8.5, 16, 8.5], M)]
    for x in (3.4, 6, 8.8, 11.6): o += [el([x, 8.6, 3], [x + .8, 9.5, 3.5], G), el([x, 8.6, 12.5], [x + .8, 9.5, 13], G)]
    return o + [el([11, 7, 7.9], [11.2, 9.6, 8.1], M), el([10.7, 6.3, 7.6], [11.5, 7, 8.4], G)]


def shelf():
    o = [el([1, 0, 8], [2, 15, 14], W), el([14, 0, 8], [15, 15, 14], W), el([2, 0, 13.2], [14, 15, 14], L)] + [el([1.5, y, 8.2], [14.5, y + .9, 14], W) for y in (.5, 5.2, 10)] + [el([.5, 14.8, 7.5], [15.5, 15.8, 14.4], W)]
    for i, (x, w, h, c) in enumerate(((2.3, 1.2, 3.2, C), (3.5, 1, 2.8, '#pale'), (4.5, 1.3, 3.4, '#blue'), (5.8, 1, 3, G), (9.5, 1.2, 3.1, '#leaf'), (10.7, 1.3, 3.5, C))): o.append(el([x, 6.1, 9.4], [x + w, 6.1 + h, 13], c))
    o += [el([12.3, 6.1, 9.8], [13.7, 7.6, 11.2], '#pale'), el([7.2, 6.1, 9.6], [9, 7.5, 11.4], '#clay'), el([7.7, 7.5, 10.1], [8.5, 9.4, 10.9], '#leaf'), el([7.2, 8.3, 10], [9, 9.2, 11], '#leaf')]
    o += [el([2.6, 10.9, 9.6], [4.6, 13.4, 11.6], '#glow'), el([2.9, 13.4, 9.9], [4.3, 14, 11.3], '#bread'), el([5.4, 10.9, 9.6], [7.4, 12.9, 11.6], '#red'), el([5.7, 12.9, 9.9], [7.1, 13.5, 11.3], '#bread'), el([9, 10.9, 10], [13, 13.8, 10.6], G), el([9.5, 11.3, 9.8], [12.5, 13.4, 10.1], '#blue')]
    return o + [el([2.4, 1.4, 8.8], [7.4, 4.4, 13], '#straw'), el([2.8, 4, 9.2], [7, 5, 12.6], C), el([8.6, 1.4, 8.8], [13.6, 4.4, 13], '#straw'), el([9, 4, 9.2], [13.2, 4.9, 12.6], '#pale')]


def rug():
    o = [el([0, 0, 1], [16, .5, 15], C), el([1, .4, 2], [15, .65, 14], G, faces='up'), el([1.8, .5, 2.8], [14.2, .75, 13.2], C, faces='up'), el([5, .6, 5], [11, .85, 11], G, faces='up'), el([6, .7, 6], [10, .95, 10], '#pale', faces='up')]
    return o + [el([x, 0, z], [x + 1, .35, z + 1], '#pale') for x in range(0, 16, 2) for z in (0, 15)]


def rocking_horse():
    o = [el([4, .6, 2], [5.2, 1.8, 14], W), el([10.8, .6, 2], [12, 1.8, 14], W)]
    for x in (4, 10.8): o += [el([x, 1.2, .4], [x + 1.2, 2.6, 2.4], W), el([x, 1.2, 13.6], [x + 1.2, 2.6, 15.6], W), el([x + .1, 0, 5], [x + 1.1, .8, 11], L), el([x + .1, 1.8, 4], [x + 1.1, 5, 5.4], L), el([x + .1, 1.8, 10.8], [x + 1.1, 5, 12.2], L)]
    o += [el([5, 4, 3.6], [11, 7.4, 12.6], W), el([4.7, 5, 6], [11.3, 7.9, 10.4], C), el([4.6, 5, 5.6], [11.4, 5.6, 10.8], G)]
    o += [el([6.3, 6.5, 2.6], [9.7, 12, 5.4], W), el([6, 10, -.6], [10, 13.4, 4.8], W), el([6.4, 9.6, -1.6], [9.6, 12, -.4], L), el([7.4, 9, 4.8], [8.6, 14.2, 6.4], '#straw'), el([6.3, 13.4, 3.2], [7.3, 14.8, 4.2], L), el([8.7, 13.4, 3.2], [9.7, 14.8, 4.2], L)]
    o += [el([5.8, 11.6, .8], [6.1, 12.5, 1.7], '#dark'), el([9.9, 11.6, .8], [10.2, 12.5, 1.7], '#dark'), el([5.9, 10.2, .6], [10.1, 10.8, 1.2], G), el([4, 10.3, 3.4], [12, 11.1, 4.2], L)]
    return o + [el([7.2, 4, 12.6], [8.8, 7.6, 13.8], '#straw')]


#        makes, ru, en, recipe rows, count
PIECES = {'stool': (stool, 'Табуреточка для гостей', 'Guest Stool', ['W', 'P', 'S'], 2), 'armchair': (armchair, 'Маленькое кресло', 'Little Armchair', ['W  ', 'WWP', 'S S'], 1), 'sofa': (sofa, 'Маленький диванчик', 'Little Sofa', ['W W', 'WWW', 'SPS'], 1),
          'tea_table': (tea_table, 'Чайный столик', 'Tea Table', ['BWB', 'PPP', ' S '], 1), 'daybed': (daybed, 'Лежанка для гостей', 'Guest Daybed', ['WWW', 'PPP'], 1), 'floor_lamp': (floor_lamp, 'Лампа с абажуром', 'Shaded Lamp', [' W ', 'WTW', ' S '], 1),
          'shelf': (shelf, 'Этажерка с мелочами', 'Shelf of Trifles', ['PWP', 'PBP', 'PPP'], 1), 'rug': (rug, 'Коврик', 'Little Rug', ['WWW', 'SWS'], 3), 'rocking_horse': (rocking_horse, 'Лошадка-качалка', 'Rocking Horse', ['P  ', 'PWP', 'S S'], 1)}
KEYS = {'W': {'tag': 'minecraft:wool'}, 'P': {'tag': 'minecraft:planks'}, 'S': {'item': 'minecraft:stick'}, 'B': {'item': 'minecraft:clay_ball'}, 'T': {'item': 'minecraft:torch'}}
COMMON = {'metal': 'village_metal', 'red': 'village_red', 'pale': 'village_pale', 'blue': 'village_blue', 'leaf': 'village_leaf', 'soil': 'village_soil', 'straw': 'nest_roof', 'glow': 'nest_glow', 'dark': 'nest_dark', 'bread': 'village_bread', 'clay': 'village_stone_clay'}


def choices():
    """The answers one can give the small ones (four) the Surveyor (a sun and a moon) and the Darkness (an eye and a bundle): carved wood, a golden rim, parchment. Two rows: calm and looked at."""
    signs = [['.......##', '......##.', '......##.', '.....##..', '##..##...', '.##.##...', '..###....', '..##.....', '.........'],
             ['##.....##', '.##...##.', '..##.##..', '...###...', '...###...', '..##.##..', '.##...##.', '##.....##', '.........'],
             ['....#....', '...##....', '...##....', '...##....', '...#####.', '.#######.', '.#######.', '..######.', '...####..'],
             ['.##...##.', '####.####', '#########', '#########', '.#######.', '..#####..', '...###...', '....#....', '.........'],
             ['....#....', '.#..#..#.', '...###...', '..#####..', '#########', '..#####..', '...###...', '.#..#..#.', '....#....'],
             ['...####..', '..###....', '.###.....', '.###.....', '.###.....', '.####...#', '..######.', '...####..', '.........'],
             ['.........', '...###...', '.##...##.', '#..###..#', '#..###..#', '#..###..#', '.##...##.', '...###...', '.........'],
             ['...#.#...', '....#....', '...###...', '..#####..', '.#######.', '.#######.', '.#######.', '..#####..', '.........']]
    ink = [(78, 118, 46), (150, 48, 36), (150, 92, 30), (176, 58, 66), (196, 120, 24), (62, 62, 112), (70, 74, 140), (128, 84, 44)]
    im = Image.new('RGBA', (192, 48))
    for row in (0, 1):
        for i, s in enumerate(signs):
            t = Image.new('RGBA', (24, 24)); d = ImageDraw.Draw(t)
            gold, wood, page = ((255, 214, 120), (96, 66, 40), (250, 232, 192)) if row else ((190, 142, 66), (66, 46, 32), (218, 198, 158))
            d.rectangle([1, 0, 22, 23], fill=(30, 20, 16)); d.rectangle([0, 1, 23, 22], fill=(30, 20, 16))
            d.rectangle([1, 1, 22, 22], fill=wood); d.rectangle([3, 3, 20, 20], fill=gold); d.rectangle([4, 4, 19, 19], fill=page)
            for x, y in ((2, 2), (21, 2), (2, 21), (21, 21)): d.point([x, y], fill=gold)
            for k in range(0, 14, 5): d.line([5 + k % 4, 6 + k, 16, 6 + k], fill=tuple(c - 10 for c in page))
            for y, line in enumerate(s):
                for x, ch in enumerate(line):
                    if ch == '#':
                        d.point([8 + x, 9 + y], fill=tuple(max(0, c - 110) for c in page))
                        d.point([7 + x, 8 + y], fill=ink[i])
            im.paste(t, (i * 24, row * 24))
    im.save(os.path.join(RES, 'textures', 'gui', 'choices.png'))


def build():
    for i, (k, c) in enumerate(CLOTHS.items()): tile(f'guest_cloth_{k}', c, 400 + i, 2, 2, .9)
    choices()
    for name, (make, ru, en, rows, count) in PIECES.items():
        id_ = 'guest_' + name
        parts = make()
        used = {f['texture'][1:] for e in parts for f in e['faces'].values()}
        tex = {'wood': T + 'village_wood_spruce', 'log': T + 'village_log_spruce', 'end': T + 'village_end_spruce', 'cloth': T + 'guest_cloth_red', 'trim': T + 'guest_cloth_gold', **{k: T + v for k, v in COMMON.items()}}
        tex = {k: v for k, v in tex.items() if k in used}
        tex['particle'] = T + 'village_wood_spruce'
        dump(f'assets/fadedworld/models/block/{id_}.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': tex, 'elements': parts})
        dump(f'assets/fadedworld/models/item/{id_}.json', {'parent': f'fadedworld:block/{id_}'})
        variants = {}
        woods = WOODS if used & {'wood', 'log', 'end'} else [None]
        for w in woods:
            for c in CLOTHS:
                over = {'cloth': T + 'guest_cloth_' + c, 'trim': T + 'guest_cloth_' + TRIM[c]}
                if w: over.update({k: T + f'village_{k}_{w}' for k in ('wood', 'log', 'end') if k in used})
                m = '_'.join(x for x in (id_, w, c) if x)
                dump(f'assets/fadedworld/models/block/guest/{m}.json', {'parent': f'fadedworld:block/{id_}', 'textures': over})
                for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)): variants[f'cloth={c},facing={f}' + (f',wood={w}' if w else '')] = {'model': f'fadedworld:block/guest/{m}', 'y': y}
        dump(f'assets/fadedworld/blockstates/{id_}.json', {'variants': variants})
        loot = json.load(open(os.path.join(MAIN, 'data/fadedworld/loot_tables/blocks/warm_nest.json')))
        loot['pools'][0]['entries'][0]['name'] = 'fadedworld:' + id_
        loot['pools'][0].pop('conditions', None)
        dump(f'data/fadedworld/loot_tables/blocks/{id_}.json', loot)
        dump(f'data/fadedworld/recipes/{id_}.json', {'type': 'minecraft:crafting_shaped', 'pattern': rows, 'key': {k: v for k, v in KEYS.items() if k in ''.join(rows)}, 'result': {'item': 'fadedworld:' + id_, 'count': count}})
    for lang, k in (('ru_ru', 1), ('en_us', 2)):
        p = os.path.join(MAIN, f'assets/fadedworld/lang/{lang}.json')
        d = json.load(open(p))
        d.update({f'block.fadedworld.guest_{n}': v[k] for n, v in PIECES.items()})
        json.dump(d, open(p, 'w'), ensure_ascii=False, indent=2)
        open(p, 'a').write('\n')
    p = os.path.join(MAIN, 'data/minecraft/tags/blocks/mineable/axe.json')
    d = json.load(open(p))
    d['values'] += [v for v in (f'fadedworld:guest_{n}' for n in PIECES) if v not in d['values']]
    json.dump(d, open(p, 'w'), indent=2)


if __name__ == '__main__': build()
