"""Small software synthesizer used by gen_audio.py. Everything is computed from oscillators and noise:
no samples, no third-party recordings."""
import os
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve

SR = 44100
rng = np.random.default_rng(1337)


def seed(n):
    """Restarts the shared generator in place, so every file renders the same on every run."""
    rng.bit_generator.state = np.random.default_rng(n).bit_generator.state


def n_of(dur):
    return int(round(dur * SR))


def tl(dur):
    return np.arange(n_of(dur)) / SR


NOTES = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}


def hz(note):
    """'A4', 'Bb3', 'F#5' or a MIDI number -> frequency."""
    if not isinstance(note, str):
        return 440.0 * 2 ** ((note - 69) / 12)
    k = NOTES[note[0]]
    rest = note[1:]
    if rest[0] == '#':
        k, rest = k + 1, rest[1:]
    elif rest[0] == 'b':
        k, rest = k - 1, rest[1:]
    return 440.0 * 2 ** ((k + 12 * (int(rest) + 1) - 69) / 12)


# ---------------------------------------------------------------- filters and envelopes

def lp(x, f, order=2):
    return sosfilt(butter(order, min(f, SR * 0.45), 'low', fs=SR, output='sos'), x, axis=0)


def hp(x, f, order=2):
    return sosfilt(butter(order, f, 'high', fs=SR, output='sos'), x, axis=0)


def bp(x, lo, hi, order=2):
    return sosfilt(butter(order, [lo, min(hi, SR * 0.45)], 'band', fs=SR, output='sos'), x, axis=0)


def noise(dur):
    return rng.standard_normal(n_of(dur))


def env(dur, a, r, curve=1.0):
    """Attack and release (seconds), flat in between."""
    n = n_of(dur)
    e = np.ones(n)
    na, nr = min(n, max(1, n_of(a))), min(n, max(1, n_of(r)))
    e[:na] *= np.linspace(0, 1, na) ** curve
    e[n - nr:] *= np.linspace(1, 0, nr) ** curve
    return e


def points(dur, pts):
    """Piecewise linear curve through (time, value) points."""
    return np.interp(tl(dur), [p[0] for p in pts], [p[1] for p in pts])


def wander(dur, rate, depth):
    """Slow smooth random curve around 0."""
    k = max(4, int(dur * rate) + 3)
    return np.interp(np.linspace(0, k - 1, n_of(dur)), np.arange(k), rng.uniform(-depth, depth, k))


def declick(x, ms=4):
    n = min(len(x) // 2, int(SR * ms / 1000))
    r = np.linspace(0, 1, n)
    x = x.copy()
    if x.ndim == 2:
        r = r[:, None]
    x[:n] *= r
    x[-n:] *= r[::-1]
    return x


# ---------------------------------------------------------------- space

_ir = {}


def reverb(x, size=2.0, wet=0.3, bright=5000, pre=0.015):
    """Convolution with decaying filtered noise. Returns stereo with the tail added."""
    if x.ndim == 1:
        x = np.stack([x, x], 1)
    key = (size, bright, pre)
    if key not in _ir:
        r = np.random.default_rng(int(size * 1000 + bright))
        t = tl(size)
        out = []
        for _ in range(2):
            nz = r.standard_normal(len(t))
            body = lp(nz, bright) * np.exp(-t * 6.0 / size)
            air = hp(nz, bright * 0.6) * np.exp(-t * 16.0 / size) * 0.35
            h = np.concatenate([np.zeros(n_of(pre)), hp(body + air, 120)])
            out.append(h / np.sqrt(np.sum(h ** 2)))
        _ir[key] = np.stack(out, 1)
    ir = _ir[key]
    dry = np.concatenate([x, np.zeros((len(ir) - 1, 2))])
    w = np.stack([fftconvolve(x[:, c], ir[:, c]) for c in (0, 1)], 1)
    return dry * (1 - wet * 0.4) + w * wet


def pan(x, p):
    """p from -1 (left) to 1 (right), equal power."""
    a = (p + 1) * np.pi / 4
    return np.stack([x * np.cos(a), x * np.sin(a)], 1)


def mono(x):
    return x.mean(1) if x.ndim == 2 else x


class Mix:
    def __init__(self, dur):
        self.buf = np.zeros((n_of(dur), 2))

    def add(self, x, at=0.0, gain=1.0, p=0.0):
        if x.ndim == 1:
            x = pan(x, p) * 1.2
        i = n_of(at)
        if i >= len(self.buf):
            return self
        m = min(len(x), len(self.buf) - i)
        self.buf[i:i + m] += x[:m] * gain
        return self


def fold_loop(x, dur):
    """Makes a seamless loop: everything ringing past `dur` is added back to the beginning."""
    n = n_of(dur)
    out = x[:n].copy()
    rest = x[n:]
    while len(rest):
        m = min(n, len(rest))
        out[:m] += rest[:m]
        rest = rest[m:]
    return out


def crossfade_loop(x, fade):
    """Seamless loop for textures: the end melts into the beginning."""
    k = n_of(fade)
    a = np.linspace(0, np.pi / 2, k)
    up, dn = np.sin(a), np.cos(a)
    if x.ndim == 2:
        up, dn = up[:, None], dn[:, None]
    out = x[:-k].copy()
    out[:k] = x[:k] * up + x[-k:] * dn
    return out


# ---------------------------------------------------------------- instruments

def sine(f, dur, phase=0.0):
    if np.isscalar(f):
        return np.sin(2 * np.pi * f * tl(dur) + phase)
    return np.sin(2 * np.pi * np.cumsum(f) / SR + phase)


def piano(note, dur, vel=0.7, soft=1.0):
    """Felt piano: slightly inharmonic partials, high ones die first, and a soft hammer."""
    f = hz(note)
    ring = min(9.0, dur + 1.4)
    t = tl(ring)
    x = np.zeros(len(t))
    base = 0.45 + 1.1 * (f / 440.0) ** 0.7
    for k in range(1, 15):
        fk = f * k * np.sqrt(1 + 0.0004 * k * k)
        if fk > 9000:
            break
        amp = (1.0 / k ** (1.25 + 0.7 * soft * (1 - vel * 0.6))) * (0.65 if k % 7 == 0 else 1)
        for d in (-0.35, 0.3):
            x += 0.5 * amp * np.sin(2 * np.pi * (fk + d * (1 + f / 900)) * t + k * 0.7) * np.exp(-t * base * (0.55 + 0.32 * k))
    ham = lp(rng.standard_normal(len(t)), 1300) * np.exp(-t * 85) * 0.10 * vel
    x = (x + ham) * np.minimum(1, t / 0.006)
    rel = np.where(t < dur, 1.0, np.exp(-(t - dur) * 5))
    return declick(x * rel * vel * 0.5, 3)


def bell(note, dur=4.0, vel=0.5, ratio=3.5, bright=1.0):
    """Glassy FM bell."""
    f = hz(note)
    t = tl(dur)
    mod = np.sin(2 * np.pi * f * ratio * t) * 1.6 * bright * np.exp(-t * 5)
    x = np.sin(2 * np.pi * f * t + mod) * np.exp(-t * 3.2 / dur * 1.6)
    x += 0.3 * np.sin(2 * np.pi * f * 2.01 * t) * np.exp(-t * 4)
    x += 0.12 * np.sin(2 * np.pi * f * 5.43 * t) * np.exp(-t * 9)
    return declick(x * vel * 0.5 * np.minimum(1, t / 0.003), 5)


def pad(note, dur, vel=0.4, cutoff=1400, a=1.5, r=2.0, voices=5, spread=0.006):
    """Wide warm pad: detuned additive saws with a slow filter drift."""
    f = hz(note)
    total = dur + r
    t = tl(total)
    out = np.zeros((len(t), 2))
    for v in range(voices):
        det = 1 + spread * (v - (voices - 1) / 2) / max(1, (voices - 1) / 2)
        ph = 2 * np.pi * f * det * t + rng.uniform(0, 6.28) + 0.25 * np.sin(2 * np.pi * (0.13 + 0.05 * v) * t)
        x = np.zeros(len(t))
        for k in range(1, 24):
            if f * k > min(cutoff * 3.5, 12000):
                break
            x += np.sin(k * ph) / k / (1 + (f * k / cutoff) ** 2)
        out += pan(x, (v / max(1, voices - 1) * 2 - 1) * 0.8)
    e = env(total, a, r, 1.4) * (1 + 0.12 * np.sin(2 * np.pi * 0.11 * t + rng.uniform(0, 6)))
    return out * e[:, None] * vel / voices * 1.5


FORMANTS = {'a': (800, 1150, 2900), 'o': (450, 800, 2830), 'u': (325, 700, 2700), 'e': (400, 1700, 2600), 'i': (300, 2100, 3000), 'm': (260, 900, 2200)}


def formant_gain(fk, vowel, width=1.0):
    g = 0
    for i, F in enumerate(FORMANTS[vowel]):
        bw = (90 + 55 * i) * width
        g = g + (1.0, 0.55, 0.28)[i] / (1 + ((fk - F) / bw) ** 2)
    return g


def choir(note, dur, vel=0.4, vowels='ao', a=1.2, r=1.6, voices=5, vib=0.006, breath=0.03):
    """Synthetic voices: a glottal spectrum shaped by formants that morph between two vowels."""
    f = hz(note)
    total = dur + r
    t = tl(total)
    morph = 0.5 - 0.5 * np.cos(np.pi * np.clip(t / total, 0, 1))
    out = np.zeros((len(t), 2))
    for v in range(voices):
        det = 1 + rng.uniform(-0.005, 0.005)
        rate = rng.uniform(4.4, 5.6)
        fcur = f * det * (1 + vib * np.sin(2 * np.pi * rate * t + rng.uniform(0, 6)) * np.minimum(1, t / 0.8) + wander(total, 3, 0.002))
        ph = 2 * np.pi * np.cumsum(fcur) / SR
        x = np.zeros(len(t))
        for k in range(1, 40):
            fk = f * k
            if fk > 5200:
                break
            g0, g1 = formant_gain(fk, vowels[0], 1.4), formant_gain(fk, vowels[-1], 1.4)
            x += np.sin(k * ph + k * k * 0.3) * (g0 * (1 - morph) + g1 * morph) / k ** 0.55
        out += pan(x, (v / max(1, voices - 1) * 2 - 1) * 0.7)
    air = bp(rng.standard_normal(len(t)), 900, 4200) * breath
    out += np.stack([air, np.roll(air, 700)], 1)
    return out * (env(total, a, r, 1.3))[:, None] * vel / voices * 1.6


def strings(note, dur, vel=0.4, a=0.08, r=0.35, cutoff=2600, trem=0.0):
    """Bowed ensemble with vibrato. trem > 0 adds tremolo."""
    f = hz(note)
    total = dur + r
    t = tl(total)
    out = np.zeros((len(t), 2))
    for v in range(4):
        vibr = 1 + 0.004 * np.sin(2 * np.pi * (5 + v * 0.23) * t + v) * np.minimum(1, t / 0.5)
        ph = 2 * np.pi * np.cumsum(f * (1 + (v - 1.5) * 0.0025) * vibr) / SR
        x = np.zeros(len(t))
        for k in range(1, 26):
            if f * k > 9000:
                break
            body = 1 + 0.6 * np.exp(-((f * k - 480) / 200) ** 2) + 0.5 * np.exp(-((f * k - 1250) / 420) ** 2)
            x += np.sin(k * ph) / k * body / (1 + (f * k / cutoff) ** 2)
        out += pan(x, (v / 1.5 - 1) * 0.6)
    e = env(total, a, r, 1.2)
    if trem:
        e = e * (1 - 0.45 + 0.45 * np.sin(2 * np.pi * trem * t))
    return out * e[:, None] * vel / 4 * 1.3


def pluck(note, dur=0.6, vel=0.5, bright=1800):
    f = hz(note)
    t = tl(dur)
    x = np.zeros(len(t))
    for k in range(1, 18):
        if f * k > 8000:
            break
        x += np.sin(2 * np.pi * f * k * t) / k * np.exp(-t * (4 + k * 1.6)) / (1 + (f * k / bright) ** 2)
    return declick(x * vel * np.minimum(1, t / 0.002), 3)


def drum(f0=90, f1=38, dur=1.1, vel=0.8, snap=0.25):
    """Deep skin drum."""
    t = tl(dur)
    f = f1 + (f0 - f1) * np.exp(-t * 22)
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 4.6 / dur)
    x += 0.35 * np.sin(2 * np.pi * np.cumsum(f * 1.59) / SR) * np.exp(-t * 12)
    x += lp(rng.standard_normal(len(t)), 2400) * np.exp(-t * 45) * snap
    tail = np.minimum(1, (dur - t) / (dur * .35))
    return declick(np.tanh(x * 1.4) * tail * vel, 2)


def tick(vel=0.3, f=3500):
    t = tl(0.09)
    return bp(rng.standard_normal(len(t)), f * 0.6, f * 1.6) * np.exp(-t * 70) * vel


def rumble(dur, lo=25, hi=110):
    x = bp(noise(dur), lo, hi)
    return x / (np.std(x) + 1e-9) * 0.25


def crackle(dur, density=14, lo=900, hi=6500, decay=600):
    """Fire: random small pops of different size."""
    n = n_of(dur)
    imp = np.zeros(n)
    k = rng.poisson(density * dur)
    imp[rng.integers(0, n, k)] = rng.exponential(0.35, k) * rng.choice([-1, 1], k)
    t = np.arange(int(SR * 0.03)) / SR
    grain = np.exp(-t * decay) * rng.standard_normal(len(t))
    x = bp(fftconvolve(imp, grain)[:n], lo, hi)
    return np.tanh(x * 2.2) * .6   # tame the biggest pops so the small ones are heard


def varfilter_noise(dur, centers, q=5.0, block=512):
    """Noise through a resonance moving along `centers` (array, Hz)."""
    n = n_of(dur)
    src = rng.standard_normal(n)
    out = np.zeros(n)
    y1 = y2 = 0.0
    # State variable filter, per sample; used only for short sounds.
    low = band = 0.0
    fc = 2 * np.sin(np.pi * np.clip(centers, 20, 9000) / SR)
    damp = 1.0 / q
    for i in range(n):
        low += fc[i] * band
        high = src[i] - low - damp * band
        band += fc[i] * high
        out[i] = band
    return out


def whisper(syll, rate=6.0, pitch=1.0, breath=1.0):
    """Unvoiced speech that never becomes words: noise through the formants of random syllables."""
    parts = []
    vowels = 'aoueim'
    for i in range(syll):
        d = rng.uniform(0.7, 1.4) / rate
        if rng.random() < 0.55:   # a hissing or clicking consonant
            c = rng.uniform(0.03, 0.09)
            lo = rng.choice([2200, 3600, 5000])
            parts.append(bp(noise(c), lo, lo * 1.8) * env(c, 0.01, 0.03) * rng.uniform(0.35, 0.8))
        v0, v1 = rng.choice(list(vowels), 2)
        src = noise(d)
        m = np.linspace(0, 1, len(src))
        x = np.zeros(len(src))
        for v, w in ((v0, 1 - m), (v1, m)):
            for j, F in enumerate(FORMANTS[v]):
                F = F * pitch
                x += bp(src, F * 0.9, F * 1.12) * w * (1.0, 0.9, 0.7)[j]
        parts.append(x * env(d, 0.03, d * 0.5) * rng.uniform(0.6, 1.0) * breath)
        if rng.random() < 0.18:
            parts.append(np.zeros(n_of(rng.uniform(0.05, 0.16))))
    x = np.concatenate(parts)
    return x / (np.max(np.abs(x)) + 1e-9)


def voiced(fcurve, vowels, dur, rough=0.0, breath=0.05):
    """One voice following a pitch curve (Hz array) and morphing through vowels."""
    t = tl(dur)
    if rough:
        fcurve = fcurve * (1 + lp(noise(dur), 40) * rough * 6)
    ph = 2 * np.pi * np.cumsum(fcurve) / SR
    pos = np.linspace(0, len(vowels) - 1.001, len(t))
    idx = pos.astype(int)
    fr = pos - idx
    x = np.zeros(len(t))
    fm = float(np.mean(fcurve))
    for k in range(1, 45):
        if fm * k > 7000:
            break
        fk = fcurve * k
        g = np.zeros(len(t))
        for s, v in enumerate(vowels):
            w = np.where(idx == s, 1 - fr, 0) + np.where(idx + 1 == s, fr, 0)
            if w.any():
                g += w * formant_gain(fk, v, 1.3)
        x += np.sin(k * ph + k * 0.5) * g / k ** 0.5
    x += bp(noise(dur), 700, 5000) * breath
    return x


# ---------------------------------------------------------------- output

def finish(x, peak=0.85, low_cut=28):
    x = hp(x, low_cut)
    m = np.max(np.abs(x))
    return x / (m + 1e-9) * peak


def master(x, rms_db=-19.0, ceiling=0.88):
    """Music: even loudness, then a soft limiter."""
    x = hp(x, 28)
    r = np.sqrt(np.mean(x ** 2))
    x = x * (10 ** (rms_db / 20) / r)
    over = np.abs(x) > ceiling * 0.75
    k = ceiling * 0.75
    y = x.copy()
    y[over] = np.sign(x[over]) * (k + (ceiling - k) * np.tanh((np.abs(x[over]) - k) / (ceiling - k)))
    return y


def save(path, x, quality=4):
    """Writes Ogg Vorbis through ffmpeg (the only format Minecraft reads)."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    ch = 1 if x.ndim == 1 else 2
    raw = np.clip(x, -1, 1).astype('<f4').tobytes()
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', str(ch), '-i', '-',
                    '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', str(quality), path], input=raw, check=True)
