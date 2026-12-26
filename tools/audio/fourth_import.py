"""Turns the log of the "Fourth voice" workflow into sounds/voice/fourth/1..4.ogg and prints when each phrase begins, in game ticks:
these numbers are SAID in client/fx/FrightFx.java. Run: python3 tools/audio/fourth_import.py log.txt take0 take1 take2 take3"""
import base64
import re
import subprocess
import sys
import tempfile
from pathlib import Path

import gen_audio
import voice_fx
from synth import *

OUT = gen_audio.ASSETS / 'sounds/voice/fourth'


def takes(log):
    found, key = {}, None
    for l in Path(log).read_text(encoding='utf-8').splitlines():
        l = re.sub(r'^\S+Z ', '', l).strip()
        if m := re.fullmatch(r'BEGIN line(\d) (\d) \S+', l):
            key = int(m[1]), int(m[2])
            found[key] = ''
        elif l == 'END':
            key = None
        elif key and l.startswith('DATA '):
            found[key] += l[5:]
    return {k: base64.b64decode(v) for k, v in found.items()}


def phrases(x):
    """[(start, end)] in samples: what is said between the silences, the three longest pieces kept apart."""
    e = np.sqrt(np.maximum(lp(x ** 2, 25), 0))
    on = e > np.max(e) * .06
    edges = np.flatnonzero(np.diff(np.concatenate([[0], on.astype(int), [0]])))
    parts = [list(p) for p in zip(edges[::2], edges[1::2]) if p[1] - p[0] > n_of(.04)]
    while len(parts) > 3:
        i = min(range(len(parts) - 1), key=lambda k: parts[k + 1][0] - parts[k][1])
        parts[i][1] = parts.pop(i + 1)[1]
    return parts


def main():
    all_takes = takes(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)
    for line, take in enumerate(map(int, sys.argv[2:])):
        with tempfile.NamedTemporaryFile(suffix='.ogg') as f:
            f.write(all_takes[line, take])
            f.flush()
            raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', f.name, '-ar', str(SR), '-ac', '1', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
        x = np.frombuffer(raw, '<f4').astype(float)
        # A breath between the phrases: enough for the words on the screen to be read.
        parts, out, said = phrases(x), [], []
        for a, b in parts:
            piece = declick(x[max(0, a - n_of(.05)):b + n_of(.1)], 8)
            said.append(sum(map(len, out)))
            out += [piece, np.zeros(max(n_of(.32), n_of(1.15) - len(piece)))]
        with tempfile.NamedTemporaryFile(suffix='.wav') as f:
            y = np.concatenate(out)
            subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', f.name], input=y.astype('<f4').tobytes(), check=True)
            z = voice_fx.VOICES['fourth'](f.name)
        save(str(OUT / f'{line + 1}.ogg'), finish(z, .9, 60), 5)
        print(line + 1, 'ticks', [round(s / SR * 20) for s in said], f'{len(z) / SR:.1f} s, spoken', [f'{(b - a) / SR:.2f}' for a, b in parts])
    gen_audio.sounds_json()


if __name__ == '__main__':
    main()
