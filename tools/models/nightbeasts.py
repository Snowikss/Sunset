"""Act 1: who lives on the night side. Snail with a garden on its back, heron, toad, fox, and the small round birds that go in flocks.
Every one has a second picture, <name>_burnt.png: ash with fire in its cracks, for the land that is still lost.
Run: python3 tools/models/nightbeasts.py [snail heron toad fox puff]. Joints: see NightBeastModel."""
import sys
from duskhome import *
from kit import Model, _hash
from workers import stuff, dots, aim, PLUM
from mobs import Z3


def pelt(a, b, c, seed, belly=None, top=12):
    def mat(px):
        t = .55 * noise(px.p * (1.5, .5, 1.5), .9, seed) + .45 * cells(px, seed + 1, Q); rgb = ramp(t, a, b, c)
        if belly is not None: k = np.clip((px.p[:, 1] - top) / 5, 0, .85)[:, None] * (px.n[:, 1:2] > -.5); rgb = rgb * (1 - k) + np.array(belly, float) * k * (.85 + .25 * t[:, None])
        rgb[px.edge < Q] *= 1.1; return (rgb,)
    return mat


def starred(base, much=.03, seed=3011):
    """The night itself shows through."""
    def mat(px):
        rgb = base(px)[0].copy(); g = Z3(len(px.p)); q = np.floor(px.p / Q + 900).astype(np.int64); m = _hash(q[:, 0], q[:, 1], q[:, 2], seed) > 1 - much; rgb[m] = (130, 140, 180); g[m] = (150, 180, 225); return rgb, None, g
    return mat


def burn(mat):
    def out(px):
        r = (*mat(px), None, None)[:3]; rgb = np.asarray(r[0], float); L = rgb.mean(1) / 255 * 1.25; c = ramp(np.clip(L * .8 + .25 * noise(px.p, .5, 3021), 0, 1), (30, 25, 28), (92, 80, 78), (176, 164, 154)); g = Z3(len(px.p)) if r[2] is None else np.asarray(r[2], float).mean(1)[:, None] * np.array((1.35, .66, .20))
        k = np.abs(noise(px.p, .30, 3022) - .5) < .022; c[k] = (150, 70, 26); g[k] = (235, 116, 34); return c, r[1], np.clip(g, 0, 255)
    return out


def painted(m):
    m.build(); m.name += '_burnt'
    for b in m.boxes: b.mat = burn(b.mat)
    m.paint()


INDIGO = pelt((38, 38, 84), (64, 62, 124), (98, 94, 166), 3031, (176, 176, 214), 15); MILK = pelt((168, 168, 206), (206, 208, 232), (236, 238, 250), 3041); SOOT = pelt((20, 18, 40), (34, 30, 62), (52, 46, 88), 3051)
SHANK = pelt((70, 62, 104), (104, 94, 140), (140, 130, 176), 3055); SKYTAIL = starred(pelt((30, 30, 76), (52, 50, 116), (84, 76, 158), 3061), .035); SLATE = pelt((62, 76, 112), (96, 114, 156), (142, 162, 198), 3071); PLUME = pelt((44, 50, 96), (70, 80, 138), (106, 120, 180), 3081)
SKINNY = pelt((60, 92, 110), (92, 136, 146), (140, 186, 184), 3091, (196, 206, 200), 20); SLIME = pelt((96, 84, 138), (134, 120, 176), (182, 170, 214), 3101, (206, 198, 226), 21); HORN = pelt((96, 92, 130), (150, 146, 180), (206, 204, 226), 3111)


def eyes(base, at, c=(206, 226, 255)):
    def mat(px):
        rgb, g = base(px)[0].copy(), Z3(len(px.p))
        if px.face == 'north': dots(rgb, g, px, at, c)
        return rgb, None, g
    return mat


def leg(b, n, P, ws, mat, foot, size=(2.0, .9, 2.8)):
    """Bones from point to point: <n>0, <n>1 ..., then a foot flat on the ground."""
    p = b
    for i in range(len(P) - 1): p, L = aim(p, f'{n}{i}', P[i], P[i + 1], (0, 0, 1)); w = ws[i]; p.box(-w / 2, -.4, -w / 2 - .1 * i, w, L + .7, w + .2, mat)
    f, _ = aim(p, f'{n}f', P[-1], np.array(P[-1]) + (0, 0, -1), (0, 1, 0)); w, h, l = size; f.box(-w / 2, -l * .35, -h / 2, w, l, h, foot); return p


def level(n, at, name='head'):
    """A part at a place of the model that lies straight again, whatever its parent does."""
    M = np.linalg.inv(n.world[:3, :3]); return n.part(name, M @ (np.array(at, float) - n.world[:3, 3]), (math.degrees(math.atan2(M[2, 1], M[2, 2])), math.degrees(-math.asin(np.clip(M[2, 0], -1, 1))), math.degrees(math.atan2(M[1, 0], M[0, 0]))))


def fox():
    m = Model('dusk_fox', (128, 64)); b = m.root.part('body', (0, 14, 0)); b.box(-2.6, -2.9, -2.5, 5.2, 5.0, 8.5, INDIGO).box(-2.1, -3.3, -1.5, 4.2, 1, 7, INDIGO)
    c = b.part('chest', (0, -.3, -2.5)); c.box(-2.9, -3.2, -4.6, 5.8, 5.9, 5.4, INDIGO).box(-2.3, -1.8, -5.5, 4.6, 5.2, 2.2, MILK).box(-1.5, 2.2, -5.2, 3, 1.9, 1.8, MILK)
    n, L = aim(c, 'neck', (0, 12, -6), (0, 7.4, -8.6)); n.box(-2, -.6, -2, 4, L + 1, 4.2, INDIGO).box(-1.6, -.4, -2.5, 3.2, L, 1.4, MILK)
    h = level(level(n, (0, 6.4, -8.8)), (0, 6.4, -8.8), 'face')
    h.box(-3, -2.6, -3.2, 6, 5, 5, INDIGO).box(-1.3, .1, -6.9, 2.6, 2.1, 4, MILK).box(-1.0, -.6, -6.2, 2, 1, 3.2, INDIGO).box(-.6, -.5, -7.3, 1.2, 1, .8, SOOT).box(-.5, -2.9, -3.35, 1, 1.5, .4, moon).box(-2.2, .1, -4.6, 4.4, 2.2, 1.8, MILK)
    for s in (-1, 1): h.box(s * 2.0 - .8, -1.1, -3.4, 1.6, 1.1, .5, GOLDEYE).box(s * 1.8 - .25, -1.1, -3.55, .5, 1.1, .4, SOOT).box(s * 2.95 - .2, -1.1, -3.1, .4, 1.1, 1.0, GOLDEYE)
    for s, k in ((-1, 'r'), (1, 'l')):
        h.part(f'cheek_{k}', (s * 2.9, .6, -1.4), (0, s * 24, s * -18)).box(-.5, -1.2, -1, 1.2, 3.4, 2.6, MILK); e = h.part(f'ear_{k}', (s * 2.0, -2.2, .2), (-6, s * -14, s * 14)); e.box(-1.5, -4.4, -.6, 3, 4.8, 1.2, INDIGO).box(-1.0, -6.0, -.5, 2, 1.8, 1, SOOT).box(-.9, -3.8, -.8, 1.8, 3.8, .4, petalpink)
        leg(c, f'fore_{k}', [(s * 1.9, 14.5, -5.2), (s * 2.0, 19, -4.6), (s * 2.0, 23.1, -5.4)], (2.3, 1.5), INDIGO, SOOT, (2.0, 1.6, 2.9)); leg(b, f'hind_{k}', [(s * 2.0, 13.5, 4.4), (s * 2.5, 17.8, 2.9), (s * 2.3, 20.8, 6.4), (s * 2.3, 23.1, 5.4)], (3.0, 1.8, 1.4), INDIGO, SOOT, (2.0, 1.6, 2.9))
    P = [(0, 12.2, 5.6), (0, 12.4, 9.2), (0, 10.8, 13.2), (0, 7.6, 16.4), (0, 3.9, 18.0), (0, .6, 17.8)]; W = (2.3, 3.9, 5.2, 5.6, 4.4, 2.4); p = b
    for i in range(5): p, L = aim(p, f'tail{i}', P[i], P[i + 1], (1, 0, 0)); w = W[i + 0] if i < 4 else W[4]; p.box(-w / 2, -.5, -w / 2, w, L + 1, w, SKYTAIL if i < 4 else MILK)
    p.box(-1.2, 3.0, -1.2, 2.4, 1.9, 2.4, moon); painted(m)


def GOLDEYE(px): c = np.tile(np.array((246, 222, 130.)), (len(px.p), 1)); return c, None, c * .6


petalpink = pelt((120, 78, 130), (160, 110, 160), (196, 150, 190), 3121)


def heron():
    m = Model('dusk_heron', (128, 64)); b = m.root.part('body', (0, 10.5, 1)); t = b.part('trunk', (0, 0, 0), (-16, 0, 0)); t.box(-2.4, -2.6, -4.5, 4.8, 5, 9, SLATE).box(-1.9, -3.1, -3.5, 3.8, 1, 7, PLUME).box(-1.8, 1.8, -4.0, 3.6, 1.3, 6.5, MILK)
    q = b.part('rump', (0, 0, 4), (-30, 0, 0)); [q.part(f'tf{i}', (i - 1, -1 + .2 * i, 0), (0, 8 * (i - 1), 0)).box(-.9, 0, -.5, 1.8, .6, 6.5, (PLUME, SKYTAIL, PLUME)[i]) for i in range(3)]
    for s, k in ((-1, 'r'), (1, 'l')):
        w = b.part(f'wing_{k}', (s * 2.5, -2.4, -3), (-20, s * 3, 0)); w.box(-.4, -.4, -.5, .9, 4.6, 8.0, SLATE); [w.part(f'quill_{k}{i}', (s * .15, .4 + .9 * i, 3.2 + 1.0 * i), (-2 - 3 * i, 0, 0)).box(-.3, 0, 0, .6, 1.7, 7.4 - .9 * i, (SKYTAIL, PLUME)[i % 2]) for i in range(4)]
        leg(b, f'hind_{k}', [(s * 1.3, 12.4, 1.6), (s * 1.4, 17.6, 3.6), (s * 1.4, 23.5, 1.2)], (1.5, .7), SHANK, SHANK, (.7, .6, 3.4)); f = [p for p in m.parts if p.name == f'hind_{k}f'][0]; [f.part(f'toe_{k}{a}', (0, 0, 0), (0, 0, 38 * a)).box(-.3, 0, -.25, .6, 2.6, .5, SOOT) for a in (-1, 1)]
    P = [(0, 9.3, -3.2), (0, 6.0, -6.8), (0, 1.6, -6.9), (0, -2.6, -5.0), (0, -6.4, -5.0)]; p = b
    for i in range(4): p, L = aim(p, f'neck{i}', P[i], P[i + 1], (0, 0, 1)); w = (2.8, 2.2, 1.8, 1.6)[i]; p.box(-w / 2, -.5, -w / 2, w, L + .9, w, SLATE if i else MILK).box(-w / 2 + .3, -.3, -w / 2 - .2, w - .6, L + .5, .5, MILK)
    for i in range(4): a = b.part(f'plume{i}', (-.9 + .6 * i, -2.0, -5.6), (-8 - 4 * (i % 2), 0, 5 * (i - 1.5))); a.box(-.3, 0, -.15, .6, 5.5 - (i % 2), .3, MILK)
    h = level(p, (0, -7.2, -5.2))
    h.box(-1.3, -1.4, -2.0, 2.6, 2.6, 4, SLATE).box(-1.35, -1.5, -1.6, 2.7, .9, 3.4, SOOT).box(-.55, -.5, -6.2, 1.1, .9, 4.4, HORN).box(-.35, -.3, -9.0, .7, .6, 3.0, HORN).box(-.3, -.2, -9.6, .6, .5, .8, moon)
    for s in (-1, 1): h.box(s * 1.32 - .1, -.7, -1.3, .2, .9, .9, moon)
    for i in range(3): c = h.part(f'crest{i}', (.4 * (i - 1), -1.2, 1.6), (-24 - 9 * i, 9 * (i - 1), 0)); c.box(-.25, -.2, 0, .5, .4, 6.5 - 1.1 * i, SKYTAIL)
    painted(m)


def toad():
    m = Model('dusk_toad', (128, 64)); b = m.root.part('body', (0, 20.2, 1.5)); b.box(-4.6, -3.4, -4.8, 9.2, 6.0, 9.6, SKINNY).box(-3.9, -4.3, -3.6, 7.8, 1.4, 7.4, SKINNY).box(-3.6, -2.6, 4.2, 7.2, 4.4, 1.6, SKINNY)
    h = b.part('head', (0, -1.2, -4.2), (4, 0, 0)); h.box(-4.9, -2.6, -4.2, 9.8, 2.9, 5, SKINNY).box(-4.3, -3.2, -3.4, 8.6, 1, 4, SKINNY).box(-4.95, .25, -4.3, 9.9, .35, 5, SOOT); j = h.part('jaw', (0, .5, .4), (0, 0, 0)); j.box(-4.6, 0, -4.4, 9.2, 1.9, 4.8, MILK)
    t = h.part('throat', (0, 1.6, -2.4)); t.box(-2.5, -.6, -2.1, 5.0, 2.3, 3.8, glowskin).box(-1.8, -.3, -2.6, 3.6, 1.6, 4.8, glowskin).box(-1.8, -.3, -1.6, 3.6, 2.6, 2.8, glowskin)
    for s, k in ((-1, 'r'), (1, 'l')):
        e = h.part(f'eye_{k}', (s * 3.1, -2.8, -1.6), (0, s * -18, 0)); e.box(-1.5, -2.1, -1.5, 3, 2.6, 3, SKINNY).box(-1.1, -1.7, -1.75, 2.2, 1.8, .5, moon).box(-.35, -1.6, -1.95, .7, 1.6, .4, SOOT); e.part(f'lid_{k}', (0, -2.2, 0)).box(-1.6, 0, -2.1, 3.2, 2.5, 1.0, SKINNY)
        leg(b, f'fore_{k}', [(s * 4.0, 20.4, -2.2), (s * 5.4, 22.0, -2.6), (s * 5.2, 23.4, -4.0)], (2.0, 1.6), SKINNY, SKINNY, (2.8, .9, 3.0)); leg(b, f'hind_{k}', [(s * 3.8, 20.4, 4.4), (s * 6.6, 19.8, 1.4), (s * 6.4, 23.0, 5.0)], (3.2, 2.2), SKINNY, SKINNY, (3.2, .9, 6.2))
    for i in range(9): a, c = 2.4 * i, 1.1 + .36 * i; b.part(f'wart{i}', (c * math.sin(a), -4.2 + .05 * i, c * math.cos(a)), (0, 30 * i, 0)).box(-.6, -.7, -.6, 1.2 + .1 * (i % 3), 1.1, 1.2, moon if i % 3 == 0 else HORN)
    l = b.part('leaf', (.8, -4.6, 1.6), (-12, 30, 6)); l.box(-2.4, -.3, -2.4, 4.8, .4, 4.8, TEALSTEM).box(-.3, -2.0, -.3, .6, 1.8, .6, TEALSTEM).box(-.9, -3.0, -.9, 1.8, 1.4, 1.8, ROSE); painted(m)


def glowskin(px):
    t = .5 * noise(px.p, .4, 3131) + .5 * cells(px, 3132, Q); rgb = ramp(t, (70, 120, 170), (130, 200, 226), (220, 246, 255)); return rgb * .55, None, rgb * .5


def snail():
    m = Model('dusk_snail', (256, 128)); b = m.root.part('body', (0, 24, 0))
    for i in range(7): z = -11 + 3.9 * i; w = (6.4, 8.0, 9.0, 9.2, 8.2, 6.2, 3.6)[i]; t = (4.2, 4.6, 4.8, 4.4, 3.4, 2.4, 1.4)[i]; s = b.part(f'seg{i}', (0, 0, z)); s.box(-w / 2, -t, -2.3, w, t, 4.6, SLIME).box(-w / 2 - .9, -1.0, -2.3, w + 1.8, .9, 4.6, MILK)
    n, L = aim(b, 'neck', (0, 21.0, -11), (0, 14.6, -16.5)); n.box(-2.9, -1.5, -2.6, 5.8, L + 2, 5.2, SLIME).box(-2.2, -1, -3.0, 4.4, L + 1, 1, MILK)
    h = level(n, (0, 13.4, -17.0)); h.box(-3.1, -2.4, -3.4, 6.2, 4.6, 5.4, SLIME).box(-2.4, .6, -4.1, 4.8, 1.9, 2, MILK).box(-1.1, 1.2, -4.25, 2.2, .35, .3, SOOT)
    for s, k in ((-1, 'r'), (1, 'l')):
        e = h.part(f'stalk_{k}', (s * 1.9, -2.0, -1.4), (14, 0, s * 15)); e.box(-.7, -4.2, -.7, 1.4, 4.6, 1.4, SLIME); e = e.part(f'stalk2_{k}', (0, -4.0, 0), (-10, 0, s * -8)); e.box(-.5, -3.6, -.5, 1.0, 3.9, 1.0, SLIME).box(-1.1, -5.4, -1.1, 2.2, 2.2, 2.2, moon).box(-.45, -4.8, -1.3, .9, 1.0, .4, SOOT)
        f = h.part(f'feel_{k}', (s * 1.7, 1.2, -3.4), (64, s * -14, 0)); f.box(-.35, -2.6, -.35, .7, 2.8, .7, SLIME).box(-.5, -3.1, -.5, 1, .9, 1, moon)
    S = b.part('shell', (0, -12.6, 3.4), (-10, 0, 0))                          # coils on their side, the small ones stand out on both flanks
    for i, (R, w, y, z) in enumerate(((10.2, 9.6, 0, 0), (7.6, 12.4, .8, -.6), (5.1, 14.6, 1.2, -1.4), (2.7, 16.2, 1.1, -1.0))):
        for j in range(4): S.part(f'coil{i}_{j}', (0, y, z), (45 * j, 0, 0)).box(-w / 2 + .02 * j, -R, -R * .414, w - .04 * j, 2 * R, R * .828, (spiralrow, HORN, spiralrow, moon)[i])
    for i in range(8): a = math.radians(-20 + 32 * i); S.part(f'rib{i}', (0, -10.1 * math.cos(a), -10.1 * math.sin(a)), (math.degrees(a), 0, 0)).box(-4.4, -.7, -.7, 8.8, 1.3, 1.4, PLUM)
    g = S.part('garden', (0, -10.0, 1.0), (8, 0, 0)); g.box(-4.9, -1.0, -5.6, 9.8, 1.8, 11, TEAL).box(-4.2, -1.8, -4.4, 8.4, 1.2, 8.6, TEAL).box(-5.4, -.6, -3, 10.8, 2.6, 6, TEAL)
    t = g.part('tree', (1.4, -1.6, 2.0), (-4, 20, 5)); t.box(-.7, -7, -.7, 1.4, 7.2, 1.4, BARE); c = t.part('crown', (0, -7, 0)); c.box(-3.2, -3.4, -3.0, 6.4, 3.8, 6, NIGHT).box(-2.2, -5.4, -2.0, 4.4, 2.6, 4.2, DUSK).box(-4.0, -2.4, -1.4, 2.4, 2.2, 3, DUSK).box(2.2, -2.2, -2.2, 2.2, 2.4, 3.2, NIGHT); pod(c, 'hang0', (-3.0, .2, -1.2), .62, 1.2)
    fungus(g, 'fg0', -2.6, 1.7, -2.6, .75, 8); fungus(g, 'fg1', 2.4, 1.7, -3.4, .5, -10, 3); [g.part(f'blade{i}', (3.9 * math.sin(2.1 * i), -1.4, 4.3 * math.cos(1.7 * i)), (10 * math.sin(i), 50 * i, 12 * math.cos(i))).box(-.9, -2.6 - .8 * (i % 3), -.15, 1.8, 2.8 + .8 * (i % 3), .3, (TEAL, TEALSTEM)[i % 2]) for i in range(9)]; [g.part(f'bud{i}', (3.6 * math.sin(1.2 + 2.3 * i), -1.7, 3.4 * math.cos(1.2 + 2.3 * i)), (0, 40 * i, 8)).box(-.15, -1.8, -.15, .3, 2, .3, TEALSTEM).box(-.7, -2.8, -.7, 1.4, 1.3, 1.4, (ROSE, VIOLET)[i % 2]) for i in range(5)]
    for i in range(6): S.part(f'drape{i}', ((-5.2, 5.2)[i % 2], -8.6, -3 + 3 * (i // 2)), (0, 0, (3, -3)[i % 2])).box(-.3, 0, -1.2, .6, 3.5 + 2.5 * rnd(i, 7), 2.3, TEAL)
    painted(m)


def spiralrow(px):
    """The coil: bands that follow the growth, worn to mother-of-pearl."""
    t = .5 * cells(px, 3141, Q) + .5 * noise(px.p, .35, 3142); rgb = ramp(t, (84, 66, 124), (124, 98, 164), (172, 146, 200)); k = np.floor(px.u * 1.0).astype(int) % 4 == 0; rgb[k] = rgb[k] * .5 + np.array((210, 206, 236)) * .5; rgb[px.edge < Q] *= 1.12; return (rgb,)


def puff():
    m = Model('dusk_puff', (64, 32)); b = m.root.part('body', (0, 20.6, 0)); b.box(-2.4, -2.4, -2.4, 4.8, 4.8, 4.8, SKYTAIL).box(-1.7, -3.1, -1.7, 3.4, 6.1, 3.4, PLUME).box(-3.0, -1.7, -1.7, 6.0, 3.5, 3.4, SKYTAIL).box(-1.7, -1.7, -2.9, 3.4, 3.4, 5.8, PLUME).box(-1.6, -.3, -3.1, 3.2, 2.5, 1, MILK).box(-1.2, .8, -2.7, 2.4, 2.0, 1, MILK)
    for s in (-1, 1): b.box(s * 1.5 - .7, -1.7, -3.05, 1.4, 1.4, .5, moon).box(s * 1.35 - .3, -1.5, -3.2, .6, .9, .4, SOOT)
    b.box(-.5, -.7, -3.7, 1, .8, 1.1, HORN); t = b.part('tuft', (0, -3.0, 0), (-18, 0, 0)); [t.part(f'tu{i}', (.7 * (i - 1), 0, 0), (0, 0, 20 * (i - 1))).box(-.3, -2.2 - .6 * (i == 1), -.25, .6, 2.6, .5, (PLUME, moon, PLUME)[i]) for i in range(3)]; b.part('tailf', (0, .2, 2.4), (28, 0, 0)).box(-1.1, -.3, 0, 2.2, .6, 2.6, PLUME)
    for s, k in ((-1, 'r'), (1, 'l')): b.part(f'wing_{k}', (s * 2.9, -1.2, -.6), (0, 0, s * -6)).box(-.35, 0, -1.2, .7, 2.9, 3.6, PLUME).box(-.3, 1.4, 1.6, .6, 1.3, 2.0, SKYTAIL); g = b.part(f'hind_{k}', (s * 1.1, 2.3, .2)); g.box(-.25, -.4, -.25, .5, 1.5, .5, HORN).box(-.6, .8, -1.5, 1.2, .3, 2.2, HORN)
    painted(m)


if __name__ == '__main__':
    for n in sys.argv[1:] or ('snail', 'heron', 'toad', 'fox', 'puff'): globals()[n]()
