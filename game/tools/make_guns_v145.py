#!/usr/bin/env python3
"""v145: one gunshot sound per gun (shot_<id>.wav), built offline from a layered model and written as normal .wav files:
 crack (supersonic snap) + muzzle blast (3 bands, low band lasts longer) + boom (falling-pitch thump + low rumble) + tail (darkening echo)
 + slap-back (reflection from walls/hills) + action clack (bolt / slide / blowback) + metal ring (big pistols).
MP5 keeps the real recording (shot1.wav) and VSS the real suppressed recording (shotS.wav).   Usage: python3 tools/make_guns_v145.py"""
import numpy as np, wave, pathlib
from scipy import signal
OUT = pathlib.Path(__file__).resolve().parent.parent / 'app/src/main/assets/audio/sfx'
SR = 44100
def lp(x, f, o=2): return signal.sosfilt(signal.butter(o, min(f, 20000), 'lp', fs=SR, output='sos'), x)
def hp(x, f, o=2): return signal.sosfilt(signal.butter(o, f, 'hp', fs=SR, output='sos'), x)
def bp(x, a, b, o=2): return signal.sosfilt(signal.butter(o, [a, min(b, 20000)], 'bp', fs=SR, output='sos'), x)

# name: dict(...)   times in ms / s, frequencies in Hz
GUNS = {
 #            crack: hp-corner, tau ms, amp | blast: corner, tau ms, amp | boom: f0->f1, tau s, amp | tail: rt s, amp | slap: delay s, amp | clack: [(t s, fc, amp)] | ring: (f, tau s, amp) | length s | peak
 'ump':    dict(cfc=1800, ct=1.5, ca=0.9, bfc=2500, bt=28, ba=1.0, f0=210, f1=90, bot=0.075, boa=0.95, rt=0.45, ta=0.30, sl=(0.0, 0), ck=[(0.040, 1800, 0.12)], ring=None, L=0.65, pk=0.80, drive=1.7),
 'mp40':   dict(cfc=2300, ct=1.2, ca=0.9, bfc=3000, bt=22, ba=0.95, f0=175, f1=85, bot=0.055, boa=0.55, rt=0.40, ta=0.30, sl=(0.0, 0), ck=[(0.022, 2800, 0.55), (0.031, 2000, 0.35), (0.070, 3400, 0.25)], ring=(1900, 0.05, 0.10), L=0.6, pk=0.78, drive=1.7),
 'vector': dict(cfc=2600, ct=1.0, ca=0.85, bfc=3600, bt=14, ba=0.9, f0=230, f1=115, bot=0.040, boa=0.60, rt=0.28, ta=0.25, sl=(0.0, 0), ck=[(0.018, 3200, 0.25)], ring=None, L=0.42, pk=0.72, drive=1.8),
 'bizon':  dict(cfc=2600, ct=1.1, ca=0.8, bfc=2800, bt=18, ba=0.85, f0=195, f1=110, bot=0.038, boa=0.40, rt=0.34, ta=0.28, sl=(0.0, 0), ck=[(0.030, 2400, 0.20)], ring=None, L=0.48, pk=0.68, drive=1.6),
 'p90':    dict(cfc=3200, ct=0.8, ca=1.0, bfc=5200, bt=10, ba=0.8, f0=270, f1=150, bot=0.030, boa=0.30, rt=0.30, ta=0.22, sl=(0.0, 0), ck=[(0.015, 4200, 0.18)], ring=None, L=0.40, pk=0.70, drive=2.0),
 'm590':   dict(cfc=900, ct=3.0, ca=1.0, bfc=1700, bt=75, ba=1.45, f0=125, f1=45, bot=0.20, boa=1.4, rt=1.30, ta=0.60, sl=(0.14, 0.30), ck=[], ring=None, L=1.7, pk=0.95, drive=1.6),
 'vsk94':  dict(cfc=1700, ct=1.4, ca=0.20, bfc=1300, bt=26, ba=0.65, f0=160, f1=80, bot=0.065, boa=0.50, rt=0.32, ta=0.22, sl=(0.0, 0), ck=[(0.020, 2500, 0.60), (0.030, 1800, 0.35)], ring=None, L=0.55, pk=0.62, drive=1.5),
 'kar98k': dict(cfc=1200, ct=2.5, ca=1.2, bfc=2200, bt=55, ba=1.1, f0=165, f1=65, bot=0.14, boa=1.0, rt=1.20, ta=0.50, sl=(0.16, 0.30), ck=[], ring=None, L=1.5, pk=0.92, drive=1.7),
 'm24':    dict(cfc=1400, ct=2.2, ca=1.15, bfc=2000, bt=48, ba=1.0, f0=150, f1=60, bot=0.13, boa=1.0, rt=1.10, ta=0.48, sl=(0.13, 0.28), ck=[], ring=None, L=1.4, pk=0.90, drive=1.7),
 'awm':    dict(cfc=1000, ct=3.0, ca=1.15, bfc=1700, bt=65, ba=1.25, f0=135, f1=50, bot=0.19, boa=1.25, rt=1.50, ta=0.60, sl=(0.18, 0.34), ck=[], ring=None, L=1.9, pk=0.95, drive=1.7),
 'm82':    dict(cfc=800, ct=4.0, ca=1.1, bfc=1400, bt=90, ba=1.5, f0=100, f1=38, bot=0.28, boa=1.55, rt=1.90, ta=0.70, sl=(0.22, 0.40), ck=[], ring=None, L=2.3, pk=0.95, drive=1.6),
 'm1911':  dict(cfc=1700, ct=1.6, ca=0.95, bfc=2400, bt=30, ba=1.0, f0=190, f1=85, bot=0.080, boa=0.90, rt=0.50, ta=0.32, sl=(0.0, 0), ck=[(0.032, 2200, 0.35), (0.045, 1500, 0.20)], ring=(1250, 0.08, 0.08), L=0.7, pk=0.82, drive=1.7),
 'g18':    dict(cfc=2700, ct=1.0, ca=0.85, bfc=3300, bt=15, ba=0.9, f0=235, f1=120, bot=0.035, boa=0.45, rt=0.28, ta=0.24, sl=(0.0, 0), ck=[(0.017, 3000, 0.22)], ring=None, L=0.40, pk=0.66, drive=1.8),
 'deagle': dict(cfc=1100, ct=2.5, ca=1.2, bfc=1900, bt=55, ba=1.2, f0=140, f1=60, bot=0.15, boa=1.1, rt=0.90, ta=0.45, sl=(0.10, 0.25), ck=[(0.050, 1800, 0.20)], ring=(1100, 0.16, 0.16), L=1.2, pk=0.92, drive=1.7),
}
def shot(name, p, seed):
    R = np.random.RandomState(seed); n = int(p['L'] * SR); t = np.arange(n) / SR
    w = lambda: R.randn(n)
    att = lambda ms: np.minimum(t / (ms / 1000), 1)
    crack = hp(w(), p['cfc'], 3) * np.exp(-t / (p['ct'] / 1000)) * p['ca']
    click = np.zeros(n); click[:6] = [0, 1, -.8, .5, -.3, .1]; click = lp(click, 9000) * p['ca'] * 0.8
    bt = p['bt'] / 1000; bfc = p['bfc']
    blast = (0.9 * lp(w(), bfc * 0.35) * np.exp(-t / (bt * 1.7)) + 1.0 * bp(w(), bfc * 0.3, bfc * 1.3) * np.exp(-t / bt)
             + 0.6 * bp(w(), bfc, 11000) * np.exp(-t / (bt * 0.5))) * att(0.3) * p['ba']
    f = p['f1'] + (p['f0'] - p['f1']) * np.exp(-t / 0.05); ph = 2 * np.pi * np.cumsum(f) / SR
    boom = ((np.sin(ph) + 0.4 * np.sin(2 * ph)) * np.exp(-t / p['bot']) + 1.2 * lp(w(), 220) * np.exp(-t / (p['bot'] * 0.8))) * att(1.0) * p['boa'] * 0.8
    rt = p['rt'] / 6.9
    tail = (0.8 * bp(w(), 80, 600) * np.exp(-t / rt) + 0.5 * bp(w(), 600, 3000) * np.exp(-t / (rt * 0.6)) + 0.2 * hp(w(), 3000) * np.exp(-t / (rt * 0.3))) * p['ta'] * np.minimum(t / 0.02, 1) * 0.7
    body = blast + boom
    slap = np.zeros(n); d, a = p['sl']
    if a > 0:
        sm = R.randn(int(0.012 * SR)) * np.exp(-np.arange(int(0.012 * SR)) / (0.003 * SR))
        s = np.convolve(lp(body, 1800), sm / np.sqrt((sm ** 2).sum()))[:n]; i = int(d * SR); slap[i:] += s[:n - i] * a
    mech = np.zeros(n)
    for tm, fc, a2 in p['ck']:
        i = int(tm * SR); L2 = int(0.05 * SR); tl = np.arange(L2) / SR
        b = (bp(R.randn(L2), fc * 0.7, fc * 1.4) * np.exp(-tl / 0.004) + 0.5 * np.sin(2 * np.pi * fc * 0.8 * tl) * np.exp(-tl / 0.012)) * a2 * 1.5
        mech[i:i + L2] += b[:n - i]
    ring = np.zeros(n)
    if p['ring']:
        rf, rtau, ra = p['ring']; ring = np.sin(2 * np.pi * rf * t) * np.exp(-t / rtau) * att(1.5) * ra
    mix = crack + click + blast + boom + tail + slap + mech + ring
    mix = np.tanh(mix * p['drive']) / np.tanh(p['drive'])
    mix = hp(mix, 25, 1)
    k = int(0.18 * SR); mix[-k:] *= 0.5 * (1 + np.cos(np.linspace(0, np.pi, k)))
    y = signal.resample_poly(mix, 1, 2); y = y / np.abs(y).max() * p['pk']
    pcm = (np.clip(y, -1, 1) * 32767).astype('<i2')
    w_ = wave.open(str(OUT / f'shot_{name}.wav'), 'wb'); w_.setnchannels(1); w_.setsampwidth(2); w_.setframerate(22050); w_.writeframes(pcm.tobytes()); w_.close()
    cen = (np.abs(np.fft.rfft(y)) * np.fft.rfftfreq(len(y), 1 / 22050)).sum() / np.abs(np.fft.rfft(y)).sum()
    print(f'shot_{name}: {len(pcm)/22050:.2f}s peak {p["pk"]} rms {np.sqrt((y**2).mean()):.3f} centroid {cen:.0f} Hz')
if __name__ == '__main__':
    for i, (n, p) in enumerate(GUNS.items()): shot(n, p, 100 + i * 7)
