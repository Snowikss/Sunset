import math, random, sys
from PIL import Image, ImageDraw, ImageFont
W, H, S = 640, 360, 2
import numpy as np
buf = np.zeros((H * S, W * S, 3), dtype=np.float32)
def fill(x0, y0, x1, y1, argb):
    a = ((argb >> 24) & 255) / 255.0; c = np.array([(argb >> 16) & 255, (argb >> 8) & 255, argb & 255], dtype=np.float32)
    x0, x1 = max(0, int(x0)) * S, min(W, int(x1)) * S; y0, y1 = max(0, int(y0)) * S, min(H, int(y1)) * S
    if x1 <= x0 or y1 <= y0: return
    sl = buf[y0:y1, x0:x1]; sl *= (1 - a); sl += c * a
def grad(y0, y1, c0, c1):
    for y in range(y0, y1):
        t = (y - y0) / max(1, y1 - y0 - 1)
        cols = [int(((c0 >> s) & 255) * (1 - t) + ((c1 >> s) & 255) * t) for s in (24, 16, 8, 0)]
        fill(0, y, W, y + 1, (cols[0] << 24) | (cols[1] << 16) | (cols[2] << 8) | cols[3])
def disc(cx, cy, r, argb):
    for dy in range(-r, r + 1):
        hw = int(math.sqrt(r * r - dy * dy)); fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, argb)
def glow(cx, cy, radius, rgb, strength):
    ring = radius
    step = max(1, radius // 14)
    while ring > 0:
        t = 1 - ring / radius
        a = int(min(1, strength) * 14 * t) + 1
        disc(cx, cy, ring, (min(255, a) << 24) | rgb); ring -= step
grad(0, H, 0xFF050308, 0xFF1C1022)
r = random.Random(7)
a, b2 = r.random() * 10, r.random() * 10
hz = [int(H * 0.86 + math.sin(i / 37 + a) * 16 + math.sin(i / 13 + b2) * 6 + math.sin(i / 5) * 1.5) for i in range(W + 1)]
for _ in range(90):
    x, y = r.randrange(W), r.randrange(int(H * 0.7)); al = r.randint(40, 160)
    fill(x, y, x + 1, y + 1, (al << 24) | 0xE8E0FF)
cx, cy = W // 2, int(H * 0.19); breath = 0.95
big = int(min(W, H) * 0.30)
glow(cx, cy, big, 0xFF8A3A, breath); glow(cx, cy, big // 2, 0xFFC060, breath)
core = max(6, big // 6)
disc(cx, cy, core, 0xFF3A1A0C); disc(cx, cy, core - 2, 0xFF8A3A14)
disc(cx - core // 4, cy - core // 4, core // 2, (int(0x90 * breath) << 24) | 0xFFC070)
disc(cx - core // 3, cy - core // 3, max(1, core // 6), 0xD0FFF0C8)
er = random.Random(3)
for _ in range(55):
    x = er.uniform(W * 0.05, W * 0.95); y = er.uniform(0, H); life = (H - y) / H
    al = int(220 * (1 - life)); col = (al << 24) | (0xFFB050 if life < 0.5 else 0xFF6A30); s = 2 if er.random() < 0.33 else 1
    fill(int(x), int(y), int(x) + s, int(y) + s, col)
for layer in (2, 1, 0):
    color = [0xFF07050A, 0xFF100A14, 0xFF1A1220][layer]; lift = layer * 14
    for i in range(W):
        fill(i, hz[(i * (layer + 1) // 2 + layer * 40) % len(hz)] - lift + layer * 4, i + 1, H, color)
# mist
for y in range(int(H * 0.7), H):
    t = (y - H * 0.7) / (H * 0.3); fill(0, y, W, y + 1, (max(0, int(160 * t)) << 24) | 0x050308)
img = Image.fromarray(buf.clip(0, 255).astype(np.uint8)).convert('RGBA'); d = ImageDraw.Draw(img)
logo = Image.open(sys.argv[1]).convert('RGBA')
lw = min(380, int(W * 0.62)); lh = lw * 128 // 512
lx, ly = cx - lw // 2, int(H * 0.38) - lh // 2
img.alpha_composite(logo.resize((lw * S, lh * S), Image.NEAREST), (lx * S, ly * S))
font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 8 * S)
def text(s, x, y, rgb, center=False, shadow=True):
    w = d.textlength(s, font=font) / S
    if center: x -= w / 2
    if shadow: d.text(((x + 1) * S, (y + 1) * S - 2), s, font=font, fill=(rgb[0] // 4, rgb[1] // 4, rgb[2] // 4, 255))
    d.text((x * S, y * S - 2), s, font=font, fill=rgb + (255,))
def fill(x0, y0, x1, y1, argb):
    global img, d
    a = (argb >> 24) & 255
    layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], fill=((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, a))
    img = Image.alpha_composite(img, layer); d = ImageDraw.Draw(img)
text('Ядро ждёт своих Хранителей', cx, ly + lh + 2, (0xB8, 0xA8, 0x8C), center=True)
bw, bh, gap = 180, 20, 4; bx = W // 2 - bw // 2; by = int(H * 0.58)
def button(x, y, w, h, s, hover=0.0):
    fill(x, y, x + w, y + h, 0xA0100C14)
    al = int(40 + 120 * hover); fill(x, y, x + w, y + h, ((al // 4) << 24) | 0x3A2410)
    lw2 = int(w * (0.15 + 0.85 * hover)); fill(x + (w - lw2) // 2, y + h - 1, x + (w + lw2) // 2, y + h, 0xFFD9A85B)
    text(s, x + w / 2, y + (h - 8) / 2, (0xFF, 0xE2, 0xA8) if hover > 0.5 else (0xE8, 0xDF, 0xCC), center=True)
button(bx, by, bw, bh, 'Одиночная игра', 1.0)
button(bx, by + 24, bw, bh, 'Сетевая игра')
button(bx, by + 48, bw, bh, 'Моды')
button(bx, by + 72, bw // 2 - 2, bh, 'Настройки')
button(bx + bw // 2 + 2, by + 72, bw // 2 - 2, bh, 'Выход')
text('Угасший мир · Forge 1.20.1', 4, H - 10, (0x6A, 0x60, 0x70), shadow=False)
v = 'fadedworld 0.1.0'; text(v, W - d.textlength(v, font=font) / S - 4, H - 10, (0x6A, 0x60, 0x70), shadow=False)
img.convert('RGB').save(sys.argv[2])
