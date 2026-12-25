"""3.5 The Endless Crown: the arena of the last sealed ruin (2500 north, Y 195). A round floor in the ring of a broken crown, four
balconies for those who fell, three stones where the party picks a boon. The gate to it stands in the High Harbour (SkyHarbour)."""
import sys, math, os; sys.path.insert(0, __file__.rsplit('/', 1)[0])
from vox import Vox
import vox
vox.COL.update({'crying_obsidian': 'g3a1a6a', 'budding': '8460ba', 'waxed_weathered_cut_copper': '6d916b', 'end_stone_brick': 'dae0a2', 'purpur': 'a97da9'})
RES = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/sky/'
N, F, R = 77, 24, 24          # size, height of the floor inside the piece, radius of the fight
def crown():
    c = N // 2; v = Vox(N, 66, N, 77); r = v.r
    v.island((c, F - 2, c), 24, 20, ['obsidian'] * 2 + ['blackstone'] * 4 + ['deepslate'] * 3 + ['crying_obsidian'], .5)
    v.disc((c, F - 1, c), 27, 'polished_blackstone_bricks')
    v.disc((c, F, c), 27, 'polished_blackstone'); v.disc((c, F, c), 25, ['polished_blackstone_bricks'] * 7 + ['blackstone'])
    # the floor: rings of gold and purpur, eight rays, a star in the middle
    v.disc((c, F, c), 24.2, 'gold_block', 23.4); v.disc((c, F, c), 17, 'purpur_block', 15.6); v.disc((c, F, c), 16.4, 'crying_obsidian', 15.9)
    v.disc((c, F, c), 9.3, 'gold_block', 8.6); v.disc((c, F, c), 8.6, 'purpur_block', -1); v.disc((c, F, c), 5, 'end_stone_bricks')
    for i in range(16):
        a = math.radians(i * 22.5); v.line((c + math.cos(a) * 9, F, c + math.sin(a) * 9), (c + math.cos(a) * (23 if i % 2 == 0 else 15), F, c + math.sin(a) * (23 if i % 2 == 0 else 15)), 'gold_block' if i % 2 == 0 else 'crying_obsidian')
    for i in range(8):
        a = math.radians(i * 45 + 22.5); v.line((c, F, c), (c + math.cos(a) * 7.4, F, c + math.sin(a) * 7.4), 'amethyst_block')
        x, z = c + math.cos(a) * 20, c + math.sin(a) * 20
        v.disc((x, F, z), 1.3, 'purpur_block'); v.set(x, F, z, 'ochre_froglight')
    v.disc((c, F, c), 1.3, 'gold_block'); v.set(c, F, c, 'lodestone')
    # the crown: a band and twelve points that lean outwards, every third one broken
    for i in range(1440):
        a = math.radians(i / 4); x, z = c + math.cos(a) * 26, c + math.sin(a) * 26
        gate = min(abs((i / 4 - g + 180) % 360 - 180) for g in (45, 135, 225, 315)) < 7
        for y in range(1, 6):
            if gate and y < 5: continue
            v.set(x, F + y, z, 'gold_block' if y in (1, 5) else ('purpur_pillar[axis=y]' if i % 30 < 8 else 'polished_blackstone_bricks'))
        if i % 120 < 6 and not gate: v.set(c + math.cos(a) * 25.2, F + 3, c + math.sin(a) * 25.2, 'amethyst_block')
    for i in range(12):
        a = math.radians(i * 30); hgt = 25 if i % 3 == 0 else 17; broken = i in (4, 8)
        if broken: hgt = 9
        for y in range(6, 6 + hgt):
            k = (y - 6) / hgt; out = 26 + 5.5 * math.sin(k * math.pi * .62); wide = max(.6, 4.6 * (1 - k) ** .8)
            for s in range(-10, 11):
                q = s / 2
                if abs(q) > wide or broken and y > 11 + (s % 3): continue
                b = a + q / out; m = 'gold_block' if abs(q) > wide - 1 or r.random() < .06 else 'raw_gold_block' if r.random() < .12 else 'polished_blackstone_bricks' if k < .15 else 'gold_block'
                for t in (0, .8): v.set(c + math.cos(b) * (out + t), F + y, c + math.sin(b) * (out + t), m)
        if not broken:
            o = 26 + 5.5 * math.sin(math.pi * .62); x, y, z = c + math.cos(a) * o, F + 6 + hgt, c + math.sin(a) * o
            big = i % 3 == 0
            v.ball((x, y + 1, z), 2.3 if big else 1.4, 'amethyst_block' if i % 2 else 'purple_stained_glass'); v.set(x, y + 1, z, 'pearlescent_froglight')
            for k in range(3): v.set(x, y + 3 + k + (1 if big else 0), z, 'end_rod[facing=up]') if k == 0 else None
            j = c + math.cos(a) * 27.5, F + 9, c + math.sin(a) * 27.5
            v.ball(j, 1.6, ['amethyst_block', 'crying_obsidian']); v.set(c + math.cos(a) * 25.6, F + 9, c + math.sin(a) * 25.6, 'pearlescent_froglight')
        else:       # its tip lies on the island's edge
            for k in range(7): b = a + .22; v.set(c + math.cos(b) * (29 + k * .8), F + 1 + k * .25, c + math.sin(b) * (29 + k * .8), 'gold_block' if k % 3 else 'raw_gold_block')
    # four balconies in the gaps, with a rail and a lamp
    for g in (45, 135, 225, 315):
        a = math.radians(g); x, z = c + math.cos(a) * 31, c + math.sin(a) * 31
        v.disc((x, F + 6, z), 4.6, 'purpur_block'); v.disc((x, F + 6, z), 3.2, 'end_stone_bricks'); v.disc((x, F + 5, z), 3.4, 'polished_blackstone_bricks'); v.disc((x, F + 4, z), 2, 'polished_blackstone_bricks')
        v.line((x, F + 4, z), (c + math.cos(a) * 25, F - 3, c + math.sin(a) * 25), 'obsidian', 1)
        for i in range(72):
            b = math.radians(i * 5); px, pz = x + math.cos(b) * 4.6, z + math.sin(b) * 4.6
            v.set(px, F + 7, pz, 'nether_brick_fence[east=false,north=false,south=false,waterlogged=false,west=false]')
        for q in (-1, 1):
            b = a + math.pi / 2 * q; px, pz = x + math.cos(b) * 4.6, z + math.sin(b) * 4.6
            for y in range(7, 10): v.set(px, F + y, pz, 'purpur_pillar[axis=y]')
            v.set(px, F + 10, pz, 'ochre_froglight')
        v.set(x, F + 6, z, 'pearlescent_froglight')
    # splinters around it
    for i in range(10):
        a = math.radians(i * 36 + 9); d = 33 + r.random() * 3; x, y, z = c + math.cos(a) * d, F - 8 + r.random() * 9, c + math.sin(a) * d
        v.ball((x, y, z), 1 + r.random(), ['crying_obsidian', 'obsidian', 'amethyst_block'])
    # nothing on the floor
    for x in range(N):
        for z in range(N):
            if math.hypot(x - c, z - c) < 24.4:
                for y in range(1, 5): v.set(x, F + y, z, None)
    return v
if __name__ == '__main__':
    v = crown(); c = N // 2
    holes = [(x, z) for x in range(N) for z in range(N) if math.hypot(x - c, z - c) < 25 and v.get(x, F, z) is None]; assert not holes, holes[:5]
    v.view('/tmp/endless.png', yaw=24, pitch=30, k=11, W=1300, H=1000)
    if 'save' in sys.argv: v.save(RES + 'sky_endless_crown.nbt')
