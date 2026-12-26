"""Cuts the second phone teaser: a walk in the dead wood, and between its steps the narrator says what the pack has. Made with tools/teaser_cut.py.
Run: python3 tools/tale_cut.py takes/ music.wav voices/ out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/tale.py; voices/ holds what tools/audio/trailer_voice.py makes of teaser_lines.json, and 3.mp3 (the Darkness)."""
import sys

import teaser_cut as cut
from teaser_cut import COLD, title

WOOD, NIGHT, DAY, WALL = 'eq=gamma=1.5:contrast=1.14:saturation=1.0', 'eq=gamma=1.3:contrast=1.08:saturation=1.1', 'eq=contrast=1.08:saturation=1.12', 'eq=gamma=1.05:contrast=1.12:saturation=1.05'
cut.END = 37.6
cut.SHOTS = [
    ('u01_cry', 0, .3, 1, WOOD), ('u02_comes', 6, 0, .8, DAY),
    ('u03a_core', 12, .05, 1, NIGHT), ('u03b_core', 13, .05, 1, NIGHT), ('u03c_core', 14, .05, 1, NIGHT), ('u03d_core', 15, .05, 1, NIGHT),
    ('u04a_drill', 16.5, .5, 1, DAY), ('u04b_star', 17.8, .8, 1, NIGHT), ('u04c_folk', 19.1, .7, 1, NIGHT),
    ('u05_over', 20.5, 1.2, 1, WOOD), ('u06_moth', 22.7, 1.4, 1, WOOD), ('u07_gear', 24.5, 0, 1, WOOD), ('u08_back', 28, 0, 1, WALL),
    ('u09_gone', 32, .1, .85, WOOD),
]
cut.TITLES = [
    ('cry', 0, 3.6, .1), ('dark', 6.3, 11.8, .25), ('core', 12.1, 16.3, .15), ('machines', 16.6, 19.0, .12), ('folk', 19.2, 20.4, .12),
    ('loot', 20.7, 22.6, .12), ('beasts', 22.8, 24.4, .12), ('gear', 24.7, 27.9, .12), ('both', 28.3, 31.8, .2), ('logo', 33.4, 37.4, .6),
]
cut.FLASHES = [(24.45, .3, .3), (27.95, .4, .4)]
cut.SOUND = [
    ('ambient/wind', 0, .4, 6), ('entity/weeper/weep2', 0, 1.0, 4.2), ('entity/weeper/lunge1', 5.6, 1, 0),
    ('dark/spread1', 6.6, .5, 0), ('dark/spread2', 9.2, .5, 0),
    ('core/feed1', 12, .7, 0), ('core/feed2', 13, .7, 0), ('core/feed3', 14, .7, 0), ('core/special', 15, .6, 0),
    ('machine/light', 16.5, .5, 1.3), ('machine/star', 17.8, .5, 1.3), ('entity/moth/flutter1', 22.7, .8, 0),
    ('item/beam', 25.3, .4, 0), ('dark/burn1', 25.5, .5, 0), ('dark/burn2', 26.7, .5, 0),
    ('ambient/wind', 31.8, .45, 5.8), ('player/heartbeat', 32.4, .6, 0),
]


def pictures():
    return {
        'cry': title(['СЛЫШИШЬ', 'ПЛАЧ?'], 124, 420, colours=COLD), 'dark': title(['ТЬМА ЖИВАЯ', 'И НАСТУПАЕТ'], 98, 380), 'core': title(['КОРМИ ЯДРО', 'СВЕТ РАСТЁТ'], 98, 270),
        'machines': title(['МАШИНЫ'], 120, 420), 'folk': title(['СОСЕДИ'], 124, 300, colours=COLD), 'loot': title(['ДОБЫЧА', 'ЗА СТЕНОЙ'], 110, 400, colours=COLD),
        'beasts': title(['РЕДКИЕ', 'ТВАРИ'], 120, 1130, colours=COLD), 'gear': title(['БРОНЯ СВЕТА', 'И ТЬМЫ'], 96, 380), 'both': title(['ОДИН ИЛИ', 'С ДРУЗЬЯМИ'], 104, 330, colours=COLD),
        'logo': title(['УГАСШИЙ', 'МИР'], 132, 640, 'сборка для Minecraft 1.20.1'),
    }


cut.PICTURES = pictures

if __name__ == '__main__':
    argv = sys.argv[1:]
    voices = argv.pop(2)
    cut.VOICES = [(f'{voices}/{name}', at, volume, speed) for name, at, volume, speed in (
        ('cry.ogg', .9, 1.3, 1), ('what.ogg', 6.5, 1.15, 1), ('core.ogg', 12.2, 1.15, 1), ('home.ogg', 16.7, 1.15, 1), ('out.ogg', 20.8, 1.15, 1),
        ('gear.ogg', 24.9, 1.15, 1), ('both.ogg', 28.3, 1.15, 1), ('3.mp3', 32.2, 1.8, 1.15))]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
