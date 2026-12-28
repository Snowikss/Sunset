"""The score of the film about act 1 (tools/under_cut.py), written to its cut: warm and finished, then the cry of the Core, silence,
and a lullaby in D minor that belongs to the Darkness. It hides during the theft, builds with the houses, takes everything at SPREAD
and ends alone on a piano, in major, when she can be heard.
Run: python3 tools/audio/under.py out.wav"""
import sys
import wave

from epic import *

CRY, BLACK, UNDER, BORDER, FEARED, SNEAK, HOUSES, SPREAD, CHOICE, OUT, LOGO, END = 10.2, 15.6, 18.2, 25.2, 29.6, 33.8, 40.8, 47.0, 54.6, 59.0, 68.8, 73.0
GRAB = SNEAK + 3.7                    # the ore is taken, and it is noticed
MINOR = [('D2', ('D3', 'A3', 'F4')), ('Bb1', ('Bb2', 'F3', 'D4')), ('F1', ('F2', 'C3', 'A3')), ('C2', ('C3', 'G3', 'E4'))]
SONG = [('A4', 1.5), ('D5', .5), ('F5', 1), ('E5', 1), ('D5', 2), ('F5', 1), ('D5', 1), ('C5', 1.5), ('A4', .5), ('C5', 2), ('E5', 1), ('G5', 1), ('E5', 2)]


def bars(s, start, stop, beat, loud, layers):
    """Her song from start to stop; layers: arpeggio, tune, choir, spicc, drums, brass."""
    bar, b = 4 * beat, 0
    while start + b * bar < stop - .1:
        t = start + b * bar
        long = min(bar, stop - t)
        root, chord = MINOR[b % 4]
        c = [midi(n) for n in chord]
        s.music.add(pad(root, round(long + .4, 3), .5, 330, .3, .7), t, .45 * loud)
        for i in range(8):
            if 'arpeggio' in layers and i * beat / 2 < long - .05:
                s.music.add(piano(round(c[(0, 1, 2, 1, 2, 1, 2, 1)[i]] + (12 if i % 4 == 2 else 0), 2), 1.2, .45), t + i * beat / 2, .4 * loud, -.3 + .08 * i)
        if 'choir' in layers:
            for n in c[1:]:
                s.music.add(choir(round(n + 12, 2), round(long, 3), .7, 'ua', a=.4, r=.8), t, .24 * loud)
        if 'spicc' in layers:
            for i in range(16):
                if i * beat / 4 < long - .05:
                    s.music.add(spicc(round(c[(0, 1, 2, 1)[i % 4]] + 12, 2), .1, .6), t + i * beat / 4, (.28 if i % 4 == 0 else .16) * loud)
        if 'drums' in layers:
            for at, g in ((0, .7), (1.5, .35), (2, .55), (3, .4), (3.5, .3)):
                if at * beat < long - .05:
                    s.drums.add(taiko(0 if at in (0, 2) else 1, b % 3), t + at * beat, g * loud)
        if 'brass' in layers:
            for n in c:
                s.music.add(brass(round(n, 2), round(long * .96, 3), 1.0, .06), t, .3 * loud)
        b += 1
    if 'tune' in layers:
        t, i = start, 0
        while t < stop - .2:
            n, d = SONG[i % len(SONG)]
            s.music.add(piano(n, d * beat + 1, .65), t, .75 * loud, .1)
            if 'brass' in layers:
                s.music.add(strings(n, round(d * beat * .97, 3), .9, a=.07, r=.35, cutoff=4200), t, .55 * loud)
                s.music.add(choir(n, round(d * beat, 3), .8, 'aa', a=.08, r=.5), t, .4 * loud)
            t, i = t + d * beat, i + 1


def score():
    s = Score(80, 24.4, tail=2)
    seed(101)
    # The light has won: major, at rest. Something gets under it.
    for t, root, chord in ((0, 'D2', ('D3', 'A3', 'F#4')), (2.6, 'G1', ('G2', 'D3', 'B3'))):
        s.music.add(pad(root, 3.0, .5, 480, .4, .8), t, .5)
        for i in range(7):
            s.music.add(piano(chord[(0, 1, 2, 1, 2, 1, 2)[i]], 1.4, .5), t + i * .37, .42, -.2 + .06 * i)
    s.music.add(bell('F#6', 3, .4), .1, .16, .3)
    s.music.add(pad('D2', 5.6, .5, 230, 1.6, .4), 4.6, .6)
    s.music.add(pad('Eb3', 4.4, .3, 420, 2.2, .3), 5.8, .22)
    s.dry.add(riser(2.0), CRY - 2.0, .2)
    # It cries, and she stands
    s.drums.add(boom(), CRY, 1.0)
    s.music.add(braam('D2', 2.4), CRY, .34)
    for i, t in enumerate(np.arange(CRY, 14.6, .55)):
        s.drums.add(taiko(0, i % 3), t, .36)
        for n in ('D4', 'Ab4', 'Eb5'):
            s.music.add(brass(n, .4, 1.5, .02), t, .08)
    s.music.add(braam('Bb1', 2.0), 12.4, .4)
    s.drums.add(boom(), 15.1, .9)
    # Black, one low note
    s.music.add(pad('D2', 3.4, .5, 240, .3, 1.0), BLACK, .55)
    s.drums.add(boom(), BLACK + .3, .6)
    # Her song
    bars(s, UNDER, BORDER, .875, .85, ('arpeggio', 'tune'))
    bars(s, BORDER, FEARED, .55, .85, ('arpeggio', 'choir'))
    bars(s, FEARED, SNEAK, .525, .7, ('arpeggio', 'tune'))
    # On tiptoe, then not
    beat = .46
    for i in range(int((GRAB - SNEAK) / beat)):
        s.music.add(pluck(('D3', 'A3', 'F3', 'A3', 'D3', 'Bb3', 'G3', 'A3')[i % 8], .5, .6), SNEAK + i * beat, .55, -.2 + .4 * (i % 2))
        s.dry.add(tick(.3, 4200), SNEAK + (i + .5) * beat, .14, .3)
    s.music.add(pad('D2', GRAB - SNEAK, .4, 220, .4, .3), SNEAK, .4)
    s.drums.add(boom(), GRAB + .15, .8)
    s.music.add(braam('D2', 1.2), GRAB + .15, .35)
    for i in range(int((HOUSES - GRAB - .5) / .165)):
        t = GRAB + .45 + i * .165
        s.music.add(spicc(('D4', 'D4', 'F4', 'D4', 'Ab4', 'G4', 'F4', 'E4')[i % 8], .1, .8), t, .3)
        if i % 3 == 0:
            s.drums.add(taiko(i % 2, i % 3), t, .42)
    # Walls grow, then the land
    bars(s, HOUSES, HOUSES + 3.1, .3875, .8, ('arpeggio', 'spicc'))
    bars(s, HOUSES + 3.1, SPREAD, .3875, .95, ('arpeggio', 'spicc', 'choir', 'drums'))
    s.dry.add(riser(2.4), SPREAD - 2.4, .24)
    s.drums.add(boom(), SPREAD + .5, 1.0)
    s.dry.add(crash(), SPREAD + .5, .5)
    bars(s, SPREAD + .5, CHOICE, .444, 1.05, ('arpeggio', 'tune', 'spicc', 'choir', 'drums', 'brass'))
    s.drums.add(boom(), CHOICE, .9)
    # Two notes that do not agree
    s.music.add(pad('D2', CHOICE + 4.6 - CHOICE, .5, 230, .2, .8), CHOICE, .55)
    for i in range(6):
        s.music.add(piano(('A4', 'Bb4')[i % 2], 1.6, .5), CHOICE + .2 + i * .72, .5, (-.4, .4)[i % 2])
    # The Core goes out: every breath of it lower
    for i, (t, chord) in enumerate(((0, ('D3', 'A3', 'F4')), (1.7, ('C3', 'G3', 'E4')), (3.4, ('Bb2', 'F3', 'D4')), (5.0, ('A2', 'E3', 'C#4')))):
        for n in chord:
            s.music.add(strings(n, 1.9, .6, a=.35, r=.6, cutoff=2300 - 380 * i), OUT + t, .34 - .05 * i)
            s.music.add(choir(n, 1.9, .6, 'uo', a=.4, r=.7), OUT + t, .26 - .04 * i)
        s.drums.add(boom(), OUT + t, .55 - .08 * i)
    # She can be heard: major, quite near
    for i, (n, d) in enumerate((('D4', 0), ('A4', .5), ('F#5', 1.0), ('E5', 2.0), ('D5', 2.6), ('A4', 3.4), ('D5', 4.2), ('F#5', 4.7), ('A5', 5.4))):
        s.music.add(piano(n, 3, .55), OUT + 6.9 + d * .95, .6, .1)
    s.music.add(pad('D3', END - OUT - 6.9, .4, 700, .9, 1.6), OUT + 6.8, .4)
    s.music.add(choir('F#4', 4.0, .5, 'ua', a=1.2, r=1.4), LOGO - .4, .22)
    return s.render(-17, False, 2.2)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
