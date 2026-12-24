import sys, math; sys.path.insert(0, __file__.rsplit('/', 1)[0])
from vox import Vox
OUT = '/home/claude/stentik-turnpc/ctc-core/src/main/resources/data/ctccore/structure/sky_t2/'
C, F, N = 40, 18, 81          # middle, floor height, size
ROCK = ['deepslate'] * 5 + ['tuff'] * 3 + ['cobbled_deepslate'] * 2 + ['smooth_basalt']
def st(b, f, half='bottom', shape='straight'): return f'{b}[facing={f},half={half},shape={shape},waterlogged=false]'
def slab(b, t='bottom'): return f'{b}[type={t},waterlogged=false]'
CH = 'chain[axis=y,waterlogged=false]'
def face(dx, dz): return ('east' if dx > 0 else 'west') if abs(dx) > abs(dz) else ('south' if dz > 0 else 'north')
def pier(v, mat, edge, lamp, w=3, z0=20, z1=40):
    """the way in from the south edge, on arches"""
    for z in range(C + z0, C + z1 + 1):
        for x in range(-w, w + 1):
            v.set(C + x, F, z, edge if abs(x) == w else mat); 
            if abs(x) < w: v.set(C + x, F - 1, z, edge)
            for y in range(1, 5): v.set(C + x, F + y, z, None)
        if (z - C) % 5 == 0:
            for q in (-w, w): v.set(C + q, F + 1, z, edge); v.set(C + q, F + 2, z, lamp)
    for z in range(C + z0, C + z1 + 1):
        k = (z - C - z0) % 10; d = int(5 - math.sqrt(max(0, 25 - (k - 5) ** 2)))
        for y in range(d + 1):
            for q in (-w + 1, w - 1): v.set(C + q, F - 2 - y + 0, z, edge) if d > 1 or y == 0 else None

def observatory():
    v = Vox(N, 72, N, 11)
    v.island((C, F - 2, C), 27, 17, ROCK + ['amethyst_block'], .5)
    for i in range(22):   # crystals hang from the rock
        a = v.r.random() * 6.3; r = 6 + v.r.random() * 15; x, z = C + math.cos(a) * r, C + math.sin(a) * r
        y = next((q for q in range(F) if v.get(int(x), q, int(z))), None)
        if y: v.line((x, y, z), (x + v.r.uniform(-1.5, 1.5), y - 3 - v.r.random() * 4, z + v.r.uniform(-1.5, 1.5)), ['amethyst_block', 'amethyst_block', 'purple_stained_glass'], .5 if i % 3 == 0 else 0)
    v.disc((C, F - 1, C), 26, 'polished_deepslate'); v.disc((C, F, C), 26, 'deepslate_tiles'); v.disc((C, F, C), 26, 'waxed_oxidized_cut_copper', 24)
    v.disc((C, F, C), 23, ['blue_concrete'] * 5 + ['lapis_block', 'blue_terracotta', 'blue_concrete'])                        # the night sky
    v.disc((C, F, C), 23, 'polished_blackstone', 22); v.disc((C, F, C), 15, 'waxed_cut_copper', 14); v.disc((C, F, C), 7, 'gold_block', 6); v.disc((C, F, C), 5.4, 'polished_deepslate')
    for i in range(24): a = math.radians(i * 15); v.set(C + math.cos(a) * 18.5, F, C + math.sin(a) * 18.5, 'gold_block' if i % 2 else 'white_concrete')
    for i in range(70): a = v.r.random() * 6.3; r = 8 + v.r.random() * 13; v.set(C + math.cos(a) * r, F, C + math.sin(a) * r, ['white_concrete', 'light_blue_concrete', 'pearlescent_froglight'])
    star = [(-17, -9), (-12, -13), (-8, -10), (-9, -5), (-14, -3)]; dip = [(9, -14), (13, -11), (16, -6), (12, -3), (17, 2)]; tri = [(-12, 9), (-5, 13), (-9, 18), (-12, 9)]; vee = [(8, 9), (12, 15), (17, 10)]
    for con in (star, dip, tri, vee):
        for p, q in zip(con, con[1:]): v.line((C + p[0], F, C + p[1]), (C + q[0], F, C + q[1]), 'light_blue_concrete')
        for p in con: v.set(C + p[0], F, C + p[1], 'sea_lantern')
    # pillars and the ring they carry
    for i in range(12):
        a = math.radians(i * 30 + 15); x, z = C + math.cos(a) * 24.6, C + math.sin(a) * 24.6
        for y in range(F, F + 16):
            m = 'polished_deepslate' if y in (F, F + 1, F + 14, F + 15) else 'quartz_pillar[axis=y]'
            for dx in (0, 1):
                for dz in (0, 1): v.set(int(x) + dx, y, int(z) + dz, m)
        for dx in range(-1, 3):
            for dz in range(-1, 3): v.set(int(x) + dx, F + 1, int(z) + dz, 'waxed_cut_copper'); v.set(int(x) + dx, F + 14, int(z) + dz, 'waxed_cut_copper')
    v.cyl((C, F + 16, C), 26, 3, 'deepslate_tiles', 23); v.disc((C, F + 17, C), 26.6, 'waxed_oxidized_cut_copper', 25); v.disc((C, F + 19, C), 26, 'waxed_cut_copper', 23)
    for i in range(48): a = math.radians(i * 7.5); v.set(C + math.cos(a) * 26.4, F + 16, C + math.sin(a) * 26.4, 'gold_block')
    # the dome: copper ribs, blue glass, open to the south with a slit for the telescope
    def dome(x, y, z): return y >= 0 and not (z > 3 and abs(math.degrees(math.atan2(x, z))) < 62)
    v.ball((C, F + 19, C), 25, None, 1.0, dome)
    for i in range(16):
        a = i * 22.5; ra = math.radians(a)
        if 30 < a < 150: continue
        for t in range(0, 91):
            e = math.radians(t); p = (C + math.cos(ra) * math.cos(e) * 25, F + 19 + math.sin(e) * 25, C + math.sin(ra) * math.cos(e) * 25); v.set(*p, 'waxed_oxidized_cut_copper')
    def panel(p):
        x, y, z = p[0] - C, p[1] - F - 19, p[2] - C; a = math.degrees(math.atan2(z, x)) % 22.5; e = math.degrees(math.asin(max(-1, min(1, y / 25))))
        if min(a, 22.5 - a) < 1.6 or abs(e % 22 - 11) < 1.6: return 'waxed_oxidized_cut_copper' if v.r.random() < .8 else 'waxed_weathered_cut_copper'
        return 'blue_stained_glass' if e < 60 else 'light_blue_stained_glass'
    slit = lambda x, y, z: dome(x, y, z) and not (abs(x) <= 4 and z < 2)
    v.ball((C, F + 19, C), 25, panel, 1.0, slit)
    for q in (-5, 5): v.ball((C, F + 19, C), 26, 'waxed_cut_copper', 2.0, lambda x, y, z, q=q: x == q and z < 4 and y >= 0)
    # telescope: stands at the back, looks out of the slit
    A, B = (C, F + 12, C - 18), (C, F + 47, C - 34); d = [(B[i] - A[i]) for i in range(3)]; L = math.sqrt(sum(q * q for q in d)); u = [q / L for q in d]
    pt = lambda t: tuple(A[i] + u[i] * t for i in range(3))
    v.line(pt(0), pt(L * .52), 'waxed_exposed_cut_copper', 2.4); v.line(pt(L * .5), pt(L), 'waxed_cut_copper', 3.3)
    for t in (0, .25, .5, .74, .97): v.line(pt(L * t), pt(L * t + 1.2), 'gold_block', 3.0 if t < .5 else 4.2)
    v.line(pt(L + 1.6), pt(L + 2.2), 'light_blue_stained_glass', 3); v.line(pt(L + .8), pt(L + .9), 'sea_lantern', 2.2); v.line(pt(-4), pt(-1), 'create:brass_casing', 1.5); v.line(pt(-5), pt(-5), 'sea_lantern', .8)
    for q in (-1, 1):
        v.line((C + q * 6, F + 1, C - 20), (C + q * 4, F + 22, C - 19), 'create:industrial_iron_block', .7); v.line((C + q * 9, F + 1, C - 19), (C + q * 5, F + 18, C - 18), 'create:industrial_iron_block')
        v.ball((C + q * 4, F + 22, C - 19), 2, 'waxed_cut_copper')
    v.line((C - 5, F + 22, C - 19), (C + 5, F + 22, C - 19), 'gold_block')
    # planets on chains
    for a, r, y, s, m in ((200, 17, 15, 3.2, ['orange_concrete', 'orange_wool', 'yellow_wool']), (155, 14, 12, 2.2, ['light_blue_concrete', 'packed_ice']), (322, 17, 13, 2.6, ['purple_concrete', 'purple_wool', 'magenta_stained_glass']), (20, 16, 16, 1.7, ['red_wool', 'red_concrete'])):
        x, z = C + math.cos(math.radians(a)) * r, C + math.sin(math.radians(a)) * r; v.ball((int(x), F + y, int(z)), s, m)
        if a == 200: v.disc((int(x), F + y, int(z)), 5.6, 'yellow_stained_glass', 4)
        for y2 in range(F + y + int(s) + 1, F + 19 + int(math.sqrt(max(0, 625 - r * r)))): v.set(int(x), y2, int(z), CH)
    pier(v, 'polished_deepslate', 'waxed_cut_copper', 'soul_lantern[hanging=false,waterlogged=false]', 3, 24, 40)
    v.set(C, F, C, 'lodestone')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, 'sea_lantern')
    return v

def bastion():
    v = Vox(N, 72, N, 12)
    v.island((C, F - 2, C), 29, 15, ['prismarine'] * 3 + ['dark_prismarine'] * 2 + ['tuff'] * 3 + ['deepslate'] * 2, .4)
    v.disc((C, F - 1, C), 29, 'dark_prismarine'); v.disc((C, F, C), 29, 'prismarine_bricks')
    v.disc((C, F, C), 20, ['prismarine_bricks'] * 6 + ['prismarine']); v.disc((C, F, C), 20, 'dark_prismarine', 18.6); v.disc((C, F, C), 9, 'waxed_oxidized_cut_copper', 8)
    # water channels under glass: a wave and a cross
    for i in range(360):
        a = math.radians(i); r = 13.5 + 1.6 * math.sin(a * 8)
        for o in (0, .8): x, z = C + math.cos(a) * (r + o), C + math.sin(a) * (r + o); v.set(x, F, z, 'light_blue_stained_glass'); v.set(x, F - 1, z, 'sea_lantern' if i % 24 == 0 else 'water[level=0]'); v.set(x, F - 2, z, 'dark_prismarine')
    v.disc((C, F, C), 5, 'dark_prismarine'); v.disc((C, F, C), 4, 'cyan_concrete'); v.disc((C, F, C), 2.4, 'prismarine_bricks')
    # the wall with battlements, open to the south
    def gap(a): return 80 < a < 100
    for i in range(720):
        a = i / 2; ra = math.radians(a)
        if gap(a): continue
        for r in (25, 26, 27, 28):
            x, z = C + math.cos(ra) * r, C + math.sin(ra) * r
            for y in range(1, 9): v.set(x, F + y, z, ['prismarine_bricks'] * 5 + ['prismarine'] if y not in (1, 6) else 'dark_prismarine')
            if r in (25, 28) and int(a / 4) % 2 == 0: v.set(x, F + 9, z, 'dark_prismarine'); v.set(x, F + 10, z, 'prismarine_bricks')
            if r in (26, 27): v.set(x, F + 8, z, 'waxed_cut_copper')
    for k in range(16):   # round windows with light
        a = math.radians(k * 22.5 + 11)
        if gap(math.degrees(a)): continue
        for dy in (3, 4): v.set(C + math.cos(a) * 25, F + dy, C + math.sin(a) * 25, 'sea_lantern')
        v.line((C + math.cos(a) * 24.2, F + 1, C + math.sin(a) * 24.2), (C + math.cos(a) * 24.2, F + 7, C + math.sin(a) * 24.2), 'waxed_oxidized_copper') if k % 2 else None
    # four towers with conical roofs
    for a in (40, 140, 220, 320):
        x, z = int(C + math.cos(math.radians(a)) * 28), int(C + math.sin(math.radians(a)) * 28)
        v.cyl((x, F - 6, z), 5, 22, ['prismarine_bricks'] * 5 + ['prismarine']); v.cyl((x, F + 1, z), 3.4, 14, None); v.cyl((x, F + 15, z), 6, 2, 'dark_prismarine'); v.cyl((x, F + 5, z), 5.4, 1, 'waxed_cut_copper', 4.4)
        for i in range(6): v.disc((x, F - 7 - i, z), 4.6 - i * .8, 'dark_prismarine')
        for i in range(8):
            b = math.radians(i * 45); v.set(x + math.cos(b) * 5, F + 11, z + math.sin(b) * 5, 'sea_lantern'); v.set(x + math.cos(b) * 5, F + 10, z + math.sin(b) * 5, 'cyan_stained_glass')
        for i in range(13): v.disc((x, F + 17 + i, z), 6 - i * .48, 'waxed_oxidized_cut_copper' if i % 4 else 'waxed_weathered_cut_copper')
        v.line((x, F + 30, z), (x, F + 34, z), 'lightning_rod[facing=up,powered=false,waterlogged=false]')
    # the giant drop of water behind the arena, held by copper claws
    o = (C, F + 25, C - 22); v.ball(o, 9.4, 'light_blue_stained_glass', 1.0); v.ball(o, 8.3, 'water[level=0]'); v.ball(o, 2.6, 'sea_lantern')
    for a in range(0, 360, 60):
        ra = math.radians(a + 30); p = None
        for t in range(0, 13):
            e = math.radians(-90 + t * 9.5); q = (o[0] + math.cos(ra) * math.cos(e) * 11, o[1] + math.sin(e) * 11, o[2] + math.sin(ra) * math.cos(e) * 11)
            if p: v.line(p, q, 'waxed_cut_copper', .6)
            p = q
        v.ball(tuple(map(int, p)), 1, 'gold_block')
    v.cyl((o[0], F, o[2]), 3.4, 15, 'dark_prismarine'); v.cyl((o[0], F + 13, o[2]), 5, 2, 'waxed_cut_copper')
    # pipes with water run from it down into the wall
    for q in (-1, 1):
        pts = [(o[0] + q * 5, F + 14, o[2]), (o[0] + q * 14, F + 14, o[2] + 3), (o[0] + q * 14, F + 2, o[2] + 3)]
        for a, b in zip(pts, pts[1:]): v.line(a, b, 'light_blue_stained_glass', 1.1)
        for a, b in zip(pts, pts[1:]): v.line(a, b, 'water[level=0]')
        for p in pts: v.ball(p, 1.6, 'waxed_cut_copper')
    # a trident over the gate, an anchor on the wall
    for q in (-1, 1): v.cyl((C + q * 6, F, C + 27), 2, 13, 'prismarine_bricks'); v.disc((C + q * 6, F + 13, C + 27), 3, 'waxed_cut_copper'); v.set(C + q * 6, F + 14, C + 27, 'sea_lantern')
    for x in range(-6, 7): v.set(C + x, F + 11 + int(2.4 * math.cos(x / 4)), C + 27, 'dark_prismarine'); v.set(C + x, F + 12 + int(2.4 * math.cos(x / 4)), C + 27, 'waxed_cut_copper')
    v.line((C, F + 14, C + 27), (C, F + 27, C + 27), 'gold_block')
    for q in (-3, 3): v.line((C + q, F + 20, C + 27), (C + q, F + 25, C + 27), 'gold_block')
    v.line((C - 3, F + 20, C + 27), (C + 3, F + 20, C + 27), 'gold_block')
    pier(v, 'prismarine_bricks', 'dark_prismarine', 'sea_lantern', 3, 24, 40)
    v.set(C, F, C, 'lodestone')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, 'sea_lantern')
    return v

def orrery():
    v = Vox(N, 80, N, 13)
    v.island((C, F - 2, C), 28, 16, ['blackstone'] * 5 + ['basalt[axis=y]'] * 2 + ['deepslate'] * 2 + ['gilded_blackstone', 'magma_block'], .6)
    v.disc((C, F - 1, C), 27, 'polished_blackstone'); v.disc((C, F, C), 27, 'polished_blackstone_bricks')
    # one half of the floor is day, one is night
    for x in range(-24, 25):
        for z in range(-24, 25):
            d = math.hypot(x, z)
            if d > 23.4: continue
            day = x > 0 or (x == 0 and z > 0)
            if d < 23.4: v.set(C + x, F, C + z, (['smooth_quartz'] * 6 + ['quartz_bricks'] * 2) if day else (['polished_blackstone'] * 5 + ['obsidian', 'polished_blackstone_bricks']))
    for i in range(12):
        a = math.radians(i * 30 + 15)
        for r in range(9, 22):
            if (r - 9) % 13 < 10: v.set(C + math.cos(a) * r, F, C + math.sin(a) * r, 'gold_block' if math.cos(a) > 0 else 'purple_concrete')
    v.disc((C, F, C), 23.4, 'gold_block', 22.4); v.disc((C, F, C), 8, 'gold_block', 7); v.disc((C, F, C), 7, 'polished_blackstone'); v.disc((C + 0, F, C), 6, 'yellow_concrete', -1, -90, 90); v.disc((C, F, C), 6, 'purple_concrete', -1, 90, 270); v.disc((C, F, C), 3, 'polished_blackstone')
    # low wall with braziers
    for i in range(720):
        a = i / 2; ra = math.radians(a)
        if 80 < a < 100: continue
        for r in (25, 26): v.set(C + math.cos(ra) * r, F + 1, C + math.sin(ra) * r, 'polished_blackstone_bricks'); v.set(C + math.cos(ra) * r, F + 2, C + math.sin(ra) * r, 'gilded_blackstone' if int(a) % 15 == 0 else 'polished_blackstone')
    for i in range(12):
        a = math.radians(i * 30); x, z = C + math.cos(a) * 25.4, C + math.sin(a) * 25.4
        if i == 3: continue
        v.cyl((round(x), F + 1, round(z)), 1, 5, 'chiseled_polished_blackstone'); v.disc((round(x), F + 6, round(z)), 1.4, 'gold_block'); v.set(round(x), F + 7, round(z), 'shroomlight' if math.cos(a) >= 0 else 'crying_obsidian')
    # four ribs that carry the sun
    S = (C, F + 34, C)
    for a in (35, 145, 215, 325):
        ra = math.radians(a); p = None
        for t in range(0, 21):
            k = t / 20; r = 27 * math.cos(k * 1.45) + 2; y = F + 1 + 47 * math.sin(k * 1.5)
            q = (C + math.cos(ra) * r, y, C + math.sin(ra) * r)
            if p: v.line(p, q, ['polished_blackstone_bricks'] * 4 + ['blackstone'], 1.7 - k * .8)
            if t % 4 == 2: v.ball(tuple(map(round, q)), 1.9 - k * .5, 'gold_block')
            p = q
    v.ball((C, F + 48, C), 2.4, 'gold_block'); v.line((C, F + 41, C), (C, F + 48, C), 'polished_blackstone_bricks', .7)
    # the eclipse: a burning sun and the moon in front of it
    v.ball(S, 6.4, ['shroomlight', 'glowstone', 'ochre_froglight', 'shroomlight', 'magma_block']); v.ball((C - 4, F + 34, C + 5), 4.6, ['black_concrete', 'obsidian', 'blackstone', 'crying_obsidian'])
    for i in range(16): a = math.radians(i * 22.5); v.line((S[0] + math.cos(a) * 7.4, S[1] + math.sin(a) * 7.4, S[2]), (S[0] + math.cos(a) * (9 + i % 2 * 2), S[1] + math.sin(a) * (9 + i % 2 * 2), S[2]), 'yellow_stained_glass')
    rings = ((13, 'waxed_cut_copper', (18, 8)), (18, 'gold_block', (-14, 20)), (23, 'waxed_oxidized_cut_copper', (10, -16)))
    pl = ((60, 2.4, ['light_blue_concrete', 'blue_concrete', 'packed_ice']), (200, 1.9, ['red_concrete', 'orange_concrete']), (310, 2.8, ['end_stone', 'yellow_wool', 'orange_wool'])), ((110, 2, ['purple_concrete', 'magenta_stained_glass']), (250, 2.6, ['cyan_concrete', 'light_blue_wool'])), ((30, 3, ['orange_wool', 'orange_concrete', 'yellow_wool']), (165, 2.2, ['gray_concrete', 'light_gray_concrete']), (285, 2.4, ['moss_block', 'light_blue_concrete']))
    for (r, m, tilt), ps in zip(rings, pl):
        at = v.hoop(S, r, m, tilt, .5)
        for a, s, pm in ps: v.ball(tuple(map(round, at(math.radians(a)))), s, pm)
    pier(v, 'polished_blackstone', 'gilded_blackstone', 'lantern[hanging=false,waterlogged=false]', 3, 26, 40)
    v.set(C, F, C, 'lodestone')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): v.set(C + dx, F, C + dz, 'glowstone')
    return v
if __name__ == '__main__':
    import os; os.makedirs(OUT, exist_ok=True)
    for name, fn, turn in (('astral_observatory', observatory, 1), ('tidal_bastion', bastion, 2), ('eclipse_orrery', orrery, 3)):
        v = fn(); v.view(f'/tmp/{name}.png', yaw=28, pitch=24); 
        if 'save' in sys.argv: v.turn(turn).save(OUT + 'sky_t2_' + name + '.nbt')
