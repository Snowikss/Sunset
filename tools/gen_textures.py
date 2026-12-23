"""Generates the placeholder textures of the prototype (procedural pixel art).
Run: python3 tools/gen_textures.py   (needs Pillow). Mobs, machines, buildings, item icons and the Core are made by tools/models."""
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

print('textures written to', os.path.abspath(ROOT))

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

def dying_sun():
    """The sun in the sky: a burnt-out husk of the old sun, cracked and ember-dark. Drawn additively by the game,
    so black is invisible; daylight itself is unchanged."""
    S = 64
    img = Image.new('RGBA', (S, S), (0, 0, 0, 255)); px = img.load()
    rnd = random.Random(4242)
    c = (S - 1) / 2
    # Cracks: random walks from the rim inward.
    cracks = set()
    for k in range(9):
        a = k * 2 * math.pi / 9 + rnd.uniform(-0.3, 0.3)
        x, y = c + math.cos(a) * S * 0.29, c + math.sin(a) * S * 0.29
        for _ in range(rnd.randint(8, 15)):
            cracks.add((int(round(x)), int(round(y))))
            a += rnd.uniform(-0.6, 0.6)
            x -= math.cos(a) * 1.2; y -= math.sin(a) * 1.2
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - c, y - c) / S
            n = rnd.uniform(-1, 1)
            if d < 0.30:
                t = d / 0.30
                # Dull ash-orange core, a warmer ring near the rim where it still smoulders.
                # A dead husk: the body barely tints the sky, only the rim and the cracks still smoulder.
                base = (34 + 10 * t + 6 * n, 16 + 4 * t + 3 * n, 10 + 2 * n)
                if t > 0.86: base = (120 + 15 * n, 52 + 8 * n, 22)
                if (x, y) in cracks: base = (190 + 20 * n, 86 + 10 * n, 30)
                px[x, y] = tuple(clamp(v) for v in base) + (255,)
            elif d < 0.48:
                f = (1 - (d - 0.30) / 0.18) ** 2.6
                px[x, y] = (clamp(60 * f), clamp(24 * f), clamp(10 * f), 255)
    p = os.path.join(ROOT, '..', '..', 'minecraft', 'textures', 'environment', 'sun.png')
    os.makedirs(os.path.dirname(p), exist_ok=True); img.save(p)
    return img
dying_sun()

def ash_clouds():
    """Clouds of ash instead of white ones. One pixel is a cloud block, and the picture repeats across the sky."""
    S = 256
    rnd = random.Random(777)
    waves = []
    for _ in range(60):
        fx, fy = rnd.randint(-14, 14), rnd.randint(-14, 14)
        k = math.hypot(fx, fy)
        if k > 2: waves.append((fx, fy, rnd.uniform(0, 2 * math.pi), 1 / k ** 0.7))
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0)); px = img.load()
    v = [[sum(w * math.sin(2 * math.pi * (fx * x + fy * y) / S + ph) for fx, fy, ph, w in waves) for x in range(S)] for y in range(S)]
    level = sorted(n for row in v for n in row)[int(S * S * 0.72)]
    for y in range(S):
        for x in range(S):
            if v[y][x] > level: px[x, y] = (92, 78, 80, 255)
    img.save(os.path.join(ROOT, '..', '..', 'minecraft', 'textures', 'environment', 'clouds.png'))
ash_clouds()
