"""Those who come in numbers, and the one from the mines: geometry and materials.
Run: python3 tools/models/horde.py [dustling skulker sooter knocker]"""
import copy, sys
import numpy as np
from kit import Model, noise, ramp
from mobs import Z3, speck
from lights import strip
from beasts import down, fluff, chitin, feather, eye, abdomen, porcelain
from shades import dry, joint, pale, blank, peel, rag, nail


# ==== Dustling: a small one of Mother Moth's kin. Its wings are its cloak. ========================================
WING = 31


def cloak(px):
    """A wing that hangs as a cloak: dusty grey, rust bands, one big eye that is only seen when it opens."""
    p = px.local
    x, y = np.abs(p[:, 0]), p[:, 1]
    a, b = x / WING, (y + 9) / 23                              # along the wing, across it
    q = np.stack([x, y, np.zeros(len(x))], 1)
    wob = noise(q, .25, 801) - .5
    rgb = ramp(noise(q * (.25, 1.5, 1), .8, 802) * .6 + noise(q, .3, 803) * .4, (58, 50, 50), (112, 99, 92), (168, 154, 138)) + speck(px, 804, 12)
    for at, w, c in ((.20, .05, (84, 42, 32)), (.74, .05, (96, 48, 34)), (.86, .03, (38, 26, 28))):
        k = np.clip(1 - np.abs(a + wob * .14 - at) / w, 0, 1)[:, None]
        rgb = rgb * (1 - .8 * k) + np.array(c, float) * .8 * k
    vein = np.abs(np.sin((y + 1) * (.95 - .35 * a) + wob * 2)) < .10
    rgb[vein] *= .6
    glow = Z3(len(x))
    d = np.hypot(x - 16.5, (y - 3.5) * 1.05)
    for rad, c in ((5.6, (34, 22, 24)), (4.8, (178, 124, 66)), (3.7, (112, 46, 32)), (2.7, (10, 7, 9))):
        k = d < rad
        rgb[k] = np.array(c, float) + speck(px, 805, 10)[k]
    ring = np.abs(d - 4.3) < .45
    glow[ring] = (140, 78, 30)
    spark = np.hypot(x - 15.6, y - 2.5) < .65
    rgb[spark] = (240, 228, 200); glow[spark] = (220, 190, 140)
    top = .10 + .06 * np.sin(a * 11) + .30 * np.clip(a - .72, 0, 1) * 2
    low = .72 + .26 * np.sin(np.clip(a * 2.7 + .2, 0, np.pi)) + .03 * np.sin(a * 37)
    rag_ = .97 - .10 * noise(q * (0, 1, 0), .8, 806) - .06 * (np.floor(y) % 3 == 0)
    hole = (noise(q, .5, 807) > .76) & (a > .5) & (d > 6.4)
    inside = (b > top) & (b < low) & (a < rag_) & ~hole
    rgb[(noise(q, .5, 807) > .69) & (a > .5) & (d > 6.4)] *= .45
    rgb[(b < top + .04) | (b > low - .04) | (a > rag_ - .03)] *= .6
    glow[~inside] = 0
    return rgb, np.where(inside, 255., 0.), glow


def half_mask(px):
    """The face of the big one, but it comes apart down the middle."""
    q = copy.copy(px)
    q.local = px.local + np.array((px.box.part.pivot[0], 0, 0))
    rgb = porcelain(q)[0] * .9
    if px.face == 'north':
        seam = np.abs(q.local[:, 0] + .22 * np.sin(q.local[:, 1] * 2.3)) < .3
        rgb[seam] = (30, 18, 20)
    if px.face == 'south': rgb = ramp(noise(px.p, .9, 811), (52, 12, 18), (112, 34, 36))
    return (rgb,)


def maw(px):
    """What is under the mask."""
    rgb = ramp(noise(px.p, .9, 821), (14, 5, 9), (60, 14, 20), (104, 36, 34))
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        r = np.hypot(x, (y + 2.4) * .8)
        t = (np.sin(np.arctan2(y + 2.4, x) * 9) > .35) & (r > 1.1) & (r < 2.1)
        rgb[t] = (196, 180, 152)
        rgb[r < 1.0] = (3, 1, 3)
        glow[r < .55] = (150, 62, 24)
    return rgb, None, glow


def dustling():
    m = Model('dustling', (128, 64))
    r = m.root
    b = r.part('body', (0, 6, 0))
    b.box(-2.5, -16, -2, 5, 7, 4.5, down).box(-2, -9, -1.5, 4, 8, 3.5, down).box(-3.5, -15.5, -1.5, 7, 4, 3.5, down)
    b.box(-2.5, -1.5, -2, 5, 3, 4, chitin)
    q = b
    for i, (w, L) in enumerate(((5, 5), (4.5, 5), (3, 5))):
        q = q.part(f'tail{i}', (0, .5 if i == 0 else L - .5, 1.5 if i == 0 else 0), (34 if i == 0 else -7, 0, 0))
        q.box(-w / 2, 0, -w / 2, w, L, w, abdomen)
    for i in range(10):
        a = i * 36 + 18
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'ruff{i}', (2.6 * x, -16, .25 + 2.4 * z), a, 2.75, 3, 2 + i % 3, fluff, 30)
    h = b.part('head', (0, -16.5, -.5))
    h.box(-2.5, -5, -2, 5, 5.5, 4.5, down).box(-1.5, -6, -1, 3, 1, 3, down).box(-2, -4.75, -2.5, 4, 5, .5, maw)
    for s, name in ((-1, 'r'), (1, 'l')):
        k = h.part(f'mask_{name}', (2.25 * s, -2, -3), (3, 0, 0))
        k.box(-2.25 if s > 0 else 0, -3, -.5, 2.25, 6, .75, half_mask).box(-2.25 if s > 0 else .75, 3, -.5, 1.5, .75, .5, half_mask)
        h.part(f'eye_{name}', (2.4 * s, -2.8, -.4), (0, -14 * s, 0)).box(-1 if s > 0 else -.75, -1.5, -1.25, 1.75, 3, 3, eye)
        an = h.part(f'feeler_{name}', (1.1 * s, -5.4, -1.4), (28, 0, 30 * s))
        an.box(-1.5, -6, 0, 3, 6, 0, feather)
        an.part(f'feeler_{name}2', (0, -6, 0), (24, 0, 10 * s)).box(-1.25, -5, 0, 2.5, 5, 0, feather)
        for j in range(2):                                     # thin arms, two on each side, folded on the breast
            a = b.part(f'arm_{name}{j}', (2.6 * s, -13.5 + j * 3, -1.2), (-24 - j * 8, 0, -14 * s))
            a.box(-.5, 0, -.5, 1, 7, 1, chitin)
            f = a.part(f'fore_{name}{j}', (0, 6.8, 0), (-104, 0, 34 * s))
            f.box(-.5, 0, -.5, 1, 7, 1, chitin)
            for i in range(3): f.part(f'claw_{name}{j}{i}', (-.5 + i * .5, 7, 0), (-12, 0, 14 - i * 14)).box(-.25, 0, -.25, .5, 3, .5, pale)
        l = r.part(f'leg_{name}', (1.5 * s, 7, .2), (-8, 0, -4 * s))
        l.box(-.75, 0, -.75, 1.5, 9, 1.5, chitin)
        sh = l.part(f'shin_{name}', (0, 9, 0), (18, 0, 4 * s))
        sh.box(-.5, 0, -.5, 1, 8, 1, chitin).box(-.75, 7.5, -2.5, 1.5, .75, 3, chitin)
        w = b.part(f'wing_{name}', (3 * s, -14.5, 2.4 + .3 * (s > 0)))
        w.box(0 if s > 0 else -WING, 0, 0, WING, 14, 0, cloak)
        w.part(f'lead_{name}', (0, 0, 0)).box(0 if s > 0 else -WING, -9, 0, WING, 9, 0, cloak)
    m.build()


# ==== Skulker: runs on all fours, and its face is the wrong way up. ===============================================
def hide(px):
    """Wet black skin over ribs, thin and greasy, worn pale along the spine."""
    p = px.p
    n = noise(p * (.6, .6, 1.4), .9, 831) * .6 + noise(p, .35, 832) * .4
    rgb = ramp(n, (14, 11, 15), (44, 34, 38), (84, 66, 62)) + speck(px, 833, 10)
    rib = (np.abs(np.sin(p[:, 2] * 1.35 + noise(p, .3, 834))) < .22) & (px.face not in ('up', 'down'))
    rgb[rib] = rgb[rib] * .4 + np.array((92, 78, 70)) * .45
    if px.face == 'down': rgb = rgb * .55 + np.array((70, 58, 54)) * .4
    sore = noise(p, .5, 835) > .80
    rgb[sore] = (96, 28, 30)
    return (rgb,)


def gums(px):
    """The upside down face opens, and this is the wider mouth."""
    rgb = ramp(noise(px.p, 1, 841), (30, 6, 10), (92, 24, 28), (138, 54, 48))
    if px.face in ('north', 'east', 'west'):
        t = np.floor(px.u * 2) % 2 == 0
        k = t & (px.fv < .75)
        rgb[k] = (204, 190, 160)
    return (rgb,)


def face_down(px):
    q = copy.copy(px)
    q.local = px.local * (1.1, 0, 1) + np.stack([np.zeros(len(px.u)), (px.local[:, 1] + 5) / 8.5 * 10.8 - 10.4, np.zeros(len(px.u))], 1)
    rgb, _, glow = blank(q)
    return rgb * .92, None, glow


def skulker():
    m = Model('skulker', (128, 32))
    r = m.root
    b = r.part('body', (0, 8, 2))                              # hips
    b.box(-3, -2.5, -2, 6, 5, 5, hide).box(-2, -2, -8, 4, 4, 7, hide)
    c = b.part('chest', (0, -.5, -7.5), (8, 0, 0))
    c.box(-3.5, -3, -8, 7, 7, 8.5, hide).box(-2.5, -4, -7.5, 5, 1.5, 7, joint)
    for i in range(5): c.part(f'comb{i}', (0, -3.8, -1 - i * 1.5), (-34, 0, 0)).box(-.25, -2.5 + abs(i - 2) * .5, -.25, .5, 3, .5, joint)
    for i in range(3): b.box(-.5, -3, -7 + i * 2, 1, 1, 1, joint)
    for i in range(6):
        s = 1 if i % 2 else -1
        q = c.part(f'peel{i}_a', (1.5 * s, -3.4, -1 - i), (18, 90 * s, 0)).box(-1, 0, 0, 2, 5, 0, peel)
        q.part(f'peel{i}_tip', (0, 5, 0)).box(-1, 0, 0, 2, 3 + i % 3 * 1.5, 0, peel)
    n = c.part('neck', (0, -.5, -7.5), (26, 0, 0))
    n.box(-1.25, -1.25, -6, 2.5, 2.5, 6.5, hide).box(-.5, -2, -4.5, 1, 1, 1, joint).box(-.5, -2, -2.5, 1, 1, 1, joint)
    h = n.part('head', (0, 0, -5.6), (38, 0, 180))              # hung the wrong way up
    h.box(-2.5, -5, -2.75, 5, 8.5, 4.5, face_down)
    h.part('jaw', (0, -4.8, 1), (0, 0, 0)).box(-2.25, -1.75, -4.25, 4.5, 2, 4.5, hide).box(-2, .25, -4, 4, 1, 4, gums)
    for i, (x, z, L) in enumerate(((-2.4, -1, 6), (-1.2, .9, 8), (.4, .9, 7), (1.8, .8, 9), (2.6, -.8, 5))):
        q = h.part(f'hair{i}', (x, 2.8, z), (0, 0, 180)).part(f'hair{i}_a', (0, 0, 0)).box(-.75, 0, 0, 1.5, L / 2, 0, peel)
        q.part(f'hair{i}_tip', (0, L / 2, 0)).box(-.75, 0, 0, 1.5, L / 2 + 1, 0, peel)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = c.part(f'arm_{name}', (3.6 * s, .5, -6), (24, 0, -16 * s))        # human arms: the elbow goes up and out
        a.box(-1, -1, -1, 2, 9, 2, hide)
        f = a.part(f'fore_{name}', (0, 7.6, 0), (-44, 0, 20 * s))
        f.box(-.75, -.5, -.75, 1.5, 10, 1.5, dry).box(-1, -1, -1, 2, 1.5, 2, joint)
        g = f.part(f'hand_{name}', (0, 9, 0), (-62, 0, 0))
        g.box(-1.5, 0, -.5, 3, 2.5, 1, pale)
        for i in range(4): g.part(f'finger_{name}{i}b', (-1.25 + i * .84, 2.4, 0), (-10, 0, 9 - i * 6)).box(-.25, 0, -.25, .5, 3.5, .5, pale)
        l = b.part(f'leg_{name}', (2.8 * s, 0, 1.4), (-38, 0, -8 * s))
        l.box(-1.25, -1, -1.25, 2.5, 9.5, 2.5, hide)
        sh = l.part(f'shin_{name}', (0, 8, 0), (74, 0, 6 * s))
        sh.box(-.75, 0, -.75, 1.5, 8, 1.5, dry).box(-1, -1, -1, 2, 1.5, 2, joint)
        sh.part(f'foot_{name}', (0, 7.8, 0), (-36, 0, 0)).box(-1, 0, -4, 2, 1, 5, pale)
    m.build()


# ==== Sooter: a cracked stove pot on a heap of rags. ==============================================================
def clay(px):
    """Fired clay, black with soot at the mouth, and whatever burns inside shows through the cracks."""
    p = px.p
    rgb = ramp(noise(p, .4, 851) * .6 + noise(p, 1.1, 852) * .4, (44, 30, 26), (98, 66, 50), (142, 102, 76)) + speck(px, 853, 12)
    band = np.abs(np.sin(px.local[:, 1] * 1.1)) < .12
    rgb[band] *= .6
    soot = np.clip((-px.local[:, 1] - 5.5) / 3.5 + noise(p, .6, 854) * .6, 0, .92)[:, None]
    rgb = rgb * (1 - soot) + np.array((12, 10, 12)) * soot
    glow = Z3(len(p))
    k = np.abs(noise(p, .30, 855) - .5)
    crack = (k < .013) & ((px.face != 'north') | (np.abs(px.local[:, 1] + 4.2) > 1.9))
    rgb[k < .04] *= .55
    rgb[crack] = (120, 44, 14); glow[crack] = (190, 74, 18)
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        for cx, cy, w, t in ((-1.9, -4.6, 1.2, .35), (1.9, -4.3, 1.2, -.35)):          # two finger holes, sad
            d = np.hypot((x - cx) / w, (y - cy - t * (x - cx)) / .62)
            rgb[d < 1.5] *= .3
            rgb[d < 1] = (150, 74, 26); glow[d < 1] = (225, 120, 40)
    return rgb, None, glow


def coals(px):
    n = noise(px.p, 1.1, 861)
    rgb = ramp(n, (18, 10, 10), (90, 26, 14), (240, 120, 40))
    return rgb, None, np.where((n > .52)[:, None], rgb, 0)


def sack(px):
    n = noise(px.p * (1.3, .3, 1.3), .9, 871)
    rgb = ramp(n, (20, 17, 20), (50, 42, 42), (84, 72, 64)) + speck(px, 872, 9)
    patch = (noise(np.floor(px.p / 3), 1.7, 873) > .74)
    rgb[patch] = rgb[patch] * .7 + (26, 14, 10)
    return (rgb,)


def burnt_arm(px):
    """Skin baked grey-brown, light enough to be told from the rags, with strips of cloth wound round it."""
    n = noise(px.p, .6, 941) * .6 + noise(px.p * (1.4, .5, 1.4), 1.2, 942) * .4
    rgb = ramp(n, (62, 46, 40), (104, 80, 68), (142, 114, 96)) + speck(px, 943, 12)
    wrap = np.sin(px.local[:, 1] * 2.1 + px.local[:, 0] * .8) > .45
    rgb[wrap] = (ramp(n, (52, 44, 42), (92, 80, 74), (124, 110, 100)) + speck(px, 944, 10))[wrap]
    return (rgb,)


def ember_hand(px):
    """It has reached into its own fire too often: coal-black hands, the cracks between the knuckles still burn."""
    rgb = ramp(noise(px.p, .7, 945), (30, 22, 20), (58, 44, 38), (92, 72, 62)) + speck(px, 946, 10)
    glow = np.zeros((len(px.p), 3))
    k = np.abs(noise(px.p, .55, 947) - .5) < .02
    glow[k] = (226, 92, 24); rgb[k] = (226, 92, 24)
    return rgb, None, glow


def ember_tip(px):
    glow = np.zeros((len(px.p), 3)) + (240, 116, 34)
    return np.zeros((len(px.p), 3)) + (240, 116, 34), None, glow


def sooter():
    m = Model('sooter', (128, 64))
    r = m.root
    b = r.part('body', (0, 6, 0))
    b.box(-4, -9, -2.5, 8, 9, 5.5, sack).box(-3, -11, -2, 6, 2.5, 4.5, sack).box(-3.5, 0, -2, 7, 4, 4.5, sack)
    b.box(-3, -9.5, 2.5, 6, 7, 3, sack)                        # a hump
    for i in range(12):
        a = i * 30
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'skirt{i}', (3.6 * x, 1.5, .3 + 2.6 * z), a, 3, 8, 6 + i * 7 % 4, rag, 8)
    for i in range(8):
        a = i * 45 + 20
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'cape{i}', (3.2 * x, -10.5, .3 + 2.4 * z), a, 3.5, 5, 3 + i % 3, rag, 24)
    h = b.part('head', (0, -11, -1), (6, 0, 0))
    h.box(-3.5, -8, -3.5, 7, 7, 7, clay).box(-4, -6.5, -4, 8, 4, 8, clay).box(-2.5, -1.5, -2.5, 5, 2, 5, clay)
    h.box(-3, -10, -3, 6, 2, .75, clay).box(-3, -10, 2.25, 6, 2, .75, clay).box(-3, -10, -2.25, .75, 2, 4.5, clay).box(2.25, -10, -2.25, .75, 2, 4.5, clay)
    h.box(-2.25, -8.75, -2.25, 4.5, .75, 4.5, coals)
    h.part('lid', (0, -10, 3), (0, 0, 0)).box(-3.5, -1, -6.5, 7, 1, 7, clay).box(-.75, -2, -3.75, 1.5, 1, 1.5, clay)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = b.part(f'arm_{name}', (4.5 * s, -8, 0), (-6, 0, -13 * s))
        a.box(-1.25, -1, -1.25, 2.5, 10, 2.5, burnt_arm).box(-1.75, -1.75, -1.75, 3.5, 6, 3.5, sack)
        f = a.part(f'fore_{name}', (0, 8.5, 0), (-26, 0, 9 * s))
        f.box(-1.25, 0, -1.25, 2.5, 8, 2.5, burnt_arm).box(-1.5, 5.5, -1.5, 3, 1.5, 3, sack)
        g = f.part(f'hand_{name}', (0, 8, 0), (10, 70 * s, 0))      # palms to the body
        g.box(-1.75, 0, -.75, 3.5, 3, 1.5, ember_hand)
        g.part(f'thumb_{name}', (-1.5 * s, .75, -.25), (-20, 0, 38 * s)).box(-.5, 0, -.5, 1, 2.5, 1, ember_hand)
        for i in range(3):
            k = g.part(f'finger_{name}{i}', (-1.2 + i * 1.2, 2.9, 0), (-14, 0, 7 - i * 7)).box(-.5, 0, -.5, 1, 2.5, 1, ember_hand)
            k.part(f'finger_{name}{i}b', (0, 2.4, 0), (-26, 0, 0)).box(-.5, 0, -.5, 1, 1.75, 1, ember_hand).box(-.35, 1.75, -.35, .7, .75, .7, ember_tip)
        l = r.part(f'leg_{name}', (2 * s, 9, 0))
        l.box(-1, 0, -1, 2, 15, 2, dry).box(-1.25, 14, -3.5, 2.5, 1, 4.5, pale)
    m.build()


# ==== Knocker: somebody who stayed in the mine. ===================================================================
def rock_skin(px):
    """Stone dust ground into skin."""
    n = noise(px.p, .5, 881) * .5 + noise(px.p * (1.2, .4, 1.2), 1, 882) * .5
    rgb = ramp(n, (30, 30, 34), (66, 65, 68), (108, 105, 103), (138, 134, 128)) + speck(px, 883, 14)
    crease = np.abs(noise(px.p, .38, 884) - .5) < .025
    rgb[crease] *= .45
    return (rgb,)


def hollow(px):
    """No face, only a deep hole that goes on for too long, with teeth of ore round it."""
    rgb = rock_skin(px)[0]
    glow = Z3(len(px.p))
    if px.face == 'north':
        x, y = px.local[:, 0], px.local[:, 1]
        r = np.hypot(x / 2.0, (y + 2.6) / 3.4)
        rgb[r < 1.18] *= .5
        depth = np.clip(r, 0, 1)[:, None]
        k = r < 1
        rgb[k] = (np.array((26, 18, 20)) * depth ** 3)[k]
        ang = np.arctan2((y + 2.6) / 3.4, x / 2.0)
        t = (np.sin(ang * 11 + 1) > .1) & (r > .74) & (r < 1.02)
        rgb[t] = (150, 138, 118)
        gold = t & (np.sin(ang * 3.3) > .72)
        rgb[gold] = (214, 158, 58)
        for cx in (-.55, .6):                                  # far inside, two small lights
            e = np.hypot(x - cx, y + 3.7) < .27
            glow[e] = (236, 226, 200); rgb[e] = (236, 226, 200)
    return rgb, None, glow


def helmet(px):
    rgb = ramp(noise(px.p, .6, 891), (52, 36, 24), (96, 70, 44), (132, 102, 66)) + speck(px, 892, 14)
    dent = noise(px.p, .4, 893) > .72
    rgb[dent] = rgb[dent] * .5 + (24, 12, 8)
    rgb[px.edge < .5] *= .7
    return (rgb,)


def flame(px):
    glow = np.zeros((len(px.p), 3)) + (255, 208, 128)
    return np.zeros((len(px.p), 3)) + (255, 224, 160), None, glow


def glass(px):
    return (ramp(noise(px.p, 1, 895), (18, 16, 18), (52, 48, 48)),)


def iron(px):
    rgb = ramp(noise(px.p, .8, 896), (40, 34, 34), (88, 78, 74), (134, 122, 114)) + speck(px, 897, 14)
    rust = noise(px.p, .5, 898) > .6
    rgb[rust] = rgb[rust] * .5 + (52, 24, 10)
    return (rgb,)


def knocker():
    m = Model('knocker', (128, 32))
    r = m.root
    b = r.part('body', (0, 9, 1.5), (14, 0, 0))                # hips; it always stoops
    b.box(-2.5, -2, -1.5, 5, 4, 3.5, sack).box(-2, -7, -1, 4, 5.5, 2.5, rock_skin)
    c = b.part('chest', (0, -6.5, 0), (24, 0, 0))
    c.box(-3.5, -8, -2, 7, 8.5, 4, rock_skin).box(-4.5, -8.5, -1.25, 9, 2, 2.5, rock_skin)
    for i in range(5): c.box(-.5, -7.5 + i * 1.6, 1.75, 1, 1, 1, joint)
    for i in range(3):                                         # stones have grown into its back
        c.part(f'stone{i}', ((-2.2, 1.6, -.4)[i], (-6.5, -4.5, -2)[i], 2), (20, i * 40, 14 * (i - 1))).box(-1.5, -1.5, -.5, 3, 3, 2 + i % 2, rock_skin)
    n = c.part('neck', (0, -8, -.5), (10, 0, 0))
    n.box(-1, -4, -1, 2, 4.5, 2, rock_skin)
    h = n.part('head', (0, -3.6, -.5), (-44, 0, 0))
    h.box(-2.5, -6.5, -3, 5, 7.5, 5, hollow).box(-3, -7.5, -3.5, 6, 2.5, 6, helmet).box(-2.5, -8.5, -3, 5, 1, 5, helmet).box(-3, -5.5, -4.5, 6, .5, 1, helmet)
    h.box(-1, -8, -4.5, 2, .5, 1, iron).box(-1, -5.75, -4.5, 2, .25, 1, iron)
    h.part('lamp_on', (0, 0, 0)).box(-.75, -7.5, -4.4, 1.5, 1.75, 1, flame)
    h.part('lamp_off', (0, 0, 0)).box(-.75, -7.5, -4.4, 1.5, 1.75, 1, glass)
    for s, name in ((-1, 'r'), (1, 'l')):
        a = c.part(f'arm_{name}', (4.2 * s, -7.5, 0), (-34, 0, -8 * s))
        a.box(-.75, -.5, -.75, 1.5, 12, 1.5, rock_skin).box(-1, 10.5, -1, 2, 2, 2, joint)
        f = a.part(f'fore_{name}', (0, 11.5, 0), (-22, 0, 6 * s))
        f.box(-.75, 0, -.75, 1.5, 11, 1.5, rock_skin)
        g = f.part(f'hand_{name}', (0, 11, 0), (16, 0, 0))
        g.box(-1.25, 0, -.5, 2.5, 2.25, 1, pale)
        for i in range(4):
            k = g.part(f'finger_{name}{i}', (-1 + i * .67, 2.2, 0), (-10, 0, 8 - i * 5)).box(-.25, 0, -.25, .5, 3, .5, pale)
            k.part(f'finger_{name}{i}b', (0, 3, 0), (-26, 0, 0)).box(-.25, 0, -.25, .5, 3, .5, pale)
        if s < 0:                                              # the pick has grown into the wrist
            k = g.part('pick', (0, 1, 0), (0, 0, 0))
            k.box(-.5, -.5, -9, 1, 1, 12, chitin).box(-.75, -4, -10.5, 1.5, 9, 1.5, iron).box(-.5, -6, -10.25, 1, 2, 1, iron).box(-.5, 5, -10.25, 1, 2, 1, iron)
        l = r.part(f'leg_{name}', (1.8 * s, 9.5, 1.5), (-32, 0, -5 * s))
        l.box(-1, 0, -1, 2, 8.5, 2, sack)
        sh = l.part(f'shin_{name}', (0, 8, 0), (50, 0, 3 * s))
        sh.box(-.75, 0, -.75, 1.5, 7.5, 1.5, rock_skin)
        sh.part(f'foot_{name}', (0, 7, 0), (-18, 0, 0)).box(-1.25, 0, -3, 2.5, 1.25, 4.5, helmet)
    for i in range(7):
        a = i * 51
        x, z = np.sin(np.radians(a)), np.cos(np.radians(a))
        strip(b, f'skirt{i}', (2.3 * x, 1, .3 + 1.6 * z), a, 2.75, 4, 3 + i % 3, rag, 8)
    m.build()


if __name__ == '__main__':
    from multiprocessing import Process
    jobs = [Process(target=f) for f in (dustling, skulker, sooter, knocker) if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    for j in jobs: j.start()
    for j in jobs: j.join()
    raise SystemExit(any(j.exitcode for j in jobs))
