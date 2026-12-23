"""Turns the logs of the "Voice lines" workflow into finished recordings: adds the effects of each voice, writes the files, the index
the server reads and sounds.json. Run: python3 tools/audio/voice_import.py log1.txt log2.txt ...   (no logs: only the index)"""
import base64
import json
import re
import subprocess
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

import gen_audio
from lines import ROOT, spoken
from synth import env, finish, save, seed, SR
from voice_fx import VOICES

OUT = ROOT / 'mod/src/main/resources/assets/fadedworld/sounds/voice/line'
INDEX = ROOT / 'mod/src/main/resources/fadedworld_voice_index.json'


def raw_lines(logs):
    found = {}
    for log in logs:
        key = None
        for l in Path(log).read_text(encoding='utf-8').splitlines():
            l = re.sub(r'^\S+Z ', '', l).strip()
            if m := re.fullmatch(r'BEGIN (\w+) \S+', l):
                key = m[1]
                found[key] = ''
            elif l == 'END':
                key = None
            elif key and l.startswith('DATA '):
                found[key] += l[5:]
    return found


def render(job):
    key, voice, data = job
    seed(int(key[:6], 16))
    with tempfile.NamedTemporaryFile(suffix='.ogg') as f:
        f.write(base64.b64decode(data))
        f.flush()
        x = VOICES[voice](f.name)
    save(str(OUT / f'{key}.ogg'), finish(x * env(len(x) / SR, .005, .5)[:, None], .85), 2)


def length(path):
    """Seconds until the last word has died away; the long tail of the room is not counted."""
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', str(path), '-ac', '1', '-ar', '8000', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    x = np.abs(np.frombuffer(raw, '<f4'))
    loud = np.nonzero(x > x.max() * .04)[0]
    return loud[-1] / 8000


def main():
    texts = spoken()
    OUT.mkdir(parents=True, exist_ok=True)
    jobs = [(k, texts[k][0], d) for k, d in raw_lines(sys.argv[1:]).items() if k in texts]
    with ProcessPoolExecutor() as pool:
        list(pool.map(render, jobs))
    for f in OUT.glob('*.ogg'):
        if f.stem not in texts:
            f.unlink()               # the line was rewritten or removed
    index = [{'id': k, 'voice': v, 'text': t, 'ticks': round(length(OUT / f'{k}.ogg') * 20)}
             for k, (v, t, _) in sorted(texts.items()) if (OUT / f'{k}.ogg').exists()]
    INDEX.write_text(json.dumps(index, ensure_ascii=False, indent=1) + '\n', encoding='utf-8')
    gen_audio.sounds_json()
    print(len(jobs), 'new,', len(index), 'of', len(texts), 'lines recorded')


if __name__ == '__main__':
    main()
