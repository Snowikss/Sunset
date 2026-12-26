"""Small drawn icons for the cards of the quiet place (textures/gui/quiet_icons.png, 8 x 3 cells of 32 px).
SPOILERS: play first. The order of cells is QuietIcons in game/QuietCards. Run: python3 tools/gui/quiet_icons.py"""
import math, os
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mod/src/main/resources/assets/fadedworld/textures/gui/quiet_icons.png')
S = 256
PALE, BLUE, DEEP = (232, 242, 255, 255), (142, 182, 240, 255), (62, 88, 150, 255)
ROSE, WINE, GOLD, EMBER = (238, 178, 214, 255), (164, 82, 140, 255), (255, 214, 130, 255), (236, 132, 60, 255)
DARK, NONE = (16, 18, 32, 255), (0, 0, 0, 0)


def p(cx, cy, r, a): return cx + r * math.sin(math.radians(a)), cy - r * math.cos(math.radians(a))


def shard(d, x, y, w, h, tilt, a, b):
    t = math.radians(tilt)
    turn = lambda u, v: (x + u * math.cos(t) - v * math.sin(t), y + u * math.sin(t) + v * math.cos(t))
    d.polygon([turn(0, -h), turn(w, -h * .25), turn(w * .6, h * .8), turn(-w * .5, h), turn(-w, -h * .1)], fill=a)
    d.polygon([turn(0, -h), turn(w, -h * .25), turn(w * .1, h * .1)], fill=b)


def shards(d):
    shard(d, 92, 150, 34, 74, -16, DEEP, BLUE); shard(d, 176, 162, 28, 60, 18, DEEP, BLUE); shard(d, 134, 128, 40, 98, 2, BLUE, PALE)


def mask(d):
    d.pieslice((40, 30, 216, 250), 180, 360, fill=DEEP); d.polygon([(40, 140), (216, 140), (236, 232), (20, 232)], fill=DEEP)
    d.ellipse((74, 76, 182, 212), fill=DARK); d.arc((74, 76, 182, 212), 180, 360, fill=BLUE, width=12)
    for x in (108, 148): d.arc((x - 18, 116, x + 18, 152), 20, 160, fill=PALE, width=10)


def mend(d):
    d.polygon([(52, 60), (128, 34), (204, 60), (196, 156), (128, 226), (60, 156)], fill=DEEP)
    d.polygon([(74, 76), (128, 58), (182, 76), (176, 148), (128, 198), (80, 148)], fill=BLUE)
    d.line([(96, 126), (120, 152), (164, 96)], fill=PALE, width=20, joint='curve')


def forget(d):
    d.ellipse((36, 48, 220, 208), fill=DEEP); d.ellipse((58, 68, 198, 188), fill=BLUE)
    d.arc((92, 90, 164, 162), 200, 480, fill=PALE, width=14)
    d.line([(44, 218), (212, 38)], fill=DARK, width=34); d.line([(44, 218), (212, 38)], fill=PALE, width=14)


def calm(d):
    d.ellipse((44, 40, 208, 204), fill=PALE); d.ellipse((88, 24, 236, 172), fill=NONE)
    for x, y, r in ((176, 84, 14), (208, 132, 9), (150, 138, 8)): d.polygon([p(x, y, r * (2 if i % 2 == 0 else .7), i * 45) for i in range(8)], fill=BLUE)


def ray(d):
    for a in range(0, 360, 45): d.polygon([p(128, 128, 110 if a % 90 == 0 else 84, a), p(128, 128, 40, a + 14), p(128, 128, 40, a - 14)], fill=GOLD)
    d.ellipse((84, 84, 172, 172), fill=PALE)


def way(d):
    d.ellipse((30, 30, 226, 226), fill=DEEP); d.ellipse((50, 50, 206, 206), fill=DARK)
    d.polygon([p(128, 128, 78, 35), p(128, 128, 24, 125), p(128, 128, 24, 305)], fill=PALE); d.polygon([p(128, 128, 78, 215), p(128, 128, 24, 125), p(128, 128, 24, 305)], fill=BLUE)


def key(d):
    d.ellipse((60, 24, 176, 140), fill=GOLD); d.ellipse((90, 54, 146, 110), fill=NONE)
    d.rectangle((106, 130, 130, 236), fill=GOLD); d.rectangle((130, 172, 172, 192), fill=GOLD); d.rectangle((130, 212, 184, 232), fill=GOLD)


def fear(d):
    d.ellipse((44, 28, 212, 180), fill=ROSE); d.rectangle((84, 160, 172, 226), fill=ROSE)
    d.ellipse((70, 80, 118, 136), fill=DARK); d.ellipse((138, 80, 186, 136), fill=DARK); d.polygon([(128, 138), (114, 168), (142, 168)], fill=DARK)
    for x in (106, 128, 150): d.line([(x, 190), (x, 226)], fill=DARK, width=9)


def swirl(d, c, w=22):
    pts = [p(128, 128, 14 + a * .155, a) for a in range(0, 620, 8)]
    d.line(pts, fill=c, width=w, joint='curve')


def growth(d): swirl(d, WINE, 34); swirl(d, ROSE, 14)


def tired(d):
    d.polygon([(76, 28), (180, 28), (180, 60), (142, 128), (180, 196), (180, 228), (76, 228), (76, 196), (114, 128), (76, 60)], fill=WINE)
    d.polygon([(96, 66), (160, 66), (128, 118)], fill=ROSE); d.polygon([(92, 212), (164, 212), (128, 166)], fill=ROSE)


def sparks(d):
    d.polygon([(128, 22), (188, 120), (200, 170), (128, 236), (56, 170), (76, 104), (104, 126)], fill=EMBER); d.polygon([(130, 110), (164, 172), (128, 220), (92, 172)], fill=GOLD)
    d.line([(200, 40), (240, 40)], fill=ROSE, width=18)


def dim(d):
    d.ellipse((62, 62, 194, 194), fill=EMBER); d.ellipse((92, 40, 232, 180), fill=WINE); d.ellipse((108, 48, 240, 172), fill=DARK)
    for a in (180, 225, 270): d.line([p(128, 128, 84, a), p(128, 128, 112, a)], fill=GOLD, width=16)


def heart(d, c): d.ellipse((34, 48, 138, 152), fill=c); d.ellipse((118, 48, 222, 152), fill=c); d.polygon([(44, 128), (212, 128), (128, 226)], fill=c)


def shy(d): heart(d, ROSE); d.line([(140, 44), (112, 98), (146, 130), (118, 176), (130, 230)], fill=DARK, width=18, joint='curve')


def deep(d):
    swirl(d, WINE, 40); d.ellipse((76, 76, 180, 180), fill=ROSE); d.ellipse((98, 100, 122, 130), fill=DARK); d.ellipse((134, 100, 158, 130), fill=DARK); d.rectangle((104, 146, 152, 158), fill=DARK)


def clock(d):
    d.ellipse((28, 28, 228, 228), fill=DEEP); d.ellipse((48, 48, 208, 208), fill=DARK); d.line([(128, 72), (128, 128), (166, 150)], fill=PALE, width=16, joint='curve')


def tree(d):
    d.rectangle((112, 130, 144, 236), fill=DEEP); d.pieslice((28, 28, 228, 220), 180, 360, fill=BLUE)
    for x, y in ((52, 186), (88, 162), (168, 170), (204, 194)): d.line([(x, 122), (x, y)], fill=PALE, width=8)


def offer(d):
    d.rounded_rectangle((48, 24, 208, 236), 30, fill=DEEP); d.ellipse((74, 56, 182, 206), fill=DARK); shard(d, 128, 134, 24, 50, 8, BLUE, PALE)


def eye(d, k):
    if k == 0:
        d.arc((36, 40, 220, 170), 20, 160, fill=BLUE, width=18)
        for a in (128, 180, 232): d.line([p(128, 96, 78, a), p(128, 96, 112, a)], fill=BLUE, width=12)
        return
    h = 34 if k == 1 else 78
    c = BLUE if k == 1 else PALE
    d.polygon([(22, 128)] + [(22 + i * 10.6, 128 - h * math.sin(math.pi * i / 20)) for i in range(21)] + [(234 - i * 10.6, 128 + h * math.sin(math.pi * i / 20)) for i in range(21)], fill=c)
    d.ellipse((128 - 18, 128 - min(h - 6, 58), 128 + 18, 128 + min(h - 6, 58)), fill=DARK)


def bag(d):
    d.ellipse((44, 86, 212, 236), fill=DEEP); d.polygon([(84, 40), (172, 40), (150, 100), (106, 100)], fill=BLUE); d.line([(92, 98), (164, 98)], fill=PALE, width=14)


def up(d): d.polygon([(128, 28), (216, 128), (160, 128), (160, 226), (96, 226), (96, 128), (40, 128)], fill=BLUE)


CELLS = [shards, mask, mend, forget, calm, ray, way, key, fear, growth, tired, sparks, dim, shy, deep, clock, tree, offer, lambda d: eye(d, 0), lambda d: eye(d, 1), lambda d: eye(d, 2), bag, up]


def build():
    sheet = Image.new('RGBA', (256, 96))
    for i, f in enumerate(CELLS):
        im = Image.new('RGBA', (S, S)); f(ImageDraw.Draw(im))
        im = im.resize((28, 28), Image.LANCZOS)
        cell = Image.new('RGBA', (32, 32)); cell.paste(im, (2, 2))
        rim = Image.new('RGBA', (32, 32), (8, 9, 18, 255)); rim.putalpha(cell.getchannel('A').filter(ImageFilter.MaxFilter(3)))
        sheet.paste(Image.alpha_composite(rim, cell), (i % 8 * 32, i // 8 * 32))
    sheet.save(OUT)


if __name__ == '__main__': build()
