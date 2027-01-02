"""The plates of the Grand Cog, drawn from scratch: python3 tools/machines/grand.py"""
import random, os
from PIL import Image
OUT = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/ctccore/textures/machine/')

def soft(rnd, n, cell, amp):
    g = [[rnd.uniform(-amp, amp) for _ in range(n // cell)] for _ in range(n // cell)]
    return lambda x, y: g[y // cell % (n // cell)][x // cell % (n // cell)]

def plate(name, base, n=32, tile=32, seam=-20, edge=11, amp=3, seed=1, fleck=.05, offset=False):
    rnd = random.Random(seed); a = soft(rnd, n, 4, amp); b = soft(rnd, n, 2, amp * .7)
    im = Image.new('RGBA', (n, n)); 
    shade = {}
    for y in range(n):
        for x in range(n):
            X = x + (tile // 2 if offset and (y // tile) % 2 else 0)
            tx, ty = X % tile, y % tile
            k = ((X // tile) % (n // tile), y // tile)
            shade.setdefault(k, rnd.uniform(-5, 5) if tile < n else 0)
            d = shade[k] + a(x, y) + b(x, y) + rnd.uniform(-1.5, 1.5)
            if tx == 0 or ty == 0: d += seam
            elif tx == 1 or ty == 1: d += edge
            elif tx == tile - 1 or ty == tile - 1: d -= 7
            elif rnd.random() < fleck: d += rnd.choice((-9, 8))
            im.putpixel((x, y), tuple(max(0, min(255, round(c + d))) for c in base) + (255,))
    im.save(OUT + name + '.png')

def metal(name, base, n=16, seed=3):
    """Cast brass without rivets: a bright upper edge, a dark lower one, small patches between."""
    rnd = random.Random(seed); im = Image.new('RGBA', (n, n)); a = soft(rnd, n, 4, 7); b = soft(rnd, n, 2, 5)
    for y in range(n):
        for x in range(n):
            d = a(x, y) + b(x, y) + rnd.uniform(-2, 2) + (20 if y < 2 else -24 if y == n - 1 else -12 if y == n - 2 else 0) + (7 if x == 0 else -7 if x == n - 1 else 0)
            im.putpixel((x, y), tuple(max(0, min(255, round(c + d * k))) for c, k in zip(base, (1, .92, .6))) + (255,))
    im.save(OUT + name + '.png')

def gem(name, lo, mid, hi, n=16, seed=5):
    """A cube of Matter: bright edges, a darker heart, one shine."""
    rnd = random.Random(seed); im = Image.new('RGBA', (n, n))
    for y in range(n):
        for x in range(n):
            e = min(x, y, n - 1 - x, n - 1 - y); c = hi if e < 1 else mid if e < 3 or (x + y) % 9 == 4 else lo
            if (x, y) in ((4, 4), (5, 4), (4, 5)): c = hi
            j = rnd.uniform(-6, 6); im.putpixel((x, y), tuple(max(0, min(255, round(v + j))) for v in c) + (255,))
    im.save(OUT + name + '.png')

gem('matter', (98, 40, 176), (128, 58, 214), (186, 120, 255))
gem('matter_dark', (38, 18, 72), (56, 28, 104), (104, 62, 176))
gem('matter_cyan', (38, 168, 186), (64, 212, 226), (176, 255, 255))
plate('grand', (98, 95, 104), seed=4)
plate('grand_dark', (62, 61, 69), n=16, tile=16, seam=-10, edge=7, amp=2, seed=8)
plate('grand_floor', (118, 114, 121), tile=16, seam=-17, edge=6, seed=6, offset=True)
metal('grand_brass', (222, 168, 66))
metal('grand_bronze', (156, 106, 44), seed=5)
