"""Cuts the sketch about a keeper at their own funeral. Made with tools/teaser_cut.py.
Run: python3 tools/farewell_cut.py takes/ music.wav out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/farewell.py. What the small ones say is drawn here, in the look of the game's own plates."""
import sys

from PIL import Image, ImageDraw, ImageFont

import teaser_cut as cut
from teaser_cut import H, W, title

SANS = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
A, B, C = 7.0, 25.3, 28.2       # where the farewell, the faces and the run begin
cut.END = 38.6
DARK, DAY = 'eq=gamma=1.35:contrast=1.15:saturation=1.1', 'eq=gamma=1.12:contrast=1.05:saturation=1.1'
cut.SHOTS = [('w1_nobody', 0, .35, 1, DARK), (None, 5.1, 0, 1, ''), ('w2_farewell', A, .3, 1, DAY), ('w3_faces', B, .1, 1, DAY), ('w4_run', C, 0, 1, DAY)]


def pixel(text, y, scale=4, colour=(255, 255, 255)):
    """Letters of big square dots, like a line of the chat."""
    font = ImageFont.truetype(SANS, 13)
    small = Image.new('1', (W // scale, 24))
    ImageDraw.Draw(small).text((W // scale // 2, 12), text, font=font, fill=1, anchor='mm')
    big = small.resize((W // scale * scale, 24 * scale), Image.NEAREST).convert('L')
    out = Image.new('RGBA', (W, H))
    out.paste(tuple(v // 4 for v in colour) + (255,), (scale, y + scale), big)
    out.paste(colour + (255,), (0, y), big)
    return out


def plate(lines, x, y, tail=None, size=50):
    """A dark plate with a tail; (x, y) is the middle of its lower edge, tail the place of the one who speaks."""
    font = ImageFont.truetype(SANS, size)
    wide, high = max(font.getlength(s) for s in lines) + 64, len(lines) * size * 1.25 + 40
    x = min(max(x, 60 + wide / 2), W - 60 - wide / 2)
    out = Image.new('RGBA', (W, H))
    d = ImageDraw.Draw(out)
    box = (x - wide / 2, y - high, x + wide / 2, y)
    tail = tail or (x, y + 34)
    foot = min(max(tail[0], box[0] + 50), box[2] - 50)
    d.polygon([(foot - 22, y - 4), (foot + 22, y - 4), tail], fill=(28, 20, 30, 235))
    d.rounded_rectangle(box, 14, fill=(28, 20, 30, 235), outline=(214, 160, 84, 255), width=4)
    for i, s in enumerate(lines):
        d.text((x, box[1] + 20 + (i + .5) * size * 1.25), s, font=font, fill=(255, 240, 214, 255), anchor='mm')
    return out


def dim(picture):
    """The Core behind the letters is as bright as they are."""
    out = Image.new('RGBA', (W, H), (6, 3, 8, 165))
    out.alpha_composite(picture)
    return out


# name, from, to, picture
WORDS = [
    ('nobody', 3.1, 4.7, lambda: plate(['Вроде никого.'], 540, 560)),
    ('death', 5.45, 6.8, lambda: pixel('Рыскарь загрыз героя', 880)),
    ('good', A + .5, A + 2.3, lambda: plate(['Хороший был', 'Хранитель…'], 300, 850)),
    ('carrot', A + 2.6, A + 4.3, lambda: plate(['Морковку у меня', 'взял.'], 800, 850)),
    ('never', A + 4.5, A + 6.0, lambda: plate(['Так и не вернул.'], 800, 850)),
    ('knew', A + 13.3, A + 14.7, lambda: plate(['Ты тоже его знал?'], 360, 850, (250, 940))),
    ('close', A + 15.4, A + 16.9, lambda: plate(['Очень близко.'], 540, 560)),
    ('hello', C + .35, C + 1.1, lambda: plate(['Привет.'], 540, 560)),
    ('mine', C + 6.0, C + 6.95, lambda: plate(['Это моё.'], 800, 640)),
]
cut.TITLES = [(n, a, b, .08) for n, a, b, _ in WORDS] + [('logo', C + 8.3, cut.END - .2, .3)]
cut.PICTURES = lambda: {**{n: p() for n, _, _, p in WORDS}, 'logo': dim(title(['УГАСШИЙ', 'МИР'], 124, 380, 'здесь по тебе будут скучать'))}
cut.FLASHES = []
FOLK = 'entity/folk/'
cut.SOUND = [
    ('ambient/wind', 0, .4, 5.1), ('entity/skulker/breath1', 2.6, .5, 0), ('entity/skulker/breath2', 4.2, .7, .9), ('entity/skulker/bite1', 4.75, 1.3, 0),
    ('ambient/crickets', A, .25, 18.2), (FOLK + 'talk3_2', A + .5, .9, 0), (FOLK + 'talk5_2', A + 2.6, .9, 0), (FOLK + 'upset5_2', A + 4.5, .9, 0), (FOLK + 'upset3_1', A + 5.6, .6, 0),
    ('core/special', A + 6.1, .3, 0), (FOLK + 'upset4_2', A + 8.6, .5, 0), (FOLK + 'talk0_2', A + 13.2, .9, 0), (FOLK + 'talk0_4', A + 17.5, .5, 0),
    ('ambient/crickets', B, .25, 4.0),
    (FOLK + 'upset0_1', C + 1.1, .8, 0), (FOLK + 'upset3_2', C + 1.15, .7, 0), (FOLK + 'upset7_1', C + 1.2, .8, 0), (FOLK + 'upset4_1', C + 1.3, .7, 0), (FOLK + 'upset6_1', C + 1.35, .7, 0), (FOLK + 'upset2_1', C + 1.25, .7, 0),
    (FOLK + 'talk5_1', C + 6.0, 1.0, 0), ('ambient/crickets', C + 4, .25, 6.3),
]

if __name__ == '__main__':
    argv = sys.argv[1:]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
