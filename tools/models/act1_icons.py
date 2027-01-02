"""The pictures of act 1's screen, 32x32 each in one strip: three skills (hide, dash, cool), the bag, the lamp of the light budget."""
import math, os
from PIL import Image, ImageDraw
S = 8; N = 32
P = dict(k='#120b1e', d='#2b1d44', v='#5a3f8c', l='#8e6cc8', p='#c3a8f0', w='#efe6ff', a='#f0c060', o='#c07a38', b='#4a3328', c='#73523c', e='#a07a58')
def new():
    im = Image.new('RGBA', (N * S, N * S)); return im, ImageDraw.Draw(im)
def done(im):
    """Down to pixels with hard edges, then a dark outline."""
    s = im.resize((N, N), Image.BOX); q = Image.new('RGBA', (N, N)); cols = [tuple(int(v[i:i + 2], 16) for i in (1, 3, 5)) for v in P.values()]
    for y in range(N):
        for x in range(N):
            r, g, b, a = s.getpixel((x, y))
            if a > 120: q.putpixel((x, y), min(cols, key=lambda c: (c[0] - r) ** 2 + (c[1] - g) ** 2 + (c[2] - b) ** 2) + (255,))
    o = q.copy()
    for y in range(N):
        for x in range(N):
            if q.getpixel((x, y))[3] == 0 and any(0 <= x + i < N and 0 <= y + j < N and q.getpixel((x + i, y + j))[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))): o.putpixel((x, y), (18, 11, 30, 255))
    return o
def poly(d, c, *pts): d.polygon([(x * S, y * S) for x, y in pts], fill=P[c])
def ell(d, c, x0, y0, x1, y1): d.ellipse([x0 * S, y0 * S, x1 * S, y1 * S], fill=P[c])
def rect(d, c, x0, y0, x1, y1): d.rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], fill=P[c])

def hide():
    # a hooded one, dissolving downwards
    im, d = new()
    poly(d, 'v', (16, 2), (22, 5), (25, 12), (26, 21), (6, 21), (7, 12), (10, 5))
    poly(d, 'l', (16, 2), (10, 5), (7, 12), (6, 21), (10, 21), (11, 12), (13, 6))
    ell(d, 'k', 10.5, 7, 21.5, 19)
    rect(d, 'p', 12, 12, 15, 14); rect(d, 'p', 17, 12, 20, 14)
    for x, y, w in ((6, 22, 3), (11, 22, 4), (17, 22, 3), (22, 22, 4), (8, 25, 2), (14, 25, 3), (20, 25, 2), (11, 28, 2), (18, 28, 1), (24, 26, 1)): rect(d, 'v' if y < 25 else 'd' if y > 27 else 'v', x, y, x + w, y + 2)
    return done(im)

def dash():
    # a cat-thin shadow stretched by its own speed
    im, d = new()
    for y, x0, x1, c in ((8, 3, 14, 'v'), (13, 1, 12, 'l'), (18, 4, 13, 'v'), (23, 2, 11, 'd')): poly(d, c, (x0, y + .9), (x1, y), (x1, y + 2))
    poly(d, 'l', (12, 7), (20, 4), (29, 16), (20, 28), (12, 25), (19, 16))
    poly(d, 'p', (20, 4), (29, 16), (20, 28), (24, 16))
    return done(im)

def cool():
    # a drop of night with a moon in it
    im, d = new()
    poly(d, 'v', (16, 2), (23, 12), (9, 12)); ell(d, 'v', 6, 9, 26, 29)
    poly(d, 'l', (16, 2), (9, 12), (12, 12)); ell(d, 'l', 6, 10, 14, 27); ell(d, 'd', 9, 11, 25, 28)
    ell(d, 'w', 11, 14, 22, 25); ell(d, 'd', 14, 12, 24, 22)
    rect(d, 'p', 19, 22, 21, 24)
    return done(im)

def bag():
    im, d = new()
    d.arc([11 * S, 1 * S, 21 * S, 11 * S], 180, 360, fill=P['e'], width=int(1.8 * S))
    d.rounded_rectangle([6 * S, 6 * S, 26 * S, 29 * S], 5 * S, fill=P['c'])
    d.rounded_rectangle([6 * S, 6 * S, 12 * S, 29 * S], 4 * S, fill=P['e'])
    d.rounded_rectangle([7 * S, 5 * S, 25 * S, 15 * S], 4 * S, fill=P['e']); rect(d, 'b', 7, 15, 25, 16)
    d.rounded_rectangle([10 * S, 18 * S, 22 * S, 27 * S], 2 * S, fill=P['b']); d.rounded_rectangle([11 * S, 19 * S, 21 * S, 26 * S], 2 * S, fill=P['c'])
    rect(d, 'a', 14.5, 13, 17.5, 18); rect(d, 'o', 15.5, 15, 16.5, 17)
    rect(d, 'v', 3, 17, 6, 26); rect(d, 'l', 3, 17, 4, 26); rect(d, 'v', 26, 17, 29, 26)
    return done(im)

def light():
    im, d = new()
    for i in range(8):
        a = i * math.pi / 4; c, s = math.cos(a), math.sin(a)
        poly(d, 'a', (16 + c * 15, 16 + s * 15), (16 + c * 9 - s * 2.4, 16 + s * 9 + c * 2.4), (16 + c * 9 + s * 2.4, 16 + s * 9 - c * 2.4))
    ell(d, 'o', 8, 8, 24, 24); ell(d, 'a', 8, 8, 22.5, 22.5); ell(d, 'w', 10.5, 10.5, 17, 17)
    return done(im)

strip = Image.new('RGBA', (N * 5, N))
for i, f in enumerate((hide, dash, cool, bag, light)): strip.paste(f(), (i * N, 0))
strip.save(os.path.join(os.path.dirname(__file__), '../../mod/src/main/resources/assets/fadedworld/textures/gui/act1/icons.png'))
bg = Image.new('RGBA', strip.size, '#21172f'); bg.alpha_composite(strip); bg.resize((N * 5 * 8, N * 8), 0).save('/tmp/icons.png')
