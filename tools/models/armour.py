"""Armour in the same hands as the tools (see gear.py): icons 32x32 and the pictures worn on the body, 128x64, by the
game's own names. Leather is stitched hide (grey here, the game dyes it), chain is rings over cloth, iron is forged plate
with an ember seam, gold carries a sun, diamond is raw crystal in brass, netherite is black jagged plate, cracked violet.
Run: python3 tools/models/armour.py"""
import math, os
from gear import Icon, GOLD, NIGHT, VIOLET, EMBER, BRASS, CORD, CRYSTAL, S, OUT, rgb
from PIL import Image, ImageDraw
WORN = os.path.join(OUT, '..', 'models', 'armor')
B5 = BRASS + ['ecc87e']
HIDE = ['6e6e6e', '929292', 'b4b4b4', 'd2d2d2', 'f0f0f0']
IRON = ['272c36', '4a5463', '7a8798', 'b2bfce', 'eaf2f8']   # polished and bluish, so that it is never taken for stone
STRAP = ['2e1c12', '4d3020', '6f4a30', '94683f', 'b98a5a']
MAIL = ['33343c', '686e79', '8a919d', 'b4bbc6']
CLOTH = ['1d1a1e', '2b272c', '3a353b', '4a444b', '5c555c']
SHELL = ['14361e', '22552e', '37793f', '5ba356', '9ad484']
TIER = dict(leather=(HIDE, None), chainmail=(IRON, None), iron=(IRON, EMBER), golden=(GOLD, None), diamond=(CRYSTAL, None), netherite=(NIGHT, VIOLET), turtle=(SHELL, None), strap=(STRAP, None))


def both(pts, c): return pts + [(2 * c - x, y) for x, y in reversed(pts)]
def ring(x, y, r, n=12): return [(x + r * math.cos(k * 6.2832 / n), y + r * math.sin(k * 6.2832 / n)) for k in range(n)]
def seam(i, c, *pts): return i.line(c[0], 1.6, *pts).line(c[1], .9, *pts)


def sun(i, x, y, r):
    for k in range(8):
        a = k * .7854; i.poly(GOLD[4], (x + r * 1.6 * math.cos(a), y + r * 1.6 * math.sin(a)), (x + r * math.cos(a + .35), y + r * math.sin(a + .35)), (x + r * math.cos(a - .35), y + r * math.sin(a - .35)))
    i.poly(GOLD[0], *ring(x, y, r)).poly(EMBER[1], *ring(x, y, r * .72)).poly(EMBER[2], *ring(x - r * .1, y - r * .1, r * .36))


def crystal(i, a, b, w):
    """One raw crystal from a to b, light on its left or upper side."""
    dx, dy = b[0] - a[0], b[1] - a[1]; q = math.hypot(dx, dy) or 1; n = (-dy / q * w, dx / q * w)
    if n[0] + n[1] > 0: n = (-n[0], -n[1])
    m = (a[0] + dx * .45, a[1] + dy * .45); p, o = (m[0] + n[0], m[1] + n[1]), (m[0] - n[0], m[1] - n[1])
    i.poly(CRYSTAL[3], a, p, b, m).poly(CRYSTAL[1], a, o, b, m).line(CRYSTAL[4], .8, m, b)


def rings(i, pts):
    """Mail: a net of small linked rings that runs on over the edges of a face. On the body one sees through the holes."""
    m = Image.new('L', i.i.size, 0); ImageDraw.Draw(m).polygon([i.at(p) for p in pts], fill=255)
    t = Icon(True, (i.w, i.h)); ox, oy = i.org; worn = i.w > 32
    for y in range(int(min(p[1] for p in pts) + oy) - 1, int(max(p[1] for p in pts) + oy) + 2):
        for x in range(int(min(p[0] for p in pts) + ox) - 1, int(max(p[0] for p in pts) + ox) + 2):
            a, b = (x + y) % 4 == 0, (x - y) % 4 == 0      # two slanting threads of links, crossing
            if worn and x % 2 == 0 and (x + y) % 4 == 2: continue
            k = .9 + .14 * math.sin(x * .5 + math.sin(y * .3)); c = MAIL[3 if a and b else 2 if b else 1 if a else 0]
            c = '%02x%02x%02x' % tuple(int(min(255, q * k)) for q in rgb(c)); t.poly(c, (x, y), (x + .9, y), (x + .9, y + .9), (x, y + .9))
    clear = Image.new('RGBA', i.i.size, (0, 0, 0, 0)); i.i.paste(clear, (0, 0), m)
    i.i.paste(t.i, (0, 0), Image.composite(t.i.getchannel('A'), Image.new('L', i.i.size, 0), m)); i.d = ImageDraw.Draw(i.i)


def studs(i, *pts):
    for x, y in pts: i.poly(BRASS[1], (x, y), (x + 2, y), (x + 2, y + 2), (x, y + 2)).poly(BRASS[3], (x, y), (x + 1, y), (x + 1, y + 1), (x, y + 1))


def base(i, tier, pts, bevel=1.5, tone=.58):
    if tier == 'chainmail': rings(i, pts)
    elif tier == 'diamond': i.plate(B5, pts, bevel, .42)
    else: i.plate(TIER[tier][0], pts, bevel, tone)


# ---- icons
def helmet(t):
    i = Icon(True)
    i.poly('120e14', (7, 14), (25, 14), (24, 25), (8, 25))                     # the dark inside
    if t == 'leather': i.plate(HIDE, both([(5, 25), (4, 15), (8, 8), (16, 5)], 16)[:-1] + [(27, 25), (22, 25), (22, 17), (10, 17), (10, 25)], 1.6, .58); i.plate(HIDE, [(4, 14), (28, 14), (28, 18.6), (4, 18.6)], 1.2, .75)
    elif t == 'chainmail': rings(i, both([(5, 27), (4, 14), (8, 7), (16, 4.4)], 16)[:-1] + [(27, 27), (22, 27), (22.6, 18), (20, 14), (12, 14), (9.4, 18), (10, 27)]); i.plate(STRAP, [(5, 10.6), (27, 10.6), (27, 14.8), (5, 14.8)], 1, .6); studs(i, (9, 12), (15, 12), (21, 12))
    elif t == 'turtle':
        i.plate(SHELL, [(3, 23), (4, 14), (9, 7), (16, 5), (23, 7), (28, 14), (29, 23), (25, 26), (22, 19), (10, 19), (7, 26)], 1.8, .5)
        for x, y, r in ((16, 10.4, 4), (8.6, 14, 3), (23.4, 14, 3)): i.plate(SHELL, ring(x, y, r, 6), 1.2, .7)
    else:
        p = TIER[t][0] if t != 'diamond' else B5
        if t == 'golden':
            for x, y, h in ((7, 11, 7), (11.4, 9, 7.6), (16, 8.4, 8), (20.6, 9, 7.6), (25, 11, 7)): i.plate(GOLD, [(x - 2, y), (x + (x - 16) * .16, y - h), (x + 2, y)], 1, .7)
        if t == 'netherite':
            for s in (-1, 1): i.plate(NIGHT, [(16 + 9 * s, 13), (16 + 14 * s, 8), (16 + 13 * s, 2), (16 + 10.4 * s, 6), (16 + 6 * s, 8)], 1.2, .6)
        i.plate(p, [(4, 26), (4, 14), (8, 8), (16, 5.4), (24, 8), (28, 14), (28, 26), (23, 29), (21.6, 24), (22.6, 18), (16, 16.6), (9.4, 18), (10.4, 24), (9, 29)], 1.7, .58)
        if t == 'iron': i.plate(IRON, [(14, 4), (18, 4), (17.6, 22), (16, 24), (14.4, 22)], 1.1, .68); i.plate(IRON, [(5, 14), (27, 14), (27, 17.4), (5, 17.4)], 1, .5); seam(i, EMBER, (16, 6), (16, 13))
        if t == 'golden': i.plate(GOLD, [(4.4, 12), (27.6, 12), (27.6, 16), (4.4, 16)], 1, .75); sun(i, 16, 13.6, 3.2)
        if t == 'diamond':
            for a, b, w in (((7, 15), (4, 5), 2.2), ((11, 13), (10, 3), 2.4), ((16, 14), (16, .8), 3), ((21, 13), (22, 3), 2.4), ((25, 15), (28, 5), 2.2), ((6.4, 19), (6.4, 28), 1.6), ((25.6, 19), (25.6, 28), 1.6)): crystal(i, a, b, w)
            i.plate(B5, both([(5, 13), (11, 14), (16, 18)], 16)[:-1] + [(27, 17), (16, 22), (5, 17)], 1, .55)
        if t == 'netherite': i.plate(NIGHT, both([(5, 13), (12, 15), (16, 20)], 16)[:-1] + [(27, 18), (16, 25), (5, 18)], 1.2, .66); seam(i, VIOLET, (16, 7), (14.6, 10), (17, 13), (16, 17)); seam(i, VIOLET, (6, 20), (7.6, 25)); seam(i, VIOLET, (26, 20), (24.4, 25))
    if t != 'leather': i.save(t + '_helmet'); return
    i.save('leather_helmet', '3a3a3a'); i = Icon(True)
    for k in range(6): i.line(CORD[1], 1, (6 + k * 4, 14.6), (7.6 + k * 4, 18))
    i.plate(B5, ring(16, 10, 2.2, 8), .8); i.save('leather_helmet_overlay', None)


BODY = [(9, 3), (12, 7), (16, 8), (20, 7), (23, 3), (30, 6), (29, 14), (24.4, 14), (24.6, 24), (22, 29), (16, 30), (10, 29), (7.4, 24), (7.6, 14), (3, 14), (2, 6)]


def chestplate(t):
    i = Icon(True); p = TIER[t][0]; base(i, t, BODY, 1.7)
    if t == 'leather': i.plate(HIDE, [(8, 14), (16, 9), (15.4, 28.6), (10, 28)], 1.4, .66); i.plate(HIDE, [(2.4, 6), (9, 3.6), (9.6, 11), (3, 13)], 1.3, .72); i.plate(HIDE, [(29.6, 6), (23, 3.6), (22.4, 11), (29, 13)], 1.3, .6)
    elif t == 'chainmail':
        for s in (-1, 1): i.plate(STRAP, [(16 + 14 * s, 6), (16 + 7 * s, 3.4), (16 + 6.4 * s, 9), (16 + 13.4 * s, 11.6)], 1.2, .6); studs(i, (15 + 10 * s, 6))
        i.plate(STRAP, [(7.6, 21), (24.4, 21), (24.4, 24.4), (7.6, 24.4)], 1); i.plate(B5, [(14, 20.4), (18, 20.4), (18, 25), (14, 25)], 1)
    else:
        for s in (-1, 1):
            if t == 'iron':
                i.plate(IRON, [(16 + 14.4 * s, 7), (16 + 11 * s, 3), (16 + 6 * s, 4), (16 + 7 * s, 9), (16 + 14 * s, 10.6)], 1.3, .7); i.plate(IRON, [(16 + .6 * s, 10), (16 + 7 * s, 9.4), (16 + 8 * s, 15), (16 + 5 * s, 19.6), (16 + .6 * s, 18.6)], 1.5, .66)
            if t == 'golden': i.plate(GOLD, [(16 + 15 * s, 9), (16 + 14.6 * s, 4), (16 + 10 * s, 1.6), (16 + 5.6 * s, 4.4), (16 + 9 * s, 6), (16 + 9.6 * s, 10)], 1.3, .7); i.plate(GOLD, [(16 + 1 * s, 28.6), (16 + 7 * s, 26.8), (16 + 7.6 * s, 21), (16 + 1 * s, 23)], 1.2, .62)
            if t == 'diamond':
                for a, b, w in (((8, 9), (14.6, 1.4), 2.2), ((8, 10), (15.4, 8), 2), ((8, 11), (12.6, 14.6), 1.7)): crystal(i, (16 + a[0] * s, a[1]), (16 + b[0] * s, b[1]), w)
                crystal(i, (16 + 2 * s, 23), (16 + 6.6 * s, 11), 2.4); crystal(i, (16 + 2 * s, 23), (16 + 6 * s, 28.6), 1.7)
            if t == 'netherite': i.plate(NIGHT, [(16 + 12 * s, 1), (16 + 6 * s, 4), (16 + 7 * s, 10), (16 + 12 * s, 9), (16 + 15 * s, 13), (16 + 15.4 * s, 6)], 1.3, .66); i.plate(NIGHT, [(16, 12), (16 + 6 * s, 9.6), (16 + 9 * s, 14), (16 + 6 * s, 17), (16 + 8.6 * s, 21), (16 + 4 * s, 22), (16, 27)], 1.5, .6)
        if t == 'iron':
            for y in (21, 24.6): i.line(IRON[0], 1, (8, y), (16, y + 1.4), (24, y))
            seam(i, EMBER, (16, 9.6), (16, 19)); i.poly(EMBER[1], *ring(16, 14, 2, 4)).poly(EMBER[2], *ring(16, 14, 1, 4))
        if t == 'golden': sun(i, 16, 15.6, 4)
        if t == 'diamond': crystal(i, (16, 27), (16, 9), 2.8); i.plate(B5, [(8, 21), (16, 23), (24, 21), (24, 24), (16, 26.4), (8, 24)], 1)
        if t == 'netherite': seam(i, VIOLET, (16, 12), (14.6, 16), (17.4, 20), (16, 25)); seam(i, VIOLET, (14.6, 16), (10.6, 13.6)); seam(i, VIOLET, (17.4, 20), (21, 18.6))
    if t != 'leather': i.save(t + '_chestplate'); return
    i.save('leather_chestplate', '3a3a3a'); i = Icon(True)
    for k in range(5): i.line(CORD[1], 1, (13.6, 12 + k * 3.4), (18, 13.4 + k * 3.4)); i.line(CORD[0], .8, (18, 12 + k * 3.4), (13.6, 13.4 + k * 3.4))
    i.plate(STRAP, [(7.6, 23), (24.4, 23), (24, 26), (8, 26)], 1); i.save('leather_chestplate_overlay', None)


def leggings(t):
    i = Icon(True); base(i, t, [(6, 3), (26, 3), (27, 16), (26, 29), (18.6, 29), (18, 14), (16, 12), (14, 14), (13.4, 29), (6, 29), (5, 16)], 1.6)
    for s in (-1, 1):
        q = lambda *pts: [(16 + x * s, y) for x, y in pts]
        if t == 'leather': i.plate(HIDE, q((3, 18), (10, 18), (9.6, 24), (3, 24)), 1.2, .74)
        if t == 'chainmail': i.plate(STRAP, q((3, 17), (10, 17), (9, 22.6), (4, 22.6)), 1.4, .62)
        if t == 'iron': i.plate(IRON, q((1, 7), (10.4, 7), (10.6, 15), (2.4, 14)), 1.4, .7); i.plate(IRON, q((2.6, 17.4), (6.4, 15.4), (10.6, 17.4), (6.4, 22.6)), 1.4, .7); i.line(EMBER[1], .9, *q((6.4, 17), (6.4, 21)))
        if t == 'golden': i.plate(GOLD, q((1.6, 7), (10.4, 7), (11.6, 14), (6.4, 17), (2.4, 13)), 1.4, .7); i.plate(GOLD, ring(16 + 6.4 * s, 20.4, 3.2, 10), 1.1, .72); i.poly(EMBER[1], *ring(16 + 6.4 * s, 20.4, 1.2, 6))
        if t == 'diamond': crystal(i, (16 + 6.6 * s, 6), (16 + 7 * s, 18), 2.8); crystal(i, (16 + 6.2 * s, 28.6), (16 + 6.4 * s, 17), 2.2)
        if t == 'netherite': i.plate(NIGHT, q((1, 7), (11, 6), (12.6, 13), (9, 12), (7, 17), (2.6, 13)), 1.3, .66); i.plate(NIGHT, q((3, 18), (6, 16), (12, 18.6), (9, 24), (4, 23)), 1.4, .62); i.line(VIOLET[1], .9, *q((6, 18), (7.6, 20), (6.4, 23)))
    if t in ('chainmail', 'diamond', 'iron', 'golden', 'netherite'):
        i.plate(TIER[t][0] if t in ('golden', 'netherite') else STRAP if t != 'diamond' else B5, [(5.6, 2.6), (26.4, 2.6), (26.4, 7), (5.6, 7)], 1.1, .5)
        if t == 'golden': sun(i, 16, 5, 2.4)
        elif t == 'netherite': i.poly(VIOLET[1], *ring(16, 4.8, 2, 4)).poly(VIOLET[2], *ring(16, 4.4, .9, 4))
        else: i.plate(B5 if t != 'diamond' else CRYSTAL, [(13.6, 2.2), (18.4, 2.2), (18.4, 7.6), (13.6, 7.6)], 1.1)
    if t != 'leather': i.save(t + '_leggings'); return
    i.save('leather_leggings', '3a3a3a'); i = Icon(True); i.plate(STRAP, [(6, 3), (26, 3), (26.4, 7), (5.6, 7)], 1); i.plate(B5, [(14, 2.6), (18, 2.6), (18, 7.4), (14, 7.4)], 1)
    for x in (7, 19.6):
        for k in range(3): i.line(CORD[1], .9, (x + k * 2, 18.4), (x + k * 2, 20))
    i.save('leather_leggings_overlay', None)


def boots(t):
    i = Icon(True)
    for s in (-1, 1):
        q = lambda *pts: [(16 + x * s, y) for x, y in pts]
        base(i, t, q((3, 6), (10, 6), (10.6, 19), (14.4, 22), (14.4, 27.6), (3, 27.6)), 1.5)
        if t == 'leather': i.plate(HIDE, q((2.4, 5), (10.8, 5), (11, 10), (2.4, 10)), 1.4, .78)
        if t == 'chainmail': i.plate(STRAP, q((3, 21), (9, 20), (14.6, 22.6), (14.6, 27.6), (3, 27.6)), 1.4, .56)
        if t == 'iron': i.plate(IRON, q((2.4, 5), (10.8, 5), (10.4, 9.6), (2.8, 9.6)), 1.1, .7); i.line(IRON[0], .9, *q((9, 21), (14, 23.6))); i.line(IRON[0], .9, *q((6, 22), (11.4, 27))); i.line(EMBER[1], .9, *q((6.8, 11), (6.8, 18)))
        if t == 'golden': i.plate(GOLD, q((2.4, 9), (3, 4.6), (7, 7), (11, 2.6), (11.6, 9)), 1.1, .7); i.plate(GOLD, q((9, 22), (13.6, 20.6), (15.6, 17.6), (15, 24), (13, 27.6), (8, 27.6)), 1.2, .68); i.poly(EMBER[1], *ring(16 + 6.8 * s, 14, 1.6, 6))
        if t == 'diamond': crystal(i, (16 + 6.6 * s, 19), (16 + 7.4 * s, 3.4), 2.6); crystal(i, (16 + 5 * s, 24.4), (16 + 15 * s, 24.6), 2.4)
        if t == 'netherite': i.plate(NIGHT, q((2.4, 9.6), (3, 5), (7, 7), (13, 2), (11, 10)), 1.2, .66); i.plate(NIGHT, q((5, 21), (10, 20), (15.6, 24), (14.6, 27.6), (5, 27.6)), 1.4, .62); i.line(VIOLET[1], .9, *q((6, 11), (7.6, 14), (6, 17), (8, 20)))
    if t != 'leather': i.save(t + '_boots'); return
    i.save('leather_boots', '3a3a3a'); i = Icon(True)
    for s in (-1, 1): i.plate(STRAP, [(16 + x * s, y) for x, y in ((3, 25), (14.4, 25), (14.4, 27.6), (3, 27.6))], 1); i.line(CORD[1], 1, (16 + 3.4 * s, 13), (16 + 10 * s, 16)); i.line(CORD[1], 1, (16 + 3.4 * s, 16), (16 + 10 * s, 13))
    i.save('leather_boots_overlay', None)


# ---- worn: every face of every limb gets its own little drawing, in the units of the game's 64x32 sheet, twice as fine
class Sheet(Icon):
    def __init__(self): super().__init__(True, (128, 64))

    def on(self, box, face):
        """Draws on one face from here on; whatever sticks out is cut off by done()."""
        u, v, w, h, d = box
        x, y, W, H = dict(right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h), top=(u + d, v, w, d), bottom=(u + d + w, v, w, d))[face]
        self.keep = self.i.copy(); self.org, self.rect = (x * 2, y * 2), (x * 2 * S, y * 2 * S, (x + W) * 2 * S, (y + H) * 2 * S); self.W, self.H = W * 2, H * 2
        return self

    def done(self):
        cut = self.i.crop(self.rect); self.i = self.keep; self.i.paste(cut, self.rect[:2]); self.d = ImageDraw.Draw(self.i)


HEAD, HAT, TORSO, ARM, LEG = (0, 0, 8, 8, 8), (32, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)
AROUND = ('right', 'front', 'left', 'back')


def bands(i, t, y0, y1, n, edge=0.):
    """A face covered by n overlapping plates between y0 and y1; the outline of the lowest one depends on the tier."""
    W = i.W; step = (y1 - y0) / n
    if t == 'chainmail': rings(i, [(-1, y0), (W + 1, y0), (W + 1, y1), (-1, y1)]); return
    if t == 'iron' and n > 2: n -= 1; step = (y1 - y0) / n
    for k in reversed(range(n)):
        a, b = y0 + k * step - .6, y0 + (k + 1) * step
        low = dict(leather=[(W + 1, b), (W * .7, b + .6), (W * .3, b - .3), (-1, b)], iron=[(W + 1, b), (-1, b)], strap=[(W + 1, b), (W / 2, b + 1), (-1, b)], golden=[(W + 1, b - 1), (W / 2, b + 1), (-1, b - 1)],
                   netherite=[(W + 1, b + 1), (W * .75, b - 1.4), (W / 2, b + 1.2), (W * .25, b - 1.4), (-1, b + 1)], turtle=[(W + 1, b), (-1, b)], diamond=[(W + 1, b), (-1, b)])[t]
        base(i, t, [(-1, a), (W + 1, a)] + low, 1.1 if t == 'iron' else 1.3, .64 - .04 * k)
    if t == 'iron' and y1 - y0 > 7:                # a streak of light over the polish, dark gaps, brass rivets
        i.line(IRON[4], 1.2, (W * .3, y0 + 1), (W * .3 - 2, y0 + 5)); studs(i, (.6, y1 - 3), (W - 2.6, y1 - 3))
        for k in range(1, n): i.line(IRON[0], .9, (-1, y0 + k * step), (W + 1, y0 + k * step))
    if t == 'diamond':
        n = max(2, round(W / 4))
        for k in range(n):
            x = (k + .5) * W / n; crystal(i, (x, y0 + .4), (x + (-.7 if k % 2 else .7), y1 + 1.2 - (k % 2) * 2), W / n * .52)
        i.plate(B5, [(-1, y0 - 1), (W + 1, y0 - 1), (W + 1, y0 + 1.4), (-1, y0 + 1.4)], 1, .5)


def worn(t):
    c = TIER[t][1]; i = Sheet()
    # helmet
    i.on(HEAD, 'top'); bands(i, t, 0, 16, 2)
    if t == 'iron': i.plate(IRON, [(6, -1), (10, -1), (10, 17), (6, 17)], 1.1, .72); seam(i, EMBER, (8, 3), (8, 14))
    if t == 'golden': sun(i, 8, 8, 3.6)
    if t == 'netherite': seam(i, VIOLET, (8, 0), (6.4, 5), (9.6, 9), (8, 16))
    i.done()
    for f in ('right', 'left', 'back'): i.on(HEAD, f); bands(i, t, 0, dict(leather=9, turtle=9).get(t, 14 if f == 'back' else 12), 3); i.done()
    i.on(HEAD, 'front'); W = 16
    cheeks = [[(-1, 4), (3.4, 4), (3.4 if t != 'netherite' else 4.8, 11), (2.2, 15), (-1, 15)], [(17, 4), (12.6, 4), (12.6 if t != 'netherite' else 11.2, 11), (13.8, 15), (17, 15)]]
    if t not in ('leather', 'turtle'):
        for q in cheeks: base(i, t, q, 1.1, .54)
        if t == 'diamond': crystal(i, (1.4, 5), (1.8, 15), 1.5); crystal(i, (14.6, 5), (14.2, 15), 1.5)
    bands(i, t, 0, 5, 1)
    if t == 'iron': i.plate(IRON, [(6.6, -1), (9.4, -1), (9.2, 10), (8, 11.4), (6.8, 10)], 1, .72); i.line(EMBER[1], .9, (8, 0), (8, 5))
    if t == 'golden': sun(i, 8, 3, 2.6)
    if t == 'diamond': crystal(i, (8, 9), (8, -1), 2.4)
    if t == 'netherite': i.plate(NIGHT, [(-1, 2), (5, 4), (8, 9.6), (11, 4), (17, 2), (17, 6), (12, 6.6), (8, 12), (4, 6.6), (-1, 6)], 1, .68); i.poly(VIOLET[1], *ring(8, 3, 1.7, 4)).poly(VIOLET[2], *ring(8, 2.6, .8, 4))
    
    i.done()
    # the hat layer stands a little off the head: a rim, rays, crystals, horns
    for f in AROUND:
        i.on(HAT, f)
        if t == 'leather': i.plate(HIDE, [(-1, 5), (17, 5), (17, 9), (-1, 9)], 1.2, .78)
        if t == 'iron': i.plate(IRON, [(-1, 4), (17, 4), (17, 6.4), (-1, 6.4)], .9, .7); studs(i, (1, 4), (13, 4))
        if t == 'chainmail': i.plate(STRAP, [(-1, 3), (17, 3), (17, 6.4), (-1, 6.4)], 1, .6); studs(i, (2, 4), (7, 4), (12, 4))
        if t == 'golden':
            for k in range(4): i.plate(GOLD, [(k * 4, 5), (k * 4 + 2, 0), (k * 4 + 4, 5)], .8, .75)
            i.plate(GOLD, [(-1, 4.4), (17, 4.4), (17, 6.6), (-1, 6.6)], .9, .7)
        if t == 'diamond':
            for k in range(4): crystal(i, (k * 4 + 2, 6), (k * 4 + 2 + (.8 if k % 2 else -.8), 0 if k % 2 else 1.6), 1.4)
        if t == 'netherite' and f in ('right', 'left'): i.plate(NIGHT, [(5, 9), (4, 4), (7, 0), (9, 0), (12, 4), (11, 9), (8, 12)], 1.3, .7); seam(i, VIOLET, (8, 2), (7.4, 6), (8.4, 9.6))
        i.done()
    if t == 'turtle': i.save('turtle_layer_1', None, 5, WORN); return
    # chest and arms
    for f in ('right', 'left'): i.on(TORSO, f); bands(i, t, 1, 20, 4); i.done()
    i.on(TORSO, 'top'); bands(i, t, 0, 8, 1); i.done()
    i.on(TORSO, 'back'); bands(i, t, 0, 21, 4)
    if c: seam(i, c, (8, 2), (7.2, 8), (8.8, 13), (8, 19))
    if t == 'golden': sun(i, 8, 8, 2.8)
    i.done()
    i.on(TORSO, 'front'); chest = [(-1, -1), (3.4, -1), (5, 2.6), (11, 2.6), (12.6, -1), (17, -1), (17, 19), (12, 22.6), (4, 22.6), (-1, 19)]
    base(i, t, chest, 1.5, .5)
    if t in ('iron', 'golden', 'netherite'):
        p = TIER[t][0]
        for s in (-1, 1): i.plate(p, [(8 + .3 * s, 4.4), (8 + 7.6 * s, 2.6), (8 + 8.4 * s, 9), (8 + 4 * s, 13), (8 + .3 * s, 12)], 1.3, .68)
        for y in (15, 18): i.line(p[0], .9, (-1, y), (8, y + (1.4 if t != 'golden' else -1.4)), (17, y))
    if t == 'iron': i.line(IRON[4], 1.2, (4.4, 5), (3, 9.4)); studs(i, (1, 12), (13, 12), (3, 18.6), (11, 18.6)); seam(i, EMBER, (8, 3.6), (8, 13)); i.poly(EMBER[1], *ring(8, 7.6, 1.8, 4)).poly(EMBER[2], *ring(8, 7.6, .9, 4))
    if t == 'golden': sun(i, 8, 8, 3.2)
    if t == 'netherite': seam(i, VIOLET, (8, 4), (6.8, 8), (9.4, 12), (8, 17)); seam(i, VIOLET, (6.8, 8), (3, 6)); seam(i, VIOLET, (9.4, 12), (13, 10.6))
    if t == 'diamond':
        for s in (-1, 1): crystal(i, (8 + 1.6 * s, 17), (8 + 6 * s, 4), 2.4); crystal(i, (8 + 2 * s, 17), (8 + 6.4 * s, 21.6), 1.6)
        crystal(i, (8, 20), (8, 4), 2.5); i.plate(B5, [(-1, 15), (8, 17), (17, 15), (17, 17.4), (8, 19.6), (-1, 17.4)], .9)
    if t == 'leather': i.plate(HIDE, [(1, 5), (7, 3), (7, 21), (1, 19)], 1.2, .64); i.plate(HIDE, [(15, 5), (9, 3), (9, 21), (15, 19)], 1.2, .58)
    if t == 'chainmail': i.plate(STRAP, [(-1, 15.4), (17, 15.4), (17, 18), (-1, 18)], .9); i.plate(B5, [(6.4, 14.8), (9.6, 14.8), (9.6, 18.6), (6.4, 18.6)], .9)
    i.done()
    i.on(ARM, 'top'); bands(i, 'strap' if t == 'chainmail' else t, 0, 8, 1); i.done()
    for f in AROUND:
        i.on(ARM, f); bands(i, t, 5, 13 if t in ('chainmail', 'netherite') else 11, 2 if t != 'diamond' else 1)
        if t == 'diamond': crystal(i, (2, 7), (1.4, -1), 1.8); crystal(i, (6, 7), (6.6, 0), 1.8)
        else: bands(i, 'strap' if t == 'chainmail' else t, 0, 6, 1)
        if t == 'golden': i.poly(EMBER[1], *ring(4, 3, 1.2, 6))
        if c and f in ('right', 'left', 'front'): i.line(c[1], .9, (4, 1), (4.6, 3), (4, 5))
        i.done()
    # boots
    for f in AROUND:
        i.on(LEG, f); bands(i, t, 14, 24.6, 3 if t != 'diamond' else 1); 
        i.plate(STRAP if t == 'chainmail' else TIER[t][0] if t != 'diamond' else B5, [(-1, 13), (9, 13), (9, 16), (-1, 16)], 1, .7)
        if t == 'chainmail': i.plate(STRAP, [(-1, 20), (9, 20), (9, 25), (-1, 25)], 1.2, .55)
        if t == 'iron': studs(i, (1, 17), (5, 17))
        if f == 'front' and t in ('iron', 'netherite'): i.line(c[1], .9, (4, 17), (4.4, 20), (4, 22))
        if f == 'front' and t == 'golden': i.poly(EMBER[1], *ring(4, 18.6, 1.3, 6))
        i.done()
    i.on(LEG, 'bottom'); bands(i, t, 0, 8, 1); i.done()
    name = t.replace('golden', 'gold'); i.save(name + '_layer_1', None, 5, WORN)
    # leggings: belt and legs, on the second sheet
    i = Sheet(); belt = STRAP if t in ('leather', 'chainmail', 'iron') else B5 if t == 'diamond' else TIER[t][0]
    for f in AROUND:
        i.on(TORSO, f); bands(i, t, 17, 24.6, 1)
        if t != 'leather': i.plate(belt, [(-1, 15), (17, 15), (17, 18.6), (-1, 18.6)], 1)
        if f == 'front' and t != 'leather':
            if t == 'golden': sun(i, 8, 17, 2.2)
            else: i.plate(NIGHT if t == 'netherite' else CRYSTAL if t == 'diamond' else B5, [(6.2, 14.4), (9.8, 14.4), (9.8, 19.4), (6.2, 19.4)], 1, .65)
            if t == 'netherite': i.poly(VIOLET[1], *ring(8, 17, 1.5, 4))
        i.done()
        i.on(LEG, f); bands(i, t, 0, 19, 4 if t != 'diamond' else 1)
        if f == 'front':
            if t == 'diamond': crystal(i, (4, 17), (4, 9), 2.2)
            else: i.plate(STRAP if t == 'chainmail' else TIER[t][0], [(1, 9), (4, 7), (7, 9), (6.4, 13), (4, 14.6), (1.6, 13)], 1.1, .72)
            if t in ('iron', 'golden'): i.poly(EMBER[1], *ring(4, 10.6, 1.2, 4))
            if t == 'netherite': i.poly(VIOLET[1], *ring(4, 10.6, 1.4, 4))
        i.done()
    i.save(name + '_layer_2', None, 5, WORN)
    if t != 'leather': return
    for layer in (1, 2):                           # what the dye does not touch: cord, belt, buckle, soles
        i = Sheet(); strap = STRAP
        for f in AROUND:
            i.on(TORSO, f); i.plate(strap, [(-1, 16), (17, 16), (17, 18.6), (-1, 18.6)], .9)
            if f == 'front':
                i.plate(B5, [(6.4, 15.4), (9.6, 15.4), (9.6, 19.2), (6.4, 19.2)], .9)
                if layer == 1:
                    for k in range(4): i.line(CORD[1], .9, (6, 4 + k * 2.8), (10, 5.4 + k * 2.8)); i.line(CORD[0], .7, (10, 4 + k * 2.8), (6, 5.4 + k * 2.8))
            i.done()
            if layer == 1:
                i.on(LEG, f); i.plate(strap, [(-1, 22), (9, 22), (9, 25), (-1, 25)], 1); i.done()
                i.on(HAT, f)
                for k in range(4): i.line(CORD[1], .9, (1.4 + k * 4, 5.4), (2.6 + k * 4, 8.6))
                i.done()
                i.on(ARM, f); i.line(CORD[1], .9, (-1, 9), (9, 9)); i.done()
        i.save('leather_layer_%d_overlay' % layer, None, 5, WORN)


if __name__ == '__main__':
    for t in list(TIER)[:-1]:
        if t != 'turtle':
            for f in (chestplate, leggings, boots): f(t)
        helmet(t); worn(t)
