"""Cuts the phone teaser (1080x1920): the tall takes of the "Film the trailer" workflow, the score of tools/audio/teaser.py, sounds, titles.
Run: python3 tools/teaser_cut.py takes/ music.wav out.mp4 [--at 1,5.5]   (--at writes stills out_01.jpg … instead)
The apps draw their buttons over the picture: nothing is written in the top 200, the bottom 480 and, below the middle, the right 180 pixels."""
import pathlib
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, FPS, END = 1080, 1920, 30, 26.0
SOUNDS = pathlib.Path(__file__).parent.parent / 'mod/src/main/resources/assets/fadedworld/sounds'
SERIF = '/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf'
ITALIC = '/usr/share/fonts/truetype/liberation/LiberationSerif-Italic.ttf'
NIGHT, DAY, DEEP, MOON = 'eq=gamma=1.35:contrast=1.05:saturation=1.1', 'eq=contrast=1.06:saturation=1.12', 'eq=gamma=1.45:contrast=1.12', 'eq=gamma=1.35:contrast=1.15:saturation=1.1'
# take, start in the teaser, start in the take, speed, grade. A shot lasts until the next one starts.
SHOTS = [
    ('t01_nine', 0, .2, 1, DEEP), ('t02_touch', 2.5, .1, 1, DEEP), ('t03_wave', 4.5, .95, 1, DAY), ('t03_wave', 6.5, 3.7, 1.8, DAY),
    ('t04_village', 8.5, .8, 1, DAY), ('t05_hello', 10, .8, 1, DAY), ('t06_thief', 11, 1.5, 1, DAY),
    ('t07_edge', 13, 1.6, 1, MOON), ('t08_rush', 16.6, .85, 1, MOON), (None, 17.4, 0, 1, ''),
    ('t09_gear', 17.5, .4, 1, NIGHT), ('t10_horde', 19, 2.7, 1, NIGHT), ('t11_fight', 20, .95, 1, NIGHT),
    ('t12_answer', 21.5, .8, 1, NIGHT), ('t13_together', 23.5, 0, 1, DAY),
]
# title, from, to, seconds to fade in and out. The first one is there at once: people decide in the first second.
TITLES = [('t1', 0, 2.4, .1), ('t2', 5.2, 8.2, .25), ('t3', 8.6, 10.0, .15), ('t4', 11.2, 12.9, .15), ('t5', 19.0, 21.4, .15), ('logo', 23.6, 25.9, .4)]
# at, seconds, strength: the screen is gold for a moment when the wave of light passes the camera
FLASHES = [(4.4, .6, .8), (22.05, .5, .55)]
# sound, at, volume, seconds (0: all of it)
SOUND = [
    ('ambient/dark', 0, .4, 4.4), ('core/feed1', 3.5, .8, 0), ('core/ignite_done', 4.45, .8, 0), ('core/feed2', 6.65, .7, 0), ('core/feed3', 7.2, .7, 0), ('core/special', 7.75, .6, 0),
    ('ambient/bird1', 8.6, .5, 0), ('ambient/bird3', 10.1, .5, 0),
    ('ambient/wind', 12.9, .6, 4.5), ('player/heartbeat', 13.6, .7, 0), ('entity/weeper/move1', 14.7, .9, 0), ('entity/weeper/move2', 15.7, 1, 0),
    ('entity/weeper/lunge1', 16.6, 1, 1.0), ('dark/burn1', 20.6, .5, 0), ('core/special', 21.9, .7, 0), ('dark/burn2', 22.4, .5, 0),
]

# file, at, volume, speed: the score steps back while someone speaks
VOICES = []
FADE = .7         # seconds in which the last picture goes dark; nearly nothing for a film that is played in a loop
GOLD, COLD = ((255, 230, 168), (236, 134, 56), (255, 130, 40)), ((236, 240, 250), (150, 160, 190), (90, 100, 170))


def title(lines, size, y, sub=None, track=6, colours=GOLD):
    """Glowing letters, from pale gold down to ember."""
    while max(sum(ImageFont.truetype(SERIF, size).getlength(c) + track for c in text) for text in lines) > W - 2 * 95:
        size -= 2
    font = ImageFont.truetype(SERIF, size)
    mask, colour = Image.new('L', (W, H)), np.zeros((H, 3), 'uint8')
    draw = ImageDraw.Draw(mask)
    for i, text in enumerate(lines):
        base = y + round(i * size * 1.2)
        wide = sum(font.getlength(c) + track for c in text) - track
        x = (W - wide) / 2
        for c in text:
            draw.text((x, base), c, font=font, fill=255, anchor='ls')
            x += font.getlength(c) + track
        top = base - round(size * .95)
        down = np.clip((np.arange(top, base + size // 4) - (base - size * .75)) / (size * .75), 0, 1)[:, None]
        colour[top:base + size // 4] = (1 - down) * np.array(colours[0]) + down * np.array(colours[1])
    letters = Image.fromarray(np.repeat(colour[:, None], W, 1)).convert('RGBA')
    letters.putalpha(mask)
    glow = mask.resize((W // 4, H // 4)).filter(ImageFilter.GaussianBlur(8)).resize((W, H))
    out = Image.new('RGBA', (W, H))
    for rgb, m, k in (((8, 4, 10), mask.filter(ImageFilter.GaussianBlur(9)), 1.6), (colours[2], glow, .5)):
        layer = Image.new('RGBA', (W, H), rgb)
        layer.putalpha(m.point(lambda v: min(255, int(v * k))))
        out.alpha_composite(layer)
    out.alpha_composite(letters)
    if sub:
        ImageDraw.Draw(out).text((W / 2, y + round((len(lines) - 1) * size * 1.2) + 90), sub, font=ImageFont.truetype(ITALIC, 54), fill=(236, 218, 194, 255),
                                 stroke_width=3, stroke_fill=(8, 4, 10, 200), anchor='ms')
    return out


def pictures():
    return {
        't1': title(['ТВОЙ МИР:', '9 БЛОКОВ'], 116, 400), 't2': title(['ВЕРНИ', 'ОСТАЛЬНОЕ'], 108, 400), 't3': title(['СОСЕДИ', 'УЖЕ ДОМА'], 104, 330),
        't4': title(['И ОДИН', 'ВОРИШКА'], 104, 330), 't5': title(['НЕ ОТДАЙ', 'СВЕТ'], 116, 400), 'logo': title(['УГАСШИЙ', 'МИР'], 132, 430, 'сборка для Minecraft'),
    }


PICTURES = pictures


def main(takes, music, out, at=None):
    tmp = pathlib.Path(tempfile.mkdtemp())
    cmd, graph = ['ffmpeg', '-v', 'error', '-y'], []
    n = 0

    def add(*args):
        nonlocal n
        cmd.extend(map(str, args))
        n += 1
        return n - 1

    # The picture
    parts = []
    for i, (take, start, skip, speed, grade) in enumerate(SHOTS):
        length = round((SHOTS[i + 1][1] if i + 1 < len(SHOTS) else END) - start, 3)
        if take:
            k = add('-ss', skip, '-t', length * speed + .2, '-i', f'{takes}/{take}.mkv')
            graph.append(f'[{k}:v]setpts=(PTS-STARTPTS)/{speed},fps={FPS},scale={W}:{H}:flags=lanczos,{grade},tpad=stop_mode=clone:stop_duration=1,'
                         f'trim=duration={length},setpts=PTS-STARTPTS,format=yuv420p,setsar=1[v{i}]')
        else:
            graph.append(f'color=black:s={W}x{H}:r={FPS}:d={length},format=yuv420p,setsar=1[v{i}]')
        parts.append(f'[v{i}]')
    graph.append(''.join(parts) + f'concat=n={len(parts)}:v=1:a=0,vignette=PI/7,fade=out:st={END - FADE}:d={FADE}[g0]')
    for i, (a, length, strength) in enumerate(FLASHES):
        graph.append(f'color=0xFFE6B0:s={W}x{H}:r={FPS}:d={length},format=rgba,colorchannelmixer=aa={strength},fade=in:d=0.1:alpha=1,fade=out:st=0.1:d={length - .1:.3f}:alpha=1,'
                     f'setpts=PTS+{a}/TB[f{i}]')
        graph.append(f'[g{i}][f{i}]overlay=eof_action=pass[g{i + 1}]')
    last = f'g{len(FLASHES)}'
    images = PICTURES()
    for i, (name, a, b, f) in enumerate(TITLES):
        images[name].save(tmp / f'{name}.png')
        k = add('-loop', 1, '-framerate', FPS, '-t', b - a, '-i', tmp / f'{name}.png')
        into = f'fade=in:d={f}:alpha=1,' if a else ''
        graph.append(f'[{k}:v]format=rgba,{into}fade=out:st={b - a - f:.3f}:d={f}:alpha=1,setpts=PTS+{a}/TB[t{i}]')
        graph.append(f'[{last}][t{i}]overlay=eof_action=pass[p{i}]')
        last = f'p{i}'
    if at:
        times = '+'.join(f'eq(n,{round(float(t) * FPS)})' for t in at.split(','))
        graph.append(f"[{last}]select='{times}'[out]")
        cmd += ['-filter_complex', ';'.join(graph), '-map', '[out]', '-fps_mode', 'passthrough', '-q:v', 3, f'{pathlib.Path(out).with_suffix("")}_%02d.jpg']
        sys.exit(subprocess.run(list(map(str, cmd))).returncode)

    # The sound
    wide = 'aresample=48000,aformat=channel_layouts=stereo'
    k = add('-i', music)
    graph.append(f'[{k}:a]{wide},volume=.9[music]')
    bed = '[music]'
    if VOICES:
        for i, (file, start, volume, speed) in enumerate(VOICES):
            k = add('-i', file)
            graph.append(f'[{k}:a]{wide},atempo={speed},volume={volume},adelay={round(start * 1000)}:all=1[say{i}]')
        said = ''.join(f'[say{i}]' for i in range(len(VOICES)))
        graph.append(f'{said}amix={len(VOICES)}:normalize=0,apad=whole_dur={END},asplit[say][key]')
        graph.append('[music][key]sidechaincompress=threshold=.02:ratio=4:attack=60:release=400[low]')
        bed = '[low][say]'
    for i, (name, start, volume, length) in enumerate(SOUND):
        k = add('-i', SOUNDS / f'{name}.ogg')
        cut = f'atrim=duration={length},afade=in:d=0.05,afade=out:st={length - 0.5:.3f}:d=0.5,' if length else ''
        graph.append(f'[{k}:a]{wide},{cut}volume={volume},adelay={round(start * 1000)}:all=1[n{i}]')
    noise = ''.join(f'[n{i}]' for i in range(len(SOUND)))
    graph.append(f'{bed}{noise}amix={len(SOUND) + bed.count("[")}:normalize=0,apad=whole_dur={END},atrim=duration={END},afade=out:st={END - .8}:d=0.8,'
                 f'alimiter=limit=0.84:attack=3:release=120:level=0,aresample=48000[sound]')
    cmd += ['-filter_complex', ';'.join(graph), '-map', f'[{last}]', '-map', '[sound]', '-t', END, '-c:v', 'libx264', '-preset', 'medium',
            '-crf', 22, '-maxrate', '6M', '-bufsize', '12M', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', out]
    sys.exit(subprocess.run(list(map(str, cmd))).returncode)


if __name__ == '__main__':
    argv = sys.argv[1:]
    still = argv.index('--at') if '--at' in argv else None
    main(*argv[:3], at=argv[still + 1] if still else None)
