"""The sound bed of the second phone teaser, written to its cut (tools/tale_cut.py): steps and a lantern in the dead wood, then a low pulse at 120 bpm
that gains a voice with every new picture (6 s, 12, 16.5, 20.5, 24.5), then nothing again at 32.
Run: python3 tools/audio/tale.py out.wav"""
import sys
import wave

from epic import *
from effects import crack

TURNS = (6, 12, 16.5, 20.5, 24.5, 28)


def step(i, hard=1.0):
    """A boot on dry ash."""
    seed(900 + i)
    x = bp(noise(.16), 180, 1400) * env(.16, .004, .13, 2) + .6 * np.concatenate([np.zeros(n_of(.05)), bp(noise(.11), 900, 4200) * env(.11, .01, .09, 2)])[:n_of(.16)]
    return x / np.max(np.abs(x)) * hard


def score():
    s = Score(120, 18.5, tail=1)
    seed(41)

    # The walk: 1.7 steps a second until 3.3 s, then nobody moves. The take is cut 0.3 s in.
    for i in range(6):
        t = (i + 1) / 1.7 - .3
        if t < 3.4:
            s.dry.add(step(i, .8), t, .30, -.15 if i % 2 else .15)
            s.dry.add(tick(.3, 5200), t + .09, .10, .4)
    s.music.add(pad('D2', 4.4, .5, 260, .5, .5), 0, .5)
    for t, k, g in ((4.25, 1.0, .5), (4.42, .8, .35), (5.05, 1.2, .6), (5.12, .9, .5), (5.5, .7, .9)):       # her neck
        s.dry.add(crack(k), t, g, .2)

    # From 6 s: the pulse
    s.drums.add(boom(), 6, 1.0)
    s.music.add(braam('D2', 2.4), 6, .5)
    roots = ['D2', 'D2', 'Bb1', 'Bb1', 'F1', 'F1', 'C2', 'C2', 'D2', 'D2', 'Bb1', 'Bb1', 'G1', 'G1', 'A1', 'A1', 'D2', 'D2', 'Bb1', 'Bb1', 'F1', 'F1', 'C2', 'C2', 'D2', 'D2']
    chords = {'D2': ('D3', 'A3', 'F4'), 'Bb1': ('Bb2', 'F3', 'D4'), 'F1': ('F2', 'C3', 'A3'), 'C2': ('C3', 'G3', 'E4'), 'G1': ('G2', 'D3', 'Bb3'), 'A1': ('A2', 'E3', 'C#4')}
    for sec in range(6, 32):
        root, c = roots[sec - 6], [midi(n) for n in chords[roots[sec - 6]]]
        level = sum(sec >= t for t in TURNS)
        for i in range(4):
            s.dry.add(bass(root if i else root, .21, 500 + 260 * level), sec + i * .25, .24 if i % 2 == 0 else .16)
        s.drums.add(taiko(0, sec % 3), sec, .34 + .03 * level)
        if level >= 2:
            s.drums.add(taiko(1, sec % 3), sec + .75, .22)
            s.music.add(piano(round(c[sec % 3] + 12, 2), 1.4, .5), sec + .5, .4, .2)
        if level >= 3:
            for i in range(4):
                s.music.add(spicc(round(c[(0, 1, 2, 1)[i]] + 12, 2), .1, .6), sec + i * .25, .24)
                s.dry.add(hat(False), sec + i * .25, .13 if i % 2 else .07, .3)
        if level >= 4:
            s.drums.add(snare(sec % 3), sec + .5, .2 + .06 * (level - 4))
        if sec % 2 == 0:
            s.music.add(strings(round(c[2], 2), 2.0, .5, a=.3, r=.4, cutoff=1500 + 400 * level), sec, .16 + .05 * level)
            if level >= 5:
                s.music.add(choir(round(c[1] + 12, 2), 2.0, .7, 'a', a=.2, r=.4), sec, .3)
                s.music.add(brass(round(c[0], 2), 1.8, 1.2, .05), sec, .3)
    for t in TURNS[1:]:
        s.drums.add(boom(), t, .7)
        s.dry.add(riser(.9), t - .9, .18)
    s.dry.add(crash(), 24.5, .5)
    s.dry.add(crash(), 28, .5)

    # 32: the wood again. One note stays.
    s.drums.add(boom(), 32, .8)
    s.music.add(pad('D2', 4.5, .5, 260, .1, 1.2), 32, .6)
    s.music.add(piano('D5', 3, .4), 32.5, .4, .2)
    s.music.add(piano('C#5', 3, .35), 34.2, .35, -.2)
    return s.render(-16.5, False, 1.8)


if __name__ == '__main__':
    x = np.clip(score(), -1, 1)
    with wave.open(sys.argv[1], 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
