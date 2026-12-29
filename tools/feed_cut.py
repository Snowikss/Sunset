"""Cuts the film for Shorts (1080x1920) that tells a stranger what the pack is. Made with tools/teaser_cut.py.
Run: python3 tools/feed_cut.py takes/ music.wav voices/ out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/feed.py; voices/ holds what tools/audio/trailer_voice.py makes of feed_lines.json."""
import sys

import teaser_cut as cut
from teaser_cut import COLD, title

DAY, DUSK, NIGHT = 'eq=contrast=1.06:saturation=1.14:gamma=1.04', 'eq=gamma=1.25:contrast=1.06:saturation=1.14', 'eq=gamma=1.4:contrast=1.08:saturation=1.14'
cut.END, cut.FADE = 39.5, .1
cut.SHOTS = [
    ('o1_stick', 0, .15, 1, DAY), ('o2_grow', 3.5, .2, 1, DAY), ('o3_ducks', 12, .2, 1, DAY), ('o3_ducks', 13.4, 2.6, 1, DAY), ('o4_sleep', 15, .2, 1.1, DUSK), ('o5_night', 18, 1.0, 1, NIGHT),
    ('o6a_class', 21, .15, 1, DUSK), ('o6b_class', 22.25, .15, 1, DUSK), ('o6c_class', 23.5, .15, 1, DUSK), ('o6d_class', 24.75, .15, 1, DUSK),
    ('o7_run', 26, .1, 1, DUSK), ('o8_all', 33.3, .2, 1, DAY),
]
cut.TITLES = [
    ('sun', 0, 1.5, .08), ('eats', 1.55, 3.45, .08), ('r9', 3.52, 4.6, .06), ('r18', 4.66, 6.3, .06), ('r32', 6.36, 7.9, .06), ('r48', 7.96, 9.5, .06), ('r80', 9.56, 11.95, .06),
    ('folk', 12.1, 14.9, .1), ('sleep', 15.1, 17.9, .1), ('night', 18.1, 20.9, .1), ('c0', 21.05, 22.2, .06), ('c1', 22.3, 23.45, .06), ('c2', 23.55, 24.7, .06), ('c3', 24.8, 25.95, .06),
    ('run', 26.1, 28.4, .08), ('friends', 29.3, 32.6, .1), ('logo', 33.6, 39.4, .1), ('ready', 34.9, 39.4, .1),
]
cut.FLASHES = []
cut.SOUND = [
    ('core/hum', 0, .3, 4), ('core/feed1', 1.0, .7, 0), ('core/feed2', 1.85, .7, 0), ('core/feed3', 2.55, .7, 0), ('core/feed1', 3.05, .7, 0), ('core/feed2', 3.5, .7, 0),
    ('core/ignite_done', 4.6, .5, 0), ('core/special', 6.3, .45, 0), ('core/special', 7.9, .45, 0), ('core/ignite_done', 9.5, .55, 0),
    ('ambient/bird1', 12.1, .4, 0), ('entity/folk/happy0_1', 13.7, .6, 0), ('entity/folk/happy2_1', 13.95, .6, 0), ('ambient/crickets', 15, .4, 2),
    ('ambient/wind', 18, .4, 3), ('entity/weeper/move1', 18.7, .7, 0), ('entity/weeper/move2', 19.8, .7, 0),
    ('dark/burn1', 21.55, .5, 0), ('dark/spread1', 22.45, .6, 0), ('dark/burn2', 22.8, .5, 0), ('item/beam', 23.95, .6, 0), ('item/beam', 24.5, .6, 0), ('dark/burn1', 25.3, .5, 0),
    ('entity/glutton/hurt1', 26.6, .7, 0), ('player/heartbeat', 27.3, .6, 0), ('core/special', 30.2, .5, 0), ('entity/glutton/hurt1', 30.8, .6, 0),
    ('entity/folk/happy4_1', 34.0, .5, 0), ('entity/folk/happy2_1', 34.5, .5, 0), ('core/ignite_done', 38.5, .5, 0),
]
VOICES = (('eats', .25, 1.3), ('grow', 5.0, 1.3), ('folk', 12.2, 1.3), ('sleep', 15.1, 1.3), ('night', 18.1, 1.4), ('four', 21.1, 1.4), ('run', 26.1, 1.4), ('friends', 29.4, 1.4), ('ready', 33.6, 1.4), ('stick', 37.2, 1.4))


def pictures():
    y = 330
    out = {
        'sun': title(['ЭТО', 'СОЛНЦЕ'], 130, y), 'eats': title(['ОНО', 'ЕСТ ПАЛКИ'], 130, y), 'r9': title(['ТВОЙ МИР', '9 БЛОКОВ'], 116, y),
        'folk': title(['НА СВЕТ', 'ПРИДУТ СОСЕДИ'], 100, y), 'sleep': title(['ТЫ СПИШЬ,', 'МАШИНЫ РАБОТАЮТ'], 100, y), 'night': title(['НОЧЬЮ', 'ПРИХОДИТ ТЬМА'], 104, y, colours=COLD),
        'run': title(['БЕГИ!'], 170, y + 40, colours=COLD), 'friends': title(['ИЛИ ЗОВИ', 'ДРУЗЕЙ'], 122, y),
        'logo': title(['УГАСШИЙ', 'МИР'], 122, 300, 'бесплатная сборка для Minecraft 1.20.1'), 'ready': title(['ССЫЛКА В ПРОФИЛЕ'], 88, 650),
    }
    for r in (18, 32, 48, 80):
        out[f'r{r}'] = title(['РАДИУС СВЕТА', f'{r}'], 116 if r < 80 else 124, y)
    for i, name in enumerate(('СВЕТОНОСЕЦ', 'ТЕНЕВИК', 'ХРАНИТЕЛЬ', 'ОЗЕЛЕНИТЕЛЬ')):
        out[f'c{i}'] = title([name], 116, y + 30, colours=cut.GOLD if i != 1 else ((240, 220, 255), (176, 110, 240), (130, 60, 220)))
    return out


cut.PICTURES = pictures

if __name__ == '__main__':
    argv = sys.argv[1:]
    voices = argv.pop(2)
    cut.VOICES = [(f'{voices}/{name}.ogg', at, volume, 1) for name, at, volume in VOICES]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
