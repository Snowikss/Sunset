"""The score of the third phone teaser, written to its cut (tools/own_cut.py): nearly nothing while the lantern dies, one piano for the first light,
a voice more for every light after it, everything at DROP when the circle opens, and D major at DAWN. 96 bpm, bars counted from DROP.
Run: python3 tools/audio/own.py out.wav"""
import sys
import wave

from epic import *

BEAT = 60 / 96
BAR = 4 * BEAT
DROP = 20.65
DAWN = DROP + 3 * BAR
LIGHT = DROP - 4.5 * BAR
BARS = {-4: ('D2', ('D3', 'A3', 'F4')), -3: ('Bb1', ('Bb2', 'F3', 'D4')), -2: ('F1', ('F2', 'C3', 'A3')), -1: ('C2', ('C3', 'G3', 'E4')),
        0: ('D2', ('D3', 'A3', 'F4')), 1: ('Bb1', ('Bb2', 'F3', 'D4')), 2: ('C2', ('C3', 'G3', 'E4')),
        3: ('D2', ('D3', 'A3', 'F#4')), 4: ('G1', ('G2', 'D3', 'B3')), 5: ('D2', ('D3', 'A3', 'F#4'))}
# beats from LIGHT: one note for every light, then the tune
CALL = [('A4', 0, 2), ('D5', 2, 1.5), ('E5', 3.5, .5), ('F5', 4, 2), ('E5', 6, 1), ('D5', 7, 1), ('F5', 8, 1.5), ('G5', 9.5, .5), ('A5', 10, 3), ('G5', 13, 1), ('F5', 14, 1), ('E5', 15, 1), ('G5', 16, 2)]
SONG = [('A5', 1.5), ('G5', .5), ('F5', 1), ('D5', 1), ('Bb5', 1.5), ('A5', .5), ('F5', 1), ('D5', 1), ('G5', 1), ('A5', 1), ('Bb5', 1), ('C6', 1),
        ('D6', 3), ('A5', 1), ('B5', 2), ('A5', 1), ('G5', 1), ('A5', 4)]


def score():
    s = Score(96, 14.4, tail=2)
    seed(61)
    s.music.add(pad('D2', 9.2, .45, 230, .8, 1.5), 0, .5)
    s.music.add(pad('Eb3', 3.4, .3, 420, 1.6, .8), 5.4, .22)          # they were here all the time
    for n, at, d in CALL:
        s.music.add(piano(n, d * BEAT + .9, .62), LIGHT + at * BEAT, .85, .1)
    for b, (root, chord) in BARS.items():
        t = DROP + b * BAR
        r, c = midi(root), [midi(n) for n in chord]
        full, dawn = b >= 0, b >= 3
        s.music.add(pad(root, BAR + .4, .5, 300 + 90 * (b + 5), .3, .6), t, .5)
        for i in range(8):
            s.music.add(piano(round(c[(0, 1, 2, 1, 2, 1, 2, 1)[i]] + (12 if i % 4 == 2 else 0), 2), .9, .42 + .02 * b), t + i * BEAT / 2, .36 if b < 0 else .5, -.3 + .08 * i)
        if b >= -3:
            for n in c[1:]:
                s.music.add(choir(round(n + 12, 2), BAR, .7, 'ua' if b < 0 else 'aa', a=.5 if b < 0 else .06, r=.8), t, .16 + .05 * (b + 3) if b < 0 else .42)
        if b >= -2:
            for i in range(16):
                s.music.add(spicc(round(c[(0, 1, 2, 1)[i % 4]] + 12, 2), .1, .35 + .12 * (b + 2)), t + i * BEAT / 4, (.3 if i % 4 == 0 else .18) * (1 if b < 4 else .6))
            for beat, g in ((0, .5), (1.5, .25), (2, .4), (3, .3)):
                if b < 4:
                    s.drums.add(taiko(0 if beat in (0, 2) else 1, b % 3), t + beat * BEAT, g + .06 * (b + 2))
        for n in c:
            if b >= -1:
                s.music.add(brass(round(n, 2), round(BAR * .97, 3), .5 if b < 0 else 1.0 if b < 4 else .7, .4 if b < 0 else .05), t, .12 if b < 0 else .30)
        if full:
            for i in range(8):
                if b < 4:
                    s.dry.add(bass(round(r + 12, 2), .27, 900), t + i * BEAT / 2, .26 if i % 2 == 0 else .18)
                    s.dry.add(hat(i == 7), t + i * BEAT / 2, .2 if i % 2 else .1, .3)
            for beat in (1, 3):
                if b < 4:
                    s.drums.add(snare(b % 3), t + beat * BEAT, .42)
            if dawn:
                for n in c:
                    s.music.add(chant(round(n + 12, 2), round(BAR * .95, 3), 'a'), t, .26)
    t = DROP
    for n, d in SONG:
        up = strings(n, round(d * BEAT * .97, 3), .9, a=.05, r=.3, cutoff=4400)
        s.music.add(up, t, .62)
        s.music.add(brass(round(midi(n) - 12, 2), round(d * BEAT * .96, 3), 1.2), t, .46)
        if t >= DAWN - .01:
            s.music.add(bell(round(midi(n) + 12, 2), 2.0, .5), t, .2, -.3)
        t += d * BEAT
    for i in range(16):
        s.drums.add(snare(i % 3), DROP - 4 * BEAT + i * BEAT / 4, .05 + .3 * (i / 16) ** 2, .2 * (-1) ** i)
        s.drums.add(snare(i % 3), DAWN - 4 * BEAT + i * BEAT / 4, .08 + .4 * (i / 16) ** 2, .2 * (-1) ** i)
    s.dry.add(riser(2 * BAR), DROP - 2 * BAR, .24)
    s.dry.add(riser(BAR), DAWN - BAR, .22)
    for t, g in ((DROP, 1.0), (DAWN, 1.0), (DAWN + 2 * BAR, .5)):
        s.drums.add(boom(), t, g)
        s.dry.add(crash(), t, .7 * g)
    x = s.render(-15.5, False, 2.4)
    # the glue of the bus lifts the quiet beginning; it must stay quiet
    x = x * np.interp(np.arange(len(x)) / SR, [0, 9.2, 13, DROP - 1.2, DROP - .02, DROP], [.32, .36, .62, .85, .85, 1])[:, None]
    return x


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
