"""Music for the flight past the nameless ones (tools/flight_cut.py): 8 bars of 120, made to go round without a seam.
Run: python3 tools/audio/flight.py out.wav"""
import sys
import wave

from epic import *

CHORDS = [('F', ('A3', 'C4', 'E4')), ('G', ('B3', 'D4', 'G4')), ('A', ('A3', 'C4', 'E4')), ('C', ('G3', 'C4', 'E4'))]
RIFF = [[(0, 'E5'), (3, 'A5'), (6, 'C6'), (8, 'B5'), (11, 'A5'), (14, 'G5')], [(0, 'B5'), (3, 'G5'), (6, 'D5'), (8, 'G5'), (11, 'A5'), (14, 'B5')],
        [(0, 'C6'), (3, 'A5'), (6, 'E5'), (8, 'A5'), (11, 'B5'), (14, 'C6')], [(0, 'B5'), (3, 'G5'), (6, 'E5'), (8, 'D5'), (11, 'E5'), (14, 'G5')]]


def kick(v=1.0):
    t = tl(.32)
    f = 48 + 130 * np.exp(-t * 38)
    return declick(np.tanh(1.6 * np.sin(2 * np.pi * np.cumsum(f) / SR)) * np.exp(-t * 11) * v + .12 * hp(noise(.32), 3000) * np.exp(-t * 300), 2)


def clap():
    t = tl(.22)
    e = sum(np.where(t >= d, np.exp(-(t - d) * k), 0) for d, k in ((0, 160), (.011, 160), (.023, 26)))
    return declick(bp(noise(.22), 900, 5200) * e * .7, 2)


def tap(op=False):
    d = .16 if op else .05
    return declick(hp(noise(d), 7500) * np.exp(-tl(d) * (22 if op else 75)), 2)


def low(note, d):
    t = tl(d)
    f = hz(note)
    x = np.sin(2 * np.pi * f * t) + .5 * np.sin(4 * np.pi * f * t) * np.exp(-t * 7) + .22 * np.sin(6 * np.pi * f * t) * np.exp(-t * 11)
    return declick(np.tanh(1.5 * x) * np.exp(-t * 2.5) * .55, 6)


def mallet(note, v=.6):
    """A wooden bar with a glass edge: the voice of the tune."""
    f, t = hz(note), tl(.7)
    x = np.sin(2 * np.pi * f * t) * np.exp(-t * 7) + .42 * np.sin(2 * np.pi * f * 3.93 * t) * np.exp(-t * 24) + .2 * np.sin(2 * np.pi * f * 2 * t) * np.exp(-t * 10)
    return declick(x * v * np.minimum(1, t / .002), 3)


def coo(a, b, d, v=.5):
    t = np.linspace(0, 1, n_of(d))
    x = lp(voiced(a + (b - a) * t ** 1.5 + 9 * np.sin(2 * np.pi * 6 * t * d), 'uo', d, .05, .12), 2200)
    return declick(x / np.max(np.abs(x)) * np.sin(np.pi * t) ** .6 * v, 8)


def plop(k=0):
    t = tl(.15)
    return declick((np.sin(2 * np.pi * np.cumsum(100 + 18 * k + 130 * np.exp(-t * 42)) / SR) * np.exp(-t * 28) + .2 * lp(noise(.15), 1000) * np.exp(-t * 40)) * .5, 3)


def score():
    s = Score(120, 8, tail=3)
    seed(77)
    step = s.beat / 4
    for bar in range(8):
        root, notes = CHORDS[bar % 4]
        full, fill = bar >= 2, bar == 5
        for n in notes:                                              # a bed that breathes with the kick
            s.music.add(pad(n, s.bar * .96, .5, 900 if full else 480, .03, .12), s.at(bar), .30 if full else .24)
            if full:
                for b in (.5, 1.5, 2.5, 3.5):
                    s.music.add(pluck(n, .22, .6, 1900), s.at(bar, b), .20, .25)
        for i, (k, n) in enumerate(RIFF[bar % 4]):
            s.music.add(mallet(n), s.at(bar) + k * step, .62, .18 * (-1) ** i)
            if bar >= 6:
                s.music.add(bell(n[0] + str(int(n[1]) + 1), 1.1, .5, 3, .4), s.at(bar) + k * step, .2, -.3 * (-1) ** i)
            if full:
                s.music.add(mallet(n, .3), s.at(bar) + (k + 3) * step, .2, -.5 * (-1) ** i)      # its echo
        for b in range(4):
            if fill and b >= 2:
                continue
            s.drums.add(kick(), s.at(bar, b), .78 if full else .5)
            s.kicks.append(s.at(bar, b))
            if full:
                s.drums.add(tap(True), s.at(bar, b + .5), .17, .2)
        if full or bar == 1:
            for b in (1, 3):
                if not (fill and b == 3):
                    s.drums.add(clap(), s.at(bar, b), .42 if full else .25)
        for k in range(16):
            if full and k % 4 != 2:
                s.drums.add(tap(), s.at(bar) + k * step, (.05, .035, 0, .06)[k % 4], -.25)
        for k in ((0, 3, 6, 8, 11, 14) if full else (0, 8)):
            if not (fill and k >= 8):
                s.music.add(low(root + ('1' if root in 'FGA' else '2'), step * 2.4 if full else 1.0), s.at(bar) + k * step, .62)
    # before the drops
    for at, d in ((4, .5), (12, 1.0)):
        s.music.add(riser(d) * .3, at - d, .5)
    for i in range(8):
        s.drums.add(clap(), 11 + i * .125, .10 + .035 * i)
    for at in (4, 12):
        s.drums.add(hp(crash(2.0), 2500), at, .16)
    # they come hopping, they have something to say
    for k in range(22, 27):
        for j in range(3):
            s.dry.add(plop(j * 2), k * .5 + .012 * j, .30, .35 * (j - 1))
    for at, a, b, d in ((.55, 340, 480, .3), (13.0, 420, 560, .26), (13.25, 330, 430, .3), (13.5, 500, 620, .24), (14.75, 360, 540, .42)):
        s.dry.add(coo(a, b, d), at, .26, .3 if a > 400 else -.3)
    return s.render(-15.5, True, .9)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
