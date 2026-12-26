"""SPOILERS. Invents and records the fourth voice: the one that warns in the mines (GitHub Actions only, as voice_lines.py).
First the voice is made from a description, then the same voice speaks every line. Prints raw Ogg as base64;
tools/audio/fourth_import.py turns the log into files."""
import base64
import difflib
import re
import subprocess

import librosa
import numpy as np
import torch

LINES = ['Обернись! Сейчас! Посмотри на него!', 'Не копай. Обернись! Он за спиной.', 'Тихо. Он уже рядом. Обернись!', 'Не слушай стук. Обернись! Скорее!']
LOOKS = 'A young woman, about twenty five, frightened for somebody she cares about. Hushed, urgent, trembling voice, almost a whisper but every word is clear, ' \
        'quick breath, very close to the microphone. Human and natural, not theatrical, not seductive. Native Russian speaker, cinematic horror game voice acting.'


def plain(text):
    return re.sub(r'[^а-я ]', '', text.lower().replace('ё', 'е')).strip()


def main():
    from faster_whisper import WhisperModel
    from qwen_tts import Qwen3TTSModel
    ears = WhisperModel('small', device='cpu', compute_type='int8')

    def judge(name, take, text, y, sr):
        y, _ = librosa.effects.trim(np.asarray(y, '<f4'), top_db=42)
        heard = ' '.join(s.text for s in ears.transcribe(librosa.resample(y, orig_sr=sr, target_sr=16000), language='ru')[0])
        match = difflib.SequenceMatcher(None, plain(text), plain(heard)).ratio()
        ogg = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', str(sr), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '6', '-f', 'ogg', '-'],
                             input=y.astype('<f4').tobytes(), capture_output=True, check=True).stdout
        print('TAKE', name, take, f'match {match:.2f} {len(y) / sr:.1f}s HEARD {heard}', flush=True)
        data = base64.b64encode(ogg).decode()
        print('BEGIN', name, take, f'{match:.2f}')
        for i in range(0, len(data), 4000):
            print('DATA', data[i:i + 4000])
        print('END', flush=True)
        return match - .06 * max(0, len(y) / sr - 5), y

    design = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign', device_map='cpu', dtype=torch.float32)
    best = None
    for take in range(4):
        torch.manual_seed(700 + take)
        wavs, sr = design.generate_voice_design(text=LINES[0], language='Russian', instruct=LOOKS, max_new_tokens=140)
        score, y = judge('line0', take, LINES[0], wavs[0], sr)
        if best is None or score > best[0]:
            best = (score, y, take)
    print('THE VOICE IS TAKE', best[2], flush=True)
    del design
    base = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-Base', device_map='cpu', dtype=torch.float32)
    prompt = base.create_voice_clone_prompt(ref_audio=(best[1], sr), ref_text=LINES[0])
    for n, text in enumerate(LINES[1:], 1):
        for take in range(3):
            torch.manual_seed(500 + take)
            wavs, sr = base.generate_voice_clone(text=text, language='Russian', voice_clone_prompt=prompt, max_new_tokens=140)
            judge(f'line{n}', take, text, wavs[0], sr)


if __name__ == '__main__':
    main()
