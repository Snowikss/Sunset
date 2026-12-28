"""Cuts the film about the idea of act 1 (the world seen by the Darkness). Made with tools/teaser_cut.py; takes p01..p12 of FilmUnder.java.
Run: python3 tools/under_cut.py takes/ music.wav voices/ out.mp4 [--at 1,5.5]
music.wav is made by tools/audio/under.py, voices/ by: python3 tools/under_cut.py voices voices/ log1.txt log2.txt … (logs of "Trailer voice", act1_lines.json).
Her voice gets clearer from line to line, as the idea says: many mouths first, one near mouth at the end."""
import base64
import pathlib
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, str(pathlib.Path(__file__).parent / 'audio'))
import teaser_cut as cut
from teaser_cut import COLD, H, SERIF, W, title

DUSK = 'eq=gamma=1.28:contrast=1.08:saturation=1.08'
DAY, NIGHT, DEEP = 'eq=contrast=1.06:saturation=1.1', 'eq=gamma=1.3:contrast=1.1:saturation=1.12', 'eq=gamma=1.6:contrast=1.12:saturation=1.1'
CRY, STANDS, BLACK, UNDER, BORDER, FEARED, SNEAK, HOUSES, SPREAD, CHOICE, OUT, LOGO = 10.2, 12.4, 15.6, 18.2, 25.2, 29.6, 33.8, 40.8, 47.0, 54.6, 59.0, 68.8
cut.END = 73.0
cut.SHOTS = [
    ('p01_done', 0, .3, 1, DAY), ('p02_behind', 5.0, .6, 1, DUSK), ('p03_cry', CRY, .2, 1, DAY), ('p04_stands', STANDS, .1, 1, DAY), (None, BLACK, 0, 1, ''),
    ('p05_under', UNDER, .2, 1, DUSK), ('p06_border', BORDER, .3, 1, NIGHT), ('p07_feared', FEARED, .4, 1, DAY), ('p08_sneak', SNEAK, .3, 1, DAY),
    ('p09_village', HOUSES, .5, 1, DEEP), ('p10_spread', SPREAD, .3, 1, DUSK), ('p11_choice', CHOICE, .2, 1, NIGHT), ('p12_out', OUT, .1, 1, NIGHT), (None, LOGO, 0, 1, ''),
]
# line, where its first word is heard, volume, how clear she is (0 many mouths … 1 one near mouth), seconds of speech, words on the screen
LINES = [
    ('done', 1.0, 1.2, 0, 2.8, ['Ты прошёл весь путь.', 'И выбрал свет.']), ('show', 6.9, 1.2, 0, 2.8, ['А хочешь, я покажу,', 'что было на самом деле?']),
    ('never', CRY + .35, 1.7, None, 1.4, ['НЕ ПОЗВОЛЮ!']),
    ('always', UNDER + .4, 1.2, .2, 6.3, ['Я всегда была рядом.', 'Под камнями.|Под деревьями.', 'И никогда|не трогала добрых.']),
    ('border', BORDER + .4, 1.2, .35, 3.5, ['Моим теням туда нельзя.', 'А ты пройдёшь.']), ('feared', FEARED + .4, 1.2, .5, 3.4, ['Тебя боятся.', 'И слушать не станут.']),
    ('steal', SNEAK + .4, 1.2, .6, 1.8, ['Значит, бери молча.']), ('village', HOUSES + .5, 1.2, .7, 4.0, ['А тени построят дом.', 'Из того, что ты принёс.']),
    ('spread', SPREAD + 1.6, 1.35, .85, 3.7, ['Чем больше у меня земли,', 'тем яснее мой голос.']), ('choice', CHOICE + .5, 1.2, .95, 3.3, ['Можно остаться добрым.', 'А можно сорваться.']),
    ('out', OUT + 7.0, 1.3, 1, 2.3, ['Вот теперь', 'ты меня слышишь.']),
]
cut.FLASHES = [(CRY + .45, .5, .4), (STANDS + .2, .5, .35)]
FOLK = 'entity/folk/'
cut.SOUND = [
    ('core/hum', 0, .3, 5.0), ('dark/spread1', 3.4, .6, 0), ('dark/spread2', 5.4, .7, 0), ('core/hurt', CRY + .1, .9, 0), ('core/ignite_done', CRY + .5, .4, 0), ('core/hurt', CRY + 1.2, .7, 0), ('dark/spread3', STANDS + 2.4, .8, 0),
    ('ambient/crickets', UNDER, .3, 7.0), ('dark/spread1', UNDER + 1.5, .35, 0), ('entity/woolback/voice1', UNDER + 5.2, .5, 0),
    ('wall/pulse', BORDER + .3, .6, 0), ('dark/burn1', BORDER + 2.0, .4, 0), ('ambient/wind', BORDER, .3, 4.4),
    (FOLK + 'upset0_1', FEARED + .9, .7, 0), (FOLK + 'upset3_2', FEARED + 1.3, .6, 0), (FOLK + 'upset4_1', FEARED + 1.5, .6, 0), (FOLK + 'upset2_1', FEARED + 2.4, .8, 0),
    ('ambient/crickets', SNEAK, .35, 3.7), (FOLK + 'talk4_1', SNEAK + 1.9, .4, 0), (FOLK + 'upset4_2', SNEAK + 4.0, 1.0, 0), (FOLK + 'upset0_1', SNEAK + 5.0, .7, 0),
    ('ambient/dark', HOUSES, .3, 6.2), ('dark/spread2', SPREAD + .4, .8, 0), ('dark/spread3', SPREAD + 2.4, .5, 0), ('player/heartbeat', CHOICE + .3, .6, 0), (FOLK + 'upset2_1', CHOICE + 1.6, .4, 0),
    ('core/hurt', OUT + .5, .4, 0), ('ambient/wind', OUT + 5, .35, 6),
]


def words(lines, warm=False):
    """What she says, below the middle, where the buttons of the apps do not reach."""
    size = 92 if warm else 58
    font = ImageFont.truetype(SERIF, size)
    out, mask = Image.new('RGBA', (W, H)), Image.new('L', (W, H))
    y = 1390 - (len(lines) - 1) * size * 1.3
    spots = [((W - 60) / 2 if not warm else W / 2, y + i * size * 1.3, s) for i, s in enumerate(lines)]
    d = ImageDraw.Draw(mask)
    for x, yy, s in spots:
        d.text((x, yy), s, font=font, fill=255, anchor='ms', stroke_width=10, stroke_fill=255)
    small = mask.resize((W // 4, H // 4)).filter(ImageFilter.GaussianBlur(4)).resize((W, H))
    back = Image.new('RGBA', (W, H), (60, 8, 4) if warm else (6, 3, 14))
    back.putalpha(small.point(lambda v: min(225, int(v * 1.5))))
    out.alpha_composite(back)
    d = ImageDraw.Draw(out)
    for x, yy, s in spots:
        d.text((x, yy), s, font=font, fill=(255, 214, 130) if warm else (226, 222, 250), anchor='ms')
    return out


def eye(k, alarm=False):
    """How well one is seen: the lids open with k, the ring round it fills."""
    big = 4
    w, h = 300 * big, 190 * big
    im = Image.new('RGBA', (w, h))
    d = ImageDraw.Draw(im)
    main = (255, 74, 40, 255) if alarm else (255, 206, 120, 255) if k > .5 else (214, 210, 236, 255)
    cx, cy, half, lid = w / 2, h / 2, 118 * big, max(5, 62 * k) * big
    import math
    up = [(cx - half + 2 * half * i / 60, cy - lid * math.sin(math.pi * i / 60)) for i in range(61)]
    low = [(cx + half - 2 * half * i / 60, cy + lid * math.sin(math.pi * i / 60)) for i in range(61)]
    d.polygon(up + low, fill=(14, 8, 20, 215))
    if k > .15:
        r = min(lid * .82, 40 * big)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=main)
        d.ellipse((cx - r * .42, cy - r * .8, cx + r * .42, cy + r * .8), fill=(10, 4, 12, 255))
    d.line(up + low + [up[0]], fill=main, width=7 * big, joint='curve')
    im = im.resize((300, 190), Image.LANCZOS)
    out = Image.new('RGBA', (W, H))
    glow = Image.new('RGBA', (W, H), main[:3] + (0,))
    a = Image.new('L', (W, H))
    a.paste(im.getchannel('A'), (W // 2 - 150, 420))
    glow.putalpha(a.filter(ImageFilter.GaussianBlur(16)).point(lambda v: int(v * .5)))
    # the Core stands right behind it
    plate = Image.new('L', (W, H))
    ImageDraw.Draw(plate).rounded_rectangle((W // 2 - 165, 425, W // 2 + 165, 605), 60, fill=190)
    dark = Image.new('RGBA', (W, H), (10, 5, 14))
    dark.putalpha(plate.filter(ImageFilter.GaussianBlur(14)))
    out.alpha_composite(dark)
    out.alpha_composite(glow)
    out.alpha_composite(im, (W // 2 - 150, 420))
    return out


SHOWN = [(f'say_{n}', at, at + long + .25, .12) for n, at, _, _, long, _ in LINES if n != 'always']
a = UNDER + .4
SHOWN += [('always0', a, a + 1.75, .1), ('always1', a + 1.8, a + 4.0, .1), ('always2', a + 4.05, a + 6.6, .1)]
EYES = [('eye0', 0, 1.3, .06), ('eye1', 1.3, 2.4, .34), ('eye2', 2.4, 3.3, .55), ('eye3', 3.3, 3.95, .75), ('eye4', 3.95, 6.9, 1)]
cut.TITLES = [
    ('act', BLACK + .5, UNDER - .15, .3), ('sneak', SNEAK + .2, SNEAK + 2.6, .15), ('shades', HOUSES + .2, SPREAD - .3, .15), ('land', SPREAD + .5, CHOICE - .3, .15), ('choice', CHOICE + .2, OUT - .2, .15),
    *[(n, SNEAK + x, SNEAK + y, .04) for n, x, y, _ in EYES], *SHOWN, ('logo', LOGO + .2, cut.END - .1, .4), ('idea', LOGO + 1.0, cut.END - .1, .4),
]


def pictures():
    said = {f'say_{n}': words(t, n == 'never') for n, *_, t in LINES}
    always = next(t for n, *_, t in LINES if n == 'always')
    return {
        **said, **{f'always{i}': words(s.split('|')) for i, s in enumerate(always)}, **{n: eye(k, n == 'eye4') for n, _, _, k in EYES},
        'act': title(['АКТ 1'], 170, 860, 'глазами Тьмы', colours=COLD), 'sneak': title(['КРАДИСЬ'], 104, 370, colours=COLD), 'shades': title(['КОМАНДУЙ', 'ТЕНЯМИ'], 100, 330, colours=COLD),
        'land': title(['ЗАБИРАЙ', 'ЗЕМЛЮ'], 104, 330, colours=COLD), 'choice': title(['РЕШАЙ САМ'], 104, 370, colours=COLD),
        'logo': title(['УГАСШИЙ', 'МИР'], 126, 760, 'акт 1', colours=COLD), 'idea': title(['ЭТО ИДЕЯ, ВПЕРЕДИ РАЗРАБОТКА'], 46, 1180, colours=COLD, track=3),
    }


cut.PICTURES = pictures


def voices(out, logs):
    import numpy as np
    from synth import SR, env, finish, reverb, save
    from voice_fx import core, darkness, fit, level, load, umbra
    from voice_import import raw_lines
    out = pathlib.Path(out)
    out.mkdir(parents=True, exist_ok=True)
    clear = {n: k for n, _, _, k, _, _ in LINES}
    lead = round(.9 * SR)
    for key, data in raw_lines(logs).items():
        with tempfile.NamedTemporaryFile(suffix='.ogg') as f:
            f.write(base64.b64decode(data))
            f.flush()
            k = clear[key]
            if k is None:
                x = np.concatenate([np.zeros((lead, 2)), core(f.name)])
            else:
                x, near = darkness(f.name), umbra(f.name)
                dry = level(load(f.name, -1.0), .7)
                dry = reverb(np.stack([dry, dry], 1), 1.0, .06, 5000)
                near, dry = (np.concatenate([np.zeros((lead, 2)), y]) for y in (near, dry))
                n = max(map(len, (x, near, dry)))
                x, near, dry = (np.pad(y, ((0, n - len(y)), (0, 0))) for y in (x, near, dry))
                x, near, dry = (y / np.sqrt(np.mean(y[lead:lead + SR * 2] ** 2)) for y in (x, near, dry))
                # from many mouths to her own, and in the last lines to one that is quite near
                a, b, c = (1 - k * 2, k * 2, 0) if k < .5 else (0, 2 - 2 * k, 2 * k - 1)
                x = a ** .5 * x + b ** .5 * near + c ** .5 * dry
        save(str(out / f'{key}.ogg'), finish(x * env(len(x) / SR, .005, .5)[:, None], .85), 4)
        print(key, round(len(x) / SR, 1))


if __name__ == '__main__':
    argv = sys.argv[1:]
    if argv[0] == 'voices':
        voices(argv[1], argv[2:])
        sys.exit()
    folder = argv.pop(2)
    cut.VOICES = [(f'{folder}/{n}.ogg', max(0, at - .9), v, 1) for n, at, v, *_ in LINES]
    still = argv.index('--at') if '--at' in argv else None
    cut.main(*argv[:3], at=argv[still + 1] if still else None)
