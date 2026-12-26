"""Cuts the third phone teaser: a lantern goes out far from home, and others come with their lights. Made with tools/teaser_cut.py.
Run: python3 tools/own_cut.py takes/ music.wav voices/ out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/own.py; voices/ holds what tools/audio/trailer_voice.py makes of teaser3_lines.json."""
import sys

import teaser_cut as cut
from teaser_cut import COLD, title

# the eyes get used to the dark after the lantern: black stays black, everything above it grows
LIFT = '1.6+1.5*clip((t-4.6)/2.2,0,1)'
LOST = f"eq=eval=frame:contrast='{LIFT}':brightness='({LIFT})*.475-.5':saturation=1.35"
DARK, NEAR, DAWN = 'eq=gamma=1.3:contrast=1.08:saturation=1.1', 'eq=gamma=1.2:contrast=1.08:saturation=1.12', 'eq=contrast=1.06:saturation=1.12'
cut.END = 35.0
cut.SHOTS = [
    ('v1_out', 0, .1, 1, LOST), ('v2_lights', 8.9, .4, 1, DARK),
    ('v3a_friend', 14.4, .3, 1, NEAR), ('v3b_friend', 15.65, .3, 1, NEAR), ('v3c_friend', 16.9, .3, 1, NEAR), ('v3d_friend', 18.15, .3, 1, NEAR),
    ('v4_circle', 19.4, .25, 1, NEAR), ('v5_home', 23.15, .05, .97, NEAR), ('v6_morning', 27.15, 0, 1, DAWN),
]
cut.TITLES = [
    ('far', .15, 3.4, .15), ('own', 11.5, 14.2, .25),
    ('light', 14.45, 15.6, .1), ('shadow', 15.7, 16.85, .1), ('keeper', 16.95, 18.1, .1), ('green', 18.2, 19.35, .1),
    ('alone', 23.6, 26.6, .3), ('logo', 30.65, 34.7, .5),
]
cut.FLASHES = [(20.6, .5, .45), (28.1, .7, .55)]
cut.SOUND = [
    ('ambient/wind', 0, .35, 9.5), ('player/heartbeat', 4.7, .8, 0), ('entity/skulker/breath1', 6.2, .6, 0), ('entity/weeper/move1', 7.2, .8, 0),
    ('item/beacon', 9.4, .35, 0), ('dark/burn1', 21.2, .5, 0), ('dark/burn2', 21.8, .4, 0), ('core/ignite_done', 28.1, .5, 0),
]


def pictures():
    return {
        'far': title(['ТЫ ЗАШЁЛ', 'СЛИШКОМ ДАЛЕКО'], 84, 420, colours=COLD), 'own': title(['НО СВОИ', 'НЕ БРОСАЮТ'], 96, 420),
        'light': title(['СВЕТОНОСЕЦ'], 80, 255), 'shadow': title(['ТЕНЕВИК'], 80, 255, colours=COLD), 'keeper': title(['ХРАНИТЕЛЬ ЯДРА'], 80, 255), 'green': title(['ОЗЕЛЕНИТЕЛЬ'], 80, 255),
        'alone': title(['НЕ ХОДИ', 'ОДИН'], 116, 380), 'logo': title(['УГАСШИЙ', 'МИР'], 132, 430, 'Minecraft 1.20.1'),
    }


cut.PICTURES = pictures

if __name__ == '__main__':
    argv = sys.argv[1:]
    voices = argv.pop(2)
    cut.VOICES = [(f'{voices}/{name}.ogg', at, volume, 1) for name, at, volume in (('far', .5, 1.2), ('own', 11.7, 1.25), ('call', 30.9, 1.5))]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
