"""The score of the film for Shorts (tools/feed_cut.py): light and quick, a plucked tune that never stands still. 120 bpm, G major.
Bars of 2 s: 0 the sun eats, 2 the circle grows, 6 the neighbours, 9 the night (E minor, drums), 10.5 the classes, 13 the chase, 14 a halt, 15 everybody, 19 the last stick.
Run: python3 tools/audio/feed.py out.wav"""
import sys
import wave

from epic import *

BEAT = .5
BAR = 2.0
G, D, E, C, A, B = ('G2', ('G3', 'B3', 'D4')), ('D2', ('F#3', 'A3', 'D4')), ('E2', ('E3', 'G3', 'B3')), ('C2', ('E3', 'G3', 'C4')), ('A1', ('E3', 'A3', 'C4')), ('B1', ('F#3', 'B3', 'D4'))
BARS = [G, C, G, E, C, D, G, C, D, E, A, G, C, E, D, G, G, C, D, G]
# bar: notes with their length in beats
TUNE = {0: [('D5', .5), ('B4', .5), ('D5', .5), ('G5', 1), ('E5', .5), ('D5', 1)], 1: [('E5', .5), ('C5', .5), ('E5', .5), ('G5', 1), ('E5', .5), ('D5', 1)],
        2: [('D5', 1), ('G5', 1), ('A5', 1), ('B5', 1)], 3: [('B5', 1.5), ('A5', .5), ('G5', 1), ('E5', 1)], 4: [('E5', 1), ('G5', 1), ('C6', 1.5), ('B5', .5)], 5: [('A5', 2), ('D6', 2)],
        6: [('B5', .5), ('G5', .5), ('B5', .5), ('D6', 1), ('B5', .5), ('A5', 1)], 7: [('G5', .5), ('E5', .5), ('G5', .5), ('C6', 1), ('B5', .5), ('G5', 1)], 8: [('A5', .5), ('F#5', .5), ('A5', 1), ('D5', 2)],
        9: [('E5', 2), ('F#5', 1), ('G5', 1)], 10: [('A5', 1.5), ('G5', .5), ('E5', 1), ('C6', 1)], 11: [('B5', 1), ('D6', 1), ('B5', 1), ('G5', 1)], 12: [('C6', 1), ('B5', 1), ('A5', 1), ('G5', 1)],
        15: [('B5', 1.5), ('A5', .5), ('G5', 1), ('D6', 1)], 16: [('D6', 1.5), ('B5', .5), ('G5', 1), ('B5', 1)], 17: [('C6', 1.5), ('B5', .5), ('A5', 1), ('G5', 1)], 18: [('A5', 1), ('B5', .5), ('A5', .5), ('F#5', 1), ('D5', 1)], 19: [('G5', 4)]}


def score():
    s = Score(120, len(BARS), tail=1)
    seed(31)
    for b, (root, chord) in enumerate(BARS):
        t = b * BAR
        r, c = midi(root), [midi(n) for n in chord]
        eats, grows, home, night, class_, chase, halt, end = b < 2, 2 <= b < 6, 6 <= b < 9, b in (9, 10), b in (11, 12), b == 13, b == 14, b >= 15
        full = home or class_ or end or b in (4, 5)
        if b == 19:
            for n in c:
                s.music.add(brass(round(n, 2), 1.6, 1.0, .03), t, .34)
                s.music.add(choir(round(n + 12, 2), 1.8, .8, 'aa', a=.05, r=.6), t, .4)
            s.drums.add(boom(), t, .8)
            s.dry.add(crash(), t, .4)
        # plucks on every eighth: the engine of the piece
        if b < 19:
            for i in range(8):
                n = c[(0, 1, 2, 1, 0, 2, 1, 2)[i]] + (12 if i in (2, 5) else 0)
                s.music.add(piano(round(n, 2), .5, .8), t + i * BEAT / 2, .34 if not night else .16, -.25 + .07 * i)
                s.music.add(spicc(round(n, 2), .1, .8), t + i * BEAT / 2, .3 if not eats else .2)
                if chase:
                    s.music.add(spicc(round(n + 12, 2), .08, .9), t + i * BEAT / 2 + BEAT / 4, .3)
        if not eats and b < 19:
            s.music.add(pad(root, BAR + .3, .5, 500, .15, .5), t, .4)
        if full or grows or chase:
            for i in range(8):
                s.dry.add(bass(round(r + 12, 2), .2, 900), t + i * BEAT / 2, .24 if i % 2 == 0 else .15)
        if full and b < 19:
            for n in c[1:]:
                s.music.add(choir(round(n + 12, 2), BAR, .7, 'aa', a=.06, r=.6), t, .22)
            for beat, g in ((0, .55), (1.5, .25), (2, .45), (3.5, .25)):
                s.drums.add(taiko(0 if beat in (0, 2) else 1, b % 3), t + beat * BEAT, g)
            for beat in (1, 3):
                s.drums.add(snare(b % 3), t + beat * BEAT, .24)
        if night or chase:
            for i in range(8 if night else 16):
                k = BAR / (8 if night else 16)
                s.drums.add(taiko(0 if i % 4 == 0 else 1, i % 3), t + i * k, (.6 if i % 4 == 0 else .26) * (1 if night else .85))
            for n in c:
                s.music.add(brass(round(n - 12, 2), BAR * .9, 1.0, .06), t, .3)
        if halt:
            s.drums.add(taiko(0, 0), t, .5)
            s.drums.add(taiko(0, 1), t + 1, .5)
        if end and b < 19:
            for n in c:
                s.music.add(brass(round(n, 2), BAR * .95, 1.0, .05), t, .24)
        at = t
        for n, d in TUNE.get(b, ()):
            s.music.add(bell(n, .9, .6), at, .3 if not night else .12, .15)
            if not eats:
                s.music.add(strings(n, round(d * BEAT * .97, 3), .9, a=.04, r=.25, cutoff=4200), at, .5 if full else .34)
            if end:
                s.music.add(brass(round(midi(n) - 12, 2), round(d * BEAT * .95, 3), 1.1), at, .36)
            at += d * BEAT
    for at, g in ((4.6, .5), (6.2, .55), (7.8, .6), (9.4, .8), (18, .7), (22, .5), (30, .9)):
        s.drums.add(boom(), at, g)
        s.dry.add(crash(), at, .4 * g)
    for at, length in ((7.4, 2.0), (16.6, 1.4), (28.6, 1.4)):
        s.dry.add(riser(length), at, .2)
    x = s.render(-14.5, False, 1.6)
    return x * np.interp(np.arange(len(x)) / SR, [0, 3.9, 4.4], [1.6, 1.6, 1])[:, None]      # the first seconds are heard at once


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
