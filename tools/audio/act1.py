"""The sounds and the music of act 1: velvet, wood and breath for the shadow; glass and bells for the light."""
from music import SPARK_DARK, SPARK_MINOR, melody
from synth import *


def _wet(x, size=1.4, wet=.28, bright=4200):
    return mono(reverb(x, size, wet, bright))


def _mix(d, *parts):
    """parts: (samples, at, gain)"""
    out = np.zeros(n_of(d))
    for x, at, g in parts:
        x = x if x.ndim == 1 else mono(x)
        i = n_of(at)
        k = min(len(x), len(out) - i)
        if k > 0:
            out[i:i + k] += x[:k] * g
    return out


def _sweep(d, pts, q=1.2):
    return varfilter_noise(d, points(d, pts), q)


def _breath(d, lo=300, hi=1400, a=.3):
    return bp(noise(d), lo, hi) * env(d, a, d - a, 1.4)


# ---------------------------------------------------------------- the circle

def circle_open():
    """The sign lights up in the palm, the circle turns open, the last stone falls into place."""
    d = 2.4
    turn = _sweep(1.5, [(0, 160), (.5, 700), (1.2, 380), (1.5, 200)]) * points(1.5, [(0, 0), (.45, 1), (1.2, .5), (1.5, 0)])
    stones = [(drum(150 - 8 * i, 70, .18, .5, .5), .35 + .11 * i + .012 * i * i, .30 + .03 * i) for i in range(7)]
    return finish(_wet(_mix(d, (bell('D5', 2.0, .4, 2.0), .02, .35), (bell('A5', 1.8, .3, 2.0), .12, .22), (turn, .1, .5), *stones,
                            (drum(90, 42, .9, .9, .2), 1.3, .8), (choir('D3', .9, .4, 'ou', a=.5, r=.8), .5, .7)), 2.0, .32), .7)


def circle_short():
    return finish(_wet(_mix(.9, (_sweep(.4, [(0, 240), (.2, 800), (.4, 300)]) * env(.4, .15, .25), 0, .5), (drum(110, 60, .4, .6, .2), .16, .6), (bell('A4', .7, .3, 2.0), .1, .18))), .5)


def circle_over():
    return finish(_mix(.18, (pluck('D5', .16, .5, 900), 0, 1), (bp(noise(.05), 1500, 4000) * env(.05, .002, .045), 0, .08)), .22)


def circle_pick():
    return finish(_wet(_mix(.9, (pluck('D4', .6, .6, 1100), 0, .8), (pluck('A4', .6, .5, 1200), .07, .6), (_breath(.5, 250, 1200, .1), 0, .25)), 1.1), .5)


def circle_back():
    return finish(_wet(_mix(.8, (pluck('A4', .5, .5, 1000), 0, .6), (pluck('D4', .6, .6, 900), .07, .8)), 1.1), .42)


def circle_lock():
    return finish(_wet(_mix(.5, (drum(190, 120, .12, .7, .9), 0, .8), (drum(170, 105, .14, .6, .8), .1, .6), (hp(noise(.06), 2500) * env(.06, .002, .05), .1, .10)), .6, .15), .45)


def note():
    """A card slides in: cloth, then one soft note."""
    return finish(_wet(_mix(1.1, (_sweep(.35, [(0, 500), (.2, 1500), (.35, 700)], .8) * env(.35, .12, .2), 0, .22), (pluck('F4', .8, .5, 1000), .26, .7), (bell('C5', .8, .3, 2.0), .30, .16)), 1.2), .38)


# ---------------------------------------------------------------- hands

def take_thing():
    rub = bp(noise(.35), 500, 2600) * points(.35, [(0, 0), (.04, 1), (.12, .3), (.2, .8), (.35, 0)])
    return finish(_mix(.45, (rub, 0, .5), (drum(210, 130, .12, .6, .5), .13 + rng.uniform(0, .03), .5)), .5)


def give_things():
    """What is brought sinks into the dark: it swallows softly and hums with content."""
    d = 2.2
    return finish(_wet(_mix(d, (drum(95, 40, .7, .9, .1), 0, .9), (_sweep(.9, [(0, 900), (.9, 130)]) * env(.9, .05, .8), 0, .4), (choir('D3', 1.0, .5, 'uo', a=.3, r=.9), .2, .9),
                            (choir('A3', .9, .4, 'uo', a=.4, r=.8), .35, .6)), 1.8, .3), .65)


def lamp_out():
    """A pinch of the wick, a thin thread of smoke, and the dark takes a breath of relief."""
    d = 1.5
    return finish(_wet(_mix(d, (hp(noise(.22), 2600) * env(.22, .004, .2, 2), 0, .5), (crackle(.5, 40), .02, .5), (_breath(1.1, 200, 900, .35), .25, .45), (pluck('D3', .8, .5, 600), .05, .5)), 1.2), .55)


def lamp_lit():
    return finish(_wet(_mix(1.2, (_sweep(.3, [(0, 600), (.3, 2600)]) * env(.3, .1, .18), 0, .35), (bell('E5', 1.0, .4), .16, .35), (bell('B5', .9, .3), .2, .2), (crackle(.8, 20), .15, .4)), 1.0), .5)


def flower():
    x = [(pluck(n, .7, .5, 1500), .1 * i, .6) for i, n in enumerate(('D4', 'F4', 'A4', 'C5'))]
    return finish(_wet(_mix(1.6, *x, (bp(noise(.5), 900, 3000) * env(.5, .1, .35), 0, .10)), 1.5), .45)


def build():
    return finish(_mix(.35, (drum(rng.uniform(180, 240), 95, .22, .8, .8), 0, .9), (bp(noise(.07), 800, 3000) * env(.07, .002, .06), 0, .25)), .5)


def stage():
    """A part of the town hall stands: timber settles, and the house hums."""
    d = 3.2
    return finish(_wet(_mix(d, (drum(120, 45, .8, 1, .4), 0, .9), (drum(140, 60, .5, .8, .5), .22, .6), (choir('D3', 1.6, .5, 'oa', a=.5, r=1.1), .3, .8), (choir('F3', 1.5, .4, 'oa', a=.6, r=1.1), .5, .6),
                            (choir('A3', 1.4, .4, 'oa', a=.7, r=1.1), .7, .6), (bell('D5', 2.0, .3, 2.0), .9, .2)), 2.2, .32), .75)


# ---------------------------------------------------------------- to be seen

def notice():
    """Somebody turned a head: a dry inhale and a thin string. Not loud."""
    d = 1.1
    return finish(_wet(_mix(d, (_sweep(.5, [(0, 500), (.5, 2200)], .9) * points(.5, [(0, 0), (.42, 1), (.5, 0)]), 0, .28), (strings('C#5', .5, .4, a=.25, r=.3, trem=11), .2, .55)), .9, .2), .42)


def alarm():
    """Hand bells all over the village, out of step."""
    d = 3.2
    parts = []
    for k, (n, gap, g) in enumerate((('A4', .31, .5), ('C5', .37, .35), ('E5', .29, .22))):
        t = .03 * k
        while t < 2.3:
            parts.append((bell(n, .9, .6, 2.76, 1.2), t, g * (1 - .25 * t / 2.3)))
            t += gap * rng.uniform(.93, 1.07)
    return finish(_wet(_mix(d, *parts, (drum(80, 40, .8, .8, .2), 0, .6)), 1.6, .25), .7)


def calm():
    return finish(_wet(_mix(1.8, (_breath(1.5, 180, 800, .5), 0, .5), (pluck('D3', 1.2, .5, 700), .3, .6), (pluck('A3', 1.2, .4, 700), .5, .4)), 1.5), .4)


def caught():
    """Light in the eyes, then a pull back into the dark."""
    d = 1.9
    burst = hp(noise(.5), 1500) * env(.5, .005, .45, 2)
    pull = _sweep(1.1, [(0, 2600), (.5, 700), (1.1, 90)]) * points(1.1, [(0, .2), (.35, 1), (1.1, 0)])
    return finish(_wet(_mix(d, (burst, 0, .30), (bell('G#5', .8, .5), 0, .25), (pull, .2, .8), (drum(100, 32, .9, 1, .2), 1.0, .9)), 1.4), .7)


# ---------------------------------------------------------------- land and raids

def land():
    """The dark takes one more piece: roots creep, small bells of grass."""
    return finish(_wet(_mix(1.4, (bp(noise(.9), 150, 900) * points(.9, [(0, 0), (.2, 1), (.4, .3), (.6, .8), (.9, 0)]), 0, .5), (pluck(rng.choice(['D4', 'F4', 'G4', 'A4']), .8, .4, 900), .2, .5),
                            (drum(90, 45, .4, .5, .1), .05, .5)), 1.2), .42)


def tear():
    """The curtain of light gives way: a long silk rip, glass dust, low relief."""
    d = 4.0
    rip = _sweep(1.6, [(0, 3200), (.4, 1400), (.9, 3800), (1.6, 700)], .9) * points(1.6, [(0, 0), (.05, 1), (.3, .5), (.8, 1), (1.6, 0)])
    dust = [(bell(rng.choice(['E6', 'G6', 'B6', 'A6', 'D7']), .7, .3), .3 + rng.uniform(0, 1.8), .16) for _ in range(16)]
    return finish(_wet(_mix(d, (rip, 0, .5), *dust, (drum(85, 30, 1.6, 1, .1), .9, .9), (choir('D2', 1.6, .6, 'ou', a=.5, r=1.2), .9, .9)), 2.4, .35), .8)


def gate_touch():
    return finish(_wet(_mix(1.5, (drum(110, 62, .6, .8, .2), 0, .7), (choir('D3', .5, .5, 'uo', a=.15, r=.7), .05, .8), (bell('D4', 1.2, .3, 2.0), .03, .25)), 1.6), .55)


def gate_open():
    """Another village grows out of the light: everything is drawn in, holds its breath, and opens."""
    d = 4.6
    draw = _sweep(2.0, [(0, 120), (1.9, 2400), (2.0, 2400)]) * points(2.0, [(0, 0), (1.85, 1), (2.0, 0)])
    return finish(_wet(_mix(d, (draw, 0, .45), (drum(120, 28, 2.0, 1, .4), 2.15, 1), (choir('A3', 1.4, .5, 'oa', a=.3, r=1.2), 2.2, .7), (choir('D4', 1.4, .4, 'oa', a=.4, r=1.2), 2.3, .6),
                            (choir('E4', 1.2, .3, 'oa', a=.5, r=1.2), 2.5, .5)), 2.6, .34), .8)


def raid_won():
    notes = ('D4', 'F4', 'A4', 'C5', 'E5')
    return finish(_wet(_mix(3.6, *[(pluck(n, 1.4, .6, 1700), .13 * i, .6) for i, n in enumerate(notes)], (choir('D3', 1.8, .5, 'oa', a=.3, r=1.3), .5, .8), (choir('A3', 1.7, .4, 'oa', a=.4, r=1.3), .6, .6),
                            (drum(90, 42, .9, .9, .2), .52, .7)), 2.2, .3), .7)


def raid_lost():
    return finish(_wet(_mix(3.0, *[(pluck(n, 1.3, .5, 900), .22 * i, .6) for i, n in enumerate(('A3', 'F3', 'D3'))], (_breath(1.8, 150, 600, .5), .4, .5), (drum(70, 34, 1.0, .8, .05), .66, .7)), 2.0, .3), .55)


def hide():
    return finish(_wet(_mix(1.3, (_sweep(.7, [(0, 1600), (.7, 160)]) * env(.7, .05, .6), 0, .6), (whisper(5, 9, .9, 1.2)[:n_of(.9)], .1, .22), (drum(75, 38, .6, .7, .05), .1, .6)), 1.3), .5)


def dash():
    return finish(_wet(_mix(.7, (_sweep(.32, [(0, 300), (.12, 2200), (.32, 500)], .9) * points(.32, [(0, 0), (.1, 1), (.32, 0)]), 0, .6), (drum(130, 60, .25, .6, .1), .18, .5)), .7, .18), .5)


def cool():
    return finish(_wet(_mix(1.8, *[(bell(n, 1.2, .3, 2.0), .07 * i, .22) for i, n in enumerate(('A5', 'E5', 'D5', 'A4'))], (_breath(1.2, 1200, 4200, .2), 0, .15)), 1.8, .35), .42)


def shard():
    """A piece of something that was: a music box, far away and a little out of tune."""
    tune = (('A4', 0), ('D5', .32), ('E5', .64), ('C#5', .96), ('A4', 1.5))
    return finish(_wet(_mix(3.6, *[(pluck(hz(n) * rng.uniform(.994, 1.006), 1.3, .5, 2600), at, .5) for n, at in tune], (choir('D3', 1.8, .3, 'uo', a=.9, r=1.0), .3, .5)), 2.6, .4), .5)


# ---------------------------------------------------------------- those who live here

def shade_word(k):
    """A word of a shadow: low and warm for the Porter, quick for the Scout, singing for the Weeper."""
    base, rate = ((262, .20), (330, .11), (120, .23))[k]
    parts, at = [], 0
    for _ in range(rng.integers(2, 4)):
        d = rate * rng.uniform(.8, 1.3)
        f = base * rng.uniform(.9, 1.15)
        parts.append((voiced(points(d, [(0, f), (d * .4, f * rng.uniform(1.02, 1.15)), (d, f * .9)]), rng.choice(['ou', 'oa', 'uo', 'ao']), d, .05, .12) * env(d, .03, .06), at, .8))
        at += d * rng.uniform(.95, 1.15)
    return finish(_wet(_mix(at + .5, *parts), .8, .12, 2600), .45)


def lady_word():
    """She begins to speak: a low hum with breath in it."""
    d = .8
    f = points(d, [(0, 196), (.3, rng.uniform(205, 225)), (d, rng.uniform(165, 190))])
    return finish(_wet(_mix(1.5, (voiced(f, 'uo', d, .03, .2) * env(d, .15, .4), 0, .8), (_breath(.9, 400, 1600, .2), .05, .12)), 1.6, .25, 2800), .42)


def veil_loop():
    """Near the curtain of light: it sings, high and thin, and it is never quite the same."""
    d = 16.0
    t = tl(d)
    x = np.zeros((len(t), 2))
    for i, (n, g) in enumerate((('D4', .5), ('A4', .5), ('E5', .35), ('F#5', .22), ('B5', .14), ('A3', .4))):
        slow = .5 + .5 * np.sin(2 * np.pi * (i % 3 + 1) * t / d + i * 2.1)
        for side in (0, 1):
            x[:, side] += g * slow * np.sin(2 * np.pi * np.round(hz(n) * (1 + .0015 * (side * 2 - 1)) * d) / d * t + .8 * np.sin(2 * np.pi * 3 * t / d + i))
    air = bp(noise(d), 2500, 7000) * (.5 + .5 * np.sin(2 * np.pi * 2 * t / d)) ** 2
    return finish(crossfade_loop(x * .25 + np.stack([air, np.roll(air, 4000)], 1) * .05, 2.0), .5)


def takes(fn, n, *a):
    return [lambda: fn(*a)] * n


ACT1 = {
    'act1.circle.open': ('master', None, [circle_open], {}),
    'act1.circle.short': ('master', None, [circle_short], {}),
    'act1.circle.over': ('master', None, [circle_over], {}),
    'act1.circle.pick': ('master', None, [circle_pick], {}),
    'act1.circle.back': ('master', None, [circle_back], {}),
    'act1.circle.lock': ('master', None, [circle_lock], {}),
    'act1.note': ('master', None, [note], {}),
    'act1.take': ('player', None, takes(take_thing, 3), {'range': 10}),
    'act1.give': ('block', None, takes(give_things, 2), {'range': 24}),
    'act1.lamp_out': ('block', None, takes(lamp_out, 3), {'range': 16}),
    'act1.lamp_lit': ('block', None, takes(lamp_lit, 2), {'range': 20}),
    'act1.flower': ('block', None, takes(flower, 2), {'range': 12}),
    'act1.build': ('block', None, takes(build, 4), {'range': 20}),
    'act1.stage': ('block', None, [stage], {'range': 64}),
    'act1.notice': ('master', None, takes(notice, 2), {}),
    'act1.alarm': ('neutral', None, takes(alarm, 2), {'range': 80}),
    'act1.calm': ('master', None, [calm], {}),
    'act1.caught': ('player', None, [caught], {}),
    'act1.land': ('block', None, takes(land, 4), {'range': 32}),
    'act1.tear': ('block', None, [tear], {'range': 96}),
    'act1.gate_touch': ('block', None, [gate_touch], {'range': 24}),
    'act1.gate_open': ('block', None, [gate_open], {'range': 96}),
    'act1.raid_won': ('master', None, [raid_won], {}),
    'act1.raid_lost': ('master', None, [raid_lost], {}),
    'act1.hide': ('player', None, takes(hide, 2), {'range': 12}),
    'act1.dash': ('player', None, takes(dash, 2), {'range': 12}),
    'act1.cool': ('player', None, [cool], {'range': 12}),
    'act1.shard': ('player', None, [shard], {'range': 16}),
    'act1.gardener': ('neutral', None, takes(shade_word, 3, 0), {'range': 14}),
    'act1.scout': ('neutral', None, takes(shade_word, 3, 1), {'range': 14}),
    'act1.porter': ('neutral', None, takes(shade_word, 3, 2), {'range': 14}),
    'act1.lady': ('neutral', None, takes(lady_word, 4), {'range': 14}),
    'act1.veil': ('ambient', None, [veil_loop], {'stream': True, 'quality': 3}),
}


# ---------------------------------------------------------------- music

def velvet():
    """Home, in the dark that means no harm: a slow waltz of plucked strings, the theme in minor, voices that hum along."""
    seed(101)
    beat = 60 / 84
    bar = 3 * beat
    prog = [('D2', 'A3', 'D4', 'F4'), ('D2', 'A3', 'C4', 'F4'), ('Bb1', 'F3', 'Bb3', 'D4'), ('Bb1', 'G3', 'Bb3', 'D4'), ('G2', 'G3', 'Bb3', 'D4'), ('G2', 'A3', 'C4', 'E4'), ('A2', 'G3', 'C4', 'E4'), ('A2', 'A3', 'C#4', 'E4')]
    bars = 48
    m = Mix(bar * bars + 8)
    for b in range(bars):
        ch = prog[b % 8]
        soft = .6 if b < 4 or b >= 44 else 1
        m.add(pluck(ch[0], 2.2, .8, 700), b * bar, .55 * soft, -.1)
        if b >= 2:
            for k, n in enumerate(ch[1:]):
                m.add(pluck(n, 1.2, .5, 1300), b * bar + beat * (1 + (k % 2)) + rng.uniform(0, .02) + .03 * k, .26 * soft, -.4 + .35 * k)
        if b % 2 == 0:
            for n in ch[1:3]:
                m.add(pad(n, bar * 2, .22, cutoff=650, a=1.6, r=2.2), b * bar, .5 * soft)
        if 16 <= b < 40 and b % 4 == 0:
            for n in (ch[1], ch[3]):
                m.add(choir(n, bar * 3.4, .4, 'uo', a=1.8, r=2.0), b * bar, .22)
    for start, inst, g, sh, kw in ((8, piano, .6, 0, {'vel': .55}), (16, strings, .34, -12, {'a': .18, 'r': .5, 'cutoff': 1500}), (24, piano, .6, 0, {'vel': .6}), (32, strings, .30, 0, {'a': .2, 'r': .6, 'cutoff': 1400}), (40, piano, .5, -12, {'vel': .5})):
        melody(m, SPARK_MINOR, start * bar, beat * 1.5, inst, g, -.15, shift=sh, **kw)
    for b in (11, 14, 21, 27, 30, 37, 43):
        for i in range(3):
            m.add(bell(rng.choice(['D6', 'F6', 'A5', 'C6']), 2.6, .28, 2.0), b * bar + beat * rng.uniform(0, 3), .12, rng.uniform(-.8, .8))
    m.add(pluck('D3', 3, .6, 900), bar * bars, .5)
    m.add(pluck('A3', 3, .5, 900), bar * bars + .1, .4)
    return master(reverb(m.buf, 3.0, .30, 3800)[:len(m.buf)], -21)


def tiptoe():
    """In the light, where nobody must see you: fingertips on strings, a clock of dry wood, a bass that stops when you stop."""
    seed(102)
    beat = 60 / 104
    bar = 4 * beat
    bars = 36
    m = Mix(bar * bars + 6)
    bass = [('D2', 0), ('D2', 1.5), ('F2', 2), ('E2', 3)], [('D2', 0), ('A2', 1.5), ('G#2', 2), ('G2', 3)], [('Bb1', 0), ('Bb1', 1.5), ('D2', 2), ('C#2', 3)], [('A1', 0), ('E2', 1.5), ('A2', 2.5)]
    line = [('D4', 0), ('F4', .5), ('A4', 1), ('G#4', 2), ('A4', 2.5)], [('F4', .5), ('E4', 1), ('D4', 1.5), ('C#4', 2.5)], [('D4', 0), ('F4', .5), ('Bb4', 1), ('A4', 2), ('G4', 2.5), ('F4', 3)], [('E4', .5), ('C#4', 1.5), ('A3', 2)]
    for b in range(bars):
        rest = b % 12 == 11           # everybody holds their breath
        if rest:
            m.add(strings('C#5', bar * .8, .3, a=.8, r=.5, cutoff=1800, trem=10), b * bar, .10)
            continue
        for n, at in bass[b % 4]:
            m.add(pluck(n, .8, .85, 800), b * bar + at * beat, .55, -.1)
        for i in range(8):
            m.add(tick(.3, 2400 if i % 2 else 1700), b * bar + i * beat / 2, .10 if i % 4 else .17, .4 if i % 2 else -.4)
        if b >= 4 and (b // 4) % 2 == 1 or b >= 24:
            for n, at in line[b % 4]:
                m.add(pluck(n, .5, .6, 1700), b * bar + at * beat + rng.uniform(0, .012), .34, .25)
        if b % 4 == 0 and b >= 8:
            m.add(strings('D3' if b % 8 else 'A3', bar * 3, .4, a=1.6, r=1.6, cutoff=900), b * bar, .22)
        if b % 2 == 1:
            m.add(drum(75, 40, .6, .6, .1), b * bar + 3.5 * beat, .4)
    for b in (16, 28):
        melody(m, SPARK_DARK, b * bar, beat, strings, .20, -.3, a=.08, r=.3, cutoff=1700)
    return master(fold_loop(reverb(m.buf, 1.8, .20, 3600), bar * bars), -21)


ACT1_MUSIC = {'velvet': (velvet, False), 'tiptoe': (tiptoe, True)}
