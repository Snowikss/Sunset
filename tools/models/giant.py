"""Act 1: the Light itself when it stands up. The boss, after Alex's picture: armour of dark stone over a fire, a burning ball for a head.
Run: python3 tools/models/giant.py. About 5 blocks high as modelled, drawn 1.45 times as large."""
import math
import numpy as np
from kit import Model, noise, ramp, _hash
from mobs import speck, Z3
from workers import aim, slab, cells
from radiants import by, sun, ember, stone_, drum, GOLD

HEAD, HEART = np.array((0, -48, -4.)), np.array((0, -24, -9.5))
R = 10.6


def lit(rgb, px):
    """The fire of the head and of the heart falls on the stone around."""
    for at, k, far in ((HEAD, 2.0, 15), (HEART, .9, 8)):
        d = at - px.p; l = np.linalg.norm(d, axis=1)
        f = np.clip((d / l[:, None] * px.n).sum(1) + .15, 0, 1) * k / (1 + (l / far) ** 2.4)
        rgb = rgb + (f * (.5 + .5 * px.ao))[:, None] * np.array((190, 104, 34)) * (.6 + rgb.mean(1, keepdims=True) / 120)
    return rgb


def rock(seed, lo, hi, line=0):
    """Stone in square patches; line: how many cracks run down a face, always along the grid, as if it had been built."""
    base = stone_(seed, lo, hi, 0)
    def mat(px):
        rgb, glow = lit(base(px)[0], px), Z3(len(px.p))
        if line and px.face in ('north', 'south', 'east', 'west') and px.w > 2.4 and px.h > 4:
            W, H = int(px.w * 2), int(px.h * 2)
            i, j = np.floor(px.u * 2).astype(int), np.floor(px.v * 2).astype(int)
            rng = np.random.default_rng(seed * 1000 + px.seed * 7 + len(px.face) + ord(px.face[0]))
            if rng.random() < .8:
                on = np.zeros((H + 2, W + 2), bool)
                for _ in range(line):
                    x, y = rng.integers(1, max(2, W - 2)), rng.integers(0, max(1, H // 3))
                    while y < H:
                        n = rng.integers(3, 9); on[y:y + n, x:x + 1 + (rng.random() < .3)] = True; y += n
                        if y >= H or rng.random() < .22: break
                        k = int(rng.integers(-7, 8)); nx = int(np.clip(x + k, 0, W - 1)); on[min(y, H), min(x, nx):max(x, nx) + 1] = True; x = nx
                m = on[np.clip(j, 0, H), np.clip(i, 0, W)]
                near = np.zeros_like(on); near[1:] |= on[:-1]; near[:-1] |= on[1:]; near[:, 1:] |= on[:, :-1]; near[:, :-1] |= on[:, 1:]
                rim = near[np.clip(j, 0, H), np.clip(i, 0, W)] & ~m
                rgb[rim] = rgb[rim] * .8 + (34, 15, 3)
                c = ramp(cells(px, 303, .5), (255, 150, 40), (255, 222, 130))
                rgb[m] = c[m] * .36; glow[m] = c[m] * .64
        return rgb, None, glow
    return mat


STONE = rock(511, (44, 37, 48), (92, 80, 94))
CRACK = rock(521, (42, 35, 46), (88, 76, 90), 1)
CRACK2 = rock(531, (40, 34, 44), (82, 72, 86), 2)
DEEP = rock(541, (24, 19, 27), (46, 38, 48))
PLATE = rock(551, (58, 49, 60), (112, 98, 110))


def hot(px):
    """White heat: eyes, heart, the spike of the crown."""
    c = ramp(cells(px, 561, .5), (255, 214, 120), (255, 250, 226))
    return c * .3, None, c * .75


def eye(side):
    def mat(px):
        rgb, _, glow = PLATE(px)
        if px.face == 'north':
            x, y = (px.fu - .5) * px.w * side, (px.fv - .5) * px.h       # x grows outward
            x, y = np.floor(x * 2) / 2 + .25, np.floor(y * 2) / 2 + .25
            mid = .1 - x * .25                                        # the inner corner hangs lower: a frown
            m = (np.abs(x) < 2.3) & (np.abs(y - mid) < .95 - .1 * np.abs(x + .3))
            edge = (np.abs(x) < 3) & (np.abs(y - mid) < 1.7) & ~m
            rgb[edge] = rgb[edge] * .35
            rgb[m] = (90, 78, 50); glow[m] = (200, 186, 140)
        return rgb, None, glow
    return mat


def molten(px):
    """Fire that has begun to set: a dark crust with white seams."""
    a, b = noise(px.p, .34, 577), noise(px.p, .9, 578)
    c = ramp(np.clip(a * .8 + b * .2, 0, 1), (112, 36, 12), (196, 88, 22), (244, 158, 54), (255, 226, 150))
    seam = np.abs(a - .5) < .035
    c[seam] = (255, 236, 176)
    return c * .36, None, c * .62


def cloak(px):
    """A mantle of stone sheets, its lower edge still burning."""
    rgb, _, glow = CRACK(px)
    rgb *= (1 - .12 * (np.floor(px.u * .7 + px.seed) % 2))[:, None]
    k = px.v > px.h - .6 - 2 * cells(px, 571, .5)
    if px.face not in ('up', 'down') and 'hem' in px.part:
        rgb[k] = (110, 52, 18); glow[k] = (170, 88, 28)
    return rgb, None, glow


def giant():
    m = Model('light_giant', (512, 512))
    r = m.root
    shells = [0]
    def shell(p):
        """What is stone on a limb hangs on a part of its own: in the third phase there is only the fire."""
        shells[0] += 1; return p.part(f'shell{shells[0] - 1}', (0, 0, 0))
    # ---- legs: pillars that come out of the fire under the mantle
    for s, n in ((-1, 'r'), (1, 'l')):
        a, L = aim(r, f'leg_{n}', (5.5 * s, -7, 0), (6.6 * s, 8, -1.5)); a.box(-3, -1, -3, 6, L + 1, 6, sun); shell(a).box(-3.8, 1, -3.9, 7.6, L - 4, 7.8, CRACK)
        k, L = aim(a, f'shin_{n}', (6.6 * s, 8, -1.5), (7.2 * s, 20.5, .5))
        k.box(-2.6, -1, -2.6, 5.2, L + 1, 5.2, sun); shell(k).box(-4.3, 2.4, -4.5, 8.6, L - 2, 9, CRACK2).box(-3.4, -2.4, -5.6, 6.8, 5.2, 3, PLATE)
        f = k.part(f'foot_{n}', (0, L - .4, 0), (-9.1, 0, 2 * s)).box(-4.9, 0, -8, 9.8, 4, 13, STONE)
        for i in range(3): f.box(-4.7 + i * 3.25, 1, -10.4 + abs(i - 1) * .8, 2.9, 3, 3.4, PLATE)
    hips = r.part('hips', (0, -8, 0))
    hips.box(-5.6, -4, -4, 11.2, 7, 8, sun); hs = shell(hips); hs.box(-8.4, -5, -5.6, 16.8, 3, 11.2, PLATE).box(-7.8, -2.4, -5, 15.6, 3, 10, STONE)
    hs.box(-2.4, -5.6, -7, 4.8, 4.4, 1.8, GOLD).box(-1.3, -4.5, -7.4, 2.6, 2.3, .8, hot)
    # sheets of the mantle below the belt, open in front
    for i in range(13):
        a = math.radians(38 + i * 284 / 12 + 180); x, z = math.sin(a), math.cos(a); up = (i * 3 % 4) * 1.5
        p, L = aim(hips, f'sheet{i}', (8 * x, -12, 5.4 * z), (12.2 * x, 4, 9.4 * z + (1.5 if z > 0 else 0)), (x, 0, z)); p.box(-2.7, 0, -.7, 5.4, L + .4, 1.4, cloak)
        q, L = aim(p, f'sheet_hem{i}', (12.2 * x, 4, 9.4 * z + (1.5 if z > 0 else 0)), (14.2 * x, 15.5 + up, 11.6 * z + (3.4 if z > 0 else 0)), (x, 0, z)); q.box(-2.9, 0, -.6, 5.8, L, 1.2, cloak)
    for s, n in ((-1, 'r'), (1, 'l')): slab(hips, f'tasset_{n}', (3.6 * s, -10, -6.2), (4.6 * s, 3, -8.6), 5.2, 1.5, CRACK, (0, 0, -1))
    slab(hips, 'loin', (0, -9.6, -6.4), (0, 6.5, -8), 3.4, 1, cloak, (0, 0, -1))
    # ---- torso: a furnace in armour
    t = r.part('torso', (0, -12, 0), (4, 0, 0))
    t.box(-6.5, -21, -4.5, 13, 11, 9, sun).box(-4.6, -10.5, -3.8, 9.2, 11.5, 7.6, sun); shell(t).box(-7.2, -5.6, -5.6, 14.4, 4.6, 11, CRACK).box(-8, -10.5, -6.2, 16, 4.6, 12, CRACK2)
    for s, n in ((-1, 'r'), (1, 'l')):
        t.part(f'breast_{n}', (6.3 * s, -16, -4.6), (-7, -11 * s, 3 * s)).box(-4, -6, -3.6, 8, 10.6, 5, CRACK2)
        t.part(f'flank_{n}', (9.4 * s, -14, .5), (0, 0, -6 * s)).box(-2.2, -7, -5.2, 4.4, 12.5, 11, CRACK)
        t.part(f'rib_{n}', (4.6 * s, -6.6, -6.2), (0, -6 * s, -10 * s)).box(-3.3, -1.5, -1, 6.6, 2.8, 2, PLATE)
        t.part(f'back_{n}', (5.2 * s, -13, 5.6), (5, 8 * s, 0)).box(-4.9, -8, -1.4, 9.8, 15, 3, CRACK2)
    for i in range(5): t.part(f'spine{i}', (0, -20 + i * 4.4, 7.4), (-30, 0, 0)).box(-1.2, -2.8 + i * .2, -.9, 2.4, 5 - i * .5, 1.8, PLATE)
    # the heart: a square frame with a white square in it, lines of fire run off it
    c = t.part('heart', (0, -13, -8.1), (-6, 0, 0))
    c.box(-3.1, -3.1, .4, 6.2, 6.2, 1.4, DEEP).box(-1.7, -1.7, -.2, 3.4, 3.4, 1, hot)
    for s in (-1, 1): c.box(2.5 * s - .6, -3.1, -.5, 1.2, 6.2, 1.5, ember).box(-1.9, 2.5 * s - .6, -.5, 3.8, 1.2, 1.5, ember)
    c.box(-.55, -8.4, .1, 1.1, 5.4, .9, ember).box(-.55, 3.1, .2, 1.1, 7, .9, ember)
    for s in (-1, 1): c.box(5.0 * s - 2, -1.9, .1, 4, .8, .8, ember).box(4.8 * s - 1.8, 1.3, .2, 3.6, .8, .8, ember).box((6.9 * s) - .4, -5, .2, .8, 3.9, .8, ember)
    # collar: blocks that do not quite touch
    for i, (a, y, w, h, tilt) in enumerate(((-38, -21.6, 6, 4.6, -14), (38, -21.2, 6.4, 4, -12), (-84, -22.8, 7, 6, -16), (84, -22.4, 7, 6.6, -18), (-132, -23.6, 7, 7.4, -14), (132, -23.2, 7, 6.6, -14), (180, -24, 7.4, 8.4, -12), (0, -21, 6, 3.4, -10))):
        t.part(f'collar{i}', (0, y - 1.2, .6), (0, -a, 0)).part(f'collar{i}_a', (0, 0, -7.4), (-tilt, 0, 0)).box(-w / 2, -h / 2, -1.3, w, h, 2.4, (CRACK, PLATE)[i % 2])
    # ---- the cape from the shoulders
    for i in range(9):                                          # five links each, so that the wind can run down it
        k = (i - 4) / 4; end = 19 - (i * 5 % 4) * 1.8
        at = [np.array(((13 + 7.5 * u) * k, -33.5 + 1.2 * abs(k) * (1 - u) + (end + 33.5) * u, 6.2 - 2.4 * abs(k) + (12.5 - 3 * k * k) * u ** .8)) for u in (0, .2, .4, .6, .8, 1)]
        p = t
        for j in range(5):
            p, L = aim(p, f'cape{i}' if j == 0 else f'cape{i}_{j}' if j < 4 else f'cape_hem{i}', at[j], at[j + 1], (0, 0, 1)); w = 4.7 + j * .28; p.box(-w / 2, 0, -.55, w, L + .35, 1.1, cloak)
    # ---- arms: between the plates there is only fire
    for s, n in ((-1, 'r'), (1, 'l')):
        sh, el, wr = np.array((15.4 * s, -31, 0)), np.array((17.9 * s, -15.5, .8)), np.array((18.5 * s, 1, -2.2))
        p = t.part(f'pad_{n}', (14.0 * s, -20.6, 0), (0, 0, 12 * s))
        p.box(-6.2, -1.8, -6.8, 12.4, 3.6, 13.6, CRACK).box(-5, -4, -5.6, 10, 2.4, 11.2, STONE).box(-3.4, -5.8, -4, 6.8, 2, 8, PLATE).box(4.6 if s > 0 else -7.2, .4, -4.4, 2.6, 5, 8.8, CRACK)
        p.part(f'horn_{n}', (3.2 * s, -4.6, 0), (0, 0, 20 * s)).box(-1.3, -6.4, -1.4, 2.6, 6.6, 2.8, PLATE).box(-.8, -8, -.9, 1.6, 2, 1.8, ember)
        a, L = aim(t, f'arm_{n}', sh, el); a.box(-2.4, 0, -2.4, 4.8, L + 1, 4.8, sun); shell(a).box(-3.7, 2.4, -3.9, 7.4, L - 5, 7.8, CRACK2)
        f, L = aim(a, f'fore_{n}', el, wr); f.box(-2.2, -1, -2.2, 4.4, L + 2, 4.4, sun); shell(f).box(-3.9, 1.4, -4.1, 7.8, 4, 8.2, PLATE).box(-4.3, 5.6, -4.5, 8.6, L - 7, 9, CRACK2).box(-4.6, L - 2.2, -4.8, 9.2, 1.7, 9.6, GOLD)
        slab(f, f'fin_{n}', el + (4.5 * s, -3, .4), el + (4.9 * s, 10, -.6), 4.4, 1.4, PLATE, (s, 0, 0), 0)
        h = f.part(f'hand_{n}', (0, L - .2, 0), (-8, 0, 1.5 * s)); m.worn.add(f'rays_{n}'); q = h.part(f'rays_{n}', (0, 0, 0)).box(-2.6, -1, -3.8, 5.2, 7, 7.6, molten)
        for i in range(4): q.part(f'ray_{n}{i}', (0, 5.6, -2.85 + i * 1.9), (-9 + 6 * i, 0, 5 * s)).box(-.95, 0, -.8, 1.9, 7 - abs(i - 1.5), 1.6, sun).box(-.5, 6, -.5, 1, 5.5 - abs(i - 1.5), 1, hot)
        q.part(f'ray_{n}t', (-2.2 * s, 1.5, -3.6), (-34, 0, 12 * s)).box(-.9, 0, -.9, 1.8, 6.5, 1.8, sun)
        h = h.part(f'glove_{n}', (0, 0, 0)).box(-3.5, 0, -3.3, 7, 6, 6.6, STONE).box(3.2 if s > 0 else -4, 1.2, -2.2, .8, 3.4, 4.4, ember)
        for i in range(4):
            g = h.part(f'finger_{n}{i}', (.9 * s, 5.6, -2.55 + i * 1.7), (0, 0, (8 + 3 * i) * s)).box(-1.05, 0, -.8, 2.1, 4.6, 1.6, PLATE)
            g.part(f'finger_{n}{i}b', (0, 4.3, 0), (0, 0, 26 * s)).box(-.95, 0, -.75, 1.9, 3.8, 1.5, CRACK if i % 2 else STONE)
        g = h.part(f'thumb_{n}', (-1.4 * s, 1.6, -3.4), (-30, 0, 4 * s)).box(-1, 0, -1, 2, 3.6, 2, PLATE); g.part(f'thumb_{n}b', (0, 3.3, 0), (22, 0, 14 * s)).box(-.9, 0, -.9, 1.8, 2.8, 1.8, STONE)
    # ---- the hammer of the second phase: a small sun shut up in what has fallen off him. Every piece is a part, it comes together in the air
    hm = by(m, 'hand_r').part('hammer', (0, 3.6, 0))
    def piece(name, at, rot=(0, 0, 0)):
        m.worn.add(name); return hm.part(name, at, rot)
    piece('haft_a', (0, 0, -2)).box(-1.5, -1.5, -11, 3, 3, 24, STONE).box(-1.9, -1.9, 10.5, 3.8, 3.8, 3.4, GOLD).box(-1.8, -1.8, -6, 3.6, 3.6, 1.4, GOLD).box(-1.8, -1.8, 4, 3.6, 3.6, 1.4, GOLD)
    piece('haft_b', (0, 0, -19)).box(-1.6, -1.6, -9, 3.2, 3.2, 13.5, CRACK2).box(-2.2, -2.2, 1.6, 4.4, 4.4, 2, GOLD)
    piece('core', (0, 0, -32)).box(-4, -9, -4.4, 8, 18, 8.8, sun).box(-4.4, -2, -4.8, 8.8, 4, 9.6, hot)
    for s, n in ((-1, 'a'), (1, 'b')):
        piece(f'face_{n}', (0, 11.6 * s, -32)).box(-6.6, -3.6, -7, 13.2, 7.2, 14, CRACK2).box(-5.6, 2.9 * s - 1.5, -6, 11.2, 3, 12, PLATE)
        piece(f'band_{n}', (0, 6.2 * s, -32)).box(-5.6, -1.2, -6, 11.2, 2.4, 12, GOLD)
        piece(f'cheek_{n}', (5.0 * s, 0, -32), (0, 0, 2 * s)).box(-1, -7.2, -3, 2, 14.4, 6, CRACK)
        piece(f'rib_h{n}', (0, 4.0 * s, -37.6), (0, 0, 0)).box(-3, -2.4, -1, 6, 4.8, 2, PLATE)
    piece('thorn', (0, 0, -37)).box(-1.5, -1.5, -7, 3, 3, 7, PLATE).box(-.9, -.9, -9.5, 1.8, 1.8, 3, hot)
    # ---- the third phase: what was shut up in the stone. Broad as a cloud, no legs at all: a storm of fire instead of them, and wings
    for n in ('mantle', 'skirt', 'wing_r', 'wing_l', 'brawn_r', 'brawn_l', 'brace_r', 'brace_l'): m.worn.add(n)
    mt = t.part('mantle', (0, 0, 0)).box(-12.5, -23, -7.2, 25, 10.5, 14.4, molten).box(-9.4, -13, -6.2, 18.8, 6.5, 12, molten).box(-7.4, -7, -5.4, 14.8, 8, 10.6, molten)
    mt.box(-9.5, -24.6, -6.6, 19, 2, 12.6, GOLD).box(-8, -7.4, -6.4, 16, 1.3, 12.6, GOLD)
    for s, n in ((-1, 'r'), (1, 'l')):
        mt.part(f'slab_{n}', (7.6 * s, -18.4, -7.6), (-6, -14 * s, 7 * s)).box(-3.6, -4.2, -1.6, 7.4, 8.6, 2.6, CRACK2)      # the last of the stone still swims on it
        mt.part(f'slab_{n}2', (6.2 * s, -9.6, -6.6), (4, -12 * s, -9 * s)).box(-3, -1.6, -1, 6, 3.2, 2, PLATE)
    for i in range(6):
        k = i - 2.5; L = 30 - abs(k) * 3
        mt.part(f'flame{i}', (4.4 * k, -21, 6.6), (20, 0, -7 * k)).box(-2.4, 0, -.7, 4.8, L * .55, 1.4, molten).box(-1.7, L * .55, -.6, 3.4, L * .3, 1.2, sun).box(-.7, L * .85, -.5, 1.4, L * .3, 1, hot)
    sk = r.part('skirt', (0, -8, 0)).box(-8.4, -5, -5.8, 16.8, 3, 11.6, GOLD)
    p = sk
    for j, w in enumerate((8.8, 10.8, 10, 8.2, 6.2, 4.2, 2.4)):
        p = p.part(f'tail{j}', (0, -3 if j == 0 else 6.2, 0)); drum(p, f'tail_core{j}_', 0, 6.7, 1.56 * w, molten if j < 4 else sun)
        y = p.part(f'gyre{j}', (0, 3, 0)); n = 7 - j // 2
        for i in range(n):
            ww = 2 * w * math.sin(math.pi / n) * .86; mat = (ember, CRACK2, sun, molten)[(i * 3 + j) % 4]
            y.part(f'gyre{j}_{i}', (0, 0, 0), (0, 360 / n * i + j * 23, 0)).part(f'gyre{j}_{i}a', (0, 0, w), (16, 0, 14)).box(-ww / 2, -3.6, -.8, ww, 7.6, 1.6, mat)
    for s, n in ((-1, 'r'), (1, 'l')):
        L = 15.8; b = by(m, f'arm_{n}').part(f'brawn_{n}', (0, 0, 0)).box(-5.8, -5, -6, 11.6, 11, 12, molten).box(-4.6, 5.6, -4.8, 9.2, L - 5, 9.6, molten)
        b.part(f'cap_{n}', (1.5 * s, -5.4, 0), (0, 0, 14 * s)).box(-6.4, -1.8, -6.6, 12.8, 3.2, 13.2, CRACK2).box(-4, -3.4, -4.4, 8, 2, 8.8, PLATE)
        L = 16.8; b = by(m, f'fore_{n}').part(f'brace_{n}', (0, 0, 0)).box(-5.2, -.5, -5.4, 10.4, L - 1, 10.8, molten).box(-5.9, L - 4.4, -6.1, 11.8, 2.2, 12.2, GOLD).box(-5.8, 1, -6, 11.6, 1.6, 12, GOLD)
        b.part(f'guard_{n}', (6.3 * s, 7, 0), (0, 0, -4 * s)).box(-1, -6, -4.4, 2, 12.5, 8.8, CRACK2)
        w = t.part(f'wing_{n}', (7 * s, -18, 8), (0, -20 * s, 0))
        for i, (a, L) in enumerate(((20, 52), (41, 57), (62, 52), (83, 43), (104, 33), (125, 24))):
            k = i + (6 if s > 0 else 0); m.worn.add(f'lance{k}')
            w.part(f'lance{k}', (0, 0, i * .5), (0, 0, a * s)).box(-3.2, -8 - L * .55, -.6, 6.4, L * .55, 1.2, sun).box(-2.2, -8 - L * .84, -.5, 4.4, L * .3, 1, sun).box(-1.1, -8 - L, -.4, 2.2, L * .17, .8, hot).box(-.6, -8 - L * .82, -1, 1.2, L * .82, 2, hot)
            q = w.part(f'covert{k}', (0, 0, -1.4), (0, 0, (a + 9) * s)); m.worn.add(f'covert{k}'); q.box(-3, -8 - L * .34, -.7, 6, L * .34, 1.4, molten)
            if i < 3: q.part(f'covert{k}s', (0, -11 - i * 5, -1.4), (0, 0, 8 * s)).box(-2.2, -5, -.8, 4.4, 8, 1.8, (CRACK2, PLATE)[i % 2])
    # ---- head: the ball of the Core
    inv = np.linalg.inv(t.world)
    nk = t.part('neck', inv[:3, :3] @ (np.array((0, -34, -1.5)) - t.world[:3, 3]), (-4, 0, 0)).box(-2.4, -6, -2.4, 4.8, 8, 4.8, sun)
    h = nk.part('head', (0, HEAD[1] + 34, HEAD[2] + 1.5))
    b = h.part('ball', (0, 0, 0))
    n = 11
    for i in range(n):
        y = (i + .5) / n * 2 - 1; drum(b, f'ball{i}_', R * (i / n * 2 - 1), 2 * R / n, 2 * R * math.sqrt(1 - y * y) * 1.02, sun)

    def plate(name, yaw, pitch, w, hh, mat, t=1.5, roll=0, far=0.0, x=0, y=0):
        """A plate on the ball: yaw to its left, pitch up; far: how far it has come off."""
        h.part(name, (0, 0, 0), (-pitch, -yaw, 0)).part(name + '_p', (x, y, -R - far), (0, 0, roll)).box(-w / 2, -hh / 2, -t + .7, w, hh, t, mat)
    plate('eye_r', -24, 0, 7, 4.8, eye(-1), 2.2, 9); plate('eye_l', 24, 0, 7, 4.8, eye(1), 2.2, -9)
    plate('brow_r', -40, 21, 9.4, 4.6, CRACK, 2.4, 12); plate('brow_l', 50, 17, 5.8, 4.8, PLATE, 2.4, -14)
    plate('temple_r', -66, -2, 5.6, 9, CRACK2, 2.2, 4, .2); plate('temple_l', 70, 0, 5, 7.6, CRACK, 2.2, -5, .2)
    plate('cheek_r', -40, -23, 7.8, 4.8, CRACK, 2, -16); plate('cheek_r2', -21, -32, 3.6, 4.4, PLATE, 1.8, -10)
    plate('jaw_l', 26, -36, 8, 3.2, PLATE, 2.2, 14); plate('jaw_l2', 54, -28, 3.8, 3.2, STONE, 1.8, 20)
    plate('top_r', -62, 52, 6, 4.6, PLATE, 1.9, 10); plate('top_l', 76, 44, 4.6, 5, STONE, 1.9, -8)
    for i, (yaw, pitch, w, hh) in enumerate(((180, 10, 8, 7), (-142, -8, 6, 6.6), (140, -6, 6.4, 6), (-140, 34, 6.4, 5), (150, 40, 6, 5.4), (180, -34, 7, 4.6), (-105, -26, 5, 4.6), (108, 28, 5, 5))): plate(f'back_plate{i}', yaw, pitch, w, hh, (CRACK2, PLATE, STONE)[i % 3], 1.9, 7 * (i % 3 - 1))
    for i, (yaw, pitch, far, a) in enumerate(((-96, 30, 4.6, 20), (-112, 4, 6.5, -24), (100, -18, 6.2, 30), (-60, 66, 6.5, 12), (78, 62, 7.5, -30), (-84, -34, 5.4, 44))): plate(f'loose{i}', yaw, pitch, 2.4 + i % 3 * .9, 3.8 - i % 2, (PLATE, CRACK)[i % 2], 2.2, a, far)
    for i, (yaw, pitch, far) in enumerate(((-70, 44, 7), (88, 8, 8), (-120, -18, 8), (60, 74, 9), (118, 38, 7), (-40, -56, 6))): plate(f'spark{i}', yaw, pitch, 1.1, 1.1, ember, 1.1, 30 * i, far)
    # the crown: a broken hoop that hangs over the brow, a spike in the middle
    cr = h.part('crown', (0, -R - 1.6, -.5), (-14, 0, 0))
    for i in range(-5, 7):
        if i in (-3, 5): continue
        a = i * 17; g = cr.part(f'hoop{i + 5}', (0, 0, 3), (0, -a, 0)); hh = 2.2 + (i * 7 % 3) * .4
        g.box(-1.7, -hh, -12, 3.4, hh, 1.6, STONE).box(-1.65, -.1, -11.9, 3.3, .9, 1.4, ember)
        if i in (-5, 3, -1): g.box(-1.2, -hh - 3.8, -12.3, 2.4, 4.8, 2.1, PLATE)
    g = cr.part('spike', (0, 0, -9.6))
    for s in (-1, 1): g.box(1.35 * s - .7, -8, -.7, 1.4, 7, 2, PLATE)
    g.box(-.7, -10.5, -.4, 1.4, 12.5, 1.4, hot).box(-1.9, -1.6, -.9, 3.8, 2.8, 2, ember).box(-.45, 2, -.3, .9, 1.9, .9, hot)
    # two thin orbits
    for j, (rx, rz, tilt) in enumerate(((18.5, 17, (11, 0, 9)), (16, 13, (30, 0, -34)))):
        o = h.part(f'orbit{j}', ((0, 5, 0), (5, -1, 7))[j], tilt).part(f'orbit{j}_spin', (0, 0, 0)); q = 28
        P = lambda i: np.array((rx * math.sin(2 * math.pi * i / q), 0, rz * math.cos(2 * math.pi * i / q)))
        for i in range(q):
            if j == 1 and i in (20, 21): continue
            A, B = ((o.world @ np.append(P(k), 1))[:3] for k in (i, i + 1)); slab(o, f'orbit{j}_{i}', A, B, .75, .45, hot, o.world[:3, 1], .08)
    m.build()


if __name__ == '__main__': giant()
