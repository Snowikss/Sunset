"""The score of the trailer, written to its cut (tools/trailer_cut.py): 120 bpm, a bar is two seconds, the light breaks out at 16 s.
Run: python3 tools/audio/trailer.py out.wav"""
import sys
import wave

from epic import *


def lullaby(s, b, c, vel):
    """Broken chords on the piano."""
    for i, k in enumerate((0, 1, 2, 1, 2, 1, 2, 1)):
        s.music.add(piano(round(c[k] + (12 if i % 4 == 2 else 0), 2), s.beat * .9, vel), s.at(b, i * .5), .5, -.3 + .1 * i)


def score():
    s = Score(120, 47, tail=4)
    seed(77)
    chords = lambda b, up=0: (midi(PROG[b % 8][0]) + up, [midi(n) + up for n in PROG[b % 8][1]])

    # 0..16 s: almost nothing, a pulse, then the ignition pulls everything up
    s.music.add(pad('D2', 11, .5, 420, 3, 3), 0, .8)
    s.music.add(pad('A2', 9, .35, 600, 4, 3), 2.5, .6)
    for t, n in ((2.0, 'D5'), (4.0, 'A4'), (6.0, 'F4'), (9.1, 'A5'), (9.6, 'D6'), (10.5, 'F5')):
        s.music.add(piano(n, 2.5, .45), t, .55, .2)
    for i in range(6):
        s.drums.add(taiko(0, i % 3), 1.0 + i * 1.75, .16)
    s.dry.add(riser(4.6), 11.2, .42)
    for i in range(18):
        s.dry.add(bass('D2', .21, round(200 * 2 ** (i / 18 * 3), -1)), 11.5 + i * .25, .12 + .012 * i)
    s.music.add(choir('D4', 3.6, .7, 'uo', a=2.4, r=.3), 11.8, .5)
    s.music.add(choir('A4', 2.8, .7, 'uo', a=2.0, r=.3), 12.8, .45)
    for i in range(12):
        s.drums.add(snare(i % 3), 14.0 + i * .125, .05 + .03 * i)

    # 16..22: the wave
    s.drums.add(boom(), 16, 1.0)
    s.dry.add(crash(), 16, .8)
    s.music.add(braam('D2', 2.4), 16, .5)
    s.tune(HOOK[:14], 8, lambda n, d: brass(n, d, 1.3), .55, -12)
    s.tune(HOOK[:14], 8, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .5)
    s.tune(COUNTER[:6], 8, lambda n, d: choir(n, d, .85, 'a', a=.06, r=.4), .5)
    for b in range(8, 11):
        r, c = chords(b)
        drums_full(s, b, .85)
        for n in c:
            s.music.add(brass(round(n, 2), 1.94, 1.1, .05), s.at(b), .26)
        for i in range(8):
            s.dry.add(bass(round(r + 12, 2), .21, 1800), s.at(b, i * .5), .3)

    # 22..36: the day; the same theme, lightly
    for b in range(11, 18):
        r, c = chords(b - 12)
        lullaby(s, b, c, .6)
        s.music.add(pad(round(c[0], 2), 2.1, .4, 1500, .4, .8), s.at(b), .5)
        for i in range(16):
            s.music.add(spicc(round(c[(0, 1, 2, 1)[i % 4]] + 12, 2), .1, .55), s.at(b, i * .25), .3 if i % 4 == 0 else .17)
        s.dry.add(bass(round(r + 12, 2), .4, 500), s.at(b), .32)
        s.dry.add(bass(round(r + 12, 2), .3, 500), s.at(b, 2.5), .26)
        if b > 11:
            s.hit(0, b, 0, .34)
            s.hit(1, b, 2, .22)
            s.hit(2, b, 3.5, .18)
            for i in range(8):
                s.dry.add(hat(False), s.at(b, i * .5), .14 if i % 2 else .07, .3)
    s.tune(HOOK[:16], 12, lambda n, d: strings(n, d, .6, a=.06, r=.3, cutoff=3200), .42)
    s.tune(HOOK[:16], 12, lambda n, d: bell(n, 1.6, .3), .22, 12)

    # 36..48: guests and a thief, on tiptoe
    steps = [('D4', 0), ('F4', 1), ('A4', 1.5), ('F4', 2), ('D4', 3), ('E4', 3.5), ('F4', 4), ('A4', 5), ('C5', 5.5), ('A4', 6), ('G4', 7), ('E4', 7.5)]
    for b in range(18, 24, 2):
        up = {18: 0, 20: 3, 22: 5}[b]
        for n, at in steps:
            s.music.add(pluck(midi(n) + up, .5, .7, 2600), s.at(b, at), .75, .25)
            if b >= 20:
                s.music.add(pluck(midi(n) + up + 12, .4, .4, 3600), s.at(b, at), .3, -.3)
        for i in range(4):
            s.dry.add(pluck(midi('D3') + up - (0 if i % 2 == 0 else 5), .6, .8, 900), s.at(b, i * 2), .8)
            s.drums.add(tick(.5, 2600), s.at(b, i * 2 + 1), .5, .4)
    for i in range(8):                                                   # the chase
        s.music.add(pluck(midi('D5') + (0, 2, 3, 5, 7, 8, 10, 12)[i], .3, .8, 4200), 46 + i * .25, .6, .2)
    # 48..52: caught; three sad notes
    s.music.add(pluck('D3', 1.2, 1, 1200), 48, .9)
    for n, t, d in (('A4', 49.0, .5), ('G#4', 49.6, .5), ('G4', 50.2, 1.3)):
        s.music.add(strings(n, d, .7, a=.05, r=.35, cutoff=2400), t, .6)

    # 52..61: the light goes; then the music leaves altogether
    s.music.add(pad('D2', 6.5, .7, 500, 1.6, 3), 52, 1.0)
    s.music.add(pad('Eb3', 4.5, .4, 700, 2.5, 2.5), 53.2, .5)
    s.music.add(choir('D3', 4, .5, 'um', a=2, r=2), 52.8, .5)
    s.drums.add(boom(), 52, .55)

    # 64..72: a heart, then drums on the hills
    s.music.add(pad('C#2', 5, .6, 380, 1.5, 1.5), 64, .8)
    for t in (64.4, 65.6, 66.7, 67.7):
        s.drums.add(taiko(0, 0), t, .4)
        s.drums.add(taiko(0, 1), t + .26, .25)
    s.dry.add(riser(3.6), 68.4, .24)
    for b in (34.25, 35):
        for i in range(8 if b == 35 else 6):
            s.drums.add(taiko(i % 3 == 0 and 0 or 1, i % 3), s.at(b) + i * .25, .38 + .04 * i)
    s.music.add(brass('D3', 1.4, 1.2, .3), 68.5, .5)
    s.music.add(brass('Eb3', 1.9, 1.4, .3), 70, .55)

    # 72..79: the siege
    s.drums.add(boom(), 72, .9)
    s.dry.add(crash(), 72, .7)
    for b in range(36, 40):
        r, c = chords(b - 36)
        stop = b == 39
        if not stop:
            drums_full(s, b, 1.05)
        for i in range(16 if not stop else 6):
            s.music.add(spicc(round(c[(0, 1, 2, 1)[i % 4]] + 12, 2), .1, 1.0), s.at(b, i * .25), .42 if i % 4 == 0 else .28)
            if i % 2 == 0:
                s.dry.add(bass(round(r + 12, 2), .21, 2400), s.at(b, i * .25), .36)
        for i, t in enumerate((0, 1.5, 2.5) if not stop else (0,)):
            s.music.add(chant(round(c[0] + 12, 2), .3), s.at(b, t), .55)
            s.music.add(brass(round(c[0], 2), .5, 1.6, .02), s.at(b, t), .5)
    s.dry.add(riser(2.0), 78, .5)

    # 80..: the answer, a tone higher
    s.drums.add(boom(), 80, 1.1)
    s.dry.add(crash(), 80, .9)
    s.music.add(braam('E2', 2.4), 80, .5)
    s.tune(HOOK[:14], 40, lambda n, d: brass(n, d, 1.5), .58, -10)
    s.tune(HOOK[:14], 40, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .55, 2)
    s.tune(HOOK[:14], 40, lambda n, d: choir(n, d, .85, 'a', a=.06, r=.4), .48, 2)
    for b in range(40, 44):
        r, c = chords(b - 40, 2)
        drums_full(s, b, .95 if b < 43 else .8, True, b == 43)
        for n in c:
            s.music.add(brass(round(n, 2), 1.94, 1.2, .05), s.at(b), .28)
        for i in range(8):
            s.dry.add(bass(round(r + 12, 2), .21, 2200), s.at(b, i * .5), .32)
    s.drums.add(boom(), 88, 1.0)
    s.dry.add(crash(), 88, .6)
    for n in ('E3', 'B3', 'E4', 'G#4', 'B4'):                              # the last chord is a bright one
        s.music.add(choir(n, 3.2, .7, 'ao', a=.1, r=2.4), 88, .42)
        s.music.add(strings(n, 3.2, .7, a=.1, r=2.2), 88, .4)
    for i, n in enumerate(('E5', 'B5', 'G#5', 'E6')):
        s.music.add(piano(n, 3, .5), 89 + i * .5, .5, .2)
    return s.render(-15.5, False, 2.6)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
