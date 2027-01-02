"""Cuts the vertical Short about the nameless shade (tools/preview/run.sh OUT short_0_570_1_1, tools/audio/nameless.py), made with tools/teaser_cut.py.
Run: python3 tools/nameless_cut.py frames/ takes/ music.wav out.mp4 [--at 1,5.5]        takes/ is filled from frames/ when it is empty"""
import pathlib
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

import teaser_cut as cut
from farewell_cut import plate
from teaser_cut import COLD, H, ITALIC, W, title

MARK = [0, 75, 198, 345, 570]
B, C, D = (m / 30 for m in MARK[1:4])
cut.END, cut.FADE = 19.0, .01
GRADE = 'eq=gamma=1.1:contrast=1.06:saturation=1.1'
cut.SHOTS = [(f'n{i}', m / 30, 0, 1, GRADE) for i, m in enumerate(MARK[:4])]


def label(text, y=1340):
    """The paper tag that hangs on its neck, with a name on it or without one."""
    font = ImageFont.truetype(ITALIC, 84)
    wide = max(430, round(font.getlength(text)) + 170)
    x0, y0, x1, y1 = W // 2 - wide // 2 + 10, y - 75, W // 2 + wide // 2 + 10, y + 75
    tag = Image.new('RGBA', (W, H))
    d = ImageDraw.Draw(tag)
    d.line([(x0 + 42, y), (x0 - 50, y - 70), (x0 - 130, y - 210)], fill=(150, 116, 66, 255), width=9, joint='curve')
    d.polygon([(x0 + 40, y0), (x1, y0), (x1, y1), (x0 + 40, y1), (x0, y1 - 40), (x0, y0 + 40)], fill=(226, 218, 204, 255), outline=(128, 112, 120, 255), width=5)
    d.ellipse((x0 + 28, y - 15, x0 + 58, y + 15), fill=(60, 48, 70, 255))
    if text:
        d.text(((x0 + 70 + x1) / 2, y - 4), text, font=font, fill=(44, 34, 58, 255), anchor='mm')
    else:
        d.line([(x0 + 110, y + 34), (x1 - 50, y + 34)], fill=(150, 138, 146, 255), width=4)
    out = Image.new('RGBA', (W, H), (8, 4, 16, 0))
    out.putalpha(tag.getchannel('A').filter(ImageFilter.GaussianBlur(14)).point(lambda v: v * 6 // 10))
    out.alpha_composite(tag)
    return out.rotate(3, center=(W // 2, y), resample=Image.BICUBIC)


cut.TITLES = [('none', 0, B - .05, .12), ('t1', B + .08, B + .85, .07), ('t2', B + 1.0, B + 1.78, .07), ('t3', B + 1.93, B + 2.7, .07), ('blank', B + 3.35, C - .02, .07),
              ('found', 9.75, D - .05, .2), ('you', 14.55, 16.1, .1), ('name', 16.4, cut.END, .25)]
cut.PICTURES = lambda: {
    'none': shaded(title(['У НЕГО', 'НЕТ ИМЕНИ'], 116, 340, 'новая тень сборки «Угасший мир»', colours=COLD), 700), 't1': label('Рыскарь'), 't2': label('Прорва'), 't3': label('Плакальщица'), 'blank': label('', 620),
    'found': shaded(title(['ЗАТО ОН НАШЁЛ', 'КУСОЧЕК НОЧИ'], 92, 340, colours=COLD), 620), 'you': plate(['Это тебе.'], 540, 740, (540, 800), 60),
    'name': shaded(title(['КАК ЕГО', 'НАЗОВЁШЬ?'], 120, 340, 'напиши имя в комментариях'), 700),
}
cut.FLASHES = []


def shaded(picture, foot):
    """A soft night behind the letters: the lamps and the door are as bright as they are."""
    out = Image.new('RGBA', (W, H), (10, 5, 22, 0))
    dark = Image.new('L', (W, H))
    ImageDraw.Draw(dark).ellipse((-160, 130, W + 160, foot), fill=150)
    out.putalpha(dark.filter(ImageFilter.GaussianBlur(90)))
    out.alpha_composite(picture)
    return out


cut.SOUND = [('ambient/crickets', 0, .18, 19.0), ('entity/skulker/breath1', B + .1, .35, .8), ('entity/glutton/breath2', B + 1.0, .5, .9), ('entity/weeper/breath1', B + 1.95, .4, .8)]
cut.SOUND = [s for s in cut.SOUND if (cut.SOUNDS / f'{s[0]}.ogg').exists()]


def takes(frames, out):
    """Every shot on its own, with a soft glow round what shines."""
    pathlib.Path(out).mkdir(parents=True, exist_ok=True)
    jobs = []
    for i in range(4):
        graph = "split[a][b];[b]scale=iw/4:-1,curves=all='0/0 0.62/0 1/0.75',gblur=sigma=9,scale=1080:1920[g];[a][g]blend=all_mode=screen:shortest=1,format=yuv420p"
        jobs.append(subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-framerate', '30', '-start_number', str(MARK[i]), '-i', f'{frames}/f%04d.png', '-frames:v', str(MARK[i + 1] - MARK[i]),
                                      '-filter_complex', 'format=gbrp,' + graph, '-c:v', 'libx264', '-crf', '12', '-preset', 'fast', f'{out}/n{i}.mkv']))
    if any(j.wait() for j in jobs):
        sys.exit('takes failed')


if __name__ == '__main__':
    argv = sys.argv[1:]
    still = argv.index('--at') if '--at' in argv else None
    if not (pathlib.Path(argv[1]) / 'n3.mkv').exists():
        takes(argv[0], argv[1])
    cut.main(argv[1], argv[2], argv[3], at=argv[still + 1] if still else None)
