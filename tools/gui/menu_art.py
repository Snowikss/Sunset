"""Small pictures of the main menu: the old sun, its glow, mist, flames and the stone plates of the buttons.
Run: python3 tools/gui/menu_art.py [output folder]. The valley behind them is painted by tools/gui/MenuArt.java."""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'mod/src/main/resources/assets/fadedworld/textures/gui/menu'
rng = np.random.default_rng(4)


def save(name, a):
    Image.fromarray(np.clip(a, 0, 255).astype('u1'), 'RGBA').save(OUT / f'{name}.png')


def grid(w, h):
    y, x = np.mgrid[0:h, 0:w].astype('f4')
    return x + .5, y + .5


def tiled(w, h, nx, ny, r):
    """Smooth noise that repeats on both sides."""
    v = r.random((ny, nx))
    x, y = grid(w, h)
    x, y = x / w * nx, y / h * ny
    ix, iy = x.astype(int), y.astype(int)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    g = lambda i, j: v[j % ny, i % nx]
    return (g(ix, iy) * (1 - fx) + g(ix + 1, iy) * fx) * (1 - fy) + (g(ix, iy + 1) * (1 - fx) + g(ix + 1, iy + 1) * fx) * fy


def white(alpha):
    return np.dstack([np.full(alpha.shape + (3,), 255.), alpha * 255])


def sun():
    s = 256
    x, y = grid(s, s)
    r = 124
    q = np.hypot(x - 128, y - 128) / r
    g = np.clip(q, 0, 1)
    save('sun', np.dstack([255 - 25 * g ** 3, 214 - 110 * g ** 1.6, 140 - 100 * g ** 1.2, np.clip((1 - q) * r + .5, 0, 1) * 255]))
    # the glow reaches 5 radii of the sun; a grain keeps it from falling into rings
    s = 512
    x, y = grid(s, s)
    q = np.hypot(x - 256, y - 256) / 256 * 5
    a = np.exp(-np.clip(q - .6, 0, None) * 1.5) * np.clip((5 - q) / 1.5, 0, 1)
    save('halo', white(np.clip(a + (rng.random((s, s)) - .5) * .02 * (a > .004), 0, 1)))


def mist():
    r = np.random.default_rng(9)
    w, h = 512, 128
    n = sum(tiled(w, h, 4 * 2 ** i, 3 * 2 ** i, r) * .5 ** i for i in range(5)) / 1.94
    y = grid(w, h)[1] / h
    save('mist', white(np.clip((n - .42) * 2.6, 0, 1) * np.sin(y * np.pi) ** 1.5))


def atlas():
    """512x256: 8 flames of 64x96 on top; below a soft spot, a spark, smoke, plain white, a shade that fades to the right."""
    a = np.zeros((256, 512, 4))
    r = np.random.default_rng(3)
    n = tiled(16, 96, 4, 16, r) * .65 + tiled(16, 96, 8, 32, r) * .35
    x, y = grid(16, 24)
    up = 1 - y / 24
    for f in range(8):
        k = np.roll(n, -f * 12, 0)[:24]
        half = (1 - up) ** .75 * 6.6 * np.clip(up * 6 + .55, 0, 1) + .2
        v = 1.25 - np.abs(x - 8 + (n[(f * 12) % 96, 3] - .5) * 5 * up) / half * .95 - (k - .35) * 1.9 * up ** .7 - up * .25
        heat = np.clip(v, 0, 1)
        rgb = np.dstack([np.clip(heat * 5, 0, 1) * 255, np.clip(heat * 1.75 - .12, 0, .93) * 255, np.clip(heat * 2.1 - 1.05, 0, .62) * 255])
        c = np.dstack([rgb, np.round(np.clip(heat * 3.2, 0, 1) * 5) / 5 * 255])
        a[0:96, f * 64:f * 64 + 64] = c.repeat(4, 0).repeat(4, 1)
    x, y = grid(128, 128)
    q = np.hypot(x - 64, y - 64) / 64
    a[128:256, 0:128] = white(np.clip(1 - q, 0, 1) ** 2.2)
    q2 = np.abs(x - 64) / 64, np.abs(y - 64) / 64
    a[128:256, 128:256] = white(np.clip(np.clip(1 - q, 0, 1) ** 7 * 1.6 + np.exp(-q2[1] * 40) * np.clip(1 - q2[0], 0, 1) ** 2 * .8, 0, 1))
    s = tiled(128, 128, 6, 6, r) * .6 + tiled(128, 128, 13, 13, r) * .4
    a[128:256, 256:384] = white(np.clip((1 - q) * 1.8 - s * .9, 0, 1) * .9)
    a[128:192, 384:448] = 255
    fade = np.linspace(1, 0, 64) ** 1.2
    a[128:192, 448:512] = white(np.tile(fade, (64, 1)))
    save('fx', a)


W, H, K = 160, 22, 4


def plates():
    """Four plates one under another: stone, its burning cracks, its burning rim, the brass back. Drawn in pixels of the game, 4 real ones each."""
    r = np.random.default_rng(21)
    x, y = grid(W, H)
    n = tiled(W, H, 40, 6, r) * .5 + r.random((H, W)) * .5
    big = tiled(W, H, 9, 2, r)
    v = 34 + 20 * n + 14 * big
    edge = np.minimum(np.minimum(x, W - x), np.minimum(y, H - y))
    v = np.where(y < 1, v + 46, v)
    v = np.where((y > 1) & (y < 2), v + 16, v)
    v = np.where(y > H - 2, v * .52, v)
    v = np.where((y > H - 3) & (y < H - 2), v * .74, v)
    v = np.where(x < 1, v + 20, v)
    v = np.where(x > W - 1, v * .6, v)
    # a sunken field for the words
    field = (x > 24) & (x < W - 7) & (y > 3) & (y < H - 3)
    v = np.where(field, v * .74, v)
    v = np.where(field & (y < 4), v * .6, v)
    v = np.where((x > 24) & (x < W - 7) & (y > H - 4) & (y < H - 3), v * 1.45, v)
    a = np.dstack([v * 1.02, v * .95, v * 1.06, np.full((H, W), 255.)])
    # broken corners and bitten edges
    for cx, cy in ((0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)):
        for i in range(3):
            for j in range(3):
                if i + j < 2 + (r.random() < .4):
                    a[abs(cy - j), abs(cx - i), 3] = 0
    for _ in range(9):
        p, s = int(r.integers(6, W - 9)), int(r.integers(2, 5))
        row = 0 if r.random() < .5 else H - 1
        a[row, p:p + s, 3] = 0
        a[1 if row == 0 else H - 2, p:p + s, :3] *= 1.35 if row == 0 else .7
    # a brass socket with a dead coal on the left, a brass clasp on the right
    q = np.hypot(x - 12, y - 11)
    brass = np.dstack([np.clip(150 - (y - 11) * 9, 60, 220)] * 3) * np.array([1, .70, .34])
    ring = (q < 7.6) & (q > 5.4)
    a[ring, :3] = brass[ring]
    a[(q <= 5.4), :3] = np.array([24, 17, 18])
    coal = q < 4.4
    a[coal, :3] = (np.array([46, 34, 36]) + (r.random((H, W, 1)) * 26 - 4))[coal]
    clasp = (x > W - 5) & (x < W - 2) & (y > 2) & (y < H - 2)
    a[clasp, :3] = (brass * .8)[clasp]
    for yy in (5, H - 6):
        a[yy, W - 4, :3] = [250, 214, 140]
        a[yy + 1, W - 3, :3] = [70, 44, 20]
    base = a.repeat(K, 0).repeat(K, 1)

    # cracks: they start at the coal and wander to the right
    c = Image.new('L', (W, H), 0)
    d = ImageDraw.Draw(c)
    for start, slope in ((8, -.25), (12, .05), (15, .22)):
        px, py = 19., float(start)
        while px < W - 7:
            nx, ny = px + r.uniform(3, 8), np.clip(py + slope * 3 + r.uniform(-3.4, 3.4), 1.5, H - 2.5)
            d.line([(px, py), (nx, ny)], fill=int(255 - 130 * px / W))
            if r.random() < .33:
                d.line([(nx, ny), (nx + r.uniform(2, 5), np.clip(ny + r.uniform(-7, 7), 0, H - 1))], fill=130)
            px, py = nx, ny
    line = np.array(c, 'f4') / 255
    line = np.where(coal, .75 + .5 * r.random((H, W)), line)
    big_line = Image.fromarray((np.clip(line, 0, 1) * 255).astype('u1')).resize((W * K, H * K), 0)
    glow = np.array(big_line.filter(ImageFilter.GaussianBlur(7)), 'f4') / 255 * 1.5
    core = np.array(big_line, 'f4') / 255
    solid = base[..., 3] / 255
    # the words stand in the middle of the plate: there the cracks only smoulder
    bx, by = grid(W * K, H * K)
    calm = np.clip((bx / K - 30) / 14, 0, 1) * np.clip((W - 10 - bx / K) / 14, 0, 1) * np.clip((9 - np.abs(by / K - 11)) / 4, 0, 1)
    al = np.clip(core + glow * .8, 0, 1) * solid * (1 - .84 * calm)
    cracks = np.dstack([np.full(al.shape, 255.), 104 + 128 * core, 28 + 100 * core ** 2, al * 255])

    e = Image.fromarray(((edge < 1) & (a[..., 3] > 0)).astype('u1') * 255).resize((W * K, H * K), 0)
    core = np.array(e, 'f4') / 255
    glow = np.array(e.filter(ImageFilter.GaussianBlur(6)), 'f4') / 255 * 1.6
    rim = np.dstack([np.full(core.shape, 255.), 150 + 80 * core, 60 + 110 * core, np.clip(core + glow, 0, 1) * 255 * solid])

    # the back: a plate of brass with cogs
    b = np.dstack([np.clip(104 - (y - 11) * 3.4 + 22 * n, 30, 200)] * 3) * np.array([1, .68, .36]) * (.55 + .2 * big[..., None])
    b = np.where((edge < 2)[..., None], b * 1.7, b)
    for i, cx in enumerate(range(10, W, 20)):
        ang, q = np.arctan2(y - 11, x - cx), np.hypot(x - cx, y - 11)
        cog = (q < 6.2 + 1.7 * (np.cos(ang * 8 + i * np.pi) > .1)) & (q > 2.4)
        b[cog] = np.array([198, 138, 66]) * (.72 + .5 * n[cog][:, None]) * np.where(q[cog] > 5.6, 1.1, .8)[:, None]
    back = np.dstack([b, a[..., 3]]).repeat(K, 0).repeat(K, 1)
    save('plates', np.vstack([base, cracks, rim, back]))


OUT.mkdir(parents=True, exist_ok=True)
sun()
mist()
atlas()
plates()
for n in ('sky', 'far', 'middle', 'near', 'sun', 'halo', 'mist', 'fx', 'plates'):
    (OUT / f'{n}.png.mcmeta').write_text('{"texture": {"blur": true, "clamp": true}}\n')
