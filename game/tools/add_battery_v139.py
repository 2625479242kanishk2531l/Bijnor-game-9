#!/usr/bin/env python3
"""v139: BATTERY (cooling tower) + pylons + concrete wall, from the reference video. Run ONCE on the v138 houses.bin (1137 blocks); it stops by itself if the battery is already in.
Appends to houses.bin (BJH1 blocks with nV=0 + BJI1 templates + instances) and roofs.bin (one raster per new block) so the Kotlin loader needs NO change.
Run from the project root:  python3 tools/add_battery_v139.py   then  python3 tools/sync_manifest.py"""
import struct, math, sys, os
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
sys.path.insert(0, os.path.join(HERE, 'houses'))
import mapio

DST_H = os.path.join(ROOT, 'app/src/main/assets/models/houses/houses.bin'); DST_R = os.path.join(ROOT, 'app/src/main/assets/models/houses/roofs.bin')
MAP = os.path.join(ROOT, 'app/src/main/assets/maps/bijnor.bin')
# v140: no big backup copies in the project any more (they added ~3 MB to the zip): the script reads the CURRENT files and refuses to run twice.
SRC_H = DST_H; SRC_R = DST_R

# ---------------------------------------------------------------- mesh helpers (same vertex layout as the game: pos3 nor3 uv2 col3)
class M:
    def __init__(s): s.V = []; s.I = []
    def quad(s, p, n, c):
        b = len(s.V)
        for (x, y, z) in p: s.V.append([x, y, z, n[0], n[1], n[2], 0.0, 0.0, c[0], c[1], c[2]])
        s.I += [b, b + 1, b + 2, b, b + 2, b + 3]
    def box(s, x0, x1, y0, y1, z0, z1, c):
        s.quad([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], (0, 0, 1), c)
        s.quad([(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], (0, 0, -1), c)
        s.quad([(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], (1, 0, 0), c)
        s.quad([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], (-1, 0, 0), c)
        s.quad([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0), tuple(min(1, v * 1.12) for v in c))
    def beam(s, a, b, w, c):
        """thin square beam from a to b (3D points)"""
        d = np.array(b, float) - np.array(a, float); L = np.linalg.norm(d)
        if L < 1e-6: return
        d /= L
        up = np.array([0, 1, 0.0]) if abs(d[1]) < 0.9 else np.array([1, 0, 0.0])
        u = np.cross(d, up); u /= np.linalg.norm(u); v = np.cross(d, u)
        h = w / 2
        P = [np.array(a) + (-u - v) * h, np.array(a) + (u - v) * h, np.array(a) + (u + v) * h, np.array(a) + (-u + v) * h]
        Q = [np.array(b) + (-u - v) * h, np.array(b) + (u - v) * h, np.array(b) + (u + v) * h, np.array(b) + (-u + v) * h]
        nm = [-v, u, v, -u]
        for i in range(4):
            j = (i + 1) % 4
            s.quad([P[i], P[j], Q[j], Q[i]], tuple(nm[i]) if True else (0, 1, 0), c)
    def arr(s):
        return np.array(s.V, np.float32).reshape(-1, 11), np.array(s.I, np.int32)

def hsh(a, b=0):
    x = math.sin(a * 12.9898 + b * 78.233) * 43758.5453; return x - math.floor(x)

# ---------------------------------------------------------------- 1) the BATTERY: slate-grey hyperbolic cooling tower
TW_H = 42.0; TW_RW = 9.2; TW_YW = 31.0; TW_C = 30.0
def tw_r(y): return TW_RW * math.sqrt(1 + ((y - TW_YW) / TW_C) ** 2)
def build_tower():
    m = M(); SEG = 44; RINGS = 21
    ys = [-8.0 + 0.0] + [TW_H * i / (RINGS - 1) for i in range(RINGS)]       # skirt goes 8 m underground (hides slope)
    base = (0.47, 0.49, 0.53)
    for r in range(len(ys) - 1):
        y0, y1 = ys[r], ys[r + 1]
        r0 = tw_r(max(y0, 0)); r1 = tw_r(y1)
        for i in range(SEG):
            a0 = 6.2832 * i / SEG; a1 = 6.2832 * (i + 1) / SEG; am = (a0 + a1) / 2
            # weathering: vertical rain streaks + horizontal shuttering seams + dark base + lighter rim
            st = 0.82 + 0.26 * hsh(i * 3.1, 1.0) + 0.12 * math.sin(i * 1.7 + r)
            seam = 0.90 if (r % 3 == 0) else 1.0
            low = 0.72 + 0.28 * min(1.0, max(y0, 0) / 9.0)
            rim = 1.12 if y1 >= TW_H - 0.1 else 1.0
            k = st * seam * low * rim
            col = (min(1, base[0] * k), min(1, base[1] * k), min(1, base[2] * k * 1.02))
            p0 = (r0 * math.cos(a0), y0, r0 * math.sin(a0)); p1 = (r0 * math.cos(a1), y0, r0 * math.sin(a1))
            q1 = (r1 * math.cos(a1), y1, r1 * math.sin(a1)); q0 = (r1 * math.cos(a0), y1, r1 * math.sin(a0))
            # outward normal with the hyperbola slope
            slope = (r1 - r0) / max(y1 - y0, 1e-3); nl = math.sqrt(1 + slope * slope)
            nn = (math.cos(am) / nl, -slope / nl, math.sin(am) / nl)
            m.quad([p0, q0, q1, p1], nn, col)   # winding: seen from outside
    # inside of the shell (dark), a top rim ring and a dark base band (the open cooling area at the foot)
    for i in range(SEG):
        a0 = 6.2832 * i / SEG; a1 = 6.2832 * (i + 1) / SEG; am = (a0 + a1) / 2
        ro = tw_r(TW_H); rin = ro - 0.9
        m.quad([(ro * math.cos(a0), TW_H, ro * math.sin(a0)), (ro * math.cos(a1), TW_H, ro * math.sin(a1)),
                (rin * math.cos(a1), TW_H, rin * math.sin(a1)), (rin * math.cos(a0), TW_H, rin * math.sin(a0))], (0, 1, 0), (0.55, 0.57, 0.60))
        m.quad([(rin * math.cos(a1), TW_H, rin * math.sin(a1)), (rin * math.cos(a0), TW_H, rin * math.sin(a0)),
                (rin * math.cos(a0), TW_H - 14, rin * math.sin(a0)), (rin * math.cos(a1), TW_H - 14, rin * math.sin(a1))], (-math.cos(am), 0, -math.sin(am)), (0.20, 0.21, 0.23))
        # dark inlet openings round the foot (every 4th segment)
        if i % 4 == 1:
            rr = tw_r(0) + 0.06
            m.quad([(rr * math.cos(a0 + 0.02), 0.0, rr * math.sin(a0 + 0.02)), (rr * math.cos(a1 - 0.02), 0.0, rr * math.sin(a1 - 0.02)),
                    (rr * math.cos(a1 - 0.02), 3.6, rr * math.sin(a1 - 0.02)), (rr * math.cos(a0 + 0.02), 3.6, rr * math.sin(a0 + 0.02))],
                   (math.cos(am), 0, math.sin(am)), (0.07, 0.07, 0.08))
    # concrete apron ring (flat, a little above the ground, hides the terrain edge)
    ra = tw_r(0) + 5.0; rb = tw_r(0)
    for i in range(SEG):
        a0 = 6.2832 * i / SEG; a1 = 6.2832 * (i + 1) / SEG
        m.quad([(rb * math.cos(a0), 0.12, rb * math.sin(a0)), (rb * math.cos(a1), 0.12, rb * math.sin(a1)),
                (ra * math.cos(a1), 0.12, ra * math.sin(a1)), (ra * math.cos(a0), 0.12, ra * math.sin(a0))], (0, 1, 0), (0.47, 0.46, 0.43))
    return m.arr()

# ---------------------------------------------------------------- 2) lattice pylon (high-tension tower), 30 m
def build_pylon():
    m = M(); H = 30.0; steel = (0.23, 0.24, 0.26)
    def half(y): return 3.4 - 2.6 * min(1, y / 20.0) if y < 20 else 0.8 - 0.2 * (y - 20) / 10
    levels = [0, 5, 10, 15, 20, 25, 30]
    for (sx, sz) in [(-1, -1), (1, -1), (1, 1), (-1, 1)]:
        for a, b in zip(levels[:-1], levels[1:]):
            m.beam((sx * half(a), a - (6 if a == 0 else 0), sz * half(a)), (sx * half(b), b, sz * half(b)), 0.34, steel)
    for a, b in zip(levels[:-1], levels[1:]):
        ha, hb = half(a), half(b)
        for (c0, c1) in [((-1, -1), (1, -1)), ((1, -1), (1, 1)), ((1, 1), (-1, 1)), ((-1, 1), (-1, -1))]:
            m.beam((c0[0] * ha, a, c0[1] * ha), (c1[0] * hb, b, c1[1] * hb), 0.16, steel)
            m.beam((c1[0] * ha, a, c1[1] * ha), (c0[0] * hb, b, c0[1] * hb), 0.16, steel)
            m.beam((c0[0] * hb, b, c0[1] * hb), (c1[0] * hb, b, c1[1] * hb), 0.2, steel)
    for yy, ln in [(22.5, 7.0), (26.5, 5.5), (29.5, 4.0)]:      # cross arms (along z) + insulators
        m.beam((0, yy, -ln), (0, yy, ln), 0.3, steel)
        for s in (-1, 1):
            m.beam((0, yy - 0.7, s * ln * 0.55), (0, yy, s * ln), 0.14, steel)
            m.beam((0, yy, s * ln), (0, yy - 1.4, s * ln), 0.24, (0.58, 0.62, 0.55))
    return m.arr()

# ---------------------------------------------------------------- 3) concrete wall with railing (40 m long, 3.4 m high)
WL = 40.0; WH = 3.4
def build_wall():
    m = M(); conc = (0.50, 0.49, 0.45)
    for i in range(int(WL // 5)):
        x0 = -WL / 2 + i * 5.0; k = 0.92 + 0.12 * hsh(i, 5.0)
        m.box(x0, x0 + 4.95, -3.0, WH, -0.35, 0.35, (conc[0] * k, conc[1] * k, conc[2] * k))   # panels, 5 cm joints
    m.box(-WL / 2, WL / 2, WH, WH + 0.22, -0.45, 0.45, (0.43, 0.42, 0.39))                       # cap
    for i in range(int(WL // 2.5) + 1):                                                           # railing posts + rails
        x = -WL / 2 + i * 2.5
        m.box(x - 0.04, x + 0.04, WH + 0.22, WH + 1.2, 0.34, 0.42, (0.28, 0.29, 0.30))
    m.box(-WL / 2, WL / 2, WH + 1.1, WH + 1.17, 0.34, 0.42, (0.28, 0.29, 0.30))
    m.box(-WL / 2, WL / 2, WH + 0.65, WH + 0.7, 0.34, 0.42, (0.28, 0.29, 0.30))
    return m.arr()

# ---------------------------------------------------------------- placing
def face_xz(face, x, z):
    return [(x, z), (z, -x), (-x, -z), (-z, x)][face]

def main():
    b = open(SRC_H, 'rb').read(); nh, = struct.unpack_from('<i', b, 4); o = 8
    if nh != 1137: sys.exit('houses.bin has %d blocks (v138 = 1137): the battery is already added or the file is different - nothing changed' % nh)
    blocks = []
    for h in range(nh):
        s = o; o += 28; nv, ni, nb, ns, nl = struct.unpack_from('<5i', b, o + 0); o += 20
        o += nv * 44 + ni * 4 + nb * 24 + ns * 72 + nl * 12; blocks.append(b[s:o])
    assert b[o:o + 4] == b'BJD1'; nd, = struct.unpack_from('<i', b, o + 4); dyn = b[o:o + 8 + nd * 64]; o += 8 + nd * 64
    assert b[o:o + 4] == b'BJI1'; nt, = struct.unpack_from('<i', b, o + 4); o += 8; tpl_bytes = b[o - 0:o]
    t0 = o
    for t in range(nt):
        nv, ni = struct.unpack_from('<2i', b, o); o += 8 + nv * 44 + ni * 4
    tpl_raw = b[t0:o]; nn, = struct.unpack_from('<i', b, o); inst_raw = b[o + 4:o + 4 + nn * 24]; o += 4 + nn * 24
    assert o == len(b)

    mp = mapio.read_bin(MAP); gh = mp['gh']; n = mp['n']; cell = mp['cell']; x0 = mp['x0']
    def hgt(x, z): return float(gh[int(round((z - x0) / cell)), int(round((x - x0) / cell))])
    def ground(x, z, r):
        v = [hgt(x + r * math.cos(a), z + r * math.sin(a)) for a in np.linspace(0, 6.28, 16, endpoint=False)] + [hgt(x, z)]
        return max(v)

    TX, TZ = -25.0, -520.0           # the battery: ~520 m from the spawn, flat hill-top (checked with the height grid)
    tower = build_tower(); pylon = build_pylon(); wall = build_wall()
    tpls = [tower, pylon, wall]
    base_t = len(struct.unpack_from('<i', b, 4 + 0 * 0 + 0 * 0)) if False else nt   # first new template index
    new_blocks = []; new_insts = []; roofs_new = []; log = []

    def add(tid, face, x, z, boxes, rad, footprint, y=None, roofcells=None, name=''):
        yy = ground(x, z, rad * 0.8) if y is None else y
        B = []
        for (bx0, bx1, by0, by1, bz0, bz1) in boxes:      # boxes given in LOCAL coords (before the face turn), y relative to yy
            c = [face_xz(face, bx0, bz0), face_xz(face, bx1, bz1)]
            B.append((x + min(c[0][0], c[1][0]), x + max(c[0][0], c[1][0]), yy + by0, yy + by1, z + min(c[0][1], c[1][1]), z + max(c[0][1], c[1][1])))
        fx = [face_xz(face, px, pz) for px, pz in footprint]
        a0 = x + min(p[0] for p in fx); a1 = x + max(p[0] for p in fx); b0 = z + min(p[1] for p in fx); b1 = z + max(p[1] for p in fx)
        blk = struct.pack('<7f', a0, a1, b0, b1, yy, x, z) + struct.pack('<5i', 0, 0, len(B), 0, 0) + np.array(B, '<f4').tobytes()
        new_blocks.append(blk)
        new_insts.append(struct.pack('<2i4f', nt + tid, face, x, yy, z, rad + 2.0))
        # roof raster (0.5 m cells, grown by 1 m like make_roofs.py): the building's footprint at its height
        ox = a0 - 1.0; oz = b0 - 1.0; w = int(math.ceil((a1 - a0 + 2) / 0.5)); d = int(math.ceil((b1 - b0 + 2) / 0.5))
        ras = np.zeros((d, w), np.uint8)
        for (bx0, bx1, by0, by1, bz0, bz1) in B:
            i0 = int((bx0 - 1.0 - ox) / 0.5); i1 = int((bx1 + 1.0 - ox) / 0.5); k0 = int((bz0 - 1.0 - oz) / 0.5); k1 = int((bz1 + 1.0 - oz) / 0.5)
            ras[max(0, k0):k1 + 1, max(0, i0):i1 + 1] = max(1, min(255, int(round((by1 - yy) * 10))))
        roofs_new.append(struct.pack('<2f2i', ox, oz, w, d) + ras.tobytes())
        log.append('%-8s x=%.1f z=%.1f y0=%.2f face=%d boxes=%d' % (name, x, z, yy, face, len(B)))

    # --- tower: solid core = vertical strips (each strip as wide as the chord at its FAR edge, so you can never stand inside the wall)
    R = tw_r(0) + 0.2; boxes = []; sw = 1.5; xx = -R
    while xx < R - 1e-6:
        xe = min(xx + sw, R); far = max(abs(xx), abs(xe)); half = math.sqrt(max(R * R - far * far, 0.0))
        if half > 0.2: boxes.append((xx, xe, -8.0, TW_H, -half, half))
        xx = xe
    add(0, 0, TX, TZ, boxes, 75.0, [(-R - 5, -R - 5), (R + 5, R + 5)], name='battery')
    # --- two pylons, one each side of the tower
    for (px, pz, face) in [(TX + 55.0, TZ + 10.0, 0), (TX - 52.0, TZ + 22.0, 1)]:
        leg = [(sx * 3.5 - 0.4, sx * 3.5 + 0.4, -6.0, 9.0, sz * 3.5 - 0.4, sz * 3.5 + 0.4) for sx in (-1, 1) for sz in (-1, 1)]
        add(1, face, px, pz, leg, 35.0, [(-4, -4), (4, 4)], name='pylon')
    # --- concrete wall, 38 m south-east of the tower, running east-west; a second piece turns the corner
    add(2, 0, TX + 20.0, TZ + 48.0, [(-WL / 2, WL / 2, -3.0, WH + 0.22, -0.4, 0.4)], WL / 2 + 1.0, [(-WL / 2, -1), (WL / 2, 1)], name='wall')
    add(2, 1, TX + 20.0 + WL / 2 - 0.4 + 0.0, TZ + 48.0 + WL / 2 - 0.4, [(-WL / 2, WL / 2, -3.0, WH + 0.22, -0.4, 0.4)], WL / 2 + 1.0, [(-WL / 2, -1), (WL / 2, 1)], name='wall2')

    out = bytearray(b'BJH1' + struct.pack('<i', nh + len(new_blocks)))
    for blk in blocks: out += blk
    for blk in new_blocks: out += blk
    out += dyn
    out += b'BJI1' + struct.pack('<i', nt + len(tpls)) + tpl_raw
    for V, I in tpls: out += struct.pack('<2i', len(V), len(I)) + V.astype('<f4').tobytes() + I.astype('<i4').tobytes()
    out += struct.pack('<i', nn + len(new_insts)) + inst_raw + b''.join(new_insts)
    open(DST_H, 'wb').write(bytes(out))

    rb = open(SRC_R, 'rb').read(); assert rb[:4] == b'BJR1'; rn, = struct.unpack_from('<i', rb, 4); assert rn == nh, (rn, nh)
    open(DST_R, 'wb').write(b'BJR1' + struct.pack('<i', rn + len(roofs_new)) + rb[8:] + b''.join(roofs_new))
    print('\n'.join(log)); print('houses.bin', len(out), 'bytes; blocks', nh, '->', nh + len(new_blocks), '; templates', nt, '->', nt + len(tpls))
    for nm, (V, I) in zip(['tower', 'pylon', 'wall'], tpls): print(nm, len(V), 'verts', len(I) // 3, 'tris')

main()
