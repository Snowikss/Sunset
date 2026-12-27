"""All sound effects. Every function returns samples: mono for sounds placed in the world, stereo for the rest."""
from synth import *


def _wet(x, size=1.2, wet=.25, bright=5000):
    return mono(reverb(x, size, wet, bright))


# ---------------------------------------------------------------- Core

def core_loop():
    """The living hum of the Core: warm fifths, slow breathing, embers. Seamless."""
    dur = 14.0
    t = tl(dur)
    x = np.zeros(len(t))
    for f, g in ((73.4, .8), (110, .55), (146.8, .4), (220, .2), (293.7, .12), (440, .05)):
        x += g * np.sin(2 * np.pi * f * t + .6 * np.sin(2 * np.pi * t / 7)) * (1 + .25 * np.sin(2 * np.pi * t * (1 / 3.5) + f))
    x = x * .4 + bp(noise(dur), 120, 700) * .06 + crackle(dur, 7) * .5
    return finish(crossfade_loop(x, 2.0), .6)


def core_hum():
    x = sum(g * sine(f, 2.6) for f, g in ((73.4, 1), (110, .7), (146.8, .5), (220, .25))) * env(2.6, .5, 1.6)
    return finish(_wet(x + bp(noise(2.6), 200, 900) * .1 * env(2.6, .6, 1.2), 1.6, .3), .7)


def core_ignite():
    d = 5.0
    t = tl(d)
    whoosh = varfilter_noise(d, points(d, [(0, 120), (1.4, 1900), (2.2, 900), (d, 200)]), 1.3) * points(d, [(0, 0), (1.35, 1), (1.6, .7), (d, 0)])
    x = whoosh * .5 + np.concatenate([np.zeros(n_of(1.4)), drum(120, 34, d - 1.4, 1, .5)]) * 1.0
    x += crackle(d, 45) * points(d, [(0, 0), (1.4, 1), (d, .05)]) * .9
    for n in ('D3', 'A3', 'D4', 'F#4'):
        x[n_of(1.4):] += mono(choir(n, 2.0, .5, 'oa', a=.3, r=1.6))[:len(t) - n_of(1.4)] * .4
    return finish(_wet(x, 2.4, .3), .9)


def core_ignite_rise():
    """Twelve seconds before the flash: the light of the world is drawn in. It grows, falls into silence, and holds its breath."""
    d = 12.0
    t = tl(d)
    m = Mix(d)
    up = points(d, [(0, 0), (1.5, .12), (6, .45), (10.2, 1), (10.5, .9), (11.0, 0), (d, 0)])
    # a low fifth that slides up a whole octave, and voices that join it one by one
    bend = 2 ** points(d, [(0, 0), (4, .05), (10.4, 1), (d, 1)])
    ph = 2 * np.pi * np.cumsum(bend) / SR
    low = sum(g * np.sin(f * ph + .5 * np.sin(2 * np.pi * .9 * t)) for f, g in ((36.7, 1), (55, .7), (73.4, .45), (110, .22), (146.8, .12)))
    m.add(low * up * .30, 0, 1.0)
    for i, (n, at) in enumerate((('D3', 1.0), ('A3', 2.8), ('D4', 4.4), ('F#4', 6.0), ('A4', 7.4), ('E5', 8.6))):
        left = 10.9 - at
        v = choir(n, left, .5, 'oa', a=left * .75, r=.35)
        m.add(v, at, .17 + .02 * i)
    rush = varfilter_noise(d, points(d, [(0, 180), (5, 500), (10.4, 5200), (d, 5200)]), 1.1) * up ** 1.6
    m.add(rush, 0, .16)
    # the beats come closer together
    at, gap = 1.2, 1.35
    while at < 10.3:
        m.add(drum(95, 34, 1.1, .7, .3), at, .30 + .045 * at)
        at += gap
        gap = max(.24, gap * .86)
    m.add(crackle(10.6, 30) * points(10.6, [(0, 0), (5, .3), (10.3, 1), (10.6, 0)]), 0, .5)
    m.add(bell('D7', 1.4, .4), 10.95, .10)
    return finish(reverb(m.buf, 1.6, .20)[:n_of(d)] * env(d, .02, .15)[:, None], .9)


def core_ignite_done():
    """The light goes outward. Heard by everyone."""
    d = 10.0
    m = Mix(d)
    m.add(drum(140, 28, 3.5, 1, .6), 0, 1.0)
    sweep = varfilter_noise(2.8, points(2.8, [(0, 2600), (2.8, 180)]), .9) * points(2.8, [(0, 0), (.04, 1), (2.8, 0)])
    m.add(sweep, 0, .28)
    for n in ('D2', 'D3', 'A3', 'D4', 'F#4', 'A4'):
        m.add(strings(n, 4.5, .6, a=.03, r=3, cutoff=2600), 0, .30)
        if n != 'D2':
            m.add(choir(n, 4.5, .6, 'oa', a=.1, r=3), .02, .34)
    at = .5
    for n, b in (('A5', .28), ('D6', .28), ('E6', .42), ('F#6', .2), ('A6', 1.2)):
        m.add(bell(n, 4, .5), at, .3, .3)
        at += b
    return finish(reverb(m.buf, 3.6, .32)[:n_of(d)] * env(d, .003, 3)[:, None], .92)


def core_feed(i):
    seed(100 + i)
    root = ('D5', 'E5', 'A5')[i]
    x = np.zeros(n_of(1.3))
    b = bell(root, 1.3, .7)
    x[:len(b)] += b
    f = varfilter_noise(.5, np.linspace(500, 2400, n_of(.5)), 1.5) * env(.5, .05, .35)
    x[:len(f)] += f * .14
    x += crackle(1.3, 25) * env(1.3, .01, 1.0) * .6
    return finish(_wet(x, 1.2, .25), .7)


def core_special():
    x = Mix(2.6)
    for i, n in enumerate(('D5', 'F#5', 'A5', 'D6', 'E6')):
        x.add(bell(n, 2.0, .6), i * .07, .6)
    x.add(crackle(1.5, 40) * env(1.5, .05, 1), 0, .6)
    return finish(_wet(mono(x.buf), 1.8, .32), .8)


def core_seal():
    m = Mix(3.2)
    m.add(drum(150, 45, 1.2, .9, .5), 0, .9)
    for n in ('D3', 'A3', 'E4'):
        m.add(choir(n, 1.0, .6, 'ao', a=.04, r=1.6), .02, .4)
    m.add(bell('D5', 3, .6, 2.41), .03, .5)
    return finish(_wet(mono(m.buf), 2.2, .3), .85)


def core_hurt():
    d = 3.0
    f = points(d, [(0, 190), (.3, 150), (d, 62)])
    x = voiced(f, 'aou', d, rough=.03) * env(d, .02, 2.0) * .5
    x[:n_of(1.8)] += drum(90, 25, 1.8, 1, .6)
    x += crackle(d, 60, decay=300) * env(d, .001, 2.4) * .9
    return finish(_wet(np.tanh(x * 1.2), 2.4, .35, 2800), .9)


def core_key():
    m = Mix(5)
    for i in range(3):
        m.add(hp(drum(240 - 30 * i, 150, .3, .7, 1.2), 160), i * .22, .5)
    for n in ('D3', 'A3', 'D4', 'G4'):
        m.add(strings(n, 1.8, .6, a=.5, r=1.6, cutoff=2400), .6, .35)
    for i, n in enumerate(('A5', 'D6', 'G6', 'A6')):
        m.add(bell(n, 3, .5), .75 + i * .12, .4)
    m.add(drum(110, 32, 2, 1, .2), .62, .8)
    return finish(_wet(mono(m.buf), 2.8, .32), .88)


# ---------------------------------------------------------------- Darkness

def dark_loop():
    """Air beyond the Wall. Stereo, seamless."""
    seed(200)
    d = 34.0
    t = tl(d)
    l = np.zeros((len(t), 2))
    for ch in (0, 1):
        x = bp(noise(d), 60, 200) * 1.3 + bp(noise(d), 180, 620) * (.45 + wander(d, .4, .35)) * 1.5
        x += bp(noise(d), 1500, 3800) * np.clip(wander(d, .5, .5), 0, 1) * .12
        l[:, ch] = x
    l += (.5 * np.sin(2 * np.pi * 41 * t) + .7 * np.sin(2 * np.pi * 82 * t) + .6 * np.sin(2 * np.pi * 84.5 * t) + .4 * np.sin(2 * np.pi * 123.4 * t))[:, None] * .09
    for _ in range(7):
        w = whisper(int(rng.integers(5, 11)), 5, .85)
        w = w * env(len(w) / SR, .4, .6)
        i = rng.integers(0, len(t) - len(w))
        l[i:i + len(w)] += pan(w, rng.uniform(-.9, .9)) * .09
    return finish(crossfade_loop(l, 4.0), .55)


def dark_far(i):
    """Things that happen far away in the dark."""
    seed(210 + i)
    d = 4.0
    if i == 0:      # a long wooden groan
        x = varfilter_noise(d, points(d, [(0, 130), (1.5, 240), (d, 110)]) * (1 + .25 * np.sin(2 * np.pi * 13 * tl(d))), 26) * env(d, .8, 1.8)
    elif i == 1:    # three knocks
        x = np.zeros(n_of(d))
        for k, at in enumerate((.1, .75, 1.4)):
            h = lp(drum(170, 95, .5, .9, .8), 900)
            x[n_of(at):n_of(at) + len(h)] += h * (1 - .15 * k)
    elif i == 2:    # a voice calling, no words
        x = voiced(points(d, [(0, 210), (.8, 262), (2, 233), (d, 170)]), 'aou', d, .004) * env(d, .7, 1.8)
    elif i == 3:    # stones settling
        x = lp(crackle(d, 9, 200, 2400, 160) * env(d, .1, 2.4), 1500)
    elif i == 4:    # low horn-like breath
        x = voiced(points(d, [(0, 55), (2, 62), (d, 49)]), 'uo', d, .008, .3) * env(d, 1.2, 1.8)
    else:           # a child's bell, detuned
        x = np.zeros(n_of(d))
        for k, n in enumerate(('A4', 'D5', 'Eb5')):
            b = bell(n, 2.2, .5, 2.76)
            x[n_of(k * .7):n_of(k * .7) + len(b)] += b
        x = lp(x, 1800)
    return finish(_wet(x / np.max(np.abs(x)), 4.2, .75, 1900)[:n_of(6.5)] * env(6.5, .01, 2), .7)


def wall_pulse():
    x = np.zeros(n_of(1.7))
    for at, g in ((0, 1), (.32, .7)):
        h = np.tanh(drum(96, 46, 1.1, 1, .06) * 2.4)
        x[n_of(at):n_of(at) + len(h)] += h[:len(x) - n_of(at)] * g
    return finish(_wet(x, 1.4, .3, 1400), .85)


def dark_spread(i):
    seed(230 + i)
    d = 1.1
    x = varfilter_noise(d, points(d, [(0, 200), (.5, 700 + 200 * i), (d, 160)]) * (1 + .4 * np.sin(2 * np.pi * (17 + 5 * i) * tl(d))), 6) * env(d, .15, .6)
    x = x / np.max(np.abs(x)) + crackle(d, 70, 300, 2600, 220) * env(d, .1, .6) * .9
    return finish(_wet(x, .9, .22, 2600), .65)


def dark_burn(i):
    seed(240 + i)
    d = 1.5
    x = hp(noise(d), 1400) * np.exp(-tl(d) * 3.6) * .35 + crackle(d, 90) * np.exp(-tl(d) * 2.2)
    x += voiced(points(d, [(0, 420 + 60 * i), (d, 130)]), 'ia', d, .05) * np.exp(-tl(d) * 4) * .35
    return finish(_wet(x, .9, .2), .7)


def dark_stinger(i):
    """A night event begins."""
    seed(250 + i)
    m = Mix(6)
    m.add(drum(75, 24, 4, 1, .25), .9, 1.0)
    for n in (('D2', 'Eb3', 'A3', 'Bb3'), ('C#2', 'D3', 'G#3', 'A3'))[i]:
        m.add(strings(n, 2.6, .6, a=.9, r=2.2, cutoff=1500, trem=9), 0, .35)
        m.add(choir(n, 2.6, .6, 'uo', a=.9, r=2.2, vib=.012), 0, .4)
    r = bell('D4', 1.1, .7, 1.41)[::-1]
    m.add(r, 0, .4)
    return finish(reverb(m.buf, 3.4, .4, 2600)[:n_of(7)] * env(7, .01, 2)[:, None], .88)


# ---------------------------------------------------------------- creatures

def whisperer_whisper(i):
    seed(300 + i)
    a, b = whisper(9 + i, 6.5, .95), whisper(8 + i, 5.5, .75)
    n = max(len(a), len(b) + 3000)
    x = np.zeros(n)
    x[:len(a)] += a
    x[3000:3000 + len(b)] += b * .7
    return finish(_wet(x * env(n / SR, .05, .3), 1.8, .35, 4500), .7)


def whisperer_vanish(i):
    seed(310 + i)
    w = whisper(4, 8, 1.1)
    d = len(w) / SR
    x = w[::-1] * points(d, [(0, 0), (d * .85, 1), (d, 0)])
    s = varfilter_noise(d, np.linspace(300, 3200, len(w)), 2) * points(d, [(0, 0), (d * .9, 1), (d, 0)])
    return finish(_wet(x + s / np.max(np.abs(s)) * .6, 1.4, .35), .7)


# The Weeper is frightening because of what is missing: everything here is breath and small dry noises, nothing sings or screams.

def _breath(d, vowels, low=1.0):
    """Air moving through a mouth that changes shape; no vocal cords."""
    src = noise(d) + .5 * noise(d)
    pos = np.linspace(0, len(vowels) - 1, len(src))
    x = np.zeros(len(src))
    for s, v in enumerate(vowels):
        w = np.clip(1 - np.abs(pos - s), 0, 1)
        if len(vowels) == 1:
            w = 1
        for j, F in enumerate(FORMANTS[v]):
            F = F * low
            x += bp(src, F * .84, F * 1.2) * w * (1, .8, .55)[j]
    return lp(x, 5200) + .03 * lp(hp(src, 3000), 7000)


def _sob(d, f0, vowels, cords):
    """An outward breath broken into shudders; `cords` lets a thread of voice through."""
    t = tl(d)
    beat = np.cumsum(4.6 - 1.3 * t / d + wander(d, 3, .5)) / SR
    pulse = np.maximum(0, np.sin(2 * np.pi * beat)) ** .7
    shape = (.25 + .75 * pulse) * points(d, [(0, 0), (.05, 1), (d * .7, .5), (d, 0)])
    air = _breath(d, vowels)
    f = f0 * points(d, [(0, 1.08), (d, .80)]) * (1 + wander(d, 14, .012)) * (1 + .03 * pulse)
    ph = 2 * np.pi * np.cumsum(f) / SR
    voice = np.sin(ph) + .35 * np.sin(2 * ph + .4) + .10 * np.sin(3 * ph)
    voice *= lp(np.abs(noise(d)), 9) * 1.6 * pulse           # it breaks all the time
    return (air / np.std(air) * .25 + voice * cords) * shape


def _sniff(d):
    x = bp(noise(d), 900, 3600) + .4 * _breath(d, 'e')
    return x / np.std(x) * .10 * points(d, [(0, 0), (d * .75, 1), (d, 0)]) * (.6 + .4 * np.sin(2 * np.pi * 9 * tl(d)))


def weeper_weep(i):
    """Someone is trying to cry quietly, a few rooms away. Mostly pauses."""
    seed(3200 + i)
    parts = []
    for k in range((2, 3, 2, 1)[i]):
        d = rng.uniform(.9, 1.7)
        parts += [_sob(d, (355, 325, 372, 300)[i] * rng.uniform(.95, 1.04), ('ua', 'ou', 'uo')[k % 3], .20), np.zeros(n_of(rng.uniform(.12, .3))),
                  _sniff(rng.uniform(.25, .5)), np.zeros(n_of(rng.uniform(.7, 1.5)))]
    x = lp(np.concatenate(parts), 2300)
    return finish(_wet(x, 2.4, .55, 2400), .42)


def crack(k=1.0):
    """One dry joint."""
    d = .05
    t = tl(d)
    x = bp(noise(d), 1100 * k, 4200 * k) * np.exp(-t * 260)
    x += .5 * np.sin(2 * np.pi * 1450 * k * t) * np.exp(-t * 330) + .5 * np.sin(2 * np.pi * 310 * k * t) * np.exp(-t * 150)
    return x / np.max(np.abs(x))


def weeper_lunge(i):
    """Three joints, a gap, one more; cloth; nothing else."""
    seed(3410 + i)
    m = Mix(.95)
    for at, g in zip((0, .085 + .02 * i, .15 + .015 * i, .40 + .03 * i), (.45, .7, .5, 1)):
        m.add(crack(rng.uniform(.75, 1.1)), at, g)
    cloth = bp(noise(.4), 350, 2100) * points(.4, [(0, 0), (.16, 1), (.4, 0)]) * (.7 + .3 * lp(noise(.4), 30) * 8)
    m.add(cloth / np.max(np.abs(cloth)) * .16, .36)
    return finish(_wet(mono(m.buf), .35, .10, 5000), .55)


def weeper_move(i):
    """A jerk in the dark: one small joint and a step on soil."""
    seed(3420 + i)
    m = Mix(.5)
    m.add(crack(rng.uniform(.7, .95)), .02, .5)
    step = bp(noise(.16), 140, 900) * np.exp(-tl(.16) * 26)
    m.add(step / np.max(np.abs(step)) * .5, rng.uniform(.08, .14))
    return finish(_wet(mono(m.buf), .4, .12, 3000), .30)


def weeper_hurt(i):
    """The breath is knocked out of it."""
    seed(3430 + i)
    d = .42
    x = _breath(d, ('ao', 'eo')[i], .9)
    x = x / np.std(x) * .3 * points(d, [(0, 0), (.02, 1), (.16, .35), (d, 0)])
    x[:n_of(.05)] += crack(.8) * .8
    return finish(_wet(x, .6, .16, 3500), .6)


def weeper_death():
    """One long breath out. It sounds relieved."""
    seed(3440)
    d = 3.4
    x = _breath(d, 'eaou', .95)
    x = x / np.std(x) * .25 * points(d, [(0, 0), (.25, 1), (1.2, .55), (d, 0)]) * (1 + .18 * np.sin(2 * np.pi * 5 * tl(d)) * points(d, [(0, 1), (d, 0)]))
    return finish(_wet(x, 2.2, .35, 3000), .55)


def weeper_freeze():
    """It holds its breath."""
    seed(3450)
    m = Mix(1.0)
    d = .38
    x = _breath(d, 'oe')
    m.add(x / np.max(np.abs(x)) * points(d, [(0, 0), (d * .85, 1), (d, 0)]), 0, .5)
    for k in range(5):
        m.add(crack(1.5), .36 + k * .03 + rng.uniform(0, .02), .14)
    return finish(_wet(mono(m.buf), 1.0, .22), .45)


def glutton_breath(i):
    """Air going through a very large and wet place, slowly in and slowly out."""
    seed(3500 + i)
    d = 3.6
    t = tl(d)
    x = _breath(d, ('uou', 'ouo', 'uoa')[i], .52)
    x = x / np.std(x) * .22 * points(d, [(0, 0), (1.2, .8), (1.6, .12), (1.9, .15), (2.4, 1), (d, 0)])
    rattle = np.clip(np.sin(2 * np.pi * np.cumsum(15 + wander(d, 3, 4)) / SR), 0, 1) ** 3
    x *= .55 + .9 * rattle * points(d, [(0, .2), (1.8, .3), (2.4, 1), (d, .5)])
    x += lp(crackle(d, 10, 120, 900, 120), 800) * .25
    return finish(_wet(x, .9, .2, 1800), .5)


def glutton_step(i):
    """Weight, then the flesh that follows it."""
    seed(3510 + i)
    d = .8
    x = drum(78, 34, d, 1, .25) * .9
    slap = bp(noise(d), 120, 620) * points(d, [(0, 0), (.09, 0), (.14, 1), (.34, 0), (d, 0)])
    return finish(_wet(lp(x, 900) + slap / np.max(np.abs(slap)) * .22, .5, .12, 1500), .6)


def glutton_open(i):
    """Old stitches give way one by one, then something wet comes apart."""
    seed(3520 + i)
    m = Mix(1.7)
    at = .02
    for k in range(9):
        m.add(crack(rng.uniform(.45, .7)), at, .35 + .06 * k)
        at += .13 * .86 ** k + rng.uniform(0, .02)
    d = 1.0
    wet = varfilter_noise(d, points(d, [(0, 240), (.6, 900), (d, 380)]), 3) * points(d, [(0, 0), (.5, 1), (d, 0)]) * (.5 + .5 * np.clip(lp(noise(d), 35) * 9, 0, 1))
    m.add(wet / np.max(np.abs(wet)), .35, .5)
    air = _breath(1.1, 'uo', .5)
    m.add(air / np.std(air) * .15 * env(1.1, .4, .5), .5, 1)
    return finish(_wet(mono(m.buf), .7, .16, 2600), .7)


def glutton_slam(i):
    seed(3530 + i)
    d = 1.6
    x = np.tanh(drum(96, 27, d, 1, .5) * 2)
    x += lp(crackle(d, 40, 150, 1600, 160), 1400) * np.exp(-tl(d) * 4) * .7
    slap = bp(noise(d), 150, 900) * np.exp(-tl(d) * 16)
    return finish(_wet(x + slap / np.max(np.abs(slap)) * .4, 1.1, .2, 1800), .85)


def glutton_hurt(i):
    seed(3540 + i)
    d = .6
    x = _breath(d, ('uo', 'ou')[i], .55)
    x = x / np.std(x) * .3 * points(d, [(0, 0), (.03, 1), (.25, .4), (d, 0)])
    slap = bp(noise(d), 110, 500) * np.exp(-tl(d) * 24)
    return finish(_wet(x + slap / np.max(np.abs(slap)) * .5, .5, .14, 1900), .6)


def glutton_death():
    """All the air leaves it, it sits down, and the little lantern inside goes out."""
    seed(3550)
    d = 4.2
    x = _breath(d, 'ouu', .5)
    x = x / np.std(x) * .24 * points(d, [(0, 0), (.3, 1), (1.6, .5), (3.0, 0), (d, 0)])
    m = Mix(d)
    m.add(x, 0, 1)
    m.add(lp(drum(70, 28, 1.6, 1, .4), 700), 1.5, .9)
    m.add(bell('D5', 1.6, .4, 2.41), 2.7, .12)
    return finish(_wet(mono(m.buf), 1.4, .28, 2200), .7)


def folded_fold(i):
    """A great many joints, very quickly, and then nothing."""
    seed(3560 + i)
    m = Mix(.75)
    at = 0
    for k in range(12 + 2 * i):
        m.add(crack(rng.uniform(.9, 1.7)), at, rng.uniform(.25, .9))
        at += rng.uniform(.012, .05)
    return finish(_wet(mono(m.buf), .35, .1, 5000), .5)


def folded_breath(i):
    """Right at the ear: in, a wait, and a long shaking out."""
    seed(3570 + i)
    d = 2.6
    x = _breath(d, ('eha', 'iea')[i].replace('h', 'e'), 1.05)
    x = x / np.std(x) * .2 * points(d, [(0, 0), (.55, .5), (.62, 0), (1.05, 0), (1.25, 1), (d, 0)])
    x *= 1 - .45 * np.clip(np.sin(2 * np.pi * 7 * tl(d)), 0, 1) * points(d, [(0, 0), (1.1, 0), (1.6, 1), (d, 1)])
    return finish(_wet(x, .25, .05, 6000), .5)


def folded_vanish():
    seed(3580)
    m = Mix(1.4)
    for k in range(9): m.add(crack(1.1 + .08 * k), .03 * k, .7 - .06 * k)
    s = varfilter_noise(1.1, np.linspace(1900, 260, n_of(1.1)), 2) * env(1.1, .05, .9)
    m.add(s / np.max(np.abs(s)) * .3, .15)
    return finish(_wet(mono(m.buf), 1.3, .3, 3500), .55)


def guide_chime(i):
    """Old lamps touching each other somewhere up in the dark."""
    seed(3600 + i)
    m = Mix(3.2)
    at = 0
    for k in range(4 + i):
        m.add(bell(('A5', 'C6', 'E6', 'G5', 'D6', 'B5')[int(rng.integers(6))], 1.8, .35, 2.76), at, rng.uniform(.12, .34))
        at += rng.uniform(.08, .42)
    return finish(_wet(mono(m.buf), 1.8, .35, 5200), .45)


def guide_breath(i):
    seed(3610 + i)
    d = 3.2
    x = _breath(d, ('ouo', 'uoa')[i], .6)
    x = x / np.std(x) * .2 * points(d, [(0, 0), (1.0, .7), (1.3, .1), (1.7, 1), (d, 0)])
    return finish(_wet(x, 1.2, .26, 2600), .42)


def guide_step(i):
    """A thin leg set down with care."""
    seed(3620 + i)
    d = .45
    x = drum(150, 62, d, .8, .5) * .6 + lp(crackle(d, 24, 300, 2400, 300), 2200) * np.exp(-tl(d) * 12) * .4
    return finish(_wet(x, .5, .12, 2600), .4)


def guide_stamp(i):
    """The hoof asks, something below answers."""
    seed(3630 + i)
    m = Mix(2.4)
    m.add(np.tanh(drum(120, 40, .9, 1, .5) * 1.6), 0, .8)
    m.add(bell(('A3', 'E3')[i], 2.2, .4, 2.0), .12, .3)
    return finish(_wet(mono(m.buf), 1.4, .28, 2800), .65)


def guide_lamp():
    """A wick catches."""
    seed(3640)
    m = Mix(1.8)
    s = bp(noise(.35), 700, 4200) * env(.35, .02, .3)
    m.add(s / np.max(np.abs(s)), 0, .3)
    m.add(bell('E5', 1.7, .4, 2.0), .05, .3)
    m.add(bell('B5', 1.5, .3, 2.0), .12, .16)
    return finish(_wet(mono(m.buf), 1.0, .25, 5000), .5)


def candler_drip(i):
    seed(3650 + i)
    m = Mix(1.2)
    for k in range(1 + i): m.add(sine(np.linspace(520 - 60 * i, 240, n_of(.09)), .09) * env(.09, .005, .08), .22 * k + rng.uniform(0, .05), .5)
    m.add(crackle(1.2, 9, 900, 4200, 900), 0, .16)
    return finish(_wet(mono(m.buf), .5, .16, 4000), .35)


def candler_hum(i):
    """It hums with its mouth closed, two notes, never the third."""
    seed(3660 + i)
    m = Mix(4.4)
    a, b = (('D3', 'F3'), ('D3', 'C3'))[i]
    m.add(choir(a, 2.4, .4, 'uu', .5, 1.0, 2, .008, .08), 0, .5)
    m.add(choir(b, 2.4, .4, 'uu', .5, 1.2, 2, .008, .08), 1.9, .45)
    return finish(_wet(lp(mono(m.buf), 1100), 1.2, .25, 2200), .4)


def candle_out():
    seed(3670)
    d = .9
    puff = bp(noise(d), 250, 1600) * points(d, [(0, 0), (.04, 1), (.2, .15), (d, 0)])
    hiss = hp(noise(d), 3000) * points(d, [(0, 0), (.12, .25), (.5, .08), (d, 0)])
    return finish(_wet(puff / np.max(np.abs(puff)) + hiss, .5, .12, 6000), .45)


# ---------------------------------------------------------------- the three kind guests

def mender_stitch(i):
    """The needle goes through, then the long thread runs after it."""
    seed(5400 + i)
    m = Mix(1.3)
    m.add(tick(.5, 2600 + 300 * i), 0, .25)
    d = .75
    run = bp(noise(d), 900, 3600) * points(d, [(0, 0), (.1, .5), (.55, 1), (d, 0)]) * (.6 + .4 * np.sin(2 * np.pi * (38 + 6 * i) * tl(d)))
    m.add(run / np.max(np.abs(run)), .08, .32)
    m.add(bell(('A5', 'E5', 'B5')[i], .9, .25, 2.0), .74, .10)
    return finish(_wet(mono(m.buf), .5, .14, 6000), .4)


def mender_hum(i):
    """An old lullaby through closed lips."""
    seed(5410 + i)
    m = Mix(5.2)
    for k, n in enumerate((('A3', 'C4', 'B3', 'G3', 'A3'), ('E4', 'D4', 'C4', 'D4', 'A3'))[i]):
        m.add(choir(n, 1.25 if k < 4 else 1.7, .4, 'uu', .15, .5, 1, .012, .1), k * .8, .45)
    return finish(_wet(lp(mono(m.buf), 1500), 1.0, .22, 2600), .4)


def hillock_breath(i):
    """Something very big sleeps well."""
    seed(5420 + i)
    d = 4.2
    x = lp(noise(d), 420) * points(d, [(0, 0), (1.3, .7), (1.7, .15), (2.1, .9), (d, 0)])
    x = x / np.max(np.abs(x)) + rumble(d, 28, 90) * points(d, [(0, 0), (1.3, .3), (1.8, .1), (2.4, .8), (d, 0)]) * .5
    x += lp(crackle(d, 5, 300, 1600, 300), 1500) * .25
    return finish(_wet(x, 1.0, .18, 2200), .5)


def hillock_step(i):
    seed(5430 + i)
    d = .9
    x = np.tanh(drum(84 - 6 * i, 34, d, 1, .3) * 1.4) + lp(crackle(d, 26, 200, 1900, 260), 1800) * np.exp(-tl(d) * 6) * .5
    return finish(_wet(x, .6, .12, 2400), .5)


def hillock_wake():
    """Roots let go of the ground, earth runs down the sides."""
    seed(5440)
    d = 3.4
    m = Mix(4)
    m.add(rumble(d, 26, 120) * points(d, [(0, 0), (.9, 1), (2.2, .6), (d, 0)]), 0, .7)
    m.add(lp(crackle(d, 40, 250, 2600, 300), 2600) * points(d, [(0, .1), (.8, 1), (d, 0)]), 0, .6)
    m.add(choir('D2', 2.6, .4, 'oa', .7, 1.0, 3, .006, .1), .5, .35)
    return finish(_wet(mono(m.buf), 1.4, .2, 3000), .6)


def ray_song(i):
    """A long call from very high up: a slide, a wait, and the answer that does not come."""
    seed(5450 + i)
    d = 5.0
    t = tl(d)
    f = points(d, (((0, 294), (1.2, 440), (2.4, 392), (d, 330)), ((0, 440), (1.0, 523), (2.6, 349), (d, 294)), ((0, 330), (1.6, 330), (2.6, 494), (d, 440)))[i])
    ph = 2 * np.pi * np.cumsum(f * (1 + .006 * np.sin(2 * np.pi * 4.6 * t))) / SR
    x = np.sin(ph) + .35 * np.sin(2 * ph + .4) + .12 * np.sin(3 * ph)
    x = x * points(d, [(0, 0), (.7, 1), (2.8, .7), (d, 0)]) + bp(noise(d), 500, 1800) * .05 * points(d, [(0, 0), (1, 1), (d, 0)])
    return finish(_wet(x, 3.0, .5, 3600), .6)


def ray_squeak(i):
    seed(5460 + i)
    d = .8
    f = points(d, (((0, 1180), (.1, 1560), (.3, 1240), (d, 1100)), ((0, 1400), (.12, 1180), (.26, 1620), (d, 1300)), ((0, 1000), (.2, 1480), (d, 1420)))[i])
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * points(d, [(0, 0), (.03, 1), (.16, .3), (.24, .8), (.45, 0), (d, 0)])
    return finish(_wet(x, 1.2, .3, 5200), .4)


def _call(d, pitch, vowels, amp, rough, breath, size, top, wet=.1):
    """An animal's voice: a curve of pitch, a mouth that changes its shape, and the throat it comes from."""
    x = voiced(points(d, pitch), vowels, d, rough, breath) * points(d, amp)
    return finish(_wet(lp(x, top), size, wet, top), .42)


def woolback_voice(i):
    seed(5470 + i)
    d, f = (1.0, 1.25, .8)[i], (235, 205, 262)[i]
    x = voiced(points(d, [(0, f * .9), (.12, f), (d * .7, f * .94), (d, f * .74)]) * (1 + .035 * np.sin(2 * np.pi * 9 * tl(d))), 'mea', d, .012, .05)
    return finish(_wet(lp(x * points(d, [(0, 0), (.07, 1), (d * .7, .7), (d, 0)]) * (1 + .4 * np.sin(2 * np.pi * 9 * tl(d))), 3000), .9, .1, 3000), .42)


def stout_voice(i):
    seed(5480 + i)
    d, f = (1.7, 1.3, 2.1)[i], (92, 108, 84)[i]
    return _call(d, [(0, f * .86), (d * .3, f * 1.1), (d * .75, f), (d, f * .76)], ('muo', 'moa', 'muoa')[i], [(0, 0), (.2, 1), (d * .75, .8), (d, 0)], .02, .05, 1.1, 1500)


def strider_voice(i):
    seed(5490 + i)
    m = Mix(1.5)
    for k in range((4, 3, 5)[i]):
        d, f = .11 + .04 * (k % 2), (430, 390, 470)[i] * (1 + .07 * k)
        x = voiced(points(d, [(0, f * .8), (d * .4, f * 1.25), (d, f * .85)]), 'uo', d, .02, .03) * points(d, [(0, 0), (.02, 1), (d, 0)])
        m.add(x, .17 * k + .03 * (k % 2), .8 - .1 * k)
    return finish(_wet(lp(mono(m.buf), 3400), .8, .1, 3400), .36)


def palehorn_voice(i):
    """Far away and hollow, as if blown over the neck of a bottle."""
    seed(5500 + i)
    d, f = 2.3, (294, 330, 262)[i]
    c = points(d, [(0, f * .94), (.3, f), (1.2, f * 1.19), (d, f * 1.12)])
    x = np.sin(2 * np.pi * np.cumsum(c) / SR) + .22 * np.sin(4 * np.pi * np.cumsum(c) / SR) + bp(noise(d), 350, 1300) * .16
    return finish(_wet(x * points(d, [(0, 0), (.4, 1), (1.3, .7), (d, 0)]), 2.6, .4, 3000), .36)


def burrower_voice(i):
    seed(5510 + i)
    m = Mix(1.6)
    for k in range((4, 5, 3)[i]):
        d = .13 + .03 * (k % 3)
        x = bp(noise(d), 380 + 90 * k, 2100) * points(d, [(0, 0), (.03, 1), (d, 0)]) * .5
        m.add(x + voiced(points(d, [(0, 120), (d, 92)]), 'uo', d, .06, 0) * points(d, [(0, 0), (.03, .5), (d, 0)]) * .5, .21 * k + .05 * (k % 2), .8)
    return finish(_wet(mono(m.buf), .7, .1, 2600), .4)


def fauna_hurt(kind):
    """Short and surprised, not a scream."""
    seed(5520 + kind)
    f, d, v, top = ((300, .45, 'ea', 3000), (140, .6, 'oa', 1700), (640, .3, 'ao', 3800), (420, .6, 'ue', 2800), (170, .45, 'eo', 2000))[kind]
    return _call(d, [(0, f), (.06, f * 1.3), (d, f * .7)], v, [(0, 0), (.02, 1), (d * .5, .6), (d, 0)], .03, .1, .9, top)


# ---------------------------------------------------------------- beyond the Wall, nobody to fight

def surveyor_tap(i):
    """A rod set against something that is neither stone nor cloth; it answers from inside."""
    seed(5200 + i)
    m = Mix(2.0)
    m.add(tick(.6, 1500 + 200 * i), 0, .5)
    m.add(drum(210 - 20 * i, 130, .35, .7, .3), 0, .5)
    m.add(bell(('D4', 'C4', 'E4')[i], 1.8, .3, 1.41), .02, .22)
    m.add(lp(noise(1.6), 260) * points(1.6, [(0, 0), (.25, 1), (1.6, 0)]), .1, .5)
    return finish(_wet(mono(m.buf), 1.6, .3, 3200), .5)


def surveyor_mutter(i):
    """It counts under its breath: a reed and small clicks, no words."""
    seed(5210 + i)
    m = Mix(1.9)
    at = .02
    for k in range(4 + i % 2):
        d = rng.uniform(.14, .26)
        f = rng.uniform(150, 210) * (1 - .04 * k)
        x = voiced(points(d, [(0, f), (d * .4, f * 1.12), (d, f * .92)]), ('uo', 'oe', 'eu', 'ou')[int(rng.integers(4))], d, .25, .12)
        m.add(x / (np.max(np.abs(x)) + 1e-9) * env(len(x) / SR, .02, .06), at, .5)
        if rng.uniform() < .6: m.add(tick(.3, 2600), at + d, .3)
        at += d + rng.uniform(.04, .12)
    return finish(_wet(lp(mono(m.buf), 2600), .6, .14, 3600), .42)


def surveyor_write(i):
    """A dry pen in a hurry."""
    seed(5220 + i)
    d = 1.6
    x = np.zeros(n_of(d))
    at = .05
    while at < d - .2:
        w = rng.uniform(.05, .16)
        s = bp(noise(w), 2400, 7600) * env(w, .01, .03)
        a = n_of(at)
        x[a:a + len(s)] += s[:len(x) - a] * rng.uniform(.5, 1)
        at += w + rng.uniform(.01, .07)
    return finish(_wet(x, .4, .08, 6000), .3)


def door_knock(i):
    """One knock on old wood from the other side."""
    seed(5230 + i)
    x = drum(190 + 12 * i, 92, .5, .9, .55) + bp(noise(.5), 300, 1500) * np.exp(-tl(.5) * 45) * .6
    return finish(_wet(x, .9, .2, 2600), .7)


def door_rattle():
    seed(5240)
    m = Mix(1.4)
    for k in range(6): m.add(drum(170, 100, .2, .6, .5) + bp(noise(.2), 900, 3600) * np.exp(-tl(.2) * 40) * .5, .02 + k * .09 + rng.uniform(0, .03), .6 - .06 * k)
    return finish(_wet(mono(m.buf), .8, .18, 3000), .55)


def door_open():
    """Hinges, then a warm room breathes out."""
    seed(5250)
    d = 4.2
    f = points(1.5, [(0, 260), (.5, 330), (.9, 300), (1.5, 420)])
    creak = np.sign(np.sin(2 * np.pi * np.cumsum(f * (.11 + .02 * noise(1.5))) / SR)) * .3
    creak = bp(creak, 500, 2600) * points(1.5, [(0, 0), (.1, 1), (1.2, .6), (1.5, 0)])
    m = Mix(d)
    m.add(creak / np.max(np.abs(creak)), 0, .3)
    m.add(pad('D4', 3.4, .4, 1500, .8, 1.6), .6, .4)
    m.add(pad('A4', 3.2, .3, 1500, 1.0, 1.6), .8, .3)
    m.add(bell('F#5', 2.6, .3, 2.0), 1.1, .2)
    return finish(_wet(mono(m.buf), 1.6, .3, 4200), .6)


def well_drop():
    """It falls. It keeps falling."""
    seed(5260)
    m = Mix(3.4)
    for k in range(5): m.add(tick(.5, 1900 - k * 260), .12 + k * .24 + k * k * .03, .5 * .72 ** k)
    m.add(lp(noise(2.6), 420) * points(2.6, [(0, 0), (1.6, .5), (2.6, 0)]), .6, .3)
    return finish(_wet(mono(m.buf), 3.2, .5, 2400), .5)


def well_back():
    """And something comes up again."""
    seed(5270)
    d = 1.8
    x = varfilter_noise(d, points(d, [(0, 160), (1.1, 1300), (d, 500)]), 1.6) * points(d, [(0, 0), (1.05, 1), (1.2, .3), (d, 0)])
    m = Mix(2.6)
    m.add(x / np.max(np.abs(x)), 0, .5)
    m.add(bell('A4', 1.5, .4, 2.76), 1.1, .3)
    m.add(bell('E5', 1.3, .3, 2.76), 1.18, .18)
    return finish(_wet(mono(m.buf), 2.4, .4, 3200), .55)


def cast_hum(i):
    """Somebody stood here and thought of somebody."""
    seed(5280 + i)
    x = choir(('A3', 'G3')[i], 2.8, .35, 'uu', 1.0, 1.4, 3, .006, .1)
    return finish(_wet(lp(x, 1400), 1.6, .3, 2400), .32)


def cast_break():
    """A shell of ash gives way all at once."""
    seed(5290)
    d = 2.2
    m = Mix(d)
    m.add(crackle(d, 90, 700, 5200, 400) * points(d, [(0, 1), (.3, .8), (1.2, .1), (d, 0)]), 0, .7)
    m.add(lp(noise(d), 900) * points(d, [(0, 0), (.06, 1), (.5, .2), (d, 0)]), 0, .4)
    m.add(bell('D5', 1.8, .3, 2.0), .25, .16)
    return finish(_wet(mono(m.buf), 1.2, .25, 4600), .55)


def plumb_pull(i):
    """The cord is drawn tight."""
    seed(5300 + i)
    m = Mix(.9)
    m.add(pluck(('D4', 'F4', 'A4')[i], .6, .5, 1300), 0, .5)
    m.add(tick(.25, 2300), 0, .3)
    return finish(_wet(mono(m.buf), .6, .15, 3600), .32)


def plumb_found():
    seed(5310)
    m = Mix(2.4)
    m.add(crackle(.9, 60, 300, 2200, 300) * env(.9, .05, .4), 0, .5)
    for k, n in enumerate(('D5', 'A5', 'F#5')): m.add(bell(n, 1.8, .4, 2.76), .35 + k * .11, .24)
    return finish(_wet(mono(m.buf), 1.3, .28, 5200), .5)


def mute_bell():
    """The stroke is there, the sound is not: the air dips."""
    seed(5320)
    d = 2.0
    x = lp(noise(d), 180) * points(d, [(0, 0), (.03, 1), (.25, .2), (d, 0)]) + sine(np.linspace(96, 52, n_of(d)), d) * points(d, [(0, 0), (.02, .8), (d, 0)])
    return finish(_wet(x, 1.2, .2, 900), .7)


# ---------------------------------------------------------------- night events, Citadels, ambushes

def _wings(d, rate, depth, lo=140, hi=1500):
    """Big soft wings: puffs of air at a changing rate (beats a second), dry scales over them."""
    ph = 2 * np.pi * np.cumsum(rate if np.ndim(rate) else np.full(n_of(d), rate)) / SR
    beat = np.clip(np.sin(ph), 0, 1) ** 1.6
    air = bp(noise(d), lo, hi) * beat
    dry = hp(noise(d), 3200) * np.clip(np.sin(ph - .5), 0, 1) ** 4
    return (air / np.std(air) * .2 + dry / np.std(dry) * .2 * .22) * depth


def skulker_breath(i):
    """Quick shallow panting through two mouths at once."""
    seed(3700 + i)
    m = Mix(1.7)
    at = 0
    for k in range(5 + i):
        d = rng.uniform(.13, .2)
        x = _breath(d, 'ea' if k % 2 else 'eo', .8)
        m.add(x / np.std(x) * .22 * env(d, .03, .08), at, .9 if k % 2 else .55)
        at += d + rng.uniform(.05, .12)
    m.add(crack(1.3), at, .5)
    return finish(_wet(mono(m.buf), .4, .1, 3600), .42)


def skulker_bite(i):
    """Teeth that meet, a jerk of the head."""
    seed(3710 + i)
    m = Mix(.5)
    for at, k, g in ((0, .8, .8), (.018, 1.2, 1), (.14 + .03 * i, .6, .4)): m.add(crack(k), at, g)
    d = .3
    tear = bp(noise(d), 260, 1900) * points(d, [(0, 0), (.05, 1), (d, 0)]) * (.4 + .6 * np.clip(np.sin(2 * np.pi * 31 * tl(d)), 0, 1))
    m.add(tear / np.max(np.abs(tear)) * .4, .04)
    return finish(_wet(mono(m.buf), .4, .1, 3800), .6)


def skulker_hurt(i):
    seed(3720 + i)
    d = .42
    f = points(d, [(0, 520 - 60 * i), (.1, 610 - 60 * i), (d, 260)]) * (1 + wander(d, 40, .05))
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(ph) + .5 * np.sin(2.02 * ph)) * lp(np.abs(noise(d)), 60) * points(d, [(0, 0), (.03, 1), (d, 0)])
    air = _breath(d, 'ea', .8)
    x = x / np.max(np.abs(x)) * .5 + air / np.std(air) * .14 * env(d, .02, .3)
    return finish(_wet(lp(x, 2600), .5, .14, 3000), .5)


def skulker_death():
    seed(3730)
    m = Mix(1.9)
    m.add(skulker_hurt(1), 0, .8)
    at = .4
    for k in range(9):
        m.add(crack(rng.uniform(.7, 1.1)), at, .6 - .05 * k)
        at += .04 + .016 * k
    x = _breath(.9, 'eu', .8)
    m.add(x / np.std(x) * .16 * env(.9, .1, .7), .7)
    return finish(_wet(mono(m.buf), .8, .18, 3000), .55)


def sooter_rattle(i):
    """A lid on a pot, and a draught under it."""
    seed(3740 + i)
    m = Mix(1.8)
    at = 0
    for k in range(7 + 2 * i):
        d = .12
        t = tl(d)
        tick = (np.sin(2 * np.pi * rng.uniform(830, 960) * t) + .6 * np.sin(2 * np.pi * 2310 * t)) * np.exp(-t * 60) + bp(noise(d), 1200, 4000) * np.exp(-t * 200) * .4
        m.add(tick * .5, at, rng.uniform(.3, .9))
        at += rng.uniform(.05, .22)
    fire = bp(noise(1.8), 90, 420) * env(1.8, .4, .7)
    m.add(fire / np.max(np.abs(fire)) * .5 + crackle(1.8, 9) * .3, 0)
    return finish(_wet(mono(m.buf), .5, .14, 3800), .45)


def sooter_spit(i):
    """The draught catches, and a wet lump of soot leaves the pot."""
    seed(3750 + i)
    d = .9
    whoosh = varfilter_noise(d, points(d, [(0, 200), (.28, 1500), (d, 180)]), 1.4) * points(d, [(0, 0), (.26, 1), (.36, .5), (d, 0)])
    m = Mix(1.1)
    m.add(whoosh / np.max(np.abs(whoosh)) * .6, 0)
    m.add(drum(150, 52, .4, 1, .2), .26, .8)
    return finish(_wet(mono(m.buf), .6, .16, 2800), .65)


def sooter_splat():
    seed(3760)
    d = .8
    x = drum(110, 44, d, 1, .2) * .7
    s = varfilter_noise(d, points(d, [(0, 1500), (d, 260)]), 1.6) * np.exp(-tl(d) * 7)
    return finish(_wet(x + s / np.max(np.abs(s)) * .6, .5, .14, 2400), .6)


def sooter_hurt(i):
    """Struck pottery."""
    seed(3770 + i)
    d = .5
    t = tl(d)
    x = sum(g * np.sin(2 * np.pi * f * (1 + .05 * i) * t) * np.exp(-t * k) for f, g, k in ((410, 1, 22), (873, .6, 30), (1490, .4, 42), (2650, .2, 60)))
    x += bp(noise(d), 700, 3500) * np.exp(-t * 90) * .5
    return finish(_wet(x, .5, .14, 3800), .55)


def sooter_death():
    """The pot falls and breaks, the fire goes out."""
    seed(3780)
    m = Mix(2.4)
    m.add(sooter_hurt(0), .1, 1)
    at = .32
    for k in range(16):
        d = .16
        t = tl(d)
        f = rng.uniform(900, 3200)
        m.add((np.sin(2 * np.pi * f * t) + .5 * np.sin(2 * np.pi * f * 2.4 * t)) * np.exp(-t * 48), at, rng.uniform(.15, .6), rng.uniform(-.4, .4))
        at += rng.uniform(.01, .07) * (1 + k * .08)
    hiss = hp(noise(1.6), 1800) * points(1.6, [(0, 0), (.1, 1), (1.6, 0)])
    m.add(hiss / np.max(np.abs(hiss)) * .25, .6)
    return finish(_wet(mono(m.buf), .9, .2, 4200), .6)


def knocker_knock(i):
    """Iron on stone, somewhere inside the rock. Three times, unhurried."""
    seed(3790 + i)
    m = Mix(3.2)
    at = 0
    for k in range(3):
        d = .5
        t = tl(d)
        x = drum(170, 88, d, 1, .15) * .8 + (np.sin(2 * np.pi * 1730 * t) + .6 * np.sin(2 * np.pi * 2870 * t)) * np.exp(-t * 55) * .22 + bp(noise(d), 300, 1500) * np.exp(-t * 60) * .3
        m.add(x, at, (.8, .9, 1)[k])
        at += (.62, .62, .62)[k] + .09 * i + (.22 * i if k == 1 else 0)
    return finish(_wet(lp(mono(m.buf), 1900), 2.6, .5, 1500), .6)


def knocker_face():
    """The one loud sound of the mines, after complete silence: everything at once and from the first sample. Torn metal, a throat, a blow in the chest.
    It is over in a second and a bit, cut off and not faded; the ears ring in the black."""
    seed(3800)
    d, total = .86, 2.4
    n, t = n_of(d), tl(d)
    # strings of steel, a semitone and less apart, sliding up; nothing in them agrees with anything
    rise = 1 + .10 * (t / d) ** 2
    steel = np.zeros(n)
    for f in (587, 622, 661, 933, 988, 1319, 1402, 1976, 2093, 2794):
        rate = f * rng.uniform(.985, 1.015) * rise * (1 + .02 * np.sin(2 * np.pi * rng.uniform(17, 29) * t + rng.uniform(0, 6)))
        ph = 2 * np.pi * np.cumsum(rate) / SR
        steel += np.tanh(2.5 * np.sin(ph + 1.4 * np.sin(ph * 1.414))) / (1 + f / 2600)
    # a throat: a rough falling cry through an open mouth, two of them, one lower than a man can
    cry = np.zeros(n)
    for f0, amount in ((410, 1), (148, .9)):
        rate = f0 * (1.25 - .45 * t / d) * (1 + .09 * lp(noise(d), 45) / (np.std(lp(noise(d), 45)) + 1e-9))
        ph = np.cumsum(rate) / SR
        x = 2 * (ph % 1) - 1 + .5 * noise(d)
        cry += amount * sum(g * bp(x, c * .86, c * 1.16) for c, g in ((820, 1.2), (1350, 1), (2700, .8), (3500, .5)))
    scrape = bp(noise(d), 1500, 7000) * (.55 + .45 * np.sign(np.sin(2 * np.pi * 41 * t)))
    blow = np.sin(2 * np.pi * np.cumsum(38 + 95 * np.exp(-t * 16)) / SR) * np.exp(-t * 3.2)
    unit = lambda x: x / (np.std(x) + 1e-9)
    body = .30 * unit(steel) + .34 * unit(cry) + .16 * unit(scrape) + .34 * unit(blow)
    body = np.tanh(body * 1.7)
    edge = np.ones(n)
    edge[:n_of(.002)] = np.linspace(0, 1, n_of(.002))
    edge[-n_of(.012):] = np.linspace(1, 0, n_of(.012))
    body = body * edge * np.interp(t, [0, .12, .5, d], [1, .86, .80, .95])
    out = np.zeros((n_of(total), 2))
    shift = n_of(.0006)
    out[:n, 0] += body
    out[shift:n + shift, 1] += body
    side = unit(steel) * .07 * edge
    out[:n, 0] += side
    out[:n, 1] -= side
    r = tl(total - d)
    ring = (np.sin(2 * np.pi * 5230 * r) + .6 * np.sin(2 * np.pi * 5266 * r)) * np.exp(-r * 2.6) * .022 * np.minimum(1, r / .05)
    out[n:n + len(ring)] += ring[:len(out) - n, None]
    return lp(out[:, 0], 9500), lp(out[:, 1], 9500)


def moth_flutter(i):
    seed(3700 + i)
    d = 1.9
    x = _wings(d, 2.6 + .5 * i + wander(d, 2, .4), env(d, .15, .6))
    return finish(_wet(x, 1.3, .24, 3000), .5)


def moth_tell(i):
    """The wings begin to tremble, somebody hums through closed lips."""
    seed(3710 + i)
    d = 1.5
    m = Mix(d + .3)
    m.add(_wings(d, points(d, [(0, 5), (1.2, 19), (d, 22)]), points(d, [(0, 0), (1.2, 1), (d, .1)]), 200, 2200), 0, .8)
    m.add(choir(('E4', 'F4')[i], 1.5, .4, 'uu', .5, .4, 2, .01, .12), 0, .45)
    return finish(_wet(mono(m.buf), 1.4, .28, 3400), .6)


def moth_dive():
    seed(3720)
    d = 1.5
    w = varfilter_noise(d, points(d, [(0, 300), (.55, 1300), (d, 220)]), 1.6) * points(d, [(0, 0), (.5, 1), (.8, .5), (d, 0)])
    x = w / np.max(np.abs(w)) * .8 + _wings(d, 7, points(d, [(0, .2), (.5, .9), (d, 0)])) * .5
    return finish(_wet(x, 1.2, .22, 3200), .7)


def moth_burn():
    """Fire takes the fur, she comes down, the wings beat the floor."""
    seed(3730)
    d = 3.0
    hiss = hp(noise(d), 2200) * points(d, [(0, 0), (.04, 1), (.5, .35), (d, 0)])
    m = Mix(d)
    m.add(hiss / np.max(np.abs(hiss)), 0, .4)
    m.add(crackle(d, 40, 600, 6000, 400) * np.exp(-tl(d) * 1.2), 0, .5)
    m.add(np.tanh(drum(90, 34, 1.2, 1, .3) * 1.6), .38, .8)
    m.add(_wings(2.2, points(2.2, [(0, 11), (2.2, 4)]), points(2.2, [(0, 1), (2.2, 0)])), .5, .9)
    m.add(choir('D#4', 1.6, .4, 'ou', .15, 1.1, 2, .012, .15), .1, .35)
    return finish(_wet(mono(m.buf), 1.4, .26, 4200), .8)


def moth_gust():
    seed(3740)
    d = 3.8
    w = varfilter_noise(d, 420 + 900 * points(d, [(0, 0), (.9, .8), (2.6, 1), (d, 0)]) * (1 + wander(d, 3, .25)), 1.3) * points(d, [(0, 0), (.8, 1), (2.8, .9), (d, 0)])
    x = w / np.max(np.abs(w)) * .8 + _wings(d, 6.5, points(d, [(0, .3), (.8, 1), (2.8, 1), (d, 0)])) * .6
    return finish(_wet(x, 1.6, .25, 3600), .75)


def moth_hurt(i):
    seed(3750 + i)
    d = .55
    x = _wings(d, 15 + 3 * i, np.exp(-tl(d) * 5), 300, 2600) + crackle(d, 60, 900, 5000, 500) * np.exp(-tl(d) * 9) * .4
    x += lp(drum(150, 70, d, .7, .3), 700) * .5
    return finish(_wet(x, .8, .16, 3800), .55)


def moth_death():
    """A long breath out, a lullaby that stops on the wrong note, the last beat of the wings."""
    seed(3760)
    m = Mix(6.4)
    a = _breath(3.4, 'ouu', .8)
    m.add(a / np.std(a) * .2 * points(3.4, [(0, 0), (.4, 1), (3.4, 0)]), 0, .8)
    for k, (note, at) in enumerate((('E4', .4), ('G4', 1.3), ('D4', 2.2), ('D#4', 3.3))): m.add(choir(note, 1.7, .4, 'uu', .4, .9, 3, .008, .08), at, .42 - .05 * k)
    for k in range(4): m.add(_wings(.9, 1.4, env(.9, .1, .5)), 1.2 + k * (1.0 + .18 * k), .8 - .17 * k)
    return finish(_wet(mono(m.buf), 2.2, .34, 3000), .65)


def _bigbell(d, f, k=1.0, split=1.012):
    """A great bell with a crack in it: each partial twice, a little apart, and a buzz where the edges touch."""
    t = tl(d)
    x = np.zeros(len(t))
    for r, g, q in ((.5, .8, .5), (1, 1, .75), (1.19, .8, 1.0), (1.51, .45, 1.5), (2, .6, 1.8), (2.53, .3, 2.6), (3.02, .25, 3.2), (4.1, .15, 5)):
        x += g * (np.sin(2 * np.pi * f * r * t) + .7 * np.sin(2 * np.pi * f * r * split * t + 1)) * np.exp(-t * q * k)
    buzz = hp(np.tanh(x * 3), 900) * np.exp(-t * 3.2 * k) * .22
    return x * .4 + buzz + bp(noise(d), 500, 3600) * np.exp(-t * 60) * .7


def ringer_toll(i):
    seed(3800 + i)
    d = 5.0
    x = _bigbell(d, 98 - 5 * i)
    h = np.tanh(drum(80, 30, 1.4, 1, .4) * 1.8)
    x[:len(h)] += h * .6
    return finish(_wet(x, 2.6, .3, 3800), .92)


def _links(d, n, spread):
    m = Mix(d)
    for k in range(n): m.add(bell(('C6', 'D#6', 'F#5', 'A5')[int(rng.integers(4))], .22, .4, 2.76), rng.uniform(0, spread), rng.uniform(.1, .35))
    return mono(m.buf)


def ringer_step(i):
    """An iron sole on stone, chains a moment later."""
    seed(3810 + i)
    d = .9
    x = np.tanh(drum(92, 38, d, 1, .5) * 1.4) * .7 + bp(noise(d), 700, 2600) * np.exp(-tl(d) * 45) * .35
    c = _links(d, 5, .35)[:n_of(d)]
    x[:len(c)] += c * .5
    return finish(_wet(x, .9, .18, 2600), .6)


def ringer_tell(i):
    """Chains are drawn tight, the bell begins to hum."""
    seed(3820 + i)
    d = 1.4
    c = _links(d, 22, 1.0)[:n_of(d)]
    t = tl(d)
    hum = (np.sin(2 * np.pi * 98 * t) + .6 * np.sin(2 * np.pi * 117 * t) + .3 * np.sin(2 * np.pi * 196 * t)) * points(d, [(0, 0), (1.1, 1), (d, 0)])
    hum *= .3
    hum[:len(c)] += c * .7
    return finish(_wet(hum, 1.1, .2, 3200), .6)


def ringer_crash():
    """Bronze against stone."""
    seed(3830)
    d = 3.4
    x = _bigbell(d, 124, 2.4, 1.03) + lp(crackle(d, 90, 200, 2600, 220), 2400) * np.exp(-tl(d) * 2.6) * 1.1
    h = np.tanh(drum(110, 28, 1.6, 1, .6) * 2.4)
    x[:len(h)] += h
    return finish(_wet(x, 1.6, .24, 3600), .92)


def ringer_hurt(i):
    seed(3840 + i)
    d = 1.0
    x = _bigbell(d, 150 + 14 * i, 7, 1.02)
    return finish(_wet(x, .8, .16, 3400), .6)


def ringer_death():
    """The bell comes off, falls, rolls round its rim and lies still."""
    seed(3850)
    m = Mix(7.0)
    m.add(_links(1.2, 16, .8), 0, .5)
    m.add(_bigbell(4.4, 98, 1.2, 1.025), .9, .9)
    m.add(np.tanh(drum(90, 26, 1.6, 1, .5) * 2), .9, .8)
    at, gap = 2.0, .62
    for k in range(9):
        m.add(_bigbell(.7, 131 + 3 * k, 8, 1.02), at, .42 - .036 * k)
        at += gap; gap *= .84
    a = _breath(1.8, 'uo', .55)
    m.add(a / np.std(a) * .16 * env(1.8, .4, 1.2), 4.9, .6)
    return finish(_wet(mono(m.buf), 2.0, .28, 3200), .85)


def _ember(d, seed_from, f=46):
    """A hollow roar: a low voice inside a stove, coals cracking."""
    t = tl(d)
    x = np.tanh((np.sin(2 * np.pi * f * t + 2 * np.sin(2 * np.pi * 3.1 * t)) + .5 * np.sin(2 * np.pi * f * 1.51 * t)) * 1.6) * .4
    a = _breath(d, seed_from, .42)
    return x + a / np.std(a) * .22 + crackle(d, 26, 500, 4200, 320) * .35


def extinct_wake():
    seed(3900)
    d = 4.2
    x = _ember(d, 'uoau') * points(d, [(0, 0), (.9, .6), (1.7, 1), (d, 0)])
    m = Mix(d + .8)
    m.add(x, 0, .8)
    m.add(_bigbell(3.0, 62, 1.1, 1.03), 1.2, .45)
    m.add(choir('D#3', 3, .8, 'ou', .3, 1.4, 3, .012, .15), .9, .4)
    return finish(_wet(mono(m.buf), 2.6, .34, 3000), .9)


def extinct_step(i):
    """Slag on stone, a dead lantern swings."""
    seed(3905 + i)
    d = 1.1
    x = np.tanh(drum(74, 28, d, 1, .5) * 1.8) * .8 + lp(crackle(d, 70, 300, 3000, 240), 2600) * np.exp(-tl(d) * 9) * .6
    c = _links(d, 3, .3)[:n_of(d)]
    x[:len(c)] += c * .28
    return finish(_wet(x, 1.3, .22, 2400), .65)


def extinct_tell(i):
    seed(3910 + i)
    d = 1.5
    x = _ember(d, ('uo', 'ou')[i], 58) * points(d, [(0, 0), (1.1, 1), (d, 0)])
    c = _links(d, 12, 1.0)[:n_of(d)]
    x[:len(c)] += c * .3
    return finish(_wet(x, 1.4, .24, 3000), .65)


def extinct_sweep(i):
    seed(3915 + i)
    d = 1.2
    w = varfilter_noise(d, points(d, [(0, 240), (.22, 1500), (.5, 500), (d, 160)]), 1.6) * points(d, [(0, 0), (.2, 1), (.6, .3), (d, 0)])
    x = w / np.max(np.abs(w)) + crackle(d, 90, 700, 5000, 400) * np.exp(-tl(d) * 5) * .5
    h = np.tanh(drum(100, 36, .8, 1, .4) * 1.4)
    x[n_of(.18):n_of(.18) + len(h)] += h * .5
    return finish(_wet(x, 1.0, .2, 3600), .7)


def extinct_slam():
    seed(3920)
    d = 3.6
    x = lp(crackle(d, 110, 160, 2400, 200), 2200) * np.exp(-tl(d) * 2) * 1.2
    h = np.tanh(drum(96, 22, 2.2, 1, .5) * 2.8)
    x[:len(h)] += h * 1.2
    b = _bigbell(3.0, 73, 2, 1.03)
    x[:len(b)] += b * .35
    return finish(_wet(x, 2.2, .28, 3000), .95)


def extinct_draw():
    """It breathes in, for four seconds."""
    seed(3925)
    d = 4.4
    up = points(d, [(0, 120), (3.8, 1500), (4.1, 200), (d, 80)])
    w = varfilter_noise(d, up * (1 + wander(d, 4, .2)), 1.5) * points(d, [(0, 0), (3.7, 1), (4.05, .1), (d, 0)])
    t = tl(d)
    f = points(d, [(0, 38), (3.8, 82), (d, 82)])
    hum = np.sin(2 * np.pi * np.cumsum(f) / len(t) * d) * points(d, [(0, 0), (3.6, 1), (4.0, 0), (d, 0)])
    return finish(_wet(w / np.max(np.abs(w)) * .7 + hum * .5, 1.8, .26, 3600), .85)


def extinct_kneel():
    """The light finds it: knees on stone, all its lanterns ring at once."""
    seed(3930)
    m = Mix(4.6)
    for k, note in enumerate(('D4', 'A4', 'D5')): m.add(choir(note, 2.6, .3, 'aa', .2, 1.6, 3, .008, .1), .05 + k * .1, .3)
    m.add(np.tanh(drum(84, 26, 1.6, 1, .5) * 2), .7, .9)
    m.add(np.tanh(drum(76, 24, 1.6, 1, .5) * 2), 1.05, .7)
    m.add(_links(2.0, 30, 1.5), .7, .6)
    m.add(_ember(2.2, 'ao', 52) * env(2.2, .1, 1.5), .4, .5)
    return finish(_wet(mono(m.buf), 2.2, .3, 4200), .88)


def extinct_hurt(i):
    seed(3935 + i)
    d = .8
    x = crackle(d, 120, 600, 4600, 380) * np.exp(-tl(d) * 7) * .8 + _bigbell(d, 170 + 22 * i, 9, 1.03) * .4
    h = lp(drum(120, 50, .6, .8, .4), 900)
    x[:len(h)] += h * .6
    return finish(_wet(x, .9, .18, 3600), .6)


def extinct_death():
    """The coal flares, the crown comes down piece by piece, one clean chord is left."""
    seed(3940)
    m = Mix(9.0)
    m.add(_ember(3.4, 'aou', 44) * points(3.4, [(0, 0), (.3, 1), (3.4, 0)]), 0, .8)
    at = 1.0
    for k in range(7):
        m.add(_bigbell(1.6, 110 + 17 * k, 4, 1.02), at, .3)
        m.add(drum(80, 30, .8, .8, .4), at, .35)
        at += .42 - .02 * k
    for k, note in enumerate(('D3', 'A3', 'D4', 'F#4', 'A4')): m.add(choir(note, 4.4, 1.2, 'aa', .4, 2.4, 3, .008, .1), 3.4 + .12 * k, .3)
    return finish(_wet(mono(m.buf), 2.8, .36, 4600), .88)


def beast_gone(i):
    """What held the beast together lets go: a breath in, a soft blow of light, and for long after it the glass and the dust come down."""
    seed(3860 + i)
    m = Mix(6.5)
    d = 1.1
    pull = varfilter_noise(d, points(d, [(0, 260), (d, 2600)]), 1.4) * points(d, [(0, 0), (.95, 1), (d, 0)])
    m.add(pull / np.max(np.abs(pull)), 0, .4)
    m.add(np.tanh(drum(74, 26, 2.2, 1, .2) * 2.2), 1.08, .9)
    air = lp(noise(2.4), 1500) * np.exp(-tl(2.4) * 2.4)
    m.add(air / np.max(np.abs(air)), 1.08, .5)
    for n in (('E4', 'B4', 'G4'), ('G3', 'D4', 'Bb3'))[i]: m.add(choir(n, 2.6, .5, 'oa', .1, 2.0, 3, .006, .06), 1.1, .3)
    for k in range(26): m.add(bell((('E6', 'G6', 'B6', 'E7'), ('G5', 'D6', 'Bb6', 'G6'))[i][k % 4], 1.6, .3, 2.76), 1.15 + 3.6 * rng.random() ** 1.5, rng.uniform(.05, .2))
    m.add(crackle(4.5, 26, 1800, 8000, 900) * np.exp(-tl(4.5) * .7), 1.2, .25)
    return finish(_wet(mono(m.buf), 2.4, .34, 5200), .85)


def root_creep(i):
    seed(400 + i)
    d = 1.6
    x = varfilter_noise(d, points(d, [(0, 90), (.8, 260 + 60 * i), (d, 120)]) * (1 + .35 * np.sin(2 * np.pi * (9 + 3 * i) * tl(d))), 14) * env(d, .3, .8)
    x = x / np.max(np.abs(x)) + crackle(d, 35, 250, 2200, 180) * env(d, .2, .8)
    return finish(_wet(x, 1.2, .25, 2200), .8)


def root_cut():
    seed(405)
    x = np.concatenate([bp(noise(.12), 300, 3500) * np.exp(-tl(.12) * 30), np.zeros(n_of(1.6))])
    v = voiced(points(1.4, [(0, 330), (.15, 480), (1.4, 110)]), 'ea', 1.4, .05, .4) * env(1.4, .02, 1.0)
    x[n_of(.05):n_of(.05) + len(v)] += v / np.max(np.abs(v)) * .7
    return finish(_wet(x, 1.6, .32, 3000), .8)


def root_heart():
    seed(406)
    x = np.zeros(n_of(1.6))
    for at, g in ((0, 1), (.26, .75)):
        h = drum(105, 52, .8, 1, .1) + np.pad(lp(noise(.2), 700) * env(.2, .01, .15) * .2, (0, n_of(.8) - n_of(.2)))
        x[n_of(at):n_of(at) + len(h)] += h * g
    return finish(_wet(np.tanh(x * 3), 1.6, .3, 1600), .85)


def siege_horn():
    """The Darkness calls. Stereo, for everyone."""
    seed(410)
    m = Mix(6)
    for k, (at, d, f0, f1) in enumerate(((0, 1.5, 73, 73), (1.7, 3.0, 73, 69))):
        t = tl(d + .8)
        f = np.interp(t, [0, .2, d, d + .8], [f0 * .92, f0, f1, f1 * .9])
        ph = 2 * np.pi * np.cumsum(f) / SR
        swell = np.interp(t, [0, .35, d, d + .8], [0, 1, .85, 0])
        x = sum(np.sin(h * ph) / h ** (1.5 - .6 * swell) for h in range(1, 22))
        m.add(np.tanh(x * swell * .8), at, .5, -.25 + .5 * k)
    m.add(drum(80, 26, 3, 1, .2), 1.7, .8)
    return finish(reverb(m.buf, 4.0, .45, 2600)[:n_of(8)] * env(8, .01, 2.5)[:, None], .88)


def split_crack():
    seed(411)
    m = Mix(5)
    for k in range(14):
        m.add(bp(noise(.12), 250, 5000) * np.exp(-tl(.12) * 38), .04 * k + rng.uniform(0, .05) * k, rng.uniform(.3, .9), rng.uniform(-.8, .8))
    m.add(rumble(4, 25, 120) * points(4, [(0, 0), (.4, 1), (4, 0)]), .1, 1.2)
    m.add(drum(70, 22, 3, 1, .4), .5, .9)
    m.add(sine(points(3, [(0, 900), (3, 220)]), 3) * env(3, .4, 2.2), .5, .06, .4)
    return finish(reverb(m.buf, 3.0, .32, 3600)[:n_of(6)] * env(6, .002, 2)[:, None], .9)


def rift_loop():
    """The hum of an open tear: a low beating chord, air that is being drawn in, thin glassy overtones. Seamless."""
    seed(417)
    dur = 12.0
    t = tl(dur)
    x = np.zeros(len(t))
    for f, g in ((55, .9), (55.5, .7), (82.4, .5), (116.5, .35), (233.1, .16), (466.2, .07)):
        x += g * np.sin(2 * np.pi * f * t + 1.1 * np.sin(2 * np.pi * t / 6 + f)) * (1 + .3 * np.sin(2 * np.pi * t / 3 + f))
    suck = bp(noise(dur), 300, 1500) * (.5 + .5 * np.sin(2 * np.pi * t / 4)) ** 2
    glass = sum(np.sin(2 * np.pi * f * t) * (.5 + .5 * np.sin(2 * np.pi * t / p)) ** 4 for f, p in ((1244.5, 4), (1318.5, 6), (1864.7, 3)))
    return finish(crossfade_loop(x * .38 + suck * .22 + glass * .02, 2.0), .7)


def rift_close():
    m = Mix(3.2)
    r = varfilter_noise(1.0, np.linspace(200, 3500, n_of(1.0)), 2) * points(1, [(0, 0), (.95, 1), (1, 0)])
    m.add(r / np.max(np.abs(r)), 0, .5)
    m.add(drum(160, 50, 1, .9, .4), .95, .8)
    for i, n in enumerate(('A4', 'E5', 'A5')):
        m.add(bell(n, 2, .6), .97 + .05 * i, .5)
    return finish(_wet(mono(m.buf), 2, .3), .85)


def event_won():
    m = Mix(6)
    at = 0
    for n, b in (('A4', .3), ('D5', .3), ('E5', .45), ('F#5', 1.5)):
        m.add(piano(n, b + .8, .75), at, .8, .15)
        m.add(bell(n, 3, .5), at, .3, -.3)
        at += b
    for n in ('D3', 'A3', 'D4', 'F#4'):
        m.add(strings(n, 2.2, .6, a=.15, r=2, cutoff=2000), 1.05, .32)
        m.add(choir(n, 2.2, .6, 'oa', a=.3, r=2), 1.05, .26)
    return finish(reverb(m.buf, 3, .3)[:n_of(7)] * env(7, .003, 2.5)[:, None], .85)


def event_lost():
    m = Mix(6)
    at = 0
    for n, b in (('A4', .4), ('D5', .4), ('Eb5', .6), ('C#5', 1.5)):
        m.add(piano(n, b + .8, .6), at, .75, -.1)
        m.add(piano(hz_midi(n) - 12.25, b + .8, .5), at + .02, .5, .1)
        at += b
    for n in ('C#2', 'G3', 'A3', 'Bb3'):
        m.add(choir(n, 2.4, .6, 'uo', a=.6, r=2.4, vib=.012), 1.3, .34)
    m.add(drum(60, 24, 3, 1, .1), 1.4, .9)
    return finish(reverb(m.buf, 3.6, .38, 2600)[:n_of(7)] * env(7, .003, 2.5)[:, None], .85)


def hz_midi(n):
    return 69 + 12 * np.log2(hz(n) / 440)


def citadel_taken():
    m = Mix(9)
    for i, ch in enumerate((('Bb2', 'F3', 'D4'), ('C3', 'G3', 'E4'), ('D3', 'A3', 'F#4', 'D5'))):
        at = i * .75
        m.add(drum(110, 36, 1.8, 1, .4), at, .9)
        for n in ch:
            m.add(strings(n, .7 if i < 2 else 3.4, .7, a=.03, r=.4 if i < 2 else 3, cutoff=3000), at, .36)
            m.add(choir(n, .7 if i < 2 else 3.4, .6, 'ao', a=.06, r=.5 if i < 2 else 3), at, .34)
    for i, n in enumerate(('A5', 'D6', 'E6', 'F#6', 'A6')):
        m.add(bell(n, 4, .5), 1.7 + i * .2, .3, .5 - i * .2)
    return finish(reverb(m.buf, 3.4, .32)[:n_of(9)] * env(9, .003, 3)[:, None], .92)


def ambush_crack(i):
    seed(420 + i)
    d = 1.1
    x = crackle(d, 28 + 10 * i, 200, 3200, 110) * env(d, .02, .7)
    for k in range(3):
        c = bp(noise(.09), 180, 2200) * np.exp(-tl(.09) * 45)
        at = n_of(rng.uniform(0, .6))
        x[at:at + len(c)] += c * .5
    return finish(_wet(x + rumble(d) * .5 * env(d, .2, .5), 1.0, .25, 2600), .8)


def ambush_burst():
    seed(425)
    d = 2.8
    x = np.zeros(n_of(d))
    h = drum(100, 28, 2.2, 1, .9)
    x[:len(h)] += h
    x += crackle(d, 160, 200, 4500, 120) * np.exp(-tl(d) * 2.6) * 1.2
    v = voiced(points(1.8, [(0, 90), (.25, 175), (1.8, 60)]), 'oae', 1.8, .06, .5) * env(1.8, .03, 1.1)
    x[n_of(.12):n_of(.12) + len(v)] += v / np.max(np.abs(v)) * .8
    return finish(_wet(np.tanh(x * 1.3), 2, .3, 3200), .92)


# ---------------------------------------------------------------- buildings and machines

def hearth(i):
    seed(500 + i)
    d = 3.0
    x = crackle(d, 11) + lp(noise(d), 260) * .10 * (1 + wander(d, 5, .5))
    return finish(x * env(d, .4, .6), .6)


def forge_strike(i):
    seed(510 + i)
    d = 1.4
    t = tl(d)
    x = np.zeros(len(t))
    for r, g, k in ((1, 1, 5), (2.76, .7, 7), (5.4, .5, 10), (8.93, .3, 15), (4.07, .4, 9)):
        x += g * np.sin(2 * np.pi * (410 + 24 * i) * r * t) * np.exp(-t * k)
    x = x * .4 + hp(noise(d), 1500) * np.exp(-t * 60) * .5
    h = drum(170, 70, .5, .9, .4)
    x[:len(h)] += h
    x += crackle(d, 50) * np.exp(-t * 4) * .6
    return finish(_wet(x, .9, .2), .85)


def forge_done():
    m = Mix(3.4)
    m.add(hp(noise(1.4), 1200) * np.exp(-tl(1.4) * 3), 0, .22)
    for i, n in enumerate(('D4', 'A4', 'D5', 'F#5')):
        m.add(bell(n, 2.6, .7, 2.41), .1 + i * .09, .5)
    m.add(drum(130, 45, 1, .8, .3), 0, .7)
    return finish(_wet(mono(m.buf), 1.8, .28), .85)


def cleanse():
    m = Mix(2.8)
    w = varfilter_noise(1.4, points(1.4, [(0, 500), (1.4, 5200)]), 1.6) * env(1.4, .3, .8)
    m.add(w / np.max(np.abs(w)), 0, .28)
    for i, n in enumerate(('E5', 'A5', 'B5', 'E6')):
        m.add(bell(n, 2, .6), .1 + i * .13, .5)
    return finish(_wet(mono(m.buf), 1.8, .34), .75)


def tower_bell():
    d = 4.5
    t = tl(d)
    x = sum(g * np.sin(2 * np.pi * 196 * r * t) * np.exp(-t * k) for r, g, k in
            ((.5, .7, .8), (1, 1, 1.1), (1.19, .7, 1.4), (1.5, .4, 1.8), (2, .6, 2.1), (2.74, .3, 3), (3.76, .2, 4.5), (5.2, .12, 7)))
    x += bp(noise(d), 800, 4000) * np.exp(-t * 70) * .8
    return finish(_wet(x, 2.2, .25), .9)


def observatory():
    m = Mix(3.2)
    for i in range(7):
        m.add(tick(.6, 1800 + 200 * (i % 3)), i * .11, .5)
    for i, n in enumerate(('B4', 'F#5', 'C#6', 'G#6')):
        m.add(bell(n, 2.4, .5, 1.99), .7 + i * .1, .45)
    return finish(_wet(mono(m.buf), 2.6, .4), .7)


def trap(i):
    seed(520 + i)
    m = Mix(2.0)
    if i == 0:
        s = varfilter_noise(.9, np.linspace(2600, 160, n_of(.9)), 3) * points(.9, [(0, .1), (.8, 1), (.9, 0)])
        m.add(s / np.max(np.abs(s)), 0, .6)
        m.add(forge_strike(1)[:n_of(.9)] * env(.9, .001, .5), .88, .7)
    else:
        m.add(bell('Eb4', 1.6, .6, 1.41), 0, .5)
        m.add(whisper(3, 9, .8), .1, .4)
    return finish(_wet(mono(m.buf), 1.2, .28, 3200), .8)


def machine(kind):
    """One working breath of a machine; the game plays them at random moments."""
    seed({'light': 530, 'shadow': 531, 'dusk': 532, 'star': 533, 'echo': 534}[kind])
    d = 2.4
    t = tl(d)
    e = env(d, .35, 1.0)
    if kind == 'light':
        x = sum(np.sin(2 * np.pi * f * t) * g for f, g in ((147, .6), (294, .4), (441, .25))) * (.7 + .3 * np.sin(2 * np.pi * 9 * t)) * .5
        x += bp(noise(d), 1500, 4000) * (.5 + .5 * np.sign(np.sin(2 * np.pi * 9 * t))) * .05
    elif kind == 'shadow':
        x = varfilter_noise(d, 180 + 90 * np.sin(2 * np.pi * 2.5 * t), 7) * .35 + crackle(d, 24, 200, 1500, 160) * .8
    elif kind == 'dusk':
        x = np.zeros(len(t))
        for _ in range(15):    # bubbles
            b = .09
            f = rng.uniform(180, 520)
            s = np.sin(2 * np.pi * np.cumsum(np.linspace(f, f * 1.9, n_of(b))) / SR) * env(b, .01, .06)
            at = rng.integers(0, len(t) - len(s))
            x[at:at + len(s)] += s * rng.uniform(.3, .9)
        x += lp(noise(d), 300) * .15
    elif kind == 'star':
        m = Mix(d)
        for _ in range(6):
            m.add(bell(rng.choice(['D6', 'E6', 'A6', 'B6', 'F#6']), 1.6, .5), rng.uniform(0, .9), .5)
        x = mono(m.buf)
    else:
        x = np.zeros(len(t))
        p = sine(points(.5, [(0, 330), (.5, 311)]), .5) * env(.5, .02, .4)
        for k in range(5):
            at = n_of(k * .36)
            x[at:at + len(p)] += p * .62 ** k
    return finish(_wet(x * e, 1.4, .3, 3600), .6)


def machine_assemble():
    m = Mix(5)
    for i in range(6):
        m.add(forge_strike(i % 3)[:n_of(.7)] * env(.7, .001, .4), .22 * i * (1 - i * .03), .28 + .04 * i)
    w = varfilter_noise(1.4, np.linspace(200, 3200, n_of(1.4)), 1.5) * points(1.4, [(0, 0), (1.35, 1), (1.4, 0)])
    m.add(w / np.max(np.abs(w)), 0, .4)
    m.add(drum(130, 34, 2, 1, .4), 1.4, .9)
    for n in ('D3', 'A3', 'D4', 'E4', 'A4'):
        m.add(choir(n, 1.0, .6, 'oa', a=.05, r=2), 1.42, .3)
    m.add(bell('A5', 3, .6), 1.44, .4)
    return finish(_wet(mono(m.buf), 2.4, .3), .88)


# ---------------------------------------------------------------- the ordinary world

def bird(i):
    """Four different small songs."""
    seed(550 + i)
    m = Mix(2.6)
    at = .05
    for k in range((5, 3, 7, 4)[i]):
        d = (.09, .28, .055, .16)[i] * rng.uniform(.85, 1.2)
        f0 = (3300, 2500, 4300, 2900)[i] * rng.uniform(.93, 1.08)
        f1 = f0 * ((1.35, .8, 1.12, 1.25)[i] if k % 2 == 0 else (.8, 1.18, .9, .75)[i])
        t = tl(d)
        f = np.linspace(f0, f1, len(t)) * (1 + (.0, .03, .0, .05)[i] * np.sin(2 * np.pi * 38 * t))
        m.add((sine(f, d) + .12 * sine(f * 2, d)) * env(d, d * .25, d * .5), at, rng.uniform(.35, .6))
        at += d + rng.uniform(.03, (.10, .22, .05, .16)[i])
    return finish(_wet(mono(m.buf), 1.8, .35, 6500), .5)


def crickets():
    """Night grass. Stereo, seamless."""
    seed(560)
    d = 22.0
    t = tl(d)
    out = np.zeros((len(t), 2))
    for v in range(7):
        f = rng.uniform(3700, 5200)
        rate = rng.uniform(.9, 1.7)       # chirps per second
        pulse = np.clip(np.sin(2 * np.pi * rng.uniform(26, 36) * t), 0, 1) ** 2
        gate = (np.mod(t * rate + rng.uniform(0, 1), 1) < rng.uniform(.22, .4)).astype(float)
        gate = lp(gate, 30) * np.clip(.6 + wander(d, .3, .7), 0, 1)
        out += pan(np.sin(2 * np.pi * f * t) * pulse * gate, rng.uniform(-1, 1)) * rng.uniform(.12, .4)
    air = bp(noise(d), 300, 1500) * .05
    out += np.stack([air, np.roll(air, 5000)], 1)
    return finish(crossfade_loop(out, 2.0), .4)


def wind():
    """Wind on open ground. Stereo, seamless."""
    seed(561)
    d = 26.0
    out = np.zeros((n_of(d), 2))
    for ch in (0, 1):
        low = bp(noise(d), 90, 420) * np.clip(.5 + wander(d, .35, .5), .1, 1)
        mid = bp(noise(d), 420, 1300) * np.clip(.35 + wander(d, .5, .55), 0, 1) * .8
        out[:, ch] = low + mid
    return finish(crossfade_loop(out, 4.0), .5)


# ---------------------------------------------------------------- mines

def _cave(x, size=3.6, wet=.5, bright=2200):
    """The same sound at the far end of a stone passage."""
    return mono(reverb(x, size, wet, bright, .045))


def mine_loop():
    """The air of a mine: stone pressing from above, a draught in the passages. Nothing in it can be pointed at. Stereo, seamless."""
    seed(700)
    d = 40.0
    t = tl(d)
    out = np.zeros((len(t), 2))
    for ch in (0, 1):
        press = bp(noise(d), 45, 130) * (1 + wander(d, .15, .4))
        draught = bp(noise(d), 170, 460) * np.clip(.25 + wander(d, .22, .5), .04, 1) * .9
        whistle = bp(noise(d), 610, 700) * np.clip(wander(d, .18, .55), 0, 1) * .5
        out[:, ch] = press * .8 + draught * 1.3 + whistle * 1.3
    out += (np.sin(2 * np.pi * 55 * t) * .022 + np.sin(2 * np.pi * 110 * t) * .014 + np.sin(2 * np.pi * 165.4 * t) * .010)[:, None] * (1 + .5 * np.sin(2 * np.pi * t / 18))[:, None]
    return finish(crossfade_loop(out, 4.0), .5)


def mine_deep():
    """Below the old stone: two low tones that do not quite agree, and something like very slow breath. Stereo, seamless."""
    seed(701)
    d = 45.0
    t = tl(d)
    breath = np.clip(np.sin(2 * np.pi * t / 9.0), 0, 1) ** 1.6
    out = np.zeros((len(t), 2))
    for ch in (0, 1):
        out[:, ch] = bp(noise(d), 50, 110) * .7 + bp(noise(d), 160, 480) * breath * 1.1
    for f, g, side in ((43.6, .035, 0), (44.1, .035, 1), (87.3, .035, 1), (92.5, .03, 0), (174.6, .022, 0), (185.2, .022, 1), (261.8, .008, 1)):
        out[:, side] += g * np.sin(2 * np.pi * f * t + .8 * np.sin(2 * np.pi * t / 15))
    return finish(crossfade_loop(out, 5.0), .5)


def mine_drip(i):
    """A drop falls into a puddle; once two, once a slow row."""
    seed(710 + i)
    d = 1.6
    m = Mix(d)
    for at, g in (((0, 1),), ((0, 1), (.31, .5)), ((0, .9),), ((0, .7), (.52, .6), (1.02, .45)), ((0, 1),))[i]:
        f = rng.uniform(620, 1150)
        k = .07
        plop = sine(np.linspace(f, f * 1.9, n_of(k)), k) * np.exp(-tl(k) * 45)
        m.add(plop, at, g)
        m.add(hp(noise(.012), 2500) * np.exp(-tl(.012) * 300), at, .12 * g)
    return finish(_cave(mono(m.buf), 2.6, .45, 4200), .6)


def _grit(d, density, lo, hi):
    return crackle(d, density, lo, hi, 260)


def mine_stone(i):
    """Stone settling: grit runs down a wall, a slab shifts, a pebble jumps from step to step."""
    seed(720 + i)
    d = 3.2
    m = Mix(d)
    if i in (0, 3):
        m.add(_grit(d, 34, 700, 4200) * points(d, [(0, 0), (.15, 1), (1.1 + .4 * i / 3, .4), (d, 0)]), 0, .6)
    elif i == 1:
        for at, g in ((0, 1), (.13, .5)):
            m.add(bp(drum(170, 90, .5, .9, 1.8), 90, 1000), at, g * .8)
        m.add(_grit(1.8, 26, 500, 2600) * env(1.8, .02, 1.5), .1, .5)
    elif i == 2:
        at, gap = 0.0, .42
        while gap > .035:
            c = .05
            m.add(bp(noise(c), 900, 2600) * np.exp(-tl(c) * 130) + .5 * sine(rng.uniform(1300, 1700), c) * np.exp(-tl(c) * 120), at, .4 + gap, rng.uniform(-.2, .2))
            at += gap
            gap *= .78
    else:
        x = varfilter_noise(1.6, points(1.6, [(0, 150), (.7, 230), (1.6, 120)]) * (1 + .35 * np.sign(np.sin(2 * np.pi * 17 * tl(1.6)))), 9) * env(1.6, .25, .8)
        m.add(x / np.max(np.abs(x)), 0, .7)
    return finish(_cave(mono(m.buf), 2.8, .4, 3000), .65)


def _tap(vel=1.0, f=1.0):
    """A pick against stone."""
    d = .16
    t = tl(d)
    x = bp(rng.standard_normal(len(t)), 700, 2800) * np.exp(-t * 75)
    x += .35 * sum(np.sin(2 * np.pi * k * f * t) * np.exp(-t * r) for k, r in ((1730, 60), (2890, 85), (430, 50)))
    return x * vel


def mine_far(i):
    """Rare, far, never explained. No voices: dry small noises and the pause after them."""
    seed(740 + i)
    d = 5.0
    m = Mix(d)
    if i == 0:          # steps that stop
        for k in range(5):
            at = .62 * k + rng.uniform(0, .05)
            m.add(bp(drum(150, 95, .2, .8, 2.2), 110, 900), at, .8 - .05 * k)
            m.add(_grit(.22, 60, 600, 2200) * env(.22, .02, .18), at + .02, .9)
    elif i == 1:        # one knock, a long pause, one knock
        for at in (0, 2.7):
            m.add(bp(drum(210, 130, .4, .9, 2.0), 120, 1100), at, 1)
    elif i == 2:        # a load dragged over stone, in two pulls
        for at, k in ((0, 1.3), (2.1, 1.0)):
            m.add(bp(noise(k), 160, 720) * env(k, .2, .35) * (.6 + .4 * np.abs(wander(k, 24, 1))), at, .45)
    elif i == 3:        # air let out slowly
        m.add(bp(noise(3.4), 240, 800) * env(3.4, 1.3, 1.9, 1.6), 0, .5)
    else:               # a beam takes the weight
        x = varfilter_noise(2.4, points(2.4, [(0, 210), (1.1, 330), (2.4, 190)]) * (1 + .2 * np.sin(2 * np.pi * 21 * tl(2.4))), 24) * env(2.4, .3, 1.0)
        m.add(x / np.max(np.abs(x)), 0, .7)
        m.add(tick(1, 1500), 2.5, .8)
    return finish(lp(_cave(mono(m.buf), 4.2, .7, 1500), 1900), .6)


def mine_answer(i):
    """Somebody else's pick, in the rhythm of a Keeper's own."""
    seed(750 + i)
    m = Mix(3.0)
    for k in range((3, 4)[i]):
        m.add(_tap(1 - .12 * k), .34 * k + rng.uniform(0, .015), 1)
    return finish(lp(_cave(mono(m.buf), 3.8, .65, 2000), 2300), .6)


# ---------------------------------------------------------------- items and players

def beam():
    d = 1.1
    x = sine(points(d, [(0, 520), (.08, 1320), (d, 860)]), d) * env(d, .01, .9) * .4
    x += sine(points(d, [(0, 262), (.08, 660), (d, 430)]), d) * env(d, .01, .9) * .4
    x += hp(noise(d), 2500) * np.exp(-tl(d) * 8) * .2
    return finish(_wet(x, 1.2, .3), .7)


def flash():
    d = 2.0
    x = noise(d) * np.exp(-tl(d) * 16) * .7
    h = drum(180, 40, 1.4, 1, .6)
    x[:len(h)] += h * .8
    b = bell('A5', 2.0, .8)
    x[:len(b)] += b * .7
    return finish(_wet(x, 1.8, .3), .9)


def recharge():
    m = Mix(1.8)
    x = sine(points(.9, [(0, 220), (.9, 880)]), .9) * env(.9, .1, .1)
    m.add(x, 0, .3)
    m.add(bell('A5', 1.4, .6), .85, .6)
    m.add(bell('E6', 1.4, .5), .92, .5)
    return finish(_wet(mono(m.buf), 1.2, .25), .7)


def beacon_place():
    m = Mix(3)
    for n in ('D4', 'A4', 'E5'):
        m.add(choir(n, .9, .6, 'oa', a=.15, r=1.4), 0, .4)
    m.add(bell('D5', 2.6, .7), .05, .5)
    return finish(_wet(mono(m.buf), 1.8, .3), .8)


def heartbeat():
    x = np.zeros(n_of(1.0))
    for at, g in ((0, 1), (.24, .65)):
        h = lp(np.tanh(drum(98, 54, .5, 1, .08) * 2.5), 420)
        x[n_of(at):n_of(at) + len(h)] += h * g
    return finish(x, .85)


PANT = (.72, .76, .84, .96, 1.14, 1.4, 1.7)       # the same breaths move the camera in client/fx/FrightFx


def knocker_breath(i):
    """Its own breath, close behind one's back: air over the teeth, slow and a little hoarse, not in need of anything."""
    seed(3811 + i)
    breaths = ((1.15, 1.25, 1.35, 1.5), (1.3, 1.2, 1.45, 1.4))[i]
    m = Mix(sum(breaths) + .8)
    at = .05
    for k, d in enumerate(breaths):
        g = (.8, 1, .95, .7)[k]
        a, b = d * .40, d * .50
        x = _breath(a, 'ea', .98) * points(a, [(0, 0), (a * .7, 1), (a, 0)])
        m.add(x / np.max(np.abs(x)) * .62 * g, at)
        y = _breath(b, 'ao', .80) * points(b, [(0, 0), (b * .16, 1), (b * .5, .45), (b, 0)])
        m.add(y / np.max(np.abs(y)) * g, at + a + d * .04)
        at += d
    return finish(_wet(lp(hp(mono(m.buf), 130), 4600), .7, .16, 2600), .55)


def _air(d, shape, throat, hiss):
    """Breath of a living person: the whole mouth is open, so the air is broad and soft, with only a hint of a vowel in it."""
    src = noise(d)
    x = .55 * lp(hp(src, 260), 2400) + hiss * lp(hp(src, 2400), 7500)
    for F, wide, g in throat:
        x += bp(src, F - wide, F + wide) * g
    x = x / np.std(x) * points(d, shape)
    return x * (1 + .22 * lp(noise(d), 11) / .1 * .1)


def pant():
    """The Keeper catches their breath after a fright: a gulp of air, quick shaky breaths with a thread of voice in the first ones, then a long sigh."""
    seed(3841)
    m = Mix(sum(PANT) + .9)
    at = .05
    for k, d in enumerate(PANT):
        g = (1, .94, .86, .74, .6, .5, .46)[k] * rng.uniform(.93, 1.05)
        a, b = d * .36, d * (.52 if k < 6 else .66)
        # In: thin and bright, it rises and is cut off at the top.
        m.add(_air(a, [(0, 0), (a * .55, .7), (a * .9, 1), (a, 0)], [(900, 250, .25), (1900, 420, .45)], .55) * .085 * g, at)
        # Out: falls from the chest, warm and low.
        out = _air(b, [(0, 0), (.035, 1), (b * .35, .55), (b, 0)], [(560, 200, .9), (1150, 260, .55), (2500, 420, .25)], .22) * .16 * g
        voice = (.34, .26, .16, .08, 0, 0, .07)[k]
        if voice:
            t = tl(b)
            f = 128 * points(b, [(0, 1.12), (b, .80)]) * (1 + wander(b, 9, .02))
            ph = 2 * np.pi * np.cumsum(f) / SR
            buzz = sum(np.sin(n * ph) / n ** 1.1 for n in range(1, 16))
            throat = bp(buzz, 420, 760) + .5 * bp(buzz, 980, 1350) + .35 * lp(buzz, 260)
            throat = throat / np.std(throat) * (.7 + .3 * lp(np.abs(noise(b)), 25) / .1 * .1)
            out = out + throat * voice * .16 * g * points(b, [(0, 0), (.04, 1), (b * .3, .3), (b * .55, 0), (b, 0)])
        m.add(out, at + a + d * .03)
        at += d
    return finish(lp(hp(mono(m.buf), 90), 7800), .55)


def rescue():
    m = Mix(4)
    b = lp(noise(1.0), 1800) * env(1.0, .6, .3)
    m.add(b, 0, .3)
    for i, n in enumerate(('A4', 'D5', 'F#5', 'A5')):
        m.add(piano(n, 1.5, .6), .7 + i * .09, .7)
    for n in ('D3', 'A3', 'F#4'):
        m.add(choir(n, 1.2, .6, 'a', a=.3, r=1.4), .7, .36)
    return finish(_wet(mono(m.buf), 2, .3), .85)


def fall():
    m = Mix(4)
    m.add(drum(90, 24, 2.6, 1, .4), 0, 1)
    m.add(piano('Eb3', 2, .7), .05, .7)
    m.add(piano('A2', 2, .7), .05, .7)
    r = varfilter_noise(2, np.linspace(1500, 90, n_of(2)), 2) * env(2, .02, 1.6)
    m.add(r / np.max(np.abs(r)), 0, .5)
    return finish(_wet(mono(m.buf), 2.6, .4, 2400), .88)


def relic():
    m = Mix(2.6)
    for i, n in enumerate(('D4', 'G4', 'C5', 'F5')):
        m.add(bell(n, 2.2, .6, 1.41), i * .05, .5)
    return finish(_wet(mono(m.buf), 2.2, .4, 3500), .75)


# ---------------------------------------------------------------- interface

def rays_loop():
    """Quiet shimmer behind the Rays tree. Stereo, seamless."""
    seed(600)
    d = 24
    m = Mix(d + 8)
    for i, ch in enumerate((('D3', 'A3', 'E4'), ('G2', 'D3', 'B3'), ('B2', 'F#3', 'D4'), ('A2', 'E3', 'B3'))):
        for n in ch:
            m.add(pad(n, 6, .4, cutoff=800, a=2.2, r=2.6), i * 6, .3)
    for _ in range(18):
        m.add(bell(rng.choice(['D6', 'E6', 'F#6', 'A6', 'B5']), 3, .4), rng.uniform(0, d), .10, rng.uniform(-.9, .9))
    return finish(fold_loop(reverb(m.buf, 3, .4), d), .5)


def rays_open():
    m = Mix(2.4)
    for i, n in enumerate(('D4', 'A4', 'D5', 'E5', 'A5')):
        m.add(bell(n, 1.8, .5), i * .055, .4, -.6 + .3 * i)
    return finish(reverb(m.buf, 1.8, .35)[:n_of(3)] * env(3, .002, 1)[:, None], .55)


def rays_hover():
    return finish(mono(reverb(bell('A6', .35, .5), .4, .2))[:n_of(.5)] * env(.5, .002, .3), .3)


def rays_unlock(i):
    m = Mix(2.6)
    ns = (('D5', 'A5', 'E6'), ('E5', 'B5', 'F#6'), ('F#5', 'A5', 'D6'))[i]
    m.add(drum(190, 80, .4, .6, .3), 0, .5)
    for k, n in enumerate(ns):
        m.add(bell(n, 2.2, .7), .02 + k * .06, .55, -.4 + .4 * k)
    return finish(reverb(m.buf, 1.8, .32)[:n_of(3)] * env(3, .002, 1)[:, None], .75)


def rays_keystone():
    m = Mix(5)
    m.add(drum(120, 34, 2, 1, .4), 0, .9)
    for n in ('D3', 'A3', 'D4', 'F#4', 'A4'):
        m.add(choir(n, 1.6, .6, 'oa', a=.08, r=2), 0, .32)
    for k, n in enumerate(('A5', 'D6', 'E6', 'F#6', 'A6')):
        m.add(bell(n, 3, .6), .1 + k * .1, .4, -.6 + .3 * k)
    return finish(reverb(m.buf, 2.8, .32)[:n_of(5)] * env(5, .002, 2)[:, None], .88)


def rays_denied():
    x = (pluck('D3', .4, .7, 700) + pluck('Eb3', .4, .5, 700))
    return finish(mono(reverb(x, .5, .15)), .5)


def page(i):
    seed(620 + i)
    d = .35
    x = varfilter_noise(d, points(d, [(0, 1800), (.15, 4200 + 500 * i), (d, 2200)]), 1.2) * points(d, [(0, 0), (.1, 1), (.18, .5), (d, 0)])
    return finish(x, .45)


# ---------------------------------------------------------------- companions and voices

def chirp(i):
    seed(700 + i)
    m = Mix(1.0)
    f0 = (1180, 1320, 990, 1480)[i]
    for k in range(1 + i % 3):
        d = .13
        s = sine(points(d, [(0, f0 * (1 + .12 * k)), (d, f0 * rng.uniform(1.15, 1.5))]), d) * env(d, .012, .08)
        m.add(s, k * .12, .5)
    m.add(bell(hz_midi('A5') + 2 * i, .8, .3), .02, .3)
    return finish(_wet(mono(m.buf), .8, .25), .55)


def wisp_grow():
    m = Mix(2.4)
    for i, n in enumerate(('A5', 'D6', 'F#6', 'A6', 'D7')):
        m.add(bell(n, 1.6, .5), i * .09, .45)
    m.add(crackle(1.2, 45) * env(1.2, .1, .8), 0, .5)
    return finish(_wet(mono(m.buf), 1.6, .3), .7)


def echo_break():
    seed(710)
    m = Mix(2.6)
    for k in range(16):
        m.add(bell(rng.uniform(70, 96), 1.0, .4, 2.76), rng.exponential(.12), .28)
    m.add(whisper(4, 6, .7)[::-1], .1, .5)
    m.add(drum(100, 40, 1, .8, .5), 0, .6)
    return finish(_wet(mono(m.buf), 2, .35, 3600), .8)


def voice_narrator(i):
    """Short cue under a subtitle: two low piano notes, like opening a book."""
    m = Mix(2.4)
    for k, n in enumerate((('A3', 'D4'), ('D4', 'C4'), ('F3', 'A3'))[i]):
        m.add(piano(n, 1.4, .45), .22 * k, .7)
    return finish(reverb(m.buf, 1.8, .3)[:n_of(3)] * env(3, .002, 1.2)[:, None], .5)


def voice_core(i):
    m = Mix(2.4)
    for n in (('D4', 'A4'), ('E4', 'B4'), ('A3', 'E4'))[i]:
        m.add(choir(n, .8, .6, ('oa', 'ae', 'uo')[i], a=.18, r=1.0, vib=.004), 0, .5)
    m.add(crackle(1.2, 22) * env(1.2, .1, .8), 0, .35)
    return finish(reverb(m.buf, 1.8, .32)[:n_of(3)] * env(3, .002, 1.2)[:, None], .55)


def voice_darkness(i):
    seed(730 + i)
    m = Mix(3.0)
    m.add(whisper(6 + i, 5.5, .7), .25, .5, -.5 + .5 * i)
    m.add(choir(('D2', 'C#2', 'Eb2')[i], 1.2, .7, 'uo', a=.6, r=1.2, vib=.015), 0, .6)
    m.add(piano('Eb4', 1.0, .5)[::-1][-n_of(1.0):], 0, .3)
    return finish(reverb(m.buf, 2.6, .42, 2600)[:n_of(3.8)] * env(3.8, .01, 1.4)[:, None], .6)


# event -> (sound category, subtitle key or None, takes, options)
# Options: loop/stream (long files), range (blocks), quality.
def takes(fn, n):
    return [(lambda i=i: fn(i)) for i in range(n)]


EFFECTS = {
    'core.loop': ('block', None, [core_loop], {'range': 26, 'quality': 4}),
    'core.hum': ('block', 'core', [core_hum], {}),
    'core.ignite': ('block', 'ignite', [core_ignite], {'range': 48}),
    'core.ignite_rise': ('block', None, [core_ignite_rise], {}),
    'core.ignite_done': ('block', 'ignite_done', [core_ignite_done], {}),
    'core.feed': ('block', 'core', takes(core_feed, 3), {}),
    'core.special': ('block', 'core', [core_special], {}),
    'core.seal': ('block', 'seal', [core_seal], {'range': 32}),
    'core.hurt': ('block', 'core_hurt', [core_hurt], {'range': 48}),
    'core.key': ('block', 'core_key', [core_key], {'range': 32}),
    'ambient.dark': ('ambient', None, [dark_loop], {'stream': True, 'quality': 3}),
    'ambient.dark_far': ('ambient', 'far', takes(dark_far, 6), {'range': 32}),
    'ambient.bird': ('ambient', 'bird', takes(bird, 4), {'range': 24}),
    'ambient.crickets': ('ambient', None, [crickets], {'stream': True, 'quality': 3}),
    'ambient.wind': ('ambient', None, [wind], {'stream': True, 'quality': 3}),
    'ambient.mine': ('ambient', None, [mine_loop], {'stream': True, 'quality': 3}),
    'ambient.mine_deep': ('ambient', None, [mine_deep], {'stream': True, 'quality': 3}),
    'ambient.mine_drip': ('ambient', 'mine_drip', takes(mine_drip, 5), {'range': 20}),
    'ambient.mine_stone': ('ambient', 'mine_stone', takes(mine_stone, 5), {'range': 28}),
    'ambient.mine_far': ('ambient', 'mine_far', takes(mine_far, 5), {'range': 40}),
    'ambient.mine_answer': ('ambient', 'mine_answer', takes(mine_answer, 2), {'range': 40}),
    'wall.pulse': ('ambient', None, [wall_pulse], {}),
    'dark.spread': ('block', 'spread', takes(dark_spread, 3), {}),
    'dark.burn': ('block', 'burn', takes(dark_burn, 2), {}),
    'event.start': ('hostile', 'event', takes(dark_stinger, 2), {}),
    'event.siege': ('hostile', 'horn', [siege_horn], {}),
    'event.split': ('hostile', 'crack', [split_crack], {}),
    'event.rift_loop': ('hostile', 'rift', [rift_loop], {'range': 72, 'quality': 4}),
    'event.rift_close': ('block', 'rift_close', [rift_close], {'range': 32}),
    'event.won': ('neutral', None, [event_won], {}),
    'event.lost': ('neutral', None, [event_lost], {}),
    'event.citadel_taken': ('neutral', None, [citadel_taken], {}),
    'root.creep': ('hostile', 'root', takes(root_creep, 3), {'range': 24}),
    'root.cut': ('hostile', 'root_cut', [root_cut], {'range': 24}),
    'root.heart': ('hostile', 'heart', [root_heart], {'range': 28}),
    'ambush.crack': ('hostile', 'ambush', takes(ambush_crack, 3), {'range': 24}),
    'ambush.burst': ('hostile', 'ambush_burst', [ambush_burst], {'range': 32}),
    'entity.whisperer.whisper': ('hostile', 'whisper', takes(whisperer_whisper, 4), {}),
    'entity.whisperer.vanish': ('hostile', 'vanish', takes(whisperer_vanish, 2), {}),
    'entity.weeper.weep': ('hostile', 'weep', takes(weeper_weep, 4), {'range': 24}),
    'entity.weeper.lunge': ('hostile', 'lunge', takes(weeper_lunge, 3), {}),
    'entity.weeper.move': ('hostile', None, takes(weeper_move, 3), {'range': 10}),
    'entity.weeper.hurt': ('hostile', 'weeper_hurt', takes(weeper_hurt, 2), {}),
    'entity.weeper.death': ('hostile', 'weeper_death', [weeper_death], {}),
    'entity.weeper.freeze': ('hostile', 'weeper_freeze', [weeper_freeze], {}),
    'entity.glutton.breath': ('hostile', 'glutton', takes(glutton_breath, 3), {'range': 20}),
    'entity.glutton.step': ('hostile', None, takes(glutton_step, 3), {'range': 20}),
    'entity.glutton.open': ('hostile', 'glutton_open', takes(glutton_open, 2), {}),
    'entity.glutton.slam': ('hostile', 'glutton_slam', takes(glutton_slam, 2), {'range': 24}),
    'entity.glutton.hurt': ('hostile', 'glutton_hurt', takes(glutton_hurt, 2), {}),
    'entity.glutton.death': ('hostile', 'glutton_death', [glutton_death], {}),
    'entity.folded.fold': ('hostile', 'folded', takes(folded_fold, 3), {}),
    'entity.folded.breath': ('hostile', 'folded_breath', takes(folded_breath, 2), {}),
    'entity.folded.vanish': ('hostile', 'folded', [folded_vanish], {}),
    'entity.guide.chime': ('neutral', 'guide_chime', takes(guide_chime, 3), {'range': 28}),
    'entity.guide.breath': ('neutral', 'guide', takes(guide_breath, 2), {'range': 20}),
    'entity.guide.step': ('neutral', None, takes(guide_step, 3), {}),
    'entity.guide.stamp': ('neutral', 'guide_stamp', takes(guide_stamp, 2), {'range': 24}),
    'entity.guide.lamp': ('neutral', 'guide_lamp', [guide_lamp], {}),
    'entity.candler.drip': ('neutral', 'candler', takes(candler_drip, 3), {}),
    'entity.candler.hum': ('neutral', 'candler_hum', takes(candler_hum, 2), {}),
    'entity.candler.out': ('neutral', 'candle_out', [candle_out], {}),
    'entity.mender.stitch': ('neutral', 'mender_stitch', takes(mender_stitch, 3), {}),
    'entity.mender.hum': ('neutral', 'mender', takes(mender_hum, 2), {}),
    'entity.hillock.breath': ('neutral', 'hillock', takes(hillock_breath, 2), {'range': 20}),
    'entity.hillock.step': ('neutral', None, takes(hillock_step, 3), {'range': 24}),
    'entity.hillock.wake': ('neutral', 'hillock_wake', [hillock_wake], {'range': 28}),
    'entity.sky_ray.song': ('neutral', 'sky_ray', takes(ray_song, 3), {'range': 72}),
    'entity.sky_ray.squeak': ('neutral', 'sky_ray_young', takes(ray_squeak, 3), {'range': 24}),
    'entity.woolback.voice': ('neutral', 'woolback', takes(woolback_voice, 3), {'range': 20}),
    'entity.woolback.hurt': ('neutral', 'woolback_hurt', [lambda: fauna_hurt(0)], {}),
    'entity.stout.voice': ('neutral', 'stout', takes(stout_voice, 3), {'range': 20}),
    'entity.stout.hurt': ('neutral', 'stout_hurt', [lambda: fauna_hurt(1)], {}),
    'entity.strider.voice': ('neutral', 'strider', takes(strider_voice, 3), {'range': 20}),
    'entity.strider.hurt': ('neutral', 'strider_hurt', [lambda: fauna_hurt(2)], {}),
    'entity.palehorn.voice': ('neutral', 'palehorn', takes(palehorn_voice, 3), {'range': 40}),
    'entity.palehorn.hurt': ('neutral', 'palehorn_hurt', [lambda: fauna_hurt(3)], {}),
    'entity.burrower.voice': ('neutral', 'burrower', takes(burrower_voice, 3), {'range': 20}),
    'entity.burrower.hurt': ('neutral', 'burrower_hurt', [lambda: fauna_hurt(4)], {}),
    'entity.surveyor.tap': ('neutral', 'surveyor_tap', takes(surveyor_tap, 3), {'range': 28}),
    'entity.surveyor.mutter': ('neutral', 'surveyor', takes(surveyor_mutter, 4), {}),
    'entity.surveyor.write': ('neutral', 'surveyor_write', takes(surveyor_write, 2), {'range': 10}),
    'wonder.door_knock': ('neutral', 'door_knock', takes(door_knock, 3), {'range': 36}),
    'wonder.door_rattle': ('neutral', 'door_rattle', [door_rattle], {}),
    'wonder.door_open': ('neutral', 'door_open', [door_open], {'range': 24}),
    'wonder.well_drop': ('neutral', 'well_drop', [well_drop], {'range': 36}),
    'wonder.well_back': ('neutral', 'well_back', [well_back], {}),
    'wonder.cast_hum': ('neutral', 'cast_hum', takes(cast_hum, 2), {'range': 36}),
    'wonder.cast_break': ('neutral', 'cast_break', [cast_break], {}),
    'item.plumb_pull': ('player', None, takes(plumb_pull, 3), {}),
    'item.plumb_found': ('player', 'plumb_found', [plumb_found], {}),
    'item.mute_bell': ('player', 'mute_bell', [mute_bell], {}),
    'entity.skulker.breath': ('hostile', 'skulker', takes(skulker_breath, 2), {}),
    'entity.skulker.bite': ('hostile', 'skulker_bite', takes(skulker_bite, 2), {}),
    'entity.skulker.hurt': ('hostile', 'skulker_hurt', takes(skulker_hurt, 2), {}),
    'entity.skulker.death': ('hostile', 'skulker_death', [skulker_death], {}),
    'entity.sooter.rattle': ('hostile', 'sooter', takes(sooter_rattle, 2), {}),
    'entity.sooter.spit': ('hostile', 'sooter_spit', takes(sooter_spit, 2), {'range': 24}),
    'entity.sooter.splat': ('hostile', None, [sooter_splat], {}),
    'entity.sooter.hurt': ('hostile', 'sooter_hurt', takes(sooter_hurt, 2), {}),
    'entity.sooter.death': ('hostile', 'sooter_death', [sooter_death], {}),
    'entity.knocker.knock': ('hostile', 'knocker', takes(knocker_knock, 2), {'range': 32}),
    'entity.knocker.breath': ('hostile', 'knocker_face', takes(knocker_breath, 2), {'range': 14}),
    'entity.knocker.face': ('hostile', 'knocker_face', [lambda: np.stack(knocker_face(), 1) * .48], {}),
    'entity.moth.flutter': ('hostile', 'moth', takes(moth_flutter, 3), {'range': 28}),
    'entity.moth.tell': ('hostile', 'moth_tell', takes(moth_tell, 2), {'range': 32}),
    'entity.moth.dive': ('hostile', 'moth', [moth_dive], {'range': 32}),
    'entity.moth.burn': ('hostile', 'moth_burn', [moth_burn], {'range': 32}),
    'entity.moth.gust': ('hostile', 'moth_gust', [moth_gust], {'range': 32}),
    'entity.moth.hurt': ('hostile', 'moth_hurt', takes(moth_hurt, 3), {}),
    'entity.moth.death': ('hostile', 'moth_death', [moth_death], {'range': 40}),
    'entity.moth.gone': ('hostile', 'beast_gone', [lambda: beast_gone(0)], {'range': 48}),
    'entity.ringer.gone': ('hostile', 'beast_gone', [lambda: beast_gone(1)], {'range': 48}),
    'entity.ringer.toll': ('hostile', 'ringer_toll', takes(ringer_toll, 2), {'range': 48}),
    'entity.ringer.step': ('hostile', None, takes(ringer_step, 3), {'range': 24}),
    'entity.ringer.tell': ('hostile', 'ringer_tell', takes(ringer_tell, 2), {'range': 32}),
    'entity.ringer.crash': ('hostile', 'ringer_crash', [ringer_crash], {'range': 40}),
    'entity.ringer.hurt': ('hostile', 'ringer_hurt', takes(ringer_hurt, 2), {}),
    'entity.ringer.death': ('hostile', 'ringer_death', [ringer_death], {'range': 40}),
    'entity.extinct.wake': ('hostile', 'extinct_wake', [extinct_wake], {'range': 64}),
    'entity.extinct.step': ('hostile', None, takes(extinct_step, 3), {'range': 32}),
    'entity.extinct.tell': ('hostile', 'extinct_tell', takes(extinct_tell, 2), {'range': 40}),
    'entity.extinct.sweep': ('hostile', None, takes(extinct_sweep, 2), {'range': 32}),
    'entity.extinct.slam': ('hostile', 'extinct_slam', [extinct_slam], {'range': 48}),
    'entity.extinct.draw': ('hostile', 'extinct_draw', [extinct_draw], {'range': 48}),
    'entity.extinct.kneel': ('hostile', 'extinct_kneel', [extinct_kneel], {'range': 48}),
    'entity.extinct.hurt': ('hostile', None, takes(extinct_hurt, 2), {'range': 24}),
    'entity.extinct.death': ('hostile', 'extinct_death', [extinct_death], {'range': 64}),
    'build.hearth': ('block', None, takes(hearth, 3), {'range': 12}),
    'build.forge_strike': ('block', 'forge', takes(forge_strike, 3), {}),
    'build.forge_done': ('block', 'forge', [forge_done], {}),
    'build.cleanse': ('block', 'cleanse', [cleanse], {}),
    'build.tower_bell': ('block', 'bell', [tower_bell], {'range': 48}),
    'build.observatory': ('block', None, [observatory], {}),
    'build.trap': ('block', 'trap', [lambda: trap(0)], {}),
    'build.trap_take': ('block', None, [lambda: trap(1)], {}),
    'machine.light': ('block', None, [lambda: machine('light')], {'range': 10}),
    'machine.shadow': ('block', None, [lambda: machine('shadow')], {'range': 10}),
    'machine.dusk': ('block', None, [lambda: machine('dusk')], {'range': 10}),
    'machine.star': ('block', None, [lambda: machine('star')], {'range': 10}),
    'machine.echo': ('block', None, [lambda: machine('echo')], {'range': 10}),
    'machine.assemble': ('block', 'assemble', [machine_assemble], {'range': 32}),
    'item.beam': ('player', 'beam', [beam], {}),
    'item.flash': ('player', 'flash', [flash], {'range': 32}),
    'item.recharge': ('player', None, [recharge], {}),
    'item.beacon': ('block', 'beacon', [beacon_place], {}),
    'item.relic': ('player', None, [relic], {}),
    'player.heartbeat': ('player', None, [heartbeat], {}),
    'player.pant': ('player', 'pant', [pant], {'range': 12}),
    'player.fall': ('player', 'fall', [fall], {'range': 32}),
    'player.rescue': ('player', 'rescue', [rescue], {'range': 32}),
    'ui.rays_loop': ('master', None, [rays_loop], {'stream': True, 'quality': 3}),
    'ui.rays_open': ('master', None, [rays_open], {}),
    'ui.rays_hover': ('master', None, [rays_hover], {}),
    'ui.rays_unlock': ('master', None, takes(rays_unlock, 3), {}),
    'ui.rays_keystone': ('master', None, [rays_keystone], {}),
    'ui.rays_denied': ('master', None, [rays_denied], {}),
    'ui.page': ('master', None, takes(page, 2), {}),
    'entity.wisp.chirp': ('neutral', 'chirp', takes(chirp, 4), {'range': 12}),
    'entity.wisp.grow': ('neutral', 'chirp', [wisp_grow], {}),
    'entity.echo.break': ('neutral', 'echo_break', [echo_break], {}),
    'voice.narrator': ('voice', None, takes(voice_narrator, 3), {}),
    'voice.core': ('voice', None, takes(voice_core, 3), {}),
    'voice.darkness': ('voice', None, takes(voice_darkness, 3), {}),
}
