"""Puts the takes of tools/scare_film.sh together with their sounds.
Run: python3 tools/scare_cut.py unpack log.txt dir   then   python3 tools/scare_cut.py cut dir out.mp4 [phone.mp4]
The game wrote down which file sounded at which frame, how loud and from where; here it is mixed the way OpenAL does it."""
import base64
import json
import re
import subprocess
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
SOUNDS = ROOT / 'mod/src/main/resources/assets/fadedworld'
sys.path.insert(0, str(ROOT / 'tools/audio'))
from synth import SR, lp  # noqa: E402

FPS = 30
TITLES = {'early': 'Обернулся сразу', 'late': 'Тянул до последнего', 'never': 'Не обернулся'}
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'


def unpack(log, out):
    out.mkdir(parents=True, exist_ok=True)
    name, data, notes = None, [], []
    for l in open(log, encoding='utf-8'):
        l = re.sub(r'^\S+Z ', '', l.rstrip('\n'))
        if m := re.fullmatch(r'BEGIN (\S+)', l):
            name, data = m[1], []
        elif name and l == f'END {name}':
            (out / name).write_bytes(base64.b64decode(''.join(data)))
            name = None
        elif name:
            data.append(l)
        elif l.startswith(('SOUND ', 'Take ')):
            notes.append(l)
    (out / 'notes.txt').write_text('\n'.join(notes), encoding='utf-8')


def read(path, rate=1.0):
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', str(path), '-ar', str(SR), '-ac', '2', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, '<f4').reshape(-1, 2).astype(float)
    if abs(rate - 1) < 1e-3:
        return x
    at = np.arange(0, len(x) - 1, rate)
    return np.stack([np.interp(at, np.arange(len(x)), x[:, c]) for c in (0, 1)], 1)


def mix(folder, take, frames):
    out = np.zeros((int(frames / FPS * SR) + SR * 4, 2))
    note = re.compile(r'SOUND (\S+) (\d+) (\S+) (\S+) vol (\S+) pitch (\S+) far (\S+) range (\d+) side (\S+) ahead (\S+) loop (\w+)')
    for l in (folder / 'notes.txt').read_text(encoding='utf-8').splitlines():
        m = note.match(l)
        if not m or m[1] != take or m[11] == 'true':
            continue
        frame, event, file = int(m[2]), m[3], m[4]
        if event.startswith('minecraft:music') or ':music.' in event:
            continue
        vol, pitch, far, reach, side, ahead = map(float, (m[5], m[6], m[7], m[8], m[9], m[10]))
        ours = SOUNDS / file.split(':', 1)[1]
        path = ours if ours.exists() else folder / file.replace(':', '_').replace('/', '_')
        if not path.exists():
            print('no file', file)
            continue
        x = read(path, min(2, max(.5, pitch)))
        if far > .01:                       # a point in the world: mono, weaker with distance, from its side
            gain = min(1, vol) * max(0, 1 - far / (reach * max(1, vol)))
            pan = side / max(far, 1e-6)
            x = x.mean(1)
            if ahead < 0:                   # behind the head it is duller
                x = lp(x, 6500)
            x = np.stack([x * np.sqrt((1 - pan * .8) / 2), x * np.sqrt((1 + pan * .8) / 2)], 1) * 1.3
        else:
            gain = min(1, vol)
        i = int(frame / FPS * SR)
        x = x[:len(out) - i] * gain
        out[i:i + len(x)] += x
        print(f'{take} {frame / FPS:6.2f}s {event} gain {gain:.2f}')
    return out[:int(frames / FPS * SR)]


def cut(folder, target, phone=None):
    plan = json.loads((folder / 'cut.json').read_text())     # [[take, first second, last second], ...]
    sound, inputs, chain = [], [], []
    for i, (take, a, b) in enumerate(plan):
        x = mix(folder, take, int(b * FPS) + 1)[int(a * SR):int(b * SR)]
        x = np.concatenate([x, np.zeros((int((b - a) * SR) - len(x), 2))]) if len(x) < int((b - a) * SR) else x
        n = SR // 4
        x[:n] *= np.linspace(0, 1, n)[:, None]
        x[-n:] *= np.linspace(1, 0, n)[:, None]
        sound.append(x)
        inputs += ['-ss', str(a), '-t', str(b - a), '-i', str(folder / f'{take}.mkv')]
        chain.append(f"[{i}:v]drawtext=fontfile={FONT}:text='{TITLES[take]}':fontsize=44:fontcolor=white@0.9:borderw=2:bordercolor=black@0.6:x=60:y=56:"
                     f"enable='lt(t,2.6)',fade=t=in:d=0.25,fade=t=out:st={b - a - .25}:d=0.25,setpts=PTS-STARTPTS[v{i}]")
    x = np.concatenate(sound)
    x = np.tanh(x / max(1e-6, np.percentile(np.abs(x), 99.95)) * .8)
    wav = folder / 'mix.f32'
    wav.write_bytes(x.astype('<f4').tobytes())
    chain.append(''.join(f'[v{i}]' for i in range(len(plan))) + f'concat=n={len(plan)}:v=1[v]')
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', *inputs, '-f', 'f32le', '-ar', str(SR), '-ac', '2', '-i', str(wav), '-filter_complex', ';'.join(chain),
                    '-map', '[v]', '-map', f'{len(plan)}:a', '-c:v', 'libx264', '-preset', 'slow', '-crf', '19', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k',
                    '-movflags', '+faststart', target], check=True)
    if phone:
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', target, '-vf', 'scale=1280:-2', '-c:v', 'libx264', '-preset', 'slow', '-crf', '23', '-maxrate', '2M',
                        '-bufsize', '4M', '-pix_fmt', 'yuv420p', '-c:a', 'copy', '-movflags', '+faststart', phone], check=True)


if __name__ == '__main__':
    if sys.argv[1] == 'unpack':
        unpack(sys.argv[2], Path(sys.argv[3]))
    else:
        cut(Path(sys.argv[2]), *sys.argv[3:])
