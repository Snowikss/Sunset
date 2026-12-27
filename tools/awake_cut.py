"""Cuts the trailer for a phone that says what is new and that the pack is ready. Made with tools/teaser_cut.py.
Run: python3 tools/awake_cut.py takes/ music.wav voices/ out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/awake.py; voices/ holds what tools/audio/trailer_voice.py makes of teaser4_lines.json.
n6a_first is an earlier take of n6a_beam (commit 51914a7), with the camera nearer to the shoulder.
takes/ui.mkv is made of two pictures of the game: python3 tools/awake_cut.py ui trees.jpg schemes.mp4 takes/ui.mkv"""
import pathlib
import subprocess
import sys

import teaser_cut as cut
from teaser_cut import COLD, title

NIGHT, PALE, DAY = 'eq=gamma=1.3:contrast=1.08:saturation=1.12', 'eq=gamma=1.7:contrast=1.15:saturation=1.2', 'eq=contrast=1.06:saturation=1.12'
cut.END = 36.0
cut.SHOTS = [
    ('n1_ray', 0, .5, 1, DAY), ('n2_hill', 5, .4, 1.15, DAY), ('n3_mender', 7.5, .6, 1, DAY), ('n4_herd', 10, .9, 1, DAY), ('n5_pale', 12.5, .8, 1, PALE),
    ('n6a_first', 15, .5, 1, NIGHT), ('n6a_beam', 16.1, 1.35, 1, NIGHT), ('n6b_big', 17.2, .6, 1, NIGHT), ('n7_four', 20, .9, 1, NIGHT), ('ui', 22.5, 0, 1, 'null'), ('n8_table', 25, .5, 1, DAY), ('n9_all', 27.5, .3, 1, DAY),
]
cut.TITLES = [
    ('wake', .1, 3.7, .1), ('guests', 5.15, 7.4, .15), ('beasts', 10.15, 14.7, .15), ('fight', 15.1, 19.7, .1), ('four', 20.1, 22.4, .1),
    ('table', 25.15, 27.3, .15), ('logo', 30.4, 35.8, .3), ('ready', 32.3, 35.8, .25),
]
cut.FLASHES = []          # the wave of light in the last take is enough
cut.SOUND = [
    ('ambient/wind', 0, .3, 5), ('entity/sky_ray/song1', .7, .8, 0), ('entity/hillock/wake', 5.1, .7, 0), ('entity/hillock/step1', 6.4, .7, 0),
    ('entity/woolback/voice1', 10.4, .6, 0), ('entity/stout/voice1', 11.5, .5, 0), ('entity/palehorn/voice1', 13.2, .6, 0),
    ('item/beam', 15.2, .7, 0), ('item/beam', 16.3, .7, 0), ('item/beam', 16.95, .5, 0), ('dark/burn1', 15.5, .45, 0), ('dark/burn2', 16.6, .45, 0), ('entity/glutton/hurt1', 17.6, .6, 0), ('entity/glutton/death', 19.55, .7, 0),
    ('entity/folk/happy2_1', 25.6, .5, 0), ('entity/folk/happy4_1', 26.4, .5, 0), ('core/ignite_done', 28.05, .5, 0), ('entity/sky_ray/song2', 30.3, .4, 0),
]
VOICES = (('shadows', .9, 1.2), ('awake', 5.3, 1.3), ('back', 10.4, 1.2), ('fight', 15.2, 1.4), ('path', 21.3, 1.4), ('table', 25.1, 1.2), ('ready', 30.4, 1.5))


def pictures():
    return {
        'wake': title(['МИР ПРОСНУЛСЯ'], 100, 960), 'guests': title(['НОВЫЕ', 'СУЩЕСТВА'], 96, 330), 'beasts': title(['НОВЫЕ', 'ЗВЕРИ'], 96, 330),
        'fight': title(['НОВЫЕ', 'БОИ'], 110, 340, colours=COLD), 'four': title(['4 КЛАССА'], 116, 340), 'table': title(['УЖИН', 'СО СВЕТЛЯЧКАМИ'], 88, 330),
        'logo': title(['УГАСШИЙ', 'МИР'], 126, 320, 'сборка для Minecraft 1.20.1'), 'ready': title(['СБОРКА ГОТОВА'], 92, 680, 'залетай'),
    }


cut.PICTURES = pictures


def ui(trees, schemes, out):
    """The trees of three classes one after another, two of the living schemes below them."""
    tmp = pathlib.Path(out).with_suffix('.png')
    title(['ВЕТКИ НАВЫКОВ', 'С ЖИВЫМИ СХЕМАМИ'], 80, 300).save(tmp)
    # the pictures are 2584x1464, four screens; the tree of each without its card
    tree = ''.join(f"[0:v]crop=880:560:{x}:{y},scale=1080:688:flags=lanczos,trim=duration={d},setpts=PTS-STARTPTS[t{i}];" for i, (x, y, d) in enumerate(((0, 114, .85), (1292, 114, .85), (0, 846, 1.0))))
    graph = (tree + '[t0][t1][t2]concat=n=3:v=1:a=0[t];'
             '[1:v]trim=start=0.6,setpts=PTS-STARTPTS,fps=30,split=2[a][b];[a]crop=528:312:16:12,setsar=1[a1];[b]crop=528:312:16:636,setsar=1[b1];'
             'color=0x07060c:s=1080x1920:r=30:d=2.7[bg];[bg][t]overlay=0:440[u0];[u0][a1]overlay=8:1150[u1];[u1][b1]overlay=544:1150[u2];[u2][2:v]overlay=0:0,trim=duration=2.7[v]')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-loop', '1', '-framerate', '30', '-t', '3', '-i', trees, '-i', schemes, '-i', str(tmp), '-filter_complex', graph, '-map', '[v]',
                    '-c:v', 'libx264', '-crf', '12', '-pix_fmt', 'yuv420p', out], check=True)
    tmp.unlink()


if __name__ == '__main__':
    argv = sys.argv[1:]
    if argv[0] == 'ui':
        ui(*argv[1:])
        sys.exit()
    voices = argv.pop(2)
    cut.VOICES = [(f'{voices}/{name}.ogg', at, volume, 1) for name, at, volume in VOICES]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
