"""The quiet place beyond the Wall. SPOILERS: play first. Run: python3 tools/models/quiet.py (needs numpy and Pillow)."""
import json, math, os, sys
import numpy as np
from PIL import Image
from core import el
from folk import RES, speck
from kit import Model, noise, ramp

T = 'fadedworld:block/'
DATA = os.path.join(RES, '..', '..', 'data')
Z3 = lambda n: np.zeros((n, 3))


# ==== the one who tends the blooms ================================================================================
def robe(px):
    """Dusk-blue cloth that frays and thins toward the ground, with a pale thread sewn along the hem."""
    n = noise(px.p * (1.5, .13, 1.5), 1, 11 + px.seed)
    rgb = ramp(n, (22, 26, 42), (46, 54, 80), (80, 92, 124)) + speck(px, 12, 8)
    down = np.clip((px.p[:, 1] - 8) / 16, 0, 1)
    rgb *= (1 - .4 * down)[:, None]
    fold = np.abs(px.local[:, 0]) > px.w / 2 - .5
    rgb[fold] *= .72
    glow = Z3(len(px.p))
    a = np.full(len(px.p), 255.)
    if px.part.endswith('_tip'):
        x = px.local[:, 0]
        end = .80 + .2 * noise(px.p * (2, 0, 2), 1, 13 + px.seed) - .22 * (np.abs(x) / (px.w / 2)) ** 2
        a[px.fv > end] = 0
        sewn = np.abs(px.fv - (.5 - .1 * np.cos(x * 2.1))) < .045
        rgb[sewn] = (92, 108, 150)
        glow[sewn] = (6, 9, 18)
    return rgb, a, glow


def sepal(px):
    """The hood and the mantle: long petals, pale at the rim, with a dark vein; each is cut to a leaf by its transparency."""
    x, long = np.abs(px.local[:, 0]) / max(px.w / 2, .01), px.box.span
    t = long[0] + (long[1] - long[0]) * px.fv           # 0 at the root of the petal, 1 at its tip
    wide = np.clip(.60 + 1.5 * t, 0, 1) * np.sqrt(np.clip(1 - np.clip((t - .52) / .48, 0, 1) ** 2, 0, 1))
    n = noise(px.p * (1.6, .22, 1.6), 1, 21 + px.seed)
    rgb = ramp(n * .25 + t * .72, (44, 54, 92), (92, 108, 158), (160, 178, 216), (228, 236, 250)) + speck(px, 22, 4)
    rgb[x < .13] *= .74
    side = np.abs((px.fv * px.h + np.abs(px.local[:, 0]) * .9) % 2.6 - .5) < .3
    rgb[side & (x > .13)] *= .92
    rim = x > wide - .24
    rgb[rim] = rgb[rim] * .7 + np.array((226, 234, 250)) * .3
    a = np.full(len(px.p), 255.)
    a[x > wide + .02] = 0
    return rgb, a


def thread(px):
    """One thread of light from each shut eye, like a tear that never fell; a bead at the end."""
    x = px.local[:, 0]
    on = np.abs(np.abs(x) - 1.25) < .26
    a, glow = np.where(on, 190., 0), Z3(len(px.p))
    rgb = ramp(noise(px.p, 1, 61), (170, 188, 224), (222, 232, 250))
    rgb *= .72
    if px.part.endswith('_tip'):
        end = np.where(x < 0, .8, .3)
        a[px.fv > end] = 0
        bead = on & (px.fv <= end) & (px.fv > end - .15)
        glow[bead] = (70, 96, 140)
        rgb[bead] = (240, 246, 255)
    return rgb, a, glow


def mask(px):
    """A calm face of old porcelain. The eyes are shut."""
    n = noise(px.p, .5, 71) * .6 + noise(px.p, 1.6, 72) * .4
    rgb = ramp(n, (196, 204, 224), (226, 232, 244), (246, 249, 255)) + speck(px, 73, 5)
    glow = Z3(len(px.p)) + (26, 29, 40)
    if px.part in ('cheek_r', 'cheek_l') and px.face == 'north':
        c = np.floor(np.abs(px.local[:, 0]) * 2).astype(int)        # pixels from the nose outward
        row = np.floor((px.local[:, 1] + 5.5) * 2).astype(int)      # and down from the brow
        shut = np.array([5, 6, 6, 5])[np.clip(c, 0, 3)]
        rgb[(row < shut) & (row > 2) & (c > 0)] *= .88
        lid, lash = (row == shut) & (c > 0), (row == shut + 1) & (c == 3)
        rgb[lid] = (44, 56, 98)
        rgb[lash] = (92, 106, 150)
        glow[lid | lash] = 0
        rgb[(row > 7) & (c > 1)] *= .9
        mouth = (px.local[:, 1] > -1.02) & (px.local[:, 1] < -.5) & (c == 0)
        rgb[mouth] = (128, 142, 180)
    return rgb, None, glow


def dark(px):
    n = noise(px.p, .5, 31)
    return ramp(n, (9, 11, 19), (20, 24, 38)) + speck(px, 32, 5), np.full(len(px.p), 255.)


def hand(px):
    """Fingers like thin peeled twigs, paler toward the ends."""
    n = noise(px.p * (1.4, .4, 1.4), .9, 33)
    rgb = ramp(n, (52, 60, 86), (96, 108, 140), (136, 148, 178)) + speck(px, 34, 6)
    if px.part.endswith('b'): rgb = rgb * .6 + np.array((190, 202, 226)) * .4 * px.fv[:, None] + rgb * .4 * (1 - px.fv[:, None])
    return rgb, np.full(len(px.p), 255.)


def petal(px):
    n = noise(px.p, 1.2, 41)
    rgb = ramp(n, (166, 192, 236), (216, 230, 250), (244, 248, 255))
    return rgb, None, rgb * .5


def stalk(px): return ramp(noise(px.p, 1, 42), (48, 70, 84), (84, 112, 120)), None


def leaf(parent, name, pivot, turn, bends, lengths, width):
    """A petal of two or three bent pieces, hung so that Strips can sway it: name, name_a, name_tip."""
    c = parent.part(name, pivot, (0, turn, 0))
    total, at = sum(lengths), 0
    k = c
    for i, (bend, long) in enumerate(zip(bends, lengths)):
        last = i == len(lengths) - 1
        k = k.part(name + ('_a' if i == 0 else '_tip' if last else '_b'), (0, lengths[i - 1] if i else 0, 0), (bend, 0, 0))
        k.box(-width / 2, 0, 0, width, long, 0, sepal)
        k.boxes[-1].span = (at / total, (at + long) / total)
        at += long
    return c


def stillkin():
    m = Model('stillkin', (128, 128))
    r = m.root
    body = r.part('body', (0, 10, 0))
    body.box(-1.75, -1, -1.25, 3.5, 13, 2.5, dark)
    # two skirts: a wide one to the ground and a short one over it
    for i in range(11):
        t = i / 11 * 2 * math.pi
        c = body.part(f'robe{i}', (math.sin(t) * 1.7, -1, -math.cos(t) * 1.3), (0, -math.degrees(t), 0))
        k = c.part(f'robe{i}_a', (0, 0, 0), (-12, 0, 0)).box(-1.5, 0, 0, 3, 8, 0, robe)
        k.part(f'robe{i}_tip', (0, 8, 0), (-7, 0, 0)).box(-1.75, 0, 0, 3.5, 7, 0, robe)
    for i in range(8):
        t = (i + .5) / 8 * 2 * math.pi
        leaf(body, f'skirt{i}', (math.sin(t) * 1.8, -1.5, -math.cos(t) * 1.4), -math.degrees(t), (-24, 9), (4, 5 + i % 3), 3)
    chest = body.part('chest', (0, 0, 0), (7, 0, 0))
    chest.box(-1.75, -6, -1.25, 3.5, 6.5, 2.5, robe).box(-2.25, -12, -1.5, 4.5, 6.5, 3, robe).box(-3, -12.25, -1.25, 6, 1.5, 2.5, robe)
    # the mantle of petals over the shoulders
    for i in range(9):
        t = (i + .5) / 9 * 2 * math.pi
        leaf(chest, f'mantle{i}', (math.sin(t) * 1.5, -12.75, -math.cos(t) * 1.0), -math.degrees(t), (-58, 36), (2.5, 4 + (i * 2) % 3), 3)
    neck = chest.part('neck', (0, -12.25, 0), (16, 0, 0))
    neck.box(-.75, -3, -.75, 1.5, 3.5, 1.5, dark)
    head = neck.part('head', (0, -2.75, 0), (-14, 0, 0))
    head.box(-1.75, -5.5, -1.25, 3.5, 5, 3, dark).box(-1.25, -6, -1, 2.5, 1, 2.5, dark)
    # three planes of a mask that narrow to the chin
    for s, n in ((-1, 'r'), (1, 'l')):
        q = head.part(f'cheek_{n}', (0, 0, -2.1), (0, -24 * s, 0))
        q.box(-2 if s < 0 else 0, -5.5, 0, 2, 4, .5, mask).box(-1.5 if s < 0 else 0, -1.5, 0, 1.5, 1, .5, mask).box(-1 if s < 0 else 0, -.5, 0, 1, .75, .5, mask)
        q.box(-1.5 if s < 0 else 0, -6, 0, 1.5, .5, .5, mask)
    head.box(-.25, -3, -2.3, .5, 1, .5, mask)
    head.part('front', (0, -2.2, -2.45), (0, 0, 0)).box(-1.25, 0, 0, 2.5, 3, 0, thread).part('front_tip', (0, 3, 0), (3, 0, 0)).box(-1.25, 0, 0, 2.5, 3.5, 0, thread)
    # the hood: a bud that hangs upside down and has just begun to open
    H = ((0, 0, -84, (2, 1.6, 1), 52, 20, 3), (1, 58, -62, (2.4, 4, 3.5), 36, 18, 3.6), (2, -58, -62, (2.4, 4, 3.5), 36, 18, 3.6), (3, 100, -54, (2.4, 5, 5), 40, 16, 4),
         (4, -100, -54, (2.4, 5, 5), 40, 16, 4), (5, 150, -56, (2.6, 6, 7), 36, 12, 4.2), (6, -150, -56, (2.6, 6, 7), 36, 12, 4.2), (7, 180, -44, (3, 7, 8), 30, 10, 4))
    for i, turn, b0, ln, b1, b2, w in H:
        t = math.radians(turn)
        leaf(head, f'veil{i}', (math.sin(t) * .5, -6.9 + (.15 if i % 2 else 0), .25 - math.cos(t) * .5), -turn, (b0, b1, b2 if i else -14), ln, w)
    head.box(-.5, -7.5, -.25, 1, 1, 1, stalk)
    st = head.part('stem', (0, -7.25, .25), (-24, 0, 0)).box(-.25, -2, -.25, .5, 2, .5, stalk)
    st.part('stem_b', (0, -2, 0), (-38, 0, 0)).box(-.25, -2.5, -.25, .5, 2.5, .5, stalk)
    for s, n in ((-1, 'r'), (1, 'l')):
        a = chest.part(f'arm_{n}', (2.9 * s, -11.5, 0), (-26, 0, -7 * s))
        a.box(-.75, 0, -.75, 1.5, 8, 1.5, robe)
        f = a.part(f'fore_{n}', (0, 7.5, 0), (-64, 0, 30 * s))
        f.box(-.5, 0, -.5, 1, 6.5, 1, hand).box(-1, -.25, -1, 2, 3, 2, robe)
        # a sleeve that opens like a bell and hangs from the arm
        for i, (x, turn) in enumerate(((0, 180), (-1, 90), (1, -90))):
            c = f.part(f'sleeve_{n}{i}', (x, 1.5, 1 if not x else 0), (0, 0, 0))
            c.part(f'sleeve_{n}{i}_a', (0, 0, 0), (58, 0, 0) if not x else (40, 0, 8 * x)).part(f'sleeve_{n}{i}_tip', (0, 0, 0), (0, turn if x else 0, 0)).box(-1.25, 0, 0, 2.5, 6 - abs(x), 0, robe)
        h = f.part(f'palm_{n}', (0, 6.5, 0), (-14, 0, -14 * s)).box(-.75, 0, -.25, 1.5, 1.5, .5, hand)
        for i, x in enumerate((-.75, 0, .75)):
            g = h.part(f'finger_{n}{i}', (x * .75, 1.5, 0), (-10, 0, -16 * x)).box(-.25, 0, -.25, .5, 1.75, .5, hand)
            g.part(f'finger_{n}{i}b', (0, 1.75, 0), (-34, 0, 0)).box(-.25, 0, -.25, .5, 1.75 + (i == 1) * .75, .5, hand)
    b = chest.part('bloom', (0, -5.75, -9), (6, 0, 0))
    b.box(-.25, -1, -.25, .5, 5, .5, stalk).box(-.5, -2, -.5, 1, 1.25, 1, petal)
    for i in range(6): b.part(f'petal{i}', (0, -1, 0), (0, i * 60, 0)).part(f'petal{i}_a', (0, 0, -.4), (-42, 0, 0)).box(-.5, -.25, -1.5, 1, .5, 1.5, petal).part(f'petal{i}_b', (0, 0, -1.5), (24, 0, 0)).box(-.5, -.25, -1.25, 1, .25, 1.25, petal)
    for q in m.boxes: q.top = (q.part.world[:3, :3] @ q.o + q.part.world[:3, 3])[1]
    m.build()


# ==== blocks ======================================================================================================
def grid(n=16):
    y, x = np.mgrid[0:n, 0:n]
    return x, y, np.stack([x.ravel(), y.ravel(), np.zeros(n * n)], 1).astype(float)


def save(rgb, a, name, folder='block'):
    img = np.concatenate([np.clip(rgb, 0, 255), a[..., None]], 2).astype(np.uint8)
    Image.fromarray(img).save(os.path.join(RES, 'textures', folder, name + '.png'))


def flat(name, stops, seed, scale=.5, jitter=10, n=16):
    x, y, p = grid(n)
    rgb = ramp(noise(p, scale, seed), *stops).reshape(n, n, 3) + (np.random.default_rng(seed).random((n, n)) - .5)[..., None] * jitter
    save(rgb, np.full((n, n), 255.), name)


def bark():
    x, y, p = grid()
    n = noise(p * (1.1, .16, 1), 1, 71) * .75 + noise(p, .9, 72) * .25
    rgb = ramp(n, (19, 22, 35), (39, 45, 66), (66, 76, 103)).reshape(16, 16, 3) + (np.random.default_rng(7).random((16, 16)) - .5)[..., None] * 7
    full = np.full((16, 16), 255.)
    save(rgb, full, 'silent_wood')
    r = np.hypot(x - 7.5, y - 7.5)
    save(ramp((np.sin(r * 2.1) * .5 + .5).ravel(), (20, 23, 36), (52, 60, 82)).reshape(16, 16, 3) * np.where(r > 7, .6, 1)[..., None], full, 'silent_wood_top')
    # a closed eye stands upright, like a scar
    shut = rgb.copy()
    dx = np.abs(x - 7 - np.round(np.sin(y / 15 * math.pi) * 1.2))
    slit = (dx < 1) & (y > 2) & (y < 13)
    shut[(dx < 2) & (y > 1) & (y < 14)] *= .55
    shut[slit] = (104, 120, 158)
    shut[(dx == 2) & (y % 3 == 1) & (y > 2) & (y < 13)] = (66, 78, 108)
    save(shut, full, 'silent_wood_shut')
    lids = rgb.copy()
    w = 4.6 * np.sin(np.clip((y - 1) / 13, 0, 1) * math.pi)
    d = np.abs(x - 7.5)
    lids[d < w + 1] *= .5
    lids[d < w] = (150, 172, 214)
    save(lids, full, 'silent_wood_open')
    eye, a = np.zeros((16, 16, 3)), np.zeros((16, 16))
    m = d < w
    eye[m] = (156, 184, 232)
    iris = np.hypot(d, y - 7.5) < 3.1
    eye[iris & m] = (214, 232, 255)
    eye[(d < 1) & (np.abs(y - 7.5) < 2.6) & m] = (10, 12, 24)
    a[m] = 255
    save(eye, a, 'silent_eye')
    mouth = rgb.copy()
    e = ((x - 7.5) / 5.2) ** 2 + ((y - 8) / 6.8) ** 2
    mouth[e < 1.35] *= .5
    mouth[e < 1] = (3, 4, 9)
    mouth[(e >= 1) & (e < 1.2) & ((x + y) % 3 > 0)] = (84, 98, 132)
    save(mouth, full, 'quiet_hollow')


def crown():
    x, y, p = grid()
    n = noise(p, .55, 81)
    rgb = ramp(n, (66, 74, 98), (112, 122, 150), (166, 176, 202)).reshape(16, 16, 3) + (np.random.default_rng(8).random((16, 16)) - .5)[..., None] * 26
    a = np.where(np.random.default_rng(9).random((16, 16)) + n.reshape(16, 16) * .5 < .36, 0, 255.)
    save(rgb, a, 'silent_crown')
    # threads: one pixel of 32 wide, no two alike; the last block lets them end at different heights
    n, rnd = 32, np.random.default_rng(12)
    for name in ('silent_veil', 'silent_veil_end'):
        rgb, a = np.zeros((n, n, 3)), np.zeros((n, n))
        for i, c in enumerate((3, 8, 11, 17, 20, 26, 29)):
            end = n if name == 'silent_veil' else (14, 27, 9, 31, 19, 24, 12)[i]
            for yy in range(end):
                xx = c + round(math.sin((yy / n + i * .37) * 2 * math.pi) * (.9 if i % 2 else .5))     # joins the next block
                tone = (.62, 1, .74, .9, .66, .95, .7)[i]
                rgb[yy, xx] = np.array((134, 148, 184)) * tone
                a[yy, xx] = 255
            if end < n: rgb[end - 1, xx] = (214, 226, 248)       # a pale drop at the tip
        save(rgb, a, name)


def lit(e, by=12):
    """The element glows by itself."""
    e['forge_data'] = {'block_light': by, 'sky_light': by, 'ambient_occlusion': False}
    e['shade'] = False
    return e


def model(name, tex, elements, item=True):
    for e in elements:
        for f in e['faces'].values():       # parts outside the block still need some texture
            for a, b in ((0, 2), (1, 3)):
                if abs(f['uv'][a] - f['uv'][b]) < .01: f['uv'][a], f['uv'][b] = (15, 16) if f['uv'][a] > 8 else (0, 1)
    json.dump({'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'particle': next(iter(tex.values())), **tex}, 'elements': elements},
              open(os.path.join(RES, 'models', 'block', name + '.json'), 'w'), separators=(',', ':'))
    if item: put('models/item/' + name + '.json', {'parent': T + name})


def put(path, o, root=RES):
    path = os.path.join(root, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(o, open(path, 'w'), indent=1, ensure_ascii=False)


FULL = lambda t, **k: el([0, 0, 0], [16, 16, 16], t, **k)


def bloom(stage):
    o = [el([7.6, 0, 7.6], [8.4, [3, 7, 8][stage], 8.4], '#stem'), el([5, 0, 7], [7.6, .6, 9], '#stem'), el([8.4, 0, 6.2], [11.2, .6, 8], '#stem'), el([7, 0, 8.4], [8.6, .6, 11.4], '#stem')]
    if stage == 1: o += [el([7, 6.5, 7], [9, 9.5, 9], '#petal'), el([7.3, 9.5, 7.3], [8.7, 10.4, 8.7], '#petal'), el([6.7, 6, 6.7], [9.3, 7.2, 9.3], '#stem')]
    if stage == 2:
        o += [lit(el([6.9, 8, 6.9], [9.1, 9, 9.1], '#heart'), 15)]
        for f, t, ax, a in (([6.7, 8, 2.8], [9.3, 8.7, 7], 'x', 22.5), ([6.7, 8, 9], [9.3, 8.7, 13.2], 'x', -22.5), ([2.8, 8, 6.7], [7, 8.7, 9.3], 'z', -22.5), ([9, 8, 6.7], [13.2, 8.7, 9.3], 'z', 22.5)):
            o.append(lit(el(f, t, '#petal', (ax, a, [8, 8.2, 8]))))
        for x0, z0 in ((5, 5), (9, 5), (5, 9), (9, 9)): o.append(lit(el([x0 - .4, 8.1, z0 - .4], [x0 + 2.4, 8.7, z0 + 2.4], '#petal'), 9))
    return o


def fruit(i):
    """A heavy drop on a stalk; what is inside shows through."""
    o = [el([7.5, 13, 7.5], [8.5, 16, 8.5], '#stem'), el([6.5, 12.3, 6.5], [9.5, 13.3, 9.5], '#stem')]
    w = [(12.5, 1.6), (11, 2.4), (9, 3.1), (6, 3.4), (4, 2.7), (3, 1.7)] if i != 1 else [(12.5, 1.4), (11, 1.9), (8, 2.4), (5, 2.6), (3, 2), (1.8, 1.2)]
    if i == 2: w = [(12.5, 2), (11, 3), (9, 3.8), (6.6, 3.8), (5, 2.8), (4, 1.4)]
    for (y1, r), (y0, _) in zip(w, w[1:]): o.append(lit(el([8 - r, y0, 8 - r], [8 + r, y1, 8 + r], '#skin'), 8))
    return o + [lit(el([7, w[-1][0] - 1, 7], [9, w[-1][0], 9], '#core'), 15), *[lit(el([8 - s, 6.2, z], [8 + s, 8.6, z + .3], '#core'), 15) for s, z in ((.9, 8 - w[3][1] - .15), (.9, 8 + w[3][1] - .15))]]


def sprout():
    o = [el([7.5, 0, 7.5], [8.5, 7, 8.5], '#stem', ('z', -22.5, [8, 0, 8])), el([9.8, 6, 7.5], [10.8, 11, 8.5], '#stem'), el([7, 10.5, 7.5], [10.8, 11.5, 8.5], '#stem'),
         lit(el([6.4, 6.6, 7.1], [8.2, 9.8, 8.9], '#petal'), 13), el([6.6, 9.6, 7.3], [8, 10.6, 8.7], '#stem')]
    for y, a in ((3.5, 45), (7.5, -45)): o.append(el([8.5, y, 7], [13, y + .5, 9.5], '#leaf', ('y', a, [9, y, 8])))
    return o + [el([5, 0, 6.6], [7.5, .7, 9], '#stem'), el([8.5, 0, 8], [10.8, .7, 10], '#stem')]


def item_petal():
    n = 32
    x, y, p = grid(n)
    u, v = (x - 15.5 + (y - 15.5)) / 1.414, (y - 15.5 - (x - 15.5)) / 1.414
    w = 8.2 * np.sqrt(np.clip(1 - (v / 14) ** 2, 0, 1)) * (.62 + .38 * np.clip(-v / 14 + .3, 0, 1))
    m = np.abs(u) < w
    t = np.clip(noise(p, .16, 91).reshape(n, n) * .5 + (-v / 28 + .35), 0, 1)
    rgb = ramp(t.ravel(), (74, 96, 158), (150, 180, 232), (232, 242, 255)).reshape(n, n, 3)
    rgb[np.abs(u - .06 * v) < .6] = (246, 250, 255)
    rgb[(np.abs(u) > w - 1.4) & m] *= .72
    save(rgb, np.where(m, 255., 0), 'hush_petal', 'item')
    put('models/item/hush_petal.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/hush_petal'}})


NAMES = {'block.fadedworld.silent_wood': ('Молчащее дерево', 'Silent Wood'), 'block.fadedworld.silent_crown': ('Молчащая крона', 'Silent Crown'), 'block.fadedworld.silent_veil': ('Бледные нити', 'Pale Threads'),
         'block.fadedworld.hush_bloom': ('Тихоцвет', 'Hush Bloom'), 'block.fadedworld.quiet_fruit': ('Тихий плод', 'Quiet Fruit'), 'block.fadedworld.quiet_hollow': ('Дупло', 'Hollow'),
         'block.fadedworld.quiet_sprout': ('Тихий росток', 'Quiet Sprout'), 'item.fadedworld.hush_petal': ('Лепесток тихоцвета', 'Hush Petal'), 'entity.fadedworld.stillkin': ('Тихий', 'Stillkin')}


def blocks():
    bark(); crown(); item_petal()
    flat('quiet_stem', ((36, 52, 66), (62, 88, 100), (92, 122, 130)), 101)
    flat('quiet_petal', ((150, 178, 228), (204, 222, 250), (240, 246, 255)), 102)
    flat('quiet_heart', ((224, 238, 255), (255, 255, 255)), 103)
    for i, c in enumerate((((44, 62, 122), (84, 118, 186), (142, 178, 232)), ((70, 42, 104), (116, 76, 158), (172, 132, 210)), ((26, 78, 92), (54, 126, 138), (114, 186, 190)))): flat(f'quiet_fruit_{i}', c, 104 + i, .4)
    W = {'side': T + 'silent_wood', 'end': T + 'silent_wood_top'}
    ends, sides = {'faces': 'up down'}, {'faces': 'north south east west'}
    cube = [FULL('#side', **sides), FULL('#end', **ends)]
    model('silent_wood', W, cube)
    model('silent_wood_shut', {**W, 'side': T + 'silent_wood_shut'}, cube, False)
    e = .02
    model('silent_wood_open', {**W, 'side': T + 'silent_wood_open', 'eye': T + 'silent_eye'},
          cube + [lit(el([0, 0, -e], [16, 16, 16 + e], '#eye', faces='north south'), 15), lit(el([-e, 0, 0], [16 + e, 16, 16], '#eye', faces='west east'), 15)], False)
    put('blockstates/silent_wood.json', {'variants': {f'eye={i}': {'model': T + 'silent_wood' + s} for i, s in enumerate(('', '_shut', '_open'))}})
    put('models/block/silent_crown.json', {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:cutout_mipped', 'textures': {'all': T + 'silent_crown'}})
    put('models/item/silent_crown.json', {'parent': T + 'silent_crown'})
    put('blockstates/silent_crown.json', {'variants': {'': {'model': T + 'silent_crown'}}})
    put('models/block/silent_veil.json', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': T + 'silent_veil'}})
    put('models/item/silent_veil.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': T + 'silent_veil'}})
    put('models/block/silent_veil_end.json', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': T + 'silent_veil_end'}})
    # a woody stalk, a little crooked, thicker at the branch
    model('silent_veil_stalk', {'stem': T + 'quiet_stem'}, [el([7, 10, 7], [9, 16, 9], '#stem'), el([7.4, 5, 7.2], [9, 10.5, 8.8], '#stem'), el([7.5, 0, 7.5], [8.5, 5.5, 8.5], '#stem'),
          el([8.6, 6, 7.6], [11.5, 6.6, 8.4], '#stem', ('z', 22.5, [8.6, 6, 8])), el([4.8, 11, 7.5], [7.4, 11.7, 8.3], '#stem', ('z', -22.5, [7.4, 11, 8]))], False)
    put('blockstates/silent_veil.json', {'variants': {f'part={i}': {'model': T + 'silent_veil' + s} for i, s in enumerate(('', '_end', '_stalk'))}})
    B = {'stem': T + 'quiet_stem', 'petal': T + 'quiet_petal', 'heart': T + 'quiet_heart'}
    for i in range(3): model(f'hush_bloom_{i}', B, bloom(i), False)
    put('blockstates/hush_bloom.json', {'variants': {f'stage={i}': [{'model': T + f'hush_bloom_{i}', 'y': y} for y in (0, 90, 180, 270)] for i in range(3)}})
    for i in range(3): model(f'quiet_fruit_{i}', {'skin': T + f'quiet_fruit_{i}', 'stem': T + 'quiet_stem', 'core': T + 'quiet_heart'}, fruit(i), False)
    put('blockstates/quiet_fruit.json', {'variants': {f'kind={i}': {'model': T + f'quiet_fruit_{i}'} for i in range(3)}})
    model('quiet_hollow', {**W, 'mouth': T + 'quiet_hollow'}, [FULL('#side', faces='south east west'), FULL('#end', **ends), FULL('#mouth', faces='north'),
          el([1.6, 3, -1], [3.2, 13, 0], '#side'), el([12.8, 3, -1], [14.4, 13, 0], '#side'), el([3, .6, -1.2], [13, 2.2, 0], '#side'), el([3.6, 13.6, -1], [12.4, 15, 0], '#side')], False)
    put('blockstates/quiet_hollow.json', {'variants': {f'facing={f}': {'model': T + 'quiet_hollow', 'y': y} for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    model('quiet_sprout', {'stem': T + 'silent_wood', 'leaf': T + 'silent_crown', 'petal': T + 'quiet_petal'}, sprout())
    put('blockstates/quiet_sprout.json', {'variants': {'': {'model': T + 'quiet_sprout'}}})
    loot = json.load(open(os.path.join(DATA, 'fadedworld/loot_tables/blocks/light_warden.json')))
    for n in ('silent_wood', 'silent_crown', 'silent_veil', 'quiet_sprout'):
        loot['pools'][0]['entries'][0]['name'] = 'fadedworld:' + n
        put(f'fadedworld/loot_tables/blocks/{n}.json', loot, DATA)
    put('fadedworld/loot_tables/blocks/hush_bloom.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'fadedworld:hush_petal'}],
        'conditions': [{'condition': 'minecraft:block_state_property', 'block': 'fadedworld:hush_bloom', 'properties': {'stage': '2'}}]}]}, DATA)
    put('fadedworld/recipes/quiet_sprout.json', {'type': 'minecraft:crafting_shaped', 'pattern': [' P ', 'PSP', ' P '],
        'key': {'P': {'item': 'fadedworld:hush_petal'}, 'S': {'item': 'fadedworld:dark_shard'}}, 'result': {'item': 'fadedworld:quiet_sprout', 'count': 1}}, DATA)
    axe = os.path.join(DATA, 'minecraft/tags/blocks/mineable/axe.json')
    d = json.load(open(axe))
    if 'fadedworld:silent_wood' not in d['values']: d['values'].append('fadedworld:silent_wood')
    json.dump(d, open(axe, 'w'), indent=2)
    for i, lang in enumerate(('ru_ru', 'en_us')):
        f = os.path.join(RES, 'lang', lang + '.json')
        d = json.load(open(f))
        d.update({k: v[i] for k, v in NAMES.items()})
        json.dump(d, open(f, 'w'), ensure_ascii=False, indent=2)
        open(f, 'a').write('\n')


if __name__ == '__main__':
    for f in (stillkin, blocks):
        if not sys.argv[1:] or f.__name__ in sys.argv[1:]: f()
