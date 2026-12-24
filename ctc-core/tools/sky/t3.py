import sys, math; sys.path.insert(0, __file__.rsplit('/', 1)[0])
from vox import Vox
import t2; from t2 import ROCK, CH, pier, slab
RES = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/'
N, C, F = 81, 40, 20

def spire():
    """Storm Spire: a tesla tower over the arena, legs outside, coil and storm on top"""
    v = Vox(N, 108, N, 21)
    v.island((C, F - 2, C), 28, 18, ['smooth_basalt'] * 4 + ['deepslate'] * 3 + ['tuff', 'cobbled_deepslate'], .7)
    v.disc((C, F - 1, C), 27, 'polished_deepslate'); v.disc((C, F, C), 27, 'create:industrial_iron_block'); v.disc((C, F, C), 23, ['polished_deepslate'] * 5 + ['deepslate_tiles'] * 2)
    v.disc((C, F, C), 23, 'waxed_oxidized_cut_copper', 22); v.disc((C, F, C), 16, 'waxed_cut_copper', 15); v.disc((C, F, C), 8, 'waxed_cut_copper', 7)
    for i in range(8):   # lightning in the floor
        a = math.radians(i * 45 + 22.5); p = None
        for r in range(8, 23, 3):
            q = (C + math.cos(a + (.13 if r // 3 % 2 else -.13)) * r, F, C + math.sin(a + (.13 if r // 3 % 2 else -.13)) * r)
            if p: v.line(p, q, 'light_blue_concrete')
            p = q
            v.set(*q, 'sea_lantern')
    v.disc((C, F, C), 5, 'light_blue_concrete'); v.disc((C, F, C), 4, 'create:industrial_iron_block')
    # six legs that lean in and carry the platform
    for i in range(6):
        a = math.radians(i * 60); f = lambda r, y: (C + math.cos(a) * r, F + y, C + math.sin(a) * r)
        v.line(f(26, 0), f(25, 14), 'create:industrial_iron_block', 1.7); v.line(f(25, 14), f(12, 34), 'create:industrial_iron_block', 1.5); v.line(f(12, 34), f(6, 50), 'create:industrial_iron_block', 1.2)
        for r, y in ((26, 1), (25, 14), (12, 34)): v.ball(tuple(map(round, f(r, y))), 2.6, 'waxed_cut_copper')
        b = math.radians(i * 60 + 60); g = lambda r, y: (C + math.cos(b) * r, F + y, C + math.sin(b) * r)
        v.line(f(25, 14), g(25, 14), 'waxed_weathered_cut_copper', .6); v.line(f(18.5, 24), g(18.5, 24), 'waxed_weathered_cut_copper', .6); v.line(f(12, 34), g(12, 34), 'waxed_cut_copper', .8)
        if i % 2 == 0: v.line(f(25, 14), g(18.5, 24), 'chain[axis=y,waterlogged=false]'); v.line(f(18.5, 24), g(12, 34), 'iron_bars')
        for y in range(2, 12, 3): v.set(*f(23.7 + .02 * y, y), 'soul_lantern[hanging=false,waterlogged=false]')
    # the tower: core of glass and light, coils
    v.cyl((C, F + 30, C), 9, 2, 'polished_deepslate'); v.cyl((C, F + 32, C), 8, 1, 'waxed_cut_copper'); v.cyl((C, F + 29, C), 6, 1, 'waxed_cut_copper'); v.ball((C, F + 28, C), 2.6, 'sea_lantern'); v.line((C, F + 22, C), (C, F + 26, C), 'lightning_rod[facing=down,powered=false,waterlogged=false]')
    v.cyl((C, F + 33, C), 4, 32, 'light_blue_stained_glass'); v.cyl((C, F + 33, C), 2.4, 32, ['sea_lantern', 'light_blue_concrete', 'pearlescent_froglight'])
    for y in range(33, 65, 2): v.cyl((C, F + y, C), 5.2, 1, 'waxed_copper_block', 3.9)
    for y in (42, 52): v.cyl((C, F + y, C), 7, 2, 'create:industrial_iron_block', 4); v.cyl((C, F + y, C), 8, 1, 'gold_block', 6.6)
    for y, r in ((66, 12), (73, 8.5)):   # two big rings on top
        for i in range(720):
            a = math.radians(i / 2); v.ball((round(C + math.cos(a) * r), F + y, round(C + math.sin(a) * r)), 1.8, 'waxed_cut_copper' if y == 66 else 'waxed_exposed_cut_copper') if i % 6 == 0 else None
        for i in range(8): a = math.radians(i * 45); v.line((C, F + y, C), (C + math.cos(a) * r, F + y, C + math.sin(a) * r), 'create:industrial_iron_block')
    v.cyl((C, F + 65, C), 3, 14, 'create:industrial_iron_block'); v.ball((C, F + 80, C), 4, ['sea_lantern', 'light_blue_stained_glass', 'light_blue_stained_glass']); v.line((C, F + 84, C), (C, F + 87, C), 'lightning_rod[facing=up,powered=false,waterlogged=false]')
    # frozen lightning from the rings to the legs
    for i in range(6):
        a = math.radians(i * 60 + 30); p = (C + math.cos(a) * 13.5, F + 66, C + math.sin(a) * 13.5)
        for t in range(1, 8):
            r = 13.5 + t * 1.5; q = (C + math.cos(a) * r + v.r.uniform(-2.2, 2.2), F + 66 - t * 5.2, C + math.sin(a) * r + v.r.uniform(-2.2, 2.2)); v.line(p, q, ['light_blue_stained_glass', 'light_blue_stained_glass', 'pearlescent_froglight']); p = q
    pier(v, 'create:industrial_iron_block', 'waxed_cut_copper', 'soul_lantern[hanging=false,waterlogged=false]', 3, 25, 40)
    v.set(C, F, C, 'lodestone')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, 'sea_lantern')
    return v

ROMAN = {12: ['X.X.I.I', 'X.X.I.I', '.X..I.I', 'X.X.I.I', 'X.X.I.I'], 3: ['I.I.I'] * 5, 6: ['V...V.I', 'V...V.I', 'V...V.I', '.V.V..I', '..V...I'], 9: ['I.X.X', 'I.X.X', 'I..X.', 'I.X.X', 'I.X.X']}
def cathedral():
    """Chrono Cathedral: a broken nave with a clock as wide as the arena; the floor is a clock face too"""
    v = Vox(N, 92, N, 22)
    W = ['calcite'] * 5 + ['smooth_quartz'] * 3 + ['quartz_bricks']; D = ['deepslate_tiles'] * 4 + ['deepslate_bricks'] * 2
    v.island((C, F - 2, C), 30, 18, ['calcite'] * 3 + ['tuff'] * 3 + ['deepslate'] * 3 + ['amethyst_block'], .5)
    v.disc((C, F - 1, C), 28, 'polished_deepslate'); v.disc((C, F, C), 28, 'deepslate_tiles'); v.disc((C, F, C), 23, W); v.disc((C, F, C), 23, 'gold_block', 22); v.disc((C, F, C), 17, 'polished_blackstone', 16.2); v.disc((C, F, C), 6, 'gold_block', 5)
    for i in range(60):
        a = math.radians(i * 6); 
        for r in ((18, 19, 20, 21) if i % 5 == 0 else (21,)): v.set(C + math.cos(a) * r, F, C + math.sin(a) * r, 'gold_block' if i % 5 == 0 else 'polished_blackstone')
    v.line((C, F, C), (C + 9, F, C - 11), 'polished_blackstone', .8); v.line((C, F, C), (C - 14, F, C - 4), 'polished_blackstone'); v.disc((C, F, C), 4, 'polished_blackstone'); v.disc((C, F, C), 2.6, 'purple_concrete')
    # the front wall with the great clock, z = C - 27
    Z = C - 27
    for x in range(-22, 23):
        top = 52 - abs(x) * 1.15 if abs(x) < 20 else 40
        for y in range(1, int(top) + 1):
            for dz in (0, 1, 2): v.set(C + x, F + y, Z + dz, W if (abs(x) + y) % 9 else D)
        for k in range(2): v.set(C + x, F + int(top) + 1 + k, Z + 1, 'waxed_oxidized_cut_copper')
    o = (C, F + 24, Z + 3)
    for x in range(-17, 18):
        for y in range(-17, 18):
            d = math.hypot(x, y)
            if d > 16.4: continue
            m = 'gold_block' if d > 14.8 else 'polished_blackstone' if d > 13.8 else 'white_concrete' if d > 5 else 'ochre_froglight' if d > 3.6 else 'purple_stained_glass'
            v.set(C + x, o[1] + y, o[2], m)
            if d <= 13.8: v.set(C + x, o[1] + y, o[2] - 1, 'ochre_froglight' if (x + y) % 3 == 0 else 'smooth_quartz')
    for i in range(12):
        a = math.radians(i * 30); v.line((C + math.sin(a) * 11.4, o[1] + math.cos(a) * 11.4, o[2]), (C + math.sin(a) * 13.4, o[1] + math.cos(a) * 13.4, o[2]), 'polished_blackstone', .8 if i % 3 == 0 else 0)
    for h, rows in ROMAN.items():
        a = math.radians(h * 30); cx, cy = C + math.sin(a) * 8.6, o[1] + math.cos(a) * 8.6; w = len(rows[0])
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '.': v.set(cx - w / 2 + .5 + i, cy + 2 - j, o[2], 'polished_blackstone')
    for (a, L, r) in ((-38, 12.5, .8), (62, 8.5, 1.0)): ra = math.radians(a); v.line((C, o[1], o[2] + 1), (C + math.sin(ra) * L, o[1] + math.cos(ra) * L, o[2] + 1), 'waxed_oxidized_cut_copper', 0); v.line((C, o[1], o[2] + 2), (C + math.sin(ra) * L * .8, o[1] + math.cos(ra) * L * .8, o[2] + 2), 'waxed_cut_copper', 0)
    v.ball((C, o[1], o[2] + 2), 1.6, 'gold_block')
    # towers beside it with pointed roofs
    for q in (-1, 1):
        x = C + q * 25; v.box((x - 4, F + 1, Z - 2), (x + 4, F + 50, Z + 6), W, True)
        for y in (12, 26, 40):
            for dx in range(-4, 5):
                for dz in range(-2, 7): 
                    if abs(dx) == 4 or dz in (-2, 6): v.set(x + dx, F + y, Z + dz, 'waxed_cut_copper')
        for y0 in (15, 29, 42):   # tall windows
            for y in range(y0, y0 + 8): v.set(x, F + y, Z + 6, 'purple_stained_glass'); v.set(x, F + y, Z + 5, 'ochre_froglight' if y % 4 == 0 else None); [v.set(x + e, F + y, Z + 6, 'magenta_stained_glass') for e in (-1, 1) if y < y0 + 6]
        for i in range(16):
            r = 5 - i * .33
            for dx in range(-5, 6):
                for dz in range(-5, 6):
                    if max(abs(dx), abs(dz)) <= r: v.set(x + dx, F + 51 + i, Z + 2 + dz, 'waxed_oxidized_cut_copper' if i % 5 else 'waxed_cut_copper')
        v.line((x, F + 67, Z + 2), (x, F + 70, Z + 2), 'gold_block')
        for dx in (-4, 4):
            for dz in (-2, 6): v.line((x + dx, F + 51, Z + dz), (x + dx, F + 57, Z + dz), 'quartz_pillar[axis=y]'); v.set(x + dx, F + 58, Z + dz, 'gold_block')
    # the broken nave: pointed arches over the arena, each more ruined than the last
    for k, z in enumerate((-15, -2, 11)):
        cut = (0, 9, 20)[k]
        for q in (-1, 1):
            x = C + q * 25; v.box((x - 1, F + 1, C + z - 1), (x + 1, F + 24, C + z + 1), W); v.box((x - 2, F + 1, C + z - 2), (x + 2, F + 3, C + z + 2), 'deepslate_tiles'); v.box((x - 2, F + 24, C + z - 2), (x + 2, F + 25, C + z + 2), 'waxed_cut_copper')
            for t in range(0, 41):
                a = t / 40; px = q * 25 * math.cos(a * math.pi / 2) ** .8; py = 25 + 21 * math.sin(a * math.pi / 2) ** 1.1
                if q > 0 and t > 40 - cut * 1.6: continue
                v.line((C + px, F + py, C + z - 1), (C + px, F + py, C + z + 1), D if t % 8 else 'gold_block', 1)
            v.line((x + q * 8, F - 1, C + z), (x + q, F + 20, C + z), W, .8); v.box((x + q * 8 - 1, F - 6, C + z - 1), (x + q * 8 + 1, F + 8, C + z + 1), W)
            v.set(x - q * 2, F + 9, C + z, 'gold_block'); v.set(x - q * 2, F + 8, C + z, 'lantern[hanging=true,waterlogged=false]')
    # pieces that hang in stopped time
    for i in range(20):
        a = v.r.random() * 3.14; r = v.r.uniform(12, 24); y = v.r.uniform(30, 52); v.ball((round(C + math.cos(a) * r), F + round(y), round(C + 6 + math.sin(a) * r * .7)), v.r.choice((.8, 1, 1.5)), W + ['purple_stained_glass'])
    for (x, y, z, r, t) in ((-20, 46, 4, 5, (80, 20)), (21, 50, -4, 6, (75, -25)), (17, 40, 16, 4, (30, 50))):   # cogs
        at = v.hoop((C + x, F + y, C + z), r, 'gold_block', t, .8); v.hoop((C + x, F + y, C + z), r * .35, 'waxed_cut_copper', t, .8)
        for i in range(8): a = math.radians(i * 45); v.line(at(a, r * .35), at(a, r + 1.8), 'gold_block')
    # the pendulum
    v.line((C, F + 47, C - 8), (C + 7, F + 19, C - 14), 'gold_block'); v.ball((C + 7, F + 17, C - 14), 2.8, 'gold_block'); v.ball((C + 7, F + 17, C - 14), 1.6, 'purple_stained_glass')
    pier(v, W, 'polished_blackstone', 'lantern[hanging=false,waterlogged=false]', 3, 27, 40)
    v.set(C, F, C, 'lodestone')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, 'sea_lantern')
    return v

GATES = [(math.radians(-90 + d)) for d in (-72, -24, 24)] + [math.radians(90 + d) for d in (30, -30)]   # three to Tier 2 in the north, two to Tier 3 in the south
def harbour():
    """High Harbour: the second hub, right above the first one; five gates"""
    n, c, f = 65, 32, 22; v = Vox(n, 60, n, 23)
    P = ['spruce_planks'] * 4 + ['stripped_spruce_log[axis=x]']; ST = ['stone_bricks'] * 3 + ['polished_andesite'] * 2
    v.island((c, f - 2, c), 21, 17, ['deepslate'] * 3 + ['andesite'] * 4 + ['tuff'] * 2 + ['moss_block'], .5)
    v.disc((c, f - 1, c), 22, 'polished_andesite'); v.disc((c, f, c), 22, 'stone_bricks'); v.disc((c, f, c), 20.6, P); v.disc((c, f, c), 14, 'create:brass_block', 13.2); v.disc((c, f, c), 13, ST); v.disc((c, f, c), 5, 'create:brass_block', 4); v.disc((c, f, c), 4, 'polished_deepslate')
    for i in range(32): a = math.radians(i * 11.25); v.line((c + math.cos(a) * 5, f, c + math.sin(a) * 5), (c + math.cos(a) * (12 if i % 4 == 0 else 8), f, c + math.sin(a) * (12 if i % 4 == 0 else 8)), 'create:brass_block' if i % 4 == 0 else 'waxed_cut_copper') if i % 2 == 0 else None   # wind rose
    mats = (('blue_concrete', 'waxed_oxidized_cut_copper', 'sea_lantern'), ('prismarine_bricks', 'dark_prismarine', 'sea_lantern'), ('polished_blackstone_bricks', 'gold_block', 'shroomlight'), ('create:industrial_iron_block', 'waxed_cut_copper', 'sea_lantern'), ('smooth_quartz', 'gold_block', 'ochre_froglight'))
    for a, (m, t, l) in zip(GATES, mats):
        gx, gz = round(c + math.cos(a) * 17), round(c + math.sin(a) * 17); tx, tz = -math.sin(a), math.cos(a)
        v.disc((gx, f, gz), 3.4, m); v.disc((gx, f, gz), 2, t); v.set(gx, f, gz, 'lodestone')
        ox, oz = c + math.cos(a) * 21, c + math.sin(a) * 21
        for i in range(200):   # a round gate behind each lodestone
            b = math.radians(i * 1.8); u, y = math.cos(b) * 5, math.sin(b) * 5
            if y < -4.4: continue
            for k in (0, .8): v.set(ox + tx * u + math.cos(a) * k, f + 5 + y, oz + tz * u + math.sin(a) * k, t if i % 25 < 5 else m)
        for i in range(6): b = math.radians(i * 60 + 30); v.set(ox + tx * math.cos(b) * 5, f + 5 + math.sin(b) * 5, oz + tz * math.cos(b) * 5, l)
    # rail with lamps
    for i in range(720):
        a = math.radians(i / 2); x, z = c + math.cos(a) * 22, c + math.sin(a) * 22
        if v.get(round(x), f + 1, round(z)) is None: v.set(x, f + 1, z, 'spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]' if i % 45 else 'create:brass_casing')
        if i % 45 == 0: v.set(x, f + 2, z, 'lantern[hanging=false,waterlogged=false]')
    # masts with sails over the middle, a mooring arm on both sides
    for q in (-1, 1):
        x = c + q * 9; v.line((x, f + 1, c), (x, f + 30, c), 'stripped_dark_oak_log[axis=y]'); v.disc((x, f + 1, c), 1.5, 'create:brass_casing')
        for (y, w) in ((26, 6), (15, 8)):
            v.line((x, f + y, c - w), (x, f + y, c + w), 'stripped_spruce_log[axis=z]')
            for zz in range(-w + 1, w):
                for h in range(1, 9): bulge = 2.4 * math.sin(h / 9 * math.pi) * math.cos(zz / w * 1.3); v.set(x + q * (bulge + .4), f + y - h, c + zz, 'white_wool' if (zz + 40) % 5 else 'light_blue_wool')
        v.disc((x, f + 28, c), 2.2, 'spruce_planks', .5); v.set(x, f + 31, c, 'create:brass_block'); v.set(x, f + 32, c, 'end_rod[facing=up]')
        for s in range(9): v.box((c + q * (22 + s), f, c - 2), (c + q * (22 + s), f, c + 2), P)
        for s in (24, 30): v.line((c + q * s, f, c), (c + q * s, f - 7, c), 'stripped_dark_oak_log[axis=y]'); v.set(c + q * s, f + 1, c - 2, 'lantern[hanging=false,waterlogged=false]'); v.set(c + q * s, f + 1, c + 2, 'lantern[hanging=false,waterlogged=false]')
        for y in range(1, 4): v.set(c + q * 22, f + y, c, None); v.set(c + q * 22, f + y, c - 1, None); v.set(c + q * 22, f + y, c + 1, None)
    v.line((c - 9, f + 27, c), (c + 9, f + 27, c), 'chain[axis=x,waterlogged=false]'); v.ball((c, f + 24, c), 2.2, ['create:brass_block', 'ochre_froglight']); v.line((c, f + 26, c), (c, f + 27, c), CH)
    v.set(c, f, c, 'lodestone')
    return v
if __name__ == '__main__':
    import os
    for d in ('sky_t3', 'sky_t2'): os.makedirs(RES + d, exist_ok=True)
    for name, fn, turn, path in (('storm_spire', spire, 1, 'sky_t3/sky_t3_storm_spire'), ('chrono_cathedral', cathedral, 3, 'sky_t3/sky_t3_chrono_cathedral'), ('high_harbour', harbour, 0, 'sky_t2/sky_high_harbour')):
        v = fn(); v.view(f'/tmp/{name}.png', yaw=28, pitch=22, k=8 if name == 'storm_spire' else 9)
        if 'save' in sys.argv: v.turn(turn).save(RES + path + '.nbt')
