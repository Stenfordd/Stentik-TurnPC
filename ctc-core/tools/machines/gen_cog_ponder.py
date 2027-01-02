#!/usr/bin/env python3
"""3.8: the schematic and the texts of the Grand Cog's Ponder scenes (ponder/CogScenes.java)."""
import os, re, json
H = os.path.dirname(os.path.abspath(__file__)); M = os.path.join(H, '../../src/main/'); LANG = M + 'resources/assets/ctccore/lang/en_us.json'
L = json.load(open(LANG))
P = os.path.join(H, '..', 'gen_ponders.py'); g = open(P).read().replace('__file__', repr(P)); exec(g[:g.index('def mixer(')])
f = {'formed': 'false'}; B = {}
def put(x, y, z, b, s=f): B[(8 - x, 1 + y, 8 - z)] = (b, s)
C = 'ctccore:grand_casing'
for z in range(-7, 8):
    for x in range(-7, 8):
        if abs(x) + abs(z) > 10: continue
        if (x, z) == (0, 7): put(x, 0, z, 'ctccore:grand_cog', {'facing': 'north', 'formed': 'false'})
        elif (x, z) == (0, 0): put(x, 0, z, 'minecraft:beacon', {})
        else: put(x, 0, z, 'ctccore:grand_glass' if max(abs(x), abs(z)) == 1 else C)
for x in (-1, 1):
    for z in (-1, 1):
        for y in range(1, 11): put(x * 4, y, z * 4, C)
        for y in (1, 2): put(x * 5, y, z * 4, C); put(x * 4, y, z * 5, C); put(x * 5, y, z * 5, C)
for q in (-2, 2):
    for z in range(-7, -3): put(q, 1, z, C)
    for z in (-5, -4): put(q, 2, z, C)
for q in (-7, -6, -5, 5, 6, 7):
    for y in (1, 2): put(q, y, 0, *(('ctccore:grand_bearing', {'facing': 'east', 'formed': 'false'}) if (q, y) == (-7, 2) else (C,)))
for x in (2, 3, 4): put(x, 1, 6, C)
for z in range(-5, 6):
    for x in range(-5, 6):
        if 3.9 < (x * x + z * z) ** .5 < 4.95: put(x, 11, z, 'ctccore:grand_ring')
schematic('grand_cog', (17, 13, 17), [(*k, *v) for k, v in B.items()])
s = open(M + 'java/dev/stentik/ctccore/ponder/CogScenes.java').read()
L = {k: v for k, v in L.items() if not k.startswith('ctccore.ponder.grand_cog')}
for body in re.split(r'public static void \w+\(', s)[1:]:
    t = re.search(r'start\(scene, "(\w+)", "([^"]+)"', body); L[f'ctccore.ponder.{t.group(1)}.header'] = t.group(2)
    for i, l in enumerate(re.findall(r'\.text\("((?:[^"\\]|\\.)*)"\)', body), 1): L[f'ctccore.ponder.{t.group(1)}.text_{i}'] = l
json.dump(L, open(LANG, 'w'), indent=2, ensure_ascii=False)
print('cog ponder ok', len(B))
