"""Records the chatter of the Core's neighbours with Qwen3-TTS (Apache-2.0). GitHub Actions only: the model host is not reachable from
the cloud session. Each of the eight has an invented voice described in words, and all speak a language of their own: warm, close, with
real consonants. Run: python3 tools/audio/folk_voices.py KIND. Prints raw Ogg as base64; tools/audio/folk_import.py makes the files."""
import base64
import subprocess
import sys
import time
from pathlib import Path

DRY = ' Recorded very close to the microphone in a dry room. Fully voiced, crisp consonants, no whisper, no breathiness, no echo. Cartoon voice acting.'

# (description of the voice, what it says first: the sample the other phrases are cloned from)
FOLK = [
    ('A tiny old gnome grandfather, dry, creaky and kind, a little pompous, speaks in short careful words.' + DRY, 'Тум-бадум, кото вели. Бадуро, ну, томи, пелико!'),
    ('A shy tiny gnome girl, soft, warm and round voice, curious, ends her words by going up.' + DRY, 'Лима тори, ми-нила? Пуни-ту, лами дори.'),
    ('A plump little gnome granny, cosy, chesty, chuckling voice, homely and generous.' + DRY, 'Ой-доба кани, була-ма! Тобо, мани дуни, доба.'),
    ('A cheerful little gnome minstrel, singsong lilting voice, bouncy rhythm.' + DRY, 'Тили-ра доли, рами-ту! Лоли-до, тира, дули!'),
    ('A quick mischievous little gnome boy, cheeky, fast, always about to laugh.' + DRY, 'Хей, пики-та! Качи допи, така-та, ники!'),
    ('A sleepy fluffy little gnome, mumbling, low cosy voice, slow and good-natured.' + DRY, 'Мумба лоду, воми. Бумо, нало муни, бамо.'),
    ('A small whiny but lovable gnome, nasal voice, complains about everything in a funny way.' + DRY, 'Нэ-нэ, капи нюла! Нюни пата, неки лапу.'),
    ('A brave little gnome girl, clear ringing voice, bright, dreamy and sure of herself.' + DRY, 'Эла вито, сари-на! Стало мэри, вида дора!'),
]
TALK = ['{0}.', '{1}, {2}?', '{3} {0}, {1}.', '{2}!']
WORDS = [
    ['Бадум токо', 'ну вели', 'томи пелико', 'кото'],
    ['Лима тори', 'пуни ту', 'лами нила', 'мини'],
    ['Доба кани', 'ой мани', 'була дуни', 'тобо'],
    ['Тили доли', 'рами ра', 'дули лоли', 'тира'],
    ['Пики така', 'качи та', 'допи ники', 'хей'],
    ['Мумба лоду', 'воми', 'нало муни', 'бамо'],
    ['Капи нюла', 'нюни', 'пата неки', 'нэ-нэ'],
    ['Эла вито', 'сари', 'дора мэри', 'вида'],
]
HAPPY = ['О-хо-хо! {0}!', 'Ий-я! {2}!']
UPSET = ['Ой! {1}...', 'Ай-ай, {3}!']
TAKES = 3


def phrases(kind):
    w = WORDS[kind]
    return [(f'{name}{i + 1}', t.format(*w)) for name, group in (('talk', TALK), ('happy', HAPPY), ('upset', UPSET)) for i, t in enumerate(group)]


def main():
    import gc

    import librosa
    import numpy as np
    import torch
    from qwen_tts import Qwen3TTSModel

    def show(name, y, sr, seconds):
        ogg = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', str(sr), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                              '-q:a', '6', '-f', 'ogg', '-'], input=y.astype('<f4').tobytes(), capture_output=True, check=True).stdout
        data = base64.b64encode(ogg).decode()
        print('TAKE', name, f'{len(y) / sr:.1f}s in {seconds:.0f}s')
        print('BEGIN', name)
        for i in range(0, len(data), 4000):
            print('DATA', data[i:i + 4000])
        print('END', flush=True)

    kind = int(sys.argv[1])
    if (Path(__file__).resolve().parents[2] / f'mod/src/main/resources/assets/fadedworld/sounds/entity/folk/talk{kind}_1.ogg').exists():
        return                  # recorded before; delete its files to record it anew
    instruct, sample = FOLK[kind]
    model = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign', device_map='cpu', dtype=torch.float32)
    torch.manual_seed(700 + kind)
    start = time.time()
    wavs, sr = model.generate_voice_design(text=sample, language='Russian', instruct=instruct, max_new_tokens=130)
    ref = np.asarray(wavs[0], '<f4')
    show(f'{kind}_sample_0', ref, sr, time.time() - start)
    del model
    gc.collect()
    model = Qwen3TTSModel.from_pretrained('Qwen/Qwen3-TTS-12Hz-1.7B-Base', device_map='cpu', dtype=torch.float32)
    prompt = model.create_voice_clone_prompt(ref_audio=(ref, sr), ref_text=sample)
    for name, text in phrases(kind):
        for take in range(TAKES):
            torch.manual_seed(800 + take)
            start = time.time()
            wavs, sr = model.generate_voice_clone(text=text, language='Russian', voice_clone_prompt=prompt, max_new_tokens=50)
            y, _ = librosa.effects.trim(np.asarray(wavs[0], '<f4'), top_db=38)
            show(f'{kind}_{name}_{take}', y, sr, time.time() - start)


if __name__ == '__main__':
    main()
