"""Records the spoken lines that have no recording yet (GitHub Actions only: the model host is not reachable from the cloud session).
Run: python3 tools/audio/voice_lines.py SHARD SHARDS. Prints raw Ogg as base64; tools/audio/voice_import.py turns the log into files.
Every voice is an invented one: tools/audio/voices/*.ogg were made from a description by tools/audio/tts_sample.py, and the model
keeps speaking in the same voice."""
import base64
import difflib
import re
import subprocess
import sys
import time

import librosa
import numpy as np
import torch
from faster_whisper import WhisperModel
from qwen_tts import Qwen3TTSModel

from lines import ROOT, spoken

REFERENCE = {'narrator': 'Ночь прошла. Угли ещё тёплые, и это уже хорошо.', 'core': 'Подойди ближе. Я чувствую тепло твоих рук.',
             'darkness': 'Тише. Я слышу, как ты дышишь.'}
SAME = {'umbra': 'darkness', 'mind': 'core', 'core_folk': 'core'}          # spoken by the same throat, only the effects differ
DONE = ROOT / 'mod/src/main/resources/assets/fadedworld/sounds/voice/line'


def plain(text):
    return re.sub(r'[^а-я ]', '', text.lower().replace('ё', 'е')).strip()


def main():
    shard, shards = int(sys.argv[1]), int(sys.argv[2])
    todo = sorted(k for k in spoken() if not (DONE / f'{k}.ogg').exists())[shard::shards]
    if not todo:
        return
    model = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-Base', device_map='cpu', dtype=torch.float32)
    ears = WhisperModel('small', device='cpu', compute_type='int8')
    prompts = {}
    for k in todo:
        voice, _, text = spoken()[k]
        voice = SAME.get(voice, voice)
        if voice not in prompts:
            y, sr = librosa.load(str(ROOT / f'tools/audio/voices/{voice}.ogg'), sr=24000, mono=True)
            prompts[voice] = model.create_voice_clone_prompt(ref_audio=(y, sr), ref_text=REFERENCE[voice])
        best = None
        for take in range(4):
            torch.manual_seed(500 + take)
            start = time.time()
            wavs, sr = model.generate_voice_clone(text=text, language='Russian', voice_clone_prompt=prompts[voice], max_new_tokens=60 + len(text) * 3)
            y = np.asarray(wavs[0], '<f4')
            y, _ = librosa.effects.trim(y, top_db=42)
            heard = ' '.join(s.text for s in ears.transcribe(librosa.resample(y, orig_sr=sr, target_sr=16000), language='ru')[0])
            match = difflib.SequenceMatcher(None, plain(text), plain(heard)).ratio()
            speed = len(text) / (len(y) / sr)
            score = match - .4 * max(0, 7 - speed) / 7 - .4 * max(0, speed - 19) / 19
            print('TAKE', k, voice, take, f'match {match:.2f} {len(y) / sr:.1f}s speed {speed:.0f} in {time.time() - start:.0f}s', flush=True)
            if best is None or score > best[0]:
                best = (score, y)
            if score > .93:
                break
        ogg = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', str(sr), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                              '-q:a', '6', '-f', 'ogg', '-'], input=best[1].astype('<f4').tobytes(), capture_output=True, check=True).stdout
        data = base64.b64encode(ogg).decode()
        print('BEGIN', k, f'{best[0]:.2f}')
        for i in range(0, len(data), 4000):
            print('DATA', data[i:i + 4000])
        print('END', flush=True)


if __name__ == '__main__':
    main()
