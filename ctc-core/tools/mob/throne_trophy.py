"""3.5: the trophy of the last fight: his mask under the broken ring, on a small throne of night stone."""
import json, math, sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from herald import *
R = OUT; W = 32
T = Image.new('RGBA', (W, W)); px = T.load(); rnd = random.Random(4)
def area(x0, y0, w, h, mat, lo, hi):
    for y in range(h):
        for x in range(w):
            t = hi - (hi - lo) * y / max(1, h - 1) + rnd.choice((0, 0, 0, .7, -.7)); px[x0 + x, y0 + y] = kit.RAMP[mat][max(0, min(5, round(t)))] + (255,)
area(0, 0, 8, 16, PA, 2, 5); area(8, 0, 8, 16, NI, 0, 3); area(16, 0, 8, 16, GO, 2, 4); area(24, 0, 8, 16, RI, 3, 5)
rows = ['=++++==-', '+++55==-', '+++55+=-', '##+++=##', '+5#+=#5-', '++55=55-', '+++#=#=-', '+++##==-', '++#44#=-', '++#43#=-', '#++##=-#', '##+==-##']
key = {'#': (NI, 0), '=': (PA, 3), '-': (PA, 1), '+': (PA, 5), **{str(i): (RI, i) for i in range(1, 6)}}
for y, r in enumerate(rows):
    for x, c in enumerate(r): px[x, 16 + y] = kit.RAMP[key[c][0]][key[c][1]] + (255,)
T.save(R + 'textures/block/rift_trophy_throne_3d.png'); T.save(R + 'textures/block/rift_trophy_throne.png')
UV = {PA: [0, 0, 4, 8], NI: [4, 0, 8, 8], GO: [8, 0, 12, 8], RI: [12, 0, 16, 8]}
def box(a, b, m, rot=None, face=None):
    e = {'from': [round(v, 3) for v in a], 'to': [round(v, 3) for v in b], 'faces': {f: {'uv': UV[m], 'texture': '#0'} for f in FACES}}
    if face: e['faces']['north'] = {'uv': [0, 8, 4, 14], 'texture': '#0'}
    if rot: e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': rot[2]}
    return e
def save(n, el): json.dump({'credit': 'CtC 3.5', 'texture_size': [32, 32], 'textures': {'0': 'ctccore:block/rift_trophy_throne_3d', 'particle': 'ctccore:block/rift_trophy_throne_3d'}, 'elements': el}, open(R + f'models/block/rift_trophy_{n}.json', 'w'))
base = [box([1.5, 0, 1.5], [14.5, 1.6, 14.5], NI), box([2.4, 1.6, 2.4], [13.6, 2.4, 13.6], PA), box([3.4, 2.4, 3.4], [12.6, 3.6, 12.6], NI), box([2, .3, 1.2], [14, 1.1, 14.8], GO), box([1.2, .3, 2], [14.8, 1.1, 14], GO), box([6.6, 1.2, 1], [9.4, 2.8, 1.8], RI)]
c = [8, 10, 8]
bust = [box([5, 3.8, 6.4], [11, 5.6, 10], NI), box([3.2, 4.4, 6.2], [5.8, 6.2, 9.8], PA, (-22.5, 'z', [5, 5, 8])), box([10.2, 4.4, 6.2], [12.8, 6.2, 9.8], PA, (22.5, 'z', [11, 5, 8])), box([6.4, 5.4, 6.6], [9.6, 10.6, 9.4], NI), box([6, 5.4, 5.8], [10, 11.4, 6.8], PA, None, True),
        box([7.6, 11, 6], [8.4, 14.2, 6.8], RI), box([5.6, 10.6, 6.2], [6.4, 14, 7], PA, (22.5, 'z', [6, 10.6, 6.6])), box([9.6, 10.6, 6.2], [10.4, 14, 7], PA, (-22.5, 'z', [10, 10.6, 6.6])), box([6.7, 11, 6.1], [7.2, 13, 6.7], GO), box([8.8, 11, 6.1], [9.3, 13, 6.7], GO)]
ring = []
for i in range(16):
    if i in (2, 3): continue
    a = i * 22.5; q = round(a / 90) * 90; d = a - q          # the rest of the turn as a model rotation
    if d == -45: q -= 90; d = 45
    r0, r1, s = 5.4, 6.3, 1.3
    b = {0: ([8 - s, 10 + r0, 9.4], [8 + s, 10 + r1, 10.2]), 90: ([8 - r1, 10 - s, 9.4], [8 - r0, 10 + s, 10.2]), 180: ([8 - s, 10 - r1, 9.4], [8 + s, 10 - r0, 10.2]), 270: ([8 + r0, 10 - s, 9.4], [8 + r1, 10 + s, 10.2])}[q % 360]
    ring.append(box(*b, RI if i % 4 == 0 else PA, (d, 'z', [8, 10, 9.8]) if d else None))
save('throne_base', base); save('throne_crystal', bust); save('throne_shards', ring); save('throne', base + bust + ring)
# the item: the block itself, a little turned
json.dump({'parent': 'ctccore:block/rift_trophy_throne', 'display': {'gui': {'rotation': [18, 200, 0], 'translation': [0, -.4, 0], 'scale': [.82, .82, .82]}, 'ground': {'translation': [0, 3, 0], 'scale': [.4, .4, .4]}, 'fixed': {'rotation': [0, 180, 0], 'scale': [.8, .8, .8]}, 'thirdperson_righthand': {'rotation': [40, 200, 0], 'translation': [0, 2, 0], 'scale': [.4, .4, .4]}, 'firstperson_righthand': {'rotation': [0, 200, 0], 'translation': [0, 2, 0], 'scale': [.45, .45, .45]}}, 'gui_light': 'side'}, open(R + 'models/item/rift_trophy_throne.json', 'w'))
p = R + 'models/item/rift_trophy.json'; m = json.load(open(p))
if len(m['overrides']) == 6: m['overrides'].append({'predicate': {'ctccore:place': .6}, 'model': 'ctccore:item/rift_trophy_throne'}); json.dump(m, open(p, 'w'), indent=2)
