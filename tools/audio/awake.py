"""The score of the trailer that says the pack is ready (tools/awake_cut.py): wonder first, one tune that comes back larger every time.
The herd brings the strings (bar 4), the fight the drums (bar 6), the table is nearly silent (bar 10), the morning has everything (bar 11). 96 bpm, D major.
Run: python3 tools/audio/awake.py out.wav"""
import sys
import wave

from epic import *

BEAT = 60 / 96
BAR = 4 * BEAT
FIGHT, TABLE, MORNING = 6, 10, 11
BARS = [('D2', ('D3', 'A3', 'F#4')), ('B1', ('B2', 'F#3', 'D4')), ('G1', ('G2', 'D3', 'B3')), ('A1', ('A2', 'E3', 'C#4')), ('D2', ('D3', 'A3', 'F#4')), ('B1', ('B2', 'F#3', 'D4')),
        ('B1', ('B2', 'F#3', 'D4')), ('G1', ('G2', 'D3', 'B3')), ('D2', ('D3', 'A3', 'F#4')), ('A1', ('A2', 'E3', 'C#4')), ('G1', ('G2', 'D3', 'B3')),
        ('D2', ('D3', 'A3', 'F#4')), ('G1', ('G2', 'D3', 'B3')), ('D2', ('D3', 'A3', 'F#4'))]
# note, beats; the tune of bars 0 to 13
TUNE = [('F#5', 3), ('E5', 1), ('D5', 3), ('A4', 1), ('B4', 2), ('D5', 1), ('E5', 1), ('E5', 3), ('C#5', 1),
        ('F#5', 1.5), ('G5', .5), ('A5', 2), ('F#5', 3), ('E5', 1),
        ('D5', 1), ('F#5', 1), ('B5', 2), ('A5', 1), ('G5', 1), ('D5', 1), ('G5', 1), ('F#5', 1.5), ('G5', .5), ('A5', 2), ('C#6', 2), ('B5', 1), ('A5', 1),
        ('B4', 2), ('D5', 2),
        ('F#5', 1.5), ('G5', .5), ('A5', 2), ('B5', 1.5), ('A5', .5), ('G5', 1), ('E5', 1), ('D5', 4)]


def score():
    s = Score(96, len(BARS), tail=2)
    seed(77)
    for b, (root, chord) in enumerate(BARS):
        t = b * BAR
        r, c = midi(root), [midi(n) for n in chord]
        fight, table, morning = FIGHT <= b < TABLE, b == TABLE, b >= MORNING
        big = fight or morning
        s.music.add(pad(root, BAR + .5, .55, 500 if big else 380, .25, .7), t, .5)
        for i in range(8):
            s.music.add(piano(round(c[(0, 1, 2, 1, 2, 1, 2, 1)[i]] + (12 if i % 4 == 2 else 0), 2), 1.1, .5), t + i * BEAT / 2, .3 if big else .42, -.3 + .08 * i)
        if b < FIGHT or table:
            s.music.add(bell(round(c[2] + 24, 2), 2.6, .4), t, .16, .3)
            s.music.add(bell(round(c[1] + 24, 2), 2.2, .35), t + 2.5 * BEAT, .1, -.3)
        if b >= 1 and not table:
            for n in c[1:]:
                s.music.add(choir(round(n + 12, 2), BAR, .8, 'aa' if big else 'ua', a=.08 if big else .5, r=.8), t, .4 if big else .2)
        if 4 <= b and not table:
            for i in range(16):
                s.music.add(spicc(round(c[(0, 1, 2, 1)[i % 4]] + 12, 2), .1, .5 if b < FIGHT else .8), t + i * BEAT / 4, .26 if i % 4 == 0 else .15)
        if big:
            for n in c:
                s.music.add(brass(round(n, 2), round(BAR * .97, 3), 1.0, .05), t, .28)
            if b < len(BARS) - 1:
                for beat, g in ((0, .7), (1.5, .35), (2, .55), (3, .4), (3.5, .3)):
                    s.drums.add(taiko(0 if beat in (0, 2) else 1, b % 3), t + beat * BEAT, g)
                for i in range(8):
                    s.dry.add(bass(round(r + 12, 2), .27, 900), t + i * BEAT / 2, .25 if i % 2 == 0 else .17)
                for beat in (1, 3):
                    s.drums.add(snare(b % 3), t + beat * BEAT, .36)
        if morning:
            for n in c:
                s.music.add(chant(round(n + 12, 2), round(BAR * .95, 3), 'a'), t, .26)
    t = 0
    for n, d in TUNE:
        bar = int((t + .01) / BAR)
        if bar < 4 or bar == TABLE:
            s.music.add(piano(n, d * BEAT + 1, .7), t, .85, .1)
        if bar >= 2 and bar != TABLE:
            s.music.add(strings(n, round(d * BEAT * .97, 3), .9, a=.07, r=.35, cutoff=3000 if bar < 4 else 4400), t, .3 if bar < 4 else .5 if bar < FIGHT else .62)
        if FIGHT <= bar != TABLE:
            s.music.add(brass(round(midi(n) - 12, 2), round(d * BEAT * .96, 3), 1.2), t, .44)
        if bar >= MORNING:
            s.music.add(bell(round(midi(n) + 12, 2), 2.0, .5), t, .2, -.3)
        t += d * BEAT
    for bar, k in ((FIGHT, .36), (MORNING, .3)):
        for i in range(16 if bar == FIGHT else 8):
            n = 16 if bar == FIGHT else 8
            s.drums.add(snare(i % 3), bar * BAR - n * BEAT / 4 + i * BEAT / 4, .05 + k * (i / n) ** 2, .2 * (-1) ** i)
    s.dry.add(riser(BAR * 1.5), (FIGHT - 1.5) * BAR, .22)
    s.dry.add(riser(BAR), (MORNING - 1) * BAR, .18)
    for bar, g in ((0, .5), (4, .5), (FIGHT, 1.0), (8, .7), (MORNING, 1.0), (13, .7)):
        s.drums.add(boom(), bar * BAR, g)
        s.dry.add(crash(), bar * BAR, .55 * g)
    x = s.render(-15.5, False, 2.4)
    at = [0, 4 * BAR, 5.5 * BAR, FIGHT * BAR - .02, FIGHT * BAR, TABLE * BAR - .1, TABLE * BAR + .3, MORNING * BAR - .02, MORNING * BAR]
    return x * np.interp(np.arange(len(x)) / SR, at, [.6, .72, .72, .85, 1, 1, .7, .8, 1])[:, None]


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
