"""3.5: the metro goes round corners: curves, switches, ramps, glass, two tracks and a big depot for the Tunnel Bore. Same
materials and cross-section as the metro (metro.py). Everything is drawn along +z; +x is on the left when you ride that way."""
import sys, math, json, collections; sys.path.insert(0, __file__.rsplit('/', 1)[0])
import numpy as np
from metro import *
GL = 'create:framed_glass'
vox.COL.update({'create:framed_glass': 'bfe4ee', 'biomeswevegone:sakura_log': '6a3a3e', 'cobbled_deepslate': '4d4d50'})
TRK = lambda shape, turn=False: f'railways:track_dark_oak[shape={shape},turn={"true" if turn else "false"},waterlogged=false]'
SAK = 'biomeswevegone:sakura_log[axis=z]'

# ---------------------------------------------------------------- the curves exactly as Create draws them
def handles(e1, e2, a1, a2):
    e1, e2, a1, a2 = [np.array(v, float) for v in (e1, e2, a1, a2)]; a1, a2 = a1 / np.linalg.norm(a1), a2 / np.linalg.norm(a2)
    an = abs((math.atan2(-a2[2], -a2[0]) - math.atan2(a1[2], a1[0]) + 2 * math.pi) % (2 * math.pi)); an = min(an, 2 * math.pi - an)
    d = e2 - e1
    if an < 1e-6:
        t, u = abs(d @ a1), abs(d @ np.array([a1[2], 0, -a1[0]])); lo, hi = min(t, u), max(t, u)
        return hi - lo if lo > 1.2 and 1 < hi / lo < 3 else np.linalg.norm(d) / 3
    r, q = np.array([-a1[2], 0, a1[0]]), np.array([-a2[2], 0, a2[0]]); rcs = r[0] * q[2] - r[2] * q[0]      # where the two normals meet
    return abs((d[0] * r[2] - d[2] * r[0]) / rcs) * 4 / 3 * math.tan(an / 4)
def bez(p, a, q, b, n=1500):
    """points (x, y, z) from track block p, leaving along a, to track block q, leaving along b"""
    s = lambda k, v: np.array([k[0] + .5 + v[0] * .5, k[1], k[2] + .5 + v[2] * .5], float)
    e1, e2 = s(p, a), s(q, b); h = handles(e1, e2, a, b); f1, f2 = e1 + np.array(a) / np.linalg.norm(a) * h, e2 + np.array(b) / np.linalg.norm(b) * h; t = np.linspace(0, 1, n)[:, None]
    return (1 - t) ** 3 * e1 + 3 * (1 - t) ** 2 * t * f1 + 3 * (1 - t) * t ** 2 * f2 + t ** 3 * e2
def line(a, b, n=400): t = np.linspace(0, 1, n)[:, None]; return np.array(a, float) * (1 - t) + np.array(b, float) * t

# ---------------------------------------------------------------- the cross-section, e = how far the two halves stand apart
def prof(e, z, glass=False):
    z %= 17; g = {}
    if glass:
        rib = z in (4, 12)
        for x in range(-6 - e, 7 + e):
            s = abs(x) - e if abs(x) > e else 0
            for y in range(8):
                b = next((b for xx, yy, b in SL[8] if yy == y and abs(xx) == s and (xx * x >= 0)), None)
                if y == 0: b = next((b for xx, yy, b in SL[z] if yy == 0 and abs(xx) == s), DBS + '_slab[type=top,waterlogged=false]' if s == 2 else None)
                elif b is None or 'track' in b or y == 1 and s < 4: continue
                elif not rib: b = GL
                elif s == 0 and y == 7: b = LMP
                elif y in (1,) and s == 4: b = LMP
                if b: g[x, y] = b
    else:
        for x, y, b in SL[z]:
            if x and 'track' not in b: g[x + (e if x > 0 else -e), y] = b
        for x in range(-e, e + 1):
            g[x, 7] = SAK if e == 0 or x == 0 or abs(x) == e == 3 else (DBS + '_slab[type=bottom,waterlogged=false]' if z in (8, 9, 10) else DOS + '_slab[type=bottom,waterlogged=false]')
    for x in range(-e, e + 1): g[x, 0] = W0 if e == 0 or abs(x) == e else W1 if abs(x) == e - 1 or e < 3 else DT
    if 0 < e < 3:
        for x in (-2 - e, 2 + e): g.pop((x, 1), None); g[x, 0] = DBS + '_slab[type=top,waterlogged=false]'
    if e == 3:
        g[0, 1] = sl(DBS, 'bottom')
        if z == 9 and not glass or z == 4 and glass:      # a thin row of columns between the tracks
            for y in range(1, 7): g[0, y] = PIL if y in (1, 6) else DOL + '[axis=y]'
    return g
def turned(b, q):
    """a block state, turned by q quarters clockwise"""
    if '[' not in b or q % 4 == 0: return b
    nm, p = b[:-1].split('['); kv = dict(k.split('=') for k in p.split(','))
    for _ in range(q % 4):
        if 'facing' in kv: kv['facing'] = vox.ROT.get(kv['facing'], kv['facing'])
        if kv.get('axis') in ('x', 'z'): kv['axis'] = 'z' if kv['axis'] == 'x' else 'x'
        kv = {vox.ROT.get(k, k): v for k, v in kv.items()}
    return nm + '[' + ','.join(f'{k}={v}' for k, v in sorted(kv.items())) + ']'
def sweep(v, paths, e=0, glass=False):
    """the tunnel along one or more paths; where they part, the walls close behind each other"""
    info = []
    for P in paths:
        P = P[:, [0, 2]]; T = np.gradient(P, axis=0); T /= np.linalg.norm(T, axis=1)[:, None] + 1e-12
        info.append((P, T, np.r_[0, np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]))
    for x in range(v.w):
        for z in range(v.d):
            c = np.array([x + .5, z + .5]); best = None
            for P, T, A in info:
                i = int(((P - c) ** 2).sum(1).argmin()); w = c - P[i]; s = w @ np.array([T[i][1], -T[i][0]]); d = np.linalg.norm(w)
                if abs(d - abs(s)) > .75: continue      # beyond the end of the path
                if best is None or abs(s) < abs(best[0]) - 1e-6: best = (s, A[i], T[i])
            if best is None: continue
            s, a, t = best; k = math.floor(s + .5); q = {(0, 1): 0, (-1, 0): 1, (0, -1): 2, (1, 0): 3}[(0, int(np.sign(t[1]))) if abs(t[1]) >= abs(t[0]) else (int(np.sign(t[0])), 0)]
            for (px, y), b in prof(e, int(a), glass).items():
                if px == k: v.set(x, y, z, turned(b, q))
def straight(v, x, z0, z1, y=1):
    for z in range(z0, z1 + 1): v.set(x, y, z, TRK('zo'))
SH = lambda a: 'pd' if a[0] * a[2] > 0 else 'nd' if a[0] * a[2] < 0 else 'zo' if a[2] else 'xo'
def rail(v, p, a, q, b):
    v.set(*p, TRK(SH(a), True)); v.set(*q, TRK(SH(b), True)); v.rails.append((p, a, q, b)); return bez(p, a, q, b)
F, B_, W_ = (0, 0, 1), (0, 0, -1), (-1, 0, 0)

def backed(v, start):
    """curves and slanted pieces: behind the stairs and slabs of the arch stand full blocks, or light falls in where they step aside"""
    seen = {start}; q = collections.deque(seen); assert v.get(*start) is None
    while q:
        p = q.popleft()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
            if 0 <= n[0] < v.w and 0 <= n[1] < v.h and 0 <= n[2] < v.d and n not in seen and v.get(*n) is None: seen.add(n); q.append(n)
    add = []
    for x in range(v.w):
        for y in range(4, v.h):
            for z in range(v.d):
                if v.get(x, y, z) is None and (x, y, z) not in seen and any('_slab' in (v.get(x + i, y + j, z + k) or '') or '_stairs' in (v.get(x + i, y + j, z + k) or '') for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1)): add.append((x, y, z))
    for p in add: v.set(*p, DB)
    # the roof itself is one block thick and made of slabs: planks there
    for x in range(v.w):
        for z in range(v.d):
            b = v.get(x, v.h - 1, z)
            if b and '_slab' in b: v.set(x, v.h - 1, z, DOP if b.startswith(DOS) else DB)
    return v
# ---------------------------------------------------------------- the pieces
R = 20      # the quarter turn takes 20 blocks; Create's own smallest one takes 7
def curve(e=0, main=False):
    """a quarter turn to the left; main = the straight tunnel goes on as well (a switch)"""
    C = 6 + e; X, Z = C + R + 1, R + 2; v = Vox(X + 2 + (0 if not main else 0), 8, Z + 7 + e, 41)
    mid = bez((C, 1, 1), F, (X, 1, Z), W_); path = np.r_[line((C + .5, 1, 0), (C + .5, 1, 2)), mid, line((X, 1, Z + .5), (X + 2, 1, Z + .5))]
    sweep(v, ([line((C + .5, 1, 0), (C + .5, 1, v.d))] if main else []) + [path], e)
    for o in ((0,) if e == 0 else (-3, 3)):
        v.set(C + o, 1, 0, TRK('zo')); rail(v, (C + o, 1, 1), F, (X, 1, Z - o), W_); v.set(X + 1, 1, Z - o, TRK('xo'))
    if main: straight(v, C, 2, v.d - 1)
    backed(v, (C, 3, 0)); v.info = dict(at=(C, 0), out=(v.d, 0, 0, 0) if main else (Z, X + 2 - C, 0, -1), branch=(Z, X + 2 - C, 0, -1) if main else None); return v
def slanted(z, glass=False):
    """row z of the tunnel that runs at 45 degrees to the left: {(columns from its middle, y): block}; comes back after 12 rows"""
    g = {}
    for d in range(-9, 10):
        k = math.floor(d / math.sqrt(2) + .5); i = math.floor((d + 2 * z) * 17 / 24) % 17
        for (x, y), b in prof(0, i, glass).items():
            if x == k: g[d, y] = turned(b, 0)
    g[0, 1] = TRK('pd'); return g
def slant(glass=False):
    v = Vox(21, 8, 12, 46); o = Vox(21 + 36, 8, 36, 46)
    for z in range(36):
        for (d, y), b in slanted(z, glass).items(): o.set(10 + d + z, y, z, b)
    if not glass:
        backed(o, (10, 3, 0))
        for z in range(0, 36, 6): o.set(10 + z, 7, z, LMP)      # the windows at the sides give less light at an angle: lamps in the ridge
    for z in range(12, 24):
        for x in range(21):
            for y in range(8): v.set(x, y, z - 12, o.get(x + z, y, z))
    v.info = dict(at=(10, 0), out=None, shear=1); return v
def turn45():
    """from straight on to 45 degrees left"""
    C = 6; X, Z, N = C + 8, 20, 30; v = Vox(C + 18 + 9, 8, N, 47)
    mid = bez((C, 1, 1), F, (X, 1, Z), (-1, 0, -1)); path = np.r_[line((C + .5, 1, 0), (C + .5, 1, 2)), mid, line((X, 1, Z), (X + 34, 1, Z + 34), 900)]
    sweep(v, [path]); v.set(C, 1, 0, TRK('zo')); rail(v, (C, 1, 1), F, (X, 1, Z), (-1, 0, -1))
    for z in range(Z + 1, N): v.set(X + z - Z, 1, z, TRK('pd'))
    backed(v, (C, 3, 0))
    v.info = dict(at=(C, 0), out=(N, X + N - Z - C, 0, 0)); return v
def out45():
    """at 45 degrees already, and 45 more to the left"""
    k0, c = 6, 9; X, Z = c + k0 + 19, k0 + 8; v = Vox(X + 2, 8, Z + 7, 48)
    mid = bez((c + k0, 1, k0), (1, 0, 1), (X, 1, Z), W_); path = np.r_[line((c - 20, 1, -20), (c + k0 + 1, 1, k0 + 1), 900), mid, line((X, 1, Z + .5), (X + 2, 1, Z + .5))]
    sweep(v, [path])
    for z in range(k0): v.set(c + z, 1, z, TRK('pd'))
    rail(v, (c + k0, 1, k0), (1, 0, 1), (X, 1, Z), W_); v.set(X + 1, 1, Z, TRK('xo')); backed(v, (c, 3, 0))
    v.info = dict(at=(c, 0), out=(Z, X + 2 - c, 0, -1)); return v
def ramp():
    """10 blocks down over 40"""
    L, D_ = 40, 10; v = Vox(13, 8 + D_, L + 4, 42); C = 6
    P = rail(v, (C, 1 + D_, 1), F, (C, 1, L + 2), B_); v.set(C, 1 + D_, 0, TRK('zo')); v.set(C, 1, L + 3, TRK('zo'))
    for z in range(v.d):
        f = D_ if z < 2 else 0 if z > L + 1 else float(np.interp(z + .5, P[:, 2], P[:, 1])) - 1; y0 = math.floor(f + 1e-6)
        for (x, y), b in prof(0, z).items():
            if y == 1 and abs(x) == 2: continue
            v.set(C + x, y0 + y, z, b)
        if f - y0 >= .5:
            for x in (-3, -2, 2, 3): v.set(C + x, y0 + 1, z, sl(DBS, 'bottom'))
        for x in range(-3, 4):      # nothing thin where the floor or the ceiling makes a step
            v.set(C + x, y0, z, W1 if abs(x) != 0 else W0)
            if v.get(C + x, y0 + 7, z): v.set(C + x, y0 + 7, z, DOP if x else SAK)
        for x in (-4, -3, -2, 2, 3, 4):
            for y in (5, 6):
                b = v.get(C + x, y0 + y, z)
                if b and '_slab' in b: v.set(C + x, y0 + y, z, DB)
        for x in (-2, 2): v.set(C + x, y0 + 7, z, DB)
        for x in (-3, 3): v.set(C + x, y0 + 6, z, DB)
        if y0 > 0: 
            for x in range(-4, 5): v.set(C + x, y0 - 1, z, DB) if v.get(C + x, y0 - 1, z) is None else None
    v.info = dict(at=(C, D_), out=(v.d, 0, -D_, 0)); return v
def tunnel(e=0, glass=False):
    v = Vox(13 + 2 * e, 8, 17, 43); C = 6 + e
    for z in range(17):
        for (x, y), b in prof(e, z, glass).items(): v.set(C + x, y, z, b)
    for o in ((0,) if e == 0 else (-3, 3)): straight(v, C + o, 0, 16)
    v.info = dict(at=(C, 0), out=(17, 0, 0, 0)); return v
def split():
    """one track becomes two"""
    L = 12; v = Vox(19, 8, L + 4, 44); C = 9; v.set(C, 1, 0, TRK('zo')); P = None
    for o in (-3, 3): P = rail(v, (C, 1, 1), F, (C + o, 1, L + 2), B_); v.set(C + o, 1, L + 3, TRK('zo'))
    for z in range(v.d):
        e = 0 if z < 2 else 3 if z > L + 1 else min(3, math.ceil(abs(float(np.interp(z + .5, P[:, 2], P[:, 0])) - C - .5) - .15))
        for (x, y), b in prof(e, z).items():
            if x == 0 and 1 <= y < 7: continue
            if v.get(C + x, y, z) is None: v.set(C + x, y, z, b)
        for x in range(-9, 10):     # steps in the arch: full blocks
            for y in (5, 6, 7):
                b = v.get(C + x, y, z)
                if b and ('_slab' in b or '_stairs' in b) and 1 < z < L + 3: v.set(C + x, y, z, DB if y < 7 else DOP)
        for q in (-1, 1): v.set(C + q * (e + 2), 7, z, DB); v.set(C + q * (e + 3), 6, z, DB)
    v.info = dict(at=(C, 0), out=(v.d, 0, 0, 0)); return v
def hall(v, I, T, wall, roof, floor):
    """closes a hall in: I = where you can stand, T = how high the roof is there"""
    w, d = I.shape; TT = np.where(I, T, 0)
    for x in range(w):
        for z in range(d):
            nb = max(TT[a, b] for a in range(max(0, x - 1), min(w, x + 2)) for b in range(max(0, z - 1), min(d, z + 2)))
            if I[x, z]:
                v.set(x, 0, z, floor(x, z))
                for y in range(T[x, z], nb + 1): v.set(x, y, z, roof(x, z) if y == T[x, z] else DB)
            elif nb:
                for y in range(nb + 1): v.set(x, y, z, wall(x, y, z))
def depot(tracks=6, room=60, gap=7):
    """the way straight on in the middle and on both sides parking tracks that open and close to it: in at one end, out at the other"""
    L, R = (tracks + 1) // 2, tracks // 2; side = L; far = gap * L; N = 2 * (2 + 2 * far) + room; C = gap * R + 4; v = Vox(C + far + 5, 11, N, 45); tr = []; has = lambda q, k: k <= (L if q > 0 else R)
    straight(v, C, 0, N - 1)
    for k in range(1, side + 1):
        for q in (-1, 1):
            if not has(q, k): continue
            o = q * gap * k; a, b = 2 + 2 * gap * k, N - 3 - 2 * gap * k
            tr.append(rail(v, (C, 1, 1), F, (C + o, 1, a), B_)); straight(v, C + o, a + 1, b - 1); tr.append(rail(v, (C + o, 1, b), F, (C, 1, N - 2), B_))
            tr.append(line((C + o + .5, 1, a), (C + o + .5, 1, b + 1)))
    tr.append(line((C + .5, 1, 0), (C + .5, 1, N))); PT = np.concatenate([t[::6] for t in tr])[:, [0, 2]]
    x_, z_ = np.meshgrid(np.arange(v.w) + .5, np.arange(N) + .5, indexing='ij'); near = np.zeros((v.w, N))
    for z in range(N):
        s = PT[abs(PT[:, 1] - z - .5) < 12]
        for x in range(v.w): near[x, z] = math.sqrt(((s - (x + .5, z + .5)) ** 2).sum(1).min())
    def half(q):
        hw = np.array([max([3] + [int(q * (p[0] - C - .5) + 3.5) for t in tr for p in t[np.abs(t[:, 2] - z - .5) < .6]]) for z in range(N)])
        for z in range(1, N): hw[z] = min(hw[z], hw[z - 1] + 1)
        for z in range(N - 2, -1, -1): hw[z] = min(hw[z], hw[z + 1] + 1)
        return np.minimum(hw, gap * (L if q > 0 else R) + 3)
    xs = (np.arange(v.w) - C)[:, None]; room_ = np.where(xs >= 0, half(1)[None, :] - xs, half(-1)[None, :] + xs); I = room_ >= 0; I[:, 0] = I[:, -1] = False
    T = np.minimum(10, 7 + room_); T = np.where(I, T, 0)
    rib = lambda z: (z - 3) % 6 == 0
    hall(v, I, T, lambda x, y, z: PIL if rib(z) and y > 0 else DB if y == 0 else LMP if y in (4, 5) and (z - 3) % 6 == 3 else W1 if y < 3 else W0,
         lambda x, z: DOL + '[axis=x]' if rib(z) else W0 if (x + z) % 6 else W1, lambda x, z: 'cobbled_deepslate' if near[x, z] < 1.6 else 'yellow_terracotta' if 2.5 < near[x, z] < 3.01 and z % 2 and 2 * far + 2 <= z < N - 2 * far - 2 else DT)
    for z in range(3, N - 3):
        for k in range(side):
            for q in (-1, 1):
                x = C + q * (gap * k + 4)
                if not has(q, k + 1) and k: continue
                if not (0 <= x < v.w): continue
                if rib(z) and I[x, z] and near[x, z] >= 2.9 and (k > 0 or 14 < z < N - 15):
                    for y in range(1, T[x, z]): v.set(x, y, z, PIL if y in (1, T[x, z] - 1) else LMP if y == 5 and ((z - 3) // 6 + k) % 2 else DOL + '[axis=y]')
                    v.set(x, T[x, z], z, DOP)
                if (z - 3) % 6 == 3 and I[x, z]: v.set(x, T[x, z], z, LMP); v.set(C + q * gap * k, T[x, z], z, LMP) if k and 0 <= C + q * gap * k < v.w and T[C + q * gap * k, z] == T[x, z] else None
    for z in (0, N - 1):
        for x in range(-5, 6):
            for y in range(8): v.set(C + x, y, z, None)
        gate(v, C, z, 11, 4)
    for z in (0, N - 1):
        for x in range(-4, 5):
            for y in range(8, 11): v.set(C + x, y, z, DB)
        v.set(C, 1, z, TRK('zo'))
    v.info = dict(at=(C, 0), out=(N, 0, 0, 0)); return v
def seal(name, v, mouths):
    """what the bore leaves open: only the ends"""
    cx, cy = v.info['at']; s0 = (cx, cy + 3, 0); assert v.get(*s0) is None, name; seen = {s0}; q = collections.deque(seen); bad = []
    while q:
        p = q.popleft()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
            if not (0 <= n[0] < v.w and 0 <= n[1] < v.h and 0 <= n[2] < v.d):
                if not any(m(*n) for m in mouths): bad.append(p)
            elif n not in seen and v.get(*n) is None: seen.add(n); q.append(n)
    assert not bad, (name, 'open at', sorted(set(bad))[:12]); 
    for m in mouths: assert any(m(*(p[0] + d[0], p[1] + d[1], p[2] + d[2])) for p in seen for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1))), name + ': an end is closed'
    if v.info.get('shear'): return
    for p, a, k, b in v.rails:      # a train, 5 wide and 4 high, fits all the way
        P = bez(p, a, k, b)
        for i in range(0, len(P), 25):
            t = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]; t /= np.linalg.norm(t); l = np.array([t[2], 0, -t[0]])
            for s, y in ((-1.9, .6), (1.9, .6), (0, .6), (-1.9, 2.5), (1.9, 2.5), (0, 3.5), (-1.2, 3.4), (1.2, 3.4)):
                c = P[i] + l * s; c = (math.floor(c[0]), math.floor(P[i][1] + y), math.floor(c[2])); assert v.get(*c) is None or y < 1 and ('type=bottom' in v.get(*c) or 'track' in v.get(*c)), (name, 'in the way of a train', c, v.get(*c))
AX = {'zo': ((0, 1),), 'xo': ((1, 0),), 'pd': ((1, 1),), 'nd': ((-1, 1),)}
def network(name, v):
    """every track of a piece belongs to one network, the way Create joins them: the ends of two tracks are the same point"""
    par = {}
    def find(a):
        while par.setdefault(a, a) != a: a = par[a]
        return a
    for x, y, z in zip(*np.nonzero(v.g)):
        b = v.get(x, y, z)
        if 'track_' not in b: continue
        ax, az = AX[b.split('shape=')[1].split(',')[0]][0]; e = [(2 * x + 1 + q * ax, y, 2 * z + 1 + q * az) for q in (-1, 1)]; par[find(e[0])] = find(e[1])
    for p, a, q, b in v.rails:
        e = [(2 * k[0] + 1 + round(c[0]), k[1], 2 * k[2] + 1 + round(c[2])) for k, c in ((p, a), (q, b))]
        assert e[0] in par and e[1] in par, (name, 'a curve without a track', p, q); par[find(e[0])] = find(e[1])
    n = len({find(a) for a in list(par)}); return n
def light(v, len_=None):
    """block light on the tracks: least and average"""
    g = np.zeros(v.g.shape, int); q = collections.deque()
    for c in zip(*np.nonzero(v.g)):
        if v.get(*c) == LMP: g[c] = 15; q.append(c)
    open_ = lambda b: b is None or 'track_' in b or 'bars' in b or 'glass' in b or 'fence' in b or 'pane' in b
    while q:
        c = q.popleft()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = tuple(c[i] + d[i] for i in range(3))
            if all(0 <= n[i] < v.g.shape[i] for i in range(3)) and open_(v.get(*n)) and g[n] < g[c] - 1: g[n] = g[c] - 1; q.append(n)
    s0 = (v.info['at'][0], v.info['at'][1] + 3, v.d // 3 if v.info.get('shear') is None and v.get(v.info['at'][0], v.info['at'][1] + 3, v.d // 3) is None else 0); seen = {s0}; q = collections.deque(seen)
    while q:
        c = q.popleft()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = tuple(c[i] + d[i] for i in range(3))
            if all(0 <= n[i] < v.g.shape[i] for i in range(3)) and n not in seen and v.get(*n) is None: seen.add(n); q.append(n)
    # where something can stand: free, on a block, away from the open ends
    t = [g[c] for c in seen if 6 < c[2] < v.d - 6 and c[1] < v.h - 2 and v.get(c[0], c[1] - 1, c[2]) and v.get(c[0], c[1] + 1, c[2]) is None and 'bars' not in v.get(c[0], c[1] - 1, c[2])] or [0]
    return t.count(0), len(t), sum(t) / len(t)
def mirrored(v, ax, back=False):
    i = dict(v.info); v.flip(ax)
    if ax == 0:
        t = lambda o: o and (o[0], -o[1], o[2], -o[3]); i = dict(at=(v.w - 1 - i['at'][0], i['at'][1]), out=t(i['out']), branch=t(i.get('branch')), shear=-i.get('shear', 0))
    else:       # the way back: only for pieces that go straight on
        n, side, up, turn = i['out']
        if back: v.info = dict(at=(i['at'][0] + side - 1, 0), out=(n, 1 - side, 0, 0)); return v      # it comes in at an angle
        i = dict(at=(i['at'][0], i['at'][1] + up), out=(n, 0, -up, 0))
    v.info = i; return v
Z0 = lambda x, y, z: z == -1
def Z1(v): return lambda x, y, z: z == v.d
def X1(v): return lambda x, y, z: x == v.w
def pieces():
    a = curve(); yield 'curve_left', a, [Z0, X1(a)]
    a = mirrored(curve(), 0); yield 'curve_right', a, [Z0, lambda x, y, z: x == -1]
    a = curve(main=True); yield 'switch_left', a, [Z0, X1(a), Z1(a)]
    a = mirrored(curve(main=True), 0); yield 'switch_right', a, [Z0, lambda x, y, z: x == -1, Z1(a)]
    a = turn45(); yield 'turn_left', a, [Z0, Z1(a)]
    a = mirrored(turn45(), 0); yield 'turn_right', a, [Z0, Z1(a)]
    a = mirrored(turn45(), 2, True); yield 'in_left', a, [Z0, Z1(a)]
    a = mirrored(mirrored(turn45(), 2, True), 0); yield 'in_right', a, [Z0, Z1(a)]
    a = out45(); yield 'out_left', a, [Z0, X1(a)]
    a = mirrored(out45(), 0); yield 'out_right', a, [Z0, lambda x, y, z: x == -1]
    for g in (False, True):
        a = slant(g); yield 'slant_' + ('glass_' if g else '') + 'left', a, None
        a = mirrored(slant(g), 0); yield 'slant_' + ('glass_' if g else '') + 'right', a, None
    a = ramp(); yield 'ramp_down', a, [Z0, Z1(a)]
    a = mirrored(ramp(), 2); yield 'ramp_up', a, [Z0, Z1(a)]
    a = tunnel(glass=True); yield 'glass', a, [Z0, Z1(a)]
    for n in range(2, 7): a = depot(n); yield f'depot_{n}', a, [Z0, Z1(a)]
    a = split(); yield 'split', a, [Z0, Z1(a)]
    a = tunnel(3); yield 'double', a, [Z0, Z1(a)]
    a = tunnel(3, True); yield 'double_glass', a, [Z0, Z1(a)]
    a = curve(3); yield 'double_left', a, [Z0, X1(a)]
    a = mirrored(curve(3), 0); yield 'double_right', a, [Z0, lambda x, y, z: x == -1]
    a = mirrored(split(), 2); yield 'merge', a, [Z0, Z1(a)]
if __name__ == '__main__':
    from PIL import Image, ImageDraw
    ims = []
    for name, v, m in pieces():
        if m: seal(name, v, m)
        else:       # a slanted one: four of them behind each other as they stand in the world
            sh = v.info['shear']; o = Vox(v.w + 48, 8, 48, 1)
            for x in range(v.w):
                for y in range(8):
                    for z in range(48): o.set(x + (z if sh > 0 else 47 - z), y, z, v.get(x, y, z % 12))
            o.info = dict(at=(10 + (0 if sh > 0 else 47), 0), shear=sh); seal(name, o, [Z0, Z1(o)])
        c = collections.Counter(b.split('[')[0] for b in (v.names[i] for i in v.g.ravel()) if b)
        i = v.info; r = lambda x: v.w - 1 - x; i['out'] = i['out'] or (0, 0, 0, 0)      # for the bore: columns count to the right
        print(f"{name:17} {v.w}x{v.h}x{v.d} in=({r(i['at'][0])},{i['at'][1]}) out=(a {i['out'][0]}, r {-i['out'][1]}, u {i['out'][2]}, turn {i['out'][3]})" + (' SHEAR ' + str(-i['shear']) if i.get('shear') else ''), 'branch', i.get('branch') and (i['branch'][0], -i['branch'][1], i['branch'][3]), sum(c.values()), 'blocks', len(v.rails), 'curves', 'networks', network(name, v if m else o), 'dark %d of %d, light %.1f' % light(v if m else o))
        if '-c' in sys.argv: print('   ', dict(c.most_common(12)))
        k = 7 if 'depot' in name else 20 if v.d < 20 else 15; top = 5 if v.h == 8 else 7 if v.h == 11 else 99
        def cut(g, top=top, name=name):
            g[:, top:, :] = 0
            if 'ramp' in name: g[7:, :, :] = 0
        im = v.view(None, yaw=30, pitch=50 if 'ramp' not in name else 12, k=k, W=900, H=620, cut=cut if 'glass' not in name else None); ImageDraw.Draw(im).text((10, 10), name, fill=(0, 0, 0)); ims.append(im)
        if 'save' in sys.argv: v.save(D + f'metro_{name}.nbt')
    sheet = Image.new('RGB', (2700, 620 * ((len(ims) + 2) // 3)))
    for i, im in enumerate(ims): sheet.paste(im, (i % 3 * 900, i // 3 * 620))
    sheet.save('/tmp/metro2.png')
