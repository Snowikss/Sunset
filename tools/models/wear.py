"""Slot icons of the things the small light wears, made from their own shapes (client/model/WispWear.java).

Run: tools/preview/run.sh <folder> wear_icons, then python3 tools/models/wear.py <folder>."""
import os, sys
import numpy as np
from PIL import Image
from lanterns import save_icon, shrink

for name in ('wisp_scarf', 'wisp_crown', 'wisp_goggles', 'wisp_snuffer', 'ember_mitt'):
    if not os.path.exists(os.path.join(sys.argv[1], name + '.png')):
        continue                              # the mitt is drawn by tools/preview/icons.sh, the rest by run.sh
    i = Image.open(os.path.join(sys.argv[1], name + '.png')).convert('RGBA')
    i = i.crop(i.getbbox())
    k = 30 * 16 / max(i.size)                 # a pixel is left for the outline on each side
    i = i.resize((round(i.width * k), round(i.height * k)), Image.NEAREST)
    o = Image.new('RGBA', (512, 512))
    o.paste(i, ((512 - i.width) // 2, (512 - i.height) // 2))
    save_icon(name, *shrink(np.asarray(o), (34, 18, 16)))
