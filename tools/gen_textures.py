"""Generates the placeholder textures of the prototype (procedural pixel art).
Run: python3 tools/gen_textures.py   (needs Pillow). Replace with hand-made art later."""
import os, random, math
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'mod', 'src', 'main', 'resources', 'assets', 'fadedworld', 'textures')
R = random.Random(1337)

def save(img, *path):
    p = os.path.join(ROOT, *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)

def clamp(v): return max(0, min(255, int(v)))

def noisy(size, base, var, alpha=255, seed=0):
    r = random.Random(seed)
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            n = r.uniform(-var, var)
            px[x, y] = (clamp(base[0] + n), clamp(base[1] + n), clamp(base[2] + n * 1.2), alpha)
    return img

def veins(img, color, count, seed, length=10):
    r = random.Random(seed)
    px = img.load(); s = img.size[0]
    for _ in range(count):
        x, y = r.randrange(s), r.randrange(s)
        for _ in range(length):
            px[x % s, y % s] = color
            x += r.choice((-1, 0, 1)); y += r.choice((-1, 0, 1, 1))
    return img

def specks(img, color, count, seed):
    r = random.Random(seed); px = img.load(); s = img.size[0]
    for _ in range(count):
        x, y = r.randrange(s), r.randrange(s)
        px[x, y] = color
        if r.random() < .5: px[(x + 1) % s, y] = color
    return img

# ---- Darkness blocks (32x32) -------------------------------------------------
shaded = veins(noisy(32, (38, 36, 44), 10, seed=1), (70, 52, 96, 255), 7, 2, 14)
save(shaded, 'block', 'shaded_stone.png')
ash = specks(noisy(32, (52, 48, 50), 12, seed=3), (90, 86, 88, 255), 40, 4)
save(ash, 'block', 'ash_soil.png')
top = veins(noisy(32, (28, 30, 34), 9, seed=5), (60, 44, 84, 255), 10, 6, 8)
save(top, 'block', 'gloom_grass_top.png')
side = ash.copy(); sp = side.load(); tp = top.load()
for x in range(32):
    h = 6 + R.randrange(5)
    for y in range(h): sp[x, y] = tp[x, y]
save(side, 'block', 'gloom_grass_side.png')

def ore(base_img, color, seed, glow=None):
    img = base_img.copy(); px = img.load(); r = random.Random(seed)
    for _ in range(6):
        cx, cy = r.randrange(4, 28), r.randrange(4, 28)
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if dx * dx + dy * dy <= 4 and r.random() < .8:
                    c = color if r.random() < .7 else (glow or color)
                    px[(cx + dx) % 32, (cy + dy) % 32] = c
    return img

save(ore(shaded, (12, 8, 18, 255), 7, (120, 70, 170, 255)), 'block', 'dark_ore.png')
stone = noisy(32, (122, 122, 122), 14, seed=8)
save(ore(stone, (255, 214, 120, 255), 9, (255, 248, 210, 255)), 'block', 'light_ore.png')

lb = Image.new('RGBA', (32, 32)); px = lb.load()
for y in range(32):
    for x in range(32):
        d = math.hypot(x - 15.5, y - 15.5) / 22
        border = x in (0, 31) or y in (0, 31)
        c = (200, 150, 60) if border else (clamp(255 - d * 40 + R.uniform(-8, 8)), clamp(222 - d * 60 + R.uniform(-8, 8)), clamp(140 - d * 80))
        px[x, y] = (*c, 255)
save(lb, 'block', 'light_block.png')

# ---- Core (32x32): basalt casing + crystal ------------------------------------
casing = veins(noisy(32, (34, 30, 30), 10, seed=10), (20, 16, 16, 255), 8, 11, 12)
for i in range(32):
    casing.load()[i, 0] = casing.load()[i, 31] = (58, 50, 46, 255)
save(casing, 'block', 'core_casing.png')

def crystal(lit):
    img = Image.new('RGBA', (32, 32)); px = img.load()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5) / 22
            if lit:
                c = (255 - d * 60, 200 - d * 140, 80 - d * 70)
            else:
                c = (90 - d * 40, 62 - d * 40, 58 - d * 40)
            n = R.uniform(-10, 10)
            px[x, y] = (clamp(c[0] + n), clamp(c[1] + n), clamp(c[2] + n), 255)
    veins(img, (255, 250, 200, 255) if lit else (130, 70, 40, 255), 5, 12 if lit else 13, 9)
    return img
save(crystal(False), 'block', 'core_crystal_dim.png')
save(crystal(True), 'block', 'core_crystal_lit.png')

beacon = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = beacon.load()
for y in range(16):
    for x in range(16):
        if 4 <= x <= 11:
            if y in (0, 1) or y >= 13 or x in (4, 11): px[x, y] = (70, 60, 40, 255)
            else: px[x, y] = (255, clamp(220 - abs(x - 7.5) * 12), 120, 255)
save(beacon, 'block', 'light_beacon.png')

# ---- Items (16x16) -----------------------------------------------------------
def shard(color, edge, seed):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load(); r = random.Random(seed)
    pts = [(8, 1), (12, 6), (10, 14), (5, 12), (4, 5)]
    for y in range(16):
        for x in range(16):
            inside = True
            for i in range(len(pts)):
                (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % len(pts)]
                if (x2 - x1) * (y - y1) - (y2 - y1) * (x - x1) < 0: inside = False
            if inside:
                n = r.uniform(-20, 20)
                px[x, y] = (clamp(color[0] + n), clamp(color[1] + n), clamp(color[2] + n), 255)
    for (x, y) in pts: px[x, y] = edge
    return img
save(shard((255, 210, 110), (255, 250, 220, 255), 20), 'item', 'light_shard.png')
save(shard((50, 30, 70), (140, 90, 200, 255), 21), 'item', 'dark_shard.png')
save(shard((230, 90, 30), (255, 200, 80, 255), 22), 'item', 'smoldering_ember.png')

def lantern(glass, frame):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load()
    for x in range(6, 10): px[x, 1] = frame
    px[7, 0] = px[8, 0] = frame
    for y in range(3, 14):
        for x in range(4, 12):
            if y in (3, 13) or x in (4, 11): px[x, y] = frame
            else:
                k = 1 - abs(x - 7.5) / 5
                px[x, y] = (clamp(glass[0] * (0.7 + .3 * k)), clamp(glass[1] * (0.7 + .3 * k)), clamp(glass[2] * (0.7 + .3 * k)), 255)
    for x in range(5, 11): px[x, 2] = frame
    return img
save(lantern((255, 225, 140), (90, 70, 40, 255)), 'item', 'light_lantern.png')
save(lantern((70, 40, 110), (25, 20, 30, 255)), 'item', 'dark_lantern.png')

blade = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = blade.load()
for i in range(2, 13):
    px[i, 15 - i] = (60, 40, 90, 255); px[i + 1, 15 - i] = (25, 15, 35, 255)
    if i % 3 == 0: px[i, 14 - i] = (150, 90, 210, 255)
for i in range(1, 5): px[i, 15 - i + 1 if i < 4 else 12] = (70, 50, 40, 255)
px[2, 11] = px[3, 12] = px[4, 11] = px[3, 10] = (110, 90, 120, 255)
save(blade, 'item', 'dark_blade.png')

# ---- Entities (64x64) --------------------------------------------------------
def body_tex(base, var, alpha, seed):
    img = noisy(64, base, var, alpha, seed)
    return veins(img, (base[0] + 20, base[1] + 10, base[2] + 30, alpha), 30, seed + 1, 6)

wh = body_tex((14, 12, 18), 6, 215, 30)
save(wh, 'entity', 'whisperer.png')
eyes = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); e = eyes.load()
for (x, y) in ((7, 10), (10, 10)): e[x, y] = (230, 230, 255, 255)
save(eyes, 'entity', 'whisperer_eyes.png')

wp = body_tex((60, 56, 52), 10, 255, 40); p = wp.load()
for x in range(0, 18):           # hair veil
    for y in range(36, 51):
        p[x, y] = (clamp(18 + R.uniform(-6, 6)), clamp(16 + R.uniform(-6, 6)), clamp(16 + R.uniform(-6, 6)), 255)
for x in range(20, 38):
    for y in range(36, 53):
        p[x, y] = (clamp(16 + R.uniform(-6, 6)), clamp(14 + R.uniform(-6, 6)), clamp(14 + R.uniform(-6, 6)), 255)
for x in range(7, 14):           # pale face with dark tear streaks
    for y in range(7, 16):
        p[x, y] = (clamp(170 + R.uniform(-10, 10)), clamp(162 + R.uniform(-10, 10)), clamp(150 + R.uniform(-10, 10)), 255)
for (x, y0) in ((9, 11), (12, 11)):
    for y in range(y0, 16): p[x, y] = (30, 20, 20, 255)
save(wp, 'entity', 'weeper.png')
eyes = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); e = eyes.load()
for (x, y) in ((9, 10), (12, 10)): e[x, y] = (255, 240, 230, 255)
save(eyes, 'entity', 'weeper_eyes.png')
print('textures written to', os.path.abspath(ROOT))

# ---- Shadow trap and Distiller (added in step 2) ------------------------------
trap_side = Image.new('RGBA', (32, 32)); px = trap_side.load()
for y in range(32):
    for x in range(32):
        bar = x % 8 in (0, 1) or y in (0, 1, 30, 31)
        px[x, y] = (60, 58, 66, 255) if bar else (clamp(10 + R.uniform(0, 8)), clamp(8 + R.uniform(0, 6)), clamp(16 + R.uniform(0, 10)), 255)
save(trap_side, 'block', 'shadow_trap_side.png')
trap_top = trap_side.copy(); px = trap_top.load()
for y in range(10, 22):
    for x in range(10, 22):
        if math.hypot(x - 15.5, y - 15.5) < 6: px[x, y] = (40, 20, 60, 255) if (x + y) % 3 else (110, 60, 160, 255)
save(trap_top, 'block', 'shadow_trap_top.png')
dist_side = noisy(32, (70, 66, 74), 10, seed=50); px = dist_side.load()
for y in range(8, 26):
    for x in range(6, 26):
        left = x < 16
        px[x, y] = (40, 25, 70, 255) if left else (230, 190, 100, 255)
        if x in (6, 25, 15, 16) or y in (8, 25): px[x, y] = (30, 28, 34, 255)
save(dist_side, 'block', 'distiller_side.png')
dist_top = noisy(32, (60, 56, 64), 8, seed=51); px = dist_top.load()
for y in range(32):
    for x in range(32):
        if math.hypot(x - 15.5, y - 15.5) < 7: px[x, y] = (150, 120, 190, 255) if x < 16 else (255, 220, 140, 255)
save(dist_top, 'block', 'distiller_top.png')

# ---- Hearth (step 3) ----------------------------------------------------------
h_side = noisy(32, (92, 84, 80), 12, seed=60); px = h_side.load()
for y in range(32):
    for x in range(32):
        if y % 8 in (0,) or (x + (8 if (y // 8) % 2 else 0)) % 16 == 0: px[x, y] = (50, 44, 42, 255)
for y in range(18, 30):
    for x in range(8, 24):
        k = (y - 18) / 12
        px[x, y] = (255, clamp(120 + 100 * k + R.uniform(-20, 20)), clamp(30 + 40 * k), 255)
save(h_side, 'block', 'hearth_side.png')
h_top = noisy(32, (60, 50, 44), 10, seed=61); px = h_top.load()
for y in range(32):
    for x in range(32):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < 10: px[x, y] = (255, clamp(220 - d * 12 + R.uniform(-20, 20)), clamp(90 - d * 6), 255)
save(h_top, 'block', 'hearth_top.png')

# ---- Step 4: Core Key, relics, Ember Forge, Watchtower --------------------------
def pixels(rows, palette):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette: px[x, y] = palette[ch]
    return img

key = pixels([
    "................",
    "....aaa.........",
    "...abbba........",
    "..abcccba.......",
    "..abc.cba.......",
    "..abcccba.......",
    "...abbbaa.......",
    "....aaabba......",
    ".......abba.....",
    "........abba....",
    ".........abba...",
    "........ab.bba..",
    ".......ab..ab...",
    "..........ab....",
    "................",
    "................"], {'a': (60, 30, 80, 255), 'b': (200, 150, 255, 255), 'c': (255, 240, 200, 255)})
save(key, 'item', 'core_key.png')

def gem(color, light, dark, seed, shape):
    r = random.Random(seed); img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = img.load()
    for y in range(16):
        for x in range(16):
            if shape(x, y):
                n = r.uniform(-18, 18); k = (16 - y + 16 - x) / 32
                c = tuple(clamp(dark[i] + (light[i] - dark[i]) * k + n) for i in range(3))
                px[x, y] = c + (255,)
    # outline
    out = img.copy(); op = out.load()
    for y in range(16):
        for x in range(16):
            if px[x, y][3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and px[x + dx, y + dy][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                op[x, y] = color
    return out

heart = lambda x, y: ((x - 5) ** 2 + (y - 6) ** 2 < 9 or (x - 10) ** 2 + (y - 6) ** 2 < 9 or (y >= 6 and abs(x - 7.5) < 14 - y))
save(gem((90, 20, 20, 255), (255, 170, 90), (170, 40, 30), 70, heart), 'item', 'relic_warm_heart.png')
eye = lambda x, y: ((x - 7.5) / 6.5) ** 2 + ((y - 7.5) / 3.6) ** 2 < 1
img = gem((30, 20, 50, 255), (170, 140, 220), (60, 40, 90), 71, eye); px = img.load()
for y in range(16):
    for x in range(16):
        if (x - 7.5) ** 2 + (y - 7.5) ** 2 < 4: px[x, y] = (250, 220, 120, 255)
        if (x - 7.5) ** 2 + (y - 7.5) ** 2 < 1: px[x, y] = (10, 5, 15, 255)
save(img, 'item', 'relic_dusk_eye.png')
dawn = lambda x, y: abs(x - 7.5) + abs(y - 7.5) * 0.6 < 6.5 and y > 1 and y < 14
save(gem((120, 80, 20, 255), (255, 245, 200), (240, 160, 60), 72, dawn), 'item', 'relic_dawn_shard.png')
feather = lambda x, y: abs((x - 2) - (14 - y)) < 2.6 - abs(y - 8) * 0.12 and 2 < y < 15
save(gem((40, 40, 44, 255), (210, 205, 200), (90, 86, 90), 73, feather), 'item', 'relic_ash_feather.png')

f_side = noisy(32, (110, 50, 40), 14, seed=80); px = f_side.load()
for y in range(32):
    for x in range(32):
        if y % 8 == 0 or (x + (8 if (y // 8) % 2 else 0)) % 16 == 0: px[x, y] = (60, 30, 26, 255)
for y in range(14, 26):
    for x in range(9, 23):
        px[x, y] = (255, clamp(150 + R.uniform(-40, 40)), 40, 255) if 15 < y < 25 and 10 < x < 22 else (40, 36, 36, 255)
save(f_side, 'block', 'ember_forge_side.png')
f_top = noisy(32, (70, 66, 70), 10, seed=81); px = f_top.load()
for y in range(8, 24):
    for x in range(4, 28):
        px[x, y] = (90, 90, 98, 255) if 10 < y < 22 else (50, 50, 56, 255)
save(f_top, 'block', 'ember_forge_top.png')
t_side = noisy(32, (120, 120, 116), 12, seed=82); px = t_side.load()
for y in range(32):
    for x in range(32):
        if y % 8 == 0 or (x + (8 if (y // 8) % 2 else 0)) % 16 == 0: px[x, y] = (80, 80, 78, 255)
for y in range(6, 14):
    for x in range(12, 20):
        px[x, y] = (255, 230, 150, 255)
save(t_side, 'block', 'watchtower_side.png')
t_top = noisy(32, (100, 100, 96), 10, seed=83); px = t_top.load()
for y in range(32):
    for x in range(32):
        if math.hypot(x - 15.5, y - 15.5) < 6: px[x, y] = (220, 180, 60, 255)
save(t_top, 'block', 'watchtower_top.png')

# ---- Step 5: Cleansing Workshop -------------------------------------------------
c_side = noisy(32, (196, 192, 186), 10, seed=90); px = c_side.load()
for y in range(32):
    for x in range(32):
        if y in (0, 31) or x in (0, 31): px[x, y] = (150, 146, 140, 255)
for y in range(8, 22):
    for x in range(8, 24):
        px[x, y] = (120, 190, 230, 255) if (x + y) % 5 else (230, 250, 255, 255)
save(c_side, 'block', 'cleansing_workshop_side.png')
c_top = noisy(32, (180, 176, 170), 8, seed=91); px = c_top.load()
for y in range(32):
    for x in range(32):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < 9: px[x, y] = (clamp(90 + d * 8), clamp(170 + d * 5), 230, 255)
save(c_top, 'block', 'cleansing_workshop_top.png')

# ---- Step 6: a dark figure (player skin layout) ----------------------------------
echo = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); px = echo.load(); r6 = random.Random(100)
for y in range(64):
    for x in range(64):
        if y < 32 or (16 <= x < 48 and y >= 48) or (y >= 48 and (x < 16 or x >= 48)) or (32 <= y < 48 and x < 56):
            n = r6.uniform(-8, 8)
            px[x, y] = (clamp(14 + n), clamp(12 + n), clamp(20 + n * 1.3), 175 + r6.randrange(40))
# the second skin layer (hat/jacket) stays almost clear: a faint haze
for y in range(0, 16):
    for x in range(32, 64):
        px[x, y] = (30, 20, 50, 40 if r6.random() < 0.5 else 0)
save(echo, 'entity', 'shadow_echo.png')
eyes = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); ep = eyes.load()
for (x, y) in ((10, 12), (13, 12)):
    ep[x, y] = (190, 150, 255, 255)
save(eyes, 'entity', 'shadow_echo_eyes.png')

# ---- Step 7: Greenhouse, Observatory ---------------------------------------------
g_side = noisy(32, (170, 210, 200), 10, seed=110, alpha=255); px = g_side.load()
for y in range(32):
    for x in range(32):
        if x % 8 == 0 or y % 8 == 0: px[x, y] = (90, 110, 80, 255)
        elif y > 22: px[x, y] = (70 + (x * 7) % 30, 140 + (y * 5) % 40, 60, 255)
save(g_side, 'block', 'greenhouse_side.png')
g_top = noisy(32, (190, 225, 215), 8, seed=111); px = g_top.load()
for y in range(32):
    for x in range(32):
        if x % 8 == 0 or y % 8 == 0: px[x, y] = (90, 110, 80, 255)
save(g_top, 'block', 'greenhouse_top.png')
o_side = noisy(32, (70, 78, 110), 10, seed=112); px = o_side.load()
for y in range(32):
    for x in range(32):
        if y % 8 == 0 or (x + (8 if (y // 8) % 2 else 0)) % 16 == 0: px[x, y] = (44, 48, 70, 255)
for i in range(14):
    px[R.randrange(4, 28), R.randrange(4, 28)] = (240, 240, 255, 255)
save(o_side, 'block', 'observatory_side.png')
o_top = noisy(32, (40, 44, 70), 8, seed=113); px = o_top.load()
for y in range(32):
    for x in range(32):
        if math.hypot(x - 15.5, y - 15.5) < 7: px[x, y] = (150, 180, 255, 255)
        if math.hypot(x - 15.5, y - 15.5) < 3: px[x, y] = (20, 20, 40, 255)
save(o_top, 'block', 'observatory_top.png')

# ---- Step 8: night events, Citadels -------------------------------------------
root = noisy(32, (24, 18, 30), 8, seed=120); px = root.load()
for y in range(32):
    for x in range(32):
        if (x + y // 3) % 9 in (0, 1): px[x, y] = (70, 34, 96, 255)
veins(root, (120, 60, 160, 255), 6, 121, 12)
save(root, 'block', 'dark_root.png')
rh = noisy(32, (40, 16, 50), 12, seed=122); px = rh.load()
for y in range(32):
    for x in range(32):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < 9: px[x, y] = (clamp(120 + (9 - d) * 12), 30, clamp(140 + (9 - d) * 10), 255)
        if d < 3: px[x, y] = (255, 120, 255, 255)
save(rh, 'block', 'root_heart.png')
ws = noisy(32, (200, 170, 90), 10, seed=123); px = ws.load()
for y in range(32):
    for x in range(32):
        if x in (0, 31) or y in (0, 31): px[x, y] = (120, 90, 40, 255)
        if abs(x - 15.5) < 3 and 4 < y < 28: px[x, y] = (255, 245, 200, 255)
        if abs(y - 12) < 2 and 8 < x < 24: px[x, y] = (255, 245, 200, 255)
save(ws, 'block', 'light_warden_side.png')
wt = noisy(32, (220, 190, 110), 8, seed=124); px = wt.load()
for y in range(32):
    for x in range(32):
        if math.hypot(x - 15.5, y - 15.5) < 6: px[x, y] = (255, 250, 220, 255)
save(wt, 'block', 'light_warden_top.png')
rf = noisy(32, (6, 4, 10), 4, seed=125); px = rf.load()
for y in range(32):
    for x in range(32):
        if abs(x - 15.5 - math.sin(y / 4) * 4) < 1.5: px[x, y] = (150, 90, 220, 255)
save(rf, 'block', 'rift.png')
ch = noisy(32, (20, 18, 24), 6, seed=126); px = ch.load()
for y in range(32):
    for x in range(32):
        d = math.hypot(x - 15.5, y - 15.5)
        if 6 < d < 8: px[x, y] = (90, 40, 120, 255)
        if d < 4: px[x, y] = (200, 60, 90, 255)
veins(ch, (60, 30, 80, 255), 8, 127, 10)
save(ch, 'block', 'citadel_heart.png')
sb = Image.new('RGBA', (16, 16)); px = sb.load()
for y in range(16):
    for x in range(16):
        if 6 <= x <= 9 and 7 <= y <= 15: px[x, y] = (110, 80, 50, 255)
        d = math.hypot(x - 7.5, y - 4.5)
        if d < 3.6: px[x, y] = (255, clamp(230 - d * 20), 120, 255)
        if 4 <= x <= 11 and y == 7: px[x, y] = (200, 180, 90, 255)
save(sb, 'item', 'siege_beacon.png')
sp = Image.new('RGBA', (16, 16)); px = sp.load()
for y in range(16):
    for x in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 6.5:
            t = (x + y) / 30
            px[x, y] = (clamp(90 + 120 * t), clamp(70 + 60 * (1 - t)), clamp(200 - 60 * t), 255)
        if d < 6.5 and math.hypot(x - 5.5, y - 5) < 1.6: px[x, y] = (250, 250, 255, 255)
save(sp, 'item', 'sphere.png')

# ---- Step 9: Core machines and their materials --------------------------------
def machine(base, line, glow, seed, name):
    side = noisy(32, base, 9, seed=seed); px = side.load()
    for y in range(32):
        for x in range(32):
            if x in (0, 1, 30, 31) or y in (0, 1, 30, 31) or y in (10, 21): px[x, y] = line
            if 12 <= y <= 19 and abs(x - 15.5) < 5 + (2 if (y % 2) else 0): px[x, y] = glow
    save(side, 'block', name + '_side.png')
    top = noisy(32, base, 6, seed=seed + 1); px = top.load()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5)
            if x in (0, 31) or y in (0, 31): px[x, y] = line
            if 5 < d < 7 or d < 2.5: px[x, y] = glow
    save(top, 'block', name + '_top.png')
machine((150, 140, 120), (90, 80, 60, 255), (255, 230, 140, 255), 130, 'light_drill')
machine((36, 30, 42), (16, 12, 20, 255), (130, 70, 180, 255), 132, 'shadow_mill')

def blob(colors, seed, name, shape):
    r = random.Random(seed); img = Image.new('RGBA', (16, 16)); px = img.load()
    for y in range(16):
        for x in range(16):
            if shape(x, y, r):
                c = r.choice(colors); px[x, y] = c
    save(img, 'item', name + '.png')
blob([(120, 110, 150, 255), (90, 80, 120, 255), (160, 150, 190, 255)], 140, 'dusk_dust',
     lambda x, y, r: math.hypot(x - 7.5, (y - 9) * 1.6) < 6 and r.random() < 0.8)
blob([(255, 210, 110, 255), (240, 180, 70, 255), (255, 240, 190, 255)], 141, 'lumen_resin',
     lambda x, y, r: math.hypot(x - 7.5, y - 8.5 - abs(x - 7.5) * 0.3) < 5.2)
blob([(110, 105, 110, 255), (70, 66, 72, 255), (150, 140, 150, 255)], 142, 'ash_thread',
     lambda x, y, r: abs((x - 7.5) - math.sin(y / 2.2) * 3) < 1.2 and 1 < y < 15)
blob([(170, 220, 255, 255), (230, 245, 255, 255), (120, 170, 230, 255)], 143, 'star_glass',
     lambda x, y, r: abs(x - 7.5) + abs(y - 7.5) < 6.5)
blob([(70, 200, 190, 255), (20, 120, 130, 255), (180, 255, 240, 255)], 144, 'echo_crystal',
     lambda x, y, r: abs(x - 7.5) * 1.8 + abs(y - 7.5) < 8)
blob([(255, 220, 140, 255), (200, 150, 60, 255)], 145, 'core_lens',
     lambda x, y, r: 4.2 < math.hypot(x - 7.5, y - 7.5) < 6.5 or math.hypot(x - 7.5, y - 7.5) < 2)
blob([(255, 160, 120, 255), (255, 230, 160, 255), (190, 140, 255, 255)], 146, 'dawn_prism',
     lambda x, y, r: y > 2 and abs(x - 7.5) < (y - 2) * 0.55)
machine((60, 44, 76), (30, 20, 40, 255), (200, 120, 220, 255), 134, 'dusk_crucible')
machine((200, 180, 110), (120, 100, 50, 255), (170, 220, 255, 255), 136, 'star_collector')
machine((20, 40, 48), (8, 20, 26, 255), (60, 220, 200, 255), 138, 'echo_resonator')

# ---- Step 10: interface -----------------------------------------------------------
from PIL import ImageDraw, ImageFont, ImageFilter
GUI = os.path.join(ROOT, 'gui')
def logo():
    W, H = 512, 128
    font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf', 70)
    text = 'УГАСШИЙ МИР'
    tw = font.getbbox(text)[2]
    scale = min(1.0, (W - 24) / tw)
    font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf', int(70 * scale))
    bb = font.getbbox(text); tw, th = bb[2] - bb[0], bb[3] - bb[1]
    x, y = (W - tw) // 2 - bb[0], (H - th) // 2 - bb[1] - 4
    glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).text((x, y), text, font=font, fill=(255, 140, 50, 200))
    glow = glow.filter(ImageFilter.GaussianBlur(9))
    mask = Image.new('L', (W, H), 0)
    ImageDraw.Draw(mask).text((x, y), text, font=font, fill=255)
    grad = Image.new('RGBA', (W, H))
    gp = grad.load()
    for yy in range(H):
        t = max(0.0, min(1.0, (yy - y - bb[1]) / max(1, th)))
        c = (clamp(255 - 40 * t), clamp(226 - 110 * t), clamp(160 - 120 * t), 255)
        for xx in range(W): gp[xx, yy] = c
    shadow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).text((x + 3, y + 4), text, font=font, fill=(10, 4, 12, 220))
    out = Image.alpha_composite(glow, shadow)
    letters = Image.new('RGBA', (W, H), (0, 0, 0, 0)); letters.paste(grad, (0, 0), mask)
    out = Image.alpha_composite(out, letters)
    # thin rule with a small sphere under the title
    d = ImageDraw.Draw(out)
    yy = y + bb[3] + 8
    d.line([(W // 2 - 150, yy), (W // 2 - 10, yy)], fill=(217, 168, 91, 200), width=1)
    d.line([(W // 2 + 10, yy), (W // 2 + 150, yy)], fill=(217, 168, 91, 200), width=1)
    d.ellipse([W // 2 - 5, yy - 5, W // 2 + 5, yy + 5], fill=(255, 190, 100, 255))
    os.makedirs(GUI, exist_ok=True)
    out.save(os.path.join(GUI, 'logo.png'))
logo()
# Background tile behind menus and loading screens (the game darkens it to a quarter).
tile = noisy(16, (112, 96, 124), 14, seed=150); px = tile.load()
for i in range(16):
    if i % 5 == 0: px[i, (i * 7) % 16] = (150, 110, 80, 255)
p = os.path.join(ROOT, '..', '..', 'minecraft', 'textures', 'gui', 'options_background.png')
os.makedirs(os.path.dirname(p), exist_ok=True); tile.save(p)
