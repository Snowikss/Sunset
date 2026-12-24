"""The moon and its eight phases: a whole, silver moon with seas, craters and bright rays.
Writes assets/minecraft/textures/environment/moon_phases.png (4 x 2 tiles). The game draws it additively, so black is invisible;
client/fx/SkyFx draws the same pixels again as plain colour, with the dark side, the halo and the ring around them.
Run: python3 tools/gen_moon.py [preview.png]   (needs Pillow and numpy)"""
import math, os, sys
import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'mod/src/main/resources/assets/minecraft/textures/environment/moon_phases.png')
S, UP = 64, 8           # a tile, and how much larger it is computed
DISC = 26               # radius of the disc in pixels; SkyFx.MOON_DISC
# From the unlit side to the brightest ray: night blue, slate, silver, warm white.
TONES = [(0.00, (15, 19, 33)), (0.12, (30, 38, 62)), (0.28, (62, 76, 110)), (0.45, (108, 124, 158)),
         (0.62, (158, 172, 198)), (0.78, (205, 214, 228)), (0.90, (236, 238, 238)), (1.00, (255, 251, 238))]
STEPS = 18


def noise(x, y, cells, rnd):
    """Smooth value noise over -1..1."""
    g = rnd.random((cells + 3, cells + 3))
    u, v = (x + 1.1) / 2.2 * cells, (y + 1.1) / 2.2 * cells
    i, j = np.clip(u.astype(int), 0, cells), np.clip(v.astype(int), 0, cells)
    fu, fv = u - i, v - j
    fu, fv = fu * fu * (3 - 2 * fu), fv * fv * (3 - 2 * fv)
    return (g[j, i] * (1 - fu) + g[j, i + 1] * fu) * (1 - fv) + (g[j + 1, i] * (1 - fu) + g[j + 1, i + 1] * fu) * fv


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def surface():
    """Height and own brightness of the near side, on the sphere."""
    rnd = np.random.default_rng(77)
    n = S * UP
    y, x = np.mgrid[0:n, 0:n]
    x, y = ((x + 0.5) / UP - S / 2) / DISC, ((y + 0.5) / UP - S / 2) / DISC
    r2 = x * x + y * y
    z = np.sqrt(np.clip(1 - r2, 0, 1))
    wx = x + 0.34 * (noise(x, y, 5, rnd) - 0.5) + 0.20 * (noise(x, y, 12, rnd) - 0.5)
    wy = y + 0.34 * (noise(x, y, 5, rnd) - 0.5) + 0.20 * (noise(x, y, 12, rnd) - 0.5)
    # The seas: a chain of round basins that run into each other.
    sea = np.zeros_like(x)
    for cx, cy, cr in [(-0.40, -0.42, 0.33), (-0.60, -0.05, 0.27), (0.12, -0.44, 0.20), (0.34, -0.20, 0.23), (0.60, -0.02, 0.17),
                       (0.70, -0.38, 0.11), (-0.28, 0.28, 0.21), (0.44, 0.16, 0.13), (-0.58, 0.30, 0.13)]:
        sea = np.maximum(sea, 1 - smooth(cr * 0.72, cr * 1.22, np.hypot(wx - cx, wy - cy)))
    glow = 0.90 + 0.10 * (noise(x, y, 14, rnd) - 0.5) - sea * (0.36 + 0.14 * (noise(x, y, 7, rnd) - 0.5))
    height = -0.02 * sea
    craters = [(0.10, 0.60, 0.115, 1), (-0.36, 0.03, 0.075, 1), (0.52, 0.46, 0.10, 0), (-0.30, 0.66, 0.085, 0), (0.24, 0.30, 0.08, 0), (0.26, -0.72, 0.075, 0),
               (-0.76, 0.34, 0.07, 0), (0.80, 0.22, 0.07, 0), (-0.05, 0.02, 0.055, 0), (-0.08, -0.76, 0.06, 0)]
    for _ in range(46):
        a, d = rnd.uniform(0, 2 * math.pi), math.sqrt(rnd.uniform(0, 0.88))
        craters.append((math.cos(a) * d, math.sin(a) * d, rnd.uniform(0.022, 0.048), 0))
    for cx, cy, cr, young in craters:
        cz = math.sqrt(max(0.05, 1 - cx * cx - cy * cy))
        # Distance along the ball: craters near the rim look narrow.
        d = np.sqrt((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2) / cr
        height += cr * 0.42 * (np.exp(-((d - 1) / 0.24) ** 2) - 0.85 * (1 - smooth(0.55, 1.0, d)))
        glow += 0.10 * np.exp(-((d - 1) / 0.25) ** 2) - 0.09 * (1 - smooth(0.5, 0.95, d))
        if young:
            turn = np.arctan2(y - cy, x - cx)
            ray = np.clip(np.cos(turn * 5 + 1.1) * 0.6 + np.cos(turn * 8 + 0.4) * 0.6, 0, 1) ** 1.5
            glow += (0.34 * ray * np.exp(-d / 3.4) + 0.12 * np.exp(-d / 1.3)) * smooth(0.8, 1.1, d)
    return x, y, z, r2, height, glow


def tile(k, s):
    """Phase k as the game counts them: 0 full, 4 new, the light leaves from the right."""
    x, y, z, r2, height, glow = s
    gy, gx = np.gradient(height, 1 / (UP * DISC))
    nx, ny, nz = x - gx, y - gy, z
    ln = np.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6
    a = k * math.pi / 4
    # The light goes round the ball; a little from above, and never quite from the front, so the full moon has relief too.
    turn = a if k else 0.38
    light = np.array([-math.sin(turn), -0.22, math.cos(turn)])
    light /= np.linalg.norm(light)
    lit = (nx * light[0] + ny * light[1] + nz * light[2]) / ln
    ball = x * light[0] + y * light[1] + z * light[2]
    bright = np.clip(lit, 0, 1) ** 0.62 * smooth(-0.04, 0.12, ball)
    if k == 0:
        bright = 0.30 + 0.72 * bright
    if k == 4:
        bright = bright * 0
    earth = 0.045 + 0.075 * glow * (0.5 + 0.5 * z)      # the dark side is never quite black
    if k == 4:
        earth = earth + 0.62 * np.clip(1 - z, 0, 1) ** 4     # a new moon is a thin ring
    v = np.maximum(earth, bright * glow * 1.03)
    v = v.reshape(S, UP, S, UP).mean((1, 3))
    v = np.round(np.clip(v, 0, 1) * STEPS) / STEPS
    at = [t[0] for t in TONES]
    rgb = np.stack([np.interp(v, at, [t[1][c] for t in TONES]) for c in range(3)], -1)
    c = np.arange(S) + 0.5 - S / 2
    d = np.hypot(c[None, :], c[:, None])
    # Without our own sky the picture has a little halo of its own.
    full = (1 + math.cos(a)) / 2
    f = np.clip(1 - (d - DISC) / (S / 2 - DISC), 0, 1) ** 2 * (0.15 + 0.85 * full)
    rgb = np.where((d <= DISC)[..., None], rgb, np.array([44, 54, 78]) * f[..., None])
    return np.clip(rgb, 0, 255).astype(np.uint8)


def main():
    s = surface()
    sheet = np.zeros((S * 2, S * 4, 3), np.uint8)
    for k in range(8):
        sheet[k // 4 * S:(k // 4 + 1) * S, k % 4 * S:(k % 4 + 1) * S] = tile(k, s)
    img = Image.fromarray(sheet)
    img.convert('RGBA').save(OUT)
    if len(sys.argv) > 1:
        img.resize((S * 4 * 5, S * 2 * 5), Image.NEAREST).save(sys.argv[1])


main()
