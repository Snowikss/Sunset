"""The scout's pack: worn on the back, held in a hand, and the slot icon made from the same model.
Run: python3 tools/models/pack.py, then tools/preview/run.sh <folder> pack_icon and python3 tools/models/pack.py <folder>.
Preview: tools/preview/run.sh <folder> pack,pack_close

A framed bag of thick leather with a bedroll above it, brass at every corner and an ember that keeps the Darkness out.
"straps" sit on the body, "bag" moves back over armour, names with "sway" hang loose: client/model/PackShape."""
import os, sys
import numpy as np
from PIL import Image
import kit
from kit import Model, noise, grain, ramp
from shard_armor import BRASS, OLD_BRASS, IRON, ember

kit.D = 4          # seen from close by: finer than the mobs
FULL = lambda px: np.full(len(px.p), 255.)


def hide(seed, *stops, seam=True, worn=.62):
    """Thick leather: broad stains, fine pores, a light worn rim and a row of stitches inside it."""
    def f(px):
        t = .24 + noise(px.p, .55, seed) * .34 + noise(px.p, 1.7, seed + 1) * .16 + (grain(px.p, seed) - .5) * .10 - px.fv * .10
        rgb = ramp(t, *stops)
        rim = (px.edge < .5) & (noise(px.p, 1.3, seed + 2) > 1 - worn)
        rgb[rim] = rgb[rim] * .55 + np.array(stops[-1]) * .5
        if seam and min(px.w, px.h) > 2.6:
            s = (px.edge >= .5) & (px.edge < .75)
            along = np.where(np.minimum(px.u, px.w - px.u) < np.minimum(px.v, px.h - px.v), px.v, px.u)
            rgb[(px.edge >= .25) & (px.edge < 1.0)] *= .84
            rgb[s & (np.floor(along * 4) % 3 > 0)] = (196, 156, 98)
        return rgb, FULL(px)
    return f


BAG = hide(5, (44, 24, 16), (86, 50, 28), (128, 80, 44), (172, 118, 68))
LID = hide(9, (30, 17, 14), (62, 35, 22), (98, 59, 34), (146, 96, 56))
STRAP = hide(15, (24, 14, 12), (52, 30, 20), (84, 52, 30), (138, 94, 56), seam=False)


def wool(px):
    """The bedroll: a pale blanket with two woven bands; its ends show the turns."""
    if px.face in ('east', 'west'):
        d = np.maximum(np.abs(px.fu - .5), np.abs(px.fv - .5)) * 2
        rgb = ramp(.25 + .6 * (np.floor(d * 4.4) % 2) + (grain(px.p, 3) - .5) * .12, (70, 52, 44), (158, 134, 108), (214, 194, 160))
        return rgb, FULL(px)
    n = noise(px.p * (.5, 1, 1), 1.1, 31)
    rgb = ramp(.30 + n * .5 + ((np.floor(px.p[:, 0] * 2)) % 2) * .07, (112, 92, 78), (168, 146, 120), (212, 192, 160), (236, 222, 194))
    x = np.abs(px.p[:, 0])
    rgb[(x > 1.0) & (x < 1.5)] = (150, 66, 40)
    rgb[(x > 1.5) & (x < 2.0)] = (206, 128, 58)
    rgb[x < .5] = (150, 66, 40)
    return rgb, FULL(px)


def paper(px):
    if px.face in ('up', 'down'):
        d = np.maximum(np.abs(px.fu - .5), np.abs(px.fv - .5)) * 2
        return ramp(np.where((d > .35) & (d < .7), .1, .9), (120, 92, 60), (232, 212, 168)), FULL(px)
    return ramp(.45 + noise(px.p, 1.2, 41) * .5 - px.fv * .1, (150, 122, 84), (206, 182, 136), (240, 224, 184)), FULL(px)


def rope(px):
    k = (np.floor(px.p[:, 0] * 2 + px.p[:, 1] * 2 + px.p[:, 2] * 2) % 3) / 2
    return ramp(.2 + .6 * k + (grain(px.p, 8) - .5) * .15, (92, 66, 38), (160, 124, 74), (212, 178, 116)), FULL(px)


def buckle(p, name, x, y, z, tilt=0):
    """A brass frame with its tongue."""
    b = p.part(name, (x, y, z), (tilt, 0, 0))
    b.box(-.95, -.8, -.1, .45, 1.6, .5, BRASS).box(.5, -.8, -.1, .45, 1.6, .5, BRASS)
    b.box(-.5, -.8, -.1, 1.0, .4, .5, BRASS).box(-.5, .4, -.1, 1.0, .4, .5, BRASS)
    b.box(-.15, -.5, .1, .3, 1.0, .45, OLD_BRASS)


def pack():
    m = Model('pack', (128, 32))
    body = m.root.part('body', (0, 0, 0))
    # ---- over the shoulders and down the chest
    s = body.part('straps', (0, 0, 0))
    for side, n in ((-1, 'r'), (1, 'l')):
        x = side * 2.9
        s.part(f'over_{n}', (x, -.35, 0)).box(-.85, -.25, -2.7, 1.7, .6, 5.6, STRAP)
        s.part(f'front_{n}', (x, -.1, -2.55), (0, 0, side * 4)).box(-.85, 0, -.25, 1.7, 7.6, .5, STRAP)
        s.part(f'under_{n}', (side * 3.9, 7.3, 0)).box(-.35 if side < 0 else -.15, -.6, -2.6, .5, 1.2, 5.4, STRAP)
        buckle(s, f'grip_{n}', x - side * .3, 4.6, -3.1)
    s.part('chest', (0, 2.6, -2.7)).box(-2.6, -.4, -.2, 5.2, .8, .4, STRAP)
    q = s.part('clasp', (0, 2.6, -3.0))
    q.part('clasp_a', (0, 0, 0), (0, 0, 45)).box(-.7, -.7, -.3, 1.4, 1.4, .6, BRASS)
    # ---- the bag on its frame
    b = body.part('bag', (0, 0, 2.1))
    for side, n in ((-1, 'r'), (1, 'l')):
        p = b.part(f'pole_{n}', (side * 3.7, 0, .7), (0, 0, side * -2))
        p.box(-.4, -2.6, -.4, .8, 14.0, .8, IRON)
        p.box(-.6, -3.2, -.6, 1.2, .9, 1.2, BRASS).box(-.6, 11.0, -.6, 1.2, .8, 1.2, BRASS)
    b.part('rail', (0, 11.0, .7)).box(-3.6, -.35, -.35, 7.2, .7, .7, IRON)
    b.part('main', (0, 1.2, .3)).box(-3.4, 0, 0, 6.8, 9.2, 3.9, BAG).box(-3.9, 3.2, .5, 7.8, 5.2, 2.9, BAG).box(-3.0, 8.6, .4, 6.0, 1.2, 3.1, LID)
    # the lid falls over the back in two bends
    lid = b.part('lid', (0, .8, .2), (-5, 0, 0)).box(-3.8, -.5, -.1, 7.6, 1.1, 4.4, LID)
    fall = lid.part('fall', (0, .2, 4.1), (8, 0, 0)).box(-3.8, -.4, -.1, 7.6, 3.6, .7, LID)
    fall.part('tongue', (0, 3.1, .02), (2, 0, 0)).box(-2.6, 0, -.1, 5.2, 1.2, .66, LID)
    for i, x in enumerate((-3.45, 2.65)): fall.part(f'corner{i}', (x, 2.5, -.2)).box(0, 0, 0, .8, .9, .95, BRASS)
    # two belts hold the lid down
    for side, n in ((-1, 'r'), (1, 'l')):
        k = b.part(f'belt_{n}', (side * 2.05, .4, 4.75), (3, 0, 0)).box(-.5, 0, -.1, 1.0, 7.6, .42, STRAP)
        buckle(k, f'buckle_{n}', 0, 5.4, .2)
        k.part(f'sway_end_{n}', (0, 7.4, .1), (6, 0, side * -4)).box(-.45, 0, -.1, .9, 1.5, .35, STRAP)
    # the pocket and the ember in its brass sun
    b.part('pocket', (0, 6.2, 4.0)).box(-1.5, 0, 0, 3.0, 3.4, 1.4, BAG).box(-1.75, -.3, -.1, 3.5, 1.3, 1.75, LID)
    h = b.part('sun', (0, 3.0, 5.3), (6, 0, 0))
    h.part('heart', (0, 0, 0), (0, 0, 45)).box(-.8, -.8, -.35, 1.6, 1.6, .9, ember)
    for i in range(8): h.part(f'ring{i}', (0, 0, 0), (0, 0, i * 45)).box(-.55, -1.55, -.3, 1.1, .5, .7, BRASS)
    for i in range(4): h.part(f'ray{i}', (0, 0, 0), (0, 0, i * 90 + 45)).box(-.25, -2.2, -.15, .5, .8, .4, OLD_BRASS)
    # ---- the bedroll: eight sides from two bars
    r = b.part('roll', (0, -1.5, 2.3))
    r.box(-4.6, -1.55, -.66, 9.2, 3.1, 1.32, wool).box(-4.59, -.66, -1.55, 9.18, 1.32, 3.1, wool)
    t = r.part('roll_turn', (0, 0, 0), (45, 0, 0))
    t.box(-4.58, -1.55, -.66, 9.16, 3.1, 1.32, wool).box(-4.57, -.66, -1.55, 9.14, 1.32, 3.1, wool)
    for side, n in ((-1, 'r'), (1, 'l')):
        for j, a in enumerate((0, 45)):
            r.part(f'tie_{n}{j}', (side * 3.0, 0, 0), (a, 0, 0)).box(-.45, -1.8, -.76, .9, 3.6, 1.52, STRAP).box(-.44, -.76, -1.8, .88, 1.52, 3.6, STRAP)
        buckle(r, f'tie_buckle_{n}', side * 3.0, 0, 1.75)
    # ---- what hangs on the sides
    c = b.part('maps', (-4.7, 1.2, 2.2), (0, 0, 5))
    c.box(-.75, 3.2, -.75, 1.5, 5.4, 1.5, LID).box(-.95, 3.0, -.95, 1.9, .6, 1.9, OLD_BRASS).box(-.95, 8.4, -.95, 1.9, .6, 1.9, OLD_BRASS)
    c.part('map_a', (-.1, 0, -.1), (0, 20, -4)).box(-.5, .2, -.5, 1.0, 3.2, 1.0, paper)
    c.part('map_b', (.25, 1.0, .3), (5, 0, 7)).box(-.35, .4, -.35, .7, 2.2, .7, paper)
    o = b.part('coil', (4.25, 8.4, 1.6), (0, 0, 0))
    for i in range(8): o.part(f'coil{i}', (0, 0, 0), (i * 45, 0, 0)).box(-.1, -1.9, -.8, .9, .7, 1.6, rope)
    l = b.part('sway_lamp', (4.6, 1.4, 2.6), (0, 0, -3))
    l.box(-.2, -.4, -.2, .4, 1.0, .4, OLD_BRASS)
    l.box(-.45, .5, -.45, .9, .4, .9, OLD_BRASS).box(-.95, .9, -.95, 1.9, .45, 1.9, BRASS)
    l.box(-.55, 1.35, -.55, 1.1, 1.7, 1.1, ember)
    for a in (-1, 1):
        for d in (-1, 1): l.box(a * .72 - .16, 1.3, d * .72 - .16, .32, 1.8, .32, BRASS)
    l.box(-.95, 3.05, -.95, 1.9, .45, 1.9, BRASS).box(-.5, 3.5, -.5, 1.0, .35, 1.0, OLD_BRASS)
    m.build()


if __name__ == '__main__':
    if len(sys.argv) > 1:
        from lanterns import save_icon, shrink
        i = Image.open(os.path.join(sys.argv[1], 'pack_icon.png')).convert('RGBA')
        i = i.crop(i.getbbox())
        k = 30 * 16 / max(i.size)             # a pixel is left for the outline on each side
        i = i.resize((round(i.width * k), round(i.height * k)), Image.NEAREST)
        o = Image.new('RGBA', (512, 512))
        o.paste(i, ((512 - i.width) // 2, (512 - i.height) // 2))
        save_icon('pack', *shrink(np.asarray(o), (30, 17, 14)))
    else:
        pack()
