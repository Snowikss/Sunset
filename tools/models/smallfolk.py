"""Act 1: the nameless shades at work. One model for all of them: tool<k>, wear<k> (on the body) and hat<k> (on the head) belong to job k and
are shown by ShadeNamelessModel; 1 hauler, 2 digger, 3 gardener's hand, 4 builder, 5 lamp keeper, 6 watcher. Three colours of cloth:
shade_nameless.png, _1, _2. Run: python3 tools/models/smallfolk.py"""
from workers import *
from workers import nameless, STRAW, WOOD, IRON, BRASS, PLUM, NIGHTCLOTH, LINING, starry, stuff
from duskhome import SILVER, moon, TEAL, TEALSTEM, ROSE, VIOLET, BARE, pod
from radiants import drum

PAPER = stuff((168, 160, 176), (214, 206, 214), 4011, .06); KERCHIEF = stuff((140, 62, 110), (196, 104, 150), 4021, .14); APRON = stuff((52, 104, 100), (88, 150, 134), 4031, .14)
COAT = stuff((58, 50, 74), (96, 84, 112), 4041, .12); GREY = stuff((116, 120, 150), (168, 172, 198), 4051, .12); WICKER = stuff((104, 84, 92), (158, 130, 122), 4061, .25)


def around(p, name, y, h, r0, mat, n=10, tilt=0, t=.35, gap=()):
    """Cloth all the way round, as flat pieces that overlap a little."""
    w = 2 * r0 * math.tan(math.pi / n) + .25
    for i in range(n):
        if i in gap: continue
        a = 360 / n * i; p.part(f'{name}{i}', (-r0 * math.sin(math.radians(a)), y, -r0 * math.cos(math.radians(a))), (0, a, 0)).part(f'{name}t{i}', (0, 0, 0), (tilt, 0, 0)).box(-w / 2, 0, -t / 2, w, h, t, mat)


def dress():
    m = nameless(False); m.parts_before = {p.name for p in m.parts}; P = {p.name: p for p in m.parts}; b, h = P['body'], P['head']
    # 1 hauler: a basket on the back that is taller than its head allows
    w = b.part('wear1', (0, 0, 0)); k = w.part('basket', (0, -5.2, 4.2), (-8, 0, 0)); k.box(-2.6, -3.0, -1.5, 5.2, 5.6, .5, WICKER).box(-2.6, -3.0, 1.7, 5.2, 5.6, .5, WICKER).box(-2.6, -3.0, -1.2, .5, 5.6, 3.1, WICKER).box(2.1, -3.0, -1.2, .5, 5.6, 3.1, WICKER).box(-2.4, 2.1, -1.2, 4.8, .5, 3.0, WICKER).box(-2.85, -3.3, -1.75, 5.7, .7, 4.2, WICKER)
    for i, (x, y, z, s) in enumerate(((-1.1, -3.4, .2, 1.9), (.9, -3.7, .6, 2.2), (.1, -4.3, -.1, 1.6))): k.part(f'haul{i}', (x, y, z), (20 * i, 35 + 50 * i, 15)).box(-s / 2, -s / 2, -s / 2, s, s, s, (bit, WOOD, bit)[i])
    for s in (-1, 1): w.part(f'strap{s + 1}', (s * 1.9, -7.9, -.2), (0, 0, s * -6)).box(-.45, -.2, -2.9, .9, .5, 5.6, STRAW).box(-.45, 0, -3.2, .9, 3.6, .45, STRAW)
    # 2 digger: a kerchief and a band with a moon glass on the forehead; a pick
    w = b.part('wear2', (0, -7.7, 0)); around(w, 'ker', -.3, 1.7, 3.15, KERCHIEF, 10, -14); w.part('kerp', (0, 1.3, -3.5), (-16, 0, 45)).box(-1.2, -1.2, -.2, 2.4, 2.4, .4, KERCHIEF)
    t = h.part('hat2', (0, -4.5, 0)); t.box(-3.15, -.1, -3.0, 6.3, 1.1, 5.9, STRAW).box(-1.0, -.6, -3.7, 2, 2, .9, SILVER).box(-.65, -.25, -3.95, 1.3, 1.3, .5, moon)
    q = b.part('tool2', (0, 0, 0)); q.box(-.4, -5.6, -.4, .8, 8.4, .8, BARE).box(-.6, -5.9, -.9, 1.2, 1.3, 1.8, IRON)
    for s in (-1, 1): a = q.part(f'pick{s + 1}', (0, -5.3, s * .7), (s * -14, 0, 0)); a.box(-.45, -.45, 0 if s > 0 else -2.4, .9, .9, 2.4, IRON); a.part(f'pickt{s + 1}', (0, 0, s * 2.2), (s * -18, 0, 0)).box(-.3, -.35, 0 if s > 0 else -1.7, .6, .65, 1.7, SILVER)
    # 3 gardener's hand: a straw hat with a flower, an apron; a can
    w = b.part('wear3', (0, 0, 0)); w.part('apron', (0, -6.0, -3.0), (-9, 0, 0)).box(-2.0, 0, -.35, 4.0, 5.0, .35, APRON).box(-1.4, 2.4, -.6, 2.8, 1.5, .4, TEALSTEM).box(.2, 1.5, -.55, .5, 1.2, .3, ROSE)
    t = h.part('hat3', (0, -4.4, .2), (-7, 0, 4)); drum(t, 'brim', -.2, .5, 10.2, STRAW, 4); drum(t, 'crown', -2.4, 2.3, 6.7, STRAW, 4); drum(t, 'hband', -.9, .8, 7.0, KERCHIEF, 4); t.part('hflower', (1.9, -1.4, -3.2), (20, -30, 14)).box(-.9, -.9, -.3, 1.8, 1.8, .5, ROSE).box(-.35, -.35, -.5, .7, .7, .5, moon)
    q = b.part('tool3', (0, 0, 0)); q.box(-.3, -.3, -1.3, .6, .6, 2.6, BRASS).box(-.3, 0, -1.5, .6, 1.5, .5, BRASS).box(-.3, 0, 1.0, .6, 1.5, .5, BRASS); drum(q, 'can', 1.2, 2.7, 3.4, SILVER, 4); q.part('spout', (0, 3.2, -1.4), (-38, 0, 0)).box(-.35, -.35, -3.2, .7, .7, 3.4, SILVER).box(-.75, -.75, -3.7, 1.5, 1.5, .6, SILVER)
    d = b.part('drops', (0, 0, 0)); [d.part(f'drop{i}', (.35 * math.sin(2.4 * i), 0, .3 * math.cos(2.4 * i))).box(-.16, -.3, -.16, .32, .7, .32, moon) for i in range(6)]
    # 4 builder: a hat folded out of a star map, a belt, a rolled plan on the back; a mallet
    w = b.part('wear4', (0, 0, 0)); around(w, 'belt', -4.3, .9, 3.5, STRAW, 10, 0, .5); w.box(-.7, -4.5, -4.05, 1.4, 1.3, .5, BRASS); w.part('plan', (1.3, -6.0, 3.3), (0, 0, 32)).box(-.8, -4.6, -.8, 1.6, 7.6, 1.6, PAPER).box(-.95, -1.6, -.95, 1.9, .7, 1.9, KERCHIEF); w.part('pouch', (-3.0, -3.9, -1.2), (0, 20, 4)).box(-.7, 0, -.9, 1.2, 1.7, 1.8, STRAW)
    t = h.part('hat4', (0, -4.6, .2), (-3, 0, -3))
    for s in (-1, 1): t.part(f'fold{s + 1}', (0, .3, s * 2.9), (s * 42, 0, 0)).box(-3.2, -4.4, -.2, 6.4, 4.6, .4, PAPER); t.part(f'foldb{s + 1}', (0, .3, s * 3.1), (s * 12, 0, 0)).box(-3.7, -1.5, -.2, 7.4, 1.6, .4, PAPER)
    for s in (-1, 1): t.part(f'gable{s + 1}', (s * 2.85, .1, 0), (45, 0, 0)).box(-.2, -2.05, -2.05, .4, 4.1, 4.1, PAPER)
    q = b.part('tool4', (0, 0, 0)); q.box(-.35, -3.0, -.35, .7, 4.8, .7, BARE).box(-1.2, -4.8, -1.9, 2.4, 2.3, 3.8, WOOD).box(-1.3, -4.9, -1.3, 2.6, 2.5, .5, BRASS).box(-1.3, -4.9, .8, 2.6, 2.5, .5, BRASS)
    # 5 lamp keeper: a short grey cape and a long scarf; a pole with a hook and a lamp on it
    w = b.part('wear5', (0, -7.9, 0)); around(w, 'mant', .1, 2.7, 3.0, GREY, 10, -26); around(w, 'scarf', -.2, 1.1, 3.1, PLUM, 10, 0, .7); s5 = w.part('tail5', (1.5, .5, 3.1), (12, 0, 0)); s5.box(-.8, 0, -.2, 1.6, 3.6, .4, PLUM).part('tail5b', (0, 3.5, 0), (10, 0, 0)).box(-.8, 0, -.2, 1.6, 2.0, .4, KERCHIEF)
    for s in (-1, 1): w.part(f'stud{s + 1}', (s * 2.9, 1.1, -1.4)).box(-.45, -.45, -.45, .9, .9, .9, moon)
    q = b.part('tool5', (0, 0, 0)); q.box(-.33, -10.5, -.33, .66, 16.0, .66, BARE).box(-.5, -9.0, -.5, 1, .6, 1, SILVER); q.box(-.3, -11.0, -2.2, .6, .6, 2.5, SILVER).box(-.3, -11.0, -2.7, .6, 1.3, .6, SILVER); pod(q.part('lampat', (0, -9.9, -2.4)), 'lamp5', (0, 0, 0), .8, .5)
    # 6 watcher: a long coat with a high collar, a hat with a feather; a horn
    w = b.part('wear6', (0, 0, 0)); around(w, 'coat', -7.3, 6.5, 3.15, COAT, 10, -9, .4, (0,)); around(w, 'coll', -9.2, 2.3, 3.75, COAT, 10, 12, .5, (0, 1, 9)); [w.box(s * 1.55 - .3, -6.0 + 1.7 * i, -4.0 - .25 * i, .6, .6, .5, BRASS) for i in range(3) for s in (-1, 1)]
    t = h.part('hat6', (0, -4.5, .1), (-5, 0, -4)); drum(t, 'brima', -.1, .5, 9.0, COAT, 4); drum(t, 'top6', -2.7, 2.7, 6.6, COAT, 4); drum(t, 'band6', -.9, .8, 6.9, BRASS, 4); t.part('feather', (3.1, -1.2, .6), (-34, 0, 20)).box(-.2, -4.4, -.7, .4, 4.6, 1.4, GREY).box(-.25, -5.2, -.4, .5, 1.0, .9, moon)
    q = b.part('tool6', (0, 0, 0)); q.box(-.4, -.4, -1.4, .8, .8, 1.6, BRASS); u = q.part('horn1', (0, 0, -1.2), (-12, 0, 0)); u.box(-.6, -.6, -2.0, 1.2, 1.2, 2.1, HORNY); u = u.part('horn2', (0, 0, -1.8), (-16, 0, 0)); u.box(-.85, -.85, -2.0, 1.7, 1.7, 2.1, HORNY); u = u.part('horn3', (0, 0, -1.8), (-16, 0, 0)); u.box(-1.15, -1.15, -1.6, 2.3, 2.3, 1.8, HORNY).box(-1.35, -1.35, -1.9, 2.7, 2.7, .5, BRASS).box(-.9, -.9, -1.97, 1.8, 1.8, .1, LINING)
    m.worn |= {p.name for p in m.parts} - m.parts_before; return m


HORNY = stuff((120, 104, 120), (196, 182, 190), 4071, .2)


def dyed(mat, K):
    def out(px):
        r = (*mat(px), None, None)[:3]; c = np.asarray(r[0], float); L = c.mean(1, keepdims=True); return np.clip(L * np.array(K), 0, 255) * .8 + c * .2, r[1], r[2]
    return out


if __name__ == '__main__':
    m = dress(); m.build(); name = m.name; mats = [b.mat for b in m.boxes]
    for i, K in ((1, (.62, 1.16, 1.22)), (2, (1.22, .78, 1.06))):
        for b, a in zip(m.boxes, mats): b.mat = dyed(a, K) if a in (NIGHTCLOTH, starry, LINING) else a
        m.name = f'{name}_{i}'; m.paint()
