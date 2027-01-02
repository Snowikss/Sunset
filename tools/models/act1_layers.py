"""The living layers of the circle menu, cut from the picture Alex has chosen. Measures in the code are those of a 1100 x 619 picture."""
import glob, math, os
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage as nd
K = 1.52
src = Image.open(glob.glob('/mnt/project-files/act-1/menu/*.png')[0]).convert('RGB')
W, H = 1100, 619
im = src.resize((round(W * K), round(H * K)), Image.LANCZOS)
a = np.asarray(im).astype(float); HH, WW = a.shape[:2]
yy, xx = np.mgrid[0:HH, 0:WW]; X = (xx + .5) / K - 550; Y = (yy + .5) / K - 292
r = np.hypot(X, Y); ang = np.degrees(np.arctan2(Y, X))
L = np.array([.299, .587, .114])
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../mod/src/main/resources/assets/fadedworld/textures/gui/act1/')
def turn(c): return (ang - c + 180) % 360 - 180
def sector(k, r0, r1, gap):
    d = turn(-90 + 60 * k); e = r * np.sin(np.radians(np.abs(np.abs(d) - 30)))
    return (np.abs(d) < 30) & (r > r0) & (r < r1) & (e > gap)
def save(arr, alpha, name):
    Image.fromarray(np.dstack([np.clip(arr, 0, 255), np.clip(alpha, 0, 1) * 255]).round().astype('uint8')).save(OUT + name, optimize=True)

base = a.copy(); lum = a @ L
# the sector that is lit in the picture takes the frame of its mirror image; its eye is cut out of the picture itself
mir = a[:, ::-1]; mir = np.roll(mir, -round((WW - 1 - 2 * (550 * K - .5))), axis=1)
big = sector(4, 64, 224, 0); base[big] = mir[big]
lb = base @ L
rng = np.random.default_rng(5)
icons, boxes = [], []
plate = base.copy()
# where each thing stands, in the measures of the picture
WHERE = [(494, 105, 608, 199), (641, 178, 728, 278), (634, 306, 738, 418), (485, 378, 614, 486), (366, 304, 464, 418), (361, 179, 463, 277)]
for k, (x0, y0, x1, y1) in enumerate(WHERE):
    rect = (X + 550 > x0) & (X + 550 < x1) & (Y + 292 > y0) & (Y + 292 < y1)
    inner = sector(k, 80, 209, 9) & rect
    dark = np.median(base[sector(k, 84, 205, 13) & (lb < 30)], axis=0)
    if k == 4: m = (np.hypot(X + 134, Y - 69) < 56) & rect & (lum > 104); arr = a
    else: m = inner & (lb > 33); arr = base
    m = nd.binary_closing(m, iterations=5 if k != 4 else 1)
    m = nd.binary_fill_holes(m) if k != 4 else m
    lab, n = nd.label(nd.binary_dilation(m, iterations=6)); size = nd.sum(m, lab, range(1, n + 1))
    keep = np.isin(lab, [i + 1 for i in range(n) if size[i] > 900 or k == 4 and size[i] > 20]) & m
    al = nd.gaussian_filter(nd.binary_dilation(keep, iterations=1).astype(float), .7)
    ys, xs = np.where(al > .02); q = (xs.min() - 2, ys.min() - 2, xs.max() + 3, ys.max() + 3)
    icons.append((arr[q[1]:q[3], q[0]:q[2]], al[q[1]:q[3], q[0]:q[2]])); boxes.append([round(float(v) / K, 1) for v in (q[0], q[1], q[2] - q[0], q[3] - q[1])])
    hole = nd.binary_dilation(keep, iterations=12) & sector(k, 78, 211, 7) | inner
    plate[hole] = dark + rng.normal(0, 1.2, hole.sum())[:, None] + 7 * np.clip(1 - np.abs(r[hole] - 145) / 70, 0, 1)[:, None] * np.array([.5, .35, .9])
# all six plates are made of the cleanest half of one, so that they fit each other
fold = np.radians(-30 + np.abs((ang + 90 + 30) % 60 - 30))
plate = np.stack([nd.map_coordinates(plate[..., c], [(292 + np.sin(fold) * r) * K - .5, (550 + np.cos(fold) * r) * K - .5], order=1, mode='nearest') for c in range(3)], -1)
plate *= (1.02 - .16 * Y / 226)[..., None]
# what is not a frame is one even dark field
for k in range(6):
    s0 = sector(k, 74, 214, 4); f = nd.binary_dilation((plate @ L > 48) & s0, iterations=3)
    f = nd.binary_opening(f, iterations=2); q = s0 & ~f & sector(k, 82, 207, 9); w = nd.gaussian_filter(q.astype(float), 2.5)[..., None] * q[..., None]
    even = np.array([19, 15, 30.]) + 12 * np.clip(1 - np.abs(r - 140) / 75, 0, 1)[..., None] * np.array([.6, .4, 1]) + rng.normal(0, 1.1, r.shape)[..., None]
    plate = plate * (1 - w) + even * w
# the six plates with their frames and the hub; the arcs in the middle are drawn by the game
hub = r < 58; plate[hub] = np.array([13, 9, 22]) + rng.normal(0, .8, hub.sum())[:, None]
pa = np.clip((226 - r) / 1.5, 0, 1)
c0, c1 = round((550 - 230) * K), round((550 + 230) * K); d0, d1 = round((292 - 230) * K), round((292 + 230) * K)
save(plate[d0:d1, c0:c1], pa[d0:d1, c0:c1], 'plates.png')
# the broken ring outside of them, unrolled, without the flags, the hand and the plaque that lie over it
N, V = 2048, 84; R0, R1 = 222, 278
th = (np.arange(N) + .5) / N * 360; rr = R0 + (np.arange(V) + .5) / V * (R1 - R0)
def polar(arr, deg, rad):
    px = (550 + np.cos(np.radians(deg)) * rad) * K - .5; py = (292 + np.sin(np.radians(deg)) * rad) * K - .5
    return np.stack([nd.map_coordinates(arr[..., c], [py, px], order=1, mode='nearest') for c in range(3)], -1)
src_deg = th.copy()
def good(d): return not (abs((d - 0 + 180) % 360 - 180) < 34 or abs((d - 180 + 180) % 360 - 180) < 34 or abs((d + 90 + 180) % 360 - 180) < 14 or abs((d - 90 + 180) % 360 - 180) < 22)
clean = [d for d in th if good(d)]
# every quarter is the clean piece between 36 and 68 degrees or its neighbour
seg = [(36, 67), (113, 144), (216, 255), (285, 324)]
strip = []; i = 0
while len(strip) < N:
    s, e = seg[i % 4]; n = round((e - s) / 360 * N); strip += list(np.linspace(s, e, n, endpoint=False)); i += 1
strip = np.array(strip[:N])
G, RR = np.meshgrid(strip, rr)
ring = polar(base, G, RR); rl = ring @ L
al = np.clip((rl - 34) / 22, 0, 1) * np.clip((R1 - RR) / 6, 0, 1) * np.clip((RR - R0) / 2, 0, 1)
save(ring, al, 'rim.png')
def cut(x0, y0, x1, y1, name, lo, hi, arr=base):
    s = np.s_[round(y0 * K):round(y1 * K), round(x0 * K):round(x1 * K)]; q = arr[s]; l = q @ L
    al = np.clip((l - lo) / (hi - lo), 0, 1); al = np.maximum(al, nd.binary_fill_holes(al > .6)); 
    save(q, nd.gaussian_filter(al, .5), name)
fl = base.copy(); fl[((X < -272) | (X > -242)) & (Y > -112)] = 0; fl[Y > -3] = 0; cut(268, 168, 323, 292, 'flag.png', 34, 52, fl)
cap = base.copy(); q = (np.abs(X) < 72) & (Y > 253) & (Y < 284); cap[q] = np.median(base[(np.abs(X + 82) < 6) & (Y > 253) & (Y < 284)], axis=0); cap[(Y < 246) & (np.abs(X) > 14)] = 0; cap[Y < 238] = 0
cut(355, 515, 745, 600, 'plaque.png', 34, 52, cap)
# the icons side by side
w = max(i[0].shape[1] for i in icons); h = max(i[0].shape[0] for i in icons)
A = np.zeros((h * 2, w * 3, 4))
for k, (c, al) in enumerate(icons):
    y, x = k // 3 * h, k % 3 * w; A[y:y + c.shape[0], x:x + c.shape[1], :3] = c; A[y:y + c.shape[0], x:x + c.shape[1], 3] = al * 255
Image.fromarray(np.clip(A, 0, 255).astype('uint8')).save(OUT + 'things.png', optimize=True)
# the stones of the lower corners
sl = base @ L
ramp = lambda v, p, q: np.clip((v - p) / (q - p), 0, 1)
st = np.maximum(ramp(np.abs(X) + (Y - 103) * .9, 405, 430) * ramp(Y, 150, 168), ((sl > 58) & (np.abs(X) > 395) & (Y > 92)) * 1.)
y0 = round(385 * K); save(base[y0:], nd.gaussian_filter(st, .8)[y0:], 'stones.png')
# soft light for particles and halos
g = 64; gy, gx = np.mgrid[0:g, 0:g]; gr = np.hypot(gx - 31.5, gy - 31.5) / 32
gl = np.clip(1 - gr, 0, 1); save(np.full((g, g, 3), 255.), gl ** 2.2 * .75 + np.clip(1 - gr * 4.5, 0, 1) * .5, 'glow.png')
d = np.clip(32 - np.hypot(gx - 31.5, gy - 31.5), 0, 1); save(np.full((g, g, 3), 255.), d, 'disc.png')
print('things', (w, h), [(round(i[0].shape[1]), i[0].shape[0]) for i in icons]); print('boxes', boxes)
bg = Image.new('RGBA', (A.shape[1], A.shape[0]), '#402060'); bg.alpha_composite(Image.open(OUT + 'things.png')); bg.save('/tmp/things.png')
P = Image.open(OUT + 'plates.png'); bg = Image.new('RGBA', (1450, 1250), '#30204a'); bg.alpha_composite(P, (0, 0))
for n, at in (('flag.png', (720, 0)), ('plaque.png', (720, 300)), ('glow.png', (1200, 20))): bg.alpha_composite(Image.open(OUT + n), at)
q = Image.open(OUT + 'rim.png'); bg.alpha_composite(q.crop((0, 0, 1450, q.height)), (0, 720)); q = Image.open(OUT + 'stones.png'); q = q.resize((1450, round(q.height * 1450 / q.width))); bg.alpha_composite(q, (0, 830)); bg.save('/tmp/layers.png')
