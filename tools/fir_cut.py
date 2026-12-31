"""Cuts the New Year sketch about the shadows and the fir. Made with tools/teaser_cut.py and the plates of tools/farewell_cut.py.
The takes fir2..fir4 go through tools/glow.py first.
Run: python3 tools/fir_cut.py takes/ music.wav out.mp4 [--at 1,5.5]        music.wav is made by tools/audio/fir.py"""
import sys

import teaser_cut as cut
from farewell_cut import plate
from teaser_cut import title

B, C, D = 4.6, 7.6, 11.6         # the switch, the faces, the last one
cut.END = 18.6
DARK, LIT = 'eq=gamma=1.4:contrast=1.12:saturation=1.15', 'eq=gamma=1.12:contrast=1.06:saturation=1.15'
cut.SHOTS = [('fir1_dress', 0, .2, 1, DARK), ('fir2_switch', B, .1, 1, LIT), ('fir3_faces', C, .2, 1, LIT), ('fir4_left', D, .15, 1, LIT)]
WORDS = [
    ('left', .35, 1.5, lambda: plate(['Шарик левее.'], 300, 1400, (570, 1350))),
    ('star', 1.75, 2.95, lambda: plate(['А звезда где?'], 330, 900, (300, 1000))),
    ('none', 3.2, 4.5, lambda: plate(['Не видел.'], 800, 880, (850, 980))),
    ('go', B + .1, B + .95, lambda: plate(['Ладно, включай.'], 380, 820, (260, 920))),
    ('burns', C + .2, C + 1.35, lambda: plate(['Красиво горит…'], 740, 520, (860, 640))),
    ('who', C + 1.75, C + 2.7, lambda: plate(['Кто горит?'], 330, 620, (250, 730))),
    ('oops', D + 2.9, D + 4.1, lambda: plate(['Ой.'], 540, 470)),
]
cut.TITLES = [(n, a, b, .08) for n, a, b, _ in WORDS] + [('logo', D + 4.6, cut.END - .1, .3)]
cut.PICTURES = lambda: {**{n: p() for n, _, _, p in WORDS}, 'logo': title(['С НОВЫМ', 'ГОДОМ!'], 124, 360, 'Угасший мир')}
cut.FLASHES = [(B + 2.15, .5, .35)]
W, S, G = 'entity/weeper/', 'entity/skulker/', 'entity/glutton/'
cut.SOUND = [
    ('ambient/wind', 0, .35, 5.5), (S + 'breath1', .35, .8, 0), (W + 'weep2', 1.75, .7, 1.2), (G + 'breath2', 3.2, .9, 1.3),
    (W + 'weep1', B + .1, .6, .8), (S + 'bite2', B + .75, .6, 0), ('core/special', B + 2.1, .4, 0),
    (W + 'weep3', C + .2, .6, 1.2), ('dark/burn1', C + .7, .35, 0), (G + 'breath1', C + 1.75, .9, 1.0), ('dark/burn2', C + 1.9, .6, 0),
    (W + 'lunge1', C + 2.65, .8, 1.2), (S + 'hurt1', C + 2.75, .8, 0),
    (G + 'step1', D + .3, .5, 0), (G + 'breath3', D + .9, .8, 1.4), (G + 'open1', D + 2.35, .9, 0), ('dark/burn1', D + .2, .3, 0),
    (G + 'breath2', D + 3.0, .7, 1.2),
]

if __name__ == '__main__':
    argv = sys.argv[1:]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
