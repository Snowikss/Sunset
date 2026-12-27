#!/usr/bin/env python3
"""Where every skill of the Rays tree stands on the screen: writes client/RaysMap.java and, with a file name, a sketch of it.

The angles in game/Rays.java decide only what a skill hangs on (they must not change: worlds are saved with them). On the screen the
skills are pushed apart here until none touches another, no thread runs under a foreign skill and as few threads as possible cross.
Units: the whole tree is 2 * W by 2 * H, a plain skill is 2 * R wide. Run it again after a new skill was added to Rays.java.
"""
import math, os, sys
import numpy as np

W, H, R = 142, 100, 7.6
SIZE = {'crown': 1.5, 'key': 1.4, 'seam': 1.3, 'notable': 1.12, 'plain': 1}     # the same as RaysScreen.size
BRANCH = {'l': -135, 's': -45, 'k': 45, 'b': 135}
RINGS = [1, 2, 3, 4, 4, 3, 1]
SPECIAL = {'l': 'l1 l2 lb lkey l3 l4 l7', 's': 's1 s2 sd skey s3 s4 s7', 'k': 'k1 k2 kb kkey k3 k4 k7', 'b': 'b1 bh bg bkey bl bt b7'}
FOLK = {'k': [('kf1', 2, 0, 'k1'), ('kf2', 3, -12, 'kf1'), ('kf3', 3, 12, 'kf1'), ('kf4', 4, 0, 'kf2')],
        's': [('sf1', 2, 0, 's1'), ('sf2', 3, -12, 'sf1'), ('sf3', 3, 12, 'sf1')],
        'b': [('b2', 2, 0, 'b1'), ('b3', 3, -12, 'b2'), ('b5', 3, 12, 'b2'), ('b4', 4, 0, 'b3')]}
SEAM = {'l': ['ls2', 'ls3'], 's': ['sk2', 'sk3'], 'k': ['kb2', 'kb3'], 'b': ['bl2', 'bl3']}


def tree():
    """id: (branch, second, ring, angle, kind, parents), as Rays.build and Rays.parents make it."""
    out = {}
    for b, a0 in BRANCH.items():
        for r, n in enumerate(RINGS, 1):
            step = min(30.0, 72.0 / r)
            for j in range(n):
                sp = j == n // 2
                kind = 'plain' if not sp else 'crown' if r == 7 else 'key' if r == 4 else 'notable' if r > 1 else 'plain'
                out[SPECIAL[b].split()[r - 1] if sp else f'{b}m{r}{j}'] = [b, None, r, a0 + (j - (n - 1) / 2.0) * step, kind, []]
    plain = dict(out)

    def closest(b, r, a):
        best = None
        for k, v in plain.items():
            if v[0] == b and v[2] == r:
                d = abs(v[3] - a) % 360
                d = min(d, 360 - d)
                if best is None or d < best[0]: best = (d, k)
        return best[1]
    for k, v in plain.items():
        if v[2] > 1: v[5] = [closest(v[0], v[2] - 1, v[3])]
    names = list(BRANCH)
    for i, a in enumerate(names):
        b = names[(i + 1) % 4]
        for r in range(2, 6):
            ang = BRANCH[a] + 45
            out[SEAM[a][r - 2] if r < 4 else f'{a}{b}{r}'] = [a, b, r, ang, 'seam', [closest(a, r - 1, ang), closest(b, r - 1, ang)]]
    for b, l in FOLK.items():
        for k, r, da, p in l: out[k] = [b, None, r, BRANCH[b] + da, 'plain', [p]]
    return out


T = tree()
IDS = list(T)
N = len(IDS)
AT = {k: i for i, k in enumerate(IDS)}
RAD = np.array([SIZE[T[k][4]] * R for k in IDS])
EDGE = np.array([(AT[p], AT[k]) for k in IDS for p in T[k][5]])
SEAMS = np.array([T[k][4] == 'seam' for k in IDS])
UP = np.array([abs(math.sin(math.radians(T[k][3]))) > .9 for k in IDS])
SX = np.array([math.copysign(1, math.cos(math.radians(BRANCH[T[k][0]]))) for k in IDS])
SY = np.array([math.copysign(1, math.sin(math.radians(BRANCH[T[k][0]]))) for k in IDS])


def start(rng):
    p = np.zeros((N, 2))
    rows = {}
    for k in IDS:
        if T[k][4] != 'seam': rows.setdefault((T[k][0], T[k][2]), []).append(k)
    for (b, r), l in rows.items():
        l.sort(key=lambda k: (T[k][3], k))
        for i, k in enumerate(l):
            a = BRANCH[b] + ((i + .5) / len(l) - .5) * 72
            q = r / 7
            c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
            e = (abs(c) ** 3 + abs(s) ** 3) ** (-1 / 3)             # rings between a circle and the frame of the screen
            p[AT[k]] = c * e * W * q, s * e * H * q
    for k in IDS:
        if T[k][4] == 'seam':
            i, r = AT[k], T[k][2]
            up = UP[i]
            sgn = math.copysign(1, math.sin(math.radians(T[k][3]))) if up else math.copysign(1, math.cos(math.radians(T[k][3])))
            p[i] = (0, sgn * H * (r - .4) / 5) if up else (sgn * W * (r - .4) / 5, 0)
    return p + rng.normal(0, 1.5, p.shape)


GAP, CLEAR = 4.0, 2.5


def solve(seed, steps=2600):
    rng = np.random.default_rng(seed)
    p = start(rng)
    home = p.copy()
    I, J = np.triu_indices(N, 1)
    need = RAD[I] + RAD[J] + GAP
    ea, eb = EDGE.T
    # every thread against every foreign skill
    E, K = np.meshgrid(np.arange(len(EDGE)), np.arange(N), indexing='ij')
    ok = (ea[E] != K) & (eb[E] != K)
    E, K = E[ok], K[ok]
    for s in range(steps):
        f = np.zeros_like(p)
        hot = 1 - s / steps
        d = p[I] - p[J]
        l = np.hypot(*d.T) + 1e-6
        push = np.clip(need - l, 0, None)[:, None] * d / l[:, None] * .5
        np.add.at(f, I, push); np.add.at(f, J, -push)
        # the Core in the middle
        l = np.hypot(*p.T) + 1e-6
        f += np.clip(RAD + 13 - l, 0, None)[:, None] * p / l[:, None]
        a, b = p[ea[E]], p[eb[E]]
        ab = b - a
        t = np.clip(((p[K] - a) * ab).sum(1) / ((ab ** 2).sum(1) + 1e-6), 0, 1)
        q = p[K] - (a + ab * t[:, None])
        l = np.hypot(*q.T) + 1e-6
        m = np.clip(RAD[K] + CLEAR - l, 0, None)[:, None] * q / l[:, None] * .35
        np.add.at(f, K, m); np.add.at(f, ea[E], -m * (1 - t[:, None])); np.add.at(f, eb[E], -m * t[:, None])
        # threads pull a little, the shape of the start pulls a little
        d = p[eb] - p[ea]
        l = np.hypot(*d.T) + 1e-6
        pull = np.clip(l - 26, 0, None)[:, None] * d / l[:, None] * .03
        np.add.at(f, ea, pull); np.add.at(f, eb, -pull)
        f += (home - p) * .012 * hot
        p += f * .8 + rng.normal(0, .5 * hot ** 2, p.shape)
        # half a turn leaves the seams where they are: they stand on the two axes
        p[SEAMS & UP, 0] = 0; p[SEAMS & ~UP, 1] = 0
        own = ~SEAMS
        p[own, 0] = SX[own] * np.maximum(SX[own] * p[own, 0], RAD[own] + 1)
        p[own, 1] = SY[own] * np.maximum(SY[own] * p[own, 1], RAD[own] + 1)
        p[:, 0] = np.clip(p[:, 0], -W + RAD, W - RAD); p[:, 1] = np.clip(p[:, 1], -H + RAD, H - RAD)
    return p


def judge(p):
    I, J = np.triu_indices(N, 1)
    gap = (np.hypot(*(p[I] - p[J]).T) - RAD[I] - RAD[J]).min()
    under = 0; cross = 0
    for a, b in EDGE:
        ab = p[b] - p[a]
        for k in range(N):
            if k in (a, b): continue
            t = np.clip((p[k] - p[a]) @ ab / (ab @ ab), 0, 1)
            under += np.hypot(*(p[k] - p[a] - ab * t)) < RAD[k]
    o = lambda a, b, c: np.sign((b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]))
    for i in range(len(EDGE)):
        for j in range(i):
            a, b = EDGE[i]; c, d = EDGE[j]
            if len({a, b, c, d}) < 4: continue
            A, B, C, D = p[a], p[b], p[c], p[d]
            cross += o(A, B, C) != o(A, B, D) and o(C, D, A) != o(C, D, B)
    long = np.hypot(*(p[EDGE[:, 0]] - p[EDGE[:, 1]]).T).max()
    return gap, under, cross, long


def write(p):
    here = os.path.dirname(os.path.abspath(__file__))
    out = os.path.join(here, '../../mod/src/main/java/com/snowikss/fadedworld/client/RaysMap.java')
    rows = [', '.join(f'"{k}", {p[AT[k]][0]:.1f}F, {p[AT[k]][1]:.1f}F' for k in IDS[i:i + 5]) for i in range(0, N, 5)]
    rows = ',\n            '.join(rows)
    open(out, 'w').write(f'''package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Rays;

import java.util.HashMap;
import java.util.Map;

/** Where the skills of the Rays tree stand on the screen. Made by tools/gui/rays_layout.py, which keeps them from touching; do not edit. */
final class RaysMap {{
    /** Half the size of the whole tree and of a plain skill, in the units of the table. */
    static final float W = {W}, H = {H}, R = {R}F;

    private static final Object[] TABLE = {{
            {rows}
    }};
    private static final Map<String, float[]> AT = new HashMap<>();

    static {{
        for (int i = 0; i < TABLE.length; i += 3) AT.put((String) TABLE[i], new float[]{{(Float) TABLE[i + 1], (Float) TABLE[i + 2]}});
    }}

    static float[] at(Rays.Node n) {{
        float[] p = AT.get(n.id());
        if (p != null) return p;
        // A new skill nobody has found a place for yet: on its ring, by its angle.
        double a = Math.toRadians(n.angle());
        return new float[]{{(float) Math.cos(a) * W * n.ring() / Rays.RINGS, (float) Math.sin(a) * H * n.ring() / Rays.RINGS}};
    }}

    private RaysMap() {{}}
}}
''')


def sketch(p, name, z=4):
    from PIL import Image, ImageDraw
    im = Image.new('RGB', (int(2 * W * z), int(2 * H * z)), (10, 8, 16))
    d = ImageDraw.Draw(im)
    col = {'l': (232, 176, 74), 's': (154, 107, 216), 'k': (95, 200, 216), 'b': (114, 212, 106)}
    q = (p + [W, H]) * z
    for a, b in EDGE: d.line([*q[a], *q[b]], (110, 110, 120), 3)
    for i, k in enumerate(IDS):
        x, y = q[i]; r = RAD[i] * z
        if T[k][4] == 'seam': d.polygon([(x, y - r), (x + r, y), (x, y + r), (x - r, y)], (60, 60, 60), (220, 220, 220))
        else: d.ellipse([x - r, y - r, x + r, y + r], tuple(c // 3 for c in col[T[k][0]]), col[T[k][0]])
        d.text((x - 8, y - 5), k, (255, 255, 255))
    d.ellipse([W * z - 40, H * z - 40, W * z + 40, H * z + 40], (255, 220, 150))
    im.save(name)


if __name__ == '__main__':
    best = None
    for seed in range(4):
        p = solve(seed)
        gap, under, cross, long = judge(p)
        score = (max(0, 2 - gap) * 20 + under * 10 + cross * 6 + long * .1)
        print(f'{seed}: gap {gap:.1f}, threads under skills {under}, crossings {cross}, longest thread {long:.0f}, score {score:.1f}')
        if best is None or score < best[0]: best = (score, p)
    write(best[1])
    if len(sys.argv) > 1: sketch(best[1], sys.argv[1])
