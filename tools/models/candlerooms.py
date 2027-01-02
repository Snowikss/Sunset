"""Act 1: the insides of the Light's houses, which were empty. A house is 7 x 7 blocks outside and 5 x 5 inside, 3 high, with a way in at
the front (-z) and one at the back, so the lane x = -1..1 stays clear and things stand along the two side walls, one block deep.
candle_room_<house> is what never changes; wardrobe, dresser and the small loot are models of their own, because one opens them and carries
them away. Where they stand: houses/candle_room_<house>_places.txt. 8 units are a block.
Run: python3 tools/models/candlerooms.py [names] (FAST=1, SOLID=1 as in duskhome.py)."""
import sys
from candlehouses import *
import candlehouses, duskhome
from duskhome import FREE

SHEET, QUILTS = CLOTHS[1], CLOTHS
PLACES = {}


def at(h, name, side, cell, turn=0):
    """A thing against a side wall (side 1: +x, -1: -x) at the cell -2..2; its front looks at the lane. z = 0 is the wall, -8 the lane."""
    return h.r.part(h.id(name), (side * 20.8, 0, 8 * cell), (0, 90 * side + turn, 0))


def spot(h, kind, x, y, z, yaw=0):
    """Where the game puts a thing, in blocks from the middle of the house, in the axes of the game."""
    PLACES.setdefault(h.m.name, []).append((kind, -x / 8, y / 8, z / 8, yaw))


def on(h, p, kind, x, y, z, turn=0):
    """A spot for loot on top of a piece of furniture."""
    w = (p.world @ np.array((x, -y, z, 1)))[:3]; f = -p.world[:3, 2]; spot(h, kind, w[0], 24 - w[1], w[2], math.degrees(math.atan2(f[0], f[2])) + turn)


def bed(h, side, cell, quilt, L=21, head=1, posts=0):
    """Along the wall, head: +1 or -1 end."""
    b = at(h, 'bed', side, cell); B = lambda *a: h.bx(b, *a); s = head
    B(-L / 2, 2.0, -8.2, L / 2, 3.6, 0, BEAM); B(-L / 2 + .4, 3.4, -7.8, L / 2 - .4, 5.0, -.3, SHEET)
    for x in (-1, 1):
        for z in (-8.2, -1.2): B(x * (L / 2 - .7) - .8, 0, z, x * (L / 2 - .7) + .8, posts or (6.4 if x != s else 9), z + 1.4, BEAM)
    B(s * (L / 2 - .5) - .5, 2, -7.6, s * (L / 2 - .5) + .5, 8.4, -.6, PLANK); B(-s * (L / 2 - .5) - .5, 2, -7.6, -s * (L / 2 - .5) + .5, 5.6, -.6, PLANK)
    p = b.part(h.id('pillow'), (s * (L / 2 - 3.4), -5.0, -4.1), (0, 0, s * -9)); p.box(-2.0, -1.2, -2.9, 4, 1.5, 5.8, SHEET).box(-1.7, -1.5, -2.5, 3.4, .5, 5.0, SHEET)
    n = 5; w = (L - 8) / n; x0 = -L / 2 + 1.3 if s > 0 else -L / 2 + 6.7                            # a quilt of five strips that hangs over the side
    for i in range(n):
        for j in range(3): B(x0 + w * i, 4.9, -8.0 + 2.5 * j, x0 + w * (i + 1), 5.5 + .12 * ((i + j) % 2), -8.0 + 2.5 * (j + 1), quilt[(i * 2 + j) % len(quilt)])
        B(x0 + w * i, 2.5 - .5 * (i % 2), -8.7, x0 + w * (i + 1), 5.5, -8.0, quilt[(i * 2 + 2) % len(quilt)])
    return b


def use(h, name, side, cell, y, x=0, z=-4):
    on(h, at(h, 'u', side, cell), 'use_' + name, x, y, z)


def rug(h, cols, L=33, W=8.4):
    for i in range(11): a = -L / 2 + i * L / 11; h.bx(h.r, -W / 2 + .2 * (i % 2), 0, a, W / 2 - .2 * (i % 2), .45, a + L / 11, cols[i % len(cols)])
    for q in (-1, 1): [h.bx(h.r, -W / 2 + .3 + 1.05 * i, 0, q * (L / 2 + .5) - .6, -W / 2 + .8 + 1.05 * i, .3, q * (L / 2 + .5) + .6, SHEET) for i in range(8)]


def picture(h, side, cell, x, y, w, t, mat):
    p = at(h, 'pic', side, cell).part(h.id('pict'), (x, -y, -.5), (4, 0, 3 * (rnd(h.n) - .5))); p.box(-w / 2, -t / 2, -.35, w, t, .6, mat)
    for a in (-1, 1): p.box(-w / 2 - .4, a * t / 2 - .45, -.7, w + .8, .9, .9, GOLD).box(a * w / 2 - .45, -t / 2, -.7, .9, t, .9, GOLD)


def shelf(h, side, cell, y, W=7.4):
    p = at(h, 'shelf', side, cell); h.bx(p, -W / 2, y, -3.4, W / 2, y + .7, 0, PLANK)
    for a in (-1, 1): slab(p, h.id('arm'), (p.world @ np.array((a * (W / 2 - .8), -y, -3, 1)))[:3], (p.world @ np.array((a * (W / 2 - .8), -y + 2.6, -.2, 1)))[:3], .6, .6, BEAM, p.world[:3, 0])
    return p


def books(h, p, x, y, n, z=-2.6):
    for i in range(n): t = 1.9 + 1.1 * rnd(i, h.n); q = p.part(h.id('book'), (x, -y, z), (0, 0, 9 if i == n - 1 else 0)); w = .7 + .4 * rnd(i, 3); q.box(0, -t, 0, w, t, 2.0, CLOTHS[int(5 * rnd(i, h.n, 2))]).box(.1, -t - .05, .15, w - .2, .1, 1.7, IVORY); x += w + .06


def jars(h, p, x, y, n, z=-1.8, mat=pane):
    for i in range(n): q = p.part(h.id('jar'), (x + 2.0 * i, -y, z), (0, 30 * i, 0)); g = 1.5 + .7 * rnd(i, 4); drum(q, h.id('j'), -g, g, 1.5, mat if i % 2 == 0 else CLOTHS[i % 5], 2); drum(q, h.id('jl'), -g - .45, .5, 1.7, CLOTHS[(i + 3) % 5], 2)


# ==== the house of the mirrors =====================================================================================
def room_tall():
    h = House('candle_room_tall', (256, 128)); rug(h, (CLOTHS[0], CLOTHS[1], CLOTHS[0], CLOTHS[4]))
    spot(h, 'wardrobe', -16.6, 0, -16, 90); spot(h, 'chest', 16, 0, -16, -90); spot(h, 'dresser', 16.8, 0, -8, -90)
    # the dressing table: three glasses, little pots, a stool
    t = at(h, 'vanity', -1, 0); B = lambda *a: h.bx(t, *a); B(-7.4, 7.0, -7.2, 7.4, 8.0, 0, DOORW); B(-7.0, 5.2, -6.8, 7.0, 7.0, -.4, PLANK); B(-7.7, 7.7, -7.5, 7.7, 8.3, 0, GOLD)
    for x in (-6.4, 6.4):
        for z in (-6.4, -1): B(x - .6, 0, z - .6, x + .6, 5.4, z + .6, DOORW)
    for x in (-4.6, 0, 4.6): B(x - 2.0, 5.5, -7.1, x + 2.0, 6.8, -6.7, DOORW); B(x - .4, 5.9, -7.5, x + .4, 6.5, -7.0, GOLD)
    for i, a in enumerate((-38, 0, 38)):
        q = t.part(f'glass{i}', ((i - 1) * 4.7, -8.3, -2.2 - (0 if i == 1 else 1.0)), (0, a * -1, 0)); w, g = (2.3, 7.4) if i == 1 else (1.7, 5.6); q.box(-w, -g, -.2, 2 * w, g, .5, mirror).box(-w + .6, -g - .8, -.2, 2 * w - 1.2, .8, .5, mirror)
        for s in (-1, 1): q.box(s * w - .35, -g, -.45, .7, g, .9, GOLD)
        q.box(-w + .2, -g - 1.3, -.45, 2 * w - .4, .7, .9, GOLD).box(-w - .3, -.6, -.5, 2 * w + .6, .7, 1.0, GOLD)
    for i in range(4): q = t.part(f'pot{i}', (-5.8 + 1.5 * i + (5.0 if i > 1 else 0), -8.3, -5.6 + .7 * (i % 2)), (0, 20 * i, 0)); drum(q, f'pt{i}_', -1 - .4 * (i % 3), 1 + .4 * (i % 3), 1.2, (CLOTHS[4], HONEY, TEAL, CLOTHS[0])[i], 2); q.box(-.3, -1.9 - .4 * (i % 3), -.3, .6, .7, .6, GOLD)
    on(h, t, 'loot', -.3, 8.3, -5.2)
    s = h.r.part('stool', (-10.6, 0, 3.4), (0, 20, 0)); drum(s, 'st_', -4.6, 1.4, 4.6, CLOTHS[0], 3); drum(s, 'sb_', -3.6, .8, 4.2, GOLD, 2); [s.part(f'sl{i}', (1.5 * math.sin(i * 2.1), -3.4, 1.5 * math.cos(i * 2.1)), (12 * math.cos(i * 2.1), 0, -12 * math.sin(i * 2.1))).box(-.35, 0, -.35, .7, 3.5, .7, DOORW) for i in range(3)]
    # the tall glass in the corner, a robe thrown over it
    g = at(h, 'tall', -1, 2, -24).part('tallg', (0, 0, -3.4), (-7, 0, 0)); g.box(-2.7, -17, -.3, 5.4, 15.4, .7, mirror).box(-2.0, -18.2, -.3, 4.0, 1.2, .7, mirror)
    for a in (-1, 1): g.box(a * 2.9 - .45, -17.2, -.6, .9, 17.2, 1.2, GOLD)
    g.box(-2.4, -18.9, -.6, 4.8, .9, 1.2, GOLD).box(-3.2, -1.9, -.6, 6.4, .9, 1.2, GOLD); g.part('back', (0, -13, .5), (17, 0, 0)).box(-.5, 0, 0, 1, 13.4, .8, BEAM)
    g.box(1.2, -18.0, -.95, 3.4, 11, .5, CLOTHS[4]).box(1.6, -18.2, -.9, 2.6, .7, 2.2, CLOTHS[4]).box(3.0, -9.5, -1.2, 1.8, 4, .5, CLOTHS[4])
    # the bed under a canopy
    b = bed(h, 1, 1, (CLOTHS[0], CLOTHS[4], CLOTHS[1]), posts=21)
    h.bx(b, -10.9, 20.6, -8.6, 10.9, 21.5, 0, BEAM)
    for i in range(11): x = -10.8 + 1.96 * i; h.bx(b, x, 18.4 - .8 * (i % 2), -9.0, x + 1.9, 21.3, -8.5, CLOTHS[(0, 1)[i % 2]])
    for a in (-1, 1):
        for j in range(4): h.bx(b, a * (9.9 - 1.15 * j) - .6, 6.5 + 1.0 * j, -8.5 - .25 * (j % 2), a * (9.9 - 1.15 * j) + .6, 20.6, -7.9, CLOTHS[4])
        h.bx(b, a * 8.3 - 2.4, 11.6, -9.0, a * 8.3 + 2.4, 12.3, -7.7, GOLD)
    picture(h, 1, -1, 0, 16.5, 5, 6.5, HONEY); k = shelf(h, -1, -1, 17.5, 6.6); jars(h, k, -2.2, 18.2, 3); k = shelf(h, 1, -2, 14.5); books(h, k, -3.2, 15.2, 5); on(h, k, 'loot', 2.0, 15.2, -1.9); on(h, at(h, 'd', 1, -1), 'loot', 0, 9.6, -3.4)
    for i in range(5): q = h.r.part(f'prism{i}', (-11 + 5.5 * i, -20.5, 11 - 5 * (i % 2))); L = 2 + 2 * rnd(i, 9); q.box(-.1, 0, -.1, .2, L, .2, GOLD).part(f'prg{i}', (0, L + .7, 0), (0, 45, 45)).box(-.8, -.8, -.45, 1.6, 1.6, .9, prism)
    use(h, 'bed', 1, 1, .5); use(h, 'mirror', -1, 0, 9); use(h, 'pot', -1, 0, 9, 5.5); use(h, 'glass', -1, 2, 8); use(h, 'picture', 1, -1, 16.5, 0, -1)
    done(h)


# ==== the house of the horn ========================================================================================
def horn(p, name, at0, pts, rads, mat):
    for i in range(len(pts) - 1):
        q, L = aim(p, f'{name}{i}', pts[i], pts[i + 1], (0, 0, 1)); r0, r1 = rads[i], rads[i + 1]
        for j in range(3): q.part(f'{name}{i}_{j}', (0, 0, 0), (0, 60 * j, 0)).box(-r0, -.15, -r0 * .58, 2 * r0, L + .3, r0 * 1.16, mat)


def room_stub():
    h = House('candle_room_stub', (256, 128)); rug(h, (CLOTHS[3], CLOTHS[1], CLOTHS[2], CLOTHS[3]), 30)
    spot(h, 'wardrobe', 16.6, 0, 16, -90); spot(h, 'chest', -16, 0, 16, 90); spot(h, 'dresser', -16.8, 0, 8, 90)
    # a round stove of tiles with a kettle
    s = at(h, 'stove', -1, -2).part('stv', (0, 0, -4)); drum(s, 'sa_', -1.4, 1.4, 7.6, rock); drum(s, 'sb_', -9.4, 8.0, 6.8, TILES); drum(s, 'sc_', -10.2, .9, 7.6, rock); drum(s, 'sd_', -24, 14, 2.6, DARK, 2); drum(s, 'se_', -15, .8, 3.3, GOLD, 2)
    s.box(-1.9, -6.6, -3.75, 3.8, 3.6, 1.0, DARK).box(-1.4, -6.1, -3.9, 2.8, 2.6, .5, pane); [s.box(-1.5 + 1.25 * i, -6.2, -4.1, .4, 2.8, .4, DARK) for i in range(3)]; h.lit(s, 0, 5, -5, 4)
    k = s.part('kettle', (1.3, -10.2, -1.2), (0, 30, 0)); drum(k, 'ka_', -2.1, 2.1, 2.8, GOLD, 3); drum(k, 'kb_', -2.6, .6, 1.4, GOLD, 2); k.part('kn', (0, -1.3, -1.3), (-50, 0, 0)).box(-.3, -.3, -1.9, .6, .6, 2, GOLD); k.box(-.2, -3.7, -1.2, .4, .4, 2.4, DARK).box(-.2, -3.6, -1.3, .4, 1.6, .4, DARK).box(-.2, -3.6, .9, .4, 1.6, .4, DARK)
    # the work table with the great listening horn
    t = at(h, 'table', -1, 0).part('tb', (-4.2, 0, 0)); B = lambda *a: h.bx(t, *a); B(-7.7, 7.0, -7.6, 7.7, 8.1, 0, PLANK); B(-7.1, 2, -6.6, 7.1, 2.7, -.6, PLANK)
    for x in (-6.8, 6.8):
        for z in (-6.8, -1): B(x - .7, 0, z - .7, x + .7, 7, z + .7, BEAM)
    b = t.part('box', (-3.4, -8.1, -3.4), (0, 14, 0)); b.box(-2.6, -2.8, -2.4, 5.2, 2.8, 4.8, DOORR).box(-2.8, -3.1, -2.6, 5.6, .5, 5.2, GOLD).box(-2.8, -.5, -2.6, 5.6, .5, 5.2, GOLD); drum(b, 'plate_', -3.5, .4, 4.2, DARK, 3)
    W = lambda *v: (b.world @ np.array((*v, 1)))[:3]; horn(b, 'horn', None, [W(0, -3.6, 1.8), W(0, -7.0, 2.4), W(0, -9.6, 1.2), W(0, -11.0, -1.0), W(0, -11.9, -3.0), W(0, -12.3, -4.0)], (.4, .6, 1.0, 1.9, 3.2, 4.1), GOLD)
    for i in range(4): q = t.part(f'bell{i}', (1.4 + 1.6 * i, -8.1, -5.4 + .5 * (i % 2))); z = 1.5 - .2 * i; drum(q, f'be{i}_', -z, z, z, GOLD, 2); drum(q, f'bf{i}_', -.45, .45, z * 1.35, GOLD, 2); q.box(-.2, -z - .6, -.2, .4, .7, .4, DARK)
    on(h, t, 'loot', 4.6, 8.1, -2.8); jars(h, t, -5.4, 2.7, 3, -4, GOLD)
    for i in range(3): q = at(h, 'hang', -1, 0).part(f'hh{i}', (-3.4 + 3.8 * i, -20.3, -1.0), (0, 0, 180 + 12 * (i - 1))); [drum(q.part(f'hp{i}_{j}', (0, 1.1 * j, 0)), f'hq{i}_{j}', -1.2, 1.25, (.6, .9, 1.4, 2.2)[3 - j], (GOLD, WOOD, DARK)[i], 2) for j in range(4)]
    # a narrow bed, a rocking chair
    bed(h, 1, -1, (CLOTHS[3], CLOTHS[2], CLOTHS[1]), head=-1); r = h.r.part('rocker', (15.2, -.6, 7.2), (-5, 68, 0))
    for a in (-1, 1): [r.box(a * 2.8 - .4, .0 - .35 * abs(i - 2) * (abs(i - 2) > 1), -4.5 + 1.8 * i, .8, .7, 1.9, BEAM) for i in range(5)]; r.box(a * 2.8 - .35, -6.6, -2.8, .7, 6.6, .7, BEAM).box(a * 2.8 - .5, -7.1, -3.1, 1.0, .6, 5.8, PLANK)
    r.box(-3.1, -4.2, -3.0, 6.2, .8, 5.8, PLANK).box(-2.7, -4.9, -2.7, 5.4, .8, 5.2, CLOTHS[2]); q = r.part('rback', (0, -3.8, 2.5), (-14, 0, 0)); [q.box(-2.9 + 1.25 * i, -10 - .7 * (i in (1, 2, 3)), -.3, .8, 10, .6, BEAM) for i in range(5)]; q.box(-3.2, -11.2, -.45, 6.4, 1.3, .9, PLANK).box(-3.3, -10.4, -.9, 6.6, 6.2, .5, CLOTHS[3])
    k = shelf(h, 1, -1, 14.8, 13); books(h, k, -5.8, 15.5, 6); jars(h, k, 1.6, 15.5, 2); on(h, k, 'loot', 5.2, 15.5, -1.9); on(h, at(h, 'd', -1, 1), 'loot', 0, 9.6, -3.4)
    use(h, 'bed', 1, -1, .5); use(h, 'horn_noise', -1, 0, 12, -7.6); use(h, 'bells_noise', -1, 0, 9, -.4); use(h, 'kettle_noise', -1, -2, 12); use(h, 'stove', -1, -2, 5); use(h, 'chair', 1, 1, 5)
    done(h)


# ==== the house of the goose =======================================================================================
def room_goose():
    h = House('candle_room_goose', (256, 128)); rug(h, (CLOTHS[2], CLOTHS[1], CLOTHS[3], CLOTHS[0]), 30)
    spot(h, 'dresser', -16.8, 0, -16, 90); spot(h, 'chest', -16, 0, 16, 90); spot(h, 'wardrobe', 16.6, 0, -16, -90)
    # the table is laid
    t = at(h, 'table', -1, 0); B = lambda *a: h.bx(t, *a); B(-9.6, 7.0, -7.8, 9.6, 8.0, -.2, PLANK); B(-4.4, 7.95, -8.0, 4.4, 8.2, 0, CLOTHS[1]); B(-4.4, 5.4, -8.25, 4.4, 8.15, -7.8, CLOTHS[1]); B(-4.45, 5.5, -8.3, 4.45, 6.2, -7.75, CLOTHS[0])
    for x in (-8.6, 8.6):
        for z in (-7, -1): B(x - .7, 0, z - .7, x + .7, 7, z + .7, BEAM)
    for i, x in enumerate((-6.6, 6.6)): q = t.part(f'plate{i}', (x, -8, -4.6)); drum(q, f'pa{i}_', -.35, .35, 3.8, IVORY, 3); drum(q, f'pb{i}_', -.5, .3, 2.6, CLOTHS[3], 2); q.box(2.1, -.25, -1.4, .35, .25, 2.8, GOLD)
    q = t.part('bread', (6.6, -8.5, -4.6), (0, 20, 0)); q.box(-1.4, -1.0, -.8, 2.8, 1.0, 1.6, HONEY).box(-1.1, -1.4, -.6, 2.2, .6, 1.2, AMBER)
    q = t.part('cheese', (3.4, -8.2, -2.2), (0, -25, 0)); q.box(-1.5, -1.5, -1, 3, 1.5, 1.9, HONEY).box(-.8, -1.2, -1.05, .6, .5, .3, AMBER); drum(t.part('mug', (-4.0, -8.2, -6.4)), 'mu_', -1.6, 1.6, 1.5, WOOD, 2); taper(t, 'taper0', (.2, -8.2, -1.6), 3.4, 1.4)
    on(h, t, 'loot', -.4, 8.2, -4.8)
    for i, z in enumerate((-4.5, 4.5)): q = h.r.part(f'stool{i}', (-10.4, 0, z), (0, 20 + 40 * i, 0)); drum(q, f'so{i}_', -4.6, .9, 4.2, PLANK, 3); [q.part(f'sp{i}_{j}', (1.3 * math.sin(j * 2.1), -3.9, 1.3 * math.cos(j * 2.1)), (11 * math.cos(j * 2.1), 0, -11 * math.sin(j * 2.1))).box(-.35, 0, -.35, .7, 3.9, .7, BEAM) for j in range(3)]
    # two beds, one over the other, with a ladder; kites and a wooden goose
    b = bed(h, 1, 1, (CLOTHS[2], CLOTHS[3], CLOTHS[1], CLOTHS[0]), posts=18); B = lambda *a: h.bx(b, *a); B(-10.5, 12.4, -8.2, 10.5, 13.8, 0, BEAM); B(-10.1, 13.6, -7.8, 10.1, 14.9, -.3, SHEET); B(-10.4, 15.0, -8.3, -2.6, 16.2, -7.7, PLANK)
    for i in range(6): x = -9.8 + 2.2 * i; [B(x, 14.8, -7.9 + 2.6 * j, x + 2.2, 15.4 + .1 * ((i + j) % 2), -5.3 + 2.6 * j, CLOTHS[(0, 2, 1, 3)[(i + 2 * j) % 4]]) for j in range(3)]
    b.part('pil', (6.4, -14.8, -4.1), (0, 0, -9)).box(-2, -1.3, -2.8, 4, 1.5, 5.6, SHEET)
    l = b.part('ladder', (1.0, 0, -11.4), (14, 0, 0)); [l.box(a * 2.0 - .35, -16.5, -.4, .7, 16.5, .8, BEAM) for a in (-1, 1)]; [l.box(-2.0, -2.9 - 3.1 * i, -.3, 4, .6, .6, PLANK) for i in range(5)]
    # the goose's own place: a basket with two eggs
    n = at(h, 'nest', 1, -1).part('ns', (0, 0, -4.2)); drum(n, 'na_', -2.4, 2.4, 7.0, straw); drum(n, 'nb_', -3.3, 1.1, 7.8, straw); drum(n, 'nc_', -3.35, .5, 5.4, DARK, 3); drum(n, 'nd_', -3.0, .6, 5.6, DOWN, 3)
    for i, (x, z) in enumerate(((-1.0, .3), (1.1, -.5))): q = n.part(f'egg{i}', (x * 1.2, -2.9, z), (8, 30 * i, 12 - 24 * i)); q.box(-1.0, -2.6, -1.0, 2, 2.6, 2, GOLD).box(-1.25, -2.1, -.75, 2.5, 1.7, 1.5, GOLD).box(-.75, -2.1, -1.25, 1.5, 1.7, 2.5, GOLD).box(-.6, -3.0, -.6, 1.2, .5, 1.2, GOLD)
    for i in range(4): a = i * 1.6 + .5; n.part(f'twig{i}', (3.6 * math.sin(a), -3, 3.6 * math.cos(a)), (30 * math.cos(a), i * 50, -30 * math.sin(a))).box(-.2, -1.8, -.2, .4, 2.2, .4, STRAW)
    g = h.r.part('toy', (-9.5, 0, 12.8), (0, 160, 0)); [g.box(a * 1.2 - .35, -.9, z - .6, .7, 1.2, 1.2, DARK) for a in (-1, 1) for z in (-1.2, 1.2)]; g.box(-1.1, -1.3, -2.2, 2.2, .5, 4.4, DOORR).box(-1, -3.3, -1.7, 2, 2, 3.4, IVORY).box(-.5, -5.6, -2.2, 1, 2.8, 1, IVORY).box(-.6, -6.3, -2.7, 1.2, 1.1, 1.6, IVORY).box(-.4, -5.9, -3.5, .8, .5, .9, CLOTHS[2]).box(-1.2, -3.0, -1.0, 2.4, 1.1, 2.0, CLOTHS[3])
    q = h.r.part('kite', (-12, -19.2, 9), (72, 30, 0)); q.part('kt', (0, 0, 0), (0, 0, 45)).box(-2.6, -2.6, -.15, 5.2, 5.2, .3, CLOTHS[0]).box(-2.6, -2.6, -.2, 2.6, 2.6, .4, CLOTHS[2]).box(0, 0, -.2, 2.6, 2.6, .4, CLOTHS[2]); [q.part(f'ktl{i}', (.3 * (-1) ** i, 3.6 + 1.5 * i, 0), (0, 0, 20 * (-1) ** i)).box(-.7, -.5, -.1, 1.4, 1, .2, CLOTHS[(0, 3, 1)[i]]) for i in range(3)]
    k = shelf(h, -1, 1, 17.2, 7); jars(h, k, -2.4, 17.9, 3, mat=HONEY); picture(h, 1, -1, 0, 15, 6.4, 5, CLOTHS[3]); k = shelf(h, -1, -1, 17.2, 7); books(h, k, -3, 17.9, 3); on(h, k, 'loot', 1.8, 17.9, -1.9); on(h, at(h, 'd', -1, -2), 'loot', 0, 9.6, -3.4)
    use(h, 'bed', 1, 1, .5); use(h, 'bed_high', 1, 1, 15); use(h, 'nest_noise', 1, -1, 3); use(h, 'table', -1, 0, 8); use(h, 'toy', -1, 1, 3, 0, -10); use(h, 'picture', 1, -1, 15, 0, -1)
    done(h)


def done(h):
    duskhome.finish(h)
    if h.m.name in PLACES:
        f = os.path.join(kit.MAIN, 'resources', 'assets', 'fadedworld', 'houses', h.m.name + '_places.txt')
        open(f, 'w').write('# what | x y z from the middle of the house on its floor, blocks | yaw as the game counts it: where its front looks\n# wardrobe, dresser, chest, loot: models of their own (candle_<what>, _open or _empty when searched, candle_loot_<any>); use_<name>: part of the room that one can touch\n' + ''.join('%s %.2f %.2f %.2f %.0f\n' % p for p in PLACES[h.m.name]))


# ==== what opens: front to -z, back to the wall ====================================================================
def ward(open_):
    h = House('candle_wardrobe' + ('_open' if open_ else ''), (128, 96)); r = h.r; B = lambda *a: h.bx(r, *a)
    for x in (-3.9, 3.3): B(x, 0, -3.4, x + .6, 18, 4, DOORW)
    B(-3.9, .9, 3.5, 3.9, 18, 4, PLANK); B(-4.2, 0, -3.8, 4.2, 1.2, 4, BEAM); B(-4.3, 17.6, -4.1, 4.3, 18.7, 4, BEAM); B(-3.3, 18.7, -3.3, 3.3, 19.6, 3.6, DOORW); B(-1.4, 19.4, -3.5, 1.4, 20.9, -2.7, GOLD); B(-.7, 20.7, -3.45, .7, 21.6, -2.75, GOLD)
    if open_:
        B(-3.3, 15.6, -.2, 3.3, 16.1, .3, GOLD)
        for i in range(5): q = r.part(f'coat{i}', (-2.5 + 1.25 * i, -15.5, 0), (0, 8 * (i % 3 - 1), 3 * (i % 2))); q.box(-.45, 0, -2.2, .9, 9 + 1.5 * (i % 3), 4.2, CLOTHS[(0, 3, 1, 4, 2)[i]]).box(-.3, .2, -2.9, .6, 5.5, 5.6, CLOTHS[(0, 3, 1, 4, 2)[i]])
        B(-3.0, 1.2, -2.4, -.4, 2.6, 1.6, LEATHER); B(.6, 1.2, -2.6, 1.6, 2.5, .2, WINE); B(1.9, 1.2, -2.6, 2.9, 2.5, .2, WINE)
    for s in (-1, 1):
        d = r.part(f'wd{s}', (s * 3.85, 0, -3.5), (0, s * -112 if open_ else 0, 0)); x = 0 if s < 0 else -3.8
        d.box(x, -17.4, -.6, 3.8, 16.2, .7, DOORW)
        for y in (2.2, 9.9): d.box(x + .6, -y - 6.4, -.85, 2.6, 6.4, .4, DOORO if y < 5 else CLOTHS[4])
        d.box(x + (3.0 if s < 0 else .2), -9.9, -1.4, .6, 1.4, .8, GOLD)
    done(h)


def wardrobe(): ward(False)
def wardrobe_open(): ward(True)


def dress(open_):
    h = House('candle_dresser' + ('_open' if open_ else ''), (96, 64)); r = h.r; B = lambda *a: h.bx(r, *a)
    B(-3.8, 1.2, -2.6 if open_ else -3.0, 3.8, 8.8, 3.8, DOORO); B(-4.1, 8.7, -3.5, 4.1, 9.6, 3.9, PLANK); B(-4.0, .8, -3.3, 4.0, 1.5, 3.8, BEAM); B(-3.95, 1.2, -3.2, -3.2, 8.8, -2.4, BEAM); B(3.2, 1.2, -3.2, 3.95, 8.8, -2.4, BEAM)
    for x in (-3.3, 3.3):
        for z in (-2.6, 3): B(x - .5, 0, z - .5, x + .5, 1, z + .5, BEAM)
    for j, y in enumerate((1.7, 4.1, 6.5)):
        o = (1.2, .2, 3.6)[j] if open_ else 0; d = r.part(f'dr{j}', (0, -y, -3.1 - o)); d.box(-3.1, -2.1, -.3, 6.2, 2.1, .6, PLANK).box(-2.7, -1.7, -.5, 5.4, 1.3, .3, DOORO); [d.box(x - .4, -1.3, -.95, .8, .6, .6, GOLD) for x in (-1.5, 1.5)]
        if o > .5:
            d.box(-3.0, -1.7, .3, .4, 1.7, o + .2, PLANK).box(2.6, -1.7, .3, .4, 1.7, o + .2, PLANK).box(-2.7, -.5, .3, 5.4, .4, o + .2, DARK); d.box(-2.3, -1.9, .5, 2.2, 1.3, o - .3, CLOTHS[1]).part(f'sock{j}', (1.2, -1.9, .6), (0, 0, 14)).box(-.8, -.2, 0, 1.9, 1.0, o - .5, CLOTHS[0])
            if j == 2: d.box(.9, -2.0, -.75, 1.3, 3.0, .35, CLOTHS[3])
    done(h)


def dresser(): dress(False)
def dresser_open(): dress(True)


# ==== what one carries away: small, 0,0,0 is its foot, front to -z =================================================
def small(name, make, size=(64, 32)):
    def f(): h = House('candle_loot_' + name, size); make(h, h.r); done(h)
    return f


def l_candlestick(h, r):
    drum(r, 'a_', -.6, .6, 2.6, GOLD, 3); drum(r, 'b_', -3.0, 2.5, .6, GOLD, 2); drum(r, 'c_', -2.0, .5, 1.1, GOLD, 2); r.box(-1.9, -2.9, -.25, 3.8, .5, .5, GOLD)
    for i, x in enumerate((-1.8, 0, 1.8)): y = -3.3 if i != 1 else -3.9; q = r.part(f't{i}', (x, y, 0)); drum(q, f'd{i}_', -.1, .4, 1.1, GOLD, 2); q.box(-.3, -1.5 + .3 * i, -.3, .6, 1.5 - .3 * i, .6, IVORY); f = fire(q.world[1, 3] - 1.6 + .3 * i, 1.2); q.box(-.2, -2.3 + .3 * i, -.2, .4, .9, .4, f)


def l_mirror(h, r):
    q = r.part('m', (0, -.3, .2), (-64, 0, 0)); q.box(-.35, -1.9, -.3, .7, 2.0, .6, GOLD)
    for w, t in ((1.3, 2.5), (1.9, 1.7)): q.box(-w, -3.3 - t / 2 - .3, -.2, 2 * w, t + .6, .5, GOLD).box(-w + .35, -3.3 - t / 2, -.35, 2 * w - .7, t, .3, mirror)


def l_clock(h, r):
    r.box(-1.7, -.6, -1.1, 3.4, .6, 2.2, DOORR).box(-1.3, -3.9, -.8, 2.6, 3.4, 1.6, DOORR).box(-1.6, -4.4, -1.0, 3.2, .6, 2.0, GOLD).box(-.7, -5.0, -.6, 1.4, .7, 1.2, GOLD)
    d = r.part('face', (0, -2.5, -.85)); [d.box(-w, -t, -.1 - .01 * i, 2 * w, 2 * t, .25, IVORY) for i, (w, t) in enumerate(((.95, .55), (.55, .95)))]; d.box(-.1, -.75, -.25, .2, .8, .15, DARK).box(-.1, -.1, -.25, .6, .2, .15, DARK); r.box(-.25, -1.2, -.95, .5, .5, .2, GOLD)


def l_musicbox(h, r):
    r.box(-1.9, -1.7, -1.4, 3.8, 1.7, 2.8, DOORW).box(-2.0, -.3, -1.5, 4, .3, 3, GOLD).box(-2.0, -1.8, -1.5, 4, .3, 3, GOLD); q = r.part('lid', (0, -1.8, 1.4), (-72, 0, 0)); q.box(-1.9, -.4, -2.8, 3.8, .4, 2.8, DOORW).box(-1.5, -.1, -2.4, 3, .2, 2, mirror)
    r.box(-.2, -2.2, -.3, .4, .5, .4, GOLD).box(-.6, -2.9, -.5, 1.2, .8, .8, CLOTHS[4]).box(-.25, -3.9, -.3, .5, 1.1, .4, IVORY).part('arm', (0, -3.5, -.1), (0, 0, 24)).box(-1.0, -.15, -.1, 2, .25, .25, IVORY); r.box(1.9, -1.1, -.2, .7, .3, .3, GOLD).box(2.4, -1.6, -.2, .3, .8, .3, GOLD)


def l_pie(h, r):
    drum(r, 'a_', -.3, .3, 4.4, IVORY, 3); drum(r, 'b_', -1.2, .9, 3.8, AMBER); drum(r, 'c_', -1.45, .35, 3.2, HONEY)
    for i in range(3): r.part(f'l{i}', (0, -1.5, 0), (0, 30, 0)).box(-1.5, -.15, -1.2 + .95 * i, 3, .3, .45, AMBER).box(-1.2 + .95 * i, -.2, -1.5, .45, .3, 3, AMBER)
    drum(r, 'd_', -1.55, .2, 2.4, CLOTHS[0], 2)


def l_honey(h, r):
    drum(r, 'a_', -2.6, 2.6, 2.8, pane, 3); drum(r, 'b_', -3.2, .8, 3.0, CLOTHS[2], 3); drum(r, 'c_', -2.5, .3, 2.95, RUST, 2); r.part('sp', (.4, -3.0, 0), (0, 0, 24)).box(-.15, -2.2, -.15, .3, 2.4, .3, WOOD); r.box(-.8, -1.9, -1.5, 1.6, 1.1, .2, IVORY)


def l_egg(h, r):
    drum(r, 'a_', -.4, .4, 2.2, GOLD, 2); drum(r, 'b_', -1.1, .9, 1.0, GOLD, 2)
    for i in range(4): r.part(f'c{i}', (0, -1, 0), (0, 90 * i, 0)).box(-.15, -1.0, -1.15, .3, 1.1, .3, GOLD)
    for i, (y, t, w) in enumerate(((1.2, .7, 1.4), (1.8, 1.4, 2.0), (3.1, .8, 1.6), (3.8, .5, 1.0))): drum(r, f'd{i}_', -y - t, t + .1, w, (TEAL, TEAL, TEAL, GOLD)[i], 2)
    drum(r, 'e_', -2.7, .4, 2.15, GOLD, 2)


def l_bell(h, r):
    for i, (y, t, w) in enumerate(((0, .5, 2.9), (.45, 1.0, 2.3), (1.4, .9, 1.8), (2.2, .5, 1.2))): drum(r, f'a{i}_', -y - t, t + .05, w, GOLD, 3)
    drum(r, 'b_', -4.4, 1.8, .7, DOORR, 2); drum(r, 'c_', -4.9, .7, 1.0, DOORR, 2)


LOOT = {k[2:]: small(k[2:], v) for k, v in list(globals().items()) if k.startswith('l_')}
for n in ('tall', 'stub', 'goose'): FREE['candle_room_' + n] = lambda x, y, z: abs(x) <= 1
ALL = {n: globals()[n] for n in ('room_tall', 'room_stub', 'room_goose', 'wardrobe', 'wardrobe_open', 'dresser', 'dresser_open')} | LOOT
if __name__ == '__main__':
    for n in sys.argv[1:] or ALL: ALL[n]()
