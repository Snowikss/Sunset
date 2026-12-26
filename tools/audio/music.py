"""The score. One short theme (the Spark: A D E F# / E C# D) goes through every piece in a different light."""
from synth import *

# (note, beats)
SPARK_MAJOR = [('A4', 1), ('D5', 1), ('E5', 1.5), ('F#5', .5), ('E5', 1), ('C#5', 1), ('D5', 2)]
SPARK_ANSWER = [('A4', 1), ('D5', 1), ('E5', 1.5), ('F#5', .5), ('A5', 1.5), ('G5', .5), ('F#5', 2)]
SPARK_MINOR = [('A4', 1), ('D5', 1), ('E5', 1.5), ('F5', .5), ('E5', 1), ('C5', 1), ('D5', 2)]
SPARK_DARK = [('A4', 1), ('D5', 1), ('Eb5', 1.5), ('F5', .5), ('Eb5', 1), ('C5', 1), ('C#5', 2)]


def melody(mix, notes, at, beat, inst, gain=1.0, p=0.0, shift=0, hold=None, **kw):
    for note, b in notes:
        if note:
            f = shift + 69 + 12 * np.log2(hz(note) / 440)
            mix.add(inst(f, hold or b * beat, **kw), at + rng.uniform(0, 0.012), gain, p)
        at += b * beat
    return at


def chords(mix, prog, at, beat, beats, inst, gain=1.0, **kw):
    for ch in prog:
        for i, note in enumerate(ch):
            if inst in (pad, choir, strings):
                mix.add(inst(note, beats * beat, **kw), at, gain)
            else:
                mix.add(inst(note, beats * beat, **kw), at + i * 0.03, gain, (i / max(1, len(ch) - 1) - .5) * .6)
        at += beats * beat
    return at


def warm_circle():
    """Day inside the light: felt piano, slow and safe."""
    seed(11)
    beat = 60 / 66
    bar = 4 * beat
    prog = [['D3', 'A3', 'E4'], ['B2', 'F#3', 'D4'], ['G2', 'D3', 'B3'], ['A2', 'E3', 'B3'],
            ['D3', 'A3', 'F#4'], ['F#2', 'C#3', 'A3'], ['G2', 'D3', 'A3'], ['A2', 'E3', 'C#4']]
    m = Mix(bar * 30 + 10)
    chords(m, prog * 3 + prog[:4], bar * 2, beat, 4, pad, .20, cutoff=700, a=1.6, r=2.4)
    arp = [0, 1, 2, 1, 2, 1]
    for b in range(28):
        ch = prog[b % 8]
        if b >= 26:
            break
        dens = 0.5 if b < 4 else 1
        for i, k in enumerate(arp):
            if dens < 1 and i % 2:
                continue
            m.add(piano(ch[k], beat * 1.8, .34 + .1 * (i == 0) + rng.uniform(-.03, .03)), bar * (b) + i * beat * 4 / 6 + rng.uniform(0, .015), .62, -.35 + .12 * k)
    for start, mot, g in ((4, SPARK_MAJOR, .8), (6, SPARK_ANSWER, .8), (12, SPARK_MAJOR, .85), (14, SPARK_ANSWER, .9), (20, SPARK_MAJOR, .7), (24, SPARK_MAJOR, .55)):
        melody(m, mot, bar * start, beat, piano, g, .22, vel=.62)
    for b in (8, 10, 16, 17, 18, 19, 22):
        for i in range(3):
            m.add(bell(rng.choice(['D6', 'A5', 'E6', 'F#6']), 3.2, .35), bar * b + beat * rng.uniform(0, 4), .16, rng.uniform(-.8, .8))
    for b, note in ((16, 'F#4'), (17, 'E4'), (18, 'D4'), (19, 'C#4')):
        m.add(strings(note, bar, .4, a=.9, r=1.2, cutoff=1300), bar * b, .30)
    m.add(piano('D3', 5, .4), bar * 28, .6)
    m.add(piano('A3', 5, .35), bar * 28 + .08, .6)
    m.add(piano('D5', 6, .4), bar * 28 + .5, .6)
    return master(reverb(m.buf, 3.2, .30, 4200)[:len(m.buf)], -21)


def ember_night():
    """Night inside the light: few notes, long silences, something breathing underneath."""
    seed(12)
    beat = 60 / 54
    bar = 4 * beat
    prog = [['D2', 'A2', 'F3'], ['Bb1', 'F2', 'D3'], ['G2', 'D3', 'Bb3'], ['A2', 'E3', 'C4']]
    m = Mix(bar * 25 + 9)
    chords(m, prog * 6, 0, beat, 4, pad, .26, cutoff=520, a=2.2, r=3)
    melody(m, SPARK_MINOR, bar * 2, beat, bell, .34, .3, hold=5, vel=.5)
    melody(m, SPARK_MINOR, bar * 8, beat, piano, .62, -.2, vel=.5)
    melody(m, [('F5', 2), ('E5', 1), ('D5', 1), ('C5', 2), ('A4', 2)], bar * 11, beat, piano, .55, -.15, vel=.45)
    melody(m, SPARK_MINOR, bar * 17, beat, bell, .30, .4, shift=12, hold=5, vel=.45)
    melody(m, SPARK_MINOR, bar * 20, beat, piano, .5, 0, shift=-12, vel=.5)
    for b in range(1, 23):
        m.add(piano(prog[b % 4][0], bar, .34), bar * b, .5, -.1)
        if rng.random() < .5:
            m.add(piano(prog[b % 4][2], beat * 2, .25), bar * b + beat * 2.5, .45, .35)
    for b in (5, 13, 14, 22):
        m.add(choir(prog[b % 4][2], bar, .4, 'um', a=2, r=2.5), bar * b, .22)
    m.add(piano('D3', 6, .35), bar * 24, .55)
    return master(reverb(m.buf, 4.2, .36, 3600)[:len(m.buf)], -22.5)


def beyond_wall():
    """Outside the light: the theme is still there, but wrong."""
    seed(13)
    dur = 118
    m = Mix(dur)
    t = tl(dur)
    drone = sum(np.sin(2 * np.pi * np.cumsum(f * (1 + wander(dur, .15, .008))) / SR) * g for f, g in ((36.7, .35), (55.2, .30), (73.9, .35), (110.6, .28), (147.4, .12)))
    m.add(drone * (.75 + .25 * np.sin(2 * np.pi * .07 * t)) * env(dur, 8, 12), 0, .20)
    air = bp(noise(dur), 250, 900) * (0.5 + wander(dur, .25, .5))
    m.add(np.stack([air, np.roll(air, 9000)], 1) * env(dur, 6, 10)[:, None], 0, .07)
    for at, notes in ((10, ('D3', 'Eb3')), (31, ('A2', 'Bb2')), (52, ('F3', 'E3')), (74, ('D3', 'Eb3', 'A3')), (95, ('C3', 'Db3'))):
        for n in notes:
            m.add(choir(n, 11, .5, 'uo', a=4, r=5, vib=.011), at, .30)
    beat = 1.45
    for at, shift, g in ((20, 0, .5), (62, -12, .55), (88, 0, .38)):
        for off, d in ((0, 0), (.02, -.28)):
            melody(m, SPARK_DARK, at + off, beat, piano, g, .2 - off * 10, shift=shift + d, vel=.45)
    # reversed notes that swell out of nothing
    for at, n in ((17, 'A3'), (44, 'Eb4'), (59, 'D4'), (84, 'Bb3'), (104, 'A3')):
        m.add(piano(n, 3.0, .6)[::-1], at, .45, rng.uniform(-.7, .7))
    for _ in range(9):
        w = varfilter_noise(1.8, np.linspace(rng.uniform(180, 420), rng.uniform(150, 600), n_of(1.8)), 24) * env(1.8, .6, .9)
        m.add(w / np.max(np.abs(w)), rng.uniform(5, dur - 8), .05, rng.uniform(-.9, .9))
    for at in (27, 49.5, 70, 92):
        m.add(drum(60, 28, 2.4, .7, .05), at, .42)
        m.add(drum(60, 28, 2.4, .5, .05), at + .55, .34)
    return master(reverb(m.buf, 5.0, .42, 2600)[:n_of(dur)] * env(dur, .5, 7)[:, None], -21.5)


def awakening():
    """The opening scene. Cold for half a minute, then the light comes on."""
    seed(14)
    dur = 132
    m = Mix(dur)
    t = tl(dur)
    m.add(sum(np.sin(2 * np.pi * f * t) * g for f, g in ((36.7, .35), (73.4, .4), (55, .2), (110, .25), (146.8, .12))) * points(dur, [(0, 0), (8, 1), (28, 1), (34, .35), (dur - 10, .3), (dur, 0)]), 0, .17)
    wind = bp(noise(dur), 200, 1400) * (0.6 + wander(dur, .3, .4)) * points(dur, [(0, .2), (6, 1), (26, .8), (36, .12), (dur, .05)])
    m.add(np.stack([wind, np.roll(wind, 12000)], 1), 0, .10)
    for at, n in ((9, 'A4'), (16, 'D5'), (23, 'Eb5')):
        m.add(bell(n, 6, .4, 2.76), at, .28, rng.uniform(-.6, .6))
    # the swell into the first light (fade-in starts near 30 s, the Core wakes at 32 s)
    sw = 7.0
    for n in ('D3', 'A3', 'D4'):
        m.add(strings(n, sw, .5, a=sw * .9, r=.8, cutoff=1500, trem=7), 25, .32)
    m.add(drum(80, 32, 3, .9, .1), 32, .6)
    beat = 60 / 60
    prog = [['D3', 'A3', 'F#4'], ['B2', 'F#3', 'D4'], ['G2', 'D3', 'B3'], ['A2', 'E3', 'C#4']]
    chords(m, (prog * 6)[:22], 32, beat, 4, pad, .24, cutoff=800, a=1.6, r=2.5)
    chords(m, [prog[0], prog[2]], 32, beat, 8, choir, .20, vowels='oa', a=2.5, r=3)
    melody(m, SPARK_MAJOR, 36, beat, bell, .34, .2, hold=5)
    melody(m, SPARK_MAJOR, 52, beat, piano, .75, 0, vel=.6)
    melody(m, SPARK_ANSWER, 60, beat, piano, .8, 0, vel=.65)
    for b in range(4, 20):
        ch = prog[b % 4]
        for i, k in enumerate((0, 1, 2, 1)):
            m.add(piano(ch[k], beat * 1.5, .32), 32 + b * 4 + i, .5, -.3)
    # the shadow in the middle: same chords, wrong note
    for n in ('Eb3', 'Bb3'):
        m.add(choir(n, 8, .5, 'u', a=3, r=4, vib=.012), 82, .22)
    chords(m, prog, 96, beat, 4, strings, .26, a=1.2, r=1.6, cutoff=1500)
    melody(m, SPARK_MAJOR, 98, beat, piano, .8, .1, vel=.65)
    melody(m, SPARK_ANSWER, 106, beat, piano, .8, .1, vel=.6)
    m.add(piano('D5', 6, .45), 119, .6)
    m.add(piano('A3', 6, .4), 119.05, .6)
    return master(reverb(m.buf, 4.0, .34, 4200)[:n_of(dur)] * env(dur, 1, 5)[:, None], -20.5)


def rekindling():
    """Ignition: a pulse that keeps climbing. Loops."""
    seed(15)
    beat = 60 / 100
    bar = 4 * beat
    bars = 40
    m = Mix(bar * bars + 5)
    prog = [['D3', 'A3', 'F4'], ['Bb2', 'F3', 'D4'], ['F2', 'C3', 'A3'], ['C3', 'G3', 'E4'],
            ['D3', 'A3', 'F4'], ['G2', 'D3', 'Bb3'], ['Bb2', 'F3', 'D4'], ['A2', 'E3', 'C#4']]
    level = lambda b: (0 if b < 8 else 1 if b < 16 else 2 if b < 32 else 1)
    cache = {}
    for b in range(bars):
        ch = [69 + 12 * np.log2(hz(n) / 440) for n in prog[b % 8]]
        seqn = [ch[0], ch[1], ch[2], ch[1], ch[0] + 12, ch[1], ch[2], ch[1]]
        lv = level(b)
        for i in range(8):
            k = round(seqn[i], 2)
            if k not in cache:
                cache[k] = strings(k, beat * .32, .6, a=.012, r=.16, cutoff=2400), pluck(k, .5, .5)
            acc = 1.0 if i in (0, 3, 6) else .62
            at = b * bar + i * beat / 2
            if lv >= 1:
                m.add(cache[k][0], at, .34 * acc)
            m.add(cache[k][1], at, .34 * acc, .4 if i % 2 else -.4)
        for n in prog[b % 8]:
            m.add(pad(n, bar, .4, cutoff=900 + 500 * lv, a=.5, r=.9), b * bar, .20)
        m.add(strings(ch[0] - 12, bar * .95, .6, a=.06, r=.3, cutoff=900), b * bar, .30)
        if lv >= 1:
            m.add(drum(95, 40, 1.0, .8), b * bar, .42)
            m.add(drum(110, 52, .7, .6), b * bar + beat * 2.5, .28, .2)
        if lv >= 2:
            m.add(drum(95, 40, .9, .8), b * bar + beat * 2, .36)
            for i in range(8):
                m.add(tick(.3, 5200), b * bar + i * beat / 2, .22 if i % 2 else .12, .5)
        if b in (15, 31, 39):
            for i in range(8):
                m.add(drum(130, 60, .5, .5 + i * .05), b * bar + beat * 2 + i * beat / 4, .20 + .02 * i, -.3 + i * .08)
    for start, g in ((8, .34), (24, .42)):
        for k, ns in enumerate((SPARK_MINOR, SPARK_ANSWER)):
            ns = [(n.replace('F#', 'F'), d * 2) for n, d in ns]
            melody(m, ns, (start + k * 4) * bar, beat, strings, g, 0, vel=.7, a=.12, r=.5, cutoff=3000)
            if start == 24:
                melody(m, ns, (start + k * 4) * bar, beat, bell, .16, .3, shift=12, hold=3)
    for b in range(16, 32):
        for n in prog[b % 8][1:]:
            m.add(choir(n, bar, .5, 'ao', a=.4, r=.8), b * bar, .22)
    wet = reverb(m.buf, 2.6, .24, 5000)
    return master(fold_loop(wet, bar * bars), -18.5)


def siege():
    """Shadows at the gate. Loops."""
    seed(16)
    beat = 60 / 128
    bar = 4 * beat
    bars = 40
    m = Mix(bar * bars + 4)
    roots = ['D2', 'D2', 'Eb2', 'D2', 'Bb1', 'Bb1', 'C2', 'C#2']
    stab = {'D2': ['D3', 'F3', 'A3'], 'Eb2': ['Eb3', 'G3', 'Bb3'], 'Bb1': ['D3', 'F3', 'Bb3'], 'C2': ['Eb3', 'G3', 'C4'], 'C#2': ['E3', 'G3', 'Bb3']}
    cache = {}
    for b in range(bars):
        r = roots[(b // 2 if b >= 24 else b) % 8]
        f = 69 + 12 * np.log2(hz(r) / 440)
        full = 8 <= b < 20 or b >= 24
        for i in range(16):
            acc = i in (0, 3, 6, 8, 11, 14)
            note = f + 12 + (1 if i in (6, 14) and b % 4 == 3 else 0)
            key = (round(note, 2), acc)
            if key not in cache:
                cache[key] = strings(note, beat * .16, .7, a=.008, r=.09, cutoff=2600 if acc else 1200)
            if b >= 2:
                m.add(cache[key], b * bar + i * beat / 4, .42 if acc else .20)
        for i in (0, 6, 12) if not full else (0, 3, 6, 8, 12, 14):
            m.add(drum(105 if i else 85, 42 if i else 34, .9, .9), b * bar + i * beat / 4, .46 if i == 0 else .32, -.2 + .05 * (i % 5))
        if full:
            for i in (4, 12):
                m.add(hp(drum(210, 130, .35, .7, .9), 140), b * bar + i * beat / 4, .26, .25)
            for i in range(0, 16, 2):
                m.add(tick(.3, 6500), b * bar + i * beat / 4, .15, -.5)
        m.add(strings(f, bar, .7, a=.03, r=.3, cutoff=700), b * bar, .34)
        if b % 4 == 3 or b >= 32:
            for n in stab[r]:
                m.add(strings(n, beat * .7, .7, a=.02, r=.3, cutoff=3200), b * bar, .20)
                m.add(choir(n, beat * 1.2, .6, 'a', a=.05, r=.5), b * bar, .20)
    hero = [(n, d * 2) for n, d in SPARK_MINOR]
    melody(m, hero, 12 * bar, beat, strings, .38, 0, vel=.8, a=.06, r=.4, cutoff=3400)
    melody(m, hero, 32 * bar, beat, strings, .42, 0, vel=.8, a=.06, r=.4, cutoff=3400)
    melody(m, hero, 32 * bar, beat, strings, .28, 0, shift=-12, vel=.8, a=.06, r=.4, cutoff=2400)
    for n in ('D3', 'Eb3', 'A3'):
        m.add(choir(n, bar * 3.6, .6, 'oa', a=2.5, r=.8, vib=.01), 20 * bar, .28)
    return master(fold_loop(reverb(m.buf, 1.9, .20, 5000), bar * bars), -18)


def creeping():
    """Something is moving toward the Core. Slow, close to the ground. Loops."""
    seed(17)
    beat = 60 / 72
    bar = 4 * beat
    bars = 26
    m = Mix(bar * bars + 6)
    for b in range(bars):
        for i, g in ((0, .5), (.5, .34)):
            m.add(drum(58, 30, 1.4, .8, .04), b * bar + i * beat, g)
        for i in range(8):
            if (b * 8 + i) % 5 != 3:
                m.add(tick(.3, 2600 if i % 2 else 3600), b * bar + i * beat / 2, .13, .55 * (-1) ** i)
        low = ['D2', 'D2', 'Eb2', 'D2', 'F2', 'E2', 'Eb2', 'C#2'][b // 2 % 8]
        m.add(strings(low, bar, .6, a=.5, r=.8, cutoff=600), b * bar, .42)
        m.add(pluck(low, 1.6, .7, 700), b * bar, .5, -.2)
        m.add(pluck(69 + 12 * np.log2(hz(low) / 440) + 12, 1.2, .6, 900), b * bar + beat * 2.5, .34, .2)
    for b, ns in ((4, ('A3', 'Bb3')), (9, ('D4', 'Eb4')), (14, ('A3', 'Bb3', 'E4')), (20, ('F3', 'Gb3', 'C4'))):
        for n in ns:
            m.add(strings(n, bar * 3, .5, a=2.5, r=2.5, cutoff=1900, trem=8.5), b * bar, .16)
            m.add(choir(n, bar * 3, .5, 'um', a=3, r=3, vib=.012), b * bar, .18)
    for b in (7, 18):
        melody(m, SPARK_DARK, b * bar, beat * 1.0, piano, .5, .15, shift=-12, vel=.5)
    for b in (3, 8, 12, 17, 23):
        c = varfilter_noise(1.5, np.linspace(90, 320, n_of(1.5)) * (1 + .3 * np.sin(2 * np.pi * 11 * tl(1.5))), 18) * env(1.5, .3, .7)
        m.add(c / np.max(np.abs(c)), b * bar + beat, .12, rng.uniform(-.8, .8))
    return master(fold_loop(reverb(m.buf, 3.4, .30, 3000), bar * bars), -20)



def hollow():
    """Under the ground: the theme is only remembered. A low string, single piano notes that the stone gives back, long nothing."""
    seed(17)
    beat = 60 / 46
    bar = 4 * beat
    m = Mix(bar * 21 + 10)
    for b, note in ((0, 'D2'), (4, 'C2'), (8, 'Bb1'), (12, 'D2'), (16, 'G1')):
        m.add(pad(note, bar * 4, .5, cutoff=420, a=4.5, r=4.5), b * bar, .15)
        m.add(pad(12 + 69 + 12 * np.log2(hz(note) / 440), bar * 4, .5, cutoff=520, a=5, r=4.5), b * bar, .13)
        m.add(strings(note, bar * 3, .5, a=4, r=4, cutoff=520), (b + .5) * bar, .10)

    def echo(note, at, vel=.5, p=0.0):
        """A note and what comes back from the passage, darker every time."""
        for k in range(4):
            m.add(lp(piano(note, 2.6, vel, 1.3), (5000, 1500, 900, 600)[k]), at + k * beat * 1.5, .85 * .55 ** k, p + (-.55, .55)[k % 2] * (k > 0))

    for b, note, v in ((1.5, 'A3', .5), (2.25, 'D4', .5), (3, 'E4', .45), (6, 'F4', .5), (6.75, 'E4', .4), (7.5, 'C4', .42), (10, 'A3', .45), (10.5, 'D4', .5),
                       (11.25, 'Eb4', .42), (15, 'D4', .4), (17, 'A3', .45), (17.75, 'D4', .4), (18.5, 'E4', .34)):
        echo(note, b * bar, v, rng.uniform(-.25, .25))
    for b, ns in ((4.5, ('G3', 'C4')), (12.5, ('A3', 'Eb4'))):
        for n in ns:
            m.add(choir(n, bar * 1.6, .4, 'um', a=3.5, r=3.5, vib=.004), b * bar, .20)
    for b in (5.2, 9.1, 13.8, 19):
        m.add(bell(rng.choice(['D6', 'A5']), 3.5, .3, 2.76), b * bar, .10, rng.uniform(-.8, .8))
    return master(reverb(m.buf, 4.2, .42, 2600)[:len(m.buf)] * env(bar * 21 + 10, 1.5, 7)[:, None], -23)


TRACKS = {
    'hollow': (hollow, False),
    'warm_circle': (warm_circle, False),
    'ember_night': (ember_night, False),
    'beyond_wall': (beyond_wall, False),
    'awakening': (awakening, False),
    'rekindling': (rekindling, True),
    'siege': (siege, True),
    'creeping': (creeping, True),
}
