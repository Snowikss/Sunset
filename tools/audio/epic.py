"""The big music: ignition, siege, Citadel. Brass, choir, massed drums, a driving synth bass, and builds that pay off."""
from functools import lru_cache

from scipy.signal import sawtooth

from synth import *


def midi(note):
    return note if not isinstance(note, str) else 69 + 12 * np.log2(hz(note) / 440)


# ---------------------------------------------------------------- instruments

@lru_cache(None)
def brass(note, dur, bright=1.0, a=.05):
    """Horns and trombones: the harder they play, the brighter they get."""
    f = hz(note)
    total = dur + .35
    t = tl(total)
    e = env(total, a, .33, .8)
    push = np.minimum(1, t / (a + .10)) * (1 - .25 * np.minimum(1, np.maximum(0, t - .15) / max(.3, dur)))
    B = (3.0 + 9.0 * push) * bright * (170 / f) ** .28
    out = np.zeros((len(t), 2))
    for v in range(3):
        fc = f * (1 + (v - 1) * .0032) * (1 + .003 * np.sin(2 * np.pi * 5.1 * t + v * 2) * np.clip(t - .4, 0, 1)) * (1 - .012 * np.exp(-t * 28))
        ph = 2 * np.pi * np.cumsum(fc) / SR
        x = np.zeros(len(t))
        for k in range(1, 30):
            if f * k > 9500:
                break
            x += np.sin(k * ph + v) * np.exp(-k / B) * (1 + .5 * np.exp(-((f * k - 620) / 350) ** 2))
        out += pan(x, (v - 1) * .5)
    return np.tanh(out * e[:, None] * .42)


@lru_cache(None)
def spicc(note, dur, bright=1.0):
    """Short, biting strings for ostinatos."""
    f = hz(note)
    t = tl(dur + .12)
    out = np.zeros((len(t), 2))
    for v in range(4):
        ph = f * (1 + (v - 1.5) * .003) * t + v * .21
        x = lp(sawtooth(2 * np.pi * ph), 1100 + 3300 * bright) + .5 * bp(sawtooth(2 * np.pi * ph), 900, 2600)
        out += pan(x, (v / 1.5 - 1) * .7)
    out += (hp(np.random.default_rng(int(f)).standard_normal(len(t)), 2500) * np.exp(-t * 90) * .5)[:, None]
    e = np.minimum(1, t / .006) * np.exp(-np.maximum(0, t - dur * .5) * 16)
    return declick(out * e[:, None] * .22, 2)


@lru_cache(None)
def bass(note, dur, cut):
    """Distorted synth bass; `cut` opens as the music builds."""
    f = hz(note)
    t = tl(dur)
    x = sum(sawtooth(2 * np.pi * f * d * t + p) for d, p in ((1, 0), (1.006, 1), (.994, 2))) / 3 + .7 * np.sin(2 * np.pi * f * t)
    x = np.tanh(lp(x, cut, 3) * 2.4)
    return declick(x * np.minimum(1, t / .004) * np.exp(-np.maximum(0, t - dur * .7) * 30) * .5, 3)


@lru_cache(None)
def chant(note, dur, vowel='a'):
    """A crowd shouting one syllable."""
    seed(int(midi(note) * 10) + len(vowel))
    return np.tanh(choir(note, dur, .9, vowel + vowel, a=.03, r=.45, voices=9, vib=.004, breath=.06) * 2.0) * .6


@lru_cache(None)
def taiko(kind, take):
    """Ten players in a hall."""
    seed(7000 + kind * 50 + take)
    f0, f1, d, snap = ((120, 42, 1.5, .7), (165, 70, .9, .8), (260, 140, .45, 1.0))[kind]
    out = np.zeros((n_of(d + .1), 2))
    for _ in range(6):
        k = rng.uniform(.93, 1.07)
        h = drum(f0 * k, f1 * k, d, rng.uniform(.7, 1), snap)
        i = n_of(rng.uniform(0, .014))
        out[i:i + len(h)] += pan(h, rng.uniform(-.8, .8)) / 3
    return np.tanh(out * 1.5)


@lru_cache(None)
def boom():
    d = 4.0
    t = tl(d)
    f = 30 + 62 * np.exp(-t * 7)
    x = np.tanh(np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 1.3) * 2.4)
    x += lp(np.random.default_rng(5).standard_normal(len(t)), 900) * np.exp(-t * 9) * .8
    return declick(x * np.minimum(1, (d - t) * 2) * .8, 3)


@lru_cache(None)
def crash(d=3.2):
    r = np.random.default_rng(6)
    t = tl(d)
    out = np.stack([hp(r.standard_normal(len(t)), 3200) for _ in (0, 1)], 1) * (np.exp(-t * 1.9) * np.minimum(1, t / .002))[:, None]
    ring = sum(np.sin(2 * np.pi * f * t + p) for f, p in zip(r.uniform(2500, 9500, 26), r.uniform(0, 6, 26))) * np.exp(-t * 2.4) / 26
    return declick(out * .28 + ring[:, None] * .5, 4)


@lru_cache(None)
def snare(take):
    r = np.random.default_rng(80 + take)
    t = tl(.32)
    x = bp(r.standard_normal(len(t)), 900, 8000) * np.exp(-t * 17) * .8 + np.sin(2 * np.pi * (185 + 70 * np.exp(-t * 60)) * t) * np.exp(-t * 22) * .8
    return declick(np.tanh(x * 1.6) * .6, 2)


@lru_cache(None)
def hat(op):
    r = np.random.default_rng(90)
    t = tl(.22 if op else .06)
    return declick(hp(r.standard_normal(len(t)), 7000) * np.exp(-t * (16 if op else 70)) * .4, 1)


def riser(dur):
    seed(77)
    t = tl(dur)
    x = np.zeros(len(t))
    blocks = 40                       # a filter that opens step by step, cross-faded
    n = noise(dur)
    w = len(t) // blocks
    for i in range(blocks):
        k = i / blocks
        a, b = max(0, i * w - w), min(len(t), i * w + 2 * w)
        seg = bp(n[a:b], 250 * 2 ** (4.2 * k), 420 * 2 ** (4.4 * k)) * np.interp(np.arange(b - a), [0, w, 2 * w, 3 * w], [0, 1, .5, 0])
        x[a:b] += seg
    f = 110 * 2 ** (2 * (t / dur) ** 1.6)
    x += .16 * sawtooth(2 * np.pi * np.cumsum(f) / SR) * (.6 + .4 * np.sin(2 * np.pi * np.cumsum(4 + 14 * t / dur) / SR))
    x = x / np.max(np.abs(x)) * (t / dur) ** 2.2
    return declick(np.stack([x, np.roll(x, 300)], 1), 8)


def braam(note, dur=2.6):
    f = midi(note)
    x = brass(f - 12, dur, 1.7, .02) + brass(f, dur, 1.5, .02) + .7 * brass(f + 7, dur, 1.2, .02)
    b = boom()[:len(x)]
    x = np.tanh(x * 2.6) * .8
    x[:len(b)] += b[:, None] * .7
    return x


# ---------------------------------------------------------------- score helpers

HOOK = [('D5', 1.5), ('E5', .5), ('F5', 2), ('F5', 1), ('E5', .5), ('D5', .5), ('Bb4', 2),
        ('C5', 1.5), ('F5', .5), ('A5', 2), ('G5', 1), ('F5', .5), ('E5', .5), ('G5', 2),
        ('A5', 1.5), ('G5', .5), ('F5', 1), ('D5', 1), ('Bb5', 1.5), ('A5', .5), ('F5', 2),
        ('G5', 1), ('A5', 1), ('Bb5', 1), ('G5', 1), ('A5', 3), ('C#6', 1)]
COUNTER = [('A4', 2), ('D5', 2), ('D5', 2), ('F5', 2), ('F5', 2), ('C5', 2), ('E5', 2), ('C5', 2),
           ('D5', 2), ('F5', 2), ('F5', 2), ('D5', 2), ('D5', 2), ('Bb4', 2), ('C#5', 2), ('E5', 2)]
PROG = [('D2', ('D3', 'A3', 'F4')), ('Bb1', ('Bb2', 'F3', 'D4')), ('F1', ('F2', 'C3', 'A3')), ('C2', ('C3', 'G3', 'E4')),
        ('D2', ('D3', 'A3', 'F4')), ('Bb1', ('Bb2', 'F3', 'D4')), ('G1', ('G2', 'D3', 'Bb3')), ('A1', ('A2', 'E3', 'C#4'))]


class Score:
    """Separate buses, so the drums can push everything else aside."""

    def __init__(self, bpm, bars, tail=5, beats=4):
        self.beat = 60 / bpm
        self.bar = self.beat * beats
        self.bars = bars
        self.len = self.bar * bars
        self.music, self.drums, self.dry = Mix(self.len + tail), Mix(self.len + tail), Mix(self.len + tail)
        self.kicks = []

    def at(self, bar, beat=0.0):
        return bar * self.bar + beat * self.beat

    def tune(self, notes, bar, inst, gain, shift=0, stretch=1.0, p=0.0):
        t = self.at(bar)
        for n, b in notes:
            self.music.add(inst(round(midi(n) + shift, 2), round(b * stretch * self.beat * .96, 3)), t, gain, p)
            t += b * stretch * self.beat

    def hit(self, kind, bar, beat, gain):
        self.drums.add(taiko(kind, int(rng.integers(0, 3))), self.at(bar, beat) + rng.uniform(0, .005), gain)
        if kind == 0:
            self.kicks.append(self.at(bar, beat))

    def render(self, rms, loop, room=2.2):
        n = len(self.music.buf)
        duck = np.ones(n)
        shape = 1 - .38 * np.exp(-np.arange(n_of(.35)) / SR * 9)
        for k in self.kicks:
            i = n_of(k)
            m = min(len(shape), n - i)
            duck[i:i + m] = np.minimum(duck[i:i + m], shape[:m])
        wet = reverb(self.music.buf * duck[:, None], room + .6, .26, 5200)[:n]
        x = wet + reverb(self.drums.buf, room, .24, 4200)[:n] + self.dry.buf * (.5 + .5 * duck[:, None])
        # glue: slow bus compression, then the limiter
        e = np.sqrt(lp((x ** 2).mean(1), 3).clip(1e-9))
        x = x / (e / np.percentile(e, 90) + .35)[:, None] ** .45
        x = fold_loop(x, self.len) if loop else x
        return master(x, rms, .95)


def drums_full(s, b, power=1.0, hats=True, roll=False):
    for beat, kind, g in ((0, 0, 1), (.75, 1, .5), (1.5, 0, .75), (2, 1, .7), (2.75, 2, .5), (3, 0, .8), (3.5, 1, .6)):
        s.hit(kind, b, beat, g * .62 * power)
    for beat in (1, 3):
        s.drums.add(snare(int(b) % 3), s.at(b, beat), .55 * power, .1)
    if hats:
        for i in range(8):
            s.dry.add(hat(i == 7), s.at(b, i * .5), (.30 if i % 2 else .18) * power, .35)
    if roll:
        for i in range(8):
            s.hit(2, b, 2 + i * .25, (.25 + i * .06) * power)


def snare_roll(s, bar, bars):
    n = int(bars * 16)
    for i in range(n):
        k = i / n
        s.drums.add(snare(i % 3), s.at(bar, i * .25), .10 + .5 * k * k, .2 * (-1) ** i)


# ---------------------------------------------------------------- pieces

def ascension():
    """The end of an ignition. From one piano to everything, exactly as the light goes out over the world."""
    s = Score(120, 64)
    seed(31)
    cut = lambda b: 160 * 2 ** (min(b, 24) / 24 * 3.6) if b < 40 else 260 * 2 ** ((b - 40) / 8 * 2.6) if b < 48 else 2400
    for b in range(64):
        up = 2 if b >= 48 else 0
        root, ch = PROG[b % 8]
        r = midi(root) + up
        c = [midi(n) + up for n in ch]
        chorus = 24 <= b < 40 or b >= 48
        quiet = b < 8 or 40 <= b < 44
        # piano pulse
        if quiet or 8 <= b < 16:
            for i, k in enumerate((0, 1, 2, 1, 2, 1, 2, 1)):
                s.music.add(piano(c[k] + (12 if i % 4 == 2 else 0), s.beat * .9, .5), s.at(b, i * .5), .5, -.3 + .1 * i)
        if b >= 4:
            for i in range(8):
                s.dry.add(bass(round(r + 12, 2), round(s.beat * .42, 3), round(cut(b), -1)), s.at(b, i * .5), (.20 if b < 16 else .34) * (1 if i % 2 == 0 else .75))
        if 8 <= b < 40 or b >= 44:
            pat = (0, 1, 2, 1) * 4
            for i in range(16):
                br = .35 if b < 16 else .7 if b < 24 or 40 <= b < 48 else 1.0
                s.music.add(spicc(round(c[pat[i]] + (12 if chorus else 0), 2), round(s.beat * .2, 3), br), s.at(b, i * .25), (.42 if i % 4 == 0 else .26) * (1 if chorus else .8))
        if b % 2 == 0 and b < 8:
            s.hit(0, b, 0, .35)
        if 8 <= b < 24 and b != 23:
            s.hit(0, b, 0, .5 + .012 * b)
            s.hit(1, b, 2.5, .3)
            if b >= 16:
                s.hit(0, b, 1.5, .45)
                s.hit(1, b, 3, .45)
                s.hit(2, b, 3.5, .35)
        if 16 <= b < 24 or 44 <= b < 48:
            for n in c:
                s.music.add(brass(round(n, 2), round(s.bar * .97, 3), .7 + .05 * (b % 8), .5), s.at(b), .24)
        if chorus:
            drums_full(s, b, 1.0, True, b % 8 == 7)
            for n in c:
                s.music.add(brass(round(n, 2), round(s.bar * .97, 3), 1.0, .05), s.at(b), .26)
                s.music.add(pad(n + 12, s.bar, .4, 2600, a=.05, r=.5), s.at(b), .22)
            s.music.add(brass(round(r, 2), round(s.bar * .97, 3), 1.2, .03), s.at(b), .34)
            for n in c[1:]:
                s.music.add(chant(round(n + 12, 2), round(s.bar * .9, 3), 'a' if b % 2 == 0 else 'o'), s.at(b), .26)
        if 40 <= b < 48:
            for n in c[1:]:
                s.music.add(choir(n + 12, s.bar, .6, 'oa', a=.3, r=.8), s.at(b), .34)
    # themes
    for n, d, at in (('A4', 1, 0), ('D5', 1, 1), ('E5', 1.5, 2), ('F5', .5, 3.5), ('E5', 1, 4), ('C5', 1, 5), ('D5', 2, 6)):
        for start in (0, 4):
            s.music.add(piano(n, d * s.beat * 2, .7), s.at(start, at * 2), .8, .15)
    s.tune(HOOK, 24, lambda n, d: strings(n, d, .9, a=.05, r=.25, cutoff=3800), .62)
    s.tune(HOOK, 32, lambda n, d: strings(n, d, .9, a=.05, r=.25, cutoff=4200), .60, 0)
    s.tune(HOOK, 32, lambda n, d: brass(n, d, 1.25), .50, -12)
    s.tune(HOOK[:14], 40, lambda n, d: piano(n, d, .8), .9)
    for start in (48, 56):
        s.tune(HOOK, start, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=5000), .62, 2)
        s.tune(HOOK, start, lambda n, d: brass(n, d, 1.4), .56, -10)
        s.tune(COUNTER, start, lambda n, d: brass(n, d, 1.0), .34, -10, p=.4)
        s.tune(HOOK, start, lambda n, d: bell(n, max(1.2, d * 1.5), .5), .22, 14, p=-.4)
    for bar, bars in ((20, 4), (44, 4)):
        s.dry.add(riser(bars * s.bar - s.beat), s.at(bar), .30)
    snare_roll(s, 46, 1.75)
    for b in (24, 48, 32, 56):
        s.drums.add(boom(), s.at(b), .8 if b in (24, 48) else .5)
        s.dry.add(crash(), s.at(b), .75)
        s.dry.add(crash()[::-1], s.at(b) - 3.2, .30)
    # the last chord
    for n in ('E2', 'E3', 'B3', 'G#4', 'E4', 'B4'):
        s.music.add(brass(n, 3.0, 1.4, .02), s.at(64), .34)
        s.music.add(chant(midi(n), 2.8, 'a'), s.at(64), .26)
    s.drums.add(boom(), s.at(64), 1.0)
    s.dry.add(crash(), s.at(64), .9)
    s.hit(0, 64, 0, .9)
    return s.render(-15.5, False)


def storm():
    """The siege. Fast, forward, no rest. Loops."""
    s = Score(140, 56)
    seed(32)
    for b in range(56):
        half = 28 <= b < 36
        climax = b >= 40
        up = 0
        root, ch = PROG[b % 8]
        r, c = midi(root) + up, [midi(n) + up for n in ch]
        if not half:
            low = [0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 12, 10, 12]
            for i in range(16):
                acc = low[i] == 12
                s.music.add(spicc(round(r + 12 + low[i], 2), round(s.beat * .2, 3), 1.0 if acc else .5), s.at(b, i * .25), .50 if acc else .30)
                if b >= 4:
                    s.dry.add(bass(round(r + 12, 2), round(s.beat * .22, 3), 1700 if climax else 900), s.at(b, i * .25), .30 if i % 4 else .42)
        if b < 4:
            s.drums.add(boom(), s.at(b), .6)
            s.hit(0, b, 0, .7)
            s.hit(0, b, .75, .5)
        elif half:
            s.music.add(braam(('D2', 'D2', 'Bb1', 'Bb1', 'G1', 'G1', 'A1', 'A1')[b - 28], s.bar * .9), s.at(b), .55 if b % 2 == 0 else .4)
            for beat, k, g in ((0, 0, .8), (1.5, 1, .4), (2, 0, .6), (3, 1, .5), (3.5, 2, .5)):
                s.hit(k, b, beat, g)
            for n in c[1:]:
                s.music.add(choir(n + 12, s.bar, .7, 'ao', a=.1, r=.6), s.at(b), .40)
        else:
            drums_full(s, b, 1.0 if b >= 12 else .8, True, b % 4 == 3)
            if climax:
                for i in (1, 3, 5, 7):
                    s.hit(1, b, i * .5, .32)
        if b >= 8 and not half:
            for beat in (0, 1.5, 3):
                for n in c:
                    s.music.add(brass(round(n, 2), round(s.beat * .42, 3), 1.4, .015), s.at(b, beat), .30)
                    if b >= 12:
                        s.music.add(chant(round(n + 12, 2), round(s.beat * .4, 3), 'a'), s.at(b, beat), .24)
    s.tune(HOOK, 12, lambda n, d: brass(n, d, 1.4), .62, -12)
    s.tune(HOOK, 20, lambda n, d: brass(n, d, 1.4), .56, -12)
    s.tune(HOOK, 20, lambda n, d: strings(n, d, .9, a=.03, r=.2, cutoff=4600), .60)
    for start in (40, 48):
        s.tune(HOOK, start, lambda n, d: brass(n, d, 1.5), .60, -12)
        s.tune(HOOK, start, lambda n, d: strings(n, d, .9, a=.03, r=.2, cutoff=5200), .60)
        s.tune(HOOK, start, lambda n, d: strings(n, d, .9, a=.03, r=.2, cutoff=5200), .30, 12)
        s.tune(COUNTER, start, lambda n, d: brass(n, d, 1.0), .32, -12, p=.5)
    s.dry.add(riser(4 * s.bar), s.at(36), .30)
    for b in (4, 12, 20, 28, 40, 48):
        s.drums.add(boom(), s.at(b), .7)
        s.dry.add(crash(), s.at(b), .6)
    snare_roll(s, 38, 2)
    return s.render(-15, True, 1.9)


def fortress():
    """Under the walls of a Citadel: slow, heavy triplets, a crowd of voices. Loops."""
    s = Score(92, 40)
    seed(33)
    prog = [('D2', ('D3', 'A3', 'F4')), ('Eb2', ('Eb3', 'Bb3', 'G4')), ('D2', ('D3', 'A3', 'F4')), ('C2', ('C3', 'G3', 'Eb4')),
            ('G1', ('G2', 'D3', 'Bb3')), ('D2', ('D3', 'A3', 'F4')), ('Eb2', ('Eb3', 'Bb3', 'G4')), ('A1', ('A2', 'E3', 'C#4'))]
    theme = [('D4', 2), ('F4', 1), ('E4', 1), ('Eb4', 2), ('G4', 2), ('F4', 1.5), ('E4', .5), ('D4', 1), ('A4', 1), ('G4', 2), ('Eb4', 2),
             ('Bb4', 2), ('A4', 1), ('G4', 1), ('A4', 2), ('F4', 2), ('G4', 1), ('F4', 1), ('Eb4', 1), ('G4', 1), ('C#5', 2), ('A4', 2)]
    third = 1 / 3
    for b in range(40):
        root, ch = prog[b % 8]
        r, c = midi(root), [midi(n) for n in ch]
        full = 8 <= b < 24 or b >= 28
        calm = 24 <= b < 28
        for i in range(12):
            acc = i % 3 == 0
            if b >= 2 and not calm:
                s.music.add(spicc(round(r + (24 if i % 3 == 2 else 12), 2), .13, .9 if acc else .55), s.at(b, i * third), .50 if acc else .32)
                s.dry.add(bass(round(r + 12, 2), .16, 1100 if full else 420), s.at(b, i * third), .40 if acc else .24)
        for beat, k, g in ((0, 0, .95), (2 * third, 1, .4), (1, 1, .5), (2, 0, .85), (2 + 2 * third, 0, .5), (3, 1, .65), (3 + third, 2, .4), (3 + 2 * third, 2, .5)):
            if not calm or beat in (0, 2):
                s.hit(k, b, beat, g * (.75 if full else .5))
        if full:
            s.drums.add(snare(b % 3), s.at(b, 1), .5)
            s.drums.add(snare((b + 1) % 3), s.at(b, 3), .6)
            for beat in (0, 1, 2, 2 + 2 * third, 3):
                for n in c:
                    s.music.add(chant(round(n + 12, 2), .30, 'o' if beat in (1, 3) else 'a'), s.at(b, beat), .30)
        for n in c:
            s.music.add(brass(round(n - 12, 2), round(s.bar * .95, 3), .8 if full else .5, .08), s.at(b), .26)
        if calm or b < 2:
            for n in c[1:]:
                s.music.add(choir(n + 12, s.bar, .7, 'uo', a=.8, r=1.2, vib=.01), s.at(b), .42)
        if b % 8 in (0, 4) and not calm:
            s.music.add(braam(root, 2.2), s.at(b), .5)
    for start, dbl in ((8, 0), (16, 1), (32, 1)):
        s.tune(theme, start, lambda n, d: brass(n, d, 1.5), .62)
        if dbl:
            s.tune(theme, start, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .56, 12)
            s.tune(theme, start, lambda n, d: choir(n, d, .8, 'a', a=.06, r=.4), .44, 12)
    s.dry.add(riser(4 * s.bar), s.at(24), .26)
    snare_roll(s, 27, 1)
    for b in (0, 8, 16, 28, 32):
        s.drums.add(boom(), s.at(b), .8)
        s.dry.add(crash(), s.at(b), .6)
    return s.render(-15.5, True, 2.8)


def mother_moth():
    """The fight with the great moth: a cradle song that has gone wild. A fast waltz, wings in the strings. Loops."""
    s = Score(174, 72, beats=3)
    seed(34)
    prog = [('E2', ('E3', 'B3', 'G4')), ('E2', ('E3', 'B3', 'G4')), ('C2', ('C3', 'G3', 'E4')), ('C2', ('C3', 'G3', 'E4')),
            ('A1', ('A2', 'E3', 'C4')), ('A1', ('A2', 'E3', 'C4')), ('B1', ('B2', 'F#3', 'D#4')), ('B1', ('B2', 'F#3', 'D#4'))]
    # the four notes she hums when she dies, always ending on the wrong one
    song = [('E4', 3), ('G4', 3), ('D4', 3), ('D#4', 3), ('E4', 2), ('C5', 1), ('B4', 3), ('F#4', 2), ('A4', 1), ('D#4', 3)]
    high = [('E5', 2), ('G5', 1), ('B5', 3), ('A5', 2), ('G5', 1), ('E5', 3), ('C6', 2), ('B5', 1), ('A5', 2), ('E5', 1), ('F#5', 2), ('A5', 1), ('D#5', 3)]
    for b in range(72):
        root, ch = prog[b % 8]
        r, c = midi(root), [midi(n) for n in ch]
        still = 40 <= b < 48                    # she hangs in the air, only the wings
        full, last = 16 <= b < 40 or b >= 48, b >= 56
        for i in range(6):                      # wings: quick pairs, up on the way out, down on the way in
            n = (c + [c[0] + 12, c[2], c[1]])[i]
            acc = i in (0, 3)
            s.music.add(spicc(round(n + 12, 2), .10, .9 if acc else .5), s.at(b, i * .5), (.40 if acc else .26) * (.6 if still else 1), .4 * (-1) ** i)
            if full:
                s.music.add(spicc(round(n + 24, 2), .07, .7), s.at(b, i * .5 + .25), .20, -.4 * (-1) ** i)
        if b >= 8 and not still:
            s.dry.add(bass(round(r + 12, 2), .26, 1300 if last else 700), s.at(b), .42)
            for beat in (1, 2):
                s.dry.add(bass(round(r + 12 + 7 * (beat == 2), 2), .14, 1100 if last else 600), s.at(b, beat), .26)
                for n in c[1:]:
                    s.music.add(spicc(round(n, 2), .12, .8), s.at(b, beat), .30)
        if b >= 4 and (not still or b % 2 == 0):
            s.hit(0, b, 0, .85 if full else .55)
        if full:
            s.hit(1, b, 1, .34)
            s.hit(1, b, 2, .42)
            if b % 2:
                s.hit(2, b, 2.5, .4)
            s.drums.add(snare(b % 3), s.at(b, 2 if b % 4 < 3 else 1), .34)
            for i in range(3):
                s.dry.add(hat(i == 2 and b % 4 == 3), s.at(b, i), .2, .3)
            if b % 2 == 0:
                for n in c:
                    s.music.add(brass(round(n - 12, 2), round(s.bar * 1.8, 3), 1.1 if last else .8, .05), s.at(b), .24)
        if b % 2 == 0 and (b < 16 or still or last):
            for n in c[1:]:
                s.music.add(choir(n + 12, round(s.bar * 1.9, 3), .6, 'uo', a=.4, r=.6, vib=.01, voices=3), s.at(b), .30)
    s.tune(song, 4, lambda n, d: choir(n, d, .7, 'u', a=.12, r=.5, voices=3, vib=.01, breath=.1), .55)
    s.tune(song, 16, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .62, 12)
    s.tune(song, 24, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4600), .55, 12)
    s.tune(song, 24, lambda n, d: brass(n, d, 1.2), .50)
    s.tune(high, 32, lambda n, d: strings(n, d, .9, a=.03, r=.2, cutoff=5200), .60)
    s.tune(song[:4], 41, lambda n, d: choir(n, d, .8, 'u', a=.2, r=.8, voices=2, vib=.012, breath=.12), .70)
    for start in (48, 60):
        s.tune(song, start, lambda n, d: brass(n, d, 1.5), .60)
        s.tune(song, start, lambda n, d: choir(n, d, .9, 'a', a=.05, r=.3), .42, 12)
    s.tune(high, 56, lambda n, d: strings(n, d, .9, a=.03, r=.2, cutoff=5600), .50)
    s.dry.add(riser(4 * s.bar), s.at(12), .22)
    s.dry.add(riser(5 * s.bar), s.at(43), .30)
    snare_roll(s, 46, 1.4)
    for b in (0, 16, 32, 48, 56):
        s.drums.add(boom(), s.at(b), .6)
        s.dry.add(crash(), s.at(b), .5)
    return s.render(-15.5, True, 2.0)


def deaf_ringer():
    """The fight with the Ringer: a procession that does not stop. Iron steps, chains, the cracked bell on every second bar. Loops."""
    from effects import _bigbell, _links
    s = Score(100, 36)
    seed(35)
    prog = [('G1', ('G2', 'D3', 'Bb3')), ('G1', ('G2', 'D3', 'Bb3')), ('Ab1', ('Ab2', 'Eb3', 'C4')), ('G1', ('G2', 'D3', 'Bb3')),
            ('Eb2', ('Eb2', 'Bb2', 'G3')), ('C2', ('C3', 'G3', 'Eb4')), ('Ab1', ('Ab2', 'Eb3', 'C4')), ('D2', ('D3', 'A3', 'F#4'))]
    theme = [('G3', 3), ('Ab3', 1), ('G3', 2), ('D3', 2), ('C4', 3), ('Bb3', 1), ('G3', 4),
             ('Bb3', 2), ('G3', 2), ('Eb4', 3), ('D4', 1), ('C4', 2), ('Ab3', 2), ('F#3', 3), ('A3', 1)]
    toll = _bigbell(4.6, 98, .8)
    for b in range(36):
        root, ch = prog[b % 8]
        r, c = midi(root), [midi(n) for n in ch]
        still = 20 <= b < 24                    # only the bell, the chains and somebody's breath
        full, last = 8 <= b < 20 or b >= 24, b >= 28
        if b % 2 == 0:
            s.drums.add(toll, s.at(b), .55 if still else .42)
        if not still:
            for beat, k, g in ((0, 0, 1), (1, 1, .45), (2, 0, .85), (3, 1, .5), (3.5, 0, .5)):
                s.hit(k, b, beat, g * (.8 if full else .6))
            for i in range(8):
                acc = i in (0, 3, 6)
                s.dry.add(bass(round(r + 12, 2), .2, 1200 if last else 520), s.at(b, i * .5), .40 if acc else .22)
                if b >= 4:
                    s.music.add(spicc(round(r + (25 if i == 7 else 24), 2), .14, .9 if acc else .5), s.at(b, i * .5), .46 if acc else .26)
            links = _links(.5, 6, .2)
            for beat in (1, 3):
                s.dry.add(links, s.at(b, beat), .5, .3 * (beat - 2))
        if full:
            s.drums.add(snare(b % 3), s.at(b, 1), .42)
            s.drums.add(snare((b + 1) % 3), s.at(b, 3), .52)
            for beat in (0, 1.5, 3) if last else (0, 3):
                for n in c:
                    s.music.add(chant(round(n + 12, 2), .34, 'o'), s.at(b, beat), .28)
            if last:
                for i in range(16):
                    s.music.add(spicc(round(c[i % 3] + 24, 2), .09, .8), s.at(b, i * .25), .24, .4 * (-1) ** i)
        if b % 4 == 0 and not still:
            s.music.add(braam(root, 2.4), s.at(b), .5)
        for n in c[1:]:
            s.music.add(choir(n, round(s.bar * .95, 3), .7, 'ou', a=.5, r=.8, vib=.008), s.at(b), .5 if still else .28)
    for start in (4, 12, 28):
        s.tune(theme, start, lambda n, d: brass(n, d, 1.5), .62)
        if start > 4:
            s.tune(theme, start, lambda n, d: choir(n, d, .9, 'o', a=.06, r=.4), .46)
            s.tune(theme, start, lambda n, d: strings(n, d, .9, a=.04, r=.25, cutoff=4200), .50, 12)
    s.dry.add(riser(2 * s.bar), s.at(22), .30)
    snare_roll(s, 23, 1)
    for b in (0, 8, 16, 24, 28):
        s.drums.add(boom(), s.at(b), .8)
        s.dry.add(crash(), s.at(b), .5)
    return s.render(-15.5, True, 2.8)


EPIC = {'ascension': (ascension, False), 'storm': (storm, True), 'fortress': (fortress, True), 'mother_moth': (mother_moth, True), 'deaf_ringer': (deaf_ringer, True)}
