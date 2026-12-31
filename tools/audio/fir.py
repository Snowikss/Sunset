"""The score of the New Year sketch, written to its cut (tools/fir_cut.py): the old children's song about the fir (L. Bekman, 1905), in minor on a
broken music box while the shadows work, in major when the garland is lit, and its last line for the one who stays.
Run: python3 tools/audio/fir.py out.wav"""
import sys
import wave

from epic import *

LIGHT, SONG, WHO, RUN, OPEN, LAST = 5.55, 6.8, 9.35, 10.5, 14.05, 15.3
LINE = ['C5', 'A5', 'A5', 'G5', 'A5', 'F5', 'C5', 'C5', 'C5', 'A5', 'A5', 'Bb5', 'G5', 'C6']
GLOOM = {'A5': 'Ab5', 'A4': 'Ab4'}


def box(note, v=.5, d=1.4):
    return bell(note, d, v, 3.0, .7)


def score():
    s = Score(120, 10, tail=1.5)
    seed(2027)
    # in the dark
    s.music.add(pad('F2', 5.4, .5, 260, .4, .4), 0, .55)
    s.music.add(pad('Db3', 2.6, .3, 420, 1.2, .5), 2.6, .25)
    for i, n in enumerate(LINE):
        late = float(rng.uniform(0, .05))
        s.music.add(box(GLOOM.get(n, n)), .15 + i * .3 + late, .5, (-1) ** i * .15)
        if i % 4 == 1:
            s.music.add(pluck('F2' if i < 8 else 'C3', .8, .5, 700), .15 + i * .3, .5)
    # lamp after lamp
    for i, n in enumerate(['C4', 'F4', 'A4', 'C5', 'F5', 'A5', 'C6', 'F6', 'A6', 'C7']):
        s.music.add(box(n, .45, 1.8), LIGHT + .1 + i * .115, .4 + .02 * i, (-1) ** i * .3)
    s.music.add(strings('F3', 1.4, .5, a=1.0, r=.3), LIGHT, .3)
    # how beautiful
    for n in ('F3', 'A3', 'C4'):
        s.music.add(choir(n, 2.5, .5, 'aa', a=.15, r=.1), SONG, .22)
    for i, n in enumerate(LINE):
        at = SONG + i * .235
        if at > WHO:
            break
        s.music.add(box(n, .6), at, .6)
        s.music.add(pluck(n, .3, .6, 2600), at, .3)
        s.music.add(pluck(['F3', 'A3', 'C4', 'A3'][i % 4], .3, .5, 1500), at, .35)
    s.dry.add(pluck('B3', .4, .8, 1500), WHO + .05, .6)          # and stops
    # everybody runs
    for i, n in enumerate(['F4', 'Ab4', 'C5', 'F5', 'E5', 'C5', 'Ab4', 'F4', 'E4', 'C4']):
        s.music.add(pluck(n, .16, .8, 2600), RUN + i * .105, .6 * (1 - i / 16), (-1) ** i * .3)
        if i % 2 == 0:
            s.dry.add(taiko(2, i % 3), RUN + i * .105, .17 * (1 - i / 14))
    # alone; the thief is found
    for i, n in enumerate(['C3', 'B2', 'C3']):
        s.music.add(pluck(n, .3, .6, 1100), 12.1 + i * .65, .6)
    for i, n in enumerate(['F5', 'A5', 'C6', 'F6']):
        s.music.add(box(n, .5, 2.0), OPEN + i * .07, .4)
    for i, n in enumerate(['C4', 'A4', 'A4', 'G4', 'A4', 'F4']):
        s.music.add(piano(n, 1.6, .55), LAST + i * .36, .75)
        s.music.add(box(n[0] + '5', .4), LAST + i * .36, .25)
    for n in ('F2', 'C3', 'A3', 'C5'):
        s.music.add(piano(n, 2.4, .5), LAST + 5 * .36, .5)
    s.music.add(strings('F3', 2.6, .4, a=.4, r=1.0), LAST + 5 * .36, .3)
    return s.render(-19, False, 1.2)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
