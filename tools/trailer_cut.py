"""Cuts the trailer: the takes of the "Film the trailer" workflow, the score of tools/audio/trailer.py, voices, sounds, titles.
Run: python3 tools/trailer_cut.py takes/ music.wav voices/ out.mp4 [--at 12.5,40]   (--at writes stills out_01.jpg … instead)
An out.wav gets the sound alone.
takes/ holds a1_stone.mkv …; voices/ holds 1.mp3 (the narrator), 2.mp3 (the Core) and 3.mp3 (the Darkness),
and what tools/audio/trailer_voice.py makes of tools/audio/trailer_lines.json: start.ogg, life.ogg, carrot.ogg, dusk.ogg, end.ogg."""
import json
import pathlib
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, FPS, END = 1920, 1080, 30, 93.0
BAR = 104
LINES = json.loads((pathlib.Path(__file__).parent / 'audio/trailer_lines.json').read_text(encoding='utf-8'))
SOUNDS = pathlib.Path(__file__).parent.parent / 'mod/src/main/resources/assets/fadedworld/sounds'

NIGHT, DAY, FOREST, DEEP = 'eq=gamma=1.35:contrast=1.05:saturation=1.1', 'eq=contrast=1.06:saturation=1.12', 'eq=gamma=1.22:contrast=1.14', 'eq=gamma=1.45:contrast=1.12'
DOWN = f',pad={W}:{H + 90}:0:90,crop={W}:{H}:0:0'      # the upper black bar must not cut the heads
# take, start in the trailer, start in the take, grade. A shot lasts until the next one starts.
SHOTS = [
    ('a1_stone', .5, 0, DEEP), ('a2_touch', 6.5, 0, DEEP), ('a3_ignite', 11.5, .5, NIGHT), ('a4_wave', 15, 0, DAY),
    ('b0_above', 22, 1, DAY), ('b1_village', 25, 1, DAY), ('b2_hello', 29, .5, DAY + DOWN),
    ('b3_drill', 31, .6, DAY), ('b4_mill', 32.5, .6, DAY), ('b5_star', 34, .4, NIGHT),
    ('b6_guests', 36, .4, DAY), ('b7_inside', 39.5, .5, DAY), ('b8_thief', 43.5, .3, DAY + DOWN), ('b9_sorry', 48, 0, DAY),
    ('c1_dusk', 52, .5, DAY), ('c2_weeper', 56, .5, FOREST), ('c3_rush', 61.5, .3, FOREST), (None, 63, 0, ''),
    ('c4_behind', 64, .3, FOREST), ('d1_arms', 68.5, .3, NIGHT), ('d2_horde', 72, .5, NIGHT), ('d3_fight', 75, .8, NIGHT),
    ('d4_answer', 78.7, 0, NIGHT), ('e1_together', 82, 0, DAY), (None, 90, 0, ''),
]
# title, from, to, seconds to fade in and out
TITLES = [
    ('t1', 2.0, 5.6, .6), ('t2', 11.8, 14.4, .4), ('t3', 19.0, 21.8, .4), ('t4', 25.6, 28.6, .4), ('t5', 53.0, 55.6, .5),
    ('logo', 85.6, 92.4, .8), ('s1', 1.0, 5.6, .25), ('s2', 6.4, 11.2, .25), ('s3', 64.5, 70.2, .25),
    ('start', 16.9, 19.6, .25), ('life', 22.2, 25.4, .25), ('carrot', 45.9, 48.4, .25), ('dusk', 51.8, 56.0, .25), ('end', 82.4, 87.0, .25),
]
# at, seconds, strength: the screen is gold for a moment when the wave of light passes the camera
FLASHES = [(9.67, .4, .15), (16.57, .5, .5), (80.42, .5, .55)]
# sound, at, volume, seconds (0: all of it)
SOUND = [
    ('ambient/wind', 0, .55, 15), ('ambient/dark', 0, .4, 11), ('core/feed1', 9.05, .7, 0), ('core/ignite', 11.4, .55, 0),
    ('core/ignite_done', 15.95, .8, 0), ('core/feed2', 18.95, .8, 0), ('core/feed3', 19.95, .8, 0), ('core/special', 20.95, .7, 0), ('ambient/bird1', 22.3, .5, 0), ('ambient/bird3', 25.2, .5, 0), ('ambient/bird2', 37, .4, 0),
    ('machine/light', 31, .45, 2), ('machine/shadow', 32.5, .45, 2), ('machine/star', 34, .45, 2.4),
    ('ambient/wind', 51, .5, 13), ('ambient/crickets', 52, .35, 4), ('dark/spread1', 53.4, .5, 0),
    ('entity/weeper/weep2', 55.6, .9, 4.3), ('entity/weeper/move1', 60.05, .9, 0), ('entity/weeper/move2', 60.7, 1, 0),
    ('entity/weeper/lunge1', 61.5, 1, 1.5), ('player/heartbeat', 63.05, .9, 0), ('player/heartbeat', 64.05, .7, 0),
    ('entity/whisperer/whisper2', 65.2, .45, 0), ('event/siege', 71.6, .45, 0),
    ('dark/burn1', 76.3, .5, 0), ('dark/burn2', 77.6, .5, 0), ('core/special', 79.9, .7, 0), ('dark/burn1', 80.6, .5, 0),
    ('ambient/bird4', 83, .3, 0), ('core/hum', 88.6, .4, 0),
]
VOICES = [(1, .9, 1.0), (2, 6.3, 1.0), (3, 64.3, 1.0),
          ('start', 16.8, 1.3), ('life', 22.2, 1.0), ('carrot', 45.9, 1.0), ('dusk', 51.7, 1.0), ('end', 82.3, 1.0)]

SERIF = '/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf'
ITALIC = '/usr/share/fonts/truetype/liberation/LiberationSerif-Italic.ttf'


def title(text, size=92, y=540, track=10, sub=None):
    """Glowing letters, from pale gold down to ember."""
    font = ImageFont.truetype(SERIF, size)
    mask = Image.new('L', (W, H))
    x = (W - sum(font.getlength(c) + track for c in text) + track) / 2
    for c in text:
        ImageDraw.Draw(mask).text((x, y), c, font=font, fill=255, anchor='ls')
        x += font.getlength(c) + track
    down = np.clip((np.arange(H) - (y - size * .75)) / (size * .75), 0, 1)[:, None]
    colour = ((1 - down) * np.array([255, 226, 160]) + down * np.array([226, 120, 48])).astype('uint8')
    letters = Image.fromarray(np.repeat(colour[:, None], W, 1)).convert('RGBA')
    letters.putalpha(mask)
    glow = mask.resize((W // 4, H // 4)).filter(ImageFilter.GaussianBlur(9)).resize((W, H))
    out = Image.new('RGBA', (W, H))
    for rgb, m, k in (((8, 4, 10), mask.filter(ImageFilter.GaussianBlur(6)), .9), ((255, 130, 40), glow, .5)):
        layer = Image.new('RGBA', (W, H), rgb)
        layer.putalpha(m.point(lambda v: int(v * k)))
        out.alpha_composite(layer)
    out.alpha_composite(letters)
    if sub:
        d = ImageDraw.Draw(out)
        d.line((W / 2 - 330, y + 46, W / 2 + 330, y + 46), fill=(200, 130, 60, 200), width=2)
        d.ellipse((W / 2 - 7, y + 39, W / 2 + 7, y + 53), fill=(255, 200, 120, 255))
        d.text((W / 2, y + 112), sub, font=ImageFont.truetype(ITALIC, 46), fill=(226, 205, 180, 255), anchor='ms')
    return out


def subtitle(text, colour):
    out = Image.new('RGBA', (W, H))
    ImageDraw.Draw(out).text((W / 2, 1038), text, font=ImageFont.truetype(ITALIC, 42), fill=colour, anchor='ms')
    return out


def pictures():
    return {
        't1': title('МИР ПОГАС', y=290), 't2': title('НО ОСТАЛАСЬ ИСКРА', 80, 300), 't3': title('ВЕРНИТЕ СВЕТ', 104, 300),
        't4': title('ВЕРНИТЕ ЖИЗНЬ', 84, 900), 't5': title('ТЬМА НИКУДА НЕ ДЕЛАСЬ', 70, 300),
        'logo': title('УГАСШИЙ МИР', 150, 290, 12, 'Ядро ждёт своих Хранителей'),
        's1': subtitle('Ночь прошла. Угли ещё тёплые, и это уже хорошо.', (214, 200, 180)),
        's2': subtitle('Подойди ближе. Я чувствую тепло твоих рук.', (255, 196, 110)),
        's3': subtitle('Тише. Я слышу, как ты дышишь.', (186, 150, 230)),
        **{k: subtitle(text, (214, 200, 180)) for k, text in LINES.items()},
    }


def main(takes, music, voices, out, at=None):
    tmp = pathlib.Path(tempfile.mkdtemp())
    cmd, graph = ['ffmpeg', '-v', 'error', '-y'], []
    n = 0

    def add(*args):
        nonlocal n
        cmd.extend(map(str, args))
        n += 1
        return n - 1

    # The picture
    parts = ['[v0]']
    graph.append(f'color=black:s={W}x{H}:r={FPS}:d={SHOTS[0][1]},format=yuv420p,setsar=1[v0]')
    for i, (take, start, skip, grade) in enumerate(SHOTS, 1):
        length = (SHOTS[i][1] if i < len(SHOTS) else END) - start
        if take:
            k = add('-ss', skip, '-t', length, '-i', f'{takes}/{take}.mkv')
            graph.append(f'[{k}:v]fps={FPS},scale={W}:{H}:flags=lanczos,{grade},tpad=stop_mode=clone:stop_duration=1,'
                         f'trim=duration={length},setpts=PTS-STARTPTS,format=yuv420p,setsar=1[v{i}]')
        else:
            graph.append(f'color=black:s={W}x{H}:r={FPS}:d={length},format=yuv420p,setsar=1[v{i}]')
        parts.append(f'[v{i}]')
    graph.append(''.join(parts) + f'concat=n={len(parts)}:v=1:a=0,vignette=PI/6,fade=in:st=0.5:d=1.6,'
                 f'fade=out:st=88.4:d=1.6[cut]')
    for i, (a, length, strength) in enumerate(FLASHES):
        graph.append(f'color=0xFFE6B0:s={W}x{H}:r={FPS}:d={length},format=rgba,colorchannelmixer=aa={strength},fade=out:d={length}:alpha=1,'
                     f'setpts=PTS+{a}/TB[f{i}]')
        graph.append(f'[{"cut" if i == 0 else f"g{i - 1}"}][f{i}]overlay=eof_action=pass[g{i}]')
    graph.append(f'[g{len(FLASHES) - 1}]drawbox=0:0:{W}:{BAR}:black:fill,drawbox=0:{H - BAR}:{W}:{BAR}:black:fill[p0]')
    images = pictures()
    for i, (name, a, b, f) in enumerate(TITLES):
        images[name].save(tmp / f'{name}.png')
        k = add('-loop', 1, '-framerate', FPS, '-t', b - a, '-i', tmp / f'{name}.png')
        graph.append(f'[{k}:v]format=rgba,fade=in:d={f}:alpha=1,fade=out:st={b - a - f:.3f}:d={f}:alpha=1,setpts=PTS+{a}/TB[t{i}]')
        graph.append(f'[p{i}][t{i}]overlay=eof_action=pass[p{i + 1}]')
    last = f'p{len(TITLES)}'

    if at:
        times = '+'.join(f'eq(n,{round(float(t) * FPS)})' for t in at.split(','))
        graph.append(f"[{last}]select='{times}'[out]")
        cmd += ['-filter_complex', ';'.join(graph), '-map', '[out]', '-fps_mode', 'passthrough', '-q:v', 3, f'{pathlib.Path(out).with_suffix("")}_%02d.jpg']
        sys.exit(subprocess.run(list(map(str, cmd))).returncode)

    # The sound: the score steps back while someone speaks
    wide = 'aresample=48000,aformat=channel_layouts=stereo'
    k = add('-i', music)
    graph.append(f'[{k}:a]{wide},volume=.9[music]')
    said = []
    for number, start, volume in VOICES:
        k = add('-i', next(pathlib.Path(voices).glob(f'{number}.*')))
        graph.append(f'[{k}:a]{wide},volume={volume},adelay={round(start * 1000)}:all=1[say{number}]')
        said.append(f'[say{number}]')
    graph.append(''.join(said) + f'amix={len(said)}:normalize=0,apad=whole_dur={END},asplit[say][key]')
    graph.append('[music][key]sidechaincompress=threshold=.02:ratio=4:attack=60:release=500[bed]')
    noise = []
    for i, (name, start, volume, length) in enumerate(SOUND):
        k = add('-i', SOUNDS / f'{name}.ogg')
        cut = f'atrim=duration={length},afade=in:d=0.05,afade=out:st={length - 0.7:.3f}:d=0.7,' if length else ''
        graph.append(f'[{k}:a]{wide},{cut}volume={volume},adelay={round(start * 1000)}:all=1[n{i}]')
        noise.append(f'[n{i}]')
    graph.append(f'[bed][say]{"".join(noise)}amix={len(noise) + 2}:normalize=0,atrim=duration={END},afade=out:st={END - 2}:d=2,'
                 f'alimiter=limit=0.84:attack=3:release=120:level=0,aresample=48000[sound]')
    if out.endswith('.wav'):
        only = [g for g in graph if any(m in g for m in (":a]", "[key]", "[bed]"))]
        sys.exit(subprocess.run(list(map(str, cmd + ['-filter_complex', ';'.join(only), '-map', '[sound]', out]))).returncode)
    cmd += ['-filter_complex', ';'.join(graph), '-map', f'[{last}]', '-map', '[sound]', '-t', END, '-c:v', 'libx264', '-preset', 'medium',
            '-crf', 19, '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '224k', '-movflags', '+faststart', out]
    sys.exit(subprocess.run(list(map(str, cmd))).returncode)


if __name__ == '__main__':
    argv = sys.argv[1:]
    still = argv.index('--at') if '--at' in argv else None
    main(*argv[:4], at=argv[still + 1] if still else None)
