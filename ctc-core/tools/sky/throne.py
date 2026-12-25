"""3.5 The Last Throne: where the Void Herald, Awakened is fought (3400 north, Y 193). A round floor of pale end stone over the void,
its outer ring made of eight pieces that break away during the fight (r 15.5 to 27.5, see LastFight.sector), a broken ring gate in
the north where the giant rises, four balconies for those who fell."""
import sys, math; sys.path.insert(0, __file__.rsplit('/', 1)[0])
from vox import Vox
import vox
vox.COL.update({'crying_obsidian': 'g3a1a6a', 'end_stone_brick': 'dae0a2', 'purpur': 'a97da9', 'end_stone': 'dbde9e', 'black_concrete': '0b0c10', 'magenta_stained_glass': 'g8c3a9c', 'deepslate_tile': '363638', 'quartz': 'ece6df', 'chiseled_quartz': 'e4ddd2', 'calcite': 'dfe0dc', 'purple_stained_glass': 'g7a3fb4', 'black_stained_glass': '1a1a22'})
RES = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/sky/'
N, F, IN, OUT = 95, 26, 15.5, 27.5
def ang(x, z): return (math.degrees(math.atan2(z, x)) + 360) % 360
def throne():
    c = N // 2; v = Vox(N, 74, N, 91); r = v.r
    # under the heart of the floor hangs a long broken tooth
    v.island((c, F - 2, c), 14, 23, ['obsidian'] * 3 + ['crying_obsidian'] * 2 + ['black_concrete'] * 2 + ['end_stone'], .45)
    for x in range(N):
        for z in range(N):
            d = math.hypot(x - c, z - c); a = ang(x - c, z - c); q = abs((a + 22.5) % 45 - 22.5) * math.pi / 180 * d      # distance to the nearest seam (0, 45, ...)
            if d <= IN:
                m = 'end_stone_bricks' if r.random() < .82 else 'end_stone'
                if 14.4 < d: m = 'chiseled_quartz_block'
                elif 9.2 < d <= 10.4: m = 'crying_obsidian'
                elif 6.4 < d <= 7.2: m = 'quartz_block'
                elif d < 3: m = 'obsidian'
                v.set(x, F, z, m); v.set(x, F - 1, z, 'end_stone_bricks')
            elif d <= OUT and q > .8:
                m = 'deepslate_tiles' if r.random() < .8 else 'polished_blackstone_bricks'
                if d > OUT - 1.4: m = 'chiseled_quartz_block'
                elif d < IN + 1.6 or q < 1.9: m = 'obsidian'
                elif 21 < d <= 22: m = 'crying_obsidian'
                v.set(x, F, z, m)
                for y in range(1, 2 + int(3.5 * (1 - abs(d - 21.5) / 7) + r.random() * 2)): v.set(x, F - y, z, r.choice(['obsidian', 'obsidian', 'black_concrete', 'crying_obsidian', 'end_stone']))
    # eight rays in the heart, one lamp in every outer piece
    for i in range(8):
        a = math.radians(i * 45 + 22.5); v.line((c + math.cos(a) * 3, F, c + math.sin(a) * 3), (c + math.cos(a) * 13.6, F, c + math.sin(a) * 13.6), 'purpur_block')
        x, z = c + math.cos(a) * 24.4, c + math.sin(a) * 24.4; v.disc((x, F, z), 1.3, 'purpur_block'); v.set(x, F, z, 'pearlescent_froglight')
        x, z = c + math.cos(a) * 11.9, c + math.sin(a) * 11.9; v.set(x, F, z, 'pearlescent_froglight')
    v.set(c, F, c, 'lodestone')
    # the ring gate in the north: 23 across, broken at the top, with the night in it
    gz = c - 38; gy = F + 14; R = 21
    for i in range(1800):
        a = math.radians(i / 5); 
        if 62 < i / 5 < 97 or 118 < i / 5 < 128: continue
        for t in range(0, 9):
            q = R + t * .5; x, y = c + math.cos(a) * q, gy + math.sin(a) * q
            if y < F - 24: continue
            for dz in range(-2, 3):
                m = 'chiseled_quartz_block' if t in (0, 8) else 'crying_obsidian' if abs(dz) < 2 and t in (3, 4, 5) and int(i / 5) % 15 < 6 else 'obsidian' if r.random() < .8 else 'black_concrete'
                if abs(dz) == 2 and t in (0, 8): continue
                v.set(x, y, gz + dz, m)
    for i in range(24):        # studs of light around it
        a = math.radians(i * 15 + 7)
        if 62 < i * 15 + 7 < 97 or 118 < i * 15 + 7 < 128: continue
        v.ball((c + math.cos(a) * (R + 2), gy + math.sin(a) * (R + 2), gz + 2.6), 1.1, 'amethyst_block'); v.set(c + math.cos(a) * (R + 2), gy + math.sin(a) * (R + 2), gz + 3.6, 'pearlescent_froglight')
    for i, (dx, dy, dz, s) in enumerate(((3, 26, 3, 2.2), (-2, 30, -2, 1.6), (9, 29, 4, 1.4), (-14, 24, 5, 1.7), (6, 34, 0, 1.2))): v.ball((c + dx, gy + dy, gz + dz), s, ['obsidian', 'obsidian', 'crying_obsidian', 'chiseled_quartz_block'])
    # broken pillars that float around the floor, taller to the north
    for i in range(16):
        g = i * 22.5 + 11.25; a = math.radians(g)
        if 230 < g < 310: continue
        d = 32.5 + (i % 3) * 1.6; x, z = c + math.cos(a) * d, c + math.sin(a) * d; h = 9 + (i * 7) % 11; y0 = F - 6 + (i * 5) % 7
        for y in range(h):
            for px in range(-1, 2):
                for pz in range(-1, 2):
                    if y == h - 1 and r.random() < .5 or y == 0 and r.random() < .4: continue
                    v.set(x + px, y0 + y, z + pz, 'quartz_block' if y in (1, h - 2) else 'purpur_pillar[axis=y]' if abs(px) + abs(pz) < 2 else 'purpur_block')
        v.set(x, y0 + h, z, 'amethyst_block'); v.set(x, y0 + h + 1, z, 'end_rod[facing=up]')
        v.ball((x, y0 - 2, z), 1.5, ['obsidian', 'crying_obsidian'])
    # balconies
    for g in (45, 135, 225, 315):
        a = math.radians(g); x, z = c + math.cos(a) * 36, c + math.sin(a) * 36
        v.disc((x, F + 6, z), 4.6, 'chiseled_quartz_block'); v.disc((x, F + 6, z), 3.4, 'end_stone_bricks'); v.disc((x, F + 5, z), 3.6, 'obsidian'); v.disc((x, F + 4, z), 2.4, 'crying_obsidian'); v.disc((x, F + 3, z), 1.2, 'obsidian')
        for i in range(72):
            b = math.radians(i * 5); v.set(x + math.cos(b) * 4.6, F + 7, z + math.sin(b) * 4.6, 'nether_brick_fence[east=false,north=false,south=false,waterlogged=false,west=false]')
        v.set(x, F + 6, z, 'pearlescent_froglight')
        for y in range(7, 11): v.set(x, F + y, z, None)
    # splinters
    for i in range(26):
        a = math.radians(i * 13.8 + 5); d = 40 + r.random() * 6; y = F - 16 + r.random() * 34
        if 240 < math.degrees(a) % 360 < 300: continue
        v.ball((c + math.cos(a) * d, y, c + math.sin(a) * d), .8 + r.random() * 1.2, ['crying_obsidian', 'obsidian', 'end_stone', 'amethyst_block'])
    for x in range(N):
        for z in range(N):
            if math.hypot(x - c, z - c) < 29:
                for y in range(1, 8): v.set(x, F + y, z, None)
    return v
if __name__ == '__main__':
    v = throne()
    v.view('/tmp/throne.png', yaw=24, pitch=26, k=9, W=1300, H=1000)
    if 'save' in sys.argv: v.save(RES + 'sky_last_throne.nbt')
