"""Act 1: the room of the Darkness, in the hollow of the night tree (dusk_tree*.bin has the walls and the bowl). She is 2.3 blocks tall:
a worktop is 8.8 units high, a seat 4.5 (8 units are a block). No fire: her stove is a warm moonstone.
Run: python3 tools/models/duskroom.py (FAST=1, SOLID=1 as in duskhome.py)."""
import sys
from duskhome import *
import duskhome


def inn(r, name, a, R, y=0, turn=0):
    """A thing that stands R from the middle and looks at it; a from the door, towards +x."""
    t = math.radians(a); return r.part(name, (R * math.sin(t), -y, -R * math.cos(t)), (0, 180 - a + turn, 0))


def jar(p, name, x, y, z, w, h, mat, lid=None):
    q = p.part(name, (x, -y, z), (0, 37 * len(name) + 40 * x, 0)); q.box(-w / 2, -h, -w / 2, w, h, w, mat).box(-w * .38, -h - .5, -w * .38, w * .76, .6, w * .76, lid or PALE); return q


DOUGH = lambda px: (ramp(cells(px, 2401, Q), (206, 190, 206), (240, 228, 232)),)
CRUST = lambda px: (ramp(.6 * cells(px, 2402, Q) + .4 * noise(px.p, .5, 2403), (128, 84, 110), (196, 146, 150), (226, 186, 176)),)
BREW = lambda px: lum(ramp(.5 * cells(px, 2411, Q) + .5 * noise(px.p, .6, 2412), (86, 64, 170), (150, 120, 230), (210, 190, 255)), .7)


def rug(px):
    d = np.hypot(px.p[:, 0], px.p[:, 2]); a = np.arctan2(px.p[:, 0], px.p[:, 2]); k = np.floor(d / 1.6).astype(int); c = np.array([(196, 190, 220), (132, 72, 138), (60, 62, 128), (74, 134, 150), (210, 130, 168), (60, 62, 128), (132, 72, 138), (196, 190, 220)], float)[np.minimum(k, 7)]
    m = (k == 2) & (np.floor(a * 8) % 2 == 0) | (k == 5) & (np.floor(a * 14) % 3 == 0); c[m] = (214, 206, 232); return (c * (.82 + .3 * cells(px, 2421, Q))[:, None],)


def hearth():
    h = House('dusk_hearth', (320, 224)); r = h.r
    drum(r, 'rug_', -.85, .5, 25, rug)
    # ---- the kitchen, left of the door as one comes in
    k = inn(r, 'stove', 78, 19.3); LIGHTS.append(((k.world @ np.array((0, -3, -4, 1)))[:3], 4)); LIGHTS.append(((k.world @ np.array((0, -9, 0, 1)))[:3], 4))
    k.box(-6.4, -5, -3, 3, 5, 7.4, stone).box(3.4, -5, -3, 3, 5, 7.4, stone).box(-3.6, -5, 2.4, 7.2, 5, 2, stone).box(-6.8, -6, -3.6, 13.6, 1.2, 8.4, stone).box(-3.5, -.8, -2.6, 7, .8, 5, stone)
    for i in range(6): k.part(f'coal{i}', (-2.3 + 1.5 * (i % 3) + .4 * (i // 3), -1.6, -1.2 + 2 * (i // 3)), (30 * i, 40 * i, 20 * i)).box(-.95, -.95, -.95, 1.9, 1.9, 1.9, moon)
    drum(k, 'pot_', -9.2, 3.2, 7.4, TIMBER); drum(k, 'potr_', -9.9, .9, 8.2, SILVER); drum(k, 'brew_', -9.5, .5, 6.4, BREW)
    for i in range(4): k.part(f'veg{i}', (1.9 * math.sin(1.7 * i), -9.7, 1.9 * math.cos(1.7 * i)), (0, 50 * i, 0)).box(-.6, -.4, -.5, 1.2, .5, 1, (ROSE, TEALSTEM, pearl, VIOLET)[i])
    for a in (-1, 1): k.box(a * 4.3 - .4, -9.4, -.9, .8, .8, 1.8, SILVER)
    chain(k, 'flue', [tuple((k.world @ np.array((x, -y, z, 1)))[:3] * (1, -1, 1) + (0, 24, 0)) for x, y, z in ((0, 19.5, 2.5), (-1.2, 24, 3.3), (.5, 29, 2.5), (0, 35, 3))], (9, 6, 5, 5), BARK)
    k.box(-5.4, -20.4, -3.2, 10.8, 1.4, 8, TIMBER)
    for i in range(4): q = k.part(f'tool{i}', (-4 + 2.6 * i, -19, 3.2), (0, 0, 3 * (i % 2))); q.box(-.2, 0, -.2, .4, 3.0 + i % 2, .4, SILVER).box(-.8, 2.9 + i % 2, -.5, 1.6, 1.4, 1, (SILVER, PALE)[i % 2])
    w = inn(r, 'bench', 116, 20.6); w.box(-6.4, -8.8, -2.9, 12.8, 1.1, 6.4, PALE).box(-5.8, -7.7, -2.2, 1.3, 7.7, 1.3, TIMBER).box(4.5, -7.7, -2.2, 1.3, 7.7, 1.3, TIMBER).box(-5.8, -7.7, 1.8, 1.3, 7.7, 1.3, TIMBER).box(4.5, -7.7, 1.8, 1.3, 7.7, 1.3, TIMBER).box(-5.4, -3, -2, 10.8, .7, 5, BOARD)
    w.box(-3.6, -9.3, -2.2, 5.4, .5, 3.8, BOARD); drum(w.part('loaf', (-1.4, -9.3, -.2)), 'lo_', -1.9, 1.9, 3.0, CRUST, 2); w.part('slice', (1.4, -9.3, -1), (0, 20, 0)).box(-1.0, -.5, -.9, 2, .5, 1.8, DOUGH); w.part('pin', (3.9, -9.5, -.9), (0, 62, 0)).box(-2.6, -.6, -.5, 5.2, 1.1, 1.1, PALE).box(-3.6, -.3, -.2, 7.2, .5, .5, TIMBER)
    jar(w, 'flour', -5, 8.8, 1.8, 2.0, 2.6, RAGS[1]); jar(w, 'j2', 4.8, 8.8, 2, 1.8, 2.2, moon); drum(w.part('crock', (-2.6, -2.9, .4)), 'cr_', -2.8, 2.8, 3.6, PLUM, 2); drum(w.part('crock2', (2.4, -2.9, .6)), 'cs_', -2.2, 2.2, 4.0, stone, 2)
    for i in range(3): fungus(w, f'mush{i}', 2.6 + 1.1 * i, 8.8, 1.2 - .9 * (i % 2), .5, 20 * (i - 1), i)
    # ---- her chair, a quilt over its back, wool in a basket
    c = inn(r, 'chair', -78, 18.6); c.box(-4.3, -4.5, -3.6, 8.6, 1.3, 7.6, TIMBER).box(-3.7, -5.0, -3.3, 7.4, 1.0, 6.4, RAGS[0]); b = c.part('back', (0, -4, 3.4), (-9, 0, 0)); b.box(-4.4, -12, -.5, 1.2, 12, 1.3, TIMBER).box(3.2, -12, -.5, 1.2, 12, 1.3, TIMBER).box(-3.4, -11.2, -.2, 6.8, 10.6, .8, BOARD).box(-2.9, -8.0, -1.4, 5.8, 7.4, 1.4, RAGS[3])
    for i, x in enumerate((-3.2, 0, 3.2)): b.box(x - 1.4, -13.0 - (1.2 if i == 1 else 0), -.5, 2.8, 2.0 + (1.2 if i == 1 else 0), 1.3, TIMBER)
    for i in range(5): b.box(-4.9 + 1.96 * i, -12.2, .7, 1.9, 7.6 + .5 * (i % 2), .5, RAGS[(4, 1, 2, 1, 0)[i]]); b.box(-4.9 + 1.96 * i, -12.7, -.8, 1.9, .6, 2.0, RAGS[(4, 1, 2, 1, 0)[i]])
    for s in (-1, 1): c.box(s * 4.3 - .8, -8.0, -3.6, 1.6, 1.0, 7.4, TIMBER).box(s * 4.3 - .6, -7, -3.4, 1.2, 7, 1.2, TIMBER).box(s * 4.3 - .6, -4, 2.6, 1.2, 4, 1.2, TIMBER)
    q = inn(r, 'wool', -46, 20); drum(q, 'wb_', -2.8, 2.8, 4.8, weave, 3); drum(q, 'wr_', -3.1, .6, 5.3, PALE, 3)
    for i in range(4): q.part(f'ball{i}', (1.1 * math.sin(1.6 * i), -3.2 - .6 * (i == 3), 1.1 * math.cos(1.6 * i)), (30 * i, 20 * i, 0)).box(-1, -1, -1, 2, 2, 2, (RAGS[4], RAGS[3], pearl, RAGS[2])[i])
    l = inn(r, 'stand', -56, 23.5); l.box(-.5, -16, -.5, 1, 16, 1, TIMBER).box(-1.8, -.7, -1.8, 3.6, .7, 3.6, TIMBER).box(-.4, -16.5, -3.4, .8, .8, 3.8, TIMBER); pod(l, 'hang0', (0, -16, -3), .9, 1); LIGHTS.append(((l.world @ np.array((0, -13, -3, 1)))[:3], 3))
    # ---- shelves, deep into the room on the right
    s = inn(r, 'shelf', -143, 22.6); n = 0
    for x in (-7.2, 7.2): s.box(x - .6, -24, -1.6, 1.2, 24, 3.4, TIMBER)
    for j, y in enumerate((4, 9.5, 14.5, 19.5)):
        s.box(-7, -y, -1.9, 14, .8, 3.8, PALE if j % 2 else BOARD); x = -6.2
        while x < 5.6:
            k0 = rnd(n, 7); n += 1
            if k0 < .42:
                for b0 in range(3): hh = 2.5 + 1.1 * rnd(n, b0); s.box(x + .85 * b0, -y - hh, -1.1, .8, hh, 2.2, RAGS[int(5 * rnd(n, b0, 2))])
                x += 2.9
            elif k0 < .85: w0 = 1.5 + .8 * rnd(n, 3); jar(s, f'sj{n}', x + w0 / 2, y, 0, w0, 1.6 + 1.5 * rnd(n, 4), (moon, PLUM, pearl, stone, BREW)[n % 5]); x += w0 + .6
            else: fungus(s, f'sm{n}', x + 1, y, 0, .6, 8, n); x += 2.3
    s.box(-7.6, -24.8, -1.9, 15.2, 1, 4, TIMBER); [s.box(-6.6 + 2.2 * i, -23.9, -2.0, 2.1, 1.5 + .5 * (i % 2), .4, RAGS[(0, 3)[i % 2]]) for i in range(6)]
    # ---- a small round table with tea, two stools
    t = inn(r, 'tea', -112, 17.2); drum(t, 'tt_', -7.4, 1, 9, PALE); drum(t, 'tl_', -6.6, 6.6, 1.8, TIMBER, 2); drum(t, 'tf_', -.8, .8, 4.6, TIMBER, 2); drum(t, 'tc_', -7.6, .5, 6.4, RAGS[3])
    drum(t.part('dish', (-1.2, -7.6, 1.6)), 'di_', -.4, .4, 3.4, SILVER, 2); [t.part(f'bun{i}', (-1.9 + .9 * i, -8.0, 1.3 + .7 * (i % 2)), (0, 30 * i, 0)).box(-.55, -.8, -.5, 1.1, .8, 1, CRUST) for i in range(3)]
    for i, (x, z) in enumerate(((2.4, -1.6), (-2.5, -1.9))): q = t.part(f'cup{i}', (x, -7.6, z)); q.box(-.6, -1.1, -.6, 1.2, 1.1, 1.2, PLUM).box(-.45, -1.2, -.45, .9, .15, .9, BREW).box(.6, -.9, -.15, .4, .6, .3, PLUM)
    v = t.part('vase', (1.8, -7.6, 1.7)); drum(v, 'va_', -1.8, 1.8, 1.3, moon, 2); bell(v, 'vf', (0, -1.6, 0), 2.6, (6, 0, 8), ROSE, .55)
    for i, (x, z) in enumerate(((16.5, -13.2),)): q = r.part(f'stool{i}', (x, 0, z)); drum(q, f'sl{i}_', -3.9, 3.9, 3.2, BARE, 2); drum(q, f'sc{i}_', -4.5, .9, 4.4, RAGS[(2, 4)[i]], 3)
    # ---- from the ceiling: herbs to dry, lamps
    for i in range(9):
        a = math.radians(64 + 11 * i); q = r.part(f'herb{i}', (17.5 * math.sin(a), -33.5, -17.5 * math.cos(a)), (0, 40 * i, 5 * (rnd(i) - .5))); L = 3 + 2.5 * rnd(i, 2); q.box(-.15, 0, -.15, .3, L, .3, PALE); [q.part(f'hb{i}_{j}', (0, L - .3, 0), (14 * (j - 1), 60 * j, 10 * (j - 1))).box(-.3, 0, -.3, .6, 3, .6, TEALSTEM).box(-.8, 2.4, -.8, 1.6, 2.2, 1.6, (ROSE, VIOLET, INK)[(i + j) % 3]) for j in range(3)]
    for i, (x, z, d) in enumerate(((-8, -3, 5), (9, 5, 7), (0, -12, 4))): pod(r, f'hang{i + 1}', (x, -33.5, z), 1.15, d); LIGHTS.append((V(x, 33 - d - 2, z), 3))
    finish(h)


# where she stands for each chore, blocks of the game from the middle of the tree; yaw as the game counts it (0 looks to +z, 90 to -x)
def places():
    out = []
    for n, a, R in (('1 stove', 78, 14.6), ('5 shelves', -143, 17.4)): t = math.radians(a); out.append((n, -R * math.sin(t) / 8, -R * math.cos(t) / 8, math.degrees(math.atan2(math.sin(t), -math.cos(t)))))
    t = math.radians(-78); out.append(('4 chair', -18.0 * math.sin(t) / 8, -18.0 * math.cos(t) / 8, math.degrees(math.atan2(-math.sin(t), math.cos(t)))))
    t = math.radians(-112); out.append(('3 tea', -11.2 * math.sin(t) / 8, -11.2 * math.cos(t) / 8, math.degrees(math.atan2(math.sin(t), -math.cos(t))))); out.append(('2 broom, the middle of the room', 0, -.6, 0.)); return out


FREE['dusk_hearth'] = lambda x, y, z: abs(x) <= 1 and z < 2 or math.hypot(x, z) < 1.6
if __name__ == '__main__':
    hearth()
    if os.environ.get('SOLID'): [print('%s  x %.2f z %.2f yaw %.0f' % p) for p in places()]
