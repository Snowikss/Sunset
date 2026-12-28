"""The narrator's words that are only heard in the trailer (trailer_lines.json) or in the teaser
(teaser_lines.json: LINES=teaser_lines.json in the environment); they never go into the mod.
A line is a text for the narrator or [voice, text] with a voice of tools/audio/voices.
Record (GitHub Actions, workflow "Trailer voice"): python3 tools/audio/trailer_voice.py record SHARD SHARDS
Finish: python3 tools/audio/trailer_voice.py import OUT_DIR log1.txt log2.txt ..."""
import json
import os
import sys
from pathlib import Path

LINES = json.loads((Path(__file__).parent / os.environ.get('LINES', 'trailer_lines.json')).read_text(encoding='utf-8'))

if sys.argv[1] == 'record':
    import voice_lines

    voice_lines.spoken = lambda: {k: (*(('narrator', None) if isinstance(v, str) else (v[0], None)), v if isinstance(v, str) else v[1]) for k, v in LINES.items()}
    voice_lines.DONE = Path('nowhere')
    sys.argv = sys.argv[1:]
    voice_lines.main()
else:
    import base64
    import tempfile

    from synth import env, finish, save, SR
    import voice_fx
    from voice_import import raw_lines

    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    for key, data in raw_lines(sys.argv[3:]).items():
        with tempfile.NamedTemporaryFile(suffix='.ogg') as f:
            f.write(base64.b64decode(data))
            f.flush()
            x = getattr(voice_fx, 'narrator' if isinstance(LINES[key], str) else LINES[key][0])(f.name)
        save(str(out / f'{key}.ogg'), finish(x * env(len(x) / SR, .005, .5)[:, None], .85), 2)
