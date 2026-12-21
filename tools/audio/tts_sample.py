"""Speaks sample lines with Qwen3-TTS VoiceDesign (Apache-2.0) and prints them as base64 Ogg. Runs in GitHub Actions only: the model
host is not reachable from the cloud session. The voices are described in words, so nobody's real voice is copied. The effects are
added afterwards by tools/audio/voice_fx.py."""
import base64
import subprocess
import time

import numpy as np
import torch
from qwen_tts import Qwen3TTSModel

VOICES = {
    'narrator': ('Ночь прошла. Угли ещё тёплые, и это уже хорошо.',
                 'An old male storyteller by a dying fire. Low, warm, slightly hoarse voice. Unhurried, intimate, tired but kind, long natural pauses. '
                 'Native Russian speaker, cinematic game narration.'),
    'core': ('Подойди ближе. Я чувствую тепло твоих рук.',
             'An ancient being of light. Very deep, resonant male voice, calm and slow, soft at the edges, with quiet longing. '
             'Native Russian speaker, close to the microphone, cinematic voice acting.'),
    'darkness': ('Тише. Я слышу, как ты дышишь.',
                 'A seductive, menacing low female voice, almost a whisper, breathy, very close to the ear, slow, with a hidden smile. '
                 'Native Russian speaker, horror game voice acting.'),
}
TAKES = 3


def main():
    model = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign', device_map='cpu', dtype=torch.float32)
    from faster_whisper import WhisperModel
    ears = WhisperModel('small', device='cpu', compute_type='int8')
    for voice, (text, instruct) in VOICES.items():
        for take in range(TAKES):
            torch.manual_seed(100 + take)
            start = time.time()
            wavs, sr = model.generate_voice_design(text=text, language='Russian', instruct=instruct, max_new_tokens=160)
            raw = np.asarray(wavs[0], '<f4').tobytes()
            ogg = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', str(sr), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                                  '-q:a', '6', '-f', 'ogg', '-'], input=raw, capture_output=True, check=True).stdout
            path = f'/tmp/{voice}{take}.ogg'
            with open(path, 'wb') as f:
                f.write(ogg)
            heard = ' '.join(s.text for s in ears.transcribe(path, language='ru')[0])
            print('TAKE', voice, take, f'{len(raw) / 4 / sr:.1f}s in {time.time() - start:.0f}s', 'HEARD', heard, flush=True)
            data = base64.b64encode(ogg).decode()
            print('BEGIN', voice, take)
            for i in range(0, len(data), 4000):
                print('DATA', data[i:i + 4000])
            print('END', flush=True)


if __name__ == '__main__':
    main()
