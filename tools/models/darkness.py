"""Act 1: the Darkness in her shawl, sitting by the water with her hair let down. A still picture, not a mob: the files
go to tools/preview/still, never into the mod. Run: python3 tools/models/darkness.py"""
import math, os
import numpy as np
import kit
from kit import Model, noise, ramp, grain
from mobs import speck
from workers import slab, aim, stuff, tile, limb, palm
import umbra

STILL = os.path.join(kit.HERE, '..', 'preview', 'still')
kit.TEX, kit.JAVA = STILL, STILL


# ---- face: the same drawing as in act 0, but warm, with a small smile and lowered lids
def portrait():
    umbra.DETAIL = []
    rgb, a, glow = umbra.portrait()
    rgb = ramp(np.clip((rgb.mean(2).ravel() - 96) / 120, 0, 1), (146, 104, 96), (196, 156, 138), (226, 192, 170), (240, 212, 190)).reshape(rgb.shape)
    art = '''
........
...bbb..
.bb.....
........
.ssssss.
LLLLLLL.
.LwOoOL.
..uoOu..
........
.rrr....
.rrr....
........
........
.....M..
......MM
......nn
........'''.split()
    ink = {'b': (74, 50, 56, .62), 's': (150, 108, 104, .55), 'L': (34, 22, 30, .95), 'w': (226, 206, 190, 1), 'O': (214, 128, 50, 1), 'o': (120, 60, 30, 1),
           'u': (150, 104, 98, .5), 'r': (214, 132, 120, .38), 'M': (132, 70, 70, .9), 'n': (206, 146, 130, .35)}
    for y, line in enumerate(art):
        for x, c in enumerate(line):
            if c == '.': continue
            for q in (4 + x, umbra.FW - 5 - x):
                k = ink[c]
                rgb[11 + y, q] = rgb[11 + y, q] * (1 - k[3]) + np.array(k[:3], float) * k[3]
                if c == 'O': rgb[11 + y, q] *= .5; glow[11 + y, q] = (130, 82, 34)
    return rgb, a, glow


umbra.FACE = portrait()


def nose(px):
    rgb, a, g = umbra.face(px)
    return rgb * (.72 if px.face == 'down' else .96), a, g * 0
SKIN = stuff((202, 166, 148), (224, 190, 168), 11, 0, 1.04)
CHEEK = stuff((164, 126, 114), (184, 146, 130), 12, 0, 1)
CUFF = stuff((118, 112, 124), (152, 146, 156), 21, 0, 1.2)
BUTTON = stuff((140, 136, 148), (176, 170, 180), 22)


def gown(px):
    """Black cloth in folds; sparks live near the hem."""
    rgb = ramp(noise(px.p * (1.5, .2, 1), 1, 31 + px.seed % 5) * .7 + grain(px.p, 32) * .3, (20, 16, 28), (36, 30, 48), (58, 48, 74))
    rgb *= (1 - .16 * (np.floor(px.u * .8 + px.seed) % 2))[:, None]
    glow = np.zeros((len(px.p), 3))
    if px.part.startswith('hem_f'):
        q = np.floor(px.local * 2 + 300)
        s = kit._hash(q[:, 0].astype(np.int64), q[:, 1].astype(np.int64), q[:, 2].astype(np.int64), 33 + px.seed)
        on = (s > .982) & (px.fv > .3) & (px.face in ('north', 'south'))
        rgb[on], glow[on] = (120, 116, 160), (100, 98, 120)
    return rgb, None, glow


def shawl(px):
    rgb = ramp(.5 * noise(px.p, .5, 41) + .5 * grain(px.p, 42), (84, 52, 78), (116, 76, 104)) + speck(px, 43, 4)
    rgb *= (1 - .10 * (np.floor(px.u) % 2))[:, None]
    if 'band' in px.part and px.face in ('north', 'south', 'east', 'west'):
        art = ('########', '........', '.######.', '.#....#.', '.#.##.#.', '.#..#.#.', '.####.#.', '......#.', '########')
        j = np.floor((px.v - (px.h - 5.2)) * 2).astype(int)
        i = np.floor(px.u * 2).astype(int) % 8
        m = (j >= 0) & (j < 9)
        on = np.array([art[b][a] == '#' if ok else False for a, b, ok in zip(i, j, m)])
        rgb[on] = (172, 132, 146)
    rgb[px.edge < .5] *= 1.1
    return (rgb,)


FRINGE = stuff((92, 58, 86), (128, 86, 114), 51)


def hair(px):
    n = noise(px.p * (2.6, .16, 2.6), 1, 61 + px.seed)
    rgb = ramp(n, (17, 14, 26), (40, 33, 56), (88, 78, 118)) + speck(px, 62, 4)
    shine = noise(px.p * (.4, .22, .4), 1, 63)                    # wet hair: broad soft highlights across the strands
    rgb += (np.clip(shine - .58, 0, 1) * 3)[:, None] * np.array((84, 84, 128)) * (n > .45)[:, None]
    return (rgb,)


def corona(px):
    rgb, glow = tile((26, 21, 34), len(px.p)) + speck(px, 71, 5), np.zeros((len(px.p), 3))
    lit = px.v > px.h - .8 if px.face in ('north', 'south') else np.full(len(px.p), px.face == 'up')
    rgb[lit], glow[lit] = (128, 122, 158), (112, 108, 126)
    return rgb, None, glow


def at(part, *p): return part.world[:3, :3] @ np.array(p, float) + part.world[:3, 3]


def chain(parent, name, pts, w, t, mat, out=(0, 0, 1)):
    for i in range(len(pts) - 1):
        ww = w[i] if isinstance(w, (list, tuple)) else w
        slab(parent, f'{name}_{i}', pts[i], pts[i + 1], ww, t, mat, out, .25)


def hand(parent, q, wrist, palm_to, out, curl):
    """A palm and four fingers bent round something."""
    p, L = aim(parent, f'hand_{q}', wrist, palm_to, out)
    p.box(-1.05, 0, -.45, 2.1, L, .9, SKIN)
    for i in range(4):
        f = p.part(f'finger_{q}{i}', (-.78 + i * .52, L - .1, 0), (curl, 0, 0)).box(-.24, 0, -.3, .48, 1.5 - abs(i - 1.4) * .2, .6, SKIN)
        f.part(f'tip_{q}{i}', (0, 1.3 - abs(i - 1.4) * .2, 0), (curl, 0, 0)).box(-.24, 0, -.28, .48, 1.2, .55, SKIN)
    p.part(f'thumb_{q}', (-1, .5, 0), (curl * .6, 0, 38)).box(-.28, 0, -.3, .56, 1.9, .6, SKIN)


def sitting():
    m = Model('darkness_water', (256, 256))
    r = m.root
    # ---- gown: pelvis, lap, folds over the knees
    r.part('lap', (0, 0, 0)).box(-4.3, 5.2, -3, 8.6, 4.6, 5.6, gown).box(-4.6, 6.3, -9.6, 9.2, 3.4, 7.6, gown)
    for i in range(8):
        x = -4.3 + i * 8.6 / 7; k = (i * 5 % 3) * .5
        chain(r, f'hem_f{i}', [(x, 6.5, -9.3 - k * .3), (x * 1.04, 10.5, -10.6 - k * .4), (x * 1.14, 17.2 + k * 1.3 - abs(x) * .1, -10.2 - k)], 1.55, .7, gown)
    for s, q in ((-1, 'r'), (1, 'l')):
        for i in range(7):
            z = 2 - i * 1.95
            low = 10.1 if z > -5.5 else 15.5 + (i % 2) * 1.2
            chain(r, f'hem_{q}{i}', [(4.3 * s, 6, z), (5.0 * s, 8, z), (5.5 * s, low, z + .2)], 2.2, .7, gown, (s, 0, 0))
    for i in range(6): chain(r, f'hem_b{i}', [(-3.8 + i * 1.5, 5.6, 2.5), (-4.4 + i * 1.75, 8, 3.8), (-5 + i * 2, 10.1, 6.5 + i % 2)], 1.9, .7, gown)
    # ---- legs from the calf down, feet in the water
    for s, q in ((-1, 'r'), (1, 'l')):
        slab(r, f'calf_{q}', (2 * s, 12, -8.6), (2.1 * s, 20.6, -9.6), 1.7, 1.8, SKIN)
        slab(r, f'foot_{q}', (2.1 * s, 20.4, -8.6), (2.4 * s, 21.6, -13.2), 1.9, 1.2, SKIN, (0, 1, 0))
    # ---- torso bends a little over the water
    b, L = aim(r, 'body', (0, 7, -.4), (1.9, -3.1, -2.6), (0, 0, 1))
    b.box(-2.7, 0, -1.7, 5.4, 4.6, 3.4, gown).box(-3.3, 3.6, -2, 6.6, L - 4, 4, gown).box(-3.7, L - 1.9, -1.6, 7.4, 1.7, 3.2, gown).box(-2.85, 1, -1.85, 5.7, 1, 3.7, gown)
    for i in range(5): b.part(f'button{i}', (0, 2.6 + i * 1.5, -2.1)).box(-.3, -.3, -.2, .6, .6, .4, BUTTON)
    slab(r, 'neck', (1.8, -2.6, -2.5), (2.5, -5.6, -3.3), 2.2, 2.2, CHEEK)
    slab(r, 'collar', (1.75, -2.5, -2.45), (2.1, -4, -2.9), 3, 2.9, CUFF)
    # ---- head
    h = r.part('head', (2.4, -4.9, -3.2), (16, -10, 17))
    for y, h1, w, d in ((-7.5, 4, 5, 6), (-3.5, 1, 4.5, 6), (-2.5, 1, 3.5, 5), (-1.5, 1, 2.5, 4), (-.5, .5, 1.5, 3)): h.box(-w / 2, y, -3, w, h1, d, CHEEK)
    f = h.part('face', (0, 0, -3.15)).box(-6, -15, 0, 12, 16, .5, umbra.face)           # drawn at half size
    f.box(-.5, -7.5, -.5, 1, 1.5, .5, nose).box(-.5, -6, -1, 1, 1.5, 1, nose)
    h.box(-3.3, -8.1, -2.5, 6.6, 5.8, 6, hair).box(-2.7, -8.7, -2.1, 5.4, .8, 5, hair).box(-3, -3, .4, 6, 2.6, 3, hair)
    h.box(-3.1, -8.2, -3.5, 6.2, 2.4, 1.4, hair)
    for s in (-1, 1):                                               # parted in the middle
        for i, (x, y, l, a) in enumerate(((.1, -7.1, 3.7, 62), (1.5, -6.5, 3.0, 36), (2.75, -5.6, 4.4, 6))):
            h.part(f'part_{"r" if s < 0 else "l"}{i}', (x * s, y, -3.1), (0, 0, -a * s)).box(-1, -.3, -.6 + i * .1, 2, l, .9, hair)
    h.part('lock_r', (-3.1, -5, -2.4), (4, 0, -4)).box(-.5, 0, -.6, 1, 5.6, 1.3, hair)
    # ---- the hair: all of it drawn over the left shoulder, held in both hands, down into the water
    n = 11
    for i in range(n):
        k = i / (n - 1)
        row = i % 2
        root = at(h, 3.2 - 2.6 * max(0, k - .55) * 2, -6.2 + 2.6 * k, -2 + 5.4 * min(1, k * 1.5))
        side = (k - .5)
        pts = [root, at(h, 3.9 + .5 * row, -2 + k, -1.8 + 3.6 * k), (7.3 + 2.4 * side, -.5, -5.4 + 1.6 * row), (6.9 + 2.0 * side, 3.6, -6.8 + 1.2 * row),
               (7.5 + 3.0 * side, 9.2, -8.2 + 1.3 * row), (8.1 + 4.2 * side, 14.3, -8.8 + 1.5 * row), (8.3 + 5.2 * side, 18.2 + row * .4, -9.2 + 1.8 * row)]
        chain(r, f'hair{i}', pts, [1.5, 1.45, 1.1, 1.1, 1.25, 1.15], .8, hair, (.45, 0, -1))
        # the ends float
        e = np.array(pts[-1]); a = math.radians(-60 + 120 * k)
        chain(r, f'float{i}', [e - (0, .5, 0), e + (2.4 * math.cos(a) + .4, -.15, 2.6 * math.sin(a)), e + (4.4 * math.cos(a) + row, -.1, 4.2 * math.sin(a) + 1)], 1, .35, hair, (0, 1, 0))
    for i in range(5):                                              # from the nape round the shoulder
        chain(r, f'nape{i}', [at(h, -2.4 + i, -3.4, 3.3), at(h, .4 + i * .8, -.4 + i * .2, 3.4), (7.2, -.2 + i * .2, -2.6 - i * .4)], 1.5, .8, hair, (.5, 0, 1))
    # ---- arms: the right hand crosses over, the left holds lower
    arms = {'r': ((-1.6, -1.2, -2.2), (-3.0, 4.6, -6.0), (4.2, 3.2, -8.6), (6.0, 2.7, -8.5)), 'l': ((5.0, -.9, -2.2), (10.0, 5.0, -2.2), (10.6, 8.4, -7.0), (9.0, 8.7, -8.6))}
    for q, (sh, el, wr, pa) in arms.items():
        sh, el, wr, pa = map(np.array, (sh, el, wr, pa)); s = -1 if q == 'r' else 1
        slab(r, f'arm_{q}', sh, el, 2.3, 2.3, gown, (0, 0, 1), .5)
        slab(r, f'fore_{q}', el, wr, 1.9, 1.9, gown, (0, 1, 0), .3)
        d = (wr - el) / np.linalg.norm(wr - el)
        slab(r, f'cuff_{q}', wr - d * 1.1, wr + d * .1, 2.5, 2.5, CUFF, (0, 1, 0))
        hand(r, q, wr, pa, (0, -.3, 1), 30)
        # shawl round the arm
        u = (el - sh) / np.linalg.norm(el - sh)
        p, L = aim(r, f'wrap_band_{q}', sh - u * .9, el + u * .1, (0, 0, 1))
        p.box(-1.9, 0, -1.8, 3.8, L, 3.7, shawl)
        for i in range(8):
            x, z = ((-1.6 + (i % 4) * 1.05), (-1.6 if i < 4 else 1.5))
            e = at(p, x, L - .2, z)
            slab(r, f'fr_{q}{i}', e, e + (0, 1.7 + (i * 7 % 3) * .4, 0), .62, .5, FRINGE)
    # over the shoulders and down the back
    for s, q in ((-1, 'r'), (1, 'l')):
        a, c = at(b, 1.3 * s, L0(b) + .5, 0), at(b, 4.4 * s, L0(b) - .7, 0)
        slab(r, f'yoke_{q}', a, c, 4.6, .9, shawl, (0, 1, 0), .2)
    for i in range(7):
        x = -3.9 + i * 1.3
        top, low = at(b, x, L0(b) + .2 - abs(x) * .12, 2.0), at(b, x * 1.1, 1.2 + abs(x) * 1.1, 2.9)
        slab(r, f'back_band_{i}', top, low, 1.45, .8, shawl)
        slab(r, f'bfr{i}', low, low + (0, 1.9 + i % 2 * .5, .3), .7, .5, FRINGE)
    # front edges meet on the chest, the right tail lies over the knee
    for s, q in ((-1, 'r'), (1, 'l')):
        slab(r, f'front_{q}', at(b, 2.4 * s, L0(b) + .1, -2.1), at(b, 2.5 * s, 3.4, -2.6), 2.2, .7, shawl)
    chain(r, 'tail', [at(b, -2.5, 3.8, -2.6), (-2.9, 5.7, -5), (-3, 5.5, -10.3)], 3.9, .6, shawl, (0, 1, 0))
    slab(r, 'tail_band', (-3, 5.3, -10.7), (-3.1, 13, -12.3), 4, .6, shawl)
    for i in range(5): slab(r, f'tfr{i}', (-4.7 + i * .82, 12.9, -12.3), (-4.7 + i * .82, 14.6 + i % 2 * .5, -12.4), .55, .5, FRINGE)
    # ---- the broken ring behind her
    halo = r.part('halo', (2.9, -8.6, 2.2), (6, -6, 10))
    for i in range(26):
        if i in (4, 5, 6): continue
        halo.part(f'arc{i}', (0, 0, 0), (0, 0, i / 26 * 360)).box(-.98, -9.3, 0, 1.96, 1.8, 1, corona)
    m.build()


def L0(body): return 10.5


WOODEN = stuff((104, 84, 126), (150, 128, 168), 81); METAL = stuff((146, 152, 184), (216, 224, 240), 82); STRAWS = stuff((120, 104, 150), (186, 172, 204), 83); RAG = stuff((180, 108, 148), (220, 150, 184), 84)


def night_knit(px):
    """What she knits: a piece of the night, the stars come by themselves."""
    i, j = np.floor(px.u * 2).astype(np.int64), np.floor(px.v * 2).astype(np.int64); rgb = ramp(.5 * ((i + j) % 2) + .5 * grain(px.p, 91), (46, 42, 104), (92, 86, 168)); glow = np.zeros((len(i), 3)); on = kit._hash(i, j, px.seed, 92) > .93; rgb[on] = (110, 116, 140); glow[on] = (130, 136, 110); return rgb, None, glow


def glowing(px): r = ramp(grain(px.p, 93), (110, 190, 220), (214, 246, 250)); return r * .3, None, r * .68


def tools(g, q):
    """Everything she takes into her hands; the handle lies along x, the side of the thumb is up (right: -x, left: +x)."""
    if q == 'r':
        t = g.part('ladle', (0, 0, 0)); t.box(-3, -.25, -.25, 11, .5, .5, WOODEN).box(7.2, -1.1, -1.1, 1.7, 2.2, 2.2, WOODEN).box(7.0, -.7, -.7, .5, 1.4, 1.4, glowing)
        t = g.part('broom', (0, 0, 0)); t.box(-6, -.35, -.35, 22, .7, .7, WOODEN).box(15.4, -1.2, -.8, 1.4, 2.4, 1.6, RAG)
        for i in range(5): t.part(f'twig{i}', (16.4, 0, 0), (0, 0, (i - 2) * 9)).box(0, -.55, -.7 + .1 * (i % 2), 5.6 + .5 * (i % 2), 1.1, 1.3, STRAWS)
        t = g.part('kettle', (0, 0, 0)); t.box(-1.9, -.3, -.35, 3.8, .6, .7, WOODEN).box(-2.2, -.2, -.25, .5, 2.4, .5, METAL).box(1.7, -.2, -.25, .5, 2.4, .5, METAL).box(-2.3, 2.0, -2.0, 4.6, 3.3, 4.0, METAL).box(-2.0, 1.7, -2.4, 4.0, 3.3, 4.8, METAL).box(-1.4, 1.2, -1.4, 2.8, .7, 2.8, METAL)
        t.part('spout', (-2.2, 4.2, 0), (0, 0, 38)).box(-3.4, -.5, -.45, 3.6, .9, .9, METAL)
        t = g.part('needle_r', (0, 0, 0)); t.box(-5.2, -.14, -.14, 6.2, .28, .28, METAL).box(.9, -.3, -.3, .5, .6, .6, RAG)
        g.part('rag', (0, 0, 0)).box(-1.5, -1.6, -.05, 3, 3.6, .5, RAG).box(-1.1, 1.7, -.1, 1.2, 1.3, .5, RAG)
    else:
        t = g.part('cup', (0, 0, 0)); t.box(-1.5, -1.1, -2.2, 2.6, 2.2, 2.4, WOODEN).box(1.0, -.8, -1.9, .2, 1.6, 1.8, glowing); t.part('stream', (1.1, 0, -1)).box(0, -.16, -.16, 4.6, .32, .32, glowing)
        t = g.part('needle_l', (0, 0, 0)); t.box(-1, -.14, -.14, 6.2, .28, .28, METAL).box(-1.4, -.3, -.3, .5, .6, .6, RAG)


def standing():
    """The mob: she stands with folded hands. Hangs together so that client/model/ShawledModel can move it."""
    kit.TEX = os.path.join(kit.HERE, '..', '..', 'mod/src/main/resources/assets/fadedworld/textures/entity')
    kit.JAVA = os.path.join(kit.HERE, '..', '..', 'mod/src/main/java/com/snowikss/fadedworld/client/model/mesh')
    m = Model('shawled', (256, 192))
    r = m.root
    b = r.part('body', (0, 6, 0))
    for y, h, w, d in ((-1, 4, 5.6, 3.8), (2.6, 4.4, 7.2, 5.2), (6.6, 5, 8.8, 6.6), (11, 5.6, 10.2, 8)): b.box(-w / 2, y, -d / 2, w, h, d, gown)
    n = 20
    for i in range(n):                                              # a full skirt in separate folds
        t = i / n * 2 * math.pi
        c = b.part(f'skirt{i}', (math.sin(t) * 2.9, -.6, -math.cos(t) * 2), (0, -math.degrees(t), 0))
        u = c.part(f'hem_u{i}', (0, 0, 0), (-12 - 1.6 * (i % 2), 0, 0)).box(-.95, 0, -.35, 1.9, 9.6, .8, gown)
        u.part(f'hem_f{i}', (0, 9.3, 0), (-3, 0, 0)).box(-1.25, 0, -.4, 2.5, 8.6 + (i * 7 % 4) * .35, .8, gown)
    c = b.part('chest', (0, 0, 0))
    c.box(-2.7, -4.2, -1.6, 5.4, 4.6, 3.2, gown).box(-3.3, -8, -1.9, 6.6, 4.4, 3.8, gown).box(-4.1, -8.6, -1.5, 8.2, 1.7, 3, gown).box(-2.85, -.7, -1.8, 5.7, 1, 3.6, gown)
    for i in range(5): c.part(f'button{i}', (0, -7.4 + i * 1.5, -2)).box(-.3, -.3, -.2, .6, .6, .4, BUTTON)
    k = c.part('neck', (0, -8.4, 0))
    k.box(-1.1, -2.6, -1.1, 2.2, 3, 2.2, CHEEK).box(-1.5, -1.3, -1.45, 3, 1.5, 2.9, CUFF)
    h = k.part('head', (0, -2.2, 0))
    for y, h1, w, d in ((-7.5, 4, 5, 6), (-3.5, 1, 4.5, 6), (-2.5, 1, 3.5, 5), (-1.5, 1, 2.5, 4), (-.5, .5, 1.5, 3)): h.box(-w / 2, y, -3, w, h1, d, CHEEK)
    f = h.part('face', (0, 0, -3.15)).box(-6, -15, 0, 12, 16, .5, umbra.face)           # drawn at half size
    f.box(-.5, -7.5, -.5, 1, 1.5, .5, nose).box(-.5, -6, -1, 1, 1.5, 1, nose)
    h.box(-3.3, -8.1, -2.5, 6.6, 5.8, 6, hair).box(-2.7, -8.7, -2.1, 5.4, .8, 5, hair).box(-3, -3, .4, 6, 2.8, 3, hair)
    h.box(-3.1, -8.2, -3.5, 6.2, 1.9, 1.4, hair)
    for s in (-1, 1):
        q = 'r' if s < 0 else 'l'
        for i, (x, y, l, a) in enumerate(((.1, -7.1, 3.5, 66), (1.7, -6.7, 2.8, 36), (2.85, -5.9, 3.6, 5))):
            h.part(f'part_{q}{i}', (x * s, y, -3.1), (0, 0, -a * s)).box(-.9, -.3, -.6 + i * .1, 1.8, l, .9, hair)
        e = h.part(f'lock_{q}', (3.35 * s, -5.2, -2.2), (-3, 0, -3 * s)).box(-.6, 0, -.7, 1.2, 8.5, 1.4, hair)
        e.part(f'lock_{q}_tip', (0, 8.3, 0), (4, 0, 2 * s)).box(-.5, 0, -.6, 1, 8, 1.2, hair)
        h.part(f'side_{q}', (3.4 * s, -5.6, .6)).box(-.55, 0, -1.6, 1.1, 8.6, 3.4, hair)
        h.part(f'drawn_{q}', (3.2 * s, -5.2, 2.6), (0, 0, 14 * s)).box(-3.1 if s > 0 else 0, -.6, 0, 3.1, 1.4, 1.3, hair)
    h.part('bow', (0, -4.6, 3.6)).box(-1.1, -.8, 0, 2.2, 1.6, 1, hair)
    for i in range(9):                                              # down the back in two layers
        x = -3.1 + i * .775; row = i % 2
        e = h.part(f'hair{i}', (x, -4.4 + row * 1.2, 2.7 + row * .6), (3, 0, -x * 1.2)).box(-.75, 0, -.35, 1.5, 11, .8, hair)
        e.part(f'hair{i}_tip', (0, 10.7, 0), (-2, 0, x * .9)).box(-.65, 0, -.3, 1.3, 9.5 + (i * 5 % 4) * 1.3 - abs(x) * 1.1, .7, hair)
    halo = k.part('halo', (0, -6, 4.6))
    for i in range(26):
        if i in (21, 22, 23): continue
        halo.part(f'arc{i}', (0, 0, 0), (0, 0, i / 26 * 360)).box(-.98, -9.3, 0, 1.96, 1.8, 1, corona)
    # ---- arms folded in front; model space, feet at 24
    for s, q in ((-1, 'r'), (1, 'l')):
        sh, el, wr, pa = map(np.array, ((3.9 * s, -1.6, 0.), (5.7 * s, 5.2, .6), (2.3 * s, 7.6, -4.4), (-.1 * s, 9.1 + (.5 if s < 0 else 0), -5.2 - (.8 if s < 0 else 0))))
        arm, L, fore, L2 = limb(c, q, sh, el, wr); arm.box(-1.15, -.4, -1.15, 2.3, L + .9, 2.3, gown)
        fore.box(-.95, -.2, -.95, 1.9, L2, 1.9, gown)
        d = (wr - el) / np.linalg.norm(wr - el)
        slab(fore, f'cuff_{q}', wr - d * 1.1, wr + d * .2, 2.6, 2.6, CUFF, (0, 1, 0))
        g = palm(fore, q, wr, pa - wr, (0, .5, 1), SKIN, w=1.5, L=1.2, t=.9, fw=.34, fl=1.7)
        g = g.part(f'grip_{q}', (0, 1.35, -.95)); tools(g, q)
        u = (el - sh) / np.linalg.norm(el - sh)
        p, L = aim(arm, f'wrap_band_{q}', sh - u * .9, el + u * .2, (0, 0, 1))
        p.box(-1.85, 0, -2, 3.7, L, 4, shawl)
        for i in range(8):
            e = at(p, -1.5 + (i % 4), L - .2, -1.7 if i < 4 else 1.7)
            slab(p, f'fr_{q}{i}', e, e + (0, 1.7 + (i * 7 % 3) * .4, 0), .62, .5, FRINGE)
        slab(c, f'yoke_{q}', (1.2 * s, -2.9, .2), (4.9 * s, -1.5, .2), 4.9, .9, shawl, (0, 1, 0), .2)
        slab(c, f'front_{q}', (2.7 * s, -2.4, -2.1), (2.3 * s, 6.8, -3), 2.3, .7, shawl)
        t = c.part(f'tail_{q}', (1.9 * s, 12.6 - 6 - 6, -3.1), (-15, 0, -2 * s))
        t.part(f'tail_band_{q}', (0, 0, 0)).box(-1.7, 0, -.3, 3.4, 10.5 + (1 if s < 0 else 0), .7, shawl)
        for i in range(4): t.part(f'tfr_{q}{i}', (-1.3 + i * .87, 10.3 + (1 if s < 0 else 0), 0)).box(-.28, 0, -.2, .56, 1.5 + i % 2 * .5, .5, FRINGE)
    for i in range(9):                                              # a point of the shawl down the back
        x = -4.4 + i * 1.1
        top, low = np.array((x, -2.6 + abs(x) * .16, 2.1)), np.array((x * 1.12, 11.5 - abs(x) * 1.6, 4.1))
        slab(c, f'back_band_{i}', top, low, 1.3, .8, shawl)
        slab(c, f'bfr{i}', low, low + (0, 1.9 + i % 2 * .5, .2), .7, .5, FRINGE)
    k = c.part('knit', (0, 4.6, -8.2)); k.box(-3.6, 0, -.3, 7.2, 7.0, .6, night_knit); k = k.part('knit_low', (0, 6.8, 0)); k.box(-3.6, 0, -.3, 7.2, 5.5, .6, night_knit)
    m.worn = {p.name for p in m.parts if p.name.startswith(('ladle', 'broom', 'twig', 'kettle', 'spout', 'needle', 'rag', 'cup', 'stream', 'knit'))}
    m.build()


if __name__ == '__main__':
    import sys
    standing() if 'standing' in sys.argv else sitting()
