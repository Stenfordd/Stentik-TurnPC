#!/usr/bin/env python3
"""Compressed Cobblestone, up to five times: textures and data; the crushing of both kinds and the tags the Cutter Rings take.
Drawn from nothing, no vanilla texture in it. Running it twice changes nothing."""
import json, os, random
from PIL import Image
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources')
TIERS = ['', 'double_', 'triple_', 'quadruple_', 'pentuple_']; KEYS = ['single', 'double', 'triple', 'quadruple', 'pentuple']
def put(path, data):
    path = os.path.join(R, path); os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, 'w'), indent=2)
def lit(c, f): return tuple(max(0, min(255, round(v * f))) for v in c) + (255,)
# stones of the pattern, as cells: (x, y, w, h) on 16 x 16, wrapping
STONES = [(1, 1, 5, 4), (7, 1, 4, 3), (12, 1, 3, 5), (6, 5, 5, 4), (1, 6, 4, 4), (12, 7, 3, 4), (1, 11, 5, 4), (7, 10, 4, 5), (12, 12, 3, 3)]
def texture(t):
    rnd = random.Random(35); base = [(146, 143, 138), (126, 123, 119), (107, 104, 101), (89, 86, 84), (68, 65, 65)][t]
    im = Image.new('RGBA', (16, 16), lit(base, .66))
    for x, y, w, h in STONES:
        tone = rnd.choice((.94, 1, 1.06))
        for i in range(w):
            for j in range(h):
                if (i in (0, w - 1)) and (j in (0, h - 1)) and rnd.random() < .75: continue
                f = tone * (1.13 if j == 0 or i == 0 else .86 if j == h - 1 or i == w - 1 else rnd.choice((.97, 1, 1.03)))
                im.putpixel((x + i, y + j), lit(base, f))
    def ring(a, hi, lo):
        b = 15 - a
        for k in range(a, b + 1):
            im.putpixel((k, b), lo); im.putpixel((b, k), lo)
        for k in range(a, b): im.putpixel((k, a), hi); im.putpixel((a, k), hi)
    for r in range(min(t, 3) + 1): ring((0, 2, 4, 6)[r], lit(base, 1.2), lit(base, .5))
    amber = [(255, 226, 150, 255), (240, 160, 60, 255), (176, 96, 30, 255)]
    if t == 3:
        for x in (7, 8):
            for y in (7, 8): im.putpixel((x, y), amber[1])
    if t == 4:
        ring(4, amber[1], amber[2]); ring(5, lit(base, .5), lit(base, .5)); ring(6, amber[1], amber[1])
        for x in (7, 8):
            for y in (7, 8): im.putpixel((x, y), amber[0])
    return im
lang_p = os.path.join(R, 'assets/ctccore/lang/en_us.json'); raw = open(lang_p).read(); lang = json.loads(raw); add = []
for t, pre in enumerate(TIERS):
    n = pre + 'compressed_cobblestone'; low = 'minecraft:cobblestone' if t == 0 else 'ctccore:' + TIERS[t - 1] + 'compressed_cobblestone'
    p = os.path.join(R, f'assets/ctccore/textures/block/{n}.png'); texture(t).save(p)
    put(f'assets/ctccore/blockstates/{n}.json', {'variants': {'': {'model': f'ctccore:block/{n}'}}})
    put(f'assets/ctccore/models/block/{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'ctccore:block/{n}'}})
    put(f'assets/ctccore/models/item/{n}.json', {'parent': f'ctccore:block/{n}'})
    put(f'data/ctccore/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'ctccore:' + n}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    put(f'data/ctccore/recipe/{n}.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': ['###'] * 3, 'key': {'#': {'item': low}}, 'result': {'id': 'ctccore:' + n, 'count': 1}})
    back = 'cobblestone_from_compressed' if t == 0 else f'{TIERS[t - 1]}compressed_cobblestone_from_{n}'
    put(f'data/ctccore/recipe/{back}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building', 'ingredients': [{'item': 'ctccore:' + n}], 'result': {'id': low, 'count': 9}})
    put(f'data/ctccore/tags/item/compressed_stone/{KEYS[t]}.json', {'values': [f'ctccore:{pre}compressed_deepslate', 'ctccore:' + n]})
    # Crushing Wheels: the first one is nine stones at once, every bigger one falls apart into nine of the one before
    for kind, out in (('cobblestone', 'minecraft:gravel'), ('deepslate', 'minecraft:tuff')):
        put(f'data/ctccore/recipe/crushing/{pre}compressed_{kind}.json', {'type': 'create:crushing', 'ingredients': [{'item': f'ctccore:{pre}compressed_{kind}'}],
            'processing_time': 400, 'results': [{'id': out if t == 0 else f'ctccore:{TIERS[t - 1]}compressed_{kind}', 'count': 9}]})
    key = f'block.ctccore.{n}'
    if key not in lang: add.append(f'  "{key}": "{(pre[:-1].title() + " ") if pre else ""}Compressed Cobblestone",\n')
if add:
    at = raw.index('  "block.ctccore.compressed_deepslate"'); open(lang_p, 'w').write(raw[:at] + ''.join(add) + raw[at:])
p = os.path.join(R, 'data/minecraft/tags/block/mineable/pickaxe.json'); tag = json.load(open(p))
for pre in TIERS:
    v = f'ctccore:{pre}compressed_cobblestone'
    if v not in tag['values']: tag['values'].append(v)
json.dump(tag, open(p, 'w'), indent=2)
for n, letter, tier in ((7, 'C', 'double'), (9, 'Q', 'quadruple'), (15, 'Q', 'pentuple')):
    p = os.path.join(R, f'data/ctccore/recipe/cutter_ring_{n}.json'); d = json.load(open(p)); d['key'][letter] = {'tag': f'ctccore:compressed_stone/{tier}'}; json.dump(d, open(p, 'w'), indent=2)
