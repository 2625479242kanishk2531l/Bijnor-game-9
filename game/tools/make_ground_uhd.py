#!/usr/bin/env python3
"""v148 ULTRA HD ground: 256 px tile -> 2048 px seamless tile (same colour/contrast, far more detail). Run: python3 tools/make_ground_uhd.py"""
import numpy as np, pathlib
from PIL import Image
A = pathlib.Path(__file__).resolve().parent.parent / 'app/src/main/assets/textures'
src = pathlib.Path(__file__).resolve().parent / 'orig' / 'ground_orig_256.jpg'   # the original 256 px tile
N = 2048
rng = np.random.default_rng(148)
base = Image.open(src).convert('RGB')
# seamless upscale: tile 3x3, resize, crop the centre
t = Image.new('RGB', (768, 768))
for i in range(3):
    for j in range(3): t.paste(base, (i * 256, j * 256))
up = np.asarray(t.resize((768 * 8, 768 * 8), Image.BICUBIC).crop((2048, 2048, 4096, 4096))).astype(np.float32)

def pnoise(beta, seed):
    """periodic (seamless) 1/f^beta noise via FFT, zero mean, unit std"""
    r = np.random.default_rng(seed)
    f = np.fft.fftfreq(N)[:, None] ** 2 + np.fft.fftfreq(N)[None, :] ** 2
    f[0, 0] = 1
    spec = (r.normal(size=(N, N)) + 1j * r.normal(size=(N, N))) / (f ** (beta / 2))
    spec[0, 0] = 0
    x = np.fft.ifft2(spec).real
    return (x / x.std()).astype(np.float32)

lum = np.zeros((N, N), np.float32)
for beta, amp, seed in [(1.0, 5.0, 1), (1.6, 7.0, 2), (2.2, 6.0, 3)]:   # fine -> coarse grain
    lum += amp * pnoise(beta, seed)
# crisp grass-blade / pebble specks (high frequency)
sp = pnoise(0.2, 9); lum += 4.5 * np.clip(sp - 1.2, 0, 3) - 3.0 * np.clip(-sp - 1.4, 0, 3)
tint = pnoise(1.8, 5)[..., None] * np.array([1.8, 2.6, 1.0], np.float32)   # slight green / yellow variation
out = up + lum[..., None] + tint
# keep the original mean (neutral 127 -> shader multiplies by 2.0) and a similar contrast
m0 = np.asarray(base).astype(np.float32).mean((0, 1)); out += (m0 - out.mean((0, 1)))
out = np.clip(out, 0, 255).astype(np.uint8)
Image.fromarray(out).save(A / 'ground.jpg', quality=90, subsampling=0, optimize=True)
print('ground.jpg', N, 'px', (A / 'ground.jpg').stat().st_size, 'bytes', out.mean((0, 1)), out.std((0, 1)))
