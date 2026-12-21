"""Speaks a sample line per voice with Silero TTS and prints the raw audio as base64 Ogg (GitHub Actions only: the model host is
not reachable from the cloud session). The voice effects are added by tools/audio/voice_fx.py."""
import base64
import subprocess
import sys

import torch

LINES = {
    'narrator': [('eugene', 'Ночь прошла. Угли ещё тёплые, и это уже хорошо.'), ('aidar', 'Ночь прошла. Угли ещё тёплые, и это уже хорошо.')],
    'core': [('xenia', 'Подойди ближе. Я чувствую тепло твоих рук.'), ('aidar', 'Подойди ближе. Я чувствую тепло твоих рук.')],
    'darkness': [('baya', 'Тише. Я слышу, как ты дышишь.'), ('kseniya', 'Тише. Я слышу, как ты дышишь.')],
}


def main():
    model = None
    for name in ('v5_ru', 'v4_ru'):
        try:
            model, _ = torch.hub.load('snakers4/silero-models', 'silero_tts', language='ru', speaker=name, trust_repo=True)
            print('MODEL', name, model.speakers)
            break
        except Exception as e:  # noqa: BLE001 - try the older model
            print('MODEL', name, 'failed', repr(e)[:300])
    if model is None:
        sys.exit(1)
    for voice, takes in LINES.items():
        for speaker, text in takes:
            audio = model.apply_tts(text=text, speaker=speaker, sample_rate=48000)
            ogg = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', '48000', '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                                  '-q:a', '6', '-f', 'ogg', '-'], input=audio.numpy().astype('<f4').tobytes(), capture_output=True, check=True).stdout
            data = base64.b64encode(ogg).decode()
            print('BEGIN', voice, speaker)
            for i in range(0, len(data), 4000):
                print('DATA', data[i:i + 4000])
            print('END')


if __name__ == '__main__':
    main()
