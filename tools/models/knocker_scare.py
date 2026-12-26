"""The face of the Knocker as it is seen for half a second from a hand's breadth away: rendered from solid shapes, the jaw falls open frame by frame.
Writes textures/gui/knocker_scare.png, FRAMES square cells in a row (used by client/fx/ScareFace.java).
Run: python3 tools/models/knocker_scare.py [preview.png]   (needs numba)"""
import sys
from pathlib import Path

import numpy as np
from numba import njit, prange
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'mod/src/main/resources/assets/fadedworld/textures/gui/knocker_scare.png'
FRAMES, CELL, OVER = 6, 384, 2


@njit(fastmath=True, inline='always')
def smin(a, b, k):
    h = max(k - abs(a - b), 0.0) / k
    return min(a, b) - h * h * k * .25


@njit(fastmath=True, inline='always')
def ell(x, y, z, cx, cy, cz, rx, ry, rz):
    x -= cx; y -= cy; z -= cz
    k0 = np.sqrt((x / rx) ** 2 + (y / ry) ** 2 + (z / rz) ** 2)
    k1 = np.sqrt((x / rx ** 2) ** 2 + (y / ry ** 2) ** 2 + (z / rz ** 2) ** 2)
    return k0 * (k0 - 1.0) / (k1 + 1e-9)


@njit(fastmath=True, inline='always')
def cap(x, y, z, ax, ay, az, bx, by, bz, ra, rb):
    px, py, pz, dx, dy, dz = x - ax, y - ay, z - az, bx - ax, by - ay, bz - az
    h = min(1.0, max(0.0, (px * dx + py * dy + pz * dz) / (dx * dx + dy * dy + dz * dz)))
    return np.sqrt((px - dx * h) ** 2 + (py - dy * h) ** 2 + (pz - dz * h) ** 2) - (ra + (rb - ra) * h)


@njit(fastmath=True, inline='always')
def hash3(i, j, k):
    n = np.sin(i * 127.1 + j * 311.7 + k * 74.7) * 43758.5453
    return n - np.floor(n)


@njit(fastmath=True)
def noise(x, y, z):
    i, j, k = np.floor(x), np.floor(y), np.floor(z)
    f, g, h = x - i, y - j, z - k
    f, g, h = f * f * (3 - 2 * f), g * g * (3 - 2 * g), h * h * (3 - 2 * h)
    r = 0.0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                r += hash3(i + a, j + b, k + c) * (f if a else 1 - f) * (g if b else 1 - g) * (h if c else 1 - h)
    return r


@njit(fastmath=True)
def fbm(x, y, z):
    return .55 * noise(x, y, z) + .28 * noise(x * 2.1, y * 2.1, z * 2.1) + .17 * noise(x * 4.3, y * 4.3, z * 4.3)


# materials: 0 skin, 1 teeth, 2 gums and throat, 3 eyeball, 4 helmet, 5 lamp
@njit(fastmath=True)
def world(x, y, z, jaw):
    """(distance, material)"""
    ax = abs(x)
    skew = .05 * jaw                          # the jaw hangs to one side
    low = -.62 - .78 * jaw
    d = ell(x, y, z, 0, .40, -.05, .60, .74, .72)
    d = smin(d, ell(ax, y, z, .37, .06, .42, .17, .13, .20), .22)                  # cheekbones
    d = smin(d, cap(ax, y, z, .10, .40, .60, .40, .36, .46, .085, .08), .12)       # brow
    d = smin(d, ell(x, y, z, 0, -.20, .36, .33, .25, .33), .16)                    # upper jaw
    d = smin(d, cap(x, y, z, 0, .28, .66, 0, .03, .75, .045, .06), .10)            # bridge of the nose
    j = ell(x - skew, y, z, 0, low, .27, .31, .17, .36)
    j = smin(j, cap(ax, y, z, .47, -.08, .08, .27, low, .22, .075, .07), .14)       # the bone of the jaw up to the ear
    d = smin(d, j, .10)
    # skin torn into strands where the mouth was
    for i in range(3):
        px = .40 - .055 * i
        d = smin(d, cap(ax, y, z, px, -.10 - .03 * i, .36 + .07 * i, px - .07, low + .08, .34 + .07 * i, .030, .022 - .012 * jaw), .07)
    d = smin(d, cap(x, y, z, 0, -.5, -.35, 0, -2.6, -.55, .27, .33), .2)
    for i in range(2):
        d = smin(d, cap(ax, y, z, .15 + .1 * i, -.5, -.1, .10 + .16 * i, -2.6, -.2, .035, .05), .09)
    w = fbm(x * 5, y * 5, z * 5) - .5
    d -= .035 * w + .010 * (noise(x * 21, y * 9, z * 21) - .5)
    # wrinkles that run down to the mouth
    d += .008 * np.sin(ax * 62 + 7 * noise(x * 4, y * 4, z * 4) + y * 6) * np.exp(-((y + .1) / .35) ** 2)
    # sockets, nose, mouth
    s = min(ell(x, y, z, -.235, .205, .70, .150, .165, .30), ell(x, y, z, .245, .225, .70, .170, .195, .30))
    d = -smin(-d, s, .07)
    d = -smin(-d, ell(ax, y, z, .055, -.045, .82, .038, .085, .2), .03)
    top, bottom = -.33, low + .10
    m = ell(x - skew * .5, y, z, 0, (top + bottom) / 2, .55, .27 + .02 * jaw, max(.03, (top - bottom) / 2 + .05), .62)
    d = -smin(-d, m, .05)
    mat = 0
    if m < .035 and z < .62:
        mat = 2
    # teeth, long and not one like another
    for up in (0, 1):
        for i in range(-5, 6):
            a = i * .235 + .05 * (hash3(i, up, 1) - .5)
            if hash3(i, up, 7) < .12:
                continue
            tx, tz = .255 * np.sin(a) + (0 if up else skew), .36 + .29 * np.cos(a)
            size = (.12 + .13 * hash3(i, up, 3)) * (1.25 if abs(i) in (2, 3) else 1)
            lean = .05 * (hash3(i, up, 5) - .5)
            if up:
                t = cap(x, y, z, tx, -.27, tz, tx + lean, -.30 - size, tz + .02, .036, .009)
            else:
                t = cap(x, y, z, tx, low + .07, tz - .02, tx + lean, low + .12 + size, tz, .034, .008)
            if t < d:
                d, mat = t, 1
    for s, ex, ey, r in ((0, -.235, .205, .078), (1, .245, .225, .096)):
        t = np.sqrt((x - ex) ** 2 + (y - ey) ** 2 + (z - .445) ** 2) - r
        if t < d:
            d, mat = t, 3
    # a miner's helmet, pressed low
    yy = y
    h = max(ell(x, yy, z, 0, .62, -.06, .70, .52, .80), .56 - yy + .10 * z)
    h = smin(h, max(ell(x, yy, z, 0, .58, .02, .80, .085, .98), -h), .05)
    h -= .02 * (fbm(x * 7, y * 7, z * 7) - .5)
    if h < d:
        d, mat = h, 4
    t = cap(x, y, z, .02, .80, .62, .02, .81, .80, .11, .12)
    t = max(t, z - .86)
    if t < d:
        d, mat = t, 5 if z > .845 else 4
    return d, mat


@njit(fastmath=True, parallel=True)
def render(n, jaw, roll, close):
    out = np.zeros((n, n, 4))
    cr, sr = np.cos(roll), np.sin(roll)
    ez = 3.6 - close
    for py in prange(n):
        for px in range(n):
            u, v = (px + .5) / n * 2 - 1, 1 - (py + .5) / n * 2
            u, v = u * cr - v * sr, u * sr + v * cr
            ox, oy, oz = 0.0, -.14 - .25 * jaw, ez
            dx, dy, dz = u * .39, v * .39, -1.0
            q = 1 / np.sqrt(dx * dx + dy * dy + dz * dz)
            dx *= q; dy *= q; dz *= q
            t, mat, hit = 1.4, 0, False
            for _ in range(150):
                d, mat = world(ox + dx * t, oy + dy * t, oz + dz * t, jaw)
                if d < .0012:
                    hit = True
                    break
                t += d * .62
                if t > 6:
                    break
            if not hit:
                continue
            x, y, z = ox + dx * t, oy + dy * t, oz + dz * t
            e = .003
            nx = world(x + e, y, z, jaw)[0] - world(x - e, y, z, jaw)[0]
            ny = world(x, y + e, z, jaw)[0] - world(x, y - e, z, jaw)[0]
            nz = world(x, y, z + e, jaw)[0] - world(x, y, z - e, jaw)[0]
            q = 1 / np.sqrt(nx * nx + ny * ny + nz * nz + 1e-12)
            nx *= q; ny *= q; nz *= q
            ao = 1.0
            for i in range(1, 6):
                s = .045 * i
                ao -= (s - world(x + nx * s, y + ny * s, z + nz * s, jaw)[0]) * (2.6 / i)
            ao = min(1.0, max(0.0, ao))
            # a lamp dropped at one's feet: hard light from below, and a thin cold one from the side
            lx, ly, lz = .35 - x, -2.3 - y, 2.6 - z
            ll = np.sqrt(lx * lx + ly * ly + lz * lz)
            lx /= ll; ly /= ll; lz /= ll
            sh, s = 1.0, .03
            for _ in range(26):
                dd = world(x + lx * s, y + ly * s, z + lz * s, jaw)[0]
                sh = min(sh, 9 * dd / s)
                s += max(.02, dd)
                if sh < .01 or s > 1.8:
                    break
            sh = max(0.0, sh)
            key = max(0.0, nx * lx + ny * ly + nz * lz) * (.12 + .88 * sh)
            face = max(0.0, nz) ** 2
            rim = max(0.0, -nx * .8 + ny * .35 - nz * .1) * (1 - abs(nz)) ** 1.5
            hx, hy, hz = lx - dx, ly - dy, lz - dz
            q = 1 / np.sqrt(hx * hx + hy * hy + hz * hz)
            gloss = max(0.0, (nx * hx + ny * hy + nz * hz) * q)
            r = g = b = spec = 0.0
            if mat == 0:
                f = fbm(x * 9 + 3, y * 9, z * 9)
                coal = min(1.0, max(0.0, (fbm(x * 3 + 9, y * 3, z * 3) - .43) * 5))
                vein = max(0.0, 1 - abs(fbm(x * 5, y * 4 + 5, z * 5) - .5) * 34)
                r, g, b = .56 + .16 * f, .53 + .13 * f, .47 + .10 * f
                r -= .20 * vein; g -= .26 * vein; b -= .20 * vein
                k = 1 - .82 * coal
                r *= k; g *= k; b *= k
                spec = .22 * gloss ** 24
            elif mat == 1:
                root = fbm(x * 16, y * 6, z * 16)
                r, g, b = .80 - .42 * root, .70 - .46 * root, .46 - .38 * root
                spec = .7 * gloss ** 50
            elif mat == 2:
                r, g, b = .20, .045, .04
                spec = .5 * gloss ** 30
                deep = min(1.0, max(0.0, (z - .12) * 2.4))
                key *= deep; ao *= deep
            elif mat == 3:
                cx, cy = (-.235, .205) if x < 0 else (.245, .225)
                aim = np.sqrt((x - cx) ** 2 + (y - cy + .008) ** 2)
                blood = max(0.0, 1 - abs(fbm(x * 26, y * 26, z * 9) - .5) * 16) * min(1.0, aim * 13)
                r, g, b = 1.0, .95 - .55 * blood, .86 - .6 * blood
                if aim < .017:
                    r = g = b = .0
                spec = 1.2 * gloss ** 90
                key = key * .5 + .62 * face; ao = .35 + .65 * ao
            elif mat == 4:
                f = fbm(x * 6, y * 11, z * 6)
                r, g, b = .055 + .06 * f, .038 + .04 * f, .026 + .024 * f
                spec = .12 * gloss ** 14
            else:
                for c, val in enumerate((2.4, 2.1, 1.5, 1.0)):
                    out[py, px, c] = val
                continue
            fall = 1 / (1 + max(0.0, .75 - z) * 2.3) ** 2.3
            li = (1.75 * key + .10 * face) * (.25 + .75 * ao) * fall * 1.25
            out[py, px, 0] = r * (li * 1.05 + .10 * rim) + spec * fall * sh
            out[py, px, 1] = g * (li * .97 + .13 * rim) + spec * fall * sh * .95
            out[py, px, 2] = b * (li * .86 + .20 * rim) + spec * fall * sh * .85
            out[py, px, 3] = 1
    return out


def main():
    from scipy.ndimage import gaussian_filter
    cells = []
    for i in range(FRAMES):
        k = i / (FRAMES - 1)
        a = render(CELL * OVER, k ** .8, (0, .05, -.04, .09, -.02, .06)[i], .25 * k)
        a = a.reshape(CELL, OVER, CELL, OVER, 4).mean((1, 3))
        rgb, alpha = a[..., :3], a[..., 3]
        glow = np.stack([gaussian_filter(np.clip(rgb[..., c] - 1.1, 0, None), 16) for c in range(3)], -1) * .9
        rgb = 1 - np.exp(-1.5 * (rgb + glow))
        alpha = np.clip(np.maximum(alpha, glow.max(-1) * 2), 0, 1)
        rgb = np.clip(rgb, 0, 1) ** (1 / 1.45)
        cells.append((np.concatenate([rgb, alpha[..., None]], -1) * 255 + .5).astype(np.uint8))
    sheet = np.concatenate(cells, 1)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet).save(OUT)
    if len(sys.argv) > 1:
        black = Image.new('RGBA', (sheet.shape[1], sheet.shape[0]), (0, 0, 0, 255))
        black.alpha_composite(Image.fromarray(sheet))
        w = CELL * 3
        both = Image.new('RGB', (w, CELL * 2))
        both.paste(black.crop((0, 0, w, CELL)).convert('RGB'), (0, 0))
        both.paste(black.crop((w, 0, 2 * w, CELL)).convert('RGB'), (0, CELL))
        both.save(sys.argv[1])


if __name__ == '__main__':
    main()
