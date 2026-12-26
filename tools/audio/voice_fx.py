"""Turns plain speech into the three voices of the mod.
Run: python3 tools/audio/voice_fx.py narrator|core|darkness in.ogg out.ogg"""
import subprocess
import sys

from synth import *


def load(path, semitones=0.0):
    """Mono speech at SR; a negative shift lowers the voice together with its formants, keeping the tempo."""
    k = 2 ** (semitones / 12)
    chain = f'aresample=48000,asetrate={int(48000 * k)},aresample=48000,atempo={1 / k:.5f},aresample={SR}'
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', path, '-af', chain, '-ac', '1', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, '<f4').astype(float)
    return hp(x / (np.max(np.abs(x)) + 1e-9), 70)


def level(x, amount=.6):
    """Gentle compressor: evens out the words."""
    e = np.sqrt(lp(x ** 2, 12).clip(1e-6))
    return x / (e / np.max(e) + .08) ** amount


def breathy(x, bands=26):
    """The same words said by air instead of a throat."""
    edges = np.geomspace(180, 9000, bands + 1)
    air = rng.standard_normal(len(x))
    out = np.zeros(len(x))
    for a, b in zip(edges[:-1], edges[1:]):
        e = np.sqrt(lp(bp(x, a, b) ** 2, 45).clip(0))
        out += bp(air, a, b) * e
    return out / np.max(np.abs(out))


def fit(n, *xs):
    return [np.pad(x, (0, max(0, n - len(x))))[:n] for x in xs]


def narrator(path):
    """An old storyteller close to the fire: warm, dry, a little room."""
    x = load(path)
    x = level(x + .5 * bp(x, 110, 320) - .25 * hp(x, 6500), .45)
    return reverb(x, .9, .14, 3800)


def core(path):
    """Speech glowing from inside: a low twin, resonances tuned to the Core's chord, a flicker."""
    a, b = load(path), load(path, -5.0)
    n = max(len(a), len(b)) + n_of(.6)
    a, b = fit(n, level(a), level(b))
    t = np.arange(n) / SR
    glow = sum(bp(a, f * .985, f * 1.015) * g for f, g in ((146.8, 1.6), (220, 1.8), (293.7, 1.5), (440, 1.2), (587.3, .9), (880, .6)))
    x = a * .9 + .5 * hp(a, 1800) + b * .18 + glow * .45
    x *= 1 - .16 + .16 * np.sin(2 * np.pi * 9 * t + 2 * np.sin(2 * np.pi * 1.3 * t))
    bed = lp(crackle(n / SR, 16), 5000)[:n] * .05
    d = n_of(.013)
    st = np.stack([x, np.concatenate([np.zeros(d), x[:-d]]) * .9], 1) + bed[:, None]
    return reverb(st, 2.2, .22, 4600)


def darkness(path):
    """Several mouths at once; the echo comes before the word."""
    a, b = load(path, -1.0), load(path, -8.0)
    n = max(len(a), len(b)) + n_of(.5)
    a, b = fit(n, level(a), level(b))
    w = breathy(a)
    lead = n_of(.9)
    dry = np.zeros((lead + n, 2))
    m = Mix((lead + n) / SR)
    m.add(a, .9, .55, 0)
    m.add(b, .9, .35, -.25)
    m.add(w, .9 + .045, .8, .8)
    m.add(w, .9 - .06, .7, -.8)
    dry[:] = m.buf[:len(dry)]
    back = reverb(dry[::-1], 1.6, 1.0, 3000)[::-1]       # reversed room: swells into each word
    back = back[len(back) - len(dry):]
    return reverb(dry + back * .35, 2.6, .27, 2800)


def umbra(path):
    """The Darkness with a face: one mouth, near. A lower self goes along under it, and the space behind her has no walls."""
    a, b = load(path, -1.0), load(path, -8.0)
    n = max(len(a), len(b)) + n_of(.9)
    a, b = fit(n, level(a, .7), level(b, .7))
    w = breathy(a)
    m = Mix(n / SR)
    m.add(a, 0, .8, 0)
    m.add(lp(b, 900), 0, .22, 0)
    m.add(w, .02, .22, .6)
    m.add(w, .03, .22, -.6)
    dry = m.buf[:n]
    return reverb(dry, 1.8, .13, 2400)


def mind(path):
    """The Core inside a Keeper's head: no room around the words, only their body, as if heard through a wall of bone. The words stay clear."""
    a, b = load(path), load(path, -3.0)
    lead = n_of(.7)
    n = lead + max(len(a), len(b)) + n_of(.8)
    a, b = fit(n, np.concatenate([np.zeros(lead), level(a, .7)]), np.concatenate([np.zeros(lead), level(b, .7)]))
    dull = lp(a, 1900) * .8 + .9 * bp(a, 450, 1700) + .3 * bp(a, 1700, 3400)      # dark, but every word can be told
    twin = lp(b, 700) * .35
    swell = mono(reverb((dull + twin)[::-1], .9, 1.0, 1300))[::-1][-n:]          # each word is felt a moment before it is heard
    t = np.arange(n) / SR
    pulse = 1 + .10 * np.sin(2 * np.pi * 1.1 * t)
    ring = (np.sin(2 * np.pi * 293.7 * t) + .6 * np.sin(2 * np.pi * 440.6 * t)) * points(n / SR, [(0, 0), (.6, 1), (1.6, .25), (n / SR - .8, .2), (n / SR, 0)])[:n] * .02
    d = n_of(.009)
    mid = (dull + twin) * pulse
    side = swell * .30
    left, right = mid + side + ring, mid + np.concatenate([np.zeros(d), side[:-d]]) * -.8 + ring
    return np.stack([left, right], 1)


def fourth(path):
    """Somebody living, right at one's shoulder: hardly any room, only a thin cold trail of the same words behind them."""
    x = level(load(path), .5)
    n = len(x) + n_of(.9)
    x, = fit(n, x + .25 * hp(x, 3000))
    trail = mono(reverb(breathy(x), 1.5, 1.0, 3200))[:n]
    d = n_of(.011)
    near, far = x, np.concatenate([np.zeros(d), x[:-d]])
    return np.stack([near * .8 + trail * .10, lp(far, 5200) * .95 + np.roll(trail, d) * .14], 1)


VOICES = {'fourth': fourth, 'narrator': narrator, 'core': core, 'darkness': darkness, 'umbra': umbra, 'mind': mind, 'core_folk': core}

if __name__ == '__main__':
    voice, src, dst = sys.argv[1:4]
    seed(900)
    out = VOICES[voice](src)
    save(dst, finish(out * env(len(out) / SR, .005, .5)[:, None], .85), 5)
