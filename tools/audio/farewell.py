"""The score of the sketch about the funeral, written to its cut (tools/farewell_cut.py): a small waltz of those who mourn, nothing at all when they
turn round, and plucked strings when they run.
Run: python3 tools/audio/farewell.py out.wav"""
import sys
import wave

from epic import *

MOURN, TURN, RUN, BACK, LAST = 7.0, 24.5, 29.4, 32.3, 36.4
BEAT = .5


def humming(note, d, v=.6):
    return choir(note, d, v, 'uu', a=.12, r=.35, voices=4, vib=.012, breath=.05)


def score():
    s = Score(120, 21, tail=2)
    seed(71)
    s.music.add(pad('D2', 5.2, .5, 240, .6, .3), 0, .55)
    s.music.add(pad('Eb3', 2.9, .35, 420, 2.2, .1), 2.4, .3)

    # the waltz: 1.5 s a bar
    chords = [('D3', 'F3', 'A3'), ('G2', 'Bb3', 'D4'), ('A2', 'C#4', 'E4'), ('D3', 'F3', 'A3')] * 3
    tune = [('A4', 2), ('F4', 1), ('G4', 2), ('D4', 1), ('E4', 1), ('F4', 1), ('E4', 1), ('D4', 3),
            ('D5', 2), ('A4', 1), ('Bb4', 2), ('G4', 1), ('A4', 1), ('G4', 1), ('E4', 1), ('F4', 3),
            ('A4', 2), ('F4', 1), ('G4', 2), ('D4', 1), ('E4', 1), ('F4', 1), ('C#4', 1), ('D4', 2)]
    t = MOURN
    for i, (low, a, b) in enumerate(chords):
        at = MOURN + i * 3 * BEAT
        if at + 1.4 > TURN:
            break
        s.music.add(pluck(low, .9, .6, 900), at, .55)
        for k in (1, 2):
            for n in (a, b):
                s.music.add(pluck(n, .5, .4, 1300), at + k * BEAT, .3, .25)
        s.music.add(strings(low, 1.5, .4, a=.2, r=.4, cutoff=700), at, .14)
    for i, (n, d) in enumerate(tune):
        if t + d * BEAT > TURN:
            break
        wobble = float(rng.uniform(-.12, .12))        # they do not sing very well
        s.music.add(humming(round(midi(n) + wobble, 2), round(d * BEAT, 2)), t, .5, -.2)
        if i >= 8:
            s.music.add(humming(round(midi(n) - 5 - wobble, 2), round(d * BEAT, 2), .4), t + .04, .28, .3)
        t += d * BEAT
    s.dry.add(pluck('C#4', .35, .7, 1700), TURN - .02, .5)        # and breaks off

    # everybody runs
    run = ['D4', 'F4', 'A4', 'D5', 'C#5', 'A4', 'E4', 'C#4', 'D4', 'F4', 'A4', 'D5', 'F5', 'D5', 'A4', 'F4', 'E4', 'C#4', 'A3', 'C#4', 'D4']
    for i, n in enumerate(run):
        s.music.add(pluck(n, .16, .8, 2600), RUN + i * .125, .6 * (1 - i / 34), (-1) ** i * .3)
        if i % 2 == 0:
            s.dry.add(taiko(2, i % 3), RUN + i * .125, .16 * (1 - i / 26))
    # one comes back on tiptoe, takes its own and goes
    for i, n in enumerate(['A3', 'Bb3', 'A3', 'Bb3', 'A3', 'C#4', 'D4']):
        s.music.add(pluck(n, .14, .6, 1500), BACK + i * .22, .5)
    for i, n in enumerate(['D5', 'C#5', 'A4', 'F4', 'E4', 'D4']):
        s.music.add(pluck(n, .14, .7, 2300), 35.1 + i * .11, .45)
    # the end of the waltz, for one
    for n, at in (('A4', 0), ('F4', .5), ('E4', 1.0), ('D4', 1.5)):
        s.music.add(piano(n, 1.6, .5), LAST + at, .7)
    for n in ('D3', 'A3', 'F#4'):
        s.music.add(pluck(n, 2.0, .6, 1500), LAST + 1.5, .5)
    return s.render(-19, False, 1.2)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
