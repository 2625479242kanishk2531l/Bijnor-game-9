#!/usr/bin/env python3
"""v144: makes win / firework (x3) / wind (synthesised offline, written as normal .wav files) and motor (seamless loop cut from a reference video).
Output: app/src/main/assets/audio/sfx/*.wav  (22050 Hz, mono, 16-bit, plain 44-byte header). Usage: python3 tools/make_sfx_v144.py [plane_audio.wav]"""
import numpy as np, wave, sys, pathlib
from scipy import signal
OUT = pathlib.Path(__file__).resolve().parent.parent / 'app/src/main/assets/audio/sfx'
SR = 44100          # internal rate, written at 22050
def save(name, x, peak=0.88):
    x = x / (np.abs(x).max() + 1e-9) * peak
    y = signal.resample_poly(x, 1, 2); y = y / (np.abs(y).max() + 1e-9) * peak
    pcm = (np.clip(y, -1, 1) * 32767).astype('<i2')
    w = wave.open(str(OUT / (name + '.wav')), 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(22050); w.writeframes(pcm.tobytes()); w.close()
    print(name, round(len(pcm) / 22050, 2), 's')
def t_(d): return np.arange(int(d * SR)) / SR
def lp(x, f, o=2): return signal.sosfilt(signal.butter(o, f, 'lp', fs=SR, output='sos'), x)
def hp(x, f, o=2): return signal.sosfilt(signal.butter(o, f, 'hp', fs=SR, output='sos'), x)
def bp(x, a, b, o=2): return signal.sosfilt(signal.butter(o, [a, b], 'bp', fs=SR, output='sos'), x)
def reverb(x, rt=1.8, wet=0.25, seed=1):
    r = np.random.RandomState(seed); n = int(rt * SR); t = np.arange(n) / SR
    ir = r.randn(n) * np.exp(-6.9 * t / rt); ir = lp(ir, 6000); ir[:int(0.02 * SR)] *= np.linspace(0, 1, int(0.02 * SR))
    ir /= np.sqrt((ir ** 2).sum())
    y = signal.fftconvolve(x, ir)[:len(x) + n // 2]
    x2 = np.pad(x, (0, len(y) - len(x)))
    return x2 * (1 - wet * 0.5) + y * wet * 1.6
def place(buf, x, t0):
    i = int(t0 * SR); e = min(len(buf), i + len(x)); buf[i:e] += x[:e - i]

# ---------------------------------------------------------------- instruments
def brass(f, dur, vel=1.0, rel=0.18):
    t = t_(dur + rel); n = len(t)
    env = np.minimum(t / 0.035, 1) * (0.78 + 0.22 * np.exp(-t / 0.25)); env[t > dur] *= np.exp(-(t[t > dur] - dur) / (rel / 4))
    bright = 0.35 + 0.65 * np.minimum(t / 0.09, 1)
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.2 * t) * np.minimum(t / 0.3, 1)
    y = np.zeros(n)
    for cents, ph in ((-5, 0.0), (0, 1.3), (5, 2.1)):
        ff = f * 2 ** (cents / 1200)
        for h in range(1, 15):
            if ff * h > 9000: break
            y += np.sin(2 * np.pi * ff * h * t * vib + ph * h) * (h ** -0.95) * bright ** ((h - 1) * 0.55)
    y = lp(y, 5200)
    return y * env * vel / 3
def pad(f, dur, vel=1.0):
    t = t_(dur + 0.6); env = np.minimum(t / 0.5, 1); env[t > dur] *= np.exp(-(t[t > dur] - dur) / 0.15)
    y = sum(np.sin(2 * np.pi * f * 2 ** (c / 1200) * t + c) for c in (-7, 0, 7)) + 0.4 * sum(np.sin(4 * np.pi * f * 2 ** (c / 1200) * t) for c in (-5, 6))
    return y * env * vel / 5
def timpani(f, vel=1.0, dur=1.2):
    t = t_(dur); fr = f * (1 + 0.6 * np.exp(-t / 0.035))
    ph = 2 * np.pi * np.cumsum(fr) / SR
    y = np.sin(ph) * np.exp(-t / 0.42) + 0.5 * np.sin(1.5 * ph) * np.exp(-t / 0.2) + 0.25 * np.sin(2.1 * ph) * np.exp(-t / 0.12)
    k = lp(np.random.RandomState(3).randn(len(t)), 900) * np.exp(-t / 0.02) * 1.5
    return (y + k) * vel
def cymbal(dur=2.2, vel=1.0, seed=5):
    t = t_(dur); n = np.random.RandomState(seed).randn(len(t))
    n = bp(n, 3000, 15000, 2) * (np.minimum(t / 0.004, 1) * (0.7 * np.exp(-t / 0.9) + 0.3 * np.exp(-t / 0.18)))
    return n * vel * 0.5
def swell(dur=0.45, vel=1.0):
    t = t_(dur); n = bp(np.random.RandomState(9).randn(len(t)), 3500, 14000) * (t / dur) ** 2.2
    return n * vel * 0.35
def bell(f, vel=1.0, dur=1.4):
    t = t_(dur); y = np.zeros(len(t))
    for r, a, d in ((1, 1, 0.9), (2.76, 0.5, 0.5), (5.4, 0.25, 0.3), (8.9, 0.12, 0.18)):
        if f * r < 10000: y += a * np.sin(2 * np.pi * f * r * t) * np.exp(-t / d)
    return y * np.minimum(t / 0.002, 1) * vel * 0.3

# ---------------------------------------------------------------- WIN: a real fanfare (about 4.8 s)
def make_win():
    N = {'C2': 65.41, 'G2': 98.0, 'C3': 130.81, 'G3': 196.0, 'C4': 261.63, 'E4': 329.63, 'G4': 392.0, 'B4': 493.88, 'C5': 523.25, 'D5': 587.33, 'E5': 659.25,
         'G5': 783.99, 'C6': 1046.5, 'E6': 1318.5, 'G6': 1568.0, 'C7': 2093.0, 'E7': 2637.0}
    b = np.zeros(int(6.0 * SR))
    place(b, timpani(N['G2'], 1.0), 0.0); place(b, timpani(N['C3'], 0.9), 0.16)
    for i, tt in enumerate((0.0, 0.16, 0.32)):      # da da da ...
        place(b, brass(N['G4'], 0.12, 0.85), tt); place(b, brass(N['C4'], 0.12, 0.5), tt)
    place(b, brass(N['C5'], 0.52, 1.0), 0.48); place(b, brass(N['E5'], 0.52, 0.7), 0.48); place(b, brass(N['G4'], 0.52, 0.6), 0.48)  # ... DAAA
    place(b, timpani(N['C3'], 0.8), 0.48)
    for tt in (0.98, 1.14, 1.30):                   # second phrase, one step higher
        place(b, brass(N['E5'], 0.12, 0.9), tt); place(b, brass(N['G4'], 0.12, 0.5), tt)
    place(b, brass(N['G5'], 0.55, 1.0), 1.46); place(b, brass(N['C5'], 0.55, 0.75), 1.46); place(b, brass(N['E5'], 0.55, 0.7), 1.46)
    place(b, timpani(N['G2'], 0.9), 1.46)
    for i, k in enumerate(('G4', 'B4', 'D5', 'G5')):  # run-up
        place(b, brass(N[k], 0.09, 0.8), 2.05 + 0.075 * i)
    place(b, swell(0.5, 1.0), 1.85)
    T = 2.4                                          # the big final chord
    for k, v in (('C4', .8), ('E4', .7), ('G4', .8), ('C5', 1.0), ('E5', .85), ('G5', .9), ('C6', .6)):
        place(b, brass(N[k], 1.7, v, rel=0.5), T)
    for k in ('C4', 'G4', 'E5'): place(b, pad(N[k], 2.6, 0.8), T)
    place(b, np.sin(2 * np.pi * N['C2'] * t_(2.5)) * np.exp(-t_(2.5) / 1.2) * 0.9, T)
    for i, tt in enumerate((0, 0.11, 0.22, 0.33)): place(b, timpani(N['C3'], 1.0 - 0.1 * i, 1.0), T + tt)
    place(b, cymbal(2.6, 1.0), T)
    for i, k in enumerate(('C6', 'E6', 'G6', 'C7', 'E7', 'C7')): place(b, bell(N[k], 0.9 - 0.08 * i), T + 0.05 + 0.07 * i)
    b = b[:int(5.4 * SR)]
    b = reverb(b, 1.9, 0.28)
    b = b / np.abs(b).max(); k = 0.7; b = np.where(np.abs(b) > k, np.sign(b) * (k + (1 - k) * np.tanh((np.abs(b) - k) / (1 - k))), b)
    n = int(0.25 * SR); b = b[:int(5.35 * SR)]; b[-n:] *= np.linspace(1, 0, n)
    save('win', b)

# ---------------------------------------------------------------- FIREWORK burst (3 variants): thump + boom + crackle
def make_firework(name, seed, f0, crack):
    r = np.random.RandomState(seed); d = 1.8; t = t_(d); y = np.zeros(len(t))
    ph = 2 * np.pi * np.cumsum(f0 * (1 + 1.2 * np.exp(-t / 0.05))) / SR
    y += np.sin(ph) * np.exp(-t / 0.22) * 1.0                                     # low thump
    boom = lp(r.randn(len(t)), 700) * np.exp(-t / 0.30) * 1.6                    # boom body
    snap = hp(r.randn(len(t)), 2500) * np.exp(-t / 0.045) * 0.8                   # sharp burst crack
    y += boom + snap
    sh = bp(r.randn(len(t)), 4000, 12000) * np.exp(-t / 0.55) * (1 - np.exp(-t / 0.02)) * 0.28   # glitter shimmer
    y += sh
    for _ in range(crack):                                                        # crackle: many tiny pops
        tt = 0.05 + (r.rand() ** 1.5) * 1.45; i = int(tt * SR); L = int(0.004 * SR * (1 + r.rand() * 2))
        pop = r.randn(L) * np.exp(-np.arange(L) / (L / 4)) * (0.15 + 0.45 * r.rand()) * (1 - tt / 1.9)
        y[i:i + L] += hp(np.pad(pop, (0, 64)), 1500)[:L]
    y = reverb(y, 0.9, 0.22, seed)
    n = int(0.35 * SR); y = y[:int(1.7 * SR)]; y[-n:] *= np.linspace(1, 0, n)
    y = y / np.abs(y).max(); k = 0.7; y = np.where(np.abs(y) > k, np.sign(y) * (k + (1 - k) * np.tanh((np.abs(y) - k) / (1 - k))), y); save(name, y, 0.85)

# ---------------------------------------------------------------- WIND loop (8 s, built circularly -> perfectly seamless)
def make_wind(seed=11, T=8.0):
    r = np.random.RandomState(seed); n = int(T * SR); f = np.fft.rfftfreq(n, 1 / SR); ff = np.maximum(f, 1.0)
    def band(shape):
        X = np.fft.rfft(r.randn(n)) * shape; X[0] = 0; return np.fft.irfft(X, n)
    rumble = band(1 / (1 + (ff / 160) ** 3))                                         # deep air pressure
    body = band(np.exp(-0.5 * (np.log2(ff / 550) / 1.3) ** 2))                        # main rushing
    air = band(np.exp(-0.5 * (np.log2(ff / 2600) / 1.1) ** 2) * (ff / 2600) ** 0.2)   # hiss / whistle part
    for x in (rumble, body, air): x /= x.std()
    tt = np.arange(n) / n
    def lfo(cycles, seed2):
        rr = np.random.RandomState(seed2); g = np.zeros(n)
        for k in cycles: g += rr.uniform(0.5, 1) * np.sin(2 * np.pi * (k * tt + rr.rand()))
        return g / np.abs(g).max()
    gust = lfo((1, 2, 3, 5, 8), 21); gust = (gust + 1) / 2                             # 0..1, loops exactly
    flutter = np.fft.irfft(np.fft.rfft(r.randn(n)) * (np.abs(f) < 9) * (f > 0.5), n); flutter /= np.abs(flutter).max()
    amp = 0.45 + 0.55 * gust ** 1.3 + 0.12 * flutter
    out = rumble * (0.55 + 0.3 * gust) + body * (0.5 + 0.8 * gust) + air * (0.12 + 0.55 * gust ** 1.6)
    out *= amp
    return_to_zero = out - out.mean()
    save('wind', return_to_zero, 0.85)

# ---------------------------------------------------------------- MOTOR loop from the plane video: one repeat, steady part, equal-power seam
def make_motor(src):
    w = wave.open(src); x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(float) / 32768; sr = w.getframerate()
    assert sr == 22050
    x = signal.resample_poly(x, 2, 1)                     # to 44100
    a0 = int(20.5 * SR); seg = x[a0:a0 + int(16 * SR)]       # steady middle of the second repeat
    X = int(1.5 * SR); best = None
    lowx = lp(seg, 300)
    for L in range(int(8.0 * SR), int(10.5 * SR), 441):
        c = np.corrcoef(lowx[:X], lowx[L:L + X])[0, 1]
        if best is None or c > best[0]: best = (c, L)
    c, L = best; print('motor loop', L / SR, 's  seam corr', round(c, 2))
    s = seg[:L + X].copy(); wi = np.sin(np.linspace(0, np.pi / 2, X)); wo = np.cos(np.linspace(0, np.pi / 2, X))
    out = s[:L].copy(); out[:X] = s[:X] * wi + s[L:L + X] * wo
    out = hp(out - out.mean(), 40)
    save('motor', out, 0.85)

if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    make_win()
    make_firework('firework', 31, 62, 60); make_firework('firework2', 32, 74, 75); make_firework('firework3', 33, 55, 50)
    make_wind()
    make_motor(sys.argv[1] if len(sys.argv) > 1 else '/tmp/a/44320.wav')
