"""3.4: the other pieces of the group's metro for the Tunnel Bore: station, crossing, exit and depot. Same materials and the same
cross-section at the ends as ctc_metro.nbt (13 x 8), so they fit behind each other. z = along the tunnel, the track is in the middle."""
import sys, math, json, collections; sys.path.insert(0, __file__.rsplit('/', 1)[0])
import vox
from vox import Vox
D = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/'
W0, W1, PIL, LMP = 'chipped:vertical_cut_deepslate', 'chipped:massive_deepslate_bricks', 'chipped:ornate_deepslate_pillar[axis=y]', 'chipped:smooth_shroomlight'
BARW, BARE = 'chipped:linked_iron_bars[east=false,north=true,south=true,waterlogged=false,west=true]', 'chipped:linked_iron_bars[east=true,north=true,south=true,waterlogged=false,west=false]'
DB, DT, DOP, DOL = 'deepslate_bricks', 'deepslate_tiles', 'dark_oak_planks', 'stripped_dark_oak_log'
sl = lambda m, t: f'{m}_slab[type={t},waterlogged=false]'
st = lambda m, f, h='bottom': f'{m}_stairs[facing={f},half={h},shape=straight,waterlogged=false]'
DBS, DOS = 'deepslate_brick', 'dark_oak'
TZ, TX, TC = [f'railways:track_dark_oak[shape={s},turn=false,waterlogged=false]' for s in ('zo', 'xo', 'cr_o')]
LAN, HANG, CHN = 'lantern[hanging=false,waterlogged=false]', 'lantern[hanging=true,waterlogged=false]', 'chain[axis=y,waterlogged=false]'
vox.COL.update({'chipped:vertical_cut_deepslate': '4c4c50', 'chipped:massive_deepslate_bricks': '46464a', 'chipped:ornate_deepslate_pillar': '5a5a60', 'chipped:smooth_shroomlight': 'gf6a050', 'chipped:linked_iron_bars': '8a8c8a', 'railways:track_dark_oak': '6a4a2a', 'dark_oak': '432b14', 'deepslate_brick': '474748', 'deepslate_tile': '37373a',
    'biomeswevegone:sakura_log': '6a3a3e', 'polished_deepslate': '484849', 'waxed_cut_copper': 'bf6b50', 'smooth_stone': '9c9c9c', 'yellow_terracotta': 'ba8523', 'barrel': '86643a', 'crafting_table': '7a5434', 'smithing_table': '3a3c48', 'anvil': '444448', 'grindstone': '8a8a8a', 'polished_blackstone': '353038', 'oak_sign': 'a08050', 'create:andesite_casing': '9a9080', 'ladder': '7a5a34'})
M = json.load(open('/tmp/metro.json')) if __import__('os').path.exists('/tmp/metro.json') else None
if M is None:
    import nbtlib
    n = nbtlib.load(D + 'ctc_metro.nbt'); nm = lambda p: str(p['Name']) + ('[' + ','.join(f'{k}={v}' for k, v in sorted(p['Properties'].items())) + ']' if 'Properties' in p else '')
    M = {'pal': [nm(p) for p in n['palette']], 'g': [[*map(int, b['pos']), int(b['state'])] for b in n['blocks']]}
SL = collections.defaultdict(list)
for x, y, z, i in M['g']: SL[z].append((x - 6, y, M['pal'][i].replace('minecraft:', '')))
def tube(v, C, z, like=None, sides=(-1, 1)):
    """one slice of the plain tunnel around x = C"""
    for x, y, b in SL[(z if like is None else like) % 17]:
        if any(x * s >= 0 for s in sides) or x == 0: v.set(C + x, y, z, b)
def inner(x, y):   # free inside the plain tunnel?
    return abs(x) <= 3 and 1 <= y <= 6 and not (abs(x) == 3 and y >= 5) or abs(x) <= 1 and y == 6
def gate(v, C, z, h, w):
    """an end wall with the hole of the tunnel in it"""
    for x in range(-w, w + 1):
        for y in range(0, h):
            if v.get(C + x, y, z) is None and not inner(x, y): v.set(C + x, y, z, DB if (x + y) % 5 else W1)
    tube(v, C, z, 0)
    for x in range(-4, 5):   # no half blocks in a wall that is seen from the hall
        for y in (5, 6, 7):
            if (v.get(C + x, y, z) or '').startswith(DBS + '_slab') or y == 7 and v.get(C + x, y, z) is None: v.set(C + x, y, z, DB)
def arch(half, low, high): return lambda x: high - int(round((abs(x) / half) ** 2.4 * (high - low)))
def bench(v, x, z, f):
    for i in range(3): v.set(x, 3, z + i, st(DOS, f))
def station():
    """two platforms, the track between them"""
    N, H, C = 35, 12, 12; v = Vox(25, H, N, 31); top = arch(12, 8, 11)
    for z in range(1, N - 1):
        rib = (z - 5) % 6 == 0
        for x in range(-12, 13):
            t = top(x)
            v.set(C + x, 0, z, DT if abs(x) > 2 else W1 if x else DB)
            v.set(C + x, t, z, DOL + '[axis=x]' if rib and abs(x) < 12 else W0 if (x + z) % 7 else W1)
            for y in range(t + 1, H): v.set(C + x, y, z, DB) if y <= top(max(0, abs(x) - 1)) else None
            if abs(x) == 12:
                for y in range(1, t + 1): v.set(C + x, y, z, PIL if rib else W1 if y < 4 else W0)
        v.set(C, 1, z, TZ)
        for q in (-1, 1):
            for x in range(3, 12):
                v.set(C + q * x, 1, z, DB); v.set(C + q * x, 2, z, 'polished_blackstone' if x == 3 else 'yellow_terracotta' if x == 4 else DT if (x + z) % 4 else 'polished_deepslate')
            v.set(C + q * 3, 1, z, PIL if z % 6 == 0 else DB)
            if not rib:     # light behind bars along the wall, a dark oak strip under it
                k = (z - 5) % 6
                v.set(C + q * 11, 3, z, DOP)
                if k in (2, 3, 4): v.set(C + q * 12, 6, z, LMP); v.set(C + q * 12, 5, z, LMP)
            else:
                for y in range(3, top(8)): v.set(C + q * 7, y, z, PIL if y in (3, top(8) - 1) else DOL + '[axis=y]')   # the columns
                v.set(C + q * 8, top(8) - 1, z, st(DOS, 'west' if q > 0 else 'east', 'top')); v.set(C + q * 6, top(8) - 1, z, st(DOS, 'east' if q > 0 else 'west', 'top'))
                for y in (3, 4, 5, 6): v.set(C + q * 11, y, z, W1 if y < 4 else DOL + '[axis=y]')
            if (z - 8) % 6 == 0 and z < N - 4:
                bench(v, C + q * 10, z - 1, 'east' if q > 0 else 'west')
            if (z - 8) % 6 == 0: t = top(5); v.set(C + q * 5, t - 1, z, CHN); v.set(C + q * 5, t - 2, z, HANG)
        for x in (-1, 0, 1):
            if (z - 5) % 6 in (2, 3, 4) and x == 0: v.set(C + x, top(x), z, LMP)
    gate(v, C, 0, 9, 12); gate(v, C, N - 1, 9, 12)
    for z in (0, N - 1):
        for x in range(-12, 13):
            for y in range(9, top(x) + 1): v.set(C + x, y, z, DB)
        for x in range(-12, 13): 
            if abs(x) == 7: 
                for y in range(3, 7): v.set(C + x, y, z, DOL + '[axis=y]')
            if abs(x) in (9, 10): v.set(C + x, 4, z, LMP); v.set(C + x, 5, z, LMP)
    for q in (-1, 1):       # steps down to the track at both ends, and a way out in the middle of each wall
        for z, f in ((1, 'south'), (N - 2, 'north')):
            for x in (4, 5): v.set(C + q * x, 2, z, None); v.set(C + q * x, 1, z, st(DBS, f)) if x == 5 else v.set(C + q * x, 1, z, st(DBS, f))
        z = 17
        for dz in (-1, 0, 1):
            for y in (3, 4, 5): v.set(C + q * 12, y, z + dz, None); v.set(C + q * 11, y, z + dz, None)
        for dz in (-2, 2): 
            for y in (3, 4, 5, 6): v.set(C + q * 12, y, z + dz, PIL)
        for dz in range(-2, 3): v.set(C + q * 12, 6, z + dz, DOP); v.set(C + q * 11, 6, z + dz, sl(DOS, 'top'))
        for i in range(3): v.set(C + q * 11, 3, 23 + i, 'barrel[facing=up,open=false]') if i != 1 else None
    return v
def crossing():
    """a round hall where two lines meet, four ways out"""
    N, H, C = 31, 13, 15; v = Vox(N, H, N, 32); R = 14
    for x in range(-15, 16):
        for z in range(-15, 16):
            d = math.hypot(x, z)
            if d > R + .9: continue
            t = 7 + int(round(4.4 * math.sqrt(max(0, 1 - (d / (R + 1)) ** 2))))
            m = DT if (abs(x) > 2 and abs(z) > 2) else W1
            if 8.6 < d < 9.8 and min(abs(x), abs(z)) > 2: m = 'waxed_cut_copper'
            v.set(C + x, 0, C + z, m)
            a = math.degrees(math.atan2(z, x)) % 45; rib = min(a, 45 - a) * math.pi / 180 * d < .75
            v.set(C + x, t, C + z, DOP if rib or d < 2 else W0 if (x * 3 + z) % 5 else W1)
            if t + 1 < H and d < R: v.set(C + x, t + 1, C + z, DB)
            if d > R - .1:
                for y in range(1, t + 1): v.set(C + x, y, C + z, W1 if y < 3 else W0)
    for i in range(8):      # columns between the ways out, lamps in the wall
        a = math.radians(22.5 + i * 45); x, z = C + math.cos(a) * 12.4, C + math.sin(a) * 12.4
        for y in range(1, 8): v.set(x, y, z, PIL if y in (1, 2, 7) else DOL + '[axis=y]')
        for da in (-.12, .12):
            x, z = C + math.cos(a + da) * 14.4, C + math.sin(a + da) * 14.4
            for y in (3, 4): v.set(x, y, z, LMP)
    for i in range(16):     # light in the ceiling, two rings
        a = math.radians(i * 22.5 + 11); r = 6 if i % 2 else 10
        x, z = C + math.cos(a) * r, C + math.sin(a) * r; y = next((q for q in range(5, H) if v.get(int(round(x)), q, int(round(z)))), None)
        if y: v.set(x, y, z, LMP)
    for i in range(3): v.set(C, 11 - i, C, CHN)
    v.set(C, 11, C, CHN); 
    for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, 8, C + dz, DOP if (dx, dz) == (0, 0) else sl(DOS, 'top')); v.set(C + dx, 7, C + dz, HANG) if (dx, dz) != (0, 0) else v.set(C, 7, C, LMP)
    for turn in range(2):   # the four ends look like the tunnel
        for z in list(range(0, 3)) + list(range(N - 3, N)):
            for x in range(-4, 5):
                for y in range(1, 8):
                    if inner(x, y): v.set(C + x, y, z, None)
            for x, y, b in SL[z % 17]:
                if abs(x) <= 4 and not (y == 1 and abs(x) == 2 and 2 < z < N - 3): v.set(C + x, y, z, DB if y == 5 and b.startswith(DBS + '_slab') else b)
        v.turn(1)
    for k in range(N): v.set(C + 0, 1, k, TZ); v.set(k, 1, C, TX); v.set(C, 0, k, DB); v.set(k, 0, C, DB)
    v.set(C, 1, C, TC)
    return v
def exit_():
    """stairs from the tunnel to the surface, 27 blocks up"""
    N, H, C = 41, 32, 10; v = Vox(21, H, N, 33)
    for z in range(N): tube(v, C, z)
    X0, X1 = C + 5, C + 10          # the shaft: walls at X0 and X1, four steps wide between them
    for z in range(2, N):
        s = max(0, min(27, z - 7)); f = 1 + s; steps = 7 <= z < 34      # f = where you stand
        for x in range(X0, X1 + 1):
            wall = x in (X0, X1); top = min(H - 1, f + 5)
            for y in range(f - 1, top + 1):
                if wall or z == 2 or y == top: v.set(x, y, z, W1 if y <= f else (DOL + '[axis=y]' if z % 6 == 0 else W0) if wall else DB if y < top else W0 if (x + z) % 4 else W1)
                elif y == f - 1: v.set(x, y, z, DB if steps else DT)
            if not wall and steps: v.set(x, f, z, st(DBS, 'south'))
            if not wall and f + 4 < H: v.set(x, f + 4, z, sl(DOS, 'top') if z % 6 else DOP) if v.get(x, f + 5, z) and z > 2 else None
        if z % 3 == 1 and z > 6: v.set(X0, f + 2, z, LMP); v.set(X1, f + 2, z, LMP)
        if z == 4: v.set(X1, f + 2, z, LMP); v.set(X1 - 2, f + 4, z, LMP)
    for y in (1, 2, 3):             # the door from the tunnel
        for z in (3, 4, 5): v.set(C + 4, y, z, None); v.set(X0, y, z, None)
    for z in (2, 6):
        for y in (1, 2, 3, 4): v.set(C + 4, y, z, PIL)
    for z in range(2, 7): v.set(C + 4, 4, z, DOP); v.set(X0, 4, z, DOP); v.set(C + 4, 0, z, DB); v.set(X0, 0, z, DB)
    v.set(C + 3, 1, 4, None)
    F = 28                          # the little house at the top
    for x in range(X0, X1 + 1):
        for z in range(34, N):
            v.set(x, F - 1, z, DT)
            for y in range(F, H): v.set(x, y, z, None)
            if z == N - 1 or x in (X0, X1):
                for y in range(F, H - 1): v.set(x, y, z, PIL if (x in (X0, X1) and z in (34, N - 1)) else W1 if y == F else 'tinted_glass')
            v.set(x, H - 1, z, DOP if (x + z) % 2 else DOL + '[axis=x]')
    for x in (X0 + 2, X0 + 3):
        for y in (F, F + 1, F + 2): v.set(x, y, N - 1, None)
    v.set(X0 + 1, F, N - 2, LAN); v.set(X1 - 1, F, N - 2, LAN)
    return v
def depot():
    """a hall with two side tracks, a pit and a crane"""
    N, H, C = 45, 11, 15; v = Vox(31, H, N, 34); top = lambda x: 10 if abs(x) < 9 else 9 if abs(x) < 13 else 8
    for z in range(1, N - 1):
        rib = (z - 4) % 6 == 0
        for x in range(-15, 16):
            t = top(x); v.set(C + x, 0, z, 'smooth_stone' if abs(abs(x) - 8) > 2 and abs(x) > 2 else DT if abs(x) > 2 else W1 if x else DB)
            v.set(C + x, t, z, DOL + '[axis=x]' if rib else W0 if (x + z) % 6 else W1)
            if abs(x) in (9, 13): v.set(C + x, t + 1, z, DB)
            if abs(x) == 15:
                for y in range(1, t): v.set(C + x, y, z, PIL if rib else W1 if y < 3 else W0)
                if (z - 4) % 6 in (2, 3, 4): v.set(C + x, 5, z, LMP); v.set(C + x, 4, z, LMP)
            if (z - 4) % 6 == 3 and abs(x) in (4, 12): v.set(C + x, t - 1, z, LMP)
        v.set(C, 1, z, TZ)
        for q in (-1, 1):
            if 5 <= z <= N - 6: v.set(C + q * 8, 1, z, TZ); v.set(C + q * 8, 0, z, DB)
            if z in (3, N - 4): 
                for x in (7, 8, 9): v.set(C + q * x, 1, z, 'waxed_cut_copper'); v.set(C + q * x, 2, z, sl(DOS, 'bottom')) 
            if rib:
                for y in range(1, top(4)): v.set(C + q * 4, y, z, PIL if y in (1, top(4) - 1) else DOL + '[axis=y]')
    for q in (-1, 1):       # the crane beam over the side tracks
        for z in range(4, N - 4): v.set(C + q * 8, 9, z, 'create:industrial_iron_block' if z % 4 else 'waxed_cut_copper')
        z = 16 if q > 0 else 27
        for y in (8, 7, 6): v.set(C + q * 8, y, z, CHN)
        v.set(C + q * 8, 5, z, 'create:industrial_iron_block')
        for i, b in enumerate(('barrel[facing=up,open=false]', 'crafting_table', 'smithing_table', 'barrel[facing=up,open=false]', 'grindstone[face=floor,facing=east]', 'create:andesite_casing')): v.set(C + q * 13, 1, 8 + i * 5, b); v.set(C + q * 13, 1, 9 + i * 5, sl(DOS, 'top'))
    for z in range(20, 26):   # the pit under the left side track
        for x in (-10, -9, -7, -6): v.set(C + x, 0, z, 'yellow_terracotta' if x in (-10, -6) else DT)
    gate(v, C, 0, 8, 15); gate(v, C, N - 1, 8, 15)
    for z in (0, N - 1):
        for x in range(-15, 16):
            for y in range(8, top(x) + 1): v.set(C + x, y, z, DB)
            if abs(x) in (8, 9, 10, 11): v.set(C + x, 4, z, LMP); v.set(C + x, 5, z, LMP)
    return v
def check(name, v):
    """what the bore does (BoreSchematic.hollow): air that is not joined to the tunnel stays as it is; the rest must be closed in"""
    c = v.w // 2; seen = {(c, 3, 0)}; q = collections.deque(seen); assert v.get(c, 3, 0) is None, name
    while q:
        x, y, z = q.popleft()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            p = (x + d[0], y + d[1], z + d[2])
            if 0 <= p[0] < v.w and 0 <= p[1] < v.h and 0 <= p[2] < v.d and p not in seen and v.get(*p) is None: seen.add(p); q.append(p)
    leak = [p for p in seen if p[0] in (0, v.w - 1) or p[1] in (0, v.h - 1) or p[2] in (0, v.d - 1)]
    out = collections.Counter('x' if p[0] in (0, v.w - 1) else 'y' if p[1] in (0, v.h - 1) else 'z' for p in leak)
    assert (c, 3, v.d - 1) in seen, name + ': no way through'
    print(name, (v.w, v.h, v.d), 'air inside', len(seen), 'openings', dict(out))
if __name__ == '__main__':
    from PIL import Image
    sheet = Image.new('RGB', (2200, 1500))
    def cut(k):
        def f(g): g[:, k:, :] = 0
        return f
    for i, (name, fn, k, yaw) in enumerate((('station', station, 9, 30), ('crossing', crossing, 9, 30), ('exit', exit_, 40, 215), ('depot', depot, 8, 30))):
        v = fn(); check(name, v); sheet.paste(v.view(None, yaw=yaw, pitch=38 if name != 'exit' else 20, k=17 if name != 'exit' else 15, W=1100, H=750, cut=cut(k)), (i % 2 * 1100, i // 2 * 750))
        if 'save' in sys.argv: v.save(D + f'metro_{name}.nbt')
    sheet.save('/tmp/metro_pieces.png')
