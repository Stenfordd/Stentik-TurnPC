"""The materials of the Grand Cog, drawn from scratch, 16 pixels a block: python3 tools/machines/grand.py
Every box of the model starts at another tile of these sheets, so no two plates look the same."""
import random, os
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/ctccore/textures/machine/')
R = lambda s: [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in s.split()]
# dark to light; the shadows cold, the lights warm
STEEL = R('25242f 353441 474653 5b5965 716d76 8d8789 aea59e')
DARK = R('16161d 20202a 2b2b36 383742 484651 5e5a61 7b7472')
BRASS = R('5a3517 82501f a86f2a c68f3c dcac54 edca7c fbe6ae')
BRONZE = R('33190f 522a14 74401c 955a28 b37639 cf9753 e8bd7f')
COPPER = R('40180f 6a2a1a 93422a b95d3c d67c56 ec9f79 fcc7a6')
STONE = R('2b2932 3b3842 4d4953 605b64 746e75 8c8587 a79f9c')
WOOD = R('1d100b 2d1a10 412616 55341e 6b4427 835734 9f7046')

class Sheet:
    def __init__(s, n, pal, seed, base=3, amp=1.0):
        s.n, s.r, s.p = n, random.Random(seed), pal
        s.im = Image.new('RGBA', (n, n)); s.lv = [[0] * n for _ in range(n)]
        big = [[s.r.uniform(-1, 1) for _ in range(n // 4)] for _ in range(n // 4)]; mid = [[s.r.uniform(-1, 1) for _ in range(n // 2)] for _ in range(n // 2)]
        for y in range(n):
            for x in range(n): s.put(x, y, base + amp * (.55 * big[y // 4][x // 4] + .45 * mid[y // 2][x // 2]) + s.r.uniform(-.35, .35))
    def put(s, x, y, v, pal=None):
        x %= s.n; y %= s.n; p = pal or s.p; v = max(0, min(len(p) - 1, v)); s.lv[y][x] = v; s.im.putpixel((x, y), p[int(round(v))] + (255,))
    @staticmethod
    def mix(p, v):
        v = round(v * 3) / 3; i = min(int(v), len(p) - 2); k = v - i
        return tuple(round(a + (b - a) * k) for a, b in zip(p[i], p[i + 1]))
    def add(s, x, y, d): s.put(x, y, s.lv[y % s.n][x % s.n] + d)
    def bevel(s, x, y, w, h, hi=1.6, lo=-1.7, gap=True):
        for i in range(w):
            s.add(x + i, y + h - 1, lo); s.add(x + i, y + (1 if gap else 0), hi * s.r.uniform(.4, 1.1))
            if gap: s.put(x + i, y, s.r.uniform(.2, .9))
        for i in range(h):
            s.add(x + w - 1, y + i, lo * .7); s.add(x + (1 if gap else 0), y + i, hi * .6 * s.r.uniform(.4, 1.1))
            if gap: s.put(x, y + i, s.r.uniform(.2, .9))
    def rivet(s, x, y): s.put(x, y, 5.6); s.put(x + 1, y, 4.2); s.put(x, y + 1, 4.0); s.put(x + 1, y + 1, 1)
    def scratch(s, x, y, l):
        for i in range(l): s.add(x + i, y - i // 2, 1.5); s.add(x + i, y - i // 2 + 1, -.8)
    def rust(s, x, y, k):
        for _ in range(k): s.put(x, y, s.r.choice((0, 1, 1, 2)), RUST); x += s.r.choice((-1, 0, 1)); y += s.r.choice((0, 1))
    def save(s, name): s.im.save(OUT + name + '.png')

def plates(name, pal, seed, base=3, amp=1.0, rust=0, n=64):
    s = Sheet(n, pal, seed, base, amp); r = s.r
    kinds = (['plain'] * 5 + ['rivets'] * 5 + ['seam'] * 2 + ['scratch'] * 2 + ['vent', 'patch'])[:(n // 16) ** 2]; r.shuffle(kinds)
    for i, k in enumerate(kinds):
        x, y = i % (n // 16) * 16, i // (n // 16) * 16; d = r.uniform(-.6, .6)
        for a in range(16):
            for b in range(16): s.add(x + a, y + b, d)
        s.bevel(x, y, 16, 16)
        if k in ('rivets', 'vent', 'patch'):
            for a in (3, 12):
                for b in (3, 12): s.rivet(x + a, y + b)
        if k == 'seam':
            for a in range(1, 15): s.put(x + a, y + 8, .8); s.add(x + a, y + 9, 1.3)
            for a in (3, 8, 12): s.rivet(x + a, y + 5); s.rivet(x + a, y + 11)
        if k == 'vent':
            for b in (6, 8, 10):
                for a in range(4, 12): s.put(x + a, y + b, .3); s.add(x + a, y + b + 1, .9)
        if k == 'patch':
            for a in range(5, 12):
                for b in range(6, 11): s.add(x + a, y + b, .9)
            s.bevel(x + 5, y + 6, 7, 5, 1, -1.5, False)
        for _ in range(3 if k == 'scratch' else r.choice((0, 1))): s.scratch(x + r.randrange(2, 9), y + r.randrange(6, 14), r.randrange(3, 7))
        if r.random() < rust: s.rust(x + r.randrange(2, 13), y + r.choice((2, 3, 9)), r.randrange(3, 7))
    s.save(name)

RUST = R('5a2f1c 7a4223 94582f')
PATINA = R('1d4740 2c6a5b 42907a 62b299 8fd0b7 b6e5d1 d8f5e8')
def metal(name, pal, seed, base=3.4, spots=None, n=32):
    s = Sheet(n, pal, seed, base, 1.15); r = s.r
    for y in range(0, n, 8):
        for x in range(n): s.add(x, y, 1.0 * r.uniform(.2, 1.4)); s.add(x, y + 7, -1.3)
        for x in range(y // 8 % 2 * 8, n, 16): s.put(x + 3, y + 3, 6); s.put(x + 4, y + 3, 1.6); s.put(x + 3, y + 4, 1.6)
        x = r.randrange(n)
        for b in range(8): s.put(x, y + b, 1.4); s.add(x + 1, y + b, 1)
    for _ in range(n * n // 70): s.add(r.randrange(n), r.randrange(n), r.choice((-1.3, -1, 1.3)))
    if spots:
        for _ in range(n // 3):
            x, y = r.randrange(n), r.randrange(n)
            for _ in range(r.randrange(3, 10)): s.put(x, y, r.choice((1, 2, 3, 3, 4)), spots); x += r.choice((-1, 0, 1)); y += r.choice((-1, 0, 1))
    s.save(name)

def floor(name, seed, n=64):
    """Flagstones of several sizes, worn, one in a while cracked."""
    s = Sheet(n, STONE, seed, 3.2, 1.0); r = s.r
    for gy in range(0, n, 16):
        for gx in range(0, n, 16):
            for (x, y, w, h) in r.choice(([(0, 0, 16, 16)], [(0, 0, 16, 8), (0, 8, 16, 8)], [(0, 0, 8, 16), (8, 0, 8, 8), (8, 8, 8, 8)], [(0, 0, 16, 8), (0, 8, 8, 8), (8, 8, 8, 8)])):
                d = r.uniform(-.95, .8)
                for a in range(w):
                    for b in range(h): s.add(gx + x + a, gy + y + b, d)
                s.bevel(gx + x, gy + y, w, h, 1.0, -.8)
                if r.random() < .22:
                    a, b = gx + x + r.randrange(2, w - 2), gy + y + 1
                    for _ in range(h - 2): s.put(a, b, .8); s.add(a + 1, b, .7); a += r.choice((-1, 0, 0, 1)); b += 1
    s.save(name)

def bricks(name, seed, n=32):
    s = Sheet(n, DARK, seed, 3.3, 1.1); r = s.r
    for k, y in enumerate(range(0, n, 4)):
        for x in range(-4 if k % 2 else 0, n, 8):
            d = r.uniform(-1.1, 1.1)
            for a in range(8):
                for b in range(4): s.add(x + a, y + b, d)
            for a in range(8): s.put(x + a, y, .3); s.add(x + a, y + 1, 1.1)
            for b in range(4): s.put(x, y + b, .4)
    s.save(name)

def wood(name, seed, n=32):
    s = Sheet(n, WOOD, seed, 2.8, .8); r = s.r
    for y in range(0, n, 8):
        d = r.uniform(-.7, .7)
        for b in range(8):
            g = r.uniform(-.8, .8)
            for x in range(n): s.add(x, y + b, d + g * r.uniform(.5, 1.1))
        for x in range(n): s.put(x, y, .2); s.add(x, y + 1, 1.2)
        x = r.randrange(4, n - 4); s.rivet(x, y + 3)
    s.save(name)

def grate(name, seed, n=32):
    """Diamond plate: the walkway around the edge."""
    s = Sheet(n, DARK, seed, 3, .8)
    for y in range(n):
        for x in range(n):
            if (x + y) % 8 in (0, 1) and (x - y) % 8 < 4 and y % 4 < 3: s.add(x, y, 2)
            elif (x - y) % 8 in (4, 5) and (x + y) % 8 >= 4 and y % 4 < 3: s.add(x, y, 1.6)
    for y in (0, 16):
        for x in (0, 16): s.bevel(x, y, 16, 16, 1.2, -1.2)
    s.save(name)

def gem(name, lo, mid, hi, n=16, seed=5):
    """A cube of Matter: bright edges, a darker heart, facets and a shine."""
    rnd = random.Random(seed); im = Image.new('RGBA', (n, n))
    for y in range(n):
        for x in range(n):
            e = min(x, y, n - 1 - x, n - 1 - y); c = hi if e < 1 else mid if e < 3 or (x + y) % 9 == 4 or x + y < 11 else lo
            if (x, y) in ((4, 4), (5, 4), (4, 5), (4, 6), (11, 10)): c = (255, 255, 255)
            j = rnd.uniform(-9, 9); im.putpixel((x, y), tuple(max(0, min(255, round(v + j))) for v in c) + (255,))
    im.save(OUT + name + '.png')

plates('grand', STEEL, 4, 3.1, 1.0, .45)
plates('grand_dark', DARK, 8, 2.7, .9, .3)
plates('grand_copper', COPPER, 21, 3.2, 1.1, 0)
metal('grand_brass', BRASS, 3, 3.7)
metal('grand_bronze', BRONZE, 5, 3.2)
metal('grand_patina', COPPER, 9, 3.3, PATINA)
floor('grand_floor', 6)
bricks('grand_brick', 12)
wood('grand_wood', 14)
grate('grand_tread', 15)
gem('matter', (88, 34, 168), (128, 58, 214), (190, 126, 255))
gem('matter_dark', (30, 14, 60), (54, 26, 102), (112, 68, 186))
gem('matter_cyan', (28, 150, 172), (64, 208, 224), (180, 255, 255))
