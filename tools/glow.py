"""Gives a glow to what is bright and full of colour in a take (lamps, tinsel, eyes); snow, dusk and needles stay as they are.
Run: python3 tools/glow.py in.mkv out.mkv [strength]"""
import subprocess
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

W, H = 1080, 1920
src, out, k = sys.argv[1], sys.argv[2], float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
size = ['-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', '30']
a = subprocess.Popen(['ffmpeg', '-v', 'error', '-i', src, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE)
b = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', *size, '-i', '-', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '12', '-pix_fmt', 'yuv420p', out], stdin=subprocess.PIPE)
while len(raw := a.stdout.read(W * H * 3)) == W * H * 3:
    x = np.frombuffer(raw, 'uint8').reshape(H, W, 3)
    s = x.reshape(H // 8, 8, W // 8, 8, 3).astype('float32').mean((1, 3)) / 255
    top, low = s.max(2), s.min(2)
    lamp = s * (np.clip((top - .42) / .2, 0, 1) * np.clip((top - low - .28) / .2, 0, 1))[..., None]
    g = 1.1 * gaussian_filter(lamp, (2.2, 2.2, 0)) + 1.5 * gaussian_filter(lamp, (8, 8, 0))
    g = np.stack([np.asarray(Image.fromarray(g[..., c]).resize((W, H), 2)) for c in range(3)], 2) * k
    f = x.astype('float32') / 255
    b.stdin.write(((1 - (1 - f) * (1 - np.clip(g, 0, .9))) * 255 + .5).astype('uint8').tobytes())
b.stdin.close()
sys.exit(a.wait() or b.wait())
