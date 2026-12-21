"""Models of the Core machines. Run: python3 tools/models/machines.py [names]. Same units as mobs: the block spans x,z -8..8, y 8..24."""
import math, sys
import numpy as np
from kit import Model, noise, grain, ramp

Z3 = lambda n: np.zeros((n, 3))


def edges(px, rgb, lo=1.28):
    """Worn bright rims, the thing that makes blocky metal and stone readable."""
    rgb[px.edge < .5] *= lo
    return rgb


def basalt(px):
    n = noise(px.p, .45, 201) * .6 + noise(px.p * (1, 3, 1), .8, 202) * .4
    rgb = ramp(n, (34, 31, 34), (58, 53, 55), (82, 75, 75)) + ((grain(px.p, 203) - .5)[:, None] * 12)
    return edges(px, rgb), None, None


def metal(dark, mid, light, seed):
    def mat(px):
        n = noise(px.p * (1, .4, 1), .7, seed) * .7 + grain(px.p, seed + 1) * .3
        rgb = ramp(n, dark, mid, light)
        rivet = (px.edge > .5) & (px.edge < 1) & (np.floor(px.u * 2) % 6 == 1) & (np.floor(px.v * 2) % 6 == 1)
        rgb[rivet] = light
        rust = noise(px.p, .35, seed + 2) > .68
        rgb[rust] = rgb[rust] * .62 + (10, 6, 4)
        return edges(px, rgb, 1.22), None, None
    return mat


brass = metal((92, 62, 28), (158, 112, 48), (216, 170, 84), 210)
steel = metal((38, 34, 48), (64, 57, 80), (104, 92, 128), 220)
iron = metal((52, 54, 60), (86, 88, 96), (132, 134, 142), 230)


def glow(a, b, c, seed, power=.55):
    """Shining matter with veins; its light also goes to the glow texture."""
    def mat(px):
        n = noise(px.p, .7, seed) * .6 + noise(px.p, 1.7, seed + 1) * .4
        rgb = edges(px, ramp(n, a, b, c), 1.1)
        return rgb, None, rgb * power
    return mat


sunstone = glow((214, 120, 24), (255, 186, 70), (255, 240, 176), 240)
violet = glow((58, 26, 104), (122, 66, 190), (206, 160, 255), 250)
teal = glow((8, 66, 78), (24, 148, 156), (150, 246, 232), 260)
star = glow((92, 140, 220), (170, 214, 255), (255, 255, 255), 270, .7)


def seam(base, light, seed, wide=.035):
    """A plain material with glowing cracks."""
    def mat(px):
        rgb = base(px)[0]
        g = Z3(len(px.p))
        crack = (np.abs(noise(px.p, .42, seed) - .5) < wide) & (px.edge > .5)
        rgb[crack] = np.array(light) * .8
        g[crack] = np.array(light) * .7
        return rgb, None, g
    return mat


def spiral(px):
    """Grooves that climb around the drill."""
    rgb = brass(px)[0] * 1.05
    g = Z3(len(px.p))
    a = np.arctan2(px.p[:, 0], px.p[:, 2]) / (2 * math.pi)
    k = (a + px.p[:, 1] / 7) % 1
    groove = k < .22
    rgb[groove] = (255, 190, 80)
    g[groove] = (190, 118, 34)
    rgb[(k > .22) & (k < .34)] *= .5
    return rgb, None, g


def mill_cloth(px):
    n = noise(px.p * (1.3, .3, 1.3), 1, 280 + px.seed)
    rgb = ramp(n, (12, 9, 18), (34, 26, 48), (58, 44, 80))
    a = np.full(len(px.p), 255.)
    a[noise(px.p * (1.2, .6, 1.2), .9, 285 + px.seed) < .20 + .22 * px.fu] = 0
    return rgb, a, None


def brew(px):
    """Half sunset, half night."""
    rgb = basalt(px)[0]
    if px.face != 'down': return rgb, None, None
    x, z = px.p[:, 0], px.p[:, 2]
    k = np.clip(.5 + (x + 1.6 * np.sin(z * .7)) / 6, 0, 1)
    rgb = ramp(k, (74, 34, 140), (150, 60, 160), (236, 104, 92), (255, 186, 84)) * (.8 + .4 * noise(px.p, .9, 290))[:, None]
    return rgb, None, rgb * .5


def sculk(px):
    n = noise(px.p, .5, 300)
    rgb = ramp(n, (6, 14, 20), (12, 30, 38), (20, 50, 58)) + ((grain(px.p, 301) - .5)[:, None] * 8)
    g = Z3(len(px.p))
    dots = grain(px.p, 302) > .965
    rgb[dots] = (60, 200, 200)
    g[dots] = (30, 130, 130)
    return edges(px, rgb, 1.35), None, g


def ring(parent, name, r, w, h, mat, inner=None):
    """An octagonal ring lying flat around the parent's pivot."""
    s = round(2 * (r + w) * math.tan(math.pi / 8) * 2 + .5) / 2
    for i in range(8):
        parent.part(f'{name}{i}', (0, 0, 0), (0, i * 45, 0)).box(-s / 2, -h / 2, -r - w, s, h, w, mat)


def disc(parent, name, y, r, h, mat):
    """A solid octagon out of two crossed pairs of boxes."""
    t = round(2 * r * math.tan(math.pi / 8) * 2) / 2
    for i in range(4):
        parent.part(f'{name}{i}', (0, y + i * .02, 0), (0, i * 45, 0)).box(-r, 0, -t / 2, 2 * r, h, t, mat)


def pips(root, y, r, mat):
    """Four lights on the base: one per machine level."""
    for i in range(4):
        root.part(f'pip{i + 1}', (0, y, 0), (0, i * 90, 0)).box(-.75, -.75, -r - .5, 1.5, 1.5, 1, mat)


def light_drill():
    m = Model('light_drill', (128, 64)); r = m.root
    crack = seam(basalt, (255, 176, 66), 241)
    base = r.part('base', (0, 0, 0))
    for x in (-8, 4):
        for z in (-8, 4): base.box(x, 21, z, 4, 3, 4, crack)
    base.box(-7, 22, -4, 3, 1.5, 8, basalt).box(4, 22, -4, 3, 1.5, 8, basalt).box(-4, 22, -7, 8, 1.5, 3, basalt).box(-4, 22, 4, 8, 1.5, 3, basalt)
    for i in range(4):
        k = r.part(f'leg{i}', (0, 21, 0), (0, 45 + i * 90, 0)).part(f'strut{i}', (0, 0, -8), (-14, 0, 0))
        k.box(-1, -15, -1, 2, 15.5, 2, brass).box(-1.5, -8, -1.5, 3, 2, 3, iron)
    top = r.part('top', (0, 7, 0))
    disc(top, 'plate', -1, 5.5, 2.5, brass)
    ring(top.part('rim', (0, -1.5, 0)), 'rim_', 4, 1, 1.5, iron)
    bit = r.part('bit', (0, 8, 0))
    y, k = 0, 0
    for size, h in ((4, 2.5), (7, 3), (6, 3), (5, 2.5), (3.5, 2.5), (2, 2), (1, 1.5)):
        bit.part(f'cut{k}', (0, y, 0), (0, k * 24, 0)).box(-size / 2, 0, -size / 2, size, h, size, spiral if k else iron)
        y += h; k += 1
    lamp = r.part('lamp', (0, 1.5, 0))
    lamp.part('gem', (0, 0, 0), (45, 0, 35)).box(-1.75, -1.75, -1.75, 3.5, 3.5, 3.5, sunstone)
    hoop = r.part('hoop', (0, 1.5, 0), (0, 0, 14)); ring(hoop, 'hoop_', 3.5, .5, .5, brass)
    pips(r, 22.75, 7, sunstone)
    m.build()


def shadow_mill():
    m = Model('shadow_mill', (128, 64)); r = m.root
    crack = seam(basalt, (150, 88, 226), 251)
    base = r.part('base', (0, 0, 0))
    base.box(-7, 19, -7, 14, 5, 14, crack).box(-8, 22, -8, 16, 2, 16, basalt)
    for x in (-7, 5):
        for z in (-7, 5): base.box(x, 11, z, 2, 8, 2, steel)
    base.box(-2, 17.5, -8, 4, 3, 2, steel).box(-1.5, 18.5, -8.5, 3, 1, 1, violet)
    low = r.part('low', (0, 0, 0)); disc(low, 'low_', 16.5, 5.5, 2.5, basalt)
    stone = r.part('stone', (0, 0, 0)); disc(stone, 'stone_', 13.5, 5.5, 2.5, crack)
    stone.box(-1, 11.5, -1, 2, 2, 2, steel).box(3, 11.5, -.5, 1, 2, 1, violet)
    frame = r.part('frame', (0, 11, 0)); ring(frame, 'frame_', 6, 1, 1, steel)
    shaft = r.part('shaft', (0, 12, 0)); shaft.box(-.5, -16, -.5, 1, 16, 1, steel).box(-1, -17, -1, 2, 1.5, 2, violet)
    for i in range(4):
        s = shaft.part(f'sail{i}', (0, 0, 0), (0, i * 90, 0))
        s.box(.5, -15, -.25, 6, .5, .5, steel).box(.5, -4, -.25, 6, .5, .5, steel)
        c = s.part(f'cloth{i}', (.5, -14.5, 0)); c.box(0, 0, 0, 6, 10.5, 0, mill_cloth)
    pips(r, 23, 8, violet)
    m.build()


def dusk_crucible():
    m = Model('dusk_crucible', (128, 64)); r = m.root
    crack = seam(basalt, (226, 96, 120), 291)
    disc(r.part('foot', (0, 0, 0)), 'foot_', 22, 6, 2, basalt)
    for i in range(4):
        r.part(f'claw{i}', (0, 20, 0), (0, 45 + i * 90, 0)).part(f'talon{i}', (0, 0, -6), (16, 0, 0)).box(-1, -7, -1, 2, 11, 2, steel).box(-.5, -9, -.5, 1, 2, 1, brass)
    bowl = r.part('bowl', (0, 0, 0))
    disc(bowl, 'belly', 18, 4.5, 3, crack)
    ring(bowl.part('wall', (0, 15.5, 0)), 'wall_', 5, 1.5, 5, crack)
    ring(bowl.part('lip', (0, 12.5, 0)), 'lip_', 5, 2, 1, brass)
    disc(r.part('brew', (0, 0, 0)), 'brew_', 14.25, 5, 1, brew)
    orbit = r.part('orbit', (0, 7, 0))
    sun = orbit.part('sun', (4, 0, 0)); sun.box(-1.5, -1.5, -1.5, 3, 3, 3, sunstone)
    for i in range(4): sun.part(f'beam{i}', (0, 0, 0), (0, 0, 45 * i)).box(-2.5, -.25, -.25, 5, .5, .5, sunstone)
    moon = orbit.part('moon', (-4, 0, 0))
    moon.box(-.5, -2, -.5, 1.5, .5, 1, violet).box(-1.5, -1.5, -.5, 1.5, 3, 1, violet).box(-.5, 1.5, -.5, 1.5, .5, 1, violet)
    mote = r.part('mote', (0, 8, 0), (45, 0, 35)); mote.box(-1, -1, -1, 2, 2, 2, glow((180, 60, 130), (240, 110, 150), (255, 214, 190), 295))
    pips(r, 23, 6, sunstone)
    m.build()


def star_collector():
    m = Model('star_collector', (128, 64)); r = m.root
    night = seam(steel, (150, 200, 255), 271, .02)
    base = r.part('base', (0, 0, 0))
    base.box(-7, 22, -7, 14, 2, 14, night).box(-5, 20, -5, 10, 2, 10, brass)
    base.box(-2, 14, -2, 4, 6, 4, night).box(-3, 13, -3, 6, 1.5, 6, brass)
    for i in range(4):
        r.part(f'fin{i}', (0, 20, 0), (0, 45 + i * 90, 0)).part(f'fin_{i}', (0, 0, -5), (30, 0, 0)).box(-.5, -5, -.5, 1, 6, 2, brass)
    outer = r.part('outer', (0, 4, 0), (0, 0, 90)); ring(outer, 'outer_', 7, 1, 1, brass)
    mid = r.part('mid', (0, 4, 0), (90, 0, 0)); ring(mid, 'mid_', 5.5, .5, 1, night)
    inner = r.part('inner', (0, 4, 0), (20, 0, 30)); ring(inner, 'inner_', 4, .5, .5, brass)
    inner.box(3.5, -1, -1, 2, 2, 2, star)
    core = r.part('core', (0, 4, 0))
    for i, a in enumerate(((0, 0, 0), (0, 0, 90), (90, 0, 0))):
        core.part(f'ray{i}', (0, 0, 0), a).box(-.5, -3, -.5, 1, 6, 1, star)
    core.part('heart', (0, 0, 0), (45, 0, 35)).box(-1.25, -1.25, -1.25, 2.5, 2.5, 2.5, star)
    pips(r, 23, 7, star)
    m.build()


def echo_resonator():
    m = Model('echo_resonator', (128, 64)); r = m.root
    base = r.part('base', (0, 0, 0))
    base.box(-7, 21, -7, 14, 3, 14, sculk).box(-5, 19, -5, 10, 2, 10, basalt).box(-6, 17.5, -2, 12, 2.5, 4, iron)
    for s, name in ((-1, 'r'), (1, 'l')):
        p = r.part(f'prong_{name}', (5 * s, 18, 0))
        p.box(-1, -17, -1.5, 2, 17, 3, iron).box(-1.5, -19, -2, 3, 2.5, 4, iron).box(-1.25 if s > 0 else .75, -15, -.5, .5, 12, 1, teal)
    shard = r.part('shard', (0, 9, 0))
    shard.box(-1.5, -4, -1.5, 3, 8, 3, teal).box(-1, -5.5, -1, 2, 1.5, 2, teal).box(-1, 4, -1, 2, 1.5, 2, teal)
    for i, (x, z, h, a) in enumerate(((-3, 3, 5, -14), (2.5, 3.5, 4, 12), (3.5, -3, 3, 16), (-3, -3.5, 3.5, -10))):
        r.part(f'crystal{i}', (x, 19.5, z), (-a if z < 0 else a, 0, a)).box(-.75, -h, -.75, 1.5, h, 1.5, teal)
    for i in range(3): ring(r.part(f'wave{i}', (0, 9, 0)), f'wave{i}_', 3.5, .5, .5, teal)
    pips(r, 22.5, 7, teal)
    m.build()


ALL = (light_drill, shadow_mill, dusk_crucible, star_collector, echo_resonator)
if __name__ == '__main__':
    from multiprocessing import Pool
    names = [f.__name__ for f in ALL if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    with Pool(4) as p:
        for job in [p.apply_async(globals()[n]) for n in names]: job.get()
