"""Icons of what is found beyond the Wall with the plumb, and of the plumb itself. Same way as essences.py.
Run: python3 tools/models/finds.py [sheet.png]"""
import sys, os
import numpy as np
from PIL import Image
from essences import ASH, ASH_D, BRASS, BRASS_D, OUT, bake, ball, box, cut, dots, length, mix, ring, rod, smin, stars, turn


def mute_bell():
    """A small bell with a rag tied where its tongue should be."""
    def loc(p): return turn(p, 2, 16)
    def scene(p):
        q = loc(p); y = q[..., 1]
        r = 4.2 + 5.4 * np.clip((3.5 - y) / 12, 0, 1) ** 2.2 + 1.2 * np.clip((-6.6 - y) / 2, 0, 1)
        body = np.maximum(length(q[..., 0], q[..., 2]) - r, np.abs(y + 1.6) - 7.4) * .75
        return [smin(body, ball(q * [1, 1.2, 1], (0, 5.4, 0), 4.2), 1.5), length(length(q[..., 0], q[..., 1] - 11.4) - 2.4, q[..., 2]) - .95,
                np.minimum(ball(q, (0, -9.6, 2), 2.7), np.minimum(rod(q, (0, -9.6, 3), (-4.4, -13.2, 4), 1.3, 1.9), rod(q, (0, -9.6, 3), (3.4, -13.8, 4), 1.2, 1.7)))]
    def paint(k, p, n):
        q = loc(p); y = q[..., 1]
        if k == 1: return BRASS_D, 0, .6
        if k == 2: return mix((108, 34, 34), (186, 78, 62), .5 + .5 * np.sin(q[..., 0] * 2.2 + y)), 0, 0
        c = mix((92, 74, 58), (206, 164, 96), .5 + .5 * n[..., 0] * -1 + .25)
        c = mix(c, (72, 104, 98), np.clip(np.sin(q[..., 0] * .7 + y * .5) * np.sin(y * .9) * 2 - .8, 0, .8))
        return mix(c, (58, 42, 34), np.clip(1.2 - np.abs(y + 5.4) * 1.6, 0, 1)), 0, 1
    bake('mute_bell', scene, paint, (30, 22, 22))


def still_drop():
    """A drop of light that fell and never landed."""
    def scene(p):
        body = smin(ball(p, (0, -4.6, 0), 8), rod(p, (0, 0, 0), (1.4, 12.6, 0), 4.6, .5), 3.2)
        crown = np.min([rod(p, (np.cos(a) * 9, -11.6, np.sin(a) * 4), (np.cos(a) * 12.4, -8.4, np.sin(a) * 5), 1.2, .7) for a in np.linspace(0, 2 * np.pi, 8)[:-1]], 0)
        return [body, np.minimum(crown, length(length(p[..., 0], p[..., 2] * 2.1) - 9, p[..., 1] + 12) - 1.1)]
    def paint(k, p, n):
        if k == 1: return mix((196, 120, 48), (255, 232, 160), n[..., 1]), .4, .7
        c = mix((206, 104, 30), (255, 204, 98), n[..., 2] * 1.1)
        c = mix(c, (255, 252, 226), np.clip(1.25 - length(p[..., 0] + .6, p[..., 1] + 5.4) / 5, 0, 1) * 1.3)
        return c, .6, 1.5
    bake('still_drop', scene, paint, (74, 34, 14))


def road_clew():
    """A ball wound of something that is not thread: pieces of a path are still on it."""
    def tail(p): return np.minimum(rod(p, (6, -9.6, 4), (11, -11.8, 4), 1.1), rod(p, (11, -11.8, 4), (13.6, -8, 4), 1.1, .8))
    def scene(p):
        return [ball(p, (-1, .6, 0), 10.6) - .7 * np.abs(np.sin((p @ np.array([.75, .55, .3])) * 1.25)), tail(p),
                np.minimum(box(turn(p, 2, 20), (-1.4, 5.8, 8.2), (2.2, 1.4, 1.4), .8), box(turn(p, 2, -14), (3.4, -2.6, 8.8), (1.8, 1.2, 1.4), .8))]
    def paint(k, p, n):
        if k == 2: return mix(ASH_D, ASH, n[..., 1] + .4), 0, .1
        w = np.sin((p @ np.array([.75, .55, .3])) * 2.5)
        c = mix((94, 66, 44), (206, 164, 112), .5 + .5 * w)
        c = mix(c, (96, 118, 58), np.clip(np.sin(p[..., 0] * .5 + 2) * np.sin(p[..., 1] * .6) * 2 - .7, 0, .85))
        return (mix(c, (255, 214, 130), .5) if k == 1 else c), .35 if k == 1 else 0, .05
    bake('road_clew', scene, paint, (36, 24, 18))


def lost_eye():
    """A glass eye in a brass lid. It has already turned to look at you."""
    def scene(p):
        lid = np.maximum(np.abs(ball(p, (0, 0, 0), 11.2)) - .9, -(np.abs(p[..., 1] + .16 * np.abs(p[..., 0]) - 1.) - 6.2 + .32 * np.abs(p[..., 0])))
        return [ball(p, (0, 0, 0), 9.6), lid, np.minimum(ball(p, (-11.6, 0, 0), 1.9), ball(p, (11.6, 0, 0), 1.9))]
    def paint(k, p, n):
        if k: return mix(BRASS_D, BRASS, .5 + .5 * n[..., 1]), 0, .9
        d = length(p[..., 0] + 1.6, p[..., 1] - .6)
        c = mix((222, 214, 200), (150, 140, 146), np.clip(d / 11, 0, 1))
        a = np.arctan2(p[..., 1] - .6, p[..., 0] + 1.6)
        iris = mix((46, 118, 138), (140, 220, 210), .5 + .5 * np.sin(a * 9))
        c = np.where((d < 4.9)[..., None], iris, c); c = np.where((np.abs(d - 4.9) < .6)[..., None], np.array((26, 44, 60.)), c)
        c = np.where((length((p[..., 0] + 1.6) * 2.2, p[..., 1] - .6) < 3.6)[..., None], np.array((10, 8, 16.)), c)
        return c, np.where(d < 4.9, .45, .1), 1.2
    bake('lost_eye', scene, paint, (34, 24, 26), lambda o: dots(o, (12, 13, (255, 255, 255))))


def plumb():
    """The Surveyor's plumb: a grip, a cord, a weight. It does not hang straight."""
    def loc(p): return turn(p, 2, 24)
    def scene(p):
        q = loc(p)
        return [rod(p, (-10.6, 10.6, 0), (3.4, 13, 0), 1.7), np.minimum(ball(p, (-11.2, 10.5, 0), 2.3), ball(p, (4, 13.1, 0), 2.3)), rod(p, (-3.4, 11.6, 1.4), (3, -3.4, 1.4), .7),
                np.minimum(cut(q, 3.5, -5.2, -3.2) - .3, np.maximum(length(q[..., 0], q[..., 2]) - 2.6 - .5 * (q[..., 1] + 11), np.abs(q[..., 1] + 13.4) - 1.6) * .8), smin(cut(q, 3.2, -11.6, -5.4), ball(q, (0, -8.2, 0), 3.9), 1.)]
    def paint(k, p, n):
        if k == 0: return mix((70, 46, 34), (140, 98, 66), .5 + .5 * np.sin(p[..., 0] * 2.4)), 0, .1
        if k == 2: return mix((130, 108, 76), (220, 200, 156), .5 + .5 * np.sin(p[..., 1] * 3.4)), 0, 0
        if k in (1, 3): return mix(BRASS_D, BRASS, .5 + .5 * n[..., 1]), 0, .9
        q = loc(p); s = stars(q, ((-1.4, -7, 1), (1.2, -9.6, 1), (1.6, -6.4, .7)), 1.8)
        return mix(mix((24, 30, 62), (96, 134, 190), 1 - n[..., 2]), (226, 244, 255), s * 1.7), .45, 1.2
    bake('plumb', scene, paint, (26, 20, 28))


ALL = (plumb, mute_bell, still_drop, road_clew, lost_eye)

if __name__ == '__main__':
    for f in ALL: f()
    if len(sys.argv) > 1:
        sheet = Image.new('RGBA', (len(ALL) * 264 + 8, 264), (26, 22, 32, 255))
        for i, f in enumerate(ALL): sheet.alpha_composite(Image.open(os.path.join(OUT, f.__name__ + '.png')).convert('RGBA').resize((256, 256), 0), (i * 264 + 8, 4))
        sheet.save(sys.argv[1])
