"""The score of the Short about the nameless shade, written to its cut (tools/nameless_cut.py). Its hops land on the beat: the film gives the tempo.
Its tune is a question that stops before the last note; only the very end answers, when somebody is asked for a name.
Run: python3 tools/audio/nameless.py out.wav"""
import sys
import wave

from epic import *

STEP, FIRST, END = np.pi / .352 * 1.5 / 30, (7 * np.pi / .352 - 60) * 1.5 / 30, 19.0
ALL, FIND, WALK = 2.5, 6.6, 11.5                    # the cuts
HOPS = [(149, 173), (200, 243), (346, 428)]         # frames in which it hops


def on(k):
    return FIRST + k * STEP


def box(note, v=.5, d=1.6):
    return bell(note, d, v, 3.0, .55)


def coo(a, b, d, v=.5):
    """Small, round and a little husky."""
    t = np.linspace(0, 1, n_of(d))
    x = voiced(a + (b - a) * t ** 1.5 + 9 * np.sin(2 * np.pi * 6 * t * d), 'uo', d, .05, .12)
    x = lp(mono(x) if x.ndim > 1 else x, 2200)
    return declick(x / np.max(np.abs(x)) * np.sin(np.pi * t) ** .6 * v, 8)


def plop(v=.5):
    t = tl(.16)
    f = 95 + 120 * np.exp(-t * 40)
    return declick((np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 26) + .25 * lp(noise(.16), 900) * np.exp(-t * 40)) * v, 3)


def score():
    s = Score(60 / STEP, 11, tail=1.5)
    seed(2027)
    m = s.music
    # one pad under all of it
    for n, a, d in (('A2', 0, 2.3), ('E3', 0, 2.3), ('F2', FIND, 2.4), ('C3', FIND, 2.4), ('G2', FIND + 2.6, 2.2), ('D3', FIND + 2.6, 2.2), ('F2', WALK, 1.7), ('A3', WALK, 1.7),
                    ('G2', WALK + 1.8, 1.9), ('B3', WALK + 1.8, 1.9), ('A2', WALK + 3.5, 1.5), ('E3', WALK + 3.5, 1.5), ('C3', 16.4, 2.2), ('G3', 16.4, 2.2), ('E4', 16.4, 2.2)):
        m.add(pad(n, d, .5, 520, .25, .6), a, .42)
    ask = [(0, 'E5'), (1, 'G5'), (2, 'A5'), (3, 'D5')]
    for k, n in ask:
        m.add(box(n, .6, 2), on(k), .62, .15 * (-1) ** k)
    s.dry.add(coo(330, 470, .42), .75, .32)
    # the others: each in its own voice, two notes of an answer
    for at, notes, hand, g in ((ALL + .08, ('E4', 'C5'), lambda n: pluck(n, .5, .8, 2600), .75), (ALL + 1.0, ('A1', 'E2'), lambda n: piano(n, .5, .9), 1.0), (ALL + 1.93, ('G4', 'E4'), lambda n: strings(n, .5, .6), .5)):
        for i, n in enumerate(notes):
            m.add(hand(n), at + i * STEP / 2, g)
        m.add(tick(.5, 2400), at, .5)
    s.dry.add(coo(430, 340, .3), 6.05, .3)
    for i, n in enumerate(('E5', 'G5')):
        m.add(box(n, .45), 5.95 + i * STEP / 2, .5)
    # hops
    for a, b in HOPS:
        k = 0
        while on(k) * 30 < b:
            if on(k) * 30 >= a:
                s.dry.add(plop(), on(k), .42)
                m.add(pluck(('A3', 'E4', 'C4', 'E4')[k % 4] if a < 340 else ('F3', 'C4', 'A3', 'C4', 'G3', 'D4', 'B3', 'D4')[k % 8], .4, .6, 1500), on(k), .5)
            k += 1
    # it bends, takes, and the night rings
    t0 = 275 / 30
    for i, n in enumerate(('C5', 'E5', 'G5', 'B5', 'D6', 'G6')):
        m.add(box(n, .5, 2.4), t0 + i * .055, .42, (-1) ** i * .35)
    m.add(riser(.7) * .25, t0 - .7, .35)
    s.dry.add(coo(360, 560, .5), t0 + .75, .36)
    # it carries the thing to you: the question again, in the left hand and the right
    k0 = int(np.ceil((WALK - FIRST) / STEP))
    for i, n in enumerate(('E5', 'G5', 'A5', 'D5', 'E5', 'G5', 'B5')):
        m.add(box(n, .55), on(k0 + i), .5, .15 * (-1) ** i)
        m.add(piano(n[0] + '4', .5, .5), on(k0 + i), .5)
    s.dry.add(coo(400, 520, .32), 14.55, .34)
    s.dry.add(coo(520, 430, .42), 14.95, .34)
    # the answer
    for i, n in enumerate(('E5', 'G5', 'A5', 'C6')):
        m.add(box(n, .6, 2.6), 16.4 + i * STEP * .75, .6)
        m.add(piano(('C4', 'E4', 'F4', 'G4')[i], 1.2, .55), 16.4 + i * STEP * .75, .65)
    for n in ('C4', 'G4', 'E5'):
        m.add(choir(n, 1.3, .4, 'uo', a=.4, r=.6), 17.2, .2)
    return s.render(-18, False, 1.5)


if __name__ == '__main__':
    x = np.clip(score()[:n_of(END)], -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
