"""3.4: the four sealed sites on the planets. The floor of the fight is y = F, radius 16; planet/PlanetSites.java puts them down."""
import sys, math; sys.path.insert(0, __file__.rsplit('/', 1)[0])
import vox
from vox import Vox
from t2 import st, slab, CH, face
vox.COL.update({'northstar:moon_stone': '8f939c', 'northstar:polished_moon_stone': 'a2a6b0', 'northstar:moon_deep_stone': '5d6068', 'northstar:moon_sand': 'a9acb4', 'northstar:titanium_plating': 'c4cad6', 'northstar:titanium_sheetmetal': 'b2bac8', 'northstar:titanium_pillar': 'bcc4d0', 'northstar:moon_stone_lamp': 'gd8ecff', 'northstar:lunar_sapphire_block': 'g4c86ff',
    'northstar:mars_stone': '9a4a30', 'northstar:mars_deep_stone': '6a3022', 'northstar:mars_sand': 'c0683e', 'northstar:martian_steel_plating': '7a5a58', 'northstar:martian_steel_sheetmetal': '8a6662', 'northstar:martian_steel_large_plating': '725250', 'northstar:martian_steel_grate': '5a4444', 'northstar:martian_steel_lamp': 'gffa060',
    'northstar:venus_stone': 'a08a5a', 'northstar:venus_deep_stone': '6e5e40', 'northstar:venus_stone_bricks': '97814f', 'northstar:polished_venus_stone': 'a8925e', 'northstar:venus_stone_pillar': 'a28c58', 'northstar:venus_stone_lamp': 'gd8ff70', 'slime_block': '70c05a', 'lime_stained_glass': 'g90e030', 'lime_concrete': '5ea818', 'green_concrete': '495b24',
    'northstar:mercury_stone': '6a6262', 'northstar:mercury_deep_stone': '453f40', 'northstar:mercury_stone_bricks': '5c5555', 'northstar:polished_mercury_stone': '766d6d', 'northstar:mercury_stone_lamp': 'gffd070', 'northstar:tungsten_plating': '3c4250', 'northstar:tungsten_grate': '343a46',
    'red_sandstone': 'b5621f', 'cut_red_sandstone': 'bd651f', 'smooth_red_sandstone': 'b5611f', 'chiseled_red_sandstone': 'b7601c', 'terracotta': '985e44', 'orange_terracotta': 'a25426', 'cut_copper': 'bf6b50', 'copper_block': 'c06c4f', 'exposed_cut_copper': '9a7965', 'oxidized_cut_copper': '4f997e', 'coarse_dirt': '77553b', 'campfire': 'gff9040', 'lava': 'gff7010', 'sandstone': 'd8cb9b', 'black_stained_glass_pane': '191919'})
OUT = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/planet/'
N, C, F = 57, 28, 10
LANT = 'lantern[hanging=false,waterlogged=false]'
def chest(v, x, z, f, y=F + 1): v.set(x, y, z, f'chest[facing={f},type=single,waterlogged=false]')
def crater(v, m, deep, sand):
    """the ground: a round plate that goes down into the soil, with an uneven rim"""
    v.island((C, F - 2, C), 27, 9, [deep] * 3 + [m] * 2, .35); v.disc((C, F - 1, C), 25, deep); v.disc((C, F, C), 25, sand)

def moon():
    v = Vox(N, 50, N, 21); S, P, D = 'northstar:moon_stone', 'northstar:polished_moon_stone', 'northstar:moon_deep_stone'; T, TS = 'northstar:titanium_plating', 'northstar:titanium_sheetmetal'
    crater(v, S, D, ['northstar:moon_sand', 'northstar:moon_sand', S])
    v.disc((C, F, C), 17, [P] * 6 + [S]); v.disc((C, F, C), 17, T, 16); v.disc((C, F, C), 11, 'blue_concrete', 10); v.disc((C, F, C), 5, T, 4); v.disc((C, F, C), 3, 'blue_concrete')
    for i in range(8):      # lines from the middle out, lamps at the ends
        a = math.radians(i * 45); v.line((C + math.cos(a) * 5, F, C + math.sin(a) * 5), (C + math.cos(a) * 15, F, C + math.sin(a) * 15), 'light_blue_concrete' if i % 2 else TS); v.set(C + math.cos(a) * 15.5, F, C + math.sin(a) * 15.5, 'northstar:moon_stone_lamp')
    # the broken dish: a bowl that leans over the north side
    O = (C, F + 20, C - 17)
    def dish(x, y, z):      # the axis points up and to the south
        a = math.radians(38); u = y * math.cos(a) + z * math.sin(a); return u < -4.5 and not (x > 7 and y > -4) and not (math.sin(x * 1.7 + z) * math.sin(y * 1.3 + x * .4) > .93)
    def skin(p):
        x, y, z = p[0] - O[0], p[1] - O[1], p[2] - O[2]; a = math.degrees(math.atan2(z, x)) % 30; return 'waxed_oxidized_cut_copper' if a < 4 else 'light_gray_concrete' if (x * x + y * y + z * z) ** .5 < 16.3 else TS
    v.ball(O, 17, skin, 2.0, dish)
    a = math.radians(38); foc = (O[0], O[1] - 1, O[2] + 1); low = (O[0], O[1] - math.cos(a) * 16, O[2] - math.sin(a) * 16)
    for q in (-1, 0, 1): v.line((O[0] + q * 11, O[1] - 5 - abs(q) * 1, O[2] - 11 + abs(q) * 6), foc, 'northstar:titanium_pillar[axis=y]')
    v.ball(tuple(map(int, foc)), 2.2, 'northstar:lunar_sapphire_block'); v.ball(tuple(map(int, foc)), 2.2, T, 1.0, lambda x, y, z: y > 0)
    for q in (-1, 1):       # the fork that carries it
        v.line((C + q * 9, F, C - 24), (C + q * 7, F + 11, C - 24), T, 1.2); v.line((C + q * 14, F, C - 17), (C + q * 8, F + 8, C - 21), T, .8)
    v.cyl((C, F - 1, C - 24), 4, 7, P); v.cyl((C, F + 6, C - 24), 3, 2, T)
    # four masts with sapphire lamps, one of them fell over
    for i, (dx, dz) in enumerate(((19, 8), (-19, 8), (19, -7), (-19, -7))):
        x, z = C + dx, C + dz; v.cyl((x, F, z), 2, 2, P); v.cyl((x, F + 2, z), 1, 1, T)
        if i == 1: v.line((x, F + 3, z), (x + 4, F + 1, z + 12), 'northstar:titanium_pillar[axis=z]', .6); v.ball((x + 4, F + 1, z + 13), 1.3, 'northstar:lunar_sapphire_block'); continue
        v.line((x, F + 3, z), (x, F + 13, z), 'northstar:titanium_pillar[axis=y]'); v.ball((x, F + 15, z), 1.4, 'northstar:lunar_sapphire_block')
        for k in range(3): v.set(x + (1 if k % 2 else -1), F + 6 + k * 3, z, 'iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]')
    # the control room in the south-west, half under the dust
    for x in range(-23, -13):
        for z in range(11, 20):
            if math.hypot(x, z) > 25.5: continue
            for y in range(0, 6):
                e = x in (-23, -14) or z in (11, 19) or y in (0, 5); v.set(C + x, F + y, C + z, (TS if y != 3 else 'light_blue_stained_glass' if (x + z) % 3 else TS) if e and y not in (0,) else P if y == 0 else None)
    for y in (1, 2, 3): v.set(C - 14, F + y, C + 14, None); v.set(C - 14, F + y, C + 15, None)
    v.set(C - 20, F + 1, C + 12, 'create:andesite_casing'); v.set(C - 19, F + 1, C + 12, 'create:brass_casing'); v.set(C - 20, F + 2, C + 12, 'light_blue_stained_glass'); v.set(C - 18, F + 5, C + 15, 'northstar:moon_stone_lamp'); chest(v, C - 17, C + 12, 'south')
    chest(v, C + 6, C - 20, 'south'); chest(v, C - 6, C - 20, 'south')
    for i in range(9):      # small craters and boulders on the plate
        a = v.r.random() * 6.3; r = 20 + v.r.random() * 4; v.ball((int(C + math.cos(a) * r), F, int(C + math.sin(a) * r)), .8 + v.r.random() * 1.4, [S, D])
    return v

def mars():
    v = Vox(N, 44, N, 22); S, D = 'northstar:mars_stone', 'northstar:mars_deep_stone'; ST, PL, GR = 'northstar:martian_steel_sheetmetal', 'northstar:martian_steel_plating', 'northstar:martian_steel_grate'
    crater(v, S, D, ['northstar:mars_sand'] * 5 + [S])
    v.disc((C, F, C), 17, ['cut_red_sandstone'] * 5 + ['smooth_red_sandstone', 'northstar:mars_sand']); v.disc((C, F, C), 17, PL, 16)
    # a cog in the floor
    v.disc((C, F, C), 9, PL, 6.6); v.disc((C, F, C), 4, 'waxed_cut_copper', 3); v.disc((C, F, C), 3, PL)
    for i in range(10): a = math.radians(i * 36); v.line((C + math.cos(a) * 9, F, C + math.sin(a) * 9), (C + math.cos(a) * 11.4, F, C + math.sin(a) * 11.4), PL, .7)
    for i in range(5): a = math.radians(i * 72 + 18); v.line((C + math.cos(a) * 3, F, C + math.sin(a) * 3), (C + math.cos(a) * 7, F, C + math.sin(a) * 7), 'waxed_cut_copper')
    for i in range(8): a = math.radians(i * 45 + 22); v.set(C + math.cos(a) * 14, F, C + math.sin(a) * 14, 'northstar:martian_steel_lamp')
    # the blast furnace in the north: a fat tower with a glowing mouth, half buried
    x0, z0 = C, C - 22
    for y in range(0, 19):
        r = 7.2 - (y / 19) ** 1.5 * 2.6; m = PL if y in (0, 1, 7, 8, 13, 18) else ['terracotta'] * 3 + ['orange_terracotta'] * 2 + [ST]
        v.disc((x0, F + y, z0), r, m); v.disc((x0, F + y, z0), r - 1.6, None if y > 1 else 'magma_block')
    v.disc((x0, F + 19, z0), 6, PL, 3.4)
    for x in range(-2, 3):
        for y in range(1, 6 - abs(x) // 2): 
            for z in range(4, 9): v.set(x0 + x, F + y, z0 + z, None)
    for x in range(-3, 4): v.set(x0 + x, F + 6 - abs(x) // 2, z0 + 7, PL); v.set(x0 + x, F + 1, z0 + 2, 'magma_block')
    for q in (-3, 3):
        for y in range(1, 6): v.set(x0 + q, F + y, z0 + 7, PL)
    for x in range(-3, 4):
        for z in range(-3, 4): v.set(x0 + x, F + 1, z0 + z, 'magma_block' if (x + z) % 3 else 'shroomlight')
    # chimneys, one broken off
    for i, (dx, dz, h) in enumerate(((11, -19, 24), (-11, -19, 15), (15, -14, 19))):
        for y in range(-2, h): v.cyl((C + dx, F + y, C + dz), 2.2, 1, PL if y % 6 == 0 else ['terracotta', 'orange_terracotta', 'terracotta']); v.disc((C + dx, F + y, C + dz), 1, None if y > h - 4 else 'terracotta')
        v.disc((C + dx, F + h, C + dz), 2.8, PL, 1.4) if i != 1 else None
    v.line((C - 13, F + 1, C - 13), (C - 19, F + 1, C - 3), 'terracotta', 1.9); v.line((C - 13, F + 1, C - 13), (C - 19, F + 1, C - 3), None, .8)       # what fell down
    # a pipe bridge over the arena
    for q in (-1, 1): v.line((C + q * 19, F, C + 6), (C + q * 19, F + 13, C + 6), PL, 1); v.ball((C + q * 19, F + 14, C + 6), 1.8, 'waxed_cut_copper')
    v.line((C - 19, F + 14, C + 6), (C + 19, F + 14, C + 6), 'waxed_exposed_cut_copper', 1.1)
    for x in range(-14, 15, 7): v.line((C + x, F + 13, C + 6), (C + x, F + 10, C + 6), CH); v.set(C + x, F + 9, C + 6, 'northstar:martian_steel_lamp')
    # moulds and ingots in the east, dunes over the south wall
    for i in range(3):
        x, z = C + 20, C - 6 + i * 5; v.box((x - 1, F + 1, z - 1), (x + 1, F + 1, z + 1), PL); v.set(x, F + 1, z, 'magma_block'); v.box((x + 2, F + 1, z), (x + 3, F + 1 + i % 2, z + 1), 'waxed_copper_block')
    for i in range(40):
        a = math.radians(30 + v.r.random() * 120); r = 19 + v.r.random() * 5; v.ball((int(C + math.cos(a) * r), F, int(C + math.sin(a) * r)), 1 + v.r.random() * 1.8, ['northstar:mars_sand'], None, lambda x, y, z: y >= 0, .8)
    for a in (55, 125): ra = math.radians(a); v.line((C + math.cos(ra) * 21, F, C + math.sin(ra) * 21), (C + math.cos(ra) * 20, F + 7, C + math.sin(ra) * 20), 'cut_red_sandstone', 1.2); v.set(C + math.cos(ra) * 20, F + 9, C + math.sin(ra) * 20, 'northstar:martian_steel_lamp')
    chest(v, C + 6, C - 17, 'south'); chest(v, C - 6, C - 17, 'south'); chest(v, C + 23, C + 4, 'west')
    return v

def venus():
    v = Vox(N, 44, N, 23); S, D, B, Q = 'northstar:venus_stone', 'northstar:venus_deep_stone', 'northstar:venus_stone_bricks', 'northstar:polished_venus_stone'; CU, OX = 'waxed_cut_copper', 'waxed_oxidized_cut_copper'
    crater(v, S, D, [S, S, 'northstar:venus_stone', D])
    v.disc((C, F, C), 17, [B] * 5 + [Q]); v.disc((C, F, C), 17, OX, 16)
    # acid under glass: a ring and four arms; it is only light, nobody falls in
    for r0, r1 in ((8, 9.4),): v.disc((C, F, C), r1, 'lime_stained_glass', r0); v.disc((C, F - 1, C), r1, 'verdant_froglight', r0)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for r in range(9, 16): v.set(C + dx * r, F, C + dz * r, 'lime_stained_glass'); v.set(C + dx * r, F - 1, C + dz * r, 'verdant_froglight' if r % 2 else 'lime_concrete')
    v.disc((C, F, C), 4, OX, 3); v.disc((C, F, C), 3, Q)
    # three tanks with acid in the north, on legs, with pipes
    for i, (dx, dz, r, h) in enumerate(((0, -22, 5, 12), (-12, -19, 4, 9), (12, -19, 4, 15))):
        x, z = C + dx, C + dz
        for q in range(4): a = math.radians(45 + q * 90); v.line((x + math.cos(a) * (r - 1), F, z + math.sin(a) * (r - 1)), (x + math.cos(a) * (r - 1), F + 4, z + math.sin(a) * (r - 1)), 'create:industrial_iron_block')
        v.cyl((x, F + 4, z), r, 1, CU); v.cyl((x, F + 5, z), r, h - 2, 'lime_stained_glass', r - 1); v.cyl((x, F + 5, z), r - 1, h - 5, ['slime_block', 'verdant_froglight', 'slime_block', 'lime_concrete']); v.cyl((x, F + 3 + h, z), r + .6, 2, CU)
        for y in (8, 11, 14):
            if y < h + 2: v.cyl((x, F + y, z), r + .4, 1, OX, r - 1)
        v.ball((x, F + 5 + h, z), r - .6, CU, None, lambda a, b, c: b >= 0, .6); v.cyl((x, F + 6 + h, z), 1, 4, 'create:industrial_iron_block')
    v.line((C - 12, F + 18, C - 19), (C - 12, F + 21, C - 19), CU, .7); v.line((C - 12, F + 21, C - 19), (C, F + 21, C - 22), CU, .7); v.line((C, F + 21, C - 22), (C, F + 18, C - 22), CU, .7)
    v.line((C + 12, F + 8, C - 15), (C + 12, F + 8, C - 11), OX, .6); v.line((C + 12, F + 8, C - 11), (C + 20, F + 8, C - 3), OX, .6); v.line((C + 20, F + 8, C - 3), (C + 20, F, C - 3), OX, .6)
    v.line((C - 12, F + 7, C - 15), (C - 20, F + 7, C - 3), OX, .6); v.line((C - 20, F + 7, C - 3), (C - 20, F, C - 3), OX, .6)
    # a still in the south-east and one that burst in the south-west
    x, z = C + 18, C + 10; v.cyl((x, F + 1, z), 3, 1, 'create:industrial_iron_block'); v.ball((x, F + 5, z), 3.4, CU); v.line((x, F + 8, z), (x, F + 12, z), CU, .8); v.line((x, F + 12, z), (x + 4, F + 9, z + 3), CU, .5); v.set(x, F + 1, z - 3, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]')
    x, z = C - 18, C + 11; v.cyl((x, F + 1, z), 3.6, 5, 'lime_stained_glass', 2.6); v.disc((x, F, z), 4.6, ['slime_block', 'lime_concrete', 'green_concrete'])
    for i in range(16):
        a = v.r.random() * 6.3; v.set(x + math.cos(a) * 3.4, F + 3 + v.r.random() * 3, z + math.sin(a) * 3.4, None); v.set(x + math.cos(a) * (4 + v.r.random() * 3), F, z + math.sin(a) * (4 + v.r.random() * 3), ['slime_block', 'lime_concrete'])
    # fungus and columns
    for i in range(10):
        a = math.radians(i * 36 + 18)
        if 230 < i * 36 + 18 < 310: continue
        x, z = C + math.cos(a) * 21.6, C + math.sin(a) * 21.6; h = 3 + int(v.r.random() * 6); v.line((x, F, z), (x, F + h, z), 'northstar:venus_stone_pillar[axis=y]', .6); v.set(x, F + h + 1, z, 'northstar:venus_stone_lamp' if i % 2 else 'northstar:spike_fungus_block')
    chest(v, C + 5, C - 16, 'south'); chest(v, C - 5, C - 16, 'south'); chest(v, C + 21, C + 6, 'west')
    return v
vox.COL['northstar:spike_fungus_block'] = 'b06a9c'

def mercury():
    v = Vox(N, 48, N, 24); S, D, B, Q = 'northstar:mercury_stone', 'northstar:mercury_deep_stone', 'northstar:mercury_stone_bricks', 'northstar:polished_mercury_stone'; TU = 'northstar:tungsten_plating'
    crater(v, S, D, [S, S, D])
    v.disc((C, F, C), 17, [Q] * 5 + [B]); v.disc((C, F, C), 17, 'gold_block', 16); v.disc((C, F, C), 7, 'gold_block', 6); v.disc((C, F, C), 6, 'smooth_quartz')
    for i in range(16):     # a sun in the floor
        a = math.radians(i * 22.5); L = 14 if i % 2 == 0 else 10.5; v.line((C + math.cos(a) * 7.6, F, C + math.sin(a) * 7.6), (C + math.cos(a) * L, F, C + math.sin(a) * L), 'orange_concrete' if i % 2 else 'yellow_concrete'); v.set(C + math.cos(a) * L, F, C + math.sin(a) * L, 'northstar:mercury_stone_lamp')
    # the sun collector: a tower in the north with a burning ball between two claws
    x0, z0 = C, C - 21
    for y in range(0, 20): v.disc((x0, F + y, z0), 5.4 - y * .13, TU if y % 6 == 0 else [B] * 4 + [Q]); 
    v.cyl((x0, F + 1, z0), 2, 12, None)
    for y in range(1, 5):
        for x in (-1, 0, 1): 
            for z in range(3, 7): v.set(x0 + x, F + y, z0 + z, None) if y < 4 or x == 0 else None
    v.disc((x0, F + 20, z0), 6, 'gold_block', 3); v.disc((x0, F + 20, z0), 3, TU)
    O = (x0, F + 28, z0); v.ball(O, 4.4, ['shroomlight', 'glowstone', 'ochre_froglight', 'shroomlight', 'magma_block'])
    for a in range(0, 360, 90):
        ra = math.radians(a + 45); p = None
        for t in range(0, 12):
            e = math.radians(-80 + t * 12); q = (O[0] + math.cos(ra) * math.cos(e) * 7.4, O[1] + math.sin(e) * 7.4, O[2] + math.sin(ra) * math.cos(e) * 7.4)
            if p: v.line(p, q, 'waxed_cut_copper' if t < 9 else 'gold_block', .6)
            p = q
    v.hoop(O, 9, 'gold_block', (16, 10), .4)
    # mirrors: six big ones around, turned to the ball; you hide behind them
    for a in (10, 50, 90, 130, 170):
        ra = math.radians(a); x, z = C + math.cos(ra) * 20.5, C + math.sin(ra) * 20.5; tx, tz = -math.sin(ra), math.cos(ra)
        v.line((x, F, z), (x, F + 4, z), TU, .8)
        for w in range(-3, 4):
            for h in range(0, 8):
                e = abs(w) == 3 or h in (0, 7); lean = (h - 3) * .35; px, pz = x + tx * w - math.cos(ra) * -lean, z + tz * w - math.sin(ra) * -lean
                if a == 130 and h > 4 and w > -1: continue        # one is broken
                v.set(px, F + 4 + h, pz, 'gold_block' if e else 'white_stained_glass'); v.set(px + math.cos(ra) * 1.0, F + 4 + h, pz + math.sin(ra) * 1.0, TU)
    # four short walls on the floor: shade from the flares
    for a in (45, 135, 225, 315):
        ra = math.radians(a); tx, tz = -math.sin(ra), math.cos(ra)
        for w in (-1, 0, 1):
            for y in (1, 2, 3): v.set(C + math.cos(ra) * 11.5 + tx * w, F + y, C + math.sin(ra) * 11.5 + tz * w, TU if y == 3 else B)
    chest(v, C, C - 23, 'south'); chest(v, C + 8, C - 20, 'south'); chest(v, C - 8, C - 20, 'south')
    return v
if __name__ == '__main__':
    import os; os.makedirs(OUT, exist_ok=True)
    from PIL import Image
    sheet = Image.new('RGB', (2200, 1500))
    for i, (name, fn) in enumerate((('moon', moon), ('mars', mars), ('venus', venus), ('mercury', mercury))):
        v = fn()
        for y in range(1, 5):   # the way to the middle stays free
            assert all(v.get(C + x, F + y, C + z) is None for x in range(-8, 9) for z in range(-8, 9) if x * x + z * z < 64), name
        v.set(C, F, C, 'lodestone')
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, {'moon': 'northstar:moon_stone_lamp', 'mars': 'northstar:martian_steel_lamp', 'venus': 'northstar:venus_stone_lamp', 'mercury': 'northstar:mercury_stone_lamp'}[name])
        sheet.paste(v.view(None, yaw=28, pitch=26, k=13, W=1100, H=750, bg={'moon': (20, 22, 34), 'mars': (214, 150, 110), 'venus': (206, 186, 110), 'mercury': (40, 32, 30)}[name]), (i % 2 * 1100, i // 2 * 750))
        if 'save' in sys.argv: v.save(OUT + name + '.nbt')
    sheet.save('/tmp/sites.png')
