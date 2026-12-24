"""Turns the logs of the "Folk voices" workflow into the sounds of the Core's neighbours: picks the take that is spoken with a real voice
(not air), lifts it to the height of a knee-high creature and keeps it dry. Run: python3 tools/audio/folk_import.py log1.txt log2.txt ..."""
import base64
import re
import subprocess
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

import gen_audio
from synth import *

OUT = gen_audio.ASSETS / 'sounds/entity/folk'
# How high each of them speaks in the end, Hz; the voice is moved there from wherever the model put it.
HEIGHT = [235, 390, 300, 350, 420, 270, 330, 440]
MOST = 7.0          # semitones; more than this and it is a cartoon mouse


def takes(logs):
    found, key = {}, None
    for log in logs:
        for l in Path(log).read_text(encoding='utf-8').splitlines():
            l = re.sub(r'^\S+Z ', '', l).strip()
            if m := re.fullmatch(r'BEGIN (\d_\w+_\d)', l):
                key = m[1]
                found[key] = ''
            elif l == 'END':
                key = None
            elif key and l.startswith('DATA '):
                found[key] += l[5:]
    return {k: base64.b64decode(v) for k, v in found.items()}


def decode(data, semitones=0.0, tempo=1.0):
    k = 2 ** (semitones / 12)
    with tempfile.NamedTemporaryFile(suffix='.ogg') as f:
        f.write(data)
        f.flush()
        chain = f'aresample=48000,asetrate={int(48000 * k)},aresample=48000,atempo={max(.5, tempo / k):.5f},aresample={SR}'
        raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', f.name, '-af', chain, '-ac', '1', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<f4').astype(float)


def pitch(x):
    """(median height in Hz, how much of the sound is a voice and not air: 0..1)"""
    n, hop = 2048, 700
    lo, hi = SR // 600, SR // 70
    y = lp(x, 1200)
    top = np.max(np.abs(y)) + 1e-9
    f, strong, loud = [], 0, 0
    for i in range(0, len(y) - 2 * n, hop):
        w = y[i:i + 2 * n]
        if np.sqrt(np.mean(w ** 2)) < top * .06:
            continue
        loud += 1
        a = np.fft.irfft(np.abs(np.fft.rfft(w * np.hanning(2 * n), 4 * n)) ** 2)[:hi + 1]
        a = a / (a[0] + 1e-12) / (1 - np.arange(hi + 1) / (2 * n))
        k = lo + int(np.argmax(a[lo:hi]))
        if a[k] > .6:
            strong += 1
            f.append(SR / k)
    return (float(np.median(f)) if f else 0.0), strong / max(1, loud)


def trim(x):
    e = np.abs(x)
    on = np.nonzero(lp(e, 30) > np.max(e) * .02)[0]
    return x[max(0, on[0] - n_of(.01)):on[-1] + n_of(.06)] if len(on) else x


def main():
    clips = defaultdict(list)
    for key, data in takes(sys.argv[1:]).items():
        kind, name, take = key.split('_')
        if name != 'sample':
            clips[int(kind), name].append((int(take), data))
    OUT.mkdir(parents=True, exist_ok=True)
    heights = defaultdict(list)
    chosen = {}
    for (kind, name), group in sorted(clips.items()):
        best = None
        for take, data in sorted(group):
            x = trim(decode(data))
            f, voice = pitch(x)
            d = len(x) / SR
            score = voice - .5 * max(0, d - 2.6) - 1.5 * max(0, .45 - d) - (0 if f else 1)
            if best is None or score > best[0]:
                best = (score, take, data, f, voice, d)
        chosen[kind, name] = best
        if best[3]:
            heights[kind].append(best[3])
    for (kind, name), (score, take, data, f, voice, d) in chosen.items():
        # The whole character is moved by the same amount, so that its own ups and downs stay.
        up = float(np.clip(12 * np.log2(HEIGHT[kind] / np.median(heights[kind])), -2, MOST))
        x = trim(decode(data, up, 1.08))
        x = x + .35 * bp(x, 250, 900) - .3 * hp(x, 7500)                # chest and warmth, less hiss
        e = np.sqrt(lp(x ** 2, 14).clip(1e-7))
        x = x / (e / np.max(e) + .12) ** .45
        x = lp(hp(x, 140), 9500)
        x = np.concatenate([declick(x, 6), np.zeros(n_of(.12))])
        x = x + mono(reverb(x, .28, 1.0, 3500, .004))[:len(x)] * .05     # a hint of the ground close by, no room
        event, i = re.fullmatch(r'([a-z]+)(\d)', name).groups()
        save(str(OUT / f'{event}{kind}_{i}.ogg'), finish(x, .8, 120), 4)
        print(kind, name, f'take {take} voice {voice:.2f} {f:.0f} Hz {up:+.1f} st, {d:.1f} s, score {score:.2f}')
    gen_audio.sounds_json()


if __name__ == '__main__':
    main()
