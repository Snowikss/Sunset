"""The glaive of Light and the blade of Darkness, the plain and the special ones: block models for the hand, icons are
made from the same models.

Run: python3 tools/models/shard_weapons.py, then tools/preview/run.sh <folder> shard_icons and
python3 tools/models/shard_weapons.py icons <folder>.

A weapon stands upright: the grip below, the edge looks to +x. A blade is a path of short straight pieces, because a
piece of a block model may only be turned by steps of 22.5 degrees."""
import json, math, os, sys
import numpy as np
from PIL import Image
from lanterns import RES, box, mix, rgba, write, shrink

C = 8


def save(a, name, frames=0, time=3):
    path = os.path.join(RES, 'textures', 'block', 'shard_' + name + '.png')
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA').save(path)
    if frames:
        with open(path + '.mcmeta', 'w') as f: json.dump({'animation': {'frametime': time, 'interpolate': True}}, f)


# ---- textures ----------------------------------------------------------------------------------------------------
def edge(name, stops, seed, nicks):
    """Ground steel: u runs from the back of the blade to its edge."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:32, 0:32]
    t = (x / 31) ** 1.6 * .78 + .12 + r.normal(0, .035, (32, 1)) + r.normal(0, .025, (32, 32))
    t[(x == 13) | (x == 14)] -= .13                                                         # where the grinding begins
    t[(x > 28) & (r.random((32, 32)) < nicks)] -= .4
    save(rgba(mix(stops, t)), name)


def grip(name, stops, seed):
    """A handle wound with cord, crosswise."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:32, 0:32]
    k = (y + x * .5) % 4
    t = .34 + (k < 2) * .30 - (k >= 3) * .26 + r.normal(0, .05, (32, 32))
    save(rgba(mix(stops, t)), name)


def wood(name, stops, seed):
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:32, 0:32]
    t = .45 + r.normal(0, .13, (1, 32)) + .10 * np.sin(y * .5 + r.random((1, 32)) * 6) + r.normal(0, .04, (32, 32))
    t[:, 0] += .2
    save(rgba(mix(stops, t)), name)


def wing():
    """The scorched wing: pale, veined, rusty bands, an eye; the edge has burnt away and glows. 40x60 on a 64x64 sheet."""
    a = np.zeros((64, 64, 4))
    y, x = np.mgrid[0:64, 0:64] + .5
    # the root is at the lower right corner, the wing opens up and to the left
    dx, dy = 40 - x, 56 - y
    ang, d = np.degrees(np.arctan2(dy, dx)), np.hypot(dx, dy)
    r = np.random.default_rng(3)
    bites = np.interp(ang, np.linspace(0, 90, 14), r.random(14)) * 7
    reach = np.interp(ang, [-6, 6, 22, 42, 60, 74, 84, 90], [10, 24, 33, 41, 50, 53, 44, 26]) - bites
    on = (ang > -6) & (ang < 90) & (d < reach)
    k = d / np.maximum(reach, 1)
    col = mix([(146, 132, 116), (200, 189, 170), (232, 224, 208)], .25 + k * .55 + r.normal(0, .035, (64, 64)))
    for at, wide in ((.52, .035), (.78, .025)):
        col[np.abs(k - at - .03 * np.sin(ang * .22)) < wide] = (150, 88, 52)
    vein = (np.abs((ang + 6) % 16 - 8) * d / 57 < .5) & (d > 7)
    col[vein] = col[vein] * .7
    e = np.hypot(x - 23, y - 25)
    for rad, c in ((6.0, (96, 54, 36)), (4.8, (226, 182, 110)), (3.4, (50, 26, 26)), (1.4, (255, 230, 170))): col[e < rad] = c
    burn = reach - d
    col[burn < 4.5] = col[burn < 4.5] * .42
    col[burn < 1.2] = (240, 118, 38)
    a[..., :3] = col; a[..., 3] = on * 255
    save(a, 'wing')


def rust():
    r = np.random.default_rng(8)
    y, x = np.mgrid[0:32, 0:32]
    t = .5 - y * .012 + r.normal(0, .08, (32, 32)); t[0] += .3; t[:, 0] += .15
    c = mix([(16, 14, 17), (40, 36, 40), (68, 62, 66), (112, 104, 106)], t)
    blot = r.random((8, 8)).repeat(4, 0).repeat(4, 1) + r.normal(0, .14, (32, 32)) > .68
    c[blot] = c[blot] * .5 + np.array((112, 54, 28)) * .55
    save(rgba(c), 'rust')


def shimmer(name, stops, n=8):
    """Light that runs along an edge, n frames of 16x16."""
    out = []
    for f in range(n):
        y, x = np.mgrid[0:16, 0:16] / 16
        w = .5 + .5 * np.sin((y * 2 + f / n) * 2 * math.pi) * np.cos(x * 5)
        out.append(mix(stops, .25 + .75 * w))
    save(rgba(np.concatenate(out)), name, n, 3)


def textures():
    edge('dawn_edge', [(74, 46, 26), (150, 104, 54), (206, 170, 112), (240, 222, 178), (255, 252, 232)], 1, .10)
    edge('dusk_edge', [(12, 9, 18), (34, 27, 48), (62, 48, 90), (122, 70, 184), (222, 156, 255)], 2, .16)
    grip('grip_ash', [(34, 27, 26), (82, 70, 62), (136, 120, 104), (176, 160, 140)], 3)
    grip('grip_hide', [(7, 5, 11), (24, 18, 34), (50, 38, 68), (82, 64, 108)], 4)
    wood('wood', [(22, 16, 15), (48, 35, 29), (78, 58, 45), (116, 90, 68)], 5)
    wing(); rust()
    shimmer('dawn_light', [(214, 96, 26), (255, 176, 66), (255, 236, 170)])
    grip('grip_sky', [(14, 24, 40), (34, 60, 92), (66, 108, 146), (120, 176, 204)], 6)
    edge('sky_edge', [(24, 52, 84), (52, 104, 150), (96, 168, 208), (176, 228, 246), (240, 253, 255)], 7, .06)
    shimmer('sky_light', [(54, 150, 214), (132, 216, 248), (240, 252, 255)])
    shimmer('dusk_light', [(70, 22, 120), (150, 66, 226), (232, 176, 255)])


# ---- shapes ------------------------------------------------------------------------------------------------------
def rod(r, y0, y1, tex):
    """Eight sides: two boxes, one turned."""
    k = r * .8
    return [box([C - r, y0, C - k], [C + r, y1, C + k], tex), box([C - k, y0, C - k], [C + k, y1, C + k], tex, ('y', 45, [C, C, C]))]


def piece(x, y, ang, along, x0, x1, thick, tex, whole=False, lit=0, z=0, faces='north south east west up down'):
    """A bar that starts at (x, y) and runs `along` in the direction `ang` (0 is up, positive leans to +x). x0..x1 is its
    width across, x1 on the side of the edge."""
    turn = round(ang / 90)
    rest = ang - turn * 90                                     # what is left is within 45 degrees and may be turned
    pts = [(x0, 0), (x1, along)]
    def rot(px, py):
        for _ in range(turn % 4): px, py = py, -px             # a quarter clockwise
        return px, py
    (ax, ay), (bx, by) = (rot(*p) for p in pts)
    lo, hi = [x + min(ax, bx), y + min(ay, by), C - thick / 2 + z], [x + max(ax, bx), y + max(ay, by), C + thick / 2 + z]
    e = box(lo, hi, tex, ('z', -rest, [x, y, C]) if rest else None, faces, lit)
    if whole:
        for n in ('north', 'south'):
            if n not in e['faces']: continue
            # keep "u runs to the edge" on both sides and in every quarter
            uv = [0, 0, 16, min(16, along * 1.0)]
            f = e['faces'][n]
            f['uv'] = [uv[2], 0, 0, uv[3]] if n == 'north' else uv
            if turn % 4: f['rotation'] = {1: 90, 2: 180, 3: 270}[turn % 4] if n == 'south' else {1: 270, 2: 180, 3: 90}[turn % 4]
        for n, c in (('east', 15), ('west', 0)):
            if n in e['faces'] and turn % 4 == 0: e['faces'][n]['uv'] = [c, 0, c + 1, min(16, along)]
    return e


def walk(x, y, steps):
    """Yields (x, y, angle, length, value) for a path of (angle, length, value)."""
    for a, n, v in steps:
        yield x, y, a, n, v
        x += math.sin(math.radians(a)) * n
        y += math.cos(math.radians(a)) * n


def bevel(x, y, a, n, front, thick, over, under):
    """The ground part of a blade; it is longer than its piece where the blade bows, so that no gap opens at the edge."""
    more = front * math.tan(math.radians(11.25))
    s, e = more if under else 0, more if over else .3
    return piece(x - math.sin(math.radians(a)) * s, y - math.cos(math.radians(a)) * s, a, n + s + e, -.1, front, thick, 'edge', True)


def ring(cx, cy, r, w, tex, thick, skip=()):
    o = []
    side = 2 * r * math.tan(math.pi / 8) + .1
    for i in range(8):
        if i in skip: continue
        a = i * 45
        s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
        # the middle of this side, then half a side back along it
        mx, my = cx + s * r, cy + c * r
        o.append(piece(mx - c * side / 2, my + s * side / 2, a + 90, side, 0, w, thick, tex))
    return o


# ---- the glaive --------------------------------------------------------------------------------------------------
def shaft():
    o = rod(.5, -15, 17.4, 'wood') + rod(.62, -5.5, 4.5, 'wrap') + rod(.8, -6.2, -5.5, 'brass') + rod(.8, 4.5, 5.2, 'brass')
    o += rod(.72, 10.4, 11.0, 'dark') + rod(.72, -11.2, -10.6, 'dark')
    # the foot: a small bronze pine cone with a spike
    o += rod(.95, -13.4, -12.2, 'dark') + rod(1.15, -14.4, -13.4, 'brass') + rod(.7, -15.2, -14.4, 'dark') + rod(.3, -16, -15.2, 'brass')
    # the socket that holds the sun
    o += rod(.85, 13.6, 14.4, 'brass') + rod(.95, 14.4, 16.2, 'dark') + rod(1.25, 16.2, 17.0, 'brass')
    return o


def sun(cy=20.2, lit=15):
    """An ember in a ring, the heart of the glaive."""
    o = ring(C, cy, 2.5, .8, 'brass', 1.3) + ring(C, cy, 2.35, .5, 'dark', 1.7)
    o.append(box([C - 1.15, cy - 1.15, C - .8], [C + 1.15, cy + 1.15, C + .8], 'heart', ('z', 45, [C, cy, C]), lit=lit, whole=True))
    o.append(box([C - 1.05, cy - 1.05, C - .95], [C + 1.05, cy + 1.05, C + .95], 'heart', lit=lit, whole=True))
    o.append(box([C - 2.4, cy - 2.2, C], [C + 2.4, cy + 3.6, C], 'aura', faces='north south', lit=lit, whole=True))
    return o


def glaive_blade():
    """Half a sun: a crescent that starts under the ring, bows outward and ends in a point far above."""
    o = []
    steps = [(67.5, 2.6, (.9, 1.6)), (45, 2.6, (1.0, 2.4)), (22.5, 3.0, (1.1, 3.0)), (0, 2.4, (1.1, 3.2)), (-22.5, 3.0, (1.0, 2.9)), (-45, 1.7, (.8, 2.2)), (-22.5, 2.0, (.6, 1.6)), (0, 1.3, (.3, .9))]
    for i, (x, y, a, n, (back, front)) in enumerate(walk(C + 1.0, 16.2, steps)):
        o.append(piece(x, y, a, n + .35, -back, .25, .9, 'dark'))
        o.append(bevel(x, y, a, n, front, .34 + i % 2 * .05, i < 5, i > 0 and i < 6))
        o.append(piece(x, y, a, n + .2, -.05, .35, 1.02, 'brass'))
    return o


def rays():
    """The back of the sun: three spikes, one broken short."""
    o = []
    for a, n in ((-45, 3.0), (-90, 4.2), (-135, 1.6)):
        s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
        x, y = C + s * 3.0, 20.2 + c * 3.0
        o += [piece(x, y, a, n * .55, -.6, .6, .8, 'brass'), piece(x + s * n * .5, y + c * n * .5, a, n * .5, -.32, .32, .5, 'dark')]
    return o


def dawn_glaive():
    o = shaft() + sun() + glaive_blade() + rays()
    # strips of ash cloth tied under the head
    o += [piece(C - .7, 14.0, 180 + 22.5, 5.2, -.5, .5, .12, 'wrap'), piece(C - .5, 14.0, 180 - 22.5, 3.6, -.4, .4, .12, 'wrap', z=.5)]
    return o


def moth_glaive():
    """The special one: where the rays were, the scorched wing stands, a smaller one behind it."""
    o = shaft() + sun() + glaive_blade()
    for z, x0, y0, w, h, turn in ((-.35, -5.4, 15.6, 13.4, 16.4, None), (.45, -1.6, 13.4, 9.6, 11.6, 22.5)):
        e = box([x0, y0, C + z], [x0 + w, y0 + h, C + z], 'wing', ('z', turn, [C, 17, C]) if turn else None, 'north south')
        u = 40 / 64 * 16
        e['faces']['south']['uv'] = [0, 0, round(u, 3), 15]
        e['faces']['north']['uv'] = [round(u, 3), 0, 0, 15]
        o.append(e)
    # its ribs are wired to the ring with brass
    for a, n in ((-22.5, 8.6), (-45, 6.4), (-67.5, 4.4)):
        s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
        o.append(piece(C + s * 2.8, 20.2 + c * 2.8 - 1.2, a, n, -.18, .18, .5, 'dark'))
    o += [piece(C - 3.2, 18.6, -90, 1.6, -.5, .5, 1.1, 'brass')]
    return o


# ---- the blade ---------------------------------------------------------------------------------------------------
def hilt():
    o = rod(.55, -6.0, 1.2, 'wrap') + rod(.75, -.2, .5, 'dark')
    o += rod(.8, -7.0, -6.0, 'iron') + rod(.45, -7.8, -7.0, 'dark')
    o += [piece(C, -7.4, 180 + 22.5, 1.9, -.3, .3, .5, 'iron')]                       # a hooked thorn below
    return o


def guard(eye=True):
    """Claws that hold a living eye."""
    o = rod(1.15, 1.2, 2.0, 'iron')
    for s in (-1, 1):
        n = 1 if s > 0 else .82
        for x, y, a, l, w in walk(C + s * .8, 1.9, [(s * 67.5, 2.6 * n, .55), (s * 22.5, 1.7 * n, .42), (s * -22.5, 1.5 * n, .26)]):
            o.append(piece(x, y, a, l + .25, -w, w, .9 if w > .3 else .5, 'iron' if w > .3 else 'dark'))
        o.append(piece(C + s * 2.4, 2.4, s * 112.5, 1.5, -.25, .25, .5, 'dark'))
    if eye:
        o.append(box([C - 1.25, 2.1, C - 1.0], [C + 1.25, 4.6, C + 1.0], 'heart', lit=11, whole=True))
        for z in (-1.05, 1.05):
            for s in (-1, 1): o.append(piece(C + s * 1.5, 1.9, s * -22.5, 2.2, -.22, .22, .3, 'iron', z=z))
    return o


def crooked(steps, x=C, y=4.4, thick=.8):
    o = []
    for i, (px, py, a, n, (back, front)) in enumerate(walk(x, y, steps)):
        o.append(piece(px, py, a, n + .3, -back, .3, thick, 'dark'))
        o.append(bevel(px, py, a, n, front, .30 + i % 2 * .05, i + 1 < len(steps) and steps[i + 1][0] < a, i > 0 and steps[i - 1][0] > a))
        o.append(piece(px, py, a, n + .15, -back - .12, -back + .3, thick + .16, 'iron'))
    return o


def splinters(at):
    o = []
    for x, y, a, n, w in at:
        o += [piece(x, y, a, n, -w, w * .8, .4, 'edge', True), piece(x, y, a, n * .8, w * .55, w * .95, .44, 'light', lit=12)]
    return o


def dark_blade():
    """A long hooked blade that has cracked: the tip hangs in the air in pieces and still cuts."""
    steps = [(0, 4.0, (1.1, 1.5)), (22.5, 4.2, (1.1, 1.9)), (0, 4.4, (1.0, 2.0)), (-22.5, 3.6, (.8, 1.8))]
    o = hilt() + guard() + crooked(steps)
    o += [piece(C + .4, 9.2, -45, 2.0, -.35, .35, .5, 'iron'), piece(C + 1.0, 14.0, -45, 1.6, -.3, .3, .5, 'iron')]       # barbs on the back
    o += splinters([(C + .5, 21.1, -22.5, 2.5, 1.15), (C - .1, 24.3, 0, 2.2, .85), (C + .5, 27.1, 22.5, 1.9, .5), (C + 2.6, 20.6, 22.5, 1.0, .4), (C - 1.9, 23.6, -45, .9, .35)])
    return o


def bell_blade():
    """The special one: a fork of two blades with the tongue of the bell hung between them."""
    o = hilt() + guard(False)
    o += rod(1.5, 1.9, 2.8, 'rust') + rod(1.9, 2.8, 3.5, 'iron')
    out = [(22.5, 3.4, (.6, 1.3)), (0, 7.6, (.7, 1.7)), (-22.5, 4.2, (.6, 1.6)), (0, 3.0, (.3, .9))]
    o += crooked(out, C + 1.2, 3.2)
    for e in crooked([(-22.5, 3.4, (-.0, .6)), (0, 6.0, (.0, .7)), (22.5, 2.6, (.0, .5))], C - 1.4, 3.2): o.append(e)
    for x, y, a, n, w in walk(C - 1.4, 3.2, [(-22.5, 3.4, 1.1), (0, 6.0, 1.3), (22.5, 2.6, .9)]):
        e = piece(x, y, a, n + .4, -w, 0, .32, 'edge', True)
        for f in ('north', 'south'): e['faces'][f]['uv'] = [e['faces'][f]['uv'][2], *e['faces'][f]['uv'][1:2], e['faces'][f]['uv'][0], e['faces'][f]['uv'][3]]
        o.append(e)
    # the tongue: an eye above, a tapered rod, a round weight; a dark light where it nearly touches
    o += [piece(C, 3.4, 0, 6.4, -.42, .42, .84, 'rust'), piece(C, 3.6, 0, 2.2, -.65, .65, 1.2, 'rust')]
    o += rod(1.25, 9.4, 11.8, 'rust') + rod(.85, 11.8, 12.6, 'rust') + rod(.9, 8.8, 9.4, 'rust')
    o += [box([C - 1.35, 10.4, C - 1.35], [C + 1.35, 10.8, C + 1.35], 'light', lit=12), box([C - 1.32, 10.41, C - 1.32], [C + 1.32, 10.79, C + 1.32], 'light', ('y', 45, [C, C, C]), lit=12)]
    return o


# ---- the bow of the Core ------------------------------------------------------------------------------------------
def core_bow():
    """Two limbs of blue glass in brass, held together by a lantern with a piece of the Core in it; string and arrow are
    light. The arrow flies to +x, the string is drawn to -x."""
    o = []
    # the grip: wound cord between two collars, right behind the lantern
    o += rod(.72, 5.6, 10.4, 'wrap') + rod(.98, 5.0, 5.7, 'brass') + rod(.98, 10.3, 11.0, 'brass')
    # the heart: a cage of brass before the hand, the live piece inside
    x = C + 2.7
    o += [box([x - 1.15, 6.85, C - 1.15], [x + 1.15, 9.15, C + 1.15], 'heart', lit=15, whole=True), box([x - 1.1, 6.9, C - 1.1], [x + 1.1, 9.1, C + 1.1], 'heart', ('y', 45, [x, C, C]), lit=15, whole=True)]
    for y0, y1, r, t in ((5.9, 6.4, 1.35, 'dark'), (6.4, 6.9, 1.6, 'brass'), (9.1, 9.6, 1.6, 'brass'), (9.6, 10.1, 1.35, 'dark')):
        k = r * .8
        o += [box([x - r, y0, C - k], [x + r, y1, C + k], t), box([x - k, y0, C - r], [x + k, y1, C + r], t)]
    for dx, dz in ((1.3, 1.0), (1.3, -1.0), (-1.0, 1.3), (-1.0, -1.3), (1.0, 1.3), (1.0, -1.3)):
        o.append(box([x + dx - .18, 6.8, C + dz - .18], [x + dx + .18, 9.2, C + dz + .18], 'dark'))
    for s in (1, -1): o.append(piece(C + .3, C + s * 2.2, 90, 2.0, -.45, .45, 1.0, 'brass'))
    # the limbs: thick by the grip, thin and turned forward at the ends
    steps = [(45, 3.0, (1.15, .9)), (22.5, 2.8, (1.05, .8)), (0, 3.0, (.95, .7)), (-22.5, 3.2, (.85, .6)), (-45, 3.0, (.7, .5)), (-22.5, 1.7, (.5, .4))]
    ends = []
    for side in (1, -1):
        px, py = C - .1, C + side * 2.7
        # the socket the limb grows out of
        o += [piece(px, py, 45 if side > 0 else 135, 1.5, -1.0, 1.0, 1.75, 'dark'), piece(px + .95, py + side * .95, 45 if side > 0 else 135, .5, -1.15, 1.15, 2.0, 'brass')]
        for i, (a, n, (w, thick)) in enumerate(steps):
            if side < 0: a = 180 - a
            o.append(piece(px, py, a, n + .25, -w * .62, w * .62, thick * 1.5, 'edge', True))
            # brass along the back, a vein of light along the belly
            back, belly = ((w * .5, w * .86), (-w * .82, -w * .5)) if side > 0 else ((-w * .86, -w * .5), (w * .5, w * .82))
            o.append(piece(px, py, a, n + .3, *back, thick * 1.75, 'brass'))
            o.append(piece(px, py, a, n + .15, *belly, thick * .8, 'light', lit=15))
            s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
            # a clasp where two pieces meet
            if i in (1, 3): o.append(piece(px - s * .35, py - c * .35, a, .75, -w * 1.02, w * 1.02, thick * 2.3, 'dark'))
            if i == 2:      # a thorn of glass on the back
                d = 45 if side > 0 else 135
                o.append(piece(px + s * n * .5 + .5, py + c * n * .5, d, 2.0, -.32, .32, .5, 'edge', True))
            px += s * n; py += c * n
        ends.append((px, py))
        o.append(piece(px, py, 0 if side > 0 else 180, .9, -.5, .5, .95, 'brass'))
        o.append(piece(px, py + side * .8, 45 if side > 0 else 135, 1.3, -.28, .28, .55, 'dark'))
    # the string: from each end back to the fingers, in the two steps a model can turn
    (tx, ty), pull = ends[0], None
    h = ty - C
    # 45 degrees near the fingers, 22.5 further on: together they end on the axis of the arrow
    for side in (1, -1):
        a = -157.5 if side > 0 else -22.5
        n = h / math.cos(math.radians(22.5))
        o.append(piece(tx, C + side * h, a, n, -.13, .13, .26, 'light', lit=15))
        pull = tx - math.sin(math.radians(22.5)) * n
    # the arrow of light
    o.append(box([pull, C - .16, C - .16], [C + 6.6, C + .16, C + .16], 'light', lit=15))
    o.append(box([pull - .3, C - .35, C - .35], [pull + .4, C + .35, C + .35], 'brass'))
    for s in (1, -1):
        o.append(piece(C + 8.6, C, 90 + s * 157.5, 2.3, -.2, .2, .34, 'light', lit=15))
        for q in (0, .9): o.append(piece(pull + 1.0 + q, C, 90 - s * 135, 1.3, -.2, .2, .1, 'light', lit=15))
    o.append(box([C + 6.3, C - .24, C - .45], [C + 7.6, C + .24, C + .45], 'light', lit=15))
    return o


def dusk_blade():
    """Act 1: a short blade like a young moon, black glass with a bright inner rim; feathers of the bow at its root."""
    o = rod(.6, -4.6, 1.0, 'wrap') + rod(.8, -1.9, -1.4, 'iron') + rod(.85, .6, 1.3, 'iron') + rod(.8, -5.3, -4.6, 'iron')
    o += ring(C, -6.9, 1.25, .5, 'iron', .7) + ring(C, -6.9, 1.02, .2, 'light', .4)
    o.append(box([C - 1.05, 1.5, C - .85], [C + 1.05, 3.6, C + .85], 'heart', lit=12, whole=True))
    for z in (-.95, .95): o += [piece(C + q * 1.25, 1.2, q * -22.5, 2.3, -.24, .24, .4, 'iron', z=z) for q in (-1, 1)]
    for q, n in ((1, 2.6), (-1, 2.0)):
        for x, y, a, l, w in walk(C + q * .7, 1.5, [(q * 67.5, n, .5), (q * 22.5, n * .62, .34)]): o.append(piece(x, y, a, l + .2, -w, w, 1.0 if w > .4 else .6, 'iron' if w > .4 else 'dark'))
    steps = [(22.5, 3.2, (.9, 1.0)), (0, 3.0, (.95, 1.55)), (-22.5, 3.2, (.9, 1.75)), (-45, 2.8, (.7, 1.55)), (-67.5, 2.2, (.3, .75))]
    for i, (x, y, a, n, (back, front)) in enumerate(walk(C - .1, 3.4, steps)):
        o.append(piece(x, y, a, n + .3, -back, .3, .8 - .07 * i, 'dark'))
        o.append(bevel(x, y, a, n, front, .32 + i % 2 * .05, i + 1 < len(steps), i > 0))
        o.append(piece(x, y, a, n + .12, -back - .24, -back + .1, .5 - .04 * i, 'light', lit=13))
        if i == 4: o.append(piece(x + math.sin(math.radians(a)) * n, y + math.cos(math.radians(a)) * n, a, 1.3, -.3, .2, .3, 'light', lit=13))
    for i, (x, y, a, n) in enumerate(((C + 1.2, 3.9, 67.5, 2.6), (C + 1.9, 5.4, 45, 2.3), (C + 2.4, 7.2, 45, 1.7))):
        o += [piece(x, y, a, n, -.5, .5, .5 + .05 * i, 'edge', True), piece(x, y, a, n * .7, -.1, .1, .66 + .05 * i, 'light', lit=9)]
    return o


def dusk_bow(draw=2):
    """Act 1: two ragged wings of the Darkness grown together round her eye. String and arrow are her own light.
    draw: None at rest (straight string, no arrow), 0..2 the three steps of pulling."""
    o = rod(.7, 5.5, 10.5, 'wrap') + rod(.95, 4.9, 5.6, 'iron') + rod(.95, 10.4, 11.1, 'iron')
    x = C + 2.5
    o += [box([x - 1.2, 6.8, C - 1.0], [x + 1.2, 9.2, C + 1.0], 'heart', lit=13, whole=True)]
    for s in (1, -1):                                            # lids that hold the eye
        for z in (-1.0, 1.0): o += [piece(x - 1.5, C + s * .9, 90 - s * 45, 1.5, -.3, .3, .5, 'iron', z=z), piece(x - .5, C + s * 1.75, 90 + s * 22.5, 2.3, -.3, .3, .5, 'dark', z=z)]
        o.append(piece(C + .2, C + s * 2.3, 90, 2.3, -.45, .45, 1.3, 'iron'))
    steps = [(67.5, 2.4, .95), (22.5, 3.0, 1.0), (0, 3.0, .9), (-22.5, 2.8, .75), (-45, 2.9, .6), (-67.5, 1.6, .42)]
    ends = []
    for side in (1, -1):
        px, py = C + .1, C + side * 2.7
        for i, (a, n, w) in enumerate(steps):
            if side < 0: a = 180 - a
            s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
            o.append(piece(px, py, a, n + .3, -w * .6, w * .6, w * 1.25, 'dark', True))
            inner = (-w * .9, -w * .5) if side > 0 else (w * .5, w * .9)
            o.append(piece(px, py, a, n + .1, *inner, w * .5, 'light', lit=12))
            # feathers of black glass on the back, longest in the middle, every one with a lit vein
            for q in ((.25, .75) if 0 < i < 5 else ()):
                f = a + (45 if side > 0 else -45); L = (0, 3.0, 4.2, 3.6, 2.6)[i] * (1 if q < .5 else .8)
                fx, fy = px + s * n * q, py + c * n * q
                o += [piece(fx, fy, f, L, -.62, .62, .36 + .1 * (q < .5), 'edge', True), piece(fx, fy, f, L * .72, -.1, .1, .52 + .1 * (q < .5), 'light', lit=9)]
            if i in (1, 3): o.append(piece(px - s * .3, py - c * .3, a, .7, -w, w, w * 1.9, 'iron'))
            px += s * n; py += c * n
        ends.append((px, py))
        o.append(piece(px, py, 0 if side > 0 else 180, 1.5, -.25, .25, .5, 'iron'))
    (tx, ty), h = ends[0], ends[0][1] - C
    # the string bends only by steps of 22.5 degrees: its upper half and the half by the fingers
    far, near = {None: (0, 0), 0: (0, 22.5), 1: (22.5, 22.5), 2: (22.5, 45)}[draw]
    for side in (1, -1):
        px, py = tx, C + side * h
        for b in (far, near):
            n = h / 2 / math.cos(math.radians(b)); a = 180 + b if side > 0 else -b
            o.append(piece(px, py, a, n + .05, -.11, .11, .22, 'light', lit=15)); px += math.sin(math.radians(a)) * n; py += math.cos(math.radians(a)) * n
    if draw is None: return o
    pull, tip = px, px + 21.5
    o.append(box([pull, C - .2, C - .2], [tip - 2.8, C + .2, C + .2], 'dark'))
    o.append(box([pull + 2, C - .1, C - .26], [tip - 2.8, C + .1, C + .26], 'light', lit=15))
    for s in (1, -1):
        o += [piece(tip, C, 90 + s * 157.5, 3.4, -.34, .34, .5, 'edge', True), piece(tip - .2, C, 90 + s * 157.5, 2.8, -.12, .12, .7, 'light', lit=15)]
        for q in (0, .9, 1.8): o.append(piece(pull + .8 + q, C, 90 - s * 135, 1.5, -.22, .22, .12, 'edge', True))
    return o


# ---- models ------------------------------------------------------------------------------------------------------
def hand(k, grip_y, first, tilt3=0, tilt1=(0, -90, -22), at=(1, 2.6, 0), bow=False):
    """The middle of a model is at 8; it is moved so that the grip lies in the palm. The turn comes after the move in the
    game's order (move, turn, scale), so the shift is turned by hand here."""
    def shift(rx, ry, rz, s, base):
        a, b, c = (math.radians(v) for v in (rx, ry, rz))
        v = np.array([0, (8 - grip_y) * s, 0.])
        Rx = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
        Ry = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
        Rz = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
        return [round(float(x), 3) for x in Rx @ Ry @ Rz @ v + np.array(base)]
    def pose(r, s, base): return {'rotation': list(r), 'translation': shift(*r, s, base), 'scale': [s, s, s]}
    d = {}
    for side, m in (('righthand', 1), ('lefthand', -1 if bow else 1)):
        d['thirdperson_' + side] = pose((tilt3, m * 90, 0), k, (0, 2.2, .6))
        d['firstperson_' + side] = pose((tilt1[0], m * tilt1[1], m * tilt1[2]), first, at)               # the game mirrors the left hand: an arrow must be turned back
    d['ground'] = {'rotation': [0, 0, 45], 'translation': [0, 2, 0], 'scale': [k * .55] * 3}
    d['fixed'] = {'rotation': [0, 180, -45], 'translation': [0, 0, 0], 'scale': [k * .62] * 3}
    d['head'] = {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [k * .8] * 3}
    return d


def models():
    L, S = 'fadedworld:block/lantern_', 'fadedworld:block/shard_'
    light = {'brass': L + 'brass', 'dark': L + 'brass_dark', 'heart': L + 'ember_full', 'aura': L + 'flame_full', 'edge': S + 'dawn_edge', 'wrap': S + 'grip_ash', 'wood': S + 'wood', 'light': S + 'dawn_light'}
    shade = {'iron': L + 'iron', 'dark': L + 'iron_dark', 'heart': L + 'eye_full', 'edge': S + 'dusk_edge', 'wrap': S + 'grip_hide', 'light': S + 'dusk_light'}
    sky = light | {'heart': 'fadedworld:block/core_ember_lit', 'edge': S + 'sky_edge', 'wrap': S + 'grip_sky', 'light': S + 'sky_light'}
    for name, make, tex, d in (
            ('core_bow', core_bow, sky, hand(.8, 8, .5, tilt1=(0, 82, -12), at=(-1.2, 3.4, 0), bow=True)),
            *((f'dusk_bow{t}', lambda q=q: dusk_bow(q), shade, hand(.8, 8, .5, tilt1=(0, 82, -12), at=(-1.2, 3.4, 0), bow=True)) for t, q in (('', None), ('_0', 0), ('_1', 1), ('_2', 2))),
            ('dusk_blade', dusk_blade, shade, hand(.85, -1.6, .46, tilt1=(6, -68, -14), at=(-3.2, 2.6, 0))),
            ('dawn_glaive', dawn_glaive, light, hand(1.0, -1.5, .38, tilt3=40, tilt1=(4, -72, -8), at=(-4.2, .2, 0))),
            ('moth_glaive', moth_glaive, light | {'wing': S + 'wing'}, hand(1.0, -1.5, .38, tilt3=40, tilt1=(4, -72, -8), at=(-4.2, .2, 0))),
            ('dark_blade', dark_blade, shade, hand(.82, -2.5, .4, tilt1=(6, -68, -18), at=(-3.8, 2.6, 0))),
            ('bell_blade', bell_blade, shade | {'rust': S + 'rust'}, hand(.82, -2.5, .4, tilt1=(6, -68, -18), at=(-3.8, 2.6, 0)))):
        els = make()
        used = {f['texture'][1:] for e in els for f in e['faces'].values()}
        for e in els:
            for v in e['from'] + e['to']:
                if not -16 <= v <= 32: raise SystemExit(f'{name}: a piece leaves the allowed space: {e["from"]} {e["to"]}')
        t = {k: v for k, v in tex.items() if k in used} | {'particle': tex['dark']}
        write('block/' + name, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': t, 'display': d, 'elements': els})
        write('item/' + name, {'parent': 'minecraft:item/handheld', 'gui_light': 'front', 'loader': 'forge:separate_transforms', 'base': {'parent': 'fadedworld:block/' + name},
                               'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/' + name.rstrip('_012')}}}} | ({'overrides': [{'predicate': {'pulling': 1} | ({'pull': v} if v else {}), 'model': f'fadedworld:item/{name}_{k}'} for k, v in enumerate((0, .65, .9))]} if name == 'dusk_bow' else {}))
        print(name, len(els), 'pieces')


ARMOR = [f'{s}_{p}' for s in ('dawn', 'dusk') for p in ('helmet', 'chestplate', 'leggings', 'boots')]


def icons(folder):
    only = sys.argv[3:]
    for name in only or ['dawn_glaive', 'moth_glaive', 'dark_blade', 'bell_blade', 'dusk_blade', 'dusk_bow'] + ARMOR:
        warm = name.startswith(('dawn', 'moth'))
        rgb, on, line = shrink(np.asarray(Image.open(os.path.join(folder, name + '.png')).convert('RGBA')), (38, 24, 14) if warm else (12, 9, 20))
        if name in ARMOR:
            flat = {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'fadedworld:item/' + name}}
            write('item/' + name, flat)
        if name == 'dusk_bow':                                 # the string is thinner than a pixel: drawn by hand from end to end
            ys, xs = np.nonzero(on); t, b = np.argmin(ys - xs * .01), np.argmin(xs + ys * .01)
            for q in np.linspace(0, 1, 64):
                y, x = int(round(ys[t] + (ys[b] - ys[t]) * q)), int(round(xs[t] + (xs[b] - xs[t]) * q))
                if not on[y, x]: rgb[y, x] = (196, 130, 246); line[y, x] = True
        Image.fromarray(np.dstack([rgb, (on | line) * 255.0]).astype(np.uint8), 'RGBA').save(os.path.join(RES, 'textures', 'item', name + '.png'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == 'icons': icons(sys.argv[2])
    else: textures(); models()
