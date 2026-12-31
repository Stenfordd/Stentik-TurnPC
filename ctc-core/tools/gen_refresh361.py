# 3.6.1: the textures that had fallen behind: the Wall's blocks, the planets' ores and a few plain items. 16 x 16, drawn pixel by pixel.
import math, random, os, sys
from PIL import Image
T = 'src/main/resources/assets/ctccore/textures/'
OLD = sys.argv[1] if len(sys.argv) > 1 else T + 'block/'   # the ores keep the stone they lie in
def hx(h, a=255): return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)
def new(c=None): return Image.new('RGBA', (16, 16), hx(c) if c else (0, 0, 0, 0))
def pal(s): return [hx(x) for x in s.split()]
def ramp(p, v): return p[max(0, min(len(p) - 1, int(round(v))))]
def grid(rows, colors, m=None, ox=0, oy=0):
    m = m or new()
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in colors and 0 <= x + ox < 16 and 0 <= y + oy < 16: m.putpixel((x + ox, y + oy), hx(colors[c]))
    return m
def field(seed, amp=1.0):
    """Soft noise that joins at the edges."""
    r = random.Random(seed); g = [[r.random() for _ in range(4)] for _ in range(4)]; f = [[r.random() for _ in range(16)] for _ in range(16)]
    def at(x, y):
        a, b = x / 4, y / 4; i, j = int(a), int(b); u, v = a - i, b - j
        q = lambda i, j: g[j % 4][i % 4]
        return ((q(i, j) * (1 - u) + q(i + 1, j) * u) * (1 - v) + (q(i, j + 1) * (1 - u) + q(i + 1, j + 1) * u) * v - .5) * 2 * amp + (f[y][x] - .5) * amp * .7
    return at
def rivet(m, x, y, hi, mid, lo):
    m.putpixel((x, y), hx(hi)); m.putpixel((x + 1, y), hx(mid)); m.putpixel((x, y + 1), hx(mid)); m.putpixel((x + 1, y + 1), hx(lo))

# ---- the Wall
def plate():
    p = pal('44474F 565A63 666A73 757983 7F838D 9296A0 ACB0B9'); n = field(11); m = new()
    for y in range(16):
        for x in range(16): m.putpixel((x, y), ramp(p, 3.3 + n(x, y) * .55))
    for i in range(16):
        m.putpixel((i, 0), p[5] if i % 7 else p[6]); m.putpixel((0, i), p[4]); m.putpixel((i, 15), p[0]); m.putpixel((15, i), p[0]); m.putpixel((i, 14), p[2]) if i < 15 else 0
    for x in range(1, 15): m.putpixel((x, 8), p[1]); m.putpixel((x, 9), p[5] if (x * 5) % 3 else p[4])   # the seam between two sheets
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)): rivet(m, x, y, 'C2C6CE', '8A8E98', '3A3D45')
    for x, y, k in ((7, 3, 5), (8, 4, 5), (9, 12, 5), (10, 13, 5)): m.putpixel((x, y), p[k])
    return m
def foundation():
    p = pal('17181D 1F2127 272A31 30333B 3A3E47 474C56'); n = field(23, 1.1); m = new()
    # two courses of dressed stone, half a stone apart
    for y in range(16):
        for x in range(16):
            cy = y % 8; cx = (x + (0 if y < 8 else 8)) % 16; v = 2.6 + n(x, y)
            if cy == 0: v = 4.2 + n(x, y) * .6
            elif cx == 0: v = 3.8 + n(x, y) * .5
            elif cy == 6: v = 1.5
            elif cx == 14: v = 1.6
            if cy == 7 or cx == 15: v = 0
            m.putpixel((x, y), ramp(p, v))
    for x, y in ((4, 3), (5, 4), (5, 5), (12, 11), (11, 12), (3, 12)): m.putpixel((x, y), p[1])
    m.putpixel((6, 5), p[4]); m.putpixel((12, 12), p[4])
    return m
def gate():
    m = new(); b = pal('2A2D34 5B616C 8A919D 4A4F59')
    def bar_v(x):
        for y in range(16):
            for i in range(3): m.putpixel((x + i, y), [b[1], b[2], b[0]][i])
    def bar_h(y):
        for x in range(16):
            for i in range(3): m.putpixel((x, y + i), [b[2], b[1], b[0]][i])
    bar_v(2); bar_v(10); bar_h(2); bar_h(10)
    for x in (2, 10):
        for y in (2, 10):   # a riveted cross
            for i in range(3):
                for j in range(3): m.putpixel((x + i, y + j), hx('6E7581'))
            m.putpixel((x + 1, y + 1), hx('C9D0DB')); m.putpixel((x + 2, y + 2), b[0]); m.putpixel((x + 2, y + 1), b[3]); m.putpixel((x + 1, y + 2), b[3])
    return m
def lamp():
    p = pal('3A3D45 565A63 757983 9A9EA8'); m = new()
    for y in range(16):
        for x in range(16):
            d = min(x, y, 15 - x, 15 - y)
            if d == 0: c = p[3] if x + y < 15 else p[0]
            elif d == 1: c = p[2]
            elif d == 2: c = p[0]
            elif d == 3: c = hx('A8661E')
            else:
                r = math.hypot(x - 7.5, y - 7.5)
                c = hx('FFFBE0') if r < 2.3 else hx('FFF0B0') if r < 3.6 else hx('FFDD80') if r < 4.8 else hx('F2B450')
            m.putpixel((x, y), c)
    for i in range(4, 12): m.putpixel((i, 5), hx('B8802E')); m.putpixel((i, 10), hx('B8802E'))   # two bars in front of the glass
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)): rivet(m, x, y, 'B4BBC6', '7D8491', '2F333B')
    return m
def band(cols, seed, patina=None, rv=('F8E2A0', 'C9973F', '4A300E')):
    p = pal(cols); n = field(seed, .8); m = new()
    prof = [1, 4, 5, 4, 3, 3, 1, 5, 4, 1, 3, 3, 3, 2, 2, 0]   # two rolled edges and a raised belt
    for y in range(16):
        for x in range(16): m.putpixel((x, y), ramp(p, prof[y] + n(x, y) * .45 * (y not in (0, 6, 9, 15))))
    for x in (1, 5, 9, 13): rivet(m, x, 3, *rv); rivet(m, x, 11, *rv)
    if patina:
        r = random.Random(5)
        for x in (2, 7, 11):
            for k in range(r.randint(2, 3)):
                y = 13 - 0 + (k - 1)
                if y < 16: m.putpixel((x, y), hx(patina[k % len(patina)]))
        for x, y in ((3, 8), (4, 8), (12, 8), (8, 5)): m.putpixel((x, y), hx(patina[(x + y) % len(patina)]))
    return m

# ---- ores: the stone stays, the old specks go, new shapes lie in it with a shadow under them
def ore(name, shapes, colors, dark):
    base = Image.open(OLD + name + '_ore.png').convert('RGBA'); glow = Image.open(OLD + name + '_ore_glow.png').convert('RGBA')
    old = {(x, y) for x in range(16) for y in range(16) if glow.getpixel((x, y))[3] > 0}
    # also the shaded pixels around the old specks: anything more colourful than the stone
    px = sorted(sum(base.getpixel((x, y))[:3]) for x in range(16) for y in range(16) if (x, y) not in old); mid = px[len(px) // 2]
    stone = base.copy(); r = random.Random(3)
    def sat(c): return max(c[:3]) - min(c[:3])
    avg = sorted(sat(base.getpixel((x, y))) for x in range(16) for y in range(16) if (x, y) not in old)[100]
    bad = old | {(x, y) for x in range(16) for y in range(16) if sat(base.getpixel((x, y))) > avg + 22 or abs(sum(base.getpixel((x, y))[:3]) - mid) > 110}
    good = [(x, y) for x in range(16) for y in range(16) if (x, y) not in bad]
    for x, y in bad:
        near = sorted(good, key=lambda q: (abs(q[1] - y) * 2 + abs(q[0] - x), q))[:4]; stone.putpixel((x, y), base.getpixel(near[r.randrange(len(near))]))
    g = new()
    for rows, ox, oy in shapes:
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                X, Y = (x + ox) % 16, (y + oy) % 16
                if c == '#':
                    q = stone.getpixel((X, Y)); stone.putpixel((X, Y), tuple(int(v * .55) for v in q[:3]) + (255,)) if dark else 0
                elif c in colors:
                    stone.putpixel((X, Y), hx(colors[c])); g.putpixel((X, Y), hx(colors[c]))
    stone.save(T + f'block/{name}_ore.png'); g.save(T + f'block/{name}_ore_glow.png')

ore('selenite', [   # upright shards
    (['.a..', '.ab.', 'aab.', 'abc#', '.bc#', '..##'], 2, 1), (['..a', '.ab', '.bc', '#c#'], 10, 2), (['a....', 'ab.a.', 'abaab', '.bcbc', '..###'], 9, 9), (['.a', 'ab', 'bc', '##'], 3, 10)],
    {'a': 'F6FBFF', 'b': 'BFD6EA', 'c': '7F9BB8'}, True)
ore('solarite', [   # little suns
    (['..a..', '.bab.', 'aawaa', '.bab.', '#.c.#'], 1, 1), (['.a.', 'awb', '.c#'], 11, 3), (['.b.a.', '..a..', 'bawab', '.cac.', '..#..'], 9, 9), (['.a.', 'bwa', '#c.'], 3, 11)],
    {'w': 'FFF6C0', 'a': 'FFB838', 'b': 'F08A20', 'c': 'A8480E'}, True)
ore('sulfurite', [   # stepped cubes
    (['aab..', 'abb..', 'abcaa', '#cbab', '..#bc', '...##'], 1, 2), (['aab', 'abc', '#c#'], 11, 1), (['.aab.', 'aabb.', 'abbc.', '#cc##'], 9, 9), (['ab', 'bc', '##'], 3, 11), (['ab', '#c'], 7, 7)],
    {'a': 'FFF27A', 'b': 'E0C22C', 'c': '94780E'}, True)

# ---- items
grid(['.......kk.......',
      '......kwak......',
      '......kwaak.....',
      '...kk.kwaak.....',
      '..kwakkwaak.....',
      '..kwabkwabk.kk..',
      '..kwabkwabkkwak.',
      '...kabkaabkwabk.',
      '...kabbaabkwabk.',
      '...kabbabbkabbk.',
      '....kabbbbabbk..',
      '....kcbbbbbbck..',
      '...kdcccbbccdk..',
      '...kddcccccddk..',
      '....kkkkkkkkk...',
      '................'], {'k': '33465A', 'w': 'FFFFFF', 'a': 'DCEAF6', 'b': 'A9C3DC', 'c': '7F8FA3', 'd': '59677A'}).save(T + 'item/selenite.png')
grid(['................',
      '.......kk.......',
      '...k..kaak..k...',
      '..kak.kaak.kak..',
      '...kbkkaakkbk...',
      '....kbawwabk....',
      '..kkkawwwwakkk..',
      '.kaaawwffwwaabk.',
      '.kbaawwffwwbbck.',
      '..kkkawwwbbkkk..',
      '....kbabbbck....',
      '...kbkkbckkck...',
      '..kbk.kbck.kck..',
      '...k..kcck..k...',
      '.......kk.......',
      '................'], {'k': '5A2206', 'f': 'FFFFF0', 'w': 'FFE68A', 'a': 'FFB838', 'b': 'EE8420', 'c': 'B4500E'}).save(T + 'item/solarite.png')
grid(['................',
      '................',
      '......kkkkk.....',
      '.....kwwaabk....',
      '....kwaaabbk....',
      '....kaaabbck....',
      '..kkkaabbbckkk..',
      '.kwwakbbbckwabk.',
      '.kwaabkccckaabk.',
      'kkaabbckkkwaabck',
      'kwabbbcwwkaabbck',
      'kaabbckwaakbbcck',
      'kabbcckaabbkccdk',
      '.kccdkabbbccddk.',
      '..kkkkkkkkkkkk..',
      '................'], {'k': '4A3A06', 'w': 'FFFBB0', 'a': 'F8DE50', 'b': 'D8B428', 'c': 'A07E14', 'd': '6E540A'}).save(T + 'item/sulfurite.png')
grid(['................',
      '....kk....kk....',
      '...kwak..kwak...',
      '...kabkkkkabk...',
      '..kwabkddkwabk..',
      '..kabbkddkabbk..',
      '.kwabkdppdkwabk.',
      '.kabbkdppdkabbk.',
      '.kabckdpqdkabck.',
      '.kabckdqqdkabck.',
      '..kabckddkabck..',
      '..kabckddkabck..',
      '...kbckkkkbck...',
      '....kbk..kbk....',
      '.....k....k.....',
      '................'], {'k': '06262E', 'w': 'B8FFF6', 'a': '46D6D6', 'b': '1E9AAA', 'c': '126A7C', 'd': '4A1838', 'p': 'E8609A', 'q': 'A83470'}).save(T + 'item/abyssal_gill.png')
grid(['................',
      '..kkkkkkkkkkkk..',
      '.kwaaaakkaaaabk.',
      '.kaabbbkkbbbbbk.',
      '.kabbrbkkbrbbck.',
      '.kabbbbkkbbbbck.',
      '.kabbbkkkkbbbck.',
      '.kkkkkkgfkkkkkk.',
      '.kkkkkkfgkkkkkk.',
      '.kabbbkkkkbbbck.',
      '.kabbbbkkbbrbck.',
      '.kabrbbkkbbbbck.',
      '.kabbbbkkbbbbck.',
      '.kbccccwkccccdk.',
      '..kkkkkkkkkkkk..',
      '................'], {'k': '3A0606', 'w': 'FF9A88', 'a': 'F04A3A', 'b': 'C41E16', 'c': '8E1010', 'd': '640A0A', 'r': 'FF8070', 'g': 'FFD0A0', 'f': 'FF6A40'}).save(T + 'item/compressed_redstone.png')
for n, m in dict(wall_plate=plate(), wall_foundation=foundation(), wall_gate=gate(), wall_lamp=lamp(),
                 wall_brass_band=band('4E3210 7A5220 A5772E C4933C DDB152 F2D27C', 31), wall_copper_band=band('5A2412 88401F AE5A32 C97046 DE8B60 F0AC84', 37, ['5FA890', '7CC4A8', '4A8A78'], ('F8D0B0', 'C97046', '4A1C0C'))).items(): m.save(T + f'block/{n}.png')
print('ok')
