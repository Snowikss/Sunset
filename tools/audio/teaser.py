"""The score of the phone teaser, written to its cut (tools/teaser_cut.py): 120 bpm, 26 s. The circle opens at 4.5 s, the music leaves at 13 s, comes back at 17.5 s.
Run: python3 tools/audio/teaser.py out.wav"""
import sys
import wave

from epic import *


def score():
    s = Score(120, 13, tail=2)
    seed(26)
    chords = lambda b, up=0: (midi(PROG[b % 8][0]) + up, [midi(n) + up for n in PROG[b % 8][1]])

    # 0..4.5: nine blocks and a pulse
    s.music.add(pad('D2', 4.6, .6, 420, .3, .6), 0, .8)
    for t, n in ((.1, 'D5'), (1.0, 'A4'), (2.0, 'F5')):
        s.music.add(piano(n, 2, .5), t, .6, .2)
    for i in range(3):
        s.drums.add(taiko(0, i % 3), i * 1.0, .22)
    s.dry.add(riser(2.0), 2.5, .4)
    for i in range(8):
        s.drums.add(snare(i % 3), 3.5 + i * .125, .06 + .04 * i)

    # 4.5..8.5: the light runs outward
    s.drums.add(boom(), 4.5, 1.0)
    s.dry.add(crash(), 4.5, .8)
    s.music.add(braam('D2', 1.8), 4.5, .4)
    s.tune(HOOK[:14], 2.25, lambda n, d: brass(n, d, 1.3), .5, -12)
    s.tune(HOOK[:14], 2.25, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .5)
    for i in range(2):
        r, c = chords(i)
        drums_full(s, i + 2.25, .8)
        for n in c:
            s.music.add(choir(round(n + 12, 2), 1.9, .7, 'a', a=.08, r=.3), 4.5 + i * 2, .26)
        for j in range(8):
            s.dry.add(bass(round(r + 12, 2), .21, 1800), 4.5 + i * 2 + j * .25, .3)

    # 8.5..13: neighbours and a thief, on tiptoe
    steps = (('D4', 0), ('F4', .5), ('A4', .75), ('F4', 1), ('D4', 1.5), ('E4', 1.75), ('F4', 2), ('A4', 2.5), ('C5', 2.75), ('A4', 3), ('G4', 3.5), ('E4', 3.75))
    for n, at in steps:
        s.music.add(pluck(midi(n), .5, .8, 2600), 8.5 + at, .85, .25)
        s.music.add(pluck(midi(n) + 12, .4, .4, 3600), 8.5 + at, .35, -.3)
    for i in range(4):
        s.dry.add(pluck(midi('D3') - (0 if i % 2 == 0 else 5), .6, .8, 900), 8.5 + i, .8)
        s.drums.add(tick(.5, 2600), 9.0 + i, .5, .4)
    s.music.add(pluck('D3', .4, 1, 1200), 12.75, .9)

    # 17.5..22: side by side
    s.drums.add(boom(), 17.5, 1.0)
    s.dry.add(crash(), 17.5, .8)
    for i in range(2):
        r, c = chords(i)
        drums_full(s, i + 8.75, 1.05)
        for j in range(16):
            s.music.add(spicc(round(c[(0, 1, 2, 1)[j % 4]] + 12, 2), .1, 1.0), 17.5 + i * 2 + j * .125, .42 if j % 4 == 0 else .28)
            if j % 2 == 0:
                s.dry.add(bass(round(r + 12, 2), .21, 2400), 17.5 + i * 2 + j * .125, .36)
        for t in (0, .75, 1.25):
            s.music.add(chant(round(c[0] + 12, 2), .3), 17.5 + i * 2 + t, .55)
            s.music.add(brass(round(c[0], 2), .5, 1.6, .02), 17.5 + i * 2 + t, .5)
    s.dry.add(riser(1.4), 20.6, .5)

    # 22..26: the answer and the last chord
    s.drums.add(boom(), 22, 1.1)
    s.dry.add(crash(), 22, .9)
    for t, notes in ((22, ('D3', 'A3', 'D4', 'F4', 'A4')), (23.5, ('D3', 'A3', 'D4', 'F#4', 'A4'))):
        for n in notes:
            s.music.add(choir(n, 1.5, .8, 'a', a=.06, r=.6), t, .4)
            s.music.add(strings(n, 1.6, .8, a=.06, r=.6), t, .4)
            s.music.add(brass(n, 1.3, 1.1, .05), t, .26)
    s.drums.add(boom(), 23.5, .9)
    for i, n in enumerate(('D5', 'A5', 'F#5', 'D6')):
        s.music.add(piano(n, 2, .5), 23.75 + i * .25, .5, .2)
    return s.render(-14.5, False, 1.6)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
