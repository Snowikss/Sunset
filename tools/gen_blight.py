"""Textures, models and block states of the sick land beyond the Wall (game/BlightBlocks).
Run: python3 tools/gen_blight.py   (needs Pillow). With a path as argument also saves a preview sheet there."""
import json, math, os, random, sys
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld')
S = 32

def grid(seed, n):
    r = random.Random(seed)
    return [[r.random() for _ in range(n)] for _ in range(n)]

def field(seed, n):
    """Smooth noise that tiles over the texture."""
    g = grid(seed, n)
    def at(x, y):
        fx, fy = x * n / S, y * n / S
        i, j = int(fx), int(fy)
        a, b = fx - i, fy - j
        a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
        p = lambda u, v: g[v % n][u % n]
        return (p(i, j) * (1 - a) + p(i + 1, j) * a) * (1 - b) + (p(i, j + 1) * (1 - a) + p(i + 1, j + 1) * a) * b
    return at

def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))

def surface(ramp, seed, rough=0.16, big=4):
    a, b, r = field(seed, big), field(seed + 1, big * 2), random.Random(seed + 2)
    img = Image.new('RGBA', (S, S))
    px = img.load()
    for y in range(S):
        for x in range(S):
            v = a(x, y) * 0.55 + b(x, y) * 0.3 + r.random() * rough
            v = max(0, min(0.999, v)) * (len(ramp) - 1)
            i = int(v)
            t = round((v - i) * 3) / 3          # few steps: pixel art, not a photo
            px[x, y] = tuple(int(c) for c in mix(ramp[i], ramp[i + 1], t)) + (255,)
    return img

def put(img, x, y, c, k=1.0):
    px = img.load()
    o = px[x % S, y % S]
    px[x % S, y % S] = tuple(int(v) for v in mix(o, c, k)) + (255,)

def veins(img, seed, count, length, dark, glow):
    """Branching veins, a dark rim under a lit thread."""
    r = random.Random(seed)
    for _ in range(count):
        x, y, a = r.uniform(0, S), r.uniform(0, S), r.uniform(0, 6.28)
        path = []
        for _ in range(length):
            a += r.uniform(-0.55, 0.55)
            x += math.cos(a)
            y += math.sin(a)
            path.append((int(x) % S, int(y) % S))
            if r.random() < 0.09:
                bx, by, ba = x, y, a + r.choice((-1.1, 1.1))
                for _ in range(length // 3):
                    ba += r.uniform(-0.4, 0.4)
                    bx += math.cos(ba)
                    by += math.sin(ba)
                    path.append((int(bx) % S, int(by) % S))
        for q in path:
            put(img, q[0], q[1] + 1, dark, 0.7)
            put(img, q[0] + 1, q[1], dark, 0.45)
        for i, q in enumerate(path):
            put(img, q[0], q[1], glow, 0.35 + 0.4 * math.sin(i * 0.5) ** 2)
    return img

def blisters(img, seed, count, body, light):
    r = random.Random(seed)
    for _ in range(count):
        x, y, big = r.randrange(S), r.randrange(S), r.random() < 0.45
        w = 3 if big else 2
        for i in range(w):
            for j in range(w):
                if big and i in (0, 2) and j in (0, 2): continue
                put(img, x + i, y + j, body)
        put(img, x + (1 if big else 0), y, light)
        for i in range(w): put(img, x + i, y + w, (30, 28, 29), 0.6)
    return img

def straw(img, seed, count, colors):
    """Dead blades lying on the ground."""
    r = random.Random(seed)
    for _ in range(count):
        x, y, d, c = r.randrange(S), r.randrange(S), r.choice((-1, 0, 1)), r.choice(colors)
        for i in range(r.randrange(2, 5)):
            put(img, x + d * (i // 2), y - i, c, 0.85)
        put(img, x + 1, y, (36, 33, 34), 0.5)
    return img

def save(img, name):
    img.save(os.path.join(ROOT, 'textures', 'block', name + '.png'))

# Everything is ash, like ash_soil: Alex did not like it purple. Cracks are dark, the crust along them pale.
VEIN, RIM = (34, 31, 32), (74, 70, 71)
FLESH, PALE = (112, 106, 106), (146, 140, 138)
TOPS = {False: [(54, 50, 51), (72, 67, 67), (90, 84, 82), (108, 101, 96)], True: [(42, 39, 40), (56, 52, 53), (70, 66, 67), (88, 83, 83)]}
DIRT = {False: [(46, 42, 43), (62, 57, 57), (78, 72, 71)], True: [(38, 35, 36), (50, 46, 47), (64, 60, 60)]}
SAND = {False: [(104, 96, 96), (128, 118, 112), (148, 138, 128)], True: [(80, 76, 75), (98, 93, 91), (116, 110, 107)]}
ROCK = {False: [(70, 68, 68), (90, 87, 87), (110, 106, 105)], True: [(52, 50, 52), (68, 65, 67), (86, 82, 84)]}

def ground():
    for heavy in (False, True):
        h = '_heavy' if heavy else ''
        for v in range(3):
            t = surface(TOPS[heavy], 100 + v * 7 + heavy * 50)
            straw(t, 200 + v + heavy * 9, 26 if not heavy else 12, [(134, 122, 100), (118, 106, 94), (98, 92, 88)] if not heavy else [(100, 94, 90), (88, 82, 80)])
            veins(t, 300 + v + heavy * 9, (0, 0, 1)[v] if not heavy else (1, 3, 2)[v], 26 if not heavy else 22, RIM, VEIN)
            if heavy and v: blisters(t, 400 + v, 1 + v, FLESH, PALE)
            save(t, f'sick_soil_top{h}_{v}')
        d = blisters(veins(surface(DIRT[heavy], 500 + heavy), 510 + heavy, 1 + heavy, 12, RIM, VEIN), 520 + heavy, 1 + heavy, (88, 82, 82), (112, 106, 104))
        save(d, 'sick_soil' + h)
        side, top = d.copy(), Image.open(os.path.join(ROOT, 'textures', 'block', f'sick_soil_top{h}_0.png')).load()
        r, sp = random.Random(530 + heavy), side.load()
        for x in range(S):
            deep = 5 + r.randrange(4) + (r.randrange(9) if r.random() < 0.3 else 0)
            for y in range(deep): sp[x, y] = top[x, y]
            put(side, x, deep, (32, 30, 30), 0.6)
        save(side, 'sick_soil_side' + h)
        save(veins(surface(SAND[heavy], 600 + heavy, big=3), 610 + heavy, 1 + heavy * 2, 18, (84, 78, 76), VEIN), 'sick_sand' + h)
        save(veins(surface(ROCK[heavy], 700 + heavy, big=5), 710 + heavy, 2 + heavy * 2, 18, RIM, VEIN), 'sick_stone' + h)

def mixed():
    """What else lies on the ground: rubble and dead leaves."""
    for heavy in (False, True):
        h = '_heavy' if heavy else ''
        img = surface(DIRT[heavy], 540 + heavy)
        r = random.Random(541 + heavy)
        for _ in range(34):                  # stones, lit from above left
            x, y, w, t = r.randrange(S), r.randrange(S), r.choice((2, 3, 3, 4, 5)), r.choice(ROCK[heavy])
            for i in range(w):
                for j in range(max(2, w - 1)):
                    if w > 3 and i in (0, w - 1) and j in (0, w - 2): continue
                    k = 14 if i + j < w // 2 else -12 if i + j > w else 0
                    put(img, x + i, y + j, tuple(c + k for c in t))
            for i in range(w): put(img, x + i, y + max(2, w - 1), (30, 28, 29), 0.6)
        save(img, 'sick_rubble' + h)
        img = surface(DIRT[heavy], 560 + heavy)
        r = random.Random(561 + heavy)
        tones = [(92, 86, 82), (110, 102, 95), (76, 71, 69), (126, 116, 105)] if not heavy else [(74, 69, 67), (90, 84, 81), (60, 56, 56), (102, 95, 90)]
        for _ in range(95):
            x, y, c, d = r.randrange(S), r.randrange(S), r.choice(tones), r.choice((-1, 1))
            for i, j, k in ((0, 0, 0), (1, 0, 0), (d, 1, -8), (d + 1, 1, -8), (2, 0, 8)): put(img, x + i, y + j, tuple(v + k for v in c))
            put(img, x + 1, y + 2, (34, 31, 32), 0.5)
        save(img, 'sick_litter' + h)

def crown(v, seed):
    leaves = Image.new('RGBA', (S, S))
    px = leaves.load()
    r = random.Random(seed)
    ramp = [(46, 43, 43), (66, 62, 61), (88, 83, 81), (114, 108, 104)]
    if v: ramp = [tuple(c + 18 for c in t) for t in ramp]
    for _ in range(150 - v * 35):                     # curled leaves over holes
        x, y, c = r.randrange(S), r.randrange(S), r.choices(range(4), (3, 4, 3, 1))[0]
        for i, j, k in ((0, 0, 0), (1, 0, 0), (0, 1, -1), (1, 1, -1), (2, 1, -1)):
            if r.random() < 0.9: px[(x + i) % S, (y + j) % S] = ramp[max(0, c + k)] + (255,)
    for _ in range(26):                      # threads hanging through
        x, y = r.randrange(S), r.randrange(S)
        for i in range(r.randrange(3, 7)): px[x, (y + i) % S] = ((98, 92, 90) if i % 3 else (128, 121, 117)) + (255,)
    save(leaves, 'sick_leaves' + ('_pale' if v else ''))

def tree():
    bark = Image.new('RGBA', (S, S))
    px = bark.load()
    r, wob = random.Random(800), field(801, 4)
    tone = [r.random() for _ in range(S)]
    for y in range(S):
        for x in range(S):
            c = tone[int(x + wob(x, y) * 5) % S] * 0.75 + r.random() * 0.25
            px[x, y] = tuple(int(v) for v in mix((40, 37, 38), (92, 87, 86), round(c * 5) / 5)) + (255,)
    veins(bark, 805, 2, 24, (24, 22, 23), (22, 20, 21))
    blisters(bark, 806, 2, FLESH, PALE)
    save(bark, 'sick_log')
    end = Image.new('RGBA', (S, S))
    px = end.load()
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - 15.5, y - 15.5) + wob(x, y) * 3
            c = (46, 42, 43) if max(abs(x - 15.5), abs(y - 15.5)) > 13.5 else (118, 111, 107) if int(d) % 5 < 3 else (88, 82, 80)
            if d < 5: c = (40, 36, 37)
            px[x, y] = c + (255,)
    save(end, 'sick_log_end')
    for v, seed in enumerate((810, 811)): crown(v, seed)
    vine = Image.new('RGBA', (S, S))
    px = vine.load()
    r = random.Random(820)
    for x in (4, 10, 15, 21, 27):            # bare strings with a few leaves left
        w, xx = r.uniform(0, 6), x
        for y in range(S):
            xx = x + round(math.sin(y / S * 6.283 + w) * 1.6)
            px[xx % S, y] = ((60, 56, 56) if r.random() < 0.7 else (104, 98, 95)) + (255,)
            if r.random() < 0.22:
                for i, j in ((1, 0), (2, 0), (1, 1)) if r.random() < 0.5 else ((-1, 0), (-2, 0), (-1, 1)): px[(xx + i) % S, (y + j) % S] = r.choice(((84, 79, 77), (62, 58, 57), (108, 102, 99))) + (255,)
    save(vine, 'sick_vine')

def blade(px, x, y, h, bend, c0, c1, curl=True, size=S):
    a, xx = 0.0, float(x)
    for i in range(h):
        t = i / max(1, h - 1)
        xx += bend * t
        yy = y - i + (int((t - 0.7) * 6) if curl and t > 0.7 else 0)
        c = tuple(int(v) for v in mix(c0, c1, t)) + (255,)
        for w in range(2 if t < 0.55 else 1):
            if 0 <= int(xx) + w < S and 0 <= yy < size: px[int(xx) + w, yy] = c
    return int(xx), y - h

def plants():
    dark, dead, pus = (40, 37, 38), (130, 122, 112), (156, 148, 142)
    for v in range(2):                       # what grass turns into
        img = Image.new('RGBA', (S, S))
        r = random.Random(900 + v)
        for i in range(11): blade(img.load(), r.randrange(5, 26), 31, r.randrange(9, 22), r.uniform(-0.5, 0.5), dark, mix(dead, (96, 90, 88), r.random()))
        save(img, f'sick_grass_{v}')
    img = Image.new('RGBA', (S, S))          # a flower that hangs its head
    px = img.load()
    for x, h, b in ((14, 20, 0.45), (18, 13, -0.4), (12, 8, -0.3)):
        ex, ey = blade(px, x, 31, h, b, dark, (100, 94, 91), False)
        if h > 9:
            for i, j in ((0, 1), (1, 1), (2, 1), (0, 2), (1, 2), (2, 2), (1, 3), (0, 3), (1, 4)): px[min(31, ex + i), ey + j] = ((104, 97, 94) if j < 3 else (72, 67, 66)) + (255,)
            px[min(31, ex + 1), ey + 2] = pus + (255,)
    save(img, 'sick_flower')
    img = Image.new('RGBA', (S, S))          # the growth: bent thorns around swollen buds
    px = img.load()
    for x, h, b in ((9, 17, -0.45), (13, 25, -0.18), (17, 22, 0.35), (21, 14, 0.6), (15, 12, 0.1)):
        blade(px, x, 31, h, b, (32, 29, 30), (92, 86, 84), False)
    for x, y in ((11, 19), (19, 15), (15, 26)):
        for i in range(-2, 3):
            for j in range(-2, 3):
                if i * i + j * j <= 5: px[x + i, y + j] = ((142, 135, 130) if i + j < 0 else (104, 98, 95) if i + j < 3 else (66, 62, 61)) + (255,)
        px[x - 1, y - 1] = PALE + (255,)
    save(img, 'sick_growth')
    img = Image.new('RGBA', (S, S * 2))      # two blocks tall
    r = random.Random(950)
    for i in range(9): blade(img.load(), r.randrange(7, 24), 63, r.randrange(24, 56), r.uniform(-0.28, 0.28), dark, mix(dead, (102, 96, 92), r.random()), True, 64)
    save(img.crop((0, 0, S, S)), 'sick_tall_top')
    save(img.crop((0, S, S, S * 2)), 'sick_tall_bottom')

def dump(o, *p):
    with open(os.path.join(ROOT, *p), 'w') as f: f.write(json.dumps(o, indent=1) + '\n')

def tex(n): return 'fadedworld:block/' + n
def model(name, parent, textures, kind=None):
    m = {'parent': 'minecraft:block/' + parent}
    if kind: m['render_type'] = 'minecraft:' + kind
    m['textures'] = {k: tex(v) for k, v in textures.items()}
    dump(m, 'models', 'block', name + '.json')
def turned(name): return [{'model': tex(name), 'y': a} if a else {'model': tex(name)} for a in (0, 90, 180, 270)]

def models():
    soil, sand, stone = {}, {}, {}
    for heavy in (False, True):
        h, key = '_heavy' if heavy else '', 'heavy=' + str(heavy).lower()
        for v in range(3): model(f'sick_soil_top{h}_{v}', 'cube_bottom_top', {'top': f'sick_soil_top{h}_{v}', 'side': 'sick_soil_side' + h, 'bottom': 'sick_soil' + h})
        for n in ('sick_soil', 'sick_sand', 'sick_stone'): model(n + h, 'cube_all', {'all': n + h})
        side = {'side': 'sick_soil_side' + h, 'bottom': 'sick_soil' + h}
        for n in ('rubble', 'litter'): model(f'sick_{n}{h}', 'cube_bottom_top', {'top': f'sick_{n}{h}', **side})
        grassy = [m for v in range(3) for m in turned(f'sick_soil_top{h}_{v}')]
        for was in ('grass', 'podzol', 'mycelium', 'moss', 'dirt', 'coarse', 'rooted'):
            look = {'plain': grassy if was in ('grass', 'podzol', 'mycelium', 'moss') else turned('sick_soil' + h), 'bare': turned('sick_soil' + h),
                    'stone': turned('sick_stone' + h), 'rubble': turned('sick_rubble' + h), 'litter': turned('sick_litter' + h)}
            for l, m in look.items(): soil[f'{key},look={l},was={was}'] = m
        sand[key] = turned('sick_sand' + h)
        stone[key] = turned('sick_stone' + h)
    dump({'variants': soil}, 'blockstates', 'sick_soil.json')
    dump({'variants': sand}, 'blockstates', 'sick_sand.json')
    dump({'variants': stone}, 'blockstates', 'sick_stone.json')
    model('sick_log', 'cube_column', {'side': 'sick_log', 'end': 'sick_log_end'})
    model('sick_log_horizontal', 'cube_column_horizontal', {'side': 'sick_log', 'end': 'sick_log_end'})
    dump({'variants': {'axis=y': {'model': tex('sick_log')}, 'axis=z': {'model': tex('sick_log_horizontal'), 'x': 90},
                       'axis=x': {'model': tex('sick_log_horizontal'), 'x': 90, 'y': 90}}}, 'blockstates', 'sick_log.json')
    model('sick_leaves', 'cube_all', {'all': 'sick_leaves'}, 'cutout_mipped')
    model('sick_leaves_pale', 'cube_all', {'all': 'sick_leaves_pale'}, 'cutout_mipped')
    dump({'variants': {'': turned('sick_leaves') + turned('sick_leaves_pale')[:2]}}, 'blockstates', 'sick_leaves.json')
    both = {'north': {'uv': [16, 0, 0, 16], 'texture': '#vine'}, 'south': {'uv': [0, 0, 16, 16], 'texture': '#vine'}}
    dump({'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {'particle': tex('sick_vine'), 'vine': tex('sick_vine')},
          'elements': [{'from': [0, 0, 0.8], 'to': [16, 16, 0.8], 'shade': False, 'faces': both}]}, 'models', 'block', 'sick_vine.json')
    turn = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}}
    dump({'multipart': [{'when': {side: 'true'}, 'apply': {'model': tex('sick_vine'), **t}} for side, t in turn.items()]}, 'blockstates', 'sick_vine.json')
    for n in ('sick_grass_0', 'sick_grass_1', 'sick_flower', 'sick_growth', 'sick_tall_top', 'sick_tall_bottom'): model(n, 'cross', {'cross': n}, 'cutout')
    def box(a, b, t): return {'from': a, 'to': b, 'faces': {f: {'texture': t} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    dump({'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'all': tex('sick_leaves_pale'), 'particle': tex('sick_leaves_pale')},
          'elements': [box([2, 0, 3], [13, 8, 14], '#all'), box([5, 7, 5], [12, 12, 11], '#all')]}, 'models', 'block', 'sick_bush.json')
    dump({'parent': 'minecraft:block/block', 'textures': {'all': tex('sick_stone'), 'particle': tex('sick_stone')},
          'elements': [box([3, 0, 4], [8, 3, 8], '#all'), box([9, 0, 9], [12, 2, 13], '#all'), box([10, 0, 3], [12, 1, 5], '#all')]}, 'models', 'block', 'sick_pebbles.json')
    herb = {'was=nothing': {'model': tex('sick_growth')}, 'was=bush': turned('sick_bush'), 'was=pebbles': turned('sick_pebbles'),
            'was=tuft': [{'model': tex('sick_grass_0')}, {'model': tex('sick_grass_1')}]}
    for was in ('grass', 'fern', 'dead_bush'): herb['was=' + was] = [{'model': tex('sick_grass_0')}, {'model': tex('sick_grass_1')}]
    for was in ('dandelion', 'poppy', 'blue_orchid', 'allium', 'azure_bluet', 'red_tulip', 'orange_tulip', 'white_tulip', 'pink_tulip', 'oxeye_daisy', 'cornflower', 'lily'):
        herb['was=' + was] = {'model': tex('sick_flower')}
    dump({'variants': herb}, 'blockstates', 'sick_herb.json')
    dump({'variants': {'half=lower': {'model': tex('sick_tall_bottom')}, 'half=upper': {'model': tex('sick_tall_top')}}}, 'blockstates', 'sick_tall_herb.json')

def preview(path):
    """A patch of ground from above and every texture beside it."""
    t = lambda n: Image.open(os.path.join(ROOT, 'textures', 'block', n + '.png'))
    r = random.Random(5)
    sheet = Image.new('RGBA', (S * 20, S * 8), (110, 130, 150, 255))
    for x in range(12):
        for y in range(8):
            h = '_heavy' if x + r.uniform(-2, 2) > 6 else ''
            q = r.random()
            sheet.paste(t(('sick_stone' if q < 0.15 else 'sick_rubble' if q < 0.28 else 'sick_litter' if q < 0.45 else 'sick_soil' if q < 0.55 else 'sick_soil_top') + h + ('' if q < 0.55 else f'_{r.randrange(3)}')).rotate(90 * r.randrange(4)), (x * S, y * S))
    names = ['sick_soil_side', 'sick_soil_side_heavy', 'sick_soil', 'sick_soil_heavy', 'sick_sand', 'sick_sand_heavy', 'sick_stone', 'sick_stone_heavy', 'sick_log', 'sick_log_end',
             'sick_leaves', 'sick_grass_0', 'sick_grass_1', 'sick_flower', 'sick_growth', 'sick_tall_top', 'sick_leaves', 'sick_leaves', 'sick_log', 'sick_tall_bottom']
    for i, n in enumerate(names):
        im = t(n)
        sheet.paste(im, ((13 + i % 4 + i % 4 // 2) * S, (i // 4 + i // 8) * S), im)
    sheet.resize((S * 60, S * 24), Image.NEAREST).convert('RGB').save(path)

ground()
mixed()
tree()
plants()
models()
if len(sys.argv) > 1: preview(sys.argv[1])
