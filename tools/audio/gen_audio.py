"""Builds every sound and music file of the mod plus sounds.json.
Run: python3 tools/audio/gen_audio.py [name ...]   (needs numpy, scipy and ffmpeg with libvorbis)
With names, only the matching events or tracks are rendered again; sounds.json is always rewritten."""
import json
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import synth
from effects import EFFECTS
from act1 import ACT1, ACT1_MUSIC
from epic import EPIC
from music import TRACKS as CALM

TRACKS = {**CALM, **EPIC, **ACT1_MUSIC}
EFFECTS = {**EFFECTS, **ACT1}
ASSETS = Path(__file__).resolve().parents[2] / 'mod/src/main/resources/assets/fadedworld'


def file_of(event, i, n):
    return event.replace('.', '/') + (str(i + 1) if n > 1 else '')


def render(job):
    kind, name, i = job
    if kind == 'music':
        x, quality, path = TRACKS[name][0](), 3, f'music/{name}'
    else:
        synth.seed(zlib.crc32(f'{name}{i}'.encode()))
        _, _, fns, opt = EFFECTS[name]
        x, quality, path = fns[i](), opt.get('quality', 4), file_of(name, i, len(fns))
    synth.save(str(ASSETS / 'sounds' / f'{path}.ogg'), x, quality)
    return f'{path}: {len(x) / synth.SR:.1f} s'


def sounds_json():
    out = {}
    for event, (category, sub, fns, opt) in EFFECTS.items():
        entries = []
        for i in range(len(fns)):
            e = {'name': f'fadedworld:{file_of(event, i, len(fns))}'}
            if opt.get('stream'):
                e['stream'] = True
            if 'range' in opt:
                e['attenuation_distance'] = opt['range']
            entries.append(e)
        out[event] = {'category': category, **({'subtitle': f'subtitles.fadedworld.{sub}'} if sub else {}), 'sounds': entries}
    for name in TRACKS:
        out[f'music.{name}'] = {'category': 'music', 'sounds': [{'name': f'fadedworld:music/{name}', 'stream': True}]}
    for f in sorted((ASSETS / 'sounds/voice/line').glob('*.ogg')):     # recorded lines, see voice_import.py
        out[f'voice.line.{f.stem}'] = {'category': 'voice', 'sounds': [{'name': f'fadedworld:voice/line/{f.stem}', 'stream': True}]}
    for f in sorted((ASSETS / 'sounds/voice/fourth').glob('*.ogg')):     # the warnings in the mines, see fourth_import.py
        out[f'voice.fourth{f.stem}'] = {'category': 'voice', 'sounds': [{'name': f'fadedworld:voice/fourth/{f.stem}'}]}
    for f in sorted((ASSETS / 'sounds/entity/folk').glob('*_*.ogg')):   # the Core's neighbours, see folk_import.py: talk0_1 = first take of kind 0
        event = f.stem.split('_')[0]
        out.setdefault(f'entity.folk.{event}', {'category': 'neutral', 'subtitle': 'subtitles.fadedworld.folk' + {'t': '', 'h': '_happy', 'u': '_upset'}[event[0]],
                                                'sounds': []})['sounds'].append({'name': f'fadedworld:entity/folk/{f.stem}', 'attenuation_distance': 14})
    (ASSETS / 'sounds.json').write_text(json.dumps(out, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


if __name__ == '__main__':
    want = sys.argv[1:]
    jobs = [('music', n, 0) for n in TRACKS] + [('sfx', n, i) for n, v in EFFECTS.items() for i in range(len(v[2]))]
    if want:
        jobs = [j for j in jobs if any(w in j[1] for w in want)]
    with ProcessPoolExecutor() as pool:
        for line in pool.map(render, jobs):
            print(line)
    sounds_json()
