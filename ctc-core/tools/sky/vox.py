"""Small voxel kit for the Sky structures: draw with shapes, turn the whole thing, write a structure .nbt, look at it offline."""
import math, random, gzip, struct, io
import numpy as np

COL = {  # rough colours for the offline picture (r, g, b); g* glows
 'deepslate': '505053', 'cobbled_deepslate': '4d4d50', 'polished_deepslate': '484849', 'deepslate_bricks': '474748', 'deepslate_tiles': '37373a', 'chiseled_deepslate': '363637', 'cracked_deepslate_tiles': '353536',
 'tuff': '6c6d66', 'tuff_bricks': '62675f', 'polished_tuff': '616863', 'calcite': 'dfe0dc', 'smooth_quartz': 'ece6df', 'quartz_block': 'ebe5de', 'quartz_bricks': 'eae5dd', 'quartz_pillar': 'ebe6e0', 'chiseled_quartz_block': 'e7e2d8',
 'blackstone': '2a2329', 'polished_blackstone': '353038', 'polished_blackstone_bricks': '302a32', 'chiseled_polished_blackstone': '353039', 'gilded_blackstone': '6a4a28', 'gold_block': 'f6d03d', 'raw_gold_block': 'dda92e', 'basalt': '50505a', 'polished_basalt': '646569', 'smooth_basalt': '48484e',
 'waxed_copper_block': 'c06c4f', 'waxed_cut_copper': 'bf6b50', 'waxed_exposed_cut_copper': '9a7965', 'waxed_weathered_cut_copper': '6d916b', 'waxed_oxidized_cut_copper': '4f997e', 'waxed_oxidized_copper': '52a285', 'waxed_weathered_copper': '6c996e', 'waxed_exposed_copper': 'a17d67', 'waxed_oxidized_copper_grate': '4f9c80', 'waxed_copper_grate': 'bd6a4d', 'waxed_chiseled_copper': 'b86549', 'waxed_oxidized_chiseled_copper': '53a183',
 'prismarine': '639c97', 'prismarine_bricks': '63ac9e', 'dark_prismarine': '335b4b', 'sea_lantern': 'gacc7be', 'glowstone': 'gffd88a', 'shroomlight': 'gf09246', 'ochre_froglight': 'gfaf5ce', 'pearlescent_froglight': 'gf5f0ef', 'verdant_froglight': 'ge5f4e4', 'amethyst_block': '8561bf', 'budding_amethyst': '8460ba', 'lapis_block': '1f438c', 'diamond_block': '62ede4', 'crying_obsidian': '3a1a6a', 'obsidian': '0f0b19', 'purpur_block': 'a97da9', 'purpur_pillar': 'ab81ab', 'end_stone': 'dbde9e', 'end_stone_bricks': 'dae0a2',
 'light_blue_stained_glass': '6699d8', 'blue_stained_glass': '334cb2', 'cyan_stained_glass': '4c7f99', 'purple_stained_glass': '7f3fb2', 'yellow_stained_glass': 'e5e533', 'orange_stained_glass': 'd87f33', 'white_stained_glass': 'ffffff', 'black_stained_glass': '191919', 'tinted_glass': '2c262d', 'magenta_stained_glass': 'b24cd8',
 'water': '3f76e4', 'chain': '33394a', 'iron_block': 'dcdcdc', 'iron_bars': '888a87', 'lightning_rod': 'c4704f', 'lodestone': '939599', 'lantern': 'gffc060', 'soul_lantern': 'g70e0e8', 'end_rod': 'gfff4e0', 'blue_concrete': '2d2f8f', 'light_blue_concrete': '2489c7', 'white_concrete': 'cfd5d6', 'black_concrete': '080a0f', 'purple_concrete': '641f9c', 'cyan_concrete': '157788', 'yellow_concrete': 'f1af15', 'orange_concrete': 'e06101', 'gray_concrete': '373a3e', 'light_gray_concrete': '7d7d73', 'blue_terracotta': '4a3b5b', 'cyan_terracotta': '565b5b', 'red_concrete': '8e2121',
 'spruce_planks': '735531', 'dark_oak_planks': '432b14', 'stripped_spruce_log': '745a34', 'stripped_dark_oak_log': '483823', 'dark_oak_log': '3c2f1a', 'white_wool': 'e9ecec', 'light_blue_wool': '3aafd9', 'blue_wool': '35399d', 'purple_wool': '7a2aac', 'yellow_wool': 'f9c628', 'red_wool': 'a12823', 'gray_wool': '3f4448', 'black_wool': '141519', 'orange_wool': 'f07613', 'spruce_fence': '735531', 'dark_oak_fence': '432b14', 'nether_brick_fence': '2c161a',
 'packed_ice': '8db4fa', 'blue_ice': '74a8fd', 'snow_block': 'f9fefe', 'moss_block': '596e2d', 'andesite': '888889', 'polished_andesite': '848785', 'stone_bricks': '7a7a7a', 'magma_block': 'g8e3f20', 'target': 'e2aa9e', 'redstone_lamp': 'gb07040', 'waxed_copper_bulb': 'gc08050', 'waxed_oxidized_copper_bulb': 'g70b090', 'bell': 'fdeb6e', 'barrel': '86643a',
 'create:brass_block': 'd8a848', 'create:brass_casing': 'a8783c', 'create:andesite_casing': '9a9080', 'create:copper_casing': 'b0684c', 'create:industrial_iron_block': '4a4a50', 'create:framed_glass': 'c8dce0', 'create:cogwheel': '8a6a40', 'create:large_cogwheel': '8a6a40'}
ROT = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'}

class Vox:
    def __init__(s, w, h, d, seed=1): s.w, s.h, s.d = w, h, d; s.g = np.zeros((w, h, d), np.int32); s.names = [None]; s.ix = {}; s.rails = []; s.r = random.Random(seed)
    def id(s, b):
        if b is None: return 0
        if b not in s.ix: s.ix[b] = len(s.names); s.names.append(b)
        return s.ix[b]
    def pick(s, b, p=None): return b(p) if callable(b) else s.r.choice(b) if isinstance(b, (list, tuple)) else b
    def set(s, x, y, z, b):
        x, y, z = int(round(x)), int(round(y)), int(round(z))
        if 0 <= x < s.w and 0 <= y < s.h and 0 <= z < s.d: s.g[x, y, z] = s.id(s.pick(b, (x, y, z)))
    def get(s, x, y, z): return s.names[s.g[x, y, z]] if 0 <= x < s.w and 0 <= y < s.h and 0 <= z < s.d else None
    def box(s, a, b, m, hollow=False):
        for x in range(min(a[0], b[0]), max(a[0], b[0]) + 1):
            for y in range(min(a[1], b[1]), max(a[1], b[1]) + 1):
                for z in range(min(a[2], b[2]), max(a[2], b[2]) + 1):
                    if hollow and x not in (a[0], b[0]) and y not in (a[1], b[1]) and z not in (a[2], b[2]): continue
                    s.set(x, y, z, m)
    def disc(s, c, r, m, r0=-1, a0=None, a1=None):
        """flat ring r0 < d <= r; angles in degrees, 0 = +x, 90 = +z"""
        for x in range(int(c[0] - r - 1), int(c[0] + r + 2)):
            for z in range(int(c[2] - r - 1), int(c[2] + r + 2)):
                d = math.hypot(x - c[0], z - c[2])
                if d <= r + .35 and d > r0 + .35:
                    if a0 is not None and not ((math.degrees(math.atan2(z - c[2], x - c[0])) - a0) % 360 <= (a1 - a0) % 360): continue
                    s.set(x, c[1], z, m)
    def cyl(s, c, r, h, m, r0=-1):
        for i in range(h): s.disc((c[0], c[1] + i, c[2]), r, m, r0)
    def ball(s, c, r, m, shell=None, keep=None, squash=1):
        R = int(r + 2)
        for x in range(-R, R + 1):
            for y in range(-R, R + 1):
                for z in range(-R, R + 1):
                    d = math.sqrt(x * x + (y / squash) ** 2 + z * z)
                    if d <= r + .3 and (shell is None or d > r - shell + .3) and (keep is None or keep(x, y, z)): s.set(c[0] + x, c[1] + y, c[2] + z, m)
    def line(s, a, b, m, r=0):
        n = int(max(abs(b[i] - a[i]) for i in range(3)) * 2) + 1
        for i in range(n + 1):
            p = [a[k] + (b[k] - a[k]) * i / n for k in range(3)]
            if r <= 0: s.set(*p, m)
            else:
                q = int(r + 1)
                for x in range(-q, q + 1):
                    for y in range(-q, q + 1):
                        for z in range(-q, q + 1):
                            if x * x + y * y + z * z <= r * r + .3: s.set(p[0] + x, p[1] + y, p[2] + z, m)
    def hoop(s, c, r, m, tilt=(0, 0), thick=0, a0=0, a1=360):
        """a ring in space; tilt = (around x, around z) in degrees. Returns the function angle -> point"""
        tx, tz = map(math.radians, tilt)
        def at(a, rr=r):
            x, y, z = rr * math.cos(a), 0, rr * math.sin(a)
            y, z = y * math.cos(tx) - z * math.sin(tx), y * math.sin(tx) + z * math.cos(tx)
            x, y = x * math.cos(tz) - y * math.sin(tz), x * math.sin(tz) + y * math.cos(tz)
            return c[0] + x, c[1] + y, c[2] + z
        n = int(r * 14)
        for i in range(n):
            d = i * 360 / n
            if not a0 <= d <= a1: continue
            for t in (np.linspace(-thick, thick, int(thick * 4) + 1) if thick else [0]): s.set(*at(math.radians(d), r + t), m)
        return at
    def island(s, c, r, depth, m, wob=.25):
        """the ragged underside of a floating island, hanging from c"""
        ph = [s.r.random() * 6.3 for _ in range(6)]
        for x in range(int(c[0] - r * 1.3), int(c[0] + r * 1.3) + 1):
            for z in range(int(c[2] - r * 1.3), int(c[2] + r * 1.3) + 1):
                a = math.atan2(z - c[2], x - c[0]); d = math.hypot(x - c[0], z - c[2])
                R = r * (1 + wob * .5 * math.sin(3 * a + ph[0]) * .4 + wob * .3 * math.sin(7 * a + ph[1]))
                if d > R: continue
                k = 1 - d / R; n = .5 + .5 * math.sin(x * .55 + ph[2]) * math.sin(z * .6 + ph[3]) + .35 * math.sin(x * .23 + z * .31 + ph[4])
                h = int(depth * (k ** .62) * (.62 + .38 * n) + s.r.random() * 1.6)
                for i in range(h): s.set(x, c[1] - i, z, m)
    def turn(s, n):
        """n quarter turns clockwise seen from above (south -> west)"""
        for _ in range(n % 4):
            s.g = np.flip(np.swapaxes(s.g, 0, 2), 0).copy(); s.w, s.d = s.d, s.w
            new = []
            for b in s.names:
                if b and '[' in b:
                    nm, p = b[:-1].split('[')
                    kv = dict(q.split('=') for q in p.split(','))
                    if 'facing' in kv: kv['facing'] = ROT.get(kv['facing'], kv['facing'])
                    if kv.get('axis') in ('x', 'z'): kv['axis'] = 'z' if kv['axis'] == 'x' else 'x'
                    if any(k in kv for k in ROT): kv = {ROT.get(k, k): v for k, v in kv.items()}
                    b = nm + '[' + ','.join(f'{k}={v}' for k, v in sorted(kv.items())) + ']'
                new.append(b)
            s.names = new; s.ix = {b: i for i, b in enumerate(new) if b}
        return s
    def flip(s, ax):
        """mirrored: ax 0 = east and west change places, 2 = north and south"""
        sw = {'east': 'west', 'west': 'east'} if ax == 0 else {'north': 'south', 'south': 'north'}
        s.g = np.flip(s.g, ax).copy(); new = []
        for b in s.names:
            if b and '[' in b:
                nm, p = b[:-1].split('['); kv = dict(q.split('=') for q in p.split(','))
                if 'facing' in kv: kv['facing'] = sw.get(kv['facing'], kv['facing'])
                if kv.get('shape') in ('pd', 'nd'): kv['shape'] = 'nd' if kv['shape'] == 'pd' else 'pd'      # a diagonal track runs the other way
                elif kv.get('shape', '').endswith(('_left', '_right')): kv['shape'] = kv['shape'].replace('_left', '_L').replace('_right', '_left').replace('_L', '_right')
                kv = {sw.get(k, k): v for k, v in kv.items()}; b = nm + '[' + ','.join(f'{k}={v}' for k, v in sorted(kv.items())) + ']'
            new.append(b)
        s.names = new; s.ix = {b: i for i, b in enumerate(new) if b}
        n = (s.w, 0, s.d)[ax] - 1
        def P(p): p = list(p); p[ax] = n - p[ax]; return tuple(p)
        def A(a): a = list(a); a[ax] = -a[ax] + 0; return tuple(a)
        s.rails = [(P(p), A(a), P(q), A(b)) for p, a, q, b in s.rails]; return s
    def _curves(s, at, material):
        """the Create curves that start or end in the track at this block, as the data of its block entity"""
        st = lambda t: struct.pack('>H', len(t.encode())) + t.encode(); out = []
        for p, a, q, b in s.rails:
            for first, (p0, a0, p1, a1) in ((1, (p, a, q, b)), (0, (q, b, p, a))):
                if p0 != at: continue
                rel = lambda k: [k[i] - at[i] for i in range(3)]
                start = lambda k, ax: [rel(k)[0] + .5 + ax[0] * .5, rel(k)[1] + 0.0, rel(k)[2] + .5 + ax[2] * .5]
                vec = lambda name, vs: b'\x09' + st(name) + b'\x0a' + struct.pack('>i', 2) + b''.join(b'\x09' + st('V') + b'\x06' + struct.pack('>i3d', 3, *map(float, v)) + b'\x00' for v in vs)
                o = b'\x01' + st('Girder') + b'\x00' + b'\x01' + st('Primary') + bytes([first]) + b'\x08' + st('Material') + st(material)
                o += b'\x09' + st('Positions') + b'\x0a' + struct.pack('>i', 2) + b''.join(b'\x0b' + st('Pos') + struct.pack('>i3i', 3, *rel(k)) + b'\x00' for k in (p0, p1))
                out.append(o + vec('Starts', (start(p0, a0), start(p1, a1))) + vec('Axes', (a0, a1)) + vec('Normals', ((0, 1, 0), (0, 1, 0))) + b'\x00')
        if not out: return b''
        return b'\x0a' + st('nbt') + b'\x08' + st('id') + st('create:track') + b'\x09' + st('Connections') + b'\x0a' + struct.pack('>i', len(out)) + b''.join(out) + b'\x00'
    # ------------------------------------------------------------ nbt
    def save(s, path):
        out = io.BytesIO(); w = out.write
        st = lambda t: struct.pack('>H', len(t.encode())) + t.encode()
        used = [i for i in range(1, len(s.names)) if (s.g == i).any()]; pal = {i: k for k, i in enumerate(used)}
        w(b'\x0a' + st('')); w(b'\x03' + st('DataVersion') + struct.pack('>i', 3955))
        w(b'\x09' + st('size') + b'\x03' + struct.pack('>i3i', 3, s.w, s.h, s.d))
        w(b'\x09' + st('palette') + b'\x0a' + struct.pack('>i', len(used)))
        for i in used:
            n = s.names[i]; p = None
            if '[' in n: n, p = n[:-1].split('[')
            w(b'\x08' + st('Name') + st(n if ':' in n else 'minecraft:' + n))
            if p:
                w(b'\x0a' + st('Properties'))
                for q in p.split(','): k, v = q.split('='); w(b'\x08' + st(k) + st(v))
                w(b'\x00')
            w(b'\x00')
        P = np.argwhere(s.g > 0); P = P[np.lexsort((P[:, 0], P[:, 2], P[:, 1]))]
        w(b'\x09' + st('blocks') + b'\x0a' + struct.pack('>i', len(P)))
        a, b = b'\x09' + st('pos') + b'\x03' + struct.pack('>i', 3), b'\x03' + st('state')
        for x, y, z in P: w(a + struct.pack('>3i', x, y, z) + b + struct.pack('>i', pal[s.g[x, y, z]]) + (s._curves((int(x), int(y), int(z)), 'railways:dark_oak') if s.rails and 'turn=true' in s.names[s.g[x, y, z]] else b'') + b'\x00')
        w(b'\x09' + st('entities') + b'\x0a' + struct.pack('>i', 0) + b'\x00')
        open(path, 'wb').write(gzip.compress(out.getvalue(), 9)); print(path.split('/')[-1], (s.w, s.h, s.d), len(P), 'blocks', len(used), 'states')
    # ------------------------------------------------------------ picture
    def view(s, path=None, yaw=35, pitch=28, k=9, W=1100, H=900, cut=None, bg=(150, 190, 225)):
        from PIL import Image
        g = s.g.copy()
        if cut: cut(g)
        solid = g > 0; P = np.argwhere(solid)
        cols = np.zeros((len(s.names), 3)); glow = np.zeros(len(s.names), bool)
        for i, n in enumerate(s.names):
            if not n: continue
            n = n.split('[')[0].replace('minecraft:', '')
            for suf in ('_stairs', '_slab', '_wall'):
                if n.endswith(suf): n = n[:-len(suf)]; n = next((q for q in (n, n + 's', n + '_block', n + '_planks') if q in COL), n)
            c = COL.get(n)
            if c is None: print('no colour', n); c = 'ff00ff'
            if c[0] == 'g' and len(c) == 7: glow[i] = True; c = c[1:]
            cols[i] = [int(c[j:j + 2], 16) for j in (0, 2, 4)]
        a, b = math.radians(yaw), math.radians(pitch)
        ex = np.array([math.cos(a), 0, math.sin(a)]); fw = np.array([math.sin(a) * math.cos(b), -math.sin(b), -math.cos(a) * math.cos(b)]); up = np.cross(ex, fw); up = up if up[1] > 0 else -up
        img = np.zeros((H, W, 3)); img[:] = bg; zb = np.full((H, W), 1e9); mid = np.array([s.w / 2, s.h / 2, s.d / 2])
        pad = np.pad(solid, 1)
        n = max(2, int(k * 1.25)); t = (np.arange(n) + .5) / n; U, V = [q.ravel() for q in np.meshgrid(t, t)]
        for ax, sg, sh in ((0, 1, .74), (0, -1, .74), (1, 1, 1), (1, -1, .5), (2, 1, .86), (2, -1, .86)):
            nv = np.zeros(3); nv[ax] = sg
            if nv @ fw >= 0: continue
            o = [1, 1, 1]; o[ax] += sg
            F = P[~pad[P[:, 0] + o[0], P[:, 1] + o[1], P[:, 2] + o[2]]]
            if not len(F): continue
            ids = g[F[:, 0], F[:, 1], F[:, 2]]; c = cols[ids] * np.where(glow[ids], 1.15, sh)[:, None] * (1 + .05 * np.sin(F @ np.array([12.9, 78.2, 37.7])))[:, None]
            others = [i for i in range(3) if i != ax]
            for u, v in zip(U, V):
                q = F.astype(float).copy(); q[:, ax] += (sg + 1) / 2; q[:, others[0]] += u; q[:, others[1]] += v; q -= mid
                X = (W / 2 + q @ ex * k).astype(int); Y = (H / 2 - q @ up * k).astype(int); Z = q @ fw; ok = (X >= 0) & (X < W) & (Y >= 0) & (Y < H)
                X, Y, Z2, C = X[ok], Y[ok], Z[ok], c[ok]; od = np.argsort(-Z2, kind='stable'); X, Y, Z2, C = X[od], Y[od], Z2[od], C[od]
                m = Z2 < zb[Y, X]; zb[Y[m], X[m]] = Z2[m]; img[Y[m], X[m]] = C[m]
        im = Image.fromarray(img.clip(0, 255).astype(np.uint8))
        if path: im.save(path)
        return im
