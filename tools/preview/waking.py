"""Sketch of the waking at the Wall (client/fx/Waking), without the game: python3 tools/preview/waking.py <a frame of the Wall from near> <out.jpg>
Takes the movement from the Java rows; the ground is drawn here, the Wall comes from the given frame."""
import math, re, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

W, H, FOV = 1280, 720, math.radians(70)
src = (Path(__file__).parents[2] / "mod/src/main/java/com/snowikss/fadedworld/client/fx/Waking.java").read_text()
KEYS = [[float(x.strip().rstrip("F")) for x in m.split(",")] for m in re.findall(r"new Key\(([^)]*)\)", src.split("FULL = {")[1].split("};")[0])]
wall = np.asarray(Image.open(sys.argv[1]).convert("RGB").crop((0, 0, 854, 470)), np.float32)
rng = np.random.default_rng(4)
grass = np.array([88, 118, 62], np.float32) * (0.72 + 0.5 * rng.random((640, 640, 1), np.float32))


def at(t):
    i = next((i for i in range(len(KEYS) - 1) if t <= KEYS[i + 1][0]), len(KEYS) - 2)
    a, b = KEYS[i], KEYS[i + 1]
    u = (t - a[0]) / (b[0] - a[0])
    u = u * u * (3 - 2 * u)
    return [x + (y - x) * u for x, y in zip(a, b)]


def frame(t):
    _, lids, low, roll, pitch, away = at(t)
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    f = H / 2 / math.tan(FOV / 2)
    x, y, z = (xs - W / 2) / f, (H / 2 - ys) / f, np.ones_like(xs)
    r, p, d = math.radians(roll), math.radians(-pitch), math.radians(180 * (1 - away))
    x, y = x * math.cos(r) + y * math.sin(r), -x * math.sin(r) + y * math.cos(r)
    y, z = y * math.cos(p) + z * math.sin(p), -y * math.sin(p) + z * math.cos(p)
    x, z = x * math.cos(d) + z * math.sin(d), -x * math.sin(d) + z * math.cos(d)
    eye, far = 1.62 - 1.25 * low, 3.5
    tw = np.where(z > 1e-3, far / np.maximum(z, 1e-3), 1e6)
    tg = np.where(y < -1e-3, eye / np.maximum(-y, 1e-3), 1e6)
    u, v = x * tw, eye + y * tw
    img = wall[np.clip(469 - v / 7 * 469, 0, 469).astype(int), np.abs(((u / 12 + 0.5) * 854).astype(int) % 1708 - 854).clip(0, 853)]
    g = grass[((z * tg) * 16).astype(int) % 640, ((x * tg) * 16).astype(int) % 640] * np.exp(-np.minimum(tg, 60) / 9)[..., None]
    img = np.where((tg < tw)[..., None], g * [0.8, 0.78, 0.95], img)
    # the same lids as in Waking.lids
    s, soft = (xs + 0.5) / W * 2 - 1, H / 9
    gap = (H / 2 + soft) * lids * (1 - s * s * (1 - lids) * 0.7) * (1 + lids * 0.05)
    img = img * np.clip((gap - np.abs(ys - H / 2)) / soft, 0, 1)[..., None]
    im = Image.fromarray(img.clip(0, 255).astype(np.uint8))
    tick = t * 150
    a = min(max(min((tick - 21) / 14, (146 - tick) / 14), 0), 1)
    if a > 0:
        over = Image.new("RGBA", im.size)
        dr = ImageDraw.Draw(over)
        for text, size, yy, c in (("Тьма вернула тебя на свет", 42, 0.68, (243, 227, 192)), ("Твой Фонарь Тьмы погас.", 27, 0.755, (167, 156, 184))):
            dr.text((W / 2, H * yy), text, (*c, int(a * 255)), ImageFont.truetype("DejaVuSans.ttf", size), "ma")
        im.paste(over, (0, 0), over)
    return im


sheet = Image.new("RGB", (W * 2 + 12, H * 2 + 12))
for i, t in enumerate((0.21, 0.37, 0.52, 0.65)):
    sheet.paste(frame(t), (i % 2 * (W + 12), i // 2 * (H + 12)))
sheet.save(sys.argv[2], quality=88)
